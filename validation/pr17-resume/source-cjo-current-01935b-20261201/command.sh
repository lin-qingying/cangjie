#!/usr/bin/env bash
set -euo pipefail
export JAVA_HOME='/home/agent/.gradle/jdks/eclipse_adoptium-21-amd64-linux.2'
export PATH="$JAVA_HOME/bin:/usr/bin:/bin"
export LD_LIBRARY_PATH="${LD_LIBRARY_PATH:-}"
export CANGJIE_HOME='/tmp/cangjie-sdk/1.1.0/cangjie'
export CANGJIE_STDLIB_MODULE="$CANGJIE_HOME/modules/linux_x86_64_cjnative"
export JAVA_TOOL_OPTIONS='-Dhttps.proxyHost=proxy -Dhttps.proxyPort=8080 -Dhttp.proxyHost=proxy -Dhttp.proxyPort=8080 -Djavax.net.ssl.trustStore=/home/agent/.gradle/cjmp-proxy-truststore.jks -Djavax.net.ssl.trustStorePassword=changeit'
exec bash ./gradlew --no-daemon --no-build-cache --no-configuration-cache --max-workers=1 --console=plain --continue \
  -x :chir:chir-tree:checkKotlinGradlePluginConfigurationErrors \
  -x :chir:chir-tree:compileKotlin -x :chir:chir-tree:compileJava \
  -x :chir:chir-tree:processResources -x :chir:chir-tree:classes -x :chir:chir-tree:jar \
  -x :chir:cfir2chir:checkKotlinGradlePluginConfigurationErrors \
  -x :chir:cfir2chir:compileKotlin -x :chir:cfir2chir:compileJava \
  -x :chir:cfir2chir:processResources -x :chir:cfir2chir:classes -x :chir:cfir2chir:jar \
  -x :compiler:jvm-codegen:checkKotlinGradlePluginConfigurationErrors \
  -x :compiler:jvm-codegen:compileKotlin -x :compiler:jvm-codegen:compileJava \
  -x :compiler:jvm-codegen:processResources -x :compiler:jvm-codegen:classes -x :compiler:jvm-codegen:jar \
  :cfir:analysis-tests:cleanTest :cfir:analysis-tests:test \
  --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceExpressionExportTest \
  --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceExpressionExportLightTreeTest \
  --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceExpressionExportUnexportedSignatureTest \
  --tests org.cangnova.cangjie.cfir.analysis.tests.CfirSourceExpressionExportUnexportedSignatureLightTreeTest \
  --tests org.cangnova.cangjie.cfir.analysis.tests.CfirCjmpStoredMemberInstantiationCjoTest
