package org.cangnova.cangjie.cfir.resolve.providers.macro

import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.resolve.providers.isReexportingSourceImport
import org.cangnova.cangjie.cfir.resolve.providers.reexportInfoOrNull
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * 单条宏定义索引项。
 *
 * 一个 [MacroDefinitionEntry] 描述 "在哪个包下有一个叫这个名字的宏"。
 * `source` 标识来源类别，决定该 entry 是否能作为合法的宏调用查找目标
 * （baseline 第 4 节："合法宏调用目标来自 imported macro package / macro artifact / builtins"）。
 *
 * @property packageFqName 宏在调用方可见的包路径。
 * @property name 宏在调用方可见的名称。
 * @property executablePackageFqName executor 实际调用的宏定义包路径。
 * @property executableName executor 实际调用的宏定义名称。
 * @property source entry 来源类别。
 * @property declaration 源码宏声明，仅 source package entry 使用。
 * @property libPath 动态 macro 库路径。
 * @property executorAbi executor ABI 版本。
 * @property artifactSignature 宏 artifact 稳定签名。
 * @property cjoHash `.cjo` 内容 hash。
 * @property dynamicLibHash 动态库内容 hash。
 * @property dependenciesArtifactHash 依赖产物内容 hash 聚合。
 * @property resolverAlgorithmVersion artifact resolver 算法版本。
 * @property supportsForcedKind 是否支持 `@!` 强制形式。
 * @property supportsPlainAttrOverload 是否支持无括号 attr 调用形态。
 */
data class MacroDefinitionEntry(
    /** 宏所在包的完整路径；builtin 没有归属包时为 [FqName.ROOT]。 */
    val packageFqName: FqName,
    /** 宏名（与 `@<name>` / `@<name>()` 调用形式一致）。 */
    val name: Name,
    /**
     * 宏真实定义所在包。
     *
     * 对 `public import` / alias 重导出的宏，lookup 仍然使用 [packageFqName] + [name]，
     * 但 executor 必须按真实宏定义包去构造 wrapper 方法名和 packageName。
     */
    val executablePackageFqName: FqName = packageFqName,
    /**
     * 宏真实定义名。
     *
     * 对 alias 重导出，源码可见名与真实定义名可能不同；`MacroCallInfo.idName`
     * 保持源码可见名，而 `methodName` 必须使用这里的真实定义名。
     */
    val executableName: Name = name,
    /** Entry 来源类别。 */
    val source: Source,
    /**
     * 关联的源码 [CfirMacroDeclaration]；仅 [Source.SOURCE_PACKAGE] 时非空。
     *
     * baseline 强约束：source `CfirMacroDeclaration` 只进入 [MacroSymbolIndex]，
     * **不**进入 source final provider —— 因此该字段只在构造期使用。
     */
    val declaration: CfirMacroDeclaration? = null,
    /** 当 entry 来自动态 macro 库时，库文件路径；其他情况为 null。 */
    val libPath: String? = null,
    /** 该 entry 对应的 executor ABI 版本（baseline 第 11 节 cache key 之一）。 */
    val executorAbi: String? = null,
    /** 该 entry 所属宏 artifact 的稳定签名；由 resolver/orchestration 提供或由路径内容 hash 合成。 */
    val artifactSignature: String? = null,
    /** `.cjo` 内容 hash；宏定义元数据变化必须触发 cache 失效。 */
    val cjoHash: String? = null,
    /** 动态库内容 hash；运行产物变化必须触发 cache 失效。 */
    val dynamicLibHash: String? = null,
    /** 依赖产物内容 hash 聚合；宏依赖变化必须触发 cache 失效。 */
    val dependenciesArtifactHash: String? = null,
    /** 产生该 entry 的 artifact resolver 算法版本。 */
    val resolverAlgorithmVersion: Int? = null,
    /** 若该宏支持 `@!` 强制形式则为 true（baseline 第 8 节 / 第 12 节 Batch 5）。 */
    val supportsForcedKind: Boolean = false,
    /** 若该宏支持 `plain-attr overload`（无括号 attr 形式），则为 true。 */
    val supportsPlainAttrOverload: Boolean = false,
    /** 普通抽象宏默认一个 Tokens 参数；源声明和 CJO 入口必须提供实际参数个数。 */
    val parameterCount: Int = 1,
    /** 实际 CJO 宏声明的物理身份；同名同形态的不同声明不得折叠成一个目标。 */
    val declarationIdentity: String? = null,
) {
    /** Macro definition entry 的来源分类。 */
    enum class Source {
        /** 由本次 build 中的源包内 `macro func ...` / `macro Name` 提供。不能作为合法宏调用目标。 */
        SOURCE_PACKAGE,

        /** 通过 `.cjo` 反序列化得到的库宏。 */
        LIBRARY,

        /** 共享库 / `std.core` 等基础库提供的宏。 */
        SHARED_BUILTIN,

        /** 与本次 build 关联的独立 macro artifact（动态库 / 包二进制）。 */
        MACRO_ARTIFACT,

        /** evaluator 内建宏：`sourcePackage` / `sourceFile` / `sourceLine` 等。 */
        BUILTIN_MACRO,
    }

    /** 调用方可见的宏全限定名。 */
    val fqName: FqName get() = if (packageFqName.isRoot) FqName.topLevel(name) else packageFqName.child(name)

    /** executor 实际调用的宏全限定名。 */
    val executableFqName: FqName
        get() = if (executablePackageFqName.isRoot) {
            FqName.topLevel(executableName)
        } else {
            executablePackageFqName.child(executableName)
        }
}

/**
 * Macro 构造期符号索引（baseline 第 4 节）。
 *
 * 用于解决"宏解析前 source provider 必须为空、但解析仍需查到宏定义"的矛盾：
 * - 源包内的 macro 声明会被收集到本索引（[Source.SOURCE_PACKAGE]），用于
 *   "同包 macro def + call" 诊断，但**不**作为合法 lookup 目标；
 * - 通过 import 引入的 library / artifact / shared / builtin 宏，作为合法 lookup 目标。
 *
 * 该索引完全离线（不读取 [org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl]），
 * 因此满足 baseline 硬性边界 #2（construction 前 source provider 必为空）。
 *
 * @property sourceEntries 源包内宏定义条目。
 * @property foreignEntriesByName 可合法 lookup 的宏定义短名索引。
 * @property foreignEntriesByFqName 可合法 lookup 的宏定义 FQN 索引。
 */
class MacroSymbolIndex internal constructor(
    /** 源包内宏定义条目。 */
    private val sourceEntries: List<MacroDefinitionEntry>,
    /** 可合法 lookup 的宏定义短名索引。 */
    private val foreignEntriesByName: Map<Name, List<MacroDefinitionEntry>>,
    /** 可合法 lookup 的宏定义 FQN 索引。 */
    private val foreignEntriesByFqName: Map<FqName, MacroDefinitionEntry>,
) {
    /** 不变的声明索引一次建表；文件级导入绑定按包/名称查询，避免重复扫描全部外部宏。 */
    private val foreignCandidatesByFqName = foreignEntriesByName.values.flatten().groupBy(MacroDefinitionEntry::fqName)
    private val foreignEntriesByPackage = foreignEntriesByName.values.flatten().groupBy(MacroDefinitionEntry::packageFqName)

    /** 源包内宏定义条目（不能作为合法 lookup 目标）。 */
    val sources: List<MacroDefinitionEntry> get() = sourceEntries

    /** 所有可作为合法 lookup 目标的条目。 */
    val foreigns: List<MacroDefinitionEntry>
        get() = foreignEntriesByName.values.flatten()

    /**
     * 是否存在与 [name] 同名、且与 [callPackage] 同包的源宏定义？
     *
     * 这是 baseline 第 4 节"官方同包 macro def/call 禁止"的判定函数。
     */
    fun samePackageMacroDef(
        callPackage: FqName,
        name: Name,
    ): MacroDefinitionEntry? = sourceEntries.firstOrNull { it.packageFqName == callPackage && it.name == name }

    /** 查找全限定名匹配的合法宏定义。 */
    fun lookupByFqName(fqName: FqName): MacroDefinitionEntry? = foreignEntriesByFqName[fqName]

    /** 保留同一可见名的全部真实声明和调用形态，供唯一候选选择使用。 */
    fun lookupCandidatesByFqName(fqName: FqName): List<MacroDefinitionEntry> = foreignCandidatesByFqName[fqName].orEmpty()

    /** 查询单个导入包的宏声明，不访问模块中其它包。 */
    fun lookupByPackage(packageFqName: FqName): List<MacroDefinitionEntry> = foreignEntriesByPackage[packageFqName].orEmpty()

    /** 仅按短名查找；alias / wildcard import 由 [MacroResolutionContext] 解析后调用此入口。 */
    fun lookupByShortName(name: Name): List<MacroDefinitionEntry> = foreignEntriesByName[name].orEmpty()

    /** 空 macro symbol index。 */
    companion object {
        /** 不包含 source 或 foreign 宏定义的空索引实例。 */
        val EMPTY: MacroSymbolIndex = MacroSymbolIndex(emptyList(), emptyMap(), emptyMap())
    }
}

/**
 * Builtin macro registry —— 由 evaluator 内建生成的宏。
 *
 * 注意 baseline 第 8 节："builtin macro（sourcePackage / sourceFile / sourceLine）
 * 由 evaluator 内建生成 tokens，不走 dynamic lib / external executor"。
 */
object BuiltinMacroRegistry {
    /** 返回当前源码包名的内建宏名。 */
    val sourcePackage: Name = Name.identifier("sourcePackage")

    /** 返回当前源码文件名的内建宏名。 */
    val sourceFile: Name = Name.identifier("sourceFile")

    /** 返回当前源码行号的内建宏名。 */
    val sourceLine: Name = Name.identifier("sourceLine")

    /** 所有内建 macro 名称，按稳定注册顺序排列。 */
    val all: List<Name> = listOf(sourcePackage, sourceFile, sourceLine)
}

/**
 * 构造 [MacroSymbolIndex]：
 *
 * - 从 [pre] 的所有 raw 文件中收集 source [CfirMacroDeclaration]；
 * - 将源宏包自身的 public macro 声明与 public/protected import 重导出投影为可查宏 API；
 * - 合并 [libraryDefinitions] / [sharedBuiltinDefinitions] / [macroArtifactDefinitions]
 *   作为合法 lookup 目标；
 * - 注册 [builtinMacros] 作为内建 evaluator 入口。
 *
 * 该入口禁止读取 source final provider，函数内部也不会触碰
 * [org.cangnova.cangjie.cfir.resolve.providers.CfirProviderImpl] 的任何状态。
 *
 * @param pre pre-macro raw build 结果。
 * @param libraryDefinitions 从普通库反序列化得到的宏定义。
 * @param sharedBuiltinDefinitions 共享基础库提供的宏定义。
 * @param macroArtifactDefinitions 独立 macro artifact 提供的宏定义。
 * @param builtinMacros evaluator 内建 macro 名称列表。
 * @return construction 期离线 macro symbol index。
 */
fun buildMacroSymbolIndex(
    pre: PreMacroRawBuildResult,
    libraryDefinitions: List<MacroDefinitionEntry> = emptyList(),
    sharedBuiltinDefinitions: List<MacroDefinitionEntry> = emptyList(),
    macroArtifactDefinitions: List<MacroDefinitionEntry> = emptyList(),
    builtinMacros: List<Name> = BuiltinMacroRegistry.all,
): MacroSymbolIndex {
    // construction 阶段 1/3：符号索引构建。宏密集工程的索引构建本身就是瓶颈之一，
    // 不计时会让"卡在索引构建"被误读成"展开很快"。
    val observer = pre.session.macroConstructionTimingObserverOrNull
    return observer.measureMacroConstructionStage(
        stage = CfirMacroConstructionStage.SYMBOL_INDEX,
        fileCount = pre.size,
        surfaceCount = pre.allSurfaces.size,
    ) {
        buildMacroSymbolIndexContent(pre, libraryDefinitions, sharedBuiltinDefinitions, macroArtifactDefinitions, builtinMacros)
    }
}

/**
 * [buildMacroSymbolIndex] 的实际索引构建逻辑；由 [buildMacroSymbolIndex] 在计时包装内调用。
 */
private fun buildMacroSymbolIndexContent(
    pre: PreMacroRawBuildResult,
    libraryDefinitions: List<MacroDefinitionEntry>,
    sharedBuiltinDefinitions: List<MacroDefinitionEntry>,
    macroArtifactDefinitions: List<MacroDefinitionEntry>,
    builtinMacros: List<Name>,
): MacroSymbolIndex {
    val sourceEntries = collectSourceMacroDefinitions(pre)
    val builtinEntries =
        builtinMacros.map { name ->
            MacroDefinitionEntry(
                packageFqName = FqName.ROOT,
                name = name,
                source = MacroDefinitionEntry.Source.BUILTIN_MACRO,
            )
        }

    val artifactExecutables = macroArtifactDefinitions.mapTo(hashSetOf()) { it.executableFqName to it.parameterCount }
    val baseForeignEntries: List<MacroDefinitionEntry> =
        buildList {
            addAll(libraryDefinitions)
            addAll(sharedBuiltinDefinitions)
            addAll(macroArtifactDefinitions)
            addAll(sourceEntries.filterNot { (it.executableFqName to it.parameterCount) in artifactExecutables })
            addAll(builtinEntries)
        }
    val sourceReexportEntries = collectSourceMacroReexportDefinitions(pre, baseForeignEntries)
    val foreignEntries =
        (baseForeignEntries + sourceReexportEntries)
            .distinctBy {
                listOf(
                    it.fqName,
                    it.executableFqName,
                    it.parameterCount,
                    it.declarationIdentity ?: it.declaration,
                    it.supportsForcedKind,
                    it.supportsPlainAttrOverload,
                )
            }

    val foreignByName = foreignEntries.groupBy(MacroDefinitionEntry::name)
    val foreignByFqName = foreignEntries.associateBy(MacroDefinitionEntry::fqName)

    return MacroSymbolIndex(sourceEntries, foreignByName, foreignByFqName)
}

/**
 * 从 [pre] 中提取所有顶层 / 嵌套的源 [CfirMacroDeclaration]。
 *
 * 注意：仓颉 macro 声明可以出现在类体内（macro member），所以这里会递归 class-like 成员。
 */
private fun collectSourceMacroDefinitions(pre: PreMacroRawBuildResult): List<MacroDefinitionEntry> {
    val result = mutableListOf<MacroDefinitionEntry>()
    for (preFile in pre.files) {
        if (!preFile.isMacroPackage) continue
        val file = preFile.cfirFile
        val packageFqName = file.packageDirective.packageFqName
        collectMacroDeclarationsInto(file.declarations, packageFqName, result)
    }
    return result
}

/**
 * 收集源宏包通过 public/protected import 暴露的宏定义。
 *
 * 官方宏包会把宏相关包中的可见 import 纳入宏调用解析；这里在 construction 期离线
 * 构造同样的 API 视图，使 `macro package a; public import b.M` 暴露为 `a.M`，
 * 但 executor 身份仍然保持在真实定义 [MacroDefinitionEntry.executableFqName] 上。
 */
private fun collectSourceMacroReexportDefinitions(
    pre: PreMacroRawBuildResult,
    baseEntries: List<MacroDefinitionEntry>,
): List<MacroDefinitionEntry> {
    val knownEntries = linkedMapOf<FqName, MutableList<MacroDefinitionEntry>>()
    for (entry in baseEntries) {
        knownEntries.getOrPut(entry.fqName) { mutableListOf() }.add(entry)
    }
    val baseFqNames = baseEntries.mapTo(linkedSetOf(), MacroDefinitionEntry::fqName)

    val reexportImports =
        pre.files
            .filter(PreMacroCfirFile::isMacroPackage)
            .flatMap { preFile ->
                val packageFqName = preFile.cfirFile.packageDirective.packageFqName
                preFile.cfirFile.imports.mapNotNull { import ->
                    if (!import.isReexportingSourceImport()) return@mapNotNull null
                    val reexport = import.reexportInfoOrNull() ?: return@mapNotNull null
                    packageFqName to reexport
                }
            }

    var changed = true
    while (changed) {
        changed = false
        for ((exportingPackage, reexport) in reexportImports) {
            val targets =
                if (reexport.isAllUnder) {
                    knownEntries.values.flatten().filter { it.packageFqName == reexport.importedPackageFqName }
                } else {
                    val importedName = reexport.importedName ?: continue
                    knownEntries[reexport.importedPackageFqName.child(importedName)].orEmpty().toList()
                }

            for (target in targets) {
                val visibleName =
                    if (reexport.isAllUnder) {
                        target.name
                    } else {
                        reexport.exportedName ?: continue
                    }
                val projected =
                    target.copy(
                        packageFqName = exportingPackage,
                        name = visibleName,
                    )
                // 包本地声明遮蔽重导出；其余路径保留所有真实声明和参数形态。
                if (projected.fqName in baseFqNames) continue
                val existing = knownEntries.getOrPut(projected.fqName) { mutableListOf() }
                if (existing.none {
                        it.executableFqName == projected.executableFqName &&
                            it.parameterCount == projected.parameterCount &&
                            it.declarationIdentity == projected.declarationIdentity && it.declaration === projected.declaration
                    }
                ) {
                    existing += projected
                    changed = true
                }
            }
        }
    }

    return knownEntries.filterKeys { it !in baseFqNames }.values.flatten()
}

/** 递归遍历声明树，把 public source macro 声明加入 [out]。 */
private fun collectMacroDeclarationsInto(
    declarations: List<CfirDeclaration>,
    packageFqName: FqName,
    out: MutableList<MacroDefinitionEntry>,
) {
    for (declaration in declarations) {
        when (declaration) {
            is CfirMacroDeclaration -> {
                if (declaration.status.visibility == Visibilities.Public) {
                    out +=
                        MacroDefinitionEntry(
                            packageFqName = packageFqName,
                            name = declaration.name,
                            source = MacroDefinitionEntry.Source.SOURCE_PACKAGE,
                            declaration = declaration,
                            parameterCount = declaration.valueParameters.size,
                        )
                }
            }

            is CfirClassLikeDeclaration -> {
                val nested: List<CfirDeclaration> =
                    when (declaration) {
                        is CfirClass -> declaration.declarations
                        is CfirInterface -> declaration.declarations
                        is CfirStruct -> declaration.declarations
                        is CfirEnum -> declaration.declarations
                        else -> emptyList()
                    }
                if (nested.isNotEmpty()) collectMacroDeclarationsInto(nested, packageFqName, out)
            }

            is CfirFile -> {
                collectMacroDeclarationsInto(declaration.declarations, packageFqName, out)
            }

            else -> {
                Unit
            }
        }
    }
}
