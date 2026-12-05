# String ForIn initial test attempt

This is the first implementation commit, `9ea55103b` (`feat(cfir): canonicalize string for-in`). It is retained as a failed attempt and is not counted as verification.

- The PSI and LightTree test methods both ran and failed the same semantic assertion: SOURCE produced a generic `Iterator<UInt8>` block instead of a native `ForIn` with kind `STRING`.
- Both JUnit XML files and the complete Gradle log are in [`test/`](test/). Gradle exited 1 after 5m 20s.
- The focused diagnostic rerun in [`root-cause-debug-jdk21/`](root-cause-debug-jdk21/) printed `iterationKind=DIRECT` and `iterableType=struct std/core/String`, confirming a type-model mismatch. It still failed at the pre-fix assertion; it is not counted as a pass.
- An earlier diagnostic attempt in [`root-cause-debug/`](root-cause-debug/) stopped before test execution because the selected `/usr/lib/jvm/java-21-openjdk-amd64` installation lacked `javac`. That environment failure is preserved separately from the product test failure.
- The first test-runner regeneration side effect is preserved in [`test/generated-regeneration/after.patch`](test/generated-regeneration/after.patch). Its hash is `3d0a2a08180f432f6166710624e2734591098f4d01a602a5af4385255f9fe481`.

The defects found here were corrected in later commits and verified at [`31f98e6223c9de24bfce71457d7e6002e51c758c`](../s3-string-forin-31f98e622/README.md).
