// 同一原生 Module 上的 PassBuilder 优化和 TargetMachine 发射。
#include "jni_utils.h"
#include "structured_module.h"
#include "llvm_target_support.h"

#include <llvm/Bitcode/BitcodeWriter.h>
#include <llvm/Config/llvm-config.h>
#include <llvm/IR/LegacyPassManager.h>
#include <llvm/IR/Verifier.h>
#include <llvm/MC/MCSubtargetInfo.h>
#include <llvm/MC/TargetRegistry.h>
#include <llvm/Passes/PassBuilder.h>
#include <llvm/Passes/StandardInstrumentations.h>
#include <llvm/Support/CodeGen.h>
#include <llvm/Support/ConvertUTF.h>
#include <llvm/Support/Error.h>
#include <llvm/Support/raw_ostream.h>
#include <llvm/Target/TargetMachine.h>
#include <llvm/Target/TargetOptions.h>
#if LLVM_VERSION_MAJOR < 16
#include <llvm/ADT/Optional.h>
#endif

#include <cstdint>
#include <limits>
#include <memory>
#include <optional>
#include <string>
#include <vector>

namespace {

// 发射请求单独版本化，严格检查边界，不能依赖 JVM 编码器已经执行过校验。
class EmissionReader {
public:
    EmissionReader(const jbyte* bytes, jsize size)
        : current_(reinterpret_cast<const uint8_t*>(bytes)), end_(current_ + size) {}

    uint32_t integer() {
        available(4);
        uint32_t result = (static_cast<uint32_t>(current_[0]) << 24)
            | (static_cast<uint32_t>(current_[1]) << 16)
            | (static_cast<uint32_t>(current_[2]) << 8) | current_[3];
        current_ += 4;
        return result;
    }

    bool flag() {
        available(1);
        const uint8_t result = *current_++;
        if (result > 1) throw std::runtime_error("invalid LLVM emission option flag");
        return result != 0;
    }

    std::string string() {
        const auto length = integer();
        if (length > 16U * 1024U * 1024U) throw std::runtime_error("emission option string exceeds size limit");
        available(length);
        const auto* source = reinterpret_cast<const llvm::UTF8*>(current_);
        if (!llvm::isLegalUTF8String(&source, source + length)) {
            throw std::runtime_error("invalid UTF-8 emission option string");
        }
        std::string result(reinterpret_cast<const char*>(current_), length);
        current_ += length;
        if (result.find(char(0)) != std::string::npos) throw std::runtime_error("NUL in emission option string");
        return result;
    }

    void finish() const {
        if (current_ != end_) throw std::runtime_error("trailing LLVM emission options data");
    }

private:
    void available(size_t count) const {
        if (count > static_cast<size_t>(end_ - current_)) throw std::runtime_error("truncated LLVM emission options");
    }

    const uint8_t* current_;
    const uint8_t* end_;
};

struct TargetRequest {
    std::string triple;
    std::string cpu;
    std::string features;
    uint32_t optimization;
    uint32_t relocation;
    uint32_t codeModel;
};

struct EmissionRequest {
    bool bitcode;
    bool objectCode;
    bool verifyEach;
    std::optional<std::string> pipeline;
    std::optional<TargetRequest> target;
};

EmissionRequest readRequest(EmissionReader& reader) {
    if (reader.integer() != 0x434A454DU) throw std::runtime_error("invalid LLVM emission options magic");
    if (reader.integer() != 1U) throw std::runtime_error("unsupported LLVM emission options version");
    const auto major = reader.integer();
    if (major != LLVM_VERSION_MAJOR) {
        throw std::runtime_error("LLVM emission version mismatch: expected " + std::to_string(major)
            + ", native " + LLVM_VERSION_STRING);
    }
    EmissionRequest request{reader.flag(), reader.flag(), reader.flag(), std::nullopt, std::nullopt};
    if (reader.flag()) {
        request.pipeline = reader.string();
        if (request.pipeline->find_first_not_of(" \t\r\n") == std::string::npos) {
            throw std::runtime_error("empty LLVM optimization pipeline");
        }
    }
    if (reader.flag()) {
        TargetRequest target{reader.string(), reader.string(), reader.string(), reader.integer(), reader.integer(), reader.integer()};
        if (target.triple.empty() || target.cpu.empty() || target.optimization > 5 || target.relocation > 6 || target.codeModel > 6) {
            throw std::runtime_error("invalid LLVM target machine request");
        }
        request.target = std::move(target);
    }
    if (request.objectCode && !request.target) throw std::runtime_error("object emission requires an explicit target machine");
    reader.finish();
    return request;
}

#if LLVM_VERSION_MAJOR >= 16
template <typename T> using TargetOptional = std::optional<T>;
#else
template <typename T> using TargetOptional = llvm::Optional<T>;
#endif

std::unique_ptr<llvm::TargetMachine> configureTarget(llvm::Module& module, const TargetRequest& request) {
    // 注册表是进程级共享状态；每次请求持有独立的 TargetMachine 和 Module。
    cangjie::llvm_native::initializeLLVMTargets();
    const auto triple = llvm::Triple::normalize(request.triple);
    if (!module.getTargetTriple().empty() && llvm::Triple::normalize(module.getTargetTriple()) != triple) {
        throw std::runtime_error("module target triple differs from the emission target");
    }
    std::string error;
    const auto* target = llvm::TargetRegistry::lookupTarget(triple, error);
    if (!target) throw std::runtime_error("LLVM target lookup failed: " + error);
    auto subtarget = std::unique_ptr<llvm::MCSubtargetInfo>(target->createMCSubtargetInfo(triple, "", ""));
    if (!subtarget || (request.cpu != "generic" && !subtarget->isCPUStringValid(request.cpu))) {
        throw std::runtime_error("unsupported CPU for LLVM target: " + request.cpu);
    }

    TargetOptional<llvm::Reloc::Model> relocation;
    switch (request.relocation) {
        case 0: break;
        case 1: relocation = llvm::Reloc::Static; break;
        case 2: relocation = llvm::Reloc::PIC_; break;
        case 3: relocation = llvm::Reloc::DynamicNoPIC; break;
        case 4: relocation = llvm::Reloc::ROPI; break;
        case 5: relocation = llvm::Reloc::RWPI; break;
        case 6: relocation = llvm::Reloc::ROPI_RWPI; break;
        default: throw std::runtime_error("invalid LLVM relocation mode");
    }
    TargetOptional<llvm::CodeModel::Model> codeModel;
    switch (request.codeModel) {
        case 0: case 1: break;
        case 2: codeModel = llvm::CodeModel::Tiny; break;
        case 3: codeModel = llvm::CodeModel::Small; break;
        case 4: codeModel = llvm::CodeModel::Kernel; break;
        case 5: codeModel = llvm::CodeModel::Medium; break;
        case 6: codeModel = llvm::CodeModel::Large; break;
        default: throw std::runtime_error("invalid LLVM code model");
    }
    // LLVM 对不支持的显式 CodeModel 会调用 report_fatal_error，必须在 JNI 进程内创建前校验。
    // 规则对应 LLVM X86/AArch64 getEffective*CodeModel；其他架构的显式模型需先提供其 ABI 契约。
    const llvm::Triple targetTriple(triple);
    if (codeModel) {
        if (targetTriple.isX86()) {
            if (*codeModel == llvm::CodeModel::Tiny) throw std::runtime_error("X86 does not support the tiny code model");
        } else if (targetTriple.isAArch64()) {
            if ((*codeModel != llvm::CodeModel::Small && *codeModel != llvm::CodeModel::Tiny && *codeModel != llvm::CodeModel::Large)
                || (*codeModel == llvm::CodeModel::Tiny && !targetTriple.isOSBinFormatELF())) {
                throw std::runtime_error("unsupported AArch64 code model for the target object format");
            }
        } else {
            throw std::runtime_error("explicit code model requires an audited target ABI");
        }
    }
    if (relocation && !targetTriple.isARM() && !targetTriple.isThumb() &&
        (*relocation == llvm::Reloc::ROPI || *relocation == llvm::Reloc::RWPI || *relocation == llvm::Reloc::ROPI_RWPI)) {
        throw std::runtime_error("ROPI/RWPI relocation requires an ARM target ABI");
    }
    if (relocation && *relocation == llvm::Reloc::DynamicNoPIC &&
        !(targetTriple.getArch() == llvm::Triple::x86 && targetTriple.isOSDarwin())) {
        throw std::runtime_error("distinct DynamicNoPIC relocation requires 32-bit X86 Darwin");
    }
#if LLVM_VERSION_MAJOR >= 18
    // Os/Oz use the corresponding IR pipeline; the machine optimization enum only has O0-O3.
    const auto optimization = static_cast<llvm::CodeGenOptLevel>(request.optimization >= 4 ? 2 : request.optimization);
#else
    const auto optimization = static_cast<llvm::CodeGenOpt::Level>(request.optimization >= 4 ? 2 : request.optimization);
#endif
    auto machine = std::unique_ptr<llvm::TargetMachine>(target->createTargetMachine(
        triple, request.cpu, request.features, llvm::TargetOptions(), relocation, codeModel, optimization, request.codeModel == 1));
    if (!machine) throw std::runtime_error("failed to create LLVM target machine");
    if ((relocation && machine->getRelocationModel() != *relocation) ||
        (codeModel && machine->getCodeModel() != *codeModel)) {
        throw std::runtime_error("LLVM target changed an explicitly requested relocation or code model");
    }
    const auto layout = machine->createDataLayout();
    if (!module.getDataLayoutStr().empty() && module.getDataLayout() != layout) {
        throw std::runtime_error("module DataLayout differs from the emission target");
    }
    module.setTargetTriple(triple);
    module.setDataLayout(layout);
    return machine;
}

void verifyModule(llvm::Module& module, const char* stage) {
    std::string diagnostics;
    llvm::raw_string_ostream stream(diagnostics);
    if (llvm::verifyModule(module, &stream)) {
        stream.flush();
        throw std::runtime_error(std::string("LLVM module verification failed ") + stage + ": " + diagnostics);
    }
}

void optimizeModule(llvm::Module& module, llvm::TargetMachine* target, const EmissionRequest& request) {
    if (!request.pipeline) return;
    llvm::LoopAnalysisManager loops;
    llvm::FunctionAnalysisManager functions;
    llvm::CGSCCAnalysisManager cgscc;
    llvm::ModuleAnalysisManager modules;
    llvm::PassInstrumentationCallbacks callbacks;
#if LLVM_VERSION_MAJOR >= 16
    llvm::StandardInstrumentations instrumentation(module.getContext(), false, request.verifyEach);
#else
    llvm::StandardInstrumentations instrumentation(false, request.verifyEach);
#endif
#if LLVM_VERSION_MAJOR >= 17
    instrumentation.registerCallbacks(callbacks, &modules);
#else
    instrumentation.registerCallbacks(callbacks, &functions);
#endif
    llvm::PassBuilder builder(target, llvm::PipelineTuningOptions(), TargetOptional<llvm::PGOOptions>(), &callbacks);
    builder.registerModuleAnalyses(modules);
    builder.registerCGSCCAnalyses(cgscc);
    builder.registerFunctionAnalyses(functions);
    builder.registerLoopAnalyses(loops);
    builder.crossRegisterProxies(loops, functions, cgscc, modules);
    llvm::ModulePassManager pipeline;
    if (auto error = builder.parsePassPipeline(pipeline, *request.pipeline)) {
        throw std::runtime_error("invalid LLVM optimization pipeline: " + llvm::toString(std::move(error)));
    }
    pipeline.run(module, modules);
}

using ArtifactBytes = std::vector<uint8_t>;

std::vector<ArtifactBytes> emitArtifacts(llvm::Module& module, llvm::TargetMachine* target, const EmissionRequest& request) {
    verifyModule(module, "before optimization");
    optimizeModule(module, target, request);
    verifyModule(module, "after optimization");
    std::string ir;
    llvm::raw_string_ostream irStream(ir);
    module.print(irStream, nullptr);
    irStream.flush();
    std::vector<ArtifactBytes> artifacts(3);
    artifacts[0].assign(ir.begin(), ir.end());
    if (request.bitcode) {
        llvm::SmallVector<char, 0> buffer;
        llvm::raw_svector_ostream stream(buffer);
        llvm::WriteBitcodeToFile(module, stream);
        artifacts[1].assign(buffer.begin(), buffer.end());
    }
    if (request.objectCode) {
        llvm::SmallVector<char, 0> buffer;
        llvm::raw_svector_ostream stream(buffer);
        llvm::legacy::PassManager passes;
#if LLVM_VERSION_MAJOR >= 18
        const auto fileType = llvm::CodeGenFileType::ObjectFile;
#else
        const auto fileType = llvm::CGFT_ObjectFile;
#endif
        if (target->addPassesToEmitFile(passes, stream, nullptr, fileType)) {
            throw std::runtime_error("LLVM target cannot emit object code");
        }
        passes.run(module);
        artifacts[2].assign(buffer.begin(), buffer.end());
    }
    return artifacts;
}

jobjectArray toJavaArtifacts(JNIEnv* env, const std::vector<ArtifactBytes>& artifacts) {
    auto byteClass = env->FindClass("[B");
    if (!byteClass) return nullptr;
    auto result = env->NewObjectArray(static_cast<jsize>(artifacts.size()), byteClass, nullptr);
    if (!result) return nullptr;
    for (size_t index = 0; index < artifacts.size(); ++index) {
        const auto& bytes = artifacts[index];
        if (bytes.size() > static_cast<size_t>(std::numeric_limits<jsize>::max())) {
            throw std::runtime_error("LLVM emission artifact exceeds JNI array size");
        }
        auto array = env->NewByteArray(static_cast<jsize>(bytes.size()));
        if (!array) return nullptr;
        if (!bytes.empty()) env->SetByteArrayRegion(array, 0, static_cast<jsize>(bytes.size()),
            reinterpret_cast<const jbyte*>(bytes.data()));
        if (env->ExceptionCheck()) return nullptr;
        env->SetObjectArrayElement(result, static_cast<jsize>(index), array);
        env->DeleteLocalRef(array);
        if (env->ExceptionCheck()) return nullptr;
    }
    return result;
}

} // namespace

extern "C" JNIEXPORT jobjectArray JNICALL Java_org_cangnova_cangjie_llvm_jni_StructuredLlvmNative_emitModuleFromPlan(
    JNIEnv* env, jclass, jbyteArray planBytes, jbyteArray optionBytes
) {
    try {
        if (!planBytes || !optionBytes) throw std::runtime_error("LLVM emission plan and options must not be null");
        const auto planSize = env->GetArrayLength(planBytes);
        const auto optionSize = env->GetArrayLength(optionBytes);
        std::vector<jbyte> plan(planSize), options(optionSize);
        env->GetByteArrayRegion(planBytes, 0, planSize, plan.data());
        if (env->ExceptionCheck()) return nullptr;
        env->GetByteArrayRegion(optionBytes, 0, optionSize, options.data());
        if (env->ExceptionCheck()) return nullptr;
        EmissionReader reader(options.data(), optionSize);
        const auto request = readRequest(reader);
        std::unique_ptr<llvm::TargetMachine> target;
        auto owner = cangjie::llvm_native::materializeStructuredModule(plan.data(), planSize, [&](llvm::Module& module) {
            if (request.target) target = configureTarget(module, *request.target);
        });
        return toJavaArtifacts(env, emitArtifacts(*owner.module, target.get(), request));
    } catch (const std::exception& error) {
        throw_llvm_exception(env, error.what());
        return nullptr;
    } catch (...) {
        throw_llvm_exception(env, "unexpected structured LLVM emission failure");
        return nullptr;
    }
}
