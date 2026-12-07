# PR #17 合并后的 CJMP 进度核对（2026-12-02）

## 2026-12-07 P8 读取端编码后统一验证

- 用户后续明确当前只推进读取现有 CJO。读取端缺陷修复和测试代码已统一完成并
  冻结，进入 R48 编译/读取验证；完整 SOURCE 生成和写出不是本批次前置。
  原 H1–H14 与写侧余额仍保留，不以读取批次关闭整个 P8。当前工作树仍为
  `codex/pr20-source-dec03`，HEAD 为 `e7653116bb1830145b3304aa4e799ea7fc4dfe32`，
  新修订尚未提交、推送。PR 保持 Draft，LSP 暂停，后端实施跳过。
- 已完成 classifier/真实类体分层及消费者接线；Analysis API scope 的应用签名与
  公开声明身份分离、签名文件/helper 归位、CJO WORK/收据/发布回滚、专用 common
  预加载和 actual-consumer 门均已独立静态 ACCEPT。整个 P8 未宣告验收通过。
- R46 的 LL 完整套件缺少终态结果；R47 在计算 Kotlin 编译输出 MD5 时遇到
  系统资源错误，未进入目标单测。旧通过数不能计为最新源码的统一验收。
- 原 70 项台账的观测基线仍为 2026-11-17，当前逐项重新核实。
  实际编码与验证清单见 [P8 收口记录](cjmp-p8-coding-closure-20261207.md)。
- R48 已结束：退出码 1，20 分 28 秒；生产源码编译通过，四个模块测试编译失败，
  本轮 156 项中 16 项失败。已保存
  [原始日志和本轮 XML](../validation/cjmp-resume-20261207/reader-r48/README.md)。
  alias 检查分派、生成 symbol owner、宏注解位置及格式查询触发源码构建的修订已编码，
  相关测试辅助和输入配置已同步；独立静态审查及相关改动行格式检查通过。
  [R49 统一验证](../validation/cjmp-resume-20261207/reader-r49/README.md) 已结束：
  另一处解析上下文漏传阻塞 resolve 编译，主矩阵与固定状态 profile 均退出 1；
  新 checker dispatch XML 3 项通过。漏传已补齐，后续统一重跑 R50。
  文档门 223 条违规与历史报告逐项一致，本轮未新增违规。
  不使用 R48/R49 或旧 XML 证明后续修订已通过。
- [R50](../validation/cjmp-resume-20261207/reader-r50/README.md) 生产代码编译通过，
  主矩阵 172 项中 4 失败，固定 wire 状态 5 项通过；R48 的 LL、资源及固定状态失败已通过。
  两个测试编译缺口和四个初始化失败已同步编码，等待 R51 统一复验；
  原输入、完整 classifier/alias 覆盖、已发布图身份断言与无 AST 检查保持。

## 2026-12-05 前向初始化与包级 def-use 图

- 新共享包图保持真实符号、独立根BFS、源码次序、同文件每def首G和跨文件首环；变量/赋值的纯lambda与参数/立即lambda按实际保存槽区分，内建/重载复合赋值沿正式运算事实处理。旧重复图与callable报告移出状态分析器，局部和实例确定赋值仍独立。
- 独立UNDEFINED_VARIABLE与GLOBAL_VAR_USED_BEFORE_INITIALIZATION工厂保留U/G语义，U/I/G消息以官方cjc1.1.3原文核证。两类初始化器共用按Native返回结果组合的表达式扫描，二元/调用首错不变成同名诊断过滤。
- 官方八组原输入的PSI/LightTree16/16、receiver28/28、checker4/4在R6集中窗口通过，0 failures/errors/skips，Gradle退出码0、5m29；parent36在R5独立通过。生成器统一输出工厂格式，再生成诊断声明，未手改生成类。KtLint497个PR Kotlin文件改动行0 findings。[原始JSON与各窗口JUnit](../validation/cjmp-resume-20261205/forward-initialization/README.md)。
- 原70项、P0–P10和SOURCE S0–S7继续OPEN；下一项为LL/Analysis API中包级诊断的元素查询与重建消费。PR保持Draft，LSP暂停、后端实施跳过。

## 2026-12-05 CJO 共同事务内 metadata 准备

- 活动SOURCE域先核验当前D权限，再读取实际已绑定身份；普通metadata根只在包工作真正排空后于同一WORK复用。header准备保留D/F/T、外部引用、参数/helper/accessor、词法context和FuncBody header生产，decoder请求映射独立构造。
- metadata目录代次随完成图提交/回滚，WORK与published proof均按代次检查；失配重新生成并实际准备单root。publication不补物化或给旧证据盖新代，替换proof失败恢复原条目。回滚开始先封锁并清空WORK。
- 回调保存所属包根的真实完成事实：已经完成根的联合晚失败仅撤销本轮成功记录，真实wire/constant/lambda失败仍保留失败归属。原FullId负例保持官方wire和失败注入，并核验撤销后同context真实重试的新符号与跨包身份。
- 前端集中88/88通过（parent36、receiver28、diagnostic24）。serialization R4完整602项中596通过、1旧FullId断言失败、5条件skip；lifecycle24/24与lambda/body14/14通过，修订后的FullId整类R5全部通过，Gradle退出码0、3m50。窗口不重复合并计数。KtLint489个PR Kotlin文件改动行0 findings，生成目录内容diff为0。[独立窗口与原始证据](../validation/cjmp-resume-20261205/metadata-work/README.md)。
- 本切片不关闭原70项、P0–P10或SOURCE S0–S7。下一活动项继续class初始化链、forward DAG及正式SOURCE消费余额；PR保持Draft，LSP暂停、后端实施跳过。

## 2026-12-05 统一诊断发布与调用来源

- 对照固定 Kotlin 的 CLI finally/reportByFile 路径，在 `compiler/frontend` 增加共享诊断报告器。每次调用的 collector、捕获来源和发布状态独立；调用者提供的 collector 仅聚合实际最终报告，不参与本轮判错或来源定位。
- PSI/LightTree 在逐文件 raw 构建完成后注册实际解析快照，注册先验证后提交；跨文件首字符 note 保留语法 anchor。普通语义诊断、提前发送的 binary 诊断和已经发送的 parser warning 在同一发布生命周期内按对象身份处理，错误中止也能输出完整诊断。
- R2 集中窗口生产和测试代码均编译通过，frontend 118项中115通过、3失败，CLI13项中12通过、1失败；父初始化36、receiver28、声明继承16、宏 warning12全部通过。新增诊断24项的两个失败是消息文字断言不符，CLI旧负例的失败是同时要求语义错误存在、消息流没有ERROR；保留原输入和工厂期望修订后，R3诊断24/24、CLI13/13全部通过，0 failures/errors/skips，Gradle退出码0、5m08。窗口不重复合并计数。
- 原 EmitJvm 输入经官方cjc1.1.3静态编译通过。测试补入标准库后，前端collector无诊断，实际失败是CHIR/JVM lowering的隐式父构造调用与返回类型处理；后端继续暂停，不把该项计为通过。生成目录内容diff仍为空，KtLint487个PR Kotlin文件改动行0 findings。[原始证据](../validation/cjmp-resume-20261205/diagnostic-reporting/README.md)。
- 后续活动项是共同WORK内相交metadata闭包的重复owning准备，保留真实D/T完成、selection权限与publication proof时序；之后继续class初始化链、forward DAG和正式SOURCE消费余额。原70项、P0–P10、SOURCE S0–S7保持OPEN；PR保持Draft，LSP暂停，后端实施跳过。

## 2026-12-05 SOURCE 元数据持有与共同发布

- 普通 header 的空 wire 注解复用共同 metadata 完成流程；内容请求执行时才创建 selection，热查询只保存实际完成对象证明。完整 D/T metadata barrier 在 proof 登记前完成，type-first 不选择正文、默认值或注解内容。
- 包目录、请求投影与 CFIR 身份快照采用持久存储，保留每个 root 的精确键域、原顺序和旧图身份。共同 publication 失败撤销本轮 proof、Header/Ready、anonymous 与 provider 新增成功缓存，热缓存读取仍在同一 coordinator 锁内。
- SOURCE 非 PSI 格式输入使用实际 parsing snapshot 文本并核验代际；receiver harness 使用平台 LF 输入域。架构扫描在进入 build 等原排除目录前剪枝，没有修改生成类或原 CJ fixture/native 期望。
- 集中 R4 验证：serialization 595 项、0 failures/errors、5 conditional skips；completion 174/174；frontend 完整 403 项、402 passed、1 failure，receiver 28/28 与两阶段 93/93 通过，原 512 MB worker 堆没有 heap 异常。KtLint 477 个 PR Kotlin 文件改动行、0 findings，暂存 diff 检查通过，生成目录内容 diff 为空。[证据](../validation/cjmp-resume-20261204/source-metadata/README.md)保留各独立窗口与相关原始 JUnit。
- 剩余 `EmitJvmExecutionTest.compiledProgramExecutesClassMethodAndWhileLoop` 在诊断收集器检查处失败，消息收集器为空；真实诊断尚待定位，不能仅凭测试名归因于后端。下一项先定位该编译诊断，再继续 class 初始化链、forward DAG 与正式 SOURCE 消费余额。SOURCE S0–S7、P0–P10 和原 70 项保持 OPEN；PR 保持 Draft，LSP 暂停、后端实施跳过。

## 2026-12-04 宏 token 补全位置准入

- `6683b2b08` 为全部九个 CompletionSection 增加显式位置契约，调度与直接执行在 Analysis/索引前共用准入；[]、() 和不完整 token 输入优先于 fragment/comment，真实无括号声明 AST 保持正常分类。
- 串行/并行执行器入口与完成通知前均检查取消；无 Analysis 的回归覆盖全区段、BASIC/SMART 服务、分类期间取消和空区段/最后批次取消。完整 completion R2 为174/174，0 failures/errors/skips，5m16s；KtLint459文件、0findings。[原始证据](../validation/cjmp-resume-20261204/macro-token-completion/README.md)保留R1四个失败及R2相关JUnit，不合并重复窗口。
- 生成目录内容diff为空，没有手改TestGenerated。下一项处理db2c CI在CjoSourceContentRequest.validateSourceAncestry.lexical处的Java heap space，核查普通header内容工作与metadata依赖闭包的持有路径；不以宏补全绿关闭SOURCE/70项。PR保持Draft，LSP暂停、后端实施跳过。

## 2026-12-04 literal 实际类型完成与 CLI 接入

- `f07ab4fe7` 在完整 literal/tuple 消费时先确定实际类型再完成 DFA；待目标的 numeric/容器保留推断，BODY/图复用排除嵌套 Ideal，SOURCE strict 未放宽。
- 显式 SDK 1.1.3 下 frontend 93 原始两阶段用例 +2 新类型/DFA lifecycle 共95/95；此前 resolve35、SOURCE/primitive35、LL25、AA40独立通过，1条件skip，窗口不重复合并。22 numeric 实际类型与窄 tuple 验证通过。
- `2a5139bd50cd89ef2675dc95b536cbfa4a040778` CLI harness 复用真实 SAVE_CJO 管线、读取 invocation 配置；14/14通过，后端JNI两例未执行。KtLint439文件、0findings。[原始证据](../validation/cjmp-resume-20261204/literal-cli-consumption/README.md)。
- 下一项 macro token completion guard 及前端 CI 实际矩阵；完整 class/forward DAG/70项余额不变，PR保持Draft。

## 2026-12-04 PSI 原始诊断与声明契约

- `98820b2837ea53a7a28d5ab676b2a40bd32179d3` 保留 raw hints，规范 native 范围独立；修正官方文案保真、普通接口返回类型、宏成员/构造器发现和实体载体/发布范围比较。
- common R1 96 passed、PSI R2 全模块 897 passed，0 failures/errors/skips；R1→R2 common 未变，不重复计执行数。KtLint 435 文件、0 findings。[原始证据](../validation/cjmp-resume-20261204/psi-native-contract/README.md)。
- 新 CI 已确认基线 SDK 1.1.3 安装，原 Macro SDK/core 缺失组消失。下一项修 SOURCE initializer 的 IdealInt/tuple 类型完成，之后继续 CLI 与 completion 接入；70 项余额不变，PR 保持 Draft。

## 2026-12-04 S2 全局初始化器图与实际读取证明

- `8ca241e52784c31cbab73428c2974e126bdeaad8` 完成非局部 VariableInitializer owner 图、图内真实 binding transfer、全局初始化证明与物理 ownedInitializer keeper。局部图引用为 null，保留实际宿主图；没有手改生成类。
- R3 五模块统一验证 181 passed、0 failures/errors/skips，改动行 KtLint 431 文件、0 findings。官方 cjc 1.1.3 静态编译及实际运行证明 seed 只输出一次。
- `a8c9f5952` 为默认前端/middleware CI 提供清单基线 SDK，测试筛选/SDK 矩阵/后端配置未改；actionlint 与清单脚本校验通过，远端执行仍待证据。
- [原始证据](../validation/cjmp-resume-20261204/s2-global-initializers/README.md)。下一项处理 9 个 PSI CI 差异；class 初始化链、forward DAG、70 项/完整 SOURCE 余额继续开放。PR #20 保持 Draft，LSP 暂停、后端实施跳过。

## 2026-12-04 S2 初始化器与位置消费

- 实现提交 `c5692b23118f92bbf2e51b4c5c0514f3fed32c78`：变量 initializer 的 owned 分析义务、真实字段图、partial 节点前缀、字段冷查询、位置完成值、BODY 发布事务和初始化依赖符号重绑。
- R5 tree/双 parser initializer/SOURCE canonical 实际 68 passed、0 failures/errors/skips；此前 R4 的 LL 29、AA 四模式 32、resolve 8 独立通过，不与 R5 重复合并计数。改动行 KtLint 427 文件、0 findings。
- [原始证据](../validation/cjmp-resume-20261204/s2-owned-context/README.md) 保留失败窗口、JUnit、官方 cjc 1.1.3 静态编译与文件 SHA。生成类只通过生成任务更新，并修正共享 testData 输入依赖。
- 下一项继续非局部 PatternVariable 独立 initializer CFG 和图内实际初始化 transfer；完整 S2/70 项余额不变，PR #20 保持 Draft，LSP 暂停、后端实施跳过。

## 结论与基线

- 本记录以远端 main 的合并提交 51d08b6d30c4471b50daac1a56aac79049bad6b9 为基线；本次通过 `git ls-remote` 确认它仍是最新 `origin/main`。PR #17 已合并。
- 原计划范围为原 70 项及 P0–P10 的前端部分，**总体包含 LSP，跳过后端工作**。按用户最新指令，当前先暂停 LSP、优先推进前端/SOURCE；这只是实施顺序调整，不从总目标删除 LSP。H6 混合项只保留前端加载、CLI、模式和版本门；被用户排除的后端余额继续保留在原分母，不计为完成。
- PR 分支为 `codex/cjmp-post-pr17-followup-20261202`，保持 Draft/Open。2026-12-03 本地接手工作在 `codex/pr20-source-dec03`，scheduler 受测实现提交为 `e88f2338b9648ffcd0a6a2bc14f13e49631efc33`，基线为远端 `106c353c9c95f9d3324b1c6c53885ed1af09ec03`。PR #21 已 Closed、未合并。最近一次 LSP 受测源码 SHA 是 `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652`。
- 原 70 项的当前证据账：**0/70 已按当前 item-key 与完整验收门确认关闭；17 项仍明确未完成；53 项仍待当前 main/R41/R42 与原 testcase-key 复验**。历史模块通过数不替代逐项证据；本轮 S2/S3 局部切片测试不改变这三个计数。
- 机器台账本身的观测时间为 2026-11-17。该台账把每项状态标为“历史实现闭环、需要当前门禁复验”或“前端余额/完整验收未闭”，不是本轮完成证明。未找到对应当前 item-key 证据的条目继续标为“待核实”。

## 原 70 项逐项状态

历史分数只用于说明旧账，不是当前完成证据。当前模块级结果见下方“现有测试证据”；不能据此关闭没有逐项 testcase-key 的条目。

| ID | 原计划问题 | 历史分子/分母 | 当前核实状态 | 下一步 |
| --- | --- | ---: | --- | --- |
| A1 | 配对阶段排在 IMPLICIT_TYPES 之后 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| A2 | 读取配对存储时不先推进阶段，并依赖反向查表 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| A3 | 同名组被整组重跑，失配记录不幂等（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| B1 | 反序列化把 FROM_COMMON_PART 当成 common | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| C1 | specific 类的成员 scope 不含 common 成员 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| C2 | 泛型实例化检查器在 checker 内部自建 common 投影 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| C3 | 跨 session 成员重载冲突按 fixture 形状打补丁 | 0/1 | 未完成（前端余额或完整验收未闭） | 补完跨 session 冲突/遮蔽实现并按原正负例验收。 |
| C4 | 遮蔽只在调用解析里做后置过滤，且判据有三套 | 2/3 | 未完成（前端余额或完整验收未闭） | 补完跨 session 冲突/遮蔽实现并按原正负例验收。 |
| C5 | 默认值读穿只接到了调用解析 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D1 | owner 组的泛型视图用错了 receiver，靠补回原始声明来修补 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D2 | 早退守卫按 fixture 形状添加，掩盖了补签名绕过 CJMP 遮蔽 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D3 | 接口 default peer 判定必须使用有方向的 owner/peer 关系 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D4 | 两段式测试的期望被翻转 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D5 | scope 按实例化后的签名判定实现关系，`memberOwnerExtend` 只在 owner 模式下修补（中） | 2/3 | 未完成（前端余额或完整验收未闭） | 按实例化签名和 owner/peer 关系复验完整矩阵。 |
| D6 | 内建目标（CPointer）路径新增的可见性过滤丢掉了 owner 自己的 private（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D7 | 跨包的 EXTEND_CHECK_SEQUENCE_CANNOT_DECIDE 挂在实例化检查器上（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D8 | CJO owner 的可见性用手写规则近似（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| D9 | 共享 scope 带了只为一个检查器服务的专用开关（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E1 | 抽象类成员检查的条件与官方不一致 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E2 | 注解匹配是单向的，漏掉 nominal，排除表取自 origin/main | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E3 | 超类型只比较个数 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E4 | 修饰符冲突表不区分作用域，还在 extend 处打了补丁 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E5 | common let 的不可变赋值被拆成一个独立检查器（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E6 | PARSE_SPECIFIC_MEMBER_MUST_HAVE_IMPLEMENTATION 缺少 SPECIFIC 豁免（中） | 1/2 | 未完成（前端余额或完整验收未闭） | 按官方 checker/映射/诊断顺序补余额并跑原检查器矩阵。 |
| E7 | COMMON_SPECIFIC_ANNOTATION_NOT_ALLOWED 的禁止集不是官方的，另有跨检查器抑制（中） | 2/3 | 未完成（前端余额或完整验收未闭） | 按官方 checker/映射/诊断顺序补余额并跑原检查器矩阵。 |
| E8 | 泛型约束比较没有用上存储里的外层类型参数映射（中） | 1/2 | 未完成（前端余额或完整验收未闭） | 按官方 checker/映射/诊断顺序补余额并跑原检查器矩阵。 |
| E9 | `CfirCommonSpecificExtendChecker` 按名字判重（中） | 1/2 | 未完成（前端余额或完整验收未闭） | 按官方 checker/映射/诊断顺序补余额并跑原检查器矩阵。 |
| E10 | 遗留的启发式判断与死代码（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E11 | property 的 mut 不一致被报成修饰符诊断（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E12 | K2 结构偏离：AbstractCjmpChecker 与 MppCheckerKind 都没有落地（中） | 2/3 | 未完成（前端余额或完整验收未闭） | 按官方 checker/映射/诊断顺序补余额并跑原检查器矩阵。 |
| E13 | 隐式 abstract 的例外只覆盖函数，同一规则在三处各写一份（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| E14 | 检查器的零散问题（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F1 | 形参类型等价用手写的结构比较，最后退回 `==` | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F2 | 模式变量走一条绕开共享 first-fit 的专用路径 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F3 | enum 构造器配对绕开共享 matcher（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F4 | 模块同一性按名字判定，DAG 只做了传递过滤（低） | 1/2 | 未完成（前端余额或完整验收未闭） | 以模块身份和完整 dependsOn DAG 复验，不按名字判同一。 |
| F5 | nominal 泛型参数个数的规则比官方判据宽（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F6 | 外围容器有四个来源，含 ThreadLocal 和一条绕开不变量的死路径（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F7 | 种类判别用字符串并带兜底；MISSING_BODY 与第二次绑定的判定顺序和官方相反（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| F8 | 配对存储没有区分读接口和写接口（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G1 | 生产 LL 会话拿不到 CJMP 模式和 dependsOn 关系 | 1/3 | 未完成（前端余额或完整验收未闭） | 从真实 source module/production LL 入口验 mode、dependsOn 与 TYPES 配置。 |
| G2 | 门关闭时不推进阶段，BODY_RESOLVE 的前置阶段随 session 变化（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G3 | "按文件真实归属找模块"只修了测试 provider（中） | 1/2（历史分数） | 未完成（LSP ownership 定向 2/2，但完整 G3 生命周期门未闭） | LSP 未登记源码回退已按真实 contentScope 筛选 owner，use-site 仅参与实际候选消歧；`AnalysisApiLspModuleOwnershipTest` 在 SHA `800343b7` 为 2/2。原计划还要求 LL/Analysis API/standalone/LSP 生命周期、phase-lock、重建/取消/失效及 source/CJO 对照，故 G3 保持 OPEN。此前排除必要编译依赖的尝试失败于前端编译；见 [G3 历史验证记录](../validation/cjmp-resume-20261202/lsp-targeted-a615939c1/README.md) 和 [本次 LSP 测试日志](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/rerun-800343b7/test.log)。 |
| G4 | LL extend provider 合并漏掉了常规源码依赖（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G5 | LL 的 TYPES 阶段容器配置是手抄的副本（中） | 1/2 | 未完成（前端余额或完整验收未闭） | 从真实 source module/production LL 入口验 mode、dependsOn 与 TYPES 配置。 |
| G6 | 多 common 模块的 first-fit 固化了 v1.1.3 不支持的语义（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G7 | `isReanalyzableContainer` 照搬 Kotlin，推断返回类型下会保留过期的签名和配对（中，既有问题被本批放大） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G8 | 覆写测试调换了求值顺序（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| G9 | LL 按包枚举文件时借用了 facade 的契约（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H1 | `_CNat3AnyE` 硬编码：为了让合成的默认上界能往返而打的点补丁 | 1/1 | 未完成（前端余额或完整验收未闭） | 接入 SOURCE/CJO 正式产物、FullId/Position/版本消费闭包。 |
| H2 | common part 按"父目录 + 包名搜索"加载，而不是按显式路径 | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H3 | CLI 路径下的 common 编译不产出 CJO（原审查问题，2026-10-13 已闭环） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H4 | `CjmpDeserializedCommonSideReporter` 是 CLI 层的字符串旁路（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H5 | features/options 门按内容启发式决定作用对象（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H6 | 加载门、CLI 形态和模式判据只实现了 origin/main 的行为，没有语言版本门禁（中） | 6/7 | 未完成（前端余额或完整验收未闭） | 接入 SOURCE/CJO 正式产物、FullId/Position/版本消费闭包。 |
| H7 | 门的比对输入：options 只有测试能设，LightTree 下 features 恒为空（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H8 | 加载门诊断只在 CLI 中外显（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H9 | specific 编译写出的 CJO 不包含 common part 的声明（中） | 1/1 | 未完成（前端余额或完整验收未闭） | 接入 SOURCE/CJO 正式产物、FullId/Position/版本消费闭包。 |
| H10 | identifierPos 另起了一套定位（低） | 1/1 | 未完成（前端余额或完整验收未闭） | 接入 SOURCE/CJO 正式产物、FullId/Position/版本消费闭包。 |
| H11 | CJO 位置到诊断位置没有统一的 owner（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H12 | 排序修补放错了层（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| H13 | `recordCjoDeclarationPosition` 忽略了 `Position.pkgId`（低） | 1/1 | 未完成（前端余额或完整验收未闭） | 接入 SOURCE/CJO 正式产物、FullId/Position/版本消费闭包。 |
| H14 | 生产路径里残留了调试探针（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I1 | 推断返回类型时的错误过滤只看根类型（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I2 | 歧义包限定符靠回滚错误引用来触发重新解析（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I3 | `CfirTypeResolver` 里按 `CjBinarySourceElement` 分出的分支只有单测能走到（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I4 | import binding 按 session 存储，LL 需要为外部 session 的文件补录（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I5 | `coneTypeSafe` 为一个从未被构造的节点加了分支（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| I6 | 测试辅助的阶段顺序与生产相反（低） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |
| J1 | `runCatching` 静默兜底（中） | 1/1 | 待核实（历史实现记录要求当前门禁复验） | 核对原计划红测/consumer/版本条件；在当前 SHA 重跑并与 main/R41/R42 testcase-key 对照。 |

## P0–P10 阶段状态

P1–P10 的条目归属与余额来自原前端子集台账；P0/P10 的前端收口条件来自该台账实施顺序。只要旧失败、跨版本、真实 consumer 或逐 key 对照未闭，阶段不记完成。

| 阶段 | 当前状态 | 证据/余额 | 下一步 |
| --- | --- | --- | --- |
| P0 | 待核实，收口门未关闭 | 前端子集账要求固定 Kotlin/官方合同、PSI 与 LightTree、source/ordinary/common/depends-on、版本矩阵及无新增失败的 testcase-key 对照；当前没有此完整交付。 | 建立同一受测 SHA 的端到端矩阵与 testcase-key ledger。 |
| P1 | 部分开放，其余待核实 | A1–A3、J1 与 F/I 相关项在机器账中仍要求当前门禁复验；F4 是明确未闭项。 | 先核对匹配、模块/DAG、类型等价和不变量用例，再复验历史项。 |
| P2 | 待核实 | B1 历史实现记录为 1/1，但当前门禁仍待复验。 | 在当前 SHA 对照 common/source-qualification 原用例。 |
| P3 | 未完成 | C3、C4 是明确余额；C1/C2/C5 仍需当前门禁复验。 | 补跨 session 成员冲突和统一遮蔽判据的原矩阵。 |
| P4 | 未完成 | D5 明确开放；D1–D4、D6–D9 仍需当前门禁复验。 | 用实例化签名及 owner/peer 关系跑声明级继承矩阵。 |
| P5 | 未完成 | F4 明确开放；F1–F3、F5–F8 仍需当前门禁复验。 | 对照模块身份、DAG 与共享 matcher 全部正负例。 |
| P6 | 未完成 | E6–E9、E12 明确开放；E1–E5、E10–E11、E13–E14 仍需当前门禁复验。 | 按官方检查顺序、映射和诊断合同逐项补测。 |
| P7 | 未完成 | G1、G3、G5 明确开放；G2、G4、G6–G9 仍需当前门禁复验。 | 使用真实模块和 production LL 入口验证模式、dependsOn 与 TYPES 配置。 |
| P8 | 未完成 | H1、H9、H10、H13 的前端产物开放；H6 前端版本门也待完整矩阵。SOURCE S4–S6 与 FullId/Position 正式消费仍未关闭。 | 完成 SOURCE→CJO→普通/common/depends-on 正式消费以及 FullId、Position、位置 owner 验收。 |
| P9 | 待核实 | I1–I6 的历史实现记录都要求当前门禁复验。 | 当前 SHA 重跑 resolve/import/type-use 原矩阵并核对 testcase keys。 |
| P10 | 待核实，最终门未关闭 | J1 历史实现项待复验；整体还缺 P0/P10 完整前端门、49 版本范围与 v10 逐 key 比较。 | 完成其余模块/API/IDE/document 前端检查及最终版本/key 账；后端不纳入。 |

## SOURCE S0–S7 交付清单

| 阶段 | 当前状态 | 已有证据 | 未完成/下一步 |
| --- | --- | --- | --- |
| S0 | 已限定验收，非整条交付关闭 | 旧 SOURCE payload/providers 同代测试 36/36（源清单记载的 SHA/输入）；之后的 providers 65/65 属另一组 R42-c snapshot 覆盖。 | 只在 S1/S3 出现有证据的阻塞字段时扩充；不把 providers 局部绿当作 SOURCE 全链通过。 |
| S1 | OPEN | 生产入口 `cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/DefaultParameterFunctions.kt` 已调用 `deepCopyOwnedGraphs`；历史 default/helper 生命周期 14/14、原负例 2/2（2026-11-17），见 [S1 交接](cjmp-source-helper-lifecycle-20261117.md)。这些是历史局部证据，不是当前 SHA 关闭证明；S1 仍 OPEN。 | 按当前 R6 合同核对 binding 前 helper 所有权/重绑定及正式 provider、TYPES、STATUS、BODY、LL 与 SOURCE14 路径；当前 SHA 全门未验证前保持 OPEN。 |
| S2 | OPEN | 历史 SHA `898090eed` 的复制类为 28/28，PSI/LightTree helper 定向用例 SHA `5750226d` 为 2/2；`e82e77a5` 的旧测试布局为 29/29。隔离后的测试在 SHA `a0f37eac63b218c43d66417b11843f9e4faa5fc4` 以 tree 31/31 + resolve guard 1/1 通过，0 失败/错误/跳过；原始日志、XML、环境和逐 SHA 失败记录见[证据目录](../validation/cjmp-resume-20261202/s2-isolated-copy-98c2fe5a/README.md)。新增 coalescing result publication / fresh PCLA probe 在 SHA `c6655f656d9e60702b1b48e29cedd5c41ba24120` 定向测试 7/7；保留 PCLA pending candidate 并验证 owner CFG，详见[本轮证据](../validation/cjmp-resume-20261202/s2-coalescing-c6655f65/README.md)。同一切片在最终代码 SHA `bb4e553f3dac00056e4dd4b80e10ef0ed91c6015` 以 full JDK 重跑 7/7，见[最终 SHA 证据](../validation/cjmp-resume-20261202/s2-coalescing-final-bb4e553/README.md)。新增 `CfirPatternBindingVariable.ownedInitializer` 物理拥有边与 whole-value 派生 view 覆盖，在 SHA `468ff3cc899ca7dc30d33566a2601771a6247de8` 定向测试 1/1；命令、JUnit XML、日志、环境与 SHA-256 见[本轮证据](../validation/cjmp-resume-20261202/s2-owned-initializer-468ff3cc/README.md)。这些局部测试不覆盖 parser-driven lambda e2e。完整 S2 仍有 owned 字段/递归图、重绑定、分析就绪与生产接线余额。 tuple pattern 两个 binding 的递归 owned edge 与 symbol/owner 重绑定在 SHA `019dd329fbe69404c09b94e978f9cf21d2c4ec94` 定向测试 1/1（0 失败/错误/跳过）；完整日志、JUnit、环境及 checksum 见[验证目录](../validation/cjmp-resume-20261202/s2-tuple-pattern-019dd329f/README.md)。Cangjie semantics 与 test semantics 子代理 ACCEPT；用例扩充覆盖，没有证明生产 copier 有缺陷。 | S2 仍 OPEN：owned 字段/递归图、重绑定、分析就绪与生产接线尚未收齐。最近一次局部通过不替代 parser-driven lambda、readiness 或正式 consumer 门。当前活动指针已移至 SOURCE S3 String ForIn（head `31f98e6223c9de24bfce71457d7e6002e51c758c`，PSI/LightTree 定向 2/2）；S2 后续仍回到 readiness/owned graph。 |
| S3 | OPEN | SHA `fce648c5` 的 `is/as Nothing` 为 4 passed、1 alias-only skip；SHA `87b76f14` 的 closed integer `..=` DIRECT ForIn 为 4 passed、1 alias-only skip；SHA `1409c19db8bae44c8a2308adaa5765417a233768` 的 open array range slice 在 PSI/LightTree canonical SOURCE export 为 2/2 passed；SHA `29221c8c3e67c5c136c3b6f28d5aacf101bc3dc1` 的 signed descending unit-step `ForIn` 为 2/2 passed；SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 的 `Perform` 规范调用为 2/2 passed；SHA `31f98e6223c9de24bfce71457d7e6002e51c758c` 的 direct String `ForIn` PSI/LightTree 为 2/2 passed；SHA `0743998a0a53cfc911b999320df8ccd63a0f8573` 的 no-scheduler Spawn actual `FuncArg` type 与 synthetic task owner 为 2/2 passed。完整 Spawn 证据和逐 SHA 失败记录见[证据目录](../validation/cjmp-resume-20261202/s3-spawn-nearest-owner-0743998a0/README.md)。Nothing、inclusive ForIn 的 alias-only runner 各跳过 1 项；其它所列 PSI/LightTree 切片均无失败/错误/跳过。`perf.cj` 是 test-only `stdx.effect` structural stand-in；Spawn 夹具无显式 scheduler。所有条目都只是局部结构/行为证据。 | S3 仍 OPEN：30 节点 native canonical 图、Return/Nothing 与 compound/ForIn/pattern/array/pointer/spawn/effect 完整矩阵、SOURCE14、CJO 与正式 consumer 仍缺；Spawn 的 explicit scheduler 未验证。下一步继续 S3 的其他 canonical 节点/consumer，之后回到 S2 readiness。 |
| S4 | OPEN | cfir-serialization 与 SOURCE consumer 局部窗口已通过，未覆盖完整 SOURCE14 的所有非零正文/表/边/闭包。 | 统一 CJO 图 encoder，完成 d/e/t 池、reserve/fill、snapshot、FullId 和 Position 的真实写入验收。 |
| S5 | OPEN | 现有 CJO 读侧与部分正式消费测试不覆盖完整 SOURCE materialization。 | 按正式 loader 完成壳/owner/body/type/回边填充及身份/来源快照隔离。 |
| S6 | OPEN | PSI/LightTree SOURCE→CJO→正式 consumer 定向组 31/31（见下方报告）；该组不是完整 SOURCE14 + 全消费闭包。 | 通过正常 frontend/CLI/LL 路径完成普通、common、depends-on、source/default/body/Library 组合。 |
| S7 | OPEN | 原 70 项/P0–P10、跨版本与全部模块验收未关闭。 | 逐 ID、版本、模块和 testcase-key 完成最终审计；不得把局部通过当作整项关闭。 |

## 当前可复用的测试证据

以下是仓库交接中有完整环境与日志索引的历史本机结果，均不是本轮重跑。执行环境为 Linux、Temurin JDK 21.0.13.1+2-LTS、Gradle 9.4.0、Cangjie SDK 1.1.0 cjnative。注意 JDK 17 是项目工具链设置，不等同于这些日志的 Gradle launcher JDK。

| 用例 | 实际结果 | 证据 |
| --- | --- | --- |
| :cfir:cfir-serialization:test | SHA 01935b415a2872035ea2048eee67ce0c9d5b48ef：584 项，578 通过、6 assumption skip、0 失败/错误；R41 原断言及完整 Position/flow 类实际有测试覆盖。 | [日志与 XML 索引](../validation/pr17-resume/cfir-serialization-current-01935b-20261201/README.md) |
| PSI/LightTree SOURCE→CJO→正式 consumer | 同一交接 SHA 周边的定向组 31/31：PSI 7、LightTree 7、unexported-signature 2、StoredMember consumer 15。 | [日志与 XML 索引](../validation/pr17-resume/source-cjo-current-01935b-20261201/README.md) |
| R42-c providers snapshot | CfirExportAnalysisInputSnapshotTest 65/65。 | [日志与 XML 索引](../validation/pr17-resume/providers-current-01935b-20261201/README.md) |
| 完整前端模块（排除后端入口） | :compiler:frontend:test 395 项，394 通过、1 个 Windows 长路径 assumption skip、0 失败/错误；排除了 EmitJvmExecutionTest、ChirJvmCodegenPipelinePhaseTest 和 CHIR/JVM-codegen 任务路径。 | [日志与 XML 索引](../validation/pr17-resume/frontend-full-filtered-01935b-20261201/README.md) |
| Core Definition/Position 验收门 | 设计门列出的 Position/FullId/来源授权/冻结发布条件仍需独立按新代码 SHA 核实；门报告不可当作通过。 | [设计门与拒绝条件](../validation/pr17-resume/core-definition-design-gate-20261201.md) |

## PR #17 CI 线索的分类

- PR #17 的 run [46811374470](https://github.com/lin-qingying/cangjie/actions/runs/46811374470) 是合并前 test ref 34a679c7805cbd07cc9fdfa3a03463890c12beb2，基于当时 base 200142275d824efcb4d24f5f835e0376b0a357ad；它不是本次已确认的最新 main 基线。
- 该 run 的 prepare_flatc 成功，consumer job 的 “Extract and verify flatc binary” 也成功；但 Gradle 后续仍以 :flatbuffers-gen:locateFlatc FAILED 结束，并报告 configured path .../flatbuffers-gen/build/flatc/flatc 不存在。多个前端测试 job 和 CJO SDK job复现同一文件缺失，因此当前将其归为 **CI 文件准备/任务输入基础设施失败**，不是已确认的前端源码失败。部分模块测试任务与此并发运行，需读 JUnit artifact 后再判断是否另有测试失败。
- run 中还出现 actions/checkout post-cleanup 对 .scratch/sites/cangjie-compiler-site “No url found for submodule path”的警告；它不是 Gradle测试断言。
- PR #17 旧 run 中 ktlint、CodeQL 为红，Qodana 和 commit-message 为绿；这些不属于已确认的必需门禁，ktlint 历史局部检查有 764 项格式发现。PR #20 的最新状态见下节，旧状态不替代新 run。
- 后续处理顺序：检查新 PR 的 prepare_flatc、SDK discovery 和 Gradle实际输入路径；若 flatc 仍失败，单独归档基础设施失败并继续可运行的定向验证，不把 CI 红色状态直接记作源代码缺陷。

## PR #20 首轮 main-tests 复核（run #285）

- 运行：[main-tests #285 / run 46818277982](https://github.com/lin-qingying/cangjie/actions/runs/46818277982)。PR head 为 `b6e14d211bc301ff80779ab5c6114b0a3bcffdd2`，基线是已合并的 main `51d08b6d30c4471b50daac1a56aac79049bad6b9`；Actions 实际测试的临时 merge SHA 为 `8693ce6494bdfdf9e5b3edbdcef63ddf8a38bf1c`。后续读取时，两个仍在运行的 pinned SDK job 已标记为 cancelled；它们不计为通过或失败。
- 环境记录：GitHub Actions Temurin JDK `21.0.13+2`。frontend-analysis/support/syntax 运行的是不含 SDK 依赖用例的域测试；CJO binary SDK 兼容 job 选择 SDK `1.2.1` 与 `1.0.0`。该 run 没有在本地执行，也没有新的 Cangjie SDK 本地版本记录。
- `prepare_flatc` job [143245305564](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245305564) 成功，前端 consumer job 的 “Extract and verify flatc binary” 步骤也成功；随后 Gradle 在 frontend-analysis [143245938655](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938655)、frontend-support [143245938719](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938719)、frontend-syntax [143245938725](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938725) 均在 `:flatbuffers-gen:locateFlatc` 失败：配置文件 `flatbuffers-gen/build/flatc/flatc` 不存在。同一错误也出现在 CJO binary SDK `1.2.1` [job 143246785401](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143246785401) 和 `1.0.0` [job 143246785408](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143246785408)。这是最新 main 上复现的 CI 文件准备/任务输入故障；这些 job 没有给出可归因于源码的断言失败证据。
- 可复核日志与工件：[frontend-analysis job log](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938655)、[frontend-support job log](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938719)、[frontend-syntax job log](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/job/143245938725)、[analysis JUnit artifact 15575355342](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/artifacts/15575355342)、[support JUnit artifact 15574238973](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/artifacts/15574238973)、[flatc producer artifact 15573448807](https://github.com/lin-qingying/cangjie/actions/runs/46818277982/artifacts/15573448807)。工件已由 CI 保存；JUnit XML 尚未审阅，须在可读工作区检查，判断并发任务是否另有测试结果。
- 同一 PR head 的 ktlint 与 commit-message 检查通过；CodeQL 失败，Qodana 当时仍在运行。除非仓库另有必需门禁约定，这些静态检查状态本身不关闭或阻止本计划。自动触发的 backend 与 macro-lsp job 均不在本轮审查范围，按用户约束未检查、未计入前端状态。

## PR #20 最新 Draft head 的追加复核（run #287；记录时仍在运行）

- 运行：[main-tests #287 / run 46819762940](https://github.com/lin-qingying/cangjie/actions/runs/46819762940)。PR head 为 `62d8826bcb35a20544603756d48f533919c916bc`，基线仍为 `51d08b6d30c4471b50daac1a56aac79049bad6b9`；frontend-support job 日志显示实际测试 merge SHA `56957c8f80244822e27d88950de193be8543a0c1`。GitHub Actions Temurin JDK 为 `21.0.13+2`。
- `prepare_flatc` job [143250291410](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/job/143250291410) 成功，frontend-support 的 “Extract and verify flatc binary” 也成功；frontend-support [job 143250619356](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/job/143250619356) 随后再次在 `:flatbuffers-gen:locateFlatc` 报配置文件 `flatbuffers-gen/build/flatc/flatc` 不存在。其 [JUnit 工件 15575771309](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/artifacts/15575771309) 与 [flatc producer 工件 15575880632](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/artifacts/15575880632) 已上传。这个重现确认是最新 Draft head 上的 CI 文件/任务输入故障；对应 XML 尚未审阅。
- 截至 2026-12-02 05:55 UTC，frontend-analysis [job 143250619355](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/job/143250619355) 与 frontend-syntax [job 143250619380](https://github.com/lin-qingying/cangjie/actions/runs/46819762940/job/143250619380) 的 Gradle 步骤仍在运行，尚无最终结论；不能据此关闭任何 item。backend 与 middleware/macro-lsp job 按范围未审查。该 run 是文档 head `62d8826bcb35a20544603756d48f533919c916bc` 的 CI 记录。

## 2026-12-02 现行补录：PR #20 LSP 与 flatc CI

- PR #20 远端 LSP 实现提交 9bec6e87befc711d154a256633b3526719fb448d，flatc CI 修复提交 1f796ac9cf9bc157f02b0498e341e6fca0efebf5；branch base 仍为 main 51d08b6d30c4471b50daac1a56aac79049bad6b9。
- CI 基础设施根因是 Gradle 将由 prepare-flatc 下载/解压的同一路径同时建模为 locateFlatc 的 @InputFile 和 @OutputFile。现改为相同绝对规范化路径时仅跟踪 task output；不同路径保留 configured input。
- 本地定向 Gradle task 在测试 SHA 801f5a70aa21eead1155ad3bf7d3bfc1400bc64b 上验证同路径强制运行和不同路径强制运行均成功，同路径重复任务为 UP-TO-DATE；JDK Temurin 21.0.13.1+2-LTS、Gradle 9.4.0、flatc 25.2.10、Cangjie SDK 未配置。原始命令输出和退出码见 [flatc 验证日志](../validation/cjmp-resume-20261202/flatc-ci-fix-local/README.md)。
- 较早 LSP 定向测试在 SHA `a615939c1f7e630885c4d724710cf27530c3415d` 未进入 JUnit，见 [旧验证日志](../validation/cjmp-resume-20261202/lsp-targeted-a615939c1/README.md)。后续已在 SHA `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652` 将 `AnalysisApiLspModuleOwnershipTest` 运行至 JUnit 并通过 2/2；完整命令、JDK/SDK 与两次尝试日志见下方 G3 记录。G3 总体仍 OPEN。
- 旧 #20 的“LSP 排除”范围由本次用户指令覆盖；PR #21 已关闭、未合并且不能删除，PR #20 是唯一后续工作线。后端仍跳过；70 项、P0–P10、SOURCE S0–S7 未全部完成。PR #20 继续 Draft。

## 2026-12-02 S2 lambda syntax fact 定向验证

- 在 `CfirOwnedGraphCopy.kt` 为 `LambdaParameterTypeOmittedKey` 明确声明复制协议：它是 Boolean 原始语法事实，不拥有 CFIR 子节点；`true`/`false` 按值复制，未设置的 `null` 继续缺省。key 从 `private` 改为最小模块可见级别，未知 key 仍显式报错，不增加通用吞并路径。
- SHA `a55ef33a8824e5e94bf90fdb0c4ae350e2c26ab6` 的 PSI/LightTree 初次集成测试因该 key 未分类而失败，原始[Gradle 日志](../validation/cjmp-resume-20261202/s2-a55ef33a8/analysis-tests.log)与[退出码](../validation/cjmp-resume-20261202/s2-a55ef33a8/analysis-tests.exit)保留。修复后的 SHA `898090eed682ffdebf07d1b20cd0fabf5cd02510`：owned-copy 单测 28/28（[日志](../validation/cjmp-resume-20261202/s2-898090eed/cfir-tree-test.log)、[JUnit XML](../validation/cjmp-resume-20261202/s2-898090eed/cfir-tree-test.xml)）；PSI/LightTree 集成两例曾失败于“pattern container 必须是 CFG node”的错误期望（[日志](../validation/cjmp-resume-20261202/s2-898090eed/analysis-tests.log)、[XML](../validation/cjmp-resume-20261202/s2-898090eed/analysis-tests.xml)）。两名独立子代理审查确认 `CfirPatternVariable` 容器不应进入 `graph.nodes`，且 `copiedReturn.result` 对此 fixture 有真实 CFG node 合同；只移除了该单条错误断言。
- 最终测试 SHA `5750226d1293c43c72247eebbc7ee1d5ab29376c`：`psiDefaultHelpersS1NestedScopes` 与 `lightTreeDefaultHelpersS1NestedScopes` 共 **2/2 通过**，JUnit XML `tests=2, failures=0, errors=0, skipped=0`，Gradle `BUILD SUCCESSFUL in 1m 17s`。查看[Gradle 日志](../validation/cjmp-resume-20261202/s2-5750226d/analysis-tests.log)与[JUnit XML](../validation/cjmp-resume-20261202/s2-5750226d/junit/TEST-org.cangnova.cangjie.cfir.analysis.tests.CfirDeclarationOwnerTest.xml)。历史失败和中间 SHA 的证据分目录保留，没有改写。
- 环境：Eclipse Temurin JDK `21.0.13.1+2` full JDK（Gradle launcher/test worker）、Gradle `9.4.0`；Cangjie SDK 未配置，这两项测试不调用外部 Cangjie 工具。项目 AGENTS 声明 JDK 17 默认工具链，但本次设置插件要求 JDK 21，未声称有 JDK 17 测试结果。没有选择后端测试任务。
- SHA `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652` 上本地 ktlint `1.8.0` 检查 PR 相对 main 的 7 个 Kotlin/Kotlin DSL 文件通过，退出码 0（[检查日志](../validation/cjmp-resume-20261202/pr20-ktlint-1.8.0-800343b7/check.log)、[文件清单](../validation/cjmp-resume-20261202/pr20-ktlint-1.8.0-800343b7/changed-files.txt)）；该 SHA 的远端 ktlint 与 `tests / prepare_flatc` 通过，分别见 run `46853398819` / job `143363626992` 和 run `46853398907` / job `143363944794`。run `46853398907` 在 09:50 查询为 `in_progress`；09:54:56 UTC 的后续 API 快照为 `queued`（`updated_at=09:51:59Z`，`conclusion=null`），jobs API 同时列出 11 completed、9 in-progress、2 queued，prepare_flatc 保持 success。workflow 仍非终态；未读取测试 job 日志或据此推断测试/CI 根因。
- S2 保持 OPEN：上述结果仅验证一个 metadata key 协议与两个 PSI/LightTree consumer 测试；不证明完整 owned graph 字段/所有权、符号与 target 重绑定、CFG/BODY 就绪或 SOURCE 正式生产接线。

## 2026-12-02 S2 evaluated attribute 与函数 target 定向验证

- 修正测试将 `CfirReturnExpression.target` 明确收窄到实际 fixture 创建的 `CfirFunctionTarget`；补充复制后原普通函数 target 仍指向原函数的断言。三位独立子代理（Cangjie semantics、test semantics、Kotlin parity）对最终 diff 均 ACCEPT。
- 测试 SHA `e82e77a5853cbdc13c31c131a80e6636107895fb` 实际运行 `:cfir:cfir-tree:test --tests org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyTest`：29/29 通过，0 失败/错误/跳过，`BUILD SUCCESSFUL in 34s`。覆盖 `Evaluated.result` 的 owned copy、类型重映射、distinct/alias 图拓扑以及 function target 的角色保留、source/copy owner 重绑定。
- 完整 Gradle stdout/stderr、JUnit XML、退出码、精确 SHA、命令和 UTC 窗口保存在[验证目录](../validation/cjmp-resume-20261202/s2-evaluated-result-e82e77a58/README.md)。环境为 Linux amd64、Eclipse Temurin full JDK `21.0.13+9-LTS`（`javac 21.0.13`）、Gradle `9.4.0`；Cangjie SDK 未配置且该测试不需要外部编译器。仓库默认 JDK 17，不把本结果记作 JDK 17 运行。
- 父 SHA `4225f86d810ecc014080858b4de0e99b9230e531` 的两次失败尝试都保留：系统 Java runtime 缺 `javac`，随后 full JDK 编译测试暴露 target API 收窄问题；两者都没有启动 JUnit。修正后的实际通过证据仅计入 SHA `e82e77a5`。
- 该测试只关闭 `Evaluated.result` owned-copy 和 target 断言这一窄覆盖缺口；完整 S2、SOURCE S1–S7、原 70 项及 P0–P10 仍 OPEN。

## 2026-12-02 S2 测试隔离、candidate guard 与 ktlint

- `e82e77a5` 上的 `CfirOwnedGraphCopyTest.kt` 改动让历史大测试文件进入 PR changed-file ktlint 检查，远端 run `46865487805` 的 ktlint 已成功安装并执行，但报告该整文件的既有格式问题。它不是 CI 执行基础设施故障。为不格式化无关旧代码，提交 `98c2fe5a` 将 `CfirOwnedGraphCopyTest.kt` 复原到父提交 `4a44d5d6`，把 Evaluated.result 与普通函数/lambda target 断言迁入三个独立测试文件；所有新文件经过 ktlint 1.8.0 格式化。三个审查角色接受这些 Cangjie 局部合同及 parity 声明边界；没有声称 candidate guard 或 owned attribute copier 与 Kotlin 等价。
- `98c2fe5a` 的第一次 tree 执行停在 `compileTestKotlin`：`CfirFunctionTargetCopyTest` 把 `CfirSourceModuleData` 从错误包导入，JUnit 未启动。提交 `a0f37eac` 仅改正包为 `cfir.common` 并重排 import；该失败、退出码及原始 Gradle stdout/stderr 保存在上述验证目录，不与通过结果合并计数。
- 在受测 SHA `a0f37eac63b218c43d66417b11843f9e4faa5fc4`，`:cfir:cfir-tree:test` 的 `CfirOwnedGraphCopyTest` 28/28、`CfirEvaluatedInitializerCopyTest` 1/1、`CfirFunctionTargetCopyTest` 2/2；`:cfir:resolve:test` 的 `CfirOwnedGraphCandidateGuardTest` 1/1。两次独立 Gradle invocation 合计 32 个所选测试，0 失败/错误/跳过。candidate 测试只验证 resolve 产物进入 owned-copy 时未完成 Candidate 会被拒绝，不代表源语言规则或 Kotlin parity。
- 同一 SHA 的本地 ktlint 1.8.0 对 PR 相对最新 `origin/main` 的 10 个 Kotlin/Kotlin DSL 文件检查通过，退出码 0；完整文件清单、原始日志和二进制 SHA 见[ktlint 记录](../validation/cjmp-resume-20261202/s2-isolated-copy-98c2fe5a/ktlint/)。代码已推送 PR #20；远端 run `46869876232` 的 ktlint 与 run `46869876255` 的 commit-message-check 均通过。2026-12-02 11:21 UTC 的 API 快照中，main-tests run `46869876426` 仍在执行，prepare_flatc 与 SDK matrix preparation jobs 成功；CodeQL `46869876245` 和 Qodana `46869876359` 仍在执行。没有读取测试 job 日志；后端测试 job 由 workflow 自动触发，但不在本轮范围内。当前快照未见新的 CI 准备/基础设施失败。
- 环境：Linux amd64、Eclipse Temurin full JDK `21.0.13+9-LTS`、`javac 21.0.13`、Gradle `9.4.0`；Cangjie SDK 未设置且这些用例不调用外部编译器。resolve classpath 有 CHIR/JVM-codegen 生产 JAR 依赖处于 `UP-TO-DATE`，未选择或运行后端测试任务。仓库默认 JDK 17，本次不代表 JDK 17 验证。
- 这批结果补齐 S2 的三个局部复制/重绑定前置回归，不关闭完整 S2、S1–S7、P8、任何完整 70 项或整体目标。

## 2026-12-02 S2 coalescing value publication 与 PCLA pending call

- 在 `CfirIndependentCallTrial.kt` 增加 coalescing 专用的 fallback type 探测策略：对子类型/理想值做安全归一化，遇到 `ConeInvalidType`、错误/占位/stub/未定型或未列入稳定白名单的类型 fail closed；普通 `??` operator 行为不变。
- `CfirCoalescingValuePublicationTest` 通过真实 `CfirImportResolveTransformer`、production `declarationsTransformer.withFile` 和 owner function CFG 检查分支合流。7 个用例覆盖 Some/fallback 合流、非 core 同名 Option fail closed、PCLA fallback call 归属及 completion、ideal integer/tuple 探测，以及 invalid payload 不产生 `Option<ConeInvalidType>` 约束。
- 最新测试 SHA `c6655f656d9e60702b1b48e29cedd5c41ba24120`：7/7 通过，0 失败/错误/跳过，`BUILD SUCCESSFUL in 1m 4s`。fallback call 被断言为成功、非错误的 pending candidate，仍使用 outer CS 且由该 PCLA session 持有；断言保留其 exact symbol identity、owner CFG call enter/exit 与结果类型。完整命令、stdout/stderr、JUnit XML、退出码和 JUnit XML SHA-256 见[验证目录](../validation/cjmp-resume-20261202/s2-coalescing-c6655f65/README.md)。
- 环境：Linux amd64，Eclipse Temurin full JDK `21.0.13.1+2-LTS`（`javac 21.0.13.1`），Gradle `9.4.0`；`cjc` 未安装，合成 CFIR 用例不依赖 Cangjie SDK。仓库 toolchain 默认 JDK 17；本次不是 JDK 17 验证。未运行后端测试任务。
- Gradle task graph 包含传递依赖 `:chir:*` 和 `:compiler:jvm-codegen:*` 的 compile/JAR 节点，但它们全部为 `UP-TO-DATE`，未执行编译动作；没有选择或运行后端测试任务。
- `01f40f15`、`ee64fadd` 的 Kotlin fixture scope 编译失败日志与 `0e886f89` 的 6/7（过早期待 resolved reference）JUnit XML 均保留在[证据索引](../validation/cjmp-resume-20261202/s2-coalescing-c6655f65/README.md)，不与最终通过合并计数。独立 Cangjie-semantics、test-semantics 和 Kotlin-gatekeeper 复审确认 pending candidate 是 PCLA 合同，最终 fixture/assertions 均 ACCEPT。
- 该子项通过不等于完整 S2：没有 parser-driven anonymous-function/lambda PSI/LightTree e2e，也未完成 owned graph 全字段、重绑定、CFG/BODY readiness、SOURCE 正式 consumer 或 S1–S7 闭环。原 70 项统计不变：0/70 当前完整关闭，17 项明确未完成、53 项待逐项复验；PR #20 保持 Draft。

## 2026-12-02 LSP G3 ownership 定向测试

- 任务图 dry-run 在 SHA `5750226d1293c43c72247eebbc7ee1d5ab29376c` 成功，只有 `:lsp:test` 测试任务。实际首次运行也在该 SHA 选择了 `:lsp:test --tests org.cangnova.cangjie.lsp.analysis.AnalysisApiLspModuleOwnershipTest`，但 `:lsp:compileTestKotlin` 因新增测试误导入 `com.intellij.openapi.Disposer` 而失败，JUnit 未启动；保留[失败日志](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/lsp-test.log)与[退出码](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/lsp-test.exit)。
- 该失败经子代理复审 ACCEPT 后，将导入改为与 LSP 生产代码/其它测试一致的 `com.intellij.openapi.util.Disposer`，提交 `800343b7cf2ccc6c2dcd9144fb7956eb9a9fc652` 已推送至 PR #20。重跑同一目标后 `AnalysisApiLspModuleOwnershipTest` **2/2 通过**，0 失败/错误/跳过，Gradle `BUILD SUCCESSFUL in 57s`；JUnit class runtime 为 1.895s。原失败证据未覆盖或改写，查看[成功日志](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/rerun-800343b7/test.log)、[JUnit XML](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/rerun-800343b7/junit/TEST-org.cangnova.cangjie.lsp.analysis.AnalysisApiLspModuleOwnershipTest.xml)和[任务图日志](../validation/cjmp-resume-20261202/lsp-targeted-5750226d/task-graph-dry-run.log)。
- 工具链：Eclipse Temurin JDK `21.0.13.1+2` full JDK（Gradle launcher 与测试 worker）、Gradle `9.4.0`；Cangjie SDK 未配置，这个 ownership fixture 不调用外部 Cangjie 工具。`:lsp:test` 是唯一测试任务；构建共 157 actionable tasks（46 executed、111 up-to-date）。CHIR/JVM-codegen 的 `compileKotlin` 均 UP-TO-DATE，Gradle 执行了传递依赖的 `:chir:cfir2chir:jar`、`:chir:chir-tree:jar`、`:compiler:jvm-codegen:jar` 打包任务以供 LSP classpath 使用；没有运行后端测试任务。
- 本次只覆盖两个物理文件/overlay ownership 行为。原 G3 要求还包括 LL、Analysis API、standalone 与 LSP 的完整生命周期、phase-lock、重建/取消/失效及 source/CJO 对照；因此 G3 仍 OPEN，不提高原 70 项整体完成状态。
- 同 SHA 的本地 ktlint 1.8.0 检查 7 个 PR 变更 Kotlin/Kotlin DSL 文件通过（[检查日志](../validation/cjmp-resume-20261202/pr20-ktlint-1.8.0-800343b7/check.log)）；远端 ktlint 与 `tests / prepare_flatc` 均通过。GitHub `tests` workflow 的 09:54:56 UTC API 快照为非终态：run `queued`、11 jobs completed、9 in-progress、2 queued；此处只检查了 lint 与 flatc 准备 job，没有读取测试 job 日志。

## 2026-12-02 S2 final-SHA retest 与 PR #20 CI 门禁修复

- 本轮代码 SHA `bb4e553f3dac00056e4dd4b80e10ef0ed91c6015`，base `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`。S2 coalescing/PCLA 定向测试在 Temurin full JDK `21.0.13.1+2-LTS`、Gradle `9.4.0` 下 7/7 通过，JUnit failures/errors/skipped 均为 0。完整命令、首次 runtime-only 环境失败与 full-JDK 成功日志、XML 和 SDK 状态见[证据目录](../validation/cjmp-resume-20261202/s2-coalescing-final-bb4e553/README.md)。`cjc`/Cangjie SDK 未安装；该 synthetic CFIR 测试不调用外部工具。该运行不是 JDK 17 证据。
- CI ktlint workflow 不再依赖 xargs 批次退出码；helper 对 PR 变更的 22 个 Kotlin/Kotlin DSL 文件逐文件运行 KtLint 1.8.0、检查各次退出码和诊断输出。本地完整 PR diff 报告 5,459 条未改行旧 finding，新增/修改行 0 finding。模拟“一个调用无可解析 finding 退出 1、其它调用只有旧 finding”时门禁仍以 1 退出；记录在[CI 门禁证据](../validation/cjmp-resume-20261202/ci-gates-bb4e553/README.md)。子代理对退出码修复 ACCEPT。首次 GitHub 重跑 `46910752789` 揭示相对 `./ktlint` 路径解析错误；已在 SHA `2174b5923697fd46ab83b86cee022babd2dc9e56` 修正，按相同相对参数对全部22文件本地重跑通过，见[重跑记录](../validation/cjmp-resume-20261202/ci-gates-2174b592/README.md)。该修复的 GitHub rerun 尚待结果。
- 修复本分支 11 个非 Conventional Commit 标题。仓库检查器在 39 个 PR commits 上通过；reword 前后 Git tree 一致。远端 PR #20 原 head 在推送前核对为 `9ea4805`，推送时将使用 `--force-with-lease` 更新同一分支，不新建 PR。
- GitHub CodeQL autobuild 的失败来自 Gradle 自动构建进入未改的 `compiler:frontend:compileTestKotlin`（`MacroSdkSelectionTest.kt:165` unresolved references），任务没有运行测试。CodeQL workflow 已改为 manual build mode，并在 init/analyze 间执行 production `assemble`；gatekeeper 子代理 ACCEPT。该修正要等本轮 push 后的 GitHub CodeQL job 验证。已有测试 job 失败属于源码/测试结果，不记作 CI 基础设施问题，也未以这次工作声称通过。
- S2 仍 OPEN：此轮是 coalescing/PCLA 单组重跑，不覆盖完整 owned graph 全字段/所有权、符号与 target 重绑定、analysis readiness、parser-driven lambda PSI/LightTree 和 SOURCE 正式 consumer。原 70 项证据计数仍为 0/70 完整关闭、17 明确未完成、53 待复验。当前实施指针临时推进到 SOURCE S3 Spawn 的 actual `FuncArg` 类型与词法 task owner；该切片在 SHA `0743998a0a53cfc911b999320df8ccd63a0f8573` 上 PSI/LightTree 2/2，三项独立审查 ACCEPT，证据见[Spawn 报告](../validation/cjmp-resume-20261202/s3-spawn-nearest-owner-0743998a0/README.md)。S3 仍 OPEN；随后回到 S2 owned graph/readiness。LSP 暂停、后端跳过。

## 剩余工作、阻塞与下一步

1. 当前从最新 `origin/main`（`51d08b6d30c4471b50daac1a56aac79049bad6b9`）派生的 PR #20 分支继续；PR #20 保持 Draft。PR #21 已 Closed/未合并且不能删除。
2. 按 S2→S1→S3→S4→S5→S6 顺序补实现；当前暂停 LSP，先推进前端/SOURCE。每个产物用 PSI/LightTree、source→CJO→正式 consumer 和相应序列化/provider 定向测试验收。
3. 继续关闭 S2 剩余 owned graph、重绑定、CFG/BODY 与正式 consumer 合同；LSP/G3 生命周期矩阵（LL、Analysis API、standalone、LSP、phase-lock、取消/失效与 source/CJO）保留在总目标，待前端工作推进后续接。
4. 测试日志必须记实际受测 SHA、Java/Gradle/SDK 版本、完整命令、退出码、JUnit/XML 位置与失败分类；没有日志或 SHA 对齐证据的条目继续“待核实”。
5. 最后做 P0/P10 前端矩阵：双 parser、source/ordinary/common/depends-on、受支持版本、当前 main/R41/R42 testcase-key 比较、frontend API/IDE/document 与 LSP 检查；跳过后端工作。
6. 仅在 70 项和 P0–P10 按证据全部关闭，或用户明确接受剩余阻塞时，才报告原方案目标完成。

## 可继续实施的原始入口

- [70 项原计划](cjmp-framework-review-and-fix-plan-20260928.md)
- [70 项前端状态索引](cjmp-frontend-subset-audit-20261117.md)
- [SOURCE S0–S7 清单](cjmp-source-chain-delivery-20261116.md)
- [Core Definition/Position 设计门](../validation/pr17-resume/core-definition-design-gate-20261201.md)
- [PR #17 合并记录](https://github.com/lin-qingying/cangjie/pull/17)

## 2026-12-02 历史执行项快照：SOURCE S2 tuple pattern 与 source-JAR CI

- 当前唯一后续 PR 是 #20，base `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`，head `019dd329fbe69404c09b94e978f9cf21d2c4ec94`，Open/Draft。LSP 依用户指令暂停，后端实现跳过。
- S2 当前定向测试在该 SHA 的 `CfirOwnedGraphCopyTest.tuplePatternCopyRebindsMultipleBindingsAndTheirReferences` 为 1/1，0 失败/错误/跳过。覆盖真实 `CfirForInExpression` 中 tuple 的两个 binding、symbol/owner 回边重绑及原图不变；Cangjie semantics 与 test semantics 子代理 ACCEPT。它补的是覆盖，不证明 production copier 有缺陷，也不关闭 S2。日志、JUnit XML、命令、受测 SHA、环境与 SHA-256 在[验证目录](../validation/cjmp-resume-20261202/s2-tuple-pattern-019dd329f/README.md)。
- source-JAR wiring 修复位于提交 `019dd329f`，Kotlin gatekeeper ACCEPT。三项 source-JAR 任务的 dry-run 退出码 0，任务图含 PSI lexer、FlatBuffers、CFIR tree/checker、frontend-arguments 与 analysis 生成器；没有 `:chir:*`、`:compiler:jvm-codegen` 或 `:compiler:codegen` 编译任务。实际运行 `:prepare:frontend:sourcesJar` 与 code-insight sourceJar 成功，embeddable sourceJar 为 `UP-TO-DATE`；生成的 lexer、FlatBuffers、owned-copy visitor 和 frontend argument 源文件已在归档清单中核实。原始日志、工件 SHA、JDK/SDK 与任务状态见[dry-run 证据](../validation/cjmp-resume-20261202/ci-sourcesjar-dryrun-019dd329f/README.md)和[构建证据](../validation/cjmp-resume-20261202/ci-source-jars-019dd329f/README.md)。
- CodeQL 在 `36da5f4` 因 `:cfir:cfir-tree:tree-generator:distTar/distZip` 中重复 `kernel-253.29346.379.jar` 失败（run [46920898495](https://github.com/lin-qingying/cangjie/actions/runs/46920898495)）。提交 `4f8467e39ded89637c43943802e7af77f9441261` 让 CodeQL 的 root `assemble` 排除不供分析消费的 `distTar`/`distZip`；远端 CodeQL run [46925437697](https://github.com/lin-qingying/cangjie/actions/runs/46925437697) 在该 SHA 成功。随后 `019dd329f` 将 sourceJar 依赖收窄到真实 source-generation task，避免 sourceJar 额外编译后端模块。当前 SHA 的 CodeQL run [46928609676](https://github.com/lin-qingying/cangjie/actions/runs/46928609676) 尚在运行；该 workflow 仍执行全仓 production `assemble`，本地前端 sourceJar 和 S2 测试没有运行后端任务。
- 当前 SHA 的 KtLint run [46928609107](https://github.com/lin-qingying/cangjie/actions/runs/46928609107) 与 commit-message run [46928608747](https://github.com/lin-qingying/cangjie/actions/runs/46928608747) 已通过；main-tests [46928608787](https://github.com/lin-qingying/cangjie/actions/runs/46928608787) 与 Qodana [46928608891](https://github.com/lin-qingying/cangjie/actions/runs/46928608891) 仍在运行。没有检查或修改 main-tests 中的测试断言。局部 changed-line KtLint 证据在[验证目录](../validation/cjmp-resume-20261202/ci-ktlint-019dd329f/README.md)；全文件 lint 命中的旧第 89 行不在本轮 diff，已原样留档，未做无关格式改动。
- 本轮 targeted test 环境为 Linux x86_64、Eclipse Temurin full JDK `21.0.13.1+2-LTS`/`javac 21.0.13.1`、Gradle `9.4.0`。仓库配置 JDK 17 toolchain，但当前日志未单独打印所选 compiler toolchain；`cjc` 不在 PATH，tuple 测试与 sourceJar 不需要 Cangjie SDK。
- 原 70 项状态不变：0/70 以完整当前 item-key 门关闭、17 项明确未完成、53 项待当前 SHA/R41/R42 与原 testcase-key 复验；SOURCE S2、P0–P10 与总目标仍 OPEN。下一活动项是 R5 analysis readiness 的正式 consumer/rebuild 接线；子代理只读审查进行中，审查完成前不推断生产缺陷。之后继续 SOURCE 正式 consumer 与 parser-driven lambda PSI/LightTree。

## 2026-12-02 当前执行项：SOURCE S3 `is/as Nothing` 运行期分类

- PR #20 分支 `codex/cjmp-post-pr17-followup-20261202` 从 `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9` 继续。提交 `b0110b6ee3e577a1e2d94852e20e508a1035bb0f` 的首次测试在 `:cfir:resolve:compileKotlin` 因错误 import package 失败，JUnit 未启动；原始日志与退出码保存在对应证据目录。修正 import 后 `a6e012b45f1106010804bebcbb44608cce82d441` 的 PSI/LightTree canonical graph 2/2 通过。随后 `fce648c5260bcd4b05cf530a126577fa089ba7b5` 只含格式与 diagnostics2 generated runner 更新，并在最终代码 SHA 重跑全部五个所选 PSI/LightTree 测试入口。
- 生产实现：`CfirTypePatternMatching.needsRuntimeTypeCheckAgainst` 展开 target 后对 `Nothing` 返回 false；SOURCE `Context.typePattern` 复用 `resolveTypePatternMatchingKind`，将 `ALWAYS/RUNTIME/NEVER` 映射到原生 pattern flags。fixture 覆盖 `is Nothing` 的 Bool 两分支以及 `as Nothing` 的 `Option<Nothing>`、binding、真实 std.core `Some/None` 引用。语义子代理和测试子代理对实现/断言及修正后的 import 均 ACCEPT。
- 最终测试 SHA `fce648c5260bcd4b05cf530a126577fa089ba7b5`：canonical PSI 1/1、canonical LightTree 1/1、generated diagnostics PSI 1/1、generated diagnostics LightTree 1/1；without-alias-expansion runner 的 1 项因 `OnlyTestsWithTypeAliasesMetaConfigurator` 假设失败而预期跳过（fixture 不含 type alias）。总计 4 passed、1 skipped、0 failures/errors，Gradle 退出码 0，`BUILD SUCCESSFUL in 6m 3s`。XML、完整日志、命令、任务图、环境和 checksums 见[最终 SHA 证据目录](../validation/cjmp-resume-20261202/s3-nothing-runtime-fce648c5/README.md)。
- 环境为 Linux x86_64、Eclipse Temurin full JDK `21.0.13+9-LTS`、`javac 21.0.13`、Gradle `9.4.0`。仓库基线 JDK 17 未在此运行中使用；`cjc` 不在 PATH，本轮未调用 Cangjie SDK。Harness 的 language version `1.1.3` 不等于官方 SDK 编译证据。dry-run 与实际日志均未选择/执行 `:chir:*` 或 `:compiler:jvm-codegen:*` 任务。
- GitHub KtLint run `46942037001` 在前一 SHA `a6e012b4` 报 PR 改动行格式问题（代码格式失败，不是 CI 基础设施故障）；已修正。本地以 workflow 固定的 KtLint `1.8.0` 和仓库 changed-line 脚本在精确 SHA `fce648c5` 检查 33 个 Kotlin 文件通过，0 changed-line violations；GitHub KtLint run `46948564929` 也通过。该 SHA 的 commit-check `46948565023`、Conventional Commits `46948564789` 和 `prepare_flatc` 通过；截至 2026-12-02 19:16:46 UTC，frontend-analysis/support/syntax、CodeQL 和 Qodana 仍运行中，不计为通过。远端原始 API 快照和本地日志见最终证据目录。后端及 middleware 测试日志未检查。
- 目标 Nothing 规则对照本地官方编译器 checkout `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 的 `TypeCheckUtil.cpp::IsNeedRuntimeCheck`；该 checkout 不是冻结 v1.1.3 revision。保留首次 import 编译失败、system runtime 缺 javac 的 dry-run 失败，以及旧 SHA `a6e012b4` 的独立成功记录，均不与最终结果合并计数。closed integer unit-step `..=` direct 分支经只读源码核查是原生 special case，本轮未改动。

### 未解决项与计划余额

- 本轮只完成 `is/as Nothing` 的单一 S3 子项。S3 仍 OPEN：30 节点 native canonical 图、其余 Return/Nothing 与 compound/ForIn/pattern/array/pointer/spawn/effect 形态、SOURCE14 和正式 consumer 尚未在当前 SHA 完整验收。
- 原 70 项计数不变：0/70 按完整当前 item-key 门关闭、17 项明确未完成、53 项待当前 SHA/item-key 复验。S1–S7、P0–P10 和整体目标均 OPEN。LSP 依用户指令暂停；后端工作跳过。
- 当前工作指针：SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96` 上的 S3 `Perform` canonical call 已完成代码、独立审查、PSI/LightTree 定向测试和 changed-line KtLint，并已推送到 PR #20。下一步从 S3 未覆盖的 canonical-node / 正式 consumer 清单选定一个具体缺口实施；之后回到 S2 readiness/owned graph。只有实现、独立审查与当前 SHA 的定向测试证据齐全后才关闭对应目标。

## 2026-12-02 SOURCE S3 inclusive `..=` ForIn regression

- 在受测代码 SHA `87b76f14f59aaa34aab63a4a40a62cffb52f98e6`，新增 `inclusiveForIn.cj`，由 PSI/LightTree canonical graph 和两个 diagnostics2 runner 检查 closed integer unit-step `..=` 保持 `DIRECT`，保留原 Range call 六个参数、用户 binding 与 iterable/body 身份，并确认没有生成 iter/stop。
- 结果为 4 passed、1 skipped、0 failed/errors；alias-only runner 按 fixture 无类型别名的既有条件跳过。Gradle 捕获退出码为 0，`BUILD SUCCESSFUL in 1m 38s`。外层终端会话退出码为 1，原因未确认，原样记入[证据 README](../validation/cjmp-resume-20261202/s3-inclusive-forin-87b76f14/README.md)；没有将外层状态归因为测试失败。
- 实际环境为 Linux x86_64、Temurin full JDK `21.0.13+9-LTS`/`javac 21.0.13`、Gradle `9.4.0`；无 `cjc`/未调用 SDK。测试命令显式排除 generator、CHIR 与 JVM-codegen 生产任务；日志确认无这些 task action。代码与 fixture 的语义复审 ACCEPT，最终 KtLint changed-line 检查 33 个 Kotlin/Kotlin DSL 文件通过。完整日志、5 份 XML、命令、环境、两个退出码与 checksums 在上述证据目录。
- 这只证明 closed `..=` 特例的局部输出；S3 仍 OPEN。原 70 项计数保持 0/70 完整关闭、17 项明确未完成、53 项待复验。
- 当时列为下一编码切片的 SOURCE Range open array slice 后续完成情况，见下节；此处保留原执行顺序记录。

## 2026-12-02 SOURCE S3 open array range slices

- 实现位于 PR #20 提交 `1409c19db8bae44c8a2308adaa5765417a233768`，基于 `origin/main@51d08b6d30c4471b50daac1a56aac79049bad6b9`。范围是 `values[2..]` 与 `values[..4]` 的 SOURCE Range 表达：保留原 Range 语义，以类型化 `0` / `Int64.MAX_VALUE` 默认端点、`Int64(1)` 步长和 `hasStart` / `hasStop` / `isInclusive` flags 发布正式六参数；只跳过解析器标记的精确 missing-endpoint sentinel，显式端点/步长错误仍进入错误检查。
- 导出准备中的 `CfirErrorExpression` fallback getter 会在无真实子表达式时每次新建 `ConeErrorType`，此前使 identity 去重的类型闭包不收敛。providers 内部现在递归读取错误表达式所委托的真实子表达式类型，仅对所有 childless error chain 的合成 fallback 返回 null，并在准备、快照捕获/验证使用同一投影；普通表达式缺类型仍失败，错误节点 payload/diagnostic 保留。三位独立审查（Cangjie semantics、Kotlin gatekeeper、test semantics）均 ACCEPT。
- 测试 SHA `1409c19db8bae44c8a2308adaa5765417a233768` 的 `:cfir:analysis-tests:test` 精确选择 `CfirSourceCanonicalGraphTest.openRangeSlices` 与 `CfirSourceCanonicalGraphLightTreeTest.openRangeSlices`，2/2 passed、0 failures/errors/skips；Gradle 退出码 0，`BUILD SUCCESSFUL in 9m 42s`。命令明确排除生成器与 CHIR/JVM-codegen compile/classes 任务，构建日志未执行 `:chir:*` / `:compiler:jvm-codegen:*` task。changed-line KtLint 1.8.0 对四个修改 Kotlin 文件通过。完整日志、JUnit XML、命令、退出码、版本、SDK 状态、任务范围和 checksums 见[证据目录](../validation/cjmp-resume-20261202/s3-open-range-slices-1409c19db/README.md)。
- 工具链：Linux x86_64、Eclipse Temurin full JDK `21.0.13+9-LTS`、`javac 21.0.13`、Gradle `9.4.0`。仓库 JDK 17 基线不是本次运行版本；Cangjie SDK 未配置，此测试未调用 SDK。
- 该测试只关闭 open array range slice 这一局部 S3 行为/回归切片，不证明 SOURCE14/CJO 正式消费，不关闭 S3 或任何完整 70 项。原计划进度仍为 0/70 完整关闭、17 项明确未完成、53 项待当前 SHA/item-key 复验；LSP 暂停、后端工作跳过。下一步继续 S3 canonical SOURCE 缺口，随后推进 S2 readiness/owned graph 与正式 consumer。

## 2026-12-02 SOURCE S3 signed descending `ForIn`

- 修复前 `CfirSourceForInCanonicalizer.integerConstant` 只接受值已解码为 `BigInteger`、`Long` 或 `Int` 的 literal；PSI/LightTree 对源码 `-1` 保留 signed integer 文本，因此合法 `for (index in 3..0 : -1)` 未进入 native unit-step RANGE 降级。现在复用 `CfirIntConstantEvalUtils.parseSignedIntExpression` 读取有符号整数常量，并用独立 `descendingRangeForIn.cj` 固定 SOURCE 回归，fixture SHA-256 为 `059f62b0391bb48febfba6f19b969ebaf9548a6ba92aeacc59574a00fcf0668d`。
- PSI/LightTree canonical graph 断言覆盖 RANGE 形态、原 body 身份、Int64 index/stop 及初始化、保留 `-1` 更新、和降序 `index > stop` 条件。Cangjie semantics、test semantics、Kotlin parity gatekeeper 三位子代理均 ACCEPT。独立 fixture 未改写被冻结的 `controlFlow.cj`。
- 代码 SHA `29221c8c3e67c5c136c3b6f28d5aacf101bc3dc1` 上，`CfirSourceCanonicalGraphTest.descendingRangeForIn` 与 `CfirSourceCanonicalGraphLightTreeTest.descendingRangeForIn` 为 2/2 passed，0 failures/errors/skips；Gradle exit 0，`BUILD SUCCESSFUL in 1m 26s`。构建输出没有执行 `:chir:*` 或 `:compiler:jvm-codegen:*` task。changed-line KtLint 1.8.0 检查 5 个 Kotlin 文件通过；生成的三份 diagnostics2 runner 已随代码提交。完整命令、日志、XML、工具链、任务扫描和 checksums 见[验证目录](../validation/cjmp-resume-20261202/s3-descending-range-step-29221c8c3/README.md)。
- 环境：Linux x86_64、Eclipse Temurin full JDK `21.0.13+9-LTS` / `javac 21.0.13`、Gradle `9.4.0`；`cjc` 未安装，未调用 Cangjie SDK。本次不是 JDK 17 验证。生成器命令在[预提交记录](../validation/cjmp-resume-20261202/s3-descending-range-step-precommit/generate-command.txt)成功退出 0；三方审查通过后提交并推至 PR #20。
- 这只证明 signed descending unit-step `ForIn` 的局部 SOURCE 图，不关闭 S3、SOURCE14、CJO/正式 consumer 或任何完整 70 项。原进度仍为 0/70 完整关闭、17 项明确未完成、53 项待当前 item-key 复验。2026-12-02 21:26 UTC 的 CI API 快照：ktlint run `46973173839`、commit-message-check job `143793639362` 成功；`prepare_flatc` job `143793639974` 成功；Qodana `46973173828`、CodeQL `46973173981`、main-tests `46973174823` 仍运行。未查看后端测试日志。

## 2026-12-02 SOURCE S3 `Perform` canonical call

- 官方 after-type-check desugar 将 `Perform` 降为 `stdx.effect.HandlerFrame.perf<Command, Result>(command)`；SOURCE producer 之前输出独立 `Perform` payload。本轮改为通过完整 class id、symbol provider 与真实 member scope 取得 `HandlerFrame.perf` 声明，发布 class-qualified `Member` + `Call`，保留原 command argument、`<Command, Result>` 类型实参、函数签名与声明绑定。改动在 `cfir/resolve/.../CfirSourceGraphProducer.kt`。
- native 对照来自 `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`：`EffectHandlers.cpp` around line 1005；`ExprWriter.cpp` lines 46–53、179–198；`ConstantsUtils.h` lines 54、97。该本地 checkout 不是 frozen v1.1.3 revision。
- 在最新代码 SHA `c3fce48ab7e3a58e700c1f2aadf3c9dc01011f96`，`CfirSourceCanonicalGraphTest.performUsesNativeCanonicalCall` 与 `CfirSourceCanonicalGraphLightTreeTest.performUsesNativeCanonicalCall` 各 1/1 passed；合计 2 passed、0 failures/errors/skips，Gradle exit 0、`BUILD SUCCESSFUL in 1m 45s`，4 tasks executed、144 up-to-date。此 SHA 同时通过 changed-line KtLint 1.8.0：37 个 Kotlin 文件、0 changed-line violations。此前 `b43997e33` 的源码编译失败与 `111b9de5c` 上的早期通过均按各自 SHA 留档，不与当前结果混算。
- 夹具从 `perform.cj` 改名为 `perf.cj`，文件 SHA-256 仍为 `241ba8dcf416b3db53d040f83d7829cfbf2ec71ddd34c5a6a292bbc11e280011`；其中 `stdx.effect` 声明是 test-only structural stand-in。环境无 `cjc`、无 `CANGJIE_STDLIB_MODULE`，因此没有官方 SDK 符号集成证明。Cangjie semantic、Kotlin API、generated test-runner 三个子代理分别 ACCEPT 最终改动。
- 工具链为 Linux x86_64、Gradle `9.4.0`。Gradle test daemon 使用 Eclipse Temurin full JDK `21.0.13.1+2-LTS` / `javac 21.0.13.1`；launcher 使用 Debian OpenJDK `21.0.12.1`。仓库 JDK 17 baseline 未用于本次运行。日志列出 15 个 CHIR/JVM-codegen/backend 依赖 task 状态，全部为 `UP-TO-DATE`、`NO-SOURCE` 或 `SKIPPED`，后端 task action 为 0，未选择后端测试。命令、两份 JUnit XML、日志、SHA-256、环境、任务扫描与 KtLint 报告见[当前 SHA 证据目录](../validation/cjmp-resume-20261202/s3-perform-source-call-c3fce48ab/README.md)。历史失败尝试见对应的 `b43997e33` 与 `d8705f116` 证据目录。
- 2026-12-02 22:45:18 UTC 的 GitHub 快照中，commit-message-check `46987665746` 和 KtLint `46987665938` 成功；CodeQL `46987665779`、Qodana `46987665780`、main-tests `46987665814` 仍运行。main-tests job 日志未检查；CI 快照见当前 SHA 证据目录。
- 该结果只覆盖 SOURCE `Perform` 的结构形状，不关闭完整 S3、SOURCE14、CJO 正式 consumer 或任何 70 项。原总账继续为 0/70 完整关闭、17 项明确未完成、53 项待当前 item-key 复验；LSP 暂停，后端跳过。

## 2026-12-03 SOURCE S3 direct String `ForIn`

- 当前工作项：修复 SOURCE canonicalizer 对 `for (byte in text)`、`text: String` 的 lowering。根因是 `String` 在本仓类型模型中为 `ConeStructType`，旧代码只接受 `ConeClassLikeType`，错误退回 `iterator(): Iterator<UInt8>`。另一个回归揭示 CFIR 将 `operator []` 存为 `OperatorNameConventions.GET`；SOURCE 成员字段仍须保留 native 合成访问里的字面 `[]`，target 绑定实际 String operator 声明。
- 最终代码 head `31f98e6223c9de24bfce71457d7e6002e51c758c` 已推送到 PR #20。Cangjie semantics、source-review、test-review 子代理对最终改动均 ACCEPT；source review 确认 `ConeCangJieType.classId` 支持 struct lookup tag，也确认了 SOURCE 字段名 `[]` 与 CFIR 内部 operator 名 `GET` 的区别。
- 最终 SHA 定向命令为 `:cfir:analysis-tests:test`，选择 `CfirSourceCanonicalGraphTest.stringForInUsesNativeCanonicalShape` 与 LightTree 同名用例。结果 2 passed、0 failed、0 errors、0 skipped，Gradle exit 0，`BUILD SUCCESSFUL in 2m 14s`。测试断言覆盖 STRING kind、`iter/tmp/end` 顺序、String.size getter、String `[]` 声明目标、实参/绑定和原 body 身份。详细日志、JUnit XML、命令、环境、SHA-256 见[最终证据](../validation/cjmp-resume-20261202/s3-string-forin-31f98e622/README.md)。
- changed-line KtLint 1.8.0 检查 43 个改动 Kotlin 文件，0 个改动行违规；GitHub KtLint run `47019372021` 与 commit-message-check `47019371927` 成功。2026-12-03 02:32:57 UTC API 快照里 CodeQL `47019371793` success，Qodana `47019371787` in progress，main-tests `47019372028` queued；没有检查 main-tests 内部失败细节。没有发现需要修复的 CI 基础设施故障。
- 环境为 Linux x86_64、Temurin full JDK `21.0.13.1+2-LTS` / `javac 21.0.13.1`、Gradle `9.4.0`；JDK 17 与 `cjc`/仓颉 SDK 未安装。Transitive CHIR 与 JVM-codegen compile tasks 均 `UP-TO-DATE` 或 `NO-SOURCE`，没有运行后端测试。测试生成器重写的四个无关 generated runners 差异已按 SHA `3d0a2a08180f432f6166710624e2734591098f4d01a602a5af4385255f9fe481` 保存，确认与先前生成副作用完全相同后才恢复这些已知文件。
- 边界：当前 fixture 覆盖直接 `String`、简单变量绑定；未证明所有可见 `[]` 重载的通用候选解析，也未覆盖关闭 alias expansion 时的 `String` alias、guard/jump 或 SOURCE→CJO→正式 consumer。本地无 SDK，未做官方 SDK 编译。S3 继续 OPEN；70 项统计保持 0/70 完整关闭、17 明确未完成、53 待按当前 main/item-key 复验。LSP 暂停、后端跳过。下一个实施指针仍是 S3 其他 canonical node / 正式 SOURCE consumer 缺口，再回到 S2 readiness/owned graph。

## 2026-12-03 SOURCE S3 scheduler 大项接手

- 已完成真实 ThreadContext 符号身份、编译器共享 FieldLookup、私有/继承/extend/非函数候选与唯一性、SOURCE scheduler 接线和共享构造声明身份修复；实现提交 `e88f2338b9648ffcd0a6a2bc14f13e49631efc33`。
- 按大项统一编译测试：providers 19、SOURCE 双 parser 6、诊断矩阵实际执行 15，合计 40 passed、0 failures/errors；alias-only runner 6 skipped。最终 Gradle exit 0。固定 KtLint 1.8.0 对本批新增行检查通过；generated runner 由生成任务更新。
- 证据与失败修复过程：[scheduler 验证](../validation/cjmp-resume-20261203/s3-scheduler/README.md)。Windows LF 字节合同、真实原始 constructor target 和独立实例化签名均保留；没有通过翻转原声明身份期望避开 SOURCE 缺陷。
- 下一个大项：S3 increment/compound canonical graph；之后继续 S2 readiness/owned graph。完整 S3、SOURCE14/CJO consumer、原 70 项仍 OPEN，原总账保持 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验。LSP 暂停、后端跳过；PR #20 保持 Draft，不自动合并。

## 2026-12-03 S3 赋值规范图与模式输入

- 实现提交 `41a42a35df43cdb540785b4c17a05df1a0049753`：共享 assignment/accessor 完成生命周期、原声明与应用签名分离、clone/map 单次定位合同、Array/Collection 符号身份、模式 InvalidTy 诊断归属、ForIn 独立输入及 PreCheck root/binding 去重。
- 按大项统一验证 175 个记录：148 passed、0 failures/errors、27 alias 条件 skips。包括 cones 1、tree 54、resolve 1、serialization 23、analysis 实际执行 69；本 fixture 13 个方法在两个 parser 中均验收通过。KtLint 1.8.0 对 41 个修改文件新增行 0 findings。
- [完整证据](../validation/cjmp-resume-20261203/s3-compound/README.md) 保存原始日志/JUnit、失败轮次、环境和哈希。未执行官方 SDK 编译，未证明实际运行求值次数；没有修改原诊断期望或手工修生成类。
- 当前活动项转到正式 SOURCE→SAVE_CJO→普通/common/depends-on 消费矩阵，之后回到 S2 readiness/owned graph。完整 S3、SOURCE14、原 70 项仍 OPEN；0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验保持。LSP 暂停、后端跳过，PR #20 保持 Draft。

## 2026-12-06 当前接续：CJO alias 与 SOURCE 诊断查询

- 接手 PR #20 的 `e7653116bb1830145b3304aa4e799ea7fc4dfe32`，继续工作树 `codex/pr20-source-dec03` 的未提交 SOURCE/LL/CJO/scope 修订。主工作区 `main` 的其它改动没有纳入本轮。LSP 暂停，后端跳过，PR 保持 Draft。
- 统一 CJO fixed alias 的原声明 lookup、abbreviation 实参展开及任意 rigid 类型结果；移除会收窄回原 classifier 的展开重载，同步 preparator、type context、声明解析和上界检查。来源未发布时保留原 alias，不能使用旧 carrier 的类型。Kotlin 框架、官方语义及最终字段断言审查均已 ACCEPT。
- R14 的 resolve/checkers/Analysis API 生产编译通过。R15 正式 SDK 1.1.3 消费 11/11，R17 的 alias/泛型约束/source supertype 合同 60/60，均无失败、错误或跳过；两个窗口使用同一生产源码，不能重复累计先前失败轮次的通过记录。7 个相关 Kotlin 文件改动行 KtLint 1.8.0 为 0 findings。
- 失败过程、真实工作树源码字节 SHA、日志与 JUnit 在 [alias 接续证据](../validation/cjmp-resume-20261206/alias-consumption/README.md)；`manifest.json` 包含此前未提交修订在内的 26 个 Kotlin 文件和 19 份证据。未将未提交工作树测试称作基线 SHA 的干净 checkout 验证。
- R18 当前复验 SOURCE container/post-sema 查询、源码 extend 依赖与宏来源；providers 的声明继承 19、provenance 15 已完成且无失败，LL 窗口尚未结束。实际日志为工作树 `.gradle/pr20-source-query-r18.log`。源码在此窗口冻结，结果结束后再修复剩余问题；尚未提交或推送。
- R18 运行中的 LL 已出现 `matchedCrossFileFunctionTypeAlias` 与 `macroAnnotationType` 失败，异常链和当前 XML 待窗口结束后核对。不能用本轮 alias/AA 局部通过关闭统一 SOURCE 批次。
- 这两组局部通过不关闭原 70 项、P0–P10 或 SOURCE S1–S7。后续继续未提交 SOURCE/LL 批次的完整验收，再推进原清单余额。
