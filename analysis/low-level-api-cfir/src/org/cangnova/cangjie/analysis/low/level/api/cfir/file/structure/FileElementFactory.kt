

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.structure

import org.cangnova.cangjie.analysis.low.level.api.cfir.LLCfirModuleResolveComponents
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.collectDesignation
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets.LLCfirClassSpecificMembersResolveTarget
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.targets.resolve
import org.cangnova.cangjie.cfir.correspondingField
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.declarations.impl.CfirPrimaryConstructor
import org.cangnova.cangjie.cfir.symbols.lazyResolveToPhase
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.FileStructureElementDiagnosticRetriever
import org.cangnova.cangjie.analysis.low.level.api.cfir.diagnostics.FileStructureElementDiagnostics

/**
 * 根据 CFIR 声明种类创建对应文件结构元素的工厂。
 */
internal object FileElementFactory {
    /**
     * 创建 class、extend、文件或普通声明对应的 structure element，并推进所需 resolve phase。
     */
    fun createFileStructureElement(
        cfirDeclaration: CfirDeclaration,
        cfirFile: CfirFile,
        moduleComponents: LLCfirModuleResolveComponents,
        additionalMappings: Map<org.cangnova.cangjie.psi.CjElement, org.cangnova.cangjie.cfir.CfirElement> = emptyMap(),
        diagnosticsFactory: (FileStructureElementDiagnosticRetriever) -> FileStructureElementDiagnostics =
            ::FileStructureElementDiagnostics,
    ): FileStructureElement {
        return when {
            cfirDeclaration is CfirClassDeclaration -> {
                cfirDeclaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE.previous)

                lazyResolveClassGeneratedMembersIfNeeded(cfirDeclaration)
                ClassDeclarationStructureElement(cfirFile, cfirDeclaration, moduleComponents, additionalMappings, diagnosticsFactory)
            }

            cfirDeclaration is CfirExtend -> {
                cfirDeclaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
                cfirDeclaration.declarations.forEach { declaration ->
                    declaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
                }
                ExtendDeclarationStructureElement(cfirFile, cfirDeclaration, moduleComponents, additionalMappings, diagnosticsFactory)
            }

            else -> {
                if (cfirDeclaration is CfirPrimaryConstructor) {
                    cfirDeclaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
                    cfirDeclaration.valueParameters.forEach { parameter ->
                        parameter.correspondingField?.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE)
                    }
                } else {
                    /** Reserve the [CfirResolvePhase.BODY_RESOLVE] for partial body analysis. */
                    cfirDeclaration.lazyResolveToPhase(CfirResolvePhase.BODY_RESOLVE.previous)
                }

                DeclarationStructureElement(cfirFile, cfirDeclaration, moduleComponents, additionalMappings, diagnosticsFactory)
            }
        }
    }

    /**
     * 名义类体中实际归属本结构单元的生成成员共用解析目标。
     * typealias 没有类体，也不会为 RHS 声明建立生成成员解析目标。
     */
    private fun lazyResolveClassGeneratedMembersIfNeeded(cfirClass: CfirClassDeclaration) {
        val classMembersToResolve = cfirClass.declarations.filter(CfirDeclaration::isPartOfClassStructureElement)

        if (classMembersToResolve.isEmpty()) return
        val cfirClassDesignation = cfirClass.collectDesignation()
        val designationWithMembers = LLCfirClassSpecificMembersResolveTarget(
            cfirClassDesignation,
            classMembersToResolve,
        )

        designationWithMembers.resolve(CfirResolvePhase.BODY_RESOLVE)
    }
}
