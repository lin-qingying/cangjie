# SOURCE S3 Spawn actual argument and task owner

## Result

- Tested implementation SHA: `0743998a0a53cfc911b999320df8ccd63a0f8573`.
- `CfirSourceCanonicalGraphTest.spawnUsesNativeFutureTask`: 1/1 passed.
- `CfirSourceCanonicalGraphLightTreeTest.spawnUsesNativeFutureTask`: 1/1 passed.
- Total: 2 passed, 0 failed, 0 errors, 0 skipped. Gradle exit code 0; `BUILD SUCCESSFUL in 5m 12s`.
- The fixture contains two no-explicit-scheduler Spawn expressions. Explicit scheduler behavior is not covered.

## Implementation and review

The Future constructor base keeps the substituted formal `() -> T` parameter signature. Each generated `Argument` record now keeps the actual value expression type; Spawn passes the synthetic task's `closure () -> T` type explicitly. The synthetic task callable is indexed under the nearest lexical `CfirFunction` (or the current function when it is itself the owner), so a Spawn inside a local initializer is not attached to that initializer variable. The shared test helper checks wrapper/value type identity and actual-to-formal subtype compatibility. Spawn-specific assertions check the matching function signature fields and the distinct closure flags.

The change follows `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`: `src/Sema/Desugar/AfterTypeCheck/SpawnExpr.cpp` creates `FuncArg` from `task` and sets its type to `task->GetTy()`; `src/Modules/ASTSerialization/ExprWriter.cpp` serializes the argument node's type. This checkout is not a pinned SDK revision.

The source semantics, test semantics, and Kotlin API reviewers accepted the final production and test diff. The successful test preserves the expected `futureObj` owner and verifies the task callable's nearest-function owner and native outer declaration.

## Command and toolchain

Exact command: [`command.txt`](command.txt). Environment: Linux x86_64, Eclipse Temurin full JDK `21.0.13.1+2-LTS`, `javac 21.0.13.1`, Gradle wrapper `9.4.0`. The Cangjie SDK and `cjc` are unavailable in this environment; the test does not compile a program with the external SDK. This is not a JDK 17 run.

Only `:cfir:analysis-tests:test` was selected. The task graph executed 15 of 92 actionable tasks; `:chir:chir-tree`, `:chir:cfir2chir`, and `:compiler:jvm-codegen` compile tasks were `UP-TO-DATE`, and no backend test task or backend task action ran.

## Evidence files

- Full Gradle output: [`test.log`](test.log); exit code: [`test.exit`](test.exit).
- Tested SHA: [`tested-sha.txt`](tested-sha.txt); fixture digest: [`fixture-sha256.txt`](fixture-sha256.txt); environment: [`environment.txt`](environment.txt); UTC start/end: [`test-start-utc.txt`](test-start-utc.txt), [`test-end-utc.txt`](test-end-utc.txt).
- PSI and LightTree XML are in [`junit/`](junit/); their hashes are in [`junit/SHA256SUMS`](junit/SHA256SUMS).
- Test generation changed four unrelated LLT/Macro runner files. The exact patch and hash are preserved in [`generated-regeneration/`](generated-regeneration/); those generated outputs were restored after archiving.

## Earlier attempts retained separately

- On this tested source SHA `16a51649c3a0a8ef1308b4496e811e390992789f`, an initial Gradle invocation selected `/usr/lib/jvm/java-21-openjdk-amd64`, which lacked `javac`; it stopped during configuration and did not start JUnit. The original log and exit code are at the evidence directory root.
- The same SHA rerun with the full Temurin JDK compiled the code and ran both tests, but failed at `generated(task, enclosingFunction)`: indexing had attached the synthetic task callable to the local initializer variable. Both XML files and the complete failed log are preserved in [`rerun-temurin/`](rerun-temurin/). That failure exposed the production owner defect fixed in the tested SHA above.
- The preceding closure-type assertion failure on `da0da0480` remains preserved in [`../s3-spawn-no-scheduler-da0da0480/`](../s3-spawn-no-scheduler-da0da0480/).

This is a local no-scheduler Spawn slice only. It does not close SOURCE S3, SOURCE14, a complete original 70-item key, or the overall plan.
