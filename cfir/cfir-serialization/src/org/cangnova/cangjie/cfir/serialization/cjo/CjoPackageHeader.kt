package org.cangnova.cangjie.cfir.serialization.cjo

import PackageFormat.DeclInfo
import PackageFormat.DeclKind
import PackageFormat.EnumInfo
import PackageFormat.FuncInfo
import PackageFormat.ImportSpec
import PackageFormat.Package
import org.cangnova.cangjie.metadata.Attribute
import org.cangnova.cangjie.name.Name

/**
 * 轻量级 `.cjo` 包头信息。
 *
 * 仅提取反序列化阶段所需的稳定索引信息，不在这里构建完整 AST。
 */
class CjoPackageHeader(
    /** 完整包名，例如 `std.core`。 */
    val fullPkgName: String,
    /** 模块名。 */
    val moduleName: String,
    /** 导入包列表，顺序与官方 C++ `importedFullPackageNames` 一致。 */
    val imports: List<String>,
    /** package 中所有源文件名称，用于 decompiled facade / multifile 推导。 */
    val allFiles: List<String>,
    /** 文件级 import 条目，保留 public re-export 与 alias 信息。 */
    val fileImportEntries: List<CjoImportEntry>,
    /** 包类型（Normal/Macro/Foreign/Mock）。 */
    val kind: UByte,
    /** 包访问级别。 */
    val access: UByte,
    /** 顶层类/接口/结构体/枚举/类型别名名称集合。 */
    val topLevelClassNames: Set<Name>,
    /** 顶层函数/属性/变量名称集合。 */
    val topLevelCallableNames: Set<Name>,
    /**
     * cjo 格式版本（官方 `Package.cjoVersion`）。
     *
     * `null` 表示该 cjo 未声明格式版本——加载门按"缺版本即拒"处理（计划 §8.3）。
     */
    val cjoVersion: CjoModuleVersion?,
    /**
     * CJMP：内嵌的编译选项（官方 `Package.options`）；非 CJMP 来源为 `null`。
     */
    val options: CjoModuleOptionInfo?,
    /**
     * CJMP：文件级 features（官方 `FileInfo.feature`），键与 `allFiles` 条目同名。
     */
    val fileFeatures: Map<String, List<List<String>>>,
    /**
     * 该包是否携带 CJMP 内容。
     *
     * 判据（官方 common part cjo 特征）：带 options/fileFeatures，或任一声明带
     * `COMMON`/`FROM_COMMON_PART`/`SPECIFIC`/`COMMON_WITH_DEFAULT` 属性位。
     */
    val isCjmpCommonPart: Boolean,
    /**
     * `FullId.decl` 跨包引用键到 `allDecls` 索引的映射。
     *
     * 对齐官方 C++ 读取逻辑：
     * - 优先使用 `exportId`
     * - `exportId` 为空时回落到 `identifier`
     * - 成员声明同样允许通过该表被跨包定位
     */
    val fullIdReferenceKeyToIndex: Map<String, Int>,
    /** 顶层声明名到 `allDecls` 索引列表的映射。 */
    val topLevelNameToIndices: Map<String, List<Int>>,
    /** 顶层类样式声明名到 `allDecls` 索引列表的映射。 */
    val topLevelClassifierNameToIndices: Map<String, List<Int>>,
    /**
     * 顶层 extend 在 `allDecls` 中的索引列表。
     *
     * extend 是可导出的顶层声明，但它不是通过“声明名”被外部引用的。
     * 因此二进制装载不能依赖 `topLevelNameToIndices` 这类按 identifier 建的索引，
     * 否则匿名或无稳定名称的 extend 会在反序列化入口之前被跳过。
     */
    val topLevelExtendIndices: List<Int>,
    /** 按真实 enum body / ENUM_CONSTRUCTOR 位建立的包级名称索引，不物化任何 class-like。 */
    val promotedEnumConstructorNameToIndices: Map<String, List<Int>>,
    /** 物理顶层 callable 索引与 classifier / promoted constructor 索引分别保留角色。 */
    val topLevelCallableNameToIndices: Map<String, List<Int>>,
    /** 真实顶层 FuncDecl 且带官方 MACRO_FUNC 属性位的名称，包装函数不属于此集合。 */
    val topLevelMacroNames: Set<Name> = emptySet(),
    /** 同名宏的全部物理声明与真实参数个数；缺少签名槽位时保留 null 供 resolver 诊断。 */
    val topLevelMacroSignatures: Map<Name, List<CjoMacroSignature>> = emptyMap(),
) {
    /** 面向 decompiled 文本展示的 import 片段列表，优先使用结构化 file import 信息。 */
    val decompiledImportTexts: List<String>
        get() = if (fileImportEntries.isNotEmpty()) {
            fileImportEntries.map(CjoImportEntry::renderForDecompiledText)
        } else {
            imports
        }

    companion object {
        /** 能作为顶层 classifier 名称导出的声明种类。 */
        private val CLASSIFIER_KINDS = setOf(
            DeclKind.ClassDecl,
            DeclKind.InterfaceDecl,
            DeclKind.StructDecl,
            DeclKind.EnumDecl,
            DeclKind.TypeAliasDecl,
            DeclKind.BuiltInDecl,
        )

        /** 能作为顶层 callable 名称导出的声明种类。 */
        private val CALLABLE_KINDS = setOf(
            DeclKind.FuncDecl,
            DeclKind.PropDecl,
            DeclKind.VarDecl,
        )

        /**
         * 从 FlatBuffers [Package] 中提取轻量包头。
         *
         * 这里只建立包名、导入、顶层声明名称和跨包引用索引，不反序列化声明体。
         */
        fun fromPackage(pkg: Package): CjoPackageHeader {
            val fullPkgName = pkg.fullPkgName ?: ""
            val moduleName = pkg.moduleName ?: ""
            val imports = (0 until pkg.importsLength).map { pkg.imports(it) ?: "" }
            val allFiles = (0 until pkg.allFilesLength)
                .map { pkg.allFiles(it) ?: "" }
                .filter(String::isNotBlank)
            val fileImportEntries = linkedMapOf<String, CjoImportEntry>()
            for (fileIndex in 0 until pkg.allFileImportsLength) {
                val importsOfFile = pkg.allFileImports(fileIndex) ?: continue
                for (importIndex in 0 until importsOfFile.importSpecsLength) {
                    val importSpec = importsOfFile.importSpecs(importIndex) ?: continue
                    val entry = CjoImportEntry.fromImportSpec(importSpec)
                    fileImportEntries.putIfAbsent(entry.renderForDecompiledText(), entry)
                }
            }
            val cjoVersion = pkg.cjoVersion?.let { version ->
                CjoModuleVersion(version.majorNum, version.minorNum, version.patchNum)
            }
            val options = pkg.options?.let { option ->
                CjoModuleOptionInfo(debug = option.debug, optLevel = option.optimizationLevel)
            }
            val fileFeatures = linkedMapOf<String, List<List<String>>>()
            for (fileIndex in 0 until pkg.allFileInfoLength) {
                val info = pkg.allFileInfo(fileIndex) ?: continue
                val directive = info.feature ?: continue
                val fileName = if (fileIndex < pkg.allFilesLength) pkg.allFiles(fileIndex) else null
                if (fileName.isNullOrBlank()) continue
                val features = buildList {
                    val featureSet = directive.featuresSet ?: return@buildList
                    for (featureIndex in 0 until featureSet.featuresLength) {
                        val feature = featureSet.features(featureIndex) ?: continue
                        val identifiers = buildList {
                            for (identifierIndex in 0 until feature.identifiersLength) {
                                feature.identifiers(identifierIndex)?.let(::add)
                            }
                        }
                        add(identifiers)
                    }
                }
                fileFeatures[fileName] = features
            }
            var hasCjmpAttributes = false
            val classNames = mutableSetOf<Name>()
            val callableNames = mutableSetOf<Name>()
            val macroNames = mutableSetOf<Name>()
            val macroSignatures = linkedMapOf<Name, MutableList<CjoMacroSignature>>()
            val fullIdReferenceKeyToIndex = linkedMapOf<String, Int>()
            val nameToIndices = linkedMapOf<String, MutableList<Int>>()
            val classifierNameToIndices = linkedMapOf<String, MutableList<Int>>()
            val topLevelExtendIndices = mutableListOf<Int>()
            val enumConstructorNameToIndices = linkedMapOf<String, MutableList<Int>>()
            val callableNameToIndices = linkedMapOf<String, MutableList<Int>>()

            for (index in 0 until pkg.allDeclsLength) {
                val decl = pkg.allDecls(index) ?: continue
                val identifier = decl.identifier?.takeIf { it.isNotBlank() }
                val fullIdReferenceKey = CjoFullIdReferenceKey.fromDeclaration(decl)

                if (!hasCjmpAttributes && declHasCjmpAttributes(decl)) {
                    hasCjmpAttributes = true
                }

                if (decl.kind != DeclKind.ExtendDecl && fullIdReferenceKey != null) {
                    fullIdReferenceKeyToIndex.putIfAbsent(fullIdReferenceKey, index)
                }

                if (!decl.isTopLevel) continue

                if (decl.kind == DeclKind.ExtendDecl) {
                    topLevelExtendIndices += index
                }

                if (decl.kind == DeclKind.EnumDecl) {
                    check(decl.infoType == DeclInfo.EnumInfo) { "EnumDecl has no EnumInfo" }
                    val info = checkNotNull(decl.info(EnumInfo()) as? EnumInfo)
                    val bit = Attribute.ENUM_CONSTRUCTOR.ordinal
                    for (member in 0 until info.bodyLength) {
                        val raw = info.body(member)
                        check(raw != 0u && raw != UInt.MAX_VALUE && raw <= pkg.allDeclsLength.toUInt())
                        val memberIndex = raw.toInt() - 1
                        val child = checkNotNull(pkg.allDecls(memberIndex))
                        val isConstructor = bit / 64 < child.attributesLength &&
                            (child.attributes(bit / 64) and (1uL shl (bit % 64))) != 0uL
                        if (!isConstructor) continue
                        val constructorName = checkNotNull(child.identifier).also { check(it.isNotBlank()) }
                        enumConstructorNameToIndices.getOrPut(constructorName) { mutableListOf() }.add(memberIndex)
                        callableNames += Name.identifier(constructorName)
                    }
                }

                if (identifier == null) continue

                val kind = decl.kind
                val name = Name.identifier(identifier)
                val macroBit = Attribute.MACRO_FUNC.ordinal
                if (kind == DeclKind.FuncDecl && macroBit / 64 < decl.attributesLength &&
                    (decl.attributes(macroBit / 64) and (1uL shl (macroBit % 64))) != 0uL
                ) {
                    macroNames += name
                    val function = if (decl.infoType == DeclInfo.FuncInfo) decl.info(FuncInfo()) as? FuncInfo else null
                    val parameterCount =
                        function
                            ?.funcBody
                            ?.takeIf { it.paramListsLength > 0 }
                            ?.paramLists(0)
                            ?.paramsLength
                    macroSignatures.getOrPut(name) { mutableListOf() }.add(CjoMacroSignature(index, parameterCount))
                }

                if (kind in CLASSIFIER_KINDS) {
                    classNames += name
                    classifierNameToIndices.getOrPut(identifier) { mutableListOf() }.add(index)
                } else if (kind in CALLABLE_KINDS) {
                    callableNames += name
                    callableNameToIndices.getOrPut(identifier) { mutableListOf() }.add(index)
                }

                nameToIndices.getOrPut(identifier) { mutableListOf() }.add(index)
            }

            return CjoPackageHeader(
                fullPkgName = fullPkgName,
                moduleName = moduleName,
                imports = imports,
                allFiles = allFiles,
                fileImportEntries = fileImportEntries.values.toList(),
                cjoVersion = cjoVersion,
                options = options,
                fileFeatures = fileFeatures,
                isCjmpCommonPart = hasCjmpAttributes || options != null || fileFeatures.isNotEmpty(),
                kind = pkg.kind,
                access = pkg.access,
                topLevelClassNames = classNames,
                topLevelCallableNames = callableNames,
                fullIdReferenceKeyToIndex = fullIdReferenceKeyToIndex,
                topLevelNameToIndices = nameToIndices,
                topLevelClassifierNameToIndices = classifierNameToIndices,
                topLevelExtendIndices = topLevelExtendIndices,
                promotedEnumConstructorNameToIndices = enumConstructorNameToIndices,
                topLevelCallableNameToIndices = callableNameToIndices,
                topLevelMacroNames = macroNames,
                topLevelMacroSignatures = macroSignatures,
            )
        }
    }
}

/** 宏声明身份按所属 CJO 的物理索引保留；同名同参数个数的不同声明也不能合并。 */
data class CjoMacroSignature(
    val declarationIndex: Int,
    val parameterCount: Int?,
)

/**
 * `.cjo` 文件中的单条 import 规格。
 *
 * 该结构保留前缀路径、成员名、alias 与 re-export 标志，用于 decompiled 文本和导出名称解析。
 */
data class CjoImportEntry(
    /** import 的包路径或限定名前缀。 */
    val prefixPaths: List<String>,
    /** import 的成员名；all-under import 使用 `*`。 */
    val identifier: String,
    /** `as` 后的别名，没有 alias 时为 null。 */
    val aliasName: String?,
    /** 是否为 `.*` all-under import。 */
    val isAllUnder: Boolean,
    /** 是否使用 `::` 连接首段路径。 */
    val hasDoubleColon: Boolean,
    /** 是否为 declaration import；只有 declaration import 才能参与 public re-export。 */
    val isDecl: Boolean,
    /** 是否带隐式导出标记。 */
    val withImplicitExport: Boolean,
) {
    /**
     * 仅返回“可作为逻辑导入目标”的路径主体。
     *
     * 对 all-under import，这里故意不带 `.*`，便于上层投影到
     * `ImportItemInfo(importedFqName, isAllUnder, alias)` 这类结构化表示。
     */
    fun renderImportedPath(): String {
        return buildString {
            prefixPaths.forEachIndexed { index, path ->
                append(path)
                if (isAllUnder && index == prefixPaths.lastIndex) return@forEachIndexed
                if (index == 0 && hasDoubleColon) {
                    append("::")
                } else {
                    append(".")
                }
            }
            if (!isAllUnder) {
                append(identifier)
            }
        }
    }

    /**
     * 返回用于 decompiled 文本展示的完整 import 文本片段。
     */
    fun renderForDecompiledText(): String {
        return buildString {
            append(renderImportedPath())
            if (isAllUnder) {
                append(".*")
            }
            aliasName?.takeIf(String::isNotBlank)?.let { alias ->
                append(" as ")
                append(alias)
            }
        }
    }

    companion object {
        /** 从 FlatBuffers [ImportSpec] 转换为结构化 [CjoImportEntry]。 */
        fun fromImportSpec(importSpec: ImportSpec): CjoImportEntry {
            val prefixPaths = (0 until importSpec.prefixPathsLength)
                .map { prefixIndex -> importSpec.prefixPaths(prefixIndex) ?: "" }
                .filter(String::isNotBlank)
            val identifier = importSpec.identifier ?: ""
            val aliasName = importSpec.asIdentifier?.takeIf(String::isNotBlank)
            return CjoImportEntry(
                prefixPaths = prefixPaths,
                identifier = identifier,
                aliasName = aliasName,
                isAllUnder = identifier == "*",
                hasDoubleColon = importSpec.hasDoubleColon,
                isDecl = importSpec.isDecl,
                withImplicitExport = importSpec.withImplicitExport,
            )
        }
    }
}

/**
 * 声明是否带 CJMP 属性位（官方 `Attribute::COMMON / FROM_COMMON_PART / SPECIFIC /
 * COMMON_WITH_DEFAULT`）。
 *
 * 位下标使用官方 AST AttributePack 布局（见 `CfirDeclDeserializer.AttrBit`）。
 */
private fun declHasCjmpAttributes(decl: PackageFormat.Decl): Boolean {
    val cjmpBits = intArrayOf(
        Attribute.COMMON.ordinal,
        Attribute.FROM_COMMON_PART.ordinal,
        Attribute.SPECIFIC.ordinal,
        Attribute.COMMON_WITH_DEFAULT.ordinal,
    )
    for (wordIndex in 0 until decl.attributesLength) {
        val word = decl.attributes(wordIndex)
        for (bit in cjmpBits) {
            if (wordIndex == bit / 64 && (word shr (bit % 64)) and 1uL == 1uL) return true
        }
    }
    return false
}

/** `.cjo` 包内记录的格式版本（官方 `Package.cjoVersion`）。 */
data class CjoModuleVersion(
    /** 主版本。 */
    val major: UByte,
    /** 次版本。 */
    val minor: UByte,
    /** 修订版本。 */
    val patch: UByte,
) {
    override fun toString(): String = "$major.$minor.$patch"
}

/** `.cjo` 包内记录的编译选项（官方 `Package.options`）。 */
data class CjoModuleOptionInfo(
    /** 官方 `Option::debug`。 */
    val debug: Boolean,
    /** 官方优化级别序号（O0=0, O1=1, O2=2, O3=3, Os=4, Oz=5）。 */
    val optLevel: UByte,
)
