# PR17 Core 定义与位置来源复核（2026-12-01）

本轮接续远端 `64e320ce17dacdc8f15a317a01a09bd5350d30b6`。保留原 R41 `stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 的 `metadata.imports.isEmpty()`、Source Box/CType、五个 builtin、泛型/属性和真实正文断言。本记录是取证及实施入口，不代表当前 Core 定义产品已实现或原测试已通过。

## 官方实测与输入版本

官方 compiler v1.1.0 为 `74452c8ee3387e4406f005a72ddd14926b52306f`；runtime v1.1.0 为 `5f902eb92b3fffd6653863a12f70dd1cc0275b76`。runtime 的 `stdlib/libs/std/core/CMakeLists.txt` 列出 60 个 cjnative 源文件；正常 Core 构建启用 `--no-prelude`。Object/Any 来自 `object.cj`，CType 来自 `c_type.cj`，不能用空 nominal 声明替代。

在 Ubuntu 22.04.5、官方 SDK 1.1.0 cjnative 上，用这 60 个真实源文件执行 `cjc --diagnostic-format=json --no-prelude --no-sub-pkg --output-type=staticlib ... -o libcore.a`，退出码为 0，0 错误、5 警告。原命令脚本、60 源 manifest、诊断、CJO、解码器及其他正负探针均在本地 `build/pr17-evidence/core-authority-20261201.tar.gz`；SHA-256 为 `796189e49c14d8095e807157f8f17eb361291b14e865f7242767a13a8df445ff`。

| 输入/探针 | 已观察结果 |
| --- | --- |
| 60 源重编译 Core | `imports=[std.core]`；Object→Any 为 CURRENT；nominal/generic 类型没有外部 FullId；30 个声明 begin Position 使用 `pkgId=1` |
| 宿主 Linux SDK Core | 自报 1.1.0，`imports=[std.core]`，Object→Any 为 CURRENT |
| 原 Windows Core 测试资源 | 自报 **1.0.5**，`imports=[std.core]`；SHA-256 `e02d58b8af3ba450860c6d14edd37a927e54da3c88c037e0c86dfd7bf10351ad` |
| 无显式 import 的普通 class | Object 父引用为 External，`imports=[std.core]` |
| primitive 函数包 | 包 imports 为空；文件 importSpecs 仍有 `std.core.*`，`withImplicitExport=false` |
| 缺真实 Core 定义并使用 `--no-prelude` | 报 CType 未声明及 `sema_no_core_object` 等诊断 |
| std.core 使用默认 prelude | 报 `package_import_itself_illegal` |

仅补 `object.cj/c_type.cj` 的小子集触发 SDK ICE，保留失败证据，不当作完成的 Core 输入。宿主 SDK 版本不能用来替代原测试 CJO 的版本。

## 分开核验 FullId 与 Position

官方 v1.1.0 `ASTWriter.cpp:791–807` 的 `GetFullDeclIndex` 先按 IMPORTED 分类；已有本地 d 槽或相同包名不授予 CURRENT。普通 loader 标记 IMPORTED；`FROM_COMMON_PART && deserializingCommon` 是独立 CJMP 条件。

同文件 `1603–1616` 的 Position 保存也调用 `SavePackageName`。包 imports 是索引表，不能与文件 importSpecs 混同。FullId 的 CURRENT 为 `pkgId=-2`；Position 的本包为 `pkgId=0`，外包编号为 imports 槽加一。类型引用全部 CURRENT 不足以证明 imports 应为空。

因此 R41 继续要求显式当前输出定义以及完整位置来源映射；这比上述官方一般产物的 empty-import 行为更严格。必须逐条解释实际 External use，不能过滤 self-import、删父边、把 Position/file/line 置零或改原断言。

## 当前源码与完整实施入口

已复核固定 Kotlin `3c7a5041f238102285764d370665f56f587f9dc4` 的 `FirBuiltInsSerializer`、`Fir2IrDeclarationStorage`、`DeclarationTable`、`IrFileSerializer` 与 preparation/serialization phase。真实定义装配、原 owner、输出签名池、内容保存政策及 FILE 编号各有职责。CJO 的 definition product 是格式合同，不冒称 Kotlin 存在同名实现。

当前 `Work.withCompletedInputs`、`CjoDefinitionSnapshotRequest`、限定 loader/provider 和 `completedInputs(..., definitionResults)` 已存在；生产仍未接入当前定义产品及逐 use 输出授权。原 R39/R41/R42 入口保留于 [Core 原实施映射](../../docs/cjmp-pr17-core-definition-entry.md)、[11 月 30 日官方依据](core-definition-official-authority-20261130.md) 和 [Kotlin 映射](core-definition-kotlin-mapping-20261130.md)。

下一实施必须闭合以下同一 owner 链：

1. Producer `Preparation.prepare` 首次 `work.complete` 后，在 `withCompletedInputs` 中读取真实 Source type dependencies，选定 canonical Core seeds 的原 source/binder/domain；视图不逃逸，退出回调后才完成限定请求。
2. 保持 Source Box/CType 与五个 provider builtin；所选 SDK 定义与 borrowed headers 分开。selected SDK canonical 对象可以保留原 origin/flags/phase/symbol，另取得本次输出定义身份；不能按 ClassId、包名、路径或已有 d 槽认领。
3. 将稳定 request、selection、publication、选定类型/声明/owner/F/分槽内容和 FILE 来源纳入现有固定点；最终 Work 只 freeze 一次。不得把选定 SDK seed 加入旧整包 SOURCE 请求而扩大读取范围。
4. 在 `CjoFrozenSourceInputs`、`CjoSourceExportPlan`、初始化依赖、类型 shape/memo 和 CanonicalEncoder 中消费同一逐 use 授权。相同 canonical target 或 Cone 在另一条未授权 use 中仍保持 External。
5. Position 保留原 source、binder、宿主槽、原 pkg/file、真实 FILE binding 和坐标，另保存本次输出决定。仅明确授权的位置映到本次 FILE 池；同一原 FILE 的其他未授权位置仍保持原外部域。声明、constraint、ellipsis、expression、annotation 和 pattern 位置全部覆盖。
6. 两遍 plan 仍核 reserve=save、parent、内容 availability、Generic 队列、真实非零正文和 publication 不漂移。正式 `CjoWritePipelinePhase.writeLiveCjoOutputs` 与直接 `produce(files)` 使用同一准备业务入口。

本轮独立复审只给出 SCOPED DESIGN ACCEPT，未给实现或行为验收。R41 原断言、完整 SOURCE S0–S7、原 70 项/P0–P10 和 H6 余额保持原状态；定向通过不能代替它们的完整关闭条件。
