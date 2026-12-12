// Batched structured module construction through the LLVM C++ API.
#include "jni_utils.h"
#include "structured_module.h"

#include <llvm/Bitcode/BitcodeWriter.h>
#include <llvm/Config/llvm-config.h>
#include <llvm/IR/BasicBlock.h>
#include <llvm/IR/Constants.h>
#include <llvm/IR/DataLayout.h>
#include <llvm/Support/Error.h>
#include <llvm/Support/ConvertUTF.h>
#include <llvm/IR/Function.h>
#include <llvm/IR/IRBuilder.h>
#include <llvm/IR/Intrinsics.h>
#include <llvm/IR/LLVMContext.h>
#include <llvm/IR/Module.h>
#include <llvm/IR/NoFolder.h>
#include <llvm/IR/Metadata.h>
#include <llvm/IR/Verifier.h>
#include <llvm/Support/raw_ostream.h>
#include <llvm/Transforms/Utils/ModuleUtils.h>
#include <llvm/ADT/SmallVector.h>

#include <cstdint>
#include <limits>
#include <memory>
#include <unordered_map>
#include <unordered_set>
#include <vector>
#include <variant>

namespace {

class PlanReader {
public:
    PlanReader(const jbyte* data, jsize size) : current_(reinterpret_cast<const uint8_t*>(data)), end_(current_ + size) {}

    bool readAbiFlag() {
        const auto flag = readByte();
        if (flag > 1) throw std::runtime_error("invalid ABI flag");
        return flag != 0;
    }

    uint8_t readByte() {
        requireAvailable(1);
        return *current_++;
    }

    uint32_t readU32() {
        requireAvailable(4);
        const uint32_t value = (static_cast<uint32_t>(current_[0]) << 24)
            | (static_cast<uint32_t>(current_[1]) << 16)
            | (static_cast<uint32_t>(current_[2]) << 8)
            | static_cast<uint32_t>(current_[3]);
        current_ += 4;
        return value;
    }

    int32_t readI32() { return static_cast<int32_t>(readU32()); }

    uint64_t readU64() {
        const uint64_t high = readU32();
        const uint64_t low = readU32();
        return (high << 32) | low;
    }

    int64_t readI64() { return static_cast<int64_t>(readU64()); }

    std::string readString() {
        const uint32_t size = readU32();
        if (size > 16U * 1024U * 1024U) throw std::runtime_error("LLVM plan string exceeds size limit");
        requireAvailable(size);
        const auto* utf8 = reinterpret_cast<const llvm::UTF8*>(current_);
        if (!llvm::isLegalUTF8String(&utf8, utf8 + size)) throw std::runtime_error("invalid UTF-8 LLVM plan string");
        std::string value(reinterpret_cast<const char*>(current_), size);
        current_ += size;
        return value;
    }

    uint32_t readCount(const char* label) {
        const uint32_t count = readU32();
        if (count > 1000000U) throw std::runtime_error(std::string("LLVM plan ") + label + " count exceeds limit");
        return count;
    }

    void requireFinished() const {
        if (current_ != end_) throw std::runtime_error("trailing bytes after LLVM module plan");
    }

private:
    void requireAvailable(size_t count) const {
        if (count > static_cast<size_t>(end_ - current_)) throw std::runtime_error("truncated LLVM module plan");
    }

    const uint8_t* current_;
    const uint8_t* end_;
};

struct PlanTypeRecord {
    uint32_t id;
    uint32_t kind;
    uint32_t bitWidth;
    std::string name;
    int32_t arrayLength;
    uint32_t addressSpace;
    std::vector<uint32_t> elements;
};

struct PlanOperandRecord {
    uint8_t kind;
    uint64_t value;
};

struct PlanInstructionRecord {
    int32_t result;
    int32_t resultType;
    uint32_t opcode;
    std::vector<PlanOperandRecord> operands;
    bool tailCall = false;
    std::vector<uint32_t> noUndefArguments;
};

struct PlanBlockRecord {
    uint32_t id;
    std::string name;
    std::vector<PlanInstructionRecord> instructions;
};

struct PlanParameterRecord {
    std::string name;
    uint32_t type;
    uint32_t value;
    bool noUndef;
    uint32_t alignment;
};

struct PlanFunctionRecord {
    std::string name;
    uint32_t returnType;
    llvm::CallingConv::ID convention;
    bool noUnwind;
    bool dsoLocal;
    bool internalLinkage;
    std::vector<PlanParameterRecord> parameters;
    std::vector<PlanBlockRecord> blocks;
    std::vector<std::pair<std::string, uint32_t>> metadata;
};

struct PlanGlobalRecord {
    std::string name;
    uint32_t type;
    bool mutableValue;
    bool hasInitializer;
    uint64_t bits;
    uint32_t linkage;
    uint32_t visibility;
    uint64_t alignment;
    int32_t initializerFunctionIndex;
    int32_t initializerConstantIndex;
    std::vector<std::pair<std::string, std::string>> attributes;
    int32_t relatedType;
    bool unnamedAddress;
    std::vector<std::pair<std::string, uint32_t>> metadata;
};

struct PlanConstantRecord {
    uint32_t type;
    uint32_t kind;
    uint64_t bits;
    std::vector<uint32_t> references;
};

struct MetadataStringRecord { std::string value; };
struct MetadataConstantRecord { uint32_t index; };
struct MetadataTupleRecord { bool distinct; std::vector<int32_t> operands; };
using PlanMetadataRecord = std::variant<MetadataStringRecord, MetadataConstantRecord, MetadataTupleRecord>;

struct PlanNamedMetadataRecord {
    std::string name;
    std::vector<uint32_t> nodes;
};

struct PlanRecord {
    std::string name;
    std::string triple;
    std::string dataLayout;
    std::vector<PlanTypeRecord> types;
    std::vector<PlanFunctionRecord> functions;
    std::vector<PlanGlobalRecord> globals;
    std::vector<PlanConstantRecord> constants;
    std::vector<PlanMetadataRecord> metadata;
    std::vector<PlanNamedMetadataRecord> namedMetadata;
    std::vector<uint32_t> initializerFunctions;
};

std::vector<std::pair<std::string, uint32_t>> readAttachments(PlanReader& reader) {
    std::vector<std::pair<std::string, uint32_t>> result;
    const auto count = reader.readCount("metadata attachments");
    for (uint32_t i = 0; i < count; ++i) {
        auto name = reader.readString();
        const auto node = reader.readU32();
        result.emplace_back(std::move(name), node);
    }
    return result;
}

PlanRecord readPlan(PlanReader& reader) {
    if (reader.readU32() != 0x434A4C50U) throw std::runtime_error("invalid LLVM module plan magic");
    if (reader.readU32() != 27U) throw std::runtime_error("unsupported LLVM module plan version");

    PlanRecord plan;
    plan.name = reader.readString();
    plan.triple = reader.readString();
    plan.dataLayout = reader.readString();

    const uint32_t typeCount = reader.readCount("types");
    for (uint32_t index = 0; index < typeCount; ++index) {
        PlanTypeRecord type;
        type.id = reader.readU32();
        type.kind = reader.readU32();
        type.bitWidth = reader.readU32();
        type.name = reader.readString();
        type.arrayLength = reader.readI32();
        type.addressSpace = reader.readU32();
        const auto count = reader.readCount("type elements");
        for (uint32_t i = 0; i < count; ++i) type.elements.push_back(reader.readU32());
        plan.types.push_back(std::move(type));
    }

    const auto constantCount = reader.readCount("constants");
    for (uint32_t i = 0; i < constantCount; ++i) {
        PlanConstantRecord constant{reader.readU32(), reader.readU32(), reader.readU64(), {}};
        const auto count = reader.readCount("constant references");
        for (uint32_t j = 0; j < count; ++j) constant.references.push_back(reader.readU32());
        plan.constants.push_back(std::move(constant));
    }
    const auto metadataCount = reader.readCount("metadata entries");
    for (uint32_t i = 0; i < metadataCount; ++i) {
        switch (reader.readByte()) {
            case 0: plan.metadata.push_back(MetadataStringRecord{reader.readString()}); break;
            case 1: plan.metadata.push_back(MetadataConstantRecord{reader.readU32()}); break;
            case 2: {
                const auto distinct = reader.readByte();
                if (distinct > 1) throw std::runtime_error("invalid distinct metadata flag");
                MetadataTupleRecord tuple{distinct != 0, {}};
                const auto count = reader.readCount("metadata tuple operands");
                for (uint32_t j = 0; j < count; ++j) {
                    const auto operand = reader.readI32();
                    if (operand < -1) throw std::runtime_error("invalid metadata operand index");
                    tuple.operands.push_back(operand);
                }
                plan.metadata.push_back(std::move(tuple));
                break;
            }
            default: throw std::runtime_error("unknown metadata kind");
        }
    }
    const auto namedCount = reader.readCount("named metadata");
    for (uint32_t i = 0; i < namedCount; ++i) {
        PlanNamedMetadataRecord named{reader.readString(), {}};
        const auto count = reader.readCount("named metadata nodes");
        for (uint32_t j = 0; j < count; ++j) named.nodes.push_back(reader.readU32());
        plan.namedMetadata.push_back(std::move(named));
    }
    const uint32_t globalCount = reader.readCount("globals");
    for (uint32_t index = 0; index < globalCount; ++index) {
        PlanGlobalRecord global;
        global.name = reader.readString();
        global.type = reader.readU32();
        const auto mutableValue = reader.readByte();
        const auto hasInitializer = reader.readByte();
        if (mutableValue > 1 || hasInitializer > 1) throw std::runtime_error("invalid global flags");
        global.mutableValue = mutableValue != 0;
        global.hasInitializer = hasInitializer != 0;
        global.bits = global.hasInitializer ? reader.readU64() : 0;
        global.linkage = reader.readU32();
        global.visibility = reader.readU32();
        global.alignment = reader.readU64();
        global.initializerFunctionIndex = reader.readI32();
        global.initializerConstantIndex = reader.readI32();
        const auto attributeCount = reader.readCount("global attributes");
        for (uint32_t i = 0; i < attributeCount; ++i) {
            auto name = reader.readString();
            auto value = reader.readString();
            global.attributes.emplace_back(std::move(name), std::move(value));
        }
        global.relatedType = reader.readI32();
        const auto unnamedAddress = reader.readByte();
        if (global.relatedType < -1 || unnamedAddress > 1) throw std::runtime_error("invalid global metadata flags");
        global.unnamedAddress = unnamedAddress != 0;
        global.metadata = readAttachments(reader);
        plan.globals.push_back(std::move(global));
    }
    const uint32_t functionCount = reader.readCount("functions");
    for (uint32_t functionIndex = 0; functionIndex < functionCount; ++functionIndex) {
        PlanFunctionRecord function;
        function.name = reader.readString();
        function.returnType = reader.readU32();
        switch (reader.readU32()) {
            case 0: function.convention = llvm::CallingConv::C; break;
            case 1: function.convention = llvm::CallingConv::Fast; break;
            case 2: function.convention = llvm::CallingConv::Cold; break;
            default: throw std::runtime_error("unknown calling convention");
        }
        function.noUnwind = reader.readAbiFlag();
        function.dsoLocal = reader.readAbiFlag();
        function.internalLinkage = reader.readAbiFlag();
        const uint32_t parameterCount = reader.readCount("parameters");
        for (uint32_t index = 0; index < parameterCount; ++index) {
            function.parameters.push_back({reader.readString(), reader.readU32(), reader.readU32(), reader.readAbiFlag(), reader.readU32()});
        }
        const uint32_t blockCount = reader.readCount("blocks");
        for (uint32_t blockIndex = 0; blockIndex < blockCount; ++blockIndex) {
            PlanBlockRecord block;
            block.id = reader.readU32();
            block.name = reader.readString();
            const uint32_t instructionCount = reader.readCount("instructions");
            for (uint32_t instructionIndex = 0; instructionIndex < instructionCount; ++instructionIndex) {
                PlanInstructionRecord instruction;
                instruction.result = reader.readI32();
                instruction.resultType = reader.readI32();
                if (instruction.result < -1 || instruction.resultType < -1) throw std::runtime_error("invalid optional instruction identity");
                instruction.opcode = reader.readU32();
                if (instruction.opcode == 65) {
                    instruction.tailCall = reader.readAbiFlag();
                    const auto count = reader.readCount("noundef arguments");
                    for (uint32_t i = 0; i < count; ++i) instruction.noUndefArguments.push_back(reader.readU32());
                }
                const uint32_t operandCount = reader.readCount("operands");
                for (uint32_t operandIndex = 0; operandIndex < operandCount; ++operandIndex) {
                    const uint8_t kind = reader.readByte();
                    const uint64_t value = (kind == 0 || kind == 2 || kind == 3 || kind == 4 || kind == 5 || kind == 6) ? reader.readU32() : kind == 1 ? reader.readU64() : 0;
                    if (kind > 6) throw std::runtime_error("unknown LLVM plan operand kind");
                    instruction.operands.push_back({kind, value});
                }
                block.instructions.push_back(std::move(instruction));
            }
            function.blocks.push_back(std::move(block));
        }
        function.metadata = readAttachments(reader);
        plan.functions.push_back(std::move(function));
    }
    const auto initializerCount = reader.readCount("initializers");
    for (uint32_t index = 0; index < initializerCount; ++index) {
        plan.initializerFunctions.push_back(reader.readU32());
    }
    reader.requireFinished();
    return plan;
}

llvm::Type* resolveType(uint32_t id, const std::unordered_map<uint32_t, llvm::Type*>& types) {
    const auto found = types.find(id);
    if (found == types.end()) throw std::runtime_error("LLVM plan references an unknown type");
    return found->second;
}

llvm::Value* resolveValue(uint32_t id, const std::unordered_map<uint32_t, llvm::Value*>& values) {
    const auto found = values.find(id);
    if (found == values.end()) throw std::runtime_error("LLVM plan references an undefined SSA value");
    return found->second;
}

llvm::Constant* scalarConstant(llvm::Type* type, uint64_t bits) {
    if (auto* integer = llvm::dyn_cast<llvm::IntegerType>(type)) {
        return llvm::ConstantInt::get(integer, bits, true);
    }
    if (auto* pointer = llvm::dyn_cast<llvm::PointerType>(type)) {
        if (bits != 0) throw std::runtime_error("non-null pointer literal");
        return llvm::ConstantPointerNull::get(pointer);
    }
    if (type->isAggregateType()) {
        if (bits != 0 || !type->isSized()) throw std::runtime_error("invalid aggregate zero initializer");
        return llvm::ConstantAggregateZero::get(type);
    }
    if (!type->isFloatTy() && !type->isDoubleTy()) throw std::runtime_error("invalid scalar constant type");
    if (type->isFloatTy() && bits > 0xffffffffULL) throw std::runtime_error("invalid Float32 bits");
    const auto& semantics = type->isFloatTy() ? llvm::APFloat::IEEEsingle() : llvm::APFloat::IEEEdouble();
    return llvm::ConstantFP::get(type->getContext(), llvm::APFloat(semantics, llvm::APInt(type->isFloatTy() ? 32 : 64, bits)));
}

// Use exactly the same type construction for module generation and layout queries.
std::unordered_map<uint32_t, llvm::Type*> buildTypes(const PlanRecord& plan, llvm::LLVMContext& context) {
    std::unordered_map<uint32_t, llvm::Type*> types;
    for (const auto& record : plan.types) {
        llvm::Type* type = nullptr;
        if (record.kind < 5 && (!record.name.empty() || record.arrayLength != 0 || !record.elements.empty())) {
            throw std::runtime_error("unexpected scalar type metadata");
        }
        if (record.kind != 1 && record.bitWidth != 0) throw std::runtime_error("unexpected type width");
        if (record.addressSpace > 0xffffffU || (record.kind != 4 && record.addressSpace != 0)) {
            throw std::runtime_error("invalid pointer address space");
        }
        switch (record.kind) {
            case 0: type = llvm::Type::getVoidTy(context); break;
            case 1:
                if (record.bitWidth == 0 || record.bitWidth > 8388608U) throw std::runtime_error("invalid integer width");
                type = llvm::IntegerType::get(context, record.bitWidth);
                break;
            case 2: type = llvm::Type::getFloatTy(context); break;
            case 3: type = llvm::Type::getDoubleTy(context); break;
            case 4: type = llvm::PointerType::get(context, record.addressSpace); break;
            case 5: {
                if (!record.name.empty() || record.arrayLength < 0 || record.elements.size() != 1) throw std::runtime_error("invalid array type");
                auto* element = resolveType(record.elements[0], types);
                if (!element->isSized() || !llvm::ArrayType::isValidElementType(element)) throw std::runtime_error("invalid array element");
                type = llvm::ArrayType::get(element, record.arrayLength);
                break;
            }
            case 6: {
                if (record.arrayLength != 0) throw std::runtime_error("invalid struct metadata");
                std::vector<llvm::Type*> elements;
                for (auto id : record.elements) {
                    auto* element = resolveType(id, types);
                    if (!element->isSized() || !llvm::StructType::isValidElementType(element)) throw std::runtime_error("invalid struct element");
                    elements.push_back(element);
                }
                if (record.name.empty()) {
                    type = llvm::StructType::get(context, elements);
                } else {
                    if (llvm::StructType::getTypeByName(context, record.name)) throw std::runtime_error("duplicate struct name");
                    auto* structure = llvm::StructType::create(context, record.name);
                    structure->setBody(elements);
                    type = structure;
                }
                break;
            }
            default: throw std::runtime_error("unknown LLVM plan type kind");
        }
        if (!types.emplace(record.id, type).second) throw std::runtime_error("duplicate LLVM plan type ID");
    }

    return types;
}

cangjie::llvm_native::StructuredModuleOwner buildModule(
    const PlanRecord& plan, const cangjie::llvm_native::StructuredModuleSetup& setup
) {
    auto ownedContext = std::make_unique<llvm::LLVMContext>();
    auto& context = *ownedContext;
#if LLVM_VERSION_MAJOR == 14
    context.enableOpaquePointers();
#endif
    auto module = std::make_unique<llvm::Module>(plan.name, context);
    if (!plan.triple.empty()) module->setTargetTriple(plan.triple);
    if (!plan.dataLayout.empty()) {
        auto parsed = llvm::DataLayout::parse(plan.dataLayout);
        if (!parsed) throw std::runtime_error("invalid LLVM DataLayout: " + llvm::toString(parsed.takeError()));
        module->setDataLayout(*parsed);
    }

    if (setup) setup(*module);
    const auto types = buildTypes(plan, context);

    std::unordered_set<uint32_t> moduleInitializerIndices;
    for (const auto index : plan.initializerFunctions) {
        if (index >= plan.functions.size() || !moduleInitializerIndices.insert(index).second) {
            throw std::runtime_error("invalid or duplicate module initializer index");
        }
    }

    std::vector<llvm::Function*> functions;
    for (size_t functionIndex = 0; functionIndex < plan.functions.size(); ++functionIndex) {
        const auto& functionRecord = plan.functions[functionIndex];
        llvm::Type* returnType = resolveType(functionRecord.returnType, types);
        std::vector<llvm::Type*> parameterTypes;
        for (const auto& parameter : functionRecord.parameters) {
            auto* parameterType = resolveType(parameter.type, types);
            if (!llvm::FunctionType::isValidArgumentType(parameterType)) throw std::runtime_error("invalid function parameter type");
            parameterTypes.push_back(parameterType);
        }
        auto* functionType = llvm::FunctionType::get(returnType, parameterTypes, false);
        if (functionRecord.name.empty() || module->getNamedValue(functionRecord.name)) throw std::runtime_error("duplicate or empty function name");
        if (functionRecord.internalLinkage && functionRecord.blocks.empty()) throw std::runtime_error("internal function requires a body");
        const auto linkage = (functionRecord.internalLinkage || moduleInitializerIndices.count(static_cast<uint32_t>(functionIndex))) && !functionRecord.blocks.empty()
            ? llvm::GlobalValue::InternalLinkage
            : llvm::GlobalValue::ExternalLinkage;
        functions.push_back(llvm::Function::Create(functionType, linkage, functionRecord.name, module.get()));
        auto* target = functions.back();
        target->setCallingConv(functionRecord.convention);
        if (functionRecord.noUnwind) target->setDoesNotThrow();
        if (functionRecord.dsoLocal) target->setDSOLocal(true);
        for (unsigned i = 0; i < functionRecord.parameters.size(); ++i) {
            const auto& parameter = functionRecord.parameters[i];
            if (parameter.noUndef) target->addParamAttr(i, llvm::Attribute::NoUndef);
            const auto alignment = parameter.alignment;
            if (alignment != 0) {
                if (!parameterTypes[i]->isPointerTy() || (alignment & (alignment - 1)) || alignment > INT32_MAX)
                    throw std::runtime_error("invalid parameter alignment");
                target->addParamAttr(i, llvm::Attribute::getWithAlignment(context, llvm::Align(alignment)));
            }
        }
    }
    std::vector<llvm::GlobalVariable*> globals;
    std::vector<llvm::StructType*> relatedLayouts;
    std::unordered_set<llvm::StructType*> seenRelatedLayouts;
    for (const auto& record : plan.globals) {
        auto* type = resolveType(record.type, types);
        if (!type->isSized() || record.name.empty() || module->getNamedValue(record.name)) {
            throw std::runtime_error("invalid global type or name");
        }
        const auto functionIndex = record.initializerFunctionIndex;
        const auto constantIndex = record.initializerConstantIndex;
        if (constantIndex < -1 || (constantIndex >= 0 &&
            (record.hasInitializer || functionIndex >= 0 || static_cast<size_t>(constantIndex) >= plan.constants.size()))) {
            throw std::runtime_error("invalid global constant initializer");
        }
        if (functionIndex < -1 || (functionIndex >= 0 &&
            (record.hasInitializer || !type->isPointerTy() || static_cast<size_t>(functionIndex) >= functions.size()))) {
            throw std::runtime_error("invalid global function initializer");
        }
        if (record.linkage > 3 || record.visibility > 2 ||
            (record.linkage != 0 && !record.hasInitializer && functionIndex < 0 && constantIndex < 0) ||
            ((record.linkage == 1 || record.linkage == 2) && record.visibility != 0)) {
            throw std::runtime_error("invalid global linkage or visibility");
        }
        if (record.alignment > (1ULL << 32) || (record.alignment && (record.alignment & (record.alignment - 1)))) {
            throw std::runtime_error("invalid global alignment");
        }
        const auto linkage = record.linkage == 1 ? llvm::GlobalValue::InternalLinkage
            : record.linkage == 2 ? llvm::GlobalValue::PrivateLinkage
            : record.linkage == 3 ? llvm::GlobalValue::LinkOnceODRLinkage : llvm::GlobalValue::ExternalLinkage;
        llvm::Constant* initializer = record.hasInitializer ? scalarConstant(type, record.bits) : nullptr;
        if (functionIndex >= 0) {
            initializer = functions[functionIndex];
            if (initializer->getType() != type) throw std::runtime_error("global function initializer type mismatch");
        }
        auto* global = new llvm::GlobalVariable(*module, type, !record.mutableValue, linkage, initializer, record.name);
        if (record.visibility == 1) global->setVisibility(llvm::GlobalValue::HiddenVisibility);
        if (record.visibility == 2) global->setVisibility(llvm::GlobalValue::ProtectedVisibility);
        if (record.alignment) global->setAlignment(llvm::Align(record.alignment));
        if (record.unnamedAddress) global->setUnnamedAddr(llvm::GlobalValue::UnnamedAddr::Global);
        std::unordered_set<std::string> attributeNames;
        for (const auto& attribute : record.attributes) {
            if (attribute.first.empty() || attribute.first.find_first_not_of(" \t\r\n") == std::string::npos ||
                attribute.first.find(char(0)) != std::string::npos || attribute.second.find(char(0)) != std::string::npos ||
                !attributeNames.insert(attribute.first).second) throw std::runtime_error("invalid global attribute");
            global->addAttribute(attribute.first, attribute.second);
        }
        if (record.relatedType >= 0) {
            auto* related = llvm::dyn_cast<llvm::StructType>(resolveType(record.relatedType, types));
            if (!related || !related->hasName()) throw std::runtime_error("RelatedType requires named struct");
            global->setMetadata("RelatedType", llvm::MDNode::get(context, llvm::MDString::get(context, related->getName())));
            if (seenRelatedLayouts.insert(related).second) relatedLayouts.push_back(related);
        }
        globals.push_back(global);
    }

    // Register every global before materializing address constants, including forward references.
    std::vector<llvm::Constant*> constants;
    for (const auto& record : plan.constants) {
        auto* type = resolveType(record.type, types);
        if (!type->isSized()) throw std::runtime_error("invalid constant type");
        llvm::Constant* constant = nullptr;
        if (record.kind == 0) {
            if (!record.references.empty()) throw std::runtime_error("unexpected constant references");
            constant = scalarConstant(type, record.bits);
        } else if (record.kind == 1) {
            auto* array = llvm::dyn_cast<llvm::ArrayType>(type);
            auto* structure = llvm::dyn_cast<llvm::StructType>(type);
            if (record.bits != 0 || (!array && !structure) ||
                record.references.size() != (array ? array->getNumElements() : structure->getNumElements())) {
                throw std::runtime_error("invalid aggregate constant");
            }
            std::vector<llvm::Constant*> fields;
            for (size_t i = 0; i < record.references.size(); ++i) {
                auto index = record.references[i];
                if (index >= constants.size()) throw std::runtime_error("invalid constant dependency");
                auto* child = constants[index];
                if (child->getType() != (array ? array->getElementType() : structure->getElementType(i))) {
                    throw std::runtime_error("constant element type mismatch");
                }
                fields.push_back(child);
            }
            constant = array ? llvm::ConstantArray::get(array, fields) : llvm::ConstantStruct::get(structure, fields);
        } else if (record.kind == 4) {
            // A tagged short bitmap is runtime metadata, not a heap reference.
            const auto& layout = module->getDataLayout();
            if (!type->isPointerTy() || type->getPointerAddressSpace() != 0 ||
                (record.bits >> 63) == 0 || !record.references.empty() || plan.dataLayout.empty() ||
                layout.getPointerSizeInBits(0) != 64 || layout.isNonIntegralAddressSpace(0)) {
                throw std::runtime_error("invalid short GC bitmap native pointer tag");
            }
            constant = llvm::ConstantExpr::getIntToPtr(llvm::ConstantInt::get(llvm::Type::getInt64Ty(context), record.bits), type);
        } else if (record.kind == 5) {
            if (!type->isPointerTy() || type->getPointerAddressSpace() != 0 ||
                record.bits > static_cast<uint64_t>(std::numeric_limits<int32_t>::max()) ||
                record.references.size() != 1 || record.references[0] >= globals.size()) {
                throw std::runtime_error("invalid global array element address");
            }
            auto* global = globals[record.references[0]];
            auto* array = llvm::dyn_cast<llvm::ArrayType>(global->getValueType());
            if (!array || !array->getElementType()->isPointerTy() ||
                array->getElementType()->getPointerAddressSpace() != 0 ||
                record.bits >= array->getNumElements()) {
                throw std::runtime_error("global array element address requires pointer array");
            }
            llvm::Constant* indices[] = {
                llvm::ConstantInt::get(llvm::Type::getInt32Ty(context), 0),
                llvm::ConstantInt::get(llvm::Type::getInt32Ty(context), record.bits),
            };
            constant = llvm::ConstantExpr::getInBoundsGetElementPtr(array, global, indices);
        } else if (record.kind == 6) {
            if (!type->isPointerTy() || type->getPointerAddressSpace() != 1 || record.bits != 0 ||
                record.references.size() != 1 || record.references[0] >= globals.size())
                throw std::runtime_error("invalid managed global address");
            constant = llvm::ConstantExpr::getAddrSpaceCast(globals[record.references[0]], type);
        } else if (record.kind == 2 || record.kind == 3) {
            if (!type->isPointerTy() || record.bits != 0 || record.references.size() != 1) throw std::runtime_error("invalid address constant");
            auto index = record.references[0];
            if (record.kind == 2 && index < functions.size()) constant = functions[index];
            if (record.kind == 3 && index < globals.size()) constant = globals[index];
        }
        if (!constant || constant->getType() != type) throw std::runtime_error("invalid constant");
        constants.push_back(constant);
    }
    // 常量引用的符号已经全部声明，再按 DAG 顺序物化元数据，保留共享节点和 distinct 身份。
    std::vector<llvm::Metadata*> metadata;
    for (const auto& record : plan.metadata) {
        if (const auto* string = std::get_if<MetadataStringRecord>(&record)) {
            metadata.push_back(llvm::MDString::get(context, string->value));
        } else if (const auto* value = std::get_if<MetadataConstantRecord>(&record)) {
            if (value->index >= constants.size()) throw std::runtime_error("unknown metadata constant");
            metadata.push_back(llvm::ConstantAsMetadata::get(constants[value->index]));
        } else {
            const auto& tuple = std::get<MetadataTupleRecord>(record);
            llvm::SmallVector<llvm::Metadata*, 8> operands;
            for (const auto id : tuple.operands) {
                if (id < -1 || (id >= 0 && static_cast<size_t>(id) >= metadata.size())) {
                    throw std::runtime_error("metadata tuples require earlier operands");
                }
                operands.push_back(id == -1 ? nullptr : metadata[id]);
            }
            metadata.push_back(tuple.distinct ? llvm::MDTuple::getDistinct(context, operands)
                : llvm::MDTuple::get(context, operands));
        }
    }
    auto resolveMetadataTuple = [&](uint32_t id) -> llvm::MDNode* {
        if (id >= metadata.size()) throw std::runtime_error("unknown metadata node");
        auto* node = llvm::dyn_cast_or_null<llvm::MDNode>(metadata[id]);
        if (!node) throw std::runtime_error("metadata attachment requires a tuple");
        return node;
    };
    auto validMetadataName = [](const std::string& name) {
        return !name.empty() && name.find_first_not_of(" \t\r\n") != std::string::npos && name.find(char(0)) == std::string::npos;
    };
    auto attachMetadata = [&](llvm::GlobalObject* object, const auto& attachments, bool reserveRelatedType) {
        for (const auto& attachment : attachments) {
            if (!validMetadataName(attachment.first) || (reserveRelatedType && attachment.first == "RelatedType")) {
                throw std::runtime_error("invalid metadata attachment name");
            }
            object->addMetadata(attachment.first, *resolveMetadataTuple(attachment.second));
        }
    };
    for (size_t i = 0; i < plan.globals.size(); ++i) attachMetadata(globals[i], plan.globals[i].metadata, true);
    for (size_t i = 0; i < plan.functions.size(); ++i) attachMetadata(functions[i], plan.functions[i].metadata, false);
    std::unordered_set<std::string> namedMetadataNames;
    for (const auto& named : plan.namedMetadata) {
        if (!validMetadataName(named.name) || !namedMetadataNames.insert(named.name).second) {
            throw std::runtime_error("invalid or duplicate named metadata");
        }
        auto* node = module->getOrInsertNamedMetadata(named.name);
        for (const auto id : named.nodes) node->addOperand(resolveMetadataTuple(id));
    }
    for (size_t i = 0; i < plan.globals.size(); ++i) {
        auto index = plan.globals[i].initializerConstantIndex;
        if (index >= 0) {
            if (constants[index]->getType() != globals[i]->getValueType()) throw std::runtime_error("global initializer type mismatch");
            globals[i]->setInitializer(constants[index]);
        }
    }

    llvm::GlobalVariable* retainedExtensionDefs = nullptr;
    for (size_t i = 0; i < plan.globals.size(); ++i) {
        if (std::any_of(plan.globals[i].attributes.begin(), plan.globals[i].attributes.end(),
                [](const auto& attribute) { return attribute.first == "InnerTypeExtensions"; })) {
            if (retainedExtensionDefs) throw std::runtime_error("duplicate InnerTypeExtensions global");
            retainedExtensionDefs = globals[i];
        }
    }
    if (retainedExtensionDefs && module->getNamedValue("llvm.used")) {
        throw std::runtime_error("reserved extension table retention symbol llvm.used");
    }
    if (!relatedLayouts.empty()) {
        if (module->getNamedValue("cangjie.related_types") || module->getNamedValue("llvm.used")) {
            throw std::runtime_error("reserved RelatedType retention symbol");
        }
        // A type name in MDString alone is insufficient for bitcode to retain
        // an identified struct. Keep a private, never-called type carrier.
        std::vector<llvm::Type*> parameters(relatedLayouts.begin(), relatedLayouts.end());
        auto* signature = llvm::FunctionType::get(llvm::Type::getVoidTy(context), parameters, false);
        auto* keeper = llvm::Function::Create(signature, llvm::GlobalValue::PrivateLinkage, "cangjie.related_types", module.get());
        keeper->addFnAttr(llvm::Attribute::NoInline);
        keeper->addFnAttr(llvm::Attribute::OptimizeNone);
        llvm::IRBuilder<> builder(llvm::BasicBlock::Create(context, "entry", keeper));
        builder.CreateUnreachable();
        llvm::appendToUsed(*module, {keeper});
    }
    if (retainedExtensionDefs) llvm::appendToUsed(*module, {retainedExtensionDefs});

    for (size_t functionIndex = 0; functionIndex < plan.functions.size(); ++functionIndex) {
        const auto& functionRecord = plan.functions[functionIndex];
        auto* function = functions[functionIndex];
        auto* returnType = function->getReturnType();
        if (functionRecord.blocks.empty()) continue;

        std::unordered_map<uint32_t, llvm::Value*> values;
        auto argument = function->arg_begin();
        for (const auto& parameter : functionRecord.parameters) {
            argument->setName(parameter.name);
            if (!values.emplace(parameter.value, &*argument).second) throw std::runtime_error("duplicate LLVM plan value ID");
            ++argument;
        }

        std::unordered_map<uint32_t, llvm::BasicBlock*> blocks;
        for (const auto& blockRecord : functionRecord.blocks) {
            auto* block = llvm::BasicBlock::Create(context, blockRecord.name, function);
            if (!blocks.emplace(blockRecord.id, block).second) throw std::runtime_error("duplicate LLVM plan block ID");
        }

        const auto resolveBlock = [&](const PlanOperandRecord& operand) {
            if (operand.kind != 2) throw std::runtime_error("expected block operand");
            auto found = blocks.find(static_cast<uint32_t>(operand.value));
            if (found == blocks.end() || found->second == &function->getEntryBlock()) {
                throw std::runtime_error("invalid branch target");
            }
            return found->second;
        };
        std::vector<std::pair<llvm::PHINode*, const PlanInstructionRecord*>> pendingPhis;
        // Keep the structured plan's explicit SSA operations intact. The default
        // ConstantFolder silently erases CHIR instructions whose operands happen
        // to be constants, making diagnostics and plan-to-IR correspondence lossy.
        llvm::IRBuilder<llvm::NoFolder> builder(context);
        for (const auto& blockRecord : functionRecord.blocks) {
            builder.SetInsertPoint(blocks.at(blockRecord.id));
            bool seenNonPhi = false;
            for (const auto& instruction : blockRecord.instructions) {
                if (instruction.opcode != 24) seenNonPhi = true;
                if (builder.GetInsertBlock()->getTerminator()) throw std::runtime_error("instruction after terminator");
                llvm::Value* result = nullptr;
                switch (instruction.opcode) {
                    case 0: {
                        auto* type = llvm::dyn_cast<llvm::IntegerType>(resolveType(static_cast<uint32_t>(instruction.resultType), types));
                        if (type == nullptr || instruction.operands.size() != 1 || instruction.operands[0].kind != 1) {
                            throw std::runtime_error("invalid integer constant instruction");
                        }
                        result = llvm::ConstantInt::get(type, instruction.operands[0].value, true);
                        break;
                    }
                    case 1:
                    case 2:
                    case 3:
                    case 6:
                    case 7:
                    case 8:
                    case 9:
                    case 10:
                    case 11:
                    case 12:
                    case 13:
                    case 14:
                    case 15:
                    case 16:
                    case 17:
                    case 18:
                    case 19:
                    case 20:
                    case 21:
                    case 25:
                    case 26:
                    case 27:
                    case 28: {
                        if (instruction.operands.size() != 2 || instruction.operands[0].kind != 0 || instruction.operands[1].kind != 0) {
                            throw std::runtime_error("invalid binary instruction operands");
                        }
                        auto* left = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* right = resolveValue(static_cast<uint32_t>(instruction.operands[1].value), values);
                        auto* resultType = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        const bool comparison = instruction.opcode >= 12 && instruction.opcode <= 21;
                        const bool pointerEquality = (instruction.opcode == 12 || instruction.opcode == 13) &&
                            left->getType()->isPointerTy();
                        if ((!left->getType()->isIntegerTy() && !pointerEquality) || left->getType() != right->getType() ||
                            (comparison ? !resultType->isIntegerTy(1) : resultType != left->getType())) {
                            throw std::runtime_error("binary instruction type mismatch");
                        }
                        const auto name = "v" + std::to_string(instruction.result);
                        switch (instruction.opcode) {
                            case 1: result = builder.CreateAdd(left, right, name); break;
                            case 2: result = builder.CreateSub(left, right, name); break;
                            case 3: result = builder.CreateMul(left, right, name); break;
                            case 6: result = builder.CreateAnd(left, right, name); break;
                            case 7: result = builder.CreateOr(left, right, name); break;
                            case 8: result = builder.CreateXor(left, right, name); break;
                            case 9: result = builder.CreateShl(left, right, name); break;
                            case 10: result = builder.CreateAShr(left, right, name); break;
                            case 11: result = builder.CreateLShr(left, right, name); break;
                            case 12: result = builder.CreateICmpEQ(left, right, name); break;
                            case 13: result = builder.CreateICmpNE(left, right, name); break;
                            case 14: result = builder.CreateICmpSLT(left, right, name); break;
                            case 15: result = builder.CreateICmpSLE(left, right, name); break;
                            case 16: result = builder.CreateICmpSGT(left, right, name); break;
                            case 17: result = builder.CreateICmpSGE(left, right, name); break;
                            case 18: result = builder.CreateICmpULT(left, right, name); break;
                            case 19: result = builder.CreateICmpULE(left, right, name); break;
                            case 20: result = builder.CreateICmpUGT(left, right, name); break;
                            case 21: result = builder.CreateICmpUGE(left, right, name); break;
                            case 25: result = builder.CreateSDiv(left, right, name); break;
                            case 26: result = builder.CreateUDiv(left, right, name); break;
                            case 27: {
                                // Preserve the existing Cangjie lowering contract: MIN % -1 is zero.
                                // LLVM srem on that pair is undefined; replacing -1 with 1 is equivalent for every lhs.
                                auto* type = llvm::cast<llvm::IntegerType>(left->getType());
                                auto* minusOne = llvm::ConstantInt::getSigned(type, -1);
                                auto* one = llvm::ConstantInt::get(type, 1);
                                auto* isMinusOne = builder.CreateICmpEQ(right, minusOne);
                                auto* divisor = builder.CreateSelect(isMinusOne, one, right);
                                result = builder.CreateSRem(left, divisor, name);
                                break;
                            }
                            case 28: result = builder.CreateURem(left, right, name); break;
                        }
                        break;
                    }
                    case 4: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0 ||
                            instruction.result != -1 || instruction.resultType != -1) throw std::runtime_error("invalid return instruction");
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        if (value->getType() != returnType || returnType->isVoidTy()) throw std::runtime_error("invalid return type");
                        builder.CreateRet(value);
                        break;
                    }
                    case 5:
                        if (!instruction.operands.empty() || !returnType->isVoidTy() ||
                            instruction.result != -1 || instruction.resultType != -1) throw std::runtime_error("invalid void return");
                        builder.CreateRetVoid();
                        break;
                    case 22:
                        if (instruction.operands.size() != 1 || instruction.result != -1 || instruction.resultType != -1) {
                            throw std::runtime_error("invalid branch");
                        }
                        builder.CreateBr(resolveBlock(instruction.operands[0]));
                        break;
                    case 23: {
                        if (instruction.operands.size() != 3 || instruction.operands[0].kind != 0 ||
                            instruction.result != -1 || instruction.resultType != -1) throw std::runtime_error("invalid conditional branch");
                        auto* condition = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        if (!condition->getType()->isIntegerTy(1)) throw std::runtime_error("branch requires i1 condition");
                        builder.CreateCondBr(condition, resolveBlock(instruction.operands[1]), resolveBlock(instruction.operands[2]));
                        break;
                    }
                    case 24: {
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (seenNonPhi || !type->isFirstClassType() || !type->isSized() || instruction.operands.empty() || instruction.operands.size() % 2 != 0) {
                            throw std::runtime_error("invalid PHI instruction");
                        }
                        auto* phi = builder.CreatePHI(type, instruction.operands.size() / 2, "v" + std::to_string(instruction.result));
                        pendingPhis.emplace_back(phi, &instruction);
                        result = phi;
                        break;
                    }
                    case 29:
                    case 30:
                    case 31: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0) throw std::runtime_error("invalid cast operand");
                        auto* source = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* sourceType = llvm::dyn_cast<llvm::IntegerType>(source->getType());
                        auto* targetType = llvm::dyn_cast<llvm::IntegerType>(resolveType(static_cast<uint32_t>(instruction.resultType), types));
                        if (!sourceType || !targetType) throw std::runtime_error("integer cast requires integer types");
                        auto from = sourceType->getBitWidth();
                        auto to = targetType->getBitWidth();
                        if ((instruction.opcode == 29 && from <= to) ||
                            ((instruction.opcode == 30 || instruction.opcode == 31) && from >= to)) throw std::runtime_error("invalid integer cast widths");
                        const auto name = "v" + std::to_string(instruction.result);
                        if (instruction.opcode == 29) result = builder.CreateTrunc(source, targetType, name);
                        if (instruction.opcode == 30) result = builder.CreateZExt(source, targetType, name);
                        if (instruction.opcode == 31) result = builder.CreateSExt(source, targetType, name);
                        break;
                    }
                    case 33: {
                        if (instruction.operands.size() != 3 || instruction.operands[0].kind != 0 ||
                            instruction.operands[1].kind != 0 || instruction.operands[2].kind != 0) throw std::runtime_error("invalid select operands");
                        auto* condition = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* left = resolveValue(static_cast<uint32_t>(instruction.operands[1].value), values);
                        auto* right = resolveValue(static_cast<uint32_t>(instruction.operands[2].value), values);
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (!condition->getType()->isIntegerTy(1) || !type->isFirstClassType() || !type->isSized() || left->getType() != type || right->getType() != type) {
                            throw std::runtime_error("invalid select types");
                        }
                        result = builder.CreateSelect(condition, left, right, "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 34:
                    case 35:
                    case 36:
                    case 37: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0) throw std::runtime_error("invalid unary operand");
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if ((!type->isIntegerTy() && !(instruction.opcode == 37 && (type->isFloatingPointTy() || type->isPointerTy()))) || value->getType() != type ||
                            (instruction.opcode == 36 && !type->isIntegerTy(1))) throw std::runtime_error("invalid unary type");
                        const auto name = "v" + std::to_string(instruction.result);
                        if (instruction.opcode == 34) result = builder.CreateNeg(value, name);
                        if (instruction.opcode == 35 || instruction.opcode == 36) result = builder.CreateNot(value, name);
                        if (instruction.opcode == 37) {
                            // Preserve the existing text backend's floating identity (fadd +0).
                            result = type->isFloatingPointTy() ? builder.CreateFAdd(value, llvm::ConstantFP::get(type, 0.0), name) : value;
                        }
                        break;
                    }
                    case 38: {
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if ((!type->isFloatTy() && !type->isDoubleTy()) || instruction.operands.size() != 1 ||
                            instruction.operands[0].kind != 1) throw std::runtime_error("invalid floating constant");
                        result = scalarConstant(type, instruction.operands[0].value);
                        break;
                    }
                    case 39: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0) throw std::runtime_error("invalid fneg operand");
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (!type->isFloatingPointTy() || value->getType() != type) throw std::runtime_error("invalid fneg type");
                        result = builder.CreateFNeg(value, "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 40: case 41: case 42: case 43: case 44:
                    case 45: case 46: case 47: case 48: case 49: case 50: {
                        if (instruction.operands.size() != 2 || instruction.operands[0].kind != 0 ||
                            instruction.operands[1].kind != 0) throw std::runtime_error("invalid floating operands");
                        auto* lhs = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* rhs = resolveValue(static_cast<uint32_t>(instruction.operands[1].value), values);
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (!lhs->getType()->isFloatingPointTy() || lhs->getType() != rhs->getType() ||
                            (instruction.opcode >= 45 ? !type->isIntegerTy(1) : lhs->getType() != type)) {
                            throw std::runtime_error("invalid floating operation types");
                        }
                        const auto name = "v" + std::to_string(instruction.result);
                        switch (instruction.opcode) {
                            case 40: result = builder.CreateFAdd(lhs, rhs, name); break;
                            case 41: result = builder.CreateFSub(lhs, rhs, name); break;
                            case 42: result = builder.CreateFMul(lhs, rhs, name); break;
                            case 43: result = builder.CreateFDiv(lhs, rhs, name); break;
                            case 44: result = builder.CreateFRem(lhs, rhs, name); break;
                            case 45: result = builder.CreateFCmpOEQ(lhs, rhs, name); break;
                            case 46: result = builder.CreateFCmpUNE(lhs, rhs, name); break;
                            case 47: result = builder.CreateFCmpOLT(lhs, rhs, name); break;
                            case 48: result = builder.CreateFCmpOLE(lhs, rhs, name); break;
                            case 49: result = builder.CreateFCmpOGT(lhs, rhs, name); break;
                            case 50: result = builder.CreateFCmpOGE(lhs, rhs, name); break;
                        }
                        break;
                    }
                    case 32:
                    case 51: case 52: case 53: case 54: case 55: case 56:
                    case 58: case 59: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0) throw std::runtime_error("invalid cast operand");
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* source = value->getType();
                        auto* target = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        llvm::Instruction::CastOps cast;
                        switch (instruction.opcode) {
                            case 32: cast = llvm::Instruction::BitCast; break;
                            case 51: cast = llvm::Instruction::FPTrunc; break;
                            case 52: cast = llvm::Instruction::FPExt; break;
                            case 53: cast = llvm::Instruction::SIToFP; break;
                            case 54: cast = llvm::Instruction::UIToFP; break;
                            case 55: cast = llvm::Instruction::FPToSI; break;
                            case 56: cast = llvm::Instruction::FPToUI; break;
                            case 58: cast = llvm::Instruction::PtrToInt; break;
                            case 59: cast = llvm::Instruction::IntToPtr; break;
                            default: throw std::runtime_error("unknown cast");
                        }
                        if ((!source->isIntegerTy() && !source->isFloatingPointTy() && !source->isPointerTy()) ||
                            (!target->isIntegerTy() && !target->isFloatingPointTy() && !target->isPointerTy()) ||
                            !llvm::CastInst::castIsValid(cast, source, target)) {
                            throw std::runtime_error("invalid scalar cast types");
                        }
                        result = builder.CreateCast(cast, value, target, "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 57: {
                        auto* type = llvm::dyn_cast<llvm::PointerType>(resolveType(static_cast<uint32_t>(instruction.resultType), types));
                        if (!type || !instruction.operands.empty()) throw std::runtime_error("invalid null pointer");
                        result = llvm::ConstantPointerNull::get(type);
                        break;
                    }
                    case 75: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0) {
                            throw std::runtime_error("invalid addrspacecast operand");
                        }
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* source = llvm::dyn_cast<llvm::PointerType>(value->getType());
                        auto* target = llvm::dyn_cast<llvm::PointerType>(
                            resolveType(static_cast<uint32_t>(instruction.resultType), types));
                        if (source == nullptr || target == nullptr || source->getAddressSpace() == target->getAddressSpace()) {
                            throw std::runtime_error("invalid addrspacecast types");
                        }
                        result = builder.CreateAddrSpaceCast(value, target, "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 60: case 61: case 62: case 63: case 64: {
                        const auto& operands = instruction.operands;
                        const auto count = instruction.opcode == 61 ? 2U : 3U;
                        if ((instruction.opcode >= 63 ? operands.size() < 3 : operands.size() != count)) throw std::runtime_error("invalid memory operand count");
                        auto valueAt = [&](size_t i) {
                            if (operands[i].kind != 0) throw std::runtime_error("expected memory SSA operand");
                            return resolveValue(static_cast<uint32_t>(operands[i].value), values);
                        };
                        auto elementAt = [&](size_t i) {
                            if (operands[i].kind != 3) throw std::runtime_error("expected memory element type");
                            auto* type = resolveType(static_cast<uint32_t>(operands[i].value), types);
                            if (!type->isSized()) throw std::runtime_error("unsized memory element type");
                            return type;
                        };
                        auto alignmentAt = [&](size_t i) {
                            if (operands[i].kind != 1) throw std::runtime_error("expected alignment");
                            const auto alignment = operands[i].value;
                            if (alignment > (1ULL << 32) || (alignment && (alignment & (alignment - 1)))) {
                                throw std::runtime_error("invalid memory alignment");
                            }
                            return llvm::MaybeAlign(alignment);
                        };
                        auto* type = instruction.opcode == 62 ? nullptr : resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        const auto name = "v" + std::to_string(instruction.result);
                        if (instruction.opcode == 60) {
                            auto* element = elementAt(0);
                            auto* countValue = valueAt(1);
                            auto alignment = alignmentAt(2);
                            if (!type->isPointerTy() || type->getPointerAddressSpace() != 0 ||
                                !countValue->getType()->isIntegerTy()) throw std::runtime_error("invalid alloca types");
                            auto* allocation = builder.CreateAlloca(element, 0, countValue, name);
                            if (alignment) allocation->setAlignment(*alignment);
                            result = allocation;
                        } else if (instruction.opcode == 61) {
                            auto* pointer = valueAt(0);
                            auto alignment = alignmentAt(1);
                            if (!pointer->getType()->isPointerTy() || !type->isSized()) throw std::runtime_error("invalid load types");
                            result = builder.CreateAlignedLoad(type, pointer, alignment, name);
                        } else if (instruction.opcode == 62) {
                            auto* pointer = valueAt(0);
                            auto* value = valueAt(1);
                            auto alignment = alignmentAt(2);
                            if (instruction.result != -1 || instruction.resultType != -1 || !pointer->getType()->isPointerTy() ||
                                !value->getType()->isSized()) throw std::runtime_error("invalid store types");
                            builder.CreateAlignedStore(value, pointer, alignment);
                        } else {
                            auto* element = elementAt(0);
                            auto* pointer = valueAt(1);
                            auto* index = valueAt(2);
                            if (!type->isPointerTy() || !pointer->getType()->isPointerTy() ||
                                !index->getType()->isIntegerTy() ||
                                type->getPointerAddressSpace() != pointer->getType()->getPointerAddressSpace()) {
                                throw std::runtime_error("invalid GEP types or address space");
                            }
                            std::vector<llvm::Value*> indices{index};
                            auto* current = element;
                            for (size_t i = 3; i < operands.size(); ++i) {
                                if (auto* structure = llvm::dyn_cast<llvm::StructType>(current)) {
                                    if (operands[i].kind != 1 || operands[i].value >= structure->getNumElements()) {
                                        throw std::runtime_error("invalid GEP struct index");
                                    }
                                    auto field = static_cast<unsigned>(operands[i].value);
                                    indices.push_back(builder.getInt32(field));
                                    current = structure->getElementType(field);
                                } else if (auto* array = llvm::dyn_cast<llvm::ArrayType>(current)) {
                                    auto* item = valueAt(i);
                                    if (!item->getType()->isIntegerTy()) throw std::runtime_error("invalid GEP array index");
                                    indices.push_back(item);
                                    current = array->getElementType();
                                } else {
                                    throw std::runtime_error("GEP index traverses nonaggregate");
                                }
                            }
                            result = instruction.opcode == 64 ? builder.CreateInBoundsGEP(element, pointer, indices, name)
                                : builder.CreateGEP(element, pointer, indices, name);
                        }
                        if (result && result->getType() != type) throw std::runtime_error("memory result type mismatch");
                        break;
                    }
                    case 65: {
                        const auto& operands = instruction.operands;
                        if (operands.empty() || operands[0].kind != 4 || operands[0].value >= functions.size()) {
                            throw std::runtime_error("invalid direct call target");
                        }
                        auto* callee = functions[operands[0].value];
                        auto* signature = callee->getFunctionType();
                        if (operands.size() != signature->getNumParams() + 1) throw std::runtime_error("call argument count mismatch");
                        std::vector<llvm::Value*> args;
                        for (size_t i = 1; i < operands.size(); ++i) {
                            if (operands[i].kind != 0) throw std::runtime_error("invalid call operand");
                            auto* argument = resolveValue(static_cast<uint32_t>(operands[i].value), values);
                            if (argument->getType() != signature->getParamType(i - 1)) throw std::runtime_error("call argument type mismatch");
                            args.push_back(argument);
                        }
                        llvm::CallInst* call;
                        if (signature->getReturnType()->isVoidTy()) {
                            if (instruction.result != -1 || instruction.resultType != -1) throw std::runtime_error("invalid void call result");
                            call = builder.CreateCall(callee, args);
                        } else {
                            if (instruction.result < 0 || resolveType(static_cast<uint32_t>(instruction.resultType), types) != signature->getReturnType()) {
                                throw std::runtime_error("invalid call result type");
                            }
                            call = builder.CreateCall(callee, args, "v" + std::to_string(instruction.result));
                            result = call;
                        }
                        // 调用约定必须与函数原型一致，否则 LLVM 执行时会使用错误的 ABI。
                        call->setCallingConv(callee->getCallingConv());
                        if (instruction.tailCall) call->setTailCallKind(llvm::CallInst::TCK_Tail);
                        std::unordered_set<uint32_t> seenArguments;
                        for (auto index : instruction.noUndefArguments) {
                            if (index >= args.size() || !seenArguments.insert(index).second)
                                throw std::runtime_error("invalid noundef argument");
                            call->addParamAttr(index, llvm::Attribute::NoUndef);
                        }
                        break;
                    }
                    case 66: {
                        const auto& operands = instruction.operands;
                        if (operands.size() != 1 || operands[0].kind != 4 || operands[0].value >= functions.size()) {
                            throw std::runtime_error("invalid function address");
                        }
                        result = functions[operands[0].value];
                        if (resolveType(static_cast<uint32_t>(instruction.resultType), types) != result->getType()) {
                            throw std::runtime_error("invalid function address type");
                        }
                        break;
                    }
                    case 67: {
                        const auto& operands = instruction.operands;
                        if (operands.size() < 2 || operands.size() % 2 != 0 || operands[0].kind != 0 || operands[1].kind != 3) {
                            throw std::runtime_error("invalid indirect call signature");
                        }
                        auto* callee = resolveValue(static_cast<uint32_t>(operands[0].value), values);
                        if (!callee->getType()->isPointerTy() || callee->getType()->getPointerAddressSpace() != 0) throw std::runtime_error("indirect call requires native function pointer");
                        auto* returnType = resolveType(static_cast<uint32_t>(operands[1].value), types);
                        if (!llvm::FunctionType::isValidReturnType(returnType)) throw std::runtime_error("invalid indirect call return type");
                        std::vector<llvm::Type*> parameterTypes;
                        std::vector<llvm::Value*> args;
                        for (size_t i = 2; i < operands.size(); i += 2) {
                            if (operands[i].kind != 3 || operands[i+1].kind != 0) throw std::runtime_error("invalid indirect call operand");
                            auto* type = resolveType(static_cast<uint32_t>(operands[i].value), types);
                            auto* argument = resolveValue(static_cast<uint32_t>(operands[i+1].value), values);
                            if (!llvm::FunctionType::isValidArgumentType(type) || argument->getType() != type) {
                                throw std::runtime_error("invalid indirect call parameter type");
                            }
                            parameterTypes.push_back(type);
                            args.push_back(argument);
                        }
                        auto* signature = llvm::FunctionType::get(returnType, parameterTypes, false);
                        if (auto* target = llvm::dyn_cast<llvm::Function>(callee)) {
                            if (target->getFunctionType() != signature) throw std::runtime_error("indirect call signature mismatch");
                        }
                        if (returnType->isVoidTy()) {
                            if (instruction.result != -1 || instruction.resultType != -1) throw std::runtime_error("invalid void indirect call result");
                            builder.CreateCall(signature, callee, args);
                        } else {
                            if (instruction.result < 0 || resolveType(static_cast<uint32_t>(instruction.resultType), types) != returnType) {
                                throw std::runtime_error("invalid indirect call result type");
                            }
                            result = builder.CreateCall(signature, callee, args, "v" + std::to_string(instruction.result));
                        }
                        break;
                    }
                    case 68: {
                        const auto& operands = instruction.operands;
                        if (operands.size() != 1 || operands[0].kind != 5 || operands[0].value >= globals.size()) {
                            throw std::runtime_error("invalid global address");
                        }
                        result = globals[operands[0].value];
                        if (resolveType(static_cast<uint32_t>(instruction.resultType), types) != result->getType()) {
                            throw std::runtime_error("invalid global address type");
                        }
                        break;
                    }
                    case 69: {
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (!instruction.operands.empty() || !type->isAggregateType() || !type->isSized()) {
                            throw std::runtime_error("invalid aggregate zero");
                        }
                        result = llvm::ConstantAggregateZero::get(type);
                        break;
                    }
                    case 70: case 71: {
                        const auto& operands = instruction.operands;
                        const bool insert = instruction.opcode == 71;
                        const size_t start = insert ? 2 : 1;
                        if (operands.size() <= start || operands[0].kind != 0 || (insert && operands[1].kind != 0)) {
                            throw std::runtime_error("invalid aggregate operands");
                        }
                        auto* aggregate = resolveValue(static_cast<uint32_t>(operands[0].value), values);
                        auto* current = aggregate->getType();
                        std::vector<unsigned> indices;
                        for (size_t i = start; i < operands.size(); ++i) {
                            if (operands[i].kind != 1 || operands[i].value > INT32_MAX) throw std::runtime_error("invalid aggregate index");
                            auto index = static_cast<unsigned>(operands[i].value);
                            if (auto* structure = llvm::dyn_cast<llvm::StructType>(current)) {
                                if (index >= structure->getNumElements()) throw std::runtime_error("struct index out of bounds");
                                current = structure->getElementType(index);
                            } else if (auto* array = llvm::dyn_cast<llvm::ArrayType>(current)) {
                                if (index >= array->getNumElements()) throw std::runtime_error("array index out of bounds");
                                current = array->getElementType();
                            } else {
                                throw std::runtime_error("aggregate index traverses scalar");
                            }
                            indices.push_back(index);
                        }
                        auto* type = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        const auto name = "v" + std::to_string(instruction.result);
                        if (insert) {
                            auto* value = resolveValue(static_cast<uint32_t>(operands[1].value), values);
                            if (value->getType() != current || type != aggregate->getType()) throw std::runtime_error("insertvalue type mismatch");
                            result = builder.CreateInsertValue(aggregate, value, indices, name);
                        } else {
                            if (type != current) throw std::runtime_error("extractvalue type mismatch");
                            result = builder.CreateExtractValue(aggregate, indices, name);
                        }
                        break;
                    }
                    case 72: {
                        const auto& operands = instruction.operands;
                        if (operands.size() != 1 || operands[0].kind != 6 || operands[0].value >= constants.size()) {
                            throw std::runtime_error("invalid constant reference");
                        }
                        result = constants[operands[0].value];
                        if (result->getType() != resolveType(static_cast<uint32_t>(instruction.resultType), types)) {
                            throw std::runtime_error("constant result type mismatch");
                        }
                        break;
                    }
                    case 73: case 74: {
                        if (instruction.operands.size() != 1 || instruction.operands[0].kind != 0)
                            throw std::runtime_error("invalid saturating cast operand");
                        auto* value = resolveValue(static_cast<uint32_t>(instruction.operands[0].value), values);
                        auto* target = resolveType(static_cast<uint32_t>(instruction.resultType), types);
                        if (!value->getType()->isFloatingPointTy() || !target->isIntegerTy())
                            throw std::runtime_error("invalid saturating cast types");
                        const auto intrinsic = instruction.opcode == 73 ? llvm::Intrinsic::fptosi_sat : llvm::Intrinsic::fptoui_sat;
                        auto* callee = llvm::Intrinsic::getDeclaration(module.get(), intrinsic, {target, value->getType()});
                        result = builder.CreateCall(callee, {value}, "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 76: case 77: {
                        const auto& operands = instruction.operands;
                        if (operands.size() != 2 || operands[0].kind || operands[1].kind ||
                            !resolveType(instruction.resultType, types)->isIntegerTy(64))
                            throw std::runtime_error("invalid byte vector operands");
                        auto* first = resolveValue(operands[0].value, values);
                        auto* second = resolveValue(operands[1].value, values);
                        const bool compare = instruction.opcode == 76;
                        if (!first->getType()->isPointerTy() || first->getType()->getPointerAddressSpace() != 0 ||
                            (compare ? second->getType() != first->getType() : !second->getType()->isIntegerTy(8)))
                            throw std::runtime_error("invalid byte vector types");
                        auto* vector = llvm::FixedVectorType::get(builder.getInt8Ty(), 32);
                        auto* left = builder.CreateAlignedLoad(vector, first, llvm::Align(1));
                        auto* right = compare ? static_cast<llvm::Value*>(builder.CreateAlignedLoad(vector, second, llvm::Align(1)))
                                              : builder.CreateVectorSplat(32, second);
                        auto* lanes = compare ? builder.CreateICmpNE(left, right) : builder.CreateICmpEQ(left, right);
                        auto* mask = builder.CreateBitCast(lanes, builder.getInt32Ty());
                        // 大端目标的首字节位于掩码高位。零掩码也有定义，计数结果为 32。
                        auto intrinsic = module->getDataLayout().isBigEndian() ? llvm::Intrinsic::ctlz : llvm::Intrinsic::cttz;
                        auto* count = llvm::Intrinsic::getDeclaration(module.get(), intrinsic, {builder.getInt32Ty()});
                        auto* index = builder.CreateCall(count, {mask, builder.getFalse()});
                        result = builder.CreateZExt(index, builder.getInt64Ty(), "v" + std::to_string(instruction.result));
                        break;
                    }
                    case 78:
                        if (!instruction.operands.empty() || instruction.result != -1 || instruction.resultType != -1)
                            throw std::runtime_error("invalid unreachable terminator");
                        builder.CreateUnreachable();
                        continue;
                    default: throw std::runtime_error("unknown LLVM plan opcode");
                }
                if (instruction.opcode != 4 && instruction.opcode != 5 && instruction.opcode != 22 && instruction.opcode != 23 && instruction.opcode != 62 && !((instruction.opcode == 65 || instruction.opcode == 67) && instruction.result == -1)) {
                    if (instruction.result < 0 || result == nullptr || !values.emplace(static_cast<uint32_t>(instruction.result), result).second) {
                        throw std::runtime_error("invalid or duplicate LLVM plan result ID");
                    }
                }
            }
            if (!builder.GetInsertBlock()->getTerminator()) throw std::runtime_error("block is missing a terminator");
        }
        for (const auto& pending : pendingPhis) {
            auto* phi = pending.first;
            const auto& operands = pending.second->operands;
            for (size_t index = 0; index < operands.size(); index += 2) {
                const auto& incoming = operands[index];
                const auto& predecessor = operands[index + 1];
                if (predecessor.kind != 2 || (incoming.kind > 1 && incoming.kind != 6)) throw std::runtime_error("invalid PHI operand");
                auto found = blocks.find(static_cast<uint32_t>(predecessor.value));
                if (found == blocks.end()) throw std::runtime_error("unknown PHI predecessor");
                if (incoming.kind == 6 && incoming.value >= constants.size()) throw std::runtime_error("invalid PHI constant reference");
                llvm::Value* value = incoming.kind == 6 ? constants[incoming.value] : incoming.kind == 0
                    ? resolveValue(static_cast<uint32_t>(incoming.value), values)
                    : scalarConstant(phi->getType(), incoming.value);
                if (value->getType() != phi->getType()) throw std::runtime_error("PHI type mismatch");
                phi->addIncoming(value, found->second);
            }
        }
    }

    // A single dispatcher preserves the plan's ordering even when the
    // linker or JIT enumerates constructors without sorting by priority.
    // Only the package-definition partition registers this dispatcher.
    if (!plan.initializerFunctions.empty()) {
        auto* signature = llvm::FunctionType::get(llvm::Type::getVoidTy(context), false);
        auto* dispatcher = llvm::Function::Create(
            signature, llvm::GlobalValue::InternalLinkage, "cangjie.module.initialize", module.get());
        llvm::IRBuilder<> builder(llvm::BasicBlock::Create(context, "entry", dispatcher));
        for (const auto index : plan.initializerFunctions) {
            auto* initializer = functions[index];
            if (initializer->getFunctionType() != signature) {
                throw std::runtime_error("package initializer must have type void ()");
            }
            builder.CreateCall(initializer);
        }
        builder.CreateRetVoid();
        llvm::appendToGlobalCtors(*module, dispatcher, 65535);
    }

    std::string verification;
    llvm::raw_string_ostream verificationStream(verification);
    if (llvm::verifyModule(*module, &verificationStream)) {
        verificationStream.flush();
        throw std::runtime_error("LLVM module verification failed: " + verification);
    }

    return {std::move(ownedContext), std::move(module)};
}

std::vector<jlong> queryTypeLayouts(const PlanRecord& plan) {
    if (plan.dataLayout.empty() || !plan.functions.empty() || !plan.globals.empty() ||
        !plan.constants.empty() || !plan.initializerFunctions.empty() || !plan.metadata.empty() || !plan.namedMetadata.empty()) {
        throw std::runtime_error("layout query requires an explicit DataLayout and a type-only plan");
    }
    auto parsed = llvm::DataLayout::parse(plan.dataLayout);
    if (!parsed) throw std::runtime_error("invalid LLVM DataLayout: " + llvm::toString(parsed.takeError()));
    const auto& layout = *parsed;
    llvm::LLVMContext context;
#if LLVM_VERSION_MAJOR == 14
    context.enableOpaquePointers();
#endif
    const auto types = buildTypes(plan, context);
    std::vector<jlong> result;
    // Bound aggregate sizes before asking LLVM to calculate layouts. This also
    // prevents overflow in LLVM's fixed-size array and structure calculations.
    std::unordered_map<uint32_t, uint64_t> sizes;
    constexpr uint64_t maxSize = std::numeric_limits<uint32_t>::max();
    for (const auto& record : plan.types) {
        auto* type = resolveType(record.id, types);
        if (type->isVoidTy()) continue;
        if (!type->isSized()) throw std::runtime_error("unsized layout type");
        if (record.kind == 5) {
            const auto element = sizes.at(record.elements.front());
            if (element != 0 && static_cast<uint64_t>(record.arrayLength) > maxSize / element) {
                throw std::runtime_error("array layout exceeds supported size");
            }
        } else if (record.kind == 6) {
            uint64_t upperBound = 0;
            for (const auto id : record.elements) {
                auto* field = resolveType(id, types);
                const auto align = layout.getABITypeAlign(field).value();
                upperBound += sizes.at(id) + align - 1;
                if (upperBound > maxSize) throw std::runtime_error("struct layout exceeds supported size");
            }
        }
        const auto size = layout.getTypeAllocSize(type).getFixedValue();
        const auto align = layout.getABITypeAlign(type).value();
        if (size > maxSize) throw std::runtime_error("type layout exceeds supported size");
        sizes.emplace(record.id, size);
        auto* structure = llvm::dyn_cast<llvm::StructType>(type);
        const auto count = structure ? structure->getNumElements() : 0;
        if (result.size() + 4ULL + count > static_cast<size_t>(std::numeric_limits<jsize>::max())) {
            throw std::runtime_error("layout query result too large");
        }
        result.insert(result.end(), {static_cast<jlong>(record.id), static_cast<jlong>(size),
            static_cast<jlong>(align), static_cast<jlong>(count)});
        if (structure) {
            const auto* fields = layout.getStructLayout(structure);
            for (unsigned index = 0; index < count; ++index) {
                result.push_back(static_cast<jlong>(fields->getElementOffset(index)));
            }
        }
    }
    return result;
}

} // namespace

namespace cangjie::llvm_native {

StructuredModuleOwner materializeStructuredModule(const jbyte* bytes, jsize size, const StructuredModuleSetup& setup) {
    PlanReader reader(bytes, size);
    return buildModule(readPlan(reader), setup);
}

} // namespace cangjie::llvm_native

extern "C" JNIEXPORT jlongArray JNICALL Java_org_cangnova_cangjie_llvm_jni_StructuredLlvmNative_queryTypeLayouts(
    JNIEnv* env, jclass, jbyteArray plan_bytes
) {
    try {
        if (!plan_bytes) throw std::runtime_error("layout query plan must not be null");
        const jsize size = env->GetArrayLength(plan_bytes);
        std::vector<jbyte> bytes(static_cast<size_t>(size));
        env->GetByteArrayRegion(plan_bytes, 0, size, bytes.data());
        if (env->ExceptionCheck()) return nullptr;
        PlanReader reader(bytes.data(), size);
        const auto values = queryTypeLayouts(readPlan(reader));
        auto result = env->NewLongArray(static_cast<jsize>(values.size()));
        if (!result) return nullptr;
        env->SetLongArrayRegion(result, 0, static_cast<jsize>(values.size()), values.data());
        return result;
    } catch (const std::exception& error) {
        throw_llvm_exception(env, error.what());
        return nullptr;
    } catch (...) {
        throw_llvm_exception(env, "unexpected LLVM type layout query error");
        return nullptr;
    }
}

extern "C" JNIEXPORT jobjectArray JNICALL Java_org_cangnova_cangjie_llvm_jni_StructuredLlvmNative_buildModuleFromPlan(
    JNIEnv* env,
    jclass,
    jbyteArray plan_bytes
) {
    try {
        if (plan_bytes == nullptr) throw std::runtime_error("LLVM module plan must not be null");
        const jsize size = env->GetArrayLength(plan_bytes);
        std::vector<jbyte> bytes(static_cast<size_t>(size));
        env->GetByteArrayRegion(plan_bytes, 0, size, bytes.data());
        if (env->ExceptionCheck()) return nullptr;

        auto owner = cangjie::llvm_native::materializeStructuredModule(bytes.data(), size);
        std::string ir;
        llvm::raw_string_ostream irStream(ir);
        owner.module->print(irStream, nullptr);
        irStream.flush();
        llvm::SmallVector<char, 0> bitcode;
        llvm::raw_svector_ostream bitcodeStream(bitcode);
        llvm::WriteBitcodeToFile(*owner.module, bitcodeStream);

        jclass byteArrayClass = env->FindClass("[B");
        if (byteArrayClass == nullptr) return nullptr;
        jobjectArray result = env->NewObjectArray(2, byteArrayClass, nullptr);
        if (result == nullptr) return nullptr;

        jbyteArray irBytes = env->NewByteArray(static_cast<jsize>(ir.size()));
        env->SetByteArrayRegion(irBytes, 0, static_cast<jsize>(ir.size()), reinterpret_cast<const jbyte*>(ir.data()));
        env->SetObjectArrayElement(result, 0, irBytes);

        jbyteArray bitcodeBytes = env->NewByteArray(static_cast<jsize>(bitcode.size()));
        env->SetByteArrayRegion(bitcodeBytes, 0, static_cast<jsize>(bitcode.size()), reinterpret_cast<const jbyte*>(bitcode.data()));
        env->SetObjectArrayElement(result, 1, bitcodeBytes);
        return result;
    } catch (const std::exception& error) {
        throw_llvm_exception(env, error.what());
        return nullptr;
    } catch (...) {
        throw_llvm_exception(env, "unexpected structured LLVM module construction error");
        return nullptr;
    }
}
