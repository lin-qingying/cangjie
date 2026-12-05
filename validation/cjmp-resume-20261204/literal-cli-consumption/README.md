# 字面量实际类型完成与前端 CLI 管线

源码提交 `f07ab4fe7`；CLI harness 提交 `2a5139bd50cd89ef2675dc95b536cbfa4a040778`。2026-12-04。

## 实现

- 完整消费的 literal 在 DFA 求值事件前按目标或独立默认类型完成 Int64/Float64。
- ContextDependent 与待目标的 numeric/tuple/array 元素保留推断状态；窄形参的实际目标仍可完成 Int8/Float32。
- BODY 完成与 initializer 图复用递归排除 Ideal、typevar、stub；SOURCE producer 的 strict 正常类型准入未放宽。
- 全局、成员、局部嵌套 tuple 与 return 的真实类型由共享规则完成，不只修改 declaration header。
- 新真实 frontend 测试验证 22 个 numeric 的实际类型、窄 tuple 实参和 initializer DFA 完成类型；共享 fixture 用显式仓库根参数定位。
- CLI 测试复用生产分析→SAVE_CJO 复合 phase，同实例 invoke/getNamedSubphases、真实 CJO 输出与最终 artifact 捕获。
- 直接 pipeline 的配置副本、共享 collector、warning 顺序与冻结 metadata 通过 invocation artifact 验证，不读取原始 caller 的副作用。
- 生成类未手工修改。

## 独立验证窗口

| 窗口 | 范围 | 结果 |
| --- | --- | --- |
| literal R1 | resolve approximation/PCLA/logical values | 35 passed |
| literal R1 | SOURCE/owned initializer 双 parser + primitive | 35 passed、1 条件 skip |
| literal R1 | LL body/global/keeper | 25 passed |
| literal R1 | AA 四模式 DataFlowInfo | 40 passed |
| literal SDK R2 | 原 CjmpTwoPhaseCompilationTest 93 + 新 lifecycle 2 | 95 passed、0 failures/errors/skips |
| CLI R1 | 5 项 frontend CLI + WarningOptions 全类 | 14 passed、0 failures/errors/skips |

不重复叠加各窗口中同名用例。literal R1 的 frontend 47 次失败保留原始日志，涉及未选择本机 SDK 的 core 缺失及新 fixture 错误路径；SDK R2 明确选择实际 1.1.3、修正测试路径后 exit 0，12m 25s。
CLI R1 exit 0，3m 48s；两项 backend JNI 测试未纳入执行。
默认化源码逻辑在 literal R1→SDK R2 未变。最终 KtLint 439 文件改动行 0 findings；Git diff --check 通过。
SDK fixture 静态编译 exit 0，只有 unused pair 警告；源码 SHA 为 `70a48c2800d1db50a70e80a14f35148cf7b1a40687b287c8f514794a40cd1343`。
框架/语义核对固定 K `3c7a5041f238102285764d370665f56f587f9dc4`、N `14276740ffec1262b81b6b5236b1d840af270b37`，literal 与 CLI 管线分别获 bounded/scoped ACCEPT。

## 原始证据与余额

inputs.json 保存实际文件 SHA 和逐 suite 时间/计数；evidence.zip 包含 20 份原始 JUnit、三轮日志及官方静态编译产物。
ContextDependent CFG 后续重定型、完整 class 初始化链/forward DAG 未按此切片关闭；下一项继续 macro token completion guard 与实际前端 CI 矩阵。
原 70 项仍为 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验；SOURCE/P0–P10 完整余额保持 OPEN。PR #20 保持 Draft，LSP 暂停、后端实施跳过。
