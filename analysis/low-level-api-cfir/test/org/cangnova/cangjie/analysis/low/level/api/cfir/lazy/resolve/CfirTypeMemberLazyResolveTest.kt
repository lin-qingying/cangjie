package org.cangnova.cangjie.analysis.low.level.api.cfir.lazy.resolve

import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostic.ConeNotATypeError
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeLookupTagBasedType
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 从成员首次 TYPES 请求验证共享类体配置，避免整文件解析掩盖 LL 作用域差异。 */
class CfirTypeMemberLazyResolveTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics/typeScope",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    @Test
    fun instanceThisReturn(mainFile: CjFile) {
        val owner =
            mainFile
                .getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
                .declarations
                .filterIsInstance<CfirClass>()
                .single()
        val member = owner.declarations.filterIsInstance<CfirNamedFunction>().single()
        resolveMemberFirst(member)

        val type = member.returnTypeRef.coneType as ConeLookupTagBasedType
        assertSame(owner.symbol.toLookupTag(), type.lookupTag)
        val argument = type.typeArguments.single().type as ConeTypeParameterType
        assertSame(owner.typeParameters.single().symbol, argument.lookupTag.typeParameterSymbol)
    }

    @Test
    fun staticThisReturn(mainFile: CjFile) {
        val owner =
            mainFile
                .getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
                .declarations
                .filterIsInstance<CfirClass>()
                .single()
        val member = owner.declarations.filterIsInstance<CfirNamedFunction>().single()
        resolveMemberFirst(member)

        val reference = member.returnTypeRef as CfirErrorTypeRef
        assertEquals(DiagnosticKind.InvalidThisTypePosition, (reference.diagnostic as ConeSimpleDiagnostic).kind)
        val delegatedType = (reference.coneType as ConeErrorType).delegatedType as ConeLookupTagBasedType
        assertSame(owner.symbol.toLookupTag(), delegatedType.lookupTag)
        val argument = delegatedType.typeArguments.single().type as ConeTypeParameterType
        assertSame(owner.typeParameters.single().symbol, argument.lookupTag.typeParameterSymbol)
    }

    @Test
    fun memberFirstTypeShadow(mainFile: CjFile) {
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val owners = file.declarations.filterIsInstance<CfirClass>()
        val shadowingOwner = owners.single { it.name.asString() == "Box" }
        val member =
            shadowingOwner.declarations
                .filterIsInstance<CfirNamedFunction>()
                .single { it.name.asString() == "consume" }
        resolveMemberFirst(member)

        val parameter = member.valueParameters.single().returnTypeRef as CfirErrorTypeRef
        assertTrue(parameter.diagnostic is ConeNotATypeError)
        assertEquals(mainFile.text.indexOf("value: Bound") + "value: ".length, parameter.source!!.startOffset)
        val shadowingParameter = shadowingOwner.typeParameters.single()
        val bound = shadowingParameter.bounds.single().coneType
        assertEquals("Bound", bound.classId!!.shortClassName.asString())
        val shadowingMember =
            shadowingOwner.declarations
                .filterIsInstance<CfirNamedFunction>()
                .single { it.name.asString() == "Bound" }
        assertTrue(shadowingMember.resolvePhase < CfirResolvePhase.TYPES)

        val plainOwner = owners.single { it.name.asString() == "Plain" }
        val identity = plainOwner.declarations.filterIsInstance<CfirNamedFunction>().single()
        resolveMemberFirst(identity)
        val plainParameter = plainOwner.typeParameters.single()
        val type = identity.returnTypeRef.coneType as ConeTypeParameterType
        assertSame(plainParameter.symbol, type.lookupTag.typeParameterSymbol)
        val identityParameter = identity.valueParameters.single()
        assertEquals(identity.returnTypeRef.coneType, identityParameter.returnTypeRef.coneType)
        assertTrue(plainParameter.bounds.none { it is CfirErrorTypeRef })
    }

    /** 不预先推进 owner 或同级成员，TYPES 只解析指定成员签名。 */
    private fun resolveMemberFirst(member: CfirNamedFunction) {
        assertTrue(member.resolvePhase < CfirResolvePhase.TYPES)
        assertTrue(member.body is CfirLazyBlock)
        member.lazyResolveToPhase(CfirResolvePhase.TYPES)
        assertEquals(CfirResolvePhase.TYPES, member.resolvePhase)
        assertTrue(member.body is CfirLazyBlock)
    }
}
