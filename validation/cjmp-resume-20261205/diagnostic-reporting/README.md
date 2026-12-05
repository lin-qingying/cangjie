# 前端诊断收口与实际来源（2026-12-05）

## 原失败与依据

- SOURCE metadata 已验证并推送的提交为 `34c594921`。上一集中窗口 frontend 的唯一失败在 `EmitJvmExecutionTest.compiledProgramExecutesClassMethodAndWhileLoop` 的诊断收集器检查处，消息收集器为空。
- 在该非生成测试的失败信息中保留真实诊断后，定向两项运行退出码 1、1 passed/1 failed、58s，诊断为 `CFIR_NO_CORE_OBJECT: \`core\` package should be imported`。该测试配置没有加载实际 SDK 标准库，缺省父类 `std.core.Object` 不可用；没有修改源码、返回值或诊断期望。
- 固定 Native `14276740ffec1262b81b6b5236b1d840af270b37` 的 `PreCheck.cpp` 1161–1178、`TypeCheckClassLike.cpp` 183–197、`DiagnosticSema.def` 141 核证隐式 Object 及缺库 ERROR；`TypeChecker.cpp` 2219–2280 与 `Utils.cpp` 309–338 核证默认 `public init` 与 `super()`。官方 cjc 1.1.3 对原 Counter 原文在普通和 JSON 模式的 staticlib 编译均退出码 0、无诊断。
- 固定 Kotlin `3c7a5041f238102285764d370665f56f587f9dc4` 的 `compiler/cli/.../AbstractCliPipeline.kt` 156 在 finally 调用 `FirDiagnosticsCompilerResultsReporter`；`PipelineActions.kt` 只检查错误，显式 report helper 共用该 reporter；`cli/common/fir/FirDiagnosticsCompilerResultsReporter.kt` 拥有文件分组、排序、定位与消息发布。

## 当前实现

- `compiler/frontend` 承载本仓 Kotlin CLI pipeline 的驱动职责，`frontend/common/cfir` 是共享 reporter 的对应位置，保持 `compiler/cli → compiler/frontend` 依赖方向。
- raw 文件发布后捕获实际 `parsingSourceContext.snapshot` 与 PSI/LightTree 来源身份；报告位置只读取捕获文本，CJO 使用保存位置，无源码诊断使用自身 location。
- 两种 raw builder 在逐文件来源元数据完成后触发捕获；注册先验证来源和同路径文本约束再提交。跨文件声明首字符 note 保留实际语法 anchor，不借用主诊断文件。
- parser 实际消息发送与二进制提前消息发送登记原对象身份；finally 发布其余真实诊断，两个相同正文的独立诊断不会被合并。新调用不继承上一轮来源或发布状态。
- 新 invocation 同时创建独立 collector 和 reporting context；判错、计数和消息发布只消费本轮。标准 collector 接受最终诊断后将同一诊断与原 `DiagnosticContext` 转给调用者的聚合 sink，保留既有外部收集契约。Kotlin 原实现没有这种双写；这是本仓调用者明确依赖的扩展，不是历史结果的兜底读取。
- `CheckCompilationErrors.reportToMessageCollector` 的 TODO 接入共享 reporter；标准库依赖通过已有 SDK 配置路径补入原执行测试。

## 集中验证窗口

- R2：`common:diagnostics:test` 为 NO-SOURCE；frontend 118 tests、115 passed、3 failures、0 errors/skips；CLI 13 tests、12 passed、1 failure、0 errors/skips。Gradle 退出码 1，19m08，158 tasks（24 executed、134 up-to-date）。完整生产和测试代码编译通过，原始相关 XML 以 `r2-` 保存。
- frontend 的声明继承16、父初始化36、receiver28、宏 parser warning12 全部通过；诊断生命周期24项中的22项通过，包括首报、选择性 identity 发布、删改源文件、跨文件 note 和同配置同路径重新调用。
- 两个新增语法用例的子串断言错误：该输入实际 producer 使用 `Expecting an expression`，不是断言中的 `expected expression`。修订为实际 ERROR 的 PARSE 类别检查，并保留发送前后完整多重集相等，不能因此宣称 parser 正文已与 Native 全面对齐。
- CLI 旧负例已经要求 `CJMP_PARAMETER_DEFAULT_VALUE_BOTH_SIDES`，却同时要求消息流没有 ERROR。修订保持原 fixture 和工厂期望，要求 frontend 失败、已收集的全部语义错误完整发布。
- 加载 SDK 后，EmitJvm 的前端 collector 无诊断；失败已移到真实 JVM lowering 前的 CHIR validation：`UNSUPPORTED_OTHER_OPERATION`（`cfir.call_with_receiver` / `ImplicitConstructorDelegationSuper`）以及 Object/Counter 的 `RETURN_TYPE_MISMATCH`。不改源码或执行结果断言，不计作通过，后端实施仍暂停。
- 只读线程快照显示 native source 回归持续在 CJO `OwnedDeclarations.prepare` 执行。源码核查确认共同 WORK 内存在重新准备相交 metadata 闭包的路径；尚未用 profiler 计数证明具体复杂度。后续优化必须保留真实 D/T 完成、selection 授权和 publication proof 时序。

- R3 最终复验：诊断生命周期24/24，CLI13/13，合计37 passed，0 failures/errors/skips。Gradle 退出码0，`BUILD SUCCESSFUL in 5m 8s`，158 tasks（9 executed、149 up-to-date）；原始3份JUnit以 `r3-` 保存。R2其余已通过回归不重复合并计数，Emit后端失败仍保留。
- 最终 KtLint1.8.0 对487个PR Kotlin文件的改动行检查为0 findings；`git diff --check`通过，生成目录内容diff为0。文件修改使用apply_patch；生成文件仅由构建任务生成。

两个集中窗口均通过全局Gradle queue执行，设置SDK1.1.3的CANGJIE_HOME/标准库模块路径；queue launcher为Corretto17.0.17，R2测试worker只读线程快照为JDK21.0.10。完整本地日志分别为 `.gradle/pr20-diagnostic-reporting-r2.log` 和 `.gradle/pr20-diagnostic-reporting-r3.log`。格式工具stdout的一行日志曾混入两个新文件，已在前端编译开始前删除，最终文件没有该日志。

R3实际Gradle参数如下，未执行CHIR/LLVM后端测试：

```text
:compiler:frontend:test --tests *CfirDiagnosticReportingLifecycleTest*
:compiler:cli:test --tests *CangJieWarningOptionsTest*
  --tests "*CangJieCLICompilerTest*CLI language version*"
  --tests "*CangJieCLICompilerTest*frontend pipeline execution*"
--continue --console=plain
```

独立 production 与最终断言修订的源码终审均 ACCEPT。PR #20 仍 Draft，原 SOURCE S0–S7、P0–P10 与 70 项继续开放，LSP 暂停、后端实施跳过。
