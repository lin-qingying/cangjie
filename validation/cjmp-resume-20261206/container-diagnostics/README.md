# 低层直接诊断查询与声明检查输入（2026-12-06）

接手基线为 PR #20 的 `e7653116bb1830145b3304aa4e799ea7fc4dfe32`，工作树为 `codex/pr20-source-dec03`。原 70 项、P0–P10、SOURCE S0–S7 保持开放；LSP 暂停、后端跳过、PR 保持 Draft。

## 查询与所有权

`FileStructure.directDiagnostics` 按最近非局部声明、语法祖先、文件遍历结构。祖先不再次应用最近请求的 super-call 重定向。查询先进入实际 target 产品，再通过与 reporter 相同的 `cache.originalSource` 精确映回原始 PSI 索引；不按文本、名称或偏移认领对象。

根、class 和 extend 共享 `sourceDeclarationIn` 关系。普通非物理源副本的成员仍拥有独立结构，宏零/多输出继续遵守唯一 carrier 规则。保留全部诊断多重集和缓存对象身份，没有结果层去重。

Kotlin 参考对象为 `3c7a5041f238102285764d370665f56f587f9dc4`。`FileStructure` 三个方法与对应 Kotlin 方法同层；仓颉宏展开原/目标树和 extend 的声明语义是明确的语言差异。

## 继承声明输入与包图

extend 声明检查消费自身 peer 的原声明结构映射和原 `superTypeRefs`，成员发布仍独立检查 receiver/约束适用性。自身接口成员的 `sourceExtend` 为空，实际其他 peer 保留来源。nominal 声明父图的准入使用 `includesDirectExtend` 对应的声明域，不能以实例化候选集合代替该域，否则 nominal 父准备会重新进入自身 extend。

`LLCfirProvider.getCfirFilesByPackage` 只承诺 raw 文件。包级初始化图在发现定义和读取边之前完成实际输入的 `BODY_RESOLVE`，避免另一文件的 lazy 初始化器被解释为空依赖。该前提对应官方 `PostTypeCheck` 中的 GlobalVarChecker。

PREFER_SELF 的真实文件副本在 dangling session 创建时捕获原件身份，并核验最外层上下文文件属于实际 context module。上下文源码 extend 的依赖视图在所有枚举和元数据入口统一排除被副本替代的文件，共享原 session/index 不修改。代码片段和普通 analysis context 不删除上下文源码。文件身份取实际 CFIR 文件根，经依赖 cache 的同代 source 映射取得；不按宏叶子、名称或偏移猜文件。

## 官方诊断与字节合同

原六份输入经官方 cjc 1.1.3 核证，共 13 条保存后的错误；新增含类/extend 的输入保存 5 条错误。U/N/I/T 保留项目公开全名定位，G 使用首字符定位；这些公开范围不等于所有官方主范围。

静态未限定引用的官方输出仅 I，不表示 GlobalVarChecker 未生成 G。官方 v1.1.3 先执行 InitializationChecker，再执行 GlobalVarChecker；DiagnosticEngine 的保存集合按主范围和严重度判等。同范围的 G 被先到的 I 排除。限定引用和独立根实验保留了 G，单字符全局名称也能使 U/G 在保存层合并。原 AST、输入、结果和 v1.1.3 源码摘录保存在 `native/static-diagnostic-saving/`。CFIR 公共 I 全名范围与 G 首字符范围不同，查询测试按其已有 API 合同保留这两条诊断，不删除静态依赖节点或读边。

PR head 的 frontend-syntax CI 原始工件确认 14 个前向初始化用例失败于官方 JSON 字节数：例如 6314 被 Git 换行转换为 6184。八组原源文件与原 JSON 均与原 manifest 一致。`.gitattributes` 为官方 native 输入/JSON/文本捕获禁用换行转换；20 个索引 blob 已逐字节核对 SHA 和大小。没有重算或放宽原 manifest 的期望。

## 验证窗口

- 初始低层生产编译通过，日志 `logs/pr20-container-query-compile-r1.log`。
- 官方字节证据回归 16 passed、0 failures/errors/skips，日志 `logs/pr20-native-evidence-test-r1.log`。
- 参数配对与配置复用 2 passed、0 failures/errors/skips，日志 `logs/pr20-argument-config-test-r1.log`；参数 probe 由实际 CLI 配置工厂初始化诊断服务。
- LL R1：16 tests、16 failures、0 errors/skips。模式声明容器不是单一命名绑定，公开诊断 source 是 origin；另有跨文件缺边、extend 原声明输入缺项和静态输出期望问题。日志及 JUnit 在 `logs/`、`junit/r1/`。
- LL R2：14 tests、8 passed、6 failures、0 errors/skips；修正前两类断言后，剩余跨文件缺边和 nominal/extend scope 重入。日志及 JUnit 在 `logs/`、`junit/r2/`。静态项未在该窗口选择，不能计为通过。
- R3 生产编译通过。LL R3：20 tests、16 passed、4 failures、0 errors/skips；跨文件环和 scope 重入已修正，剩余函数名 token 的错误测试锚点，以及 PREFER_SELF 原文件 extend 被再次贡献的两条 shadow。线程栈确认主要耗时在标准库 CJO 反序列化；没有调整 worker 堆或跳过 SDK。
- LL R4 集中复验：6 passed、0 failures/errors/skips，5m42s。原函数名 source 为实际 nameIdentifier，直接 CjElement 查询是非递归查询；完整文件期望和真实名称 token 对齐。副本依赖视图的四种查询顺序通过。
- 当前三模块统一查询/继承/初始化/宏来源/源码依赖回归尚待完成，不能据上述局部窗口关闭完整任务。各窗口不重复累计。

R5 的组合命令把 `--tests` 放在最后一个任务后，前两个模块范围因此扩大；该调用已确认由本 chat 的 queue owner 执行后中断，不计为统一通过。意外执行的 receiver 用例因未设置 `CANGJIE_STDLIB_MODULE` 在正式 CJO harness 检查处失败，不能据此归因于源码。

R6 已改为每个 test 任务分别指定过滤，并显式设置 SDK 1.1.3 的 `CANGJIE_STDLIB_ROOT`/`CANGJIE_STDLIB_MODULE`。当前 providers 的声明继承 19、provenance 15，以及 frontend 的声明继承 16、forward 16、receiver 28、参数/配置复用 2，共 96 项完成且无失败。LL 套件仍运行，`SourcePostSemaDiagnosticsTest` 已出现跨文件 enum、alias、macro annotation 与库 overload 相关失败；统一回归不能记为通过。当前源码未提交或推送。

后继 CJO 修复入口已核对：compiled pattern PSI 在库自身为 use-site 时被 LAZY 策略送入 source parser；需要在 compiled 声明边界使用所属 binary session 和 `CfirDeclarationForCompiledElementSearcher`，保留 parser 对 binary PSI 的拒绝。此后继实现尚未应用，不能列为已修复。

R6 运行中的失败调查另定位源码 enum 入口：`LLCangJieSourceSymbolProvider.loadEnumConstructorsByCallableId` 比较 `enumConstructor.realPsi === constructor`，左边是当前编译 target、右边是平台声明索引的 original。该路径应通过本代编译产品的精确对应接线，不能按名称补找或新建符号；源码修订待当前回归结束后实施。

线程调查也确认反序列化过程中反复规范化路径和构造 canonical context key；`CjoManager.loadedPackageSnapshot` 已返回缓存的真实快照，并非每次重建快照对象。后继优化必须保留 authority、pool 身份、module/mode 隔离和失败回滚，不能把校验缓存为布尔值。原始线程栈在 `.gradle/pr20-container-query-r6-thread.txt`，未据单次栈或累计 CPU 归因全部耗时。

环境为 Windows x86_64、PowerShell 7、Gradle 9.4.0。串行调用使用项目现有 Gradle Queue CLI 和 Corretto 17.0.17 launcher；构建约定选择的组件可能使用 JDK 21。SDK 为 Windows cjc 1.1.3，不认定参考源码对象与 SDK 二进制具有同一提交身份。未选择后端测试任务。

最新远端 CJO SDK 1.2.1 job 的 15 个 Analysis API 测试中 8 个失败，涉及库 alias/类型/模式/数组 extend；本目录的局部通过不覆盖该兼容矩阵。frontend-support 的两项失败为 LLVM/CHIR 用例，按当前范围未实施后端修复。
