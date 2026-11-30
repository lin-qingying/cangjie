package org.cangnova.cangjie.chir.core.checker

import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirCustomTypeDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirStructDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.expression.ChirInstanceInitializeExpression
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.allDeclarations
import org.cangnova.cangjie.chir.core.model.effectiveMemberDeclarations
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef

/** Checks declaration ownership and value types of constructor initialization. */
internal object ChirInstanceInitializationValidator {
    fun validate(pkg: ChirPackage): List<ChirValidationIssue> {
        val issues = mutableListOf<ChirValidationIssue>()
        val declarations = pkg.allDeclarations
        val owners = declarations.filterIsInstance<ChirCustomTypeDeclaration>()
            .filter { it is ChirClassDeclaration || it is ChirStructDeclaration }
            .associateBy { it.semanticId }

        fun error(id: ChirSemanticId, message: String) {
            issues += ChirValidationIssue("INVALID_INSTANCE_INITIALIZATION", ChirValidationSeverity.ERROR, message, id)
        }

        for (function in declarations.filterIsInstance<ChirFunctionDeclaration>()) {
            val owner = function.constructedTypeId?.let(owners::get)
            val validConstructor = owner != null &&
                owner.effectiveMemberDeclarations().any { it.semanticId == function.semanticId } &&
                function.returnType == ChirResolvedTypeRef(ChirPrimitiveType.UNIT) &&
                function.blocks.isNotEmpty()
            if (function.constructedTypeId != null && !validConstructor) {
                error(function.semanticId, "constructor must be an executable Unit function directly owned by its constructed class or struct")
            }
            val fields = owner?.effectiveMemberDeclarations().orEmpty()
                .filterIsInstance<ChirVariableDeclaration>().associateBy { it.semanticId }
            for (block in function.blocks) {
                for (expression in block.expressions.filterIsInstance<ChirInstanceInitializeExpression>()) {
                    val field = fields[expression.target]
                    if (!validConstructor || field == null || field.type != expression.value.type ||
                        field.initializer != null
                    ) {
                        error(expression.semanticId, "instance initialization requires a directly owned field, matching type and constructor receiver")
                    }
                }
            }
        }
        return issues
    }
}
