# Current CFIR serialization and Core Position evidence

- Tested code SHA: `01935b415a2872035ea2048eee67ce0c9d5b48ef`.
- Linux toolchain: Temurin JDK 21.0.13.1+2-LTS, Gradle 9.4.0, Cangjie SDK 1.1.0 cjnative.
- Command: `command.sh`; exit status: `0`; Gradle log: `gradle.log`; all 58 JUnit XML files are under `test-results/`.
- Result: 584 test cases, 578 passed, 6 assumption skips, 0 failures, 0 errors. `BUILD SUCCESSFUL in 1m 45s` was recorded.

The unchanged R41 assertion `metadata.imports.isEmpty()` passed in the full serialization-module run. The R41 Core fixture and expected declaration/body semantics were not edited. New selected Core Position coverage verifies declaration begin/end/identifier output FILE mapping, exact generic-constraint begin/end and enum-ellipsis grants, and the already existing per-use boundary between selected body positions and borrowed headers. The new tests change temporary fixture copies only.

The six assumption skips are five optional configured-SDK `.cj.d` checks gated by unset `CANGJIE_CJD_SDK_DIR`, plus one Windows-only SDK 1.0.0 module-path check unavailable on Linux. The lifecycle XML contains 17 cases. All seven original anomalous flow keys are present and passed: 7/7; the exact method ledger is `original-seven-flow-keys.txt`. XML, not a source-name search or sampled subset, was used for the comparison.

The first focused invocation had a Gradle test-filter/class-name mismatch and produced no tests; its log and status are retained in `../core-position-auth-01935b-20261201/`. The corrected focused test passed 1/1. The full module run above is the final authoritative CJO result for this SHA.

This is frontend/CFIR validation only. JVM-codegen, CHIR, Wasm, LLVM, native and backend tests were excluded or not invoked. The complete SHA-256 inventory is `SHA256SUMS`.
