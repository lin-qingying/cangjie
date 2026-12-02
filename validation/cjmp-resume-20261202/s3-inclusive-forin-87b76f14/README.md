# SOURCE S3 inclusive `..=` regression

- **Tested code SHA:** `87b76f14f59aaa34aab63a4a40a62cffb52f98e6`
- **Base:** `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`
- **Result:** PSI and LightTree canonical graph tests passed (2/2); generated diagnostics2 PSI and LightTree tests passed (2/2); the without-alias-expansion case was skipped by its alias-only assumption (1 skipped). Total: 4 passed, 1 skipped, 0 failures/errors. Captured Gradle exit code: 0; `BUILD SUCCESSFUL in 1m 38s`.
- **Outer terminal status:** the terminal session ended with status 1 even though the captured Gradle subprocess status is 0 (`test_exit=0` in the preserved log). The reason for that outer status is not established; it is retained here without attributing it to a test failure.
- **Command:** [`command.txt`](command.txt). Generator execution and CHIR/JVM-codegen compile/resource/class tasks were explicitly excluded. The Gradle test log contains no `:chir:*`, `:compiler:jvm-codegen:*`, or analysis-test generator task actions.
- **JUnit XML:** five verbatim reports are in [`junit/`](junit/).
- **Environment:** [`environment.txt`](environment.txt): Linux x86_64, Temurin full JDK `21.0.13+9-LTS`, `javac 21.0.13`, Gradle `9.4.0`. Repository guidance says JDK 17, but this run used JDK 21. `cjc` was not on PATH; no Cangjie SDK was invoked.
- **Fixture:** `inclusiveForIn.cj`, SHA-256 `0489d31ded8679034c2a230afccd30382e0c0ef8958db3bdcc14bef0846bf594`; official-source semantic boundary is documented in its `FIXTURE.md`.
- **Review:** Cangjie semantics and test-semantics subagents accepted the implementation/test contract at this code SHA. Formatting was corrected before the final local changed-line KtLint check; that check passed for 33 changed Kotlin/Kotlin DSL files (see the preceding `s3-inclusive-forin-generation-be15cf25/ci-check-precommit/` evidence).

This closes only the inclusive closed-range regression case. SOURCE S3, S1–S7, P0–P10, and all 70 original items remain open; this test does not prove complete ForIn lowering or the full canonical graph.
