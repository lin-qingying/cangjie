/*
 * Copyright 2010-2025 JetBrains s.r.o. and CangJie Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.analysis.decompiled.psi.file

import com.intellij.lang.ASTNode
import com.intellij.openapi.fileTypes.FileType
import com.intellij.psi.PsiFile
import com.intellij.psi.StubBuilder
import com.intellij.psi.stubs.StubTreeLoader
import org.cangnova.cangjie.analysis.api.util.requireIsInstance
import org.cangnova.cangjie.analysis.decompiled.psi.CangJieDecompiledFileViewProvider
import org.cangnova.cangjie.analysis.decompiled.psi.text.buildDecompiledText
import org.cangnova.cangjie.analysis.decompiler.stub.file.CjoBinaryFileReader
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummary
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummaryProvider
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjImplementationDetail
import org.cangnova.cangjie.psi.CjParserLanguageModuleNameProvider
import org.cangnova.cangjie.psi.stubs.CangJieCompiledFileErrors
import org.cangnova.cangjie.psi.stubs.impl.CangJieFileStubImpl
import org.cangnova.cangjie.psi.stubs.impl.deepCopy
import org.cangnova.cangjie.utils.concurrent.block.LockedClearableLazyValue
import java.util.concurrent.locks.ReentrantLock

/**
 * 从 `.cjo` compiled stub 暴露出的仓颉反编译 PSI 文件。
 *
 * 文件文本不来自真实源文件，而是由 compiled stub 重新渲染；该类负责把 IntelliJ PSI 文件协议
 * 与 [CangJieDecompiledFileViewProvider]、[CompiledStubBuilder] 串联起来。
 */
abstract class CjDecompiledFile(
    /**
     * 当前反编译文件所属的 view provider，用于访问原始虚拟文件和清理文本缓存。
     */
    private val provider: CangJieDecompiledFileViewProvider,
) : CjFile(provider, true),
    CjParserLanguageModuleNameProvider,
    CjCompiledTopLevelSummaryProvider {
    /** 仅从 `.cjo` 文件头提取包名与顶层名称摘要，避免查询包名或顶层名称时触发整包反序列化与 stub 构建。 */
    private val binaryHeaderFacts =
        LockedClearableLazyValue(ReentrantLock()) {
            java.util.Optional.ofNullable(CjoBinaryFileReader.readDecompiledHeaderFacts(provider.virtualFile))
        }

    /** binary stub 是反编译文本与声明 PSI 的共同数据源。 */
    private val compiledFileStub =
        LockedClearableLazyValue(ReentrantLock()) {
            CompiledStubBuilder.readOrBuildCompiledStub(this)
        }

    /**
     * 优先通过 `.cjo` 文件头返回包名，避免索引未就绪或大文件跳过索引时强制构建完整 stub 树。
     */
    override var packageFqName: FqName
        get() = binaryHeaderFacts.get().orElse(null)?.packageFqName ?: super.packageFqName
        set(value) {
            super.packageFqName = value
        }

    override fun compiledTopLevelSummary(): CjCompiledTopLevelSummary? = binaryHeaderFacts.get().orElse(null)?.topLevelSummary

    /**
     * 返回用于反编译 PSI 的自定义 stub builder。
     *
     * 反编译文件没有源码 AST，需要直接从 `.cjo` compiled stub 构造 PSI stub 树。
     */
    @OptIn(CjImplementationDetail::class)
    override val customStubBuilder: StubBuilder?
        get() = CompiledStubBuilder

    /**
     * 懒加载的反编译文本。
     *
     * 第一次访问时读取或构建 compiled stub，再通过 decompiled text builder 渲染成可展示源码。
     */
    private val decompiledText =
        LockedClearableLazyValue(ReentrantLock()) {
            buildDecompiledText(compiledFileStub.get())
        }

    /** 优先从 `.cjo` 文件头提取 parser 所需模块名，避免反解析刚生成的文本或提前构建完整 stub。 */
    override fun parserLanguageModuleName(): String =
        BuiltInAnnotationRegistry.sourceModuleName(
            binaryHeaderFacts.get().orElse(null)?.packageFqName ?: compiledFileStub.get().getPackageFqName(),
        )

    /**
     * 反编译视图展示的是仓颉源码文本，必须使用源码 FileType 才能启用语法/语义高亮。
     *
     * 底层 `.cjo` 是二进制文件；若沿用它的 FileType，编辑器会按 binary/plain text 打开，
     * 反编译文本虽然可读，但 lexer、annotator 与 Quick Doc 的 PSI 语义全部失效。
     */
    override fun getFileType(): FileType = CangJieFileType.INSTANCE

    /**
     * 返回由 compiled stub 渲染出的反编译源码文本。
     */
    override fun getText(): String? = decompiledText.get()

    /**
     * 返回反编译文本长度。
     *
     * 该长度必须与 [getText] 返回值保持一致，避免 document 与 PSI 文本范围失配。
     */
    override fun getTextLength(): Int {
        // Decompiled PSI 的可见文本来自 compiled stub 渲染结果，
        // 不能再沿用底层 stub/AST 的空长度，否则会和 document 文本失配。
        return getText().orEmpty().length
    }

    /**
     * 返回反编译文本的字符数组形式。
     */
    override fun textToCharArray(): CharArray = getText().orEmpty().toCharArray()

    /**
     * 在底层内容刷新时清理 view provider 和本文件持有的反编译文本缓存。
     */
    override fun onContentReload() {
        super.onContentReload()

        provider.content.drop()
        binaryHeaderFacts.drop()
        compiledFileStub.drop()
        decompiledText.drop()
    }
}

/**
 * 从 `.cjo` 文件读取 compiled stub，并把它转换为当前反编译 PSI 文件可用的 stub 树。
 */
private object CompiledStubBuilder : StubBuilder {
    /**
     * 为 IntelliJ stub infrastructure 构建当前反编译文件的 stub 根。
     *
     * compiled stub 需要深拷贝后再绑定到当前 PSI 文件，避免多个 PSI 文件共享同一批可变 stub 实例。
     */
    override fun buildStubTree(file: PsiFile): CangJieFileStubImpl {
        requireIsInstance<CjDecompiledFile>(file)
        val stub = readOrBuildCompiledStub(file)

        // A copy is required because stubs are stateful and mutable, so they cannot be shared as they are
        @OptIn(CjImplementationDetail::class)
        val clonedStub = stub.deepCopy()
        clonedStub.psi = file
        return clonedStub
    }

    /**
     * 读取或构建指定反编译文件的 compiled stub 根。
     *
     * 如果注册的 `.cjo` decompiler 无法生成仓颉文件 stub，则返回带错误文本的 invalid file stub，
     * 让编辑器展示明确失败信息而不是空文件。
     */
    fun readOrBuildCompiledStub(file: CjDecompiledFile): CangJieFileStubImpl {
        val virtualFile = file.viewProvider.virtualFile
        val project = file.project

        check(!project.isDefault) {
            "CangJie `.cjo` decompiled PSI requires a project with module context"
        }
        val stubLoader = StubTreeLoader.getInstance()
        val stubTree = stubLoader.readOrBuild(project, virtualFile, null)
        val fileStub = stubTree?.root as? CangJieFileStubImpl
        return if (fileStub != null) {
            fileStub
        } else {
            val cause =
                if (stubTree == null) {
                    "CangJie file stub is not found"
                } else {
                    "unexpected CangJie stub tree (${stubTree.root::class.simpleName})"
                }
            val text = CangJieCompiledFileErrors.decompileFailureText(cause)
            CangJieFileStubImpl.forInvalid(text)
        }
    }

    /**
     * 反编译 stub 构建不跳过任何子节点处理。
     */
    override fun skipChildProcessingWhenBuildingStubs(
        parent: ASTNode,
        node: ASTNode,
    ): Boolean = false
}
