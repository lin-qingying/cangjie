package org.cangnova.cangjie.cfir.resolve.services

import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.resolve.providers.CfirImportNamespaceContext
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.providers.symbolProviderOrNull
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.importBindingStore
import org.cangnova.cangjie.cfir.session.importBindingStoreOrNull
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName

/**
 * 判断 [classId] 是否通过当前包、显式 import 或语言默认 import 在 [CfirFile] 中名字可达。
 *
 * 本服务只读取 owner session 在 IMPORTS 阶段建立的文件 binding，以及当前 session 的默认 binding。
 * 缺失 binding 是阶段契约错误，不能退回
 * `DefaultImportsProvider` 或 symbol provider 现场回放，否则 extend、类型与调用解析会形成
 * 不同的导入语义。
 */
fun CfirFile.isClassIdReachableByImports(
    session: CfirSession,
    classId: ClassId,
): Boolean {
    if (classId.packageFqName == packageDirective.packageFqName) return true

    val store = session.importBindingStore
    return sequenceOf(
        requireImportBindings().imports,
        store.requireDefaultImportBindings(CfirDefaultImportPriority.HIGH),
        store.requireDefaultImportBindings(CfirDefaultImportPriority.LOW),
    ).flatten().any { binding -> binding.reachesClassId(session, classId) }
}

/** 判断单条已解析 binding 是否把 [classId] 暴露给当前文件。 */
fun CfirResolvedImportBinding.reachesClassId(session: CfirSession, classId: ClassId): Boolean = targets.any { target ->
    when (target) {
        is CfirResolvedImportTarget.ClassLike ->
            target.classId == classId && target.resolveSymbols(session.symbolProvider).isNotEmpty()
        is CfirResolvedImportTarget.Package -> {
            (target.organizationName == null && target.fqName == classId.packageFqName) || session.symbolProvider
                .getImportNamespace(CfirImportNamespaceContext(target.fqName, target.organizationName))
                .classifiers(classId.shortClassName).any { it.classId == classId }
        }
        is CfirResolvedImportTarget.Callable -> false
    }
}

/**
 * 从当前文件的已解析导入与会话默认导入绑定中收集直接引用的包集合。
 *
 * 与 [isClassIdReachableByImports] 共享同一 `CfirImportBindingStore` 契约，不硬编码任何包名。
 */
fun CfirFile.collectDirectImportedPackageFqNames(
    session: CfirSession,
    includeDefaultImports: Boolean = true,
): Set<FqName> =
    buildSet {
        importBindingsOrNull()?.imports.orEmpty().forEach { binding ->
            addImportedPackagesFromBinding(binding)
        }
        if (includeDefaultImports) {
            val store = session.importBindingStoreOrNull
            if (store != null) {
                CfirDefaultImportPriority.entries.forEach { priority ->
                    store.getDefaultImportBindings(priority).orEmpty().forEach { binding ->
                        addImportedPackagesFromBinding(binding)
                    }
                }
            }
        }
    }

/**
 * 收集当前文件在导入依赖图上可达的全部导入包闭包（对应官方 `ImportManager::GetAllDependentPackageNames`）。
 *
 * 起点完全来自当前文件与会话的 `CfirImportBindingStore`，传递边由
 * [org.cangnova.cangjie.cfir.resolve.providers.CfirSymbolProvider.getImportedPackageDependencies] 统一提供，
 * 源码包与二进制 `.cjo` 包遵循同一遍历协议。
 */
fun CfirFile.collectImportedPackageFqNames(session: CfirSession): Set<FqName> {
    val visited = linkedSetOf<FqName>()
    val queue = ArrayDeque<FqName>()
    for (direct in collectDirectImportedPackageFqNames(session, includeDefaultImports = true)) {
        if (visited.add(direct)) {
            queue.addLast(direct)
        }
    }
    val provider = session.symbolProviderOrNull ?: return visited
    while (queue.isNotEmpty()) {
        val current = queue.removeFirst()
        for (dependency in provider.getImportedPackageDependencies(current)) {
            if (visited.add(dependency)) {
                queue.addLast(dependency)
            }
        }
    }
    return visited
}

private fun MutableSet<FqName>.addImportedPackagesFromBinding(binding: CfirResolvedImportBinding) {
    binding.targets.forEach { target ->
        when (target) {
            is CfirResolvedImportTarget.Package -> {
                add(target.fqName)
            }

            is CfirResolvedImportTarget.ClassLike -> {
                add(target.packageFqName)
                add(target.classId.packageFqName)
            }

            is CfirResolvedImportTarget.Callable -> {
                add(target.packageFqName)
            }
        }
    }
}
