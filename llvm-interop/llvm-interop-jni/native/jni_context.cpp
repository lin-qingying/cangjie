// JNI 上下文相关桥接实现。
#include "jni_utils.h"

#include <llvm-c/Core.h>
#include <llvm/Config/llvm-config.h>

// 版本来自构建原生库的 LLVM 头文件，与实际链接工具链对应。
extern "C" JNIEXPORT jstring JNICALL Java_org_cangnova_cangjie_llvm_jni_LlvmNative_llvmVersion(
    JNIEnv* env, jclass
) {
    return env->NewStringUTF(LLVM_VERSION_STRING);
}

extern "C" JNIEXPORT jlong JNICALL Java_org_cangnova_cangjie_llvm_jni_LlvmNative_contextCreate(
    JNIEnv*,
    jclass
) {
    return ptr_to_jlong(LLVMContextCreate());
}

extern "C" JNIEXPORT void JNICALL Java_org_cangnova_cangjie_llvm_jni_LlvmNative_contextDispose(
    JNIEnv*,
    jclass,
    jlong context
) {
    if (context == 0) return;
    LLVMContextDispose(jlong_to_ptr<LLVMOpaqueContext>(context));
}
