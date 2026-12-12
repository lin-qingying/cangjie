package org.cangnova.cangjie.llvm.api.plan

/** Validates all references before a plan crosses the JNI boundary. */
object LlvmModulePlanValidator {
    fun validate(plan: LlvmModulePlan) {
        require(plan.protocolVersion == LlvmModulePlanCodec.CURRENT_VERSION) {
            "unsupported LLVM module plan version: ${plan.protocolVersion}"
        }
        require(plan.moduleName.isNotBlank()) {
            "module name must not be blank"
        }

        val types = plan.types.associateBy { it.id }
        require(types.keys.all { it.value >= 0 }) { "negative type ID" }
        require(types.size == plan.types.size) {
            "duplicate type ID"
        }
        val defined = mutableSetOf<PlanTypeId>()
        val nominalNames = mutableSetOf<String>()
        for (type in plan.types) {
            require(
                type.addressSpace in 0..0xffffff &&
                    (type.kind == PlanTypeKind.POINTER || type.addressSpace == 0),
            ) { "invalid pointer address space" }
            require(type.elements.all { it in defined && types.getValue(it).kind != PlanTypeKind.VOID }) {
                "aggregate requires previously defined sized element types (no by-value cycles)"
            }
            when (type.kind) {
                PlanTypeKind.ARRAY -> {
                    require(type.name == null && type.arrayLength >= 0 && type.elements.size == 1) {
                        "invalid array type"
                    }
                }

                PlanTypeKind.STRUCT -> {
                    require(
                        type.arrayLength == 0 && (
                            type.name == null ||
                                (type.name.isNotBlank() && type.name.none { it.code == 0 } && nominalNames.add(type.name))
                        ),
                    ) { "invalid or duplicate struct name" }
                }

                else -> {
                    require(type.name == null && type.elements.isEmpty() && type.arrayLength == 0) { "unexpected scalar type metadata" }
                }
            }
            defined.add(type.id)
            when (type.kind) {
                PlanTypeKind.INTEGER -> {
                    require(type.bitWidth in 1..8_388_608) {
                        "integer type ${type.id.value} has invalid width"
                    }
                }

                else -> {
                    require(type.bitWidth == 0) {
                        "non-integer type ${type.id.value} must not specify a bit width"
                    }
                }
            }
        }

        for ((index, metadata) in plan.metadata.withIndex()) {
            when (metadata) {
                is PlanMetadata.StringValue -> {
                    Unit
                }

                is PlanMetadata.ConstantValue -> {
                    require(metadata.constantIndex in plan.constants.indices) {
                        "unknown metadata constant"
                    }
                }

                is PlanMetadata.Tuple -> {
                    require(metadata.operands.all { it == null || it.value in 0 until index }) {
                        "metadata tuples require earlier operands (no cycles or forward references)"
                    }
                }
            }
        }

        fun requireTuple(id: PlanMetadataId) {
            require(plan.metadata.getOrNull(id.value) is PlanMetadata.Tuple) { "metadata attachment requires a tuple" }
        }

        fun validateAttachments(
            attachments: List<PlanMetadataAttachment>,
            reserveRelatedType: Boolean,
        ) {
            for (attachment in attachments) {
                require(
                    attachment.name.isNotBlank() && attachment.name.none { it.code == 0 } &&
                        (!reserveRelatedType || attachment.name != "RelatedType"),
                ) { "invalid metadata attachment name" }
                requireTuple(attachment.node)
            }
        }
        require(
            plan.namedMetadata
                .map { it.name }
                .distinct()
                .size == plan.namedMetadata.size,
        ) { "duplicate named metadata" }
        for (named in plan.namedMetadata) {
            require(named.name.isNotBlank() && named.name.none { it.code == 0 }) { "invalid named metadata name" }
            named.nodes.forEach(::requireTuple)
        }

        val functionNames = plan.functions.map { it.name } + plan.globals.map { it.name }
        require(functionNames.all(String::isNotBlank)) {
            "function name must not be blank"
        }
        require(functionNames.distinct().size == functionNames.size) {
            "duplicate module symbol name"
        }

        require(plan.initializerFunctions.distinct().size == plan.initializerFunctions.size) {
            "duplicate module initializer"
        }
        for (index in plan.initializerFunctions) {
            val function = plan.functions.getOrNull(index)
            require(function != null && function.parameters.isEmpty() && types[function.returnType]?.kind == PlanTypeKind.VOID) {
                "module initializer must reference a parameterless void function"
            }
        }

        for ((index, constant) in plan.constants.withIndex()) {
            val type = types[constant.type] ?: throw IllegalArgumentException("unknown constant type")
            require(type.kind != PlanTypeKind.VOID) { "void constant" }
            when (constant.kind) {
                PlanConstantKind.BITS -> {
                    require(constant.references.isEmpty()) { "unexpected constant references" }
                    require(type.kind != PlanTypeKind.FLOAT || constant.bits in 0..0xffffffffL) { "invalid Float32 bits" }
                    require(type.kind !in setOf(PlanTypeKind.POINTER, PlanTypeKind.ARRAY, PlanTypeKind.STRUCT) || constant.bits == 0L) {
                        "invalid zero constant"
                    }
                }

                PlanConstantKind.AGGREGATE -> {
                    require(
                        constant.bits == 0L && type.kind in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT),
                    ) { "invalid aggregate constant" }
                    val count = if (type.kind == PlanTypeKind.ARRAY) type.arrayLength else type.elements.size
                    require(constant.references.size == count) { "constant element count mismatch" }
                    constant.references.forEachIndexed { field, child ->
                        require(child in 0 until index) { "invalid constant dependency" }
                        val expected = if (type.kind == PlanTypeKind.ARRAY) type.elements.single() else type.elements[field]
                        require(plan.constants[child].type == expected) { "constant element type mismatch" }
                    }
                }

                PlanConstantKind.GLOBAL_ARRAY_ELEMENT_ADDRESS -> {
                    require(
                        type.kind == PlanTypeKind.POINTER && type.addressSpace == 0 &&
                            constant.bits in 0..Int.MAX_VALUE.toLong() && constant.references.size == 1 &&
                            constant.references.single() in plan.globals.indices,
                    ) { "invalid global array element address" }
                    val array = types.getValue(plan.globals[constant.references.single()].type)
                    require(
                        array.kind == PlanTypeKind.ARRAY && array.elements.singleOrNull()?.let(types::get)?.let {
                            it.kind == PlanTypeKind.POINTER && it.addressSpace == 0
                        } == true && constant.bits < array.arrayLength,
                    ) {
                        "global array element address requires an in-range native pointer array"
                    }
                }

                PlanConstantKind.TAGGED_NATIVE_POINTER -> {
                    require(
                        type.kind == PlanTypeKind.POINTER && type.addressSpace == 0 &&
                            constant.bits < 0 && constant.references.isEmpty() && plan.dataLayout.isNotBlank(),
                    ) { "short GC bitmap requires a tagged 64-bit native pointer and explicit target layout" }
                }

                PlanConstantKind.MANAGED_GLOBAL_ADDRESS -> {
                    require(type.kind == PlanTypeKind.POINTER && type.addressSpace == 1 && constant.bits == 0L &&
                        constant.references.singleOrNull() in plan.globals.indices) { "invalid managed global address" }
                }

                PlanConstantKind.FUNCTION_ADDRESS, PlanConstantKind.GLOBAL_ADDRESS -> {
                    val count = if (constant.kind == PlanConstantKind.FUNCTION_ADDRESS) plan.functions.size else plan.globals.size
                    require(
                        type.kind == PlanTypeKind.POINTER && type.addressSpace == 0 && constant.bits == 0L &&
                            constant.references.size == 1 && constant.references.single() in 0 until count,
                    ) { "invalid constant symbol reference" }
                }
            }
        }
        if (plan.globals.any { it.relatedType != null }) {
            require(functionNames.none { it == "cangjie.related_types" || it == "llvm.used" }) {
                "RelatedType retention uses reserved symbols"
            }
        }
        val retainedExtensionTables =
            plan.globals.filter { global ->
                global.attributes.any { it.name == "InnerTypeExtensions" }
            }
        require(
            retainedExtensionTables.size <= 1 &&
                (retainedExtensionTables.isEmpty() || "llvm.used" !in functionNames),
        ) { "extension table retention uses a unique table and reserved llvm.used symbol" }
        for (global in plan.globals) {
            val type = types[global.type] ?: throw IllegalArgumentException("unknown global type")
            require(type.kind != PlanTypeKind.VOID) { "global requires a sized type" }
            val functionIndex = global.initializerFunctionIndex
            val constantIndex = global.initializerConstantIndex
            if (constantIndex != null) {
                require(
                    global.initializerBits == null && functionIndex == null &&
                        plan.constants.getOrNull(constantIndex)?.type == global.type,
                ) { "invalid global constant initializer" }
            }
            if (functionIndex != null) {
                require(
                    global.initializerBits == null && type.kind == PlanTypeKind.POINTER && type.addressSpace == 0 &&
                        functionIndex in plan.functions.indices,
                ) {
                    "invalid global function initializer"
                }
            }
            require(
                global.initializerBits != null || functionIndex != null || constantIndex != null ||
                    global.linkage == PlanGlobalLinkage.EXTERNAL,
            ) {
                "local linkage requires a definition"
            }
            require(
                global.linkage !in setOf(PlanGlobalLinkage.INTERNAL, PlanGlobalLinkage.PRIVATE) ||
                    global.visibility == PlanGlobalVisibility.DEFAULT,
            ) { "local linkage requires default visibility" }
            validateAttachments(global.metadata, reserveRelatedType = true)
            require(
                global.attributes
                    .map { it.name }
                    .distinct()
                    .size == global.attributes.size &&
                    global.attributes.all {
                        it.name.isNotBlank() && it.name.none { c -> c.code == 0 } &&
                            it.value.none { c -> c.code == 0 }
                    },
            ) { "invalid or duplicate global attribute" }
            global.relatedType?.let { id ->
                val layout = types[id]
                require(layout?.kind == PlanTypeKind.STRUCT && !layout.name.isNullOrBlank()) {
                    "RelatedType requires a named struct type"
                }
            }
            val align = global.alignment
            require(align == 0L || (align in 1..(1L shl 32) && align and (align - 1) == 0L)) {
                "invalid global alignment"
            }
            global.initializerBits?.let { bits ->
                require(type.kind != PlanTypeKind.POINTER || bits == 0L) { "unsupported pointer initializer" }
                require(type.kind != PlanTypeKind.FLOAT || bits in 0..0xffffffffL) { "invalid Float32 initializer" }
                require(type.kind !in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT) || bits == 0L) { "aggregate initializer must be zero" }
            }
        }

        for (function in plan.functions) {
            validateAttachments(function.metadata, reserveRelatedType = false)
            require(function.returnType in types && function.parameters.all { it.type in types }) {
                "unknown function signature type"
            }
        }
        for (function in plan.functions) {
            require(function.returnType in types) {
                "function ${function.name} references unknown return type ${function.returnType.value}"
            }
            val valueTypes = linkedMapOf<PlanValueId, PlanTypeId>()
            require(!function.internalLinkage || function.blocks.isNotEmpty()) { "internal function requires a body" }
            for (parameter in function.parameters) {
                if (parameter.alignment != 0) {
                    require(parameter.alignment > 0 && parameter.alignment.countOneBits() == 1 &&
                        types[parameter.type]?.kind == PlanTypeKind.POINTER) { "alignment requires a pointer and a power of two" }
                }
                require(parameter.name.isNotBlank()) {
                    "parameter name must not be blank"
                }
                require(parameter.type in types) {
                    "parameter ${parameter.name} references unknown type ${parameter.type.value}"
                }
                require(parameter.value.value >= 0 && types.getValue(parameter.type).kind != PlanTypeKind.VOID) {
                    "invalid parameter type or ID"
                }
                require(valueTypes.put(parameter.value, parameter.type) == null) {
                    "duplicate value ID ${parameter.value.value}"
                }
            }

            val blockIds = function.blocks.map { it.id }
            require(blockIds.all { it.value >= 0 }) { "negative block ID" }
            require(blockIds.distinct().size == blockIds.size) {
                "function ${function.name} has duplicate block IDs"
            }
            // Empty body represents an external declaration.
            if (function.blocks.isEmpty()) continue
            val validBlockIds = blockIds.toSet()
            val entry = blockIds.first()
            val predecessors = blockIds.associateWith { mutableSetOf<PlanBlockId>() }
            val parallelTargets = mutableSetOf<PlanBlockId>()
            for (block in function.blocks) {
                val terminator = block.instructions.lastOrNull()
                require(terminator != null && terminator.opcode.isTerminator) { "block ${block.name} has no terminator" }
                for (target in terminator.operands.filterIsInstance<PlanOperand.Block>()) {
                    require(target.id in validBlockIds && target.id != entry) { "invalid branch target ${target.id.value}" }
                    if (!predecessors.getValue(target.id).add(block.id)) parallelTargets.add(target.id)
                }
            }
            val dominators = calculateDominators(blockIds, predecessors)
            val definitionBlocks = mutableMapOf<PlanValueId, PlanBlockId>()
            val pendingPhis = mutableListOf<Pair<PlanBlockId, PlanInstruction>>()
            for (block in function.blocks) {
                require(block.name.isNotBlank()) {
                    "function ${function.name} has a blank block name"
                }
                require(block.instructions.isNotEmpty()) {
                    "function ${function.name} block ${block.name} has no instructions"
                }
                var seenNonPhi = false
                for ((index, instruction) in block.instructions.withIndex()) {
                    require(instruction.opcode == PlanOpcode.CALL ||
                        (!instruction.tailCall && instruction.noUndefArguments.isEmpty())) { "unexpected call attributes" }
                    if (instruction.opcode == PlanOpcode.PHI) {
                        require(!seenNonPhi) { "PHI must precede other instructions" }
                        val result = requireNotNull(instruction.result)
                        val type = requireNotNull(instruction.resultType)
                        require(result.value >= 0 && result !in valueTypes) { "invalid PHI result" }
                        require(
                            types[type]?.kind?.let {
                                it != PlanTypeKind.VOID
                            } == true,
                        ) { "PHI requires a non-void type" }
                        require(instruction.operands.isNotEmpty() && instruction.operands.size % 2 == 0) {
                            "PHI requires incoming value/block pairs"
                        }
                        valueTypes[result] = type
                        definitionBlocks[result] = block.id
                        pendingPhis += block.id to instruction
                        continue
                    }
                    seenNonPhi = true
                    val expectedOperands =
                        when (instruction.opcode) {
                            PlanOpcode.INTEGER_CONSTANT, PlanOpcode.FLOAT_CONSTANT -> 1

                            PlanOpcode.ADD, PlanOpcode.SUBTRACT, PlanOpcode.MULTIPLY,
                            PlanOpcode.AND, PlanOpcode.OR, PlanOpcode.XOR,
                            PlanOpcode.SHL, PlanOpcode.ASHR, PlanOpcode.LSHR,
                            PlanOpcode.ICMP_EQ, PlanOpcode.ICMP_NE, PlanOpcode.ICMP_SLT, PlanOpcode.ICMP_SLE,
                            PlanOpcode.ICMP_SGT, PlanOpcode.ICMP_SGE, PlanOpcode.ICMP_ULT, PlanOpcode.ICMP_ULE,
                            PlanOpcode.ICMP_UGT, PlanOpcode.ICMP_UGE,
                            PlanOpcode.SDIV, PlanOpcode.UDIV, PlanOpcode.SREM, PlanOpcode.UREM,
                            PlanOpcode.FADD, PlanOpcode.FSUB, PlanOpcode.FMUL, PlanOpcode.FDIV, PlanOpcode.FREM,
                            PlanOpcode.FCMP_OEQ, PlanOpcode.FCMP_UNE, PlanOpcode.FCMP_OLT,
                            PlanOpcode.FCMP_OLE, PlanOpcode.FCMP_OGT, PlanOpcode.FCMP_OGE,
                            -> 2

                            PlanOpcode.RETURN, PlanOpcode.BRANCH,
                            PlanOpcode.TRUNC, PlanOpcode.ZEXT, PlanOpcode.SEXT, PlanOpcode.BITCAST,
                            PlanOpcode.NEG, PlanOpcode.BIT_NOT, PlanOpcode.LOGICAL_NOT, PlanOpcode.IDENTITY, PlanOpcode.FNEG,
                            PlanOpcode.FPTRUNC, PlanOpcode.FPEXT, PlanOpcode.SITOFP,
                            PlanOpcode.UITOFP, PlanOpcode.FPTOSI, PlanOpcode.FPTOUI,
                            PlanOpcode.FPTOSI_SAT, PlanOpcode.FPTOUI_SAT,
                            PlanOpcode.PTRTOINT, PlanOpcode.INTTOPTR, PlanOpcode.ADDRSPACECAST,
                            -> 1

                            PlanOpcode.LOAD, PlanOpcode.BYTE_COMPARE_32, PlanOpcode.BYTE_INDEX_32 -> 2

                            PlanOpcode.CONDITIONAL_BRANCH, PlanOpcode.SELECT, PlanOpcode.ALLOCA,
                            PlanOpcode.STORE,
                            -> 3

                            PlanOpcode.RETURN_VOID, PlanOpcode.UNREACHABLE, PlanOpcode.NULL_POINTER, PlanOpcode.ZERO_AGGREGATE -> 0

                            PlanOpcode.CALL, PlanOpcode.INDIRECT_CALL, PlanOpcode.EXTRACT_VALUE, PlanOpcode.INSERT_VALUE,
                            PlanOpcode.GEP, PlanOpcode.INBOUNDS_GEP,
                            -> instruction.operands.size

                            PlanOpcode.FUNCTION_ADDRESS, PlanOpcode.GLOBAL_ADDRESS, PlanOpcode.CONSTANT -> 1

                            PlanOpcode.PHI -> error("PHI handled separately")
                        }
                    require(instruction.operands.size == expectedOperands) {
                        "${instruction.opcode} in ${function.name}/${block.name} expects " +
                            "$expectedOperands operands, got ${instruction.operands.size}"
                    }

                    for (operand in instruction.operands.filterIsInstance<PlanOperand.Value>()) {
                        val definingBlock = definitionBlocks[operand.id]
                        require(operand.id in valueTypes && (definingBlock == null || dominators.dominates(definingBlock, block.id))) {
                            "instruction $index references unavailable or non-dominating SSA value ${operand.id.value}"
                        }
                    }
                    when (instruction.opcode) {
                        PlanOpcode.EXTRACT_VALUE, PlanOpcode.INSERT_VALUE -> {
                            val insert = instruction.opcode == PlanOpcode.INSERT_VALUE
                            val start = if (insert) 2 else 1
                            require(instruction.operands.size > start) { "missing aggregate indices" }
                            val aggregate =
                                instruction.operands[0] as? PlanOperand.Value
                                    ?: throw IllegalArgumentException("aggregate must be an SSA value")
                            val aggregateType = valueTypes.getValue(aggregate.id)
                            var current = types.getValue(aggregateType)
                            for (operand in instruction.operands.drop(start)) {
                                val index =
                                    (operand as? PlanOperand.SignedInteger)?.value
                                        ?: throw IllegalArgumentException("aggregate index must be constant")
                                current = indexedAggregateType(current, index, types)
                            }
                            val resultType = requireNotNull(instruction.resultType)
                            if (insert) {
                                val value =
                                    instruction.operands[1] as? PlanOperand.Value
                                        ?: throw IllegalArgumentException("insert value must be SSA")
                                require(valueTypes[value.id] == current.id && resultType == aggregateType) { "insertvalue type mismatch" }
                            } else {
                                require(resultType == current.id) { "extractvalue type mismatch" }
                            }
                            val result = requireNotNull(instruction.result)
                            require(result.value >= 0 && result !in valueTypes) { "invalid aggregate result" }
                            valueTypes[result] = resultType
                            definitionBlocks[result] = block.id
                        }

                        PlanOpcode.GLOBAL_ADDRESS -> {
                            val target =
                                instruction.operands.single() as? PlanOperand.Global
                                    ?: throw IllegalArgumentException("global address requires a global reference")
                            require(target.index in plan.globals.indices) { "unknown global address" }
                            val result = requireNotNull(instruction.result)
                            val type = requireNotNull(instruction.resultType)
                            require(
                                types[type]?.let { it.kind == PlanTypeKind.POINTER && it.addressSpace == 0 } == true && result.value >= 0 &&
                                    result !in valueTypes,
                            ) {
                                "invalid global address result"
                            }
                            valueTypes[result] = type
                            definitionBlocks[result] = block.id
                        }

                        PlanOpcode.FUNCTION_ADDRESS -> {
                            val target =
                                instruction.operands.single() as? PlanOperand.Function
                                    ?: throw IllegalArgumentException("function address requires a function reference")
                            require(target.index in plan.functions.indices) { "unknown function address" }
                            val result = requireNotNull(instruction.result)
                            val type = requireNotNull(instruction.resultType)
                            require(
                                types[type]?.let { it.kind == PlanTypeKind.POINTER && it.addressSpace == 0 } == true && result.value >= 0 &&
                                    result !in valueTypes,
                            ) {
                                "invalid function address result"
                            }
                            valueTypes[result] = type
                            definitionBlocks[result] = block.id
                        }

                        PlanOpcode.INDIRECT_CALL -> {
                            val operands = instruction.operands
                            require(operands.size >= 2 && operands.size % 2 == 0) { "invalid indirect call signature" }
                            val callee =
                                operands[0] as? PlanOperand.Value
                                    ?: throw IllegalArgumentException("indirect call requires an SSA pointer")
                            require(
                                types[valueTypes[callee.id]]?.let {
                                    it.kind == PlanTypeKind.POINTER && it.addressSpace == 0
                                } == true,
                            ) { "indirect call requires a pointer" }
                            val returnType =
                                (operands[1] as? PlanOperand.Type)?.id
                                    ?: throw IllegalArgumentException("missing indirect call return type")
                            require(returnType in types) { "unknown indirect call return type" }
                            for ((parameter, argument) in operands.drop(2).chunked(2)) {
                                val type =
                                    (parameter as? PlanOperand.Type)?.id
                                        ?: throw IllegalArgumentException("missing indirect call parameter type")
                                require(
                                    types[type]?.kind?.let { it != PlanTypeKind.VOID } == true,
                                ) { "invalid indirect call parameter type" }
                                require(argument is PlanOperand.Value && valueTypes[argument.id] == type) {
                                    "indirect call argument type mismatch"
                                }
                            }
                            if (types.getValue(returnType).kind == PlanTypeKind.VOID) {
                                require(instruction.result == null && instruction.resultType == null) { "void call cannot define a result" }
                            } else {
                                val result = requireNotNull(instruction.result)
                                require(result.value >= 0 && result !in valueTypes && instruction.resultType == returnType) {
                                    "invalid indirect call result"
                                }
                                valueTypes[result] = returnType
                                definitionBlocks[result] = block.id
                            }
                        }

                        PlanOpcode.CALL -> {
                            val callee =
                                instruction.operands.firstOrNull() as? PlanOperand.Function
                                    ?: throw IllegalArgumentException("call requires function reference")
                            val target =
                                plan.functions.getOrNull(callee.index)
                                    ?: throw IllegalArgumentException("unknown function reference")
                            require(instruction.operands.size == target.parameters.size + 1) { "call argument count mismatch" }
                            require(instruction.noUndefArguments.all { it in target.parameters.indices } &&
                                instruction.noUndefArguments.distinct().size == instruction.noUndefArguments.size) { "invalid noundef arguments" }
                            for ((argument, parameter) in instruction.operands.drop(1).zip(target.parameters)) {
                                require(argument is PlanOperand.Value && valueTypes[argument.id] == parameter.type) {
                                    "call argument type mismatch"
                                }
                            }
                            if (types.getValue(target.returnType).kind == PlanTypeKind.VOID) {
                                require(instruction.result == null && instruction.resultType == null) { "void call cannot define a result" }
                            } else {
                                val result = requireNotNull(instruction.result)
                                require(result.value >= 0 && result !in valueTypes && instruction.resultType == target.returnType) {
                                    "invalid call result"
                                }
                                valueTypes[result] = target.returnType
                                definitionBlocks[result] = block.id
                            }
                        }

                        PlanOpcode.ALLOCA, PlanOpcode.LOAD, PlanOpcode.STORE, PlanOpcode.GEP, PlanOpcode.INBOUNDS_GEP -> {
                            validateMemory(instruction, types, valueTypes)
                            if (instruction.opcode != PlanOpcode.STORE) {
                                val result = requireNotNull(instruction.result)
                                require(result.value >= 0 && result !in valueTypes) { "invalid memory result ID" }
                                valueTypes[result] = requireNotNull(instruction.resultType)
                                definitionBlocks[result] = block.id
                            }
                        }

                        PlanOpcode.BRANCH, PlanOpcode.CONDITIONAL_BRANCH -> {
                            require(instruction.result == null && instruction.resultType == null) { "branch cannot define a result" }
                            val targets =
                                if (instruction.opcode == PlanOpcode.BRANCH) {
                                    instruction.operands
                                } else {
                                    val condition =
                                        instruction.operands.first() as? PlanOperand.Value
                                            ?: throw IllegalArgumentException("conditional branch requires a value")
                                    val conditionType = types.getValue(valueTypes.getValue(condition.id))
                                    require(conditionType.kind == PlanTypeKind.INTEGER && conditionType.bitWidth == 1) {
                                        "conditional branch requires i1 condition"
                                    }
                                    instruction.operands.drop(1)
                                }
                            require(targets.all { it is PlanOperand.Block && it.id in validBlockIds && it.id != entry }) {
                                "branch operands must reference non-entry blocks"
                            }
                        }

                        PlanOpcode.UNREACHABLE -> require(instruction.result == null && instruction.resultType == null)

                        PlanOpcode.RETURN_VOID -> {
                            require(instruction.result == null && instruction.resultType == null) {
                                "return void cannot define a result"
                            }
                            require(types.getValue(function.returnType).kind == PlanTypeKind.VOID) {
                                "void return in non-void function ${function.name}"
                            }
                        }

                        PlanOpcode.RETURN -> {
                            require(instruction.result == null && instruction.resultType == null) {
                                "return cannot define a result"
                            }
                            val operand =
                                instruction.operands.single() as? PlanOperand.Value
                                    ?: error("return operand must reference a value")
                            require(valueTypes[operand.id] == function.returnType) {
                                "return value type mismatch in ${function.name}"
                            }
                        }

                        else -> {
                            val result =
                                requireNotNull(instruction.result) {
                                    "${instruction.opcode} must define a result"
                                }
                            val resultType =
                                requireNotNull(instruction.resultType) {
                                    "${instruction.opcode} must specify a result type"
                                }
                            require(resultType in types) {
                                "instruction references unknown result type ${resultType.value}"
                            }
                            require(result.value >= 0) { "negative result ID" }
                            require(result !in valueTypes) {
                                "duplicate value ID ${result.value}"
                            }
                            for (operand in instruction.operands.filterIsInstance<PlanOperand.Value>()) {
                                require(operand.id in valueTypes) {
                                    "instruction $index references undefined value ${operand.id.value}"
                                }
                            }
                            if (instruction.opcode == PlanOpcode.BYTE_COMPARE_32 || instruction.opcode == PlanOpcode.BYTE_INDEX_32) {
                                val (left, right) = instruction.operands.map {
                                    require(it is PlanOperand.Value)
                                    types.getValue(valueTypes.getValue(it.id))
                                }
                                require(left.kind == PlanTypeKind.POINTER && left.addressSpace == 0)
                                require(if (instruction.opcode == PlanOpcode.BYTE_COMPARE_32) right == left
                                    else right.kind == PlanTypeKind.INTEGER && right.bitWidth == 8)
                                require(types.getValue(resultType).let { it.kind == PlanTypeKind.INTEGER && it.bitWidth == 64 })
                            } else if (instruction.opcode == PlanOpcode.CONSTANT) {
                                val constant =
                                    instruction.operands.single() as? PlanOperand.Constant
                                        ?: throw IllegalArgumentException("missing constant reference")
                                require(plan.constants.getOrNull(constant.index)?.type == resultType) { "constant result type mismatch" }
                            } else if (instruction.opcode == PlanOpcode.ZERO_AGGREGATE) {
                                require(types.getValue(resultType).kind in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT)) {
                                    "zero aggregate requires an aggregate type"
                                }
                            } else if (instruction.opcode == PlanOpcode.NULL_POINTER) {
                                require(types.getValue(resultType).kind == PlanTypeKind.POINTER) { "null requires pointer type" }
                            } else if (instruction.opcode == PlanOpcode.INTEGER_CONSTANT) {
                                require(types.getValue(resultType).kind == PlanTypeKind.INTEGER) {
                                    "integer constant requires integer result type"
                                }
                                require(instruction.operands.single() is PlanOperand.SignedInteger) {
                                    "integer constant requires signed integer literal"
                                }
                            } else if (instruction.opcode == PlanOpcode.FLOAT_CONSTANT) {
                                val kind = types.getValue(resultType).kind
                                val bits = instruction.operands.single() as? PlanOperand.SignedInteger
                                require(kind == PlanTypeKind.FLOAT || kind == PlanTypeKind.DOUBLE) { "float constant requires FP type" }
                                require(bits != null && (kind != PlanTypeKind.FLOAT || bits.value in 0..0xffffffffL)) {
                                    "invalid floating constant bit pattern"
                                }
                            } else {
                                require(instruction.operands.all { it is PlanOperand.Value }) {
                                    "arithmetic operands must reference values"
                                }
                                val operands = instruction.operands.filterIsInstance<PlanOperand.Value>()
                                val operandType = valueTypes.getValue(operands.first().id)
                                val source = types.getValue(operandType)
                                val target = types.getValue(resultType)
                                if (instruction.opcode in PlanOpcode.FNEG..PlanOpcode.FCMP_OGE) {
                                    require(source.kind == PlanTypeKind.FLOAT || source.kind == PlanTypeKind.DOUBLE) {
                                        "floating operation requires FP operands"
                                    }
                                    require(operands.all { valueTypes[it.id] == operandType }) { "floating operand type mismatch" }
                                    if (instruction.opcode.isFloatComparison) {
                                        require(target.kind == PlanTypeKind.INTEGER && target.bitWidth == 1) {
                                            "floating comparison requires i1 result"
                                        }
                                    } else {
                                        require(resultType == operandType) { "floating result type mismatch" }
                                    }
                                } else if (instruction.opcode == PlanOpcode.IDENTITY &&
                                    source.kind in setOf(PlanTypeKind.FLOAT, PlanTypeKind.DOUBLE, PlanTypeKind.POINTER)
                                ) {
                                    require(resultType == operandType) { "identity type mismatch" }
                                } else if (instruction.opcode == PlanOpcode.ADDRSPACECAST) {
                                    require(
                                        source.kind == PlanTypeKind.POINTER && target.kind == PlanTypeKind.POINTER &&
                                            source.addressSpace != target.addressSpace,
                                    ) { "addrspacecast requires pointers in different address spaces" }
                                } else if (instruction.opcode == PlanOpcode.PTRTOINT || instruction.opcode == PlanOpcode.INTTOPTR) {
                                    require(
                                        if (instruction.opcode == PlanOpcode.PTRTOINT) {
                                            source.kind == PlanTypeKind.POINTER && target.kind == PlanTypeKind.INTEGER
                                        } else {
                                            source.kind == PlanTypeKind.INTEGER && target.kind == PlanTypeKind.POINTER
                                        },
                                    ) { "invalid pointer cast types" }
                                } else if (instruction.opcode == PlanOpcode.BITCAST) {
                                    require(
                                        (
                                            source.kind == PlanTypeKind.POINTER && target.kind == PlanTypeKind.POINTER &&
                                                source.addressSpace == target.addressSpace
                                        ) ||
                                            (scalarWidth(source) > 0 && scalarWidth(source) == scalarWidth(target)),
                                    ) {
                                        "bitcast requires scalar types of equal bit width"
                                    }
                                } else if (instruction.opcode in PlanOpcode.FPTRUNC..PlanOpcode.FPTOUI ||
                                    instruction.opcode in setOf(PlanOpcode.FPTOSI_SAT, PlanOpcode.FPTOUI_SAT)
                                ) {
                                    val sourceFloat = source.kind == PlanTypeKind.FLOAT || source.kind == PlanTypeKind.DOUBLE
                                    val targetFloat = target.kind == PlanTypeKind.FLOAT || target.kind == PlanTypeKind.DOUBLE
                                    require(
                                        when (instruction.opcode) {
                                            PlanOpcode.FPTRUNC -> source.kind == PlanTypeKind.DOUBLE && target.kind == PlanTypeKind.FLOAT
                                            PlanOpcode.FPEXT -> source.kind == PlanTypeKind.FLOAT && target.kind == PlanTypeKind.DOUBLE
                                            PlanOpcode.SITOFP, PlanOpcode.UITOFP -> source.kind == PlanTypeKind.INTEGER && targetFloat
                                            PlanOpcode.FPTOSI, PlanOpcode.FPTOUI, PlanOpcode.FPTOSI_SAT, PlanOpcode.FPTOUI_SAT ->
                                                sourceFloat && target.kind == PlanTypeKind.INTEGER
                                            else -> false
                                        },
                                    ) { "invalid floating cast types" }
                                } else if (instruction.opcode in PlanOpcode.TRUNC..PlanOpcode.SEXT) {
                                    require(source.kind == PlanTypeKind.INTEGER && target.kind == PlanTypeKind.INTEGER) {
                                        "integer cast requires integer types"
                                    }
                                    require(
                                        when (instruction.opcode) {
                                            PlanOpcode.TRUNC -> source.bitWidth > target.bitWidth
                                            PlanOpcode.ZEXT, PlanOpcode.SEXT -> source.bitWidth < target.bitWidth
                                            else -> false
                                        },
                                    ) { "invalid integer cast widths" }
                                } else if (instruction.opcode == PlanOpcode.SELECT) {
                                    require(source.kind == PlanTypeKind.INTEGER && source.bitWidth == 1) { "select condition must be i1" }
                                    require(
                                        target.kind != PlanTypeKind.VOID &&
                                            operands.drop(1).all { valueTypes[it.id] == resultType },
                                    ) {
                                        "select values must match result type"
                                    }
                                } else {
                                    if (instruction.opcode == PlanOpcode.LOGICAL_NOT) {
                                        require(source.kind == PlanTypeKind.INTEGER && source.bitWidth == 1) {
                                            "logical not requires i1"
                                        }
                                    }
                                    require(operands.all { valueTypes[it.id] == operandType }) {
                                        "integer operand type mismatch"
                                    }
                                    val operandRecord = types.getValue(operandType)
                                    if (instruction.opcode.isIntegerComparison) {
                                        val comparisonType = types.getValue(resultType)
                                        require(comparisonType.kind == PlanTypeKind.INTEGER && comparisonType.bitWidth == 1) {
                                            "integer comparison requires i1 result"
                                        }
                                        val pointerEquality = instruction.opcode in setOf(PlanOpcode.ICMP_EQ, PlanOpcode.ICMP_NE) &&
                                            operandRecord.kind == PlanTypeKind.POINTER
                                        require(operandRecord.kind == PlanTypeKind.INTEGER || pointerEquality) {
                                            "integer comparison requires integer operands, except pointer equality"
                                        }
                                    } else {
                                        require(operandRecord.kind == PlanTypeKind.INTEGER) {
                                            "integer operation requires integer operands"
                                        }
                                        require(resultType == operandType) {
                                            "integer operation result type mismatch"
                                        }
                                    }
                                }
                            }
                            valueTypes[result] = resultType
                            definitionBlocks[result] = block.id
                        }
                    }
                }

                require(block.instructions.dropLast(1).none { it.opcode.isTerminator }) {
                    "block ${block.name} contains instructions after a terminator"
                }
            }
            for ((block, phi) in pendingPhis) {
                require(block !in parallelTargets) { "PHI with parallel predecessor edges is not supported" }
                val incoming = phi.operands.chunked(2)
                val targets =
                    incoming.map { pair ->
                        (pair[1] as? PlanOperand.Block)?.id ?: throw IllegalArgumentException("PHI requires predecessor blocks")
                    }
                require(targets.size == targets.toSet().size && targets.toSet() == predecessors.getValue(block)) {
                    "PHI incoming blocks must match CFG predecessors"
                }
                for ((index, pair) in incoming.withIndex()) {
                    val predecessor = targets[index]
                    when (val value = pair[0]) {
                        is PlanOperand.Constant -> {
                            require(plan.constants.getOrNull(value.index)?.type == phi.resultType) { "PHI constant type mismatch" }
                        }

                        is PlanOperand.SignedInteger -> {
                            val type = types.getValue(requireNotNull(phi.resultType))
                            require(type.kind != PlanTypeKind.FLOAT || value.value in 0..0xffffffffL) {
                                "invalid Float32 PHI bits"
                            }
                            require(type.kind != PlanTypeKind.POINTER || value.value == 0L) {
                                "only null pointer literals are supported in PHI"
                            }
                            require(type.kind !in setOf(PlanTypeKind.ARRAY, PlanTypeKind.STRUCT) || value.value == 0L) {
                                "only zero aggregate literals are supported in PHI"
                            }
                        }

                        is PlanOperand.Value -> {
                            require(valueTypes[value.id] == phi.resultType) { "PHI incoming value type mismatch" }
                            val definingBlock = definitionBlocks[value.id]
                            require(definingBlock == null || dominators.dominates(definingBlock, predecessor)) {
                                "PHI incoming value does not dominate predecessor"
                            }
                        }

                        else -> {
                            throw IllegalArgumentException("invalid PHI incoming value")
                        }
                    }
                }
            }
        }
    }

    private fun validateMemory(
        instruction: PlanInstruction,
        types: Map<PlanTypeId, PlanType>,
        values: Map<PlanValueId, PlanTypeId>,
    ) {
        fun operandType(index: Int): PlanType {
            val operand =
                instruction.operands[index] as? PlanOperand.Value
                    ?: throw IllegalArgumentException("memory operand must be an SSA value")
            return types.getValue(values.getValue(operand.id))
        }

        fun operandKind(index: Int): PlanTypeKind = operandType(index).kind

        fun elementType(index: Int) {
            val operand =
                instruction.operands[index] as? PlanOperand.Type
                    ?: throw IllegalArgumentException("memory operation requires an explicit element type")
            require(types[operand.id]?.kind?.let { it != PlanTypeKind.VOID } == true) { "invalid memory element type" }
        }

        fun alignment(index: Int) {
            val value =
                (instruction.operands[index] as? PlanOperand.SignedInteger)?.value
                    ?: throw IllegalArgumentException("alignment must be an integer")
            require(value == 0L || (value in 1..(1L shl 32) && value and (value - 1) == 0L)) {
                "alignment must be zero (default) or a supported power of two"
            }
        }

        val result = instruction.resultType?.let(types::get)
        when (instruction.opcode) {
            PlanOpcode.ALLOCA -> {
                elementType(0)
                require(operandKind(1) == PlanTypeKind.INTEGER && result?.kind == PlanTypeKind.POINTER && result.addressSpace == 0) {
                    "invalid alloca types"
                }
                alignment(2)
            }

            PlanOpcode.LOAD -> {
                require(
                    operandKind(0) == PlanTypeKind.POINTER && result != null && result.kind != PlanTypeKind.VOID,
                ) { "invalid load types" }
                alignment(1)
            }

            PlanOpcode.STORE -> {
                require(instruction.result == null && instruction.resultType == null) { "store cannot define a result" }
                require(operandKind(0) == PlanTypeKind.POINTER && operandKind(1) != PlanTypeKind.VOID) { "invalid store types" }
                alignment(2)
            }

            PlanOpcode.GEP, PlanOpcode.INBOUNDS_GEP -> {
                require(instruction.operands.size >= 3) { "GEP requires at least one index" }
                elementType(0)
                require(
                    operandKind(1) == PlanTypeKind.POINTER && operandKind(2) == PlanTypeKind.INTEGER &&
                        result?.kind == PlanTypeKind.POINTER && result.addressSpace == operandType(1).addressSpace,
                ) { "invalid GEP types or address space" }
                var current = types.getValue((instruction.operands[0] as PlanOperand.Type).id)
                for ((index, operand) in instruction.operands.withIndex().drop(3)) {
                    current =
                        when (current.kind) {
                            PlanTypeKind.STRUCT -> {
                                val field =
                                    (operand as? PlanOperand.SignedInteger)?.value
                                        ?: throw IllegalArgumentException("GEP struct index must be constant")
                                indexedAggregateType(current, field, types)
                            }

                            PlanTypeKind.ARRAY -> {
                                require(operandKind(index) == PlanTypeKind.INTEGER) { "GEP array index must be integer" }
                                types.getValue(current.elements.single())
                            }

                            else -> {
                                throw IllegalArgumentException("GEP index traverses nonaggregate")
                            }
                        }
                }
            }

            else -> {
                error("not a memory instruction")
            }
        }
    }

    private fun indexedAggregateType(
        type: PlanType,
        index: Long,
        types: Map<PlanTypeId, PlanType>,
    ): PlanType {
        require(index >= 0 && index <= Int.MAX_VALUE) { "invalid aggregate index" }
        val element =
            when (type.kind) {
                PlanTypeKind.STRUCT -> type.elements.getOrNull(index.toInt())
                PlanTypeKind.ARRAY -> type.elements.single().takeIf { index < type.arrayLength }
                else -> null
            } ?: throw IllegalArgumentException("aggregate index out of bounds or nonaggregate")
        return types.getValue(element)
    }

    private fun scalarWidth(type: PlanType): Int =
        when (type.kind) {
            PlanTypeKind.INTEGER -> type.bitWidth
            PlanTypeKind.FLOAT -> 32
            PlanTypeKind.DOUBLE -> 64
            else -> 0
        }

    private class Dominators(
        private val intervals: Map<PlanBlockId, Pair<Int, Int>>,
    ) {
        fun dominates(
            definition: PlanBlockId,
            use: PlanBlockId,
        ): Boolean {
            val (definitionStart, definitionEnd) = intervals.getValue(definition)
            val (useStart, useEnd) = intervals.getValue(use)
            return definitionStart <= useStart && useEnd <= definitionEnd
        }
    }

    /** Compute immediate dominators in reverse postorder, then number the dominator tree for constant-time queries. */
    private fun calculateDominators(
        blocks: List<PlanBlockId>,
        predecessors: Map<PlanBlockId, Set<PlanBlockId>>,
    ): Dominators {
        val entry = blocks.first()
        val successors = blocks.associateWith { mutableListOf<PlanBlockId>() }
        for ((block, incoming) in predecessors) {
            for (predecessor in incoming) successors.getValue(predecessor).add(block)
        }

        val visited = mutableSetOf<PlanBlockId>()
        val postorder = mutableListOf<PlanBlockId>()
        val stack = ArrayDeque<Pair<PlanBlockId, Boolean>>()
        stack.add(entry to false)
        while (stack.isNotEmpty()) {
            val (block, finished) = stack.removeLast()
            if (finished) {
                postorder += block
            } else if (visited.add(block)) {
                stack.add(block to true)
                for (successor in successors.getValue(block).asReversed()) {
                    if (successor !in visited) stack.add(successor to false)
                }
            }
        }
        require(visited.size == blocks.size) { "unreachable blocks are not supported by the structured plan" }

        val order = postorder.asReversed()
        val indices = order.mapIndexed { index, block -> block to index }.toMap()
        val incomingIndices = order.map { block -> predecessors.getValue(block).map { indices.getValue(it) } }
        val idom = IntArray(order.size) { -1 }
        idom[0] = 0

        fun intersect(
            first: Int,
            second: Int,
        ): Int {
            var left = first
            var right = second
            while (left != right) {
                while (left > right) left = idom[left]
                while (right > left) right = idom[right]
            }
            return left
        }

        var changed: Boolean
        do {
            changed = false
            for (index in 1 until order.size) {
                var next = -1
                for (predecessor in incomingIndices[index]) {
                    if (idom[predecessor] == -1) continue
                    next = if (next == -1) predecessor else intersect(next, predecessor)
                }
                if (next != -1 && next != idom[index]) {
                    idom[index] = next
                    changed = true
                }
            }
        } while (changed)

        val children = List(order.size) { mutableListOf<Int>() }
        for (index in 1 until order.size) children[idom[index]].add(index)
        val starts = IntArray(order.size)
        val intervals = mutableMapOf<PlanBlockId, Pair<Int, Int>>()
        val tree = ArrayDeque<Pair<Int, Boolean>>()
        tree.add(0 to false)
        var clock = 0
        while (tree.isNotEmpty()) {
            val (index, finished) = tree.removeLast()
            if (finished) {
                intervals[order[index]] = starts[index] to clock++
            } else {
                starts[index] = clock++
                tree.add(index to true)
                for (child in children[index].asReversed()) tree.add(child to false)
            }
        }
        return Dominators(intervals)
    }
}
