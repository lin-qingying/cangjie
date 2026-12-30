package org.cangnova.cangjie.analysis.references

import com.intellij.openapi.diagnostic.ControlFlowException
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CjConstantExpression
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.references.CangJiePsiReferenceProviderContributor
import org.cangnova.cangjie.references.CangJiePsiReferenceProviderContributor.ReferenceProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.util.concurrent.CancellationException

/** 正式扩展点的控制异常必须终止引用收集，并允许原 PSI 上的下一次请求重新完成。 */
class CangJieReferenceProvidersCancellationTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/cj-references/testData/referenceProviderCancellation",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    /** 已收集一个引用时取消，不得返回部分结果、继续调用后续 provider 或缓存成功。 */
    @Test
    fun providerInterruptionDoesNotPublishPartialReferences(mainFile: CjFile) {
        checkInterruptionRecovery(mainFile, FailureStage.PROVIDER)
    }

    /** contributor 的类型属性中断时，lazy 绑定表必须保留重建能力。 */
    @Test
    fun elementClassInterruptionDoesNotPublishPartialBinding(mainFile: CjFile) {
        checkInterruptionRecovery(mainFile, FailureStage.ELEMENT_CLASS)
    }

    /** 类型属性已读取而 provider 属性中断时，同样不能发布只有前半段的绑定表。 */
    @Test
    fun providerPropertyInterruptionDoesNotPublishPartialBinding(mainFile: CjFile) {
        checkInterruptionRecovery(mainFile, FailureStage.REFERENCE_PROVIDER)
    }

    private fun checkInterruptionRecovery(
        mainFile: CjFile,
        stage: FailureStage,
    ) {
        assertSame(
            CangJieReferenceProvidersServiceImpl::class.java,
            CangJieReferenceProvidersService.getInstance(mainFile.project)::class.java,
            "测试项目必须使用正式引用收集服务",
        )
        val holder = ScenarioHolder()
        val extensionPoint =
            mainFile.project.extensionArea
                .getExtensionPoint<CangJiePsiReferenceProviderContributor<CjConstantExpression>>(
                    "org.cangnova.cangjie.psiReferenceProvider",
                )
        for (label in LABELS) {
            extensionPoint.registerExtension(ScenarioContributor(label, holder), disposable)
        }

        val target =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjNamedFunction::class.java)
                .single { it.name == "destination" }
        val contexts =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjConstantExpression::class.java)
                .filter { it.text in setOf("1", "2", "3", "4") }
                .sortedBy { it.textOffset }
        val interruptions =
            listOf(
                ProcessCanceledException(),
                CancellationException("reference request canceled"),
                TestControlFlowException(),
                IndexNotReadyException.create(),
            )
        assertEquals(interruptions.size, contexts.size)

        contexts.zip(interruptions).forEach { (context, interruption) ->
            val scenario = Scenario(context, target, stage, interruption)
            holder.current = scenario
            // 每个控制异常独立初始化正式服务；取消及恢复仍查询同一实例和同一物理 PSI。
            val service = CangJieReferenceProvidersServiceImpl(mainFile.project)
            val modificationCount = PsiModificationTracker.getInstance(mainFile.project).modificationCount
            val originalText = mainFile.text

            val thrown = assertThrows(Throwable::class.java) { service.getReferences(context) }
            assertSame(interruption, thrown, "控制异常必须原样传播，不得被替换、记录后吞掉或包装")
            assertEquals(
                if (stage == FailureStage.PROVIDER) listOf("before", "interrupt") else emptyList<String>(),
                scenario.providerCalls,
                "中断后不能继续查询后续 provider",
            )
            if (stage != FailureStage.PROVIDER) {
                assertEquals(
                    if (stage == FailureStage.ELEMENT_CLASS) {
                        listOf("elementClass")
                    } else {
                        listOf("elementClass", "referenceProvider")
                    },
                    scenario.bindingReads,
                )
            }

            scenario.interruption = null
            scenario.providerCalls.clear()
            val recovered = service.getReferences(context)
            assertEquals(LABELS, scenario.providerCalls, "原请求取消后必须重新收集全部正式扩展")
            assertEquals(scenario.references.values.toList(), recovered.toList(), "不得返回或复用部分引用")
            recovered.forEach { reference ->
                assertSame(context, reference.element)
                assertSame(target, reference.resolve(), "恢复结果必须能导航到当前文件的真实声明")
            }

            scenario.providerCalls.clear()
            val repeated = service.getReferences(context)
            assertEquals(scenario.references.values.toList(), repeated.toList(), "成功缓存只能包含完整结果")
            assertEquals(originalText, mainFile.text, "恢复查询不依赖用户重新输入")
            assertEquals(modificationCount, PsiModificationTracker.getInstance(mainFile.project).modificationCount)
        }
    }

    private enum class FailureStage { PROVIDER, ELEMENT_CLASS, REFERENCE_PROVIDER }

    private class ScenarioHolder {
        lateinit var current: Scenario
    }

    /** 只控制扩展的中断时机，不替换生产服务、缓存或 PSI。 */
    private class Scenario(
        val context: CjConstantExpression,
        target: CjNamedFunction,
        val stage: FailureStage,
        var interruption: Throwable?,
    ) {
        val providerCalls = mutableListOf<String>()
        val bindingReads = mutableListOf<String>()
        val references: Map<String, PsiReference> =
            LABELS.associateWith {
                object : PsiReferenceBase<CjConstantExpression>(context) {
                    override fun resolve(): PsiElement = target
                }
            }
    }

    private class ScenarioContributor(
        private val label: String,
        private val holder: ScenarioHolder,
    ) : CangJiePsiReferenceProviderContributor<CjConstantExpression> {
        override val elementClass: Class<out CjConstantExpression>
            get() {
                checkBindingInterruption("elementClass", FailureStage.ELEMENT_CLASS)
                return CjConstantExpression::class.java
            }

        override val referenceProvider: ReferenceProvider<CjConstantExpression>
            get() {
                checkBindingInterruption("referenceProvider", FailureStage.REFERENCE_PROVIDER)
                return ReferenceProvider { element ->
                    val scenario = holder.current
                    assertSame(scenario.context, element)
                    scenario.providerCalls.add(label)
                    if (label == "interrupt" && scenario.stage == FailureStage.PROVIDER) {
                        scenario.interruption?.let { throw it }
                    }
                    listOf(scenario.references.getValue(label))
                }
            }

        private fun checkBindingInterruption(
            property: String,
            stage: FailureStage,
        ) {
            if (label != "interrupt") return
            val scenario = holder.current
            scenario.bindingReads.add(property)
            if (scenario.stage == stage) scenario.interruption?.let { throw it }
        }
    }

    private class TestControlFlowException :
        RuntimeException("reference control flow"),
        ControlFlowException

    private companion object {
        val LABELS = listOf("before", "interrupt", "after")
    }
}
