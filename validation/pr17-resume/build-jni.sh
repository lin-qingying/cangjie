#!/usr/bin/env bash
# 与 main-tests.yml 使用同一 LLVM 14 动态链接和 JNI 头输入；生成独立 prebuilt 工件。
set -euo pipefail
chroot /home/a/pr17-ubuntu22 /bin/bash -c '
set -euo pipefail
cd /toolchains/pr17-linux
mkdir -p llvm-interop/llvm-interop-jni/build/prebuilt-native build/pr17-resume/native
java_root=/toolchains/jdk21/jdk-21.0.2
g++ -std=c++17 -fPIC -shared \
    -I"$java_root/include" -I"$java_root/include/linux" -I/usr/lib/llvm-14/include \
    llvm-interop/llvm-interop-jni/native/*.cpp \
    -Wl,--no-as-needed -L/usr/lib/llvm-14/lib -lLLVM-14 \
    -o llvm-interop/llvm-interop-jni/build/prebuilt-native/libcangjie_llvm_jni.so \
    > build/pr17-resume/native/build.log 2>&1
LD_LIBRARY_PATH=/usr/lib/llvm-14/lib ldd -r llvm-interop/llvm-interop-jni/build/prebuilt-native/libcangjie_llvm_jni.so \
    > build/pr17-resume/native/dependencies.log 2>&1
if grep -Eq "not found|undefined symbol" build/pr17-resume/native/dependencies.log; then
    cat build/pr17-resume/native/dependencies.log
    exit 1
fi
sha256sum llvm-interop/llvm-interop-jni/build/prebuilt-native/libcangjie_llvm_jni.so
'
