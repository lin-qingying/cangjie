package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.chir.core.checker.ChirConstantValidator
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirBinaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstructorDelegationExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryOperation
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherOperation
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryOperator
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirEnumType
import org.cangnova.cangjie.chir.core.type.ChirFunctionType
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirRawArrayType
import org.cangnova.cangjie.chir.core.type.ChirVArrayType
import org.cangnova.cangjie.chir.core.type.ChirRefType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirStructType
import org.cangnova.cangjie.chir.core.type.ChirTupleType
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirConstantSymbolKind
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.chir.core.value.ChirValue
import org.cangnova.cangjie.codegen.context.CGContext
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException
import org.cangnova.cangjie.codegen.ir.sanitizeIdentifier
import org.cangnova.cangjie.codegen.types.llvmNominalTypeName
import org.cangnova.cangjie.llvm.api.plan.LlvmModulePlan
import org.cangnova.cangjie.llvm.api.plan.PlanBlock
import org.cangnova.cangjie.llvm.api.plan.PlanBlockId
import org.cangnova.cangjie.llvm.api.plan.PlanConstant
import org.cangnova.cangjie.llvm.api.plan.PlanConstantKind
import org.cangnova.cangjie.llvm.api.plan.PlanFunction
import org.cangnova.cangjie.llvm.api.plan.PlanGlobal
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalLinkage
import org.cangnova.cangjie.llvm.api.plan.PlanGlobalVisibility
import org.cangnova.cangjie.llvm.api.plan.PlanInstruction
import org.cangnova.cangjie.llvm.api.plan.PlanOpcode
import org.cangnova.cangjie.llvm.api.plan.PlanOperand
import org.cangnova.cangjie.llvm.api.plan.PlanParameter
import org.cangnova.cangjie.llvm.api.plan.PlanType
import org.cangnova.cangjie.llvm.api.plan.PlanTypeId
import org.cangnova.cangjie.llvm.api.plan.PlanTypeKind
import org.cangnova.cangjie.llvm.api.plan.PlanValueId

/** Direct CHIR-to-plan lowering. Unsupported semantics fail explicitly; no textual IR fallback. */
internal class StructuredChirLowering(
    private val context: CGContext,
) {
    /**
     * Derive fixed class payload candidates for an explicit target. This does
     * not allocate objects or assert that a dynamic runtime TypeInfo has the
     * same field offsets. The real runtime ABI must select these layouts.
     */
    fun calculateClassPayloadLayouts(): ClassPayloadLayoutSet {
        val pkg = context.inputPackage
        val dataLayout = context.options.targetDataLayout
        if (dataLayout.isBlank()) unsupported(pkg.semanticId, "class payload requires explicit target DataLayout")
        val imported = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        val declarations = pkg.allDeclarations.filterIsInstance<ChirTypeDeclaration>().distinctBy { it.semanticId }
        val types = TypeTable(declarations, pkg.name)
        val shapes = declarations.filterIsInstance<ChirClassDeclaration>()
            .filter { it.semanticId !in imported }
            .map { types.prepareClassPayload(it.semanticId, imported) }
        // Retain the target's native and managed pointer layouts even for
        // classes without references; metadata encoding must verify both.
        types.pointer()
        types.pointer(addressSpace = 1)
        return ClassPayloadLayouts.calculate(dataLayout, types.entries(), shapes)
    }

    /** Layout-derived candidates for the audited 64-bit runtime, not emitted TypeInfo globals. */
    fun calculateClassTypeInfoCandidates(): ClassTypeInfoCandidateSet =
        CjNative64TypeInfoCandidates.calculate(calculateClassPayloadLayouts())

    /** Build support tables without defining or registering runtime TypeInfo. */
    fun buildClassTypeInfoSupportPlan(
        runtimeNames: Map<ChirSemanticId, String>,
        fieldTypeSymbols: Map<ChirTypeRef, String>,
        rootObjectTypeInfoSymbol: String = "std.core:Object.ti",
    ): ClassTypeInfoSupportPlan =
        CjNative64TypeInfoSupportGlobals.build(
            calculateClassTypeInfoCandidates(),
            "${context.inputPackage.name}.typeinfo.support",
            context.options.targetTriple,
            runtimeNames,
            fieldTypeSymbols,
            rootObjectTypeInfoSymbol,
        )

    fun lower(
        module: ChirModule,
        emitPackageDefinitions: Boolean = true,
    ): LlvmModulePlan {
        val pkg = context.inputPackage
        ChirConstantValidator.validate(pkg).firstOrNull()?.let {
            unsupported(it.nodeId ?: pkg.semanticId, it.message)
        }
        val members = pkg.members
        if (context.options.emitRuntimeDeclarations) {
            unsupported(module.semanticId, "package declarations or runtime ABI")
        }
        val declarations = module.declarations
        if (declarations.any {
                it !is ChirFunctionDeclaration && it !is ChirTypeDeclaration
            }
        ) {
            unsupported(module.semanticId, "non-function declaration")
        }
        fun constructors(types: List<ChirTypeDeclaration>): List<ChirFunctionDeclaration> =
            types.filterIsInstance<ChirStructDeclaration>().flatMap { owner ->
                owner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()
                    .filter { it.constructedTypeId == owner.semanticId }
            }

        val localConstructors = constructors(pkg.typeDefinitions + pkg.modules.flatMap { it.declarations }.filterIsInstance<ChirTypeDeclaration>())
        val definedConstructors = constructors(
            declarations.filterIsInstance<ChirTypeDeclaration>() +
                if (emitPackageDefinitions) pkg.typeDefinitions else emptyList(),
        )
        val functions =
            (if (emitPackageDefinitions) members.globalFunctions else emptyList()) +
                declarations.filterIsInstance<ChirFunctionDeclaration>() + definedConstructors
        if (localConstructors.isNotEmpty() || pkg.allDeclarations.filterIsInstance<ChirFunctionDeclaration>().any { fn ->
                fn.blocks.any { block -> block.expressions.any { it is ChirObjectAllocateExpression || it is ChirObjectConstructExpression } }
            }
        ) {
            DefaultChirValidator().validatePackage(pkg).issues.firstOrNull {
                it.code in setOf("INVALID_OBJECT_CONSTRUCTION", "INVALID_INSTANCE_INITIALIZATION", "DUPLICATE_PACKAGE_DECLARATION_ID")
            }?.let { unsupported(it.nodeId ?: pkg.semanticId, it.message) }
        }
        val typeDeclarations =
            (pkg.allDeclarations.filterIsInstance<ChirTypeDeclaration>() + declarations.filterIsInstance<ChirTypeDeclaration>())
                .distinctBy { it.semanticId }
        for (declaration in typeDeclarations) {
            if (declaration.typeParameters.isNotEmpty() || declaration.attributes.isNotEmpty()) {
                unsupported(declaration.semanticId, "generic or attributed type declaration")
            }
            when (declaration) {
                is ChirStructDeclaration -> {
                    if (declaration.memberDeclarations.any {
                            it !in declaration.fieldDeclarations &&
                                !(it is ChirVariableDeclaration && it.staticOwnerId == declaration.semanticId) &&
                                !(it is ChirFunctionDeclaration && it.constructedTypeId == declaration.semanticId)
                        }
                    ) {
                        unsupported(declaration.semanticId, "struct members")
                    }
                }

                is ChirClassDeclaration -> {
                    if (declaration.implementedTypes.isNotEmpty() ||
                        declaration.memberDeclarations.any {
                            it !is ChirVariableDeclaration || it.attributes.isNotEmpty()
                        }
                    ) {
                        unsupported(declaration.semanticId, "class layout requiring runtime ABI")
                    }
                }

                is ChirEnumDeclaration -> {
                    if (declaration.cases.isEmpty() || declaration.cases.distinct().size != declaration.cases.size ||
                        declaration.memberDeclarations.any { it !is ChirVariableDeclaration || it.staticOwnerId != declaration.semanticId }
                    ) {
                        unsupported(declaration.semanticId, "enum layout requiring runtime ABI")
                    }
                }

                else -> {
                    unsupported(declaration.semanticId, "unsupported type declaration")
                }
            }
        }
        val types = TypeTable(typeDeclarations, pkg.name)
        val structOwners = typeDeclarations.filterIsInstance<ChirStructDeclaration>().associateBy { it.semanticId }
        localConstructors.forEach { constructor ->
            val owner = structOwners[constructor.constructedTypeId] ?: unsupported(constructor.semanticId, "missing struct constructor owner")
            validateStructInitialization(constructor, owner)
        }
        typeDeclarations.forEach {
            // Enum declarations carry names only, not payload metadata. Resolve them at typed uses.
            val type =
                when (it) {
                    is ChirStructDeclaration -> {
                        ChirStructType(it.typeDeclarationId, it.fieldDeclarations.map { field -> field.type })
                    }

                    // Class references never materialize an aggregate value or
                    // a physical heap layout in a runtime-independent plan.
                    is ChirClassDeclaration -> null

                    else -> {
                        null
                    }
                }
            if (type != null) types.resolve(ChirResolvedTypeRef(type), it.semanticId)
        }
        val definitions = functions.distinctBy { it.semanticId }
        val entries =
            if (emitPackageDefinitions) {
                listOfNotNull(pkg.packageLiteralInitFunctionId, pkg.packageInitFunctionId).distinct()
            } else {
                emptyList()
            }
        val localFunctions =
            (
                members.globalFunctions +
                    pkg.modules
                        .flatMap { it.declarations }
                        .filterIsInstance<ChirFunctionDeclaration>()
            ).associateBy { it.semanticId }
        val entryTargets =
            entries.map { id ->
                localFunctions[id] ?: unsupported(id, "missing package initialization function")
            }
        // The package partition may reference an initializer defined in a different module.
        val externalEntries =
            entryTargets
                .filter { target -> definitions.none { it.semanticId == target.semanticId } }
                .distinctBy { it.semanticId }
        val externalConstructors = localConstructors.filter { target -> definitions.none { it.semanticId == target.semanticId } }
        val imports = (members.importedFunctions + externalEntries + externalConstructors).distinctBy { it.semanticId }
        val all = definitions + imports
        if (all.map { it.semanticId }.distinct().size != all.size) unsupported(module.semanticId, "duplicate function identity")
        val symbols = all.mapIndexed { index, declaration -> declaration.semanticId to FunctionSymbol(index, declaration) }.toMap()
        val staticFields = pkg.allDeclarations.filterIsInstance<ChirVariableDeclaration>()
            .filter { it.staticOwnerId != null }
        val packageStorage = members.globalVariables + staticFields
        val globals = packageStorage + members.importedVariables
        if (globals.map { it.semanticId }.distinct().size != globals.size) unsupported(module.semanticId, "duplicate global identity")
        val globalSymbols = globals.mapIndexed { index, variable -> variable.semanticId to GlobalSymbol(index, variable) }.toMap()
        val constants =
            ConstantTable(
                types,
                all.mapIndexed { index, fn -> functionName(fn, fn in imports) to index }.toMap(),
                globals
                    .mapIndexed { index, variable ->
                        globalName(variable, variable in members.importedVariables) to index
                    }.toMap(),
                symbols.mapValues { it.value.index },
                globalSymbols.mapValues { it.value.index },
            )
        val runtimeTargets =
            listOfNotNull(pkg.packageLiteralInitFunctionId, pkg.packageInitFunctionId)
                .distinct()
                .flatMap { localFunctions[it]?.blocks.orEmpty() }
                .flatMap { it.expressions }
                .filterIsInstance<ChirGlobalInitializeExpression>()
                .mapTo(hashSetOf()) { it.target }
        val loweredGlobals = globals.map {
            lowerGlobal(
                it,
                imported = it in members.importedVariables,
                declarationOnly = !emitPackageDefinitions && it in packageStorage,
                runtimeInitialized = it.semanticId in runtimeTargets,
                types = types,
                constants = constants,
            )
        }
        val lowered = all.map {
            FunctionLowering(it, types, symbols, globalSymbols, constants, structOwners, functionName(it, it in imports)).lower(it in imports)
        }
        if (lowered.map { it.name }.distinct().size != lowered.size) unsupported(module.semanticId, "duplicate function symbol")
        return LlvmModulePlan(
            moduleName = context.moduleName(module),
            targetTriple = context.options.targetTriple,
            dataLayout = context.options.targetDataLayout,
            types = types.entries(),
            functions = lowered,
            globals = loweredGlobals,
            constants = constants.entries(),
            initializerFunctions = entries.map { symbols.getValue(it).index },
        ).also { it.validate() }
    }

    /** Constructors are overloadable and use stable identities across partitions. */
    private fun functionName(function: ChirFunctionDeclaration, imported: Boolean): String =
        if (function.constructedTypeId != null) {
            val identity = "${context.inputPackage.semanticId.value}:${function.semanticId.value}"
            "cangjie.constructor." + identity.encodeToByteArray().joinToString("") { byte ->
                (byte.toInt() and 0xff).toString(16).padStart(2, '0')
            }
        } else {
            sanitizeIdentifier(function.name, if (imported) "imported_fn" else "fn")
        }

    /**
     * Until ordinary receiver field writes have a neutral CHIR representation,
     * only fully initialized, declaration-owned struct storage is supported.
     * A delegating constructor relies on its validated callee's initialization.
     */
    private fun validateStructInitialization(function: ChirFunctionDeclaration, owner: ChirStructDeclaration) {
        val blocks = function.blocks.associateBy { it.semanticId }
        val expressions = function.blocks.flatMap { it.expressions }
        if (expressions.any { it is ChirThisConstructorCallExpression }) return
        for (field in owner.fieldDeclarations) {
            val pending = ArrayDeque<Pair<ChirSemanticId, Boolean>>()
            val seen = hashSetOf<Pair<ChirSemanticId, Boolean>>()
            pending.add((function.entryBlockId ?: unsupported(function.semanticId, "missing constructor entry block")) to false)
            while (pending.isNotEmpty()) {
                val state = pending.removeFirst()
                if (!seen.add(state)) continue
                val block = blocks[state.first] ?: unsupported(function.semanticId, "missing constructor block")
                val initialized = state.second || block.expressions.any {
                    it is ChirInstanceInitializeExpression && it.target == field.semanticId
                }
                val successors = when (val term = block.terminator) {
                    is ChirBranchTerminator -> listOf(term.targetBlockId)
                    is ChirConditionalBranchTerminator -> listOf(term.trueTargetBlockId, term.falseTargetBlockId)
                    is ChirReturnTerminator -> {
                        if (!initialized) unsupported(function.semanticId, "struct constructor can return without initializing field ${field.semanticId}")
                        emptyList()
                    }
                    null -> unsupported(block.semanticId, "missing struct constructor terminator")
                    else -> unsupported(term.semanticId, "struct constructor terminator")
                }
                successors.forEach { pending.add(it to initialized) }
            }
        }
    }

    /** Use semantic identities rather than owner or field display names for static storage. */
    private fun globalName(variable: ChirVariableDeclaration, imported: Boolean): String =
        if (variable.staticOwnerId != null) {
            val qualifiedId = "${context.inputPackage.semanticId.value}:${variable.semanticId.value}"
            "cangjie.static." + qualifiedId.encodeToByteArray().joinToString("") { byte ->
                (byte.toInt() and 0xff).toString(16).padStart(2, '0')
            }
        } else {
            sanitizeIdentifier(variable.name, if (imported) "imported_global" else "global")
        }

    private fun lowerGlobal(
        variable: ChirVariableDeclaration,
        imported: Boolean,
        declarationOnly: Boolean,
        runtimeInitialized: Boolean,
        types: TypeTable,
        constants: ConstantTable,
    ): PlanGlobal {
        val id = variable.semanticId
        val attributes = variable.attributes.filterIsInstance<ChirStringAttribute>()
        if (attributes.size != variable.attributes.size ||
            attributes.any { it.key !in setOf("initializer", "linkage", "visibility", "align") } ||
            attributes.map { it.key }.distinct().size != attributes.size
        ) {
            unsupported(id, "global attributes")
        }
        val attrs = attributes.associate { it.key to it.value }
        val linkage =
            when (attrs["linkage"]) {
                null, "external" -> PlanGlobalLinkage.EXTERNAL
                "internal" -> PlanGlobalLinkage.INTERNAL
                "private" -> PlanGlobalLinkage.PRIVATE
                else -> unsupported(id, "global linkage")
            }
        val visibility =
            when (attrs["visibility"]) {
                null, "default" -> PlanGlobalVisibility.DEFAULT
                "hidden" -> PlanGlobalVisibility.HIDDEN
                "protected" -> PlanGlobalVisibility.PROTECTED
                else -> unsupported(id, "global visibility")
            }
        val alignment = attrs["align"]?.let { it.toLongOrNull() ?: unsupported(id, "global alignment") } ?: 0L
        if (attrs.containsKey("align") && alignment <= 0) unsupported(id, "global alignment")
        val type = types.resolve(variable.type, id)
        if (types.kind(type) == PlanTypeKind.VOID) unsupported(id, "void global")
        if (types.containsManagedReference(type)) unsupported(id, "managed global storage requires GC root metadata")
        if (declarationOnly) {
            // Every split module uses the same symbol; only the package partition defines it.
            if (linkage != PlanGlobalLinkage.EXTERNAL) unsupported(id, "split module requires externally linked package storage")
            return PlanGlobal(
                name = globalName(variable, imported = false),
                type = type,
                mutable = variable.mutable || runtimeInitialized,
                initializerBits = null,
                linkage = linkage,
                visibility = visibility,
                alignment = alignment,
            )
        }
        val literal = attrs["initializer"]
        val typed = variable.initializer
        if (typed != null && (typed.type != variable.type || literal != null)) unsupported(id, "conflicting typed initializer")
        if (imported && (literal != null || typed != null)) unsupported(id, "initializer on imported global")
        if (!imported && !runtimeInitialized && literal == null && typed == null &&
            types.kind(type) in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT)
        ) {
            unsupported(id, "aggregate global requires an explicit initializer")
        }
        val constantIndex =
            if (typed != null) {
                constants.lowerTyped(typed, id)
            } else if (!imported && literal != null && constants.requiresTable(type, literal)) {
                constants.parse(type, literal, id)
            } else {
                null
            }
        val initializer =
            if (imported || constantIndex != null) {
                null
            } else if (literal == null || literal == "zeroinitializer") {
                0L
            } else {
                types.constantBits(ChirConstantValue(id, variable.type, literal), type)
            }
        return PlanGlobal(
            globalName(variable, imported),
            type,
            imported || variable.mutable || runtimeInitialized,
            initializer,
            linkage,
            visibility,
            alignment,
            initializerConstantIndex = constantIndex,
        )
    }

    private class TypeTable(
        declarations: List<ChirTypeDeclaration>,
        private val packageName: String,
    ) {
        private val types = linkedMapOf<Any, PlanType>()
        private val structDeclarations = declarations.filterIsInstance<ChirStructDeclaration>()
        private val structs =
            structDeclarations.associateBy {
                llvmNominalTypeName(
                    ChirStructType(it.typeDeclarationId),
                )
            }
        private val classes =
            declarations.filterIsInstance<ChirClassDeclaration>().associateBy {
                llvmNominalTypeName(
                    ChirClassType(it.typeDeclarationId),
                )
            }
        private val classLayouts = ClassFieldLayouts(classes.values.toList(), packageName)
        private val enums = declarations.filterIsInstance<ChirEnumDeclaration>().associateBy { llvmNominalTypeName(ChirEnumType(it.typeDeclarationId)) }
        private val resolving = mutableSetOf<String>()
        private val enumCases = mutableMapOf<String, List<String>>()

        init {
            require(structs.size + classes.size + enums.size == declarations.size) { "duplicate nominal type name" }
        }

        fun prepareClassPayload(id: ChirSemanticId, imported: Set<ChirSemanticId>): ClassPayloadShape {
            val logical = classLayouts.layout(id)
            var cursor: ClassFieldLayout? = logical
            while (cursor != null) {
                val declaration = cursor.declaration
                if (declaration.semanticId in imported || declaration.attributes.isNotEmpty() ||
                    declaration.implementedTypes.isNotEmpty()
                ) unsupported(id, "fixed payload requires a local, unattributed class hierarchy")
                cursor = cursor.parentId?.let(classLayouts::layout)
            }
            val validated = hashSetOf<ChirSemanticId>()
            val active = hashSetOf<ChirSemanticId>()
            fun validateField(ref: ChirTypeRef, fieldId: ChirSemanticId) {
                when (val type = (ref as? ChirResolvedTypeRef)?.type) {
                    is ChirPrimitiveType -> if (type == ChirPrimitiveType.UNIT || type == ChirPrimitiveType.VOID) {
                        unsupported(fieldId, "zero-size primitive payload semantics are not established")
                    }
                    is ChirClassType, is ChirCPointerType, ChirCStringType -> Unit
                    is ChirTupleType -> type.elementTypes.forEach { validateField(it, fieldId) }
                    is ChirStructType -> {
                        val owner = structDeclarations.singleOrNull {
                            type.name == it.name || (packageName.isNotBlank() && type.name == "$packageName.${it.name}")
                        } ?: unsupported(fieldId, "payload struct requires a canonical declaration")
                        if (owner.semanticId in imported || type.typeArguments.isNotEmpty() ||
                            owner.typeParameters.isNotEmpty() || owner.attributes.isNotEmpty() ||
                            (type.fieldTypes.isNotEmpty() && type.fieldTypes != owner.fieldDeclarations.map { it.type })
                        ) unsupported(fieldId, "unsupported fixed payload struct metadata")
                        if (owner.semanticId in validated) return
                        if (!active.add(owner.semanticId)) unsupported(fieldId, "recursive by-value payload struct")
                        owner.fieldDeclarations.forEach { member ->
                            if (member.attributes.isNotEmpty() || member.staticOwnerId != null) {
                                unsupported(member.semanticId, "unsupported payload struct field metadata")
                            }
                            validateField(member.type, member.semanticId)
                        }
                        active.remove(owner.semanticId)
                        validated.add(owner.semanticId)
                    }
                    else -> unsupported(fieldId, "type has no verified fixed CJNative payload representation: $ref")
                }
            }
            val elements = logical.slots.map { slot ->
                if (slot.field.attributes.isNotEmpty()) unsupported(slot.field.semanticId, "attributed class payload field")
                validateField(slot.field.type, slot.field.semanticId)
                resolve(slot.field.type, slot.field.semanticId)
            }
            return ClassPayloadShape(logical, aggregate(PlanTypeKind.STRUCT, elements))
        }

        fun structLayout(owner: ChirStructDeclaration, id: ChirSemanticId): PlanTypeId =
            resolve(ChirResolvedTypeRef(ChirStructType(owner.typeDeclarationId, owner.fieldDeclarations.map { it.type })), id)

        fun matchesStruct(owner: ChirStructDeclaration, type: ChirTypeRef): Boolean {
            val struct = (type as? ChirResolvedTypeRef)?.type as? ChirStructType ?: return false
            return struct.typeArguments.isEmpty() &&
                struct.declarationId == owner.typeDeclarationId &&
                (struct.fieldTypes.isEmpty() || struct.fieldTypes == owner.fieldDeclarations.map { it.type })
        }

        private fun aggregate(
            kind: PlanTypeKind,
            elements: List<PlanTypeId>,
            name: String? = null,
            length: Int = 0,
        ): PlanTypeId {
            val key = PlanType(PlanTypeId(-1), kind, name = name, elements = elements, arrayLength = length)
            return types.getOrPut(key) { key.copy(id = PlanTypeId(types.size)) }.id
        }

        private fun nominal(
            name: String,
            elements: List<PlanTypeId>,
            id: ChirSemanticId,
        ): PlanTypeId {
            val normalized = name.removePrefix("%")
            val previous = types.values.firstOrNull { it.name == normalized }
            if (previous != null && previous.elements != elements) unsupported(id, "conflicting nominal layout $name")
            return aggregate(PlanTypeKind.STRUCT, elements, normalized)
        }

        fun resolve(
            ref: ChirTypeRef,
            id: ChirSemanticId,
        ): PlanTypeId {
            val primitive = (ref as? ChirResolvedTypeRef)?.type
            when (primitive) {
                is ChirVArrayType -> {
                    val length = primitive.size
                    if (length !in 0..Int.MAX_VALUE.toLong()) unsupported(id, "VArray length exceeds structured LLVM plan range")
                    return aggregate(PlanTypeKind.ARRAY, listOf(resolve(primitive.elementType, id)), length = length.toInt())
                }

                is ChirRawArrayType -> unsupported(id, "dynamic RawArray requires runtime allocation ABI")

                is ChirTupleType -> {
                    return aggregate(PlanTypeKind.STRUCT, primitive.elementTypes.map { resolve(it, id) })
                }

                is ChirClassType -> {
                    classLayouts.resolve(primitive, id)
                    // CJNative distinguishes managed references from native
                    // pointers. This only transports an existing reference;
                    // allocation, roots and barriers still require runtime support.
                    return pointer(addressSpace = 1)
                }

                is ChirEnumType -> {
                    // This is the legacy tag-only value representation, not the native runtime enum ABI.
                    if (primitive.typeArguments.isNotEmpty() || primitive.cases.isEmpty() ||
                        primitive.cases.any { it.payloadTypes.isNotEmpty() } ||
                        primitive.cases
                            .map { it.name }
                            .distinct()
                            .size != primitive.cases.size
                    ) {
                        unsupported(id, "enum requires explicit payload-free case metadata")
                    }
                    val name = llvmNominalTypeName(primitive)
                    val names = primitive.cases.map { it.name }
                    if (enums[name]?.cases?.let { it != names } == true) unsupported(id, "conflicting enum cases $name")
                    val previous = enumCases.putIfAbsent(name, names)
                    if (previous != null && previous != names) unsupported(id, "conflicting enum cases $name")
                    return nominal(name, listOf(resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), id)), id)
                }

                is ChirBoxType -> {
                    val name = llvmNominalTypeName(primitive)
                    if (!resolving.add(name)) unsupported(id, "recursive by-value box $name")
                    try {
                        return nominal(name, listOf(resolve(primitive.boxedType, id)), id)
                    } finally {
                        resolving.remove(name)
                    }
                }

                is ChirStructType -> {
                    if (primitive.typeArguments.isNotEmpty()) unsupported(id, "generic struct")
                    val owner = structDeclarations.singleOrNull {
                        primitive.declarationId == it.typeDeclarationId
                    }
                    val name = llvmNominalTypeName(if (owner == null) primitive else ChirStructType(owner.typeDeclarationId))
                    if (!resolving.add(name)) unsupported(id, "recursive by-value struct $name")
                    try {
                        val declared = owner?.fieldDeclarations?.map { it.type }
                        val fields = if (primitive.fieldTypes.isEmpty() && declared != null) declared else primitive.fieldTypes
                        val elements = fields.map { resolve(it, id) }
                        if (declared != null &&
                            declared.map { resolve(it, id) } != elements
                        ) {
                            unsupported(id, "conflicting struct layout $name")
                        }
                        val prior = types.values.firstOrNull { it.name == name.removePrefix("%") }
                        if (prior != null && prior.elements != elements) unsupported(id, "conflicting struct layout $name")
                        return aggregate(PlanTypeKind.STRUCT, elements, name.removePrefix("%"))
                    } finally {
                        resolving.remove(name)
                    }
                }

                else -> {
                    Unit
                }
            }

            if (primitive is ChirCPointerType || primitive is ChirRefType || primitive is ChirCStringType ||
                primitive is ChirFunctionType
            ) {
                return pointer()
            }
            val floatKind =
                when (primitive) {
                    ChirPrimitiveType.FLOAT32 -> PlanTypeKind.FLOAT
                    ChirPrimitiveType.FLOAT64 -> PlanTypeKind.DOUBLE
                    else -> null
                }
            if (floatKind != null) {
                return types
                    .getOrPut(floatKind to 0) {
                        PlanType(PlanTypeId(types.size), floatKind)
                    }.id
            }
            val width =
                when (primitive) {
                    ChirPrimitiveType.UNIT, ChirPrimitiveType.VOID -> 0
                    ChirPrimitiveType.BOOL -> 1
                    ChirPrimitiveType.INT8, ChirPrimitiveType.UINT8 -> 8
                    ChirPrimitiveType.INT16, ChirPrimitiveType.UINT16 -> 16
                    ChirPrimitiveType.INT32, ChirPrimitiveType.UINT32, ChirPrimitiveType.RUNE -> 32
                    ChirPrimitiveType.INT64, ChirPrimitiveType.UINT64 -> 64
                    else -> unsupported(id, "type $ref")
                }
            return types
                .getOrPut((if (width == 0) PlanTypeKind.VOID else PlanTypeKind.INTEGER) to width) {
                    PlanType(PlanTypeId(types.size), if (width == 0) PlanTypeKind.VOID else PlanTypeKind.INTEGER, width)
                }.id
        }

        fun pointer(addressSpace: Int = 0): PlanTypeId =
            types.getOrPut(PlanTypeKind.POINTER to addressSpace) {
                PlanType(PlanTypeId(types.size), PlanTypeKind.POINTER, addressSpace = addressSpace)
            }.id

        fun containsManagedReference(id: PlanTypeId): Boolean {
            val type = record(id)
            return (type.kind == PlanTypeKind.POINTER && type.addressSpace == 1) ||
                type.elements.any(::containsManagedReference)
        }

        fun entries(): List<PlanType> = types.values.toList()

        fun record(id: PlanTypeId): PlanType = types.values.single { it.id == id }

        fun kind(id: PlanTypeId): PlanTypeKind = record(id).kind

        fun isFloat(id: PlanTypeId): Boolean = kind(id) in setOf(PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE)

        fun width(id: PlanTypeId): Int =
            when (kind(id)) {
                PlanTypeKind.FLOAT -> 32
                PlanTypeKind.DOUBLE -> 64
                else -> types.values.single { it.id == id }.bitWidth
            }

        private fun integerLiteral(
            value: ChirConstantValue,
            type: PlanTypeId,
        ): Long {
            val width = width(type)
            if (width == 0) unsupported(value.semanticId, "void constant")
            val literalText =
                when (value.literal.lowercase()) {
                    "true" -> if (width == 1) "1" else unsupported(value.semanticId, "boolean literal type")
                    "false" -> if (width == 1) "0" else unsupported(value.semanticId, "boolean literal type")
                    else -> value.literal
                }
            val integer = literalText.toBigIntegerOrNull() ?: unsupported(value.semanticId, "integer literal $literalText")
            if (integer.bitLength() > width || (integer.signum() < 0 && integer.bitLength() >= width)) {
                unsupported(value.semanticId, "integer literal out of range")
            }
            val literal = integer.toLong()
            return literal
        }

        /** Transport IEEE 754 bits, not a decimal string, across JNI. LLVM hex literals use double encoding. */
        private fun floatingLiteral(
            value: ChirConstantValue,
            type: PlanTypeId,
        ): Long {
            val text = value.literal
            val isFloat32 = kind(type) == PlanTypeKind.FLOAT
            if (text.startsWith("0x", ignoreCase = true) && !text.contains('p', ignoreCase = true)) {
                val bits =
                    text.substring(2).toULongOrNull(16)?.toLong()
                        ?: unsupported(value.semanticId, "invalid floating hex literal $text")
                val double = Double.fromBits(bits)
                return if (isFloat32) double.toFloat().toRawBits().toLong() and 0xffffffffL else bits
            }
            return if (isFloat32) {
                val number = text.toFloatOrNull() ?: unsupported(value.semanticId, "invalid Float32 literal $text")
                number.toRawBits().toLong() and 0xffffffffL
            } else {
                val number = text.toDoubleOrNull() ?: unsupported(value.semanticId, "invalid Float64 literal $text")
                number.toRawBits()
            }
        }

        fun constantBits(
            value: ChirConstantValue,
            type: PlanTypeId,
        ): Long =
            when (kind(type)) {
                PlanTypeKind.ARRAY, PlanTypeKind.STRUCT -> {
                    if (value.literal != "zeroinitializer") unsupported(value.semanticId, "nonzero aggregate constant")
                    0L
                }

                PlanTypeKind.POINTER -> {
                    if (!value.literal.equals("null", ignoreCase = true)) unsupported(value.semanticId, "non-null pointer constant")
                    0L
                }

                PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE -> {
                    floatingLiteral(value, type)
                }

                else -> {
                    integerLiteral(value, type)
                }
            }
    }

    /** Restricted typed literal grammar for legacy CHIR string initializers, not an LLVM IR parser. */
    private class ConstantTable(
        private val types: TypeTable,
        private val functions: Map<String, Int>,
        private val globals: Map<String, Int>,
        private val functionIds: Map<ChirSemanticId, Int>,
        private val globalIds: Map<ChirSemanticId, Int>,
    ) {
        private val entries = mutableListOf<PlanConstant>()
        private val indices = mutableMapOf<PlanConstant, Int>()

        fun entries(): List<PlanConstant> = entries.toList()

        private fun intern(
            value: PlanConstant,
            id: ChirSemanticId,
        ): Int =
            indices.getOrPut(value) {
                if (entries.size >= 1_000_000) unsupported(id, "constant table too large")
                entries.add(value)
                entries.lastIndex
            }

        fun lowerTyped(
            value: ChirTypedConstant,
            id: ChirSemanticId,
            depth: Int = 0,
        ): Int {
            if (depth > 64) unsupported(id, "constant nesting")
            val type = types.resolve(value.type, id)
            val record = types.record(type)
            val kind = record.kind
            val constant = value.constant

            fun bits(number: Long): Int = intern(PlanConstant(type, PlanConstantKind.BITS, number), id)
            return when (constant) {
                is ChirConstant.Integer -> {
                    if (kind != PlanTypeKind.INTEGER || constant.value.bitLength() > record.bitWidth ||
                        (constant.value.signum() < 0 && constant.value.bitLength() >= record.bitWidth)
                    ) {
                        unsupported(id, "typed integer constant out of range or wrong type")
                    }
                    bits(constant.value.toLong())
                }

                is ChirConstant.Bool -> {
                    if (value.type != ChirResolvedTypeRef(ChirPrimitiveType.BOOL)) unsupported(id, "typed bool constant type")
                    bits(if (constant.value) 1 else 0)
                }

                is ChirConstant.Rune -> {
                    if (value.type != ChirResolvedTypeRef(ChirPrimitiveType.RUNE)) unsupported(id, "typed rune constant type")
                    bits(constant.codePoint.toLong())
                }

                is ChirConstant.Float16 -> {
                    unsupported(id, "Float16 requires native half lowering")
                }

                is ChirConstant.Float32 -> {
                    if (kind != PlanTypeKind.FLOAT) unsupported(id, "typed Float32 constant type")
                    bits(constant.rawBits.toLong() and 0xffffffffL)
                }

                is ChirConstant.Float64 -> {
                    if (kind != PlanTypeKind.DOUBLE) unsupported(id, "typed Float64 constant type")
                    bits(constant.rawBits)
                }

                ChirConstant.Null -> {
                    if (kind != PlanTypeKind.POINTER) unsupported(id, "typed null constant type")
                    bits(0)
                }

                ChirConstant.Zero -> {
                    if (kind == PlanTypeKind.VOID) unsupported(id, "typed void constant")
                    bits(0)
                }

                is ChirConstant.Aggregate -> {
                    if (kind != PlanTypeKind.ARRAY && kind != PlanTypeKind.STRUCT) unsupported(id, "typed aggregate constant type")
                    val count = if (kind == PlanTypeKind.ARRAY) record.arrayLength else record.elements.size
                    if (constant.elements.size != count) unsupported(id, "typed aggregate element count")
                    val children =
                        constant.elements.mapIndexed { index, child ->
                            val expected = if (kind == PlanTypeKind.ARRAY) record.elements.single() else record.elements[index]
                            if (types.resolve(child.type, id) != expected) unsupported(id, "typed aggregate element type")
                            lowerTyped(child, id, depth + 1)
                        }
                    intern(PlanConstant(type, PlanConstantKind.AGGREGATE, references = children), id)
                }

                is ChirConstant.SymbolAddress -> {
                    if (kind != PlanTypeKind.POINTER) unsupported(id, "typed address constant type")
                    val function = constant.kind == ChirConstantSymbolKind.FUNCTION
                    val index =
                        (if (function) functionIds else globalIds)[constant.target]
                            ?: unsupported(id, "unknown typed constant symbol ${constant.target}")
                    intern(
                        PlanConstant(
                            type,
                            if (function) PlanConstantKind.FUNCTION_ADDRESS else PlanConstantKind.GLOBAL_ADDRESS,
                            references = listOf(index),
                        ),
                        id,
                    )
                }

                is ChirConstant.Text -> {
                    unsupported(id, "typed string requires runtime ABI")
                }

                is ChirConstant.LegacyText -> {
                    unsupported(id, "legacy payload in typed constant")
                }
            }
        }

        fun requiresTable(
            type: PlanTypeId,
            literal: String,
        ): Boolean =
            when (types.kind(type)) {
                PlanTypeKind.ARRAY, PlanTypeKind.STRUCT -> literal.trim() != "zeroinitializer"
                PlanTypeKind.POINTER -> literal.trim().startsWith("@")
                else -> false
            }

        fun parse(
            type: PlanTypeId,
            text: String,
            id: ChirSemanticId,
        ): Int {
            if (text.length > 1_000_000) unsupported(id, "constant literal too large")
            val tokens = Regex("[^\\s,{}\\[\\]]+|[,{}\\[\\]]").findAll(text).map { it.value }.toList()
            var cursor = 0

            fun take(): String = tokens.getOrNull(cursor++) ?: unsupported(id, "truncated constant literal")

            fun expect(token: String) {
                if (take() != token) unsupported(id, "expected constant token $token")
            }

            fun typeTokens(
                ref: PlanTypeId,
                depth: Int,
            ) {
                if (depth > 64) unsupported(id, "constant type nesting")
                val record = types.record(ref)
                when (record.kind) {
                    PlanTypeKind.INTEGER -> {
                        expect("i${record.bitWidth}")
                    }

                    PlanTypeKind.FLOAT -> {
                        expect("float")
                    }

                    PlanTypeKind.DOUBLE -> {
                        expect("double")
                    }

                    PlanTypeKind.POINTER -> {
                        expect("ptr")
                    }

                    PlanTypeKind.ARRAY -> {
                        expect("[")
                        expect(record.arrayLength.toString())
                        expect("x")
                        typeTokens(record.elements.single(), depth + 1)
                        expect("]")
                    }

                    PlanTypeKind.STRUCT -> {
                        if (record.name != null) {
                            expect("%${record.name}")
                        } else {
                            expect("{")
                            record.elements.forEachIndexed { i, child ->
                                if (i != 0) expect(",")
                                typeTokens(child, depth + 1)
                            }
                            expect("}")
                        }
                    }

                    else -> {
                        unsupported(id, "constant type")
                    }
                }
            }

            fun intern(value: PlanConstant): Int =
                indices.getOrPut(value) {
                    if (entries.size >= 1_000_000) unsupported(id, "constant table too large")
                    entries.add(value)
                    entries.lastIndex
                }

            fun read(
                ref: PlanTypeId,
                depth: Int,
            ): Int {
                if (depth > 64) unsupported(id, "constant nesting")
                val record = types.record(ref)
                val token = take()
                if (token == "zeroinitializer") return intern(PlanConstant(ref, PlanConstantKind.BITS))
                if (record.kind == PlanTypeKind.ARRAY || record.kind == PlanTypeKind.STRUCT) {
                    val array = record.kind == PlanTypeKind.ARRAY
                    if (token != if (array) "[" else "{") unsupported(id, "aggregate literal delimiter")
                    val count = if (array) record.arrayLength else record.elements.size
                    if (count > tokens.size) unsupported(id, "aggregate literal element count")
                    val children =
                        List(count) { index ->
                            if (index != 0) expect(",")
                            val child = if (array) record.elements.single() else record.elements[index]
                            typeTokens(child, depth + 1)
                            read(child, depth + 1)
                        }
                    expect(if (array) "]" else "}")
                    return intern(PlanConstant(ref, PlanConstantKind.AGGREGATE, references = children))
                }
                if (record.kind == PlanTypeKind.POINTER && token.startsWith("@")) {
                    val name = token.drop(1)
                    val function = functions[name]
                    val global = globals[name]
                    if (function != null && global == null) {
                        return intern(PlanConstant(ref, PlanConstantKind.FUNCTION_ADDRESS, references = listOf(function)))
                    }
                    if (global != null && function == null) {
                        return intern(PlanConstant(ref, PlanConstantKind.GLOBAL_ADDRESS, references = listOf(global)))
                    }
                    unsupported(id, "unknown or ambiguous constant symbol $name")
                }
                // The existing scalar decoder uses the resolved plan type, not the source type.
                val bits = types.constantBits(ChirConstantValue(id, ChirResolvedTypeRef(ChirPrimitiveType.VOID), token), ref)
                return intern(PlanConstant(ref, PlanConstantKind.BITS, bits))
            }
            val result = read(type, 0)
            if (cursor != tokens.size) unsupported(id, "trailing constant literal tokens")
            return result
        }
    }

    private data class GlobalSymbol(
        val index: Int,
        val declaration: ChirVariableDeclaration,
    )

    private data class FunctionSymbol(
        val index: Int,
        val declaration: ChirFunctionDeclaration,
    )

    private class FunctionLowering(
        private val function: ChirFunctionDeclaration,
        private val types: TypeTable,
        private val symbols: Map<ChirSemanticId, FunctionSymbol>,
        private val globals: Map<ChirSemanticId, GlobalSymbol>,
        private val constants: ConstantTable,
        private val structOwners: Map<ChirSemanticId, ChirStructDeclaration>,
        private val functionName: String,
    ) {
        private data class Allocation(val pointer: PlanValueId, val owner: ChirStructDeclaration, val type: PlanTypeId)
        private val allocations = linkedMapOf<ChirSemanticId, Allocation>()
        private val receiverOwner = function.constructedTypeId?.let {
            structOwners[it] ?: unsupported(function.semanticId, "class constructor requires runtime allocation ABI")
        }
        private var receiver: PlanValueId? = null
        private val instructions = mutableListOf<PlanInstruction>()
        private val values = mutableMapOf<ChirSemanticId, Pair<PlanValueId, PlanTypeId>>()
        private val sourceTypes = mutableMapOf<ChirSemanticId, ChirTypeRef>()
        private var nextValue = 0

        fun lower(imported: Boolean): PlanFunction {
            if (function.attributes.isNotEmpty()) unsupported(function.semanticId, "function attributes")
            val returnType = types.resolve(function.returnType, function.semanticId)
            val receiverParameter = receiverOwner?.let {
                if (types.containsManagedReference(types.structLayout(it, function.semanticId))) {
                    unsupported(function.semanticId, "struct constructor storage containing managed references requires GC support")
                }
                if (types.kind(returnType) != PlanTypeKind.VOID) unsupported(function.semanticId, "constructor must return Unit")
                PlanParameter("receiver", types.pointer(), PlanValueId(nextValue++)).also { parameter ->
                    receiver = parameter.value
                }
            }
            val params = listOfNotNull(receiverParameter) +
                function.parameters.map { parameter ->
                    if (parameter.attributes.isNotEmpty()) unsupported(parameter.semanticId, "parameter attributes")
                    val type = types.resolve(parameter.type, parameter.semanticId)
                    if (types.kind(type) == PlanTypeKind.VOID) unsupported(parameter.semanticId, "void parameter")
                    val value = define(parameter.semanticId, type, parameter.type)
                    PlanParameter(sanitizeIdentifier(parameter.name, "arg"), type, value)
                }
            val name = functionName
            if (imported) return PlanFunction(name, returnType, params, emptyList())
            val orderedBlocks = orderBlocks()
            val blockIds = orderedBlocks.mapIndexed { index, block -> block.semanticId to PlanBlockId(index) }.toMap()
            // Reserve SSA identities before lowering any block: PHI backedges may refer to later definitions.
            for (block in orderedBlocks) {
                for (expression in block.expressions) {
                    if (expression is ChirGlobalInitializeExpression || expression is ChirInstanceInitializeExpression ||
                        expression is ChirConstructorDelegationExpression
                    ) continue
                    if (expression is ChirObjectAllocateExpression) {
                        val owner = structOwners[expression.allocatedTypeId]
                            ?: unsupported(expression.semanticId, "class allocation requires runtime ABI")
                        if (!types.matchesStruct(owner, expression.instanceType)) {
                            unsupported(expression.semanticId, "allocation type does not match struct owner")
                        }
                        val layout = types.structLayout(owner, expression.semanticId)
                        if (types.containsManagedReference(layout)) {
                            unsupported(expression.semanticId, "struct allocation containing managed references requires GC support")
                        }
                        if (allocations.put(expression.semanticId, Allocation(PlanValueId(nextValue++), owner, layout)) != null) {
                            unsupported(expression.semanticId, "duplicate construction handle")
                        }
                        continue
                    }
                    if (expression is ChirMemoryExpression &&
                        ChirMemoryOperation.parse(expression.operation) == ChirMemoryOperation.STORE
                    ) {
                        continue
                    }
                    val type = expression.resultType ?: unsupported(expression.semanticId, "expression without result")
                    val loweredType = types.resolve(type, expression.semanticId)
                    if (expression is ChirCallExpression && types.kind(loweredType) == PlanTypeKind.VOID) continue
                    define(expression.semanticId, loweredType, type)
                }
            }
            val blocks =
                orderedBlocks.map { block ->
                    instructions.clear()
                    if (block.semanticId == function.entryBlockId) {
                        // A static slot per allocation site is reused in loops.
                        // Only loaded aggregate values escape the constructor call.
                        allocations.values.forEach { allocation ->
                            instructions += PlanInstruction(
                                allocation.pointer, types.pointer(), PlanOpcode.ALLOCA,
                                listOf(PlanOperand.Type(allocation.type), integer(1), PlanOperand.SignedInteger(0)),
                            )
                        }
                    }
                    lowerBlock(block, returnType, blockIds)
                    PlanBlock(blockIds.getValue(block.semanticId), sanitizeIdentifier(block.name, "bb"), instructions.toList())
                }
            return PlanFunction(name, returnType, params, blocks)
        }

        /** Reverse postorder puts dominating definitions before their uses; backedges remain explicit block IDs. */
        private fun orderBlocks(): List<ChirBlock> {
            val blocks = function.blocks.associateBy { it.semanticId }
            if (blocks.size != function.blocks.size) unsupported(function.semanticId, "duplicate block ID")
            val entry = blocks[function.entryBlockId] ?: unsupported(function.semanticId, "missing entry block")
            val visited = mutableSetOf<ChirSemanticId>()
            val postorder = mutableListOf<ChirBlock>()
            val stack = ArrayDeque<Pair<ChirBlock, Boolean>>()
            stack.add(entry to false)
            while (stack.isNotEmpty()) {
                val (block, finished) = stack.removeLast()
                if (finished) {
                    postorder += block
                    continue
                }
                if (!visited.add(block.semanticId)) continue
                stack.add(block to true)
                val targets =
                    when (val terminator = block.terminator) {
                        is ChirBranchTerminator -> listOf(terminator.targetBlockId)
                        is ChirConditionalBranchTerminator -> listOf(terminator.trueTargetBlockId, terminator.falseTargetBlockId)
                        is ChirReturnTerminator -> emptyList()
                        null -> unsupported(block.semanticId, "missing reachable terminator")
                        else -> unsupported(terminator.semanticId, "terminator ${terminator::class.simpleName}")
                    }
                for (target in targets.asReversed()) {
                    if (target == function.entryBlockId) unsupported(block.semanticId, "branch to entry block")
                    val successor = blocks[target] ?: unsupported(block.semanticId, "unknown branch target")
                    if (target !in visited) stack.add(successor to false)
                }
            }
            if (visited.size != blocks.size) unsupported(function.semanticId, "unreachable blocks")
            return postorder.asReversed()
        }

        private fun lowerBlock(
            block: ChirBlock,
            returnType: PlanTypeId,
            blockIds: Map<ChirSemanticId, PlanBlockId>,
        ) {
            for (expression in block.expressions) {
                when (expression) {
                    is ChirObjectAllocateExpression -> continue
                    is ChirObjectConstructExpression -> {
                        lowerConstruction(expression)
                        continue
                    }
                    is ChirConstructorDelegationExpression -> {
                        lowerDelegation(expression)
                        continue
                    }
                    is ChirInstanceInitializeExpression -> {
                        lowerInstanceInitialization(expression)
                        continue
                    }
                    else -> Unit
                }
                if (expression is ChirCallExpression) {
                    lowerCall(expression)
                    continue
                }
                if (expression is ChirGlobalInitializeExpression) {
                    val target = globals[expression.target] ?: unsupported(expression.semanticId, "unknown runtime initialization target")
                    val address = PlanValueId(nextValue++)
                    instructions +=
                        PlanInstruction(address, types.pointer(), PlanOpcode.GLOBAL_ADDRESS, listOf(PlanOperand.Global(target.index)))
                    instructions +=
                        PlanInstruction(
                            null,
                            null,
                            PlanOpcode.STORE,
                            listOf(PlanOperand.Value(address), operand(expression.value), PlanOperand.SignedInteger(0)),
                        )
                    continue
                }
                if (expression is ChirMemoryExpression) {
                    lowerMemory(expression)
                    continue
                }
                if (expression is ChirUnaryExpression) {
                    lowerUnary(expression)
                    continue
                }
                if (expression is ChirOtherExpression) {
                    if (ChirOtherOperation.parse(expression.operation) == ChirOtherOperation.PHI) {
                        lowerPhi(expression, blockIds)
                    } else {
                        lowerOther(expression)
                    }
                    continue
                }
                if (expression !is ChirBinaryExpression) unsupported(expression.semanticId, "expression ${expression::class.simpleName}")
                val unsigned = (expression.left.type as? ChirResolvedTypeRef)?.type in unsignedTypes
                val leftType = types.resolve(expression.left.type, expression.left.semanticId)
                val opcode =
                    if (types.isFloat(leftType)) {
                        floatBinaryOpcode(expression)
                    } else {
                        when (ChirBinaryOperator.parse(expression.operator)) {
                            ChirBinaryOperator.ADD -> PlanOpcode.ADD
                            ChirBinaryOperator.SUB -> PlanOpcode.SUBTRACT
                            ChirBinaryOperator.MUL -> PlanOpcode.MULTIPLY
                            ChirBinaryOperator.SIGNED_DIV -> if (unsigned) PlanOpcode.UDIV else PlanOpcode.SDIV
                            ChirBinaryOperator.UNSIGNED_DIV -> PlanOpcode.UDIV
                            ChirBinaryOperator.SIGNED_REM -> if (unsigned) PlanOpcode.UREM else PlanOpcode.SREM
                            ChirBinaryOperator.UNSIGNED_REM -> PlanOpcode.UREM
                            ChirBinaryOperator.BIT_AND -> PlanOpcode.AND
                            ChirBinaryOperator.BIT_OR -> PlanOpcode.OR
                            ChirBinaryOperator.BIT_XOR -> PlanOpcode.XOR
                            ChirBinaryOperator.SHIFT_LEFT -> PlanOpcode.SHL
                            ChirBinaryOperator.SIGNED_SHIFT_RIGHT -> PlanOpcode.ASHR
                            ChirBinaryOperator.UNSIGNED_SHIFT_RIGHT -> PlanOpcode.LSHR
                            ChirBinaryOperator.EQUAL -> PlanOpcode.ICMP_EQ
                            ChirBinaryOperator.NOT_EQUAL -> PlanOpcode.ICMP_NE
                            ChirBinaryOperator.SIGNED_LESS -> if (unsigned) PlanOpcode.ICMP_ULT else PlanOpcode.ICMP_SLT
                            ChirBinaryOperator.SIGNED_LESS_OR_EQUAL -> if (unsigned) PlanOpcode.ICMP_ULE else PlanOpcode.ICMP_SLE
                            ChirBinaryOperator.SIGNED_GREATER -> if (unsigned) PlanOpcode.ICMP_UGT else PlanOpcode.ICMP_SGT
                            ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL -> if (unsigned) PlanOpcode.ICMP_UGE else PlanOpcode.ICMP_SGE
                            ChirBinaryOperator.UNSIGNED_LESS -> PlanOpcode.ICMP_ULT
                            ChirBinaryOperator.UNSIGNED_LESS_OR_EQUAL -> PlanOpcode.ICMP_ULE
                            ChirBinaryOperator.UNSIGNED_GREATER -> PlanOpcode.ICMP_UGT
                            ChirBinaryOperator.UNSIGNED_GREATER_OR_EQUAL -> PlanOpcode.ICMP_UGE
                            else -> unsupported(expression.semanticId, "binary operator ${expression.operator}")
                        }
                    }
                val type = types.resolve(expression.resultType, expression.semanticId)
                val rightType = types.resolve(expression.right.type, expression.right.semanticId)
                if (types.width(leftType) == 0 || leftType != rightType ||
                    (if (opcode.isIntegerComparison || opcode.isFloatComparison) types.width(type) != 1 else type != leftType)
                ) {
                    unsupported(expression.semanticId, "binary operation type mismatch")
                }
                val left = operand(expression.left)
                val right = operand(expression.right)
                val result = values.getValue(expression.semanticId).first
                instructions += PlanInstruction(result, type, opcode, listOf(left, right))
            }
            when (val terminator = block.terminator) {
                is ChirReturnTerminator -> {
                    lowerReturn(terminator, returnType)
                }

                is ChirBranchTerminator -> {
                    instructions +=
                        PlanInstruction(
                            null,
                            null,
                            PlanOpcode.BRANCH,
                            listOf(PlanOperand.Block(blockIds.getValue(terminator.targetBlockId))),
                        )
                }

                is ChirConditionalBranchTerminator -> {
                    if (types.width(types.resolve(terminator.condition.type, terminator.semanticId)) != 1) {
                        unsupported(terminator.semanticId, "conditional branch requires boolean")
                    }
                    instructions +=
                        PlanInstruction(
                            null,
                            null,
                            PlanOpcode.CONDITIONAL_BRANCH,
                            listOf(
                                operand(terminator.condition),
                                PlanOperand.Block(blockIds.getValue(terminator.trueTargetBlockId)),
                                PlanOperand.Block(blockIds.getValue(terminator.falseTargetBlockId)),
                            ),
                        )
                }

                null -> unsupported(block.semanticId, "missing reachable terminator")
                else -> {
                    unsupported(terminator.semanticId, "terminator ${terminator::class.simpleName}")
                }
            }
        }

        private fun floatBinaryOpcode(expression: ChirBinaryExpression): PlanOpcode =
            when (ChirBinaryOperator.parse(expression.operator)) {
                ChirBinaryOperator.ADD -> PlanOpcode.FADD
                ChirBinaryOperator.SUB -> PlanOpcode.FSUB
                ChirBinaryOperator.MUL -> PlanOpcode.FMUL
                ChirBinaryOperator.SIGNED_DIV -> PlanOpcode.FDIV
                ChirBinaryOperator.SIGNED_REM -> PlanOpcode.FREM
                ChirBinaryOperator.EQUAL, ChirBinaryOperator.FLOAT_EQUAL -> PlanOpcode.FCMP_OEQ
                ChirBinaryOperator.NOT_EQUAL, ChirBinaryOperator.FLOAT_NOT_EQUAL -> PlanOpcode.FCMP_UNE
                ChirBinaryOperator.SIGNED_LESS, ChirBinaryOperator.FLOAT_LESS -> PlanOpcode.FCMP_OLT
                ChirBinaryOperator.SIGNED_LESS_OR_EQUAL, ChirBinaryOperator.FLOAT_LESS_OR_EQUAL -> PlanOpcode.FCMP_OLE
                ChirBinaryOperator.SIGNED_GREATER, ChirBinaryOperator.FLOAT_GREATER -> PlanOpcode.FCMP_OGT
                ChirBinaryOperator.SIGNED_GREATER_OR_EQUAL, ChirBinaryOperator.FLOAT_GREATER_OR_EQUAL -> PlanOpcode.FCMP_OGE
                else -> unsupported(expression.semanticId, "floating operator ${expression.operator}")
            }

        private fun lowerUnary(expression: ChirUnaryExpression) {
            val (result, type) = values.getValue(expression.semanticId)
            val opcode =
                when (ChirUnaryOperator.parse(expression.operator)) {
                    ChirUnaryOperator.INT_NEG -> PlanOpcode.NEG
                    ChirUnaryOperator.FLOAT_NEG -> PlanOpcode.FNEG
                    ChirUnaryOperator.BIT_NOT -> PlanOpcode.BIT_NOT
                    ChirUnaryOperator.LOGICAL_NOT -> PlanOpcode.LOGICAL_NOT
                    ChirUnaryOperator.IDENTITY -> PlanOpcode.IDENTITY
                    else -> unsupported(expression.semanticId, "unary operator ${expression.operator}")
                }
            val source = types.resolve(expression.operand.type, expression.operand.semanticId)
            if (types.kind(type) == PlanTypeKind.VOID || types.kind(type) == PlanTypeKind.POINTER || source != type ||
                (opcode != PlanOpcode.IDENTITY && (opcode == PlanOpcode.FNEG) != types.isFloat(type)) ||
                (opcode == PlanOpcode.LOGICAL_NOT && types.width(type) != 1)
            ) {
                unsupported(expression.semanticId, "unary operand or result type mismatch")
            }
            instructions += PlanInstruction(result, type, opcode, listOf(operand(expression.operand)))
        }

        private fun integer(value: Long): PlanOperand.Value {
            val id = PlanValueId(nextValue++)
            val type = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), function.semanticId)
            instructions += PlanInstruction(id, type, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(value)))
            return PlanOperand.Value(id)
        }

        private fun callConstructor(
            id: ChirSemanticId,
            target: ChirSemanticId,
            owner: ChirStructDeclaration,
            storage: PlanValueId,
            arguments: List<ChirValue>,
        ) {
            val symbol = symbols[target] ?: unsupported(id, "unknown struct constructor identity")
            val declaration = symbol.declaration
            if (declaration.constructedTypeId != owner.semanticId ||
                declaration.parameters.map { it.type } != arguments.map { it.type }
            ) unsupported(id, "struct constructor owner or arguments mismatch")
            instructions += PlanInstruction(
                null, null, PlanOpcode.CALL,
                listOf(PlanOperand.Function(symbol.index), PlanOperand.Value(storage)) + arguments.map(::operand),
            )
        }

        private fun lowerConstruction(expression: ChirObjectConstructExpression) {
            val allocation = allocations[expression.allocation] ?: unsupported(expression.semanticId, "unknown construction handle")
            val (result, type) = values.getValue(expression.semanticId)
            if (!types.matchesStruct(allocation.owner, expression.resultType) || type != allocation.type) {
                unsupported(expression.semanticId, "constructed value type mismatch")
            }
            callConstructor(expression.semanticId, expression.constructor, allocation.owner, allocation.pointer, expression.arguments)
            instructions += PlanInstruction(
                result, type, PlanOpcode.LOAD,
                listOf(PlanOperand.Value(allocation.pointer), PlanOperand.SignedInteger(0)),
            )
        }

        private fun lowerDelegation(expression: ChirConstructorDelegationExpression) {
            val owner = receiverOwner ?: unsupported(expression.semanticId, "delegation outside a struct constructor")
            if (expression !is ChirThisConstructorCallExpression) unsupported(expression.semanticId, "struct superclass delegation")
            callConstructor(expression.semanticId, expression.constructor, owner, requireNotNull(receiver), expression.arguments)
        }

        private fun lowerInstanceInitialization(expression: ChirInstanceInitializeExpression) {
            val owner = receiverOwner ?: unsupported(expression.semanticId, "instance initialization outside a struct constructor")
            val fieldIndex = owner.fieldDeclarations.indexOfFirst { it.semanticId == expression.target }
            val field = owner.fieldDeclarations.getOrNull(fieldIndex) ?: unsupported(expression.semanticId, "unknown instance field")
            if (field.type != expression.value.type || field.staticOwnerId != null) unsupported(expression.semanticId, "instance field type or ownership mismatch")
            val address = PlanValueId(nextValue++)
            instructions += PlanInstruction(
                address, types.pointer(), PlanOpcode.INBOUNDS_GEP,
                listOf(
                    PlanOperand.Type(types.structLayout(owner, expression.semanticId)),
                    PlanOperand.Value(requireNotNull(receiver)), integer(0), PlanOperand.SignedInteger(fieldIndex.toLong()),
                ),
            )
            instructions += PlanInstruction(
                null, null, PlanOpcode.STORE,
                listOf(PlanOperand.Value(address), operand(expression.value), PlanOperand.SignedInteger(0)),
            )
        }

        private fun callableSignature(value: ChirValue): ChirFunctionType {
            val signature =
                (value.type as? ChirResolvedTypeRef)?.type as? ChirFunctionType
                    ?: unsupported(value.semanticId, "missing function signature")
            if (signature.receiverType != null || signature.throws) unsupported(value.semanticId, "receiver or throwing function")
            return signature
        }

        private fun directSymbol(
            value: ChirValue,
            signature: ChirFunctionType,
        ): FunctionSymbol {
            val symbol = symbols[value.semanticId] ?: unsupported(value.semanticId, "unknown direct function identity")
            val target = symbol.declaration
            if (target.constructedTypeId != null) unsupported(value.semanticId, "constructor requires explicit construction or delegation")
            if (signature.parameterTypes != target.parameters.map { it.type } || signature.returnType != target.returnType) {
                unsupported(value.semanticId, "function signature mismatch")
            }
            return symbol
        }

        private fun lowerCall(expression: ChirCallExpression) {
            val callee = expression.callee
            if (callee.attributes.isNotEmpty()) unsupported(expression.semanticId, "call attributes")
            val signature = callableSignature(callee)
            if (expression.arguments.map { it.type } != signature.parameterTypes || expression.resultType != signature.returnType) {
                unsupported(expression.semanticId, "call signature mismatch")
            }
            val parameterTypes = signature.parameterTypes.map { types.resolve(it, expression.semanticId) }
            val returnType = types.resolve(signature.returnType, expression.semanticId)
            val args = expression.arguments.map(::operand)
            val definition = values[expression.semanticId]
            val direct = callee is ChirFunctionValue || callee is ChirImportedFunctionValue
            val operands =
                if (direct) {
                    listOf(PlanOperand.Function(directSymbol(callee, signature).index)) + args
                } else {
                    listOf(operand(callee), PlanOperand.Type(returnType)) +
                        parameterTypes.zip(args).flatMap { (type, argument) -> listOf(PlanOperand.Type(type), argument) }
                }
            instructions +=
                PlanInstruction(
                    definition?.first,
                    definition?.second,
                    if (direct) PlanOpcode.CALL else PlanOpcode.INDIRECT_CALL,
                    operands,
                )
        }

        private fun lowerMemory(expression: ChirMemoryExpression) {
            val operation =
                ChirMemoryOperation.parse(expression.operation)
                    ?: unsupported(expression.semanticId, "memory operation ${expression.operation}")
            val id = expression.semanticId
            val address = expression.address
            val value = expression.value
            val alignmentValues = listOfNotNull(address, value).flatMap { it.attributes }
            if (alignmentValues.any { it !is ChirStringAttribute || it.key != "align" }) {
                unsupported(id, "memory operand attributes")
            }
            val alignment = alignmentValues.filterIsInstance<ChirStringAttribute>().firstOrNull()?.value
            val align = alignment?.toLongOrNull() ?: if (alignment == null) 0L else unsupported(id, "invalid alignment")
            if (alignment != null && (align <= 0 || align > (1L shl 32) || align and (align - 1) != 0L)) {
                unsupported(id, "invalid alignment")
            }

            fun element(ref: ChirTypeRef): PlanTypeId {
                val pointee =
                    when (val resolved = (ref as? ChirResolvedTypeRef)?.type) {
                        is ChirCPointerType -> resolved.pointeeType
                        is ChirRefType -> resolved.referencedType
                        else -> unsupported(id, "memory operation requires pointer/ref type")
                    }
                val type = types.resolve(pointee, id)
                if (types.kind(type) == PlanTypeKind.VOID) unsupported(id, "void memory element")
                if (types.containsManagedReference(type)) unsupported(id, "managed reference memory requires GC root or barrier support")
                return type
            }

            val definition = values[id]
            val result = definition?.first
            val resultType = definition?.second
            val alignmentOperand = PlanOperand.SignedInteger(align)
            val instruction =
                when (operation) {
                    ChirMemoryOperation.ALLOCA -> {
                        val allocated = element(expression.resultType ?: unsupported(id, "missing alloca result type"))
                        val count = value ?: address
                        PlanInstruction(
                            result,
                            resultType,
                            PlanOpcode.ALLOCA,
                            listOf(PlanOperand.Type(allocated), operand(count, true), alignmentOperand),
                        )
                    }

                    ChirMemoryOperation.LOAD -> {
                        if (value != null || element(address.type) != resultType) unsupported(id, "load type mismatch")
                        PlanInstruction(result, resultType, PlanOpcode.LOAD, listOf(operand(address, true), alignmentOperand))
                    }

                    ChirMemoryOperation.STORE -> {
                        val stored = value ?: unsupported(id, "missing store value")
                        if (element(address.type) != types.resolve(stored.type, id)) unsupported(id, "store type mismatch")
                        if (expression.resultType?.let { types.kind(types.resolve(it, id)) != PlanTypeKind.VOID } == true) {
                            unsupported(id, "store result type")
                        }
                        PlanInstruction(
                            null,
                            null,
                            PlanOpcode.STORE,
                            listOf(operand(address, true), operand(stored, true), alignmentOperand),
                        )
                    }

                    ChirMemoryOperation.GET_ELEMENT_BY_NAME, ChirMemoryOperation.STORE_ELEMENT_BY_NAME ->
                        unsupported(id, "named member access requires native object/field ABI")
                    ChirMemoryOperation.GET_ELEMENT_PTR, ChirMemoryOperation.GET_ELEMENT_PTR_INBOUNDS -> {
                        val index = value ?: unsupported(id, "missing GEP index")
                        val element = element(address.type)
                        if (element(expression.resultType ?: unsupported(id, "missing GEP result type")) != element) {
                            unsupported(id, "GEP element type mismatch")
                        }
                        val opcode = if (operation == ChirMemoryOperation.GET_ELEMENT_PTR) PlanOpcode.GEP else PlanOpcode.INBOUNDS_GEP
                        PlanInstruction(
                            result,
                            resultType,
                            opcode,
                            listOf(PlanOperand.Type(element), operand(address, true), operand(index, true)),
                        )
                    }
                }
            instructions += instruction
        }

        private fun constantIndex(value: ChirValue): Long {
            if (value !is ChirConstantValue || value.attributes.isNotEmpty() ||
                types.kind(types.resolve(value.type, value.semanticId)) != PlanTypeKind.INTEGER
            ) {
                unsupported(value.semanticId, "aggregate index requires integer constant")
            }
            val index =
                when (val constant = value.constant) {
                    is ChirConstant.Integer -> {
                        try {
                            constant.value.longValueExact()
                        } catch (
                            _: ArithmeticException,
                        ) {
                            unsupported(value.semanticId, "aggregate index out of range")
                        }
                    }

                    is ChirConstant.LegacyText -> {
                        constant.text.toLongOrNull() ?: unsupported(value.semanticId, "invalid aggregate index")
                    }

                    else -> {
                        unsupported(value.semanticId, "invalid aggregate index")
                    }
                }
            if (index !in 0..Int.MAX_VALUE.toLong()) unsupported(value.semanticId, "aggregate index out of range")
            return index
        }

        private fun lowerAggregate(
            expression: ChirOtherExpression,
            operation: ChirOtherOperation,
        ) {
            val id = expression.semanticId
            val (result, type) = values.getValue(id)
            val operands = expression.operands
            if (operation == ChirOtherOperation.TUPLE_PACK) {
                val tuple =
                    (expression.resultType as? ChirResolvedTypeRef)?.type as? ChirTupleType
                        ?: unsupported(id, "tuple_pack requires tuple result")
                if (tuple.elementTypes != operands.map { it.type }) unsupported(id, "tuple_pack element type mismatch")
                var current = if (operands.isEmpty()) result else PlanValueId(nextValue++)
                instructions += PlanInstruction(current, type, PlanOpcode.ZERO_AGGREGATE, emptyList())
                operands.forEachIndexed { index, value ->
                    val next = if (index == operands.lastIndex) result else PlanValueId(nextValue++)
                    instructions +=
                        PlanInstruction(
                            next,
                            type,
                            PlanOpcode.INSERT_VALUE,
                            listOf(PlanOperand.Value(current), operand(value), PlanOperand.SignedInteger(index.toLong())),
                        )
                    current = next
                }
                return
            }
            if (operation == ChirOtherOperation.INDEXED_GEP || operation == ChirOtherOperation.INDEXED_INBOUNDS_GEP) {
                if (operands.size < 2) unsupported(id, "indexed GEP needs pointer and indices")

                fun pointee(ref: ChirTypeRef): PlanTypeId {
                    val target =
                        when (val resolved = (ref as? ChirResolvedTypeRef)?.type) {
                            is ChirCPointerType -> resolved.pointeeType
                            is ChirRefType -> resolved.referencedType
                            else -> unsupported(id, "indexed GEP requires pointer")
                        }
                    return types.resolve(target, id)
                }
                val element = pointee(operands[0].type)
                var current = types.record(element)
                val indices = mutableListOf<PlanOperand>(operand(operands[1]))
                for (index in operands.drop(2)) {
                    when (current.kind) {
                        PlanTypeKind.STRUCT -> {
                            val field = constantIndex(index)
                            val next = current.elements.getOrNull(field.toInt()) ?: unsupported(id, "GEP field out of bounds")
                            indices += PlanOperand.SignedInteger(field)
                            current = types.record(next)
                        }

                        PlanTypeKind.ARRAY -> {
                            indices += operand(index)
                            current = types.record(current.elements.single())
                        }

                        else -> {
                            unsupported(id, "GEP index traverses scalar")
                        }
                    }
                }
                if (pointee(expression.resultType ?: unsupported(id, "missing GEP result")) != current.id) {
                    unsupported(id, "indexed GEP result element type mismatch")
                }
                val opcode = if (operation == ChirOtherOperation.INDEXED_GEP) PlanOpcode.GEP else PlanOpcode.INBOUNDS_GEP
                instructions += PlanInstruction(result, type, opcode, listOf(PlanOperand.Type(element), operand(operands[0])) + indices)
                return
            }
            val insert = operation == ChirOtherOperation.INSERT_VALUE
            val start = if (insert) 2 else 1
            if (operands.size <= start || (operation == ChirOtherOperation.TUPLE_EXTRACT && operands.size != 2)) {
                unsupported(id, "malformed aggregate operation")
            }
            if (operation == ChirOtherOperation.TUPLE_EXTRACT && (operands[0].type as? ChirResolvedTypeRef)?.type !is ChirTupleType) {
                unsupported(id, "tuple_extract requires tuple")
            }
            if ((operands[0].type as? ChirResolvedTypeRef)?.type is ChirClassType) {
                unsupported(id, "class reference cannot be extracted or inserted as an aggregate")
            }
            val indices = operands.drop(start).map { PlanOperand.SignedInteger(constantIndex(it)) }
            val args = operands.take(start).map(::operand)
            instructions += PlanInstruction(result, type, if (insert) PlanOpcode.INSERT_VALUE else PlanOpcode.EXTRACT_VALUE, args + indices)
        }

        private fun lowerOther(expression: ChirOtherExpression) {
            val (result, type) = values.getValue(expression.semanticId)
            if (expression.attributes.isNotEmpty()) unsupported(expression.semanticId, "other expression attributes")
            val operation = ChirOtherOperation.parse(expression.operation)
            if (operation in
                setOf(
                    ChirOtherOperation.TUPLE_PACK,
                    ChirOtherOperation.TUPLE_EXTRACT,
                    ChirOtherOperation.INSERT_VALUE,
                    ChirOtherOperation.EXTRACT_VALUE,
                    ChirOtherOperation.INDEXED_GEP,
                    ChirOtherOperation.INDEXED_INBOUNDS_GEP,
                )
            ) {
                lowerAggregate(expression, requireNotNull(operation))
                return
            }
            val opcode =
                when (operation) {
                    ChirOtherOperation.TRUNC -> PlanOpcode.TRUNC
                    ChirOtherOperation.ZEXT -> PlanOpcode.ZEXT
                    ChirOtherOperation.SEXT -> PlanOpcode.SEXT
                    ChirOtherOperation.BITCAST -> PlanOpcode.BITCAST
                    ChirOtherOperation.PTRTOINT -> PlanOpcode.PTRTOINT
                    ChirOtherOperation.INTTOPTR -> PlanOpcode.INTTOPTR
                    ChirOtherOperation.FPTRUNC -> PlanOpcode.FPTRUNC
                    ChirOtherOperation.FPEXT -> PlanOpcode.FPEXT
                    ChirOtherOperation.SITOFP -> PlanOpcode.SITOFP
                    ChirOtherOperation.UITOFP -> PlanOpcode.UITOFP
                    ChirOtherOperation.FPTOSI -> PlanOpcode.FPTOSI
                    ChirOtherOperation.FPTOUI -> PlanOpcode.FPTOUI
                    ChirOtherOperation.SELECT -> PlanOpcode.SELECT
                    else -> unsupported(expression.semanticId, "other operation ${expression.operation}")
                }
            val expected = if (opcode == PlanOpcode.SELECT) 3 else 1
            if (expression.operands.size != expected || types.kind(type) == PlanTypeKind.VOID) {
                unsupported(expression.semanticId, "invalid integer operation operands")
            }
            if (opcode in setOf(PlanOpcode.PTRTOINT, PlanOpcode.INTTOPTR, PlanOpcode.BITCAST) &&
                (types.containsManagedReference(type) || expression.operands.any { types.containsManagedReference(types.resolve(it.type, it.semanticId)) })
            ) unsupported(expression.semanticId, "managed reference casts require runtime semantics")
            val operands = expression.operands.map(::operand)
            instructions += PlanInstruction(result, type, opcode, operands)
        }

        private fun lowerPhi(
            expression: ChirOtherExpression,
            blockIds: Map<ChirSemanticId, PlanBlockId>,
        ) {
            val (result, type) = values.getValue(expression.semanticId)
            if (types.kind(type) == PlanTypeKind.VOID || expression.attributes.isNotEmpty()) {
                unsupported(expression.semanticId, "PHI type or attributes")
            }
            val incoming =
                expression.operands.flatMap { value ->
                    val pred =
                        value.attributes.filterIsInstance<ChirStringAttribute>().singleOrNull { it.key == "pred" }
                            ?: unsupported(value.semanticId, "missing or ambiguous PHI predecessor")
                    if (value.attributes.size != 1) unsupported(value.semanticId, "PHI operand attributes")
                    val predecessor =
                        blockIds[ChirSemanticId(pred.value)] ?: run {
                            val matches = function.blocks.filter { it.name == pred.value }
                            if (matches.size != 1) unsupported(value.semanticId, "unknown or ambiguous PHI predecessor")
                            blockIds.getValue(matches.single().semanticId)
                        }
                    if (types.resolve(value.type, value.semanticId) != type) unsupported(value.semanticId, "PHI incoming type")
                    val operand =
                        when (value) {
                            is ChirConstantValue -> {
                                if (value.constant !is ChirConstant.LegacyText) {
                                    PlanOperand.Constant(
                                        constants.lowerTyped(ChirTypedConstant(value.type, value.constant), value.semanticId),
                                    )
                                } else if (constants.requiresTable(type, value.literal)) {
                                    PlanOperand.Constant(constants.parse(type, value.literal, value.semanticId))
                                } else {
                                    PlanOperand.SignedInteger(types.constantBits(value, type))
                                }
                            }

                            is ChirLocalValue, is ChirParameterValue -> {
                                resolveReference(value, type)
                            }

                            else -> {
                                unsupported(value.semanticId, "PHI incoming value")
                            }
                        }
                    listOf(operand, PlanOperand.Block(predecessor))
                }
            instructions += PlanInstruction(result, type, PlanOpcode.PHI, incoming)
        }

        private fun lowerReturn(
            terminator: ChirReturnTerminator,
            returnType: PlanTypeId,
        ) {
            val value = terminator.returnValue
            if ((value == null && types.kind(returnType) != PlanTypeKind.VOID) ||
                (
                    value != null && (
                        types.kind(
                            returnType,
                        ) == PlanTypeKind.VOID || types.resolve(value.type, value.semanticId) != returnType
                    )
                )
            ) {
                unsupported(terminator.semanticId, "return type mismatch")
            }
            val operands = if (value == null) emptyList() else listOf(operand(value))
            instructions += PlanInstruction(null, null, if (value == null) PlanOpcode.RETURN_VOID else PlanOpcode.RETURN, operands)
        }

        private fun define(
            id: ChirSemanticId,
            type: PlanTypeId,
            sourceType: ChirTypeRef,
        ): PlanValueId {
            if (id in values) unsupported(id, "duplicate SSA definition")
            val value = PlanValueId(nextValue++)
            values[id] = value to type
            sourceTypes[id] = sourceType
            return value
        }

        private fun resolveReference(
            value: ChirValue,
            type: PlanTypeId,
        ): PlanOperand.Value {
            if (value is ChirParameterValue && value.ownerFunctionId != function.semanticId) {
                unsupported(value.semanticId, "parameter from another function")
            }
            val definition = values[value.semanticId] ?: unsupported(value.semanticId, "undefined SSA value")
            if (definition.second != type) unsupported(value.semanticId, "SSA type mismatch")
            val source = sourceTypes.getValue(value.semanticId)
            if ((
                    (source as? ChirResolvedTypeRef)?.type is ChirFunctionType ||
                        (value.type as? ChirResolvedTypeRef)?.type is ChirFunctionType
                ) && source != value.type
            ) {
                unsupported(value.semanticId, "SSA function signature mismatch")
            }
            return PlanOperand.Value(definition.first)
        }

        private fun operand(value: ChirValue): PlanOperand.Value = operand(value, false)

        private fun operand(
            value: ChirValue,
            allowAlignment: Boolean,
        ): PlanOperand.Value {
            if (value.attributes.any {
                    !allowAlignment || it !is ChirStringAttribute || it.key != "align"
                }
            ) {
                unsupported(value.semanticId, "value attributes")
            }
            val type = types.resolve(value.type, value.semanticId)
            val id =
                when (value) {
                    is ChirConstantValue -> {
                        val result = PlanValueId(nextValue++)
                        if (value.constant !is ChirConstant.LegacyText) {
                            val index = constants.lowerTyped(ChirTypedConstant(value.type, value.constant), value.semanticId)
                            instructions += PlanInstruction(result, type, PlanOpcode.CONSTANT, listOf(PlanOperand.Constant(index)))
                            return PlanOperand.Value(result)
                        }
                        if (constants.requiresTable(type, value.literal)) {
                            val index = constants.parse(type, value.literal, value.semanticId)
                            instructions += PlanInstruction(result, type, PlanOpcode.CONSTANT, listOf(PlanOperand.Constant(index)))
                            return PlanOperand.Value(result)
                        }
                        val literal = types.constantBits(value, type)
                        instructions +=
                            PlanInstruction(
                                result,
                                type,
                                when (types.kind(type)) {
                                    PlanTypeKind.ARRAY, PlanTypeKind.STRUCT -> PlanOpcode.ZERO_AGGREGATE
                                    PlanTypeKind.POINTER -> PlanOpcode.NULL_POINTER
                                    PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE -> PlanOpcode.FLOAT_CONSTANT
                                    else -> PlanOpcode.INTEGER_CONSTANT
                                },
                                if (types.kind(type) in
                                    setOf(PlanTypeKind.POINTER, PlanTypeKind.ARRAY, PlanTypeKind.STRUCT)
                                ) {
                                    emptyList()
                                } else {
                                    listOf(PlanOperand.SignedInteger(literal))
                                },
                            )
                        result
                    }

                    is ChirGlobalValue, is ChirImportedVariableValue -> {
                        val symbol = globals[value.semanticId] ?: unsupported(value.semanticId, "unknown global identity")
                        val pointee =
                            when (val ref = (value.type as? ChirResolvedTypeRef)?.type) {
                                is ChirCPointerType -> ref.pointeeType
                                is ChirRefType -> ref.referencedType
                                else -> unsupported(value.semanticId, "global address requires reference type")
                            }
                        if (pointee != symbol.declaration.type) unsupported(value.semanticId, "global address type mismatch")
                        val result = PlanValueId(nextValue++)
                        instructions += PlanInstruction(result, type, PlanOpcode.GLOBAL_ADDRESS, listOf(PlanOperand.Global(symbol.index)))
                        result
                    }

                    is ChirFunctionValue, is ChirImportedFunctionValue -> {
                        val symbol = directSymbol(value, callableSignature(value))
                        val result = PlanValueId(nextValue++)
                        instructions +=
                            PlanInstruction(result, type, PlanOpcode.FUNCTION_ADDRESS, listOf(PlanOperand.Function(symbol.index)))
                        result
                    }

                    is ChirLocalValue, is ChirParameterValue -> {
                        resolveReference(value, type).id
                    }

                    else -> {
                        unsupported(value.semanticId, "value ${value::class.simpleName}")
                    }
                }
            return PlanOperand.Value(id)
        }
    }

    private companion object {
        val unsignedTypes =
            setOf(
                ChirPrimitiveType.UINT8,
                ChirPrimitiveType.UINT16,
                ChirPrimitiveType.UINT32,
                ChirPrimitiveType.UINT64,
            )

        fun unsupported(
            id: ChirSemanticId,
            detail: String,
        ): Nothing = throw CodegenLoweringException("structured LLVM lowering does not support $detail", id)
    }
}
