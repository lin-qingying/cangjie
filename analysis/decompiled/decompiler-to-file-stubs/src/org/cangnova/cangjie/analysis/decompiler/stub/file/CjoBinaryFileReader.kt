package org.cangnova.cangjie.analysis.decompiler.stub.file

import PackageFormat.Decl
import PackageFormat.DeclInfo
import PackageFormat.DeclKind
import PackageFormat.EnumInfo
import PackageFormat.PackageKind
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.vfs.VirtualFile
import org.cangnova.cangjie.cfir.serialization.CjoConstants
import org.cangnova.cangjie.lang.declarations.CangJieBuiltInFileType
import org.cangnova.cangjie.metadata.Attribute
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummary
import org.cangnova.cangjie.utils.exceptions.shouldIjPlatformExceptionBeRethrown
import java.nio.ByteBuffer
import java.util.Collections
import PackageFormat.Package as CjoPackage

private val LOG = logger<CjoBinaryFileReader>()

/**
 * `.cjo` 反编译文件的轻量头部事实快照。
 *
 * 一次 FlatBuffers 头部读取同时产出包名与顶层声明名称摘要，避免包名查询与
 * declaration provider 名称查询重复读取 `.cjo` 字节或被迫触发完整 CFIR 反序列化。
 */
data class CjoDecompiledHeaderFacts(
    /** `.cjo` 承载的包名；版本不兼容时为 [FqName.ROOT]，包名为空时为 `null`。 */
    val packageFqName: FqName?,
    /** 顶层声明名称与 extend 存在性摘要；遇到需要完整反序列化才能确定的形态时为 `null`。 */
    val topLevelSummary: CjCompiledTopLevelSummary?,
)

/**
 * `.cjo` 二进制轻量读取工具。
 *
 * 这里只承载反编译框架四层都会复用的“头部级能力”，
 * 避免 package 识别和版本判断在 file-stubs / psi / binary decompiler 文本链路中各写一套。
 */
object CjoBinaryFileReader {
    /**
     * 从 `.cjo` 二进制文件头中读取包全限定名。
     *
     * 该方法只做轻量级 header 解析，不构造完整的反编译 stub 树；当文件类型不是仓颉二进制、
     * 内容无法按 package flatbuffer 读取，或包名为空时返回 `null`，由调用方继续走其它索引路径。
     *
     * 四条返回 `null` 的输入路径各留一条 warn 日志：头部读失败此前被 `getOrNull` 静默吞掉，
     * 调用方只能看到一个与“文件不是 `.cjo`”无法区分的 `null`。控制流异常（取消、索引未就绪）
     * 不属于失败输入，必须原样重抛。
     */
    fun readPackageFqName(binaryFile: VirtualFile): FqName? =
        readPackageFqName(binaryFile) { binaryFile.contentsToByteArray() }

    /** FileContent 的包名与后续 body 必须消费同一字节快照。 */
    fun readPackageFqName(binaryFile: VirtualFile, content: ByteArray): FqName? =
        readPackageFqName(binaryFile) { content }

    /**
     * 为反编译 PSI 文件一次性读取轻量包名与顶层声明摘要：只解析 FlatBuffers 文件头与顶层声明目录，
     * 不触发完整 CFIR 反序列化、stub 树构建或反编译文本渲染。
     *
     * 版本不兼容时返回 `packageFqName = FqName.ROOT` 与 [CjCompiledTopLevelSummary.EMPTY]，
     * 与 `CangJieFileStubImpl.forInvalid(...)` 保持一致。
     */
    fun readDecompiledHeaderFacts(binaryFile: VirtualFile): CjoDecompiledHeaderFacts? {
        if (!isCjoBinaryFile(binaryFile)) return null
        val pkg: CjoPackage =
            try {
                CjoPackage.getRootAsPackage(ByteBuffer.wrap(binaryFile.contentsToByteArray(false)))
            } catch (t: Throwable) {
                if (shouldIjPlatformExceptionBeRethrown(t)) throw t
                LOG.warn(
                    "CangJie `.cjo` header read failed: path=${binaryFile.path}, ${t.javaClass.name}: ${t.message}",
                    t,
                )
                return null
            } ?: return null
        if (!isSupportedVersion(pkg)) {
            return CjoDecompiledHeaderFacts(FqName.ROOT, CjCompiledTopLevelSummary.EMPTY)
        }
        val fullPkgName = pkg.fullPkgName
        val packageFqName = if (fullPkgName.isNullOrBlank()) null else FqName(fullPkgName)
        return CjoDecompiledHeaderFacts(
            packageFqName = packageFqName,
            topLevelSummary = extractTopLevelSummary(pkg),
        )
    }

    /**
     * 为反编译 PSI 文件读取轻量包名：只解析 FlatBuffers 文件头，不触发 stub 构建或反编译文本渲染。
     *
     * 版本不兼容时返回 [FqName.ROOT]，与 `CangJieFileStubImpl.forInvalid(...).getPackageFqName()` 保持一致。
     */
    fun readDecompiledPackageFqName(binaryFile: VirtualFile): FqName? = readDecompiledHeaderFacts(binaryFile)?.packageFqName

    /**
     * 直接从 FlatBuffers [CjoPackage] 顶层声明目录提取名称摘要，与 `CjoFileStubBuilder` 语义保持严格一致。
     *
     * 仅扫描 `isTopLevel == true` 的声明头，不解析任何类型引用、跨包 FullId 或函数体；
     * 遇到需要完整反序列化才能确定绑定名的形态（如顶层 `VarWithPatternDecl` 或带特殊属性的顶层函数）
     * 时保守返回 `null`，由调用方回退到完整 stub 索引。
     */
    private fun extractTopLevelSummary(pkg: CjoPackage): CjCompiledTopLevelSummary? {
        val classLikeNames = linkedSetOf<Name>()
        val callableNames = linkedSetOf<Name>()
        val enumConstructorNames = linkedSetOf<Name>()
        var hasTopLevelExtends = false
        val declCount = pkg.allDeclsLength

        for (index in 0 until declCount) {
            val decl = pkg.allDecls(index) ?: continue
            if (!decl.isTopLevel) continue

            val kind = decl.kind
            if (kind == DeclKind.ExtendDecl) {
                hasTopLevelExtends = true
                continue
            }

            val identifier = decl.identifier?.takeIf { it.isNotBlank() } ?: continue
            when (kind) {
                DeclKind.ClassDecl,
                DeclKind.InterfaceDecl,
                DeclKind.StructDecl,
                DeclKind.TypeAliasDecl,
                -> {
                    classLikeNames += Name.identifier(identifier)
                }

                DeclKind.EnumDecl -> {
                    classLikeNames += Name.identifier(identifier)
                    if (decl.infoType != DeclInfo.EnumInfo) return null
                    val info = decl.info(EnumInfo()) as? EnumInfo ?: return null
                    for (member in 0 until info.bodyLength) {
                        val raw = info.body(member)
                        if (raw == 0u || raw == UInt.MAX_VALUE || raw > declCount.toUInt()) return null
                        val child = pkg.allDecls(raw.toInt() - 1) ?: return null
                        if (!hasAttribute(child, Attribute.ENUM_CONSTRUCTOR)) continue
                        val ctorName = child.identifier?.takeIf { it.isNotBlank() } ?: return null
                        enumConstructorNames += Name.identifier(ctorName)
                    }
                }

                DeclKind.FuncDecl -> {
                    if (
                        hasAttribute(decl, Attribute.OPERATOR) ||
                        hasAttribute(decl, Attribute.FINALIZER) ||
                        hasAttribute(decl, Attribute.CONSTRUCTOR) ||
                        hasAttribute(decl, Attribute.PRIMARY_CONSTRUCTOR) ||
                        hasAttribute(decl, Attribute.ENUM_CONSTRUCTOR)
                    ) {
                        return null
                    }
                    callableNames += Name.identifier(identifier)
                }

                DeclKind.PropDecl -> {
                    callableNames += Name.identifier(identifier)
                }

                DeclKind.VarDecl -> {
                    if (hasAttribute(decl, Attribute.ENUM_CONSTRUCTOR)) return null
                    callableNames += Name.identifier(identifier)
                }

                DeclKind.VarWithPatternDecl -> {
                    return null
                }

                DeclKind.BuiltInDecl,
                DeclKind.GenericParamDecl,
                DeclKind.FuncParam,
                DeclKind.ThisParam,
                DeclKind.InvalidDecl,
                -> {
                    Unit
                }

                else -> {
                    return null
                }
            }
        }

        return CjCompiledTopLevelSummary(
            classLikeNames = Collections.unmodifiableSet(classLikeNames),
            callableNames = Collections.unmodifiableSet(callableNames),
            enumConstructorNames = Collections.unmodifiableSet(enumConstructorNames),
            hasTopLevelExtends = hasTopLevelExtends,
            isMacroPackage = pkg.kind == PackageKind.Macro,
        )
    }

    private fun hasAttribute(
        decl: Decl,
        attribute: Attribute,
    ): Boolean {
        val bit = attribute.ordinal
        val wordIndex = bit / 64
        return wordIndex < decl.attributesLength &&
            (decl.attributes(wordIndex) and (1uL shl (bit % 64))) != 0uL
    }

    private fun readPackageFqName(binaryFile: VirtualFile, content: () -> ByteArray): FqName? {
        if (!isCjoBinaryFile(binaryFile)) {
            LOG.warn("CangJie `.cjo` header read skipped: not a CangJie binary file, path=${binaryFile.path}")
            return null
        }

        val pkg: CjoPackage? = try {
            CjoPackage.getRootAsPackage(ByteBuffer.wrap(content()))
        } catch (t: Throwable) {
            if (shouldIjPlatformExceptionBeRethrown(t)) throw t

            LOG.warn(
                "CangJie `.cjo` header read failed: path=${binaryFile.path}, ${t.javaClass.name}: ${t.message}",
                t,
            )
            return null
        }

        if (pkg == null) {
            LOG.warn("CangJie `.cjo` header read produced no package root: path=${binaryFile.path}")
            return null
        }

        val fullPkgName = pkg.fullPkgName
        if (fullPkgName.isNullOrBlank()) {
            LOG.warn("CangJie `.cjo` header carries an empty package name: path=${binaryFile.path}")
            return null
        }

        return FqName(fullPkgName)
    }

    /**
     * 判断 `.cjo` 包的序列化版本是否可由当前反编译器读取。
     *
     * 没有显式版本信息的旧产物按兼容处理；存在版本号时仅接受不高于当前
     * [CjoConstants] 的 major/minor/patch 组合，避免新格式被旧读取器误解释。
     */
    fun isSupportedVersion(pkg: CjoPackage): Boolean {
        val version = pkg.cjoVersion ?: return true
        val targetMajor = version.majorNum.toUInt().toInt()
        val targetMinor = version.minorNum.toUInt().toInt()
        val targetPatch = version.patchNum.toUInt().toInt()
        return when {
            targetMajor != CjoConstants.VERSION_MAJOR -> targetMajor < CjoConstants.VERSION_MAJOR
            targetMinor != CjoConstants.VERSION_MINOR -> targetMinor < CjoConstants.VERSION_MINOR
            else -> targetPatch <= CjoConstants.VERSION_PATCH
        }
    }

    /**
     * 判断虚拟文件是否应被仓颉 `.cjo` 反编译链路处理。
     *
     * 这里同时检查 IntelliJ file type 和默认扩展名，用来覆盖文件类型尚未完成注册、
     * 但扩展名已经明确指向仓颉内建二进制的场景。
     */
    fun isCjoBinaryFile(binaryFile: VirtualFile): Boolean {
        return binaryFile.fileType == CangJieBuiltInFileType ||
            binaryFile.extension.equals(CangJieBuiltInFileType.defaultExtension, ignoreCase = true)
    }
}
