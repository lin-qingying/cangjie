# Local Linux R41 Core definition integration results

## Tested source state

- Git HEAD: `794948a8f3a4b47540ede06dd65fc47f2672896f`.
- The worktree also contained the seven modified/new CJO production and test files listed in `tested-worktree-manifest.json`; the manifest SHA-256 is `9d2a17a88432109616f2fe721f9d06504c82e5869bb025d707b027c9f3fe6e13`. These are worktree results, not results on the clean HEAD alone.
- Those exact seven file contents were committed as `77dd9db2d6be80190ad89bd07f5e94b7834714c9`. A focused rerun against that commit used Gradle `--rerun`; the `:cfir:cfir-serialization:test` task executed instead of coming from cache. Its log is `gradle-core-current-at-77dd9db2-rerun.log`, and its preserved two-case XML is under `xml-77dd9db2/`.
- Environment: Linux x86_64, Eclipse Temurin JDK `21.0.13.1+2-LTS`, Gradle `9.4.0`, offline dependencies, `--no-daemon`.
- Core input: the test classpath's `cjo-sdk/windows_x86_64_cjnative/std/std.core.cjo`, version `1.0.5`, SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`. This test uses the CJO fixture; it does not invoke a Cangjie SDK compiler.

## Results

| Run | Result |
| --- | --- |
| Two focused R41 cases on committed SHA `77dd9db2d6be80190ad89bd07f5e94b7834714c9`: `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` and `stdCoreCurrentDefinitionsDoNotPromoteUnselectedSamePackageTypes` | `--rerun` forced actual test execution; `BUILD SUCCESSFUL`, 2 passed, 0 failed/errors/skipped. Log: `gradle-core-current-at-77dd9db2-rerun.log`; XML: `xml-77dd9db2/`. An earlier attempt at the same SHA was `FROM-CACHE` and is not counted. |
| Seven affected CJO/CFIR test classes: initialization dependency serialization, definition snapshots, FullId wire symbols, FullId resolver, source positions, data-flow position lifecycle, and declaration completion lifecycle | `BUILD SUCCESSFUL`; 105 executed, 105 passed, 0 failed, 0 errors, 0 skipped. Per-class counts and names are in preserved XML under `xml-105/`; the invocation log is `gradle-core-definition-integration-regression.log`. |

The wider run includes every original seven anomaly-flow keys in `CfirDataFlowPositionLifecycleTest`; those seven passed along with the other ten methods in the class. The original R41 assertions, including its empty-import assertion, ran without filtering. The new same-package regression confirms selected Object/Any use current output declarations while unselected String stays external. No backend or Wasm task was run.

Earlier interrupted attempts are retained as historical diagnostics (`gradle-core-current-final-worktree.log` and prior `gradle-test-*` / `gradle-diagnostic-*` files). The interrupted run had no JUnit result and is not counted as a failure or pass.

## Remaining acceptance

This local evidence does not make PR #17 merge-ready. Still required are explicit FullId-only versus Position-only authorization tests, per-occurrence FILE authorization including authorized and unauthorized uses of one original FILE, PSI and LightTree SOURCE → CJO → formal consumer coverage, comparison against main/R41/R42 by exact test key, and the final frontend regression window on the committed SHA. Keep the PR Draft and preserve the original 70-item/P0–P10 and SOURCE S0–S7 balance.
