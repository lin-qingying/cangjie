#!/usr/bin/env bash
set -eo pipefail
export JAVA_HOME='/home/agent/.local/share/cjmp-tools/temurin-21.0.13+9/jdk-21.0.13+9'
export PATH="$JAVA_HOME/bin:/usr/bin:/bin"
source '/home/agent/.local/share/cjmp-tools/cangjie-sdk/1.1.0/cangjie/envsetup.sh'
export CANGJIE_STDLIB_MODULE="$CANGJIE_HOME/modules/linux_x86_64_cjnative"
export JAVA_TOOL_OPTIONS='-Dhttps.proxyHost=proxy -Dhttps.proxyPort=8080 -Dhttp.proxyHost=proxy -Dhttp.proxyPort=8080 -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts -Djavax.net.ssl.trustStorePassword=changeit'
/home/agent/.local/share/cjmp-tools/gradle-9.4.0/gradle-9.4.0/bin/gradle --no-daemon --console=plain --init-script validation/pr17-resume/r41-backend-excluded-587004d/force-test.init.gradle \
  -x :chir:chir-tree:checkKotlinGradlePluginConfigurationErrors -x :chir:chir-tree:compileKotlin -x :chir:chir-tree:compileJava -x :chir:chir-tree:processResources -x :chir:chir-tree:classes -x :chir:chir-tree:jar \
  -x :chir:cfir2chir:checkKotlinGradlePluginConfigurationErrors -x :chir:cfir2chir:compileKotlin -x :chir:cfir2chir:compileJava -x :chir:cfir2chir:processResources -x :chir:cfir2chir:classes -x :chir:cfir2chir:jar \
  -x :compiler:jvm-codegen:checkKotlinGradlePluginConfigurationErrors -x :compiler:jvm-codegen:compileKotlin -x :compiler:jvm-codegen:compileJava -x :compiler:jvm-codegen:processResources -x :compiler:jvm-codegen:classes -x :compiler:jvm-codegen:jar \
  :cfir:cfir-serialization:test --tests 'org.cangnova.cangjie.cfir.serialization.cjo.CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots'
