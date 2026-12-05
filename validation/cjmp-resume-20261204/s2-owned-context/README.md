# S2 初始化器、位置上下文与依赖复制

实现提交：`c5692b23118f92bbf2e51b4c5c0514f3fed32c78`；2026-12-04。
测试在提交前的同一工作区执行，inputs-r5.json 保存实际文件 SHA-256 和原始 JUnit suite 标识。

## 实现

- 已完成 BODY 的变量初始化器复制后必须重建分析；局部声明使用实际宿主新图，字段保存自身图。完成位置图引用稳定，旧图、source、类型和阶段不变。
- 正常根提交发布 initializer owner 与局部 binding 的 BODY；非局部模式叶子保留自身 LL 目标事务。普通声明 binding 不额外取得结构模式的 pending transfer。
- ContextCollector 读取完整图或 partial 节点前缀，分别保留 SELF/BODY 首节点与表达式完成事件；括号使用现有 PSI 归一化，字段冷查询先解析 owner 再读取 initializer。
- DataFlowInfo 消费真实 binding/完成值，分别处理 let、var、调用与 getter。调用不是纯引用形状，没有引入隐式 smartcast。
- FUNCTION 恢复 Kotlin blockGuard，完整状态在 arranger 前捕获；FIELD 同步恢复 initializer/type/CFG。
- 初始化依赖保留 NotCollected 与冻结的 Collected(empty)，域内重绑、域外借用，不扩大拥有闭包。
- 通用生成器打印多行继承列表，保留构造参数和类型排序；CFIR/standalone 生成任务跟踪共享 API testData。生成类均由生成任务更新。

## 验证窗口

各窗口分别计数，不叠加重复用例或冒称单次当前源码完整矩阵。

| 窗口 | 范围 | 结果 |
| --- | --- | --- |
| R4 | LL 正文换代 / ContextCollectorSource / LazyBodyPublication | 29 passed，0 failures/errors/skips |
| R4 | AA NormalSource / DependentSource / CodeFragment / LibraryBinary DataFlowInfo | 32 passed，0 failures/errors/skips |
| R4 | resolve 只读能力 / structural return readiness | 8 passed，0 failures/errors/skips |
| R4 | SOURCE canonical / owned initializer，双 parser | 26 + 6 passed；2 个类字段复制失败，缺初始化依赖协议 |
| R5 | tree owned-copy / resolved rebuild | 34 passed，0 failures/errors/skips |
| R5 | SOURCE canonical / owned initializer，双 parser | 26 + 8 passed，0 failures/errors/skips |

R5 实际执行 **68 passed，0 failures/errors/skips**，Gradle exit 0，BUILD SUCCESSFUL in 16m 5s。
R4→R5 只修改初始化依赖 key、复制协议、对应单测和 initializer 的依赖断言；LL/AA 实现未再变更。
最终改动行 KtLint 1.8.0：427 个 Kotlin/Kotlin DSL 文件，0 findings；Git diff --check 通过。

官方 cjc 1.1.3（cjnative / x86_64-w64-mingw32）实际静态编译：initializers.cj 无诊断；四份基本 DataFlow fixture exit 0、仅 4 条 unused-variable 警告；coldFieldInitializer.cj exit 0、无诊断，静态库与 CJO 已归档。源码保持原样，没有程序运行求值次数证明。

queue launcher：Corretto 17.0.17；Gradle wrapper：Corretto 21.0.9。未选择后端/LSP 测试；原始日志保留构建依赖触发的传递编译任务，不能宣称后端任务动作全部为零。
Kotlin 参考对象：`3c7a5041f238102285764d370665f56f587f9dc4`。
归档时官方编译器镜像 HEAD：`ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`；不能把工作区阅读冒称固定 v1.1.3 源码，合法输入另由真实 SDK 1.1.3 验证。

## 证据与后续

evidence.zip 保存 R4 原始 LL/AA/resolve/analysis JUnit、R5 原始 tree/analysis JUnit、全部失败/成功构建日志和官方产物。SHA256SUMS 校验归档与输入记录。initializer/Context/阶段/keeper/生成器及初始化依赖复制分别获 scoped ACCEPT。

下一项：非局部 PatternVariable 独立初始化器 CFG，以及把实际 variable/binding 初始化 transfer 放入所属初始化器图；不能开启整文件/整类图代替 LL 冷查询。
完整 S2、SOURCE S0–S7、P0–P10 和原 70 项仍 OPEN。账本保持 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验。PR #20 保持 Open/Draft；LSP 暂停、后端实施跳过。
