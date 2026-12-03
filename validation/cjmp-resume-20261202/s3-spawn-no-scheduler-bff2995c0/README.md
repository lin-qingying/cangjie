# SOURCE S3 Spawn native-outer assertion attempt

- Tested commit: `bff2995c0` (full SHA in [`tested-sha.txt`](tested-sha.txt)).
- Fixture SHA-256: `bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a`.
- Exact command: [`command.txt`](command.txt); full output: [`test.log`](test.log); exit code: [`test.exit`](test.exit); PSI and LightTree JUnit XML are preserved beside this file.
- Result: both selectors ran and failed (2 failed, 0 passed, 0 skipped); Gradle exited 1 after 1m10s. The assertion failure is in the shared handler's unconditional `nativeOuterOf == null` check. The generated task is a `CfirAnonymousFunction`; `nativeOuterOf` skips its enclosing lambda and returns the enclosing source function. The assertion text and intent apply to local variables, so the test should scope that null check to `CfirVariable`. No Spawn canonical-graph assertion after the handler loop was reached.
- Independent SOURCE, Kotlin API, and test reviews ACCEPTed the interpretation: scope the null check to `CfirVariable` and assert the task's native outer is `submit`. That test-only correction is currently in the working tree and has not yet been tested. No production change has been made for this failure.
- Environment: Linux x86_64; Eclipse Temurin full JDK `21.0.13.1+2-LTS`, `javac 21.0.13.1`; Gradle wrapper `9.4.0`; `cjc` absent and no Cangjie SDK available.
- Only `:cfir:analysis-tests:test` was selected; no backend test task was selected. The task graph executed 4 tasks and left 88 up-to-date.
- Four unrelated generated LLT/Macro runner edits are preserved in [`generated-regeneration/unrelated-generated-regeneration.patch`](generated-regeneration/unrelated-generated-regeneration.patch) with its SHA-256; only those generated outputs were restored after the patch was saved.
- Explicit scheduler Spawn remains outside this fixture and unverified.
