# CJMP 实施交接记录（2026-11-17）

## 2026-12-03 现行接续状态（以 PR #20 为主线）

PR #20（分支 codex/cjmp-post-pr17-followup-20261202）是 PR #17 合并后的唯一 Draft 后续；本轮继续在其上实施，base 为最新 `origin/main` SHA 51d08b6d30c4471b50daac1a56aac79049bad6b9。总体范围包含 LSP、跳过后端；按用户最新指令，当前先暂停 LSP，优先推进前端/SOURCE。PR #21 已 Closed、未合并；GitHub 不提供删除 PR 的操作。以下记录覆盖本文件中较早的“LSP 由用户本地处理”说明，历史证据继续保留。

原 70 项的当前逐项证据统计为 **0 项完整关闭、17 项明确未完成、53 项待以当前 SHA 和原 testcase-key 复验**。新的 S2 coalescing/PCLA 通过只关闭一个窄测试切片，不增加原 70 项的完成数；P0–P10 与 SOURCE S0–S7 继续 OPEN。

- 最新前端实施项是 SOURCE S3 Spawn 的 actual `FuncArg` type 与合成 task 词法 owner，代码 SHA `0743998a0a53cfc911b999320df8ccd63a0f8573`。修复了 Future 构造参数形式类型与实际值类型混淆，以及 task 被挂到局部初始化器而非词法函数的两个缺陷；PSI/LightTree 定向测试 2/2 通过，source semantics、test semantics、Kotlin API 三项独立审查均 ACCEPT。完整成功和失败日志、JUnit、命令、受测 SHA、JDK/Gradle/SDK 状态见[证据目录](../validation/cjmp-resume-20261202/s3-spawn-nearest-owner-0743998a0/README.md)。实现提交 `16a51649c`、`0743998a` 与本轮证据提交 `d659f437f` 已推送至 PR #20。此为无显式 scheduler 的局部切片，S3 与原 70 项仍 OPEN。
- 前一项 SOURCE S3 `Perform` canonical call，代码 SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 已推送到现有 PR #20。PSI 与 LightTree 定向用例 2/2 通过，changed-line KtLint 检查 37 个 Kotlin 文件且 0 个改动行违规；完整日志、JUnit、JDK/SDK、命令及工具链见[证据目录](../validation/cjmp-resume-20261202/s3-perform-source-call-c3fce48ab/README.md)。这是一个结构回归局部切片，不增加 70 项完整关闭数，S3 仍 OPEN。

- PR #20 提交：LSP 代码提交 9bec6e87befc711d154a256633b3526719fb448d；flatc CI 修复提交 1f796ac9cf9bc157f02b0498e341e6fca0efebf5；S2 lambda syntax fact 修复 `898090eed682ffdebf07d1b20cd0fabf5cd02510`；修正 CFG 断言并通过定向测试的提交 `5750226d1293c43c72247eebbc7ee1d5ab29376c`；修正 LSP test `Disposer` 导入的提交 `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652`。PR #20 当前仍为 Draft/Open。
- LSP / G3：LSP 未登记物理文件的回退现在从候选模块的真实 contentScope 选 owner，按根深度确定候选；use-site 仅在真实 tie 中消歧，fallback 结果不缓存。此前排除 CHIR、CFIR-to-CHIR 与 JVM-codegen 的尝试在 `:compiler:frontend:compileKotlin` 因缺少被排除模块类型停止，见 [历史验证记录](../validation/cjmp-resume-20261202/lsp-targeted-a615939c1/README.md)。随后在 SHA `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652` 运行 `:lsp:test --tests org.cangnova.cangjie.lsp.analysis.AnalysisApiLspModuleOwnershipTest`，JUnit 2/2、0 失败/跳过；首次 SHA `5750226d` 的测试编译误导入 `Disposer`，经静态复审 ACCEPT 后修正并提交。完整失败/成功日志、XML、退出码、SHA 与 task graph 见 [LSP targeted evidence](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/)。任务图只选择 `:lsp:test` 为测试任务，但实际解析/打包了 LSP 所需 CHIR/JVM-codegen 生产依赖；没有运行后端测试。G3 总体仍 OPEN，因为完整 LL/Analysis API/standalone/LSP 生命周期门尚未覆盖。
- CI 基础设施修复：历史 GitHub 日志确认 prepare-flatc 和 artifact 解压/可执行验证均成功；随后 Gradle 却把同一 flatbuffers-gen/build/flatc/flatc 同时作为 configuredFlatcPath @InputFile 与 flatcPath @OutputFile，在 task action 之前输入校验失败。修复只在两个归一化绝对路径相同时省略重复的 configured input；不同外部路径仍作为输入校验和复制。KotlinParityGatekeeper 对此变更静态复审 ACCEPT。
- flatc 定向任务验证：本地 SHA 801f5a70aa21eead1155ad3bf7d3bfc1400bc64b、tree 75cb59f86ae4c5281fb4330f132b29b7fa64634c。相同路径 --rerun 退出码 0，输出 Reusing cached flatc；再执行为 UP-TO-DATE；不同配置输入路径 --rerun 退出码 0，输出 Using configured flatc。详细日志、退出码和非主证据的首次 JRE 失败尝试均保存在 [flatc 验证记录](../validation/cjmp-resume-20261202/flatc-ci-fix-local/README.md)。
- 工具链：本机 Linux amd64；flatc 任务验证使用 Eclipse Temurin JDK 21.0.13.1+2-LTS 与 Gradle 9.4.0，flatc 25.2.10。仓库默认 Java toolchain 是 JDK 17；本轮没有声称 JDK 17 结果。Cangjie SDK 未配置，以上两项定向任务不需要它。首次使用系统 Java runtime 的尝试因缺 javac 停在构建配置阶段；之后使用完整缓存 JDK 重跑并通过，两个结果分别留档。
- Kotlin 对位：本轮再次检查没有找到 /workspace/kotlin；LSP 映射使用 Kotlin 固定快照 3c7a5041f238102285764d370665f56f587f9dc4 与官方 Cangjie compiler 14276740ffec1262b81b6b5236b1d840af270b37 的源码证据。
- S2 当前测试：`:cfir:cfir-tree:test --tests org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest` 在 SHA `898090eed` 为 28/28（[日志](../validation/cjmp-resume-20261202/s2-898090eed/cfir-tree-test.log)）；SHA `5750226d` 的 PSI/LightTree helper 测试为 2/2（[日志](../validation/cjmp-resume-20261202/s2-5750226d/analysis-tests.log)、[XML](../validation/cjmp-resume-20261202/s2-5750226d/junit/TEST-org.cangnova.cangjie.cfir.analysis.tests.CfirDeclarationOwnerTest.xml)）。最终运行使用 Temurin JDK `21.0.13.1+2` full JDK 与 Gradle `9.4.0`；Cangjie SDK 未配置，测试不调用外部工具。SHA `a55ef33a` 未分类 key 失败日志也保留（[日志](../validation/cjmp-resume-20261202/s2-a55ef33a8/analysis-tests.log)）。
- 新增 S2 owned-copy 定向结果：测试提交 `e82e77a5853cbdc13c31c131a80e6636107895fb` 上，`:cfir:cfir-tree:test --tests org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest` 实际执行 29/29，0 失败/错误/跳过，`BUILD SUCCESSFUL in 34s`。新增 `Evaluated.result` owned edge distinct/alias、类型重映射及旧/新函数 target role/owner 断言。Cangjie semantics、test semantics、Kotlin parity 三个子代理对最终 diff 均 ACCEPT。完整 Gradle 日志、JUnit XML、命令、工具链、退出码和父 SHA 编译失败尝试见[验证目录](../validation/cjmp-resume-20261202/s2-evaluated-result-e82e77a58/README.md)。环境：Temurin full JDK `21.0.13+9-LTS`、`javac 21.0.13`、Gradle `9.4.0`；SDK 未配置且不需要。此局部通过不关闭 S2。
- 新增 coalescing/PCLA 子项：生产 fallback-probe 过滤 `ConeInvalidType` 并对未知类型 fail closed；测试夹具经真实 IMPORTS transformer、production file scope 与 owner CFG。测试提交 `c6655f656d9e60702b1b48e29cedd5c41ba24120` 上 `:cfir:resolve:test --tests org.cangnova.cangjie.cfir.resolve.body.CfirCoalescingValuePublicationTest` 7/7 通过，0 失败/错误/跳过。成功证据与此前编译/断言失败日志、JUnit XML、命令、SHA、工具链及失败分类见[验证目录](../validation/cjmp-resume-20261202/s2-coalescing-c6655f65/README.md)。工具链为 Temurin `21.0.13.1+2-LTS` full JDK、Gradle `9.4.0`；Cangjie SDK 未安装且该合成测试不需要。Gradle 的传递 `:chir:*` / `:compiler:jvm-codegen:*` compile/JAR 节点均 `UP-TO-DATE`，未执行编译动作；未运行后端测试。pending candidate 的 exact symbol、outer-CS、PCLA queue ownership 与 owner CFG completion 已由 Cangjie-semantics、test-semantics 和 Kotlin-gatekeeper 独立 ACCEPT；没有 parser-driven lambda e2e，完整 S2 仍 OPEN。
- 隔离重跑：为避免历史测试文件格式问题触发 ktlint，提交 `98c2fe5a` 将旧 `CfirOwnedGraphCopyTest.kt` 恢复到父提交 `4a44d5d6`，迁出 Evaluated.result 和函数 target role/owner 用例，并新增真实 Candidate guard 测试。`98c2fe5a` 的 tree 编译失败仅为 `CfirSourceModuleData` import 路径错误，JUnit 未启动；复审通过后，`a0f37eac63b218c43d66417b11843f9e4faa5fc4` 修正该 import 并获得 tree 31/31、resolve 1/1。完整失败/成功 stdout/stderr、4份成功 JUnit XML、命令、退出码、UTC、JDK/Gradle/SDK 和 SHA-256 清单见[验证目录](../validation/cjmp-resume-20261202/s2-isolated-copy-98c2fe5a/README.md)。三个审查角色接受 Cangjie 局部合同及 parity 边界；没有声称 candidate guard 或 owned attribute copier 与 Kotlin 等价。该 SHA 的 ktlint 1.8.0 对相对 `origin/main` 的10个 Kotlin/Kotlin DSL 文件本地通过；远端 ktlint run `46869876232` 与 commit-message-check run `46869876255` 已通过。Temurin `21.0.13+9-LTS` full JDK、`javac 21.0.13`、Gradle `9.4.0`，Cangjie SDK 未设置/不需要；未选择后端测试。2026-12-02 11:21 UTC 时 main-tests、CodeQL、Qodana 仍运行，prepare_flatc 和 SDK matrix preparation 成功，未见CI基础设施失败，也未读取测试 job 日志。完整 S2 仍 OPEN。
- LSP G3 当前定向测试：SHA `800343b7` 的 ownership 测试 2/2（[日志](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/rerun-800343b7/test.log)、[XML](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/rerun-800343b7/junit/TEST-org.cangnova.cangjie.lsp.analysis.AnalysisApiLspModuleOwnershipTest.xml)）；Temurin JDK `21.0.13.1+2`、Gradle `9.4.0`、Cangjie SDK 未配置。实际 Gradle 解析并打包了 CHIR/JVM-codegen 编译依赖，但只运行 LSP 测试，无后端 test task。
- SHA `800343b7` 的本地 ktlint 1.8.0 对 7 个 PR 变更 Kotlin/Kotlin DSL 文件通过（[日志](../validation/cjmp-resume-20261202/pr20-ktlint-1.8.0-800343b7/check.log)）；远端 `ktlint` 与 `prepare_flatc` 成功，链接分别为 [ktlint](https://github.com/lin-qingying/cangjie/actions/runs/46853398819/job/143363626992) 和 [prepare_flatc](https://github.com/lin-qingying/cangjie/actions/runs/46853398907/job/143363944794)。`tests` workflow 在 2026-12-02 09:54:56 UTC 的 API 快照仍非终态（run `queued`，11 jobs completed、9 in-progress、2 queued；`conclusion=null`）；没有读取测试 job 日志。
- 当前编码指针：S3 `Perform` canonical call 已在 SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 完成代码、独立审查、PSI/LightTree 定向测试与 KtLint，并推送到 PR #20。下一步从 SOURCE S3 未覆盖的 canonical-node / 正式 consumer 清单中选定一个具体缺口继续实现，再回到 S2 owned graph/readiness；LSP 暂停，后端跳过。70 项、P0–P10 与 SOURCE S0–S7 余额保持开放；PR #20 保持 Draft，不合并。

## 2026-12-02 PR #17 合并后接续入口

- PR #17 已合并，merge SHA 为 51d08b6d30c4471b50daac1a56aac79049bad6b9；GitHub 远端最近 main 提交仍为该 SHA。后续分支为 codex/cjmp-post-pr17-followup-20261202，Draft PR：https://github.com/lin-qingying/cangjie/pull/20，基于该主线提交创建。
- 原始 70 项、P0–P10 和 SOURCE S0–S7 已逐项整理到 [PR #17 后续进度核对](cjmp-post-pr17-progress-20261202.md)。历史实现分数不作当前完成证据；53 项待当前门禁复验，17 项标为前端未完成/验收未闭。此处记录最初接续时 LSP 不在范围；后续用户指令已将 LSP 纳入，并覆盖本文件中的旧范围说明。
- 本轮从 GitHub 日志确认旧 PR #17 main-tests 的多个 job 在成功下载/解压 flatc 后，Gradle 仍因 configuredFlatcPath 指向的 flatbuffers-gen/build/flatc/flatc 不存在而失败；PR #20 已在以 51d08b6d 为 base 的 main-tests #285 再核实并复现同一错误。不要将红色状态直接视为源码失败。
- PR #20 首轮复核：run [46818277982](https://github.com/lin-qingying/cangjie/actions/runs/46818277982)，PR head `b6e14d211bc301ff80779ab5c6114b0a3bcffdd2`，实际测试 merge SHA `8693ce6494bdfdf9e5b3edbdcef63ddf8a38bf1c`，base `51d08b6d30c4471b50daac1a56aac79049bad6b9`，Temurin JDK `21.0.13+2`。prepare_flatc 成功，但 frontend-analysis/support/syntax 与 CJO binary SDK 1.2.1/1.0.0 job 均因 configured flatc 文件不存在，在 `:flatbuffers-gen:locateFlatc` 失败；随后两个仍运行的 pinned SDK job 标记为 cancelled，不计为通过或失败。日志、工件和未审阅 XML 说明见进度表。
- PR #20 最新文档 head 的 run [46819762940](https://github.com/lin-qingying/cangjie/actions/runs/46819762940) 基于相同 main `51d08b6d30c4471b50daac1a56aac79049bad6b9`，实际测试 merge SHA `56957c8f80244822e27d88950de193be8543a0c1`，Temurin JDK `21.0.13+2`。frontend-support job 143250619356 再次因 `:flatbuffers-gen:locateFlatc` 输入文件缺失失败；frontend-analysis job 143250619355 与 frontend-syntax job 143250619380 截至 05:55 UTC 仍在运行。该 run 工件与最终状态索引见进度表；这次只是 CI 线索，不能替代计划规定的本地定向测试。backend 与 macro-lsp job 按用户范围未审查。
- 本地原检出为干净的 work 分支且没有 origin/main 本地引用；随后选中的 Cloud executor 报告 deleted/offline。本轮无法在本机切分支、编辑源码或运行新测试；所有旧测试结果均按其实际 SHA/工具链引用，没有冒充为本轮重跑。新工作已在远端 Draft PR 分支留档。
- 新环境可用后从上述 Draft PR 分支继续：先检查当前 generator/CJO/FullId/providers/Core definition 源码，再依依赖顺序完成 S2、S1、S3–S6，最后做 S7 与 P0/P10 前端全矩阵；测试保存当前 SHA、JDK/Gradle/SDK、日志/XML和逐 key 差异。70 项和阶段验收未全部闭合前，不宣称原方案完成。


## 当前测试 SHA `01935b415a2872035ea2048eee67ce0c9d5b48ef` 的本机 Linux 验证

用户指出无需等待 GitHub Actions 后，以下验证直接在本机 Linux 用 Gradle 执行。Actions 仅作为推送后的远端门禁记录，不是本机测试的前置条件。实际工具链为 Temurin JDK `21.0.13.1+2-LTS`、Gradle `9.4.0`、仓颉 SDK `1.1.0 cjnative`。SHA `575ccf40` 到本 SHA 的源码差异仅是两个 CFIR 测试文件，没有生产代码变更；新 Position 用例只改测试临时 CJO 副本。

| 当前 SHA 本机任务 | 结果 | 证据 |
| --- | --- | --- |
| `:cfir:cfir-serialization:test` | 584 项：578 通过、6 个 assumption skip、0 失败/错误。R41 原 `metadata.imports.isEmpty()` 断言通过。`CfirDataFlowPositionLifecycleTest` 全类 17/17；原七项异常 flow 的 classname+method key 逐项命中并通过 7/7。 | [CFIR、Core Position 与 flow 报告](../validation/pr17-resume/cfir-serialization-current-01935b-20261201/README.md) |
| PSI/LightTree SOURCE → CJO → 正式 consumer 定向组 | 31/31：PSI 7、LightTree 7、unexported-signature 2、完整 StoredMember CJO consumer 类 15。 | [SOURCE/consumer 报告](../validation/pr17-resume/source-cjo-current-01935b-20261201/README.md) |
| R42-c providers `CfirExportAnalysisInputSnapshotTest` | 65/65，0 失败/跳过。 | [providers 报告](../validation/pr17-resume/providers-current-01935b-20261201/README.md) |
| 过滤后的完整 `:compiler:frontend:test` | 395 项：394 通过、1 个平台 assumption skip、0 失败/错误；`BUILD SUCCESSFUL in 18m`。过滤 `EmitJvmExecutionTest` 和 `ChirJvmCodegenPipelinePhaseTest`，命令排除 CHIR 与 JVM-codegen 任务路径，日志没有后端任务记录。 | [完整前端报告](../validation/pr17-resume/frontend-full-filtered-01935b-20261201/README.md) |

本 SHA 的新增覆盖检验 Object/Any 的 declaration begin/end/identifier 实际输出 FILE 映射，以及 generic constraint begin/end、enum ellipsis 的独立 slot 和精确来源授权；正文、原 Core fixture、真实断言和一致性检查保持。CFIR 6 个 skip 是 5 个需 `CANGJIE_CJD_SDK_DIR` 的可选 `.cj.d` 检查，以及一个 Linux 上不可用 Windows SDK 路径的用例。前端单个 skip 是 `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()` 的平台假设。

完整前端任务有两次未产生终态的中断尝试，原始日志和未计数说明已归档；上表只采用后来返回 exit 0、具有完整 25 份 XML 的运行。没有运行 Wasm、LLVM、native、backend 或 LSP 工作。

R41 Core 原断言与当前 Definition/Position 测试现在通过；这不关闭所有 Position-slot/source-conflict 条件、main/R41/R42 完整 testcase-key 对照、原 70 项/P0–P10 或 SOURCE S0–S7。后续入口仍见[原 70 项/P0–P10 计划](cjmp-framework-review-and-fix-plan-20260928.md)、[SOURCE 交付清单](cjmp-source-chain-delivery-20261116.md)和[Core 设计门](../validation/pr17-resume/core-definition-design-gate-20261201.md)。PR #17 继续保持 Draft，不合入。

## 最终测试 SHA `575ccf40` 的本机 R41/位置、SOURCE 消费和前端回归

本机验证直接运行 Gradle，无需等待 GitHub Actions。最终测试代码提交为 `575ccf40ef14688fe293571f1d38aaaae5d5d9fe`；其父提交 `d5eb3ea7` 加入独立 Position-use 用例，`575ccf40` 加入实际输出 FILE 池的 producer 用例。本轮只改两个 CFIR 序列化测试文件，没有改生产代码。Linux 工具链为 Temurin JDK `21.0.13.1+2-LTS`、Gradle `9.4.0` 和仓颉 SDK `1.1.0 cjnative`。完整命令流、日志、JUnit XML、工具链和逐 key ledger 见[CFIR/SOURCE 证据](../validation/pr17-resume/core-position-authorization-final-20261201/README.md)及[最终前端回归证据](../validation/pr17-resume/frontend-full-filtered-575ccf40/README.md)。

| 本机任务（均在最终测试 SHA `575ccf40` 上实际执行） | 结果 |
| --- | --- |
| `:cfir:cfir-serialization:test` | 在最终测试 SHA `575ccf40` 上 583 项：577 通过，0 失败/错误，6 个 assumption skip。原 R41 `metadata.imports.isEmpty()` 断言通过。新增 producer 用例使 Object/Any 的真实 Core header Position 使用 body 文件中的外包 FILE，并验证输出重编号和共享的真实 FILE 行；另验证选中 Object 的 body Position 授权不会授予借用 Any header。FullId/CJO 序列化、快照和整个序列化模块随同执行。 |
| 原七项异常 flow | 七个原始方法 key 全部通过，classname+method ledger 与 XML 已归档；没有仅凭定向子集推断其它 flow。 |
| PSI/LightTree SOURCE → CJO → 正式消费 | 18/18：PSI 7、LightTree 7、unexported-signature 2、StoredMember 正式 consumer 2。 |
| R42-c providers snapshot | 65/65。 |
| `:compiler:frontend:test` 过滤后的完整前端模块回归 | 395 项：394 通过、0 失败、0 错误、1 个平台假设跳过；两个会触发 JVM/CHIR 后端路径的测试类按用户要求过滤。执行 17m48s，日志和 25 份 JUnit XML 见[前端回归证据](../validation/pr17-resume/frontend-full-filtered-575ccf40/README.md)。 |

新增 Position 测试保留原 Core CJO 文件，只改测试专用临时副本。一个用例使借用 Any declaration-begin 与所选 Object 构造器真实 body Unit 使用同一外包 FILE，验证 body occurrence 获得逐 use 授权而借用 header 不获授权，冻结值继续保留 `std.core` 自引用和原外包 FILE index。另一个实际调用 producer，将选中的 Object/Any header Position 设为原 Core body 文件，验证输出变为 `pkgId=0`、保留坐标、FILE index 指向真实路径，且共享同一输出 FILE 行；原 `metadata.imports.isEmpty()` 断言保持。两例共同区分 FullId 与 Position 权限。

按用户要求，以上 Gradle 测试排除了 JVM-codegen、CHIR 转换和 CHIR-tree 编译/jar/资源任务，并从前端测试中过滤会触发 JVM/CHIR 后端路径的两个测试类；所有实际任务图和测试日志均无后端任务记录。没有运行 Wasm、LLVM、native 或 backend tests。LSP 留给用户本地处理。ktlint 1.8.0 本地检查两个完整变更 Kotlin 文件仍失败（764 项格式发现）；PR 之前的全变更文件 ktlint 失败仍是未解决门禁，本轮不批量格式化历史代码。

这组 Linux 结果关闭了上述 SHA 的 R41 保留断言、原七项 flow、SOURCE→CJO consumer、providers 与过滤后完整前端模块回归的本机验证缺口。仍未关闭逐 Position 槽完整矩阵、所有 FullId/Position/FILE source conflict 条件、与 main/R41/R42 的全量 testcase-key 对照，以及原70项/P0–P10、SOURCE S0–S7。后续入口保留在[原70项/P0–P10计划](cjmp-framework-review-and-fix-plan-20260928.md)、[SOURCE交付清单](cjmp-source-chain-delivery-20261116.md)及[Core设计门](../validation/pr17-resume/core-definition-design-gate-20261201.md)。PR 保持 Draft，不合入。

## 2026-12-01 本机 R41 Core 当前定义集成验证

按用户要求直接在 Linux 本机运行 Gradle，无需等待 GitHub Actions。R41 原用例与新增的“未选中的同包类型不提升为当前定义”用例均通过；随后相关 CJO/CFIR 回归类共 105 项全部通过，包含原七项异常 flow。日志、逐类 JUnit XML、环境、测试输入和精确工作树文件指纹见[本机验证记录](../validation/pr17-resume/r41-current-definition-product-wip-20261201/README.md)。

这七个精确生产/测试文件后来提交为 `77dd9db2d6be80190ad89bd07f5e94b7834714c9`。在该 SHA 上以 `--rerun` 再执行两项 R41 定向测试；Gradle 的 `:cfir:cfir-serialization:test` 实际执行，2/2 通过。第一次提交后调用被 Gradle 标作 `FROM-CACHE`，没有计入实际测试证据。此前 105 项回归是同一七个文件内容的干净工作树运行，文件清单指纹 SHA-256 `9d2a17a88432109616f2fe721f9d06504c82e5869bb025d707b027c9f3fe6e13`；两批运行与 junit XML 均保存在证据目录。

Linux x86_64 工具链为 Eclipse Temurin JDK `21.0.13.1+2-LTS`、Gradle `9.4.0`；Core 输入是测试 classpath 中 `std.core.cjo` 1.0.5 fixture，SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`，本轮未调用仓颉编译器。

同一轮随后按 Linux CI 的下载校验/环境配置安装了官方 Cangjie SDK `1.1.0 (cjnative)`，ZIP SHA-256 `d8a2469492866425575bf8eafcfb2a80ace98422706f6067c851c34fd69706c1`；`std.core.cjo` SHA-256 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。在完整测试 SHA `bbf5c340ebb1987a477335c90f3af94922ef8993` 上实际重跑整个 `:cfir:cfir-serialization:test` 模块：581 项、575 通过、0 失败/错误、6 跳过。唯一失败的无 SDK 初跑是缺少标准库 provider 的环境错误，设置 `CANGJIE_HOME`/`CANGJIE_STDLIB_MODULE` 后该用例和完整模块均通过。6 个跳过为 workflow 未提供 `CANGJIE_CJD_SDK_DIR` 的五个可选 `.cj.d` corpus 检查及一个 Windows SDK 1.0.0 用例。完整 XML 和两种环境日志一并归档。

同一 `bbf5c340` 上还以 SDK 1.1.0 实跑 PSI、LightTree SOURCE→CJO→正式消费：PSI fixture 7/7，LightTree fixture 7/7，unexported signature 1/1，StoredMember 正式 consumer 2/2，共 17/17。原 PSI/LightTree fixture 正文、官方结构断言没有调整。所有实际 XML 和两份 Gradle 日志位于上述验证目录 `xml-source-cjo-consumer-sdk-1.1.0/`、`gradle-source-cjo-consumer-*.log`。

同一 `bbf5c340` 上重跑 PR 描述中的 R42-c providers class：`CfirExportAnalysisInputSnapshotTest` 65/65 通过，包含此前 alias fixture 五个失败 key。原因是当前 fixture 已在 `TypeComponents` 前注册 `CfirLanguageSettingsComponent`（现有提交 `6e1c96579c`）；本轮未改断言或再改 provider。XML 与日志另存 `xml-r42-c-providers-bbf5c340/`、`gradle-r42-c-providers-current-bbf5c340.log`。

为取当前完整前端回归误执行了 `:compiler:frontend:test`。512 MiB 默认 Test worker 在 17:59 后 OOM，部分 XML 233 项（233 通过、1 跳过），没有完整终态。随后临时 init script 将本机 worker 设为 2 GiB，完整执行 399 项：397 通过、1 跳过、1 失败。唯一失败 `EmitJvmExecutionTest.compiledProgramExecutesClassMethodAndWhileLoop` 显式开启 `enableChirJvmCodegen`，属于后端行为。该测试在 frontend task 中，说明我超出了用户“跳过所有后端”的范围；不把这轮记作前端通过，也不再调查或重跑此 backend case。两个真实日志和部分/完成 XML 已归档。没有启动 backend Gradle 模块或 Wasm task。

这些本机测试不需要等 GitHub Actions；Actions 用于确认推送 SHA 的远端 workflow 与 PR 门禁。它们也不能据此宣称完整 SOURCE 清单、逐 occurrence Position/FILE 授权、与 main/R41/R42 的全 key 对照或最终前端全量回归已验收。PR 继续保持 Draft，原 70 项/P0–P10、SOURCE S0–S7 和独立 FullId/Position 授权门均保留。后续仍需完成上述范围内的对照与 position 授权验收，LSP 继续由用户本地处理，后端/Wasm 工作跳过。

## 2026-12-01 本机验证：冻结 type-use 保留原 TypeRef 身份

按用户要求直接在本机运行 Gradle，不等待 GitHub Actions 才做测试。当前基线提交为 `d0df1e652fe1fcf8831bc2ede662e0e10ab0f6b8`，通过测试的工作区补丁 SHA-256 为 `6f4bdbb8b388f9ca60938d42b40f27d6688168b00d6732185d8120eaaa85a6ea`；这是带明示补丁的工作区结果，不冒充提交 SHA。Linux 工具链为 Eclipse Adoptium JDK `21.0.13+9`、Gradle `9.4.0`，providers 用例不依赖仓颉 SDK。

| 定向项 | 实际结果 |
| --- | --- |
| `:cfir:providers:test --tests org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputSnapshotTest` | `BUILD SUCCESSFUL`；65 项通过、0 失败、0 跳过。新增测试验证冻结的 semantic type use 保留确切源 `CfirTypeRef` 身份及 Cone 目标。 |

完整日志、JUnit XML、环境、退出状态、源码补丁和哈希清单见[本机证据](../validation/pr17-resume/type-use-reference-identity/README.md)。首次尝试仅因新增测试使用了当前 JUnit API 不支持的 helper 而在测试源码编译阶段失败，保留在该证据目录的 `attempt-1/`；改用仓库已有断言后，随后本机重跑通过。

这项验证只确认 providers 的精确 TypeRef 身份契约，尚未实现 R41 Core 定义输出与逐 use 的 CURRENT/FILE 授权，也未关闭完整 SOURCE 验收。原 70 项/P0–P10、R41、逐 key flow 核对继续 OPEN；LSP 由用户本地处理，后端/Wasm 工作跳过，PR 保持 Draft。

## 当前推送 SHA `42646c00f` 的本机测试结果

实际代码提交 `42646c00f0e4859feb03f47f2bd61208063db497` 已快进推送到同一 PR 分支。环境为 Linux、Eclipse Adoptium JDK `21.0.13+9`、Gradle `9.4.0`。验证直接在本机运行，没有等待 GitHub Actions。

| 本机用例 | 实际结果 |
| --- | --- |
| providers `CfirExportAnalysisInputSnapshotTest` | 在该提交 SHA 上通过 `cleanTest`、关闭 build cache 后实际执行；65 项通过，0 失败、0 跳过。完整日志、JUnit XML 和此前 `UP-TO-DATE`/`FROM-CACHE` 非执行检查见[providers 证据](../validation/pr17-resume/type-use-reference-identity/README.md)。 |
| 原七项异常 flow | 逐项执行 `CfirDataFlowPositionLifecycleTest` 的七个原方法；7 项通过，0 失败、0 跳过。结果来自当前 SHA 的 Gradle 流和 XML，不依赖旧的历史 tar（该 tar 在当前工作区缺失）。本轮没有运行 Wasm。见[七项 flow 证据](../validation/pr17-resume/original-seven-flow-42646c00/README.md)。 |
| R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` | 当前 SHA 实际执行 1 项、失败 1 项，仍在原第 255 行 `metadata.imports.isEmpty()`。随测 Core CJO fixture 为 1.0.5，SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`。失败前五个 builtin 的名称和 top-level 断言已到达；R41 正文中该断言后面的部分未执行。本机原流和 XML 见[R41 复现证据](../validation/pr17-resume/r41-core-local-42646c00/README.md)。 |

原断言和 fixture 未修改。此 SHA 上 R41 仍未解决，PR merge 状态仍 `UNSTABLE`，PR 保持 OPEN/Draft。LSP 留给用户本地，后端/Wasm 工作跳过；本机局部通过不关闭原 70 项/P0–P10 或 SOURCE S0–S7。

R41 另有一次临时诊断输出：在 producer 返回后、原断言前短暂添加只打印 `metadata` 的测试语句，随后已从测试源码撤回。producer 输入和原断言没有改变。输出为 `imports=[std.core]`，仅发现两个外部 type FullId：`Any`（`type[1]`）与 `Object`（`type[3]`）；本 fixture 的所有 declaration positions 为 null、`fileInfo=[]`、`fileImports=[]`。这把当前 empty-import 失败具体定位到 Object/Any 的外部类型目标；不能因此过滤 import，仍需真实选中定义与逐 use CURRENT 绑定。该诊断 XML 中行号因临时 print 平移到 265，未修改源码中的原断言仍是 255。详细输出与原字节见[诊断记录](../validation/pr17-resume/r41-core-diagnostic-42646c00/README.md)。

## 当前接续 SHA 的本机定向复跑

本机直接运行了 Gradle，没有等待 GitHub Actions 才做行为验证。测试基线为 PR 分支提交 `1e8dc6f1b6b049be5fee509b9e622de8fd5318c9`，运行时另包含工作区补丁 `ff3012f2a306b4c7f10b6c16922a1f14a44617dde8d547e8f427a34339ae584b`；因此这是明确记录的未提交工作区结果，不冒充某个提交 SHA 的结果。环境为 Linux、Eclipse Temurin JDK `21.0.13+9`、Gradle `9.4.0`。

| 本机定向项 | 实际结果 |
| --- | --- |
| `:cfir:providers:test --tests org.cangnova.cangjie.cfir.resolve.providers.CfirExportAnalysisInputSnapshotTest` | `BUILD SUCCESSFUL`；64 项通过，0 失败、0 跳过。新增的 completed/frozen 查询保留确切 `CfirResolvedTypeRef`、声明上下文、Cone 类型和 session 身份。完整日志和 XML 见[providers 证据](../validation/pr17-resume/type-reference-provider-incremental/README.md)。 |
| `:cfir:cfir-serialization:test --tests org.cangnova.cangjie.cfir.serialization.cjo.CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` | 1 项执行、1 项失败：原第 255 行 `metadata.imports.isEmpty()`。使用随测试捆绑的官方 `std.core.cjo`，SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`。断言、Core fixture、正文和一致性检查均未改；R41 仍 OPEN。完整日志和 XML 见[R41 复现证据](../validation/pr17-resume/r41-core-local-incremental/README.md)。 |

Actions 负责托管 SDK 矩阵、提交状态和远端门禁；上述定向行为检查已由本机直接完成。后续修复仍需重新跑 R41、providers、SOURCE/CJO 消费和最终前端 Linux 窗口，并对最终提交 SHA 归档。原 70 项/P0–P10、SOURCE S0–S7、R41 Core 定义及逐引用 CURRENT/FILE 授权、主分支同 key 对照继续保留；LSP 由用户本地处理、后端工作跳过、PR 保持 Draft。这 64/64 仅验证 prepared TypeRef 查询契约；不能据此判定 R41 或 PR 完成。

## 2026-12-02 本机 Linux 前端定向与模块回归

本轮直接在本机执行 Gradle 测试，没有等 GitHub Actions 才做前端验证。两组实测均在 `119a75667a391ecf2cdd60a2493a0a8470dd9eea`；之后远端 PR head 快进到 `edbf0678273ce2dba325a69e08e1ba2ca7aa32e2`。`119a75667..edbf06782` 的差异仅是 `main-tests.yml`、本交接记录和中断归档脚本，没有生产代码或测试源码变化，因此这两组结果适用于最新 head 的相同源码树；新 CI workflow 配置本身仍由该 head 的 GitHub Actions 验证。

工具链为 Debian 13.6、Temurin JDK `21.0.13+9`、Gradle `9.4.0`、Cangjie SDK `1.1.0` cjnative；`std.core.cjo` SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。

| 本机窗口 | 实际结果 |
| --- | --- |
| CJO serialization / FullId / definition snapshot + providers + PSI/LightTree SOURCE→CJO 正式消费 | 261 项：260 通过、1 失败、0 错误/跳过；唯一失败是原 R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()` 的 `metadata.imports.isEmpty()` 断言。`CjoDefinitionSnapshotTest` 为 14/14（含官方 Core Object/Any/generic 输入），providers 64/64（含 R42-c alias fixtures），analysis-tests 58/58。 |
| 完整 `:compiler:frontend:test` | `BUILD SUCCESSFUL in 23m 15s`；395 项：394 通过、0 失败、0 错误、1 平台 assumption skip。`CjmpTwoPhaseCompilationTest` 93/93。唯一跳过为 Windows 长路径 assumption。 |

按用户要求，本机窗口跳过所有后端：定向 dry-run 为 56 项，实际流 454 条任务记录中 CHIR/JVM-codegen/LLVM/Wasm/native 命名任务为 0；完整前端 dry-run 为 56 项，实际流 290 条任务记录中后端命名任务为 0。完整前端过滤器排除 `EmitJvmExecutionTest` 和 `ChirJvmCodegenPipelinePhaseTest`，CHIR 与 JVM-codegen 任务路径显式排除。两窗口的命令、环境、完整原始 Gradle 流、dry-run、JUnit XML、逐任务审计和 SHA-256 清单分别见[本机定向证据](../validation/pr17-resume/local-frontend-targeted-119a75667/README.md)和[本机完整前端证据](../validation/pr17-resume/local-frontend-full-119a75667/README.md)。

当前 PR head `edbf06782` 仍为 OPEN/Draft。其 `main-tests` run `46706745695` 的 `prepare_flatc`、SDK discovery 和 LLVM JNI setup 已成功；检查时 4 个 SDK job 正在跑完整仓库测试、16 个排队，不能记为全矩阵通过。`ktlint` run `46706745549` 的 `Check changed Kotlin files` 失败。`publish-preview` run `46706745590` 的 flatc 预取成功，但 Gradle 在取 Maven Central Kover plugin metadata 时遇 HTTP 429，测试尚未开始。Qodana 和 commit-message check 成功，CodeQL 检查仍运行。故本机前端通过不能替代完整 SDK/main 对照，也不能据此判定 PR 可合并。

R41 是本轮定向唯一失败；它与 PR 描述中的合并前 R41 原失败 key 一致，原断言、Core 输入、正文和一致性检查均未改。该结果不关闭真实 Core 输出定义产品及逐引用 `CURRENT`/FILE 授权。完整 SOURCE 清单、原 70 项/P0–P10、R41 和其他未覆盖 key 继续 OPEN；LSP 由用户本地处理，所有后端仍跳过，PR 保持 Draft。当前本机跑的是合入 main 后的前端源码，不是另建 `origin/main` checkout 的独立基线重跑；完整 SDK 矩阵及按 class+testcase 对照 main/R41/R42 尚未完成。

## 2026-12-02 单 SDK 正式 CI 接续

已快进接续远端 `119a75667a391ecf2cdd60a2493a0a8470dd9eea` 的 flatc artifact/cross-workflow 修复，保留原有生产修订及双方完整验证记录。上一个本地全量的 Windows 任务、Linux runner/Gradle 已终止，没有全量终态；原始证据按下节的实际 `8749635aa` 封存，不能记为正在执行或完成。本地用户修改保持，未使用 Simular Box 执行、上传或唤醒；后续沿本机 WSL 证据和 GitHub Actions 接续。

正式单 SDK CI 原先未传 `cangjie.wasm.node`，Wasm 运行时测试会按原 assumption 跳过。此轮 workflow 明确安装 Node.js 24.19.0，向定向和完整 runner 传实际 Node/已验证 flatc 路径，将它们纳入版本和字节指纹；定向清单增加原 Wasm 测试任务，并覆盖完整 PSI/LightTree CJO 匹配类。原用例、assumption、诊断、正文和一致性断言不变，不改变 H6 未实施余额。完整步骤仍为未筛选、无后端排除的 `test --continue`，原 `always()` 原报告上传保留。

本地已核 YAML、两段 shell 语法、显式工具路径、原完整 CJO 类选择、未筛选的完整命令和报告上传条件。实际 Actions 受测 SHA、run/job、版本、命令、原流和 XML 必须在新窗口观察并下载归档；这份配置核验不记为行为通过。单 SDK 1.1.0 的定向和全量终态取得后，再按完整 testcase key 对照 main `200142275d` 与 R41/R42。原 70 项/P0–P10、SOURCE S0–S7、R41 Core 输出定义/逐 use/FILE 授权和其余失败继续保留下方所有实施入口，PR 保持 Draft，由用户确认最终合入。

## 2026-12-01 PR #17 e76 CI 与跨工作流 flatc 缓存接续

在 head `e76be309dcf2d00c968050b33dc105530dca7666` 上的 Actions 首次完整观察发现：`main-tests` 的 `prepare_flatc` 成功完成缓存和 artifact 上传；已启动的 4 个 SDK job 均成功解包 artifact 并通过 flatc 版本预检，随后进入全仓测试。该 run `46673837479` 在交接快照时为 4 个测试运行、16 个排队，不能记为主分支回归通过。`origin/main` `200142275d824efcb4d24f5f835e0376b0a357ad` 已是该分支祖先。

同 head 上 `publish-preview` run `46673837482` 在 `:flatbuffers-gen:locateFlatc` 遇到 HTTP 403：它也执行 `./gradlew test`，却没有 `main-tests` 的 cache/artifact 预取和 workflow token。此 run 还在 `:llvm-interop:llvm-interop-jni:nativeCompile` / clang++ 失败；后端按用户要求不处理。为消除重复入口漏配，后续提交新增共享 `.github/actions/prepare-flatc`，复用 cache key、将 workflow token 仅用于 Release 元数据 GET（不发送到 asset/CDN）、校验二进制并先确保 wrapper 可执行；接入 main-tests、preview、dev/release 测试/LSP 构建和 GitHub Packages 发布。只读测试 job 已收紧为 `contents: read`。YAML 解析和 `git diff --check` 本地通过，等新 head Actions 验证。

`ktlint` run `46673837239` 在 2,068 个相对 main 有变化的 Kotlin/Kotlin DSL 文件上失败，报告 142,483 条发现；flatc 构建脚本本身的定向 lint 通过。完整压缩日志和失败门禁清单见 [e76 CI 快照](../validation/pr17-resume/ci-e76be309/README.md)。没有把全 PR 批量重格式化作为该下载修复的一部分。此时 PR 仍不能判为可合并；保留 R41/R42、原 7 项 flow、SOURCE、70 项/P0–P10 未完成工作，LSP 由用户本地处理，所有后端工作跳过，PR 保持 Draft。

## 2026-12-01 最新接续 SHA 的定向终态与全量窗口

实际受测 SHA 为 `8749635aac8a3b78016616d09848c3810af4e8ed`，已接续远端 `f25b19230` 的 flatc 下载校验/CI 缓存修复，保留双方完整记录。Windows 任务服务直接持有系统 `wsl.exe`，任务没有定时或循环触发器；实际 Linux runner 仍按原队列锁串行运行。先前通过 Codex PowerShell 托管的该 SHA 首窗已以 `0xC000013A` 中断，无测试终态，封存 10 份 XML、167 通过/1 个原 R41 失败，输入无漂移。独立 tar 库存核验通过；`build/pr17-evidence/interrupted-ci-targeted-8749635aa-r1/evidence.tar.gz` 的 SHA-256 为 `ee9fa92554c0ca813ef4b8b42bda62bbd3f523662a0477e427caea3f1e6ebba1`，不计为正式完成窗口。

系统直接托管的 `ci-targeted-8749635aa-r2` 于 `2026-12-01T09:02:44.180754+00:00` 至 `09:19:37.747001+00:00` 正常结束，16m53s、退出 1；36 份原 XML 共 **453 项，452 通过、1 失败、0 跳过**。无编译错误，唯一失败仍为 R41 原 `metadata.imports.isEmpty()`。Wasm 6/6（Node Core/WASI 实际执行）、异常 flow 的 position lifecycle 17/17 和另一组 lifecycle 7/7、限定 definition snapshot 14/14 均通过；原 CI 的 PSI/LightTree SOURCE→CJO→正式消费、FullId、providers、词法高亮和 CFG 选择通过。开始/结束 SHA 一致，源码/SDK/JNI 无漂移。环境仍为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、SDK 1.1.0 cjnative、LLVM 14、flatc 25.2.10、Node.js 24.19.0；原 Windows Core 1.0.5 fixture 不替换。归档 `build/pr17-evidence/ci-targeted-8749635aa-r2-evidence.tar.gz`，SHA-256 `ee2910d46783814ed57f3858cafafd421a2a7c1523ed2fd85efe3af19f2de2c7`。

同 SHA `cjo-matcher-8749635aa-r2` 于 `09:19:38.892785+00:00` 至 `09:24:55.100628+00:00` 正常结束，5m16s、退出 0、两份 XML、30/30 通过、0 跳过；完整 PSI/LightTree 原类和 inherited counterpart collision 均保留，输入无漂移。归档 `build/pr17-evidence/cjo-matcher-8749635aa-r2-evidence.tar.gz`，SHA-256 `f81532a9e95d64931fdb4bff4a7adab891622e78fd12732f4e351c291e5a24d2`。不将旧 SHA 的测试结果拼入该窗口。

上述两个终态后，完整 `ci-full-8749635aa-r2` 于 `2026-12-01T09:24:56.451667+00:00` 串行启动，命令为完整 `test --continue`，没有后端或原测试排除；真实命令、版本和输入指纹在 `build/pr17-resume/ci-full-8749635aa-r2/environment.json`，原始流在 `gradle.log`。该窗口曾从 LSP/PSI 推进到 Analysis API；多个真实线程抓样显示用例持续变化，热点包括 CJO 头装载/所属关系验证与反编译 stub 装配，未通过改期望或删正文绕过。

`2026-12-01T17:08:34 UTC`（北京时间 12 月 2 日 01:08）跨日检查确认托管任务 Ready，返回 `0x40010004`，Windows 驱动和 Linux runner/Gradle 均不存在，没有 `BUILD` 或 runner 终态。原日志最后修改于 12 月 1 日 `12:32:47 UTC`，末次线程抓样为 `12:34:38 UTC`；这些时间只是实际观察，不推断被终止的具体原因或结束时间。已于 `17:16:53.443808 UTC` 正式封存，`complete=false`、`exitCode=null`、`end=null`，不能继续记为运行中或全量完成。

中断归档包含 177 份可解析原 XML，共 1,349 项：1,301 通过、45 失败、3 跳过，源码输入无漂移。Analysis API 的日志失败尚未形成模块 XML，不混入该计数。原流、命令、环境、输入、XML 和封存程序原文在本地 `build/pr17-evidence/interrupted-ci-full-8749635aa-r2/evidence.tar.gz`，SHA-256 `13860ecafaa1ef97ed9b9bcc7785047426326ea7fab351d03f24b299c8778946`；独立从 tar 原字节核验 class/name/report/failure 完整库存通过。45 个 XML 失败对同 SDK main 为 15 个同 key 失败、30 个未覆盖，不能据缺覆盖或同名失败判断根因。

跨日接续再核远端为 `119a75667a391ecf2cdd60a2493a0a8470dd9eea`，新增 `75ae68775` 的 flatc artifact 解包/可执行位校验及 `119a75667` 的跨 workflow 共享正式 flatc 缓存；该增量保留，不改变已受测 `8749635aa` 的历史窗口身份。本地完整执行多次被外部终止而未形成终态，后续采用 GitHub Actions 单 SDK 1.1.0 的正式定向及完整 `test --continue` 窗口，记录实际受测 SHA、job、环境、命令与原报告；未获得完整终态前不关闭全量验收，也不拼接旧中断计数。任务仍只使用本机 WSL 和 GitHub Actions；Simular Box 只发生过列表查询，未唤醒、上传或执行。

原七项异常 flow、Wasm 的本轮范围已有上述实际证明；R41 当前 Core 输出定义产品、逐 use/FILE 授权、原 70 项/P0–P10、SOURCE S0–S7 和 H6 剩余工作仍保留下方全部实施入口。原断言、真实正文和一致性检查不变，PR 保持 Draft，最终合入由用户确认。

已结束模块的 15 个同 key 失败另存首条消息、cause 链及项目调用位置对照，15 个首条消息均与 main 原报告相同（1 项 PSI、14 项 LSP）；它们已在合并前 main 实际失败，不以相同首行单独宣称同根因，尤其保留三项通用 Internal error 的 cause 对照。其余 30 项均为 main 未覆盖的 PSI 用例，仍不归历史或集成。明细在本地 `build/pr17-evidence/ci-full-8749635aa-r2-main-failure-messages.json`；上述完整窗口已中断，后续全量库存另行更新。可读实时窗口曾显示实际用例和原日志位置，抓样保持原字节归档。

## 2026-12-01 修复 flatc Release 下载 618 并加入 Actions 缓存

PR SHA `fbec374fdd0fe0357bd3e782ab17a6d3d4434c29` 的 `main-tests` run `46565158052` 中，SDK 1.0.5 job `142363031346` 和 1.0.6 job `142363031383` 都在测试开始前的 `:flatbuffers-gen:locateFlatc` 收到 HTTP 618。Java 异常明确来自 `release-assets.githubusercontent.com`，不是仓颉 SDK 解包或测试断言；日志没有响应正文，故不把原因进一步断言为签名过期。浏览器下载地址与官方 Release Assets API 在实测时都最终跳转到同一个 release-assets CDN，因此改用 API 本身不绕过 CDN。

修复在 `fd482a1bfae2fab6c7e4fe06c033602918d07c18`：按 tag 调 Releases API 解析精确 asset ID，再用 `Accept: application/octet-stream` 请求资产。对每次重试重新请求稳定的 API asset endpoint，以刷新 CDN 跳转；对 HTTP 618/429/5xx 和连接读写异常限 3 次重试并设超时。响应只写入临时文件，核资产长度、固定 SHA-256 和 ZIP 内 flatc 文件，再原子安装，避免失败下载污染缓存；不输出带签名参数的最终 CDN URL。五个当前平台资产均固定摘要。

`main-tests.yml` 新增单一 `prepare_flatc` job。它通过 `actions/cache@v4` 按 runner OS/架构和 flatc 构建脚本指纹缓存二进制/ZIP，再上传本轮 artifact；各 SDK 矩阵 job 下载同一已验证 artifact。这样一个 workflow 只需一次冷启动 Release 下载，矩阵 job 不会同时争用 CDN。缓存或 artifact 中的二进制仍经过 task 的版本检查；该改动不运行或修改 Wasm/JVM/LLVM/native 后端。

在该代码提交的实际 SHA 上，Linux `:flatbuffers-gen:locateFlatc` 以空的隔离 build 输出完成 API 冷下载，`BUILD SUCCESSFUL in 1m 5s`，57 个 Gradle actionable setup/task 项执行。环境为 Temurin JDK `21.0.13+9`、Gradle `9.4.0`；本任务不需要仓颉 SDK，未执行代码生成或后端测试。正式 flatc 25.2.10 ZIP SHA-256 为 `e3f53135eeda08b30730fc3bc457a4e773d7bdebed76245b8effee345fd82673`，解出的 flatc SHA-256 为 `7f440daf84bb9dbff08492a3e22db3fb7848e6c99789a989a482ada332e0c48c`。CI 618 原因、两种下载 URL 的同 CDN 证据、命令、环境和成功 Gradle 流见 [flatc 下载修复与验证](../validation/pr17-resume/flatc-download-20261201/README.md)。远端 Actions 全 SDK 回归须在推送后观察，当前不将其记为通过。

这只修复 CI 下载基础设施故障，不关闭任何 R41/R42、原七项 flow、SOURCE 清单、原 70 项/P0–P10 或主分支回归余额。LSP 仍由用户本地处理，后端工作继续跳过，PR #17 保持 Draft。

首次推送到 `f25b19230bdcc472ce68d11b377aef87c417d344` 后，run `46576742648` 的 `prepare_flatc` 成功完成 API 冷下载、验证、Actions cache 保存和 artifact 上传（artifact `15452384879`）。SDK 矩阵 job 虽成功下载 artifact，Gradle 仍未在预期位置找到可执行文件，回退 API 后收到 HTTP 403；SDK 1.1.0.alpha.66 job `142402152867` 记录了该失败。run 最终被取消，不能作为全量回归通过。

本地 follow-up `75ae68775726479ea8b8d358161cef0dc3cb4209` 改为先将 `flatc/` 目录打成 tar，再由矩阵解包，并在启动 Gradle 前断言可执行路径和版本。Release 元数据 API 会在有环境 token 时只对 `api.github.com` 发送只读 `GITHUB_TOKEN`；该 token 不用于会跳转到 CDN 的 asset 请求。tar 布局 round-trip、当前 build.gradle.kts 的 ktlint 和配置版 `:flatbuffers-gen:locateFlatc` 均通过，配置版任务在 JDK `21.0.13+9` / Gradle `9.4.0` 下 `BUILD SUCCESSFUL in 1m 9s`；日志见 [follow-up 定向验证](../validation/pr17-resume/flatc-download-20261201/locate-flatc-configured-75ae687.log)。`75ae68775726479ea8b8d358161cef0dc3cb4209` 的新远端 Actions 结果仍待推送后观察。

run `46576742648` 的 `ktlint` 检查相对 main 覆盖 2,068 个 Kotlin/Kotlin DSL 文件；本地 ktlint 1.8.0 复核报告 142,483 条格式发现。本次修改的 `flatbuffers-gen/build.gradle.kts` 已格式化并单独通过，但 PR 范围的 lint gate 仍失败。自动 `publish-preview` run `46576742655` 另在 `:llvm-interop:llvm-interop-jni:nativeCompile` / clang++ 失败；按用户要求未进行本地后端工作，也未将该失败计入下载修复。故当前不可合并，PR 继续保持 Draft。

## 2026-12-01 推送后定向终态与完整回归接续

本轮已接续远端 `d8ea8d7225bc788b0ba8bc30b84520d8f76d4efd`，保留其 CJMP exact-family 类型比较修复和全部前端验证档案，普通快进推送至 `fbec374fdd0fe0357bd3e782ab17a6d3d4434c29`；PR #17 仍 OPEN/Draft。用户原主 checkout 与旧实现工作树的本地修改保持。下面各旧窗口仍按实际 SHA/范围保留，不用跳过后端的历史窗口替代本任务的完整任务图。

`ci-targeted-fbec374fd-r2` 于 `2026-12-01T03:55:59.982497+00:00` 至 `04:14:05.295278+00:00` 结束，退出 1，18m05s；36 份 XML 共 **453 项，452 通过、1 失败、0 跳过**，无测试编译错误。Wasm 6/6（包含 Node Core/WASI 实际执行）、原七项异常 flow 所在的 position lifecycle 17/17 和另一组 lifecycle 7/7、三个真实 Core 限定 snapshot 用例均通过。两 parser 的 SOURCE→CJO→正式消费、FullId、providers、限定 snapshot、词法高亮和 CFG 的原 CI 选择通过。唯一失败仍为 R41 原 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()` 第 255 行 `metadata.imports.isEmpty()`；原输入、正文、断言及一致性检查保持。源码/SDK/JNI 无漂移，开始/结束 SHA 一致。本地原日志、环境、完整命令、XML 和逐文件哈希封存于 `build/pr17-evidence/ci-targeted-fbec374fd-r2-evidence.tar.gz`，SHA-256 `e9b500027d5d06a3b466073e2ac1bc3614e7112fd49211793233b45d187828f9`。

同 SHA 的双解析器完整 CJO 匹配类补验 `cjo-matcher-fbec374fd-r2` 于 `04:14:07.305806+00:00` 至 `04:19:42.578073+00:00` 结束，5m35s、30/30、0 失败/跳过、两份 XML；覆盖远端修复的原 inherited counterpart collision 用例，输入无漂移。封存 `build/pr17-evidence/cjo-matcher-fbec374fd-r2-evidence.tar.gz`，SHA-256 `5e7bf249ff805f6752b11de5e5d6f925ce27d50dd2ba648b64e9dfbaddcf4c52`。两个窗口的实际环境均为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、SDK 1.1.0 cjnative、LLVM 14、flatc 25.2.10、Node.js 24.19.0，原 Windows Core 测试资源仍是自报 1.0.5 的独立输入。

前置 `ci-targeted-fbec374fd` 在 WSL 重启时中断，无终态；原 runner 和会话已不存在。已封存 33 份原 XML，其中 32 份可解析报告为 309 通过、1 失败、0 跳过；另一份前端 XML 为零字节，单独保存路径、原字节 SHA-256 和解析错误，不伪造 testcase。归档程序现保留不可解析报告的明确库存及自身源码，独立从 tar 原字节核对全部 class/name/report/failure 计数和错误库存通过。`build/pr17-evidence/interrupted-ci-targeted-fbec374fd-r1/evidence.tar.gz` 的 SHA-256 为 `c248de6a7ed249621c053acba8ce5d48d7e7191e590c4108808e2f28e4ec630f`；`complete=false`、`exitCode=null`、`end=null`，不计为新窗口终态。原等待中的 matcher 没有开始，不存在该前置窗口的新测试结果。

上述两个定向真实终态后，独立后台驱动在 `2026-12-01T04:19:43.849916+00:00` 以同 SHA 串行启动 `ci-full-fbec374fd-r2`，命令为完整 `test --continue`，不排除 Wasm/JVM/LLVM/native 后端或原测试。`04:33:47 UTC` 曾确认 Windows 驱动和 Linux `run-linux.py` 存活；`08:12:18 UTC` 接续检查时 Windows 驱动、Linux runner/Gradle 均不存在，WSL 重新启动。原流最后修改于 `04:54:17 UTC`，停在 Analysis API 测试，没有 runner 或 Gradle 终态；不能继续记为运行中或已完整执行。

该全量已于 `08:20:23.988353 UTC` 封存：177 份可解析 XML 共 1,349 项，1,301 通过、45 失败、3 跳过，输入无漂移；Analysis API 日志中尚未形成完整 XML 的失败不混入该计数。独立从 tar 原字节核对全部 class/name/report/failure 库存通过，`complete=false`、`exitCode=null`、`end=null`。本地 `build/pr17-evidence/interrupted-ci-full-fbec374fd-r2/evidence.tar.gz` 的 SHA-256 为 `0de40dbd8daa8e56fd5c712fe6851d3a3ff95f0ff5dd9d762f1f10c50e863d8c`。这 45 个原 XML 失败对同 SDK main 的完整 key 为 15 个同 key 失败、30 个无覆盖；没有覆盖不证明历史失败或集成回归。后续完整验收仍须新窗口，不能拼接这些中断结果。

接续检查已取得远端 `f25b19230bdcc472ce68d11b377aef87c417d344`，包含 `fd482a1bf` 的正式 flatc 下载校验和 CI 缓存修复及独立冷下载证据。保留双方交接记录并快进接续；新的定向和全量输入取接续后的完整受测 SHA。后续驱动通过当前用户的 Windows 手动运行任务托管，独立于 Codex 终端进程；没有定时或循环触发。各窗口仍由原 runner 冻结输入、串行执行真实任务并在终态后自动封存。

定向唯一 R41 key 在 main `200142275d` 的 SDK 1.1.0 原工件中无覆盖；合并前 R41 528/529 的记录已观察到同一测试失败，但不能用缺 key 或同名失败证明相同根因。完整窗口按原 class+testcase ledger 逐条对照 main/R41/R42，尚未完整执行或未覆盖的项继续单列。真实当前 Core 输出定义产品、逐 use/FILE 授权按 [完整设计门](../validation/pr17-resume/core-definition-design-gate-20261201.md) 和 [官方证据](../validation/pr17-resume/core-definition-evidence-20261201.md) 保留实施入口；不按包名改 CURRENT、不删 imports、不造 Object/Any 或把未加载正文记为 body=0。原 70 项/P0–P10、完整 SOURCE S0–S7 和 H6 余额仍按原记录保留，PR 不合入。

## 2026-11-30 当前提交完整前端模块回归（跳过所有后端）

在当前 PR SHA `7b6f943159cacabba738da630053bb9a02e0e921` 上重新运行完整 `:compiler:frontend:test`，验证前一节的 CJMP/CJO 类型比较修复没有引入模块级前端回归。结果 `BUILD SUCCESSFUL in 18m 54s`；25 份 JUnit XML 共 395 项，394 通过、0 失败、0 错误、1 平台 assumption 跳过。`CjmpTwoPhaseCompilationTest` 93/93 通过。唯一跳过为 `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()`。

按用户要求，Gradle 过滤器排除 `EmitJvmExecutionTest` 和 `ChirJvmCodegenPipelinePhaseTest`，命令显式排除 CHIR/JVM codegen 的相关任务路径。实际日志 290 个任务记录中，3 项执行、131 项 up-to-date；7 条 native-compile-plugin 构建工具记录均为 SKIPPED、NO-SOURCE 或 UP-TO-DATE，后端 task action 数为 0。没有运行 Wasm/JVM/LLVM/native 编译或后端测试。Debian 13.6、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative；测试 worker heap 2 GiB，Core CJO SHA-256 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。

实际受测 SHA、运行环境、命令、成功 dry-run、Gradle 原始流、25 份 JUnit XML、结果 JSON、逐任务审计和 SHA-256 清单保存在 [当前提交的完整前端模块验证](../validation/pr17-resume/frontend-module-current-7b6f943/)。本结果关闭“修复后完整前端模块未复验”的事项；不关闭 R41 Core 定义产品、原 70 项/P0–P10、完整 SOURCE 交付、主分支同 key 对照等其余验收。LSP 仍由用户本地处理，PR #17 保持 Draft。

## 2026-11-30 跳过后端后的 CJMP CJO 匹配回归修复

用户要求本轮跳过所有后端工作；本节只记录前端匹配、序列化、providers 定向结果，LSP 继续由用户本地处理。

在 PR 分支基线 SHA `3b14a78f16b886dfd2b607a24eabcaa4b41077a8` 上，原始 PSI CJO 继承用例复现额外的 `SPECIFIC_HAS_DIFFERENT_SUPER_TYPE [249,327)`。临时只读探针比较普通 SOURCE、CJO 加载和 specific SOURCE 的父类型参数，确认三方参数绑定正确；差别是 CJO 反序列化使用固定 library symbol lookup tag，specific SOURCE 使用本地 symbol lookup tag，通用类型检查器因此将同一个已实际化名义声明判为不同构造器。探针随后完整撤销，生产测试源码、输入正文、断言与一致性检查均未修改。

修复复用现有 CJMP exact-family counterpart 授权逻辑：`cjmpTypeComparisonContext` 只在 Source 且 specific compilation 时创建比较上下文；它继续验证 class id、specific/common 状态、模块依赖、物理根声明和 `CjmpFamily` 的精确配对关系。它用于匹配上下文中的参数类型相等、返回类型等价/子类型和约束子类型检查，以及已存在的 extend-key 等价比较。Library、ordinary Source 与未启用 CJMP specific 的情况仍返回原 session type context；没有按包名或 ClassId 授权名义相等。生产改动限于 `CfirCjmpExtendKeySemantics.kt`、`CfirCjmpMatcher.kt`、`CfirCjmpMatchingContext.kt`。

| 定向组 | 结果 |
| --- | --- |
| CJO inherited counterpart collision，PSI 与 LightTree 各自完整测试类 | 30/30 通过；此前各有 1 项失败的 `inheritedCounterpartMarkerCollisionAndDefaultBit` 现均通过，原诊断期望保留。 |
| 三模块组合定向：9 个序列化类、1 个 provider 类、10 个 SOURCE/消费类 | 258 项：257 通过、1 失败、0 错误/跳过。20 份 XML 已独立复核。 |
| provider `CfirExportAnalysisInputSnapshotTest` | 64/64 通过。 |
| SOURCE/分析类 | 58/58 通过，包含 PSI 和 LightTree 的 canonical graph、expression export、frozen types 及上述 CJO 消费用例。 |
| 序列化类 | 136 项：135 通过；唯一失败仍是 R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 的原 `metadata.imports.isEmpty()` 断言。PR 描述的合并前 R41 窗口也已记为 528/529、唯一同一测试失败，因此目前证据不支持把 R41 归类为本次集成新回归。未修改断言、官方 Core 输入、正文或一致性检查。 |

组合定向运行于基线 SHA 加以上未提交生产补丁；补丁 SHA-256 为 `9581b9bfb5b4445f3e2e86ce0d991eaf3a8efafb87279bf154aab10ea5878f94`。单独 PSI/LightTree 复验 `BUILD SUCCESSFUL in 7m21s`；组合定向 `BUILD FAILED in 13m52s`，唯一测试失败为上述 R41 断言。环境为 Debian 13.6、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative；测试 worker heap 为 2 GiB。Gradle 流记录 454 个任务条目，其中 8 个任务名包含 native/CHIR 关键词，全部为 SKIPPED、NO-SOURCE 或 UP-TO-DATE，0 个执行 task action；CHIR/JVM codegen 编译、运行任务路径显式排除。命令、环境、原始日志、20 份 XML、XML 复核和逐任务审计保存在 [本轮前端定向证据](../validation/pr17-resume/frontend-supertype-current-3b14a78/)。

R41 Core 定义产品与逐引用 `CURRENT` 授权仍 OPEN；该失败不能通过删 import、放宽断言或按包名授权来消除。完整 SOURCE→CJO→正式消费链、原 70 项/P0–P10、主分支同 key 回归与其余全量验收仍 OPEN；本轮跳过 Wasm/JVM/LLVM/native 后端工作，PR #17 保持 Draft。

## 2026-11-30 前端定向：CJO、FullId、providers 与双解析器消费

在 PR SHA `2d5127bdd326c2bdcdd32502d830f356f1514a35`（代码与 `587004dfa6b2d24f94850919ad152d139f4bdc11` 等价）运行三组前端定向：`cfir:cfir-serialization` 选定 9 个 CJO/FullId/SOURCE 类，`cfir:providers` 的 `CfirExportAnalysisInputSnapshotTest`，以及 `cfir:analysis-tests` 选定 SOURCE→CJO 正式消费和 frozen-type 类（含 PSI 与 LightTree）。总计 20 个测试类、258 项：255 通过、3 失败、0 错误/跳过；`BUILD FAILED in 10m 33s`，失败均为断言，不是构建失败。

- R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 仍在原第 255 行 `metadata.imports.isEmpty()` 失败。原断言、Core 字节、正文及一致性检查未改。
- `CfirCjmpStoredMemberInstantiationCjoTest` 与 LightTree 变体各有 15 项；两者同一项 `inheritedCounterpartMarkerCollisionAndDefaultBit` 失败。原期望只有 `GENERIC_INSTANTIATION_CAUSES_AMBIGUOUS_FUNCTIONS` 与 `REDUNDANT_MODIFIER_FOR_TARGET`，实际多出 `SPECIFIC_HAS_DIFFERENT_SUPER_TYPE`，范围 `[249,327)`。这是真实诊断差异，尚未证明它由本次合并引入；没有改 fixture、期望或生产代码。处理器后续的“必须完成 12 fixture”断言也是前一检查中断后的伴随失败，不另计一个 testcase。
- `CfirExportAnalysisInputSnapshotTest` 64/64 通过。其它所选 CJO/FullId/序列化与 PSI/LightTree SOURCE 图、表达式、冻结类型用例未报告失败。

环境为 Debian Linux、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative；测试 worker heap 临时设为 2 GiB。显式排除 CHIR `:chir:chir-tree`、`:chir:cfir2chir` 和 JVM codegen `:compiler:jvm-codegen` 的 18 个任务路径，实际后端路径任务数为 0。Gradle 共 144 项 actionable（7 executed、137 up-to-date）。命令、dry-run、实际日志、20 份新鲜 JUnit XML、逐任务审计和校验和保存在 [前端定向归档](../validation/pr17-resume/frontend-targeted-2d5127bdd/)。

下一步只在前端定位两项尚未分类的失败，保留诊断/SOURCE 期望并用同 key 对照确认回归来源；不启动 Wasm/JVM/LLVM/native 后端工作。原 70 项/P0–P10、完整 SOURCE 交付及主分支回归保持 OPEN；LSP 由用户本地处理，PR #17 仍为 Draft。

## 2026-11-30 前端模块完整复验（跳过所有后端工作）

在 PR 分支 `codex/cjmp-main-integration` 的 SHA `63d293ac9c1d32b91be3c274367c0976b10c2996` 上运行完整 `:compiler:frontend:test`。该 SHA 相对代码等价 SHA `587004dfa6b2d24f94850919ad152d139f4bdc11` 只有文档/验证归档变更，没有生产代码差异。运行 `BUILD SUCCESSFUL in 19m 19s`；25 个 JUnit 类共 395 项，394 通过、0 失败、0 错误、1 跳过。唯一跳过是 `MacroPackageCompilationOrchestrationTest.externalCjcOrchestratorUsesCompactCacheForLongWindowsProjectPath()` 的平台 assumption。`CjmpTwoPhaseCompilationTest` 的 93 项全部通过，该类用时约 10m02s。

Linux 环境为 Debian、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。为完成此前 512 MiB worker heap 下发生 OOM 的套件，本次 init script 将测试 worker heap 临时设为 2 GiB；这是自定义 Linux 复验，不等同于 CI 默认配置。过滤器排除了 `EmitJvmExecutionTest` 与 `ChirJvmCodegenPipelinePhaseTest`。命令显式排除 CHIR `:chir:chir-tree`、`:chir:cfir2chir` 和 JVM codegen `:compiler:jvm-codegen` 的 18 个任务路径；实际 Gradle 流中这些后端路径任务数为 0。日志里有 7 条 `gradle-build-conventions:native-compile-plugin` 构建工具任务，状态为 SKIPPED、UP-TO-DATE 或 NO-SOURCE，没有调用 native compiler。Gradle 共记录 290 项任务，其中 134 项 actionable（1 executed、133 up-to-date）。

实际受测 SHA、JDK/SDK/Gradle 版本、命令、init script、dry-run、完整 Gradle 流、25 份 JUnit XML、逐任务核对及 SHA-256 清单保存在 [前端模块完整复验归档](../validation/pr17-resume/frontend-module-filtered-2g-63d293/)。本结果关闭此前“前端模块整套尚无完整终态”的状态，但不关闭 R41 Core 输入单测（原 `metadata.imports.isEmpty()` 仍失败）、原 70 项/P0–P10、完整 SOURCE 交付、`cfir:analysis-tests` 全量或主分支同 key 回归。按用户要求不启动后端工作；LSP 继续由用户本地处理，PR #17 保持 Draft。

## 2026-12-01 当前远端接续与 Linux 回归

本轮初始从远端 `64e320ce17dacdc8f15a317a01a09bd5350d30b6` 接续，保留其完整首轮结果；验证期间远端推进至 `464e051c1`，新增前端/LSP/宏修订已纳入后续候选，随后 `587004dfa` 的 R41/R42 记录亦完整保留。原初始 SHA 包含旧交接 `c4fc448c575b7d96a5fe258639d96aa54aec8d64`。共同基线 `6b6573fd9`、已合入 main `200142275d824efcb4d24f5f835e0376b0a357ad` 和已解决的 332 个初始冲突路径不重新处理。原主 checkout 留在 main，IDE 配置和未跟踪文件保持；旧实现工作树的 CJO/provider/交接修改也未搬移或覆盖。新工作树仅承接当前远端。

实际 Linux 工具链为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、官方 SDK 1.1.0 cjnative、LLVM 14、真实 flatc 25.2.10、Node.js 24.19.0。旧 flatc 包装器虚报版本，已用正式二进制替换验证输入，SHA-256 为 `7f440daf84bb9dbff08492a3e22db3fb7848e6c99789a989a482ada332e0c48c`。Wasm 和 CI 定向均使用显式 executable 路径，不改变原测试断言。

首轮 SHA `64e320ce1` 的 Wasm 生产编译成功，6/6、0 跳过，包含 Core/WASI 实际执行、入口/terminator、POWER/按名内存操作和 RawArray 固定布局拒绝；原 H6 余额不关闭。成功窗口 `wasm-64e320ce1-r3` 用时 4m49s，输入无漂移。旧缓存锁失败的两个前置窗口保留为 0 项测试结果。完整日志、命令、环境和 XML 在本地 `build/pr17-evidence/wasm-64e320ce1-evidence.tar.gz`，SHA-256 `36ce881f04ce1611a68abc0bc191b0674d803de0f5c50d691eb32aaf0a1d7791`。

首轮 SHA `64e320ce1` 的完整 CI 定向 `ci-targeted-64e320ce1-r3` 已结束，36m59s，444 项中 443 通过、1 失败、0 跳过，输入无漂移。序列化部分 164 项中 163 通过。原七项 `ExceptionTransferNode` 用例全部通过，两组 DFA 生命周期合计 24/24；catch/finally/资源清理、正常调用成功前异常输入和原一致性断言保持。PSI/LightTree SOURCE→CJO→正式消费、FullId、providers、限定快照、词法高亮和 CFG 均通过。唯一失败仍是 R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 在 `metadata.imports.isEmpty()`，255 行；后续全量终态另行记录，不把此定向窗口记成整仓通过。

R41 已沿真实当前定义输入复核：原 Windows Core 测试资源自报 **1.0.5**、格式 **0.1.0**，不是宿主 SDK 1.1.0。官方 v1.1.0 的 60 个真实 Core 源文件以 `--no-prelude` 重编译成功，nominal/generic FullId 为 CURRENT，仍因声明 Position 保有 `imports=[std.core]`。因此定义引用与位置来源分别核验，原 emptyImports、Box/CType、五 builtin/泛型/属性及正文断言保持。新增三项正式限定 snapshot 回归覆盖 Object/Any 的选中与借用、真实 Box<T> 自有泛型/F、原 CURRENT 类型与外部 FILE/Position 的不同身份；生产当前定义产品仍按完整入口推进，不按同包名改身份或过滤 imports。

新的 [官方证据及实施入口](../validation/pr17-resume/core-definition-evidence-20261201.md) 与 [限定设计门](../validation/pr17-resume/core-definition-design-gate-20261201.md) 保留全部 owner/逐 use/FILE 授权合同。官方命令、60 源、诊断、CJO 和独立解码器的本地归档 SHA-256 为 `796189e49c14d8095e807157f8f17eb361291b14e865f7242767a13a8df445ff`。

已取回 main `200142275d` 的 SDK 1.1.0 原 Actions 工件：run `46109990741`，artifact `15252265476`，原 ZIP SHA-256 `deecd8dcc75eb6ab0d73bff0f36a05cbb441a12c0274ffbd8bc67ce7129a9975`。按 class+testcase 的完整 key 对照，历史 R41/R42 无覆盖的 key 不推断为通过。当前远端的 `main-tests` run `46448024547` 和旧 run `46445174474` 均已取消；只当作部分/基础设施证据，不作为全量通过。

`82711eb5f87ec74afd8aff40344059f5005c40ce` 是重接 `464e051c1` 后的首个本轮候选。联合窗口 `ci-targeted-82711eb5f` 已正常结束，26m28s，实际执行 286 项全部通过；包含 Wasm 6 项和两 parser 的 SOURCE/正式消费。序列化测试编译被新增用例 151 行的接口类型推断阻断，因此该模块没有本窗口的新 XML，不能复用旧 164 项计入。该新增断言已改为先验证 `CjoSourceGraphPublicationOwner` 能力再核物理身份，原断言与生产代码不变，完整序列化/七项 flow 和新增三项仍待修订提交复验。源码、SDK 和 JNI 前后指纹无漂移。

同窗口文档门禁报告 195 项；同工具链、原远端 `464e051c1` 的独立 `documentation-baseline-464e051c1` 窗口也报告 195 项，逐条记录相同，本轮新增文档没有新增违规。原历史链接/anchor 余额保留。封存脚本 [archive-linux-window.py](../validation/pr17-resume/archive-linux-window.py) 核验原 XML 的完整 class/name/report/failure 库存和计数，不覆盖旧证据；后续窗口同时记录 SDK、JNI、真实 flatc/Node 和开始/结束 SHA。

修订候选 `917690b961566b0e3ecad361cdc1309baf02072f` 的三个新增 Core 限定 snapshot 用例正式通过，1m12s，3/3、0 跳过，源码/SDK/JNI 无漂移。原 XML、环境、命令和 Gradle 流归档于本地 `build/pr17-evidence/core-snapshot-917690b96-evidence.tar.gz`，SHA-256 `436d6cafe1fef1be18314bfdb33ce22725f4bf3166b9c9d8717b5ddc886bc875`。该结果不包含 R41 原 producer 用例，不关闭当前定义产品或逐 use/FILE 输出授权。`587004dfa` 新记录中的两个错误相对链接已修为真实 `../validation/` 入口；完整定向和全量仍待下一窗口。

`004568b99b1dab709c6952f89f4a151833043f9e` 的完整 CI 定向及 Wasm 联合窗口已结束，16m19s，453 项中 452 通过、1 失败、0 跳过，无测试编译错误。序列化 167 项中 166 通过，原七项异常 flow/两组生命周期 24/24、新 Core 限定输入 3/3、Wasm 6/6 均通过；两 parser 的 SOURCE/CJO/正式消费、FullId、providers、限定快照和词法高亮通过。唯一用例失败仍为 R41 原 `metadata.imports.isEmpty()`，文档门禁的历史 195 条另列。源码、SDK 和 JNI 的前后指纹及开始/结束 SHA 一致。原 XML、环境、命令、流和完整逐文件哈希在本地 `build/pr17-evidence/ci-targeted-004568b99-evidence.tar.gz`，SHA-256 `e2184e8f723960ce90a2ed5f7471177a5c396afc2a9ca25f0f938179ae127f75`。

同 SHA 完整 `test --continue` 于 `2026-11-30T20:15:47.264461Z` 串行接续，窗口为 `build/pr17-resume/ci-full-004568b99`。`2026-12-01T02:39:22.000870+00:00` 接续检查确认 WSL 已重启，原 runner/Gradle 进程与会话均不存在；日志最后停于 LLT PSI Call 的 `testCall22`，无 `BUILD` 终态或 runner `results.json`。已按 [中断窗口封存程序](../validation/pr17-resume/archive-interrupted.py) 归档实际输入、原始日志和生成的 XML，结果明确为 `complete=false`、`exitCode=null`、`end=null`，不能记为运行中或完整全量完成。

中断归档的部分 XML 为 4,383 项：4,126 通过、254 失败、3 跳过，输入无漂移。本地 `build/pr17-evidence/interrupted-ci-full-004568b99/evidence.tar.gz` 的 SHA-256 为 `2a1a6acfd4268c41211f99043c3be94317911c2a823bf5a878437176617f4a41`。此前运行期间的部分完整 key 对照为 main 同 SDK 45 个同 key 失败、159 个同 key 通过、50 个无覆盖；同 key 不证明同根因，无覆盖不归类为历史失败或集成回归。Analysis API 的原声明归属断言失败和真实 CJO header 装载线程抓样已保存；原测试未删、未跳过或改期望。后续须在接续后的实际 SHA 新开定向与完整窗口，旧窗口计数不计为新提交验收。

全量期间远端先推进到 `63d293ac9`，该段变化仅为交接及 R41/前端验证档案，生产代码未变；证据已独立按 Git 原字节取回，本地 `build/pr17-evidence/remote-r41-front-63d293ac9.tar` 的 SHA-256 为 `25d2b7cbf49b964176cb870ac645adcdeafa28c88e325282b38ea02cba0f0e42`。本次同步再核远端为 `d8ea8d7225bc788b0ba8bc30b84520d8f76d4efd`，新增 `3b7ff29d1` 的 CJMP exact-family 类型比较生产修复及其前端验证档案；这些远端记录完整保留，不将旧 `004568b99` 结果升级为新提交验证。远端跳过后端的前端窗口按其原范围单列；本任务的 Wasm 和完整 `test --continue` 仍待接续后的实际 SHA 复验。原 70 项/P0–P10、完整 SOURCE S0–S7、R41/R42 和 H6 的剩余工作及下方实施入口全部保留，PR 保持 Draft。

## 2026-11-30 当前 PR SHA 的前端 R41 复验

在 PR 最新 SHA `464e051c167121215c99d932a42f8eaf3bee18e3` 上，重跑 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots`。结果 1 项、0 通过、1 失败、0 跳过，`BUILD FAILED in 4m 15s`；191 个任务中 12 个执行、1 个来自缓存、178 个 up-to-date。用例仍在保留的 `metadata.imports.isEmpty()` 断言失败（测试行 255），未改源文本、期望或一致性检查。故 R41 当前 Core 定义产品和逐 use `CURRENT` 授权仍未完成；该单例不能代表完整前端回归。

为缩小失败观察，另有一个临时测试打印探针随后已完整撤销；同一断言不变，运行值为 `metadata.imports = [std.core]`。该探针只确认包前缀，没有识别具体目标边，也不授权把所有同包引用改成 `CURRENT`。探针窗口是 1 项原断言失败、用时 1m13s；独立日志与 XML 同存于下方归档中，probe Gradle 日志 SHA-256 `d0ac0c2975c9463124f357de9cd19dca16c76775c8949a5bda6d920d1ccbc7c9`。测试源码已核回 HEAD，无 diff。

环境为 Debian 13.6、Temurin 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative；`std.core.cjo` SHA-256 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。JVM codegen 与 CHIR 显式排除；dry-run 和实际日志均无 Wasm、LLVM、native compiler、linker 任务。命令、环境、Gradle 流、dry-run 和 JUnit XML 已封存于 `/workspace/work/cjmp-pr17/validation/r41-core-test-464e051c1-evidence.tar.gz`，归档 SHA-256 `8f7aaca1ec1dd34762d481c7850f14e1e8d8c5c036b287d16812dabb9361fe49`；原 Gradle 流 SHA-256 `0336113fddb303c359b734d4c77ceda5e5b777710ae93310d14da30136fbb097`，JUnit XML SHA-256 `e590602e72e7231e7c76d3d2f59039f6e3bc33486558c82089f7d90f8f51fe47`。继续按 [Core 定义映射](../validation/pr17-resume/core-definition-kotlin-mapping-20261130.md) 与 [官方语义边界](../validation/pr17-resume/core-definition-official-authority-20261130.md) 接续；不得造 Object/Any 壳、按包名授权 `CURRENT` 或把未加载 body 当不存在。

## 2026-11-30 当前分支 R41 前端复验（显式跳过全部后端）

在分支 HEAD `587004dfa6b2d24f94850919ad152d139f4bdc11` 上，只运行 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots`。终态为 1 项、0 通过、1 失败、0 错误/跳过，`BUILD FAILED in 2m 28s`；失败仍位于测试第 255 行原有 `metadata.imports.isEmpty()` 断言。仓库测试源、assertion、Core 字节及一致性检查均未修改。该测试读取的官方 Core 夹具是 `cfir/cfir-serialization/testResources/cjo-sdk/windows_x86_64_cjnative/std/std.core.cjo`，SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`；它与上一节的 Linux SDK Core 是不同输入，不能混记。

Linux 工具链为 Debian、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。当前目标 dry-run 枚举出 18 个 CHIR/JVM codegen 任务，实际命令逐项排除；实际日志 431 条任务记录中后端任务为 0，Gradle 191 个任务里 9 个执行、182 个 up-to-date。一个先前未加排除参数的中断尝试确实执行了 `:chir:cfir2chir:compileKotlin`，但在测试任务开始前被中断；该偏差已如实记录，本次终态测试没有执行任何后端任务。

命令、环境、dry-run、实际 Gradle 流、JUnit XML、逐任务核对及 SHA 清单存于 [当前 R41 证据目录](../validation/pr17-resume/r41-backend-excluded-587004d/)。实际 Gradle 流 SHA-256 `1bb4a7cd3139d47bc7da9d88d84749f233351ad04f02b999a965c4cb59774823`，JUnit XML SHA-256 `97741bc54998fbf7d2becbd67a9ebd4c1ed9a71cf82f98e8289e1769866a5182`。R41 Core 定义产品和逐引用 `CURRENT` 授权仍未完成；这项单测失败不关闭原 70 项/P0–P10、完整 SOURCE 交付清单或其它前端回归。

## 2026-11-30 前端模块回归的部分结果及范围更正

在 `587004dfa6b2d24f94850919ad152d139f4bdc11` 上启动 `:compiler:frontend:test`，排除 `EmitJvmExecutionTest` 并用 `-x` 排除 dry-run 发现的 18 个 CHIR/JVM codegen Gradle 任务。任务运行 19m53s 后因 `Gradle Test Executor 1` 的 `Java heap space` 终止，模块结果不完整。当前 JUnit 报告为 297 项：295 项有成功记录、2 项跳过、0 项报告失败/错误；这只是终止前生成的部分报告，不能标成全模块通过。

事后检查测试源码发现，本次过滤遗漏了 `ChirJvmCodegenPipelinePhaseTest`。其中两个测试会启用真实 JVM codegen 并断言 `.class` 文件产出；它们在该窗口内均执行并通过。这属于用户要求跳过的后端工作，是本次范围执行错误；虽然实际 Gradle 任务流中没有 `:chir:` 或 `:compiler:jvm-codegen:` 等后端项目任务，也不能据此声称没有做后端工作。两项 codegen 结果不计作前端验证。后续前端全模块重跑须同时排除 `EmitJvmExecutionTest` 与 `ChirJvmCodegenPipelinePhaseTest`，并继续排除全部后端 Gradle 任务。未改生产代码、测试期望或测试正文。

完整命令、环境、dry-run、实际流、297 项部分 JUnit XML、报告页、SHA 清单及任务范围核对存于 [前端模块部分回归证据](../validation/pr17-resume/frontend-module-partial-587004d/)。实际受测 SHA 为上述 `587004d`，环境为 Debian、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。原 70 项/P0–P10、SOURCE 交付清单和完整主分支回归继续开放。

## 2026-11-30 R42-c providers snapshot 复验

在 `ee4b8a8dfb52a542641e213e4de3227970c66d6d` 上重跑 `CfirExportAnalysisInputSnapshotTest`，64/64 通过、0 失败/错误/跳过，`BUILD SUCCESSFUL in 1m26s`。PR 描述 R42-c 指出的五个 alias fixture 初始化样本包含在该类中并全部通过；fixture 已注册 `CfirLanguageSettingsComponent` 和 `TypeComponents`。本结果关闭这五个已知夹具失败在该测试类中的失败记录；不替代其它 providers/definition snapshot、R41 Core 或全前端回归验收。

该窗口 135 个 Gradle 任务中 18 个执行、19 个来自缓存、98 个 up-to-date。Temurin 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。JVM codegen 与 CHIR 显式排除；dry-run 和实际日志无 Wasm、LLVM、native compiler、linker 任务。原命令、环境、任务图、Gradle 流和 JUnit XML 归档于 `/workspace/work/cjmp-pr17/validation/providers-snapshot-ee4b8a8-evidence.tar.gz`，SHA-256 `2cfb84d58b5553c021d6622e661043fec187d19ecf51b187f782fd33fe3c1ad4`；Gradle 流 SHA-256 `1c0f42765deb9260a77a8daccbb24109db52165284efbc0e1719d3d51d45240b`，JUnit XML SHA-256 `23282a9e55f57fc564bfc2b4f1351bca517c58e537568d3cbac35815f3f2c6dc`。

## 2026-11-30 按用户要求跳过后端的前端接续

本轮继续验证 SOURCE/CJO、CFIR、providers、flow 和 LSP。用户要求跳过所有后端工作。本轮没有启动 Wasm、JVM codegen、LLVM、native/link 等后端 Gradle 任务；但我误把 `:compiler:frontend:test` 的任务图当成了纯前端套件。该套件包含 `EmitJvmExecutionTest.compiledProgramExecutesClassMethodAndWhileLoop`，实际触发一次 JVM 编译/执行并在 `EmitJvmExecutionTest.kt:170` 以 `PipelineStepException` 失败。这违反了本轮范围要求；发现后我停止该套件，不再启动任何后端执行用例。之后的测试均通过筛选具体前端用例并排除 JVM codegen 任务执行。本文下方历史记录中的后端结果仍是各自窗口的历史事实，不代表本轮重新执行。

代码验证以 `647d489f92cb2632d87f69cc2e20304d8a2f6bee` 为最新 SHA；LSP 宏导航定向在其祖先 `16169b2238f7d0a95393ea8a52813e7d0e36f4c4` 执行。Linux 环境为 Debian 13、Temurin JDK 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative；Core 输入 SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。

| 前端定向 | 实际受测 SHA | 结果 |
| --- | --- | --- |
| SOURCE/CJO 序列化、FullId、限定 definition snapshot、providers、resolve、分析测试、frontend source 生命周期 | `647d489f92cb2632d87f69cc2e20304d8a2f6bee` | 404 项：403 通过、1 失败、0 错误/跳过。唯一失败是已知 R41 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()`，仍落在原 `metadata.imports.isEmpty()` 断言；原断言、Core 输入和一致性检查均保留。 |
| `compiler:frontend:test` 模块套件 | `fab1247d72022c36549d626f05f1dabf1b1639ba`（代码与 `647d489` 相同；该 SHA 仅追加交接文档） | 399 项：316 通过、82 失败、1 跳过。失败包含生命周期/宏编排用例；多项 lifecycle 断言报告 `CFIR_NO_CORE_OBJECT`。该完整套件没有同 SHA 的 main 同 key 对照，不能据此断言这些失败是集成新回归。套件包含上述一次超出范围的 JVM 执行用例。 |
| `cfir:analysis-tests:test` 模块套件 | `fab1247d72022c36549d626f05f1dabf1b1639ba`（代码与 `647d489` 相同；该 SHA 仅追加交接文档） | 9,549 个测试的生成套件运行超过 33 分钟后被手动中断，任务没有终态、没有全量计数；退出码 130 是中断状态。过程中 `CfirAnalysisDiagnostics2PsiTestGenerated` 已输出部分 golden 失败；不将该部分输出计为完整回归结果。 |
| 父构造初始化、native 初始化诊断、constraint-bound/providers 生命周期 | `b36cb3eb46d2e7e01da0007eb360638d5375fc66` | 70/70 通过：36、16、18 项分别通过。先前全套的 70 个失败由这三组测试漏加 SDK `std.core` classpath 导致；补上正式 SDK 选择和宿主 stdlib root，保留原源码和诊断断言。 |
| 宏 artifact 编排、宏构造架构守卫、CLI dependency provider | `865d93ac7` | 64 项：63 通过、0 失败、1 个 Windows 专用路径用例跳过。宏扩展名和 SDK host 改为当前平台值；守卫只检查 native `convertIfAvailable` 函数体；默认 regular provider 在 common 精确路径后接收剩余路径。 |
| PSI/LightTree 宏片段可见性 | `647d489f92cb2632d87f69cc2e20304d8a2f6bee` | `CjmpMacroExtendPrefixRawCfirTest` 15/15 通过，覆盖根片段默认继承 carrier 可见性、显式 `internal` 优先，以及嵌套局部声明保持 Local。 |
| 原七项异常 flow 与两个生命周期类 | `647d489f92cb2632d87f69cc2e20304d8a2f6bee` | `CfirDataFlowPositionLifecycleTest` 17/17、`CfirDataFlowLifecycleTest` 7/7，共 24/24 通过；原七项 key 全部通过。 |
| LSP 宏展开 definition/hover | `16169b2238f7d0a95393ea8a52813e7d0e36f4c4` | 3/3 通过，原 `public` hover golden 保留。 |

三个 `647d489` 窗口的 Gradle 原始日志、环境、退出码和 JUnit XML 分别归档在 `validation/frontend-regression-647d489/`、`validation/cfir-macro-visibility-647d489/`、`validation/flow-lifecycle-647d489/`；LSP 证据在 `validation/lsp-macro-navigation-16169-verified/`。本轮 `compiler:frontend` 整套日志、命令、环境和 JUnit XML 归档在 `validation/analysis-frontend-full-647d489/`；XML SHA-256 `403692088562ec769b507d3a32afbc8d777d769802f8b5275ce2db85e47a06b5`，Gradle 流 SHA-256 `f984824ba8310c7666c618a4cc766a82a637c9c0ec5865b346232e265e3d6216`。`cfir:analysis-tests` 这次终止状态仍为 130，原因是 9,549 项长跑由我中断。

`b36cb3eb4` 和 `865d93ac7` 的定向验证档案分别在 `validation/frontend-lifecycle-sdk-fix-b36cb3eb4/` 与 `validation/frontend-nonbackend-fixes-865d93ac7/`，包含命令、环境、Gradle 日志和选定 JUnit XML。前一档 XML SHA-256 `0d491f3f13e6be594f7138c3b0083133b7ec2cfdea58117eac7d8669608e40a4`、Gradle 流 SHA-256 `ba6524b8cb5b496f8c2ff16ca79182d09e322920d0d176ad90692a5a727fbf67`；后一档 XML SHA-256 `62cd1544a9f8427743eeb2c6c752932d5c1a6ae927fb7f55a3226e37078a340c`、Gradle 流 SHA-256 `681088059f6860a69fd4761e206a074d83adecb2a83fface008e5ff45d69f560`。两档均在 Debian 13.6、Temurin JDK 21.0.13+9、Gradle 9.4.0 执行；生命周期组用 SDK 1.1.0 cjnative 与 Core SHA-256 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。宏 artifact 组为验证缺 SDK 及 fake-SDK 分支而显式清除 `CANGJIE_HOME`，测试自身提供 fake CJC/SDK。

对原 399 项 `compiler:frontend:test` 的 82 个失败，当前已将其中 81 个非后端失败用例分组重跑并通过；剩下那一个是会调用 JVM 执行管线的 `EmitJvmExecutionTest`，按用户要求未再次运行。完整模块套件没有在 `865d93ac7` 上重跑，因此不把选定定向计数拼成全模块通过。剩余工作包括 R41 Core 实际定义产品与逐引用 `CURRENT` 授权、SOURCE 的完整交付入口、原 70 项/P0–P10、未完成的 9,549 项 `cfir:analysis-tests` 全量及主分支回归。PR #17 继续保持 Draft，等待最终审阅和合入确认。

剩余工作仍包括 R41 Core 实际定义产品与逐引用 `CURRENT` 授权、SOURCE 的完整交付入口、原 70 项/P0–P10、完整主分支回归及交接中列出的其他未关闭事项。此定向窗口不能替代完整全量；PR #17 继续保持 Draft，等待最终审阅和合入确认。

## 2026-11-30 spawn6 CFG 修复接续

`530780a44` 的同 key 主分支对照发现 `cfir/analysis-tests/testData/llt/concurrency/spawn6.cj` 是一项集成回归：原断言应同时报告 `spawn {}` 的 `TYPE_MISMATCH` 和拼错的 `spwan` 的 `UNRESOLVED_REFERENCE`。分析在后一个调用的参数映射失败后抛出异常，导致两个诊断都未完成。调用预检查已通过结构化失败状态将该 lambda 标为 `isInsideFailedArgumentMapping=true`，按既有规则不解析其正文；CFG 却无条件要求每个 postponed lambda 都有正文图。

`6e3ad1861` 只在“正文图缺失且已有参数映射失败标记”时沿已有 split/exit 路径结束 lambda bookkeeping，不伪造函数图或解析正文，并清除 capture 登记。正文图存在时仍走原 CFG；未标记失败而缺图时仍触发原不变量检查。修改在 `cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/dfa/cfg/ControlFlowGraphBuilder.kt`。

该修复尚待正式测试。`8c144f34a` 的正式 Linux Gradle PSI/Analysis API/宏/LSP 联合窗口已结束，18m50s，110 项中 109 通过、1 失败、0 跳过：PSI 73/73、宏进程 3/3、Analysis API 9/9、LSP 24/25。唯一失败是 `LspMacroExpansionHoverIntegrationTest.definition and hover see macro generated declaration` 在 definition 请求处因 `ExecutorUnavailable` 未取得结果。该 SHA 早于 SDK 宿主库目录修复；同 key 的 main 旧 XML 在取得 definition 后失败于 hover `public`/`internal` 结果不符，失败阶段不同，保留原断言和正文。报告归档 `validation/focused-8c144f34a/test-results.tar.gz`，SHA-256 `24bb43bb3ee4fb6e6538ba3a63c1c40690bd1e4cbb172d25d7b5365b95cd1d42`；完整 Gradle 日志与环境在同目录。

`658c75bb8` 的正式宏构造树/真实 SDK/LSP 定向已于 Linux Gradle 正常结束，用时 10m47s，9/9 通过、0 跳过：LL macro 构造树 4/4、Unix 宏进程环境 3/3、原注解提示 1/1、真实 SDK 宏引擎 1/1。实际 SDK 主机目录修复下真实宏引擎通过。完整日志、环境和命令在 `validation/focused-658c75bb8/`；JUnit XML 归档 `test-results.tar.gz`，SHA-256 `8c793b9fdee25a1840bb1ce2c877deb0962b36f6a0cc0a5145e35aa1059f0dd2`。

修复候选 `60439fd5b0952383fc9c5ffc10d0b1b17ff295d4` 的 `spawn6` 原 PSI 和 LightTree 用例均在正式 Linux Gradle 通过，4m39s，2/2、0 跳过；原 `.cj` 和期望诊断没有修改。环境为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。完整日志、环境和命令在 `validation/spawn6-targeted-60439fd5b/`，JUnit XML 归档 SHA-256 `b3ad23dce5e8ede4b690da638c53586f5fe00c84b9b1071f8053a9cfee7e5203`。

原 hover 套件正在当前代码候选复验；之后会重跑原七项生命周期和 Wasm 定向，确认这次 CFG 修正没有改变正常 postponed lambda 流程。PR 当前 SHA 的全 SDK `main-tests` 矩阵 run `46445174474` 已过 SDK 发现和 LLVM JNI 构建，测试矩阵执行中；不得将启动或旧候选定向结果记成最终全量通过。

## LSP、宏加载和枚举引用接续

干净输入 `ffa8e0cb89f87051fb2e1f81ba5bdee364f57ea8` 的正式 UTF-8 Linux Gradle 复跑用时 8m12s。LSP 18/22、Analysis API 7/9。原参数名 golden、中文路径、位置实参期望类型、限定枚举构造实参键均通过。其余 6 项在同 SDK 的 main 同用例通过，分别为真实 SDK 宏、两个语义 token、语义 token 范围请求超时，以及本地和外库两个枚举 pattern 引用视图。原窗口和独立进程日志归档 `validation/ffa8e0cb8-lsp-followup-evidence.tar.gz`，SHA-256 `cd0d01e27e89dac33a0aa5fb35ef2bd67e0f9512d8864928b6c1a192da9880fc`。

`9c16665c2` 和 `7e9fc1718` 恢复注解及实参到源码 PSI 的身份，并由合法宏转义语法提供完整高亮范围。原注解及宏 token 用例在独立候选复跑 1/1。`12a756342` 从已完成调用的真实变量或属性符号发布函数值调用，原共享 token 用例独立复跑 1/1。`8c144f34a` 让枚举 pattern 名字映射到现有构造器引用，保留无关 PSI 重复检查。两个 pattern 用例的正式结果待收。

SDK 1.1.0 的独立原生消费端运行返回 42。LSP 宏服务的动态链接器跟踪表明，向宿主搜索路径加入跨目标目录会加载 OHOS 的 `libcangjie-std-ast.so`，继而把 Linux 的 `libc.so` 链接脚本当作动态库打开。`b82a3a1ec` 和 `f6a425eed` 按宿主平台选择 SDK 运行库目录，并保留调用环境已给的搜索路径。原真实宏快照用例和宿主环境用例的独立候选复跑 4/4。SDK 宏子进程在成功产出后出现的 `double free or corruption` 退出日志仍保留。证据 `validation/macro-host-library-candidate-evidence.tar.gz`，SHA-256 `6c1050980b28f74920e1250f11ea9f7e78645f55d3283cf9db9351b040070b54`。

候选 `8c144f34a2c229022e8b92c587ac5fe341d6579e` 的 PSI、Analysis API、宏进程和 LSP Gradle 联合定向在 `validation/focused-8c144f34a/`。生产代码 `f6a425eedba3d795b3242ed0ed89dd5fb42e7ffb` 的 [GitHub SDK 1.1.0 定向及全量窗口](https://github.com/lin-qingying/cangjie/actions/runs/46441480140) 已启动。保留原 70 项/P0–P10、R41 Core 和 SOURCE 实施入口。

`658c75bb8` 将独立宏替换槽限定在专用构造树，普通 LL 文件缓存和局部重建仍采集实际声明的注解元数据。原注解实参提示用例独立复验 1/1，日志不再出现此前的 `CfirMacroExpansionDeclarationImpl` designation 或 TYPE 异常。新用例同时检查文件级和成员级槽位归属，以及正式结构和诊断。在同一工作树排队的正式 Gradle 日志为 `validation/focused-658c75bb8/`。独立复验证据 `validation/detached-macro-construction-evidence.tar.gz`，SHA-256 `7ea24ebe170ba2493ee3b841b8457863fc465aea8f71c1151d7994cf4b74bfb6`。

## PSI 与 LSP 正式复验

Linux Gradle 在 `e6c1f043c269c45a6bcf62406e130226afbd1d7d` 正常结束，耗时 41m11s。PSI 定向 18/18 通过。LSP 全模块 249 项，225 通过、21 失败、3 跳过，先前中断窗口的解析自旋没有再出现。环境为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、LLVM 14、仓颉 SDK 1.1.0 cjnative。

同 SDK 的 `main@200142275d824efcb4d24f5f835e0376b0a357ad` 按类名和用例名对照，21 项中 16 项同样失败，5 项 main 通过。这 5 项是参数名 golden、真实 SDK 宏展开、中文路径，以及注解和函数值调用的两个语义 token 用例。中文路径在创建临时目录时触发 JVM 原生路径编码错误。真实 SDK 宏用例和 main 同样失败的 hover 用例均记录 `MACRO_CANNOT_OPEN_LIB`，尚未发布快照。同容器用原宏正文独立执行 SDK 编译，`ldd -r` 未报告缺失依赖，实际宏服务加载仍需复验。

原始 Gradle 日志、实际环境、JUnit XML、逐例 main 对照和宏动态库探针保存在 `validation/psi-lsp-e6c1f043c-evidence.tar.gz`，SHA-256 `f9ae0ee0a45f5dbc5fd0f8c4e26790870d850d148224a11cac0c279082a1b6b9`。

`549a77125` 参数映射修订通过了原参数名 golden 的独立诊断复跑 1/1，诊断夹具把请求等待时间设为 120 秒，仓库原用例保持 30 秒。保留正式 Gradle 验收状态。干净输入 `ffa8e0cb89f87051fb2e1f81ba5bdee364f57ea8` 的 UTF-8 Linux 复跑覆盖原 inlay 组、中文路径、两个语义 token、真实 SDK 宏，以及期望类型和枚举构造映射。输出目录为 `validation/focused-ffa8e0cb8/`。

## 2026-11-30 LSP 接续与调用实参映射

- `0d274099b` 修复局部内置注解导致的 PSI 自旋。两次 Linux 测试的线程抓样均见后台诊断在 `parseWhenAnnotation` 附近重复解析，同时关闭会话等待写锁。独立 JUnit 在旧 PSI 上复现了单独一行 `@Deprecated` 和带实参变体的停滞。修订保留无效声明边界和下一条语句，在后续真实词元上报告诊断，并保留注解 lambda 的原解析入口。SDK 1.1.0 原始诊断已归档。
- `e6c1f043c` 把两条真实诊断测试移入各自的临时工作区，保留诊断刷新和清除断言。用冻结依赖和候选覆盖类复验，PSI **15/15**、LSP 格式化和诊断 **5/5**。精确 SHA `e6c1f043c269c45a6bcf62406e130226afbd1d7d` 的正式 Linux Gradle PSI 定向和 LSP 全模块窗口已启动，日志在 `validation/psi-lsp-e6c1f043c/`，交接时仍在编译依赖。环境为 Temurin 21.0.13、Gradle 9.4.0、仓颉 SDK 1.1.0 cjnative。
- `549a77125` 让 Analysis API 通过现有编译产品源码对应关系发布普通调用与枚举 payload 的实参键，并让期望类型和命名实参查表采用同一源码身份。原 LSP golden 保留。修订前 `greet(1, 2)` 的形参绑定正确，返回的是不同的编译树 PSI，编辑树的精确查表失败。修订已独立编译，原 LSP 用例两次复跑超时，Analysis API 测试仍待确认。复验先选 `CangjieInlayHintIntegrationTest` 的原参数名提示用例，再跑 `AnalysisApiCfirExpectedParameterTypeTest` 和 `EnumConstructorReferenceViewsTest`。
- 两个持续自旋的旧 LSP worker 在保存线程抓样后单独终止。旧全量 `530780a44` 留存 12,741 条 XML 执行，10,838 通过、1,338 失败、565 跳过。失败中 1,089 项在同 SDK 的 main 同用例通过、62 项同用例失败、187 项未覆盖。原 LSP 窗口 `3d341445f` 留存 120 条，108 通过、8 失败、4 跳过。8 个失败中有 4 个在 main 同样失败，其余是参数名提示、两个语义 token 用例及真实 SDK 宏展开。旧窗口日志、原 XML、同用例对照、SDK 诊断和线程抓样已封存为 `validation/lsp-parser-stall-baselines-evidence.tar.gz`，SHA-256 `3cb597fffc2aa82bd7246929458fd6684901b2fb48a7f3e5d092df5ba1c66252`。
- 后续从最新 SHA 收齐全量及 SDK 矩阵，复核低级 API designation 遇到 `CfirMacroExpansionDeclarationImpl` 的异常，以及剩余语义 token 和宏用例。旧 PR 检查的 `ktlint` 报告 141,876 条，涉及 1,997 个文件。整仓检查、R41 Core、原 70 项/P0–P10、SOURCE 和 H6 实施入口继续保留。PR 保持 Draft。

## 2026-11-30 原七项异常 flow 与 Wasm

找回 attempt 8 的原始 JUnit 日志 `validation/focused-attempt-8/standalone-return-type-junit.log`。原例使用 `958828c89d6ba939c0db15603a2b5fc0f7aaea50` 的 CFG／DFA，并叠加返回类型初始化修订。以下七项均在 `CfirDataFlowPositionLifecycleTest.assertFlowsCompleted` 报 `Missing analyzer flow: ExceptionTransferNode`。对每个方法单独核对 `b0440ef8d`、`fb9c47ae5`、`530780a44` 归档 JUnit XML，七项在三个 SHA 均通过。相同七项在 Linux Gradle 复验 `b9cd5efeda555c95c5997383b3894f988699d2af` 再次全部通过，同窗口的 position lifecycle 17/17、lifecycle 7/7，同时 Wasm 生产编译通过。

| 原测试方法 | 历史复验 |
| --- | --- |
| `directLambdaUsesNaturalDeferredBodyBetweenCallEnterAndExit` | 三个 SHA 均通过 |
| `inoutLambdaModelUsesSameDeferredEventsWithoutClaimingSemaLegality` | 三个 SHA 均通过 |
| `namedLambdaUsesSameNaturalDeferredBodyAndKeepsWrapperIdentity` | 三个 SHA 均通过 |
| `namedOptionalChainOfOptionScalarRetainsNestedOptionWithoutFlattening` | 三个 SHA 均通过 |
| `namedOptionalChainScalarKeepsOriginalChainEntryAndControlReadySuccessors` | 三个 SHA 均通过 |
| `passingThrowingClosureToIgnoringFunctionKeepsCallAndOuterSuccessorLive` | 三个 SHA 均通过 |
| `unfinishedTupleNativeIteratorSourceCallAndOptionCastKeepSuccessorsControlReady` | 三个 SHA 均通过 |

Wasm 功能修订为 `e65bceaecfb0ae46165010c92980e94da7a16c8b`，测试与格式整理为 `c908402b34153f7dea97b82153da7d11ad85efaf`。旧后端拒绝 CHIR 允许的孤立未终止块，合法的 `Float64 ** Int64` 也会误报操作数类型不匹配。符号、导入、静态数据、局部变量和 dispatcher 现在使用同一份可发射块集合，保留入口、正常分支和异常目标的无终结指令诊断。合法 POWER 签名现在明确报告 Wasm Core 缺少对应 lowering。新增测试同时执行按名内存操作诊断和 RawArray 的固定布局诊断。

运行时测试调用公开 CHIR→Wasm 后端及产物写出器。Node.js 校验并实例化两个目标产物，运行 Core 导出的函数及两个分支，并通过真实 WASI Preview 1 `_start` 观察到退出码 42。可用以下命令独立复跑，`cangjie.wasm.node` 接收 Node.js 可执行文件路径。

```bash
./gradlew :compiler:wasm:wasm-codegen:test -Pcangjie.wasm.node="$(command -v node)"
```

Linux 定向窗口实际受测 SHA 为 `c908402b34153f7dea97b82153da7d11ad85efaf`，Gradle 成功退出。原七项逐例复验 7/7，所在的 position lifecycle 套件 17/17，另一组 lifecycle 7/7，Wasm 6/6。合计 30 项全部通过，无跳过。环境为 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、Cangjie SDK 1.1.0 cjnative、LLVM 14、flatc 25.2.10 和 Node.js 24.19.0。运行时用例从 CHIR 生成 Wasm，完整 H6 运行时能力按原实施入口追踪。

原失败日志、五次逐例通过的 JUnit XML 对照、本轮两次 Gradle 日志、工具链指纹和测试报告保存在 `validation/flow-wasm-pr17-evidence.tar.gz`，SHA-256 `1ac891e204659b7bf41bd4a7cbd370474e0e60f41288eba437e45760c0eb4ab0`。本轮两项定向范围无剩余失败。整仓全量、R41 Core 及原 70 项/P0–P10 和 SOURCE 清单继续按原交接入口记录。

## 2026-11-30 云端全量终态与构建复验

接续远端 `530780a44543cf2ecb4ee39574f398bd2dd4d215`。该提交是 `76f693287` 的快进，保留主构造器与构造流程的本地修订。远端 main 仍为 `200142275d824efcb4d24f5f835e0376b0a357ad`。

云端旧全量 `fb9c47ae557b8811e2dd1bd7640a5a0fcbe3db28` 已退出 1，8h04m56s，405 个 Gradle 任务。原 XML 共 16,312 条执行，13,419 通过、2,329 失败、564 跳过。以 class + testcase 的完整 key 对照同 SDK 的 main 原报告，失败中 1,969 条同 key 通过、99 条同 key 失败、261 条无覆盖。4 个测试编译任务失败，其中的测试未计入 XML。该全量运行于 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、LLVM 14、SDK 1.1.0 cjnative，标准库 Core 的 SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。原流、JUnit XML、模块结果和逐例对照保存在 `resume-fb9c47ae5-full-evidence.tar.gz`，SHA-256 `29743555038ebf7b2d16f9ebe458664b3dd29fbaf15fe12985c4c4db17e9ba4f`。

`cfec86d98` 修复四个测试编译阻断，保持现有 API 的成员 phase、CJO 位与诊断修复展示。tuple 用例保留元素数量、结果类型和拒绝占位操作的断言，检查真实 `ChirTupleExpression`。以冻结依赖独立编译四个原测试类，linker 8/8、code actions 3/3、CFIR→CHIR 26/39、JVM pipeline 8/11。CHIR 的 13 项和 JVM 的 3 项运行失败保留原栈和期望，需要在后续 Gradle 验证中处理。原补丁、编译与 JUnit 日志归档为 `four-test-compile-530780a44-evidence.tar.gz`，SHA-256 `ce9aba7f8eed11d5d0c05a4cffdbc7fe34c441f79c23fd9e02a201fdd5e7be96`。

`82d2db781` 的云端定向复跑在 `locateFlatc` 下载超时，未产生测试 XML。新窗口直接指定已校验的 flatc 25.2.10 二进制，SHA-256 `7f440daf84bb9dbff08492a3e22db3fb7848e6c99789a989a482ada332e0c48c`。隔离工作树 `530780a44` 先执行该提交的 CI 定向清单，随后在同 SHA 执行完整 `test --continue`，日志分别写入 `validation/530780a44-ci-targeted/` 和 `validation/530780a44-ci-full/`。终态及最终提交仍待验证。

`556f73261` 恢复实际比较调用的实参和完成栈帧。旧 XML 有 158 个原用例直接栈下溢，另外 4 个在外层调用触发，同 key 在 main 全部通过。真实 String 重载、primitive 比较和 tuple 各沿原有解析路径，直接 lambda 实参交给正常调用推断，保留待完成 lambda 与外层调用的归属。SDK 1.1.0 编译并执行原 String 样本和新增控制样本成功。按冻结依赖和候选源码复验原 12 项全部通过，新增 PSI／LightTree 两项修订前 0/2、修订后 2/2。原 162 项复验的每个 key 已选入，完整复验仍在运行。候选补丁、SDK 对照和已完成复验归档 `comparison-call-frame-evidence.tar.gz`，SHA-256 `f2c2a199c5520718e06789d3740f5020902328730c8d998f45bf96c7c9ef65c6`。

`d70bbfe5f` 以结构化名义声明身份生成 JVM owner，实例夹具的 `this` 引用拥有它的实际 class symbol。冻结依赖复验 CFIR→CHIR 与 JVM 两个原类共 50 项，36 通过、14 失败。原 enum case 的 CHIR 指令与可执行 JVM 用例已通过。JVM 实例方法 ABI 和剩余 CHIR 断言仍开放，原生成与执行期望保留。归档 `jvm-nominal-owner-evidence.tar.gz`，SHA-256 `f09381d3c2ab9f16d6582fab526ab634a77fb0e1c0f11b3e45d180b1064d14e2`。

云端 `530780a44` 的 CI 原定向已结束，36m34s，444 项中 443 通过。两 parser 的 SOURCE 与正式消费、frontend 137、providers 70 均通过，唯一失败仍为 R41 Core 原断言。完整日志、工具链和 XML 归档 `530780a44-ci-targeted-evidence.tar.gz`，SHA-256 `2db6968b5b0b80477201ded6410ecde346ab180a75ddc17e09d3eeda49603266`。同 SHA 本地全量仍在执行，[包含比较修复的 GitHub SDK 1.1.0 窗口](https://github.com/lin-qingying/cangjie/actions/runs/46317847430) 实际受测 `3068e14e6`。

`556f73261` 的 85 个原 PSI 栈下溢 key 已全部复验，67 通过，剩余 18 项到达不同的诊断或一致性断言，未再次观察到原栈下溢。另一批 77 项原重放进程中断，使用相同选择在独立容器重跑，结果保存在 `validation/comparison-call-frame/final/`。

`109b3425d` 在静态过滤和多上界组合中转发已有候选与真实上界类型，保留静态优先、实例候选诊断与原调用完成校验。用冻结依赖和 SDK 1.1.0 复验 19 项，原 11 项静态查找错误全部通过，另外 8 项仍失败于名义根查询。固定 native 对照用原始 Cangjie 文本，实际选择具体 class 或 interface 的原声明。原补丁、编译及复验归档 `static-bound-provenance-evidence.tar.gz`，SHA-256 `cec2fc04069e87272f48a3b400a6ddaccfdda053ecb69ff522b051534d617362`。

本地全量的 LSP worker 长时间停在 teardown 等待写锁，后台诊断仍持有读锁并在 PSI 本地声明恢复处运行。实际线程抓样保存在 `validation/530780a44-ci-full/lsp-worker-at-5h.threads`。与早期 editor assist 超时和其他模块的结果分别保留，尚无此窗口的整仓终态。

后续复现实例确认格式化夹具默认根为真实云端 `/workspace`，诊断先扫描该目录的宿主源码。格式化请求单独重放仍超时，原输入直接展开 lazy PSI 正文正常。修订 `7dcbf08f4` 使用现有临时工作区夹具，保留原文、协议请求、缩进宽度与编辑断言。原用例 1/1，20.105 秒，服务端正常退出。旧全量仍冻结在修订前 SHA。原日志和线程抓样归档 `lsp-formatting-workspace-evidence.tar.gz`，SHA-256 `13d919881a41cb2203afc555f998dc5f4d5a9b1df25c721a333a5015f3bbdd16`。

`12640c064` 在 fresh lambda 接收者枚举时排除无法构建为实际接收者的错误类型。原崩溃的符号为 `std.core.CFunc`，缺少实际函数实参而产生错误类型。原名义类型校验与显式 CFunc 检查保持。SDK 1.1.0 编译并运行原 BigInt 样本成功，原始 AST 保留其 lambda 参数及操作符绑定。两个旧原因合计 33 项 CFIR 复验，29 通过；其余 4 项到达不同的诊断或 pattern owner 断言。证据 `fresh-receiver-type-evidence.tar.gz`，SHA-256 `961f821a617bb4042edf136f3bae2a253f5a001c4ab2cca770bcfdab98dd4e0a`。

比较调用的 162 个原 key 已全部重放，128 通过，34 项到达不同断言。两份原日志均未再出现原调用栈下溢。逐例选择和日志归档 `comparison-original-162-evidence.tar.gz`，SHA-256 `3b52076bbcb717dacc3251d162f61b893c2b2041bdde82f5c1c8614dcea77520`。原七项异常 flow 的独立逐例对照见本文件首节。

## 2026-11-30 本地接续与 Linux 定向终态

### 主构造器定向收尾及完整回归入口

`primary-family-r1@608d5aa251929084af1340f9a9d6148dd7e2919c` 于 `2026-11-29T20:18:18.471370Z` 至 `20:46:54.704250Z` 正常失败收尾：818项（783通过、29失败、6跳过）、28m26s、227任务（37执行、190 up-to-date），输入无漂移。原8项仅两个lazy金样仍失败；四项shared field completion、普通PSI/LightTree金样和339比较均通过。额外26个构造器/finally失败属于此窗口新加入的整类，全部停在 `hasUnavailableConstructors`，并非 `isCurrent()` 失败。原记录/抓样中的currentness推测已撤回，原断言保留。归档 `linux-primary-family-r1-evidence.tar.gz`，SHA-256 `e71ee4e05fb710adb6ef1e424ceedb376e8c714965a3efb45d27c31c079c7dab`；完整key对main为2同key通过、27未覆盖，不能以未覆盖归历史。

lazy修订仅补回原 `label = ""`、`stored = 0` 的延迟初始化节点，cjc原stdout分别1267/5741有真实初始化器，不修改源码或丢初始化器。`initialization-trace-r1@0f79280e1dcc860bdb30f0cba9c49a67afbf469a` 实际raw6/6通过，额外finally单例仍失败；实际栈确认停在不可用构造器断言，所有currentness检查已通过。该窗口1m13s、149任务（5执行、144 up-to-date）、7项（6通过、1失败），输入无漂移。临时反射抓样随后移除。

`delegation-trace-r1@827a5cdc90a88390ab50ec20bcdd77a1f25ce41f` 同原单例0/1，1m4s、140任务（2执行、138 up-to-date）、输入无漂移。真实数据为 `INVALID_DELEGATION`、target=null、`ImplicitConstructorDelegationSuper`、plain `CfirNamedReferenceImpl`。测试原配置没有SDK classpath，正式Frontend只使用配置中的真实依赖根；原Body/普通ctor身份均保持。补同一生产 `MacroSdkSelector.select(macroSdkHome).requireSelected()` 与 `addHostSdkStdlibRoot()` 后，`constructor-sdk-r1@97a0067096438bed99f555d09c113944b0577c33` 原单例1/1，1m20s；`constructor-sdk-r2` 同SHA整26/26、1m48s、149任务（2执行、147 up-to-date）、输入无漂移。r2 raw6为up-to-date，不重复算入26；raw已有前窗6/6独立执行。未修改resolver、availability、原Source、field/normal/terminal/catch-finally期待或currentness守卫。

SDK两窗口原日志/命令/环境/inputs/XML封存 `linux-constructor-sdk-r2-evidence.tar.gz`，SHA-256 `1488a11d0a7bd1f07e92e8f7a1b6ad92655d3bad6bb5efc526e7c40303cff15f`；前两诊断窗独立封存 `linux-initialization-trace-r1-evidence.tar.gz` / `linux-delegation-trace-r1-evidence.tar.gz`。实际输入与固定Kotlin路由考证在 `constructor-initialization-publication-mapper-20261130.md`；不得继续把未验证的丢transform返回值/父产品失效推测当成此26项根因。原SDK未注册问题解释同类失败，不等于原7个Missing analyzer flow完整key已恢复。

`primary-member-order-design-gate-20261130.md` 已给排序diff SCOPED ACCEPT：字段物化只追加，完成保存计划决定Native顺序；原SOURCE/G完整正文仍按独立S3余额保留。本次Wasm `compileKotlin`通过，`wasm-codegen:test` 是 NO-SOURCE，没有新增可计的Wasm运行测试；不把静态ID/布局证明计成后端验收。

接续完整窗口从包含本节与全部源修订的候选执行独立 `test --rerun --continue`，实际SHA由启动guard和runner共同冻结，原命令/JDK/Gradle/SDK/LLVM/输入/日志/新XML与失败单列，仍需完整终态。R41、源码G正文和原70项/P0–P10/SOURCE/H6余额不因上述定向升级关闭。快进推送与Draft状态将在完整窗口结果后重新核验。

### 当前联合终态与主构造器修订候选

`candidate-integrated-r1` 实际 SHA `06f3465f28f684e241d4208c7920f2da7fe39267`，开始 `2026-11-29T17:53:12.981881Z`、结束 `18:36:07.688478Z`，42m41s，239 任务（73 执行、166 up-to-date），退出 1、输入无漂移。948 项：933 通过、9 失败、6 跳过。Wasm 生产编译通过；完整 CJO 577/570/1/6，frontend 137/137、SOURCE/声明预检查/词法诊断原选择 51/51、providers 70/70、高亮 15/15、PSI 72/72、resolve 布尔值事件 1/1。PSI 中 journal 13/13（原9+新增4）、两树对照实际339/339。两套 raw 的本次选择为 PSI 6/3/3、LightTree 19/14/5；8 个失败是 primaryForms 的四个普通/lazy/parser key 及 sharedFieldCompletionBoundaries 的四个 mode/parser key，原断言均保留。

完整原日志、环境、命令、输入、逐 case 和 XML 为 `linux-candidate-integrated-r1-evidence.tar.gz`，SHA-256 `48de2283045454dcd6e673a7b65cc12d00343b90e10ad5a23dbf6b63be3bc157`；逐例 `candidate-integrated-r1-results.json`、历史对照 `candidate-integrated-r1-main-comparison.json`。9 个失败对 main 同 SDK 原 XML 为4同 key通过、5未覆盖；R41继续按已观察的原失败记录，缺 key不能判通过。

主构造器源码候选只让字段物化追加真实 fields，保留 raw primary 的原语法槽及参数/字段/声明列表守卫；Native FuncDecl G 的输出顺序由现有 `CjoSourceExportPlan.bodyMembers` 在原 family/导出选择完成后形成不可变视图。Source/borrowed 身份、普通/implicit constructor、SOURCE graph、Context 与原 body 均保留各自职责，不引入第二 symbol、私有 raw state 凭证或编码器造节点。正式 producer 的原 withRawLinks=false/true 往返断言追加 raw 列表不变与 Native body 字段→constructor 顺序证明，待此候选正式验证。

两份 primaryForms 金样按原文 cjc AST 的15个真实 VarDecl字段（13 INTERNAL、secret PRIVATE、level PROTECTED；let/var与参数对应）修正字段种类和 raw 尾部位置；原 `.cj` SHA仍 `7ccb9c8a76aedbd064dc2979955ca2b3619ebeff406292600f9f07452ae3e072`。没有修改原 sharedFieldCompletion 断言、原函数正文、其它真实 property 金样或范围。固定源码及完整 cjc 原始 stdout/stderr 在 `primary-member-order-official-20261130.md` 与 `primary-official-dump-20261130/`；单独设计/实现门在 `primary-member-order-design-gate-20261130.md`。本修订限定 raw/保存顺序；官方核对发现 SOURCE primary 参数赋值的完整 G 正文产品尚未证明，继续作为原 S3/SOURCE 实施余额，不能用顺序/金样通过宣称该正文已交付。

R41 的实际 Core 来源是仓库 `cfir/cfir-serialization/testResources/cjo-sdk/windows_x86_64_cjnative/std/std.core.cjo`，SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad`、Git blob `26a44ada7f00946e7f5689d3456063566dc33840`，与原 `c4fc448c` 相同。它和工具链安装的 Linux Core `b1d655e5...` 是两份独立实际输入；不替换字节、版本或来源来消除原 emptyImports 断言。

较旧 CI `46264866914@0ee976508ceb41f1775a98dec06829f9a39840ff` 已取消，job 开始 `12:59:03Z`、结束 `18:59:28Z`，没有 full 终态 ledger。原 artifact `15324413528` ZIP SHA-256 `d61426d53098146d58773555e591be8165fbcc380f3bb05ad23384ec3bfbb826` 已校验，原流/XML/环境/窗口封存 `ci-0ee976508-cancelled/`。其定向 444/443/1/0、输入无漂移；普通 task XML 观察到4799项（4371通过、425失败、3跳过），不能当完整全量或排除定向遗留。这些已取得报告中三种 flow 关键词均为0，不替代原7项完整 key清单或未来 full验收。Qodana修订及最终全量继续按各自最终 SHA归档，PR保持Draft。

本次主工作树仍为 `main@200142275d824efcb4d24f5f835e0376b0a357ad`，用户的 `.idea` 修改和未跟踪文件保留。复用 `C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`，由 `8920ebb1d` 快进接续 `f3bc1bad4`；核验期间远端又推进到 `76f693287448722c62d081c44802f11468152dc8`，已再快进接续。没有重新解决原 332 个冲突、重写历史或合入 PR；PR #17 仍是 Draft。

`resume-f3bc-targeted-r3` 读取受测提交自身的 `.github/workflows/main-tests.yml` 定向清单，启动前核完整 SHA 与干净 tracked 输入。实际受测 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`，开始 `2026-11-29T16:44:32.255968Z`、结束 `17:39:14.587962Z`（上海时间 11 月 30 日 00:44–01:39），`BUILD FAILED in 54m29s`，224 任务（73 执行、151 up-to-date）。实际新报告 **444 项：443 通过、1 失败、0 跳过**，`inputDrift=[]`。唯一失败是 R41 留存的 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()`，仍到达原 `metadata.imports.isEmpty()` 断言。不能用本轮定向结果声称完整 CJO 或全仓通过。

原环境、完整命令、输入指纹、Gradle 原始流、逐 case 和原 XML 封存 `build/pr17-resume/linux-f3bc-targeted-r3-evidence.tar.gz`，SHA-256 `11baba1bcdd4849f82b0ed59e8771d73e04944a1e67e0aaf975d6d8a49a40e8e`；逐例另存 `f3bc-targeted-r3-results.json`，main/R41/R42 对照为 `f3bc-targeted-r3-main-comparison.json`。该唯一 key 在 main 同 SDK XML 中未覆盖，R41 失败观察仍在；缺 key 不判通过。SOURCE 两 parser、正式消费、FullId、限定 definition snapshot、providers、词法高亮及 CFG 的原 CI 定向选择均完成，没有删除断言或 fixture。

本地实际工具链是 Ubuntu 22.04.5、OpenJDK `21.0.2+13-58`、Gradle `9.4.0`、LLVM `14.0.0`、SDK `1.1.0 cjnative`；Core SHA-256 仍 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。JDK 发行版与云端 Temurin 不同，不能称同一安装；其余具体版本与输入均由各窗口 `environment.json` 保存。

### 旧窗口封存与启动保护

WSL 接续时没有存活的 Gradle/runner，旧 `remote-full-r1@5528c9b78cd62169346d93025b7775bc7766e595` 没有终态 ledger。输入指纹仍一致，恢复原已生成 XML 为 1,343 项：1,250 通过、90 失败、3 跳过，`complete=false`，不推断原退出码/结束时间。原流、环境、输入及报告封存 `build/pr17-resume/recovered-remote-full-r1/evidence.tar.gz`，SHA-256 `191764d465aedf24f85d81ca22cacde4e5164419015ccd1aaea054fbe5713180`。完整 key 对 main 原 XML 为 40 同 key 通过、17 同 key 失败、33 未覆盖；同 key 状态不代替根因考证。

一次 `resume-f3bc-targeted` 启动发生在 Git 同步尚未结束时，原 runner 读到旧 `5528c9b78`；核验实际 PID/工作目录后停止，原日志保留，不能当 f3bc 验证。后续由 `launch-linux-window.sh` 在独立脚本内核 SHA 和 tracked 状态，避免跨 Windows/WSL shell 的命令替换及同步竞争。`restore-linux-mounts.sh` 复用已有 Ubuntu/SDK/JNI，恢复重启丢失的挂载；不更改主源码树。

C 盘满后，本任务 `build/pr17-resume` 原验证归档已完整迁移到 `D:/code/intellij/cangjie/.scratch/pr17-resume-20261130`，原路径以目录联接保留。源码、用户本地修改及全部证据不删除。Linux 发行版的 VHD 本来就在 D 盘，未注销、重建或移动发行版。

### 最新 parser、CI 与 Core 实施入口

远端 `55ad08002` 的真正修复在 `SemanticWhitespaceAwarePsiBuilderImpl.recordCurrentTokenEndOffset`：零宽 `DANGLING_NEWLINE` 不取得非空源词元身份，实际换行继续重新扫描/捕获。远端隔离原四入口 4/4、两树 339/339 和声明预检查整组 20/20 的证据仍按下节各自 SHA 记录。新增 LF/CRLF、单/双引号 journal 回归保留原 capture 不变量与后续 LET 身份，待当前候选正式复验；没有另实施字符串合并器或修改原 raw 字符串金样。

本轮 parser 的固定 Kotlin/官方考证分别在 `validation/pr17-resume/parser-kotlin-mapping-20261130.md`、`parser-official-authority-20261130.md`、`parser-parity-gate-20261130.md`。native 恢复值与 source raw lexical 投影不能混为一层；初始共享字符串 helper 设计未纳入候选。主构造器原字段 kind、raw 语法身份和准备后 constructor 排序继续独立审查，原 5 项期望/对象顺序断言保留，不能依当前输出批量重写。

`f3bc1bad4` 的 ktlint 和 Qodana 两个失败终态原日志分别归档 `ci-f3bc-ktlint`/`ci-f3bc-qodana`。ktlint 原流 34,869,984 字节，141,789 条带 `standard:` 的样式报告，SHA-256 `fdd9fd5716315f10798e631baa9ff52e8b18ff0f6d3689fd132b79dc7767bf14`；没有禁用规则。Qodana 原流 51,450 字节，SHA-256 `a33f8b022e63fd08d6731f3db0cd306d3f6e43612b2d309a91d451260f7ccc92`，确认 stale IDE Gradle 输入链接了不存在的 `intellij-ide` 与 `deveco`。候选 CI 准备脚本仅移除缺失 linked 工程，保留实际主工程、composite 和其余检查配置，归档原/准备后 XML；本地隔离副本已验证原字节备份及实际存在的可选工程保留，真实 Qodana 扫描待新 CI。

Core 当前 API/实际 caller 与原 R39 时态的重新映射在 `validation/pr17-resume/core-definition-kotlin-mapping-20261130.md`，固定官方保存/定义/来源合同在 `core-definition-official-authority-20261130.md`。已存在限定 definition snapshot 及 completed Work 查询；生产尚未构造其 request/当前输出定义产品。Source Box 的实际 SDK Object 父 use 和 Source CType 的实际 Any 父 use 进入普通 External 引用，是可核的 self-import 入口，不以包名把它们改 Current。保留原 Box/CType、五 builtin、真实 header/body availability、全部来源/一致性门；完整 Core 定义产品与逐 use CURRENT、原 7 条异常失败精确 key 和主构造器表示门继续按原入口推进。

下一候选先补 Wasm 编译、最新 parser/journal/声明预检查和完整 CJO 的正式 Gradle 验证，再在该候选独立执行完整 `test --continue`。实际 SHA/命令/环境/输入/XML 由各 runner 冻结；不将 `f3bc` 定向、旧全量、远端隔离覆盖类或不同 CI 窗口拼接为新全量。原 70 项/P0–P10、SOURCE 关闭清单、H6 排除余额与全部未完成实施入口保持原范围。

## 2026-11-29 云端条件与宏复验

本轮从远端 `5528c9b78cd62169346d93025b7775bc7766e595` 快进接续，保留并行会话合并、正式只读 pool 和完整测试会话的修订。远端 main 仍为 `200142275d824efcb4d24f5f835e0376b0a357ad`。332 个 Git 冲突都已解决。

已快进推送 `9ea5841c16d5e814cb8a3c908635210c5444e4ca` 到原 PR 分支，确认 PR #17 仍为 Draft。其 [GitHub Linux SDK 矩阵](https://github.com/lin-qingying/cangjie/actions/runs/46258283503) 另按真实任务终态记录。

| 窗口 | 实际受测 SHA | 终态 |
| --- | --- | --- |
| 云端全 CJO、宏、旧 let-pattern 定向 | `8412c97b2d31d0a31a9b8d56cc8f9f1e48f84d5e` | 588 项，539 通过、42 失败、7 跳过。完整 CJO 575 项中 538 通过、31 失败、6 跳过。宏 worker JVM 堆耗尽，宏选择器没有完整结果。旧 DFA 夹具和 10 个 let-pattern 用例的历史失败单独保留 |
| 短路结果事实定向 | `e54cf6d0ada526f36d56b6ab4cff83aaa9734fe5` | 15 项，5 通过、10 失败，6m08s。普通短路值事件 1/1，原 nestedDefaultParameter 两例乘两个 parser 共 4/4。10 个 let-pattern 用例走到原诊断一致性断言，只剩 Some／None 泛型误报 |
| 条件正式复验 | `9ea5841c16d5e814cb8a3c908635210c5444e4ca` | 19/19 通过，8m19s。两套 parser 的 AND、AND2、无绑定 OR 和穷尽 OR 共14项，原嵌套默认参数4项，普通值事件1项 |
| 隔离宏诊断 | `9ea5841c16d5e814cb8a3c908635210c5444e4ca` | 2/2 通过，5m04s。Source 123.297 秒，反编译配置 136.545 秒，均保留原正文、期望和 consistency 检查 |

云端两组均使用 Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、LLVM 14、SDK 1.1.0 cjnative。Core SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。原始 Gradle 流、实际输入、JUnit XML 和概要归档到 `/workspace/work/cjmp-pr17/validation/`。旧组合窗口 `resume-8412c97b2-module-evidence.tar.gz` SHA-256 为 `a3e8af876b4b4922b0536cd5d8878da63e4b83ce6d827f906a888251b8fdbb5d`。短路窗口 `resume-e54cf6d0a-boolean-evidence.tar.gz` SHA-256 为 `399533cb6b156d947199650507a0464220bf1765e980f53c5d2716775df95ae4`。

对照 `main@200142275` 同 SDK 原始 XML，旧 CJO 的 31 个失败含 22 个同 key 通过、9 个未覆盖。旧 let-pattern 的 10 个失败在 main 同 key 通过。R41 Core 定义输入仍是历史已知失败。原 70 项/P0–P10 和 R42 provider 检查入口保持开放。

条件复验证据 `resume-9ea5841c1-conditions-evidence.tar.gz` 的 SHA-256 为 `00305d53dbf23cd21085239b0f6955310df88ae8f0e4ae140a5fa0f36856b5da`。宏原始单 worker、3 GiB 堆的通过窗口 `resume-9ea5841c1-macro-evidence.tar.gz` 的 SHA-256 为 `92276c4f699a189e003998be3a7792092f9a4ea569df461fc259de3bf33fd34f`。逐类 fork 的诊断窗口在确认无关类分别启 JVM 后停止，原始日志及线程抓样单列，正式宏计数仅取单 worker 的终态。

旧 [SDK 1.1.0 CI 46228419952](https://github.com/lin-qingying/cangjie/actions/runs/46228419952) 的精确受测 SHA 为 `d5274db431f724532ccfe17da652a74a467a7655`。定向 437 项，416 通过、21 失败、0 跳过，输入无漂移。全量取消时仍在 `:cfir:analysis-tests:test`，原日志 425,368 字节、没有终态 ledger。原 ZIP artifact `15308163378` 已校验，SHA-256 `ffc08ed99a1f54501a4cc6ef4b6ff798ecf1caf7b7ac7ab7d85833ada93fe33c`。保留该窗口的定向、未完成全量和比较输入。

扩展定向窗口 `b0440ef8d5d6c21c53c3e92e4b13c2923545ae76` 在 Linux 上实际执行 373 项，370 通过、3 失败、0 跳过，18m30s。Analysis/SOURCE 66/66，CJO 175/176，providers 70/70，普通 DFA 1/1，高亮 15/15，PSI 21/21，LightTree Raw 状态 22/24。唯一 CJO 失败是 R41 留存的 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots`。两项 Raw 失败的样本使用了默认 session，下一轮按真实 Common 模式配置；前端测试因 wire 字段使用 `.kind` 而未编译，下一轮使用 `LitConstInfo.constKind`。该窗口不计正式消费执行。证据归档 `resume-b0440ef8d-targeted-evidence.tar.gz` 的 SHA-256 为 `16c35ac2420308d9c00132254c5b8ab3f574db4473309211746ade2ced46b28d`。

CJO 扩展余额继续从完整 575 项窗口里的逐 key 对照推进。普通 reader 同时需要保留 main 的原始类型符号和转换合同、原 SOURCE 规范图及各自拥有域。冷 Lambda 参数的 owning 入口、FullId 的严格导出身份、限定 snapshot、R41 实际 Core 定义产品和逐 use CURRENT 按各自已有入口继续推进。


正式消费窗口 `12dc15d587bfb8699f24109448d646dc17f25344` 实跑 137 项，128 通过、9 失败、0 跳过，16m30s。声明继承生命周期 16/16，接收者生命周期 28/28，两阶段编译 84/93。原 PSI、LightTree、Common 和 CJO 的继承检查均保留真实需求与候选诊断。Raw 状态组因缺少 PSI 的 `cjmpParsingContext` 扩展导入没有执行，下一候选已补齐。原日志、环境、XML 和 main 同 key 对照归档 `resume-12dc15d58-consumers-evidence.tar.gz`，SHA-256 为 `1d650624e3af6396e20e741e533d2a49c7550cef4b4db2c7eef5bd3679a82a10`。

9 个失败中有 6 个 Common/Specific extend 配对、未匹配重载或候选诊断用例，2 个 Common 非 const 保存槽用例，1 个普通泛型库对未引用私有成员的旧 CJO 期望。main 原始同 SDK XML 覆盖了最后一例并通过，另外 8 例不在该 main 窗口中。Common 静态调用初始化、tuple 的 Common 引用初值仍按原实施入口继续判定。SDK 1.1.0 原有私有样本的确只保留有界 extend，不写入未引用的私有 `f`。公开成员对照两次库构建均成功，界限未满足时消费成功，界限满足时消费报告一次歧义并保留两个候选位置 15:17 和 19:17。公开对照的样本、原日志和退出状态归档 `resume-native-exported-generic-extend-evidence.tar.gz`，SHA-256 为 `2079f5147f14e4b241411860db7574f604a14333561f5f4a20fd8db8078d57bf`。


静态调用和 tuple 的原源文本均保留。SDK 1.1.0 的静态调用对照中，两阶段 CJO 的 `computed` 初始化槽均为 0，正式 CJO+CHIR 产物经独立消费端运行输出 19，只修改 specific 实现后的对照输出 20。归档 `resume-native-static-initializer-evidence.tar.gz`，SHA-256 `d76471349de1354762f95038fa59a172bff701a08e5683ca0b4ac033b853eb5b`。tuple 对照的 Common 与当前 `specific` 关键字产物分别保留实际三个包级 `VarDecl`，两端 `copied` 的初始化槽均为 0。稳定版 SDK 拒绝旧 alpha.66 的 `platform` 拼写，原 Kotlin alpha.66 两 parser 用例继续使用此原文并检查配对、每个实际绑定及正式加载。此差异控制归档 `resume-native-tuple-evidence.tar.gz`，SHA-256 `4d53356a12f50f9a858768c66afd068035d0b57f8f139db61acc8c4b3752ef13`。


阶段候选 `72fa4e9c3a9add8149fe8a5297db49e6d185f87b` 实跑 196 项，191 通过、5 失败，15m34s。LightTree 状态 24/24、providers 76/76、resolve 41/41。正式消费 55 项中 50 通过，两项原普通 extend 重载的调用与匹配诊断已恢复。CJO 测试身份断言的静态类型未收窄，发生编译错误，下一候选已修正。证据 `resume-72fa4e9c3-integrated-evidence.tar.gz`，SHA-256 `f129f62844223f5bd5c585ab77d235a71920e02d594db854046261f2aa67882f`。

阶段检查点 `ceac39784493a4225a8a1a2036b30a8bc8be9ca3` 已快进推送到原分支，PR 状态仍为 Draft。后续候选补齐原始类型成员的实际声明归属，并复查无显式上界的 extend 匹配。SDK 原生四组泛型样本 Common 均成功，Specific 均报告一条真实实例化歧义，`unmatched` 样本额外报告一条对应的未匹配函数。原 Cangjie 文件、原日志与退出记录归档 `resume-native-generic-extend-groups-evidence.tar.gz`，SHA-256 `2cfaadca485880928408aa848cd3887f9276bd15276b1b28dbb2889737cf5e24`。


候选 `9d66f6d93c179e96a73641df31ce0a1493fcf187` 完成 365 项定向，347 通过、18 失败，12m12s。CJO 202/215，providers 76/76，resolve 63/63，正式消费 6/11。普通有界 extend 的公开对照、两个普通匹配与调用用例、真实静态字段重导出均通过。4 项泛型歧义在已完成配对后到达约束 owner 文件检查，tuple 在 Specific 保存时暴露出包级 binding 的父级投影问题，后续使用原 extend 文件与包级真实 VarDecl 路径。证据 `resume-9d66f6d93-followup-evidence.tar.gz` 的 SHA-256 为 `62f9061e45a08ee9597287757624937103f71bc345776049275e868285f95bd5`。main 同 key 通过 11 项，7 项未覆盖，其中 Core 同 key 再次复现 R41 失败。

CJO 扩展入口继续保留 `CjoConstInitializerAstTest` 的 3 个冷 Lambda 参数样本与普通 AST 样本。冷路径从 `CfirDeclDeserializer.deserializeDecl` 以及 `CjoPackageIndex.lambdaParameterOwnerIndex` 接续，定位原保存槽及实际 `LambdaInfo.funcBody`，再复用 `CfirSourceGraphLoader` 的 owner 绑定。签名路径需要原 F/参数身份和词法父级，FULL 路径另按显式 FunctionBody 槽续载，失败事务仍保留原 d/e 诊断与复用规则。普通初始化 AST 需要沿同一规范数据保持原 SDK wire 的存储语义和原 CFIR 消费行为，当前原始类型转换、SDK 默认值及多数 SOURCE 根/符号测试已单独通过。


候选 `45739e3c93798b0147214e49c428afe3f1599f55` 完成 84 项定向，82 通过、2 失败，9m39s。CJO 72/73，通过 FullId、限定 definition snapshot、包级模式、函数值及失败事务复验，唯一 CJO 失败为 R41 Core 定义输入。正式消费 10/11，四项原泛型 extend 诊断和候选断言通过。tuple 已完成 Specific 写出及两个原 counterpart 检查，剩余断言要求最终平坦 `a`、`b` 带 `SPECIFIC`。真实 Kotlin alpha.66 与 SDK 1.1.0 当前关键字各自写出的两个 VarDecl 都没有 Common/Specific 位，`copied` 保留 COMMON。下一轮用原文本确认原配对、真实位与下游正式消费。定向证据 `resume-45739e3c9-boundaries-evidence.tar.gz`，SHA-256 `679510f2153e0ce3a28c72e6a9c709c5eb0a0112b20960fa16ab8e3ad82de8f6`。真实位复验 `resume-45739e3c9-tuple-wire-evidence.tar.gz`，SHA-256 `f61f6b72ea9333ce820de7f3b96847871be8887e97ffdb91b12490265c9cf98e`。


`75388a44e524e32a1408bb8eb39cda66049888ca` 的原 tuple 用例 1/1 通过，1m32s。原 alpha.66 PSI 与 LightTree 均执行 Common、Specific、逐 binding 配对与第三次正式消费，记录实际两个 VarDecl、COMMON 保留的 `copied` 和原代码的零保存槽。证据 `resume-75388a44e-tuple-evidence.tar.gz`，SHA-256 `2a9b2c86ec5c558dafb63ec5423be2fc3c0dde523947d6fc9c5e9f3ce30d1709`。本轮定向提供的 SOURCE、正式消费、FullId、限定 snapshot 和 providers 结果按各自受测 SHA 判定，完整 test window 继续独立归档。


## Linux 全量与首轮 PSI 复验

本地 `test --continue` 和 GitHub 单 SDK 全量均从 `fb9c47ae557b8811e2dd1bd7640a5a0fcbe3db28` 启动。原 GitHub 选择 SDK 1.1.0 的 [运行 46263781210](https://github.com/lin-qingying/cangjie/actions/runs/46263781210) 已完成 SDK 发现与 LLVM JNI 准备，本地原始流和实际工具链保留在 `/workspace/work/cjmp-pr17/validation/resume-fb9c47ae5-full/`。本地使用同一 Linux/JDK/SDK，Gradle 4 workers，测试按模块限制 fork，分析 API 3 GiB。两个窗口分别以各自实际终态统计。

该全量的 PSI 模块已完成 890 项，849 通过、41 失败。对照 `main@200142275` 原 XML，有 7 项同 key 通过、1 项同 key 失败、33 项未覆盖。原 PSI XML 归档 `resume-fb9c47ae5-psi-full-xml.tar.gz`，SHA-256 `87cbe0abcdca8ac6fb49944f391bd011a68329d58ae5d84fd9f8e7bc864a6669`。后续复验保留 range/slice 的两个 parser 载荷、真实缺终点诊断、尾逗号单元素类型、显式换行 token，以及无体成员的两个官方修饰符诊断。独立 Kotlin/JUnit 实际编译并执行 23/23，包含 7 个 main 对照样本及 3 个无 `Project` 的 SDK builder 入口。该窗口使用 `0b784d410` 的 PSI 源码与原 `fb9c47ae5` 测试依赖，证据 `resume-fb9c47ae5-psi-standalone-evidence.tar.gz`，SHA-256 `ec99821292acaf198603b0892fbdf87f15935d9b05bb579800b17c697e967447`。

`8abb77a07` 保留 CJO 符号、真实 initializer、参数、操作数、类型与签名模式的断言，按真实 `CallExpr`、`UnaryExpr`、`BinaryExpr` 和 `ArrayExpr` 验证普通 AST。SDK 两个构造调用原位使用 `SUPER` 标志，数组和原生循环继续消费原有保存形状。独立套件覆盖这些 7/7，完整 `CjoConstInitializerAstTest` 18/21，三个剩余失败均在冷 Lambda 参数拥有入口。证据 `resume-fb9c47ae5-cjo-native-shapes-evidence.tar.gz`，SHA-256 `9ce5b461429fb41f8e57cddd2468367fa3a0e31b788afe5e5ba9b450e53f2223`。R41 Core 与其原定义输入实施入口继续开放。

### 冷 Lambda、常量回滚及全量发现的后续复验

冻结的 Linux 全量 `fb9c47ae557b8811e2dd1bd7640a5a0fcbe3db28` 先结束 CJO 模块，577 项中 559 通过、12 失败、6 跳过。12 个失败包括后来已独立通过的 7 项原生 AST、3 项冷 Lambda、1 项常量事务回滚和 R41 Core 定义输入。`main@200142275` 的同 SDK XML 覆盖了前 10 项且均通过，常量回滚和 R41 对照分别来自 CJMP 自身夹具和历史窗口。冻结全量的其它模块尚在执行。

| 实际改动提交 | 定向复验 | 日志归档及 SHA-256 |
| --- | --- | --- |
| `30878b10d` | `CjoConstInitializerAstTest` 21/21，覆盖参数先读、字段先读和普通 FullId 引用先读。损坏正文仍可读其实际签名，FULL 拒绝自环并保留最初故障。 | `resume-0ee976508-cold-lambda-evidence.tar.gz` `d27d8440032c66a6499ad172d834030d126312c13a26941715610a94415a7cbf` |
| `17f37ac70` | CJO 初始化与 typed 常量 42/42。非法常量仅保留它自己的失败，后续可重新绑定一并回滚的有效依赖。另有 FullId、SOURCE 内容请求和限定 definition snapshot 120/120。 | `resume-30878b10d-constant-rollback-evidence.tar.gz` `182f35ff385879c3a32f7fb2f227bccace2a81c7994f5275c895750193f69613` |
| `f4a80741a` | resolve 三个测试类 32/32，覆盖原有的 11 项失败。真实文件先运行 IMPORTS，保留未推进声明、foreign owner 拒绝和 SUPER_TYPES 发布合同。 | `resume-30878b10d-resolve-steps-evidence.tar.gz` `bb2eaf780bd07d635c13dd44728e54a75af91aa32e0b73b7db1181e306357dff` |
| `92dba4eae` | providers 原 fake override 类 14/14，包含两个使用真实已发布 alias RHS 的原构造器用例。 | `resume-30878b10d-override-providers-evidence.tar.gz` `b665f80b3450bf0e56970df3e854dc6df86ccc0773ab16464f6fad97f3f22555` |
| `cfd52346f` | 诊断锚点现有守卫 3/3，LL 的空白编辑、注释编辑和歧义诊断源迁移另 3/3。 | `resume-0ee976508-diagnostic-anchor-evidence.tar.gz` `ec4484cd2ce9fb96a27c7de89fb3fce5a543a4971aff74bde226a0738f5d85a3` |
| `a88a2757b` | owned graph copy 28/28，所有原 ForIn 保存种类及无 guard 用例都有自己拥有的 pattern，仍逐项检查复制后的绑定、guard、真实 body 和共享引用。 | `resume-30878b10d-forin-evidence.tar.gz` `87b6d38d24bce0da5290c323ffda3a9a1679c4b8d35dbead8b77664b3408a549` |
| `5ec936f52` | `std.objectpool` 索引、golden 2/2。真实保存 `t5` 引用 `std.collection.concurrent.ConcurrentLinkedQueue`，窄夹具补齐其实际传递依赖，原二进制、分类器及 golden 预期保留。 | `objectpool-stub-imports-evidence.tar.gz` `332b01518d4f0418576f10cf0f8298b1939139cd5513bca28a90d73bf6bf9433` |

以上是 Temurin 21.0.13+9 的独立 Kotlin/JUnit 窗口，各行编译该次修订并使用 `fb9c47ae5` 的实际 Gradle 运行依赖。日志、完整提交与补丁在 `/workspace/work/cjmp-pr17/validation/`。后续的 GitHub、Linux 整仓结果以各自实际受测 SHA 单列。`fb9c47ae5` 的旧 [GitHub SDK 1.1.0 窗口](https://github.com/lin-qingying/cangjie/actions/runs/46263781210) 已取消，同 SHA 的本地全量继续。`0ee976508` 的 [单 SDK 窗口](https://github.com/lin-qingying/cangjie/actions/runs/46264866914) 已进入选定 SDK 集成测试。冷 Lambda 提交已推至 Draft 分支并触发 [SDK 矩阵](https://github.com/lin-qingying/cangjie/actions/runs/46266226178)。该检查点的提交标题检查已通过，changed-file ktlint 在旧窗口及此窗口均失败。

冷读从真实参数列表反查 owning 槽，只重放实际选中的祖先路径。独立的保存正文仍由普通 FULL 入口提交，限定 snapshot 和 scoped FullId 各自的选择边界保持。R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 仍在原 `metadata.imports.isEmpty()` 上失败，[Core 定义实施入口](cjmp-pr17-core-definition-entry.md) 记录真实来源及逐 use 授权。原 70 项、P0–P10 和 SOURCE 清单保留原验收条件。

### 分析与前端跟进

同一冻结 SHA 的 LSP 全模块结束，共 249 项，193 通过、53 失败、3 跳过。对照 `main@200142275`，失败项中有 37 项同用例通过、16 项同用例失败。66 份原 XML、环境及比较清单归档为 `resume-fb9c47ae5-lsp-evidence.tar.gz`，SHA-256 `06209065f177f48647fd03d84ba007fb12c0b9aa86fd500f2906b6d5314c1f21`。其它已出结果的模块仍保留原记录，整仓终态待同一运行收尾。

| 实际改动提交 | 定向复验 | 日志归档及 SHA-256 |
| --- | --- | --- |
| `ff6ac9efc` | CDoc PSI 对应、符号 light declaration 和补全 8/8。外层冻结词流仍校验完整注释；CDoc 的内层语法不会被误当成外层空白。 | `cdoc-grammar-correspondence-evidence.tar.gz` `52e056fe3b65066301ce185f26aabd4958cff72c482aa3452cfc77017df99914` |
| `c2b2fbc4e` | CHIR/LLVM 的原 CFIR pattern 组 6/6。两个负输入各构建真实独占 pattern，继续验证类型和元数拒绝。 | `codegen-owned-negative-pattern-evidence.tar.gz` `3146db2de5f531240b5cc81eb0a6578cfdde2f82704ae1c401822f5804b68204` |
| `40a57901c` | 父类型正式发布 10/10 新旧用例。同一阶段读取当前计算及原 owner 已发布标记，正常下游仍验证真实父接口。 | `supertype-publication-cold-parent-evidence.tar.gz` `33491003c36b1dc11ca85e7cddeb0e01bbf825da931209aae4f8fd2ea63b01a1` |
| `45de04449` | primary 参数切片的 PSI／LightTree 4/4，原诊断组含真实 CJO 写出和独立消费 9/9。类型模式绑定和指针复验 8/8，保留叶子的精确诊断范围和外层类型模式 PSI 身份。 | `raw-parameter-modifier-owner-evidence.tar.gz` `8522c361b4c37093d54f95f124e39fe5dd83164aae2fc2ef8d5f3c2b18426ee0`，原类型模式日志在 `validation/type-pattern-psi-owner/` |
| `931fb21ee`、`7ab4a4957`，配合上列 PSI 和 SUPER_TYPES 生产修改 | LSP 24 项中 21 通过。原引用、导航、文档与宏生命周期用例通过。剩余 code action 命令执行 1 项发生内部错误，另有 clean code action 和 editor assist 2 项超时。 | `lsp-followup-15-42-evidence.tar.gz` `677027bea0bae2f549c9110b067a60cc128cb3ff218cd40224cdc202357b73bb` |

这些是 JDK 21、SDK 1.1.0 的定向窗口，使用冻结的 Gradle 运行依赖和以各日志注明的候选源码编译的覆盖类。最新整仓需重新验证。现有 Linux CI 明确使用 LLVM 14。冻结窗口有两个 JNI codegen 用例要求 LLVM 18，合入前 `main` 同两个用例也失败并报告版本不符。保留正式检查和两份原错误。

冻结窗口的 PSI Raw、LightTree Raw 分别有 321、137 项失败，包括 319、111 项同用例在 `main` 通过。需继续按真实 parser 结果和原生 AST 逐条核对期望；独立记录实际补入的默认构造器、typed pattern 与恢复形状。反编译 PSI 的 26 项失败在 `main` 同用例均通过。其旧 fixture 的 session 缺导出配置只是其中一层，试补配置后仍触及未完成的 callee 和 annotation 内容，未将试验补丁纳入发布。保留原真实正文和现有 consistency 要求，继续核对限定 CJO 加载、真实 SDK 依赖及正式输入阶段。

`9e8fba43f` 核对 41 份 PSI 与 LightTree 共用金样。冻结 XML 的实际变化仅为原生隐式构造器在原类成员后、带真实 raw 空正文。SDK 1.1.0 `--dump-ast` 在原 `accessControlMemberModifiers.cj` 证实构造器位于原方法之后，保存 `COMPILER_ADD`、`IMPLICIT_ADD` 及真实 Block。只更新上述单一差异，两个 parser 各 41/41 通过。证据 `default-constructor-golden-evidence.tar.gz`，SHA-256 `bb9db69d5acebf8f074d589d3b2c30cd2d34d9c631f6fa48181eda613fc79701`。其余金样继续依据逐条差异判定。

从 `fb9c47ae5` 的原 XML 提取 25 个 parameter grammar 失败，按 `8920ebb1d` 文件及原候选覆盖类复验，19 项通过。6 项到达后续原断言，三项 `primaryConstructorForms` 的普通和 lazy 期望、两项显式主构造器与生成字段的顺序，以及 `TreesCfirCompareTest`。两套 parser 的 339 个样本中 338 个一致，只剩 `syntax/recovery/unterminatedString.cj`。逐例和原生 primary AST 在 `validation/raw-parameter-grammar-frozen-replay/`，上述期望未修改。

LSP 两个超时用例在独立 JVM 重复执行，clean code action 通过，editor assist 仍超时。已有 code action 能取得真实声明诊断并创建编辑，随后客户端 `showDocument` 响应 UnsupportedOperationException；该用例在 `main` 同名基线也失败。两次原重试日志另存 `validation/lsp-followup-15-42/`，与 24 项合跑计数独立。

反编译定向 `75ed560ba` 共 17/17 通过。原 Native CJO 正文、二进制输入和修饰符断言保留。夹具补齐原文件实际引用的 SDK 包，finalizer 从专用声明读取。已发布外部声明的 ABI 由原包的 annotation 产物负责，状态转换保留原包发布的事实和原一致性检查。使用 Temurin 21.0.13+9、SDK 1.1.0、冻结 Gradle 运行依赖与候选覆盖类执行。原始输入引用、候选补丁、15/17 的中间日志与 17/17 的复验归档为 `decompiler-real-dependencies-evidence.tar.gz`，SHA-256 为 `a3c984fba18127c7444bff8049fc0ae820b63ef3165d86e07f66205e45f28911`。另外的反编译 fixture 与整模块仍需复验。

声明预检查 `6e8db55cc` 沿用原测试模块的 SDK classpath，Common 产物和 Specific 独立消费使用正式流水线。两个 parser 的 20 项整组复验全部通过，包括真实 Common 目标、输出 CJO 和独立 session 的原断言。实际运行 9m58s，使用 Temurin 21.0.13+9、SDK 1.1.0 和冻结 Gradle 运行依赖。原失败、定向及整组日志归档为 `formal-cjo-psi-light-precheck-evidence.tar.gz`，SHA-256 `009c8574f9184174e2c958b5b860317d55861d393b7912bfc221c32dc0f3584f`。

字符串恢复 `55ad08002` 保留 SDK parser 对零宽 `DANGLING_NEWLINE` 的正常消费，实际换行仍由原 lexer 词元负责。词元台账继续校验实际源区间。SDK 1.1.0 对原文件仍报告未闭合单行字符串。原金样未修改，PSI 普通、AST lazy、stub lazy 与 LightTree 共 4/4 通过，两套 parser 原对照 339/339。用 Temurin 21.0.13+9、SDK 1.1.0、冻结 Gradle 运行依赖和候选覆盖类执行。原栈、编译与复验归档为 `unterminated-string-recovery-evidence.tar.gz`，SHA-256 `7f1eeefd843966195b643ecb43f446877700d80a06c2cb887eecae6943c854a1`。主构造器相关的 5 项原期望、LSP 和最终 Linux 全量继续开放。

editor assist 的 JVM 抓样显示诊断等待期间会逐声明加载标准库 CJO header。隔离实验改为批量加载后，原用例仍在 completion 请求超时，已撤回实验修改。原抓样与复验日志分别在 `validation/lsp-followup-15-42/` 和 `validation/compiled-stub-header-batch/`。

Linux `82d2db781` 的定向首轮遇到并行全量任务持有的 Gradle journal 锁。第二轮独立使用可写 Gradle 目录，共享依赖只读缓存，已进入构建；两轮都记录实际 SHA 与工具链。原 `fb9c47ae5` 本地全量和 [`0ee976508` 的 GitHub 全量](https://github.com/lin-qingying/cangjie/actions/runs/46264866914) 保留独立窗口。另核实 `82d2db781` 提交标题检查通过，ktlint 仍报变更文件的样式错误，Qodana 在扫描前因 `/data/project/intellij-ide` 缺失退出。[ktlint](https://github.com/lin-qingying/cangjie/actions/runs/46281019529) · [Qodana](https://github.com/lin-qingying/cangjie/actions/runs/46281019530)

## 2026-11-29 最新远端接续与受测窗口

推送前发现远端已从 `d5274db43` 推进到 `9e6f5de65837f67a9a9645ce48e07bf7437185c1`，拒绝非快进覆盖。随后以合并提交 `e9435f07550793282cefd55f049a72c308cfd1ca` 保留本地 `8823042e5` 与该远端全部历史，4处冲突通过apply_patch处理；两侧交接记录都保留。接续候选 `04e1ef1fd3e84778429de4a057e610762c8415fc` 已快进推送，核实PR head和远端一致、仍为Draft。

远端普通/已解析SOURCE共用的let-pattern谓词出口、未变类型不重复写回的近似器修复及CJO夹具/普通名称与FullId区分修订均保留。只读pool冲突保留单份不可变来源字节及本地更严格的已发布Manager、实际发行root/view和输入/读取双池证明；不保留两个同职责的pool实现。FullId输入变体的两套等价私有准备器归为同一个加载前准备路径，原所有变体和错误/身份/模式断言保留。真实输入、Core/CURRENT和H6边界没有扩大。

旧本地 `final-full-r2@8823042e5` 在读到新远端后被替代，`complete=false`；在核实本任务的工作目录和PID后终止其Gradle daemon/worker，runner随后归档。结束时间 `2026-11-29T07:11:02.811188Z`，只观察到1343项（1250通过、90失败、3跳过），`inputDrift=[]`，不能当完整全量。原日志/环境/命令/输入hash/XML/结果和独立cancellation记录封存 `build/pr17-resume/linux-final-full-r2-superseded.tar.gz`，SHA-256 `5aeb7029c3145e704e21c047ab93dd4f8987769099c748e92cec6ce51ec6dd35`。

`remote-targeted-r1` 从候选自己的 `.github/workflows/main-tests.yml` 读取同一CI定向任务列表，实际SHA为 `04e1ef1fd3e84778429de4a057e610762c8415fc`，开始 `2026-11-29T07:13:20.227106Z`、结束 `07:42:49.044690Z`。444项：424通过、20失败、0跳过，退出1，29m25s，224任务（43执行、181 up-to-date），`inputDrift=[]`。CJO164项仅Core原断言失败；布尔值事件回归1/1、SOURCE原32项及providers/词法/高亮通过；原LLT两样本两parser4次仍失败，正式消费15失败。20个失败对main原XML为6同key通过、14未覆盖，Core同key已有R41失败；同key不替代根因判断。不能由新增predicate节点宣称关闭原样本或整个Boolean生命周期。

本窗口原日志、环境、命令、输入hash、逐case及XML/历史对照封存 `build/pr17-resume/linux-remote-targeted-r1-evidence.tar.gz`，SHA-256 `64957c9526a396c1636f6754fdebf07d990b09a436bf37139ad4bc527fec33c3`。实际逐例另存 `remote-targeted-r1-results.json`。其后在包含本节最终记录的提交上执行 `remote-full-r1` 完整 `test --rerun --continue`，新实际受测SHA和任务/原始结果由runner冻结；不拼接任何旧窗口。

上述本地工具链仍是Ubuntu22.04.5、OpenJDK21.0.2+13-58、Gradle9.4.0、LLVM14、SDK1.1.0 cjnative；Core hash仍 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。CI 46228419952运行于较旧 `d5274db43`，完整回归尚在进行；其最终原artifact另作历史对照，不充当合并候选结果。原70项/P0–P10、SOURCE清单、R41实际Core定义产品及逐use CURRENT、原7条flow失败的精确key缺口继续保持原实施入口。

## 2026-11-29 本轮最终验证（进行中）

从原远端 `c5facd2b4` 快进发布至 `d5274db431f724532ccfe17da652a74a467a7655`，已核远端 refs 与 PR head 相同、仍为 Draft；没有合入 main。后续只读池修复及夹具完整装配的本地代码为 `0b21ad18f0873f077e5dd10ccf6481bf7eb77f72`，尚需快进发布最终记录。原两个未跟踪本地脚本保留，不 reset/clean/stash/force-push。

| 实际窗口 | 受测 SHA | 原结果与边界 |
| --- | --- | --- |
| `final-targeted-r1` | `541117cf160d27490f9f25fa1dcef1b7d476d3c9` | 436项：416通过、20失败、0跳过，退出1，223任务（32执行、191 up-to-date），25m32s，输入无漂移。CJO 157/156/1，SOURCE原32项通过，新增PSI/LightTree两原LLT样本4次均失败；providers/词法/高亮通过，正式消费原16失败集合继续保留。新增布尔测试另因误访问private集合未编译，不计执行 |
| `readonly-r1` | `d34c552f8fc94ec2ff4514917ce32386f8c119ee` | 116项：112通过、4失败、0跳过，6m1s，输入无漂移。新增布尔值事件回归1/1通过；4失败均是原FullId夹具试图在已发布只读池上mutate，并非原FullId身份/错误断言失败 |
| `readonly-r2` | `0b21ad18f0873f077e5dd10ccf6481bf7eb77f72` | 本次新执行115/115通过，1m18s，输入无漂移：FullId37、definition snapshot11、metadata请求60、来源snapshot7。布尔测试此窗口up-to-date，不重复计入115；上一窗口已有独立执行证明 |

`final-targeted-r1` 原日志、环境、输入hash、逐case结果及原XML封存 `build/pr17-resume/linux-final-targeted-r1-evidence.tar.gz`，SHA-256 `c0bbe61f4fbaf323ba5a3b7daf97a9a5964f5da70426109b5aa8bc032bc89aa7`。布尔夹具修正过程（`final-boolean-r2/r3/r4/r5`）及两个readonly窗口封存 `linux-readonly-and-boolean-evidence.tar.gz`，SHA-256 `3d121f587fb285df93b439dd4fdf9aa66194cec435126a7c86d88b4af883920f`。中间失败来自漏填builder必填字段、缺BuiltinTypes/异常处理/实际file的import binding装配，原日志全部保留；没有把这些失败算作已验证的语义结果。夹具补齐沿现有DFA/类型测试装配，真实嵌套IS与AND/OR走共享resolver、实际entry/begin/facts/complete，并检查非空蕴含和外层捕获。

只读池修复恢复原 `package accessors cannot mutate manager owned snapshot bytes` 断言。每个Snapshot发行独立只读view及Package，弱身份表保留原root/view证明；原binding的own/dependency两个实际Manager只认可各自已发布同代来源。Context同时核原输入池及实际读取根，不再依赖readonly不支持的array访问；源/snapshot/header/module/binder/模式/事务/范围门保留。静态gate为限定ACCEPT，证据 `readonly-pool-gate.md`。4个FullId输入变体在临时fixture文件被Manager读入前完成，原显示名/目标身份、sticky failure、Signature-only和generic错误断言完整保留，不开放已发布池写权限、不改原CJO base64或仓颉正文。

普通Bool结果类型的前移不等于完整Boolean值生产已关闭：原 `nestedDefaultParameter2`、`nestedDefaultParameter2_1` 在PSI和LightTree均仍含 `No admitted value for a fact`，真实operand/predicate/调用完成交接继续开放；不能声称208或220条全绿。原7条Missing analyzer flow独立记录及17项position lifecycle检查保留。R41 Core 的 `metadata.imports.isEmpty()` 仍失败，完整当前Core定义产品/逐use CURRENT、原70项/P0–P10和H6余额及实施入口均保留。

单SDK [CI 46228419952](https://github.com/lin-qingying/cangjie/actions/runs/46228419952) 实际SHA为 `d5274db43`，SDK发现及LLVM JNI完成，定向阶段已结束，当前进入完整 `test --continue`；完整逐例和环境待终态原artifact，不把运行状态当完成。此旧候选不含后续readonly修复。下一本地完整窗口 `final-full-r2` 将从包含本节记录的提交执行 `test --rerun --continue`，原实际SHA、JDK/Gradle/SDK/LLVM、命令、输入hash与XML由runner独立冻结，不能拼接旧窗口。

## Draft PR #17 云端接续（2026-11-29）

从远端 `d5274db431f724532ccfe17da652a74a467a7655` 接续。共同基线 `6b6573fd9`，已合入的 `origin/main@200142275d824efcb4d24f5f835e0376b0a357ad` 与当日远端一致。原合并提交 `6e1c96579` 的 332 个 Git 冲突全部解决。

| 项目 | 实际证据与状态 |
| --- | --- |
| CJO metadata 暖请求 | Linux `d5274db43` 的 60 项全部通过 |
| 宏诊断 | `d5274db43` 的原 Source 单例 0/1，239.953 秒。修复后已用实际编译类验证原错误 carrier 和诊断对象完整保留。原 Source 与 decompiled 诊断及逐元素一致性在候选复验 |
| 普通短路 DFA | `d5274db43` 的新增测试 0/1。构造测试函数时缺 `isLocal`，原断言尚未执行。已补齐 `isLocal` 和 `isMut`，待候选复验 |
| let-pattern 条件 | 普通解析和已解析 SOURCE 重放经过同一谓词 CFG 出口。谓词结果依赖真实 initializer 完成。匹配成功路径的绑定初始化与原 SOURCE 未完成义务仍待后续验证 |
| CJO 快照与来源 | 恢复只读字节，按发布的 FlatBuffer 根视图验证实际 pool。静态内容相同的外部副本不能取得快照授权。隔离 JUnit 的 50 项初次复验 46 通过，暖 rollback/retry 的夹具改正后单独 1/1。三个 ConstInitializerAst 失败在旧输入复现同类异常，完整 CJO 待候选复验 |
| 主分支回归 | 上次 `full-r1@02321179` 已有失败终态，`c5facd2b4` 的 CI 全量曾在诊断时取消。新提交的完整回归和旧失败重对照仍待完成 |

精确 baseline `d5274db43` 执行 62 项，60 通过、2 失败、0 跳过。Ubuntu 22.04.5、Temurin 21.0.13+9、Gradle 9.4.0、LLVM 14、仓颉 SDK 1.1.0 cjnative。Core 输入 SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。云端保留原始 Gradle stdout、环境、原 XML、线程栈和逐项概要。归档为 `/workspace/work/cjmp-pr17/validation/resume-d5274db-baseline-evidence.tar.gz`，SHA-256 `9e43775a7f2929809d35f9b1cc2753aa11b49948ae7dc2b8b0823adeab9a3069`。中间 `62136c62e` 窗口发现旧数组 authority 无法验证只读缓冲区后主动停止，目录保留原日志。Linux 正式复验工作树冻结在 `8412c97b2d31d0a31a9b8d56cc8f9f1e48f84d5e`，原窗口记录写入 `/workspace/work/cjmp-pr17/validation/resume-8412c97b2-focused/`。

宏异常来自整数字面量近似对同一个错误类型执行两次 getter 并误判变化，随后调用只读 setter。按一次稳定观测比较，保留原始 macro fixture、展开守卫和一致性检查。Main 的相同 fixture 在无原生宿主的 Analysis 路径通过。CJO 原 8 个破坏性 wire 操作改为装载前构建损坏输入。同一预热上下文中的默认值失败、回滚和重试使用显式可编辑内存输入，文件夹具仍检查真实声明来源路径和索引。

FullId 对照确认旧 Main 的正式 resolver 已拒绝有 exportId 时使用声明名作为跨包 key。头部测试复原两个有效入口的期望，官方 exportId 留在 canonical FullId，普通 classifier 名查找保留 `MyByte`。已有无 exportId 普通声明回退和 Generic 精确身份检查继续保留。冷 Lambda 参数仍需连接由实际拥有槽证明的 F header，保持 SIGNATURE_ONLY 不读取目标 BODY，FULL 的损坏 BODY 保留事务失败和重试状态。

R41 Core 定义输入的已知失败、R42-c 的 provider fixture 历史比较，以及原 70 项/P0–P10 余额继续按本交接和下方计划入口推进。保持 Draft，最终合入由用户确认。

## Draft PR #17 本地接续（2026-11-28）

### 2026-11-29 候选 CI 诊断取消、性能复现与下一窗口

`c5facd2b4` 的 [CI 46193118935](https://github.com/lin-qingying/cangjie/actions/runs/46193118935) 全量窗口由本任务主动诊断取消，不能记为完整全量终态。全量开始于 `2026-11-28T22:23:49.220117Z`，取消日志时间 `2026-11-29T03:31:22Z`；原 `ci-full/gradle.log` 最后文件时间为 `03:28:36 UTC`，说明取消前约三分钟仍有输出，并非已证明死锁。最后可见任务为 `:analysis:analysis-api-cfir:test`，最后可见失败为 `CfirIdeNormalAnalysisLibraryBinaryDecompiledModuleCollectDiagnosticsTestGenerated.testSameProjectLowercaseMacroImport()`。`ci-full/results.json` 没有生成。标准 XML 共1694条（1586通过、105失败、3跳过），混有定向遗留及已完成全量任务，只作为已观察记录，不是完整 full ledger。

同作业定向窗口已经正常结束：372项（356通过、16失败、0跳过），退出1，`inputDrift=[]`；下载后的真实逐例 JSON 确认 Core 1、TwoPhase 11、inheritance 4 失败，receiver 原28项全部通过。两窗口的原日志、环境、输入、run/jobs/artifacts元数据、ZIP/XML归档于 `build/pr17-resume/ci-c5facd2-cancelled/`。artifact `15293791936` 原 ZIP SHA-256 为 `dff19dd27ac814dd8dc5aac59d6b14e63b0817b3980999ae8a39ad18ee5affd5`，job `141128733888` 原日志 SHA-256 为 `3c09e43e624091a6147a7915f6d40d96003d3c9d36f26567fa39dbb0c59db0bc`。实际 CI 为 Ubuntu22.04.5、Temurin21.0.13.1+2、Gradle9.4.0、LLVM14、SDK1.1.0 cjnative。

本地 `perf-r1@bb510ec2dcc79e525796aef877f51a41cd336345` 保持原正文/期待，仅运行 `:analysis:analysis-api-cfir:test --tests org.cangnova.cangjie.analysis.api.cfir.test.cases.generated.cases.components.diagnosticProvider.CfirIdeNormalAnalysisSourceModuleCollectDiagnosticsTestGenerated.testSameProjectLowercaseMacroImport --rerun`（runner附加参数见原 environment.json）。`BUILD FAILED in 6m54s`，152任务（4执行、148 up-to-date），0通过、1失败、0跳过，`inputDrift=[]`。有效 `thread-1.log` 显示 worker 在105秒时已经消耗103秒CPU，热点为 `sourceContentSelection → CjoSourceOwnershipPlan.request → ensureNormalHeaderFamily → CjoDeclarationLoader → CJO stub → declaration provider → ImportsChecker/collectDiagnostics`，不是等锁。空 `thread-2.log` 不是有效线程证据。最终另有真实宏 construction-only expression 被正文解析访问的失败，性能改善不能记作该语义失败已解决。

该单例原环境、输入、日志、逐例 ledger、XML及线程栈封存 `build/pr17-resume/linux-perf-r1-evidence.tar.gz`，SHA-256 `78486be2fc105ca6af17aa1e3a7e06ba0157396169660d7da0e17425c7498922`。本地实际工具链沿前节 Ubuntu22.04.5 / OpenJDK21.0.2+13-58 / Gradle9.4.0 / LLVM14 / SDK1.1.0。`bb510ec2d` 只为验证 runner 增加实时透传原 Gradle 日志，生产代码与C5相同；性能实施证据固定为 `cjo-header-performance-mapper.md` 和 `cjo-header-performance-authority.md`，不缩 SOURCE 语义闭包，不扩大 CURRENT 授权。

第一组性能修复 `bed46850e8126c4389ba743dc50d19ac5796af69` 将真实 normal owning children 索引归不变 registry；discovery 逐项核对原 d/F/P/四context/occurrence，无新增事实才复用旧 registry，有增量另建目录；同声明未启动内容工作项先按真实 roots 去重；同次固定点去除重复入队，所有 binding sites/零槽/ordinal/完整成员/ancestry/内容装载保留。`perf-compile-r2` 146任务（17执行、129 up-to-date）编译成功，未执行测试；`perf-wire-r2` 原52加新增4项共56/56通过；两个窗口均 `inputDrift=[]`。同key `perf-r2` 仍为0/1/0失败，152任务（4执行、148 up-to-date）、`BUILD FAILED in 5m3s`，输入无漂移。XML实际 testcase 耗时由353.796s降到239.321s；构建总时间包括编译，不混算。原命令、JDK/Gradle/SDK/Core hash相同，原宏construction错误保留。有效新线程栈在95.47s时主worker CPU92.957s，仍在type fixedpoint。三窗口及comparison.json封存 `linux-perf-r2-evidence.tar.gz`，SHA-256 `8109dcc2ee5256655e58588daadc4740565a1528ff61bcccfc7e611ac8221367`。

第二组 `5f81fea18bb9174562ce908edf7afd657999ea46` 按实际不变 registry 共享已完整解析的 d/F/t/P **直接** metadata 槽事件，不缓存每root全包闭包、selection或完成CFIR。各请求仍从本次真实roots重放所有binding/类型/内容授权并计算固定点；cache不递归构造、失败不发表部分事实，新增registry不继承旧facts，P.values仍仅本次content读取。原 default/annotation/initializer策略、F反向身份和started内容根断言保留/加强；`metadata-facts-gate.md` 的设计和实际diff为限定ACCEPT/0阻塞。`perf-cjo-r3` 整CJO已结束：571项（533通过、32失败、6跳过），退出1，197任务（18执行、179 up-to-date）、`BUILD FAILED in 6m3s`，`inputDrift=[]`。32个失败完整class+name与 `b4da5b1` 归档完全相同，新增/消失key均为空；这不证明同根因。对main原XML为22同key通过、10未覆盖，Core原失败仍存在。原请求类含前一组新增4项，共56/56通过。

同SHA同key `perf-r3` 仍0/1/0失败，152任务（4执行、148 up-to-date）、`BUILD FAILED in 3m7s`，`inputDrift=[]`；XML testcase为129.799s，对照原353.796s，命令和JDK/Gradle/SDK/Core hash一致。性能改善不关闭construction-only宏失败。`perf-cjo-r3` 和 `perf-r3` 原日志、XML、环境、输入、comparisons封存 `linux-perf-r3-evidence.tar.gz`，SHA-256 `a1ee623f93030e4c95f416bbea1a7f03f4b0b1523ed54c1a63ebc3c1fc793795`。原完整失败另存 `perf-cjo-r3-results.json`。最新 `aa24b17ee` 追加4项暖metadata范围/错误顺序/policy/跨包隔离回归，原56项未修改，需在最终候选执行60项。

独立布尔值交接报告 `boolean-flow-mapper.md` 从原full-r1的220份实际XML确认：208经普通BinaryOp、12经pattern条件，均为尚无admitted结果值时提交短路蕴含，不与原7条Missing analyzer flow混计。普通BinaryOp的原结果类型晚于analyzer出口写回；`fbe0e274c5eebe9dcf880632f2fe0100a42e1187` 的共享入口先发布按原规则计算的类型，再执行同次begin/facts/complete，新增嵌套AND/OR原resolver值事件/外层捕获/非空蕴含回归。SOURCE typed入口已先要求resolved type；let-pattern另外缺真实predicate completion，类型前移不能计作这12条或全部220已修。保留原requireValue/normalize、真实operand完成与pendingSemanticTransfers；动态结果待本次候选验证。

独立宏报告 `macro-construction-handoff.md` 实读 main 原XML：同一个SourceModule完整key通过、4.271s，fixture无差异。但main的旧BODY近似遍历和DFA能力不同，不能据passed认为已正确执行宏构造。当前普通LL BODY访问了未被正式replacement替换的construction carrier；后续须核原module/files/parser代、constructionIdentity、Recordable与snapshot lookup。宏input `hasParenthesis` 的实际accept差异另有固定官方证据，不把它直接认作完整 `@a11(42)` 的失败根因，不改原Tokens、正文或期待。

可重跑的 `validation/pr17-resume/compare-baseline.py` 对C5定向16失败读取完整main原ZIP及R41/R42观察文件：2个main同key通过（`deserialized generic extend peers honor target substitutions and bounds()`、`common part cjo carries cjmp attributes and options()`），14个main未覆盖；Core同key在R41已有失败观察。原main计18,680条执行、15,874个完整key及重复ordinal全部保留；同key通过/失败均不代替根因考证，R41/R42缺key不判通过。机器对照另存 `ci-c5facd2-targeted-baseline-comparison.json`；最终候选须另生成自己的对照。

本地旧 `full-r1@02321179ff37b04a9aea57d790e3380350bcab62` 已到正常失败终态，`BUILD FAILED in 8h 20m 58s`，391个任务（169执行、5缓存、217 up-to-date）。实际新XML记录11,985条执行：9,371通过、2,055失败、559跳过，退出1，`inputDrift=[]`；原始流、环境、命令、输入hash、逐case ledger和原XML已封存 `build/pr17-resume/linux-full-r1-evidence.tar.gz`，SHA-256 `21ad1c2d38bab8518ab46a65a315ffe705b134638bb4c8e127380528ab0991fd`。该旧窗口含27个失败任务，LSP/Analysis API/低级API/stubs及部分raw/decompiler测试仍因旧API未编译，不能用它替代后续 `c5facd2b4` 的完整验证。analysis-tests 为5,183通过、1,744失败、546跳过；其中LLT有1,502失败，原正文和一致性检查保留，具体结果来自原XML，不按顶层日志推断。

旧窗口有220条失败包含 `No admitted value for a fact`，样本 `CfirAnalysisLLTPsiTestGenerated$Function.testNestedDefaultParameter2()` 的真实栈为 `Flow.requireValue → LogicSystem.normalizeStatement/addImplication → CfirDataFlowAnalyzer.mergeBooleanLogicOperatorFlow → CfirExpressionsResolveTransformer.transformBinaryOp`，对象为真实 `CfirBinaryOpImpl`。后续从短路布尔表达式的实际值发布与条件事实交接继续，不放宽 `requireValue`、不伪造值或删除正文。旧窗口没有 `Missing analyzer flow`，不能把这220条与原7条混为同一根因；最新候选仍需按实际原XML重新核对。

本地终态封存后，Linux镜像在确认工作树清洁后切至 `c5facd2b4`；这是接续源码，不是新增本地受测窗口。临时 `.wslconfig` 字段已恢复为事前 memory/swap 值，临时 swapFile 配置、D盘swap和导出副本已移除；仅本任务 keeper 与 `Codex-PR17-Regression` 已停止，原Ubuntu/Docker状态保持Stopped，原用户目录未删除。为后续SOURCE/Core/G3接续保留 D盘 `D:/code/intellij/cangjie/.scratch/pr17-wsl-runtime/ext4.vhdx` 工具链副本。恢复该副本时须重新登记 `/home/a/pr17-ubuntu22` 的 `/toolchains ← /home/a`、`/mnt/d`、proc/dev/sys等bind；不能直接递归删除有bind的chroot。当前Windows实施工作树和所有已封存证据保留。

验证候选已以快进方式发布为 `c5facd2b4bc0e761840544355f9789e8b2844181`，同一 PR 仍为 Draft。单 SDK CI 的 SDK 发现、LLVM JNI 构建和环境装配已通过；其两个窗口的实际终态与归档见本节顶部。本候选的机械 API 复审为限定 ACCEPT/0 REJECT，证据 `build/pr17-resume/final-api-gate.md`；40 段原测试多行正文无变化，所有正确错误/结构/identity 检查保留。

工具链口径更正：`main@200142275` 与当前候选的 `repo/gradle-build-conventions/buildsrc-compat/src/main/kotlin/common-configuration.gradle.kts` 均明确调用 `configureJvmToolchain(JDK_21_0)`。受测 SOURCE/CJO/frontend/PSI 模块没有改回17；本地 worker 的实际命令也是 `/toolchains/jdk21/jdk-21.0.2/bin/java`。AGENTS 的默认17说明及此前“项目 Java 工具链17”记述不能代替合并后的实际配置。17.0.21.1+2 是额外已安装工具链，21 是本次选用版本；CI 的具体发行版/补丁版本继续以环境日志和 `javaToolchains` 输出为准。

`b4da5b1117f0a1484733233be8c867c48c9b3aad` 的单 SDK 1.1.0 [CI 46176237684](https://github.com/lin-qingying/cangjie/actions/runs/46176237684) 在原 120 分钟作业时限处取消；test job 为 `141076183902`，不是全量终态。479 份已发布原 XML 记录 3,654 项：3,477 通过、162 失败、15 跳过。运行中的 analysis/LLT 没有发布完整 XML，日志中的失败不能混入这个计数。

其中 Wasm 生产编译已完成；DFA position lifecycle 17/17、FullId 37/37、限定 definition snapshot 11/11 通过，原异常 flow 检查及成功调用前快照、连续/嵌套 finally 回归均执行。CJO 整模块为 567 项，529 通过、32 失败、6 跳过；Core 原 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()` 保持 `metadata.imports.isEmpty()` 失败。其余 CJO 失败覆盖只读快照 buffer、FullId header key、pattern 声明/绑定身份、SOURCE function value/owned closure、常量图、冷 lambda header registry 和 provider timing 夹具；逐 key 与原栈在本次 ledger 中保留，不用定向绿清除这些失败。

前一轮 Analysis API、低级 API、stubs、LSP 的测试 API 迁移已经通过测试编译；Analysis API、stubs、LSP 已进入执行，低级 API 在取消前没有测试执行证据，不能据此宣称这些模块行为全绿。receiver 后续新增 import 错用了 `cfir.common`，已修为实际 `cfir.deserialization` owner；旧 raw builder 和反编译 fixture API 沿当前完整 `PreMacroCfirFile`、session family aggregate/provider load facts、Common checker 和 stub owner context 迁移，保持原正文、source/identity/错误断言。CHIR/链接器/JVM 后端测试 API 与 LLVM 行为失败保留为本次全量发现，不扩原 H6 后端实施余额。

原 `c4fc448c` 中 `Missing analyzer flow` 断言位于 `CfirDataFlowPositionLifecycleTest`，该类原13项均保留，并在本次17/17窗口覆盖通过；新增4项为成功 scalar 结果隔离和连续/嵌套 finally。原七条失败的逐例键后来从 attempt 8 原始日志找回，见本文件首节。只读历史对照另存 `build/pr17-resume/ci-b4da5b1-historical-comparison.md` 与 `ci-b4da5b1-partial-ledger.json`；原 XML之外145条已执行失败日志与未报告 key 独立保存，不拼接为全量终态。

raw API 静态迁移还发现独立宏生产合同差异：集成侧把 `MacroSurface*.hasParenthesis` 从实际 token 输入成功改成宏头出现左括号，缺闭括号/非法转义时不等价；固定 main 与官方 `14276740` 均以实际接受状态决定该标志。原宏正文和 `assertFalse` 保留，不能为入口编译删除。入口迁移不会修复这项生产差异，后续从 parser 输入成功、`MacroParsingJournal` 同次 occurrence/freeze 和两侧 raw 消费继续。证据与当前结构映射分别保存 `build/pr17-resume/raw-api-authority.md`、`raw-api-mapper.md`；catch/command 的旧快捷字段则按现有 `semanticTypeRef` 和真实 `nestedPattern` 读取，保留所有原类型、绑定、wildcard、owner/source 和零额外子节点检查。

原 CI job 日志、run/jobs/artifacts 元数据、原 ZIP/XML、逐 case ledger 与 SHA-256 清单已保存到本地 `build/pr17-resume/ci-b4da5b1-r2/`。原 ZIP `main-test-results-1.1.0-15279529381.zip` SHA-256 为 `4d0a927d8eefb822602e26a5b2e64d4d92e4a55aa902253f43c541b1ccefe1b6`；test job 原日志 SHA-256 为 `340c3e429a71fb44fd2e22a1a7a3c18699ff24aa0269a59eacd19195fe1d2c62`。早期长路径归档未完成的目录不作为完成 ledger。r9 已另封存 `linux-r9-evidence.tar.gz`，SHA-256 `12537d377192540c3d8bffbeea492be0760d2a2aea696408d6de49927685de93`。

合入前 main 同版 SDK 的原 ZIP/XML 已补归档：`main-200142275-1.1.0.zip` 为9,517,427字节，SHA-256 `deecd8dcc75eb6ab0d73bff0f36a05cbb441a12c0274ffbd8bc67ce7129a9975`，与 GitHub artifact `15252265476` 一致。2803份原XML共18,680条执行记录；完整class+name索引为15,874个key，重复执行报告和同XML内重名ordinal全部保留，各重复key没有混杂状态。`baseline-main-xml-comparison.md/json` 核对旧 `b4da5b1` 的307条已观察失败：32个main同key失败、155个main同key通过、120个main未覆盖。其中162条XML失败为21/75/66，145条仅日志失败为11/80/54。该证据补充不替代 `c5facd2b4` 的最终逐case窗口；历史同key失败不证明同根因，无key不标为历史或集成失败。

下一单 SDK 手动 CI 先在同一实际 SHA 上运行原 SOURCE/FullId/Core/providers/词法/高亮/CFG/正式消费定向组，随后执行完整 `test --continue`。两组各自原日志和 XML 分开保存，不重复计数。单 SDK 手动窗口采用 max-workers=1 和 360 分钟作业时限；普通 PR/完整 SDK 矩阵的既有调度及时限保持原配置。本地旧 `full-r1` 已失败结束，不能用它冒称后续候选整体验证。原70项/P0–P10、SOURCE 关闭清单和 Core 当前定义产品/逐 use CURRENT 授权继续开放。

### 2026-11-29 全量窗口与 Draft 验证候选

本地 `full-r1` 已从 `02321179ff37b04a9aea57d790e3380350bcab62` 执行完整 `test --rerun --continue`，原输入保持冻结；窗口已失败结束，完整计数与封存见上节。已遇到 Analysis API、LSP、low-level API、stubs 的旧测试 API 编译调用，后续候选迁移至当前 reference 诊断、公开 raw materialization、Source module owner、substitution 工厂、partial-state 游标和 declaration-cache 合同；没有开放 internal 实现或删除原断言。receiver 独立消费入口也保留真实 CJO 文件与所选 SDK 根的路径 owner。

候选从本地最新提交快进推回同一 Draft 分支，Linux CI 与本地并行执行。后续记录必须区分 `full-r1` 的实际受测 SHA、候选及 CI 的实际 SHA，不能用新候选覆盖旧窗口结果。最终受测提交、完整原始日志与仍待处理失败继续待本轮终态归档；原70项/P0–P10和 H6 余额保持原边界。

从远端 `c4fc448c575b7d96a5fe258639d96aa54aec8d64` 接续。主仓库仍为 `main@200142275d824efcb4d24f5f835e0376b0a357ad`，已有未跟踪产物及原 CJMP 实施树保留。本次实现树为 `C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`，分支 `codex/cjmp-main-integration`。共同基线、已合入 main 和 332 个已解决冲突均沿用下节，不重新合并旧冲突。

### Wasm 编译修订

`ChirFunctionLowerer` 校验真实入口和每个 dispatcher 块的 terminator；符号、常量与 import 收集使用同一非空终结指令合同。新 POWER 和按名内存操作保留明确的不支持诊断；RawArray 的 dimensions 是秩，不推导不存在的静态长度。Wasm 生产编译已在 `16237f32d1828463fe3cc2f1338fc54c81e300ba` 的真实 Gradle 窗口通过。原 H6 后端余额不扩展、不计完成。

### SOURCE/CJO 与 CFG 接续

异常、分派、清理和 completion override 节点通过 Analyzer 的真实 incoming 生命周期交付，不能由 Builder 填流。调用的每条完成路径在成功返回值提交前捕获不可变 flow；快照随节点、控制标签及 SOURCE 来源遍历保留。嵌套 finally 保存完成栈，按真实边先恢复内层、再替换被覆盖层、再进入外层；同一事件只发布一次。图的异常发布状态随 snapshot 保留，PRIVATE 资源根沿已登记 analyzer 关闭。结构性 DFG 输入与实际 CFA completion 分开，死亡 CFA continuation 的分析输入也保持原来源。

NativeFor 的初始化槽与模式宿主查询分开：正常声明解析、每轮成功绑定、后续字面量近似共用真实 owned initializer，保留 ITERATOR 运行时投影尚未完成的语义门。原变量、initializer、循环目标及原测试正文/断言保留。SOURCE 和正式消费夹具需要 CJO 时，调用现有 `cfirFrontendPipeline()` 的分析 → SAVE_CJO 组合；分析事实-only 入口仍只分析，不在分析 phase 中重新插入 writer。

原 R41 Core 定义输入仍开放。已经找回并归档 [原 R39 实施映射](cjmp-pr17-core-definition-entry.md)：限定 definition snapshot 接口已存在，当前 Core 定义产品和逐 use 的 CURRENT 授权仍需正式接入。保留 Box/CType、五 builtin、`metadata.imports.isEmpty()`、真实 Object/Any owning header、body availability 和普通 IMPORTED 身份；不得以包名、空声明或 body=0 代替定义输入。

### 已结束的本地验证窗口

| 窗口 | 实际受测 SHA | 真实结果 |
| --- | --- | --- |
| 完整受影响编译 | `16237f32d1828463fe3cc2f1338fc54c81e300ba` | 149 个任务，BUILD SUCCESSFUL；没有执行测试；输入无漂移 |
| 联合定向 r3 | `9a69205d6fcb1d06a859f044666b6a7f4eef2ede` | 2,494 项：2,383 通过、105 失败、6 跳过；输入无漂移。PSI 849/890，providers 222/225，resolve 709/720，CJO 521/566（6 跳过），frontend 82/93。SOURCE 因旧 ownership 夹具 API 编译错误未执行，不计入结果 |
| SOURCE/CJO 定向 r4 | `0784ce863dadf5c9fda9760a029c8028d3864855` | 680 项：609 通过、65 失败、6 跳过；输入无漂移。SOURCE 已执行，暴露分析-only 夹具遗漏 SAVE_CJO 和 finally 死亡 continuation；NativeFor 到达后续字面量近似的物理槽写入问题 |
| SOURCE/FullId/词法定向 r5 | `a156796543e29cb7ab0fe74b8afa42ad9f5c0cdf` | 372 项：318 通过、54 失败；输入无漂移。SOURCE 32/32，providers 70/70，高亮 15/15，词法 21/21；CJO 94/97，扩展 frontend 86/137。NativeFor 三例及 DataFlowPosition 17/17 通过 |
| 条件出口与 cache 复验 r9 | `6e914ea16653a1e93b2180aa875403bb5fa9fb4f` | 8/8 通过；输入无漂移。条件祖先观察点对位合并后的真实 IfConditionExit；cache 命中先通过完整事务发布，再在新活动事务内保持原阻塞和身份断言 |

r3 的限定 definition snapshot 11/11、三个新增嵌套 finally 用例均通过。新增成功结果断言曾误用于控制流-only lambda 夹具，已将成功返回值验证移至真正完成的普通 scalar 调用；原 lambda 正文和断言保留。上述修订不能以 r3/r4 的旧结果计作最新候选通过。

本次 Linux 用户空间为 Ubuntu 22.04.5，Gradle 9.4.0，launcher/实际公共 toolchain 为 OpenJDK 21.0.2+13-58；额外可用 JDK 为 Ubuntu OpenJDK 17.0.21.1+2，LLVM 14.0.0，仓颉 SDK 1.1.0 cjnative。SDK `std.core.cjo` SHA-256 与上次一致：`b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。LLVM JNI 已真实编译并通过 `ldd -r`，工件 SHA-256 为 `ed3a759e5f842450b6c8bbd22c70566476f8ffe376f91bcaf3a586fa7abd36f7`。JDK 发行版与上次 Temurin 不同，不能冒称完全相同安装。

初期 WSL 解压文件损坏、Gradle 缓存锁损坏及 C 盘容量不足的中断窗口均不计测试通过。重新校验压缩包并完整解压后，cjc 和 Core 哈希复核成功。本次改用 D 盘独立 `Codex-PR17-Regression` 验证副本及独立 Gradle runtime 缓存，原 Ubuntu 发行版保留。构建只开一个 Gradle 调用，max-workers=1，测试单 fork、2 GiB 堆；原主仓库缓存不作为新的可写 runtime 缓存。

本地证据根为 `build/pr17-resume/`。`linux-r3-evidence.tar.gz` 包含编译、r3 原始 Gradle 日志、命令、环境、输入 SHA、逐 case ledger 和原 XML，SHA-256 `856e1258b3c9b9b2682ac1f2c9b62025b021bdb7715945e00cdf447befeda0c0`；r4 另存 `linux-r4-evidence.tar.gz`。合入前 main 的同版本 CI 原日志为 `baseline-main-1.1.0.log`，R41/R42 原失败及参数为 `baseline-r41-r42-failures.json`。不能把旧 XML 或编译成功计成当前测试通过。

### 当前验收入口与余额

SOURCE 两 parser、CJO/FullId/限定 snapshot/Core、providers、词法/高亮、异常和 NativeFor、正式两段式及 SOURCE 消费已取得上表终态。r5 的扩展 frontend 中，大批额外 `CFIR_NO_CORE_OBJECT` 来自两个直接配置夹具没有登记实际 SDK 依赖根；已改用原生产 SDK selector 和同一 dependency scope。r7 在 `b5949bde78723c5375d977046893429d9c80ee0f` 复验 25 项，19 通过、6 失败，保留未配对 common/extend 等原失败。r6/r8 的 cache 夹具 bootstrap 失败日志保留，不能以最终 r9 覆盖旧失败记录。

完整 `test --continue` 从包含最新代码与本节记录的提交开始，另存实际 SHA、命令、环境、原始流、输入 SHA 与原 XML。R41 Core 定义输入仍失败，扩展 frontend 与全量其它失败按实际终态继续记录，不宣称原70项或整个仓库全绿。

原 [70 项/P0–P10 计划](cjmp-framework-review-and-fix-plan-20260928.md)、[完整 SOURCE 关闭清单](cjmp-source-chain-delivery-20261116.md) 和各实施入口保持开放，不以编译、局部 CFG 或单个 SOURCE 正例增加整项计分。R41 的 529/528/1、R42-c 的 141/136/5 和合入前 main CI 分别为历史基线，不能拼成当前通过数；Core 定义、ordinary/common 引用分类、初始化/const/tuple 槽及 extend 余额继续按原计划。PR 保持 Draft，最终合入由用户确认。

## Draft PR #17 与主分支集成（2026-11-28）

PR 分支起点为 `92928bd070fb00c06e956237e6c394efa7b9a0ee`，合入的主分支为 `200142275d824efcb4d24f5f835e0376b0a357ad`，共同基线为 `6b6573fd994b1f813796b3ff809ac26b745a216f`。初始 332 个冲突路径，含 317 个双方修改、6 个双方新增和 9 个删除与修改。85 个初始冲突路径为生成文件。全部初始冲突已处理，进入编译与行为验证。[Draft PR #17](https://github.com/lin-qingying/cangjie/pull/17)

| 冲突范围 | 初始路径 | 已解决 |
| --- | ---: | ---: |
| CFIR 树、生成器及生成文件 | 102 | 102 |
| CFIR 其他模块 | 128 | 128 |
| Analysis、低级 API 及反编译 | 55 | 55 |
| Compiler、PSI、CHIR 及其他模块 | 47 | 47 |
| 合计 | 332 | 332 |

Linux 本地验证环境为 Ubuntu 22.04.5、Gradle 9.4.0、Temurin 21.0.13+9、Java 工具链 Temurin 17.0.21.1+2、仓颉 SDK 1.1.0（Linux x86_64 cjnative）及 LLVM 14.0.0。SDK 实际 `std.core.cjo` 的 SHA-256 为 `b1d655e54e4dd27b88ffc3cd62394c36ea7afd222916b73227efa74e4503d452`。CI 发现了 20 个 Linux SDK 变体。首次推送 `21c16e5cb4997b6d92e896293c1fba2342a8b150` 后，获得授权规范化七个提交标题，更新为相同文件树的 `781891ab8db43d3f29c76d095a2170678ee569c5`。后者的 GitHub 提交标题检查、SDK 发现和 LLVM JNI 构建均通过。[Linux CI 运行](https://github.com/lin-qingying/cangjie/actions/runs/46134396153)

| 验证窗口 | 实际受测提交 | 已确认结果 |
| --- | --- | --- |
| Linux 定向第 4 轮 | `d23cc86fd6c6466b0c42ee7bb85c0d4237fd2ec3` | 已报告 185 项，124 通过、60 失败、1 跳过。Frontend worker 在宏 token 循环失去进度后被停止。CJO 受 Analysis API 编译阻塞 |
| Linux 定向第 6 轮 | `21c16e5cb4997b6d92e896293c1fba2342a8b150` | 执行 223 项，201 通过、22 失败。Providers 84/84，导出输入快照 64/64。PSI、Resolve 与 CJO 的测试编译进入下一轮 |
| Linux 定向第 7 轮 | `39950914612e1ee6bc19d16c893c296d1fa7d0d4` | 执行 550 项，501 通过、49 失败。Providers 84/84、Resolve 106/111、Frontend 57/69、PSI 254/286。CJO 测试编译卡在 FullId 夹具的断言函数名，已在后续提交修正 |
| Linux 定向第 8 轮 | `167f90ae7062190870a14f72f3caeb12f7360c07` | 执行 347 项，289 通过、58 失败。Frontend 48/48、Providers 76/76、Resolve 85/86、CJO 80/137。Frontend 与 CJO 本地测试 worker 使用 2 GiB 堆 |
| 本地主分支回归 | `02f270f4bc405a091fefaff852f045fa2592c92c` | 按交接要求暂停 `test --continue`。已归档 314 项测试结果，312 通过、2 跳过。Wasm 生产编译另有 12 条错误。首次尝试在执行测试前结束，两个输入各有独立日志 |
| GitHub 主分支回归 | `39950914612e1ee6bc19d16c893c296d1fa7d0d4` | SDK 发现及 LLVM JNI 构建通过。首批 SDK 作业已进入 `Run main repository tests`，后续推送触发新矩阵。[运行记录](https://github.com/lin-qingying/cangjie/actions/runs/46134914684) |

第 7 轮实际验证了三项 SOURCE FullId、导入泛型正文、泛型 enum 配对及 payload 不匹配负例、两种前端的配对注解和源位置。后续补丁在隔离运行中通过 46 项宏构造与告警测试、49 项异常及 if CFG 测试，以及 73 项宏转义和词法测试。完整提交的 Gradle 复验继续进行。

第 8 轮的限定定义快照 11/11、SOURCE 包图 10/10、来源身份快照 8/8、异常及 if CFG 49/49。一次 JVM 类初始化循环影响了 22 个 CJO 测试。改为按需读取同一真实解析器后，单独复验了三种类加载顺序，初始化依赖 suite 通过 10/11。原 R41 Core 用例仍在 `metadata.imports.isEmpty()` 失败。FullId 的正常读取、隔离作用域、重入、精确路径及不同 manager 的八个原用例已通过补丁覆盖层的隔离复验。CJO SOURCE 保存的实际声明根与公开 wire binding 继续按各自身份验证。

合入前 `200142275d824efcb4d24f5f835e0376b0a357ad` 的 GitHub 矩阵 20 个 SDK 测试作业均失败。同版本 SDK 1.1.0 作业记录了 12 个失败的 Gradle 任务，已保存具体测试名及编译错误用于对照。[主分支基线](https://github.com/lin-qingying/cangjie/actions/runs/46109990741)

### 暂停交接

- 最后一批 CJO 修复已纳入。原 SOURCE 重导出失败的 16 项在隔离补丁覆盖层通过，扩展验证另在固定 PSI 构建产物后完成。普通 FullId 和限定 SOURCE 根、类型向量边界、导出泛型键等隔离复验通过 31 项。导入 F-bound 和回滚夹具通过 6 项。这些是对应补丁覆盖层的结果，交接分支整体仍需在同一 SHA 上重跑。
- 从 `compiler/wasm/wasm-codegen` 的 `ChirFunctionLowerer`、`WasmCodegenPlan` 和 `WasmTypeMapper` 处理主分支回归的 12 条编译错误。输入变化涉及可空 CHIR 入口及 terminator、新操作枚举、RawArray 用 rank 取代长度。保留真实入口和终结指令校验、现有支持行为和不支持操作的诊断。原 H6 后端余额继续沿原计划。
- 7 项异常 DFA 用例在类初始化修复后到达原 `Missing analyzer flow: ExceptionTransferNode` 检查。后续从 `ControlFlowGraphBuilder.routeException` 与 `CfirDataFlowAnalyzer` 的交接处继续，保存调用成功前的实际 flow、异常经过 catch/finally/资源清理的路径与嵌套完成关系。综合设计及原用例入口保存在 `validation/exceptional-dfa/implementation-entry.md`。原 R41 Core 输入、历史 SOURCE 槽与 extend 余额见本节上文。
- 恢复后以远端最新提交为准，先复验 PSI 与高亮、CJO SOURCE/FullId/限定快照、Providers 和 Core 输入，再完成全量 `test --continue`。本次部分回归的环境、完整 Gradle 日志、退出码和实际 XML 在 `validation/main-regression-2/`，相对于下文记录的本地证据根目录。

第 6 轮已复验 R42 alias 装配。R41 的 Core 定义输入失败仍有原测试入口 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots`。该用例需要作用域内的真实当前定义产品。已记录的 CJMP 历史分歧包括普通有界 extend 的私有成员导出、Common 静态调用初始化器以及 Common const 和 tuple 的 CJO 槽。SDK 1.1.0 的独立消费端实际执行 Common 静态初始化器，且输出随 specific 对应函数更新。原始断言继续保留。

原有的 common extend 重载余额从 `CfirCjmpExtendKey.sameKeyAs` 的真实 nominal counterpart 和 `ResolveUtils.expectedExtensionReceiverType` 的逻辑接收者继续。隔离实验已经观察到两原例通过，并保留同名但无真实绑定的 fixed symbol 负控。完整双向分组、泛型头及低级 API 验证继续按 [11 月 24 日 Source Owner 接续](cjmp-source-owner-continuation-20261124.md) 实施。

本地原始日志在 `/workspace/work/cjmp-pr17/validation`。每轮保留实际 SHA、参数、工具链与 SDK 校验值、完整 Gradle 日志、退出码和该轮生成的测试 XML。隔离的枚举、注解、同签名冲突和导入正文复验另有日志。Analysis API 使用 `CaValueParameterSymbol.correspondingField: CaFieldSymbol?` 表达主构造器 `let`／`var` 产生的实际成员字段。原 main 的 `correspondingProperty: CaPropertySymbol?` 调用方已迁移。

原 70 项及 P0–P10 保持开启。沿下文的实施入口继续，重点是 P8/S1–S7 的 PSI 与 LightTree SOURCE → CJO → 正式消费端、限定定义快照、真实 Core 定义输入及作用域内 SDK 选择。保留 R41 Core 和 R42 alias session 的复验入口及原测试断言。

> R41最新完整终态：[证据记录](../build/r41-continuation-evidence-20261128.md)、[真实结果](../build/cjmp-invisible-peer-20261125/r41-final-source-publication-20261128-a-results.json)。fbc812ff完整529/528/1，Source18/providers52/原FullId1通过，全部新Work6/原context publication7和原图五失败通过；54原XML/流归档已解压与磁盘长度/SHA核验，输入/SDK无漂移。唯一原Core定义输入失败继续实施真实当前定义产品/scoped SDK选择，禁止fake Object/Any、包名current投影或body=0。原70/P0–P10及完整SOURCE/其它验收余额保持OPEN。

> R41最新实际接续见 [证据记录](../build/r41-continuation-evidence-20261128.md)：R1/R2 b166/166、原owner首次capture负控和Owned未选注解拒绝通过；原XML/流全部核验、限定v2 gate接受。完整final SOURCE publication/唯一Work.freeze生产已应用，编译ba6a8c6f退出0；新Work/graph回归与完整gate待核。R40 a原514/508/6全部保留，Core1与图五项不能按编译关闭；原70/P0–P10完整OPEN。

> R38最新[接续](cjmp-export-preparation-continuation-20261128.md)：g真实完整514/479/35，Source18/providers46/FullId1通过、全suite报告/无漂移；33未选header缺原context完成路径、1新增alias请求计数断言和Core1仍失败。e124只是已报告子scope，fSource18陈旧；验证脚本已修逐task rerun/选择器任务归属。下一R40 actualPublished content owner header能力，不以已完成产品重复请求或session-global provider兜底；原70/P0–P10完整保留。

> R38最新[接续](cjmp-export-preparation-continuation-20261128.md)：e真实124/124、Source18/FullId1/providers45/header60通过，input/SDK无漂移；静态v3/context接受。新增serialization7旧选择器错绑provider未执行，已修脚本；shared constant双session回归已接入，f完整serialization联合窗口待核。下一Core真实定义产品映射在build/r39-core-definition-product-mapping.md，原70/P0–P10仍OPEN，不以局部绿关闭。

> R38最新[接续](cjmp-export-preparation-continuation-20261128.md)：b真实120/118/2，原FullId通过，SOURCE两个operatorsConversions仍报APILevel缺准备类型；9851输入/SDK84同SHA、完整XML与流已核验。第一gate因混代类型R1拒绝；最终签名/消费域/完成后边重检和11项回归已实际继续修订，c新冻结与v2审查待核。原70/P0–P10及完整SOURCE范围保持OPEN。

> 最新[导出输入准备接续](cjmp-export-preparation-continuation-20261128.md)：原FullId在新冻结窗口真实61/60/1，Any的annotations组合比较失败，输入/SDK无漂移；共享header/type/canonical准备、接口分类和初始化依赖生产已前移，最新50d33f9d行为待核。原70/P0–P10完整范围及全部余额保持OPEN，不以首批编译成功关闭整项。

> 最新[parser/annotation真实实施与验收](cjmp-parser-annotation-continuation-20261127.md)：公共parser v2七文件已合入；r36-b完整1156/1127/29，SOURCE18、Receiver28全部通过，PSI668仍有28失败。flag-only annotation context与官方证明的ParserSeed缺体消息已修，r37-a475/474/1，原annotation2/2、Seed13/13通过；新增文法/错误事务22项修装配后r37-c464/463/1，22/22通过。全部Source/SDK无漂移、原XML/流已核gzip/SHA，唯一serialization余项为真实当前Core定义输入。当前无行为冻结；原70/P0–P10及其余PSI25/TwoPhase14余额不关闭。

> R35最新真实终态：完整alias/source窗口506/504/2、SOURCE18/copy46全通过，Source/SDK无漂移；alias定义环/有限泛型嵌套获限定ACCEPT，修新增this模型断言后原XML确认定向13/13、文档检查通过。公共assignment parser七文件61258字节候选已落盘未合入，worker因rateLimit停止、独立gate待核。[当前实际代码、证据和下一实施](cjmp-alias-parser-continuation-20261127.md)优先于下方旧RUNNING。原70/P0–P10及Core/TwoPhase余额保持OPEN。

> 最新[alias与赋值文法接续](cjmp-alias-parser-continuation-20261127.md)：r33-b真实完整646/624/22，frontend146全部报告、无worker异常，SOURCE18/copy46/finally26全通过；原22失败及Core定义输入余额保留。r35已实际修引用联合资格、被动Alias和定义环/有限泛型嵌套，编译22e7740a成功；exec53250新冻结behavior待核。公共assignment parser完整候选正在准备，未合入；原70/P0–P10不关闭。

> 2026-11-27完整性更正：r30-d原stderr也有frontend worker堆耗尽，505/466/39是已报告计数，不能指完整矩阵。当前编译JUnit方法92+28+26=146；r33-b显式2GiB窗口d0aa1d09/exec27076正在执行，Source9847/SDK84冻结。完整FullId/BODY/Primary修订已编译；新raw matrix有JUnit3断言重载问题，std.core还需真实当前Core定义输入，R-role需类型+真实target联合资格；具体报告及候选在[最新记录](cjmp-source-consumer-repair-20261127.md)，原70/P0–P10保持OPEN。

> 2026-11-27 r32-a真实544/522/22，SOURCE18含原14及复制46全通过，finally26因worker堆耗尽缺XML，完整矩阵未闭合。r33已应用完整FullId字段、Primary正式Object消费、Initialization真实缺失BODY setup、body0首F筛选和super constructor角色修订；82377cee编译/文档验证exit0，新行为待核。[最新实施与证据](cjmp-source-consumer-repair-20261127.md)优先于下方旧状态，原70/P0–P10保持OPEN。

> 2026-11-27最新磁盘核对和修订见[正式消费修订](cjmp-source-consumer-repair-20261127.md)：r30-d完整505/466/39已封存，r31测试源码编译成功；r32 typed selector/显式package/annotation owning修订限定接受，VArray原slot独立冻结与编码已接入、编译984a0421成功，行为待新冻结窗口。初始化完整候选尚未应用，实际eager成员阶段缺口继续按固定K考证；原70/P0–P10不关闭。下方“84a8d61d仍待核/新字节行为0”等均为历史时点。

> 最新[B1/B2正式消费接续](cjmp-formal-consumer-continuation-20261126.md)：pure registry/请求缓存前授权、队列原scope、BoundContexts与decoder选择、selected/aliases同根目录及normal header升级已接生产；单F provider、显式header/default/initializer/body frontend能力已改，三cold caller与两callback依固定authority迁移。G1/G2/G3有界旧拒绝已逐项修订，最新84a8d61d/exec54046编译仍待核；新字节行为0。下一核真实编译→冻结FormalConsumer+SOURCE+copy验证，再完整正式消费门；旧r28-d498/481/17不替新字节。原70/P0–P10保持OPEN。

> 2026-11-26最新[copy metadata接续](cjmp-copy-metadata-continuation-20261126.md)：d真实498/481/17，SOURCE18含原14与copy/Published46全部通过，完整serialization434/417/17；51原XML逐份gzip/SHA/字节数核验，两原终端流及9845输入/当前SDK84同SHA封存。C1/C2复制冻结与父Default静态环修订获有界PASS，resolve测试源码已编译；Iterator按SDK真实abstract class纠正新增错误断言，正式IMPORTS前置已接。余17为7个BODY driver/真实外包消费前置、4 eager header/4声明完成生命周期、missing-target与VArray raw各1。旧a/b/c与日志包装器恢复限制保留，无活动本轮Gradle。下一直接按r28完整mapper实施B1/B2正式consumer，不以局部绿关闭原70/S1–S7或Owner/alias/诊断余额。

> R26当前终态[接续](cjmp-owner-initialization-continuation-20261125.md)：e61/61；f完整serialization434/424/10、45原XML与9844输入/本轮SDK46前后同SHA已封存，exec60930已退出，不再按运行中轮询。正确body initializer Return已通过原回归，旧“一律null”已按固定N纠错。余10为4 SourceParent/RHS正规前置、4 eager header/index、1 missing-target期待、1 VArray raw-save；先读新Return authority、full-failure partition及read-boundary gate后直接继续B1/B2完整正式消费迁移，保留所有正确期望/原始失败。Source fixture生命周期与D/E原槽语义在本轮open代理只读准备，未改原测试；normal binder/provider/decoder boundContexts/Published/aliases仍OPEN，原70/P0–P10和140/120/20余额未关闭，无活动本轮Gradle。

> R26真实initializer Return最新[接续](cjmp-owner-initialization-continuation-20261125.md)：固定N已证body内local initializer保留原F，先前“一律null”概括错误；主线程生产已纠正并保留原正确回归，e新字节61/61、9844与本轮SDK46同SHA/三个原XML封存。完整d模块432/421/11已按4 SourceParent/RHS前置、4 eager读取、1 Return、1 missing-target期待、1 VArray raw-save分域，不改正确测试或弱化守卫。当前f完整serialization新冻结（exec60930）仍运行，终态待核，禁止改输入。B1/B2正式binder/provider/decoder boundContexts/Published/aliases全迁移仍OPEN；原70/P0–P10及140/120/20余额保留，不能按61局部绿关闭。下方历史initializer-null结论以本条固定N纠错为准。

> R26 typed/保存槽最新[接续](cjmp-owner-initialization-continuation-20261125.md)：type/FullId/common-policy/value需求、borrowed角色/原F与metadata固定点、TP最终bounds来源、完整classifier member headers、e/d/P实际slot及G1–G4修订已继续实施。a窗口真实44/43/1，9844输入前后同SHA与两份原XML封存；唯一新测试把typed错误要求到create拥有阶段，已按真实阶段修订，正确SOURCE期待不变。最新slot/annotation gate和附加回归仍准备中，全部新字节尚无行为通过；normal binder/provider/decoder boundContexts/Published/aliases尚未迁移。四parser负例已独立确认正确，不能改期待。当前无活动Gradle，原140/120/20及70/P0–P10保持OPEN；先新冻结验证与slot gate，再完整正式消费迁移。

> R26拒绝修订最新[接续](cjmp-owner-initialization-continuation-20261125.md)：完整context/occurrence比较、独立owning/lexical环与typed参数/helper/TP槽、helper正文隔离、不可变增量registeredHeaders已继续实施，43995f90实际8/8及原XML保存。R1/R2/R8typed需求/借用绑定/广测试、新字节复审及normal consumer/decoder/Published/alias原子迁移仍OPEN，不以8例关首组件或Owner6；无活动Gradle，下一按两份request拒绝报告继续，原70全范围保留。

> R26第二组件最新[接续](cjmp-owner-initialization-continuation-20261125.md)：真实保存槽request三域及纯header seed直接e下行构建已实施，f9df0f0a实际7/7，原XML/daemon保留。normal provider/旧全包ownership索引/decoder boundContexts/aliases目录与default-annotation Published仍未迁移，不能把7例绿计作Owner6或原20失败闭合。下一完整绑定/能力/发布/caller迁移按r26 mapper和新request审查继续；无活动Gradle，原70/P0–P10全范围及历史修改保留。

> R26最新首阶段见[接续](cjmp-owner-initialization-continuation-20261125.md)：纯HEADER_REGISTRY/CONTENT能力和不读e的header索引已实施，三个官方CJO能力隔离用例bf41c934实际3/3，原XML/daemon保存。正常消费者仍未迁移旧全包ownership索引，不用三例绿关闭R26/六个owner失败；下一完整request三域/header ancestry/读范围/alias原子发布/default-annotation能力按mapper实施。无活动Gradle，原140/120/20及全部70/S1/ND/F/parser/CJO余额保留。

> 2026-11-26 01:42最新[owner/R26接续](cjmp-owner-initialization-continuation-20261125.md)：337f29df完整140为120通过20失败，原112/SOURCE32全通过，16原XML/10800输入/SDK84同SHA封存。mandatory FuncBody、finalizer完整签名/参数布局及MessageFormat this引号已修，6cb9207c编译过，行为0。剩余选中正文root F/owner上下文与alias视图完整合同已考证到R26 mapper，下一main实施三域request/header registry/loader/decoder/原子aliases/provider与按需内容能力，禁止全包/名称兜底或root特殊修补。当前无活动Gradle，不重复旧DONE/CANCELLED窗口，原70/S1/ND/F/parser/CJO余额继续。

> 2026-11-26 01:18最新[owner/finalizer接续](cjmp-owner-initialization-continuation-20261125.md)：R24已确认取消并封存XML0/无输入漂移，不重复旧RUNNING；真实FINALIZER位/首次CJO Finalizer header、qualified双诊断/裸this及SOURCE binding拥有链修订已落盘，c596/43c596/a3cb编译成功，完整行为0。新queue337f29df/PID16072在10800输入/SDK84冻结下再验140，等待真实终态封存，不能改冻结源码。source位置、parser/S1/ND/F/CJO/原70余额继续，原112绿不关闭全链。

> 2026-11-25 19:50最新[owner/SOURCE接续](cjmp-owner-initialization-continuation-20261125.md)：87a00341完整140为114通过26失败，原112/SOURCE32全部通过，16原XML及10800输入/SDK84同SHA封存。终态后已修constructor重复tag身份与canonical裸Ref/Member语法投影，并加强错误binding-source断言而保留所有正确语言期待；0ec85909编译过。新queue1c620477/PID41788正在新冻结窗口再验140，不重复启动或改冻结源码。下一完整finalizer语义/首次CJO header、source位置验收与S1执行表/ND/F/CJO/原70余额按接续实施，目标不关闭。

> 2026-11-25 19:27最新[owner/SOURCE接续](cjmp-owner-initialization-continuation-20261125.md)：bb4edc27生产与新增28真实receiver测试编译成功，后续queue87a00341正在联合140（PID45200），10800输入/SDK84已冻结。前端分段原XML为106/80通过26失败，不是全140终态；新失败和SRC Ref/Member投影、名义身份、finalizer及source-kind核证继续，原正确期待保留。87的完整原XML/输入封存需等实际终态，不重复启动；最新进程/文件入口及全部原70/S1/ND/F/CJO余额按该接续继续。

> 2026-11-25 18:18最新[owner/receiver接续](cjmp-owner-initialization-continuation-20261125.md)：832fc280真实112项90通过22失败，原15XML与同10763输入/SDK84封存；Parent36/Native16/finally26/LLT2全通过，SOURCE32为10/32，形参被错误附加Member的回归保持正确期待。终态后已删除ordinary最近receiver补写，resolver unique与writer共同发布selected class/extend对象，统一槽遍历、compound地址一次求值及finalizer物理边，generator已正式刷新。87a05620正在完整相关编译，exec82962；先核实际终态，不重复启动。新源码复审及真实receiver回归候选独立准备，完整SOURCE/70/P0–P10保持OPEN，ND/default/输入代次与CJO消费余额继续。

> 2026-11-25最新[invisible peer接续](cjmp-invisible-peer-continuation-20261125.md)：完整声明输入、四表/own前步骤、父header prepare捕获、独立返回上界、eligible序列及正式requirements候选已应用。旧e37ab397 scope15为14/1，正确RAW期望保留并修；2c9adade生产编译过，bf022ade正在新8/scope15/facts21实跑。冻结gate新增R12–R14修订未复授；R9最终表/旧extend消费退休/正式诊断、原SOURCE32和frontend92继续OPEN，不按窄绿关闭原70。

> 2026-11-25最新[peer事实接续](cjmp-peer-facts-continuation-20261125.md)：Core不可变关系facts、默认/显式同prepare路径、source-aware normalizer与纯裁决已接，facts slice源码APPROVE。06f540f9实跑60/60（facts21、Index24、scope15），450af98d实跑92为91/1新fixture失败（SOURCE32全过/LL编译过）及全部原XML独立保存，修正后新21实际通过。完整invisible peer逐声明检查/非函数MemberMap/原92和70继续OPEN，不用局部绿关闭SOURCE。

> 2026-11-25最新[父图与消费接续](cjmp-source-supertype-continuation-20261125.md)：symbol完成产品、断环前真实Object、结构化缺core诊断、Source/explicit/CJO来源及退休phantom根已落盘。52fbb643测试编译失败保留；dcd7bae0实际111项108/3失败，resolve父图64与SOURCE32全通过，scope三失败已修并由0a7ab4b7独立15/15复验。extend scope新增冻结匹配/receiver/member/peer候选，编译与cold/hot/alias生命周期有证据，但完整门仍REJECT peer分类输入域与constraint-invisible表；下一共享facts/纯裁决及独立检查表继续。所有旧失败独立保存，原SOURCE/70/P0–P10保持OPEN。

> 2026-11-24最新[原symbol文件归属接续](cjmp-source-owner-continuation-20261124.md)：provider全集精确symbol查询和SOURCE真实文件调用已实施，限定源码PASS。正常SDK4f723f48真实169项159通过/原10失败，完整前端92为82通过/10失败，SOURCE32含原SOURCE14/StoredMember四项全部通过；15原XML、9991选定输入同SHA与SDK84观察证据保存。早期未配置SDK的57/57及140项95/45窗口保留，不混计或冒称正确SDK；未删继承guard。generateTree本轮32a34022 DONE0。下一完整父图产品/结构化缺Object诊断/退休phantom根及完整classifier batch继续，原70/SOURCE不关闭、不改原正确断言。

> 最新[nominal域与物理root接续](cjmp-nominal-root-domain-continuation-20261124.md)：原prepared group/snapshot已记录实际声明域，Source文件槽／CJO原header顶层位提供root证明，明确来源分流、真实seed/包/模块/kind/role/TP守卫已实施。f6102f0b真实71/71，10036输入/SDK84同SHA、十原XML独立保存；85a0c53e实际serialization370与raw2通过、完整前端92为82通过/10失败，模型编译失败窗口与输入漂移及614的一例装配失败全部保留。根记录不替代尚未接入的actualizer、完整type closure/cache或原SOURCE/70；未改定时任务，继续原授权工作。

> 最新[classifier／约束接续](cjmp-classifier-constraint-continuation-20261124.md)：公共childSubstitutor必填API与全部caller已迁移，原三个测试保留、新五回归实际执行；aefdd421为23/23，10034输入/SDK84前后同SHA、三原XML真实窗口，de9e91e0的checkers/LL生产编译成功。CJMP当前仍显式Empty，完整owner/classifier证明和原10项失败继续OPEN；旧完整92的82通过/10失败和SOURCE28不代替新API整套验收。未关闭70/SOURCE，未改定时任务。

> SOURCE补验 `7f9572d4` 已28/28：两parser SOURCE14、canonical8、未导出签名负例2、冻结类型4，八原XML、10034输入/SDK84前后同SHA独立保存。完整前端92仍以 `6a4e4995` 的82通过/10失败为准，不重复累计。后续公共泛型约束childSubstitutor必填API正在实施/编译，旧绿不能代替新代码验收；[前端接续](cjmp-frontend-integration-continuation-20261123.md)保留全部失败。

> 最新[两段式前端接续](cjmp-frontend-integration-continuation-20261123.md)：原annotation binary来源判断已修，定向9025d837为8/8；完整6a4e4995的前端92项82通过/10失败，联合canonical8与PSI SOURCE7共107项97通过/10失败。同10034输入/SDK84两端SHA、四原XML独立保存。两parser完整SOURCE矩阵另补验，不能把PSI7冒称全部；10项前端失败和统一classifier比较输入继续实施，完整CLI程序验收才后置。定时任务保持ACTIVE/10分钟，未修改。

> 2026-11-23范围纠正：`compiler/frontend` 的 `CjmpTwoPhaseCompilationTest` 是直接调用前端流水线的 common SOURCE→CJO→specific 集成门，92项全部继续当前验收；仅完整CLI驱动、命令行程序包装及发布验收后置。最新 `65a24d29` 完整实跑92项81通过/11失败，0错误/跳过；10034输入与SDK84前后同SHA，原XML及逐key账见 `build/cjmp-frontend-integration-20261123/65a24d29-{results,input-window,terminal}.json`。旧泛型key碰撞、HMPP身份、block local与header五项本轮通过，但扩展配对/private成员、初始化/const值、annotation、enum仍失败。完整SOURCE与原70项保持OPEN；定时任务cjmp只读核验ACTIVE/10分钟，没有修改。以下历史“CLI独立92项”称呼不作为后置这套前端门的依据。

> 2026-11-23最新Value/receiver已真实联合 `2936e09b` 449/449，随后端点有序投影新字节 `2b6b7a44` 定向86/86，0失败/错误/跳过；两窗口分别同10034输入/SDK84 SHA，55/11份原XML独立保存。第八receiver gate限定源码ACCEPT，不授完整初始化授权/Source生命周期或原整项关闭。新实现、所有失败/八轮拒绝、程序点修正和接下来的正式初始化发布/replay/CLI/LL/typed setter/pure canonical D余额见 [最新tuple/Value接续](cjmp-tuple-value-continuation-20261123.md)。目标active，定时任务未修改；下方旧字节按时点保留。

> 2026-11-23包装/调用调度补齐后最新178fcc37实跑49/49，9e05b53f SOURCE联合405/405；10030输入/SDK84同SHA，52原XML无损核验。Named/Inout透明边界、Optional保留真实事件、call-enter后deferred body及原7case真实差分/新增6覆盖见[最新生命周期接续](cjmp-dfa-lifecycle-continuation-20261123.md)。原43/399和全部旧失败独立保留；完整F3/value/payload/G3/原70仍OPEN，未改定时任务。

> 2026-11-23公共DFA生命周期基础已实跑43/43，SOURCE联合ca20506f真实399/399；10030输入/SDK84同SHA，52原XML无损逐SHA核验。Flow/Context所有权、default/finally/闭包/loop实际路径及semantic-ready产品门已应用；全部失败与下一完整tuple/value-generation/payload及正式消费余额见[最新接续](cjmp-dfa-lifecycle-continuation-20261123.md)。完整G3/R5/SOURCE/原70/P0–P10仍OPEN，未改定时任务。

> 2026-11-23最新G2/flow基础已实跑48/48；SOURCE联合ab20f5a2真实377/377（SOURCE18、canonical8、负例2、SDK5均实跑）。10028输入/SDK84同SHA、48原XML无损逐文件核验；全部旧失败、三轮primitive拒绝、限定ACCEPT及下一analyzer/正式消费边界见[新接续](cjmp-g3-flow-variable-continuation-20261123.md)。G3 NOT READY，完整G2/SOURCE/原70/P0–P10仍OPEN；定时任务仅只读确认ACTIVE，没有改动。

> 2026-11-22控制目标批次已实跑397/397（SOURCE18/SDK5含在内），解析边界另21/21；两窗口输入/SDK均同SHA，47+3原XML无损核验。b57fe0a1的退出1是旧resolve测试API编译失败，未执行用例不计；后续API迁移与真实lambda completion driver已复验。G1/G4与target可重绑仅有限ACCEPT，完整G2/G3/enum F/readiness和原70/P0–P10仍OPEN。[最新接续](cjmp-source-target-continuation-20261122.md)含全部失败和下一真实阶段合同；旧状态按时点保留。

> 2026-11-22统一控制目标已正式生成并应用；36a30a36的LL与测试源码编译通过，7e088ff6真实397项395通过/2失败，原SOURCE18与SDK5实跑通过。10022与SDK84前后同SHA，47原XML无损核验。G1/G4与target可重绑合同获限定ACCEPT，专用For节点/共享死边与原冻结target失败修订正在df7a45ad编译；完整G2/G3、enum F/readiness仍OPEN。[控制目标接续](cjmp-source-target-continuation-20261122.md)保存每次失败及完整余额。下方旧候选状态不覆盖新磁盘，完整SOURCE/70/P0–P10保持OPEN。

> 2026-11-22 最新实际252ed380为395/395、无失败/错误/跳过，原SOURCE18/ordinary12/SDK5均实跑；10033与SDK84前后同SHA，46原XML无损归档核验。[正文接续](cjmp-source-body-continuation-20261122.md)顶部保存完整结果、所有旧失败及新的正式body/initializer API。完整SOURCE/70/P0–P10仍OPEN：LL编译卡共同Pattern的decompiler消费；统一原Jump/target/for八路径候选尚未应用，raw/DFA/CFG/copy/CLI/LL/readiness和逐ID余额继续。

> 2026-11-22 当前共同 SOURCE33 ordinary reader 与 Pattern 合并源已应用；a5afc993 正式生成完成但 tree 编译失败，旧 383/11 保留为最后行为窗口。[正文接续](cjmp-source-body-continuation-20261122.md)列出真实终态、被撤掉的非原子发布、全部 P/raw/CFG 同步及新5项未验测试。完整 SOURCE/70/P0–P10 不按局部源码改动关闭。

> 2026-11-21最新06ac310a真实373/3失败，原SOURCE18/新consumer2/canonical8/snapshot40/copy21通过；9917同SHA、135924字节原XML同窗口。[省略签名接续](cjmp-source-signature-continuation-20261121.md)保留所有失败与限定ACCEPT。完整annotation及PRE组件/FINAL PSI输入仍有三真实失败，旧generated binding owner冲突未按本轮绿关闭；原70项/P0–P10和完整跨模式/LL/CLI验收仍OPEN。

> 最后真实窗口841b519b为361/8失败，SOURCE18/snapshot40/copy21通过；8e9ae11b编译通过、原XML与同SHA证据齐全。正式annotation完整表达式材料化、UNREACHABLE type0 header加载等仍OPEN，[最新接续与下一具体步骤](cjmp-source-unified-encoder-continuation-20261120.md)按此继续，不重新套用旧候选。目标active，未提交/归档/关闭原70或SOURCE整项。

> 最新361/8失败（6c0fcd16），SOURCE18/snapshot40/copy21通过，13新边界已执行；annotation/partial正式消费及新源例仍有实际缺口，第三源码gate仍REJECT。分支合流、分类只读和依赖重复vector新修订正在第七编译。[当前接续/原XML](cjmp-source-unified-encoder-continuation-20261120.md)为最新代码与完整余额入口；原SOURCE绿色和局部ACCEPT不关闭完整目标。

> 最新统一encoder联合9bcefba2实际348/3失败，原SOURCE18已18/18、snapshot40/copy21通过；第二gate仍REJECT Q1–Q3，新修订及13边界测试正在第五编译。[接续与完整原XML](cjmp-source-unified-encoder-continuation-20261120.md)保存每次失败与新源码门，旧266不替代本批；完整SOURCE/70/P0–P10保持OPEN。

> 当前统一 SOURCE/imported encoder 与保存计划已实施，但955eeb4a实际287项9失败、原SOURCE16/18；第一修复gate仍REJECT R3/R4/R6/R9。后续修订正在编译与独立复审，[最新接续与原XML](cjmp-source-unified-encoder-continuation-20261120.md)保留真实窗口及完整余额。下方SDK266/SOURCE18均是旧字节历史，不覆盖本批。原70项/P0–P10及目标未关闭。

> 最新统一值/精确nominal绑定已SDK联合266/266：VarInfo/Pattern/v池同context、binary16、对象共享/循环、字段实例化/入口兼容、CJO初建fixed symbol→SOURCE传播、wire kind及标准异常root全部实际验证；source18再次通过、配置SDK5无skip。9908输入/84SDK同SHA、34真窗口XML104652字节。[新接续](cjmp-source-values-continuation-20261120.md)保留全部失败/gate及下一统一encoder/正式跨模式/LL余额；原70项/P0–P10未关闭。

> 2026-11-20拥有闭包/F首次绑定批次已联合99/99：取消all-table函数创建、补global/member initializer、header-first local/TP/helper/匿名参数、真实body0 F、Return独立F域及SOURCE类型owning屏障；第三gate有限ACCEPT。9907同SHA、10原XML22115字节，全部失败/审查与下一统一值产品见[新接续](cjmp-source-owned-closure-continuation-20261120.md)。完整S5/S6及原70项/P0–P10不按此切片关闭。

> 2026-11-20公开canonical载荷批次已联合47/47：named/body0 header、header-only坏body边界、四字符串形态的native错误恢复、selector非拥有回边及原SOURCE18均通过；9905同SHA、七真窗口原XML。[新接续](cjmp-source-public-payload-continuation-20261120.md)保留前轮失败、固定JString/cjc证据和未覆盖parent/发布/完整S5/S6门。原70项不增整项分数。

> 最新SOURCE18正式consumer已18/18，含原14+4ref；G3生产standalone文件owner子要求7/7并保存同代原XML证据。当前实际生产、所有失败、完整S5/G3余额及按原ID集中交付入口见[decoder接续](cjmp-source-decoder-continuation-20261119.md)、[G3接续](cjmp-g3-ownership-continuation-20261119.md)、[交付板](cjmp-source-delivery-board-20261119.md)。SOURCE18/G3子要求不替代完整H1/H9/S5/S6/G3或原70项，目标保持active。

> 11月19日S5类型loader已实施Type(28)、真实TP reserve→bounds、原constraints独立产品、CURRENT/imported canonical与依赖选择、完成缓存原子发布。a26341c6真实73项70通过/3原有跳过，原SOURCE14/14、新类型图13/13，9894输入同SHA，十一原XML真实窗口；[最新decoder接续](cjmp-source-decoder-continuation-20261119.md)保存失败、有限gate与完整S5/S6余额。未关闭原70项/P0–P10或完整SOURCE链。

> 11月19日当前410451a5真实48/48，原SOURCE14及扩展18再次通过；Alias/ABI、TypeUse与C extras含deferredUnit已通过，catch真实TypeRef尾槽已接入。完整证据、编译终态、Inherited H1–H3与D1/D3/K01/Generic/strictCapture/S5/S6未闭项见[最新类型使用图接续](cjmp-source-type-use-continuation-20261119.md)。旧“首轮验证未终态/2SOURCE通过”均为历史，不作为新字节证据；原70前端/P0–P10未关闭。

> 11月19日最新源码与恢复的a39e14e2真实Alias两失败见[类型使用图接续](cjmp-source-type-use-continuation-20261119.md)。TypeRef来源/Paren/公共原型和类型使用图已推进；当前来源G2/G7仍REJECT、TypeUse首轮验证尚未终态。历史184/29不证明新字节；完整S4/S5/S6与原前端/P0–P10继续OPEN。

> 冻结类型encoder新实施及fc048caa真实184/184、后续d4288e8a真实29/29见[新接续](cjmp-source-frozen-encoder-continuation-20261118.md)。两轮均6849同SHA、原XML真实窗口，原SOURCE14再次通过；F4重复TP语义等值获得有限ACCEPT。旧104内存失败/漂移保留。完整Generic/Alias使用槽/严格capture、S5/S6及原前端余额仍OPEN，不按局部通过关闭S4或目标。

> 更新重启后的最后磁盘验收为5167314c真实176/176，原SOURCE14仍14/14，6845同SHA、17原XML37302字节真实窗口。[ordered type接续](cjmp-source-ordered-types-continuation-20261118.md)说明完整有序输入/身份验证/self type编码和仍REJECT的统一类型encoder、Generic/Alias/RawArray语义产品。下一继续S4 payload消费与固定身份投影，再S5/S6正式内容消费，原70前端/P0–P10不缩减。

> 最新loaded-snapshot身份实施见[接续](cjmp-source-snapshot-continuation-20261118.md)：5a657814实际173/173，原SOURCE14仍14/14；6843同SHA、17原XML36710字节在真实窗口，身份域获得限定源码ACCEPT。[完整证据](cjmp-source-helper-20261117/source-snapshot-joint-173-results.json)。冻结类型/统一encoder退休legacy、decoder/正式正文消费及原前端/P0–P10仍OPEN，不把本轮通过计作整个P8完成。

> 2ab24d31进一步修复native参数/Generic上界的present-empty格式，实际43/43（writer25、SOURCE18）通过，原SOURCE14在新字节下再次14/14；[真实终态](cjmp-source-helper-20261117/source-type-empty-vectors-results.json)。这是f90e054a联合101之后的新修订/新窗口，未把两轮拼成一次。完整S4/S5/S6与原前端/P0–P10仍OPEN。

> 2026-11-18最新完整窗口f90e054a联合101/101，原SOURCE14实际14/14、新四官方引用4/4，6841同SHA、完整原XML全部在窗口；[最终证据](cjmp-source-helper-20261117/source-pattern-reference-joint-101-final-results.json)。[codec接续](cjmp-source-codec-continuation-20261118.md)保留真实实现与仍开放的S3/S4、统一decoder/正式消费、原前端余额。14/14只是必要条件，不据此关闭P8/E6/G1或目标。

> 最新生产/证据见[SOURCE codec接续](cjmp-source-codec-continuation-20261118.md)：正式writer与三池已接入，原SOURCE14已12/14，新111条官方引用四例4/4，联合101实际99/101。局部VarWithPattern声明产品已接入，最后空identifier规则刚修，正在两原例复验。S3/S4完整、decoder/正式消费及原前端余额仍OPEN；以下旧未接入和4/14描述是历史。

> 新canonical SOURCE候选与完整真实终态见[canonical接续](cjmp-source-canonical-continuation-20261117.md)：最新联合97为87通过/10原SOURCE失败，canonical8/8、copy19/19、metadata36/36、helper18/18、原负例2/2及SOURCE4/14，6834同SHA、12真窗口XML。随后SOURCE生成origin修订已通过tree/providers/resolve编译，尚未接入S0/encoder；S3完整、统一codec和正式消费仍OPEN，未以局部检查关闭原项。

> 最新默认参数/lambda定向终态已从磁盘核验：queue `d6c71a37` 在2026-11-17T10:36:07.347Z至10:38:50.700Z为DONE/退出0，复制19、metadata36、生命周期18、原负例2共75/75，无失败/错误/跳过。六原XML共15,334字节全部在真实窗口，6826输入SHA `BE1412F21B6D7368542D2A6DF00587E82F5A7F5B44DB0F33D8E376641B84CB81` 与事前冻结一致；[完整逐case/压缩原XML证据](cjmp-source-helper-20261117/front-default-final-75-results.json)。旧进程54359已不可读取，未伪造其终端。该轮不包含SOURCE14，不关闭原条目的完整验收；以下新四例仍失败描述是旧时点。

> 最新用户目标限定为原CJMP70项/P0–P10方案的前端部分，排除全部后端，不泛化全编译器前端。先读 [前端子集账](cjmp-frontend-subset-audit-20261117.md)、原计划和滚动审计。原前端CJO/SOURCE要求逐项保留；R5按实际consumer/必要依赖，不自动扩全框架。下方旧SOURCE优先与91.22保留历史，不能作为最新任务排序/完成度。当前default/lambda修复继续，14生命周期旧通过、新4late/OBL/PCLA仍失败。

> 最新 S1/helper生命周期与 R5实际候选见 [生命周期接续](cjmp-source-helper-lifecycle-20261117.md)：原SOURCE已4/14；三根因修复后两parser十四生命周期14/14，原负例2/2，原十个完整正文失败保留。R5完整审查仍REJECT，canonical/codec/正式消费继续OPEN。以下旧时点记录不覆盖新证据，原70项/P0–P10不减范围、不增整项分值。

> 后续实施已修复生成器并通过R1–R4限定源码门；最终联合69项为复制19/19、S0 36/36、原SOURCE2/14，57通过/12失败。6815输入前后SHA一致，全部七XML属真实窗口。最新实际修改、证据、边界和生产接续入口见 [复制层接续](cjmp-source-copy-repair-20261117.md)。以下内容保留为原交接时点证据，不用其“生成器仍失败”描述覆盖后续成功；完整S2、R5/R6、S1–S7仍未关闭。

用户要求先记录当前工作，再在新会话继续实施。本记录依据当前工作树、已有验证终态、独立审查和实际生成器输出写入；本轮没有修复生产代码或重跑行为测试。新会话应核对磁盘与固定版本源码，记录中的历史通过不能代替最新候选的验收。

## 工作树与用户约束

- 唯一实现树：`C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`。
- 分支：`codex/cjmp-framework-implementation`；本次读取 HEAD：`b4dd742d589e4b5ee6592d454634c44f634df08a`。
- `D:/code/intellij/cangjie` 主仓库和其中 `external/` 参考树只读。复用指定工作树，不另建空工作树，不把默认 cwd 当实现树。
- 01:50:10（Asia/Shanghai）的 `git status --porcelain=v1 --untracked-files=all` 为 3,734 个路径：` M` 1,462、` D` 37、`??` 2,231、`MM` 4。包括历史与其它已有工作，不代表全部是本轮修改；有已暂存和未暂存并存的路径。不要 reset、clean、stash、回退、批量覆盖或擅自提交。
- 用户已经停止其它会话。不要再给“继续 cjmp 实现”或“总结 CJMP 实现进度”等会话发送消息，不等待它们释放窗口或批准；只专注当前工作。保留其已落盘修改。
- PowerShell 使用 `pwsh`（PowerShell 7），`Get-Content` 明确 `-Encoding UTF8`；文件只通过 `apply_patch` 编写。
- 以整个项目和完整生命周期实现；禁止最小实现、简化、兜底、退化、fixture 补丁、删除正确正文、伪造 `body=0`、跳过正确失败或用空 CFG 冒充分析产品。接口和框架关键代码保留中文注释。
- 原 70 项、P0–P10 全部保留。当前优先完成完整 SOURCE→CJO→正式消费端（P8/S1–S7，关联 E6/G1），不能持续补基础合同而不交付生产链路。
- H6 用户排除的后端余额保留分母、不实施、不计完成；v10 逐 key 最终验收继续待办，暂缺不阻断其它授权实现。

## 先读取的方案与证据

下列路径相对于唯一实现树；无需为了接续重新阅读旧会话。

1. [原70项计划](cjmp-framework-review-and-fix-plan-20260928.md)。
2. [滚动实现审计](cjmp-progress-audit-20261008.md)，顶部最新记录优先于下面历史状态。
3. [完整SOURCE交付与关闭清单](cjmp-source-chain-delivery-20261116.md)：S0–S7 各层输入、输出、生产接入及完整关闭条件。
4. `build/source-expression-codec-audit-v113/source-copy-production-gate-20261117.md`：最新 S2 独立审查，结论 **REJECT 完整 S2**。
5. `build/source-expression-codec-audit-v113/source-copy-analysis-limit-20261117.md`：复制完成与分析就绪、CFG/phase 边界。
6. `build/source-expression-codec-audit-v113/source-graph-native-contract-20261116.md`、`source-graph-kotlin-map-20261116.md`、`source-canonical-semantic-flow-20261116.md`、`source-codec-graph-context-map-20261116.md`。
7. 同目录的 `default-helper-chain-v113.md`、`default-helper-preparation-authority-20261115.md`、`audit.md`，以及原 SOURCE fixture 的 `FIXTURE.md` 和官方产物。

前端实施继续遵循 `kotlin-cangjie-frontend-parity` 技能：Kotlin 的框架职责和仓颉的真实语义分别考证。技能文件为 `D:/code/intellij/cangjie/.agents/skills/kotlin-cangjie-frontend-parity/SKILL.md`。固定 Kotlin 为 `3c7a5041f238102285764d370665f56f587f9dc4`，参考树 `D:/code/intellij/cangjie/external/kotlin`；固定官方仓颉 v113 为 `14276740ffec1262b81b6b5236b1d840af270b37`，参考树 `D:/code/intellij/cangjie/external/cangjie_compiler`。官方 checkout 不等于固定对象，读取固定提交，不能冒称当前 checkout 就是 v113。

本轮路径、长度、SHA-256、状态统计、生成器队列终态及历史结果摘要保存在 [状态快照](cjmp-handoff-20261117/state.json)。文件采样只是列出的 13 文件在对应时间的观察，不是全工作树前后冻结或无漂移证明。

## 已交付并实际验证的产品

| 产品 | 已核验范围 | 实际验证及证据 |
| --- | --- | --- |
| 共享 scope/storage 修订 | raw/declared/substitution/static/upper-bound/alias 产品进入 owned storage；精确退役、Epoch 集合、真实来源和 canonical subtype 依赖；alias metadata、extend 来源/peer 与提前准备不适用 owner 修订 | 91906 / queue `6a374215`：54/54，tree9/providers18/resolve22/LL5；4,104选定输入无漂移，7原XML12,895字节。`psi/build/cjmp-verification/20261116-cjmp-heavy-scope-cache/resume-scope-selection-{inputs,terminal,verification}.json` |
| S0 SOURCE 同代冻结协议 | 当前 CFIR typed payload、Block d/e 槽、有序 resolved binding、applied function-value 角色、span/literal、控制目标、patterns/annotation/receivers；opaque identity memo+BFS 常量 records 保留共享/cycle，防御复制嵌套 annotation entries 与 match missing texts；Library 未绑定状态与 SOURCE 严格准入分别表达 | 32522 / queue `4c1ab0bd`：providers36/36（snapshot30+payload6），原SOURCE2/14；联合50项38通过/12失败，0 errors/skipped；4,107输入无漂移，6原XML59,812字节。`psi/build/cjmp-verification/20261116-cjmp-source-graph-codec/binding-closure-{inputs,terminal}.json` |

S0 核心文件位于 providers 的 `resolve/providers/`：`CfirExportSourcePayload.kt`、`CfirExportSourceElement.kt`、`CfirExportConstantGraph.kt`、`CfirExportAnalysisInputSnapshot.kt`，对应 `CfirExportSourcePayloadTest.kt`。共享 tree 的 ThisReceiver/SmartCast 已补来源拥有边。S0 是已有限定验收的输入产品，完整 native canonical 图、helper、codec 和正式消费没有因此完成。

原 SOURCE 14 项仍保持正确源码、SHA、表数量与严格结构期望。两 parser 各四个 SourceExpression 正文及一个 default facts，共10项；两 parser 各两个 StoredMember 方法，共4项。当前两 facts 通过；八正文失败于 walk/calculate/evaluate/recover 的 Block 不可表示，两个 DEFAULT value 正文同类失败，两个 helper 独立声明期望5/实际4。十二失败没有消除。

原70项仍为历史57整项、12部分、C3零，`447/7÷70＝91.22%` 是实现估算，全面验收未完成；本轮交接不增加整项分数。其它原余额仍保留，不能把 SOURCE14 绿或复制器单测绿等同 P8、E6/G1 或总目标关闭。

## 2026-11-17 S2 owned-copy 候选状态快照（历史，不覆盖当前子项）

候选来源：`build/source-expression-codec-audit-v113/source-copy-implementation.patch.txt`，172,072字节。已核对旧文件内容及九路径，仅在 tree 范围应用。不要重新盲目应用整份候选；当前工作区就是继续修订的起点。

九个实际修改/新增文件：

- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/copy/CfirOwnedGraphCopy.kt`
- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/copy/CfirDeepCopySymbolRemapper.kt`
- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/copy/CfirOwnedGraphCopyVisitor.kt`
- `cfir/cfir-tree/gen/org/cangnova/cangjie/cfir/copy/CfirDeepCopyOwnedGraphVisitor.kt`
- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/declarations/CfirDeclarationAttributes.kt`
- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/expressions/CfirAbstractArgumentList.kt`
- `cfir/cfir-tree/tree-generator/src/org/cangnova/cangjie/cfir/tree/generator/Main.kt`
- `cfir/cfir-tree/tree-generator/src/org/cangnova/cangjie/cfir/tree/generator/printer/OwnedGraphCopyPrinter.kt`
- `cfir/cfir-tree/test/org/cangnova/cangjie/cfir/copy/CfirOwnedGraphCopyTest.kt`

现有 API 是 `deepCopyOwnedGraphs(roots, typeRemapper, attributeRemapper, symbolRebindings, targetRebindings)`，以及单 root 入口、`CfirOwnedGraphCopyResult.getCopied/getCopiedSymbol`。类型 remapper 和属性 remapper 是显式必填协议。候选先收齐 owned 域/fresh symbols，再分配壳、填字段、绑定 targets/metadata；helper metadata 是拥有边，域内借用引用重定位，域外身份保留，CFG 不共享。

独立审查限定认可 generated concrete 覆盖：112个生成 concrete 中出现109个，108个 override；两个 lazy 实现明确拒绝，ArgumentList 手写。这不证明手写 concrete、全部字段、分析就绪或生产接线完整。六个新增测试是手工造树测试，尚未执行成功，不能记作通过。

### 六项已考证拒绝与修复合同

| 项 | 当前缺口 | 必须实现的合同 |
| --- | --- | --- |
| R1 | RAW ThisReceiver/InaccessibleReceiver、SmartCast、ConstantValueExpression 没有实际复制分支；collector 收到后 allocate 失败 | 每个现有手写 concrete 分配和回填完整字段；常量值图保留共享/cycle并显式重映射类型、字段/constructor符号；不删this、剥smartcast或降stub |
| R2 | 属性按运行时 CfirElement 一律吞入 owned；correspondingField/ValueParameter 双向关联会意外扩大复制域，调用者无法纠正 | 按注册 key/owner 声明所有权。helper/Evaluated.result 明确 owned，参数/字段关联只是借用；域内重绑、域外保留；未知 key 由显式协议分类 |
| R3 | Candidate 派生引用被复制成 generated base，丢 Candidate、诊断和真实回边，改变 concrete kind | 明确 RAW/完整解析与中间候选态边界。完成入口证明候选已正规完成，或收集时拒绝不支持态；若支持则 resolve owner 提供完整产品协议，不能降基类 |
| R4 | 任意 symbol/target map 加 unchecked generic cast 没有槽位种类/绑定不变量；nullable this boundSymbol 生成调用不合法；empty singleton 被规范化但承诺返回窄 concrete | typed symbol种类/fresh/unbound/唯一owner校验；target种类、目的owner、deferred bind及交付前内部回边校验；nullable槽正确生成；singleton或typed查询的身份/kind承诺明确，Simple Cone subtype约束明确 |
| R5 | 保留 BODY phase 与正文类型、清空 CFG；正式 BODY 路径按 coneType 判已解析并跳过，不会重建图 | 结果携带真实分析就绪/待重建owners，正式入口检查；RAW helper 正常 enter/visit/exit 构建CFG；已解析copy由resolve层正式完整重建控制流/嵌套函数/loop/capture/dataflow产品后发布。不可回退phase、删类型、空图或只再请求BODY |
| R6 | 没有生产消费调用复制 API；目前只有六个手工 tree 用例 | S1 绑定前准备owner把 assignment、函数自有泛型/bounds、参数typeRefs和前序参数重绑放进一次 grouped域，helper走正常provider/TYPES/STATUS/BODY与正式SOURCE入口 |

完整具体坐标和修复后的不可缩减验收门见独立审查，审查只读生产并没有跑 Gradle/cjc。copy worker 为 `01a1e54b-1e63-7123-a1c7-ab4e91435012`；reviewer `01a1e56f-f0a7-76b2-a8db-7787235bd4a2` 已完成 REJECT 报告，只新增该报告。新会话以磁盘产物接续，不依赖旧子代理句柄仍可用，也不必给已停止会话发消息。

## 最后一次生成器的真实失败

- queue：`0de51aab`，2026-11-17 01:42:42.742 至 01:49:58.714（Asia/Shanghai），已 `DONE`，退出码1。
- 01:53:13再次读取终态，queue PID 22828 已不存在；不能再按摘要中的“状态未知/正在运行”处理。本结论只针对这次队列任务，不表示机器上无其它 Gradle。
- 实际失败任务：`:cfir:cfir-tree:tree-generator:compileKotlin`；`generateTree` 没有完成。
- `OwnedGraphCopyPrinter.kt` 的 71、72、84、87、88、98、99、121、124 行报告 `Unresolved reference 'typeName'`，110行报告 `typeRef` 是 open/custom getter，不能 smart cast 为 `Importable`。这是实际编译日志，不是猜测。
- 完整终端文本已归档为 [generator-terminal.txt](cjmp-handoff-20261117/generator-terminal.txt)；命令执行标识 `exec-ba5d7422-8fd2-4f33-826f-9734a3964c24`。状态快照包含全部编译错误。
- 实际 shell 命令前缀包含 `undefined&`，产生了 BackgroundJob；queue wrapper 实际使用 Corretto21.0.9，日志也报告 GRADLE_RO_DEP_CACHE 环境变化。这轮不能冒称使用了历史正确环境。新会话显式设置环境，不复用缺失的会话变量或缓存命令前缀。
- 生成器失败后九文件的采样 SHA 与当前候选一致；不能把预先落盘的 generated visitor 当作正式生成器已成功产物。先修 printer 的真实生成 API/类型，再正式生成、编译和验收；不要只手改 generated 文件隐藏问题。

## 下一实施顺序与真实接入

依赖链：S2完整owned-copy → S1绑定前helper → 正常TYPES/STATUS/BODY → S3 native canonical语义图 → 复用S0冻结 → S4统一encoder → S5 decoder/materialization → S6正式生产消费 → S7原阶段/条目/全量验收。S1–S7均 OPEN。

1. 先修生成器编译和 R1–R6 实际缺口，按完整生成树/字段所有权证明复制域、typed重绑、控制目标和分析就绪；用真实原SOURCE/default/helper生产入口验证，不能以六个手工测试替代整层交付。
2. S1 helper 在 binding/provider 注册前生产。创建 fresh helper、全部前序参数、helper自有泛型、独立assignment和显式Return；grouped roots覆盖 assignment、自有typeParameters/bounds、前序参数typeRefs和当前参数typeRef。外部映射原owner→helper、原前序参数→fresh helper params；helper参数没有default、非named/member，不能递归带入以前helper。
3. `defaultValueMetadata` 的 hasInitial/function 与 `cjmpDefaultParameterState` 发布最终关系；provider 当前显式 `recordDeclaration`，不是深visitor，必须真实登记helper文件/outer，不能只加metadata边假装完成生命周期。TYPES header只处理参数/返回/注解；helper正文需正常独立词法域，不能借原函数作用域放过future/self非法引用。
4. S3按固定native顺序生产完整canonical图。SOURCE30另有FuncArg、MatchCase、MatchCaseOther；FuncArg是InvalidExpr+FuncArgInfo。Block mixed d/e，isExpr长度为operands+1，末位unsafe。loop先reserve，Jump.mapExpr仅回指已有loop；Return.ty是Nothing、result独立type，tail包装和追加Unit有精确顺序。++/compound保留原生AssignInfo(AddAssign,true)。range forin有真实iter/stop声明与更新/控制图；is/as有真实typed Match/pattern/Some/None及runtime flags，不能只猜Bool/Option类型。
5. S4编码完成产品，同一上下文独立d/e/t池、身份memo、reserve→递归→fill、明确完成状态；source/imported snapshot同一产品域，不能从InvalidExpr推断完成，不读live/重新解析/造helper。path-only loaded snapshot memo和冲突去重仍是缺口，不得混代。
6. S5先symbol/node壳，再填owner/body/type和非拥有回边；S6走真实两parser、写新CJO、ordinary/common/depends-on加载和正式frontend/CLI/LL消费。writer当前 `expressionOrNull` 仍仅有限四类，Block正文仍拒绝，尚未改成完整codec。
7. 每个实质产品或生产接入完成后，运行对应模块回归和原SOURCE14，核验正文非零、真实decl closure、table/edge/FullId/Position/shared identity；以 classname+testcase-key 记录结果和失败原因。原14通过只满足必要条件，继续按P8/E6/G1及原70项完整验收。

## 已停止会话 E9 的遗留边界

保留已落盘的 `CfirSupertypesResolution.kt` extend collector 使用同一 computation supplier 的修改，不回退。E9原基线41368 / queue8bc615ee：34项30通过/4失败，4,107输入无漂移；证据为 `build/cjmp-e9-20261116/baseline-{inputs,terminal}.json`。四失败是两parser的PrivateTypeSyntax/NonInterfaceAlias在SUPER_TYPES重入合同失败；这不是修改后复验通过。

本次已搜索tree/raw/resolve/serialization源码：未找到 `rawCallableSignature` 或 `rawExtendSignature` 的生产实现，`mangledBeforeSema` 命中已有CJO字段/reader-writer路径；不能把曾讨论的 declaration-facts→raw→serializer/deserializer 全链当作已经应用。E9原始签名余额继续 OPEN，当前先交付P8 SOURCE链。S2普通复制应保留实际既有原始事实；S1新helper必须有独立raw身份，不能沿用原函数mangling。不要再与停止的会话协商。

## 构建环境与验收操作

所有 Gradle 从指定工作树根通过 `gradlew-queue.bat` 调用。已实际验证的历史环境为：

```powershell
$env:JAVA_HOME = 'C:/Users/lin17/.jdks/corretto-21.0.10'
$env:GRADLE_RO_DEP_CACHE = 'C:/Users/lin17/.gradle/caches'
$env:GRADLE_OPTS = '-Dorg.gradle.jvmargs="-Xmx1536m -Xms64m -XX:MaxMetaspaceSize=768m -XX:ReservedCodeCacheSize=192m -XX:ActiveProcessorCount=2 -XX:CICompilerCount=2 -Dfile.encoding=UTF-8"'
$env:JAVA_TOOL_OPTIONS = '-Xms64m -XX:ActiveProcessorCount=2 -XX:CICompilerCount=2 -XX:ReservedCodeCacheSize=192m'
& .\gradlew-queue.bat --gradle-user-home .gradle/cjmp-export-home :cfir:cfir-tree:generateTree --no-build-cache --console=plain --max-workers=1
```

这是历史环境和下一次调用参考，不表示本轮重新运行成功。Gradle launcher用JDK21，项目toolchain仍17。对所选task使用独立 `--rerun`，不要全仓 `--rerun-tasks`。先核对当前队列，不杀其它任务。

原14测试过滤器（`:cfir:analysis-tests:test`）：

```text
org.cangnova.cangjie.cfir.analysis.tests.CfirSourceExpressionExport*Test
org.cangnova.cangjie.cfir.analysis.tests.CfirCjmpStoredMemberInstantiationCjo*Test.publicInterfaceDefaultBodyPromotesReferencedPrivateFunction
org.cangnova.cangjie.cfir.analysis.tests.CfirCjmpStoredMemberInstantiationCjo*Test.referencedPrivateDefaultHelperIsCollectedOutsideClassBody
```

冻结输入要在生成器成功和实际代码修订完成后取样，再执行行为测试并做终态核验。保存真实窗口、原XML与逐case ledger；不能用旧XML、UP-TO-DATE报告或不同轮次重复计数冒称本轮验收。交接中的54/54、36/36、2/14和30/34都是各自历史运行。新的 coalescing/PCLA 子项在 SHA `c6655f65` 为 7/7；完整 S2 仍缺 parser-driven lambda e2e、完整 owned graph/重绑定、analysis readiness 和 SOURCE 正式消费证据。

## 本次交接完成状态

本次接续已提交 coalescing result publication/PCLA probe 的生产改动与夹具修正，并在测试 SHA `c6655f656d9e60702b1b48e29cedd5c41ba24120` 实际通过 7/7；原始失败尝试和最终 XML 已归档。该结果只关闭此窄测试切片，不关闭完整 S2、SOURCE S1–S7、P8 或原 70 项任何完整目标。17 项明确未完成、53 项待当前 item-key 复验；当前没有原 70 项可按完整证据标记关闭。PR #20 继续 Draft，不合并；LSP 暂停，后端跳过。后续按剩余 owned graph/readiness/正式 consumer 与 parser lambda 缺口继续实施。



## 2026-12-02 历史指针快照：SOURCE S2 与 CI 状态（后续由 S3 接续）

PR #20 仍是唯一后续 Draft；最新 `origin/main` 是 `51d08b6d30c4471b50daac1a56aac79049bad6b9`。LSP 暂停、后端实施跳过。当前受测 head 为 `468ff3cc899ca7dc30d33566a2601771a6247de8`，PR #20 Open/Draft。S2 的 coalescing/PCLA 子项在 `bb4e553f3dac00056e4dd4b80e10ef0ed91c6015` 为 7/7；随后在 `468ff3cc` 增加 `CfirPatternBindingVariable.ownedInitializer` 物理拥有边与 whole-value 派生 view 用例，最终 SHA 定向测试 1/1。完整命令、JUnit XML、日志、环境及 hash 在[验证目录](../validation/cjmp-resume-20261202/s2-owned-initializer-468ff3cc/README.md)。Cangjie semantics 与 test semantics 两位子代理只读复核 ACCEPT；此项没有证明生产 copier 有缺陷。原 70 项计数不变：0/70 完整关闭、17 明确未完成、53 待复验。

## 当时的 S2 代码指针（历史快照）

下一具体 S2 证据项是 `CfirTuplePattern.elements` 的递归 owned edge 和多 binding 引用重绑定。现有 copy tests 覆盖直接 ForIn binding 和单 binding whole-value pattern，但没有 tuple pattern fixture。计划先添加 owner-root tuple pattern（两个 binding，两个 resolved access），断言 copied elements/bindings fresh、`patternTreeOwner` 指向 copied owner、两个引用使用各自的新 symbol，并验证原图未变。只读审查未发现当前 copier 有明确缺陷；这项首先是 owned graph 覆盖缺口。之后再处理 analysis rebuild/readiness、SOURCE 正式 consumer 与 parser-driven lambda PSI/LightTree；S2 继续 OPEN。

## 当前 GitHub CI

- 前一 head `ff9b5c6841b8cd60474f70821b33d767ff80e98d` 的 KtLint 失败来自新增测试 4 个 multiline-expression-wrapping 诊断；已修，当前 run [46915566172](https://github.com/lin-qingying/cangjie/actions/runs/46915566172) 对 SHA `468ff3cc` 通过。
- 前一 head CodeQL manual `assemble` 在 `repo/gradle-settings-conventions/settings.gradle.kts:9` 未能解析 Foojay resolver plugin。仓库其它 Gradle jobs 使用 `gradle/actions/setup-gradle@v4`；CodeQL workflow 已在 JDK setup 后、CodeQL init 前加此 step。gatekeeper 子代理 ACCEPT，认为它先准备 wrapper/dependency cache，再由 CodeQL tracer 包围后续 production assemble；缓存是否解决此次解析失败仍待验证。新 run [46915566568](https://github.com/lin-qingying/cangjie/actions/runs/46915566568) 查询时仍在运行。
- 同一前一 head 的 checkout post-cleanup 报 `No url found for submodule path '.scratch/sites/cangjie-compiler-site' in .gitmodules`。该空 gitlink 指向父仓库不可读的 commit。`468ff3cc` 只从 index 删除这一无效 gitlink；旁边 site tar archive 与其它 scratch artifacts 保留。Kotlin gatekeeper 子代理对该最小修复 ACCEPT。
- 当前 commit-message run [46915566231](https://github.com/lin-qingying/cangjie/actions/runs/46915566231) 通过；main tests [46915566450](https://github.com/lin-qingying/cangjie/actions/runs/46915566450) 与 Qodana [46915566458](https://github.com/lin-qingying/cangjie/actions/runs/46915566458) 查询时仍运行中。这里只继续跟踪 CI 配置门，不从未结束的测试 job 推断源码或测试结果。

Draft 继续保持；不合并，不新建 PR。所有目标无完整证据时仍保持 OPEN，原 70 项统计不变。

## 2026-12-02 当前指针：SOURCE S3 `is/as Nothing` 运行期分类

PR #20 是唯一后续 PR，分支 `codex/cjmp-post-pr17-followup-20261202`，base `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`，保持 Open/Draft。当前已推送代码 head 为 `fce648c5260bcd4b05cf530a126577fa089ba7b5`。提交 `b0110b6e` 首次测试因 resolve 源码编译时错误 import package 失败（JUnit 未启动）；`a6e012b4` 修正后 PSI/LightTree canonical graph 2/2 通过；最终 SHA 的格式及 generated runner 更新随后重跑了完整选定用例。

### 最终 SHA `fce648c5` 的实现与证据

- `CfirTypePatternMatching.needsRuntimeTypeCheckAgainst` 在展开 target 后对 `Nothing` 返回 false；SOURCE `Context.typePattern` 复用 `resolveTypePatternMatchingKind`，把 `ALWAYS`、`RUNTIME`、`NEVER` 映射到原生 pattern flags。
- 新 fixture `nothingTypeOperations.cj` 由 PSI 与 LightTree canonical graph 同时验证 `is Nothing`、`as Nothing`、`Bool` 两分支、`Option<Nothing>`、生成 binding 与真实 std.core `Some/None` 引用。
- 受测 SHA `fce648c5260bcd4b05cf530a126577fa089ba7b5`：两个 canonical graph 测试 2/2 通过；generated diagnostics2 的 PSI、LightTree runner 再通过 2/2。without-alias-expansion runner 中 1 项因为 fixture 不含 type alias，按 `OnlyTestsWithTypeAliasesMetaConfigurator` 跳过。总计 4 passed、1 skipped、0 failed/errors；Gradle 退出码 0，`BUILD SUCCESSFUL in 6m 3s`。完整命令、日志、任务图、5 份 JUnit XML 与 SHA-256 见[最终证据目录](../validation/cjmp-resume-20261202/s3-nothing-runtime-fce648c5/README.md)。
- 环境：Linux x86_64，Eclipse Temurin full JDK `21.0.13+9-LTS` / `javac 21.0.13`，Gradle `9.4.0`。这是 JDK 21 运行，不是仓库 JDK 17 运行。`cjc` 不在 PATH；本轮没有调用官方 Cangjie SDK。测试 harness 的 language version 1.1.3 不能替代 SDK 编译证据。实际选择/执行任务中没有 `:chir:*` 或 `:compiler:jvm-codegen:*`。
- GitHub KtLint 在前一代码 SHA `a6e012b4` 的 run `46942037001` 报 changed-line formatting（代码格式问题，不是 CI 基础设施问题）；已修复。固定 KtLint `1.8.0` 在最终 SHA 检查 33 个 PR changed Kotlin 文件无改动行违规，GitHub run `46948564929` 也通过。commit-check `46948565023`、Conventional Commits `46948564789`、`prepare_flatc` 均通过。2026-12-02 19:16:46 UTC 的 API 快照中 frontend-analysis/support/syntax、CodeQL、Qodana 仍运行；没有把 pending 当作通过，也没有查看后端或 middleware 测试日志。完整状态、原始响应与本地 lint 记录见最终证据目录 `ci/`。
- 语义依据来自 `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 的 `TypeCheckUtil.cpp::IsNeedRuntimeCheck`；这是当前官方源码 checkout，不是冻结的 v1.1.3 revision。原四个 v1.1.3 SDK golden fixture 的证据范围不变。两个语义子代理和测试子代理 ACCEPT；`..=` 闭区间单位步进 direct 分支经只读核对为原生特例，本轮未改动。
- 首轮 import 失败和 system runtime 缺少 `javac` 的 dry-run 失败都保留原始日志及退出码；不把编译前失败算测试失败，也不与通过结果合并计数。

### 剩余工作

S3 仍 OPEN：只完成 `is/as Nothing` 一个子项，30 节点 native canonical 图、Return/Nothing 全矩阵、compound/ForIn、patterns、array/pointer/spawn/effect、SOURCE14 与正式 consumer 未完整验收。原 70 项统计不变：0/70 按完整当前 item-key 门关闭、17 项明确未完成、53 项待当前 SHA/item-key 复验；S1–S7、P0–P10 和总体目标 OPEN。LSP 按用户最新指令暂停，后端实施跳过。后续先继续 S3 中有官方依据的 canonical 图缺口，再接 SOURCE 正式 consumer 与 S2 readiness/owned graph 余额。

## 2026-12-02 后续指针：SOURCE S3 inclusive `..=` ForIn

PR #20 仍为唯一后续 PR，分支 `codex/cjmp-post-pr17-followup-20261202`，base `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`，保持 Open/Draft；代码测试提交 `87b76f14f59aaa34aab63a4a40a62cffb52f98e6` 已推送。

- `inclusiveForIn.cj` 将 CANGJIE_CODEGEN_CJNATIVE_BACKEND 的 closed integer unit-step `..=` direct 分支固定为 SOURCE 回归。PSI/LightTree canonical 两项与 generated diagnostics2 PSI/LightTree 两项通过；alias-only runner 因 fixture 无 alias 跳过。实际 JUnit 为 4 passed、1 skipped、0 failed/errors；Gradle 子进程退出 0，`BUILD SUCCESSFUL in 1m 38s`。
- 证据在 [`s3-inclusive-forin-87b76f14`](../validation/cjmp-resume-20261202/s3-inclusive-forin-87b76f14/README.md)：含受测 SHA、Linux x86_64、Temurin full JDK `21.0.13+9-LTS`/`javac 21.0.13`、Gradle `9.4.0`、无 SDK、确切命令、完整日志、五份 JUnit XML、checksums，以及外层终端返回 1 而 Gradle 子进程记录 0 的未解释状态。测试任务显式排除 generator、CHIR 与 JVM-codegen compile/resources/classes；保存日志中没有这些 task action。S3 和 70 项状态没有因此关闭。
- 这轮发现并正在复审下一处 S3 候选：open array slice 的 Range 节点以 `CfirErrorExpression` 暂存缺失端点，而 official `CreateRangeExprArgs` 要求 typed default 与 presence flags。实现和 fixture 仍为未提交工作；尚未计作已完成或已验证。复审完成后，按 PSI/LightTree 正常前端路径实测，再把结果与受测 SHA 写入进度表。

## 2026-12-02 当前指针：SOURCE S3 signed descending `ForIn`

PR #20 是唯一后续 PR，分支 `codex/cjmp-post-pr17-followup-20261202`，base `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`，保持 Open/Draft。代码提交 `29221c8c3e67c5c136c3b6f28d5aacf101bc3dc1` 已推送。总计划仍从原 main 基线继续；LSP 当前暂停、后端实施跳过。

- **具体问题**：`CfirSourceForInCanonicalizer.integerConstant` 原先只读取运行时值已是 `BigInteger` / `Long` / `Int` 的 literal；未加括号的源码 `-1` 在 PSI 与 LightTree raw builder 中是 signed integer 文本，导致 `for (index in 3..0 : -1)` 未走 native 的单位负步长 RANGE 结构。实现现复用 `CfirIntConstantEvalUtils.parseSignedIntExpression`。
- **回归证明**：新增独立 fixture `descendingRangeForIn.cj`（SHA-256 `059f62b0391bb48febfba6f19b969ebaf9548a6ba92aeacc59574a00fcf0668d`），不改变被冻结 `controlFlow.cj`。PSI/LightTree canonical assertions 覆盖 RANGE、原 body、Int64 iter/stop 初始化、`+= -1` 与 `index > stop`。native 参考 checkout `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 的 `ForInExpr.cpp::IsStepOne` 接受 ±1，`ReArrangeForInRangeExpr` 对负步长选择降序比较；该 checkout 不是 frozen v1.1.3 revision。Cangjie semantics、test semantics、Kotlin parity gatekeeper 三方均 ACCEPT。
- **定向结果**：受测 SHA `29221c8c3e67c5c136c3b6f28d5aacf101bc3dc1` 的 `CfirSourceCanonicalGraphTest.descendingRangeForIn` 和 `CfirSourceCanonicalGraphLightTreeTest.descendingRangeForIn` 为 2/2 passed、0 failures/errors/skips，Gradle exit 0，`BUILD SUCCESSFUL in 1m 26s`。日志没有执行 CHIR/JVM-codegen task；测试明确排除这些任务及 diagnostics2 test generator。
- **工具链/证据**：Linux x86_64、Temurin full JDK `21.0.13+9-LTS`、`javac 21.0.13`、Gradle `9.4.0`；`cjc` 未配置，未运行 SDK compile，本轮不代表 JDK 17。命令、完整 Gradle 日志、两份 JUnit XML、fixture hash、任务扫描、KtLint 1.8.0 结果及 SHA 清单见 [验证目录](../validation/cjmp-resume-20261202/s3-descending-range-step-29221c8c3/README.md)；测试 runner 生成日志见 [预提交记录](../validation/cjmp-resume-20261202/s3-descending-range-step-precommit/generate-test-runners.log)。
- **剩余边界**：该结果只覆盖 signed descending unit-step `ForIn`。S3 仍 OPEN，尚缺 30 节点 native canonical 图、完整 Return/Nothing 与 compound/ForIn/pattern/array/pointer/spawn/effect 矩阵、SOURCE14、CJO 与正式 consumer；S1–S7、P0–P10 和原 70 项也没有因此关闭。原计数仍是 0/70 按完整当前 item-key 门关闭、17 项明确未完成、53 项待当前 SHA/item-key 复验。2026-12-02 21:26 UTC 的 CI API 快照中，ktlint run `46973173839`、commit-message-check job `143793639362` 与 `prepare_flatc` job `143793639974` 成功；Qodana `46973173828`、CodeQL `46973173981`、main-tests `46973174823` 仍运行。未读取后端测试日志。

## 2026-12-02 记录：SOURCE S3 `Perform` canonical call

PR #20 仍是唯一后续 PR，分支 `codex/cjmp-post-pr17-followup-20261202`，基于 `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`；代码 head `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 已推送，PR 状态仍 Open/Draft、未合并。没有新建 PR。

- **当前编码项**：SOURCE S3 canonical effect `Perform`。`CfirSourceGraphProducer` 将 `CfirPerformExpression` 表达为从真实 `HandlerFrame` class declaration 和 member scope 取得的 `perf` generic member call，保留 command argument、Command/Result 类型实参、签名和真实声明目标。官方对照为 `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 的 `EffectHandlers.cpp`（约 1005 行）、`ExprWriter.cpp`（46–53、179–198 行）与 `ConstantsUtils.h`（54、97 行）；该 checkout 不是 frozen v1.1.3。
- **定向证据**：受测 SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 的 PSI 与 LightTree 两项各 1/1 passed，合计 2 passed、0 failures/errors/skips，Gradle exit 0、`BUILD SUCCESSFUL in 1m 45s`，4 tasks executed、144 up-to-date。生成 runner 已指向短名夹具 `perf.cj`。changed-line KtLint 1.8.0 对 37 个改动 Kotlin 文件通过，0 个改动行违规。Cangjie semantic、Kotlin API、test-runner 三方子代理 ACCEPT。b43997e 的测试源码编译错误和更早失败仍各自留在原 SHA 目录，没有与成功结果合并。
- **证据边界**：`perf.cj` 自带 test-only `stdx.effect` declarations，是 structural test；没有官方 SDK/cjc，不能宣称 SDK symbol integration。Linux x86_64；Gradle 9.4.0 测试 daemon 使用 Eclipse Temurin full JDK `21.0.13.1+2-LTS` / javac `21.0.13.1`；Gradle launcher 是 Debian OpenJDK `21.0.12.1`。不是 JDK 17 运行。Gradle 输出中 15 个 CHIR/JVM-codegen/backend task 状态全为 `UP-TO-DATE`、`NO-SOURCE` 或 `SKIPPED`，后端 task action 为 0，未选择后端测试。完整命令、两份 JUnit XML、日志、环境、任务扫描、KtLint 报告与 SHA-256 在[验证目录](../validation/cjmp-resume-20261202/s3-perform-source-call-c3fce48ab/README.md)。
- **CI 快照**：2026-12-02 22:45:18 UTC，PR #20 的 commit-message-check (`46987665746`) 与 KtLint (`46987665938`) 成功；CodeQL (`46987665779`)、Qodana (`46987665780`) 和 main-tests (`46987665814`) 仍运行。main-tests job 日志未检查；CodeQL 结果待后续确认。本次 CI 快照与 run ID 保存在验证目录。
- **整体进度**：70 项仍为 0/70 按完整当前 item-key 门关闭、17 项明确未完成、53 项待复验；S3、S1–S7、P0–P10 均 OPEN。LSP 暂停、后端跳过。下一项继续从 SOURCE S3 未覆盖的 canonical-node / 正式 consumer 清单选具体缺口实现；不以本切片宣称整体目标完成。PR #20 保持 Draft，合并仍等用户确认。

## 2026-12-03 当前指针：SOURCE S3 direct String `ForIn`

PR #20 是唯一后续 PR，仍为 Open/Draft、未合并；分支 `codex/cjmp-post-pr17-followup-20261202`，基线 `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`，当前代码 head `31f98e6223c9de24bfce71457d7e6002e51c758c`。没有创建其他 PR。

- **本轮修复**：`String` 是 `ConeStructType`，不能用 `ConeClassLikeType` 判断；SOURCE canonicalizer 与 String getter/subscript helper 已改用 classifier `classId`。下标目标按 CFIR 内部 `OperatorNameConventions.GET` 选择，SOURCE member 字段使用 native 合成访问中的字面 `[]`，并绑定真实 String operator 声明。
- **复审与测试**：Cangjie semantics、source reviewer、test reviewer 均 ACCEPT。最终 SHA 上 PSI 与 LightTree 的 `stringForInUsesNativeCanonicalShape` 各 1/1 通过，总计 2 passed、0 failed/errors/skipped；Gradle exit 0，`BUILD SUCCESSFUL in 2m 14s`。完整命令、日志、XML、工具版本和逐次失败记录见[证据目录](../validation/cjmp-resume-20261202/s3-string-forin-31f98e622/README.md)。changed-line KtLint 1.8.0 对 43 个 Kotlin 文件通过。
- **环境和范围**：Linux x86_64，Temurin full JDK `21.0.13.1+2-LTS`/`javac 21.0.13.1`，Gradle `9.4.0`；环境没有 JDK 17 或 `cjc`/Cangjie SDK。本次没有执行 SDK compile。CHIR 与 JVM-codegen 依赖 compile tasks 为 `UP-TO-DATE`/`NO-SOURCE`，未运行后端测试。通用 `[]` 候选解析、alias-disabled String、guard/jump 和正式 SOURCE→CJO consumer 仍未覆盖。
- **CI API 快照**（2026-12-03 02:32:57 UTC）：KtLint run `47019372021`、commit-message-check `47019371927` 与 CodeQL `47019371793` 成功；Qodana `47019371787` 仍进行中；main-tests `47019372028` queued。没有检查 main-tests 内部结果，不将 pending 记为通过；当时没有需要修复的 CI 基础设施故障。
- **总体与下一步**：原 70 项仍是 0/70 按完整当前 item-key 关闭、17 项明确未完成、53 项待当前证据；S3 仍 OPEN。LSP 暂停，后端工作跳过。下一项从 S3 未覆盖的 canonical node 或正式 SOURCE consumer 选择一个可核验缺口，再回到 S2 readiness/owned graph。所有后续提交继续推送 PR #20 并保持 Draft，等待用户确认后再合并。
