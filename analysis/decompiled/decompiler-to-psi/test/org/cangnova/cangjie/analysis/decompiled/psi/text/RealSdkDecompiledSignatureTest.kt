package org.cangnova.cangjie.analysis.decompiled.psi.text

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.LightVirtualFile
import org.cangnova.cangjie.CangJieCoreEnvironment
import org.cangnova.cangjie.LanguageVersionSettingsImpl
import org.cangnova.cangjie.analysis.decompiler.stub.CjoFileStubBuilder
import org.cangnova.cangjie.analysis.decompiler.stub.LoadedCjoPackage
import org.cangnova.cangjie.cfir.common.DetachedCjoModuleData
import org.cangnova.cangjie.cfir.serialization.cjo.CjoManager
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageHeader
import org.cangnova.cangjie.cfir.serialization.cjo.CjoSearchPath
import org.cangnova.cangjie.cfir.session.DetachedCjoSession
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.stubs.CangJieMacroStub
import org.cangnova.cangjie.psi.stubs.CangJieNamedFunctionStub
import org.cangnova.cangjie.psi.stubs.CangJiePackageDirectiveStub
import org.cangnova.cangjie.psi.stubs.impl.CangJieFileStubImpl
import org.cangnova.cangjie.test.bindCjoFixture
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Path
import PackageFormat.Package as CjoPackage

/**
 * 真实 SDK `.cjo` 的反编译**自足**契约（不依赖 IDE、不依赖宿主 project）。
 *
 * IDE（STUBS）把 `.cjo` 反编译成 stub 后交给 Analysis API；因此反编译文本与 stub 的语义
 * 必须由本仓库自己保证正确，而不是让 IDE 侧补信息。这里直接对 SDK 的 `std.io` / `std.core`
 * 走 `CjoFileStubBuilder` + `buildDecompiledText`，锁定两条契约：
 *
 * 1. `std.io.ByteBuffer` 的签名里不得出现 `std.core.Any`。`Byte` 是 std.core 的 typealias，
 *    `.cjo` 用 `TypeKind.Type` 记录它；一旦反序列化把 typealias 当错误类型，反编译文本就会把
 *    `Array<Byte>` 渲染成 `Array<Any>`（症状：使用点报 RETURN_TYPE_MISMATCH）。
 * 2. `std.core` 的 `extend Array<T> <: Collection<T>`（其中实现 `size`）必须出现在反编译文本里，
 *    否则 STUBS 模式下 `array.size` 会报 not-a-member、反编译视图也看不到 `size`。
 */
@org.junit.jupiter.api.Tag("sdkRequired")
@org.junit.jupiter.api.Tag("sdkSuite-pinned-sdk")
@org.junit.jupiter.api.Tag("sdkPinned-1_1_3")
@org.junit.jupiter.api.Tag("sdkPinned")
@org.cangnova.cangjie.test.sdk.SdkTestMetadata(
    suite = "pinned-sdk",
    components = ["cjc", "stdlib"],
    pinnedSdk = "1.1.3",
)
class RealSdkDecompiledSignatureTest {
    /**
     * `std.io.ByteBuffer` 的方法签名不得退化成 `std.core.Any`。
     */
    @Test
    fun byteBufferSignatureKeepsByteAlias() =
        withCoreEnvironment {
            val text = decompile("std", "std.io.cjo", "std.io")
            dump("std.io.decompiled.cj", text)

            val byteBuffer = sectionOf(text, "class ByteBuffer")
            assumeTrue(byteBuffer != null, "反编译文本里没有 ByteBuffer：$text")
            assertFalse(
                byteBuffer!!.contains("std.core.Any"),
                "ByteBuffer 签名出现 std.core.Any（Byte typealias 未解析）：\n$byteBuffer",
            )
            assertTrue(
                Regex("func bytes\\(\\)\\s*:\\s*[^\\n]*Array<").containsMatchIn(byteBuffer),
                "ByteBuffer.bytes() 的返回类型缺失：\n$byteBuffer",
            )
            assertFalse(
                byteBuffer.contains("typealias "),
                "反编译文本出现了不可解析的 `typealias ` 关键字（别名应渲染为限定名 + 实参）：\n$byteBuffer",
            )
            assertFalse(
                byteBuffer.contains("std/core/"),
                "反编译文本出现 `/` 分隔的包路径（不可解析）：\n$byteBuffer",
            )
        }

    /**
     * `std.core` 的 `extend Array<T> <: Collection<T>` 必须出现在反编译文本里，且带 `size` 成员。
     *
     * `Array` 自身只声明 `rawptr/start/len/first`；`size` 声明在 `Collection<T>` 接口上，
     * 由 `extend Array<T> <: Collection<T> { prop size }` 实现。文本丢失该 extend（或丢超类型/成员）
     * 时，IDE 里 `array.size` 会报 not-a-member，且反编译视图里看不到 `size`。
     */
    @Test
    fun arrayExtendMembersAreDecompiled() =
        withCoreEnvironment {
            val text = decompile("std", "std.core.cjo", "std.core")
            dump("std.core.decompiled.cj", text)

            // 真实 std.core 里 Array 有多个 extend（无条件 extend / `<: Collection` / `<: ToString` / `<: Equatable`）。
            // `size` 声明在 `<: Collection` 的那个 extend 里，必须逐段扫描，不能只看第一个。
            val arrayExtends =
                Regex("extend\\s+[^\\n]*\\bArray\\b")
                    .findAll(text)
                    .map { match ->
                        val start = match.range.first
                        val end = text.indexOf("\n}\n", start).let { if (it < 0) text.length else it + 2 }
                        text.substring(start, end)
                    }.toList()
            assertTrue(arrayExtends.isNotEmpty(), "反编译文本里没有 Array 的 extend 声明：${text.take(2000)}")
            val collectionExtend = arrayExtends.firstOrNull { extend -> extend.contains("<:") && extend.contains("Collection") }
            assertTrue(
                collectionExtend != null,
                "Array 的 extend 缺少 `<: Collection` 超类型（否则 size/isEmpty 不可见）：\n" +
                    arrayExtends.joinToString("\n---\n"),
            )
            assertTrue(
                collectionExtend!!.contains("prop size") || collectionExtend.contains("func size"),
                "Array <: Collection 的 extend 里没有 size 成员（数组长度访问会报 not-a-member）：\n$collectionExtend",
            )
        }

    /**
     * 真实 SDK 宏包 `std.unittest.testmacro.cjo` 必须反序列化出 `CangJieMacroStub`（而非普通函数桩），
     * 且反编译文本保留 `macro package` 包头与 `macro` 声明语法，确保宿主 `TOP_LEVEL_MACRO` 索引
     * 与 `@Test` 跳转/反编译视图一致。
     */
    @Test
    fun macroPackageCjoDeserializesMacroStubsAndDecompilesMacroHeader() =
        withCoreEnvironment {
            val fileStub = buildFileStub("std", "std.unittest.testmacro.cjo", "std.unittest.testmacro")
            val packageDirective =
                fileStub.childrenStubs
                    .filterIsInstance<CangJiePackageDirectiveStub>()
                    .firstOrNull()
            assertTrue(
                packageDirective?.isMacroPackage == true,
                "std.unittest.testmacro 的包指令桩应标记 isMacroPackage=true",
            )

            val macroNames =
                fileStub.childrenStubs
                    .filterIsInstance<CangJieMacroStub>()
                    .mapNotNull { it.name }
                    .toSet()
            assertTrue(
                "Test" in macroNames && "TestCase" in macroNames,
                "std.unittest.testmacro.cjo 应产出 Test/TestCase 的 CangJieMacroStub，实际 macroStubs=$macroNames",
            )

            val functionNames =
                fileStub.childrenStubs
                    .filterIsInstance<CangJieNamedFunctionStub>()
                    .mapNotNull { it.name }
                    .toSet()
            assertFalse(
                "Test" in functionNames,
                "Test 宏不应再退化成 CangJieNamedFunctionStub，实际 functionStubs=$functionNames",
            )

            val text = buildDecompiledText(fileStub)
            dump("std.unittest.testmacro.decompiled.cj", text)
            assertTrue(
                text.contains("macro package std.unittest.testmacro"),
                "宏包反编译文本应包含 `macro package std.unittest.testmacro`：\n${text.take(600)}",
            )
            assertTrue(
                Regex("public\\s+macro\\s+Test\\(").containsMatchIn(text),
                "宏包反编译文本应包含 `public macro Test(`：\n${text.take(2000)}",
            )
        }

    /** 取以 [marker] 开头、到下一个顶层 `}` 或下一个同类声明为止的片段，便于按声明断言。 */
    private fun sectionOf(
        text: String,
        marker: String,
    ): String? {
        val start = text.indexOf(marker)
        if (start < 0) return null
        val end = text.indexOf("\n}\n", start).let { if (it < 0) text.length else it + 2 }
        return text.substring(start, end)
    }

    /** 反编译 SDK 中指定 `.cjo` 文件。 */
    private fun decompile(
        dir: String,
        fileName: String,
        packageName: String,
    ): String = buildDecompiledText(buildFileStub(dir, fileName, packageName))

    /** 从 SDK 中指定 `.cjo` 文件构建 `CangJieFileStubImpl`。 */
    private fun buildFileStub(
        dir: String,
        fileName: String,
        packageName: String,
    ): CangJieFileStubImpl {
        val modulesRoot =
            org.cangnova.cangjie.test.sdk.SdkToolchainIdentity
                .resolve()
                .requireComponent("stdlib")
                .toString()
        val root = File(modulesRoot)
        val cjo = Path.of(modulesRoot, dir, fileName).toFile()
        check(cjo.isFile) { "Pinned SDK .cjo not found: $cjo" }

        val bytes = cjo.readBytes()
        val pkg = CjoPackage.getRootAsPackage(ByteBuffer.wrap(bytes))
        val fqName = FqName(packageName)
        val loaded =
            LoadedCjoPackage(
                binaryFile = LightVirtualFile(fileName),
                packageFqName = fqName,
                pkg = pkg,
                header = CjoPackageHeader.fromPackage(pkg),
                cjoManager =
                    CjoManager(
                        CjoSearchPath { key -> if (key == "CANGJIE_STDLIB_MODULE") modulesRoot else null },
                    ),
                isVersionSupported = true,
            )
        val moduleData =
            DetachedCjoModuleData(
                fqName,
                DetachedCjoSession(fqName, LanguageVersionSettingsImpl.DEFAULT),
            )
        bindCjoFixture(moduleData, loaded.cjoManager, setOf(root.toPath()))
        return CjoFileStubBuilder.buildFileStub(loaded, moduleData)
    }

    /** 把反编译文本落盘，便于人工核对（不参与断言）。 */
    private fun dump(
        name: String,
        text: String,
    ) {
        runCatching { File("../.dsh-tmp", name).writeText(text) }
    }

    /**
     * 反编译文本渲染需要 IntelliJ `Application`（stub `getPsi` 链路），测试内创建最小核心环境。
     */
    private fun withCoreEnvironment(action: () -> Unit) {
        val disposable = Disposer.newDisposable("RealSdkDecompiledSignatureTest")
        try {
            CangJieCoreEnvironment.createForTests(disposable)
            action()
        } finally {
            val application = ApplicationManager.getApplication()
            if (application != null) {
                application.runWriteAction { Disposer.dispose(disposable) }
            } else {
                Disposer.dispose(disposable)
            }
        }
    }

    private companion object {
        const val DEFAULT_SDK_MODULES =
            "C:\\Users\\lin17\\.cangjie\\sdks\\cangjie-sdk-windows-x64-1.1.3\\cangjie\\modules\\windows_x86_64_cjnative"
    }
}
