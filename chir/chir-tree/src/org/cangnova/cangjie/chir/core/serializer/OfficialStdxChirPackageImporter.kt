package org.cangnova.cangjie.chir.core.serializer

import CHIRFormat.CHIRExprKind
import CHIRFormat.FuncKind
import CHIRFormat.CHIRTypeKind
import CHIRFormat.IntrinsicKind
import CHIRFormat.OverflowStrategy
import org.cangnova.cangjie.chir.core.checker.ChirValidationReportFormatter
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirUnwindTerminator
import org.cangnova.cangjie.chir.core.declaration.DefaultChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirExtendDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.DefaultChirVariableDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirNominalTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDefinitionKind
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.expression.ChirDebugMetadata
import org.cangnova.cangjie.chir.core.expression.ChirExpression
import org.cangnova.cangjie.chir.core.expression.ChirIntrinsicKind
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirVirtualMethodContext
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryOperation
import org.cangnova.cangjie.chir.core.expression.ChirOverflowStrategy
import org.cangnova.cangjie.chir.core.expression.ChirOtherOperation
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirBinaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.model.ChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirIndexedTable
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirPackageAccessLevel
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirPhase
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticPackage
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticIdMap
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticTable
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirSemanticValue
import org.cangnova.cangjie.chir.core.serializer.OfficialStdxChirTableDomain
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
import org.cangnova.cangjie.chir.core.type.ChirTypeRelations
import org.cangnova.cangjie.chir.core.type.ChirThisType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.type.ChirEnumCaseType
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantKind
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirBlockValue
import org.cangnova.cangjie.chir.core.value.ChirBlockGroupValue
import org.cangnova.cangjie.chir.core.value.ChirValue

/**
 * 将官方 Stdx CHIR RAW CHIR 中由 CJO/family 身份选中的函数，导入仓内 CHIR 包。
 *
 * 官方整个 semantic package 在此 API 被调用前已经完成版本化结构与引用域校验。此转换只发布
 * 当前仓内 CHIR 能精确表达的函数形态；遇到尚未映射的表或操作会拒绝整个包，不丢弃语义后继续。
 */
interface OfficialStdxChirPackageImporter {
    /**
     * 按官方 CHIR declaration identity 导入函数及包初始化入口。
     *
     * [functionIdentities] 必须由 common CJO 身份与 CFIR family matcher 提供，不得使用显示名推导。
     * [packageSemanticId] 由 specific CHIR package 提供，使两包可以在 linker 层保持相同 package identity。
     */
    fun importFunctions(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
        functionIdentities: Set<ChirSemanticId>,
    ): ChirPackage

    /** 将 RAW 官方包及名义类型源身份索引导入；索引保留定义表的精确身份。 */
    fun importPackageWithIdentities(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
    ): OfficialStdxChirImportedChirPackage

    /** 将 RAW 官方包中的全部函数、变量与类型定义导入一个经 CHIR validator 校验的完整包。 */
    fun importPackage(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
    ): ChirPackage = importPackageWithIdentities(semanticPackage, packageSemanticId).chirPackage
}

/** 官方 nominal definition 的源码身份与声明种类。 */
data class OfficialStdxChirNominalTypeIdentity(
    val typeDeclarationId: ChirTypeDeclarationId,
    val definitionKind: ChirTypeDefinitionKind,
) {
    init {
        require(definitionKind in setOf(ChirTypeDefinitionKind.CLASS, ChirTypeDefinitionKind.STRUCT, ChirTypeDefinitionKind.ENUM)) {
            "official nominal type identity requires a class, struct, or enum definition"
        }
    }
}

/** 官方 Function VALUE 的源码身份；CJO mangledBeforeSema 与 CHIR rawMangledName 共用此字段。 */
data class OfficialStdxChirFunctionSourceIdentity(
    val rawMangledName: String,
) {
    init {
        require(rawMangledName.isNotBlank()) { "official function raw mangled name must not be blank" }
    }
}

/** 官方包导入结果及由同一 VALUE/DEFINITION 表记录建立的精确源码身份索引。 */
data class OfficialStdxChirImportedChirPackage(
    val chirPackage: ChirPackage,
    val nominalTypeIdsBySourceIdentity: Map<OfficialStdxChirNominalTypeIdentity, ChirSemanticId>,
    /** 多值索引让 linker 对 RAW CHIR 中的重复源身份显式报错，而不任取一项。 */
    val functionIdsByRawMangledName: Map<OfficialStdxChirFunctionSourceIdentity, List<ChirSemanticId>>,
)

/** Stdx CHIR 函数导入实现；所有局部 ID 保留官方 VALUE/EXPRESSION 域前缀。 */
class DefaultOfficialStdxChirPackageImporter : OfficialStdxChirPackageImporter {
    override fun importFunctions(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
        functionIdentities: Set<ChirSemanticId>,
    ): ChirPackage = importPackageGraph(
        semanticPackage = semanticPackage,
        packageSemanticId = packageSemanticId,
        functionIdentities = functionIdentities,
        includeAllDeclarations = false,
    ).chirPackage

    override fun importPackageWithIdentities(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
    ): OfficialStdxChirImportedChirPackage {
        val functionIdentities = semanticPackage.values.asSequence()
            .filter {
                it.table.schemaType == "Function" &&
                    !it.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
            }
            .map { ChirSemanticId(functionIdentity(it)) }
            .toSet()
        return importPackageGraph(
            semanticPackage = semanticPackage,
            packageSemanticId = packageSemanticId,
            functionIdentities = functionIdentities,
            includeAllDeclarations = true,
        )
    }

    internal fun importPackageWithCodecMetadata(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
        expressionSemanticIds: Map<UInt, ChirSemanticId>,
        definitionSemanticIds: Map<UInt, ChirSemanticId>,
        functionModules: Map<UInt, StdxCodecModuleIdentity>,
        blockNames: Map<UInt, String>,
        codecModules: List<StdxCodecModuleIdentity>,
        codecPackageFunctions: Set<UInt>,
        codecGlobalInitializers: Set<UInt>,
        codecDefinitionMembers: Map<UInt, List<ChirSemanticId>>,
        codecConstructors: Set<UInt>,
        codecInstanceInitializers: Set<UInt>,
        codecConstructionRoles: Map<UInt, StdxConstructionRole>,
        codecOmittedNominalLayouts: Set<UInt>,
        codecOperandUseMetadata: Map<Pair<UInt, Int>, StdxCodecOperandUseMetadata>,
        codecResultLocalMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
        codecFunctionReturnMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
        codecExpressionOperators: Map<UInt, String>,
        codecSymbolAddresses: Map<UInt, StdxCodecSymbolAddressMetadata>,
        codecLoweredGlobalInitializers: Set<UInt>,
        codecSyntheticPackageInitializer: UInt?,
    ): ChirPackage {
        val functionIdentities = semanticPackage.values.asSequence()
            .filter {
                it.table.schemaType == "Function" &&
                    !it.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
            }
            .map { ChirSemanticId(functionIdentity(it)) }
            .toSet()
        return importPackageGraph(
            semanticPackage = semanticPackage,
            packageSemanticId = packageSemanticId,
            functionIdentities = functionIdentities,
            includeAllDeclarations = true,
            expressionSemanticIds = expressionSemanticIds,
            definitionSemanticIds = definitionSemanticIds,
            functionModules = functionModules,
            blockNames = blockNames,
            codecModules = codecModules,
            codecPackageFunctions = codecPackageFunctions,
            codecGlobalInitializers = codecGlobalInitializers,
            codecDefinitionMembers = codecDefinitionMembers,
            codecConstructors = codecConstructors,
            codecInstanceInitializers = codecInstanceInitializers,
            codecConstructionRoles = codecConstructionRoles,
            codecOmittedNominalLayouts = codecOmittedNominalLayouts,
            codecOperandUseMetadata = codecOperandUseMetadata,
            codecResultLocalMetadata = codecResultLocalMetadata,
            codecFunctionReturnMetadata = codecFunctionReturnMetadata,
            codecExpressionOperators = codecExpressionOperators,
            codecSymbolAddresses = codecSymbolAddresses,
            codecLoweredGlobalInitializers = codecLoweredGlobalInitializers,
            codecSyntheticPackageInitializer = codecSyntheticPackageInitializer,
        ).chirPackage
    }

    private fun importPackageGraph(
        semanticPackage: OfficialStdxChirSemanticPackage,
        packageSemanticId: ChirSemanticId,
        functionIdentities: Set<ChirSemanticId>,
        includeAllDeclarations: Boolean,
        expressionSemanticIds: Map<UInt, ChirSemanticId> = emptyMap(),
        definitionSemanticIds: Map<UInt, ChirSemanticId> = emptyMap(),
        functionModules: Map<UInt, StdxCodecModuleIdentity> = emptyMap(),
        blockNames: Map<UInt, String> = emptyMap(),
        codecModules: List<StdxCodecModuleIdentity> = emptyList(),
        codecPackageFunctions: Set<UInt> = emptySet(),
        codecGlobalInitializers: Set<UInt> = emptySet(),
        codecDefinitionMembers: Map<UInt, List<ChirSemanticId>> = emptyMap(),
        codecConstructors: Set<UInt> = emptySet(),
        codecInstanceInitializers: Set<UInt> = emptySet(),
        codecConstructionRoles: Map<UInt, StdxConstructionRole> = emptyMap(),
        codecOmittedNominalLayouts: Set<UInt> = emptySet(),
        codecOperandUseMetadata: Map<Pair<UInt, Int>, StdxCodecOperandUseMetadata> = emptyMap(),
        codecResultLocalMetadata: Map<UInt, StdxCodecOperandUseMetadata> = emptyMap(),
        codecFunctionReturnMetadata: Map<UInt, StdxCodecOperandUseMetadata> = emptyMap(),
        codecExpressionOperators: Map<UInt, String> = emptyMap(),
        codecSymbolAddresses: Map<UInt, StdxCodecSymbolAddressMetadata> = emptyMap(),
        codecLoweredGlobalInitializers: Set<UInt> = emptySet(),
        codecSyntheticPackageInitializer: UInt? = null,
    ): OfficialStdxChirImportedChirPackage {
        if (semanticPackage.metadata.phase != OfficialStdxChirPhase.RAW) {
            throw CjmpOfficialChirImportException(
                "Only official CHIR Stdx CHIR RAW packages can be imported for CJMP",
            )
        }
        val packageName = semanticPackage.metadata.name?.takeIf(String::isNotBlank)
            ?: throw CjmpOfficialChirImportException("Official Stdx CHIR package has no package name")
        val accessLevel = when (semanticPackage.metadata.accessLevel) {
            OfficialStdxChirPackageAccessLevel.INTERNAL -> ChirPackageAccessLevel.INTERNAL
            OfficialStdxChirPackageAccessLevel.PUBLIC -> ChirPackageAccessLevel.PUBLIC
            OfficialStdxChirPackageAccessLevel.PROTECTED,
            OfficialStdxChirPackageAccessLevel.INVALID,
            -> throw CjmpOfficialChirImportException(
                "Official CHIR package access level ${semanticPackage.metadata.accessLevel} has no repository CHIR equivalent",
            )
        }

        val valuesById = semanticPackage.values.associateBy(OfficialStdxChirIndexedTable::id)
        val semanticIds = OfficialStdxChirSemanticIdMap(
            packageSemanticId = packageSemanticId,
            semanticPackage = semanticPackage,
            identityOverrides = mapOf(
                OfficialStdxChirTableDomain.EXPRESSION to expressionSemanticIds,
                OfficialStdxChirTableDomain.DEFINITION to definitionSemanticIds,
            ),
        )
        val functionsByIdentity = semanticPackage.values
            .asSequence()
            .filter {
                it.table.schemaType == "Function" &&
                    !it.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
            }
            .map { indexed -> functionIdentity(indexed) to indexed }
            .groupBy({ it.first }, { it.second })

        val selectedFunctions = linkedMapOf<UInt, Pair<ChirSemanticId, OfficialStdxChirIndexedTable>>()
        functionIdentities.forEach { identity ->
            val matches = functionsByIdentity[identity.value].orEmpty()
            if (matches.size != 1) {
                throw CjmpOfficialChirImportException(
                    "Official CHIR identity ${identity.value} resolves to ${matches.size} function definitions",
                )
            }
            val function = matches.single()
            selectedFunctions[function.id] = identity to function
        }

        val packageInitFunctionId = selectInitializer(
            semanticPackage.metadata.packageInitFunctionId,
            "package-init",
            valuesById,
            selectedFunctions,
        )
        val packageLiteralInitFunctionId = selectInitializer(
            semanticPackage.metadata.packageLiteralInitFunctionId,
            "package-literal-init",
            valuesById,
            selectedFunctions,
        )
        val expressionsById = semanticPackage.expressions.associateBy(OfficialStdxChirIndexedTable::id)
        includeDirectFunctionDependencies(
            selectedFunctions = selectedFunctions,
            valuesById = valuesById,
            expressionsById = expressionsById,
        )
        val functionIdentitiesByOfficialId = selectedFunctions.mapValues { (_, selected) -> selected.first }
        val typesById = semanticPackage.types.associateBy(OfficialStdxChirIndexedTable::id)
        val definitionsById = semanticPackage.definitions.associateBy(OfficialStdxChirIndexedTable::id)
        val importedFunctions = linkedMapOf<ChirSemanticId, DefaultChirFunctionDeclaration>()

        val consumedConstructionRoles = hashSetOf<UInt>()
        val functionImportersById = selectedFunctions.mapValues { (_, selected) ->
            val (identity, function) = selected
            FunctionImporter(
                semanticIds = semanticIds,
                valuesById = valuesById,
                expressionsById = expressionsById,
                typesById = typesById,
                definitionsById = definitionsById,
                functionIdentitiesByOfficialId = functionIdentitiesByOfficialId,
                importedFunctions = importedFunctions,
                semanticId = identity,
                function = function,
                blockNames = blockNames,
                packageInitializer = packageInitFunctionId,
                codecGlobalInitializers = codecGlobalInitializers,
                codecConstructors = codecConstructors,
                codecInstanceInitializers = codecInstanceInitializers,
                codecConstructionRoles = codecConstructionRoles,
                consumedConstructionRoles = consumedConstructionRoles,
                codecOmittedNominalLayouts = codecOmittedNominalLayouts,
                codecOperandUseMetadata = codecOperandUseMetadata,
            codecResultLocalMetadata = codecResultLocalMetadata,
            codecFunctionReturnMetadata = codecFunctionReturnMetadata,
            codecExpressionOperators = codecExpressionOperators,
                codecSymbolAddresses = codecSymbolAddresses,
            )
        }
        val functionsByOfficialId = functionImportersById.mapValues { (_, importer) -> importer.import() }
        val functions = functionsByOfficialId.values.toList()
        val packageDeclarations = if (includeAllDeclarations) {
            importPackageDeclarations(
                semanticPackage = semanticPackage,
                semanticIds = semanticIds,
                functionsByOfficialId = functionsByOfficialId,
                codecDefinitionMembers = codecDefinitionMembers,
                codecOmittedNominalLayouts = codecOmittedNominalLayouts,
                codecConstructors = codecConstructors,
                codecSymbolAddresses = codecSymbolAddresses,
            )
        } else {
            PackageDeclarations()
        }
        val moduleFunctionIds = if (includeAllDeclarations) {
            functionsByOfficialId.filterKeys { officialFunctionId ->
                valuesById.getValue(officialFunctionId).table.requiredGlobalValue().optionalReference(
                    "declaredParent",
                    OfficialStdxChirTableDomain.DEFINITION,
                )?.takeIf { it != 0u } == null &&
                    !valuesById.getValue(officialFunctionId).table.valueBase()
                        .hasAttribute(OfficialStdxChirAttribute.IMPORTED)
            }.keys
        } else {
            functionsByOfficialId.keys
        }
        if (!moduleFunctionIds.containsAll(codecPackageFunctions) || codecPackageFunctions.any { it in functionModules }) {
            throw CjmpOfficialChirImportException("Stdx package-function ownership metadata is inconsistent")
        }
        val packageFunctionIds = codecPackageFunctions
        val restoredInitializerIds = functions.flatMap { it.blocks }.flatMap { it.expressions }
            .filterIsInstance<ChirGlobalInitializeExpression>().map { it.semanticId }.toSet()
        if (codecGlobalInitializers.any { expressionId -> semanticIds.idOf(OfficialStdxChirTableDomain.EXPRESSION, expressionId) !in restoredInitializerIds }) {
            throw CjmpOfficialChirImportException("Stdx global initializer metadata does not refer to an initialization Store")
        }
        val defaultModuleName = "$packageName.common"
        val importedModules = (moduleFunctionIds - packageFunctionIds)
            .groupBy { functionModules[it]?.name ?: defaultModuleName }
            .map { (moduleName, functionIds) ->
                val metadataIds = functionIds.mapNotNull { functionModules[it]?.semanticId }.distinct()
                if (metadataIds.size > 1) {
                    throw CjmpOfficialChirImportException(
                        "Stdx codec metadata assigns multiple identities to module '$moduleName'",
                    )
                }
                val moduleIdentity = metadataIds.singleOrNull()
                    ?: ChirSemanticId("official:stdx:module:${packageSemanticId.value}:$moduleName")
                ChirModule(
                    semanticId = moduleIdentity,
                    name = moduleName,
                    declarations = functionIds.map(functionsByOfficialId::getValue),
                )
            }
        val moduleTypeIds = linkedSetOf<ChirSemanticId>()
        val modules = if (codecModules.isEmpty()) importedModules else {
            val byId = importedModules.associateBy { it.semanticId }
            val definitions = packageDeclarations.typeDefinitions.associateBy { it.semanticId }
            val claimed = hashSetOf<ChirSemanticId>()
            val restoredModules = codecModules.map { module ->
                val imported = byId[module.semanticId]
                if (imported != null && imported.name != module.name) throw CjmpOfficialChirImportException("Stdx module name mismatch")
                val declarations: List<ChirDeclaration> = if (module.declarationIds == null) {
                    imported?.declarations.orEmpty()
                } else {
                    val availableFunctions = imported?.declarations.orEmpty().associateBy { it.semanticId }
                    if (!module.declarationIds.containsAll(availableFunctions.keys)) throw CjmpOfficialChirImportException("Stdx module metadata omits a function")
                    module.declarationIds.map { identity ->
                        availableFunctions[identity] ?: definitions[identity]?.also { moduleTypeIds += identity }
                            ?: throw CjmpOfficialChirImportException("Stdx module references missing declaration: " + identity.value)
                    }
                }
                declarations.forEach { if (!claimed.add(it.semanticId)) throw CjmpOfficialChirImportException("duplicate module declaration ownership") }
                ChirModule(module.semanticId, module.name, declarations)
            }
            if (importedModules.any { imported -> codecModules.none { it.semanticId == imported.semanticId } }) {
                throw CjmpOfficialChirImportException("Stdx module ownership metadata is inconsistent")
            }
            restoredModules
        }
        val importedResult = ChirPackage(
            semanticId = packageSemanticId,
            name = packageName,
            modules = modules,
            members = ChirPackageMembers(
                globalVariables = packageDeclarations.globalVariables,
                globalFunctions = packageFunctionIds.map(functionsByOfficialId::getValue),
                importedVariables = packageDeclarations.importedVariables,
                importedFunctions = packageDeclarations.importedFunctions + importedFunctions.values,
            ),
            typeDefinitions = packageDeclarations.typeDefinitions.filterNot { it.semanticId in moduleTypeIds },
            importedTypeDefinitions = packageDeclarations.importedTypeDefinitions,
            packageInitFunctionId = packageInitFunctionId,
            packageLiteralInitFunctionId = packageLiteralInitFunctionId,
            accessLevel = accessLevel,
        )
        if (!codecGlobalInitializers.containsAll(codecLoweredGlobalInitializers)) {
            throw CjmpOfficialChirImportException("lowered global initializer metadata is not a subset of global initializer metadata")
        }
        val loweredExpressionIds = codecLoweredGlobalInitializers.map {
            semanticIds.idOf(OfficialStdxChirTableDomain.EXPRESSION, it)
        }.toSet()
        val syntheticPackageInitializerId = codecSyntheticPackageInitializer?.let {
            semanticIds.idOf(OfficialStdxChirTableDomain.VALUE, it)
        }
        val result = restoreLoweredGlobalInitializers(importedResult, loweredExpressionIds, syntheticPackageInitializerId)
        val restoredConstructors = result.allDeclarations.filterIsInstance<ChirFunctionDeclaration>()
            .filter { it.constructedTypeId != null }.map { it.semanticId }.toSet()
        if (codecConstructors.any { id -> valuesById[id]?.let { ChirSemanticId(officialValueIdentity(it)) } !in restoredConstructors }) {
            throw CjmpOfficialChirImportException("invalid constructor metadata reference")
        }
        val restoredInstanceInitializers = functions.flatMap { it.blocks }.flatMap { it.expressions }
            .filterIsInstance<ChirInstanceInitializeExpression>().map { it.semanticId }.toSet()
        if (codecInstanceInitializers.any { semanticIds.idOf(OfficialStdxChirTableDomain.EXPRESSION, it) !in restoredInstanceInitializers }) {
            throw CjmpOfficialChirImportException("invalid instance initializer metadata reference")
        }
        if (consumedConstructionRoles != codecConstructionRoles.keys) {
            throw CjmpOfficialChirImportException("construction metadata contains unused or missing expressions")
        }
        val report = validator.validatePackage(result)
        if (report.hasErrors) {
            throw CjmpOfficialChirImportException(
                "Official Stdx CHIR package import produced invalid CHIR: ${ChirValidationReportFormatter.render(report)}",
            )
        }
        val nominalTypeIds = linkedMapOf<OfficialStdxChirNominalTypeIdentity, ChirSemanticId>()
        (packageDeclarations.typeDefinitions + packageDeclarations.importedTypeDefinitions)
            .filterIsInstance<ChirNominalTypeDeclaration>()
            .forEach { declaration ->
                val sourceIdentity = OfficialStdxChirNominalTypeIdentity(
                    typeDeclarationId = declaration.typeDeclarationId,
                    definitionKind = declaration.definitionKind,
                )
                val previous = nominalTypeIds.putIfAbsent(sourceIdentity, declaration.semanticId)
                if (previous != null) {
                    throw CjmpOfficialChirImportException(
                        "Official CHIR nominal source identity ${sourceIdentity.typeDeclarationId.qualifiedName} " +
                            "(${sourceIdentity.definitionKind}) identifies multiple definitions",
                    )
                }
            }
        val functionIdsByRawMangledName = semanticPackage.values
            .asSequence()
            .filter { it.table.schemaType == "Function" }
            .mapNotNull { indexed ->
                val rawMangledName = indexed.table.requiredGlobalValue().optionalScalarString("rawMangledName")
                    ?.takeIf(String::isNotBlank)
                    ?: return@mapNotNull null
                OfficialStdxChirFunctionSourceIdentity(rawMangledName) to
                    ChirSemanticId(officialValueIdentity(indexed))
            }
            .groupBy({ it.first }, { it.second })
        return OfficialStdxChirImportedChirPackage(
            chirPackage = result,
            nominalTypeIdsBySourceIdentity = java.util.Collections.unmodifiableMap(nominalTypeIds),
            functionIdsByRawMangledName = java.util.Collections.unmodifiableMap(
                functionIdsByRawMangledName.mapValues { (_, identities) -> identities.toList() },
            ),
        )
    }

    private fun restoreLoweredGlobalInitializers(
        pkg: ChirPackage,
        loweredExpressionIds: Set<ChirSemanticId>,
        syntheticPackageInitializerId: ChirSemanticId?,
    ): ChirPackage {
        if (loweredExpressionIds.isEmpty()) {
            if (syntheticPackageInitializerId != null) {
                throw CjmpOfficialChirImportException("synthetic package initializer has no lowered global initializer")
            }
            return pkg
        }

        val loweredExpressions = pkg.allDeclarations.filterIsInstance<ChirFunctionDeclaration>().flatMap { function ->
            function.blocks.flatMap { block ->
                block.expressions.filterIsInstance<ChirGlobalInitializeExpression>()
                    .filter { it.semanticId in loweredExpressionIds }
                    .map { function.semanticId to it }
            }
        }
        if (loweredExpressions.size != loweredExpressionIds.size ||
            loweredExpressions.map { it.second.semanticId }.toSet() != loweredExpressionIds
        ) {
            throw CjmpOfficialChirImportException("lowered global initializer metadata does not match imported Store expressions")
        }

        val importedTypeIds = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        val localStaticFields = pkg.allDeclarations.filterIsInstance<ChirVariableDeclaration>()
            .filter { it.staticOwnerId != null && it.staticOwnerId !in importedTypeIds }
        val initializableVariables = (pkg.members.globalVariables + localStaticFields).associateBy { it.semanticId }
        if (initializableVariables.size != pkg.members.globalVariables.size + localStaticFields.size) {
            throw CjmpOfficialChirImportException("duplicate package-global or static-field declaration identity")
        }

        val initializersByTarget = linkedMapOf<ChirSemanticId, ChirTypedConstant>()
        loweredExpressions.forEach { (_, expression) ->
            val value = expression.value as? ChirConstantValue
                ?: throw CjmpOfficialChirImportException("lowered global initializer value is not a materialized constant")
            if (value.constant !is ChirConstant.Aggregate && value.constant !is ChirConstant.SymbolAddress) {
                throw CjmpOfficialChirImportException("lowered global initializer metadata references a scalar constant")
            }
            if (initializersByTarget.put(expression.target, ChirTypedConstant(value.type, value.constant)) != null) {
                throw CjmpOfficialChirImportException("multiple lowered initializers target one storage declaration")
            }
            val target = initializableVariables[expression.target] as? DefaultChirVariableDeclaration
                ?: throw CjmpOfficialChirImportException(
                    "lowered initializer target is not a package global or local static field",
                )
            if (target.initializer != null || target.type != value.type) {
                throw CjmpOfficialChirImportException("lowered global initializer target type or state is inconsistent")
            }
        }

        val restoredGlobals = pkg.members.globalVariables.map { global ->
            val initializer = initializersByTarget[global.semanticId] ?: return@map global
            when (global) {
                is DefaultChirVariableDeclaration -> global.copy(initializer = initializer)
                else -> throw CjmpOfficialChirImportException("cannot restore a non-default global initializer")
            }
        }

        val restoredStaticFieldIds = linkedSetOf<ChirSemanticId>()
        fun restoreStaticFieldInitializer(member: ChirDeclaration): ChirDeclaration {
            if (member !is ChirVariableDeclaration || member.staticOwnerId == null) return member
            val initializer = initializersByTarget[member.semanticId] ?: return member
            return when (member) {
                is DefaultChirVariableDeclaration -> {
                    restoredStaticFieldIds += member.semanticId
                    member.copy(initializer = initializer)
                }
                else -> throw CjmpOfficialChirImportException(
                    "cannot restore a non-default static-field initializer: " + member.semanticId.value,
                )
            }
        }

        fun restoreTypeInitializers(type: ChirTypeDeclaration): ChirTypeDeclaration = when (type) {
            is DefaultChirClassDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::restoreStaticFieldInitializer),
            )
            is DefaultChirStructDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::restoreStaticFieldInitializer),
            )
            is DefaultChirEnumDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::restoreStaticFieldInitializer),
            )
            else -> type
        }

        val globalIds = pkg.members.globalVariables.mapTo(hashSetOf()) { it.semanticId }
        val expectedStaticFieldIds = initializersByTarget.keys - globalIds
        val restoredTypeDefinitions = pkg.typeDefinitions.map(::restoreTypeInitializers)

        val removedExpressions = linkedSetOf<ChirSemanticId>()
        fun stripInitializers(function: ChirFunctionDeclaration): ChirFunctionDeclaration {
            val updatedBlocks = function.blocks.map { block ->
                val removed = block.expressions.filter { it.semanticId in loweredExpressionIds }
                if (removed.isEmpty()) {
                    block
                } else {
                    if (function !is DefaultChirFunctionDeclaration) {
                        throw CjmpOfficialChirImportException("lowered global initializer owner is not a default function")
                    }
                    removedExpressions += removed.map { it.semanticId }
                    block.copy(expressions = block.expressions.filterNot { it.semanticId in loweredExpressionIds })
                }
            }
            return if (updatedBlocks == function.blocks) {
                function
            } else {
                (function as? DefaultChirFunctionDeclaration)?.copy(blocks = updatedBlocks)
                    ?: throw CjmpOfficialChirImportException("cannot restore package initializer function body")
            }
        }

        var globalFunctions = pkg.members.globalFunctions.map(::stripInitializers)
        val modules = pkg.modules.map { module ->
            module.copy(
                declarations = module.declarations.map { declaration ->
                    when (declaration) {
                        is ChirFunctionDeclaration -> stripInitializers(declaration)
                        is ChirTypeDeclaration -> restoreTypeInitializers(declaration)
                        else -> declaration
                    }
                },
            )
        }
        if (removedExpressions != loweredExpressionIds) {
            throw CjmpOfficialChirImportException("not all lowered global initializer expressions were removed")
        }
        if (restoredStaticFieldIds != expectedStaticFieldIds) {
            throw CjmpOfficialChirImportException(
                "not all lowered static-field initializers were restored: " +
                    (expectedStaticFieldIds - restoredStaticFieldIds).joinToString { it.value },
            )
        }

        var packageInitFunctionId = pkg.packageInitFunctionId
        if (syntheticPackageInitializerId != null) {
            if (packageInitFunctionId != syntheticPackageInitializerId) {
                throw CjmpOfficialChirImportException("synthetic package initializer metadata disagrees with packageInitFunc")
            }
            val syntheticFunctions = globalFunctions.filter { it.semanticId == syntheticPackageInitializerId }
            if (syntheticFunctions.size != 1) {
                throw CjmpOfficialChirImportException("synthetic package initializer function is missing or duplicated")
            }
            val synthetic = syntheticFunctions.single() as? DefaultChirFunctionDeclaration
                ?: throw CjmpOfficialChirImportException("synthetic package initializer is not a default function")
            if (synthetic.blocks.size != 1 || synthetic.blocks.single().expressions.isNotEmpty() ||
                (synthetic.blocks.single().terminator as? ChirReturnTerminator)?.returnValue != null
            ) {
                throw CjmpOfficialChirImportException("synthetic package initializer contains unexpected user code")
            }
            globalFunctions = globalFunctions.filterNot { it.semanticId == syntheticPackageInitializerId }
            packageInitFunctionId = null
        }

        return pkg.copy(
            typeDefinitions = restoredTypeDefinitions,
            modules = modules,
            members = pkg.members.copy(
                globalVariables = restoredGlobals,
                globalFunctions = globalFunctions,
            ),
            packageInitFunctionId = packageInitFunctionId,
        )
    }
    private data class PackageDeclarations(
        val globalVariables: List<ChirVariableDeclaration> = emptyList(),
        val importedVariables: List<ChirVariableDeclaration> = emptyList(),
        val importedFunctions: List<DefaultChirFunctionDeclaration> = emptyList(),
        val typeDefinitions: List<ChirTypeDeclaration> = emptyList(),
        val importedTypeDefinitions: List<ChirTypeDeclaration> = emptyList(),
    )

    private fun importPackageDeclarations(
        semanticPackage: OfficialStdxChirSemanticPackage,
        semanticIds: OfficialStdxChirSemanticIdMap,
        functionsByOfficialId: Map<UInt, DefaultChirFunctionDeclaration>,
        codecDefinitionMembers: Map<UInt, List<ChirSemanticId>>,
        codecOmittedNominalLayouts: Set<UInt>,
        codecConstructors: Set<UInt>,
        codecSymbolAddresses: Map<UInt, StdxCodecSymbolAddressMetadata>,
    ): PackageDeclarations {
        val valuesById = semanticPackage.values.associateBy(OfficialStdxChirIndexedTable::id)
        val typesById = semanticPackage.types.associateBy(OfficialStdxChirIndexedTable::id)
        val definitionsById = semanticPackage.definitions.associateBy(OfficialStdxChirIndexedTable::id)
        val resolvers = mutableMapOf<UInt?, PackageTypeResolver>()
        fun typeImporterFor(ownerDefinitionId: UInt?): PackageTypeResolver = resolvers.getOrPut(ownerDefinitionId) {
            PackageTypeResolver(typesById, definitionsById, "package declaration (owner=$ownerDefinitionId)", ownerDefinitionId, codecOmittedNominalLayouts)
        }

        val globalVariablesById = linkedMapOf<UInt, DefaultChirVariableDeclaration>()
        val importedVariablesById = linkedMapOf<UInt, DefaultChirVariableDeclaration>()
        semanticPackage.values.forEach { indexed ->
            if (indexed.table.schemaType != "GlobalVar") return@forEach
            val base = indexed.table.valueBase()
            val declaredParent = indexed.table.requiredGlobalValue().optionalReference(
                "declaredParent",
                OfficialStdxChirTableDomain.DEFINITION,
            )?.takeIf { it != 0u }
            val addressType = typeImporterFor(declaredParent).resolvePackageType(
                base.requiredReference("type", OfficialStdxChirTableDomain.TYPE),
            )
            val type = (addressType.typeOrNull() as? ChirRefType)?.referencedType
                ?: throw CjmpOfficialChirImportException("GlobalVar VALUE#${indexed.id} must have reference type")
            val sourceName = indexed.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier")
            if (sourceName.isBlank()) {
                throw CjmpOfficialChirImportException("Official CHIR ${indexed.table.schemaType} VALUE#${indexed.id} has no source name")
            }
            val initializerId = indexed.table.optionalReference("initializer", OfficialStdxChirTableDomain.VALUE)?.takeIf { it != 0u }
            val initializer = initializerId?.let { literalId ->
                if (base.hasAttribute(OfficialStdxChirAttribute.IMPORTED)) throw CjmpOfficialChirImportException("Imported global cannot have an initializer")
                val literal = valuesById[literalId] ?: throw CjmpOfficialChirImportException("Global initializer references missing VALUE#$literalId")
                if (literal.table.schemaType !in scalarLiteralTables) {
                    throw CjmpOfficialChirImportException("Global initializer requires executable initialization lowering: "+literal.table.schemaType)
                }
                val literalType = typeImporterFor(declaredParent).resolvePackageType(literal.table.valueBase().requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                if (!ChirTypeRelations.areEquivalent(literalType, type)) throw CjmpOfficialChirImportException("Global initializer type mismatch")
                ChirTypedConstant(type, decodeScalarLiteral(literal.table, literalType))
            }
            val declaration = DefaultChirVariableDeclaration(
                semanticId = ChirSemanticId(officialValueIdentity(indexed)),
                name = sourceName,
                type = type,
                mutable = base.hasAttribute(10),
                attributes = base.toChirAttributes(excludeBits = (1uL shl 10) or OfficialStdxChirAttribute.IMPORTED.mask or
                    (if (declaredParent != null) OfficialStdxChirAttribute.STATIC.mask else 0uL)),
                initializer = initializer,
                staticOwnerId = declaredParent?.let { semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, it) },
            )
            val target = if (base.hasAttribute(OfficialStdxChirAttribute.IMPORTED)) {
                importedVariablesById
            } else {
                globalVariablesById
            }
            if (target.put(indexed.id, declaration) != null) {
                throw CjmpOfficialChirImportException("Official CHIR repeats ${indexed.table.schemaType} VALUE#${indexed.id}")
            }
        }

        val importedFunctionsById = linkedMapOf<UInt, DefaultChirFunctionDeclaration>()
        semanticPackage.values.filter { indexed ->
            indexed.table.schemaType == "Function" &&
                indexed.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED) &&
                indexed.id !in codecSymbolAddresses
        }.forEach { indexed ->
            val ownerDefinitionId = indexed.table.requiredGlobalValue().optionalReference(
                "declaredParent",
                OfficialStdxChirTableDomain.DEFINITION,
            )?.takeIf { it != 0u }
            val resolver = typeImporterFor(ownerDefinitionId)
            val base = indexed.table.valueBase()
            val functionType = resolver.resolvePackageType(
                base.requiredReference("type", OfficialStdxChirTableDomain.TYPE),
            ).typeOrNull() as? ChirFunctionType
                ?: throw CjmpOfficialChirImportException("Imported Function VALUE#${indexed.id} has a non-function type")
            val genericTypeParameters = indexed.table.requiredReferences(
                "genericTypeParams",
                OfficialStdxChirTableDomain.TYPE,
            ).map(resolver::resolvePackageType)
            genericTypeParameters.forEachIndexed { index, type ->
                if (type.typeOrNull() !is ChirGenericType) {
                    throw CjmpOfficialChirImportException(
                        "Imported Function VALUE#${indexed.id} generic parameter #$index is not a generic type",
                    )
                }
            }
            val parameterIds = indexed.table.requiredReferences("params", OfficialStdxChirTableDomain.VALUE)
            if (parameterIds.size != functionType.parameterTypes.size) {
                throw CjmpOfficialChirImportException(
                    "Imported Function VALUE#${indexed.id} has ${parameterIds.size} parameter records for " +
                        "${functionType.parameterTypes.size} signature parameters",
                )
            }
            val parameters = functionType.parameterTypes.mapIndexed { index, parameterType ->
                val parameter = valuesById[parameterIds[index]]?.takeIf { it.table.schemaType == "Parameter" }
                    ?: throw CjmpOfficialChirImportException(
                        "Imported Function VALUE#${indexed.id} param $index is not an official Parameter",
                    )
                val parameterBase = parameter.table.valueBase()
                val resolvedParameterType = resolver.resolvePackageType(
                    parameterBase.requiredReference("type", OfficialStdxChirTableDomain.TYPE),
                )
                if (!ChirTypeRelations.areEquivalent(resolvedParameterType, parameterType)) {
                    throw CjmpOfficialChirImportException(
                        "Imported Function VALUE#${indexed.id} parameter $index disagrees with its function signature",
                    )
                }
                DefaultChirVariableDeclaration(
                    semanticId = ChirSemanticId(officialValueIdentity(parameter)),
                    name = parameter.table.requiredScalarString("srcCodeIdentifier"),
                    type = resolvedParameterType,
                    mutable = parameterBase.hasAttribute(10),
                    attributes = parameterBase.toChirAttributes(excludeBits = 1uL shl 10),
                )
            }
            val constructedTypeId = if (indexed.id in codecConstructors) {
                val ownerId = ownerDefinitionId ?: throw CjmpOfficialChirImportException("imported constructor has no owner")
                val owner = definitionsById.getValue(ownerId)
                val expectedKind = when (owner.table.schemaType) {
                    "ClassDef" -> FuncKind.CLASS_CONSTRUCTOR
                    "StructDef" -> FuncKind.STRUCT_CONSTRUCTOR
                    else -> throw CjmpOfficialChirImportException("invalid imported constructor owner kind")
                }
                val nominalType = resolver.resolvePackageType(owner.table.requiredTable("base").requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                val receiverType = functionType.parameterTypes.firstOrNull()?.typeOrNull() as? ChirRefType
                if (indexed.table.requiredScalarInt("funcKind").toUByte() != expectedKind || receiverType == null ||
                    !ChirTypeRelations.areEquivalent(receiverType.referencedType, nominalType) ||
                    functionType.returnType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT) ||
                    base.hasAttribute(OfficialStdxChirAttribute.STATIC)) {
                    throw CjmpOfficialChirImportException("invalid imported constructor signature")
                }
                semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, ownerId)
            } else null
            importedFunctionsById[indexed.id] = DefaultChirFunctionDeclaration(
                semanticId = ChirSemanticId(officialValueIdentity(indexed)),
                name = indexed.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                returnType = functionType.returnType,
                parameters = if (constructedTypeId != null) parameters.drop(1) else parameters,
                blocks = emptyList(),
                entryBlockId = null,
                attributes = if (base.hasAttribute(OfficialStdxChirAttribute.ABSTRACT))
                    base.toChirAttributes(excludeBits = OfficialStdxChirAttribute.IMPORTED.mask or OfficialStdxChirAttribute.STATIC.mask or OfficialStdxChirAttribute.ABSTRACT.mask) + ChirBooleanAttribute("abstract", true)
                    else base.toChirAttributes(excludeBits = OfficialStdxChirAttribute.IMPORTED.mask or OfficialStdxChirAttribute.STATIC.mask),
                constructedTypeId = constructedTypeId,
                hasBody = false,
                isImported = true,
                genericTypeParameters = genericTypeParameters,
                isStatic = base.hasAttribute(OfficialStdxChirAttribute.STATIC),
            )
        }

        val functionsByValueId = functionsByOfficialId + importedFunctionsById
        val variablesByValueId = globalVariablesById + importedVariablesById
        val typeDefinitions = mutableListOf<ChirTypeDeclaration>()
        val importedTypeDefinitions = mutableListOf<ChirTypeDeclaration>()
        semanticPackage.definitions.forEach { definition ->
            if (definition.table.schemaType !in setOf("ClassDef", "StructDef", "EnumDef", "ExtendDef")) return@forEach
            val customDefinition = definition.table.requiredTable("base")
            val resolver = typeImporterFor(definition.id)
            val formalTypeParameters = if (definition.table.schemaType == "ExtendDef") {
                definition.table.requiredReferences("genericParams", OfficialStdxChirTableDomain.TYPE)
                    .map(resolver::resolvePackageType)
            } else {
                resolver.resolveFormalTypeParameters(definition.id, customDefinition)
            }
            val typeParameterNames = formalTypeParameters.mapIndexed { index, parameter ->
                val generic = parameter.typeOrNull() as? ChirGenericType
                    ?: throw CjmpOfficialChirImportException(
                        "Official DEFINITION#${definition.id} generic parameter $index is not a generic type",
                    )
                generic.identifier
            }
            val instanceFields = customDefinition.sequence("instanceMemberVars").mapIndexed { index, value ->
                val field = (value as? OfficialStdxChirSemanticValue.Table)?.value
                    ?: throw CjmpOfficialChirImportException(
                        "Official DEFINITION#${definition.id} instanceMemberVars[$index] is not a MemberVarInfo",
                    )
                DefaultChirVariableDeclaration(
                    semanticId = if (definition.id in codecDefinitionMembers) {
                        ChirSemanticId(field.requiredScalarString("rawMangledName"))
                    } else semanticIds.syntheticId(
                        OfficialStdxChirTableDomain.DEFINITION,
                        "member-var:${definition.id}:$index",
                    ),
                    name = field.requiredScalarString("name"),
                    type = resolver.resolvePackageType(field.requiredReference("type", OfficialStdxChirTableDomain.TYPE)),
                    mutable = field.hasAttribute(10),
                    attributes = field.toChirAttributes(excludeBits = 1uL shl 10),
                )
            }
            val staticFields = customDefinition.requiredReferences(
                "staticMemberVars",
                OfficialStdxChirTableDomain.VALUE,
            ).map { valueId ->
                variablesByValueId[valueId]?.also { field ->
                    if (field.staticOwnerId != semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, definition.id)) {
                        throw CjmpOfficialChirImportException("static variable ownership mismatch at VALUE#$valueId")
                    }
                } ?: throw CjmpOfficialChirImportException(
                        "Official DEFINITION#${definition.id} references missing static variable VALUE#$valueId",
                    )
            }
            val memberFunctions = customDefinition.requiredReferences(
                "methods",
                OfficialStdxChirTableDomain.VALUE,
            ).map { valueId ->
                functionsByValueId[valueId]
                    ?: throw CjmpOfficialChirImportException(
                        "Official DEFINITION#${definition.id} references missing method VALUE#$valueId",
                    )
            }
            val unorderedMembers = instanceFields + staticFields + memberFunctions
            val memberDeclarations = codecDefinitionMembers[definition.id]?.let { order ->
                val byIdentity = unorderedMembers.associateBy { it.semanticId }
                if (byIdentity.size != unorderedMembers.size || order.toSet() != byIdentity.keys) {
                    throw CjmpOfficialChirImportException("Stdx member order does not match definition #${definition.id}")
                }
                order.map(byIdentity::getValue)
            } ?: unorderedMembers
            val name = customDefinition.requiredScalarString("srcCodeIdentifier")
            val attributes = customDefinition.toChirAttributes(excludeBits = OfficialStdxChirAttribute.IMPORTED.mask)
            val declaration: ChirTypeDeclaration = when (definition.table.schemaType) {
                "ClassDef" -> {
                    val superclassId = definition.table.optionalReference(
                        "superClass",
                        OfficialStdxChirTableDomain.TYPE,
                    )?.takeIf { it != 0u }
                    val implementedTypes = customDefinition.requiredReferences(
                        "implementedInterfaces",
                        OfficialStdxChirTableDomain.TYPE,
                    ).map(resolver::resolvePackageType)
                    DefaultChirClassDeclaration(
                        semanticId = semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, definition.id),
                        name = name,
                        typeDeclarationId = customTypeDeclarationId(customDefinition),
                        typeParameters = typeParameterNames,
                        superTypes = superclassId?.let { listOf(resolver.resolvePackageType(it)) }.orEmpty(),
                        implementedTypes = implementedTypes,
                        memberDeclarations = memberDeclarations,
                        attributes = attributes,
                        typeParameterTypes = formalTypeParameters,
                        isInterface = !definition.table.requiredScalarBoolean("isClass"),
                        directSuperclassId = superclassId?.let { typeId ->
                            val parentType = typesById[typeId]?.table?.findNestedTable("CustomType")
                                ?: throw CjmpOfficialChirImportException("Superclass has no custom type definition")
                            val parentDefinition = parentType.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
                            semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, parentDefinition)
                        },
                    )
                }
                "StructDef" -> DefaultChirStructDeclaration(
                    semanticId = semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, definition.id),
                    name = name,
                    typeDeclarationId = customTypeDeclarationId(customDefinition),
                    typeParameters = typeParameterNames,
                    fieldDeclarations = instanceFields,
                    memberDeclarations = memberDeclarations,
                    attributes = attributes,
                    typeParameterTypes = formalTypeParameters,
                )
                "EnumDef" -> {
                    val caseTypes = resolver.resolveEnumCaseTypes(definition, formalTypeParameters)
                    DefaultChirEnumDeclaration(
                        semanticId = semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, definition.id),
                        name = name,
                        typeDeclarationId = customTypeDeclarationId(customDefinition),
                        typeParameters = typeParameterNames,
                        cases = caseTypes.map(ChirEnumCaseType::name),
                        memberDeclarations = memberDeclarations,
                        attributes = attributes,
                        typeParameterTypes = formalTypeParameters,
                        caseTypes = caseTypes,
                    )
                }
                "ExtendDef" -> {
                    val extendedType = definition.table.requiredReference("extendedType", OfficialStdxChirTableDomain.TYPE)
                    val extendedTypes = customDefinition.requiredReferences(
                        "implementedInterfaces",
                        OfficialStdxChirTableDomain.TYPE,
                    ).map(resolver::resolvePackageType)
                    DefaultChirExtendDeclaration(
                        semanticId = semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, definition.id),
                        name = name,
                        targetType = resolver.resolvePackageType(extendedType),
                        extendedTypes = extendedTypes,
                        typeParameters = typeParameterNames,
                        memberDeclarations = memberDeclarations,
                        attributes = attributes,
                        typeParameterTypes = formalTypeParameters,
                    )
                }
                else -> error("custom definition filter changed unexpectedly")
            }
            if (customDefinition.hasAttribute(16)) importedTypeDefinitions += declaration else typeDefinitions += declaration
        }

        val globalVariables = globalVariablesById.filterKeys { valueId ->
            val globalValue = semanticPackage.values.single { it.id == valueId }.table.requiredGlobalValue()
            globalValue.optionalReference("declaredParent", OfficialStdxChirTableDomain.DEFINITION)
                ?.takeIf { it != 0u } == null &&
                globalValue.requiredScalarString("packageName").isNotBlank()
        }.values.toList()
        val importedVariables = importedVariablesById.filterKeys { valueId ->
            val globalValue = semanticPackage.values.single { it.id == valueId }.table.requiredGlobalValue()
            globalValue.optionalReference("declaredParent", OfficialStdxChirTableDomain.DEFINITION)
                ?.takeIf { it != 0u } == null &&
                globalValue.requiredScalarString("packageName").isNotBlank()
        }.values.toList()
        val importedFunctions = importedFunctionsById.filterKeys { valueId ->
            val globalValue = semanticPackage.values.single { it.id == valueId }.table.requiredGlobalValue()
            globalValue.optionalReference("declaredParent", OfficialStdxChirTableDomain.DEFINITION)
                ?.takeIf { it != 0u } == null &&
                globalValue.requiredScalarString("packageName").isNotBlank()
        }.values.toList()
        return PackageDeclarations(
            globalVariables = globalVariables,
            importedVariables = importedVariables,
            importedFunctions = importedFunctions,
            typeDefinitions = typeDefinitions,
            importedTypeDefinitions = importedTypeDefinitions,
        )
    }

    private fun customTypeDeclarationId(customDefinition: OfficialStdxChirSemanticTable): ChirTypeDeclarationId {
        val packageName = customDefinition.requiredScalarString("packageName")
        val name = customDefinition.requiredScalarString("srcCodeIdentifier")
        if (name.isBlank()) {
            throw CjmpOfficialChirImportException("Official CHIR custom type definition has no qualified source identity")
        }
        return ChirTypeDeclarationId(packageName, name)
    }

    private fun selectInitializer(
        officialValueId: UInt,
        kind: String,
        valuesById: Map<UInt, OfficialStdxChirIndexedTable>,
        selectedFunctions: MutableMap<UInt, Pair<ChirSemanticId, OfficialStdxChirIndexedTable>>,
    ): ChirSemanticId? {
        if (officialValueId == 0u) return null
            val function = valuesById[officialValueId]
            ?.takeIf {
                it.table.schemaType == "Function" &&
                    !it.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
            }
            ?: throw CjmpOfficialChirImportException(
                "Official CHIR $kind identity $officialValueId does not reference a function",
            )
        val identity = functionIdentity(function)
        selectedFunctions[officialValueId] = ChirSemanticId(identity) to function
        return ChirSemanticId(identity)
    }

    private fun functionIdentity(function: OfficialStdxChirIndexedTable): String {
        val value = officialValueIdentity(function)
        if (value.isBlank()) {
            throw CjmpOfficialChirImportException(
                "Official CHIR function ${function.id} has no stable declaration identity",
            )
        }
        return value
    }

    private fun includeDirectFunctionDependencies(
        selectedFunctions: MutableMap<UInt, Pair<ChirSemanticId, OfficialStdxChirIndexedTable>>,
        valuesById: Map<UInt, OfficialStdxChirIndexedTable>,
        expressionsById: Map<UInt, OfficialStdxChirIndexedTable>,
    ) {
        val pending = ArrayDeque(selectedFunctions.keys)
        val visited = mutableSetOf<UInt>()
        while (pending.isNotEmpty()) {
            val functionId = pending.removeFirst()
            if (!visited.add(functionId)) continue
            val function = valuesById[functionId]
                ?.takeIf {
                    it.table.schemaType == "Function" &&
                        !it.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
                }
                ?: throw CjmpOfficialChirImportException("function closure references missing Function VALUE#$functionId")
            val bodyId = function.table.requiredReference("body", OfficialStdxChirTableDomain.VALUE)
            if (function.table.valueBase().hasAttribute(OfficialStdxChirAttribute.ABSTRACT)) {
                if (bodyId != 0u) {
                    throw CjmpOfficialChirImportException("abstract Function VALUE#$functionId must not have a body")
                }
                continue
            }
            if (bodyId == 0u) {
                throw CjmpOfficialChirImportException(
                    "Function VALUE#$functionId has no body and is not marked imported or abstract",
                )
            }
            val body = valuesById[bodyId]
                ?.takeIf { it.table.schemaType == "BlockGroup" }
                ?: throw CjmpOfficialChirImportException("Function VALUE#$functionId body is not a BlockGroup")
            body.table.requiredReferences("blocks", OfficialStdxChirTableDomain.VALUE).forEach { blockId ->
                val block = valuesById[blockId]
                    ?.takeIf { it.table.schemaType == "Block" }
                    ?: throw CjmpOfficialChirImportException("Function VALUE#$functionId references non-block VALUE#$blockId")
                block.table.requiredReferences("exprs", OfficialStdxChirTableDomain.EXPRESSION).forEach expressionLoop@{ expressionId ->
                    val expression = expressionsById[expressionId]
                        ?: throw CjmpOfficialChirImportException("Function VALUE#$functionId references missing EXPRESSION#$expressionId")
                    if (expression.expressionBase().requiredScalarInt("kind").toUByte() != CHIRExprKind.Apply) {
                        return@expressionLoop
                    }
                    val operands = expression.expressionBase()
                        .requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                    val calleeId = operands.firstOrNull() ?: throw CjmpOfficialChirImportException(
                        "APPLY EXPRESSION#$expressionId has no callee operand",
                    )
                    val callee = valuesById[calleeId]
                        ?: throw CjmpOfficialChirImportException("APPLY EXPRESSION#$expressionId references missing callee VALUE#$calleeId")
                    if (callee.table.schemaType != "Function" ||
                        callee.table.valueBase().hasAttribute(OfficialStdxChirAttribute.IMPORTED)
                    ) return@expressionLoop
                    val identity = ChirSemanticId(functionIdentity(callee))
                    val existing = selectedFunctions[calleeId]
                    if (existing != null && existing.first != identity) {
                        throw CjmpOfficialChirImportException(
                            "official Function VALUE#$calleeId resolves to conflicting CJMP identities " +
                                "${existing.first.value} and ${identity.value}",
                        )
                    }
                    if (existing == null) {
                        selectedFunctions[calleeId] = identity to callee
                        pending.addLast(calleeId)
                    }
                }
            }
        }
    }

    /** Types belong to the package/definition graph, not to an arbitrary function. */
    private class PackageTypeResolver(
        private val typesById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val definitionsById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val scope: String,
        private val ownerDefinition: UInt?,
        private val omittedNominalLayouts: Set<UInt>,
    ) {
        private val resolvedTypes = mutableMapOf<UInt, ChirTypeRef>()
        private val resolvingTypes = mutableSetOf<UInt>()

        private fun resolveType(typeId: UInt): ChirTypeRef {
            if (typeId == 0u) fail("$scope references the invalid TYPE#0")
            resolvedTypes[typeId]?.let { return it }
            if (!resolvingTypes.add(typeId)) return recursiveTypeReference(typeId)
            try {
                val indexed = typesById[typeId] ?: fail("$scope references missing TYPE#$typeId")
                val type = indexed.table.findNestedTable("Type")
                    ?: fail("official TYPE#$typeId has no CHIR Type base table")
                val kind = type.requiredScalarInt("kind").toUByte()
                val arguments = type.requiredReferences("argTys", OfficialStdxChirTableDomain.TYPE)
                    .map(::resolveType)
                val resolved = when (kind) {
                    CHIRTypeKind.UNIT -> ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
                    CHIRTypeKind.BOOLEAN -> ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
                    CHIRTypeKind.INT8 -> ChirResolvedTypeRef(ChirPrimitiveType.INT8)
                    CHIRTypeKind.INT16 -> ChirResolvedTypeRef(ChirPrimitiveType.INT16)
                    CHIRTypeKind.INT32 -> ChirResolvedTypeRef(ChirPrimitiveType.INT32)
                    CHIRTypeKind.INT64 -> ChirResolvedTypeRef(ChirPrimitiveType.INT64)
                    CHIRTypeKind.INT_NATIVE -> ChirResolvedTypeRef(ChirPrimitiveType.INT_NATIVE)
                    CHIRTypeKind.UINT8 -> ChirResolvedTypeRef(ChirPrimitiveType.UINT8)
                    CHIRTypeKind.UINT16 -> ChirResolvedTypeRef(ChirPrimitiveType.UINT16)
                    CHIRTypeKind.UINT32 -> ChirResolvedTypeRef(ChirPrimitiveType.UINT32)
                    CHIRTypeKind.UINT64 -> ChirResolvedTypeRef(ChirPrimitiveType.UINT64)
                    CHIRTypeKind.UINT_NATIVE -> ChirResolvedTypeRef(ChirPrimitiveType.UINT_NATIVE)
                    CHIRTypeKind.FLOAT16 -> ChirResolvedTypeRef(ChirPrimitiveType.FLOAT16)
                    CHIRTypeKind.FLOAT32 -> ChirResolvedTypeRef(ChirPrimitiveType.FLOAT32)
                    CHIRTypeKind.FLOAT64 -> ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64)
                    CHIRTypeKind.RUNE -> ChirResolvedTypeRef(ChirPrimitiveType.RUNE)
                    CHIRTypeKind.NOTHING -> ChirResolvedTypeRef(ChirPrimitiveType.NOTHING)
                    CHIRTypeKind.VOID -> ChirResolvedTypeRef(ChirPrimitiveType.VOID)
                    CHIRTypeKind.TUPLE -> ChirResolvedTypeRef(ChirTupleType(arguments))
                    CHIRTypeKind.STRUCT -> ChirResolvedTypeRef(
                        ChirStructType(
                            declarationId = customTypeDeclarationId(indexed, typeId, "StructDef"),
                            fieldTypes = if (typeId in omittedNominalLayouts) emptyList() else customTypeFieldTypes(indexed, typeId, arguments),
                            typeArguments = arguments,
                        ),
                    )
                    CHIRTypeKind.CLASS -> ChirResolvedTypeRef(
                        ChirClassType(
                            declarationId = customTypeDeclarationId(indexed, typeId, "ClassDef"),
                            fieldTypes = if (typeId in omittedNominalLayouts) emptyList() else customTypeFieldTypes(indexed, typeId, arguments),
                            typeArguments = arguments,
                        ),
                    )
                    CHIRTypeKind.ENUM -> ChirResolvedTypeRef(
                        ChirEnumType(
                            declarationId = customTypeDeclarationId(indexed, typeId, "EnumDef"),
                            cases = enumCases(indexed, typeId, arguments),
                            typeArguments = arguments,
                            nonExhaustive = enumIsNonExhaustive(indexed, typeId),
                        ),
                    )
                    CHIRTypeKind.GENERIC -> {
                        val genericType = indexed.table.findNestedTable("GenericType")
                            ?: fail("official TYPE#$typeId has no GenericType metadata")
                        ChirResolvedTypeRef(
                            ChirGenericType(
                                identifier = genericType.requiredScalarString("srcCodeIdentifier"),
                                upperBounds = genericType.requiredReferences(
                                    "upperBounds",
                                    OfficialStdxChirTableDomain.TYPE,
                                ).map(::resolveType),
                                semanticIdentity = genericType.requiredScalarString("identifier"),
                            ),
                        )
                    }
                    CHIRTypeKind.FUNC -> {
                        val funcType = indexed.table.findNestedTable("FuncType")
                            ?: fail("official TYPE#$typeId has no FuncType metadata")
                        val isCFunctionType = funcType.requiredScalarBoolean("isCfuncType")
                        val hasVarArg = funcType.requiredScalarBoolean("hasVarArg")
                        val returnType = arguments.lastOrNull()
                            ?: fail("official TYPE#$typeId function type has no return type")
                        ChirResolvedTypeRef(
                            ChirFunctionType(
                                parameterTypes = arguments.dropLast(1),
                                returnType = returnType,
                                isCFunctionType = isCFunctionType,
                                hasVarArg = hasVarArg,
                            ),
                        )
                    }
                    CHIRTypeKind.RAWARRAY -> {
                        val rawArrayType = indexed.table.findNestedTable("RawArrayType")
                            ?: fail("official TYPE#$typeId has no RawArrayType metadata")
                        val elementType = arguments.singleOrNull()
                            ?: fail("official TYPE#$typeId raw array must have one element type")
                        val dimensions = rawArrayType.requiredScalarUInt("dims")
                        if (dimensions == 0u) fail("official TYPE#$typeId raw array has zero dimensions")
                        ChirResolvedTypeRef(ChirRawArrayType(elementType, dimensions))
                    }
                    CHIRTypeKind.VARRAY -> {
                        val varrayType = indexed.table.findNestedTable("VArrayType")
                            ?: fail("official TYPE#$typeId has no VArrayType metadata")
                        val elementType = arguments.singleOrNull()
                            ?: fail("official TYPE#$typeId VArray must have one element type")
                        val size = varrayType.requiredScalarLong("size")
                        if (size < 0L) {
                            fail("official TYPE#$typeId VArray has unsupported size $size")
                        }
                        ChirResolvedTypeRef(ChirVArrayType(elementType, size))
                    }
                    CHIRTypeKind.C_POINTER -> ChirResolvedTypeRef(
                        ChirCPointerType(
                            arguments.singleOrNull()
                                ?: fail("official TYPE#$typeId C pointer must have one pointee type"),
                        ),
                    )
                    CHIRTypeKind.C_STRING -> ChirResolvedTypeRef(ChirCStringType)
                    CHIRTypeKind.REFTYPE -> {
                        val referredType = arguments.singleOrNull()
                            ?: fail("official TYPE#$typeId reference type must have one argument")
                        ChirResolvedTypeRef(ChirRefType(referredType, mutable = true))
                    }
                    CHIRTypeKind.BOXTYPE -> ChirResolvedTypeRef(
                        ChirBoxType(
                            arguments.singleOrNull()
                                ?: fail("official TYPE#$typeId box type must have one element type"),
                        ),
                    )
                    CHIRTypeKind.THIS -> {
                        if (arguments.isNotEmpty()) fail("official TYPE#$typeId this type cannot have arguments")
                        ChirResolvedTypeRef(ChirThisType(ownerTypeName(typeId)))
                    }
                    else -> fail("Official CHIR type kind $kind at TYPE#$typeId has no repository CHIR mapping")
                }
                resolvedTypes[typeId] = resolved
                return resolved
            } finally {
                resolvingTypes.remove(typeId)
            }
        }

        private fun recursiveTypeReference(typeId: UInt): ChirTypeRef {
            val indexedType = typesById[typeId]
                ?: fail("$scope references missing recursive TYPE#$typeId")
            val type = indexedType.table.findNestedTable("Type")
                ?: fail("recursive official TYPE#$typeId has no CHIR Type base table")
            val kind = type.requiredScalarInt("kind").toUByte()
            val arguments = type.requiredReferences("argTys", OfficialStdxChirTableDomain.TYPE)
                .map(::resolveType)
            return when (kind) {
                CHIRTypeKind.STRUCT -> ChirResolvedTypeRef(
                    ChirStructType(
                        declarationId = customTypeDeclarationId(indexedType, typeId, "StructDef"),
                        typeArguments = arguments,
                    ),
                )
                CHIRTypeKind.CLASS -> ChirResolvedTypeRef(
                    ChirClassType(
                        declarationId = customTypeDeclarationId(indexedType, typeId, "ClassDef"),
                        typeArguments = arguments,
                    ),
                )
                CHIRTypeKind.ENUM -> ChirResolvedTypeRef(
                    ChirEnumType(
                        declarationId = customTypeDeclarationId(indexedType, typeId, "EnumDef"),
                        typeArguments = arguments,
                        nonExhaustive = enumIsNonExhaustive(indexedType, typeId),
                    ),
                )
                CHIRTypeKind.GENERIC -> {
                    val genericType = indexedType.table.findNestedTable("GenericType")
                        ?: fail("recursive official TYPE#$typeId has no GenericType metadata")
                    ChirResolvedTypeRef(
                        ChirGenericType(
                            identifier = genericType.requiredScalarString("srcCodeIdentifier"),
                            semanticIdentity = genericType.requiredScalarString("identifier"),
                        ),
                    )
                }
                CHIRTypeKind.FUNC -> {
                    val functionType = indexedType.table.findNestedTable("FuncType")
                        ?: fail("recursive official TYPE#$typeId has no FuncType metadata")
                    val returnType = arguments.lastOrNull()
                        ?: fail("recursive official TYPE#$typeId function type has no return type")
                    ChirResolvedTypeRef(
                        ChirFunctionType(
                            parameterTypes = arguments.dropLast(1),
                            returnType = returnType,
                            isCFunctionType = functionType.requiredScalarBoolean("isCfuncType"),
                            hasVarArg = functionType.requiredScalarBoolean("hasVarArg"),
                        ),
                    )
                }
                CHIRTypeKind.REFTYPE -> ChirResolvedTypeRef(
                    ChirRefType(
                        referencedType = arguments.singleOrNull()
                            ?: fail("recursive official TYPE#$typeId reference type must have one argument"),
                        mutable = true,
                    ),
                )
                CHIRTypeKind.BOXTYPE -> ChirResolvedTypeRef(
                    ChirBoxType(
                        arguments.singleOrNull()
                            ?: fail("recursive official TYPE#$typeId box type must have one argument"),
                    ),
                )
                else -> fail(
                    "recursive official TYPE#$typeId has unsupported kind $kind and cannot be represented",
                )
            }
        }

        private fun customTypeDeclarationId(
            indexedType: OfficialStdxChirIndexedTable,
            typeId: UInt,
            expectedDefinitionType: String,
        ): ChirTypeDeclarationId {
            val customType = indexedType.table.findNestedTable("CustomType")
                ?: fail("official TYPE#$typeId has no CustomType table")
            val definitionId = customType.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
            val definition = definitionsById[definitionId]
                ?: fail("official TYPE#$typeId references missing DEFINITION#$definitionId")
            if (definition.table.schemaType != expectedDefinitionType) {
                fail(
                    "official TYPE#$typeId has kind ${indexedType.table.findNestedTable("Type")?.requiredScalarInt("kind")}, " +
                        "but DEFINITION#$definitionId is ${definition.table.schemaType}",
                )
            }
            val customDefinition = definition.table.requiredTable("base")
            val definitionIdInBase = customDefinition.requiredScalarUInt("customTypeDefId")
            if (definitionIdInBase != definitionId) {
                fail("official TYPE#$typeId resolves to an inconsistent custom type definition")
            }
            val packageName = customDefinition.requiredScalarString("packageName")
            val sourceName = customDefinition.requiredScalarString("srcCodeIdentifier")
            if (sourceName.isBlank()) {
                fail("official TYPE#$typeId custom type has no qualified source identity")
            }
            return ChirTypeDeclarationId(packageName, sourceName)
        }

        private fun ownerTypeName(typeId: UInt): String {
            val ownerDefinitionId = ownerDefinition
                ?: fail("official TYPE#$typeId uses this outside a declared custom type")
            val ownerDefinition = definitionsById[ownerDefinitionId]
                ?: fail("$scope references missing owner DEFINITION#$ownerDefinitionId")
            if (ownerDefinition.table.schemaType !in setOf("ClassDef", "EnumDef", "StructDef", "ExtendDef")) {
                fail(
                    "$scope this owner DEFINITION#$ownerDefinitionId is " +
                        ownerDefinition.table.schemaType,
                )
            }
            val customDefinition = ownerDefinition.table.requiredTable("base")
            val packageName = customDefinition.requiredScalarString("packageName")
            val sourceName = customDefinition.requiredScalarString("srcCodeIdentifier")
            if (packageName.isBlank() || sourceName.isBlank()) {
                fail("$scope this owner has no qualified source identity")
            }
            return "$packageName.$sourceName"
        }

        private fun customTypeFieldTypes(
            indexedType: OfficialStdxChirIndexedTable,
            typeId: UInt,
            actualTypeArguments: List<ChirTypeRef>,
        ): List<ChirTypeRef> {
            val customType = indexedType.table.findNestedTable("CustomType")
                ?: fail("official TYPE#$typeId has no CustomType table")
            val definitionId = customType.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
            val definition = definitionsById[definitionId]
                ?: fail("official TYPE#$typeId references missing DEFINITION#$definitionId")
            val customDefinition = definition.table.requiredTable("base")
            val memberTypes = customDefinition.sequence("instanceMemberVars").mapIndexed { index, memberValue ->
                val member = (memberValue as? OfficialStdxChirSemanticValue.Table)?.value
                    ?: fail("official DEFINITION#$definitionId instanceMemberVars[$index] is not a MemberVarInfo")
                val fieldTypeId = member.requiredReference("type", OfficialStdxChirTableDomain.TYPE)
                resolveType(fieldTypeId)
            }
            return ChirTypeRelations.instantiateMemberTypes(
                formalTypeParameters = customTypeFormalParameters(definitionId, customDefinition),
                actualTypeArguments = actualTypeArguments,
                memberTypes = memberTypes,
            )
        }

        private fun enumCases(
            indexedType: OfficialStdxChirIndexedTable,
            typeId: UInt,
            actualTypeArguments: List<ChirTypeRef>,
        ): List<ChirEnumCaseType> {
            val customType = indexedType.table.findNestedTable("CustomType")
                ?: fail("official TYPE#$typeId has no CustomType table")
            val definitionId = customType.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
            val definition = definitionsById[definitionId]
                ?: fail("official TYPE#$typeId references missing DEFINITION#$definitionId")
            val customDefinition = definition.table.requiredTable("base")
            val formalTypeParameters = customTypeFormalParameters(definitionId, customDefinition)
            val constructors = when (val value = definition.table.fields["ctors"]) {
                null, OfficialStdxChirSemanticValue.NullValue -> emptyList()
                is OfficialStdxChirSemanticValue.Sequence -> value.values
                else -> fail("official DEFINITION#$definitionId ctors is not a sequence")
            }
            return constructors.mapIndexed { index, constructorValue ->
                val constructor = (constructorValue as? OfficialStdxChirSemanticValue.Table)?.value
                    ?: fail("official DEFINITION#$definitionId ctors[$index] is not an EnumCtorInfo")
                val functionTypeId = constructor.requiredReference("funcType", OfficialStdxChirTableDomain.TYPE)
                val functionType = resolveType(functionTypeId).typeOrNull() as? ChirFunctionType
                    ?: fail("official DEFINITION#$definitionId ctors[$index] does not reference a function type")
                ChirEnumCaseType(
                    name = constructor.requiredScalarString("srcCodeName"),
                    payloadTypes = ChirTypeRelations.instantiateMemberTypes(
                        formalTypeParameters = formalTypeParameters,
                        actualTypeArguments = actualTypeArguments,
                        memberTypes = functionType.parameterTypes,
                    ),
                )
            }
        }

        private fun enumIsNonExhaustive(indexedType: OfficialStdxChirIndexedTable, typeId: UInt): Boolean {
            val customType = indexedType.table.findNestedTable("CustomType")
                ?: fail("official TYPE#$typeId has no CustomType table")
            val definitionId = customType.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
            val definition = definitionsById[definitionId]
                ?: fail("official TYPE#$typeId references missing DEFINITION#$definitionId")
            if (definition.table.schemaType != "EnumDef") {
                fail("official TYPE#$typeId references ${definition.table.schemaType}, expected EnumDef")
            }
            return definition.table.requiredScalarBoolean("nonExhaustive")
        }

        private fun customTypeFormalParameters(
            definitionId: UInt,
            customDefinition: OfficialStdxChirSemanticTable,
        ): List<ChirTypeRef> {
            val genericDefinitionId = customDefinition.optionalReference(
                "genericDecl",
                OfficialStdxChirTableDomain.DEFINITION,
            )?.takeIf { it != 0u } ?: definitionId

            val genericDefinition = definitionsById[genericDefinitionId]
                ?: fail("official DEFINITION#$definitionId references missing declaration DEFINITION#$genericDefinitionId")
            val genericTypeId = genericDefinition.table.requiredTable("base")
                .requiredReference("type", OfficialStdxChirTableDomain.TYPE)
            val genericType = typesById[genericTypeId]
                ?: fail("official generic DEFINITION#$genericDefinitionId references missing TYPE#$genericTypeId")
            val genericTypeBase = genericType.table.findNestedTable("Type")
                ?: fail("official generic TYPE#$genericTypeId has no CHIR Type base table")
            return genericTypeBase.requiredReferences("argTys", OfficialStdxChirTableDomain.TYPE)
                .map(::resolveType)
        }

        fun resolvePackageType(typeId: UInt): ChirTypeRef = resolveType(typeId)

        fun resolveFormalTypeParameters(
            definitionId: UInt,
            customDefinition: OfficialStdxChirSemanticTable,
        ): List<ChirTypeRef> = customTypeFormalParameters(definitionId, customDefinition)

        fun resolveEnumCaseTypes(
            definition: OfficialStdxChirIndexedTable,
            formalTypeParameters: List<ChirTypeRef>,
        ): List<ChirEnumCaseType> = definition.table.sequence("ctors").mapIndexed { index, value ->
            val constructor = (value as? OfficialStdxChirSemanticValue.Table)?.value
                ?: fail("official DEFINITION#${definition.id} ctors[$index] is not an EnumCtorInfo")
            val functionTypeId = constructor.requiredReference("funcType", OfficialStdxChirTableDomain.TYPE)
            val functionType = resolveType(functionTypeId).typeOrNull() as? ChirFunctionType
                ?: fail("official DEFINITION#${definition.id} ctors[$index] does not reference a function type")
            ChirEnumCaseType(
                name = constructor.requiredScalarString("srcCodeName"),
                payloadTypes = ChirTypeRelations.instantiateMemberTypes(
                    formalTypeParameters = formalTypeParameters,
                    actualTypeArguments = formalTypeParameters,
                    memberTypes = functionType.parameterTypes,
                ),
            )
        }

        private fun fail(message: String): Nothing = throw CjmpOfficialChirImportException(message)
    }

    private class FunctionImporter(
        private val semanticIds: OfficialStdxChirSemanticIdMap,
        private val valuesById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val expressionsById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val typesById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val definitionsById: Map<UInt, OfficialStdxChirIndexedTable>,
        private val functionIdentitiesByOfficialId: Map<UInt, ChirSemanticId>,
        private val importedFunctions: MutableMap<ChirSemanticId, DefaultChirFunctionDeclaration>,
        private val semanticId: ChirSemanticId,
        private val function: OfficialStdxChirIndexedTable,
        private val blockNames: Map<UInt, String>,
        private val packageInitializer: ChirSemanticId?,
        private val codecGlobalInitializers: Set<UInt>,
        private val codecConstructors: Set<UInt>,
        private val codecInstanceInitializers: Set<UInt>,
        private val codecConstructionRoles: Map<UInt, StdxConstructionRole>,
        private val consumedConstructionRoles: MutableSet<UInt>,
        private val codecOmittedNominalLayouts: Set<UInt>,
        private val codecOperandUseMetadata: Map<Pair<UInt, Int>, StdxCodecOperandUseMetadata>,
        private val codecResultLocalMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
        private val codecFunctionReturnMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
        private val codecExpressionOperators: Map<UInt, String>,
        private val codecSymbolAddresses: Map<UInt, StdxCodecSymbolAddressMetadata>,
    ) {
        private val baseValue = function.table.valueBase()
        private val typeResolver = PackageTypeResolver(typesById, definitionsById, "function ${semanticId.value}", ownerDefinitionId(), codecOmittedNominalLayouts)
        private val parameterDeclarations: List<DefaultChirVariableDeclaration>
        private val genericTypeParameters: List<ChirTypeRef>
        private val functionType: ChirFunctionType
        private val returnSlotId: UInt
        private val constructedTypeId: ChirSemanticId?
        private val constructorReceiverId: UInt?
        private val materializedConstants = linkedMapOf<UInt, ChirConstantValue>()

        init {
            genericTypeParameters = function.table.requiredReferences(
                "genericTypeParams",
                OfficialStdxChirTableDomain.TYPE,
            ).map(::resolveType)
            genericTypeParameters.forEachIndexed { index, type ->
                if (type.typeOrNull() !is ChirGenericType) {
                    fail("function ${semanticId.value} generic parameter #$index is not a generic type")
                }
            }
            functionType = baseValue.requiredReference("type", OfficialStdxChirTableDomain.TYPE)
                .let(::resolveType)
                .requireFunctionType("function ${semanticId.value}")
            val parameterIds = function.table.requiredReferences("params", OfficialStdxChirTableDomain.VALUE)
            if (parameterIds.size != functionType.parameterTypes.size) {
                fail(
                    "function ${semanticId.value} has ${parameterIds.size} parameter values but its type has " +
                        "${functionType.parameterTypes.size} parameters",
                )
            }
            val isConstructor = function.id in codecConstructors
            constructorReceiverId = if (isConstructor) parameterIds.firstOrNull()
                ?: fail("constructor has no explicit receiver parameter") else null
            constructedTypeId = if (isConstructor) {
                val ownerId = ownerDefinitionId() ?: fail("constructor has no nominal owner")
                val owner = definitionsById[ownerId] ?: fail("constructor owner does not exist")
                val expectedKind = when (owner.table.schemaType) {
                    "ClassDef" -> FuncKind.CLASS_CONSTRUCTOR
                    "StructDef" -> FuncKind.STRUCT_CONSTRUCTOR
                    else -> fail("constructor owner is not a class or struct")
                }
                if (function.table.requiredScalarInt("funcKind").toUByte() != expectedKind ||
                    functionType.returnType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT) ||
                    baseValue.hasAttribute(OfficialStdxChirAttribute.STATIC)) fail("invalid constructor function kind or signature")
                val nominalType = resolveType(owner.table.requiredTable("base").requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                val receiverType = functionType.parameterTypes.first().typeOrNull() as? ChirRefType
                    ?: fail("constructor receiver must be a reference")
                if (!ChirTypeRelations.areEquivalent(receiverType.referencedType, nominalType)) fail("constructor receiver has wrong nominal type")
                semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, ownerId)
            } else null
            parameterDeclarations = parameterIds.mapIndexed { index, parameterId ->
                val parameter = valuesById[parameterId]?.takeIf { it.table.schemaType == "Parameter" }
                    ?: fail("function parameter VALUE#$parameterId is not an official Parameter")
                val value = parameter.table.requiredTable("base")
                val type = value.requiredReference("type", OfficialStdxChirTableDomain.TYPE).let(::resolveType)
                if (type != functionType.parameterTypes[index]) {
                    fail("function parameter VALUE#$parameterId disagrees with the official function type")
                }
                DefaultChirVariableDeclaration(
                    semanticId = valueId(parameterId),
                    name = parameter.table.requiredScalarString("srcCodeIdentifier"),
                    type = type,
                    mutable = value.hasAttribute(10),
                )
            }
            returnSlotId = function.table.optionalReference("retVal", OfficialStdxChirTableDomain.VALUE) ?: 0u
        }

        fun import(): DefaultChirFunctionDeclaration {
            val bodyId = function.table.requiredReference("body", OfficialStdxChirTableDomain.VALUE)
            if (baseValue.hasAttribute(OfficialStdxChirAttribute.ABSTRACT)) {
                if (bodyId != 0u) fail("abstract Function VALUE#${function.id} must not have a body")
                return DefaultChirFunctionDeclaration(
                    semanticId = semanticId,
                    name = function.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                    returnType = functionType.returnType,
                    parameters = parameterDeclarations,
                    blocks = emptyList(),
                    entryBlockId = null,
                    hasBody = false,
                    attributes = baseValue.toChirAttributes(),
                    genericTypeParameters = genericTypeParameters,
                    isStatic = baseValue.hasAttribute(OfficialStdxChirAttribute.STATIC),
                )
            }
            if (baseValue.hasAttribute(OfficialStdxChirAttribute.IMPORTED)) {
                if (bodyId != 0u) fail("imported Function VALUE#${function.id} must not have a body")
                return DefaultChirFunctionDeclaration(
                    semanticId = semanticId,
                    name = function.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                    returnType = functionType.returnType,
                    parameters = parameterDeclarations,
                    blocks = emptyList(),
                    entryBlockId = null,
                    hasBody = false,
                    isImported = true,
                    attributes = baseValue.toChirAttributes(),
                    genericTypeParameters = genericTypeParameters,
                    isStatic = baseValue.hasAttribute(OfficialStdxChirAttribute.STATIC),
                )
            }
            if (bodyId == 0u) {
                fail("Function VALUE#${function.id} has no body and is not marked imported or abstract")
            }
            val body = valuesById[bodyId]?.takeIf { it.table.schemaType == "BlockGroup" }
                ?: fail("function ${semanticId.value} body VALUE#$bodyId is not an official BlockGroup")
            val blockIds = body.table.requiredReferences("blocks", OfficialStdxChirTableDomain.VALUE)
            if (blockIds.isEmpty()) fail("Function VALUE#${function.id} has an empty BlockGroup")
            val entryBlockId = body.table.requiredReference("entryBlock", OfficialStdxChirTableDomain.VALUE)
            if (entryBlockId !in blockIds) {
                fail("function ${semanticId.value} body has no valid entry block")
            }
            val successorsByBlock = blockIds.associateWith(::blockSuccessors)
            val referencedBlocks = successorsByBlock.values.flatten().toSet()
            if (!blockIds.containsAll(referencedBlocks)) {
                fail("function ${semanticId.value} has a control-flow edge to a missing block")
            }
            val unterminatedBlocks = blockIds.filter { blockId ->
                val block = valuesById[blockId]
                    ?: fail("function ${semanticId.value} body references missing block VALUE#$blockId")
                val terminatorId = block.table.requiredReferences(
                    "exprs",
                    OfficialStdxChirTableDomain.EXPRESSION,
                ).lastOrNull()
                terminatorId?.let(expressionsById::get)?.let(::isTerminatorExpression) != true
            }.toSet()
            if (entryBlockId in unterminatedBlocks || referencedBlocks.any(unterminatedBlocks::contains)) {
                fail("function ${semanticId.value} contains a reachable block without a terminator")
            }
            val blocks = blockIds.map(::importBlock)
            validateBlockPredecessors(blockIds, blocks)
            return DefaultChirFunctionDeclaration(
                semanticId = semanticId,
                name = function.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                returnType = functionType.returnType,
                parameters = if (constructedTypeId != null) parameterDeclarations.drop(1) else parameterDeclarations,
                blocks = blocks,
                constructedTypeId = constructedTypeId,
                entryBlockId = valueId(entryBlockId),
                attributes = baseValue.toChirAttributes(),
                genericTypeParameters = genericTypeParameters,
                isStatic = baseValue.hasAttribute(OfficialStdxChirAttribute.STATIC),
            )
        }

        private fun importBlock(blockId: UInt): ChirBlock {
            val indexedBlock = valuesById[blockId]?.takeIf { it.table.schemaType == "Block" }
                ?: fail("function ${semanticId.value} references non-block VALUE#$blockId")
            val expressions = indexedBlock.table.requiredReferences("exprs", OfficialStdxChirTableDomain.EXPRESSION)
            val predecessorIds = indexedBlock.table.requiredReferences("predecessors", OfficialStdxChirTableDomain.VALUE)
            val coreExpressions = mutableListOf<org.cangnova.cangjie.chir.core.expression.ChirExpression>()
            var terminator: org.cangnova.cangjie.chir.core.controlflow.ChirTerminator? = null
            expressions.forEachIndexed { index, expressionId ->
                val expression = expressionsById[expressionId]
                    ?: fail("function ${semanticId.value} references missing EXPRESSION#$expressionId")
                val isLast = index == expressions.lastIndex
                val base = expression.expressionBase()
                val kind = base.requiredScalarInt("kind").toUByte()
                if (terminator != null) fail("function ${semanticId.value} has an expression after its terminator")
                val constructionRole = codecConstructionRoles[expressionId]
                if (constructionRole != null) {
                    if (!consumedConstructionRoles.add(expressionId)) fail("duplicate construction expression")
                    importConstructionStep(expression, constructionRole, expressions.getOrNull(index - 1), expressions.getOrNull(index + 1))
                        ?.let(coreExpressions::add)
                    return@forEachIndexed
                }

                when (kind) {
                    CHIRExprKind.Goto -> {
                        requireLastTerminator(isLast, expressionId)
                        val operands = base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                        val target = operands.singleOrNull()
                            ?: fail("GOTO EXPRESSION#$expressionId must have one block operand")
                        terminator = ChirBranchTerminator(expressionId(expressionId), valueId(target))
                    }
                    CHIRExprKind.Branch -> {
                        requireLastTerminator(isLast, expressionId)
                        val operands = base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                        if (operands.size != 3) {
                            fail("BRANCH EXPRESSION#$expressionId must have condition and two block operands")
                        }
                        terminator = ChirConditionalBranchTerminator(
                            semanticId = expressionId(expressionId),
                            condition = resolveOperand(expressionId, 0, operands[0]),
                            trueTargetBlockId = valueId(operands[1]),
                            falseTargetBlockId = valueId(operands[2]),
                        )
                    }
                    CHIRExprKind.Exit -> {
                        requireLastTerminator(isLast, expressionId)
                        terminator = importReturn(expressionId, blockId, coreExpressions)
                    }
                    CHIRExprKind.RaiseException -> {
                        requireLastTerminator(isLast, expressionId)
                        val operands = base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                        if (operands.size !in 1..2) {
                            fail("RAISE_EXCEPTION EXPRESSION#$expressionId must have an exception and optional unwind block")
                        }
                        terminator = ChirThrowTerminator(
                            semanticId = expressionId(expressionId),
                            exceptionValue = resolveOperand(expressionId, 0, operands[0]),
                            unwindTargetBlockId = operands.getOrNull(1)?.let(::valueId),
                        )
                    }
                    CHIRExprKind.MultiBranch -> fail(
                        "function ${semanticId.value} has unsupported MultiBranch terminator EXPRESSION#$expressionId",
                    )
                    else -> when (expression.table.schemaType) {
                        "Debug" -> coreExpressions += importDebug(expression, predecessorIds)
                        "UnaryExpressionBase" -> coreExpressions += importUnary(expression)
                        "BinaryExpressionBase" -> coreExpressions += importBinary(expression)
                        "Tuple" -> coreExpressions += importTuple(expression)
                        "Field" -> coreExpressions += importField(expression)
                        "FieldByName" -> coreExpressions += importFieldByName(expression)
                        "GetElementRef" -> coreExpressions += importGetElementRef(expression)
                        "GetElementByName" -> coreExpressions += importGetElementByName(expression)
                        "NumericCastBase" -> coreExpressions += importTypeCast(expression)
                        "AllocateBase" -> coreExpressions += importAllocation(expression)
                        "RawArrayAllocateBase" -> coreExpressions += importRawArrayAllocate(expression)
                        "ApplyBase" -> coreExpressions += importApply(expression)
                        "InvokeBase" -> coreExpressions += importInvoke(expression)
                        "IntrinsicBase" -> coreExpressions += importIntrinsic(expression)
                        "StoreElementByName" -> coreExpressions += importStoreElementByName(expression)
                        "Expression" -> when (kind) {
                            CHIRExprKind.Tuple -> coreExpressions += importTuple(expression)
                            CHIRExprKind.RawArrayLiteralInit -> coreExpressions += importRawArrayLiteralInit(expression)
                            CHIRExprKind.RawArrayInitByValue -> coreExpressions += importRawArrayInitByValue(expression)
                            CHIRExprKind.Load -> coreExpressions += importLoad(expression)
                            CHIRExprKind.Constant -> coreExpressions += importConstant(expression)
                            CHIRExprKind.Store -> coreExpressions += importStore(expression)
                            else -> fail(
                                "function ${semanticId.value} has no lowering for official CHIR " +
                                    "${expression.table.schemaType} expression kind $kind EXPRESSION#$expressionId",
                            )
                        }
                        else -> fail(
                            "function ${semanticId.value} has no lowering for official CHIR " +
                                "${expression.table.schemaType} expression kind $kind EXPRESSION#$expressionId",
                        )
                    }
                }
            }
            return ChirBlock(
                semanticId = valueId(blockId),
                name = blockNames[blockId]
                    ?: indexedBlock.table.valueBase().requiredScalarString("identifier"),
                expressions = coreExpressions,
                terminator = terminator,
            )
        }

        private fun importConstructionStep(
            expression: OfficialStdxChirIndexedTable,
            role: StdxConstructionRole,
            previousId: UInt?,
            nextId: UInt?,
        ): ChirExpression? {
            val id = expression.id
            val base = expression.expressionBase()
            val operands = base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            fun kind(expected: UByte) = verifyExpressionKind(expression, expected, id)
            fun result(): ChirLocalValue = readResultLocal(base, id) ?: fail("construction step has no result VALUE")
            fun noResult() {
                if (readResultLocal(base, id) != null) fail("constructor Apply unexpectedly returns a value")
            }
            fun constructorCall(call: OfficialStdxChirIndexedTable): Pair<ChirCallExpression, UInt> {
                val ids = call.expressionBase().requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                val callee = ids.firstOrNull() ?: fail("constructor call has no target")
                if (callee !in codecConstructors) fail("constructor call target is not a repository constructor")
                val callValue = importApply(call)
                val receiverId = ids.getOrNull(1) ?: fail("constructor call has no receiver")
                if (callValue.resultType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT) || callValue.resultLocalValue != null ||
                    callValue.instantiatedTypeArguments.isNotEmpty()) fail("invalid constructor Apply signature")
                return callValue to receiverId
            }
            fun ownerOfConstructor(callee: UInt): UInt =
                valuesById.getValue(callee).table.requiredGlobalValue()
                    .requiredReference("declaredParent", OfficialStdxChirTableDomain.DEFINITION)
            fun allocatedOwner(allocated: OfficialStdxChirIndexedTable): UInt {
                val typeId = allocated.table.requiredReference("allocatedType", OfficialStdxChirTableDomain.TYPE)
                return typesById.getValue(typeId).table.findNestedTable("CustomType")
                    ?.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
                    ?: fail("construction allocation has no nominal owner")
            }
            return when (role) {
                StdxConstructionRole.AGGREGATE_CONSTANT -> {
                    val output = result()
                    val type = output.type
                    val expected = when (val aggregate = type.typeOrNull()) {
                        is ChirTupleType -> { kind(CHIRExprKind.Tuple); aggregate.elementTypes }
                        is ChirVArrayType -> {
                            kind(CHIRExprKind.VArrayExpr)
                            if (aggregate.size != operands.size.toLong()) fail("materialized VArray length mismatch")
                            List(operands.size) { aggregate.elementType }
                        }
                        is ChirStructType -> {
                            kind(CHIRExprKind.Tuple)
                            // The type resolver may intentionally omit redundant layout fields.
                            val definition = definitionsById.values.singleOrNull {
                                val definitionBase = it.table.requiredTable("base")
                                definitionBase.requiredScalarString("packageName") == aggregate.declarationId.packageName &&
                                    definitionBase.requiredScalarString("srcCodeIdentifier") == aggregate.declarationId.declarationName
                            } ?: fail("materialized struct has no definition")
                            definition.table.requiredTable("base").sequence("instanceMemberVars").map { item ->
                                val field = (item as? OfficialStdxChirSemanticValue.Table)?.value
                                    ?: fail("materialized struct field is not a table")
                                resolveType(field.requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                            }
                        }
                        else -> fail("materialized constant has non-aggregate type")
                    }
                    val resultType = resolveType(base.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE))
                    if (!ChirTypeRelations.areEquivalent(resultType, type) || output.associatedExpressionId != expressionId(id)) {
                        fail("materialized aggregate result type or backlink mismatch")
                    }
                    val elements = operands.mapIndexed { index, operand ->
                        val value = resolveOperand(id, index, operand) as? ChirConstantValue
                            ?: fail("materialized aggregate element is not a scalar or previously materialized constant")
                        ChirTypedConstant(value.type, value.constant)
                    }
                    if (elements.map { it.type } != expected) fail("materialized aggregate element type or count mismatch")
                    val outputId = base.requiredReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                    if (materializedConstants.put(outputId, ChirConstantValue(output.semanticId, type, ChirConstant.Aggregate(elements))) != null) {
                        fail("duplicate materialized aggregate VALUE")
                    }
                    null
                }
                StdxConstructionRole.SYMBOL_ADDRESS_GLOBAL -> {
                    kind(CHIRExprKind.Intrinsic)
                    val intrinsic = expression.table.findNestedTable("IntrinsicBase") ?: fail("global symbol address has no IntrinsicBase")
                    if (intrinsic.requiredScalarInt("intrinsicKind").toUShort() != ChirIntrinsicKind.INOUT_PARAM.schemaCode || operands.size != 1) {
                        fail("global symbol address is not an INOUT_PARAM operation")
                    }
                    val globalId = operands.single()
                    val global = valuesById[globalId]?.takeIf { it.table.schemaType == "GlobalVar" }
                        ?: fail("global symbol address operand is not a GlobalVar")
                    val resultId = base.requiredReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                    val metadata = codecSymbolAddresses[resultId]
                        ?: fail("global symbol address result has no symbol identity metadata")
                    if (metadata.kind != ChirConstantSymbolKind.GLOBAL || metadata.target != valueId(globalId)) {
                        fail("global symbol address metadata disagrees with its operand")
                    }
                    val pointer = result().type.typeOrNull() as? ChirCPointerType ?: fail("global symbol address result is not a CPointer")
                    val address = resolveType(global.table.valueBase().requiredReference("type", OfficialStdxChirTableDomain.TYPE)).typeOrNull() as? ChirRefType
                        ?: fail("global symbol address operand has no reference type")
                    if (!ChirTypeRelations.areEquivalent(pointer.pointeeType, address.referencedType)) {
                        fail("global symbol address pointee type mismatch")
                    }
                    null
                }
                StdxConstructionRole.ALLOCATE_REFERENCE, StdxConstructionRole.ALLOCATE_VALUE -> {
                    kind(CHIRExprKind.Allocate)
                    if (operands.isNotEmpty()) fail("construction allocation has operands")
                    val allocatedType = resolveType(expression.table.requiredReference("allocatedType", OfficialStdxChirTableDomain.TYPE))
                    val storage = result()
                    val ref = storage.type.typeOrNull() as? ChirRefType ?: fail("construction storage is not a reference")
                    if (!ChirTypeRelations.areEquivalent(ref.referencedType, allocatedType)) fail("allocation storage type mismatch")
                    val owner = semanticIds.idOf(OfficialStdxChirTableDomain.DEFINITION, allocatedOwner(expression))
                    val instanceType = if (role == StdxConstructionRole.ALLOCATE_REFERENCE) storage.type else allocatedType
                    ChirObjectAllocateExpression(expressionId(id), owner, instanceType)
                }
                StdxConstructionRole.CONSTRUCTOR_APPLY -> {
                    kind(CHIRExprKind.Apply)
                    if (nextId?.let(codecConstructionRoles::get) != StdxConstructionRole.CONSTRUCT_RESULT) fail("constructor Apply must be followed by its result projection")
                    noResult()
                    null
                }
                StdxConstructionRole.CONSTRUCT_RESULT -> {
                    val callId = previousId ?: fail("construction has no preceding Apply")
                    if (codecConstructionRoles[callId] != StdxConstructionRole.CONSTRUCTOR_APPLY) fail("construction result has no constructor Apply")
                    val callTable = expressionsById.getValue(callId)
                    val (call, receiverId) = constructorCall(callTable)
                    if (call.isSuperCall || operands.singleOrNull() != receiverId) fail("construction result refers to different storage")
                    val storage = valuesById.getValue(receiverId).table
                    if (storage.schemaType != "LocalVar") fail("construction receiver is not allocated storage")
                    val allocationId = storage.requiredReference("associatedExpr", OfficialStdxChirTableDomain.EXPRESSION)
                    val allocationRole = codecConstructionRoles[allocationId]
                    if (allocationRole !in setOf(StdxConstructionRole.ALLOCATE_REFERENCE, StdxConstructionRole.ALLOCATE_VALUE)) fail("construction receiver is not an allocation result")
                    val allocation = expressionsById.getValue(allocationId)
                    if (ownerOfConstructor(callTable.expressionBase().requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).first()) != allocatedOwner(allocation)) fail("constructor owner differs from allocation")
                    val allocatedType = resolveType(allocation.table.requiredReference("allocatedType", OfficialStdxChirTableDomain.TYPE))
                    val output = result()
                    val expectedType = if (allocationRole == StdxConstructionRole.ALLOCATE_REFERENCE) {
                        kind(CHIRExprKind.StaticCast)
                        resolveValue(receiverId).type
                    } else {
                        kind(CHIRExprKind.Load)
                        allocatedType
                    }
                    if (!ChirTypeRelations.areEquivalent(output.type, expectedType) || output.semanticId != expressionId(id)) fail("construction result type or identity mismatch")
                    ChirObjectConstructExpression(expressionId(id), expressionId(allocationId), call.callee.semanticId, call.arguments.drop(1), output.type)
                }
                StdxConstructionRole.SUPER_CAST -> {
                    kind(CHIRExprKind.StaticCast)
                    if (constructedTypeId == null || operands.singleOrNull() != constructorReceiverId ||
                        nextId?.let(codecConstructionRoles::get) != StdxConstructionRole.DELEGATE) fail("invalid super constructor receiver cast")
                    val next = expressionsById.getValue(requireNotNull(nextId))
                    val castResultId = base.requiredReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                    if (next.expressionBase().requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).getOrNull(1) != castResultId) fail("super call does not consume receiver cast")
                    result()
                    null
                }
                StdxConstructionRole.DELEGATE -> {
                    kind(CHIRExprKind.Apply)
                    if (constructedTypeId == null) fail("constructor delegation outside constructor")
                    val (call, receiverId) = constructorCall(expression)
                    val ownerId = ownerDefinitionId() ?: fail("delegating constructor has no owner")
                    val targetOwner = ownerOfConstructor(operands.first())
                    if (call.isSuperCall) {
                        val parentTypeId = definitionsById.getValue(ownerId).table.requiredReference("superClass", OfficialStdxChirTableDomain.TYPE)
                        val parent = typesById.getValue(parentTypeId).table.findNestedTable("CustomType")
                            ?.requiredReference("customTypeDef", OfficialStdxChirTableDomain.DEFINITION)
                        if (parent != targetOwner || previousId?.let(codecConstructionRoles::get) != StdxConstructionRole.SUPER_CAST ||
                            expressionsById.getValue(requireNotNull(previousId)).expressionBase().requiredReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE) != receiverId) fail("invalid direct super constructor delegation")
                        ChirSuperConstructorCallExpression(expressionId(id), call.callee.semanticId, call.arguments.drop(1))
                    } else {
                        if (receiverId != constructorReceiverId || targetOwner != ownerId) fail("invalid this constructor delegation")
                        ChirThisConstructorCallExpression(expressionId(id), call.callee.semanticId, call.arguments.drop(1))
                    }
                }
            }
        }

        private fun isTerminatorExpression(expression: OfficialStdxChirIndexedTable): Boolean =
            when (expression.expressionBase().requiredScalarInt("kind").toUByte()) {
                CHIRExprKind.Goto,
                CHIRExprKind.Branch,
                CHIRExprKind.MultiBranch,
                CHIRExprKind.Exit,
                CHIRExprKind.RaiseException,
                CHIRExprKind.Exclave,
                -> true
                else -> false
            }

        private fun blockSuccessors(blockId: UInt): List<UInt> {
            val block = valuesById[blockId]
                ?: fail("function ${semanticId.value} body references missing block VALUE#$blockId")
            val expressionIds = block.table.requiredReferences("exprs", OfficialStdxChirTableDomain.EXPRESSION)
            val terminatorId = expressionIds.lastOrNull() ?: return emptyList()
            val terminator = expressionsById[terminatorId]
                ?: fail("function ${semanticId.value} references missing EXPRESSION#$terminatorId")
            val base = terminator.expressionBase()
            val kind = base.requiredScalarInt("kind").toUByte()
            val operands = base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            return when (kind) {
                CHIRExprKind.Goto -> {
                    if (operands.size != 1) fail("GOTO EXPRESSION#$terminatorId must have one block operand")
                    operands
                }
                CHIRExprKind.Branch -> {
                    if (operands.size != 3) fail("BRANCH EXPRESSION#$terminatorId must have condition and two block operands")
                    operands.drop(1)
                }
                CHIRExprKind.MultiBranch -> {
                    if (operands.size < 2) fail("MULTIBRANCH EXPRESSION#$terminatorId has no default or case block")
                    operands.drop(1)
                }
                CHIRExprKind.RaiseException -> {
                    if (operands.size !in 1..2) {
                        fail("RAISE_EXCEPTION EXPRESSION#$terminatorId must have an exception and optional unwind block")
                    }
                    operands.drop(1)
                }
                else -> emptyList()
            }
        }
        private fun importAllocation(
            indexedExpression: OfficialStdxChirIndexedTable,
        ): ChirMemoryExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Allocate, expressionId)
            val expression = indexedExpression.expressionBase()
            if (expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).isNotEmpty()) {
                fail("ALLOCATE EXPRESSION#$expressionId has unexpected operands")
            }
            val targetType = indexedExpression.table.requiredReference("allocatedType", OfficialStdxChirTableDomain.TYPE)
                .let(::resolveType)
            val resultLocalValue = readResultLocal(expression, expressionId)
            val declaredResultType = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
                ?.let(::resolveType)
            val resultType = resultLocalValue?.type ?: declaredResultType
                ?: ChirResolvedTypeRef(ChirRefType(targetType, mutable = true))
            val reference = resultType.typeOrNull() as? ChirRefType
                ?: fail("ALLOCATE EXPRESSION#$expressionId result is not a reference type")
            if (reference.referencedType != targetType) {
                fail("ALLOCATE EXPRESSION#$expressionId target type disagrees with its result reference")
            }
            validateResultLocal(expression, expressionId, resultType)
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = "alloca",
                address = ChirConstantValue(
                    semanticId = ChirSemanticId("${semanticId.value}:alloca-count:${expressionId}"),
                    type = ChirResolvedTypeRef(ChirPrimitiveType.INT32),
                    constant = ChirConstant.Integer(java.math.BigInteger.ONE),
                ),
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importRawArrayAllocate(
            indexedExpression: OfficialStdxChirIndexedTable,
        ): ChirOtherExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.RawArrayAllocate, expressionId)
            val expression = indexedExpression.expressionBase()
            val sizeId = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).singleOrNull()
                ?: fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId must have one size operand")
            val size = resolveOperand(expressionId, 0, sizeId)
            val elementType = resolveType(
                indexedExpression.table.requiredReference("elementType", OfficialStdxChirTableDomain.TYPE),
            )
            val resultLocalValue = readResultLocal(expression, expressionId)
            val declaredResultType = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
                ?.let(::resolveType)
            val resultType = resultLocalValue?.type ?: declaredResultType
                ?: fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId has no result type")
            val allocatedType = when (val result = resultType.typeOrNull()) {
                is ChirRawArrayType -> result
                is ChirRefType -> result.referencedType.typeOrNull() as? ChirRawArrayType
                else -> null
            } ?: fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId result is not a raw array value")
            if (!ChirTypeRelations.areEquivalent(allocatedType.elementType, elementType)) {
                fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId element type disagrees with its result type")
            }
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)?.takeIf { it != 0u }
            if (declaredResultTypeId != null && !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), resultType)) {
                fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId resultTy disagrees with its result value")
            }
            if (!size.type.isInt64RawArraySize()) {
                fail("RAWARRAY_ALLOCATE EXPRESSION#$expressionId size is not Int64")
            }
            validateResultLocal(expression, expressionId, resultType)
            return ChirOtherExpression(
                semanticId = expressionId(expressionId),
                operation = ChirOtherOperation.RAW_ARRAY_ALLOCATE.canonicalName,
                operands = listOf(size),
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun ChirTypeRef.isInt64RawArraySize(): Boolean = typeOrNull() == ChirPrimitiveType.INT64

        private fun importRawArrayLiteralInit(
            indexedExpression: OfficialStdxChirIndexedTable,
        ): ChirOtherExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.RawArrayLiteralInit, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            val rawArrayId = operands.firstOrNull()
                ?: fail("RAW_ARRAY_LITERAL_INIT EXPRESSION#$expressionId has no destination array")
            val rawArray = resolveOperand(expressionId, 0, rawArrayId)
            val rawArrayType = when (val type = rawArray.type.typeOrNull()) {
                is ChirRawArrayType -> type
                is ChirRefType -> type.referencedType.typeOrNull() as? ChirRawArrayType
                else -> null
            } ?: fail("RAW_ARRAY_LITERAL_INIT EXPRESSION#$expressionId destination is not a raw array")
            val elements = operands.drop(1).mapIndexed { index, valueId -> resolveOperand(expressionId, index + 1, valueId) }
            elements.forEachIndexed { index, element ->
                if (!ChirTypeRelations.areEquivalent(rawArrayType.elementType, element.type)) {
                    fail("RAW_ARRAY_LITERAL_INIT EXPRESSION#$expressionId element $index has an incompatible type")
                }
            }
            val resultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            val resultType = resultTypeId?.let(::resolveType)
            if (resultType != null && resultType.typeOrNull() !in setOf(ChirPrimitiveType.UNIT, ChirPrimitiveType.VOID)) {
                fail("RAW_ARRAY_LITERAL_INIT EXPRESSION#$expressionId unexpectedly produces ${resultType.renderName}")
            }
            val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
            val resultLocalValue = validateResultLocal(expression, expressionId, unitType)
            return ChirOtherExpression(
                semanticId = expressionId(expressionId),
                operation = ChirOtherOperation.RAW_ARRAY_LITERAL_INIT.canonicalName,
                operands = listOf(rawArray) + elements,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importRawArrayInitByValue(
            indexedExpression: OfficialStdxChirIndexedTable,
        ): ChirOtherExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.RawArrayInitByValue, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                .mapIndexed { index, valueId -> resolveOperand(expressionId, index, valueId) }
            val rawArray = operands.firstOrNull()
                ?: fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId has no destination array")
            val rawArrayType = when (val type = rawArray.type.typeOrNull()) {
                is ChirRawArrayType -> type
                is ChirRefType -> type.referencedType.typeOrNull() as? ChirRawArrayType
                else -> null
            } ?: fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId destination is not a raw array")
            val size = operands.getOrNull(1)
                ?: fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId has no element count")
            val initialValue = operands.getOrNull(2)
                ?: fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId has no initialization value")
            if (operands.size != 3) {
                fail(
                    "RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId must have a destination, element count, and value; " +
                        "found ${operands.size} operands with types ${operands.map { it.type.renderName }}",
                )
            }
            if (!size.type.isInt64RawArraySize()) {
                fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId element count is not Int64")
            }
            if (!ChirTypeRelations.isAssignable(initialValue.type, rawArrayType.elementType)) {
                fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId value type is incompatible with its element type")
            }
            val resultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            val resultType = resultTypeId?.let(::resolveType)
            if (resultType != null && resultType.typeOrNull() !in setOf(ChirPrimitiveType.UNIT, ChirPrimitiveType.VOID)) {
                fail("RAW_ARRAY_INIT_BY_VALUE EXPRESSION#$expressionId unexpectedly produces ${resultType.renderName}")
            }
            val resultLocalValue = validateResultLocal(expression, expressionId, ChirResolvedTypeRef(ChirPrimitiveType.UNIT))
            return ChirOtherExpression(
                semanticId = expressionId(expressionId),
                operation = ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE.canonicalName,
                operands = operands,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importStore(indexedExpression: OfficialStdxChirIndexedTable): ChirExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Store, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 2) fail("STORE EXPRESSION#$expressionId must have value and destination operands")
            val storedValue = resolveOperand(expressionId, 0, operands[0])
            val address = resolveOperand(expressionId, 1, operands[1])
            val addressType = address.type.typeOrNull() as? ChirRefType
                ?: fail("STORE EXPRESSION#$expressionId destination is not a reference value")
            if (!ChirTypeRelations.isAssignable(storedValue.type, addressType.referencedType)) {
                fail(
                    "STORE EXPRESSION#$expressionId value type ${storedValue.type.renderName} differs from " +
                        "destination type ${addressType.referencedType.renderName}",
                )
            }
            val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
            val resultLocalValue = validateResultLocal(expression, expressionId, unitType)
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            if (declaredResultTypeId != null &&
                !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), unitType)
            ) {
                fail("STORE EXPRESSION#$expressionId resultTy is not Unit")
            }
            if (expressionId in codecGlobalInitializers) {
                if (semanticId != packageInitializer || address !is ChirGlobalValue || declaredResultTypeId != null || resultLocalValue != null) {
                    fail("invalid global initialization STORE EXPRESSION#$expressionId")
                }
                return ChirGlobalInitializeExpression(expressionId(expressionId), address.semanticId, storedValue)
            }
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = "store",
                address = address,
                value = storedValue,
                resultType = resultLocalValue?.type,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importStoreElementByName(indexedExpression: OfficialStdxChirIndexedTable): ChirExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.StoreElementByName, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 2) {
                fail("STORE_ELEMENT_BY_NAME EXPRESSION#$expressionId must have value and location operands")
            }
            val storedValue = resolveOperand(expressionId, 0, operands[0])
            val location = resolveOperand(expressionId, 1, operands[1])
            if (location.type.typeOrNull() !is ChirRefType) {
                fail("STORE_ELEMENT_BY_NAME EXPRESSION#$expressionId location is not a reference value")
            }
            val memberNames = indexedExpression.table.requiredStrings("fieldNames")
            if (memberNames.isEmpty() || memberNames.any(String::isBlank)) {
                fail("STORE_ELEMENT_BY_NAME EXPRESSION#$expressionId must have a non-empty member path")
            }
            val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
            val resultLocalValue = validateResultLocal(expression, expressionId, unitType)
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            if (declaredResultTypeId != null && !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), unitType)) {
                fail("STORE_ELEMENT_BY_NAME EXPRESSION#$expressionId resultTy is not Unit")
            }
            if (expressionId in codecInstanceInitializers) {
                val ownerId = ownerDefinitionId() ?: fail("instance initialization has no owner")
                if (constructedTypeId == null || operands[1] != constructorReceiverId || resultLocalValue != null || memberNames.size != 1) {
                    fail("invalid constructor instance initialization EXPRESSION#$expressionId")
                }
                val owner = definitionsById.getValue(ownerId).table.requiredTable("base")
                val field = owner.sequence("instanceMemberVars").mapNotNull {
                    (it as? OfficialStdxChirSemanticValue.Table)?.value
                }.singleOrNull { it.requiredScalarString("name") == memberNames.single() }
                    ?: fail("instance initializer has no uniquely declared field")
                val fieldType = resolveType(field.requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                if (!ChirTypeRelations.areEquivalent(fieldType, storedValue.type)) fail("instance initializer type mismatch")
                return ChirInstanceInitializeExpression(expressionId(expressionId),
                    ChirSemanticId(field.requiredScalarString("rawMangledName")), storedValue)
            }
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = ChirMemoryOperation.STORE_ELEMENT_BY_NAME.canonicalName,
                address = location,
                value = storedValue,
                resultType = unitType,
                memberNames = memberNames,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importGetElementRef(indexedExpression: OfficialStdxChirIndexedTable): ChirMemoryExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.GetElementRef, expressionId)
            val expression = indexedExpression.expressionBase()
            val baseId = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).singleOrNull()
                ?: fail("GET_ELEMENT_REF EXPRESSION#$expressionId must have one base operand")
            if (indexedExpression.table.requiredUnsignedLongs("path").isNotEmpty()) {
                fail("GET_ELEMENT_REF EXPRESSION#$expressionId has an indexed path not represented by repository CHIR")
            }
            val resultLocal = readResultLocal(expression, expressionId)
            val resultType = resultLocal?.type ?: expression.optionalReference(
                "resultTy",
                OfficialStdxChirTableDomain.TYPE,
            )?.takeIf { it != 0u }?.let(::resolveType)
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = ChirMemoryOperation.GET_ELEMENT_PTR.canonicalName,
                address = resolveOperand(expressionId, 0, baseId),
                resultType = resultType,
                resultLocalValue = resultLocal,
            )
        }

        private fun importGetElementByName(indexedExpression: OfficialStdxChirIndexedTable): ChirMemoryExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.GetElementByName, expressionId)
            val expression = indexedExpression.expressionBase()
            val baseId = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).singleOrNull()
                ?: fail("GET_ELEMENT_BY_NAME EXPRESSION#$expressionId must have one base operand")
            val names = indexedExpression.table.requiredStrings("fieldNames")
            if (names.isEmpty() || names.any(String::isBlank)) {
                fail("GET_ELEMENT_BY_NAME EXPRESSION#$expressionId must have a non-empty field path")
            }
            val resultLocal = readResultLocal(expression, expressionId)
            val resultType = resultLocal?.type ?: expression.optionalReference(
                "resultTy",
                OfficialStdxChirTableDomain.TYPE,
            )?.takeIf { it != 0u }?.let(::resolveType)
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = ChirMemoryOperation.GET_ELEMENT_BY_NAME.canonicalName,
                address = resolveOperand(expressionId, 0, baseId),
                resultType = resultType,
                memberNames = names,
                resultLocalValue = resultLocal,
            )
        }

        private fun importLoad(indexedExpression: OfficialStdxChirIndexedTable): ChirMemoryExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Load, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 1) fail("LOAD EXPRESSION#$expressionId must have one address operand")
            val address = resolveOperand(expressionId, 0, operands.single())
            val addressType = address.type.typeOrNull() as? ChirRefType
                ?: fail("LOAD EXPRESSION#$expressionId operand is not a reference value")
            val resultLocalValue = readResultLocal(expression, expressionId)
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            val resultType = resultLocalValue?.type ?: declaredResultTypeId?.let(::resolveType) ?: addressType.referencedType
            if (addressType.referencedType != resultType) {
                fail("LOAD EXPRESSION#$expressionId result type disagrees with its address")
            }
            if (declaredResultTypeId != null &&
                !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), resultType)
            ) {
                fail("LOAD EXPRESSION#$expressionId resultTy disagrees with its result LocalVar")
            }
            return ChirMemoryExpression(
                semanticId = expressionId(expressionId),
                operation = "load",
                address = address,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importConstant(indexedExpression: OfficialStdxChirIndexedTable): ChirConstantExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Constant, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 1) fail("CONSTANT EXPRESSION#$expressionId must have one literal operand")
            val resultLocal = readResultLocal(expression, expressionId)
                ?: fail("CONSTANT EXPRESSION#$expressionId has no result LocalVar")
            val literal = resolveOperand(expressionId, 0, operands.single()) as? ChirConstantValue
                ?: fail("CONSTANT EXPRESSION#$expressionId operand is not an importable literal")
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            val resultType = resultLocal?.type ?: declaredResultTypeId?.let(::resolveType) ?: literal.type
            if (!ChirTypeRelations.isOfficialChirTypeCompatible(resultType, literal.type)) {
                fail("CONSTANT EXPRESSION#$expressionId result type differs from its literal")
            }
            if (declaredResultTypeId != null &&
                !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), resultType)
            ) {
                fail("CONSTANT EXPRESSION#$expressionId resultTy disagrees with its result LocalVar")
            }
            return ChirConstantExpression(
                semanticId = expressionId(expressionId),
                value = literal,
                resultType = resultType,
                resultLocalValue = resultLocal,
            )
        }

        private fun importDebug(indexedExpression: OfficialStdxChirIndexedTable, blockPredecessors: List<UInt>): org.cangnova.cangjie.chir.core.expression.ChirOtherExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Debug, expressionId)
            val expression = indexedExpression.expressionBase()
            val operandIds = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            val sourceCodeIdentifier = indexedExpression.table.requiredScalarString("srcCodeName")
            val codecMetadata = OfficialStdxChirPackageEncoder.decodeDebugSourceName(sourceCodeIdentifier)
            if (codecMetadata == null && operandIds.size != 1) {
                fail("DEBUG EXPRESSION#$expressionId must reference one value")
            }
            val resultType = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
                ?.let(::resolveType)
            val resultLocalId = expression.optionalReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                ?.takeIf { it != 0u }
            val resultLocal = resultLocalId?.let { readResultLocal(expression, expressionId) }
            val accurateEnvironmentObjectType = codecMetadata?.accurateEnvironmentObjectTypeId
                ?.takeIf { it != 0u }
                ?.let(::resolveType)
            val operation = codecMetadata?.operation ?: sourceCodeIdentifier
            val operands = operandIds.mapIndexed { index, valueId -> resolveOperand(expressionId, index, valueId) }.let { values ->
                if (operation != "phi") values else {
                    if (values.isEmpty() || values.size != blockPredecessors.size) fail("PHI EXPRESSION#$expressionId operand count disagrees with Block.predecessors")
                    values.mapIndexed { index, value ->
                        val predecessor = valueId(blockPredecessors[index])
                        val existing = value.attributes.filterIsInstance<ChirStringAttribute>().filter { it.key == "pred" }
                        if (existing.size > 1 || existing.singleOrNull()?.value?.let { it != predecessor.value } == true) {
                            fail("PHI EXPRESSION#$expressionId operand $index has a conflicting predecessor")
                        }
                        if (existing.isNotEmpty()) value else value.withUseMetadata(
                            StdxCodecOperandUseMetadata(value.attributes + ChirStringAttribute("pred", predecessor.value), value.annotations, value.userIds, value.displayName, (value as? ChirLocalValue)?.associatedExpressionId, (value as? ChirLocalValue)?.isReturnValue, (value as? ChirConstantValue)?.constantKind),
                        )
                    }
                }
            }
            val debugMetadata = when {
                codecMetadata?.sourceCodeIdentifier != null -> ChirDebugMetadata(
                    sourceCodeIdentifier = codecMetadata.sourceCodeIdentifier,
                    accurateEnvironmentObjectType = accurateEnvironmentObjectType,
                )
                codecMetadata == null -> ChirDebugMetadata(sourceCodeIdentifier, accurateEnvironmentObjectType)
                else -> null
            }
            return org.cangnova.cangjie.chir.core.expression.ChirOtherExpression(
                semanticId = expressionId(expressionId),
                operation = operation,
                operands = operands,
                resultType = resultType,
                resultLocalValue = resultLocal,
                debugMetadata = debugMetadata,
            )
        }

        private fun importApply(indexedExpression: OfficialStdxChirIndexedTable): ChirCallExpression =
            importCallExpression(
                indexedExpression = indexedExpression,
                expectedKind = CHIRExprKind.Apply,
                isSuperCall = indexedExpression.table.requiredScalarBoolean("isSuperCall"),
                virtualMethodContext = null,
            )

        private fun importInvoke(indexedExpression: OfficialStdxChirIndexedTable): ChirCallExpression {
            val expressionId = indexedExpression.id
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            val methodId = operands.firstOrNull()
                ?: fail("INVOKE EXPRESSION#$expressionId has no method operand")
            val method = valuesById[methodId]?.takeIf { it.table.schemaType == "Function" }
                ?: fail("INVOKE EXPRESSION#$expressionId method VALUE#$methodId is not a Function")
            val originalFunctionType = resolveType(
                method.table.valueBase().requiredReference("type", OfficialStdxChirTableDomain.TYPE),
            ).requireFunctionType("virtual method VALUE#$methodId")
            val genericTypeParameters = method.table.requiredReferences(
                "genericTypeParams",
                OfficialStdxChirTableDomain.TYPE,
            ).mapIndexed { index, typeId ->
                val parameterType = resolveType(typeId)
                if (parameterType.typeOrNull() !is ChirGenericType) {
                    fail("INVOKE EXPRESSION#$expressionId virtual generic parameter #$index is not a generic type")
                }
                parameterType
            }
            val sourceCodeIdentifier = method.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier")
            if (sourceCodeIdentifier.isBlank()) {
                fail("INVOKE EXPRESSION#$expressionId virtual method context has no source identifier")
            }
            return importCallExpression(
                indexedExpression = indexedExpression,
                expectedKind = CHIRExprKind.Invoke,
                isSuperCall = false,
                virtualMethodContext = ChirVirtualMethodContext(
                    sourceCodeIdentifier = sourceCodeIdentifier,
                    originalFunctionType = originalFunctionType,
                    genericTypeParameters = genericTypeParameters,
                ),
            )
        }

        private fun importCallExpression(
            indexedExpression: OfficialStdxChirIndexedTable,
            expectedKind: UByte,
            isSuperCall: Boolean,
            virtualMethodContext: ChirVirtualMethodContext?,
        ): ChirCallExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, expectedKind, expressionId)
            val funcCall = indexedExpression.table.findNestedTable("FuncCall")
                ?: fail("${indexedExpression.table.schemaType} EXPRESSION#$expressionId has no FuncCall base")
            val instantiatedTypeArguments = funcCall
                .requiredReferences("instantiatedTypeArgs", OfficialStdxChirTableDomain.TYPE)
                .map(::resolveType)
            val thisType = funcCall.optionalReference("objType", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
                ?.let(::resolveType)

            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            val callTargetIndex = if (virtualMethodContext == null) 0 else 1
            val calleeValueId = operands.getOrNull(callTargetIndex)
                ?: fail("APPLY EXPRESSION#$expressionId has no callee operand")
            val encodedCallTarget = resolveOperand(expressionId, callTargetIndex, calleeValueId)
            val functionType = virtualMethodContext?.originalFunctionType
                ?: encodedCallTarget.type.requireFunctionType(
                    "callee of ${indexedExpression.table.schemaType.uppercase()} EXPRESSION#$expressionId",
                )
            val dispatchReceiver = encodedCallTarget.takeIf { virtualMethodContext != null }
            val callee = if (virtualMethodContext == null) {
                encodedCallTarget
            } else {
                ChirImportedFunctionValue(
                    semanticId = ChirSemanticId(
                        "${semanticIds.idOf(OfficialStdxChirTableDomain.EXPRESSION, expressionId).value}:virtual-target",
                    ),
                    type = ChirResolvedTypeRef(functionType),
                    name = virtualMethodContext.sourceCodeIdentifier,
                )
            }
            val arguments = operands.drop(callTargetIndex + 1).mapIndexed { index, valueId ->
                resolveOperand(expressionId, callTargetIndex + 1 + index, valueId)
            }
            val argumentParameterTypes = if (virtualMethodContext == null) {
                buildList {
                    functionType.receiverType?.let(::add)
                    addAll(functionType.parameterTypes)
                }
            } else {
                functionType.parameterTypes.drop(1)
            }
            if (virtualMethodContext != null && functionType.parameterTypes.isEmpty()) {
                fail("INVOKE EXPRESSION#$expressionId original function type has no receiver parameter")
            }
            val fixedParameterCount = argumentParameterTypes.size
            if (arguments.size < fixedParameterCount || (!functionType.hasVarArg && arguments.size != fixedParameterCount)) {
                val arityDescription = if (functionType.hasVarArg) {
                    "at least $fixedParameterCount"
                } else {
                    fixedParameterCount.toString()
                }
                fail("APPLY EXPRESSION#$expressionId has ${arguments.size} arguments for a callee requiring $arityDescription")
            }

            val typeSubstitutions = linkedMapOf<String, ChirTypeRef>()
            if (virtualMethodContext == null) {
                bindExplicitFunctionTypeArguments(calleeValueId, instantiatedTypeArguments, typeSubstitutions, expressionId)
                bindOwnerTypeArguments(calleeValueId, thisType, typeSubstitutions, expressionId)
            } else {
                val receiverParameterType = functionType.parameterTypes.first()
                val receiver = checkNotNull(dispatchReceiver)
                if (!ChirTypeRelations.constrain(receiverParameterType, receiver.type, typeSubstitutions)) {
                    fail(
                        "INVOKE EXPRESSION#$expressionId receiver has type ${receiver.type.renderName}, " +
                            "but its original method expects ${receiverParameterType.renderName}",
                    )
                }
                if (virtualMethodContext.genericTypeParameters.size != instantiatedTypeArguments.size) {
                    fail(
                        "INVOKE EXPRESSION#$expressionId has ${instantiatedTypeArguments.size} instantiated type arguments " +
                            "for a virtual method declaring ${virtualMethodContext.genericTypeParameters.size} generic parameters",
                    )
                }
                virtualMethodContext.genericTypeParameters.zip(instantiatedTypeArguments).forEachIndexed { index, (parameter, argument) ->
                    val genericType = parameter.typeOrNull() as? ChirGenericType
                        ?: fail("INVOKE EXPRESSION#$expressionId generic parameter #$index is not a generic type")
                    if (!ChirTypeRelations.constrain(ChirResolvedTypeRef(genericType), argument, typeSubstitutions)) {
                        fail("INVOKE EXPRESSION#$expressionId generic argument #$index conflicts with another binding")
                    }
                }
            }
            arguments.take(fixedParameterCount).forEachIndexed { index, argument ->
                if (!ChirTypeRelations.constrain(argumentParameterTypes[index], argument.type, typeSubstitutions)) {
                    fail(
                        "${indexedExpression.table.schemaType.uppercase()} EXPRESSION#$expressionId argument $index has type ${argument.type.renderName}, " +
                            "but its callee expects ${argumentParameterTypes[index].renderName}",
                    )
                }
            }

            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            val declaredResultType = declaredResultTypeId?.let(::resolveType)
            val resultLocalValue = readResultLocal(expression, expressionId)
            val resultLocalType = resultLocalValue?.type
            if (declaredResultType != null && resultLocalType != null &&
                !ChirTypeRelations.areEquivalent(declaredResultType, resultLocalType)
            ) {
                fail("APPLY EXPRESSION#$expressionId resultTy disagrees with its result LocalVar")
            }
            val actualResultType = declaredResultType ?: resultLocalType ?: functionType.returnType
            if (!ChirTypeRelations.constrain(functionType.returnType, actualResultType, typeSubstitutions)) {
                fail("APPLY EXPRESSION#$expressionId result type disagrees with its callee return type")
            }
            val instantiatedFunctionType = ChirTypeRelations.substitute(
                ChirResolvedTypeRef(functionType),
                typeSubstitutions,
            ).typeOrNull() as? ChirFunctionType
                ?: fail("${indexedExpression.table.schemaType.uppercase()} EXPRESSION#$expressionId did not produce a function type after substitution")
            val instantiatedArgumentParameterTypes = if (virtualMethodContext == null) {
                buildList {
                    instantiatedFunctionType.receiverType?.let(::add)
                    addAll(instantiatedFunctionType.parameterTypes)
                }
            } else {
                instantiatedFunctionType.parameterTypes.drop(1)
            }
            arguments.take(fixedParameterCount).forEachIndexed { index, argument ->
                if (!ChirTypeRelations.areEquivalent(instantiatedArgumentParameterTypes[index], argument.type)) {
                    fail("${indexedExpression.table.schemaType.uppercase()} EXPRESSION#$expressionId argument $index disagrees with the instantiated callee parameter")
                }
            }
            if (!ChirTypeRelations.areEquivalent(instantiatedFunctionType.returnType, actualResultType)) {
                fail("${indexedExpression.table.schemaType.uppercase()} EXPRESSION#$expressionId result disagrees with the instantiated callee return type")
            }
            return ChirCallExpression(
                semanticId = expressionId(expressionId),
                callee = callee,
                arguments = arguments,
                resultType = actualResultType ?: instantiatedFunctionType.returnType,
                isSuperCall = isSuperCall,
                instantiatedTypeArguments = instantiatedTypeArguments,
                thisType = thisType,
                virtualMethodContext = virtualMethodContext,
                dispatchReceiver = dispatchReceiver,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun bindExplicitFunctionTypeArguments(
            calleeValueId: UInt,
            instantiatedTypeArguments: List<ChirTypeRef>,
            substitutions: MutableMap<String, ChirTypeRef>,
            expressionId: UInt,
        ) {
            if (instantiatedTypeArguments.isEmpty()) return
            val callee = valuesById[calleeValueId]
                ?: fail("APPLY EXPRESSION#$expressionId references missing callee VALUE#$calleeValueId")
            val genericParameterIds = when (callee.table.schemaType) {
                "Function" -> callee.table.requiredReferences(
                    "genericTypeParams",
                    OfficialStdxChirTableDomain.TYPE,
                )

                else -> fail(
                    "APPLY EXPRESSION#$expressionId has instantiated type arguments but its callee " +
                        "VALUE#$calleeValueId (${callee.table.schemaType}) has no generic declaration metadata",
                )
            }
            if (genericParameterIds.size != instantiatedTypeArguments.size) {
                fail(
                    "APPLY EXPRESSION#$expressionId has ${instantiatedTypeArguments.size} instantiated type arguments " +
                        "for a callee declaring ${genericParameterIds.size} generic parameters",
                )
            }
            genericParameterIds.zip(instantiatedTypeArguments).forEachIndexed { index, (parameterTypeId, argumentType) ->
                val genericType = resolveType(parameterTypeId).typeOrNull() as? ChirGenericType
                    ?: fail("APPLY EXPRESSION#$expressionId generic parameter #$index is not a generic type")
                if (!ChirTypeRelations.constrain(
                        ChirResolvedTypeRef(genericType),
                        argumentType,
                        substitutions,
                    )
                ) {
                    fail("APPLY EXPRESSION#$expressionId generic argument #$index conflicts with another binding")
                }
            }
        }

        private fun bindOwnerTypeArguments(
            calleeValueId: UInt,
            thisType: ChirTypeRef?,
            substitutions: MutableMap<String, ChirTypeRef>,
            expressionId: UInt,
        ) {
            if (thisType == null) return
            val callee = valuesById[calleeValueId]
                ?: fail("APPLY EXPRESSION#$expressionId references missing callee VALUE#$calleeValueId")
            val ownerDefinitionId = callee.table.requiredGlobalValue().optionalReference(
                "declaredParent",
                OfficialStdxChirTableDomain.DEFINITION,
            )?.takeIf { it != 0u } ?: return
            val ownerDefinition = definitionsById[ownerDefinitionId]
                ?: fail("APPLY EXPRESSION#$expressionId references missing owner DEFINITION#$ownerDefinitionId")
            if (ownerDefinition.table.schemaType !in setOf("ClassDef", "EnumDef", "StructDef", "ExtendDef")) return
            val customDefinition = ownerDefinition.table.requiredTable("base")
            val ownerTypeId = customDefinition.optionalReference("type", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u } ?: return
            val ownerType = resolveType(ownerTypeId)
            val receiverType = (thisType.typeOrNull() as? ChirRefType)?.referencedType ?: thisType
            if (!ChirTypeRelations.constrain(ownerType, receiverType, substitutions)) {
                fail("APPLY EXPRESSION#$expressionId thisType disagrees with callee owner type ${ownerType.renderName}")
            }
        }

        private fun importUnary(indexedExpression: OfficialStdxChirIndexedTable): ChirUnaryExpression {
            val expressionId = indexedExpression.id
            val expression = indexedExpression.expressionBase()
            val kind = expression.requiredScalarInt("kind").toUByte()
            val operandIds = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operandIds.size != 1) fail("unary EXPRESSION#$expressionId must have one operand")
            val operand = resolveOperand(expressionId, 0, operandIds.single())
            val operandType = operand.type.typeOrNull()
            val resultTypeId = expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE)
            val resultType = resolveType(resultTypeId)
            val operator = when (kind) {
                CHIRExprKind.Neg -> if (operandType in FLOAT_TYPES) ChirUnaryOperator.FLOAT_NEG else ChirUnaryOperator.INT_NEG
                CHIRExprKind.Not -> if (operandType == ChirPrimitiveType.BOOL) ChirUnaryOperator.LOGICAL_NOT else ChirUnaryOperator.BIT_NOT
                CHIRExprKind.BitNot -> ChirUnaryOperator.BIT_NOT
                else -> fail("official unary expression kind $kind at EXPRESSION#$expressionId has no repository CHIR mapping")
            }
            val overflowStrategy = importOverflowStrategy(
                indexedExpression.table.requiredScalarInt("overflowStrategy").toUByte(),
                "unary EXPRESSION#$expressionId",
            )
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            val operatorName = codecExpressionOperators[expressionId] ?: operator.canonicalName
            if (ChirUnaryOperator.parse(operatorName) != operator) fail("unary EXPRESSION#$expressionId operator metadata disagrees with its Stdx kind")
            return ChirUnaryExpression(
                semanticId = expressionId(expressionId),
                operator = operatorName,
                operand = operand,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
                overflowStrategy = overflowStrategy,
            )
        }

        private fun importBinary(indexedExpression: OfficialStdxChirIndexedTable): ChirBinaryExpression {
            val expressionId = indexedExpression.id
            val expression = indexedExpression.expressionBase()
            val kind = expression.requiredScalarInt("kind").toUByte()
            val operandIds = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operandIds.size != 2) fail("binary EXPRESSION#$expressionId must have two operands")
            val left = resolveOperand(expressionId, 0, operandIds[0])
            val right = resolveOperand(expressionId, 1, operandIds[1])
            val operandType = left.type.typeOrNull()
            if (kind == CHIRExprKind.Exp) {
                val leftType = left.type.typeOrNull()
                val rightType = right.type.typeOrNull()
                val validOperands = when (leftType) {
                    ChirPrimitiveType.INT64 -> rightType == ChirPrimitiveType.UINT64
                    ChirPrimitiveType.FLOAT64 -> rightType == ChirPrimitiveType.INT64 || rightType == ChirPrimitiveType.FLOAT64
                    else -> false
                }
                if (!validOperands) {
                    fail(
                        "EXP EXPRESSION#$expressionId has unsupported operands " +
                            "${left.type.renderName} ** ${right.type.renderName}",
                    )
                }
            } else if (kind == CHIRExprKind.LShift || kind == CHIRExprKind.RShift) {
                val rightType = right.type.typeOrNull()
                if (operandType !in INTEGER_TYPES || rightType != ChirPrimitiveType.INT64) {
                    fail(
                        "shift EXPRESSION#$expressionId requires an integer left operand and an Int64 shift count; " +
                            "found ${left.type.renderName} and ${right.type.renderName}",
                    )
                }
            } else if (!ChirTypeRelations.areEquivalent(left.type, right.type)) {
                fail(
                    "binary kind $kind EXPRESSION#$expressionId operands VALUE#${operandIds[0]} (${left.type.renderName}) and " +
                        "VALUE#${operandIds[1]} (${right.type.renderName}) have different types",
                )
            }
            val resultTypeId = expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE)
            val resultType = resolveType(resultTypeId)
            if (kind == CHIRExprKind.Exp && !ChirTypeRelations.areEquivalent(left.type, resultType)) {
                fail(
                    "EXP EXPRESSION#$expressionId result type ${resultType.renderName} does not match " +
                        "base type ${left.type.renderName}",
                )
            }
            val unsigned = operandType in UNSIGNED_INTEGER_TYPES
            val operator = when (kind) {
                CHIRExprKind.Add -> ChirBinaryOperator.ADD
                CHIRExprKind.Sub -> ChirBinaryOperator.SUB
                CHIRExprKind.Mul -> ChirBinaryOperator.MUL
                CHIRExprKind.Exp -> ChirBinaryOperator.POWER
                CHIRExprKind.Div -> if (unsigned) ChirBinaryOperator.UNSIGNED_DIV else ChirBinaryOperator.SIGNED_DIV
                CHIRExprKind.Mod -> if (unsigned) ChirBinaryOperator.UNSIGNED_REM else ChirBinaryOperator.SIGNED_REM
                CHIRExprKind.LShift -> ChirBinaryOperator.SHIFT_LEFT
                CHIRExprKind.RShift -> if (unsigned) ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT else ChirBinaryOperator.SIGNED_SHIFT_RIGHT
                CHIRExprKind.BitAnd,
                CHIRExprKind.And,
                -> ChirBinaryOperator.BIT_AND
                CHIRExprKind.BitOr,
                CHIRExprKind.Or,
                -> ChirBinaryOperator.BIT_OR
                CHIRExprKind.BitXor -> ChirBinaryOperator.BIT_XOR
                CHIRExprKind.LT -> when {
                    operandType in FLOAT_TYPES -> ChirBinaryOperator.FLOAT_LESS
                    unsigned -> ChirBinaryOperator.UNSIGNED_LESS
                    else -> ChirBinaryOperator.SIGNED_LESS
                }
                CHIRExprKind.LE -> when {
                    operandType in FLOAT_TYPES -> ChirBinaryOperator.FLOAT_LESS_OR_EQUAL
                    unsigned -> ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL
                    else -> ChirBinaryOperator.SIGNED_LESS_OR_EQUAL
                }
                CHIRExprKind.GT -> when {
                    operandType in FLOAT_TYPES -> ChirBinaryOperator.FLOAT_GREATER
                    unsigned -> ChirBinaryOperator.UNSIGNED_GREATER
                    else -> ChirBinaryOperator.SIGNED_GREATER
                }
                CHIRExprKind.GE -> when {
                    operandType in FLOAT_TYPES -> ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL
                    unsigned -> ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL
                    else -> ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL
                }
                CHIRExprKind.Equal -> if (operandType in FLOAT_TYPES) ChirBinaryOperator.FLOAT_EQUAL else ChirBinaryOperator.EQUAL
                CHIRExprKind.NotEqual -> if (operandType in FLOAT_TYPES) ChirBinaryOperator.FLOAT_NOT_EQUAL else ChirBinaryOperator.NOT_EQUAL
                else -> fail("official binary expression kind $kind at EXPRESSION#$expressionId has no repository CHIR mapping")
            }
            val operatorName = codecExpressionOperators[expressionId] ?: operator.canonicalName
            if (ChirBinaryOperator.parse(operatorName) != operator) fail("binary EXPRESSION#$expressionId operator metadata disagrees with its Stdx kind")
            val overflowStrategy = importOverflowStrategy(
                indexedExpression.table.requiredScalarInt("overflowStrategy").toUByte(),
                "binary EXPRESSION#$expressionId",
            )
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            return ChirBinaryExpression(
                semanticId = expressionId(expressionId),
                operator = operatorName,
                left = left,
                right = right,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
                overflowStrategy = overflowStrategy,
            )
        }

        private fun importOverflowStrategy(strategy: UByte, expressionLabel: String): ChirOverflowStrategy = when (strategy) {
            OverflowStrategy.NA -> ChirOverflowStrategy.NOT_APPLICABLE
            OverflowStrategy.WRAPPING -> ChirOverflowStrategy.WRAPPING
            OverflowStrategy.THROWING -> ChirOverflowStrategy.THROWING
            OverflowStrategy.SATURATING -> ChirOverflowStrategy.SATURATING
            else -> fail("$expressionLabel has invalid overflow strategy $strategy")
        }

        private fun importTuple(indexedExpression: OfficialStdxChirIndexedTable): ChirTupleExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Tuple, expressionId)
            val expression = indexedExpression.expressionBase()
            val elements = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                .mapIndexed { index, valueId -> resolveOperand(expressionId, index, valueId) }
            val resultTypeId = expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE)
            val resultType = resolveType(resultTypeId)
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            return ChirTupleExpression(
                semanticId = expressionId(expressionId),
                elements = elements,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importField(indexedExpression: OfficialStdxChirIndexedTable): ChirFieldExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Field, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 1) fail("FIELD EXPRESSION#$expressionId must have one base value")
            val path = indexedExpression.table.requiredUnsignedLongs("path")
            if (path.isEmpty()) fail("FIELD EXPRESSION#$expressionId must have a non-empty field path")
            val resultType = resolveType(expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE))
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            return ChirFieldExpression(
                semanticId = expressionId(expressionId),
                base = resolveOperand(expressionId, 0, operands.single()),
                path = path,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importFieldByName(indexedExpression: OfficialStdxChirIndexedTable): ChirFieldExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.FieldByName, expressionId)
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            if (operands.size != 1) fail("FIELD_BY_NAME EXPRESSION#$expressionId must have one base value")
            val memberNames = indexedExpression.table.requiredStrings("fieldNames")
            if (memberNames.isEmpty() || memberNames.any(String::isBlank)) {
                fail("FIELD_BY_NAME EXPRESSION#$expressionId must have a non-empty member path")
            }

            val baseValueId = operands.single()
            val base = resolveOperand(expressionId, 0, baseValueId)
            val path = resolveFieldPathByName(baseValueId, memberNames, expressionId)
            val resultType = resolveType(expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE))
            val projected = ChirTypeRelations.projectFieldType(base.type, path)
                ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId has no aggregate projection for $memberNames")
            if (!ChirTypeRelations.areEquivalent(projected.resultType, resultType)) {
                fail(
                    "FIELD_BY_NAME EXPRESSION#$expressionId resolves to ${projected.resultType.renderName}, " +
                        "but its result type is ${resultType.renderName}",
                )
            }
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            return ChirFieldExpression(
                semanticId = expressionId(expressionId),
                base = base,
                path = path,
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importTypeCast(indexedExpression: OfficialStdxChirIndexedTable): ChirOtherExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.NumericCast, expressionId)
            val overflowStrategy = indexedExpression.table.requiredScalarInt("overflowStrategy").toUByte()
            val operation = when (overflowStrategy) {
                OverflowStrategy.NA -> ChirOtherOperation.CANGJIE_TYPE_CAST_NA
                OverflowStrategy.WRAPPING -> ChirOtherOperation.CANGJIE_TYPE_CAST_WRAPPING
                OverflowStrategy.THROWING -> ChirOtherOperation.CANGJIE_TYPE_CAST_THROWING
                OverflowStrategy.SATURATING -> ChirOtherOperation.CANGJIE_TYPE_CAST_SATURATING
                else -> fail("TYPECAST EXPRESSION#$expressionId has invalid overflow strategy $overflowStrategy")
            }
            val expression = indexedExpression.expressionBase()
            val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
            val operand = operands.singleOrNull()
                ?: fail("TYPECAST EXPRESSION#$expressionId must have one source operand")
            val resultType = resolveType(
                expression.requiredReference("resultTy", OfficialStdxChirTableDomain.TYPE),
            )
            val resultLocalValue = validateResultLocal(expression, expressionId, resultType)
            return ChirOtherExpression(
                semanticId = expressionId(expressionId),
                operation = operation.canonicalName,
                operands = listOf(resolveOperand(expressionId, 0, operand)),
                resultType = resultType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun resolveFieldPathByName(
            baseValueId: UInt,
            memberNames: List<String>,
            expressionId: UInt,
        ): List<ULong> {
            var currentTypeId = valuesById[baseValueId]
                ?.table
                ?.valueBase()
                ?.requiredReference("type", OfficialStdxChirTableDomain.TYPE)
                ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId base VALUE#$baseValueId has no type")

            return memberNames.mapIndexed { segmentIndex, memberName ->
                val indexedType = typesById[currentTypeId]
                    ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId references missing TYPE#$currentTypeId")
                val typeBase = indexedType.table.findNestedTable("Type")
                    ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId TYPE#$currentTypeId has no Type table")
                val typeKind = typeBase.requiredScalarInt("kind").toUByte()
                if (typeKind != CHIRTypeKind.CLASS && typeKind != CHIRTypeKind.STRUCT) {
                    fail(
                        "FIELD_BY_NAME EXPRESSION#$expressionId path segment $segmentIndex '$memberName' " +
                            "cannot select a member from TYPE#$currentTypeId kind $typeKind",
                    )
                }
                val customType = indexedType.table.findNestedTable("CustomType")
                    ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId TYPE#$currentTypeId has no CustomType table")
                val definitionId = customType.requiredReference(
                    "customTypeDef",
                    OfficialStdxChirTableDomain.DEFINITION,
                )
                val definition = definitionsById[definitionId]
                    ?: fail("FIELD_BY_NAME EXPRESSION#$expressionId references missing DEFINITION#$definitionId")
                val customDefinition = definition.table.requiredTable("base")
                val memberVariables = customDefinition.sequence("instanceMemberVars")
                val matchingMembers = memberVariables.mapIndexedNotNull { index, memberValue ->
                    val member = (memberValue as? OfficialStdxChirSemanticValue.Table)?.value
                        ?: fail(
                            "FIELD_BY_NAME EXPRESSION#$expressionId DEFINITION#$definitionId " +
                                "instanceMemberVars[$index] is not a MemberVarInfo",
                        )
                    if (member.requiredScalarString("name") == memberName) index to member else null
                }
                val (fieldIndex, member) = matchingMembers.singleOrNull()
                    ?: fail(
                        "FIELD_BY_NAME EXPRESSION#$expressionId resolves '$memberName' to " +
                            "${matchingMembers.size} fields in DEFINITION#$definitionId",
                    )
                currentTypeId = member.requiredReference("type", OfficialStdxChirTableDomain.TYPE)
                fieldIndex.toULong()
            }
        }

        private fun readResultLocal(
            expression: OfficialStdxChirSemanticTable,
            officialExpressionId: UInt,
        ): ChirLocalValue? {
            val resultLocalId = expression.optionalReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                ?.takeIf { it != 0u } ?: return null
            val resultLocal = valuesById[resultLocalId]?.takeIf { it.table.schemaType == "LocalVar" }
                ?: fail("EXPRESSION#$officialExpressionId has a non-LocalVar result")
            val valueBase = resultLocal.table.valueBase()
            val localType = valueBase
                .requiredReference("type", OfficialStdxChirTableDomain.TYPE)
                .let(::resolveType)
            val associatedExpressionId = resultLocal.table.optionalReference(
                "associatedExpr",
                OfficialStdxChirTableDomain.EXPRESSION,
            )
            if (associatedExpressionId != null && associatedExpressionId != 0u && associatedExpressionId != officialExpressionId) {
                fail("EXPRESSION#$officialExpressionId is not the associated expression of VALUE#$resultLocalId")
            }
            val restored = ChirLocalValue(
                semanticId = valueId(resultLocalId),
                type = localType,
                name = resultLocal.table.requiredScalarString("srcCodeIdentifier"),
                associatedExpressionId = associatedExpressionId
                    ?.takeIf { it != 0u }
                    ?.let(::expressionId),
                isReturnValue = resultLocal.table.requiredScalarBoolean("isRetVal"),
            )
            return codecResultLocalMetadata[officialExpressionId]?.let { restored.withUseMetadata(it) as? ChirLocalValue } ?: restored
        }

        private fun validateResultLocal(
            expression: OfficialStdxChirSemanticTable,
            officialExpressionId: UInt,
            resultType: ChirTypeRef,
        ): ChirLocalValue? {
            val resultLocal = readResultLocal(expression, officialExpressionId) ?: return null
            if (!ChirTypeRelations.areEquivalent(resultLocal.type, resultType)) {
                fail("EXPRESSION#$officialExpressionId result LocalVar disagrees with resultTy")
            }
            return resultLocal
        }

        private fun importIntrinsic(indexedExpression: OfficialStdxChirIndexedTable): ChirExpression {
            val expressionId = indexedExpression.id
            verifyExpressionKind(indexedExpression, CHIRExprKind.Intrinsic, expressionId)
            val intrinsicKind = indexedExpression.table.requiredScalarInt("intrinsicKind").toUShort()
            if (intrinsicKind != IntrinsicKind.PREINITIALIZE) {
                if (intrinsicKind > IntrinsicKind.EXCLUSIVE_SCOPE) {
                    fail("unknown official intrinsic kind $intrinsicKind at EXPRESSION#$expressionId")
                }
                val chirIntrinsicKind = ChirIntrinsicKind(intrinsicKind)
                val expression = indexedExpression.expressionBase()
                val operands = expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE)
                    .mapIndexed { index, valueId -> resolveOperand(expressionId, index, valueId) }
                val funcCall = indexedExpression.table.findNestedTable("FuncCall")
                    ?: fail("INTRINSIC EXPRESSION#$expressionId has no FuncCall base")
                val typeArguments = funcCall.requiredReferences(
                    "instantiatedTypeArgs",
                    OfficialStdxChirTableDomain.TYPE,
                ).map(::resolveType)
                val declaredResultType = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                    ?.takeIf { it != 0u }
                    ?.let(::resolveType)
                val resultLocalId = expression.optionalReference("resultLocalVar", OfficialStdxChirTableDomain.VALUE)
                    ?.takeIf { it != 0u }
                val resultLocalValue = resultLocalId?.let { readResultLocal(expression, expressionId) }
                if (declaredResultType != null && resultLocalValue != null &&
                    !ChirTypeRelations.areEquivalent(declaredResultType, resultLocalValue.type)
                ) {
                    fail("INTRINSIC EXPRESSION#$expressionId resultTy disagrees with its result LocalVar")
                }
                return ChirOtherExpression(
                    semanticId = expressionId(expressionId),
                    operation = chirIntrinsicKind.canonicalName,
                    operands = operands,
                    resultType = declaredResultType ?: resultLocalValue?.type,
                    resultLocalValue = resultLocalValue,
                    intrinsicKind = chirIntrinsicKind,
                    intrinsicTypeArguments = typeArguments,
                )
            }
            val funcCall = indexedExpression.table.findNestedTable("FuncCall")
                ?: fail("PREINITIALIZE EXPRESSION#$expressionId has no FuncCall base")
            if (funcCall.requiredReferences("instantiatedTypeArgs", OfficialStdxChirTableDomain.TYPE).isNotEmpty()) {
                fail("PREINITIALIZE EXPRESSION#$expressionId has instantiated type arguments")
            }

            val expression = indexedExpression.expressionBase()
            if (expression.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).isNotEmpty()) {
                fail("PREINITIALIZE EXPRESSION#$expressionId has unexpected operands")
            }
            val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
            val declaredResultTypeId = expression.optionalReference("resultTy", OfficialStdxChirTableDomain.TYPE)
                ?.takeIf { it != 0u }
            if (declaredResultTypeId != null &&
                !ChirTypeRelations.areEquivalent(resolveType(declaredResultTypeId), unitType)
            ) {
                fail("PREINITIALIZE EXPRESSION#$expressionId resultTy is not Unit")
            }
            val resultLocalValue = validateResultLocal(expression, expressionId, unitType)

            val runtimeFunctionId = ChirSemanticId("runtime:cj:preinitialize-package")
            val pointerType = ChirResolvedTypeRef(ChirCPointerType(ChirResolvedTypeRef(ChirPrimitiveType.INT8)))
            val runtimeFunctionType = ChirFunctionType(
                parameterTypes = listOf(pointerType),
                returnType = unitType,
            )
            val runtimeFunctionName = "CJ_MRT_PreInitializePackage"
            importedFunctions.getOrPut(runtimeFunctionId) {
                DefaultChirFunctionDeclaration(
                    semanticId = runtimeFunctionId,
                    name = runtimeFunctionName,
                    returnType = unitType,
                    parameters = listOf(
                        DefaultChirVariableDeclaration(
                            semanticId = ChirSemanticId("${runtimeFunctionId.value}:context"),
                            name = "context",
                            type = pointerType,
                            mutable = false,
                        ),
                    ),
                    blocks = emptyList(),
                    entryBlockId = null,
                    hasBody = false,
                    isImported = true,
                )
            }
            val callee = ChirImportedFunctionValue(
                semanticId = runtimeFunctionId,
                type = ChirResolvedTypeRef(runtimeFunctionType),
                name = runtimeFunctionName,
            )
            return ChirCallExpression(
                semanticId = expressionId(expressionId),
                callee = callee,
                arguments = listOf(
                    ChirConstantValue(
                        semanticId = ChirSemanticId("${expressionId(expressionId).value}:context"),
                        type = pointerType,
                        constant = ChirConstant.Null,
                    ),
                ),
                resultType = unitType,
                resultLocalValue = resultLocalValue,
            )
        }

        private fun importReturn(
            expressionId: UInt,
            blockId: UInt,
            expressions: MutableList<org.cangnova.cangjie.chir.core.expression.ChirExpression>,
        ): ChirReturnTerminator {
            val base = expressionsById[expressionId]?.expressionBase()
                ?: fail("EXIT EXPRESSION#$expressionId has no expression base")
            if (base.requiredReferences("operands", OfficialStdxChirTableDomain.VALUE).isNotEmpty()) {
                fail("EXIT EXPRESSION#$expressionId has unexpected operands")
            }
            if (returnSlotId == 0u) {
                if (functionType.returnType.typeOrNull() != ChirPrimitiveType.UNIT) {
                    fail("non-Unit function ${semanticId.value} has no official return value slot")
                }
                return ChirReturnTerminator(expressionId(expressionId))
            }
            val returnSlot = resolveValue(returnSlotId)
            val returnedValue = codecFunctionReturnMetadata[function.id]?.let { returnSlot.withUseMetadata(it) } ?: returnSlot
            // An already constructed reference is a direct return value, not an address slot.
            if (ChirTypeRelations.areEquivalent(returnedValue.type, functionType.returnType)) {
                return ChirReturnTerminator(expressionId(expressionId), returnedValue)
            }
            return when (val slotType = returnSlot.type.typeOrNull()) {
                is ChirRefType -> {
                    if (!ChirTypeRelations.areEquivalent(slotType.referencedType, functionType.returnType)) {
                        fail("function ${semanticId.value} return slot has an incompatible referenced type")
                    }
                    val loadId = ChirSemanticId("${semanticId.value}:return-load:${blockId}")
                    val loadResult = ChirLocalValue(
                        semanticId = semanticIds.syntheticId(
                            OfficialStdxChirTableDomain.VALUE,
                            "return-load:" + blockId,
                        ),
                        type = functionType.returnType,
                        name = "%official_return_value",
                        associatedExpressionId = loadId,
                    )
                    expressions += ChirMemoryExpression(
                        semanticId = loadId,
                        operation = "load",
                        address = returnSlot,
                        resultType = functionType.returnType,
                        resultLocalValue = loadResult,
                    )
                    ChirReturnTerminator(
                        semanticId = expressionId(expressionId),
                        returnValue = loadResult,
                    )
                }
                else -> if (ChirTypeRelations.areEquivalent(returnSlot.type, functionType.returnType)) {
                    ChirReturnTerminator(
                        semanticId = expressionId(expressionId),
                        returnValue = returnSlot,
                    )
                } else {
                    fail("function ${semanticId.value} return slot has an incompatible type $slotType")
                }
            }
        }

        private fun resolveOperand(expressionId: UInt, operandIndex: Int, valueId: UInt): ChirValue {
            val value = resolveValue(valueId)
            val metadata = codecOperandUseMetadata[expressionId to operandIndex] ?: return value
            return value.withUseMetadata(metadata)
        }

        private fun ChirValue.withUseMetadata(metadata: StdxCodecOperandUseMetadata): ChirValue = when (this) {
            is ChirLocalValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds,
                associatedExpressionId = metadata.associatedExpressionId, isReturnValue = metadata.isReturnValue ?: isReturnValue)
            is ChirConstantValue -> copy(attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds, constantKind = metadata.constantKind ?: constantKind)
            is ChirParameterValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirGlobalValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirImportedFunctionValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirImportedVariableValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirFunctionValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirBlockValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
            is ChirBlockGroupValue -> copy(name = metadata.displayName ?: name, attributes = metadata.attributes, annotations = metadata.annotations, userIds = metadata.userIds)
        }

        private fun resolveValue(valueId: UInt): ChirValue {
            codecSymbolAddresses[valueId]?.let { metadata ->
                val indexed = valuesById[valueId] ?: fail("symbol-address metadata references missing VALUE#$valueId")
                val type = resolveType(indexed.table.valueBase().requiredReference("type", OfficialStdxChirTableDomain.TYPE))
                return ChirConstantValue(valueId(valueId), type, ChirConstant.SymbolAddress(metadata.target, metadata.kind))
            }
            materializedConstants[valueId]?.let { return it }
            val indexed = valuesById[valueId]
                ?: fail("function ${semanticId.value} references missing VALUE#$valueId")
            val value = indexed.table.valueBase()
            val type = value.requiredReference("type", OfficialStdxChirTableDomain.TYPE).let(::resolveType)
            return when (indexed.table.schemaType) {
                "Parameter" -> {
                    val owner = indexed.table.requiredReference("ownedFunc", OfficialStdxChirTableDomain.VALUE)
                    if (owner != function.id) fail("PARAMETER VALUE#$valueId belongs to another function")
                    ChirParameterValue(
                        valueId(valueId),
                        type,
                        indexed.table.requiredScalarString("srcCodeIdentifier"),
                        semanticId,
                    )
                }
                "LocalVar" -> {
                    val associatedExpressionId = indexed.table.optionalReference(
                        "associatedExpr",
                        OfficialStdxChirTableDomain.EXPRESSION,
                    )?.takeIf { it != 0u }
                    ChirLocalValue(
                        semanticId = valueId(valueId),
                        type = type,
                        name = indexed.table.requiredScalarString("srcCodeIdentifier"),
                        associatedExpressionId = associatedExpressionId?.let(::expressionId),
                        isReturnValue = indexed.table.requiredScalarBoolean("isRetVal"),
                    )
                }
                "GlobalVar" -> if (value.hasAttribute(OfficialStdxChirAttribute.IMPORTED)) {
                    ChirImportedVariableValue(
                        ChirSemanticId(officialValueIdentity(indexed)),
                        ChirResolvedTypeRef((type.typeOrNull() as? ChirRefType ?: fail("GlobalVar must have reference type")).copy(mutable = value.hasAttribute(10))),
                        indexed.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                    )
                } else {
                    ChirGlobalValue(
                        ChirSemanticId(officialValueIdentity(indexed)),
                        ChirResolvedTypeRef((type.typeOrNull() as? ChirRefType ?: fail("GlobalVar must have reference type")).copy(mutable = value.hasAttribute(10))),
                        indexed.table.requiredGlobalValue().requiredScalarString("srcCodeIdentifier"),
                    )
                }
                "Function" -> {
                    val globalValue = indexed.table.requiredGlobalValue()
                    if (value.hasAttribute(OfficialStdxChirAttribute.IMPORTED)) {
                        ChirImportedFunctionValue(
                            semanticId = ChirSemanticId(officialValueIdentity(indexed)),
                            type = type,
                            name = globalValue.requiredScalarString("srcCodeIdentifier"),
                        )
                    } else {
                        ChirFunctionValue(
                            semanticId = functionIdentitiesByOfficialId[valueId]
                                ?: ChirSemanticId(officialValueIdentity(indexed)),
                            type = type,
                            name = globalValue.requiredScalarString("srcCodeIdentifier"),
                        )
                    }
                }
                in scalarLiteralTables -> ChirConstantValue(
                    semanticId = valueId(valueId),
                    type = type,
                    constant = decodeScalarLiteral(indexed.table, type),
                    constantKind = if (indexed.table.schemaType == "NullLiteral") ChirConstantKind.NULL else ChirConstantKind.UNSPECIFIED,
                )
                else -> fail("Official CHIR ${indexed.table.schemaType} value VALUE#$valueId has no repository CHIR lowering")
            }
        }

        private fun validateBlockPredecessors(blockIds: List<UInt>, blocks: List<ChirBlock>) {
            val expected = blockIds.associateWith { linkedSetOf<UInt>() }.toMutableMap()
            val idBySemantic = blocks.mapIndexed { index, block -> block.semanticId to blockIds[index] }.toMap()
            fun successors(block: ChirBlock): List<ChirSemanticId> = when (val terminator = block.terminator) {
                is ChirBranchTerminator -> listOf(terminator.targetBlockId)
                is ChirConditionalBranchTerminator -> listOf(terminator.trueTargetBlockId, terminator.falseTargetBlockId).distinct()
                is ChirUnwindTerminator -> listOf(terminator.targetBlockId)
                is ChirThrowTerminator -> (listOfNotNull(terminator.unwindTargetBlockId) + terminator.catchDispatches.map { it.catchBlockId }).distinct()
                else -> emptyList()
            }
            blocks.forEach { block ->
                val sourceId = idBySemantic[block.semanticId] ?: fail("imported block has no official identity")
                successors(block).forEach { target ->
                    val targetId = idBySemantic[target] ?: fail("control-flow edge targets missing block $target")
                    expected.getValue(targetId) += sourceId
                }
            }
            blockIds.forEachIndexed { index, blockId ->
                val declared = valuesById.getValue(blockId).table.requiredReferences("predecessors", OfficialStdxChirTableDomain.VALUE)
                val hasPhi = blocks[index].expressions.any { it is ChirOtherExpression && ChirOtherOperation.parse(it.operation) == ChirOtherOperation.PHI }
                if (hasPhi || declared.isNotEmpty()) {
                    if (declared.distinct().size != declared.size || declared.toSet() != expected.getValue(blockId)) {
                        fail("Block VALUE#$blockId predecessor table disagrees with its control-flow graph")
                    }
                }
            }
        }

        private fun resolveType(typeId: UInt): ChirTypeRef = typeResolver.resolvePackageType(typeId)

        private fun verifyExpressionKind(
            indexedExpression: OfficialStdxChirIndexedTable,
            expected: UByte,
            expressionId: UInt,
        ) {
            val actual = indexedExpression.expressionBase().requiredScalarInt("kind").toUByte()
            if (actual != expected) fail("official ${indexedExpression.table.schemaType} EXPRESSION#$expressionId has kind $actual")
        }

        fun ownerDefinitionId(): UInt? = function.table.requiredGlobalValue().optionalReference(
            "declaredParent",
            OfficialStdxChirTableDomain.DEFINITION,
        )?.takeIf { it != 0u }

        private fun requireLastTerminator(isLast: Boolean, expressionId: UInt) {
            if (!isLast) fail("terminator EXPRESSION#$expressionId is not the last block expression")
        }

        private fun fail(message: String): Nothing = throw CjmpOfficialChirImportException(message)

        private fun ChirTypeRef.typeOrNull() = (this as? ChirResolvedTypeRef)?.type

        private fun ChirTypeRef.requireFunctionType(context: String): ChirFunctionType =
            typeOrNull() as? ChirFunctionType ?: fail("$context does not have an official function type")

        private fun valueId(officialId: UInt) =
            semanticIds.idOf(OfficialStdxChirTableDomain.VALUE, officialId)

        private fun expressionId(officialId: UInt) =
            semanticIds.idOf(OfficialStdxChirTableDomain.EXPRESSION, officialId)
    }

    private companion object {
        val validator = DefaultChirValidator()
        val FLOAT_TYPES = setOf(ChirPrimitiveType.FLOAT16, ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64)
        val UNSIGNED_INTEGER_TYPES = setOf(
            ChirPrimitiveType.UINT8,
            ChirPrimitiveType.UINT16,
            ChirPrimitiveType.UINT32,
            ChirPrimitiveType.UINT64,
            ChirPrimitiveType.UINT_NATIVE,
        )
        val INTEGER_TYPES = UNSIGNED_INTEGER_TYPES + setOf(
            ChirPrimitiveType.INT8,
            ChirPrimitiveType.INT16,
            ChirPrimitiveType.INT32,
            ChirPrimitiveType.INT64,
            ChirPrimitiveType.INT_NATIVE,
        )
    }
}

private val scalarLiteralTables = setOf("IntLiteral", "StringLiteral", "BoolLiteral", "FloatLiteral", "RuneLiteral", "UnitLiteral", "NullLiteral")

private fun decodeScalarLiteral(table: OfficialStdxChirSemanticTable, type: ChirTypeRef): ChirConstant = when (table.schemaType) {
    "IntLiteral" -> ChirConstant.Integer(integerLiteral(table, type).toBigInteger())
    "StringLiteral" -> ChirConstant.Text(table.requiredScalarString("val"))
    "BoolLiteral" -> ChirConstant.Bool(table.requiredScalarBoolean("val"))
    "FloatLiteral" -> floatingConstant(table.requiredScalarDouble("val"), type)
    "RuneLiteral" -> ChirConstant.Rune(table.requiredScalarUInt("val").toInt())
    "UnitLiteral" -> ChirConstant.Zero
    "NullLiteral" -> if (type.typeOrNull() is ChirCPointerType || type.typeOrNull() == ChirCStringType) ChirConstant.Null else ChirConstant.Zero
    else -> throw CjmpOfficialChirImportException("unsupported scalar literal table "+table.schemaType)
}

private fun floatingConstant(raw: Double, type: ChirTypeRef): ChirConstant =
    when (type.typeOrNull()) {
        ChirPrimitiveType.FLOAT16 -> ChirConstant.Float16.fromDouble(raw)
        ChirPrimitiveType.FLOAT32 -> ChirConstant.Float32(raw.toFloat().toRawBits())
        ChirPrimitiveType.FLOAT64 -> ChirConstant.Float64(raw.toRawBits())
        else -> throw CjmpOfficialChirImportException("Official CHIR floating literal has a non-floating type ${type.renderName}")
    }

private fun integerLiteral(
    literal: OfficialStdxChirSemanticTable,
    type: ChirTypeRef,
): String {
    val raw = literal.requiredScalarLong("val").toULong()
    return when ((type.typeOrNull() as? ChirPrimitiveType)) {
        ChirPrimitiveType.INT8 -> raw.toByte().toString()
        ChirPrimitiveType.INT16 -> raw.toShort().toString()
        ChirPrimitiveType.INT32 -> raw.toInt().toString()
        ChirPrimitiveType.INT64,
        ChirPrimitiveType.INT_NATIVE,
        -> raw.toLong().toString()
        ChirPrimitiveType.UINT8 -> (raw and UByte.MAX_VALUE.toULong()).toString()
        ChirPrimitiveType.UINT16 -> (raw and UShort.MAX_VALUE.toULong()).toString()
        ChirPrimitiveType.UINT32 -> (raw and UInt.MAX_VALUE.toULong()).toString()
        ChirPrimitiveType.UINT64,
        ChirPrimitiveType.UINT_NATIVE,
        -> raw.toString()
        else -> throw CjmpOfficialChirImportException("Official CHIR integer literal has a non-integer type ${type.renderName}")
    }
}

private fun OfficialStdxChirSemanticTable.valueBase(): OfficialStdxChirSemanticTable {
    var value = this
    while (value.schemaType != "Value") {
        value = value.requiredTable("base")
    }
    return value
}

private fun OfficialStdxChirSemanticTable.requiredGlobalValue(): OfficialStdxChirSemanticTable =
    findNestedTable("GlobalValue")
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType has no GlobalValue table")

private fun officialValueIdentity(value: OfficialStdxChirIndexedTable): String =
    value.table.valueBase().requiredScalarString("identifier")

private fun OfficialStdxChirIndexedTable.expressionBase(): OfficialStdxChirSemanticTable =
    table.findNestedTable("Expression")
        ?: throw CjmpOfficialChirImportException("Official CHIR ${table.schemaType} has no Expression base table")

private fun OfficialStdxChirSemanticTable.findNestedTable(schemaType: String): OfficialStdxChirSemanticTable? {
    if (this.schemaType == schemaType) return this
    val matches = buildList {
        fields.values.forEach { value ->
            when (value) {
                is OfficialStdxChirSemanticValue.Table -> value.value.findNestedTable(schemaType)?.let(::add)
                is OfficialStdxChirSemanticValue.Union -> value.value.findNestedTable(schemaType)?.let(::add)
                is OfficialStdxChirSemanticValue.Sequence -> value.values.forEach { nested ->
                    when (nested) {
                        is OfficialStdxChirSemanticValue.Table -> nested.value.findNestedTable(schemaType)?.let(::add)
                        is OfficialStdxChirSemanticValue.Union -> nested.value.findNestedTable(schemaType)?.let(::add)
                        else -> Unit
                    }
                }
                is OfficialStdxChirSemanticValue.Bytes,
                OfficialStdxChirSemanticValue.NullValue,
                is OfficialStdxChirSemanticValue.Reference,
                is OfficialStdxChirSemanticValue.Scalar,
                -> Unit
            }
        }
    }
    return matches.singleOrNull()
}

private fun OfficialStdxChirSemanticTable.requiredTable(field: String): OfficialStdxChirSemanticTable =
    (fields[field] as? OfficialStdxChirSemanticValue.Table)?.value
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a table")

private fun OfficialStdxChirSemanticTable.requiredScalarString(field: String): String =
    (fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value as? String
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a string")

private fun OfficialStdxChirSemanticTable.optionalScalarString(field: String): String? {
    val value = fields[field] ?: return null
    if (value == OfficialStdxChirSemanticValue.NullValue) return null
    return (value as? OfficialStdxChirSemanticValue.Scalar)?.value as? String
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not an optional string")
}

private fun OfficialStdxChirSemanticTable.requiredScalarBoolean(field: String): Boolean =
    (fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value as? Boolean
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a boolean")

private fun OfficialStdxChirSemanticTable.requiredScalarInt(field: String): Int =
    ((fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value as? Number)?.toInt()
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not an integer")

private fun OfficialStdxChirSemanticTable.requiredScalarUInt(field: String): UInt {
    val value = (fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value
    return when (value) {
        is UInt -> value
        is Int -> value.toUInt()
        is ULong -> value.takeIf { it <= UInt.MAX_VALUE.toULong() }?.toUInt()
        is Long -> value.takeIf { it in 0..UInt.MAX_VALUE.toLong() }?.toUInt()
        is Number -> value.toLong().takeIf { it in 0..UInt.MAX_VALUE.toLong() }?.toUInt()
        else -> null
    } ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a uint32")
}

private fun OfficialStdxChirSemanticTable.requiredScalarLong(field: String): Long {
    val value = (fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value
    return when (value) {
        is Number -> value.toLong()
        is ULong -> value.toLong()
        else -> throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a long integer")
    }
}

private fun OfficialStdxChirSemanticTable.requiredScalarDouble(field: String): Double =
    ((fields[field] as? OfficialStdxChirSemanticValue.Scalar)?.value as? Number)?.toDouble()
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a double")

private fun OfficialStdxChirSemanticTable.requiredReference(
    field: String,
    domain: OfficialStdxChirTableDomain,
): UInt = optionalReference(field, domain)
    ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field has no $domain reference")

private fun OfficialStdxChirSemanticTable.optionalReference(
    field: String,
    domain: OfficialStdxChirTableDomain,
): UInt? {
    val value = fields[field] ?: return null
    if (value == OfficialStdxChirSemanticValue.NullValue) return null
    val reference = value as? OfficialStdxChirSemanticValue.Reference
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a $domain reference")
    if (reference.domain != domain || reference.id < 0 || reference.id > UInt.MAX_VALUE.toLong()) {
        throw CjmpOfficialChirImportException(
            "Official CHIR $schemaType.$field has invalid ${reference.domain} reference ${reference.id}",
        )
    }
    return reference.id.toUInt()
}

private fun OfficialStdxChirSemanticTable.requiredReferences(
    field: String,
    domain: OfficialStdxChirTableDomain,
): List<UInt> = sequence(field).mapIndexed { index, value ->
    val reference = value as? OfficialStdxChirSemanticValue.Reference
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field[$index] is not a reference")
    if (reference.domain != domain || reference.id < 0 || reference.id > UInt.MAX_VALUE.toLong()) {
        throw CjmpOfficialChirImportException(
            "Official CHIR $schemaType.$field[$index] has invalid ${reference.domain} reference ${reference.id}",
        )
    }
    reference.id.toUInt()
}

private fun OfficialStdxChirSemanticTable.requiredUnsignedLongs(field: String): List<ULong> =
    sequence(field).mapIndexed { index, value ->
        val scalar = (value as? OfficialStdxChirSemanticValue.Scalar)?.value
        when (scalar) {
            is ULong -> scalar
            is UInt -> scalar.toULong()
            is UShort -> scalar.toULong()
            is UByte -> scalar.toULong()
            is Long -> scalar.takeIf { it >= 0L }?.toULong()
            is Int -> scalar.takeIf { it >= 0 }?.toULong()
            is Short -> scalar.takeIf { it >= 0 }?.toULong()
            is Byte -> scalar.takeIf { it >= 0 }?.toULong()
            else -> null
        } ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field[$index] is not an unsigned integer")
    }

private fun OfficialStdxChirSemanticTable.requiredStrings(field: String): List<String> =
    sequence(field).mapIndexed { index, value ->
        (value as? OfficialStdxChirSemanticValue.Scalar)?.value as? String
            ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field[$index] is not a string")
    }

private fun OfficialStdxChirSemanticTable.sequence(field: String): List<OfficialStdxChirSemanticValue> =
    when (val value = fields[field]) {
        null,
        OfficialStdxChirSemanticValue.NullValue,
        -> emptyList()
        is OfficialStdxChirSemanticValue.Sequence -> value.values
        else -> throw CjmpOfficialChirImportException("Official CHIR $schemaType.$field is not a sequence")
    }

private const val OFFICIAL_CHIR_ATTRIBUTE_BITS = "official.chir.attribute-bits"

/** 官方 Stdx CHIR CHIR 属性位的语义定义。 */
enum class OfficialStdxChirAttribute(val bitIndex: Int) {
    STATIC(0),
    ABSTRACT(4),
    IMPORTED(16);

    val mask: ULong
        get() = 1uL shl bitIndex
}

private fun OfficialStdxChirSemanticTable.attributeBits(): ULong {
    val attributes = fields["attributes"]
        ?: findNestedTable("Base")?.fields?.get("attributes")
        ?: return 0uL
    val scalar = (attributes as? OfficialStdxChirSemanticValue.Scalar)?.value
        ?: throw CjmpOfficialChirImportException("Official CHIR $schemaType.attributes is not a scalar bitset")
    return when (scalar) {
        is ULong -> scalar
        is UInt -> scalar.toULong()
        is UShort -> scalar.toULong()
        is UByte -> scalar.toULong()
        is Long -> scalar.toULong()
        is Int -> scalar.toUInt().toULong()
        is Short -> scalar.toUShort().toULong()
        is Byte -> scalar.toUByte().toULong()
        else -> throw CjmpOfficialChirImportException("Official CHIR $schemaType.attributes is not an unsigned bitset")
    }
}

private fun OfficialStdxChirSemanticTable.hasAttribute(bitIndex: Int): Boolean =
    attributeBits() and (1uL shl bitIndex) != 0uL

private fun OfficialStdxChirSemanticTable.hasAttribute(attribute: OfficialStdxChirAttribute): Boolean =
    attributeBits() and attribute.mask != 0uL

private fun OfficialStdxChirSemanticTable.toChirAttributes(excludeBits: ULong = 0uL): Set<ChirAttribute> {
    val bits = attributeBits() and excludeBits.inv()
    if (bits == 0uL) return emptySet()
    return buildSet {
        add(ChirStringAttribute(OFFICIAL_CHIR_ATTRIBUTE_BITS, bits.toString()))
        if (bits and OfficialStdxChirAttribute.ABSTRACT.mask != 0uL) {
            add(ChirBooleanAttribute("abstract", true))
        }
    }
}

private fun ChirTypeRef.typeOrNull() = (this as? ChirResolvedTypeRef)?.type

/** 官方 CHIR 输入无法无损映射为仓内 CHIR 时抛出。 */
class OfficialStdxChirImportException(message: String) : IllegalArgumentException(message)

typealias CjmpOfficialChirImportException = OfficialStdxChirImportException
