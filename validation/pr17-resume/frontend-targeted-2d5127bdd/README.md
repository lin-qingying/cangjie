# Frontend targeted verification

This targeted Linux run covers CJO serialization, FullId, providers/qualified snapshots, and PSI plus LightTree SOURCE-to-CJO formal consumers. It uses source SHA recorded in environment.txt and a custom 2 GiB test-worker heap.

The Gradle stream is preserved byte-for-byte in gzip form. Verify uncompressed hashes with:

    gzip -dc gradle.log.gz | sha256sum
    gzip -dc dry-run.log.gz | sha256sum

The 20 JUnit XML files are the fresh reports for the classes selected in filter.init.gradle. The task audit records the actual Gradle task stream and explicit backend exclusions.
