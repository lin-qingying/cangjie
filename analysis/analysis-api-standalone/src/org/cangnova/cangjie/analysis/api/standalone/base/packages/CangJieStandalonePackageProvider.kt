@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.api.standalone.base.packages

import com.intellij.openapi.project.Project
import com.intellij.psi.search.GlobalSearchScope
import org.cangnova.cangjie.analysis.api.decompiled.CaDecompiledBinaryIndex
import org.cangnova.cangjie.analysis.api.platform.packages.CangJieCompositePackageProvider
import org.cangnova.cangjie.analysis.api.platform.packages.CangJieEmptyPackageProvider
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProvider
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProviderFactory
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProviderMerger
import org.cangnova.cangjie.analysis.api.standalone.base.declarations.CangJieStandaloneSourceFileCollector
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaLibraryModule
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name

/**
 * Standalone 平台的包 provider 工厂。
 *
 * 对齐 Kotlin `KotlinStandalonePackageProviderFactory` 的框架职责：
 * 工厂同时合并：
 * 1. source-like 文件的包事实；
 * 2. binary library roots 直接可读的包事实。
 */
class CangJieStandalonePackageProviderFactory(
    project: Project,
) : CangJiePackageProviderFactory {
    /**
     * 提供模块结构和 decompiled binary index 的 standalone project。
     */
    private val project = project

    /**
     * 用于从 source roots 和 library roots 收集包事实的文件收集器。
     */
    private val fileCollector = CangJieStandaloneSourceFileCollector(project)

    /**
     * 为指定搜索作用域创建 package provider。
     */
    override fun createPackageProvider(searchScope: GlobalSearchScope): CangJiePackageProvider {
        val packageNames = buildSet {
            // 源码包索引只读取真实文件头。green stub 在未加载源码上会构建整树，
            // 仓颉的正文局部模式也有 stub，不能为查询包名遍历所有方法体。
            fileCollector.collect(searchScope).mapTo(this) { it.packageFqNameByTree }
            addAll(collectBuiltinsPackageNames(searchScope))
            addAll(collectLibraryPackageNames(searchScope))
        }
        if (packageNames.isEmpty()) return CangJieEmptyPackageProvider

        return CangJieStandalonePackageProvider(packageNames)
    }

    /**
     * 从应用级 builtins virtual-file provider 建立内建包索引。
     *
     * builtins `.cjo` 文件不属于 standalone project 的 source/library roots，且测试宿主可能不会
     * 将 `CaBuiltinsModule` 放入 `CaModuleProvider.allModules`；包事实因此直接从 binary header 读取。
     */
    private fun collectBuiltinsPackageNames(searchScope: GlobalSearchScope): Set<FqName> {
        return CaDecompiledBinaryIndex.getInstance(project).getBuiltinsPackages(searchScope).keys
    }

    /**
     * 对齐 Kotlin standalone package provider 对 binary libraries 的处理：
     * package existence 只需要 package facts，必须取自 binary index 已解析的 header，
     * 不能退回到 decompiled PSI / source-file collector。
     */
    private fun collectLibraryPackageNames(searchScope: GlobalSearchScope): Set<FqName> {
        val binaryIndex = CaDecompiledBinaryIndex.getInstance(project)
        return buildSet {
            CaModuleProvider.getInstance(project).allModules
                .filterIsInstance<CaLibraryModule>()
                .forEach { libraryModule ->
                    // 只有已索引的 `.cjo` 才有 header 包名；库内 stub-origin 源文件的包名来自自身 PSI。
                    fileCollector.collectFromRoots(libraryModule.binaryRoots, searchScope)
                        .filterNot { file -> file.virtualFile?.let { binaryIndex.isIndexedLibraryBinary(libraryModule, it) } == true }
                        .mapTo(this) { it.packageFqNameByTree }

                    addAll(binaryIndex.getLibraryPackages(libraryModule, searchScope).keys)
                }
        }
    }
}

/**
 * Standalone 平台的包 provider 合并器。
 */
class CangJieStandalonePackageProviderMerger : CangJiePackageProviderMerger {
    /**
     * 将多个 package provider 合并为组合 provider。
     */
    override fun merge(providers: List<CangJiePackageProvider>): CangJiePackageProvider {
        return CangJieCompositePackageProvider.create(providers)
    }
}

/**
 * 基于已知包名集合的 standalone package provider。
 */
private class CangJieStandalonePackageProvider(
    packageNames: Set<FqName>,
) : CangJiePackageProvider {
    /**
     * 包到直接子包名的映射。
     */
    private val packageToSubpackages: Map<FqName, Set<Name>> = buildPackageToSubpackages(packageNames)

    /**
     * 判断指定包是否存在。
     */
    override fun doesPackageExist(packageFqName: FqName): Boolean {
        return packageFqName.isRoot || packageFqName in packageToSubpackages
    }

    /**
     * 返回指定包的直接子包短名集合。
     */
    override fun getSubpackageNames(packageFqName: FqName): Set<Name> {
        return packageToSubpackages[packageFqName].orEmpty()
    }

    /**
     * 从完整包名集合构建父包到直接子包的索引。
     */
    private fun buildPackageToSubpackages(packageNames: Set<FqName>): Map<FqName, Set<Name>> {
        val packages = linkedMapOf<FqName, MutableSet<Name>>()
        for (packageName in packageNames) {
            var currentPackage = FqName.ROOT
            for (subpackage in packageName.pathSegments()) {
                packages.getOrPut(currentPackage, ::linkedSetOf).add(subpackage)
                currentPackage = currentPackage.child(subpackage)
            }
            packages.computeIfAbsent(currentPackage) { linkedSetOf() }
        }
        return packages
    }
}
