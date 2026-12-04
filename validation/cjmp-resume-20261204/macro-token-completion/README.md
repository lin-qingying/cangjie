# 宏 token 补全准入（2026-12-04）

仓颉 `@M[...]` 属性与 `@M(...)` 输入均由官方解析器收集为 Tokens；无括号声明输入保留真实声明 AST。固定官方对象 `14276740ffec1262b81b6b5236b1d840af270b37` 的 `ParseMacro.cpp:312–363,405–473`、`ParseAnnotations.cpp:19–43,320–340`；Kotlin IDE 位置准入参考固定 `51d08b6d30c4471b50daac1a56aac79049bad6b9`。

- 每个 CompletionSection 显式声明支持的位置；服务调度与区段直接执行共用准入，发生在 Analysis 会话、索引和候选计算之前。
- 全部九个生产区段排除 MACRO_TOKENS，测试使用生产装配清单，包含 declarationSuggestion。
- opaque token 分类先于注释与代码片段；不完整分隔符仍处于 token 输入。无括号声明的类型、初始化表达式、函数体以及宏定义体保持普通 AST 分类。
- 非表达式期望类型查询在 Analysis 会话外返回；空 SMART 候选不启动类型查询。
- 串行与并行执行器在入口及最终完成通知前检查取消，覆盖全量筛空、分类期间取消及最后批次交付时取消。

## 集中验证

两轮均使用 SDK 1.1.3、同一 Gradle 全局队列入口执行完整 `:code-insight:completion:test`，包含生产和测试源码编译。

| 窗口 | 完整模块结果 | 说明 |
| --- | --- | --- |
| R1 | 174 tests，170 passed，4 failures，0 errors/skips | 取消修正进入源码晚于本轮生产编译；javap 确认被测 runner 缺少入口/收尾检查。另两个新测试错误读取模式容器 name。原始相关 JUnit 保存在 r1。 |
| R2 | 174 passed，0 failures/errors/skips | 最终源码固定后完整复验，BUILD SUCCESSFUL，5m16s；147 构建任务，4 executed、143 up-to-date。原始相关 JUnit 保存在 r2。 |

模式变量回归保留分类断言，并验证 context.declaration 与引用祖先 CjPatternVariable 的物理身份；绑定名称读取 pattern，容器本身不具有 name。未修改正确的仓颉源码语义。

R2 完整模块覆盖 26 个测试类；本目录保留宏位置、准入、位置分类以及串行/并行执行器五个测试类的原始 JUnit。改动行 KtLint 检查 459 个 PR Kotlin 文件，0 findings；生成目录的内容 diff 为空，没有手改 TestGenerated。

框架审查接受位置准入归属；首轮审查指出的取消漏洞修复后复核 ACCEPT。测试语义修正经独立只读核证 ACCEPT。

## 后续范围

最新 db2c CI 的 frontend-syntax 在 CjoSourceContentRequest.validateSourceAncestry.lexical 处发生 Java heap space；继续核查普通 header 内容请求及 metadata 依赖闭包的持有路径。此处不宣称 SOURCE 内存问题已经解决。

完整 SOURCE S0–S7、P0–P10 和原 70 项仍 OPEN。账本继续保持 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验。PR #20 保持 Draft；LSP 暂停，后端实施跳过。
