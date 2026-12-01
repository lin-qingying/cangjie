# R41 emitted metadata probe

- Production code under probe: `42646c00f0e4859feb03f47f2bd61208063db497` (the later `775d4d8a4` changes only handoff/evidence files).
- Environment: Linux, Eclipse Adoptium JDK `21.0.13+9`, Gradle `9.4.0`; bundled `std.core.cjo` fixture 1.0.5, SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`.
- Diagnostic-only test patch: added `System.err` prints after `CfirCjoPackageMetadataProducer.produce` and before the existing assertion. It did not change the assertion or the producer input. The test source was restored to `HEAD` after the run; `diagnostic.patch` records the temporary print-only patch.
- One test executed and failed at the unchanged `metadata.imports.isEmpty()` assertion (reported at line 265 only because the temporary print statements shifted source lines; the committed assertion is line 255).
- Captured output:
  - `imports=[std.core]`.
  - External type FullIds are `Any` (`type[1]`, package id 0, key `_CNat3AnyE`) and `Object` (`type[3]`, package id 0, key `_CNat6ObjectE`).
  - The emitted declaration positions are all null; `fileInfo=[]` and `fileImports=[]`.
- This narrows this fixture's R41 failure to those external type references. It does not authorize filtering `std.core` imports: the next repair must select real definitions and grant the exact type uses. Position authorization remains a separate requirement for other Core outputs.
- Full Gradle log, JUnit XML, temporary patch, and hash inventory are retained here.
