# P8 CJO 读取端编码与统一验证

## 2026-12-07 用户要求提交现有工作快照

当前按用户要求提交、推送已有未提交工作；整体开发目标保持暂停。
最新范围为跳过 CLI 行为实施/测试、继续 CI 收尾，产品重点为 IDE/LSP 的 CJO 消费。
以下 R55 结果只覆盖当时源码。之后的格式与生成器修订尚未统一复验，生成器第二批
格式修订仍需重新生成和最终检查；本次提交不声明这些 CI 项或整个 P8/70 项已完成。
本地临时草稿、缓存及大体积 JFR 留作本地资料，源码、测试和可复核验证记录进入提交。

用户后续明确当前以读取现有 CJO 为主。此批次先完成读取端缺陷修复及相关测试代码，
再统一编译、测试、改动行检查和最终审查；基础声明、类型和符号加载已有实现，
不作为待从头实现的新功能。完整 SOURCE 生成、规范化和写出不作为本读取批次前置。
原 P8 范围仍是
[原计划 P8](cjmp-framework-review-and-fix-plan-20260928.md) 的 H1–H14，
以及 [SOURCE 交付清单](cjmp-source-chain-delivery-20261116.md) 中明确归属
H1、H9、H10、H13 的读写、正文、身份与正式消费合同。
LSP 暂停，用户排除的后端不实施。

工作树为 `codex/pr20-source-dec03`，基线为
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`；包含之前接续的未提交修改。
主工作区 `main` 的其他修改不在本轮工作范围内。PR #20 保持 Draft。

## 编码清单

以下逐项核对实际生产代码。历史 `1/1` 和测试通过记录仅提供定位线索，
不能替代本轮代码审查；“待审”不是判定原功能尚未实现。

| ID | 必须满足的生产合同 | 本轮编码状态 |
| --- | --- | --- |
| H1 | 默认上界读写、真实 FullId 键、标准库身份；SOURCE/CJO 类型、声明、正文和引用闭包 | 读取实现与 WORK 修订已静态审查；写出闭包仍单独留账 |
| H2 | common part 只从显式配置路径加载，校验包名，成为 depends-on provider | 专用输入预加载、actual consumer 归属与诊断隔离已编码并静态 ACCEPT |
| H3 | 真实 CLI 输出位置、参数冲突与两阶段前端调用 | 审查当前实现与编码缺口 |
| H4 | common 方向诊断走统一工厂与 reporter，不保留 CLI 字符串旁路 | 已有共享 reporter；本读取批次统一复验 |
| H5 | features/options 门只作用于显式 common 输入 | 已去除库 session 全局门；读取事实按 actual consumer 计算 |
| H6 | 原计划登记版本的加载、输入与模式门统一接线；排除用户不实施的后端余额 | 普通格式门、消息和 normalized 选中路径校验已编码并静态 ACCEPT |
| H7 | debug/opt 由 CLI 映射，两个 parser 的 features 来自真实文件输入 | 读取设置已有真实接线；历史 schema 写侧版本余额不作本批次前置 |
| H8 | 加载门是 session 事实，由共享 checker 报告到实际消费入口 | 专用 preload 与 composite/LL/dangling 传播已编码并静态 ACCEPT |
| H9 | specific 输出使用合并视图，完整保存未遮蔽 common 声明及其内容、引用和 provenance | 读取工作集已静态 ACCEPT；完整重导出和写出验收仍留账 |
| H10 | identifierPos 使用共同定位策略，LightTree operator 名称保真 | 位置已有共享实现；已修 compiled operator 名称触发 AST 的旁路 |
| H11 | 二进制 source 与诊断位置由同一 owner 决定 | 已有共享读取 owner；本批次统一复验 |
| H12 | ModuleDataProvider 顺序由 builder 保证 | 当前 builder 与 provider 顺序已静态核实，无新增编码缺口 |
| H13 | 各 Position 独立按 pkgId、文件身份和来源解码 | 当前 resolver 与真实 module/snapshot 路由已静态核实；等待统一验证 |
| H14 | 生产路径移除调试探针 | 一方生产 Kotlin 扫描未发现原 PROBE-EXE；等待最终统一检查 |

## 当前已编码但尚未统一验证的修订

- classifier 与真实名义类体分层：类型别名保留自身阶段和检查，
  不安装类体 tower、继承列表或 override checker。
- scope、SOURCE/CJO、LL 和 Analysis API 的成员 owner 接口同步到真实类体父层。
- Analysis API 类型作用域的声明视图包装同一 CFIR scope；
  应用签名从 raw scope 符号构造，公开声明符号独立还原原声明身份。
- 函数与变量签名按 Kotlin 对应文件组织，共享 `SubstitutorBasedSignature`，
  `asSignature` 由正式 component 直接构造。该生产结构已通过独立审查，
  不视为整个 P8 编码或测试验收完成。
- `CjNamedFunction` 从正式 `name` 协议读取 operator 名称；
  `+/-` 的参数个数与 `[]` 的具名参数规则保持，compiled stub 不再为名称查询加载 AST。
- `CjoFormatVersionPolicy` 统一为 `checkFormatVersion`：Compilation 策略作用于
  普通与 common CJO；共享二进制 session 的实际 consumer 也检查普通包格式。
  features/options 检查继续只针对真实 depends-on common 输入。
- `CjoModuleVersion.toString()` 已修正为实际字段插值，版本诊断不再输出字面 dollar 名称。

## 已编码、尚未统一验收的包工作集生命周期

官方 `CjoManager.LoadPackageDecls → LoadRefs → SubstituteImportedTypeAliasTy` 在同一
loader 的声明、表达式和类型表上完成整包工作。接手实现的逐声明入口及后置 metadata
callback 在 `transactionDepth == 0` 时重复复制、冻结并清空工作表。
本轮已从共同 WORK 生命周期修复，未仅外包列表加载。

Kotlin `ValueWithPostCompute` 的中间态/完成后公开/失败恢复合同及包 member
deserializer 的复用提供框架依据。当前生产改造已静态审查，保留以下合同：

- 每个真实 context 在一次共同读取中仅建立一次工作集；实际 call depth 和每根
  `RootCompletion` 仍独立，保留 header/generic/constant/initializer 完成检查。
- 后置完成和 metadata 根按真实 registry/generation 排空至固定点；
  目录增长后重新执行真实验证，不能修改旧 proof 的代次冒充完成。
- 固定点后每包只冻结一次不可变图，依次发布所有包图、成功缓存和 metadata proof。
- 公开快照保持已发布状态；未冻结工作表不成为 `CompletedGraph`。
- 任一完成、冻结或发布失败均恢复旧图、generic 状态和缓存，并清理工作集；
  mode/module/snapshot、readonly region 与真实来源身份合同保留。

## 尚未取得完整结果的旧验证

- R46 的 Analysis API 类型作用域 2 项及 scope 接线 3 项已有通过记录。
  LL `SourcePostSemaDiagnosticsTest` 报出函数别名调用和宏注解失败，
  但进程已终止，缺少完整终态 XML；不能使用旧 XML 充当该轮完整结果。
- R47 未进入目标单测：读取 Kotlin 编译输出的 class 文件计算 MD5 时发生
  系统资源错误，Gradle 退出 1。这是构建基础设施失败，不能归为 alias 语义失败。
- 以上结果均不能授予本轮最终源码验收。按用户新顺序，全部编码完成后再统一验证。

## 编码完成后的统一验证合同

1. 对最终生产代码完成 Kotlin 框架与官方仓颉语义审查，处理全部拒绝项。
2. 在同一最终源码状态运行受影响模块编译与 CJO 读取矩阵：
   输入/版本、FullId/类型/注解、compiled stub、作用域/符号及位置诊断。
   完整 SOURCE 写出/重导出链单独留账，不作为本读取批次前置。
3. 同步验证 classifier/alias、继承/初始化、owned copy、LL 查询/重建、
   Analysis API 符号/应用签名/指针的受影响合同。
4. 保存该源码状态的日志、完整 JUnit、工具链和源码字节 SHA，
   不重复累加不同窗口的结果。
5. 按 H1–H14 原验收条件更新关闭状态，完成差异审查后提交并推送现有 PR。
   编码完成不等于 P8 验收通过，也不关闭原 70 项或 P10。

## R48 统一读取端验证

读取端生产与测试代码冻结后，Kotlin 框架、官方语义和 actual-consumer 输入审查均
静态 ACCEPT。统一命令由工作树 `.gradle/pr20-reader-unified-r48.ps1` 执行，
日志为 `.gradle/pr20-reader-unified-r48.log`。通过全局 Gradle queue 调用，
显式选择 SDK 1.1.3，限制 Gradle worker 数为 2，并使用 `--continue` 保证
AA 失败时仍执行可运行的 LL 项。该轮已结束，退出码 1，耗时 20 分 28 秒。
生产代码编译通过，但四个模块的测试编译失败；实际生成的 156 项中 16 项失败。
准确模块明细与原始日志、25 份本轮 XML 已归档至
[R48 证据](../validation/cjmp-resume-20261207/reader-r48/README.md)。

随后继续修复本轮真实失败：函数组预检查改为 File/名义类体/Extend 三个类型限定入口；
symbol 三层协变与 generator 的精确 owner 类型已经同步并完成 `generateTree`。
测试辅助已同步真实 owner；资源测试保留原公开 PSI 身份断言，并同时核验正式
`compilationElement` 与 `originalSource` 映射。

宏注解的实际 TypeRef 身份由 annotation transformer 传入解析配置，替代只支持 PSI 的父节点
判断；普通类型位置、子类型实参与普通 callable 注解不获得宏名豁免。
通用 CJO 格式查询不再为了判断源码包而构建消费 session 的文件；
实际源码包通过独立 common 输入操作传入首文件 features。
官方 `ASTLoaderCJMP.cpp` 的 `CollectFeaturesFromPackage` 取源码包首文件，
因此已移除旧包级 features 并集及其对库 session 的重注册旁路。
上述生产修订已取得 Kotlin 框架与官方语义的独立静态 ACCEPT。

R49 使用同一冻结源码运行两个明确的输入 profile：主矩阵使用 SDK 1.1.3，
固定 wire 状态的五个测试单独使用仓库 CJO fixture roots。
这保留原 root、字节内容、compiled PSI 与状态断言，不扩大生产 builtin roots。
R48 原矩阵不删失败项，新增 source common 诊断及受影响 provider 回归。
命令、开始时源码指纹与日志见
[R49 证据](../validation/cjmp-resume-20261207/reader-r49/README.md)。
R49 已结束：主矩阵 5 分 11 秒、固定状态 profile 32 秒，均退出 1；
`CfirTypeResolver` 的另一处 `notATypeDiagnostic` 调用遗漏新增上下文参数，
阻塞 resolve 编译。唯一新生成的 checker dispatch XML 为 3 项通过，其余不得计作通过。
源码前后指纹一致。全仓文档门的 223 条违规与历史报告逐项完全一致，本轮未新增违规。

遗漏的调用已补齐并通过改动行格式检查及独立静态审查。
后续统一脚本为 `.gradle/pr20-reader-unified.ps1 -readerRound r50`，
明确让每个测试任务重新执行，保留同源码双 profile 与逐窗口证据。
后续源码仍需 R50 统一验证，不能使用 R48/R49 的结果替代。

[R50](../validation/cjmp-resume-20261207/reader-r50/README.md) 已结束，源码前后指纹一致。
全部受影响生产代码编译通过；主矩阵 172 项中 4 失败，固定 wire 状态 5 项通过。
R48 的 LL 诊断/模块查询、资源 PSI 和固定状态失败均已通过。
本轮仍有两个模块的测试编译缺口，以及 operator/Application 和 LL/provider 的初始化失败；
文档门仍为原 223 条历史违规。

四个测试集成缺口已统一编码，并取得独立静态审查与相关改动行格式检查通过。
后续重跑 R51，不改变原测试输入或降低身份断言，不使用 R50 证明后续源码已通过。

[R51](../validation/cjmp-resume-20261207/reader-r51/README.md) 已结束，源码前后指纹一致：
主矩阵 285 项中 3 失败，固定状态 5 项通过；还有序列化测试编译的五处正式接口映射问题。
上述映射已修订；operator 测试输入同步到 reader 已完成的 canonical CFIR 层，
保留全部 8 个 case 与原归一化、参数、身份和禁止 AST 断言，不新增英文兼容映射。
修订经独立静态审查、相关改动行格式检查与 diff 检查，等待 R52 统一复验。

[R52](../validation/cjmp-resume-20261207/reader-r52/README.md) 已结束，编译通过；
主矩阵 550 项中 7 失败，固定状态 5 项通过，前后源码指纹一致。
3 项为完成态 metadata 查询创建空 WORK 的生产缺口；
3 项为重入观察点、缺版本输入及 named provider 装配；另 1 项 LL 为 Java heap space。
原断言及失败证据保留。

上述编码修订完成后，
[R53](../validation/cjmp-resume-20261207/reader-r53/README.md) 已结束。
补入原 H2/H4/H6/H11/H12/H8 漏选的现有读取验收，不以旧窄矩阵关闭 P8/70 项。
全部受影响生产和测试代码编译通过，主矩阵 568 项中 5 失败，固定状态 5 项通过；
源码前后指纹相同。空 WORK 容器替换失败已消除，剩余 3 项为同次读取的 Published 根
尚不能通过 prepared 查询复用，1 项为 AA note 原 PSI 身份，1 项仍为 LL Java heap space。
文档门仍为原 223 条历史违规。后续只修这些现有读取路径的缺口，不重做基础加载。

R53 后已修订同次读取的 Published 根复用、AA note 的公共原 PSI 恢复，以及首次实际 WORK
之后的测试捕获点。最终生产和测试差异均经独立审查 ACCEPT，相关改动行 KtLint 无违规。
[R54](../validation/cjmp-resume-20261207/reader-r54/README.md) 已结束：主矩阵 568 项、固定状态 5 项
全部通过，受影响生产和测试代码编译通过，源码前后指纹相同。总命令仅因原 223 条历史文档违规
退出 1；本轮文档报告与 R53 逐条差异为 0。LL 原 OOM 用例本轮通过，但 JFR 启用条件下的
一次通过不能证明已定位此前 OOM 因果链，因此在原 heap 下关闭 JFR 做 R55 统一复验。

[R55](../validation/cjmp-resume-20261207/reader-r55/README.md) 已结束：主矩阵 568 项、固定状态 5 项
全部通过，0 failures/errors/skips，受影响的生产和测试代码编译通过，源码前后指纹相同。
LL 原失败用例在无 JFR、原 512 MiB heap 下实际执行 46.367 秒并通过。
总命令仍仅因原 223 条历史文档违规退出 1，文档报告与 R54 逐条差异为 0。

当前功能编码与读取矩阵的失败已处理；尚不能提交完整读取批次：
全批次 HEAD 改动行 KtLint 扫描 246 个非生成文件发现继承修改中的格式违规，
CI 还会检查生成文件，必须集中完成格式收尾与最终差异审查。
最新三份生产与两份测试的局部格式通过不能替代该全批次门。
新增三阶段真实 CLI 写出/重导出测试仍属于 H3/H9 余额，保留工作树但不据读取矩阵登记通过。
backend 四份变更只是共享名义类体 API 适配，不计后端实施或测试验收。
