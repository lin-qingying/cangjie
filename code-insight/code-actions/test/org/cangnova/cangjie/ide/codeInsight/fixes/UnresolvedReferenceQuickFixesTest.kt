package org.cangnova.cangjie.ide.codeInsight.fixes

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** rename 修复只使用真实词法或接收者成员作用域，并保留可见性与期望类型约束。 */
@OptIn(CaExperimentalApi::class)
class UnresolvedReferenceQuickFixesTest :
    AbstractAnalysisApiExecutionTest("code-insight/code-actions/testData/fixes/unresolvedReference") {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun renameReferenceUsesExpectedTypeInLexicalScope(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'marker'" in texts, "真实 Int64 局部变量必须作为修复候选，actual=$texts")
        assertFalse("Rename reference to 'wrongType'" in texts, "Bool 局部值不能修复 Int64 返回位置，actual=$texts")
    }

    @Test
    fun renameReferenceUsesOnlyVisibleCompatibleReceiverMembers(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'marker'" in texts, "接收者真实可见 Int64 成员必须作为候选，actual=$texts")
        assertFalse("Rename reference to 'hidden'" in texts, "私有接收者成员不能提供给类外使用点，actual=$texts")
        assertFalse("Rename reference to 'wrongType'" in texts, "接收者 Bool 成员不能修复 Int64 返回位置，actual=$texts")
    }

    /** 类型接收者只能取得静态成员，实例字段不能作为 Type.missing 的修复。 */
    @Test
    fun renameTypeReceiverUsesOnlyCompatibleStaticMembers(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'staticValue'" in texts, "类型接收者必须提供真实 Int64 静态成员，actual=$texts")
        assertFalse("Rename reference to 'instanceValue'" in texts, "类型接收者不能提供实例字段，actual=$texts")
        assertFalse("Rename reference to 'wrongType'" in texts, "Bool 静态字段不能修复 Int64 位置，actual=$texts")
    }

    /** 当前调用的实参与返回期望共同决定函数候选，不能只按函数名或声明返回类型挑选。 */
    @Test
    fun renameCallChecksArgumentTypesAndArity(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'takeInt'" in texts, "Int64 形参候选必须能接收当前字面量实参，actual=$texts")
        assertFalse("Rename reference to 'foo'" in texts, "Bool 形参和零形参两个 foo 重载都不能接收 missing(1)，actual=$texts")
        assertFalse("Rename reference to 'value'" in texts, "无形参的外围函数不能接收当前一个实参，actual=$texts")
    }

    /** 泛型候选必须用当前实参推断 T，再验证实际替换后的 Int64 返回类型。 */
    @Test
    fun renameCallInfersGenericArgumentAndReturnType(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'id'" in texts, "id<T>(value: T): T 必须按当前 1 实参推断为合法候选，actual=$texts")
        assertFalse("Rename reference to 'boolValue'" in texts, "实参可用但返回 Bool 的候选不能修复 Int64 调用位置，actual=$texts")
    }

    /** 完整赋值片段必须排除不可写的 let，保留真正能够作为左值的 var。 */
    @Test
    fun renameAssignmentPreservesWritableLocalVariable(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'writable'" in texts, "当前赋值必须保留合法 var 候选，actual=$texts")
        assertFalse("Rename reference to 'marker'" in texts, "let 即使类型匹配也不能作为赋值修复，actual=$texts")
    }

    /** 只读属性与可写字段具有不同的赋值义务，不能只比较其声明类型。 */
    @Test
    fun renameMemberAssignmentExcludesReadonlyProperty(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'writable'" in texts, "成员赋值必须保留实际可写字段，actual=$texts")
        assertFalse("Rename reference to 'readOnly'" in texts, "没有 setter 的属性不能作为写位置修复，actual=$texts")
    }

    /** main 入口的返回义务必须阻止 Bool 改名候选，同时保留合法 Int64 局部值。 */
    @Test
    fun renameMainReturnRejectsBoolAndPreservesIntegerCandidate(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'exitCode'" in texts, "main 的合法整数候选必须保留，actual=$texts")
        assertFalse("Rename reference to 'marker'" in texts, "Bool 候选不能满足 main 的整数返回义务，actual=$texts")
    }

    /** 官方 ! 支持整数按位取反及 Bool 逻辑非；完整结果仍须满足外层 Int64 返回义务。 */
    @Test
    fun renameUnaryReturnPreservesOperatorAndFunctionTypeObligations(file: CjFile) {
        val texts = renameFixes(file)
        assertTrue("Rename reference to 'marker'" in texts, "Int64 按位取反仍返回 Int64，合法候选必须保留，actual=$texts")
        assertFalse("Rename reference to 'boolMarker'" in texts, "!Bool 不能满足外层 Int64 返回义务，actual=$texts")
    }

    private fun renameFixes(file: CjFile): List<String> =
        analyzeForTest(file) {
            with(QuickFixTestSupport) {
                val diagnostics = collectCommonDiagnostics(file)
                if (diagnostics.any { it is CaCfirDiagnostic.NotMemberOf }) {
                    fixesFor<CaCfirDiagnostic.NotMemberOf>(diagnostics, UnresolvedReferenceQuickFixFactories.renameMember)
                } else {
                    fixesFor<CaCfirDiagnostic.UnresolvedReference>(diagnostics, UnresolvedReferenceQuickFixFactories.rename)
                }.map { it.text }
            }
        }
}
