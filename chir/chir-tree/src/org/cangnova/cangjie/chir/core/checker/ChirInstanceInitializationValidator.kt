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
import org.cangnova.cangjie.chir.core.expression.ChirConstructorDelegationExpression
import org.cangnova.cangjie.chir.core.expression.ChirSuperConstructorCallExpression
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
        val importedOwners = pkg.importedTypeDefinitions.mapTo(hashSetOf()) { it.semanticId }
        fun importedConstructor(function: ChirFunctionDeclaration): Boolean = function.isImported && !function.hasBody &&
            function.blocks.isEmpty() && function.entryBlockId == null && function.constructedTypeId in importedOwners
        val delegationEdges = linkedMapOf<ChirSemanticId, ChirSemanticId>()
        val unit = ChirResolvedTypeRef(ChirPrimitiveType.UNIT)

        fun error(id: ChirSemanticId, message: String) {
            issues += ChirValidationIssue("INVALID_INSTANCE_INITIALIZATION", ChirValidationSeverity.ERROR, message, id)
        }

        for (owner in owners.values.filterIsInstance<ChirClassDeclaration>()) {
            val parentId = owner.directSuperclassId ?: continue
            if (owners[parentId] !is ChirClassDeclaration || parentId == owner.semanticId) {
                error(owner.semanticId, "direct superclass must identify a different class declaration")
            }
            val seen = hashSetOf<ChirSemanticId>()
            var current: ChirSemanticId? = owner.semanticId
            while (current != null) {
                if (!seen.add(current)) {
                    error(owner.semanticId, "cyclic superclass hierarchy")
                    break
                }
                current = (owners[current] as? ChirClassDeclaration)?.directSuperclassId
            }
        }

        for (function in functions.values) {
            val owner = function.constructedTypeId?.let(owners::get)
            val validConstructor = owner != null &&
                owner.effectiveMemberDeclarations().any { it == function } &&
                function.returnType == unit &&
                function.blocks.isNotEmpty()
            val validImportedConstructor = owner != null && owner.effectiveMemberDeclarations().any { it == function } &&
                function.returnType == unit && !function.isStatic && importedConstructor(function)
            if (function.constructedTypeId != null && !validConstructor && !validImportedConstructor) {
                error(function.semanticId, "constructor must be an executable Unit function or an imported signature directly owned by its constructed class or struct")
            }
            val members = owner?.effectiveMemberDeclarations().orEmpty()
            val fields = members.filterIsInstance<ChirVariableDeclaration>().associateBy { it.semanticId }
            val expressions = function.blocks.flatMap { it.expressions }
            val calls = expressions.filterIsInstance<ChirConstructorDelegationExpression>()
            val initializers = expressions.filterIsInstance<ChirInstanceInitializeExpression>()
            for (expression in initializers) {
                val field = fields[expression.target]
                if (!validConstructor || field == null || field.staticOwnerId != null || field.type != expression.value.type ||
                    field.initializer != null
                ) {
                    error(expression.semanticId, "instance initialization requires a directly owned field, matching type and constructor receiver")
                }
            }
            if (calls.any { it is ChirThisConstructorCallExpression } && initializers.isNotEmpty()) {
                error(function.semanticId, "a this-delegating constructor must not repeat declaration-owned field initialization")
            }
            if (calls.size > 1) error(function.semanticId, "constructor delegation must have a unique instruction")
            val superclassId = (owner as? ChirClassDeclaration)?.directSuperclassId
            if (validConstructor && superclassId != null && calls.isEmpty()) {
                error(function.semanticId, "derived constructor requires this or super delegation")
            }
            for (call in calls) {
                val target = functions[call.constructor]
                val targetOwnerId = when (call) {
                    is ChirThisConstructorCallExpression -> function.constructedTypeId
                    is ChirSuperConstructorCallExpression -> superclassId
                }
                val targetOwner = targetOwnerId?.let(owners::get)
                if (!validConstructor || target == null || targetOwner == null ||
                    target.constructedTypeId != targetOwnerId ||
                    target !in targetOwner.effectiveMemberDeclarations() ||
                    target.returnType != unit || (target.blocks.isEmpty() && !importedConstructor(target)) ||
                    target.parameters.map { it.type } != call.arguments.map { it.type }
                ) {
                    error(call.semanticId, "constructor delegation requires an executable constructor of the correct owner with matching arguments")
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
                    error(current, "cyclic constructor delegation")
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
        val entry = function.entryBlockId ?: return
        queue.add(entry to false)
        val reported = hashSetOf<ChirSemanticId>()
        while (queue.isNotEmpty()) {
            val state = queue.removeFirst()
            if (!seen.add(state)) continue
            val block = byId[state.first] ?: continue
            var executed = state.second
            for (expression in block.expressions) {
                val matches = if (mustExecuteOnReturn) {
                    expression is ChirConstructorDelegationExpression && expression.semanticId == target
                } else {
                    expression is ChirInstanceInitializeExpression && expression.target == target
                }
                if (mustExecuteOnReturn && !executed && expression is ChirInstanceInitializeExpression &&
                    reported.add(expression.semanticId)
                ) {
                    error(expression.semanticId, "instance field initialization precedes constructor delegation")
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
                error(block.terminator.semanticId, "delegating constructor can return before delegation")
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
