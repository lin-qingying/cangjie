# Flatc CI task input/output collision

## Finding and change

The affected workflows stage and verify `flatbuffers-gen/build/flatc/flatc`, then pass that same path with `-Pcangjie.flatc.path`. `LocateFlatcTask` models `configuredFlatcPath` as an optional `@InputFile` and `flatcPath` as an `@OutputFile`; declaring one path as both caused Gradle input validation to report the configured file missing before the task action could reuse it.

At commit `801f5a70aa21eead1155ad3bf7d3bfc1400bc64b`, the task registration now leaves `configuredFlatcPath` unset when the configured path and task output have the same normalized absolute path. The task action then verifies and reuses the existing output. A distinct configured path remains an input and follows the existing validation/copy path.

## Task-level verification

Primary tested local commit: `801f5a70aa21eead1155ad3bf7d3bfc1400bc64b`, tree `75cb59f86ae4c5281fb4330f132b29b7fa64634c`. PR #20 carries the same `flatbuffers-gen/build.gradle.kts` blob in commit `1f796ac9cf9bc157f02b0498e341e6fca0efebf5`.

| Invocation | Result | Evidence |
| --- | --- | --- |
| `:flatbuffers-gen:locateFlatc --rerun` with `-Pcangjie.flatc.path` equal to the task output | Exit 0; task action printed `Reusing cached flatc`. | `jdk21-attempt/gradle-same-path-forced.log`, `same-path-forced-exit-code.txt` |
| Same path without `--rerun` | Exit 0; `:flatbuffers-gen:locateFlatc UP-TO-DATE`. | `jdk21-attempt/gradle-same-path-repeat.log`, `same-path-repeat-exit-code.txt` |
| `:flatbuffers-gen:locateFlatc --rerun` with a distinct verified source path under `/tmp/cangjie-flatc-ci-fix/flatc` | Exit 0; task action printed `Using configured flatc`. | `jdk21-attempt/gradle-different-path-forced.log`, `different-path-forced-exit-code.txt` |

The run used Linux amd64, Eclipse Temurin JDK `21.0.13.1+2-LTS`, Gradle `9.4.0`, and flatc `25.2.10`. No Cangjie SDK was configured; the locator task does not require it. The task-level test did not run backend tasks. The repository default Java toolchain remains JDK 17; this verification used a JDK 21 launcher and does not claim a JDK 17 run.

An initial attempt with the environment's default Java runtime stopped during build configuration because that installation lacked `javac`; its log and exit code are retained at this directory's parent. `jdk21-attempt/gradle-locate-flatc.log` is an exploratory successful run made before the CI fix was committed, so it is not the primary evidence. The primary evidence above uses the full cached JDK and exact committed CI fix.

The independent KotlinParityGatekeeper review returned ACCEPT. It noted that path normalization covers the identical CI path; symlink/hardlink aliases are not detected by this comparison and are outside the observed CI configuration.

This local Gradle task check confirms the task-level fix. The PR #20 Actions run after pushing the fix is still required to verify the GitHub workflow end to end.
