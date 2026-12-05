

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

@file:Suppress("DuplicatedCode", "unused")

package org.cangnova.cangjie.cfir.declarations.builder

import org.cangnova.cangjie.CjSourceFile
import org.cangnova.cangjie.cfir.CfirContentSource
import org.cangnova.cangjie.cfir.CfirFeaturesDirective
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.builder.CfirBuilderDsl
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirPackageDirective
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.impl.CfirFileImpl
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.session.CfirConditionalCompilationFailure
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.toMutableOrEmpty
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.CjSourceFileLinesMapping
import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.InvocationKind
import kotlin.contracts.contract

@CfirBuilderDsl
class CfirFileBuilder {
    var source: CjSourceElement? = null
    lateinit var moduleData: CfirModuleData
    lateinit var resolvePhase: CfirResolvePhase
    var contentSource: CfirContentSource = CfirContentSource.Owned
    val annotations: MutableList<CfirAnnotation> = mutableListOf()
    lateinit var origin: CfirDeclarationOrigin
    lateinit var attributes: CfirDeclarationAttributes
    lateinit var symbol: CfirFileSymbol
    lateinit var name: String
    var sourceFile: CjSourceFile? = null
    var featuresDirective: CfirFeaturesDirective? = null
    lateinit var packageDirective: CfirPackageDirective
    val imports: MutableList<CfirImport> = mutableListOf()
    var sourceFileLinesMapping: CjSourceFileLinesMapping? = null
    val conditionalCompilationFailures: MutableList<CfirConditionalCompilationFailure> = mutableListOf()
    val declarations: MutableList<CfirDeclaration> = mutableListOf()

    @OptIn(CfirImplementationDetail::class)
    fun build(): CfirFile {
        return CfirFileImpl(
            source,
            moduleData,
            resolvePhase,
            contentSource,
            annotations.toMutableOrEmpty(),
            origin,
            attributes,
            symbol,
            name,
            sourceFile,
            featuresDirective,
            packageDirective,
            imports,
            sourceFileLinesMapping,
            conditionalCompilationFailures,
            declarations,
        )
    }

}

@OptIn(ExperimentalContracts::class)
inline fun buildFile(init: CfirFileBuilder.() -> Unit): CfirFile {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    return CfirFileBuilder().apply(init).build()
}

@OptIn(ExperimentalContracts::class)
inline fun buildFileCopy(original: CfirFile, init: CfirFileBuilder.() -> Unit): CfirFile {
    contract {
        callsInPlace(init, InvocationKind.EXACTLY_ONCE)
    }
    val copyBuilder = CfirFileBuilder()
    copyBuilder.source = original.source
    copyBuilder.moduleData = original.moduleData
    copyBuilder.resolvePhase = original.resolvePhase
    copyBuilder.annotations.addAll(original.annotations)
    copyBuilder.origin = original.origin
    copyBuilder.attributes = original.attributes.copy()
    copyBuilder.name = original.name
    copyBuilder.sourceFile = original.sourceFile
    copyBuilder.featuresDirective = original.featuresDirective
    copyBuilder.packageDirective = original.packageDirective
    copyBuilder.imports.addAll(original.imports)
    copyBuilder.sourceFileLinesMapping = original.sourceFileLinesMapping
    copyBuilder.conditionalCompilationFailures.addAll(original.conditionalCompilationFailures)
    copyBuilder.declarations.addAll(original.declarations)
    return copyBuilder.apply(init).build()
}
