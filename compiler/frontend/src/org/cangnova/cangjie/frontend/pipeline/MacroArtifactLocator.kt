package org.cangnova.cangjie.frontend.pipeline

import org.cangnova.cangjie.name.FqName
import java.io.File

/**
 * 生产级宏包 artifact 发现器。
 *
 * 这里只负责按官方文件命名和搜索路径找到 `.cjo + 动态库`；artifact 内容、
 * 包名、ABI 和导出宏定义仍统一交给 [MacroArtifactResolver] 校验。
 */
class MacroArtifactLocator(
    /**
     * 仓颉 SDK 根目录。
     */
    private val sdkHome: String? = null,
    /**
     * SDK 中按宿主平台区分的库目录名。
     */
    private val host: String = "",
) {
    private enum class DiscoveryMode { EXECUTION, METADATA }

    /**
     * 为一组宏包需求定位可用 artifact。
     */
    fun locate(
        packageDemands: Set<FqName>,
        searchRoots: List<String>,
        explicitArtifacts: List<MacroArtifactPackage> = emptyList(),
    ): List<MacroArtifactPackage> = locate(packageDemands, searchRoots, explicitArtifacts, DiscoveryMode.EXECUTION)

    /** 先发现 CJO 元数据；缺失执行库时记录其规范位置，匹配声明后由 resolver 严格报错。 */
    fun locateCandidates(
        packageDemands: Set<FqName>,
        searchRoots: List<String>,
        explicitArtifacts: List<MacroArtifactPackage> = emptyList(),
    ): List<MacroArtifactPackage> = locate(packageDemands, searchRoots, explicitArtifacts, DiscoveryMode.METADATA)

    private fun locate(
        packageDemands: Set<FqName>,
        searchRoots: List<String>,
        explicitArtifacts: List<MacroArtifactPackage>,
        mode: DiscoveryMode,
    ): List<MacroArtifactPackage> {
        if (packageDemands.isEmpty()) return emptyList()

        val result = linkedMapOf<FqName, MacroArtifactPackage>()
        explicitArtifacts
            .filter { it.packageFqName in packageDemands }
            .forEach { result.putIfAbsent(it.packageFqName, it) }

        val roots = searchRoots
            .map(String::trim)
            .filter(String::isNotEmpty)
            .map(::File)
            .filter(File::exists)
            .distinctBy { it.absoluteFile.normalize().path }

        for (packageFqName in packageDemands) {
            if (packageFqName in result) continue
            val sdkArtifact = locateFromSdk(packageFqName, mode)
            if (sdkArtifact != null) {
                result[packageFqName] = sdkArtifact
            } else {
                locateFromRoots(packageFqName, roots, mode)?.let { result[packageFqName] = it }
            }
        }

        return result.values.toList()
    }

    /**
     * 仅在给定搜索根中定位普通外部宏包 artifact。
     */
    fun locateFromRoots(
        packageFqName: FqName,
        roots: List<File>,
    ): MacroArtifactPackage? = locateFromRoots(packageFqName, roots, DiscoveryMode.EXECUTION)

    private fun locateFromRoots(
        packageFqName: FqName,
        roots: List<File>,
        mode: DiscoveryMode,
    ): MacroArtifactPackage? {
        val cjoPath = findCjo(packageFqName, roots) ?: return null
        val discoveredLibrary = findMacroDynamicLibrary(packageFqName, roots)
        if (discoveredLibrary == null && mode == DiscoveryMode.EXECUTION) return null
        // 这里只表示官方布局中缺失资源的身份，不把不存在的路径当作可加载执行库。
        val dynamicLibPath =
            discoveredLibrary ?: cjoPath.parentFile.resolve(
                "lib-macro_${toCjoFileName(packageFqName)}.${dynamicLibraryExtension()}",
            )
        return MacroArtifactPackage(
            packageFqName = packageFqName,
            kind = MacroArtifactPackage.Kind.MACRO,
            cjoPath = cjoPath.path,
            dynamicLibPath = dynamicLibPath.path,
            origin = MacroArtifactPackage.Origin.EXTERNAL_PATH,
        )
    }

    /**
     * 在 SDK stdlib 目录中定位官方宏包 artifact。
     */
    private fun locateFromSdk(
        packageFqName: FqName,
        mode: DiscoveryMode,
    ): MacroArtifactPackage? {
        if (toLibCangjieBaseName(packageFqName) == null) return null
        val home = sdkHome?.takeUnless(String::isBlank) ?: return null
        val modulesRoot = File(home, "modules")
        val runtimeRoot = File(home, "runtime/lib")
        val hosts =
            if (host.isNotBlank()) {
                listOf(host)
            } else {
                modulesRoot.listFiles()
                    ?.filter(File::isDirectory)
                    ?.map(File::getName)
                    ?.sorted()
                    .orEmpty()
            }

        for (sdkHost in hosts) {
            val cjoPath = findCjo(packageFqName, listOf(File(modulesRoot, sdkHost))) ?: continue
            val runtimeDirectory = File(runtimeRoot, sdkHost)
            val discoveredLibrary = findStdDynamicLibrary(packageFqName, runtimeDirectory)
            if (discoveredLibrary == null && mode == DiscoveryMode.EXECUTION) continue
            val dynamicLibPath =
                discoveredLibrary ?: runtimeDirectory.resolve(
                    "lib${checkNotNull(toLibCangjieBaseName(packageFqName))}.${dynamicLibraryExtension()}",
                )
            return MacroArtifactPackage(
                packageFqName = packageFqName,
                kind = MacroArtifactPackage.Kind.MACRO,
                cjoPath = cjoPath.path,
                dynamicLibPath = dynamicLibPath.path,
                origin = MacroArtifactPackage.Origin.SDK_STDLIB,
            )
        }
        return null
    }

    /**
     * 按官方 `.cjo` 命名规则在搜索根中查找包文件。
     */
    private fun findCjo(packageFqName: FqName, roots: List<File>): File? {
        val cjoName = "${toCjoFileName(packageFqName)}.cjo"
        val firstSegment = packageFqName.firstSegment()?.asString()
        for (root in roots) {
            if (firstSegment != null) {
                root.resolve(firstSegment).resolve(cjoName).takeIf(File::isFile)?.let { return it }
            }
            root.resolve(cjoName).takeIf(File::isFile)?.let { return it }
        }
        return null
    }

    /**
     * 在普通搜索根中查找宏动态库。
     */
    private fun findMacroDynamicLibrary(packageFqName: FqName, roots: List<File>): File? {
        val libraryName = "lib-macro_${toCjoFileName(packageFqName)}.${dynamicLibraryExtension()}"
        val firstSegment = packageFqName.firstSegment()?.asString()
        for (root in roots) {
            if (firstSegment != null) {
                root.resolve(firstSegment).resolve(libraryName).takeIf(File::isFile)?.let { return it }
            }
            root.resolve(libraryName).takeIf(File::isFile)?.let { return it }
        }
        return null
    }

    /**
     * 在 SDK runtime 根目录中查找标准库动态库。
     */
    private fun findStdDynamicLibrary(packageFqName: FqName, runtimeRoot: File): File? {
        val baseName = toLibCangjieBaseName(packageFqName) ?: return null
        val libraryName = "lib$baseName.${dynamicLibraryExtension()}"
        return runtimeRoot.resolve(libraryName).takeIf(File::isFile)
    }
}

/**
 * 将包名转换为官方 `.cjo` 文件名。
 */
fun toCjoFileName(packageFqName: FqName): String {
    val text = packageFqName.asString()
    val index = text.indexOf("::")
    return if (index >= 0) {
        text.substring(index + 2) + "@" + text.substring(0, index)
    } else {
        text
    }
}

/**
 * 将官方标准库包名转换为 SDK runtime 动态库基础名。
 */
private fun toLibCangjieBaseName(packageFqName: FqName): String? {
    val text = packageFqName.asString()
    val stdlibName = standardLibraryPackages[text] ?: return null
    val firstDot = text.indexOf('.')
    return if (firstDot < 0) {
        "cangjie-$stdlibName"
    } else {
        "cangjie-${text.substring(0, firstDot)}-$stdlibName"
    }
}

/**
 * 官方 `STANDARD_LIBS` 映射的 Kotlin 投影。
 *
 * std 动态库必须走 `libcangjie-*`，但只有官方 stdlib map 中的包允许进入
 * SDK runtime/lib 查找；普通宏包即使以相似名字出现也不能被当作 std 宏库。
 */
private val standardLibraryPackages: Map<String, String> = linkedMapOf(
    "std.core" to "core",
    "std.binary" to "binary",
    "std.io" to "io",
    "std.math" to "math",
    "std.overflow" to "overflow",
    "std.runtime" to "runtime",
    "std.convert" to "convert",
    "std.random" to "random",
    "std.collection" to "collection",
    "std.unicode" to "unicode",
    "std.sort" to "sort",
    "std.argopt" to "argopt",
    "std.ast" to "ast",
    "std.interop" to "interop",
    "std.time" to "time",
    "std.sync" to "sync",
    "std.collection.concurrent" to "collection.concurrent",
    "std.net" to "net",
    "std.regex" to "regex",
    "std.unittest.common" to "unittest.common",
    "std.unittest.prop_test" to "unittest.prop_test",
    "std.unittest.diff" to "unittest.diff",
    "std.math.numeric" to "math.numeric",
    "std.fs" to "fs",
    "std.unittest.mock.internal" to "unittest.mock.internal",
    "std.unittest.mock" to "unittest.mock",
    "std.reflect" to "reflect",
    "std.ref" to "ref",
    "std.crypto" to "crypto",
    "std.crypto.digest" to "crypto.digest",
    "std.crypto.cipher" to "crypto.cipher",
    "std.console" to "console",
    "std.database" to "database",
    "std.database.sql" to "database.sql",
    "std.posix" to "posix",
    "std.process" to "process",
    "std.env" to "env",
    "std.objectpool" to "objectpool",
    "std.unittest" to "unittest",
    "std.deriving.api" to "deriving.api",
    "std.deriving.resolve" to "deriving.resolve",
    "std.deriving.impl" to "deriving.impl",
    "std.deriving.builtins" to "deriving.builtins",
    "std.deriving" to "deriving",
    "std.unittest.testmacro" to "unittest.testmacro",
    "std.unittest.mock.mockmacro" to "unittest.mock.mockmacro",
    "std.ffi.python" to "ffi.python",
    "fuzz.fuzz" to "fuzz",
    "std" to "std",
)

/**
 * 返回当前宿主系统使用的动态库扩展名。
 */
internal fun dynamicLibraryExtension(): String =
    when {
        System.getProperty("os.name").contains("Windows", ignoreCase = true) -> "dll"
        System.getProperty("os.name").contains("Mac", ignoreCase = true) -> "dylib"
        else -> "so"
    }
