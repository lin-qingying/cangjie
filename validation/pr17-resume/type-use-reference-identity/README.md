# Frozen type-use source reference identity: local providers run

- Base commit: `d0df1e652fe1fcf8831bc2ede662e0e10ab0f6b8` on `codex/cjmp-main-integration`.
- The passing run used that base plus `worktree.patch` (SHA-256 `6f4bdbb8b388f9ca60938d42b40f27d6688168b00d6732185d8120eaaa85a6ea`). This is an uncommitted-worktree result, not a result for a commit SHA.
- Environment: Linux, Eclipse Adoptium JDK `21.0.13+9`, Gradle `9.4.0`. No Cangjie SDK is required for this providers test.
- Command: `:cfir:providers:test --tests org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputSnapshotTest`.
- Result: `BUILD SUCCESSFUL`; 65 tests passed, 0 failed, 0 skipped. The added test verifies that a frozen semantic type use retains the exact originating `CfirTypeRef` identity and its Cone target.
- An initial attempt reached test-source compilation but failed because the test used an unavailable JUnit helper. That attempt is retained under `attempt-1/`; the test was corrected and the successful run above was rerun locally.
- The complete Gradle logs, environment, exit statuses, JUnit XML, source patch and SHA-256 inventory are retained here.
- This verifies the providers identity contract only. It does not implement or close R41 Core definition output, per-use CURRENT/FILE authorization, or the broader SOURCE acceptance.

## Committed SHA rerun

- Commit tested: `42646c00f0e4859feb03f47f2bd61208063db497`.
- A first invocation on this SHA was `UP-TO-DATE`, and a `cleanTest` retry restored the result `FROM-CACHE`; both checks are retained but are not counted as test execution.
- The recorded execution used `:cfir:providers:cleanTest :cfir:providers:test --tests org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputSnapshotTest` with `--no-build-cache`, Linux, Eclipse Adoptium JDK `21.0.13+9`, and Gradle `9.4.0`.
- Result: the task executed and `BUILD SUCCESSFUL`; 65 tests passed, 0 failed, 0 skipped. See `commit-42646c00/` for the execution log, the two non-executing checks, environment, exit status, and JUnit XML.
