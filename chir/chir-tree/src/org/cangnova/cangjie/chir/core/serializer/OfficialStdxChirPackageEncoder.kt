package org.cangnova.cangjie.chir.core.serializer

import CHIRFormat.CHIRExprKind
import CHIRFormat.CHIRTypeKind
import CHIRFormat.IntrinsicKind
import CHIRFormat.OverflowStrategy
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.controlflow.*
import org.cangnova.cangjie.chir.core.declaration.*
import org.cangnova.cangjie.chir.core.expression.*
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.*
import org.cangnova.cangjie.chir.core.type.*
import org.cangnova.cangjie.chir.core.value.*
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.*
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CHIRPackageT as StdxPackage
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.TypeElemUnion as StdxTypeUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.ValueElemUnion as StdxValueUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.ExpressionElemUnion as StdxExpressionUnion
import org.cangnova.cangjie.chir.official.stdx.CHIRFormat.CustomTypeDefElemUnion as StdxDefinitionUnion
import java.nio.charset.StandardCharsets
import java.util.Base64

private typealias ExpressionBaseEncoder = (UByte, List<UInt>, ChirTypeRef?) -> ExpressionT
private typealias ExpressionUnionEncoder = (Byte, Any) -> StdxExpressionUnion

internal data class StdxCodecOperandUseMetadata(
    val attributes: Set<ChirAttribute>,
    val annotations: List<String>,
    val userIds: Set<ChirSemanticId>,
    val displayName: String?,
    val associatedExpressionId: ChirSemanticId?,
    val isReturnValue: Boolean?,
    val constantKind: ChirConstantKind?,
)

internal data class StdxCodecModuleIdentity(
    val name: String,
    val semanticId: ChirSemanticId,
    val declarationIds: List<ChirSemanticId>? = null,
)

internal enum class StdxConstructionRole { ALLOCATE_REFERENCE, ALLOCATE_VALUE, CONSTRUCTOR_APPLY, CONSTRUCT_RESULT, SUPER_CAST, DELEGATE, AGGREGATE_CONSTANT, SYMBOL_ADDRESS_GLOBAL }

internal data class StdxCodecSymbolAddressMetadata(val target: ChirSemanticId, val kind: ChirConstantSymbolKind)

internal data class StdxCodecPathMetadata(
    val packageSemanticId: ChirSemanticId,
    val expressionSemanticIds: Map<UInt, ChirSemanticId>,
    val definitionSemanticIds: Map<UInt, ChirSemanticId>,
    val functionModules: Map<UInt, StdxCodecModuleIdentity>,
    val blockNames: Map<UInt, String>,
    val modules: List<StdxCodecModuleIdentity>,
    val packageFunctions: Set<UInt>,
    val globalInitializers: Set<UInt>,
    val definitionMembers: Map<UInt, List<ChirSemanticId>>,
    val constructors: Set<UInt>,
    val instanceInitializers: Set<UInt>,
    val constructionRoles: Map<UInt, StdxConstructionRole>,
    val omittedNominalLayouts: Set<UInt>,
    val operandUseMetadata: Map<Pair<UInt, Int>, StdxCodecOperandUseMetadata>,
    val resultLocalMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
    val functionReturnMetadata: Map<UInt, StdxCodecOperandUseMetadata>,
    val expressionOperators: Map<UInt, String>,
    val symbolAddresses: Map<UInt, StdxCodecSymbolAddressMetadata>,
    val loweredGlobalInitializers: Set<UInt>,
    val syntheticPackageInitializer: UInt?,
)

internal data class StdxCodecDebugMetadata(
    val operation: String,
    val sourceCodeIdentifier: String?,
    val accurateEnvironmentObjectTypeId: UInt?,
)

/** Stdx CHIR schema 的仓内 CHIR 编码器。 */
internal object OfficialStdxChirPackageEncoder {
    private const val PATH_METADATA_PREFIX = "cangjie-ide-stdx-chir-v1"
    private const val DEBUG_METADATA_PREFIX = "cangjie-ide-stdx-debug-v1"
    private val unitType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
    private val booleanType = ChirResolvedTypeRef(ChirPrimitiveType.BOOL)
    private val signedIntegerTypes = setOf(ChirPrimitiveType.INT8, ChirPrimitiveType.INT16, ChirPrimitiveType.INT32, ChirPrimitiveType.INT64, ChirPrimitiveType.INT_NATIVE)
    private val unsignedIntegerTypes = setOf(ChirPrimitiveType.UINT8, ChirPrimitiveType.UINT16, ChirPrimitiveType.UINT32, ChirPrimitiveType.UINT64, ChirPrimitiveType.UINT_NATIVE)
    private val floatingLiteralTypes = setOf(ChirPrimitiveType.FLOAT16, ChirPrimitiveType.FLOAT32, ChirPrimitiveType.FLOAT64)

    private data class LoweredPackageInitializers(
        val chirPackage: ChirPackage,
        val expressionIds: Set<ChirSemanticId>,
        val syntheticPackageInitializerId: ChirSemanticId?,
    )

    fun serialize(chirPackage: ChirPackage): ByteArray {
        val lowered = lowerExecutableGlobalInitializers(chirPackage)
        val context = EncodeContext(lowered.chirPackage, lowered.expressionIds, lowered.syntheticPackageInitializerId)
        val groupIdsByFunction = context.values
            .filter { it.kind == EncValueKind.Function && it.function?.hasBody == true }
            .mapIndexed { index, value -> value.function!!.semanticId.value to (context.values.size + index + 1).toUInt() }
            .toMap()
        var nextSyntheticValueId = (context.values.size + groupIdsByFunction.size + 1).toUInt()
        val importedParameterIds = linkedMapOf<String, List<UInt>>()
        val importedParameters = buildList {
            context.values.filter { it.kind == EncValueKind.ImportedFunction }.forEach { encoded ->
                val function = encoded.value as ChirImportedFunctionValue
                val functionType = (function.type as? ChirResolvedTypeRef)?.type as? ChirFunctionType
                    ?: throw ChirSerializationException("imported function ${function.semanticId} has no Stdx function type")
                val parameterIds = functionType.parameterTypes.mapIndexed { index, parameterType ->
                    val id = nextSyntheticValueId++
                    add(encodeImportedParameter(encoded, index, parameterType, context))
                    id
                }
                importedParameterIds[function.semanticId.value] = parameterIds
            }
        }
        val packageObject = StdxPackage()
        packageObject.name = context.chirPackage.name
        packageObject.path = encodeCodecPath(context.chirPackage, context)
        packageObject.pkgAccessLevel = encodeAccessLevel(context.chirPackage.accessLevel)
        packageObject.phase = Phase.RAW.toInt()
        packageObject.types = context.types.map { encodeType(it, context) }.toTypedArray()
        packageObject.values = (
            context.values.map { encodeValue(it, context, groupIdsByFunction, importedParameterIds) } +
                context.values.filter { it.kind == EncValueKind.Function && it.function?.hasBody == true }
                    .map { encodeBlockGroup(it, context) } + importedParameters
            ).toTypedArray()
        packageObject.exprs = context.exprs.map { encodeExpression(it, context) }.toTypedArray()
        packageObject.defs = context.nominalTypes.map { encodeDefinition(it, context) }.toTypedArray()
        packageObject.packageInitFunc = context.chirPackage.packageInitFunctionId?.let { context.valueIdOf(it.value).toLong() } ?: 0L
        packageObject.packageLiteralInitFunc = context.chirPackage.packageLiteralInitFunctionId?.let { context.valueIdOf(it.value).toLong() } ?: 0L
        return packageObject.serializeToBinary()
    }

    /**
     * Stdx GlobalVar.initializer is a scalar constant slot. Lower aggregate and symbol-address
     * initializers into the package-init CFG so their values are represented by ordinary CHIR
     * expressions and a declaration-initialization Store.
     */
    private fun lowerExecutableGlobalInitializers(pkg: ChirPackage): LoweredPackageInitializers {
        fun needsExecutableInitializer(initializer: ChirTypedConstant?): Boolean =
            initializer?.constant is ChirConstant.Aggregate || initializer?.constant is ChirConstant.SymbolAddress

        val importedTypeIds = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        val executableGlobals = pkg.members.globalVariables.filter { needsExecutableInitializer(it.initializer) }
        val executableStaticFields = pkg.nominalTypeDefinitionsById.values
            .filter { it.semanticId !in importedTypeIds }
            .flatMap { it.effectiveMemberDeclarations().filterIsInstance<ChirVariableDeclaration>() }
            .filter { it.staticOwnerId != null && needsExecutableInitializer(it.initializer) }
        val executableVariables = executableGlobals + executableStaticFields
        if (executableVariables.isEmpty()) return LoweredPackageInitializers(pkg, emptySet(), null)

        val initializerTargets = executableVariables.map { it.semanticId }.toSet()
        val existingFunctions = pkg.allDeclarations.filterIsInstance<ChirFunctionDeclaration>()
        val existingExpressions = existingFunctions.flatMap { function ->
            function.blocks.flatMap { block ->
                block.expressions.map { it.semanticId } + listOfNotNull(block.terminator?.semanticId)
            }
        }.toSet()
        val initializers = executableVariables.map { declaration ->
            val initializer = checkNotNull(declaration.initializer)
            if (initializer.type != declaration.type) {
                throw ChirSerializationException("global initializer type mismatch: " + declaration.semanticId.value)
            }
            val expressionId = ChirSemanticId(declaration.semanticId.value + ":stdx:global-initialize")
            if (expressionId in existingExpressions) {
                throw ChirSerializationException("global initializer expression identity collision: " + expressionId.value)
            }
            val constantId = ChirSemanticId("stdx:initializer:" + declaration.semanticId.value)
            ChirGlobalInitializeExpression(
                semanticId = expressionId,
                target = declaration.semanticId,
                value = ChirConstantValue(constantId, initializer.type, initializer.constant),
            )
        }

        val globalsWithoutExecutableInitializers = pkg.members.globalVariables.map { global ->
            if (global.semanticId !in initializerTargets) return@map global
            when (global) {
                is DefaultChirVariableDeclaration -> global.copy(initializer = null)
                else -> throw ChirSerializationException(
                    "cannot lower executable initializer for non-default global declaration: " + global.semanticId.value,
                )
            }
        }

        val loweredStaticFieldIds = linkedSetOf<ChirSemanticId>()
        fun lowerStaticFieldInitializer(member: ChirDeclaration): ChirDeclaration {
            if (member !is ChirVariableDeclaration || member.staticOwnerId == null || member.semanticId !in initializerTargets) {
                return member
            }
            return when (member) {
                is DefaultChirVariableDeclaration -> {
                    loweredStaticFieldIds += member.semanticId
                    member.copy(initializer = null)
                }
                else -> throw ChirSerializationException(
                    "cannot lower executable initializer for non-default static field: " + member.semanticId.value,
                )
            }
        }

        fun lowerTypeInitializers(type: ChirTypeDeclaration): ChirTypeDeclaration = when (type) {
            is DefaultChirClassDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::lowerStaticFieldInitializer),
            )
            is DefaultChirStructDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::lowerStaticFieldInitializer),
            )
            is DefaultChirEnumDeclaration -> type.copy(
                memberDeclarations = type.memberDeclarations.map(::lowerStaticFieldInitializer),
            )
            else -> type
        }

        val typeDefinitionsWithoutExecutableInitializers = pkg.typeDefinitions.map(::lowerTypeInitializers)
        val modulesWithoutExecutableInitializers = pkg.modules.map { module ->
            module.copy(
                declarations = module.declarations.map { declaration ->
                    if (declaration is ChirTypeDeclaration) lowerTypeInitializers(declaration) else declaration
                },
            )
        }
        val expectedStaticFieldIds = executableStaticFields.mapTo(linkedSetOf()) { it.semanticId }
        if (loweredStaticFieldIds != expectedStaticFieldIds) {
            throw ChirSerializationException(
                "not all executable static-field initializers were detached from their declarations: " +
                    (expectedStaticFieldIds - loweredStaticFieldIds).joinToString { it.value },
            )
        }

        val initFunctionId = pkg.packageInitFunctionId
        if (initFunctionId == null) {
            val functionId = ChirSemanticId(pkg.semanticId.value + ":stdx:package-init")
            if (pkg.allDeclarations.any { it.semanticId == functionId }) {
                throw ChirSerializationException("synthetic package initializer identity collision: " + functionId.value)
            }
            val blockId = ChirSemanticId(functionId.value + ":entry")
            val block = ChirBlock(
                semanticId = blockId,
                name = "entry",
                expressions = initializers,
                terminator = ChirReturnTerminator(ChirSemanticId(blockId.value + ":return")),
            )
            val function = DefaultChirFunctionDeclaration(
                semanticId = functionId,
                name = "stdx_package_init",
                returnType = unitType,
                parameters = emptyList(),
                blocks = listOf(block),
                entryBlockId = blockId,
            )
            return LoweredPackageInitializers(
                chirPackage = pkg.copy(
                    modules = modulesWithoutExecutableInitializers,
                    typeDefinitions = typeDefinitionsWithoutExecutableInitializers,
                    members = pkg.members.copy(
                        globalVariables = globalsWithoutExecutableInitializers,
                        globalFunctions = pkg.members.globalFunctions + function,
                    ),
                    packageInitFunctionId = functionId,
                ),
                expressionIds = initializers.map { it.semanticId }.toSet(),
                syntheticPackageInitializerId = functionId,
            )
        }

        val matches = existingFunctions.filter { it.semanticId == initFunctionId }
        if (matches.size != 1) {
            throw ChirSerializationException("package initializer identity resolves to " + matches.size + " functions")
        }
        val original = matches.single() as? DefaultChirFunctionDeclaration
            ?: throw ChirSerializationException("package initializer is not a default mutable function declaration")
        if (!original.hasBody || original.isImported || original.entryBlockId == null) {
            throw ChirSerializationException("package initializer has no executable entry block")
        }
        val blockIndex = original.blocks.indexOfFirst { it.semanticId == original.entryBlockId }
        if (blockIndex < 0) throw ChirSerializationException("package initializer entry block is missing")
        val entry = original.blocks[blockIndex]
        val existingTargets = original.blocks.flatMap { it.expressions }
            .filterIsInstance<ChirGlobalInitializeExpression>().map { it.target }.toSet()
        val duplicates = initializerTargets intersect existingTargets
        if (duplicates.isNotEmpty()) {
            throw ChirSerializationException(
                "global or static declarations have both constant and executable initializers: " +
                    duplicates.joinToString { it.value },
            )
        }
        val phiPrefixSize = entry.expressions.indexOfFirst { expression ->
            expression !is ChirOtherExpression || ChirOtherOperation.parse(expression.operation) != ChirOtherOperation.PHI
        }.let { if (it < 0) entry.expressions.size else it }
        val updatedEntry = entry.copy(
            expressions = entry.expressions.take(phiPrefixSize) + initializers + entry.expressions.drop(phiPrefixSize),
        )
        val updatedFunction = original.copy(
            blocks = original.blocks.toMutableList().also { it[blockIndex] = updatedEntry },
        )

        var replacements = 0
        val updatedGlobalFunctions = pkg.members.globalFunctions.map { function ->
            if (function.semanticId != initFunctionId) function else {
                replacements++
                updatedFunction
            }
        }
        val updatedModules = modulesWithoutExecutableInitializers.map { module ->
            module.copy(
                declarations = module.declarations.map { declaration ->
                    if (declaration.semanticId != initFunctionId) declaration else {
                        replacements++
                        updatedFunction
                    }
                },
            )
        }
        if (replacements != 1) {
            throw ChirSerializationException("package initializer must be a package or module function")
        }
        return LoweredPackageInitializers(
            chirPackage = pkg.copy(
                modules = updatedModules,
                typeDefinitions = typeDefinitionsWithoutExecutableInitializers,
                members = pkg.members.copy(
                    globalVariables = globalsWithoutExecutableInitializers,
                    globalFunctions = updatedGlobalFunctions,
                ),
            ),
            expressionIds = initializers.map { it.semanticId }.toSet(),
            syntheticPackageInitializerId = null,
        )
    }
    private fun encodeAccessLevel(access: ChirPackageAccessLevel): Int = when (access) {
        ChirPackageAccessLevel.INTERNAL -> PackageAccessLevel.INTERNAL.toInt()
        ChirPackageAccessLevel.PUBLIC -> PackageAccessLevel.PUBLIC.toInt()
        ChirPackageAccessLevel.PRIVATE -> throw ChirSerializationException(
            "Stdx CHIR has no private package access level",
        )
    }

    private fun functionType(function: ChirFunctionDeclaration): ChirResolvedTypeRef =
        ChirResolvedTypeRef(
            ChirFunctionType(
                parameterTypes = function.parameters.map { it.type },
                returnType = function.returnType,
            ),
        )

    private fun encodeCodecPath(chirPackage: ChirPackage, context: EncodeContext): String = buildString {
        append(PATH_METADATA_PREFIX)
        append('\n')
        append(base64(chirPackage.semanticId.value))
        append('\n')
        context.exprs.forEach { expression ->
            append("e\t")
            append(expression.id)
            append('\t')
            append(base64(expression.semanticId))
            append('\n')
        }
        chirPackage.modules.forEach { module ->
            append("M\t")
            append(base64(module.name))
            append('\t')
            append(base64(module.semanticId.value))
            append('\t')
            append(module.declarations.joinToString(",") { base64(it.semanticId.value) })
            append('\n')
        }
        context.values.filter { it.kind == EncValueKind.Function && it.moduleSemanticId != null }.forEach { function ->
            append("m\t")
            append(function.id)
            append('\t')
            append(base64(function.moduleName.orEmpty()))
            append('\t')
            append(base64(function.moduleSemanticId.orEmpty()))
            append('\n')
        }
        chirPackage.members.globalFunctions.forEach { function ->
            append("p\t")
            append(context.valueIdOf(function.semanticId.value))
            append('\n')
        }
        context.exprs.filter { it.node is ChirGlobalInitializeExpression }.forEach { expression ->
            append("i\t")
            append(expression.id)
            append('\n')
        }
        context.loweredGlobalInitializerIds.forEach { identity ->
            append("l\t")
            append(context.exprIdOf(identity.value))
            append('\n')
        }
        context.syntheticPackageInitializerId?.let { identity ->
            append("n\t")
            append(context.valueIdOf(identity.value))
            append('\n')
        }
        context.values.filter { it.function?.constructedTypeId != null && it.kind == EncValueKind.Function }.forEach { function ->
            append("k\t")
            append(function.id)
            append('\n')
        }
        context.exprs.filter { it.node is ChirInstanceInitializeExpression }.forEach { expression ->
            append("j\t")
            append(expression.id)
            append('\n')
        }
        context.symbolAddressTargets.forEach { (identity, metadata) ->
            append("s\t")
            append(context.valueIdOf(identity.value))
            append('\t')
            append(metadata.kind.name)
            append('\t')
            append(base64(metadata.target.value))
            append('\n')
        }
        context.exprs.forEach { expression ->
            context.wireResult(expression.node)?.let { result ->
                append("r\t")
                append(expression.id)
                append('\t')
                append(base64(encodeOperandUseMetadata(result)))
                append('\n')
            }
            val operator = when (val node = expression.node) {
                is ChirBinaryExpression -> node.operator
                is ChirUnaryExpression -> node.operator
                else -> null
            }
            if (operator != null) {
                append("o\t")
                append(expression.id)
                append('\t')
                append(base64(operator))
                append('\n')
            }
            context.metadataOperandValues(expression).forEachIndexed { index, operand ->
                append("u\t")
                append(expression.id)
                append('\t')
                append(index)
                append('\t')
                append(base64(encodeOperandUseMetadata(operand)))
                append('\n')
            }
            val role = context.constructionRole(expression.node) ?: return@forEach
            append("c\t")
            append(expression.id)
            append('\t')
            append(role.name)
            append('\n')
        }
        context.types.forEach { encoded ->
            val type = (encoded.ref as? ChirResolvedTypeRef)?.type
            if (type is ChirClassType && type.fieldTypes.isEmpty() || type is ChirStructType && type.fieldTypes.isEmpty()) {
                append("t\t")
                append(encoded.id)
                append('\n')
            }
        }
        context.values.filter { it.kind == EncValueKind.Function }.forEach { encoded ->
            val function = encoded.function ?: return@forEach
            val returns = function.blocks.mapNotNull { (it.terminator as? ChirReturnTerminator)?.returnValue }.distinctBy { it.semanticId }
            returns.singleOrNull()?.let { returned ->
                append("v\t")
                append(encoded.id)
                append('\t')
                append(base64(encodeOperandUseMetadata(returned)))
                append('\n')
            }
        }
        context.values.filter { it.kind == EncValueKind.Block }.forEach { block ->
            append("b\t")
            append(block.id)
            append('\t')
            append(base64(checkNotNull(block.block).name))
            append('\n')
        }
        context.nominalTypes.forEach { nominal ->
            val declarationId = when (val type = nominal.type) {
                is ChirStructType -> type.declarationId
                is ChirClassType -> type.declarationId
                is ChirEnumType -> type.declarationId
                else -> throw ChirSerializationException("unsupported nominal type ${nominal.type::class.simpleName}")
            }
            val declaration = context.nominalDeclarations[declarationId]
                ?: throw ChirSerializationException("nominal type ${declarationId.qualifiedName} has no declaration record")
            append("d\t")
            append(nominal.definitionId)
            append('\t')
            append(base64(declaration.semanticId.value))
            append('\t')
            append(declaration.effectiveMemberDeclarations().joinToString(",") { base64(it.semanticId.value) })
            append('\n')
        }
    }

    private fun encodeOperandUseMetadata(value: ChirValue): String {
        val attributes = value.attributes.sortedWith(compareBy<ChirAttribute>({ it.key }, { it::class.simpleName.orEmpty() })).joinToString(";") { attribute ->
            when (attribute) {
                is ChirBooleanAttribute -> "B:${base64(attribute.key)}:${if (attribute.enabled) "1" else "0"}"
                is ChirStringAttribute -> "S:${base64(attribute.key)}:${base64(attribute.value)}"
            }
        }
        val annotations = value.annotations.joinToString(",") { base64(it) }
        val users = value.userIds.map { it.value }.sorted().joinToString(",") { base64(it) }
        val displayName = value.displayName?.let(::base64) ?: "~"
        val local = value as? ChirLocalValue
        val associatedExpression = if (local == null) "N" else local.associatedExpressionId?.value?.let(::base64) ?: "~"
        val returnValue = local?.let { if (it.isReturnValue) "1" else "0" } ?: "N"
        val constantKind = (value as? ChirConstantValue)?.constantKind?.name ?: "N"
        return listOf(attributes, annotations, users, displayName, associatedExpression, returnValue, constantKind).joinToString("\n")
    }

    private fun decodeOperandUseMetadata(payload: String): StdxCodecOperandUseMetadata {
        val fields = payload.split('\n')
        if (fields.size != 7) throw ChirSerializationException("invalid operand-use metadata payload")
        val attributes = fields[0].takeIf(String::isNotEmpty)?.split(';')?.map { encoded ->
            val parts = encoded.split(':')
            when (parts.firstOrNull()) {
                "B" -> {
                    if (parts.size != 3 || parts[2] !in setOf("0", "1")) throw ChirSerializationException("invalid boolean operand-use attribute")
                    ChirBooleanAttribute(fromBase64(parts[1]), parts[2] == "1")
                }
                "S" -> {
                    if (parts.size != 3) throw ChirSerializationException("invalid string operand-use attribute")
                    ChirStringAttribute(fromBase64(parts[1]), fromBase64(parts[2]))
                }
                else -> throw ChirSerializationException("unknown operand-use attribute kind")
            }
        }?.toSet().orEmpty()
        val annotations = fields[1].takeIf(String::isNotEmpty)?.split(',')?.map(::fromBase64).orEmpty()
        val users = fields[2].takeIf(String::isNotEmpty)?.split(',')?.map { ChirSemanticId(fromBase64(it)) }?.toSet().orEmpty()
        val displayName = fields[3].takeUnless { it == "~" }?.let(::fromBase64)
        val associatedExpression = when (fields[4]) {
            "N", "~" -> null
            else -> ChirSemanticId(fromBase64(fields[4]))
        }
        val isReturnValue = when (fields[5]) {
            "N" -> null
            "0" -> false
            "1" -> true
            else -> throw ChirSerializationException("invalid operand-use return flag")
        }
        if ((fields[4] == "N") != (isReturnValue == null)) throw ChirSerializationException("inconsistent local operand-use metadata")
        val constantKind = if (fields[6] == "N") null else ChirConstantKind.entries.singleOrNull { it.name == fields[6] }
            ?: if (fields[6] == "N") null else throw ChirSerializationException("invalid operand-use constant kind")
        return StdxCodecOperandUseMetadata(attributes, annotations, users, displayName, associatedExpression, isReturnValue, constantKind)
    }

    internal fun decodeCodecPath(path: String?): StdxCodecPathMetadata? {
        if (path == null || !path.startsWith("$PATH_METADATA_PREFIX\n")) return null
        val lines = path.split('\n')
        val packageId = lines.getOrNull(1)?.let(::fromBase64)
            ?.takeIf(String::isNotBlank)
            ?.let(::ChirSemanticId)
            ?: throw ChirSerializationException("Stdx codec metadata has no package semantic identity")
        val expressionIds = linkedMapOf<UInt, ChirSemanticId>()
        val definitionIds = linkedMapOf<UInt, ChirSemanticId>()
        val functionModules = linkedMapOf<UInt, StdxCodecModuleIdentity>()
        val blockNames = linkedMapOf<UInt, String>()
        val modules = mutableListOf<StdxCodecModuleIdentity>()
        val packageFunctions = linkedSetOf<UInt>()
        val globalInitializers = linkedSetOf<UInt>()
        val constructors = linkedSetOf<UInt>()
        val instanceInitializers = linkedSetOf<UInt>()
        val constructionRoles = linkedMapOf<UInt, StdxConstructionRole>()
        val omittedNominalLayouts = linkedSetOf<UInt>()
        val operandUseMetadata = linkedMapOf<Pair<UInt, Int>, StdxCodecOperandUseMetadata>()
        val resultLocalMetadata = linkedMapOf<UInt, StdxCodecOperandUseMetadata>()
        val functionReturnMetadata = linkedMapOf<UInt, StdxCodecOperandUseMetadata>()
        val expressionOperators = linkedMapOf<UInt, String>()
        val symbolAddresses = linkedMapOf<UInt, StdxCodecSymbolAddressMetadata>()
        val loweredGlobalInitializers = linkedSetOf<UInt>()
        var syntheticPackageInitializer: UInt? = null
        val definitionMembers = linkedMapOf<UInt, List<ChirSemanticId>>()
        lines.drop(2).filter(String::isNotBlank).forEach { line ->
            val columns = line.split('\t')
            when (columns.firstOrNull()) {
                "e" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid expression id")
                    val identity = columns.getOrNull(2)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no expression identity for EXPRESSION#$id")
                    expressionIds[id] = identity
                }
                "l" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid lowered global initializer expression identity")
                    if (!loweredGlobalInitializers.add(id)) throw ChirSerializationException("duplicate lowered global initializer identity")
                }
                "n" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid synthetic package initializer identity")
                    if (syntheticPackageInitializer != null) throw ChirSerializationException("duplicate synthetic package initializer identity")
                    syntheticPackageInitializer = id
                }
                "s" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid symbol-address VALUE identity")
                    val kind = columns.getOrNull(2)?.let { value -> ChirConstantSymbolKind.entries.singleOrNull { it.name == value } }
                        ?: throw ChirSerializationException("invalid symbol-address kind")
                    val target = columns.getOrNull(3)?.let(::fromBase64)?.takeIf(String::isNotBlank)?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("missing symbol-address target")
                    if (symbolAddresses.put(id, StdxCodecSymbolAddressMetadata(target, kind)) != null) throw ChirSerializationException("duplicate symbol-address metadata")
                }
                "r" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid result-local expression identity")
                    val metadata = columns.getOrNull(2)?.let(::fromBase64)?.let(::decodeOperandUseMetadata)
                        ?: throw ChirSerializationException("missing result-local metadata")
                    if (resultLocalMetadata.put(id, metadata) != null) throw ChirSerializationException("duplicate result-local metadata")
                }
                "v" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid function return identity")
                    val metadata = columns.getOrNull(2)?.let(::fromBase64)?.let(::decodeOperandUseMetadata)
                        ?: throw ChirSerializationException("missing function return metadata")
                    if (functionReturnMetadata.put(id, metadata) != null) throw ChirSerializationException("duplicate function return metadata")
                }
                "o" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid expression operator identity")
                    val operator = columns.getOrNull(2)?.let(::fromBase64)?.takeIf(String::isNotBlank)
                        ?: throw ChirSerializationException("missing expression operator")
                    if (expressionOperators.put(id, operator) != null) throw ChirSerializationException("duplicate expression operator metadata")
                }
                "u" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid operand-use expression identity")
                    val index = columns.getOrNull(2)?.toIntOrNull()?.takeIf { it >= 0 }
                        ?: throw ChirSerializationException("invalid operand-use index")
                    val metadata = columns.getOrNull(3)?.let(::fromBase64)?.let(::decodeOperandUseMetadata)
                        ?: throw ChirSerializationException("missing operand-use metadata")
                    if (operandUseMetadata.put(id to index, metadata) != null) throw ChirSerializationException("duplicate operand-use metadata")
                }
                "c" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("invalid construction expression identity")
                    val role = columns.getOrNull(2)?.let { value -> StdxConstructionRole.entries.singleOrNull { it.name == value } }
                        ?: throw ChirSerializationException("invalid construction expression role")
                    if (constructionRoles.put(id, role) != null) throw ChirSerializationException("duplicate construction role")
                }
                "p", "i", "k", "j", "t" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()?.takeIf { it != 0u }
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid declaration or initialization id")
                    val target = when (columns[0]) {
                        "p" -> packageFunctions
                        "i" -> globalInitializers
                        "k" -> constructors
                        "t" -> omittedNominalLayouts
                        else -> instanceInitializers
                    }
                    if (!target.add(id)) throw ChirSerializationException("duplicate package function or initialization identity")
                }
                "M" -> {
                    val name = columns.getOrNull(1)?.let(::fromBase64)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module name")
                    val identity = columns.getOrNull(2)?.let(::fromBase64)?.takeIf(String::isNotBlank)?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module identity")
                    if (modules.any { it.semanticId == identity }) throw ChirSerializationException("duplicate module identity")
                    val declarations = columns.getOrNull(3)?.takeIf(String::isNotEmpty)?.split(',')?.map { ChirSemanticId(fromBase64(it)) }
                        ?: if (columns.size > 3) emptyList() else null
                    if (declarations != null && declarations.distinct().size != declarations.size) throw ChirSerializationException("duplicate declaration in module metadata")
                    modules += StdxCodecModuleIdentity(name, identity, declarations)
                }
                "m" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid function id")
                    val name = columns.getOrNull(2)?.let(::fromBase64)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module name for VALUE#$id")
                    val identity = columns.getOrNull(3)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no module identity for VALUE#$id")
                    functionModules[id] = StdxCodecModuleIdentity(name, identity)
                }
                "b" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid block id")
                    val name = columns.getOrNull(2)?.let(::fromBase64)
                        ?: throw ChirSerializationException("Stdx codec metadata has no block name for VALUE#$id")
                    blockNames[id] = name
                }
                "d" -> {
                    val id = columns.getOrNull(1)?.toUIntOrNull()
                        ?: throw ChirSerializationException("Stdx codec metadata has an invalid definition id")
                    val identity = columns.getOrNull(2)?.let(::fromBase64)
                        ?.takeIf(String::isNotBlank)
                        ?.let(::ChirSemanticId)
                        ?: throw ChirSerializationException("Stdx codec metadata has no declaration identity for DEFINITION#$id")
                    if (definitionIds.put(id, identity) != null) throw ChirSerializationException("duplicate definition identity record")
                    if (columns.size > 3) {
                        val members = columns[3].takeIf(String::isNotEmpty)?.split(',')?.map { ChirSemanticId(fromBase64(it)) }.orEmpty()
                        if (members.distinct().size != members.size) throw ChirSerializationException("duplicate member identity record")
                        definitionMembers[id] = members
                    }
                }
                else -> throw ChirSerializationException("Stdx codec metadata has an unknown record")
            }
        }
        return StdxCodecPathMetadata(packageId, expressionIds, definitionIds, functionModules, blockNames, modules, packageFunctions, globalInitializers, definitionMembers, constructors, instanceInitializers, constructionRoles, omittedNominalLayouts, operandUseMetadata, resultLocalMetadata, functionReturnMetadata, expressionOperators, symbolAddresses, loweredGlobalInitializers, syntheticPackageInitializer)
    }

    internal fun decodeDebugSourceName(value: String): StdxCodecDebugMetadata? {
        val columns = value.split('|')
        if (columns.firstOrNull() != DEBUG_METADATA_PREFIX) return null
        return when (columns.getOrNull(1)) {
            "other" -> StdxCodecDebugMetadata(
                operation = columns.getOrNull(2)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no operation"),
                sourceCodeIdentifier = null,
                accurateEnvironmentObjectTypeId = null,
            )
            "debug" -> StdxCodecDebugMetadata(
                operation = columns.getOrNull(2)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no operation"),
                sourceCodeIdentifier = columns.getOrNull(3)?.let(::fromBase64)
                    ?: throw ChirSerializationException("Stdx codec Debug metadata has no source identifier"),
                accurateEnvironmentObjectTypeId = columns.getOrNull(4)?.toUIntOrNull(),
            )
            else -> throw ChirSerializationException("Stdx codec Debug metadata has an unknown kind")
        }
    }

    private fun base64(value: String): String = Base64.getUrlEncoder().withoutPadding()
        .encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun fromBase64(value: String): String = try {
        String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
    } catch (exception: IllegalArgumentException) {
        throw ChirSerializationException("Stdx codec metadata contains invalid base64", exception)
    }

    private fun encodeType(encoded: EncType, context: EncodeContext): StdxTypeUnion {
        val type = (encoded.ref as? ChirResolvedTypeRef)?.type
        val kind = when (type) {
            ChirPrimitiveType.INT8 -> CHIRTypeKind.INT8
            ChirPrimitiveType.INT16 -> CHIRTypeKind.INT16
            ChirPrimitiveType.INT32 -> CHIRTypeKind.INT32
            ChirPrimitiveType.INT64 -> CHIRTypeKind.INT64
            ChirPrimitiveType.INT_NATIVE -> CHIRTypeKind.INT_NATIVE
            ChirPrimitiveType.UINT8 -> CHIRTypeKind.UINT8
            ChirPrimitiveType.UINT16 -> CHIRTypeKind.UINT16
            ChirPrimitiveType.UINT32 -> CHIRTypeKind.UINT32
            ChirPrimitiveType.UINT64 -> CHIRTypeKind.UINT64
            ChirPrimitiveType.UINT_NATIVE -> CHIRTypeKind.UINT_NATIVE
            ChirPrimitiveType.FLOAT16 -> CHIRTypeKind.FLOAT16
            ChirPrimitiveType.FLOAT32 -> CHIRTypeKind.FLOAT32
            ChirPrimitiveType.FLOAT64 -> CHIRTypeKind.FLOAT64
            ChirPrimitiveType.RUNE -> CHIRTypeKind.RUNE
            ChirPrimitiveType.BOOL -> CHIRTypeKind.BOOLEAN
            ChirPrimitiveType.UNIT -> CHIRTypeKind.UNIT
            ChirPrimitiveType.NOTHING -> CHIRTypeKind.NOTHING
            ChirPrimitiveType.VOID -> CHIRTypeKind.VOID
            is ChirTupleType -> CHIRTypeKind.TUPLE
            is ChirStructType -> CHIRTypeKind.STRUCT
            is ChirEnumType -> CHIRTypeKind.ENUM
            is ChirFunctionType -> CHIRTypeKind.FUNC
            is ChirClassType -> CHIRTypeKind.CLASS
            is ChirRawArrayType -> CHIRTypeKind.RAWARRAY
            is ChirVArrayType -> CHIRTypeKind.VARRAY
            is ChirCPointerType -> CHIRTypeKind.C_POINTER
            ChirCStringType -> CHIRTypeKind.C_STRING
            is ChirGenericType, null -> CHIRTypeKind.GENERIC
            is ChirRefType -> CHIRTypeKind.REFTYPE
            is ChirBoxType -> CHIRTypeKind.BOXTYPE
            is ChirThisType -> CHIRTypeKind.THIS
            is ChirNamedType -> throw ChirSerializationException(
                "named type '${type.name}' has no Stdx CHIR type representation",
            )
        }
        val arguments = when (type) {
            is ChirTupleType -> type.elementTypes
            is ChirStructType -> type.typeArguments
            is ChirClassType -> type.typeArguments
            is ChirEnumType -> type.typeArguments
            is ChirFunctionType -> listOfNotNull(type.receiverType) + type.parameterTypes + type.returnType
            is ChirRawArrayType -> listOf(type.elementType)
            is ChirVArrayType -> listOf(type.elementType)
            is ChirCPointerType -> listOf(type.pointeeType)
            is ChirRefType -> listOf(type.referencedType)
            is ChirBoxType -> listOf(type.boxedType)
            else -> emptyList()
        }.map { context.typeIdOf(it).toLong() }.toLongArray()
        val base = TypeT().apply {
            this.kind = kind.toInt()
            this.argTys = arguments
        }
        val union = StdxTypeUnion()
        when (type) {
            is ChirRawArrayType -> {
                union.type = TypeElem.RawArrayType
                union.value = RawArrayTypeT().apply {
                    this.base = base
                    dims = type.dimensions.toLong()
                }
            }
            is ChirVArrayType -> {
                union.type = TypeElem.VArrayType
                union.value = VArrayTypeT().apply {
                    this.base = base
                    size = type.size
                }
            }
            is ChirFunctionType -> {
                union.type = TypeElem.FuncType
                union.value = FuncTypeT().apply {
                    this.base = base
                    isCfuncType = type.isCFunctionType
                    hasVarArg = type.hasVarArg
                }
            }
            is ChirGenericType, null -> {
                union.type = TypeElem.GenericType
                union.value = GenericTypeT().apply {
                    this.base = base
                    identifier = (type as? ChirGenericType)?.semanticIdentity ?: encoded.ref.renderName
                    srcCodeIdentifier = (type as? ChirGenericType)?.identifier ?: encoded.ref.renderName
                    upperBounds = (type as? ChirGenericType)?.upperBounds
                        ?.map { context.typeIdOf(it).toLong() }
                        ?.toLongArray()
                }
            }
            is ChirStructType, is ChirClassType, is ChirEnumType -> {
                union.type = TypeElem.CustomType
                union.value = CustomTypeT().apply {
                    this.base = base
                    customTypeDef = context.nominalDefinitionId(encoded.id).toLong()
                }
            }
            else -> {
                union.type = TypeElem.Type
                union.value = base
            }
        }
        return union
    }

    private fun encodeValue(
        encoded: EncValue,
        context: EncodeContext,
        groupIdsByFunction: Map<String, UInt>,
        importedParameterIds: Map<String, List<UInt>>,
    ): StdxValueUnion {
        val union = StdxValueUnion()
        fun value(
            type: ChirTypeRef,
            identifier: String,
            kind: Int,
            attributes: ULong = 0uL,
        ) = ValueT().apply {
            base = BaseT().apply { this.attributes = attributes.toLong() }
            this.type = context.typeIdOf(type).toLong()
            this.identifier = identifier
            this.kind = kind
        }
        fun globalValue(
            base: ValueT,
            sourceName: String,
            rawMangledName: String,
            packageName: String,
        ) = GlobalValueT().apply {
            this.base = base
            srcCodeIdentifier = sourceName
            this.rawMangledName = rawMangledName
            this.packageName = packageName
        }

        when (encoded.kind) {
            EncValueKind.Function -> {
                val function = checkNotNull(encoded.function)
                val functionType = context.wireFunctionType(function)
                val groupId = if (function.hasBody) {
                    groupIdsByFunction[function.semanticId.value]
                        ?: throw ChirSerializationException("function ${function.semanticId} has no Stdx BlockGroup id")
                } else {
                    0u
                }
                val attributes = attributesBits(function.attributes) or
                    (if (function.isStatic) OfficialStdxChirAttribute.STATIC.mask else 0uL) or
                    (if (function.isAbstract) OfficialStdxChirAttribute.ABSTRACT.mask else 0uL) or
                    (if (function.isImported) OfficialStdxChirAttribute.IMPORTED.mask else 0uL)
                val global = globalValue(
                    base = value(functionType, function.semanticId.value, ValueKind.FUNC, attributes),
                    sourceName = function.name,
                    rawMangledName = function.semanticId.value,
                    packageName = context.memberOwners[function.semanticId]?.typeDeclarationId?.packageName ?: context.packageName,
                )
                global.declaredParent = context.memberOwnerDefinitionId(function.semanticId).toLong()
                union.type = ValueElem.Function
                union.value = FunctionT().apply {
                    base = global
                    funcKind = when (context.memberOwners[function.semanticId]) {
                        is ChirClassDeclaration -> if (function.constructedTypeId != null) FuncKind.CLASS_CONSTRUCTOR else FuncKind.DEFAULT
                        is ChirStructDeclaration -> if (function.constructedTypeId != null) FuncKind.STRUCT_CONSTRUCTOR else FuncKind.DEFAULT
                        else -> FuncKind.DEFAULT
                    }
                    genericTypeParams = function.genericTypeParameters.map { context.typeIdOf(it).toLong() }.toLongArray()
                    body = groupId.toLong()
                    params = context.wireParameters(function).map { context.valueIdOf(it.semanticId.value).toLong() }.toLongArray()
                    retVal = functionReturnValueId(function, context).toLong()
                }
            }
            EncValueKind.Parameter -> {
                val parameter = checkNotNull(encoded.parameter)
                union.type = ValueElem.Parameter
                union.value = ParameterT().apply {
                    base = value(
                        parameter.type,
                        parameter.semanticId.value,
                        ValueKind.PARAMETER,
                        attributesBits(parameter.attributes) or (if (parameter.mutable) 1uL shl 10 else 0uL),
                    )
                    ownedFunc = context.valueIdOf(encoded.ownerFunctionSemanticId!!).toLong()
                    srcCodeIdentifier = parameter.name
                }
            }
            EncValueKind.Block -> {
                val block = checkNotNull(encoded.block)
                val owner = checkNotNull(encoded.ownerFunctionSemanticId)
                union.type = ValueElem.Block
                union.value = BlockT().apply {
                    base = value(unitType, block.semanticId.value, ValueKind.BLOCK)
                    parentGroup = groupIdsByFunction[owner]?.toLong()
                        ?: throw ChirSerializationException("block ${block.semanticId} has no owning Stdx BlockGroup")
                    exprs = (block.expressions.flatMap { context.wireExpressionIds(it).map { id -> id.toLong() } } +
                        block.terminator?.let { context.wireTerminatorIds(it).map { id -> id.toLong() } }.orEmpty()).toLongArray()
                    predecessors = context.predecessorIds(block).map { context.valueIdOf(it.value).toLong() }.toLongArray()
                }
            }
            EncValueKind.Local -> {
                val local = encoded.value as ChirLocalValue
                union.type = ValueElem.LocalVar
                union.value = LocalVarT().apply {
                    base = value(
                        local.type,
                        local.semanticId.value,
                        ValueKind.LOCALVAR,
                        attributesBits(local.attributes),
                    )
                    associatedExpr = local.associatedExpressionId?.let { context.exprIdOf(it.value).toLong() } ?: 0L
                    isRetVal = local.isReturnValue
                    srcCodeIdentifier = local.name
                }
            }
            EncValueKind.Constant -> return encodeConstant(encoded.value as ChirConstantValue, context, ::value)
            EncValueKind.Global -> {
                val global = encoded.value as ChirGlobalValue
                union.type = ValueElem.GlobalVar
                union.value = GlobalVarT().apply {
                    val declaration = context.globalDeclarations[global.semanticId]
                    base = globalValue(
                        value(global.type, global.semanticId.value, ValueKind.GLOBALVAR,
                            attributesBits(global.attributes) or (if (declaration?.mutable == true) 1uL shl 10 else 0uL) or
                                (if (declaration?.staticOwnerId != null) OfficialStdxChirAttribute.STATIC.mask else 0uL)),
                        global.name,
                        global.semanticId.value,
                        context.memberOwners[global.semanticId]?.typeDeclarationId?.packageName ?: encoded.moduleName.orEmpty(),
                    )
                    base.declaredParent = context.memberOwnerDefinitionId(global.semanticId).toLong()
                    initializer = context.initializerIds[global.semanticId]?.let { context.valueIdOf(it).toLong() } ?: 0L
                }
            }
            EncValueKind.ImportedFunction -> {
                val function = encoded.value as ChirImportedFunctionValue
                val functionType = function.type
                val base = value(
                    functionType,
                    function.semanticId.value,
                    ValueKind.FUNC,
                    attributesBits(function.attributes) or OfficialStdxChirAttribute.IMPORTED.mask,
                )
                union.type = ValueElem.Function
                union.value = FunctionT().apply {
                    this.base = globalValue(base, function.name, function.semanticId.value, encoded.moduleName.orEmpty())
                    funcKind = FuncKind.DEFAULT
                    params = importedParameterIds[function.semanticId.value].orEmpty().map { it.toLong() }.toLongArray()
                }
            }
            EncValueKind.ImportedVariable -> {
                val variable = encoded.value as ChirImportedVariableValue
                union.type = ValueElem.GlobalVar
                union.value = GlobalVarT().apply {
                    base = globalValue(
                        value(
                            variable.type,
                            variable.semanticId.value,
                            ValueKind.GLOBALVAR,
                            attributesBits(variable.attributes) or OfficialStdxChirAttribute.IMPORTED.mask or
                                (if (context.globalDeclarations[variable.semanticId]?.mutable == true) 1uL shl 10 else 0uL) or
                                (if (context.globalDeclarations[variable.semanticId]?.staticOwnerId != null) OfficialStdxChirAttribute.STATIC.mask else 0uL),
                        ),
                        variable.name,
                        variable.semanticId.value,
                        encoded.moduleName.orEmpty(),
                    )
                    base.declaredParent = context.memberOwnerDefinitionId(variable.semanticId).toLong()
                }
            }
        }
        return union
    }

    private fun encodeExpression(encoded: EncExpr, context: EncodeContext): StdxExpressionUnion {
        val node = encoded.node
        val union = StdxExpressionUnion()
        fun base(kind: UByte, operands: List<UInt>, resultType: ChirTypeRef? = null): ExpressionT =
            ExpressionT().apply {
                this.base = BaseT()
                this.kind = kind.toInt()
                this.operands = operands.map { it.toLong() }.toLongArray()
                owner = context.valueIdOf(encoded.parentBlockSemanticId).toLong()
                resultLocalVar = context.wireResult(node)
                    ?.let { context.valueIdOf(it.semanticId.value).toLong() } ?: 0L
                resultTy = resultType?.let { context.typeIdOf(it).toLong() } ?: 0L
            }
        fun wrap(tag: Byte, value: Any): StdxExpressionUnion = StdxExpressionUnion().apply {
            type = tag
            this.value = value
        }
        fun overflow(strategy: ChirOverflowStrategy): Int = when (strategy) {
            ChirOverflowStrategy.NOT_APPLICABLE -> OverflowStrategy.NA.toInt()
            ChirOverflowStrategy.WRAPPING -> OverflowStrategy.WRAPPING.toInt()
            ChirOverflowStrategy.THROWING -> OverflowStrategy.THROWING.toInt()
            ChirOverflowStrategy.SATURATING -> OverflowStrategy.SATURATING.toInt()
            ChirOverflowStrategy.CHECKED -> throw ChirSerializationException(
                "Stdx CHIR has no CHECKED overflow strategy",
            )
        }

        return when (node) {
            is ChirUnaryExpression -> {
                val operator = ChirUnaryOperator.parse(node.operator)
                    ?: throw ChirSerializationException("unsupported unary operator '${node.operator}'")
                val kind = when (operator) {
                    ChirUnaryOperator.INT_NEG, ChirUnaryOperator.FLOAT_NEG -> CHIRExprKind.Neg
                    ChirUnaryOperator.LOGICAL_NOT -> CHIRExprKind.Not
                    ChirUnaryOperator.BIT_NOT -> CHIRExprKind.BitNot
                    ChirUnaryOperator.IDENTITY -> throw ChirSerializationException(
                        "Stdx CHIR has no identity unary expression kind",
                    )
                }
                val expression = base(kind, listOf(context.valueIdOf(node.operand.semanticId.value)), node.resultType)
                wrap(
                    ExpressionElem.UnaryExpressionBase,
                    UnaryExpressionBaseT().apply {
                        this.base = expression
                        overflowStrategy = overflow(node.overflowStrategy)
                    },
                )
            }
            is ChirBinaryExpression -> {
                val operator = ChirBinaryOperator.parse(node.operator)
                    ?: throw ChirSerializationException("unsupported binary operator '${node.operator}'")
                val leftType = (node.left.type as? ChirResolvedTypeRef)?.type
                val rightType = (node.right.type as? ChirResolvedTypeRef)?.type
                if (operator in setOf(ChirBinaryOperator.SHIFT_LEFT, ChirBinaryOperator.SIGNED_SHIFT_RIGHT, ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT)) {
                    if (leftType !in signedIntegerTypes && leftType !in unsignedIntegerTypes || rightType != ChirPrimitiveType.INT64) {
                        throw ChirSerializationException("Stdx shift requires an integer operand and Int64 shift count")
                    }
                    if (operator == ChirBinaryOperator.SIGNED_SHIFT_RIGHT && leftType !in signedIntegerTypes ||
                        operator == ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT && leftType !in unsignedIntegerTypes) {
                        throw ChirSerializationException("Stdx right shift opcode disagrees with operand signedness; use an explicit type conversion")
                    }
                }
                val kind = binaryKind(operator)
                val expression = base(
                    kind,
                    listOf(context.valueIdOf(node.left.semanticId.value), context.valueIdOf(node.right.semanticId.value)),
                    node.resultType,
                )
                wrap(
                    ExpressionElem.BinaryExpressionBase,
                    BinaryExpressionBaseT().apply {
                        this.base = expression
                        overflowStrategy = overflow(node.overflowStrategy)
                    },
                )
            }
            is ChirGlobalInitializeExpression -> {
                val declaration = context.globalDeclarations[node.target]
                    ?: throw ChirSerializationException("initialization target has no global storage declaration: " + node.target.value)
                if (declaration.initializer != null || declaration.type != node.value.type ||
                    context.chirPackage.members.importedVariables.any { it.semanticId == node.target }) {
                    throw ChirSerializationException("invalid global initialization target: " + node.target.value)
                }
                // The official operation is a Store. Codec metadata preserves its declaration-initialization role.
                wrap(ExpressionElem.Expression, base(CHIRExprKind.Store,
                    listOf(context.valueIdOf(node.value.semanticId.value), context.valueIdOf(node.target.value))))
            }
            is SymbolAddressGlobalStep -> {
                val global = context.globalValue(node.target)
                val expression = base(CHIRExprKind.Intrinsic, listOf(context.valueIdOf(global.semanticId.value)), node.result.type)
                wrap(ExpressionElem.IntrinsicBase, IntrinsicBaseT().apply {
                    this.base = FuncCallT().apply { this.base = expression; instantiatedTypeArgs = longArrayOf() }
                    intrinsicKind = ChirIntrinsicKind.INOUT_PARAM.schemaCode.toInt()
                })
            }
            is AggregateConstantStep -> wrap(ExpressionElem.Expression, base(
                if ((node.result.type as ChirResolvedTypeRef).type is ChirVArrayType) CHIRExprKind.VArrayExpr else CHIRExprKind.Tuple,
                node.elements.map { context.valueIdOf(it.semanticId.value) }, node.result.type,
            ))
            is ConstructorApplyStep -> {
                val operands = listOf(context.valueIdOf(node.constructor.value), context.valueIdOf(node.receiver.semanticId.value)) +
                    node.arguments.map { context.valueIdOf(it.semanticId.value) }
                wrap(ExpressionElem.ApplyBase, ApplyBaseT().apply {
                    this.base = FuncCallT().apply {
                        this.base = base(CHIRExprKind.Apply, operands, unitType)
                        objType = context.typeIdOf(node.receiver.type).toLong()
                        instantiatedTypeArgs = longArrayOf()
                    }
                    isSuperCall = node.superCall
                })
            }
            is ConstructorCastStep -> wrap(ExpressionElem.Expression,
                base(CHIRExprKind.StaticCast, listOf(context.valueIdOf(node.receiver.semanticId.value)), node.result.type))
            is ChirObjectAllocateExpression -> {
                val storage = context.storageValue(node.semanticId)
                val target = (storage.type as ChirResolvedTypeRef).type as ChirRefType
                wrap(ExpressionElem.AllocateBase, AllocateBaseT().apply {
                    this.base = base(CHIRExprKind.Allocate, emptyList(), storage.type)
                    allocatedType = context.typeIdOf(target.referencedType).toLong()
                })
            }
            is ChirObjectConstructExpression -> {
                val storage = context.storageValue(node.allocation)
                val kind = if ((node.resultType as? ChirResolvedTypeRef)?.type is ChirRefType) CHIRExprKind.StaticCast else CHIRExprKind.Load
                wrap(ExpressionElem.Expression, base(kind, listOf(context.valueIdOf(storage.semanticId.value)), node.resultType))
            }
            is ChirInstanceInitializeExpression -> {
                val function = context.functionForBlock(encoded.parentBlockSemanticId)
                val receiver = context.constructorReceiver(function)
                    ?: throw ChirSerializationException("instance initializer is not inside a constructor")
                val owner = context.memberOwners[function.semanticId]
                    ?: throw ChirSerializationException("constructor has no declared owner")
                val field = owner.effectiveMemberDeclarations().filterIsInstance<ChirVariableDeclaration>()
                    .singleOrNull { it.semanticId == node.target && it.staticOwnerId == null }
                    ?: throw ChirSerializationException("instance initializer has no directly owned field")
                if (field.type != node.value.type || field.initializer != null ||
                    owner.effectiveMemberDeclarations().filterIsInstance<ChirVariableDeclaration>()
                        .count { it.name == field.name && it.staticOwnerId == null } != 1) {
                    throw ChirSerializationException("instance initializer has incompatible or ambiguous field")
                }
                wrap(ExpressionElem.StoreElementByName, StoreElementByNameT().apply {
                    this.base = base(CHIRExprKind.StoreElementByName,
                        listOf(context.valueIdOf(node.value.semanticId.value), context.valueIdOf(receiver.semanticId.value)), unitType)
                    fieldNames = arrayOf(field.name)
                })
            }
            is ChirMemoryExpression -> encodeMemoryExpression(node, encoded, context, ::base, ::wrap)
            is ChirCallExpression -> {
                val operands = if (node.virtualMethodContext == null) {
                    if (node.dispatchReceiver != null) {
                        throw ChirSerializationException("direct APPLY ${node.semanticId} has a dispatch receiver")
                    }
                    listOf(node.callee) + node.arguments
                } else {
                    listOf(
                        node.callee,
                        node.dispatchReceiver ?: throw ChirSerializationException(
                            "virtual INVOKE ${node.semanticId} has no dispatch receiver",
                        ),
                    ) + node.arguments
                }
                val kind = if (node.virtualMethodContext == null) CHIRExprKind.Apply else CHIRExprKind.Invoke
                val expression = base(kind, operands.map { context.valueIdOf(it.semanticId.value) }, node.resultType)
                val funcCall = FuncCallT().apply {
                    this.base = expression
                    instantiatedTypeArgs = node.instantiatedTypeArguments
                        .map { context.typeIdOf(it).toLong() }
                        .toLongArray()
                    objType = node.thisType?.let { context.typeIdOf(it).toLong() } ?: 0L
                }
                if (node.virtualMethodContext == null) {
                    wrap(
                        ExpressionElem.ApplyBase,
                        ApplyBaseT().apply { this.base = funcCall; isSuperCall = node.isSuperCall },
                    )
                } else {
                    wrap(
                        ExpressionElem.InvokeBase,
                        InvokeBaseT().apply {
                            this.base = funcCall
                            overflowStrategy = OverflowStrategy.NA.toInt()
                        },
                    )
                }
            }
            is ChirTupleExpression -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Tuple, node.elements.map { context.valueIdOf(it.semanticId.value) }, node.resultType),
            )
            is ChirFieldExpression -> {
                val expression = base(CHIRExprKind.Field, listOf(context.valueIdOf(node.base.semanticId.value)), node.resultType)
                wrap(
                    ExpressionElem.Field,
                    FieldT().apply {
                        this.base = expression
                        path = node.path.map { it.toLong() }.toLongArray()
                    },
                )
            }
            is ChirConstantExpression -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Constant, listOf(context.valueIdOf(node.value.semanticId.value)), node.resultType),
            )
            is ChirOtherExpression -> encodeOtherExpression(node, context, ::base, ::wrap)
            is ChirBranchTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Goto, listOf(context.valueIdOf(node.targetBlockId.value))),
            )
            is ChirConditionalBranchTerminator -> {
                val expression = base(
                    CHIRExprKind.Branch,
                    listOf(
                        context.valueIdOf(node.condition.semanticId.value),
                        context.valueIdOf(node.trueTargetBlockId.value),
                        context.valueIdOf(node.falseTargetBlockId.value),
                    ),
                )
                wrap(ExpressionElem.Branch, BranchT().apply { this.base = expression })
            }
            is ChirReturnTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Exit, emptyList()),
            )
            is ChirThrowTerminator -> wrap(
                ExpressionElem.Expression,
                base(
                    CHIRExprKind.RaiseException,
                    listOfNotNull(
                        context.valueIdOf(node.exceptionValue.semanticId.value),
                        node.unwindTargetBlockId?.let { context.valueIdOf(it.value) },
                    ),
                ),
            )
            is ChirUnwindTerminator -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.Goto, listOf(context.valueIdOf(node.targetBlockId.value))),
            )
            else -> throw ChirSerializationException("unsupported Stdx CHIR expression node ${node::class.qualifiedName}")
        }
    }

    private fun binaryKind(operator: ChirBinaryOperator): UByte = when (operator) {
        ChirBinaryOperator.ADD -> CHIRExprKind.Add
        ChirBinaryOperator.SUB -> CHIRExprKind.Sub
        ChirBinaryOperator.MUL -> CHIRExprKind.Mul
        ChirBinaryOperator.POWER -> CHIRExprKind.Exp
        ChirBinaryOperator.SIGNED_DIV, ChirBinaryOperator.UNSIGNED_DIV -> CHIRExprKind.Div
        ChirBinaryOperator.SIGNED_REM, ChirBinaryOperator.UNSIGNED_REM -> CHIRExprKind.Mod
        ChirBinaryOperator.SHIFT_LEFT -> CHIRExprKind.LShift
        ChirBinaryOperator.SIGNED_SHIFT_RIGHT, ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT -> CHIRExprKind.RShift
        ChirBinaryOperator.BIT_AND -> CHIRExprKind.BitAnd
        ChirBinaryOperator.BIT_OR -> CHIRExprKind.BitOr
        ChirBinaryOperator.BIT_XOR -> CHIRExprKind.BitXor
        ChirBinaryOperator.EQUAL, ChirBinaryOperator.FLOAT_EQUAL -> CHIRExprKind.Equal
        ChirBinaryOperator.NOT_EQUAL, ChirBinaryOperator.FLOAT_NOT_EQUAL -> CHIRExprKind.NotEqual
        ChirBinaryOperator.SIGNED_LESS, ChirBinaryOperator.UNSIGNED_LESS, ChirBinaryOperator.FLOAT_LESS -> CHIRExprKind.LT
        ChirBinaryOperator.SIGNED_LESS_OR_EQUAL, ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL,
        ChirBinaryOperator.FLOAT_LESS_OR_EQUAL,
        -> CHIRExprKind.LE
        ChirBinaryOperator.SIGNED_GREATER, ChirBinaryOperator.UNSIGNED_GREATER, ChirBinaryOperator.FLOAT_GREATER -> CHIRExprKind.GT
        ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL, ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL,
        ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL,
        -> CHIRExprKind.GE
    }

    private fun encodeMemoryExpression(
        node: ChirMemoryExpression,
        encoded: EncExpr,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion {
        val operation = ChirMemoryOperation.parse(node.operation)
            ?: throw ChirSerializationException("unsupported memory operation '${node.operation}'")
        val resultType = node.resultType
        val address = node.address?.let { context.valueIdOf(it.semanticId.value) }
        val value = node.value?.let { context.valueIdOf(it.semanticId.value) }
        if (operation == ChirMemoryOperation.ALLOCA) {
            val count = node.address as? ChirConstantValue
            if (node.value != null || count?.literal != "1") {
                throw ChirSerializationException(
                    "Stdx CHIR Allocate cannot encode alloca ${node.semanticId} with a non-unit element count",
                )
            }
        }
        val operands = when (operation) {
            ChirMemoryOperation.ALLOCA -> emptyList()
            ChirMemoryOperation.STORE,
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME,
            -> listOfNotNull(value, address)
            else -> listOfNotNull(address, value)
        }
        val expressionKind = when (operation) {
            ChirMemoryOperation.LOAD -> CHIRExprKind.Load
            ChirMemoryOperation.STORE -> CHIRExprKind.Store
            ChirMemoryOperation.ALLOCA -> CHIRExprKind.Allocate
            ChirMemoryOperation.GET_ELEMENT_PTR,
            ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
            -> CHIRExprKind.GetElementRef
            ChirMemoryOperation.GET_ELEMENT_BY_NAME -> CHIRExprKind.GetElementByName
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> CHIRExprKind.StoreElementByName
        }
        val expression = base(expressionKind, operands, resultType)
        return when (operation) {
            ChirMemoryOperation.ALLOCA -> {
                val allocatedType = (resultType as? ChirResolvedTypeRef)?.type.let { type ->
                    (type as? ChirRefType)?.referencedType ?: resultType
                } ?: node.resultLocalValue?.type
                    ?: throw ChirSerializationException("alloca ${node.semanticId} has no allocated type")
                wrap(
                    ExpressionElem.AllocateBase,
                    AllocateBaseT().apply {
                        this.base = expression
                        this.allocatedType = context.typeIdOf(allocatedType).toLong()
                    },
                )
            }
            ChirMemoryOperation.GET_ELEMENT_PTR,
            ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS,
            -> wrap(
                ExpressionElem.GetElementRef,
                GetElementRefT().apply {
                    this.base = expression
                    path = longArrayOf()
                },
            )
            ChirMemoryOperation.GET_ELEMENT_BY_NAME -> wrap(
                ExpressionElem.GetElementByName,
                GetElementByNameT().apply {
                    this.base = expression
                    fieldNames = node.memberNames.toTypedArray()
                },
            )
            ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> wrap(
                ExpressionElem.StoreElementByName,
                StoreElementByNameT().apply {
                    this.base = expression
                    fieldNames = node.memberNames.toTypedArray()
                },
            )
            ChirMemoryOperation.LOAD,
            ChirMemoryOperation.STORE,
            -> wrap(ExpressionElem.Expression, expression)
        }
    }

    private fun encodeOtherExpression(
        node: ChirOtherExpression,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion {
        val operands = node.operands.map { context.valueIdOf(it.semanticId.value) }
        if (node.debugMetadata != null) {
            val expression = base(CHIRExprKind.Debug, operands, node.resultType)
            val metadata = DEBUG_METADATA_PREFIX + "|debug|" + base64(node.operation) + "|" +
                base64(node.debugMetadata.sourceCodeIdentifier) + "|" +
                (node.debugMetadata.accurateEnvironmentObjectType?.let { context.typeIdOf(it).toString() } ?: "0")
            return wrap(
                ExpressionElem.Debug,
                DebugT().apply {
                    this.base = expression
                    srcCodeName = metadata
                },
            )
        }
        node.intrinsicKind?.let { intrinsicKind ->
            val expression = base(CHIRExprKind.Intrinsic, operands, node.resultType)
            val call = FuncCallT().apply {
                this.base = expression
                instantiatedTypeArgs = node.intrinsicTypeArguments.map { context.typeIdOf(it).toLong() }.toLongArray()
            }
            return wrap(
                ExpressionElem.IntrinsicBase,
                IntrinsicBaseT().apply {
                    this.base = call
                    this.intrinsicKind = intrinsicKind.schemaCode.toInt()
                },
            )
        }
        val operation = ChirOtherOperation.parse(node.operation)
            ?: throw ChirSerializationException("unsupported other operation '${node.operation}'")
        return when (operation) {
            ChirOtherOperation.RAW_ARRAY_ALLOCATE -> {
                val resultType = node.resultType ?: node.resultLocalValue?.type
                    ?: throw ChirSerializationException("raw array allocation ${node.semanticId} has no result type")
                val rawArrayType = when (val result = (resultType as? ChirResolvedTypeRef)?.type) {
                    is ChirRawArrayType -> result
                    is ChirRefType -> result.referencedType.typeOrNull() as? ChirRawArrayType
                    else -> null
                } ?: throw ChirSerializationException("raw array allocation ${node.semanticId} has no raw array type")
                val expression = base(CHIRExprKind.RawArrayAllocate, operands, resultType)
                wrap(
                    ExpressionElem.RawArrayAllocateBase,
                    RawArrayAllocateBaseT().apply {
                        this.base = expression
                        elementType = context.typeIdOf(rawArrayType.elementType).toLong()
                    },
                )
            }
            ChirOtherOperation.RAW_ARRAY_LITERAL_INIT -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.RawArrayLiteralInit, operands, node.resultType),
            )
            ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE -> wrap(
                ExpressionElem.Expression,
                base(CHIRExprKind.RawArrayInitByValue, operands, node.resultType),
            )
            ChirOtherOperation.CANGJIE_TYPE_CAST_NA,
            ChirOtherOperation.CANGJIE_TYPE_CAST_WRAPPING,
            ChirOtherOperation.CANGJIE_TYPE_CAST_THROWING,
            ChirOtherOperation.CANGJIE_TYPE_CAST_SATURATING,
            -> {
                val strategy = node.operation.let { ChirOtherOperation.parse(it)?.typeCastOverflowStrategy }
                    ?: throw ChirSerializationException("type cast ${node.semanticId} has no overflow strategy")
                val expression = base(CHIRExprKind.NumericCast, operands, node.resultType)
                wrap(
                    ExpressionElem.NumericCastBase,
                    NumericCastBaseT().apply {
                        this.base = expression
                        overflowStrategy = when (strategy) {
                            ChirOverflowStrategy.NOT_APPLICABLE -> OverflowStrategy.NA.toInt()
                            ChirOverflowStrategy.WRAPPING -> OverflowStrategy.WRAPPING.toInt()
                            ChirOverflowStrategy.THROWING -> OverflowStrategy.THROWING.toInt()
                            ChirOverflowStrategy.SATURATING -> OverflowStrategy.SATURATING.toInt()
                            ChirOverflowStrategy.CHECKED -> throw ChirSerializationException(
                                "Stdx CHIR has no CHECKED overflow strategy",
                            )
                        }
                    },
                )
            }
            ChirOtherOperation.CANGJIE_TYPE_CAST_CHECKED -> encodeInternalOther(node, context, base, wrap)
            else -> encodeInternalOther(node, context, base, wrap)
        }
    }

    private fun encodeInternalOther(
        node: ChirOtherExpression,
        context: EncodeContext,
        base: ExpressionBaseEncoder,
        wrap: ExpressionUnionEncoder,
    ): StdxExpressionUnion = wrap(
        ExpressionElem.Debug,
        DebugT().apply {
            this.base = base(
                CHIRExprKind.Debug,
                node.operands.map { context.valueIdOf(it.semanticId.value) },
                node.resultType,
            )
            srcCodeName = "$DEBUG_METADATA_PREFIX|other|${base64(node.operation)}"
        },
    )

    private fun encodeConstant(
        constant: ChirConstantValue,
        context: EncodeContext,
        createValue: (ChirTypeRef, String, Int, ULong) -> ValueT,
    ): StdxValueUnion {
        val type = constant.type
        val base = createValue(type, constant.semanticId.value, ValueKind.LITERAL, attributesBits(constant.attributes))
        val literal = LiteralValueT().apply { this.base = base }
        val union = StdxValueUnion()
        val payload = constant.constant
        when {
            type == unitType && payload == ChirConstant.Zero && constant.constantKind != ChirConstantKind.NULL -> {
                literal.literalKind = ConstantValueKind.UNIT
                union.type = ValueElem.UnitLiteral
                union.value = UnitLiteralT().apply { this.base = literal }
            }
            payload == ChirConstant.Zero || payload == ChirConstant.Null || constant.constantKind == ChirConstantKind.NULL -> {
                literal.literalKind = ConstantValueKind.NULL
                union.type = ValueElem.NullLiteral
                union.value = NullLiteralT().apply { this.base = literal }
            }
            type == unitType && constant.literal == "unit" -> {
                literal.literalKind = ConstantValueKind.UNIT
                union.type = ValueElem.UnitLiteral
                union.value = UnitLiteralT().apply { this.base = literal }
            }
            payload is ChirConstant.Bool -> {
                literal.literalKind = ConstantValueKind.BOOL
                union.type = ValueElem.BoolLiteral
                union.value = BoolLiteralT().apply { this.base = literal; setVal(payload.value) }
            }
            payload is ChirConstant.Integer -> {
                val primitive = (type as? ChirResolvedTypeRef)?.type
                val signed = primitive in signedIntegerTypes
                val width = when (primitive) {
                    ChirPrimitiveType.INT8, ChirPrimitiveType.UINT8 -> 8
                    ChirPrimitiveType.INT16, ChirPrimitiveType.UINT16 -> 16
                    ChirPrimitiveType.INT32, ChirPrimitiveType.UINT32 -> 32
                    ChirPrimitiveType.INT64, ChirPrimitiveType.UINT64, ChirPrimitiveType.INT_NATIVE, ChirPrimitiveType.UINT_NATIVE -> 64
                    else -> throw ChirSerializationException("typed integer has non-integer type ${type.renderName}")
                }
                if ((signed && payload.value.bitLength() >= width) ||
                    (!signed && (payload.value.signum() < 0 || payload.value.bitLength() > width))) {
                    throw ChirSerializationException("typed integer outside declared type range: ${type.renderName}")
                }
                literal.literalKind = ConstantValueKind.INT
                union.type = ValueElem.IntLiteral
                union.value = IntLiteralT().apply { this.base = literal; setVal(payload.value.toLong()) }
            }
            payload is ChirConstant.Float16 || payload is ChirConstant.Float32 || payload is ChirConstant.Float64 -> {
                val number = when (payload) {
                    is ChirConstant.Float16 -> java.lang.Float.float16ToFloat(payload.rawBits.toShort()).toDouble()
                    is ChirConstant.Float32 -> Float.fromBits(payload.rawBits).toDouble()
                    is ChirConstant.Float64 -> Double.fromBits(payload.rawBits)
                    else -> error("not a floating constant")
                }
                literal.literalKind = ConstantValueKind.FLOAT
                union.type = ValueElem.FloatLiteral
                union.value = FloatLiteralT().apply { this.base = literal; setVal(number) }
            }
            payload is ChirConstant.Rune -> {
                literal.literalKind = ConstantValueKind.RUNE
                union.type = ValueElem.RuneLiteral
                union.value = RuneLiteralT().apply { this.base = literal; setVal(payload.codePoint.toLong()) }
            }
            payload is ChirConstant.Text -> {
                literal.literalKind = ConstantValueKind.STRING
                union.type = ValueElem.StringLiteral
                union.value = StringLiteralT().apply { this.base = literal; setVal(payload.value) }
            }
            payload !is ChirConstant.LegacyText -> throw ChirSerializationException("Stdx does not encode constant payload ${payload::class.simpleName}")
            type == booleanType -> {
                val value = when (constant.literal) {
                    "1", "true" -> true
                    "0", "false" -> false
                    else -> throw ChirSerializationException("unsupported Bool literal '${constant.literal}'")
                }
                literal.literalKind = ConstantValueKind.BOOL
                union.type = ValueElem.BoolLiteral
                union.value = BoolLiteralT().apply { this.base = literal; setVal(value) }
            }
            (type as? ChirResolvedTypeRef)?.type == ChirCStringType -> {
                literal.literalKind = ConstantValueKind.STRING
                union.type = ValueElem.StringLiteral
                union.value = StringLiteralT().apply { this.base = literal; setVal(constant.literal) }
            }
            (type as? ChirResolvedTypeRef)?.type in floatingLiteralTypes -> {
                literal.literalKind = ConstantValueKind.FLOAT
                union.type = ValueElem.FloatLiteral
                union.value = FloatLiteralT().apply {
                    this.base = literal
                    val parsed = constant.literal.toDoubleOrNull()
                        ?: throw ChirSerializationException("unsupported floating-point literal '${constant.literal}'")
                    setVal(parsed)
                }
            }
            (type as? ChirResolvedTypeRef)?.type == ChirPrimitiveType.RUNE -> {
                literal.literalKind = ConstantValueKind.RUNE
                union.type = ValueElem.RuneLiteral
                union.value = RuneLiteralT().apply {
                    this.base = literal
                    setVal(
                        constant.literal.toUIntOrNull()?.toLong()
                            ?: throw ChirSerializationException("unsupported rune literal '${constant.literal}'"),
                    )
                }
            }
            else -> {
                literal.literalKind = ConstantValueKind.INT
                union.type = ValueElem.IntLiteral
                union.value = IntLiteralT().apply {
                    this.base = literal
                    setVal(
                        constant.literal.toULongOrNull()?.toLong()
                            ?: throw ChirSerializationException("unsupported integer literal '${constant.literal}'"),
                    )
                }
            }
        }
        return union
    }

    private fun encodeBlockGroup(
        functionValue: EncValue,
        context: EncodeContext,
    ): StdxValueUnion {
        val function = checkNotNull(functionValue.function)
        val entryBlockId = function.entryBlockId
            ?: throw ChirSerializationException("bodyful function ${function.semanticId} has no entry block")
        val unitTypeId = context.typeIdOf(unitType)
        val base = ValueT().apply {
            this.base = BaseT()
            type = unitTypeId.toLong()
            identifier = "${function.semanticId.value}:block-group"
            kind = ValueKind.BLOCK_GROUP
        }
        val group = BlockGroupT().apply {
            this.base = base
            entryBlock = context.valueIdOf(entryBlockId.value).toLong()
            blocks = function.blocks.map { context.valueIdOf(it.semanticId.value).toLong() }.toLongArray()
            ownedFunc = functionValue.id.toLong()
        }
        return StdxValueUnion().apply {
            type = ValueElem.BlockGroup
            value = group
        }
    }

    private fun functionReturnValueId(function: ChirFunctionDeclaration, context: EncodeContext): UInt {
        if (!function.hasBody) return 0u
        val returns = function.blocks.mapNotNull { block ->
            (block.terminator as? ChirReturnTerminator)?.returnValue
        }.distinctBy { it.semanticId }
        if (returns.size > 1) {
            throw ChirSerializationException(
                "Stdx CHIR Function.retVal cannot encode distinct return values in ${function.semanticId}",
            )
        }
        return returns.singleOrNull()?.let { context.valueIdOf(it.semanticId.value) } ?: 0u
    }

    private fun encodeImportedParameter(
        function: EncValue,
        index: Int,
        type: ChirTypeRef,
        context: EncodeContext,
    ): StdxValueUnion {
        val ownerId = function.id.toLong()
        val valueTable = ValueT().apply {
            base = BaseT()
            this.type = context.typeIdOf(type).toLong()
            identifier = "${function.value!!.semanticId.value}:parameter:$index"
            kind = ValueKind.PARAMETER
        }
        return StdxValueUnion().apply {
            this.type = ValueElem.Parameter
            this.value = ParameterT().apply {
                base = valueTable
                ownedFunc = ownerId
                srcCodeIdentifier = ""
            }
        }
    }

    private fun encodeDefinition(nominal: EncNominalType, context: EncodeContext): StdxDefinitionUnion {
        val type = nominal.type
        val declarationId = when (type) {
            is ChirStructType -> type.declarationId
            is ChirClassType -> type.declarationId
            is ChirEnumType -> type.declarationId
            else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
        }
        val declaration = context.nominalDeclarations[declarationId]
            ?: throw ChirSerializationException("nominal type ${declarationId.qualifiedName} has no declaration record")
        val declaredMembers = declaration.effectiveMemberDeclarations()
        val fields = declaredMembers.filterIsInstance<ChirVariableDeclaration>().filter { it.staticOwnerId == null }
        val staticFields = declaredMembers.filterIsInstance<ChirVariableDeclaration>().filter { it.staticOwnerId != null }
        if (declaredMembers.any { it !is ChirVariableDeclaration && it !is ChirFunctionDeclaration }) {
            throw ChirSerializationException("unsupported member declaration in " + declaration.semanticId.value)
        }
        if (fields.any { it.initializer != null }) throw ChirSerializationException("instance field initializer requires constructor lowering")
        val registeredFunctionIds = context.values.asSequence()
            .filter { it.kind == EncValueKind.Function }
            .mapNotNull { it.function?.semanticId?.value }
            .toSet()
        val methods = declaredMembers.filterIsInstance<ChirFunctionDeclaration>()
            .onEach { if (it.semanticId.value !in registeredFunctionIds) throw ChirSerializationException("missing member function registration") }
            .map { context.valueIdOf(it.semanticId.value).toLong() }
            .toLongArray()
        val customType = CustomTypeDefT().apply {
            base = BaseT().apply { attributes = (attributesBits(declaration.attributes) or
                (if (declaration in context.chirPackage.importedTypeDefinitions) OfficialStdxChirAttribute.IMPORTED.mask else 0uL)).toLong() }
            kind = when (type) {
                is ChirStructType -> CustomDefKind.STRUCT
                is ChirClassType -> CustomDefKind.CLASS
                is ChirEnumType -> CustomDefKind.ENUM
                else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
            }
            customTypeDefId = nominal.definitionId.toLong()
            srcCodeIdentifier = declarationId.declarationName
            identifier = declaration?.semanticId?.value ?: declarationId.qualifiedName
            packageName = declarationId.packageName
            this.type = nominal.typeId.toLong()
            this.methods = methods
            staticMemberVars = staticFields.map { context.valueIdOf(it.semanticId.value).toLong() }.toLongArray()
            instanceMemberVars = fields.map { field ->
                MemberVarInfoT().apply {
                    name = field.name
                    rawMangledName = field.semanticId.value
                    this.type = context.typeIdOf(field.type).toLong()
                    attributes = (attributesBits(field.attributes) or (if (field.mutable) 1uL shl 10 else 0uL)).toLong()
                    outerDef = nominal.definitionId.toLong()
                }
            }.toTypedArray()
            implementedInterfaces = (declaration as? ChirClassDeclaration)
                ?.implementedTypes
                ?.ifEmpty { (type as? ChirClassType)?.superTypes?.drop(1).orEmpty() }
                ?.map { context.typeIdOf(it).toLong() }
                ?.toLongArray()
        }
        val union = StdxDefinitionUnion()
        when (type) {
            is ChirStructType -> {
                union.type = CustomTypeDefElem.StructDef
                union.value = StructDefT().apply { base = customType }
            }
            is ChirClassType -> {
                val classDeclaration = declaration as? ChirClassDeclaration
                union.type = CustomTypeDefElem.ClassDef
                union.value = ClassDefT().apply {
                    base = customType
                    isClass = classDeclaration?.isInterface != true
                    isAnnotation = false
                    superClass = classDeclaration?.superTypes?.firstOrNull()?.let { context.typeIdOf(it).toLong() }
                        ?: (type as? ChirClassType)?.superTypes?.firstOrNull()?.let { context.typeIdOf(it).toLong() }
                        ?: 0L
                }
            }
            is ChirEnumType -> {
                val enumDeclaration = declaration as? ChirEnumDeclaration
                val enumCases = enumDeclaration?.caseTypes ?: type.cases
                union.type = CustomTypeDefElem.EnumDef
                union.value = EnumDefT().apply {
                    base = customType
                    ctors = enumCases.mapIndexed { index, case ->
                        EnumCtorInfoT().apply {
                            srcCodeName = case.name
                            mangledName = "${declarationId.qualifiedName}::${case.name}"
                            funcType = context.enumConstructorTypeId(nominal.definitionId, index).toLong()
                        }
                    }.toTypedArray()
                    nonExhaustive = type.nonExhaustive
                }
            }
            else -> throw ChirSerializationException("unsupported nominal type ${type::class.simpleName}")
        }
        return union
    }

    private fun attributesBits(attributes: Set<ChirAttribute>): ULong {
        val rawAttributes = attributes.filterIsInstance<ChirStringAttribute>()
            .filter { it.key == OFFICIAL_CHIR_ATTRIBUTE_BITS }
        if (rawAttributes.size > 1) {
            throw ChirSerializationException("CHIR attributes contain multiple official bitsets")
        }
        val rawAttribute = rawAttributes.singleOrNull()
        var bits = rawAttribute?.value?.toULongOrNull()
            ?: if (rawAttribute == null) 0uL else throw ChirSerializationException(
                "official CHIR attribute bitset is not an unsigned integer",
            )
        attributes.filterIsInstance<ChirBooleanAttribute>().forEach { attribute ->
            if (!attribute.enabled) return@forEach
            bits = bits or when (attribute.key) {
                "static" -> OfficialStdxChirAttribute.STATIC.mask
                "abstract" -> OfficialStdxChirAttribute.ABSTRACT.mask
                "imported" -> OfficialStdxChirAttribute.IMPORTED.mask
                "mutable" -> 1uL shl 10
                "public" -> 1uL shl 1
                "private" -> 1uL shl 2
                "protected" -> 1uL shl 3
                else -> 0uL
            }
        }
        return bits
    }

    private const val OFFICIAL_CHIR_ATTRIBUTE_BITS = "official.chir.attribute-bits"

    private fun ChirTypeRef.typeOrNull(): ChirType? = (this as? ChirResolvedTypeRef)?.type

    private data class EncType(
        val id: UInt,
        val ref: ChirTypeRef,
        val enumConstructorOwnerTypeId: UInt? = null,
    )

    private data class EncNominalType(
        val definitionId: UInt,
        val typeId: UInt,
        val type: ChirType,
    )

    /**
     * 序列化阶段登记的值节点分类。
     */
    private enum class EncValueKind {
        Function,
        Parameter,
        Block,
        Local,
        Constant,
        Global,
        ImportedFunction,
        ImportedVariable,
    }
    /**
     * 序列化阶段登记的值节点及其所属上下文。
     */
    private data class EncValue(
        /**
         * FlatBuffers 值表中的本地编号。
         */
        val id: UInt,

        /**
         * 值节点编码分类。
         */
        val kind: EncValueKind,

        /**
         * 所属模块语义标识。
         */
        val moduleSemanticId: String? = null,

        /**
         * 所属模块名称。
         */
        val moduleName: String? = null,

        /**
         * 所属函数语义标识。
         */
        val ownerFunctionSemanticId: String? = null,

        /**
         * 函数值对应的 CHIR 函数声明。
         */
        val function: ChirFunctionDeclaration? = null,

        /**
         * 参数值对应的 CHIR 变量声明。
         */
        val parameter: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration? = null,

        /**
         * 基本块值对应的 CHIR 基本块。
         */
        val block: ChirBlock? = null,

        /**
         * 普通值节点。
         */
        val value: ChirValue? = null,
    )

    /**
     * 序列化阶段登记的表达式或终结指令节点。
     */
    private data class ConstructorApplyStep(
        val constructor: ChirSemanticId,
        val receiver: ChirValue,
        val arguments: List<ChirValue>,
        val superCall: Boolean,
        val delegation: Boolean,
    )

    private data class ConstructorCastStep(val receiver: ChirValue, val result: ChirLocalValue)

    private data class AggregateConstantStep(val result: ChirLocalValue, val elements: List<ChirValue>)

    private data class SymbolAddressGlobalStep(val target: ChirSemanticId, val result: ChirLocalValue)

    private data class EncExpr(val id: UInt, val parentBlockSemanticId: String, val semanticId: String, val node: Any)

    /**
     * 序列化上下文，负责为类型、值和表达式分配稳定编号。
     */
    private class EncodeContext(
        pkg: ChirPackage,
        val loweredGlobalInitializerIds: Set<ChirSemanticId>,
        val syntheticPackageInitializerId: ChirSemanticId?,
    ) {
        val packageName: String = pkg.name

        val chirPackage: ChirPackage = pkg
        val nominalDeclarations = pkg.nominalTypeDefinitionsById
        private val functionsByIdentity = pkg.allDeclarations.filterIsInstance<ChirFunctionDeclaration>().associateBy { it.semanticId }
        private val allocationsByIdentity = functionsByIdentity.values.flatMap { it.blocks }.flatMap { it.expressions }
            .filterIsInstance<ChirObjectAllocateExpression>().associateBy { it.semanticId }
        private val syntheticBefore = linkedMapOf<ChirSemanticId, List<ChirSemanticId>>()
        val memberOwners = buildMap<ChirSemanticId, ChirNominalTypeDeclaration> {
            nominalDeclarations.values.forEach { owner -> owner.effectiveMemberDeclarations().forEach { member ->
                if (put(member.semanticId, owner) != null) throw ChirSerializationException("duplicate nominal member identity: " + member.semanticId.value)
            } }
        }
        private val staticFields = nominalDeclarations.values.flatMap { owner ->
            owner.effectiveMemberDeclarations().filterIsInstance<ChirVariableDeclaration>().filter { field ->
                if (field.staticOwnerId != null && field.staticOwnerId != owner.semanticId) throw ChirSerializationException("static field owner mismatch")
                field.staticOwnerId != null
            }
        }
        private val allGlobals = pkg.members.globalVariables + pkg.members.importedVariables + staticFields
        val globalDeclarations = allGlobals.associateBy { it.semanticId }
        val initializerIds = linkedMapOf<ChirSemanticId, String>()
        val symbolAddressTargets = linkedMapOf<ChirSemanticId, StdxCodecSymbolAddressMetadata>()
        private val blockPredecessors = linkedMapOf<ChirSemanticId, List<ChirSemanticId>>()

        /**
         * 已登记类型列表。
         */
        val types = mutableListOf<EncType>()

        /**
         * 已登记值列表。
         */
        val values = mutableListOf<EncValue>()

        /**
         * 已登记表达式列表。
         */
        val exprs = mutableListOf<EncExpr>()

        val nominalTypes = mutableListOf<EncNominalType>()

        /**
         * 类型渲染名到本地编号的索引。
         */
        private val typeByName = linkedMapOf<ChirTypeRef, UInt>()

        private val nominalDefinitionIdByTypeId = linkedMapOf<UInt, UInt>()

        private val nominalTypeByIdentity = linkedMapOf<Pair<ChirTypeKind, ChirTypeDeclarationId>, EncNominalType>()

        private val enumConstructorTypeIdByDefinitionAndIndex = linkedMapOf<Pair<UInt, Int>, UInt>()

        private val enumConstructorOwnerTypeIdByTypeId = linkedMapOf<UInt, UInt>()

        /**
         * 值语义标识到本地编号的索引。
         */
        private val valueBySemantic = linkedMapOf<String, UInt>()

        /** 类型表发射前关闭注册；编码阶段只能引用完整收集阶段登记过的类型。 */
        private var typeRegistryFrozen = false

        /**
         * 表达式语义标识到本地编号的索引。
         */
        private val exprBySemantic = linkedMapOf<String, UInt>()
        init {
            // 每个 Block 的 Value.type 都是 Unit，即使函数体没有 Unit 表达式也必须进入类型表。
            typeIdOf(unitType)
            // Register definitions even if no value references their type.
            nominalDeclarations.values.forEach { typeIdOf(definitionType(it)) }
            nominalDeclarations.values.forEach { declaration ->
                declaration.typeParameterTypes.forEach(::typeIdOf)
                declaration.effectiveMemberDeclarations().filterIsInstance<ChirVariableDeclaration>().forEach { typeIdOf(it.type) }
                if (declaration is ChirClassDeclaration) (declaration.superTypes + declaration.implementedTypes).forEach(::typeIdOf)
                if (declaration is ChirEnumDeclaration) declaration.caseTypes.flatMap { it.payloadTypes }.forEach(::typeIdOf)
            }
            if (globalDeclarations.size != allGlobals.size) {
                throw ChirSerializationException("duplicate global declaration identity")
            }
            for (global in allGlobals) {
                val imported = global in pkg.members.importedVariables || pkg.importedTypeDefinitions.any { it.semanticId == global.staticOwnerId }
                if (global.attributes.any { it.key == "initializer" } || (imported && global.initializer != null)) {
                    throw ChirSerializationException("invalid global initializer: " + global.semanticId.value)
                }
                // Official GlobalVar VALUE is the address of the declared storage, not its contents.
                val addressType = ChirResolvedTypeRef(ChirRefType(global.type, global.mutable))
                val globalValue = if (imported) ChirImportedVariableValue(global.semanticId, addressType, global.name, global.attributes)
                    else ChirGlobalValue(global.semanticId, addressType, global.name, global.attributes)
                registerValue(global.semanticId.value, if (imported) EncValueKind.ImportedVariable else EncValueKind.Global,
                    null, pkg.name, null, null, null, null, globalValue)
                typeIdOf(addressType)
                global.initializer?.let { initializer ->
                    if (initializer.type != global.type) throw ChirSerializationException("global initializer type mismatch")
                    val identity = "stdx:initializer:" + global.semanticId.value
                    if (identity in globalDeclarations.keys.map { it.value } || identity in valueBySemantic) {
                        throw ChirSerializationException("global initializer value identity conflict")
                    }
                    val literal = ChirConstantValue(ChirSemanticId(identity), initializer.type, initializer.constant)
                    registerValue(identity, EncValueKind.Constant, null, null, null, null, null, null, literal)
                    initializerIds[global.semanticId] = identity
                }
            }
            val functions = pkg.members.globalFunctions.map { it to null } +
                pkg.members.importedFunctions.map { it to null } +
                pkg.modules.flatMap { m -> m.declarations.filterIsInstance<ChirFunctionDeclaration>().map { it to m } } +
                nominalDeclarations.values.flatMap { owner -> owner.effectiveMemberDeclarations().filterIsInstance<ChirFunctionDeclaration>().map { it to null } }
            if (functions.map { it.first.semanticId }.distinct().size != functions.size) {
                throw ChirSerializationException("duplicate function declaration identity")
            }
            functions.map { it.first }.distinctBy { it.semanticId }.forEach(::registerFunctionPredecessors)
            functions.forEach { (fn, module) ->
                    registerValue(fn.semanticId.value, EncValueKind.Function, module?.semanticId?.value, module?.name, fn.semanticId.value, fn, null, null, null)
                    typeIdOf(wireFunctionType(fn))
                    fn.genericTypeParameters.forEach(::typeIdOf)
                    wireParameters(fn).forEach { p -> registerValue(p.semanticId.value, EncValueKind.Parameter, module?.semanticId?.value, module?.name, fn.semanticId.value, fn, p, null, null); typeIdOf(p.type) }
                    fn.blocks.forEach { b ->
                        registerValue(b.semanticId.value, EncValueKind.Block, module?.semanticId?.value, module?.name, fn.semanticId.value, fn, null, b, null)
                        b.expressions.forEach { x -> registerWireExpression(fn, b, x) }
                        b.terminator?.let { terminator -> registerWireTerminator(b, terminator) }
                    }
            }
            nominalTypes.toList().forEach { nominal ->
                val enumType = nominal.type as? ChirEnumType ?: return@forEach
                val definitionId = nominal.definitionId
                enumType.cases.forEachIndexed { caseIndex, enumCase ->
                    val functionType = ChirResolvedTypeRef(
                        ChirFunctionType(
                            parameterTypes = enumCase.payloadTypes,
                            returnType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
                        ),
                    )
                    val functionTypeId = (types.size + 1).toUInt()
                    types += EncType(functionTypeId, functionType, nominal.typeId)
                    enumConstructorTypeIdByDefinitionAndIndex[definitionId to caseIndex] = functionTypeId
                    enumConstructorOwnerTypeIdByTypeId[functionTypeId] = nominal.typeId
                }
            }
            typeRegistryFrozen = true
        }
        /**
         * 返回类型引用的本地编号，不存在时自动登记。
         */
        fun typeIdOf(type: ChirTypeRef): UInt {
            typeByName[type]?.let { return it }
            if (typeRegistryFrozen) {
                throw ChirSerializationException(
                    "type registry is frozen; type '${type.renderName}' was not collected before serialization",
                )
            }
            typeChildren(type).forEach(::typeIdOf)
            val id = (types.size + 1).toUInt()
            typeByName[type] = id
            types += EncType(id, type)
            (type as? ChirResolvedTypeRef)?.type
                ?.takeIf { it is ChirStructType || it is ChirClassType || it is ChirEnumType }
                ?.let { nominalType ->
                    val (declarationId, typeArguments) = when (nominalType) {
                        is ChirStructType -> nominalType.declarationId to nominalType.typeArguments
                        is ChirClassType -> nominalType.declarationId to nominalType.typeArguments
                        is ChirEnumType -> nominalType.declarationId to nominalType.typeArguments
                        else -> error("nominal type classification changed during registration")
                    }
                    val name = declarationId.qualifiedName
                    val declaration = nominalDeclarations[declarationId]
                        ?: throw ChirSerializationException("nominal type '$name' has no declaration record")
                    val declarationTypeParameters = declaration.typeParameterTypes
                    if (declaration.typeParameters.size != declarationTypeParameters.size) {
                        throw ChirSerializationException(
                            "generic nominal type '$name' has ${declaration.typeParameters.size} names but " +
                                "${declarationTypeParameters.size} declaration-level type identities",
                        )
                    }
                    if (typeArguments.isNotEmpty() && typeArguments.size != declarationTypeParameters.size) {
                        throw ChirSerializationException(
                            "generic nominal type '$name' has ${typeArguments.size} arguments but " +
                                "${declarationTypeParameters.size} declaration-level type parameters",
                        )
                    }
                    // CustomTypeDef.type is the generic definition type; concrete instantiations
                    // keep their own TYPE IDs while pointing back to that one definition.
                    val definitionRef = definitionType(declaration)
                    val definitionType = definitionRef.type
                    if (definitionType.kind != nominalType.kind) throw ChirSerializationException("nominal type kind disagrees with declaration: $name")
                    val definitionTypeId = typeIdOf(definitionRef)
                    val identity = nominalType.kind to declarationId
                    val prior = nominalTypeByIdentity[identity]
                    val nominalDefinition = if (prior == null) {
                        EncNominalType((nominalTypes.size + 1).toUInt(), definitionTypeId, definitionType).also { definition ->
                            nominalTypes += definition
                            nominalTypeByIdentity[identity] = definition
                        }
                    } else {
                        if (prior.type != definitionType) {
                            throw ChirSerializationException(
                                "nominal type '$name' has conflicting structural layouts in one CHIR package",
                            )
                        }
                        prior
                    }
                    nominalDefinitionIdByTypeId[id] = nominalDefinition.definitionId
                }
            return id
        }

        // Definition identity is canonical; individual references can have instantiated field layouts.
        private fun definitionType(declaration: ChirNominalTypeDeclaration): ChirResolvedTypeRef =
            ChirResolvedTypeRef(when (declaration) {
                is ChirClassDeclaration -> ChirClassType(declaration.typeDeclarationId, typeArguments = declaration.typeParameterTypes)
                is ChirStructDeclaration -> ChirStructType(declaration.typeDeclarationId, typeArguments = declaration.typeParameterTypes)
                is ChirEnumDeclaration -> ChirEnumType(declaration.typeDeclarationId, cases = declaration.caseTypes, typeArguments = declaration.typeParameterTypes)
                else -> throw ChirSerializationException("unsupported nominal declaration: " + declaration.semanticId.value)
            })

        fun globalValue(target: ChirSemanticId): ChirValue = values.getOrNull(valueIdOf(target.value).toInt() - 1)?.value
            ?.takeIf { it is ChirGlobalValue || it is ChirImportedVariableValue }
            ?: throw ChirSerializationException("symbol-address target is not a registered global: " + target.value)

        fun storageValue(allocation: ChirSemanticId): ChirLocalValue {
            val node = allocationsByIdentity[allocation] ?: throw ChirSerializationException("missing construction allocation")
            val type = node.instanceType
            val storageType = if ((type as? ChirResolvedTypeRef)?.type is ChirRefType) type else ChirResolvedTypeRef(ChirRefType(type, true))
            return ChirLocalValue(ChirSemanticId(allocation.value + ":stdx:storage"), storageType, "", associatedExpressionId = allocation)
        }

        fun constructionRole(node: Any): StdxConstructionRole? = when (node) {
            is ChirObjectAllocateExpression -> if ((node.instanceType as? ChirResolvedTypeRef)?.type is ChirRefType)
                StdxConstructionRole.ALLOCATE_REFERENCE else StdxConstructionRole.ALLOCATE_VALUE
            is ChirObjectConstructExpression -> StdxConstructionRole.CONSTRUCT_RESULT
            is ConstructorCastStep -> StdxConstructionRole.SUPER_CAST
            is AggregateConstantStep -> StdxConstructionRole.AGGREGATE_CONSTANT
            is SymbolAddressGlobalStep -> StdxConstructionRole.SYMBOL_ADDRESS_GLOBAL
            is ConstructorApplyStep -> if (node.delegation) StdxConstructionRole.DELEGATE else StdxConstructionRole.CONSTRUCTOR_APPLY
            else -> null
        }

        fun wireResult(node: Any): ChirLocalValue? = when (node) {
            is ChirObjectAllocateExpression -> storageValue(node.semanticId)
            is ConstructorCastStep -> node.result
            is AggregateConstantStep -> node.result
            is SymbolAddressGlobalStep -> node.result
            is ChirExpression -> node.resultLocalValue
            else -> null
        }

        fun wireExpressionIds(expression: ChirExpression): List<UInt> =
            syntheticBefore[expression.semanticId].orEmpty().map { exprIdOf(it.value) } + exprIdOf(expression.semanticId.value)

        fun wireTerminatorIds(terminator: ChirTerminator): List<UInt> =
            syntheticBefore[terminator.semanticId].orEmpty().map { exprIdOf(it.value) } + exprIdOf(terminator.semanticId.value)

        private fun materializeSymbolAddress(
            value: ChirTypedConstant,
            identity: ChirSemanticId,
            block: ChirBlock,
            generated: MutableList<ChirSemanticId>,
        ): ChirValue {
            val symbol = value.constant as? ChirConstant.SymbolAddress
                ?: throw ChirSerializationException("expected a typed symbol address")
            symbolAddressTargets[identity] = StdxCodecSymbolAddressMetadata(symbol.target, symbol.kind)
            return when (symbol.kind) {
                ChirConstantSymbolKind.FUNCTION -> {
                    val target = functionsByIdentity[symbol.target]
                        ?: throw ChirSerializationException("function symbol address has no declaration: " + symbol.target.value)
                    val signature = ChirResolvedTypeRef(ChirFunctionType(target.parameters.map { it.type }, target.returnType))
                    if (!ChirTypeRelations.areEquivalent(value.type, signature) || target.isStatic.not() && memberOwners[target.semanticId] != null) {
                        throw ChirSerializationException("function symbol address has an incompatible or receiver-bound signature")
                    }
                    val alias = ChirImportedFunctionValue(identity, value.type, target.name)
                    registerValue(identity.value, EncValueKind.ImportedFunction, null, null, null, null, null, null, alias)
                    typeIdOf(value.type)
                    alias
                }
                ChirConstantSymbolKind.GLOBAL -> {
                    val target = globalDeclarations[symbol.target]
                        ?: throw ChirSerializationException("global symbol address has no declaration: " + symbol.target.value)
                    val pointer = (value.type as? ChirResolvedTypeRef)?.type as? ChirCPointerType
                        ?: throw ChirSerializationException("global symbol address requires a CPointer type")
                    if (!ChirTypeRelations.areEquivalent(pointer.pointeeType, target.type)) {
                        throw ChirSerializationException("global symbol address pointee type mismatch")
                    }
                    val expressionId = ChirSemanticId(identity.value + ":stdx:global-address")
                    if (expressionId.value in exprBySemantic) throw ChirSerializationException("global address expression identity collision")
                    val result = ChirLocalValue(identity, value.type, "", associatedExpressionId = expressionId)
                    val step = SymbolAddressGlobalStep(target.semanticId, result)
                    registerExpr(expressionId.value, block.semanticId.value, step)
                    collectValues(step)
                    generated += expressionId
                    result
                }
            }
        }

        private fun materializeTypedConstant(
            value: ChirTypedConstant,
            identity: ChirSemanticId,
            block: ChirBlock,
            generated: MutableList<ChirSemanticId>,
            depth: Int,
        ): ChirValue {
            if (depth > 64) throw ChirSerializationException("aggregate constant nesting exceeds limit")
            if (identity.value in valueBySemantic) {
                throw ChirSerializationException("aggregate materialization identity collision: " + identity.value)
            }
            if (value.constant is ChirConstant.SymbolAddress) {
                return materializeSymbolAddress(value, identity, block, generated)
            }
            val aggregate = value.constant as? ChirConstant.Aggregate
            if (aggregate == null) {
                if (value.constant is ChirConstant.LegacyText) {
                    throw ChirSerializationException("legacy text cannot be represented as a typed Stdx constant")
                }
                val constant = ChirConstantValue(identity, value.type, value.constant)
                registerValue(identity.value, EncValueKind.Constant, null, null, null, null, null, null, constant)
                typeIdOf(value.type)
                return constant
            }
            val expected = when (val type = (value.type as? ChirResolvedTypeRef)?.type) {
                is ChirTupleType -> type.elementTypes
                is ChirVArrayType -> {
                    if (type.size != aggregate.elements.size.toLong()) {
                        throw ChirSerializationException("aggregate VArray length mismatch")
                    }
                    List(aggregate.elements.size) { type.elementType }
                }
                is ChirStructType -> {
                    val declaration = nominalDeclarations[type.declarationId] as? ChirStructDeclaration
                        ?: throw ChirSerializationException("aggregate struct has no declaration")
                    val fields = declaration.fieldDeclarations.map { it.type }
                    val instantiatedFields = if (type.typeArguments.isEmpty()) {
                        fields
                    } else {
                        if (declaration.typeParameterTypes.size != type.typeArguments.size) {
                            throw ChirSerializationException("aggregate generic struct type argument count mismatch")
                        }
                        ChirTypeRelations.instantiateMemberTypes(
                            formalTypeParameters = declaration.typeParameterTypes,
                            actualTypeArguments = type.typeArguments,
                            memberTypes = fields,
                        )
                    }
                    if (type.fieldTypes.isNotEmpty() && type.fieldTypes != instantiatedFields) {
                        throw ChirSerializationException("aggregate struct layout mismatch")
                    }
                    instantiatedFields
                }
                else -> throw ChirSerializationException("aggregate constant requires a tuple, VArray or concrete struct")
            }
            if (aggregate.elements.map { it.type } != expected) {
                throw ChirSerializationException("aggregate constant element type or count mismatch")
            }
            if (expected.isEmpty() && (value.type as ChirResolvedTypeRef).type !is ChirVArrayType) {
                throw ChirSerializationException("Stdx Tuple requires at least one operand")
            }
            val elements = aggregate.elements.mapIndexed { index, child ->
                materializeTypedConstant(
                    child,
                    ChirSemanticId(identity.value + ":stdx:element:" + index),
                    block,
                    generated,
                    depth + 1,
                )
            }
            val expressionId = ChirSemanticId(identity.value + ":stdx:aggregate")
            if (expressionId.value in exprBySemantic) {
                throw ChirSerializationException("aggregate expression identity collision")
            }
            val result = ChirLocalValue(identity, value.type, "", associatedExpressionId = expressionId)
            val step = AggregateConstantStep(result, elements)
            registerExpr(expressionId.value, block.semanticId.value, step)
            collectValues(step)
            generated += expressionId
            return result
        }

        private fun registerWireTerminator(block: ChirBlock, terminator: ChirTerminator) {
            val returnTerminator = terminator as? ChirReturnTerminator
            val literal = returnTerminator?.returnValue as? ChirConstantValue
            if (returnTerminator != null && literal != null &&
                (literal.constant is ChirConstant.Aggregate || literal.constant is ChirConstant.SymbolAddress)
            ) {
                val generated = mutableListOf<ChirSemanticId>()
                val result = materializeTypedConstant(
                    ChirTypedConstant(literal.type, literal.constant),
                    literal.semanticId,
                    block,
                    generated,
                    0,
                )
                syntheticBefore[terminator.semanticId] = generated
                val wireReturn = returnTerminator.copy(returnValue = result)
                registerExpr(terminator.semanticId.value, block.semanticId.value, wireReturn)
                collectValues(wireReturn)
            } else {
                registerExpr(terminator.semanticId.value, block.semanticId.value, terminator)
                collectValues(terminator)
            }
        }

        private fun registerWireExpression(function: ChirFunctionDeclaration, block: ChirBlock, expression: ChirExpression) {
            fun add(identity: ChirSemanticId, node: Any) {
                if (identity.value in exprBySemantic) throw ChirSerializationException("duplicate expression or constructor wire identity")
                registerExpr(identity.value, block.semanticId.value, node)
                collectValues(node)
            }
            fun constructor(target: ChirSemanticId, arguments: List<ChirValue>): ChirFunctionDeclaration {
                val callee = functionsByIdentity[target] ?: throw ChirSerializationException("missing constructor declaration")
                if (constructorReceiver(callee) == null || callee.parameters.map { it.type } != arguments.map { it.type }) {
                    throw ChirSerializationException("constructor argument or signature mismatch")
                }
                return callee
            }
            when (expression) {
                is ChirGlobalInitializeExpression -> {
                    val literal = expression.value as? ChirConstantValue
                    if (literal != null && (literal.constant is ChirConstant.Aggregate || literal.constant is ChirConstant.SymbolAddress)) {
                        val generated = mutableListOf<ChirSemanticId>()
                        val result = materializeTypedConstant(
                            ChirTypedConstant(literal.type, literal.constant),
                            literal.semanticId,
                            block,
                            generated,
                            0,
                        )
                        syntheticBefore[expression.semanticId] = generated
                        add(expression.semanticId, expression.copy(value = result))
                    } else {
                        add(expression.semanticId, expression)
                    }
                }
                is ChirObjectConstructExpression -> {
                    val allocation = allocationsByIdentity[expression.allocation]
                        ?: throw ChirSerializationException("missing allocation declaration")
                    val target = constructor(expression.constructor, expression.arguments)
                    if (target.constructedTypeId != allocation.allocatedTypeId || allocation.instanceType != expression.resultType ||
                        function.blocks.none { b -> b.expressions.any { it.semanticId == allocation.semanticId } }) {
                        throw ChirSerializationException("construction allocation owner, function or type mismatch")
                    }
                    val storage = storageValue(expression.allocation)
                    if (!ChirTypeRelations.areEquivalent(storage.type, constructorReceiver(target)!!.type)) {
                        throw ChirSerializationException("construction receiver type mismatch")
                    }
                    val call = ChirSemanticId(expression.semanticId.value + ":stdx:apply")
                    add(call, ConstructorApplyStep(target.semanticId, storage, expression.arguments, false, false))
                    syntheticBefore[expression.semanticId] = listOf(call)
                    add(expression.semanticId, expression)
                }
                is ChirConstructorDelegationExpression -> {
                    val current = constructorReceiver(function) ?: throw ChirSerializationException("delegation outside constructor")
                    val target = constructor(expression.constructor, expression.arguments)
                    val superCall = expression is ChirSuperConstructorCallExpression
                    val expectedOwner = if (superCall) (memberOwners[function.semanticId] as? ChirClassDeclaration)?.directSuperclassId
                        else function.constructedTypeId
                    if (target.constructedTypeId != expectedOwner) throw ChirSerializationException("constructor delegation owner mismatch")
                    val receiver = ChirParameterValue(current.semanticId, current.type, current.name, function.semanticId)
                    val actualReceiver = if (superCall) {
                        val castId = ChirSemanticId(expression.semanticId.value + ":stdx:super")
                        val result = ChirLocalValue(castId, constructorReceiver(target)!!.type, "", associatedExpressionId = castId)
                        add(castId, ConstructorCastStep(receiver, result))
                        syntheticBefore[expression.semanticId] = listOf(castId)
                        result
                    } else receiver
                    add(expression.semanticId, ConstructorApplyStep(target.semanticId, actualReceiver, expression.arguments, superCall, true))
                }
                else -> add(expression.semanticId, expression)
            }
        }

        fun metadataOperandValues(expression: EncExpr): List<ChirValue> = when (val node = expression.node) {
            is ChirUnaryExpression -> listOf(node.operand)
            is ChirBinaryExpression -> listOf(node.left, node.right)
            is ChirMemoryExpression -> when (ChirMemoryOperation.parse(node.operation)) {
                ChirMemoryOperation.ALLOCA -> emptyList()
                ChirMemoryOperation.STORE, ChirMemoryOperation.STORE_ELEMENT_BY_NAME ->
                    listOfNotNull(node.value, node.address)
                else -> listOfNotNull(node.address, node.value)
            }
            is ChirCallExpression -> if (node.virtualMethodContext == null) {
                listOf(node.callee) + node.arguments
            } else {
                listOf(
                    node.callee,
                    node.dispatchReceiver
                        ?: throw ChirSerializationException("virtual INVOKE \${node.semanticId} has no dispatch receiver"),
                ) + node.arguments
            }
            is ChirGlobalInitializeExpression -> listOf(node.value, globalValue(node.target))
            is ChirInstanceInitializeExpression -> {
                val function = functionForBlock(expression.parentBlockSemanticId)
                val receiver = constructorReceiver(function)
                    ?: throw ChirSerializationException("instance initializer is not inside a constructor")
                listOf(node.value, ChirParameterValue(receiver.semanticId, receiver.type, receiver.name, function.semanticId))
            }
            is ConstructorApplyStep -> listOf(functionValue(node.constructor), node.receiver) + node.arguments
            is ConstructorCastStep -> listOf(node.receiver)
            is AggregateConstantStep -> node.elements
            is SymbolAddressGlobalStep -> listOf(globalValue(node.target))
            is ChirObjectAllocateExpression -> emptyList()
            is ChirObjectConstructExpression -> listOf(storageValue(node.allocation))
            is ChirTupleExpression -> node.elements
            is ChirFieldExpression -> listOf(node.base)
            is ChirConstantExpression -> listOf(node.value)
            is ChirOtherExpression -> node.operands
            is ChirConditionalBranchTerminator -> listOf(node.condition)
            is ChirThrowTerminator -> listOf(node.exceptionValue)
            else -> emptyList()
        }

        private fun functionValue(identity: ChirSemanticId): ChirFunctionValue {
            val function = functionsByIdentity[identity]
                ?: throw ChirSerializationException("missing function declaration for operand metadata: " + identity.value)
            return ChirFunctionValue(function.semanticId, wireFunctionType(function), function.name)
        }

        fun predecessorIds(block: ChirBlock): List<ChirSemanticId> = blockPredecessors[block.semanticId].orEmpty()

        private fun registerFunctionPredecessors(function: ChirFunctionDeclaration) {
            val blocksById = function.blocks.associateBy { it.semanticId }
            if (blocksById.size != function.blocks.size) throw ChirSerializationException("function ${function.semanticId} has duplicate block identities")
            val actual = function.blocks.associate { it.semanticId to linkedSetOf<ChirSemanticId>() }.toMutableMap()
            fun successors(block: ChirBlock): List<ChirSemanticId> = when (val terminator = block.terminator) {
                is ChirBranchTerminator -> listOf(terminator.targetBlockId)
                is ChirConditionalBranchTerminator -> listOf(terminator.trueTargetBlockId, terminator.falseTargetBlockId).distinct()
                is ChirUnwindTerminator -> listOf(terminator.targetBlockId)
                is ChirThrowTerminator -> listOfNotNull(terminator.unwindTargetBlockId)
                else -> emptyList()
            }
            function.blocks.forEach { block ->
                successors(block).forEach { target ->
                    val incoming = actual[target] ?: throw ChirSerializationException("control-flow edge from ${block.semanticId} targets missing block $target")
                    incoming += block.semanticId
                }
            }
            function.blocks.forEach { block ->
                val phiNodes = block.expressions.filterIsInstance<ChirOtherExpression>()
                    .filter { ChirOtherOperation.parse(it.operation) == ChirOtherOperation.PHI }
                val order = if (phiNodes.isEmpty()) {
                    function.blocks.map { it.semanticId }.filter { it in actual.getValue(block.semanticId) }
                } else {
                    val orders = phiNodes.map { phi ->
                        phi.operands.map { operand ->
                            val predecessorAttributes = operand.attributes.filterIsInstance<ChirStringAttribute>().filter { it.key == "pred" }
                            if (predecessorAttributes.size != 1 || predecessorAttributes.single().value.isBlank()) {
                                throw ChirSerializationException("PHI ${phi.semanticId} operand has no unique predecessor identity")
                            }
                            ChirSemanticId(predecessorAttributes.single().value)
                        }
                    }
                    if (orders.distinct().size != 1) throw ChirSerializationException("PHI nodes in block ${block.semanticId} disagree on predecessor order")
                    val phiOrder = orders.first()
                    if (phiOrder.distinct().size != phiOrder.size || phiOrder.toSet() != actual.getValue(block.semanticId)) {
                        throw ChirSerializationException("PHI predecessor mapping does not match CFG predecessors in block ${block.semanticId}")
                    }
                    phiOrder
                }
                blockPredecessors[block.semanticId] = order
            }
        }

        fun constructorReceiver(function: ChirFunctionDeclaration): ChirVariableDeclaration? {
            val ownerId = function.constructedTypeId ?: return null
            val owner = memberOwners[function.semanticId]
                ?: throw ChirSerializationException("constructor has no nominal owner")
            if (owner.semanticId != ownerId || owner !is ChirClassDeclaration && owner !is ChirStructDeclaration ||
                function.isStatic || (!function.hasBody && !(function.isImported && owner in chirPackage.importedTypeDefinitions)) || function.returnType != unitType) {
                throw ChirSerializationException("invalid constructor owner or signature: " + function.semanticId.value)
            }
            val receiverId = ChirSemanticId(function.semanticId.value + ":stdx:receiver")
            if (function.parameters.any { it.semanticId == receiverId }) throw ChirSerializationException("constructor receiver identity collision")
            return DefaultChirVariableDeclaration(receiverId, "this",
                ChirResolvedTypeRef(ChirRefType(definitionType(owner), mutable = true)), false)
        }

        fun wireParameters(function: ChirFunctionDeclaration): List<ChirVariableDeclaration> =
            listOfNotNull(constructorReceiver(function)) + function.parameters

        fun wireFunctionType(function: ChirFunctionDeclaration): ChirResolvedTypeRef =
            ChirResolvedTypeRef(ChirFunctionType(wireParameters(function).map { it.type }, function.returnType))

        fun functionForBlock(block: String): ChirFunctionDeclaration {
            val owner = values[valueIdOf(block).toInt() - 1].ownerFunctionSemanticId
                ?: throw ChirSerializationException("block has no owning function")
            return values[valueIdOf(owner).toInt() - 1].function
                ?: throw ChirSerializationException("block owner is not a function")
        }

        fun memberOwnerDefinitionId(memberId: ChirSemanticId): UInt {
            val owner = memberOwners[memberId] ?: return 0u
            return nominalDefinitionId(typeIdOf(definitionType(owner)))
        }

        private fun typeChildren(typeRef: ChirTypeRef): List<ChirTypeRef> {
            val type = (typeRef as? ChirResolvedTypeRef)?.type ?: return emptyList()
            return when (type) {
                is ChirPrimitiveType, is ChirNamedType,
                is ChirThisType, is ChirCStringType,
                -> emptyList()

                is ChirTupleType -> type.elementTypes
                is ChirFunctionType -> type.parameterTypes + listOfNotNull(type.receiverType, type.returnType)
                is ChirStructType -> type.typeArguments + type.fieldTypes
                is ChirClassType -> type.typeArguments + type.superTypes + type.fieldTypes
                is ChirEnumType -> type.typeArguments + type.cases.flatMap { it.payloadTypes }
                is ChirRawArrayType -> listOf(type.elementType)
                is ChirVArrayType -> listOf(type.elementType)
                is ChirCPointerType -> listOf(type.pointeeType)
                is ChirGenericType -> type.upperBounds
                is ChirRefType -> listOf(type.referencedType)
                is ChirBoxType -> listOf(type.boxedType)
            }
        }

        fun nominalDefinitionId(typeId: UInt): UInt = nominalDefinitionIdByTypeId[typeId]
            ?: throw ChirSerializationException("nominal type #$typeId has no definition id")

        fun enumConstructorTypeId(definitionId: UInt, caseIndex: Int): UInt =
            enumConstructorTypeIdByDefinitionAndIndex[definitionId to caseIndex]
                ?: throw ChirSerializationException("enum definition #$definitionId has no constructor type #$caseIndex")

        fun enumConstructorOwnerTypeId(typeId: UInt): UInt? = enumConstructorOwnerTypeIdByTypeId[typeId]

        /**
         * 按值语义标识读取本地编号。
         */
        fun valueIdOf(semantic: String): UInt = valueBySemantic[semantic] ?: throw ChirSerializationException("missing value id: $semantic")

        /**
         * 按表达式语义标识读取本地编号。
         */
        fun exprIdOf(semantic: String): UInt = exprBySemantic[semantic] ?: throw ChirSerializationException("missing expr id: $semantic")

        /**
         * 登记一个值节点。
         */
        private fun registerValue(semantic: String, kind: EncValueKind, moduleSid: String?, moduleName: String?, ownerFn: String?, fn: ChirFunctionDeclaration?, p: org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration?, b: ChirBlock?, value: ChirValue?) {
            val existingId = valueBySemantic[semantic]
            if (existingId != null) {
                val index = existingId.toInt() - 1
                val existing = values[index]
                if (existing.kind != kind) {
                    throw ChirSerializationException("semantic value id '$semantic' is registered with conflicting kinds")
                }
                val previousLocal = existing.value as? ChirLocalValue
                val nextLocal = value as? ChirLocalValue
                if (previousLocal != null && nextLocal != null) {
                    if (previousLocal.type != nextLocal.type) {
                        throw ChirSerializationException("local value '$semantic' is registered with conflicting types")
                    }
                    if (previousLocal.name.isNotBlank() && nextLocal.name.isNotBlank() && previousLocal.name != nextLocal.name) {
                        throw ChirSerializationException("local value '$semantic' is registered with conflicting names")
                    }
                    val associatedExpressionId = when {
                        previousLocal.associatedExpressionId == null -> nextLocal.associatedExpressionId
                        nextLocal.associatedExpressionId == null -> previousLocal.associatedExpressionId
                        previousLocal.associatedExpressionId == nextLocal.associatedExpressionId -> previousLocal.associatedExpressionId
                        else -> throw ChirSerializationException("local value '$semantic' has conflicting defining expressions")
                    }
                    values[index] = existing.copy(
                        value = previousLocal.copy(
                            name = previousLocal.name.ifBlank { nextLocal.name },
                            attributes = previousLocal.attributes + nextLocal.attributes,
                            annotations = (previousLocal.annotations + nextLocal.annotations).distinct(),
                            userIds = previousLocal.userIds + nextLocal.userIds,
                            associatedExpressionId = associatedExpressionId,
                            isReturnValue = previousLocal.isReturnValue || nextLocal.isReturnValue,
                        ),
                    )
                }
                return
            }
            val id = (valueBySemantic.size + 1).toUInt()
            valueBySemantic[semantic] = id
            values += EncValue(id, kind, moduleSid, moduleName, ownerFn, fn, p, b, value)
        }

        /**
         * 登记一个表达式或终结指令节点。
         */
        private fun registerExpr(semantic: String, parentBlockSemanticId: String, node: Any) {
            if (exprBySemantic.containsKey(semantic)) return
            val id = (exprBySemantic.size + 1).toUInt()
            exprBySemantic[semantic] = id
            exprs += EncExpr(id, parentBlockSemanticId, semantic, node)
        }

        /**
         * 收集表达式或终结指令引用到的值节点和类型引用。
         */
        private fun collectValues(node: Any) {
            val resultLocalValue = wireResult(node)
            if (resultLocalValue != null) {
                registerValue(
                    resultLocalValue.semanticId.value,
                    EncValueKind.Local,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    resultLocalValue,
                )
                typeIdOf(resultLocalValue.type)
            }
            val valuesToAdd = when (node) {
                is ChirUnaryExpression -> listOf(node.operand)
                is ChirBinaryExpression -> listOf(node.left, node.right)
                is ChirMemoryExpression -> listOfNotNull(node.address, node.value)
                is ChirCallExpression -> {
                    node.instantiatedTypeArguments.forEach(::typeIdOf)
                    node.thisType?.let(::typeIdOf)
                    node.virtualMethodContext?.let { context ->
                        typeIdOf(ChirResolvedTypeRef(context.originalFunctionType))
                        context.genericTypeParameters.forEach(::typeIdOf)
                    }
                    if (node.virtualMethodContext == null) {
                        if (node.dispatchReceiver != null) {
                            throw ChirSerializationException("direct APPLY ${node.semanticId} carries a dispatch receiver")
                        }
                        listOf(node.callee) + node.arguments
                    } else {
                        listOf(
                            node.dispatchReceiver
                                ?: throw ChirSerializationException("virtual INVOKE ${node.semanticId} has no dispatch receiver"),
                        ) + node.arguments
                    }
                }
                is ChirGlobalInitializeExpression -> listOf(node.value)
                is ChirInstanceInitializeExpression -> listOf(node.value)
                is ConstructorApplyStep -> { typeIdOf(unitType); listOf(node.receiver) + node.arguments }
                is ConstructorCastStep -> listOf(node.receiver)
                is AggregateConstantStep -> node.elements
                is SymbolAddressGlobalStep -> listOf(globalValue(node.target))
                is ChirObjectAllocateExpression -> emptyList()
                is ChirObjectConstructExpression -> listOf(storageValue(node.allocation))
                is ChirTupleExpression -> node.elements
                is ChirFieldExpression -> listOf(node.base)
                is ChirConstantExpression -> listOf(node.value)
                is ChirOtherExpression -> {
                    node.intrinsicTypeArguments.forEach(::typeIdOf)
                    node.debugMetadata?.accurateEnvironmentObjectType?.let(::typeIdOf)
                    node.operands
                }
                is ChirConditionalBranchTerminator -> listOf(node.condition)
                is ChirReturnTerminator -> listOfNotNull(node.returnValue)
                is ChirThrowTerminator -> listOf(node.exceptionValue)
                else -> emptyList()
            }
            valuesToAdd.forEach {
                when (it) {
                    is ChirLocalValue -> registerValue(it.semanticId.value, EncValueKind.Local, null, null, null, null, null, null, it)
                    is ChirConstantValue -> registerValue(it.semanticId.value, EncValueKind.Constant, null, null, null, null, null, null, it)
                    is ChirGlobalValue -> registerValue(it.semanticId.value, EncValueKind.Global, null, null, null, null, null, null, it)
                    is ChirImportedFunctionValue -> registerValue(it.semanticId.value, EncValueKind.ImportedFunction, null, null, null, null, null, null, it)
                    is ChirImportedVariableValue -> registerValue(it.semanticId.value, EncValueKind.ImportedVariable, null, null, null, null, null, null, it)
                    else -> Unit
                }
                typeIdOf(it.type)
            }
            if (node is ChirExpression) node.resultType?.let(::typeIdOf)
        }
    }


}
