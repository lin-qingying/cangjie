# Frontend module run evidence

The successful :compiler:frontend:test run used source SHA 63d293ac9c1d32b91be3c274367c0976b10c2996. The source code is identical to 587004dfa6b2d24f94850919ad152d139f4bdc11; only documentation and validation artifacts changed.

The two Gradle streams are gzip-compressed with their original bytes preserved. Verify their uncompressed hashes with:

    gzip -dc frontend-module-test.log.gz | sha256sum
    gzip -dc dry-run.log.gz | sha256sum

JUnit totals: 395 tests, 0 failures, 0 errors, 1 platform-assumption skip. The custom Linux run used a 2 GiB test-worker heap. command.sh and filter.init.gradle preserve the invocation and backend exclusions. task-audit.txt records the actual Gradle task stream.
