# PR #17 local Linux frontend verification

## Tested state and environment

- Final tested code commit: `575ccf40ef14688fe293571f1d38aaaae5d5d9fe` (`test(cfir): cover selected Core FILE output`). Its parent `d5eb3ea7a116da35a623fdd8c72689fa0287a070` added independent Position-use coverage. Both commits add tests only; production code was unchanged in this turn.
- The remote PR branch was `28bca925d2f849e56f629658e1f82263b79e5b1f` at the last fetch, before these two local test commits and the documentation/evidence follow-up.
- Linux x86_64, Temurin JDK `21.0.13.1+2-LTS`, Gradle `9.4.0`, Cangjie SDK `1.1.0 (cjnative)` (`cjc --version`: `1.1.0`, target `x86_64-unknown-linux-gnu`).
- SDK paths: `CANGJIE_HOME=/tmp/cangjie-sdk/1.1.0/cangjie`, `CANGJIE_STDLIB_MODULE=/tmp/cangjie-sdk/1.1.0/cangjie/modules/linux_x86_64_cjnative`.
- Previously verified official SDK archive SHA-256: `d8a2469492866425575bf8eafcfb2a80ace98422706f6067c851c34fd69706c1`. Installed `cjc` SHA-256: `93f98b7f3db33dfd48d44d7848cdf7711fe91a32cd4e403b926ad10d116c0110`.
- The bundled Core fixture used by R41 is `std.core.cjo` 1.0.5, SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`. Its declared version was preserved; the 1.1.0 host SDK was not treated as the fixture version.

## Local test results on the test commit

| Scope | Result |
| --- | --- |
| `:cfir:cfir-serialization:test` | Forced local execution via `cleanTest`, `--no-build-cache` on `575ccf40`: 583 tests, 577 passed, 0 failures, 0 errors, 6 assumption skips. All 58 JUnit XML files are in `xml-full-cfir-serialization-575ccf40/`; the complete Gradle stream is `gradle-cfir-serialization-final-575ccf40.log`. The earlier 582-test run on parent `d5eb3ea7` is retained separately. |
| R41 Core producer and definition-scope tests | The unchanged `metadata.imports.isEmpty()` assertion passed. A new producer test changes only a temporary Core CJO so selected Object/Any declaration Positions use the real external `std.core/comparable.cj` FILE; output Positions become `pkgId=0`, preserve coordinates, and share the one real output FILE row. The unselected same-package type test and the per-use borrowed-header Position test also passed. |
| Original seven anomalous flow keys | All seven exact keys passed in `CfirDataFlowPositionLifecycleTest`; see [the per-key ledger](original-seven-flow-keys.txt) and the class XML in the final module XML directory. |
| PSI/LightTree SOURCE → CJO → formal consumer | 18/18 passed on `575ccf40`: PSI 7, LightTree 7, unexported-signature 2, StoredMember formal consumers 2. XML: `xml-psi-lighttree-source-cjo-final-575ccf40/`; log: `gradle-psi-lighttree-source-cjo-final-575ccf40.log`. |
| R42-c providers snapshot class | 65/65 passed on `575ccf40`. XML: `xml-r42-c-providers-final-575ccf40/`; log: `gradle-r42-c-providers-final-575ccf40.log`. |
| Filtered full `:compiler:frontend:test` module | 395 tests: 394 passed, 0 failures/errors, 1 platform assumption skip; two JVM/CHIR backend-path classes filtered by user scope. Full command, task audit, log, and 25 JUnit XML files: [filtered frontend verification](../frontend-full-filtered-575ccf40/README.md). |

The six skips are five optional `.cj.d` SDK-corpus checks gated by unset `CANGJIE_CJD_SDK_DIR`, and one Windows SDK 1.0.0 case whose Windows module path is unavailable on Linux. No assertion was weakened and no flow case was filtered out of the full serialization-module run.

The per-use Position regression starts with the real bundled Core CJO and changes only the test byte array so borrowed Any's declaration-begin Position shares the actual external FILE used by the selected Object constructor body's Unit expression. It proves that the selected body occurrence receives a binding-specific authorization while the borrowed Any header remains unauthorized and preserves its `std.core` self-import and original external FILE index in frozen inputs. The producer regression independently verifies actual encoding of explicitly selected Core Position uses into the output FILE pool. These synthetic byte edits do not alter the checked-in fixture.

## Backend scope and remaining gates

The task graph dry-run is `gradle-full-serialization-backend-excluded-dry-run.log`. All final Gradle invocations excluded JVM-codegen, CHIR conversion, CHIR-tree compilation/jar, and those backend projects' `processResources` tasks. Their actual task logs contain no backend task records; no backend compile, execution, Wasm, LLVM, native, or backend test task ran. This was a frontend-only scope decision. LSP work remains with the user.

Local ktlint `1.8.0` on the two complete changed Kotlin files exited 1 with 764 findings (`ktlint-1.8.0-final-575ccf40.log`). The PR's earlier remote ktlint run also failed across the much wider changed-file set. No repository-wide formatter pass was folded into the semantic test change.

This verifies the listed local Linux suites on the code commit, including the filtered full frontend module. It does not close the original 70-item/P0–P10 plan or SOURCE S0–S7, complete main/R41/R42 comparison by every testcase key, or the full Position-slot and source-conflict authorization matrix. Keep PR #17 Draft and do not merge; LSP remains user-owned and all backend/Wasm work remains skipped.
