package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirPlatformAnnotationClassIds
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.resolve.services.CfirResolvedImportBinding
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.visitors.CfirDefaultVisitorVoid
import org.cangnova.cangjie.name.ClassId

/**
 * IMPORTS 阶段已经产出的 binding 是本文件 import 可解析性的唯一事实来源。
 * 缺少 binding 是阶段契约错误，不能绕过宏导入、组织限定和重导出规则重新查询。
 */
context(context: CheckerContext)
internal fun hasResolvedTerminalImportTarget(
    import: CfirImport,
    importBindingsByImport: Map<CfirImport, CfirResolvedImportBinding>,
): Boolean =
    checkNotNull(importBindingsByImport[import]) {
        "Import bindings must be available before diagnostics: ${import.importedFqName}"
    }.targets.isNotEmpty()

/**
 * 识别平台 annotation 的稳定 class identity。
 *
 * `@!APILevel` / `@!Hide` 在没有声明 sidecar 的 source-only session 中可能没有
 * resolved typeRef，但它们仍然不是普通文本。这里仅接受官方固定 ClassId 对应的
 * 两个 provenance 名称；其它 custom annotation 不得通过短名进入 import 使用图。
 */
internal fun CfirAnnotation.platformAnnotationClassIdOrNull(): ClassId? {
    val resolvedClassId = annotationClassIdOrNull()
    if (resolvedClassId == CfirPlatformAnnotationClassIds.API_LEVEL ||
        resolvedClassId == CfirPlatformAnnotationClassIds.HIDE
    ) {
        return resolvedClassId
    }

    val call = this as? CfirAnnotationCall ?: return null
    if (!call.forcedCustom) return null
    // Raw PSI/LightTree may preserve the `!` marker in the source spelling
    // while the resolved annotation identity is still unavailable.  The
    // fallback is restricted to forced custom syntax and the two exact
    // imported ClassIds; it does not promote arbitrary short names.
    return when (call.annotationSourceName?.removePrefix("@")?.removePrefix("!")) {
        CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName.asString() -> {
            CfirPlatformAnnotationClassIds.API_LEVEL
        }

        CfirPlatformAnnotationClassIds.HIDE.shortClassName.asString() -> {
            CfirPlatformAnnotationClassIds.HIDE
        }

        else -> {
            null
        }
    }
}

/** 从已解析 annotation type 或 callee 读取 class identity，不读取短名作为一般事实。 */
internal fun CfirAnnotation.annotationClassIdOrNull(): ClassId? =
    (typeRef as? CfirResolvedTypeRef)?.coneType?.classId
        ?: (this as? CfirAnnotationCall)
            ?.calleeReference
            ?.let { it as? CfirResolvedNamedReference }
            ?.resolvedSymbol
            ?.let { it as? org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol<*> }
            ?.classId

/**
 * 判断一个 import 是否被 source-only 平台 annotation 使用。
 *
 * 只有 `ohos.labels.APILevel`/`Hide` 的完整目标可以命中；普通同名 custom annotation
 * 不会被该路径当成平台语义。
 */
internal fun CfirFile.hasPlatformAnnotationUsage(import: CfirImport): Boolean {
    val importedFqName = import.importedFqName ?: return false
    val targetNames =
        when {
            import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.API_LEVEL.packageFqName -> {
                setOf(
                    CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName,
                    CfirPlatformAnnotationClassIds.HIDE.shortClassName,
                )
            }

            !import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.API_LEVEL -> {
                setOf(CfirPlatformAnnotationClassIds.API_LEVEL.shortClassName)
            }

            !import.isAllUnder && importedFqName == CfirPlatformAnnotationClassIds.HIDE -> {
                setOf(CfirPlatformAnnotationClassIds.HIDE.shortClassName)
            }

            else -> {
                return false
            }
        }

    var found = false
    accept(
        object : CfirDefaultVisitorVoid() {
            override fun visitElement(element: CfirElement) {
                if (!found) element.acceptChildren(this)
            }

            override fun visitAnnotation(annotation: CfirAnnotation) {
                if (annotation.platformAnnotationClassIdOrNull()?.shortClassName in targetNames) {
                    found = true
                    return
                }
                super.visitAnnotation(annotation)
            }
        },
    )
    return found
}
