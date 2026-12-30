package org.cangnova.cangjie.cfir.resolve

import org.cangnova.cangjie.cfir.declarations.CfirMemberDeclaration
import org.cangnova.cangjie.cfir.declarations.declarationAvailabilityProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessContext
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityResult
import org.cangnova.cangjie.cfir.resolve.providers.CfirLookupOrigin
import org.cangnova.cangjie.cfir.resolve.providers.lookupOriginForAccessibility
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.scopes.CfirScope
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.accessibilityChecker
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.supportsCjmpDeclarationModel
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.declarations.declarationSiteId
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassifierSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.Name

/**
 * 类型与构造目标 classifier 的统一候选收集器。
 *
 * scope 只提供结构符号、替换器与查找来源；本收集器在每个候选进入解析器时，使用完整
 * [CfirAccessContext] 调用 session 级可访问性服务。类型解析、tower classifier、限定符
 * 成员和构造调用因此不会再各自回放 package/import/provider 查找。
 */
internal class CfirTypeCandidateCollector(
    private val session: CfirSession,
    private val context: CfirAccessContext,
) {
    /** 单个 classifier 候选及其 use-site 结构元数据。 */
    data class TypeCandidate(
        val symbol: CfirClassifierSymbol<*>,
        val substitutor: ConeSubstitutor?,
        val lookupOrigin: CfirLookupOrigin,
        /** 产生候选的确切 scope；已知 ClassId 的 provider 聚合没有词法 scope。 */
        val scope: CfirScope? = null,
    )

    /**
     * 返回第一个含可访问候选的 scope 层，并保留该层全部候选。
     *
     * 不可发现的 classifier 不会阻断低优先级 scope；同层先按官方 SPECIFIC 类型名优先级
     * 选择，否则保留全部可访问候选，由上层解析器执行歧义处理。
     */
    fun firstVisibleScopeCandidates(
        scopes: Iterable<CfirScope>,
        name: Name,
    ): List<TypeCandidate> {
        for (scope in scopes) {
            val candidates = candidatesFromScope(scope, name)
            if (candidates.isNotEmpty()) return candidates
        }
        return emptyList()
    }

    /**
     * 类型位置简单名在 scope 链上的解析结果。
     */
    sealed interface SimpleTypeNameLookup {
        /** 命中候选；保留首个含候选 scope 层级的全部可访问 classifier。 */
        data class Classifiers(val candidates: List<TypeCandidate>) : SimpleTypeNameLookup

        /**
         * 名字被更内层作用域中的非类型声明遮蔽。
         *
         * 官方 `PreCheck::GetTyFromASTType` 在筛掉非类型声明后 candidates 为空，
         * 而原始声明集合非空，此时报 `not_a_type`。
         *
         * [hasNonMacroBinding] 区分“只被宏名遮蔽”和“被普通值/函数遮蔽”：注解位置上的
         * 宏名不应报类型诊断，而普通 callable 仍必须报。
         */
        data class ShadowedByNonTypeDeclaration(
            val hasNonMacroBinding: Boolean,
        ) : SimpleTypeNameLookup

        /** 所有作用域都没有该名字；官方报 `undeclared_type_name`。 */
        data object NotDeclared : SimpleTypeNameLookup

        /** 实际命名空间仍等待宏输出，空候选不是 NotDeclared 证明。 */
        data class Incomplete(
            val diagnostic: org.cangnova.cangjie.cfir.types.ConeDiagnostic,
        ) : SimpleTypeNameLookup
    }

    /**
     * 按官方统一命名空间规则解析类型位置上的简单名。
     *
     * 官方先取同名声明的完整集合，再筛出类型声明，因此"本层没有 classifier"并不等于
     * "可以继续向外层找类型"：更内层的同名值成员或函数已经挡住了外层类型名。这里把
     * 遮蔽事实和候选一起返回，交给 [org.cangnova.cangjie.cfir.resolve.CfirTypeResolver]
     * 区分 `not_a_type` 与 `undeclared_type_name`。
     *
     * [exemptDeclarationTypeRef] 是当前正在解析的类型引用，对应官方 `IsNodeInVarDecl`：
     * 声明自身的签名允许引用与自身同名的外层类型（`var Foo: Foo`），不能被自己遮蔽。
     */
    fun lookupSimpleTypeName(
        scopes: Iterable<CfirScope>,
        name: Name,
        exemptDeclarationTypeRef: CfirTypeRef?,
    ): SimpleTypeNameLookup {
        for (scope in scopes) {
            val incomplete =
                (scope as? org.cangnova.cangjie.cfir.scopes.CfirLookupCompletenessScope)
                    ?.lookupIncompleteDiagnostics(
                        name,
                    ).orEmpty()
            if (!scope.mayContainName(name) && incomplete.isEmpty()) continue
            val candidates = candidatesFromScope(scope, name)
            if (candidates.isNotEmpty()) return SimpleTypeNameLookup.Classifiers(candidates)
            ownNonTypeShadowing(scope, name, exemptDeclarationTypeRef)?.let { return it }
            incomplete.firstOrNull()?.let {
                return SimpleTypeNameLookup.Incomplete(it)
            }
        }
        return SimpleTypeNameLookup.NotDeclared
    }

    /**
     * 判断 [scope] 自身是否把 [name] 绑定到会遮蔽类型名的非类型声明。
     *
     * 返回 `null` 表示没有绑定；否则携带“是否存在普通（非宏）绑定”。宏名在注解位置
     * 仍由调用方决定不报类型诊断，但在普通类型位置仍应遮蔽。
     */
    private fun ownNonTypeShadowing(
        scope: CfirScope,
        name: Name,
        exemptDeclarationTypeRef: CfirTypeRef?,
    ): SimpleTypeNameLookup.ShadowedByNonTypeDeclaration? {
        var hasAnyBinding = false
        var hasNonMacroBinding = false
        scope.processOwnNonTypeBindingsByName(name) { symbol ->
            // enum 构造器不是注解/类型目标，不参与简单类型名的“非类型遮蔽”判定。
            if (symbol is CfirEnumConstructorSymbol) return@processOwnNonTypeBindingsByName
            if (!symbol.isExemptFromShadowing(exemptDeclarationTypeRef)) {
                hasAnyBinding = true
                if (!symbol.isMacroLikeName(session)) {
                    hasNonMacroBinding = true
                }
            }
        }
        return if (hasAnyBinding) {
            SimpleTypeNameLookup.ShadowedByNonTypeDeclaration(hasNonMacroBinding)
        } else {
            null
        }
    }

    /**
     * 该绑定是否就是当前正在解析的声明自身（官方 `IsNodeInVarDecl` 的等价判定）。
     *
     * 声明自身的类型注解允许引用同名外层类型，因此必须从遮蔽判定中排除。identity 命中
     * 覆盖 `var Foo: Foo` 这类直接形态；偏移包含覆盖声明 source 已经物化的其余形态。
     */
    private fun CfirCallableSymbol<*>.isExemptFromShadowing(exemptDeclarationTypeRef: CfirTypeRef?): Boolean {
        if (exemptDeclarationTypeRef == null) return false
        val declaration = cfir
        if (declaration.returnTypeRef === exemptDeclarationTypeRef) return true
        val declarationSource = declaration.source ?: return false
        val referenceSource = exemptDeclarationTypeRef.source ?: return false
        return declarationSource.startOffset <= referenceSource.startOffset &&
            referenceSource.endOffset <= declarationSource.endOffset
    }

    /** 返回第一个可访问 classifier 候选。 */
    fun firstVisibleScopeCandidate(
        scopes: Iterable<CfirScope>,
        name: Name,
    ): TypeCandidate? = firstVisibleScopeCandidates(scopes, name).firstOrNull()

    /** 从一个确定 scope 中收集可访问 classifier，并保留 use-site substitutor。 */
    fun candidatesFromScope(
        scope: CfirScope,
        name: Name,
    ): List<TypeCandidate> {
        if (!scope.mayContainName(name)) return emptyList()
        val lookupOrigin = scope.lookupOriginForAccessibility()
        val result = mutableListOf<TypeCandidate>()
        scope.processClassifiersByNameWithSubstitution(name) { symbol, substitutor ->
            if (isAccessible(symbol, lookupOrigin)) {
                result += TypeCandidate(symbol, substitutor, lookupOrigin, scope)
            }
        }
        return selectTypeNameCandidates(result.distinctBy(TypeCandidate::symbol))
    }

    /**
     * 聚合已确定 [classId] 的完整重声明候选。
     *
     * 此入口用于已确定的包限定域；词法 scope 查询直接消费该层候选，不再扩展到 provider。
     * 聚合候选仍逐个经过同一 checker，不能因已知 ClassId 绕过访问控制。
     */
    fun collectClassIdCandidates(
        classId: ClassId,
        lookupOrigin: CfirLookupOrigin,
    ): List<TypeCandidate> = selectTypeNameCandidates(buildList {
        session.declarationAvailabilityProvider.classLikeCandidates(classId).forEach { symbol ->
            add(
                TypeCandidate(
                    symbol = symbol,
                    substitutor = null,
                    lookupOrigin = lookupOrigin,
                ),
            )
        }
    }.distinctBy(TypeCandidate::symbol).filter { candidate ->
        isAccessible(candidate.symbol, candidate.lookupOrigin)
    })

    /**
     * 收集已经由 package namespace 选出的 class-like 候选并执行统一可访问性检查。
     *
     * 与 [collectClassIdCandidates] 不同，这里不得按 ClassId 再次查询 declaration availability：
     * namespace provider 已决定当前组织及 public reexport 可见的完整候选集合。
     */
    fun collectPackageNamespaceCandidates(
        symbols: Iterable<CfirClassLikeSymbol<*>>,
        lookupOrigin: CfirLookupOrigin,
    ): List<TypeCandidate> = selectTypeNameCandidates(symbols.map { symbol ->
        TypeCandidate(
            symbol = symbol,
            substitutor = null,
            lookupOrigin = lookupOrigin,
        )
    }.distinctBy(TypeCandidate::symbol).filter { candidate ->
        isAccessible(candidate.symbol, candidate.lookupOrigin)
    })

    /** 官方 PreCheck 在已确定的同一查找层优先首个 SPECIFIC，不检查配对、种类或泛型。 */
    private fun selectTypeNameCandidates(candidates: List<TypeCandidate>): List<TypeCandidate> {
        if (!session.languageVersionSettings.supportsCjmpDeclarationModel()) return candidates
        val specific = candidates.firstOrNull { (it.symbol.cfir as? CfirMemberDeclaration)?.status?.isSpecific == true }
        return if (specific == null) candidates else listOf(specific)
    }

    /** classifier 以其真实查找来源进入唯一可访问性服务。 */
    private fun isAccessible(
        symbol: CfirClassifierSymbol<*>,
        lookupOrigin: CfirLookupOrigin,
    ): Boolean {
        val classLike = symbol as? CfirClassLikeSymbol<*> ?: return true
        val result = session.accessibilityChecker.checkClassLike(
            classLike,
            context.copy(
                lookupOrigin = lookupOrigin,
            ),
        )
        return result is CfirAccessibilityResult.Accessible
    }
}
