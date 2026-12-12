# CHIR 到 LLVM 的结构化原生构建迁移计划

## 目标

将生产编译路径从 `CHIR → LLVM IR 文本 → JNI 解析 → LLVM Module` 迁移为 `CHIR → 结构化 LLVM lowering → 批量 JNI 桥接 → LLVM C++ IRBuilder → LLVM Module`。

最终目标是由 Kotlin 编译器负责仓颉语义到 LLVM 操作的 lowering，由 C++ 桥接层负责把结构化操作物化为 LLVM Module。构建、验证、优化和目标文件生成在同一个原生 LLVM 上下文中完成，生产路径不再依赖先生成并解析 `.ll` 文本。

## 最终架构原则

1. **CHIR 是语义来源**：不把 LLVM 类型、LLVM Value 或 LLVM 基本块句柄泄漏进 CHIR。
2. **结构化边界**：Kotlin 侧产生有类型、有操作码、有显式控制流关系的模块构建计划。
3. **粗粒度 JNI**：按模块或函数批次提交计划，避免每条 LLVM 指令一次 JNI 调用。
4. **原生所有权清晰**：LLVMContext、Module、Builder、TargetMachine 的生命周期明确管理，不公开裸指针。
5. **LLVM C++ API 实现**：原生实现使用 LLVM C++ `IRBuilder`、`Module`、`PassBuilder` 和 `TargetMachine`；JNI 是自有窄 ABI，不向 JVM 暴露 LLVM C++ ABI。
6. **可观测性**：保留 LLVM IR dump、验证诊断和可复现测试；文本仅用于诊断/快照，不作为生产输入。
7. **唯一生产路径**：只允许结构化 lowering；不保留旧文本后端、兼容配置或回退。

## 迁移前基线

迁移前 `CGModule`、`CGFunction` 和表达式 dispatcher 在 Kotlin 中生成 LLVM IR 文本；`JniLlvmBackend` 将文本传给 JNI，原生侧通过 LLVM C API 解析 assembly，再执行验证、Pass、Bitcode/Object 发射。仓库已有 `llvm-interop-api`、`llvm-interop-jni`、句柄包装、Builder API 和部分 JNI builder 方法，但生产 codegen 仍调用 `moduleParseAssemblyInContext`，尚未形成 CHIR 到 LLVM Module 的结构化生产路径。

## 当前状态（结构化入口切换）

- 默认 codegen 直接生成 `LlvmModulePlan` 并调用 JNI 原生构建与发射入口；不再接受 LLVM assembly 输入。
- 已删除旧 Kotlin 文本生成器、运行时文本模板、LLVM assembly parser JNI 绑定与旧后端选择配置。
- `.ll` 仅作为原生模块的打印输出和测试快照，不作为编译输入。全局初始值与聚合常量使用类型化常量；不解析旧 LLVM 常量表达式字符串。
- 尚有 lowering 语义覆盖和测试迁移缺口，必须在结构化路径修复，不得恢复旧实现。

## 分阶段工作项

每完成一个工作项，执行针对性测试和 `git diff --check`，形成独立提交并推送到 PR #18。验证失败必须修复或明确记录阻塞，不得描述为通过。

### W0 — 架构决策与迁移计划
- 固化目标架构、边界原则、阶段划分和验收标准。
- 不改变现有编译行为。

### W1 — 结构化模块构建协议
- 设计版本化模块构建协议，覆盖类型、函数/全局声明、基本块、SSA 值、指令、terminator、属性和源级诊断位置。
- 采用紧凑批量传输格式，明确字符串表、类型表、符号引用、操作码和操作数编码。
- Kotlin 侧提供不可变模型和协议编码器；先做纯 JVM 单元测试，不触碰 LLVM。
- 验收：确定性编码/解码；拒绝未知版本、越界索引、非法控制流引用和类型不一致数据。

### W2 — 原生批量物化入口
- JNI 增加模块级批量入口，接收 W1 协议并构建 LLVM Module。
- 原生侧使用 LLVM C++ `IRBuilder` / `Module`，不通过 `LLVMParseIR*`。
- 建立会话级句柄所有权和异常转换，禁止 C++ 异常越过 JNI。
- 首先支持模块、基础类型、函数声明、基本块、整数常量、整数算术和 return 的最小垂直切片。
- 验收：JNI 集成测试证明 Module 可打印、verify、输出 bitcode，且批量入口不调用 parser。

### W3 — Kotlin codegen 结构化 lowering
- 将 `CGModule`、`CGFunction`、表达式 dispatcher 和 terminator lowering 从字符串输出迁移为结构化构建模型。
- 依次覆盖类型/声明/全局变量、参数与局部值、算术/比较/转换、内存操作、调用、PHI/分支/return/throw/unwind、Runtime ABI 与属性。
- 保持 CHIR 语义 ID 到 LLVM Value/BasicBlock 的显式映射。
- 验收：生产 LLVM 指令不再以字符串拼接表示，全部 codegen 测试通过。

### W4 — 原生优化与目标代码生成一体化
- 在同一个原生 Module 上执行验证、PassBuilder pipeline、TargetMachine object emission。
- 明确 target triple、data layout、CPU/features、relocation/code model 和 LLVM 版本能力。
- 保留 bitcode、object bytes/file 输出及 LLVM IR dump。
- 验收：支持的优化级别和多 target 配置回归通过。

### W5 — 对照验证、性能与移除生产文本解析
- 对比旧文本路径与新结构化路径的 LLVM IR/bitcode 语义和执行结果。
- 增加真实 LLVM 工具链验证、执行回归和分阶段性能基准。
- 旧文本实现已经删除；以原生 IR 输出、历史快照、bitcode 和执行结果验证，不恢复文本生成器。
- 验收：所有支持的 CHIR 操作均有覆盖，无未解释语义差异，性能数据可复现，生产 codegen 不再调用 LLVM assembly parser。

## 关键设计约束

- 不使用 JSON 文本或 LLVM IR 文本作为批量协议；协议必须有显式版本、长度边界和操作码。
- Kotlin/Java 侧不持有可任意转换的原生裸指针；句柄受会话生命周期约束。
- C++ 异常不得跨越 JNI；失败转换为带上下文的 Kotlin 异常/诊断。
- JNI 按模块批量化；超大模块可按函数批次传输，但必须保留模块级符号解析和控制流完整性。
- LLVM IR dump 是诊断输出，不是生产输入协议。
- LLVM C++ ABI 不跨 JNI 暴露；只有自有 JNI 方法签名构成 JVM/native 边界。

## 2026-12-02 执行状态

- W1/W2：已有结构化模型、版本化编码、原生 IRBuilder 物化及 JNI 测试；本次协议升级至 v24，增加全局字符串元数据和指针数组元素常量地址。
- W3：已恢复并完成非泛型具体类的 ExtensionDef 支撑链；覆盖 Object、祖先和当前类的顺序、直接父类/同根包标志、`inheritedType`、带结束空指针的 `NonExternalExtensionDefs`、`llvm.used` 保留及 TypeInfo 的继承区间常量。空包不产生扩展表。
- ABI 依据：官方 `CGExtensionDef::Emit`、`CreateExtensionDefForType`、`CGType::GenExtensionDefPtrOfTypeInfo`、`GenerateExtensionDefs`，并由发布的仓颉 1.2.1 Linux x64 SDK 输出独立核对。`inheritedType` 元数据记录 TypeInfo 符号，包含 `.ti` 后缀。
- JNI 版本契约：`LlvmNative.llvmVersion()` 报告原生库构建所用 LLVM 版本；后端不再从系统属性读取版本。集成测试显式配置 `CANGJIE_LLVM_JNI_EXPECTED_MAJOR_VERSION`，CI 与原生构建均为 14。
- 验证：Linux 原生库完整编译并通过链接检查；Interop API 15 项、JNI 23 项、Codegen 272 项，共 310 项，失败、错误、跳过均为 0。首轮定向测试 99 项通过；随后新增组织根包和空包回归，并完成三个模块的完整测试。
- 工具配置：JNI 构建及 ABI 反汇编使用 LLVM 14（`CANGJIE_LLVM_JNI_TOOLCHAIN_HOME`）；执行回归使用 LLVM 19（`LLVM_DIR`）；SDK ABI 探针通过 `CANGJIE_SDK_ABI_PROBE_HOME` 使用仓颉 1.2.1 自带 LLVM 15。Gradle 使用 `-Pllvm.dir` 指定 JNI 构建工具链。
- 待完成：接口与虚方法表、完整 TypeInfo 定义及注册、托管对象分配和 Class 构造、GC statepoint/屏障、异常与 unwind、生产入口接入、W5 对照与性能、Windows/macOS 原生验证。当前 TypeInfo 仍是外部声明；本阶段不表示迁移总目标完成。

### W4 原生发射与加载修复

- `LlvmStructuredModuleEmitter` 提供有类型的发射接口；发射选项采用独立 CJEM v1 二进制协议，Module Plan 仍为 v24。
- 原生 Module/LLVMContext 所有权由构建层移交发射层，TargetMachine 在 IRBuilder 构建任何指令之前确定 triple 和 DataLayout。验证、PassBuilder pipeline、bitcode 和 object emission 共用该 Module，不调用 assembly/bitcode parser。
- 支持 IR dump、独立字节产物和文件输出；bitcode/object 未请求时明确缺失。产物字节防御性复制，原生会话释放后仍可使用。
- 验证了 O0/O1/O2/O3 的原生对象链接与执行，X86 六种 code model、AArch64 ELF 的 tiny/small/large，以及 AArch64 ELF、X86 Windows COFF 和 macOS Mach-O 的跨目标文件格式。显式 relocation/code model 不允许被 LLVM 静默改变；不支持的模型在进入可能调用 fatal error 的 TargetMachine 构造之前拒绝。
- 栈布局回归先在旧物化顺序上复现失败：AArch64 i128 自动栈对齐错误为 8；调整初始化顺序后为目标 DataLayout 要求的 16。
- LLVM 19 验证发现原加载器扫描主库目录，预加载其他 JNI/LLVM 版本并造成 JVM 原生崩溃。加载器现在冻结配置，只加载选定主库和 `deps.order` 声明的依赖，不扫描目录、不重试依赖顺序，显式来源失败后不切换其他来源。打包资源同样按清单提取全部依赖后加载。
- JNI home 使用 `cangjie.native.home` 或 `CANGJIE_NATIVE_HOME`，与仓颉 SDK 的 `CANGJIE_HOME` 分离。依赖清单使用 UTF-8 相对文件名，重复、自引用、越界和缺失条目在加载前拒绝；打包任务保留清单和版本化共享库。
- Linux 原生库分别用 LLVM 14/19 完整编译并检查链接依赖。最终 LLVM 14 全模块回归：Interop API 19、JNI 47、Codegen 272，共 338 项通过，失败/错误/跳过均为 0。LLVM 19 的 JNI 全模块 47 项及 JNI codegen 发射 4 项，共 51 项通过，失败/错误/跳过均为 0。
- SDK 1.2.1 ABI 探针仍通过 LLVM 14 构建的桥接库验证。Windows/macOS 目前验证的是跨目标文件，不代表这些主机上的 JNI 构建与加载已经完成。生产 CHIR 入口尚未切换，完整 TypeInfo 的 Reflection/类型扩展部分和仓颉专用 pass 仍需补齐。

重新验证命令（环境变量按上述工具链配置）：

```bash
./gradlew :llvm-interop:llvm-interop-api:test :llvm-interop:llvm-interop-jni:test :compiler:codegen:test -Pllvm.dir=/usr/lib/llvm-14 --no-daemon --max-workers=2
```

### W3 结构化 Reflection 元数据协议（v25）

- Module Plan v25 使用有类型的元数据表：UTF-8 字符串、常量引用和元组；支持共享节点、distinct 身份、空元组及 null 操作数。元组只引用先前节点，JVM 与原生层均拒绝非法根节点、循环/前向引用、越界、非法编码和标志。
- GlobalObject 附件允许同名多节点，函数和全局量使用同一附件模型；模块级命名元数据保留顺序与重复引用。原生层通过 MDString、ConstantAsMetadata、MDTuple 和 NamedMDNode 直接物化，不将 Reflection 压成字符串列表。
- 已迁移 ExtensionDef 的 inheritedType 元数据。SDK 1.2.1 Base 样例的实际七项 Reflection 图与协议物化图经展开节点编号后完全一致，包含字段 ordinal、成员属性、构造函数信息和共享空节点。
- LLVM 14 的 Interop API 与 JNI/Codegen 完整模块测试命令通过，SDK ABI/Reflection 探针执行成功。Box 余额耗尽后，本机 WSL LLVM 19.1.7 独立编译、链接并完成验证：Interop API 22、JNI 49、JNI codegen 发射 4，共 75 项通过，失败/错误/跳过均为 0。
- Kotlin mapper 与仓颉语义 authority 已确认后续生产端缺口：CHIR 未完整保存 visibility、modality/独立修饰属性、声明注解、finalizer 身份和完整 receiver；static 方法 receiver 与无函数体声明处理需对齐实际语义。需按 classifier/callable/annotation generator 的职责补齐模型、headers、转换和序列化，再生成真实 Reflection/完整 TypeInfo，不能用缺失信息填默认值。
- 仓颉 authority 读取的参考版本是 ec40e009（v1.3-alpha），不是 1.2.1 发布源码。abstract 的反射 open、终结器合成状态字段、注解工厂及 TypeExt/最终 flags 等发布差异仍需官方 SDK 探针；本阶段只验证 Base 图，不宣称全部声明语义已完成。

## 总体验收标准

1. 生产 CHIR → LLVM 路径通过结构化协议直接构建 LLVM Module。
2. 生产路径不调用 `LLVMParseIRInContext` / `moduleParseAssemblyInContext`。
3. 原生层使用 C++ `IRBuilder` 和 `Module` 完成结构构建。
4. LLVM 优化、验证、bitcode 和 object emission 在真实 LLVM 上工作。
5. 回归覆盖整数/浮点、转换、内存、调用、全局变量、控制流、异常和 Runtime ABI。
6. Windows、Linux、macOS 支持的主机架构有 JNI 构建与加载验证；交叉编译目标单独验证。
7. 每个工作项有独立提交、测试记录和 PR #18 更新。
