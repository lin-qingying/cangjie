@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaExperimentalApi::class,
    org.cangnova.cangjie.analysis.api.CaPlatformInterface::class,
)

package org.cangnova.cangjie.analysis.low.level.api.cfir.providers

import com.intellij.psi.PsiFile
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileModule
import org.cangnova.cangjie.analysis.api.projectStructure.CaDanglingFileResolutionMode
import org.cangnova.cangjie.analysis.api.projectStructure.copyOrigin
import org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirResolvableModuleSession
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.baseDanglingFileContextFile
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjCodeFragment
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.source.psi
import java.util.Collections
import java.util.IdentityHashMap

/**
 * dangling session 的上下文源码 extend 视图。
 *
 * PREFER_SELF 的整文件副本代表原文件；被替代文件不能再次贡献 peer，其他文件和库仍可见。
 * 替代关系固定于当前 session，所有查询共享同一文件身份判据，共享依赖索引保持原样。
 * Kotlin 没有 extend provider；此处落实其 isAnalyzedInPlaceOf 的文件替代语义。
 */
internal class LLCfirDanglingFileDependenciesExtendProvider(
    private val delegate: CfirExtendProvider,
    private val dependencySession: LLCfirResolvableModuleSession,
    private val replacedFiles: Set<PsiFile>,
) : CfirExtendProvider {
    override val modificationCount: Long
        get() = delegate.modificationCount

    override fun getAllExtends(): List<CfirExtend> = delegate.getAllExtends().filter(::isVisible)

    override fun getExtendsForTarget(targetKey: CfirExtendTargetKey): List<CfirExtend> =
        delegate.getExtendsForTarget(targetKey).filter(::isVisible)

    override fun getExtendsForTarget(
        targetKey: CfirExtendTargetKey,
        packageFqName: FqName,
    ): List<CfirExtend> = delegate.getExtendsForTarget(targetKey, packageFqName).filter(::isVisible)

    override fun getCjmpMatchingExtends(
        target: CfirExtend,
        packageFqName: FqName,
    ): List<CfirExtend> = delegate.getCjmpMatchingExtends(target, packageFqName).filter(::isVisible)

    override fun getExtendsForClass(classId: ClassId): List<CfirExtend> = delegate.getExtendsForClass(classId).filter(::isVisible)

    override fun getExtendsInPackage(packageFqName: FqName): List<CfirExtend> =
        delegate.getExtendsInPackage(packageFqName).filter(::isVisible)

    override fun getExtendsForBuiltinType(kind: PrimitiveTypeKind): List<CfirExtend> =
        delegate.getExtendsForBuiltinType(kind).filter(::isVisible)

    override fun getExtendByStructuralKey(key: String): CfirExtend? = delegate.getExtendByStructuralKey(key)?.takeIf(::isVisible)

    override fun getContainingExtend(symbol: CfirCallableSymbol<*>): CfirExtend? = delegate.getContainingExtend(symbol)?.takeIf(::isVisible)

    override fun getPackageFqName(extend: CfirExtend): FqName? {
        val packageName = delegate.getPackageFqName(extend) ?: return null
        return packageName.takeIf { isVisible(extend) }
    }

    override fun getContainingFile(extend: CfirExtend): CfirFile? {
        val file = delegate.getContainingFile(extend) ?: return null
        return file.takeIf { isVisible(extend) }
    }

    /** 二进制没有原始编辑文件；源码候选必须以其实际文件根完成同代映射，不能按宏叶子认领文件。 */
    private fun isVisible(extend: CfirExtend): Boolean {
        if (!extend.origin.fromSource) return true
        val file = checkNotNull(delegate.getContainingFile(extend)) { "A source extend must retain its actual declaration file." }
        val source = checkNotNull(file.source)
        val originFile =
            checkNotNull(
                dependencySession.moduleComponents.cache
                    .originalSource(source)
                    ?.psi as? CjFile,
            ) {
                "A source extend dependency must identify its current original file."
            }
        return originFile.copyRoot !in replacedFiles
    }

    companion object {
        /** 仅真实副本替代上下文中的整文件；普通 analysis context 和代码片段不删除上下文源码。 */
        fun replacedFiles(
            module: CaDanglingFileModule,
            projectStructureProvider: CangJieProjectStructureProvider,
        ): Set<PsiFile> {
            if (module.resolutionMode != CaDanglingFileResolutionMode.PREFER_SELF) return emptySet()
            val originals = Collections.newSetFromMap(IdentityHashMap<PsiFile, Boolean>())
            for (file in module.files) {
                if (file.copyOrigin == null) return emptySet()
                val original = file.copyRoot
                if (file is CjCodeFragment || original is CjCodeFragment) return emptySet()
                val contextFile = file.baseDanglingFileContextFile ?: return emptySet()
                if (projectStructureProvider.getModule(contextFile, null) != module.contextModule) return emptySet()
                originals.add(original)
            }
            return Collections.unmodifiableSet(originals)
        }

        /** 副本链和普通上下文链具有不同含义；此处只取得被副本实际代表的文件。 */
        private val PsiFile.copyRoot: PsiFile
            get() = generateSequence(this) { it.copyOrigin }.last()
    }
}
