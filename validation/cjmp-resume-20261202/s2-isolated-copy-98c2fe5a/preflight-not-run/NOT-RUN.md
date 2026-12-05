# Preflight stopped before Gradle

The initial shell preflight used `pgrep -af` with a pattern that also matched its own shell command line and an idle Gradle daemon (PID 29724). It exited before invoking the test command; there is no test result for this preflight. The command, timestamp, SHA, and raw process output are retained here. A later `jps -lv` check showed only the idle Gradle daemon and the Jps process before each actual single-process run.
