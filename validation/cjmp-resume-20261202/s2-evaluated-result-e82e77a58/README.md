# S2 owned attribute copy verification

## Tested source

- Tested commit: `e82e77a5853cbdc13c31c131a80e6636107895fb`.
- Parent: `4225f86d810ecc014080858b4de0e99b9230e531`.
- Branch: `codex/cjmp-post-pr17-followup-20261202`, targeting the existing Draft PR #20.
- Command: `bash ./gradlew :cfir:cfir-tree:test --tests org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest --no-daemon --console=plain --no-parallel --max-workers=1 --stacktrace --info`.
- Result: `BUILD SUCCESSFUL in 34s`; JUnit class result **29 tests, 29 passed, 0 failures, 0 errors, 0 skipped**.
- JUnit timestamp: `2026-12-02T10:47:43.713Z`.
- Environment: Linux amd64; Eclipse Temurin full JDK `21.0.13+9-LTS` (`javac 21.0.13`); Gradle `9.4.0`. The launcher and test worker used the full Temurin JDK via `JAVA_HOME=/workspace/.cloud-setup/tools/jdk-21`.
- Cangjie SDK: unset and not required; this CFIR copy test does not invoke Cangjie tools.
- Project default toolchain in `AGENTS.md` is JDK 17. This test was run with the available JDK 21 required by the Gradle plugin; it is not recorded as a JDK 17 run.
- Started `2026-12-02T10:47:08Z`, finished `2026-12-02T10:47:44Z`.

## Contract covered

`evaluatedInitializerResultIsAnOwnedCopyChild` directly verifies that the CFIR `Evaluated.result` attribute edge participates in owned graph copying: its expression is copied independently from the source initializer, its type is remapped, and an alias shared with another owned edge resolves to one copied node while the source graph remains unchanged. The function-target cases verify copied lambda role and owner rebinding, including that the original return target stays bound to the original owner.

Three independent subagent reviews accepted the final diff: Cangjie semantics, test semantics, and Kotlin parity. The Kotlin comparison is limited to the fixed Kotlin commit `3c7a5041f238102285764d370665f56f587f9dc4`; it does not claim that Kotlin FIR recursively copies the evaluated-result attribute.

This evidence covers the targeted tree-copy behavior only. S2 remains OPEN: the full owned-field matrix, analysis rebuild/readiness and production SOURCE consumer lifecycle are not closed by this class run.

## Preserved attempts and artifacts

- The initial attempt on parent `4225f86d` using the system JRE stopped at Gradle toolchain validation because `javac` was unavailable: [lossless log archive](../s2-evaluated-result-4225f86d/gradle-test.log.gz), [exit code](../s2-evaluated-result-4225f86d/exit-code.txt).
- Retrying that same source commit with a full JDK reached `compileTestKotlin` but did not start JUnit because the tests accessed `isLambda` through the abstract `CfirTarget` API: [lossless log archive](../s2-evaluated-result-4225f86d/rerun-full-jdk/gradle-test.log.gz), [exit code](../s2-evaluated-result-4225f86d/rerun-full-jdk/exit-code.txt).
- The follow-up commit `e82e77a5` narrows those test assertions to `CfirFunctionTarget` and checks the original non-lambda target remains bound to its source owner. The passing run above is on this exact SHA; prior logs remain unchanged.

Files in this directory:

- [`gradle-test.log.gz`](gradle-test.log.gz) — lossless gzip archive of the complete Gradle stdout/stderr. The uncompressed local source log is preserved; the raw SHA-256 is listed below.
- [`TEST-org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest.xml`](TEST-org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest.xml) — raw JUnit XML.
- [`command.txt`](command.txt), [`tested-sha.txt`](tested-sha.txt), [`exit-code.txt`](exit-code.txt), [`start-utc.txt`](start-utc.txt), [`end-utc.txt`](end-utc.txt) — run identity and status.
- [`java-version.txt`](java-version.txt), [`javac-version.txt`](javac-version.txt), [`gradle-version.txt.gz`](gradle-version.txt.gz), [`cangjie-sdk.txt`](cangjie-sdk.txt) — toolchain record; Gradle's complete version output is archived losslessly.

SHA-256:

- `gradle-test.log`: `4854250688b9230682f41afccd945e4ecee2362c6acf857e3e11fa460ac8eb24`
- `gradle-test.log.gz`: `123f4ac9defbab3e4db6e09d7b31cfe048dc0c10a6959948f0e285317f9006e8`
- JUnit XML: `ace7878a91e814b332944f352676d7c55409a0a354ae1a8261be0d04f64ee002`
