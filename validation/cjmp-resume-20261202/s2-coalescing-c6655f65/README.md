# S2 coalescing result publication and fresh PCLA probe

## Verified slice

The production coalescing branch and fresh-left PCLA probe were exercised through the real body resolver. The fixture now runs the production IMPORTS transformer and `CfirDeclarationsResolveTransformer.withFile`, so the fallback call resolves through the file package scope and keeps its selected candidate in the PCLA owner's pending-call queue.

This is one synthetic CFIR/body-resolve slice of SOURCE S2. It does not prove parser-driven anonymous-function/lambda behavior, complete owned-graph copying, all symbol/target rebinding, analysis readiness, or SOURCE production-consumer wiring. S2 and the original 70-item goal remain open.

## Passing run

- Tested SHA: `c6655f656d9e60702b1b48e29cedd5c41ba24120`
- Command: `bash ./gradlew --no-daemon :cfir:resolve:test --tests org.cangnova.cangjie.cfir.resolve.body.CfirCoalescingValuePublicationTest --console=plain --no-parallel --max-workers=1 --stacktrace`
- Result: 7 tests, 7 passed, 0 failed, 0 errors, 0 skipped; Gradle `BUILD SUCCESSFUL in 1m 4s`.
- Environment: Linux amd64; Eclipse Temurin full JDK `21.0.13.1+2-LTS` (`javac 21.0.13.1`); Gradle `9.4.0`; `cjc` is not installed, and this synthetic CFIR test does not require the Cangjie SDK. The repository's configured Java toolchain remains JDK 17; this run used JDK 21 for Gradle and is not a JDK 17 result.
- No backend test task was selected. Transitive `:chir:*` and `:compiler:jvm-codegen:*` compile/JAR tasks appeared in the task graph, but all were `UP-TO-DATE`; no compile/JAR task actions executed during this test.
- JUnit XML SHA-256: `d7219eac4eab6d1961af31d1bb1585ca17c3968f1a4b6788b91ddf55f8b2dc02`.

The original command, UTC start/end, JDK/Gradle/SDK versions, stdout, stderr, exit code, tested SHA, and JUnit XML are saved in this directory.

## Earlier test attempts

These attempts are retained as failures and are not combined with the passing result:

| SHA | Result | Evidence |
| --- | --- | --- |
| `3c6afe88` | The first attempt used a runtime-only Java installation (`javac` absent) and stopped before tests; the full-JDK retry then exposed a non-exhaustive production type filter for `ConeInvalidType`. | [runtime-only stdout](../s2-coalescing-3c6afe88/stdout.log), [runtime-only stderr](../s2-coalescing-3c6afe88/stderr.log), [runtime JDK metadata](../s2-coalescing-3c6afe88/jdk-version.txt), [full-JDK retry stdout](../s2-coalescing-3c6afe88/retry-temurin-21.0.13.1/stdout.log), [retry stderr](../s2-coalescing-3c6afe88/retry-temurin-21.0.13.1/stderr.log), [retry JDK metadata](../s2-coalescing-3c6afe88/retry-temurin-21.0.13.1/jdk-version.txt) |
| `d689d471` | Production compile passed, but test compile failed on a missing import, an opt-in, and a wrong `OptionFixture` argument. | [stdout](../s2-coalescing-d689d4711/stdout.log), [stderr](../s2-coalescing-d689d4711/stderr.log), [exit code](../s2-coalescing-d689d4711/exit-code.txt) |
| `198b1004` | 7 tests ran: 5 passed and 2 failed because the PCLA session lacked `CfirAccessibilityChecker`. | [stdout](../s2-coalescing-198b1004/stdout.log), [stderr](../s2-coalescing-198b1004/stderr.log), [exit code](../s2-coalescing-198b1004/exit-code.txt) |
| `3db336a3` | 7 tests ran: 5 passed and 2 failed because `fallback` was unresolved in the synthetic PCLA fixture. | [stdout](../s2-coalescing-3db336a3/stdout.log), [stderr](../s2-coalescing-3db336a3/stderr.log), [exit code](../s2-coalescing-3db336a3/exit-code.txt) |
| `54d089a9` | 7 tests ran: 5 passed and 2 still failed with an unresolved `fallback` reference. | [stdout](../s2-coalescing-54d089a9/stdout.log), [stderr](../s2-coalescing-54d089a9/stderr.log), [exit code](../s2-coalescing-54d089a9/exit-code.txt) |
| `47fc6ba0` | 7 tests ran: 5 passed and 2 failed with `ConeUnresolvedNameError(fallback)`; the fixture provider's callable-name index did not expose the root fallback function. | [stdout](../s2-coalescing-47fc6ba0/stdout.log), [stderr](../s2-coalescing-47fc6ba0/stderr.log), [exit code](../s2-coalescing-47fc6ba0/exit-code.txt) |
| `01f40f15631ba48e32c494850d12e0ad91a2de6f` | Test compilation failed because the top-level fallback provider could not see `OptionFixture`; JUnit did not start. | [stdout](../s2-coalescing-01f40f15/stdout.log), [stderr](../s2-coalescing-01f40f15/stderr.log), [exit code](../s2-coalescing-01f40f15/exit-code.txt) |
| `ee64faddcfa8dec4f088f1e584bdd2bd10e5c7c9` | The same Kotlin scope error remained because the declarations were still inside the test class; JUnit did not start. The test itself was run with `bash ./gradlew`; a separate direct `./gradlew --version` metadata call was denied by the checkout's non-executable wrapper bit. | [stdout](../s2-coalescing-ee64fadd/stdout.log), [stderr](../s2-coalescing-ee64fadd/stderr.log), [exit code](../s2-coalescing-ee64fadd/exit-code.txt) |
| `0e886f89139889021f367f325f80ae2669a92829` | Test source compiled and all 7 tests ran; 6 passed and 1 failed because the test expected a final resolved reference. The actual non-error candidate is intentionally retained until the PCLA parent completes its shared type variable. | [stdout](../s2-coalescing-0e886f89/stdout.log), [stderr](../s2-coalescing-0e886f89/stderr.log), [JUnit XML](../s2-coalescing-0e886f89/junit.xml), [exit code](../s2-coalescing-0e886f89/exit-code.txt) |

The assertion was corrected to require a successful non-error candidate, the exact fallback symbol, `usedOuterCs`, and ownership by this PCLA session. Independent Cangjie-semantics, test-semantics, and Kotlin-gatekeeper reviews accepted the production fixture and final assertions. The PCLA candidate remains pending by design; the owner CFG call-enter/call-exit and completion assertions remain in the test.
