# SOURCE S2: pattern-binding owned initializer copy

This run covers one owned-graph field and its separate whole-value view. It does not close SOURCE S2 or any of the original 70 plan items.

## Change and review

- Added `patternBindingCopiesOwnedInitializerAndRebuildsWholeValueView` in `CfirOwnedGraphCopyTest`.
- The standalone-binding case sets a non-null physical `ownedInitializer` and checks that graph copy creates a fresh expression, memoizes the same copied node, and leaves the source untouched.
- The whole-value case copies a `CfirPatternVariable` owner and its binding pattern. It checks that the copied binding points back to the copied owner, retains a null physical `ownedInitializer`, and derives `initializer` from the copied owner’s initializer.
- Read-only subagent reviews: `g3_cangjie_semantics` ACCEPT (ownership and semantic contract); `g3_test_semantics_writer` ACCEPT (copy collection and assertions). Neither ran tests. No production copier defect was demonstrated by this case.

## Verification

- Tested commit: `468ff3cc899ca7dc30d33566a2601771a6247de8`
- Tested tree: `b21479f415b9882af12f8c6ac01e821b84bdf733`
- Command: `JAVA_HOME=/home/agent/.jdks/temurin-21.0.13.1+2 bash ./gradlew --no-daemon :cfir:cfir-tree:test --tests "org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest.patternBindingCopiesOwnedInitializerAndRebuildsWholeValueView" --console=plain --no-parallel --max-workers=1 --stacktrace --rerun`
- Result: `BUILD SUCCESSFUL in 31s`; 29 actionable tasks (2 executed, 27 up-to-date). JUnit: 1 test, 0 failures, 0 errors, 0 skipped. Captured Gradle process exit code: `0`.
- Environment: Linux amd64; Eclipse Temurin full JDK `21.0.13.1+2` (`javac 21.0.13.1`); Gradle `9.4.0`; Cangjie SDK unset and `cjc` not on `PATH`. This synthetic CFIR copy test does not invoke the Cangjie compiler or SDK. No backend test task was selected.

Raw command, environment, version, exit-code and revision records are in this directory. The JUnit XML and Gradle log are under `junit/` and at the directory root respectively; file hashes are in `sha256sums.txt`. Raw Gradle output is preserved as emitted, including its trailing whitespace.

## GitHub CI at this commit

- KtLint run [46915566172](https://github.com/lin-qingying/cangjie/actions/runs/46915566172) completed successfully after the four multiline-expression findings on the preceding head were fixed.
- Conventional commit check run [46915566231](https://github.com/lin-qingying/cangjie/actions/runs/46915566231) completed successfully.
- CodeQL run [46915566568](https://github.com/lin-qingying/cangjie/actions/runs/46915566568), main tests run [46915566450](https://github.com/lin-qingying/cangjie/actions/runs/46915566450), and Qodana run [46915566458](https://github.com/lin-qingying/cangjie/actions/runs/46915566458) were still running when recorded. The next query must confirm the CodeQL Gradle plugin-resolution fix.
- On preceding head `ff9b5c6841b8cd60474f70821b33d767ff80e98d`, CodeQL’s manual `assemble` could not resolve `org.gradle.toolchains.foojay-resolver-convention:1.0.0`; the workflow now sets up Gradle’s wrapper/dependency cache before CodeQL initialization. Subagent `g3_kotlin_gatekeeper` ACCEPTed the workflow change, with success pending the new run.
- The same preceding-head checkouts reported a post-job cleanup error for an invalid `.scratch/sites/cangjie-compiler-site` gitlink with no `.gitmodules` entry. Commit `468ff3cc` removes only that gitlink; the adjacent site tar archive and all other `.scratch` data remain tracked.

## Remaining S2 scope

S2 remains OPEN. This run only adds final-SHA evidence for the `ownedInitializer` edge and derived whole-value view. Full owned-field coverage, domain rebindings, analysis readiness, parser-driven PSI/LightTree lambda fixtures, and SOURCE production-consumer contracts remain outside this test.
