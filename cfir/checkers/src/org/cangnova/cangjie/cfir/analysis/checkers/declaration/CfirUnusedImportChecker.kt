package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.LanguageFeature
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.containingClassLookupTag
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.isPackageVisibleSourceImport
import org.cangnova.cangjie.cfir.resolve.providers.isUnusedImportCheckExempt
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceExpr
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportBinding
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportTarget
import org.cangnova.cangjie.cfir.resolve.services.importBindingsOrNull
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.annotationMetadataRegistryOrNull
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.session.macroExpansionRegistry
import org.cangnova.cangjie.cfir.session.rawMacroSurfaceUsageStoreOrNull
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.unwrapFakeOverridesOrDelegated
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.psi

/**
 * 文件级未使用导入检查，在扩展诊断阶段读取完成 BODY_RESOLVE 的完整引用图。
 *
 * 与官方 PostTypeCheck 的时机一致；常规 [CfirImportsChecker] 保持文件头检查职责，
 * 避免惰性正文尚未解析时发布并缓存错误的 UNUSED_IMPORT。
 */
object CfirUnusedImportChecker : CfirFileChecker(MppCheckerKind.Common) {
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirFile) {
        val duplicateImports = CfirImportsChecker.collectDuplicateImports(declaration)
        reportUnusedImports(declaration, duplicateImports)
    }

    /**
     * 未使用导入检查与 Analysis API 的 import optimization 语义保持一致：
     * - 只统计真实代码中的简单名引用，不把 import 自身计为使用；
     * - `*` 导入按实际解析到的类型、函数和扩展所属包判定；
     * - 已重复或已解析失败的导入不重复报 unused。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun reportUnusedImports(
        declaration: CfirFile,
        duplicateImports: Set<CfirImport>,
    ) {
        val localUsage = declaration.collectImportUsage(context.session)
        val packageUsage by lazy { declaration.collectPackageImportUsage(context.session) }
        // 官方 sema_unused_import 自 v1.0.2 起才存在（v1.0.0 双 SDK 实测零诊断），
        // 旧语言版本下整个 unused-import 检查关闭。
        if (!context.languageVersionSettings.supportsFeature(LanguageFeature.UnusedImportCheck)) return
        val importBindingsByImport =
            declaration
                .importBindingsOrNull()
                ?.imports
                .orEmpty()
                .associateBy { it.importDirective }

        for (import in declaration.imports) {
            if (import in duplicateImports) continue
            if (import.isUnusedImportCheckExempt(context.session)) continue

            val importedFqName = import.importedFqName?.takeUnless { it.isRoot } ?: continue
            if (!hasResolvedTerminalImportTarget(import, importBindingsByImport) &&
                context.session.macroExpansionRegistry?.isResolvedMacroImport(import) != true
            ) {
                continue
            }

            // 官方语义：import macro package 是宏注册（external ImportManager 允许导入宏包且不报 unused）。
            // 普通成员导入的导入名可能是宏包成员，故同时核对父包身份。
            val macroExpansionRegistry = context.session.macroExpansionRegistry
            if (macroExpansionRegistry != null &&
                (
                    macroExpansionRegistry.isDeclaredMacroPackage(importedFqName) ||
                        macroExpansionRegistry.isDeclaredMacroPackage(importedFqName.parent())
                )
            ) {
                continue
            }

            val usage = if (import.isPackageVisibleSourceImport()) packageUsage else localUsage
            if (import.isAllUnder) {
                if (import.referencesAnyStarImportedTarget(usage.targets, usage.names, context.session)) continue
                if (context.session.macroExpansionRegistry
                        ?.usedMacroNames(declaration, importedFqName)
                        .orEmpty()
                        .isNotEmpty()
                ) {
                    continue
                }
                reporter.reportOn(import.source, CfirErrors.UNUSED_IMPORT, importedFqName)
                continue
            }

            val importedName = import.aliasName ?: importedFqName.shortName()
            if (importedName in usage.names) continue
            if (import.aliasName == null && import.referencesAnyClassId(usage.targets, importBindingsByImport)) continue
            if (import.aliasName == null && importedFqName in usage.targets.macroPackages) continue
            if (importedFqName in usage.targets.macroCallFqNames) continue
            if (import.referencesUsedMacroPackage(declaration, context.session, importBindingsByImport)) continue

            reporter.reportOn(import.source, CfirErrors.UNUSED_IMPORT, importedFqName)
        }
    }

    /**
     * 收集单个文件内用于 unused-import 判定的引用事实。
     */
    private fun CfirFile.collectImportUsage(session: CfirSession): ImportUsage =
        ImportUsage(
            names = collectReferencedNames() + collectMacroSurfaceReferencedNames(session),
            targets = collectReferencedImportTargets(session),
        )

    /**
     * 收集当前包全部源码文件的引用事实。
     *
     * 官方 unused-import 实现对 private import 使用文件级使用图，对非 private 的包级可见
     * import 使用整个 AST/package 使用图；这里对应 `internal import` 的同包可见语义。
     */
    private fun CfirFile.collectPackageImportUsage(session: CfirSession): ImportUsage {
        val packageFqName = packageDirective.packageFqName
        val files = session.cfirProvider.getCfirFilesByPackage(packageFqName)
        val names = linkedSetOf<Name>()
        val classIds = linkedSetOf<ClassId>()
        val classTargetNames = linkedSetOf<ReferencedClassTarget>()
        val callablePackages = linkedSetOf<FqName>()
        val macroPackages = linkedSetOf<FqName>()
        val macroCallFqNames = linkedSetOf<FqName>()

        for (file in files) {
            val usage = file.collectImportUsage(session)
            names += usage.names
            classIds += usage.targets.classIds
            classTargetNames += usage.targets.classTargetNames
            callablePackages += usage.targets.callablePackages
            macroPackages += usage.targets.macroPackages
            macroCallFqNames += usage.targets.macroCallFqNames
        }

        return ImportUsage(
            names = names,
            targets =
                ReferencedImportTargets(
                    classIds = classIds,
                    classTargetNames = classTargetNames,
                    callablePackages = callablePackages,
                    macroPackages = macroPackages,
                    macroCallFqNames = macroCallFqNames,
                ),
        )
    }

    /**
     * 收集文件正文中真实引用过的简单名。
     *
     * 收集范围覆盖命名引用和用户类型引用中的限定名片段；只有带 source 的引用会被认为
     * 来自用户源码，从而避免把合成节点或 import 指令本身误计为使用。
     */
    private fun CfirFile.collectReferencedNames(): Set<Name> {
        val result = linkedSetOf<Name>()
        accept(
            object : CfirDefaultVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    element.acceptChildren(this)
                }

                override fun visitAnnotation(annotation: CfirAnnotation) {
                    // Annotation usage is accounted for by the resolved type/ClassId
                    // graph in collectReferencedImportTargets. Adding only the short
                    // name here can make a different same-named import look used.
                    annotation.typeRef.accept(this)
                    annotation.arguments.forEach { it.accept(this) }
                }

                override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
                    // `syscap` 的官方脱糖目标是 `ohos.base.canIUse`；保留这个
                    // source-level reference name，避免 unused-import 把其 callable
                    // import 当成未使用。`level` 的 class target 由下方 target 图记录。
                    if (ifAvailableExpression.conditionName.asString() == "syscap") {
                        result += Name.identifier("canIUse")
                    }
                    super.visitIfAvailableExpression(ifAvailableExpression)
                }

                override fun visitNamedReference(namedReference: CfirNamedReference) {
                    // 独立歧义引用可能保留用于诊断的本地 candidate 占位符，但尚无实际 target。
                    // 官方此时清除目标，不把仅出现了该名字的导入算作已使用。
                    val diagnostic = (namedReference as? CfirDiagnosticHolder)?.diagnostic
                    val hasReferenceTarget = diagnostic !is ConeAmbiguityError || diagnostic.isCallLike
                    if (namedReference.source != null && hasReferenceTarget) {
                        result += namedReference.name
                    }
                    super.visitNamedReference(namedReference)
                }

                override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
                    val receiver = qualifiedAccessExpression.explicitReceiver as? CfirResolvedQualifier
                    if (receiver != null && receiver.isUnimportedPackageChain()) {
                        // 未导入裸包链（如 `std.core.println("hi")`）下的成员访问不得把显式 `import std.core.*` 判为已使用；
                        // 仅继续遍历其余子表达式（如实参、类型实参）。
                        qualifiedAccessExpression.typeArguments.forEach { it.accept(this) }
                        return
                    }
                    super.visitQualifiedAccessExpression(qualifiedAccessExpression)
                }

                override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                    val receiver = functionCall.explicitReceiver as? CfirResolvedQualifier
                    if (receiver != null && receiver.isUnimportedPackageChain()) {
                        functionCall.typeArguments.forEach { it.accept(this) }
                        functionCall.argumentList.accept(this)
                        return
                    }
                    super.visitFunctionCall(functionCall)
                }

                /** 包限定符解析后已替换 NamedReference，仍须保留真实源码中使用的短名或 alias；未导入的裸包恢复链不消耗 import。 */
                override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
                    if (resolvedQualifier.source != null && !resolvedQualifier.isUnimportedPackageChain()) {
                        result += resolvedQualifier.referenceName
                    }
                    super.visitResolvedQualifier(resolvedQualifier)
                }

                override fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference) {
                    // ErrorNamedReference 的默认 visitor 不经过 NamedReference；普通调用候选仍消费显式导入名和别名。
                    if (errorNamedReference.diagnostic is ConeAmbiguityError) {
                        visitNamedReference(errorNamedReference)
                    } else {
                        super.visitErrorNamedReference(errorNamedReference)
                    }
                }

                override fun visitUserTypeRef(userTypeRef: CfirUserTypeRef) {
                    for (qualifierPart in userTypeRef.qualifier) {
                        if (qualifierPart.source != null) {
                            result += qualifierPart.name
                        }
                    }
                    super.visitUserTypeRef(userTypeRef)
                }

                override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
                    super.visitResolvedTypeRef(resolvedTypeRef)
                    resolvedTypeRef.delegatedTypeRef?.accept(this)
                }
            },
        )
        return result
    }

    /**
     * 收集当前源文件中 construction 阶段已经消费过的 macro surface 名称。
     *
     * 普通 checker 看到的是 macro construction 后的 final CFIR，原始 `@Macro` 节点可能已经
     * 被展开产物替换；unused-import 必须像官方 `GetUsedMacroDecls(file)` 一样，把这些
     * construction-only macro 调用也计为 import 使用。
     */
    private fun CfirFile.collectMacroSurfaceReferencedNames(session: CfirSession): Set<Name> =
        buildSet {
            addAll(session.macroExpansionRegistry?.usedMacroNames(this@collectMacroSurfaceReferencedNames).orEmpty())
            for (surface in rawMacroExpressionSurfaces(session)) {
                if (!surface.isQualifiedName) {
                    surface.qualifiedName?.shortName()?.let(::add)
                }
            }
        }

    /** 从发起 Raw CFIR 构建的 session 读取同一文件对象的 expression macro surface。 */
    private fun CfirFile.rawMacroExpressionSurfaces(session: CfirSession): List<MacroSurfaceExpr> {
        val sourceFileIdentity = this@rawMacroExpressionSurfaces.psi ?: return emptyList()
        return buildList {
            session.rawMacroSurfaceUsageStoreOrNull?.let { store ->
                addAll(store.expressionSurfaces(this@rawMacroExpressionSurfaces))
                addAll(store.expressionSurfacesForSourceFile(sourceFileIdentity))
            }
            moduleData.session
                .takeUnless { it === session }
                ?.rawMacroSurfaceUsageStoreOrNull
                ?.let { store ->
                    addAll(store.expressionSurfaces(this@rawMacroExpressionSurfaces))
                    addAll(store.expressionSurfacesForSourceFile(sourceFileIdentity))
                }
        }.distinctBy { it.surfaceId }
    }

    /**
     * 收集文件正文中通过可调用符号间接引用到的所属类 ID。
     *
     * 该集合用于识别只通过成员调用触达的类导入，避免成员解析已经证明导入被使用时
     * 仍把对应类导入报告为未使用。
     */
    private fun CfirFile.collectReferencedImportTargets(session: CfirSession): ReferencedImportTargets {
        val classIds = linkedSetOf<ClassId>()
        val classTargetNames = linkedSetOf<ReferencedClassTarget>()
        val callablePackages = linkedSetOf<FqName>()
        val macroPackages = linkedSetOf<FqName>()
        val macroCallFqNames = linkedSetOf<FqName>()
        for ((_, qualifiedName1, isQualifiedName) in rawMacroExpressionSurfaces(session)) {
            if (!isQualifiedName) continue
            val qualifiedName = qualifiedName1 ?: continue
            macroCallFqNames += qualifiedName
            qualifiedName.parent().takeUnless { it.isRoot }?.let(macroPackages::add)
        }
        accept(
            object : CfirDefaultVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    element.acceptChildren(this)
                }

                override fun visitAnnotation(annotation: CfirAnnotation) {
                    recordMacroAnnotationUsage(annotation, macroPackages, macroCallFqNames, session)
                    annotation.platformAnnotationClassIdOrNull()?.let { classId ->
                        classIds += classId
                        classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
                    }
                    super.visitAnnotation(annotation)
                }

                override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
                    when (ifAvailableExpression.conditionName.asString()) {
                        "level" -> {
                            val classId = ClassId(FqName("ohos.device_info"), Name.identifier("DeviceInfo"))
                            classIds += classId
                            classTargetNames += ReferencedClassTarget(classId, Name.identifier("DeviceInfo"))
                        }

                        "syscap" -> {
                            callablePackages += FqName("ohos.base")
                        }
                    }
                    super.visitIfAvailableExpression(ifAvailableExpression)
                }

                override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
                    resolvedTypeRef.coneType.classId?.let { classId ->
                        classIds += classId
                        (resolvedTypeRef.delegatedTypeRef as? CfirUserTypeRef)
                            ?.qualifier
                            ?.lastOrNull()
                            ?.name
                            ?.let { name -> classTargetNames += ReferencedClassTarget(classId, name) }
                    }
                    super.visitResolvedTypeRef(resolvedTypeRef)
                    resolvedTypeRef.delegatedTypeRef?.accept(this)
                }

                override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
                    val receiver = qualifiedAccessExpression.explicitReceiver as? CfirResolvedQualifier
                    if (receiver != null && receiver.isUnimportedPackageChain()) {
                        qualifiedAccessExpression.typeArguments.forEach { it.accept(this) }
                        return
                    }
                    super.visitQualifiedAccessExpression(qualifiedAccessExpression)
                }

                override fun visitFunctionCall(functionCall: CfirFunctionCall) {
                    val receiver = functionCall.explicitReceiver as? CfirResolvedQualifier
                    if (receiver != null && receiver.isUnimportedPackageChain()) {
                        functionCall.typeArguments.forEach { it.accept(this) }
                        functionCall.argumentList.accept(this)
                        return
                    }
                    super.visitFunctionCall(functionCall)
                }

                /** 限定类型访问的真实 class target 与词法名称共同参与 import 使用判定。 */
                override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
                    if (resolvedQualifier.source != null && !resolvedQualifier.isUnimportedPackageChain()) {
                        resolvedQualifier.qualifierSymbol?.classId?.let { classId ->
                            classIds += classId
                            classTargetNames += ReferencedClassTarget(classId, resolvedQualifier.referenceName)
                        }
                    }
                    super.visitResolvedQualifier(resolvedQualifier)
                }

                override fun visitResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference) {
                    recordCallableImportTargets(
                        resolvedNamedReference.resolvedSymbol,
                        classIds,
                        classTargetNames,
                        callablePackages,
                        session,
                    )
                    super.visitResolvedNamedReference(resolvedNamedReference)
                }

                override fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference) {
                    recordCallAmbiguityImportTargets(
                        errorNamedReference.diagnostic,
                        classIds,
                        classTargetNames,
                        callablePackages,
                        session,
                    )
                    super.visitErrorNamedReference(errorNamedReference)
                }

                override fun visitResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference) {
                    recordCallAmbiguityImportTargets(
                        resolvedErrorReference.diagnostic,
                        classIds,
                        classTargetNames,
                        callablePackages,
                        session,
                    )
                    super.visitResolvedErrorReference(resolvedErrorReference)
                }

                override fun visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase) {
                    recordCallableImportTargets(
                        namedReferenceWithCandidateBase.candidateSymbol,
                        classIds,
                        classTargetNames,
                        callablePackages,
                        session,
                    )
                    super.visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase)
                }
            },
        )
        return ReferencedImportTargets(
            classIds = classIds,
            classTargetNames = classTargetNames,
            callablePackages = callablePackages,
            macroPackages = macroPackages,
            macroCallFqNames = macroCallFqNames,
        )
    }

    /**
     * 官方 AddUsedPackage 在调用失败时仍读取 GetTargets，保留全部调用候选的导出来源。
     * 独立函数引用歧义会清空 target，不消费导入，因此不能把其候选也计入使用图。
     */
    private fun recordCallAmbiguityImportTargets(
        diagnostic: ConeDiagnostic,
        classIds: MutableSet<ClassId>,
        classTargetNames: MutableSet<ReferencedClassTarget>,
        callablePackages: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val ambiguity = diagnostic as? ConeAmbiguityError ?: return
        if (!ambiguity.isCallLike) return
        for (symbol in ambiguity.candidateSymbols) {
            recordCallableImportTargets(symbol, classIds, classTargetNames, callablePackages, session)
        }
    }

    /**
     * 记录 annotation metadata 中的 macro surface 包使用。
     *
     * 声明宏在 construction 或 degraded 路径中可能仍以 annotation 形式保留在 final CFIR；
     * unused-import 判定必须读取 raw-builder 写入的 slot metadata，而不是把它当普通类型引用。
     */
    private fun recordMacroAnnotationUsage(
        annotation: CfirAnnotation,
        macroPackages: MutableSet<FqName>,
        macroCallFqNames: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val annotationCall = annotation as? CfirAnnotationCall ?: return
        val qualifiedName =
            session.annotationMetadataRegistryOrNull
                ?.snapshot(annotationCall)
                ?.qualifiedName
                ?: return
        val packageName = qualifiedName.parent().takeUnless { it.isRoot } ?: return
        macroPackages += packageName
        macroCallFqNames += qualifiedName
    }

    /**
     * 记录 resolved/candidate callable 的声明所属 class。
     *
     * 成员可能以 fake override / substitution override 形式挂在当前 receiver 类型上；
     * unused-import 判定必须同时看原始声明所属 class，才能对齐官方基于 AST target 的使用记录。
     */
    private fun recordCallableImportTargets(
        symbol: CfirBasedSymbol<*>,
        classIds: MutableSet<ClassId>,
        classTargetNames: MutableSet<ReferencedClassTarget>,
        callablePackages: MutableSet<FqName>,
        session: CfirSession,
    ) {
        val callableSymbol = symbol as? CfirCallableSymbol<*> ?: return
        callablePackages += callableSymbol.callableId.packageName
        callableSymbol.callableId.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        callableSymbol.containingClassLookupTag()?.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        val originalSymbol = callableSymbol.unwrapFakeOverridesOrDelegated()
        callablePackages += originalSymbol.callableId.packageName
        originalSymbol.callableId.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }
        originalSymbol.containingClassLookupTag()?.classId?.let { classId ->
            classIds += classId
            classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
        }

        val ownerExtend =
            session.extendProviderOrNull
                ?.getContainingExtend(originalSymbol)
                ?: return
        for (typeParameter in ownerExtend.typeParameters) {
            for (bound in typeParameter.bounds) {
                bound.coneTypeOrNull?.classId?.let { classId ->
                    classIds += classId
                    classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
                }
            }
        }
        for (superTypeRef in ownerExtend.superTypeRefs) {
            superTypeRef.coneTypeOrNull?.classId?.let { classId ->
                classIds += classId
                classTargetNames += ReferencedClassTarget(classId, classId.shortClassName)
            }
        }
    }

    /**
     * 判断当前 import 是否解析到了正文引用集合中的任一类目标。
     *
     * 该检查只使用 import binding store 中记录的类目标，确保 unused-import 判定与
     * 导入解析阶段看到的真实目标保持一致。
     */
    private fun CfirImport.referencesAnyClassId(
        referencedTargets: ReferencedImportTargets,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
    ): Boolean {
        val importedName = aliasName ?: importedFqName?.shortName() ?: return false
        val bindingTargets =
            importBindingsByImport[this]
                ?.targets
                .orEmpty()
                .filterIsInstance<CfirResolvedImportTarget.ClassLike>()
        if (bindingTargets.isEmpty()) return false

        if (bindingTargets.any { target ->
                ReferencedClassTarget(target.classId, importedName) in referencedTargets.classTargetNames
            }
        ) {
            return true
        }

        // A resolved type/pattern may no longer retain its source name. Preserve the
        // official target-based fact in that case, but only when no sibling import
        // introduces the same declaration under another name (the alias case in 014).
        val targetClassIds = bindingTargets.mapTo(linkedSetOf()) { it.classId }
        val hasSiblingBindingForSameTarget =
            importBindingsByImport
                .filterKeys { it !== this }
                .values
                .flatMap { binding -> binding.targets.filterIsInstance<CfirResolvedImportTarget.ClassLike>() }
                .any { it.classId in targetClassIds }
        return !hasSiblingBindingForSameTarget && targetClassIds.any { it in referencedTargets.classIds }
    }

    /**
     * 判断星号导入的目标包中是否有任一 class-like 或 callable 被当前文件解析使用。
     */
    private fun CfirImport.referencesAnyStarImportedTarget(
        referencedTargets: ReferencedImportTargets,
        referencedNames: Set<Name>,
        session: CfirSession,
    ): Boolean {
        val packageFqName = importedFqName ?: return false
        return referencedTargets.classIds.any { it.packageFqName == packageFqName } ||
            packageFqName in referencedTargets.callablePackages ||
            packageFqName in referencedTargets.macroPackages ||
            referencedTargets.classIds.any { classId ->
                session.symbolProvider.getClassLikeSymbolByClassId(
                    ClassId(packageFqName, classId.shortClassName),
                ) != null
            } ||
            referencedNames.any { name -> session.symbolProvider.hasTopLevelName(packageFqName, name) }
    }

    /**
     * 判断普通包导入是否被限定 macro 调用消费。
     *
     * macro construction 记录的是解析后的定义包使用事实；对于 `import a` 后的
     * `@a.Derive`，final CFIR 已经不一定保留原始限定调用，因此 unused-import 需要
     * 直接按导入包名查询 construction registry。
     */
    private fun CfirImport.referencesUsedMacroPackage(
        file: CfirFile,
        session: CfirSession,
        importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
    ): Boolean {
        val importedFqName = importedFqName ?: return false
        val registry = session.macroExpansionRegistry ?: return false
        val usedMacroNames = registry.usedMacroNames(file, importedFqName)
        if (usedMacroNames.isEmpty()) return false

        val resolvedBinding = importBindingsByImport[this]
        if (resolvedBinding != null) {
            return resolvedBinding.targets.any { it is CfirResolvedImportTarget.Package }
        }

        return session.symbolProvider.hasPackage(importedFqName)
    }

    /**
     * 判断指定包是否通过 source/delegated provider 暴露给定顶层名称。
     *
     * 这里使用 symbol provider 的 reexport 后视图，覆盖 `public import a.*` 再被
     * `import pkg.*` 消费的路径，避免星号导入只按真实声明包名判断而误报未使用。
     */
    private fun org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider.hasTopLevelName(
        packageFqName: FqName,
        name: Name,
    ): Boolean {
        if (getClassLikeSymbolByClassId(ClassId(packageFqName, name)) != null) return true
        return getTopLevelCallableSymbols(packageFqName, name).isNotEmpty()
    }

    /**
     * 当前文件中已解析引用触达的 import 目标集合。
     */
    private data class ReferencedImportTargets(
        val classIds: Set<ClassId>,
        val classTargetNames: Set<ReferencedClassTarget>,
        val callablePackages: Set<FqName>,
        val macroPackages: Set<FqName>,
        /** Raw-builder annotation metadata identifies the exact macro/custom annotation target. */
        val macroCallFqNames: Set<FqName>,
    )

    /** 判断包限定符链是否源自未导入直接书写的裸包前缀（如 `std.core.println`）。 */
    private fun CfirResolvedQualifier.isUnimportedPackageChain(): Boolean =
        generateSequence(this) { it.explicitParent }.any { it.nonFatalDiagnostics.isNotEmpty() }

    /** 官方 unused-import 使用图中的 `(identifier, declaration target)` 配对。 */
    private data class ReferencedClassTarget(
        val classId: ClassId,
        val referencedName: Name,
    )

    /**
     * unused-import 判定使用的名称引用与解析目标引用集合。
     */
    private data class ImportUsage(
        val names: Set<Name>,
        val targets: ReferencedImportTargets,
    )
}
