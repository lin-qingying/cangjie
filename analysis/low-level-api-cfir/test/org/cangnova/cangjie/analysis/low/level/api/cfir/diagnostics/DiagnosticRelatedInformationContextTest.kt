package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics

import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRelatedInformation
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticBaseContext
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticContext
import org.cangnova.cangjie.cfir.diagnostics.withRelatedInformation
import org.cangnova.cangjie.cfir.diagnostics.withReplacedRelatedInformation
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 相关位置是独立的本代投影，append 与 replace 不改变诊断上下文的语义接口。
 *
 * 这里只验证纯模型合同，不创建 PSI、session 或应用，也不以替换次数证明堆对象生命周期。
 */
class DiagnosticRelatedInformationContextTest {
    /** 追加保留已有说明及顺序，后续追加只在当前投影上添加新说明。 */
    @Test
    fun appendPreservesExistingNotesInOrder() {
        val original = note("original")
        val first = note("first")
        val second = note("second")
        val context = diagnosticContext(listOf(original))

        val appended = context.withRelatedInformation(listOf(first))
        assertEquals(listOf(original, first), appended.relatedInformation)
        assertDiagnosticContract(context, appended)
        val appendedAgain = appended.withRelatedInformation(listOf(second))
        assertEquals(listOf(original, first, second), appendedAgain.relatedInformation)
        assertDiagnosticContract(context, appendedAgain)
        assertEquals(listOf(original), context.relatedInformation)
        assertSame(appendedAgain, appendedAgain.withRelatedInformation(emptyList()))
    }

    /** 多次换代只保留当前说明，不能将旧投影或原语义上下文中的说明重新附加。 */
    @Test
    fun successiveReplacementsKeepOnlyTheCurrentNotes() {
        val context = diagnosticContext(listOf(note("original")))
        var current: DiagnosticBaseContext = context.withRelatedInformation(listOf(note("appended")))

        repeat(5) { generation ->
            val replacement = listOf(note("generation-$generation"))
            current = current.withReplacedRelatedInformation(replacement)
            assertEquals(replacement, current.relatedInformation)
            assertDiagnosticContract(context, current)
        }
        assertEquals(listOf(note("original")), context.relatedInformation)
    }

    /** 空投影明确清除已有说明，语义接口及其属性仍由原上下文提供。 */
    @Test
    fun emptyReplacementClearsEveryExistingNote() {
        val context = diagnosticContext(listOf(note("original")))
        val appended = context.withRelatedInformation(listOf(note("appended")))
        val cleared = appended.withReplacedRelatedInformation(emptyList())

        assertTrue(cleared.relatedInformation.isEmpty())
        assertDiagnosticContract(context, cleared)
        val replaced = cleared.withReplacedRelatedInformation(listOf(note("replacement")))
        assertEquals(listOf(note("replacement")), replaced.relatedInformation)
        assertTrue(replaced.withReplacedRelatedInformation(emptyList()).relatedInformation.isEmpty())
    }

    /** 基础上下文换代保持基础接口，不凭空授予文件归属或 suppress 能力。 */
    @Test
    fun baseContextReplacementRetainsItsOwnInterface() {
        val context = baseContext(listOf(note("original")))
        val first = context.withReplacedRelatedInformation(listOf(note("first")))
        val second = first.withReplacedRelatedInformation(listOf(note("second")))
        val cleared = second.withReplacedRelatedInformation(emptyList())

        assertEquals(listOf(note("first")), first.relatedInformation)
        assertEquals(listOf(note("second")), second.relatedInformation)
        assertTrue(cleared.relatedInformation.isEmpty())
        listOf(first, second, cleared).forEach { projection ->
            assertFalse(projection is DiagnosticContext)
            assertSame(context.languageVersionSettings, projection.languageVersionSettings)
        }
        assertEquals(listOf(note("original")), context.relatedInformation)
    }

    /** 换代输入属于调用者，发布后的基础及诊断上下文投影都必须冻结自己的说明列表。 */
    @Test
    fun replacementSnapshotsCallerOwnedMutableLists() {
        val original = note("published")
        val input = mutableListOf(original)
        val diagnostic = diagnosticContext(emptyList())
        val base = baseContext(emptyList())
        val diagnosticProjection = diagnostic.withReplacedRelatedInformation(input)
        val baseProjection = base.withReplacedRelatedInformation(input)

        input.clear()
        input += note("later-input")
        assertEquals(listOf(original), diagnosticProjection.relatedInformation)
        assertEquals(listOf(original), baseProjection.relatedInformation)
        assertDiagnosticContract(diagnostic, diagnosticProjection)
        assertFalse(baseProjection is DiagnosticContext)
        assertSame(base.languageVersionSettings, baseProjection.languageVersionSettings)
    }

    /** 追加也冻结已有与新增说明的当前内容，后续调用者修改不影响完成投影。 */
    @Test
    fun appendSnapshotsExistingAndNewMutableLists() {
        val original = note("original")
        val added = note("added")
        val existingInput = mutableListOf(original)
        val addedInput = mutableListOf(added)
        val context = diagnosticContext(existingInput)
        val appended = context.withRelatedInformation(addedInput)

        existingInput.clear()
        addedInput.clear()
        existingInput += note("later-original")
        addedInput += note("later-added")
        assertEquals(listOf(original, added), appended.relatedInformation)
        assertDiagnosticContract(context, appended)
    }

    /** DiagnosticContext 的接口与语言设置、文件和跨文件属性必须透传原语义上下文。 */
    private fun assertDiagnosticContract(
        original: DiagnosticContext,
        projection: DiagnosticBaseContext,
    ) {
        assertTrue(projection is DiagnosticContext)
        val diagnosticProjection = projection as DiagnosticContext
        assertSame(original.languageVersionSettings, diagnosticProjection.languageVersionSettings)
        assertEquals(original.containingFilePath, diagnosticProjection.containingFilePath)
        assertEquals(original.isCrossFileDiagnostic, diagnosticProjection.isCrossFileDiagnostic)
    }

    private fun diagnosticContext(information: List<CjDiagnosticRelatedInformation>): DiagnosticContext =
        object : DiagnosticContext by DiagnosticContext.Default {
            override val relatedInformation = information
            override val containingFilePath = "sample/source.cj"
            override val isCrossFileDiagnostic = true
        }

    private fun baseContext(information: List<CjDiagnosticRelatedInformation>): DiagnosticBaseContext =
        object : DiagnosticBaseContext {
            override val languageVersionSettings = LanguageVersionSettingsImpl.DEFAULT
            override val relatedInformation = information
        }

    private fun note(message: String): CjDiagnosticRelatedInformation = CjDiagnosticRelatedInformation(element = null, message = message)
}
