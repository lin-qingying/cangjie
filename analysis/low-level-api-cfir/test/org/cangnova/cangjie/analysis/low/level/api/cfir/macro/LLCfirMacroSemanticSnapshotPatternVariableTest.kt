package org.cangnova.cangjie.analysis.low.level.api.cfir.macro

import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.builder.buildPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildPatternVariable
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.patterns.builder.buildBindingPattern
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroExpansionRegistry
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.types.builder.buildImplicitTypeRef
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.IdentityHashMap

/**
 * 回归锁：验证 [LLCfirMacroSemanticSnapshot] 在索引顶层 `CfirPatternVariable` 时，
 * 只向包级 callable 名称表与符号表暴露内层具名 [CfirPatternBindingVariable]，
 * 绝不把占位名 `<pattern-variable>` 或外层 `CfirPatternVariableSymbol` 泄漏到包级作用域
 * （否则遍历包作用域或生成 UnresolvedReference 重命名修复时会触发 `Unsupported variable public symbol mapping`）。
 */
class LLCfirMacroSemanticSnapshotPatternVariableTest :
    CjParsingTestCase(
        dataPath = "",
        fileExt = "cj",
        fileType = CangJieFileType.INSTANCE,
        CangJieParserDefinition(),
    ) {
    @BeforeEach
    fun setUpFixture() = setUp()

    @AfterEach
    fun tearDownFixture() = tearDown()

    @Test
    fun topLevelPatternVariableExposesOnlyBindingNamesAndNeverContainerPlaceholder() {
        val pkg = FqName("demo.macro")
        val placeholderName = Name.special("<pattern-variable>")
        val bindingName = Name.identifier("DB_TIMEOUT")
        val sourcePsi = createPsiFile("sample", "package demo.macro\nconst DB_TIMEOUT = 30\n") as CjFile
        val moduleData = StubModuleData()

        val sourceElement = sourcePsi.toCjPsiSourceElement()
        val binding =
            buildPatternBindingVariable {
                source = sourceElement
                this.moduleData = moduleData
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                status = CfirDeclarationStatusImpl()
                isVar = false
                symbol = CfirPatternBindingSymbol(CallableId(pkg, bindingName))
                returnTypeRef = buildImplicitTypeRef()
                name = bindingName
            }
        val patternVariable =
            buildPatternVariable {
                source = sourceElement
                this.moduleData = moduleData
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                isLocal = false
                status = CfirDeclarationStatusImpl()
                returnTypeRef = buildImplicitTypeRef()
                symbol = CfirPatternVariableSymbol(CallableId(pkg, placeholderName))
                pattern =
                    buildBindingPattern {
                        source = sourceElement
                        name = bindingName
                        bindingVariable = binding
                    }
                isVar = false
            }
        val cfirFile =
            buildFile {
                source = sourceElement
                this.moduleData = moduleData
                resolvePhase = CfirResolvePhase.RAW_CFIR
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                packageDirective = buildPackageDirective { packageFqName = pkg }
                name = "sample.cj"
                symbol = CfirFileSymbol()
                declarations += patternVariable
            }

        val snapshot =
            LLCfirMacroSemanticSnapshot(
                sourceFiles = listOf(sourcePsi),
                files = listOf(cfirFile),
                registry = MacroExpansionRegistry(),
                constructionInputs =
                    LLCfirMacroSemanticSnapshotConstructionInputs(
                        declarationsByFile = IdentityHashMap(),
                        fileByElement = IdentityHashMap(),
                        declarationPsiByCfir = IdentityHashMap(),
                        compilationFiles = IdentityHashMap(),
                        grammarCorrespondences = IdentityHashMap(),
                        reparsedPsiFiles = IdentityHashMap(),
                        reparsedPsiOwners = IdentityHashMap(),
                        canonicalPsiByReparsedPsi = IdentityHashMap(),
                        macroGeneratedDeclarations = setOf(patternVariable),
                        declarationReplacementSources = emptyList(),
                        expressionReplacementSources = emptyList(),
                    ),
            )

        assertEquals(setOf(bindingName), snapshot.callableNames(pkg))
        assertEquals(setOf(bindingName), snapshot.macroGeneratedCallableNames(pkg))
        assertFalse(placeholderName in snapshot.callableNames(pkg))
        assertFalse(placeholderName in snapshot.macroGeneratedCallableNames(pkg))
        assertTrue(snapshot.callables(CallableId(pkg, placeholderName)).isEmpty())

        val resolved = snapshot.callables(CallableId(pkg, bindingName))
        assertEquals(1, resolved.size)
        assertSame(binding, resolved.single())
    }

    private class StubModuleData : CfirModuleData() {
        override val name: Name = Name.identifier("macro-snapshot-pattern-test")
        override val dependencies: List<CfirModuleData> = emptyList()
        override val refinementDependencies: List<CfirModuleData> = emptyList()
        override val allRefinementDependencies: List<CfirModuleData> = emptyList()
        override val targetPlatform = CangJiePlatforms.defaultCangJiePlatform
        override val platform: CfirPlatform = CfirPlatform.DEFAULT
        override val isCommon: Boolean = false
        override val stableModuleName: String = "macro-snapshot-pattern-test"
        override val session: CfirSession = object : CfirSession(Kind.Source) {}

        init {
            bindSession(session)
        }
    }
}
