#!/usr/bin/env bash
set +e
export JAVA_HOME="/home/agent/.jdks/temurin-21.0.13.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
bash ./gradlew :cfir:analysis-tests:test --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphTest.stringForInUsesNativeCanonicalShape --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceCanonicalGraphLightTreeTest.stringForInUsesNativeCanonicalShape --console=plain > validation/cjmp-resume-20261202/s3-string-forin-9ea55103/test/test.log 2>&1
status=$?
printf '%s\n' "$status" > validation/cjmp-resume-20261202/s3-string-forin-9ea55103/test/test.exit
date -u +%Y-%m-%dT%H:%M:%SZ > validation/cjmp-resume-20261202/s3-string-forin-9ea55103/test/end-utc.txt
exit "$status"
