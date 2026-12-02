# Prepared TypeRef input query: local providers run

- Base commit: `1e8dc6f1b6b049be5fee509b9e622de8fd5318c9` on `codex/cjmp-main-integration`.
- The Gradle invocation ran against that commit plus the tracked worktree patch in `worktree.patch` (SHA-256 `ff3012f2a306b4c7f10b6c16922a1f14a44617dde8d547e8f427a34339ae584b`).
- Environment: Linux, Temurin JDK `21.0.13+9`, Gradle `9.4.0`. This providers test does not require a Cangjie SDK.
- Command: `:cfir:providers:test --tests org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputSnapshotTest`.
- Result: `BUILD SUCCESSFUL`, 64 tests passed, 0 failed, 0 skipped. The test checks that the completed observation and frozen result preserve the exact resolved TypeRef, declaration context, Cone target, and session identity.
- Full Gradle output, environment, exit status, JUnit XML, tested patch, and SHA-256 inventory are retained in this directory.
