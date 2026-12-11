package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.controlflow.*
import org.cangnova.cangjie.chir.core.declaration.*
import org.cangnova.cangjie.chir.core.expression.*
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.model.effectiveMemberDeclarations
import org.cangnova.cangjie.chir.core.type.*
import org.cangnova.cangjie.chir.core.value.ChirValue

/** Construction handles are function-local, linear resources, not ordinary SSA values. */
internal object ChirObjectConstructionValidator {
    fun validate(pkg: ChirPackage): List<ChirValidationIssue> {
        val issues = mutableListOf<ChirValidationIssue>()
        val declarations = pkg.allDeclarations
        val types = declarations.filterIsInstance<ChirCustomTypeDeclaration>().associateBy { it.semanticId }
        val functions = declarations.filterIsInstance<ChirFunctionDeclaration>().associateBy { it.semanticId }
        val importedOwners = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)
        val handles = functions.values.flatMap { it.blocks }.flatMap { it.expressions }
            .filterIsInstance<ChirObjectAllocateExpression>().mapTo(hashSetOf()) { it.semanticId }

        fun error(id: ChirSemanticId, message: String) {
            issues += ChirValidationIssue("INVALID_OBJECT_CONSTRUCTION", ChirValidationSeverity.ERROR, message, id)
        }
        for (fn in functions.values) {
            val expressions = fn.blocks.flatMap { it.expressions }
            val allocations = expressions.filterIsInstance<ChirObjectAllocateExpression>()
            val byId = allocations.associateBy { it.semanticId }
            val constructions = expressions.filterIsInstance<ChirObjectConstructExpression>()
            for (allocation in allocations) {
                val owner = types[allocation.allocatedTypeId]
                val type = (allocation.instanceType as? ChirResolvedTypeRef)?.type
                val nominal = if (type is ChirRefType) (type.referencedType as? ChirResolvedTypeRef)?.type else type
                if (!((owner is ChirClassDeclaration && nominal is ChirClassType && owner.typeDeclarationId == nominal.declarationId) ||
                        (owner is ChirStructDeclaration && type is ChirStructType && owner.typeDeclarationId == type.declarationId))) {
                    error(allocation.semanticId, "allocation requires class or struct storage of the corresponding kind")
                }
            }
            for (construct in constructions) {
                val allocation = byId[construct.allocation]
                val target = functions[construct.constructor]
                val owner = allocation?.allocatedTypeId?.let(types::get)
                if (allocation == null || target == null || owner == null ||
                    target.constructedTypeId != allocation.allocatedTypeId ||
                    target !in owner.effectiveMemberDeclarations() ||
                    target.returnType != unit || (target.blocks.isEmpty() && !(target.isImported && !target.hasBody &&
                        target.entryBlockId == null && target.constructedTypeId in importedOwners)) ||
                    construct.resultType != allocation.instanceType ||
                    target.parameters.map { it.type } != construct.arguments.map { it.type }
                ) {
                    error(construct.semanticId, "construction requires a local allocation and matching constructor, arguments and result")
                }
            }
            for (block in fn.blocks) {
                for (expression in block.expressions) {
                    if (operands(expression).any { it.semanticId in handles }) {
                        error(expression.semanticId, "raw construction handle cannot be used as an ordinary value")
                    }
                }
                block.terminator?.let { terminator ->
                    if (operands(terminator).any { it.semanticId in handles }) {
                        error(terminator.semanticId, "raw construction handle cannot escape through a terminator")
                    }
                }
            }
            allocations.forEach { allocation ->
                val consumers = constructions.filter { it.allocation == allocation.semanticId }.mapTo(hashSetOf()) { it.semanticId }
                checkFlow(fn, allocation.semanticId, consumers, ::error)
            }
        }
        return issues
    }

    private fun operands(node: Any): List<ChirValue> = when (node) {
        is ChirUnaryExpression -> listOf(node.operand)
        is ChirBinaryExpression -> listOf(node.left, node.right)
        is ChirCallExpression -> listOf(node.callee) + node.arguments
        is ChirConstructorDelegationExpression -> node.arguments
        is ChirObjectConstructExpression -> node.arguments
        is ChirGlobalInitializeExpression -> listOf(node.value)
        is ChirInstanceInitializeExpression -> listOf(node.value)
        is ChirMemoryExpression -> listOfNotNull(node.address, node.value)
        is ChirOtherExpression -> node.operands
        is ChirReturnTerminator -> listOfNotNull(node.returnValue)
        is ChirConditionalBranchTerminator -> listOf(node.condition)
        is ChirThrowTerminator -> listOf(node.exceptionValue)
        else -> emptyList()
    }

    private fun checkFlow(
        fn: ChirFunctionDeclaration,
        allocation: ChirSemanticId,
        consumers: Set<ChirSemanticId>,
        error: (ChirSemanticId, String) -> Unit,
    ) {
        val blocks = fn.blocks.associateBy { it.semanticId }
        val seen = hashSetOf<Pair<ChirSemanticId, Boolean>>()
        val queue = ArrayDeque<Pair<ChirSemanticId, Boolean>>()
        val reported = hashSetOf<ChirSemanticId>()
        val entry = fn.entryBlockId ?: return
        queue.add(entry to false)
        while (queue.isNotEmpty()) {
            val state = queue.removeFirst()
            if (!seen.add(state)) continue
            val block = blocks[state.first] ?: continue
            var pending = state.second
            for (expr in block.expressions) {
                if (expr is ChirObjectAllocateExpression && expr.semanticId == allocation) {
                    if (pending && reported.add(expr.semanticId)) error(expr.semanticId, "allocation overwrites pending construction")
                    pending = true
                }
                if (expr is ChirObjectConstructExpression && expr.semanticId in consumers) {
                    if (!pending && reported.add(expr.semanticId)) error(expr.semanticId, "construction consumes absent or already consumed allocation")
                    pending = false
                }
            }
            if (pending && block.terminator is ChirReturnTerminator && reported.add(block.terminator.semanticId)) {
                error(block.terminator.semanticId, "normal return abandons pending construction")
            }
            val successors = when (val term = block.terminator) {
                is ChirBranchTerminator -> listOf(term.targetBlockId)
                is ChirConditionalBranchTerminator -> listOf(term.trueTargetBlockId, term.falseTargetBlockId)
                is ChirUnwindTerminator -> listOf(term.targetBlockId)
                is ChirThrowTerminator -> listOfNotNull(term.unwindTargetBlockId) + term.catchDispatches.map { it.catchBlockId }
                else -> emptyList()
            }
            successors.forEach { queue.add(it to pending) }
        }
    }
}
