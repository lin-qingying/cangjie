package org.cangnova.cangjie.cfir.types

import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** InvalidTy 的传播改变报告所有权，不能丢失用于后续解析的类型和属性。 */
class ConeErrorPropagationTest {
    @Test
    fun inheritedErrorPreservesMetadataAndOriginalDiagnostic() {
        val diagnostic =
            object : ConeDiagnostic {
                override val reason: String = "original expression failure"
            }
        val delegated = ConePrimitiveType.INT64
        val arguments = listOf<ConeTypeProjection>(ConePrimitiveType.UINT8)
        val attributes = ConeAttributes.create(listOf(AbbreviatedTypeAttribute(delegated)))
        val original =
            ConeErrorType(
                diagnostic,
                isUninferredParameter = true,
                delegatedType = delegated,
                typeArguments = arguments,
                attributes = attributes,
            )
        val propagated = original.asPropagatedErrorType()
        assertSame(diagnostic, original.diagnostic)
        assertSame(diagnostic, (propagated.diagnostic as ConeUnreportedDuplicateDiagnostic).original)
        assertTrue(propagated.isUninferredParameter)
        assertSame(delegated, propagated.delegatedType)
        assertSame(arguments, propagated.typeArguments)
        assertSame(attributes, propagated.attributes)
        assertSame(propagated, propagated.asPropagatedErrorType(), "递归投影不能再次包装或改变错误身份")
    }
}
