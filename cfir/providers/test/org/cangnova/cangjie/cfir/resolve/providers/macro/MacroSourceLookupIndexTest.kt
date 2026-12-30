package org.cangnova.cangjie.cfir.resolve.providers.macro

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.impl.CoreProgressManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiFileFactory
import org.cangnova.cangjie.CangJieCoreEnvironment
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.parsing.CangJieLightParser
import org.cangnova.cangjie.parsing.CjExprKind
import org.cangnova.cangjie.parsing.CjMacroFragmentParent
import org.cangnova.cangjie.parsing.MacroParsingFacts
import org.cangnova.cangjie.parsing.MacroParsingScope
import org.cangnova.cangjie.parsing.ParsedCangJieLightFile
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.util.concurrent.atomic.AtomicInteger

/** 真实 parser/PSI 树上的 Registry 来源查询；不构造索引替身或绕过注册协议。 */
class MacroSourceLookupIndexTest {
    @Test
    fun generatedRangesChooseTheSmallestSameTreeOriginAndRejectAnotherTree() =
        withSources { fixture ->
            val registry = fixture.registry()
            registry.registerGeneratedSource(fixture.generated.source(0, fixture.generatedText.length), 1L)
            registry.registerGeneratedSource(fixture.generatedLiteral(), 2L)
            val query = fixture.generated.source(fixture.literalStart + 1, fixture.literalStart + 2)
            assertSame(fixture.second, registry.originSourceForGeneratedSource(query))
            val unrelated = fixture.light(fixture.generatedText)
            assertNull(
                registry.originSourceForGeneratedSource(unrelated.source(query.startOffset, query.endOffset)),
                "相同偏移不能给另一棵真实 parser 树授予来源",
            )
            assertSame(fixture.first, registry.originSourceForGeneratedSource(fixture.generated.source(0, 1)))
        }

    @Test
    fun equalSmallestRangesRetainAllOriginsAndExactMultipleSurfaceIdentityIsAmbiguous() =
        withSources { fixture ->
            val registry = fixture.registry()
            val first = fixture.generatedLiteral()
            val second = fixture.generatedLiteral()
            registry.registerGeneratedSource(first, 1L)
            registry.registerGeneratedSource(second, 2L)
            assertSame(fixture.first, registry.originSourceForGeneratedSource(first), "精确 source 身份仍只属于自身 producer")
            assertNull(
                registry.originSourceForGeneratedSource(fixture.generated.source(fixture.literalStart + 1, fixture.literalStart + 2)),
                "同树等宽来源不能选择其中一个 surface",
            )
            registry.registerGeneratedSource(first, 2L)
            assertNull(registry.originSourceForGeneratedSource(first), "同一个精确 source 的多 producer 必须保留歧义")
        }

    @Test
    fun unanchoredOffsetsUseTheGlobalDomainIncludingRegisteredOffsets() =
        withSources { fixture ->
            val registry = fixture.registry()
            registry.registerGeneratedSource(fixture.generatedLiteral(), 1L)
            val start = fixture.literalStart + 1
            assertSame(fixture.first, registry.originSourceForGeneratedSource(CjOffsetsOnlySourceElement(start, start + 1)))
            val registeredOffset = CjOffsetsOnlySourceElement(fixture.literalStart, fixture.literalEnd)
            registry.registerGeneratedSource(registeredOffset, 2L)
            assertSame(fixture.second, registry.originSourceForGeneratedSource(registeredOffset))
            assertNull(
                registry.originSourceForGeneratedSource(CjOffsetsOnlySourceElement(start, start + 1)),
                "全局域必须包含已注册 offsets-only 的同宽 producer",
            )
            assertSame(
                fixture.first,
                registry.originSourceForGeneratedSource(fixture.generated.source(start, start + 1)),
                "有树身份的查询只消费本树范围，不混入 offsets-only 全局列",
            )
            val unrelated = fixture.light(fixture.generatedText).source(start, start + 1)
            assertNull(registry.originSourceForGeneratedSource(unrelated))
            assertNull(registry.originSourceForGeneratedSource(CjOffsetsOnlySourceElement(start, start + 1, sourceAnchor = unrelated)))
        }

    @Test
    fun exactOffsetParserRecordsSurviveOwnsAndANewMapReplacesTheCachedOldBinding() =
        withSources { fixture ->
            val registry = fixture.registry()
            val source = fixture.generatedLiteral()
            val oldMap = fixture.map(fixture.first)
            fixture.registerParser(registry, source, 1L, oldMap)
            val query = CjOffsetsOnlySourceElement(fixture.literalStart + 1, fixture.literalStart + 2, sourceAnchor = source)
            assertFalse(oldMap.bindToFragmentTree(source).owns(query), "offset source 自身不属于 parser owns 的两种树类型")
            fixture.assertRange(fixture.first, registry.originSourceForGeneratedSource(query))
            fixture.assertRange(
                fixture.first,
                registry.originSourceForGeneratedSource(fixture.generated.source(query.startOffset, query.endOffset)),
            )

            val newMap = fixture.map(fixture.second)
            fixture.registerParser(registry, source, 1L, newMap)
            fixture.assertRange(fixture.second, registry.originSourceForGeneratedSource(query))
            val current = registry.originSourceForGeneratedSource(fixture.generated.source(query.startOffset, query.endOffset))
            fixture.assertRange(fixture.second, current)
            assertNotEquals(fixture.first.startOffset, current!!.startOffset, "下一次来源查询不得保留被覆盖的旧 map 位置")
        }

    @Test
    fun twoDifferentMapsInTheSameParserTreeRemainAmbiguousOutsideExactRecords() =
        withSources { fixture ->
            val registry = fixture.registry()
            val first = fixture.generatedLiteral()
            val second = fixture.generatedLiteral()
            fixture.registerParser(registry, first, 1L, fixture.map(fixture.first))
            fixture.registerParser(registry, second, 1L, fixture.map(fixture.second))
            fixture.assertRange(fixture.first, registry.originSourceForGeneratedSource(first))
            fixture.assertRange(fixture.second, registry.originSourceForGeneratedSource(second))
            assertNull(
                registry.originSourceForGeneratedSource(fixture.generated.source(fixture.literalStart + 1, fixture.literalStart + 2)),
                "不同 mappingIdentity 不能因 source tree/surface 相同而被合并",
            )
        }

    @Test
    fun generatedPsiWrappedLightTreeIsAllowedWhileParserOwnsStaysStrict() =
        withSources { fixture ->
            val psi =
                PsiFileFactory
                    .getInstance(
                        fixture.project,
                    ).createFileFromText("Generated.cj", CangJieFileType.INSTANCE, fixture.generatedText) as CjFile
            val element = requireNotNull(psi.findElementAt(fixture.literalStart))
            val source = element.toCjPsiSourceElement()
            val wrapped = CjLightSourceElement(source.lighterASTNode, source.startOffset, source.endOffset, source.treeStructure)
            val registry = fixture.registry()
            registry.registerGeneratedSource(source, 1L)
            val map = fixture.map(fixture.second)
            fixture.registerParser(registry, source, 1L, map)
            assertFalse(map.bindToFragmentTree(source).owns(wrapped), "parser owns 不能把 Light source 当作 PSI source")
            fixture.assertRange(fixture.second, registry.originSourceForGeneratedSource(element.toCjPsiSourceElement()))
            assertSame(
                fixture.first,
                registry.originSourceForGeneratedSource(wrapped),
                "生成范围允许 PSI 包装 LightTree，parser 无候选时仍回到该 producer 的原调用",
            )
        }

    /** 索引构建中合作取消不能发表部分范围树；重试必须返回所有实际注册的 producer。 */
    @Test
    fun cancelledIndexBuildDoesNotPublishAPartialLookupAndARealRetryKeepsEveryRange() =
        withSources { fixture ->
            val registry = fixture.registry()
            registry.registerGeneratedSource(fixture.generatedLiteral(), 1L)
            assertSame(fixture.first, registry.originSourceForGeneratedSource(fixture.generatedLiteral()))
            val text = (0 until 64).joinToString("\n") { "func f$it(): Int64 { return $it }" }
            val tree = fixture.light(text)
            val ranges =
                (0 until 64).map { index ->
                    val start = text.indexOf("return $index }") + "return ".length
                    start to start + index.toString().length
                }
            ranges.forEachIndexed { index, (start, end) ->
                registry.registerGeneratedSource(
                    tree.source(start, end),
                    if (index % 2 ==
                        0
                    ) {
                        1L
                    } else {
                        2L
                    },
                )
            }
            val checks = AtomicInteger()
            var firstCancellationCheck = 0
            var cancelledInsideIndex = false
            val delegate = EmptyProgressIndicator()
            val indicator: ProgressIndicator =
                object : ProgressIndicator by delegate {
                    override fun checkCanceled() {
                        if (checks.incrementAndGet() == 8) {
                            firstCancellationCheck = checks.get()
                            cancelledInsideIndex =
                                Thread.currentThread().stackTrace.any {
                                    it.className.startsWith(MacroSourceLookupIndex::class.java.name)
                                }
                            delegate.cancel()
                        }
                        delegate.checkCanceled()
                    }
                }
            val manager = assertInstanceOf(CoreProgressManager::class.java, ProgressManager.getInstance())
            try {
                assertThrows(ProcessCanceledException::class.java) {
                    // 官方 test hook 只启用每次 PM 检查；取消仍由标准 Empty.cancel/checkCanceled 执行。
                    CoreProgressManager.__testWhileAlwaysCheckingCanceled(
                        Runnable {
                            manager.updateShouldCheckCanceled()
                            manager.runProcess(
                                Runnable {
                                    val (start, end) = ranges.last()
                                    registry.originSourceForGeneratedSource(tree.source(start, end))
                                },
                                indicator,
                            )
                        },
                    )
                }
            } finally {
                manager.updateShouldCheckCanceled()
            }
            assertEquals(8, firstCancellationCheck)
            assertTrue(cancelledInsideIndex, "必须在当前完整索引构建中取消，不能在进入 Registry 之前取消")
            assertTrue(checks.get() >= firstCancellationCheck, "平台收尾可能再次检查，不能覆盖首次取消的证据")
            assertTrue(delegate.isCanceled)
            ranges.forEachIndexed { index, (start, end) ->
                assertSame(
                    if (index % 2 == 0) fixture.first else fixture.second,
                    registry.originSourceForGeneratedSource(tree.source(start, end)),
                    "取消后重试缺少实际范围 $index",
                )
            }
            assertSame(fixture.first, registry.originSourceForGeneratedSource(fixture.generatedLiteral()), "原已完成树的范围也必须保留")
        }

    private class Sources(
        val project: Project,
    ) {
        private val originalText = "package original\nfunc use(): Unit { @First(11111); @Second(22222) }\n"
        val generatedText = "func generated(): Int64 { return 12345 }\n"
        private val original = light(originalText)
        val generated = light(generatedText)
        val literalStart = generatedText.indexOf("12345")
        val literalEnd = literalStart + 5
        val first = original.source(originalText.indexOf("@First"), originalText.indexOf("@First") + "@First(11111)".length)
        val second = original.source(originalText.indexOf("@Second"), originalText.indexOf("@Second") + "@Second(22222)".length)

        fun light(text: String): ParsedCangJieLightFile = CangJieLightParser.parse(CangJieLightParser.createBuilder(text))

        fun generatedLiteral(): CjLightSourceElement = generated.source(literalStart, literalEnd)

        fun registry(): MacroExpansionRegistry =
            MacroExpansionRegistry().also { registry ->
                registry.registerOriginSurface(surface(1L, first))
                registry.registerOriginSurface(surface(2L, second))
            }

        fun map(origin: CjSourceElement): MacroParserDiagnosticSourceMap {
            val range = MacroSurfaceSourceRange(origin, origin.startOffset, origin.endOffset)
            return MacroParserDiagnosticSourceMap.fromTokens(
                listOf(MacroSurfaceToken(generatedText, 0, generatedText.length, "GENERATED", range, false)),
                range,
                0,
                generatedText.length,
            )
        }

        fun registerParser(
            registry: MacroExpansionRegistry,
            source: CjSourceElement,
            surface: Long,
            map: MacroParserDiagnosticSourceMap,
        ) {
            registry.registerGeneratedCfirElement(
                buildLiteralExpression {
                    this.source = source
                    coneTypeOrNull = ConePrimitiveType.INT64
                    kind = CfirLiteralKind.INT
                    value = BigInteger.valueOf(12345L)
                },
                surface,
                fragmentSourceMap = map,
                fallbackToSurfaceOnUnmappedSource = false,
            )
        }

        fun assertRange(
            expected: CjSourceElement,
            actual: CjSourceElement?,
        ) {
            assertNotNull(actual)
            assertEquals(expected.startOffset, actual!!.startOffset)
            assertEquals(expected.endOffset, actual.endOffset)
            assertSame(expected.treeStructure, actual.treeStructure)
        }

        private fun surface(
            id: Long,
            source: CjSourceElement,
        ): MacroSurfaceExpr =
            MacroSurfaceExpr(
                surfaceId = id,
                qualifiedName = FqName("original.Macro$id"),
                isQualifiedName = true,
                kind = MacroSurface.Kind.PLAIN,
                parsingFacts = MacroParsingFacts(MacroParsingScope.Expression(CjExprKind.UNKNOWN_EXPR), CjMacroFragmentParent.OTHER, null),
                hasParenthesis = true,
                attrTokens = emptyList(),
                hasAttr = false,
                inputTokens = emptyList(),
                sourceRange = MacroSurfaceSourceRange(source, source.startOffset, source.endOffset),
                scopeContext =
                    MacroSurfaceScopeContext(
                        FqName("original"),
                        BuiltInAnnotationRegistry.sourceModuleName(FqName("original")),
                        null,
                        Name.identifier("use"),
                    ),
                modifiers = emptyList(),
                carriedAnnotations = emptyList(),
                capturedRawSyntax = null,
                containerContext =
                    MacroSurfaceContainerContext(
                        MacroSurfaceContainerContext.OuterDeclarationKind.FUNCTION_BODY,
                        false,
                        false,
                        true,
                    ),
                replaceHandle = CfirReplaceHandle(id, topLevelMacroOwnerSnapshot(FqName("original"))),
            )
    }

    private companion object {
        fun ParsedCangJieLightFile.source(
            start: Int,
            end: Int,
        ): CjLightSourceElement = CjLightSourceElement(tree.root, start, end, tree)
    }

    /** 沿用真实 core parser 的项目生命周期，来源树来自正式语法入口而不是 Proxy node。 */
    private fun withSources(action: (Sources) -> Unit) {
        val disposable = Disposer.newDisposable("MacroSourceLookupIndexTest")
        val environment = CangJieCoreEnvironment.createForTests(disposable)
        try {
            ReadAction.run<RuntimeException> { action(Sources(environment.project)) }
        } finally {
            environment.applicationEnvironment.application.runWriteAction { Disposer.dispose(disposable) }
        }
    }
}
