package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.cfir.diagnostics.CaCfirDiagnostic
import org.cangnova.cangjie.analysis.api.components.CaDiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.api.components.getPackageScope
import org.cangnova.cangjie.analysis.api.components.renderAnnotated
import org.cangnova.cangjie.analysis.api.renderer.declarations.impl.CaDeclarationRendererForQuickDocumentation
import org.cangnova.cangjie.analysis.api.renderer.declarations.withSemanticAnnotations
import org.cangnova.cangjie.analysis.api.resolution.CaErrorCallInfo
import org.cangnova.cangjie.analysis.api.resolution.CaFunctionCall
import org.cangnova.cangjie.analysis.api.resolution.CaSuccessCallInfo
import org.cangnova.cangjie.analysis.api.resolution.symbol
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolLocation
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.rendering.CangJieSemanticKind
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@OptIn(CaExperimentalApi::class)
class PackageQualifierAndErrorCallResolutionTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/analysis-api-cfir/testData/packageQualifier",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun packageQualifierAndErrorCalls(packageQualifierAndErrorCalls: CjFile) {
        val file = packageQualifierAndErrorCalls

        analyze<Unit>(file) {
            // 1. `core.println("hello")` 中 `core` 必须解析为 `CaPackageSymbol(std.core)`
            val corePrintlnDot =
                PsiTreeUtil
                    .findChildrenOfType(file, CjDotQualifiedExpression::class.java)
                    .single { it.text == """core.println("hello")""" }
            val coreRef = corePrintlnDot.receiverExpression as CjNameReferenceExpression
            val coreSymbols = coreRef.resolveToSymbols()
            val corePkg = coreSymbols.filterIsInstance<CaPackageSymbol>().singleOrNull()
            assertNotNull(corePkg, "core.println 中的 core 必须解析为 CaPackageSymbol，实际 $coreSymbols")
            assertEquals(FqName("std.core"), corePkg!!.fqName)

            // 2. `values.add(1)` 的 resolveToCall 必须返回 CaErrorCallInfo，不得抛 CfirErrorFunctionSymbol 异常
            val valuesAddCall =
                PsiTreeUtil
                    .findChildrenOfType(file, CjCallExpression::class.java)
                    .single { it.text == "add(1)" }
            val valuesAddInfo = valuesAddCall.resolveToCall()
            assertTrue(valuesAddInfo is CaErrorCallInfo, "values.add(1) 应为 CaErrorCallInfo，实际 $valuesAddInfo")

            // 3. `println(values.size)` 在实参为错误类型时保留全部 std.core.println 候选
            val printlnValuesSizeCall =
                PsiTreeUtil
                    .findChildrenOfType(file, CjCallExpression::class.java)
                    .single { it.text == "println(values.size)" }
            val printlnInfo = printlnValuesSizeCall.resolveToCall()
            assertTrue(printlnInfo is CaErrorCallInfo, "println(values.size) 应返回带候选的 CaErrorCallInfo，实际 $printlnInfo")
            val candidateCalls = (printlnInfo as CaErrorCallInfo).candidateCalls
            assertTrue(candidateCalls.isNotEmpty(), "println(values.size) 必须保留候选调用以维持语义高亮")
            assertTrue(
                candidateCalls.all { it is CaFunctionCall<*> && it.symbol.location == CaSymbolLocation.TOP_LEVEL },
                "println(values.size) 的所有候选应均为顶层函数",
            )

            // 4. `std.core.println("bare")`：首段 `std` 报错，同时 `std.core` 与 `println` 正常恢复解析
            val barePrintlnDot =
                PsiTreeUtil
                    .findChildrenOfType(file, CjDotQualifiedExpression::class.java)
                    .single { it.text == """std.core.println("bare")""" }
            val bareCoreRef =
                (barePrintlnDot.receiverExpression as CjDotQualifiedExpression).selectorExpression as CjNameReferenceExpression
            val bareCoreSymbols = bareCoreRef.resolveToSymbols()
            val bareCorePkg = bareCoreSymbols.filterIsInstance<CaPackageSymbol>().singleOrNull()
            assertNotNull(bareCorePkg, "std.core.println 中的 core 应恢复为 CaPackageSymbol(std.core)，实际 $bareCoreSymbols")
            assertEquals(FqName("std.core"), bareCorePkg!!.fqName)
            val barePrintlnCall = barePrintlnDot.selectorExpression as CjCallExpression
            assertTrue(barePrintlnCall.resolveToCall() is CaSuccessCallInfo, "std.core.println 应成功解析到 std.core.println")

            // 5. 诊断检查：NOT_MEMBER_OF 文案对齐官方 cjc（package 'std.core' / class 'Foo'），裸 std 报 UNRESOLVED_REFERENCE 且无级联错误
            val diagnostics = file.collectDiagnostics(CaDiagnosticCheckerFilter.ONLY_COMMON_CHECKERS)
            val notMemberMessages = diagnostics.filterIsInstance<CaCfirDiagnostic.NotMemberOf>().map { it.defaultMessage }
            assertEquals(
                listOf(
                    "'ArrayList' is not a member of package 'std.core'",
                    "'ArrayList' is not a member of package 'std.core'",
                    "'missing' is not a member of class 'Foo'",
                ),
                notMemberMessages,
                "NOT_MEMBER_OF 诊断文案必须与官方 cjc 对齐，实际 $notMemberMessages",
            )

            val unresolvedStdDiagnostics =
                diagnostics
                    .filterIsInstance<CaCfirDiagnostic.UnresolvedReference>()
                    .filter { it.psi.text == "std" }
            assertEquals(2, unresolvedStdDiagnostics.size, "两处裸 std.core.* 的首段 std 必须各报一次 UNRESOLVED_REFERENCE")
            assertFalse(
                diagnostics.any { it.psi.text == "nonExistent" },
                "裸 std.core.nonExistent() 不得在 nonExistent 上产生级联诊断",
            )

            // 6. Quick Doc 渲染器：`internal open class Holder<T>` 中 `open` 必须带 KEYWORD 语义标注
            val holderClass = PsiTreeUtil.findChildrenOfType(file, CjClass::class.java).single { it.name == "Holder" }
            val annotated =
                holderClass.symbol.renderAnnotated(
                    CaDeclarationRendererForQuickDocumentation.WITH_SHORT_NAMES.withSemanticAnnotations(),
                )
            val openStart = annotated.text.indexOf("open")
            assertTrue(openStart >= 0, "Quick Doc 定义头应包含 open: ${annotated.text}")
            assertTrue(
                annotated.annotations.any {
                    it.kind == CangJieSemanticKind.KEYWORD &&
                        it.startOffset == openStart &&
                        it.endOffset == openStart + "open".length
                },
                "soft keyword `open` 必须携带 KEYWORD 语义标注，实际 ${annotated.annotations}",
            )

            // 7. `getPackageScope(std)` 枚举直接子包（含 `ast`/`core`/`collection`），`getPackageScope(std.core)` 枚举顶层声明
            val stdScope = requireNotNull(getPackageScope(FqName("std")))
            val stdSubpackages = stdScope.getPackageSymbols { true }.map { it.fqName.shortName().asString() }.toSet()
            assertTrue("ast" in stdSubpackages, "std 子包应包含 ast，实际 $stdSubpackages")
            assertTrue("core" in stdSubpackages, "std 子包应包含 core，实际 $stdSubpackages")

            val coreScope = requireNotNull(getPackageScope(FqName("std.core")))
            assertTrue(
                coreScope.getPossibleCallableNames().any { it.asString() == "println" },
                "std.core 包作用域应包含 println",
            )
        }
    }
}
