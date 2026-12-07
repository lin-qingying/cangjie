package org.cangnova.cangjie.cfir.serialization.cjo

import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.cjoDeclarationOrigin
import org.cangnova.cangjie.cfir.resolve.providers.CfirPreparedExportDependencyInputs
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.source.CfirSourceGraphPublicationOwner
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import java.nio.file.Path

/**
 * Finds the real Core definitions named by completed Core header uses and creates their scoped request.
 * A name match is only a candidate filter: the request still carries the exact declaration owner,
 * loaded package, binder and session, and its result is not an output grant by itself.
 */
internal class CjoCoreDefinitionPreparation(
    private val outputPackageName: String,
    private val includeContent: Boolean,
) {
    private var cachedSource: CjoLoadedPackage? = null
    private var cachedBinder: Any? = null
    private var cachedDomain: CfirSession? = null
    private var cachedSeeds: List<CfirDeclaration> = emptyList()
    private var cachedContents: List<CjoDefinitionContentRequirement> = emptyList()
    private var cachedRequest: CjoDefinitionSnapshotRequest? = null

    fun discover(
        inputs: CfirPreparedExportDependencyInputs,
        sourceDeclarations: Collection<CfirDeclaration>,
    ): CjoDefinitionSnapshotRequest? {
        if (outputPackageName != StdlibClassIds.Object.packageFqName.asString()) return null

        fun referenced(declaration: CfirDeclaration, classId: org.cangnova.cangjie.name.ClassId): CfirDeclaration? =
            inputs.typeReferencesOf(declaration).firstNotNullOfOrNull { reference ->
                val dependencies = inputs.typeDependenciesOf(reference.type, reference.domain)
                listOfNotNull(dependencies.declaration, dependencies.abbreviatedDeclaration, dependencies.expandedDeclaration)
                    .firstOrNull { it is CfirClassLikeDeclaration && it.symbol.classId == classId && it.cjoDeclarationOrigin != null }
            }

        val objectDeclaration = sourceDeclarations.asSequence()
            .filter { it.origin.fromSource && it.cjoDeclarationOrigin == null }
            .mapNotNull { referenced(it, StdlibClassIds.Object) }
            .firstOrNull() ?: return null
        val origin = checkNotNull(objectDeclaration.cjoDeclarationOrigin)
        val objectOwner = objectDeclaration.contentSource as? CjoSourceGraphPublicationOwner
            ?: error("A Core Object seed must retain its actual CJO content owner")
        val domain = objectDeclaration.moduleData.session
        val source = checkNotNull(CjoExportSourceSnapshots.loadedPackage(
            domain.symbolProvider,
            Path.of(origin.packagePath),
        )) { "Core Object has no actual loaded package snapshot for ${origin.packagePath}" }
        check(source.header.fullPkgName == StdlibClassIds.Object.packageFqName.asString()) {
            "Core Object must resolve from the actual std.core loaded package"
        }

        val anyDeclaration = referenced(objectDeclaration, StdlibClassIds.Any)
            ?: error("The selected Core Object header has no actual resolved Any dependency")
        val anyOwner = anyDeclaration.contentSource as? CjoSourceGraphPublicationOwner
            ?: error("A Core Any seed must retain its actual CJO content owner")
        check(anyDeclaration.moduleData.session === domain && anyOwner.binderIdentity === objectOwner.binderIdentity &&
            anyDeclaration.cjoDeclarationOrigin?.packagePath?.let { Path.of(it).toAbsolutePath().normalize() } ==
            Path.of(origin.packagePath).toAbsolutePath().normalize()) {
            "Core Object and Any must belong to the same actual loaded source, binder and session"
        }

        val seeds = listOf(objectDeclaration, anyDeclaration)
        val contents = if (includeContent) selectedCoreContents(seeds) else emptyList()
        if (cachedRequest != null && cachedSource === source && cachedBinder === objectOwner.binderIdentity &&
            cachedDomain === domain && sameDeclarations(cachedSeeds, seeds) && sameContents(cachedContents, contents)) {
            return cachedRequest
        }
        val request = CjoDefinitionSnapshotRequest(source, objectOwner.binderIdentity, domain, seeds, contents)
        cachedSource = source
        cachedBinder = objectOwner.binderIdentity
        cachedDomain = domain
        cachedSeeds = seeds.toList()
        cachedContents = contents.toList()
        cachedRequest = request
        return request
    }

    private fun selectedCoreContents(seeds: List<CfirDeclaration>): List<CjoDefinitionContentRequirement> {
        val result = ArrayList<CjoDefinitionContentRequirement>()
        val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirDeclaration, Boolean>())
        fun visit(declaration: CfirDeclaration) {
            if (!visited.add(declaration)) return
            when (declaration) {
                is CfirClassDeclaration -> declaration.declarations.forEach(::visit)
                is CfirFunction -> if (declaration.status.isConst) {
                    result += CjoDefinitionContentRequirement(declaration, CjoDefinitionContentSlot.FUNCTION_BODY)
                }
                is CfirVariable -> if (declaration.status.isConst) {
                    result += CjoDefinitionContentRequirement(declaration, CjoDefinitionContentSlot.VARIABLE_INITIALIZER)
                }
                else -> Unit
            }
        }
        seeds.forEach(::visit)
        return result
    }

    private fun sameDeclarations(left: List<CfirDeclaration>, right: List<CfirDeclaration>): Boolean =
        left.size == right.size && left.indices.all { left[it] === right[it] }

    private fun sameContents(
        left: List<CjoDefinitionContentRequirement>,
        right: List<CjoDefinitionContentRequirement>,
    ): Boolean = left.size == right.size && left.indices.all {
        left[it].declaration === right[it].declaration && left[it].slot == right[it].slot
    }
}
