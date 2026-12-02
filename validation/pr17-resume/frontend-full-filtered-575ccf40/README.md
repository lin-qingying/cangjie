# Filtered Linux frontend regression at the final test SHA

## Tested state and result

- Branch: `codex/cjmp-main-integration`.
- Tested code SHA: `575ccf40ef14688fe293571f1d38aaaae5d5d9fe`.
- Command: [`command.sh`](command.sh), with the test exclusions in [`filter.init.gradle`](filter.init.gradle).
- Result: `BUILD SUCCESSFUL` in 17m48s; exit status 0; 395 tests across 25 JUnit XML reports, 394 passed, 0 failed, 0 errors, 1 platform assumption skip.
- The single skip is `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()`. Its source explicitly assumes Windows; the host was Linux.
- `CjmpTwoPhaseCompilationTest` ran all 93 tests successfully. One long case, `specific features stay scoped to their source package`, was observed executing its CFIR import-conflict checks; it completed within the successful run.

The complete Gradle output is [`gradle-frontend-full-filtered-575ccf40.log`](gradle-frontend-full-filtered-575ccf40.log), raw XML is in [`junit/`](junit/), and a compact count is in [`results-summary.txt`](results-summary.txt). The measured environment and the task-graph audit are recorded in [`environment.txt`](environment.txt) and [`task-audit.txt`](task-audit.txt).

## Scope

The `:compiler:frontend:test` task was run with a 2 GiB worker and `cleanTest`, `--no-build-cache`, and `--no-configuration-cache`. Following the user's instruction to skip all backend work, the init script filters these two test classes:

- `org.cangnova.cangjie.frontend.pipeline.EmitJvmExecutionTest`
- `org.cangnova.cangjie.frontend.pipeline.ChirJvmCodegenPipelinePhaseTest`

The task invocation also excludes compilation/resource/jar tasks for `:compiler:jvm-codegen`, `:chir:cfir2chir`, and `:chir:chir-tree`. The dry-run contained no task records for those backend projects, and neither the actual task stream nor the JUnit output contains those projects or test classes. No Wasm, LLVM, Cangjie native-backend, or backend test task ran. The `native-compile-plugin` records in the dry-run are Gradle build-convention plugin setup tasks, not Cangjie native compilation.

This is the complete frontend test module after removing the two backend-path test classes requested by the user. It does not claim backend acceptance. LSP remains user-owned. No GitHub Actions run was needed to obtain these local test results.

## Remaining acceptance

This frontend regression does not close the broader Core/Position authorization matrix, every main/R41/R42 testcase-key comparison, the original 70-item/P0–P10 plan, or SOURCE S0–S7. Keep PR #17 Draft and do not merge until the remaining acceptance work is resolved and the user confirms final merge.
