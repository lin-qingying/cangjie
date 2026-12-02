# PR #20 ktlint relative executable path fix

- Tested source SHA: `2174b5923697fd46ab83b86cee022babd2dc9e56`; base `51d08b6d30c4471b50daac1a56aac79049bad6b9`.
- The first pushed workflow run (`46910752789`) failed before linting because Python passed `ktlint` without a slash to `exec`, which searches `PATH` instead of the repository root. The helper now anchors relative executable paths at `repo_root` and invokes the resolved absolute path. Gatekeeper review: ACCEPT.
- Local replay used the same `--ktlint ./ktlint` argument as GitHub, with a temporary workspace symlink to the pinned KtLint 1.8.0 binary. It checked all 22 PR-changed Kotlin/Kotlin DSL files; 5,459 full-file findings were outside changed lines, with zero changed-line findings and exit code 0. The temporary symlink was removed.
- The repository Conventional Commit checker validated all 39 PR commit subjects. GitHub rerun for this pushed head is required to close the CI repair.
