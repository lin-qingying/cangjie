# S2 owned graph focused regression evidence

## Passing run

The exact tested source SHA is `a0f37eac63b218c43d66417b11843f9e4faa5fc4` (commit `test(cfir): fix function target test fixture import`). Both commands below ran locally on Linux amd64 in separate, sequential Gradle invocations:

| Task | JUnit result | UTC window | Evidence |
| --- | --- | --- | --- |
| `:cfir:cfir-tree:test` filtered to `CfirOwnedGraphCopyTest`, `CfirEvaluatedInitializerCopyTest`, and `CfirFunctionTargetCopyTest` | 31 tests; 0 failures, errors, or skips | `2026-12-02T11:11:48Z`–`11:12:28Z` | [JUnit XML](run-tree-a0f37ea/junit/), [stdout](run-tree-a0f37ea/gradle-test.stdout.log.gz), [stderr](run-tree-a0f37ea/gradle-test.stderr.log.gz) |
| `:cfir:resolve:test` filtered to `CfirOwnedGraphCandidateGuardTest` | 1 test; 0 failures, errors, or skips | `2026-12-02T11:12:53Z`–`11:14:21Z` | [JUnit XML](run-resolve-a0f37ea/junit/), [stdout](run-resolve-a0f37ea/gradle-test.stdout.log.gz), [stderr](run-resolve-a0f37ea/gradle-test.stderr.log.gz) |

Each run has its exact command, SHA, Java/Javac/Gradle versions, SDK setting, start/end time, exit code, and raw stdout/stderr under its directory. The tree XML suite counts are 28 + 1 + 2; the resolve guard is 1. This is 32 selected tests across the two runs, not a full-module test total.

Toolchain: Eclipse Temurin full JDK `21.0.13+9-LTS`, `javac 21.0.13`, Gradle `9.4.0`. `CANGJIE_CJD_SDK_DIR` was unset; these tests do not invoke the Cangjie compiler. The repository AGENTS default is JDK 17, so this evidence does not claim a JDK 17 run.

Only `:cfir:cfir-tree:test` and `:cfir:resolve:test` were selected as test tasks. The resolve classpath used several production JAR dependencies that Gradle reported `UP-TO-DATE`, including CHIR/JVM-codegen JARs; no backend test task was selected or executed.

Local ktlint `1.8.0` checked all 10 Kotlin/Kotlin DSL files changed against `origin/main` at the same SHA and exited `0`; the file list, command, binary checksum, and output are in [ktlint evidence](ktlint/).

## Preserved failed attempt

At SHA `98c2fe5a1a6ebf6f6f39825cade50575c8aee731`, `:cfir:cfir-tree:compileTestKotlin` failed before JUnit because `CfirFunctionTargetCopyTest` imported `CfirSourceModuleData` from the wrong package. The actual definition is in `org.cangnova.cangjie.cfir.common`; commit `a0f37eac` corrects only that import and its ordering. The failed attempt's full raw logs and exit code remain under [run-tree](run-tree/); it has no JUnit result and is not counted as a test run.

The initial process preflight stopped before launching Gradle after a `pgrep` pattern matched its own shell and an idle daemon. Its output is preserved in [preflight-not-run](preflight-not-run/) and is not test evidence. The first direct `./gradlew --version` probe also hit the non-executable wrapper bit; the accurate version record was captured with `bash ./gradlew --version` under the Temurin JDK and is retained at the directory root.

SHA-256 digests of the raw logs and JUnit XML (plus compressed log copies) are in [checksums.sha256](checksums.sha256). No prior evidence was overwritten.

## Scope boundary

This evidence strengthens S2 owned-copy regression coverage for `Evaluated.result`, function-target role/owner rebinding, and the resolve candidate guard. It does not close full S2, SOURCE S1–S7, P8, any complete 70-item row, or the overall goal. Production analysis rebuild/readiness, complete generated-field coverage, and formal SOURCE/consumer wiring remain open.
