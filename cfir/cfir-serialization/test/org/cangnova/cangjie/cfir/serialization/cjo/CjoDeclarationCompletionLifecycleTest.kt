@file:OptIn(ExperimentalUnsignedTypes::class, org.cangnova.cangjie.cfir.CfirImplementationDetail::class)

package org.cangnova.cangjie.cfir.serialization.cjo

import PackageFormat.AnnoKind
import PackageFormat.DeclKind
import PackageFormat.ExprKind
import PackageFormat.FuncInfo
import PackageFormat.LitConstKind
import PackageFormat.Package
import PackageFormat.ParamInfo
import PackageFormat.TypeKind
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.annotationInfo
import org.cangnova.cangjie.cfir.declarations.builder.buildClassCopy
import org.cangnova.cangjie.cfir.declarations.builder.buildConstructorCopy
import org.cangnova.cangjie.cfir.declarations.builder.buildInterfaceCopy
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameterCopy
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameterCopy
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.exportFacts
import org.cangnova.cangjie.cfir.declarations.hasInitialDefaultValue
import org.cangnova.cangjie.cfir.declarations.initializationDependencies
import org.cangnova.cangjie.cfir.declarations.ownedGraphAnnotationsUnselected
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationArgumentStatus
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildAnnotationCallCopy
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpressionCopy
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.providers.CfirDeclarationExportAnalysis
import org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysis
import org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputPreparation
import org.cangnova.cangjie.cfir.resolve.providers.CfirLibrarySessionProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeclDeserializer
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeserializationContext
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirSourceGraphLoader
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirTypeDeserializer
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoDeclarationMaterialization
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoDeserializationMode
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoMetadataBinding
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoSourceContentRoot
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoSourceOwnershipPlan
import org.cangnova.cangjie.cfir.serialization.provider.CfirDeserializedSymbolProvider
import org.cangnova.cangjie.cfir.serialization.provider.CjoPackageContextProvider
import org.cangnova.cangjie.cfir.session.CfirLanguageSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.source.CfirImportedDeclarationHeaderSource
import org.cangnova.cangjie.cfir.source.CfirSourceGraph
import org.cangnova.cangjie.cfir.source.CfirSourceGraphProvenance
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.metadata.Attribute
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.resolve.calls.mpp.CjmpInitializationDependencies
import org.cangnova.cangjie.test.bindCjoFixture
import org.cangnova.cangjie.test.cjoFixtureModuleDataProvider
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * 声明/类型登记之后的 annotation、default 和依赖产品必须在首次根请求内共同完成。
 *
 * 固定证据：Kotlin 3c7a5041f238102285764d370665f56f587f9dc4
 * IrDeclarationDeserializer.kt:241–262 先构造声明，后读取 annotations；
 * Native 14276740ffec1262b81b6b5236b1d840af270b37 的 ASTLoaderImpl.h:146–159
 * 登记真实 d/e，ASTLoader.cpp:573–588 建立 TP/outerDecl，ReferenceLoader.cpp:306–330、
 * 508–534 恢复类型上界、依赖和 annotation 引用；ExprLoader.cpp:141–153 恢复合法 literal。
 *
 * 复用 CjoTypeGraphDeserializationTest 的 library session、CjoUnifiedSourceEncoderTest 的
 * constructor FullId/Block 和 CfirInitializationDependencySerializationTest 的 common 依赖格式。
 * 下列是有界 schema seeds，不是 Native 生产 std.core 或完整 SOURCE33 reader 通过的证据。
 * String 保留真实 std.core.String 身份；Marker/Relation 仅提供合法的接口及泛型引用图。
 * 所有函数保存完整 FuncTy 和真实 Block，公开声明查询按自身合同不读取 named F 正文。
 */
class CjoDeclarationCompletionLifecycleTest {
    /** 空批量没有语义根，不建立新的工作图、公开容器或完成凭据。 */
    @Test
    fun emptyDeclarationBatchPreservesTheOriginalPublishedPackage(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val original = RootSnapshot(context)
        val originalMetadata = context.sourceMetadataSnapshots
        val originalContent = context.publishedContentSource.snapshot()
        val declarationKeys = context.declCache.keys.toSet()
        val typeKeys = context.typeCache.keys.toSet()
        assertTrue(context.createDeclDeserializer().deserializeDecls(emptyList()).isEmpty())
        original.assertUnchanged()
        assertSame(originalMetadata, context.sourceMetadataSnapshots)
        assertSame(originalContent, context.publishedContentSource.snapshot())
        assertEquals(declarationKeys, context.declCache.keys)
        assertEquals(typeKeys, context.typeCache.keys)
    }

    /** 多个真实 d 根共用工作表；公开 getter 在 WORK 中始终观察原快照，完成收据可复用。 */
    @Test
    fun ordinaryBatchReusesOneWorkspaceAndPublishesItsCompleteRootsTogether(
        @TempDir root: Path,
    ) {
        val fixture = fixture(root, Message.DEFAULT_STRING)
        val context = fixture.context
        val original = RootSnapshot(context)
        val oldContent = context.publishedContentSource.snapshot()
        val indices = listOf(TAG, STRING, MARKED, TAG_INIT, STAMP, RELATION, TAG)
        lateinit var declarations: List<CfirDeclaration>
        lateinit var constructor: CfirConstructor
        lateinit var initializer: CfirExpression
        lateinit var header: org.cangnova.cangjie.cfir.source.CfirSourceImportedFunctionHeader
        lateinit var selected: org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeserializedSourceGraph
        val selectedRoots = listOf(CjoSourceContentRoot.DeclarationHeader((TAG + 1).toUInt()))

        context.materialization.read {
            declarations = context.createDeclDeserializer().deserializeDecls(indices)
            val workspace = context.declarations
            val workspaceBodies = context.bodyState
            original.assertUnchanged()
            assertSame(oldContent, context.publishedContentSource.snapshot())
            declarations.forEach { assertTrue(context.isCompletedDeclaration(it), "只有完成根可取得声明收据。") }
            assertSame(declarations.first(), declarations.last(), "重复 d 索引返回相同声明对象。")
            constructor = assertIs<CfirConstructor>(declarations[3])
            val field = assertIs<CfirFieldVariable>(declarations[4])
            initializer = assertNotNull(context.completedInitializer(field))
            assertNull(oldContent.initializer(field), "完成收据不允许 WORK 提前公开 initializer。")

            val functionBody =
                assertNotNull(
                    assertIs<FuncInfo>(assertNotNull(context.pkg.allDecls(TAG_INIT)).info(FuncInfo())).funcBody,
                )
            val sourceLoader = CfirSourceGraphLoader(context)
            header = sourceLoader.header(constructor, functionBody)
            assertSame(header, context.completedSourceHeader(constructor))
            selected = sourceLoader.content(selectedRoots)
            assertSame(selected, context.selectedSourceGraph(selectedRoots))
            assertSame(workspace, context.declarations, "不同根和 SOURCE 请求不能再次 fork 本包声明表。")
            assertSame(workspaceBodies, context.bodyState, "不同根和 SOURCE 请求共用本包工作内容图。")

            for ((index, declaration) in indices.zip(declarations)) {
                assertSame(declaration, context.createDeclDeserializer().deserializeDecl(index))
                assertSame(workspace, context.declarations)
                assertSame(workspaceBodies, context.bodyState)
            }
            assertSame(initializer, context.completedInitializer(field))
            assertSame(header, context.completedSourceHeader(constructor))
            assertSame(selected, context.selectedSourceGraph(selectedRoots))
            original.assertUnchanged()
            assertSame(oldContent, context.publishedContentSource.snapshot())
        }

        for ((index, declaration) in indices.zip(declarations)) {
            assertSame(declaration, context.declCache[index])
            assertDeclarationIdentity(context, index, declaration)
            assertTrue(context.isCompletedDeclaration(declaration))
        }
        val field = assertIs<CfirFieldVariable>(declarations[4])
        assertSame(initializer, field.initializer)
        assertSame(initializer, context.publishedContentSource.snapshot().initializer(field))
        assertSame(header, context.completedSourceHeader(constructor))
        val completedSelection = assertNotNull(context.selectedSourceGraph(selectedRoots))
        val owner = assertIs<CjoSourceGraphPublicationOwner>(context.publishedContentSource)
        assertSame(
            completedSelection.graph,
            owner.completedSnapshotOf(selected.graph).finalPublishedGraph(selected.graph),
            "原根收据必须映射到最终规范化后的同一个已发布图。",
        )
        assertAnnotation(context, assertIs<CfirClass>(declarations[2]), Message.DEFAULT_STRING)
        assertStringHeaders(fixture)
    }

    /** 原始已选 metadata 根唯一登记，同包 completeWork 在后置 owning 发现后共同重验并原子发布。 */
    @Test
    fun registeredMetadataRootsShareCompletionAndSurviveLaterOwningDiscovery(
        @TempDir root: Path,
    ) {
        for (failPublication in listOf(false, true)) {
            val context = fixture(root.resolve(failPublication.toString()), Message.DEFAULT_STRING, withLateNamedBody = true).context
            val original = RootSnapshot(context)
            val originalContent = context.publishedContentSource.snapshot()
            val indices = listOf(TAG, RELATION)
            val roots = indices.map { CjoSourceContentRoot.DeclarationHeader((it + 1).toUInt()) }
            val publicationFailure = IllegalStateException("shared batch late publication failure")
            lateinit var tag: CfirClass
            lateinit var relation: CfirInterface
            lateinit var stringType: ConeStructType
            var publicationReached = false
            var rollbackReached = false

            val readBatch = {
                context.materialization.read {
                    context.materialization.completeMetadataRoot(context, roots.first())
                    assertEquals(
                        setOf(roots.first()),
                        assertIs<Set<*>>(reflectedMap(context.materialization, "metadataCompletions")[context]),
                    )
                    context.materialization.completeMetadataRoots(context, roots)
                    context.materialization.completeMetadataRoot(context, roots.last())
                    val registeredRoots = assertIs<Set<*>>(reflectedMap(context.materialization, "metadataCompletions")[context])
                    assertEquals(roots.toSet(), registeredRoots, "single/batch/重复 single 只能登记实际两个原始请求根")
                    assertEquals(2, registeredRoots.size)
                    val selection = CjoSourceOwnershipPlan.request(context.sourceHeaderRegistry, roots)
                    context.materialize {
                        context.registerSourceSelection(selection)
                        context.withSourceSelection(selection) {
                            CfirSourceGraphLoader(context).prepareMetadataHeaders(selection)
                        }
                    }
                    context.rememberCompletedBatchMetadataDemands(roots, selection)
                    tag = assertIs<CfirClass>(context.declarations[TAG])
                    relation = assertIs<CfirInterface>(context.declarations[RELATION])
                    val declarations = context.declarations
                    val bodies = context.bodyState
                    original.assertUnchanged()
                    assertSame(originalContent, context.publishedContentSource.snapshot())
                    assertSame(tag, context.preparedMetadataDeclaration(roots.first().declaration))
                    assertSame(relation, context.preparedMetadataDeclaration(roots.last().declaration))

                    assertEquals(
                        roots.toSet(),
                        assertIs<Set<*>>(reflectedMap(context.materialization, "metadataCompletions")[context]),
                        "完成已选 metadata 不能登记额外声明、函数正文或局部内容根",
                    )

                    // 类型绑定增长不是目录增长；未选具名 F.body 中真实 local d 的 owning 发现才增加目录。
                    val batchGeneration = context.metadataGeneration
                    val batchRegistry = context.sourceHeaderRegistry
                    val laterFunctionIndex =
                        (0 until context.pkg.allDeclsLength).single {
                            context.pkg.allDecls(it)?.identifier ==
                                "laterFunction"
                        }
                    val localIndex = (0 until context.pkg.allDeclsLength).single { context.pkg.allDecls(it)?.identifier == "laterLocal" }
                    val functionReference = (laterFunctionIndex + 1).toUInt()
                    val localReference = (localIndex + 1).toUInt()
                    val functionBody =
                        assertNotNull(assertIs<FuncInfo>(assertNotNull(context.pkg.allDecls(laterFunctionIndex)).info(FuncInfo())).funcBody)
                    assertFalse(localReference in batchRegistry.declarations, "未选具名正文中的局部声明尚未取得 owning 目录身份")
                    assertFalse(functionBody.body in batchRegistry.expressionContexts, "未选具名正文的 Block 尚未登记表达式上下文")
                    val additionalContent =
                        CjoSourceOwnershipPlan.discover(
                            batchRegistry,
                            listOf(CjoSourceContentRoot.FunctionBody(batchRegistry.functionByDeclaration.getValue(functionReference))),
                        )
                    assertNotSame(batchRegistry, additionalContent)
                    assertTrue(localReference in additionalContent.declarations, "实际正文拥有槽必须发现其 local d")
                    assertTrue(functionBody.body in additionalContent.expressionContexts)
                    context.materialize { context.registerDiscoveredHeaders(additionalContent) }
                    assertEquals(
                        roots.toSet(),
                        assertIs<Set<*>>(reflectedMap(context.materialization, "metadataCompletions")[context]),
                        "owning 目录发现不能把未选择的 FunctionBody 或 local d 登记为 metadata 请求根",
                    )
                    stringType = assertIs<ConeStructType>(CfirTypeDeserializer(context).deserializeType(6))
                    assertEquals(
                        roots.toSet() + CjoSourceContentRoot.TypeMetadata(7u),
                        assertIs<Set<*>>(reflectedMap(context.materialization, "metadataCompletions")[context]),
                        "后置实际 TypeMetadata 请求只添加其本身，不扩大原批请求权限",
                    )
                    assertTrue(context.metadataGeneration > batchGeneration, "必须由真实后置 metadata 请求增长目录，不能手改代次")
                    roots.forEach { metadataRoot ->
                        assertNull(context.materialization.completedMetadataWork(context, metadataRoot), "目录增长后旧批根不能提前取得新代凭据")
                    }
                    assertSame(declarations, context.declarations)
                    assertSame(bodies, context.bodyState)
                    assertSame(tag, context.declarations[TAG])
                    assertSame(relation, context.declarations[RELATION])
                    assertNull(context.declarations[laterFunctionIndex], "目录发现不授予未请求的具名函数 CFIR 完成身份")
                    assertNull(context.declarations[localIndex], "目录发现不授予未请求的局部声明或 initializer 内容")
                    original.assertUnchanged()

                    // 已登记根由 read 的真实 completeWork/freeze/publish 流程共同完成，不注入完成动作。
                    context.materialization.onMetadataPublication(
                        publish = {
                            publicationReached = true
                            assertSame(tag, context.declCache[TAG])
                            assertSame(relation, context.declCache[RELATION])
                            assertTrue(context.isCompletedDeclaration(tag))
                            assertTrue(context.isCompletedDeclaration(relation))
                            assertSame(stringType, context.typeCache[6], "后置实际 TypeMetadata 根与原声明根必须共同发布")
                            if (failPublication) throw publicationFailure
                        },
                        rollback = { rollbackReached = true },
                    )
                }
            }
            if (failPublication) {
                assertSame(publicationFailure, assertFailsWith<IllegalStateException> { readBatch() })
                assertTrue(publicationReached, "失败必须发生在共享工作真正完成之后的末 publication")
                assertTrue(rollbackReached)
                original.assertUnchanged()
                assertSame(originalContent, context.publishedContentSource.snapshot())
                roots.forEach { assertNull(context.completedMetadataDeclaration(it.declaration)) }
                assertNull(context.completedMetadataType(7u))
                assertFalse(context.isCompletedDeclaration(tag))
                assertFalse(context.isCompletedDeclaration(relation))
                assertMetadataWorkCleared(context.materialization)
                val retried = context.createDeclDeserializer().deserializeDecls(indices)
                assertNotSame(tag, retried.first())
                assertNotSame(relation, retried.last())
                retried.forEach { assertTrue(context.isCompletedDeclaration(it)) }
            } else {
                readBatch()
                assertTrue(publicationReached)
                assertFalse(rollbackReached)
                assertSame(tag, context.completedMetadataDeclaration(roots.first().declaration))
                assertSame(relation, context.completedMetadataDeclaration(roots.last().declaration))
                assertSame(stringType, context.completedMetadataType(7u))
                assertDeclarationIdentity(context, TAG, tag)
                assertDeclarationIdentity(context, RELATION, relation)
                assertMetadataContentUnselected(context, tag)
                assertSame(
                    org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                    context.publishedContentSource.snapshot().annotations(relation),
                )
            }
            assertMetadataWorkCleared(context.materialization)
        }
    }

    /** 批量入口保留原 d 次序和重复项，并与独立普通入口完成相同的根和外部引用身份。 */
    @Test
    fun batchAndIndividualDeclarationReadsPreserveTheSameWireOrderAndCompletedContent(
        @TempDir root: Path,
    ) {
        val indices = listOf(MARKED, TAG, STRING, RELATION, TAG_INIT, MESSAGE, RANK, STAMP, MARKED)
        val batchFixture = fixture(root.resolve("batch"), Message.DEFAULT_STRING)
        val individualFixture = fixture(root.resolve("individual"), Message.DEFAULT_STRING)
        val batch = batchFixture.context.createDeclDeserializer().deserializeDecls(indices)
        val individual = indices.map { assertNotNull(individualFixture.context.createDeclDeserializer().deserializeDecl(it)) }
        assertEquals(indices.size, batch.size)
        assertSame(batch.first(), batch.last())
        assertSame(individual.first(), individual.last())
        for ((index, pair) in indices.zip(batch.zip(individual))) {
            val (batched, separatelyRead) = pair
            assertEquals(batched::class, separatelyRead::class)
            assertEquals(batched.symbol::class, separatelyRead.symbol::class)
            assertDeclarationIdentity(batchFixture.context, index, batched)
            assertDeclarationIdentity(individualFixture.context, index, separatelyRead)
            assertSame(batched, batchFixture.context.declCache[index])
            assertSame(separatelyRead, individualFixture.context.declCache[index])
        }
        assertAnnotation(batchFixture.context, assertIs<CfirClass>(batch.first()), Message.DEFAULT_STRING)
        assertAnnotation(individualFixture.context, assertIs<CfirClass>(individual.first()), Message.DEFAULT_STRING)
        assertStringHeaders(batchFixture)
        assertStringHeaders(individualFixture)
        val batchField = assertIs<CfirFieldVariable>(batchFixture.context.declCache[STAMP])
        val individualField = assertIs<CfirFieldVariable>(individualFixture.context.declCache[STAMP])
        assertEquals(
            assertIs<CfirLiteralExpression>(assertNotNull(batchField.initializer)).value,
            assertIs<CfirLiteralExpression>(assertNotNull(individualField.initializer)).value,
        )
        assertCollectedEmpty(batchField)
        assertCollectedEmpty(individualField)
    }

    /** provider 发布失败发生在所有包图公开之后，回滚必须恢复真实跨包完成图并允许重新读取。 */
    @Test
    fun sharedProviderPublicationFailureRestoresBothActualPackageContextsAndRetries(
        @TempDir root: Path,
    ) {
        val fixture = fixture(root, Message.DEFAULT_STRING)
        val context = fixture.context
        val markerContext = assertNotNull(fixture.markerProvider.getOwnPackageContext("lifecycle.marker", CjoDeserializationMode.FULL))
        val original = RootSnapshot(context)
        val originalMarker = RootSnapshot(markerContext)
        lateinit var failedTag: CfirClass
        lateinit var failedMarker: CfirDeclaration
        var reachedPublication = false
        var reachedRollback = false

        val failure =
            assertFailsWith<IllegalStateException> {
                context.materialization.read {
                    failedTag = assertIs<CfirClass>(context.createDeclDeserializer().deserializeDecl(TAG))
                    failedMarker = assertNotNull(markerContext.declarations[0])
                    assertTrue(context.isCompletedDeclaration(failedTag))
                    assertTrue(markerContext.isCompletedDeclaration(failedMarker))
                    original.assertUnchanged()
                    originalMarker.assertUnchanged()
                    context.materialization.publishWhenComplete(
                        action = {
                            reachedPublication = true
                            assertSame(failedTag, context.declCache[TAG])
                            assertSame(failedMarker, markerContext.declCache[0])
                            throw IllegalStateException("shared provider publication failure")
                        },
                        rollback = {
                            reachedRollback = true
                            original.assertUnchanged()
                            originalMarker.assertUnchanged()
                        },
                    )
                }
            }
        assertEquals("shared provider publication failure", failure.message)
        assertTrue(reachedPublication)
        assertTrue(reachedRollback)
        original.assertUnchanged()
        originalMarker.assertUnchanged()
        assertFalse(context.isCompletedDeclaration(failedTag))
        assertFalse(markerContext.isCompletedDeclaration(failedMarker))

        val recovered = assertIs<CfirClass>(context.createDeclDeserializer().deserializeDecl(TAG))
        val recoveredMarker = assertNotNull(markerContext.declCache[0])
        assertNotSame(failedTag, recovered)
        assertNotSame(failedMarker, recoveredMarker)
        assertSame(recovered, context.declCache[TAG])
        assertTrue(context.isCompletedDeclaration(recovered))
        assertTrue(markerContext.isCompletedDeclaration(recoveredMarker))
        assertStringHeaders(fixture)
    }

    /** 两个真实 context 的成功图不能串用；冻结阶段拒绝错 owner 后共同恢复旧图，保留合法重试。 */
    @Test
    fun aForeignCompletedGraphFailsDuringSharedFreezeWithoutReplacingEitherPublishedPackage(
        @TempDir root: Path,
    ) {
        val fixture = fixture(root, Message.DEFAULT_STRING)
        val context = fixture.context
        val markerContext = assertNotNull(fixture.markerProvider.getOwnPackageContext("lifecycle.marker", CjoDeserializationMode.FULL))
        val loader = CfirSourceGraphLoader(context)
        val markerLoader = CfirSourceGraphLoader(markerContext)
        val originalGraph = loader.load()
        val markerGraph = markerLoader.load()
        val original = RootSnapshot(context)
        val originalMarker = RootSnapshot(markerContext)
        val originalTag = assertIs<CfirClass>(context.declCache[TAG])
        val originalMarkerDeclaration = assertNotNull(markerContext.declCache[0])

        val failure =
            assertFailsWith<IllegalStateException> {
                context.materialization.read {
                    loader.load()
                    val otherPackageGraph = markerLoader.load()
                    original.assertUnchanged()
                    originalMarker.assertUnchanged()
                    // 故障注入只交换已完成的实际 SOURCE graph；不改 wire、声明身份或语言源码。
                    context.sourceGraph = otherPackageGraph
                    context.materialization.publishWhenComplete(
                        action = { error("A foreign graph must fail before provider caches are published") },
                        rollback = {},
                    )
                }
            }
        assertEquals("SOURCE publication requires the graph's actual decoding owner", failure.message)
        assertTrue(
            failure.stackTrace.any {
                it.className == CfirDeserializationContext::class.java.name &&
                    it.methodName.startsWith("freezeWorkingPackage")
            },
            "失败必须来自最终冻结 owner 校验，不能由提前 materialization 或 provider observer 冒充。",
        )
        original.assertUnchanged()
        originalMarker.assertUnchanged()
        assertSame(originalGraph, context.completedSourceGraph)
        assertSame(markerGraph, markerContext.completedSourceGraph)
        assertSame(originalTag, context.declCache[TAG])
        assertSame(originalMarkerDeclaration, markerContext.declCache[0])

        val recovered = loader.load()
        val recoveredMarker = markerLoader.load()
        assertSame(context.sourceGraphPublicationOwner, assertIs<CfirSourceGraphProvenance.Published>(recovered.graph.provenance).owner)
        assertSame(
            markerContext.sourceGraphPublicationOwner,
            assertIs<CfirSourceGraphProvenance.Published>(recoveredMarker.graph.provenance).owner,
        )
        assertSame(originalTag, context.declCache[TAG])
        assertSame(originalMarkerDeclaration, markerContext.declCache[0])
        assertTrue(context.isCompletedDeclaration(originalTag))
        assertTrue(markerContext.isCompletedDeclaration(originalMarkerDeclaration))
    }

    /** compiled stub 保留默认值标记；晚到的普通 signature reader 才消费原保存槽且不替换参数身份。 */
    @Test
    fun compiledStubDefersOrdinaryDefaultsUntilTheSameSignatureReaderRequestsThem(
        @TempDir root: Path,
    ) {
        val original = fixture(root, Message.DEFAULT_STRING).context
        val context = original.withMode(CjoDeserializationMode.SIGNATURE_ONLY)
        val stubReader = CfirDeclDeserializer.forCompiledFileStub(original, original.createTypeDeserializer())
        val tag = assertIs<CfirClass>(stubReader.deserializeDecl(TAG))
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        val parameters = constructor.valueParameters
        assertEquals(2, parameters.size)
        for ((position, index) in listOf(MESSAGE, RANK).withIndex()) {
            val parameter = parameters[position]
            assertSame(parameter, context.declCache[index])
            assertTrue(parameter.hasInitialDefaultValue)
            assertNull(parameter.defaultValue)
            assertNull(context.publishedContentSource.snapshot().defaultValue(parameter))
        }
        assertNull(constructor.body)
        val completed = assertIs<CfirClass>(context.createDeclDeserializer().deserializeDecl(TAG))
        assertSame(tag, completed)
        assertSame(constructor, completed.declarations.filterIsInstance<CfirConstructor>().single())
        for ((position, index) in listOf(MESSAGE, RANK).withIndex()) {
            val parameter = parameters[position]
            assertSame(parameter, context.declCache[index])
            val value = assertIs<CfirLiteralExpression>(parameter.defaultValue)
            assertEquals(if (index == MESSAGE) "ready中😀" else "19", value.value)
            assertSame(value, context.publishedContentSource.snapshot().defaultValue(parameter))
        }
        assertNull(constructor.body)
        assertFalse(original.declCache.containsKey(TAG))
    }

    /** stub 的注解默认参数仍是明确内容请求，真实参数与默认表达式共同形成 argumentView。 */
    @Test
    fun compiledStubKeepsActualOmittedAnnotationDefaults(
        @TempDir root: Path,
    ) {
        val original = fixture(root, Message.DEFAULT_STRING).context
        val context = original.withMode(CjoDeserializationMode.SIGNATURE_ONLY)
        val stubReader = CfirDeclDeserializer.forCompiledFileStub(original, original.createTypeDeserializer())
        val marked = assertIs<CfirClass>(stubReader.deserializeDecl(MARKED))
        assertSame(marked, context.declCache[MARKED])
        assertAnnotation(context, marked, Message.DEFAULT_STRING)
        val constructor = assertIs<CfirConstructor>(context.declCache[TAG_INIT])
        for (parameter in constructor.valueParameters) {
            val value = assertIs<CfirLiteralExpression>(parameter.defaultValue)
            assertSame(value, context.publishedContentSource.snapshot().defaultValue(parameter))
        }
        assertNull(constructor.body)
        assertFalse(original.declCache.containsKey(MARKED))
    }

    /** 空 wire annotation 与非零 default 槽首次共同完成；不另调用 default/initializer 补全入口。 */
    @Test
    fun emptyWireAnnotationHeaderCompletesActualDefaultsOnItsFirstNormalRequest(
        @TempDir root: Path,
    ) {
        for (typeFirst in listOf(false, true)) {
            val fixture = fixture(root.resolve(typeFirst.toString()), Message.DEFAULT_STRING)
            val context = fixture.context
            val metadataType = if (typeFirst) CfirTypeDeserializer(context).deserializeType(4) else null
            if (typeFirst) {
                for (index in listOf(MESSAGE, RANK)) {
                    val parameter = assertIs<org.cangnova.cangjie.cfir.declarations.CfirValueParameter>(context.declCache[index])
                    assertNull(parameter.defaultValue)
                    assertSame(
                        org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                        context.publishedContentSource.snapshot().annotations(parameter),
                    )
                }
            }

            // 唯一 normal 请求是 Tag；共同完成必须由产品路径自行排空其 ctor/参数工作。
            val tag = assertIs<CfirClass>(context.createDeclDeserializer().deserializeDecl(TAG))
            val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
            assertSame(constructor, context.declCache[TAG_INIT])
            val parameters = constructor.valueParameters
            assertEquals(2, parameters.size)
            for ((position, index) in listOf(MESSAGE, RANK).withIndex()) {
                val parameter = parameters[position]
                val wire = assertNotNull(context.pkg.allDecls(index))
                assertEquals(0, wire.annotationsLength)
                assertTrue(assertIs<ParamInfo>(wire.info(ParamInfo())).defaultVal != 0u)
                assertSame(parameter, context.declCache[index])
                assertSame(constructor.symbol, parameter.containingDeclarationSymbol)
                val literal = assertIs<CfirLiteralExpression>(parameter.defaultValue)
                assertSame(literal, context.publishedContentSource.snapshot().defaultValue(parameter))
                if (index == MESSAGE) {
                    assertEquals("ready中😀", literal.value)
                    assertEquals(StdlibClassIds.String, assertIs<ConeStructType>(literal.coneTypeOrNull).classId)
                    assertSame(context.typeCache[6], literal.coneTypeOrNull)
                } else {
                    assertEquals("19", literal.value)
                    assertEquals(ConePrimitiveType.INT64, literal.coneTypeOrNull)
                }
                assertDeclarationIdentity(context, index, parameter)
            }
            val owned = listOf(tag, constructor) + parameters + assertIs<CfirFieldVariable>(context.declCache[STAMP])
            val completedAnnotations =
                owned.map { declaration ->
                    assertIs<org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Complete>(
                        context.publishedContentSource.snapshot().annotations(declaration),
                    )
                }
            for (index in listOf(TAG, TAG_INIT, MESSAGE, RANK, STAMP)) {
                assertEquals(0, assertNotNull(context.pkg.allDecls(index)).annotationsLength)
            }
            assertTrue(assertNotNull(tag.annotationInfo).isAnnotation)
            assertDeclarationIdentity(context, TAG, tag)
            assertDeclarationIdentity(context, TAG_INIT, constructor)
            assertStringHeaders(fixture)
            if (typeFirst) assertSame(metadataType, context.typeCache[4])

            val defaults = parameters.map { it.defaultValue }
            val tagType = context.typeCache[4]
            repeat(2) {
                assertSame(tag, context.createDeclDeserializer().deserializeDecl(TAG))
                assertSame(constructor, context.createDeclDeserializer().deserializeDecl(TAG_INIT))
                // normal 根可以发表新容器；只有纯 metadata 热读取不得更换完成代。
                val completed = RootSnapshot(context)
                assertSame(tag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
                assertSame(tagType, CfirTypeDeserializer(context).deserializeType(4))
                completed.assertUnchanged()
                parameters.forEachIndexed { index, parameter ->
                    assertSame(parameter, constructor.valueParameters[index])
                    assertSame(defaults[index], parameter.defaultValue)
                    assertSame(defaults[index], context.publishedContentSource.snapshot().defaultValue(parameter))
                }
                owned.forEachIndexed { index, declaration ->
                    assertSame(completedAnnotations[index], context.publishedContentSource.snapshot().annotations(declaration))
                }
            }
        }
    }

    /** ordinary metadata 的同 root 热 proof 只能复用绑定身份，不能扩大另一个活动 SOURCE scope。 */
    @Test
    fun ordinaryMetadataBindingProofDoesNotAuthorizeADifferentSourceScope(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val tagType = CfirTypeDeserializer(context).deserializeType(4)
        val tag = CfirSourceGraphLoader(context).headerDeclaration(TAG)
        val tagReference = (TAG + 1).toUInt()
        assertSame(tagType, context.completedMetadataType(5u))
        assertSame(tag, context.completedMetadataDeclaration(tagReference))
        val completed = RootSnapshot(context)
        repeat(2) {
            assertSame(tagType, CfirTypeDeserializer(context).deserializeType(4))
            assertSame(tag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
            completed.assertUnchanged()
        }

        // 同一正确 fixture 的 Any 声明自成 header 域；Tag 的缓存不能给它反向授予权限。
        val selection = context.metadataDemand(CjoSourceContentRoot.DeclarationHeader(8u))
        assertFalse(tagReference in selection.borrowedContexts.declarations)
        assertFalse(5u in selection.types)
        repeat(2) {
            assertFailsWith<IllegalStateException> {
                context.materialize {
                    context.withSourceSelection(selection) {
                        CfirTypeDeserializer(context).deserializeType(4)
                    }
                }
            }
            completed.assertUnchanged()
            assertFailsWith<IllegalStateException> {
                context.materialize {
                    context.withSourceSelection(selection) {
                        CfirSourceGraphLoader(context).headerDeclaration(TAG)
                    }
                }
            }
            completed.assertUnchanged()
            assertSame(tagType, context.completedMetadataType(5u))
            assertSame(tag, context.completedMetadataDeclaration(tagReference))
        }
    }

    /** 冷 root 在同一共同 WORK 首次完成后才能复用；重复查询不能再建包完成代或提交记录。 */
    @Test
    fun repeatedMetadataRootsReusePreparedBindingsWithinTheFirstSharedRead(
        @TempDir root: Path,
    ) {
        for (typeFirst in listOf(false, true)) {
            val context = fixture(root.resolve(typeFirst.toString()), Message.DEFAULT_STRING).context
            val tagReference = (TAG + 1).toUInt()
            val typeRoot = CjoSourceContentRoot.TypeMetadata(5u)
            val declarationRoot = CjoSourceContentRoot.DeclarationHeader(tagReference)
            lateinit var type: ConeClassLikeType
            lateinit var tag: CfirClass
            assertFalse(context.declCache.containsKey(TAG))
            assertFalse(context.typeCache.containsKey(4))

            context.materialization.read {
                assertNull(context.materialization.completedMetadataWork(context, typeRoot))
                assertNull(context.materialization.completedMetadataWork(context, declarationRoot))
                if (typeFirst) {
                    type = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
                    tag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
                } else {
                    tag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    type = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
                }
                assertFalse(context.inMaterialization)
                assertNull(context.currentSourceSelection)
                assertSame(type, context.preparedMetadataType(5u))
                assertSame(tag, context.preparedMetadataDeclaration(tagReference))
                assertSame(
                    type,
                    assertIs<CjoMetadataBinding.Type>(
                        context.materialization.completedMetadataWork(context, typeRoot),
                    ).value,
                )
                assertSame(
                    tag,
                    assertIs<CjoMetadataBinding.Declaration>(
                        context.materialization.completedMetadataWork(context, declarationRoot),
                    ).value,
                )
                assertNull(context.completedMetadataType(5u))
                assertNull(context.completedMetadataDeclaration(tagReference))
                assertFalse(context.declCache.containsKey(TAG))
                assertFalse(context.typeCache.containsKey(4))
                val work = MetadataWorkSnapshot(context)
                work.assertDeclaration(TAG, tag)
                work.assertType(4, type)
                repeat(2) {
                    assertSame(type, CfirTypeDeserializer(context).deserializeType(4))
                    assertSame(tag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    assertSame(type, context.preparedMetadataType(5u))
                    assertSame(tag, context.preparedMetadataDeclaration(tagReference))
                    assertNull(context.completedMetadataType(5u))
                    assertNull(context.completedMetadataDeclaration(tagReference))
                    work.assertUnchanged()
                }
            }

            assertSame(type, context.completedMetadataType(5u))
            assertSame(tag, context.completedMetadataDeclaration(tagReference))
            assertSame(tag.symbol, assertIs<ConeClassLikeLookupTagWithFixedSymbol>(type.lookupTag).symbol)
            assertDeclarationIdentity(context, TAG, tag)
            assertMetadataContentUnselected(context, tag)
            assertMetadataWorkCleared(context.materialization)
        }
    }

    /** 首次父类型读取早于 String 绑定；实际 root 完成后才在原冻结域验证绑定身份与权限。 */
    @Test
    fun activeSelectionChecksBoundShellAuthorityBeforeAnyCompletionProof(
        @TempDir root: Path,
    ) {
        val fixture = fixture(root, Message.DEFAULT_STRING)
        val context = fixture.context
        val stringReference = (STRING + 1).toUInt()
        val typeRoot = CjoSourceContentRoot.TypeMetadata(7u)
        val declarationRoot = CjoSourceContentRoot.DeclarationHeader(stringReference)
        var observed = false
        var observedString: CfirStruct? = null
        lateinit var originalSelection: org.cangnova.cangjie.cfir.serialization.deserialize.CjoSourceContentSelection
        lateinit var stringType: ConeStructType
        assertFalse(context.declCache.containsKey(STRING))
        fixture.beforeMarkerHeader = {
            // 只观察冷 root 的首次 FullId 请求；后续读取不能重新解释成首次绑定阶段。
            fixture.beforeMarkerHeader = null
            observed = true
            assertTrue(context.inMaterialization)
            val selection = assertNotNull(context.currentSourceSelection)
            originalSelection = selection
            assertTrue(stringReference in selection.borrowedContexts.declarations)
            assertNull(context.declarations[STRING], "父类型解析尚未构造或绑定 String 声明")
            assertFalse(context.declCache.containsKey(STRING))
            assertNull(context.preparedMetadataDeclaration(stringReference))
            assertNull(context.preparedMetadataType(7u))
            assertNull(context.completedMetadataDeclaration(stringReference))
            assertNull(context.completedMetadataType(7u))
            assertNull(context.materialization.completedMetadataWork(context, declarationRoot))
            assertNull(context.materialization.completedMetadataWork(context, typeRoot))
        }

        try {
            context.materialization.read {
                stringType = assertIs<ConeStructType>(CfirTypeDeserializer(context).deserializeType(6))
                assertTrue(observed, "必须观察冷 String 首次绑定之前的真实跨包 FullId 读取")
                assertSame(stringType, context.preparedMetadataType(7u))
                assertNull(context.completedMetadataType(7u))
                assertNull(context.preparedMetadataDeclaration(stringReference), "type 根不能替未请求的 declaration 根登记资格")
                assertFalse(context.declCache.containsKey(STRING), "共同 read 提交前公开 cache 不得暴露 String")
                assertFalse(context.typeCache.containsKey(6))
                val shell = assertIs<CfirStruct>(context.declarations[STRING])
                observedString = shell
                assertTrue(shell.symbol.isBound)
                assertSame(shell, shell.symbol.cfir)
                assertSame(shell.symbol, assertIs<ConeClassLikeLookupTagWithFixedSymbol>(stringType.lookupTag).symbol)
                MetadataWorkSnapshot(context).apply {
                    assertDeclaration(STRING, shell)
                    assertType(6, stringType)
                }

                // 首次真实 root 已完成；重入只核对已绑定身份，不再发起冷 header 请求。
                context.materialize {
                    context.withSourceSelection(originalSelection) {
                        assertSame(shell, context.declarations[STRING])
                        val snapshots = context.sourceMetadataSnapshots
                        assertSame(shell, CfirSourceGraphLoader(context).headerDeclaration(STRING))
                        assertSame(shell, context.createDeclDeserializer().deserializeCanonicalDeclaration(STRING))
                        assertSame(snapshots, context.sourceMetadataSnapshots)
                        assertNull(context.preparedMetadataDeclaration(stringReference))
                        assertNull(context.preparedMetadataType(7u))
                        assertNull(context.completedMetadataDeclaration(stringReference))
                        assertNull(context.completedMetadataType(7u))

                        val narrow =
                            CjoSourceOwnershipPlan.request(
                                originalSelection.registeredHeaders,
                                listOf(CjoSourceContentRoot.DeclarationHeader(8u)),
                            )
                        assertFalse(stringReference in narrow.borrowedContexts.declarations)
                        assertFalse(7u in narrow.types)
                        context.withSourceSelection(narrow) {
                            assertFailsWith<IllegalStateException> { CfirSourceGraphLoader(context).headerDeclaration(STRING) }
                            assertFailsWith<IllegalStateException> { CfirTypeDeserializer(context).deserializeType(6) }
                            assertNull(context.preparedMetadataDeclaration(stringReference))
                            assertNull(context.preparedMetadataType(7u))
                        }
                        assertSame(originalSelection, context.currentSourceSelection)
                        assertSame(shell, context.declarations[STRING])
                        assertSame(snapshots, context.sourceMetadataSnapshots)
                    }
                }
                assertNull(context.currentSourceSelection)
                assertSame(stringType, context.preparedMetadataType(7u))
                assertNull(context.preparedMetadataDeclaration(stringReference))
                assertNull(context.completedMetadataType(7u))
                assertNull(context.completedMetadataDeclaration(stringReference))
                assertFalse(context.declCache.containsKey(STRING))
                MetadataWorkSnapshot(context).apply {
                    assertDeclaration(STRING, shell)
                    assertType(6, stringType)
                }
            }
        } finally {
            fixture.beforeMarkerHeader = null
        }
        assertSame(stringType, context.completedMetadataType(7u))
        assertNull(context.completedMetadataDeclaration(stringReference))
        assertSame(observedString, context.declCache[STRING])
        assertMetadataWorkCleared(context.materialization)
    }

    /** 末 publication 失败撤销真实 WORK 与 proof；新 read 重试不能复用失败对象或旧事务记录。 */
    @Test
    fun failedSharedMetadataWorkIsClearedBeforeARealRetry(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val originalType = CfirTypeDeserializer(context).deserializeType(0)
        val previous = RootSnapshot(context)
        val tagReference = (TAG + 1).toUInt()
        val typeRoot = CjoSourceContentRoot.TypeMetadata(5u)
        val declarationRoot = CjoSourceContentRoot.DeclarationHeader(tagReference)
        lateinit var failedType: ConeClassLikeType
        lateinit var failedTag: CfirClass
        var latePublicationReached = false
        val failure =
            assertFailsWith<IllegalStateException> {
                context.materialization.read {
                    failedType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
                    failedTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    assertSame(failedType, context.preparedMetadataType(5u))
                    assertSame(failedTag, context.preparedMetadataDeclaration(tagReference))
                    val work = MetadataWorkSnapshot(context)
                    assertSame(failedType, CfirTypeDeserializer(context).deserializeType(4))
                    assertSame(failedTag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    work.assertUnchanged()
                    context.materialization.onMetadataPublication(
                        publish = {
                            latePublicationReached = true
                            assertSame(failedType, context.completedMetadataType(5u))
                            assertSame(failedTag, context.completedMetadataDeclaration(tagReference))
                            throw IllegalStateException("shared metadata WORK late publication failure")
                        },
                        rollback = {},
                    )
                }
            }
        assertTrue(latePublicationReached)
        assertEquals("shared metadata WORK late publication failure", failure.message)
        previous.assertUnchanged()
        assertSame(originalType, context.completedMetadataType(1u))
        assertFalse(context.typeCache.containsKey(4))
        assertFalse(context.declCache.containsKey(TAG))
        assertNull(context.completedMetadataType(5u))
        assertNull(context.completedMetadataDeclaration(tagReference))
        assertMetadataWorkCleared(context.materialization)

        lateinit var recoveredType: ConeClassLikeType
        lateinit var recoveredTag: CfirClass
        context.materialization.read {
            assertNull(context.materialization.completedMetadataWork(context, typeRoot))
            assertNull(context.materialization.completedMetadataWork(context, declarationRoot))
            assertNull(context.preparedMetadataType(5u))
            assertNull(context.preparedMetadataDeclaration(tagReference))
            recoveredType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
            recoveredTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
            assertNotSame(failedType, recoveredType)
            assertNotSame(failedTag, recoveredTag)
            assertSame(recoveredType, context.preparedMetadataType(5u))
            assertSame(recoveredTag, context.preparedMetadataDeclaration(tagReference))
            assertNull(context.completedMetadataType(5u))
            assertNull(context.completedMetadataDeclaration(tagReference))
            val recoveredWork = MetadataWorkSnapshot(context)
            assertSame(recoveredType, CfirTypeDeserializer(context).deserializeType(4))
            assertSame(recoveredTag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
            recoveredWork.assertUnchanged()
        }
        assertSame(recoveredType, context.completedMetadataType(5u))
        assertSame(recoveredTag, context.completedMetadataDeclaration(tagReference))
        assertSame(originalType, context.completedMetadataType(1u))
        assertMetadataWorkCleared(context.materialization)
    }

    /** 下一共同 read 只保留上一轮公开 proof；新的 WORK 根不继承旧记录，也不能扩大冻结 selection。 */
    @Test
    fun aNewSharedReadUsesPublishedProofWithoutInheritingCompletedWork(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val tagReference = (TAG + 1).toUInt()
        lateinit var tagType: ConeClassLikeType
        lateinit var tag: CfirClass
        context.materialization.read {
            tagType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
            tag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
            assertSame(tagType, context.preparedMetadataType(5u))
            assertSame(tag, context.preparedMetadataDeclaration(tagReference))
        }
        assertMetadataWorkCleared(context.materialization)
        lateinit var stringType: ConeStructType
        context.materialization.read {
            assertNull(context.preparedMetadataType(5u))
            assertNull(context.preparedMetadataDeclaration(tagReference))
            assertSame(tagType, context.completedMetadataType(5u))
            assertSame(tag, context.completedMetadataDeclaration(tagReference))
            val publishedWork = MetadataWorkSnapshot(context, requireWorkspace = false)
            assertSame(tagType, CfirTypeDeserializer(context).deserializeType(4))
            assertSame(tag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
            publishedWork.assertUnchanged()

            stringType = assertIs<ConeStructType>(CfirTypeDeserializer(context).deserializeType(6))
            assertSame(stringType, context.preparedMetadataType(7u))
            assertNull(context.completedMetadataType(7u))
            assertNull(context.preparedMetadataType(5u))
            assertNull(context.preparedMetadataDeclaration(tagReference))
            val narrow = context.metadataDemand(CjoSourceContentRoot.DeclarationHeader(8u))
            assertFalse(tagReference in narrow.borrowedContexts.declarations)
            assertFalse(5u in narrow.types)
            context.materialize {
                context.withSourceSelection(narrow) {
                    val any = assertNotNull(context.declarations[7])
                    assertSame(any, CfirSourceGraphLoader(context).headerDeclaration(7))
                    assertSame(any, context.createDeclDeserializer().deserializeCanonicalDeclaration(7))
                    assertFailsWith<IllegalStateException> { CfirSourceGraphLoader(context).headerDeclaration(TAG) }
                    assertFailsWith<IllegalStateException> { CfirTypeDeserializer(context).deserializeType(4) }
                    assertNull(context.preparedMetadataDeclaration(tagReference))
                    assertNull(context.preparedMetadataType(5u))
                    assertNull(context.completedMetadataDeclaration(tagReference))
                    assertNull(context.completedMetadataType(5u))
                }
            }
        }
        assertSame(tagType, context.completedMetadataType(5u))
        assertSame(tag, context.completedMetadataDeclaration(tagReference))
        assertSame(stringType, context.completedMetadataType(7u))
        assertMetadataContentUnselected(context, tag)
        assertMetadataWorkCleared(context.materialization)
    }

    /** WORK 内真实 metadata 已完成后失败，rollback 观察只能看到清空的记录，不能重新取得资格。 */
    @Test
    fun workFailureRejectsPreparedReadsDuringRollbackAndAllowsANewRetry(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val previous = RootSnapshot(context)
        val tagReference = (TAG + 1).toUInt()
        val typeRoot = CjoSourceContentRoot.TypeMetadata(5u)
        val declarationRoot = CjoSourceContentRoot.DeclarationHeader(tagReference)
        val originalFailure = IllegalStateException("real completed metadata WORK failure")
        var rollbackObserved = false
        var newMaterializationRan = false
        lateinit var failedType: ConeClassLikeType
        lateinit var failedTag: CfirClass
        val thrown =
            assertFailsWith<IllegalStateException> {
                context.materialization.read {
                    failedType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
                    failedTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    assertSame(failedType, context.preparedMetadataType(5u))
                    assertSame(failedTag, context.preparedMetadataDeclaration(tagReference))
                    assertFalse(context.declCache.containsKey(TAG))
                    assertFalse(context.typeCache.containsKey(4))
                    MetadataWorkSnapshot(context).apply {
                        assertDeclaration(TAG, failedTag)
                        assertType(4, failedType)
                    }
                    context.materialization.onCompletion(
                        publish = {},
                        fail = { failure ->
                            rollbackObserved = true
                            assertSame(originalFailure, failure)
                            assertTrue(
                                reflectedMap(context.materialization, "completedMetadataRoots").isEmpty(),
                                "catch 必须在任何 rollback observer 前清空 WORK",
                            )
                            assertFailsWith<IllegalStateException> { context.preparedMetadataType(5u) }
                            assertFailsWith<IllegalStateException> { context.preparedMetadataDeclaration(tagReference) }
                            assertFailsWith<IllegalStateException> {
                                context.materialization.completedMetadataWork(context, typeRoot)
                            }
                            assertFailsWith<IllegalStateException> {
                                context.materialization.completedMetadataWork(context, declarationRoot)
                            }
                            assertFailsWith<IllegalStateException> {
                                context.materialize { newMaterializationRan = true }
                            }
                            assertTrue(reflectedMap(context.materialization, "completedMetadataRoots").isEmpty())
                        },
                    )
                    throw originalFailure
                }
            }
        assertSame(originalFailure, thrown)
        assertTrue(rollbackObserved)
        assertFalse(newMaterializationRan)
        assertTrue(thrown.suppressed.isEmpty(), "rollback observer 的断言必须全部成功")
        previous.assertUnchanged()
        assertMetadataWorkCleared(context.materialization)
        assertNull(context.completedMetadataType(5u))
        assertNull(context.completedMetadataDeclaration(tagReference))

        lateinit var recoveredType: ConeClassLikeType
        lateinit var recoveredTag: CfirClass
        context.materialization.read {
            assertNull(context.materialization.completedMetadataWork(context, typeRoot))
            assertNull(context.materialization.completedMetadataWork(context, declarationRoot))
            recoveredType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
            recoveredTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
            assertNotSame(failedType, recoveredType)
            assertNotSame(failedTag, recoveredTag)
            assertSame(recoveredType, context.preparedMetadataType(5u))
            assertSame(recoveredTag, context.preparedMetadataDeclaration(tagReference))
            assertNull(context.completedMetadataType(5u))
            assertNull(context.completedMetadataDeclaration(tagReference))
        }
        assertSame(recoveredType, context.completedMetadataType(5u))
        assertSame(recoveredTag, context.completedMetadataDeclaration(tagReference))
        assertDeclarationIdentity(context, TAG, recoveredTag)
        assertMetadataWorkCleared(context.materialization)
    }

    /** 回滚重抛原失败不能触发 self-suppression，更不能阻断其余缓存和包的恢复。 */
    @Test
    fun rollbackRethrowingTheOriginalFailureStillRestoresAllParticipants() {
        val materialization = CjoDeclarationMaterialization()
        val failure = IllegalStateException("original publication failure")
        val restored = mutableListOf<String>()
        val thrown =
            assertFailsWith<IllegalStateException> {
                materialization.read {
                    materialization.onMetadataPublication(
                        publish = {},
                        rollback = {
                            restored += "metadata"
                            throw failure
                        },
                    )
                    materialization.onCompletion(
                        publish = {},
                        fail = { original ->
                            restored += "first package"
                            throw original
                        },
                    )
                    materialization.onCompletion(publish = {}, fail = { restored += "second package" })
                    throw failure
                }
            }
        assertSame(failure, thrown)
        assertEquals(listOf("metadata", "first package", "second package"), restored)
        assertTrue(failure.suppressed.isEmpty())
    }

    /** d/t 已普通发表之后的 metadata 发布失败必须撤销本轮 proof，并保留此前成功的完成代。 */
    @Test
    fun lateMetadataPublicationFailureRollsBackOnlyTheNewBindingProofs(
        @TempDir root: Path,
    ) {
        val context = fixture(root, Message.DEFAULT_STRING).context
        val originalType = CfirTypeDeserializer(context).deserializeType(0)
        assertSame(originalType, context.completedMetadataType(1u))
        val previous = RootSnapshot(context)
        val tagReference = (TAG + 1).toUInt()
        assertFalse(context.typeCache.containsKey(4))
        assertFalse(context.declCache.containsKey(TAG))
        assertNull(context.completedMetadataType(5u))
        assertNull(context.completedMetadataDeclaration(tagReference))
        lateinit var provisionalType: ConeClassLikeType
        lateinit var provisionalTag: CfirClass
        var reachedLatePublication = false

        val failure =
            assertFailsWith<IllegalStateException> {
                context.materialization.read {
                    provisionalType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
                    provisionalTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
                    // 共享 read 尚未提交；真实绑定已返回，也不能提前成为普通热查询证明。
                    assertNull(context.completedMetadataType(5u))
                    assertNull(context.completedMetadataDeclaration(tagReference))
                    context.materialization.onMetadataPublication(
                        publish = {
                            reachedLatePublication = true
                            // 此钩子排在两个 metadata 请求之后，且必须位于所有普通 d/t publication 之后。
                            assertSame(provisionalType, context.typeCache[4])
                            assertSame(provisionalTag, context.declCache[TAG])
                            assertSame(provisionalType, context.completedMetadataType(5u))
                            assertSame(provisionalTag, context.completedMetadataDeclaration(tagReference))
                            throw IllegalStateException("late metadata publication failure")
                        },
                        rollback = {},
                    )
                }
            }
        assertTrue(reachedLatePublication)
        assertEquals("late metadata publication failure", failure.message)
        previous.assertUnchanged()
        assertSame(originalType, context.typeCache[0])
        assertSame(originalType, context.completedMetadataType(1u))
        assertFalse(context.typeCache.containsKey(4))
        assertFalse(context.declCache.containsKey(TAG))
        assertNull(context.completedMetadataType(5u))
        assertNull(context.completedMetadataDeclaration(tagReference))

        // 失败不污染同 root 的下一次合法请求；新证明只能绑定恢复后实际发表的对象。
        val recoveredType = assertIs<ConeClassLikeType>(CfirTypeDeserializer(context).deserializeType(4))
        val recoveredTag = assertIs<CfirClass>(CfirSourceGraphLoader(context).headerDeclaration(TAG))
        assertSame(recoveredType, context.typeCache[4])
        assertSame(recoveredTag, context.declCache[TAG])
        assertSame(recoveredType, context.completedMetadataType(5u))
        assertSame(recoveredTag, context.completedMetadataDeclaration(tagReference))
        assertSame(recoveredTag.symbol, assertIs<ConeClassLikeLookupTagWithFixedSymbol>(recoveredType.lookupTag).symbol)
        assertDeclarationIdentity(context, TAG, recoveredTag)
        assertSame(originalType, context.completedMetadataType(1u))
        val recovered = RootSnapshot(context)
        assertSame(recoveredType, CfirTypeDeserializer(context).deserializeType(4))
        assertSame(recoveredTag, CfirSourceGraphLoader(context).headerDeclaration(TAG))
        recovered.assertUnchanged()
    }

    /** 首次 normal annotation 请求完成 Tag 的普通内容；空 dependencies 不能等下次 Public 查询补写。 */
    @Test
    fun annotationDiscoveredOwnerPublishesCollectedEmptyDependenciesOnItsFirstCompletion(@TempDir root: Path) {
        for (typeFirst in listOf(false, true)) {
            val fixture = fixture(root.resolve(typeFirst.toString()), Message.EXPLICIT_INTEGER)
            val context = fixture.context
            // 两个分支在首次 type/normal 请求之前均为冷准备。
            assertFalse(context.declCache.containsKey(TAG))
            val marked = loadMarked(context, typeFirst, Message.EXPLICIT_INTEGER)
            val tag = assertIs<CfirClass>(context.declCache[TAG])
            val stamp = assertIs<CfirFieldVariable>(context.declCache[STAMP])
            assertSame(stamp, tag.declarations.filterIsInstance<CfirFieldVariable>().single())
            assertEquals(0, assertNotNull(context.pkg.allDecls(STAMP)).dependenciesLength)
            assertCollectedEmpty(stamp)
            assertAnnotation(context, marked, Message.EXPLICIT_INTEGER)
            val frozen = FieldSnapshot(stamp)
            val call = assertIs<CfirAnnotationCall>(marked.annotations.single())
            val view = assertNotNull(call.argumentView)

            // 切换 reader，并直接查询 owner、字段和类型；每次都只能取得同一已完成产品。
            repeat(2) {
                assertSame(tag, context.createDeclDeserializer().deserializeDecl(TAG))
                assertSame(stamp, context.createDeclDeserializer().deserializeDecl(STAMP))
                assertSame(context.typeCache[4], CfirTypeDeserializer(context).deserializeType(4))
                assertSame(marked, context.createDeclDeserializer().deserializeDecl(MARKED))
                assertSame(call, marked.annotations.single())
                assertSame(view, call.argumentView)
                frozen.assertUnchanged()
            }
        }
    }

    /** Any 形参的合法 String 默认值首次引入 String、Relation.T；默认 view 借用真实 parameter/default。 */
    @Test
    fun defaultLiteralCompletesNewClassifierAndGenericHeadersBeforeTheArgumentView(@TempDir root: Path) {
        for (typeFirst in listOf(false, true)) {
            val fixture = fixture(root.resolve(typeFirst.toString()), Message.DEFAULT_STRING)
            val context = fixture.context
            assertSame(context.pkg, context.sourceHeaderRegistry.ownerPackage)
            assertFalse(context.declCache.containsKey(MARKED))
            assertFalse(context.declCache.containsKey(TAG))
            assertFalse(context.declCache.containsKey(STRING))
            var observed = false
            var observedMarked: CfirClass? = null
            var observerRoot = RootSnapshot(context)
            // 在任何可能绑定 Marker 的 metadata 请求之前安装真实 resolver observer。
            fixture.beforeMarkerHeader = {
                observed = true
                observerRoot.assertUnchanged()
                val selection = assertNotNull(context.currentSourceSelection)
                assertSame(context.pkg, selection.ownedContent.ownerPackage)
                assertSame(context.pkg, selection.registeredHeaders.ownerPackage)
                // 工作 header 只核对内部身份，不读取其 Published 内容。
                val marked = assertIs<CfirClass>(context.declarations[MARKED])
                assertTrue(marked.symbol.isBound)
                assertSame(marked, marked.symbol.cfir)
                observedMarked = marked
            }
            if (typeFirst) {
                // type-first 是独立 metadata Root；先提交合法 header，再保存 normal Root 的旧完成代。
                val type = CfirTypeDeserializer(context).deserializeType(2)
                assertSame(type, context.typeCache[2])
                val marked = assertIs<CfirClass>(context.declCache[MARKED])
                assertSame(context.declCache[1], marked.declarations.filterIsInstance<CfirConstructor>().single())
                assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                    context.publishedContentSource.snapshot().annotations(marked))
                assertTrue(marked.annotations.isEmpty())
                assertNull(marked.annotationInfo)
                assertIs<CfirClass>(context.declCache[TAG])
            }
            assertEquals(typeFirst, context.declCache.containsKey(MARKED))
            assertEquals(typeFirst, context.declCache.containsKey(1))
            assertEquals(typeFirst, context.declCache.containsKey(TAG))
            assertFalse(context.declCache.containsKey(STRING))
            // metadata 成功代是 normal Root 自己的旧代，不能沿用冷 metadata Root 的快照。
            val normalRoot = RootSnapshot(context)
            observerRoot = normalRoot
            val marked = loadMarked(context, typeFirst = false, message = Message.DEFAULT_STRING)
            fixture.beforeMarkerHeader = null
            if (typeFirst) {
                assertSame(normalRoot.declarations[MARKED], marked)
                assertSame(normalRoot.declarations[1], marked.declarations.filterIsInstance<CfirConstructor>().single())
                // cached type 请求必须原样复用完成容器，不能再提交一个空 Root。
                val completedDeclarations = context.declCache
                val completedTypes = context.typeCache
                val completedConstraints = context.genericConstraints
                val completedSnapshot = context.publishedContentSource.snapshot()
                assertSame(completedTypes[2], CfirTypeDeserializer(context).deserializeType(2))
                assertSame(completedDeclarations, context.declCache)
                assertSame(completedTypes, context.typeCache)
                assertSame(completedConstraints, context.genericConstraints)
                assertSame(completedSnapshot, context.publishedContentSource.snapshot())
            }
            assertTrue(observed, "合法 default literal 必须实际触发新的跨包 header 引用")
            assertSame(assertNotNull(observedMarked), marked)
            assertAnnotation(context, marked, Message.DEFAULT_STRING)
            assertStringHeaders(fixture)
            val stamp = FieldSnapshot(assertIs<CfirFieldVariable>(context.declCache[STAMP]))
            val length = FieldSnapshot(assertIs<CfirFieldVariable>(context.declCache[LENGTH]))
            assertCollectedEmpty(stamp.field)
            assertCollectedEmpty(length.field)
            assertSame(marked, context.createDeclDeserializer().deserializeDecl(MARKED))
            assertSame(length.field, context.createDeclDeserializer().deserializeDecl(LENGTH))
            assertSame(stamp.field, context.createDeclDeserializer().deserializeDecl(STAMP))
            stamp.assertUnchanged()
            length.assertUnchanged()
        }
    }

    /** 已完成的真实 target 不产生新声明工作；最后一项 annotation literal 仍必须先完成新类型 header。 */
    @Test
    fun lastAnnotationLiteralDrainsTypeHeadersBeforeBindingExplicitAndDefaultArguments(@TempDir root: Path) {
        val fixture = fixture(root, Message.EXPLICIT_STRING)
        val context = fixture.context
        assertSame(context.pkg, context.sourceHeaderRegistry.ownerPackage)
        val tag = context.materialize {
            val reader = context.createDeclDeserializer()
            val tag = assertIs<CfirClass>(reader.deserializeDecl(TAG))
            reader.deserializeVariableInitializer(STAMP)
            tag
        }
        val stamp = FieldSnapshot(assertIs<CfirFieldVariable>(context.declCache[STAMP]))
        assertCollectedEmpty(stamp.field)
        assertFalse(context.declCache.containsKey(STRING))
        var observed = false
        var observedMarked: CfirClass? = null
        var observerRoot = RootSnapshot(context)
        val oldSnapshot = context.publishedContentSource.snapshot()
        val oldTagAnnotations = oldSnapshot.annotations(tag)
        val oldTagAnnotationInfo = tag.annotationInfo
        val oldTagDeclarations = tag.declarations
        val constructor = oldTagDeclarations.filterIsInstance<CfirConstructor>().single()
        val parameters = constructor.valueParameters.toList()
        val defaults = parameters.map { oldSnapshot.defaultValue(it) }
        fixture.beforeMarkerHeader = {
            observed = true
            // 新 explicit literal 只在工作集中；旧 Tag/default/stamp 产品不得被替换或补写。
            observerRoot.assertUnchanged()
            val selection = assertNotNull(context.currentSourceSelection)
            assertSame(context.pkg, selection.ownedContent.ownerPackage)
            assertSame(context.pkg, selection.registeredHeaders.ownerPackage)
            assertSame(tag, context.declCache[TAG])
            assertSame(oldTagAnnotations, context.publishedContentSource.snapshot().annotations(tag))
            // MutableOrEmptyList是value class，包装boxing地址不是内容身份合同。
            assertEquals(oldTagAnnotations.values, tag.annotations)
            oldTagAnnotations.values.forEachIndexed { index, annotation -> assertSame(annotation, tag.annotations[index]) }
            assertSame(oldTagAnnotationInfo, tag.annotationInfo)
            assertSame(oldTagDeclarations, tag.declarations)
            assertSame(constructor, context.declCache[TAG_INIT])
            assertSame(constructor, tag.declarations.filterIsInstance<CfirConstructor>().single())
            parameters.forEachIndexed { index, parameter ->
                assertSame(parameter, constructor.valueParameters[index])
                assertSame(constructor.symbol, parameter.containingDeclarationSymbol)
                assertSame(defaults[index], context.publishedContentSource.snapshot().defaultValue(parameter))
                assertSame(defaults[index], parameter.defaultValue)
            }
            val rank = assertIs<CfirLiteralExpression>(defaults[1])
            assertEquals("19", rank.value)
            assertEquals(ConePrimitiveType.INT64, rank.coneTypeOrNull)
            assertSame(stamp.field, context.declCache[STAMP])
            assertSame(oldSnapshot.initializer(stamp.field), stamp.field.initializer)
            stamp.assertUnchanged()

            // metadata 工作 header 只核对内部身份，不读取其公开内容。
            val marked = assertIs<CfirClass>(context.declarations[MARKED])
            assertTrue(marked.symbol.isBound)
            assertSame(marked, marked.symbol.cfir)
            observedMarked = marked
        }
        // observer 已安装；metadata Root 成功之后才保存 normal Root 的旧完成代。
        val type = CfirTypeDeserializer(context).deserializeType(2)
        assertSame(type, context.typeCache[2])
        val metadataMarked = assertIs<CfirClass>(context.declCache[MARKED])
        val markedConstructor = metadataMarked.declarations.filterIsInstance<CfirConstructor>().single()
        assertSame(markedConstructor, context.declCache[1])
        assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
            context.publishedContentSource.snapshot().annotations(metadataMarked))
        assertTrue(metadataMarked.annotations.isEmpty())
        assertNull(metadataMarked.annotationInfo)
        val normalRoot = RootSnapshot(context)
        observerRoot = normalRoot
        val marked = loadMarked(context, typeFirst = false, message = Message.EXPLICIT_STRING)
        fixture.beforeMarkerHeader = null
        assertSame(metadataMarked, marked)
        assertSame(markedConstructor, marked.declarations.filterIsInstance<CfirConstructor>().single())
        // 即使首次 Marker lookup 发生在 metadata Root，normal Root 也必须保留旧 Tag 的完整产品。
        assertSame(oldTagAnnotations, context.publishedContentSource.snapshot().annotations(tag))
        assertSame(oldTagAnnotationInfo, tag.annotationInfo)
        assertSame(oldTagDeclarations, tag.declarations)
        assertSame(constructor, context.declCache[TAG_INIT])
        parameters.forEachIndexed { index, parameter ->
            assertSame(parameter, constructor.valueParameters[index])
            assertSame(defaults[index], context.publishedContentSource.snapshot().defaultValue(parameter))
            assertSame(defaults[index], parameter.defaultValue)
        }
        // cached type 请求只读既有完成代，保留四个公开完成容器的身份。
        val completedDeclarations = context.declCache
        val completedTypes = context.typeCache
        val completedConstraints = context.genericConstraints
        val completedSnapshot = context.publishedContentSource.snapshot()
        assertSame(type, CfirTypeDeserializer(context).deserializeType(2))
        assertSame(completedDeclarations, context.declCache)
        assertSame(completedTypes, context.typeCache)
        assertSame(completedConstraints, context.genericConstraints)
        assertSame(completedSnapshot, context.publishedContentSource.snapshot())
        assertTrue(observed, "String 的新 header 必须经过实际 FullId resolver")
        assertSame(assertNotNull(observedMarked), marked)
        assertAnnotation(context, marked, Message.EXPLICIT_STRING)
        assertStringHeaders(fixture)
        assertSame(tag, context.createDeclDeserializer().deserializeDecl(TAG))
        assertSame(stamp.field, context.createDeclDeserializer().deserializeDecl(STAMP))
        stamp.assertUnchanged()
    }

    /** 真实 default 槽损坏在后置读取时失败；换 reader 重试和修复后成功均不能改写旧缓存/字段。 */
    @Test
    fun failingDefaultCompletionAndRetryPreservePreviouslyCompletedCacheAndFields(@TempDir root: Path) {
        val fixture = fixture(root, Message.DEFAULT_STRING, editableWire = true)
        val context = fixture.context
        assertSame(context.pkg, context.snapshotIdentity)
        assertNull(context.sourcePath)
        assertSame(context.pkg, context.sourceHeaderRegistry.ownerPackage)
        CfirTypeDeserializer(context).deserializeType(6) // 先完成 String 的 metadata，Tag 尚未请求。
        context.createDeclDeserializer().deserializeVariableInitializer(LENGTH)
        assertStringHeaders(fixture)
        assertFalse(context.declCache.containsKey(TAG))
        val parameterInfo = assertIs<ParamInfo>(assertNotNull(context.pkg.allDecls(MESSAGE)).info(ParamInfo()))
        assertEquals(1u, parameterInfo.defaultVal)
        // 独立 metadata Root 先成功；后续 normal 失败不能撤销这些合法 header/type。
        val type = CfirTypeDeserializer(context).deserializeType(2)
        assertSame(type, context.typeCache[2])
        val metadataMarked = assertIs<CfirClass>(context.declCache[MARKED])
        val metadataTag = assertIs<CfirClass>(context.declCache[TAG])
        val metadataConstructor = metadataTag.declarations.filterIsInstance<CfirConstructor>().single()
        assertSame(metadataConstructor, context.declCache[TAG_INIT])
        metadataConstructor.valueParameters.forEachIndexed { index, parameter ->
            assertSame(parameter, context.declCache[if (index == 0) MESSAGE else RANK])
            assertNull(context.publishedContentSource.snapshot().defaultValue(parameter))
        }
        assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
            context.publishedContentSource.snapshot().annotations(metadataMarked))
        assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
            context.publishedContentSource.snapshot().annotations(metadataTag))
        val normalRoot = RootSnapshot(context)
        val oldDeclarations = normalRoot.declarations
        val oldTypes = normalRoot.types
        val length = FieldSnapshot(assertIs<CfirFieldVariable>(context.declCache[LENGTH]))
        assertCollectedEmpty(length.field)
        repeat(2) {
            assertSame(type, CfirTypeDeserializer(context).deserializeType(2))
            normalRoot.assertUnchanged()
            length.assertUnchanged()
        }
        assertTrue(parameterInfo.mutateDefaultVal(context.pkg.allExprsLength.toUInt() + 1u))

        // 失败来自实际 required-expression 读取；不注入回调异常、不改合法 Block 的正确期望。
        repeat(2) {
            assertFailsWith<IllegalStateException> {
                loadMarked(context, typeFirst = false, message = Message.DEFAULT_STRING)
            }
            normalRoot.assertUnchanged()
            assertSame(metadataMarked, context.declCache[MARKED])
            assertSame(metadataTag, context.declCache[TAG])
            assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                context.publishedContentSource.snapshot().annotations(metadataMarked))
            assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                context.publishedContentSource.snapshot().annotations(metadataTag))
            metadataConstructor.valueParameters.forEach { parameter ->
                assertNull(context.publishedContentSource.snapshot().defaultValue(parameter))
            }
            length.assertUnchanged()
        }
        assertTrue(parameterInfo.mutateDefaultVal(1u))
        val marked = loadMarked(context, typeFirst = false, message = Message.DEFAULT_STRING)
        assertSame(metadataMarked, marked)
        assertAnnotation(context, marked, Message.DEFAULT_STRING)
        assertCollectedEmpty(assertIs<CfirFieldVariable>(context.declCache[STAMP]))
        oldDeclarations.forEach { (index, declaration) -> assertSame(declaration, context.declCache[index]) }
        oldTypes.forEach { (index, type) -> assertSame(type, context.typeCache[index]) }
        assertSame(length.field, context.createDeclDeserializer().deserializeDecl(LENGTH))
        assertSame(marked, context.createDeclDeserializer().deserializeDecl(MARKED))
        length.assertUnchanged()
    }

    /** 冷 metadata identity 经正式 provider 准备注解/default；borrowed 正文和初值仍保持未选。 */
    @Test
    fun exportPreparationCompletesNormalHeaderBeforeReadOnlyCapture(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val marked = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val session = marked.moduleData.session
        val source = assertIs<org.cangnova.cangjie.cfir.CfirContentSource.Published>(marked.contentSource)
        val metadata = source.snapshot()
        assertSame(org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected, metadata.annotations(marked))
        assertTrue(marked.annotations.isEmpty())
        val markedConstructor = marked.declarations.filterIsInstance<CfirConstructor>().single()
        assertNull(markedConstructor.body)

        val guard = R38ExportPreparationGuard(session, provider)
        guard.proveGuards(marked)
        val roots = listOf<org.cangnova.cangjie.cfir.declarations.CfirDeclaration>(marked)
        val prepared = org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputPreparation.prepare(
            emptyList(), roots, ::r38PhysicalMembers)
        guard.observeOwners(prepared.declarations)
        guard.assertHeaderReady(marked)
        assertSame(marked, provider.deserializeCjoDeclaration(path, "r38.header", 0))
        assertSame(metadata.annotations(marked), org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected)
        prepared.declarations.forEach { declaration ->
            val published = assertIs<org.cangnova.cangjie.cfir.CfirContentSource.Published>(declaration.contentSource)
            assertIs<org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Complete>(published.snapshot().annotations(declaration))
        }
        val complete = assertIs<org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Complete>(source.snapshot().annotations(marked))
        val annotation = assertIs<CfirAnnotationCall>(complete.values.single())
        val tagConstructor = assertIs<CfirConstructor>(assertIs<CfirResolvedNamedReference>(annotation.calleeReference).resolvedSymbol.cfir)
        val tag = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 2))
        assertSame(tagConstructor, tag.declarations.filterIsInstance<CfirConstructor>().single())
        guard.assertHeaderReady(tag)
        guard.assertHeaderReady(tagConstructor)
        val parameter = tagConstructor.valueParameters.single()
        val default = assertIs<CfirLiteralExpression>(parameter.defaultValue)
        val entry = assertNotNull(annotation.argumentView).entries.single()
        assertSame(parameter, entry.resolvedParameter)
        assertSame(default, entry.constantExpression)
        assertTrue(entry.isDefaultOrigin)
        assertEquals("19", default.value)
        assertTrue(assertNotNull(tag.annotationInfo).isAnnotation)
        val stamp = tag.declarations.filterIsInstance<CfirFieldVariable>().single()
        assertNull(stamp.initializer)
        assertNull(tagConstructor.body)
        assertNull(markedConstructor.body)
        assertTrue(assertNotNull(provider.sourceHeaderOf(tagConstructor)).bodyAvailable)

        val snapshot = guard.readOnly {
            org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysis.analyze(
                emptyList(), roots, ::r38PhysicalMembers, preparedInput = prepared).also { it.validateSourceUnchanged() }
        }
        assertSame(parameter, snapshot.valueParametersOf(tagConstructor).single())
        assertSame(default, parameter.defaultValue)
        assertNull(stamp.initializer)
        assertNull(tagConstructor.body)
        assertFalse(snapshot.hasCanonicalSourceOf(tag))
        assertFalse(snapshot.hasCanonicalSourceOf(stamp))
        repeat(2) {
            val next = org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputPreparation.prepare(
                emptyList(), roots, ::r38PhysicalMembers)
            assertSame(complete, source.snapshot().annotations(marked))
            assertSame(parameter, tagConstructor.valueParameters.single())
            assertSame(default, parameter.defaultValue)
            guard.readOnly {
                snapshot.validateSourceUnchanged()
                org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysis.analyze(
                    emptyList(), roots, ::r38PhysicalMembers, preparedInput = next).validateSourceUnchanged()
            }
        }
        // 显式正文选择是独立授权；它必须使此前 header-only 的冻结输入失效。
        assertNotNull(provider.sourceBodyOf(tagConstructor))
        assertSame(tagConstructor, provider.deserializeCjoDeclaration(path, "r38.header", 3))
        guard.readOnly { assertFailsWith<IllegalStateException> { snapshot.validateSourceUnchanged() } }
    }

    /** Owned 实际字段来自已完成 header；新参数/TP 绑定新 owner，未选注解不能伪装为空完成。 */
    @Test
    fun ownedHeaderReadinessRejectsUnselectedAnnotationsOnTheActualDeclaration(@TempDir root: Path) {
        val fixture = fixture(root, Message.EXPLICIT_STRING)
        val marked = loadMarked(fixture.context, typeFirst = false, message = Message.EXPLICIT_STRING)
        val markedSymbol = CfirClassSymbol(marked.symbol.classId)
        val originalAnnotation = assertIs<CfirAnnotationCall>(marked.annotations.single())
        val ownedAnnotation = buildAnnotationCallCopy(originalAnnotation) {
            containingDeclarationSymbol = markedSymbol
        }
        val ownedMarked = buildClassCopy(marked) {
            symbol = markedSymbol
            annotations.clear()
            annotations += ownedAnnotation
        }
        val original = assertIs<CfirConstructor>(fixture.context.declCache[TAG_INIT])
        val ownedConstructorSymbol = CfirConstructorSymbol(original.symbol.callableId)
        val owned = buildConstructorCopy(original) {
            symbol = ownedConstructorSymbol
            valueParameters.clear()
            original.valueParameters.forEach { parameter ->
                valueParameters += buildValueParameterCopy(parameter) {
                    this.symbol = CfirValueParameterSymbol(parameter.symbol.callableId)
                    containingDeclarationSymbol = ownedConstructorSymbol
                }
            }
        }
        val relation = assertIs<CfirInterface>(fixture.context.declCache[RELATION])
        val relationSymbol = CfirInterfaceSymbol(relation.symbol.classId)
        val originalTypeParameter = assertIs<CfirTypeParameter>(relation.typeParameters.single())
        val ownedTypeParameter = buildTypeParameterCopy(originalTypeParameter) {
            this.symbol = CfirTypeParameterSymbol()
            containingDeclarationSymbol = relationSymbol
        }
        val ownedRelation = buildInterfaceCopy(relation) {
            this.symbol = relationSymbol
            typeParameters.clear()
            typeParameters += ownedTypeParameter
        }
        val guard = R38ExportPreparationGuard(original.moduleData.session, fixture.provider)
        assertSame(org.cangnova.cangjie.cfir.CfirContentSource.Owned, owned.contentSource)
        assertSame(org.cangnova.cangjie.cfir.CfirContentSource.Owned, ownedTypeParameter.contentSource)
        guard.assertHeaderReady(ownedMarked)
        guard.assertHeaderReady(owned)
        guard.assertHeaderReady(ownedRelation)
        assertSame(ownedMarked, markedSymbol.cfir)
        assertSame(ownedAnnotation, ownedMarked.annotations.single())
        assertSame(markedSymbol, ownedAnnotation.containingDeclarationSymbol)
        assertSame(originalAnnotation.typeRef, ownedAnnotation.typeRef)
        assertSame(originalAnnotation.calleeReference, ownedAnnotation.calleeReference)
        assertSame(originalAnnotation.argumentView, ownedAnnotation.argumentView)
        assertSame(owned, ownedConstructorSymbol.cfir)
        assertSame(original.returnTypeRef, owned.returnTypeRef)
        assertTrue(owned.annotations.isEmpty())
        assertTrue(owned.typeParameters.isEmpty())
        owned.valueParameters.forEachIndexed { index, parameter ->
            assertSame(parameter, parameter.symbol.cfir)
            assertSame(ownedConstructorSymbol, parameter.containingDeclarationSymbol)
            assertSame(original.valueParameters[index].returnTypeRef, parameter.returnTypeRef)
            assertSame(original.valueParameters[index].defaultValue, parameter.defaultValue)
            assertTrue(parameter.annotations.isEmpty())
        }
        assertNull(owned.valueParameters[0].defaultValue)
        val rank = owned.valueParameters[1]
        val default = assertIs<CfirLiteralExpression>(rank.defaultValue)
        assertEquals("19", default.value)
        assertSame(ownedTypeParameter, ownedRelation.typeParameters.single())
        assertSame(ownedTypeParameter, ownedTypeParameter.symbol.cfir)
        assertSame(relationSymbol, ownedTypeParameter.containingDeclarationSymbol)
        assertSame(originalTypeParameter.bounds.single(), ownedTypeParameter.bounds.single())

        rank.ownedGraphAnnotationsUnselected = true
        val failure = assertFailsWith<IllegalStateException> { guard.assertHeaderReady(owned) }
        assertEquals("Owned analysis requires explicitly materialized annotation content", failure.message)
        assertSame(default, rank.defaultValue)
        assertTrue(rank.annotations.isEmpty())
        assertFalse(original.valueParameters[1].ownedGraphAnnotationsUnselected == true)
        rank.ownedGraphAnnotationsUnselected = null
        guard.assertHeaderReady(owned)
        assertSame(default, rank.defaultValue)
    }

    /** public API 自己保护 capture 的第一次成员域验证；不借用 testguard 的外层只读 fence。 */
    @Test
    fun captureDomainValidationRejectsOriginalOwnerHeaderCompletionBeforeMaterialization(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val owner = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val source = assertIs<CfirImportedDeclarationHeaderSource>(owner.contentSource)
        owner.moduleData.session.register(CfirProvider::class, CfirLibrarySessionProvider(provider))
        assertTrue(owner.symbol.isBound)
        assertSame(owner, owner.symbol.cfir)
        val roots = listOf<CfirDeclaration>(owner)
        val originalMembers = java.util.IdentityHashMap<CfirDeclaration, List<CfirDeclaration>>()
        var completeDuringCapture = false
        var completionAttempts = 0
        var returnedAfterCompletion = false
        val members: (CfirDeclaration) -> List<CfirDeclaration> = { declaration ->
            val input = originalMembers.getOrPut(declaration) { r38PhysicalMembers(declaration) }
            if (completeDuringCapture && declaration === owner) {
                completionAttempts++
                source.completeHeader(owner)
                returnedAfterCompletion = true
            }
            input
        }
        val prepared = CfirExportAnalysisInputPreparation.prepare(emptyList(), roots, members)
        assertEquals(0, completionAttempts)
        assertSame(owner.declarations, originalMembers.getValue(owner))
        val publications = java.util.IdentityHashMap<CfirImportedDeclarationHeaderSource,
            org.cangnova.cangjie.cfir.CfirPublishedContentSnapshot>()
        prepared.declarations.forEach { declaration ->
            val contentOwner = assertIs<CfirImportedDeclarationHeaderSource>(declaration.contentSource)
            publications[contentOwner] = contentOwner.snapshot()
            assertIs<org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Complete>(contentOwner.snapshot().annotations(declaration))
        }
        // 同一准备产品先正常 capture，证明负控输入本身已完备且真实 owner 可被消费。
        val normal = CfirExportAnalysis.analyze(emptyList(), roots, members, preparedInput = prepared)
        normal.validateSourceUnchanged()
        prepared.declarations.forEach { declaration -> assertTrue(normal.capturedDeclarations().any { it === declaration }) }

        completeDuringCapture = true
        var failedCapture: CfirDeclarationExportAnalysis? = null
        val failure = assertFailsWith<IllegalStateException> {
            failedCapture = CfirExportAnalysis.analyze(emptyList(), roots, members, preparedInput = prepared)
        }
        assertEquals(1, completionAttempts)
        assertFalse(returnedAfterCompletion)
        assertNull(failedCapture)
        // 精确拒绝原因来自原 materialize 的事务入口，排除 wrongContext/域漂移造成的伪负控。
        assertEquals("Imported content materialization is forbidden in a read-only input region", failure.message)
        // internal 成员在实际 JVM ABI 中带模块后缀，栈帧须按真实入口名核验。
        assertTrue(failure.stackTrace.any {
            it.className == CfirDeserializationContext::class.java.name &&
                it.methodName == "materialize" + '$' + "cfir_serialization"
        })
        assertTrue(failure.stackTrace.any {
            it.className.endsWith("CfirExportAnalysisInputPreparation" + '$' + "Domain") && it.methodName == "validate"
        })
        publications.forEach { (contentOwner, publication) -> assertSame(publication, contentOwner.snapshot()) }
        originalMembers.forEach { (declaration, input) -> assertSame(input, r38PhysicalMembers(declaration)) }
        assertSame(source, owner.contentSource)
        assertSame(owner, owner.symbol.cfir)

        // 拒绝没有材料化/发布新代，也没有损坏原输入；关闭负控后仍使用同一个 prepared。
        completeDuringCapture = false
        normal.validateSourceUnchanged()
        val next = CfirExportAnalysis.analyze(emptyList(), roots, members, preparedInput = prepared)
        next.validateSourceUnchanged()
        assertEquals(1, completionAttempts)
        publications.forEach { (contentOwner, publication) -> assertSame(publication, contentOwner.snapshot()) }
    }

    /** initializer 授权与 body 授权分开；不允许一次变化后重抓输入接受新一代。 */
    @Test
    fun borrowedInitializerCompletionInvalidatesTheOriginalPreparedCapture(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val tag = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 2))
        val guard = R38ExportPreparationGuard(tag.moduleData.session, provider)
        val roots = listOf<org.cangnova.cangjie.cfir.declarations.CfirDeclaration>(tag)
        val prepared = org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputPreparation.prepare(
            emptyList(), roots, ::r38PhysicalMembers)
        guard.observeOwners(prepared.declarations)
        val stamp = tag.declarations.filterIsInstance<CfirFieldVariable>().single()
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        assertNull(stamp.initializer)
        val snapshot = guard.readOnly {
            org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysis.analyze(
                emptyList(), roots, ::r38PhysicalMembers, preparedInput = prepared)
        }
        val initializer = assertNotNull(provider.sourceInitializerOf(stamp))
        assertSame(initializer, stamp.initializer)
        assertSame(stamp, provider.deserializeCjoDeclaration(path, "r38.header", 5))
        assertNull(constructor.body)
        // 公开 SOURCE 内容接口仍拒绝 borrowed owner；旧冻结输入必须报告显式内容升级。
        assertFailsWith<IllegalStateException> { snapshot.initializerOf(stamp) }
        guard.readOnly { assertFailsWith<IllegalStateException> { snapshot.validateSourceUnchanged() } }
    }

    /** 原 provider 的 canonical SOURCE、normal default、显式 initializer 产生三代真实 alias 产品。 */
    @Test
    fun successfulSourceGraphHistoryRetainsEveryGenerationAndItsOriginalProducts(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val marked = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val first = assertNotNull(provider.sourceExportSnapshotOf(marked, includeContent = true))
        val g0 = assertNotNull(first.graph)
        val owner = assertIs<CjoSourceGraphPublicationOwner>(assertIs<CfirSourceGraphProvenance.Published>(g0.provenance).owner)
        assertSame<Any>(marked.contentSource, owner)
        assertSame(owner.binderIdentity, first.binderIdentity)
        val tag = assertIs<CfirClass>(first.declarations.getValue(2))
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        val rank = constructor.valueParameters.single()
        val stamp = tag.declarations.filterIsInstance<CfirFieldVariable>().single()
        assertNull(rank.defaultValue)
        assertNull(stamp.initializer)
        val rankSlot = g0.defaults.getValue(rank)
        val stampSlot = g0.initializers.getValue(stamp)
        assertTrue(rankSlot !== stampSlot)
        val savedFirst = SourcePublicationSnapshot(first)

        assertIs<CfirImportedDeclarationHeaderSource>(tag.contentSource).completeHeader(tag)
        val default = assertIs<CfirLiteralExpression>(rank.defaultValue)
        assertEquals("19", default.value)
        val second = assertNotNull(provider.completedSourceExportSnapshotOf(marked, includeContent = true))
        val g1 = assertNotNull(second.graph)
        assertTrue(g0 !== g1, "真实 default 普通节点必须增加 aliases，不能用 token 变化冒充 graph 升级")
        assertTrue(first.publicationIdentity !== second.publicationIdentity)
        assertFalse(g0.containsOrigin(default))
        assertSame(rankSlot, g1.expressionOf(default))
        assertSame(g1, second.finalPublishedGraph(g0))
        assertSame(g1, second.finalPublishedGraph(g1))
        assertAliasProductsUnchanged(g0, g1)
        savedFirst.assertUnchanged()
        val savedSecond = SourcePublicationSnapshot(second)
        val completedDefault = assertIs<org.cangnova.cangjie.cfir.CfirContentSource.Published>(rank.contentSource)
            .snapshot().defaultValue(rank)

        val initializer = assertIs<CfirLiteralExpression>(provider.sourceInitializerOf(stamp))
        assertSame(initializer, stamp.initializer)
        assertEquals("19", initializer.value)
        val third = assertNotNull(provider.completedSourceExportSnapshotOf(marked, includeContent = true))
        val g2 = assertNotNull(third.graph)
        assertTrue(g1 !== g2, "显式 initializer 的普通节点必须产生第二次真实 graph 升级")
        assertTrue(second.publicationIdentity !== third.publicationIdentity)
        assertFalse(g0.containsOrigin(initializer))
        assertFalse(g1.containsOrigin(initializer))
        assertSame(stampSlot, g2.expressionOf(initializer))
        assertSame(rankSlot, g2.expressionOf(default))
        listOf(g0, g1, g2).forEach { assertSame(g2, third.finalPublishedGraph(it)) }
        assertAliasProductsUnchanged(g0, g2)
        assertAliasProductsUnchanged(g1, g2)
        assertSame(default, rank.defaultValue)
        assertSame(completedDefault, assertIs<org.cangnova.cangjie.cfir.CfirContentSource.Published>(rank.contentSource)
            .snapshot().defaultValue(rank))
        assertNull(constructor.body)
        savedFirst.assertUnchanged()
        savedSecond.assertUnchanged()
        assertFalse(first.graphPublications.containsKey(g1))
        assertFalse(first.graphPublications.containsKey(g2))
        assertFalse(second.graphPublications.containsKey(g2))
        val inputs = owner.withReadOnlyContent {
            CjoExportSourceSnapshots.completedInputs(emptyList(), true, listOf(g0, g1, g2), listOf(marked, tag))
        }
        assertSame(g2, inputs.graphs.single())
        assertSame(third.publicationIdentity, inputs.snapshots.single().publicationIdentity)
        inputs.validateUnchanged()
    }

    /** fence 正控证明被动 API 不进入 materialize；主动 API 负控必须被同一原 owner 拒绝。 */
    @Test
    fun completedSourceSnapshotReadsUnderOriginalFenceWithoutMaterializationOrTokenRefresh(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val marked = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val old = assertNotNull(provider.sourceExportSnapshotOf(marked, includeContent = false))
        val graph = assertNotNull(old.graph)
        val owner = assertIs<CjoSourceGraphPublicationOwner>(marked.contentSource)
        val content = assertIs<CfirImportedDeclarationHeaderSource>(marked.contentSource).snapshot()
        val saved = SourcePublicationSnapshot(old)
        owner.withReadOnlyContent {
            repeat(3) {
                val next = assertNotNull(provider.completedSourceExportSnapshotOf(marked, includeContent = false))
                assertSame(old.publicationIdentity, next.publicationIdentity)
                assertSame(old.graphPublications, next.graphPublications)
                assertSame(graph, next.graph)
                assertSame(old.publicationIdentity, owner.completedSnapshotOf(graph).publicationIdentity)
                owner.requirePublicationUnchanged(old.publicationIdentity)
                assertSame(content, assertIs<CfirImportedDeclarationHeaderSource>(marked.contentSource).snapshot())
            }
            val failure = assertFailsWith<IllegalStateException> {
                provider.sourceExportSnapshotOf(marked, includeContent = false)
            }
            assertEquals("Imported content materialization is forbidden in a read-only input region", failure.message)
            assertSame(old.publicationIdentity, owner.currentPublicationIdentity())
        }
        saved.assertUnchanged()
        val tag = assertIs<CfirClass>(old.declarations.getValue(2))
        assertIs<CfirImportedDeclarationHeaderSource>(tag.contentSource).completeHeader(tag)
        assertTrue(old.publicationIdentity !== owner.currentPublicationIdentity())
        assertFailsWith<IllegalStateException> { owner.requirePublicationUnchanged(old.publicationIdentity) }
        saved.assertUnchanged()
    }

    /** 空包没有声明 content owner 可供枚举；独立 Work/Analysis 必须从真实 Published graph 建立 fence。 */
    @Test
    fun emptyPublishedSourceGraphProtectsOriginalContextInIndependentWorkAndAnalysisConsumers(@TempDir root: Path) {
        val path = CjoPackageWriter.write(root.resolve("r41.empty.cjo"), CjoPackageMetadata(
            "r41.empty", "r41-empty", schemaProfile = CjoSchemaProfile.OFFICIAL_CJMP,
            allFiles = listOf("empty.cj"),
        )).toAbsolutePath().normalize()
        val manager = CjoManager(CjoSearchPath(additionalLibrarySearchPaths = listOf(root.toFile()), envProvider = { null }),
            CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT))
        val loaded = assertNotNull(manager.loadPackageSnapshot("r41.empty"))
        assertSame(loaded, manager.loadedPackageSnapshot(path))
        assertEquals(path, loaded.sourcePath)
        assertEquals(0, loaded.pkg.allDeclsLength)
        assertEquals(0, loaded.pkg.allTypesLength)
        assertEquals(0, loaded.pkg.allExprsLength)
        val module = Module()
        val binding = bindCjoFixture(module, manager, setOf(root))
        val context = binding.contextForSnapshot(loaded, CjoDeserializationMode.FULL)
        // 只由原 loader 的成功根事务生产图和 membership，不构造 Published Builder 或替代 owner。
        val graph = CfirSourceGraphLoader(context).load().graph
        val owner = assertIs<CjoSourceGraphPublicationOwner>(assertIs<CfirSourceGraphProvenance.Published>(graph.provenance).owner)
        assertSame<Any>(context.publishedContentSource, owner)
        assertSame(graph, assertNotNull(context.completedSourceGraph).graph)
        assertTrue(context.declCache.isEmpty())
        assertTrue(context.typeCache.isEmpty())
        assertTrue(graph.expressions.isEmpty())
        assertTrue(graph.borrowedExpressions.isEmpty())
        assertTrue(graph.declarationOwners.isEmpty())
        assertTrue(graph.generatedDeclarations.isEmpty())
        assertTrue(graph.functionContexts.isEmpty())
        assertTrue(graph.functionHeaders.isEmpty())
        assertTrue(graph.functionBodies.isEmpty())
        assertTrue(graph.initializers.isEmpty())
        assertTrue(graph.defaults.isEmpty())
        assertTrue(graph.annotations.isEmpty())
        val snapshot = context.sourceExportSnapshot(loaded, includeContent = true)
        assertSame(loaded, snapshot.source)
        assertSame(graph, snapshot.finalPublishedGraph(graph))
        assertSame(snapshot.publicationIdentity, owner.completedSnapshotOf(graph).publicationIdentity)
        val saved = SourcePublicationSnapshot(snapshot)
        val content = context.publishedContentSource.snapshot()
        val graphs = listOf(graph)
        val work = CfirExportAnalysisInputPreparation.Work(emptyList(), emptyList(), ::r38PhysicalMembers)
        work.complete(canonicalSources = graphs)
        assertTrue(work.declarations.isEmpty(), "空 graph 的 fence 不能依赖声明 inventory")
        var attempts = 0
        var materializationActions = 0
        val workFailure = assertFailsWith<IllegalStateException> {
            work.withReadOnlyInput {
                attempts++
                context.materialize { materializationActions++ }
            }
        }
        assertEquals("Imported content materialization is forbidden in a read-only input region", workFailure.message)
        assertEquals(1, attempts)
        assertEquals(0, materializationActions)
        owner.requirePublicationUnchanged(snapshot.publicationIdentity)
        val prepared = work.freeze()
        assertTrue(prepared.declarations.isEmpty())
        val analysis = CfirExportAnalysis.analyze(emptyList(), emptyList(), ::r38PhysicalMembers,
            canonicalSources = graphs, preparedInput = prepared)
        assertTrue(analysis.capturedDeclarations().isEmpty())
        assertTrue(analysis.hasCanonicalSource)
        assertSame(graph, analysis.canonicalSourceGraphs().single())
        // 唯一外层是公开 consumer 能力；没有 producer 或 test 的 owner.withReadOnlyContent。
        repeat(2) {
            val failure = assertFailsWith<IllegalStateException> {
                analysis.withReadOnlyInput {
                    assertSame(snapshot.publicationIdentity, owner.completedSnapshotOf(graph).publicationIdentity)
                    attempts++
                    context.materialize { materializationActions++ }
                }
            }
            assertEquals("Imported content materialization is forbidden in a read-only input region", failure.message)
            assertTrue(failure.stackTrace.any {
                it.className == CfirDeserializationContext::class.java.name && it.methodName.startsWith("materialize")
            })
            assertEquals(0, materializationActions, "必须在原 materialize 入口拒绝，不能执行 action 后再报告漂移")
            owner.requirePublicationUnchanged(snapshot.publicationIdentity)
            assertSame(content, context.publishedContentSource.snapshot())
            assertSame(snapshot.graphPublications, owner.completedSnapshotOf(graph).graphPublications)
            saved.assertUnchanged()
            analysis.validateSourceUnchanged()
        }
        assertEquals(3, attempts)
        assertSame(snapshot.publicationIdentity, owner.currentPublicationIdentity())
        assertSame(graph, analysis.canonicalSourceGraphs().single())
    }

    /** 公共变体沿用 Published 身份和全部记录，却没有原 context 的成功发布资格。 */
    @Test
    fun externalOriginAliasVariantKeepsPublishedMarkerButCannotEnterSuccessfulHistory(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val marked = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val snapshot = assertNotNull(provider.sourceExportSnapshotOf(marked, includeContent = false))
        val graph = assertNotNull(snapshot.graph)
        val owner = assertIs<CjoSourceGraphPublicationOwner>(marked.contentSource)
        val parameter = graph.defaults.keys.single()
        val identity = graph.defaults.getValue(parameter)
        // 实际已绑定声明是合法 CfirElement；仅作为外部新增 origin，不冒充普通节点生产。
        assertFalse(graph.containsOrigin(marked))
        val external = graph.withOriginAliases(mapOf(marked to identity))
        assertTrue(external !== graph)
        assertSame(graph.provenance, external.provenance)
        assertSame(owner, assertIs<CfirSourceGraphProvenance.Published>(external.provenance).owner)
        assertAliasProductsUnchanged(graph, external)
        assertFalse(snapshot.graphPublications.containsKey(external))
        owner.withReadOnlyContent {
            assertSame(graph, owner.completedSnapshotOf(graph).graph)
            val failure = assertFailsWith<IllegalStateException> { owner.completedSnapshotOf(external) }
            assertEquals("SOURCE graph was not successfully published by its actual context", failure.message)
            assertFailsWith<IllegalStateException> { snapshot.finalPublishedGraph(external) }
            assertFailsWith<IllegalStateException> {
                CjoExportSourceSnapshots.completedInputs(emptyList(), false, listOf(external), emptyList())
            }
            owner.requirePublicationUnchanged(snapshot.publicationIdentity)
        }
        assertFalse(graph.containsOrigin(marked))
        assertSame(identity, external.expressionOf(marked))
        assertSame(snapshot.graphPublications, owner.completedSnapshotOf(graph).graphPublications)
    }

    /** 同名同索引的另一真实 binder 和新 symbol copy 都不能被原 provider 被动认领。 */
    @Test
    fun completedSourceSnapshotRejectsForeignOwnerAndDeclarationCopy(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root.resolve("original"))
        val (otherProvider, otherPath) = exportPreparationProvider(root.resolve("other"))
        val marked = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 0))
        val other = assertIs<CfirClass>(otherProvider.deserializeCjoDeclaration(otherPath, "r38.header", 0))
        val snapshot = assertNotNull(provider.sourceExportSnapshotOf(marked, includeContent = false))
        val otherSnapshot = assertNotNull(otherProvider.sourceExportSnapshotOf(other, includeContent = false))
        val owner = assertIs<CjoSourceGraphPublicationOwner>(marked.contentSource)
        val otherOwner = assertIs<CjoSourceGraphPublicationOwner>(other.contentSource)
        val graph = assertNotNull(snapshot.graph)
        assertTrue(owner !== otherOwner)
        assertTrue(snapshot.binderIdentity !== otherSnapshot.binderIdentity)
        val copy = buildClassCopy(marked) { symbol = CfirClassSymbol(marked.symbol.classId) }
        assertSame(copy, copy.symbol.cfir)
        assertSame(marked, marked.symbol.cfir)
        owner.withReadOnlyContent {
            otherOwner.withReadOnlyContent {
                assertNull(provider.completedSourceExportSnapshotOf(other, includeContent = false))
                assertNull(otherProvider.completedSourceExportSnapshotOf(marked, includeContent = false))
                assertNull(provider.completedSourceExportSnapshotOf(copy, includeContent = false))
                val failure = assertFailsWith<IllegalStateException> { otherOwner.completedSnapshotOf(graph) }
                assertEquals("SOURCE graph belongs to a different publication owner", failure.message)
                assertFailsWith<IllegalStateException> { otherSnapshot.finalPublishedGraph(graph) }
                owner.requirePublicationUnchanged(snapshot.publicationIdentity)
                otherOwner.requirePublicationUnchanged(otherSnapshot.publicationIdentity)
            }
        }
        assertSame(graph, owner.completedSnapshotOf(graph).graph)
    }

    /** 本地非空 Owned default 图按自身身份保留，不被同包 Published history 替换或认领。 */
    @Test
    fun completedPublicationAssemblyPreservesIndependentOwnedDefaultGraph(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root)
        val tag = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 2))
        val snapshot = assertNotNull(provider.sourceExportSnapshotOf(tag, includeContent = false))
        assertIs<CfirImportedDeclarationHeaderSource>(tag.contentSource).completeHeader(tag)
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        val ownedConstructorSymbol = CfirConstructorSymbol(constructor.symbol.callableId)
        val parameter = constructor.valueParameters.single()
        val literal = buildLiteralExpressionCopy(assertIs<CfirLiteralExpression>(parameter.defaultValue)) {}
        val owned = buildConstructorCopy(constructor) {
            symbol = ownedConstructorSymbol
            valueParameters.clear()
            valueParameters += buildValueParameterCopy(parameter) {
                symbol = CfirValueParameterSymbol(parameter.symbol.callableId)
                containingDeclarationSymbol = ownedConstructorSymbol
                defaultValue = literal
            }
        }
        val ownedParameter = owned.valueParameters.single()
        assertSame(org.cangnova.cangjie.cfir.CfirContentSource.Owned, ownedParameter.contentSource)
        val builder = CfirSourceGraph.Builder()
        val identity = builder.reserve(literal)
        val originalGraph = assertNotNull(snapshot.graph)
        builder.fill(identity, originalGraph.expression(originalGraph.defaults.getValue(parameter)).copy(context = ownedParameter))
        builder.default(ownedParameter, identity)
        val ownedGraph = builder.finish()
        val owner = assertIs<CjoSourceGraphPublicationOwner>(tag.contentSource)
        val current = owner.completedSnapshotOf(originalGraph)
        val inputs = owner.withReadOnlyContent {
            CjoExportSourceSnapshots.completedInputs(emptyList(), false, listOf(ownedGraph, originalGraph), listOf(tag))
        }
        assertEquals(2, inputs.graphs.size)
        assertSame(ownedGraph, inputs.graphs[0])
        assertSame(current.graph, inputs.graphs[1])
        assertSame(CfirSourceGraphProvenance.Owned, ownedGraph.provenance)
        assertSame(identity, ownedGraph.defaults.getValue(ownedParameter))
        assertSame(identity, ownedGraph.expressionOf(literal))
        assertFalse(current.graphPublications.containsKey(ownedGraph))
        assertFailsWith<IllegalStateException> { owner.completedSnapshotOf(ownedGraph) }
        inputs.validateUnchanged()
    }

    /** 损坏 literal 在实际 Reader 中失败；已完成 header 图和 history 不登记失败 initializer 图。 */
    @Test
    fun failingOriginalProviderInitializerRootDoesNotPublishGraphOrChangeOldPublication(@TempDir root: Path) {
        val (provider, path) = exportPreparationProvider(root, invalidInitializerLiteral = true)
        val tag = assertIs<CfirClass>(provider.deserializeCjoDeclaration(path, "r38.header", 2))
        val snapshot = assertNotNull(provider.sourceExportSnapshotOf(tag, includeContent = false))
        val graph = assertNotNull(snapshot.graph)
        val owner = assertIs<CjoSourceGraphPublicationOwner>(tag.contentSource)
        val contentOwner = assertIs<CfirImportedDeclarationHeaderSource>(tag.contentSource)
        val content = contentOwner.snapshot()
        val stamp = tag.declarations.filterIsInstance<CfirFieldVariable>().single()
        val field = FieldSnapshot(stamp)
        val saved = SourcePublicationSnapshot(snapshot)
        assertNull(stamp.initializer)
        assertFalse(graph.initializers.containsKey(stamp))
        repeat(2) {
            val failure = assertFailsWith<IllegalArgumentException> { provider.sourceInitializerOf(stamp) }
            assertTrue(failure.stackTrace.any { it.className.contains("CfirBodyDeserializer") && it.methodName == "expression" })
            assertTrue(failure.stackTrace.any { it.className == CfirDeserializationContext::class.java.name && it.methodName.startsWith("materialize") })
            val next = assertNotNull(provider.completedSourceExportSnapshotOf(tag, includeContent = false))
            assertSame(snapshot.publicationIdentity, next.publicationIdentity)
            assertSame(snapshot.graphPublications, next.graphPublications)
            assertSame(snapshot.declarations, next.declarations)
            assertSame(snapshot.types, next.types)
            assertSame(snapshot.headers, next.headers)
            assertSame(snapshot.positions, next.positions)
            assertSame(snapshot.constants, next.constants)
            assertSame(snapshot.constantRoots, next.constantRoots)
            assertSame(graph, next.graph)
            assertSame(content, contentOwner.snapshot())
            owner.requirePublicationUnchanged(snapshot.publicationIdentity)
            field.assertUnchanged()
            saved.assertUnchanged()
        }
    }

    /** aliases 只增加 origin；全部保存槽和 record 容器必须是原完成对象。 */
    private fun assertAliasProductsUnchanged(original: CfirSourceGraph, successor: CfirSourceGraph) {
        assertSame(original.provenance, successor.provenance)
        assertSame(original.expressions, successor.expressions)
        assertSame(original.borrowedExpressions, successor.borrowedExpressions)
        assertSame(original.functionBodies, successor.functionBodies)
        assertSame(original.functionHeaders, successor.functionHeaders)
        assertSame(original.initializers, successor.initializers)
        assertSame(original.defaults, successor.defaults)
        assertSame(original.declarationPatterns, successor.declarationPatterns)
        assertSame(original.generatedDeclarations, successor.generatedDeclarations)
        assertSame(original.annotationPlans, successor.annotationPlans)
        assertSame(original.inheritedTypeReferences, successor.inheritedTypeReferences)
        assertSame(original.declarationOwners, successor.declarationOwners)
        assertSame(original.functionContexts, successor.functionContexts)
        assertSame(original.annotations, successor.annotations)
        assertSame(original.constantValues, successor.constantValues)
        assertSame(original.unloadedFunctionBodies, successor.unloadedFunctionBodies)
        original.expressions.forEach { (identity, record) -> assertSame(record, successor.expression(identity)) }
        original.borrowedExpressions.forEach { (identity, record) -> assertSame(record, successor.expression(identity)) }
    }

    /** 记录旧捕获目录的 entries，防止后续根事务原地重定向旧 history 或保存事实。 */
    private class SourcePublicationSnapshot(private val snapshot: CjoSourceExportSnapshot) {
        private val token = snapshot.publicationIdentity
        private val graph = assertNotNull(snapshot.graph)
        private val history = snapshot.graphPublications.entries.map { it.key to it.value }
        private val declarations = snapshot.declarations.entries.map { it.key to it.value }
        private val types = snapshot.types.entries.map { it.key to it.value }
        private val headers = snapshot.headers.entries.map { it.key to it.value }
        private val positions = snapshot.positions.entries.map { it.key to it.value }
        private val constants = snapshot.constants.entries.map { it.key to it.value }
        private val roots = snapshot.constantRoots.entries.map { it.key to it.value }

        fun assertUnchanged() {
            assertSame(token, snapshot.publicationIdentity)
            assertSame(graph, snapshot.graph)
            assertEquals(history.size, snapshot.graphPublications.size)
            history.forEach { (original, final) -> assertSame(final, snapshot.finalPublishedGraph(original)) }
            assertEntriesUnchanged(declarations, snapshot.declarations)
            assertEntriesUnchanged(types, snapshot.types)
            assertEntriesUnchanged(headers, snapshot.headers)
            assertEntriesUnchanged(positions, snapshot.positions)
            assertEntriesUnchanged(constants, snapshot.constants)
            assertEntriesUnchanged(roots, snapshot.constantRoots)
        }

        private fun <K, V> assertEntriesUnchanged(entries: List<Pair<K, V>>, actual: Map<K, V>) {
            assertEquals(entries.size, actual.size)
            entries.forEach { (key, value) -> assertSame(value, actual.getValue(key)) }
        }
    }

    /** 复用本类合法 const ctor/default/Block 格式；使用本包 Tag 和 Int64，不构造 std.core/Any。 */
    private fun exportPreparationProvider(root: Path, invalidInitializerLiteral: Boolean = false): Pair<CfirDeserializedSymbolProvider, Path> {
        val seed = CjoPackageMetadata(
            "r38.header", "r38-header", schemaProfile = CjoSchemaProfile.OFFICIAL_CJMP,
            allFiles = listOf("header.cj"),
            declarations = listOf(
                CjoPackageDeclaration("Marked", DeclKind.ClassDecl, type = 2u, attributes = flags(Attribute.PUBLIC),
                    info = CjoClassInfo(body = listOf(2u)), annotations = listOf(CjoAnnotationMetadata(
                        AnnoKind.Custom, "Tag", target = CjoAnnotationTargetMetadata(PackageIndex.CURRENT.value, index = 4u)))),
                constructor(3u, 2u, 2u),
                CjoPackageDeclaration("Tag", DeclKind.ClassDecl, type = 4u,
                    attributes = flags(Attribute.PUBLIC, Attribute.FROM_COMMON_PART),
                    info = CjoClassInfo(body = listOf(4u, 6u), isAnnotation = true, annotationTargets = 0xffu)),
                constructor(5u, 4u, 3u, listOf(5u), isConst = true),
                parameter("rank", 1u, 1u),
                field("stamp", 4u),
            ),
            types = listOf(CjoTypeMetadata(TypeKind.Int64), nominal(TypeKind.Class, 1u),
                functionType(emptyList(), 2u), nominal(TypeKind.Class, 3u),
                functionType(listOf(1u), 4u), CjoTypeMetadata(TypeKind.Unit)),
            expressions = listOf(integer(),
                CjoExpressionMetadata(ExprKind.Block, type = 6u,
                    additionalInfo = CjoAdditionalExpressionInfoMetadata.Block(listOf(false))),
                CjoExpressionMetadata(ExprKind.Block, type = 6u,
                    additionalInfo = CjoAdditionalExpressionInfoMetadata.Block(listOf(false))),
                integer()),
        )
        // 独立负控只损坏 Bool 文本；保留非零 initializer 和所有正确 ctor/default/Block 槽。
        val input = if (invalidInitializerLiteral) seed.copy(
            declarations = seed.declarations.mapIndexed { index, declaration ->
                if (index == 5) declaration.copy(type = 7u) else declaration
            },
            types = seed.types + CjoTypeMetadata(TypeKind.Bool),
            expressions = seed.expressions.dropLast(1) + CjoExpressionMetadata(ExprKind.LitConstExpr, type = 7u,
                literal = CjoLiteralExpressionMetadata("invalid-bool", LitConstKind.Bool)),
        ) else seed
        val path = CjoPackageWriter.write(root.resolve("r38.header.cjo"), input).toAbsolutePath().normalize()
        val manager = CjoManager(CjoSearchPath(additionalLibrarySearchPaths = listOf(root.toFile()), envProvider = { null }),
            CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT))
        val module = Module()
        module.session.register(org.cangnova.cangjie.cfir.types.TypeComponents::class,
            org.cangnova.cangjie.cfir.types.TypeComponents(module.session))
        val provider = CfirDeserializedSymbolProvider(
            module.session, manager, CfirCangJieScopeProvider(), module,
            moduleDataProvider = cjoFixtureModuleDataProvider(module, setOf(root)),
        )
        module.session.register(CfirSymbolProvider::class, provider)
        module.session.register(org.cangnova.cangjie.cfir.source.CfirImportedSourceGraphProvider::class, provider)
        return provider to path
    }

    /** metadata 与 normal 各自提交；normal 根显式消费原 ctor/default 和本 case 的 initializer 槽。 */
    private fun loadMarked(context: CfirDeserializationContext, typeFirst: Boolean, message: Message): CfirClass {
        val first = if (typeFirst) CfirTypeDeserializer(context).deserializeType(2) else null
        val marked = context.materialize {
            val reader = context.createDeclDeserializer()
            val marked = assertIs<CfirClass>(reader.deserializeDecl(MARKED))
            reader.deserializeDecl(TAG)
            reader.deserializeParameterDefaults(listOf(MESSAGE, RANK))
            reader.deserializeVariableInitializer(STAMP)
            if (message != Message.EXPLICIT_INTEGER) reader.deserializeVariableInitializer(LENGTH)
            marked
        }
        if (typeFirst) assertSame(first, context.typeCache[2])
        assertSame(marked, context.declCache[MARKED])
        return marked
    }

    private fun assertAnnotation(context: CfirDeserializationContext, marked: CfirClass, message: Message) {
        val tag = assertIs<CfirClass>(context.declCache[TAG])
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        assertSame(constructor, context.declCache[TAG_INIT])
        assertEquals(tag.symbol.classId, constructor.symbol.callableId.classId)
        assertEquals(tag.symbol.classId, assertIs<ConeClassLikeType>(constructor.returnTypeRef.coneType).classId)
        val call = assertIs<CfirAnnotationCall>(marked.annotations.single())
        assertSame(marked.symbol, call.containingDeclarationSymbol)
        assertSame(constructor.symbol, assertIs<CfirResolvedNamedReference>(call.calleeReference).resolvedSymbol)
        assertEquals(tag.symbol.classId, call.annotationClassId)
        assertNotNull(marked.annotationInfo)
        assertTrue(assertNotNull(tag.annotationInfo).isAnnotation)
        val view = assertNotNull(call.argumentView)
        assertEquals(2, view.entries.size)
        for ((index, name) in listOf("message", "rank").withIndex()) {
            val parameter = constructor.valueParameters[index]
            assertSame(parameter, context.declCache[if (index == 0) MESSAGE else RANK])
            assertSame(constructor.symbol, parameter.containingDeclarationSymbol)
            assertDeclarationIdentity(context, if (index == 0) MESSAGE else RANK, parameter)
            assertDeclarationIdentity(context, TAG_INIT, constructor)
            val entry = view.entries.single { it.resolvedParameter === parameter }
            assertEquals(CfirAnnotationArgumentStatus.RESOLVED, entry.status)
            val fromDefault = index == 1 || message == Message.DEFAULT_STRING
            assertEquals(fromDefault, entry.isDefaultOrigin)
            val literal = assertIs<CfirLiteralExpression>(entry.constantExpression)
            if (fromDefault) {
                assertNull(entry.argument)
                assertSame(parameter.defaultValue, literal)
                assertEquals(Name.identifier(name), entry.explicitName)
            } else {
                assertSame(literal, call.argumentMapping.mapping[Name.identifier(name)])
            }
            if (index == 1 || message == Message.EXPLICIT_INTEGER) {
                assertEquals("19", literal.value)
                assertEquals(ConePrimitiveType.INT64, literal.coneTypeOrNull)
            } else {
                assertEquals("ready中😀", literal.value)
                val type = assertIs<ConeStructType>(literal.coneTypeOrNull)
                assertEquals(StdlibClassIds.String, type.classId)
                val symbol = assertIs<ConeClassLikeLookupTagWithFixedSymbol>(type.lookupTag).symbol
                assertTrue(symbol.isBound, "default/view 中的类型必须已有完整的真实 classifier")
                assertSame(context.declCache[STRING], symbol.cfir)
                assertSame(context.typeCache[6], type)
            }
        }
    }

    private fun assertStringHeaders(fixture: Fixture) {
        val context = fixture.context
        val string = assertIs<CfirStruct>(context.declCache[STRING])
        assertEquals(StdlibClassIds.String, string.symbol.classId)
        val length = assertIs<CfirFieldVariable>(context.declCache[LENGTH])
        assertSame(length, string.declarations.filterIsInstance<CfirFieldVariable>().single())
        assertEquals(string.symbol.classId, length.symbol.callableId.classId)
        assertDeclarationIdentity(context, LENGTH, length)
        val relation = assertIs<CfirInterface>(context.declCache[RELATION])
        val parameter = assertIs<CfirTypeParameter>(relation.typeParameters.single())
        assertSame(parameter, context.declCache[TYPE_PARAMETER])
        assertSame(relation.symbol, parameter.containingDeclarationSymbol)
        val self = assertIs<ConeClassLikeType>(context.typeCache[11])
        assertSame(parameter.symbol, assertIs<ConeTypeParameterType>(self.typeArguments.single().type).lookupTag.typeParameterSymbol)
        val bound = assertIs<ConeClassLikeType>(parameter.bounds.single().coneType)
        val marker = assertIs<CfirClassLikeDeclaration>(assertNotNull(fixture.markerProvider.getClassLikeSymbolByClassId(bound.classId)).cfir)
        assertSame(marker.symbol, assertIs<ConeClassLikeLookupTagWithFixedSymbol>(bound.lookupTag).symbol)
        val constraint = assertNotNull(context.genericConstraints[relation.symbol]).single()
        assertSame(parameter.symbol, assertIs<ConeTypeParameterType>(constraint.subject).lookupTag.typeParameterSymbol)
        assertSame(bound, constraint.upperBounds.single().coneType)
        val applied = assertIs<ConeClassLikeType>(string.superTypeRefs.first().coneType)
        assertSame(relation.symbol, assertIs<ConeClassLikeLookupTagWithFixedSymbol>(applied.lookupTag).symbol)
        assertSame(context.typeCache[6], applied.typeArguments.single().type)
    }

    private fun assertDeclarationIdentity(context: CfirDeserializationContext, index: Int, declaration: CfirDeclaration) {
        val path = context.sourcePath
        if (path == null) {
            assertNull(declaration.cjoDeclarationOrigin)
            assertSame(declaration.symbol, assertNotNull(context.headerRecordOrNull(index)).wireSymbol)
        } else {
            val origin = assertNotNull(declaration.cjoDeclarationOrigin)
            assertEquals(index, origin.declarationIndex)
            assertEquals(path.toString(), origin.packagePath)
        }
    }

    private fun assertCollectedEmpty(field: CfirFieldVariable) {
        val dependencies = assertIs<CjmpInitializationDependencies.Collected<*>>(field.initializationDependencies)
        assertTrue(dependencies.declarations.isEmpty(), "present-empty dependencies 不能保留 NotCollected")
    }

    /** metadata 请求不选择普通 annotation/default/initializer/body 槽，wire 中非零 default 仍不读取。 */
    private fun assertMetadataContentUnselected(
        context: CfirDeserializationContext,
        tag: CfirClass,
    ) {
        val constructor = tag.declarations.filterIsInstance<CfirConstructor>().single()
        assertNull(constructor.body)
        for (declaration in listOf(tag, constructor) + constructor.valueParameters) {
            assertSame(
                org.cangnova.cangjie.cfir.CfirPublishedAnnotations.Unselected,
                context.publishedContentSource.snapshot().annotations(declaration),
            )
        }
        constructor.valueParameters.forEach { parameter ->
            assertNull(parameter.defaultValue)
            assertNull(context.publishedContentSource.snapshot().defaultValue(parameter))
        }
        val stamp = assertIs<CfirFieldVariable>(context.declCache[STAMP])
        assertNull(stamp.initializer)
        assertNull(context.publishedContentSource.snapshot().initializer(stamp))
    }

    /** 读取实际 WORK 表和已注册 header 目录，不为 repeated roots 建立冻结图或补写计数器。 */
    private class MetadataWorkSnapshot(
        private val context: CfirDeserializationContext,
        private val requireWorkspace: Boolean = true,
    ) {
        private val declarations = context.declarations
        private val types = context.types
        private val bodies = context.bodyState
        private val snapshots = context.sourceMetadataSnapshots
        private val registry = if (requireWorkspace) context.sourceHeaderRegistry else null
        private val coordinator = context.materialization
        private val publications = reflectedList(coordinator, "publications").toList()
        private val metadataPublications = reflectedList(coordinator, "metadataPublications").toList()
        private val work =
            reflectedMap(coordinator, "completedMetadataRoots").entries.map { (owner, bindings) ->
                owner to assertIs<Map<*, *>>(bindings).entries.map { it.key to it.value }
            }

        init {
            if (requireWorkspace) {
                assertNotSame(context.declCache, declarations, "WORK 使用独立声明表，公开缓存仍属于旧图。")
                assertNotSame(context.typeCache, types, "WORK 使用独立类型表，公开缓存仍属于旧图。")
                assertNotNull(registry)
            }
        }

        fun assertUnchanged() {
            assertSame(declarations, context.declarations)
            assertSame(types, context.types)
            assertSame(bodies, context.bodyState)
            assertSame(snapshots, context.sourceMetadataSnapshots)
            if (requireWorkspace) assertSame(registry, context.sourceHeaderRegistry)
            assertIdentityList(publications, reflectedList(coordinator, "publications"))
            assertIdentityList(metadataPublications, reflectedList(coordinator, "metadataPublications"))
            val currentWork = reflectedMap(coordinator, "completedMetadataRoots")
            assertEquals(work.size, currentWork.size)
            for ((owner, bindings) in work) {
                val current = assertIs<Map<*, *>>(currentWork[owner])
                assertEquals(bindings.size, current.size)
                for ((root, binding) in bindings) assertSame(binding, current[root])
            }
        }

        private fun assertIdentityList(
            expected: List<*>,
            actual: List<*>,
        ) {
            assertEquals(expected.size, actual.size, "重复 metadata 请求不能追加提交工作")
            expected.forEachIndexed { index, value -> assertSame(value, actual[index]) }
        }

        /** 共同 read 中的身份来自实际完成根的 WORK 表，公开 cache 尚未替换。 */
        fun assertDeclaration(
            index: Int,
            declaration: CfirDeclaration,
        ) {
            assertSame(declaration, declarations[index])
        }

        fun assertType(
            index: Int,
            type: org.cangnova.cangjie.cfir.types.ConeCangJieType,
        ) {
            assertSame(type, types[index])
        }
    }

    private fun assertMetadataWorkCleared(materialization: CjoDeclarationMaterialization) {
        assertTrue(reflectedMap(materialization, "completedMetadataRoots").isEmpty())
        assertTrue(reflectedMap(materialization, "metadataPublicationKeys").isEmpty())
        assertTrue(reflectedList(materialization, "metadataPublications").isEmpty())
        assertTrue(reflectedList(materialization, "publications").isEmpty())
    }

    private class RootSnapshot(
        private val context: CfirDeserializationContext,
    ) {
        val declarations = context.declCache
        val types = context.typeCache
        private val constraints = context.genericConstraints
        private val content = context.publishedContentSource.snapshot()

        fun assertUnchanged() {
            assertSame(declarations, context.declCache)
            assertSame(types, context.typeCache)
            assertSame(constraints, context.genericConstraints)
            assertSame(content, context.publishedContentSource.snapshot())
        }
    }

    /** 记录消费者已取得的字段产品；后续公开请求和失败事务均只能复用这些对象。 */
    private class FieldSnapshot(val field: CfirFieldVariable) {
        private val symbol = field.symbol
        private val status = field.status
        private val typeRef = field.returnTypeRef
        private val initializer = field.initializer
        private val dependencies = field.initializationDependencies
        private val facts = field.exportFacts
        private val annotationInfo = field.annotationInfo

        fun assertUnchanged() {
            assertSame(symbol, field.symbol)
            assertSame(status, field.status)
            assertSame(typeRef, field.returnTypeRef)
            assertSame(initializer, field.initializer)
            assertSame(dependencies, field.initializationDependencies)
            assertSame(facts, field.exportFacts)
            assertSame(annotationInfo, field.annotationInfo)
        }
    }

    /** observer 位于真实 imported FullId binder；不替代 loader，也不查询/驱动 completion queue。 */
    private class Fixture(
        val context: CfirDeserializationContext,
        val provider: CfirDeserializedSymbolProvider,
        val markerProvider: CfirDeserializedSymbolProvider,
    ) {
        var beforeMarkerHeader: (() -> Unit)? = null
    }

    private fun fixture(
        root: Path,
        message: Message,
        editableWire: Boolean = false,
        withLateNamedBody: Boolean = false,
    ): Fixture {
        val marker =
            CjoPackageMetadata(
                "lifecycle.marker",
                "lifecycle-marker",
                schemaProfile = CjoSchemaProfile.OFFICIAL_CJMP,
                allFiles = listOf("marker.cj"),
                declarations =
                    listOf(
                        CjoPackageDeclaration(
                            "Marker",
                            DeclKind.InterfaceDecl,
                            type = 1u,
                            attributes = flags(Attribute.PUBLIC),
                            exportId = "lifecycle.marker::Marker",
                            info = CjoInterfaceInfo(),
                        ),
                    ),
                types = listOf(nominal(TypeKind.Interface, 1u)),
            )
        val coreRoot = Files.createDirectories(root.resolve("core"))
        val markerRoot = Files.createDirectories(root.resolve("marker"))
        CjoPackageWriter.write(markerRoot.resolve("lifecycle.marker.cjo"), marker)
        val core = seed(message).let { if (withLateNamedBody) withLateNamedFunctionBody(it) else it }
        if (!editableWire) CjoPackageWriter.write(coreRoot.resolve("std.core.cjo"), core)
        val materialization = CjoDeclarationMaterialization()
        val policy = CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT)
        val markerManager = CjoManager(
            CjoSearchPath(additionalLibrarySearchPaths = listOf(markerRoot.toFile()), envProvider = { null }),
            policy,
            declarationMaterialization = materialization,
        )
        val markerModule = Module()
        val markerProvider = CfirDeserializedSymbolProvider(
            markerModule.session, markerManager, CfirCangJieScopeProvider(), markerModule,
            moduleDataProvider = cjoFixtureModuleDataProvider(markerModule, setOf(markerRoot)),
        )
        markerModule.session.register(CfirSymbolProvider::class, markerProvider)
        val manager = CjoManager(
            CjoSearchPath(additionalLibrarySearchPaths = listOf(coreRoot.toFile()), envProvider = { null }),
            policy,
            declarationMaterialization = materialization,
        )
        val module = Module()
        lateinit var fixture: Fixture
        val provider = CfirDeserializedSymbolProvider(
            module.session, manager, CfirCangJieScopeProvider(), module,
            moduleDataProvider = cjoFixtureModuleDataProvider(module, setOf(coreRoot)),
            importedPackageContextProvider = CjoPackageContextProvider { packageName, mode ->
                assertEquals(marker.fullPackageName, packageName)
                fixture.beforeMarkerHeader?.invoke()
                markerProvider.getOwnPackageContext(packageName, mode)
            },
        )
        module.session.register(CfirSymbolProvider::class, provider)
        val context = if (editableWire) {
            // The rollback test edits one already-warmed memory owner. Imported Marker still uses its actual snapshot.
            val pkg = Package.getRootAsPackage(java.nio.ByteBuffer.wrap(CjoPackageWriter.toByteArray(core)))
            CfirDeserializationContext(pkg, CjoPackageHeader.fromPackage(pkg), module, manager, provider).canonical()
        } else {
            assertNotNull(provider.getOwnPackageContext("std.core", CjoDeserializationMode.FULL))
        }
        fixture = Fixture(context, provider, markerProvider)
        return fixture
    }

    /**
     * @Tag[message: 19] / @Tag[message: "ready中😀"] / @Tag[]，真实目标为 const init，
     * rank!: Int64 = 19；default 分支另有 message!: Any = "ready中😀"。
     * Tag.stamp 和 String.length 都有合法 literal 初值及已知空依赖。
     * 类型引用图为 String <: Relation<String> & Marker，Relation<T> where T <: Marker。
     */
    private fun seed(message: Message): CjoPackageMetadata =
        CjoPackageMetadata(
            fullPackageName = "std.core",
            moduleName = "declaration-completion-lifecycle",
            schemaProfile = CjoSchemaProfile.OFFICIAL_CJMP,
            allFiles = listOf("completion.cj"),
            imports = listOf("lifecycle.marker"),
            declarations =
                listOf(
                    CjoPackageDeclaration(
                        "Marked",
                        DeclKind.ClassDecl,
                        type = 3u,
                        attributes = flags(Attribute.PUBLIC),
                        info = CjoClassInfo(body = listOf(2u)),
                        annotations =
                            listOf(
                                CjoAnnotationMetadata(
                                    AnnoKind.Custom,
                                    "Tag",
                                    arguments =
                                        when (message) {
                                            Message.DEFAULT_STRING -> {
                                                emptyList()
                                            }

                                            Message.EXPLICIT_STRING, Message.EXPLICIT_INTEGER -> {
                                                listOf(
                                                    CjoAnnotationArgumentMetadata("message", 8u),
                                                )
                                            }
                                        },
                                    target = CjoAnnotationTargetMetadata(PackageIndex.CURRENT.value, index = 4u),
                                ),
                            ),
                    ),
                    constructor(4u, 3u, body = 3u),
                    CjoPackageDeclaration(
                        "Tag",
                        DeclKind.ClassDecl,
                        type = 5u,
                        attributes = flags(Attribute.PUBLIC, Attribute.FROM_COMMON_PART),
                        info = CjoClassInfo(body = listOf(4u, 7u), isAnnotation = true, annotationTargets = 0xffu),
                    ),
                    constructor(6u, 5u, body = 4u, parameters = listOf(5u, 6u), isConst = true),
                    parameter("message", 2u, if (message == Message.DEFAULT_STRING) 1u else 0u),
                    parameter("rank", 1u, 2u),
                    field("stamp", initializer = 5u),
                    CjoPackageDeclaration(
                        "Any",
                        DeclKind.InterfaceDecl,
                        type = 2u,
                        attributes = flags(Attribute.PUBLIC),
                        info = CjoInterfaceInfo(),
                    ),
                    CjoPackageDeclaration(
                        "String",
                        DeclKind.StructDecl,
                        type = 7u,
                        attributes = flags(Attribute.PUBLIC, Attribute.FROM_COMMON_PART),
                        info = CjoStructInfo(inheritedTypes = listOf(10u, 8u), body = listOf(10u, 11u)),
                    ),
                    field("length", initializer = 6u),
                    constructor(11u, 7u, body = 7u, isConst = true),
                    CjoPackageDeclaration(
                        "Relation",
                        DeclKind.InterfaceDecl,
                        type = 12u,
                        attributes = flags(Attribute.PUBLIC),
                        info = CjoInterfaceInfo(),
                        generic = CjoGenericMetadata(listOf(13u), listOf(CjoConstraintMetadata(9u, listOf(8u)))),
                    ),
                    CjoPackageDeclaration("T", DeclKind.GenericParamDecl, isTopLevel = false, type = 9u),
                ),
            types =
                listOf(
                    CjoTypeMetadata(TypeKind.Int64),
                    nominal(TypeKind.Interface, 8u),
                    nominal(TypeKind.Class, 1u),
                    functionType(emptyList(), 3u),
                    nominal(TypeKind.Class, 3u),
                    functionType(listOf(2u, 1u), 5u),
                    nominal(TypeKind.Struct, 9u),
                    CjoTypeMetadata(
                        TypeKind.Interface,
                        semanticInfo =
                            CjoCompositeTypeInfoMetadata(declarationIndex = 0u, packageId = 0, declarationKey = "lifecycle.marker::Marker"),
                    ),
                    CjoTypeMetadata(TypeKind.Generic, semanticInfo = CjoGenericTypeInfoMetadata(13u, listOf(8u))),
                    nominal(TypeKind.Interface, 12u, listOf(7u)),
                    functionType(emptyList(), 7u),
                    nominal(TypeKind.Interface, 12u, listOf(9u)),
                    CjoTypeMetadata(TypeKind.Unit),
                ),
            expressions =
                listOf(
                    CjoExpressionMetadata(
                        ExprKind.LitConstExpr,
                        type = 7u,
                        literal = CjoLiteralExpressionMetadata("ready中😀", LitConstKind.String),
                    ),
                    CjoExpressionMetadata(
                        ExprKind.LitConstExpr,
                        type = 1u,
                        literal = CjoLiteralExpressionMetadata("19", LitConstKind.Integer),
                    ),
                    emptyConstructorBlock(), // Marked.init 正文，独立 e 身份。
                    emptyConstructorBlock(), // Tag.const init 正文，独立 e 身份。
                    integer(), // Tag.stamp 初值，不借用 rank.default。
                    integer(), // String.length 初值，不借用 Tag.stamp。
                    emptyConstructorBlock(), // String.const init 正文，独立 e 身份。
                    if (message == Message.EXPLICIT_INTEGER) {
                        integer()
                    } else {
                        CjoExpressionMetadata(
                            ExprKind.LitConstExpr,
                            type = 7u,
                            literal = CjoLiteralExpressionMetadata("ready中😀", LitConstKind.String),
                        )
                    },
                ),
        )

    /** 复用 mixed Block 的正式 wire 槽格式；在编码前添加未选具名正文，不改 loaded Package 或既有声明索引。 */
    private fun withLateNamedFunctionBody(metadata: CjoPackageMetadata): CjoPackageMetadata {
        val localReference = (metadata.declarations.size + 2).toUInt()
        val functionTypeReference = (metadata.types.size + 1).toUInt()
        val bodyReference = (metadata.expressions.size + 1).toUInt()
        val valueReference = bodyReference + 1u
        val localInitializerReference = bodyReference + 2u
        return metadata.copy(
            declarations =
                metadata.declarations +
                    listOf(
                        CjoPackageDeclaration(
                            "laterFunction",
                            type = functionTypeReference,
                            attributes = flags(Attribute.PUBLIC, Attribute.GLOBAL),
                            info =
                                CjoFunctionInfo(
                                    body =
                                        CjoFunctionBodyInfo(
                                            parameterLists = listOf(emptyList()),
                                            desugaredParameterLists = listOf(emptyList()),
                                            returnType = 1u,
                                            body = bodyReference,
                                        ),
                                ),
                        ),
                        CjoPackageDeclaration(
                            "laterLocal",
                            DeclKind.VarDecl,
                            isTopLevel = false,
                            type = 1u,
                            attributes = flags(Attribute.INITIALIZED),
                            info = CjoVariableInfo(isVar = false, initializer = localInitializerReference),
                        ),
                    ),
            types = metadata.types + functionType(emptyList(), 1u),
            expressions =
                metadata.expressions +
                    listOf(
                        CjoExpressionMetadata(
                            ExprKind.Block,
                            type = 1u,
                            operands = listOf(localReference, valueReference),
                            additionalInfo = CjoAdditionalExpressionInfoMetadata.Block(listOf(false, true, false)),
                        ),
                        integer(),
                        integer(),
                    ),
        )
    }

    private fun constructor(
        type: UInt,
        result: UInt,
        body: UInt,
        parameters: List<UInt> = emptyList(),
        isConst: Boolean = false,
    ) = CjoPackageDeclaration(
        "init",
        isTopLevel = false,
        type = type,
        attributes = flags(Attribute.PUBLIC, Attribute.CONSTRUCTOR),
        info =
            CjoFunctionInfo(
                isConst = isConst,
                body =
                    CjoFunctionBodyInfo(
                        parameterLists = listOf(parameters),
                        desugaredParameterLists = listOf(parameters.map { 0u }),
                        returnType = result,
                        body = body,
                    ),
            ),
    )

    /** 空 Block 的最后一个 false 是 native isExpr 的终止槽；Unit 是真实 t13，不是 wire0。 */
    private fun emptyConstructorBlock() =
        CjoExpressionMetadata(
            ExprKind.Block,
            type = 13u,
            additionalInfo = CjoAdditionalExpressionInfoMetadata.Block(listOf(false)),
        )

    private fun integer() =
        CjoExpressionMetadata(
            ExprKind.LitConstExpr,
            type = 1u,
            literal = CjoLiteralExpressionMetadata("19", LitConstKind.Integer),
        )

    private fun parameter(
        name: String,
        type: UInt,
        default: UInt,
    ) = CjoPackageDeclaration(
        name,
        DeclKind.FuncParam,
        isTopLevel = false,
        type = type,
        attributes = if (default == 0u) emptyList() else flags(Attribute.HAS_INITIAL),
        info = CjoParameterInfo(isNamed = true, isMember = false, defaultValue = default),
    )

    private fun field(
        name: String,
        initializer: UInt,
    ) = CjoPackageDeclaration(
        name,
        DeclKind.VarDecl,
        isTopLevel = false,
        type = 1u,
        attributes = flags(Attribute.PUBLIC, Attribute.FROM_COMMON_PART, Attribute.INITIALIZED),
        info = CjoVariableInfo(isVar = false, initializer = initializer),
    )

    private fun nominal(
        kind: UShort,
        declaration: UInt,
        arguments: List<UInt> = emptyList(),
    ) = CjoTypeMetadata(kind, arguments, semanticInfo = CjoCompositeTypeInfoMetadata(declaration))

    private fun functionType(
        parameters: List<UInt>,
        result: UInt,
    ) = CjoTypeMetadata(TypeKind.Func, parameters, semanticInfo = CjoFunctionTypeInfoMetadata(result, false, false))

    private fun flags(vararg attributes: Attribute): List<ULong> =
        MutableList(attributes.maxOf { it.ordinal / 64 } + 1) { 0uL }.apply {
            attributes.forEach { this[it.ordinal / 64] = this[it.ordinal / 64] or (1uL shl (it.ordinal % 64)) }
        }

    private enum class Message { EXPLICIT_INTEGER, EXPLICIT_STRING, DEFAULT_STRING }

    /** 与现有 CJO tests 使用同一 library session 组件，不引入替代 reader/binder。 */
    private class Module : CfirModuleData() {
        override val name = Name.identifier("declaration-completion-lifecycle")
        override val dependencies = emptyList<CfirModuleData>()
        override val refinementDependencies = emptyList<CfirModuleData>()
        override val allRefinementDependencies = emptyList<CfirModuleData>()
        override val targetPlatform = CangJiePlatforms.defaultCangJiePlatform
        override val platform = CfirPlatform.DEFAULT
        override val isCommon = false
        override val stableModuleName = "declaration-completion-lifecycle"
        override val session =
            object : CfirSession(Kind.Library) {}.also {
                it.register(CfirLanguageSettingsComponent::class, CfirLanguageSettingsComponent(LanguageVersionSettingsImpl.DEFAULT))
                it.register(CfirCangJieScopeProvider::class, CfirCangJieScopeProvider())
            }

        init {
            bindSession(session)
        }
    }

    private companion object {
        /** 严格读取已核对的真实字段；字段变化应令观察测试失败，不采用猜测或替代值。 */
        fun reflectedField(
            owner: Any,
            name: String,
        ): Any? =
            owner.javaClass
                .getDeclaredField(name)
                .apply { isAccessible = true }
                .get(owner)

        fun reflectedList(
            owner: Any,
            name: String,
        ): List<*> = assertIs<List<*>>(reflectedField(owner, name))

        fun reflectedMap(
            owner: Any,
            name: String,
        ): Map<*, *> = assertIs<Map<*, *>>(reflectedField(owner, name))

        const val MARKED = 0
        const val TAG = 2
        const val TAG_INIT = 3
        const val MESSAGE = 4
        const val RANK = 5
        const val STAMP = 6
        const val STRING = 8
        const val LENGTH = 9
        const val RELATION = 11
        const val TYPE_PARAMETER = 12
    }
}
