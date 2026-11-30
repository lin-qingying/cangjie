package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.controlflow.ChirBlock
import org.cangnova.cangjie.chir.core.controlflow.ChirBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirConditionalBranchTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirReturnTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirThrowTerminator
import org.cangnova.cangjie.chir.core.controlflow.ChirUnwindTerminator
import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.expression.ChirThisConstructorCallExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.model.effectiveMemberDeclarations
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef

/** Constructor ownership, delegation, and initialization of declaration-owned fields. */
internal object ChirInstanceInitializationValidator {
    fun validate(pkg: ChirPackage): List<ChirValidationIssue> {
        val issues = mutableListOf<ChirValidationIssue>()
        val declarations = pkg.allDeclarations
        val owners = declarations.filterIsInstance<ChirCustomTypeDeclaration>()
            .filter { it is ChirClassDeclaration || it is ChirStructDeclaration }
            .associateBy { it.semanticId }
        val functions = declarations.filterIsInstance<ChirFunctionDeclaration>().associateBy { it.semanticId }
        val delegationEdges = linkedMapOf<ChirSemanticId, ChirSemanticId>()
        val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

        fun error(id: ChirSemanticId, message: String) {
            issues += ChirValidationIssue("INVALID_INSTANCE_INITIALIZATION", ChirValidationSeverity.ERROR, message, id)
        }

        for (function in functions.values) {
            val owner = function.constructedTypeId?.let(owners::get)
            val validConstructor = owner != null &&
                owner.effectiveMemberDeclarations().any { it == function } &&
                function.returnType == unit &&
                function.blocks.isNotEmpty()
            if (function.constructedTypeId != null && !validConstructor) {
                error(function.semanticId, "constructor must be an executable Unit function directly owned by its constructed class or struct")
            }
            val members = owner?.effectiveMemberDeclarations().orEmpty()
            val fields = members.filterIsInstance<ChirVariableDeclaration>().associateBy { it.semanticId }
            val expressions = function.blocks.flatMap { it.expressions }
            val calls = expressions.filterIsInstance<ChirThisConstructorCallExpression>()
            val initializers = expressions.filterIsInstance<ChirInstanceInitializeExpression>()
            for (expression in initializers) {
                val field = fields[expression.target]
                if (!validConstructor || field == null || field.type != expression.value.type ||
                    field.initializer != null
                ) {
                    error(expression.semanticId, "instance initialization requires a directly owned field, matching type and constructor receiver")
                }
            }
            if (calls.isNotEmpty() && initializers.isNotEmpty()) {
                error(function.semanticId, "a this-delegating constructor must not repeat declaration-owned field initialization")
            }
            if (calls.size > 1) error(function.semanticId, "constructor delegation must have a unique instruction")
            for (call in calls) {
                val target = functions[call.constructor]
                if (!validConstructor || target == null ||
                    target.constructedTypeId != function.constructedTypeId ||
                    target !in members ||
                    target.returnType != unit || target.blocks.isEmpty() ||
                    target.parameters.map { it.type } != call.arguments.map { it.type }
                ) {
                    error(call.semanticId, "this delegation requires an executable constructor of the same type with matching arguments")
                } else if (calls.size == 1) {
                    delegationEdges[function.semanticId] = target.semanticId
                }
            }
            if (calls.size == 1) {
                checkExecution(function, calls.single().semanticId, mustExecuteOnReturn = true, ::error)
            }
            for (target in initializers.map { it.target }.distinct()) {
                checkExecution(function, target, mustExecuteOnReturn = false, ::error)
            }
        }

        // Every constructor has at most one outgoing this-delegation edge.
        // An iterative walk detects cycles without a recursive call stack.
        val complete = hashSetOf<ChirSemanticId>()
        for (start in delegationEdges.keys) {
            val path = linkedSetOf<ChirSemanticId>()
            var current: ChirSemanticId? = start
            while (current != null && current !in complete) {
                if (!path.add(current)) {
                    error(current, "cyclic this-constructor delegation")
                    break
                }
                current = delegationEdges[current]
            }
            complete.addAll(path)
        }
        return issues
    }

    /**
     * Explore two states per CFG block: not yet executed and already executed.
     * This detects repeat execution through loops as well as straight-line
     * duplicates. Exceptional exit does not require successful delegation.
     */
    private fun checkExecution(
        function: ChirFunctionDeclaration,
        target: ChirSemanticId,
        mustExecuteOnReturn: Boolean,
        error: (ChirSemanticId, String) -> Unit,
    ) {
        val byId = function.blocks.associateBy { it.semanticId }
        val seen = hashSetOf<Pair<ChirSemanticId, Boolean>>()
        val queue = ArrayDeque<Pair<ChirSemanticId, Boolean>>()
        queue.add(function.entryBlockId to false)
        val reported = hashSetOf<ChirSemanticId>()
        while (queue.isNotEmpty()) {
            val state = queue.removeFirst()
            if (!seen.add(state)) continue
            val block = byId[state.first] ?: continue
            var executed = state.second
            for (expression in block.expressions) {
                val matches = if (mustExecuteOnReturn) {
                    expression is ChirThisConstructorCallExpression && expression.semanticId == target
                } else {
                    expression is ChirInstanceInitializeExpression && expression.target == target
                }
                if (!matches) continue
                if (executed && reported.add(expression.semanticId)) {
                    error(expression.semanticId, "initializer or constructor delegation can execute more than once")
                }
                executed = true
            }
            if (mustExecuteOnReturn && block.terminator is ChirReturnTerminator && !executed &&
                reported.add(block.terminator.semanticId)
            ) {
                error(block.terminator.semanticId, "delegating constructor can return before this delegation")
            }
            successors(block).forEach { queue.add(it to executed) }
        }
    }

    private fun successors(block: ChirBlock): List<ChirSemanticId> =
        when (val term = block.terminator) {
            is ChirBranchTerminator -> listOf(term.targetBlockId)
            is ChirConditionalBranchTerminator -> listOf(term.trueTargetBlockId, term.falseTargetBlockId)
            is ChirUnwindTerminator -> listOf(term.targetBlockId)
            is ChirThrowTerminator -> listOfNotNull(term.unwindTargetBlockId) + term.catchDispatches.map { it.catchBlockId }
            else -> emptyList()
        }
}
