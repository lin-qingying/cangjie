# PR #17 CI snapshot at e76be309

This records the first remote run after the flatc downloader/cache repair. The tested branch head was `e76be309dcf2d00c968050b33dc105530dca7666`; `origin/main` at `200142275d824efcb4d24f5f835e0376b0a357ad` is an ancestor of that head. PR #17 remained Draft.

## Workflow results

| Workflow | Run / job | Result |
| --- | --- | --- |
| commit-message-check | run `46673837318` | Passed. |
| Qodana | run `46673837071` | Passed. |
| ktlint | run `46673837239`, job `142736109774` | Failed. KtLint 1.8.0 checked 2,068 changed Kotlin/Kotlin DSL files and reported 142,483 findings. The changed `flatbuffers-gen/build.gradle.kts` passed its local focused lint check; the PR-wide gate remains unresolved. Full job log is [`ktlint-job-142736109774.log.gz`](ktlint-job-142736109774.log.gz), SHA-256 `15946ee1509b6fdd8113d3895366e4f84d7ecd957354696c81b3fc39184ddfbb`. |
| publish-preview | run `46673837482`, test job `142736313947` | Failed after 9m 1s. Gradle reported `:flatbuffers-gen:locateFlatc` HTTP 403 because this workflow had no flatc cache/prefetch step or API token; it also reported `:llvm-interop:llvm-interop-jni:nativeCompile` failing in `clang++` with exit 1. The downloader path is addressed in the current shared-action follow-up; native backend work remains skipped by user instruction. Full job log is [`publish-preview-job-142736313947.log.gz`](publish-preview-job-142736313947.log.gz), SHA-256 `8ac68b79c4ed1ad7299f6cea2b5db6f3b3dd6fd57cc848d70e6f63728e118096`. |
| main-tests | run `46673837479` | Not complete at capture. `build_llvm_jni`, `discover_sdks`, and `prepare_flatc` had succeeded. Four SDK jobs had extracted the artifact and passed the flatc version preflight before entering `Run main repository tests`; 16 SDK jobs were queued. No SDK test result from this run is counted as pass or failure here. |
| CodeQL | run `46673837372` | In progress at capture; no conclusion recorded. |

The successful `prepare_flatc` job saved the Actions cache and uploaded artifact `15502876446` (`flatc-release-binary`, 5,437,360 bytes). The four started SDK jobs were 1.0.0-20250809, 1.0.0, 1.0.5, and 1.0.5.1. This confirms the main-tests artifact layout and preflight work; it does not prove the full test matrix.

## Follow-up

The preview failure showed that other workflows invoking Gradle also need the same verified flatc setup. The shared `.github/actions/prepare-flatc` composite action now restores the same cache key, makes the Gradle wrapper executable, and runs `:flatbuffers-gen:locateFlatc` with the workflow token for the read-only Release metadata request; the build task never sends that token to the asset/CDN endpoint. It is wired into main-tests, PR preview, dev/release tests and LSP packaging, and GitHub Packages publishing. Test jobs that only need repository reads now request `contents: read`. YAML parsing and `git diff --check` passed locally; remote confirmation is pending on the follow-up head.

Do not mark PR #17 ready or merge it from this snapshot. The full SDK matrix, the new shared action, and the KtLint failure still need explicit disposition. Preserve the original R41/R42, flow, SOURCE, and 70-item/P0–P10 work; LSP remains user-local and backend work remains excluded.
