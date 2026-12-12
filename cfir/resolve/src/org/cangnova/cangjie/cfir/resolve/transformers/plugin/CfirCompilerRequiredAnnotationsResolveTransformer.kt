package org.cangnova.cangjie.cfir.resolve.transformers.plugin

import org.cangnova.cangjie.annotations.BuiltInAnnotationKind
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolutionConfiguration
import org.cangnova.cangjie.cfir.resolve.SupertypeSupplier
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef

/**
 * 在共享 SUPER_TYPES 计算入口准备影响声明形状的注解身份。
 *
 * 仓颉没有插件生成声明阶段；eager、LL 与局部类均在保存父类型工作产品之前调用此 owner，
 * 使用各自真实文件/类型参数作用域，限定名与导入别名由类型解析器决议。
 */
internal class CfirCompilerRequiredAnnotationsResolveTransformer(
    session: CfirSession,
    supertypeSupplier: SupertypeSupplier,
) {
    private val annotationTransformer = CfirSpecificAnnotationResolveTransformer(session, supertypeSupplier)

    fun resolveAnnotations(
        declaration: CfirClassLikeDeclaration,
        configuration: CfirTypeResolutionConfiguration,
    ) {
        for (annotation in declaration.annotations.filterIsInstance<CfirAnnotationCall>()) {
            if (!isPotentiallyRequired(annotation, configuration)) continue
            annotationTransformer.transformAnnotationCall(annotation, configuration, compilerRequiredOnly = true)
        }
    }

    /** 拼写仅筛选候选；身份仍由共享解析器及精确 ClassId 发布。 */
    private fun isPotentiallyRequired(
        annotation: CfirAnnotationCall,
        configuration: CfirTypeResolutionConfiguration,
    ): Boolean {
        if (annotation.forcedCustom) return false
        val name =
            annotation.annotationSourceName
                ?: (annotation.typeRef as? CfirUserTypeRef)?.qualifier?.joinToString(".") { it.name.asString() }
                ?: return false
        val builtin = BuiltInAnnotationRegistry.resolveLanguageBuiltIn(name, false, annotation.sourceModuleName)
        if (builtin?.kind in REQUIRED_BUILTINS) return true
        if (BuiltInAnnotationRegistry.platformAnnotations.any { it.sourceName == name.substringAfterLast('.') }) return true
        return configuration.useSiteFile?.imports?.any {
            it.aliasName?.asString() == name &&
                BuiltInAnnotationRegistry.platformAnnotations.any { descriptor ->
                    descriptor.sourceName == it.importedFqName?.shortName()?.asString()
                }
        } == true
    }

    private companion object {
        val REQUIRED_BUILTINS =
            setOf(
                BuiltInAnnotationKind.JAVA,
                BuiltInAnnotationKind.JAVA_MIRROR,
                BuiltInAnnotationKind.JAVA_IMPL,
                BuiltInAnnotationKind.JAVA_HAS_DEFAULT,
                BuiltInAnnotationKind.OBJ_C_MIRROR,
                BuiltInAnnotationKind.OBJ_C_IMPL,
                BuiltInAnnotationKind.OBJ_C_INIT,
                BuiltInAnnotationKind.OBJ_C_OPTIONAL,
            )
    }
}
