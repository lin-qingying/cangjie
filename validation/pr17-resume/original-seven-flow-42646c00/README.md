# Original seven anomalous flow cases: local run

- Tested commit: `42646c00f0e4859feb03f47f2bd61208063db497` on `codex/cjmp-main-integration`.
- Environment: Linux, Eclipse Adoptium JDK `21.0.13+9`, Gradle `9.4.0`. The tests load the repository's bundled Windows `std.core.cjo` fixture (SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`, fixture version 1.0.5); no Cangjie SDK executable is needed.
- The Gradle command ran the seven original methods individually from `CfirDataFlowPositionLifecycleTest`, with `:cfir:cfir-serialization:cleanTest`, `--no-build-cache`, and no Wasm/backend task.
- Result: the test task executed; `BUILD SUCCESSFUL`; 7 passed, 0 failed, 0 skipped. The XML lists all seven original method names.
- The Gradle command stream, environment, exit status, and JUnit XML are retained in this directory. The previously referenced historical flow tar is absent from this workspace, so this current-SHA run is the verifiable artifact for these seven cases.
