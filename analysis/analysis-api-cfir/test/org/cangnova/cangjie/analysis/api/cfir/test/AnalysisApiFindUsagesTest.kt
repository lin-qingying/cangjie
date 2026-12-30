package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchRequestCollector
import com.intellij.psi.search.SearchSession
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.Processor
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.analysis.test.framework.services.expressionMarkerProvider
import org.cangnova.cangjie.idea.search.CangJieReferencesSearchExecutor
import org.cangnova.cangjie.idea.search.CjGeneratedReference
import org.cangnova.cangjie.idea.search.CjGeneratedReferenceSearchProvider
import org.cangnova.cangjie.psi.CangJieResolveResult
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjImportAlias
import org.cangnova.cangjie.psi.CjMacroExpression
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.psiUtil.getStrictParentOfType
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 锁定仓颉 Find Usages 主链的正式能力。
 *
 * 这里不再只验证“能搜到一个 top-level 函数”这样的最小闭环，而是同时覆盖：
 * 1. top-level declaration usages
 * 2. extend member usages
 * 3. import alias usages
 * 4. pattern binding usages
 *
 * 这样 `useScope`、alias 扩展搜索名、引用解析与 references-search executor
 * 才能被当作一个统一子系统回归。
 */
class AnalysisApiFindUsagesTest : AbstractAnalysisApiExecutionTest(
    "analysis/analysis-api-cfir/testData/findUsages",
) {
    /**
     * 使用 standalone CFIR 配置运行 Find Usages 主链测试。
     */
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    /**
     * 验证顶层函数声明的 references-search 结果覆盖所有测试用例内调用位。
     */
    @Test
    fun topLevelFunctionUsages(mainFile: CjFile) {
        val declaration = PsiTreeUtil.findChildrenOfType(mainFile, CjNamedFunction::class.java)
            .single { it.name == "greet" }

        val references = findUsages(declaration)
        assertEquals(3, references.size, "Top-level 函数的 usages 数量不正确")
        assertTrue(
            references.all { it.element.containingFile == mainFile },
            "Top-level 函数回归夹具中的 usages 应全部落在主文件内",
        )
    }

    /**
     * 验证生成引用按真实目标参与 Find Usages，展示位置映射回宏调用 PSI。
     */
    @Test
    fun generatedReferenceMapsToMacroCall(mainFile: CjFile) {
        val declaration = PsiTreeUtil.findChildrenOfType(mainFile, CjNamedFunction::class.java)
            .single { it.name == "greet" }
        val macroCall = PsiTreeUtil.findChildrenOfType(mainFile, CjMacroExpression::class.java).single()
        val physicalReference = collectReferences(mainFile).single { it.isReferenceTo(declaration) }

        CjGeneratedReferenceSearchProvider.registerExtension(
            mainFile.project,
            object : CjGeneratedReferenceSearchProvider {
                override fun processGeneratedReferences(
                    project: com.intellij.openapi.project.Project,
                    scope: com.intellij.psi.search.SearchScope,
                    consumer: Processor<in CjGeneratedReference>,
                ): Boolean = consumer.process(CjGeneratedReference(physicalReference, macroCall, CangJieResolveResult(declaration)))
            },
        )

        val mappedUsages = findUsages(declaration).filter { it.element === macroCall }
        assertEquals(1, mappedUsages.size, "生成引用结果应定位到宏调用 PSI")
        assertEquals("greet", mappedUsages.single().canonicalText)
        assertTrue(mappedUsages.single().isReferenceTo(declaration))
    }

    /**
     * 验证 extend 成员函数可以通过统一 references-search executor 找到成员调用位。
     */
    @Test
    fun extendMemberUsages(mainFile: CjFile) {
        val declaration = PsiTreeUtil.findChildrenOfType(mainFile, CjNamedFunction::class.java)
            .single { it.name == "prettyPrint" && it.getStrictParentOfType<CjExtend>() != null }

        val references = findUsages(declaration)
        assertEquals(2, references.size, "extend 成员 usages 数量不正确")
        assertTrue(
            references.all { it.element.containingFile == mainFile },
            "extend 成员回归夹具中的 usages 应全部落在声明所在文件内",
        )
    }

    /**
     * 分别验证 import alias PSI 与原始被导入声明的 usages。
     */
    @Test
    fun importAliasUsages(mainFile: CjFile, testServices: TestServices) {
        val alias = PsiTreeUtil.findChildrenOfType(mainFile, CjImportAlias::class.java)
            .single { it.name == "welcome" }

        val aliasReferences = findUsages(alias)
        assertEquals(2, aliasReferences.size, "import alias PSI usages 数量不正确")
        assertReferencesStayInsideLocalScope(alias, aliasReferences)

        val providerFile = testServices.cjTestModuleStructure.allCjFiles
            .single { it.name == "provider.cj" }
        val originalDeclaration = PsiTreeUtil.findChildrenOfType(providerFile, CjNamedFunction::class.java)
            .single { it.name == "greet" }

        val originalReferences = findUsages(originalDeclaration)
        assertEquals(3, originalReferences.size, "原始声明应同时覆盖 alias import 与 alias 调用位")
        assertTrue(
            originalReferences.count { it.element.containingFile == mainFile } == 3,
            "通过 alias 进入的 usages 应全部出现在 consumer 文件中",
        )
    }

    /**
     * 验证 pattern binding 的 usages 仅在其局部作用域内返回。
     */
    @Test
    fun patternBindingUsages(mainFile: CjFile) {
        val bindingPattern =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjBindingPattern::class.java)
                .single { it.name == "value" }

        assertTrue(bindingPattern.references.isEmpty(), "CjBindingPattern 声明本身不应挂接假引用")
        assertNull(mainFile.findReferenceAt(bindingPattern.textOffset), "绑定声明名位置不应产出 PsiReference")
        val references = findUsages(bindingPattern)
        assertEquals(2, references.size, "pattern binding usages 数量不正确")
        assertReferencesStayInsideLocalScope(bindingPattern, references)
    }

    /**
     * 验证非 CjPatternVariable 宿主（match/for/if-let/while-let）与局部模式绑定均具备
     * LocalSearchScope，声明位不挂假引用，且 Find Usages 与 resolve 身份一致。
     */
    @Test
    fun nonVariablePatternBindingUseScopesAndUsages(
        mainFile: CjFile,
        testServices: TestServices,
    ) {
        val markers = testServices.expressionMarkerProvider
        val expectations =
            listOf(
                "localBinding" to 1,
                "typedBinding" to 2,
                "bareBinding" to 0,
                "enumPayload" to 2,
                "forBinding" to 2,
                "ifLetBinding" to 2,
                "whileLetBinding" to 1,
            )

        for ((caretTag, expectedCount) in expectations) {
            val pattern = markers.getBottommostElementOfTypeAtCaret<CjNamedPattern>(mainFile, caretTag)
            assertTrue(pattern.references.isEmpty(), "$caretTag 声明节点自身不应暴露 PsiReference")
            assertNull(mainFile.findReferenceAt(pattern.textOffset), "$caretTag 声明名偏移处不应命中假引用")
            val references = findUsages(pattern)
            assertEquals(expectedCount, references.size, "$caretTag usages 数量不正确")
            assertReferencesStayInsideLocalScope(pattern, references)
            references.forEach { reference ->
                assertTrue(reference.isReferenceTo(pattern), "$caretTag 引用应匹配声明")
                assertSame(pattern, reference.resolve(), "$caretTag 引用 resolve 应返回规范声明")
            }
        }
    }

    /** 全局 tuple 叶子必须按规范 PSI 搜索原名及全部别名，并排除被局部绑定遮盖的同名用法。 */
    @Test
    fun globalPatternLeafWithMultipleAliases(
        mainFile: CjFile,
        testServices: TestServices,
    ) {
        val providerFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "provider.cj" }
        val markers = testServices.expressionMarkerProvider
        val target = markers.getBottommostElementOfTypeAtCaret<CjBindingPattern>(providerFile, "target")
        val expected =
            listOf(
                "firstImport",
                "secondImport",
                "originalImport",
                "firstUse",
                "secondUse",
                "originalUse",
            ).map { markers.getBottommostElementOfTypeAtCaret<CjSimpleNameExpression>(mainFile, it) } +
                markers.getBottommostElementOfTypeAtCaret<CjSimpleNameExpression>(providerFile, "providerUse")

        val references = findUsages(target)
        assertEquals(expected.size, references.size, "全局叶子的原名、两个别名及导入引用必须完整且不重复")
        assertEquals(
            expected.map { it.containingFile.name to it.textRange }.toSet(),
            references.map { it.element.containingFile.name to it.rangeInElement.shiftRight(it.element.textRange.startOffset) }.toSet(),
            "结果必须精确匹配标记位置，不能包含 sibling、声明名称或局部同名引用",
        )
        references.forEach { reference ->
            assertTrue(reference.isReferenceTo(target), "每个搜索结果都必须指向全局叶子")
            assertSame(target, reference.resolve(), "所有别名必须保持同一个规范叶子 PSI 身份")
        }
    }

    /**
     * 验证类与构造器（含 import alias 与构造函数调用 `Meter(42)`）的 Find Usages 互操作契约：
     * - 查找 `class Meter` 必须同时命中类型引用、导入引用和构造器调用位；
     * - 查找 `init(seed: Int64)` 必须命中 `Meter(42)`、`Counter(7)`（alias）和委托调用，且不误命中纯类型引用 `direct: Meter`；
     * - 查找无参 `init()` 必须仅命中 `Meter()`，不与有参重载混淆。
     */
    @Test
    fun classAndConstructorUsages(
        mainFile: CjFile,
        testServices: TestServices,
    ) {
        val modelFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "model.cj" }
        val meterClass =
            PsiTreeUtil
                .findChildrenOfType(modelFile, CjClass::class.java)
                .single { it.name == "Meter" }
        val constructors = PsiTreeUtil.findChildrenOfType(meterClass, CjConstructor::class.java)
        val seedCtor = constructors.single { it.valueParameters.size == 1 }
        val emptyCtor = constructors.single { it.valueParameters.isEmpty() }

        val classUsages = findUsages(meterClass)
        val classUsageTexts = classUsages.map { it.element.text }
        assertTrue(
            classUsages.any { it.element.containingFile == mainFile && it.element.parent.text == "Meter(42)" },
            "查找 class Meter 应命中构造调用 Meter(42)，实际=$classUsageTexts",
        )
        assertTrue(
            classUsages.any { it.element.containingFile == mainFile && it.element.parent.text == "Meter()" },
            "查找 class Meter 应命中构造调用 Meter()，实际=$classUsageTexts",
        )
        assertTrue(
            classUsages.any { it.element.containingFile == mainFile && it.element.parent.text == "Counter(7)" },
            "查找 class Meter 应命中别名构造调用 Counter(7)，实际=$classUsageTexts",
        )
        assertTrue(
            classUsages.any {
                it.element.containingFile == mainFile && it.element.text == "Meter" &&
                    it.element.parent !is org.cangnova.cangjie.psi.CjCallExpression
            },
            "查找 class Meter 应同时保留类型引用与导入引用，实际=$classUsageTexts",
        )

        val seedCtorUsages = findUsages(seedCtor)
        assertTrue(
            seedCtorUsages.any { it.element.containingFile == mainFile && it.element.parent.text == "Meter(42)" },
            "查找 init(seed: Int64) 应命中 Meter(42)，实际=${seedCtorUsages.map { it.element.text }}",
        )
        assertTrue(
            seedCtorUsages.any { it.element.containingFile == mainFile && it.element.parent.text == "Counter(7)" },
            "查找 init(seed: Int64) 应命中别名调用 Counter(7)，实际=${seedCtorUsages.map { it.element.text }}",
        )
        assertTrue(
            seedCtorUsages.none { it.element.parent is org.cangnova.cangjie.psi.CjUserType },
            "查找 init(seed: Int64) 不应误命中纯类型引用 direct: Meter",
        )

        val emptyCtorUsages = findUsages(emptyCtor)
        assertEquals(1, emptyCtorUsages.size, "无参 init() 应精确命中 Meter() 一次")
        assertEquals(
            "Meter()",
            emptyCtorUsages
                .single()
                .element.parent.text,
        )
    }

    /**
     * 通过仓颉 references-search executor 收集目标 PSI 的全部引用。
     */
    private fun findUsages(target: PsiElement): List<PsiReference> {
        val references = mutableListOf<PsiReference>()
        val executor = CangJieReferencesSearchExecutor()
        val parameters = ReferencesSearch.SearchParameters(
            target,
            target.useScope,
            false,
            SearchRequestCollector(SearchSession(target)),
        )
        executor.execute(
            parameters,
            Processor { reference ->
                references += reference
                true
            },
        )
        return references
    }

    /** 收集文件 PSI 树上暴露的所有 PSI references。 */
    private fun collectReferences(file: CjFile): List<PsiReference> = buildList {
        file.accept(object : com.intellij.psi.PsiRecursiveElementWalkingVisitor() {
            override fun visitElement(element: PsiElement) {
                addAll(element.references)
                super.visitElement(element)
            }
        })
    }

    /**
     * 断言局部声明的引用结果没有逃逸出声明自身的 `LocalSearchScope`。
     */
    private fun assertReferencesStayInsideLocalScope(
        target: PsiElement,
        references: List<PsiReference>,
    ) {
        val localScope = target.useScope as? LocalSearchScope
            ?: error("Expected LocalSearchScope for ${target::class.simpleName}")

        assertTrue(
            references.all { reference ->
                localScope.scope.any { root ->
                    root == reference.element || PsiTreeUtil.isAncestor(root, reference.element, false)
                }
            },
            "局部声明的 usages 不应逃逸出其 LocalSearchScope",
        )
    }
}
