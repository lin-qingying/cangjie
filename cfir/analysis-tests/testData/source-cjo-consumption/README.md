# SOURCE CJO consumption 源码输入

这些文件是分开编译/加载的独立源码输入，由主线程手写 JUnit harness 接入，不进入 diagnostics2 或诊断生成器扫描，不添加 Generated 入口。所有 consumer 名称都是 `consumeSourceGraphOwner`；不声明 expected counts、SHA、固定图 ID 或未经验证的 CJO 结果。

| 文件 | 编译模式与包 | 源依赖与 owner |
| --- | --- | --- |
| `ordinaryCompoundConsumer.cj` | NONE；`source_compound_assignments_consumer` | ordinary-import `../diagnostics2/common-specific/source-expression-export/compoundAssignments.cj` 的包 `source_compound_assignments`；owner `CompoundAssignments`。接口和全部 helper 类型作为参数传入。 |
| `common.cj` | COMMON；`source_cjo_common` | 仅声明 `public common interface CommonSourceGraph`，三个 `common func` 都有完整正文。 |
| `commonImportConsumer.cj` | NONE；`source_cjo_common_consumer` | ordinary-import `source_cjo_common.*`；owner `CommonSourceGraph`。 |
| `commonDependsOnConsumer.cj` | SPECIFIC；`source_cjo_common` | depends-on `common.cj`，与 common 源包同包；直接复用 `CommonSourceGraph`，没有 self-import 或重复 owner。 |

每个 consumer 仅声明一个顶层函数 `consumeSourceGraphOwner`。ordinary-import 是普通依赖，specific 的 depends-on 是 common-part 关联；模块关系应分别接入，不能用注释或修改声明状态替代。common 源包经 COMMON 模式产生的正文可供两种 consumer 使用的结论已由本任务 Authority 确认。

语义依据：2026-12-03 只读核对官方源码 `D:/code/intellij/cangjie/external/cangjie_compiler` 的固定 `v1.1.3`：`src/Parse/ParseCJMPDecl.cpp::HasDefault/SetCJMPAttrs/CheckCJMPDecl` 对有正文的 common 函数设置 `COMMON_WITH_DEFAULT`，全部 common 成员都有默认实现时也设置 owner 的该属性；`src/Parse/ParseDecl.cpp::SetDefaultFunc` 对非 foreign、非 abstract 接口成员设置 `DEFAULT`。因此本输入用真实 `common interface` 和 `common func` 正文表达这两类属性，不伪造 encoding。接口成员天然 public，不添加冗余访问修饰符。

文档 MCP `manual_source_zh_cn_basic_operators`、`manual_source_zh_cn_unit`、`manual_source_zh_cn_interface`、`manual_source_zh_cn_other`、`manual_source_zh_cn_expression_for-in_表达式_6`、`manual_source_zh_cn_expression_break_与_continue_表达式_12`、`manual_source_zh_cn_array`、`manual_source_zh_cn_import` 确认：整数复合赋值和 postfix 的结果为 Unit；postfix 只用于可赋值整数；`for (index in 1..6)` 使用合法绑定模式，循环内可 break/continue；Array 的 Int64 索引支持读写，let 数组允许更新元素；跨包 import 在 package 之后，同包禁止 self-import。新 common 方法只使用这些已确认语义。

`CompoundAssignments` 的调用顺序保持原源码的 `numericInt`、`numericFloat`、`integerPostfix`、`stringVariable`、`counterVariable`、`numericFieldReceiver`、`counterFieldReceiver`、`propertyAssignment`、`propertyReceiver`、`counterPropertyReceiver`、`propertyPostfix`、`arrayIndex`、`subscriptPostfix`。`CommonSourceGraph` 的方法声明顺序为 `numeric`、`walk`、`arrayUpdate`；两个 common consumer 都依次调用 `numeric(10)`、`walk(20)`、`arrayUpdate(values, 0, 3)`，其中 `values: Array<Int64> = [10, 20]`，三个结果都参与返回值。

仅写入本目录 `.cj` 和本 README；没有执行官方 cjc、Gradle 或本仓测试，没有修改 Kotlin/Generated。本文记录源码语义依据与集成输入，不声称已完成正式 CJO 写出、读取或运行验证。
