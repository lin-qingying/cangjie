@file:OptIn(
    ExperimentalUnsignedTypes::class,
    org.cangnova.cangjie.cfir.CfirImplementationDetail::class,
    org.cangnova.cangjie.config.CompilerConfiguration.Internals::class,
)

package org.cangnova.cangjie.cfir.serialization.cjo

import PackageFormat.AliasInfo
import PackageFormat.BlockInfo
import PackageFormat.CallInfo
import PackageFormat.CallKind
import PackageFormat.ClassInfo
import PackageFormat.CompositeTyInfo
import PackageFormat.Decl
import PackageFormat.DeclInfo
import PackageFormat.DeclKind
import PackageFormat.Expr
import PackageFormat.ExprInfo
import PackageFormat.ExprKind
import PackageFormat.FullId
import PackageFormat.FuncArgInfo
import PackageFormat.FuncBody
import PackageFormat.FuncInfo
import PackageFormat.FuncTyInfo
import PackageFormat.GenericTyInfo
import PackageFormat.InterfaceInfo
import PackageFormat.Package
import PackageFormat.ParamInfo
import PackageFormat.ReferenceInfo
import PackageFormat.SemaTy
import PackageFormat.SemaTyInfo
import PackageFormat.TypeKind
import PackageFormat.VarInfo
import com.google.flatbuffers.Table
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirTypeParametersOwner
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirLibrarySessionProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.CfirCangJieScopeProvider
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeserializationContext
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirDeserializedSourceGraph
import org.cangnova.cangjie.cfir.serialization.deserialize.CfirSourceGraphLoader
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoDeserializationMode
import org.cangnova.cangjie.cfir.serialization.deserialize.cjoWireDeclaration
import org.cangnova.cangjie.cfir.serialization.provider.CfirDeserializedSymbolProvider
import org.cangnova.cangjie.cfir.serialization.provider.CfirExtendProviderComposer
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.registerCliCompilerAndCommonComponents
import org.cangnova.cangjie.cfir.source.CfirSourceCallKind
import org.cangnova.cangjie.cfir.source.CfirSourceExpressionPayload
import org.cangnova.cangjie.cfir.source.CfirSourceReferenceTarget
import org.cangnova.cangjie.cfir.source.CfirSourceSlot
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.classpathRoots
import org.cangnova.cangjie.metadata.Attribute
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.test.cjoFixtureModuleDataProvider
import org.cangnova.cangjie.test.services.addStdlibClasspathRoots
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat
import java.util.zip.GZIPInputStream

/**
 * 官方 1.1.3 固定 CJO 的读侧类型、ABI 与正文回归。
 *
 * 输入来自已归档的 14276740ffec1262b81b6b5236b1d840af270b37 编译器产物；
 * 不运行源码编译或 CJO 写出。完整 wire 合同与正式 decoder 的实际产品分别检查，
 * metadata-first 和 saved-graph-first 必须在各自独立的库会话中得到相同的声明身份。
 */
class CjoFrozenTypesDeserializationTest {
    @Test
    fun orderedAliasRolesMetadataFirst(
        @TempDir root: Path,
    ) = checkFixture(FrozenTypesFixture.ORDERED_ALIAS_ROLES, root, metadataFirst = true)

    @Test
    fun orderedAliasRolesSavedGraphFirst(
        @TempDir root: Path,
    ) = checkFixture(FrozenTypesFixture.ORDERED_ALIAS_ROLES, root, metadataFirst = false)

    @Test
    fun functionAbiMetadataFirst(
        @TempDir root: Path,
    ) = checkFixture(FrozenTypesFixture.FUNCTION_ABI, root, metadataFirst = true)

    @Test
    fun functionAbiSavedGraphFirst(
        @TempDir root: Path,
    ) = checkFixture(FrozenTypesFixture.FUNCTION_ABI, root, metadataFirst = false)

    private fun checkFixture(
        fixture: FrozenTypesFixture,
        root: Path,
        metadataFirst: Boolean,
    ) {
        val bytes = fixture.nativeBytes()
        val native = FrozenTypesGraph(Package.getRootAsPackage(ByteBuffer.wrap(bytes)))
        assertEquals(fixture.nativeTypeCount, native.typeCount)
        native.assertFixture(fixture, "1.1.3")
        assertEquals(fixture.declarationCount, native.declarationShapes().size)
        val path = root.resolve("${fixture.packageName}.cjo")
        Files.write(path, bytes)
        val configuration = CompilerConfiguration().also(::addStdlibClasspathRoots)
        val sdkRoots = configuration.classpathRoots.map { File(it.path) }
        val manager =
            CjoManager(
                CjoSearchPath(
                    additionalLibrarySearchPaths = listOf(root.toFile()),
                    explicitStdlibSearchPaths = sdkRoots,
                    envProvider = { null },
                ),
                CjoFormatVersionPolicy.Compilation(LanguageVersionSettingsImpl.DEFAULT),
            )
        val module = Module()
        val provider =
            CfirDeserializedSymbolProvider(
                module.session,
                manager,
                CfirCangJieScopeProvider(),
                module,
                moduleDataProvider = cjoFixtureModuleDataProvider(module, (sdkRoots.map(File::toPath) + listOf(root)).toSet()),
            )
        module.session.register(CfirSymbolProvider::class, provider)
        module.session.register(CfirProvider::class, CfirLibrarySessionProvider(provider))
        module.session.register(CfirExtendProvider::class, CfirExtendProviderComposer.fromSymbolProviders(listOf(provider)))
        val snapshot = checkNotNull(manager.loadPackageSnapshot(fixture.packageName))
        assertEquals(path.toAbsolutePath().normalize(), snapshot.sourcePath)
        val context = provider.deserializationBinding.contextForSnapshot(snapshot, CjoDeserializationMode.FULL)
        val reader = FrozenTypesReader(context, fixture)
        if (metadataFirst) reader.readDeclaredMetadata()
        val decoded = CfirSourceGraphLoader(context).load()
        reader.assertDecoded(decoded)
        val declarations = context.declCache.toMap()
        val types = context.typeCache.toMap()
        reader.readMetadata()
        val repeated = CfirSourceGraphLoader(context).load()
        // ordinary 正文发布会增加 origin aliases 并产生新不可变 wrapper；真实表达式、
        // 声明和类型的身份保持稳定，热重读消费最终已发布 wrapper。
        assertEquals(decoded.expressionReferences.keys, repeated.expressionReferences.keys)
        decoded.expressionReferences.forEach { (index, identity) ->
            assertSame(identity, repeated.expressionReferences.getValue(index))
        }
        decoded.graph.expressions.forEach { (identity, record) ->
            assertSame(record, repeated.graph.expression(identity))
        }
        decoded.graph.functionHeaders.forEach { (function, header) ->
            assertSame(header, repeated.graph.functionHeaders.getValue(function))
        }
        assertSame(repeated, CfirSourceGraphLoader(context).load())
        declarations.forEach { (index, declaration) ->
            assertSame(declaration, context.createDeclDeserializer().deserializeDecl(index))
        }
        types.forEach { (index, type) ->
            assertSame(type, context.createTypeDeserializer().deserializeType(index))
        }
        assertArrayEquals(bytes, Files.readAllBytes(path), "正式 reader 不能改写固定 CJO")
    }

    /** 使用与生产库会话相同的共享组件注册入口。 */
    private class Module : CfirModuleData() {
        override val session: CfirSession =
            object : CfirSession(CfirSession.Kind.Library) {}.also {
                it.registerCliCompilerAndCommonComponents(LanguageVersionSettingsImpl.DEFAULT)
                it.register(CfirCangJieScopeProvider::class, CfirCangJieScopeProvider())
            }
        override val name: Name = Name.identifier("frozen-types-reader")
        override val dependencies: List<CfirModuleData> = emptyList()
        override val refinementDependencies: List<CfirModuleData> = emptyList()
        override val allRefinementDependencies: List<CfirModuleData> = emptyList()
        override val targetPlatform = CangJiePlatforms.defaultCangJiePlatform
        override val platform: CfirPlatform = CfirPlatform.DEFAULT
        override val isCommon: Boolean = false
        override val stableModuleName: String = "frozen-types-reader"

        init {
            bindSession(session)
        }
    }
}

/** 两份已固定 source SHA 对应的官方 CJO；gzip 只压缩资源，不改变输入字节。 */
private enum class FrozenTypesFixture(
    val stem: String,
    val packageName: String,
    val ownerName: String,
    val methods: List<String>,
    val sourceSha256: String,
    val nativeCjoSha256: String,
    val nativeCjoBytes: Int,
    val declarationCount: Int,
    val expressionCount: Int,
    val nativeTypeCount: Int,
) {
    ORDERED_ALIAS_ROLES(
        "orderedAliasRoles",
        "s4_frozen_type_roles",
        "FrozenTypeSource",
        listOf("aliasUse", "tupleUse", "functionUse", "functionReturn", "carrierUse", "publicArrayUse"),
        "6B911947B0533ED9D7889C1CCAF820527A0349BF68F90B9B6130E41ACF92C996",
        "5BA49A5DE228E98195C52878F029DB0B5261978D04EFD090676415E9354A54A9",
        19208,
        48,
        27,
        42,
    ),
    FUNCTION_ABI(
        "functionAbi",
        "s4_function_abi",
        "FunctionAbiSource",
        listOf("fixed", "variadic", "callback", "callbackUse", "ordinary"),
        "786C2DA1E0B7063A93280F708DAE892877224D9092ED905464BACC4FE1C869B7",
        "2096007F3D12836B7FCB75847F2F2BEB2CA879CA5B180F50B53A4E7CBBB3B558",
        14776,
        36,
        42,
        11,
    ),
    ;

    fun nativeBytes(): ByteArray {
        val resource = "cjo-wire/$packageName.cjo.gz.b64"
        val archive =
            checkNotNull(javaClass.classLoader.getResourceAsStream(resource)) { resource }
                .use { Base64.getDecoder().decode(it.reader(Charsets.UTF_8).readText().trim()) }
        val bytes = GZIPInputStream(ByteArrayInputStream(archive)).use { it.readAllBytes() }
        assertEquals(nativeCjoBytes, bytes.size)
        assertEquals(nativeCjoSha256, frozenTypesSha256(bytes))
        return bytes
    }
}

private fun frozenTypesSha256(bytes: ByteArray): String =
    HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

/** 独立比较原 wire 字段与正式声明、类型及 canonical/ordinary 正文产品。 */
private class FrozenTypesReader(
    private val context: CfirDeserializationContext,
    private val fixture: FrozenTypesFixture,
) {
    private val pkg = context.pkg
    private val declarations = context.createDeclDeserializer()
    private val types = context.createTypeDeserializer()

    /** 冷 header 请求从真实包根开始；正文局部声明在所属保存图发布后进入完整读取域。 */
    fun readDeclaredMetadata() {
        val declaredRoots = context.header.topLevelNameToIndices.values
        val roots =
            (declaredRoots.flatten() + context.header.topLevelExtendIndices)
                .distinct()
                .sorted()
        roots.forEach(declarations::deserializeDecl)
    }

    fun readMetadata() {
        for (index in 0 until pkg.allDeclsLength) declarations.deserializeDecl(index)
        for (index in 0 until pkg.allTypesLength) types.deserializeType(index)
    }

    private fun declaration(reference: UInt): CfirDeclaration {
        val wire = checkNotNull(pkg.allDecls(reference.toInt() - 1))
        return checkNotNull(declarations.deserializeDecl(reference.toInt() - 1)).cjoWireDeclaration(wire.kind)
    }

    fun assertDecoded(decoded: CfirDeserializedSourceGraph) {
        readMetadata()
        val expectedExpressions = (1..pkg.allExprsLength).map(Int::toUInt).toSet()
        assertEquals(expectedExpressions, decoded.expressionReferences.keys)
        assertEquals(
            expectedExpressions.size,
            decoded.expressionReferences.values
                .toSet()
                .size,
        )
        assertEquals(decoded.expressionReferences.values.toSet(), decoded.graph.expressions.keys)
        assertTrue(decoded.graph.borrowedExpressions.isEmpty())
        assertEquals((1..pkg.allDeclsLength).map { declaration(it.toUInt()) }.toSet(), decoded.graph.declarationOwners.keys)
        (1..pkg.allDeclsLength).map { declaration(it.toUInt()) }.filterIsInstance<CfirClassDeclaration>().forEach { owner ->
            owner.declarations.forEach { member -> assertSame(owner, decoded.graph.declarationOwners.getValue(member)) }
        }
        for (reference in 1..pkg.allDeclsLength) assertDeclaration(reference.toUInt())
        val functions =
            (1..pkg.allDeclsLength)
                .filter {
                    checkNotNull(pkg.allDecls(it - 1)).kind == DeclKind.FuncDecl
                }.map { it.toUInt() to assertInstanceOf(CfirFunction::class.java, declaration(it.toUInt())) }
        assertEquals(functions.map { it.second }.toSet(), decoded.functionHeaders.keys)
        functions.forEach { (reference, function) ->
            val body = checkNotNull((checkNotNull(pkg.allDecls(reference.toInt() - 1)).info(FuncInfo()) as FuncInfo).funcBody)
            val header = decoded.functionHeaders.getValue(function)
            assertEquals(listOf(function.valueParameters), header.parameterLists)
            assertTrue(header.desugaredParameterLists.flatten().all { it == null })
            assertType(body.retType, checkNotNull(header.returnType))
            assertEquals(body.body != 0u, header.bodyAvailable)
            assertEquals(body.captureKind.toInt(), header.captureKind)
            assertEquals(body.always, header.always)
        }
        for (reference in 1..pkg.allTypesLength) {
            assertType(reference.toUInt(), types.deserializeType(reference - 1))
        }
        for (reference in expectedExpressions) assertExpression(reference, decoded)
        val owner =
            (1..pkg.allDeclsLength)
                .map { declaration(it.toUInt()) }
                .filterIsInstance<CfirInterface>()
                .single { it.name.asString() == fixture.ownerName }
        val methods = owner.declarations.filterIsInstance<CfirNamedFunction>()
        assertEquals(fixture.methods, methods.map { it.name.asString() })
        assertTrue(methods.all { it.status.isDefault })
        assertEquals(methods.toSet(), decoded.graph.functionBodies.keys)
        for (method in methods) {
            val index = checkNotNull(method.cjoDeclarationOrigin).declarationIndex
            val ordinary = checkNotNull(declarations.deserializeFunctionBody(index))
            val saved = decoded.graph.functionBodies.getValue(method)
            assertSame(saved, context.completedSourceGraph!!.graph.expressionOf(ordinary))
            assertSame(
                method,
                ordinary.statements
                    .filterIsInstance<CfirReturnExpression>()
                    .last()
                    .target.labeledElement,
            )
            assertSame(ordinary, declarations.deserializeFunctionBody(index))
        }
    }

    private fun assertDeclaration(reference: UInt) {
        val wire = checkNotNull(pkg.allDecls(reference.toInt() - 1))
        val actual = declaration(reference)
        val parameters =
            wire.generic
                ?.let { generic ->
                    (0 until generic.typeParametersLength).map { declaration(generic.typeParameters(it)) }
                }.orEmpty()
        if (actual is CfirTypeParametersOwner) {
            assertEquals(parameters, actual.typeParameters)
            actual.typeParameters.filterIsInstance<CfirTypeParameter>().forEach {
                assertSame(actual.symbol, it.containingDeclarationSymbol)
                assertTrue(it.bounds.isEmpty(), "固定 GenericTyInfo 的空上界不能添加默认上界")
            }
        }
        when (wire.kind) {
            DeclKind.TypeAliasDecl -> {
                val alias = assertInstanceOf(CfirTypeAlias::class.java, actual)
                assertEquals(wire.identifier, alias.name.asString())
                val info = wire.info(AliasInfo()) as AliasInfo
                assertType(info.aliasedTy, alias.expandedTypeRef.coneType)
            }

            DeclKind.ClassDecl, DeclKind.InterfaceDecl -> {
                val owner = assertInstanceOf(CfirClassDeclaration::class.java, actual)
                assertEquals(wire.identifier, owner.name.asString())
                val members =
                    when (wire.kind) {
                        DeclKind.ClassDecl -> {
                            (wire.info(ClassInfo()) as ClassInfo).let { info ->
                                (0 until info.bodyLength).map { declaration(info.body(it)) }
                            }
                        }

                        else -> {
                            (wire.info(InterfaceInfo()) as InterfaceInfo).let { info ->
                                (0 until info.bodyLength).map { declaration(info.body(it)) }
                            }
                        }
                    }
                assertEquals(members, owner.declarations)
            }

            DeclKind.FuncDecl -> {
                val function = assertInstanceOf(CfirCallableDeclaration::class.java, actual)
                val body = checkNotNull((wire.info(FuncInfo()) as FuncInfo).funcBody)
                assertType(body.retType, function.returnTypeRef.coneType)
                val values =
                    (0 until body.paramListsLength).flatMap { list ->
                        checkNotNull(body.paramLists(list)).let { parametersList ->
                            (0 until parametersList.paramsLength).map { declaration(parametersList.params(it)) }
                        }
                    }
                val parametersActual =
                    when (function) {
                        is CfirFunction -> function.valueParameters
                        else -> error("Fixed FuncDecl must decode to a function")
                    }
                assertEquals(values, parametersActual)
                parametersActual.forEach { assertSame(function.symbol, it.containingDeclarationSymbol) }
            }

            DeclKind.FuncParam -> {
                assertType(wire.type, assertInstanceOf(CfirValueParameter::class.java, actual).returnTypeRef.coneType)
            }

            DeclKind.GenericParamDecl -> {
                assertType(wire.type, types.deserializeTypeFromField(wire.type))
            }

            DeclKind.VarDecl -> {
                assertType(wire.type, assertInstanceOf(CfirVariable::class.java, actual).returnTypeRef.coneType)
            }

            else -> {
                fail<Unit>("Unexpected fixed declaration ${wire.kind}")
            }
        }
    }

    private fun assertType(
        reference: UInt,
        actual: ConeCangJieType,
    ) {
        val wire = checkNotNull(pkg.allTypes(reference.toInt() - 1))
        val arguments = (0 until wire.typeArgsLength).map { wire.typeArgs(it) }
        when (wire.kind) {
            TypeKind.Invalid -> {
                assertInstanceOf(ConeErrorType::class.java, actual)
            }

            TypeKind.Unit -> {
                assertEquals(ConePrimitiveType.UNIT, actual)
            }

            TypeKind.Int32 -> {
                assertEquals(ConePrimitiveType.INT32, actual)
            }

            TypeKind.Int64 -> {
                assertEquals(ConePrimitiveType.INT64, actual)
            }

            TypeKind.Bool -> {
                assertEquals(ConePrimitiveType.BOOLEAN, actual)
            }

            TypeKind.Nothing -> {
                assertEquals(ConePrimitiveType.NOTHING, actual)
            }

            TypeKind.Tuple -> {
                val tuple = assertInstanceOf(ConeTupleType::class.java, actual)
                assertEquals(arguments.size, tuple.elementTypes.size)
                arguments.zip(tuple.elementTypes).forEach { (id, element) -> assertType(id, element) }
            }

            TypeKind.Func -> {
                val function = assertInstanceOf(ConeFunctionType::class.java, actual)
                val info = wire.info(FuncTyInfo()) as FuncTyInfo
                assertEquals(arguments.size, function.parameterTypes.size)
                arguments.zip(function.parameterTypes).forEach { (id, element) -> assertType(id, element) }
                assertType(info.retType, function.returnType)
                assertEquals(info.isC, function.isCFunc)
                assertEquals(info.hasVariableLenArg, function.hasVariableLenArg)
            }

            TypeKind.Generic -> {
                val parameter = assertInstanceOf(ConeTypeParameterType::class.java, actual)
                val info = wire.info(GenericTyInfo()) as GenericTyInfo
                val target = checkNotNull(info.declPtr)
                assertEquals(-2, target.pkgId)
                assertSame(declaration(target.index).symbol, parameter.lookupTag.typeParameterSymbol)
            }

            TypeKind.Class, TypeKind.Interface, TypeKind.Struct, TypeKind.Type -> {
                val nominal = assertInstanceOf(ConeClassifierType::class.java, actual)
                val info = wire.info(CompositeTyInfo()) as CompositeTyInfo
                val target = checkNotNull(info.declPtr)
                if (wire.kind == TypeKind.Struct) {
                    assertInstanceOf(ConeStructType::class.java, actual)
                    assertFalse(info.isThisTy)
                } else {
                    val classLike = assertInstanceOf(ConeClassLikeType::class.java, actual)
                    assertEquals(info.isThisTy, classLike.isThisType)
                    assertEquals(wire.kind == TypeKind.Interface, classLike.isInterface)
                }
                assertEquals(arguments.size, nominal.typeArguments.size)
                arguments.zip(nominal.typeArguments).forEach { (id, element) -> assertType(id, element.type) }
                if (target.pkgId == -2) {
                    val owner = assertInstanceOf(CfirClassLikeDeclaration::class.java, declaration(target.index))
                    assertEquals(owner.symbol.classId, nominal.classId)
                    assertSame(owner.symbol, nominal.lookupTag.toSymbol(context.moduleData.session))
                } else {
                    val packageName = checkNotNull(pkg.imports(target.pkgId))
                    val imported = context.importedContext(packageName)
                    val symbol = checkNotNull(nominal.lookupTag.toSymbol(context.moduleData.session))
                    val origin = checkNotNull(symbol.cfir.cjoDeclarationOrigin)
                    assertEquals(imported.header.fullIdReferenceKeyToIndex.getValue(checkNotNull(target.decl)), origin.declarationIndex)
                    assertEquals(checkNotNull(imported.sourcePath).toAbsolutePath().normalize().toString(), origin.packagePath)
                    assertEquals(FqName(packageName), nominal.classId?.packageFqName)
                }
            }

            else -> {
                fail<Unit>("Unexpected fixed type ${wire.kind}")
            }
        }
    }

    private fun assertExpression(
        reference: UInt,
        decoded: CfirDeserializedSourceGraph,
    ) {
        val wire = checkNotNull(pkg.allExprs(reference.toInt() - 1))
        val graph = decoded.graph
        val record = graph.expression(decoded.expressionReferences.getValue(reference))
        assertType(wire.type, record.type)
        assertNull(record.mapExpression)
        val operands = (0 until wire.operandsLength).map { wire.operands(it) }

        fun expression(id: UInt) = decoded.expressionReferences.getValue(id)

        fun assertReference(
            info: ReferenceInfo,
            actual: CfirSourceExpressionPayload.Reference,
        ) {
            assertEquals(info.reference, actual.name.asString())
            val target = checkNotNull(info.target)
            assertEquals(-2, target.pkgId)
            assertSame(
                declaration(target.index),
                assertInstanceOf(CfirSourceReferenceTarget.Declaration::class.java, actual.target).declaration,
            )
            assertEquals(info.instTysLength, actual.instantiatedTypes.size)
            for (index in 0 until info.instTysLength) assertType(info.instTys(index), actual.instantiatedTypes[index])
            val parent =
                when {
                    info.matchedParentTy == 0u -> {
                        org.cangnova.cangjie.cfir.references.CfirReferenceParentType.Absent
                    }

                    checkNotNull(pkg.allTypes(info.matchedParentTy.toInt() - 1)).kind == TypeKind.Invalid -> {
                        org.cangnova.cangjie.cfir.references.CfirReferenceParentType.Invalid
                    }

                    else -> {
                        error("The fixed fixtures contain no instantiated parent type")
                    }
                }
            assertEquals(parent, actual.matchedParentType)
        }
        when (wire.kind) {
            ExprKind.Block -> {
                val info = wire.info(BlockInfo()) as BlockInfo
                val block = assertInstanceOf(CfirSourceExpressionPayload.Block::class.java, record.payload)
                assertEquals(info.isExpr(operands.size), block.isUnsafe)
                assertEquals(operands.size, block.statements.size)
                operands.forEachIndexed { index, id ->
                    if (info.isExpr(index)) {
                        assertSame(
                            expression(id),
                            assertInstanceOf(CfirSourceSlot.Expression::class.java, block.statements[index]).identity,
                        )
                    } else {
                        assertSame(
                            declaration(id),
                            assertInstanceOf(CfirSourceSlot.Declaration::class.java, block.statements[index]).declaration,
                        )
                    }
                }
            }

            ExprKind.RefExpr -> {
                assertReference(
                    wire.info(ReferenceInfo()) as ReferenceInfo,
                    assertInstanceOf(CfirSourceExpressionPayload.Reference::class.java, record.payload),
                )
            }

            ExprKind.MemberAccess -> {
                val member = assertInstanceOf(CfirSourceExpressionPayload.Member::class.java, record.payload)
                assertSame(expression(operands.single()), member.receiver)
                assertReference(wire.info(ReferenceInfo()) as ReferenceInfo, member.reference)
            }

            ExprKind.CallExpr -> {
                val info = wire.info(CallInfo()) as CallInfo
                val call = assertInstanceOf(CfirSourceExpressionPayload.Call::class.java, record.payload)
                val kind =
                    when (info.callKind) {
                        CallKind.CallDeclaredFunction -> CfirSourceCallKind.DECLARED
                        CallKind.CallStructCreation -> CfirSourceCallKind.STRUCT_CREATION
                        else -> error("Unexpected fixed call ${info.callKind}")
                    }
                assertEquals(kind, call.kind)
                assertEquals(info.hasSideEffect, call.hasSideEffect)
                assertSame(expression(operands.first()), call.base)
                assertEquals(operands.drop(1).map(::expression), call.arguments)
            }

            ExprKind.InvalidExpr -> {
                val info = wire.info(FuncArgInfo()) as FuncArgInfo
                val argument = assertInstanceOf(CfirSourceExpressionPayload.Argument::class.java, record.payload)
                assertSame(expression(operands.single()), argument.value)
                assertEquals(info.isDefaultVal, argument.isDefaultValue)
                assertEquals(info.withInout, argument.withInout)
            }

            ExprKind.ReturnExpr -> {
                val returned = assertInstanceOf(CfirSourceExpressionPayload.Return::class.java, record.payload)
                assertSame(expression(operands.single()), returned.value)
                assertTrue(returned.function in graph.functionBodies)
                assertSame(returned.function, record.context)
            }

            else -> {
                fail<Unit>("Unexpected fixed expression ${wire.kind}")
            }
        }
    }
}

/**
 * 只读 wire 验收。所有 UInt 只在所属实际表内解释；TP 身份来自 declPtr 和 owner 的 ordinal。
 * 类型语义比较递归保留有序重复槽，不要求等值类型分配不同 ID，也不要求 native/JVM 编号相同。
 */
private class FrozenTypesGraph(
    private val pkg: Package,
) {
    val typeCount: Int get() = pkg.allTypesLength
    private val declarations = (1..pkg.allDeclsLength).map { it.toUInt() }
    private val expressions = (1..pkg.allExprsLength).map { it.toUInt() }
    private val labels = mutableMapOf<UInt, String>()

    fun assertFixture(
        fixture: FrozenTypesFixture,
        producerVersion: String,
    ) {
        assertEquals(producerVersion, pkg.version)
        assertEquals(fixture.packageName, pkg.fullPkgName)
        assertEquals(fixture.declarationCount, pkg.allDeclsLength, "该 sourceSHA 的完整 native D 表")
        assertEquals(fixture.expressionCount, pkg.allExprsLength, "该 sourceSHA 的完整 native E 表")
        buildDeclarationLabels()
        val owner = named(fixture.ownerName, DeclKind.InterfaceDecl)
        val info = declInfo(owner, DeclInfo.InterfaceInfo, InterfaceInfo())
        val methods = (0 until info.bodyLength).map { info.body(it) }
        assertEquals(fixture.methods, methods.map { decl(it).identifier })
        methods.forEach { method ->
            assertTrue(hasAttribute(method, Attribute.DEFAULT))
            assertNotEquals(0u, functionBody(method).body, "实际默认方法正文非零")
            assertEquals(ExprKind.Block, expr(functionBody(method).body).kind)
        }
        assertEquals(
            methods.toSet(),
            declarations
                .filter {
                    decl(it).kind == DeclKind.FuncDecl && functionBody(it).body != 0u
                }.toSet(),
            "只有原生选择的六个/五个默认方法有正文",
        )
        when (fixture) {
            FrozenTypesFixture.ORDERED_ALIAS_ROLES -> assertAliasRoles()
            FrozenTypesFixture.FUNCTION_ABI -> assertFunctionAbi()
        }
        assertClosure()
    }

    private fun assertAliasRoles() {
        val pair = named("Pair", DeclKind.TypeAliasDecl)
        val link = named("PairLink", DeclKind.TypeAliasDecl)
        val intPair = named("IntPair", DeclKind.TypeAliasDecl)
        val chain = named("IntPairChain", DeclKind.TypeAliasDecl)
        val carrier = named("Carrier", DeclKind.ClassDecl)
        val pairOf = named("pairOf", DeclKind.FuncDecl)
        val pairT = ownTypeParameters(pair, listOf("T")).single()
        val linkT = ownTypeParameters(link, listOf("T")).single()
        val carrierParameters = ownTypeParameters(carrier, listOf("T", "U"))
        val functionT = ownTypeParameters(pairOf, listOf("T")).single()
        val t = carrierParameters[0]
        val u = carrierParameters[1]
        assertEquals(5, listOf(pairT, linkT, t, u, functionT).toSet().size, "同名 T 的声明身份不能合并")
        nominal(decl(pair).type, TypeKind.Type, pair, listOf(decl(pairT).type))
        tuple(aliasRhs(pair), listOf(decl(pairT).type, decl(pairT).type))
        nominal(decl(link).type, TypeKind.Type, link, listOf(decl(linkT).type))
        nominal(aliasRhs(link), TypeKind.Type, pair, listOf(decl(linkT).type))
        nominal(decl(intPair).type, TypeKind.Type, intPair, emptyList())
        nominal(aliasRhs(intPair), TypeKind.Type, link, listOf(primitive(TypeKind.Int64)))
        nominal(decl(chain).type, TypeKind.Type, chain, emptyList())
        nominal(aliasRhs(chain), TypeKind.Type, intPair, emptyList())
        nominal(decl(carrier).type, TypeKind.Class, carrier, listOf(decl(t).type, decl(u).type))
        val classInfo = declInfo(carrier, DeclInfo.ClassInfo, ClassInfo())
        val classMethods = (0 until classInfo.bodyLength).map { classInfo.body(it) }
        assertEquals(listOf("asThis", "asNominal", "choose", "pair", "init"), classMethods.map { decl(it).identifier })
        classMethods.forEach { assertEquals(0u, functionBody(it).body, "Carrier 普通方法及隐式 init 的 native body 为 0") }
        nominal(signature("asThis", emptyList()), TypeKind.Class, carrier, listOf(decl(t).type, decl(u).type), isThis = true)
        nominal(signature("asNominal", emptyList()), TypeKind.Class, carrier, listOf(decl(t).type, decl(u).type))
        assertTypeEquals(decl(u).type, signature("choose", listOf(decl(t).type, decl(u).type, decl(t).type)))
        nominal(signature("pair", listOf(decl(t).type)), TypeKind.Type, pair, listOf(decl(t).type))
        nominal(signature("pairOf", listOf(decl(functionT).type)), TypeKind.Type, pair, listOf(decl(functionT).type))
        val i64 = primitive(TypeKind.Int64)
        val bool = primitive(TypeKind.Bool)
        assertTypeEquals(bool, signature("orderedSlots", listOf(i64, bool, i64)))
        assertTypeEquals(bool, signature("reorderedSlots", listOf(bool, i64, i64)))
        assertTypeEquals(i64, signature("repeatedReturn", listOf(i64, i64)))
        nominal(signature("aliasUse", listOf(decl(chain).type)), TypeKind.Type, chain, emptyList())
        val expandedTuple = returnedValue("aliasUse")
        tuple(expr(expandedTuple).type, listOf(i64, i64))
        reference(expandedTuple, parameters(named("aliasUse", DeclKind.FuncDecl)).single())
        assertEquals(
            TypeKind.Type,
            type(decl(parameters(named("aliasUse", DeclKind.FuncDecl)).single()).type).kind,
            "显式参数类型与 RefExpr 展开类型分别验收",
        )
        val tupleType = expr(returnedValue("tupleUse")).type
        tuple(tupleType, listOf(i64, i64))
        assertTypeEquals(tupleType, signature("tupleUse", listOf(tupleType)))
        val inner = decl(parameters(named("functionReturn", DeclKind.FuncDecl)).single()).type
        functionType(inner, listOf(i64, bool, i64), bool)
        assertTypeEquals(inner, signature("functionReturn", listOf(inner)))
        reference(returnedValue("functionReturn"), parameters(named("functionReturn", DeclKind.FuncDecl)).single())
        assertTypeEquals(bool, signature("functionUse", listOf(inner, i64, bool, i64)))
        val functionUse = named("functionUse", DeclKind.FuncDecl)
        call(returnedValue("functionUse"), parameters(functionUse).first(), parameters(functionUse).drop(1), CallKind.CallStructCreation)
        val carrierUse = named("carrierUse", DeclKind.FuncDecl)
        val concrete = decl(parameters(carrierUse).single()).type
        nominal(concrete, TypeKind.Class, carrier, listOf(i64, bool))
        assertTypeEquals(concrete, signature("carrierUse", listOf(concrete)))
        val carrierCall = returnedValue("carrierUse")
        val member =
            call(carrierCall, named("asThis", DeclKind.FuncDecl), emptyList(), CallKind.CallDeclaredFunction, ExprKind.MemberAccess)
        reference(operands(member).single(), parameters(carrierUse).single())
        nominal(functionType(expr(member).type, emptyList(), null), TypeKind.Class, carrier, listOf(i64, bool), isThis = true)
        assertTypeEquals(concrete, expr(carrierCall).type)
        val parent = exprInfo(member, ExprInfo.ReferenceInfo, ReferenceInfo()).matchedParentTy
        assertEquals(TypeKind.Invalid, type(parent).kind, "官方保留非零 Invalid parent 槽，不能擅改为缺省 0")
        val arrayMethod = named("publicArrayUse", DeclKind.FuncDecl)
        val array = decl(parameters(arrayMethod).single()).type
        publicArray(array, publicArray(typeArgs(array).single(), i64))
        assertTypeEquals(array, signature("publicArrayUse", listOf(array)))
        reference(returnedValue("publicArrayUse"), parameters(arrayMethod).single())
        assertTypeEquals(array, expr(returnedValue("publicArrayUse")).type)
    }

    private fun assertFunctionAbi() {
        val i32 = primitive(TypeKind.Int32)
        val i64 = primitive(TypeKind.Int64)
        val ordered = listOf(i32, i64, i32)
        assertTypeEquals(i32, signature("cjOrdered", ordered))
        assertTypeEquals(i32, signature("cOrdered", ordered, isC = true))
        assertTypeEquals(i32, signature("s4ForeignFixed", ordered, isC = true))
        assertTypeEquals(i32, signature("s4ForeignVariadic", ordered, isC = true, variadic = true))
        listOf("cjOrdered", "cOrdered", "s4ForeignFixed", "s4ForeignVariadic").forEach {
            assertEquals(0u, functionBody(named(it, DeclKind.FuncDecl)).body)
        }
        val alias = named("OrderedC", DeclKind.TypeAliasDecl)
        nominal(decl(alias).type, TypeKind.Type, alias, emptyList())
        val cFunction = aliasRhs(alias)
        functionType(cFunction, ordered, i32, isC = true)
        nominal(signature("callback", emptyList()), TypeKind.Type, alias, emptyList())
        reference(returnedValue("callback"), named("cOrdered", DeclKind.FuncDecl))
        assertTypeEquals(cFunction, expr(returnedValue("callback")).type, "callback 的表达式展开为 CFunc，显式返回仍为 OrderedC")
        assertTypeEquals(cFunction, signature("callbackUse", listOf(cFunction)))
        val callbackUse = named("callbackUse", DeclKind.FuncDecl)
        reference(returnedValue("callbackUse"), parameters(callbackUse).single())
        assertTypeEquals(cFunction, expr(returnedValue("callbackUse")).type)
        assertTypeEquals(i32, signature("ordinary", ordered))
        val ordinary = named("ordinary", DeclKind.FuncDecl)
        call(returnedValue("ordinary"), named("cjOrdered", DeclKind.FuncDecl), parameters(ordinary), CallKind.CallDeclaredFunction)
        foreignBody("fixed", "s4ForeignFixed", ordered, i32)
        foreignBody("variadic", "s4ForeignVariadic", ordered + i32, i32)
    }

    /** 两条已保存的 unsafe initializer 路径包括局部声明与 return 的共享绑定。 */
    private fun foreignBody(
        name: String,
        target: String,
        argumentTypes: List<UInt>,
        resultType: UInt,
    ) {
        val function = named(name, DeclKind.FuncDecl)
        assertTypeEquals(resultType, signature(name, argumentTypes))
        val slots = block(functionBody(function).body, listOf(false, true), unsafe = false)
        val result = slots[0]
        assertEquals(DeclKind.VarDecl, decl(result).kind)
        assertEquals("result", decl(result).identifier)
        val initializer = declInfo(result, DeclInfo.VarInfo, VarInfo()).initializer
        val invocation = block(initializer, listOf(true), unsafe = true).single()
        assertTypeEquals(resultType, expr(initializer).type)
        call(invocation, named(target, DeclKind.FuncDecl), parameters(function), CallKind.CallDeclaredFunction)
        assertTypeEquals(resultType, expr(invocation).type)
        assertEquals(ExprKind.ReturnExpr, expr(slots[1]).kind)
        reference(operands(slots[1]).single(), result)
    }

    private fun ownTypeParameters(
        owner: UInt,
        names: List<String>,
    ): List<UInt> {
        val generic = checkNotNull(decl(owner).generic)
        val ids = (0 until generic.typeParametersLength).map { generic.typeParameters(it) }
        assertEquals(names, ids.map { decl(it).identifier })
        assertEquals(0, generic.constraintsLength, "这两个候选没有 where constraints")
        ids.forEachIndexed { ordinal, id ->
            assertEquals(DeclKind.GenericParamDecl, decl(id).kind)
            val info = typeInfo(decl(id).type, SemaTyInfo.GenericTyInfo, GenericTyInfo())
            localTarget(checkNotNull(info.declPtr), id)
            assertEquals("${labels.getValue(owner)}/tp[$ordinal]", labels.getValue(id), "绑定通过 owner ordinal，不通过 T 的文本")
            assertEquals(0, info.upperBoundsLength)
        }
        return ids
    }

    private fun nominal(
        id: UInt,
        kind: UShort,
        target: UInt,
        arguments: List<UInt>,
        isThis: Boolean = false,
    ) {
        assertEquals(kind, type(id).kind)
        val info = typeInfo(id, SemaTyInfo.CompositeTyInfo, CompositeTyInfo())
        localTarget(checkNotNull(info.declPtr), target)
        assertEquals(isThis, info.isThisTy)
        assertTypesEqual(arguments, typeArgs(id))
    }

    private fun publicArray(
        id: UInt,
        element: UInt,
    ): UInt {
        assertEquals(TypeKind.Struct, type(id).kind, "普通 std.core.Array 是 nominal struct")
        val info = typeInfo(id, SemaTyInfo.CompositeTyInfo, CompositeTyInfo())
        val target = checkNotNull(info.declPtr)
        externalTarget(target)
        assertEquals("std.core", pkg.imports(target.pkgId))
        assertEquals("_CNat5ArrayIG_E", target.decl)
        assertEquals(0u, target.index)
        assertFalse(info.isThisTy)
        assertTypesEqual(listOf(element), typeArgs(id))
        return id
    }

    private fun tuple(
        id: UInt,
        elements: List<UInt>,
    ) {
        assertEquals(TypeKind.Tuple, type(id).kind)
        assertEquals(SemaTyInfo.NONE, type(id).infoType)
        assertTypesEqual(elements, typeArgs(id))
    }

    /** SemaTy.typeArgs 只有参数；retType 独立，重复参数和重复返回不因共享 ID 丢槽。 */
    private fun functionType(
        id: UInt,
        arguments: List<UInt>,
        result: UInt?,
        isC: Boolean = false,
        variadic: Boolean = false,
    ): UInt {
        assertEquals(TypeKind.Func, type(id).kind)
        val info = typeInfo(id, SemaTyInfo.FuncTyInfo, FuncTyInfo())
        assertTypesEqual(arguments, typeArgs(id))
        if (result != null) assertTypeEquals(result, info.retType)
        type(info.retType)
        assertEquals(isC, info.isC)
        assertEquals(variadic, info.hasVariableLenArg)
        return info.retType
    }

    private fun signature(
        name: String,
        arguments: List<UInt>,
        isC: Boolean = false,
        variadic: Boolean = false,
    ): UInt {
        val function = named(name, DeclKind.FuncDecl)
        assertTypesEqual(arguments, parameters(function).map { decl(it).type })
        val result = functionType(decl(function).type, arguments, null, isC, variadic)
        assertTypeEquals(result, functionBody(function).retType)
        return result
    }

    private fun returnedValue(name: String): UInt {
        val returned = block(functionBody(named(name, DeclKind.FuncDecl)).body, listOf(true), unsafe = false).single()
        assertEquals(ExprKind.ReturnExpr, expr(returned).kind)
        assertEquals(TypeKind.Nothing, type(expr(returned).type).kind)
        return operands(returned).single()
    }

    private fun block(
        id: UInt,
        flags: List<Boolean>,
        unsafe: Boolean,
    ): List<UInt> {
        assertEquals(ExprKind.Block, expr(id).kind)
        val info = exprInfo(id, ExprInfo.BlockInfo, BlockInfo())
        val children = operands(id)
        assertEquals(flags.size, children.size)
        assertEquals(flags.size + 1, info.isExprLength)
        assertEquals(flags + unsafe, (0 until info.isExprLength).map { info.isExpr(it) })
        return children
    }

    private fun reference(
        id: UInt,
        target: UInt,
    ) {
        assertTrue(expr(id).kind in listOf(ExprKind.RefExpr, ExprKind.MemberAccess))
        val info = exprInfo(id, ExprInfo.ReferenceInfo, ReferenceInfo())
        localTarget(checkNotNull(info.target), target)
        assertEquals(decl(target).identifier, info.reference)
        assertEquals(0, info.instTysLength)
        if (expr(id).kind == ExprKind.RefExpr) {
            assertEquals(emptyList<UInt>(), operands(id))
            assertEquals(0u, info.matchedParentTy)
        }
    }

    private fun call(
        id: UInt,
        target: UInt,
        arguments: List<UInt>,
        kind: UByte,
        baseKind: UShort = ExprKind.RefExpr,
    ): UInt {
        assertEquals(ExprKind.CallExpr, expr(id).kind)
        val info = exprInfo(id, ExprInfo.CallInfo, CallInfo())
        assertEquals(kind, info.callKind)
        assertFalse(info.hasSideEffect)
        val children = operands(id)
        assertEquals(arguments.size + 1, children.size)
        assertEquals(baseKind, expr(children[0]).kind)
        reference(children[0], target)
        arguments.zip(children.drop(1)).forEach { (parameter, argument) ->
            assertEquals(ExprKind.InvalidExpr, expr(argument).kind, "原生 FuncArg wrapper 的 kind 是 InvalidExpr")
            val argumentInfo = exprInfo(argument, ExprInfo.FuncArgInfo, FuncArgInfo())
            assertFalse(argumentInfo.withInout)
            assertFalse(argumentInfo.isDefaultVal)
            val value = operands(argument).single()
            reference(value, parameter)
            assertTypeEquals(decl(parameter).type, expr(argument).type)
            assertTypeEquals(expr(value).type, expr(argument).type)
        }
        return children[0]
    }

    /** 完整 D 表的规范身份：命名 owner、自己的 TP ordinal、自己的参数 ordinal 和正文局部声明。 */
    private fun buildDeclarationLabels() {
        declarations.filter { decl(it).kind !in listOf(DeclKind.FuncParam, DeclKind.GenericParamDecl, DeclKind.VarDecl) }.forEach {
            bindLabel(it, "${decl(it).kind}:${decl(it).identifier}")
        }
        declarations.forEach { owner ->
            val generic = decl(owner).generic
            if (generic != null) {
                (0 until generic.typeParametersLength).forEach {
                    bindLabel(
                        generic.typeParameters(it),
                        "${labels.getValue(owner)}/tp[$it]",
                    )
                }
            }
            if (decl(owner).kind == DeclKind.FuncDecl) {
                parameters(owner).forEachIndexed { ordinal, id -> bindLabel(id, "${labels.getValue(owner)}/param[$ordinal]") }
                val body = functionBody(owner).body
                if (body != 0u) {
                    assertEquals(ExprKind.Block, expr(body).kind)
                    val info = exprInfo(body, ExprInfo.BlockInfo, BlockInfo())
                    operands(body).forEachIndexed { ordinal, id ->
                        if (!info.isExpr(ordinal)) bindLabel(id, "${labels.getValue(owner)}/local[$ordinal]:${decl(id).identifier}")
                    }
                }
            }
        }
        assertEquals(declarations.toSet(), labels.keys, "D 闭包不能遗漏参数、TP、局部声明或 implicit init")
        assertEquals(declarations.size, labels.values.toSet().size, "真实声明身份不能被同名合并")
    }

    private fun bindLabel(
        id: UInt,
        label: String,
    ) {
        decl(id)
        assertNull(labels.put(id, label), "声明 $id 不能同时绑定不同 owner/ordinal")
    }

    /** 遍历实际保存根、声明成员、参数、initializer、引用及类型边，拒绝孤立 D/E 表项。 */
    private fun assertClosure() {
        val seenD = mutableSetOf<UInt>()
        val seenE = mutableSetOf<UInt>()
        val seenT = mutableSetOf<UInt>()
        lateinit var visitD: (UInt) -> Unit
        lateinit var visitE: (UInt) -> Unit
        lateinit var visitT: (UInt) -> Unit

        fun visitFullId(id: FullId) {
            if (id.pkgId == -2) visitD(id.index) else externalTarget(id)
        }
        visitT = { id ->
            val value = type(id)
            if (seenT.add(id)) {
                typeArgs(id).forEach { visitT(it) }
                when (value.infoType) {
                    SemaTyInfo.NONE -> {
                        Unit
                    }

                    SemaTyInfo.FuncTyInfo -> {
                        visitT(typeInfo(id, SemaTyInfo.FuncTyInfo, FuncTyInfo()).retType)
                    }

                    SemaTyInfo.CompositeTyInfo -> {
                        visitFullId(checkNotNull(typeInfo(id, SemaTyInfo.CompositeTyInfo, CompositeTyInfo()).declPtr))
                    }

                    SemaTyInfo.GenericTyInfo -> {
                        val info = typeInfo(id, SemaTyInfo.GenericTyInfo, GenericTyInfo())
                        visitFullId(checkNotNull(info.declPtr))
                        (0 until info.upperBoundsLength).forEach { visitT(info.upperBounds(it)) }
                    }

                    else -> {
                        fail<Unit>("本批 nominal Array 不能伪装成 RawArray payload：${value.infoType}")
                    }
                }
            }
        }
        visitD = { id ->
            if (seenD.add(id)) {
                val value = decl(id)
                visitT(value.type)
                value.generic?.let { generic ->
                    assertEquals(0, generic.constraintsLength)
                    (0 until generic.typeParametersLength).forEach { visitD(generic.typeParameters(it)) }
                }
                value.genericDecl?.let { genericDecl ->
                    if (genericDecl.pkgId == -1) {
                        assertEquals(0u, genericDecl.index)
                        assertTrue(genericDecl.decl.isNullOrEmpty())
                    } else {
                        visitFullId(genericDecl)
                    }
                }
                (0 until value.dependenciesLength).forEach { visitFullId(checkNotNull(value.dependencies(it))) }
                when (value.kind) {
                    DeclKind.FuncDecl -> {
                        val body = functionBody(id)
                        parameters(id).forEach { visitD(it) }
                        visitT(body.retType)
                        if (body.body != 0u) visitE(body.body)
                    }

                    DeclKind.TypeAliasDecl -> {
                        visitT(aliasRhs(id))
                    }

                    DeclKind.ClassDecl -> {
                        val info = declInfo(id, DeclInfo.ClassInfo, ClassInfo())
                        (0 until info.bodyLength).forEach { visitD(info.body(it)) }
                        (0 until info.inheritedTypesLength).forEach { visitT(info.inheritedTypes(it)) }
                    }

                    DeclKind.InterfaceDecl -> {
                        val info = declInfo(id, DeclInfo.InterfaceInfo, InterfaceInfo())
                        (0 until info.bodyLength).forEach { visitD(info.body(it)) }
                        (0 until info.inheritedTypesLength).forEach { visitT(info.inheritedTypes(it)) }
                    }

                    DeclKind.FuncParam -> {
                        assertEquals(0u, declInfo(id, DeclInfo.ParamInfo, ParamInfo()).defaultVal)
                    }

                    DeclKind.GenericParamDecl -> {
                        assertEquals(TypeKind.Generic, type(value.type).kind)
                        localTarget(checkNotNull(typeInfo(value.type, SemaTyInfo.GenericTyInfo, GenericTyInfo()).declPtr), id)
                    }

                    DeclKind.VarDecl -> {
                        visitE(declInfo(id, DeclInfo.VarInfo, VarInfo()).initializer)
                    }

                    else -> {
                        fail<Unit>("官方两例没有此声明种类：${value.kind}")
                    }
                }
            }
        }
        visitE = { id ->
            if (seenE.add(id)) {
                val value = expr(id)
                visitT(value.type)
                assertEquals(0u, value.mapExpr, "本批没有 loop 或 side-effect map 回边")
                val children = operands(id)
                if (value.kind == ExprKind.Block) {
                    val info = exprInfo(id, ExprInfo.BlockInfo, BlockInfo())
                    assertEquals(children.size + 1, info.isExprLength)
                    children.forEachIndexed { ordinal, child -> if (info.isExpr(ordinal)) visitE(child) else visitD(child) }
                } else {
                    children.forEach { visitE(it) }
                    when (value.kind) {
                        ExprKind.RefExpr, ExprKind.MemberAccess -> {
                            val info = exprInfo(id, ExprInfo.ReferenceInfo, ReferenceInfo())
                            visitFullId(checkNotNull(info.target))
                            (0 until info.instTysLength).forEach { visitT(info.instTys(it)) }
                            if (info.matchedParentTy != 0u) visitT(info.matchedParentTy)
                            assertEquals(if (value.kind == ExprKind.RefExpr) 0 else 1, children.size)
                        }

                        ExprKind.ReturnExpr -> {
                            assertEquals(ExprInfo.NONE, value.infoType)
                            assertEquals(1, children.size)
                            assertEquals(TypeKind.Nothing, type(value.type).kind)
                        }

                        ExprKind.CallExpr -> {
                            exprInfo(id, ExprInfo.CallInfo, CallInfo())
                            assertTrue(children.isNotEmpty())
                            children.drop(1).forEach { assertEquals(ExprKind.InvalidExpr, expr(it).kind) }
                        }

                        ExprKind.InvalidExpr -> {
                            exprInfo(id, ExprInfo.FuncArgInfo, FuncArgInfo())
                            assertEquals(1, children.size)
                        }

                        else -> {
                            fail<Unit>("官方两例没有此保存表达式：${value.kind}")
                        }
                    }
                }
            }
        }
        declarations.filter { decl(it).isTopLevel }.forEach { visitD(it) }
        assertEquals(declarations.toSet(), seenD, "完整声明闭包必须从真实顶层保存根可达")
        assertEquals(expressions.toSet(), seenE, "完整表达式闭包包含原默认正文、unsafe initializer 和所有 FuncArg wrapper")
        declarations.forEach { assertTrue(decl(it).type in seenT) }
        expressions.forEach { assertTrue(expr(it).type in seenT) }
    }

    /** 消去表编号后的完整 D/E 类型角色，仅作固定输入合同，不充当 reader 自比期望。 */
    fun declarationShapes(): Map<String, String> =
        declarations.associate { id ->
            val value = decl(id)
            val generic = value.generic
            val genericShape =
                if (generic == null) {
                    "none"
                } else {
                    (0 until generic.typeParametersLength).map { labels.getValue(generic.typeParameters(it)) }.toString()
                }
            val genericDeclShape =
                value.genericDecl?.let {
                    if (it.pkgId == -1 && it.index == 0u && it.decl.isNullOrEmpty()) "none" else targetShape(it)
                } ?: "none"
            val dependencies = (0 until value.dependenciesLength).map { targetShape(checkNotNull(value.dependencies(it))) }
            val detail =
                when (value.kind) {
                    DeclKind.FuncDecl -> {
                        val body = functionBody(id)
                        "params=${parameters(
                            id,
                        ).map { labels.getValue(it) }};ret=${typeShape(body.retType)};body=${optionalExpressionShape(body.body)}"
                    }

                    DeclKind.TypeAliasDecl -> {
                        "rhs=${typeShape(aliasRhs(id))}"
                    }

                    DeclKind.ClassDecl -> {
                        val info = declInfo(id, DeclInfo.ClassInfo, ClassInfo())
                        "members=${(0 until info.bodyLength).map {
                            labels.getValue(
                                info.body(it),
                            )
                        }};supers=${(0 until info.inheritedTypesLength).map { typeShape(info.inheritedTypes(it)) }}"
                    }

                    DeclKind.InterfaceDecl -> {
                        val info = declInfo(id, DeclInfo.InterfaceInfo, InterfaceInfo())
                        "members=${(0 until info.bodyLength).map {
                            labels.getValue(
                                info.body(it),
                            )
                        }};supers=${(0 until info.inheritedTypesLength).map { typeShape(info.inheritedTypes(it)) }}"
                    }

                    DeclKind.FuncParam -> {
                        val info = declInfo(id, DeclInfo.ParamInfo, ParamInfo())
                        "named=${info.isNamedParam};member=${info.isMemberParam};default=${optionalExpressionShape(info.defaultVal)}"
                    }

                    DeclKind.GenericParamDecl -> {
                        "tp=${labels.getValue(id)}"
                    }

                    DeclKind.VarDecl -> {
                        val info = declInfo(id, DeclInfo.VarInfo, VarInfo())
                        "var=${info.isVar};const=${info.isConst};initializer=${expressionShape(info.initializer)}"
                    }

                    else -> {
                        fail<String>("未验收的声明 ${value.kind}")
                    }
                }
            labels.getValue(id) to
                "${value.kind}:${value.identifier};top=${value.isTopLevel};type=${typeShape(
                    value.type,
                )};generic=$genericShape;genericDecl=$genericDeclShape;dependencies=$dependencies;default=${hasAttribute(
                    id,
                    Attribute.DEFAULT,
                )};$detail"
        }

    private fun typeShape(id: UInt): String {
        val value = type(id)
        val args = typeArgs(id).map { typeShape(it) }
        val info =
            when (value.infoType) {
                SemaTyInfo.NONE -> {
                    "none"
                }

                SemaTyInfo.FuncTyInfo -> {
                    typeInfo(id, SemaTyInfo.FuncTyInfo, FuncTyInfo()).let {
                        "ret=${typeShape(it.retType)};C=${it.isC};variadic=${it.hasVariableLenArg}"
                    }
                }

                SemaTyInfo.CompositeTyInfo -> {
                    typeInfo(id, SemaTyInfo.CompositeTyInfo, CompositeTyInfo()).let {
                        "decl=${targetShape(checkNotNull(it.declPtr))};This=${it.isThisTy}"
                    }
                }

                SemaTyInfo.GenericTyInfo -> {
                    typeInfo(id, SemaTyInfo.GenericTyInfo, GenericTyInfo()).let { info ->
                        "tp=${targetShape(
                            checkNotNull(info.declPtr),
                        )};uppers=${(0 until info.upperBoundsLength).map { typeShape(info.upperBounds(it)) }}"
                    }
                }

                else -> {
                    fail<String>("不能以 RawArray 代替公共 nominal Array")
                }
            }
        return "${value.kind}($args;$info)"
    }

    private fun expressionShape(id: UInt): String {
        val value = expr(id)
        val children = operands(id)
        val detail =
            when (value.kind) {
                ExprKind.Block -> {
                    exprInfo(id, ExprInfo.BlockInfo, BlockInfo()).let { info ->
                        "unsafe=${info.isExpr(children.size)};slots=${children.mapIndexed {
                            ordinal,
                            child,
                            ->
                            if (info.isExpr(ordinal)) "E:${expressionShape(child)}" else "D:${labels.getValue(child)}"
                        }}"
                    }
                }

                ExprKind.RefExpr, ExprKind.MemberAccess -> {
                    exprInfo(id, ExprInfo.ReferenceInfo, ReferenceInfo()).let { info ->
                        "ref=${info.reference};target=${targetShape(
                            checkNotNull(info.target),
                        )};inst=${(0 until info.instTysLength).map {
                            typeShape(
                                info.instTys(it),
                            )
                        }};parent=${if (info.matchedParentTy == 0u) {
                            "none"
                        } else {
                            typeShape(
                                info.matchedParentTy,
                            )
                        }};operands=${children.map { expressionShape(it) }}"
                    }
                }

                ExprKind.CallExpr -> {
                    exprInfo(id, ExprInfo.CallInfo, CallInfo()).let {
                        "call=${it.callKind};sideEffect=${it.hasSideEffect};operands=${children.map { expressionShape(it) }}"
                    }
                }

                ExprKind.InvalidExpr -> {
                    exprInfo(id, ExprInfo.FuncArgInfo, FuncArgInfo()).let {
                        "inout=${it.withInout};default=${it.isDefaultVal};operands=${children.map { expressionShape(it) }}"
                    }
                }

                ExprKind.ReturnExpr -> {
                    "operands=${children.map { expressionShape(it) }}"
                }

                else -> {
                    fail<String>("未验收的表达式 ${value.kind}")
                }
            }
        return "${value.kind}:${typeShape(value.type)};$detail"
    }

    private fun optionalExpressionShape(id: UInt): String = if (id == 0u) "none" else expressionShape(id)

    private fun targetShape(id: FullId): String =
        if (id.pkgId == -2) {
            labels.getValue(id.index)
        } else {
            externalTarget(id)
            "${pkg.imports(id.pkgId)}:${id.decl}"
        }

    private fun externalTarget(id: FullId) {
        assertTrue(id.pkgId >= 0 && id.pkgId < pkg.importsLength, "非法外部FullId: pkg=${id.pkgId}, index=${id.index}, decl=${id.decl}")
        assertEquals(0u, id.index)
        assertFalse(id.decl.isNullOrEmpty())
    }

    private fun localTarget(
        id: FullId,
        target: UInt,
    ) {
        assertEquals(-2, id.pkgId, "当前包 FullId 的 native 编号为 -2")
        assertEquals(target, id.index, "必须绑定当前实际 D 表的同一声明")
        decl(target)
    }

    private fun primitive(kind: UShort): UInt = (1..pkg.allTypesLength).map { it.toUInt() }.first { type(it).kind == kind }

    private fun assertTypeEquals(
        expected: UInt,
        actual: UInt,
        message: String? = null,
    ) = assertEquals(typeShape(expected), typeShape(actual), message)

    private fun assertTypesEqual(
        expected: List<UInt>,
        actual: List<UInt>,
    ) = assertEquals(
        expected.map {
            typeShape(it)
        },
        actual.map { typeShape(it) },
        "有序向量保留长度、重复槽与真实绑定",
    )

    private fun typeArgs(id: UInt): List<UInt> = type(id).let { value -> (0 until value.typeArgsLength).map { value.typeArgs(it) } }

    private fun operands(id: UInt): List<UInt> = expr(id).let { value -> (0 until value.operandsLength).map { value.operands(it) } }

    private fun named(
        name: String,
        kind: UShort,
    ): UInt = declarations.single { decl(it).identifier == name && decl(it).kind == kind }

    private fun aliasRhs(id: UInt): UInt = declInfo(id, DeclInfo.AliasInfo, AliasInfo()).aliasedTy

    private fun functionBody(id: UInt): FuncBody = checkNotNull(declInfo(id, DeclInfo.FuncInfo, FuncInfo()).funcBody)

    private fun parameters(id: UInt): List<UInt> {
        val body = functionBody(id)
        assertEquals(1, body.paramListsLength)
        val list = checkNotNull(body.paramLists(0))
        assertEquals(list.paramsLength, list.desugarsLength)
        return (0 until list.paramsLength).map {
            assertEquals(0u, list.desugars(it), "两例没有默认实参 helper；variadic 的 ... 不是参数")
            val parameter = list.params(it)
            assertEquals(DeclKind.FuncParam, decl(parameter).kind)
            parameter
        }
    }

    private fun decl(id: UInt): Decl {
        assertTrue(id > 0u && id.toLong() <= pkg.allDeclsLength, "声明索引 $id 缺失或越界")
        return checkNotNull(pkg.allDecls(id.toInt() - 1))
    }

    private fun expr(id: UInt): Expr {
        assertTrue(id > 0u && id.toLong() <= pkg.allExprsLength, "表达式索引 $id 缺失或越界")
        return checkNotNull(pkg.allExprs(id.toInt() - 1))
    }

    private fun type(id: UInt): SemaTy {
        assertTrue(id > 0u && id.toLong() <= pkg.allTypesLength, "类型索引 $id 缺失或越界")
        return checkNotNull(pkg.allTypes(id.toInt() - 1))
    }

    private fun <T : Table> declInfo(
        id: UInt,
        kind: UByte,
        table: T,
    ): T {
        assertEquals(kind, decl(id).infoType)
        assertNotNull(decl(id).info(table))
        return table
    }

    private fun <T : Table> exprInfo(
        id: UInt,
        kind: UByte,
        table: T,
    ): T {
        assertEquals(kind, expr(id).infoType)
        assertNotNull(expr(id).info(table))
        return table
    }

    private fun <T : Table> typeInfo(
        id: UInt,
        kind: UByte,
        table: T,
    ): T {
        assertEquals(kind, type(id).infoType)
        assertNotNull(type(id).info(table))
        return table
    }

    private fun hasAttribute(
        id: UInt,
        attribute: Attribute,
    ): Boolean {
        val word = attribute.ordinal / 64
        assertTrue(word < decl(id).attributesLength, "必须保留官方属性向量")
        return decl(id).attributes(word) and (1uL shl (attribute.ordinal % 64)) != 0uL
    }
}
