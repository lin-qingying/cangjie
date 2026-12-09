# 设计：分域测试流水线、SDK 兼容矩阵与版本化诊断期望

## 上下文与代码证据

- `.github/workflows/main-tests.yml` 的 `test` job 有 `timeout-minutes: 120`，matrix 来自 `discover_sdks`，每个 SDK job 执行根目录 `./gradlew test`。
- `.github/actions/discover-cangjie-sdk-versions/action.yml` 从镜像目录中搜寻所有符合命名规则的标准 Linux x64 SDK 包；这不是仓库维护的支持版本列表。
- `LanguageVersionSettingsBuilder` 解析 `LANGUAGE_VERSION`，`ModuleStructureExtractorImpl` 将设置写入 `TestModule`，CFIR 前端配置从模块读取它。这条链控制仓库内语言语义。
- `CjcTestModuleCompiler` 从 `CANGJIE_HOME` 等位置解析外部 `cjc`，编译 `LibraryBinaryDecompiled` 测试模块为 `.cjo`；命令没有消费模块 `languageVersionSettings`，进程也没有等待超时。
- `CompiledLibraryProvider` 的缓存只在当前 `TestServices` 内按模块名保存，不是可跨测试或 SDK job 复用的产物缓存。
- `LspMacroServerLinuxProbeTest` 直接启动 SDK 自带 `LSPMacroServer` 并加载该 SDK 的宏运行库，必须逐 SDK 验证。
- `RealProjectAnalysisTest` 标记了 `realProject`，对应任务设置 30 分钟超时并执行真实项目构建；JUnit tag 本身不等于排除规则。
- LLVM/JNI 集成由 native library 路径和开关启用，测试本身不需要为每个 Cangjie SDK 重复。
- 当前有多处内联诊断标记解析实现，包括 CFIR diagnostics diff、分析测试基类和 CJC golden verifier；版本规则需要统一模型，避免每个比较器各自解释语法。

## 目标 / 非目标

**目标：**

- CI 有明确且可独立重跑的前端、后端、中间件/集成测试组，并能在每组内继续拆分重任务。
- 普通仓库测试不与 SDK 版本做全量笛卡尔积。
- 只把依赖外部工具链、SDK 运行时、SDK 标准库或 SDK 二进制格式的测试放入多 SDK 流程。
- 一份 SDK 相关的诊断测试源文件可以在多个 SDK job 中运行，并依据该 job 的 CJC 版本对每条诊断表达期望区间。
- SDK 与外部子进程的使用可观测、可限时、可复现。

**非目标：**

- 不把 CJC/SDK 版本等同于仓库语言版本；本变更不删除或改写既有 `LANGUAGE_VERSION` 语义测试。
- 不让每个 PR 的每个 SDK 都运行整仓测试。
- 不把所有中间件或集成测试一概标成多 SDK：是否进入矩阵由实际 SDK 依赖决定。
- 不改变 CJC 诊断本身；本变更只改期望值的表示、执行范围与基础设施。

## 决策

### D1：按测试行为分类，不只按 Gradle 模块名分类

模块可同时包含纯 JVM 单测和外部 SDK 集成测试，不能仅用模块名决定是否进入 SDK 矩阵。总体领域定义如下：

| 领域 | 覆盖范围 | 子组建议 |
|---|---|---|
| 前端 | PSI、lexer/parser、编译器前端、resolve、CFIR、Analysis API、low-level analysis | 语法与 PSI；前端语义/CFIR；Analysis API 与 low-level API |
| 后端 | CFIR→CHIR、CHIR、代码生成、JVM backend、LLVM/JNI | IR 与序列化单测；JVM codegen；LLVM/JNI native integration |
| 中间件/集成 | 宏进程与宏服务器、LSP 协议、SDK 生成/读取的二进制与运行库集成 | 纯协议/模拟环境；SDK 宏 smoke；CJO/CJD 二进制兼容 |
| 真实项目验收 | 外部仓库 clone/build 后运行分析 | 独立慢速 compatibility suite；按项目 × SDK 拆 job，nightly 全受支持 SDK |

CFIR 归前端。`cfir:cfir-serialization` 的纯序列化单测可以只跑一次；只有依赖指定 SDK 编译或读取的真实 `.cjo`/sidecar 兼容性用例才进入 SDK 集成组。LLVM/JNI 共享库构建一次并作为 artifact 提供给后端组，不随 SDK 版本重复。

### D2：分域 CI 使用显式测试任务

CI 不再用一个根级 `./gradlew test` 代表所有组。工作流以领域 job 为入口，领域内子组按拥有者、运行时依赖和实测耗时定义。所有已识别的测试在本变更中迁移到明确组；新增测试通过测试文件元数据或 Kotlin `@SdkTestMetadata`/JUnit tag 进入已有 SDK suite，不改 Action workflow。新 Gradle 模块按领域层级自动归组，不能把整个模块作为 SDK 兼容性选择器。

完整工作流：

1. `frontend`：语法/PSI、前端/CFIR、analysis API 子任务，各自只跑一次；
2. `backend`：IR、JVM codegen、LLVM/JNI 子任务，各自只跑一次；
3. `middleware`：不依赖真实 SDK 的 mock/protocol 测试只跑一次；
4. `sdk-required`：运行需要 SDK 但不验证跨版本行为的测试；未固定版本时选择满足组件要求的最新支持 SDK，只运行一次，明确固定版本的回归走 pinned task；
5. `sdk-compatibility`：运行所有标为 `sdkCompatibility` 的当前测试，按 PR/nightly/release profile 为每个测试 suite 解析 SDK matrix；
6. `real-project`：完整外部项目构建/分析测试独立调度；nightly 按项目 × 全受支持 SDK 执行，PR 普通测试不触发，workflow_dispatch 可指定项目与 SDK profile。

触发策略决定本次运行哪些 suite；profile 决定每个已触发 suite 用哪些 SDK 版本。PR SDK 选择包含最低、最新受支持版本及版本化诊断规则所需的相邻边界版本；nightly/release 对 manifest 中所有兼容版本运行。profile 不裁剪 suite 内的测试集合。最低版本与支持版本由仓库 owner 明确维护，不从镜像目录自动推断。

### D2.1：把“需要 SDK”与“需要多 SDK”分成两个集合

安装 SDK 是多 SDK 测试的必要条件，但不是充分条件。测试需要真实 `cjc`、SDK 自带运行库/宏服务器/标准库或 SDK 二进制时，标记为 `sdkRequired`；断言受 CJC/SDK 版本影响、消费 SDK 生成的二进制，或明确验证跨版本产物兼容性的用例，还必须标记 `sdkCompatibility`。`sdkCompatibility` 必须同时属于 `sdkRequired`。仅需一次 SDK 验收的测试标记 `sdkRequired` 并声明 suite/组件；默认选择满足组件要求的最新支持 SDK。只有断言绑定特定历史 SDK 的黄金才声明 `TEST_PINNED_SDK` / `pinnedSdk` 并走 pinned task。两者都不得因为一个具体版本曾出现在 CI 中而变成所有版本运行的兼容矩阵。

| 范围 | 执行策略 | 当前例子 |
|---|---|---|
| SDK 无关 | 前端/后端/中间件普通任务，一次 | parser、PSI、普通 CFIR/Analysis API、`LANGUAGE_VERSION`、synthetic LLVM/JNI |
| 需要 SDK，但不要求跨版本兼容 | `sdkRequiredTest`，使用满足组件要求的最新支持 SDK 运行一次 | 将来新增的单 SDK 集成验收 |
| 需要 SDK，且回归固定在某一工具链版本 | pinned-version task，只装指定 SDK 一次 | 1.0.0 / 1.1.3 固定模块语料 |
| 需要跨 SDK 验证 | `sdkCompatibilityTest`，PR profile 选版本、nightly/release 覆盖全支持矩阵 | 所有实际 CJC `.cjo` 反编译用例、真实宏服务器及 LSP 宏集成、SDK sidecar 读取、带 `CJC_VERSION` 或 `SDK_VERSION` 轴的版本化诊断 |
| 慢速跨 SDK 验证 | 独立 `realProjectTest` workflow，nightly 对项目 × 全支持矩阵执行 | `RealProjectAnalysisTest` 中的三个外部项目 |

因此，CI 的普通任务排除 `sdkRequired` 与 `realProject`；`sdkRequiredTest` 只运行未固定且不要求多版本的 SDK 用例，pinned task 选择固定版本测试，SDK matrix 选择 `sdkCompatibility`，真实项目 workflow 选择 `sdkCompatibility + realProject`。本地 `test` 默认保留完整测试行为。

### D3：诊断期望使用每条诊断的版本区间

SDK/CJC 兼容性测试通过文件级版本轴指定期望依据，例如：

```cj
// DIAGNOSTIC_VERSION_AXIS: CJC_VERSION
<!DIAG_A@[1.0.0, 1.1.0)!>待测源码范围<!>
<!DIAG_B@[1.1.0, *)!>另一待测源码范围<!>
```

- `[lower, upper)` 表示下界包含、上界不包含；`*` 表示无界。
- 可表达版本开始后出现、版本开始后消失、只在两个版本之间出现及精确版本等规则。
- 标记解析器必须识别区间括号；`[1.0.5, 1.1.0)` 中的逗号属于版本区间，不能被现有的多诊断逗号分隔逻辑拆开。`=1.1.0`、`>=1.1.0`、`<1.1.0` 等比较可在解析后归一化为同一个区间模型。
- 不带区间的旧诊断标记保持所有版本均预期出现。
- 对当前 CJC 版本不在区间内的诊断，不加入期望集。比较器仍做精确集合比较，因此若实际诊断还存在，会作为 unexpected diagnostic 失败。
- 版本按 major/minor/patch 数值比较，禁止字符串字典序比较。版本后缀的解析/归一化由 SDK descriptor 统一负责。
- 若同一个源范围有多个不同区间的诊断，使用独立/嵌套标记，每条诊断各自带区间；避免一个大 `if` 块隐藏整组期望。
- `DIAGNOSTIC_VERSION_AXIS: CJC_VERSION` 明确区间依据。只有确实依赖 SDK 包组件（例如运行库或标准库布局）、且不能由 CJC 编译器版本代表时，才增加 `SDK_VERSION` 轴；同一测试文件不能隐式混用版本轴。
- `LANGUAGE_VERSION` 继续表示被测仓库前端的语言语义。两轴不可互相推断；若 CJC 不支持对应语言版本参数，测试必须记录该限制，不得假称外部编译器按该语言版本编译。

当前 `CfirInlineDiagnosticsDiff` 与其它比较器分别解析诊断标记。实现时引入一份通用的期望诊断语法/模型（诊断名、源码区间、可选版本轴和区间），各 verifier 只负责将实际诊断适配后进行比较。解析错误、未知版本轴、非法/倒置区间、无法解析的 CJC 版本均 fail-fast。

### D4：SDK 版本和 SDK 产物身份显式化

- CI 将清单中的预期 SDK 版本传给安装 action 和 Gradle 测试上下文。
- 测试框架通过选定 `CANGJIE_HOME` 取得实际 `cjc --version`，并校验它与 matrix 版本/允许的版本映射匹配；日志记录 SDK 路径、CJC 版本、标准库/sidecar 路径。
- SDK action 缓存原始归档；无论缓存命中还是下载，解压前都按 manifest SHA-256 校验归档内容，再验证 CJC identity 和声明组件。`main-tests`、发布测试入口与真实项目 workflow 的手动触发均可通过 `sdkCacheEnabled=false` 绕过 SDK 缓存排障。
- CI 中 `CANGJIE_HOME` 缺失或不匹配时直接失败，禁止静默扫描 runner 的用户目录选一个 SDK。本地开发是否保留回退由实现决定，但必须打印解析出的工具链身份。
- `CjcTestModuleCompiler` 的语言版本传递只在该外部 CJC 能力已验证时启用；CJC 版本区间期望本身不改变分析器的 `LanguageVersionSettings`。

### D5：进程超时和编译缓存是超时治理的一部分

- `util` 中的 `BoundedProcessRunner` 并行收集 stdout/stderr，使用可配置的有限等待时间，并在超时/中断时有界销毁进程树；SDK 测试 wrapper、宏包编译和真实项目的 `cjpm` 共用此实现。
- SDK `LSPMacroServer` 必须保留协议管道和平台专用进程启动方式，不能合并协议 stdout；真实连接的 send/receive 有可配置 deadline，默认 300 秒，超时会终止并关闭对应 server。Windows 使用 Job 清理子进程，协议 stderr 由独立 reader 收集，退出观察器在 daemon 线程中等待进程结束。
- 超时报告包含命令、等待上限、SDK/CJC 身份（可用时）及有界输出尾部；单次 CJC 默认 timeout 为 300 秒。
- `.cjo` 缓存键包含编译器身份/版本、平台、源码摘要、依赖摘要、语言版本（若确实传给 CJC）、编译参数和标准库/SDK 身份；不允许仅按模块名复用。
- 缓存命中仍验证输出完整性，失败或 SDK 版本不匹配时不得复用。

### D6：发布 workflow 复用 CI 测试入口

发布流程不各自运行无分组的整仓 test。PR 的快速测试由 `main-tests` 执行一次；`publish-preview` 是其下游 job，必须等待整个测试 workflow 和提交信息校验都成功，并且只允许同仓库 PR 调用。`publish-preview.yml` 只调用 GitHub Packages 发布流程，不执行测试。LSP 预览分发包在独立的测试后 job 构建，不作为发布 job 的步骤。`publish-dev` 与 `release-please` 按各自发布规则消费共享测试策略。测试范围和 SDK 版本策略只能由统一 workflow/task profile 定义。

## 测试范围判定

| 用例/类别 | 是否多 SDK | 计划位置 |
|---|---|---|
| 普通 parser、CFIR、Analysis API 与 `LANGUAGE_VERSION` 测试 | 否 | 前端任务，一次 |
| 所有实际由 `CjcTestModuleCompiler` 生成 `.cjo` 的 `LibraryBinaryDecompiled` fixtures（当前 18 个） | 是，PR 最低/最新 profile / nightly 全支持版本；不按覆盖相似度任意删 fixture | SDK compatibility |
| `cfir/analysis-tests/testData/macro/**`（约 260 个 fixture，LightTree 与 PSI 两个生成套件） | 需要真实 `cjc`、stdlib、宏服务器和宏运行库；同一 fixture 集不声明版本分叉 | `macro-lsp` 的 `sdkRequired`，在最新具备全部组件的 SDK 上运行一次。每个选定 SDK 的 CJC/宏服务器兼容边界由独立 LSP 宏 smoke 与协议套件覆盖，避免把整个 CFIR 诊断语料复制进多 SDK 矩阵 |
| `LspMacroServerLinuxProbeTest`、`LspMacroExpansionRealEngineTest`、`LspMacroExpansionProtocolIntegrationTest` | 是；全部真实 SDK 宏用例均进入兼容性任务，按 PR/nightly profile 选 SDK | middleware SDK compatibility |
| 真实 SDK `.cj.d` / CJD sidecar 分支 | 是；根据 manifest 的 `cjd-sidecars` 能力，对每个具备该组件的支持 SDK 执行。当前已验证的 1.1.5 与 1.2.0 SDK 包均没有 `.cj.d` 文件，故不声明该能力；PR matrix 显示 CJD suite 暂无可运行 SDK，且不安装工具链。`SdkComponentCapabilityTest` 在实际运行的 CJO SDK 版本中校验能力声明与归档内容一致 | CJD compatibility suite；当前无正向 SDK 样本 |
| `RealProjectAnalysisTest` | 是；与 PR 快速测试分开，nightly 覆盖所有支持 SDK，手动运行可指定项目和 profile | 独立 real-project workflow/job，按 project × SDK 矩阵拆分 |
| 固定 1.0.0 / 1.1.3 SDK modules 语料 | 否；固定版本回归只运行 descriptor 指定的那一个 SDK | pinned SDK task |
| LLVM/JNI synthetic API 集成 | 否 | backend/native 一次 |
| 当前禁用的官方 LLT 一致性测试 | 当前 Disabled 用例不执行；如果将其启用，按同一 `sdkCompatibility` 标记和 profile 进入矩阵，不新增另一套机制 | CFIR SDK diagnostics suite |

### 源码审查得到的具体归类

下表按测试实际运行时依赖归类。“多 SDK”表示同一测试输入在选定的多个受支持 CJC/SDK 下运行；它不表示整个 Gradle 模块进入矩阵。

| 用例 / 数据 | 当前行为与依赖 | 多 SDK 结论 |
|---|---|---|
| `macro/macro-process/.../LspMacroServerLinuxProbeTest.kt` | 直接从 `CANGJIE_HOME` 启动 SDK 自带 `LSPMacroServer`，再加载同一 SDK 的 `libcangjie-std-deriving.so` | **每个选定 SDK 运行轻量 smoke**；这是 SDK 自带服务/运行库组合的直接兼容性边界；协议 I/O 超时会终止 server |
| `lsp/.../LspMacroExpansionRealEngineTest.kt` | 真实 `cjc --compile-macro` + SDK `LSPMacroServer` + 仓库前端引擎 | **每个选定 SDK 运行一个宏编译/展开 smoke**；宏编译和协议请求均有独立 timeout |
| `lsp/.../LspMacroExpansionProtocolIntegrationTest.kt` | 真实 CJC 与 SDK 宏服务器；包含多个协议场景 | **所有协议测试均标记 `sdkCompatibility`**，与宏 smoke 一样随 PR/nightly profile 运行；不能把 SDK 宏协议只验证在单一版本 |
| `LibraryBinaryDecompiled` 测试语料 | 18 个 `.cj` 输入：analysis-api-cfir 15 个、low-level-api-cfir 2 个、analysis-api-standalone 1 个；三处均经 `CjcTestModuleCompiler` 调用真实 CJC 生成 `.cjo` | **18 个全部迁入 SDK binary compatibility suite**。文件级标签进入生成方法；正向 suite task 必须至少发现一个用例 |
| `CjdBinaryAnnotationIntegrationTest`、`CjdSdkDeclarationBoundaryAuditTest`、`CjdSidecarParserTest`、`CjdSidecarAvailabilityDiagnosticTest` 的真实 SDK 分支 | 通过 `CANGJIE_CJD_SDK_DIR` 读取真实 `.cj.d`；归档安装日志验证 1.1.5 和 1.2.0 均不含 `.cj.d`，原 manifest 能力声明错误 | 保留 CJD compatibility 元数据；移除错误能力声明。若当前无候选 SDK，resolver 输出清晰的 `execute: false` 空操作行，workflow 不安装 SDK、不运行测试。CJO compatibility 中的 `SdkComponentCapabilityTest` 验证实际执行版本的声明与 sidecar 文件一致；未来归档确实提供 sidecar 时，正向 suite 自动恢复，并以 checked-in corpus/语义 contract 校验内容 |
| `RealProjectAnalysisTest` | 对 `projects.properties` 中 3 个外部项目执行 clone、`cjpm clean/build` 和 CFIR 分析；task 有 30 分钟 timeout，单项目 clean/build 上限分别 5/20 分钟 | **属于慢速 SDK compatibility 验收**；三个项目拆为独立 selector，nightly 按项目 × 全支持 SDK 矩阵运行，每个项目独立 timeout 和 artifact。迁移时为测试补 `sdkCompatibility` 元数据；现有 `@Tag("realProject")` 本身不能代表该标签 |
| `RealSdkDecompiledSignatureTest` | 固定 SDK 模块测试曾使用 Windows 路径回退 | **固定 1.1.3 语料的一次性 pinned 回归**，不是动态多 SDK 测试。现通过 descriptor 获取固定 SDK，缺失组件时失败 |
| `CjoSdkDeserializationIntegrationTest` | 主要用 checked-in CJO fixtures；另有本机 Cangjie 1.0.0 modules 的诊断用例，通过 `CANGJIE_100_MODULES` 或 Windows 路径取数据 | checked-in fixtures **一次运行**；旧 SDK 用例迁移到固定 1.0.0 manifest entry，不再靠本机路径或 opt-in assumption |
| `CjcLlTTest`、`CjcLlTArraylit5ErrorTest` | 使用外部 CJC 对 LLT 目录做诊断一致性；类上有 `@Disabled` | **当前不执行，不是当前 120 分钟的耗时来源**。启用后按新的 `CJC_VERSION` 期望标记进入多 SDK；启用前先选 LLT 子集并配置有限 CJC 进程 |
| LLVM/JNI integration | 使用构造的 CHIR/LLVM API 与 native library，不调用仓库 SDK 的 `cjc` | **构建 native artifact 一次、测试一次**；不纳入 Cangjie SDK matrix |

完整 `.cjo` 多 SDK fixture inventory 当前为 18 个输入；新增同类 fixture 通过相同标签机制自动进入任务：

- `analysis/analysis-api-cfir/testData/ideDecompiledReferences/`：`decompiledTypeAliasReference.cj`、`decompiledLibraryAliasSignature.cj`。
- `analysis/analysis-api-cfir/testData/diagnostics/`：`staticMembersStubs.cj`、`decompiledLibraryTypeMatrix.cj`、`decompiledLibraryExtendSupertypeMember.cj`、`decompiledLibraryAliasUseSites.cj`、`decompiledLibraryAliasNonexhaustiveMatch.cj`、`decompiledLibraryAliasExtendMembers.cj`、`decompiledCrossPackageAliasTransitive.cj`、`decompiledCrossPackageAlias.cj`、`arraySizeStubsLibraryExtend.cj`。
- `analysis/analysis-api-cfir/testData/compiledSymbolUnavailable/compiledDeclarationUnavailable.cj`。
- `analysis/low-level-api-cfir/testData/decompiledLibraries/`：`decompiledTypeAliasReference.cj`、`decompiledCPointerSignature.cj`。
- `analysis/analysis-api-standalone/testData/decompiledExtend/`：`extendMemberInDecompiledLibrary.cj`。

standalone 路径也进入 `CjTestModuleStructureFactory` 的 `LibraryBinaryDecompiled` 分支，并调用 `CompiledLibraryProvider`/`CjcTestModuleCompiler`，因此必须计入 18 个 SDK 输入。标签应落在每个 fixture 及其生成方法上，不应靠包含整个 generated class 或整个 analysis 模块来替代。

普通 `LANGUAGE_VERSION` / feature gate、PSI、仓库内 CFIR 分析、Analysis API 测试，以及仅用 fake SDK 路径测试 resolver/launcher 行为的用例，均不需要多个安装 SDK。注释中引用某个 CJC 版本或对比官方诊断不等于测试运行时调用 CJC；是否进矩阵以运行时依赖为准。

### Gradle 的选择机制

JUnit 5 生成器已有 `TestEntityModel.tags`，并会在生成类/方法上输出 `@Tag`；数据目录可通过 `_tags.txt` 标记整个子树。`extractTagsFromTestFile()` 现已解析文件头的 suite、tags、components 和 pinned SDK 指令，并把选择标签传到对应生成方法。直接 Kotlin 用例使用 `@SdkTestMetadata` 和方法/类级 JUnit tags。根聚合器按项目层级自动将测试映射到 frontend、backend 子组和 middleware；在已有领域下新增模块不需改模块 allowlist，SDK suite 的项目选择则直接从源元数据生成。

- 定义仓库级 `sdk-test-suites.yml` 注册表，每个 suite 声明 Gradle task、必需 SDK components、触发策略（PR/nightly/manual）、SDK profile、timeout 和 artifact 名称。生成式测试输入声明 `// TEST_SDK_SUITE: cjo-binary`、`// TEST_TAGS: sdkRequired sdkCompatibility` 与 `// TEST_SDK_COMPONENTS: cjc stdlib`；suite 注册表映射测试到 `.cjo`、macro/LSP、CJD 或 real-project 任务及能力约束。测试声明的组件必须被 suite 覆盖；需要不同组件组合的用例属于不同 suite，避免 CJD job 意外运行 macro 用例。
- 直接 Kotlin 用例使用 `@SdkTestMetadata(suite = ..., components = ...)` 并用 JUnit tag/category 声明执行范围。JUnit 5 生成器的 `extractTagsFromTestFile()` 解析文件级元数据并在测试方法上生成 `@Tag`；JUnit 4 用 `@Category`、独立测试类或 inventory 提供的精确 class filter。混合类按方法标记；无法方法级选择时拆分类。`CJC_VERSION` / `SDK_VERSION` 诊断轴自动要求 compatibility scope 和明确 suite。
- 根级 Gradle orchestration 提供普通 CI profile、`sdkRequiredTest`、按 suite 选择的 `sdkCompatibilityTest`、pinned task 和 `realProjectTest`；JUnit 5 通过 tag expression 做正向筛选，SDK task 需在 XML 报告中至少发现一条用例。本地 `test` 未设置 CI profile 时保持全量语义。
- 已注册 suite 后续新增测试只需增加 fixture 元数据或 `@SdkTestMetadata`，Gradle resolver 自动从元数据生成需要的项目集合，不维护重复模块白名单。新增 suite 修改 suite 注册表与测试元数据即可复用共享 Action matrix，不改 workflow YAML。
- SDK 路径和 CJC 调用通过 `SdkToolchainIdentity`/`SdkProcessRunner` 解析；身份日志记录 SDK/CJC 版本、路径、包、SHA-256 与组件。`sdkTestInventory` 合并生成测试的 `TestMetadata`、Kotlin `@SdkTestMetadata` 和标签，输出 test ID、源文件、fixture、组件与 suite；静态扫描未声明 SDK 依赖的测试源码，阻止已知的 `CANGJIE_HOME`、CJD 路径和 CJC runner 访问漏标。
- `sdkTestInventory` 先运行项目注册的 test-generator task，再验证 generated Java `TestMetadata`/JUnit tags 与 SDK fixture metadata 一致；手写 Kotlin 测试则通过 `@SdkTestMetadata`、JUnit tags、test-data 根目录和方法名映射到 fixture/test ID。它还检查未分类 SDK 源码访问。它与 matrix preparation 分离：前者生成并核对 test inventory，后者只解析源码 metadata 和 manifest。
- `resolveSdkTestMatrix` 只读取 manifest、suite 注册表和源 fixture 版本规则；不得安装 SDK、编译或运行 tests。它为 Actions prepare job 输出 JSON，entry 包含 `suiteId`、registry 对应的 Gradle task、required components、SDK package/checksum 及 SDK/CJC identity。`CJC_VERSION` 阈值通过 manifest 中每个 SDK 对应的实际 CJC 版本映射选择边界；`SDK_VERSION` 阈值直接按 SDK release 版本选择边界。新增阈值时自动加入两侧最近可用 SDK，不存在边界时指出 fixture、axis 和不可覆盖版本并 fail-fast。未注册 suite 或 task 缺失时在生成 matrix 前失败。

### GitHub Actions 的版本选择与任务调用

- 维护两个 manifest section：`supportedSdks` 是 compatibility matrix 版本，字段含 SDK release、package、SHA-256、实际 CJC 版本映射、平台与组件能力；`pinnedRegressions` 保存 1.0.0/1.1.3 等固定黄金要求的 package、SHA-256、CJC 映射和生命周期状态，即使它们不再属于支持矩阵也能可复现安装。action cache key 必须包含 package SHA；cache hit 后仍验证实际 SDK/CJC identity 和组件布局。
- `prepare_sdk_matrix` 是显式 Actions job：checkout、JDK/Gradle setup、调用不安装 SDK/不编译测试的 `resolveSdkTestMatrix`，将 suite/version JSON 作为 job output。之后的 compatibility jobs 通过 `needs.prepare_sdk_matrix.outputs...` 建 matrix；任务不能在已启动的 matrix job 内才尝试生成自己的 matrix。
- PR matrix 包含最低/最新支持 SDK 及每条诊断阈值附近最近的 SDK；CJC 轴按 SDK→实际 CJC 映射选取，SDK 轴按 SDK release 选取。nightly/release 对注册表中全部兼容 SDK 执行。每个 matrix entry 携带 suite required components，仅与 suite 能力匹配的 SDK 进入该 suite。
- `setup-cangjie-sdk` 使用 manifest 的精确 package 与固定 SHA-256，cache key 纳入该 SHA；cache hit 和新安装后都校验 `cjc --version`、SDK release identity 与所有声明的组件。
- `frontend`、`backend`、`middleware` 普通 job 不安装 SDK，也不运行根级全量 `test`；各组使用对应 Gradle profile，并排除 `sdkRequired`/`realProject`。LLVM/JNI artifact 构建一次。
- `sdk-required` 对每个有单次 SDK 用例的 suite 选择满足组件要求的最新支持 SDK，只执行 `sdkRequired` 且不带 `sdkCompatibility` / pinned / real-project 标签的测试；固定 1.0.0/1.1.3 modules 回归由 pinned job 执行。无单次 SDK 用例时 workflow 使用空操作 matrix 行，不安装 SDK。
- `sdk-compatibility` 按 suite + SDK matrix 运行所有 `sdkCompatibility` 测试：CJC `.cjo`、真实宏/LSP、CJD sidecar 与版本区间 diagnostics。当前没有声明 CJD 能力的归档时，CJD suite 输出可见的 no-op matrix 行，所有安装和测试步骤都跳过；resolver 只允许注册表显式声明可空 suite。Action 将 matrix entry 的 `suiteId` 交给根级 suite 入口，后者只执行注册表解析出的 Gradle task；各 suite 可有独立 job timeout 与并行度，但选择机制共用同一 descriptor、标签与 matrix resolver。
- `real-project` 使用独立慢任务 workflow，选择 `sdkCompatibility + realProject`，matrix 为 `projectId × SDK version`。三个外部项目分别拥有 Gradle selector、timeout 与结果 artifact；nightly 覆盖所有支持 SDK，manual profile 可指定版本和项目。迁移时在当前只有 `@Tag("realProject")` 的测试上补齐 SDK compatibility metadata；不能依赖 assume skip。
- `main-tests`、`publish-preview`、`publish-dev`、`release-please` 调用共享 workflow/task profiles。发布 workflow 不能重新引入未筛选的 `./gradlew test`。

### 当前 workflow 的重复与遗漏

- `main-tests.yml` 为每个动态发现的 SDK 安装工具链，然后执行整仓 `./gradlew test`；因此普通测试、`LibraryBinaryDecompiled` 外部编译、宏 SDK 用例及真实项目测试都会被放进每个 SDK job。
- 主 workflow 没有配置 `CANGJIE_CJD_SDK_DIR`，CJD 真实语料分支跳过；也没有 `CANGJIE_MODULES_113` / `CANGJIE_100_MODULES`，固定 SDK modules 的测试在 Linux runner 上跳过。
- `publish-preview.yml`、`publish-dev.yml` 与 `release-please.yml` 也调用根级 `./gradlew test`，但这些 job 没有安装 Cangjie SDK。真实 SDK 测试必须从普通测试入口分离，避免依赖本机 SDK 搜索回退或出现环境不一致。
- `LspMacroExpansionRealEngineTest` 和 protocol integration test 中的宏编译直接 `readText()` 后 `waitFor()`，没有进程超时；除 `CjcTestModuleCompiler` 外，这两条 CJC 调用也要纳入子进程 timeout 改造。

## 风险 / 权衡

- **测试归类遗漏**：混合模块中的 SDK 用例可能仍落入普通任务。迁移前需要生成完整测试清单，并验证每条用例只出现在预期任务中。
- **版本期望过度放宽**：区间外期望为空必须继续由精确比较器捕获意外诊断；禁止将条件不匹配解释成跳过整个测试。
- **SDK 版本和 CJC 版本不一致**：使用显式映射并校验实际版本，不能默认目录名即编译器版本。
- **拆任务后重复配置成本**：Gradle 配置和依赖准备可能重复；用 Actions cache 与共享构建 artifact 控制，但不通过重新合并所有测试来规避分组。
- **超时数字未测量**：实施中采集完整 suite 基线，再给每个 job 配置独立超时；不在没有耗时证据时承诺任意固定分钟数。
