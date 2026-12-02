#!/usr/bin/env bash
set -euo pipefail
export SHELL=/bin/bash
export JAVA_HOME=/toolchains/jdk21/jdk-21.0.2
export PATH="$JAVA_HOME/bin:/usr/bin:/bin"
export LD_LIBRARY_PATH=/usr/lib/llvm-14/lib
source /opt/cangjie-sdk-1.1.0/cangjie/envsetup.sh
export CANGJIE_STDLIB_MODULE="$CANGJIE_HOME/modules/linux_x86_64_cjnative"
export LD_LIBRARY_PATH="/usr/lib/llvm-14/lib:${LD_LIBRARY_PATH:-}"
export GRADLE_USER_HOME=/toolchains/pr17-gradle-home
export GRADLE_RO_DEP_CACHE=/toolchains/.gradle/caches
export CANGJIE_LLVM_JNI_INTEGRATION=true
export CANGJIE_LLVM_JNI_LIBRARY_PATH=/toolchains/pr17-linux/llvm-interop/llvm-interop-jni/build/prebuilt-native/libcangjie_llvm_jni.so
cd /toolchains/pr17-linux
exec python3 validation/pr17-resume/run-linux.py "$@"
