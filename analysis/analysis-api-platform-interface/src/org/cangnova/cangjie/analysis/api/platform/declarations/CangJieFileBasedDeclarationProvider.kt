package org.cangnova.cangjie.analysis.api.platform.declarations

import com.intellij.psi.PsiElement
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
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDeclarationContainer
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.stubs.elements.getAllPatternDeclarations
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.utils.addIfNotNull
import org.cangnova.cangjie.utils.yieldIfNotNull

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
     * compiled `.cjo` 的 package 判断必须绑定到当前 live PSI。
     *
     * `CjFile.packageFqName` 本身已经优先走 green stub，
     * 这里只需要避免继续读取陈旧 PSI，不能再强制 `calcStubTree()`。
     */
    private val filePackageFqName: FqName
        get() {
            val file = currentCangJieFile
            return packageFqNameProvider(file)
        }

    /**
     * 索引只包含当前文件代次的 PSI 声明与语法名称，不保存解析结果或其他文件的符号。
     * 缓存挂在每次恢复出的实际 PSI 文件上；文件修改时由平台失效，provider reload 后不会复用旧 PSI。
     */
    private val declarationIndex: FileDeclarationIndex
        get() {
            val file = currentCangJieFile
            return CachedValuesManager.getCachedValue(file) {
                CachedValueProvider.Result.create(FileDeclarationIndex(file.declarations), file)
            }
        }

    /** 同名声明按源码顺序保留完整集合，不能以单个声明覆盖重载或重定义。 */
    private class FileDeclarationIndex(
        val declarations: List<CjDeclaration>,
    ) {
        val declarationsByName: Map<Name, List<CjNamedDeclaration>> =
            declarations
                .filterIsInstance<CjNamedDeclaration>()
                .mapNotNull { declaration -> declaration.nameAsName?.let { it to declaration } }
                .groupBy({ it.first }, { it.second })

        /** 顶层枚举项只扫描本文件一次，避免每个 callable 查询都反向枚举整包分类器。 */
        val enumConstructorsByName: Map<Name, List<CjEnumConstructor>> =
            declarations
                .filterIsInstance<CjEnum>()
                .flatMap(CjEnum::constructor)
                .mapNotNull { constructor -> constructor.nameAsName?.let { it to constructor } }
                .groupBy({ it.first }, { it.second })
    }

    /**
     * 当前文件的顶层声明序列。
     */
    private val topLevelDeclarations: Sequence<CjDeclaration>
        get() = declarationIndex.declarations.asSequence()

    /**
     * 查找指定 class id 对应的首个类状声明。
     */
    override fun getClassLikeDeclarationByClassId(classId: ClassId): CjClassLikeDeclaration? {
        return getClassLikeDeclarationsByClassId(classId).firstOrNull()
    }

    /**
     * 查找指定 class id 对应的所有普通类声明，排除 extend。
     */
    override fun getAllClassesByClassId(classId: ClassId): Collection<CjTypeStatement> {
        return getClassLikeDeclarationsByClassId(classId)
            .filterIsInstance<CjTypeStatement>()
            .filterNot(CjTypeStatement::isExtend)
            .toList()
    }

    /**
     * 递归查找指定 class id 对应的类状声明序列。
     */
    private fun getClassLikeDeclarationsByClassId(classId: ClassId): Sequence<CjClassLikeDeclaration> {
        if (filePackageFqName != classId.packageFqName) {
            return emptySequence()
        }

        data class Task(val chunks: List<Name>, val element: PsiElement)

        return sequence {
            /**
             * 待处理的相对类名片段与 PSI 元素队列。
             */
            val tasks = ArrayDeque<Task>()

            /**
             * 从 class id 中拆出的相对类名片段。
             */
            val startingChunks = classId.relativeClassName.pathSegments()
            for (declaration in declarationIndex.declarationsByName[startingChunks.first()].orEmpty()) {
                tasks.addLast(Task(startingChunks, declaration))
            }

            tasks += Task(startingChunks, currentCangJieFile)

            while (!tasks.isEmpty()) {
                val (chunks, element) = tasks.removeFirst()
                assert(chunks.isNotEmpty())

                if (element !is CjNamedDeclaration || element.nameAsName != chunks[0]) {
                    continue
                }

                if (chunks.size == 1) {
                    yieldIfNotNull((element as? CjClassLikeDeclaration)?.takeUnless { it is CjExtend })
                    continue
                }

                if (element is CjDeclarationContainer) {
                    val newChunks = chunks.subList(1, chunks.size)
                    for (child in element.declarations) {
                        tasks.addLast(Task(newChunks, child))
                    }
                }
            }
        }
    }

    /**
     * 查找指定 class id 对应的所有类型别名。
     */
    override fun getAllTypeAliasesByClassId(classId: ClassId): Collection<CjTypeAlias> {
        return getClassLikeDeclarationsByClassId(classId).filterIsInstance<CjTypeAlias>().toList()
    }

    /**
     * 获取当前文件所属包中所有顶层类状声明名称。
     */
    override fun getTopLevelCangJieClassLikeDeclarationNamesInPackage(packageFqName: FqName): Set<Name> {
        return getTopLevelDeclarationNames<CjClassLikeDeclaration>(packageFqName) { declaration ->
            declaration !is CjExtend
        }
    }

    /**
     * 获取指定 callable id 对应的顶层属性。
     */
    override fun getTopLevelProperties(callableId: CallableId): Collection<CjProperty> {
        return getTopLevelCallables(callableId)
    }

    override fun getTopLevelPatternBindings(callableId: CallableId): Collection<CjNamedPattern> {
        if (filePackageFqName != callableId.packageName || callableId.classId != null) return emptyList()
        return topLevelDeclarations.filterIsInstance<CjPatternVariable>()
            .flatMap { it.pattern.getAllPatternDeclarations() }
            .filterIsInstance<CjNamedPattern>()
            .filter { it.nameAsName == callableId.callableName }
            .toList()
    }

    /**
     * 获取指定 callable id 对应的顶层函数。
     */
    override fun getTopLevelFunctions(callableId: CallableId): Collection<CjNamedFunction> {
        return getTopLevelCallables(callableId)
    }

    /**
     * 获取指定 callable id 对应的顶层宏。
     */
    override fun getTopLevelMacros(callableId: CallableId): Collection<CjMacroDeclaration> {
        return getTopLevelCallables(callableId)
    }

    override fun getTopLevelEnumConstructors(callableId: CallableId): Collection<CjEnumConstructor> {
        if (filePackageFqName != callableId.packageName || callableId.classId != null) return emptyList()
        return declarationIndex.enumConstructorsByName[callableId.callableName].orEmpty()
    }

    override fun getTopLevelEnumConstructorNamesInPackage(packageFqName: FqName): Set<Name> {
        if (filePackageFqName != packageFqName) return emptySet()
        return declarationIndex.enumConstructorsByName.keys
    }

    /**
     * 获取指定 callable id 对应顶层 callable 所在文件。
     */
    override fun getTopLevelCallableFiles(callableId: CallableId): Collection<CjFile> {
        if (filePackageFqName != callableId.packageName) return emptyList()
        return buildSet {
            getTopLevelProperties(callableId).mapTo(this) { it.containingCjFile }
            getTopLevelFunctions(callableId).mapTo(this) { it.containingCjFile }
            getTopLevelMacros(callableId).mapTo(this) { it.containingCjFile }
            /*
             * 仓颉顶层 `const` / `let` 在 PSI 中是 CjPatternVariable，不是 property/function。
             * 它们同样进入包级 callable 索引，因此文件级查找也必须返回其 carrier 文件，
             * 否则跨文件引用包级常量/变量时会在文件索引阶段就被误判为不存在。
             */
            addAll(getTopLevelPatternVariableFiles(callableId))
        }
    }

    /**
     * 获取指定 callable id 对应的顶层模式变量声明所在的文件。
     *
     * [CjPatternVariable] 自身没有单一名称，名称位于 pattern 的绑定声明中；因此不能复用
     * 按 `nameAsName` 过滤的通用 callable 查找。
     */
    private fun getTopLevelPatternVariableFiles(callableId: CallableId): Collection<CjFile> {
        if (filePackageFqName != callableId.packageName) return emptyList()
        return topLevelDeclarations
            .filterIsInstance<CjPatternVariable>()
            .filter { variable ->
                variable.pattern.getAllPatternDeclarations().any { pattern -> pattern.nameAsName == callableId.callableName }
            }
            .map { it.containingCjFile }
            .distinct()
            .toList()
    }

    /**
     * 获取当前文件中的顶层 extend 声明。
     */
    override fun getTopLevelExtends(): Collection<CjExtend> {
        return topLevelDeclarations.filterIsInstance<CjExtend>().toList()
    }

    /**
     * 当前文件存在顶层 extend 时返回该文件。
     */
    override fun getTopLevelExtendFiles(): Collection<CjFile> {
        return if (getTopLevelExtends().isNotEmpty()) listOf(currentCangJieFile) else emptyList()
    }

    /**
     * 获取指定包中的顶层 callable 名称。
     *
     * 顶层 `const` / `let` 的 `CjPatternVariable` 没有单一 `nameAsName`；名称来自 pattern
     * 内的绑定声明。名称索引必须暴露这些绑定名，否则 `mayHaveTopLevelCallable` 会在
     * 符号查找前把包级常量/变量过滤掉。
     */
    override fun getTopLevelCallableNamesInPackage(packageFqName: FqName): Set<Name> {
        if (filePackageFqName != packageFqName) {
            return emptySet()
        }

        return buildSet {
            for (declaration in topLevelDeclarations) {
                when (declaration) {
                    is CjPatternVariable ->
                        declaration.pattern.getAllPatternDeclarations().mapNotNullTo(this) { it.nameAsName }

                    is CjCallableDeclaration -> addIfNotNull(declaration.nameAsName)
                }
            }
        }
    }

    /**
     * 按包名查找当前文件是否参与 facade。
     */
    override fun getPackageFiles(packageFqName: FqName, organizationName: Name?, includeSubpackages: Boolean): Collection<CjFile> {
        if (filePackageFqName != packageFqName && !(includeSubpackages && filePackageFqName.startsWith(packageFqName))) return emptyList()
        val file = currentCangJieFile
        if (organizationName != null && file.packageDirective?.organizationName != organizationName) return emptyList()
        return listOf(file)
    }

    override fun findFilesForFacadeByPackage(packageFqName: FqName): Collection<CjFile> {
        if (filePackageFqName != packageFqName) {
            return emptyList()
        }

        return listOf(currentCangJieFile)
    }

    /**
     * 按 facade 完整名查找当前文件。
     */
    override fun findFilesForFacade(facadeFqName: FqName): Collection<CjFile> {
        val file = currentCangJieFile
        if (file.cangjieFileFacadeFqName != facadeFqName) return emptyList()

        for (declaration in topLevelDeclarations) {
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
    override fun computePackageNames(): Set<String> = setOf(filePackageFqName.asString())

    /**
     * 单文件 provider 不区分 classifier 包名计算。
     */
    override val hasSpecificClassifierPackageNamesComputation: Boolean get() = false
    /**
     * 单文件 provider 不区分 callable 包名计算。
     */
    override val hasSpecificCallablePackageNamesComputation: Boolean get() = false


    /**
     * 获取指定 callable id 对应的顶层 callable 声明。
     */
    private inline fun <reified T : CjCallableDeclaration> getTopLevelCallables(callableId: CallableId): Collection<T> {
        require(callableId.classId == null)
        return getTopLevelDeclarations(callableId.packageName, callableId.callableName)
    }

    /**
     * 获取指定包名和名称对应的顶层命名声明。
     */
    private inline fun <reified T : CjNamedDeclaration> getTopLevelDeclarations(
        packageFqName: FqName,
        name: Name
    ): Collection<T> {
        if (filePackageFqName != packageFqName) {
            return emptyList()
        }

        return declarationIndex.declarationsByName[name].orEmpty().filterIsInstance<T>()
    }

    /**
     * 获取指定包中满足 [predicate] 的顶层命名声明名称。
     */
    private inline fun <reified T : CjNamedDeclaration> getTopLevelDeclarationNames(
        packageFqName: FqName,
        predicate: (T) -> Boolean = { true },
    ): Set<Name> {
        if (filePackageFqName != packageFqName) {
            return emptySet()
        }

        return buildSet {
            for ((name, declarations) in declarationIndex.declarationsByName) {
                if (declarations.any { it is T && predicate(it) }) {
                    add(name)
                }
            }
        }
    }
}
