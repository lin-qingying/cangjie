# CJMP 精简实施方案与收口清单

> 生效日期：`2026-12-07`｜替代并收口原 70 项审查方案（[cjmp-framework-review-and-fix-plan-20260928.md](cjmp-framework-review-and-fix-plan-20260928.md)）、P0–P10 阶段门、SOURCE S0–S7 交付链与三代理编排流程。原 2026-09-23 架构与核心裁决参考 [cjmp-implementation-plan-20260923.md](cjmp-implementation-plan-20260923.md)。

## 1. 当前产品目标与硬边界

本仓库当前核心产品目标是 **IDE / LSP 的仓颉前端分析与现有 `.cjo` 文件消费**，以及 **CJMP（`common`/`specific`）前端核心语义**。

以下工作**已正式移出本计划**，不再占用日常开发与验证时间：

1. **SOURCE S0–S7 剩余交付链**：停止推进 33 节点官方 `DesugarAfterTypeCheck` 规范降糖矩阵、全量 CJO 正文写出器/编码器、预绑定默认参数 helper 合成与三阶段 CLI 写出闭环（原 2026-09-23 方案 `D7` 已明确不做物理表达式克隆）。PR #20 中已落地的通用前端与 CJO 读取修复照常保留并合入，但不再继续扩展剩余 S1–S7 矩阵。
2. **`R5` / 通用 CFA / DFA / PCLA / OBL / 宏解析器版本化扩张**：不属于原 CJMP 70 项，不再以 CJMP 名义扩展全编译器前端语义；如 IDE/LLT 遇到具体 bug，按普通 issue 独立处理。
3. **CLI 写出行为与全部后端范围**：跳过 CHIR 后端转换、LLVM/JVM 代码生成、链接、运行及 CLI 两段写出验收。
4. **`P0` 全 49 个历史预发布版本考古**：不再追逐磁盘上不存在二进制的历史 `alpha`/`beta` tag；语言版本兼容只以 CI 实际覆盖的稳定 SDK（如 `1.0.x`、`1.1.3`、`1.2.1`）为准。
5. **`P10` 幽灵收口门与旧流程**：废除缺失的 `20260928-cjmp-final-full-v10` 快照逐 key 比对、存量 14 万条历史文件 `ktlint` 阻塞、三代理 L0/L1/L2 四角色审批流（`cjmp-three-agent-*`）、逐 SHA 冻结窗口复验与向 Git 提交 `validation/` 日志/XML/zip/SHA 证据的做法。

## 2. 新推进与验证纪律

- **小 PR 独立合入**：每项剩余任务单独开 PR，绿 CI 即合入 `main`，不再把几十项改动堆进一个长期不合入的超长 Draft PR。
- **禁止提交运行产物到 Git**：`/validation/` 已加入 `.gitignore`。测试日志、JUnit XML、`evidence.zip`、`ktlint-report.txt`、`SHA256SUMS` 不得提交进仓库；GitHub Actions 运行记录与 artifact 是唯一留痕。
- **三步轻量验证**：
  1. 开发期允许 Gradle 缓存，只跑直接相关的单测；
  2. 提交前跑受影响模块与下游编译（`compileKotlin` / `assemble`）及本次改动文件的 `ktlint`；
  3. 跨模块与多 SDK 回归交给 GitHub Actions CI。
- **永久关闭原则**：代码落地 + 新增针对性单测通过 + PR 相关前端/LL/序列化 CI 绿即**永久关闭**；后续回归由自动化 CI 兜底，**绝不**因 HEAD SHA 变化而将已关闭项倒退回 `OPEN`。
- **按风险分级审查**：仅涉及 `resolve`/`providers`/跨模块公共接口架构变更时对照 Kotlin K2 与官方源码复核；常规缺陷修复、测试/编译修复直接编码验证。
- **GitHub Actions 常规质量门**：测试分组之外独立执行维护文档、模块目录、CI 模块分组及四个 Analysis API 的只读 API 基线检查；Analysis API 的覆盖率阈值与其测试在同一次 Gradle 调用中验证。汇总门必须包含 CJMP 专项与上述检查，失败、取消或未执行不能作为合入成功。API 基线只允许显式生成更新，检查任务不得先覆盖基线。此项恢复的是 Actions 检查流程，不恢复旧审批和逐 SHA 复验流程。

## 3. 原 70 项审查条目最终处置（70 项已收口）

### 3.1 正式关闭 / 退场（70 项）

`C4` / `E7` 随 PR #30 合入 `9288395f0` 正式关闭；原 70 项均已收口，后续具体测试回归独立修复，不重新打开已关闭条目。

| 分组 | 条目 ID | 数量 | 关闭依据 |
| --- | --- | ---: | --- |
| 历史已 `1/1` 闭环 | `A1–A3`, `B1`, `C1–C2`, `C5`, `D1–D4`, `D6–D9`, `E1–E5`, `E10–E11`, `E13–E14`, `F1–F3`, `F5–F8`, `G2`, `G4`, `G6–G9`, `H2–H5`, `H7–H8`, `H11–H12`, `H14`, `I1–I6`, `J1` | 53 | 2026-10 已落地并通过对应测试；废除“每次换 SHA 逐项复验”，由常规 CI 负责回归。 |
| 剥离 SOURCE 写侧附项后关闭 | `H1`, `H9`, `H10`, `H13` | 4 | 原审查条目均已于 2026-10 闭环；读侧默认上界/FullId、compiled operator 名称与 `Position.pkgId` 已在 PR #20 完成并复验；CJO 正文全量写出附项移出本计划。 |
| 剥离后端/CLI/多 alpha 后关闭 | `H6` | 1 | CJO 读取格式版本与 common 输入门已在 PR #20 落地；CHIR/LLVM 后端与 CLI 写出不纳入。 |
| 核心已落地或非 CJMP 扩张 | `D5`, `E12`, `G3` | 3 | `D5` 声明级 override 已合入（`050e7ee99`）且属通用重构；`E12` 分层调度已落地；`G3` standalone（`a35c5d7a`）与 LSP（`800343b7`）文件归属均已修复并通过定向测试。 |
| 合并视图已落地（仅留 10 分钟快速核查） | `C3` | 1 | 2026-10 已改为消费合并成员图（194/194）；彻底剥离 11-13 附加的 `CheckFunctionLinkage`/SOURCE 扩张，仅在下节快速确认无真实 CJMP 重定义残留。 |
| 阶段二已合入 | `G5` | 1 | PR #23 已合入 `b4ddfbfe1`：共享成员作用域配置、LL `This`/类体遮蔽测试和相关 CJMP/稳定 SDK/质量 CI 均已通过。 |
| 阶段二模块图已合入 | `G1` | 1 | PR #26 已合入 `c99c273d2`：平台模块角色快照、standalone/LSP refinement 图和多模块集成测试已通过相关 CJMP、稳定 SDK 与质量 CI。 |
| 阶段二核心语义已合入 | `E8`, `E9`, `F4` | 3 | PR #28 已合入 `c7ee9e09c`：已存储的外层类型参数映射、按签名的 private extend 判重、逻辑模块同一性均有正反例，相关 CJMP、稳定 SDK 与质量 CI 已通过。 |
| 有界代码核查关闭 | `E6` | 1 | `HasDefault` 共享判据已包含有效 `SPECIFIC` 豁免；已有 parser 正反例覆盖函数、属性和清除有效 specific 角色的接口变量，未发现代码缺口。 |
| 阶段二最终作用域与稳定版本收口 | `C4`, `E7` | 2 | PR #30：body 查询与 raw precollected 统一由 `CfirCjmpActualizingScope` 实际化；稳定 1.2.0/1.2.1 进入正式语言版本目录，显式 1.2.1 使用完整禁止集并有 LL 的 CJMP/CFFI 独立双诊断。默认前端仍为已交付的 1.1.3；parser 与普通测试配置统一消费同一 settings owner，SDK 运行版本不隐式升级源码语义。相关单测、受影响/下游编译及改动行 ktlint 通过，相关 CI 绿并合入后永久关闭。 |

### 3.2 唯一任务清单（无剩余活跃项）

#### 阶段一：PR #20 止血收口并合入 `main`

- [x] 将 `CfirForwardInitializationSourceLifecycleTest` 依赖的 21 个测试夹具从 `validation/` 迁入 `compiler/frontend/testData/forward-initialization/native/`。
- [x] 清理 PR #20 与仓库中的 `validation/` 追踪产物、65 个过时 `docs/cjmp*` 过程条目（含 3 个证据目录），并将 `/validation/` 加入 `.gitignore`。
- [x] 修复 PR #20 编译阻塞与 `ktlint`：
  - 已修复 `:code-insight:highlighting`、`:lsp`、`:analysis:decompiled:decompiler-to-psi`、`:cfir:analysis-tests` 5 处编译错误（`CodeQL` 已转绿）；
  - 已修复 `FrontendMacroConstructionExecutionTest`、`CjmpTwoPhaseCompilationTest`、`ArraySizeStubsLibraryExtendTest`、`AnalysisApiCfirDiagnosticsTest.decompiledLibraryAliasUseSites`（7 项 SDK 兼容/钉扎测试全部转绿）；
  - 已清理全 PR 846 个变动 Kotlin 文件的改动行 `ktlint` 违规至 0，并修复 `check_ktlint_diff.py` 多行解析问题。
- [x] PR #20 已合入 `main`（`e86f3e35d`）；后续按阶段二的有界任务推进。

#### 阶段二：剩余有界小任务（合入 PR #20 后逐项独立小 PR 推进）

| 优先级 | ID | 唯一保留范围（严格有界） | 完成标准 |
| --- | --- | --- | --- |
| 1 | **`G5`（已关闭）** | `LLCfirTypeLazyResolver` 复用 `CfirTypeResolveTransformer` 共享成员作用域配置，删除手抄 `buildConfiguration` 副本与 `ClassId` 反查，修复 LL 下 `This` 返回类型与类体遮蔽。 | 已满足完成标准并合入 PR #23（`b4ddfbfe1`），不因后续 HEAD 变化重新验收。 |
| 2 | **`G1`（已关闭）** | 生产 LL 会话从 `CaModule` 获取 CJMP 角色，在 standalone / LSP provider 接入 `dependsOn` 边（不含 CLI/宏/constructor 泛化扩张）。 | 已满足完成标准并合入 PR #26（`c99c273d2`），不因后续 HEAD 变化重新验收。 |
| 3 | **`E8` + `E9` + `F4`（已关闭）** | 三个小型 Core CJMP 修复：泛型约束消费已存储的外层类型参数映射；private extend 成员复用 `CfirRedeclarationPresenter` 按签名判重；模块同一性使用 `CfirModuleData` 判等。 | 已满足完成标准并合入 PR #28（`c7ee9e09c`），不因后续 HEAD 变化重新验收。 |
| 4 | **`C4`（PR #30 合入后关闭）** | 删除直接名字查询和成员 tower 的散落后置过滤，统一使用 body callable 查询视图；raw precollected 在 export/expected-return 前消费同一实际化算法。普通函数值 adapter、声明 precheck 与 extend 结构归并保留原有职责。 | 顶层 typed/inferred/postponed 函数值、typed/postponed 成员函数值、保留不同签名 overload 与真实歧义、raw precollected 的原 scope/provenance、partial signature、访问错误与 operator 输入测试均通过；相关 CI 绿并合入后永久关闭。 |
| 5 | **快速核查 `C3` / `E6` / `E7`（PR #30 合入后全部关闭）** | `C3` 消费 `CJMP_FINAL` 的 merged 声明与 owner 图，保留原关闭计数；`E6` 共享 `HasDefault` 先判断有效 `SPECIFIC`，已关闭；`E7` 的统一注解策略与独立 checker 无缺口，稳定 1.2.1 语言身份缺失已修复，版本禁止集与 LL 双诊断有定向测试。 | 有界核查完成；E7 随 PR #30 合入关闭，不追加 SOURCE、后端或历史 SDK 工作。 |

## 4. 保留的历史设计与架构参考文档

日常开发无需再维护以下文档，仅作架构背景只读查阅（其余历史接续日志、三代理文档与验证归档仍完整保留在 Git 提交 `4720227d1` 历史中）：

- [CJMP 原实施方案（2026-09-23）](cjmp-implementation-plan-20260923.md)
- [CJMP 框架级审查与修复计划（2026-09-28，已归档）](cjmp-framework-review-and-fix-plan-20260928.md)
- [不可变发布迁移设计](cjmp-immutable-publication-migration-20261002.md)
- [共享解析声明流设计](cjmp-shared-parsing-declaration-flow-design-20261005.md)
- [构造元数据生命周期设计](cjmp-construction-metadata-lifecycle-design-20261006.md)
- [主构造完成设计](cjmp-primary-constructor-completion-design-20261006.md)
- [宏片段 owner 上下文设计](cjmp-macro-fragment-owner-context-20261006.md)

## 5. 独立测试回归修复

原 69 次失败执行中的共享测试会话、构造依赖发布、CJO 依赖上下文和 PSI 换行问题已随 PR #33 合入
`631422cf9`，对应 28 次失败已修复。781 条相关测试记录无失败（5 条原有跳过），相关前端及质量 CI
通过；Analysis API 门的 6 条 Command SDK 用例和 1 条多 common 父类配对失败在该修复基线中已存在。

其余 41 次按独立回归继续修复：35 次诊断比较、2 次 String 循环类型比较，以及 4 次 Frozen Types。
诊断修复统一消费正式 const、函数推断、构造器和访问目标产品；private package 场景迁入 parser，
APILevel 使用真实源码 level 正反例。Frozen Types 迁为两份固定官方 CJO 的两种读取顺序，保留完整类型
角色、正文和有序边验证，不恢复 SOURCE 写出链。当前 41 次修复已全部通过本地验证。
static 上下文在持久化 storage 中保留真实 this owner / 类型，不加入 runtime tower；类型与符号
复用同一选择入口，`this.sp` 与 `this.p` 分别由成员形态和 static 合法性规则诊断。新增四种
class-like / lambda 产品和快照分离测试，同时验证 static initializer。统一验证共 155 条记录，
137 项通过、18 项既有跳过、0 失败；Analysis API / standalone / LSP 下游编译和改动行 ktlint
通过。该组已随 PR #34 合入 `5b553d085`；完整诊断 CI 共 2475 条记录，0 失败、563 条跳过。
原 69 次失败已全部覆盖，不重新打开原 70 项。

扩大验证发现 lambda 再推断的模式树恢复回归：根引用与子槽拆开恢复会临时形成跨 owner
binding。共享快照现将结构槽、根槽及反向 owner 作为同一事务恢复，验证整组树后才发布 owner；
外部 owner、共享节点或环导致的拒绝保持进入事务时的图。LL 的类型和正文恢复复用同一入口，
保留原始 pattern 与 binding 身份及原 `UNREACHABLE_PATTERN` 诊断。直接 static/abstract 测试
同步使用完整声明范围，语义期望不变。

独立修复 PSI / LightTree 的括号类型诊断差异：两种定位实现沿透明括号链选择真实类型名，
Specific resolver 将传播错误的 source 归到内层引用，外层 delegated 原型完整保留。
定向测试同时检查 raw 类型范围、TYPES 错误来源、原型身份和实际诊断数量，覆盖多层括号、
限定名称、复合类型边界及合法泛型实参；原 LLT fixture 的语义期望保持不变。
23 条相关测试记录无失败，Analysis API / standalone / LSP 下游编译和改动行 ktlint 通过；
该项已随 PR #36 合入 `748cc2bb9`：完整诊断 2481 条记录无失败；remaining 两前端均为 74 次
失败，失败集合与消息一致，原括号类型差项已消除，不扩展原 70 项。

继续修复 remaining 的 74 个共同失败方法，两前端分别验证。已完成全部方法的官方语义调查，
首组处理 11 个方法：共享 metadata 目录规则固定生成测试的目录域，拒绝系统同名目录和越界路径；
导入检查保留解析后包限定符的词法名称及真实 class target；四份固定官方 CJO 补齐库读取输入，
保留零参/命名参数重载、跨包、默认实现与类型错误负例。198 条相关记录无失败、无跳过，
原 11 个方法两前端共 22 次执行均通过；余下 63 个方法继续按共享语义入口推进。

2026-12-12 按 CI 的六个失败测试点（PSI / LightTree 共十次失败执行）集中修复：限定构造器使用真实 `MODULE/FILE` 依赖；common 类缺构造器的非法输入保留于 PSI / LightTree 解析测试；pointer 补官方冗余修饰符诊断；两个诊断参数测试使用合法 `specific extend`。JavaMirror 在共享 SUPER_TYPES 入口准备必需注解身份、完成隐式构造器资格及真实 JObject 父类型输入，保持普通 TYPES、LL 与 CJMP 的既有阶段职责。完整家族验证发现 nominal 分组在筛选前物化依赖包全部 callable，改为同名 SOURCE 与真实 ClassId 候选查询，并保留原模块过滤及顺序。统一执行相关诊断家族、解析测试、eager / LL 定向测试、受影响及下游编译和改动行 ktlint；此回归不扩展原 70 项或 SOURCE / 后端范围。

2026-12-18 完成四个泛型实例化重复诊断用例的本地修复。声明和 builtin 的实例化比较缓存仍保存全部
owner、成员和碰撞对；主诊断按同一源码树中的完整触发范围保存首个有效碰撞，名称顺序采用官方
MemberMap 顺序，notes 保留首对候选的物理声明集合。不同文件的相同偏移与不同源码触发点独立发布，
同范围的其它诊断工厂保持原有职责。原四份 fixture 的期望不变，新增多名称、多碰撞对、独立触发点
及合法实例化正例；产品测试覆盖完整成员载荷、缓存重查、共享物理声明的一条 note 和跨文件递归。
先验证 LightTree 399 条家族记录与 3 条产品，再统一验证 PSI 同样的 402 条记录，共 804 条无失败、
无跳过；Analysis API、standalone、LSP 下游编译及四个 Kotlin 文件的改动行 ktlint 通过。
该回归独立跟踪于 PR #44，不重新打开原 70 项。

PR #44 最新提交的前端 CI 剩余 8 次执行失败继续独立修复：combined SOURCE 用例的
LightTree / PSI 各缺少扩展 `g` 的实例化诊断，另外 6 个 Command 用例没有真实普通库输入。
实例化签名组和完整比较缓存现在保留 nominal / extend 的真实 owner；扩展表重放的纯名义
碰撞复用名义发布域，当前声明、peer 或扩展接口边实际贡献的碰撞归 canonical extend 发布域。
同一触发点保留 `f` / `g` 两组诊断，成员和比较对不删减，notes 仍取各域首对的物理声明集合。
新增 SOURCE 与普通 nominal / extend 产品验证完整成员、String / Int64 正反投影和缓存重查；
原失败 fixture 的诊断期望保持不变。

Analysis 测试配置通过共享 `CommonEnvironmentConfigurator` 读取 `IMPORT_PATH`，模块工厂
按实际 binary root 缓存唯一普通库 owner，并将独立库纳入项目快照。标准库继续由 builtins
管理，code fragment 继承 context 的依赖；不再把自动发现的 stdx 混入 builtins。
六个用例使用完整官方 stdx 1.1.3.1 的 `stdx.effect.cjo`（compilerVersion 1.1.3、
32,608 字节、89 个声明），保留原类型、作用域、LL 会话失效及 pointer 恢复断言。
资源任务校验固定 SHA-256 后恢复原始字节，输入 / 输出由独立任务类声明，
configuration cache 已实际存储并复用；不经过 SOURCE 写出或构造替代 Command 类型。

2026-12-18 本地先完成 LightTree 400 条家族与 17 条产品，再统一完成 PSI 400 条家族与
18 条产品；Analysis API CFIR 1,818 条、LL 443 条、standalone 740 条也全部通过。
合计 3,836 条记录，0 失败、0 跳过；LSP 下游编译、改动行 ktlint 和 `git diff --check`
通过。上述是本地验证，新提交的完整前端 CI 另行核对，不重开原 70 项。

PR #44 的 `5da4ea174` 已通过完整前端 CI，并于 2026-12-18 合入 `c7ab33bce`。
后续恢复 Actions 非测试检查：文档按现行搬迁路径和 Fumadocs 标题元数据验证，历史内部文档
保留归档身份，唯一有效方案继续纳入检查；API 检查保留跨行继承头和成员容器身份，并统一
LF 输出。现行基线更新只反映已合入源码。文档、四份 API、CI 模块分组和覆盖率阈值本地通过；
过期 API / 缺失链接以及汇总依赖的失败、取消和跳过均经拒绝验证，不重新运行已关闭项。
