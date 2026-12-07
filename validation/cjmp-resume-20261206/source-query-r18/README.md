# SOURCE 查询统一回归 R18（2026-12-06）

基线 HEAD 为 `e7653116bb1830145b3304aa4e799ea7fc4dfe32`，受测为 `codex/pr20-source-dec03` 未提交工作树，与 alias-consumption 的 26 个 Kotlin 文件字节快照一致。不是干净 HEAD 验证。日志 `logs/pr20-source-query-r18.log`，XML 在 `junit/`。

## 实际结果

providers 的声明继承 19、provenance 15 均通过，0 failures/errors/skips。

LL 的 55 条 JUnit 记录为 50 passed、4 failed、1 skipped：container query 20/20，两个宏来源/PSI 协议 suite 各 4/4；post-sema 23 条有 4 失败；source extend dependencies 3 passed、1 skipped。Gradle Test Executor 8 另在结束执行时报告 Java heap space，组合任务退出 1，1h05m36s，不能记为通过。

## 已确证的失败分类

- `matchedCrossFileFunctionTypeAlias`：文件 IMPORTS→BODY_RESOLVE 的递归解析，在 `CfirGlobalVarChecker` 发起后进入 `LLCfirWholeElementResolveTarget` 的 class-like 上下文，最终在 `preparedStaticScopeForQualifierType` 触发 `A valid qualifier must have its prepared member scope`。fixture 的 `Handler` 为函数 typealias。Kotlin 的 TypeAlias 是递归 target 的叶节点；官方 TypeAliasDecl 无类体/成员，只有 TP 与 RHS。
- `macroAnnotationType`：实际 `CFIR_NOT_A_TYPE@(108,116)`、`CFIR_NOT_A_TYPE@(70,74)`，对应标准库 `@TestCase` 与 `@Test`。官方均为宏，正式流程宏先展开，TYPES 只处理剩余 typed annotation。需要核对实际 macro 构造/分类/快照发布状态；不能把名称列进类型兜底表或直接放宽 TYPES。
- `libraryMemberOverloadCall`、`recursiveConstructorLazySuperConstructor`：诊断收集隔离了 `OutOfMemoryError: Java heap space`，不能据此认定存在新的成员解析或 constructor 语义错误。

## 当前实施

已在共同声明容器谓词、class target 和 designation 上排除 alias 的类体上下文；alias 自身仍执行目标动作和相位推进。member-phase 请求不再对 alias 直接 noop，而是进入其既有单声明解析。正在编译与定向复验，尚未将此分类修订记作已通过。

## CJO 完成链调查

单纯增加 bulk wrapper 的方案已被复审拒绝：后置 metadata completion 回调还会重新进入 materialize，无法保证一次 freeze。后继必须在既有 WORK/header/依赖完成链达到固定点之后再冻结，保留 registry、实际代次、authority 和失败回滚；不据单个栈样本宣称目录反复创建。

环境：PowerShell 7、Gradle 9.4.0、Corretto 17.0.17 launcher，测试 worker Corretto 21.0.10；显式选择 Windows cjc/stdlib 1.1.3，worker 原定 512 MiB。没有扩大堆、跳过 SDK 或删除原失败期望。原 70 项、P0–P10、SOURCE S1–S7 仍开放，LSP 暂停、后端跳过、PR 保持 Draft。
