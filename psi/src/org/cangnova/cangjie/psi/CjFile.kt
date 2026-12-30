/*
 * Copyright 2025 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.psi

import org.cangnova.cangjie.CjSourceKind
import org.cangnova.cangjie.CjSourceKindCarrier
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lang.CangJieLanguage
import org.cangnova.cangjie.lang.declarations.CangJieDeclarationFileType
import org.cangnova.cangjie.psi.stubs.CangJieFileStub
import org.cangnova.cangjie.psi.stubs.elements.CjPlaceHolderStubElementType
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementTypes
import org.cangnova.cangjie.psi.stubs.elements.CjTokenSets
import com.intellij.extapi.psi.PsiFileBase
import com.intellij.openapi.fileTypes.FileType
import com.intellij.psi.*
import com.intellij.psi.stubs.StubElement
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.ArrayFactory
import org.cangnova.cangjie.name.*
import org.cangnova.cangjie.parsing.ROOT_PARSER_SEED_KEY
import org.cangnova.cangjie.parsing.invalidatePsiSourceView
import org.cangnova.cangjie.parsing.cjmpParsingContext
import org.cangnova.cangjie.parsing.parserSourceKind
import org.cangnova.cangjie.parsing.parsedFileFacts
import org.cangnova.cangjie.parsing.parsedRoleSnapshot
import org.cangnova.cangjie.parsing.publishParsedFileResult
import org.cangnova.cangjie.parsing.parsedRoleRegion
import org.cangnova.cangjie.psi.stubs.elements.CjTokenSets.FILE_DECLARATION_TYPES

/**
 * 仓颉语言文件的基础接口。
 * 此接口作为PSI树中所有仓颉文件的标记接口。
 */
interface CangJieFile

/** 为无源码文本的编译文件提供解析器需要的模块名。 */
interface CjParserLanguageModuleNameProvider {
    /** 返回该文件生成文本应使用的仓颉模块名。 */
    fun parserLanguageModuleName(): String
}

/**
 * 编译/反编译文件的轻量顶层声明名称摘要。
 *
 * 允许声明 provider 在不触发完整 `.cjo` 反序列化与 stub 树构建的前提下，
 * 直接回答顶层 classifier / callable / enum constructor 名称与 extend 存在性查询。
 */
data class CjCompiledTopLevelSummary(
    /** 顶层 class / interface / struct / enum / typealias 名称集合（不含 BuiltInDecl 与 extend）。 */
    val classLikeNames: Set<Name>,
    /** 顶层函数 / 属性 / 包级变量名称集合（不含枚举构造器）。 */
    val callableNames: Set<Name>,
    /** 顶层 enum 下的枚举构造器名称集合。 */
    val enumConstructorNames: Set<Name>,
    /** 文件是否包含至少一个顶层 extend 声明。 */
    val hasTopLevelExtends: Boolean,
    /** 文件头声明该包是否为 `macro package`。 */
    val isMacroPackage: Boolean = false,
) {
    companion object {
        /** 空摘要，对应版本不兼容或不含顶层声明的编译文件。 */
        val EMPTY: CjCompiledTopLevelSummary =
            CjCompiledTopLevelSummary(
                classLikeNames = emptySet(),
                callableNames = emptySet(),
                enumConstructorNames = emptySet(),
                hasTopLevelExtends = false,
                isMacroPackage = false,
            )
    }
}

/** 为编译文件提供无需构建完整 stub 树的轻量顶层声明摘要。 */
interface CjCompiledTopLevelSummaryProvider {
    /** 返回该编译文件的轻量顶层声明摘要；若当前文件形态需要完整反序列化则返回 `null`。 */
    fun compiledTopLevelSummary(): CjCompiledTopLevelSummary?
}

/**
 * 仓颉文件的抽象基类，实现了通用功能。
 * 此类为IntelliJ PSI结构中的仓颉语言文件提供核心实现。
 *
 * @param viewProvider 此文件的文件视图提供者
 * @param isCompiled 此文件是否是编译文件（例如，来自库）或源文件
 */
abstract class CjCommonFile(viewProvider: FileViewProvider, val isCompiled: Boolean) :
    PsiFileBase(viewProvider, CangJieLanguage),
    PsiNamedElement,
    CjDeclarationContainer,
    CjElement,
    CangJieFile {
    /**
     * 返回此文件的文件类型。
     *
     * 直接取 view provider 的类型，不再硬编码为 [CangJieFileType.INSTANCE]：
     * `.cj.d` 由 `CangJieDeclarationFileType` 承载，硬编码会让它自称是 `.cj` 文件，
     * 从而使 `psiFile.getFileType()` 与 `psiFile.viewProvider.fileType` 自相矛盾。
     * @return 该文件真实的文件类型
     */
    override fun getFileType(): FileType = viewProvider.fileType

    /**
     * 虚拟文件路径的缓存，避免重复计算。
     */
    @Volatile
    private var pathCached: String? = null
    /**
     * 保存 `customStubBuilder`，供仓颉 PSI流程读取节点结构或语义信息。
     */
    open val customStubBuilder: StubBuilder? get() = null

    /**
     * 缓存标志，指示此文件是否有顶级可调用元素。
     */
    @Volatile
    private var hasTopLevelCallables: Boolean? = null

    /**
     * 对齐 Kotlin `KtCommonFile.greenStub`：从平台的 stub/AST 产品二选一入口读取。
     * 已有 AST 时不为读取包名或声明头另建整树 stub；compiled 文件仍沿平台加载其实际 stub。
     */
    protected open val greenStub: CangJieFileStub?
        get() = stubTreeOrFileElement.first?.root?.let { it as CangJieFileStub }

    /**
     * 确定此文件是否包含任何顶级可调用声明。
     * 顶级可调用包括变量、命名函数和类型别名。
     *
     * @return 如果文件包含顶级可调用，则为true，否则为false
     */
    fun hasTopLevelCallables(): Boolean {
        hasTopLevelCallables?.let { return it }

        val result = declarations.any {
            (
                it is CjVariable<*> ||
                    it is CjNamedFunction ||
                    it is CjTypeAlias
                ) /* && !it.hasExpectModifier()*/
        }

        hasTopLevelCallables = result
        return result
    }

    /**
     * 返回虚拟文件的路径，使用缓存以提高性能。
     * @return 虚拟文件的路径
     */
    val virtualFilePath
        get(): String {
            pathCached?.let { return it }

            return virtualFile.path.also {
                pathCached = it
            }
        }

    /**
     * 通过完全限定名查找导入别名。
     *
     * @param fqName 要搜索的完全限定名
     * @return 如果找到导入别名，则返回该别名，否则返回null
     */
    fun findAliasByFqName(fqName: FqName): CjImportAlias? = findAliasesByFqName(fqName).firstOrNull()

    /** 同一声明可通过多个 alias 引入；搜索必须枚举全部匹配项。 */
    fun findAliasesByFqName(fqName: FqName): List<CjImportAlias> =
        importDirectivesItem.mapNotNull { item ->
            if (fqName == item.importedFqName) (item as? CjImportItem)?.alias else null
        }
    
    /**
     * 接受此文件的访问者。访问者模式实现的一部分。
     *
     * @param visitor 要接受的访问者
     * @param data 传递给访问者的附加数据
     * @return 访问者访问的结果
     */
    override fun <R, D> accept(visitor: CjVisitor<R, D>, data: D): R? {
        return visitor.visitCjCommonFile(this)
    }
    
    /**
     * 接受此文件所有子元素的访问者。
     *
     * @param visitor 要接受的访问者
     * @param data 传递给访问者的附加数据
     */
    override fun <D> acceptChildren(visitor: CjVisitor<Unit, D>, data: D) {
        CjPsiUtil.visitChildren(this, visitor, data)
    }
    
    /**
     * 接受PSI元素访问者。如果适用，委托给CjVisitor。
     *
     * @param visitor 要接受的访问者
     */
    override fun accept(visitor: PsiElementVisitor) {
        if (visitor is CjVisitor<*, *>) {
            @Suppress("UNCHECKED_CAST")
            accept(visitor as CjVisitor<Any?, Any?>, null as Any?)
        } else {
            visitor.visitFile(this)
        }
    }

    /**
     * 返回此文件的父目录。
     * @return 父目录
     */
    override fun getParent(): PsiDirectory? {
        return super.getParent()
    }

    /**
     * 返回此文件中的所有导入列表。
     * @return 导入列表的列表
     */
    protected open val importLists: List<CjImportList>
        get() = findChildrenByTypeOrClass(CjStubElementTypes.IMPORT_LIST, CjImportList::class.java).asList()

    /**
     * 确定此文件是否有任何导入别名。
     * 使用缓存以提高性能。
     *
     * @return 如果文件有导入别名，则为true，否则为false
     */
    internal fun hasImportAlias(): Boolean {
        val hasImportAlias = hasImportAlias
        if (hasImportAlias != null) return hasImportAlias

        val newValue = importLists.any(CjImportList::computeHasImportAlias)
        this.hasImportAlias = newValue
        return newValue
    }

    /**
     * 返回此文件的字符串表示。
     * @return 字符串表示
     */
    override fun toString(): String {
        return "CangJie File: $name"
    }

    /**
     * 将此文件作为CjElement返回。
     * @return 此文件
     */
    override fun getPsiOrParent(): CjElement = this
    
    /**
     * 返回此文件中的所有导入指令项。
     *
     * 新实现：从 CjImportDirective 的 importItems 中获取
     * @return 导入指令项的列表
     */
    open val importDirectivesItem: List<CjImportInfo>
        get() = importDirectives.flatMap { it.importItems }
    
    /**
     * 返回此文件中的所有导入指令。
     * @return 导入指令的列表
     */
    open val importDirectives: List<CjImportDirective>
        get() = importLists.flatMap { it.imports }

    /**
     * 将此文件作为CjFile返回。
     * @return 转换为CjFile的此文件
     */
    override fun getContainingCjFile(): CjFile = this as CjFile

    /**
     * 通过别名名称查找导入指令项。
     *
     * @param name 要搜索的别名名称
     * @return 如果找到导入指令项，则返回该项，否则返回null
     */
    fun findImportByAlias(name: String): CjImportInfo? {
        if (!hasImportAlias()) return null

        return importDirectivesItem.firstOrNull { name == it.aliasName }
    }

    /**
     * 查找特定类型或类的子元素。
     * 如果可用，则使用存根以提高性能。
     *
     * @param elementType 要搜索的元素类型
     * @param elementClass 要搜索的元素类
     * @return 匹配元素的数组
     */
    private fun <T : CjElementImplStub<out StubElement<*>>> findChildrenByTypeOrClass(
        elementType: CjPlaceHolderStubElementType<T>,
        elementClass: Class<T>,
    ): Array<out T> {
        val stub = stub
        if (stub != null) {
            val arrayFactory: ArrayFactory<T> = elementType.arrayFactory
            return stub.getChildrenByType(elementType, arrayFactory)
        }
        return findChildrenByClass(elementClass)
    }

    /**
     * 通过遍历PSI树返回完全限定的包名。
     * @return 完全限定的包名
     */
    val packageFqNameByTree: FqName
        get() = packageDirectiveByTree?.fqName ?: FqName.ROOT

    /**
     * 通过遍历PSI树返回包指令。
     * @return 如果找到包指令，则返回该指令，否则返回null
     */
    private val packageDirectiveByTree: CjPackageDirective?
        get() {
            val ast = node.findChildByType(CjNodeTypes.PACKAGE_DIRECTIVE)
            return if (ast != null) ast.psi as CjPackageDirective else null
        }

    /**
     * 返回此文件的存根。
     * @return 如果可用，则返回存根，否则返回null
     * @throws IllegalStateException 如果存根类型不正确
     */
    override fun getStub(): CangJieFileStub? {
        val stub = super.getStub()
        if (stub is CangJieFileStub?) {
            return stub
        }

        error("Illegal stub for CjFile: type=${this.javaClass}, stub=${stub!!.javaClass} name=$name")
    }


    /**
     * 返回此文件的包指令。
     * 如果可用，则使用存根以提高性能。
     *
     * @return 如果找到包指令，则返回该指令，否则返回null
     */
    val packageDirective: CjPackageDirective?
        get() {
            val stub = greenStub
            if (stub != null) {
                val packageDirectiveStub = stub.findChildStubByType(CjStubElementTypes.PACKAGE_DIRECTIVE)
                return packageDirectiveStub?.psi
            }
            return packageDirectiveByTree
        }

    /** 文件前导中的官方 `features` directive；它不属于 declarations。 */
    val featuresDirective: CjFeaturesDirective?
        get() {
            greenStub?.findChildStubByType(CjStubElementTypes.FEATURES_DIRECTIVE)?.psi?.let { return it }
            return node.findChildByType(CjNodeTypes.FEATURES_DIRECTIVE)?.psi as? CjFeaturesDirective
        }

    /**
     * 缓存标志，指示此文件是否有导入别名。
     */
    @Volatile
    private var hasImportAlias: Boolean? = null

    /**
     * 返回此文件中的所有声明。
     * 如果可用，则使用存根以提高性能。
     *
     * @return 声明的列表
     */
    override val declarations: List<CjDeclaration>
        get() {
            val stub = greenStub
            val packageChildren = stub?.childrenStubs?.map { it.psi } ?: children.toList()
            return buildList {
                for (child in packageChildren) {
                    when (child) {
                        is CjPackageDirective -> Unit
                        is CjForeignDirective -> child.body?.declarations?.let(::addAll)
                        // 顶层宏包装的声明在 PSI 上是 CjExpression 而不是 CjDeclaration，
                        // 必须按声明宏链解包，否则这类顶层声明会从文件声明列表中整体消失，
                        // 依赖"包内顶层声明名集合"的平台索引、作用域枚举与 ClassId 查询都会漏掉它们。
                        is CjMacroExpression -> child.unwrappedDeclaration?.let(::add)
                        is CjDeclaration -> add(child)
                    }
                }
            }
        }
    
    /**
     * 获取或设置此文件的完全限定包名。
     * 设置时，根据需要更新或创建包指令。
     */
    open var packageFqName: FqName
        get() = greenStub?.getPackageFqName() ?: packageFqNameByTree
        set(value) {
            val packageDirective = packageDirective
            if (packageDirective != null) {
                packageDirective.fqName = value
            } else {
                val newPackageDirective = CjPsiFactory(project).createPackageDirectiveIfNeeded(value) ?: return
                addAfter(newPackageDirective, null)
            }
        }

    /**
     * 返回此文件中的第一个导入列表。
     * @return 如果可用，则返回第一个导入列表，否则返回null
     */
    val importList: CjImportList?
        get() = importLists.firstOrNull()
}

/**
 * 仓颉文件的具体实现。
 * 此类表示仓颉语言中的文件。
 *
 * @param viewProvider 此文件的文件视图提供者
 * @param isCompiled 此文件是否是编译文件或源文件
 * @param isCodeFragment 此文件是否表示代码片段（例如，在草稿文件中）
 */
open class CjFile(viewProvider: FileViewProvider, isCompiled: Boolean = false, val isCodeFragment: Boolean = false) :
    CjCommonFile(viewProvider, isCompiled),
    CjSourceKindCarrier {

    // 新根事实由 TreeAspect 的实际事务完成通知发布；subtreeChanged 的重复缓存通知不清除已采用结果。

    /** 内容失效后不再向新片段提供旧解析结果；编译调用输入和既有片段 seed 保持独立。 */
    override fun onContentReload() {
        invalidatePsiSourceView()
        parsedLanguageModuleName = null
        parsedFileFacts = null
        parsedRoleSnapshot = null
        parsedRoleRegion = null
        super.onContentReload()
    }

    /** SDK 整文件重解析先设置 originalFile 再建立 AST；复制传入副本的配置，不越过其原文件链。 */
    override fun setOriginalFile(originalFile: PsiFile) {
        if (originalFile is CjFile) {
            cjmpParsingContext = originalFile.cjmpParsingContext
            parserLanguageModuleName = originalFile.parserLanguageModuleName
            parserSourceKind = originalFile.parserSourceKind
            putCopyableUserData(ROOT_PARSER_SEED_KEY, originalFile.getCopyableUserData(ROOT_PARSER_SEED_KEY))
        }
        super.setOriginalFile(originalFile)
    }

    /**
     * 文件种类。
     *
     * 由 view provider 的 FileType 推导，是"是否为声明文件"的**唯一真源**。
     *
     * 为什么是枚举而不是 `isDeclarationFile: Boolean`：
     * ① 种类是枚举，天然可扩展（[CjSourceKind] 含 `MACRO_CALL`）；
     * ② Boolean 版会把事实来源分裂成"构造参数 / FileType / 配置项"多处。
     */
    override val sourceKind: CjSourceKind
        get() = if (viewProvider.fileType is CangJieDeclarationFileType) {
            CjSourceKind.DECLARATION
        } else {
            CjSourceKind.SOURCE
        }

    /**
     * 兼容既有调用点的**派生**属性（不是独立事实，不得赋值）。
     * 派生自 [sourceKind]，因此永远与 FileType 一致。
     */
    val isDeclarationFile: Boolean get() = sourceKind.isDeclaration

    /**
     * 接受此文件的访问者。访问者模式实现的一部分。
     *
     * @param visitor 要接受的访问者
     * @param data 传递给访问者的附加数据
     * @return 访问者访问的结果
     */
    override fun <R, D> accept(visitor: CjVisitor<R, D>, data: D): R? =
        visitor.visitCjFile(this, data)



}

/**
 * 辅助函数，用于确定导入列表是否包含任何导入别名。
 * 遍历导入列表的子元素，查找具有别名的任何导入指令项。
 *
 * @return 如果导入列表包含任何导入别名，则为true，否则为false
 */
private fun CjImportList.computeHasImportAlias(): Boolean {
    // 需要检查 CjImportDirective 的子元素 CjImportItem
    var child: PsiElement? = firstChild
    while (child != null) {
        when (child) {
            is CjImportDirective -> {
                // 检查导入指令中的所有导入项
                if (child.importItems.any { it.alias != null }) return true
            }
        }
        child = child.nextSibling
    }
    return false
}
