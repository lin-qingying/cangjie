# SOURCE S3 scheduler 与构造声明身份

受测生产实现提交：`e88f2338b9648ffcd0a6a2bc14f13e49631efc33`，基于 PR #20 的 `106c353c9c95f9d3324b1c6c53885ed1af09ec03`。测试在提交前相同生产源码上运行，提交只封装该实现；后续测试 helper 格式修复不改变断言。

## 结果

最终统一运行 `s3-scheduler-validation-identity.log`：Gradle exit 0，`BUILD SUCCESSFUL in 8m 48s`。

| 套件 | 通过 | 失败/错误 | 跳过 |
| --- | ---: | ---: | ---: |
| CfirDeclarationInheritanceScopeTest | 19 | 0 | 0 |
| CfirSourceCanonicalGraphTest | 3 | 0 | 0 |
| CfirSourceCanonicalGraphLightTreeTest | 3 | 0 | 0 |
| Diagnostics2 PSI SpawnScheduler | 7 | 0 | 0 |
| Diagnostics2 LightTree SpawnScheduler | 7 | 0 | 0 |
| Diagnostics2 WithoutAliasExpansion SpawnScheduler | 1 | 0 | 6 |

合计 40 passed、0 failures/errors、6 skipped。alias-only runner 的 6 个输入没有相应 alias expansion 指令而跳过；不是失败豁免。SOURCE 两个 parser 各覆盖无 scheduler Spawn、显式 scheduler Spawn 和受共享 constructorCall 影响的 inclusive Range。

## 实现与语义

- checker 从 session 的真实 ThreadContext symbol 构造期望类型，保留 CJO fixed-symbol 身份。缺 core 使用既有 NO_CORE_OBJECT 诊断；Nothing 与非 class-like scheduler 不进入句柄查询。
- semantics.api 暴露编译器 FieldLookup 合同，providers 消费现有已准备父图和替换层，保留私有声明、非函数、owner 及 extend 来源。扩展权限按真实使用文件判断；class shadow、interface override 和 direct extend 收集顺序依据官方查找代码。
- checker 和 SOURCE scheduler 调用共用唯一成员判定，先检查整个同名声明集合，再验证 `() -> CPointer<Unit>`；不预先按参数挑出一个重载。SOURCE 保留原 receiver、实际 target、零参 DECLARED call 和 Future/task ownership。
- 共享 constructorCall 保留实例化后的函数签名，Reference 的声明 target 归回原始构造器。官方 Spawn、Range 和 ExprWriter 都分别保存声明身份与实例类型。
- 新增六组源码负例覆盖合法零参＋一参重载、错误指针返回、缺失句柄、同名函数类型字段、Nothing 和非 ThreadContext；每组有推导与显式 Future 两条路径。七个框架回归覆盖私有父成员、shadow、重载、property、文件可见性与两种接口实现归并。

官方参考为本地 `external/cangjie_compiler@ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc` 的 TypeCheckExpr/SpawnExpr.cpp、Desugar/AfterTypeCheck/SpawnExpr.cpp、LookUpImpl.cpp、TypeCheckUtil.cpp、TypeManager.cpp 和 ExprWriter.cpp；Kotlin参考包含 FirClassSubstitutionScope/FirFakeOverrideGenerator 的原声明身份保留。独立源码审查接受最终共享查找与构造身份修复；没有声称整个框架全部对齐或 S3 关闭。

## 输入、生成与环境

`spawn.cj` 固定 SHA-256 为 `bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a`，`spawnScheduled.cj` 为 `5ab593bd2d938703074c81b757432349beae8fcfad3a5d6cd846e78100cc4c0d`。新增 .gitattributes 固定 SOURCE 输入为 LF，Windows checkout 不再改变字节。

测试入口由 `:cfir:analysis-tests:generateTestGeneratorForCfirAnalysisTestsTests` 生成。早期手动撤销无关 generated 格式差异不作为维护方式；2026-12-03 重新执行生成任务成功，保留生成器完整输出。`generated-side-effects.patch` 记录早期生成差异，仅用于溯源。生成日志单独归档。

Windows x86_64，Gradle 9.4.0；launcher 使用 Corretto 17.0.17，构建约定与部分测试组件使用自动选择的 JDK 21，不能把本运行说成全流程 JDK 17。测试使用仓库 CJO stdlib；没有执行官方 cjc/SDK 编译。本次没有选择后端测试，最终日志中 CHIR/JVM-codegen compile tasks 均 UP-TO-DATE/NO-SOURCE；首次新工作区构建曾执行这些前端测试的传递编译依赖，没有修改后端实现。

使用已构建的 `D:/code/intellij/cangjie/gradle-queue-cli/build/libs/gradle-queue-cli-2.jar --project-dir <worktree>` 串行调用；PR基线未跟踪 queue-cli 源码，直接在新 checkout bootstrap 会生成空 jar。未为此改动构建框架。

## 证据

最终与前两轮失败日志、6 份 JUnit XML、KtLint 1.8.0 JSON 报告、生成日志和 SHA-256 均在本目录。首次编译失败尚未进入 JUnit；后续两轮分别暴露指针断言/Windows字节和构造声明身份问题，最终修复后统一运行通过。

本切片不关闭 SOURCE14、SOURCE→CJO→正式消费、完整 S3、原 70 项或总体目标。LSP 暂停、后端跳过；下一大项继续 S3 increment/compound canonical graph，之后回到 S2 readiness/owned graph。
