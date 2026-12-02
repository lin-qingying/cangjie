# Exact-head KtLint evidence

- **Checked code SHA:** `fce648c5260bcd4b05cf530a126577fa089ba7b5`
- **Base:** `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`
- **Result:** pass; repository changed-line checker examined 33 changed Kotlin files and found no violations on changed lines.
- **Tool:** workflow-pinned KtLint `1.8.0`; binary SHA-256 `a3fd620207d5c40da6ca789b95e7f823c54e854b7fade7f613e91096a3706d75`.
- **Command:** see [command.txt](command.txt). The exact NUL-delimited file list is in [changed-files.bin](changed-files.bin), with a readable copy in [changed-files.txt](changed-files.txt).
- **Output:** [checker result](ktlint-check.log), [raw per-file KtLint report](ktlint-report.txt), [exit code](ktlint-exit-code.txt).
- **Prior CI failure:** GitHub KtLint run `46942037001` at `a6e012b4` reported changed-line formatting issues. The formatting was fixed in `fce648c5`; the earlier raw GitHub log is preserved at [`../s3-nothing-runtime-a6e012b4/ci/ktlint-failure.log`](../../s3-nothing-runtime-a6e012b4/ci/ktlint-failure.log). The exact-head GitHub KtLint run `46948564929` also passed. This was a formatting fix in changed source, not a CI infrastructure repair. Other workflow statuses are recorded separately in [the remote-check snapshot](github-check-summary.txt); pending jobs are not counted as passes.

The incidental generated-output diff is stored in the commit as `unrelated-generated-regeneration.diff.gz` to preserve its whitespace verbatim while keeping `git diff --check` clean. The original `.diff` is retained unmodified in the worktree; `gzip -dc` reproduces it byte for byte, verified with `cmp`. The original SHA-256 is recorded in `unrelated-generated-regeneration.raw.sha256`.
