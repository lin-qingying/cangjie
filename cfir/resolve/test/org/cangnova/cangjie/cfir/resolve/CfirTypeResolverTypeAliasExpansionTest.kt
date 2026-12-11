@file:OptIn(
    org.cangnova.cangjie.cfir.CfirImplementationDetail::class,
    org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProviderInternals::class,
)

package org.cangnova.cangjie.cfir.resolve

import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider

import com.intellij.lang.LighterASTNode
import com.intellij.openapi.util.Ref
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.util.diff.FlyweightCapableTreeStructure
import org.cangnova.cangjie.AnalysisFlags
import org.cangnova.cangjie.LanguageVersion
import org.cangnova.cangjie.LanguageVersionSettings
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.cfir.ScopeSession
import org.cangnova.cangjie.cfir.builder.buildQualifierPart
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeAlias
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameter
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.resolve.providers.CfirAccessibilityChecker
import org.cangnova.cangjie.cfir.resolve.providers.CfirLibrarySessionProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolNamesProviderWithoutCallables
import org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider
import org.cangnova.cangjie.cfir.scopes.CfirDefaultImportsProviderHolder
import org.cangnova.cangjie.cfir.scopes.CfirScopeProvider
import org.cangnova.cangjie.cfir.scopes.CfirTypeScope
import org.cangnova.cangjie.cfir.session.CfirBuiltinTypes
import org.cangnova.cangjie.cfir.session.CfirLanguageSettingsComponent
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirLazyDeclarationResolver
import org.cangnova.cangjie.cfir.symbols.CfirDummyCompilerLazyDeclarationResolver
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.ConeClassLikeLookupTagWithFixedSymbol
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.AbbreviatedTypeAttribute
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypePreparator
import org.cangnova.cangjie.cfir.types.abbreviatedType
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.types.withAbbreviation
import org.cangnova.cangjie.cfir.types.withAttributes
import org.cangnova.cangjie.cfir.types.builder.buildBasicTypeRef
import org.cangnova.cangjie.cfir.types.builder.buildUserTypeRef
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.source.CjBinarySourceElement
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjRealSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.type.model.CangJieTypeMarker
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

/**
 * 独立锁定 `cfir:resolve` 对 typealias 的底层语义：
 * 当调用方显式要求 `expandTypeAliases = false` 时，resolver 必须保留 `ConeTypeAliasType`，
 * 不能在底层把声明侧 typealias 直接抹平成展开后的基础类型。
 */
class CfirTypeResolverTypeAliasExpansionTest {
    /**
     * 验证调用方关闭 typealias 展开时保留 [ConeTypeAliasType]。
     */
    @Test
    fun `resolveType preserves typealias when expansion is disabled`() {
        val aliasClassId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val resolver = createResolverForTypeAlias(aliasClassId)
        val typeRef = buildUserTypeRef {
            source = testSourceElement()
            qualifier += buildQualifierPart {
                source = this@buildUserTypeRef.source
                name = aliasClassId.shortClassName
            }
        }

        val preservedType = resolver.resolveType(
            typeRef = typeRef,
            configuration = TypeResolutionConfiguration.EMPTY,
            areBareTypesAllowed = false,
            isOperandOfIsOperator = false,
            resolveDeprecations = true,
            supertypeSupplier = SupertypeSupplier.Default,
            expandTypeAliases = false,
        ).type

        val aliasType = assertInstanceOf(ConeTypeAliasType::class.java, preservedType)
        assertEquals(aliasClassId, aliasType.classId)
        assertEquals(ConePrimitiveType.INT64, aliasType.expandedType)
        assertFalse(aliasType is ConeErrorType, "保留 typealias 语义时不能退化成错误类型。")

        val expandedType = resolver.resolveType(
            typeRef = typeRef,
            configuration = TypeResolutionConfiguration.EMPTY,
            areBareTypesAllowed = false,
            isOperandOfIsOperator = false,
            resolveDeprecations = true,
            supertypeSupplier = SupertypeSupplier.Default,
            expandTypeAliases = true,
        ).type

        assertEquals(ConePrimitiveType.INT64, expandedType)
        assertFalse(expandedType is ConeTypeAliasType, "允许展开时必须返回展开后的真实类型。")
        assertFalse(expandedType is ConeErrorType, "展开后的真实类型不能退化成错误类型。")
    }

    /**
     * 验证全局禁用 typealias 展开会覆盖局部展开请求。
     */
    @Test
    fun `global no alias expansion flag overrides local expansion request`() {
        val aliasClassId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val resolver = createResolverForTypeAlias(
            aliasClassId,
            languageVersionSettings = LanguageVersionSettingsImpl(
                languageVersion = LanguageVersion.LATEST_STABLE,
                analysisFlags = mapOf(AnalysisFlags.expandTypeAliasesInTypeResolution to false),
            ),
        )
        val typeRef = buildUserTypeRef {
            source = testSourceElement()
            qualifier += buildQualifierPart {
                source = this@buildUserTypeRef.source
                name = aliasClassId.shortClassName
            }
        }

        val resolvedType = resolver.resolveType(
            typeRef = typeRef,
            configuration = TypeResolutionConfiguration.EMPTY,
            areBareTypesAllowed = false,
            isOperandOfIsOperator = false,
            resolveDeprecations = true,
            supertypeSupplier = SupertypeSupplier.Default,
            expandTypeAliases = true,
        ).type

        val aliasType = assertInstanceOf(ConeTypeAliasType::class.java, resolvedType)
        assertEquals(aliasClassId, aliasType.classId)
        assertEquals(ConePrimitiveType.INT64, aliasType.expandedType)
    }

    /** SUPER_TYPES 的临时展开产品必须覆盖类型节点缓存的旧展开结果。 */
    @Test
    fun `direct expansion uses supplied alias product instead of cached expansion`() {
        val aliasClassId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val session = createSessionForTypeAlias(aliasClassId)
        val aliasType = ConeTypeAliasType(aliasClassId, expandedType = ConePrimitiveType.INT64)
        val aliasSymbol = session.symbolProvider.getClassLikeSymbolByClassId(aliasClassId)
        var expansionReads = 0

        val expansion = aliasType.directExpansionType(session) { alias ->
            assertEquals(aliasSymbol, alias.symbol)
            expansionReads++
            ConePrimitiveType.FLOAT64
        }

        assertEquals(ConePrimitiveType.FLOAT64, expansion)
        assertEquals(1, expansionReads)
    }

    /** Supplier 暂未发布展开产品时，禁止从旧缓存或声明 typeRef 绕过该边界。 */
    @Test
    fun `direct expansion preserves missing supplied alias product`() {
        val aliasClassId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val session = createSessionForTypeAlias(aliasClassId)
        val aliasType = ConeTypeAliasType(aliasClassId, expandedType = ConePrimitiveType.INT64)
        var expansionReads = 0

        assertNull(aliasType.directExpansionType(session) {
            expansionReads++
            null
        })
        assertEquals(1, expansionReads)
    }

    /** alias 本体、属性和递归子类型都不能用旧节点展开值越过所选来源的产品边界。 */
    @Test
    fun `abbreviation expansion preserves missing selected products throughout the type tree`() {
        val aliasId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val alias = ConeTypeAliasType(aliasId, expandedType = ConePrimitiveType.FLOAT64)
        val carrier = ConePrimitiveType.INT64.withAbbreviation(
            org.cangnova.cangjie.cfir.types.AbbreviatedTypeAttribute(alias),
        )
        val nested = org.cangnova.cangjie.cfir.types.ConeTupleType(listOf(alias, carrier))
        val missing = org.cangnova.cangjie.cfir.resolve.providers.CfirEmptySymbolProvider(session)
        for (symbols in listOf(missing, session.symbolProvider)) {
            fun expand(type: org.cangnova.cangjie.cfir.types.ConeCangJieType) =
                type.fullyExpandedTypeUsingAbbreviation(session, symbols) { null }
            fun assertUnexpanded(type: org.cangnova.cangjie.cfir.types.ConeCangJieType) {
                val restored = assertInstanceOf(ConeTypeAliasType::class.java, type)
                // 属性重写可生成新节点；未展开 alias 的身份与保留字段必须完整一致。
                assertEquals(alias.classId, restored.classId)
                assertEquals(alias.typeArguments, restored.typeArguments)
                assertEquals(alias.expandedType, restored.expandedType)
            }
            assertSame(alias, expand(alias))
            assertUnexpanded(expand(carrier))
            val restoredElements = (expand(nested) as org.cangnova.cangjie.cfir.types.ConeTupleType).elementTypes
            assertEquals(2, restoredElements.size)
            restoredElements.forEach(::assertUnexpanded)
        }
        assertEquals(ConePrimitiveType.INT64, alias.fullyExpandedTypeUsingAbbreviation(session))
    }

    /** 从语法类型引用进入解析器时，阶段 Supplier 仍决定 alias 产品。 */
    @Test
    fun `user type resolution forwards supplied alias product`() {
        val aliasClassId = ClassId(FqName.ROOT, Name.identifier("RemoteAlias"))
        val session = createSessionForTypeAlias(aliasClassId)
        val resolver = CfirTypeResolverImpl(session)
        val typeRef =
            buildUserTypeRef {
                source = testSourceElement()
                qualifier +=
                    buildQualifierPart {
                        source = this@buildUserTypeRef.source
                        name = aliasClassId.shortClassName
                    }
            }
        val supplier =
            object : SupertypeSupplier() {
                override fun forClass(
                    firClass: CfirClassDeclaration,
                    useSiteSession: CfirSession,
                ): List<ConeCangJieType> = SupertypeSupplier.Default.forClass(firClass, useSiteSession)

                override fun expansionForTypeAlias(
                    typeAlias: CfirTypeAlias,
                    useSiteSession: CfirSession,
                ): ConeCangJieType = ConePrimitiveType.FLOAT64
            }

        val resolvedType =
            resolver
                .resolveType(
                    typeRef,
                    TypeResolutionConfiguration.EMPTY,
                    areBareTypesAllowed = false,
                    isOperandOfIsOperator = false,
                    resolveDeprecations = true,
                    supertypeSupplier = supplier,
                    expandTypeAliases = true,
                ).type

        val primitive = assertInstanceOf(ConePrimitiveType::class.java, resolvedType)
        assertEquals(ConePrimitiveType.FLOAT64.kind, primitive.kind)
    }

    /** 同名 provider 不能覆盖 CJO fixed tag 已绑定的原 alias，包括属性中的别名视图。 */
    @Test
    fun `abbreviation expansion keeps fixed alias identity against conflicting providers`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("RemoteAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(createLibraryModuleData("cjo-original"), aliasId) {
                ConePrimitiveType.FLOAT64
            }
        val conflicting =
            createLibraryTypeAlias(createLibraryModuleData("cjo-conflicting"), aliasId) {
                ConePrimitiveType.BOOLEAN
            }
        val selected = TestTypeAliasSymbolProvider(session, conflicting)
        val fixedType = fixedAliasType(original)
        val carrier = ConePrimitiveType.INT32.withAbbreviation(AbbreviatedTypeAttribute(fixedType))

        assertSame(conflicting.symbol, selected.getClassLikeSymbolByClassId(aliasId))
        for (symbols in listOf(session.symbolProvider, selected)) {
            assertEquals(aliasId, symbols.getClassLikeSymbolByClassId(aliasId)?.classId)
            assertFalse(original.symbol === symbols.getClassLikeSymbolByClassId(aliasId))
            assertSame(original.symbol, fixedType.lookupTag.toSymbol(session, symbols))
            for (type in listOf(fixedType, carrier)) {
                val expanded =
                    type.fullyExpandedTypeUsingAbbreviation(session, symbols) { declaration ->
                        assertSame(original, declaration, "Supplier 必须读取 fixed tag 绑定的声明。")
                        declaration.expandedConeTypeWithEnsuredPhase()
                    }
                val primitive = assertInstanceOf(ConePrimitiveType::class.java, expanded)
                assertEquals(ConePrimitiveType.FLOAT64.kind, primitive.kind)
                assertNull(expanded.abbreviatedType)
            }
        }
    }

    /** 先代入 A<T, U>，再递归展开 tuple、函数入参和返回值；同一形参在多个槽中必须一致。 */
    @Test
    fun `abbreviation expansion substitutes fixed alias parameters in tuple and function slots`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("StructuredAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-structured"),
                aliasId,
                listOf("T", "U"),
            ) { (t, u) ->
                ConeTupleType(listOf(t, ConeFunctionType(listOf(u, t), ConeTupleType(listOf(u, t)))))
            }
        val fixedType = fixedAliasType(original, listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64))
        val carrier = ConePrimitiveType.INT32.withAbbreviation(AbbreviatedTypeAttribute(fixedType))
        val expected =
            ConeTupleType(
                listOf(
                    ConePrimitiveType.INT64,
                    ConeFunctionType(
                        listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64),
                        ConeTupleType(listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64)),
                    ),
                ),
            )
        val nested = ConeTupleType(listOf(fixedType, ConeFunctionType(listOf(carrier), fixedType)))
        val expectedNested = ConeTupleType(listOf(expected, ConeFunctionType(listOf(expected), expected)))
        val missing =
            org.cangnova.cangjie.cfir.resolve.providers
                .CfirEmptySymbolProvider(session)

        for (symbols in listOf(session.symbolProvider, missing)) {
            for (type in listOf(fixedType, carrier)) {
                val expanded =
                    assertInstanceOf(
                        ConeTupleType::class.java,
                        type.fullyExpandedTypeUsingAbbreviation(session, symbols),
                    )
                assertEquals(expected, expanded)
                assertEquals(ConePrimitiveType.INT64, expanded.elementTypes[0])
                val function = assertInstanceOf(ConeFunctionType::class.java, expanded.elementTypes[1])
                assertEquals(listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64), function.parameterTypes)
                val result = assertInstanceOf(ConeTupleType::class.java, function.returnType)
                assertEquals(listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64), result.elementTypes)
            }
            assertEquals(expectedNested, nested.fullyExpandedTypeUsingAbbreviation(session, symbols))
        }
    }

    /** 不同库的同 ClassId 声明不是循环；嵌套 fixed 依赖不要求使用点 provider 再暴露它。 */
    @Test
    fun `abbreviation expansion follows distinct fixed aliases with the same ClassId without direct dependency lookup`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("SharedAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val dependency =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-transitive"),
                aliasId,
                listOf("X", "Y"),
            ) { (x, y) ->
                ConeTupleType(listOf(x, ConeFunctionType(listOf(y), ConeTupleType(listOf(x, y)))))
            }
        val original =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-outer"),
                aliasId,
                listOf("T", "U"),
            ) { (t, u) ->
                ConeTupleType(listOf(t, fixedAliasType(dependency, listOf(u, t))))
            }
        val fixedType = fixedAliasType(original, listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64))
        val expected =
            ConeTupleType(
                listOf(
                    ConePrimitiveType.INT64,
                    ConeTupleType(
                        listOf(
                            ConePrimitiveType.FLOAT64,
                            ConeFunctionType(
                                listOf(ConePrimitiveType.INT64),
                                ConeTupleType(listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64)),
                            ),
                        ),
                    ),
                ),
            )
        val missing =
            org.cangnova.cangjie.cfir.resolve.providers
                .CfirEmptySymbolProvider(session)

        assertEquals(original.symbol.classId, dependency.symbol.classId)
        assertFalse(original.symbol === dependency.symbol)
        assertFalse(original.moduleData === dependency.moduleData)
        assertNull(missing.getClassLikeSymbolByClassId(aliasId))
        for (symbols in listOf(session.symbolProvider, missing)) {
            assertEquals(expected, fixedType.fullyExpandedTypeUsingAbbreviation(session, symbols))
        }
    }

    /** Supplier 尚未发布 fixed alias 产品时，原声明身份和实参必须在所有结构槽中恢复。 */
    @Test
    fun `abbreviation expansion preserves missing fixed alias products throughout tuple and function slots`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("PendingAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-pending"),
                aliasId,
                listOf("T", "U"),
            ) { (t, u) -> ConeTupleType(listOf(t, u)) }
        val fixedType = fixedAliasType(original, listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64))
        val carrier = ConePrimitiveType.INT32.withAbbreviation(AbbreviatedTypeAttribute(fixedType))
        val nested = ConeTupleType(listOf(fixedType, ConeFunctionType(listOf(carrier), carrier)))
        val expectedCarrierAlias = fixedType.withAttributes(carrier.attributes)
        val expected = ConeTupleType(listOf(fixedType, ConeFunctionType(listOf(expectedCarrierAlias), expectedCarrierAlias)))
        val missing =
            org.cangnova.cangjie.cfir.resolve.providers
                .CfirEmptySymbolProvider(session)

        // Kotlin 替换器复用缩写属性对象，但 add 会创建新的属性集合；不能比较集合的实例身份。
        // 完整树比较保留所有结构字段、属性类型集合和缩写引用，期望只由原输入构造。
        fun aliasFields(type: ConeCangJieType): List<Any?> {
            val alias = assertInstanceOf(ConeClassLikeType::class.java, type)
            return listOf(
                alias::class,
                alias.lookupTag,
                alias.typeArguments,
                alias.isInterface,
                alias.isThisType,
                alias.rawArrayDimensions,
                alias.attributes.map { it.key }.toSet(),
                alias.abbreviatedType,
            )
        }

        fun treeFields(type: ConeCangJieType): List<Any?> {
            val tuple = assertInstanceOf(ConeTupleType::class.java, type)
            assertEquals(2, tuple.elementTypes.size)
            val function = assertInstanceOf(ConeFunctionType::class.java, tuple.elementTypes[1])
            assertEquals(1, function.parameterTypes.size)
            return listOf(
                tuple::class,
                tuple.attributes.map { it.key }.toSet(),
                aliasFields(tuple.elementTypes[0]),
                function::class,
                function.attributes.map { it.key }.toSet(),
                function.parameterTypes.map { aliasFields(it) },
                aliasFields(function.returnType),
                function.isCFunc,
                function.isClosureType,
                function.hasVariableLenArg,
            )
        }

        for (symbols in listOf(session.symbolProvider, missing)) {
            fun expand(type: ConeCangJieType): ConeCangJieType =
                type.fullyExpandedTypeUsingAbbreviation(session, symbols) { declaration ->
                    assertSame(original, declaration)
                    null
                }
            assertSame(fixedType, expand(fixedType))
            val restored = assertInstanceOf(ConeClassLikeType::class.java, expand(carrier))
            assertEquals(fixedType, restored)
            assertSame(original.symbol, restored.lookupTag.toSymbol(session, symbols))
            assertEquals(fixedType.typeArguments, restored.typeArguments)
            assertNull(restored.abbreviatedType)
            val restoredTree = assertInstanceOf(ConeTupleType::class.java, expand(nested))
            assertEquals(treeFields(expected), treeFields(restoredTree))
            assertSame(fixedType, restoredTree.elementTypes[0])
            val function = assertInstanceOf(ConeFunctionType::class.java, restoredTree.elementTypes[1])
            for (slot in function.parameterTypes + function.returnType) {
                val alias = assertInstanceOf(ConeClassLikeType::class.java, slot)
                val tag = assertInstanceOf(ConeClassLikeLookupTagWithFixedSymbol::class.java, alias.lookupTag)
                assertSame(original.symbol, tag.symbol)
                assertSame(original.symbol, alias.lookupTag.toSymbol(session, symbols))
                assertEquals(fixedType.typeArguments, alias.typeArguments)
                assertEquals(setOf(AbbreviatedTypeAttribute::class), alias.attributes.map { it.key }.toSet())
                assertSame(fixedType, alias.abbreviatedType)
            }
        }
    }

    /** preparator、rigid 转换和静态 classifier 接收者都必须允许 alias 展开为 primitive。 */
    @Test
    fun `type preparator expands fixed class-like alias to primitive rigid type`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("PrimitiveAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(createLibraryModuleData("cjo-primitive"), aliasId) {
                ConePrimitiveType.FLOAT64
            }
        val fixedType: ConeClassifierType = fixedAliasType(original)
        val prepared = ConeTypePreparator(session).prepareType(fixedType)
        val rigid = with(session.typeContext) { (fixedType as CangJieTypeMarker).asRigidType() }
        val directlyExpanded: ConeCangJieType = fixedType.fullyExpandedType(session)

        assertNotSame(fixedType, directlyExpanded, "classifier 静态接收者不能收窄回原 alias。")
        for (type in listOf(prepared, rigid, directlyExpanded)) {
            val primitive = assertInstanceOf(ConePrimitiveType::class.java, type)
            assertEquals(ConePrimitiveType.FLOAT64.kind, primitive.kind)
        }
    }

    /** 三个类型系统入口都须替换元组专用元素槽，并返回真实 tuple。 */
    @Test
    fun `type preparator expands fixed class-like alias to substituted tuple rigid type`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("TupleAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-tuple"),
                aliasId,
                listOf("T", "U"),
            ) { (t, u) -> ConeTupleType(listOf(t, u, t)) }
        val fixedType: ConeClassifierType =
            fixedAliasType(original, listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64))
        val prepared = ConeTypePreparator(session).prepareType(fixedType)
        val rigid = with(session.typeContext) { (fixedType as CangJieTypeMarker).asRigidType() }
        val directlyExpanded: ConeCangJieType = fixedType.fullyExpandedType(session)

        assertNotSame(fixedType, directlyExpanded, "classifier 静态接收者不能收窄回原 alias。")
        for (type in listOf(prepared, rigid, directlyExpanded)) {
            val tuple = assertInstanceOf(ConeTupleType::class.java, type)
            assertEquals(
                listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64),
                tuple.elementTypes,
            )
        }
    }

    /** 三个类型系统入口都须替换函数入参和返回 tuple，并返回真实 function。 */
    @Test
    fun `type preparator expands fixed class-like alias to substituted function rigid type`() {
        val aliasId = ClassId(FqName("cjo.types"), Name.identifier("FunctionAlias"))
        val session = createSessionForTypeAlias(aliasId)
        val original =
            createLibraryTypeAlias(
                createLibraryModuleData("cjo-function"),
                aliasId,
                listOf("T", "U"),
            ) { (t, u) ->
                ConeFunctionType(listOf(ConeTupleType(listOf(t, u)), u), ConeTupleType(listOf(u, t)))
            }
        val fixedType: ConeClassifierType =
            fixedAliasType(original, listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64))
        val prepared = ConeTypePreparator(session).prepareType(fixedType)
        val rigid = with(session.typeContext) { (fixedType as CangJieTypeMarker).asRigidType() }
        val directlyExpanded: ConeCangJieType = fixedType.fullyExpandedType(session)

        assertNotSame(fixedType, directlyExpanded, "classifier 静态接收者不能收窄回原 alias。")
        for (type in listOf(prepared, rigid, directlyExpanded)) {
            val function = assertInstanceOf(ConeFunctionType::class.java, type)
            assertEquals(
                listOf(ConeTupleType(listOf(ConePrimitiveType.INT64, ConePrimitiveType.FLOAT64)), ConePrimitiveType.FLOAT64),
                function.parameterTypes,
            )
            val result = assertInstanceOf(ConeTupleType::class.java, function.returnType)
            assertEquals(listOf(ConePrimitiveType.FLOAT64, ConePrimitiveType.INT64), result.elementTypes)
            assertFalse(function.isCFunc)
            assertFalse(function.isClosureType)
            assertFalse(function.hasVariableLenArg)
        }
    }

    /** 构造只包含一个 typealias 声明的测试 type resolver。 */
    private fun createResolverForTypeAlias(
        aliasClassId: ClassId,
        languageVersionSettings: LanguageVersionSettings = LanguageVersionSettingsImpl.DEFAULT,
    ): CfirTypeResolverImpl = CfirTypeResolverImpl(createSessionForTypeAlias(aliasClassId, languageVersionSettings))

    private fun createSessionForTypeAlias(
        aliasClassId: ClassId,
        languageVersionSettings: LanguageVersionSettings = LanguageVersionSettingsImpl.DEFAULT,
    ): CfirSession {
        val (session, moduleData) = ExtendTestFixtures.newSessionAndModule("typealias-expansion")
        session.register(CfirLazyDeclarationResolver::class, CfirDummyCompilerLazyDeclarationResolver)
        session.register(
            CfirLanguageSettingsComponent::class,
            CfirLanguageSettingsComponent(languageVersionSettings),
        )
        session.register(CfirBuiltinTypes::class, CfirBuiltinTypes())
        session.register(
            org.cangnova.cangjie.cfir.declarations.CfirDeclarationAvailabilityProvider::class,
            org.cangnova.cangjie.cfir.declarations.CfirDeclarationAvailabilityProvider(session),
        )
        session.register(
            CfirDefaultImportsProviderHolder::class,
            CfirDefaultImportsProviderHolder.of(CfirDefaultImportsProvider),
        )

        val aliasDeclaration = createLibraryTypeAlias(moduleData, aliasClassId) { ConePrimitiveType.INT64 }

        val symbolProvider = TestTypeAliasSymbolProvider(session, aliasDeclaration)
        session.register(CfirSymbolProvider::class, symbolProvider)
        session.register(CfirProvider::class, CfirLibrarySessionProvider(symbolProvider))
        session.register(CfirAccessibilityChecker::class, CfirAccessibilityChecker(session))
        return session
    }

    /** 复用已有 session 设施，为 fixed 声明保留独立的库模块身份和解析器。 */
    private fun createLibraryModuleData(name: String): CfirModuleData {
        val (session, moduleData) = ExtendTestFixtures.newSessionAndModule(name)
        session.register(CfirLazyDeclarationResolver::class, CfirDummyCompilerLazyDeclarationResolver)
        return moduleData
    }

    /** 构造已绑定的库 alias；形参归属真实 alias symbol，RHS 直接使用同一组形参身份。 */
    private fun createLibraryTypeAlias(
        moduleData: CfirModuleData,
        aliasClassId: ClassId,
        typeParameterNames: List<String> = emptyList(),
        expandedType: (List<ConeCangJieType>) -> ConeCangJieType,
    ): CfirTypeAlias {
        val aliasSymbol = CfirTypeAliasSymbol(aliasClassId)
        val parameters =
            typeParameterNames.map { parameterName ->
                buildTypeParameter {
                    this.moduleData = moduleData
                    resolvePhase = CfirResolvePhase.BODY_RESOLVE
                    origin = CfirDeclarationOrigin.Library
                    attributes = CfirDeclarationAttributes.EMPTY
                    containingDeclarationSymbol = aliasSymbol
                    symbol = CfirTypeParameterSymbol()
                    name = Name.identifier(parameterName)
                }
            }
        val parameterTypes = parameters.map { ExtendTestFixtures.typeParameterType(it) }
        return buildTypeAlias {
            source = TestBinarySourceElement("library-alias:${moduleData.name}:$aliasClassId")
            this.moduleData = moduleData
            resolvePhase = CfirResolvePhase.BODY_RESOLVE
            origin = CfirDeclarationOrigin.Library
            attributes = CfirDeclarationAttributes.EMPTY
            scopeProvider = TestScopeProvider
            symbol = aliasSymbol
            status = CfirDeclarationStatusImpl()
            name = aliasClassId.shortClassName
            typeParameters += parameters
            expandedTypeRef = expandedType(parameterTypes).toCfirResolvedTypeRef()
        }
    }

    /** 使用 CJO 已确定的 classifier 身份构造别名使用点，不重新按 ClassId 查找声明。 */
    private fun fixedAliasType(
        alias: CfirTypeAlias,
        typeArguments: List<ConeCangJieType> = emptyList(),
    ): ConeClassLikeType =
        ConeClassLikeType(
            lookupTag = ConeClassLikeLookupTagWithFixedSymbol(alias.symbol.classId, alias.symbol),
            typeArguments = typeArguments,
        )

    /**
     * 为测试 typealias 提供 class-like symbol 查询能力。
     */
    private class TestTypeAliasSymbolProvider(
        session: CfirSession,
        /**
         * 当前 provider 暴露的 typealias 声明。
         */
        private val typeAlias: CfirTypeAlias,
    ) : CfirSymbolProvider(session) {
        /**
         * 测试 typealias 的 ClassId。
         */
        private val aliasClassId: ClassId = typeAlias.symbol.classId

        /**
         * 仅暴露测试 typealias 所在包和短名的 symbol names provider。
         */
        override val symbolNamesProvider = object : CfirSymbolNamesProviderWithoutCallables() {
            override fun getPackageNames(): Set<String> = setOf(aliasClassId.packageFqName.asString())

            override val hasSpecificClassifierPackageNamesComputation: Boolean
                get() = true

            override fun getPackageNamesWithTopLevelClassifiers(): Set<String> =
                setOf(aliasClassId.packageFqName.asString())

            override fun getTopLevelClassifierNamesInPackage(packageFqName: FqName): Set<Name> =
                if (packageFqName == aliasClassId.packageFqName) {
                    setOf(aliasClassId.shortClassName)
                } else {
                    emptySet()
                }
        }

        /**
         * 按 ClassId 返回测试 typealias symbol。
         */
        override fun getClassLikeSymbolByClassId(classId: ClassId) =
            typeAlias.symbol.takeIf { classId == aliasClassId }

        /**
         * 测试 provider 不暴露 callable symbol。
         */
        override fun getTopLevelCallableSymbolsTo(
            destination: MutableList<CfirCallableSymbol<*>>,
            packageFqName: FqName,
            name: Name,
        ) {
        }

        /**
         * 测试 provider 不暴露函数 symbol。
         */
        override fun getTopLevelFunctionSymbolsTo(
            destination: MutableList<CfirNamedFunctionSymbol>,
            packageFqName: FqName,
            name: Name,
        ) {
        }

        /**
         * 测试 provider 不暴露属性 symbol。
         */
        override fun getTopLevelPropertySymbolsTo(
            destination: MutableList<CfirPropertySymbol>,
            packageFqName: FqName,
            name: Name,
        ) {
        }

        /**
         * 只承认 typealias 所在包存在。
         */
        override fun hasPackage(fqName: FqName): Boolean = fqName == aliasClassId.packageFqName
    }

    /**
     * typealias 测试不需要成员 scope，统一返回空 scope。
     */
    private object TestScopeProvider : CfirScopeProvider() {
        /**
         * 返回空的 use-site 成员 scope。
         */
        override fun getUseSiteMemberScope(
            klass: CfirClassDeclaration,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
            memberRequiredPhase: CfirResolvePhase?,
        ): CfirTypeScope = CfirTypeScope.Empty

        /**
         * 返回空的 declaration-site 成员 scope。
         */
        override fun getDeclarationSiteMemberScope(
            klass: CfirClassDeclaration,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
        ): CfirTypeScope = CfirTypeScope.Empty

        /**
         * typealias 测试不需要构造器 scope，统一返回空 scope。
         */
        override fun getTypealiasConstructorScope(
            typeAlias: CfirTypeAlias,
            useSiteSession: CfirSession,
            scopeSession: ScopeSession,
        ): org.cangnova.cangjie.cfir.scopes.CfirScope = CfirTypeScope.Empty
    }

    /**
     * 带稳定 debug identity 的二进制 source element。
     */
    private class TestBinarySourceElement(identity: String) : CjBinarySourceElement(
        debugText = identity,
        binaryFilePath = null,
        stableIdentity = identity,
    )

    /** 用 LightTree 形态构造真实的测试类型引用来源。 */
    private fun testSourceElement(): CjSourceElement = CjLightSourceElement(
        lighterASTNode = TEST_LIGHTER_AST_NODE,
        startOffset = 0,
        endOffset = 1,
        treeStructure = TEST_TREE_STRUCTURE,
        kind = CjRealSourceElementKind,
    )

    private val TEST_LIGHTER_AST_NODE = object : LighterASTNode {
        override fun getTokenType(): IElementType = TokenType.DUMMY_HOLDER
        override fun getStartOffset(): Int = 0
        override fun getEndOffset(): Int = 1
    }

    private val TEST_TREE_STRUCTURE = object : FlyweightCapableTreeStructure<LighterASTNode> {
        override fun getRoot(): LighterASTNode = TEST_LIGHTER_AST_NODE
        override fun getParent(node: LighterASTNode): LighterASTNode? = null
        override fun getChildren(node: LighterASTNode, nodesRef: Ref<Array<LighterASTNode>>): Int = 0
        override fun disposeChildren(children: Array<out LighterASTNode>?, count: Int) {}
        override fun getStartOffset(node: LighterASTNode): Int = node.startOffset
        override fun getEndOffset(node: LighterASTNode): Int = node.endOffset
        override fun toString(node: LighterASTNode): CharSequence = "RemoteAlias"
    }
}
