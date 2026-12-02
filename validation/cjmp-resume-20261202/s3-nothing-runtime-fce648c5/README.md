# SOURCE S3 `is/as Nothing` final-SHA evidence

- **Tested code SHA:** `fce648c5260bcd4b05cf530a126577fa089ba7b5`
- **Base:** `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`
- **Result:** four selected tests passed; one generated without-alias-expansion case was skipped by its type-alias-only assumption; zero failures and errors. Gradle exit code: `0`.
- **Core tests:** `CfirSourceCanonicalGraphTest.nothingTypeOperations` (PSI) and `CfirSourceCanonicalGraphLightTreeTest.nothingTypeOperations` (LightTree), 2/2 passed.
- **Generated diagnostics2 tests:** PSI and LightTree `testNothingTypeOperations`, 2/2 passed. The generated without-alias-expansion runner reports one skip because `OnlyTestsWithTypeAliasesMetaConfigurator` requires a fixture with type aliases; `nothingTypeOperations.cj` has none.
- **Gradle:** [exact command](command.txt), [full output](test.log), [exit code](exit-code.txt), [task-graph command](task-graph/command.txt), [task-graph output](task-graph/task-graph.log), [task-graph exit code](task-graph/exit-code.txt). The dry-run and actual log contain no `:chir:*` or `:compiler:jvm-codegen:*` tasks. The command explicitly excludes backend compile tasks.
- **JUnit XML:** [canonical PSI](junit/canonical-graph-psi.xml), [canonical LightTree](junit/canonical-graph-light-tree.xml), [generated diagnostics PSI](junit/generated-diagnostics-psi.xml), [generated diagnostics LightTree](junit/generated-diagnostics-light-tree.xml), [expected alias-only skip](junit/generated-without-alias-expansion-skipped.xml).
- **Environment:** Linux x86_64; Eclipse Temurin full JDK `21.0.13+9-LTS`, `javac 21.0.13`; Gradle `9.4.0`. Repository baseline JDK 17 was not used. `cjc` was not on PATH; no Cangjie SDK was invoked. The test harness language version `1.1.3` is not evidence that this fixture was compiled by the official SDK.
- **Fixture:** `cfir/analysis-tests/testData/diagnostics2/common-specific/source-expression-export/nothingTypeOperations.cj`, SHA-256 `a915fa1a4169ebc438b84538c233a84307236dfa7fea75be180e75e36fb6dd8f`.
- **Semantic provenance:** local official source checkout `/workspace/cangjie_compiler`, HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`, `TypeCheckUtil.cpp::IsNeedRuntimeCheck`. This checkout is not the frozen v1.1.3 revision.
- **Review:** Cangjie semantics and test-semantics subagents accepted the production wiring and assertion contract. The import correction was also reviewed. Their scope does not close broader S3.

## KtLint CI finding

GitHub KtLint run `46942037001` failed on changed-line formatting findings at the earlier SHA `a6e012b45f1106010804bebcbb44608cce82d441`. The findings were fixed in commit `fce648c5`. The exact-head local check uses the workflow-pinned KtLint `1.8.0` and repository script `.github/scripts/check_ktlint_diff.py`; its changed Kotlin file list, raw KtLint report, command output, exit code, and binary SHA are stored under [`ci/`](ci/). The exact-head GitHub KtLint run `46948564929` also completed successfully. At the 2026-12-02 19:16:46 UTC snapshot, frontend analysis/support/syntax, CodeQL, and Qodana were still in progress; no pending job is counted as a pass. Backend and macro/middleware test logs were not inspected. See [remote-check snapshot](ci/github-check-summary.txt) and the preserved [raw API response](ci/github-check-runs.json).

## Preserved earlier attempts

- `../s3-nothing-runtime-b0110b6e/`: first test attempt failed during `:cfir:resolve:compileKotlin` due to an incorrect import package; JUnit did not start. The complete log and exit code are preserved.
- `../s3-nothing-runtime-a6e012b4/`: after the import fix, the two core PSI/LightTree tests passed 2/2 at that earlier SHA.
- `../s3-nothing-runtime-check-plan/`: preserves the initial runtime-only task-graph failure (missing `javac`) and successful full-JDK dry-runs.
- `ci/unrelated-generated-regeneration.diff.gz`: lossless compressed copy of the unrelated generated-file diff observed during the run and reverted from the worktree. Its raw SHA-256 is in `ci/unrelated-generated-regeneration.raw.sha256`; decompression is byte-identical to the original local `.diff`, which is preserved in the worktree. Those changes were not mixed into this implementation.

This evidence closes only the `is/as Nothing` slice. S3, SOURCE S1–S7, P0–P10, and the original 70-item plan remain open. No overall item is marked complete from this slice.
