# R41 official Core: local focused reproduction

- Base commit: `1e8dc6f1b6b049be5fee509b9e622de8fd5318c9` on `codex/cjmp-main-integration`.
- The Gradle invocation ran against that commit plus the tracked worktree patch in `worktree.patch` (SHA-256 `ff3012f2a306b4c7f10b6c16922a1f14a44617dde8d547e8f427a34339ae584b`).
- Environment: Linux, Temurin JDK `21.0.13+9`, Gradle `9.4.0`; the test uses its bundled official Windows `std.core.cjo` fixture (SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`).
- Command: `:cfir:cfir-serialization:test --tests org.cangnova.cangjie.cfir.serialization.cjo.CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots`.
- Result: one test executed and failed at the original line 255 assertion `metadata.imports.isEmpty()`. No assertion, Core input, body, or consistency check was changed. This confirms R41 remains open and is not evidence of a fix.
- Full Gradle output, environment, exit status, JUnit XML, tested patch, and SHA-256 inventory are retained in this directory.
