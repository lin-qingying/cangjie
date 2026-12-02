# PSI/LightTree SOURCE → CJO → consumer verification

- Tested code SHA: `01935b415a2872035ea2048eee67ce0c9d5b48ef`.
- Toolchain: Temurin JDK 21.0.13.1+2-LTS, Gradle 9.4.0, Cangjie SDK 1.1.0 cjnative.
- Command: `command.sh`; exit status `0`; 5 JUnit XML reports and full Gradle log are retained here.
- Result: 31 passed, 0 skipped, 0 failures/errors.

Breakdown: PSI SOURCE export 7/7, LightTree SOURCE export 7/7, unexported-signature PSI/LightTree 2/2, and the complete `CfirCjmpStoredMemberInstantiationCjoTest` formal-consumer class 15/15. This verifies current PSI and LightTree output through CJO encoding and formal consumer paths.

CHIR conversion/tree and JVM-codegen task paths are excluded; no backend task was run. The command filters to the listed classes rather than running the entire analysis-tests module. SHA-256 inventory: `SHA256SUMS`.
