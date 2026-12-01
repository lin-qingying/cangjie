# flatc GitHub Release download repair

## CI failure evidence

At PR head `fbec374fdd0fe0357bd3e782ab17a6d3d4434c29`, Actions run `46565158052` failed in two SDK jobs before the tests started:

- SDK 1.0.5, job `142363031346`
- SDK 1.0.6, job `142363031383`

Both failed at `:flatbuffers-gen:locateFlatc`. The Java error was HTTP 618 from `release-assets.githubusercontent.com` after following the GitHub browser-download URL. The job log did not include the response body, so the precise CDN-side reason is unknown. This was a download transport failure, not a test assertion or an SDK archive failure.

The official Releases API is available: `GET /repos/google/flatbuffers/releases/tags/v25.2.10` identifies the exact asset, and `GET /repos/google/flatbuffers/releases/assets/{asset_id}` with `Accept: application/octet-stream` downloads it. It does not bypass the CDN: both the browser URL and API asset URL returned HTTP 200 from `release-assets.githubusercontent.com` during this check, with the same 2,722,661 bytes and SHA-256 `e3f53135eeda08b30730fc3bc457a4e773d7bdebed76245b8effee345fd82673`. A new API request can provide a fresh CDN redirect for retry, but cannot guarantee that the CDN itself will never return 618.

## Change

Tested implementation commit: `fd482a1bfae2fab6c7e4fe06c033602918d07c18`.

`flatbuffers-gen/build.gradle.kts` now resolves the asset ID from the versioned GitHub release API, uses explicit connect/read timeouts, and retries HTTP 618/429/5xx or I/O failures up to three times. Each retry re-requests the stable API asset endpoint. It verifies the API asset size, a pinned SHA-256 for each supported 25.2.10 platform ZIP, and the presence of the expected `flatc` executable. Downloads and extracted executables use temporary files and atomic replacement, so a failed transfer cannot poison the next run's cache. Logs do not include signed CDN redirect URLs.

`.github/workflows/main-tests.yml` now has one `prepare_flatc` job. It caches `flatbuffers-gen/build/flatc` with `actions/cache@v4`, keyed by runner OS, architecture, and the flatc build script fingerprint. It uploads the verified directory as an artifact consumed by every SDK matrix job. This limits a cold workflow to one release download and avoids simultaneous CDN requests from the matrix.

## Verification

- Actual tested source SHA: `fd482a1bfae2fab6c7e4fe06c033602918d07c18`.
- Environment: Linux; Temurin JDK `21.0.13+9`; Gradle `9.4.0`. No Cangjie SDK was needed for this task.
- Command: `gradle --init-script /tmp/pr17-flatc-download-fd482a1bf.init.gradle :flatbuffers-gen:locateFlatc --no-daemon --no-configuration-cache --console=plain --rerun-tasks`. The init script routed only this verification's build output to a fresh temporary directory to force a cold asset download.
- Result: `BUILD SUCCESSFUL in 1m 5s`; the task downloaded API asset `228082668`, verified the ZIP, extracted flatc 25.2.10, and reported ready. The executable SHA-256 was `7f440daf84bb9dbff08492a3e22db3fb7848e6c99789a989a482ada332e0c48c`.
- The successful Gradle output is [locate-flatc-api-fd482a1bf.log](locate-flatc-api-fd482a1bf.log). YAML parsing and `git diff --check` also passed.
- No Cangjie code generation, Cangjie tests, or backend task was run. Gradle did compile its build-convention setup as part of configuring the isolated task.

This validates the downloader path locally; the complete GitHub Actions SDK matrix has not yet rerun on this commit. Keep PR #17 Draft and preserve the unrelated R41/R42, flow, SOURCE, and 70-item plan work.
