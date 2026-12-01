package org.cangnova.cangjie.codegen.structured

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/** Reproducible differential ABI probe against the released SDK, not a mock runtime. */
class CjNativeSdkTypeInfoProbeTest {
    @Test
    fun `released Linux x64 SDK confirms TypeInfo and GC bitmap storage`(@TempDir dir: Path) {
        val configured = System.getenv("CANGJIE_SDK_ABI_PROBE_HOME")
        assumeTrue(!configured.isNullOrBlank(), "set CANGJIE_SDK_ABI_PROBE_HOME to SDK 1.2.1")
        val sdk = Path.of(requireNotNull(configured)).toAbsolutePath()
        fun run(expected: Int, vararg command: String): String {
            val log = Files.createTempFile(dir, "command-", ".log")
            val process = ProcessBuilder(
                listOf("bash", "-c", "source \"\$1/envsetup.sh\" >/dev/null && shift && exec \"\$@\"", "sdk-probe", sdk.toString()) + command,
            ).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start()
            try {
                assertTrue(process.waitFor(60, TimeUnit.SECONDS), "command timed out: ${command.first()}")
                val output = Files.readString(log)
                assertEquals(expected, process.exitValue(), output)
                return output
            } finally {
                if (process.isAlive) process.destroyForcibly()
            }
        }

        val version = run(0, sdk.resolve("bin/cjc").toString(), "--version")
        assertTrue(version.contains("1.2.1 (cjnative)"), version)
        assertTrue(version.contains("x86_64-unknown-linux-gnu"), version)
        val source = dir.resolve("abi_probe.cj")
        Files.writeString(source, buildString {
            appendLine("package abi_probe")
            appendLine("public open class Base { public var number: Int32 = 11; public init() {} }")
            appendLine("public class Child <: Base { public let tail: Int64 = 31; public init() { super() } }")
            appendLine("public class Node { public var next: ?Node = None; public init() {} }")
            appendLine("public class Wide {")
            for (index in 0 until 63) appendLine("    public var scalar$index: Int64 = $index")
            appendLine("    public var reference: ?Wide = None")
            appendLine("    public init() {}")
            appendLine("}")
            appendLine("public func make(): Child { Child() }")
            appendLine("public func makeNode(): Node { Node() }")
            appendLine("public func makeWide(): Wide { Wide() }")
            appendLine("main(): Int64 {")
            appendLine("    let child = make()")
            appendLine("    let node = makeNode()")
            appendLine("    let wide = makeWide()")
            appendLine("    if (node.next.isNone() && wide.scalar42 == 42) { return Int64(child.number) + child.tail }")
            appendLine("    return 1")
            appendLine("}")
        })
        val temps = Files.createDirectory(dir.resolve("temps"))
        val exe = dir.resolve("abi_probe")
        run(0, sdk.resolve("bin/cjc").toString(), "-O0", "--save-temps", temps.toString(), "-o", exe.toString(), source.toString())
        run(42, exe.toString())
        val raw = mutableListOf<String>()
        val optimized = mutableListOf<String>()
        Files.list(temps).use { files ->
            for (file in files.filter { it.fileName.toString().endsWith(".bc") }.sorted().toList()) {
                val ir = run(0, sdk.resolve("third_party/llvm/bin/llvm-dis").toString(), file.toString(), "-o", "-")
                if (file.fileName.toString().endsWith(".opt.bc")) optimized += ir else raw += ir
            }
        }
        val rawIr = raw.joinToString("\n")
        val optIr = optimized.joinToString("\n")
        // 用 SDK 原生输出独立核对扩展记录：根类、直接父类、当前类的顺序和标志。
        assertTrue(rawIr.contains("%ExtensionDef = type { i32, i8, i8, i16, i8*, i8*, i8*, i8* }"), rawIr)
        for ((name, flag) in listOf("std.core:Object" to 1, "abi_probe:Base" to -121, "abi_probe:Child" to 7)) {
            val record = rawIr.lineSequence().first {
                it.startsWith("@\"abi_probe:Child_ed_$name\" = private global %ExtensionDef")
            }
            assertTrue(record.contains("{ i32 0, i8 1, i8 $flag, i16 0,"), record)
            assertTrue(record.contains("!inheritedType"), record)
        }
        assertTrue(rawIr.contains("!{!\"std.core:Object.ti\"}"), rawIr)
        assertTrue(rawIr.contains("!{!\"abi_probe:Base.ti\"}"), rawIr)
        val childExtensions = rawIr.lineSequence().first {
            it.startsWith("@NonExternalExtensionDefs = private global [4 x %ExtensionDef*]")
        }
        assertTrue(childExtensions.contains("Child_ed_std.core:Object") &&
            childExtensions.contains("Child_ed_abi_probe:Base") &&
            childExtensions.contains("Child_ed_abi_probe:Child") && childExtensions.contains("%ExtensionDef* null"), childExtensions)
        assertTrue(rawIr.contains("%TypeInfo = type { i8*, i8, i8, i16, i32, %BitMap*, i32, i8, i8, i16, i32*, i8*, i8*, i8*, %TypeInfo*, %ExtensionDef**, i8*, i8* }"))
        assertTrue(rawIr.contains("""target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-f80:128-n8:16:32:64-S128""""))
        assertTrue(rawIr.contains("""@"abi_probe:Child.ti.offsets" = private unnamed_addr constant [2 x i32] [i32 0, i32 8]"""))
        val child = optIr.lineSequence().first { it.startsWith("""@"abi_probe:Child.ti" = global %TypeInfo""") }
        assertTrue(child.contains("i16 2, i32 16, %BitMap* inttoptr (i64 -9223372036854775808 to %BitMap*)"), child)
        val node = optIr.lineSequence().first { it.startsWith("""@"abi_probe:Node.ti" = global %TypeInfo""") }
        assertTrue(node.contains("i16 1, i32 8, %BitMap* inttoptr (i64 -9223372036854775807 to %BitMap*)"), node)
        val bitmap = optIr.lineSequence().first { it.startsWith("""@"abi_probe:Wide.ti.bitmap" = """) }
        assertTrue(bitmap.contains("i32 8, i8 0, i8 0, i8 0, i8 0, i8 0, i8 0, i8 0, i8 -128"), bitmap)
        assertTrue(rawIr.contains("@llvm.cj.malloc.object"))
        assertTrue(optIr.contains("@llvm.cj.gc.statepoint") && optIr.contains("@CJ_MCC_NewObject"))

        // Check binary symbol sizes in addition to textual IR, using the SDK's actual output.
        val symbols = run(0, "nm", "-S", exe.toString()).lineSequence()
            .map { it.trim().split(Regex("\\s+")) }.filter { it.size == 4 }.associate { it[3] to it[1].toLong(16) }
        for (name in listOf("Base", "Child", "Node", "Wide")) {
            assertEquals(96L, symbols["abi_probe:$name.ti"], name)
        }
        assertEquals(12L, symbols["abi_probe:Wide.ti.bitmap"])
    }
}
