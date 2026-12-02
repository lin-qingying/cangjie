# Current frontend module run

- Tested commit: `7b6f943159cacabba738da630053bb9a02e0e921`.
- Command: `./command.sh`; it runs `:compiler:frontend:test` with `filter.init.gradle` and the explicit CHIR/JVM-codegen task exclusions in the script.
- Result: `BUILD SUCCESSFUL in 18m 54s`; 25 JUnit reports, 395 tests, 394 passed, 0 failed, 0 errors, 1 platform-assumption skip. `CjmpTwoPhaseCompilationTest` passed all 93 tests.
- The skipped case is `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()`.
- The test filter excludes `EmitJvmExecutionTest` and `ChirJvmCodegenPipelinePhaseTest`. The actual task stream contains no backend task actions. The seven native-compile-plugin build-tool records are SKIPPED, UP-TO-DATE, or NO-SOURCE.
- Tool versions and Core CJO checksum are in `environment.txt`; the raw Gradle stream, JUnit XML, parsed totals, task audit, and hashes are retained here.

`dry-run.log` preserves an initial shell setup failure (`LD_LIBRARY_PATH` was unset) and the following successful dry-run. The script was corrected to initialize the variable, and the complete successful dry-run output is also saved as `dry-run-success.log`. The failed attempt did not start Gradle or execute a test.
