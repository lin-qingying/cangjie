# CJO 类型别名与正式消费接续（2026-12-06）

接手 PR #20，分支 `codex/pr20-source-dec03`，基线 `e7653116bb1830145b3304aa4e799ea7fc4dfe32`。接手时已有未提交的 container diagnostics、binary PSI session 分流、CJO context 与 alias 修订；本轮继续修复并验证，不能将整个工作树算作本轮新增实现。LSP 暂停，后端不实施，PR 保持 Draft。

## 实现合同

Kotlin `TypeExpansionUtils.directExpansionType`、参数替换器及 `ConeTypePreparator` 提供同层框架依据。fixed classifier tag 必须直接使用已绑定的原声明 symbol，不按相同 ClassId 重新挑选别的声明。官方 `TypeManager.cpp:2863–2941` 确认 alias 形参代入、递归展开以及 primitive、tuple、function 类型结果；不能沿用 Kotlin class-like 返回类型收窄这些仓颉类型。

来源查找失败与普通类型必须区分。带 abbreviation 或显式 alias 的输入在来源未发布时保留原 alias；普通 tuple/function 则继续访问其组成类型。原 alias 节点中的 `expandedType` 不能替代所选来源的完成产品。循环 alias 仍由正式 SUPER_TYPES 产品负责断环。

原 classifier 专用展开重载已删除，返回值统一为 `ConeCangJieType`。`ConeTypePreparator` 和 `ConeTypeContext.asRigidType` 保持真实 rigid 结果；声明解析在展开结果存在实际 symbol 时推进阶段；上界检查先展开再判断是否是实际 classifier，不能退回旧 alias。新增七项测试锁定 fixed 原声明、同 ClassId 的不同库 alias、无直接 use-site provider 的传递依赖、缺失产品，以及 primitive/tuple/function 的实参和结构槽。

KotlinFrameworkMapper、CangjieSemanticsAuthority、CangjieTestSemanticsWriter 与 KotlinParityGatekeeper 已完成本轮有界映射、语义核证和审查。首次 gate 拒绝缺失来源时丢 abbreviation 的实现；修正后再审 ACCEPT，进一步删除收窄重载及同步调用入口也获得 ACCEPT。这里不声称整个仓库已经完成框架对齐。

## 验证窗口

- `r12`：工作树的 queue jar 缺少 `GradleQueueMainKt`，首次包装器未启动 Gradle。改用主仓已存在且包含入口的同一 Queue CLI，通过 `--project-dir` 使用本工作树的全局队列锁；不绕过串行锁。随后真实构建在 providers 的缺失 import 处失败，JUnit 未启动。已补入既有 `isBareOrDeclarationSelfTypeOf` 函数的 import。
- `r13`：修复 import 后，旧 alias 测试实际执行 6 项，5 passed、1 failed、0 errors/skips。失败是 `abbreviation expansion preserves missing selected products throughout the type tree`：空 provider 时 primitive carrier 丢掉 abbreviation。这是源码退化，不能通过修改期望消除。CJO/Analysis API 的 diagnostics 7、IDE reference 1、library pattern 3 共 11 项全部通过，0 failures/errors/skips；组合命令因 resolve 测试失败退出 1，11m25s。各模块 JUnit 已逐字节复制到 `junit/r13/`，不把组合命令记作通过。
- `r14`：修复缺失来源并统一展开返回类型后，resolve、checkers、Analysis API 的生产编译通过，退出 0，4m38s。日志 `logs/pr20-alias-production-r14.log`。
- `r15`：最终生产源码的 CJO/Analysis API diagnostics 7、IDE reference 1、library pattern 3 再次全部通过，0 failures/errors/skips。新增测试的三个 rigid 断言误选了弃用且无实际效果的 `RigidTypeMarker.asRigidType` 重载，resolve 测试编译失败，未启动该模块 JUnit；没有把旧 XML 算入本窗口。组合命令退出 1，6m49s。修订仅把测试接收者静态类型改为 `CangJieTypeMarker`，使断言实际进入 `ConeTypeContext.asRigidType`，不抑制弃用错误。AA 的 XML 在 `junit/r15/analysis-api/`。
- `r16`：resolve 实际执行 60 项，其中 alias 13 项有 1 项失败，泛型约束 25 与 supertype provider 22 均通过，合计 59 passed、1 failed、0 errors/skips，退出 1，42s。唯一失败的新测试错误地假定嵌套 alias 也全部没有 abbreviation。Kotlin `AbstractConeSubstitutor` 在替换类型头后仍转换并合并原属性；本仓 `ConeAttributes.transformOrNull` 对相同内部类型复用原属性。`withoutAbbreviation` 只处理根节点，没有全树抹除引用/渲染属性的合同。生产再审 ACCEPT；测试按原 carrier 属性构造嵌套 expected，并追加每个槽的 symbol、实参和 abbreviation 身份断言，保留整树比较。原失败 XML 在 `junit/r16/resolve/`。
- `r17`：alias 13、泛型约束 25、supertype provider 22，共 **60 passed、0 failures/errors/skips**，退出 0，36s。嵌套 expected 仅用原输入属性构造；由于属性集合按实例判等，整树比较使用包含全部结构角色和属性键/缩写引用的字段快照，再逐槽断言固定 symbol 身份、实参顺序和原 abbreviation 引用。原六项测试的断言没有改动。日志与 XML 在 `logs/pr20-alias-resolve-r17.log`、`junit/r17/resolve/`。测试文件 SHA-256 为 `e459221794a22feb09229f7f7267b70a027bf58377eddc0b48138cd4488ab7b4`。

最终生产源码使用 R14/R15 的同一字节版本，R17 仅修改测试。R15 的正式消费 11 项与 R17 的解析合同 60 项是独立窗口；没有把 R13/R16 的通过记录重复累计。原始失败及修订理由全部保留。

7 个相关 Kotlin 文件按 KtLint 1.8.0 和仓库同样的改动行定位规则检查，修正新增行格式后 0 findings；没有全文件格式化或改写旧六项测试断言。

最终字段断言再审 ACCEPT。`manifest.json` 记录实际工作树的 26 个修改/新增 Kotlin 文件字节 SHA-256、19 份日志/XML 的字节数和 SHA-256，以及各窗口退出码。工作树其它未提交修订在这个快照中明确保留，不把当前 HEAD 号当作完整受测源码身份。

## 命令与环境

PowerShell 7；Queue CLI 与 Gradle launcher 使用 Corretto 17.0.17。显式选择 Windows cjc 1.1.3 与它的 `windows_x86_64_cjnative` 模块目录，不使用进程继承的失效 `CANGJIE_HOME`。R13 的 Analysis API 测试 worker 已核对为 Corretto 21.0.10；其余组件由仓库工具链约定选择。未选择后端测试。

```powershell
$env:JAVA_HOME = 'C:\Users\lin17\.jdks\corretto-17.0.17'
$env:CANGJIE_HOME = 'C:\Users\lin17\.cangjie\sdks\cangjie-sdk-windows-x64-1.1.3\cangjie'
$env:CANGJIE_STDLIB_ROOT = Join-Path $env:CANGJIE_HOME 'modules\windows_x86_64_cjnative'
$env:CANGJIE_STDLIB_MODULE = $env:CANGJIE_STDLIB_ROOT
& "$env:JAVA_HOME\bin\java.exe" -jar D:/code/intellij/cangjie/gradle-queue-cli/build/libs/gradle-queue-cli-2.jar `
    --project-dir C:/Users/lin17/.codex/worktrees/pr20-source-dec03/cangjie `
    :cfir:resolve:test --tests '*CfirTypeResolverTypeAliasExpansionTest*' `
    :analysis:analysis-api-cfir:test --tests '*AnalysisApiLibraryPatternBindingTest*' `
    --tests '*AnalysisApiCfirDiagnosticsTest.decompiled*' `
    --tests '*AnalysisApiIdeDecompiledReferenceTest.decompiledLibraryAliasSignature' `
    --continue --console=plain
```

原始日志已经复制到 `logs/pr20-alias-consumer-r12.log`、`logs/pr20-alias-consumer-r13.log`。R13 受测源文件 SHA-256：`TypeExpansionUtils.kt` 为 `5657339082ed46900c7629804546cc3a8191ed24a1045774192509d1a28cb822`，`ConeTypePreparator.kt` 为 `ae058aed2d4bddbab2c8aa12a0e6f13d61ace9db06ae7de3e8a79d7bd7a5af70`，`CfirCangJieScopeProvider.kt` 为 `b06802cf49f259f5cebd9a5692a22115d3d4a2b0460423b79f1f85c5642bb5de`，旧 alias 测试为 `1f84f98f31eee246a898f7544e5cb6b05e70154535443d8cbd2ecbc835023ee9`。不把未提交工作树的测试说成基线 SHA 上的测试。

## 未关闭范围

本轮是 alias 正式消费和阶段来源合同的接续。原 70 项、P0–P10、SOURCE S1–S7 继续开放，不能用局部通过代替全部 item-key 验收。

下一活动项是未提交 SOURCE/LL 工作树的统一诊断查询、声明继承、源码 extend 依赖和宏来源回归。此次验证在带有此前未提交 LL/CJO/scope 修订的工作树上运行，不是基线 SHA 的干净 checkout 验证；本轮尚未提交或推送。

R18 已启动：providers 的 `CfirDeclarationInheritanceScopeTest`、`CfirInheritanceProvenanceSubstitutorTest`，以及 LL 的 `SourceContainerDiagnosticQueryTest`、`SourcePostSemaDiagnosticsTest`、`CfirSourceExtendDependenciesTest`、`MacroCurrentSourceFileStructureTest`、`MacroSourcePsiGenerationProtocolTest`。每个模块分别指定 `--tests`，通过同一 Queue CLI 串行运行，显式设置 SDK 1.1.3。当前日志为工作树 `.gradle/pr20-source-query-r18.log`；结果尚未完成。

R18 的 providers 34 项已通过；运行中的 LL 已出现跨文件函数别名与宏注解失败。完整异常和 XML 尚待窗口结束，不能据测试行号归因。统一 SOURCE 批次继续开放，未提交或推送。
