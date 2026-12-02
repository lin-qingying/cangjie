# Local targeted frontend regressions at PR SHA 119a75667

- Tested SHA: `119a75667a391ecf2cdd60a2493a0a8470dd9eea` on `codex/cjmp-main-integration`.
- Command: `command.sh`; the init filter selects CJO/FullId/definition snapshot classes, providers snapshot, and PSI/LightTree SOURCE/CJO consumer classes. CHIR and JVM-codegen task paths are explicitly excluded.
- Result: `BUILD FAILED in 13m 2s`; 261 tests, 260 passed, 1 failed, 0 errors/skips. The only failing key is the existing R41 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()` at the unchanged `metadata.imports.isEmpty()` assertion (test line 255).
- `cfir:cfir-serialization`: 139 tests, 138 passed, 1 R41 failure. `CjoDefinitionSnapshotTest`: 14/14, including official Core Object/Any and generic definition snapshot inputs.
- `cfir:providers`: 64/64 passed, including the five R42-c alias fixture cases.
- `cfir:analysis-tests`: 58/58 passed, including PSI and LightTree SOURCE to CJO formal consumer cases.
- Environment: Debian 13.6, Temurin JDK 21.0.13+9, Gradle 9.4.0, Cangjie SDK 1.1.0 cjnative. `environment.txt` records the SDK `std.core.cjo` SHA-256.
- `task-audit.txt` records 454 task records and zero CHIR/JVM-codegen/LLVM/Wasm/native task records. The raw Gradle and dry-run streams, exact command/filter, JUnit XML, results JSON, environment and checksums are retained here.
