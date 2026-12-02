# S3 targeted-test task-graph setup attempts

These files preserve task-graph planning attempts made before the successful run at code SHA `fce648c5260bcd4b05cf530a126577fa089ba7b5`.

- `task-graph.log` / `task-graph.exit`: the initial system Java runtime attempt exited `1` because `javac` was unavailable. No test task or JUnit test ran.
- `full-jdk/task-graph.log` / `full-jdk/task-graph.exit`: rerunning the dry-run with the full Temurin JDK exited `0`.
- `no-backend/task-graph.log` / `no-backend/task-graph.exit`: dry-run with explicit backend task exclusions exited `0`; the resulting graph was used to select the final targeted command.

The original files are retained unchanged. The passing test execution and final task graph are recorded separately in [`../s3-nothing-runtime-fce648c5/README.md`](../s3-nothing-runtime-fce648c5/README.md).
