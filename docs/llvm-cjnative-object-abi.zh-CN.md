# CJNative 对象 ABI：结构化 LLVM 后端接入边界

## 已核对的上游源码

以下结论来自固定源码版本，而不是对当前安装 SDK 的二进制 ABI 承诺：

- [cangjie_compiler ec944ce](https://github.com/cangjielanguage/cangjie_compiler/tree/ec944ce58171df23a8bd77d7ad10f914ed439756)
- [cangjie_runtime 4d4b0e2](https://github.com/cangjielanguage/cangjie_runtime/tree/4d4b0e2653e55bce48e6be331b85e3c869a4e609)

主要依据：

- 编译器 `src/CodeGen/CJNative/CGTypes/CJNativeClassType.cpp`：类实例 payload 具有独立 LLVM 结构体布局；实例大小与对齐由 LLVM DataLayout 计算。
- 编译器 `src/CodeGen/Base/CGTypes/CGRefType.cpp`、`src/CodeGen/CJNative/CJNativeIRBuilder.cpp`：CJNative 托管引用使用 address space 1；payload 寻址保留所属对象；引用与含引用聚合写入使用专用 GC intrinsic。
- 编译器 `src/CodeGen/Base/AllocateImpl.cpp`：类分配走专用分配 intrinsic，非类值存储走独立的栈分配路径。
- 运行时 `runtime/src/Common/StateWord.h`、`runtime/src/Common/BaseObject.{h,cpp}`、`runtime/src/ObjectModel/MClass.{h,cpp}`：对象起始位置是运行时维护的状态字；payload 与对象头分离；所核对版本状态字为 8 字节，TypeInfo 的 instanceSize 不含对象头，字段偏移及 GC 位图属于独立元数据。
- 运行时 `runtime/src/ObjectModel/MObject.cpp`：分配由托管堆完成，运行时设置对象头。

## 当前实现

LLVM Plan v22 携带独立的指针地址空间。Class 引用使用 addrspace(1)，C 指针、普通栈地址及函数指针保持 addrspace(0)。GEP 不允许改变地址空间；普通 bitcast 不允许跨地址空间；构造计划不能把托管指针伪装成栈分配结果或函数地址。CHIR lowering 暂只支持已有托管引用的 SSA 类型传递，不承诺根扫描或对象分配。含托管引用的全局存储、栈构造、常规内存操作及伪造引用的转换在 GC 支持缺失时拒绝生成。

`ClassFieldLayouts` 提供逻辑字段身份与继承顺序；ordinal 不表示实际字节偏移。

### 固定 Payload 布局计算

`StructuredChirLowering.calculateClassPayloadLayouts()` 将本地类层次的逻辑字段展平为 LLVM 结构体类型，由 `StructuredLlvmNative.queryTypeLayouts()` 通过一次 JNI 批量查询获取目标 DataLayout 对应的 allocation size、ABI alignment 和字段偏移。查询与模块生成共享 LLVM 类型构建代码，不解析文本 IR，不使用 JVM 进程的指针宽度推测目标布局。查询接口要求显式 DataLayout，拒绝无效布局和超过 32 位大小范围的类型。

返回的 `ClassPayloadLayoutSet` 保留所使用的目标布局、结构化类型和每个类的字段身份、大小、对齐、payload 相对偏移以及 addrspace(1) 引用的递归字节偏移。继承字段偏移必须与父类保持一致，静态字段不参与布局。

目前仅对具有明确本地声明的非泛型、无特殊布局属性的固定类、标量、托管引用、普通 C 指针、嵌套 Struct/Tuple 计算候选布局。拒绝未知或导入的按值布局、导入父类、运行时依赖的字段表示和未支持的数组等类型。测试覆盖不同目标指针宽度以及普通指针与托管指针宽度不同的 DataLayout。这些测试布局并不表示所有对应架构均已支持 CJNative SDK。

Payload 计算本身不包含对象头，也不代表运行时可变类的最终字段偏移。下面的独立元数据阶段使用其结果编码 GCTib；真实 TypeInfo 全局量生成、运行时注册和对象分配尚未接入。当前计算接口不改变普通模块生成行为。

### GCTib 与固定类 TypeInfo 候选元数据

`calculateClassTypeInfoCandidates()` 在固定 Payload 布局基础上建立类元数据候选。依据上述固定版本的 runtime `MClass.h` 中 ShortGCTib、StdGCTib、GCTib，`RefField.h` 中 RefFieldValue，以及 `BaseObject.cpp` 中跳过对象头的扫描逻辑：

- 仅实现非 ARM32 的八字节引用槽格式。利用原生 DataLayout 查询结果，要求 address space 0 和 1 的指针 allocation size、ABI alignment 都为 8，不依据 JVM 字长或手工解析 DataLayout。32 位、压缩引用和未满足对齐要求的布局拒绝生成该格式。
- 一个槽对应 payload 中的 8 字节。ShortGCTib 使用 bit 63 作为标签、bit 0 至 62 表示引用槽。对覆盖不超过 63 槽的 payload 使用 inline 编码，包含无引用和空 payload。
- 超过 63 槽使用 StdGCTib 候选，保留 U32 字节计数及紧凑字节数组，每个字节覆盖 8 槽。覆盖完整 payload（包括尾部非引用槽），不因最后一个引用位置较小而选择短格式；这是本实现的保守选择，不声称与上游编译器每次选择的编码完全一致。该结构不携带真实指针或重定位。
- 元数据候选保留类和父类语义身份、payload 类型、U32 instanceSize、U8 alignment、U16 fieldNum、每个字段的 U32 payloadOffset 和原始 CHIR 类型、GC 描述以及 hasReferenceFields。大小、字段数量、引用位置、对齐和继承字段身份均进行校验；字段的 LLVM 指针类型不能替代原始类型身份。
- 参考编译器 `CGCustomType.cpp` 的字段类型与 offset 数组以及 `CGType.cpp` 的 GenTypeInfo。上游 GenTypeInfo 会先留下 GCTib 位置并携带 GC 类型元数据，实际编译管线仍有后续处理。本实现尚未替代该处理或生成完整二进制 TypeInfo。

测试对短/长位图边界、引用扫描语义、空对象、嵌套聚合、跨继承字段与不同目标指针布局进行验证。当前 GCTib 只在候选模型和测试中计算，尚未生成 LLVM 常量、链接符号、GC 注册或运行时对象。TypeInfo 的类型名称、运行时类型标记、最终化、方法表、反射、UUID 与注册协议仍须按具体 SDK/LLVM fork 确定，不能以空壳填充。

### SDK 1.2.1 Linux x64 实测与 TypeInfo 支撑全局量

在实际 SDK 而非模拟运行时上验证：

- 下载源：[cangjie-linux-x64-1.2.1.zip](https://repo.huaweicloud.com/openharmony/compiler/cangjie/1.2.1/cangjie-linux-x64-1.2.1.zip)，SHA-256：`ed3832aedf23819cbd7d7572cbfd65fbcbbd0dda5f9b27366e8ac60c789da6d4`，校验通过。
- cjc 1.2.1 (cjnative)，target triple 为 `x86_64-unknown-linux-gnu`，随附 LLVM 15.0.4；目标 DataLayout 为 `e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-f80:128-n8:16:32:64-S128`。
- 使用 `--save-temps` 保留原始及优化后 bitcode，由 SDK 自带 llvm-dis 检查。实际可执行文件返回 42。
- TypeInfo 为 18 字段结构，最终 ELF 中 Base、Child、Node、Wide 的 TypeInfo 符号大小均为 96 字节。原始 IR 中 Child 的继承字段偏移表为 [0, 8]、payload 为 16 字节。优化后 Node 的引用位图为 0x8000000000000001；Wide（63 个 Int64 加一个可空引用）的 payload 为 512 字节，长位图计数 8，字节为 [0, 0, 0, 0, 0, 0, 0, 128]，实际位图符号为 12 字节。
- 原始 IR 的类分配调用 `llvm.cj.malloc.object`，优化后产生 `llvm.cj.gc.statepoint` 与 `CJ_MCC_NewObject`，传递含对象头的分配大小。不能只移植普通 malloc 或省略 statepoint 处理。
- SDK 会通过 `RelatedType` 等元数据、全局属性、扩展定义表和 packageInfo 等对象完成后续处理。长位图真实定义带有 `CFileGCTib` 属性以及 linkonce_odr/hidden 语义。根类的父类符号可以是 `std.core:Object.ti`，不能因 CHIR 缺少显式父类而直接推断为空。

`buildClassTypeInfoSupportPlan(runtimeNames, fieldTypeSymbols)` 现生成独立的 LLVM 结构化计划，使用显式的 SDK 类型名称和字段 TypeInfo 符号绑定，不根据 LLVM 指针类型猜测名义类型。该阶段包括：

- 精确的 18 字段 TypeInfo 存储类型（96 字节，8 字节对齐），通过原生 LLVM DataLayout 核对所有字段偏移；
- 以 NUL 结束的 UTF-8 类型名称数组、i32 字段偏移数组、指向 TypeInfo 声明的字段类型数组；
- 标准长位图常量结构，原生 LLVM 计算其计数与字节数组的偏移；短位图在计划引用模型中保留已验证的标签字；
- 不同声明遍历顺序产生一致的计划，缺少名称或字段符号绑定时直接拒绝生成。

这些配套全局量可以直接经现有 JNI Builder 构建并验证为 LLVM module，但目前仅为隔离的支撑模块：TypeInfo 本身是 external declaration，配套常量表尚未由完整 TypeInfo 定义引用。因此不能作为可直接加载的 CJNative 模块，不改变正常生产入口。当前严格限定已实测 Linux x64 target triple 和 TypeInfo 布局。实际 SDK LLVM 15 工具没有开发头文件，现有 JNI 原生测试仍使用通用 LLVM 14。

### LLVM Module Plan v23：TypeInfo 属性、RelatedType 与 GC 常量

协议 v23 增加结构化 global 字符串属性、`unnamed_addr`、`linkonce_odr` 链接方式、基于类型 ID 的 RelatedType 关联与短 GCTib 常量。没有兼容 v22 的解码分支。

- 类 TypeInfo 声明附加 `CFileKlass` 属性与 RelatedType 元数据，关联 `ObjLayout.<runtime-name>` 的实际命名 Payload 结构体；该结构体从原候选类型图导入，保留普通/托管指针地址空间，并再次用 DataLayout 核对布局。
- 只用字符串元数据引用类型名称不足以让 LLVM 序列化保留类型。JNI 创建一个 private、noinline、optnone、不可调用的类型载体函数，签名引用这些结构体，函数体仅 unreachable，并通过 llvm.used 保留。该函数不分配对象、不执行 GC、不作为初始化入口。当前仅验证独立模块内的类型关联及 bitcode 保存；跨模块链接后的命名合并与 CJNative GC pass 尚待验证。
- 类型名称、字段偏移、字段类型数组分别携带 SDK 实测的 `CJTypeName`、`CJTIOffsets`、`CJTIFields`，采用 private unnamed_addr constant。
- 长位图按 SDK 1.2.1 的实际 IR 使用 i32 计数和扁平 i8 字段，定义为带 `CFileGCTib` 属性的 linkonce_odr hidden global。短位图由 `TAGGED_NATIVE_POINTER` 常量产生 inttoptr 表达式，不再保留独立的候选标签引用类型。Kotlin 验证标签、原生指针类型及显式 DataLayout，JNI 进一步拒绝非 64 位或非整数指针地址空间；该常量不能表示托管引用。
- v23 测试检查非法属性、关联类型、链接方式、GC 标签和目标指针宽度；JNI 验证实际短位图常量表达式。生成的 TypeInfo 支撑模块经过普通 LLVM 14 与 SDK 自带 LLVM 15 llvm-dis 反汇编，RelatedType、命名布局、属性、llvm.used 都得到保留。

完整 TypeInfo 定义、HasExtPart、NotModifiableClass 的语义判定、扩展定义表、方法表、注册表、GC statepoint 与运行时对象分配仍未实现。通过反汇编并不代表已经接入 CJNative 优化器或可以执行这些模块。

可重复执行的 SDK ABI 测试（需要已解压的 1.2.1 Linux x64 SDK 和 Linux 的 nm）：

```sh
CANGJIE_SDK_ABI_PROBE_HOME=/path/to/cangjie ./gradlew :compiler:codegen:test --tests '*CjNativeSdkTypeInfoProbeTest'
```

测试会生成源文件、调用官方 cjc、实际运行可执行文件，再验证原始/优化后 bitcode 和 ELF 符号大小。无显式 SDK 路径时跳过该 SDK 专项测试；不自动下载 SDK。

## 后续实现与验收

1. 已固定并实测 SDK 1.2.1 Linux x64 的 TypeInfo 结构和分配 lowering；仍需接入 CJNative LLVM fork 的开发环境，确认并实现注册与链接协议。
2. 固定本地类的 Payload 候选布局计算已实现；仍需按实际 SDK 验证布局规则，并接入运行时可变类及动态字段偏移。
3. 固定类 GCTib、TypeInfo 候选、支撑全局量、属性、关联类型与短位图常量已实现；下一步核实扩展定义和继承/方法表约定，生成完整 TypeInfo 定义，再接入注册、托管分配、this/super 以及字段访问。
4. 使用对应的 CJNative LLVM intrinsic/GC lowering、safepoint 和栈图机制实现对象生命周期及屏障。
5. 使用真实 SDK 运行跨模块构造、GC 存活、对象移动与优化前后行为测试。

普通 LLVM 14 原生 Builder 能验证地址空间和通用 IR 类型规则，但不能验证 CJNative 特有 GC intrinsic、堆对象分配或 GC ABI。禁止以 malloc、临时栈对象或空壳 TypeInfo 替代真实托管对象。
