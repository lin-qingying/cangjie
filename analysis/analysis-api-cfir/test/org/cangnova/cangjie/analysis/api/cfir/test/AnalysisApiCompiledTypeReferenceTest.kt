package org.cangnova.cangjie.analysis.api.cfir.test

import com.intellij.psi.PsiManager
import com.intellij.psi.search.LocalSearchScope
import com.intellij.psi.search.SearchRequestCollector
import com.intellij.psi.search.SearchSession
import com.intellij.psi.search.searches.ReferencesSearch
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.Processor
import org.cangnova.cangjie.analysis.api.cfir.test.configurators.CaCfirAnalysisApiTestConfiguratorFactory
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.markers.CaNamedSymbol
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisApiTestConfiguratorFactoryData
import org.cangnova.cangjie.analysis.test.framework.test.configurators.AnalysisSessionMode
import org.cangnova.cangjie.analysis.test.framework.test.configurators.FrontendKind
import org.cangnova.cangjie.analysis.test.framework.test.configurators.TestModuleKind
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.idea.references.mainReference
import org.cangnova.cangjie.idea.search.CangJieReferencesSearchExecutor
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjCallableDeclaration
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjOptionType
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjStruct
import org.cangnova.cangjie.psi.CjTypeParameter
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.packgae.CangJiePackage
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** IDE 模式通过真实 CJO 反编译 stub 保留签名 PSI，限定段查询不能进入源码解析器。 */
class AnalysisApiCompiledTypeReferenceTest :
    AbstractAnalysisApiExecutionTest("analysis/analysis-api-cfir/testData/compiledTypeReferences") {
    override val configurator: AnalysisApiTestConfigurator =
        CaCfirAnalysisApiTestConfiguratorFactory.createConfigurator(
            AnalysisApiTestConfiguratorFactoryData(
                frontend = FrontendKind.Cfir,
                moduleKind = TestModuleKind.Source,
                analysisSessionMode = AnalysisSessionMode.Normal,
                analysisApiMode = AnalysisApiMode.Ide,
            ),
        )

    /**
     * 真实 CJO 签名中的 std.core.Array<T> 三个名字各有独立目标；源码分析会话与
     * mainReference 两条入口必须分别返回包前缀和末段类型，不能把包段解析成 Array。
     */
    @Test
    fun compiledQualifiedTypeReferences(mainFile: CjFile) {
        val stdCoreFile =
            BuiltinsVirtualFileProvider
                .getInstance()
                .getBuiltinVirtualFiles(mainFile.project)
                .mapNotNull { PsiManager.getInstance(mainFile.project).findFile(it) }
                .filterIsInstance<CjFile>()
                .single { it.name == "std.core.cjo" }
        assertTrue(stdCoreFile.isCompiled, "回归必须使用真实 std.core CJO PSI")
        val array =
            stdCoreFile.declarations.filterIsInstance<CjStruct>().single { it.getClassId() == StdlibClassIds.Array }
        val signatureReferences =
            array.declarations.filterIsInstance<CjCallableDeclaration>().flatMap { declaration ->
                listOfNotNull(declaration.typeReference) + declaration.valueParameters.mapNotNull { it.typeReference }
            }
        val qualifiedArrayTypes =
            signatureReferences
                .flatMap { PsiTreeUtil.findChildrenOfType(it, CjUserType::class.java) }
                .filter { type ->
                    generateSequence(type) { it.qualifier }.toList().asReversed().map { it.referencedName } ==
                        listOf("std", "core", "Array")
                }
        assertTrue(qualifiedArrayTypes.isNotEmpty(), "真实 Array 构造器或方法签名必须包含 std.core.Array<T>")
        val type = qualifiedArrayTypes.minBy { it.textOffset }
        val references =
            generateSequence(type) { it.qualifier }.toList().asReversed().map { requireNotNull(it.referenceExpression) }
        assertEquals(listOf("std", "core", "Array"), references.map { it.referencedName })

        val sourceAnalysisReport =
            analyzeForTest(mainFile) {
                for ((index, expectedPackage) in listOf("std", "std.core").withIndex()) {
                    val symbol = references[index].resolveToSymbols().single()
                    assertTrue(symbol is CaPackageSymbol, "$expectedPackage 必须解析为包符号，实际 ${symbol::class.simpleName}")
                    assertEquals(expectedPackage, (symbol as CaPackageSymbol).fqName.asString())
                }
                val symbol = references.last().resolveToSymbols().single()
                assertTrue(symbol is CaClassSymbol, "Array 末段必须解析为实际 std.core.Array 类型")
                assertEquals(StdlibClassIds.Array, (symbol as CaClassSymbol).classId)
                assertSame(array, symbol.psi)
                "sourceUseSite: symbol=${symbol::class.java.name}, name=${symbol.name.asString()}, " +
                    "psi=${symbol.psi?.javaClass?.name}, " +
                    "scopeContainsArray=${analysisScope.contains(array.containingCjFile.virtualFile)}"
            }

        for ((index, expectedPackage) in listOf("std", "std.core").withIndex()) {
            val target = references[index].mainReference.resolve()
            assertTrue(target is CangJiePackage, "$expectedPackage 的 mainReference 必须导航到包")
            assertEquals(expectedPackage, (target as CangJiePackage).qualifiedName)
        }
        for (useSite in listOf<CjElement>(mainFile, references.last())) {
            analyzeForTest(useSite) {
                val symbols = stdCoreFile.getFileScope().classifiers(listOf(Name.identifier("Array"))).toList()
                assertEquals(1, symbols.size, "CJO 包作用域必须在源码与二进制使用点都返回实际 Array")
                assertSame(array, symbols.single().psi)
            }
        }
        val target = references.last().mainReference.resolve()
        val expressionAnalysisReport =
            analyzeForTest(references.last()) {
                val symbols = references.last().resolveToSymbols().toList()
                "compiledExpressionUseSite: count=${symbols.size}, " +
                    "symbols=${symbols.map { symbol ->
                        "kind=${symbol::class.java.name}, name=${(symbol as? CaNamedSymbol)?.name?.asString()}, " +
                            "psi=${symbol.psi?.javaClass?.name}, psiText=${symbol.psi?.text?.take(240)}"
                    }}, scopeContainsArray=${analysisScope.contains(array.containingCjFile.virtualFile)}"
            }
        assertTrue(
            target is CjClassLikeDeclaration,
            "Array 的 mainReference 必须导航到类型声明；targetClass=${target?.javaClass?.name}, " +
                "targetText=${target?.text?.take(240)}；$sourceAnalysisReport；$expressionAnalysisReport",
        )
        assertEquals(StdlibClassIds.Array, (target as CjClassLikeDeclaration).getClassId())
        assertSame(array, target)
    }

    /**
     * 回归锁：
     * 1. `?T` / `??T` / `?Array<Byte>` 语法糖内层类型必须解析到真实内层声明（`T` / `Array`），绝不误解析成 `std.core.Option`；
     * 2. 从类型参数 `T` 查找使用必须命中 `?T` 与 `??T`；
     * 3. 从 `std.core.Option` 查找使用必须同时命中显式 `Option<Int64>` 与 `?T` 语法糖位点，但语法糖位点本身不挂源码导航引用；
     * 4. 真实 CJO 反编译属性（例如 `std.core.Array.size`）必须支持 `createPointer()` 并跨会话恢复。
     */
    @Test
    fun optionSugarReferencesAndCompiledPropertyPointer(mainFile: CjFile) {
        val stdCoreFile =
            BuiltinsVirtualFileProvider
                .getInstance()
                .getBuiltinVirtualFiles(mainFile.project)
                .mapNotNull { PsiManager.getInstance(mainFile.project).findFile(it) }
                .filterIsInstance<CjFile>()
                .single { it.name == "std.core.cjo" }
        val optionEnum =
            PsiTreeUtil
                .findChildrenOfType(stdCoreFile, CjEnum::class.java)
                .singleOrNull { it.getClassId() == StdlibClassIds.Option }
                ?: error(
                    "std.core.cjo 中未找到 Option enum，实际 enums=${PsiTreeUtil.findChildrenOfType(
                        stdCoreFile,
                        CjEnum::class.java,
                    ).map { it.name }}",
                )
        val arrayStruct =
            PsiTreeUtil
                .findChildrenOfType(stdCoreFile, CjStruct::class.java)
                .singleOrNull { it.getClassId() == StdlibClassIds.Array }
                ?: error("std.core.cjo 中未找到 Array struct")
        val sizeProps =
            PsiTreeUtil
                .findChildrenOfType(stdCoreFile, CjProperty::class.java)
                .filter { it.name == "size" }
        assertTrue(sizeProps.isNotEmpty(), "std.core.cjo 应包含至少一个名为 `size` 的反编译属性")

        // 1. 编译期属性 pointer 往返恢复（覆盖 class/struct/interface/extend 中的全部 `size` 属性）
        for (sizeProp in sizeProps) {
            val ownerHeader =
                sizeProp.parent
                    ?.parent
                    ?.text
                    ?.lineSequence()
                    ?.firstOrNull()
                    .orEmpty()
            val (sizePointer, callableIdText) =
                analyzeForTest(mainFile) {
                    val symbol = sizeProp.symbol as CaPropertySymbol
                    symbol.createPointer() to "${symbol.callableId} / loc=${symbol.location}"
                }
            analyzeForTest(mainFile) {
                val restored = sizePointer.restoreSymbol(this)
                assertNotNull(
                    restored,
                    "CJO 反编译属性 `$ownerHeader :: size` ($callableIdText, pointer=${sizePointer::class.simpleName}) 的 pointer 必须能在新会话中恢复",
                )
                assertEquals("size", restored!!.name.asString())
            }
        }

        // 2. `?T` / `??T` / `?Array<Byte>` 解析到真实内层类型而非 Option
        val typeParamT =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjTypeParameter::class.java)
                .single { it.name == "T" }
        val tRefs =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjUserType::class.java)
                .filter { it.referencedName == "T" }
        assertEquals(3, tRefs.size, "夹具应包含 3 处 `?T`/`??T` 中的 T 引用")
        for (tUserType in tRefs) {
            val refExpr = requireNotNull(tUserType.referenceExpression)
            analyzeForTest(mainFile) {
                val resolvedSymbols = refExpr.resolveToSymbols().toList()
                assertEquals(1, resolvedSymbols.size, "`${tUserType.parent.text}` 的 T 应解析为唯一符号")
                assertTrue(
                    resolvedSymbols.single() is CaTypeParameterSymbol,
                    "`${tUserType.parent.text}` 的 T 必须解析为 CaTypeParameterSymbol，实际为 ${resolvedSymbols.single()::class.simpleName}",
                )
            }
            assertSame(typeParamT, refExpr.mainReference.resolve(), "`${tUserType.parent.text}` 的 T 必须跳转到类型参数 T")
        }

        val arrayUserType =
            PsiTreeUtil
                .findChildrenOfType(mainFile, CjUserType::class.java)
                .single { it.referencedName == "Array" }
        val arrayRef = requireNotNull(arrayUserType.referenceExpression)
        assertSame(arrayStruct, arrayRef.mainReference.resolve(), "`?Array<Byte>` 中的 Array 必须跳转到 Array 而非 Option")

        // 3. 从类型参数 T 查找使用必须命中 3 处 `?T` / `??T`
        val tUsages = findLocalUsages(typeParamT, mainFile)
        assertEquals(3, tUsages.size, "类型参数 T 的 Find Usages 必须命中所有 `?T`/`??T` 位点")

        // 4. 从 std.core.Option 查找使用必须命中显式 Option<Int64> + 所有 CjOptionType 语法糖位点，
        //    同时确认 CjOptionType 自身不注册源码 PsiReference（不会从 `?T` 误跳转到 Option）
        val optionTypeNodes = PsiTreeUtil.findChildrenOfType(mainFile, CjOptionType::class.java)
        assertTrue(optionTypeNodes.isNotEmpty())
        assertTrue(
            optionTypeNodes.all { it.references.isEmpty() },
            "CjOptionType 自身不得注册源码 PsiReference，避免编辑器误跳转至 Option",
        )
        val optionUsages = findLocalUsages(optionEnum, mainFile)
        assertTrue(
            optionUsages.any { it.element is CjOptionType },
            "从 std.core.Option 查找使用时必须包含 `?T` 语法糖位点，实际命中: ${optionUsages.map { it.element.text }}",
        )
        assertEquals(
            1 + optionTypeNodes.size,
            optionUsages.size,
            "Option 的 Find Usages 应命中 1 处显式 Option<Int64> + ${optionTypeNodes.size} 处 `?` 语法糖",
        )
    }

    private fun findLocalUsages(
        target: com.intellij.psi.PsiElement,
        file: CjFile,
    ): List<com.intellij.psi.PsiReference> {
        val params =
            ReferencesSearch.SearchParameters(
                target,
                LocalSearchScope(file),
                false,
                SearchRequestCollector(SearchSession(target)),
            )
        val results = mutableListOf<com.intellij.psi.PsiReference>()
        CangJieReferencesSearchExecutor().execute(
            params,
            Processor { ref ->
                results.add(ref)
                true
            },
        )
        return results
    }
}
