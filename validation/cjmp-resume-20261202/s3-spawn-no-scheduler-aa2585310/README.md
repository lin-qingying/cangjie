# SOURCE S3 Spawn assertion-fix attempt

- Tested commit: `aa25853103a21b9c7472793cf5ff5e5c01c3d9f5`.
- Fixture SHA-256: `bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a`.
- Exact command: [`command.txt`](command.txt); full output: [`test.log`](test.log); exit code: [`test.exit`](test.exit).
- Result: `:cfir:analysis-tests:compileTestKotlin` failed with `Unresolved reference 'interopInfo'` at line 254. No JUnit tests ran and no JUnit XML was produced for this attempt. The extension import will be added before another run.
- Environment: Linux x86_64; Eclipse Temurin full JDK `21.0.13.1+2-LTS`, `javac 21.0.13.1`; Gradle wrapper `9.4.0`; `cjc` absent and no Cangjie SDK available.
- Four unrelated generated LLT/Macro runner edits from `generateTestGeneratorForCfirAnalysisTestsTests` are preserved in [`generated-regeneration/unrelated-generated-regeneration.patch`](generated-regeneration/unrelated-generated-regeneration.patch) with its SHA-256, then only those four generated files were restored.
- This is a test compilation failure, not a Spawn execution result; it provides no semantic pass evidence.
