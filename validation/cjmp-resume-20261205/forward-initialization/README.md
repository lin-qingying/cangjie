# 前向初始化与包级依赖图（2026-12-05）

基线提交为 `c3c750c02`。原 SOURCE S0–S7、P0–P10 和 70 项保持开放。

## 语义与实现

- 官方 cjc 1.1.3 对八组原输入分别编译，完整消息和位置保存于 `native/diagnostics.json` 各病例目录、`native/manifest.json` 和 `native/EVIDENCE.md`。固定参考源码对象为 `14276740ffec1262b81b6b5236b1d840af270b37`，不认定 SDK 与该源码对象具有相同提交身份。
- `UNDEFINED_VARIABLE(Name)` 表示已解析包级变量早于定义被使用；`GLOBAL_VAR_USED_BEFORE_INITIALIZATION(Name, Name)` 保存使用名与初始化宿主，独立于确定赋值诊断。U、I、G 正文采用上述原官方输出。
- `CfirGlobalVarChecker` 负责本次文件诊断收集内的全包 def-use 图，保留原 file checker 注册入口。局部/实例状态转移保留在原初始化分析器，旧包图和重复 callable 读边报告已移出。
- 每个初始化根独立 BFS，普通变量和赋值的纯 lambda RHS 不执行，参数/立即 lambda 在原位遍历。命名函数引用不要求实际调用；FUNCTION 按泛型、参数、返回类型、正文顺序遍历，参数 assignment 与自身 helper 保持独立。实例构造器额外沿实际 owner 的直接非 static 字段初始化器收集。
- 内建复合赋值读取 Native 恢复后的原 RHS；重载保留实际脱糖调用，increment 消费实际 resolvedAssignment。忽略门槛在统一 FUNCTION 入口处理，不额外猜测运行可达性。
- 同文件检查按每个 def 的首条非法边报告 G；任何同文件违规阻止跨文件阶段。DFS 根按实际文件/源码位置排序，visitOrder 仍来自初始化收集顺序。显式栈保留三色 DFS 的首环顺序，引用位置仍归实际来源文件。
- 顺序假边只对应普通顶层变量，真实模式声明不以绑定数量简化。只有假边形成的无源码文件环不伪造 Sema 引用；该例的官方 CHIR 错误不在当前前端任务内实施。

## 验证

独立 Native 语义、Kotlin 框架映射和当前 production 源码审查已完成。生成诊断声明由真实生成任务更新，没有手改 TestGenerated 或原输入。

R1诊断生成成功，checker编译因通用Variable名称读取、未覆盖的声明种类和import整理漏项失败，JUnit未启动。统一修正后R2继续同一批checker/frontend任务；每轮保留独立日志，不能叠加或把编译失败计作测试通过。

R2/R3在checker编译时发现生成策略WHOLE_ELEMENT缺少运行期对应和剩余声明种类约束；统一改生成器输入为实际DEFAULT定位策略。R4 checker编译及4项测试通过，frontend新测试缺resolvePhase显式import，前端JUnit未启动。上述窗口不计为前端通过证据。

R5完整frontend80项，76 passed、4 failures、0 errors/skips，12m44、Gradle退出码1。parent36/36通过；forward的两个01病例多报了第二操作数U，receiver两项为旧消息大小写。保留原native输入与期望，修正共享初始化表达式检查的Boolean结果组合：二元/调用首错，lambda/block内部检查独立，赋值读写角色和内建数组完整参数各遵循实际节点合同。

R6集中复验：forward16/16、receiver28/28、checker4/4，0 failures/errors/skips；Gradle退出码0，5m29，144 tasks（11 executed、133 up-to-date）。parent36的R5独立通过不重复累计。原始JUnit以r5-/r6-保存，完整本地日志为`.gradle/pr20-forward-initialization-r1.log`至`r6.log`。

默认消息小写与无句号同时由原8病例和receiver原负例的官方cjc1.1.3静态编译核证；后者完整JSON保存为receiver-negative-native.json。测试输入、工厂数量和位置均保持原证据合同。

ErrorListDiagnosticListRenderer统一输出多行工厂并为长类型声明换行；CfirErrors等产物由生成任务更新。最终KtLint1.8.0对497个PR Kotlin文件的改动行0 findings，git diff --check通过。queue使用Corretto17.0.17与SDK1.1.3；原worker堆未调整。

本切片不关闭完整SOURCE S0–S7、P0–P10或原70项；PR保持Draft，LSP暂停，后端实施跳过。下一项继续LL/Analysis API的包级诊断查询与重建消费。

Analysis API诊断映射由`:analysis:analysis-api-cfir:generateDiagnostics`实际生成，独立执行退出码0。文档聚合`validateDocumentation`两次均报告223项违规，涉及既有历史build链接和模块目录余额；本轮新增forward证据链接没有违规，聚合检查不计通过。完整日志为`.gradle/pr20-forward-documentation-generation-r2.log`和`.gradle/pr20-forward-aa-generation.log`。带行号的官方源码摘录仅移除行尾空格，原代码和行号未改；原cjc JSON和源文件字节保持manifest中的哈希。
