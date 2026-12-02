# SOURCE S3: `Perform` canonical call

## Code revision and review

- Tested code SHA: `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96`.
- Base: `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`.
- Commit `c3fce48ab` is pushed to the existing PR #20 branch `codex/cjmp-post-pr17-followup-20261202`. PR #20 remains open and Draft.
- The SOURCE producer resolves `stdx.effect.HandlerFrame` through the symbol provider, gets its declared `perf` member from the member scope, and emits the class-qualified generic `Member` + `Call` with `<Command, Result>` type arguments and the original command argument.
- The fixture is now `perf.cj`; its `stdx.effect` declarations are test-only structural stand-ins. No official SDK symbol integration is claimed.
- Cangjie semantic review, Kotlin API review, and generated test-runner review all ACCEPTed the final changes. Reviews made no edits.

## Targeted test

Command: see [`command.txt`](command.txt). It ran only:

- `CfirSourceCanonicalGraphTest.performUsesNativeCanonicalCall`
- `CfirSourceCanonicalGraphLightTreeTest.performUsesNativeCanonicalCall`

Result: **2 passed, 0 failures, 0 errors, 0 skipped**. Gradle exited 0 with `BUILD SUCCESSFUL in 1m 45s`; 4 tasks executed and 144 were up-to-date. The JUnit XML files are in [`junit/`](junit/), with the parsed totals in [`test-summary.txt`](test-summary.txt).

The Gradle output listed 15 CHIR/JVM-codegen/backend dependency task states. All were `UP-TO-DATE`, `NO-SOURCE`, or `SKIPPED`; [`backend-task-actions.txt`](backend-task-actions.txt) is empty. No backend test was selected.

## Changed-line KtLint

KtLint 1.8.0 used the repository's `.github/scripts/check_ktlint_diff.py` against the exact tested SHA and base. It checked 37 changed Kotlin files and found **no violations on changed lines**. Command, exit code, checked-file list, summary log, and compressed raw report are retained here.

## Toolchain and SDK

- Linux x86_64.
- Gradle 9.4.0.
- Gradle test daemon: Eclipse Temurin full JDK `21.0.13.1+2-LTS`; `javac 21.0.13.1`.
- The Gradle launcher JVM was Debian OpenJDK `21.0.12.1`; the explicit `org.gradle.java.home` selected Temurin for the test daemon.
- The repository baseline is JDK 17; this run is not JDK 17 evidence.
- `cjc` is unavailable and `CANGJIE_STDLIB_MODULE` is unset. No Cangjie SDK was used.

## CI snapshot

At `2026-12-02 22:45:18 UTC`, PR #20's commit-message check and KtLint were successful. CodeQL, Qodana, and main-tests were still running. The main-tests job logs were not inspected. The CodeQL run is being tracked because the prior CodeQL attempt failed at flatc release metadata with HTTP 403; the workflow now prepares verified flatc before initialization. See [`github-ci-snapshot.txt`](github-ci-snapshot.txt) for run IDs and outcomes at that time.

## Scope and remaining work

This closes one structural S3 regression slice only. S3, SOURCE14, CJO production serialization/consumption, the P0–P10 acceptance gates, and all 70 original items remain open. The project ledger remains 0/70 fully closed, 17 explicitly incomplete, and 53 requiring current-SHA/original-testcase-key revalidation. The next implementation pointer remains the uncovered SOURCE S3 canonical-node and formal-consumer work; LSP is paused and backend work is skipped.

Earlier failed attempts remain in their SHA-specific directories and are not folded into this successful result. The renamed fixture's SHA-256 remains `241ba8dcf416b3db53d040f83d7829cfbf2ec71ddd34c5a6a292bbc11e280011`.
