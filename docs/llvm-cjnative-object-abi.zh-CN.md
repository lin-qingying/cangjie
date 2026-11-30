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

## 后续实现与验收

1. 固定目标 SDK、运行时和 LLVM fork 版本，确认实际 TypeInfo 定义、注册与链接方式及可调用分配接口。
2. 固定本地类的 Payload 候选布局计算已实现；仍需按实际 SDK 验证布局规则，并接入运行时可变类及动态字段偏移。
3. 固定类的 GCTib 编码及 TypeInfo 布局候选已实现；继续确定真实 SDK 的完整 TypeInfo 全局量、GC 元数据和注册协议，再实现托管分配、this/super 以及字段访问。
4. 使用对应的 CJNative LLVM intrinsic/GC lowering、safepoint 和栈图机制实现对象生命周期及屏障。
5. 使用真实 SDK 运行跨模块构造、GC 存活、对象移动与优化前后行为测试。

普通 LLVM 14 原生 Builder 能验证地址空间和通用 IR 类型规则，但不能验证 CJNative 特有 GC intrinsic、堆对象分配或 GC ABI。禁止以 malloc、临时栈对象或空壳 TypeInfo 替代真实托管对象。
