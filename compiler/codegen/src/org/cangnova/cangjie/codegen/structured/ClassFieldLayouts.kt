package org.cangnova.cangjie.codegen.structured

import org.cangnova.cangjie.chir.core.declaration.ChirClassDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirPropertyDeclaration
import org.cangnova.cangjie.chir.core.declaration.ChirVariableDeclaration
import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirClassType
import org.cangnova.cangjie.chir.core.type.ChirNamedType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.codegen.diagnostics.CodegenLoweringException

/**
 * Logical instance storage, independent of the runtime's physical object ABI.
 *
 * A field ordinal identifies an inherited declaration, not a byte offset or an
 * LLVM struct index. A runtime-specific layout must map these identities to
 * physical fields after accounting for headers, alignment and GC metadata.
 */
internal data class ClassFieldSlot(
    val ownerId: ChirSemanticId,
    val field: ChirVariableDeclaration,
    val ordinal: Int,
)

internal data class ClassFieldLayout(
    val declaration: ChirClassDeclaration,
    val parentId: ChirSemanticId?,
    val slots: List<ClassFieldSlot>,
) {
    fun slot(fieldId: ChirSemanticId): ClassFieldSlot? = slots.singleOrNull { it.field.semanticId == fieldId }

    val declaredSlots: List<ClassFieldSlot>
        get() = slots.filter { it.ownerId == declaration.semanticId }
}

/** Builds one canonical logical layout for every registered class declaration. */
internal class ClassFieldLayouts(
    declarations: List<ChirClassDeclaration>,
    private val packageName: String,
) {
    private val classes = declarations.associateBy { it.semanticId }
    private val layouts = linkedMapOf<ChirSemanticId, ClassFieldLayout>()
    private val visiting = linkedSetOf<ChirSemanticId>()

    init {
        if (classes.size != declarations.size) fail(declarations.first().semanticId, "duplicate class identity")
        declarations.forEach { layout(it.semanticId) }
    }

    fun layout(id: ChirSemanticId): ClassFieldLayout {
        layouts[id]?.let { return it }
        val owner = classes[id] ?: fail(id, "missing class declaration")
        if (!visiting.add(id)) fail(id, "cyclic superclass hierarchy")
        try {
            if (owner.typeParameters.isNotEmpty()) fail(id, "generic class layout is not specialized")
            val parent = owner.directSuperclassId?.let { parentId ->
                if (parentId !in classes) fail(id, "unregistered direct superclass $parentId")
                layout(parentId)
            }
            // Only the canonical superclass ID establishes inheritance. Type
            // references, when supplied, must agree with that identity.
            for (ref in owner.superTypes) {
                when (val type = (ref as? ChirResolvedTypeRef)?.type) {
                    is ChirClassType -> {
                        if (parent == null || resolveDeclaration(type, id).semanticId != parent.declaration.semanticId) {
                            fail(id, "superclass reference disagrees with direct superclass identity")
                        }
                    }
                    is ChirNamedType -> if (type.renderName != "Any" && type.renderName != "std.core.Any") {
                        fail(id, "unsupported superclass type")
                    }
                    else -> fail(id, "unsupported superclass type")
                }
            }
            val ownFields = owner.memberDeclarations.filterIsInstance<ChirVariableDeclaration>()
                .filter { it.staticOwnerId == null }
            if (ownFields.any { it is ChirPropertyDeclaration }) {
                fail(id, "property storage requires explicit backing field identity")
            }
            val inherited = parent?.slots.orEmpty()
            val slots = inherited + ownFields.mapIndexed { index, field ->
                ClassFieldSlot(id, field, inherited.size + index)
            }
            if (slots.map { it.field.semanticId }.distinct().size != slots.size) {
                fail(id, "duplicate instance field identity in inheritance chain")
            }
            return ClassFieldLayout(owner, parent?.declaration?.semanticId, slots).also { layouts[id] = it }
        } finally {
            visiting.remove(id)
        }
    }

    fun resolve(type: ChirClassType, source: ChirSemanticId): ClassFieldLayout {
        val declaration = resolveDeclaration(type, source)
        val layout = layout(declaration.semanticId)
        if (type.fieldTypes.isNotEmpty() && type.fieldTypes != layout.declaredSlots.map { it.field.type }) {
            fail(source, "class type carries conflicting declared field metadata")
        }
        if (type.superTypes.isNotEmpty() && type.superTypes != declaration.superTypes) {
            fail(source, "class type carries conflicting superclass metadata")
        }
        return layout
    }

    private fun resolveDeclaration(type: ChirClassType, source: ChirSemanticId): ChirClassDeclaration {
        if (type.typeArguments.isNotEmpty()) fail(source, "generic class reference requires specialization")
        val matches = classes.values.filter {
            type.name == it.name || (packageName.isNotBlank() && type.name == "$packageName.${it.name}")
        }
        return matches.singleOrNull() ?: fail(source, "unknown or ambiguous class reference ${type.name}")
    }

    private fun fail(id: ChirSemanticId, reason: String): Nothing =
        throw CodegenLoweringException("invalid class field layout: $reason", id)
}
