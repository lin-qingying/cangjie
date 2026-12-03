# String ForIn intermediate test attempt

This intermediate code commit, `f0daba5c9` (`fix(cfir): recognize String struct in source for-in`), changed String classification from class-like-only to the shared `classId` check. It is retained as a failed attempt and is not counted as verification.

- PSI and LightTree both entered the String-specific branch, then failed because the direct lookup selected no String subscript declaration. The test log and both JUnit XML files are in [`test/`](test/); Gradle exited 1 after 2m 7s.
- The cause was that CFIR stores the operator under `OperatorNameConventions.GET`, not the source token name `[]`. The later fix selects the actual GET declaration while preserving native member field `[]`.
- The final implementation is verified at [`31f98e6223c9de24bfce71457d7e6002e51c758c`](../s3-string-forin-31f98e622/README.md).
