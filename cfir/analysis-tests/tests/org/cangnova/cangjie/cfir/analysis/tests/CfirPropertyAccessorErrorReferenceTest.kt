package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** 验证错误引用或错误类型的属性读写不会因缺少 applied callable discovery 在访问器完成阶段崩溃。 */
class CfirPropertyAccessorErrorReferenceTest : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun inaccessibleAndErrorTypedPropertyAccessDoesNotCrashAccessorCompletion() {
        val source =
            """
            package prop_accessor_error

            class Holder {
                private var backing: Int64 = 0

                private mut prop secret: Int64 {
                    get() { backing }
                    set(value) { backing = value }
                }

                public mut prop broken: UnknownSocket {
                    get() { throw Exception() }
                    set(value) {}
                }

                public mut prop ok: Int64 {
                    get() { backing }
                    set(value) { backing = value }
                }
            }

            func useHolder(h: Holder): Unit {
                let a = h.secret
                h.secret = 1
                let b = h.broken
                h.broken = 2
                var other: Int64 = 0
                (h.secret, other) = (3, 4)
                (h.broken, other) = (5, 6)
                let c = h.ok
                h.ok = 7
                let _ = (a, b, c, other)
            }
            """.trimIndent()

        val session = createTestSession()
        val file = createCjFile("propAccessorError", source).toCfirFile(session)
        resolveToPhase(file, session, targetPhase)

        val accesses = mutableListOf<CfirNamedAccessExpression>()
        val assignments = mutableListOf<CfirAssignment>()
        file.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (element is CfirNamedAccessExpression) accesses += element
                    if (element is CfirAssignment) assignments += element
                    element.acceptChildren(this)
                }
            },
        )

        val secretAccesses = accesses.filter { (it.calleeReference as? CfirNamedReference)?.name?.asString() == "secret" }
        assertTrue(secretAccesses.isNotEmpty(), "Expected secret property accesses to be resolved")
        for (access in secretAccesses) {
            assertInstanceOf(CfirDiagnosticHolder::class.java, access.calleeReference)
            assertNull(access.resolvedGetterCall, "Error-referenced property must not build a getter accessor call")
        }

        val brokenAccesses = accesses.filter { (it.calleeReference as? CfirNamedReference)?.name?.asString() == "broken" }
        assertTrue(brokenAccesses.isNotEmpty(), "Expected broken-type property accesses to be resolved")
        for (access in brokenAccesses) {
            assertTrue(access.coneTypeOrNull is ConeErrorType)
            assertNull(access.resolvedGetterCall, "Error-typed property must not build a getter accessor call")
        }

        val okReads =
            accesses.filter {
                (it.calleeReference as? CfirNamedReference)?.name?.asString() == "ok" && it.resolvedGetterCall != null
            }
        assertTrue(okReads.isNotEmpty(), "Accessible valid property getter should still complete its accessor call")

        val okAssignment =
            assignments.single {
                ((it.lValue as? CfirNamedAccessExpression)?.calleeReference as? CfirNamedReference)?.name?.asString() == "ok"
            }
        assertNotNull(okAssignment.resolvedSetterCall, "Accessible valid property setter should still complete its accessor call")

        val secretAssignment =
            assignments.single {
                ((it.lValue as? CfirNamedAccessExpression)?.calleeReference as? CfirNamedReference)?.name?.asString() == "secret"
            }
        assertNull(secretAssignment.resolvedSetterCall, "Error-referenced property assignment must not build a setter accessor call")
    }
}
