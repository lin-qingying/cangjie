package org.cangnova.cangjie.lsp.quickfix

import com.intellij.modcommand.ActionContext
import com.intellij.modcommand.ModChooseAction
import com.intellij.modcommand.ModCommand
import com.intellij.modcommand.ModCommandAction
import com.intellij.modcommand.ModCompositeCommand
import com.intellij.modcommand.ModNothing
import com.intellij.modcommand.Presentation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * 选择型 ModCommand 的纯单元测试。
 *
 * 多分支 quick fix 没有原生 LSP chooser，标题拼接与默认选项收敛是唯一可见路径。
 */
class ModChooseActionChainTest {
    /**
     * 嵌套选择链的展示名按「父 → 子 → 叶子」拼接。
     */
    @Test
    fun `combined presentation names join steps and leaf in order`() {
        val chain =
            ModChooseActionChain(
                steps =
                    listOf(
                        ModChooseActionChain.Step(
                            action = TestAction(),
                            presentation = Presentation.of("Fix import"),
                            command = ModChooseAction("Fix import", emptyList()),
                        ),
                        ModChooseActionChain.Step(
                            action = TestAction(),
                            presentation = Presentation.of("From package"),
                            command = ModChooseAction("From package", emptyList()),
                        ),
                    ),
                leaf =
                    ModChooseActionChain.Leaf(
                        action = TestAction(),
                        presentation = Presentation.of("sample.lib.helper"),
                        command = ModNothing.NOTHING,
                    ),
            )

        assertEquals("Fix import → From package → sample.lib.helper", chain.combinedPresentationNames())
    }

    /**
     * 默认选项收敛：无选项命令原样返回，复合命令逐项收敛。
     */
    @Test
    fun `resolve default options preserves nothing and composites`() {
        assertEquals(ModNothing.NOTHING, ModNothing.NOTHING.resolveLspDefaultOptions())

        val composite = ModCompositeCommand(listOf(ModNothing.NOTHING, ModNothing.NOTHING))
        assertEquals(composite, composite.resolveLspDefaultOptions())
    }

    /** 只用于构造展示名的空动作。 */
    private class TestAction : ModCommandAction {
        override fun getPresentation(context: ActionContext): Presentation = Presentation.of("test")

        override fun perform(context: ActionContext): ModCommand = ModNothing.NOTHING

        override fun getFamilyName(): String = "test"
    }
}
