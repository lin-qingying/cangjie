package org.cangnova.cangjie.llvm.jni

import java.nio.file.Path

/** Resolve an LLVM command from its bin directory on the current host. */
internal fun Path.resolveLlvmExecutable(name: String): Path {
    val executable = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) "$name.exe" else name
    return resolve(executable)
}
