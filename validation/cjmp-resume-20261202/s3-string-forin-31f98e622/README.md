# SOURCE S3 String ForIn

## Code and review

- Tested code SHA: `31f98e6223c9de24bfce71457d7e6002e51c758c`.
- The canonicalizer now recognizes `std.core.String` through the shared classifier `classId`, which includes `ConeStructType`.
- String subscript lookup selects the String declaration named by `OperatorNameConventions.GET` with one `Int64` parameter. The SOURCE member field remains the native literal `[]`, and its reference target is the actual String declaration.
- The PSI and LightTree assertions check the native `STRING` loop shape, `iter/tmp/end` order, evaluation of the iterable once, the `String.size` getter, and binding through String `[]` while retaining the original loop body.
- Source review and test review both ACCEPTed the final implementation and the distinction between SOURCE field name `[]` and CFIR symbol name `GET`.

## Verification

Command:

```text
bash ./gradlew :cfir:analysis-tests:test --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphTest.stringForInUsesNativeCanonicalShape --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphLightTreeTest.stringForInUsesNativeCanonicalShape --console=plain
```

Result: **2 passed, 0 failed, 0 errors, 0 skipped**. Each frontend path ran one test. Gradle exited `0` with `BUILD SUCCESSFUL in 2m 14s` (`5 executed`, `87 up-to-date`). The complete output and exact exit code are in [`test/`](test/); individual JUnit results are in [`test/junit/`](test/junit/).

Changed-line KtLint 1.8.0 checked 43 changed Kotlin files and found no changed-line violations. Its command, input file list, report, and exit code are in [`ktlint/`](ktlint/). At `2026-12-03T02:32:57Z`, GitHub KtLint (run [47019372021](https://github.com/lin-qingying/cangjie/actions/runs/47019372021)), commit-message check ([47019371927](https://github.com/lin-qingying/cangjie/actions/runs/47019371927)), and CodeQL ([47019371793](https://github.com/lin-qingying/cangjie/actions/runs/47019371793)) had passed; Qodana ([47019371787](https://github.com/lin-qingying/cangjie/actions/runs/47019371787)) was in progress and `main-tests` ([47019372028](https://github.com/lin-qingying/cangjie/actions/runs/47019372028)) was queued. The status response is saved in [`ci-snapshot.json`](ci-snapshot.json). No main-tests failure detail was inspected.

## Toolchain and scope

- Linux x86_64; Eclipse Temurin full JDK `21.0.13.1+2-LTS`, `javac 21.0.13.1`; Gradle `9.4.0`.
- JDK 17 and the Cangjie SDK/`cjc` are not installed in this environment. The harness fixture declares language version 1.1.3; this is not SDK compilation evidence.
- No backend test was selected. Transitive `:chir:*` and `:compiler:jvm-codegen:*` compile tasks shown in the log were `UP-TO-DATE`/`NO-SOURCE`; no backend task action ran.
- This proves the direct `String` fixture in PSI and LightTree. General `[]` overload resolution and alias expansion when `expandTypeAliasesInTypeResolution=false` remain outside this slice. The fixture uses a simple binding and does not cover guarded patterns or loop jumps.

## Preserved failed attempts and generator output

- The first test at `9ea55103b` failed in both frontends because `ConeStructType<String>` fell through to the `Iterator<UInt8>` path. Its logs and JUnit XML are preserved in [`../s3-string-forin-9ea55103/test/`](../s3-string-forin-9ea55103/test/); the focused diagnostic confirming `iterableType=struct std/core/String` is in [`../s3-string-forin-9ea55103/root-cause-debug-jdk21/`](../s3-string-forin-9ea55103/root-cause-debug-jdk21/).
- The intermediate tested SHA `f0daba5c9` fixed type recognition but still failed because CFIR stores the operator under `GET`. Its complete log and JUnit XML are preserved in [`../s3-string-forin-f0daba5c9/test/`](../s3-string-forin-f0daba5c9/test/).
- The test task regenerates runners and reformats four unrelated LLT/macro generated files. The exact diff is preserved in [`test/generated-regeneration/after.patch`](test/generated-regeneration/after.patch), SHA-256 `3d0a2a08180f432f6166710624e2734591098f4d01a602a5af4385255f9fe481`. These files were clean before the first generation run; after archiving the diff, only those known generator side effects were restored.

## Overall status

This is one SOURCE S3 slice. S3 and the original 70-item plan remain open. The progress ledger remains `0/70` closed by full item acceptance, `17` explicitly incomplete, and `53` awaiting current evidence. LSP remains paused and backend work remains skipped.
