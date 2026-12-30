package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import com.intellij.lang.LighterASTNode
import com.intellij.openapi.util.Ref
import com.intellij.psi.tree.IElementType
import com.intellij.util.diff.FlyweightCapableTreeStructure
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.accessContext
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.CfirImportNamespaceContext
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.importPackageFqNameCandidates
import org.cangnova.cangjie.cfir.resolve.providers.macro.ConeMacroSemanticIncompleteDiagnostic
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportBinding
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportTarget
import org.cangnova.cangjie.cfir.resolve.services.collectImportedPackageFqNames
import org.cangnova.cangjie.cfir.resolve.services.importBindingsOrNull
import org.cangnova.cangjie.cfir.session.CfirCjmpLoadDiagnostic
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.extendRuleQueryServiceOrNull
import org.cangnova.cangjie.cfir.session.macroExpansionRegistry
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerDisposition
import org.cangnova.cangjie.cfir.session.services.CfirExtendMemberPeerSequenceConflict
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.expandedExtendTargetKey
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.psi
import org.cangnova.cangjie.source.toCjLightSourceElement
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.util.ProgressIndicatorAndCompilationCanceledStatus

/**
 * CFIR 文件级导入检查器。
 *
 * 该检查器负责基于导入解析阶段产出的 binding 检查 import 的可解析性、命名冲突、
 * 别名冲突，并把诊断落在原始 import 指令或其具体路径片段上。
 * 依赖完整正文使用图的未使用导入判定由 [CfirUnusedImportChecker] 在扩展阶段执行。
 */
object CfirImportsChecker : CfirFileChecker(MppCheckerKind.Common) {
    /**
     * 对单个 CFIR 文件执行导入相关诊断检查。
     *
     * 检查流程先从当前 session 的 import binding store 取得解析事实，再区分普通导入、
     * 别名导入、重复导入和 unresolved 导入；这里只消费文件头语义，不遍历声明体。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirFile) {
        val resolvedImports = declaration.importBindingsOrNull()?.imports.orEmpty()
        val reportedCjmpLoadDiagnostics = linkedSetOf<CfirCjmpLoadDiagnostic>()
        reportCjmpLoadDiagnosticsForFilePackage(declaration, reportedCjmpLoadDiagnostics)
        val importBindingsByImport = resolvedImports.associateBy { it.importDirective }
        val conflictingNameImports = resolvedImports
            .filter { it.targets.isNotEmpty() && it.importDirective.aliasName == null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.effectiveName }
            .collectCurrentConflictingImports()
        val conflictingAliasImports = resolvedImports
            .filter { it.targets.isNotEmpty() && it.importDirective.aliasName != null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.importDirective.aliasName!! }
            .collectCurrentConflictingImports()

        declaration.imports.forEach { import ->
            if (import.source?.kind?.shouldSkipErrorTypeReporting == true) return@forEach
            reportImportResolutionDiagnostic(
                declaration,
                import,
                importBindingsByImport,
                reportedCjmpLoadDiagnostics,
            )

            if (import in conflictingNameImports) {
                val effectiveName = import.importedFqName?.shortName()
                if (effectiveName != null) {
                    reporter.reportOn(import.source, CfirErrors.IMPORT_CONFLICT, effectiveName)
                }
            }
            if (import in conflictingAliasImports) {
                val aliasName = import.aliasName
                if (aliasName != null) {
                    reporter.reportOn(import.source, CfirErrors.IMPORT_ALIAS_CONFLICT, aliasName)
                }
            }
        }
        reportImportedExtendConflicts(declaration)
    }

    /**
     * 计算与 [check] 相同的重复/冲突导入集合，供 [CfirUnusedImportChecker] 复用，
     * 避免对已经报冲突或重复的 import 再次报 `UNUSED_IMPORT`。
     */
    internal fun collectDuplicateImports(declaration: CfirFile): Set<CfirImport> {
        val resolvedImports = declaration.importBindingsOrNull()?.imports.orEmpty()
        val conflictingNameImports =
            resolvedImports
                .filter { it.targets.isNotEmpty() && it.importDirective.aliasName == null }
                .filterNot { it.hasOnlyPackageTargets() }
                .groupBy { it.effectiveName }
                .collectCurrentConflictingImports()
        val conflictingAliasImports =
            resolvedImports
                .filter { it.targets.isNotEmpty() && it.importDirective.aliasName != null }
                .filterNot { it.hasOnlyPackageTargets() }
                .groupBy { it.importDirective.aliasName!! }
                .collectCurrentConflictingImports()
        return declaration.imports.filterTo(linkedSetOf()) { import ->
            import in conflictingNameImports || import in conflictingAliasImports
        } +
            resolvedImports
                .filter { it.targets.isNotEmpty() }
                .allCurrentConflictingImports()
                .toSet()
    }

    /**
     * 在消费包复查可见的导入扩展，源码和 CJO 使用同一目标分组及成员检查。
     *
     * 官方 `TypeCheckExtend::BuildImportedExtendMap` 按导入包收集完整 extend 集合，
     * 随后 `StructInheritanceChecker` 在消费包的 use-site 过滤后检查 shadow 与默认接口
     * 冲突。扩展声明所属包的 declaration checker 没有这个 use-site 信息，因此不能承担
     * 该跨包复查。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportImportedExtendConflicts(
        declaration: CfirFile,
    ) {
        val provider = context.session.extendProviderOrNull ?: return
        val query = context.session.extendRuleQueryServiceOrNull ?: return
        val currentPackage = declaration.packageDirective.packageFqName
        val importedPackages =
            declaration
                .collectImportedPackageFqNames(context.session)
                .filterTo(linkedSetOf()) { it != currentPackage }
        if (importedPackages.size < 2) return
        val useSiteAccessContext = context.accessContext(CfirAccessKind.EXTEND)
        val importedExtends =
            importedPackages
                .flatMap { packageFqName ->
                    ProgressIndicatorAndCompilationCanceledStatus.checkCanceled()
                    provider.getExtendsInPackage(packageFqName)
                }.distinctBy { it.symbol }
                .filter { extend ->
                    context.session.accessibilityChecker.checkExtend(extend, useSiteAccessContext) is CfirAccessibilityResult.Accessible
                }
        val groups = importedExtends.groupBy { it.extendedTypeRef.coneTypeOrNull?.expandedExtendTargetKey }
        for ((targetKey, group) in groups) {
            // 包级继承比较可能包含大量库成员；前台抢占/语义写请求须在 checker 内释放读事务。
            ProgressIndicatorAndCompilationCanceledStatus.checkCanceled()
            if (targetKey == null || group.map(provider::getPackageFqName).distinct().size < 2) continue
            val participatingExtends = group.toSet()
            for (extend in group) {
                ProgressIndicatorAndCompilationCanceledStatus.checkCanceled()
                val importedContext = CfirImportedExtendCheckContext(participatingExtends, extend, declaration, context)
                val ownerPackage = provider.getPackageFqName(extend)
                val sequenceConflicts =
                    group.mapNotNull { peer ->
                        ProgressIndicatorAndCompilationCanceledStatus.checkCanceled()
                        if (peer === extend || provider.getPackageFqName(peer) == ownerPackage) return@mapNotNull null
                        val decision = query.extendMemberPeerDecision(extend, peer)
                        if (decision.disposition != CfirExtendMemberPeerDisposition.UNDECIDABLE) return@mapNotNull null
                        CfirExtendMemberPeerSequenceConflict(
                            peerDeclaration = peer,
                            witness =
                                checkNotNull(decision.conflictWitness) {
                                    "Undecidable imported extend order must retain its interface witness"
                                },
                        )
                    }
                val diagnosticSource =
                    extend.source?.firstCharacterDiagnosticSource()
                        ?: extend.extendedTypeRef.source?.firstCharacterDiagnosticSource()
                reporter.reportExtendCheckSequenceConflicts(
                    conflicts = sequenceConflicts,
                    context = importedContext,
                    source = importedContext.sourceForDeclaration(diagnosticSource),
                )
                CfirExtendExtraChecker.checkMemberShadowing(extend, importedContext)
                CfirInheritanceDeepChecker.checkImportedExtendDefaultInterfaceMemberConflicts(extend, importedContext)
            }
        }
    }

    /**
     * 收集当前文件内所有需要作为重复导入处理的冲突 import。
     *
     * 普通导入和别名导入分开分组，包目标导入不参与冲突判定；同名但目标签名不同的
     * import 会被视为真正冲突并进入返回集合。
     */
    private fun List<CfirResolvedImportBinding>.allCurrentConflictingImports(): Set<CfirImport> {
        val conflictingNameImports = filter { it.importDirective.aliasName == null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.effectiveName }
            .collectAllCurrentConflictingImports()
        val conflictingAliasImports = filter { it.importDirective.aliasName != null }
            .filterNot { it.hasOnlyPackageTargets() }
            .groupBy { it.importDirective.aliasName!! }
            .collectAllCurrentConflictingImports()
        return conflictingNameImports + conflictingAliasImports
    }

    /**
     * 判断某条解析后的导入是否只解析到包目标。
     *
     * 纯包导入不会引入具体类或可调用符号，因此不参与导入冲突诊断。
     */
    private fun CfirResolvedImportBinding.hasOnlyPackageTargets(): Boolean =
        targets.isNotEmpty() && targets.all { it is CfirResolvedImportTarget.Package }

    /**
     * 从按有效名称分组的 import binding 中收集全部冲突 import。
     *
     * 该方法用于构造重复导入集合，因此同一名称组内只要存在多个稳定目标签名，
     * 组内所有 import 都会被纳入冲突集合。
     */
    private fun Map<Name, List<CfirResolvedImportBinding>>.collectAllCurrentConflictingImports(): Set<CfirImport> {
        val result = linkedSetOf<CfirImport>()
        for (bindings in values) {
            if (bindings.map { it.stableTargetSignature() }.toSet().size > 1) {
                bindings.mapTo(result) { it.importDirective }
            }
        }
        return result
    }

    /**
     * 报告单条 import 的解析失败诊断。
     *
     * 父路径片段无法解析时，诊断优先落在最早失败的路径片段；父路径可解析但终端目标
     * 不存在时，诊断落在整条 import 上并报告终端简单名。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportImportResolutionDiagnostic(
        declaration: CfirFile,
        import: CfirImport,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
        reportedCjmpLoadDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ) {
        val importedFqName = import.importedFqName?.takeUnless { it.isRoot } ?: return

        // 加载门拒绝 CJO 时，provider 仍保留失败事实。先由本文件 checker 报到消费侧路径，
        // 并阻止同一加载失败再退化成“包不存在”的普通 unresolved-import 诊断。
        if (reportCjmpLoadDiagnosticsForImport(import, importedFqName, reportedCjmpLoadDiagnostics)) return

        // 宏导入由 construction 的离线索引绑定，普通 IMPORTS 不一定有 class/callable target。
        // 精确复用实际 import binding；未调用的有效宏也已解析，同包错误成员名仍必须报错。
        if (context.session.macroExpansionRegistry?.isResolvedMacroImport(import) == true) return

        // APILevel/Hide 是平台 system macro。它们的 `@!` 形式必须由 macro surface
        // 保留 provenance，不能因为当前 session 没有把 ohos.labels 的声明装入普通
        // symbol provider，就把合法的平台 annotation import 误报为 unresolved。
        if (declaration.hasPlatformAnnotationUsage(import)) return

        // IMPORTS 已经按精确包身份解析目标；合法导入不再由 checker 重新解释父路径。
        if (hasResolvedTerminalImportTarget(import, importBindingsByImport)) return

        val packageName = if (import.isAllUnder) importedFqName else importedFqName.parent()
        val incomplete =
            importPackageFqNameCandidates(packageName, import.organizationName)
                .flatMap { candidate ->
                    context.session.symbolProvider
                        .getImportNamespace(CfirImportNamespaceContext(candidate, import.organizationName))
                        .incompleteDiagnostics(if (import.isAllUnder) null else importedFqName.shortName())
                }.filterIsInstance<ConeMacroSemanticIncompleteDiagnostic>()
                .firstOrNull()
        if (incomplete != null) {
            // 真实导出域尚未完成时报告依赖原因，不把空候选解释为包/名称不存在。
            reporter.reportOn(
                import.source,
                CfirErrors.MACRO_SEMANTICS_INCOMPLETE,
                incomplete.dependency.macroName,
                incomplete.reason,
            )
            return
        }

        val pathSegments = importedFqName.pathSegments()
        if (pathSegments.isEmpty()) return

        val unresolvedParentSegmentIndex = findUnresolvedParentSegmentIndex(pathSegments, import.isAllUnder)
        if (unresolvedParentSegmentIndex != null) {
            val indexFromLast = pathSegments.lastIndex - unresolvedParentSegmentIndex
            val source = import.getSourceForImportSegment(indexFromLast) ?: import.source
            reporter.reportOn(source, CfirErrors.UNRESOLVED_IMPORT, pathSegments[unresolvedParentSegmentIndex].asString())
            return
        }

        reporter.reportOn(import.source, CfirErrors.UNRESOLVED_IMPORT, importedFqName.shortName().asString())
    }

    /**
     * 把符号 provider 汇总的 CJMP 加载事实报告在对应 import 包路径上。
     *
     * 查询每个路径前缀是为了区分 `import package.Type` 中的包与终端声明；每条加载事实
     * 携带原始请求包名，因此不会用 CJO header 中的错误包名反向猜测消费侧位置。
     *
     * @return 是否有错误级加载门诊断；错误级事实已解释该 import 失败，不再报告 unresolved import。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnosticsForFilePackage(
        declaration: CfirFile,
        reportedDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ) {
        val packageFqName = declaration.packageDirective.packageFqName
        val firstFileInModule = context.session.cfirProvider.getCfirFilesByPackage(packageFqName)
            .firstOrNull { it.moduleData == declaration.moduleData }
        if (firstFileInModule != null && firstFileInModule !== declaration) return

        val source = declaration.packageDirective.source ?: declaration.source
        val preload = context.session.symbolProvider.preloadCjmpCommonPart(packageFqName, context.session)
        val commonDiagnostics =
            context.session.symbolProvider.getCjmpCommonPartDiagnostics(
                packageFqName,
                context.session,
                declaration.featuresDirective
                    ?.featureIds
                    .orEmpty()
                    .toSet(),
            )
        (
            preload.diagnostics +
                context.session.symbolProvider.getCjmpLoadDiagnostics(packageFqName, context.session) +
                commonDiagnostics
        ).forEach { diagnostic ->
            if (reportedDiagnostics.add(diagnostic)) {
                reportCjmpLoadDiagnostic(source, diagnostic)
            }
        }
    }

    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnosticsForImport(
        import: CfirImport,
        importedFqName: FqName,
        reportedDiagnostics: MutableSet<CfirCjmpLoadDiagnostic>,
    ): Boolean {
        val pathSegments = importedFqName.pathSegments()
        val symbolProvider = context.session.symbolProvider
        var hasErrors = false

        for (prefixLength in 1..pathSegments.size) {
            val packageFqName = FqName.fromSegments(pathSegments.take(prefixLength).map(Name::asString))
            val diagnostics = symbolProvider.getCjmpLoadDiagnostics(packageFqName, context.session)
            if (diagnostics.isEmpty()) continue

            val indexFromLast = pathSegments.size - prefixLength
            val source = import.getSourceForImportSegment(indexFromLast) ?: import.source
            for (diagnostic in diagnostics) {
                if (reportedDiagnostics.add(diagnostic)) {
                    reportCjmpLoadDiagnostic(source, diagnostic)
                }
                hasErrors = hasErrors || diagnostic.isError
            }
        }
        return hasErrors
    }

    /** 以 CFIR 诊断工厂报告一个具体的 CJO 加载事实。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportCjmpLoadDiagnostic(
        source: CjSourceElement?,
        diagnostic: CfirCjmpLoadDiagnostic,
    ) {
        when (diagnostic) {
            is CfirCjmpLoadDiagnostic.CjoVersion -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_FORMAT_VERSION,
                    diagnostic.requestedPackageName,
                    diagnostic.actualVersion ?: "missing",
                    diagnostic.supportedMajor.toString(),
                    diagnostic.supportedMinor.toString(),
                )
            }

            is CfirCjmpLoadDiagnostic.WrongPackage -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_PACKAGE_MISMATCH,
                    diagnostic.requestedPackageName,
                    diagnostic.actualPackageName,
                )
            }

            is CfirCjmpLoadDiagnostic.FeaturesNotSubset -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_FEATURES_NOT_SUBSET,
                    diagnostic.requestedPackageName,
                    diagnostic.commonFileName,
                    diagnostic.extraFeatures,
                )
            }

            is CfirCjmpLoadDiagnostic.OptionsMissing -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_OPTIONS_MISSING,
                    diagnostic.requestedPackageName,
                )
            }

            is CfirCjmpLoadDiagnostic.DebugMismatch -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_DEBUG_MISMATCH,
                    diagnostic.requestedPackageName,
                    diagnostic.commonDebug.toDebugModeName(),
                    diagnostic.currentDebug.toDebugModeName(),
                )
            }

            is CfirCjmpLoadDiagnostic.OptLevelMismatch -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_OPT_LEVEL_MISMATCH,
                    diagnostic.requestedPackageName,
                    diagnostic.commonOptLevel,
                    diagnostic.currentOptLevel,
                )
            }

            is CfirCjmpLoadDiagnostic.InputFileInvalid -> {
                reporter.reportOn(
                    source,
                    CfirErrors.CJMP_COMMON_CJO_INPUT_FILE_INVALID,
                    diagnostic.requestedPackageName,
                    diagnostic.path,
                )
            }
        }
    }

    private fun Boolean.toDebugModeName(): String = if (this) "enabled" else "disabled"

    /**
     * 查找 import 路径中「包名不再对应任何已声明包」的首个片段下标。
     *
     * 官方以包查找判定包是否存在（`external/cangjie_compiler/src/Modules/ImportManager.cpp` 的
     * `CheckCjoPathLegality` 与 `package_search_error`），**名字前缀本身不是包**：只有整段包名
     * 真的对应一个已声明包时 import 才解析成功。
     *
     * 包部分的长度由最长已声明包前缀决定：整条路径就是包时（`import m1.p1`）是包导入；星号导入
     * 要求整条路径都是包；普通导入的包部分是终端名称之前的片段，终端名称也可以解析为包。
     * 因此失败位置就是该最长前缀长度——包名正是在这一段脱离了真实包。
     */
    context(context: CheckerContext)
    private fun findUnresolvedParentSegmentIndex(pathSegments: List<Name>, isAllUnderImport: Boolean): Int? {
        if (pathSegments.isEmpty()) return null

        val symbolProvider = context.session.symbolProvider
        var declaredPrefixLength = 0
        for (length in pathSegments.size downTo 1) {
            val candidate = FqName.fromSegments(pathSegments.subList(0, length).map { it.asString() })
            if (symbolProvider.hasPackage(candidate)) {
                declaredPrefixLength = length
                break
            }
        }

        if (declaredPrefixLength == pathSegments.size) return null

        val packageSegmentCount = if (isAllUnderImport) pathSegments.size else pathSegments.size - 1
        return if (declaredPrefixLength < packageSegmentCount) declaredPrefixLength else null
    }


    /**
     * 取得 import 路径中从末尾倒数指定位置的源码元素。
     *
     * 该方法同时支持 PSI source 和 light-tree source，用于把 unresolved-import 诊断
     * 精确定位到失败的限定名片段。
     */
    private fun CfirImport.getSourceForImportSegment(indexFromLast: Int): CjSourceElement? {
        var segmentSource: CjSourceElement = source ?: return null
        repeat(indexFromLast + 1) {
            segmentSource = segmentSource.getChild(IMPORT_PARENT_TOKEN_TYPES, depth = 1) ?: return null
        }

        return if (segmentSource.elementType == CjNodeTypes.REFERENCE_EXPRESSION) {
            segmentSource
        } else {
            segmentSource.getChild(setOf(CjNodeTypes.REFERENCE_EXPRESSION), depth = 1, reverse = true)
        }
    }

    /**
     * 在 source element 的直接或限定深度子树中查找指定类型的子 source。
     *
     * PSI 与 light-tree 两种 source 表示会走不同的子节点遍历路径，但返回值统一包装为
     * CangJie source element，供诊断定位层直接使用。
     */
    private fun CjSourceElement.getChild(
        types: Set<IElementType>,
        index: Int = 0,
        depth: Int = -1,
        reverse: Boolean = false,
    ): CjSourceElement? {
        var targetIndex = index
        var result: CjSourceElement? = null

        when (this) {
            is CjLightSourceElement -> {
                forEachChildOfType(
                    root = lighterASTNode,
                    types = types,
                    depth = depth,
                    reverse = reverse,
                    getElementType = { it.tokenType },
                    getChildren = { it.childrenOf(treeStructure) },
                ) { child ->
                    if (result == null && targetIndex-- == 0) {
                        result = buildChildSourceElement(child)
                    }
                }
            }

            else -> {
                val rootPsi = psi ?: return null
                forEachChildOfType(
                    root = rootPsi,
                    types = types,
                    depth = depth,
                    reverse = reverse,
                    getElementType = { it.node?.elementType },
                    getChildren = { it.children.toList() },
                ) { child ->
                    if (result == null && targetIndex-- == 0) {
                        result = child.toCjPsiSourceElement(kind)
                    }
                }
            }
        }

        return result
    }

    /**
     * 根据 light-tree 子节点构造与当前 source element 对齐的子 source。
     *
     * light-tree 节点的偏移以原始树为基准，因此需要叠加当前 source 与根节点之间的
     * offset delta，才能得到诊断系统期望的文件内偏移。
     */
    private fun CjLightSourceElement.buildChildSourceElement(childNode: LighterASTNode): CjLightSourceElement {
        val offsetDelta = startOffset - lighterASTNode.startOffset
        return childNode.toCjLightSourceElement(
            tree = treeStructure,
            kind = kind,
            startOffset = childNode.startOffset + offsetDelta,
            endOffset = childNode.endOffset + offsetDelta,
        )
    }

    /**
     * 从 IntelliJ flyweight light-tree 结构中读取当前节点的非空子节点列表。
     */
    private fun LighterASTNode.childrenOf(tree: FlyweightCapableTreeStructure<LighterASTNode>): List<LighterASTNode> {
        val childrenRef = Ref<Array<LighterASTNode?>>()
        tree.getChildren(this, childrenRef)
        return childrenRef.get()?.filterNotNull().orEmpty()
    }

    /**
     * 以非递归深度优先方式遍历子树，并处理匹配指定 token 类型的节点。
     *
     * reverse 控制同一层子节点的访问方向，depth 控制最大下探深度；根节点本身不会被
     * 作为匹配结果处理，因此调用方可以直接以当前 source 或 PSI 作为遍历根。
     */
    private fun <T> forEachChildOfType(
        root: T,
        types: Set<IElementType>,
        depth: Int,
        reverse: Boolean,
        getElementType: (T) -> IElementType?,
        getChildren: (T) -> List<T>,
        processChild: (T) -> Unit,
    ) {
        val stack = mutableListOf(root to 0)

        while (stack.isNotEmpty()) {
            val (element, currentDepth) = stack.removeAt(stack.lastIndex)
            val elementType = getElementType(element)

            if (currentDepth != 0 && elementType != null && elementType in types) {
                processChild(element)
            }

            if (depth >= 0 && currentDepth == depth) continue

            val children = getChildren(element)
            val orderedChildren = if (reverse) children else children.asReversed()
            for (child in orderedChildren) {
                stack += child to (currentDepth + 1)
            }
        }
    }

    /**
     * import 路径向父级回退时允许穿过的语法节点类型集合。
     */
    private val IMPORT_PARENT_TOKEN_TYPES = setOf(
        CjNodeTypes.DOT_QUALIFIED_EXPRESSION,
        CjNodeTypes.REFERENCE_EXPRESSION,
    )

    /**
     * 从按名称分组的 binding 中收集当前应立即报告的冲突 import。
     *
     * 与全量重复集合不同，该方法保留第一个目标签名作为基准，只把后续解析到不同目标的
     * import 加入结果，从而让冲突诊断集中落在真正引入冲突的 import 指令上。
     */
    private fun Map<Name, List<CfirResolvedImportBinding>>.collectCurrentConflictingImports(): Set<CfirImport> {
        val result = linkedSetOf<CfirImport>()
        for (bindings in values) {
            val seenTargetSignatures = linkedSetOf<String>()
            for (binding in bindings) {
                val signature = binding.stableTargetSignature()
                if (seenTargetSignatures.isNotEmpty() && signature !in seenTargetSignatures) {
                    result += binding.importDirective
                }
                seenTargetSignatures += signature
            }
        }
        return result
    }

    /**
     * 为 import binding 构造稳定的目标签名。
     *
     * 签名包含 import 文本目标、是否星号导入以及排序后的解析目标集合，用于同名 import
     * 冲突判定时消除目标顺序差异。
     */
    private fun CfirResolvedImportBinding.stableTargetSignature(): String {
        val targetSignatures = targets.map { target -> target.toString() }.sorted()
        return buildString {
            append(importDirective.importedFqName?.asString() ?: "")
            append('|')
            append(importDirective.isAllUnder)
            append('|')
            append(targetSignatures.joinToString(";"))
        }
    }
}
