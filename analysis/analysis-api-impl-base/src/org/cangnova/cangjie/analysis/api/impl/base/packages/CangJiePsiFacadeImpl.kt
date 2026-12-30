@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.api.impl.base.packages

import com.intellij.ide.projectView.ProjectView
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.util.Processor
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderFactory
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProviderFactory
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CaModuleProvider
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CangJiePsiFacade
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.packgae.AbstractCangJiePackage
import org.cangnova.cangjie.psi.packgae.CangJiePackage

/** 包 PSI 平台入口：源码和二进制文件统一经模块自己的 declaration/package provider 查询。 */
class CangJiePsiFacadeImpl(
    private val project: Project,
) : CangJiePsiFacade() {
    override fun findPackage(
        fqName: FqName,
        searchScope: GlobalSearchScope,
        organizationName: Name?,
    ): CangJiePackage? {
        if (!packageExists(fqName, searchScope, organizationName)) return null
        return PlatformPackage(PsiManager.getInstance(project), fqName, organizationName, searchScope, this)
    }

    override fun findPackage(
        fqName: FqName,
        searchScope: GlobalSearchScope,
    ): CangJiePackage? = findPackage(fqName, searchScope, null)

    override fun findPackage(fqName: FqName): CangJiePackage? = findPackage(fqName, GlobalSearchScope.allScope(project), null)

    override fun findPackage(fqName: String): CangJiePackage? = findPackage(FqName(fqName))

    /**
     * 轻量判定包是否存在，避免 `findPackage` 与高频 `PlatformPackage.isValid()` 反复全量物化所有模块的文件列表。
     *
     * 无 organization 约束时优先委托 [CangJiePackageProviderFactory]（O(1) 包名集合判定）；
     * 带 organization 约束或最小测试环境未注册 package provider 工厂时，按模块短路扫描。
     */
    private fun packageExists(
        fqName: FqName,
        scope: GlobalSearchScope,
        organization: Name?,
    ): Boolean {
        if (scope == GlobalSearchScope.EMPTY_SCOPE) return false
        if (organization == null) {
            val packageProviderFactory = project.getService(CangJiePackageProviderFactory::class.java)
            if (packageProviderFactory != null) {
                return packageProviderFactory.createPackageProvider(scope).doesPackageExist(fqName)
            }
        }
        val factory = CangJieDeclarationProviderFactory.getInstance(project)
        return CaModuleProvider.getInstance(project).allModules.any { module ->
            val moduleScope = scope.intersectWith(module.contentScope)
            if (moduleScope == GlobalSearchScope.EMPTY_SCOPE) return@any false
            val provider = factory.createDeclarationProvider(moduleScope, module)
            provider.getPackageFiles(fqName, organization, includeSubpackages = true).isNotEmpty()
        }
    }

    /** 包由自身和子包的实际文件共同建立，目录布局不参与包名推断。 */
    private fun packageFiles(
        fqName: FqName,
        scope: GlobalSearchScope,
        organization: Name?,
        includeSubpackages: Boolean = true,
    ): List<CjFile> {
        if (scope == GlobalSearchScope.EMPTY_SCOPE) return emptyList()
        val factory = CangJieDeclarationProviderFactory.getInstance(project)
        return CaModuleProvider
            .getInstance(project)
            .allModules
            .flatMap { module ->
                val moduleScope = scope.intersectWith(module.contentScope)
                if (moduleScope == GlobalSearchScope.EMPTY_SCOPE) return@flatMap emptyList()
                val provider = factory.createDeclarationProvider(moduleScope, module)
                provider.getPackageFiles(fqName, organization, includeSubpackages = includeSubpackages)
            }.distinct()
    }

    override fun processPackageDirectories(
        psiPackage: CangJiePackage,
        scope: GlobalSearchScope,
        consumer: Processor<in PsiDirectory>,
        includeLibrarySources: Boolean,
    ): Boolean {
        val packageScope = (psiPackage as PlatformPackage).searchScope.intersectWith(scope)
        val name = FqName(psiPackage.qualifiedName)
        val directories = linkedSetOf<PsiDirectory>()
        for (file in packageFiles(name, packageScope, psiPackage.organizationName)) {
            file.containingDirectory?.let(directories::add)
        }
        return directories.all { consumer.process(it) }
    }

    /** 真正的包目录容器；多根包保持聚合身份，导航不任意选择首个文件。 */
    private class PlatformPackage(
        manager: PsiManager,
        private val fqName: FqName,
        override val organizationName: Name?,
        val searchScope: GlobalSearchScope,
        private val packageFacade: CangJiePsiFacadeImpl,
    ) : AbstractCangJiePackage(manager, fqName.asString()) {
        override fun getPackageFiles(): Collection<CjFile> =
            packageFacade.packageFiles(fqName, searchScope, organizationName, includeSubpackages = false)

        override fun getAllDirectories(scope: GlobalSearchScope): MutableCollection<PsiDirectory> {
            val directories = linkedSetOf<PsiDirectory>()
            packageFacade.processPackageDirectories(
                this,
                scope,
                Processor {
                    directories += it
                    true
                },
                scope.isForceSearchingInLibrarySources,
            )
            return directories
        }

        override fun findPackage(qName: String): AbstractCangJiePackage? =
            packageFacade.findPackage(FqName(qName), searchScope, organizationName) as? AbstractCangJiePackage

        override fun isValid(): Boolean =
            !project.isDisposed &&
                packageFacade.packageExists(fqName, searchScope, organizationName)

        override fun canNavigate(): Boolean = super.canNavigate() || getPackageFiles().isNotEmpty()

        override fun navigate(requestFocus: Boolean) {
            val exactFiles = getPackageFiles()
            // 二进制库包（如 `std.collection` 对应单个 `.cjo`）没有按包名拆分的子目录，
            // 直接打开对应的反编译 `.cjo` 文件，比停留在公共 stdlib 根目录更准确。
            val singleCompiledFile = exactFiles.singleOrNull()?.takeIf { it.isCompiled }
            if (singleCompiledFile != null) {
                singleCompiledFile.navigate(requestFocus)
                return
            }

            // 源码包优先在 Project View 中定位精确属于当前包的目录，避免误选到子包目录；
            // 纯前缀祖先包再回退到聚合目录。
            val targetDirectory =
                exactFiles
                    .asSequence()
                    .mapNotNull { it.containingDirectory }
                    .firstOrNull()
                    ?: directories.firstOrNull()
            if (targetDirectory != null) {
                ProjectView.getInstance(project).selectPsiElement(targetDirectory, requestFocus)
                return
            }

            exactFiles.firstOrNull()?.navigate(requestFocus)
                ?: ProjectView.getInstance(project).selectPsiElement(this, requestFocus)
        }

        override fun equals(other: Any?): Boolean =
            other is PlatformPackage &&
                project == other.project && fqName == other.fqName && organizationName == other.organizationName &&
                searchScope == other.searchScope

        override fun hashCode(): Int = 31 * (31 * fqName.hashCode() + (organizationName?.hashCode() ?: 0)) + searchScope.hashCode()
    }
}
