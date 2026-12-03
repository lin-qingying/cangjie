# CodeQL source capture failure on PR #20

## Failing run

- PR head: `5bd3bacc8d024e34471e50f60c129a1378ac834f`.
- CodeQL run: [47021036175](https://github.com/lin-qingying/cangjie/actions/runs/47021036175), job `143962484775`.
- The Gradle `Build production outputs for CodeQL` step succeeded. The `Analyze` step failed while finalizing the Java database with exit code 32: `CodeQL could not process any code written in Java/Kotlin`.
- The full CodeQL job log and run response are preserved in [`job.log`](job.log) and [`run.json`](run.json). This folder contains no test-job logs.

## Cause and reviewed fix

The build log restored compiler outputs from Gradle's task-output cache instead of invoking Kotlin/Java compilers. The read-only workflow review counted 82 compiler tasks as `FROM-CACHE`, 8 as `UP-TO-DATE`, and 136 as `NO-SOURCE`; no compiler task ran under CodeQL tracing. The repository enables Gradle build caching, and setup-gradle restored its cache.

The CodeQL Gradle invocation now includes `--rerun-tasks`, forcing compiler tasks to execute despite cached or up-to-date outputs. The existing fork-safe `cache-read-only` expression remains unchanged. The CI infrastructure subagent reviewed this exact workflow change and returned **ACCEPT**. The fix is not verified until CodeQL completes successfully on a head containing this change.

## Other PR checks at the same old head

[`pr-checks-status.txt`](pr-checks-status.txt) records only GitHub check names and statuses at [`pr-checks-capture-utc.txt`](pr-checks-capture-utc.txt). KtLint and the commit checks passed; Qodana was pending. The test workflow was still running and some test jobs showed failed statuses. Their logs were not inspected, and those statuses are not classified as CI infrastructure failures.
