package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.attribute.ChirAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirBooleanAttribute
import org.cangnova.cangjie.chir.core.attribute.ChirStringAttribute
import org.cangnova.cangjie.llvm.api.plan.PlanCallingConvention
import org.cangnova.cangjie.chir.core.checker.ChirConstantValidator
import org.cangnova.cangjie.chir.core.checker.DefaultChirValidator
import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirEnumDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirBinaryOperator
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstructorDelegationExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryOperation
import org.cangnova.cangjie.chir.core.expression.ChirIntrinsicKind
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherOperation
import org.cangnova.cangjie.chir.core.expression.ChirOverflowStrategy
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryOperator
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirModule
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.type.ChirBoxType
import org.cangnova.cangjie.chir.core.type.ChirCPointerType
import org.cangnova.cangjie.chir.core.type.ChirCStringType
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirGenericType
import org.cangnova.cangjie.chir.core.type.ChirThisType
import org.cangnova.cangjie.chir.core.type.ChirTypeDeclarationId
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
import org.cangnova.cangjie.codegen.ir.llvmSymbolIdentity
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
        val types = TypeTable(declarations, pkg.name, context.options.targetTriple, context.options.targetDataLayout)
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
        // 用声明身份绑定方法及所属类。跨分区只生成声明，隐藏参数仍由同一份签名决定。
        val owners = linkedMapOf<ChirSemanticId, ChirClassDeclaration>()
        val methods = mutableListOf<ChirFunctionDeclaration>()
        val definedOwners = (declarations.filterIsInstance<ChirClassDeclaration>() +
            if (emitPackageDefinitions) pkg.typeDefinitions.filterIsInstance<ChirClassDeclaration>() else emptyList())
            .mapTo(hashSetOf()) { it.semanticId }
        val classes = (pkg.allDeclarations + declarations).filterIsInstance<ChirClassDeclaration>().distinctBy { it.semanticId }
        for (owner in classes) {
            for (method in owner.memberDeclarations.filterIsInstance<ChirFunctionDeclaration>()) {
                if (owners.put(method.semanticId, owner) != null) unsupported(method.semanticId, "duplicate method owner")
                methods += method
            }
        }
        val functions =
            (if (emitPackageDefinitions) members.globalFunctions else emptyList()) +
                declarations.filterIsInstance<ChirFunctionDeclaration>() + definedConstructors +
                methods.filter { owners.getValue(it.semanticId).semanticId in definedOwners }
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
            if ((declaration.typeParameters.isNotEmpty() && declaration !is ChirClassDeclaration) || declaration.attributes.isNotEmpty()) {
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
                            it !is ChirFunctionDeclaration && (it !is ChirVariableDeclaration || it.attributes.isNotEmpty())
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
        val types = TypeTable(typeDeclarations, pkg.name, context.options.targetTriple, context.options.targetDataLayout)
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
        val definitions = functions.distinctBy { it.semanticId }.filter { it.hasBody && !it.isImported }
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
                localFunctions[id] ?: unsupported(id, "missing package initialization function cangjie.package.init: " + id.value)
            }
        // The package partition may reference an initializer defined in a different module.
        val externalEntries =
            entryTargets
                .filter { target -> definitions.none { it.semanticId == target.semanticId } }
                .distinctBy { it.semanticId }
        val externalConstructors = localConstructors.filter { target -> definitions.none { it.semanticId == target.semanticId } }
        val definitionIds = definitions.mapTo(hashSetOf()) { it.semanticId }
        val imports = (members.importedFunctions + localFunctions.values + externalEntries + externalConstructors + functions + methods)
            .distinctBy { it.semanticId }
            .filter { it.semanticId !in definitionIds }
        val all = definitions + imports
        if (all.map { it.semanticId }.distinct().size != all.size) unsupported(module.semanticId, "duplicate function identity")
        val symbols = all.mapIndexed { index, declaration ->
            declaration.semanticId to FunctionSymbol(index, declaration, owners[declaration.semanticId])
        }.toMap()
        val staticFields = pkg.allDeclarations.filterIsInstance<ChirVariableDeclaration>()
            .filter { it.staticOwnerId != null }
        val packageStorage = members.globalVariables + staticFields
        val globals = packageStorage + members.importedVariables
        if (globals.map { it.semanticId }.distinct().size != globals.size) unsupported(module.semanticId, "duplicate global identity")
        val globalSymbols = globals.mapIndexed { index, variable -> variable.semanticId to GlobalSymbol(index, variable) }.toMap()
        val constants =
            ConstantTable(
                types,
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
        val runtime = RuntimeFunctions(all.size)
        val lowered = all.map {
            FunctionLowering(it, types, symbols, globalSymbols, constants, structOwners, functionName(it, it in imports), runtime).lower(it in imports)
        } + runtime.entries
        if (lowered.map { it.name }.distinct().size != lowered.size) unsupported(module.semanticId, "duplicate function symbol")
        return LlvmModulePlan(
            moduleName = context.moduleName(module),
            targetTriple = context.options.targetTriple,
            dataLayout = context.options.targetDataLayout,
            types = types.entries(),
            functions = lowered,
            globals = loweredGlobals + constants.literalGlobals,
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
            llvmSymbolIdentity(function.name, function.semanticId)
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
            llvmSymbolIdentity(variable.name, variable.semanticId)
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
            attributes.any { it.key !in setOf("linkage", "visibility", "align") } ||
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
        val typed = variable.initializer
        if (typed != null && typed.type != variable.type) unsupported(id, "typed initializer type mismatch")
        if (imported && typed != null) unsupported(id, "initializer on imported global")
        if (!imported && !runtimeInitialized && typed == null && types.kind(type) in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT)) {
            unsupported(id, "aggregate global requires an explicit initializer of a concrete type")
        }
        val constantIndex = typed?.let { constants.lowerTyped(it, id) }
        val initializer = if (imported || constantIndex != null) null else 0L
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
        private val targetTriple: String,
        private val targetDataLayout: String,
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
        private val classLayouts = ClassFieldLayouts(classes.values.filter { it.typeParameters.isEmpty() }, packageName)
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
                            type.declarationId == it.typeDeclarationId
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

        fun isRuntimeStringType(ref: ChirTypeRef): Boolean {
            val type = (ref as? ChirResolvedTypeRef)?.type as? ChirStructType ?: return false
            return type.declarationId.packageName == "std.core" && type.declarationId.declarationName == "String"
        }

        fun isRuntimeStringBackingArrayField(ownerType: ChirTypeRef, index: Int, fieldType: ChirTypeRef): Boolean =
            isRuntimeStringType(ownerType) && index == 0 &&
                (fieldType as? ChirResolvedTypeRef)?.type is ChirRawArrayType

        fun aggregateElementStorageType(
            ownerType: ChirTypeRef,
            index: Int,
            fieldType: ChirTypeRef,
            id: ChirSemanticId,
        ): PlanTypeId =
            if (isRuntimeStringBackingArrayField(ownerType, index, fieldType)) pointer(addressSpace = 1)
            else resolve(fieldType, id)

        fun aggregateSourceElement(ownerType: ChirTypeRef, index: Int, id: ChirSemanticId): ChirTypeRef =
            when (val type = (ownerType as? ChirResolvedTypeRef)?.type) {
                is ChirTupleType -> type.elementTypes.getOrNull(index)
                is ChirBoxType -> type.boxedType.takeIf { index == 0 }
                is ChirEnumType -> ChirResolvedTypeRef(ChirPrimitiveType.INT32).takeIf { index == 0 }
                is ChirVArrayType -> type.elementType.takeIf { index in 0..Int.MAX_VALUE }
                is ChirStructType -> {
                    type.fieldTypes.getOrNull(index) ?: structDeclarations.singleOrNull {
                        it.typeDeclarationId == type.declarationId
                    }?.fieldDeclarations?.getOrNull(index)?.type
                }
                else -> null
            } ?: unsupported(id, "aggregate source element is missing")

        fun structField(ref: ChirTypeRef, name: String, id: ChirSemanticId): Pair<Int, ChirVariableDeclaration> {
            val ownerType = (ref as? ChirResolvedTypeRef)?.type
            if (ownerType is ChirClassType) {
                val slot = classLayouts.resolve(ownerType, id).slots.singleOrNull { it.field.name == name }
                    ?: unsupported(id, "missing or ambiguous class field $name")
                return slot.ordinal to slot.field
            }
            val type = (ref as? ChirResolvedTypeRef)?.type as? ChirStructType
                ?: unsupported(id, "named field path crosses a non-struct value")
            val owner = structDeclarations.singleOrNull { it.typeDeclarationId == type.declarationId }
                ?: unsupported(id, "named field path requires a canonical struct declaration")
            if (!matchesStruct(owner, ref)) unsupported(id, "named field path has incompatible struct layout")
            val matches = owner.fieldDeclarations.withIndex().filter { it.value.name == name }
            val field = matches.singleOrNull() ?: unsupported(id, "missing or ambiguous named struct field $name")
            if (field.value.staticOwnerId != null || field.value.attributes.isNotEmpty()) unsupported(id, "named field requires plain instance storage")
            return field.index to field.value
        }

        /** 类引用指向对象头。实例字段布局采用基类在前的有效载荷顺序。 */
        fun payload(type: ChirClassType, id: ChirSemanticId): PlanTypeId {
            val layout = classLayouts.resolve(type, id)
            val shape = prepareClassPayload(layout.declaration.semanticId, emptySet())
            return nominal(llvmNominalTypeName(type), record(shape.type).elements, id)
        }

        fun matchesStruct(owner: ChirStructDeclaration, type: ChirTypeRef): Boolean {
            val struct = (type as? ChirResolvedTypeRef)?.type as? ChirStructType ?: return false
            return struct.typeArguments.isEmpty() &&
                struct.declarationId == owner.typeDeclarationId &&
                (struct.fieldTypes.isEmpty() || struct.fieldTypes == owner.fieldDeclarations.map { it.type })
        }

        fun aggregate(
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
            val normalized = name
            val previous = types.values.firstOrNull { it.name == normalized }
            if (previous != null && previous.elements != elements) unsupported(id, "conflicting nominal layout $name")
            return aggregate(PlanTypeKind.STRUCT, elements, normalized)
        }

        private fun nativeIntegerWidth(id: ChirSemanticId): Int {
            // Match CJNative CGPrimitiveType::GenLLVMType: x86_64/AArch64 = 64, ARM32 = 32.
            val architecture = targetTriple.substringBefore('-').ifBlank { System.getProperty("os.arch", "") }.lowercase()
            val archWidth = when {
                architecture in setOf("x86_64", "amd64", "aarch64", "aarch64_be", "arm64", "arm64e") -> 64
                architecture == "arm" || architecture == "armeb" || architecture.startsWith("armv") || architecture.startsWith("thumb") -> 32
                else -> unsupported(id, "IntNative/UIntNative on unsupported architecture $architecture")
            }
            val pointerWidth = targetDataLayout.split('-').firstOrNull { it.startsWith("p:") || it.startsWith("p0:") }
                ?.substringAfter(':')?.substringBefore(':')?.toIntOrNull()
            if (pointerWidth != null && pointerWidth != archWidth) {
                unsupported(id, "native integer target and DataLayout pointer width disagree")
            }
            return archWidth
        }

        fun resolve(
            ref: ChirTypeRef,
            id: ChirSemanticId,
        ): PlanTypeId {
            val primitive = (ref as? ChirResolvedTypeRef)?.type
            if (primitive == ChirPrimitiveType.UNIT) return aggregate(PlanTypeKind.STRUCT, emptyList(), "cangjie.unit")
            when (primitive) {
                is ChirVArrayType -> {
                    val length = primitive.size
                    if (length !in 0..Int.MAX_VALUE.toLong()) unsupported(id, "VArray length exceeds structured LLVM plan range")
                    return aggregate(PlanTypeKind.ARRAY, listOf(resolve(primitive.elementType, id)), length = length.toInt())
                }

                is ChirRawArrayType -> return pointer()
                is ChirGenericType -> return pointer()
                is ChirThisType -> {
                    val name = primitive.ownerTypeName.replace(':', '/')
                    val owner = classes.values.singleOrNull {
                        it.typeDeclarationId.qualifiedName == name ||
                            (it.typeDeclarationId.packageName == packageName && it.typeDeclarationId.declarationName == name)
                    } ?: unsupported(id, "unbound this type $name")
                    return resolve(ChirResolvedTypeRef(ChirClassType(owner.typeDeclarationId)), id)
                }

                is ChirTupleType -> {
                    return aggregate(PlanTypeKind.STRUCT, primitive.elementTypes.map { resolve(it, id) })
                }

                is ChirClassType -> {
                    if (primitive.typeArguments.isNotEmpty()) {
                        val owner = classes.values.singleOrNull { it.typeDeclarationId == primitive.declarationId }
                        if (owner != null && owner.typeParameters.size != primitive.typeArguments.size) unsupported(id, "class type arity")
                        if (primitive.fieldTypes.isNotEmpty()) unsupported(id, "unspecialized generic class fields")
                        return pointer(1)
                    }
                    classLayouts.resolve(primitive, id)
                    // CJNative distinguishes managed references from native
                    // pointers. This only transports an existing reference;
                    // allocation, roots and barriers still require runtime support.
                    return pointer(addressSpace = 1)
                }

                is ChirEnumType -> {
                    // 只有一种有效载荷布局时可在判别值后直接存放字段。异构分支需要联合布局。
                    val payloads = primitive.cases.map { it.payloadTypes }.filter { it.isNotEmpty() }.distinct()
                    if (primitive.typeArguments.isNotEmpty() || primitive.cases.isEmpty() ||
                        payloads.size > 1 ||
                        primitive.cases
                            .map { it.name }
                            .distinct()
                            .size != primitive.cases.size
                    ) {
                        unsupported(id, "enum requires compatible case layouts")
                    }
                    val name = llvmNominalTypeName(primitive)
                    val names = primitive.cases.map { it.name }
                    if (enums[name]?.cases?.let { it != names } == true) unsupported(id, "conflicting enum cases $name")
                    val previous = enumCases.putIfAbsent(name, names)
                    if (previous != null && previous != names) unsupported(id, "conflicting enum cases $name")
                    if (!resolving.add(name)) unsupported(id, "recursive by-value enum $name")
                    try {
                        val tag = resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), id)
                        return nominal(name, listOf(tag) + payloads.singleOrNull().orEmpty().map { resolve(it, id) }, id)
                    } finally {
                        resolving.remove(name)
                    }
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
                    if (primitive.typeArguments.isNotEmpty() && primitive.fieldTypes.isEmpty()) unsupported(id, "generic struct requires specialized fields")
                    val owner = structDeclarations.singleOrNull {
                        primitive.declarationId == it.typeDeclarationId
                    }
                    val name = llvmNominalTypeName(primitive)
                    if (!resolving.add(name)) unsupported(id, "recursive by-value struct $name")
                    try {
                        val declared = owner?.fieldDeclarations?.map { it.type }
                        val fields = if (primitive.fieldTypes.isEmpty() && declared != null) declared else primitive.fieldTypes
                        if (isRuntimeStringType(ref) && fields.isEmpty()) {
                            val i32 = resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), id)
                            return nominal(name, listOf(pointer(1), i32, i32), id)
                        }
                        val ownerType = ChirResolvedTypeRef(primitive)
                        val elements = fields.mapIndexed { index, field ->
                            aggregateElementStorageType(ownerType, index, field, id)
                        }
                        if (declared != null &&
                            declared.mapIndexed { index, field -> aggregateElementStorageType(ownerType, index, field, id) } != elements
                        ) {
                            unsupported(id, "conflicting struct layout $name")
                        }
                        val prior = types.values.firstOrNull { it.name == name }
                        if (prior != null && prior.elements != elements) unsupported(id, "conflicting struct layout $name")
                        return aggregate(PlanTypeKind.STRUCT, elements, name)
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
                    ChirPrimitiveType.VOID -> 0
                    ChirPrimitiveType.BOOL -> 1
                    ChirPrimitiveType.INT8, ChirPrimitiveType.UINT8 -> 8
                    ChirPrimitiveType.INT16, ChirPrimitiveType.UINT16 -> 16
                    ChirPrimitiveType.INT32, ChirPrimitiveType.UINT32, ChirPrimitiveType.RUNE -> 32
                    ChirPrimitiveType.INT64, ChirPrimitiveType.UINT64 -> 64
                    ChirPrimitiveType.INT_NATIVE, ChirPrimitiveType.UINT_NATIVE -> nativeIntegerWidth(id)
                    else -> unsupported(id, "type $ref")
                }
            return types
                .getOrPut((if (width == 0) PlanTypeKind.VOID else PlanTypeKind.INTEGER) to width) {
                    PlanType(PlanTypeId(types.size), if (width == 0) PlanTypeKind.VOID else PlanTypeKind.INTEGER, width)
                }.id
        }

        fun abiReturn(ref: ChirTypeRef, id: ChirSemanticId): PlanTypeId =
            resolve(if (ref == ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) ChirResolvedTypeRef(ChirPrimitiveType.VOID) else ref, id)

        /** TypeInfo 同时用于动态元素步长和静态类型符号，字段序号与原生元数据共用。 */
        fun metadataType(template: Boolean, id: ChirSemanticId): PlanTypeId {
            val byte = resolve(ChirResolvedTypeRef(ChirPrimitiveType.UINT8), id)
            val short = resolve(ChirResolvedTypeRef(ChirPrimitiveType.UINT16), id)
            val int = resolve(ChirResolvedTypeRef(ChirPrimitiveType.UINT32), id)
            val p = pointer()
            if (template) return nominal("TypeTemplate", listOf(p, byte, byte, short, short, p, p, p, p, p, short), id)
            return nominal("TypeInfo", CjNative64TypeInfoField.entries.map {
                when (it) {
                    CjNative64TypeInfoField.KIND, CjNative64TypeInfoField.FLAGS,
                    CjNative64TypeInfoField.ALIGNMENT, CjNative64TypeInfoField.TYPE_ARGUMENT_COUNT -> byte
                    CjNative64TypeInfoField.FIELD_COUNT, CjNative64TypeInfoField.INHERIT_COUNT -> short
                    CjNative64TypeInfoField.INSTANCE_SIZE, CjNative64TypeInfoField.UUID -> int
                    else -> p
                }
            }, id)
        }

        fun integerType(width: Int): PlanTypeId = types.getOrPut(PlanTypeKind.INTEGER to width) {
            PlanType(PlanTypeId(types.size), PlanTypeKind.INTEGER, width)
        }.id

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


    }

    /** Typed constant graph. All symbol references use declaration identities. */
    private class ConstantTable(
        private val types: TypeTable,
        private val functionIds: Map<ChirSemanticId, Int>,
        private val globalIds: Map<ChirSemanticId, Int>,
    ) {
        private val entries = mutableListOf<PlanConstant>()
        private val indices = mutableMapOf<PlanConstant, Int>()
        val literalGlobals = mutableListOf<PlanGlobal>()
        private val literals = mutableMapOf<String, Int>()
        private val metadata = mutableMapOf<String, Int>()
        private val messageIndices = mutableMapOf<String, Int>()

        /** 异常工厂接收 String 对象的托管地址。字节区和普通字符串字面量共享。 */
        fun messageAddress(message: String, id: ChirSemanticId): Int = messageIndices.getOrPut(message) {
            val string = types.resolve(ChirResolvedTypeRef(ChirStructType(ChirTypeDeclarationId("std.core", "String"))), id)
            val initializer = stringLiteral(message, string, id)
            val index = globalIds.size + literalGlobals.size
            literalGlobals += PlanGlobal("cangjie.message.$index", string, false, null,
                linkage = PlanGlobalLinkage.PRIVATE, alignment = 8, initializerConstantIndex = initializer)
            intern(PlanConstant(types.pointer(1), PlanConstantKind.MANAGED_GLOBAL_ADDRESS, references = listOf(index)), id)
        }

        fun metadataIndex(name: String, template: Boolean, id: ChirSemanticId): Int = metadata.getOrPut(name) {
            literalGlobals += PlanGlobal(name, types.metadataType(template, id), mutable = true, initializerBits = null)
            globalIds.size + literalGlobals.lastIndex
        }

        /** String 引用带 TypeInfo 和字节长度的只读 RawArray，偏移及长度均以 UTF-8 字节计。 */
        private fun stringLiteral(text: String, type: PlanTypeId, id: ChirSemanticId): Int = literals.getOrPut(text) {
            fun primitive(kind: ChirPrimitiveType) = types.resolve(ChirResolvedTypeRef(kind), id)
            val byte = primitive(ChirPrimitiveType.UINT8)
            val i32 = primitive(ChirPrimitiveType.INT32)
            val i64 = primitive(ChirPrimitiveType.INT64)
            val bytes = text.toByteArray(Charsets.UTF_8)
            val array = types.aggregate(PlanTypeKind.ARRAY, listOf(byte), length = bytes.size)
            val storage = types.aggregate(PlanTypeKind.STRUCT, listOf(types.pointer(), i64, array))
            fun bits(t: PlanTypeId, value: Long) = intern(PlanConstant(t, PlanConstantKind.BITS, value), id)
            fun aggregate(t: PlanTypeId, fields: List<Int>) =
                intern(PlanConstant(t, PlanConstantKind.AGGREGATE, references = fields), id)
            val ti = metadataIndex("RawArray<UInt8>.ti", false, id)
            val info = intern(PlanConstant(types.pointer(), PlanConstantKind.GLOBAL_ADDRESS, references = listOf(ti)), id)
            val data = aggregate(array, bytes.map { bits(byte, it.toLong() and 255) })
            val initializer = aggregate(storage, listOf(info, bits(i64, bytes.size.toLong()), data))
            val index = globalIds.size + literalGlobals.size
            literalGlobals += PlanGlobal("cangjie.string.data.$index", storage, false, null,
                linkage = PlanGlobalLinkage.PRIVATE, alignment = 8, initializerConstantIndex = initializer)
            val address = intern(PlanConstant(types.pointer(1), PlanConstantKind.MANAGED_GLOBAL_ADDRESS, references = listOf(index)), id)
            aggregate(type, listOf(address, bits(i32, 0), bits(i32, bytes.size.toLong())))
        }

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
                    val unsigned = (value.type as? ChirResolvedTypeRef)?.type in unsignedTypes
                    val outOfRange = if (unsigned) constant.value.signum() < 0 || constant.value.bitLength() > record.bitWidth
                        else constant.value.bitLength() >= record.bitWidth
                    if (kind != PlanTypeKind.INTEGER || outOfRange) {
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
                    if (!types.isRuntimeStringType(value.type)) unsupported(id, "text requires std.core.String")
                    stringLiteral(constant.value, type, id)
                }

                is ChirConstant.LegacyText -> {
                    unsupported(id, "legacy payload in typed constant")
                }
            }
        }


    }

    private data class GlobalSymbol(
        val index: Int,
        val declaration: ChirVariableDeclaration,
    )

    private data class FunctionSymbol(
        val index: Int,
        val declaration: ChirFunctionDeclaration,
        val owner: ChirClassDeclaration?,
    )

    /** 运行时函数在 CHIR 声明之后按首次使用顺序编号，跨基本块和函数复用同一原型。 */
    private class RuntimeFunctions(private val offset: Int) {
        val entries = mutableListOf<PlanFunction>()

        fun reference(target: PlanFunction): PlanOperand.Function {
            val index = entries.indexOfFirst { it.name == target.name }
            if (index >= 0) {
                check(entries[index] == target) { "conflicting runtime ABI for ${target.name}" }
                return PlanOperand.Function(offset + index)
            }
            entries += target
            return PlanOperand.Function(offset + entries.lastIndex)
        }
    }

    /** 按属性所在位置检查键和值类型，禁止将调用点提示误写到声明上。 */
    private class AbiAttributes(id: ChirSemanticId, attributes: Set<ChirAttribute>, vararg allowed: String) {
        private val values = attributes.associateBy { it.key }
        init {
            if (values.size != attributes.size || attributes.any {
                    it.key !in allowed || (it.key in setOf("noundef", "nounwind", "tail")) != (it is ChirBooleanAttribute)
                }) unsupported(id, "invalid ABI attributes $attributes")
        }
        fun flag(key: String) = (values[key] as? ChirBooleanAttribute)?.enabled == true
        fun string(key: String) = (values[key] as? ChirStringAttribute)?.value
        val convention = when (string("cc")) {
            null, "ccc" -> PlanCallingConvention.C
            "fastcc" -> PlanCallingConvention.FAST
            "coldcc" -> PlanCallingConvention.COLD
            else -> unsupported(id, "calling convention")
        }
    }

    private class FunctionLowering(
        private val function: ChirFunctionDeclaration,
        private val types: TypeTable,
        private val symbols: Map<ChirSemanticId, FunctionSymbol>,
        private val globals: Map<ChirSemanticId, GlobalSymbol>,
        private val constants: ConstantTable,
        private val structOwners: Map<ChirSemanticId, ChirStructDeclaration>,
        private val functionName: String,
        private val runtime: RuntimeFunctions,
    ) {
        private data class Allocation(val pointer: PlanValueId, val owner: ChirStructDeclaration, val type: PlanTypeId)
        private val allocations = linkedMapOf<ChirSemanticId, Allocation>()
        private val receiverOwner = function.constructedTypeId?.let {
            structOwners[it] ?: unsupported(function.semanticId, "class constructor requires runtime allocation ABI")
        }
        private var receiver: PlanValueId? = null
        private val methodOwner = symbols.getValue(function.semanticId).owner
        private var ownerInfo: PlanValueId? = null
        private var thisInfo: PlanValueId? = null
        private val genericInfo = mutableMapOf<String, PlanValueId>()
        private val instructions = mutableListOf<PlanInstruction>()
        private val emittedBlocks = mutableListOf<PlanBlock>()
        private var activeBlock = PlanBlockId(0)
        private var activeName = ""
        private var nextBlock = 0

        private fun split(next: PlanBlockId, name: String) {
            check(instructions.last().opcode.isTerminator)
            emittedBlocks += PlanBlock(activeBlock, activeName, instructions.toList())
            instructions.clear()
            activeBlock = next
            activeName = "$name.${next.value}"
        }

        private fun branch(target: PlanBlockId) {
            instructions += PlanInstruction(null, null, PlanOpcode.BRANCH, listOf(PlanOperand.Block(target)))
        }

        private fun branch(condition: PlanOperand.Value, yes: PlanBlockId, no: PlanBlockId) {
            instructions += PlanInstruction(null, null, PlanOpcode.CONDITIONAL_BRANCH,
                listOf(condition, PlanOperand.Block(yes), PlanOperand.Block(no)))
        }

        /** 检查失败路径必须以抛出异常结束，成功路径继续处理同一 CHIR 块中的后续表达式。 */
        private fun guard(condition: PlanOperand.Value, failure: () -> Unit) {
            val error = PlanBlockId(nextBlock++)
            val valid = PlanBlockId(nextBlock++)
            branch(condition, valid, error)
            split(error, "exception")
            failure()
            instructions += PlanInstruction(null, null, PlanOpcode.UNREACHABLE, emptyList())
            split(valid, "checked")
        }
        private val values = mutableMapOf<ChirSemanticId, Pair<PlanValueId, PlanTypeId>>()
        private val expressionResults = mutableMapOf<ChirSemanticId, Pair<PlanValueId, PlanTypeId>>()
        private val sourceTypes = mutableMapOf<ChirSemanticId, ChirTypeRef>()
        private var nextValue = 0

        fun lower(imported: Boolean): PlanFunction {
            val abi = AbiAttributes(function.semanticId, function.attributes, "cc", "nounwind", "linkage")
            val linkage = abi.string("linkage")
            if (linkage !in setOf(null, "external", "dso_local", "internal") || imported && linkage == "internal") {
                unsupported(function.semanticId, "function linkage")
            }
            val returnType = types.abiReturn(function.returnType, function.semanticId)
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
                    val attrs = AbiAttributes(parameter.semanticId, parameter.attributes, "align", "noundef")
                    val type = types.resolve(parameter.type, parameter.semanticId)
                    val alignment = attrs.string("align")?.let {
                        it.toIntOrNull()?.takeIf { size ->
                            size > 0 && size.countOneBits() == 1 && types.kind(type) == PlanTypeKind.POINTER
                        } ?: unsupported(parameter.semanticId, "invalid pointer alignment")
                    } ?: 0
                    if (types.kind(type) == PlanTypeKind.VOID) unsupported(parameter.semanticId, "void parameter")
                    val value = define(parameter.semanticId, type, parameter.type)
                    PlanParameter(sanitizeIdentifier(parameter.name, "arg"), type, value, attrs.flag("noundef"), alignment)
                }
            val hidden = buildList {
                function.genericTypeParameters.forEachIndexed { index, ref ->
                    val parameter = (ref as? ChirResolvedTypeRef)?.type as? ChirGenericType
                        ?: unsupported(function.semanticId, "invalid generic parameter")
                    val value = PlanValueId(nextValue++)
                    if (genericInfo.put(parameter.semanticIdentity, value) != null) unsupported(function.semanticId, "duplicate generic identity")
                    add(PlanParameter("ti.${sanitizeIdentifier(parameter.identifier)}.$index", types.pointer(), value))
                }
                if (methodOwner != null) {
                    val prefix = "ti." + sanitizeIdentifier(methodOwner.typeDeclarationId.declarationName)
                    val outer = PlanValueId(nextValue++)
                    ownerInfo = outer
                    add(PlanParameter("$prefix.outer", types.pointer(), outer))
                    if (function.isStatic) {
                        val dynamic = PlanValueId(nextValue++)
                        thisInfo = dynamic
                        add(PlanParameter("$prefix.this", types.pointer(), dynamic))
                    }
                }
            }
            val name = functionName
            val prototype = PlanFunction(name, returnType, params + hidden, emptyList(), callingConvention = abi.convention,
                noUnwind = abi.flag("nounwind"), dsoLocal = linkage == "dso_local", internalLinkage = linkage == "internal")
            if (imported) return prototype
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
                        ChirMemoryOperation.parse(expression.operation) == ChirMemoryOperation.STORE &&
                        (expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT) || expression.resultLocalValue == null)
                    ) {
                        continue
                    }
                    val type = expression.resultType ?: unsupported(expression.semanticId, "expression without result")
                    val loweredType = types.resolve(type, expression.semanticId)
                    if (expression is ChirCallExpression && (types.kind(loweredType) == PlanTypeKind.VOID ||
                        (type == ChirResolvedTypeRef(ChirPrimitiveType.UNIT) && expression.resultLocalValue == null))) continue
                    val local = expression.resultLocalValue ?: unsupported(expression.semanticId, "missing expression result value")
                    if (local.type != type) unsupported(expression.semanticId, "expression result identity type mismatch")
                    val result = define(local.semanticId, loweredType, type)
                    if (expressionResults.put(expression.semanticId, result to loweredType) != null) {
                        unsupported(expression.semanticId, "duplicate expression identity")
                    }
                }
            }
            nextBlock = orderedBlocks.size
            val exits = mutableMapOf<PlanBlockId, PlanBlockId>()
            orderedBlocks.forEach { block ->
                val entry = blockIds.getValue(block.semanticId)
                activeBlock = entry
                activeName = sanitizeIdentifier(block.name, "bb")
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
                emittedBlocks += PlanBlock(activeBlock, activeName, instructions.toList())
                exits[entry] = activeBlock
            }
            // CHIR 的前驱在展开异常和循环后对应最后一个片段。只重映射原块入口的 PHI。
            val blocks = emittedBlocks.map { block ->
                if (block.id !in exits || block.instructions.first().opcode != PlanOpcode.PHI) block
                else block.copy(instructions = block.instructions.map { instruction ->
                    if (instruction.opcode != PlanOpcode.PHI) instruction
                    else instruction.copy(operands = instruction.operands.map {
                        if (it is PlanOperand.Block) PlanOperand.Block(exits.getValue(it.id)) else it
                    })
                })
            }
            return prototype.copy(blocks = blocks)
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
                        is ChirThrowTerminator -> {
                            val target = terminator.unwindTargetBlockId
                                ?: unsupported(terminator.semanticId, "throw unwind target is missing")
                            if (target !in blocks) unsupported(terminator.semanticId, "throw unwind target $target missing")
                            listOf(target)
                        }
                        is ChirReturnTerminator -> emptyList()
                        null -> unsupported(block.semanticId, "missing reachable terminator")
                        else -> unsupported(terminator.semanticId, "terminator ${terminator::class.simpleName}")
                    }
                // 栈与逆后序各反转一次，保持条件分支的真、假后继顺序。
                for (target in targets) {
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
                if (expression is ChirConstantExpression) {
                    val (result, type) = expressionResults.getValue(expression.semanticId)
                    if (expression.value.type != expression.resultType) {
                        unsupported(expression.semanticId, "constant expression without a value conversion")
                    }
                    if (expression.value.attributes.isNotEmpty()) {
                        unsupported(expression.semanticId, "constant expression attributes")
                    }
                    val index = constants.lowerTyped(ChirTypedConstant(expression.value.type, expression.value.constant), expression.semanticId)
                    instructions += PlanInstruction(result, type, PlanOpcode.CONSTANT, listOf(PlanOperand.Constant(index)))
                    continue
                }
                if (expression is ChirTupleExpression) {
                    val (result, type) = expressionResults.getValue(expression.semanticId)
                    emitAggregate(expression.semanticId, result, type, expression.elements, expression.resultType)
                    continue
                }
                if (expression is ChirFieldExpression) {
                    val (result, type) = expressionResults.getValue(expression.semanticId)
                    var current = types.record(types.resolve(expression.base.type, expression.semanticId))
                    var currentSourceType = expression.base.type
                    val enum = (currentSourceType as? ChirResolvedTypeRef)?.type as? ChirEnumType
                    if (enum != null && expression.path == listOf(0uL) && types.width(type) == 1) {
                        if (enum.cases.size != 2) unsupported(expression.semanticId, "boolean selector requires two cases")
                        val tag = emitValue(current.elements.first(), PlanOpcode.EXTRACT_VALUE,
                            operand(expression.base), PlanOperand.SignedInteger(0))
                        instructions += PlanInstruction(result, type, PlanOpcode.TRUNC, listOf(tag))
                        continue
                    }
                    var runtimeAddressSpaceCast = false
                    if (expression.path.isEmpty()) unsupported(expression.semanticId, "empty aggregate projection")
                    val indices = expression.path.map { rawIndex ->
                        if (rawIndex > Int.MAX_VALUE.toULong()) unsupported(expression.semanticId, "aggregate projection index")
                        val index = rawIndex.toInt()
                        val sourceElement = types.aggregateSourceElement(currentSourceType, index, expression.semanticId)
                        val child = types.aggregateElementStorageType(currentSourceType, index, sourceElement, expression.semanticId)
                        if (current.kind == PlanTypeKind.STRUCT) {
                            if (current.elements.getOrNull(index) != child) unsupported(expression.semanticId, "aggregate projection storage layout mismatch")
                        } else if (current.kind == PlanTypeKind.ARRAY) {
                            if (index >= current.arrayLength || current.elements.single() != child) unsupported(expression.semanticId, "aggregate projection out of bounds")
                        } else {
                            unsupported(expression.semanticId, "aggregate projection out of bounds")
                        }
                        runtimeAddressSpaceCast = types.isRuntimeStringBackingArrayField(currentSourceType, index, sourceElement)
                        current = types.record(child)
                        currentSourceType = sourceElement
                        PlanOperand.SignedInteger(rawIndex.toLong())
                    }
                    if (current.id == type) {
                        instructions += PlanInstruction(result, type, PlanOpcode.EXTRACT_VALUE, listOf(operand(expression.base)) + indices)
                    } else {
                        val source = types.record(current.id)
                        val target = types.record(type)
                        if (!runtimeAddressSpaceCast || source.kind != PlanTypeKind.POINTER || target.kind != PlanTypeKind.POINTER ||
                            source.addressSpace == target.addressSpace
                        ) unsupported(expression.semanticId, "aggregate projection type mismatch")
                        val extracted = PlanValueId(nextValue++)
                        instructions += PlanInstruction(extracted, current.id, PlanOpcode.EXTRACT_VALUE, listOf(operand(expression.base)) + indices)
                        instructions += PlanInstruction(result, type, PlanOpcode.ADDRSPACECAST, listOf(PlanOperand.Value(extracted)))
                    }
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
                if (ChirBinaryOperator.parse(expression.operator) == ChirBinaryOperator.POWER) {
                    lowerPower(expression)
                    continue
                }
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
                val shift = opcode in setOf(PlanOpcode.SHL, PlanOpcode.ASHR, PlanOpcode.LSHR)
                val shiftCountNeedsTruncation = shift && leftType != rightType &&
                    expression.right.type == ChirResolvedTypeRef(ChirPrimitiveType.INT64) &&
                    types.kind(leftType) == PlanTypeKind.INTEGER && types.width(leftType) < 64
                if (types.width(leftType) == 0 || (leftType != rightType && !shiftCountNeedsTruncation)) {
                    unsupported(expression.semanticId, "binary operand type mismatch")
                }
                if (if (opcode.isIntegerComparison || opcode.isFloatComparison) types.width(type) != 1 else type != leftType) {
                    unsupported(expression.semanticId, "binary result type mismatch")
                }
                val left = operand(expression.left)
                val rawRight = operand(expression.right)
                val right = if (shiftCountNeedsTruncation) {
                    val converted = PlanValueId(nextValue++)
                    instructions += PlanInstruction(converted, leftType, PlanOpcode.TRUNC, listOf(rawRight))
                    PlanOperand.Value(converted)
                } else {
                    rawRight
                }
                val result = expressionResults.getValue(expression.semanticId).first
                instructions += PlanInstruction(result, type, opcode, listOf(left, right))
            }
            when (val terminator = block.terminator) {
                is ChirThrowTerminator -> {
                    val exception = terminator.exceptionValue
                    val pointer = types.resolve(exception.type, terminator.semanticId)
                    if (pointer != types.pointer()) unsupported(terminator.semanticId, "throw requires a native exception pointer")
                    val target = terminator.unwindTargetBlockId ?: unsupported(terminator.semanticId, "missing unwind target")
                    val void = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.VOID), terminator.semanticId)
                    val raise = runtime.reference(PlanFunction("cangjie.throw", void,
                        listOf(PlanParameter("exception", pointer, PlanValueId(0))), emptyList()))
                    instructions += PlanInstruction(null, null, PlanOpcode.CALL, listOf(raise, operand(exception)))
                    instructions += PlanInstruction(null, null, PlanOpcode.BRANCH, listOf(PlanOperand.Block(blockIds.getValue(target))))
                }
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
                        unsupported(terminator.semanticId, "conditional branch condition type mismatch (requires boolean)")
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

        /** 浮点幂使用运行时 ABI，整数回绕幂在模块内构建共享的平方乘法循环。 */
        private fun lowerPower(expression: ChirBinaryExpression) {
            val id = expression.semanticId
            val baseType = types.resolve(expression.left.type, id)
            val exponentType = types.resolve(expression.right.type, id)
            val parameters = listOf(
                PlanParameter("base", baseType, PlanValueId(0)),
                PlanParameter("exponent", exponentType, PlanValueId(1)),
            )
            if (expression.resultType != expression.left.type) unsupported(id, "power result type")
            val target = when (expression.left.type to expression.right.type) {
                ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64) to ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64) ->
                    PlanFunction("CJ_CORE_CPow", baseType, parameters, emptyList())
                ChirResolvedTypeRef(ChirPrimitiveType.FLOAT64) to ChirResolvedTypeRef(ChirPrimitiveType.INT64) ->
                    PlanFunction("CJ_CORE_FastPowerDoubleInt64", baseType, parameters, emptyList())
                ChirResolvedTypeRef(ChirPrimitiveType.INT64) to ChirResolvedTypeRef(ChirPrimitiveType.UINT64) -> {
                    if (expression.overflowStrategy != ChirOverflowStrategy.WRAPPING) unsupported(id, "non-wrapping integer power")
                    wrappingPower(parameters, baseType, types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.BOOL), id))
                }
                else -> unsupported(id, "power signature")
            }
            instructions += PlanInstruction(expressionResults.getValue(id).first, baseType, PlanOpcode.CALL,
                listOf(runtime.reference(target), operand(expression.left), operand(expression.right)))
        }

        private fun wrappingPower(params: List<PlanParameter>, i64: PlanTypeId, bool: PlanTypeId): PlanFunction {
            fun v(index: Int) = PlanOperand.Value(PlanValueId(index))
            fun block(index: Int) = PlanOperand.Block(PlanBlockId(index))
            fun op(index: Int, opcode: PlanOpcode, vararg operands: PlanOperand) =
                PlanInstruction(PlanValueId(index), if (opcode.isIntegerComparison) bool else i64, opcode, operands.toList())
            fun end(opcode: PlanOpcode, vararg operands: PlanOperand) = PlanInstruction(null, null, opcode, operands.toList())
            val entry = PlanBlock(PlanBlockId(0), "entry", listOf(
                op(2, PlanOpcode.INTEGER_CONSTANT, PlanOperand.SignedInteger(0)),
                op(3, PlanOpcode.INTEGER_CONSTANT, PlanOperand.SignedInteger(1)),
                end(PlanOpcode.BRANCH, block(1)),
            ))
            // 基数、剩余指数与累乘值分别由三个 PHI 携带，指数为零时直接返回累乘值。
            val loop = PlanBlock(PlanBlockId(1), "loop", listOf(
                op(4, PlanOpcode.PHI, v(0), block(0), v(12), block(2)),
                op(5, PlanOpcode.PHI, v(1), block(0), v(13), block(2)),
                op(6, PlanOpcode.PHI, v(3), block(0), v(11), block(2)),
                op(7, PlanOpcode.ICMP_EQ, v(5), v(2)),
                end(PlanOpcode.CONDITIONAL_BRANCH, v(7), block(3), block(2)),
            ))
            val step = PlanBlock(PlanBlockId(2), "step", listOf(
                op(8, PlanOpcode.AND, v(5), v(3)),
                op(9, PlanOpcode.ICMP_NE, v(8), v(2)),
                op(10, PlanOpcode.MULTIPLY, v(6), v(4)),
                op(11, PlanOpcode.SELECT, v(9), v(10), v(6)),
                op(12, PlanOpcode.MULTIPLY, v(4), v(4)),
                op(13, PlanOpcode.LSHR, v(5), v(3)),
                end(PlanOpcode.BRANCH, block(1)),
            ))
            val exit = PlanBlock(PlanBlockId(3), "exit", listOf(end(PlanOpcode.RETURN, v(6))))
            return PlanFunction("cangjie_fast_power_i64_u64", i64, params, listOf(entry, loop, step, exit), internalLinkage = true)
        }

        private fun lowerUnary(expression: ChirUnaryExpression) {
            val (result, type) = expressionResults.getValue(expression.semanticId)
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
            val (result, type) = expressionResults.getValue(expression.semanticId)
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
            val callAbi = AbiAttributes(callee.semanticId, callee.attributes, "cc", "tail")
            val signature = callableSignature(callee)
            val parameters = symbols[callee.semanticId]?.declaration?.genericTypeParameters.orEmpty()
            if (parameters.size != expression.instantiatedTypeArguments.size) unsupported(expression.semanticId, "type argument count")
            val substitutions = parameters.zip(expression.instantiatedTypeArguments).toMap()
            if (expression.arguments.map { it.type } != signature.parameterTypes.map { substitutions[it] ?: it } ||
                expression.resultType != (substitutions[signature.returnType] ?: signature.returnType)) {
                unsupported(expression.semanticId, "call signature mismatch")
            }
            val parameterTypes = signature.parameterTypes.map { types.resolve(it, expression.semanticId) }
            val returnType = types.abiReturn(signature.returnType, expression.semanticId)
            val noUndef = expression.arguments.mapIndexedNotNull { index, argument ->
                index.takeIf { AbiAttributes(argument.semanticId, argument.attributes, "noundef").flag("noundef") }
            }
            val args = expression.arguments.mapIndexed { index, argument ->
                val value = operand(argument, false, callArgument = true)
                val actual = types.resolve(argument.type, expression.semanticId)
                val expected = parameterTypes[index]
                if (actual == expected) value
                else if (types.kind(actual) == PlanTypeKind.POINTER && types.kind(expected) == PlanTypeKind.POINTER)
                    emitValue(expected, PlanOpcode.ADDRSPACECAST, value)
                else unsupported(expression.semanticId, "generic argument requires boxing")
            }
            val definition = expressionResults[expression.semanticId]
            val direct = callee is ChirFunctionValue || callee is ChirImportedFunctionValue
            val operands =
                if (direct && callee.semanticId !in symbols && callee.semanticId.value.startsWith("@") &&
                    expression.thisType != null && signature.parameterTypes.firstOrNull() == expression.thisType) {
                    // 外部成员的符号和接收者由调用点携带，必须同时具备链接名和完整的函数类型。
                    val receiver = (expression.thisType as? ChirResolvedTypeRef)?.type as? ChirRefType
                        ?: unsupported(expression.semanticId, "external member requires a reference receiver")
                    val info = typeInfo(receiver.referencedType, expression.semanticId)
                    val params = (parameterTypes + types.pointer()).mapIndexed { i, t -> PlanParameter("arg$i", t, PlanValueId(i)) }
                    val declaration = PlanFunction(callee.semanticId.value.removePrefix("@"),
                        returnType, params, emptyList(), callingConvention = callAbi.convention)
                    listOf(runtime.reference(declaration)) + args + info
                } else if (direct) {
                    val symbol = directSymbol(callee, signature)
                    val targetAbi = AbiAttributes(callee.semanticId, symbol.declaration.attributes, "cc", "nounwind", "linkage")
                    if (callAbi.string("cc") != null && callAbi.convention != targetAbi.convention) {
                        unsupported(callee.semanticId, "call convention differs from declaration")
                    }
                    val typeArguments = expression.instantiatedTypeArguments.map { typeInfo(it, expression.semanticId) }
                    listOf(PlanOperand.Function(symbol.index)) + args + typeArguments + methodArguments(symbol, expression)
                } else {
                    if (callee.attributes.isNotEmpty() || noUndef.isNotEmpty()) unsupported(callee.semanticId, "indirect call attributes")
                    listOf(operand(callee), PlanOperand.Type(returnType)) +
                        parameterTypes.zip(args).flatMap { (type, argument) -> listOf(PlanOperand.Type(type), argument) }
                }
            val returnsVoid = types.kind(returnType) == PlanTypeKind.VOID
            instructions +=
                PlanInstruction(
                    if (returnsVoid) null else definition?.first,
                    if (returnsVoid) null else definition?.second,
                    if (direct) PlanOpcode.CALL else PlanOpcode.INDIRECT_CALL,
                    operands,
                    tailCall = callAbi.flag("tail"),
                    noUndefArguments = noUndef,
                )
            if (returnsVoid && definition != null) {
                if (signature.returnType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) unsupported(expression.semanticId, "void call value")
                instructions += PlanInstruction(definition.first, definition.second, PlanOpcode.ZERO_AGGREGATE, emptyList())
            }
        }

        /** 实例调用从对象头取得动态类型，静态上下文直接传递隐藏的 this TypeInfo。 */
        private fun methodArguments(symbol: FunctionSymbol, expression: ChirCallExpression): List<PlanOperand> {
            val id = expression.semanticId
            val owner = symbol.owner ?: return emptyList()
            if (owner.semanticId != methodOwner?.semanticId) {
                val ref = expression.thisType ?: unsupported(id, "missing owner type")
                val ownerType = (ref as? ChirResolvedTypeRef)?.type as? ChirClassType
                if (ownerType?.declarationId != owner.typeDeclarationId) unsupported(id, "mismatched owner type")
                val info = typeInfo(ref, id)
                return if (symbol.declaration.isStatic) listOf(info, info) else listOf(info)
            }
            val outer = PlanOperand.Value(requireNotNull(ownerInfo))
            if (!symbol.declaration.isStatic) return listOf(outer)
            val dynamic = thisInfo ?: run {
                val self = function.parameters.firstOrNull { it.name == "this" }
                    ?: unsupported(id, "missing instance receiver")
                val (source, type) = values.getValue(self.semanticId)
                val managed = if (type == types.pointer(1)) source else {
                    if (type != types.pointer()) unsupported(id, "invalid instance receiver")
                    val cast = PlanValueId(nextValue++)
                    instructions += PlanInstruction(cast, types.pointer(1), PlanOpcode.ADDRSPACECAST, listOf(PlanOperand.Value(source)))
                    cast
                }
                val loaded = PlanValueId(nextValue++)
                instructions += PlanInstruction(loaded, types.pointer(), PlanOpcode.LOAD,
                    listOf(PlanOperand.Value(managed), PlanOperand.SignedInteger(0)))
                loaded
            }
            return listOf(outer, PlanOperand.Value(dynamic))
        }

        private fun primitive(type: ChirPrimitiveType) = types.resolve(ChirResolvedTypeRef(type), function.semanticId)

        private fun runtimeCall(name: String, returnType: PlanTypeId, vararg args: Pair<PlanTypeId, PlanOperand.Value>): PlanOperand.Value? {
            val parameters = args.mapIndexed { index, (type, _) -> PlanParameter("arg$index", type, PlanValueId(index)) }
            val target = runtime.reference(PlanFunction(name, returnType, parameters, emptyList()))
            val operands = listOf(target) + args.map { it.second }
            if (types.kind(returnType) != PlanTypeKind.VOID) return emitValue(returnType, PlanOpcode.CALL, *operands.toTypedArray())
            instructions += PlanInstruction(null, null, PlanOpcode.CALL, operands)
            return null
        }

        private fun emitValue(type: PlanTypeId, opcode: PlanOpcode, vararg operands: PlanOperand): PlanOperand.Value {
            val result = PlanValueId(nextValue++)
            instructions += PlanInstruction(result, type, opcode, operands.toList())
            return PlanOperand.Value(result)
        }

        private fun longConstant(value: Long): PlanOperand.Value =
            emitValue(types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT64), function.semanticId),
                PlanOpcode.INTEGER_CONSTANT, PlanOperand.SignedInteger(value))

        /** 先求实参再组装外层 TypeTemplate，禁止从打印名猜测泛型参数身份。 */
        private fun typeInfo(ref: ChirTypeRef, id: ChirSemanticId): PlanOperand.Value {
            val type = (ref as? ChirResolvedTypeRef)?.type
            if (type is ChirGenericType) return PlanOperand.Value(genericInfo[type.semanticIdentity] ?: unsupported(id, "unbound generic"))
            if (type !is ChirClassType) unsupported(id, "unsupported type argument $ref")
            val name = type.declarationId.qualifiedName.replace('/', ':')
            val ptr = types.pointer()
            if (type.typeArguments.isNotEmpty() && type.typeArguments.all { (it as? ChirResolvedTypeRef)?.type is ChirPrimitiveType }) {
                val parameters = type.typeArguments.joinToString(",") {
                    it.renderName.replaceFirstChar { c -> c.uppercase() }.replace("Uint", "UInt")
                }
                val index = constants.metadataIndex("$name<$parameters>.ti", false, id)
                return emitValue(ptr, PlanOpcode.GLOBAL_ADDRESS, PlanOperand.Global(index))
            }
            val arguments = type.typeArguments.map { typeInfo(it, id) }
            val template = arguments.isNotEmpty()
            val index = constants.metadataIndex(name + if (template) ".tt" else ".ti", template, id)
            val address = emitValue(ptr, PlanOpcode.GLOBAL_ADDRESS, PlanOperand.Global(index))
            if (!template) return address
            val array = types.aggregate(PlanTypeKind.ARRAY, listOf(ptr), length = arguments.size)
            val align = PlanOperand.SignedInteger(0)
            val storage = emitValue(ptr, PlanOpcode.ALLOCA, PlanOperand.Type(array), integer(1), align)
            arguments.forEachIndexed { position, info ->
                val slot = emitValue(ptr, PlanOpcode.INBOUNDS_GEP, PlanOperand.Type(array), storage,
                    longConstant(0), longConstant(position.toLong()))
                instructions += PlanInstruction(null, null, PlanOpcode.STORE, listOf(slot, info, align))
            }
            val i32 = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), id)
            val factory = runtime.reference(PlanFunction("CJ_MCC_GetOrCreateTypeInfo", ptr,
                listOf(ptr, i32, ptr).mapIndexed { i, t -> PlanParameter("arg$i", t, PlanValueId(i)) }, emptyList()))
            return emitValue(ptr, PlanOpcode.CALL, factory, address, integer(arguments.size.toLong()), storage)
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

            fun element(ref: ChirTypeRef, allowManagedAggregate: Boolean = false): PlanTypeId {
                val pointee =
                    when (val resolved = (ref as? ChirResolvedTypeRef)?.type) {
                        is ChirCPointerType -> resolved.pointeeType
                        is ChirRefType -> resolved.referencedType
                        else -> unsupported(id, "memory operation requires pointer/ref type")
                    }
                val type = types.resolve(pointee, id)
                if (types.kind(type) == PlanTypeKind.VOID) unsupported(id, "void memory element")
                if (!allowManagedAggregate && types.containsManagedReference(type)) {
                    unsupported(id, "managed reference memory requires GC root or barrier support")
                }
                return type
            }

            val definition = expressionResults[id]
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
                        if (expression.resultType != null && expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.VOID) &&
                            expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) {
                            unsupported(id, "store result type")
                        }
                        PlanInstruction(
                            null,
                            null,
                            PlanOpcode.STORE,
                            listOf(operand(address, true), operand(stored, true), alignmentOperand),
                        )
                    }

                    ChirMemoryOperation.GET_ELEMENT_BY_NAME, ChirMemoryOperation.STORE_ELEMENT_BY_NAME -> {
                        val write = operation == ChirMemoryOperation.STORE_ELEMENT_BY_NAME
                        val root = when (val ref = (address.type as? ChirResolvedTypeRef)?.type) {
                            is ChirCPointerType -> ref.pointeeType
                            is ChirRefType -> ref.referencedType
                            else -> unsupported(id, "named member access requires reference to struct storage")
                        }
                        if (expression.memberNames.isEmpty()) unsupported(id, "empty member path")
                        val classType = (root as? ChirResolvedTypeRef)?.type as? ChirClassType
                        val rootLayout = if (classType == null) element(address.type, allowManagedAggregate = true)
                            else types.payload(classType, id)
                        val base = operand(address, true)
                        val payload = if (classType == null) base else {
                            val data = PlanValueId(nextValue++)
                            instructions += PlanInstruction(data, types.pointer(), PlanOpcode.GEP,
                                listOf(PlanOperand.Type(types.pointer()), base, integer(1)))
                            PlanOperand.Value(data)
                        }
                        var fieldOwnerType = root
                        var fieldType = root
                        var leafType: PlanTypeId? = null
                        var runtimeAddressSpaceCast = false
                        val indices = expression.memberNames.map { name ->
                            val (index, field) = types.structField(fieldOwnerType, name, id)
                            val stringBackingField = types.isRuntimeStringBackingArrayField(fieldOwnerType, index, field.type)
                            if (write && !field.mutable && !stringBackingField) {
                                unsupported(id, "write to immutable struct field $name")
                            }
                            fieldType = field.type
                            leafType = types.aggregateElementStorageType(fieldOwnerType, index, field.type, id)
                            runtimeAddressSpaceCast = stringBackingField
                            fieldOwnerType = field.type
                            PlanOperand.SignedInteger(index.toLong())
                        }
                        val storageType = leafType ?: unsupported(id, "empty member path")
                        if (types.containsManagedReference(storageType) && !runtimeAddressSpaceCast) {
                            unsupported(id, "managed member access requires GC support")
                        }
                        if (write) {
                            if (value == null || value.type != fieldType || expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) {
                                unsupported(id, "named member store type mismatch")
                            }
                        } else if (value != null || expression.resultType != fieldType || resultType != types.resolve(fieldType, id)) {
                            unsupported(id, "named member load type mismatch")
                        }
                        val pointer = PlanValueId(nextValue++)
                        instructions += PlanInstruction(
                            pointer, types.pointer(), if (classType == null) PlanOpcode.INBOUNDS_GEP else PlanOpcode.GEP,
                            listOf(PlanOperand.Type(rootLayout), payload, integer(0)) + indices,
                        )
                        if (write) {
                            val stored = if (runtimeAddressSpaceCast) {
                                operandAsStorageType(requireNotNull(value), storageType, id)
                            } else {
                                operand(requireNotNull(value), true)
                            }
                            PlanInstruction(null, null, PlanOpcode.STORE,
                                listOf(PlanOperand.Value(pointer), stored, alignmentOperand))
                        } else if (runtimeAddressSpaceCast) {
                            val loaded = PlanValueId(nextValue++)
                            instructions += PlanInstruction(loaded, storageType, PlanOpcode.LOAD, listOf(PlanOperand.Value(pointer), alignmentOperand))
                            PlanInstruction(result, resultType, PlanOpcode.ADDRSPACECAST, listOf(PlanOperand.Value(loaded)))
                        } else {
                            PlanInstruction(result, resultType, PlanOpcode.LOAD, listOf(PlanOperand.Value(pointer), alignmentOperand))
                        }
                    }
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
            if (operation in setOf(ChirMemoryOperation.STORE, ChirMemoryOperation.STORE_ELEMENT_BY_NAME) && definition != null) {
                instructions += PlanInstruction(definition.first, definition.second, PlanOpcode.ZERO_AGGREGATE, emptyList())
            }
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

                    else -> {
                        unsupported(value.semanticId, "invalid aggregate index")
                    }
                }
            if (index !in 0..Int.MAX_VALUE.toLong()) unsupported(value.semanticId, "aggregate index out of range")
            return index
        }

        private fun operandAsStorageType(value: ChirValue, targetType: PlanTypeId, id: ChirSemanticId): PlanOperand.Value {
            val sourceType = types.resolve(value.type, id)
            if (sourceType == targetType) return operand(value, true)
            val source = types.record(sourceType)
            val target = types.record(targetType)
            if (source.kind != PlanTypeKind.POINTER || target.kind != PlanTypeKind.POINTER ||
                source.addressSpace == target.addressSpace
            ) unsupported(id, "runtime field pointer address-space conversion is invalid")
            val cast = PlanValueId(nextValue++)
            instructions += PlanInstruction(cast, targetType, PlanOpcode.ADDRSPACECAST, listOf(operand(value, true)))
            return PlanOperand.Value(cast)
        }

        private fun emitAggregate(
            id: ChirSemanticId,
            result: PlanValueId,
            type: PlanTypeId,
            operands: List<ChirValue>,
            sourceAggregateType: ChirTypeRef? = null,
        ) {
            val record = types.record(type)
            val elementTypes = operands.mapIndexed { index, value ->
                sourceAggregateType?.let { types.aggregateElementStorageType(it, index, value.type, id) }
                    ?: types.resolve(value.type, id)
            }
            val matches = when (record.kind) {
                PlanTypeKind.STRUCT -> record.elements == elementTypes
                PlanTypeKind.ARRAY -> record.arrayLength == operands.size &&
                    operands.indices.all { elementTypes[it] == record.elements.single() }
                else -> false
            }
            if (!matches) unsupported(id, "aggregate construction element types")
            var current = if (operands.isEmpty()) result else PlanValueId(nextValue++)
            instructions += PlanInstruction(current, type, PlanOpcode.ZERO_AGGREGATE, emptyList())
            operands.forEachIndexed { index, value ->
                val next = if (index == operands.lastIndex) result else PlanValueId(nextValue++)
                val actual = types.resolve(value.type, id)
                val expected = elementTypes[index]
                val stored = if (actual == expected) {
                    operand(value)
                } else {
                    val source = types.record(actual)
                    val target = types.record(expected)
                    if (sourceAggregateType == null || !types.isRuntimeStringBackingArrayField(sourceAggregateType, index, value.type) ||
                        source.kind != PlanTypeKind.POINTER || target.kind != PlanTypeKind.POINTER ||
                        source.addressSpace == target.addressSpace
                    ) unsupported(id, "aggregate element ABI type mismatch")
                    val cast = PlanValueId(nextValue++)
                    instructions += PlanInstruction(cast, expected, PlanOpcode.ADDRSPACECAST, listOf(operand(value)))
                    PlanOperand.Value(cast)
                }
                instructions += PlanInstruction(
                    next, type, PlanOpcode.INSERT_VALUE,
                    listOf(PlanOperand.Value(current), stored, PlanOperand.SignedInteger(index.toLong())),
                )
                current = next
            }
        }

        private fun lowerAggregate(
            expression: ChirOtherExpression,
            operation: ChirOtherOperation,
        ) {
            val id = expression.semanticId
            val (result, type) = expressionResults.getValue(id)
            val operands = expression.operands
            if (operation == ChirOtherOperation.TUPLE_PACK) {
                val tuple =
                    (expression.resultType as? ChirResolvedTypeRef)?.type as? ChirTupleType
                        ?: unsupported(id, "tuple_pack requires tuple result")
                if (tuple.elementTypes != operands.map { it.type }) unsupported(id, "tuple_pack element type mismatch")
                emitAggregate(id, result, type, operands, expression.resultType)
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

        /**
         * Numeric CHIR casts are semantic operations, not LLVM instruction spellings.
         * Resolve source signedness and overflow mode before choosing structured opcodes.
         */
        private fun lowerNumericCast(expression: ChirOtherExpression, strategy: ChirOverflowStrategy) {
            val id = expression.semanticId
            val (result, target) = expressionResults.getValue(id)
            val value = expression.operands.singleOrNull() ?: unsupported(id, "numeric cast operand count")
            val source = types.resolve(value.type, id)
            fun isClassReference(ref: ChirTypeRef?): Boolean {
                val reference = (ref as? ChirResolvedTypeRef)?.type as? ChirRefType ?: return false
                return (reference.referencedType as? ChirResolvedTypeRef)?.type is ChirClassType
            }
            if (strategy == ChirOverflowStrategy.NOT_APPLICABLE && source == target &&
                (isClassReference(value.type) || (value.type as? ChirResolvedTypeRef)?.type is ChirGenericType) &&
                isClassReference(expression.resultType)) {
                instructions += PlanInstruction(result, target, PlanOpcode.IDENTITY, listOf(operand(value)))
                return
            }
            val sourcePrimitive = (value.type as? ChirResolvedTypeRef)?.type as? ChirPrimitiveType
            val targetPrimitive = (expression.resultType as? ChirResolvedTypeRef)?.type as? ChirPrimitiveType
            if (sourcePrimitive == null || targetPrimitive == null ||
                types.kind(source) !in setOf(PlanTypeKind.INTEGER, PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE) ||
                types.kind(target) !in setOf(PlanTypeKind.INTEGER, PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE)
            ) {
                unsupported(id, "non-numeric semantic cast requires its runtime/type ABI")
            }
            val sourceFloat = types.isFloat(source)
            val targetFloat = types.isFloat(target)
            val sourceUnsigned = sourcePrimitive in unsignedTypes || sourcePrimitive in setOf(ChirPrimitiveType.BOOL, ChirPrimitiveType.RUNE)
            val targetUnsigned = targetPrimitive in unsignedTypes || targetPrimitive == ChirPrimitiveType.BOOL
            var input = operand(value)

            fun emit(type: PlanTypeId, opcode: PlanOpcode, args: List<PlanOperand>): PlanOperand.Value {
                val temporary = PlanValueId(nextValue++)
                instructions += PlanInstruction(temporary, type, opcode, args)
                return PlanOperand.Value(temporary)
            }

            fun finish(opcode: PlanOpcode, args: List<PlanOperand>) {
                instructions += PlanInstruction(result, target, opcode, args)
            }

            if (targetPrimitive == ChirPrimitiveType.RUNE) {
                if (sourcePrimitive != ChirPrimitiveType.RUNE) unsupported(id, "Rune cast requires Unicode scalar validation")
                finish(PlanOpcode.BITCAST, listOf(input))
                return
            }
            if (targetPrimitive == ChirPrimitiveType.BOOL && sourcePrimitive != ChirPrimitiveType.BOOL) {
                val zero = emit(source, if (sourceFloat) PlanOpcode.FLOAT_CONSTANT else PlanOpcode.INTEGER_CONSTANT,
                    listOf(PlanOperand.SignedInteger(0)))
                finish(if (sourceFloat) PlanOpcode.FCMP_UNE else PlanOpcode.ICMP_NE, listOf(input, zero))
                return
            }
            if (sourceFloat && targetFloat) {
                // A same-width bitcast reuses the SSA value without altering signed zero or NaN bits.
                finish(when {
                    source == target -> PlanOpcode.BITCAST
                    types.width(source) < types.width(target) -> PlanOpcode.FPEXT
                    else -> PlanOpcode.FPTRUNC
                }, listOf(input))
                return
            }
            if (!sourceFloat && targetFloat) {
                finish(if (sourceUnsigned) PlanOpcode.UITOFP else PlanOpcode.SITOFP, listOf(input))
                return
            }
            if (sourceFloat) {
                if (strategy in setOf(ChirOverflowStrategy.THROWING, ChirOverflowStrategy.CHECKED)) {
                    unsupported(id, "checked floating-to-integer cast requires exception/overflow ABI")
                }
                // CJNative uses the saturating LLVM intrinsic for non-throwing float-to-integer conversions.
                finish(if (targetUnsigned) PlanOpcode.FPTOUI_SAT else PlanOpcode.FPTOSI_SAT, listOf(input))
                return
            }

            val sourceWidth = types.width(source)
            val targetWidth = types.width(target)
            fun bounds(width: Int, unsigned: Boolean): Pair<java.math.BigInteger, java.math.BigInteger> {
                val limit = java.math.BigInteger.ONE.shiftLeft(if (unsigned) width else width - 1)
                return (if (unsigned) java.math.BigInteger.ZERO else limit.negate()) to limit.subtract(java.math.BigInteger.ONE)
            }
            val (sourceMin, sourceMax) = bounds(sourceWidth, sourceUnsigned)
            val (targetMin, targetMax) = bounds(targetWidth, targetUnsigned)
            val needsLower = sourceMin < targetMin
            val needsUpper = sourceMax > targetMax
            if ((needsLower || needsUpper) && strategy in setOf(ChirOverflowStrategy.THROWING, ChirOverflowStrategy.CHECKED)) {
                // 多一位符号位可同时无损表示 Int64 和 UInt64 的全部值。
                val wide = types.integerType(maxOf(sourceWidth, targetWidth) + 1)
                val extended = emitValue(wide, if (sourceUnsigned) PlanOpcode.ZEXT else PlanOpcode.SEXT, input)
                val bool = primitive(ChirPrimitiveType.BOOL)
                val limitName = targetPrimitive.renderName.replaceFirstChar { it.uppercase() }.replace("Uint", "UInt")
                fun checkBound(bound: java.math.BigInteger, opcode: PlanOpcode, message: String) {
                    val constant = emitValue(wide, PlanOpcode.INTEGER_CONSTANT, PlanOperand.SignedInteger(bound.longValueExact()))
                    guard(emitValue(bool, opcode, extended, constant)) {
                        val managed = types.pointer(1)
                        val text = emitValue(managed, PlanOpcode.CONSTANT, PlanOperand.Constant(constants.messageAddress(message, id)))
                        val exception = requireNotNull(runtimeCall("rt\$CreateOverflowException_msg", managed, managed to text))
                        runtimeCall("llvm.cj.throw.exception", primitive(ChirPrimitiveType.VOID), managed to exception)
                    }
                }
                if (needsLower) checkBound(targetMin, PlanOpcode.ICMP_SGE, "The result would be less than $limitName.Min.")
                if (needsUpper) checkBound(targetMax, PlanOpcode.ICMP_SLE, "The result would be greater than $limitName.Max.")
            }
            if (strategy == ChirOverflowStrategy.SATURATING) {
                val boolType = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.BOOL), id)
                fun clamp(bound: java.math.BigInteger, compare: PlanOpcode) {
                    val constant = emit(source, PlanOpcode.INTEGER_CONSTANT, listOf(PlanOperand.SignedInteger(bound.toLong())))
                    val outside = emit(boolType, compare, listOf(input, constant))
                    input = emit(source, PlanOpcode.SELECT, listOf(outside, constant, input))
                }
                if (needsLower) clamp(targetMin, if (sourceUnsigned) PlanOpcode.ICMP_ULT else PlanOpcode.ICMP_SLT)
                if (needsUpper) clamp(targetMax, if (sourceUnsigned) PlanOpcode.ICMP_UGT else PlanOpcode.ICMP_SGT)
            }
            finish(when {
                sourceWidth == targetWidth -> PlanOpcode.BITCAST
                sourceWidth > targetWidth -> PlanOpcode.TRUNC
                sourceUnsigned -> PlanOpcode.ZEXT
                else -> PlanOpcode.SEXT
            }, listOf(input))
        }

        /** 从 LLVM 的实际目标布局计算字节数，避免硬编码宿主机指针大小。 */
        private fun sizeOf(element: PlanTypeId): PlanOperand.Value {
            val ptr = types.pointer()
            val end = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(element), emitValue(ptr, PlanOpcode.NULL_POINTER), integer(1))
            return emitValue(primitive(ChirPrimitiveType.INT64), PlanOpcode.PTRTOINT, end)
        }

        private fun instanceSize(info: PlanOperand.Value, id: ChirSemanticId): PlanOperand.Value {
            val field = emitValue(types.pointer(), PlanOpcode.GEP, PlanOperand.Type(types.metadataType(false, id)),
                info, integer(0), PlanOperand.SignedInteger(CjNative64TypeInfoField.INSTANCE_SIZE.ordinal.toLong()))
            val size = emitValue(primitive(ChirPrimitiveType.INT32), PlanOpcode.LOAD, field, PlanOperand.SignedInteger(0))
            return emitValue(primitive(ChirPrimitiveType.INT64), PlanOpcode.ZEXT, size)
        }

        /** RawArray 由 TypeInfo 指针、i64 长度及连续数据区组成。 */
        private fun arrayData(array: PlanOperand.Value): PlanOperand.Value {
            val ptr = types.pointer()
            val length = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(ptr), array, integer(1))
            return emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(primitive(ChirPrimitiveType.INT64)), length, integer(1))
        }

        /** 用剩余长度限制每次迭代的步长，逆向复制时从尾部开始，保证重叠区域的 memmove 语义。 */
        private fun arrayLoop(
            name: String, length: PlanOperand.Value, maximum: Long,
            body: (PlanOperand.Value, PlanOperand.Value, PlanOperand.Value) -> Unit,
        ) {
            val initial = activeBlock
            val condition = PlanBlockId(nextBlock++)
            val step = PlanBlockId(nextBlock++)
            val done = PlanBlockId(nextBlock++)
            val i64 = primitive(ChirPrimitiveType.INT64)
            val bool = primitive(ChirPrimitiveType.BOOL)
            val zero = longConstant(0)
            val limit = longConstant(maximum)
            val next = PlanValueId(nextValue++)
            branch(condition)
            split(condition, "$name.condition")
            val offset = emitValue(i64, PlanOpcode.PHI, zero, PlanOperand.Block(initial), PlanOperand.Value(next), PlanOperand.Block(step))
            branch(emitValue(bool, PlanOpcode.ICMP_SLT, offset, length), step, done)
            split(step, "$name.body")
            val remaining = emitValue(i64, PlanOpcode.SUBTRACT, length, offset)
            val count = if (maximum == 1L) limit else emitValue(i64, PlanOpcode.SELECT,
                emitValue(bool, PlanOpcode.ICMP_ULT, remaining, limit), remaining, limit)
            body(offset, remaining, count)
            instructions += PlanInstruction(next, i64, PlanOpcode.ADD, listOf(offset, count))
            branch(condition)
            split(done, "$name.end")
        }

        private fun lowerArrayTransfer(expression: ChirOtherExpression, copy: Boolean) {
            val id = expression.semanticId
            val args = expression.operands
            val (result, resultType) = expressionResults.getValue(id)
            val array = (args.firstOrNull()?.type as? ChirResolvedTypeRef)?.type as? ChirRawArrayType
                ?: unsupported(id, "expected RawArray")
            val element = array.elementType
            val indexType = ChirResolvedTypeRef(ChirPrimitiveType.INT64)
            if (expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.UNIT) ||
                (if (copy) args.size != 5 || args[1].type != args[0].type || args.drop(2).any { it.type != indexType }
                else args.size != 3 || args[1].type != indexType || args[2].type != element)
            ) unsupported(id, "invalid RawArray transfer signature")
            val ptr = types.pointer()
            val managed = types.pointer(1)
            val i64 = primitive(ChirPrimitiveType.INT64)
            val bool = primitive(ChirPrimitiveType.BOOL)
            val void = primitive(ChirPrimitiveType.VOID)
            val byte = primitive(ChirPrimitiveType.UINT8)
            val layout = types.resolve(element, id)
            val component = (element as? ChirResolvedTypeRef)?.type
            fun hasReferences(ref: ChirTypeRef): Boolean = when (val t = (ref as? ChirResolvedTypeRef)?.type) {
                is ChirClassType, is ChirRawArrayType, is ChirRefType, is ChirBoxType -> true
                is ChirTupleType -> t.elementTypes.any(::hasReferences)
                is ChirStructType -> t.fieldTypes.any(::hasReferences)
                is ChirVArrayType -> hasReferences(t.elementType)
                else -> false
            }
            val reference = component is ChirRefType || component is ChirClassType || component is ChirRawArrayType
            val aggregate = !reference && (hasReferences(element) || types.containsManagedReference(layout))
            val values = args.map(::operand)
            fun gc(value: PlanOperand.Value) = emitValue(managed, PlanOpcode.ADDRSPACECAST, value)
            val data = arrayData(values[0])
            if (!copy) {
                if (component is ChirGenericType || aggregate) unsupported(id, "array fill requires aggregate or generic barrier")
                val base = if (reference) gc(values[0]) else null
                val value = if (reference && layout != managed) gc(values[2]) else values[2]
                arrayLoop("rawarray.fill", values[1], 1) { offset, _, _ ->
                    val address = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(layout), data, offset)
                    if (base != null) runtimeCall("llvm.cj.gcwrite.ref", void, managed to value, managed to base, managed to gc(address))
                    else instructions += PlanInstruction(null, null, PlanOpcode.STORE, listOf(address, value, PlanOperand.SignedInteger(0)))
                }
            } else {
                val strategy = when {
                    component is ChirGenericType -> "generic"
                    reference -> "ref"
                    aggregate -> "struct"
                    else -> null
                }
                val stride = if (component is ChirGenericType) instanceSize(typeInfo(element, id), id) else sizeOf(layout)
                fun start(base: PlanOperand.Value, index: PlanOperand.Value) = gc(emitValue(ptr, PlanOpcode.GEP,
                    PlanOperand.Type(byte), base, emitValue(i64, PlanOpcode.MULTIPLY, index, stride)))
                val source = start(data, values[2])
                val destination = start(arrayData(values[1]), values[3])
                val sourceBase = gc(values[0])
                val destinationBase = gc(values[1])
                val reverse = emitValue(bool, PlanOpcode.AND, emitValue(bool, PlanOpcode.ICMP_EQ, values[0], values[1]),
                    emitValue(bool, PlanOpcode.ICMP_UGT, values[3], values[2]))
                val length = emitValue(i64, PlanOpcode.MULTIPLY, values[4], stride)
                val notVolatile = emitValue(bool, PlanOpcode.INTEGER_CONSTANT, PlanOperand.SignedInteger(0))
                arrayLoop("rawarray.copy", length, 2147483640L) { offset, remaining, count ->
                    val start = emitValue(i64, PlanOpcode.SELECT, reverse, emitValue(i64, PlanOpcode.SUBTRACT, remaining, count), offset)
                    val from = emitValue(managed, PlanOpcode.GEP, PlanOperand.Type(byte), source, start)
                    val to = emitValue(managed, PlanOpcode.GEP, PlanOperand.Type(byte), destination, start)
                    if (strategy == null) runtimeCall("llvm.memmove.p1.p1.i64", void, managed to to, managed to from, i64 to count, bool to notVolatile)
                    else runtimeCall("llvm.cj.array.copy.$strategy.i64", void, managed to destinationBase, managed to to,
                        managed to sourceBase, managed to from, i64 to count)
                }
            }
            instructions += PlanInstruction(result, resultType, PlanOpcode.ZERO_AGGREGATE, emptyList())
        }

        private fun lowerArrayAllocation(expression: ChirOtherExpression) {
            val id = expression.semanticId
            val (result, ptr) = expressionResults.getValue(id)
            val raw = (expression.resultType as? ChirResolvedTypeRef)?.type as? ChirRawArrayType ?: unsupported(id, "array result")
            val element = (raw.elementType as? ChirResolvedTypeRef)?.type as? ChirPrimitiveType ?: unsupported(id, "array allocation layout")
            val count = expression.operands.singleOrNull() ?: unsupported(id, "array length")
            if (count.type != ChirResolvedTypeRef(ChirPrimitiveType.INT64)) unsupported(id, "array length type")
            val length = operand(count)
            val i64 = primitive(ChirPrimitiveType.INT64)
            val i32 = primitive(ChirPrimitiveType.INT32)
            val void = primitive(ChirPrimitiveType.VOID)
            fun info(name: String) = emitValue(ptr, PlanOpcode.GLOBAL_ADDRESS, PlanOperand.Global(constants.metadataIndex(name, false, id)))
            guard(emitValue(primitive(ChirPrimitiveType.BOOL), PlanOpcode.ICMP_SGE, length, longConstant(0))) {
                val exceptionType = info("std.core:NegativeArraySizeException.ti")
                val rounded = emitValue(i64, PlanOpcode.ADD, instanceSize(exceptionType, id), longConstant(7))
                val aligned = emitValue(i64, PlanOpcode.AND, rounded, longConstant(-8))
                val size = emitValue(i32, PlanOpcode.TRUNC, emitValue(i64, PlanOpcode.ADD, aligned, sizeOf(ptr)))
                val ex = requireNotNull(runtimeCall("MCC_NewObject", ptr, ptr to exceptionType, i32 to size))
                runtimeCall("_CNat26NegativeArraySizeException6<init>Hv", void, ptr to ex, ptr to exceptionType)
                runtimeCall("MCC_ThrowException", void, ptr to ex)
            }
            val width = when (val bits = types.width(primitive(element))) {
                1 -> 8
                8, 16, 32, 64 -> bits
                else -> unsupported(id, "array element width")
            }
            val name = element.renderName.replaceFirstChar { it.uppercase() }.replace("Uint", "UInt")
            val allocated = requireNotNull(runtimeCall("MCC_NewArray$width", ptr, ptr to info("RawArray<$name>.ti"), i64 to length))
            instructions += PlanInstruction(result, ptr, PlanOpcode.IDENTITY, listOf(allocated))
        }

        private fun lowerOther(expression: ChirOtherExpression) {
            val (result, type) = expressionResults.getValue(expression.semanticId)
            if (expression.attributes.isNotEmpty()) unsupported(expression.semanticId, "other expression attributes")
            if (expression.intrinsicKind == ChirIntrinsicKind.ARRAY_BUILT_IN_COPY_TO) return lowerArrayTransfer(expression, true)
            when (ChirOtherOperation.parse(expression.operation)) {
                ChirOtherOperation.RAW_ARRAY_INIT_BY_VALUE -> return lowerArrayTransfer(expression, false)
                ChirOtherOperation.RAW_ARRAY_ALLOCATE -> return lowerArrayAllocation(expression)
                else -> Unit
            }
            if (expression.intrinsicKind == ChirIntrinsicKind.VECTOR_COMPARE_32 ||
                expression.intrinsicKind == ChirIntrinsicKind.VECTOR_INDEX_BYTE_32) {
                val id = expression.semanticId
                val compare = expression.intrinsicKind == ChirIntrinsicKind.VECTOR_COMPARE_32
                val args = expression.operands
                if (expression.resultType != ChirResolvedTypeRef(ChirPrimitiveType.INT64) || args.size != (if (compare) 4 else 3)) {
                    unsupported(id, "vector intrinsic signature")
                }
                val byte = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.UINT8), id)
                fun window(start: Int): PlanOperand.Value {
                    val array = (args[start].type as? ChirResolvedTypeRef)?.type as? ChirRawArrayType
                    if (array == null || types.resolve(array.elementType, id) != byte || args[start + 1].type != expression.resultType)
                        unsupported(id, "expected RawArray byte window with Int64 offset")
                    val payload = emitValue(types.pointer(), PlanOpcode.GEP, PlanOperand.Type(types.pointer()), operand(args[start]), integer(1))
                    val offset = emitValue(type, PlanOpcode.ADD, longConstant(8), operand(args[start + 1]))
                    return emitValue(types.pointer(), PlanOpcode.INBOUNDS_GEP, PlanOperand.Type(byte), payload, offset)
                }
                val first = window(0)
                val second = if (compare) window(2) else {
                    if (types.resolve(args[2].type, id) != byte) unsupported(id, "expected byte search value")
                    operand(args[2])
                }
                instructions += PlanInstruction(result, type,
                    if (compare) PlanOpcode.BYTE_COMPARE_32 else PlanOpcode.BYTE_INDEX_32, listOf(first, second))
                return
            }
            if (expression.intrinsicKind == ChirIntrinsicKind.ARRAY_GET_UNCHECKED) {
                val id = expression.semanticId
                if (expression.operands.size != 2) unsupported(id, "array access arity")
                val (array, index) = expression.operands
                val raw = (array.type as? ChirResolvedTypeRef)?.type as? ChirRawArrayType ?: unsupported(id, "array operand")
                if (raw.elementType != expression.resultType || (raw.elementType as? ChirResolvedTypeRef)?.type !is ChirGenericType ||
                    index.type != ChirResolvedTypeRef(ChirPrimitiveType.INT64)) unsupported(id, "generic array element or index")
                val ptr = types.pointer()
                val i64 = types.resolve(index.type, id)
                val i32 = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.INT32), id)
                val byte = types.resolve(ChirResolvedTypeRef(ChirPrimitiveType.UINT8), id)
                val sizeField = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(types.metadataType(false, id)),
                    typeInfo(raw.elementType, id), integer(0), PlanOperand.SignedInteger(CjNative64TypeInfoField.INSTANCE_SIZE.ordinal.toLong()))
                val size = emitValue(i32, PlanOpcode.LOAD, sizeField, PlanOperand.SignedInteger(0))
                val stride = emitValue(i64, PlanOpcode.ZEXT, size)
                val offset = emitValue(i64, PlanOpcode.MULTIPLY, stride, operand(index))
                // RawArray 对象头由原生 TypeInfo 指针和 i64 长度构成。
                val nullPtr = emitValue(ptr, PlanOpcode.NULL_POINTER)
                val end = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(ptr), nullPtr, integer(1))
                val header = emitValue(i64, PlanOpcode.ADD, emitValue(i64, PlanOpcode.PTRTOINT, end), longConstant(8))
                val address = emitValue(ptr, PlanOpcode.GEP, PlanOperand.Type(byte), operand(array), emitValue(i64, PlanOpcode.ADD, header, offset))
                instructions += PlanInstruction(result, type, PlanOpcode.LOAD, listOf(address, PlanOperand.SignedInteger(0)))
                return
            }
            if (expression.intrinsicKind == ChirIntrinsicKind.RAW_ARRAY_REFEQ) {
                if (expression.operands.size != 2 ||
                    expression.operands[0].type != expression.operands[1].type ||
                    (expression.operands[0].type as? ChirResolvedTypeRef)?.type !is ChirRawArrayType ||
                    types.kind(type) != PlanTypeKind.INTEGER || types.width(type) != 1
                ) {
                    unsupported(expression.semanticId, "RAW_ARRAY_REFEQ requires two matching RawArray references and a Bool result")
                }
                instructions += PlanInstruction(
                    result,
                    type,
                    PlanOpcode.ICMP_EQ,
                    expression.operands.map(::operand),
                )
                return
            }
            val operation = ChirOtherOperation.parse(expression.operation)
            operation?.typeCastOverflowStrategy?.let {
                lowerNumericCast(expression, it)
                return
            }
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
            val (result, type) = expressionResults.getValue(expression.semanticId)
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
                                PlanOperand.Constant(
                                    constants.lowerTyped(ChirTypedConstant(value.type, value.constant), value.semanticId),
                                )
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
            if (function.returnType == ChirResolvedTypeRef(ChirPrimitiveType.UNIT)) {
                if (value != null) {
                    if (value.type != function.returnType) unsupported(terminator.semanticId, "Unit return value type mismatch")
                    operand(value)
                }
                instructions += PlanInstruction(null, null, PlanOpcode.RETURN_VOID, emptyList())
                return
            }
            if ((value == null && types.kind(returnType) != PlanTypeKind.VOID) ||
                (
                    value != null && (
                        types.kind(
                            returnType,
                        ) == PlanTypeKind.VOID || types.resolve(value.type, value.semanticId) != returnType
                    )
                )
            ) {
                unsupported(terminator.semanticId, "return value type mismatch")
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
            val definition = values[value.semanticId] ?: if (value is ChirParameterValue) {
                unsupported(value.semanticId, "parameter is not declared in function")
            } else {
                unsupported(value.semanticId, "undefined SSA value")
            }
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
            callArgument: Boolean = false,
        ): PlanOperand.Value {
            if (value.attributes.any {
                    !(allowAlignment && it is ChirStringAttribute && it.key == "align" ||
                        callArgument && it is ChirBooleanAttribute && it.key == "noundef")
                }
            ) {
                unsupported(value.semanticId, "value attributes")
            }
            val type = types.resolve(value.type, value.semanticId)
            val id =
                when (value) {
                    is ChirConstantValue -> {
                        val result = PlanValueId(nextValue++)
                        val index = constants.lowerTyped(ChirTypedConstant(value.type, value.constant), value.semanticId)
                        instructions += PlanInstruction(result, type, PlanOpcode.CONSTANT, listOf(PlanOperand.Constant(index)))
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
                ChirPrimitiveType.UINT_NATIVE,
            )

        fun unsupported(
            id: ChirSemanticId,
            detail: String,
        ): Nothing = throw CodegenLoweringException("structured LLVM lowering does not support $detail", id)
    }
}
