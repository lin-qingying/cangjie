package org.cangnova.cangjie.analysis.api.cfir.references

import org.cangnova.cangjie.analysis.api.cfir.CaCfirSession
import org.cangnova.cangjie.analysis.api.cfir.CaSymbolByCfirBuilder
import org.cangnova.cangjie.analysis.api.cfir.buildSymbol
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibrarySourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.cfir.CfirQualifierPart
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.builder.buildImport
import org.cangnova.cangjie.cfir.diagnostic.ConeUnmatchedTypeArgumentsError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.expressions.CfirResolvable
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirSuperReference
import org.cangnova.cangjie.cfir.references.CfirThisReference
import org.cangnova.cangjie.cfir.resolve.getContainingClassSymbol
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOrigin
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.resolveImportBinding
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportTarget
import org.cangnova.cangjie.cfir.resolve.services.resolveSymbols
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.abbreviatedTypeOrSelf
import org.cangnova.cangjie.cfir.types.optionElementType
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnumPattern
import org.cangnova.cangjie.psi.CjImportGroup
import org.cangnova.cangjie.psi.CjImportItem
import org.cangnova.cangjie.psi.CjImportPathOwner
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjOptionType
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.CjValueArgumentName
import org.cangnova.cangjie.psi.CjVarOrEnumPattern
import org.cangnova.cangjie.psi.psiUtil.getStrictParentOfType
import org.cangnova.cangjie.psi.psiUtil.isImportDirectiveExpression
import org.cangnova.cangjie.source.psi

/**
 * simple-name reference 到 Analysis API symbol 的解析桥。
 *
 * 对齐 Kotlin `FirReferenceResolveHelper.resolveSimpleNameReference` 的职责：
 * PSI 侧只决定要解析哪个表达式，CFIR 侧根据 resolved/candidate/error reference
 * 统一转换为公开 symbol。仓颉没有 Kotlin 的 safe-call、synthetic Java property、
 * resolved qualifier 等语义，因此这些分支不出现。
 */
internal object CfirReferenceResolveHelper {
    /**
     * 解析一个简单名引用并返回公开 Analysis API 符号集合。
     */
    fun resolveSimpleNameReference(
        ref: CaCfirSimpleNameReference,
        analysisSession: CaCfirSession,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        val expression = ref.expression
        val symbolBuilder = analysisSession.cfirSymbolBuilder

        // 命名实参标签没有独立 CFIR 节点；交给元素级 resolver 使用所属调用的参数映射。
        if (expression is CjNameReferenceExpression && expression.parent is CjValueArgumentName) {
            return with(analysisSession) { expression.resolveSymbols() }
        }

        // 组织限定符不是包名，没有对应的声明符号；不得进入普通名称解析。
        val pathOwner = expression.getStrictParentOfType<CjImportPathOwner>()
        if (pathOwner?.organizationReference === expression) return emptyList()

        if (expression.isImportDirectiveExpression()) {
            return getSymbolsByImportDirective(expression, analysisSession, symbolBuilder)
        }

        // `package a.b` 语句的每个包段解析到对应的包前缀符号，支持导航与快速文档。
        val packageDirective = expression.getStrictParentOfType<CjPackageDirective>()
        if (packageDirective != null && expression in packageDirective.packageNames) {
            val selectedFqName = packageDirective.getFqName(expression)
            return if (selectedFqName.isRoot) {
                emptyList()
            } else {
                listOfNotNull(symbolBuilder.createPackageSymbolIfOneExists(selectedFqName, packageDirective.organizationName))
            }
        }

        val adjustedResolutionExpression = adjustResolutionExpression(expression)
        val cfir =
            adjustedResolutionExpression.getOrBuildCfir(analysisSession.resolutionFacade)
                ?: (expression.parent as? CjDotQualifiedExpression)
                    ?.takeIf { it.selectorExpression === expression }
                    ?.getOrBuildCfir(analysisSession.resolutionFacade) as? CfirResolvedQualifier

        if (expression.patternConstructorOwner() != null) {
            // 名字位置由正式 LL mapping 给出实际引用；失败候选不能变成 constructor 使用身份。
            val reference = cfir as? CfirResolvedNamedReference ?: return emptyList()
            if (reference is CfirDiagnosticHolder) return emptyList()
            return reference.toCaTargetSymbols(symbolBuilder)
        }

        if (cfir is CfirQualifierPart) {
            return getSymbolsByUserTypeQualifierPart(expression, analysisSession, symbolBuilder)
        }

        val result =
            when (cfir) {
                is org.cangnova.cangjie.cfir.expressions.CfirAssignment -> {
                    if (expression is org.cangnova.cangjie.psi.CjOperationReferenceExpression) {
                        emptyList()
                    } else {
                        (cfir.lValue as? org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression)
                            ?.calleeReference
                            ?.toCaTargetSymbols(symbolBuilder)
                            .orEmpty()
                    }
                }

                is CfirResolvedQualifier -> {
                    getSymbolsByResolvedQualifier(cfir, symbolBuilder)
                }

                is CfirResolvedTypeRef -> {
                    getSymbolsForResolvedTypeRef(cfir, expression, analysisSession, symbolBuilder)
                }

                is CfirTypeParameter -> {
                    listOf(symbolBuilder.buildSymbol(cfir.symbol))
                }

                is CfirResolvable -> {
                    getSymbolsByResolvable(cfir, symbolBuilder)
                }

                is CfirResolvedNamedReference -> {
                    cfir.toCaTargetSymbols(symbolBuilder)
                }

                is CfirErrorNamedReference -> {
                    cfir.toCaTargetSymbols(symbolBuilder)
                }

                else -> {
                    emptyList()
                }
            }
        return result
    }

    /** 将包或类型限定符 CFIR 节点映射为公开 classifier 或 package 符号。 */
    internal fun getSymbolsByResolvedQualifier(
        qualifier: CfirResolvedQualifier,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        qualifier.qualifierSymbol?.let { return listOf(symbolBuilder.buildSymbol(it)) }
        if (qualifier.packageFqName.isRoot) return emptyList()
        return listOfNotNull(
            symbolBuilder.createPackageSymbolIfOneExists(qualifier.packageFqName, qualifier.organizationName),
        )
    }

    /**
     * 调用表达式中的 callee 简单名需要提升到整个 call 表达式参与 CFIR 查询。
     */
    private fun adjustResolutionExpression(expression: CjSimpleNameExpression): org.cangnova.cangjie.psi.CjElement {
        val parentAsCall = expression.parent as? CjCallExpression
        return parentAsCall ?: expression
    }

    /**
     * 解析用户类型 qualifier 中可作为目标的简单名。
     */
    private fun getSymbolsByUserTypeQualifierPart(
        expression: CjSimpleNameExpression,
        analysisSession: CaCfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        val typeReference = expression.getStrictParentOfType<CjTypeReference>() ?: return emptyList()
        val typeReferenceCfir = typeReference.getOrBuildCfir(analysisSession.resolutionFacade)
        val resolvedTypeRef = typeReferenceCfir as? CfirResolvedTypeRef
        if (resolvedTypeRef == null) {
            return emptyList()
        }

        return getSymbolsForResolvedTypeRef(resolvedTypeRef, expression, analysisSession, symbolBuilder)
    }

    /**
     * 类型末段定位声明；外层限定段逐级定位包含类型，越过类型边界后只解析选中的包前缀。
     * 直接沿 user-type 的 qualifier 链读取，CJO 不需要展开 AST 或创建源码解析产品。
     *
     * 若 `expression` 位于仓颉 `?T` / `??T` / `?pkg.Type` 语法糖内部，外层 `CjTypeReference`
     * 对应的 `typeRef.coneType` 是 `std.core.Option<...>`；此处必须按外层 `CjOptionType` 的
     * 实际嵌套层数解包出内层类型实参，避免把 `T` 错解析成 `std.core.Option`。
     */
    fun getSymbolsForResolvedTypeRef(
        typeRef: CfirResolvedTypeRef,
        expression: CjSimpleNameExpression,
        analysisSession: CaCfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        val optionNestingDepth = expression.enclosingOptionTypeDepth(typeRef)
        val effectiveConeType = typeRef.coneType.unwrapOptionSugarTypes(optionNestingDepth)
        if (!expression.isPartOfUserTypeRefQualifier()) {
            return listOfNotNull(
                effectiveConeType.toTargetSymbol(typeRef, analysisSession, symbolBuilder),
            )
        }
        val selected = expression.parent as? CjUserType ?: return emptyList()
        val classifiersToSkip = generateSequence(selected) { it.parent as? CjUserType }.count() - 1
        var classifier = effectiveConeType.abbreviatedTypeOrSelf.toSymbol(typeRef.resolutionSession(analysisSession))
        repeat(classifiersToSkip) { classifier = classifier?.getContainingClassSymbol() }
        classifier?.let { return listOf(symbolBuilder.buildSymbol(it)) }

        val references = generateSequence(selected) { it.qualifier }.toList().asReversed()
        val names = references.map { it.referenceExpression?.referencedName ?: return emptyList() }
        // 若类型引用已解析出真实目标，优先按首段导入包或已解析类所属包恢复真实包路径与组织名，
        // 避免把 `import std.core; let x: core.String` 误拼为顶层包 `core`。
        val targetClassId =
            (
                effectiveConeType.abbreviatedTypeOrSelf.toSymbol(typeRef.resolutionSession(analysisSession))
                    as? org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol<*>
            )?.classId
        if (names.size == 1 && targetClassId != null && !targetClassId.packageFqName.isRoot) {
            val importedPackage = resolveImportedPackageForUserType(selected, names.single(), targetClassId.packageFqName)
            if (importedPackage != null) {
                return listOfNotNull(
                    symbolBuilder.createPackageSymbolIfOneExists(importedPackage.first, importedPackage.second),
                )
            }
        }
        return listOfNotNull(symbolBuilder.createPackageSymbolIfOneExists(FqName.fromSegments(names)))
    }

    /**
     * 统计 `element` 向上到外层 `CjTypeReference` 之间直接包裹的 `CjOptionType` 语法糖层数。
     *
     * 例如：`?T` 返回 1，`??T` 返回 2，`?Array<Byte>` 中的 `Array` 返回 1 而 `Byte` 拥有自己的
     * 内层 `CjTypeReference` 因此返回 0。
     */
    internal fun CjElement.enclosingOptionTypeDepth(typeRef: CfirResolvedTypeRef): Int {
        val anchorPsi = typeRef.source?.psi
        var depth = 0
        var current: com.intellij.psi.PsiElement? =
            when (this) {
                is CjSimpleNameExpression -> parent
                else -> this
            }
        while (current != null) {
            if (current === anchorPsi) {
                if (current is CjOptionType) depth++
                break
            }
            when (current) {
                is CjUserType -> {
                    current = current.parent
                }

                is CjOptionType -> {
                    depth++
                    current = current.parent
                }

                is CjTypeReference -> {
                    break
                }

                else -> {
                    break
                }
            }
        }
        return depth
    }

    /**
     * 按 `?` 语法糖层数解包 `Option<...>` 的内层类型实参；若某层并非 `Option`（如语义错误回退），
     * 立即停止并返回当前类型。
     */
    internal fun ConeCangJieType.unwrapOptionSugarTypes(depth: Int): ConeCangJieType {
        var current = this
        repeat(depth) {
            current = current.optionElementType ?: return current
        }
        return current
    }

    /**
     * 解析类型限定符首段是否来自当前文件的显式包导入（含别名与组织限定），
     * 例如 `import std.core` / `import std.collection as col` / `import org::a.b`。
     */
    private fun resolveImportedPackageForUserType(
        selected: CjUserType,
        firstSegment: String,
        targetPackageFqName: FqName,
    ): Pair<FqName, org.cangnova.cangjie.name.Name?>? {
        val file = selected.containingFile as? org.cangnova.cangjie.psi.CjFile ?: return null
        for (directive in file.importDirectives) {
            for (item in directive.importItems) {
                if (item.isAllUnder) continue
                val importedFqName = item.importedFqName ?: continue
                val effectiveName = item.aliasName ?: importedFqName.shortName().asString()
                if (effectiveName == firstSegment && importedFqName == targetPackageFqName) {
                    return importedFqName to item.organizationName
                }
            }
        }
        return null
    }

    /**
     * 判断简单名是否只是用户类型限定路径中的中间片段。
     */
    internal fun isPartOfUserTypeRefQualifier(expression: CjSimpleNameExpression): Boolean = expression.isPartOfUserTypeRefQualifier()

    private fun CjSimpleNameExpression.isPartOfUserTypeRefQualifier(): Boolean {
        var currentParent = parent
        while (currentParent is CjUserType) {
            if (currentParent.referenceExpression == null) break
            if (currentParent.referenceExpression !== this) return true
            currentParent = currentParent.parent
        }
        return false
    }

    /**
     * 当简单名正好是 pattern 的 constructor 名字时，返回承载它的 pattern 节点。
     *
     * 只接受 constructor 位置：`CjEnumPattern.expression` 或 `CjVarOrEnumPattern.reference`；
     * 嵌套 binding pattern 的名字不进入这条路径。
     */
    private fun CjSimpleNameExpression.patternConstructorOwner(): CjElement? {
        var current: com.intellij.psi.PsiElement? = this
        while (current != null) {
            when (current) {
                is CjEnumPattern -> return current.takeIf { pattern ->
                    when (val expression = pattern.expression) {
                        // 限定名 pattern：只有 selector 本身是 constructor 名字；receiver（`E`）
                        // 和 selector 上类型实参里的名字都不是 constructor。
                        is CjDotQualifiedExpression -> expression.selectorExpression === this
                        else -> expression === this
                    }
                }

                is CjVarOrEnumPattern -> return current.takeIf { it.reference === this }
            }
            current = current.parent
        }
        return null
    }

    /**
     * 对齐 Kotlin `getSymbolsByResolvedImport` 的 owner：import reference 的解析也留在 reference helper 内。
     *
     * 仓颉没有 Kotlin 的 `FirResolvedImport` + `FirExplicitSimpleImportingScope` 组合入口，
     * 这里改为复用仓颉现有的 import 绑定解析模型：按导入项计算当前 simple-name
     * 在完整导入路径中的选中 FQ 名，再把它解析成 package / class-like / callable 符号。
     */
    private fun getSymbolsByImportDirective(
        expression: CjSimpleNameExpression,
        analysisSession: CaCfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        val owner = expression.getStrictParentOfType<CjImportPathOwner>() ?: return emptyList()
        val selectedFqName = owner.selectedFqNameFor(expression) ?: return emptyList()
        val bindingTargets = resolveImportTargets(
            analysisSession = analysisSession,
            owner = owner,
            expression = expression,
            selectedFqName = selectedFqName,
        )

        return buildList {
            bindingTargets.forEach { target ->
                when (target) {
                    is CfirResolvedImportTarget.Package -> {
                        symbolBuilder.createPackageSymbolIfOneExists(target.fqName, target.organizationName)?.let(::add)
                    }

                    is CfirResolvedImportTarget.ClassLike -> {
                        target.resolveSymbols(analysisSession.cfirSession.symbolProvider)
                            .mapTo(this) { symbol -> symbolBuilder.buildSymbol(symbol) }
                    }

                    is CfirResolvedImportTarget.Callable -> {
                        target.resolveSymbols(analysisSession.cfirSession.symbolProvider)
                            .mapTo(this) { callable -> symbolBuilder.buildSymbol(callable) }
                    }
                }
            }
        }
    }

    /**
     * 解析 import 项在当前 simple-name 位置选择出的 CFIR import targets。
     */
    private fun resolveImportTargets(
        analysisSession: CaCfirSession,
        owner: CjImportPathOwner,
        expression: CjSimpleNameExpression,
        selectedFqName: FqName,
    ): List<CfirResolvedImportTarget> {
        // 前缀及路径中间段只能表示包。用 all-under 的绑定查询禁止把它们解析为成员。
        val isPackagePath = owner !is CjImportItem || owner.isAllUnder ||
            collectSimpleNames(owner.importedReference).lastOrNull() !== expression
        val importDirective = buildImport {
            importedFqName = selectedFqName
            organizationName = when (owner) {
                is CjImportItem -> owner.organizationName
                is CjImportGroup -> owner.organizationName
                else -> error("Unexpected import path owner: ${owner::class}")
            }
            isAllUnder = isPackagePath
        }
        return analysisSession.cfirSession.resolveImportBinding(
            importDirective,
            CfirLookupOrigin.EXPLICIT_IMPORT,
            allowPackagePrefix = isPackagePath,
        ).targets
    }

    /**
     * 计算 import 路径中当前 simple-name 对应的 FQ name。
     */
    private fun CjImportPathOwner.selectedFqNameFor(expression: CjSimpleNameExpression): FqName? {
        val segments = collectSimpleNames(importedReference)
        val currentIndex = segments.indexOf(expression)
        if (currentIndex < 0) return null
        val localPath = FqName.fromSegments(segments.take(currentIndex + 1).map { it.referencedName })
        val group = (this as? CjImportItem)?.importGroup ?: return localPath
        // 裸花括号分组不添加路径；已出现但损坏的前缀不能被当成空前缀。
        val prefix = group.localFqName
        if (prefix == null && group.importedReference != null) return null
        return if (prefix == null) localPath else prefix.child(localPath)
    }

    /**
     * 收集 import reference 表达式中的简单名片段。
     */
    private fun collectSimpleNames(expression: org.cangnova.cangjie.psi.CjExpression?): List<CjSimpleNameExpression> {
        return when (expression) {
            is CjDotQualifiedExpression -> buildList {
                addAll(collectSimpleNames(expression.receiverExpression))
                addAll(collectSimpleNames(expression.selectorExpression))
            }

            is CjSimpleNameExpression -> listOf(expression)
            else -> emptyList()
        }
    }

    /**
     * 从可解析 CFIR 元素的 callee reference 中提取目标符号。
     */
    private fun getSymbolsByResolvable(
        cfir: CfirResolvable,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): Collection<org.cangnova.cangjie.analysis.api.symbols.CaSymbol> {
        return cfir.calleeReference.toCaTargetSymbols(symbolBuilder)
    }

    /**
     * 从已解析类型引用恢复目标符号。
     */
    internal fun CfirResolvedTypeRef.toTargetSymbol(
        analysisSession: CaCfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): org.cangnova.cangjie.analysis.api.symbols.CaSymbol? = coneType.toTargetSymbol(this, analysisSession, symbolBuilder)

    private fun ConeCangJieType.toTargetSymbol(
        typeRef: CfirResolvedTypeRef,
        analysisSession: CaCfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): org.cangnova.cangjie.analysis.api.symbols.CaSymbol? {
        val symbol = toTargetSymbol(typeRef.resolutionSession(analysisSession), symbolBuilder)
        return symbol ?: run {
            val diagnostic = (typeRef as? CfirErrorTypeRef)?.diagnostic as? ConeUnmatchedTypeArgumentsError
            diagnostic?.symbol?.buildSymbol(symbolBuilder)
        }
    }

    /**
     * 从 Cone 类型恢复引用解析目标符号。
     */
    private fun ConeCangJieType.toTargetSymbol(
        session: CfirSession,
        symbolBuilder: CaSymbolByCfirBuilder,
    ): org.cangnova.cangjie.analysis.api.symbols.CaSymbol? {
        val targetType = abbreviatedTypeOrSelf
        val resolvedSymbol =
            when (targetType) {
                is ConeTypeAliasType -> targetType.classId.toSymbol(session)
                is ConeLookupTagBasedType -> targetType.lookupTag.toSymbol(session)
                else -> null
            }
        val symbol =
            resolvedSymbol ?: run {
                val diagnostic = (this as? ConeErrorType)?.diagnostic
                (diagnostic as? ConeUnmatchedTypeArgumentsError)?.symbol
            }
        return symbol?.buildSymbol(symbolBuilder)
    }

    /** CJO 签名的 lookup tag 必须由同一二进制所属会话解释，不能交给其可解析源码视图重新查找。 */
    private fun CfirResolvedTypeRef.resolutionSession(analysisSession: CaCfirSession): CfirSession {
        val psi = source?.psi as? CjElement
        return if (psi != null && psi.containingCjFile.isCompiled) {
            val facade = analysisSession.resolutionFacade
            val module = CangJieProjectStructureProvider.getModule(analysisSession.project, psi, useSiteModule = null)
            val binaryModule = if (module is CaLibrarySourceModule) module.binaryLibraryModule else module
            facade.getSessionFor(binaryModule)
        } else {
            analysisSession.cfirSession
        }
    }
}

/**
 * [CfirReferenceResolveHelper.toTargetSymbol] 的顶层桥接。
 *
 * 原实现是 helper object 的成员扩展，调用方无法直接导入；这里以顶层函数暴露同一语义，
 * 供 CFIR resolver 的元素级符号解析路径复用，避免复制类型到符号的还原逻辑。
 */
internal fun CfirResolvedTypeRef.toCaTargetSymbol(
    analysisSession: CaCfirSession,
    symbolBuilder: CaSymbolByCfirBuilder,
): org.cangnova.cangjie.analysis.api.symbols.CaSymbol? =
    with(CfirReferenceResolveHelper) { toTargetSymbol(analysisSession, symbolBuilder) }
