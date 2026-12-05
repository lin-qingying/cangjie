# S2 coalescing/PCLA final-SHA targeted test

- Tested source SHA: `bb4e553f3dac00056e4dd4b80e10ef0ed91c6015` (PR #20 branch tree after the reviewed S2 formatting and CI changes).
- Command: `bash ./gradlew --no-daemon :cfir:resolve:test --tests org.cangnova.cangjie.cfir.resolve.body.CfirCoalescingValuePublicationTest --console=plain --no-parallel --max-workers=1 --stacktrace`.
- Result on full JDK: 7 tests, 0 failures, 0 errors, 0 skipped; `BUILD SUCCESSFUL in 5m 33s`. See `rerun-full-jdk/gradle.stdout.log`, `rerun-full-jdk/gradle.stderr.log`, `rerun-full-jdk/junit.xml`, and `rerun-full-jdk/exit-code.txt`.
- Environment: Eclipse Temurin JDK `21.0.13.1+2-LTS` full JDK (`javac 21.0.13.1`), Gradle `9.4.0`, Linux amd64. Cangjie `cjc`/SDK was unavailable; this synthetic CFIR test does not call it. The repository's declared default toolchain is JDK 17; this run is not evidence of a JDK 17 test.
- The first attempt used system OpenJDK runtime `21.0.12.1` without `javac` and stopped during Gradle toolchain resolution before JUnit. Its command, environment, logs, and exit code are preserved under `runtime-only-attempt/`; it is not counted as a test result.
- Scope remains one regression slice: coalescing value publication and PCLA pending-call ownership. It does not close full SOURCE S2 or any of the original 70 items.
