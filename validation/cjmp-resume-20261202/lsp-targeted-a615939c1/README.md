# LSP module ownership validation — `a615939c1f7e630885c4d724710cf27530c3415d`

## Result

The task graph dry-run completed successfully with CHIR, CFIR-to-CHIR, JVM-codegen, and LLVM tasks excluded. The actual targeted Gradle invocation exited `1` before `:lsp:test` or any JUnit test began: `:compiler:frontend:compileKotlin` needs CHIR and JVM-codegen symbols from the excluded modules. No JUnit XML was produced. This is a validation blocker caused by the requested backend exclusion; it is not a passing test and G3 remains open.

The source change has static-review evidence only: the KotlinParityGatekeeper returned ACCEPT after reviewing the focused implementation and test. That review did not execute Gradle or substitute for runtime validation.

## Source and environment

- Base: `origin/main` at `51d08b6d30c4471b50daac1a56aac79049bad6b9` (PR #17 merge line).
- Tested commit: `a615939c1f7e630885c4d724710cf27530c3415d`.
- Tested tree: `487193f423334ac536980cd1445c18db57541696`.
- Intended Draft PR: [#20](https://github.com/lin-qingying/cangjie/pull/20), based on `main` at `51d08b6d30c4471b50daac1a56aac79049bad6b9`.
- The test ran against local commit `a615939c1f7e630885c4d724710cf27530c3415d` and tree `487193f423334ac536980cd1445c18db57541696`. The LSP source and test blobs are carried into PR #20; the PR branch also has its earlier documentation history, so its overall tree is not claimed to equal this local test tree.
- PR #20 code commit carrying these two LSP file blobs: `9bec6e87befc711d154a256633b3526719fb448d`.
- Host: Linux amd64.
- JDK: Eclipse Temurin `21.0.13.1+2-LTS`.
- Gradle: `9.4.0`.
- Cangjie SDK: not configured (`CANGJIE_HOME` unset; `cjc` unavailable). This ownership test does not itself require the SDK.
- The project instructions specify JDK 17; this environment only supplied JDK 21 for this run, so the result is not JDK 17 evidence.

## Invocation and logs

`command.txt` records the exact invocation: `:lsp:test --tests 'org.cangnova.cangjie.lsp.analysis.AnalysisApiLspModuleOwnershipTest'`, with explicit exclusions for CHIR tree, CFIR-to-CHIR, and JVM-codegen compile/resource/jar tasks. `task-graph-dry-run.log` and its exit code record the successful graph check. `lsp-ownership-test.log` and `lsp-ownership-test-exit-code.txt` record the actual attempted run; the compiler errors identify unresolved `cfir2chir`, `jvm`, and `core` references in `compiler/frontend` after their providers were excluded.

## Review basis

- Kotlin project-structure contract read at fixed upstream commit `3c7a5041f238102285764d370665f56f587f9dc4`.
- Official Cangjie compiler semantics read at `14276740ffec1262b81b6b5236b1d840af270b37`.
- The selected cloud workspace did not contain `/workspace/kotlin`; the fixed upstream GitHub source snapshot was used for the Kotlin mapping. No local path availability is claimed.

The targeted test cannot be reported as passed. Revisit runtime validation only when it can be run without violating the backend exclusion, then record its exact tested SHA and result before changing G3 status.
