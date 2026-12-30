@file:OptIn(org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirInternals::class)

package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.api.symbols.CaPropertyGetterSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession
import org.cangnova.cangjie.cfir.common.moduleData
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirResolvedDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.getContainingClassSymbol
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeclDeserializer
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirTypeDeserializer
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoDeserializationMode
import org.cangnova.cangjie.cfir.session.extendProviderOrNull
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.testkit.CangjieSdkFixture
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.stubs.CangJieCompiledDeclarationMetadata
import org.cangnova.cangjie.psi.stubs.CangJieCompiledDeclarationMetadataOwner
import org.cangnova.cangjie.test.sdk.SdkTestMetadata
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.nio.file.Files
import java.nio.file.Path

/** 真实 SDK 的 STUBS 属性库存与同 owner/path 的独立 SIGNATURE_ONLY CJO oracle 比较，不模拟二进制声明。 */
@Tag("sdkRequired")
@Tag("sdkCompatibility")
@Tag("sdkSuite-binary-lsp")
@SdkTestMetadata(suite = "binary-lsp", components = ["stdlib"], sdkCompatibility = true)
@Timeout(90)
class LspBinaryPropertyInventoryTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    /** Thread 的全部属性仍各自消费原 wire 槽；name setter 的无 PSI 类型参数由属性签名确定。 */
    @Test
    fun threadPropertyInventoryKeepsExactWireAccessorsParametersAndCanonicalClass() {
        withSdk { session, _, stdlib ->
            val threadId = ClassId(FqName("std.core"), Name.identifier("Thread"))
            val thread =
                assertInstanceOf(CfirClass::class.java, requireNotNull(session.symbolProvider.getClassLikeSymbolByClassId(threadId)).cfir)
            val properties = thread.declarations.filterIsInstance<CfirProperty>()
            assertTrue(properties.size > 1, "实际 SDK Thread 必须提供完整的多属性库存")
            val binaryPath = Path.of((properties.first().psi as CjProperty).containingCjFile.virtualFile.path).toRealPath()
            assertEquals(stdlib.resolve("std/std.core.cjo").toRealPath(), binaryPath)
            val owner = assertInstanceOf(LLCfirSession::class.java, thread.moduleData.session)
            val context =
                requireNotNull(
                    owner.getOwnCjoPackageContext(
                        "std.core",
                        binaryPath,
                        Files.readAllBytes(binaryPath),
                        CjoDeserializationMode.SIGNATURE_ONLY,
                    ),
                )
            assertSame(thread.moduleData, context.moduleData, "wire oracle 必须属于当前实际库 owner")
            val wireThread =
                assertInstanceOf(
                    CfirClass::class.java,
                    CfirDeclDeserializer(
                        context,
                        CfirTypeDeserializer(context),
                    ).deserializeDecl(
                        context.header.topLevelClassifierNameToIndices
                            .getValue("Thread")
                            .single(),
                    ),
                )
            val wireProperties = wireThread.declarations.filterIsInstance<CfirProperty>()
            assertEquals(wireProperties.map { it.name }.toSet(), properties.map { it.name }.toSet())
            for (property in properties) {
                val metadata = metadata(property)
                val index = requireNotNull(metadata.declarationIndex)
                val wire = wireProperties.single { it.cjoDeclarationOrigin?.declarationIndex == index }
                assertEquals(binaryPath, Path.of(requireNotNull(wire.cjoDeclarationOrigin).packagePath).toRealPath())
                assertSame(thread.symbol, property.symbol.getContainingClassSymbol())
                assertPropertyFacts(property, wire, metadata)
            }
            val name = properties.single { it.name.asString() == "name" }
            val setter = requireNotNull(name.setter)
            val parameter = setter.valueParameters.single()
            val parameterPsi = assertInstanceOf(CjParameter::class.java, parameter.psi)
            assertNull(parameterPsi.typeReference, "真实反编译 setter 参数不包含类型 PSI，不能绕过该分支")
            assertEquals(name.returnTypeRef.coneType, parameter.returnTypeRef.coneType)
            assertSame(setter.symbol, parameter.containingDeclarationSymbol)
            repeat(3) {
                assertSame(thread.symbol, session.symbolProvider.getClassLikeSymbolByClassId(threadId))
                assertEquals(properties.size, thread.declarations.filterIsInstance<CfirProperty>().size)
                properties.forEach { original ->
                    assertSame(
                        original,
                        thread.declarations.filterIsInstance<CfirProperty>().single {
                            it.name ==
                                original.name
                        },
                    )
                }
            }
        }
    }

    /** Array 的实际 extend 属性经批量材料化后保持 getter 状态与指针，不产生 InvalidMember 类型。 */
    @Test
    fun arrayExtendSizeKeepsActualGetterSignatureAndStablePropertyPointers() {
        withSdk { session, source, stdlib ->
            val provider = requireNotNull(session.extendProviderOrNull)
            val candidates =
                provider.getExtendsForClass(StdlibClassIds.Array).filter { extend ->
                    extend.declarations.filterIsInstance<CfirProperty>().any { it.name.asString() == "size" }
                }
            assertEquals(1, candidates.size, "实际 Array.size 只能有一个材料化 extend provider")
            val extend = candidates.single()
            val size = extend.declarations.filterIsInstance<CfirProperty>().single { it.name.asString() == "size" }
            val psi = assertInstanceOf(CjProperty::class.java, size.psi)
            assertTrue(psi.containingCjFile.isCompiled)
            val path = Path.of(psi.containingCjFile.virtualFile.path).toRealPath()
            assertTrue(path.startsWith(stdlib.toRealPath()))
            val owner = assertInstanceOf(LLCfirSession::class.java, size.moduleData.session)
            val packageName = requireNotNull(provider.getPackageFqName(extend)).asString()
            val context =
                requireNotNull(
                    owner.getOwnCjoPackageContext(packageName, path, Files.readAllBytes(path), CjoDeserializationMode.SIGNATURE_ONLY),
                )
            assertSame(size.moduleData, context.moduleData)
            val metadata = metadata(size)
            val wire =
                assertInstanceOf(
                    CfirProperty::class.java,
                    CfirDeclDeserializer(context, CfirTypeDeserializer(context)).deserializeDecl(requireNotNull(metadata.declarationIndex)),
                )
            assertEquals(path, Path.of(requireNotNull(wire.cjoDeclarationOrigin).packagePath).toRealPath())
            assertPropertyFacts(size, wire, metadata)
            val getter = requireNotNull(size.getter)
            assertFalse(getter.returnTypeRef.coneType is ConeErrorType, "材料化 getter 不得形成 InvalidMember 错误签名")
            assertEquals(size.returnTypeRef.coneType, getter.returnTypeRef.coneType)
            assertSame(extend, provider.getContainingExtend(size.symbol))
            repeat(3) {
                val repeated = provider.getExtendsForClass(StdlibClassIds.Array).single { it === extend }
                assertSame(size, repeated.declarations.filterIsInstance<CfirProperty>().single { it.name.asString() == "size" })
            }
            val pointers =
                analyze(source) {
                    val symbol = psi.symbol as CaPropertySymbol
                    symbol.createPointer() to requireNotNull(symbol.getter).createPointer()
                }
            analyze(source) {
                val restored = requireNotNull(pointers.first.restoreSymbol(this))
                val restoredGetter =
                    assertInstanceOf(CaPropertyGetterSymbol::class.java, requireNotNull(pointers.second.restoreSymbol(this)))
                assertSame(psi, restored.psi)
                assertEquals(restored, restoredGetter.owningProperty)
                assertTrue(restoredGetter.isGetter)
            }
        }
    }

    private fun assertPropertyFacts(
        actual: CfirProperty,
        wire: CfirProperty,
        metadata: CangJieCompiledDeclarationMetadata,
    ) {
        assertTrue(actual.status is CfirResolvedDeclarationStatus)
        assertEquals(statusFacts(wire.status), statusFacts(actual.status))
        assertEquals(metadata.status.visibility, actual.status.visibility)
        assertEquals(metadata.status.modality, actual.status.modality)
        assertEquals(wire.getter != null, actual.getter != null)
        assertEquals(wire.setter != null, actual.setter != null)
        assertEquals(metadata.getterStatus != null, actual.getter != null)
        assertEquals(metadata.setterStatus != null, actual.setter != null)
        actual.getter?.let { getter ->
            assertTrue(getter.status is CfirResolvedDeclarationStatus)
            assertEquals(statusFacts(requireNotNull(wire.getter).status), statusFacts(getter.status))
            assertSame(actual.symbol, getter.propertySymbol)
            assertSame(actual.moduleData, getter.moduleData)
            assertTrue(getter.symbol.isBound)
        }
        actual.setter?.let { setter ->
            val wireSetter = requireNotNull(wire.setter)
            val parameter = setter.valueParameters.single()
            val wireParameter = wireSetter.valueParameters.single()
            val facts = requireNotNull(metadata.setterParameter)
            assertTrue(setter.status is CfirResolvedDeclarationStatus)
            assertTrue(parameter.status is CfirResolvedDeclarationStatus)
            assertEquals(statusFacts(wireSetter.status), statusFacts(setter.status))
            assertEquals(statusFacts(wireParameter.status), statusFacts(parameter.status))
            assertEquals(wireParameter.name, parameter.name)
            assertEquals(facts.name, parameter.name.asString())
            assertEquals(facts.isNameSpecial, parameter.name.isSpecial)
            assertEquals(facts.isNamed, parameter.isNamed)
            assertEquals(facts.hasDefaultValue, parameter.defaultValue != null)
            assertEquals(actual.returnTypeRef.coneType, parameter.returnTypeRef.coneType)
            assertSame(actual.symbol, setter.propertySymbol)
            assertSame(setter.symbol, parameter.containingDeclarationSymbol)
            assertSame(actual.moduleData, setter.moduleData)
            assertSame(actual.moduleData, parameter.moduleData)
            assertTrue(setter.symbol.isBound && parameter.symbol.isBound)
        }
    }

    private fun metadata(property: CfirProperty): CangJieCompiledDeclarationMetadata {
        val psi = assertInstanceOf(CjProperty::class.java, property.psi)
        assertTrue(psi.containingCjFile.isCompiled)
        // 正式二进制头位于 modifier-list stub；Property stub 自身不承担语义状态所有权。
        val header = requireNotNull(psi.modifierList)
        return requireNotNull(
            assertInstanceOf(CangJieCompiledDeclarationMetadataOwner::class.java, header.greenStub).compiledDeclarationMetadata,
        )
    }

    private fun statusFacts(status: CfirDeclarationStatus): List<Any?> =
        listOf(
            status.visibility,
            status.modality,
            status.visibilityExplicitness,
            status.modalityExplicitness,
            status.bodyPresence,
            status.isDeclarationFile,
            status.isVisibilityExplicit,
            status.isModalityExplicit,
            status.isAbstractExplicit,
            status.isOverride,
            status.isOperator,
            status.isStatic,
            status.isConst,
            status.isMut,
            status.isUnsafe,
            status.isForeign,
            status.isC,
            status.isCommon,
            status.isFromCommonPart,
            status.isSpecific,
            status.isCommonWithDefault,
            status.isRedef,
            status.isDefault,
            status.isAbstract,
            status.isOpen,
            status.isSealed,
        )

    private fun withSdk(action: (LLCfirSession, CjFile, Path) -> Unit) {
        val sdk = CangjieSdkFixture.requireSdkHome("真实 SDK 属性批量库存 LSP 回归")
        val stdlib = CangjieSdkFixture.requireStdlibRoot(sdk)
        LspWorkspaceFixtureBuilder()
            .withStdlibRoot(stdlib)
            .source("Main.cj", "package sample.propertyinventory\n")
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    ReadAction.run<RuntimeException> {
                        val context = connection.server.context
                        val module =
                            context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val source = module.psiRoots.filterIsInstance<CjFile>().single()
                        val session = module.getResolutionFacade(context.environment.project).useSiteCfirSession
                        action(session, source, stdlib)
                    }
                }
            }
    }
}
