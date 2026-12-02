# CI duration baseline

## Source run

- Workflow run: [`main-tests` #46109990741](https://github.com/lin-qingying/cangjie/actions/runs/46109990741)
- Base commit: `200142275d824efcb4d24f5f835e0376b0a357ad` (`main`, 2026-11-28)
- The old workflow ran the complete repository test task once for each of 20 discovered SDK packages.
- SDK test-job duration: p50 **33.5 min**, p95 **43.9 min**, maximum **43.9 min**; 620.7 aggregate runner-minutes.
- Workflow wall time: **165.3 min**. This exceeds a single 120-minute window despite no individual SDK job reaching its timeout.
- Every test job emitted reports. The 1.0.0 and 1.2.1 reports each contain 18,680 test cases in 2,803 suites, with 125/120 failures and 486 skips respectively.

## Domain sizing sample

Module test-task durations were read from the 1.0.0 and 1.2.1 JUnit HTML reports attached to the same run. These are per-module task measurements, not the wall time of the proposed grouped job; Gradle executes project tasks in parallel. The table uses the aggregate module-task duration and the slowest module in that domain for each SDK.

| Domain | Modules per SDK | SDK 1.0.0 aggregate / max module | SDK 1.2.1 aggregate / max module |
| --- | ---: | ---: | ---: |
| Frontend syntax | 2 | 0.39 min / 12.6 s | 0.50 min / 18.0 s |
| Frontend analysis, including CFIR | 24 | 41.25 min / 21.75 min | 28.26 min / 12.78 min |
| Frontend support | 8 | 1.33 min / 54.1 s | 1.53 min / 63.9 s |
| Backend IR | 2 | 0.08 min / 2.9 s | 0.09 min / 3.0 s |
| Backend codegen | 2 | 0.10 min / 3.0 s | 0.09 min / 2.9 s |
| Backend native/JNI | 2 | 0.05 min / 1.6 s | 0.14 min / 5.3 s |
| Middleware | 3 | 7.06 min / 6.98 min | 4.88 min / 4.80 min |

The slowest individual test cases in these reports were the combined real-project analysis case (110.2 s and 114.8 s), LSP completion pipeline case (34.8 s and 30.8 s), and CFIR declaration annotation case (15.1 s and 14.5 s). Real-project work is therefore kept outside the quick PR workflow and split by project ID. CFIR remains in frontend analysis.

## Initial timeout and parallelism choices

- Frontend analysis and middleware receive 90-minute job limits to cover the largest per-domain task totals plus SDK/JVM startup and report upload. Other regular domain jobs receive 60 minutes; the native test job has a 75-minute limit and the separate native build job has 45 minutes.
- SDK compatibility jobs receive 60 minutes and a single suite/version matrix entry; this replaces 20 full-repository runs with targeted suites.
- Real-project jobs receive 45 minutes per project/SDK pair, with a three-job matrix parallelism limit.
- Domain jobs use a six-job parallelism limit. These are initial budgets; post-refactor job p50/p95 and end-to-end wall time are recorded under task 7.5 after the PR workflow completes.
