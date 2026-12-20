package org.cangnova.cangjie.analysis.api.platform.declarations

import com.intellij.psi.PsiManager
import com.intellij.psi.util.CachedValueProvider
import com.intellij.psi.util.CachedValuesManager
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.fileClasses.cangjieFileFacadeFqName
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjCallableDeclaration
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummary
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummaryProvider
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjNamed
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.stubs.elements.getAllPatternDeclarations
import org.cangnova.cangjie.utils.addIfNotNull
import java.util.Collections

/**
 * 基于单个 [CjFile] 的声明 provider。
 */
@CaPlatformInterface
class CangJieFileBasedDeclarationProvider private constructor(
    /**
     * 作为声明查询来源的仓颉文件。
     */
    private val initialCangJieFile: CjFile,
    /** 为当前 file PSI 返回稳定 package 身份的函数。 */
    private val packageFqNameProvider: (CjFile) -> FqName,
) : CangJieDeclarationProvider {
    /** 以源码 PSI package 声明作为 package 身份。 */
    constructor(cangjieFile: CjFile) : this(cangjieFile, { file -> file.packageFqName })

    /** 对 compiled/decompiled file 使用 binary index 已解析的 package 身份。 */
    constructor(cangjieFile: CjFile, packageFqName: FqName) : this(cangjieFile, { packageFqName })

    /**
     * 用于从 VirtualFile 恢复最新 PSI 的 PSI manager。
     */
    private val psiManager: PsiManager = PsiManager.getInstance(initialCangJieFile.project)

    /** 在 provider 创建的读访问中保存文件身份；后续查询不再读取旧 PSI 的属性。 */
    private val physicalFile = if (initialCangJieFile.isPhysical || initialCangJieFile.isCompiled) {
        checkNotNull(initialCangJieFile.virtualFile) { "Physical/compiled declaration-provider PSI must have a virtual file" }
    } else {
        null
    }

    /** 单文件 provider 的源码入口始终属于当前 FileViewProvider generation。 */
    val cangjieFile: CjFile get() = currentCangJieFile

    /**
     * 源码与 compiled PSI provider 都可能在 IDE 生命周期中被重建。
     *
     * declaration provider 不能长期持有第一次收集到的物理 PSI，
     * 否则后续再命中同一 VirtualFile 时就会落到 “different providers” 的陈旧 PSI。
     */
    private val currentCangJieFile: CjFile
        get() {
            val virtualFile = physicalFile ?: return initialCangJieFile.also {
                check(it.isValid) { "The non-physical declaration-provider source PSI is no longer valid" }
            }
            return checkNotNull(psiManager.findFile(virtualFile) as? CjFile) {
                "Cannot restore current CangJie PSI for ${virtualFile.path}"
            }
        }

    /**
     * 索引只包含当前文件代次的 PSI 声明与语法名称，不保存解析结果或其他文件的符号。
     * 缓存挂在每次恢复出的实际 PSI 文件上；文件修改时由平台失效，provider reload 后不会复用旧 PSI。
     */
    private fun declarationIndex(file: CjFile): FileDeclarationIndex =
        CachedValuesManager.getCachedValue(file) {
            CachedValueProvider.Result.create(FileDeclarationIndex(file.declarations), file)
        }

    /** 同名声明按源码顺序保留完整集合，不能以单个声明覆盖重载或重定义。 */
    private class FileDeclarationIndex(
        val declarations: List<CjDeclaration>,
    ) {
        val classLikeDeclarationsByName = namedDeclarations<CjClassLikeDeclaration> { it !is CjExtend }
        val classesByName = namedDeclarations<CjTypeStatement> { !it.isExtend() }
        val typeAliasesByName = namedDeclarations<CjTypeAlias>()
        val functionsByName = namedDeclarations<CjNamedFunction>()
        val propertiesByName = namedDeclarations<CjProperty>()
        val macrosByName = namedDeclarations<CjMacroDeclaration>()
        val extends: List<CjExtend> = Collections.unmodifiableList(declarations.filterIsInstance<CjExtend>())

        val patternBindingsByName: Map<Name, List<CjNamedPattern>> =
            indexByName(
                declarations
                    .filterIsInstance<CjPatternVariable>()
                    .flatMap { it.pattern.getAllPatternDeclarations() },
            )

        val callableNames: Set<Name> =
            buildSet {
                for (declaration in declarations) {
                    when (declaration) {
                        is CjPatternVariable -> {
                            declaration.pattern.getAllPatternDeclarations().mapNotNullTo(this) { it.nameAsName }
                        }

                        is CjCallableDeclaration -> {
                            addIfNotNull(declaration.nameAsName)
                        }
                    }
                }
            }

        /** 顶层枚举项只扫描本文件一次，避免每个 callable 查询都反向枚举整包分类器。 */
        val enumConstructorsByName: Map<Name, List<CjEnumConstructor>> =
            indexByName(declarations.filterIsInstance<CjEnum>().flatMap(CjEnum::constructor))

        private inline fun <reified D : CjNamedDeclaration> namedDeclarations(predicate: (D) -> Boolean = { true }): Map<Name, List<D>> =
            indexByName(declarations.filterIsInstance<D>().filter(predicate))

        /** 返回共享的只读查询结果，调用方不能通过集合修改缓存中的名称集合。 */
        private fun <D : CjNamed> indexByName(declarations: List<D>): Map<Name, List<D>> =
            Collections.unmodifiableMap(
                declarations
                    .mapNotNull { declaration -> declaration.nameAsName?.let { it to declaration } }
                    .groupBy({ it.first }, { it.second })
                    .mapValues { (_, values) -> Collections.unmodifiableList(values) },
            )
    }

    /** 获取编译文件的轻量顶层摘要，不触发完整 stub 构建与反序列化。 */
    private fun compiledTopLevelSummary(file: CjFile): CjCompiledTopLevelSummary? =
        (file as? CjCompiledTopLevelSummaryProvider)?.compiledTopLevelSummary()

    /**
     * 查找指定 class id 对应的首个类状声明。
     */
    override fun getClassLikeDeclarationByClassId(classId: ClassId): CjClassLikeDeclaration? {
        return getTopLevelClassLikes(classId) { classLikeDeclarationsByName }.firstOrNull()
    }

    /**
     * 查找指定 class id 对应的所有普通类声明，排除 extend。
     */
    override fun getAllClassesByClassId(classId: ClassId): Collection<CjTypeStatement> {
        // 仓颉 ClassId 只表示包名和顶层类型名，不承载嵌套声明路径。
        return getTopLevelClassLikes(classId) { classesByName }
    }

    /**
     * 查找指定 class id 对应的所有类型别名。
     */
    override fun getAllTypeAliasesByClassId(classId: ClassId): Collection<CjTypeAlias> {
        return getTopLevelClassLikes(classId) { typeAliasesByName }
    }

    /**
     * 获取当前文件所属包中所有顶层类状声明名称。
     */
    override fun getTopLevelCangJieClassLikeDeclarationNamesInPackage(packageFqName: FqName): Set<Name> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != packageFqName) return emptySet()
        compiledTopLevelSummary(file)?.let { return it.classLikeNames }
        return declarationIndex(file).classLikeDeclarationsByName.keys
    }

    /**
     * 获取指定 callable id 对应的顶层属性。
     */
    override fun getTopLevelProperties(callableId: CallableId): Collection<CjProperty> {
        return getTopLevelCallables(callableId) { propertiesByName }
    }

    override fun getTopLevelPatternBindings(callableId: CallableId): Collection<CjNamedPattern> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != callableId.packageName || callableId.classId != null) return emptyList()
        val summary = compiledTopLevelSummary(file)
        if (summary != null && callableId.callableName !in summary.callableNames) return emptyList()
        return declarationIndex(file).patternBindingsByName[callableId.callableName].orEmpty()
    }

    /**
     * 获取指定 callable id 对应的顶层函数。
     */
    override fun getTopLevelFunctions(callableId: CallableId): Collection<CjNamedFunction> {
        return getTopLevelCallables(callableId) { functionsByName }
    }

    /**
     * 获取指定 callable id 对应的顶层宏。
     */
    override fun getTopLevelMacros(callableId: CallableId): Collection<CjMacroDeclaration> {
        return getTopLevelCallables(callableId) { macrosByName }
    }

    override fun getTopLevelEnumConstructors(callableId: CallableId): Collection<CjEnumConstructor> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != callableId.packageName || callableId.classId != null) return emptyList()
        val summary = compiledTopLevelSummary(file)
        if (summary != null && callableId.callableName !in summary.enumConstructorNames) return emptyList()
        return declarationIndex(file).enumConstructorsByName[callableId.callableName].orEmpty()
    }

    override fun getTopLevelEnumConstructorNamesInPackage(packageFqName: FqName): Set<Name> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != packageFqName) return emptySet()
        compiledTopLevelSummary(file)?.let { return it.enumConstructorNames }
        return declarationIndex(file).enumConstructorsByName.keys
    }

    /**
     * 获取指定 callable id 对应顶层 callable 所在文件。
     */
    override fun getTopLevelCallableFiles(callableId: CallableId): Collection<CjFile> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != callableId.packageName) return emptyList()
        require(callableId.classId == null)
        val name = callableId.callableName
        compiledTopLevelSummary(file)?.let { summary ->
            return if (name in summary.callableNames) listOf(file) else emptyList()
        }
        val index = declarationIndex(file)
        // 模式容器没有单一名称，carrier 查找消费同一份具名叶子索引。
        return if (
            name in index.propertiesByName || name in index.functionsByName ||
            name in index.macrosByName || name in index.patternBindingsByName
        ) {
            listOf(file)
        } else {
            emptyList()
        }
    }

    /**
     * 获取当前文件中的顶层 extend 声明。
     */
    override fun getTopLevelExtends(): Collection<CjExtend> {
        val file = currentCangJieFile
        if (compiledTopLevelSummary(file)?.hasTopLevelExtends == false) return emptyList()
        return declarationIndex(file).extends
    }

    /**
     * 当前文件存在顶层 extend 时返回该文件。
     */
    override fun getTopLevelExtendFiles(): Collection<CjFile> {
        val file = currentCangJieFile
        compiledTopLevelSummary(file)?.let { summary ->
            return if (summary.hasTopLevelExtends) listOf(file) else emptyList()
        }
        return if (declarationIndex(file).extends.isNotEmpty()) listOf(file) else emptyList()
    }

    /**
     * 获取指定包中的顶层 callable 名称。
     *
     * 顶层 `const` / `let` 的 `CjPatternVariable` 没有单一 `nameAsName`；名称来自 pattern
     * 内的绑定声明。名称索引必须暴露这些绑定名，否则 `mayHaveTopLevelCallable` 会在
     * 符号查找前把包级常量/变量过滤掉。
     */
    override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != packageFqName) return emptySet()
        compiledTopLevelSummary(file)?.let { return it.callableNames }
        return declarationIndex(file).callableNames
    }

    /**
     * 按包名查找当前文件是否参与 facade。
     */
    override fun getPackageFiles(
        packageFqName: FqName,
        organizationName: Name?,
        includeSubpackages: Boolean,
    ): Collection<CjFile> {
        val file = currentCangJieFile
        val filePackage = packageFqNameProvider(file)
        if (filePackage != packageFqName && !(includeSubpackages && filePackage.startsWith(packageFqName))) return emptyList()
        if (organizationName != null && file.packageDirective?.organizationName != organizationName) return emptyList()
        return listOf(file)
    }

    override fun findFilesForFacadeByPackage(packageFqName: FqName): Collection<CjFile> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != packageFqName) {
            return emptyList()
        }

        return listOf(file)
    }

    /**
     * 按 facade 完整名查找当前文件。
     */
    override fun findFilesForFacade(facadeFqName: FqName): Collection<CjFile> {
        val file = currentCangJieFile
        if (file.cangjieFileFacadeFqName != facadeFqName) return emptyList()

        for (declaration in declarationIndex(file).declarations) {
            if (declaration !is CjClassLikeDeclaration) {
                return listOf(file)
            }
        }

        return emptyList()
    }

    /**
     * 单文件 provider 不提供额外内部 facade 文件。
     */
    override fun findInternalFilesForFacade(facadeFqName: FqName): Collection<CjFile> = emptyList()

    /**
     * 返回当前文件所属包名。
     */
    override fun computePackageNames(): Set<String> = setOf(packageFqNameProvider(currentCangJieFile).asString())

    /**
     * 单文件 provider 不区分 classifier 包名计算。
     */
    override val hasSpecificClassifierPackageNamesComputation: Boolean get() = false
    /**
     * 单文件 provider 不区分 callable 包名计算。
     */
    override val hasSpecificCallablePackageNamesComputation: Boolean get() = false


    /**
     * 获取指定 class id 对应的顶层类状声明，缺失目标名称时跳过完整 stub 构建。
     */
    private inline fun <D : CjNamed> getTopLevelClassLikes(
        classId: ClassId,
        select: FileDeclarationIndex.() -> Map<Name, List<D>>,
    ): Collection<D> {
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != classId.packageFqName) return emptyList()
        val summary = compiledTopLevelSummary(file)
        if (summary != null && classId.shortClassName !in summary.classLikeNames) return emptyList()
        return declarationIndex(file).select()[classId.shortClassName].orEmpty()
    }

    /**
     * 获取指定 callable id 对应的顶层 callable 声明，缺失目标名称时跳过完整 stub 构建。
     */
    private inline fun <D : CjCallableDeclaration> getTopLevelCallables(
        callableId: CallableId,
        select: FileDeclarationIndex.() -> Map<Name, List<D>>,
    ): Collection<D> {
        require(callableId.classId == null)
        val file = currentCangJieFile
        if (packageFqNameProvider(file) != callableId.packageName) return emptyList()
        val summary = compiledTopLevelSummary(file)
        if (summary != null && callableId.callableName !in summary.callableNames) return emptyList()
        return declarationIndex(file).select()[callableId.callableName].orEmpty()
    }
}
