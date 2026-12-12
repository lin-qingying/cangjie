package org.cangnova.cangjie.cfir.resolve.transformers.plugin

import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.annotations.CangjieAnnotationIdentity
import org.cangnova.cangjie.annotations.CangjieAnnotationOrigin
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationResolveState
import org.cangnova.cangjie.cfir.expressions.resolveBuiltinAnnotationIdentity
import org.cangnova.cangjie.cfir.expressions.resolvePlatformAnnotationIdentity
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolutionConfiguration
import org.cangnova.cangjie.cfir.resolve.SupertypeSupplier
import org.cangnova.cangjie.cfir.resolve.transformers.CfirSpecificTypeResolverTransformer
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.coneTypeOrNull

/**
 * 编译器必需注解与普通 TYPES 共用的类型身份解析 owner。
 *
 * 早期解析只发布语言内置及真实平台类型身份；custom、错误类型仍由 TYPES 完成。
 * 此处不解析实参，也不推进宿主声明阶段。
 */
internal class CfirSpecificAnnotationResolveTransformer(
    session: CfirSession,
    requiredSupertypeSupplier: SupertypeSupplier = SupertypeSupplier.Default,
) {
    private val typeResolver = CfirSpecificTypeResolverTransformer(session)
    private val requiredTypeResolver =
        CfirSpecificTypeResolverTransformer(
            session,
            errorTypeAsResolved = false,
            resolveDeprecations = false,
            expandTypeAliases = false,
            supertypeSupplier = requiredSupertypeSupplier,
        )

    fun transformAnnotationCall(
        annotation: CfirAnnotationCall,
        configuration: CfirTypeResolutionConfiguration,
        compilerRequiredOnly: Boolean = false,
    ): CfirAnnotationCall {
        if (annotation.annotationResolveState != CfirAnnotationResolveState.UNRESOLVED) return annotation
        if (annotation.resolveBuiltinAnnotationIdentity() != null) return annotation

        val annotationConfiguration = configuration.copy(annotationTypeRef = annotation.typeRef)
        val resolvedTypeRef =
            if (compilerRequiredOnly) {
                requiredTypeResolver.resolveTypeRef(annotation.typeRef, annotationConfiguration)
            } else {
                typeResolver.transformTypeRef(annotation.typeRef, annotationConfiguration)
            }
        val classId = resolvedTypeRef.coneTypeOrNull?.classId
        val platform = classId?.asSingleFqName()?.let(BuiltInAnnotationRegistry::findPlatformAnnotation)
        if (compilerRequiredOnly && (platform == null || annotation.forcedCustom || resolvedTypeRef is CfirErrorTypeRef)) {
            return annotation
        }

        annotation.replaceAnnotationKind(null)
        annotation.replaceTypeRef(resolvedTypeRef)
        annotation.replaceAnnotationClassId(classId)
        if (annotation.resolvePlatformAnnotationIdentity()) return annotation
        val system = classId?.asSingleFqName()?.let(BuiltInAnnotationRegistry::findSystemAnnotation)
        annotation.replaceAnnotationOrigin(system?.origin ?: CangjieAnnotationOrigin.CUSTOM)
        annotation.replaceAnnotationIdentity(
            when {
                system != null -> CangjieAnnotationIdentity.SystemMacro(system.classFqName, system.sourceName)
                classId != null -> CangjieAnnotationIdentity.Custom(classId.asSingleFqName())
                else -> CangjieAnnotationIdentity.Unknown
            },
        )
        annotation.replaceAnnotationResolveState(
            if (resolvedTypeRef is CfirErrorTypeRef) CfirAnnotationResolveState.ERROR else CfirAnnotationResolveState.TYPE_RESOLVED,
        )
        return annotation
    }
}
