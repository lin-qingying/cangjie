#pragma once

namespace cangjie::llvm_native {

// 传统 JNI 目标接口和结构化发射共享进程级目标注册，避免并发重复初始化。
void initializeLLVMTargets();

} // namespace cangjie::llvm_native
