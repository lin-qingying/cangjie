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
        require(types.size == plan.types.size) {
            "duplicate type ID"
        }
        for (type in plan.types) {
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

        val functionNames = plan.functions.map { it.name }
        require(functionNames.all(String::isNotBlank)) {
            "function name must not be blank"
        }
        require(functionNames.distinct().size == functionNames.size) {
            "duplicate function name"
        }

        for (function in plan.functions) {
            require(function.returnType in types) {
                "function ${function.name} references unknown return type ${function.returnType.value}"
            }
            val valueTypes = linkedMapOf<PlanValueId, PlanTypeId>()
            for (parameter in function.parameters) {
                require(parameter.name.isNotBlank()) {
                    "parameter name must not be blank"
                }
                require(parameter.type in types) {
                    "parameter ${parameter.name} references unknown type ${parameter.type.value}"
                }
                require(valueTypes.put(parameter.value, parameter.type) == null) {
                    "duplicate value ID ${parameter.value.value}"
                }
            }

            val blockIds = function.blocks.map { it.id }
            require(blockIds.distinct().size == blockIds.size) {
                "function ${function.name} has duplicate block IDs"
            }
            require(function.blocks.isNotEmpty()) {
                "function ${function.name} has no basic blocks"
            }
            for (block in function.blocks) {
                require(block.name.isNotBlank()) {
                    "function ${function.name} has a blank block name"
                }
                require(block.instructions.isNotEmpty()) {
                    "function ${function.name} block ${block.name} has no instructions"
                }
                for ((index, instruction) in block.instructions.withIndex()) {
                    val expectedOperands =
                        when (instruction.opcode) {
                            PlanOpcode.INTEGER_CONSTANT -> 1

                            PlanOpcode.ADD, PlanOpcode.SUBTRACT, PlanOpcode.MULTIPLY,
                            PlanOpcode.AND, PlanOpcode.OR, PlanOpcode.XOR,
                            PlanOpcode.SHL, PlanOpcode.ASHR, PlanOpcode.LSHR,
                            PlanOpcode.ICMP_EQ, PlanOpcode.ICMP_NE, PlanOpcode.ICMP_SLT, PlanOpcode.ICMP_SLE,
                            PlanOpcode.ICMP_SGT, PlanOpcode.ICMP_SGE, PlanOpcode.ICMP_ULT, PlanOpcode.ICMP_ULE,
                            PlanOpcode.ICMP_UGT, PlanOpcode.ICMP_UGE,
                            -> 2

                            PlanOpcode.RETURN -> 1

                            PlanOpcode.RETURN_VOID -> 0
                        }
                    require(instruction.operands.size == expectedOperands) {
                        "${instruction.opcode} in ${function.name}/${block.name} expects " +
                            "$expectedOperands operands, got ${instruction.operands.size}"
                    }

                    when (instruction.opcode) {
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
                            require(result !in valueTypes) {
                                "duplicate value ID ${result.value}"
                            }
                            for (operand in instruction.operands.filterIsInstance<PlanOperand.Value>()) {
                                require(operand.id in valueTypes) {
                                    "instruction $index references undefined value ${operand.id.value}"
                                }
                            }
                            if (instruction.opcode == PlanOpcode.INTEGER_CONSTANT) {
                                require(types.getValue(resultType).kind == PlanTypeKind.INTEGER) {
                                    "integer constant requires integer result type"
                                }
                                require(instruction.operands.single() is PlanOperand.SignedInteger) {
                                    "integer constant requires signed integer literal"
                                }
                            } else {
                                require(instruction.operands.all { it is PlanOperand.Value }) {
                                    "arithmetic operands must reference values"
                                }
                                val operands = instruction.operands.filterIsInstance<PlanOperand.Value>()
                                val operandType = valueTypes.getValue(operands.first().id)
                                require(operands.all { valueTypes[it.id] == operandType }) {
                                    "integer operand type mismatch"
                                }
                                require(types.getValue(operandType).kind == PlanTypeKind.INTEGER) {
                                    "integer operation requires integer operands"
                                }
                                if (instruction.opcode.isIntegerComparison) {
                                    val comparisonType = types.getValue(resultType)
                                    require(comparisonType.kind == PlanTypeKind.INTEGER && comparisonType.bitWidth == 1) {
                                        "integer comparison requires i1 result"
                                    }
                                } else {
                                    require(resultType == operandType) {
                                        "integer operation result type mismatch"
                                    }
                                }
                            }
                            valueTypes[result] = resultType
                        }
                    }
                }

                val terminator = block.instructions.last().opcode
                require(terminator == PlanOpcode.RETURN || terminator == PlanOpcode.RETURN_VOID) {
                    "block ${block.name} must end with a return terminator"
                }
                require(
                    block.instructions.dropLast(1).none {
                        it.opcode == PlanOpcode.RETURN || it.opcode == PlanOpcode.RETURN_VOID
                    },
                ) {
                    "block ${block.name} contains instructions after a return terminator"
                }
            }
        }
    }
}
