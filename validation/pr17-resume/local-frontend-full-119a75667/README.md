# Local full frontend module regression at PR SHA 119a75667

- Tested SHA: `119a75667a391ecf2cdd60a2493a0a8470dd9eea`.
- Command: `command.sh`; runs `:compiler:frontend:test` with `filter.init.gradle` and explicit CHIR/JVM-codegen task exclusions.
- Result: `BUILD SUCCESSFUL in 23m 15s`; 395 tests, 394 passed, 0 failed, 0 errors and 1 platform assumption skip across 25 JUnit XML files. `CjmpTwoPhaseCompilationTest` passed 93/93.
- The only skipped test is `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()` because its Windows long-path assumption is false on Linux.
- The filter excludes `EmitJvmExecutionTest` and `ChirJvmCodegenPipelinePhaseTest` per the user's instruction to skip backend work. CHIR/JVM-codegen task paths are explicitly excluded. The actual Gradle task stream has zero backend-named task records; only `:compiler:frontend:test` executed (133 other actionable tasks were up-to-date).
- Tool versions, SDK core CJO checksum, command, raw Gradle stream, dry-run, all JUnit XML, task audit and hashes are retained here.
