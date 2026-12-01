#!/usr/bin/env bash
set -euo pipefail
run_args=()
if [[ "${1:-}" == "--dry-run" ]]; then
  run_args+=(--dry-run)
elif [[ $# -ne 0 ]]; then
  echo "usage: $0 [--dry-run]" >&2
  exit 2
fi
export JAVA_HOME='/home/agent/.local/share/cjmp-tools/temurin-21.0.13+9/jdk-21.0.13+9'
export PATH="$JAVA_HOME/bin:/usr/bin:/bin"
export LD_LIBRARY_PATH="${LD_LIBRARY_PATH:-}"
source '/home/agent/.local/share/cjmp-tools/cangjie-sdk/1.1.0/cangjie/envsetup.sh'
export CANGJIE_STDLIB_MODULE="$CANGJIE_HOME/modules/linux_x86_64_cjnative"
export JAVA_TOOL_OPTIONS='-Dhttps.proxyHost=proxy -Dhttps.proxyPort=8080 -Dhttp.proxyHost=proxy -Dhttp.proxyPort=8080 -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts -Djavax.net.ssl.trustStorePassword=changeit'
exec '/home/agent/.local/share/cjmp-tools/gradle-9.4.0/gradle-9.4.0/bin/gradle' \
  --no-daemon --console=plain --continue --max-workers=1 --no-configuration-cache \
  "${run_args[@]}" \
  -I validation/pr17-resume/frontend-targeted-2d5127bdd/filter.init.gradle \
  -x :chir:chir-tree:checkKotlinGradlePluginConfigurationErrors \
  -x :chir:chir-tree:compileKotlin \
  -x :chir:chir-tree:compileJava \
  -x :chir:chir-tree:processResources \
  -x :chir:chir-tree:classes \
  -x :chir:chir-tree:jar \
  -x :chir:cfir2chir:checkKotlinGradlePluginConfigurationErrors \
  -x :chir:cfir2chir:compileKotlin \
  -x :chir:cfir2chir:compileJava \
  -x :chir:cfir2chir:processResources \
  -x :chir:cfir2chir:classes \
  -x :chir:cfir2chir:jar \
  -x :compiler:jvm-codegen:checkKotlinGradlePluginConfigurationErrors \
  -x :compiler:jvm-codegen:compileKotlin \
  -x :compiler:jvm-codegen:compileJava \
  -x :compiler:jvm-codegen:processResources \
  -x :compiler:jvm-codegen:classes \
  -x :compiler:jvm-codegen:jar \
  :cfir:cfir-serialization:test \
  :cfir:providers:test \
  :cfir:analysis-tests:test
