# SOURCE S3 descending unit-step ForIn validation

This evidence validates signed negative unit-step lowering for `for (index in 3..0 : -1)` through the real PSI and LightTree front-end pipelines and the SOURCE canonical graph assertions.

## Implementation and review

- Code commit: `29221c8c3e67c5c136c3b6f28d5aacf101bc3dc1`
- Base: `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`
- Branch / PR: `codex/cjmp-post-pr17-followup-20261202` / [PR #20](https://github.com/lin-qingying/cangjie/pull/20), Open/Draft
- Fixture: `cfir/analysis-tests/testData/diagnostics2/common-specific/source-expression-export/descendingRangeForIn.cj`
- Fixture SHA-256: `059f62b0391bb48febfba6f19b969ebaf9548a6ba92aeacc59574a00fcf0668d`
- Production change: use `CfirIntConstantEvalUtils.parseSignedIntExpression` so a signed source literal such as `-1` reaches the native unit-step range branch. The test asserts RANGE, body identity, typed Int64 index and stop variables, their initializers, preserved `+= -1`, and descending `index > stop` condition.
- Cangjie semantics, test semantics, and Kotlin parity gatekeeper reviews: ACCEPT.
- The fixture is independent; frozen `controlFlow.cj` remains unchanged.

## Test result

The exact command is in [command.txt](command.txt). It ran:

- `CfirSourceCanonicalGraphTest.descendingRangeForIn`: 1/1 passed
- `CfirSourceCanonicalGraphLightTreeTest.descendingRangeForIn`: 1/1 passed

Total: 2/2 passed, 0 failures, 0 errors, 0 skipped. Gradle exited 0 and reported `BUILD SUCCESSFUL in 1m 26s`. See [test summary](test-summary.txt), the [complete Gradle log](gradle-test.log), [PSI XML](TEST-org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphTest.xml), and [LightTree XML](TEST-org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphLightTreeTest.xml). The task scan confirms no `:chir:*` or `:compiler:jvm-codegen:*` tasks executed. The command explicitly excludes those task groups and the diagnostics2 test-generator task.

Changed-line KtLint 1.8.0 checked five Kotlin files and found no violations; see [lint output](../s3-descending-range-step-precommit/ktlint-check-final.log). The diagnostics2 generated runner task succeeded before commit; its command and full output are preserved in the [pre-commit evidence directory](../s3-descending-range-step-precommit/).

## Environment and limits

- Linux x86_64
- Eclipse Temurin full JDK `21.0.13+9-LTS`; `javac 21.0.13`
- Gradle `9.4.0`
- `cjc` not configured; no Cangjie SDK compile was run. This is not JDK 17 validation.
- Official compiler source checkout used for the semantic cross-check: `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`; it is not the frozen v1.1.3 revision.

This passes one local S3 behavior slice only. It does not close all of S3, SOURCE14, CJO serialization, a formal SOURCE consumer, or any complete item in the original 70-item plan. The current ledger remains 0/70 fully closed, 17 explicitly incomplete, and 53 awaiting current-SHA/item-key revalidation. LSP is paused and backend work is skipped.

At `2026-12-02 21:26 UTC`, GitHub reported ktlint run `46973173839` and commit-message-check job `143793639362` successful. Qodana `46973173828`, CodeQL `46973173981`, and main-tests `46973174823` were still in progress; `prepare_flatc` job `143793639974` had completed successfully. No CI infrastructure failure was reported in those job states. No backend test logs were inspected.
