# LSP 缺陷与修复记录

来源：`lsp` 模块真实语义测试（生产 `AnalysisApiCangjieAnalysisFacade` + 临时仓颉工作区）与协议契约测试。

全量口径：`.\gradlew-queue.bat :lsp:test` → 当前用例数与缺陷口径以 `LSP-TEST-MATRIX.md` 第 5 节为准。

**2026-12-25 复验**：D1–D11 已全部转绿，`@Tag(KNOWN_DEFECT_TAG)` 已摘除，对应断言保留为常规回归用例；
D4 的范围格式化矩阵行改为 `CONTRACT_ONLY`，原 `declared capabilities honour their contract` 用例已删除（无剩余缺陷行）。
D14 已在 LSP facade 增加 `@` 前缀 token 短路修复（返回空候选，不再崩溃），标签已摘除。
D13 已通过 `AnalysisApiLspTargetKey` 的 ClassId 归并修复（documentHighlight/references 均转绿）。
D15 已通过 `LspCompletionItemKindProvider` 读取 `snapshot.symbolKind == ENUM_CONSTRUCTOR` 修复（`Mode.` 与实例接收者均转绿）。
D12 已修复（`normalizePackageFirst` + `LspTextEditsComputer` 前缀偏移修复）。
上述是 2026-12-25 的复验记录。2026-12-26 独立服务端复验发现并修复了 D16、D17，详见下文；
原失败断言与新增生命周期回归均保留，没有添加排除标签或放宽期望。

| # | 缺陷 | 级别 | 状态 | 对应用例 |
| --- | --- | --- | --- | --- |
| D1 | 限定名成员补全抛 NPE，客户端收到 `Internal error` | P1 功能性 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsCapabilityTest > member completion after a dot lists the members` |
| D2 | 不可重命名位置返回 `(0,0)-(0,0)` 哨兵而非 `null` | P2 协议 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsBoundaryTest > prepare rename only reports ranges that cover the request position` |
| D3 | 初始化带 `multiModuleOption` 时，新增 workspace folder 不进模块 | P1 功能性 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsBoundaryTest > workspace folder added later becomes searchable` |
| D4 | 范围格式化已宣告 provider 却返回空编辑 | P2 协议 | ✅ 已修复（矩阵行改 `CONTRACT_ONLY`，缺陷用例删除） | `CangjieCapabilityMatrixContractTest`（矩阵 `rangeFormatting` 行） |
| D5 | 成员方法声明着色为 `function` 而非 `method` | P3 保真度 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsCapabilityTest > member function declarations are coloured as methods` |
| D7 | 空文件（0 字节）补全抛 `IllegalStateException`，客户端收到 `Internal error` | P2 健壮性 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsRobustnessTest > empty document answers every position based request` |
| D8 | 重命名到已存在的名字时静默生成重复声明，直接损坏文件 | P1 数据损坏 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsRobustnessTest > rename to an existing symbol name never duplicates a declaration` |
| D11 | 符号种类不区分成员与顶层：字段→`Variable`、成员方法→`Function` | P3 保真度 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsPresentationTest > document symbols map class members / member functions ...` |
| D10 | 语法错误（缺右括号）不产生任何诊断：编辑器全绿、`cjc` 编译失败 | P2 功能/一致性 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsRobustnessTest > syntax errors surface as diagnostics` |
| D9 | 忽略 `hierarchicalDocumentSymbolSupport`：客户端不支持层级时仍返回 `DocumentSymbol` | P2 协议 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsProtocolDetailTest > document symbols degrade to flat symbols when the client has no hierarchy support` |
| D6 | `documentHighlight` 读写种类错位：赋值目标返回空、声明被标 `Write`、`Read` 从未使用 | P2 保真度/功能 | ✅ 已修复（复验转绿） | `CangjieRealSemanticsEditorDetailTest > document highlight distinguishes reads and writes` |
| D12 | LSP `Add import` 编辑把 import 插到文件开头（`package` 之前）而非 package 之后 | P1 语法/编辑 | ✅ 已修复（package 归位 + diff 前缀偏移） | `CangjieRealSemanticsQuickFixCoverageTest > missing import produces add import fix across packages` |
| D13 | struct 声明与构造引用在 documentHighlight / references 中均未归并 | P3 保真度 | ✅ 已修复（target key 按 ClassId 归并） | `CangjieRealSemanticsHighlightingCoverageTest > struct declaration highlight links constructor reference`、`references link struct declaration and constructor use` |
| D14 | `@` 上下文补全触发 `StackOverflowError`，客户端收到 `Internal error` | P2 健壮性 | ✅ 已修复（LSP 侧短路为空候选） | `CangjieRealSemanticsCompletionCoverageTest > completion at at sign answers without failing the request` |
| D15 | 枚举项补全类别不是 `EnumMember` | P3 保真度 | ✅ 已修复（按 `symbolKind` 映射） | `CangjieRealSemanticsCompletionCoverageTest > enum entry completion uses EnumMember kind`、`enum entry completion through instance receiver uses EnumMember kind` |
| D16 | 成功宏快照后的合法宏导入仍报告 `UNRESOLVED_IMPORT` | 功能 | 已修复，SDK 1.1.3 native 回归通过 | `CangjieRealPatternArtifactProtocolTest > real native macro tuple leaves preserve canonical identities`、`native macro targets restore after host version change` |
| D17 | 关闭期间宏诊断刷新取消或拒绝执行被记录为 `SEVERE` | 生命周期 | 已修复，队列及真实 server 生命周期回归通过 | `LspMacroDiagnosticsLifecycleTest`、`CangjieRequestExecutorLifecycleContractTest` 与上述 native 用例 |
| D18 | VS Code Java 后端将当前项目自产 CJO 缓存作为依赖传入，产生重复声明与接口实现 | 项目模型 | 已修复 Java 初始化与原始依赖路径组装 | VS Code 扩展宿主命令测试、Java 初始化单元测试 |
| D19 | 宏回调刷新整个工作区的普通语义诊断，阻塞语言请求 | 调度/性能 | 已改为宏 construction 专项诊断，无宏与取消终态不刷新 | `LspMacroDiagnosticsLifecycleTest` |
| D20 | 生成/保留声明的 RAW 符号查询提前进入 BODY，造成 enum owner 阶段重入 | 解析 | 已按快照的精确 generated/canonical owner 身份恢复 | 真实 native 宏 enum 与 source-generation 回归 |
| D21 | 引用查询解析无关简单名、基本类型和 binder，触发无关正文中的推断错误 | 引用搜索 | 已按规范 reference 名称、声明名和 alias 筛选候选，再做语义核验 | `LspReferenceCandidateScopeTest`、native 引用与别名测试 |
| D22 | `@Attribute` 等内置注解参数的换行状态未恢复，真实 `@Test` 展开只解析第一个根 | Parser | 已恢复原换行状态，真实 class/interface/extend 展开片段通过 | `ScopedMacroFragmentParsingTest.realUnittestMacroExpansionKeepsItsThreeDeclarationRoots` |
| D23 | 宏快照软引用被回收后，版本计数不变而 source/scope/symbol 混用 raw 与 expanded 产品 | 所有权 | 已由有效 session 强持有至显式失效，全量回归通过 | native 宏与 source-generation 回归 |
| D24 | VS Code 客户端失败处理把取消令牌与错误参数传反，正常取消被记录为 provider 失败 | 客户端契约 | 已按 LanguageClient 9.0.1 的真实接口顺序修复 | VS Code 扩展宿主日志复验 |
| D25 | stderr 的 append 分块一直缓冲，没有 appendLine 时日志文件为空 | 可观测性 | 已按完整行立即写日志，分块/尾行/释放回归通过 | `colorized-log-output-channel.test.ts` |
| D26 | 作用域 owned 缓存反复深度 hash 冻结继承成员图，阻塞请求与诊断刷新 | 缓存/性能 | 已在冻结输入产品中保存完整结构 hash，内容失效回归通过 | `CfirScopeCacheLifecycleTest`、`CfirDeclarationInheritanceScopeTest`、`ScopeSessionOwnershipTest` |
| D27 | 每次文档事件重建全部模块并全图退休会话，宏任务持有旧 module 而来源映射指向新 module | 模块生命周期 | 已按稳定模块、独立输入代次、旧/新反向依赖闭包与原子图提交修复，定向回归通过 | `LspProjectStructureLifecycleTest`、native 宏版本变更与指针回归 |
| D28 | core VFS refresh 与 Mock 文档 reload 为空；稳定库的空索引缺少正式模块事件失效 | 平台/监听 | 已在 core 选择可刷新 localfs 与文件文档服务，使用正式 VFS/模块事件；移除 formatter 的重复 Mock 注册 | `CangJieCoreLocalFileSystemTest`、`LspBinaryArtifactChangeProtocolTest` |
| D29 | 大型文件冷启动诊断与文档请求产生重复 parser、stub、宏快照及作用域工作 | 性能 | 已优化多个共享冷路径；仍有剩余分析耗时，实测见下文 | 两宿主同版命令复验、JFR、来源与作用域生命周期回归 |
| D30 | 自动 folding 按前台请求执行，冷启动 hover 排在完整折叠计算之后 | 调度 | 已使用正式后台文档请求，保持真实取消、重试与完整范围 | `automaticFoldingYieldsToHoverAndRetriesItsCompleteRanges` |
| D31 | compiled stub 隐式解码普通参数默认表达式，连带读取 lambda 正文 | 反序列化/性能 | 已按明确内容根读取；普通 reader 与注解省略参数仍完成真实默认值 | `compiledStubDefersOrdinaryDefaultsUntilTheSameSignatureReaderRequestsThem`、`compiledStubKeepsActualOmittedAnnotationDefaults` |
| D32 | 宏快照复制整模块 PSI 对应表后再次构造反向表 | 所有权/性能 | 已按文件持有 parser 完成的不可变双向语法对应，捕获前检查代次 | `CjPsiCompilationParsingTest`、真实 native 宏与版本变更回归 |

修完对应缺陷后，**对应用例应当自动变绿**；不要通过放宽断言来消红（判定规则见 `LSP-TEST-MATRIX.md` 第 5 节）。

## 2026-12-29 两宿主性能复验

使用 VS Code CLI 的扩展宿主 API 与 IDEA performance script，真实项目均为 `mariadb-driver`，
SDK 为 1.1.3，IDEA 沙箱中的八个前端聚合包逐一与本地发布工件核验一致。
测量期间不运行 Gradle，不使用桌面输入；以下时间均来自未启用 JFR 的实际宿主。

- LSP 同版两次 **14/14 通过**。正式 COMPLETE 诊断分别 **29570ms / 27089ms**，
  冷 hover **8544ms / 6384ms**，热 definition **41ms / 41ms**、hover **7ms / 7ms**，
  全部 17 个引用 **5367ms / 5108ms**，编辑诊断 **1531ms / 1275ms**、恢复 **1264ms / 1262ms**。
- 对应结果为 `results-2026-12-28T19-25-18-923Z.json` 和 `results-2026-12-28T19-34-31-823Z.json`，
  均位于 `lsp/build/vscode-command-tests/`。不把首次 partial 推送计作完整诊断。
- IDEA 同版两次首次 **15889ms / 21206ms**，再次 codeAnalysis **15521ms / 20925ms**，
  宏构造 **1541ms / 3258ms**，两次均为 **PUBLISHED**。
  trace 位于 `build/joint-diagnostics/idea-final-trace.json`，运行日志位于相邻 `idea-final-log/idea.log`。
- 导入没有 unresolved/unused 误报；真实源码第 25 行的 `Array1` 保留 `UNDECLARED_TYPE_NAME`，
  没有修改用户文件以取得全绿。LSP 日志未发现 SEVERE、协议 Internal error 或诊断刷新失败。

共享修复包括：源包库存读取真实文件头以避免整树 stub；CJO metadata 共同工作与已完成作用域产品复用；
后台诊断在宏发布和前台请求到来时正式取消并重试；compiled stub 延迟普通参数内容；宏快照共享已完成语法对应。
`greenStub` 写法与 IU 261 原实现等价，不将该写法变化作为性能收益来源。

最新回归：LSP **417 项 / 410 通过 / 0 失败 / 7 跳过**，CJO **627 项 / 622 通过 / 0 失败 / 5 跳过**，
PSI 编译产品定向 **27 项 / 0 失败**。IDEA 设置 3 项与枚举索引 1 项通过。
冷启动等待已经缩短，但 LSP 的 27–30 秒、首次文档的 6–9 秒及 IDEA 的 16–21 秒仍是实际限制；
两次宿主结果存在波动，不能只用最快一轮宣称全部性能问题已经解决。

## 2026-12-26 独立服务端复验

### VS Code 命令与日志复验

2026-12-28（本机 UTC+8）当日固定发行包的全量 LSP 为 **401 项：394 通过、0 失败、7 跳过**。
本轮保留完整诊断，修复状态通知同步等待诊断、自动分析请求抢占前台、无扩展 raw 文件加载导致扩展索引失效、
重建后只登记当前目标而遗漏已发布模型，以及宏来源查询全表扫描。CJO 顶层扩展与真实 class/extend 属性库存
使用原批量签名入口；作用域仅准备实际主 owner 行但保留负 peer 列；双树语法对应使用本次完整键的规范 ID。

当时 VS Code CLI 扩展宿主 **13/13 通过**，新增冷启动 hover 和导入错误检查。`maria_binary.cj` 首次诊断推送
为 **32839ms**（早期 42993ms），冷启动 hover **8473ms**，热 definition/hover **44/7ms**，全部 17 个位置的
references **3837ms**。独立探针编辑/恢复诊断 **768/759ms**；导入无 `UNRESOLVED_IMPORT` / `UNUSED_IMPORT`。
该轮尚未验证宏语义的正式 COMPLETE 状态，33 秒不能作为首次完整诊断指标；上述推送和交互指标来自真实 VS Code 宿主。
解析映射 103 项、声明继承 24 项、宏来源索引 7 项均通过；CJO 全量 625 项中 620 通过、5 跳过。
每次完整宿主结果保存在 `lsp/build/vscode-command-tests/results-*.json`，最后结果在 `results.json`。

2026-12-27 固定发行包的 `:lsp:test` 全量复验为 **385 用例：378 通过、0 失败、7 个平台跳过**。
CLI core 的 21 个测试全部通过，包含递归/非递归目录刷新和后代 PSI 退休回归。
真实展开片段及 scoped parser 的 45 个 PSI/LT 用例通过；VS Code 插件的 SDK、Java 初始化与日志单元测试最终 10 项通过。

测试通过 VS Code CLI 的 `--extensionDevelopmentPath` / `--extensionTestsPath` 加载本仓库插件，
使用扩展宿主的 `vscode.execute*Provider` 命令、文档编辑 API 与诊断事件，不使用桌面输入操作。
完整结果位于 `lsp/build/vscode-command-tests/results.json`，收发消息保留在该测试 profile 的 logs 目录。

最终固定发行包的 VS Code 扩展宿主 **11 项检查全部通过**。MariaBinary 本文件的全部 17 个声明/引用
位置逐个核验通过；maria_binary.cj 没有重复声明/实现或未使用导入诊断。标准库 ByteBuffer 跳转正确，
Int8.parse 成员补全通过。独立探针的 definition 为 1979ms、completion 为 188ms，
编辑后的 RETURN_TYPE_MISMATCH 为 1834ms，恢复后的清空诊断为 2368ms；原恢复 90 秒超时已消失。
实测日志未见 SEVERE、协议 Internal error、Modules inconsistent 或宏构造失败。
大文件冷启动初次诊断仍为 42993ms，初次 definition/hover/references 分别为 28951/10735/13673ms；
这些延迟仍是已知限制，不将独立探针的热路径指标泛化为全部性能已经完成。
最终日志 profile 为 `lsp/build/vscode-command-tests/user-data/logs/20261227T073228`。

2026-12-27（本机 UTC+8）追加复验发现了 D24–D26。取消错误来自扩展 override 的参数顺序，
不是服务端语义异常；修复保留基类的正式取消处理。日志类原先只在 appendLine 时输出，
LanguageClient 的进程 stderr 使用 append，导致没有错误的完整测试日志仍为零字节。
现在 append 按完整行输出，跨分块的 CRLF、错误栈、appendLine 以及最后一段释放均有回归。
扩展的 SDK、Java 初始化与日志单元测试最终 10 项通过；诊断 JSON 的 `severity: ERROR` 不再被误分类为进程错误日志。

诊断恢复的 90 秒超时通过 jcmd 线程采样继续定位：worker 反复进入
`ScopeSessionOwnedId → ScopeInput → InheritedInterfaceInput → CfirMappedInheritedMember` 的结构 hash。
完整 ScopeInput 的 15 个字段和父接口输入的 4 个字段都已由正式准备路径冻结，
现在每个输入产品只计算一次完整值 hash；原数据类 equals、copy 和 owner 代次保持原契约。
37 个作用域/继承定向测试及 9 个 ScopeSession 所有权测试通过，包含重复缓存访问不重读候选、
等值 copy 命中、实际 extend 成员变化后的新产品和旧输入冻结断言。

后续实时日志确认，恢复编辑超时还与 D27 的全图退休直接相关：旧 stdx/mariadb 宏任务中的
`components module` 与新来源映射的 `file module` 不是同一对象。模块定义、根和角色没有变化时，
现在保持 module identity；文件输入在写动作中整体换代，只退休修改者及实际消费者。
模块输入代次与全局索引代次、真实 roots 代次分开，宏输入不再因无关模块源码修改而被取消。
候选图的所有校验完成后才发布修改前事件、提交 roots/依赖/URI 映射，拒绝配置不留下半换代图。

D28 的框架事实由 IU 261 实现与运行回归共同确认：CoreLocalVirtualFile 缓存 attributes/children，
refresh 为空、stamp 为 0；MockFileDocumentManager 的重载也是空实现。长期宿主现在在 CLI core
装配位置选择 CangJieLocalFileSystem / CangJieLocalVirtualFile，冻结扫描草稿、取消前检查、完整写批次
及正式 before/after 事件共同管理文件生命周期。删除使旧 VF 失效，同路径重建形成新身份。
文件文档服务统一拥有缓存，外部重载保留文档身份并按平台 FileManager API 更新已缓存 PSI；
删除前精确退休物理后代视图，避免同路径重新创建时命中旧 PSI。
formatter 曾在注册期间把此服务替换回旧 Mock，已删除这处跨职责重复注册。
修改者及消费者通过正式 KotlinModificationEvent 消息通道失效，稳定 library 的旧空索引随之退休；
Java VS Code 客户端也开始发送文件 Changed 事件。真实 CJC 生成的 CJO Created/Deleted 协议回归通过。

实际初始化消息暴露了官方服务端缓存协议混入 Java 后端的问题：`.cache/lsp` 含当前模块
`mariadb.protocol.cjo`，同时源码已作为 module roots 输入，造成重声明与重复 extend。
Java 后端现在不传自产 `targetLib`，不执行官方 Windows DLL/CJO 复制或依赖路径重写，
显式提供 `source_sets`，保留真正的二进制依赖与源码依赖边。扩展激活等待语言客户端完成启动。

宏刷新现在通过 Analysis API 的实验性 `collectMacroConstructionDiagnostics` 读取正式 LL 宏诊断组件，
复用原始 PSI 来源映射、工厂、pending commit 与文件身份筛选；不运行普通 checker 或 BODY_RESOLVE。
打开文档仍发布完整诊断，显式工作区诊断仍保持完整范围。无宏/取消/输入变化终态不再次安排刷新。

引用搜索不再为无关名称解析正文。操作符按 reference 的 convention 名筛选，`this`/`super`
保持正式语义路径，import alias 仍参与候选；最终结果始终由原有符号身份核验。
this 仅在其实际类型 owner 名称范围进入候选，super 仅按直接父类型的外层名称进入；
includeDeclaration 的第二遍也在 binder canonical 查询前筛选声明名。
可见导入名来自正式 importing scope 的实际目标，LL 源码 namespace 补齐 public/protected 改名导出图，
保留本包优先、组织 canonical/raw 身份、循环边剪枝与全部 classifier/callable 通道。
原全扫描在无关代码中观察到的 `PCLA completion atom differs from the actual resolved target`
等推断异常没有被吞掉或放宽检查。本轮修复的是引用搜索的候选范围，未宣称穷尽所有推断组合。

真实 `@Test` 展开问题已以官方历史输出中的完整嵌套测试体复刻。Parser 的 Attribute/Java/Overflow
参数解析原先 `disableNewlines` 后又 `enableNewlines`，向栈压入新状态而未恢复调用方。
修复为 `restoreNewlinesState` 后，45 个 scoped fragment PSI/LT 测试通过，包含真实三根展开片段。

压力复验还记录到 `metrics.lastOutcome=PUBLISHED`、`published=1` 而当前 session snapshot 为 null。
原 store 的 SoftReference 可由 GC 清除，modificationCount 却不改变，使 source、scope、symbol 混入 raw 与 expanded 两种产品。
已发布 snapshot 现在由有效 session 强持有，直到显式 invalidate 或 session 退役；原原子计数和平台 cache 提交保持。
这一所有权修复后的完整 379 用例复验通过，未增加重试、回退或诊断过滤。

测试范围仅为主仓库 `:lsp`，包含真实 JSON-RPC 双端连接、独立 JVM 的 stdio/TCP 测试和
发行包 `CangjieLspServerLauncherKt` 的生产入口，不使用 IntelliJ 插件中的 LSP 客户端。

首次全量运行的 3 个 SDK 用例因 `CANGJIE_HOME` 指向已删除的临时目录而失败；复验显式指定
`LSP_TEST_CANGJIE_HOME` 为本机完整 SDK，`cjc --version` 确认为 `1.1.3 (cjnative)`。
真实 CJO 用例随后通过。两个 native macro 用例的 LSP 工作区还补充了同一 SDK 的完整 stdlib，
使宏 CJO 中的 `std.ast` 类型依赖可见；使用完整 stdlib 后 D16、D17 仍可复现。

**D16 实测证据：** 官方 cjc 编译宏 CJO/DLL、host 和 consumer 的步骤完成，测试随后确认当前
宏 session 的 `PUBLISHED` 回调、metrics 和 snapshot，以及 provider 到 consumer 的生成符号身份。
在 `assertFreshNativeDiagnostics` 直接请求当前文件诊断时，`provider/src/Host.cj` 第 3 行
`import patternmacros.EmitGlobals` 的 `EmitGlobals`（字符 21..32）仍报告
`UNRESOLVED_IMPORT: unresolved import 'EmitGlobals'`。这不是以等待无错误 push 消息代替实际诊断的测试。
根因是 `CfirImportsChecker` 把完整成员名 `patternmacros.EmitGlobals` 传给按包索引的
`usedMacroNames(file, packageFqName)`。修复后在 `MacroConstructionService.expand` 的统一入口保存
`MacroResolutionContext` 的真实 `MacroImportBinding`，普通导入检查消费原 `CfirImport` 的解析身份。
这同时区分了有效但未调用的宏导入与同包不存在的成员，不再以使用图推断导入是否可解析。

**D17 实测证据：** 上述失败的关闭流程产生
`Failed to refresh LSP diagnostics after macro snapshot change`，异常包含
`CancellationException` 和 executor 关闭时的 `RejectedExecutionException`。
原 `scheduleMacroDiagnosticsRefresh` 把刷新放入公共线程池，回调不受 server 关闭管理，且将
关闭取消统一记为 `Level.SEVERE`。修复后宏刷新通过 `deferNotification` 进入 server 自己的请求队列，
即使回调来自 worker 也延迟执行；任务登记与 shutdown/close 共用生命周期门，close 取消并等待
owned 任务退出后才释放 Analysis 与 environment。关闭取消不记严重错误，实际 facade 失败仍保留
异常与 `SEVERE`。新增测试覆盖延迟重入、取消等待方、在途收集清理、关闭后的回调和真实失败日志。

修复后的 3 个真实 CJO/native macro 用例、5 个 executor 生命周期用例与 2 个 server 宏刷新生命周期用例
均通过。真实宏测试还修正了 CRLF 夹具的独立定位 oracle，并使用与生产启动一致的 2 GiB 测试堆加载
完整 SDK；原有符号身份、引用集合、诊断和严重日志断言全部保留。

最终 `:lsp:test :lsp:installDist` 复验为 **375 用例：368 通过、0 失败、7 个 Linux 专用用例跳过**。
另 `:cfir:providers:test --tests '*MacroConstructionArchitectureTest*'` 通过，新增宏绑定回归覆盖有效未调用宏、
原名别名、星号/包导入、同包错误成员名、等文本的其他 import 对象及跨文件 private 导入隔离。
重建发行包后再次运行生产入口 stdio 验证通过，原有 12 个帧、导入删除/恢复、类型错误更新和正常退出均保持。

**生产入口验证通过：** 发行包独立 JVM 与 SDK 1.1.3 的完整 stdlib 能解析 `std.io.*` 和
`std.convert.*` 的真实正文使用；接口跳转、2 个声明/引用位置和 57 个语义 token 正常。
正文引入类型错误后 push 诊断为 `RETURN_TYPE_MISMATCH`，恢复后清空；删除 `std.io` 唯一正文使用后
产生 `UNUSED_IMPORT`，恢复后清空。12 个 stdout JSON-RPC 帧均可完整解析，正常 shutdown/exit 的退出码为 0。
生产默认没有声明 pull diagnostics，此验证使用已启用的 `publishDiagnostics` 通道。

---

## D1 限定名成员补全 NPE（P1） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：在 `x.` 之后请求补全，服务端抛异常，客户端收到 JSON-RPC `-32603 Internal error`，候选为空。

**最小复现**（工作区源码）：

```cangjie
package sample.real

class Square {
    var side: Int64 = 2
    func area(): Int64 { return side * side }
}

func total(): Int64 {
    let square = Square()
    return square.
}
```

请求：`textDocument/completion`，位置为 `square.` 之后（行 10、列 17 附近）。

**期望**：返回包含 `area` / `side` 的候选列表。
**实际**：`ResponseErrorException: Internal error.`

**证据**：

```
严重: LSP request textDocument/completion failed
java.lang.reflect.InvocationTargetException
  at AnalysisApiCangjieAnalysisFacade.pipelineCompletion(AnalysisApiCangjieAnalysisFacade.kt:281)
  at AnalysisApiCangjieAnalysisFacade.completion(AnalysisApiCangjieAnalysisFacade.kt:246)
Caused by: java.lang.NullPointerException: Cannot invoke
  "com.intellij.psi.codeStyle.CodeStyleManager.reformat(com.intellij.psi.PsiElement, boolean)"
  because "codeStyleManager" is null
  at CompletionDummyIdentifierProvider.replaceExpressionViaPsi(CompletionDummyIdentifierProvider.kt:194)
  at CompletionDummyIdentifierProvider.replaceWithPlaceholder(CompletionDummyIdentifierProvider.kt:139)
  at CompletionDummyIdentifierProvider.provideAt(CompletionDummyIdentifierProvider.kt:105)
  at CompletionDummyIdentifierProvider.provideFor(CompletionDummyIdentifierProvider.kt:93)
```

**疑似原因**：`codeStyleManager` 来自服务查找，在 headless LSP 容器未被注册；该路径只在「需要 PSI 占位符替换 + 重排」时走到（限定名成员补全），标识符前缀补全不会走到——所以既有补全用例一直绿。

**修复方向（供实现方参考，未实施）**：在 LSP 容器里注册 `CodeStyleManager`，或在该路径上对 null 做降级（跳过 reformat 而不是抛错）。

---

## D2 prepareRename 用 `(0,0)` 哨兵表示「不可重命名」（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：在关键字（如 `class`）上请求 `textDocument/prepareRename`，服务端返回一个位于文档开头的零宽范围，客户端因此会在错误位置弹出重命名框。

**复现**：打开任意含 `class Square` 的文件，`prepareRename` 位置取 `class` 关键字（如 line 6, character 1）。

**期望**：`null`（LSP：该位置不可重命名）。
**实际**：`Either3.first = Range((0,0),(0,0))`。

**证据**：

```
不可重命名位置必须返回空结果；当前返回了与请求无关的范围 Range[start=(0,0), end=(0,0)]
（请求位置 Position(line=6, character=1)）
```

**疑似位置**：`CangjieTextDocumentService.emptyPrepareRenameResult()` 把「facade 返回 null」映射成 `forFirst(Range(0,0)-(0,0))`。协议允许整个结果为 `null`，无需哨兵。

**修复方向**：facade 返回 null 时直接返回 `null`；同时确认客户端侧（IDE 插件）能处理 null 响应。

---

## D3 新增 workspace folder 不进入模块（P1） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：`initialize` 时带了 `initializationOptions.multiModuleOption`（真实客户端常态），之后通过 `workspace/didChangeWorkspaceFolders` 新增一个目录，该目录内的源码完全不可见：`workspace/symbol` 查不到、跳转也进不去。

**复现**：

1. 目录 A 含 `Square`/`twice`，`initializeParams` 的 `multiModuleOption` 只声明 A；
2. `didChangeWorkspaceFolders` 加入目录 B（含 `LaterType`）；
3. `workspace/symbol { query: "LaterType" }` → `[]`。

**对照**：同样的新增流程，但 `initialize` 时**不带** `multiModuleOption`，`DegradedType` 可被检索到（该对照用例为绿）。

**结论**：缺陷不在「目录变更通知」本身，而在配置模型——`LspProjectConfiguration.parseWorkspaceModules` 只要 `multiModuleOption` 非空，就只按它建模块；未在其中声明的 folder 没有被降级成「目录即模块」。

**修复方向**：`multiModuleOption` 未覆盖的 workspace folder，按无配置分支的规则补一个模块定义。

---

## D4 范围格式化：宣告了 provider 但返回空编辑（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：`initialize` 结果里 `documentRangeFormattingProvider` 已声明，但 `textDocument/rangeFormatting` 恒返回 `[]`，且不进入 Analysis facade。

**期望**：返回覆盖请求范围的 `TextEdit`（编辑应用后文本应被格式化）。
**实际**：空列表。

**疑似位置**：`CangjieTextDocumentService.rangeFormatting` 直接 `completed(emptyList())`。

**两选一**：
1. 接入 Analysis facade（与 `formatting` 同一条共享格式化器，按范围裁剪）；
2. 或在 `CangjieServerCapabilitiesFactory` 里不再宣告 `documentRangeFormattingProvider`。

优先 1；若短期不做，至少不要宣告（宣告做不到的能力比不宣告更伤客户端）。

---

## D5 成员方法声明着色为 `function`（P3） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：语义 token 里，`class Square { override func area() }` 的 `area` 声明 token 类型是 `function`，而 legend 里同时提供了 `method`。

**期望**：成员方法声明使用 `method`（LSP 对 `method` 的定义就是「方法声明或调用」）。
**实际**：`function`。

**疑似位置**：`CangJieSemanticTokenCollector.collectStructuralTokens` 的 `visitNamedFunction` 一律产出 `FUNCTION`；`METHOD` 只用于「父节点是限定表达式」的调用点。

**修复方向**：`visitNamedFunction` 时判断所属容器（类/接口/结构体）内则产 `METHOD`，并保留 `DECLARATION|DEFINITION` 修饰符。

---

## D6 documentHighlight 的读写种类错位（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：字段 `value` 有三处出现（声明、赋值、读取），高亮结果如下：

| 请求位置 | 实际返回 |
| --- | --- |
| 声明（`var value`，line 3 col 8） | `[Text@10:15, Write@3:8]` |
| 赋值目标（`value = 1`，line 6） | `[]`（空） |
| 读取（`return value`，line 10 col 15） | `[Text@10:15, Write@3:8]` |

**问题有三处**：

1. **赋值目标解析不出来**：在 `value = 1` 上请求高亮返回空列表，客户端点「高亮引用」没有任何反应；
2. **声明被标成 `Write`**：`Write@3:8` 指向声明本身，语义上应是 `Text`（或带 `Declaration` 语义，LSP 无此 kind）；
3. **`Read` 从未使用**：读取位置只拿到 `Text`，编辑器无法用不同颜色区分读写。

**期望**：赋值位置返回 `Write`（覆盖该标识符），读取位置返回 `Read`，声明按客户端惯例给 `Text`/`Write` 之一且不缺失。

**复现**：

```cangjie
package sample.kind

class Counter {
    var value: Int64 = 0

    func bump(): Unit {
        value = 1
    }

    func read(): Int64 {
        return value
    }
}
```

请求：`textDocument/documentHighlight`，分别取 line 3 col 8、line 6 col 8（`value`）、line 10 col 15。

**证据**（失败断言里直接打印三处结果）：

```
assertion: 读取位置必须给出 Read 高亮
actual: decl=[Text@10:15, Write@3:8] write=[] read=[Text@10:15, Write@3:8]
```

**疑似位置**：`AnalysisApiLspSemanticSupport.documentHighlight` 的读写判定——写目标（赋值左值）未做引用解析，`DocumentHighlightKind.Read/Write` 的映射看起来接在了声明与读引用上且方向相反。

---

## D7 空文件补全抛异常（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：打开一个 0 字节的 `.cj` 文件，在 (0,0) 请求 `textDocument/completion`，服务端抛异常，客户端收到 `-32603 Internal error`。

**期望**：返回空候选（空文件没有任何可补全上下文），不是协议错误。

**证据**：

```
严重: LSP request textDocument/completion failed
java.lang.IllegalStateException: File import bindings are missing after IMPORTS phase: ...\src\empty.cj
  at CaCfirImportPlanningKt.resolveShortNameBinding(CaCfirImportPlanning.kt:263)
  at CaCfirImportPlanningKt.checkCompletionCandidate(CaCfirImportPlanning.kt:175)
  at CaCfirCompletionCandidateChecker.checkCompletionCandidate(CaCfirCompletionCandidateChecker.kt:24)
  at AnalysisApiCangjieAnalysisFacade.pipelineCompletion(AnalysisApiCangjieAnalysisFacade.kt:335)
```

**疑似原因**：空文件没有 `package` 声明，IMPORTS 阶段不产出 import bindings，而候选检查直接 `checkNotNull` 绑定表。

**修复方向**：候选检查对「无 import bindings」的文件降级为「不提供候选」，而不是抛 `IllegalStateException`。

---

## D8 重命名冲突静默损坏文件（P1） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：把 `first` 改名为已存在的 `second`，服务端返回编辑并**照改不误**，应用后文件里出现两个 `func second(`：

```cangjie
func second(): Int64 { return 1 }   // 原名 first
func second(): Int64 { return 2 }   // 原名 second
```

**期望**：拒绝（请求失败或空编辑），或按语义做冲突处理；唯一不可接受的是静默产出重复声明。

**复现**：

```cangjie
package sample.conflict

func first(): Int64 { return 1 }

func second(): Int64 { return 2 }

func caller(): Int64 { return first() }
```

`textDocument/rename`，位置取 `first`，newName = `second`。

**证据**：应用编辑后的文本：

```
package sample.conflict

func second(): Int64 {
    return 1
}

func second(): Int64 {
    return 2
}

func caller(): Int64 {
    return second()
}
```

**影响**：客户端一旦应用编辑，用户文件即出现重复声明；这类编辑通常直接落到磁盘，属于数据损坏级别。

**修复方向**：改名前的 `prepareRename`/`rename` 增加「目标名在作用域内已存在」校验，返回错误而不是编辑。

---

## D9 忽略 `hierarchicalDocumentSymbolSupport`（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：客户端 `textDocument.documentSymbol` 能力里**没有**打开 `hierarchicalDocumentSymbolSupport`，
服务端仍返回 `DocumentSymbol`（带 `children`）；同一份代码在打开该能力时也返回 `DocumentSymbol`——
两个客户端形态拿到完全相同的形状。

```
客户端能力：DocumentSymbolCapabilities()（hierarchical=false）
请求：      textDocument/documentSymbol  structure.cj
实际：      Either.right = DocumentSymbol(name=Shape, children=[area]), Either.right = DocumentSymbol(name=Square, ...)
期望：      Either.left  = SymbolInformation(...) 扁平列表
```

**规范依据**（LSP 3.17 `DocumentSymbolClientCapabilities.hierarchicalDocumentSymbolSupport`）：

> Whether the client support hierarchical document symbols.

服务端 `documentSymbolProvider` 的返回类型是 `DocumentSymbol[] | SymbolInformation[] | null`，
具体给哪一种由客户端的这个协商位决定。不降级的后果不是「报错」而是**静默空白**：
老客户端拿到 `DocumentSymbol` 时按 `SymbolInformation` 解析，`name`/`kind` 字段对不上（它们嵌套在
`right` 里、且没有 `location`），大纲视图直接空掉——用户看不到任何符号，也没有错误提示。

**证据**：

```
CangjieRealSemanticsProtocolDetailTest > document symbols degrade to flat symbols when the client has no hierarchy support
AssertionFailedError: 客户端未声明层级符号支持时不得返回 DocumentSymbol（实际 2 个）
```

对照组 `document symbols keep their hierarchy when the client supports it` **通过**，说明层级本身是对的，
缺的只是「按协商位切换形状」。

**疑似位置**：`CangjieTextDocumentService.documentSymbol` 直接返回 `analysisFacade.documentSymbols(...)`；
`lsp/src` 全库检索 `hierarchicalDocumentSymbolSupport` 无命中——协商位从未被读取。

**修复方向**：在 initialize 阶段把 `textDocument.documentSymbol.hierarchicalDocumentSymbolSupport`
存进 `serverContext`（与其它协商位同一处），`documentSymbol` 在未支持时把层级拍平成
`SymbolInformation`（`location` 用符号的 `range`，`containerName` 用父符号名）。

---

## D10 语法错误不上报（P2） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：文件少一个右括号（`func dangling(): Int64 {` 之后再无 `}`），`textDocument/diagnostic`
返回**空列表**；push 通道在打开后也只发过一条空诊断。同一份工作区里类型错误（`return "text"`）是能正常
上报的（`broken.cj` 的用例通过），所以这不是「诊断整体失效」，而是**语法/解析错误没有进入诊断**。

```
package sample.syntax

class Holder {
    func value(): Int64 {
        return 1
    }
}

func dangling(): Int64 {
    return 1
        ← 文件到此结束，缺两个右括号
```

**实际**：`relatedFullDocumentDiagnosticReport.items = []`
**期望**：至少一条 `Error`，指向未闭合的结构（`cjc` 对该文件必然编译失败）。

**为什么值得记录**：这是「编辑器全绿、构建报错」的典型来源。用户写代码时括号没补全很常见，
若服务端始终不报，用户只能在跑构建时才发现，且无法定位到具体行。

**已知的反驳与我的核对**：

- 「打字中间态应该抑制语法错误」——多数 IDE 的确会弱化中间态，但抑制通常只针对**当前编辑行**，
  且**保存后**必须恢复；这里 `didSave` 走的还是同一套 `collectDiagnostics`，仍然为空，
  因此不是「暂时抑制」而是「从不报告」。
- 「也许诊断要等编译」——`pull`（`textDocument/diagnostic`）是按需即时计算的，仍然为空。

**疑似原因**：诊断来自 `CaDiagnosticCheckerFilter.EXTENDED_AND_COMMON_CHECKERS` 的语义检查器；
解析恢复后的 PSI 上没有对应 checker，parse error 没有并进 LSP 诊断列表。

**修复方向**：收集 `PsiErrorElement` / parse diagnostics 并合入 `collectDiagnostics`;
或者确认语法错误由编译前端报告，并把它接到同一通道。

---

## D11 符号种类未区分成员与顶层（P3） —— ✅ 已修复（2026-12-25 复验转绿，标签已摘除）

**现象**：`textDocument/documentSymbol` 对同一个类的成员给出：

```cangjie
class Square <: Shape {
    var side: Int64 = 2          // 实际 kind = Variable，期望 Field
    override func area(): Int64  // 实际 kind = Function，期望 Method
}
```

实测（失败断言里的原样输出）：

```
Square.children = [(side, Variable), (area, Function)]
```

类型本身是对的（`interface Shape` → `Interface`、`class Square` → `Class`、顶层 `func twice` → `Function`），
错的是**成员与顶层的区分**。

**影响**：

- 大纲 / 面包屑的图标全部统一，用户无法区分字段与方法；
- 客户端按 kind 过滤符号时（「只看字段」「只看方法」、部分 IDE 的 `workspace/symbol` 快捷筛选）
  成员会被筛错类目；
- 与 D5 同源：`method` 这个概念在符号映射里只出现在调用点，声明侧一律降级成 `function`。

**证据**：

```
CangjieRealSemanticsPresentationTest > document symbols map class members to the field kind
  expected: <Field> but was: <Variable>
CangjieRealSemanticsPresentationTest > document symbols map member functions to the method kind
  expected: <Method> but was: <Function>
```

**疑似位置**：符号收集里对 `CjNamedDeclaration` 的 kind 映射按「变量 / 函数」两档处理，
没有看它是否位于类型体内（`CjTypeStatement` 的成员）。

**修复方向**：kind 映射增加「是否类型成员」判定：成员变量 → `Field`，成员函数 → `Method`，
顶层分别保持 `Variable` / `Function`。修好后 D5（语义 token 的 `method`）可以一并解决。

---

## D12 补 import 的编辑插到 package 之前（P1，2026-12-25 发现） —— ✅ 已修复

**复现**：工作区含 `lib.cj`（`package sample.lib` + `public func helper()`）与 `main.cj`（`package sample.app`，调用 `helper()` 但未 import）。
在 `UNRESOLVED_REFERENCE` 诊断上请求 `codeAction`，选择 `Add import 'sample.lib.helper'`，`codeAction/resolve` 返回
`TextEdit(range=(0,0)-(0,0), newText="\nimport sample.lib.helper\n\n")`。

**实际应用结果**：

```cangjie
import sample.lib.helper

package sample.app
func use(): Int64 { return helper() }
```

**期望**：`package sample.app` 仍在首行，import 位于 package 之后。

**修复**（均在 `lsp` 模块）：
1. `ModCommandData.normalizePackageFirst(oldText, newText)`：若旧文本含 `package` 行而新文本把它挤到 import 之后，
   把 `package` 行移回文件首行（平台命令转协议文本时调用）。
2. `LspTextEditsComputer.computeTextEdits`：修复「公共前缀之后的中间段在旧文本为空」时编辑偏移落回 0 的 diff 缺陷；
   改为用完整 token 序列（含公共前缀）计算偏移，纯插入编辑现在落在 `package` 行之后。
两条单元测试（`normalize package first ...`、`insertion after common prefix keeps prefix offset`）与集成用例
`missing import produces add import fix across packages` 均已转绿并摘除标签。

---

## D13 struct 的 documentHighlight 未归并声明与构造引用（P3，2026-12-25 发现） —— ✅ 已修复（ClassId 归并）

**复现**：`testData/editorCoverage/highlighting.cj` 中 `struct Point` 声明与 `Point()` 构造调用。
在 `struct Point` 处请求 `documentHighlight` 只返回声明位置；在 `Point()` 处请求只返回使用位置。
同源问题：`textDocument/references` 同样互不关联（声明处只返回声明，`Point()` 处只返回使用）。

**期望**：与 class/enum 一致，documentHighlight 两处互相返回且声明为 Write、引用为 Read；
references 在 `includeDeclaration=true` 时同时包含声明行与构造调用行。

**当前处置**：`AnalysisApiLspTargetKey` 增加 `typeClassId`（类型声明取 `CaClassLikeSymbol.classId`，构造器取 `CaConstructorSymbol.containingClassId`），
`matches` 在模块一致前提下把共享同一 ClassId 的类型声明与构造器视为同一目标。
两条用例（`struct declaration highlight links constructor reference`、`references link struct declaration and constructor use`）已转绿并摘除标签。

---

## D14 `@` 上下文补全触发 StackOverflowError（P2，2026-12-25 发现） —— ✅ 已修复（LSP facade 短路）

**复现**：注解位置或表达式位置只输入 `@` 时请求补全，例如：

```cangjie
package sample.anno
@
public func fresh(): Int64 { return 1 }
```

或 `let b = @`。客户端收到 JSON-RPC `Internal error`。

**证据栈**：`AnalysisApiCangjieAnalysisFacade.pipelineCompletion` → 补全占位符插入后的解析在
`CangJieExpressionParsing.parseBinaryExpression` / `parsePrefixExpression` 处无限递归
（`java.lang.StackOverflowError`）。解析器属 `psi` 模块，LSP 侧可先加 `@` 上下文保护或跳过占位符替换。

**当前处置**：`AnalysisApiCangjieAnalysisFacade.completion` 入口检测光标位于 `@` 前缀 token（`isInsideAtPrefixedToken`）时直接返回空候选，
不再进入占位符替换/解析；用例 `completion at at sign answers without failing the request` 已转绿并摘除标签。
注解/宏候选本身仍不支持（返回空），待共享补全管线支持后再实现。

---

## D15 枚举项补全类别不是 EnumMember（P3，2026-12-25 发现） —— ✅ 已修复

**复现**：`enum Mode { | Fast | Slow }` 后，在 `Mode.` 处请求补全，候选 `Fast`/`Slow` 的 `kind` 曾为 `Text`；
通过实例变量 `m.`（`m: Mode`）请求时 `kind` 为 `Field`。

**期望**：枚举项候选映射为 `CompletionItemKind.EnumMember`。

**修复进展**：`LspCompletionItemKindProvider.symbolKindOf` 先看 `snapshot.symbolKind`：`ENUM_CONSTRUCTOR` 一律映射为
`EnumMember`（实例接收者路径的候选形状是 `MEMBER`，只有 `symbolKind` 仍标着枚举构造器）；同时补了
`CompletionItemKind.ENUM_ENTRY -> EnumMember`。`Mode.` 与 `mode.` 两条路径现在都返回 `EnumMember`，
两条用例均已转绿并摘除标签。

---

## 附：一个与本轮改动无关的既有抖动

`LspMacroFailureDiagnosticsIntegrationTest > unavailable executor keeps declarations and publishes dependency macro diagnostics`
在**全量**运行时偶发失败（单独运行稳定通过），报错是 raw CFIR 解析阶段抛
`CangJieIllegalArgumentExceptionWithAttachments: Error while resolving CfirFileImpl from RAW_CFIR to IMPLICIT_TYPES`。

- 复现：连续跑两次全量，第一次红、第二次绿；
- 单独跑该类：绿；
- 我未改动该用例与任何生产代码，判定为**跨用例共享静态状态导致的抖动**（同一 JVM 内多个临时工程共存）。
- 处置：不掩盖、不忽略，记录在此；跑全量若只多出这一条，重跑即可确认不是回归。

## 附：这些缺陷之外，本轮验证为「通过」的关键行为

真实语义（生产 facade）已验证：类型符号种类（interface/class/顶层 function）、注释与字符串里的 hover 为空、
code action 携带触发它的诊断且与请求范围重叠、多根工作区（两个 folder 无显式依赖）如实报 `unresolved import` 且不跨根乱跳、跨模块（`app`→`lib`）的依赖解析 / 跳转 / 反向引用、语法残缺文件仍能给出已完整声明的大纲、
`tabSize` 与 `insertSpaces` 真的影响格式化结果、`publishDiagnostics.version` 随文档版本推进、
「接受候选」整链（completion → executeCommand(applyCompletion) → applyEdit，且失效会话/变更版本会返回协议错误而不发编辑）、
引用结果按 `includeDeclaration` 增删声明、`semanticTokens/range` 与全量在范围内逐 token 一致、
codeAction 按请求范围收敛（接口声明处不返回类的修复）、inlayHint 按范围收敛、非 BMP 字符之后的增量编辑坐标正确（改完仍可解析、仍可跳转）、
格式化幂等（第二次为空编辑且仍能解析出符号）、`didClose` 发布空诊断清掉波浪线且后续请求不报协议错误、导航目标行、hover 文本、签名标签、符号层级（成员是子符号）、`documentSymbol.selectionRange ⊆ range`、token 覆盖源文本、格式化/重命名应用后文本、折叠结构、选择范围链（含多位置批量）、inlay 类型提示、诊断 push/pull 指向同一错误行、诊断增量刷新、pull 诊断即时性、CDoc resolve、inlay resolve 幂等、目录降级（无 multiModule 配置时）、watched files 新建/删除后的可见性端态。
