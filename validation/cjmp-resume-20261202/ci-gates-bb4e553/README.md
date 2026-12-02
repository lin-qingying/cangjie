# PR #20 CI gate repairs

- Base: `51d08b6d30c4471b50daac1a56aac79049bad6b9`.
- Tested source SHA: `bb4e553f3dac00056e4dd4b80e10ef0ed91c6015`.
- ktlint `1.8.0` checked all 22 Kotlin/Kotlin DSL files changed by the PR. There were 5,459 full-file findings outside the changed lines and zero findings on added/modified lines; exit code 0. The report and changed-file list are retained here.
- The gate runs ktlint separately for each file and validates each process result and output. A synthetic mixed case (one invocation exits 1 without a parseable finding; remaining invocations report only old findings) returned 1 as expected. See `synthetic-fail-open.log` and `.exit`.
- The repository Conventional Commit checker validated all 37 PR commit subjects after rewriting the 11 nonconventional titles. `git diff backup/pr20-before-reword-20261202 HEAD` was empty, so the tree is unchanged by history rewording.
- CodeQL's prior `autobuild` failed while compiling the unrelated `compiler:frontend:compileTestKotlin` source `MacroSdkSelectionTest.kt:165`; it did not execute tests. The workflow now uses manual build mode and runs production `assemble` between CodeQL init/analyze. A subagent reviewed the CodeQL workflow and accepted it. The post-push GitHub run is still needed to verify this workflow change.
- Actual failing `tests/**` jobs from the old PR head are not classified as CI infrastructure repairs and are not claimed as passed here.
