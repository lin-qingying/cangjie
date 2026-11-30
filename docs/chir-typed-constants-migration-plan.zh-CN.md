# CHIR 强类型常量及初始化修复计划

## 目标与边界

CFIR 已有结构化 initializer 表达式及编译期常量值；CHIR 不应再把它们退化为后端语法字符串。
静态初始化用强类型常量表达，动态初始化用可执行 CHIR（模块初始化函数、构造函数、局部 SSA/Store）表达。
不得直接将 CFIR 表达式树或 LLVM 常量表达式嵌入通用 CHIR。

## 分阶段工作项

- C0（本次）：引入 ChirConstant、ChirTypedConstant、变量/属性的静态 initializer 字段；结构化 LLVM
  直接消费强类型 payload，保持 Semantic ID 引用和浮点位模式。保留 LegacyText 作为迁移兼容层。
  未适配的序列化器和后端应显式拒绝不能保存或发射的初始化器，而不是静默丢失。
- C1：完善 CHIR validator、类型/位宽/符号身份和聚合元素检查。完善 FlatBuffers 版本化编码，
  覆盖常量、声明和 initializer，支持全域整数、浮点 bit pattern、聚合及符号引用往返测试。
  明确旧 schema 的兼容策略，避免以元数据字符串绕开 schema。
- C2：迁移 CFIR → CHIR 字面量及已求值 CFIR 常量；保留变量初始化语义，静态常量走 initializer，
  非常量表达式按语言初始化顺序 lowering 为可执行指令，覆盖字段、全局、局部及默认值。
- C3：同步迁移 JVM、WASM、LLVM 文本对照后端的常量与静态初始化消费路径。
  使用各目标的静态存储/初始化函数机制，不共享后端布局语法；不支持的表示必须有明确诊断。
- C4：替换现有生产者、fixtures、打印器、分析/变换与测试中的字符串常量，删除 LegacyText、
  literal 兼容投影、initializer 字符串属性以及 LLVM 过渡聚合解析器。
- C5：CFIR → CHIR → 三后端端到端验证，比较运行结果、初始化顺序、符号重命名、序列化往返和跨模块链接；
  通过后回到 LLVM 原生构建迁移的 Runtime ABI、对象模型与生产路径工作。

每个工作项独立提交 PR #18，在 Box 中运行相关测试。尚未迁移的路径不得声称支持新模型；
旧字符串兼容入口仅在迁移期间保留，不作为最终架构。
