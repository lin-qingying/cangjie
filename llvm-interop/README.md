# LLVM Interop Modules

`llvm-interop` 提供仓颉编译器在 JVM 内调用 LLVM 的基础设施，包含两个子模块：

- `llvm-interop-api`: 纯 Kotlin API 层，定义句柄、上下文、模块、Builder 和异常体系。
- `llvm-interop-jni`: JNI 绑定实现，负责原生库加载与 LLVM C API 桥接。

## 目录结构

```text
llvm-interop/
├── llvm-interop-api/
└── llvm-interop-jni/
    ├── native/               # JNI C++ 代码（Gradle nativeCompile 构建）
    ├── src/.../jni/          # Kotlin JNI 声明与加载器
    └── tests/...             # 单测和集成测试
```

## 构建方式

在仓库根目录执行：

```bash
./gradlew :llvm-interop:llvm-interop-jni:nativeCompile
./gradlew :llvm-interop:llvm-interop-jni:aggregateNativeArtifacts
```

`nativeCompile` 由 `native-compile-plugin` 驱动。LLVM 查找优先级：

1. `-Pllvm.dir=<path>`
2. 环境变量 `LLVM_DIR`
3. `llvm-config --prefix`
4. 平台默认路径

若找不到 LLVM 开发库，任务会跳过并输出告警，不阻断 Kotlin 编译。

### Windows（MSVC ABI）

完整 LLVM SDK 需提供 `include/llvm-c/Core.h`、`include/llvm/`、`bin/llvm-config.exe` 和 LLVM C++ 组件静态库（`LLVM*.lib`）。仅安装 Clang 或 `LLVM-C.dll` 不足以构建结构化 JNI 后端。

当 SDK 自带 Clang 与本机 Visual Studio 不兼容时，可用 `-Pllvm.compiler` 单独指定宿主 Clang C++ 驱动，而不更换 LLVM SDK：

```powershell
.\gradlew.bat :llvm-interop:llvm-interop-jni:aggregateNativeArtifacts `
  "-Pllvm.dir=<LLVM SDK>" `
  "-Pllvm.compiler=<clang++.exe>"
```

MSVC ABI 构建默认使用 DLL CRT（`/MD`）。自行构建的 SDK 可通过 `-Pllvm.msvc.runtime=static`（`/MT`）、`dll_dbg` 或 `static_dbg` 指定与 SDK 一致的 CRT。原生后端的 LLVM C/C++ API 应链接到同一套 LLVM 组件库。

集成测试还需 `opt.exe`、`lli.exe`、`llvm-config.exe` 等工具。`CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION` 应为实际链接的 LLVM SDK 主版本，而非宿主 Clang 版本。

## 运行 JNI 集成测试

通过 Gradle 运行 `test` 时集成测试自动启用：构建脚本使 Test 任务依赖 `aggregateNativeArtifacts`（先编译原生库），并设置系统属性 `cangjie.llvm.jni.integration=true` 与 `cangjie.native.home=<build 目录>`。

在 Gradle 之外直接运行测试（如 IDE 内）时，需先完成 `nativeCompile`，再设置：

- `CANGJIE_LLVM_JNI_INTEGRATION=true`
- `CANGJIE_LLVM_JNI_LIBRARY_PATH=<native library absolute path>`（或 `CANGJIE_NATIVE_HOME`）

执行：

```bash
./gradlew :llvm-interop:llvm-interop-jni:test --tests "org.cangnova.cangjie.llvm.jni.LlvmNativeIntegrationTest"
```

## 与 codegen 集成

`compiler/codegen` 通过 `LlvmBackendFactory` 创建 `JniLlvmBackend`。当前 `LlvmBackendKind` 只有 `JNI`：请求 bitcode 或 object code 时会初始化 JNI 后端并校验所需 LLVM 主版本；不存在文档化的内存后端降级路径。
