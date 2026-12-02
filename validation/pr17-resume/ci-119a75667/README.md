# PR #17 CI at 119a75667

Tested branch head: `119a75667a391ecf2cdd60a2493a0a8470dd9eea`. PR #17 is still Draft. This follow-up contains only CI workflow wiring and evidence; it does not change frontend production sources.

## Confirmed results at 2026-12-01 15:35 UTC

| Workflow | Run / job | Result |
| --- | --- | --- |
| commit-message-check | run `46678831606` | Passed. |
| main-tests | run `46678831766` | `build_llvm_jni`, `discover_sdks`, and `prepare_flatc` passed. Four SDK jobs entered the full repository test step; 16 more were queued. No SDK test had reached a terminal result at capture. |
| publish-preview | run `46678832280`, test job `142754369903` | The new shared `Prepare verified flatc` step passed and the full Gradle test step started; no test terminal result yet. |
| ktlint | run `46678831686` | Failed again on the same 2,068 changed Kotlin/Kotlin DSL files as the e76 run. The Kotlin sources are unchanged between e76 and this head; use the preserved e76 full log until the current run log can be retrieved. |
| Qodana / CodeQL | runs `46678831601` / `46678831672` | In progress; no conclusion recorded. |

The main-tests preflight log confirms an actual cache hit, key `flatc-Linux-X64-da6462d9fa919e6d0d76d4922c54c7830aa2bd7713a73c502d872013052094e9`, followed by `flatc 25.2.10 is ready` and `BUILD SUCCESSFUL in 1m 56s`. It used Ubuntu 22.04.5, Temurin JDK `21.0.13+2`, and Gradle `9.4.0`. The job uploaded artifact `15503568086`, digest `sha256:da3c0c59004d94288004241a94994f6bc288df67ef9dcb576acfac5d305ed9df`. The compressed job log is [`main-prepare-flatc-job-142754576898.log.gz`](main-prepare-flatc-job-142754576898.log.gz), SHA-256 `430047cf5b41950ebfa68ad06b45cf8a4a9d12995c7d5211dae3a579c15d9ccc`.

The first four started SDKs were `1.0.5.1`, `1.0.0-20250809`, `1.0.5`, and `1.0.0`. The old e76 matrix was canceled when this follow-up head was pushed, so only this run can provide the complete post-fix regression result.

The backend build is part of the repository's automatic workflow; no backend was launched locally or changed. The R41/R42, SOURCE, original seven flow cases, and 70-item/P0–P10 acceptance remain open. LSP remains user-local. Do not mark merge-ready or merge this Draft PR from this snapshot.

## Status refresh at 2026-12-01 15:40 UTC

Qodana completed successfully; its separate `Qodana for JVM` job was `neutral`. CodeQL was still analyzing. The four SDK test jobs, 16 queued jobs, and the PR preview Gradle test had not changed status. KtLint remained failed. GitHub reported the PR open and Draft with `mergeStateStatus=UNSTABLE`.
