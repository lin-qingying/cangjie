package org.cangnova.cangjie.codeinsight.api.applicators.fixes

import com.intellij.openapi.progress.ProcessCanceledException
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.diagnostics.CaDiagnosticWithPsi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy
import java.util.concurrent.CancellationException

/**
 * 锁定 [CangJieQuickFixesList.getQuickFixesWithCatchingFor] 的异常契约：
 * - [ProcessCanceledException] 与 [CancellationException] 必须直接向上传播，不得被吞进 [Result.failure]；
 * - 普通业务异常封装为 [CangJieQuickFixesList.ComputingQuickFixesError]，不阻断后续 factory。
 */
class CangJieQuickFixesListTest {
    private interface DummyDiagnostic : CaDiagnosticWithPsi<com.intellij.psi.PsiElement>

    @Test
    fun propagatesProcessCanceledExceptionDirectly() {
        val list =
            CangJieQuickFixesList.createCombined(
                CangJieQuickFixesListBuilder.registerQuickFixes {
                    registerFactory(
                        CangJieQuickFixFactory.IntentionBased<DummyDiagnostic> {
                            throw ProcessCanceledException()
                        },
                    )
                },
            )
        val session = dummySession()
        val diagnostic = dummyDiagnostic()

        assertThrows(ProcessCanceledException::class.java) {
            with(list) {
                session.getQuickFixesWithCatchingFor(diagnostic).toList()
            }
        }
    }

    @Test
    fun propagatesCancellationExceptionDirectly() {
        val list =
            CangJieQuickFixesList.createCombined(
                CangJieQuickFixesListBuilder.registerQuickFixes {
                    registerFactory(
                        CangJieQuickFixFactory.IntentionBased<DummyDiagnostic> {
                            throw CancellationException("cancelled")
                        },
                    )
                },
            )
        val session = dummySession()
        val diagnostic = dummyDiagnostic()

        assertThrows(CancellationException::class.java) {
            with(list) {
                session.getQuickFixesWithCatchingFor(diagnostic).toList()
            }
        }
    }

    @Test
    fun wrapsRegularFactoryExceptionWithoutBreakingSequence() {
        val list =
            CangJieQuickFixesList.createCombined(
                CangJieQuickFixesListBuilder.registerQuickFixes {
                    registerFactory(
                        CangJieQuickFixFactory.IntentionBased<DummyDiagnostic> {
                            error("boom")
                        },
                    )
                    registerFactory(
                        CangJieQuickFixFactory.IntentionBased<DummyDiagnostic> {
                            emptyList()
                        },
                    )
                },
            )
        val session = dummySession()
        val diagnostic = dummyDiagnostic()

        val results =
            with(list) {
                session.getQuickFixesWithCatchingFor(diagnostic).toList()
            }

        assertEquals(1, results.size)
        assertTrue(results.single().exceptionOrNull() is CangJieQuickFixesList.ComputingQuickFixesError)
    }

    private fun dummySession(): CaSession =
        Proxy.newProxyInstance(
            CaSession::class.java.classLoader,
            arrayOf(CaSession::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "toString" -> "DummySession"
                "hashCode" -> 0
                "equals" -> false
                else -> null
            }
        } as CaSession

    private fun dummyDiagnostic(): DummyDiagnostic =
        Proxy.newProxyInstance(
            DummyDiagnostic::class.java.classLoader,
            arrayOf(DummyDiagnostic::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getDiagnosticClass" -> DummyDiagnostic::class
                "toString" -> "DummyDiagnostic"
                "hashCode" -> 0
                "equals" -> false
                else -> null
            }
        } as DummyDiagnostic
}
