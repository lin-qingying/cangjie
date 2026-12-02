package org.cangnova.cangjie.cfir.resolve.calls

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.copy.CfirOwnedAttributeRemapper
import org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyContext
import org.cangnova.cangjie.cfir.copy.CfirTypeRefRemapper
import org.cangnova.cangjie.cfir.copy.deepCopyOwnedGraphs
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class CfirOwnedGraphCandidateGuardTest {
    @Test
    fun unresolvedCandidateReferenceIsRejectedBeforeOwnedCopyAllocation() {
        val session = CallResolutionTestFixtures.newTestSession()
        val callInfo = CallResolutionTestFixtures.buildCallInfo(session, "candidate")
        val symbol = CallResolutionTestFixtures.buildFunctionSymbol(session, "candidate")
        val candidate = CallResolutionTestFixtures.buildCandidate(session, symbol, callInfo)
        val candidateReference = CfirNamedReferenceWithCandidate(callInfo.callSite.source, callInfo.name, candidate)
        val canary = CallResolutionTestFixtures.buildTypedExpression(ConePrimitiveType.INT32)
        var remapCount = 0

        val error =
            assertThrows(IllegalStateException::class.java) {
                deepCopyOwnedGraphs(
                    listOf(canary, candidateReference),
                    CfirTypeRefRemapper { type, _ ->
                        remapCount++
                        type
                    },
                    object : CfirOwnedAttributeRemapper {
                        override fun collectOwnedChildren(
                            key: String,
                            value: Any,
                            visit: (CfirElement) -> Unit,
                        ) {
                            error("No extension attributes are expected in this fixture")
                        }

                        override fun copyAttribute(
                            key: String,
                            value: Any,
                            context: CfirOwnedGraphCopyContext,
                        ): Any = error("No extension attributes are expected in this fixture")
                    },
                )
            }

        assertEquals("Candidate products must complete in resolve before owned graph copying", error.message)
        assertEquals(0, remapCount)
    }
}
