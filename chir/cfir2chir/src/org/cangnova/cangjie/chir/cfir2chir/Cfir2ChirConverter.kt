package org.cangnova.cangjie.chir.cfir2chir

import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.chir.core.declaration.ChirFunctionDeclaration
import org.cangnova.cangjie.chir.core.model.ChirPackage
import org.cangnova.cangjie.chir.core.model.ChirPackageMembers
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef

/**
 * CFIR -> CHIR package conversion. Files are registered first; package globals
 * are then collected into package storage and their runtime initializers are
 * lowered into one deterministic package initialization function.
 */
interface Cfir2ChirConverter {
    fun convert(files: List<CfirFile>): ChirPackage
}

/**
 * 默认 CFIR 到 CHIR 转换器实现。
 */
class DefaultCfir2ChirConverter(
    private val semanticIdentityProvider: Cfir2ChirSemanticIdentityProvider =
        Cfir2ChirSemanticIdentityProvider { null },
    private val externalTypeResolver: Cfir2ChirExternalTypeResolver = Cfir2ChirExternalTypeResolver.RESOLVED_SYMBOLS,
) : Cfir2ChirConverter {
    /**
     * 先注册所有文件和声明 header，再逐文件转换 CHIR module。
     */
    override fun convert(files: List<CfirFile>): ChirPackage {
        if (files.isEmpty()) {
            throw Cfir2ChirConversionException("CFIR to CHIR conversion requires at least one file")
        }

        val packageNames = files.map { it.packageDirective.packageFqName.asString() }.distinct()
        if (packageNames.size != 1) {
            throw Cfir2ChirConversionException(
                "single CHIR package cannot be built from multiple CFIR packages: $packageNames",
            )
        }
        val packageName = packageNames.single().ifBlank { "<root>" }
        val orderedFiles =
            files.sortedWith(
                compareBy(
                    { file -> file.sourceFile?.name ?: file.name },
                    { file -> file.sourceFile?.path ?: file.name },
                ),
            )

        val components = Cfir2ChirComponents(semanticIdentityProvider = semanticIdentityProvider, externalTypeResolver = externalTypeResolver)
        val converters = orderedFiles.associateWith { Cfir2ChirFileConverter(components, packageName) }
        orderedFiles.forEach { file -> converters.getValue(file).registerFileAndDeclarations(file) }

        val globalVariables =
            orderedFiles.flatMap { file ->
                converters.getValue(file).convertPackageGlobalVariables(file)
            }
        val modules = orderedFiles.map { file -> converters.getValue(file).convertFile(file) }

        val packageId = Cfir2ChirIds.packageId(packageName)
        val initializers = CfirGlobalInitializationPlanner.plan(orderedFiles)
        val packageInitializer =
            if (initializers.isEmpty()) {
                null
            } else {
                val header =
                    ChirFunctionHeader(
                        semanticId = Cfir2ChirIds.generatedId("package_init", packageId, 0),
                        name = "__cangjie_package_init",
                        returnType = ChirResolvedTypeRef(ChirPrimitiveType.UNIT),
                        parameters = emptyList(),
                    )
                Cfir2ChirFunctionBodyConverter(
                    components = components,
                    packageName = packageName,
                    header = header,
                    globalInitializers = initializers,
                ).convert()
            }

        // Initializers may themselves contain lambdas/local functions. Drain only
        // after lowering them so every referenced auxiliary declaration is retained.
        val auxiliaryFunctions = components.auxiliaryFunctions.drain()
        val modulesWithAuxiliaryFunctions =
            if (auxiliaryFunctions.isEmpty()) {
                modules
            } else {
                modules.dropLast(1) +
                    listOf(
                        modules.last().copy(declarations = modules.last().declarations + auxiliaryFunctions),
                    )
            }

        val packageFunctions: List<ChirFunctionDeclaration> = listOfNotNull(packageInitializer)
        return ChirPackage(
            semanticId = packageId,
            name = packageName,
            modules = modulesWithAuxiliaryFunctions,
            members =
                ChirPackageMembers(
                    globalVariables = globalVariables,
                    globalFunctions = packageFunctions,
                ),
            importedTypeDefinitions = components.importedHierarchy.values.toList(),
            packageInitFunctionId = packageInitializer?.semanticId,
        )
    }
}
