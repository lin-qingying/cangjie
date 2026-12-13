package org.cangnova.cangjie.cfir.analysis.tests

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.calls.ImplicitDispatchReceiverValue
import org.cangnova.cangjie.cfir.calls.InaccessibleImplicitReceiverValue
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.diagnostic.ConeObjectCannotAccessStaticMemberError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirThisReceiverExpression
import org.cangnova.cangjie.cfir.expressions.InaccessibleReceiverKind
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.body.CfirTowerDataContext
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** 对比真实 class / interface / enum 的 static 访问解析产品。 */
class CfirStaticAccessResolutionTest : AbstractCfirAnalysisResolveTest() {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun staticMemberReceiverProducts() {
        for (kind in listOf("class", "struct", "interface", "enum")) {
            val source =
                """
                package static_products
                $kind Owner {
                    ${if (kind == "enum") "| A" else ""}
                    prop p: Int64 { get() { return 1 } }
                    static prop sp: Int64 { get() { return 2 } }
                    static func run(): Unit {
                        let _ = sp
                        let _ = Owner.sp
                        let _ = p
                        let _ = this.sp
                        let _ = this.p
                        let nested = { => this.sp }
                        let _ = nested
                    }
                }
                """.trimIndent()
            val session = createTestSession()
            val file = createCjFile("staticProducts", source).toCfirFile(session)
            resolveToPhase(file, session, targetPhase)
            val owner = file.declarations.filterIsInstance<CfirClassDeclaration>().single()
            val properties = owner.declarations.filterIsInstance<CfirProperty>().associateBy { it.name.asString() }
            val accesses = mutableListOf<CfirQualifiedAccessExpression>()
            file.accept(
                object : CfirVisitorVoid() {
                    override fun visitElement(element: CfirElement) {
                        if (element is CfirQualifiedAccessExpression) {
                            accesses += element
                        }
                        element.acceptChildren(this)
                    }
                },
            )
            val thisAccesses = accesses.filter { it.explicitReceiver is CfirThisReceiverExpression }
            Assertions.assertEquals(3, thisAccesses.size, kind)
            for (access in thisAccesses) {
                val receiver = Assertions.assertInstanceOf(CfirThisReceiverExpression::class.java, access.explicitReceiver)
                Assertions.assertSame(owner.symbol, receiver.calleeReference.boundSymbol, kind)
                Assertions.assertNull(receiver.calleeReference.diagnostic, kind)
                Assertions.assertFalse(receiver.coneTypeOrNull is ConeErrorType, kind)
                Assertions.assertEquals(owner.symbol.classId, receiver.coneTypeOrNull?.classId, kind)
                val name = Assertions.assertInstanceOf(CfirNamedReference::class.java, access.calleeReference).name.asString()
                if (name == "sp") {
                    Assertions.assertInstanceOf(
                        ConeObjectCannotAccessStaticMemberError::class.java,
                        Assertions.assertInstanceOf(CfirDiagnosticHolder::class.java, access.calleeReference).diagnostic,
                    )
                } else {
                    Assertions.assertEquals("p", name, kind)
                    Assertions.assertSame(
                        properties.getValue("p").symbol,
                        Assertions.assertInstanceOf(CfirResolvedNamedReference::class.java, access.calleeReference).resolvedSymbol,
                        kind,
                    )
                }
            }
            val diagnostics = DiagnosticsCollectorImpl()
            session.runCheckers(ScopeSession(), listOf(file), diagnostics, MppCheckerKind.Common)
            Assertions.assertEquals(
                listOf(
                    "OBJECT_CANNOT_ACCESS_STATIC_MEMBER",
                    "OBJECT_CANNOT_ACCESS_STATIC_MEMBER",
                    "STATIC_FUNCTION_CANNOT_ACCESS_NON_STATIC_MEMBER",
                    "STATIC_MEMBERS_CANNOT_CALL_MEMBERS",
                ),
                diagnostics.diagnostics.map { it.factoryName.removePrefix("CFIR_") }.sorted(),
                kind,
            )
        }
    }

    /** 语义 this 选择最近 static owner；runtime receiver 列表及其快照不取得该实例权限。 */
    @Test
    fun semanticThisBindingPreservesTowerAndSnapshotDomains() {
        val session = createTestSession()
        val file = createCjFile("receiverDomains", "class Outer {}\nclass Inner {}").toCfirFile(session)
        val owners = file.declarations.filterIsInstance<CfirClassDeclaration>()
        val outer = owners[0].symbol
        val inner = owners[1].symbol
        val scopes = ScopeSession()
        val runtime = ImplicitDispatchReceiverValue(outer, outer.constructType(), session, scopes)
        val semantic =
            InaccessibleImplicitReceiverValue(
                inner,
                inner.constructType(),
                InaccessibleReceiverKind.STATIC_MEMBER,
                session,
                scopes,
            )
        val context = CfirTowerDataContext().addReceiver(null, runtime).addReceiverForThisResolution(semantic)
        for (snapshot in listOf(context, context.createSnapshot(keepMutable = false))) {
            val thisReceiver = snapshot.implicitValueStorage.receiversForThisReference().single()
            val towerReceiver = snapshot.towerDataElements.single().implicitReceiver
            val nonLocalReceiver = snapshot.nonLocalTowerDataElements.single().implicitReceiver
            Assertions.assertSame(inner, thisReceiver.boundSymbol)
            Assertions.assertSame(outer, snapshot.implicitValueStorage[null].single().boundSymbol)
            Assertions.assertSame(outer, towerReceiver?.boundSymbol)
            Assertions.assertSame(outer, nonLocalReceiver?.boundSymbol)
        }
    }
}
