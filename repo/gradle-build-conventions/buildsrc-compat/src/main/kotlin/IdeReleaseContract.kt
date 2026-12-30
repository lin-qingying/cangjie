import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest
import java.util.Properties
import java.util.zip.ZipFile

/** Maven 完整发布集的格式契约；元数据使用 UTF-8 properties，宿主不需要主仓源码。 */
object IdeReleaseContract {
    const val SCHEMA = "1"
    const val METADATA_ROOT = "META-INF/cangjie/intellij-platform"

    fun sha256(bytes: ByteArray): String =
        MessageDigest
            .getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun read(file: File): Map<String, String> = file.reader(Charsets.UTF_8).use { read(it) }

    fun read(reader: java.io.Reader): Map<String, String> {
        val properties = Properties().apply { load(reader) }
        return properties.stringPropertyNames().associateWith { properties.getProperty(it) }
    }

    fun write(
        file: File,
        values: Map<String, String>,
    ) {
        require(values.keys.all { it.matches(Regex("[A-Za-z0-9._-]+")) })
        require(values.values.all { !it.contains('\n') && !it.contains('\r') && !it.contains('\\') })
        file.parentFile.mkdirs()
        file.writeText(values.toSortedMap().entries.joinToString("\n", postfix = "\n") { "${it.key}=${it.value}" }, Charsets.UTF_8)
    }

    /** 对每个门面校验身份，逐字节核对同名类；不接受错误版本、漏包或异源副本。 */
    fun verify(
        jars: Map<String, File>,
        expectedArtifacts: Set<String>,
        identity: Map<String, String>,
    ): Map<String, String> {
        require(jars.keys == expectedArtifacts) {
            "IDE 工件集不完整：缺少 ${expectedArtifacts - jars.keys}，多出 ${jars.keys - expectedArtifacts}"
        }
        val classes = mutableMapOf<String, Pair<String, String>>()
        val hashes = linkedMapOf<String, String>()
        jars.toSortedMap().forEach { (artifactId, file) ->
            ZipFile(file).use { zip ->
                val metadataPath = "$METADATA_ROOT/$artifactId.properties"
                val metadataPaths =
                    zip
                        .entries()
                        .asSequence()
                        .filter { it.name.startsWith("$METADATA_ROOT/") && !it.isDirectory }
                        .map { it.name }
                        .toSet()
                require(metadataPaths == setOf(metadataPath)) { "$artifactId 包含其他工件的平台身份：$metadataPaths" }
                val entry = requireNotNull(zip.getEntry(metadataPath)) { "$artifactId 缺少平台元数据 $metadataPath" }
                val metadata = zip.getInputStream(entry).reader(Charsets.UTF_8).use { read(it) }
                (identity + ("artifactId" to artifactId)).forEach { (key, value) ->
                    require(metadata[key] == value) { "$artifactId 的 $key=${metadata[key]}，预期 $value" }
                }
                zip
                    .entries()
                    .asSequence()
                    .filter { it.name.endsWith(".class") && it.name != "module-info.class" }
                    .forEach { classEntry ->
                        val hash = zip.getInputStream(classEntry).use { sha256(it.readBytes()) }
                        val previous = classes.putIfAbsent(classEntry.name, artifactId to hash)
                        require(previous == null || previous.second == hash) {
                            "门面类冲突：${classEntry.name} 在 ${previous?.first} 与 $artifactId 中内容不同"
                        }
                    }
            }
            hashes["artifact.$artifactId.sha256"] = sha256(file.readBytes())
        }
        return identity + ("artifacts" to expectedArtifacts.sorted().joinToString(",")) + hashes
    }
}

/** 每个门面拥有唯一的元数据资源路径，合并 JAR 时不会覆盖其他门面的身份。 */
@CacheableTask
abstract class GenerateIdeArtifactMetadata : DefaultTask() {
    @get:Input abstract val identity: MapProperty<String, String>

    @get:Input abstract val artifactId: org.gradle.api.provider.Property<String>

    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction fun generate() {
        IdeReleaseContract.write(
            outputDirectory.get().file("${IdeReleaseContract.METADATA_ROOT}/${artifactId.get()}.properties").asFile,
            identity.get() + ("artifactId" to artifactId.get()),
        )
    }
}

/** 只有验证通过的完整 JAR 集才生成完成契约，契约本身不属于普通发布聚合。 */
@CacheableTask
abstract class GenerateIdeReleaseSet : DefaultTask() {
    @get:Input abstract val identity: MapProperty<String, String>

    @get:Input abstract val artifactIds: ListProperty<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val jars: ConfigurableFileCollection

    @get:OutputFile abstract val outputFile: RegularFileProperty

    @TaskAction fun generate() {
        val version = identity.get().getValue("version")
        val files =
            jars.files.associateBy { file ->
                require(file.name.endsWith("-$version.jar")) { "工件文件版本错误：${file.name}" }
                file.name.removeSuffix("-$version.jar")
            }
        require(files.size == jars.files.size) { "存在重复的 IDE 工件文件名" }
        IdeReleaseContract.write(outputFile.get().asFile, IdeReleaseContract.verify(files, artifactIds.get().toSet(), identity.get()))
    }
}
