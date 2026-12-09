#pragma once

#include <jni.h>
#include <llvm/IR/LLVMContext.h>
#include <llvm/IR/Module.h>
#include <memory>
#include <functional>

namespace cangjie::llvm_native {

// Module 必须先于 LLVMContext 销毁；所有权仅在原生构建和发射层之间移动。
struct StructuredModuleOwner {
    std::unique_ptr<llvm::LLVMContext> context;
    std::unique_ptr<llvm::Module> module;
};

// 目标 triple/DataLayout 必须在 IRBuilder 创建指令前确定，避免错误的栈对齐或地址空间。
using StructuredModuleSetup = std::function<void(llvm::Module&)>;
StructuredModuleOwner materializeStructuredModule(
    const jbyte* bytes, jsize size, const StructuredModuleSetup& setup = {});

} // namespace cangjie::llvm_native
