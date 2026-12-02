# Filtered full frontend Linux verification

- Tested code SHA: `01935b415a2872035ea2048eee67ce0c9d5b48ef` (recorded in `actual-sha.txt`).
- Toolchain: Temurin JDK 21.0.13.1+2-LTS, Gradle 9.4.0, Cangjie SDK 1.1.0 cjnative (`tool-versions.txt`).
- Command: `command.sh`; init filter: `filter.init.gradle`; exit status: `0`.
- Result: 395 cases, 394 passed, 1 assumption skip, 0 failures, 0 errors. `BUILD SUCCESSFUL in 18m` is in `gradle.log`; all 25 JUnit XML files are under `test-results/`.
- Sole skip: `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()` (platform assumption).

The filter excludes `EmitJvmExecutionTest` and `ChirJvmCodegenPipelinePhaseTest`. The Gradle command excludes CHIR conversion/tree and JVM-codegen compile/resource/jar task paths. The final Gradle log has no CHIR/JVM-codegen project task records. No backend, Wasm, LLVM or native test was run.

Two earlier attempts did not reach Gradle terminal status or write JUnit XML; each raw log and its uncounted status are retained as `gradle-interrupted-attempt-1.log` and `gradle-interrupted-attempt-2.log`. They are not included in the result above. The counted run is the attached Gradle session that returned exit 0 and wrote all 25 XML files.

A complete SHA-256 inventory is `SHA256SUMS`. This local run does not wait on or depend on GitHub Actions.
