# SOURCE S3 Spawn no-scheduler attempt

- Tested commit: `b5caca3ee9439bf9c924013712d501b09c351a16`.
- Fixture SHA-256: `bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a`.
- Exact test command: [`command.txt`](command.txt).
- Result: PSI and LightTree selectors both ran and failed (2 failed, 0 passed, 0 skipped); Gradle exited 1 after 4m57s. JUnit XML is preserved beside this file; the full log is [`test.log`](test.log).
- Failure point: both tests stopped in the shared handler's generated-declaration type assertion, before `CanonicalGraphAssertions` ran. The assertion compared a `CfirFunction.returnTypeRef` (`Unit`/`Int64`) with `CfirExportAnalysis.declarationTypeOf`, which correctly returns a full `ConeFunctionType` (`() -> Unit`/`() -> Int64`). This attempt therefore provides no pass evidence for the Spawn graph assertions and does not identify a production Spawn failure.
- The test-only assertion correction checks exported function parameter/return types and ABI/vararg flags; independent test, SOURCE, and Kotlin API reviews accepted it. The correction has not yet been tested.
- Environment: Linux x86_64; Eclipse Temurin full JDK `21.0.13.1+2-LTS`, `javac 21.0.13.1`; Gradle wrapper `9.4.0`; `cjc` is absent and no Cangjie SDK was available. This is not a JDK 17 or SDK compile result.
- Only `:cfir:analysis-tests:test` was selected; no backend test task was selected. The task graph executed 15 tasks, reused 1 from cache, and left 76 up-to-date. `:chir:*` and `:compiler:jvm-codegen:*` entries were only `UP-TO-DATE`, `NO-SOURCE`, or `SKIPPED`; no backend task action ran.
- Direct `./gradlew` startup returned 126 because the workspace wrapper file lacks the executable bit. That attempt is preserved under [`attempt-direct-exec/`](attempt-direct-exec/). The test was then run with `bash ./gradlew`.
- Test-runner generation changed four unrelated generated LLT/Macro files. Their exact diff is preserved at [`generated-regeneration/unrelated-generated-regeneration.patch`](generated-regeneration/unrelated-generated-regeneration.patch), SHA-256 `3d0a2a08180f432f6166710624e2734591098f4d01a602a5af4385255f9fe481`; only those generated outputs were restored after the patch was saved.
- Explicit scheduler Spawn remains outside this fixture and unverified.
