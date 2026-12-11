package org.cangnova.cangjie.cfir.analysis.checkers.type

import org.cangnova.cangjie.cfir.analysis.checkers.CfirExtendSemantics
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.checkUpperBoundViolated
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin

/**
 * 检查类型使用处的泛型实参是否满足声明侧 upper bounds。
 *
 * 对齐 Kotlin FIR `FirUpperBoundViolatedTypeChecker`：类型解析阶段只构造类型，
 * 上界违反诊断在 resolved type ref checker 中基于已解析类型和原始 source ref 产生。
 */
object CfirUpperBoundViolatedTypeChecker : CfirResolvedTypeRefChecker(MppCheckerKind.Common) {
    /** 对一个已解析类型引用执行 use-site 泛型上界检查，并跳过类型别名本体等特殊上下文。 */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(typeRef: CfirResolvedTypeRef) {
        if (typeRef.typeUseOrigin == CfirTypeRefOrigin.SEMANTIC) return
        if (context.containingDeclarations.lastOrNull() is CfirTypeAliasSymbol) return
        val containingExtend = context.containingDeclarations.asReversed()
            .filterIsInstance<CfirExtendSymbol>()
            .firstOrNull()
            ?.cfir
        if (
            containingExtend != null &&
            CfirExtendSemantics.isInsideImmutableMutInterfaceSupertype(context, containingExtend, typeRef)
        ) {
            return
        }

        val container = context.containingElements.dropLast(1).lastOrNull()
        checkUpperBoundViolated(
            typeRef = typeRef,
            isIgnoreTypeParameters = container is CfirTypeParameter,
            useTypeArgumentStartSource = context.containingElements.any { it is CfirTypeParameter },
        )
    }
}
