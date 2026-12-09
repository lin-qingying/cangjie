package org.cangnova.cangjie.chir.core.printer

import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirUnwindTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.model.effectiveMemberDeclarations
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirBinaryExpression
import org.cangnova.cangjie.chir.core.expression.ChirCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirConstantExpression
import org.cangnova.cangjie.chir.core.expression.ChirExpression
import org.cangnova.cangjie.chir.core.expression.ChirGlobalInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectAllocateExpression
import org.cangnova.cangjie.chir.core.expression.ChirObjectConstructExpression
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirFieldExpression
import org.cangnova.cangjie.chir.core.expression.ChirMemoryExpression
import org.cangnova.cangjie.chir.core.expression.ChirOtherExpression
import org.cangnova.cangjie.chir.core.expression.ChirTupleExpression
import org.cangnova.cangjie.chir.core.expression.ChirUnaryExpression
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.value.ChirBlockGroupValue
import org.cangnova.cangjie.chir.core.value.ChirBlockValue
import org.cangnova.cangjie.chir.core.value.ChirConstantValue
import org.cangnova.cangjie.chir.core.value.ChirFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirGlobalValue
import org.cangnova.cangjie.chir.core.value.ChirImportedFunctionValue
import org.cangnova.cangjie.chir.core.value.ChirImportedVariableValue
import org.cangnova.cangjie.chir.core.value.ChirLocalValue
import org.cangnova.cangjie.chir.core.value.ChirParameterValue
import org.cangnova.cangjie.chir.core.value.ChirValue

/**
 * CHIR 包稳定文本打印器。
 */
object ChirPrinter {
    /**
     * 打印完整 CHIR 包。
     */
    fun print(chirPackage: ChirPackage): String {
        return buildString {
            appendLine(
                "package ${chirPackage.name} id=${chirPackage.semanticId} access=${chirPackage.accessLevel} " +
                    "packageInit=${chirPackage.packageInitFunctionId ?: "_"} literalInit=${chirPackage.packageLiteralInitFunctionId ?: "_"}",
            )
            appendLine(
                "  members globals(vars=${chirPackage.members.globalVariables.size}, funcs=${chirPackage.members.globalFunctions.size}) " +
                    "imports(vars=${chirPackage.members.importedVariables.size}, funcs=${chirPackage.members.importedFunctions.size}) " +
                    "types(local=${chirPackage.typeDefinitions.size}, imported=${chirPackage.importedTypeDefinitions.size})",
            )
            chirPackage.members.globalVariables.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  global") }
            chirPackage.members.globalFunctions.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  global") }
            chirPackage.members.importedVariables.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  imported") }
            chirPackage.members.importedFunctions.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  imported") }
            chirPackage.typeDefinitions.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  type") }
            chirPackage.importedTypeDefinitions.sortedBy { it.semanticId.value }.forEach { appendDeclaration(it, "  imported-type") }
            chirPackage.modules
                .sortedBy { it.semanticId.value }
                .forEach { module ->
                    appendLine("  module ${module.name} id=${module.semanticId}")
                    module.declarations
                        .sortedBy { it.semanticId.value }
                        .forEach { declaration ->
                            appendDeclaration(declaration)
                        }
                }
        }.trimEnd()
    }

    /**
     * 追加单个声明的文本表示。
     */
    private fun StringBuilder.appendDeclaration(declaration: ChirDeclaration, prefix: String = "    ") {
        val function = declaration as? ChirFunctionDeclaration
        if (function == null) {
            appendLine("$prefix declaration ${declaration.name} id=${declaration.semanticId} kind=${declaration::class.simpleName}")
            if (declaration is ChirVariableDeclaration && declaration.staticOwnerId != null) {
                appendLine("$prefix  staticOwner=${declaration.staticOwnerId}")
            }
            if (declaration is ChirClassDeclaration) {
                appendLine("$prefix  directSuperclass=${declaration.directSuperclassId ?: "_"}")
            }
            if (declaration is ChirCustomTypeDeclaration) {
                declaration.effectiveMemberDeclarations().forEach { appendDeclaration(it, "$prefix  ") }
            }
            return
        }

        appendLine(
            "$prefix function ${function.name} id=${function.semanticId} return=${function.returnType.renderName} entry=${function.entryBlockId} constructedType=${function.constructedTypeId ?: "_"}",
        )
        function.parameters.forEachIndexed { index, parameter ->
            appendLine(
                "${prefix}  param[$index] ${parameter.name} id=${parameter.semanticId} type=${parameter.type.renderName} mutable=${parameter.mutable}",
            )
        }
        function.blocks
            .sortedBy { it.semanticId.value }
            .forEachIndexed { index, block ->
                appendLine("${prefix}  block[$index] ${block.name} id=${block.semanticId}")
                block.expressions.forEachIndexed { exprIndex, expression ->
                    appendLine("${prefix}    expr[$exprIndex] ${printExpression(expression)}")
                }
                appendLine("${prefix}    term ${block.terminator?.let(::printTerminator) ?: "<unterminated>"}")
            }
    }

    /**
     * 打印表达式节点。
     */
    private fun printExpression(expression: ChirExpression): String {
        return when (expression) {
            is ChirUnaryExpression -> "unary id=${expression.semanticId} op=${expression.operator} operand=${printValue(expression.operand)} type=${expression.resultType.renderName}"
            is ChirBinaryExpression -> "binary id=${expression.semanticId} op=${expression.operator} left=${printValue(expression.left)} right=${printValue(expression.right)} type=${expression.resultType.renderName}"
            is ChirGlobalInitializeExpression -> "global-init id=${expression.semanticId} target=${expression.target} value=${printValue(expression.value)}"
            is ChirInstanceInitializeExpression -> "instance-init id=${expression.semanticId} target=${expression.target} value=${printValue(expression.value)}"
            is ChirThisConstructorCallExpression -> "constructor-this id=${expression.semanticId} target=${expression.constructor} args=[${expression.arguments.joinToString { printValue(it) }}]"
            is ChirObjectAllocateExpression -> "object-allocate id=${expression.semanticId} owner=${expression.allocatedTypeId} type=${expression.instanceType.renderName}"
            is ChirObjectConstructExpression -> "object-construct id=${expression.semanticId} allocation=${expression.allocation} target=${expression.constructor} args=[${expression.arguments.joinToString { printValue(it) }}] type=${expression.resultType.renderName}"
            is ChirSuperConstructorCallExpression -> "constructor-super id=${expression.semanticId} target=${expression.constructor} args=[${expression.arguments.joinToString { printValue(it) }}]"
            is ChirMemoryExpression -> "memory id=${expression.semanticId} op=${expression.operation} address=${printValue(expression.address)} value=${expression.value?.let(::printValue) ?: "_"} members=${expression.memberNames} type=${expression.resultType?.renderName ?: "_"}"
            is ChirCallExpression -> "call id=${expression.semanticId} callee=${printValue(expression.callee)} dispatchReceiver=${expression.dispatchReceiver?.let(::printValue) ?: "_"} args=[${expression.arguments.joinToString { printValue(it) }}] super=${expression.isSuperCall} typeArgs=[${expression.instantiatedTypeArguments.joinToString { it.renderName }}] thisType=${expression.thisType?.renderName ?: "_"} type=${expression.resultType.renderName}"
            is ChirTupleExpression -> "tuple id=${expression.semanticId} elements=[${expression.elements.joinToString { printValue(it) }}] type=${expression.resultType.renderName}"
            is ChirFieldExpression -> "field id=${expression.semanticId} base=${printValue(expression.base)} path=${expression.path} type=${expression.resultType.renderName}"
            is ChirConstantExpression -> "constant id=${expression.semanticId} value=${printValue(expression.value)} result=${printValue(expression.resultLocalValue)} type=${expression.resultType.renderName}"
            is ChirOtherExpression -> "other id=${expression.semanticId} op=${expression.operation} operands=[${expression.operands.joinToString { printValue(it) }}] type=${expression.resultType?.renderName ?: "_"} debug=${expression.debugMetadata}"
            else -> "unknown id=${expression.semanticId}"
        }
    }

    /**
     * 打印终结指令节点。
     */
    private fun printTerminator(terminator: ChirTerminator): String {
        return when (terminator) {
            is ChirReturnTerminator -> "return id=${terminator.semanticId} value=${terminator.returnValue?.let(::printValue) ?: "_"}"
            is ChirBranchTerminator -> "branch id=${terminator.semanticId} target=${terminator.targetBlockId}"
            is ChirConditionalBranchTerminator -> "cond id=${terminator.semanticId} cond=${printValue(terminator.condition)} true=${terminator.trueTargetBlockId} false=${terminator.falseTargetBlockId}"
            is ChirThrowTerminator -> "throw id=${terminator.semanticId} exception=${printValue(terminator.exceptionValue)} unwind=${terminator.unwindTargetBlockId ?: "_"}"
            is ChirUnwindTerminator -> "unwind id=${terminator.semanticId} target=${terminator.targetBlockId}"
            else -> "unknown id=${terminator.semanticId}"
        }
    }

    /**
     * 打印值节点。
     */
    private fun printValue(value: ChirValue): String {
        return when (value) {
            is ChirConstantValue -> "const(id=${value.semanticId},type=${value.type.renderName},literal=${value.displayName})"
            is ChirLocalValue -> "local(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            is ChirParameterValue -> "param(id=${value.semanticId},type=${value.type.renderName},name=${value.name},owner=${value.ownerFunctionId})"
            is ChirGlobalValue -> "global(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            is ChirImportedFunctionValue -> "imported-func(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            is ChirImportedVariableValue -> "imported-var(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            is ChirFunctionValue -> "func(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            is ChirBlockValue -> "block(id=${value.semanticId},type=${value.type.renderName},name=${value.name},owner=${value.ownerFunctionId})"
            is ChirBlockGroupValue -> "block-group(id=${value.semanticId},type=${value.type.renderName},name=${value.name})"
            else -> "value(id=${value.semanticId},kind=${value.kind},type=${value.type.renderName},name=${value.displayName ?: "_"})"
        }
    }
}
