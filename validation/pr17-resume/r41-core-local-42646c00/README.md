# R41 Core regression: local rerun

- Tested commit: `42646c00f0e4859feb03f47f2bd61208063db497` on `codex/cjmp-main-integration`.
- Environment: Linux, Eclipse Adoptium JDK `21.0.13+9`, Gradle `9.4.0`.
- Input: the bundled Windows `std.core.cjo` fixture, SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`, fixture version 1.0.5.
- Command: `:cfir:cfir-serialization:cleanTest :cfir:cfir-serialization:test --tests org.cangnova.cangjie.cfir.serialization.cjo.CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` with `--no-build-cache`.
- Result: the test task executed; 1 test failed at the retained original line 255 assertion `metadata.imports.isEmpty()`. Assertions before that line, including the five builtin declarations and top-level status, were reached; assertions later in the method did not execute in this run. No assertion, Core fixture, body, or consistency check was changed.
- The Gradle command stream, environment, exit status, and JUnit XML are retained here. This confirms that R41 remains open on the latest pushed code SHA; it does not prove a root cause or make the PR merge-ready.
