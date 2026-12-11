package org.cangnova.cangjie.cfir.serialization.cjo

import PackageFormat.AliasInfo
import PackageFormat.CompositeTyInfo
import PackageFormat.DeclKind
import PackageFormat.Package
import PackageFormat.TypeKind
import org.cangnova.cangjie.cfir.serialization.CjoConstants
import org.cangnova.cangjie.cfir.session.services.CfirExtendTargetKey
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap

/**
 * `.cjo` 搜索路径配置。
 *
 * 搜索顺序：
 * 1. 优先按包头里的 `fullPkgName` 建立索引
 * 2. 回退到遗留路径约定
 */
class CjoSearchPath(
    /** 当前 binary library 模块显式提供的 CJO 搜索根目录。 */
    private val additionalLibrarySearchPaths: List<File> = emptyList(),
    /**
     * 宿主解析出的标准库搜索根目录；为 `null` 时才回退到 `CANGJIE_STDLIB_MODULE` 环境变量。
     *
     * SDK 路径由项目设置决定，不能在宿主已给出根之后仍按进程环境变量解析，否则同一 IDE
     * 会按另一份 SDK 的目录查找 `std.*` 包。
     */
    private val explicitStdlibSearchPaths: List<File>? = null,
    /** 环境变量读取函数，测试可注入以隔离宿主环境。 */
    private val envProvider: (String) -> String? = System::getenv,
) {
    /** 标准库 `.cjo` 搜索根目录，来自宿主显式根或 `CANGJIE_STDLIB_MODULE`。 */
    private val stdlibSearchPaths: List<File> by lazy {
        (explicitStdlibSearchPaths ?: readPaths("CANGJIE_STDLIB_MODULE"))
            .filter { it.isDirectory || it.isFile && it.extension.equals("cjo", ignoreCase = true) }
    }
    /** 显式模块根可为目录或单个 CJO 文件；单文件 owner 不认领相邻包，仍优先于 SDK。 */
    private val ownLibrarySearchPaths: List<File> = additionalLibrarySearchPaths
        .map { it.absoluteFile.normalize() }
        .filter { it.isDirectory || it.isFile && it.extension.equals("cjo", ignoreCase = true) }
        .distinct()
    /** 普通库环境搜索根；未指定模块根时保留原有 stdlib/library 顺序。 */
    private val librarySearchPaths: List<File> by lazy {
        readPaths("CANGJIE_LIBRARY").distinctBy(File::getAbsolutePath)
    }

    /** 每个根目录按包头 fullPkgName 建出的索引缓存。 */
    private val directoryIndexCache = ConcurrentHashMap<File, Map<String, File>>()
    /** 已成功解析的完整包名到 `.cjo` 文件缓存。 */
    private val resolvedByPackage = ConcurrentHashMap<String, File>()
    /** 已确认缺失的完整包名集合。 */
    private val missingPackages = ConcurrentHashMap.newKeySet<String>()

    /** 本搜索路径代内已读取文件的轻量包头摘要缓存，避免热路径重复触发磁盘 stat。 */
    private val quickIndexByFile = ConcurrentHashMap<File, CjoFileQuickIndex>()

    /** 从指定环境变量读取并过滤存在的目录路径。 */
    private fun readPaths(envName: String): List<File> {
        return envProvider(envName)
            ?.split(File.pathSeparator)
            ?.map(::File)
            ?.filter { it.isDirectory }
            .orEmpty()
    }

    companion object {
        private data class QuickIndexCacheKey(
            val path: String,
            val lastModified: Long,
            val length: Long,
        )

        private val quickIndexCache = ConcurrentHashMap<QuickIndexCacheKey, CjoFileQuickIndex>()

        private val EMPTY_QUICK_INDEX =
            CjoFileQuickIndex(
                fullPkgName = "",
                imports = emptyList(),
                hasTopLevelExtends = false,
                exactExtendTargets = emptySet(),
                importedPackageExtendTargets = emptySet(),
                hasUnclassifiedExtendTarget = false,
            )

        /**
         * 按宿主解析出的根构造搜索路径：标准库根与普通库根都显式给出，不再读环境变量。
         *
         * builtins / library 根由 [BuiltinsVirtualFileProvider] 与 library module 的 binary roots 折叠而来，
         * 是当前进程唯一的 SDK 真相。
         */
        fun forRoots(
            builtinsRoots: List<File>,
            libraryRoots: List<File> = emptyList(),
        ): CjoSearchPath = CjoSearchPath(
            additionalLibrarySearchPaths = libraryRoots.distinctBy(File::getAbsolutePath),
            explicitStdlibSearchPaths = builtinsRoots.distinctBy(File::getAbsolutePath),
            envProvider = { null },
        )
    }

    /** 先使用显式模块根；环境查询中的标准库包仍优先查标准库路径。 */
    private fun searchPathsFor(fullPkgName: String): List<File> {
        val environmentPaths = if (isStdlibPackage(fullPkgName)) {
            stdlibSearchPaths + librarySearchPaths
        } else {
            librarySearchPaths
        }
        return (ownLibrarySearchPaths + environmentPaths).distinctBy(File::getAbsolutePath)
    }

    /** 判断完整包名是否属于 `std` 标准库命名空间。 */
    private fun isStdlibPackage(fullPkgName: String): Boolean {
        return fullPkgName == "std" || fullPkgName.startsWith("std.")
    }

    /**
     * 查找指定完整包名对应的 `.cjo` 文件。
     *
     * 优先使用包头索引，找不到时回退到旧的包名转路径约定。
     */
    fun findCjoFile(fullPkgName: String): File? {
        resolvedByPackage[fullPkgName]?.let { return it }
        if (fullPkgName in missingPackages) return null

        val searchPaths = searchPathsFor(fullPkgName)
        val relativePath = CjoConstants.packageNameToPath(fullPkgName)

        for (dir in searchPaths) {
            // 每个 root 内完成 header 与标准路径定位后再进入下一 root，不能由低优先级索引越过当前资源。
            val candidate = indexDirectoryByHeader(dir)[fullPkgName]
                ?: dir.takeIf(File::isDirectory)?.let { File(it, relativePath).takeIf(File::isFile) }
                ?: continue
            resolvedByPackage.putIfAbsent(fullPkgName, candidate)
            missingPackages.remove(fullPkgName)
            return resolvedByPackage[fullPkgName] ?: candidate
        }

        missingPackages += fullPkgName
        return null
    }

    /** 枚举当前搜索根目录与解析缓存中已知的包名。 */
    fun getAvailablePackageNames(): Set<String> {
        return buildSet {
            for (root in ownLibrarySearchPaths + stdlibSearchPaths + librarySearchPaths) {
                addAll(indexDirectoryByHeader(root).keys)
            }
            addAll(resolvedByPackage.keys)
        }
    }

    /**
     * 扫描根目录下所有 `.cjo` 文件，并按包头 fullPkgName 建索引。
     *
     * 文件按相对路径排序，确保同名包冲突时索引结果稳定。
     */
    private fun indexDirectoryByHeader(root: File): Map<String, File> {
        return directoryIndexCache.getOrPut(root) {
            if (root.isFile) {
                // 实际文件已由初始 owner 限定；named 索引只能指向该文件，不能再次搜索父目录。
                val name = readPackageNameFromHeader(root) ?: return@getOrPut emptyMap()
                return@getOrPut mapOf(name to root)
            }
            if (!root.isDirectory) return@getOrPut emptyMap()

            val files = root.walkTopDown()
                .filter { it.isFile && it.extension.equals("cjo", ignoreCase = true) }
                .toList()
                .sortedBy { it.relativeTo(root).invariantSeparatorsPath }

            val index = LinkedHashMap<String, File>()
            for (file in files) {
                val packageName = readPackageNameFromHeader(file) ?: continue
                index.putIfAbsent(packageName, file)
            }
            index
        }
    }

    /** 查询指定完整包名对应 `.cjo` 文件的轻量级 extend 目标摘要，避免无匹配时整包反序列化。 */
    internal fun findQuickIndex(fullPkgName: String): CjoFileQuickIndex? {
        val file = findCjoFile(fullPkgName) ?: return null
        return readQuickIndex(file)
    }

    /** 对已加载快照对应的真实磁盘文件返回轻量级 extend 目标摘要；内存合成快照文件不存在时返回 `null`。 */
    internal fun readQuickIndexIfMatchingFile(file: File): CjoFileQuickIndex? = readQuickIndex(file)

    /** 从 `.cjo` 文件包头读取 fullPkgName；读取失败或空包名时返回 null。 */
    private fun readPackageNameFromHeader(file: File): String? = readQuickIndex(file)?.fullPkgName?.takeIf { it.isNotBlank() }

    /** 读取并按 `(path, lastModified, length)` 缓存单个 `.cjo` 文件的轻量包头与 extend 目标摘要。 */
    private fun readQuickIndex(file: File): CjoFileQuickIndex? {
        quickIndexByFile[file]?.let { cached ->
            return cached.takeIf { it !== EMPTY_QUICK_INDEX }
        }
        val normalized = file.absoluteFile.normalize()
        quickIndexByFile[normalized]?.let { cached ->
            quickIndexByFile[file] = cached
            return cached.takeIf { it !== EMPTY_QUICK_INDEX }
        }
        if (!normalized.isFile) {
            quickIndexByFile[file] = EMPTY_QUICK_INDEX
            quickIndexByFile[normalized] = EMPTY_QUICK_INDEX
            return null
        }
        val key = QuickIndexCacheKey(normalized.path, normalized.lastModified(), normalized.length())
        val resolved =
            quickIndexCache[key] ?: run {
                val parsed =
                    runCatching {
                        val pkg = Package.getRootAsPackage(ByteBuffer.wrap(normalized.readBytes()))
                        CjoFileQuickIndex.fromPackage(pkg)
                    }.getOrNull()
                (parsed ?: EMPTY_QUICK_INDEX).also { quickIndexCache[key] = it }
            }
        quickIndexByFile[normalized] = resolved
        quickIndexByFile[file] = resolved
        return resolved.takeIf { it !== EMPTY_QUICK_INDEX }
    }
}

/**
 * `.cjo` 文件的轻量级进程级摘要：仅保留包名、导入列表与顶层 extend 的目标键集合，
 * 不持有任何 `ByteBuffer`、`CfirSession` 或声明树引用。
 */
internal data class CjoFileQuickIndex(
    val fullPkgName: String,
    val imports: List<String>,
    val hasTopLevelExtends: Boolean,
    val exactExtendTargets: Set<CfirExtendTargetKey>,
    val importedPackageExtendTargets: Set<FqName>,
    val hasUnclassifiedExtendTarget: Boolean,
) {
    /** 快速判定本 `.cjo` 是否可能包含针对 [targetKey] 的顶层 extend。 */
    fun mightMatch(targetKey: CfirExtendTargetKey): Boolean {
        if (!hasTopLevelExtends) return false
        if (hasUnclassifiedExtendTarget) return true
        if (targetKey in exactExtendTargets) return true
        val targetPackage = targetKey.classIdOrNull?.packageFqName ?: return false
        return targetPackage in importedPackageExtendTargets
    }

    companion object {
        fun fromPackage(pkg: Package): CjoFileQuickIndex? {
            val fullPkgName = pkg.fullPkgName?.takeIf { it.isNotBlank() } ?: return null
            val currentPackageFqName = FqName(fullPkgName)
            val imports = (0 until pkg.importsLength).mapNotNull { pkg.imports(it)?.takeIf(String::isNotBlank) }
            var hasTopLevelExtends = false
            val exactTargets = HashSet<CfirExtendTargetKey>()
            val importedTargetPackages = HashSet<FqName>()
            var hasUnclassified = false

            for (index in 0 until pkg.allDeclsLength) {
                val decl = pkg.allDecls(index) ?: continue
                if (!decl.isTopLevel || decl.kind != DeclKind.ExtendDecl) continue
                hasTopLevelExtends = true
                val typeField = decl.type
                if (typeField == 0u || typeField.toInt() - 1 !in 0 until pkg.allTypesLength) {
                    hasUnclassified = true
                    continue
                }
                val semaTy = pkg.allTypes(typeField.toInt() - 1)
                if (semaTy == null) {
                    hasUnclassified = true
                    continue
                }
                val classified =
                    classifyExtendTarget(
                        pkg = pkg,
                        currentPackageFqName = currentPackageFqName,
                        semaTy = semaTy,
                        exactTargets = exactTargets,
                        importedTargetPackages = importedTargetPackages,
                    )
                if (!classified) {
                    hasUnclassified = true
                }
            }

            return CjoFileQuickIndex(
                fullPkgName = fullPkgName,
                imports = imports,
                hasTopLevelExtends = hasTopLevelExtends,
                exactExtendTargets = exactTargets,
                importedPackageExtendTargets = importedTargetPackages,
                hasUnclassifiedExtendTarget = hasUnclassified,
            )
        }

        private fun classifyExtendTarget(
            pkg: Package,
            currentPackageFqName: FqName,
            semaTy: PackageFormat.SemaTy,
            exactTargets: MutableSet<CfirExtendTargetKey>,
            importedTargetPackages: MutableSet<FqName>,
            visitedAliasDecls: MutableSet<Int> = HashSet(),
        ): Boolean {
            val primitiveKind =
                when (semaTy.kind) {
                    TypeKind.Unit -> PrimitiveTypeKind.UNIT
                    TypeKind.Int8 -> PrimitiveTypeKind.INT8
                    TypeKind.Int16 -> PrimitiveTypeKind.INT16
                    TypeKind.Int32 -> PrimitiveTypeKind.INT32
                    TypeKind.Int64 -> PrimitiveTypeKind.INT64
                    TypeKind.IntNative -> PrimitiveTypeKind.INT_NATIVE
                    TypeKind.UInt8 -> PrimitiveTypeKind.UINT8
                    TypeKind.UInt16 -> PrimitiveTypeKind.UINT16
                    TypeKind.UInt32 -> PrimitiveTypeKind.UINT32
                    TypeKind.UInt64 -> PrimitiveTypeKind.UINT64
                    TypeKind.UIntNative -> PrimitiveTypeKind.UINT_NATIVE
                    TypeKind.Float16 -> PrimitiveTypeKind.FLOAT16
                    TypeKind.Float32 -> PrimitiveTypeKind.FLOAT32
                    TypeKind.Float64 -> PrimitiveTypeKind.FLOAT64
                    TypeKind.Rune -> PrimitiveTypeKind.RUNE
                    TypeKind.Nothing -> PrimitiveTypeKind.NOTHING
                    TypeKind.Bool -> PrimitiveTypeKind.BOOLEAN
                    else -> null
                }
            if (primitiveKind != null) {
                exactTargets += CfirExtendTargetKey.ClassLike(primitiveKind.classId)
                return true
            }
            return when (semaTy.kind) {
                TypeKind.CPointer -> {
                    exactTargets += CfirExtendTargetKey.CPointer
                    true
                }

                TypeKind.CString -> {
                    exactTargets += CfirExtendTargetKey.CString
                    true
                }

                TypeKind.Array -> {
                    exactTargets += CfirExtendTargetKey.ClassLike(StdlibClassIds.RawArray)
                    true
                }

                TypeKind.Tuple,
                TypeKind.Func,
                TypeKind.VArray,
                -> {
                    true
                }

                TypeKind.Type -> {
                    val info = semaTy.info(CompositeTyInfo()) as? CompositeTyInfo ?: return false
                    val fullId = info.declPtr ?: return false
                    if (PackageIndex.fromValue(fullId.pkgId) != PackageIndex.CURRENT) return false
                    val targetIdx = fullId.index.toInt() - 1
                    if (targetIdx !in 0 until pkg.allDeclsLength || !visitedAliasDecls.add(targetIdx)) return false
                    val aliasDecl = pkg.allDecls(targetIdx) ?: return false
                    val aliasInfo = aliasDecl.info(AliasInfo()) as? AliasInfo ?: return false
                    val rhsIndex = aliasInfo.aliasedTy.toInt() - 1
                    if (rhsIndex !in 0 until pkg.allTypesLength) return false
                    val rhsTy = pkg.allTypes(rhsIndex) ?: return false
                    classifyExtendTarget(
                        pkg = pkg,
                        currentPackageFqName = currentPackageFqName,
                        semaTy = rhsTy,
                        exactTargets = exactTargets,
                        importedTargetPackages = importedTargetPackages,
                        visitedAliasDecls = visitedAliasDecls,
                    )
                }

                TypeKind.Class,
                TypeKind.Interface,
                TypeKind.Struct,
                TypeKind.Enum,
                -> {
                    val info = semaTy.info(CompositeTyInfo()) as? CompositeTyInfo ?: return false
                    val fullId = info.declPtr ?: return false
                    when (PackageIndex.fromValue(fullId.pkgId)) {
                        PackageIndex.CURRENT -> {
                            val targetIdx = fullId.index.toInt() - 1
                            if (targetIdx !in 0 until pkg.allDeclsLength) return false
                            val targetName =
                                pkg.allDecls(targetIdx)?.identifier?.takeIf(String::isNotBlank)
                                    ?: return false
                            exactTargets +=
                                CfirExtendTargetKey.ClassLike(
                                    ClassId(currentPackageFqName, Name.identifier(targetName)),
                                )
                            true
                        }

                        null -> {
                            if (!PackageIndex.isImportedPackage(fullId.pkgId)) return false
                            val importedPkgIdx = fullId.pkgId
                            if (importedPkgIdx !in 0 until pkg.importsLength) return false
                            val importedPkgName =
                                pkg.imports(importedPkgIdx)?.takeIf(String::isNotBlank)
                                    ?: return false
                            importedTargetPackages += FqName(importedPkgName)
                            true
                        }

                        else -> {
                            false
                        }
                    }
                }

                else -> {
                    false
                }
            }
        }
    }
}
