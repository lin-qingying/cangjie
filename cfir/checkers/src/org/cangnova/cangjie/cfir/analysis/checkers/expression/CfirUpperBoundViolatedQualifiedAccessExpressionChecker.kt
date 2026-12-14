package org.cangnova.cangjie.cfir.analysis.checkers.expression

import org.cangnova.cangjie.cfir.analysis.checkers.checkUpperBoundViolated
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.checkUpperBoundViolatedForTypealiasExpansion
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.accessContext
import org.cangnova.cangjie.cfir.analysis.checkers.createGenericUseSiteSubstitutor
import org.cangnova.cangjie.cfir.analysis.diagnostics.hasExplicitTypeArgumentConstraintMismatch
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRefsOwner
import org.cangnova.cangjie.cfir.diagnostic.ConeConstraintSystemHasContradiction
import org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.providers.createCallableOwnerUseSiteSubstitutionMap
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessKind
import org.cangnova.cangjie.cfir.scopes.impl.typeAliasConstructorInfo
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.type.model.TypeConstructorMarker

/**
 * 检查调用/限定访问表达式上的显式泛型实参是否满足 callable 声明侧上界。
 *
 * 对齐 Kotlin FIR `FirUpperBoundViolatedQualifiedAccessExpressionChecker`。
 * 仓颉成员函数的上界可以引用外层类型参数，因此这里额外从 receiver 类型构造
 * use-site 替换，对齐官方 C++ `GenerateTypeMappingForBaseExpr` 的语义。
 */
object CfirUpperBoundViolatedQualifiedAccessExpressionChecker : CfirQualifiedAccessChecker(MppCheckerKind.Common) {
    /** 检查限定访问显式类型实参是否满足 callable 类型参数上界。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(expression: CfirQualifiedAccessExpression) {
        val typeArgumentRefs = expression.typeArguments
        if (typeArgumentRefs.isEmpty()) return
        // completion 也会写回推断出的类型实参，但它们没有源码 type-argument source。
        // 隐式实参的约束失败归推断系统报告，不能在这里再派生显式实例化的上界诊断。
        if (typeArgumentRefs.none { it.source != null }) return

        val resolvedSymbol = expression.resolvedSymbolOrNull() ?: return
        // 限定枚举成员的显式实参不绑定 owner 参数，合法性由枚举成员访问检查器报告。
        if (resolvedSymbol is CfirEnumConstructorSymbol && expression.explicitReceiver != null) return
        val typeParameters = resolvedSymbol.useSiteTypeParameters()
        if (typeParameters.isEmpty() || typeArgumentRefs.size != typeParameters.size) return

        val typeArguments = typeArgumentRefs.map { it.coneTypeOrNull ?: return }
        // 显式实参失败有完整的 CS 来源时，先由原调用诊断 owner 发布；typealias 展开同样
        // 消费该来源，不能在别名名处为同一实参错误再生成一条诊断。
        val candidateErrors =
            when (val diagnostic = (expression.calleeReference as? CfirDiagnosticHolder)?.diagnostic) {
                is ConeConstraintSystemHasContradiction -> diagnostic.candidate.errors
                is ConeInapplicableCandidateError -> diagnostic.candidate.errors
                else -> null
            }
        if (candidateErrors?.hasExplicitTypeArgumentConstraintMismatch() == true) return
        val typeAliasConstructorInfo = (resolvedSymbol as? CfirConstructorSymbol)?.typeAliasConstructorInfo
        if (typeAliasConstructorInfo != null) {
            val typeAlias = typeAliasConstructorInfo.typeAliasSymbol.cfir
            checkUpperBoundViolatedForTypealiasExpansion(
                notExpandedType = ConeTypeAliasType(
                    classId = typeAliasConstructorInfo.typeAliasSymbol.classId,
                    expandedType = typeAlias.expandedTypeRef.coneTypeOrNull,
                    typeArguments = typeArguments,
                ),
                fallbackSource = expression.source,
            )
            return
        }

        if (resolvedSymbol is CfirTypeAliasSymbol) {
            val typeAlias = resolvedSymbol.cfir
            checkUpperBoundViolatedForTypealiasExpansion(
                notExpandedType = ConeTypeAliasType(
                    classId = resolvedSymbol.classId,
                    expandedType = typeAlias.expandedTypeRef.coneTypeOrNull,
                    typeArguments = typeArguments,
                ),
                fallbackSource = expression.source,
            )
            return
        }

        val substitutor =
            createGenericUseSiteSubstitutor(
                typeParameters = typeParameters,
                resolvedArguments = typeArguments,
                typeContext = context.session.typeContext,
                additionalSubstitutions =
                    (resolvedSymbol as? CfirCallableSymbol<*>)
                        ?.let { callable -> expression.receiverTypeParameterSubstitutions(callable) }
                        .orEmpty(),
            )

        checkUpperBoundViolated(
            typeParameters = typeParameters,
            typeArgumentRefs = typeArgumentRefs,
            substitutor = substitutor,
            fallbackSource = expression.source,
        )
    }

    /** 从限定访问 calleeReference 中提取已解析声明符号。 */
    private fun CfirQualifiedAccessExpression.resolvedSymbolOrNull(): CfirBasedSymbol<*>? =
        when (val reference = calleeReference) {
            is CfirResolvedErrorReference -> reference.resolvedSymbol
            is CfirResolvedNamedReference -> reference.resolvedSymbol
            is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
            else -> null
        }

    /**
     * 声明模型已保存调用点的参数顺序，构造器包含所属类型的借用参数引用。
     * 错误候选也直接消费这些引用，不能反查所属类型后重复拼接同一参数。
     */
    private fun CfirBasedSymbol<*>.useSiteTypeParameters(): List<org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRef> =
        (cfir as? CfirTypeParameterRefsOwner)?.typeParameters.orEmpty()

    /** 根据显式或 dispatch receiver 类型构造 owner use-site 类型参数替换。 */
    context(context: CheckerContext)
    private fun CfirQualifiedAccessExpression.receiverTypeParameterSubstitutions(
        callableSymbol: CfirCallableSymbol<*>,
    ): Map<TypeConstructorMarker, ConeCangJieType> {
        val receiverType = (explicitReceiver ?: dispatchReceiver)
            ?.coneTypeOrNull
            ?.fullyExpandedType(context.session)
        return createCallableOwnerUseSiteSubstitutionMap(
            session = context.session,
            callableSymbol = callableSymbol,
            receiverType = receiverType,
        )
    }
}
