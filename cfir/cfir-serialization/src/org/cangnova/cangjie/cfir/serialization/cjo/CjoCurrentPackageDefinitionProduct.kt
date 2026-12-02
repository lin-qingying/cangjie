package org.cangnova.cangjie.cfir.serialization.cjo

import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.resolve.providers.CfirDeclarationExportAnalysis
import org.cangnova.cangjie.cfir.resolve.providers.CfirPreparedExportDependencyInputs
import org.cangnova.cangjie.cfir.serialization.deserialize.CjoSourceBindingSite
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.source.CfirSourceExpressionIdentity
import org.cangnova.cangjie.cfir.source.CfirSourceImportedPosition
import org.cangnova.cangjie.cfir.source.CfirSourcePattern
import org.cangnova.cangjie.cfir.source.CfirSourcePatternIdentity
import org.cangnova.cangjie.cfir.source.CfirSourcePositionIdentity
import org.cangnova.cangjie.cfir.source.patterns
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import java.util.Collections
import java.util.IdentityHashMap

/** Identity of one completed semantic type occurrence in its actual declaration context. */
private class CjoCurrentTypeUseIdentity(val reference: CfirTypeRef, val context: CfirDeclaration) {
    override fun equals(other: Any?): Boolean = other is CjoCurrentTypeUseIdentity &&
        reference === other.reference && context === other.context

    override fun hashCode(): Int = System.identityHashCode(reference) xor System.identityHashCode(context)
}

/** One exact CJO type-table binding in its selected declaration owner. */
private class CjoCurrentSemanticTypeUseIdentity(val type: ConeCangJieType, val context: CfirDeclaration) {
    override fun equals(other: Any?): Boolean = other is CjoCurrentSemanticTypeUseIdentity &&
        type === other.type && context === other.context

    override fun hashCode(): Int = System.identityHashCode(type) xor System.identityHashCode(context)
}

internal enum class CjoCurrentPositionUseSlot {
    DECLARATION_BEGIN, DECLARATION_END, DECLARATION_IDENTIFIER,
    ENUM_ELLIPSIS, CONSTRAINT_BEGIN, CONSTRAINT_END,
    EXPRESSION_BEGIN, EXPRESSION_END, PATTERN_BEGIN, PATTERN_END,
}

/** One position use keeps its host, field occurrence and the source context's original FILE binding. */
internal data class CjoCurrentPositionOutputAuthorization(
    val source: CjoLoadedPackage,
    val binder: Any,
    val domain: CfirSession,
    val owner: CfirDeclaration,
    val slot: CjoCurrentPositionUseSlot,
    val ordinal: Int,
    val reference: CjoSavedFileReference,
    val binding: CjoPositionFileBinding,
)

private class CjoImportedPositionUseIdentity(
    val position: CfirSourcePositionIdentity,
    val context: CfirDeclaration,
    val host: Any,
    val slot: CjoCurrentPositionUseSlot,
) {
    override fun equals(other: Any?): Boolean = other is CjoImportedPositionUseIdentity &&
        position === other.position && context === other.context && host === other.host && slot == other.slot

    override fun hashCode(): Int = (((System.identityHashCode(position) * 31 + System.identityHashCode(context)) * 31 +
        System.identityHashCode(host)) * 31) + slot.hashCode()
}

/**
 * One invocation's selected current definitions and exact type-use grants. A completed definition
 * snapshot alone never grants CURRENT; a use is recorded only when its actual resolved TypeRef and
 * owner context point at a selected canonical definition.
 */
internal class CjoCurrentPackageDefinitionProduct private constructor(
    val definitionResults: List<CjoDefinitionSnapshotResult.Completed>,
    val definitions: List<CfirDeclaration>,
    private val typeUses: Map<CjoCurrentTypeUseIdentity, CfirDeclaration>,
    private val semanticTypeUses: Map<CjoCurrentSemanticTypeUseIdentity, CfirDeclaration>,
    private val importedPositionUses: Map<CjoImportedPositionUseIdentity, CjoCurrentPositionOutputAuthorization>,
    val importedPositionFileNames: Map<CjoSnapshotTableEntry, String>,
) {
    fun currentTypeTarget(reference: CfirTypeRef, context: CfirDeclaration): CfirDeclaration? =
        typeUses[CjoCurrentTypeUseIdentity(reference, context)]

    fun currentTypeTarget(type: ConeCangJieType, context: CfirDeclaration): CfirDeclaration? =
        semanticTypeUses[CjoCurrentSemanticTypeUseIdentity(type, context)]

    fun isSelectedDefinition(declaration: CfirDeclaration): Boolean = definitions.any { it === declaration }

    fun headerPositionAuthorization(
        owner: CfirDeclaration,
        source: CjoLoadedPackage,
        position: CjoSavedSourcePosition,
        slot: CjoCurrentPositionUseSlot,
        ordinal: Int = 0,
    ): CjoCurrentPositionOutputAuthorization? {
        val requestResult = definitionResults.singleOrNull { result ->
            result.snapshot.source === source && result.selection.definitions.values.any { it === owner }
        } ?: return null
        val reference = CjoSavedFileReference(position.pkgId, position.file)
        val binding = requestResult.selection.positionFiles[reference] ?: return null
        return authorization(requestResult, owner, reference, binding, slot, ordinal)
    }

    fun importedPositionAuthorization(
        position: CfirSourcePositionIdentity,
        context: CfirDeclaration,
        host: Any,
        slot: CjoCurrentPositionUseSlot,
    ): CjoCurrentPositionOutputAuthorization? =
        importedPositionUses[CjoImportedPositionUseIdentity(position, context, host, slot)]

    companion object {
        fun capture(
            analysis: CfirDeclarationExportAnalysis,
            dependencies: CfirPreparedExportDependencyInputs,
            sourceDefinitions: Collection<CfirDeclaration>,
            definitionResults: Collection<CjoDefinitionSnapshotResult.Completed>,
        ): CjoCurrentPackageDefinitionProduct {
            val selected = Collections.newSetFromMap(IdentityHashMap<CfirDeclaration, Boolean>())
            definitionResults.forEach { result ->
                check(result.snapshot.source === result.selection.request.source &&
                    result.snapshot.binderIdentity === result.selection.request.binderIdentity &&
                    result.snapshot.domain === result.selection.request.domain) {
                    "A current definition selection must retain its actual loaded source, binder and domain"
                }
                result.selection.definitions.values.forEach(selected::add)
            }
            val definitions = Collections.unmodifiableList(selected.toList())
            val typeUses = HashMap<CjoCurrentTypeUseIdentity, CfirDeclaration>()
            val semanticTypeUses = HashMap<CjoCurrentSemanticTypeUseIdentity, CfirDeclaration>()
            val importedPositionUses = HashMap<CjoImportedPositionUseIdentity, CjoCurrentPositionOutputAuthorization>()
            val contexts = Collections.newSetFromMap(IdentityHashMap<CfirDeclaration, Boolean>())
            contexts.addAll(sourceDefinitions)
            contexts.addAll(definitions)
            contexts.forEach { context ->
                dependencies.typeReferencesOf(context).forEach { input ->
                    check(input.context === context && input.domain === context.moduleData.session)
                    val target = selectedTypeTarget(dependencies, input.type, input.domain, selected) ?: return@forEach
                    val identity = CjoCurrentTypeUseIdentity(input.reference, context)
                    check(typeUses.put(identity, target).let { it == null || it === target }) {
                        "One exact resolved type use has conflicting current definition selections"
                    }
                    val semanticIdentity = CjoCurrentSemanticTypeUseIdentity(input.type, context)
                    check(semanticTypeUses.put(semanticIdentity, target).let { it == null || it === target }) {
                        "One exact resolved semantic type use has conflicting current definition selections"
                    }
                    val frozenElement = analysis.typeElement(input.type, context)
                    check(frozenElement.identity === input.type && frozenElement.domain === input.domain) {
                        "A selected current type use changed identity or semantic domain before freeze"
                    }
                }
            }
            definitionResults.forEach { result ->
                val selected = Collections.newSetFromMap(IdentityHashMap<CfirDeclaration, Boolean>()).apply {
                    addAll(result.selection.definitions.values)
                }
                result.selection.typeBindings.forEach { binding ->
                    val owner = when (val site = binding.site) {
                        is CjoSourceBindingSite.Declaration -> result.selection.definitions[site.reference.toInt() - 1]
                        is CjoSourceBindingSite.Function -> result.selection.functions[site.identity.tablePosition]
                        else -> null
                    } ?: return@forEach
                    if (owner !in selected) return@forEach
                    val type = binding.type ?: return@forEach
                    check(owner.moduleData.session === result.selection.request.domain) {
                        "A selected CJO type binding changed semantic domain"
                    }
                    val target = selectedTypeTarget(dependencies, type, result.selection.request.domain, selected)
                        ?: return@forEach
                    val identity = CjoCurrentSemanticTypeUseIdentity(type, owner)
                    check(semanticTypeUses.put(identity, target).let { it == null || it === target }) {
                        "One exact selected CJO type binding acquired conflicting current definitions"
                    }
                }
            }
            definitionResults.forEach { result ->
                val request = result.selection.request
                val selected = Collections.newSetFromMap(IdentityHashMap<CfirDeclaration, Boolean>()).apply {
                    addAll(result.selection.definitions.values)
                }
                val graph = result.snapshot.graph ?: return@forEach
                fun addPosition(
                    context: CfirDeclaration,
                    host: Any,
                    imported: CfirSourceImportedPosition?,
                    pattern: Boolean,
                ) {
                    if (context !in selected || imported == null) return
                    fun add(identity: CfirSourcePositionIdentity?, slot: CjoCurrentPositionUseSlot, ordinal: Int) {
                        if (identity == null) return
                        val saved = result.snapshot.positions[identity] ?: return
                        val reference = CjoSavedFileReference(saved.pkgId, saved.file)
                        val binding = result.selection.positionFiles[reference] ?: return
                        val authorization = authorization(result, context, reference, binding, slot, ordinal)
                        val key = CjoImportedPositionUseIdentity(identity, context, host, slot)
                        check(importedPositionUses.put(key, authorization).let { it == null || it == authorization }) {
                            "An imported position occurrence acquired conflicting current FILE authorizations"
                        }
                    }
                    add(imported.beginIdentity,
                        if (pattern) CjoCurrentPositionUseSlot.PATTERN_BEGIN else CjoCurrentPositionUseSlot.EXPRESSION_BEGIN, 0)
                    add(imported.endIdentity,
                        if (pattern) CjoCurrentPositionUseSlot.PATTERN_END else CjoCurrentPositionUseSlot.EXPRESSION_END, 1)
                }
                fun visitPattern(pattern: CfirSourcePattern, context: CfirDeclaration) {
                    addPosition(context, pattern.identity, pattern.importedPosition, pattern = true)
                    pattern.patterns.forEach { visitPattern(it, context) }
                }
                (graph.expressions + graph.borrowedExpressions).forEach { (identity, record) ->
                    if (record.context !in selected) return@forEach
                    addPosition(record.context, identity, record.importedPosition, pattern = false)
                    record.payload.patterns().forEach { visitPattern(it, record.context) }
                }
                graph.declarationPatterns.forEach { (owner, pattern) ->
                    if (owner in selected) visitPattern(pattern, owner)
                }
            }
            return CjoCurrentPackageDefinitionProduct(
                Collections.unmodifiableList(definitionResults.toList()),
                definitions,
                Collections.unmodifiableMap(typeUses),
                Collections.unmodifiableMap(semanticTypeUses),
                Collections.unmodifiableMap(importedPositionUses),
                Collections.unmodifiableMap(LinkedHashMap<CjoSnapshotTableEntry, String>().apply {
                    importedPositionUses.values.forEach { authorization ->
                        val binding = authorization.binding
                        if (binding is CjoPositionFileBinding.Loaded) {
                            val name = checkNotNull(binding.file.snapshot.pkg.allFiles(binding.file.rawIndex)) {
                                "An authorized imported Position FILE has no actual original filename"
                            }
                            check(putIfAbsent(binding.file, name).let { it == null || it == name }) {
                                "One original FILE entry changed filename during imported Position freeze"
                            }
                        }
                    }
                }),
            )
        }

        private fun authorization(
            result: CjoDefinitionSnapshotResult.Completed,
            owner: CfirDeclaration,
            reference: CjoSavedFileReference,
            binding: CjoPositionFileBinding,
            slot: CjoCurrentPositionUseSlot,
            ordinal: Int,
        ): CjoCurrentPositionOutputAuthorization {
            val request = result.selection.request
            check(binding.originalSource === request.source && binding.originalBinder === request.binderIdentity &&
                binding.originalDomain === request.domain && binding.reference == reference) {
                "A current Position authorization must retain its exact original source, binder, domain and FILE reference"
            }
            return CjoCurrentPositionOutputAuthorization(
                request.source, request.binderIdentity, request.domain, owner, slot, ordinal, reference, binding,
            )
        }

        private fun selectedTypeTarget(
            dependencies: CfirPreparedExportDependencyInputs,
            type: ConeCangJieType,
            domain: CfirSession,
            selected: Set<CfirDeclaration>,
        ): CfirDeclaration? {
            val completed = dependencies.typeDependenciesOf(type, domain)
            val matches = listOfNotNull(completed.declaration, completed.abbreviatedDeclaration, completed.expandedDeclaration)
                .filter { it in selected }
                .distinctByIdentity()
            check(matches.size <= 1) { "A type use resolves to multiple selected current definitions" }
            return matches.singleOrNull()
        }

        private fun List<CfirDeclaration>.distinctByIdentity(): List<CfirDeclaration> {
            val seen = Collections.newSetFromMap(IdentityHashMap<CfirDeclaration, Boolean>())
            return filter(seen::add)
        }
    }
}
