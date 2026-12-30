@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostic

import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieFileBasedDeclarationProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.CfirDesignation
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.DiagnosticCheckerFilter
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDiagnosticsForFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets.LLCfirResolveTargetVisitor
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets.LLCfirWholeElementResolveTarget
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.DiagnosticCollectionFailures
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolvableSessionForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.analysis.test.framework.projectStructure.cjTestModuleStructure
import org.cangnova.cangjie.cfir.CfirElementWithResolveState
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrorsDefaultMessages
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhaseRecursively
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.test.services.TestServices
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 通过真实 IDE structure-element 收集入口验证 Sema 与后续常量流诊断的阶段边界。 */
class SourcePostSemaDiagnosticsTest : AbstractAnalysisApiExecutionTest(
    "analysis/low-level-api-cfir/testData/diagnostics/postSema",
) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    /** 单声明根必须保留 CFA，且同一模式只能报告一次。 */
    @Test
    fun constantPattern(mainFile: CjFile) {
        assertDiagnosticNames(mainFile, listOf(CfirErrors.UNREACHABLE_PATTERN.name))
    }

    /** 即使语义错误位于后面的分支，CFA 也必须等待完整声明的 Sema 结果。 */
    @Test
    fun laterSemanticError(mainFile: CjFile) {
        assertDiagnosticNames(mainFile, listOf(CfirErrors.UNRESOLVED_REFERENCE.name))
    }

    /** 类内 private 成员访问必须使用真实的 use-site 容器链，不得被当成跨类访问。 */
    @Test
    fun privateMemberAccess(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 局部解构 pattern binding 参与比较时，必须能从 owner 取得已推断的返回类型。 */
    @Test
    fun patternBindingComparison(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 枚举构造器没有函数体，BODY_RESOLVE 不得把它当成可 body 解析的目标。 */
    @Test
    fun enumConstructor(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 顶层 pattern binding 的 initializer 由 owner 派生，LL 状态保持器不得改写它。 */
    @Test
    fun topLevelPatternVariable(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 类成员函数内的解构 binding 与 private 成员访问必须共享正确的外围类容器。 */
    @Test
    fun patternBindingInClassMember(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** match 分支 binding 在比较中使用时，类型必须已从分支模式写入。 */
    @Test
    fun matchPatternBindingComparison(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 跨文件包级 constant 必须进入包的顶层 callable 索引并可解析。 */
    @Test
    fun useCrossFileConstant(mainFile: CjFile, testServices: TestServices) {
        val constantsFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "constants.cj" }
        assertCrossFileCallableIsIndexed(constantsFile, "SHARED_CONST")
        assertNoDiagnostics(mainFile)
    }

    /** 跨文件包级 let pattern binding 必须进入包的顶层 callable 索引并可解析。 */
    @Test
    fun useCrossFileLet(mainFile: CjFile, testServices: TestServices) {
        val sharedLetFile = testServices.cjTestModuleStructure.allCjFiles.single { it.name == "sharedLet.cj" }
        assertCrossFileCallableIsIndexed(sharedLetFile, "sharedRoot")
        assertNoDiagnostics(mainFile)
    }

    /**
     * 同包另一文件的裸枚举构造器必须进入包级 callable 入口。
     *
     * 官方 `Sema/TypeCheckCall.cpp` 的 `CalculateEnumCtorScopeLevel` 把 enum 限定位之外的
     * 构造器按 global scope level 参与查找；已编译库侧（stub provider）本来就按此暴露，
     * 源码侧 provider 若只收集顶层函数/属性就会漏掉枚举项，真实项目表现为
     * `super(Query)` / `hasCapability(SSL)` 等值位置成片 `UNRESOLVED_REFERENCE`。
     */
    @Test
    fun useCrossFileEnumConstructor(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        val enumConstructors = session.symbolProvider.getTopLevelCallableSymbols(
            FqName("test"),
            Name.identifier("Query"),
        )
        assertTrue(
            enumConstructors.any { it is CfirEnumConstructorSymbol },
            "Same-package enum constructor `Query` must be exposed through the package-level " +
                "callable entry; got=${enumConstructors.map { it::class.simpleName }}",
        )
        assertNoDiagnostics(mainFile)
    }

    /**
     * 枚举项与可见的同名类型共存时，裸引用解析成类型，不会回退到枚举项。
     *
     * 官方 `Sema/TypeCheckExpr/NameReferenceExpr.cpp` 的 `InferRefExpr` 先做普通 `Lookup`，
     * 只有结果为空（或全是宏函数）时才进入 `EnumSugarChecker`；`EnumSugarTargetsFinder::RefineTargets`
     * 只在枚举项候选之间筛选。cjc 1.0.0 / 1.0.5 / 1.1.3 实测：`AuthMoreData`、`Error`（`std.core.Error`）、
     * `String`（`std.core.String`）三处各报一条 `sema_ref_not_be_type` 与一条 `sema_mismatched_types`。
     */
    @Test
    fun enumEntryShadowedByTypeName(mainFile: CjFile) {
        assertDiagnosticNames(
            mainFile,
            List(3) { CfirErrors.REF_NOT_BE_TYPE.name } + List(3) { CfirErrors.TYPE_MISMATCH.name },
        )
    }

    /**
     * 源码依赖模块的接口重载必须使用 SDK CJO provider 提供的 `std.core.Array<Byte>` 类型。
     *
     * 此 fixture 的 lib/main 都是 Source 模块，二进制读取来自 SDK；缺 builtins 根时，
     * 依赖成员 {@code finish()} 的返回类型会退化成 error type，
     * `reduceInvalidReturnTypeOverloads` 会把正确的零参候选淘汰，使 `sha256.finish()`
     * 误报 `WRONG_NUMBER_OF_ARGUMENTS`（真实项目 stdx `Digest.finish` 即此形态）。
     */
    @Test
    fun libraryMemberOverloadCall(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /**
     * 同包另一文件导入 `std.sync` 时，本文件的 `synchronized` 不得误报 `USE_EXPR_WITHOUT_IMPORT`。
     *
     * 官方判定走 `GetImportedDecl(std.sync, "Lock")`，取决于包级 import 并集；
     * 只按当前文件 import 判定会在 mariadb `transaction.cj`（同包 `connection.cj` 导入）上误报。
     */
    @Test
    fun synchronizedLockFromSiblingImport(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /**
     * `Array<?Array<Byte>>(n, repeat: [])` 的空数组字面量必须按 `Option` 自动装箱后的
     * `Array<Byte>` 推断元素类型（官方 `ChkArrayLit` 在 box 后检查数组目标）。
     */
    @Test
    fun repeatEmptyArrayLiteral(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /**
     * 递归构造器检查沿 `super(...)` 走到另一文件的父类构造器时，父类构造器体仍是 lazy body。
     *
     * 读 `CfirLazyBlock.statements` 会抛 `CfirLazyBlock should be resolved before accessing`，
     * 让整个文件的声明检查被隔离（真实项目 `server_auth_more_data.cj` 的 3 条隔离异常）。
     */
    @Test
    fun recursiveConstructorLazySuperConstructor(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    private fun assertCrossFileCallableIsIndexed(declarationFile: CjFile, name: String) {
        val callableId = CallableId(FqName("test"), Name.identifier(name))
        val provider = CangJieFileBasedDeclarationProvider(declarationFile)
        val callableNames = provider.getTopLevelCallableNamesInPackage(FqName("test"))
        val indexedFiles = provider.getTopLevelCallableFiles(callableId)
        val cfirFile = declarationFile.getOrBuildCfirFile(declarationFile.getResolutionFacadeForTest())
        val cfirBindings = cfirFile.declarations
            .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirPatternVariable>()
            .flatMap { patternVariable -> patternVariable.pattern.bindingVariables() }
            .map { binding -> binding.name.asString() }
        val session = declarationFile.getResolvableSessionForTest()
        val symbols = session.symbolProvider.getTopLevelCallableSymbols(FqName("test"), Name.identifier(name))

        assertTrue(
            name in callableNames.map { it.asString() },
            "Cross-file callable `$name` missing from callable-name index; names=$callableNames",
        )
        assertTrue(
            indexedFiles.isNotEmpty(),
            "Cross-file callable `$name` must be found in the platform declaration index, " +
                "but getTopLevelCallableFiles returned no files. " +
                "package=${declarationFile.packageFqName.asString()}, " +
                "declarations=" + declarationFile.declarations.joinToString { declaration ->
                    "${declaration::class.simpleName}(${declaration.text.take(60).replace('\n', ' ')})"
                },
        )
        assertTrue(
            name in cfirBindings,
            "Cross-file callable `$name` missing from raw CFIR top-level bindings; bindings=$cfirBindings",
        )
        assertTrue(
            symbols.isNotEmpty(),
            "Cross-file callable `$name` must be present in the CFIR symbol provider of " +
                "${declarationFile.name}; indexedFiles=${indexedFiles.map { it.name }}, " +
                "callableNames=$callableNames, cfirBindings=$cfirBindings.",
        )
    }

    /** 函数类型 typealias 作为参数类型时必须可直接调用。 */
    @Test
    fun functionTypeAliasCall(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** match 分支从 Option<typealias> 投影出的函数值必须保持可调用。 */
    @Test
    fun matchedFunctionTypeAliasCall(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 从 HashMap 查询并 match 出的 typealias 函数值必须保持可调用。 */
    @Test
    fun matchedFunctionTypeAliasFromMap(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 跨文件 typealias 函数值经 HashMap + match 投影后仍必须可调用。 */
    @Test
    fun matchedCrossFileFunctionTypeAlias(mainFile: CjFile) {
        assertNoDiagnostics(mainFile)
    }

    /** 合法 alias RHS 都是 BODY 叶子：仍执行自身阶段，但不能创建 this 或 static 类 tower。 */
    @Test
    fun typeAliasesAreBodyLeaves(mainFile: CjFile) {
        val cfirFile = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val aliases = cfirFile.declarations.filterIsInstance<CfirTypeAlias>()
        val expectedAliasNames =
            listOf("Handler", "TupleAlias", "PrimitiveAlias", "NominalAlias", "GenericTupleAlias", "GenericHandler")
        assertEquals(expectedAliasNames, aliases.map { it.name.asString() })
        for (alias in aliases) {
            assertTrue(alias.resolvePhase < CfirResolvePhase.BODY_RESOLVE, "${alias.name} 必须从未完成 BODY 的状态开始。")
        }

        val visitedAliases = mutableListOf<CfirTypeAlias>()
        val classContexts = mutableListOf<CfirClassLikeDeclaration>()
        var classContextDepth = 0
        var memberActions = 0
        val target = LLCfirWholeElementResolveTarget(CfirDesignation(emptyList(), cfirFile))
        target.visit(
            object : LLCfirResolveTargetVisitor {
                override fun performAction(element: CfirElementWithResolveState) {
                    if (element is CfirTypeAlias) {
                        visitedAliases += element
                        assertEquals(0, classContextDepth, "顶层 alias ${element.name} 的阶段动作不能处于类上下文中。")
                    }
                    if (element is CfirNamedFunction && element.name.asString() == "number") {
                        memberActions++
                        assertEquals(1, classContextDepth, "Payload 的真实成员必须在类上下文中访问。")
                    }
                }

                override fun withClassLike(
                    cfirClassLike: CfirClassDeclaration,
                    action: () -> Unit,
                ) {
                    classContexts += cfirClassLike
                    classContextDepth++
                    try {
                        action()
                    } finally {
                        classContextDepth--
                    }
                }
            },
        )
        assertEquals(aliases.map { it.symbol }, visitedAliases.map { it.symbol })
        assertEquals(listOf("Payload"), classContexts.map { it.name.asString() })
        assertEquals(1, memberActions)
        assertEquals(0, classContextDepth)

        // alias 没有类成员或父类，只通过自身阶段解析入口完成 BODY。
        val handler = aliases.single { it.name == Name.identifier("Handler") }
        handler.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
        assertEquals(CfirResolvePhase.BODY_RESOLVE, handler.resolvePhase, "Handler 自身的 BODY 阶段必须完成。")

        val tupleAlias = aliases.single { it.name == Name.identifier("TupleAlias") }
        tupleAlias.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
        assertEquals(CfirResolvePhase.BODY_RESOLVE, tupleAlias.resolvePhase, "TupleAlias 自身的 BODY 阶段必须完成。")

        val pendingAliases = aliases.filter { it !== handler && it !== tupleAlias }
        assertEquals(4, pendingAliases.size)
        for (alias in pendingAliases) {
            assertTrue(alias.resolvePhase < CfirResolvePhase.BODY_RESOLVE, "${alias.name} 应留给整文件递归 BODY 请求。")
        }

        // 通过真实 LL resolver 递归解析其余 alias，保留未预先推进时的整文件 scope 回归覆盖。
        cfirFile.lazyResolveToPhaseRecursively(CfirResolvePhase.BODY_RESOLVE)
        for (alias in aliases) {
            assertEquals(CfirResolvePhase.BODY_RESOLVE, alias.resolvePhase, "${alias.name} 的自身 BODY 阶段必须完成。")
        }
        assertNoDiagnostics(mainFile)
    }

    /** 四种名义声明保留真实成员上下文；alias 的静态/枚举成员访问仍解析其原声明。 */
    @Test
    fun nominalDeclarationsAndAliases(mainFile: CjFile) {
        val cfirFile = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val expectedNominalNames = listOf("AliasPayload", "AliasContract", "AliasValue", "AliasChoice")
        val expectedAliasNames = listOf("PayloadAlias", "ContractAlias", "ValueAlias", "ChoiceAlias")
        val nominalDeclarations = cfirFile.declarations.filterIsInstance<CfirClassDeclaration>()
        val aliases = cfirFile.declarations.filterIsInstance<CfirTypeAlias>()
        assertEquals(expectedNominalNames, nominalDeclarations.map { it.name.asString() })
        assertEquals(expectedAliasNames, aliases.map { it.name.asString() })

        val visitedClassNames = mutableListOf<String>()
        val visitedMemberNames = mutableListOf<String>()
        val visitedAliasNames = mutableListOf<String>()
        val expectedMemberNames = listOf("classNumber", "contractNumber", "valueNumber", "choiceNumber")
        var classContextDepth = 0
        LLCfirWholeElementResolveTarget(CfirDesignation(emptyList(), cfirFile)).visit(
            object : LLCfirResolveTargetVisitor {
                override fun performAction(element: CfirElementWithResolveState) {
                    if (element is CfirTypeAlias) {
                        assertEquals(0, classContextDepth, "alias ${element.name} 不能取得类成员上下文。")
                        visitedAliasNames += element.name.asString()
                    }
                    if (element is CfirNamedFunction && element.name.asString() in expectedMemberNames) {
                        assertEquals(1, classContextDepth, "真实名义声明的成员必须保留自己的类上下文。")
                        visitedMemberNames += element.name.asString()
                    }
                }

                override fun withClassLike(
                    cfirClassLike: CfirClassDeclaration,
                    action: () -> Unit,
                ) {
                    visitedClassNames += cfirClassLike.name.asString()
                    classContextDepth++
                    try {
                        action()
                    } finally {
                        classContextDepth--
                    }
                }
            },
        )
        assertEquals(expectedNominalNames, visitedClassNames)
        assertEquals(expectedMemberNames, visitedMemberNames)
        assertEquals(expectedAliasNames, visitedAliasNames)
        assertEquals(0, classContextDepth)

        cfirFile.lazyResolveToPhaseRecursively(CfirResolvePhase.BODY_RESOLVE)
        for (declaration in nominalDeclarations + aliases) {
            assertEquals(CfirResolvePhase.BODY_RESOLVE, declaration.resolvePhase)
        }
        assertNoDiagnostics(mainFile)
    }

    /** 标准库宏注解（`@Test`）名位于宏命名空间，不能被报成 NOT_A_TYPE。 */
    @Test
    fun macroAnnotationType(mainFile: CjFile) {
        val session = mainFile.getResolvableSessionForTest()
        for (name in listOf("Test", "TestCase")) {
            val macros = session.symbolProvider.getTopLevelCallableSymbols(FqName("std.unittest.testmacro"), Name.identifier(name))
            assertTrue(macros.isNotEmpty(), "标准库宏 $name 必须由实际 CJO 命名空间提供")
        }
        assertNoDiagnostics(mainFile)
    }

    /** 普通 callable 用作类型位置时必须保留 NOT_A_TYPE，不能退化为 unresolved 或空诊断。 */
    @Test
    fun functionNameAsType(mainFile: CjFile) {
        assertDiagnosticNames(mainFile, listOf(CfirErrors.NOT_A_TYPE.name))
    }

    /** 直接把顶层 binding 推到 IMPLICIT_TYPES 时，必须从 owner 投影出 resolved 类型。 */
    @Test
    fun patternBindingImplicitType(mainFile: CjFile) {
        val cfirFile = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        val patternVariable = cfirFile.declarations
            .filterIsInstance<org.cangnova.cangjie.cfir.declarations.CfirPatternVariable>()
            .single()
        val binding = (patternVariable.pattern as org.cangnova.cangjie.cfir.patterns.CfirBindingPattern)
            .bindingVariable
            ?: error("Test fixture must declare a simple binding pattern.")
        binding.lazyResolveToPhase(org.cangnova.cangjie.cfir.declarations.CfirResolvePhase.IMPLICIT_TYPES)
        val returnTypeRef = binding.returnTypeRef
        assertTrue(
            returnTypeRef is org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef,
            "Pattern binding return type must be projected from its owner, but was ${returnTypeRef::class.simpleName}.",
        )
        assertEquals(
            org.cangnova.cangjie.cfir.types.ConePrimitiveType.INT64,
            (returnTypeRef as org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef).coneType,
        )
    }

    private fun assertNoDiagnostics(mainFile: CjFile) {
        val diagnostics = collectDiagnostics(mainFile)
        assertTrue(
            diagnostics.isEmpty(),
            "Expected no diagnostics but got: " +
                diagnostics.joinToString { diagnostic ->
                    val cfirDiagnostic = diagnostic as CjDiagnostic
                    "${diagnostic.factoryName}@${diagnostic.textRanges.firstOrNull()}: " +
                        requireNotNull(CfirErrorsDefaultMessages(cfirDiagnostic))
                            .render(cfirDiagnostic)
                },
        )
    }

    private fun assertDiagnosticNames(mainFile: CjFile, expected: List<String>) {
        val diagnostics = collectDiagnostics(mainFile)
        val file = mainFile.getOrBuildCfirFile(mainFile.getResolutionFacadeForTest())
        assertEquals(expected.sorted(), diagnostics.map { it.factoryName }.sorted(),
            "diagnostic file path=${file.sourceFile?.path}, PSI file=${file.source}, origin=${mainFile.virtualFile?.path}")
    }

    /**
     * 收集诊断，并断言没有元素级异常被隔离。
     *
     * 仅断言 diagnostics 为空无法区分“根因修复”和“异常被 warn 吞掉”；这里把
     * DiagnosticCollectionFailures 也纳入断言，使异常类用例可以独立失败。
     */
    private fun collectDiagnostics(mainFile: CjFile): List<org.cangnova.cangjie.cfir.diagnostics.CjPsiDiagnostic> {
        DiagnosticCollectionFailures.clear()
        var failures: List<Throwable> = emptyList()
        val diagnostics = try {
            mainFile.collectDiagnosticsForFile(
                mainFile.getResolutionFacadeForTest(),
                DiagnosticCheckerFilter.ONLY_DEFAULT_CHECKERS,
            ).toList()
        } finally {
            failures = DiagnosticCollectionFailures.drain()
        }
        assertTrue(
            failures.isEmpty(),
            "Diagnostic collection isolated ${failures.size} exception(s):\n" +
                failures.joinToString("\n") { failure -> failure.stackTraceToString() },
        )
        return diagnostics
    }
}
