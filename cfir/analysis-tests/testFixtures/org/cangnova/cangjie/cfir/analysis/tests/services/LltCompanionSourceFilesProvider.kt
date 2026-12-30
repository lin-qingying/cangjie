package org.cangnova.cangjie.cfir.analysis.tests.services

import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives.DEPENDENCE
import org.cangnova.cangjie.test.directives.CfirDiagnosticsDirectives.LLT_COMPANION_SOURCES
import org.cangnova.cangjie.test.directives.model.DirectivesContainer
import org.cangnova.cangjie.test.directives.model.RegisteredDirectives
import org.cangnova.cangjie.test.model.TestFile
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.model.TestModuleStructure
import org.cangnova.cangjie.test.services.AdditionalSourceProvider
import org.cangnova.cangjie.test.services.TestServices
import java.io.File
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * 为官方 LLT 目录型多文件用例补充同目录 companion 源文件。
 *
 * 官方 LLT 中存在 `1.cj` / `2.cj` 这类文件拆分：单独编译其中一个文件会报未解析，
 * 但同目录文件作为同一编译单元时才是该用例的真实语义。该 provider 只在测试数据显式
 * 标注 [LLT_COMPANION_SOURCES] 时生效，避免把普通同目录独立用例错误地合并。
 *
 * 官方 LLT 还使用 `xxx.pkg.cj` 或同目录 `pkg.cj` 表示被主文件导入的包源文件。
 * 这类包 companion 是文件命名约定，不要求官方测试数据额外写本项目指令。
 *
 * 另外，官方 LLT 允许一个聚合文件通过 `// FILE: dir/name.cj` 声明虚拟多文件源，
 * 同目录下的物理文件可能依赖这些虚拟源。此 provider 会从父级聚合文件补齐这些源。
 */
class LltCompanionSourceFilesProvider(
    testServices: TestServices,
) : AdditionalSourceProvider(testServices) {
    /**
     * 父级聚合文件扫描结果缓存。
     *
     * 全量 LLT 会对同一目录下的大量文件重复调用该 provider。父级目录中的聚合文件集合
     * 与当前测试文件无关，可以按目录缓存，避免每个测试都重新 canonicalize 和读取父级
     * `.cj` 文件。
     */
    /**
     * 该 provider 使用的指令容器。
     */
    override val directiveContainers: List<DirectivesContainer>
        get() = listOf(CfirDiagnosticsDirectives)

    /**
     * 为 LLT 测试生成附加源文件。
     *
     * 返回值包含显式 sibling companions、包 companion、目录型多文件 companion
     * 以及父级聚合文件中的虚拟 companion。
     */
    override fun produceAdditionalFiles(
        globalDirectives: RegisteredDirectives,
        module: TestModule,
        testModuleStructure: TestModuleStructure,
    ): List<TestFile> {
        val dependenceCompanions = collectDependenceCompanionFiles(module, testModuleStructure)
        val explicitCompanions = if (containsDirective(globalDirectives, module, LLT_COMPANION_SOURCES)) {
            testModuleStructure.originalTestDataFiles.flatMap(::collectAllSiblingCjFiles)
        } else {
            emptyList()
        }

        val packageCompanions = testModuleStructure.originalTestDataFiles.flatMap(::collectPackageCompanionFiles)
        val multiFileCompanions = testModuleStructure.originalTestDataFiles.flatMap(::collectMultiFileDirectoryCompanions)
        val parentMultiFileCompanions = testModuleStructure.originalTestDataFiles.flatMap(::collectParentMultiFileCompanions)

        val dependencePaths = dependenceCompanions.mapTo(mutableSetOf()) { it.file.normalizedAbsolutePath() }
        val physicalCompanions = explicitCompanions.map { it.toFlatCompanionSourceFile() } +
            packageCompanions +
            multiFileCompanions.map { it.toFlatCompanionSourceFile() }
        val fileCompanions = dependenceCompanions.map { it.toTestFile() } +
            physicalCompanions
            .distinctBy { it.file.normalizedAbsolutePath() }
            .filter { it.file.normalizedAbsolutePath() !in dependencePaths }
            .map { it.toTestFile() }
        val virtualCompanions = parentMultiFileCompanions
            .distinctBy { it.ownerFile.normalizedAbsolutePath() to it.relativePath }
            .map { it.toTestFile() }

        return fileCompanions + virtualCompanions
    }

    /**
     * 按当前模块的 [DEPENDENCE] 指令收集选择性 LLT 依赖源。
     *
     * 指令值必须是相对当前原始测试文件目录的 `.cj` 文件，并且解析后仍位于 LLT
     * 测试数据根目录内。所有结构错误都会立即失败，避免静默改变测试编译单元。
     */
    private fun collectDependenceCompanionFiles(
        module: TestModule,
        testModuleStructure: TestModuleStructure,
    ): List<CompanionSourceFile> {
        if (DEPENDENCE !in module.directives) return emptyList()

        val dependencies = module.directives[DEPENDENCE]
        require(dependencies.isNotEmpty()) {
            "DEPENDENCE must list at least one .cj dependency source for module ${module.name}"
        }
        val originalTestDataFile = testModuleStructure.originalTestDataFiles.singleOrNull()
            ?: error("DEPENDENCE requires exactly one original test data file")
        val originalPath = originalTestDataFile.normalizedAbsolutePath()
        val originalDirectory = originalTestDataFile.parentFile
            ?: error("Test data file has no parent directory: ${originalTestDataFile.path}")
        val lltRoot = originalTestDataFile.requireLltRoot()
        val seenPaths = mutableSetOf<Path>()
        val occupiedRelativePaths = module.files.mapTo(mutableSetOf()) { it.relativePath.replace('\\', '/') }
        val seenRelativePaths = mutableSetOf<String>()

        return dependencies.map { dependency ->
            val relativePath = runCatching { Path.of(dependency) }.getOrElse { cause ->
                throw IllegalArgumentException(
                    "Invalid DEPENDENCE path '$dependency' in ${originalTestDataFile.path}",
                    cause,
                )
            }
            require(!relativePath.isAbsolute) {
                "DEPENDENCE path must be relative: '$dependency' in ${originalTestDataFile.path}"
            }

            val resolvedPath = originalDirectory.toPath().resolve(relativePath).toAbsolutePath().normalize()
            require(resolvedPath.startsWith(lltRoot)) {
                "DEPENDENCE path escapes the LLT test data root: '$dependency' in ${originalTestDataFile.path}"
            }
            require(resolvedPath.toFile().exists()) {
                "DEPENDENCE source does not exist: '$dependency' in ${originalTestDataFile.path}"
            }
            require(resolvedPath.toFile().isFile) {
                "DEPENDENCE source is not a regular file: '$dependency' in ${originalTestDataFile.path}"
            }
            require(resolvedPath.toFile().extension == "cj") {
                "DEPENDENCE source must be a .cj file: '$dependency' in ${originalTestDataFile.path}"
            }
            require(resolvedPath != originalPath) {
                "DEPENDENCE source must not be the original test data file: '$dependency' in ${originalTestDataFile.path}"
            }
            require(seenPaths.add(resolvedPath)) {
                "Duplicate DEPENDENCE source '$dependency' in module ${module.name} of ${originalTestDataFile.path}"
            }

            val lltRelativePath = lltRoot.relativize(resolvedPath).toString().replace('\\', '/')
            val testRelativePath = "lltDependencies/$lltRelativePath"
            require(testRelativePath !in occupiedRelativePaths && seenRelativePaths.add(testRelativePath)) {
                "DEPENDENCE source '$dependency' produces duplicate test path '$testRelativePath' in ${originalTestDataFile.path}"
            }
            CompanionSourceFile(
                file = resolvedPath.toFile(),
                relativePath = testRelativePath,
            )
        }
    }

    /**
     * 收集同目录下除当前测试数据外的所有 `.cj` sibling 文件。
     */
    private fun collectAllSiblingCjFiles(testDataFile: File): List<File> {
        val directory = testDataFile.parentFile ?: return emptyList()
        return directory.listFiles().orEmpty()
            .asSequence()
            .filter { it.isFile && it.extension == "cj" }
            .filter { !it.isSameNormalizedFile(testDataFile) }
            .sortedBy { it.name }
            .toList()
    }

    /**
     * 收集官方 LLT 约定的包 companion 文件。
     *
     * 包括 `<主文件名>.pkg.cj` 与 `pkg.cj`。
     */
    private fun collectPackageCompanionFiles(testDataFile: File): List<CompanionSourceFile> {
        val testDataPath = testDataFile.invariantSeparatorsPath
        if (!testDataPath.contains("cfir/analysis-tests/testData/llt/") &&
            !testDataPath.contains("cfir/analysis-tests/testData/macro/")) return emptyList()
        if (testDataFile.isPackageCompanionFile()) return emptyList()

        val directory = testDataFile.parentFile ?: return emptyList()
        val testDataText = testDataFile.readText(Charsets.UTF_8)
        val packageName = PACKAGE_DIRECTIVE.find(testDataText)?.groupValues?.get(1)
        val referencedNames = IDENTIFIER.findAll(testDataText)
            .mapTo(mutableSetOf()) { it.value }
        val importedPackages = importedPackageNames(testDataText)
        val companionFiles = linkedMapOf<Path, CompanionSourceFile>()

        fun addCompanionFile(file: File) {
            if (!file.isFile || file.isSameNormalizedFile(testDataFile)) return
            val relativePath = directory.normalizedAbsolutePath()
                .relativize(file.normalizedAbsolutePath())
                .toString()
                .replace('\\', '/')
            if (relativePath == ".." || relativePath.startsWith("../")) return
            companionFiles.putIfAbsent(
                file.normalizedAbsolutePath(),
                CompanionSourceFile(
                    file = file,
                    relativePath = "lltCompanions/$relativePath",
                ),
            )
        }

        // `// FILE:` 聚合源已经由虚拟 companion 逻辑拆分，不能再把同目录下的
        // 其他聚合测试作为物理源加入当前编译单元，否则会重复声明同名包成员。
        val samePackageFiles = packageName
            ?.takeIf { currentPackageName ->
                directory.name == currentPackageName.substringAfterLast('.') &&
                        !FILE_DIRECTIVE.containsMatchIn(testDataText)
            }
            ?.let { currentPackageName ->
                directory.listFiles().orEmpty()
                    .asSequence()
                    .filter { it.isFile && it.extension == "cj" }
                    .filter { !it.isSameNormalizedFile(testDataFile) }
                    .filter { file ->
                        val fileText = file.readText(Charsets.UTF_8)
                        PACKAGE_DIRECTIVE.find(fileText)?.groupValues?.get(1) == currentPackageName &&
                                !FILE_DIRECTIVE.containsMatchIn(fileText) &&
                                TOP_LEVEL_DECLARATION.findAll(fileText).any { declaration ->
                                    declaration.groupValues[1] in referencedNames
                                }
                    }
                    .toList()
            }.orEmpty()
        val sameNamePackageFile = directory.resolve("${testDataFile.nameWithoutExtension}.pkg.cj")
        val packageFile = directory.resolve("pkg.cj")
        val sameNameMacroFile = directory.resolve("${testDataFile.nameWithoutExtension}.mac.cj")
        samePackageFiles.forEach(::addCompanionFile)
        addCompanionFile(sameNamePackageFile)
        addCompanionFile(packageFile)
        // 同名 .mac.cj 是官方测试的独立宏包输入，交由宏配置器实际编译，不能丢失该依赖。
        if (sameNameMacroFile.isFile) {
            require(sameNameMacroFile.isMacroPackageFile()) { "Macro companion must declare a macro package: $sameNameMacroFile" }
            addCompanionFile(sameNameMacroFile)
        }

        /*
         * 官方 LLT 的包目录不一定与主测试文件同级：例如
         * `err_module/mod1/pkg.cj` 声明 `package mod1.pkg`，主文件则导入
         * `mod1.pkg.a`。只按当前目录寻找 `pkg.cj` 会把整个 import 错误地变成
         * UNRESOLVED_IMPORT。递归候选必须再与真实 package 声明和主文件的 import
         * 包路径精确匹配，不能把测试目录下所有包源无条件并入当前编译单元。
         */
        if (importedPackages.isNotEmpty()) {
            val candidates = packageCompanionCandidates(directory)
            candidates
                .filter { candidate ->
                    val dedicatedDependency =
                        candidate.file.name == "${testDataFile.nameWithoutExtension}_dep.cj"
                    // macro package 是独立编译产物（官方经 --compile-macro 后始终可被
                    // import 解析），只要包名匹配 import 即装配，不要求名字被正文引用。
                    val macroPackageDependency =
                        candidate.isMacroPackage && candidate.packageName in importedPackages
                    candidate.packageName in importedPackages &&
                        (dedicatedDependency ||
                            macroPackageDependency ||
                            (!candidate.file.name.endsWith("_dep.cj") &&
                                candidate.file.declaresOneOf(referencedNames)))
                }
                .forEach { candidate -> addCompanionFile(candidate.file) }
        }

        return companionFiles.values.sortedBy { it.relativePath }
    }


    /**
     * 收集当前测试目录树中有真实 package 声明的 `pkg.cj` / `*.pkg.cj` 文件。
     */
    private fun packageCompanionCandidates(directory: File): List<PackageCompanionCandidate> {
        val directoryPath = directory.normalizedAbsolutePath()
        return packageCompanionCandidatesCache.computeIfAbsent(directoryPath) {
            directory.walkTopDown()
                .filter { file ->
                    file.isFile &&
                            // `.mac.cj` 是宏包源命名约定，由宏构造管线单独装配，
                            // 重复并入普通编译单元会造成包重复声明。
                            !file.name.endsWith(".mac.cj") &&
                            (file.isPackageCompanionFile() || file.isMacroPackageFile()) &&
                            !FILE_DIRECTIVE.containsMatchIn(file.readText(Charsets.UTF_8))
                }
                .mapNotNull { file ->
                    val fileText = file.readText(Charsets.UTF_8)
                    val packageName = PACKAGE_DIRECTIVE.find(fileText)?.groupValues?.get(1)
                        ?: MACRO_PACKAGE_DIRECTIVE.find(fileText)?.groupValues?.get(1)
                        ?: return@mapNotNull null
                    PackageCompanionCandidate(
                        file = file,
                        packageName = packageName,
                        isMacroPackage = file.isMacroPackageFile(),
                    )
                }
                .toList()
        }
    }

    /**
     * 判断文件是否声明 `macro package`。
     *
     * 官方 LLT 的宏包源（如 `macro package define_10004`）经 --compile-macro 编译后
     * 始终是可 import 的依赖包，因此宏包源文件按内容识别，不受 pkg.cj/_dep.cj 命名
     * 约定限制。
     */
    private fun File.isMacroPackageFile(): Boolean =
        MACRO_PACKAGE_DIRECTIVE.containsMatchIn(readText(Charsets.UTF_8))

    /**
     * 从 import 声明提取所有可能的包名前缀。
     *
     * 解析只用于定位测试 companion 文件，不参与编译语义；诊断标记和花括号形式会先
     * 被规范化，使 `import mod1.pkg.a`、`import pkg.*` 与
     * `import {std.collection.ArrayList}` 使用同一套包匹配逻辑。
     */
    private fun importedPackageNames(source: String): Set<String> {
        val sourceWithoutDiagnosticMarkup = DIAGNOSTIC_MARKUP.replace(source, "")
        val result = mutableSetOf<String>()
        for (directive in IMPORT_DIRECTIVE.findAll(sourceWithoutDiagnosticMarkup)) {
            val statement = directive.groupValues[1]
                .replace('{', ' ')
                .replace('}', ' ')
            for (pathMatch in IMPORT_PATH.findAll(statement)) {
                val segments = pathMatch.value
                    .split('.')
                    .map(String::trim)
                    .filter(String::isNotEmpty)
                var prefix = ""
                for (segment in segments) {
                    prefix = if (prefix.isEmpty()) segment else "$prefix.$segment"
                    result += prefix
                }
            }
        }
        return result
    }

    /**
     * 从当前聚合文件的 `// FILE:` 声明目录中收集未显式声明的物理 companion 文件。
     */
    private fun collectMultiFileDirectoryCompanions(testDataFile: File): List<File> {
        if (!testDataFile.invariantSeparatorsPath.contains("cfir/analysis-tests/testData/llt/")) return emptyList()

        val fileEntries = FILE_DIRECTIVE.findAll(testDataFile.readText(Charsets.UTF_8))
            .map { it.groupValues[1].trim().replace('\\', '/') }
            .toList()
        if (fileEntries.isEmpty()) return emptyList()

        val declaredByDirectory = fileEntries
            .mapNotNull { entry ->
                val slashIndex = entry.lastIndexOf('/')
                if (slashIndex <= 0) return@mapNotNull null
                val directory = testDataFile.parentFile.resolve(entry.substring(0, slashIndex))
                directory to entry.substring(slashIndex + 1)
            }
            .groupBy({ it.first.normalizedAbsolutePath() }, { it })
        if (declaredByDirectory.isEmpty()) return emptyList()

        return declaredByDirectory.flatMap { (_, declaredEntries) ->
            val directory = declaredEntries.first().first
            val declaredNames = declaredEntries.mapTo(mutableSetOf()) { it.second }
            directory.listFiles().orEmpty()
                .asSequence()
                .filter { it.isFile && it.extension == "cj" }
                .filter { it.name !in declaredNames }
                .sortedBy { it.name }
                .toList()
        }
    }

    /**
     * 从父级聚合文件中收集属于当前目录的虚拟 companion 源文件。
     */
    private fun collectParentMultiFileCompanions(testDataFile: File): List<VirtualCompanionFile> {
        if (!testDataFile.invariantSeparatorsPath.contains("cfir/analysis-tests/testData/llt/")) return emptyList()

        val directory = testDataFile.parentFile?.normalizedAbsolutePath() ?: return emptyList()
        val testDataPath = testDataFile.normalizedAbsolutePath()
        val aggregates = collectAncestorAggregateFiles(testDataFile)
        return aggregates.flatMap { aggregate ->
            val fragments = parseFileDirectiveFragments(aggregate)
            val declaresCurrentDirectory = fragments.any { fragment ->
                aggregate.parentFile.resolve(fragment.relativePath)
                    .parentFile
                    ?.normalizedAbsolutePath() == directory
            }
            if (!declaresCurrentDirectory) return@flatMap emptyList()

            fragments.filter { fragment ->
                aggregate.parentFile.resolve(fragment.relativePath).normalizedAbsolutePath() != testDataPath
            }
        }
    }

    /**
     * 向上查找包含 `// FILE:` 声明的 LLT 聚合文件。
     */
    private fun collectAncestorAggregateFiles(testDataFile: File): List<File> {
        val lltRootMarker = Path.of("cfir", "analysis-tests", "testData", "llt").toString().replace('\\', '/')
        val result = mutableListOf<File>()
        var directory = testDataFile.parentFile?.parentFile
        while (directory != null && directory.normalizedInvariantSeparatorsPath().contains(lltRootMarker)) {
            // Capture the current directory before entering computeIfAbsent;
            // the loop variable is mutated after the cache computation and
            // therefore cannot be smart-cast inside the lambda.
            val currentDirectory = directory
            val directoryPath = currentDirectory.normalizedAbsolutePath()
            result += ancestorAggregateFilesCache.computeIfAbsent(directoryPath) {
                currentDirectory.listFiles().orEmpty()
                    .asSequence()
                    .filter { it.isFile && it.extension == "cj" }
                    .filter { FILE_DIRECTIVE.containsMatchIn(it.readText(Charsets.UTF_8)) }
                    .sortedBy { it.name }
                    .toList()
            }
            directory = currentDirectory.parentFile
        }
        return result
    }

    /**
     * 解析聚合文件中的 `// FILE:` 片段为虚拟 companion 文件。
     */
    private fun parseFileDirectiveFragments(aggregateFile: File): List<VirtualCompanionFile> {
        val fragments = mutableListOf<VirtualCompanionFile>()
        var currentName: String? = null
        var currentStartLine = 0
        var currentLines = mutableListOf<String>()

        aggregateFile.readLines(Charsets.UTF_8).forEachIndexed { index, line ->
            val fileMatch = FILE_DIRECTIVE.matchEntire(line)
            if (fileMatch != null) {
                currentName?.let { name ->
                    fragments += VirtualCompanionFile(
                        relativePath = name,
                        content = currentLines.joinToString("\n"),
                        ownerFile = aggregateFile,
                        startLineNumber = currentStartLine,
                    )
                }
                currentName = fileMatch.groupValues[1].trim().replace('\\', '/')
                currentStartLine = index
                currentLines = mutableListOf(line)
            } else if (currentName != null) {
                currentLines += line
            }
        }

        currentName?.let { name ->
            fragments += VirtualCompanionFile(
                relativePath = name,
                content = currentLines.joinToString("\n"),
                ownerFile = aggregateFile,
                startLineNumber = currentStartLine,
            )
        }

        return fragments
    }

    /**
     * 将虚拟 companion 文件转换为测试框架的附加源文件。
     */
    private fun VirtualCompanionFile.toTestFile(): TestFile {
        return TestFile(
            relativePath = relativePath,
            originalContent = content,
            originalFile = ownerFile,
            startLineNumberInOriginalFile = startLineNumber,
            isAdditional = true,
            directives = RegisteredDirectives.Empty,
        )
    }

    /**
     * 将选择性依赖源转换为保留 LLT 根相对目录的附加测试文件。
     */
    private fun CompanionSourceFile.toTestFile(): TestFile {
        return TestFile(
            relativePath = relativePath,
            originalContent = file.useLines(Charsets.UTF_8) { it.joinToString("\n") },
            originalFile = file,
            startLineNumberInOriginalFile = 0,
            isAdditional = true,
            directives = RegisteredDirectives.Empty,
        )
    }

    /**
     * 判断当前文件是否为 LLT 包 companion 文件。
     */
    private fun File.isPackageCompanionFile(): Boolean {
        return name == "pkg.cj" || name.endsWith(".pkg.cj") || name.endsWith("_dep.cj")
    }

    /**
     * 按 import 和声明引用筛选递归发现的 companion。
     *
     * 与主文件同名的 `_dep.cj` 是官方 LLT 的完整依赖包，即使主文件只验证 wildcard
     * import 也必须装配；其它 `_dep.cj` 不能串入当前测试。普通 `pkg.cj` 则仍要求
     * 主文件正文引用其中的声明。该筛选只决定测试编译单元，不改变 CFIR import
     * checker 的诊断规则。
     */
    private fun File.declaresOneOf(referencedNames: Set<String>): Boolean =
        TOP_LEVEL_DECLARATION.findAll(readText(Charsets.UTF_8)).any {
            it.groupValues[1] in referencedNames
        }

    /** 将普通物理 companion 映射为当前测试模块内的扁平路径。 */
    private fun File.toFlatCompanionSourceFile(): CompanionSourceFile =
        CompanionSourceFile(this, "lltCompanions/$name")

    /**
     * 返回不触发文件系统 canonicalize 的规范化绝对路径。
     */
    private fun File.normalizedAbsolutePath(): Path = toPath().toAbsolutePath().normalize()

    /**
     * 返回当前测试数据所属的 LLT 测试数据根目录。
     */
    private fun File.requireLltRoot(): Path {
        var directory = parentFile
        while (directory != null) {
            val normalizedPath = directory.normalizedAbsolutePath()
            if (normalizedPath.endsWith(LLT_ROOT_SUFFIX)) return normalizedPath
            directory = directory.parentFile
        }
        error("Test data file is outside cfir/analysis-tests/testData/llt: $path")
    }

    /**
     * 使用规范化绝对路径判断两个测试数据文件是否相同。
     */
    private fun File.isSameNormalizedFile(other: File): Boolean =
        normalizedAbsolutePath() == other.normalizedAbsolutePath()

    /**
     * 返回使用 `/` 的规范化绝对路径字符串。
     */
    private fun File.normalizedInvariantSeparatorsPath(): String =
        normalizedAbsolutePath().toString().replace('\\', '/')

    /**
     * 父级聚合文件中声明的虚拟 companion 源文件。
     *
     * @property relativePath 虚拟文件相对路径。
     * @property content 虚拟文件内容。
     * @property ownerFile 声明该虚拟文件的聚合文件。
     * @property startLineNumber 虚拟文件在聚合文件中的起始行号。
     */
    private data class VirtualCompanionFile(
        /** 虚拟文件相对路径。 */
        val relativePath: String,
        /** 虚拟文件内容。 */
        val content: String,
        /** 声明该虚拟文件的聚合文件。 */
        val ownerFile: File,
        /** 虚拟文件在聚合文件中的起始行号。 */
        val startLineNumber: Int,
    )

    /**
     * [DEPENDENCE] 选中的物理依赖源及其附加测试文件相对路径。
     */
    private data class CompanionSourceFile(
        /** companion 物理文件。 */
        val file: File,
        /** 附加测试文件相对路径。 */
        val relativePath: String,
    )

    /** 递归发现的包 companion 及其真实 package 声明。 */
    private data class PackageCompanionCandidate(
        /** 包 companion 物理文件。 */
        val file: File,
        /** 源文件中的真实 package 名。 */
        val packageName: String,
        /** 是否为 `macro package` 声明文件（独立编译的宏包依赖）。 */
        val isMacroPackage: Boolean = false,
    )

    companion object {
        /**
         * 测试 service 会按 testcase 创建 provider 实例；这些缓存必须跨实例共享，
         * 否则全量 LLT 会对同一组父目录反复做昂贵的文件系统扫描。
         * 测试数据在一次 Gradle test invocation 内是只读的，因此无需失效策略。
         */
        private val ancestorAggregateFilesCache = ConcurrentHashMap<Path, List<File>>()
        private val packageCompanionCandidatesCache = ConcurrentHashMap<Path, List<PackageCompanionCandidate>>()

        /**
         * LLT 测试数据根目录的仓库相对路径。
         */
        private val LLT_ROOT_SUFFIX = Path.of("cfir", "analysis-tests", "testData", "llt")

        /**
         * 匹配官方多文件测试中的 `// FILE:` 指令。
         */
        private val FILE_DIRECTIVE = Regex("""(?m)^\s*//\s*FILE:\s*(.+)$""")

        /** 匹配源文件顶层 package 声明，用于同包源文件的编译单元归并。 */
        private val PACKAGE_DIRECTIVE = Regex("""(?m)^[ \t]*package[ \t]+([A-Za-z_][A-Za-z0-9_.]*)[ \t]*$""")

        /** `macro package X` 声明；宏包源文件按内容识别（官方独立 --compile-macro 编译）。 */
        private val MACRO_PACKAGE_DIRECTIVE = Regex("""(?m)^[ \t]*macro[ \t]+package[ \t]+([A-Za-z_][A-Za-z0-9_.]*)[ \t]*$""")

        /** 匹配源文件中的 import 声明。 */
        private val IMPORT_DIRECTIVE = Regex(
            """(?m)^[ \t]*(?:(?:public|private|internal|protected)[ \t]+)*import[ \t]+([^\r\n]+)"""
        )

        /** 匹配 import 声明中的点分标识符路径。 */
        private val IMPORT_PATH = Regex(
            """[A-Za-z_][A-Za-z0-9_]*(?:[ \t]*\.[ \t]*[A-Za-z_][A-Za-z0-9_]*)*"""
        )

        /** 移除 LLT 内联诊断标记后再分析 import 路径。 */
        private val DIAGNOSTIC_MARKUP = Regex("""<![^>\r\n]*!>""")

        /** 匹配同包源文件暴露的顶层声明名，用于构造直接依赖集合。 */
        private val TOP_LEVEL_DECLARATION = Regex(
            """(?m)^[ \t]*(?:(?:public|private|internal|protected|open|abstract|sealed|static|const|unsafe|mut|override|redef)[ \t]+)*(?:class|struct|interface|enum|func|let|var|const|typealias)[ \t]+([A-Za-z_][A-Za-z0-9_]*)"""
        )

        /** 匹配源文本中的标识符，供同包直接依赖筛选使用。 */
        private val IDENTIFIER = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
    }
}
