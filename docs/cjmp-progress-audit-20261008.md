# CJMP 当前完成度与闭环审计（滚动记录，最新补录至2026-12-02）

## 2026-12-02 G3/LSP 与 CI flatc 后续实施状态

| 原计划项 | 进度口径 | 当前结果 | 证据 / 限制 |
| --- | --- | --- | --- |
| G3 文件真实归属 | 仍为 1/2；本轮不增加 70 项分值 | LSP 未登记物理文件路径已按真实 content scope 选择 owner；use-site 只参与真实候选消歧。KotlinParityGatekeeper 静态复审 ACCEPT。 | 后端排除任务图 dry-run 成功；实际 LSP 定向测试在 :compiler:frontend:compileKotlin 因排除模块符号而停止，测试未启动，G3 保持 OPEN。见 [SHA 与日志](../validation/cjmp-resume-20261202/lsp-targeted-a615939c1/README.md)。 |
| CI flatc 路径冲突 | 不计入 70 项功能进度 | configuredFlatcPath 指向 task 自己的 flatcPath 输出；相同 normalized absolute path 时不再注册为 @InputFile，由 task 校验并复用现有输出。子代理静态审查 ACCEPT。 | 同路径强制执行、同路径重复 UP-TO-DATE、不同输入路径三种定向任务日志及 JDK/Gradle/flatc 版本见 [验证记录](../validation/cjmp-resume-20261202/flatc-ci-fix-local/README.md)。PR #20 的 GitHub Actions 复验待完成。 |

本记录只登记实现与受阻的运行验证，不重算原 70 项总体百分比，也不关闭 G3、SOURCE S0–S7、P0–P10 或其它计划余额。代码和 CI 配置修复归入保持 Draft 的 [PR #20](https://github.com/lin-qingying/cangjie/pull/20)。GitHub CI 的 runner、workflow、权限、环境、触发和产物反馈问题会单独调查；CI 测试断言结果仍按测试证据记录。

> 2026-11-27最新[正式消费修订](cjmp-source-consumer-repair-20261127.md)：r32-a真实544/522/22、SOURCE18及copy46全部通过，finally26因worker堆耗尽未报告；r33完整FullId/正式Object/真实BODY/receiver角色修订继续新冻结验收，不按旧局部绿关闭原70/P0–P10，H6排除分母和v10待办保留。

## 2026-11-24 SOURCE 原symbol文件归属与配置SDK复验

[生产与独立证据接续](cjmp-source-owner-continuation-20261124.md)：provider原symbol文件合同全集迁移、SOURCE实际文件调用、四个双parser前端回归已落地，限定源码PASS。4f723f48在真实SDK搜索环境下实跑169项159通过/原10失败，SOURCE32包含原14/StoredMember四项且32/32；完整前端92为82/10，十五原XML独立归档。9991选定输入两端SHA不变，SDK84观察SHA原值；未合并旧57或未配置SDK140/45窗口。早轮环境漏设与全部失败明确保留，未删guard或改正确期望。共享父图完成产品/缺Object结构化诊断/退休phantom根、完整classifier比较batch及原70/P0–P10仍OPEN。

## 2026-11-23 两段式前端集成验收边界纠正

92项属于当前直接前端流水线门，不因CLI程序后置而跳过。原annotation来源判断已修；9025d837独立8/8，6a4e4995完整92为82通过/10失败，联合canonical8＋PSI SOURCE7为107项97通过/10失败，0错误/跳过。输入10034/SDK84前后同SHA、完整原XML保存；旧时点与新窗口不累计。剩余扩展/member/initializer/constant/enum产品继续实施，SOURCE双parser矩阵另补验。具体修改、全部失败和下一完整API合同见[前端接续](cjmp-frontend-integration-continuation-20261123.md)；原70项和总目标未关闭。

## 2026-11-23 关机前进度与接续

唯一实现树为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`，HEAD 为 `b4dd742d589e4b5ee6592d454634c44f634df08a`。生产与测试修改已落盘。原 70 项、P0–P10 和完整 SOURCE→CJO→正式消费仍开放。H6 排除余额保留分母，v10 待办继续独立保留。最新生产接缝和既有失败原账集中在[控制目标与 H9 接续](cjmp-source-target-continuation-20261122.md)。

- **正式 CLI 与 H9。** 真实 1.1.3 SDK 下，完整 CLI 窗口依次为 63/92、76/92、78/92，最新完整窗口 `e2b220bb` 同批超类型相关 19/19。后续 `4cc13ac0` 通过定向 CLI 3/5、providers 35/35，HMPP 重复 CJO 合并已通过。`6b192fc2` 定向 CLI 4/5，新增通过带真实 Block、局部声明和类型参数重绑的泛型正文重导出。固定 1.1.3 两阶段探针证实 `@Frozen identity` 在两个 CJO 中均有非零正文。剩余 common-only 名义成员用例因 common/specific `Box` 重复登记失败。最新保存计划已按同一加载包来源及已选 counterpart 投影 CURRENT 声明引用，等待行为结果。 [完整 CLI 原账](../build/cjmp-formal-consumer-20261122/h9-e2b220bb-results.json) · [归属原账](../build/cjmp-formal-consumer-20261122/h9-owners-4cc13ac0-results.json) · [泛型正文原账](../build/cjmp-formal-consumer-20261122/h9-generic-6b192fc2-results.json)
- **SOURCE 与加载身份。** `3c42fb22` 的 SOURCE/canonical 回归 28/28，含原 SOURCE 18 项。该批序列化停在旧测试 API 编译，之后四处合流调用已迁移，原断言保留。`c16e30f2` 的统一 encoder 和快照 22/22，含两个实际 binder 共享同一 CJO 字节且保持各自声明身份的新用例。词法捕获按物理声明体登记，合并成员只参与输出包含关系。TypeAlias 保存阶段按原生顺序写 RHS 和自有泛型。 [SOURCE 原账](../build/cjmp-formal-consumer-20261122/h9-source-3c42fb22-results.json) · [序列化原账](../build/cjmp-formal-consumer-20261122/h9-flow-c16e30f2-results.json)
- **DFA。** `0af8f905` 的 tuple、赋值、Context、只读能力定向 24/24，原 Context 的计数和快照断言通过。`0c5ac478` 实跑 62 项，60 通过、2 失败。后续将单向 alias 的登记与变量登记分离，并用真实固定类符号和完成值构造 receiver 地址迁移用例。该修订待复验。完整 Value/SSA、tuple 写入与参数投影、跨根借用、库 enum F 和正式分析就绪仍开放。 [Context 原账](../build/cjmp-formal-consumer-20261122/value-context-0af8f905-results.json) · [Flow 失败原账](../build/cjmp-formal-consumer-20261122/flow-ownership-0c5ac478-results.json)

关机前队列采样显示 `307998f7` 正在执行序列化和 Context 回归，`71b838a9` 等待真实 SDK 的 H9 CLI 定向五项，`ecd64743` 等待最新源码的 SOURCE/canonical 28 项。接续时以队列终态、实际窗口 XML 与当前源码为准。关机中断或未执行的检查不得计为通过。各验证窗口分开计数，旧失败和源码拒绝保留。

## 2026-11-23 赋值事件、mini 映射与真实 NamedFunction fork

最新[赋值事件接续](cjmp-assignment-occurrence-continuation-20261123.md)：092c9286实际415/415，serialization369＋SOURCE/canonical/negative28＋resolve18（新10项），53原XML无损逐SHA与ledger复核；10032输入/SDK84前后同SHA。精确owner/path、共享Assignment快照克隆、首次/二次mapper、声明/root/loop/稳定性查询及正常NamedFunction/default helper fork已接入。f52的58/49/9、a328的59/58/1与本轮新增负例的错误输入修订保留，已有正确repository期望未改。第三源码门仅接受本片；完整value/SSA/Binding、normal/mini/replay运行顺序、typed setter全链/Source canonical格式、正式CLI/LL及原70/P0–P10仍OPEN；不累计重叠窗口或提前销原整项。cjmp只读核对ACTIVE、每10分钟，本轮未修改定时任务。

> 最新包装补充实际49/49、SOURCE联合405/405，10030输入/SDK84同SHA及52原XML证明见[生命周期接续](cjmp-dfa-lifecycle-continuation-20261123.md)。不以局部通过关闭完整value/payload/G3或原70，不增整项分数、不改H6分母，v10待办继续不阻断授权实施。

> 2026-11-23最新[公共DFA接续](cjmp-dfa-lifecycle-continuation-20261123.md)：43/43、SOURCE联合399/399、10030输入/SDK84同SHA及52原XML无损核验。旧漂移/失败/REJECT全部保留；完整value-generation/tuple/payload与正式消费未闭，不增原70整项分数、不缩H6分母，v10待办不阻断其它授权工作。

> 2026-11-23最新实际48/48、SOURCE联合377/377，10028输入/SDK84同SHA、48原XML无损证据见[G2/flow接续](cjmp-g3-flow-variable-continuation-20261123.md)。保留旧失败、SDK跳过与源码REJECT；G3真实analyzer/Flow消费、完整SOURCE/原70/P0–P10仍OPEN，不增整项分数、不缩H6分母，v10待办不阻断其它授权工作。

> 2026-11-22最新实施窗口见[控制目标接续](cjmp-source-target-continuation-20261122.md)：实际SOURCE/SDK/serialization/copy/snapshot联合397/397，解析边界另21/21，前后输入/SDK同SHA及47+3原XML无损核验。G1/G4与target可重绑获限定源码ACCEPT，旧真实失败和未执行的resolve编译窗口全部保留；完整G2/G3/enum F/readiness、SOURCE及原70/P0–P10不关闭、不增整项分值。H6排除余额保留分母，v10待办不阻断其余授权实施。

## 2026-11-22 完成记录、普通正文与正式内容入口联合验证

252ed380真实395/395、无失败/错误/跳过；完整serialization300、SOURCE/consumer/canonical28、snapshot/payload40、owned-copy27，含ordinary12/原SOURCE18/SDK5。10033源码与SDK84前后同SHA，46原XML132340字节无损ZIP逐文件验证；[正文接续](cjmp-source-body-continuation-20261122.md)顶部列全部实现、失败窗口与下一工作。正式provider body/initializer能力已接，getter被动，LL工厂已注册；LL依赖编译仍因decompiler旧P字段/缺Catch/Command失败。统一原Jump/target/for候选未应用、共享occurrence/RootHeader跨根borrow/CFG/readiness/CLI/LL/P0/P10与原70完整余额继续OPEN。不增加整项分数、不缩分母，H6/v10边界不变。

## 2026-11-22 普通 SOURCE33 与共同 Pattern 正在实施

[正文接续](cjmp-source-body-continuation-20261122.md)保存 a5afc993 正式生成完成/tree编译失败、263ed075 测试编译失败，以及最后真实383/11窗口。旧四表达式 reader 已由共同33角色入口替换；重复 Native P 生成源已合并，全部 raw/resolver/source/checker/CFG 与被动快照 getter 尚未完成。新5项 body 测试未编译/运行。新源码门继续 REJECT，不增加原项分数、不关闭完整 SOURCE/70/P0–P10；H6/v10边界保持。

## 2026-11-21 省略签名与正常候选批次

[真实接续](cjmp-source-signature-continuation-20261121.md)记录正式binder签名原子产品、普通FuncTy校验、partial empty F、调用/函数引用候选筛选及首轮REJECT四点修复后的限定源码ACCEPT。06ac310a实际373项370通过/3失败，原SOURCE18、新consumer2、canonical8、snapshot40、copy21通过；9917同SHA，135924字节原XML同窗口。完整annotation/PRE组件/FINAL PSI输入三失败继续修复，前轮generated owner冲突不按本轮绿关闭。全部历史未提交修改保留，原70项/P0–P10、H6排除分母与v10待办不变；不增加整项分数。

## 2026-11-20 统一 encoder 与真实保存计划继续实施

6c0fcd16实际361/8失败，原SOURCE18/18、snapshot40/copy21通过；13新用例实际执行，139357字节原XML全在窗口。[最新接续](cjmp-source-unified-encoder-continuation-20261120.md)保存第三gate的branch事实/分类只读/vector重复项拒绝，修订与第七编译进行中。正式annotation Block材料化和partial type0库加载等实际失败保留，原70/P0–P10不按SOURCE切片关闭。

[第二联合证据](cjmp-source-unified-encoder-continuation-20261120.md)：9bcefba2实际348/3失败，原SOURCE18恢复18/18、snapshot/payload40/40、owned-copy21/21；9913同SHA、原XML128078字节全在窗口。第二gate继续REJECT完整INITIALIZED和loaded依赖的DFS/PreSave，后续三项及外部family成员输入边界已修、13独立用例合入，第五编译待终态。保持原项分母、H6排除余额及v10待办，不按此切片关闭目标。

[最新生产/审查/终态](cjmp-source-unified-encoder-continuation-20261120.md)记录统一 SOURCE/imported canonical encoder、Preparation 格式/依赖/保存事件冻结、header-only 子图、宿主常量身份及每次 use 的存储类型。955eeb4a实际287/9失败，原SOURCE16/18；36原XML130450字节全属窗口。first-gate仍REJECT R3/R4/R6/R9，后续修订已落盘、第四编译/第二gate待终态，不据局部认可增加原项分数或关闭SOURCE/70/P0–P10。旧SDK266与其它历史窗口保留，不能证明新字节。

## 2026-11-20 统一常量/精确类型/SDK联合266项终态

- CfirConstDeserializer统一VarInfo/Pattern/allValues，context v identity/根header→值队列及同次完成发布；binary16/UInt64/Tuple/VArray/共享循环/坏槽重试实际验证。字段按actual classifier ownTP→实参实例化，每个Composite入口/cache回边核实际赋值兼容；不改canonical字段或用Unit补type。
- CJO symbol创建时取得stable fixed tag，TP/Generic身份先登记，bounds/header显式完成；nominal kind/FullId核验、源码user/String/constructor及标准throw/catch roots传播真实symbol。TypeContext/typeAware/alias使用actualtag，不后写旧tag、不加ClassId相等bypass。首R1–R4及后B1–B3拒绝均实际修订；第三gate限定静态ACCEPT。
- 8121a14a实际DONE0、266/266无fail/error/skip：完整serialization236（新20＋配置SDK5）、原SOURCE18、typeAware12；9908同24E2A85BE3BEAC5ABD0ED121DDFE758DA25AB353DFCA60492DDE9781F2074AD5，SDK38cj.d/46cjo共84同47422485EEA657F75E6AF28010A18E192A84CF88894A94D5A00BC59671C941A2；34原XML104652字节全部属窗口/无损核验。全部red/编译失败/SOURCE String及throw回归/修订路径见[接续](cjmp-source-values-continuation-20261120.md)，多轮不拼计数。
- 固定native不写VarInfo.value/allValues/ConstPattern SOURCE values；新v池是typed schema产品，不伪称官方源码产物。下一统一source/imported canonical encoder及正式ordinary/common/depends-on/CLI/LL；全S5/S6、其余原前端/P0/P10/版本门仍OPEN。原70项不增加整项分数，H6排除分母/v10待办不变，goal active。

## 2026-11-20 SOURCE拥有闭包/F绑定联合99项终态

- 新 owning plan、context F registry、header-first local/TP/helper/匿名参数、独立initializer/Return域、property/binding canonical身份与类型owning屏障已实际接入。body0匿名F保留真实header/参数/身份；纯header索引不读取borrowed正文target，SOURCE仍严格验证。原12/99中的正确SOURCE源码/表数/类型/目标期望未修改。
- 修改前c94ac244为8/8失败；首编译3d134045失败、169f12b5编译成功；首联合fbfbcde3实际80/80通过但SOURCE18测试编译失败未执行。全部窗口独立保留，不能与后轮拼接。snapshot类实际34项，不沿用旧30预计数。
- 最后c1cb0c46实际DONE/exit0、99/99、无失败/错误/跳过，含owned12、公开6、类型13、位置10、原SOURCE14+4refs、providers34+6；9907前后同EF745B2CBD3C9C256AF18EDB14ABF29E792FC9F5D3002DCB61C79547BFCCFFEC，10原XML22115字节均在真实窗口且无损核验。第三独立gate消除R1–R3/R2-H指定拒绝，有限ACCEPT；[接续及全部证据](cjmp-source-owned-closure-continuation-20261120.md)。
- 下一统一VarInfo/allValues/SOURCE typed值材料化、binary16与真实classifier/字段/失败发布；固定native writer不写VarInfo.value/allValues，ConstPattern SOURCE不写values，新v池例不冒称官方源码产物。统一encoder退休legacy、正式跨模式/CLI/LL消费、其余原前端/P0/P10/版本门仍OPEN；原70项不增整项分值、H6排除分母和v10待办不变，目标active。

## 2026-11-20 SOURCE公开载荷批次47项终态

[公开载荷接续](cjmp-source-public-payload-continuation-20261120.md)记录同一SourceGraph公开named/body0 F header、header-only能力、完整StringKind、selector非拥有关系、精确位置/constant owner binder修订。d9fa41cd实际47/47，9905输入同SHA，七原XML真窗口无损保存；JString按固定native/cjc证据保留Invalid错误恢复，未伪造core类型或降低旧fixture。完整S5/S6、owned closure、跨provider/cache/tag失败发布与跨parent专用验收仍OPEN，不以该批绿色增加原条目分数。

## 2026-11-19 正式SOURCE18消费与G3生产owner子要求交付

SOURCE第五窗口6c839ad6真实18/18，包含原14与4新reference；新six-fixture两parser经fresh CJO、公开frontend和实际Library provider读typed完整正文、target/position/control，9899同SHA、四真窗口原XML。[最新decoder接续](cjmp-source-decoder-continuation-20261119.md)保留完整Gate拒绝、所有失败、constructor owner self／native retType／t池身份合同；整项H1/H9/S5/S6及R5不关闭。

G3 a35c5d7a真实7/7，9904同SHA、原XML2353字节真窗口；生产standalone先真实contentScope/根优先级再候选身份消歧，必要decompiler括号类型依赖已修并完整编译。[G3接续](cjmp-g3-ownership-continuation-20261119.md)保存实际代码/fixture/证据及LSP/LL等整项余额。C4/D5、E7/E12固定源码与正确数据准备已并行落盘；[交付板](cjmp-source-delivery-board-20261119.md)按原ID/consumer集中下一产品，不增整项分数或总体百分比。

## 2026-11-19 S5类型恢复与正式provider验收

[类型decoder接续](cjmp-source-decoder-continuation-20261119.md)保存Type(28)、TP两阶段身份、独立原constraints/final bounds、同代snapshot选择及原子完成缓存。a26341c6实际73项70通过/3原有跳过，原SOURCE14与新类型图13全过；9894输入同SHA，十一真窗口原XML完整保存。首次55的一项Builtin正确期望失败已修，不改期望；R1/R2限定gate通过，最后Builtin独立复审服务502无ACCEPT。完整S5/S6、T6/strict capture、原70前端/P0–P10余额继续OPEN，不增整项分数或整体百分比。

## 2026-11-19 SOURCE48与真实catch类型槽验收

410451a5当前7282输入同SHA68FBA2…、10原XML真窗口，实际48/48。原SOURCE14及扩展SOURCE18、Alias/ABI4、TypeUse16、C extras10再次通过；catch语义前缀/原TypeRef尾槽独立编码。前一f614538d48、6a7fdb7f227/215及59b38753漂移窗口各自保存。[最新接续](cjmp-source-type-use-continuation-20261119.md)区分已验证产品与继承H1–H3/D1/D3/K01/Generic/strictCapture/S5/S6余额，原70前端/P0–P10未计新整项分数或完成率。

## 2026-11-19 TypeRef来源、Alias角色与冻结TypeUse候选

[最新实施记录](cjmp-source-type-use-continuation-20261119.md)绑定新增来源/Paren/公共原型、实际Alias/ABI套件、a39e14e2真实两失败与独立TypeUse候选输入。版本断言已越过，Alias RHS仍Type/Tuple不符；G2/G7来源复审拒绝保留。providers/serialization新候选已编译，首轮行为尚未终态；历史184/29不代替当前字节。完整S4/S5/S6与原70项前端/P0–P10均未据此关闭，不新增整项分数或整体百分比。

## 2026-11-18 ordered type 输入与声明self验收

5167314c当前候选真实176/176，S0定向39，原SOURCE14仍14/14；6845输入同SHA、17原XML37302字节全部真实窗口。[证据](cjmp-source-helper-20261117/source-ordered-type-self-176-results.json)及[接续](cjmp-source-ordered-types-continuation-20261118.md)区分已有冻结输入/self声明编码和仍开放的统一type encoder/fixed投影、Generic/Alias/RawArray语义、decoder/正式消费及原70前端/P0–P10，不新增整项分数或总体百分比。

## 2026-11-18 loaded-snapshot身份扩大验收

5a657814实际173/173，6843输入同SHA，17原XML36710字节全部真实窗口。[完整终态](cjmp-source-helper-20261117/source-snapshot-joint-173-results.json)与[实施接续](cjmp-source-snapshot-continuation-20261118.md)保存snapshot/domain/raw index全memo迁移、readonly、输入冲突和helper真实isTopLevel修订。仅loaded-snapshot身份源码门ACCEPT；原SOURCE14仍14/14，完整S4类型/encoder、S5/S6内容恢复/正式消费及原70前端/P0–P10未关闭，无新的总体百分比。

## 2026-11-18 Native空类型向量修订

2ab24d31实际43/43（CjoPackageWriterTest 25、SOURCE18）通过；新字节下原SOURCE14再次14/14，6841输入同SHA，5原XML9209字节全部在真实窗口。[证据](cjmp-source-helper-20261117/source-type-empty-vectors-results.json)。仅补native拥有参数vector的类型角色和Generic上界present-empty；完整冻结类型/身份/统一decoder与正式消费及原70前端/P0–P10仍未闭合。

## 2026-11-18 原SOURCE14完整绿色窗口

f90e054a联合101/101，原SOURCE14实际14/14、新四官方引用4/4、copy19、S036、canonical8、helper18及原负例2全部实际执行；6841输入同SHA，完整原XML全在窗口，[逐case证据](cjmp-source-helper-20261117/source-pattern-reference-joint-101-final-results.json)。14/14不关闭完整SOURCE/P8/E6/G1；[codec接续](cjmp-source-codec-continuation-20261118.md)保留S3/S4类型与身份/legacy路径、decoder/正式消费和原70前端/P0–P10全部未验范围，未发布新整体百分比。

## 2026-11-18 SOURCE正式writer及父类型/模式产品

[codec接续](cjmp-source-codec-continuation-20261118.md)记录三池、真实call/access最终发布、PCLA重映射、普通Array getter绑定、局部VarWithPattern产品及固定111条引用。e536b091 SOURCE18为16/18，5f85cfe7联合101为99/101；原SOURCE14为12/14，新四4/4。6841输入同SHA与真实窗口XML已保存。最后writer空名称规则正在复验，未预记SOURCE14绿；S3/S4完整、decoder/正式消费及原70前端/P0–P10余额全部保留，无新整体百分比。

## 2026-11-17 canonical最新联合97回归

queue `b07922fa`实际97项87通过/10原SOURCE正文失败，canonical8/8、copy19/19、metadata36/36、helper/lambda18/18、原负例2/2、SOURCE4/14；6834输入同SHA，12原XML61,265字节均在窗口。[逐case/压缩原XML](cjmp-source-helper-20261117/source-canonical-regression-97-results.json)。随后SOURCE生成origin修订尚未复验；S0 canonical接入、S3完整、统一encoder/decoder及正式消费继续OPEN。未增加原条目分值；新S3审查两次服务限流均无ACCEPT。

## 2026-11-17 canonical SOURCE生产候选

[实际接续](cjmp-source-canonical-continuation-20261117.md)记录独立SOURCE typed图、语义生产器与新八项测试。当前SOURCE基线真实4/14；首轮canonical真实0/8，数字拼写修复后第二轮真实4/8，controlFlow与资源Try两parser通过，6834输入同SHA。函数值base与写下标两类生产错误已修并启动第三轮，未预记通过；冻结、encoder/decoder、正式消费和S3完整仍OPEN。未改变正确fixture/旧CJO期望、回退phase或写空CFG，原70项分值不增加。新S3审查服务限流没有产生ACCEPT，不能将旧限定审查移用为新候选通过。

第三轮`9a358f0e`已真实6/8、退出1、6834同SHA；declarationsCalls新增两parser通过，余conversions两项仍停在Array get类型快速路径缺绑定。已在SOURCE语义生产层按真实scope/完成实参类型补get图，最新`f0891368`/67842仅定向两项正在运行；不拼不同轮次、不预记全绿，原SOURCE14和完整S3/S4–S7继续OPEN。

## 2026-11-17 默认参数/lambda定向终态核验

- queue `d6c71a37` 已DONE/退出0，真实窗口2026-11-17T10:36:07.347Z至10:38:50.700Z；复制19、metadata36、生命周期18、原负例2共75/75，无失败/错误/跳过。新四late/OBL/PCLA全部通过；六原XML15,334字节全部在运行窗口，6826输入SHA与事前冻结一致。[逐case/完整压缩原XML终态](cjmp-source-helper-20261117/front-default-final-75-results.json)。旧session54359已不可读取，没有伪造完整终端文本。
- 当前只验收原CJMP前端必要依赖切片；本轮不包括SOURCE14，十个正确完整正文失败保留。S1/S2完整、R5、canonical/统一codec/正式前端消费、原余额与P0/P10仍开放，不因75项绿色增加原条目分数或发布新总体百分比。旧71/75与新四失败均保留为对应历史时点。

## 2026-11-17 最新范围与前端核算

当前原前端定向集`b34f3365` / 59756实际71/75，6826输入同SHA、6XML21719字节全部真窗口；新四依赖保持严格失败，旧14 lifecycle/copy19/S036/原负例2仍通过。随后已修actual CfirArgumentList阶段遍历及目标candidate已有结构化initializer错误漏记，新四行为未预测。[账与证据](cjmp-frontend-subset-audit-20261117.md)。最新scope按原70前端子集执行，Kotlin/官方逐ID映射文件已引用，不将旧91.22或该切片94.67替代总完成度。

- 当前目标是原CJMP70项/P0–P10的前端部分，不是全编译器/全语言前端；排除CHIR/LLVM/JVM后端转换/代码生成、链接、机器码执行、后端inline/实例化。前端泛型实例化后成员/签名语义、原CJO/SOURCE完整前端交付仍保留。[逐项前端映射/剩余/验收](cjmp-frontend-subset-audit-20261117.md)与[机器账](cjmp-frontend-subset-20261117.json)覆盖70/70原ID；H6为混合，旧后端子要求排除，不删其前端门。
- 原总账57历史整项、12部分、C3零仍保留；旧91.22不是现在前端完成率。新前端完整验收不能由旧分子直接扣后端换算，因为SOURCE/LL/版本附项尚未覆盖。当前不伪造新总体百分比，逐前端子要求真实闭合后计入；已确认前端余额C3/C4/D5/E6/E7/E8/E9/E12/F4/G1/G3/G5，H1/H9/H10/H13附项及H6前端/P0/P10门继续验收。
- default/helper十四项曾双parser14/14，源码产物切片仍4/14。当前新四late/OBL/PCLA必要依赖失败，近似器owner boundary已源码限定接受并消除null crash，剩余late nested IMPORTS和choose ambiguity保留正确期望，继续修。通用resolved-copy R5全框架扩展必须证明实际原前端消费者必要性，已有实现与REJECT边界保留，不删除或计完成。

## 2026-11-17 SOURCE helper 生命周期实际验收，R5完整仍REJECT

- 最新 [生命周期接续](cjmp-source-helper-lifecycle-20261117.md)记录生产接线、固定源码、官方cjc新fixture证据与逐窗口ledger。唯一工作树、历史修改及原70项/P0–P10保留；没有回退或联系停止会话。
- 92a8a98c最终75为65通过/10失败：copy19、S036、lifecycle4、SOURCE4/14、原负例2；6816输入同SHA、10真窗口XML。扩大987b2d25的85为69通过/16失败，新十项中四通过，六项暴露PRIVATE→LOCAL、实例receiver缺失与嵌套phase三个根因。
- 三根因修复后cddf93bb实际30为20通过/10旧SOURCE失败：lifecycle14/14、SOURCE4/14、原负例2/2；6824输入前后同SHA、7真窗口XML47805字节。未修改正确fixture/期望，copy/S0不与此30重复计数。
- R5新增要求/完成产品、正常If/短路/mini/wrappedlambda/consumer guard与完整Flow拒绝门，resolve/LL实际编译。独立11项REJECT仍是接续队列；fullDFA、全域staged子图/原子发布、写回一次、guard/正式消费、LL宏和S3–S6未验收。十四生命周期不闭S1/S2/R5或原条目；分数及H6/v10边界不变。

## 2026-11-17 生成器与复制层 R1–R4 实施接续

- 从指定工作树交接候选继续修订，正式generateTree已退出0，生产/两raw/依赖闭包已编译；未重应用旧patch、回退历史修改或联系停止的会话。
- 手写expression/常量值图、注册key拥有/借用分类、candidate拒绝、typed符号/target/singleton与窄类型合同已修。独立复审第一次认可R1–R3并拒绝五处R4漏洞；五处修订后再次限定接受R1–R4源码门。R5完整分析重建和R6生产接线、完整S2仍OPEN。
- 追加五处R4修订前的tree14/14已真实通过；S0＋原SOURCE联合50项为36/36＋2/14，38通过/12失败、零errors/skipped，6815选定输入前后聚合SHA一致。七份原XML及逐case结果/queue终态见 [复制层接续](cjmp-source-copy-repair-20261117.md) 和其中verification.json。tree14是独立前轮，不能重复拼入联合50项；追加五回归后的19项复验单独取证。
- S1的construction metadata seal前挂点、provider/helper outer登记、TYPES/STATUS专用入口、BODY真实词法outer与LL lazy物化边界已读取，随后直接接续完整生产实现。原SOURCE十二失败、正确fixture/表/边/非零正文期望均保持；原70项分值和S1–S7关闭状态不因复制层局部通过改变。
- 最终R4修订已由`d1d9cdfe`实际19/19验证；随后`a7aed1e9`同代联合69项为复制19/19、S0 36/36、SOURCE2/14，57通过/12失败、零errors/skipped。6815输入前后聚合SHA一致，七原XML63248字节全部处于真实queue窗口并解压验SHA；见 [最终R4证据](cjmp-source-copy-20261117/r4-final-verification.json)。此前14/50项是历史窗口，不与本69项重复计数。

## 2026-11-17 新会话实施交接，S2 候选仍未验收

- 用户要求当前工作先落盘，在新会话继续实施；完整交接正文、13文件长度/SHA状态快照和生成器原终端见 [交接记录](cjmp-framework-handoff-20261117.md)。本轮只记录/核对，不修改生产实现、不重跑行为测试。已停止的其它会话不再发送消息或等待冻结窗口。
- S2九文件候选已应用；最新独立审查REJECT完整S2，具体R1–R6为手写concrete/常量值图、属性拥有与借用、Candidate降级、typed符号/target/singleton合同、CFG与BODY分析就绪、实际生产接线。仅有generated覆盖及两遍结构的限定认可；六手工造树测试未通过实际执行，不计验收。
- 生成器queue0de51aab于2026-11-17 01:49:58（Asia/Shanghai）实际DONE/退出1，tree-generator:compileKotlin报告OwnedGraphCopyPrinter的typeName未解析和typeRef无法smart cast；generateTree未完成。01:53:13核对queue PID22828已不存在。本轮恢复完整终端，实际命令还含undefined&，不可冒称沿用了历史正确环境。
- 历史91906的54/54、32522的providers36/36及原SOURCE2/14、41368的E9 30/34分轮保留；未用旧报告证明新S2通过。原源码/严格期望/十二正文helper失败未改。E9拟议rawCallableSignature/rawExtendSignature生产字段未在本次源码搜索中找到，不把讨论当完成，原始签名余额继续OPEN。
- 下一实施入口按 [完整SOURCE关闭清单](cjmp-source-chain-delivery-20261116.md) 修S2生成器与完整合同，交付S1绑定前helper、正常TYPES/STATUS/BODY、S3 canonical图、S4/S5 codec、S6正式消费和S7原条目验收。原70项57历史整项/12部分/C3零、447/7÷70＝91.22%实现估算不变，全面验收未完成；P0–P10及所有原余额保留，H6排除余额不实施不加分，v10暂缺不阻断授权实现。

## 2026-11-16 SOURCE 冻结 payload、绑定与嵌套值协议

- 上一 goal turn 属于已验证进展；本轮在同一 CJMP 工作树继续原 SOURCE30/完整正文图/独立默认 helper 范围，未缩小原70项。先实际82340复验原14项，2通过/12失败、0错误/跳过；4,104选定输入无漂移。八个正文仍停在 walk/calculate/evaluate/recover，两个 DEFAULT body 停在 value，两个 helper 声明闭包为5/4差异，原SOURCE源码/期望未改。
- 已为 providers 的同代 `CfirExportSourceElement` 增加完整当前CFIR节点角色 payload：Block有序声明/表达式槽、固定nullable槽、真实receivers/操作/参数表/绑定、Return/loop目标、patterns、annotation、smartcast、range与effect等事实独立保存。节点对象仅是本代身份；SOURCE准入/发布后校验使用同一无解析、无desugar、无helper生成的捕获函数。span保存offset/kind，只为literal存拼写，避免每个语法祖先重复持有整段正文。CFIR角色不等于原生CJO tag；缺直接CFIR模型的PrimitiveTypeExpr/PointerExpr等、is/as及range等canonical生成仍由后续语义生产负责。
- ResolvedArguments冻结nullable original identity与有序value/context映射向量，Call/Annotation引用同一argument-list产品；只换mapping value即可使校验拒绝。AppliedReference单独保存isFunctionValue及symbol/bound/target/应用后签名。常量值以opaque对象identity memo+BFS生成独立不可变records，保留真实field/constructor symbol、object identity、重复引用与cycle，不重求值、不结构合并对象。annotation.view完整复制entry标量/借用引用/坐标，match缺失文本列表独立冻结。Library通用factory先检查isBound再读cfir，SOURCE绑定要求保留在来源准入域内。
- 共享tree层为手写ThisReceiver/InaccessibleReceiver、SmartCast补齐实际来源拥有边，捕获器没有新增私有补遍历；this引用本体进入统一快照，SOURCE未绑定状态按真实前置条件拒绝。新Snapshot测试覆盖同一reference内A→B重绑；独立六用例覆盖value-only binding、函数值角色、嵌套可变别名、对象共享/cycle、annotation/match内容和Library未绑定symbol。
- 32522 / queue4c1ab0bd实际一次联合50项：providers **36/36**（snapshot30＋payload6）、原SOURCE **2/14**，合计38通过/12失败、0错误/跳过；4,107选定输入事前/终态无漂移，6原XML59,812字节完整归档并解压长度/SHA核验，全部位于实际队列窗口。证据为 `psi/build/cjmp-verification/20261116-cjmp-source-graph-codec/binding-closure-{inputs,terminal}.json`。首稿28776错误仅为ConeDiagnostic导入，行为未运行；修正后89398实际snapshot29/29且serialization编译通过；39144独立R1–R4生产/serialization编译通过。各轮分别归档，不拼重复次数。
- 固定Kotlin/官方v113职责与30类/辅助记录/Return-Nothing/helper clone-rebind合同见 `source-graph-kotlin-map-20261116.md` 与 `source-graph-native-contract-20261116.md`。原payload静态R1–R4拒绝项逐项修订，receiver闭包G1得到限定静态ACCEPT；原报告保留。该限定验收只覆盖CFIR冻结输入协议，**完整native canonical图、SOURCE encoder/decoder、统一声明/表达式预留回填与DEFAULT helper仍未完成**，本轮没有把选中的正文改为body=0或以模型测试替代原14项。
- 原70行仍57历史整项、12部分、C3零，447/7÷70＝**91.22%实现估算**，全面验收未完成，不增加原条目计分。原13余额/P0–P10、源码/库快照身份、SourceRegistry/fileID、49版本、WARNING/DIAG_REPORT、overflow/非同构推断和全量CFIR/API/IDE/v10门禁保留；H6排除余额保留分母，不实施、不计完成。目标active，继续原生canonical图及完整codec。文档修改后另实际执行validateDocumentation，终态独立保存。

## 2026-11-16 新会话接续：重型 scope 与来源边界限定验收

- 从会话“继续 cjmp 实现”接续，唯一实现树仍为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`，HEAD=`b4dd742d589e4b5ee6592d454634c44f634df08a`。D 主仓库与 external 未修改。原 P4/D5、关联 P6/E8 的完整范围保留；下方较早“重型缓存尚未实施”描述是历史状态。
- 重型 raw、canonical declared/memberSnapshot、substitution/static/upper-bound/alias 外围产品和 phase stamp 进入同一 owned storage 完成代。provider 先准备有序父输入，再注入 raw；名字查询复用已有父 scope。跨 producer 的依赖使用独立 Epoch 集合保留矛盾代次，snapshot/索引回调后、memo 命中前及产品发布后核验全部真实输入；旧代精确退役，不清空 peer storage、不创建新 ScopeSession 兜底。
- TypeAware 的实际 sources/完成 stamp 与 canonical subtype 依赖分开登记。alias 本体、属性和递归子类型只读所选 symbol/RHS supplier；缺产品保留未展开 alias，scope 分类器、provenance/dispatch 和非名义 target key 不再读取节点旧 expanded metadata。extend 适用性、owner mapping、nominal/interface 父发布输入和既有 peer helper 均贯穿实际来源。父表在 provider 内准备并合并依赖；先使用同一匹配器过滤索引桶中不适用的 owner，保存代换后准备接口，不把约束失败变成必填异常。原 package relation/disposition 分支保持。
- 接续先修类型展开 callback-last API，以及 class-like 的 CfirTypeParameterRef/真实 symbol bounds 输入。旧 lifecycle fixture 的 dispatch receiver 在不可变签名创建时登记；SOURCE fixture 使用实际 ONLY_DEFAULT_CHECKERS。新增 alias 缺产品递归用例、selected Alias=A/canonical Alias=B 的 typed/直接成员用例，以及缺 MissingAlias 仍携带旧 A 的真实 public scope 入口反例。属性重写不保证对象指针相同，断言核验 alias 类型、ClassId、实参及保留字段；仓颉源码和已有诊断断言未改。
- **91906 / queue 6a374215 实际一次联合 54/54**：tree 9、providers 18（lifecycle4＋fakeOverride14）、resolve22、真实 LL extend dependencies5，0失败/错误/跳过，退出0。4,104 选定仓库输入事前冻结且终态无漂移；7原XML共12,895字节均属于实际队列窗口，gzip解压长度/SHA和合计已独立核验。证据为 `psi/build/cjmp-verification/20261116-cjmp-heavy-scope-cache/resume-scope-selection-{inputs,terminal,verification}.json`。相关 frontend、两raw、checkers、serialization、Analysis CFIR/LL及测试闭包实际编译；这不是这些模块全部行为套件的验收。安装依赖/SDK不属于本轮冻结域，未宣称SDK行为或全面API/IDE通过。
- 所有失败轮次保留：96030为callback签名编译错误；71734为参数引用模型编译错误；29543为缺导入，终态采样工具超时；41070实际tree9通过但providers/LL测试编译失败，其事前冻结工具产物无效，明确只作终态采样，不声明无漂移。原工具失败文本与索引在 `resume-evidence-collection-failures.json`。30151实际32项31通过/1失败并伴resolve测试编译失败，唯一LL异常来自提前准备不适用owner；15160实际54项53通过/1 alias指针断言失败；37347独立resolve22/22。后三轮各自4,104输入无漂移、原XML完整归档；不把多轮重复计数拼为91906结果。
- 固定 Kotlin `3c7a5041f238102285764d370665f56f587f9dc4` 与官方v113 `14276740ffec1262b81b6b5236b1d840af270b37` 的框架/语义复核已保存。原R2–R5指定缓存接缝有静态ACCEPT；最终B1/B2/B3来源缺口获得限定静态ACCEPT，四生产SHA再次核对一致，见 `build/source-expression-codec-audit-v113/heavy-cache-f1-f2-final-source-gate-20261116.md`。原REJECT与各次后续报告保留。此结论不签发全模块Kotlin parity；跨ScopeSession的session override storage、完整SOURCE/CJO/LL生命周期与全量门禁仍需验收。
- 原70行逐项复算保持57历史整项、12部分、C3零；447/7分÷70＝**91.22%实现估算**，**全面验收未完成**，未增加原条目的整项分数。机器依据为本目录 `resume-progress-scope.json`。原13余额/P0–P10、SOURCE14最后完整结果2/14及十二正文/helper余额（本轮未复跑）、完整30节点/typed canonical图/统一预留回填/tail Return-Nothing/绑定前独立helper clone-rebind、SourceRegistry/fileID、完整49版本、WARNING/DIAG_REPORT、overflow/非同构推断、全量CFIR/API/IDE与v10逐key门禁继续OPEN。H6用户排除余额保留分母、不实施、不计完成；v10暂缺不阻断授权工作。目标继续active。
- 本节在行为终态、输入采样及原XML归档之后写入；文档修改后的validateDocumentation独立执行并另存终态，不能用写入本节代替门禁通过。

## 2026-11-16 P4/D5 共享继承产品、来源阶段与真实 LL 索引版本验收

- 唯一实现树仍为本会话指定的 CJMP 工作树，HEAD=b4dd742d589e4b5ee6592d454634c44f634df08a；D 主仓库和 external 只读。本轮继续原 P4/D5，关联 P6/E8；enum owned-constructor 预检查是 C3 的有限前置，仍不能给 C3 整项计分。
- 承接的共享 Supplier 与来源阶段修复已进入完整回归：SupertypeSupplier 在 semantics.api 保持唯一 FQN，旧 resolve SAM/Empty 定义已退役；临时计算产品、会话外 resolved refs 与 alias 展开按同一 Supplier 传递。签名复制仍保持 TYPES 前提和 resolved status 不变量，SOURCE extend 的 owner/全部物理成员按请求阶段完成，null 为 NoRequest。没有在 copy factory 强推 STATUS，也没有恢复 Local 可见性猜测结构局部性的写法。
- enum PSI 的 named-declaration/stub/visitor 合同和 source stub 262 已由原 7/7 验证；预检查按本 enum 实际 owned constructors、首个同名 hint 和原逆序投影消费。范围只覆盖同文件直接 owned constructors，多文件 native 排序仍 OPEN，C3 仍 0/1。ContextCollector 两份原程序未改，八个 SELF/BODY/copied 金文件保留实际 Int64 operator_plus builtin 绑定，完整 LL 已覆盖。
- 本轮 F1–F4 修复完成产品 owner：同一计算输入只生成一次 canonical 展开 refs；原根变换只推进 phase/children；全部真实循环 bits 先发布，再写 refs/普通父边，完成版本最后发布。仅获得 marker 的外根保留完整未解析引用和原 IMPORTS 阶段。原 alias/错误引用拓扑、真实 nominal 环成员和诊断 carrier 分开；recoverable arity target 只用于原 topology，普通成员和 constructor 投影仍拒绝该错误边。旧 extend carrier 重放不重复包装，collector 重建保留原 target/render/source；decl graph-edge 显式携带实际 owner 并复用统一成员判据。
- 74079 原执行已补齐完整归档：431/431，67 原 XML 103,225 字节，4,096 输入无漂移，时间全部位于 queue 935e77c3 的原窗口内。它属于修订前独立运行，不作为本轮新代码通过证明，见 engine-cycle-ready-terminal-20261116.json。
- 新六项发布回归分轮记录：52691 仅因新增测试 BOOL 常量拼写在 compileTestKotlin 失败，行为未执行、旧 XML 排除；44217 的 6 项均停在 Fixture 必填字段/IMPORTS binding/ExceptionHandler；50798 为 5/6，剩余测试错误地将带 alias 缩写属性的展开类型与无缩写类型直接 equals。按真实 builder/IMPORTS 合同装配，逐项核验 ClassId、接口标记、实参及 abbreviatedType 身份后，92709 实际 6/6、退出 0，原 XML 1,461 字节、4,097 输入无漂移。六项还验证 AST/graph 引用身份、marker-only 引用保留、carrier 重采集和 no-op revision；没有改生产实现删属性或放宽状态 guard。
- 83712 / queue 274cc543 实际联合 1,397 项：1,384 通过、13 失败、0 errors/skipped。七核心模块 1,122/1,122（cones18、tree22、PSI raw259、LT raw259、resolve249、providers138、serialization177）；SOURCE 2/14 仍为原十二个正文/helper 失败；完整 LL 255/256，唯一另增差异是 fakeOverrideScope 的旧 before 阶段标记；API 定向 5/5，checkApiSurfaceDump/validateDocumentation 实际通过。280 原 XML 449,811 字节、4,097 输入无漂移，全部报告时间位于实际队列窗口，见 engine-cycle-broad-terminal-20261116.json。
- fakeOverrideScope 基类明确请求 STATUS；固定 Kotlin 同名测试与 RequiredMembersPhaseStamp 亦要求 STATUS 层次保障。仅将 before 的 Document.render TYPES 和 PrettyDocument.init IMPORTS 更正为 STATUS，仓颉源码、成员、override 链及 BODY after 全部保持。93026 独立复验完整 LL256/API5，实际 261/261、退出 0，77 XML 82,204 字节、4,097 输入无漂移。依据和修正前后 SHA 在 build/llt-scope-phase-authority-20261116/。逐 case 比较原 engine-api-terminal 的 256 身份：原六失败全部修复，0 新失败、0 增删；原 SOURCE14 身份和十二失败继续保留，见 engine-case-transitions-20261116.json。
- 缓存前置的默认零版本根因已修：CfirExtendProvider.modificationCount 改为实现必传；LLCfirSessionExtendProvider 转发同一真实 indexStore 完成版本，getter 本身只观察。六个生产供应器明确各自版本，四个固定测试供应器显式零；Source/LL 重建、CJO 首次索引和组合来源不再被默认 0 遮蔽。TypeAware 保留独立 (extendRevision, nullable graphRevision) 及回调后/入锁后复核，不合并两类版本。
- 新真实 LL publication observer 不预热原四个 G4 caller-first 用例。16785 实际 5/5、退出 0、单 XML 1,823 字节、4,098 输入无漂移：首次 typed-parent 查询推进 source version，并保留真实 interface/sourceExtend/file，随后复用同代 list。新增原 .cj 已由固定 SDK 1.1.3 编译成功，没有执行程序，证据在 build/llt-extend-revision-authority-20261116/sdk-probe.json。
- 18859 / queue fae28dfe 对新 ABI 的六任务均 explicit rerun：providers138、resolve249、serialization177、完整 LL257（原256+新1）、API5全部通过；SOURCE2/14 保留十二余额。联合 840 项 828通过/12失败，0 errors/skipped；161 原 XML 310,577 字节、4,098 仓库输入无漂移，所有 XML 位于实际窗口；API baseline/documentation 实际通过。SDK38-sidecar/46-CJO 共84文件、14,997,731字节在本次启动前及终态真正采样，完整文件名/长度/SHA 无漂移，见 engine-revision-closure-terminal-20261116.json 与 engine-revision-sdk-verification-20261116.json。83712 的两个 SDK 当前采样均晚于 SDK suites，已明确分记为终态一致性，不冒称该轮事前冻结。
- 新用例再按真实 sourceProvider.getAllExtends() 完成第二次 LL 全量重建：严格核验版本再次上升，旧 warm parent list 退役，接口/来源语义相等，新 list 后续稳定复用；没有反射、手写 counter 或替换 provider。26428 实际增强版 5/5、退出 0，单 XML 1,822字节、4,098 输入无漂移；15611 再实际完整 LL257/API5 共262/262，77原XML 82,386字节、4,098 输入无漂移，全部时间在 queue 951a18d8 窗口内，baseline/documentation 实际通过。分别为 engine-revision-replay-terminal-20261116.json、engine-revision-final-ll-terminal-20261116.json；不重复拼成 18859 的新执行计数。
- 独立 cycle F1–F4 和 mandatory-revision 两份 gate 均限定 ACCEPT、原静态 REJECT 为零，绑定各自当前生产 SHA。只接受其共享产品/版本合同，不覆盖全模块布局、所有 native 诊断数量或 SOURCE helper。新二次 warm-rebuild 增量亦获独立限定 ACCEPT，当前测试 SHA 为 A2FC7FB53F0833FCC3E9D3314018B2D6FB5004F3B6A7615774CAEF2FB78FD402，不用旧 E6B9 测试 SHA 代替；报告为 build/source-expression-codec-audit-v113/extend-provider-warm-list-rebuild-supplement-gate-20261116.md，旧 gate 保留。
- 下一实施入口仍为 P4/D5 的重型 scope 缓存构造：provider 先取得 canonical declared/memberSnapshot 与全部有序 parent inputs，再构造 raw；完整语义 key 保留 session/symbol、类型/dispatch、owner/filter/view、真实 descriptor/provenance 与完成版本；共同 storage 登记并精确退役旧代 raw/substitution/static/upperbound/names/stamp，不全局 clear、不造新 ScopeSession 兜底。prime-before-new/升级回调后必须取最终输入，移除 raw constructor/名字收集的重复父树。class-substitution-heavy-cache-owner-mapper-20261116.md 只是已保存方案，尚未实施/验收。
- 原 70 行再次逐项计算仍为57历史整项、12部分、C3零；447/7分=63.85714285714286，除以完整70项为 **91.22%实现估算**。**全面验收未完成**，本轮不增加整项分数；机器依据为 engine-progress-scope-20261116.json。原13余额/P0–P10、完整 SOURCE30节点/辅助记录/typed canonical图/统一预留回填/tail Return-Nothing/绑定前独立默认helper完整clone-rebind、旧constructor-key工具、同路径多provider快照歧义、LL/API SourceRegistry/fileID、完整49版本、其余WARNING/DIAG_REPORT、overflow/shift-power非同构推断、全量CFIR/API/IDE及v10逐key最终门禁均保留。H6用户排除余额保留分母、不实施、不计完成；v10暂缺不阻断授权修复。目标尚未完成，自动 cjmp 保留。
- 本节写入发生在各行为输入终态采样和原 XML 归档之后；文档修改后另运行 validateDocumentation，其独立终态随后保存，不把写入本节本身计作通过。

## 2026-11-15 声明复制与 SOURCE 引用闭包：完整 serialization 无失败，正文余额 12 项

- 唯一实现工作树仍为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`。本节是当前接续记录；下方 89346 等终态按其原输入和时间保留，不覆盖本轮结果。
- 原未归档 **93753 退出1** 已完整保存：1,112 项中 **1,087 通过／20 失败／5 跳过**。cones18、tree22、PSI raw259、LT raw259、resolve237、providers126全部通过；完整serialization177为164通过／8失败／5跳过，SOURCE14为2通过／12失败。3,437选定输入无漂移，200原XML共335,199字节已解压核验长度和SHA。原XML时间全部位于队列 `9d7443dc` 的11:06:17.813–11:15:22.124 UTC窗口内，已独立记录；这是当次实际执行，不沿用74810的tree缓存身份。命令、队列记录及原XML见 `20261115-cjmp-source-declaration-ownership/creation-source-full-{terminal,execution}.json`。
- 共同签名工厂及其合法模块闭包已经过 **22062实际64/64** 定向验收：tree22，Snapshot28＋Factory14。function、constructor、enum constructor、field、property/accessor统一复制签名，fresh参数symbol及owner保持ordinal，显式返回类型重绑定，setter属于新property/accessor；constructor默认值存在性使用typed stub，HAS_INITIAL=false保持权威。semantics.api只依赖tree；provider契约、类型上下文／展开／替换、lookup绑定、继承产品及必要元数据查询按实际包归属下移。正文／默认helper完整生产不由签名复制替代。
- builtin及CJO loader在生产／加载时发布resolved状态；tree共同status.copy保持resolved类型与19个Boolean。Snapshot冻结SOURCE来源、CJO origin、实际pattern bindings和文件归属，简单模式保存与查询使用同一binding投影；严格STATUS及SOURCE saved-key检查均保留。完整复杂pattern payload和typed SOURCE图继续开放。
- 本轮进一步修复共享引用闭包：loader已按官方规则发布普通IMPORTED与显式common-part事实，writer现在为普通导入目标保留外部FullId，不再登记成当前包定义；显式common part仍进入定义及具体化索引。原始CJO字段与外部FullId统一通过声明所属session的精确已加载来源快照查询，不按第一个源码文件推测归属，不重新打开CJO。官方依据重新读取固定v113 SHA `14276740ffec1262b81b6b5236b1d840af270b37` 的GetFullDeclIndex和LoadDeclBasicInfo；external当前HEAD `d755a444faf17d9973db4b1060f71e1c6a2400ca` 只作探索读，不冒充固定版本。Kotlin SHA仍为 `3c7a5041f238102285764d370665f56f587f9dc4`。
- 完整serialization的八个旧失败先被两个手工fixture缺export配置、resolved状态、源码符号和文件归属装配阻断。三个fixture共用正式CfirStatusResolver完成header；两个需名义类型归属的fixture通过正式construction及一次性record登记文件，依赖与own symbol provider组合。源码和语义断言未改，惰性初值负例的旧writer消息断言改为真实SOURCE materialization前置消息，仍明确验证拒绝和NotCollected状态。
- **70765退出1**：本轮新增fixture辅助函数误用了本仓不存在的ClassId.isLocal，行为测试未执行，不计旧XML；3,438输入无漂移，编译错误单列归档。按本仓ClassId仅顶层类型的合同修正后，**48332实际22项15通过／7失败**，三XML21,513字节已核验；七失败揭示仍缺源码provider归属，未绕过生产getter。补正式登记后 **90055实际22/22、退出0**，3,439输入无漂移，三XML5,462字节完整核验。三次分别保存在 `ownership-reference-compile-terminal.json`、`ownership-reference-gate-fixed-terminal.json`、`registered-owner-terminal.json`，不合成为一次通过。
- **46180退出1（8m05s）**：八核心模块及原SOURCE切片的联合XML计数为 **1,112项：1,095通过／12失败／5跳过，0 errors**。实际新执行tree22、两raw各259、resolve237、providers126、完整serialization177和SOURCE14，共1,094项1,077通过／12失败／5跳过；cones18为93753同输入UP-TO-DATE复用，单独分记。完整serialization **172通过／0失败／5原跳过**，原八失败全部消除；SOURCE **2/14**，八正文失败分别停在walk／calculate／evaluate／recover的body编码，原DEFAULT正文两项及helper声明数5/4两项不变。六库路径快照错误和STATUS错误消失，不据此删除或关闭十二个正确fixture。3,439选定输入无漂移，200原XML共322,467字节已实际解压核验；原命令、testTaskStates、终态和所有原XML见 `reference-owner-full-terminal.json`。
- semantics.api双语README与providers职责文档已按当前实际源码更新。下游 **9684退出1（4m50s）** 只因批量import迁移给CaBaseSession注入未使用的CFIR symbolProvider：impl-base仅依赖公共Analysis契约，已删除错误import，未添加CFIR依赖或改公共签名。该次validateDocumentation实际通过，3,476输入无漂移；行为测试未运行，失败单列api-docs-terminal.json。**80602退出0（3m46s）**：Analysis low-level／CFIR／Standalone及LSP实际编译通过，impl-base checkApiSurfaceDump和validateDocumentation实际通过，3,476输入无漂移，终态为api-docs-fixed-terminal.json；这是编译／API基线／文档验收，不是全量API／IDE行为通过。
- 五个serialization原跳过项均要求CANGJIE_CJD_SDK_DIR，现已找到文档指定的真实语料：38个sidecar＋46个CJO共84文件、14,997,731字节，完整有序文件域及SHA冻结在cjd-sdk-inputs.json。**58084退出1（31s）** 因Windows包装器将裸星号展开成目录任务，行为未运行；改用已核对覆盖全部177原用例的完整serialization包名筛选。**63518实际176/177、0跳过**，只剩SDK RoundingMode身份Unknown，23原XML85,492字节及SDK84文件无漂移已核验。根因是fixture未配置其SDK的隐式平台注解；按正式CfirImplicitSystemAnnotationsProvider工厂合同补session输入，全部身份、availability和SDK结构断言保持。
- **81040实际完整serialization177/177、退出0（57s），0 errors/skipped**。原23类／177身份一项未增删，五个SDK门禁均实际执行；23原XML共84,451字节、3,476仓库选定输入及SDK84文件名称／长度／SHA均核验无漂移。终态、逐项ledger和SDK二次采样分别为cjd-sdk-configured-terminal.json、cjd-sdk-configured-ledger.json、cjd-sdk-configured-corpus-verification.json。该SDK启用轮次独立记录，不将其五项重复拼成46180的一次无跳过全量。
- 93753与46180的完整1,112个case身份经逐项ledger比较：**8修复／0新增失败／0增删用例**，六SOURCE库来源错误按原身份推进到正文codec；其余六失败消息保持。原SDK五项跳过在对应轮次保留，之后81040才完成实际SDK验证。有限独立Gatekeeper返回 **ACCEPT**，覆盖状态、SOURCE域／投影、IMPORTED分流、owner快照／FullId与两个fixture helper；不涵盖CaBaseSession、下游编译或新SDK平台fixture。主线程另对11个指定源码SHA二次采样无漂移。证据为build/source-expression-codec-audit-v113/source-reference-{closure-20261115.md,final-gate-20261115.json,final-gate-sha-verification-20261115.json}。最终文档更新后另执行一次实际validateDocumentation，终态独立记录。
- 原70行逐项复算仍为 **57历史整项、12部分、C3零，447/7分÷70＝91.22%实现估算**。这是实现估算，**全面验收未完成**；本轮未增加任何原条目的整项分数。原13余额及P0–P10保留。完整SOURCE30节点＋辅助记录、typed canonical图、统一decl／expr预留回填、tail Return／Nothing、默认helper在绑定前独立生产及完整clone/rebind、旧constructor-key工具退役、同路径多provider快照歧义、LL/API source消费／SourceRegistry／fileID、49版本矩阵、其余WARNING／DIAG_REPORT、overflow／shift-power非同构推断、完整CFIR/API/IDE与v10逐key最终门禁全部仍OPEN。H6用户排除余额保留分母、不实施、不计完成；原v10暂缺不阻断授权工作。goal卡此前工具返回blocked与实际持续授权分记，本轮未设置blocked，自动cjmp保留。

## 2026-11-15 最新完整 raw 终态：两模块518/518，SOURCE余额12项仍开放

- **89346退出1（1m58s）**：完整PSI raw **259/259**、完整LT raw **259/259**，新resolved statusless创建合同仍 **10/10**；原17个raw余额全部已通过。SOURCE新10＋原4为 **2/14**，十二个正确正文／helper失败未删除。895份计数项中 **883通过／12失败，0 errors/skipped**；其中完整resolve237、providers104、serialization22共363项为52583同输入UP-TO-DATE复用，实际新执行raw518＋SOURCE14共532项、520通过／12失败，不能称为该次新跑883项。3408选定输入事前冻结且终态无漂移，168原XML267447字节已完整归档、实际解压及长度／SHA核验，见`raw-owner-completion-{inputs,terminal}.json`。
- 全raw绿色来自共享合同修复：raw snapshot及其Variadic／container／primary／field辅助工厂消费真实raw产品，保留同次annotation metadata、macro surfaces、全部body mode／owner／primary字段断言；需要MacroConstructionService.successOf的完成事务负例仍使用真实解析产品并保留四处封口检查。旧LT collector测试改读返回publication DTO；合法重解释输入使用owned buffered事务；已加载的共享SyntaxOnly PSI经parseCompilationFile为两个owner分别建立实际编译根，原输入不变，production raw不读session兜底。
- 同VirtualFile的stub载体改用SDK copyCopyableDataTo后，45项递归余额已消除到87495的其他17个辅助工厂／role余额；89346将后者完整验收。原setOriginalFile静态Gate撤回保留，SDK253的registerAsCopy／缓存失效顺序证据不抹去。本批STATUS、初始化、注解顺序、ForIn条件、CFG export域与pure raw工厂属于有限Gate，不覆盖完整C3／SOURCE。
- **validateDocumentation在89346实际执行通过**（滚动审计更新触发，非缓存）；本节更新之后还须执行一次最终文档检查。上一82990是13违规修复后的首次实际通过，52583／87495缓存复用另记。完整IntelliJ／DevEco双语集成指南及全部原校验合同保留；宿主安装／IDE行为不是文档门禁通过的结论。
- 仍未完成：Source内容保存的pattern binding投影（total／step）、operator_set复制参数实际owner、库detailMessage的SOURCE/CJO查询域、完整typed canonical payload／30节点codec／预留回填、默认helper在绑定前的独立生产及完整clone-rebind。原四DEFAULT失败和完整SOURCE八正文仍保持正确源码、严格guard及全部断言。其余原13余额/P0–P10、LL/API／SourceRegistry／fileID、49版本／WARNING／DIAG_REPORT／overflow和非同构推断、全量CFIR/API/IDE、原v10逐key及最终整体Gate继续OPEN。
- **原70项逐行仍为57历史整项＋12部分＋C3零，447/7分÷70＝91.22%实现估算，全面验收未完成**。本节的518、10和文档通过均不关闭原条目的全部余额，不增加历史分值；H6排除余额保留分母、不实施、不计完成。目标及自动cjmp继续，当前无运行Gradle；旧“正在修订／运行中”均为对应历史阶段。

## 2026-11-15 当前终态：默认 facts 双入口通过，raw 创建合同10/10，原范围完整保留

- **5883实际279/293、14失败**，3171输入无漂移，51原XML131286字节已解压核验。树生成器修复使局部binding和frozenNested的STATUS错误消失，随后暴露local参数raw DEFAULT、CFG临时节点及原正文／helper余额。**43818实际281/293、12失败**，3171无漂移、51XML119817字节核验；真实SOURCE-only defaultFacts的PSI/LT两项通过，八个原assignment的literal／const／TOOL_ADD来源、原根身份与FINAL下exportContent=true/false的三个原默认槽均验证，未知来源守卫保留。这两次分别归档，不能合成一轮。
- STATUS／签名框架已恢复K2合同：参数raw入口使用已有resolved statusless builder默认，匿名函数builder正式加入同一默认，两条SOURCE入口不覆盖；RAW_CFIR phase没有伪造推进。局部签名注解和参数own context早于STATUS／名称scope；lambda保存tower context前完成自身与参数注解，匿名scope不预装参数，参数完成后逐个登记。accessor generic分发使用typed overload的emptyList默认，let binding状态独立于可空名称scope。CFG是分析关联，Export共用捕获／核验typed visitor截断它；完整来源迁移的CFG边保留，真实AST类型guard未豁免。有限静态Gate通过，仅覆盖这些框架合同。
- **32273正式generateTree退出0（21s）**：3171事前输入仅生成的CfirAnonymousFunctionBuilder改变，resolved默认值已直接核验，没有手改gen。ForIn的raw true条件是正式IR，现已在enterWhileLoop／exitWhileLoopCondition之间按Bool完成，复用ConditionPart，避免writer／Snapshot补类型；52583真实controlFlow已越过未typed literal，推进到未保存的total binding。完整for-in原生规范化／30节点codec仍OPEN。
- **82990首次扩大退出1（5m47s）**：PSI raw **130/259、129失败**，3408输入无漂移、65XML538095字节已归档核验。原124惰性用例误用buildPreMacroCfirFile完成包装；真正缺失的是LAZY模式不产生的完整parser publication，不是不存在cjmpParsingContext。共享raw snapshot工厂现直接buildCfirFile、保留同一实际annotation metadata的primary字段物化，移除completed Macro／registry调用链，不开provider绕过口。新五PSI测试当次四项有JUnit3重载装配错误、enum输入缺分隔符；现使用equal／absent别名并改读既有合法enumDeclaration.cj，原fixture没有修改。该失败归档仍保留。
- 同一82990的**validateDocumentation已实际通过**：先前79951完整重现13违规；根因是本仓文档和双语门禁引用独立宿主checkout内的文件。本仓新增完整IntelliJ／DevEco双语集成指南，依据实际宿主settings、product及convention源码说明目录、模块、前端依赖、JDK、平台、构建和验收；导航及两组必需双语入口改为本仓docs拥有的合同。全部H1、相对链接、锚点、模块表与双语检查继续执行，没有按目录缺失跳过检查或生成宿主占位README；真实IDE产品验收仍OPEN。
- **52583扩大实测退出1（4m14s）**：PSI **214/259**、完整resolve **237/237**、完整providers **104/104**、serialization **22/22**、SOURCE **2/14**，共636项579通过／57失败；LT测试编译因四个旧collector构造调用与新test缺import未执行，没有计旧LT XML。3408无漂移、124XML3838345字节核验。PSI新增五项创建合同已全通过；45项stub递归另定位到SDK253的provider copy／失效链。先前setOriginalFile用于同VirtualFile替代视图的建议及静态Gate明确撤回；现按SDK copyable机制复制配置，早于首次stub访问，不登记PSI copy关系。pure raw工厂Gate保持，修订消除效果分记。
- **87495退出1（1m26s）：895项866通过／29失败，0 errors/skipped**。PSI raw **251/259**、LT raw **250/259**、SOURCE **2/14**为实际新执行，两个raw的新增创建合同共**10/10**；完整resolve237、providers104、serialization22共363项是52583同输入UP-TO-DATE复用，文档也复用82990，不冒充第二次全量执行。3408输入无漂移、168XML335442字节已归档核验。37个stub递归已消除；余raw17项为其他PSI LAZY辅助函数仍强求completed包装、以及旧role树／共享SyntaxOnly PSI输入合同。当前正沿共同raw工厂和owner parsing产品修订，参数／primary字段／mode／来源断言全部保留。
- 原四个DEFAULT正文／helper失败继续保留；新八正文仍开放。52583／87495已精确定位：controlFlow total与declarationsCalls step的pattern binding未保存，operator_set的index参数不属于声明的实际参数向量，库std.core detailMessage被误查SOURCE内容；这些是共享投影／copy owner／SOURCE-CJO域／保存阶段根因，不能取消guard、覆盖正确fixture或用body=0关闭。完整typed payload、30节点codec、统一decl／expr预留回填及独立默认helper完整clone／rebind仍需实施；v113完整helper／尾Return链见`build/source-expression-codec-audit-v113/default-helper-chain-v113.md`，官方创建早于绑定，不能在writer现场补函数。
- 所有本节输入、终态和精确XML字节均分别位于`psi/build/cjmp-verification/20261115-cjmp-source-selection/`；有限Gate及撤回边界见`status-framework-gate.json`。**原70行重新复算仍57历史整项、12部分、C3零，447/7分÷70＝91.22%实现估算；全面验收未完成。** 原13余额及P0–P10、LL/API source产品／SourceRegistry／fileID、其余WARNING／DIAG_REPORT、49版本完整矩阵、overflow／shift-power非同构推断、全量CFIR/API/IDE与v10逐key门禁完整保留；文档13违规已单独闭合，不据此加原条目整项分数。H6排除余额保留分母、不实施、不计完成，v10暂缺不阻断授权工作。goal卡工具仍blocked（本轮未设置），实际工作持续授权和自动cjmp继续。

## 2026-11-15 SOURCE 选择与局部 STATUS 接续：生成根因已修，行为复验运行中

- 完整目标仍以原70项、13项余额和P0–P10为边界。继续使用指定工作树；不修改主仓库或external参考树，不删除正确SOURCE源码、四个原DEFAULT正文/helper失败或任何生产guard。下方11月14日“无运行Gradle／尚未接harness”是对应历史阶段。
- SOURCE三槽统一为FUNCTION_BODY、VARIABLE_INITIALIZER、PARAMETER_DEFAULT，保存PRE_CONTENT／FINAL首次决定和根身份；参数默认槽独立于exportContent。搜索集、full候选、实际保存集合与索引登记分别表达，lambda载体不发FuncDecl；简单模式binding的初值、Frozen/helper身份、header及类型依赖共用冻结Analysis产品。partial SOURCE FuncBody的参数表、desugars、retType和body为空，Generic独立保留。选中的函数正文已经进入严格sourceExpressionReference；没有codec时明确失败，不能固定写body=0宣称成功。
- 两条raw参数builder在去括号／归一化负号之前保存CfirDefaultAssignmentSyntaxFacts；TOOL_ADD保存为参数自身独立位。默认assignment的literal／Paren const来源与owner/helper const合法性分开；TOOL_ADD先成立时不强求尚不存在的assignment syntax。CJO读写保留实际TOOL_ADD位，未知来源仍拒绝。新增八个官方成功默认事实正例已逐字接入真实PSI/LT frontend及SOURCE-only handler；尚未通过，不算八项验收完成。
- **16687实际28/28**（providers19、默认元数据9）；**22544实际serialization22/22**，providers20属于56769同源码UP-TO-DATE复用，不能称为该次新执行20项。此前71916、62044、15958、56769的失败和测试装配修订均分别保存。新增CjoSourceContentSelectionTest共12项，覆盖阶段、Frozen覆盖、lambda／holder、关闭正文时参数默认槽及TOOL_ADD来源边界；这些模型测试不替代真实SOURCE正文验收。
- 真实SOURCE联合52902的14/14失败首先揭示局部STATUS缺失及header递归栈溢出；59608直接producer反例定位collectHeader重复访问，身份visited修复后54066已推进为body(value)缺codec，栈溢出消失。临时直接producer诊断调用已移除，正确fixture与原harness保留。
- **71594已退出1：联合293项279通过／14失败，0 errors/skipped**。完整resolve **237/237**、providers Snapshot **20/20**、serialization **22/22**；真实SOURCE新10项＋原4项为 **0/14**。3171选定输入事前冻结且终态无漂移，51原XML共130786字节已实际解压核验；证据为`psi/build/cjmp-verification/20261115-cjmp-source-selection/local-status-owned-{inputs,terminal}.json`。八个新正文仍被局部binding未resolved阻断，两项defaultFacts被frozenNested状态阻断；原DEFAULT正文两项缺body codec、原helper两项声明数5/4差异继续保留，不能互相覆盖。
- BODY_RESOLVE现通过既有CfirStatusResolver声明级分发，在本地函数签名、变量初值与模式binding注册的正确时机发布STATUS；for／match／let复用binding入口，catch沿原转换入口。71594虽完整resolve通过，但生成的transformStatus为空，实际状态没有写回。共享根因是CfirTree的11处具体status字段使用generatedType而非真实declarationStatus Element，打印器因containsElement=false不生成转换。已改为真实Element并正式生成；**36529 generateTree实际退出0**。终态只读核验11处字段及**23个具体实现的transformStatus全部写回**，没有手改gen；没有事前生成输入冻结，不伪称生成任务无漂移，见`status-generation-terminal.json`。
- **5883正在重新验证上述同一联合命令**：3171生成后输入已事前冻结于`status-generator-inputs.json`，尚无行为终态。树生成成功及23个方法写回不能代替SOURCE状态／flags／选择验收；有限Kotlin STATUS复审正在继续，property／accessor／anonymous和IMPLICIT_TYPES时机仍须核对。
- 官方固定v113新增ownership探针实际一次cjc退出0、两次解码（第二次独立退出0）：Frozen外函数中lambda里的普通nested函数无自身const／inline／Frozen仍有body，local变量有initializer，lambda不引入FuncDecl。输入、原产物和SHA见`build/source-native-ownership-v113/verification.json`；这是官方语义取证，不是本仓JUnit通过。完整30类Expr＋3辅助记录的冻结缺口、规范化owner和wire形状见`build/source-expression-codec-audit-v113/audit.md`；is/as必须Match＋TypePattern，Range／for-in、资源清理、尾Return／Nothing与混合Block等仍需完整共享产品，不能由无标签children或writer查名补图。
- **逐行重新计算仍为57历史整项、12部分、C3零，447/7分÷70＝91.22%实现估算；全面验收未完成**。机器记录为`status-progress-scope.json`，70行一行未删，未据本轮子集增分。原13余额/P0–P10、完整SOURCE typed payload／30节点codec／统一预留回填／独立默认helper完整clone-rebind、LL/API parser产品与SourceRegistry/fileID、其余WARNING／DIAG_REPORT、完整49版本规则、晚期overflow／shift-power非同构推断、全量CFIR/API/IDE/文档及v10逐key门禁继续开放。H6用户排除余额保留分母、不实施、不计完成；v10暂缺不阻断已授权修复。goal工具本次仍返回blocked（本轮未设置），与实际继续工作的授权和进展分别记录；自动cjmp保留，未停止。

## 2026-11-14 SOURCE 内容链基础协议已验证，完整正文编码继续开放

- 用户恢复目标卡 active 后继续原完整范围，上一轮59454是已验证进展。本轮没有重定义C3或删去原70项／13余额／P0–P10。
- 把原 internal Snapshot.Element 数据产品原样迁至 public `CfirExportSourceElement`，现有 `CfirDeclarationExportAnalysis` 暴露冻结来源节点、遍历及正文／默认值／初值根查询。FrozenAnalysis持有同一个已核验输入，不保留mutable Analysis委托；默认值根身份新增捕获和发布前校验。根查询明确只接受SOURCE声明，CJO正文继续由既有wire owner拥有。
- 元数据必要闭包开始复用冻结source edges，统一登记正文内局部声明、已解析target、表达式结果／显式／applied类型；文件归属读完整分析图，不仅物理header表。存在desugared helper但缺声明索引时严格失败，不再写0伪装缺失。活动正文／默认值／变量初值根已切向冻结查询，尚未把所有header和payload读侧完全迁移。
- **82491实际providers16/16、CJO默认元数据6/9**，三个旧fixture分别缺exportAnalysisSettings、resolved声明状态和阶段特定错误文本；2795输入无漂移，原报告已归档。40286在SOURCE/CJO查询域修订后再次16/16、6/9，缺失状态得到具体定位；未削弱生产snapshot guard。旧source fixture现在复用实际CfirStatusResolver及statusless参数约定，STATUS只处理header，不访问惰性表达式；正确源和所有CJO结构要求保留。37375随后7/9、1599随后8/9；这两轮终态采样晚于test修订，漂移路径如实保留。
- **93692退出0（2m16s）：联合25/25**，providers16/16（含两个新公开消费者换代回归）、CJO默认元数据9/9，0 errors/skipped；2795输入事前冻结且无漂移，两XML5475字节已归档、解压核验。随后把惰性负例的fixture装配移出assertFailsWith，使断言只捕获producer错误；**44264实际复跑9/9、退出0（58s）**，2795输入无漂移、单XML2076字节已归档核验。两次执行分别保存，不合成一轮34项。
- SOURCE基础协议有限Gate通过：DTO／snapshot所有权、冻结来源与根、严格查询域、闭包局部／类型边、strict helper索引及真实STATUS fixture。该Gate不批准完整CJO正文或C3整项。证据在 `20261114-cjmp-source-expression/{source-header,fixture-isolation}-{inputs,terminal}.json`，失败与后采样轮次全部单独留存。
- Kotlin/原生已确认完整SOURCE writer的30节点＋辅助记录、预保存/最终写出两个阶段，以及DEFAULT选择/普通private helper正文0的边界。四个新真实源码fixture由固定v1.1.3 SDK全部编译和CJO解码成功，源与产物SHA、图约束见 `cfir/analysis-tests/testData/diagnostics2/common-specific/source-expression-export/FIXTURE.md`；尚未接入本仓自动图验收，不算本仓四项通过。is/as必须读取原生match/type-pattern解糖，不能发明不存在的wire kind。
- 下一必修仍是统一 `owner/slot/root` 的native内容选择，完整30节点codec／声明与wire wrapper索引，完整payload捕获及PRE_CONTENT/FINAL校验，默认helper完整独立clone/rebind。原DEFAULT正文／helper两组PSI/LT四个失败尚未修复；源码 `FuncBody.body=0` 与有限expressionOrNull仍是明确OPEN项，不据foundation通过声称正文已实现。
- 原70行计分仍57历史整项、12部分、C3零，447/7分÷70＝**91.22%实现估算**，全面验收未完成。原13余额/P0–P10、LL/API parser单位与SourceRegistry/fileID、其余WARNING/DIAG_REPORT、完整49版本规则、overflow/shift-power非同构推断、全量CFIR/API/IDE/文档及v10门禁完整保留。H6排除余额不实施、不计完成且保留分母。当前无运行Gradle，三个本轮agent已关闭可复用；目标active，继续完整目标。

## 2026-11-14 已核验终态：宏12/12、warning／exit9/9、PSI104/104

- **59454 已退出1（35m12s）**：frontend 宏 **12/12**、CLI **44/46**（新 warning/exit **9/9**、原 CLI **35/37**）、PSI **104/104**；联合 **162项160通过/2失败**，0 errors/skipped。2865选定生产/测试/配置输入事前冻结且终态无漂移；9原XML共49122字节已完整归档、实际解压并核验长度/SHA，见 `20261114-cjmp-parser-warning/{canonical-role-inputs,canonical-role-terminal}.json`。两失败明确是原legacy LLVM JNI库不可用，按用户H6排除约束不修后端、不跳过、不计完成。
- 本代实测已覆盖：真实宏WARNING与SyntaxFailure在同一CfirFile原地换代后过滤旧记录；两种兄弟调用顺序及strict/degraded下PARSE-only失败保留成功WARNING；实际frontend在全宏完成后统一LEX/PARSE发布。CLI真实PSI/LT验证精确原生单值与全部别名、有序off/on及可覆盖all、只读/复制的occurrences、配置复用、driver组抑制、WARNING severity/原范围/hint/notes/typed计数，以及两种提前退出信号的INFO/WARNING/ERROR成败。新增正确输入及正确断言均保留。
- 原三个CLI历史版本用例经原生alpha.65/.66输入恢复和共享ruleKind身份修复后全部通过；原probe配置复用既有工厂，未削弱生产collector不变量。规范规则键与源token/returnedKinds分开，原始PLATFORM继续驱动历史默认参数诊断。限定来源/生命周期/argv及错误退出源码Gate通过；完整49版本规则选择、冲突vector次序及16个旧CONST runtime余额仍OPEN。
- 前一完整共享层终态89001的common **8/8**、providers **98/98**单独保留；没有在59454重跑这两个模块，不能合并成一轮268项全面验收。官方SDK新增22次真实调用仍由独立原始流与verification证明 **22/22**，不计为本仓JUnit通过。正式参数生成33162与所有未执行/失败/后采样轮次均分别保存，不以旧XML覆盖任何编译失败。
- **实现估算仍91.22%**：从原70行逐项复算为57历史整项、12部分、C3零，447/7分＝63.85714285714286，完整分母70。全面验收未完成，不据本轮162项提高分值。下一范围仍是原13余额及P0–P10：DEFAULT完整SOURCE正文/默认helper独立clone-rebind、模块LL/API parser产品与SourceRegistry/fileID/位置、其余真实WARNING producer和DIAG_REPORT原生Range、完整版本表、PRE_CONTENT/FINAL/晚期overflow/shift-power非同构推断，以及全量CFIR/API/IDE/文档和v10逐key验收。H6排除余额保留分母，v10暂缺不阻断已授权修复。
- 本线程无运行Gradle，现有reviewer已关闭；原目标卡工具仍返回blocked（本轮未设置），用户持续授权的实现工作及自动cjmp保留。目标未全面核验完成，未停止定时继续。下方同日“正在运行”均为相应历史阶段，不覆盖本节终态。

## 2026-11-14 宏输入代次／失败发布与原生 warning argv 接续

- 87674 已真实终态退出1：Gradle JVM 原生 malloc 分配失败，frontend 宏 **8/8**、providers token parser **9/9** 已执行，PSI 在 compileTestKotlin 被中断，没有计入旧 XML。2849 选定输入按其原 manifest 的 roots/configuration 核对无漂移；两原 XML 共4263字节已归档、解压并验 SHA，见 `20261114-cjmp-parser-warning/macro-order-revision-terminal.json`。验证工具已修正为用记录中的选定域比较，不能将后来扩大的默认 roots 误记为源码漂移。
- 两个有限复审 P1 已修：每次宏 parser 调用前冻结宿主 publication/context，原地更换同一 CfirFile 来源不能把旧报告绑定到新快照；正常 splice 完成的兄弟根报告在 shared failedOf 终止 metadata 后仍交付 parser 时间线，只有 LEX ERROR 关闭 PARSE，CFIR 提交状态不额外抑制 WARNING。成功/降级全部 seal 后才标为提交产品；结果数据类 constructor/copy 保持纯值，算法版本为5。原8个宏测试保留，新增4个真实 PSI/LT 换代、两顺序/strict-degraded和正式 frontend 回归；这些新增用例尚待联合运行终态。
- 原生十个 warning 组与内部 UNGROUPED 统一到 common WarningGroup，schema 的 warn-off/on 使用精确单值、None delimiter 和 SEPARATED alias 规则。正式生成的参数产品保存只读有序 occurrences；CLI 与直接 pipeline 共用配置入口，在路径/raw parser 之前按实际交错顺序计算 flags，all 可以被后操作覆盖，配置复用重建组状态。driver 两处实际 DRIVER_ARG 报告也消费该状态。直接参数数组缺少完整顺序时拒绝，不推测先 OFF 后 ON。
- 49002 参数生成命令因 Windows 包装器拆分 JVM 选项退出1，生成/测试未执行；2756输入无漂移，命令失败单列记录。改用本次进程 GRADLE_OPTS 后，33162 正式 generateFrontendArguments 退出0（2m13s）；选定输入仅两份正式生成文件改变，未手写 gen。这是生成与所需模型编译验证，不是 frontend/CLI 行为验收。
- 同一固定 SDK v1.1.3 完成22次新真实调用：十组＋all、五个交错/覆盖序列、三种 Kotlin-only 选项及三种非法值。16个源码调用退出0、六个负例退出1；源输入逐次无漂移。原始 stdout/stderr 已完整保存，另按真实 stderr JSON 或成功时无诊断输出核验 **22/22**；初始采集器误从 stdout 计数的10/22预览保留并明确更正，不重跑冒充新调用。见 `20261114-cjmp-parser-warning-edge-authority/{cli-sdk-authority,cli-sdk-verification}.json`。SDK SHA 为 dfebed3139afe00ee642f75322ab82d1d97651a5e9f10ebf4f6d86abac061257；本仓不新增官方不存在的 Werror/nowarn CLI。
- 最终有限源码 Gate **ACCEPT**，11个实际源码 SHA 已绑定 `warning-source-gate.json`；只覆盖上述来源、生命周期与 argv 链，不是全面 C3 或全项目 parity。**89001 已退出1（19m48s）**：common **8/8**、完整providers **98/98**、PSI切片 **104/104**；CLI新用例 **7/8**、原CLI **32/37**，联合255项249通过/6失败，0 errors/skipped。宏新增测试因 annotation断言的CfirAnnotation/CfirAnnotationCall类型差异未编译，未计旧frontend XML。2865输入事前冻结且无漂移，18原XML共74462字节已归档并实际解压验SHA，见 `full-warning-chain-terminal.json`。
- 新CLI失败通过真实PARSE ERROR＋WARNING证明共享管线漏判错误：原 `succeeded = !e.definitelyCompilationError` 忽略两个收集器。已依据Kotlin AbstractCliPipeline:149和外层:106补完整错误判据、明确成功提前退出及最终收口；保留false默认、WARNING成功和无错误中断。**32415 实际宏12/12、新warning/exit9/9**；旧CLI22/37，联合58项43通过/15失败，三原XML46800字节与2865无漂移输入已核验。旧probe十项因裸配置缺必要collector触发不变量，已按Kotlin及本仓既有 CompilerConfiguration.create() 修正test配置owner，生产getter不放宽。后续10287新9/9、原32/37；两XML29728字节已核验，终态采样在后续修改之后，两个变更路径如实计入漂移，不声称该次输入无漂移。
- 原CLI其余三项先暴露非法platform，曾误按稳定版语法换成specific；10287又证明specific在alpha.65/.66不可用。精确官方tag核对确认alpha.65/.66使用TokenKind::PLATFORM→AST::Attribute::PLATFORM，稳定v1.1.0/v1.1.3才使用SPECIFIC；六个原历史输入已恢复。真正根因是规则查键把raw PLATFORM当成当前规范SPECIFIC表的非法项。ruleKind现在统一准入/冲突/有效WARNING比较，但sourceFact/token/returnedKinds保留raw身份，版本可用性先验及原AttributePack名称归一保持。限定历史顶层函数关系Gate通过；冲突vector次序及49版本完整表余额不由该映射关闭。**59454 正在宏12＋新旧CLI46＋PSI104复验**，2865输入冻结于 `canonical-role-inputs.json`，尚无本次终态；两JNI失败仍按H6排除不修。精确来源及修正过程见 `canonical-role-authority.md`。
- 从当前原70行直接复算：57历史整项、12部分、C3零，分值 **447/7＝63.85714285714286，除以70为91.22%实现估算**；全面验收未完成，不由本轮源码复审或生成增分。原13余额/P0–P10、DEFAULT完整正文与默认helper、LL/API parser 单元消费、SourceRegistry/fileID、PRE_CONTENT/FINAL、晚期overflow和shift/power非同构推断、其余真实 warning producer/DIAG_REPORT 原生Range、49版本完整选择及全量CFIR/API/IDE/文档门禁仍保留。H6排除余额保留分母、不实施、不计完成；原v10暂缺不阻断修复；持续工作授权与自动cjmp保持。

## 2026-11-14 正规 WARNING 通道接续：SOURCE/CJO 72/76，typed 8/8

- 38754 已退出0，首次 common/PSI WARNING journal、词元锚点、独立 hint 移动及 LT macro replay 编译通过；2747 production inputs 无漂移。后续版本不能用此编译结果代替行为验收。
- 95106 已退出1，仅 PSI 编译错误；修正 parser 本地 error() 的 Unit 返回阴影后，76249 正规 generateCfirErrors 已退出0。唯一选定输入变化为生成的 CfirErrors.kt，新五种 WARNING factory 已由正式生成器产生，未手写生成文件。
- 26609 已退出1：common WARNING collector **8/8**，原 XML 1672 字节已无损归档并实际解压验 SHA；2822 选定输入无漂移。完整 frontend、entrypoint、两 raw builder 均已编译；PSI 新测试被继承 JUnit void assertNotNull 阻断，未运行 PSI，已明确限定 kotlin.test 值断言。14714 随后实际 18 项11通过/7失败，2 XML 20149字节已归档核验；该次失败已定位普通无体诊断消息、迟报 abstract hint 的 node.begin/keywordPos 区分及新测试写命令协议，没有修改正确期望。
- 共享普通 modifier 准入/冲突/WARNING 已迁到真实 CheckDeclModifiers 时点，完整 v1.1.3 表筛选非法及冲突参与者；SOURCE warning 持有 severity、native kind、mainHint、独立辅助范围及 suppression note。PreMacro/file 属性和复制/裁剪保留报告；entrypoint typed adapter 保留两种 REDUNDANT factory；compiler 与测试避免 Common/Platform 重复报告。语义冗余 owner 已移除，真正的 IGNORE_OPEN 保留。宏 Success/AnnotationSuccess 传递 publication，实际 splice 后 stage、metadata seal 后 commit 已接入；整单元成功/失败/DIAG_WARNING 合并、所有宏 LEX 确定后统一发布及 LL/API 消费仍未闭合。
- 反斜杠按固定 v1.1.3 Lexer::GetToken/IsMacroEscape 使用紧邻原字符选择：仅 $@()[] 候选保留 native ILLEGAL scanner 前缀，其余统一 frozen LEX；quote 方括号另按真实 producer 产生 LEX POINT。12225 已退出1：WARNING **12/12**、StaticModifier **6/6** 均实际通过；扩大词法/宏/collector **104项100通过/4失败**、0 errors/skipped。6 XML 26190字节已完整归档并解压验 SHA，2826输入无漂移。四个旧宏转义检查由 writer 按官方 cjc 核验发布/保存报告与 POINT/TOKEN；源码、EOF/copy/diff及正确范围断言保留，未用修改期望掩盖生产问题。
- 15084 已退出1，新 typed 测试使用本模块未提供的 kotlin.test，未运行行为；已仅改为现有 JUnit5 别名及值断言。70827 已退出1：84项42通过/42失败、0 errors/skipped，**新typed WARNING 8/8通过**；原76为34/76。3022输入无漂移，9原XML331426字节已完整归档并解压验SHA，输入/源码及所有正确期望未改。PSI普遍失败实为 testFacade 仅认原 CjPsiSourceFile，未按真实目标产品 origin/file/frozen-source 身份匹配；另 common module 的 parser WARNING 被每个依赖 artifact 重放。已修该共享测试输入/报告 owner，依赖图的语义检查仍保留全部范围；后续源码还移除 quote 的邻接 guard，原生仅看下一逻辑token，首报由collector决定。
- **77462 已退出1（6m36s）**：联合84项80通过/4失败、0 errors/skipped；新typed8/8、原76为**72/76**。4项原WARNING余额的SOURCE/CJO及两parser断言均已执行通过；实际剩余为DEFAULT SOURCE正文2项、默认参数helper2项，身份未轮换，正确fixture/期望未改。3022输入无漂移，9份原XML共35044字节已完整归档并实际解压验SHA，见 `source-owner-terminal.json`。当前本线程无运行Gradle；上轮11475的420/428不覆盖本代其余未重跑模块。SourceRegistry、PRE_CONTENT/FINAL、晚期overflow、shift/power、宏完整WARNING合并和LL/API等余额全部保留，此切片通过不构成C3全域放行。
- 当前49个语言版本的普通表取证为30确证、16旧CONST runtime未确证、3缺对应源码tag；完整表/版本选择仍OPEN，未用 v1.1.3 表宣称覆盖旧版本。Native `parse_empty_attribute` 和 `parse_duplicated_attr_value` 未定位 grammar producer，只有定义/后者helper，不新增猜测触发。相关 source/blob 证据在 modifier-version-selection-authority 与 parser-warning-edge-authority。
- 从当前70行实际复算仍为 **63.85714285714286/70＝91.22%实现估算**：57历史整项、12部分、C3零；全面验收未完成，13余额及P0–P10完整范围不变。H6用户排除余额不实施、不计完成且保留分母；v10暂缺不阻断授权修复。goal卡此前实测blocked，不据卡状态停止已授权代码工作，自动cjmp保留。

## 2026-11-14 接收者／近似角色修正：428项420通过，原8余额仍开放

- 77335已退出1：resolve219/223、providers98/98、增量正文17/17；四个resolve失败实际为真实component缺失的fixture三项和已过期的CPointer通用异常断言一项，53XML85833字节已完整归档验SHA。不是still running。
- commonInvoke成员形态现在读取原valueCandidate的lookup receiver，函数值dispatch不再被拿来约束property owner；此项有限Gate ACCEPT。Normalizer按Kotlin／官方角色分配tuple/Array/VArray、condition/result、match、try/catch/finally/resources、loop、return、匿名函数、coalescing、conversion目标；正规replaceElements API保持IR/CFG身份，复合类型保留属性。另修optional payload/lifted Option、tuple已完成装箱目标、匿名fnheader先于显式return、根ErrorType不被builtin重绑定清除，四项有限源码Gate ACCEPT。
- fixture改用真实同会话dispatcher/DFA/atom analyzer，旧stub helper及调用点一并改名，无兼容桥；CPointer arity诊断及合法pointee用专有ConeErrorType/ConePointerType验证，未更改任何正确源码期望。新增12项typed IR角色测试。
- 11475已退出1：resolve237/237（12角色测试已实际执行）、providers98/98、FunctionBodyModification17/17；原SOURCE/CJO＋两矩阵76仍68通过/8失败，联合428项420通过/8失败、0 errors/skipped。7605选定输入无漂移；62份XML163498字节已完整归档并实际解压核验，见`20261114-cjmp-expression-roles/terminal.json`。Gradle在Windows对长测试名缩短了XML文件名，不能用推测的完整文件名缺失来误判新测试未执行。
- 当前无本线程运行Gradle，下一root为正规parser WARNING通道；mapper/authority复用原ID只读核对固定29次证据和完整PSI/LT typed报告链。原8仍为DEFAULT正文2、helper2、WARNING4；SourceRegistry/PRE_CONTENT-FINAL/shared payload/晚期overflow/shift-power非同构推断及原13余额/P0–P10、H6排除约束/v10暂缺路径全部保留，原70行历史分值不增，goal active。

## 2026-11-14 当前终态：完整内建矩阵通过，77335扩大回归中

- 65963已退出1：联合76项68通过/8失败，0错误/跳过；两个parser的完整230-binding矩阵、user operator target、Ideal/PCLA及普通f(seed)引用均实际通过。原74保持66/8，DEFAULT正文2/helper2/modifier warning4继续开放。7565输入无漂移，八份XML78719字节已完整归档并实际解压验SHA，见`20261114-cjmp-builtin-binding/invoke-terminal.json`；不是整体C3通过。
- 77335正在完整resolve/providers与FunctionBodyModificationTest扩大回归，7604选定输入事前冻结于broad-inputs.json；已确认实际queue/wrapper进程仍存活，终态前不改选定输入。完成后先核对本轮XML，不能复用旧98/98或76项结果代表该扩大范围。
- Gatekeeper仍running，已要求返回当前已确认的有限结论，不扩大调查；官方函数值形态验证由writer仅在tmp目录取证，不改冻结源码/测试。shift/power非同构推断、PRE_CONTENT/FINAL及晚期表达式overflow产品、默认helper完整clone/rebind、SOURCE正文和正规WARNING/SourceRegistry等原全部余额保留；H6排除约束、v10暂缺路径及原70行历史分值不变，goal active。

## 2026-11-14 内建绑定接续：原74推进至66通过，完整矩阵继续修复

- 33736已退出1：完整providers98/98；原74为50通过/24失败。7482输入无漂移，15原XML164593字节已归档并实际解压验SHA，见`20261114-cjmp-resume-export/projection-terminal.json`。init wire定位及pattern物理/语义域修订已实测，剩16项callee阻断不能称源码合法例失败已闭合。
- 官方与Kotlin联合取证证明primitive builtin没有FuncDecl，但必须保留已选运算身份。新增正规生成的CfirResolvedBuiltinOperatorReference与不可变signature/operation；直接解析、同构重检、fresh唯一签名及primitive scope候选均统一发布。比较改为保留完整builtin/user call，避免只抄结果类型丢目标。SOURCE snapshot冻结并核验绑定与实际操作数/结果，CJO Unary/Binary按operation写原生payload，不伪造callable索引。
- 70268真实Cones4/4、原74为66通过/8失败、新PSI/LT矩阵两项失败；原80测试XML九份88412字节已核验，唯一输入变化是新fixture触发的三个正规tests-gen文件，生产输入无漂移。16个旧callee阻断均消除；原8项是DEFAULT正文2、helper2、modifier warning4，期望未改。
- 新fixture经官方1.1.3 staticlib/AST dump退出0；230个binding多重集先检出Ideal receiver未定型。已按Kotlin补literal专用transform入口，并令普通表达式进入完整近似域。79816完整frontend/CHIR消费者编译成功，新两parser矩阵的230个signature检查已通过，仍在普通函数值f(seed)的runtime receiver保留raw named reference处失败；原报告见`20261114-cjmp-builtin-binding/literal-terminal.json`，无输入漂移。
- 已把common-invoke factory的实际函数值receiver设为必需输入、保留value candidate供completion写回，property对象receiver留在其内部。65963正在原74＋两矩阵共76项回归，事前7565输入冻结于`invoke-inputs.json`，终态前不改选定输入。源码Gate仍未整体放行；已确认shift/power非同构推断、完整PRE_CONTENT/FINAL和晚期Expr overflow publisher/consumer仍有缺口，不将CHIR默认NA视为已实现FINAL策略。原13余额/P0–P10、H6排除约束、v10暂缺路径及原70行历史分值不变，goal active。

## 2026-11-14 新会话接续：输入契约修订与实际回归

- 工作接续到 `cjmp-framework-implementation/cangjie` 原工作树；旧会话最后一轮已 interrupted，86097 已失败退出，不能继续轮询。删除不存在的 CfirResolvedQualifier 分支，统一使用现有 CfirResolvedNamedReference 目标边后，23188 完整 frontend 编译退出0（11m19s）。该次输入是在启动后采样，不能称事前冻结。
- 97542 联合74项为22通过/52失败。原XML六份268753字节已归档并实际解压验SHA；唯一输入漂移是并行新增的框架测试文件，生产输入未变。多数新阻断来自把普通 compiler 的声明 STATUS 错当未完成 BODY_RESOLVE。
- 26222 新框架红测10项1通过/9失败、无输入漂移，原XML12776字节已核验；原地语句增删替换/重排、同类型type ref替换及helper首次owner错误均已实际复现。之前32071仅测试编译失败，不算行为红测。
- 修订以真实 resolved status/header/注解identity/递归表达式类型及callee绑定验证 FINAL SOURCE；phase保留为代次字段，不改 Kotlin dummy/compiler phase模型。helper先登记outer/ownerFunc再递归参数；完整children、成员、bounds、typeParameters、accessor、interop事实与applied types核验已接入，Analysis六处活动accessor/super/alias读取已改用快照。23934 providers编译成功，2730生产输入事前冻结且无漂移。
- 97801已退出1：框架14/14；原74为28通过/46失败。7482输入无漂移，七原XML238430字节已归档并实际解压核验。46项分类为pattern语法壳status16、另4条未完成callee、native init定位18、DEFAULT正文2、helper2、modifier warning4。不能把前两轮结果当成这些修订后的验收。
- 随后按相同binding投影修语法壳status检查，并分离文件物理SOURCE捕获与语义roots投影，保留顶层wildcard initializer；wire harness使用官方init/static.init/~init和accessor名称，完整kind/identifier/begin/end/identifierPos唯一匹配及正确期望不变。33736正在完整providers＋原74回归，事前7482输入见`20261114-cjmp-resume-export/projection-inputs.json`，终态前不改输入。原子operator未完成引用正在独立取证；不得按算符名跳过校验。
- C3及完整13余额/P0–P10、全版本/CFIR/API/文档/SourceRegistry、DEFAULT完整正文、helper生成clone/rebind、WARNING通道与R1/R2/R5/R6均未宣称闭合。原70行分值保持历史记账；H6排除余额与v10暂缺路径的既有用户约束继续保留，goal active。

## 2026-11-14 接续：完整输入快照已接入，编译与验收仍进行

- 29327 已退出0，完整frontend编译成功；2729选定生产输入无漂移，post-attr-compile-terminal.json已保存并核验。随后64002实际执行74项SOURCE/CJO联合：60通过、14失败、0错误/跳过；7480输入无漂移，6原XML共102868字节已完整归档并实际解压核验，见20261113-cjmp-c3-export-linkage/export-behavior-terminal.json。不能把此前62/68或源码取证替代当前74项结果。
- 14项失败覆盖两parser：ordinary private Int32/Int64共4项在原生构造器identifier期望init、实际<init>处被新增wire断言阻断；private布局2项同名阻断；DEFAULT正文2项为body=0；默认helper2项为应5声明、实4；public warning4项仍保留。ordinary三声明选择已观察与native一致，但consumer后续断言尚未执行，不登记完整通过。
- 最新有限9项Gate为4 ACCEPT（R2/R7/R8/R9）、5 REJECT（R1/R3/R4/R5/R6）。后续源码已分开SOURCE与CJO loader inline门、补loader优化级别>O1并默认false、限制FFI只处理真实SOURCE；默认CJO入口读取session settings/macro，CJD property不写accessors，构造/析构identifier使用仓颉原生名称。这些修改尚未取得本仓行为终态。
- 新CfirExportAnalysisInputSnapshot已接入共享Analysis：在事实计算之前收齐声明/helper/局部定义/引用和类型依赖，保存状态、实际子边、类型绑定与来源代次；分析移除动态index和共享exportFacts回写，使用本次记录；Selection消费冻结status/facts。86097正在独立Gradle缓存下编译完整frontend，2730生产输入事前冻结于20261114-cjmp-c3-input-snapshot/compile-inputs.json，终态前不改选定输入。输入冻结部分已再次交给原agent只读复审；PRE_CONTENT记录、actual payload needed闭包及DEFAULT正文协议仍OPEN。
- modifier-warning-authority完成29次SDK终态取证、全部modifier WARNING表、SOURCE/CJO和LEX/error/抑制门对照；verification.json记录18个退出0、11个负例/探索输入，初始参数拒绝单独保留。正规WARNING生产通道尚未落地，不能将官方取证计为本仓通过。默认helper的完整独立clone/rebind及共享生成生命周期仍OPEN。
- 原70行计分维持57历史整项、12部分、C3零，447/7/70×100＝91.22%实现估算；全面验收未完成。原13余额与P0–P10完整范围不变，H6排除余额保留分母且不计完成；用户暂不提供v10不阻断修复，goal active、自动cjmp保留。下方均对应历史阶段。

## 2026-11-13 接续实施：C3 导出共享根因（尚未验收）

- 最新已保存终态为16343：任务专用 `.gradle/cjmp-export-home` 配合只读依赖缓存成功绕过共享journal锁，tree、providers均编译通过；serialization因reader缺少IMPORTED/IMPLICIT_USED/GENERIC_INSTANTIATED/INTERFACE_IMPL/GLOBAL五个AttrBit别名失败，未执行测试。2729输入无漂移，isolated-compile-terminal.json已归档并核验。已补齐五个位定义，29327正在相同独立缓存下编译完整frontend，新的2729输入冻结于post-attr-compile-inputs.json；目前serialization、checkers、resolve、两raw builder、entrypoint已实际编译通过，frontend终态尚待取样。两agent已按原ID恢复，只读复审9项Gate和默认helper的完整clone/rebind设计，不写生产输入、不跑Gradle。
- 独立增量Gate为REJECT，9项必修原文及源码SHA保留在private-cjo-authority/export-increment-source-gate.json。后续已修改SOURCE发布、GLOBAL/helper ancestry、native特殊名字、reader effective inline、ordinary/cache模式、结果复制、完整根输入、source predicate、specific顺序和typealias排除；这些修订尚未获新的Gate结论，不能登记为9项已闭合。尤其PRE_CONTENT/FINAL完整图冻结、必要payload边和源码publisher全部原生条件仍待核验。
- testwriter已完成三个官方结构对照：private默认参数helper、DEFAULT函数引用private函数、private布局类型。official1.1.3六次编译及三次flatc解码成功，证据在export-linkage/test-authority/verification.json；原14个fixture哈希保持，新增CJO方法为PSI/LT各15项。新74项联合测试尚未执行。源码默认参数helper尚缺共享生成/完整独立clone和symbol/type/target重绑定，Kotlin额外metadata声明注册不能代替该语义；普通浅copy和共享assignment不是可接受实现。DEFAULT source正文池也保留未完成，不把取证当作生产通过。

- 新基线18464退出1（5m05s），68项仍62通过/6失败，六项身份未轮换；覆盖10209之后的接口alias闭包源码。7476选定输入无漂移，6原XML69470字节已归档并实际解压核验，见 `psi/build/cjmp-verification/20261113-cjmp-c3-export-linkage/{baseline-inputs,baseline-terminal}.json`。
- 官方v1.1.3完整CheckFunctionLinkage（1–656行）、根/body/needed与内容阶段矩阵已核查并归档至private-cjo-authority/{linkage-export-rules-v113,source-trace-linkage-export-v113}.json；Kotlin映射确认facts归属tree attributes、共享分析归属providers、格式选择归属serializer；native linkage不存在同语义Kotlin counterpart。
- 本轮正在实现tree前序事实、共享linkage固定点、诊断统一消费及CJO声明图/body独立选择。89338为当前生产编译（`:compiler:frontend:compileKotlin`），2728生产/src/gen与构建配置已事前冻结，见本目录compile-inputs.json。未终态前不修改生产输入；testwriter仅在独立CJO测试文件与build证据目录工作，不跑Gradle。新修改尚未通过行为测试及独立Gate，不计作已验收。
- 原70项逐项仍57历史整项、12部分、C3零，447/7/70×100＝91.22%实现估算；全面验收未完成，13原余额/P0–P10完整范围保留。本轮从当前70行实际复算63.85714285714286/70，未增加分值。H6排除余额不实施、不计完成且保留分母；v10暂不提供路径不阻断修复，目标卡工具当前实测active，自动cjmp保留。下方“无运行Gradle”及blocked均为历史阶段状态。

## 2026-11-13 当前终态：共享108/108，C3 SOURCE/CJO联合62/68

- **无仍运行Gradle；本轮不再以旧“运行中”代替终态。**10209退出0（2m54s），extend索引24/24＋providers84/84，共**108/108、0失败/错误/跳过**；含完整参数身份、目标重排及传递父边Alias<Int64>/Int32正负例。3670选定输入事前冻结、终态无漂移，9原XML23839字节已完整归档并实际解压核验，见shared-state/{alias-inputs,alias-terminal}.json。
- 84635退出1（1m19s）：联合**68项62通过/6失败，0错误/跳过**；原44仍42/2 public警告；新SOURCE+CJO24为**20通过/4失败**。6原XML69482字节、7433输入无漂移已归档核验，见source-cjo-matrix/{path-inputs,path-terminal}.json。SOURCE首轮41716为4/44，本轮消除了其中38个失败；新增binary20个正负/真实候选身份方法已通过。后续接口闭包alias变更由10209编译/定向验收覆盖，未再跑这68项，不将84635扩大为修改后全量结论。
- 新CJO harness的正式stdlib classpath、完整kind/符号名/源范围wire身份和文件路径身份/UTF-8行列断言均已实际验收；保留原fixture、所有正确期望及候选notes。剩余6项为同一public警告在SOURCE/CJO×两parser中的4项，以及ordinary private Int64导入多报在两parser中的2项。标准库配置和路径显示问题已解决，不再把它们列为生产剩余缺口。
- 四项存储状态有限源码Gate为**ACCEPT**：禁implicitBoxing＋generic-return guard、传递泛型上界/交集槽及alias入图、完整目标部分映射＋真实接口闭包、独立DEFAULT位写出。接口闭包旧REJECT已按semanticExpandedType统一key/lookup/substitutor/父递归修复，并有10209实测。此Gate只覆盖这些状态修复，不是C3整体批准；DEFAULT=true的binary继承case仍被前置public警告阻断，不能虚报该断言已通过。
- ordinary private CJO Authority已核验原生allDecls只有PrivateGeneric/T/init、ClassInfo.body=[3]，两个private select均未导出；loader恢复完整FuncTy，GetMemberDecls不删private。根因在本仓producer未消费真实linkage/导出模式/owner条件，不能按Library origin在GenericChecker过滤。真实schema、tool/输入/CJO/source SHA及v1.1.3规则在c3-roundtrip-writer/private-cjo-authority/{authority,source-trace-v113}.json。当前CFIR尚无完整linkage结果，CfirGeneralSemanticsChecker也登记了V1简化；下一必须建立共享linkage/export事实，并拆开声明图收集与容器body选择的原生规则，尚未实现。
- C3下一完整工作为上述导出选择、正规WARNING通道和全部modifier warning表、正式SourceRegistry/fileID/common预留/ordinary重新登记及parser/raw/provider/CJO/宏/LL同域绑定、原生顺序与末级tie；全版本、enum/macro/FFI/static及其他原余额仍需整体验收。两个agent均已结束/关闭，可按原ID复用上下文。用户暂不提供v10路径不阻断当前修复，自动cjmp保留。
- 原70行逐项仍**57历史整项、12部分、C3零**，63.85714285714286/70＝**91.22%实现估算**；全面验收未完成。H6用户排除余额保留分母、不实施、不计完成。本轮不靠缩小范围或局部绿上调百分比，完整13条原余额/P0–P10仍保留。

## 2026-11-13 C3共享层107/107，新增binary矩阵暴露真实缺口

- 90001已退出0（4m24s）：extend索引23/23（包含I<Int64>/I<Int32>和目标形参重排两项新回归），完整providers84/84，共**107/107、0失败/错误/跳过**。9原XML23655字节已完整归档并实际解压核验，3670选定生产/相关输入事前冻结、终态无漂移。证据为20261113-cjmp-c3-shared-state/{revision-inputs,revision-terminal}.json；69906仅编译失败记录单独保留，不计行为运行。
- 新StoredMemberInstantiationCjoTest在PSI/LT各执行原12 SOURCE fixture与正式writer/loader消费，未修改原fixture期望；两个NONE/private用例另有独立ordinary CJO official actual，两个consumer均cjc成功，不将SOURCE Int64错误复制成binary期望。writer独立实现和取证在20261113-c3-roundtrip-writer/；主线程复核后将固定String/Marker断言统一到真实ConeClassifierType，并保持具体载体类型相同检查。
- 43840已退出1（1m36s），联合**68项44通过/24失败，0错误/跳过**。其中原SOURCE/PreCheck44仍42通过/2 public警告失败；新增CJO24为2通过（privateInt32两入口）/22失败。6原XML155143字节完整归档核验，7433选定输入无漂移，见20261113-cjmp-c3-source-cjo-matrix/{inputs,terminal}.json。该矩阵增加覆盖，不能把总失败数增加混称原44回归或全量CFIR结果。
- 新失败已区分：fresh CJO harness漏正式stdlib导致String未声明；按begin查wire记录误把Marker及隐式ctor混成多个记录，均由writer修测试基础设施；**ordinary private Int64 CJO消费多报GENERIC ambiguity**与官方0-error相反，属新的生产根因，由主线程按真实ASTWriter/ASTLoader/ty/成员输入继续取证，禁止按Library origin猜测删除private。继承public冗余警告继续保留。
- writer已修新CJO harness：仅将正式模块配置的binary classpath（含stdlib）接入fresh配置，源根独立；wire定位按完整kind、原符号名、起止及名称锚点唯一匹配，未改原期望/输入。**70333正在**联合68项复验，7433输入冻结在source-cjo-matrix/revision-inputs.json，尚无终态，不在运行期间修改源码。107/107后还为无别名展开入口补上界Alias<U>先进入真实类型域的处理：CfirTypeResolver在该入口可保留ConeTypeAliasType，不能漏掉其到泛型节点的传递边；90001及43840不覆盖这条后续修改。四项状态有限复审和ordinary private Authority仍进行中；RootRegistry/type-fileID顺序、警告通道、其余C3/原13条余额及P0/P10仍OPEN。
- 原完整70行保留，逐项447/7分，**91.22%实现估算，全面验收未完成**。11月8日以来未有原条目整项闭合；本轮已核验的是107共享测试与原44中42通过，不能提前给C3整项分数。用户暂不提供v10路径不阻断修复，自动cjmp保留。

## 2026-11-13 C3复验42/44，继续修独立Gate缺口

- 19868已退出1（5m28s），两入口回归**44项42通过/2失败，0错误/跳过**：SOURCE＋真实CJO的PreCheck两类各10/10；SOURCE存储成员两类各11/12。4原XML共25766字节已完整归档并实际解压核验；7429选定输入事前冻结、终态无漂移，见20261113-cjmp-c3-behavior-revision/{inputs,terminal}.json。相对41716的4/44，本批38个失败转通过；不是全量CFIR/API验收。
- 剩余两项为inheritedCounterpartMarkerCollision在两parser中漏报3条官方public冗余警告，真正的泛型实例化歧义已经按期望产生；未修改正确fixture。当前ParsingDiagnostic为ERROR-only，警告不能塞入该通道或按用例增补source条件。
- 本批已验证的新生产依赖链编译覆盖providers/serialization/checkers/resolve/两raw/entrypoint/frontend；三容器装配、发布表与实例化副本隔离、普通extend投影、独立完整比较对缓存及trigger重放已落地，公开表/API和peer包关系移出impl/checkers。有限Gate再次**REJECT**五项：CmpTyByName/CmpNodeByPos及逐extend合并顺序；禁止隐式装箱并带generic-return guard的返回兼容；按完整类型实参的extend关系；传递泛型上界槽；Source→CJO DEFAULT位。
- 已继续修共享根因：公共AbstractTypeChecker增加禁用implicitBoxing的明确入口；providers用generic-return guard及传递泛型节点＋交集槽；extend DEFAULT关系改用目标部分映射及完整实例化接口闭包，保留独立peer排序查询；CJO producer保存DEFAULT位。这些是19868之后的修改，尚未重新编译，不以该次42/44覆盖当前源码。
- 69906共享回归已退出1（3m54s），仅providers编译失败：GenericTypeMapping错误假定ConeCangJieType有统一kind，未执行resolve/providers测试，也未读取旧XML冒充本次行为结果。3670选定输入无漂移，compile-terminal.json已保存。已按具体Cone载体、primitive kind及class/interface标志修正；ClassThisTy原生仍CLASS，This标志不作为映射kind条件。**90001已开始**同一共享回归，3670输入重新冻结在shared-state/revision-inputs.json，尚无终态。
- Source顺序取证确认当前没有正式native fileID：SOURCE在raw前需共享登记owner执行AddSource/公共预留/重复来源复用；CJO Position.file是包文件表索引，common FileInfo.fileID与ordinary加载后ID的规则不同。writer当前仍用包内index作FileInfo.fileId，位置resolver只保留path/行列。这要求完整编译排序域＋来源binding贯通parser/raw/provider/CJO及宏/LL，不能以文件名、列表index+1或identity排序代替；末级原生指针tie也未有可移植确定序证明。该RootRegistry仍未实现，C3不加分。
- 官方新增16个followup cjc变体均有终态，11编译成功/5实例化碰撞，输入哈希无漂移；没有执行生成程序。证据为20261113-c3-generic-member-identity-probes/followup-cjc-only-summary.json与followup-root-extend-state-source.json。当前继续原C3范围、SOURCE/CJO及原全版本/生产边界；原70项逐行447/7、**91.22%实现估算，全面验收未完成**，不以局部42/44增加分值。

## 2026-11-13 C3共享声明与存储成员表迁移，首轮失败后继续修复

- 用户确认继续修复、暂不提供原v10路径；该基线比较保留待办，不再重复询问，不阻断当前实现。实现估算仍91.22%，原70项及P0–P10分母不变；从11月8日至今未有原条目整项闭合，局部修复不能冒充整体推进。当前优先完成C3代码、复审和实际测试。
- 官方G1/G2首次新增测试38656在compileTestKotlin因useHandlers调用形式退出1（24s），未执行测试；3个tests-gen文件由Gradle按新fixture更新，漂移已记录于c3-precheck-red/compile-terminal.json。修正测试入口后49488真实20项 **6通过/14失败**（48s），两个parser均复现G1多报和G2漏报，common-only调用、无SPECIFIC及未标记对照通过。7406选定输入终态无漂移；2原XML158283字节已完整归档并解压核验。
- 新独立 `cfir:semantics.api` 对位Kotlin FIR接口模块；声明helper在resolve/calls/overloads实现并由entrypoint装配。四参显式ConeSubstitutor先投影owner再映射自有header，泛型数量不等不生成映射但仍比较参数；构造器借用refs不计自有参数。共享FunctionParameterTypeEquality只比较当前参数类型、明确代换和IDENTICAL，错误类型不形成有效签名。未引入Kotlin specificity或泛型上界约束系统。
- 新PreCheck owner以RAW/STRUCTURE/FINAL及快照/原声明/来源/自身位缓存，读取未doNotExport过滤的merge声明体，函数按名字组自身SPECIFIC删除全部自身COMMON；general原始输入保留current/found.front角色规则。class/extend/package/local签名与macro/enum/FFI/static组消费者已迁移，旧export-filtered DeclarationConflictMemberView、checker同签名/physical/paired common删除和late声明指针/旧签名/default-interface屏蔽已删除。此代码迁移尚未完成本轮全面复审与行为验收。
- 追加官方generic证据18个variant终态，21旧源由13两阶段variant覆盖；源码确定独立decl/ty/structTy、首个命中及abstract存储替换、private/实例ctor副本补入和晚期不替换。原始源码/命令/JSON/候选位置/哈希在20261113-c3-generic-member-identity-probes/，没有直接内存MemberMap dump；16新边界及combined的extend g完整性仍未证。新12个SOURCE fixture及PSI/LT两类已按actual准备，不声称执行；真实CJO泛型往返仍属余额。
- 31299正规generateCfirErrors退出0（1m7s）；DUPLICATED_ITEM_IN_ENUM经生成器同步。80220完整providers:test退出0（5m9s），**84/84**；8原XML19018字节已归档核验，897选定provider/tree/cones/common/resolution输入无漂移（不包括其余依赖源码）。该命令实际编译了新API、providers、checkers、resolve、raw、entrypoint和frontend；不以编译/原84测试代表新存储表已验收。65817测试生成入口退出0（25s），新fixture生成代码已准备。
- **41716已终态退出1（1m14s），44项为4通过/40失败，0错误/跳过。** 7428选定输入无漂移；4原XML共488936字节在20261113-cjmp-c3-behavior-first/terminal.json完整归档并核验。多数用例被package PreCheck错误要求物理file与消费session相同阻断；Platform管线会以specific session遍历common/specific文件，已按两个实际session取同包原声明并去重。该修正尚未复验。
- 有限源码Gate为**REJECT**：装配三容器顺序、published表与instantiation副本隔离、普通extend owner投影、needImplement/DEFAULT/upperBounds及清理状态、全部晚期比较对与cache重放、枚举VAR/FUNC分类和公共API边界仍需修复。新published接口及kind已加入但调用方尚未补齐；当前源码尚未重新编译，不把80220历史编译视为当前通过。已经继续改为按声明和真实Cone类型实参缓存全部比较对、在每个trigger重放，正文递归去重仍与原生分离；该修改也尚未执行测试。
- 从11月8日至今未有原条目整项闭合；优先完成当前C3编译、复审和行为验收后再开下一批。原70项447/7、91.22%实现估算不增分，全面验收未完成。C3/E9及其他12原余额、全版本parser、真实宿主/宏/constructor、非空DFA/退休跨图边、IDE/文档13违规、全量CFIR/API和v10待核全部保留；用户暂不提供v10路径不阻断修复。

## 2026-11-13 完整复验终态与当前剩余缺口

- **89780 已终态退出1（17m43s），不再运行或重启。** 完整原XML台账为CFIR **8643通过/90失败/437跳过，9170项**，Analysis API **1467通过/51失败，1518项**，均0 errors；Gradle控制台CFIR为9169项/436跳过，差1个跳过项，计数差异仍待裁决，两套原计数分别保留，不以其中一套覆盖另一套。1741份原XML共7910614字节已无损归档、逐份解压核验长度及SHA256；10688唯一testcase-key与141个失败全部建账。7395份选定源/测试/配置输入事前冻结、终态无漂移；范围不包括未选模块或安装依赖。证据为 `psi/build/cjmp-verification/20261113-cjmp-post-body-full/{inputs,terminal,testcase-ledger,failure-summary,previous-run-comparison,verification-summary}.json`。
- 对23511逐key比较：CFIR **6个既有静态修饰符失败转通过、0新增失败、0移除**，53个新增键为46通过/7跳过；其余90失败及消息哈希不变。API仍51失败、0状态变化、0新增/移除，其中extendCheckSequencePeerNote和groupedPaths两个失败消息哈希变化，须继续调查。23511是本轮修订前完整基线，不能代替原计划v10；真实 `20260928-cjmp-final-full-v10` 仍未找到。
- 本次 `validateDocumentation` 仍失败，13项违规均为独立IDE/DevEco双语入口及相关链接缺失，不能用占位文档宣布完成。当前CFIR失败按套件职责分为LLT两入口各14、宏两入口各28及4个直接用例、extend诊断参数2；API为annotations4、docProvider7、expressionTypeProvider7、resolver4、symbolRelationProvider7、typeInfoProvider7、visibilityChecker7及integration8。分类只定位调查范围，不证明共同根因或CJMP回归归属。
- C3新官方actual G1/G2已完成：cjc1.1.3同包common编译、specific带实际CHIR及common CJO。G1证明同Names组任一自身SPECIFIC使全部自身COMMON函数从声明检查中删除，不比较签名；G2未标记common owner成员的CJO位为COMMON=false/FROM_COMMON_PART=true，仍保留并报重载冲突。实际Sema owner指针和Names组已取证；common-only不同签名调用独立运行输出22，不能把声明规则套进调用。原无witness程序的exportID ICE及准备错误分别保留，不计为成功见证。完整原输入/命令/JSON/CJO位/组依据在 `20261113-c3-declaration-group-probes/`。共享PreCheck输入、overloadability与真实继承替换框架正在实施准备，尚无修改后验收。
- 直接读取当前原70行复算：57历史整项、12部分、C3零，`447/7/70×100 = 91.22448979591837%`，**91.22%实现估算；全面验收未完成**。本次6项测试消除不新增原计划整项分数。持续工作授权保持，goal工具本轮实际返回blocked，未主动设置暂停/完成；该卡状态与实际已推进的代码工作分别记录，自动cjmp保留。

| 原条目 | 当前计分 | 仍需完成或全面验收的工作 |
|---|---|---|
| C3 | 0/1 | 独立声明PreCheck输入及自身位/Names组过滤；统一static、重定义、local/macro签名消费；泛型实例化读取providers真实继承更新身份，不能用物理owner直接推断替代。 |
| C4 | 2/3 | 所有scope/tower/调用消费者统一实际化视图，删除散落遮蔽与独立候选过滤；全生命周期验收。 |
| D5 | 2/3 | 声明级override和private extend在所有scope、继承及实例化消费者的完整验收。 |
| E6 | 1/2 | 默认实现规则在源码、宏展开、CJO和历史版本的完整一致性。 |
| E7 | 2/3 | 注解版本分类和通用/专用检查器在全版本、全部目标的完整验收。 |
| E8 | 1/2 | 外层泛型映射与约束兼容性在LL/CJO、两parser及跨版本的完整验收。 |
| E9 | 1/2 | extend raw mangling覆盖全部类型、异常语法及版本，保持官方目标/接口/约束key。 |
| E12 | 2/3 | 共享CJMP检查器的生产全图调度与LL端到端验收。 |
| F4 | 1/2 | 精确语言版本、first-wave及模块DAG边界。 |
| G1 | 1/3 | 统一指令/golden、全部CLI/LL/IDE入口端到端；真实fragment、宏与专用constructor生命周期。 |
| G3 | 1/2 | standalone/LSP文件归属的多候选消歧和完整生产场景。 |
| G5 | 1/2 | 共享TYPES语境的嵌套作用域、extend错误This及完整构造器验收。 |
| H6 | 6/7 | 用户排除的CHIR/后端余额保留分母、不实施、不计完成。 |

P0/P10跨条目门禁继续开放：普通parser的完整modifier scope/error表和版本选择（现有red10项5失败）、非空PersistentFlow及真实退休跨图邻接、真实IDE诊断提交、13项文档违规、完整模块/官方矩阵/原v10逐key比较及最终框架复审。下方同日“运行中”均为已被本节终态覆盖的历史阶段。

## 2026-11-13 static abstract 属性与完整签名切片通过，全面回归仍开放

- 已完整归档23511的1738份原XML（7919281字节）、10635唯一testcase-key和147个失败；初始完整CFIR8591通过/96失败/430跳过、API1467通过/51失败是本轮修订前的完整基线。后续a1-full仅作辅助比较：90原先通过的键失败、6新增失败、2移除；它不是原计划v10。原始20260928-cjmp-final-full-v10仍未找到，已向用户异步询问保留路径，当前修复不等待该信息。
- SDK1.1.3合法common abstract容器中的静态显式abstract无体函数，仅报sema_missing_func_body；显式COMMON且有函数体/getter的两个正控只报explicit-body，不显式COMMON的两对同时报missing与explicit-body。官方SetCJMPAttrs先COMMON再HasDefault，不能用owner角色替代成员COMMON，也不能用SPECIFIC的HasDefault豁免推导COMMON_WITH_DEFAULT。原输入、JSON、命令分别在20261113-cjmp-extend-static-abstract-authority和20261113-cjmp-common-default-skip-authority。
- STATUS已删除static+explicitAbstract清位，CfirStatusResolver按Kotlin对应拆为独立文件，死statusOrNull helper和无用imports删除。共享body checker严格取直接class owner，完整处理compileCjd、COMMON_WITH_DEFAULT、ObjC mirror及FOREIGN条件；property按非合成getter存在判定。static consumer删除错误ABSTRACT冲突。共同语言属性查询复用现有HasDefault及CJO存储位分派；MISSING factory经正规生成器选完整callable签名，PSI/LT保留返回类型、property、accessor、constructor/main及真实偏移。SPECIFIC_HAS_DIFFERENT_MODIFIER用正确MessageFormat apostrophe转义。
- 95152真实parser red为10项5失败（37s），7347选定输入无漂移、2XML12524字节已核验。它证明普通modifier scope/冲突发布仍缺失；该parser全表尚未接入，不能由CFIR语义切片绿代替。完整113错误表、105来源、46本地发布tag差异及warning表证据已保存于20261113-cjmp-full-modifier-scope-authority；16旧tag重复CONST的标准库构造取值尚未确证，未选择first/last。
- 23418在checker编译因不必要且不存在的SymbolInternals标注退出1（1m4s），没有执行测试或计入旧XML；3002输入无漂移，compile-terminal保留。删除该标注后的26630实际raw模态类15/15（2m16s），1XML3159字节解压验长度/SHA、3002输入无漂移。
- 74785退出1（5m1s）：CFIR切片335通过/4失败/134跳过（473项），完整LL256/256；98XML393875字节已归档核验、7370输入无漂移。几何17/17及原六static语义目标均通过；四失败为两个parser下源码CJO存储位错误断言与诊断引号。源码改为验证正式语言属性，全部状态、消息及范围断言保留，生产body消费同一查询，renderer按官方文案修正。
- 4366随后CFIR测试在新增when非穷尽处编译失败，未执行CFIR；完整LL256/256、CJO默认元数据9/9，76XML81886字节已核验、7395输入无漂移。补明确错误分支后的62960实际CFIR切片343通过/0失败/135跳过（478项，2m4s），23XML303666字节已归档核验、7395输入无漂移。证据为20261113-cjmp-static-abstract-body-matrix/{terminal,revision-compile-terminal,final-terminal}.json。135跳过不计通过，切片不代表完整CFIR/API。
- 有限source gate最终ACCEPT覆盖上述body/status/Source-CJO查询与signature owner，真实PSI/LT geometry17项已执行；不是原70项最终parity。C3追加审计已明确声明、调用、泛型实例化三个过滤策略不同，以及extend非函数冲突图、继承输入、overloadability和note集合仍未统一；29分支矩阵与精确trace在20261113-cjmp-c3-candidate-authority，旧历史结论不能覆盖官方声明名字组规则。
- 原70项逐行仍57历史整项、12部分、C3零，447/7分，91.22%实现估算，全面验收未完成；H6排除余额保留分母。**89780已实际开始完整CFIR/API及validateDocumentation复验**，7395输入冻结在20261113-cjmp-post-body-full/inputs.json，尚无终态；不能把旧完整基线或本轮切片当该次全量结果。继续C3/E9/P0/P10、真实fragment/宏/constructor、非空DFA/退休跨图边、IDE入口及原余额。goal active，自动cjmp保持。

## 2026-11-13 模块模式持久化与LL复验通过，完整CFIR/API尚未通过

- 上轮为实际进展，本轮复核所有旧Gradle句柄均已终态。首次共享边界trace71085同族57/57（7m45s），3580前的3578冻结输入无漂移、6XML162718字节已归档。trace本身不计修复，通过不能关闭原先轮换失败；所有临时stderr均已移除。
- 新模块生命周期回归24673先被EDT约束阻断，属于测试基础设施错误；改为EDT真实cache退休后的40532实际0/1，证明common session首次COMMON、同一模块重建NONE（38s），3580输入无漂移、原XML2164字节。源session弱缓存与Kotlin一致，错误在CJMP_MODE只被注入瞬时session，而模块配置和session工厂不能重现。
- 新CaSourceModule.cjmpCompilationMode及CaCjmpCompilationMode由Analysis API定义，test/standalone模块保存不可变配置。LL工厂每次从模块读取，未指定时按directDependsOn/implementing图推导，显式NONE保持关闭，未改变cjnative平台或弱缓存。旧8处测试/harness模式补注册删除，保留全部语义/身份/相位断言。99905同族61/61（4m46s），3582输入无漂移、8XML15340字节。
- 有限gate先要求补dangling上下文模式、发布前/全读取边界的消费session校验和null图分支；已全部修订。进一步要求隔离身份判据，最终用同一CaModule、同一mode/context、仍有效旧产品、不同session重建身份测试拒绝且缓存无新增条目。5项生命周期实际覆盖显式三角色、无配置四模块/优先级、cache发布前拒绝、context/dangling重建，最终有限源码ACCEPT。
- 23829第一次新完整LL实际 **256/256**（1m30s），3585输入无漂移、75XML79824字节。17224中LL结果75份XML与此完全相同，属于缓存复用，不计第二次实际完整执行；此前“两次256/256”表述据哈希核验已更正。10064随后使用test任务级--rerun实际重新执行，退出0（1m4s），完整LL **256/256**；7346份P10选定输入终态无漂移，75XML79824字节已归档并逐份解压核验。75份XML的SHA256和执行timestamp均相对23829发生变化，队列f319f222为DONE/0，属于第二次实际执行。证据为module-mode-stability/ll-rerun-terminal.json及ll-rerun-comparison.json。
- standalone新增普通cjnative common/specific工程经真实SourceModule配置和分析入口完成无错误诊断及specific调用选择；24735完整两类 **13/13**（27s），3610输入无漂移、2XML4154字节；SourceMode字段与Ca枚举API surface生成/检查通过，仅证明当前源码surface一致，不是二进制兼容或全面验收。此前新增用例缺MAIN_FILE_NAME仅为测试入口错误，已改directive；错误task名未执行行为测试，实际使用checkApiSurfaceDump。对应原XML/命令保留于module-mode-stability证据目录。
- **23511已终态退出1（20m5s）**：完整CFIR 9117项，8591通过、96失败、430跳过；完整Analysis API 1518项，1467通过、51失败、0跳过，均0 errors。7346份选定源/测试/配置输入事前冻结且终态无漂移。1738份原XML共7919281字节已无损归档并逐份解压核验长度/SHA256；完整10635个唯一testcase-key及全部147个失败已建立台账。证据为20261113-cjmp-p10-full-cfir-api/{inputs,terminal,testcase-ledger,failure-summary}.json。早先超大JSON输出截断没有成为有效归档，本次通过内存分块与apply_patch保存完整原始数据，不以截断输出替代报告。
- 按实际套件职责初分，CFIR为静态修饰符6、PSI/非PSI LLT各14、宏56个生成用例及4个直接用例、CJMP extend诊断参数2；API为annotations4、docProvider7、expressionTypeProvider7、visibilityChecker7、symbolRelationProvider7、typeInfoProvider7、resolver4、integration8。分类仅定位调查范围，不证明共享根因或新增回归归属；必须按官方证据逐族修复并与真实v10逐key比较。原快照20260928-cjmp-final-full-v10仍待定位，已找到的20260930-cjmp-a1-full是后续快照，不能冒充v10。
- 原70行仍57历史整项、12部分、C3零，447/7分，**91.22%实现估算，全面验收未完成**。G1统一指令/golden和所有生产入口仍未全部闭合，P0/P10、C3/E9、真实fragment/宏/constructor、DFA/跨图边、IDE/文档余额保留；goal active，不新建小目标，不停止自动cjmp。

## 2026-11-13 本轮终态：冻结行列映射通过，生命周期余额开放

- 35223已退出1（11m43s）：**PSI完整编译产品类23/23、完整LL249/251、2失败**，0错误/跳过。冻结3578份选定输入终态无漂移；75份原XML85030字节已无损归档并逐份解压核验：`20261113-cjmp-frozen-lines/{inputs,terminal}.json`。CRLF/emoji的59个UTF16单元、6行、固定行首与列号，以及初建/正文换代使用同一产品mapping均通过；有限源码review ACCEPT。
- 本次失败为failedGroupPreparationIsEvictedAndRetriedFromTheSameInput未抛预期异常、CfirCjmpPatternMatchingTest.failureContinues断言失败；前轮first-match和caller-first此次通过。旧stub两项已由完整LL消除，std.core真实平台spine与binary的19808节点/父子序号通过，decompiler17/17；这些完成变化不关闭仍在轮换的source/session/provider/family生命周期问题。
- 四个本轮验证层分别保留：定向30/30；decompiler17/17；std.core结构1/1；PSI编译产品23/23。CFIR default切片仍是6通过3跳过；完整CFIR/API/v10和最终review未执行，不能从这些切片推出全面验收。
- 后续工作依据首次group计算及冲突建立处的真实配置/代次/身份/排序键和candidate plan继续定位；目前只证明raw命中未校验当前context、临时配置未必在session重建后重现及group key缺少源代次/配置维度，不能据此武断认定全部失败由某一个点造成。行列缺口已修，模式/声明身份和发布顺序仍开放。
- 当前按原70行计分仍57历史整项、12部分、C3零，447/7分，**91.22%实现估算、全面验收未完成**。H6用户排除余额保留分母、不实施、不计完成；C3/E9/P0/P10、真实fragment、宏/专用constructor、非空DFA/实际退休跨图边、IDE及文档门禁继续开放。goal active，自动cjmp保留。下方“正在运行”均为对应阶段的历史记录。

## 2026-11-13 结构验收通过与冻结行列映射接入

- 86615已退出1（21m23s）：**完整LL250/251、1失败；decompiler17/17；结构工具0/1**。3578选定输入事前冻结、终态无漂移，77原XML89493字节已无损归档并解压验长度/SHA256：`20261113-cjmp-compiled-prefix/{inputs,terminal}.json`。旧stub两项已消除；唯一LL失败为concurrentFamilyAndTargetImplicitCommonChain配对null，mixedModifier本次通过，顺序/并发余额保留。
- 生产前缀增量有限源码ACCEPT，source/classfile261、builtins/cjo dispatcher265同步。工具此轮只剩FILE+1；现在直接读取FileElement.stubbedSpine.spineNodes，根计一次，并比较类型、最近stub父节点位置和直接子节点序号。47306退出1（5m40s）：**std.core结构1/1、binary/AST均19808且无层级分歧；完整LL249/251；CFIR default6通过3跳过**。3578输入无漂移，78原XML90600字节已无损归档并实际解压核验：`20261113-cjmp-platform-spine/{inputs,terminal}.json`。
- 47306与86615冻结输入仅差stubs诊断工具单文件，LL/CFIR生产与LL输入完全相同；失败轮换到topLevelSpecificFirstMatch缺Occupied及defaultArgumentInferredCallerFirst多common CONFLICTING_OVERLOADS。不能据一轮某项绿关闭初始化/身份/顺序问题，不修改语义期望。
- Kotlin mapper确认raw命中不验证当前session parsing context，临时模式需在session重建时从模块配置重现；group key无配置/源代次。late override本身不足以解释全部轮换失败，仍需在首次group及冲突边建立处记录真实session/module、origin/target/product、symbol、位置、candidate plan及ref/resolveState。
- 另一实际输入缺口已修：非物理target的CjPsiSourceFileLinesMapping缺Document时返回(-1,-1)，CJMP排序读到(0,0)。Parsed产品现用已有toSourceLinesMapping冻结词法文本行列，LL初建与换代使用同一产品映射，保留CR/LF与UTF16；新增独立CRLF/emoji固定偏移测试及完整正文产品映射身份断言。**35223正在PSI编译产品类与完整LL验收**，3578输入冻结在20261113-cjmp-frozen-lines/inputs.json，尚无修改后终态，不宣称它解释全部轮换失败。
- 原70项仍57历史整项、12部分、C3零，447/7分，**91.22%实现估算，全面验收未完成**。H6排除余额保留分母；原全部余额、非空DFA/真实退休跨图边、真实fragment/宏/constructor、P0/P10、CFIR/API/v10、IDE及文档13项继续开放，goal active。

## 2026-11-13 完整LL复验与compiled stub前缀根因

- 70635扩大运行退出1（3m11s）：**完整LL248/251、3失败；CFIR默认参数切片6通过/3跳过/0失败；std.core stub结构诊断0/1；文档13项**。3575份选定输入事前冻结、终态无漂移；78份原XML共5897644字节已无损归档并实际解压核验长度/SHA256，见`20261113-cjmp-full-ll-and-default/{inputs,terminal}.json`。不称9项CFIR全通过或整个LL绿。
- LL两个旧失败仍为stub19700/AST19808，两份实际堆栈均从StubBasedAnnotationDeserializer.kt:125的typeReference.text进入FileTrees.reconcilePsi；不绕开AST触发点掩盖结构失配。genericVariants本轮通过，但mixedModifier新增失败，静态common函数与specific enum variant未配对。enum完整执行顺序余额继续开放，不能据此断言已修其共享根因。
- 现有CjoStubAstConsistencyDiagnosticTest提供std.core真实分布：ANNOTATIONS少54、MODIFIER_LIST少54，平台spine19808；其直接遍历未计文件根，原工具计数19700/19807、FILE+1，不能把工具的全部重同步分歧当作真实结构差异。原报告完整保留在stubs XML的stdout中。
- 已从源码定位packageDirective与property accessor的两类缺失：CangJieParsing.parsePackageDirective、parsePropertyAccessor均生成前缀，而binary两个入口未调用共享header builder。现在复用createEmptyDeclarationHeaderStubs，保持前缀在名字/参数之前；SOURCE_STUB_VERSION从260升261，共享源码/classfile/builtins缓存版本同步失效。没有按std.core名称、108计数或触发fixture分支处理。
- 86615正在冻结3578份输入复验完整LL、std.core结构诊断与完整CompiledStubShapeTest/DecompiledTextBuilderTest；尚无修改后终态。原70项仍57历史整项、12部分、C3零，**91.22%实现估算，全面验收未完成**，goal active。C3/E9/P0/P10、完整CFIR/API/v10、真实fragment、macro/constructor、IDE/文档及非空DFA/真实退休跨图边证据继续开放。

## 2026-11-13 诊断提交通过与参数默认图保留验收

- sourceFile 修复的 96855 已退出1（18m35s），19/20：正文15/15、enum3/3，constantPattern通过；laterSemanticError多报UNREACHABLE_PATTERN。不是修改期望，而是继续修共享reporter：report映射到origin之后，checkAndCommitReportsOn也使用同一origin来源提交，保证Sema错误先于CFA gate可见。
- 补跑队列39c60e9d已DONE/退出0，原执行句柄在接续时缺失；原XML证明完整三个定向类 **20/20**（postSema2、正文15、enum3）。3份原XML5174字节已无损归档并实际解压核验长度/SHA256：`psi/build/cjmp-verification/20261112-source-file-path/second-terminal.json`。先前19/20的6791字节原XML也保留于first-terminal。两次均仅终态采样，没有事前冻结，不称无漂移。
- 默认参数草稿已实际落地。21576完整正文类退出1（2m41s），**15/17**，两个新增named-default用例在函数重建后默认值表达式identity改变，旧15项仍通过。3234份选定输入事前冻结、终态无漂移；1份原XML7963字节已归档并解压核验：`20261112-cfg-retirement-proof/{inputs,red-terminal}.json`。官方9个probe均退出0，新fixture与已编译初始probe字节SHA相同，不能降低默认值或参数图身份断言。
- 根因是BodyStateKeepers.VALUE_PARAMETER在准备阶段将已完成默认值重新guard为lazy。现在按参数自身BODY_RESOLVE状态保留该独立区域；共享声明resolver仍登记参数作用域，DFA仍为新父图创建参数入口/出口，复用正式参数图。新增直接断言保证新函数图仍引用旧默认图、参数边界完整。未改未解析参数的普通建图/解析入口，没有在测试中合成flow或图。
- 四份旧golden已补全：simpleClass/resolveTargetByCall的CJMP_FINAL_MATCHING阶段，以及basic/libraryBinaryDeclarations源码已有count=0的lazy initializer。只修改渲染协议遗漏，不改cj或诊断。KotlinPsiRawFirBuilder的LAZY_BODIES及本仓按entries遍历是依据；未据此宣称整个LL harness已与Kotlin完全对齐。
- 66688已在resolve编译因缺controlFlowGraph扩展导入退出1（47s），未执行行为测试；3234输入无漂移，compile-terminal明确无新XML。补齐导入后93710退出1（7m57s），**LL定向30/30**、0失败/错误/跳过；非零退出来自validateDocumentation仍13项既有独立IDE入口/链接缺口。7份原XML8873字节已无损归档并实际解压核验，3234份输入事前冻结、终态无漂移：`20261112-cfg-retirement-proof/{verify-inputs,verify-terminal}.json`。完整正文17、postSema2、enum3及四类渲染切片均通过，不能代替完整LL。
- 参数保留增量取得独立有限源码ACCEPT，依据Kotlin参数独立正文/OOBM契约及本库既定换代方案；不称三处phase分支逐行照搬或全部parity。green原报告实际保留图2/3个、节点10/13个，主PersistentFlow、备用flow和跨图邻接计数均0；节点/内部边/来源身份与非空flow及实际退休跨图边执行是不同验收，后两者仍未覆盖。四份golden本代已实际通过，完整LL中stub两项及enum执行顺序仍待扩大验证。
- 原70行直接复算仍57历史整项、12部分、C3零，分值447/7，**91.22%实现估算，全面验收未完成**。H6用户排除后端余额保留分母、不实施、不计完成；完整LL的stub两项、enum执行顺序、C3/E9矩阵、P0/P10、fragment真实宿主、macro/constructor后续生命周期、CFIR/API/v10、真实IDE及13项文档余额继续开放。用户已再次恢复goal active，本轮没有新建替代目标或变更其状态。

## 2026-11-12 类内对应通过与完整模块复验

- 上一轮32618已退出0（17m7s），**LL27/27、PSI编译对应22/22**，0失败/错误/跳过。类内compute的原owner对应修复后，两种容器请求顺序和退休图排除、未改成员身份、连续partial/DFA snapshot、局部return/call归属及字段公共身份全部通过。4份原XML10839字节已无损归档、实际解压验长度/SHA256：`20261112-class-owner-correspondence/targeted-terminal.json`。该定向运行未事前冻结输入。
- 14500扩大四个完整模块已退出1（3m20s）：**LL240/249、9失败；providers84/84；tree22/22；PSI647/647**，0错误/跳过。3232份选定输入运行前冻结、终态无漂移，158份原XML352598字节已归档并逐份解压核验 `20261112-class-owner-correspondence/{full-inputs,full-terminal}.json`。不能以三个模块绿或27项绿替代整个LL验收。
- 九项为：stub序列化count两项（19700/19808），旧phase/lazy initializer期望四项，FileStructure marker入口一项，SourcePostSemaDiagnostics.constantPattern一项，以及generic enum variant一项。完整失败名称/原消息均在full-terminal，不将旧基线8项机械当作当前9项或声称九项全部为新回归。
- 独立有限审查接受历史entry context从导航签名移除，确认SOURCE旧producer只证明来源、COMPILED仍建完整本代产品；同形返回属性改变可导航但不能因此保留语义。CFG跨图边退休仅按实际失效图identity、双向邻接和incoming表操作，保留未改body/symbol/default图。审查未作70项全面放行；建议补既有flow、默认参数graph及退休父边的直接身份验证。草稿位于 `20261112-cfg-retirement-proof-draft/`，官方命名默认参数初始/修改后程序已验证，当前未落地草稿测试、不计测试通过；普通CFG路径可能无已初始化PersistentFlow，不能借空值断言称其覆盖完整。
- FileStructure测试harness此前以CFIR target PSI作插入key却遍历原文件。已用实际Parsed产品严格原/target双向对应渲染key，不修改cj/golden、缺失或重复对应直接失败。75342定向3项为2/3，FileStructure全类2/2通过；enum payload请求仍失败，随后17949相同enum请求与postSema三项为2/3，enum隔离通过。尚需复核完整执行顺序，不能据隔离通过关闭enum失败。
- 官方cjc1.1.3对原constantPattern程序退出0，实际报告1条 `chir_unreachable_pattern` warning，位于case 0，原JSON与固定v1.1.3源码位置在 `20261112-constant-pattern-authority/cjc-result.json`。其LL期望正确：17949实际CFIR sourceFile.path为null、原PSI路径为/constantPattern.cj，collector因此在postSema前跳过CFA。已在完整Parsed产品上冻结实际原源身份与本代词法内容，LL初次raw及换代都使用同一 `product.sourceFile`；复用已有CjInMemoryTextSourceFile并显式UTF8，不为target伪造physical文件或放开阶段门。
- 96855正在定向验证postSema、完整正文以及enum类，尚无终态。四项旧golden目前仅生成已知规范差异草稿：完整枚举新增CJMP_FINAL_MATCHING阶段，及原源码count=0的lazy initializer；尚未实际修改原golden。原70项91.22%实现估算保持，全面验收未完成，goal active，P0/P10/C3/E9/fragment/宏/constructor/IDE与文档余额继续开放。

## 2026-11-12 partial 验收及类内 owner 对应修复

- 48121集成复验退出1（6m47s）：**LL24/27、3失败、0错误/跳过**。完整正文15项中13项通过，连续两代未改following的partial snapshot及prefix/node身份、真实旧BlockEnterNode来源迁移、partial/full继续解析均通过；局部函数外层symbol、局部symbol/return/call归属和全部主构造字段公开身份检查通过。两项容器采用失败与commonRole测试无文本错误节点期望失败保留。原XML见 `20261112-retained-partial-source/first-integrated-terminal.json`，仅终态采样，没有事前冻结。
- 57795整体在LL编译被可空graph.declaration成员测试阻断（9m42s），continue仍实际执行tree来源图，**4/4、0失败/错误/跳过**；原XML在 `20261112-borrowed-default-source/green-terminal.json`。输入终态采样在后续可空修正之后，清单明确报告该单文件漂移，不能称3162份输入无漂移。LL没有该次新测试结果。
- 95824在daemon消失处失败（未执行行为测试），19195以同一三项范围禁用复用daemon复跑，退出1（6m33s）：**1/3**，官方1.1.0双修饰拒绝完整断言通过，两项容器仍失败。临时统一追踪确认两代完整性均true、输入相同、文件角色NONE相同，失败来自header对应。53868进一步证实目标compute的原owner为null，原header的同槽位存在实际原compute对象；未把该失败解释为CFG重建已通过。
- 根因在共用 `CjPsiGrammarCorrespondence`：真实文法导航签名曾包含来源块历史的parser entry context；由独立factory生产再插入class成员的块，其历史入口不同于当前完整目标文法，导致函数声明整体失去对应。已从导航签名移除该历史输入字段，仍保留真实已匹配父节点、每个词元类型/拼写/身份、owner与参数projection证明；新目标语义仍由完整本代parser产品和LL语义快照独立验证。不是给旧SyntaxOnly seed授予当前语义。临时stderr追踪已全部移除。
- 当前32618正在复跑完整LL正文/字段/implicit-signature及 `CjPsiCompilationParsingTest`，尚未取得终态；不从本段24/27或树4/4推断该最新PSI修复已通过。整体LL/providers/tree、全CFIR/API/v10及独立最终审查仍待执行。
- `validateDocumentation`本轮实际退出1（58s），仍为 **13项**：独立intellij-ide/deveco双语入口缺失及相应九处链接。目录被主仓gitignore排除，此工作树未包含它们；一方维护文档其余本次检查通过，不用占位目录/README掩盖真实IDE余额。
- 原70项逐行状态仍57历史整项、12部分、1零，分值447/7，**91.22%实现估算、全面验收未完成**；H6用户排除余额保留分母。goal保持active，真实fragment宿主、macro/constructor、C3/E9/P0/P10、完整复验和IDE/文档门禁继续开放。本批未加整项分值。

## 2026-11-12 公开身份、借用默认值与保留 DFA 状态

- 公开来源入口统一到真实原 PSI；补齐 file、constructor、typealias、named function、property、value parameter 遗漏的共享相等/哈希方法。类型参数上界、指针和身份方法落到对应 `CaCfirTypeParameterSymbolBase`；参数指针和缓存键从实际 owner 列表按 symbol identity 取下标，删除外部 owner/PSI/index 副本及专用构造路径。关系和缓存键消费者已同步；不改共享相等判据。
- 30530（7m59s）为35/38，新的owner相等断言已通过，3项在参数相等失败；3154份选定输入无漂移，4份原XML14385字节已解压验SHA。补齐缺失方法后70239的终态由队列7630c5cb确认（235.828s）：**LL12/16、4失败、0错误/跳过**；其中主构造字段3/3、局部函数修改1/1通过；partial快照旧BlockEnterNode source失败，两个容器用例在采用后正文未变lazy处失败。commonRole新增测试先在原/target声明末尾EOF空白归属差异处失败，尚未走到新角色断言。3161份选定输入事前冻结、终态无漂移，3份原XML10020字节已无损归档并解压核验 `20261112-retained-partial-source/red-terminal.json`。该次Gradle在LL失败后停止，tree XML仍属12177，不计本次tree执行。
- 12177来源图反例（47s）为3/4，实际遍历进入annotation视图借用的形参默认值；原XML2060字节见 `20261112-borrowed-default-source/red-terminal.json`。已在视图真实所有权边界排除借用默认表达式，独立显式常量仍遍历；无变化的诊断source不写入，annotation view只在来源变化时替换。未从该反例推断所有宏/foreign图已经闭环。
- 官方v1.1.0 `74452c8ee3387e4406f005a72ddd14926b52306f` 明确在SPECIFIC模式拒绝 `public common specific`，返回空属性并保留文件SPECIFIC角色。独立证据在 `20261112-common-role-authority/AUTHORITY.md`，含50个本地tag、六个SDK和MCP语料版本限制；没有SDK1.1.0执行证据，五次1.1.3探针只作补充。按Fixture Edit Gate修正旧双true期望并保留原源码、相位完成和facts不变量；EOF trivia采用全文不变与文法词元一致验证。
- 四个新LL回归独立检查partial两次resume后只藏在snapshot的旧block、局部return/call目标、file/class/member两种请求顺序和双向CFG拓扑；七份官方cjc1.1.3探针全部退出0、零错误，fixture与对应probe字节一致，见 `20261112-retained-partial-cfg-tests/cjc-results.json`。没有以新增source visitor检查自身作为回归证据。
- 当前生产已新增底层 `CfirSourceVisitor` 与DFA扩展协议，完整访问graph/node栈及缓存、主/备用flow、历史/蕴含/别名/赋值表、变量/receiver链、local scopes、已有implicit表达式与type载荷。底层公共接口避免providers反向依赖semantics；未物化receiver不被访问触发。LL保留snapshot通过相同源槽位事务访问，保留未改partial state、prefix和DFA事实；类型诊断访问全部组成类型。统一实际body/graph失效计划包含accessor和modified snapshot根图、传递容器及退休跨图边，保留参数默认图和未改成员身份。本批最新集成仍待测试终态，不能称全面通过。
- 17530在semantics编译因DfaType载荷分支失败（3m14s），90506在公开关系/key消费者编译失败（4m20s），均未执行新测试；编译终态分别保存。修正后70239才取得上面的行为red。当前57795使用3162份新冻结输入验证完整15项正文类、主构造字段、implicit-signature和source图，带continue保留各任务独立结果；终态尚待核验。
- 当前目标卡已由用户恢复active，本轮没有标记完成/暂停/阻塞。完整70项仍57历史整项、12部分、C3零，`447/7/70×100 = 91.22448979591837%`：**91.22%实现估算，全面验收未完成**。H6用户排除余额保留分母；C3/E9/P0/P10、真实宿主ENTRY/BODY fragment、宏及constructor后续生命周期、完整LL/providers/tree/CFIR/API/v10复验继续开放。13项文档门禁还涉及gitignore排除的独立IDE目录在此工作树缺失，不能靠占位README宣称实际IDE验收完成。

## 2026-11-12 来源图扩大复验与公开符号来源（进行中）

- 下方九项通过之后，已从树元模型生成统一 `acceptSourceChildren`，覆盖 subscript resolved get/set、annotation mapping/view、resolved import delegate、resolved original argument list、delegated type ref、CFG nodes/subGraphs 及 candidate CallInfo。诊断的独立 source 槽位采用共同 prepare/validate/commit，包含类型歧义位置和九类 resolution diagnostic；保持诊断、候选、声明及 symbol 身份。容器 CFG 按实际子图 identity 求传递失效闭包；局部正文 owner 名单已经收窄至实际外层正文边界，专用局部函数/容器请求顺序回归尚缺。
- source graph 初始 70862 为 **0/3**（10s，缺统一方法），该次原 XML 没有及时归档，不能声称保留原字节。61932 生成/编译终态退出0；43782 为 graph3/3、LL10/11，发现类型歧义载荷仍引用旧 target；80190 最终 **14/14、0失败/错误/跳过**（9m45s，graph3+正文来源11）。原 XML 已无损归档并解压核对长度/SHA256，见 `psi/build/cjmp-verification/20261112-ll-source-graph-targeted/green-terminal.json`；该定向运行没有事先冻结输入。
- 58365 首次扩大完整模块（3m25s）为 **LL165/245、80失败，providers84/84，tree21/21**，0错误/跳过。运行前冻结的1875份选定输入在运行后无漂移，88份原XML已无损保存于 `20261112-ll-source-graph-full/{pre-run-inputs,terminal}.json`。该结果不能被上面的14项通过替代。
- 已修共享目标产品入口：ContextCollector 先进入当前 target 再做 designation/partial/accepted PSI；测试 facade/session 按实际 Parsed 产品的唯一 origin 查询模块；共用 configurator 在首个 raw/target 前注入 CJMP_MODE。15385 定向复验 **75/86**（7m35s），ContextCollector、caller-first、mixed enum/pattern、宏发布和正文切片通过，仍有旧 generated matching10项及 commonRoleTakesPrecedence1项失败。
- generated matching 现使用显式 CJMP_MODE 指令，并在任何目标构建前配置 source/dependency session；9份 fixture 仅补原 intended mode，删除新增指令后源码及所有旧指令逐字一致，未改诊断或 golden。directive container 已在 configurator 注册；66820 是未定义 mode 的编译阻断，18083为 **24/38**（14失败），均保留为历史失败，不能记为当前行为通过。
- 57315 的观察句柄已不可用，匹配队列 `b4d49032` 已 DONE/退出1（347.248s）；当时磁盘XML仍是18083的38项旧结果，尚未恢复该次失败的完整任务输出。不得从队列退出码或旧XML推断57315的测试结果。本轮重新执行95378（3m13s）：**35/38、3失败、0错误/跳过**；generated matching12/12、参数owner12/12、正文来源11/11，主构造字段3项失败于公开owner符号相等。4份原XML15150字节已归档并实际解压验SHA，见 `20261112-ll-target-entry-public-symbol/red-terminal.json`；此运行没有事先冻结输入。先前段落误记参数owner15项，已按原XML更正为12项。
- 公开 target 的资格和模块查询已按唯一 origin 进入现有作用域，参数/owner 的 `CaSymbol.psi` 保持原对象。新3项失败证明仅在 psi getter 导航不足：CFIR-backed `backingPsiIfApplicable` 仍取 target，PSI 查询取 origin，按 Kotlin 的 PSI identity 相等契约会不相等。已读 Kotlin `KaFirPsiSymbol.kt:80–124` 和 `KaFirNamedClassSymbol`，在共享 backing PSI 与公开 PSI symbol provider 入口统一真实来源；不修改 equals/hashCode 判据。该增量仍等待修改后测试。
- 未完成：未改 callable 的 partial DFA snapshot 可达图、foreign default annotation 借用来源的所有权、局部函数及容器先/成员先 CFG 重建、真正宿主 ENTRY/BODY codefragment seed、宏来源后续生命周期/专用constructor replacement，以及原C3/E9/P0/P10与完整模块/全CFIR/API/v10比较、真实IDE commit和文档门禁。旧13项独立IDE双语README欠账仍未关闭。
- 本轮直接从当前70行复算仍为57历史整项、12部分、C3零，分值 `447/7`，**91.22448979591837%（91.22%实现估算）**；全面验收未完成，H6用户排除余额保留分母、不实施、不计完成。本批未关闭原条目的全部余额，不加整项分值；目标卡实际为blocked，本轮未改变状态，用户持续授权的完整范围代码工作继续。

## 2026-11-12 LL 来源换代：九项通过，隐藏源图仍在实施

- LL raw cache现持有原PSI、完整目标Parsed产品及CFIR图；模块定位、原/target反查和退休target门统一。原owner关联在有效产品阶段冻结，原PSI变化后不调用失效产品找owner。整文件更新比较真实header/owner/属性、完整parser角色时间线的正文外结果及最终文件角色，在实际write action/session锁内提交已接入源槽位及元数据；清理全文件mapper/诊断缓存，lazy读取当前target，保留允许保留的声明/symbol。
- typed-body partial与普通block共享非尾discarded、真实尾expected type、ideal定型和PCLA语句消费，取消因expected type退化为full的路径。原三项显式/隐式函数修改及六个新回归最终27658 **9/9、0失败/错误/跳过**（3m50s）；含真实42、TYPES后修改、同write两body、连续partial代次、following位置、trivia后源/诊断刷新。原XML在 `psi/build/cjmp-verification/20261112-ll-target-generation/green-terminal.json` 已无损归档、解压核验。25921 red0/9、96776编译阻断、45183反查0/9、42559为6/9见最新交接；red测试类存在执行期间编辑，green选定 **213份**输入仅终态采样，不构成完整输入漂移证明。
- 独立gate发现当前source迁移尚漏掉subscript resolved calls、annotation mapping/view及独立常量/source、resolved originalArgumentList、ConeAmbiguityError.typeUseSource、容器CFG内旧正文子图。接着从元模型和共享来源owner协议修复，不能以九项普通visitor检查通过宣布所有保留图同代。局部owner名单已修但未新增回归；codefragment target入口仍须复核。未新跑完整LL/providers/CFIR/API及P0/P10。
- 原70行仍57历史整项、12部分、C3零：`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.22448979591837%`，**91.22%实现估算，全面验收未完成**；H6排除后端余额保留分母。本批不增加整项计分，完整余额继续实施。

## 2026-11-12 保留IR身份所需的统一源槽位协议

- 已继续原70项/P0–P10完整范围，保留工作树已有修改。Kotlin mapper实际核查FileBuilder/cache、inBlockModification、LazyBodiesCalculator、StateKeeper及source模型：Kotlin和当前CFIR都没有“保留声明/symbol却原位更换source”的既有API，source/psi以及文件sourceFile/行映射此前固定。不能只更换LL builder输入，否则target反查、lazy的PSI匹配与旧映射仍不一致。
- 官方Authority只读核验v1.1.3 `14276740ffec1262b81b6b5236b1d840af270b37`：file role在parser实际调用序列中累积，离开body不恢复；compileCommon满足时非法local common也可影响following specific检查，initializer事件可先于外层variable角色检查。仅显式签名文本不变不能保证角色/诊断产品有效。源码位置、copy位置和真实outerDecl对象是不同维度，同路径/fileID不等于源码代次。此取证不是官方IDE增量能力证明。
- 新增source API反例4027（10s）为0/2：根replaceSource及文件sourceFile/行映射替换方法均不存在。15945先因测试导入错误在compileTestKotlin退出1（15s），未执行行为测试，已修正；原red XML无损归档于 `psi/build/cjmp-verification/20261112-source-replacement-red/terminal.json`。
- 元模型生成统一root source替换、sourceFile与sourceFileLinesMapping替换及7个aux source槽位。公共抽象getter仍为val，存储实现提供受控replace；qualifiedAccessExpression按根协议正确override。无源/共享单例拒绝非null，lazy哨兵维持原禁止访问契约；resolved argument list与resolved import源写入转发给实际delegate，未新增旁路源存储。手写IR、semantics的CFG/stub及resolve candidate引用完整接入同一协议。所有生成文件由generateTree产生。
- 初始生成与下游编译暴露遗漏的import、手写实现和opt-in，均已按协议修正；这些失败未计为行为通过。delegate getter的Source/aliasSource转发由显式setter配置生成，不能静默接受或拒绝另一个有效source。
- 独立有限复审发现Source-origin声明的新var可被清空，违反原构造不变量。已在生成配置按Declaration语义父链统一设置source属性setter，赋值前require非null或origin非Source；replaceSource和implementation var写入均走同一检查，拒绝后保留旧source。predicate不混淆function-call origin。新增测试覆盖两条null拒绝路径、原声明/symbol.cfir及类型关系保留。复审再次核查28个匹配生成声明，有限ACCEPT；不代表LL接入或完整parity验收。
- 25472（3m1s）定向8/8；47212（2m34s）最终 **完整cfir-tree18/18、0失败/错误/跳过**，并完成 `:analysis:low-level-api-cfir:compileTestKotlin`、`:compiler:frontend:compileTestKotlin`、`:cfir:analysis-tests:compileTestKotlin`。5份原XML无损归档并实际解压核对长度/SHA256；367份当前generated文件哈希清单压缩归档并逐份核验，见 `20261112-source-replacement-full/terminal.json`。哈希仅终态采样，不宣称运行前冻结。未运行新增源迁移后的完整LL或全CFIR诊断。
- 此次完成的是源槽位能力。整文件source同代准备/验证/提交、原PSI修改关联、目标产品/cache双向归属、全部mapper与诊断刷新、保留子图源迁移及真正新body的lazy读取仍须整体接入。不能把本18项或下游编译通过当作原LL2项已经消除；原8项及宏/constructor replacement/C3/E9/P0/P10等余额继续开放。
- 原70项计分不变：57历史整项、12部分、1零，`447/7/70×100 = 91.22448979591837%`，**91.22%实现估算**，全面验收未完成；不缩小原计划分母，不标记目标完成。

## 2026-11-12 完整PSI复验与正文采用内容契约

- 在原70项/P0–P10完整范围内继续，保留既有修改。本轮没有改LL生产缓存或添加缺facts时的补解析；先对已落地的当前PSI输入产品扩大验证，确认其基础契约。
- 52159完整 `:psi:test` 已退出0（22s）：**647/647、0失败/错误/跳过**。70份原XML已无损tar/gzip/Base64归档并实际解压逐份核对长度及SHA256，见 `psi/build/cjmp-verification/20261112-current-psi-input-full/terminal.json`。相关源码哈希仅终态采样，不宣称运行前冻结。此完整模块结果覆盖当前PSI输入产品，不能替代LL集成验收。
- `FunctionBodyModificationTest` 增加实际正文内容检查：返回类型相同不能证明采用了修改后的正文；显式 `{1}` 改为 `{42}` 后，必须观察实际CFIR整数literal为 `"42"`，同时保留原有符号身份、阶段、正文对象和调用方返回类型检查。空体对应没有整数literal。未改仓颉输入或已有诊断期望。
- 初次56643（3m20s）旧两项仍缺完整parser facts，新增显式分支检查也失败；检查实际CFIR API后确认整数literal的value保存原始String拼写，测试使用Number过滤有误。已改为CfirLiteralKind.INT及String真实payload，不添加兼容分支。48860最终退出1（29s）：**1/3、原两项OutOfBlock失败、0错误/跳过**；显式分支的实际新正文内容检查通过。1份原XML及终态测试源码哈希已归档并解压校验，见 `20261112-body-adoption-content/terminal.json`。
- 最新验证确认LL两项仍在 `File parser must publish syntax facts before raw construction` 失败。正式目标产品/缓存/mapper接入须同时保证块内的真实新正文采用与符号保留、块外的新代次，不能只用类型或对象变化推断重建成功。本轮未运行全量LL，不把定向3项扩大为当前全LL结论。
- 原70行再次复算为 `447/7/70×100 = 91.22448979591837%`，保持 **91.22%实现估算**；全面验收未完成，原8项、LL宏/constructor replacement/C3/E9/P0/P10及其余余额继续开放，不新增整项分数。

## 2026-11-12 当前PSI代次的目标编译输入

- 接续原70项/P0–P10，工作树及既有修改保持。上一批运行均已终态。本轮重新检查源码，发现MacroExpandPhase另有token来源/坐标修改，予以保留；下方早先55项frontend结果不能自动覆盖这些后续修改。
- 继续原LL8项中两条FunctionBodyModification失败。实际错误发生在新facade整文件raw构建：PSI正文替换后，TreeAspect正确撤销旧完整parser facts，但LL仍直接消费该混合源树，报 `File parser must publish syntax facts before raw construction`。不能通过保留旧facts或查询失败时补解析处理；完整目标PSI产品和LL缓存/mapper仍须正式贯通。
- 先完成该贯通必需的parser产品输入环节。新增两项正文空/非空替换反例：12386退出1（40s），**0/2**，在目标解析的freeze阶段报告 `A parser source context must describe its exact input slice`。旧ROOT_PARSER_SEED作为历史producer输入保留，已经不等于当前坐标视图；原XML在 `psi/build/cjmp-verification/20261112-current-psi-input-red/terminal.json`。
- `ParsedCangJiePsiFile`现冻结当前 `CjPsiSourceView` 的来源上下文和词法输入，旧seed只提供原入口选项。目标FILE入口显式使用当前输入；product在每次验证时还检查原始来源视图代次。SourceScope与target完整parser产品分别证明，不把目标facts发布回混合原树。
- `CjPsiGrammarCorrespondence`区分来源语法与已编译语法：来源仅按真实native载体的原producer区域、原词元对象及拼写核对历史来源，目标仍要求本代完整parser region；两树逐叶消费同一当前冻结输入，声明签名使用该输入的真实词元对象。原父节点匹配、完整头部结构、scope、参数投影及破损FOREIGN owner拒绝契约保持，没有按名称挑选owner或回贴旧属性。
- 首次27项复验84805为26/27（3m17s），唯一clone/imports/scope测试仍错误要求目标复用另一实际文件的历史ROOT词法输入；74224再次定位到helper中同一旧断言的另一检查点（30s）。helper现统一检查当前来源视图的输入与坐标，仍完整核对入口种类、语境、来源模块、诊断根、导入与scope代次、原始seed及双向对象身份，没有放宽失效检查。
- 最终2127退出0（29s）：完整CjPsiCompilationParsingTest **22/22**（含新增2项），CjPsiSourceViewTest **5/5**，共 **27/27、0失败/错误/跳过**。2份原XML与3份测试后源码哈希在 `20261112-current-psi-input-green/terminal.json`；已实际解压逐份校验长度及SHA256。哈希仅在测试后采样，不宣称运行前冻结。未运行整个psi模块或新的完整LL验收。
- 本轮Kotlin与官方独立取证agent均受token rate limit中断；主线程已实际读取Kotlin LLFirFileBuilder和modification服务及既有官方空体Unit/非空Quest依据，不将此记录计为独立parity复审通过。
- 下一步是LL的目标产品/文件cache/声明与表达式mapper/designation/lazy/诊断/source展示生命周期整体接入：保留实际目标树内部身份，公开定位回到原源对象；块内保留符号与块外重建必须有独立生命周期证据。此次parser环节通过不代表原LL2项已经消除，原8项及构造器/宏/C3/E9/P0/P10等余额继续开放。
- 原70行重新复算仍为57历史整项、12部分、1零，`447/7/70×100 = 91.22448979591837%`，**91.22%实现估算**；全面验收未完成，不新增整项分数，不创建替代小目标。

## 2026-11-12 接续“继续会话定位 22”：当前证据核对

- 已通过会话工具读取原会话的用户要求及有效工作记录，工作继续使用 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`；原70项及P0–P10完整范围、H6既有用户排除余额保持，保留所有已有改动。
- 当前进度以交接文档 `cjmp-framework-handoff-20261109.md` 顶部的“生产迁移落地”及其2026-11-11扩大回归为准。下方2026-11-10“13项red、尚无修改后验证”是历史状态，不能据此重新实施已落地的类型参数捕获迁移。
- 本轮实际复跑 `:analysis:low-level-api-cfir:test --tests '*CfirTypeParameterCaptureRebuildTest*' --console=plain`：Gradle退出0（1m27s），当前原始XML为 **13/13、0失败/错误/跳过**，时间戳 `2026-11-11T16:22:04.036Z`。执行句柄69461已终态。
- 逐份核对 `psi/build/cjmp-verification/20261110-type-parameter-capture-green/SHA256SUMS` 的19个归档/日志哈希，全部一致；直接解包原XML复算。PSI raw为254项、0失败/跳过；LightTree raw254项、1失败；LL229项、8失败；providers84项、0失败；resolve220项、4失败；Analysis API1518项、77失败。serialization为163项、0失败、**5跳过**，所以通过数为158，不能记为163项全部执行通过。analysis-tests归档为 **9115项、94失败、430跳过**，不能沿用先前9114/429的口头计数。上述为历史归档的核验，不是本轮全量复跑。
- 直接读取本文件最新70行台账复算：57历史整项、12部分、1零；分值 `447/7 = 63.85714285714286`，除以原70项后为 **91.22448979591837%（91.22%实现估算）**。本轮尚未关闭原条目的全部余额，不加分；全面验收未完成。
- 新增 `CfirConstructedTypeParameterLazyResolveTest` 和8份仓颉输入，覆盖class/struct主次构造器两种优先请求顺序、隐式class/struct，以及enum payload/无payload两种顺序；在TYPES、STATUS、BODY_RESOLVE逐次检查原owner、类型参数声明和引用对象身份、返回类型及payload的实际类型参数symbol。修改前69389退出1（2m1s），7/8通过；15570进一步确认隐式struct在TYPES产生 `cannot resolve constructor owner type`。原始red XML无损保存于 `20261112-constructed-lazy-red/terminal.json`。
- 根因是共享 `CfirDesignation.tryCollectDesignation` 把已携带名义owner ID的lookup tag转换成仅class的 `CfirClassSymbol`。隐式struct构造器的PSI本身就是struct，不能再从PSI父链找回owner，最终designation漏掉struct。已按Kotlin `FirDesignation.kt:148` 直接取 `containingClassLookupTag()?.classId`，移除该class收窄和无用导入；所有callable沿同一入口恢复名义解析路径。新增测试也直接检查构造器的完整file/owner/target路径，没有放宽类型或身份断言。
- 修复后62038退出0（3m12s）：新增阶段8/8、原捕获13/13、类型作用域4/4，共 **25/25、0失败/错误/跳过**。34份选定源码与夹具在运行期间取哈希后终态全部一致（该34份为局部检查范围，不宣称所有构建输入冻结）。3份原XML无损归档并解压逐份核对长度及SHA256，见 `20261112-constructed-lazy-green/terminal.json`。
- 完整LL20835退出1（3m16s）：**229/237、8失败、0错误/跳过**。相对2026-11-11归档，失败方法集合和各项失败message逐项相同，0新增/0消失/0消息改变。新增8项全部通过；34份选定输入仍无漂移。74份原XML已无损tar/gzip/Base64归档，实际解压逐份校验长度与SHA256，见 `20261112-constructed-lazy-full/terminal.json`。该运行已终态。
- 官方宏后继探针已实际完成：cjc1.1.3先编译 `capture_macros`（M原样返回输入，EmitCtor输出显式init），然后编译class次构造/struct主构造/输出零参构造/整名义声明替换四种调用。首轮调用因SDK DLL依赖搜索路径缺失报告runtime/RunCJTask加载失败及4项宏未声明；进程内补齐该SDK的bin、runtime、tools/bin、third_party/llvm/bin后，调用包退出0（0错误、4警告），程序实际运行退出0。完整诊断、命令、环境目录与首轮失败在 `.workbuddy/tmp/cjmp_probe113/review-20261112/constructed-macro/evidence.json`。这证明官方输入和宏行为，不证明本仓宏/LL端到端已通过。
- 同一官方输入现已接入本仓PSI与LightTree真实宏管线，使用production宏包编译、executor和fragment parser，并通过自定义artifact handler检查展开后的四个名义owner、实际构造器数量、参数声明/引用、返回类型及payload的原symbol身份。36946修改前0/2（2m22s）：两条路径都多留一个raw隐式init，导致 `Emitted<Int64>()` 报 `AMBIGUOUS_CONSTRUCTOR_CALL`。不能把该诊断写入正例期望；官方已编译运行成功。2份原XML在 `20261112-macro-constructed-red/terminal.json`。
- 官方v1.1.3的 `CheckDefaultParamFunc` 先对展开后的class/struct执行 `HasCtorForTypeDecl`，无实例构造器时才调用 `AddDefaultCtor`；static不满足该判据。新增共享 `finalizeImplicitConstructorDeclarations`，在actual与identity construction两条入口、metadata开放事务内完成最终构造器列表决策，已有显式实例构造器时移出raw早期隐式构造器，先于primary字段派生及provider注册。未改名义参数、宏词法owner或显式构造器。`MacroConstructionService.ALGORITHM_VERSION` 从3递增到4，避免旧构造结果继续命中缓存。
- 修复后48819退出0（3m39s）：PSI和LightTree真实宏回归 **2/2、0失败/错误/跳过**，四种场景的实际名义参数、constructed refs、结果/payload及显式构造数量断言全部通过；6份选定源码/夹具运行期间取哈希后终态一致，2份原XML已无损归档于 `20261112-macro-constructed-green/terminal.json`。这是本仓CFIR宏构造及frontend解析端到端，尚不能替代LL宏配置、惰性重建和所有原计划入口的验收。
- 新宏决策之后的完整providers/LL复验70485退出1（3m13s）：**providers84/84、LL229/237、8失败、0错误/跳过**。LL失败方法集合及各项failure message与前一完整归档逐项相同，0新增/0消失/0消息变化；39份选定源码/夹具哈希仍一致。82份原XML已tar/gzip/Base64无损归档并实际解压逐份核对长度与SHA256，见 `20261112-macro-constructed-full/terminal.json`。该运行已终态，结果对应construction版本4的最新生产状态。
- frontend定向复验17128先在compileTestKotlin退出1（23s），没有执行测试：上一批捕获协议迁移遗漏了测试中3个MacroRawOwnerSnapshot构造点的必填字段。已补齐2个test文件：顶层/参数mock明确无捕获或constructed帧，函数体fixture按真实function.typeParameters生成捕获层，保留空泛型层的作用域边界；未添加生产兼容overload或默认参数。43018复跑退出0（34s），**55/55、0失败/错误/跳过**：Execution32、Service2、ArchitectureGuard21。3份原XML与测试后输入哈希在 `20261112-macro-constructed-frontend/terminal.json`；此2份测试输入仅记录终态哈希，不宣称运行前冻结。
- Kotlin映射由主线程实际读取 `LLFirTypeLazyResolver`、`LLFirLazyResolver`、raw constructed-class helper和 `FirDesignation`；官方独立Authority核验了1.1.3源码与已编译正负例。独立Kotlin复审调用受token rate limit中断，本批尚未取得其复审结论，不标记完整parity验收。
- 下一实施仍包括LL宏生成构造器的惰性生命周期端到端、专用constructor replacement、原parser facts/stub/golden与跨session文件角色失败，以及C3/E9/P0/P10。实现估算仍91.22%，全面验收开放，继续原范围。收尾读取 `get_goal` 时工具实际返回 `blocked`，本轮未请求阻塞、暂停或完成；不能把持续目标卡报告成active。用户已继续授权代码工作，此状态与本轮实际进展分别记录。

## 2026-11-10 类型参数声明与捕获引用（实施中）

- 已复核原70项、P0–P10和工作树，保留全部既有改动。当前推进共享捕获栈、fresh header及构造器引用模型，不将旧类型参数声明复用到新header。
- 新增13项raw重建身份回归。官方cjc 1.1.3正例退出0（0错误、7警告）；static使用外层T、自有泛型构造器负例分别退出1，各有1项预期语义错误。证据在 `.workbuddy/tmp/cjmp_probe113/review-20261110/type-parameter-capture/`。
- 修改前运行 `43953` 已退出1（Gradle4m32s）：**2/13通过、11失败、0错误/跳过**。698份相关输入终态哈希一致；1份原XML82853字节已无损归档并实际解压逐份校验，见 `psi/build/cjmp-verification/20261110-type-parameter-capture-red/`。当前没有该轮运行中的Gradle，不再轮询此句柄；此记录尚无修改后验证。
- Kotlin及官方取证已区分自有声明、constructed-class引用、词法scope、推断/替换和CJO物理声明导出。静态init不带constructed refs，enum仅有命名构造项；非法自有泛型构造器须保留原始泛型节点供语义诊断。
- 原70行计分保持57历史整项、12部分、1零，累计63.85714285714286/70，**91.22%实现估算**。本批尚未关闭原条目的全部余额，全面验收未完成，H6既有用户排除余额保留分母，goal active。

## 2026-11-10 参数结构owner与宏词法owner分离

- 前一goal回合的发布事务/生成器修补已有实际验证，属于进展。本回合保持原70项及P0–P10完整目标active，不将未采纳header的结构身份等同宏词法身份。
- 官方克隆分别创建FuncBody/FuncParamList/FuncParam，结构所属随副本映射；被采用的body/default对保留声明使用旧目标。Kotlin toFirValueParameter显式接收fresh结构symbol，词法container独立。PSI/LT唯一参数入口现必传containingDeclarationSymbol和MacroParameterSignature，无兼容overload；普通/main/macro/finalizer/主次构造/accessor/lambda均传自身fresh结构symbol，两类parameter fragment入口显式使用实际signature.owner。LT提取helper也完整传递结构owner。
- 现有Visitor增加仓颉需要的accessor词法symbol选择hook；RawNonLocal从functionsToRebind按实际PSI＋getter/setter角色匹配，return重绑与词法选择共用匹配器。私有accessor及其参数继续绑定fresh声明；未匹配的新局部/extra accessor保留fresh身份。Calculator仍只采用原getter/setter对应的body/default，未将extra accessor加到原property。重要接口说明已用中文补齐。
- 初始 `39909`（1m26s）10项中9失败，覆盖结构归属/旧accessor帧。迁移后首次 `42857`在生产编译阶段报字段名被显式参数遮蔽，已使用this.containingDeclarationSymbol修正；该轮未执行测试，不计语义通过。`47823`完整运行（8m55s）PSI raw254/254、LT raw253/254、LL197/216：新身份断言已通过，但10项仍错误要求两个source wrapper对象相同，另有defaultArgumentInferredCallerFirst绑定偏差。
- Source API每次toCjPsiSourceElement都会创建wrapper，没有wrapper对象驻留契约；新测试改核底层实际PSI身份、精确start/end、kind、elementType和所属文件，其余结构/绑定/签名/return/原始夹具保持。extra accessor测试的手动getter/setter移除已在finally恢复原指针，已合法物化的body/索引保持一致。caller-first `66013`单项1/1通过；保留首轮完整失败，不据单项直接归为历史问题。
- 稳定完整LL `85787`（2m34s）为**208/216**、8失败、0错误/跳过；**12/12**新身份用例全部通过，caller-first偏差本次未复现。对前回合204项ledger为12 new passed、0 regressed、0 removed，原8项保持。677份相关输入终态哈希全部一致；72份原XML191969字节无损归档并解压逐份核验，见 `psi/build/cjmp-verification/20261109-parameter-owner-stable/`。生产raw结果仍以47823的PSI254/254、LT253/254为准；稳定轮仅调整LL新测试、未改生产/raw source。
- 独立Kotlin与官方语义gate对本归属增量ACCEPT，未扩大到captured框架和原全范围终审。首轮caller-first完整偏差仍保留证据，P10全量复验须关注其间歇性。
- 下一共享工作：取消RawNonLocal的三个convertTypeParameters旧声明复用，迁移到Kotlin withCapturedTypeParameters/addCapturedTypeParameters职责；fresh header持有fresh自有泛型声明，采用payload使用旧捕获symbol，新local<U>/lambda保留自己的结构及真实外层引用。构造器使用名义类参数引用，不能补造构造器泛型；extend持有自身R，不借用被扩展类T。禁止将旧声明节点当成outer reference，禁止导入inner/nested class语义。
- 剩余parser facts2、stub count2、golden4、跨session文件角色1、captured/专用constructor、C3/E9/P0/P10及原余额继续实施。原70行57历史整项/12部分/1零，**91.22%实现估算**；全面验收未完成，H6用户排除余额保留分母，goal保持active。

## 2026-11-09 body发布状态与错误主构造器语义父链

- 上一goal回合的实际文件归属修复已核验为进展。本批继续原70项/P0–P10完整范围，目标保持active，没有将有限源码gate或局部测试改定义为整体完成。
- 新反例 `60922`（1m29s）2项中1失败：普通解析失败虽恢复原lazy body，仍留下新annotation弱索引和macro usage；正常partial suspension正控通过。原始XML在 `20261109-body-publication-red/terminal.json`。
- 新 `CfirLazyBodyPublications` 按每次解析持有OPEN writer，结构/真实槽位校验在采用前完成；根StateKeeper完成旧前缀/default对象复用后才seal和选择最终产品。Usage按可达carrier身份合并保留的旧事实与fresh事实，未采用的新header/参数不发布。Metadata和usage全部prepare/validate后，在首次写入前登记恢复handles，COMMITTING先于写入；提交与原图/索引恢复共用所属session锁。普通失败恢复原图再逆序撤销本批索引；partial suspension保留成功状态。
- Calculator仍使用PersistentList designation数据；每操作transformer实例承载publication状态，resolver复用原keeper保护边界。test-only全图入口明确要求实际缓存/已注册文件，首次修改前捕获body/default/initializer/block/annotation arguments引用，并使用同一恢复协议。该test-only入口的独立运行覆盖仍待补充，不据代码存在宣称全部工具入口验收完成。
- 首轮增量 `37669`（7m8s）18项中17失败，严格槽位验证暴露旧注册器继承扁平VisitorVoid、漏收具体函数/变量的父类槽位；没有放宽验证，而改用DefaultVisitorVoid的语义继承分派。同时修复发布异常释放锁前与普通原图/索引恢复之间的可见窗口。`61080`（18m45s）随后providers83/83、LL196/204（原8失败），5个新增生命周期用例全部通过。该轮源码核验前已在观察终态后授权添加错误主构造器测试，只有该test文件存在post-run drift，见terminal-observation.json，不能称全661份终态无漂移。
- 错误主构造器反例 `33898`（1m39s）prepared套件5/6；模型 `constructor + diagnosticHolder` 多继承缺少visitor语义父链。按照本地/Kotlin resolvedErrorReference的显式customParentInVisitor模式，在CfirTree模型指定constructor；`25908`生成器退出0（1m9s），实际只新增DefaultVisitor的3行和DefaultVisitorVoid的4行委派，不手改生成文件。错误构造器经constructor进入function，其BODY/default槽位按同一注册协议处理。
- 最终 `47673`（17m45s）：**providers84/84**、**LL196/204**，均0错误/跳过；prepared publication6/6、LL生命周期5/5。664份相关输入终态哈希全部一致；79份原XML208596字节无损gzip/Base64归档并解压逐份验证。与归属修复后199项LL ledger比对为5 new passed、0 regressed、0 removed，原8项失败保持。证据在 `psi/build/cjmp-verification/20261109-body-publication-final/`。
- 生成器修补后的raw构造器行为切片 `55809`（1m52s）**9/9**、0失败/错误/跳过，包含PrimaryConstructorIdentityRawCfirTest和CjmpPrimaryParameterModifierRawCfirTest，内部覆盖PSI/LightTree；CjmpVariadicRawCfirTest不在该模块，不能将该未匹配模式计为执行。输入仍无漂移，原XML在raw-constructor-terminal.json。
- 独立KotlinParityGatekeeper对当前注册委派及发布锁/状态协议有限ACCEPT，未扩大为整个E7或全部前端对齐。后续已取证：私有copy参数的结构owner应为fresh声明symbol，被采用payload的词法/signature owner应为old目标；当前参数转换将两者合并，且accessor词法帧仍含fresh副本symbol。应在既有参数入口和Visitor选择hook完整修复普通/main/macro/finalizer/constructor/accessor/lambda及fragment调用，不针对单一getter做补丁。
- 剩余LL仍为parser facts2、stub count2、golden4；先前LightTree跨session文件角色1项未关闭。旧accessor、captured参数/constructor replacement、C3/E9完整矩阵、P0/P10、IDE实际提交及其余原计划余额继续实施。原70行计分仍57历史整项/12部分/1零，**91.22%实现估算**，全面验收未完成，H6既有用户排除余额仍保留分母。

## 2026-11-09 持续目标与实际文件归属

- 用户明确要求设置持续目标，已创建原70项及P0–P10完整范围的active goal；保留H6既有用户排除余额，不据局部测试宣布方案完成。
- 已定位上一轮LL的8项宏记录异常：IGNORE_SELF的designation祖先可以来自context session，target仍属于dangling session。Kotlin `FirDesignation.patchDesignationPathForCopy`明确保留target、仅改写解析祖先；`getContainingFile`则通过target session的provider/cache取实际文件。当前共享Calculator原先用target session发布到designation.file，混用了两个所有者。
- `CfirLazyBodiesCalculator`在重建前通过既有 `target.getContainingFile()` 取得真实文件并检查session身份，发布使用该文件。没有改写designation上下文、重建缓存记录或改变测试期望。官方File的originalMacroCallNodes、MacroCallResolve的curFile/imports，以及默认值宏调用位置/克隆引用图规则均已只读核验；独立KotlinParityGatekeeper对这一归属增量ACCEPT。
- `71301`定向运行退出0（4m），4套件13/13、0失败/错误/跳过，包含此前8个失败方法及清单/正控。`2616`完整LL退出1（1m48s），**191/199**、8失败、0错误/跳过；失败从16降至8。两次运行均核对653份相关输入终态哈希，无漂移；完整70份原XML188235字节已无损归档并解压逐份核验。证据在 `psi/build/cjmp-verification/20261109-actual-file-owner/`。
- 剩余LL8项为parser facts两项、stub count两项、golden差异四项；LightTree文件角色一项仍开放。完整事务预校验、StateKeeper.postProcess复用旧节点后的最终metadata/usage选择、rawResolve失败时的side-table恢复仍未实现，不能把文件归属修正当作adoption完整事务完成。旧accessor身份、captured参数/constructor replacement及C3/E9、P0/P10等原余额继续推进。
- 原70行计分未增加：57历史整项、12部分、1零，`63.85714285714286/70×100 = 91.22448979591837%`，实现估算仍**91.22%**；全面验收未完成。active目标保持，未暂停或标记完成。

## 2026-11-09 接续定位22：参数返回边界与完整 callable 容器

- 已核对指定工作树 `codex/cjmp-framework-implementation`、原计划和下方70行台账，保留所有已有改动。本轮接续未完成的 v57 指定声明重建；未将旧版本全量结果当作当前验收。
- 接续基线 `44008` 已退出1（16m48s）：FunctionBodyModificationTest 1/3，InBlockModificationTestGenerated 2/2（包含文件清单检查），共3/5。两项隐式返回类型修改在新会话整文件构建时仍缺少已撤销的 parser facts。651份输入终态哈希一致；原始XML保存在 `psi/build/cjmp-verification/20261109-designated-builder-resume/terminal.json`。
- 官方 cjc 1.1.3 对嵌套函数命名默认值中的 `return` 报 `sema_invalid_return`，范围4:32–38；默认值内 lambda 自身的 `return` 正控退出0。源码、原始JSON及正控结果在 `.workbuddy/tmp/cjmp_probe113/review-20261109/`。官方 Nothing 文档和 `TypeChecker.cpp` 的 MakeDefaultParamFunction 确认：参数保留所属 callable 环境，但默认值不属于本函数或外层函数正文。没有照搬 Kotlin 允许默认值绑定 callable target 的语义。
- 共享 Context 用显式非函数栈帧屏蔽外层 return target，退出严格配对；PSI/LT 参数转换共用此边界，嵌套函数及 lambda 正文仍绑定自身。默认值按 LAZY_BODIES 延迟，PSI 使用 hasDefaultValue 的 stub 标志。LightTree 恢复完整 callable/property 容器帧；两条 raw 路径的接口 header 和宏名义容器查询使用真实最近名义 owner。
- 新回归修改前 `96728` 为7/10、3失败；修改后 `61354` 为10/10、0失败/错误/跳过（4m1s），651份终态哈希一致。首次 `20325` 在执行测试前因JVM native memory不足崩溃，不计语义失败。证据分别在 `20261109-default-parameters-red` 和 `20261109-default-parameters-green`。本轮生产增量经独立 KotlinParityGatekeeper 有限静态 ACCEPT；没有扩大为整个指定重建或70项完成。
- 最终生产状态完整复验 `56895` 已退出1（11m53s）：PSI raw **254/254**，LightTree raw **237/254**，LL **183/199**，均0错误/跳过。651份终态输入哈希一致；177份原XML合计504597字节已无损gzip/Base64归档，解压后逐文件长度和SHA-256全部核对，见 `psi/build/cjmp-verification/20261109-raw-ll-full/terminal.json`。
- LightTree模块的16项宏快照/恢复失败来自参数区域排除当前 callable、局部默认值绑定外层 target 的旧断言。按 Fixture Edit Gate、官方默认值作用域及 Kotlin 完整 callable 框架修正九组期望，保留原始仓颉输入、完整路径顺序、对象身份、signature、carrier、metadata及正文target检查。复跑 `93445`（3m6s）为 **253/254**，其中两个 owner 套件 **32/32**；唯一失败为 `testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`。43份原XML60642字节已归档并逐份解压核对，651份终态哈希一致，见 `20261109-macro-owner-contract/terminal.json`。
- LL16项失败已按实际异常区分：8项在copied/dangling使用场景缺少当前raw文件的宏使用记录；2项正文修改缺少parser facts；2项stub数量不一致；4项golden差异尚未逐项按官方语义审查。不能将全部失败归因于本轮，也不能直接修改golden。惰性adoption目前仍先修改真实图再校验metadata/usage发布，这一复审REJECT有运行时失败佐证；必须修完整生命周期和提交协议，不添加缺记录时跳过或空记录兜底。
- 后续共享工作：copied/dangling raw文件及宏使用记录的正式注册、adoption完整预验证后提交、accessor宏owner的真实旧身份、captured type-parameter上下文和专用constructor replacement、目标PSI产品与LL cache/mapper及修改后来源生命周期。原C3/E9完整矩阵、P0/P10、真实IDE Document commit、区域/package持久化、文档门禁和终审继续开放。
- 原70项逐项复算仍为57历史整项、12部分、1零，`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.22448979591837%`，实现估算 **91.22%**、余额 **8.78%**。本批未关闭原条目的全部余额，不加分。全面验收未完成，不能从上述切片推导全面验收百分比。机器台账见 `20261109-raw-ll-full/progress-scope.json`；H6用户排除的后端余额仍保留分母、不实施、不计完成。

## 2026-11-08 primary完整提示与共享错误载体（版本56验证中）

- 当前生产 **MacroFragmentParser56/sourceStub259/codec7**。v55修改前反例 `9505` 已退出1（1m51s）：PSI **8/12**、4失败，分别是新严格完整发布/真实rollback两项和既有两项primary冲突期望；LightTree真实SourceFile从首次解析绑定后的CRLF单方法 **1/1**。caller修改hint列表的守卫已通过，源码核验common Collector.restoreReport在入队已完成不可变复制，未为此重复修改common。648份冻结输入终态哈希全部一致，3份原XML共20467字节已gzip/Base64归档并逐份核验原字节SHA，见 `psi/build/cjmp-verification/20261108-primary-hints-v55-red/manifest.json`。文档门禁仍13违规。
- 生产修改复用既有Syntax错误，保持SDK ERROR_ELEMENT、真实marker子节点、左绑定、参数倒序doneBefore和producer入队order。CjParsingErrorElementType与CjOrderedParsingErrorElement统一冻结并提供完整hints；Syntax、Token、独立SourceRange与FileRole分别保留原source/origin/category/rangeKind。CjRelativeErrorHint共用实际锚点转换并入载体立即复制为不可变列表。primary冲突在实际producer用已存startOffset、真实较早modifier与memberKeywordOffset生成两个提示；不从visitor补提示或延迟currentOffset推位置。
- 官方依据为v1.1.3 `14276740ffec1262b81b6b5236b1d840af270b37` ParserDiag.cpp:557–603及已保存JSON。新三项覆盖class/struct、let/var、中文trivia/CRLF、真实parser rollback与caller列表修改；期待数量、原范围、消息、类别、raw hints、完整nativeHints与来源独立严格比较。carrier设计仅有有限前置ACCEPT，后置审查与 `4564`（648份输入）运行尚未取得终态，不称实现验收完成。原70行91.22%实现估算保留，目标raw/LL/pure-stub及其余全范围继续。

## 2026-11-08 原生片段交接终态与目标raw/LL接线（版本55，全面验收开放）

- 稳定生产55/258/7的完整模块复验 **`30786` 已退出1（Gradle20m1s）**：PSI **642/642**、前端 **216/216**、providers **78/78**、raw PSI **251/251**；LightTree **252/254、2失败**，LL **188/199、11失败**；serialization 163项0失败/错误、5跳过，Analysis返回modifier单类 **3/3**。common 85项为相同输入的Gradle UP-TO-DATE缓存，10份XML为旧时间；common:diagnostics没有XML，不称实际执行。647份相关生产/测试/构建/两份进度文档输入终态哈希全部匹配；298份XML共 **608633原字节**（288本代新XML、10缓存XML），以无损gzip和Base64分块保存在 `psi/build/cjmp-verification/20261108-native-handoff-v55-full/original-xml-bytes.gzip-base64.json`，解压后整体和每个文件的长度/SHA-256全部核验。manifest逐模块标明范围；不是整个仓库冻结或原70项全面验收。
- 本次完整LightTree复现共享SyntaxOnly PSI的SPECIFIC/UNSAFE误用，并新增首次parseBuffered未绑定path导致消息location为空的测试输入缺口。位置1:1期望保留；真实SourceFile须在首次词法快照形成时提供，不能在后来的重解析中补授匿名快照路径。完整LL的body修改三项和InBlock一项已显示整文件重建仍要求被POM撤销的file facts；designation复活必须修共享builder。其余二进制/存根协调和golden/映射失败尚未全面归因，不能把期望直接改成actual。文档validateDocumentation仍13违规，与初轮同一独立intellij-ide/deveco缺口。
- 主线程及Kotlin映射复核确定两处实现REJECT仍开放：RawCfirNonLocalDeclarationBuilder整文件rebuild后find目标；freezePsiInput依赖历史ROOT/full region而非当前source view。真实designated builder、旧target function绑定、父symbol/typeparameters/self和origin查询到target内部keys的接线已完成只读对应，pure-stub跨context协议仍缺完整证据；不得通过先加载AST、旧属性重放、名字/偏移选择或放宽guard补齐。primary诊断的修订carrier计划取得有限前置ACCEPT：保持Syntax/SDK marker形状与首报order，将真实前modifier及let/var两个提示从producer冻结到PSI/LT同一接口；测试先红与实现后验收尚待执行。
- 版本55稳定复验 **`98881` 已退出0（Gradle 1m32s）**：29类 **384/384**、0失败/错误/跳过，158份冻结输入终态哈希全部匹配。29份原XML共 **74012字节** 已归档并逐份核验解码长度与SHA-256，证据在 `psi/build/cjmp-verification/20261108-native-effective-table-v55-stable/manifest.json`。仅修正测试候选的真实解析时机，生产仍为 **55/258/7**；旧文件result/input/facts/region/view在候选解析时均保持原对象，实际提交的新结果满足 `result.input === candidateEntry`。两处原field/effective、真实POM replay、新body-only撤销和静默零孩子文法守卫已全部执行通过；不得据此称真实Document commit、raw/LL或原70项全面验收完成。以下初轮及中间失败保留。
- 当前生产为 **MacroFragmentParser55/sourceStub258/codec7**。接续核查确认原执行句柄`16273`已缺失，当前没有该轮CJMP wrapper进程；匹配的全局队列`06454074`记录DONE/退出1，实际区间2026-11-08T03:56:13.953Z至04:02:05.022Z（351.069秒）。本代29类新XML为 **384项、382通过、2失败、0错误/跳过**；158份冻结输入的终态SHA-256全部匹配，29份原XML共 **77068字节** 已以Base64分块归档并逐份核验解码长度与SHA-256。记录在 `psi/build/cjmp-verification/20261108-native-effective-table-v55/manifest.json` 和 `original-xml-bytes.json`，不因观察句柄丢失重启同一构建。
- 版本52 `75313` 已退出1（6m14s）：**208/214**、6失败，157份哈希一致，14份原XML49656字节。版本53稳定 `31041` 已退出1（5m54s）：**381/383**、2失败，158份哈希一致，29份原XML77653字节；其前次`92466`为缺扩展属性导入的编译失败，修后采样不能声称失败前后全哈希一致。版本54生产编译`37039`退出0（5m2s），86份生产哈希一致；定向`97387`（1m15s）及稳定`44584`（53s）均 **382/384**、2失败，158份哈希一致，原XML分别77067与77073字节。对应各代manifest保留失败，未以版本50raw结果替代。
- 当前PSI坐标由真实AST/文件代次的CjPsiSourceView统一提供，历史ROOT输入保持producer身份；UNKNOWN叶保存原LEX报告和order。原生type/expression/block的冻结完整结果按每次真实parser建立的独占CharTable登记，由TreeAspect/POM完成事件按已安装native根字段表发布；结果不持有表或候选AST，同一真实change set重投幂等，新body-only事务撤销完整basis。这是 **AST adoption**，不是Document commit。来源/交接生产机制取得 **有限静态ACCEPT**，不扩大为运行通过、raw/LL接线或原70项验收。
- 本代两项失败是`CjPsiSourceViewTest`的候选表采样协议：测试第123/174行比较解析前构造表与提交后的producer表；第125/175行的effective查表断言尚未执行。SDK253.29346.379的候选native根仍是lazy，实际replaceAllChildrenToChildrenOf先展开候选再转移字段表，parser在该展开时建立本次独占表。清除旧CHAR_TABLE_KEY并没有修复这个采样失败。测试将先完成真实候选解析、证明结果已冻结再采样；原文件未提交、严格表身份、POM重投、新body-only撤销、静默seed和零孩子文法守卫继续保留。
- static initializer共享入口已恢复自身报告先于父成员mismatch，两个producer及成员记录均保留；官方最终同范围抑制只发布首条，v54/v55该回归已实际通过。七首例官方审计为 **有限ACCEPT**，但不支持原生JSON全字段接受：primary访问冲突每条还有两个补充hint，当前producer/expected均未实现；旧默认RANGE断言只核验几何，缺类型恢复组只精确验收修饰符族，MIXED的条件CPP输出与SDK同文件guard三条输出分开。证据在 `.workbuddy/tmp/cjmp_probe113/review-20261108/published-final-expectations/seven-first-report-audit.json`，这些缺口保留开放。
- 目标raw/LL接线仍未实现：当前PsiRawCfirBuilder直接转换共享SyntaxOnly PSI；`testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`属于 **LightTree2CFIR模块中的两前端集成测试**，版本50的完整PSI2CFIR **251/251**不覆盖它。已有parseCompilationFile/Fragment真实产品和双向结构对应尚未进入raw/source、LL file/element mapper与designation/lazy。RawCfirNonLocalDeclarationBuilder仍整文件重建后找目标；合法body diff后freezePsiInput仍读取历史ROOT来源并要求已撤销的完整region，亦为目标产品生命周期缺口。下一共享owner实现保留真实目标树、来源及旧函数符号绑定，禁止属性回贴、名称/偏移挑选owner和整文件重建取目标的简化路径。
- 原70项从当前逐行状态再次复算：**70个唯一ID、57历史整项、12部分、C3零计分**，`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.22448979591837%`，实现估算 **91.22%**、剩余 **8.78%**；机器记录为本代 `progress-scope.json`。当前修复尚未关闭完整余项，不新增分值。C3/E9完整矩阵、P0/P10、真实IDE Document commit、完整区域/package持久化、文档门禁及最终复审继续开放；H6用户排除余额保留分母、不实施、不计完成，自动任务继续。

## 2026-11-08 当前PSI来源与原生片段提交（版本52历史记录，终态见上文）

- 当前生产为 **MacroFragmentParser52/sourceStub255/codec7**。版本51`44523`退出1（9m46s），生产编译完成，测试因词法测试的JUnit基类`assertNotNull`返回Unit而未编译；155份终态输入哈希一致、无新XML。明确Kotlin断言别名后的`12710`实际执行 **325项，312通过、13失败**（1m34s）；155份终态输入哈希一致，24份原XML共85795字节已保存。编译终态、有限静态buffered-entry/test contract ACCEPT及其legacy RANGE验收边界分别保存在 `psi/build/cjmp-verification/20261108-published-input-protocol-v51-psi/`，运行终态在 `psi/build/cjmp-verification/20261108-published-input-protocol-v51-psi-stable/manifest.json`。
- 四项真实diff失败已定位共享根因：普通block提交后诊断仍读取历史ROOT输入，原生macro结果只在contents而文件生命周期只查package；type/expr/block在DummyHolder中还未生成完整根结果。Kotlin `AnalyzerWithCompilerReport`使用当前实际PsiErrorElement/KtRealPsiSourceElement，SDK253的整文件替换只转移children和CharTable，不转移外壳user data。独立当前PSI来源/实际carrier/词法报告计划已取得有限ACCEPT，不把普通block diff称为完整parser根或COMPLETE区域。
- 已实现CjPsiSourceView接口，按真实AST对象、文件代次及全文提供当前坐标和下一次parser输入；完整根结果安装时初始化，真实diff/reload撤销。历史ROOT输入保持producer来源，不回贴声明属性或词元身份。SOURCE绑定与诊断共享当前view；LEX在真实UNKNOWN叶发布冻结原词元、来源、报告和order，visitor验证载体后绑定当前实际叶位置，common collector不变。type/expr/block入口生成完整根结果，builder在SDK merge前将结果放到实际内容chameleon，文件生命周期按真实package/macro contents/原生chameleon消费新结果；相同旧结果不凭全文相等恢复完整事实。
- 新回归覆盖候选diff未提交、旧view失效、移动真实UNKNOWN保持producer order、历史ROOT输入仍旧且区域不假COMPLETE，以及type/expression/block提交到空内容。`75313`冻结 **157份输入**，执行14个source/diff/copy/seed/SDK及Accessor家族，已终态退出1：**208/214**、6失败，157份终态哈希一致、14份原XML49656字节已归档，见 `psi/build/cjmp-verification/20261108-current-psi-source-view-v52/manifest.json`。后续源码有限接受和七首例官方审查的明确范围见上文，不按actual筛expected。
- 版本50完整raw PSI的 **251/251**、117份输入哈希及64份原XML仍是该代证据，不代替版本52复验。原70项分母与逐项状态不变，累计63.85714285714286/70，**91.22%实现估算**、剩余8.78%；本代全面验收仍开放。目标raw/LL真实产品接线、C3/E9矩阵、P0/P10、真实IDE commit、完整区域/package持久化、文档门禁与最终审查继续实施；H6用户排除余额保留分母且不计完成。

## 2026-11-08 根诊断输出与名称恢复（版本50 raw终态、版本51 PSI复验中）

- 当前生产为 **MacroFragmentParser51/sourceStub254/codec7**。实际输入seed只冻结本次sourceContext/lexicalInput，保留原父diagnosticScope；本次根时钟由真实文件独立发布，PSI/LT/宏结果分别持有输出。独立根输入仍无父区域，lazy子根继续复用父producer预留区域，未修改生产相等性。版本49生产编译`66461`退出0（9m28s），PSI/providers/frontend及依赖编译完成，**83份生产输入终态哈希一致**，见 `psi/build/cjmp-verification/20261108-root-diagnostic-output-v49-compile/manifest.json`。独立复审为 **v49与v50相同scope行为有限静态ACCEPT**，范围仅限既定9文件；不是函数恢复、raw/LL或原70项验收。
- v48全量已实际复现残缺函数吞掉后续`ok`。官方`v1.1.3`（`14276740ffec1262b81b6b5236b1d840af270b37`）的`ExpectIdentifierWithPos`失败不消费lookahead；`ParseFuncParameters`缺列表也不消费，再由类型/正文/外层声明文法继续。共享`parseFunction`已删除名称失败后的额外advance，没有增加声明名称或fixture分支；保留`.cj.d`恢复期望，并增加正常源码的class/struct后继成员与正文回归，运行验收待完成。
- raw16项已逐项定位为8份历史lazy golden：`71f0d764c`在2026-10-28修复有初始化式变量的lazy存在性，golden却仍省略占位。本轮逐文件核对源语法和Kotlin `toInitializerExpression`/LAZY_BODIES契约，补齐17个实际变量的`CfirLazyExpression`期望，未改8份`.cj`源码或生产initializer。无初值的GenericInterface字段仍无占位。`publicVisibilityDisplay`的既有AST测试分支不能证明纯stub行为。版本50完整raw PSI运行`87823`已退出0（8m24s），**251/251**、0错误/跳过；**117份相关输入终态哈希全部一致**，64份原XML共65938字节已归档并逐份解码核验。原始与修改后的golden SHA及tag内精确官方出处见 `psi/build/cjmp-verification/20261108-lazy-initializer-goldens-v50-raw/golden-audit.json`，完整运行见同目录manifest；该结果不代替版本51全量。
- 版本51的`parseAnnotationOnlyBuffered`与`parseBuffered`共用正式`parseBufferedWith`/`parseWith`冻结及发布事务，旧测试的手工parser/collector路径已移除；最终published期望与category仍严格断言，不从actual筛选expected。`44523`冻结 **155份输入**，复验原16个PSI失败家族、正常源码恢复及诊断/seed/SDK守卫，共24个测试类；当前尚无终态。独立复审仅检查本批buffered-entry/test contract，源码和测试在执行期间不再修改，见 `psi/build/cjmp-verification/20261108-published-input-protocol-v51-psi/frozen-inputs.json`。
- 已根据官方证据更新UNKNOWN的 **LEX/POINT**、主构造器缺体文案及完整原生范围，并让相关PSI/LT比较共享真实词法来源。新增官方15份探针源码哈希全部匹配，其中9次正常终态（1成功、8源码诊断）、2次`.cj.d`驱动options错误、4次先发布词法JSON后SDK ICE分别保存；不能把options或ICE算为成功编译。证据见 `.workbuddy/tmp/cjmp_probe113/review-20261108/full-semantic-audit/semantic-audit.json`。PSI测试协议仍在复核，最终published期望不能改成producer reports来绕开官方抑制，annotation入口也不能在测试中复制parser/collector产线。
- 原70行重新逐项计算，唯一ID **70**，累计 **63.85714285714286/70**，实现估算仍为 **91.22%**，剩余 **8.78%**；H6的6/7保留原分母，用户排除余额不实施、不计完成。本代全面验收未完成，目标raw/LL/source/mapper/designation/lazy、C3/E9、P0/P10、真实IDE commit、完整区域/package持久化、文档门禁与最终复审继续开放。

## 2026-11-08 延迟诊断队列（版本48定向与全量终态，继续修复）

- 当前生产为 **MacroFragmentParser48/sourceStub251/codec7**。`ParameterModifier.report`在实际入队时冻结type/order，覆盖重复、const声明、const成员、非法member、member冲突与no-modifier六类入口；禁报不创建载体也不取号。`finish`倒序`doneBefore`只物化已有报告，保持原AST嵌套。独立 **版本48有限静态ACCEPT** 已关闭const producer顺序缺口，不包含目标raw/LL或完整70项。
- 前置实际反例运行`73285`终态退出1（1m56s）：**29/30**，仅const参数首报失败；原宏反例 **3/3**、SDK生命周期 **6/6**、独立目标编译 **20/20**通过。120份终态哈希匹配，3份原XML精确字节已归档在 `psi/build/cjmp-verification/20261108-const-queue-v47-red/`。官方新增const实测与v47终态见下文。
- 前端三处mock已绑定真实PSI的source、sourceFile、行映射及实际已发布parser facts/context；合成CFIR owner仍明确作为fixture组装，不假称由raw构建生成。`55301`定向终态为PSI **156/156**、raw **7/7**、provider **9/9**、CJD **23/23**，前端 **34/35**。前端真实fixture在首次解析前配置FileType与入口角色后，`28887`复验 **35/35**、退出0；中间`14255`仍为34/35，未记为通过。证据分别保存在 `psi/build/cjmp-verification/20261108-producer-queue-order-v48/` 与前端入口fixture归档。
- `59154`完整受影响模块复验已退出1（1m29s）：common **85/85**、PSI **496/636（140失败）**、前端 **216/216**、providers **78/78**、raw **235/251（16失败）**；serialization **163项、0失败、5跳过**。`validateDocumentation`仍有既有 **13项独立IDE文档缺口**。121份冻结输入终态哈希全部一致，183份原XML共975977字节已按Base64分块归档并逐份校验解码长度与SHA-256，见 `psi/build/cjmp-verification/20261108-producer-queue-order-v48-full/manifest.json`。这不是本代全面验收通过。
- 当前优先审查共享诊断scope的输入/输出所有权：独立根入口没有父诊断区域，结果发布时不应把本次新根时钟覆盖进输入seed；lazy子根仍须保留父producer预留区域。其余PSI失败按实际匿名来源、规范范围、typed错误与真实ERROR_ELEMENT对应以及官方恢复语义分组；raw16项均涉及lazy property initializer，正在对照Kotlin owner与历史golden，禁止移除真实初始化式或批量更新期望。
- 原70项逐项计分仍为57整项、12部分、1零，累计63.85714285714286分，**91.22%实现估算**。完整受影响模块复验、文档门禁、目标raw/LL、C3/E9矩阵、P0/P10、真实IDE commit、完整区域/package持久化及最终全面验收继续开放；自动任务保留。

## 2026-11-08 producer诊断顺序（版本47定向终态与延迟队列反例）

- 当前生产源码 **MacroFragmentParser47/sourceStub250/codec7**。顺序由共享Semantic builder的真实报告点分配，错误载体保留专有producer身份并通过SDK正式composite工厂到达AST；实际PSI仍为ERROR_ELEMENT。`ParsingDiagnostic`值与报告envelope分离，其来源/范围相等性不改。普通错误保持SDK左绑定；原有显式Token/SourceRange载体保持逻辑lookahead锚点。独立`doneBefore(message)`报告先插在boundary之前再关闭普通节点，drop/rollback/collapse依照实际SDK production存活，不缓存错误marker或在visitor补序号。
- 正文与lambda在消费入口前预留独立diagnostic scope，完整解析与惰性展开共享逻辑路径；计数与scope分配参与既有checkpoint回滚，不借角色事件计数器。文件角色检查保存语义code与实际报告顺序，根末尾只物化节点。宏语法失败、源码映射及最终发布保留完整规范化reports；官方`prevDiags`同来源/起点/消息过滤先于category完整范围去重。动态诊断范围没有进入现有stub序列化schema，codec保持7，源码stub代次已更新。
- 修正v45四项测试比较协议后，`23563`终态退出1（1m27s）：旧三类 **34/34**通过，新官方首报逆序回归 **0/3**。三个入口均实际错误发布后报宏输入诊断，失败首断言均为消息赢家；107份冻结输入终态哈希匹配、4份XML精确字节已归档至 `psi/build/cjmp-verification/20261108-diagnostic-report-order-v45-red/manifest.json`。新测试把MainHint误作OtherHints的另一个未到达断言已纠正，官方本例OtherHints为空，主范围期望保持不变。
- 版本46首次`46784`终态退出1（2m13s）：common同源码 **9/9**，PSI生产因新文件缺公共`org.cangnova.cangjie.CjmpFileRoleError`导入失败，其余测试均未执行；119份终态输入哈希匹配，见 `psi/build/cjmp-verification/20261108-producer-order-v46/compile-terminal.json`。导入已修正；版本47将LEX全文冻结报告按实际parser输入切片重基为INPUT视图，保留原producer order，避免生成token被误当作继承source。新增官方`unknown-unicode.cj`支持的真实CLI宏LEX调用范围回归，覆盖两前端、全部construction mode、短/限定宏名及LF/CRLF。
- 版本47`28564`终态退出1（11m4s）：PSI **142/152**、raw **7/7**、provider **9/9**、CJD sidecar **23/23**，common同源码有效 **9/9**。最初宏首报反例三个真实入口 **3/3**、collector模型 **9/9**均通过；PSI的10项失败为两项事务fixture先在裸SDK错误期望point=2（实际SDK为trivia起点1），八项独立片段helper将旧输入根diagnosticScope误期望为独立目标根身份。正在修测试协议并单独证明目标新根，不改变生产相等性。FrontendMacroConstructionExecutionTest三处旧mock缺少必需sourceContext，前端测试未执行，不能称新CLI LEX回归通过。
- 120份输入终态哈希全部匹配；18份新XML以精确字节Base64完整归档，见 `psi/build/cjmp-verification/20261108-producer-order-v47/manifest.json` 和 `original-xml-bytes.json`。失败摘要可截断长seed文字，原XML字节未截断；按UTC筛选实际本代XML，历史前端结果未计入。
- 独立复审 **版本47有限REJECT** 发现参数消息延迟队列：`func f(const value: Int64): Unit {}`先入队const声明错误，后入队no-modifier，但倒序物化时才分配order，仍选错首报。官方cjc1.1.3已新增一次有效实测：仅发布`parse_unexpected_declaration_in_scope`，`unexpected const variable declaration in paramlist`，[1:8,1:13)，源hash`17505324452496D28F88883BC688C721C1F5DDB7A2EBD63AEC369E750EBD9925`。累计有效CHIR语义实测 **18次**；另一次输出目录未建的options失败单独保存，不作为语义证据。新JSON见 `.workbuddy/tmp/cjmp_probe113/review-20261108/diagnostic-report-order/const-parameter-cjc-results.json`。须在整个ParameterModifier消息入队owner分配顺序，倒序建树复用原身份；不是改消息或删后报节点。
- 原70项计分不变，按下文当前70行逐项复算：57整项、12部分、1零，累计63.85714285714286分，**91.22%实现估算**；机器记录见 `psi/build/cjmp-verification/20261108-producer-order-v47/progress-scope.json`。当前复审仍核对LEX输入视图、报告重放唯一性及全部惰性入口；目标raw/LL产品、C3/E9、P0/P10、真实IDE commit、完整区域/package持久化和最终全面验收继续开放，自动任务保留。

## 2026-11-08 规范诊断与源码接口（版本45定向终态与首报逆序反例）

- 当前源码 **MacroFragmentParser45/sourceStub248/codec7**。普通函数/构造器参数投影、全部列表与真实参数owner共用既有规则；primary在属性检查前检查变长参数，secondary使用有效FOREIGN，finalizer/main不走变长检查。构造器/finalizer的缺体规则使用各自名称与原生POINT，不套普通函数HAS_BROKEN豁免。两树签名根据实际语法子节点排除诊断导致的trivia父归属变化，完整词法输入仍逐叶验证，不按偏移或名字授予owner对应。
- 版本44 `46712`终态退出1（10m46s）：PSI **87/88**、common **9/9**，SDK **4/4**及参数解析 **7/7**均通过；合法SPECIFIC operator对应仍失败，其XML证明只有尾部空白父归属不同，正文context与语法头一致。raw新7项在测试编译阶段因两处使用不存在的`.fir`未执行，已经改用实际`.cfir`。95份终态输入哈希全部匹配，8份原XML按精确字节Base64归档并解码核对，见 `psi/build/cjmp-verification/20261108-complete-parameter-projection-v44/manifest.json`。
- 规范诊断的共享owner位于`common/messages`：明确LEX/PARSE、RANGE/POINT/TOKEN，按实际source namespace、完整原生主范围及固定ERROR保存首次，再按原生位置排序和LEX阶段门完成。PSI、所有LightTree文件/宏根统一完成；消息adapter读取已经绑定的主/提示范围。原始DTO的mainRange缺失仅表示未进入完成阶段，发布接口必须核对非空。raw文件一次发布其实际不可变parser source context；宏诊断映射后从同一来源重新完成，不借物理路径或另一份文本补授坐标。
- 官方cjc1.1.3本轮累计 **17次CHIR实测**，合法FOREIGN尾部1次退出0，其余16次为负例退出1。前16次区分EOF名称零宽且显示`<EOF>`、UNKNOWN_TOKEN_START的LEX POINT一列、未终止注释的LEX TOKEN literal UTF-8长度、LEX阻断PARSE、独立构造器/finalizer缺体与列表范围；源哈希、完整参数和JSON在 `.workbuddy/tmp/cjmp_probe113/review-20261108/complete-parameter-projection/`。第17次`class C{@M[]z}`只发布`parse_expected_decl`（`expected declaration, found 'z'`，[1:13,1:14)），证据为 `.workbuddy/tmp/cjmp_probe113/review-20261108/diagnostic-report-order/cjc-results.json`；不得把同范围未发布报告称为官方实际输出。
- 版本45首次 `69612`终态退出1（9m32s），PSI生产编译通过、common **9/9**有新XML；raw误访问internal区域阻断后续测试，记录在 `psi/build/cjmp-verification/20261108-native-diagnostic-publication-v45/compile-before-source-api.json`。公共只读`parsingSourceContextOrNull()`修正后，`10998`终态退出1（7m24s）：PSI **106/110**、raw新增 **7/7**，common同源码有效 **9/9**；目标编译PSI **20/20**、SDK **4/4**、规范诊断 **6/6**、来源不变量 **21/21**、重解析 **7/7**、seed lifecycle **18/18**。四项失败分别为手工期望未含规范主范围、宏两次解析匿名snapshot不同、两项文件角色PSI/LT比较使用不同snapshot，原始消息/范围相同，后续修测试输入协议，不放宽生产对象相等性。105份终态输入哈希全部匹配，11份XML精确字节Base64与终态见 `psi/build/cjmp-verification/20261108-native-diagnostic-publication-v45-source-api/manifest.json`；当前仍没有版本45全量验收。
- 独立只读复审完成 **版本45有限静态REJECT**：`class C{@M[]z}`的文法先报`expected declaration`，后报宏输入错误，外层`errorBefore`导致PSI/LT先遍历后报，当前collector误保留后报。两报告同PARSE/ERROR、来源namespace及完整原生范围。502服务故障已恢复，不能再以服务失败代替该结论；需在producer报告/入队时保留顺序，贯通普通SDK错误、typed载体、事务及lazy/seed/lambda，不在visitor补序号。Kotlin实际designation/旧类型参数/self type已只读映射，生产LL仍整文件重建后找目标；目标PSI尚未贯通raw/source/mapper/designation/lazy。
- 2026-11-10 类型参数捕获迁移落地：构造器/enum 构造项改为 constructed-class 引用、整体副本 fresh header、designation 祖先保留真实参数、enum 不再合成隐式 init（官方 `EnumDecl` 无 init）。实测 `CfirTypeParameterCaptureRebuildTest` 13/13（原 2/13）；raw PSI 254/254、LightTree 253/254、LL 221/229（8 项与上一稳定基线同名）、providers 84/84、cfir-serialization 163/163、cfir-resolve 216/220（4 项经核对在 HEAD 上即失败）。2026-11-11 扩大回归：`:cfir:analysis-tests` 首跑 212 失败，修复默认 visitor 分派与 CJMP 约束重复报告两个回归后为 9114 项 94 失败；analysis-api-cfir 1518 项 77 失败；关闭构造器引用的对照运行下两套件失败集合与消息摘要逐项相同，剩余失败与构造器引用无关（enum init 移除、fresh header、tree 多父化未单独对照）。未运行后端、compiler 前端、LSP 及全量 `test`。证据 `psi/build/cjmp-verification/20261110-type-parameter-capture-green/`，细节见 `cjmp-framework-handoff-20261109.md` 首段。按既有口径不新增整项分值。
- 原70项实现估算复算仍为 **91.22%**，全面验收未完成。以下逐项状态为当前计分口径；1/1表示整项历史实现闭环，部分分母表示原条目中已核对子要求比例，C3为零计分。它们不能代替本代测试、P0/P10或全量复验；下方历史台账保留原日期，不混作当前状态。

| 原计划项 | 计分 | 当前边界 |
|---|---:|---|
| A1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| A2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| A3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| B1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| C1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| C2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| C3 | 0/1 | 暂无已验收计分子要求 |
| C4 | 2/3 | 部分实现，余额未完成或待验收 |
| C5 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D4 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D5 | 2/3 | 部分实现，余额未完成或待验收 |
| D6 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D7 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D8 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| D9 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E4 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E5 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E6 | 1/2 | 部分实现，余额未完成或待验收 |
| E7 | 2/3 | 部分实现，余额未完成或待验收 |
| E8 | 1/2 | 部分实现，余额未完成或待验收 |
| E9 | 1/2 | 部分实现，余额未完成或待验收 |
| E10 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E11 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E12 | 2/3 | 部分实现，余额未完成或待验收 |
| E13 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| E14 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F4 | 1/2 | 部分实现，余额未完成或待验收 |
| F5 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F6 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F7 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| F8 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G1 | 1/3 | 部分实现，余额未完成或待验收 |
| G2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G3 | 1/2 | 部分实现，余额未完成或待验收 |
| G4 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G5 | 1/2 | 部分实现，余额未完成或待验收 |
| G6 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G7 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G8 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| G9 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H4 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H5 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H6 | 6/7 | 部分实现，余额未完成或待验收 |
| H7 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H8 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H9 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H10 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H11 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H12 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H13 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| H14 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I2 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I3 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I4 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I5 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| I6 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |
| J1 | 1/1 | 历史整项实现闭环，未作本轮全面复验 |

公式为 `(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.2244897959184%`，剩余 **8.78%**；57历史整项、12部分、C3暂0。目标raw/LL消费、完整区域/package持久化、真实IDE commit、C3/E9矩阵、P0/P10、全量比较与最终复审继续开放。H6用户排除的后端余额不实施、不计完成，原70项总范围仍保留；13项缺失独立IDE双语README的文档门禁未关闭，自动继续保留。

## 2026-11-08 完整参数投影与SDK发布（版本44历史观察，终态见上文）

- 当前生产源码 **MacroFragmentParser44/sourceStub247/codec7**；`CjVariadicParameterRules.select` 接收实际声明kind、完整列表数量、有效FOREIGN和每个实际参数的省略号事实，parser、PSI raw、LightTree raw及结构对应共用。primary始终走非FOREIGN；secondary与普通函数读取检查后返回属性；非法参数保留且设置flag，只有单列表合法FOREIGN尾部删除，多列表不检查/不置flag/不删除。`CjCallableDeclaration.valueParameterLists` 从同一stub/PSI直接子节点提供全部列表，不以首列表替代完整输入。
- 普通函数和构造器共用完整列表文法，缺左括号时保留一个空的破损VALUE_PARAMETER_LIST；`func }`名称失败不提前返回，名称主/关键词hint和参数列表诊断继续保留，外层结束符不被消费，缺列表不追加缺体。普通函数currying诊断定位第二个实际左括号；标准SDK发布器给实际LazyParseableElement安装同一次冻结seed，不通过展开未挂接PSI查询项目。
- 上一代 **版本43 `38443`** 已终态退出1（13m25s），PSI **78/80**、common **4/4**。失败为 `CjPsiCompilationParsingTest.rejectedOperatorChangesTheSignatureAndCannotCorrespondToTheOriginalFunction:119` 的合法SPECIFIC对应缺失，以及 `CjSdkParsingPublicationTest.blockEntryPublishesActualBodySeedsOnTheSdkTree:33` 的未挂接lazy PSI展开。7份原XML精确字节保存在 `psi/build/cjmp-verification/20261108-target-psi-compilation-v43/original-xml-bytes.json`，每份解码后的长度/哈希都与原件一致；`xml/`为apply_patch写出的UTF-8/LF阅读副本，不能把它的换行归一哈希当成原字节哈希。完整命令、终态和边界见同目录 `manifest.json`。
- 版本42历史启动 `44018` 已退出1（15m11s），生产编译完成，新SDK测试4处断言调用编译错误。修测试调用后的 `22778` 为75/80，诊断观察 `14563` 的两项均实际失败；版本43解决其中MacroCall编译身份、本地COMMON期望和专用名称/变长诊断，剩余两项如上。版本42的静态ACCEPT不覆盖这些运行结果，旧XML不参与本代统计。
- 后置复审版本43 **REJECT** 四项：constructor参数检查遗漏、secondary的有效FOREIGN/flag投影遗漏、完整列表数量门槛遗漏、`func }`名称分支及破损结构遗漏。版本44补丁已按官方v1.1.3逐项修正，仍等待新复审与运行；合法SPECIFIC operator的头/父结构对应失败尚在定位，测试已追加真实两树与body context的失败信息，不授予不完整owner对应。
- 官方cjc1.1.3本轮主批 **8次CHIR实测**，一项合法FOREIGN尾部退出0，其余七项负例退出1。secondary FOREIGN仅scope错误、两种primary仍非FOREIGN、多列表仅currying，无变长参数诊断；`func }`与class内缺名的默认JSON各只有名称错误，原镜像后续同位置诊断与SDK实际抑制的差异待证实。源文件、完整参数、原JSON、SHA-256及tag commit在 `.workbuddy/tmp/cjmp_probe113/review-20261108/complete-parameter-projection/cjc-results.json`。另2次头部负控在同目录 `header-cjc-results.json`：`func target }`实际报告缺参数列表；`class Owner { init }`同时报告constructor缺体与缺列表，证明v44不能把普通函数的HAS_BROKEN缺体抑制套到构造器。本次运行终态后须修正该条件及currying资源的多余引号，不在95份冻结输入运行期间改生产。
- 当前定向 **`46712`运行中**，冻结 **95份**相关源码/测试/执行输入，命令和哈希在 `psi/build/cjmp-verification/20261108-complete-parameter-projection-v44/frozen-inputs.json`。新增common5项、PSI参数7项及破损函数1项、raw7项覆盖两入口NORMAL/LAZY_BODIES与每个参数owner；尚无终态，不计为通过。未冻结整个仓库，源码在本次构建期间不修改。
- 原70项逐项计分仍 **91.22%** 实现估算、**8.78%** 未完成或待验收：57历史整项、12部分、C3暂0，公式 `(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100`；不是全面验收。目标session的raw/source/mapper/designation/lazy消费与Kotlin实际父designation、旧类型参数/self type恢复仍未贯通；区域/package持久化、真实IDE commit、C3/E9矩阵、P0/P10和13项独立IDE双语README门禁仍开放。H6用户排除余额不实施、不计完成；自动继续保留。

## 2026-11-08 目标PSI完整输入与真实结构对应（版本42历史源码与当时观察）

- 当前源码 **MacroFragmentParser42/sourceStub245/codec7**。共享parser为source/DECLARATION/MACRO_CALL及四类原生code fragment创建实际目标树，完整解析正文；请求seed与实际发布seed分别保留，复用同份冻结词法输入，原树和旧属性不被修改。片段导入、forceResolveScope、实际context与宿主代次、原始Document/两端AST根均纳入失效，消费在同一ReadAction内前后复验。此时仅实现parser生产协议，还没有迁移raw/LL全部消费链。
- 两树对应在已匹配的实际父节点下验证类型、声明kind/scope、完整声明头与实际词元区间；正文容器随后仍递归验证全部子节点，双向唯一候选不包含同名、旧路径或偏移查找。InvalidDecl与诊断包装分别处理，结构或签名变化不授予原owner唯一对应；不按存活声明反推文件角色。
- 标准SDK的公开PsiBuilder入口保留原契约：原生文件入口显式传真实file，普通SDK builder冻结同次light结构并按SDK实际light→AST转换发布同一journal；自有builder在创建叶之前使用同一发布函数。空package/宏contents的结果载体也发布完整解析结果，不添加wrapper或反射改写SDK。
- 后置复审先REJECT片段非文本输入、泛型入口强转，继而REJECT未冻结root对象、Type/Macro导入丢失和空载体跳过；三批根因已修正，版本42为**有限静态增量ACCEPT**。此接受不包含运行回归或raw/LL迁移；结论在 `psi/build/cjmp-verification/20261108-target-psi-compilation-v42/source-gate.json`。
- 版本41生产编译`63194`退出0（3m44s），PSI/providers均完成；版本42的首次启动包装进程退出1且没有新Gradle daemon/XML，队列journal残留RUNNING。实际PID核对确认owner37780及观察到的wrapper31540/daemon29452均已不存在；不能仅凭journal或旧日志认为仍运行，也不能归因特定内存故障。原始观察在 `psi/build/cjmp-verification/20261108-target-psi-compilation-v42/initial-launch.json`。
- 同源码定向以TTY重新执行，当前句柄`44018`真实运行，已完成PSI/序列化/checkers/resolve生产编译，继续raw与测试依赖；18项目标解析和4项标准SDK发布新测试尚未取得终态。75份相关输入与命令在 `psi/build/cjmp-verification/20261108-target-psi-compilation-v42/frozen-inputs.json`。新测试覆盖模式与签名变化、双向owner、DECLARATION/MACRO_CALL、四类片段、无事件导入/scope、host代次、副本独立性、Document失效、完整后继seed与FOREIGN/MUT；不能把编译或静态接受计作测试通过。
- 原70项逐项计分仍 **91.22%**：57项历史整项、12项部分、C3暂计0，公式和项内比例沿用下文，不增加parser中间协议的分数。目标session的raw/source/mapper/designation/lazy与诊断消费、区域/package持久化、真实IDE commit、C3/E9矩阵、P0/P10和13项文档门禁继续开放，H6排除余额仍不实施、不计完成。

## 2026-11-08 上下文主构造器与目标文法取证（版本40定向通过，完整回归1项失败）

- 当前源码为 **MacroFragmentParser40/sourceStub243/codec7**；三项实际JDK21 class常量已经核对。版本39同代定向`24948`退出0，**179/179**，63份冻结输入终态哈希匹配，记录在 `psi/build/cjmp-verification/20261107-modifier-lookahead-v39-stable/manifest.json`。该结果不包含版本40新增的上下文主构造器用例。
- 版本40修正CONST前瞻的扫描终点：普通IDENTIFIER或软关键字均进入原主构造器名字分支，保留原`hasFollowingConstModifier`和`parseConstBeforePrimaryConstructor && LPAR/LT`边界。实际上下文名字、COMMON→IDENTIFIER remapper和注释间隔使用同一文法分类。独立复审为**有限静态ACCEPT**，未运行Gradle，不覆盖raw目标session；结论与原文在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40/source-gate.json`。
- 官方cjc 1.1.3对`class common { const common() {} }`的CHIR编译退出0，源哈希、完整参数和输出在 `.workbuddy/tmp/cjmp_probe113/review-20261107/invalid-source-anchors/const-constructor-results.json`。第一次输出目录不存在导致参数退出1，未解析源码，单独保存在 `const-constructor-invalid-output-options.json`，不作为语法负例。
- 恢复时实际进程、队列和文件系统均没有版本40运行或证据目录，先前摘要的启动状态未落盘。本轮冻结63份输入并首次可观察地执行版本40定向`74862`，终态退出0（12m22s），14份同代XML共 **180/180**、无失败/错误/跳过；新增主构造器用例已在XML中核对，63份终态哈希全部匹配。原始XML按字节归档，命令、class常量、源码哈希和70项逐项计分保存在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40/manifest.json`。
- 同源码完整运行`99873`已终态退出1（Gradle9m29s）：PSI **586/586**、前端 **215/215**、providers **78/78**、raw **253/254**，Analysis定向本代 **9/9**，各模块新XML均无错误或跳过。唯一失败为`CjmpFileRoleRawCfirTest.testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`，旧属性仍使COMMON目标误得到specific/unsafe；源码collector输入和无来源nominal测试的原3个PSI失败已在完整模块复验中消除。127份本代XML按字节归档且副本哈希一致，63份相关源码/验证输入终态哈希全部匹配，未声称已冻结整个仓库。完整命令、队列终态、逐模块结果、哈希和逐项计分在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40-full/manifest.json`，不使用旧Analysis XML。
- 新官方目标结构正负控：`class Box { operator func +(rhs: Box): Box { this } }`在common CHIR编译退出0；加入`specific`后退出1，同时产生`parse_specific_in_non_specific_file`和`parse_expected_name`（`+`，1:36–37）。这验证CheckDeclModifiers返回属性会选择不同函数名文法，词元身份相同不能授予owner文法等价。完整证据在 `.workbuddy/tmp/cjmp_probe113/review-20261108/target-context-structure/cjc-results.json`；只完成官方取证，目标session parser、owner对应和raw消费没有因此计作实现。
- 本轮Kotlin LL对位已完成源码阅读：file/element cache、designation finder、partial body mapper与lazy重建都绑定实际PSI对象；Kotlin没有按session/mode重解析文法的协议。当前`RawCfirNonLocalDeclarationBuilder`仍重建整个源文件再查目标，没有上游`moveNext`恢复实际父designation、captured type parameters与self type的主干。下一批必须同步建立目标parser、原PSI查询到真实目标owner的结构对应，并贯通raw/source/mapper/designation/lazy；不能仅让文件builder返回新树或只换属性。完整路径、类、方法和行号在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40-full/target-owner-mapping.json`，仅为读证据，不按实现或验收计分。
- 本轮`validateDocumentation`初验`23813`退出1（39s），仍为 **13项违规**，全部对应本工作树缺失的`intellij-ide/deveco`四份双语README及其链接；没有报告本轮CJMP计划/审计的新违规。两目录被`.gitignore`第39/40行排除，Git索引无条目，不能归类为未初始化子模块。只读核查主仓四文件存在，但其完整相对引用闭包仍有不存在的DevEco runtime XML；独立项目文档资源未恢复，门禁继续开放。初验日志在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40-documentation/before-status-update.json`，输入清单在 `psi/build/cjmp-verification/20261108-contextual-constructor-v40-full/documentation-input-inventory.json`；本条状态更新后再检查一次文档，最终结果保存在同目录`manifest.json`。
- 原计划70项逐项重算：57项历史整项、12项部分、C3暂计0，`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.22448979591837%`，报告 **91.22%** 实现估算、**8.78%** 未完成或待验收。全面验收仍未完成。SyntaxOnly PSI跨session、完整区域持久化/package、真实IDE Document commit、C3/E9全矩阵、P0/P10与聚合门禁继续开放；H6用户排除余额不实施、不计完成。

## 2026-11-07 完整词元流与freeze复验（版本37历史增量）

- 版本35同代定向复验`25681`已退出0（1m9s），**103/103**，新不变量14项、词元身份9项和宏/LT输入保留7项均实际通过；54份冻结输入终态哈希匹配，XML和完整命令在 `psi/build/cjmp-verification/20261107-source-invariants-v35-stable/manifest.json`。实际JDK21 class常量已核对35/238/7。这不是完整模块或目标session验收。
- 同源码完整模块运行`87667`终态退出1：PSI **576/579**、raw **253/254**、前端 **215/215**、providers **78/78**，各已生成XML无错误/跳过。三个PSI失败分别是旧nominal测试手工造无来源offset、两个collector入口直接把读取器返回的可变buffer交给SDK；raw唯一失败仍为`testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`。Analysis没有新XML，其旧9项时间仍属于旧基线，不复用为此版本通过；退出停止于Analysis编译阶段的具体原因未由终态证明。124份原始XML、54份哈希及实际命令在 `psi/build/cjmp-verification/20261107-source-invariants-v35-full-before/manifest.json`。
- 版本35后置审查仍REJECT“lexer把全文伪装为WHITE_SPACE”：没有声明anchor时不会验证。版本36在文法前按实际SDK rawTokenIndex/rawLookup/rawTokenTypeStart验证整段原词元（含自动跳过trivia）、kind/extent/EOF和入口游标，collector/annotation/重解析输入工厂统一冻结String；nominal测试改为真实parser capture与rollback/collapse恢复。新加整段空白伪装和提前消费声明两个反例，不为旧测试填造capture。
- 版本36`1147`已终态退出1，PSI编译完成后停止于依赖编译；daemon19876经实际PID核对已不存在，无新XML，原因不明，不归类为语义测试失败或特定内存故障。58份输入哈希匹配，记录在 `psi/build/cjmp-verification/20261107-complete-token-input-v36/manifest.json`。随后源码复审再次REJECT延迟ITokenTypeRemapper：入口raw数组正常，getTokenType后才改变词元并跳过，需把约束维持至freeze及消费。
- 版本37（**MacroFragmentParser37/sourceStub240/codec7**）保存实际输入verifier，在journal freeze、结果返回、文件claim、宏consume前后及LT私有图完成后复验完整词元流。保留用户remapper并验证其实际结果，不清除callback，不回贴新树offset。该代18项不变量测试在下述终态中17项通过，延迟COMMON→IDENTIFIER正例失败，不再保留此前“尚待运行”的状态。
- 后置复审对版本37给出**有限静态ACCEPT**：未发现剩余来源协议阻断，原延迟remapperREJECT关闭；接受边界仍不含运行测试、raw target-session消费或全70项。记录在 `psi/build/cjmp-verification/20261107-token-freeze-v37/source-gate.json`。扩展定向`60781`终态退出1，**148/149**，唯一失败为延迟上下文名字remapper触发modifier分派强制转换；58份输入终态哈希匹配，记录在 `psi/build/cjmp-verification/20261107-token-freeze-v37-before/manifest.json`。版本38修正文法已选keyword被重读为ID的问题，其`75626`在生产依赖编译后退出1、没有新XML，原因未证明，记录在 `psi/build/cjmp-verification/20261107-contextual-token-kind-v38/manifest.json`。随后版本39/40的实际终态分别记录在本文件顶部，不混算代次。Gradle堆上限1536MiB/Metaspace512MiB，测试最大堆和语义配置不改，不能把环境参数调整当作源码验收。
- 原70项逐项状态及计分不变，仍 **91.22%** 实现估算、**8.78%** 未完成或待验收；不是全面验收。目标session实际parser结构、owner对应、属性/角色/诊断/后继seed消费、完整区域持久化与package、真实IDE Document commit、C3/E9全矩阵、P0/P10和聚合门禁仍开放，H6排除余额不实施、不按完成计分。

## 2026-11-07 冻结词法来源与实际 capture（版本34/35历史验证）

- 版本34（MacroFragmentParser34/sourceStub237/codec6）将 source snapshot UUID＋全文词元序号、声明文法种类及作用域接入声明返回值、PSI/LT、lazy seed 与 source stub。宏结果保留原 `inputSeed` 对象，另发布包含实际 sourceContext/lexicalInput 的 `actualInputSeed`；完整 buffered LightTree 同文本换语境传递原输入，ROOT 发布实际输入并保留原区域入口身份。新增7项宏/完整LT回归已经实际通过，不能据此宣布目标 session 的 owner、结构和属性消费已完成。
- 版本34生产编译 `88720` 退出0（7m22s）。第一轮测试包装 JVM 未进入 Gradle，因 Windows 提交内存不足退出1；`37924` 在配置阶段 daemon 消失，具体原因未由终态证明。单次 daemon 的 `18000` 退出1（8m32s），7份真实XML共 **80/80**、无失败/错误/跳过；`CjLexicalSourceIdentityTest` 的9项未产出XML，三个测试 JVM 日志记录初始G1堆255852544字节的 mmap 失败，不能写为89/89。53份冻结源码/测试的终态哈希全部一致。XML、崩溃日志、完整命令、版本和逐项状态保存在 `psi/build/cjmp-verification/20261107-source-identities-v34-partial/manifest.json`；上次新stub测试的“只有TOPLEVEL”假定已按实际host+nested两个owner修正，尚不借缺失的9项XML宣称它已实测通过。
- 后置源码门禁对版本34 **REJECT** 四项：身份仅按offset取得，未约束真实SDK词元kind/extent；输入只有起点、缺少词法边界和父槽位终点；LT底层可引用调用方可变CharSequence；codec描述缺少同源、范围、重复引用及live stub发布证明。正常传播链获得核对，不把这一局部结论扩大为来源协议接受。后续设计复审进一步要求消费前capture、合法软关键字转换、真实enum名字和live区域结果对象身份。
- 当前版本35（MacroFragmentParser35/sourceStub238/codec7）在SDK消费前捕获实际词元kind/extent，随journal rollback撤销；延后检查和freeze只读取该capture，允许真实软keyword/IDENTIFIER转换。sourceContext保存完整半开区间，初始化校验精确长度和两端lexer边界；lazy槽位使用SDK平衡后的实际起止，验证包含关系及同份lexicalInput。普通seed不再以`takeIf`静默丢弃不一致输入，平台候选仍由其实际chameleon输入证明。
- 三类自有builder在交给SDK前冻结同一份String；公开Light入口统一拒绝底层文本可变的既有caller-builder，文本入口工厂先冻结。宏consume、文件claim及raw LT提交诊断前校验树文本与冻结输入。SDK253.29346.379没有保留实际token stream的原地文本冻结API，该限制已由复审核对，不添加wrapper树或反射改写SDK。
- source stub发布验证真实owner载体、所属实际parser区域、原声明结果对象身份、root/token以及自身范围，拒绝同值clone和合法ordinal结果交换。snapshot另保留全文lexical descriptor（来源UUID＋tokenCount），在初次发布、区域采集、stub绑定和codec7中保持；它只验证持久化引用完整性，不是live凭证或跨语境等价。不同路径不能重复绑定同一声明token；不把这个约束扩展到raw派生字段、独立快照或PSI副本。
- 官方 `v1.1.3`（`14276740ffec1262b81b6b5236b1d840af270b37`）与cjc实际验证纠正了缺名探针：`enum E { | common }`是合法上下文名字，不能作为缺名负例；`get`名字及省略首个竖线也实际退出0。真正空构造项和`static`后无名字均退出1，完整JSON、源码及产物哈希保存在 `.workbuddy/tmp/cjmp_probe113/review-20261107/invalid-source-anchors/cjc-results.json`。对应共享入口在名字成功消费后发布身份，失败进入InvalidDecl；首竖线按官方可省略，初始构造项使用实际ENUM_CONSTRUCTOR语境。
- common/specific探针记录位于 `.workbuddy/tmp/cjmp_probe113/review-20261107/source-identities/cjc-results.json`：common CHIR退出0，标准specific静态库输出退出0，COMMON-only的specific负例报告`parse_specific_in_non_specific_file`；混合CHIR输出的官方exportID内部错误（退出2、Error Code14）和未提供CHIR输入的参数失败均保留，不冒充通过。官方模式由CHIR输出和commonPartCjo分别决定，SDK没有`--compile-common`选项。这些官方产物不计为一方后端或IDE验收。
- 版本35的54份源码/测试已冻结，新增14项不变量回归；`15502` 已退出1（11m5s），全部生产与测试代码编译完成、103项完整执行，**101/103**、2失败、无错误/跳过。一个新测试错将普通`get`的冻结lexer种类写为GET，实际为IDENTIFIER；另一个旧快照同值测试未复制新增lexical descriptor。终态后仅修正两项测试的完整值假定，保留实际capture、soft remap与事件对象身份断言，生产代码未改变。54份终态哈希全部一致，XML和manifest在 `psi/build/cjmp-verification/20261107-source-invariants-v35-before/`。`25681` 已开始同代103项复验；初始堆64MiB、单进程，最大堆和语义配置不变。原版本34 XML不复用为版本35结果，后置源码ACCEPT仍未取得；新冻结记录在 `psi/build/cjmp-verification/20261107-source-invariants-v35-stable/frozen-inputs.json`。
- 原70项分母和逐项状态不变，直接复算 **91.22%**：`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100`，剩余 **8.78%**；这仍是实现估算，不是全面验收。真实目标session parser结构、owner对应、属性/角色/诊断/后继seed消费、完整区域持久化及package发布、真实IDE Document commit、C3/E9全矩阵和P0/P10仍开放；H6用户排除余额不实施、不计完成，聚合文档门禁既有13条缺口亦未消除。

## 2026-11-07 PSI 惰性区域槽位（同语境复验完成，跨 session 与全面验收开放）

- 剩余 SyntaxOnly PSI 跨 session 用例的实际根因仍是直接消费旧语境属性；本批先补其区域完整性前置协议，不以单个角色过滤器或新树偏移回贴改变语义。前置 Kotlin mapper 确认真实 chameleon/独立 builder/owner session 契约；官方 `v1.1.3`（`14276740ffec1262b81b6b5236b1d840af270b37`）确认普通变量先解析初始化式、函数先检查修饰符，不能按声明前序或源码偏移替代检查顺序。
- journal 的实际 Unknown 事件成为惰性子根槽位，seed 保留父槽位；独立子 parser 经实际 brace 发布冻结区域。采集沿真实 AST 结构和 seed/源码切片身份递归替换该槽位，不展开未解析正文，不修改旧冻结事件。这里 COMPLETE 仅表示区域事件收齐，不代表跨 session 属性、诊断或后继 seed 已验收。
- stub visitor 完成后才取得最终快照，并以实际声明 AST owner 和真实 stub 路径绑定。源码版本为 MacroFragmentParser33/sourceStub236，codec5 的字段格式未改变。完整 package 事实、持久化区域协议、跨 session 诊断所有权及后继 seed 重解析仍开放。
- 首次冻结验证 `93987` 已退出1（6m24s）：PSI、双 raw、providers 和前端生产代码编译成功；定向71项中69通过，新增区域8项中7通过。新失败为 PSI 文件副本未得到 COMPLETE；旧 journal 测试固定期望 sequence=2，但新的实际 Unknown 消耗独立身份后重试为3。原始XML、14份输入SHA-256及终态保存在 `psi/build/cjmp-verification/20261107-role-regions-before/manifest.json`。
- 独立后置复审 REJECT 多个存活事件被 collapse 后再 rollback 时，LinkedHashMap 逆序重新插入会倒置检查顺序。已改为按实际检查 sequence 的有序映射，并增加 offset20→10 的多事件恢复回归；旧单事件用例改核对真实登记/重试身份及不复用约束，未删除检查或改语义。第二次冻结验证 `2024` 已退出1（6m14s）：journal13/13、区域7/8，共20/21，唯一失败仍为副本；原始XML和15份输入SHA-256保存在 `psi/build/cjmp-verification/20261107-role-regions-copy-source-before/manifest.json`。
- 副本失败已用实际子结果确认：父 seed 对象相同，两个输入切片起点均25；父来源路径为 `/copiedRoleRegion.cj`，SDK非物理副本的 virtualFile 为 null，构造器因此生成另一源码UUID。共享输入构造已按实际 originalFile copy 关联、同一冻结根输入身份及完整文本一致性保留该解析输入；匿名新输入和修改内容不授予该来源，SDK替换候选仍使用优先的 TREE_TO_BE_REPARSED 协议。新增原文件经真实DiffLog替换后副本仍独立展开的第9项区域回归；`64251` 已退出0（5m24s）：区域9/9、journal13/13、来源绑定9/9，共31/31，无失败、错误或跳过。原始XML已保存在 `psi/build/cjmp-verification/20261107-role-regions-stable/`。SDK DiffLog 的实际 AST 提交不能冒充真实IDE Document commit。
- 模型服务限流恢复后，后置复审给出**最终有限ACCEPT（源码门禁）**，原顺序REJECT消除；接受范围为同语境事件收齐和显式copy输入身份。其结论早于 `64251` 测试终态，主线程随后核对上述实际31/31结果；不扩大为属性语义、后继seed、跨session或原70项全面验收。
- 同一冻结生产源码的完整模块复验 `85998` 已退出1（6m9s）：完整PSI **549/549**、完整前端 **215/215**、providers **78/78**；完整raw **253/254**，唯一失败仍为 `testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`；Analysis定向 **9/9**。各模块没有错误或跳过，新增区域9项及多事件回滚1项均实际通过；当前33/236/5编译常量已用JDK21 `javap -constants` 核对。原始XML、实际命令、终态、41份冻结输入SHA-256及原70项逐项状态位于 `psi/build/cjmp-verification/20261107-role-regions-full/manifest.json`，终态后41份哈希全部匹配。Analysis不是模块全量验收；旧版本32结果未复用为版本33通过。
- 下一步仍须以实际PSI owner身份完成目标session的属性、文件角色、后继seed与诊断所有权，不把事件COMPLETE当作语法等价或旧属性权威结论。完整package发布、持久化区域协议、真实IDE Document commit、C3候选组、E9全部类型/版本矩阵及P0/P10仍开放；`CfirMacroAnnotationSourceModuleTest` 的既有API迁移仍未在本批执行。
- 文档门禁 `76360` 已退出1（9s）：指定工作树不存在 `deveco/README.md`、`deveco/README.zh-CN.md`、`intellij-ide/README.md`、`intellij-ide/README.zh-CN.md`，双语入口和既有链接共13条违规。`git ls-files` 对两目录没有条目，不能据此称它们为未初始化子模块；AGENTS将其列为独立构建。该完整文档检查失败保留为验收缺口，不把两个更新文档的正确记录或局部测试通过冒充聚合门禁通过。
- 三组测试源码形状已由官方 cjc1.1.3 实际编译成功并生成 CHIR，3/3退出0：嵌套函数、两级兄弟正文和变量初始化 lambda。原始参数、空诊断输出、源码及 CHIR 哈希保存在 `.workbuddy/tmp/cjmp_probe113/review-20261107/role-regions/cjc-results.json`；首次输出目录缺失的参数失败亦保留，并明确标注未进入源码解析。该证据不代表后端执行或 IDE 跨 session 验收。
- 原70项计分不变：`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.2244897959184%`，实现估算 **91.22%**、剩余 **8.78%**。57历史整项、12部分、C3计0；本批不新增整项分值，不等同全面验收。C3、E9完整矩阵、P0/P10保留原范围，H6用户排除余额仍不实施、不计完成。

## 2026-11-07 声明返回属性与 foreign 文件入口（模块复验完成，完整验收开放）

- 延续版本31的完整模块基线 `84355`，不改写其原三项PSI失败。当前稳定增量为 **MacroFragmentParser32/sourceStub235/codec5**，终态后已用Corretto21 `javap -constants` 逐一核对实际class常量；同语境的原普通PSI拒绝两项已由本轮真实测试恢复，跨session一项仍开放。
- 前置Kotlin映射确认 status、容器角色及隐式abstract仍属于两条raw builder的声明owner转换；Kotlin没有仓颉的parser属性清空与extend返回协议。官方 `git show v1.1.3:src/Parse/ParseModifiers.cpp:50–126` 明确：UNKNOWN_SCOPE直接返回可映射属性；缺规则表、空规则表及文件角色拒绝返回空集；非法目标和冲突仍返回属性。`ParseDecl.cpp:1000–1044` 的secondary COMMON在检查前独立置位，不随空返回值撤销。
- 新的 `CjParsedDeclarationModifiers` 将真实声明返回属性与原始source prefix、检查三态分开。journal负责首次登记、rollback/collapse和freeze，PSI关键字与LightTree结果保留同代属性；早期platform由parser归一，CONST保留独立语法事实，INOUT不冒充声明AttributePack。broken property发布有效空集，主构造器成员参数保留独立声明入口。
- 文件stub以当前父子结构路径绑定返回属性，复制及codec5保存来源根身份和完整值；读取helper按真实stub路径取值，不加载AST。两条raw的status、构造器合成判据、容器角色、隐式abstract和interface default统一消费该返回值，移除了foreign父形状补授、macro根prefix补授及raw层 `CjmpExtendModifierPolicy` 重算。普通参数、访问器和compiled stub仍是各自的语法/二进制入口。
- foreign集合只由文件driver创建，普通ParseDecl及scoped入口不再递归分派集合；文件driver的modifier入口可以在集合keyword前停止，集合内ParseDecl仍首次捕获foreign并报告重复。官方cjc 1.1.3新增四次实测（均为负例退出1），源码、完整参数、seed哈希、tag commit和原始JSON位于 `.workbuddy/tmp/cjmp_probe113/review-20261107/foreign-collections/`；`cjc-results.json` SHA-256为 `3D1E2810551F84A3B2CBE0C2AFB2CEC3D76BE4C0FF217D7A002637A37FB3E7F5`。nested输入原生依次报告duplicate foreign、左花括号上的expected declaration和unclosed delimiter；nominal输入为后续语义wrapper错误，不冒充合法端到端编译。
- 首次准备阶段新增PSI集合/属性5项、真实stub复制/往返/损坏输入3项和两条raw的foreign继承12项；旧LightTree属性边界测试改为读取实际parser返回值，不再用ACCEPTED/NOT_CHECKED三态制造属性。测试编写子代理发生模型服务限流，主线程接手实际文件编写；没有将限流计为验收或权限阻塞。后续新增和后置接受范围见本节终态记录。
- 冻结源码和测试的隔离JDK21验证 **`5803`** 已退出1（6m47s）：PSI、PSI raw及共享CFIR生产编译成功，LightTree在四处仅供前导annotation采集的词法列表构造遗漏新参数，测试尚未执行。编译错误及“未复用旧XML”记录保存于 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-compile-before/manifest.json`，没有把旧版本31报告计作本轮通过。
- `5803`终态后四处annotation-only输入显式标注不具有声明属性owner。后置复审确认primary ParameterSlice不能按PSI `ownerFunction`分类，主线程沿既有真实 `MacroParameterSignature` 的grammar传给status，新增四项、每项覆盖class/struct的正反例。stub属性绑定采用实际遍历顺序，不按IdentityHashMap迭代编码；新增同一AST两次构建的完整codec字节顺序回归。当时新增PSI共9项、raw共16项尚未执行，随后全部由 `95016` 和 `24579` 实际验证。
- 第二次冻结验证 **`96281`** 已退出1（4m35s）：两条raw生产编译成功，前端custom annotation宏片段生产入口还有一个旧 `declarationRoleChecks` 参数名，测试仍未执行。记录位于 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-frontend-compile-before/manifest.json`。终态后已迁移该生产入口和同一全仓搜索发现的analysis source-module测试入口，均传同代实际 `declarationModifiers`，不保留旧参数兼容入口。
- 第三次冻结验证 **`90983`** 已退出1（1m51s）：raw定向 **82/83**，唯一失败为 `testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`；原 `testPsiCommonModeRejectsSpecific`、`testPsiSpecificModeRejectsCommon` 已通过，新增foreign12项和primary参数4项全部实际通过。前端真实construction **32/32**。PSI新测试编译因继承的JUnit `assertNotNull` 返回Unit及缺少hint导入而失败，未执行PSI测试、未复用其旧XML；终态后已改用明确的Kotlin断言别名并补齐导入。raw/frontend原始XML和manifest位于 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-test-compile-before/`。
- 第一次正式只读复审**有限ACCEPT**同语境producer→journal→AST/LT→source stub/codec→raw status链，primary参数REJECT关闭；当时不接受“所有语义消费者闭环”，另指出Analysis API普通func、macro、property的FOREIGN仍以PSI token覆盖status。主线程随后将具体符号status改为非空CFIR状态、迁移FOREIGN/UNSAFE及其他直接getter，并完成ordinary函数operator/mut的STATUS消费；其后编译、实测与最终有限接受见本节 `77719`/`95016` 记录。
- 核心复验 **`41183`** 已退出1（42s）：PSI **45/46**、raw **82/83**，前端同代有效缓存结果 **32/32**；唯一新增PSI失败为新helper通过PsiFileFactory创建时已按SyntaxOnly加载，后设置的COMMON没有进入实际输入，原始XML在 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-psi-before-context/`。源码返回空属性与否未改期望；helper已改用仓库现有 `createPsiFile`，并逐次断言真实快照语境。来源17项及stub20项时序、4项新属性stub均实际通过。
- Analysis增量按Kotlin rawStatus/resolvedStatus边界移除ordinary函数MUT/operator的token提前返回，使用既有会推进STATUS的CFIR查询；CFIR是否需要operator自动继承仍待官方完整规则取证，不在API中自行补授。新增3项实际PSI→symbol集成用例，覆盖集合继承FOREIGN、class不向成员补FOREIGN及finalizer空返回属性；测试作者再次发生模型服务限流，主线程直接完成文件。三个完整fixture由官方cjc 1.1.3实际编译，均为负例退出1，原始诊断及源码哈希保存于 `.workbuddy/tmp/cjmp_probe113/review-20261107/analysis-returned-modifiers/cjc-results.json`，SHA-256为 `1CCD8A2A73935A250CFC11669EA9C66DEC7EF5C7FA8D2D757838BCBC2DE43F17`；macro额外规则和wrapper语义错误均保留，不冒充合法完整编译。
- API首次完整生产/测试构建 **`77719`** 已退出1（5m12s）：PSI46项中5项均因新helper只读取未展开file root、提前检查尚未发布的快照而失败；raw82/83、前端同代32/32、Analysis **8/9**。唯一API失败是真实foreign集合函数无法由PSI取得CFIR。源码追踪证实共享 `NonLocalDeclarationUtils.elementCanBeLazilyResolved` 父分派漏FOREIGN_BODY，使文件driver的函数误走局部表达式查找；既有PSI isLocal/isTopLevel及FileStructure通用遍历均正确。原始XML位于 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-before-ll-owner/`。
- 终态后该classifier按Kotlin同层parentToCheck框架接入实际 `ForeignBody → ForeignDirective → CjFile` 父链，保持文件拥有的真实声明身份，不借containingFile或偏移补授。PSI helper实际展开first child后再断言输入语境。稳定定向 **`95016`** 已退出1（1m34s）：PSI **46/46**、Analysis **9/9**（新增3项全部通过）、前端同代 **32/32**；raw **82/83**，唯一失败仍为SyntaxOnly PSI跨session。原始XML位于 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-stable/`。后置只读复审**有限ACCEPT**该共享LL父分派与三类API getter，未发现新增确定REJECT；不扩大为额外继承或跨语境接受。
- 冻结相同生产源码的完整模块复验 **`24579`** 已退出1（58s）：完整PSI **539/539**、完整前端 **215/215**、providers **78/78**；完整raw CFIR **253/254**，唯一失败为 `testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`。各模块无错误或跳过；原两项普通PSI错误模式和新增16项raw、9项PSI回归均实际通过。完整XML、34份源码/定向测试SHA-256、实际命令、终态与编译常量保存在 `psi/build/cjmp-verification/20261107-declaration-modifiers-version32-full/manifest.json`；Analysis9项为同源码的定向验收，不能称其模块全量通过。`CfirMacroAnnotationSourceModuleTest` 的同代API参数迁移未在本批执行，保留该限制。
- 完整父子区域槽位、AST实际提交和幂等合并、stub遍历后的最终快照、PSI/stub跨session身份与诊断、嵌套非法声明完整恢复、C3候选组与E9完整类型/版本矩阵仍待验收。本轮接受的是当前同语境声明返回属性、真实owner消费和foreign非局部映射，不是原70项全面验收。
- 原70项按逐项状态复算仍为 `(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.2244897959184%`，实现估算 **91.22%**，剩余 **8.78%**；57历史整项、12部分、C3暂计0。当前增量不增加整项分值，也不是全面验收；C3、E9完整矩阵、P0/P10保留原范围，H6用户排除的后端余额不实施、不计完成。

## 2026-11-07 继承前缀来源协议增量（模块复验及后置缺口）

- 原先 inherited PUBLIC + bare extend 和 inherited PUBLIC + local common extend 的两个共享入口负例已实际先红：unified exec `19788` 退出1（42s），3项中2项失败、common正控通过；原始 XML 在 `psi/build/cjmp-verification/20261107-inherited-prefix-before/`。前者漏报，后者错选本地 common，均未通过修改源语法或制造本地 public 位置规避。
- 新模型 `CjMacroDeclarationPrefix` 必须接收带来源的 modifier/annotation facts，种类集合仅由事实派生。来源保留首次 journal UUID、原范围及当前已经证明的范围；文本快照身份与解析事务身份分开。首捕获、角色锚点前缀、rollback/collapse/freeze、PSI token 发布和 LightTree 结果共用根 journal，尚未作为通过结论计分。
- 本地诊断仍使用节点相对范围；继承主位置和每个 hint 各自携带独立快照。PSI/LT 错误节点及 frontend 消费者按显式来源处理，不以值域或消息猜测，不把原来源再次映射为宏调用位置。extend 的选项按原生 TokenKind，普通 CJMP 冲突排序按原文件行号与 UTF-8 字节列。source bindings 从实际 PSI token/annotation 节点绑定本代位置并保留首次来源，不预热未展开 lazy。
- source context 在 capture 前由输入层提供。命名 Light 文件入口显式传入 sourceFile；PSI 候选解析读取 SDK `BlockSupport.TREE_TO_BE_REPARSED` 的旧节点与旧全文，校验真实旧范围后构造候选全文，不把 DummyHolder 坐标当作文件坐标。源码现为 **MacroParser31/sourceStub234/codec4**；unified exec `65659` 的 PSI、PSI raw 和前端生产编译已成功退出0（7m21s），实际 MacroParser 编译常量为31。该结果先于下述复制修复，不作为最终增量验收。
- 独立后置复审拒绝一项新增阻断：首次 origin 对应的同文件 AST 原件和副本具有不同范围，原绑定表把 origin 当作唯一 AST 实例会抛 check。当前修复保留 origin 到实际 AST 实例/范围的集合，`bind(prefix, sourceOwner)` 从真实来源 owner 的祖先分支证明唯一绑定，raw 调用传入实际 psi/annotation owner；不覆盖候选，不按 kind/文本或旧偏移取首项，不为复制节点伪造 parser 捕获。首次 origin 保持不变。修复后的生产编译会话为 `62319`，新增复制、移动和宏自身字段回归仍在准备与执行；未计为后置接受或实际通过。
- `62319` 已成功退出0（4m21s），复制 owner 增量后置静态复审通过，但只作为进入测试的许可，不作为全面验收。第一次稳定v31定向会话 **`86827`** 已退出1（1m41s）：PSI **182项、18失败**，前端真实缓存 **32/32**；原始 XML 保存于 `psi/build/cjmp-verification/20261107-source-origin-version31-before-followup/`。8个新继承前缀用例的旧 helper 错读声明容器的 role key、或假定 PSI 注释总进入 root；4个旧规则用例未列官方 conflict hints；另有4个真实源码场景（合法 DummyHolder 子树复制、foreign宏）及2个实际 scoped diff 提交问题。没有把源码失败改记为通过。
- 后续 source 修订明确区分 SDK 有 `TREE_TO_BE_REPARSED` 的替换候选与没有该协议的独立 DummyHolder 复制输入，后者匿名而不借原文件位置。foreign 集合依据 `git show v1.1.3:src/Parse/Parser.cpp:316–350` 统一调用完整 TOPLEVEL 声明文法，两条 raw collector 读取所有声明/宏 roots，不再只接收FUNC；原函数错误模式、有效FOREIGN和禁体检查保留。9个新复制/移动/前导annotation字段用例和8个继承前缀诊断用例已实际参与上轮测试；测试读取和缺失hints的期望已修正，原负例均保留。
- 后续冻结输入复验 **`41028`** 已退出1：PSI **192项、8失败**，前端缓存类 **32/32**。其后 **`41974`**、**`35548`** 均退出1，各为PSI **192项、4失败**及前端 **32/32**；XML分别归档于 `20261107-source-origin-version31-followup/`、`20261107-source-origin-version31-lazy-event-before/`、`20261107-source-origin-version31-role-fact-before/`。旧Scoped问题已随来源修复恢复通过；最后四项测试期望依据真实PSI lazy体的Unknown事件和SyntaxOnly保留的SPECIFIC文件事实修正，未删除事件或放宽身份断言。模型服务限流没有被记为接受结论或用户权限阻塞。
- 稳定版本31定向 **`2103`** 已退出0（36s）：PSI **192/192**、前端真实缓存类 **32/32**，失败、错误、跳过均为0；其中新增来源绑定9项、继承前缀8项全部实际通过。同代有效测试结果归档于 `psi/build/cjmp-verification/20261107-source-origin-version31-stable/`，包含同文件复制、实际DiffLog移动、跨文件复制和独立主范围/hints。
- 冻结版本31的完整模块复验 **`84355`** 已退出1（1m21s）：完整PSI **530/530**、完整前端 **215/215**、providers **78/78**；完整raw CFIR **235/238**，仍为 `testPsiCommonModeRejectsSpecific`、`testPsiSpecificModeRejectsCommon`、`testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks` 三项。各模块无错误或跳过；原始XML保存于 `psi/build/cjmp-verification/20261107-source-origin-version31-full/`。实际编译常量为 **MacroFragmentParser31/sourceStub234/codec4**，不以旧版本30结果代替当前模块复验。
- 最后只读复审接受首次origin保留、真实owner区分复制实例、physical AST范围绑定及DummyHolder copy/reparse来源区别；**本增量整体仍REJECT**两项：foreign集合只能由文件driver分派，目前普通声明入口错误允许nested foreign；集合继承COMMON/SPECIFIC未进入真实声明raw status，目前两条builder仍主要读取本地modifiers。官方依据为 `git show v1.1.3:src/Parse/Parser.cpp` 的唯一集合调用点及 `ParseDecl.cpp` 声明分派、`ParserModifierRules.cpp` 属性规则。主线程继续修共享分派和事实消费，不把17项新来源测试通过扩大为完整区域、跨session或70项全面接受。
- 独立 `git show v1.1.3` 字段写入复核确认 fresh MacroExpandExpr/Decl/Param 自身 modifiers 为空；本地 modifiers 只传给 invocation.decl，前导 annotations 才保存在宏节点供 GetAnnotations 转交。新 parser facts 保留两者边界，nested/foreign 前导来源分别传播；公共 scoped API 的显式非空 modifier 前缀单独验收，不冒充 fresh host 源码自然产生的宏字段。
- 新执行官方 cjc 1.1.3 的重复 common 探针：退出1、恰一条 `parse_duplicate_modifier`，主范围第二个 common，辅助范围第一个 common、文字 `previous one is here`。源码、完整参数、哈希与原始 JSON 位于 `.workbuddy/tmp/cjmp_probe113/review-20261106/scope-boundaries/duplicate-modifier/`，结果 JSON SHA-256 为 `5C65FFD47C0BBABAB0297261E7A55AEFDFC9149C52D001FE58BFA31BCA493D01`。重复检查迁入首次 token 插入阶段，保留旧来源；旧 `cannot be repeated` 期望按该证据修正，该路径已包含在版本31定向与完整PSI回归中。
- 整体口径不增加整项：57历史整项、12部分、C3暂计0，`(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7)/70×100 = 91.2244897959184%`，实现估算 **91.22%**，剩余 **8.78%**。本次v31的530/215/78全量通过与raw原3失败是最新已验证边界；后置foreign两项、完整区域/AST提交/幂等合并、PSI/stub跨session、E9完整矩阵、P0/P10均不作为完成，H6用户排除的后端余额仍不实施、不计完成。

## 2026-11-07 事件身份与声明检查时序续接

- 本轮续接确认上轮构建 `41742` 已终止，退出 1（13m08s）：PSI 500 项中 4 失败、raw CFIR 238 项中原有 3 失败、前端 215 项中旧缓存版本测试 1 失败、providers 78/78；该轮编译产物处于源码修订中间代次，归档于 `psi/build/cjmp-verification/20261107-owner-version28-intermediate/`，不能计作当前29版的验收。
- 独立新增 `CjmpDeclarationRoleScopeBoundaryTest` 11 项测试、12 个完整 parseBuffered case，包含全部事件、声明结果、文件角色、诊断多重集、主范围与 hint 的断言；代码已落地，尚未计为执行通过。已再次请求原五个边界的后置只读复审，不扩大该增量的接受范围。
- 主线程新执行五次官方 cjc 1.1.3 边界探针：带 @C 的 common package、枚举构造项的函数宏输入、非法 public/common extend、以及同一有体 foreign 输入的 both/common 两种模式。结果保留原始 JSON，确认主范围分别覆盖注解、整个宏、public 与成员、真实函数体；common 模式没有 foreign 禁体诊断。源码、脚本、结果和简表位于 `.workbuddy/tmp/cjmp_probe113/review-20261106/scope-boundaries/`，`cjc-results.json` SHA-256 为 `E013E4D48FAFC01FFA87EFEB322BCE7C15B41AF80836EA09DB8D3458B0CE70CF`。五次均为语义负例退出1，不冒充成功编译或alpha.65二进制验证。
- unified exec **`68901`** 已退出 1：八个 PSI 角色/规则测试类共 120 项、7 失败，前端真实缓存测试类 32/32。其结果属于三个诊断修复前的版本29，不作为当前源码的验收；原始 XML 已归档于 `psi/build/cjmp-verification/20261107-scope-diagnostic-before/`。
- unified exec **`59281`** 已退出 1（6m13s）：版本30的八个 PSI 定向类共 **120 项、119 通过、1 失败**，前端真实缓存测试 **32/32**。唯一失败为旧 `common private extend Int64 {}` 期望；官方 cjc 1.1.3 已确认主范围应为 PRIVATE `7..14`、消息为 `expected no modifier before extend declaration, found 'private'`。该 case 已改为完整诊断比较，其他冲突负例保持。原始 XML 已保存于 `psi/build/cjmp-verification/20261107-scope-diagnostic-version30-before-parens/`，测试时间与失败计数可直接核验。
- 当前开发增量仍为 **MacroParser30/sourceStub233/codec4**：宏解析返回值明确传播枚举构造项属性，enum 接收层报告整个错误 macro 范围，foreign 禁体范围包含花括号，extend 按原生 token 顺序选择非法前缀。成功括号输入及其 nested macro 的枚举属性传播另有两个新增正控；该最后修复不在 `59281` 的产物内。稳定源码的 unified exec **`18798`** 已退出 **0**（5m55s）：八个 PSI 定向类 **122/122**、前端真实缓存类 **32/32**，失败、错误、跳过均为0，新增括号正控实际执行。原始 XML 位于 `psi/build/cjmp-verification/20261107-scope-diagnostic-version30-stable/`；source stub 编译常量已核对为233。这不替代原有跨会话失败或全量验收。
- inherited prefix 的来源协议仍开放：`CjMacroDeclarationPrefix` 只保存种类集合，继承前缀缺少原始文件、解析根身份及真实范围；因此 inherited-only 非法 extend 会漏报，inherited PUBLIC 加 local common 也可能错选本地范围。本轮正在核对 Kotlin 来源归属及官方复制、排序、主范围与 hint 语义，不能把本地 token 分支称为完整实现或静态 ACCEPT。
- 同一份冻结版本30源码的扩大验证 **`30099`** 已退出 1（1m21s）：完整 PSI **513/513**、完整前端 **215/215**、providers **78/78**；完整 raw CFIR **235/238**，仍为普通 PSI 错误角色两项及 SyntaxOnly PSI 跨 session 消费一项。各模块均无错误或跳过；原始 XML 位于 `psi/build/cjmp-verification/20261107-owner-version30-full/`。实际编译常量另已核对为 MacroFragmentParser30/sourceStub233。该轮没有新 raw 失败，但原三个失败尚未解决。
- 再次实际执行官方 cjc 1.1.3 的 `extend-private` both 模式探针，退出1、恰一条 `parse_expected_no_modifier`：主范围 PRIVATE 第2行8–15列，辅助范围为当前 extend keyword 第2行16–22列、文字 `before extend declaration`。完整参数、源码/seed 哈希与原始 JSON 保存于 `.workbuddy/tmp/cjmp_probe113/review-20261106/scope-boundaries/extend-private/cjc-results-20261107.json`，SHA-256 为 `F5D2972EE602965364986B2932F8B9DAD44BAA160E1A4F19A60DF4454F1ABBC6`。当前 extend reporter 尚未完整保存该 hint，与 inherited 来源问题一起继续修复。
- 前置官方复核明确使用 `git show v1.1.3:<path>`：`ParseDecl.cpp:1918–1926` 在本地重复时保留 inherited modifier 的原对象；`Node.h:501–513` 的集合按 TokenKind 去重排序，`Position.cpp:31–34` 的普通冲突遍历却只按行列、不比较 fileID。`ParserDiag.cpp:692–702,647–653` 分别从原 modifier 与新 ExtendDecl 取得主范围和 hint。`MacroExpansion.cpp:345–358` / `MacroCall.cpp:19–35` 传递的是原 macro 节点自己的 modifiers/annotations，不能把输入声明或外层容器的集合冒充 provider；实际字段写入者及完整来源传递仍在核对。本轮不据此前置复核关闭来源协议或原计划条目。

- 原 70 项口径保持：57 项历史整项闭环、12 项部分计分、C3 暂计 0；逐项复算为 `(57 + 4×2/3 + 6×1/2 + 1/3 + 6/7) / 70 × 100 = 91.2244897959184%`，实现估算 **91.22%**，剩余 **8.78%**。这不是 70 项全面复验结论；P0 历史取证和 P10 全量台账、聚合门禁与终审仍开放，H6 用户排除的剩余后端项仍不实施、不计作完成。
- 事件身份已改为 `CjmpParsedRoleEventId(rootIdentity: UUID, sequence)`，独立根可各自具有 seq0；文件检查顺序来自不可变快照列表的位置。AST 认领仍检查事件对象身份，stub 绑定与 codec 保存完整 ID，拒绝重复 ID、同根非相邻逆序和复制事件对象。身份迁移的四类定向测试已实际 **46/46** 通过，原始 XML 保存于 `psi/build/cjmp-verification/20261106-role-event-identity/test-results`；旧增量静态复审 ACCEPT 仅覆盖身份迁移，不证明区域合并或跨会话语法等价。
- 修复前的 7 个真实完整 LightParser 回归均失败，XML 保存于 `psi/build/cjmp-verification/20261106-local-role-before/test-results`。当前变更将检查移入真实声明文法 owner：普通变量和字段在 initializer 后、模式变量在 pattern 前、函数在消费 func 后、构造器按显式种类和保存的关键字锚点在 body 后检查；top/member/scoped fragment/无括号宏输入/foreign 包装不再提前重复检查。非空 DefKind/ScopeKind 表决定实际入口，空修饰符仅登记 NOT_CHECKED，不创造 Skipped 事件；普通参数、lambda 参数和空/缺失规则表不冒充已执行检查。
- 新增测试已扩大到字段、普通/主构造器默认值及正文、函数默认值、extend 缺规则、finalizer 空表、quote 模板与真实插值、scoped macro 和入口角色。unified exec `84420` 已实际退出 0（BUILD SUCCESSFUL，7m38s），五类定向合计 **67/67**，其中新增语义矩阵 **21/21**；均无失败、错误或跳过，XML 保存于 `psi/build/cjmp-verification/20261107-role-check-order/test-results`。事件检查的通过不证明所有属性/诊断已与官方对齐。宏 parser 版本为 27，source stub 版本为 230；codec 的线格式版本仍为 4。
- 主线程实际编译 17 个官方 cjc 1.1.3 探针：4 个正控退出 0，其余 13 个负例退出 1。源码、复现脚本及含完整原始 JSON/参数/SDK/seed 哈希的 `cjc-expanded-results-20261107.json` 位于 `.workbuddy/tmp/cjmp_probe113/review-20261106/local-role/`，JSON SHA-256 为 `8202B01CC4C5B805DAB0DA275BCA0C8C80752F4E8968A2BF7191B6C15AB2C1E3`。普通构造器探针还报告 source common 的外层 mismatch，声明属性与诊断路径须独立核验，不能用事件列表覆盖它。
- 上轮运行中的 unified exec `34964` 在续接时句柄已失效，实际进程清单无本工作树构建，现有 XML 仍是修复前结果；因此没有把上轮运行计作通过。已用同一隔离 Gradle user home 和全局队列重新验证。旧三个子代理句柄也已失效，新增只读增量复审继续审计全部入口、声明事实及各官方 tag 的 scope 门。
- 定向通过后的第一次扩大验证 `11710` 已退出 1（4m18s）：PSI **486/486**、前端 **215/215**、providers **78/78**；raw CFIR **235/238**，仍为既有普通 PSI 两种错误模式及 SyntaxOnly 跨 session 消费 3 项失败，各模块无跳过。原始 XML 保存于 `psi/build/cjmp-verification/20261107-before-owner-review-fixes/`。这次构建使用独立复审六项修复前的编译产物，不能用于宣称修复后的源码已通过。
- 独立复审实际核对 50 个官方 tag，非空 DefKind/ScopeKind 集合均为 31 项，无须新增版本门；第一版声明时序增量被拒绝六项。当前源码已按共享 owner 修正：secondary 保留其特有的预置 COMMON，nominal mismatch 消费最终属性；macro input 使用显式 scope；foreign 为每条声明克隆完整前缀；包头在同一 journal 中试探完整 modifiers 并按 PACKAGE 非空规则检查；破损 property 不执行 Check；primary 缺体依据检查后的有效属性。新增独立语义回归正在准备，修复后静态复审与最终实际验证未完成，不能将六项记作已验收。
- 中间构建 `71517` 已实际退出 1（20m53s）：PSI 500 项中 5 失败，raw CFIR 238 项中仍为既有 3 失败，前端 215 项中缓存测试 1 失败，providers 78/78；原始 XML 保存于 `psi/build/cjmp-verification/20261107-owner-intermediate/`。其中两项新回归错用缺体消息资源，已按公共诊断定义改为 `parsing.error.function.body.expected`；旧构造器回归已保留原场景并加入官方 secondary 预置 COMMON 的 mismatch。其余两项宏输入短路和缓存测试需要最后的源码重编译，不能把中间产物失败改记为通过。实际 `javap -constants` 确认当时产物仍为 MacroParser27/sourceStub230，与最终源码不同。
- 第六项修复后的源码版本曾为 MacroParser28/sourceStub231/codec4，owner 回归新增 14 项，检查整个诊断多重集、输入范围、事件列表及不同编译模式，未删除或过滤上述负例。已补齐 known 缺表/空表的空属性结果与 UNKNOWN_SCOPE 的直接属性结果区别，foreign 前缀保存精确关键字范围。
- 随后的独立复审确认原六项主要路径纠正，但仍拒绝五个边界：ENUM_CONSTRUCTOR 被 ENUM_BODY 覆盖、内建注解包头漏检、foreign 禁体读取入口布尔值、非法多 modifiers extend 残留角色、保留角色的 extend 泛型诊断被接受门截断。当前源码继续修正共享路径：nominal body 明确设置原生 statementScope，角色检查读取该输入；注解采集事实及 unexpected-annotation reporter 由包头/getter/setter共用，包头接收完整前缀并报告首个非法注解；已删除 parseFunction 的 isForeign 参数，禁体规则读取有效属性；非法 extend 清空属性，generic 检查消费实际角色。这些变更尚未完成最终实际验证及后置复审，不计作整项闭环。
- 当前源码版本为 **MacroParser29/sourceStub232/codec4**，真实构造缓存回归比较旧版本28。`CjmpDeclarationRoleScopeBoundaryTest.kt` 的新边界回归正在由独立测试编写子代理准备，当前不计为执行过或通过。
- unified exec **`41742`** 仍在运行，续接前最后观察到 `:cfir:raw-cfir:light-tree2cfir:test`，其中既有普通 PSI 两种错误模式及 SyntaxOnly 跨 session 3 项再次失败；该构建启动后又发生上述五项源码修改，产物不能证明当前版本29的验收。必须先读取同一会话至终态、归档结果，再对最终源码和新增测试重新运行定向/全量验证，核对 javap 常量与 source/test 代次。观察超时不能作为重启理由。本轮已核验结果仍以67项定向、此前486/215/78全量和raw的既有3失败为边界。
- 完整父子区域槽位、collapse/rollback 子树、真实 AST 提交与幂等合并、package 载体统一发布、stub 遍历后的最终快照、PSI/stub 跨 session 身份与诊断消费仍未实现闭环。普通 PSI 两个错误模式及 SyntaxOnly 跨会话消费的既有 3 个失败本轮中间构建仍复现，最新版本29的完整复验待完成，不宣称解决。E9 全矩阵、其他原条目未验收部分和 P0/P10 继续保留。

## 2026-11-06 文件解析状态纳入根 journal

- 新增真实 `CangJieParsing.parseFile()` 回归，先在 freeze 前解析再撤销外层 marker：修复前 common/specific 角色均残留；由另一 token stream 创建的 parser 还会继承前一根的角色，三项回归均失败。进一步检查完整 seed，发现源码包前缀不随回滚恢复，且截断子 parser 更新模块后父 parser 仍持有旧值，另外两项回归也失败。
- 文件状态由现有 `MacroParsingJournal` 唯一持有：`CjParserFileState` 保存恒定 sourceKind/cjmpContext 输入和模块前缀、角色、首个错误、quote 深度；状态修改使用同一 `Change.FileState` 和 checkpoint。已删除 parser 内独立可变状态及其共享构造参数，同一 stream 的 parser 按 builder 共享 journal，独立根安装自己的输入。完整 seed 只能在语法登记前安装，输入变化须使用独立根。
- quote 退出恢复保存的入口深度，避免外层 rollback 已还原深度后再次递减。官方 v1.1.3 `CheckCJMPModifiers` 的 specific 先提交、随后 common 检查失败时保留部分角色写入的规则不变；新增回归同时检查该部分写入、首个错误以及显式 rollback 后的恢复。
- Kotlin/实际 SDK 的前置对位确认 marker 只恢复 token/production，不自动恢复任意 parser 字段；journal 负责仓颉新增的事务责任，不能把它称作 Kotlin 原样实现。SDK 当前 jar 为 253.29346.379，代理使用字节码和行号核对，公开源码对照是 253.29346.240。后置独立增量复审本轮遇到模型服务限流；主线程已直接核对最终状态写点、根输入约束及完整测试结果，未将限流视为接受结论。
- 第一版角色状态迁移的三个类定向测试 41/41 通过。纳入模块前缀后的 `DeclarationRoleCheckJournalTest` 12/12、完整 PSI 462/462 通过，无失败或跳过；完整 raw CFIR 为 238 项中 235 通过、3 失败，仍为普通 PSI 两种错误模式和 SyntaxOnly PSI 跨会话消费。common/specific 切片 254 通过、118 跳过，与上轮 372 个 testcase-key 比较无回归、新增或移除；台账保存于 `20261106-parser-file-state-common-specific`。本轮 LL caller-first 17/17、implicit-common 9/9 通过。
- 首次完整前端 215 项中两项失败：条件编译测试将 SyntaxOnly 解析且已发送诊断的树交给不同 session 语境，真实 SDK 测试读取父进程中已经不存在的 `CANGJIE_HOME` 临时目录。测试现按真实 session 语境配置 PSI/LightTree 解析，保留原裁剪与 metadata 发布断言；实际 1.1.3 SDK 的 std 宏 CJO/DLL 路径已核对。宏 parser 算法版本升至 26，真实构造 cache key 回归检查当前版本和旧 25 的 hash 区别；最终完整前端 215/215、providers 78/78 通过，无跳过。
- 上述后续复验曾收到 Gradle stop 指令，daemon 日志明确记录正常退出；不能把它当作源码编译失败或测试通过。现用本工作树 `.gradle/cjmp-user-home` 隔离 daemon 注册目录，缓存和 wrapper 复用用户既有目录；命令仅为本次构建设置实际 SDK 环境。最终复验 unified exec session `88666` 已退出 0，`BUILD SUCCESSFUL`，耗时 7m09s。后续构建可沿用该隔离 user home，避免共享 daemon 被其他工作树的 stop 操作终止。
- 该变更完成父子区域协议的状态撤销前置不变量，尚未替换父文件 Unknown 槽位，也未完成 PSI/stub 跨语境的声明身份及诊断事务消费。原 70 项口径仍估算为 **91.22%**，剩余 **8.78%**；E9 完整矩阵、P0 历史版本及 P10 全量验收继续开放，不能据上述定向或 PSI 全量结果增加整项分值。

## 2026-11-06 本会话续接与 E9 约束源码编码

- 续接“继续 CJMP 框架实现”，实际工作树仍为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`，未改动根仓库的另一组实现。本会话已配置每 10 分钟继续工作，并在每轮结束报告整体实现进度。
- 按原 70 项等权及既有项内拆分，整体实现估算仍为 **91.22%**，剩余 **8.78%**；本轮不将 E9 的一个编码边界当作整项完成。P0 历史版本取证、P10 全量台账比较及最终复审仍未验收。
- 官方 `v1.1.3` 的 `Lexer.cpp`、`ParserUtils.cpp`、`Identifier.h` 和 `ASTMangler.cpp` 区分语义 NFC 名称与源码范围：声明名称编码使用 NFC 后的 UTF-8 长度，类型引用与 `where` 左侧使用原始拼写长度和 NFC 内容，反引号不计入名称范围。本轮将约束左侧从已归一化的 `parameterName` 改为真实 `constraint.source`，与普通类型引用共用源码段编码；两条树路径由同一实现消费。
- cjc 1.1.3 实测三处 `common extend<é> Int64 where é/é/反引号é`：各产生一条 `sema_extend_generic_must_be_used`，仅第三个 private 函数产生重复诊断。源码与原始 JSON 在 `.workbuddy/tmp/cjmp_probe113/review-20261106/`。新增 `commonSpecificExtensionUnicodeConstraintSpelling.cj` 在修复前 PSI 和 LightTree 均额外判重第二项，其他期望一致；该反例能观察到编码差异，既有合法泛型目标无诊断用例不能替代它。
- 新增 `unicodeNfcPreservesCompatibilityNames.cj`，以独立类和调用结果类型区分 `ﬀ`/`ff` 及全角字母/反引号关键字；官方 cjc 1.1.3 编译退出码 0，无诊断。该正控防止将 NFC 错用为 NFKC。
- 修改前重新核验已有 Unicode 六个 fixture：PSI 与 LightTree 各 6/6 通过，禁用 alias 入口 6 项跳过；基础名称 1/1、词法 4/4 通过。文件角色定向复验仍为 21 项中 18 通过、3 失败，分别是普通 PSI 两种错误模式及 SyntaxOnly PSI 跨会话消费，不能因此次 E9 修复而视作解决。
- 修改后的 common/specific 完整切片 372 项中 254 通过、118 跳过、0 失败；PSI 与 LightTree 分别 124/124 通过。新约束拼写及 NFC/NFKC 对照均已纳入三个生成入口。完整 common 76/76、PSI 453/453、两阶段编译 91/91 通过，无跳过。CFIR 本轮切片台账和原始 XML 已保存至 `cfir/analysis-tests/build/ffi-annotation-verification/20261106-e9-unicode-common-specific`，该切片不代表 P10 全量或 v10 台账比较完成。Kotlin 映射与测试编写子代理遇到模型服务限流，主线程已直接读取 Kotlin 名称/PSI/raw builder 和 redeclaration presenter 对位、官方源码及文档，并完成测试。后续独立 Kotlin/官方语义增量审查已 ACCEPT，确认既有 helper 归属、共享引用编码和两个 fixture；该接受只覆盖本轮增量，不扩大到 E9 或原 70 项。
- 文档聚合校验最初报告 18 项：模块目录漏列三个实际模块、两个 CJD 锚点失效、两份交接的路径/代码围栏格式，以及 13 项独立 IDE 项目文档缺失。已核对 `settings.gradle.kts` 与模块源码，补齐目录；修正锚点并统一交接代码围栏。复验仅剩 13 项独立项目文档缺失，聚合命令退出码仍为 1。`intellij-ide/` 与 `deveco/` 被主仓 `.gitignore` 排除，根工作区虽有这两个独立项目，本实施工作树没有它们；此次未降低文档门槛，P10 文档聚合验收仍开放。
- 官方原始标识符仍检查 XID 字符，单独下划线及非法起始/续字符不可据反引号放宽为合法名称。`ScanBackquotedIdentifier` 另有由点、连字符或空格分隔的 package identifier 分支，不能将所有反引号 token 直接缩成普通标识符正则。现有 lexer 的宽泛反引号规则及完整诊断恢复尚待处理；E9 完整编码矩阵和 PSI 角色事务协议继续开放。

## 2026-11-05 当前工作树复核

- 原 70 项等权、项内比例的既有口径重新计算仍为 `(57 + 2/3 + 1/2 + 6/7 + 2/3 + 1/2 + 2/3 + 1/2 + 1/2 + 2/3 + 1/3 + 1/2 + 1/2) / 70 = 91.22%`。这是基于下节所列 57 项历史闭环和 12 项部分计分的估算，不是本轮对全部条目的重新验收；P0 和 P10 的最终门禁不包含在分母内，尚未完成。
- PSI annotation fragment 改为复用用户类型的语法节点转换，限定名各段的 NFC 名称与原始源码范围分别保留；cjc 1.1.3 对带注释、反引号和分解字符的限定名仅报告宏包未定义。新增 fragment 回归验证限定段和 callee 位置，连同既有注解回归通过。普通 annotation 的更多错误恢复及 LightTree 等价范围仍需审计。
- 构造器和默认实现测试原先把 SyntaxOnly 解析结果送入不同的 compilation session，或在 NONE 模式下期待 common/specific 声明有效；现按所属模式提供相同 session 和 parser 语境，并分别验证 common、specific 文件。原有字段、函数、容器及历史版本断言均保留。惰性体测试按真实源码体断言 `CfirLazyBlock`，无体声明仍断言空。相关七个测试类合计 30/30 通过，包括 specific class/struct 的隐式构造器时机及新增 annotation fragment 测试。
- 完整 `:cfir:raw-cfir:light-tree2cfir:test` 复跑 235 项，230 项通过、5 项失败；剩余为 PSI 文件角色跨 session 消费 3 项，以及 PSI/LightTree 宏 extend 前缀角色检查各 1 项。这些失败与其余未覆盖场景使 E6、E7、E9 和 P0–P10 总验收仍不能计为完整闭环；本轮无新增原 70 项整项分值。
- 在上述源码和测试变更后，`:compiler:frontend:test --tests '*CjmpTwoPhaseCompilationTest*'` 复跑 91/91 通过、无跳过。该结果覆盖现有两阶段测试，不替代角色快照跨 session 完整性、宏错误恢复和其他历史版本的最终验收。
- 扩大执行 `:cfir:analysis-tests:test --tests '*CommonSpecific*'`：366 项中 250 通过、116 跳过、0 失败；本次排除了测试生成任务，使用工作树现有生成入口，已核对近期 E9 fixtures 均被列入。该切片覆盖 common/specific 诊断，不替代全诊断套件，也不改变未闭环条目的计分。
- 复验此前因测试源码 `renderMessage` 编译错误阻断的 LL 路径：当前工作树测试源码已能编译，`CfirCjmpCallerFirstDiagnosticsTest` 17/17 和 `CfirCjmpImplicitCommonSignatureTest` 9/9 通过，无跳过。本次排除测试生成任务，仅运行这两个已有测试类；E8 的完整 LL/CJO、跨版本及生产全图验收仍开放，故不增加总分。
- E8 的 CJO 两阶段定向复验：本仓 common CJO 写出后，等价外层/成员约束和 specific 新增约束两项测试均通过；每项覆盖 PSI 和 LightTree，新增约束仍报告 `CFIR_GENERIC_CONSTRAINT_NOT_LOOSER`。结合已有 LL 首次请求测试可确认这些 1.1.3 场景；该 CJO 由本仓写出，不能替代官方 CJO 输入或历史版本矩阵，因此 E8 保持部分计分。
- 官方 CJO 对照：使用 cjc 1.1.3 编译 `e8-official-common.cj` 生成 `e8_official_constraints.cjo`（SHA-256 `D91BF3F8001958350166FE765CF6E9BE33B870A0466F7578BF7B46A7925A6B63`），本仓以该文件为 common 输入的临时两阶段探针在 PSI 和 LightTree 下均接受等价约束、拒绝新增约束并报告 `CFIR_GENERIC_CONSTRAINT_NOT_LOOSER`；临时测试已移除，源码和官方产物保留在本线程的 visualization 目录。官方 cjc 使用该 CJO 与对应 CHIR 编译等价约束时退出码 0（1 条 unused 警告），新增约束时报告 `sema_generic_constraint_not_looser`（另因探针无 main 报缺入口）。此结果覆盖 1.1.3 的具体正反例，不替代历史版本或全部 CJO 形态验收，E8 仍为部分计分。
- 当前工作树完整 raw CFIR 套件复跑 238 项、235 项通过、3 项失败，均为 PSI 文件角色消费。源码及独立审计确认同语境下普通声明也尚未消费 parser 附着在关键字上的拒绝事实；跨语境时完整文件 LightTree 可重解析，但现有 LL 依赖原 PSI 身份，不能按偏移把新树结果贴回原声明。尚需实现并验证同代身份绑定、跨解析对应与诊断所有权，不能将缺失事件解释为接受；本轮没有新增完整计分项。
- 宏 LightTree 解析结果现保留同次输入 seed、原始文本和诊断所有权；缓冲解析通过原子的一次领取入口同时交付树与诊断。生产前端已在该入口内先检查诊断，再使用同一解析代次构造 raw CFIR。PSI 宏解析相关测试 52/52 通过，生产宏解析成功、语法失败、文件角色与来源场景 5/5 通过；完整 raw CFIR 套件复跑仍为 235 项、5 项失败。独立静态复审未发现本次生产迁移的直接诊断或 source 回退；一次领取不保证回调内部副作用回滚，也尚未把旧事务跨 session 重解析和诊断替换接入直接 raw builder，因此上述 5 项仍开放，不新增原计划计分。
- 惰性函数体身份补充：实际展开后，局部声明的事件不能以对象身份归属于旧文件快照；对含未知区域的快照重放时，后续声明结果保持 `UNKNOWN`。`CjmpDeclarationRoleParsingTest` 12/12 通过。该结果确认不能依据局部展开或相同偏移将快照升级为完整事务；文档提交后的局部重解析、stub 绑定和跨 session 消费仍未完成，不增加 70 项分值。
- 新增真实文档提交的同文本恢复探针：第一次 `commitDocument` 后读取 PSI 即抛出 IntelliJ `file text mismatch`，记录显示文档长度 31、AST 根长度 28；因此尚未到达第二次提交或旧事件身份断言。需要先确认测试环境的文档提交服务与 CangJie 增量解析链路，不能把此失败直接归因于快照，也不能据此声称 ABA 已验证。该探针当前失败，原 70 项计分不变。
- 已核实 `CjPlatformLiteFixture` 的文档提交器是 mock，不能以该失败判断真实 IDE 提交。探针改为项目既有的 `BlockSupportImpl.reparse` + `DiffLog` 实际 AST 更新路径：源码 A→B→A 后，新建 stub 不会认领最初事务的角色事件；快照若无法证明有效则允许缺失。`CjmpRoleFileStubTimingTest` 19/19 通过。此验证不覆盖真实 IDE 的 Document commit，也不证明跨 session 角色消费已完成；整体估算不变。
- A→B→A SDK 重解析探针进一步验证：恢复后的实际声明关键字不能从原始快照取得事件；若新 stub 提供绑定，其事件必须属于新快照。新增断言的定向测试通过；该用例允许新快照或绑定缺失，因此不证明重建覆盖完整，也不代表真实 Document commit 已验证。
- 缓冲宏片段事务新增显式目标编译语境和入口角色的重解析操作：保留原始文本及其他 seed 字段，消费旧事务并仅返回新代诊断。拒绝→接受及未检查→拒绝的定向回归通过，`CjmpMacroDeclarationRoleParsingTest` 11/11 通过；当前生产入口尚未为旧片段提供经过证明的目标入口角色，也未接入该重解析操作，因此此前 5 项跨 session 失败尚不能计为解决，整体计分不变。
- 宏缓冲事务的语境等价比较现在以 parser 实际恢复的 `seed.fileRole` 为准，并完整比较其余 compilation 字段；仅默认初始角色字段不同而实际入口相同时保留原解析代次和诊断。新增回归验证原 seed 身份得以保留，角色解析测试类 12/12 通过。此修正不改变跨 session 角色来源尚待证明的边界，不增加原计划总分。
- 目标语境和显式入口角色现在必须一致；不一致时在消费旧事务前拒绝，调用方可修正输入。定向测试验证错误输入不会消耗事务。源码追踪显示宏 registry 的 `fileFacts.cjmpRole` 是按文件身份累积的 parser 快照，且语法失败也可能更新它；其来源不能仅凭字段值升级为完整、权威的宿主角色。直接 raw builder 的跨 session 接入仍需显式证明角色来源和诊断代次，不改变整体估算。
- LightTree 文件构建入口新增完整缓冲宏片段消费：调用方显式传入目标入口角色，语境不一致时重解析并只返回最终代诊断，语法错误不构造 payload；普通宏的前端生产路径已使用该入口。跨语境拒绝及重复消费定向回归 1/1、前端已有解析和文件事务回归 2/2 通过，静态复审未发现直接回退。当前调用方的角色来源仍需完整性证明，PSI 旧片段和旧直接 raw builder 路径尚未接入，不能据此关闭原有 5 项失败或增加总分。
- LightTree 底层宏构建已增加 session 语境一致性约束，并将跨语境输入导向前述事务入口；相应测试改为检查直接误用会被拒绝。当前轮验证未完成：Gradle 测试生成器使用的 JDK 25 子进程反复退出码 1，排除生成器后测试执行器也在运行测试前退出码 1；限制子进程堆后仍失败。尚无足够证据确定具体原因，不能把这批改动或原有失败计作通过。需在 JVM 执行环境恢复后重跑定向、前端和完整 raw 回归。
- 后续以独立 JDK 21 Gradle 进程重验：LightTree 两项事务边界回归、前端两项宏解析回归通过，生成器也完成；完整 raw CFIR 套件为 236 项中 232 项通过、4 项失败。剩余均在 PSI：普通文件角色 3 项、宏前缀角色 1 项。减少的一项是 LightTree 直接误用旧语境现在明确拒绝，跨语境正确消费走已测试的缓冲事务入口；不能称作旧 PSI 路径已修复。JDK 25 Gradle 子进程退出的具体原因仍未查明；本轮无新计划条目完整闭环，总体估算不变。
- PSI 宏片段直接构建也加入目标语境校验；SyntaxOnly 旧片段现在明确拒绝，尚未实现 PSI 跨语境事务重解析。进一步对照 `CangJieParsing.restoreSeed` 确认 parser 入口角色取自 `seed.fileRole`，不一定等于原 compilation context 的默认初始值；两条 raw 路径按实际恢复的入口角色比较其余完整语境。非空入口角色及原有宏前缀矩阵 `CjmpMacroExtendPrefixRawCfirTest` 13/13 通过；这不解决普通 PSI 文件角色的 3 项失败，原计划总体估算不变。

## 2026-11-04 当前工作树进度重算

按原计划 70 项等权、项内子要求等权计算，当前**保守实现进度估算为 91.22%**，待完成或待验收 **8.78%**：`(57 + 2/3 + 1/2 + 6/7 + 2/3 + 1/2 + 2/3 + 1/2 + 1/2 + 2/3 + 1/3 + 1/2 + 1/2) / 70 × 100`。原历史表只保存分母，未逐一固定以下各分数对应的子项边界；E6–E9、E12、G1、G3、G5 的子项定义是基于当前证据明确的新保守拆分，并非历史已确认计分。如果严格沿用历史上这些项均记 0 的规则，仅更新 G4 与保守下调 D5，则为 **85.27%**。这是实现子项进度，不是 P0–P10 总验收通过率，也不是全部测试的通过率。

57 项计为整项完成：A1–A3、B1、C1/C2/C5、D1–D4/D6–D9、E1–E5/E10/E11/E13/E14、F1–F3/F5–F8、G2/G4/G6–G9、H1–H5/H7–H14、I1–I6、J1。除本轮重新核对的 G4 外，这些项采用历史闭环证据加当前源码抽查；并未对 57 项逐项重新运行全部测试，因此是可追溯的工作树估算，不是全面复验结论。G4 的直接 regular/friend 和传递 refinement 依赖接线已核对，真实源码依赖测试近期 4/4 通过，按原项 1/1 计入。

12 项保守按部分计分：

| 条目 | 分数 | 已计入与未计入的依据 |
|---|---:|---|
| C4 | 2/3 | actualizing scope 和 tower 接入；散落遮蔽规则统一仍开放。 |
| D5 | 2/3 | 声明级 override 及删除旧专用开关已核对；private extend 对所有消费方的完整回归尚未验收。 |
| E6 | 1/2 | 共享默认实现判据和 CJO 属性已实现；源码/宏/历史版本完整一致性仍待验收。 |
| E7 | 2/3 | 注解版本分类和通用检查器职责已落实；全版本及全部目标验收未完成。文件角色重放是另一项未完成工作，不把它算成此注解条目的验收。 |
| E8 | 1/2 | 外层映射已接入，PSI/LightTree 等价与更严格约束回归通过；完整 LL/CJO 和跨版本验收未完成。 |
| E9 | 1/2 | extend 目标类型等价判定已实现；官方 raw mangling 的所有类型、异常语法和版本未逐项验收。 |
| E12 | 2/3 | 共享 checker 和 MPP 分组已实现，定向测试通过；生产全图调度与 LL 端到端尚未完整验收。 |
| F4 | 1/2 | 模块身份比较已实现；精确版本和 first-wave/DAG 边界仍待验收。 |
| G1 | 1/3 | 生产 LL session 的模式和模块图注册已核对；统一指令/golden 与所有入口端到端仍待验收。 |
| G3 | 1/2 | standalone/LSP 已优先查文件真实归属；多候选消歧与完整生产场景未验收。 |
| G5 | 1/2 | 构造器按声明路径取得 owner，已删除 ClassId 反查；重声明及主构造器定向回归通过。共享类型语境的嵌套作用域、extend 错误 `This` 和全量验收仍未完成。 |
| H6 | 6/7 | 保留既有口径；用户排除的 CHIR/后端剩余项不按完成计分。 |

C3 暂按 0 计：虽已有候选收集改进，但官方候选组和泛型过滤的统一边界未验收，这不表示该条目没有实现。文件角色跨 session 重放目前仍有 3 个 PSI 定向失败，不能因辅助接口和 stub 回归通过而宣布完成。P0 官方历史版本取证、P10 全量回归与最终审查均未完成，不包含在上述 70 项实现分母中。

重算期间新增的文档变更回归发现旧角色快照可进入新建 stub；文件 stub 创建时已校验文本指纹，不一致或缺少指纹时不发布角色快照。`CjmpRoleFileStubTimingTest` 16/16 通过，覆盖该复现；真实 LL 读取事务和并发修改仍待验收，因此不据此增加分数。

## 最新完成度（2026-10-26）

H1 的隐式默认上界、FullId 对称引用键、标准库内建声明和 String/Object 往返四项已完成，序列化全量 149 项（5 项跳过）及两阶段编译 62 项均无失败；独立框架复审接受。C3 已补齐泛型实例化候选的官方语义与精确诊断 note 回归，但其余候选组边界仍开放，不新增分值。G8、G9 已于10月20日闭环。

H12 的模块路径优先级已收敛到 builder，新增行为测试及 CLI/LL 生产链回归均通过，独立框架复审接受。

H13 已按官方 Position 协议分别解析声明起止和名称位置，支持导入包的文件索引，同时保留原声明的二进制身份。序列化全量159项（5项跳过）及两阶段编译62项均无失败；独立静态审查接受。

E3 已在共享兼容性检查器按完整泛型映射比较有效直接超类型集合；源码 PSI/LightTree 和 CJO 路径均通过回归，独立框架审查接受。

E2 注解匹配与 CJO 字面量投影、E4 按作用域的 parser 修饰符冲突表、E11 property MUT 诊断和优先级已完成；官方语义与框架复审接受。E2 两阶段 PSI/LightTree、CJO 投影和 annotation FullId 回归通过；E4 PSI/LightTree 作用域矩阵和 alpha.66 primary-constructor 版本边界通过；E11 property 的诊断方向及 STATIC→MUT→visibility 顺序通过。

E5 已把 common `let` 构造器赋值并入表达式目标分类，覆盖显式/隐式字段访问、复合赋值、自增自减及 VArray 下标；定向 PSI 与普通入口通过，独立框架复审 ACCEPT。

按原70项等权、条目内子要求比例直接重算：`(57 + 2/3 + 1/2 + 6/7) / 70 × 100 = 84.3197278912%`，即 **84.32%**，剩余 **15.68%**；57项整项闭环、3项部分完成（C4、F4、H6）、10项尚无可计分子要求。历史百分比存在累计舍入误差，后续只从逐项状态直接重算，不累计已舍入的百分比。

H6 保留6/7，其CHIR/后端剩余工作按用户要求不继续实施，也不按完成处理。P0 官方历史alpha版本取证及P0–P10总体验收仍开放；下方逐项记录保留各自历史状态。

当前10项尚无可计分子要求为：C3（官方候选组边界与泛型实例化过滤统一）；E6–E9（HasDefault 统一、注解禁止集与版本分类、外层泛型约束映射、extend 结构化签名判重）；E12（共享 checker 抽象及 Common/Platform kind 调度）；G1、G3–G5（生产 LL 的 CJMP 模式/模块图、文件真实 owner、源码依赖 extend、LL/eager 类型解析配置统一）。C4、F4、H6 分别按 2/3、1/2、6/7 计部分完成。

## 2026-10-27 primary constructor 历史版本门补正

- 本地官方 tag 的 primary constructor 修饰符表在 alpha.34–alpha.65 和 beta.0–beta.1 允许 `common/platform`，alpha.66–alpha.70 与 beta.20 起不允许。角色修饰符版本门增加 `[beta.0, beta.20)`，保留原 `[alpha.34, alpha.66)`；未登记版本不作为已取证结论。
- `LanguageVersionSettingsTest` 30/30、`CjmpParsingContextTest` 1/1 通过；独立源码及框架审查 ACCEPT。该修正补强已计分的 E4，不另加进度分。
- 官方 `HasDefault` 的 primary 分支与修饰符目标表不是同一版本门；E6 的跨版本声明形状、CJO 属性事实及完整统一仍待核实。

## 2026-10-27 E6 common CJO 默认实现属性

- common CJO 声明的 `COMMON_WITH_DEFAULT` 真值和假值均由反序列化属性包提供；查询时不再根据已加载或后续变化的声明结构重算该位。specific 声明仍先按共享判据短路。
- `CjoDefaultValueMetadataTest` 经真实 CJO 写入与 CFIR 反序列化验证真假属性及声明列表变化，6/6 通过；独立官方语义审查 ACCEPT。
- 这只完成 E6 的二进制属性处理。源码声明类别投影、历史版本主构造器规则与完整验收仍开放，暂不增加总体分值。

### E6 源码默认位的后续取证

- 官方在解析完整声明时，以当时的直接成员设置 common 容器默认位；主构造器参数字段随后才在类型检查中反糖。源码查询不能从字段物化后的成员列表重新推导原始容器位。
- 官方 `HasDefault` 的主构造器体分支在已登记的 alpha.34–alpha.66 和 beta.0/1 存在，在 alpha.68–alpha.70、beta.20 及后续已核对版本不存在；此规则独立于主构造器角色修饰符版本门。
- 共享 parser 已保存声明内部的直接成员语法事实，但尚未向 CFIR 发布声明级不可变事实。后续需覆盖 PSI、LightTree、宏片段替换和 LL 重建，再由 matcher 与 CJO writer 消费同一事实；CJO 仍使用其反序列化属性位。
- `CfirFunction`、`CfirVariable` 和 `CfirClassLikeDeclaration` 的继承范围不能直接等同官方 AST 种类；主构造器、合成字段、pattern、参数和 type alias 必须保留真实来源。手工构造的源码版本测试不能代替字段物化前后的真实 raw 构建验证。
- 独立的主构造器默认实现版本门与 CFIR 叶声明类别投影已完成定向验证：`LanguageVersionSettingsTest` 30/30，`CfirCjmpSourceDefaultVersionTest` 2/2。独立增量审查未发现新回归；LAZY_BODIES 仍会丢失字段初始化器存在事实，须继续贯通 PSI/LightTree 的不可变声明事实及编译模式，覆盖 LL、宏替换和容器字段物化。本项不代表 E6 整体验收，也不增加总体分值。

### 2026-10-28 包级简单变量默认实现修正

- 复核发现普通包级变量和解构声明都使用 `CfirPatternVariable`；前一批按 CFIR 父类排除整个容器会误判带初值的普通变量。现统一识别无嵌套的单绑定，并由匹配及 CJO 写出共享其原始容器事实；解构模式不被当作普通变量。
- PSI 和 LightTree 的真实普通构建及未配对判定 2/2 通过；CJO 属性测试 7/7 通过，其中新增用例使用手工构造的 CFIR，尚不代表源码到 CJO 的完整端到端验证。独立增量复审未发现新回归。
- `LAZY_BODIES` 的字段和包级变量初始化器存在事实仍未保留；原有 lazy 回归当前失败，E6 继续开放，整体分值不变。

### 2026-10-28 惰性变量初始化器

- PSI 和 LightTree 在存在初始化器时保留 `CfirLazyExpression`，低层解析依该节点重建初值；惰性表达式保留可空 source，避免文件结构记录器访问 source 时异常。初始化依赖收集和 CJO 发布不会把尚未解析的初值当成缺失初值。
- PSI/LightTree 普通与惰性 raw 构建回归 5/5 通过；CJO 默认位与初始化依赖定向回归 18/18 通过。独立增量审查未发现已证实的问题。
- 低层测试的完整编译被工作树中独立的 `CfirSourceExtendDependenciesTest` 未解析引用阻断；仅在本次验证中排除该文件后，真实源码惰性重建与状态保留测试 3/3 通过。LightTree 函数体惰性路径和容器声明级默认事实仍待处理，E6 不计为完成。

### 2026-10-28 惰性函数体

- LightTree 对有体的函数形声明保留 `CfirLazyBlock`，无体仍为 null；文件元素记录器跳过不可读取 source 的惰性块，解析后再建立函数体内部映射。
- PSI/LightTree 普通与惰性函数体回归 6/6 通过，覆盖命名函数、次构造器、终结器、访问器、宏和 main 的有体或无体；低层真实源码的记录及 BODY_RESOLVE 回归 1/1 通过，该次低层测试仍临时排除另一个未完成测试文件。
- 独立审查确认当前生产 LightTree 使用 NORMAL，LL 使用 PSI；LightTree 惰性体直接接入现有 PSI-only 重建器的能力仍未实现。容器声明级不可变默认事实和 E6 总体验收仍开放，不增加整体分值。

### 2026-10-28 E6 容器事实生命周期核查

- 本地官方 `v1.1.3` 的 `ParseCJMPDecl.cpp:142–170` 在解析完成 common 容器时，根据当时的直接成员属性设置容器 `COMMON_WITH_DEFAULT`；无 common 成员时为真，enum constructor 不参与判定。主构造器参数字段之后才物化，不能影响该原始结果。
- 官方 `MacroExpansion.cpp:231–253,345–386` 直接替换宿主成员，不重新计算宿主默认属性；完整宏生成容器则按其自身重解析结果确定属性。宿主事实必须跨宏替换、字段物化及 LL 重建保持不变。
- 当前共享 parser 的 `CjmpNominalParseFacts` 和 `CjmpDirectMemberFacts` 是解析期临时对象，尚未发布。需要传递版本无关的直接成员语法事实并在 session 中结合主构造器版本门冻结为 CFIR 属性；PSI stub、增量重解析、LightTree 与宏片段都必须保持同一事实。此前按宏替换后成员重新计算宿主事实的设想与官方实现不符。
- 本轮仅完成官方源码与数据生命周期复核，尚未实现或验证该传递链；E6 保持开放。

### 2026-10-28 容器事实传递进展

- 解析事务冻结直接成员语法快照，并向 PSI、source stub、LightTree 和宏片段传递；raw 构建按 session 版本投影并保存 CFIR 容器默认事实，后续不再从变动后的成员图反推。common CJO 仍使用其已序列化属性。
- PSI 相关解析和 stub 定向测试 82/82、共享投影测试 2/2、raw 容器与宏归属及字段回归 21/21、CJO 定向测试 18/18 通过。独立静态复审未发现已证实的缺陷。
- CJO 序列化完整模块复验 163 项，5 项跳过，其余无失败。
- PSI 完整模块复验 394 项，0 失败、错误或跳过。
- 两阶段编译回归 90 项无失败：手工 CJO 中成员均有默认实现的 common 类补齐官方 `COMMON_WITH_DEFAULT`，避免无配对类被错误地作为合法输入；独立复核确认未标记默认位时官方要求配对。
- 前端宏构建回归 32/32 通过：新增 PSI/LightTree 下经真实 construction service 替换 common 宿主声明槽的测试，检查宿主默认事实不随替换变化；测试使用注入的声明 payload，尚未验证实际宏执行及展开 token 重解析。独立审查确认该范围和官方替换时序一致。
- 历史版本源码默认分类定向测试 2/2 通过；它不替代各历史版本的真实编译器探针。
- 核查发现解析器未在 primary constructor 中保存正文存在事实；现已记录，parser 定向回归通过，alpha.65 与 beta.1 的 PSI/LightTree 普通及惰性 raw 构建均通过，覆盖 class 与 struct。
- 扩展运行 `:cfir:resolve:test` 未通过：3 项调用类型推断测试触发测试桩 `getDataFlowAnalyzer` 异常，1 项 builtins 映射测试的异常断言未满足；这次失败不计作模块通过，尚未确认与本批改动的因果关系。
- 独立只读复核发现，上述异常分别来自现有调用解析测试桩与 builtin 测试期望；相关实现无本批差异，但尚未运行干净基线，不能排除间接影响。
- LL 惰性初始化和 caller-first 定向测试 18/18 通过；因工作树中独立测试未解析引用，执行时临时排除该测试文件。common/specific 定向回归 327 项、104 项跳过、其余无失败。容器事实主体已提交；真实宏执行和历史版本仍需完整验证，E6 及整体计划继续开放。

### 2026-10-29 源码 CJO 与历史修饰符复验

- 官方 cjc 1.1.3 成功编译带默认与无默认方法的 common interface；源码到 CJO 的 PSI/LightTree 双路径回归分别核验接口及其方法的 `COMMON_WITH_DEFAULT` 位，1/1 通过，独立语义复审接受。重新生成官方 common CJO 后通过 FlatBuffers 读取其两个接口位，分别为真和假，1/1 通过；官方第二阶段失败探针不能计作成功。
- 修复历史 `platform` 在 PSI stub 修饰符掩码中丢失的问题，stub 版本升至 224；序列化往返和掩码定向测试 2/2 通过。历史完整版本矩阵和宏进程端到端验证仍开放，E6 不计整项完成。

### 2026-10-29 E7 普通声明注解检查

- 删除没有官方依据的 `@EnsurePreparedToMock` 通用声明目标禁用检查，保留 common/specific 专项禁止规则及注解 lambda 的原有处理。官方 cjc 1.1.3 在正确 SDK 环境下编译普通函数和类上的该注解成功，独立复核同样成功；源码检索未发现此通用禁用规则。
- 普通模式与 common 专项注解 fixture 的 PSI/LightTree 定向测试通过，版本分类策略测试 6/6 通过；其中 WithoutAliasExpansion 的无 alias 用例按框架配置跳过。本项仅闭合该通用检查差异，E7 整体及版本矩阵仍待审计。
- 官方 cjc 1.1.3 复核：common `@CallingConv[C]` 同时报告调用约定目标错误与 CJMP 禁止注解错误，common `@EnsurePreparedToMock` 报 CJMP 禁止注解错误；新增双入口回归并经独立复核。
- 已对照本地 v1.1.3、v1.2.0-alpha.19/20 和 v1.3.0-alpha.02 注解分类源码，已实现的采样版本分类一致；缺少 alpha.01 tag，不能以此证明 alpha.02 是精确引入点。alpha.20 的混合声明门与旧版严格角色门不同，不能直接将旧 `modeAdmits` 连接至所有版本。
- 新增未提交的 raw CFIR 角色回归确认：1.1.3 错误模式的四种 PSI/LightTree 组合均已报告相应 parser 诊断，但 CFIR 仍保留被拒绝的角色，4/4 失败；alpha.20 两种单模式混合角色正控通过。官方 parser 在角色检查失败时不发布整组显式修饰符属性；后续须以可回滚的逐声明解析事实贯通 PSI/stub、LightTree 和宏片段，不能只在语义 checker 中按版本重算角色或保留其他错误修饰符。
- 将四种路径拆开复验后，除错误的 common/specific 状态外，四种情况下 `unsafe` 也均被错误保留；alpha.20 混合角色正控仍通过。回归尚为红色，不能提交为已修复。
- 已加入逐声明角色检查三态事实的解析事务存储，包含 rollback、collapse 半开区间和不可变 freeze；事务定向测试 2/2、既有名义事实解析回归 10/10 通过。该基础设施尚未接到声明解析、PSI/stub 或 raw CFIR，四项红例仍未修复。
- 工作树中继续接入顶层、成员、宏输入、scoped fragment、foreign 函数及主构造成员参数的语法锚点，并在 PSI token 和 LightTree 根上发布三态事实；当前相关解析回归 56/56 通过，代码尚未提交。stub-only 源码通常在 `SyntaxOnly` 解析，不能把 `NOT_CHECKED` 当成 session 中已接受；生产 LL 的 parser 上下文传递仍待贯通。raw CFIR 尚未消费该事实，四项错误角色回归仍为失败，E7 不计整项完成。
- LightTree 拒绝事实消费已在工作树试接：编译上下文一致时两项错误角色用例通过，但 PSI 两项仍失败；新增预解析 `SyntaxOnly` 树交给 common session 的用例也失败，证明 `NOT_CHECKED` 不能直接作为角色已接受。当前三态缺少 session 与文件先后状态，须贯通可重放的语法事件及 owner session；此次 10 项定向测试有 3 项失败，相关改动未提交。
- 已提取并提交共享文件角色状态转移，解析器接入同一模型；覆盖旧版 specific 优先、拒绝时保留已经产生的文件状态以及 alpha.20 混合模式。common 版本和状态定向测试 32/32、解析器及宏片段定向测试 84/84 通过；角色事件重放、PSI/stub 和 raw 消费仍未闭环。

## 2026-10-26 E5 common let 构造器写入并入表达式目标分类

- `CfirCommonCtorImmutableAssignChecker` 已删除，规则由赋值合法性检查器统一承担；目标分类分离“构造器内 common let 不可写”与“当前引用形态使用哪种诊断”。未初始化字段的首次 `this.field = ...` 也返回通用不可变诊断；未限定引用使用 CJMP 专用诊断。
- 复合赋值和 `++/--` 共用同一目标分类。内建 VArray 单层下标会检查其 base，common let base 按引用形态诊断；嵌套下标/调用临时值不可写，普通重载下标仍由原语义链处理。struct/class、继承字段、带初始化器字段、common `var` 正控、构造器外写入和 static initializer 都有回归。
- 官方依据：本地 v1.1.3 `InitializationChecker.cpp:163–175,618–641,649–679,881–884`；普通赋值范围沿用仓内诊断范围策略和 Kotlin FIR 的 lvalue source 归属。
- 验证：`:cfir:checkers:compileKotlin` 成功；`CfirAnalysisDiagnostics2TestGenerated` 与 `CfirAnalysisDiagnostics2PsiTestGenerated` 的 E5 fixture 各 1/1 通过；WithoutAliasExpansion 入口因 fixture 无 alias 被配置跳过。独立框架复审 ACCEPT。未据此宣称完整 CFIR 模块 gate 通过。
- E5 从0/3闭环至3/3，总体按逐项直接重算为 **84.32%**（57项整项闭环、3项部分完成、10项尚无可计分子要求），剩余 **15.68%**。P0跨版本取证及P0–P10总体验收仍开放。

## 2026-10-26 E4 作用域化 parser 修饰符冲突表

- `CjmpModifierSyntaxRules` 按声明位置、声明种类和容器区分冲突表；顶层名义/变量/函数、class/interface/struct/enum/extend 函数与属性、class/struct 字段、主/次构造器分别使用有序冲突对。每个修饰符按官方顺序检查其所有冲突前序 token；不把 Kotlin 全局 modifier pair 规则误用于 Cangjie parser 作用域规则。
- parser 将 `const + role + let/var` 识别为 modifier 序列，使官方变量作用域表中的 CONST↔COMMON/SPECIFIC 行在 PSI 与 LightTree 中实际生效；单独 `const name` 仍按常量声明解析。
- 当时已验证 primary constructor 的旧 `common/platform` 角色在 `[v1.1.0-alpha.34, alpha.66)` 开启；beta.0/1 的独立区间见上方 2026-10-27 补正。原 token 身份保留用于历史拼写判定，`MAIN` 声明种类不再借助名称字符串判别。
- 验证：`:psi:test` 的 `CjmpDeclarationRulesParsingTest` 22/22、`ParameterDeclarationKeywordTest` 3/3、`ParameterModifierDiagnosticsParsingTest` 9/9 均通过；`:common:test --tests "*LanguageVersionSettingsTest"` 与 `:cfir:raw-cfir:raw-cfir-common:test --tests "*CjmpParsingContextTest"` 通过。PSI 和 LightTree 都覆盖作用域矩阵、const 字段与顶层变量双向冲突、冲突顺序及 primary alpha.65/66 边界；raw-CFIR 投影回归确认版本门传递。
- Kotlin/framework parity gate **ACCEPT**，官方语义复核确认 scope×declaration kind 冲突方向和 primary constructor alpha.66 边界。E4 从0/1闭环至1/1。该历史检查点按当时口径为 **82.89%**；随后 E5 闭环，当前数值见顶部最新完成度。

## 2026-10-26 C4 alpha.66 调用候选视图

- `CfirActualizingScope` 的延迟匹配路径改为读取共享 family aggregate 的有序候选求值结果，不再在 scope 中单独调用 `matchSignature`。`ACTUALIZATION_LOOKUP` 使用独立 group-cache key，不复用或污染 `IMPLICIT_TYPES` 后的 `FINAL` 快照；临时查询结果不发布到声明级最终属性。
- 回归覆盖 alpha.66 推断返回类型、显式返回类型不兼容以及参数名不同但调用 common 命名参数的 caller-first 解析。`:analysis:low-level-api-cfir:test --tests "*CfirCjmpCallerFirstDiagnosticsTest"` 通过，15/15，0 失败、错误或跳过。
- C4 其他消费者的散落遮蔽规则仍未统一删除，故仍计 2/3；本轮不增加 A1–J1 完成度。P0 跨版本取证及 P0–P10 总体验收仍开放。

## 2026-10-25 E2 注解比较与 CJO 投影、E11 property MUT

- `CfirCjmpLiteralConstant` 仅把字面量，以及官方 parser 会折叠的负整数字面量/负浮点字面量，投影成注解比较值；负号折叠遵守操作数非空且原值不以 `-` 开头的条件。字符串和 Rune 使用官方规范化值。v1.1.3 本地源码复核确认普通注解的 `SaveAnnotationArgs` 只写出 `LIT_CONST_EXPR`；`@Annotation` 元注解保留表达式参数，仓内 CJO producer 据 `AnnoKind.Annotation` 保持这一例外。
- diagnostics2 与两段式回归覆盖 common `@Tag[1 + 0]` 经 CJO 时省略该非字面量参数、specific `@Tag[1]` 因参数数量不同而失配；普通 CUSTOM 注解中的负整数按官方解析结果写成 `LitConstExpr("-1")`，负 RuneByte 作为非字面量省略。负数字面量和等值 Unicode 字符串/Rune 保持相等。两段式编译回归还断言 CUSTOM 注解写出指向导入 annotation constructor 的 FullId，并在重载入后保持相同注解身份。
- `@Annotation` 保持普通 `MATCH` 类别，参数遵照其 CJO 表达式序列化例外；nominal `C` modifier 独立进入兼容性比较。注解相关信息由 checkers 投影结构化载荷，英文文案及字面量格式由 `cfir:diagnostic-renderers` 渲染。
- 验证：`:resolution.common:compileKotlin :cfir:diagnostic-renderers:compileKotlin :cfir:checkers:compileKotlin :cfir:cfir-serialization:compileKotlin` 成功；`AbstractCjmpCheckerTest`、`CjmpAnnotationMatchingPolicyTest`、diagnostics2 PSI/普通入口用例通过；`:cfir:cfir-tree:test --tests "*CfirCjmpLiteralConstantTest"` 通过；`:compiler:frontend:test --tests "*CjmpTwoPhaseCompilationTest"` 的实际 XML 为 69/69。新增 E11 用例验证 MUT 差异的 common/specific 锚点和 STATIC→MUT→visibility 优先级。
- 独立官方语义与框架复审 **ACCEPT**：普通注解双向按 identity/参数比较；CJO 非字面量省略、负整数字面量投影和 annotation constructor FullId 符合官方协议；property MUT 诊断方向及优先级符合官方实现。E2 与 E11 整项闭环，提交 `aba9cc000`。按原70项直接重算为 **81.46%**，剩余 **18.54%**（55项闭环、3项部分、12项无可计分要求）。P0 跨版本取证及 P0–P10 总体验收仍开放。

本文按原始主计划 A1–J1 的70项记录整项闭环和可计分子要求。下方逐项表与最初汇总是2026-10-08的历史快照；
顶部“最新完成度”记录当前重算结果；下方按时间保留历史快照，不以历史的11.43%作为当前进度。
工作树为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie`。

## 2026-10-23 H13 跨包 CJO 源码位置闭环

- 对照本地官方 `ASTLoader.cpp:363–389` 与 `ASTWriter.cpp:1258–1273`，Position 的当前包使用 `pkgId=0`、一基文件索引；导入包使用一基 imports 索引和零基目标 allFiles 索引。该规则独立于 FullId，也不使用 FileInfo 的全局 fileID。
- 反序列化 context 通过真实 CjoManager 解析每个位置所属包；声明 begin、end、identifierPos 分别恢复自己的文件。声明 moduleData 和 CJO origin 保持原二进制归属；缺包、无效索引、UInt 溢出及无效行列不会生成虚假的源码锚点。
- 新增10项测试，包括真实 writer→磁盘 CjoManager→CfirDeclDeserializer 的集成路径。`gradlew-queue.bat --force-no-daemon :cfir:cfir-serialization:test :compiler:frontend:test --tests '*CjmpTwoPhaseCompilationTest'` 成功，序列化159项、0失败、0错误、5跳过；两阶段编译62/62通过。先前定向命令在测试执行前收到外部 daemon stop，本次重跑取得完整执行证据。
- 独立官方语义与框架静态 gate ACCEPT；H13由0/1闭环至1/1。P0与P0–P10总体验收仍开放。

## 2026-10-23 E3 超类型兼容性闭环

- `AbstractCjmpChecker` 从只比数量改为比较有效直接超类型集合，使用 counterpart 已发布的完整 common→specific 泛型映射；同数量不同接口、不同类型实参或超类不再被静默接受。顺序不参与比较，类型参数改名保持兼容。共享检查器负责比较，CFIR context 负责语言事实投影，诊断映射仍归 CFIR checker。
- context 复用统一父类型分类及 alias 展开，只保留接口和 class owner 的首个超类；按类型等价去重。官方 cjc 1.1.3 探针确认：未知或非法继承目标不参与集合，重复接口不额外制造 CJMP 差异，自继承只报继承错误，错误泛型实参数量仍可同时触发 CJMP 超类型差异。共享比较使用三态的一对一匹配，未决类型不等于匹配成功，也不能按排列顺序吞掉确定的不匹配。
- 现有 `cjmpSuperTypeMismatch.cj` 扩展13组场景，含原始场景共14组；官方两段式编译核验期望。新增真实 common CJO 写出再读回的两阶段测试，分别运行 PSI 和 LightTree。
- 验证：`AbstractCjmpCheckerTest` 10/10；目标 fixture 两个入口通过，WithoutAliasExpansion 按配置跳过；完整 CommonSpecific PSI/LightTree 194/194；完整 `CjmpTwoPhaseCompilationTest` 63/63。所有命令均经工作树 `gradlew-queue.bat` 执行，无失败或错误。
- 独立 Kotlin/官方语义 gate ACCEPT。E3由0/2闭环至2/2；E12 的 kind 驱动生产/LL 调度和 E2/E11 语义工作仍开放，不因本项重复加分。

## 2026-10-23 E12 后续工作取证

- 当前已有 `AbstractCjmpChecker` 和共享 matching/compatibility context，历史“没有共享 checker”的描述不能直接作为当前缺口。尚缺 Kotlin `MppCheckerKind`、checker registry/生成器/factory 的分类、前端每模块 Common 与叶 session 全源码 Platform 调度，以及 LL 的 all-kinds 入口；CJO common 二进制诊断必须保持独立的真实 source owner。
- 本次取证时另确认共享 checker 的 E2/E3/E11 缺口：nominal 注解被提前跳过、注解只单向比较且不比较实参；超类型只比数量；property MUT 的独立诊断、方向和修饰符检查顺序尚未对齐。其中 E3 已按上节闭环，E2/E11 仍开放。E8 当前已消费 family 外层泛型映射，实施时不得丢弃。后续按当前证据继续实施，不给尚未闭环的 E12 新增计分。

## 2026-10-24 E12 MPP checker 调度与 LL 组合 filter 回归

- checker registry 按 `MppCheckerKind` 分离 Common/Platform；frontend 对每个源码 owner 运行 Common 检查，再按 `CfirModuleData` 依赖图为每个终端 session 收集可达源码输出并执行 Platform 检查，不再假定整个 outputs 列表只有一个 `last()` 叶子。LL 跨模块诊断沿用声明 owner 的 Common context，并在 use-site leaf context 执行 Platform 检查。
- 修复 LL 将组合 `DiagnosticCheckerFilter` 直接传给 checker factory 时漏掉 `ErrorNodeDiagnosticCollectorComponent` 的问题：按 Default、Extra、Experimental 分别取结果并缓存。新增 unresolved-reference 回归，确认 Default+Extra、Default+Experimental、三类全开均保留与 Default-only 相同的 common 诊断。
- 新增多 HMPP 生产管线回归：普通 root 与子包源不属于最后一个命名 HMPP session，Platform `CONFLICT_WITH_SUB_PACKAGE` 在 PSI 和 LightTree 两种前端中都只报告一次。
- 新增 shared common overload 回归：跨 HMPP 图重复的冲突诊断只保留一次，同时保留 peer declaration note 和导航元素；LightTree related source identity 按文件路径/范围/类型归一化，CJO peer identity 保留完整二进制 source location 与 source element 身份。
- 验证：`CfirMppCheckerKindTest` 4/4；`CfirCjmpCallerFirstDiagnosticsTest` 13/13；CommonSpecific PSI 与 LightTree 合计 194/194；`CjmpTwoPhaseCompilationTest` 65/65。LL contextual route/filter 修复与 HMPP diagnostic dedup 的独立复审 ACCEPT。
- E12 的完整 kind 驱动生产/LL 调度及 E2/E11 兼容性语义仍未闭环；本批不更新 A1–J1/70 完成度，也不据局部测试宣称 P0–P10 已验收。

## 2026-10-22 H1 标准库声明与 FullId 引用键闭环

- CJO 写侧只发布显式泛型约束，无显式上界时不制造空 constraint；反序列化仍恢复默认 Any 上界。删除读写两端 `_CNat3AnyE` 硬编码捷径，真实缺包时不能伪造解析成功。
- 跨包 FullId 统一读取目标 CJO 原始 `exportId`，字段缺失时才读取其 `identifier`。源码声明图以逻辑 owner、规范化签名和泛型 binder 坐标发布对称键，保留已加载 CJO 的原始键；覆盖同名泛型/类、重载默认参数 helper、属性访问器和 F-bound。私有 extend 使用真实文件身份及同目标词法作用域次序，无关 extend 插入不改变键。
- std.core 的五种 BuiltInDecl 由 builtin provider 取得，并只在构建 std.core 时注入。类型、泛型、可见性及两字属性位与官方 CJO 语义对应；不伪造初始化检查 pass 状态。实际 SDK 的 String 为 struct、Object 为 class，FullId 使用各自原始导出键并完成类型反序列化往返。
- 验证：`:cfir:cfir-serialization:test` 149项、0失败、0错误、5跳过；`:compiler:frontend:test --tests "*CjmpTwoPhaseCompilationTest"` 62项全部通过。新增九项声明键 metadata 图测试均经过 CJO 写读和 key→精确声明索引校验，三段真实源码编译另验证外部 ClassDecl T 没有误指同名泛型 T。
- 独立 Kotlin/官方语义复审 ACCEPT。原H1四项按允许的“读写对称键协议”闭环，不声称实现官方 native ABI mangling，也不声称可替代全部预编译 SDK。H1从0/4更新为4/4；P0及P0–P10总体验收仍开放。

## 2026-10-22 H12 模块路径优先级归属 builder

- CLI 依赖 builder 与 Kotlin 同一接缝稳定排列 depends-on、regular 角色；common CJO 同时出现于普通 classpath 时由 depends-on 拥有，同角色保留登记顺序。既有单 regular 的 TakeAll 仍在显式过滤器之后追加，精确 CJO 路径语义保持不变。
- 多模块 provider 删除每次查询中的 partition/拼接，只按构建方给定顺序匹配。LL 构建方已有 common-part、其他 depends-on、regular 的顺序，不新增读时重排。
- 新增五项真实 builder/provider 行为测试，覆盖重叠路径、登记顺序、默认 regular、显式路径隔离及未知/null 路径；与完整两阶段编译测试合计67/67通过。LL 生产 `CfirCjmpLlBinaryModuleGraphTest` 1/1通过，验证common CJO精确归属、普通库归属及无主路径不被接纳。
- 独立框架与测试复审 ACCEPT，H12从0/2闭环至2/2。直接按原70项比例计算为75.75%，剩余24.25%；P0和P0–P10总体验收仍开放。

## 2026-10-20 G8 覆写关系访问顺序复核

- 当前 `AbstractOverriddenDeclarationProviderTest` 先访问 `allOverriddenSymbols`，再访问 `directlyOverriddenSymbols`；`git show 109f2b5a3` 证明该顺序从测试引入时即与计划所列目标顺序一致。旧逐项表误将当前代码记为 direct-first。
- 经 `gradlew-queue.bat` 执行 `:analysis:analysis-api-cfir:test` 的 `functionChain`、`propertyChain`、`substitutionFunction` 三项回归，全部通过。过程中编译发现 LL family aggregate 缺少 `CfirCjmpStructureSnapshot` 导入，补齐后同一测试命令成功。
- G8 按原两项验收闭环；总分由 70.76% 更新为 72.19%，即 48 项整项闭环、4 项部分计分、18 项尚无可计分子要求，剩余 27.81%。P0 跨版本取证与 P0–P10 总体验收仍开放。

## 2026-10-20 G9 LL 包文件枚举契约

- `LLCfirProvider.getCfirFilesByPackage` 改用声明 provider 的 `getPackageFiles(fqName)`，不再借用“参与 facade 的文件”接口；精确包语义、结果去重和同一模块缓存构造 CFIR 保持一致。
- `gradlew-queue.bat :analysis:low-level-api-cfir:test --tests "*SourceFileBasedCangJieDeclarationProviderTestGenerated"` 通过。
- G9 从 1/2 闭环为 2/2。按原70项口径增加半项分值，总体 **72.90%**（49 项整项闭环、3 项部分计分、18 项尚无可计分子要求），剩余 **27.10%**；P0 跨版本取证与 P0–P10 总体验收仍开放。

## 2026-10-20 C3 合并成员组级冲突收口进展

- 类与 extend 冲突收集现消费逻辑合并成员视图；common 角色由显式成员标记或真实物理 owner 决定，specific 组过滤只由成员自身显式 `specific` 标记触发。primary constructor 不被 owner 角色误判为 common，仍保留在真实冲突检查中。
- 删除 `CfirCommonSpecificChecker` 中按 common/specific owner 成对扫描的专用冲突补丁。新增 `cjmpSpecificGroupFiltersCommonOverloads.cj`，验证 specific 组过滤候选时普通调用仍可解析 common-only overload；扩展已有类/extend、property/var 与跨文件诊断锚点回归。
- 验证：CommonSpecific PSI 与普通入口合计 194 项通过；CJO common 属性主诊断锚点和函数/property peer note 两项通过；C3 指定冲突/构造器用例通过。独立框架复审 ACCEPT。
- C3 仍未整体验收：其余官方候选组边界以及泛型实例化路径与该组级规则的完整统一尚未闭环。故不改变70项计分；P0 跨版本取证和 P0–P10 总体验收仍开放。

## 2026-10-22 C3 源码与 CJO 构造器冲突签名一致性

- 完整两阶段编译回归发现：源码构造器为函数体保留本类 dispatch receiver，CJO 构造器则没有该接收者；通用成员签名比较错误地据此认定两者不同，漏报 specific 次构造器与 common 主构造器的同签名冲突。
- 共享冲突签名比较对双方构造器先核对所属 `classId`，继续比较 static、泛型和参数类型，不再比较函数体 receiver；普通成员函数仍比较 receiver。依据为官方 `PreCheckFuncRedefinitionWithSameSignature` 和 Kotlin `FirRedeclarationPresenter` 的构造器签名分支。
- `CjmpTwoPhaseCompilationTest` 完整类 62/62 通过，包含原构造器冲突及 peer-note 定位回归；独立框架复审 ACCEPT。C3 其余候选组边界和泛型实例化过滤统一仍开放，本次不新增70项分值。

## 2026-10-26 C3 泛型实例化候选组的官方语义与 note 回归

- 官方 cjc 1.1.3 两阶段探针区分了声明级组过滤和泛型实例化候选：已配对的 common `f(T)`/specific `f(U)` 从候选中排除，但未配对的 common 同名 overload 仍会参与实例化诊断；若 specific 同名成员没有 accepted binding，common `f(T)` 与 specific `f(Marker)` 会一起成为诊断候选，普通 `f(Bool)` 不会因名字相同而被加入。nominal 和 extend 均有探针，源码及输出保存在 `.workbuddy/tmp/cjmp_probe113/review-20261026/`。
- `CfirGenericInstantiationChecker` 的成员过滤继续消费 family snapshot 的 accepted counterpart identity；构造器候选先剥离 substitution override 再与快照原始 symbol 比较；paired common extend owner 也统一从同一 snapshot 读取，不再单独查询 specific declaration 的即时 match result。该归一化遵循 Kotlin `FirClassSubstitutionScope` 的 substituted constructor 与原始 symbol 身份协议。
- `CjmpTwoPhaseCompilationTest` 新增六项两阶段回归：matched nominal/extend、unmatched nominal/extend 的 related-information 候选与 CJO/PSI 锚点、继承成员组过滤及 substitution constructor 过滤；定向结果 6/6。官方 cjc 1.1.3 constructor 命令为 `cjc specific.cj common/cjmp_constructor_candidates_20261026.chir --experimental --common-part-cjo=common/cjmp_constructor_candidates_20261026.cjo --output-type=dylib --output-dir=specific-rerun -o probe.dll --diagnostic-format=json`；退出码 1，唯一错误为 `sema_generic_instantiation_causes_ambiguous_functions`，主位置 `specific.cj:7:38`，候选 note 精确位于 common `init(Marker)` `common.cj:5:19–23` 和 specific `init(U)` `specific.cj:4:21–25`，没有 common `init(T)` note，也没有 `ConstructorBox<Int64>` 诊断。继承 probe 同样只留下 common `Parent.f(Marker)` 与 specific `Parent.f(U)` 两个 note，配对 `Parent.f(T)` 被过滤。diagnostics2 对应的 PSI 与普通入口各 5/5 通过，WithoutAliasExpansion 按现有配置跳过 5 项。
- 另新增两个 common extend owner 的两阶段回归，`CjmpTwoPhaseCompilationTest.generic instantiation filters a matched common extend owner and retains an unmatched peer owner` 定向通过 1/1。官方 cjc 1.1.3 探针确认：common `Box<T>` 的两个 extend 分别声明 `g(T)` 和未标记 `g(Marker)`，specific extend 声明 `g(V)`；`Box<Marker>` 仅报告 common `g(Marker)` 与 specific `g(V)` 两个 note，配对的 `g(T)` 不出现，`Box<Int64>` 无诊断。测试精确检查唯一诊断、common.cj 第12行锚点及 specific PSI 锚点。
- 本批不把 generic-instantiation 的精确 accepted-binding 过滤改成声明冲突用的宽泛同名组屏蔽：cjc 的 unmatched probe 证实该改法会删掉官方仍报告的 common 候选。C3 其他官方候选组边界仍开放，故不增加原70项计分。

## 2026-10-26 C3 声明级同名 overload 的精确签名过滤

- 官方 cjc 1.1.3 两阶段探针分别验证 nominal 与 extend：common `f(Marker)` / specific `f(Marker)` 配对后不报告冲突；同一直接名组中的 common `f(Int64)` 与未标记 specific `f(Int64)` 仍产生唯一 `sema_overload_conflicts`，note 精确指向 common `f(Int64)`；没有 `NOT_MATCHED`。
- `collectClassMembers` 和 `collectExtendMembers` 现在只过滤与 specific 候选具有相同逻辑重声明签名的 common 函数。签名比较复用冲突收集器现有结构化比较器和成员视图 owner 泛型映射，不再按函数名整组丢弃 common overload。
- 两阶段回归覆盖 nominal/extend 的主诊断与 common note 定位，并覆盖 paired specific extend 后普通调用仍可见 unpaired common `f(Int64)`。`:compiler:frontend:test` 的六个相关用例通过；CommonSpecific diagnostics2 的 LightTree 与 PSI 各五项通过，覆盖 matched overload 调用隔离、直接成员/extend 冲突及 primary/secondary constructor 边界，均为0失败、0错误、0跳过。独立 Kotlin 框架复审 ACCEPT。
- C3 其余官方候选组边界仍开放；本项不增加原70项计分，P0 与 P0–P10 总体验收仍开放。

## 2026-10-26 C3 直接重定义与实例化冲突候选分离

- 官方 cjc 1.1.3 探针验证 common `Box<T>` 的未标记 `f(T)`、`f(Int64)` 与 specific `Box<U>` 的未标记 `f(Int64)`：`Box<Int64>` 同时报告直接 `sema_overload_conflicts` 和泛型实例化歧义。直接冲突 note 指向 common `f(Int64)`；实例化 note 只包含 common `f(T)` 与 specific `f(Int64)`，不重复列入已由直接冲突覆盖的 common `f(Int64)`。相同边界也通过构造器探针验证。
- `CfirGenericInstantiationChecker` 的实例化候选组现在复用直接冲突视图的同一签名比较器与 owner 泛型映射，按同一逻辑 owner 的物理直接 specific 声明剔除被取代的 common 签名；显式 common 成员、继承声明和其他 owner 不进入此替代关系。该过滤只作用于实例化候选投影，保留直接冲突图和 accepted-binding 过滤，并覆盖独立的构造器候选支路。
- 两阶段回归覆盖普通函数、构造器、owner `T/U` 与 callable `V/W` 联合映射，以及 direct conflict 与实例化歧义各自的候选 note。完整 `CjmpTwoPhaseCompilationTest` 88/88；LLT generic-instantiation 用例 LightTree/PSI 各1/1；CommonSpecific 新候选回归普通/PSI 各2/2；WithoutAliasExpansion 按配置跳过2项。官方 cjc 和独立 Kotlin 框架复审均 ACCEPT。
- C3 其余官方候选组边界仍开放；本项不增加原70项分值，P0 与 P0–P10 总体验收仍开放。

## 2026-10-16 E1 与 E13 框架级收口

- E1 按官方属性判定同时覆盖函数和属性，保留 `FROM_COMMON_PART`、声明文件、显式修饰符及 getter 判据；诊断载荷改为结构化 CJMP 参数。E13 将 PSI 与 LightTree 的隐式 abstract 判定收敛到 `raw-cfir-common` 共享 resolver，并保持函数与属性的规则一致。
- common/specific diagnostics 的 PSI 与 LightTree 定向用例 4 项通过；raw-CFIR 状态回归通过。独立 gatekeeper 复审 **ACCEPT**，提交 `8592f51b6`。
- E1 从 0/3 闭环至 3/3，E13 从 0/2 闭环至 2/2；原70项口径由 67.90% 更新为 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求）。P0 取证、H6 positional CLI 实际 bitcode 验收及 P0–P10 总体验收仍开放。

## 2026-10-17 parser 修饰符诊断归属

- CJMP 修饰符目标、组合及编译角色规则统一由 parser 依声明语法诊断；CFIR modifier/feature checker 不再生成 `PARSE_*` 诊断。`CjmpDeclarationRulesParsingTest` 18/18 通过，CFIR CommonSpecific 定向 PSI/LightTree 用例 3 项无失败或错误，独立 parser 复审通过。
- 该项是语法/语义诊断分层收口，不属于 A1–J1/70 的新增计分要求，完成度保持 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求）。
- P0 版本源码复核新增 alpha.65/alpha.66 泛型和默认参数变化、alpha.66/alpha.68 配对后返回复核的本地 tag/commit 证据，详见主计划附录 A.2。缺少历史 alpha cjc 二进制探针、完整 feature-gate 与跨版本回归，P0 仍未闭环；H6 的真实 positional CLI `.bc` 产物验收及 P0–P10 总体验收也仍开放。

## 2026-10-17 P0 版本门接线

- 按附录 A.2 的本地官方源码证据新增独立 CJMP feature：泛型声明和 specific 默认参数规则从 alpha.66 开始；配对后的推断返回类型复核从本地首次确认的 alpha.68 开始。alpha.67 tag 缺失，因此该边界仍标注为“首次本地确认”，不推断其实际发行引入点。
- PSI 与 LightTree 共用解析上下文：alpha.65 编译模式下泛型 CJMP 声明和 specific 参数默认值由 parser 报错；alpha.66 后泛型 `@Frozen` 留给语义 checker，双方默认值冲突由匹配 evaluator 处理；显式函数签名返回类型比较保持不变，只有配对后的返回类型复核受独立版本门控制。
- `:common:test` 的 LanguageVersionSettings、`:psi:test` 的 CjmpDeclarationRulesParsing、`:cfir:raw-cfir:raw-cfir-common:test` 的 CjmpParsingContext、`:resolution.common:test` 的 matcher/evaluator，以及 `:cfir:resolve:test` 的 CJMP 函数计划和返回类型用例均通过，共 116 项定向测试。
- 该工作补足 P0 的生产版本门与局部回归，但没有历史 alpha cjc 二进制探针，也未完成跨版本端到端 CLI/LL 回归和 P0–P10 总体验收；P0 仍开放。此项不属于 A1–J1/70 的新增计分，整体完成度仍为 **70.76%**；H6 positional CLI `.bc` 产物验收仍开放。

## 2026-10-17 H6 代码审查修复

- 独立审查复核确认 Unit LOAD 的 EXPRESSION/VALUE 身份缺陷已修复，并发现三个额外缺口：仅有 package 类型时 PER_CHIR_MODULE 不建 package 定义模块、当前 module 内嵌套类型成员及 owner 没有进入 lowering、同 owner class 实例函数调用 static 成员时 `ThisTypeInfo` 未从实例对象读取。现已将 package 类型定义纳入模块计划，以递归声明视图收集 package/module 成员及 owner；static 调用按官方 ABI 分开传递 `OuterTypeInfo` 与 `ThisTypeInfo`，同 owner static caller 复用自身参数，同 owner class instance caller 从首个 receiver 参数加载动态 TypeInfo。
- 增加 package-only partition、module-local member 和 instance-to-static TypeInfo 回归。`:compiler:codegen:test --tests "*PackageMembersEmissionIntegrationTest" --tests "*LoweringPipelineIntegrationTest"` 通过。重跑旧版 positional CLI `.bc` 用例时被环境阻断：当前没有可加载的 `cangjie_llvm_jni.dll`（SDK native home、classpath 与系统库均未找到），所以 CLI bitcode 验收及独立审查仍开放，H6 暂计 6/7；整体按原70项口径为 **70.76%**，剩余 **29.24%**。

### 2026-10-18 H6 端到端复验与 String ABI 复审

- 使用已配置的 LLVM 19 native artifact 和项目要求的 LLVM 18 host compiler，重新运行旧版 positional CHIR 到 LLVM bitcode 的 CLI 端到端用例；用例通过并验证了 `.bc` 魔数、`.ll` actualized 调用目标和预期返回值。
- codegen 定向测试通过。独立只读复审确认先前的 VArray/RawArray TypeInfo 闭包、temporary ordinal、package/module 成员、static `ThisTypeInfo` 与 Unit 身份修复已接入，同时发现 `String` 的 tuple 构造和 named-memory 字段访问仍存在 addrspace ABI 不一致，且 `NullLiteral<String>` 可能误走字面量池。相关修复、专项回归和复审尚未完成，故 H6 仍按 6/7 计。
- 总体按原70项口径复算仍为 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求），剩余 **29.24%**；P0 跨版本取证与 P0–P10 总体验收仍开放。

## 本次逐项核对

文件名均指本工作树当前同名生产文件；行号是本次读取时的实际位置。

| ID | 状态 | 当前依据/尚未消除的缺口 |
|---|---|---|
| A1 | 未闭环 | CfirCjmpMatchRunner:143/178/217–220/442仍在配对中解析签名；后置检查未统一。 |
| A2 | 未闭环 | CjmpAttributes:63仍读session commonCounterpartsFor；LLCfirCjmpFamilyAggregate:62保留ThreadLocal。 |
| A3 | 未闭环 | MatchRunner:169/208获取同名组，173/213重新生成全组plans并写结果。 |
| B1 | 闭环 | DeclDeserializer:203单独恢复FROM_COMMON_PART、817只从COMMON恢复角色；共享候选谓词不把来源当角色；当前两段式26项通过。 |
| C1 | 未闭环 | ScopeProvider仍直接建ClassUseSiteMemberScope；Resolver:126明确实例成员merge initialBindings尚未接线。 |
| C2 | 未闭环 | GenericInstantiationChecker:1466/1490/1508仍自行common-shadow过滤和投影。 |
| C3 | 未闭环 | CommonSpecificChecker:103/127保留checkUnmarkedDirectMemberOverloadConflicts。 |
| C4 | 未闭环 | ActualizingScope已存在，但读旧session映射且成员图未统一；C2的其他消费者仍独立过滤。 |
| C5 | 未闭环 | MapArguments与CallResolver仍读cjmpHasDefaultValue；容器merge与构造器完成协议未统一。 |
| D1 | 未闭环 | GenericInstantiationChecker:1166/1182补ownerDirectSignatures。 |
| D2 | 未闭环 | GenericInstantiationChecker:1148保留containsUnfixedTypeParameterOrVariable早退。 |
| D3 | 未闭环 | ExtendExtraChecker:478仍以implementsInterface或currentMemberIsPrivate豁免。 |
| D4 | 未闭环 | GenericInstantiationChecker:1675等仍按Source/SubstitutionOverride过滤原声明，二进制owner检查未统一。 |
| D5 | 未闭环 | ClassUseSiteMemberScope:767/783/1144仍在实例化视图用isImplementedByLocalFunction，memberOwnerExtend仍传播。 |
| D6 | 未闭环 | GenericInstantiationChecker:968–1003保留扁平extend收集与use-site memberAccessContext。 |
| D7 | 未闭环 | GenericInstantiationChecker:1357仍自行报告EXTEND_CHECK_SEQUENCE_CANNOT_DECIDE。 |
| D8 | 未闭环 | GenericInstantiationChecker:1327仍有samePackage或publicAPI可见性近似。 |
| D9 | 未闭环 | ClassUseSiteMemberScope:241/243及GenericInstantiationChecker:1543–1558保留两个checker专用输入。 |
| E1 | 闭环 | `CfirCommonSpecificChecker` 按官方属性判定函数与属性，并保留 common/specific 来源、显式修饰符和 getter 判据；诊断载荷为结构化 CJMP 参数。独立 gatekeeper 复审 ACCEPT，提交 `8592f51b6`。 |
| E2 | 未闭环 | checkMatched的nominal提前return，其他声明仍firstUnmatchedSpecificAnnotation单向检查。 |
| E3 | 未闭环 | CommonSpecificChecker:897只比较superTypeRefs.size。 |
| E4 | 未闭环 | 完整位置/容器修饰符及checker分层尚未收口；CfirCjmpParseRulesChecker仍保留五项语法规则。 |
| E5 | 未闭环 | CommonDeclarationCheckers:202仍独立注册CommonCtorImmutableAssignChecker。 |
| E6 | 未闭环 | CjmpParseRulesChecker:143的hasDefaultImplementation仍不含SPECIFIC豁免，语法诊断未迁出CFIR。 |
| E7 | 未闭环 | BuiltInAnnotationSemanticsChecker:107仍对common/specific提前返回，专用禁止集合仍分散。 |
| E8 | 未闭环 | checkMatched调用checkGenericConstraintCompatibility仍只传specific/common，没有family外层映射输入。 |
| E9 | 未闭环 | CommonSpecificChecker仍按extend类型文本和privateMembers.groupBy(name)判重。 |
| E10 | 未闭环 | 已移除将 common 缺构造器 parser 规则重复实现为 CFIR 诊断的检查；common/specific abstract 函数与属性规则统一、class-level OPEN_ABSTRACT 误报和重复 extend 循环仍未完成。 |
| E11 | 未闭环 | checkModifiers仍把property MUT差异归入总differs→SPECIFIC_HAS_DIFFERENT_MODIFIER。 |
| E12 | 未闭环 | resolution.common无AbstractCjmpChecker/CjmpCheckerKind；common方向仍在FileChecker遍历。 |
| E13 | 闭环 | PSI 与 LightTree 均使用 `CfirImplicitAbstractStatusResolver`，共享函数和属性的隐式 abstract 判定；raw-CFIR 状态回归通过，独立 gatekeeper 复审 ACCEPT，提交 `8592f51b6`。 |
| E14 | 闭环 | file-part 与 parse 条件已统一到共享 parser；主构造器修饰符目标模型、诊断参数、checker 版本门及 renderer 分层均已完成。参数角色版本门是补充实现，不单独计入原六项。 |
| F1 | 闭环 | CfirCjmpMatcher:66–78按参数身份替换后用AbstractTypeChecker.equalTypes；该文件与上次验收版本无差异。 |
| F2 | 闭环 | pattern实际绑定进入共享variable plan/evaluator；当前LL pattern7项通过；实例成员merge属C1。 |
| F3 | 闭环 | MatchRunner callable组统一Function/EnumConstructor及plan，占用与混合候选统一；当前LL enum3/mixed9项通过。 |
| F4 | 未闭环 | Resolver:438仍以allRefinementDependencies传递集合取候选，精确版本/first-wave门未实现。 |
| F5 | 未闭环 | AbstractCjmpMatcher:42仍把nominal参数数差直接判NOMINAL_TYPE_PARAMETER_COUNT。 |
| F6 | 闭环 | Resolver:315/333/567统一实际结构owner；matching processor无ThreadLocal/按ClassId重认领。LL族的重入属A2。 |
| F7 | 未闭环 | MatchingContext:43/58返回String；Matcher:90仍else→class，种类枚举协议未完成。 |
| F8 | 未闭环 | MappingStorage:69仍为公开open可变存储，未拆读写接口及声明发布。 |
| G1 | 未闭环 | 生产LL模块角色协议未接通；AbstractCfirCjmpMatchingTest仍按Box/Choice/shared分支，不是统一指令/golden。 |
| G2 | 闭环 | LLCfirCjmpMatchingLazyResolver门控transform，通用流程推进相位，无旧前置阶段特判；当前generated8项通过。 |
| G3 | 未闭环 | StandaloneProjectStructure:160、LspProjectStructure:317仍先return useSiteModule。 |
| G4 | 未闭环 | LLCfirAbstractSessionFactory:776的extend composer仍只有refinement依赖加deserializedProvider。 |
| G5 | 未闭环 | LLCfirTypeLazyResolver:177仍自行buildConfiguration，TypeResolveTransformer仍有constructorOwnerForTypeResolution。 |
| G6 | 未闭环 | 多common候选语义仍未按官方精确版本分组，F4的first-wave门尚未接线。 |
| G7 | 闭环 | DeclarationModificationService:632以显式typeReference判函数可重分析；当前FunctionBodyModification3项通过。 |
| G8 | 未闭环 | OverriddenDeclarationProviderTest:71–72仍先direct再all。 |
| G9 | 未闭环 | DeclarationProvider:30已有getPackageFiles及实现；LLCfirProvider:152仍消费findFilesForFacadeByPackage，消费者未接线。 |
| H1 | 未闭环 | CjoFullIdResolver:128与PackageMetadataProducer:726仍硬编码`_CNat3AnyE`。 |
| H2 | 未闭环 | SessionFactoryContextUtils:46等仍把显式common输入父目录并入库搜索。 |
| H3 | 未闭环 | AbstractFrontendPipeline:30仍仅compileCjd映射CJO输出，普通common CLI自动输出未闭合。 |
| H4 | 闭环 | CJO声明通过统一binary source element接入CfirCjmpCommonSideChecker与CfirErrors；CLI只投影结构化诊断，不再保留字符串报告旁路。 |
| H5 | 未闭环 | DeserializedSymbolProvider:93–94仍按SPECIFIC和header.isCjmpCommonPart决定加载门对象。 |
| H6 | 未闭环 | CJMP 行为已统一经语言特性门按版本选择；CJO 格式门只作用于显式 common 输入。旧版位置参数 `inputChirFiles` 的 driver 判据与生产 CHIR 消费仍未接通。 |
| H7 | 未闭环 | SessionFactoryContextUtils:97仍读独立cjmpPackageFeatures等配置，CLI与两raw真实输入未统一。 |
| H8 | 闭环 | 结构化加载事实由反序列化 provider 暴露，组合 provider 汇总，`CfirImportsChecker` 通过 CLI 与 LL 默认 checker 通道报告；拒载包名诊断在 import 路径定位且不再退化成 unresolved-import。 |
| H9 | 未闭环 | CJO producer没有生产nominal/extend合并图输入，未遮蔽common声明和初始化依赖未接线。 |
| H10 | 未闭环 | PackageMetadataProducer:233仍自行扫描LightTree声明标识符。 |
| H11 | 未闭环 | CJO声明位置仍是独立位置DTO，尚未统一binary source owner；CLI reporter仍自行定位。 |
| H12 | 未闭环 | MultipleModuleDataProvider.getModuleData每次partition exact/fallback再拼接。 |
| H13 | 未闭环 | DeclDeserializer:152按begin.file查context.pkg.allFiles，仍忽略pkgId。 |
| H14 | 闭环 | `170ae3499` 删除 `MacroExpandPhase` 中的 `PROBE-EXE` 输出；当前生产源码搜索不到该调试输出。 |
| I1 | 未闭环 | DeclarationsResolveTransformer的显式return过滤和错误传播仍只判断根ConeErrorType。 |
| I2 | 未闭环 | ExpressionsResolveTransformer:672–675仍把歧义限定符的ErrorNamedReference还原为NamedReference。 |
| I3 | 未闭环 | CfirTypeResolver:529保留CjBinarySourceElement专用分支。 |
| I4 | 未闭环 | ModuleLazyDeclarationResolver:182–184仍向targetSession补录外部file import bindings。 |
| I5 | 未闭环 | CfirTypeUtils:44/49仍处理ResolvedImplicitTypeRef，生产构造协议未完成。 |
| I6 | 闭环 | MacroAnnotationSourceModuleTest:329按CfirResolvePhase.entries驱动；当前完整CFIR运行通过。 |
| J1 | 未闭环 | FamilyAccessors:37与CommonSpecificChecker:1092/1106–1107仍runCatching返回空/null。 |

## 2026-10-08重算：包含部分实现的完成度

此前11.43%只表示整项闭环率，不能用来表示已经实现了多少内容。
本次从原70条的框架替代/验收要求拆分实现子要求，保持每条等权，按条目内已满足要求的比例计分：

`实现完成度 = Σ(该条已满足子要求数 / 该条目标子要求数) / 70`

当前核实值为 **13.5119047619 / 70 = 19.30%**，剩余实现比例 **80.70%**。
8条整项完成，14条有可核实的部分完成，48条尚未核实满足目标子要求。
这里的48条不表示没有源码，而是原计划要求的整改目标尚未有足够证据证明完成。
这是按验收子要求估算的实现完成度，不是工时、代码量或测试通过率；
P0取证、宏前置研究和P10最终审查没有作为额外生产实现分数。整体目标仍包括全部门禁。

### 本次计入部分实现的具体依据

| 条目 | 已满足 / 拆分要求 | 已满足部分与剩余部分 |
|---|---|---|
| A1 | 2/4 | 阶段前移、Quest延后比较已实现；统一后置复核与全部读取接线未闭合。CfirResolvePhase:208；MatchingContext:118。 |
| A2 | 2/4 | accessor先推进阶段、调用tower正向过滤已实现；声明属性发布与反向查询顺序未闭合。CjmpAttributes:53–63；CfirActualizingScope。 |
| C4 | 2/3 | 非type scope在tower包装actualizing且正向读取specific已实现；所有散落过滤尚未删除。TowerLevelHandler:154。 |
| E14 | 1/6 | 原两处file-part checker已迁入共享parser，ParsingFileFacts经PSI/LT raw发布；主构造目标模型、其余parse条件、诊断参数、统一版本门、接口/渲染分层未闭合。CangJieParsing:1433/1444；CfirParsingFileFacts；LightTree2Cfir。 |
| F4 | 1/2 | moduleData身份比较已实现；精确版本及DAG/first-wave未闭合。Resolver:371/414/438。 |
| G9 | 1/2 | getPackageFiles接口及实现已存在；LL消费者仍用facade接口。DeclarationProvider:30；LLCfirProvider:152。旧表只列facade接口，未体现这部分进展。 |
| H2 | 1/4 | 包头包名比对已实现；显式路径入口、专用depends-on发布、删除父目录搜索尚未闭合。CjoManager:62。 |
| H4 | 1/4 | CJO位置解码已实现；统一binary source、checker报告、删除CLI字符串旁路未闭合。DeclDeserializer:152。 |
| H6 | 3/7 | format/features/options三个算法已实现；精确版本模型、按版本选择、旧新输入角色、多个parent协议未闭合。CommonPartLoadGate。已有算法没有消除错误版本下也运行的缺口。 |
| H7 | 1/4 | common CJO features从CfirFile.featuresDirective提取已实现；debug/opt直接CLI输入和specific features的两raw接线未闭合。PackageMetadataProducer:198；SessionFactoryContextUtils:97。 |
| H8 | 1/3 | session级加载事实已装配；共享checker与CLI/IDE/LLT通道及对应验收未闭合。DefaultSessionFactory:237/286；DeserializedSymbolProvider:58/92。 |
| H10 | 1/2 | 共享LT定位已支持OPERATION_NAME；writer仍重复扫描。LightTreePositioningStrategies:536；PackageMetadataProducer:233/245。 |
| H11 | 1/3 | CJO位置DTO及发布已实现；统一binary source与锚点决策未闭合。DeclDeserializer:152；CfirCjoDeclarationPosition。 |
| J1 | 1/3 | specific启用谓词已统一；删除runCatching及非空组件访问协议未闭合。CfirCjmpSpecificCompilation:13；FamilyAccessors:37。 |

完整项B1/F1/F2/F3/F6/G2/G7/I6保留本次源码与验收证据；不会因独立审阅者未读完函数而重新归零。
主线程补核了pattern shell结果写入、结构owner和LL只门控transform路径。
G8不计部分完成：Kotlin当前对照先all再direct，本仓仍先direct再all；顺序本身仍是待修问题。
F7不计部分完成：共享evaluator已有正确顺序，但MatchRunner仍存在未统一旧路径；不能把单一路径当该子要求完成。

### 全70条可复算分数

| ID | 已满足/要求数 | 条目内完成比例 |
|---|---|---|
| A1 | 2/4 | 50.00% |
| A2 | 2/4 | 50.00% |
| A3 | 0/2 | 0.00% |
| B1 | 3/3 | 100.00% |
| C1 | 0/4 | 0.00% |
| C2 | 0/2 | 0.00% |
| C3 | 0/3 | 0.00% |
| C4 | 2/3 | 66.67% |
| C5 | 0/3 | 0.00% |
| D1 | 0/2 | 0.00% |
| D2 | 0/2 | 0.00% |
| D3 | 0/2 | 0.00% |
| D4 | 0/2 | 0.00% |
| D5 | 0/3 | 0.00% |
| D6 | 0/2 | 0.00% |
| D7 | 0/2 | 0.00% |
| D8 | 0/2 | 0.00% |
| D9 | 0/2 | 0.00% |
| E1 | 0/3 | 0.00% |
| E2 | 0/4 | 0.00% |
| E3 | 0/2 | 0.00% |
| E4 | 0/3 | 0.00% |
| E5 | 0/3 | 0.00% |
| E6 | 0/2 | 0.00% |
| E7 | 0/3 | 0.00% |
| E8 | 0/2 | 0.00% |
| E9 | 0/2 | 0.00% |
| E10 | 0/2 | 0.00% |
| E11 | 0/2 | 0.00% |
| E12 | 0/3 | 0.00% |
| E13 | 0/2 | 0.00% |
| E14 | 1/6 | 16.67% |
| F1 | 2/2 | 100.00% |
| F2 | 2/2 | 100.00% |
| F3 | 2/2 | 100.00% |
| F4 | 1/2 | 50.00% |
| F5 | 0/1 | 0.00% |
| F6 | 2/2 | 100.00% |
| F7 | 0/2 | 0.00% |
| F8 | 0/2 | 0.00% |
| G1 | 0/3 | 0.00% |
| G2 | 2/2 | 100.00% |
| G3 | 0/2 | 0.00% |
| G4 | 0/1 | 0.00% |
| G5 | 0/2 | 0.00% |
| G6 | 0/3 | 0.00% |
| G7 | 1/1 | 100.00% |
| G8 | 0/2 | 0.00% |
| G9 | 1/2 | 50.00% |
| H1 | 0/4 | 0.00% |
| H2 | 1/4 | 25.00% |
| H3 | 0/3 | 0.00% |
| H4 | 1/4 | 25.00% |
| H5 | 0/2 | 0.00% |
| H6 | 3/7 | 42.86% |
| H7 | 1/4 | 25.00% |
| H8 | 1/3 | 33.33% |
| H9 | 0/2 | 0.00% |
| H10 | 1/2 | 50.00% |
| H11 | 1/3 | 33.33% |
| H12 | 0/2 | 0.00% |
| H13 | 0/1 | 0.00% |
| H14 | 0/1 | 0.00% |
| I1 | 0/2 | 0.00% |
| I2 | 0/2 | 0.00% |
| I3 | 0/2 | 0.00% |
| I4 | 0/2 | 0.00% |
| I5 | 0/1 | 0.00% |
| I6 | 1/1 | 100.00% |
| J1 | 1/3 | 33.33% |

## 验证边界

- 15551 exit0：PSI/providers/完整两raw/frontend/完整LL共851项，0失败/错误/跳过。
- 79919刚结束exit0：完整CFIR，33m22s；1266份新鲜XML，8968条测试记录，8571通过、397跳过、0失败/错误。
  XML覆盖本地09:54:00.842–10:26:31.598，所有日期2026-10-08。
- 共享AbstractCjmpMatcher19项的XML为2026-10-03；源码本次与该验收版本比较无差异，不冒充新重跑。
  CjmpMatchEvaluator之后增加了不可变集合发布；当前完整CFIR和LL检验的是实际生产消费者。
- 本次是70项源码闭环重核，不是以851或8571的测试通过比例估算工程完成率。
- P0/P10未全部完成，未宣称整个目标已验收。

## 2026-10-12 更新：按已闭环条目重算

沿用上文70项等权、条目内子要求比例计分。相较10月8日快照，以下九项已有计划记录、实现提交及对应定向验收，计为整项闭环：

| 条目 | 当前证据 |
|---|---|
| D1 | `f585d1e19`、`2c39610fd`；owner 约束视图及声明级实现图回归。 |
| D2 | `f585d1e19`；删除原始声明补回和泛型早退，具体实例化冲突回归。 |
| D3 | `af88181ac`；方向化 owner/peer 规则及 PSI/非 PSI 定向回归。 |
| D5 | `050e7ee99`；祖先 private 成员过滤、owner override 合并及定向 LLT/CJO 回归。 |
| D6 | `9bf41a2bd`；内建目标复用 owner 分组，CPointer 和继承 default 的 Light Tree/PSI 回归。 |
| D7 | `f477323f8`；导入 extend 复查报告顺序冲突，未实例化目标的 CJO 回归。 |
| D8 | `a3885ab69`、`7292ce381`；统一 source/CJO 可见性判定，测试类16/16通过。 |
| D9 | `5380fb28e`、`2c39610fd`；scope provider/owner 视角统一并删除专用开关，完整 LL 176/176通过。 |
| F7 | `1d73a4193`；字符串种类与兜底分支迁为 typed kind，分类和绑定顺序测试通过。 |

该次更新后实现完成度为 **22.5119047619 / 70 = 32.16%**。alpha.20 多 common parent 验收当时仍在运行，未计入；后续验收和本次重算见下文。

### 2026-10-12 alpha.20 多 parent 验收更新

- G6 由 0/3 更新为 3/3：精确 alpha.20 功能门、逐 parent 匹配及版本边界均已接线；两段式前端测试类、LLT 多 parent 与共享传递 ancestor 回归通过。
- H6 由 3/7 更新为 4/7：CJO reader 保留多个显式 common 输入快照，CLI 为每个 common-part 路径建立独立 module identity；两段式 CJO 用例覆盖两个独立 common 输出。
- refinement 图中的直接 parent 保持输入身份；通过 parent 可达的传递 common module 归入首个可达直接 parent。新增共享 ancestor LLT 回归通过，避免 ancestor 声明缺失 parent identity。
- 复算：`22.5119047619 + 1 + 1/7 = 23.6547619048 / 70 = 33.79%`，剩余 **66.21%**。整项闭环18/70；其余52项仍有未完成要求，其中14项有已验证部分、38项尚无可计分子要求。P0取证、P10最终门禁及完整 P0–P10 仍未完成。

### 2026-10-12 当前工作树输入协议重核

- H2 从 1/4 更新为 3/4：统一输入 owner 的显式 CJO 路径被 CJO manager 直接预加载；同一归一化路径进入 `dependsOn` module graph，旧版 first/last CJO E2E 与“显式路径缺失时禁止搜索路径回退”回归通过。仍未移除 common CJO 父目录作为通用库搜索根这一项。
- H6 保持 4/7：`CjmpDedicatedCommonPartChirInputs` 已与多 parent 特性分开门控；CFIR-only 调用可只装配 CJO，CLI driver 边界要求 alpha.20 专用 CJO/CHIR 配对。旧版 positional `inputChirFiles` 的 driver 判据和生产 CHIR 消费仍未接通，不据此增加 H6 分数。
- 定向验证：`CjmpTwoPhaseCompilationTest` 33/33、`FrontendMacroConstructionExecutionTest` 31/31、`LanguageVersionSettingsTest` 通过；`CjmpCommonPartCjoTest` 定向测试通过。
- 复算：`23.6547619048 + 2/4 = 24.1547619048 / 70 = 34.51%`，剩余 **65.49%**。整项闭环仍为 18/70；52 项仍未完全闭环，其中 14 项有已验证部分、38 项尚无可计分子要求。P0 取证、P10 最终门禁及完整 P0–P10 仍未完成。

### 2026-10-12 当前证据重算：补计 C5 与 D4

复核最新 handoff 后发现，上一次 34.51% 汇总漏计了已有完整实现和定向验收的 C5、D4，故该数值不是完整的当前完成度。按原 70 项等权和条目内子要求比例继续计算：

- C5 更新为 3/3：候选参数映射、隐式/递归构造器检查及 CJO 写侧共用 owning-callable 默认值状态；新增的 `cjmpDefaultReadThrough.cj` 两段式回归通过。
- D4 更新为 2/2：恢复 CJO 泛型实例化的官方期望，覆盖 bound 满足/不满足、诊断 note 源位置及普通泛型 class 构造器冲突；两段式前端测试 27/27 通过。
- P1 家族隐式签名准备另有 7/7 定向测试和完整 LL 178/178 证据，但 P1 仍有 root/phase 失败事务与 scope 读面等未闭合要求，因此不增加整项分数。

复算：`24.1547619048 + 1(C5) + 1(D4) = 26.1547619048 / 70 = 37.36%`，剩余 **62.64%**。整项闭环 **20/70**；50 项仍未完全闭环，其中 14 项有已验证部分、36 项尚无可计分子要求。完整 P1、P0 取证、P10 最终门禁及完整 P0–P10 仍未完成。证据见 `docs/cjmp-framework-handoff-20261010.md` 的“默认值检查器与 CJO 读面”“D4 的 CJO 泛型实例化回归”及“LL family 隐式签名准备”记录。

### 2026-10-12 A3 当前工作树重审

- A3 从 0/2 更新为 1/2：声明级 immutable match plan 已由 `CfirCjmpMatchRunner` 按单一 specific 生成；LL family/group 由共享 `CfirCjmpSingleFlightCache` 只计算并发布一次，失败会驱逐以允许重试，eager/LL overload plan 与结果断言一致。
- 定向证据：single-flight 4/4、`CfirCjmpImplicitCommonSignatureTest` 9/9、`CfirCjmpMatchingTestGenerated` 12/12；相关 EnumPattern PSI 与 LightTree LLT 各 1/1。全量 LLT 相对 v10 的回归比较尚未完成，因此 A3 只计 1/2，未计为整项闭环。
- 复算：`26.1547619048 + 0.5(A3) = 26.6547619048 / 70 = 38.08%`，剩余 **61.92%**。整项闭环仍为 **20/70**；50 项未完全闭环，其中 15 项有已验证部分、35 项尚无可计分子要求。完整 P1、P0 取证、P10 最终门禁及完整 P0–P10 仍未完成。

### 2026-10-12 A2 当前工作树重审

- A2 从 2/4 更新为 4/4：匹配结果改为所属 CFIR 声明的 immutable attribute；scope、actualizing 与 checker 从声明结果读取 counterpart；LL 懒解析入口先检查候选资格，再直接推进被查询声明的 CJMP_MATCHING 阶段。property accessor 的资格取 owning property 状态，阶段目标仍为 accessor 本身。
- 删除无生产消费者的反向查询和额外通用 phase-root provider 协议。普通未标记声明查询会在阶段推进前返回。
- 定向验证通过：LL property、多 common parent、失败重试共 3/3；pattern Light Tree/PSI、generic-instantiation 及 `CfirCjmpPatternMatchingTest` 均通过。框架静态审查 ACCEPT；未将其描述为完整 LLT gate。
- 复算：`26.6547619048 + 0.5(A2) = 27.1547619048 / 70 = 38.79%`，剩余 **61.21%**。整项闭环 **21/70**；49 项尚未完全闭环，其中 14 项有已验证部分、35 项尚无可计分子要求。完整 P1、P0 取证、P10 最终门禁及完整 P0–P10 仍未完成。具体实现与验证记录见 `docs/cjmp-framework-handoff-20261010.md` 的“A2 声明级匹配结果读面”。

### 2026-10-12 A3 This owner 映射与完整 LL 复验

- 完整 LL 首轮复验揭示两个 `ContextCollectorSourceTestGenerated` 失败：继承来源 owner 与具体 owner 分别为 `Box<T>`、`Box<T>.This` 时，substitutor 错误拒绝映射。已将 `isThisType` 从 owner 泛型形状比较中移除；名义身份和 interface/class 仍严格比较，真实 Cone 类型的 This 语义未改。双向泛型替换单测通过。
- 原 4 个 caller-first 失败只因 A2 后读取结果会按需推进目标阶段；将过时的“仍低于 CJMP_MATCHING”断言改为结果已发布断言，其余 caller-first 语义断言保留。定向 caller-first 测试通过。
- 当前验证：`CfirInheritanceProvenanceSubstitutorTest` 10/10；完整 `:analysis:low-level-api-cfir:test` 177/177，失败、错误、跳过均为 0。
- 完整 LL 当前通过，但 A3 的 v10 基线 testcase-key 比较未做，故仍计 1/2，不改变总分。总完成度仍为 **38.79%**，剩余 **61.21%**；整项闭环 **21/70**，49 项未完全闭环（14 项有可计分部分、35 项尚无可计分子要求）。完整 P1、P0 取证、P10 及 P0–P10 总体验收仍开放。

### 2026-10-13 A3 全量 LLT 基线比较闭环

- 全量 `CfirAnalysisLLTTestGenerated` 与 `CfirAnalysisLLTPsiTestGenerated` 通过：6,828 项通过、0 失败、0 跳过。与 v10 基线比较，6,818 个共同 testcase 无回归，新增 10 项均通过，无移除项。
- A3 的第二项验收闭环，计为 2/2。按原 70 项等权重，完成度由 38.79% 更新为 **39.51%**，剩余 **60.49%**；整项闭环 **22/70**，48 项未闭环，其中 13 项有可计分部分、35 项尚无可计分子要求。完整 P1、P0 取证、P10 及 P0–P10 总体验收仍开放。

### 2026-10-13 J1 当前上下文语言版本设置与组件访问闭环

- `isCommonAndSpecific` 改为读取当前 `CheckerContext.languageVersionSettings`，不再从任意一侧声明的 session 读取设置，也不再用 `runCatching` 将设置访问失败静默转成“非 common/specific”。
- CJMP 对应关系的判定和语言特性门禁保持原语义；当前检查上下文是冲突检查的权威设置来源。组件访问与 specific 编译开关此前已完成统一并有显式组件注册。
- 定向回归通过：`testCommonSpecificSuppressedLangver105`、`testCjmpDuplicateSpecific`；`:cfir:checkers:compileKotlin` 成功。框架静态审查 ACCEPT。
- J1 三项子要求均已闭环，由 1/3 更新为 3/3。按原 70 项等权及子项比例，完成度由 39.51% 重算为 **40.46%**，剩余 **59.54%**；整项闭环 **23/70**，47 项未闭环，其中 12 项有可计分部分、35 项尚无可计分子要求。P0–P10 总体验收仍开放。

### 2026-10-13 P1/A1 当前源码重审与完成度重算

- A1 由历史表中的 2/4 更新为 3/4：CJMP 阶段位置、Quest 类型状态区分、配对结果的声明级读取入口均已在当前工作树验证；尚未把推断返回类型的后置协变检查统一到计划规定的 `resolution.common.AbstractCjmpChecker`，该检查仍位于 CFIR 专用 checker。
- 现有 LightTree/PSI 与真实 cjc 两阶段用例覆盖 use3/use4、Quest、空函数体 Unit、显式错误类型、推断不兼容及保留配对；LL caller-first 仍缺 specific 自身省略返回类型时的懒阶段及后置检查用例，因此不宣称 P1 完成。
- 按原 70 项等权、条目内子要求比例，A1 增加 1/4 项分值，总体由 40.46% 重算为 **40.82%**，剩余 **59.18%**；整项闭环仍为 **23/70**，47 项未闭环（12 项有可计分部分、35 项尚无可计分子要求）。P0–P10 总体验收仍开放。

### 2026-10-13 P1/A1 共享后置兼容性检查闭环

- 新增 `resolution.common.AbstractCjmpChecker` 与带类型载荷的兼容性问题模型；统一执行弃用注解、泛型约束、修饰符、超类型、枚举穷尽性、后置返回协变、属性/变量类型、var/let 和注解多重集检查，并保留原诊断顺序及早停规则。CFIR 检查器现只把共享检查结果映射到诊断。
- 将 `CfirCjmpMatcher` 与其 CFIR matching context 移入 `cfir:semantics`，供 resolver 和 checker 共用适配；推断返回类型后置比较使用当前配对携带的 common→specific 类型参数映射，错误类型仍报告不兼容且不会撤销配对。
- 验证通过：`:resolution.common:test --tests "*AbstractCjmpCheckerTest*"`、`:cfir:checkers:compileKotlin`、`:cfir:resolve:compileKotlin`、`:cfir:resolve:test --tests "*CfirCjmp*"`；CommonSpecific 定向诊断回归 6/6；LL caller-first 后置返回检查 1/1。
- A1 四项要求全部闭环。按原 70 项等权、条目内子要求比例，总体由 40.82% 更新为 **41.17%**，剩余 **58.83%**；整项闭环 **24/70**，46 项未闭环（11 项有可计分部分、35 项尚无可计分子要求）。其余 P1 项、P0 取证、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 库会话类型上下文与 CJMP 泛型实例化回归

- 两段式编译回归发现：反序列化 common 声明的泛型实例化成员 scope 归属 common library session，但该 session 未注册 `TypeComponents`，导致 `CfirClassUseSiteMemberScope` 比较继承成员签名时失败。此前将 scope 改由 checker session 构造会改变继承默认成员可见性并丢失预期歧义诊断，因此保留声明 session 归属，在库会话装配阶段显式注册其类型系统上下文。
- 类型上下文注册抽为 `registerTypeSystemComponents`，源码 resolve 继续经同一入口注册；共享库和普通库工厂均在 scope/provider 创建前注册。没有改用 checker session，也没有改变原匹配/冲突语义。
- 验证通过：`CjmpTwoPhaseCompilationTest` 33/33；CFIR CJMP 诊断测试 PSI/非 PSI 共 146/146；失败、错误、跳过均为 0。完整 `:cfir:analysis-tests:test` 近期结果为 8990 项、6 个失败、401 个跳过；6 个失败均是宏测试输出中的弃用警告标记，与本次泛型实例化回归无关。
- 此注册生命周期修复不满足 A1–J1 的新增验收子要求，因此总体完成度保持 **41.17%**，剩余 **58.83%**；整项闭环 **24/70**，46 项未闭环（11 项有可计分部分、35 项尚无可计分子项）。P0–P10 总体验收仍开放。

### 2026-10-13 C1 合并成员作用域与 Tower 优先级闭环

- 合并后的声明成员视图已接入类作用域创建及成员候选查找；common/specific 的泛型 owner 替换沿 scope 链传播，默认构造器在合并后按目标声明生成。非类型遮蔽绑定沿 declared scope 契约传播，enum constructor 不进入类型名遮蔽集合。
- 构造器 classifier 回退按当前 Tower scope provenance 比较普通 callable 候选优先级，保留内层直接或继承成员。cjc 1.1.3 探针确认继承的同名成员函数胜过外层 class 构造器；class/function 同层声明则由 cjc 报重定义。
- 定向验证通过：`:compiler:frontend:test --tests '*CjmpTwoPhaseCompilationTest'`；`:cfir:analysis-tests:test` 中 LightTree 与 PSI 的 `testFunctionShadow01` 均通过；C1 框架审查 ACCEPT。
- C1 四项要求全部闭环。按原 70 项等权、条目内子要求比例，总体由 41.17% 重算为 **42.60%**，剩余 **57.40%**；整项闭环 **25/70**，45 项未完全闭环（11 项有可计分部分、34 项尚无可计分子要求）。P0 取证、其余 P1 项、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 C2 checker 合并 scope 闭环

- C2 从 0/2 更新为 2/2：checker 不再自行构造 common nominal/extend 成员投影或维护合并/实现谓词，统一从 provider 的 CJMP actualized use-site scope 消费成员图。超类型 provider 同时保留实际化父类型和代换前的来源类型，修复具体与泛型继承身份无法配对的问题。
- 未配对 `D<Int64> <: I<Int64>` 的源码诊断、common CJO 两阶段诊断及两个候选位置均已覆盖；cjc 1.1.3 本机探针确认相同行为。
- C2 复审发现 common private 成员会被按物理声明 owner 过滤；checker 现从 actualized family 成员图构造逻辑 owner 函数集合，并据此保留 private owner 成员、排除 private peer 成员。新增 private common 泛型 extend 回归：实例化歧义仍报，普通调用不暴露该 private 成员。复审 ACCEPT。
- 验证通过：`:cfir:resolve:test --tests "*CfirTypeAwareSupertypeProviderTest*"`；`:cfir:analysis-tests:test --tests "*testCjmpPointerExtendCounterpartInheritedDefault*" --tests "*testCjmpGenericCounterpartInheritedDefaultInstantiation*"`；`:cfir:analysis-tests:test --tests "*testCjmpPointerExtendUnmatchedMemberInstantiation*"`；`:cfir:analysis-tests:test --tests "*CfirAnalysisDiagnostics*CommonSpecific*"`；`:compiler:frontend:test --tests "*CjmpTwoPhaseCompilationTest*"`。
- C2 的 2/2 子要求在该条目内计 1.0 分。按原 70 项等权及条目内子要求比例，由 42.60% 增加 `1/70`，当前为 **44.03%**，剩余 **55.97%**；整项闭环 **26/70**，44 项未完全闭环（11 项有可计分部分、33 项尚无可计分子要求）。P0 取证、其余 P1 项、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 F5 名义泛型性与参数元数分层闭环

- 名义声明匹配现在只拒绝一侧泛型、另一侧非泛型；双方均为泛型时，即使参数元数不同也保留配对。函数/extend 的泛型元数仍精确匹配。
- nominal merge 和声明匹配在元数不同时不再生成共同前缀映射；共享 `AbstractCjmpChecker` 在匹配后产生参数元数兼容性问题，CFIR 映射到 `GENERIC_MEMBER_TYPE_ARGUMENT_DIFFERENT`，保留配对后的语义诊断通道。
- 添加正元数差异端到端用例，并保留泛型与非泛型不配对用例。验证通过：`:resolution.common:test` 中 matcher、merge evaluator、共享 checker 三个定向类；`:cfir:checkers:compileKotlin`；`:cfir:analysis-tests:test` 中新用例的 LightTree、PSI、WithoutAliasExpansion 三个入口及现有边界/约束回归。
- 语义依据使用计划中已归档的官方 cjc 1.1.3 F5 探针与版本结论；本次 SDK 路径不存在，未重新运行 cjc。
- F5 的 1/1 子要求闭环。按原 70 项等权及条目内子要求比例，由 44.03% 增加 `1/70`，当前为 **45.46%**，剩余 **54.54%**；整项闭环 **27/70**，43 项未完全闭环（11 项有可计分部分、32 项尚无可计分子要求）。P0 取证、其余未闭环项、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 H2 common CJO 搜索根隔离闭环

- `CANGJIE_LIBRARY` 现在只使用配置的普通 classpath roots；不再把显式 common CJO 的父目录递归加入通用 CJO 搜索。common CJO 的显式路径预加载及 `dependsOn` 模块身份保留。
- 新增 sibling CJO 两段式回归：普通库包与 common CJO 共置时，specific 只配置 common CJO，仍必须得到 `CFIR_UNRESOLVED_IMPORT`。`:compiler:frontend:test --tests "*CjmpTwoPhaseCompilationTest"` 37/37 通过；Kotlin parity gate ACCEPT；官方 v1.1.3 与 Kotlin 对位证据已记录在主计划 13.28。
- H2 从 3/4 更新为 4/4，增加 `1/4` 个条目分值。复算：`31.8214285714 + 0.25 = 32.0714285714 / 70 = 45.82%`，剩余 **54.18%**。整项闭环 **28/70**；42 项未完全闭环（10 项有可计分部分、32 项尚无可计分子要求）。P0 取证、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 H3 common CLI CJO 输出路径闭环

- 输出配置由 `AbstractFrontendPipeline` 按 `-o`/`--output-dir` 映射；common CLI 未指定两者时使用当前工作目录。每次调用会先清除复用配置中的旧输出路径；输出目录与绝对产品路径冲突时，在前端启动前报告错误。
- 新增真实两阶段入口回归：经 `AbstractFrontendPipeline.execute` 和 `CfirFrontendPipelinePhase.invoke` 写出并读取 common CJO；核对 specific 匹配结果、两阶段消息与结构化诊断、CJO 包名和 common 属性位。默认 callable 的 `FuncInfo` 只验证签名元数据，不将其表述为函数表达式体序列化。
- 验证：`:compiler:frontend:test --tests "org.cangnova.cangjie.frontend.pipeline.CjmpTwoPhaseCompilationTest"`，BUILD SUCCESSFUL；Kotlin parity gate ACCEPT。官方 v1.1.3 行为依据及 Kotlin metadata CLI 配置对位见框架审查计划 §P8/H3。
- H3 从 0/3 更新为 3/3，增加 `1/70`。复算：`32.0714285714 + 1 = 33.0714285714 / 70 = 47.24%`，剩余 **52.76%**；整项闭环 **29/70**，41 项未完全闭环（10 项有可计分部分、31 项尚无可计分子要求）。P0 取证、P10 最终门禁及 P0–P10 总体验收仍开放。

### 2026-10-13 H4 CJO common 结构化诊断闭环

- H4 从 1/4 更新为 4/4：反序列化声明位置由统一 `CfirCjoDeclarationSourceElement` 承载；源码与 CJO common 都由 `CfirCjmpCommonSideChecker` 使用同一配对事实和 `CfirErrors` 报告；删除 `CjmpDeserializedCommonSideReporter`；`CfirCjmpCommonSideFacts` 只返回占用声明事实，不再生成诊断文案或参数字符串。
- 前端仅将本轮新增、锚定在 `CjBinarySourceElement` 的结构化诊断投影到 CLI 消息流。端到端回归核对诊断工厂、级别、渲染文案、CJO 原始文件/行/列，以及 CLI 恰好输出一次；覆盖 NOT_MATCHED 与多重实现两种诊断。
- 验证通过：`CjmpTwoPhaseCompilationTest` 41/41、`CfirCjmpEnumConstructorPlanTest` 20/20、`CfirCjmpMixedEnumCandidateTest` 9/9；三个测试套件均 0 失败、0 错误、0 跳过。
- 按原 70 项等权及条目内子项比例，H4 增加 `3/4` 项分值：`33.0714285714 + 0.75 = 33.8214285714 / 70 = 48.32%`，剩余 **51.68%**；整项闭环 **30/70**，40 项尚未整项闭环（9 项有可计分部分、31 项尚无可计分子要求）。H8 的 IDE/LL/Analysis API 共享诊断通道、H11 的全链路锚点一致性及 P0–P10 总体验收仍开放。

### 2026-10-13 H5 common CJO features/options 加载门闭环

- common CJO 身份现在同时要求路径属于显式配置的 common-part CJO，以及其 `ModuleData` 属于 `dependsOn` 模块；features/options 加载门不再从 CJO header 的 CJMP 位、features 或 options 内容推断 common 身份。普通 classpath 上的 CJMP CJO 因此不触发 common-part 加载门。
- 新增真实 common 与 specific CJO 同处普通 classpath 的端到端回归，覆盖 features/options 内容不匹配但不得触发加载门的情形；显式 common 输入的 features/options 错误与缺失 options 警告继续作为正向控制。官方 alpha.20 common preload 门依据及 Kotlin path-to-module/refinement 框架对位已复核，审查 ACCEPT。
- 验证通过：`:compiler:frontend:test --tests "org.cangnova.cangjie.frontend.pipeline.CjmpTwoPhaseCompilationTest"` 42/42；`:cfir:cfir-serialization:test --tests "org.cangnova.cangjie.cfir.serialization.cjo.CjmpCommonPartCjoTest"` 9/9；均为 0 失败、0 错误、0 跳过。
- H5 两项验收全部闭环，增加 `1/70`。按原 70 项等权及条目内子项比例：`33.8214285714 + 1 = 34.8214285714 / 70 = 49.74%`，剩余 **50.26%**；整项闭环 **31/70**，39 项未整项闭环（9 项有可计分部分、30 项尚无可计分子要求）。H8、H11、P0–P10 总体验收仍开放。

### 2026-10-13 H6 语言版本加载门

- `CjmpLanguageFeatureGate` 成为 CJMP 语言版本判定入口；声明/解析、common 输入、反序列化加载和 CJO 格式策略都通过它选择行为。features/options 从 v1.2.0-alpha.20 启用，CJO 格式兼容从 v1.3.0-alpha.05 启用。
- `CjoFormatVersionPolicy` 使用实际编译语言设置；格式版本门仅应用于显式 common-part CJO，普通 classpath CJO 不受 common-part 格式门影响，反编译读取采用独立策略。旧 positional `inputChirFiles` 的 specific-link 判据与生产 CHIR 消费尚未接通。
- 验证通过：`:cfir:cfir-serialization:test --tests "org.cangnova.cangjie.cfir.serialization.cjo.CjmpCommonPartCjoTest"` 10/10；`:compiler:frontend:test --tests "org.cangnova.cangjie.frontend.pipeline.CjmpTwoPhaseCompilationTest"` 43/43；`:analysis:low-level-api-cfir:compileKotlin :analysis:decompiled:decompiler-to-file-stubs:compileKotlin` BUILD SUCCESSFUL。代码提交 `a176efc95`。
- H6 从 4/7 更新为 6/7，增加 `2/7` 个条目分值。复算：`34.8214285714 + 2/7 = 35.1071428571 / 70 = 50.15%`，剩余 **49.85%**；整项闭环仍为 **31/70**，39 项未完全闭环（9 项有可计分部分、30 项尚无可计分子要求）。H6 余下 positional driver/CHIR 消费要求、H8、H11、P0–P10 总体验收仍开放。

### 2026-10-13 H10 CJO 声明名称共享定位闭环

- CJO producer 改用共享 `ACTUAL_DECLARATION_NAME` 的精确查询；PSI 与 LightTree 共用名称 token 范围，位置和访问器 `get`/`set` identifier 文本取自同一范围。无名称 token 时不使用诊断整声明回退生成位置。共享 LightTree owner 增加 `OPERATION_NAME` 和 get/set token 支持。
- 独立框架复审 ACCEPT。官方本地源码确认 `ParseDecl.cpp` 将 accessor 的 get/set token 记录为 identifier，`ASTWriter.cpp` 序列化该 identifier 与 `GetIdentifierPos()`。
- 定向验证：CfirMacroAnnotationSourceModuleTest 10/10（含本次新增 5 项），CfirDeclarationModeCheckersTest 13/13；`git diff --check` 通过。
- H10 从 1/2 到 2/2，增加 `0.5` 个方案分值。复算：`35.1071428571 + 0.5 = 35.6071428571 / 70 = 50.87%`，剩余 **49.13%**；整项闭环 **32/70**，38 项未完全闭环（8 项有可计分部分、30 项尚无可计分子要求）。P0、H6 剩余项、H8、H11 及 P0–P10 总体验收仍开放。

### 2026-10-13 H11 CJO 相关诊断定位统一闭环

- CJO 与源码声明的相关说明统一由 `CfirDeclaration.relatedInformation` 构造；源码路径按共享名称定位恢复真实 PSI/LightTree token，CJO 路径使用序列化的 `identifierPos`，缺少位置时不创建伪位置。
- 泛型 `extend` 的声明名称锚点统一为类型参数列表的 `<`；非泛型 `extend` 锚定接收者类型首 token。覆盖 PSI、LightTree、CJO 序列化元数据和 Analysis API 的 PSI 导航及范围。
- 定向验证：`:cfir:analysis-tests:test --tests "*CfirMacroAnnotationSourceModuleTest"`，14/14；`:analysis:analysis-api-cfir:test --tests "*AnalysisApiCfirDiagnosticsTest.extendCheckSequencePeerNote"`，1/1。独立框架复审 ACCEPT。
- H11 从 1/3 更新为 3/3，增加 `2/3` 个方案分值。复算：`35.6071428571 + 2/3 = 36.2738095238 / 70 = 51.82%`，剩余 **48.18%**；整项闭环 **33/70**，37 项未完全闭环（7 项有可计分部分、30 项尚无可计分子要求）。P0、H6 剩余项、H8 及 P0–P10 总体验收仍开放。

### 2026-10-13 H8 加载诊断共享通道闭环

- 加载门产生结构化诊断事实，由 `CfirDeserializedSymbolProvider` 持有并经 CFIR/LL 组合 provider 传递；`CfirImportsChecker` 是 CLI 与 LL/Analysis API 文件诊断共用的报告入口，不再依赖 CLI session 组件或 pipeline 字符串旁路。
- CLI `CjmpTwoPhaseCompilationTest` 与 LL `CfirCjmpLoadDiagnosticsTest` 定向验证通过。LL 回归使用真实 CJO 包名拒载，确认诊断落在 import 包路径且不额外退化为 `CFIR_UNRESOLVED_IMPORT`。
- H8 从 1/3 更新为 3/3，增加 `2/3` 个方案分值。复算：`36.2738095238 + 2/3 = 36.9404761905 / 70 = 52.77%`，剩余 **47.23%**；整项闭环 **34/70**，36 项未完全闭环（6 项有可计分部分、30 项尚无可计分子要求）。P0、H6 剩余项及 P0–P10 总体验收仍开放。

### 2026-10-13 H8 复审更正

- Kotlin parity 复审确认 `a6cffb268` 已补齐七种 CJMP CJO 加载诊断的 Analysis API 类型与转换器；新增 `collectCjmpLoadDiagnostics` 通过真实 `collectDiagnostics` 测试，验证一个 package-mismatch 诊断的类型、级别、参数、PSI 锚点及 unresolved-import 抑制。
- 同一复审拒绝将 H8 视为完整闭环：`LLBinaryOriginLibrarySymbolProviderFactory` 未把显式 common CJO 路径交给 `CjoManager`，也未按路径提供 depends-on `ModuleData`；因此 IDE/LL 生产模块图中的 common CJO 版本/features/options 加载门没有实际输入链。现有 LL 和 API 测试使用人工注入的普通库 provider，不能证明该生产链路。
- H8 按三项子要求由 3/3 更正为 2/3。原 70 项等权、子项比例下，当前为 `36.2738095238 + 1/3 = 36.6071428571 / 70 = 52.30%`，剩余 **47.70%**；整项闭环 **33/70**，37 项未整项闭环（7 项有可计分部分、30 项尚无可计分子要求）。H8 的 IDE/LL 显式 common CJO 生产加载链、P0、H6 剩余项及 P0–P10 总体验收仍开放。

### 2026-10-13 H7 CLI 参数与 package features 接线闭环

- CLI 参数描述以 schema 声明 `-g` 与 `-O`，短选项值消费由通用参数解析器按声明处理；前端将 debug 与类型化优化级别写入 CJMP 配置，common CJO 生产/加载共享同一优化级别定义，未知序列化值返回结构化不匹配诊断。
- common package features 从 `CfirFile.featuresDirective` 写入 CJO；specific package features 在 PSI 与 LightTree 两种 raw-CFIR 前端中安装到包级 session 设置。`CjmpTwoPhaseCompilationTest` 覆盖两种前端，CLI 端到端测试覆盖默认值、匹配与 mismatch。
- 验证通过：`:cfir:cfir-serialization:test --tests "*CjmpCommonPartCjoTest*"`、`:compiler:cli:test --tests "*CangJieCLICompilerTest*"`、`:compiler:frontend:test --tests "*CjmpTwoPhaseCompilationTest*"`；独立复审 ACCEPT。
- H7 从 1/4 更新为 4/4，增加 `3/4` 个条目分值。复算：`36.6071428571 + 0.75 = 37.3571428571 / 70 = 53.37%`，剩余 **46.63%**；整项闭环 **34/70**，36 项未整项闭环（6 项有可计分部分、30 项尚无可计分子要求）。P0、H6 positional driver/CHIR 消费、H8 IDE/LL 显式 common CJO 生产加载链及 P0–P10 总体验收仍开放。

### 2026-10-13 H8 consumer-session 加载门闭环

- LL binary library provider 的 `CjoManager` 使用 `DeferredToConsumerSession`，不再按可被多个消费端共享的库 session 语言设置提前拒绝 common CJO。消费端诊断入口先按 consumer `ModuleDataProvider` 将 CJO 来源路径归属到 depends-on 模块，再用消费端语言版本、package features、debug 与 opt-level 执行加载门。
- 新增序列化策略测试和 LL 生产图回归：1.3.0-alpha.05 source consumer 使用默认较旧语言设置的共享 library provider 时，仍产生 `CJO_VERSION`。`:cfir:cfir-serialization:test --tests "*CjmpCommonPartCjoTest"` 与 `:analysis:low-level-api-cfir:test --tests "*CfirCjmpLlBinaryModuleGraphTest" --tests "*CfirCjmpLoadDiagnosticsTest"` 均 BUILD SUCCESSFUL；Kotlin parity 复审 ACCEPT。
- H8 从 2/3 更新为 3/3，增加 `1/3` 个方案分值。按 H7 已确认基数复算：`37.3571428571 + 1/3 = 37.6904761904 / 70 = 53.84%`，剩余 **46.16%**；整项闭环 **35/70**，35 项未整项闭环（5 项有可计分部分、30 项尚无可计分子要求）。P0、H6 positional driver/CHIR 消费及 P0–P10 总体验收仍开放。

### 2026-10-14 H9 specific CJO 合并视图重导出闭环

- specific CJO producer 从 `CfirCjmpFamilySnapshot` 取得导出声明图，并通过已加载 CJO 快照重建未被 specific 对应物遮蔽的 common 声明。包内 declaration/type/expression/file 引用按输出池重映射；generic owner 的 common `T` 对应到 specific `U`。
- 两阶段端到端回归覆盖 common CJO 中的 Block 局部声明、局部变量 initializer 与返回引用，并验证它们在 specific CJO 中指向正确的当前包索引；另一回归验证 common initializer 调用被 specific 实现遮蔽后，其调用目标映射到 specific 声明。后续 consumer 重新加载该 specific CJO 成功。
- CJO Writer 新增 Lambda desugars 必须指向 `FuncDecl` 的共享 FunctionBody 校验和负例。`:cfir:cfir-serialization:test --tests "*CjoPackageWriterTest"` 23/23；`:compiler:frontend:test --tests "org.cangnova.cangjie.frontend.pipeline.CjmpTwoPhaseCompilationTest"` 49/49；独立框架复审 ACCEPT。
- H9 从 0/2 更新为 2/2，增加 `1/70`。复算：`37.6904761904 + 1 = 38.6904761904 / 70 = 55.27%`，剩余 **44.73%**；整项闭环 **36/70**，34 项未整项闭环（5 项有可计分部分、29 项尚无可计分子要求）。H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 I1 推断返回类型错误树与理想类型替换闭环

- 显式 `return` 候选过滤与尾表达式错误传播统一使用递归 `containsErrorType()`；含嵌套错误的候选不会进入 common-supertype join，尾部嵌套错误保留原类型树并阻止派生 join 失败诊断。
- 在 block 汇总类型前及显式 return 结果完成后按官方边界原位默认化有效表达式的 ideal 类型。含错误的类型树跳过默认化，保持非法 tuple 中的有效子项不变，并维持父 block 缓存与表达式节点一致。
- 新增三项回归：嵌套错误显式返回不污染有效尾值、嵌套错误尾值传播、有效显式返回及 block/尾表达式同步默认化。验证：`:cfir:analysis-tests:test --tests "*CfirMacroAnnotationSourceModuleTest"` 17/17；`git diff --check` 通过；基于官方 `IsTyCorrect` / `ReplaceIdealTy` 源码的 parity 审查 ACCEPT。
- I1 从 0/2 更新为 2/2，增加 `1/70`。复算：`38.6904761904 + 1 = 39.6904761904 / 70 = 56.70%`，剩余 **43.30%**；整项闭环 **37/70**，33 项未整项闭环（5 项有可计分部分、28 项尚无可计分子要求）。H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 I2 package qualifier 歧义单次解析闭环

- 包限定符解析使用显式结果区分唯一包、歧义包与未解析导入；调用解析器统一物化结果，表达式与类型解析路径穷尽处理，不再把歧义错误引用重置后按普通名称重新解析。
- 新增同名 package alias 歧义回归，验证 PSI 与 LightTree 均只报告限定符上的 `AMBIGUOUS_USE`，不会级联到成员选择。`:cfir:resolve:compileKotlin`、resolve 定向测试及 LLT PSI/LightTree 定向测试通过（12/12）；独立框架复审 ACCEPT。
- I2 从 0/2 更新为 2/2，增加 `1/70`。复算：`39.6904761904 + 1 = 40.6904761904 / 70 = 58.13%`，剩余 **41.87%**；整项闭环 **38/70**，32 项未整项闭环（5 项有可计分部分、27 项尚无可计分子要求）。H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 I3 删除不可达的二进制来源类型解析分支

- 删除 `CfirTypeResolver` 中仅由测试伪造的 `CjBinarySourceElement` 限定名分支。生产 CJO/stub 反序列化直接构造已解析类型引用；源码类型引用由 PSI/LightTree 转换并按真实分类器查找路径解析。
- typealias expansion 单测改为 LightTree 来源的单段类型引用与根 `ClassId`，继续覆盖局部关闭展开、启用展开和全局禁用展开三种语义。`:cfir:resolve:test --tests "*CfirTypeResolverTypeAliasExpansionTest"` BUILD SUCCESSFUL；独立框架审查 ACCEPT。
- I3 从 0/2 更新为 2/2，增加 `1/70`。复算：`40.6904761904 + 1 = 41.6904761904 / 70 = 59.56%`，剩余 **40.44%**；整项闭环 **39/70**，31 项未整项闭环（5 项有可计分部分、26 项尚无可计分子要求）。I4、I5、H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 I4 import binding owner-session 闭环

- import binding 由文件 owner session 发布；binding 仅保留导入 namespace/name 与稳定目标身份，class/callable symbols 由消费 session 的 provider 重新物化。文件 scopes、tower、reachability、checkers、package qualifier 和 Analysis API import references 使用此 owner-aware 读取路径。
- LL 删除 foreign-file 的 consumer-session 补录。IMPORTS transformer 在遍历/推进声明前校验 file owner；测试覆盖拒绝前不改变 foreign file 与子声明阶段。
- 定向测试通过：resolve `CfirCjmpTypeCandidateCollectorTest`、LightTree `CfirOrganizationReexportTest`、Analysis API `AnalysisApiImport*`、LL `CfirCjmpDanglingImportOwnershipTest`；最后一项 1/1。独立框架复审 ACCEPT。
- I4 从 0/2 更新为 2/2，增加 `1/70`。复算：`41.6904761904 + 1 = 42.6904761904 / 70 = 60.99%`，剩余 **39.01%**；整项闭环 **40/70**，30 项未整项闭环（5 项有可计分部分、25 项尚无可计分子要求）。I5、H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 I5 coneTypeSafe resolved-ref 契约闭环

- `coneTypeSafe` 只接受 `CfirResolvedTypeRef` 并同步收窄 contract/KDoc，删除对仓颉生产构造路径不存在的 `ResolvedImplicitTypeRef` 的泛型解包。Kotlin FIR 对位同样只处理 `FirResolvedTypeRef`；resolved implicit 包装若需消费，由专门路径显式解包。
- CJMP 返回类型状态测试改用生产可达的 resolved type、unresolved implicit type、Unit 与 error type。`:cfir:resolve:test --tests "*CfirCjmpReturnTypeStateTest"` 4/4 通过，`cfir-tree` 目标 Kotlin 源码编译通过；独立框架复审 ACCEPT。
- I5 从 0/1 更新为 1/1，增加 `1/70`。复算：`42.6904761904 + 1 = 43.6904761904 / 70 = 62.41%`，剩余 **37.59%**；整项闭环 **41/70**，29 项未整项闭环（5 项有可计分部分、24 项尚无可计分子要求）。H6 positional driver/CHIR 消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 H14 生产宏展开调试输出复核

- 当前工作树的 `MacroExpandPhase.kt` 不再包含 `PROBE-EXE` 或无条件 `System.err.println`；`git log -S'PROBE-EXE'` 确认该行由提交 `170ae3499` 删除。H14 单项验收闭环。
- 按原 70 项等权复算：`43.6904761904 + 1 = 44.6904761904 / 70 = 63.84%`，剩余 **36.16%**；整项闭环 **42/70**，28 项未整项闭环（5 项有可计分部分、23 项尚无可计分子要求）。H6 positional driver/CHIR 生产消费、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-14 H6 v1.1.3 CHIR wire-envelope 基础

- `chir:chir-tree` 新增版本化 opaque wire-envelope/index view，保留官方原始字节、根元数据、四个索引域的一基 ID 与 union tag；不把官方表伪装成仓内 `ChirPackage`，不宣称完成嵌套图/跨表 ID 验证或生产导入。
- 本地官方 v1.1.3 `CHIRSerializer.cpp` 使用 `builder.Finish(serializedPackage)`，实际产物没有 `CHIR` identifier；`CHIRDeserializer.cpp` 的 `VerifyBuffer<CHIRPackage>()` 同样不要求 identifier。FlatBuffers Java 25.2.10 没有 `Verifier` 类型，因此不能把 schema 中的 identifier 声明当成产物约定，也不能把当前浅层读取当成官方 verifier。
- 独立 Kotlin parity 复审 **ACCEPT，仅限 opaque wire-envelope/index view**。新增由官方 cjc 1.1.3 `--experimental --output-type=chir` 实际生成、与 CJO 同次编译的 RAW fixture；`ToCHIR::Run` 的 `OutputMode::CHIR` 分支直接写 `Phase::RAW`，不是 `--emit-chir=raw` 的普通发射模式。wire-envelope 定向测试实际执行 5/5。H6 分值不变：完整图验证、内部语义导入、positional CLI 消费、CJMP 合并及 backend 仍开放，不增加整体进度。

### 2026-10-14 H6 旧版位置 CHIR 与 common CJO 配对约束

- 抽象前端 CLI 对 v1.1.x positional `.chir` 输入增加 common-part CJO 必需约束；保留多个 CHIR 路径的独立收集，不在参数层冒充生产 consumer 的单文件限制。先完成各输入路径检查，再报告缺少 CJO，避免协议错误遮盖无效/不可读路径诊断。
- CLI 定向测试 `:compiler:cli:test --tests "*CangJieCLICompilerTest*"` 28/28 通过，包含缺 CJO、错误路径、符号链接及多 CHIR 角色测试。提交 `a8cf45447`。
- 此项只落实 driver 参数角色约束。仓内仍没有生产 `.chir` 反序列化/导入、specific 与 common CHIR 合并及 backend 调用链；不据此计入 H6 的最后一项分值，也不改变总体 **63.84%**（**42/70** 项整项闭环）。

### 2026-10-14 E14 主构造器参数角色匹配版本门

- CJMP 参数角色匹配现作为独立 `LanguageFeature`，支持有序、半开且互不重叠的默认启用版本区间；根据本地官方源码与已登记的49个语言版本身份，精确启用 `[1.1.0-alpha.34, 1.1.0-alpha.66)` 和 `[1.1.0-alpha.68, 1.2.0-alpha.20)`。alpha.66 关闭、alpha.68 恢复、alpha.20 再关闭，未错误地套用单调 `sinceVersion`。
- 专用 feature 经 raw-CFIR 配置投影传入共享 parser；只有有效编译模式下的主构造器参数角色事实受此门控制。ordinary function 与 secondary constructor 参数仍只接受语法层已有规则，不产生 CJMP 语义角色比较。
- 验证通过：`:common:test --tests "org.cangnova.cangjie.LanguageVersionSettingsTest"`（49版本矩阵）、`:cfir:raw-cfir:raw-cfir-common:test --tests "org.cangnova.cangjie.cfir.builder.CjmpParsingContextTest"`、`:psi:test --tests "*CjmpDeclarationRulesParsingTest" --tests "*ParameterModifierDiagnosticsParsingTest" --tests "*ParsingFileCopyTest"`；定向测试无失败。独立框架模型与 parser 规则复审均 ACCEPT。
- **计分归因更正**：参数角色的非单调版本门不属于原 E14 六项，作为补充实现记录，不单独增加总分。总分仍为 **64.08%**，因为原 E14 中“两个 parse 条件差异”这一项已由共享 parser 修正并通过 PSI/LightTree 定向测试，连同此前已完成的 file-part 统一，E14 为 `2/6`。参数版本门覆盖全部49个已登记版本并通过其专用测试，但不改变原70项口径；整项闭环仍为 **42/70**。

### 2026-10-14 E14 CommonSideFacts 接口边界

- `CfirCjmpCommonSideFacts` 已由公开具体 `object` 改为接口；算法保留在私有默认实现中，公开默认实例以接口类型暴露。CFIR checker 和直接测试调用已迁移到接口实例，全局搜索无旧静态调用残留。
- `:cfir:cfir-tree:compileKotlin :cfir:checkers:compileKotlin`、`:cfir:resolve:test --tests "*CfirCjmpEnumConstructorPlanTest*"`、`:analysis:low-level-api-cfir:test --tests "*CfirCjmpMixedEnumCandidateTest*"` 均通过；独立接口边界复审 ACCEPT。
- 诊断格式化 helper 仍位于 `CfirCommonSpecificChecker`，尚未迁入诊断 renderer，因此原 E14“接口/渲染分层”合并项尚未闭环；本次不增加70项完成分，总体仍为 **64.08%**（**42/70** 项整项闭环）。

### 2026-10-15 E14 构造器修饰符目标与诊断顺序

- `ModifierTarget` 以 `ConstructorRole` 保留主/次构造器身份；static initializer 保留次构造器角色，并通过构造工厂与不变量禁止角色落在非声明头目标。`actualTargetsFor` 先识别 primary，再处理 static，primary 不会被误归为 static initializer。
- 移除 `CfirModifierChecker` 的 primary CJMP 特判，目标表按角色判定。修饰符逐项按 compatibility→direct target→parent target 处理；非法 direct target 不参与 pair 检查，避免目标错误被全局 pair 表遮盖，同时保持与 Kotlin FIR 的逐项诊断顺序。`PROTECTED` 也加入 static initializer 目标，static 与四种 visibility 的冲突均可到达。
- 修正 COMMON 模式中 `specific init()` 的无效测试用例；回归覆盖 primary common/private、specific primary、非法 primary modifier 组合、primary pair 与后续非法目标诊断顺序、secondary visibility pair、static 与四种 visibility。主构造器错误恢复不再把 fake implicit primary 计为第二个源码主构造器。
- 定向验证：`:cfir:checkers:compileKotlin` 与构造器/修饰符 PSI、LightTree 分析测试通过；`CfirAnalysisDiagnostics2` 的 Modifier 和 CommonSpecific 切片通过。官方 Cangjie v1.1.3 与 Kotlin FIR 独立复审均 **ACCEPT**。
- E14 从 `2/6` 更新为 `3/6`。按原 70 项口径增加 `1/6` 子项：总体 **64.32%**，剩余 **35.68%**；整项闭环仍为 **42/70**，28 项未整项闭环（5 项有可计分部分、23 项尚无可计分子要求）。E14 的诊断参数、统一版本门及诊断 renderer 分层仍开放；P0 取证和 P0–P10 总体验收仍开放。

### 2026-10-15 E14 CJMP 诊断参数与消息对齐

- 按本地官方 Cangjie v1.1.3 对齐实参语义：`COMMON_GENERIC_FROZEN_NOT_SUPPORTED` 传声明标识符；`SPECIFIC_HAS_DUPLICATE_EXTENSIONS` 传 `extendedType->ToString()` 对应的源码类型文本（保留类型实参、不使用含包路径的 Cone 调试字符串）；`SPECIFIC_HAS_DIFFERENT_KIND` 按 `CLASS_KIND` mismatch 选取真实 common 对端，不再把 specific 自身作为错误回退参数。
- 诊断定义同步将重复扩展参数从 `Name` 改为 `String`，冻结诊断参数改名为 `declarationName`，并重新生成 Cfir 与 Analysis API 诊断接口。修复 MessageFormat 消耗 `'specific'` / `'common'` 字面引号的问题。
- 新增三条诊断参数/消息测试，通过；`CfirAnalysisDiagnostics2` 的 CommonSpecific E2E LightTree 与 PSI 切片通过，其中重复扩展 fixture 在两条入口均执行通过。官方 cjc 源码审查 **ACCEPT**，最终独立 diff 审查 **ACCEPT**。
- E14 从 `3/6` 更新为 `4/6`。按原 70 项口径增加 `1/6` 子项：总体 **64.56%**，剩余 **35.44%**；整项闭环仍为 **42/70**，28 项未整项闭环（5 项有可计分部分、23 项尚无可计分子要求）。E14 统一版本门与诊断 renderer 分层仍开放；P0 取证和 P0–P10 总体验收仍开放。

### 2026-10-15 E14 checker 版本门统一入口

- checker 内四处对 `CommonSpecificDeclarations` 的非上报型版本判断统一委托 `CjmpGate.isVersionSupported`；组合门继续按版本与编译模式短路，上报型版本入口仍通过 `requireVersionSupport`。raw-CFIR、CFIR tree 和 resolve 的低层判断留在各自可依赖的语言特性门，未引入跨模块反向依赖。
- `:cfir:checkers:compileKotlin` 及 `CfirAnalysisDiagnostics2` 的 Langver/feature-override PSI 与 LightTree 目标用例通过；WithoutAliasExpansion 两项由其既有 fixture configurator 按设计跳过。独立框架复审 ACCEPT。
- E14 从 `4/6` 更新为 `5/6`，增加 `1/6` 子项。按原70项等权与条目内子项比例复算：**64.80%**，剩余 **35.20%**；整项闭环仍为 **42/70**，28 项未整项闭环（5 项有可计分部分、23 项尚无可计分子要求）。E14 的诊断 renderer 分层、P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-15 E14 CJMP 诊断 renderer 分层闭环

- CJMP 诊断载荷改为 CFIR 内部结构化参数；checker 传递声明、种类、方向和类型等语义事实，`cfir:diagnostic-renderers` 负责统一生成消息。Analysis API 转换器在边界渲染为公开 `String`，不泄漏 CFIR 类型。
- 修复 unresolved extend 的错误类型渲染：`CfirErrorTypeRef` 继承 `CfirResolvedTypeRef`，必须先识别错误引用并读取保留的源码类型文本，不能把错误 Cone 当成成功解析类型渲染。
- 定向验证通过：CJMP 诊断参数测试 9/9；`CfirAnalysisDiagnostics2` LightTree 与 PSI 的 DuplicateSpecific、OrphanSpecific、KindMismatchClassInterface、EnumConstructorMissing 共 8/8。独立 Kotlin/官方语义增量复审 **ACCEPT**。
- E14 从 `5/6` 更新为 `6/6` 并整项闭环。按原70项口径复算：**65.04%**，剩余 **34.96%**；整项闭环 **43/70**，27 项未整项闭环（4 项有可计分部分、23 项尚无可计分子要求）。P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-15 H9 多 HMPP 来源身份与初始化依赖补强

- 对 H9 已计分的 specific CJO 合并视图增加 HMPP 完整性修复：根及成员仅从 `CfirCjmpFamilySnapshot` 的导出图取得；同一 common source/CJO 在多 session 中按稳定来源身份归并；引用闭包优先将 common 声明索引重映射至 specific 对应项。
- 回归覆盖重复 common CJO、重复 common source owner/member，以及 common 字段初始化依赖指向 specific 替代字段。当前 `CjmpTwoPhaseCompilationTest` 报告为 52/52；独立增量复审 **ACCEPT**。复跑目标命令命中 UP-TO-DATE。
- 同模块的 `CjdSidecarParserTest.testSignaturesAndNestedTypes` 单项复跑失败，原因是测试期望 unnamed-after-named 语法诊断而实际为空；这是 parser/CJD 路径的待查问题，不改变 H9 结果。
- H9 已在 2026-10-14 按 `2/2` 计入完成度；本次是该项后续正确性补强，不重复加分。总体仍为 **65.04%**（**43/70** 项整项闭环），剩余 **34.96%**；27 项未整项闭环（4 项有部分分、23 项尚无可计分子要求）。P0 取证及 P0–P10 总体验收仍开放。

### 2026-10-15 CJD sidecar 语法诊断双树一致性

- 官方 v1.1.3 语法确认 `x!:` 后的普通 `cb:` 必须产生 unnamed-after-named 诊断；原签名测试把非法顺序当作无错误输入。有效签名修为 `cb!:`，另加合法与非法顺序对照回归。
- CJD PSI 快照现在从 `PsiErrorElement` 读取 token/source-range 错误节点的真实 `reportedRange`；LightTree 快照按同一节点类型的范围元数据归一化，并保留通用语法错误及 CJMP 文件角色错误。抽取器只发布一次语法诊断。
- `:cfir:cfir-serialization:test --tests "org.cangnova.cangjie.cfir.serialization.cjd.CjdSidecarParserTest"` 通过：13 passed、1 skipped、0 failed；官方 Cangjie v1.1.3 语义复核与独立 parity gate **ACCEPT**。
- 该 CJD 快照正确性修复不对应原 A1–J1/70 项的新增计分要求，因此不改变总体完成度：**65.04%（43/70）**，剩余 **34.96%**；27 项未整项闭环（4 项部分完成、23 项无可计分子项）。P0 取证、H6 positional driver/CHIR 生产消费及 P0–P10 总体验收仍开放。

### 2026-10-16 H6 官方 CHIR 语义导入复核

- 复核官方 v1.1.3 根表 union tag/value 向量后更正 fixture 规模：TYPE 1,258、VALUE 2,858、EXPRESSION 1,410、DEFINITION 190，共 5,716 个顶层项；旧统计漏计 6 个 UnaryExpression。后续 CHIR importer 只构造按 identity 选中的函数闭包，放在 `chir/cjmp-linker`，未覆盖完整 definitions/package members/全部 union variants，递归类型仍拒绝。当前 importer 测试不能证明完整官方图进入仓内 validator。
- 该子集实现不足以满足 H6 原验收，也不新增任何原 70 项计分。总体保持 **65.04%**（43 项整项闭环，4 项部分计分，23 项无可计分子项），剩余 **34.96%**。完整语义转换应先在 `chir-tree` 按四个独立 ID 域进行两阶段引用恢复和全图校验；actualization、生产 CLI→LLVM 调度与端到端 common 调用仍开放。

### 2026-10-16 H6 完整官方语义图转换基础

- 提交 `761b72f25` 将官方 v1.1.3 四个顶层 ID 域、全部 5,716 个表及其嵌套字段、union、字节和跨域引用转换为完整 `ChirSourceSemanticGraph`；两阶段身份登记后验证根向量、节点和递归引用闭包。新增真实官方 RAW fixture 全图断言及缺失引用拒绝用例。
- 本次只建立完整源图层，未把 5,716 项映射进 `ChirPackage` 的完整 declarations/members/CFG，也未调用现有 `DefaultChirValidator.validatePackage`；生产加载、actualization、driver/backend 和端到端 common 调用仍未完成。`:chir:chir-tree:test --tests "*OfficialChirV113SemanticPackageDecoderTest*"` 已通过，7/7。首次运行发现官方图中 ID 0 表示可选引用缺失，按语义转换为 NullValue 后通过。
- 选中函数 importer 的定向测试随后通过 2/2；将 side-effect STORE 和 RAW_ARRAY_LITERAL_INIT 映射为仓内无结果表达式，并保留仓内校验要求的 STORE_ELEMENT_BY_NAME Unit 结果。`:compiler:jvm-codegen:test` 通过。该 importer 测试仍仅覆盖按 identity 选择的函数切片，不作为 H6 完整包导入证据。
- 因尚未满足 H6 的完整仓内包导入验收，本次不增加原 70 项分值。总体仍为 **65.04%**（43 项整项闭环，4 项部分计分，23 项尚无可计分子项），剩余 **34.96%**。

### 2026-10-16 H6 仓内类型与结果身份模型

- 提交 `47dcdf35d` 为官方包映射补充稳定 nominal 类型身份、完整函数 ABI/vararg、RawArray 维数、VArray 长度、泛型身份、枚举 selector，以及独立表达式结果 VALUE 身份；同步更新 `ChirPackage` codec/validator、actualizer 和 JVM lowering。
- `:chir:chir-tree:test`、`:chir:cjmp-linker:test`、`:compiler:jvm-codegen:test` 全量通过。当前模型仍未由 `chir-tree` 的生产 importer 用于全包转换；全部 definitions/global/imported values/函数和表达式进入 `ChirPackage` 并通过 validator 的证据缺失。
- 所以不计入 H6 或总体完成度：仍为 **65.04%**（43 项整项闭环、4 项部分计分、23 项尚无可计分子项），剩余 **34.96%**。

### 2026-10-16 H6 positional CLI 生产链接线

- 旧版 positional CHIR 输入现在进入生产 `LegacyCjmpCompilationDriver`：消费前端 CFIR 产物，转换 specific CHIR，导入 common CHIR，执行跨模块 actualization 与包校验，再调用 LLVM 后端；成功路径最后才写 `.ll` 与 `.bc`。增加端到端 specific 调用 common 的 CLI 测试，以及跨模块 actualization 回归。
- 后续工作树状态已实现 `DefaultOfficialChirV113ChirPackageImporter.importPackage` 全包转换；完整 common 包函数、变量、类型定义及函数体进入 `ChirPackage` 并通过 `DefaultChirValidator`。`imports every official function in the common package` 及 `links complete official common package before lowering a specific caller` 定向测试通过。后者覆盖完整 package initializer 可达闭包中的 `rawarray.allocate` LLVM IR lowering，因此旧交接记录中的该失败已被当前代码推进解决。
- 本轮当前新增 actualizer 回归通过：跨模块移动的匹配类进入 common 已存在的 specific 目标模块时保留 common-only 与 specific-only 成员。独立审查另发现该目标模块路径遗漏跨模块合并结果，已修复并由回归覆盖。
- `:compiler:cli:compileKotlin`、上述 linker/actualizer 定向测试，以及工作树 `:llvm-interop:llvm-interop-jni:nativeCompile` 和 `aggregateNativeArtifacts` 通过。CLI bitcode 端到端测试仍未通过：JNI 已加载，但 codegen 要求 LLVM 18；`cangjie.llvm.version` 未配置，当前 `llvm.dir` 指向的本机 LLVM 头文件声明版本为 15.0.4，因此尚未获得实际 `.bc` 验收结果。
- 由于真实 positional CLI 尚未成功生成并验证 bitcode，H6 最后一项仍未闭环，本轮不新增原 70 项分值。总体仍为 **65.04%**（43 项整项闭环、4 项部分计分、23 项尚无可计分子项），剩余 **34.96%**。P0/P0–P10 总验收仍开放。

### 2026-10-16 H6 后端 ABI 与失败路径复核

- 两项独立审查后的修复已落地：跨模块 actualizer 在目标模块已存在时也合并 matcher 结果；LLVM 产物写出改为同目录暂存、回滚式提交，避免 `.ll` 成功而 `.bc` 失败留下半成品；CLI 将接受的 `-O0/-O1/-O2/-O3/-Os/-Oz` 级别传给 LLVM pipeline。
- RawArray ABI 复核发现并修复名义类型符号重复包名、component TypeInfo 外部声明漏 `.ti`、Box 的反射名称字段未剥除 wrapper，以及负数组异常对象分配遗漏 8 字节对齐和 TypeInfo 指针头。依据本机只读官方 compiler/runtime 源码交叉验证；未访问 GitHub。新增类型名、分配尺寸、写出事务和链接失败不启动 LLVM / 不落产物的回归测试。
- 定向验证通过：`LlvmArtifactWriterTest`、`CjmpCodegenOptimizationTest`、`LlvmRawArrayRuntimeTest`、`LoweringPipelineIntegrationTest`、CLI linker failure 集成测试，以及 actualizer 和完整官方 common 包链接测试；完整 `:compiler:codegen:test`（94 项，4 项跳过）也通过。测试输入的外部函数已按导入声明建模；移位 count 按官方 CHIR `Int64` 类型生成并转换到 LLVM 左操作数宽度。
- 这些检查未解除 LLVM 18 与本机 LLVM 15.0.4 的版本门，仍缺生产 positional CLI 实际生成并验证 `.bc` 的验收。因此 H6 与原70项评分口径均未闭环或增加分数：总体 **65.04%**（43 项整项闭环、4 项部分计分、23 项尚无可计分子项），剩余 **34.96%**。P0/P0–P10 总验收仍开放。

### 2026-10-16 E10 CFIR 与 parser 诊断分层

- 官方 v1.1.3 parser 对 common class/struct 缺少直接构造器报告 `parse_cjmp_in_common_ctor_required`；独立 `sema_common_open_class_no_init` 的输出被更早的 PARSE 错误类别抑制。仓内 CLI 也在进入 CFIR resolve/check 前停止，但直接 CFIR collector 会运行 checker。
- 删除了 `COMMON_OPEN_CLASS_NO_INIT` 的 CFIR 检查、诊断工厂、renderer、生成 API 和错误名称映射；构造器规则继续由 parser 处理。目标 diagnostics2 说明中也移除此 CFIR 诊断。
- `generateCheckersComponents` 与 `generateDiagnostics` 成功；`:cfir:checkers:compileKotlin`、`:analysis:analysis-api-cfir:compileKotlin` 成功；`:psi:test --tests "*CjmpDeclarationRulesParsingTest*"` 通过（14/14）；目标 common-open 子类 diagnostics2 测试通过（PSI 与 LightTree 各 1 项，另 1 项按配置跳过）。独立 Kotlin parity 审查 **ACCEPT**。
- E10 其余 common/specific abstract 函数与属性、class-level OPEN_ABSTRACT 和重复 extend 检查仍开放，因此 E10 仍为 0/2，原70项完成度不变：**65.04%**（43 项整项闭环、4 项部分计分、23 项尚无可计分子项），剩余 **34.96%**。

### 2026-10-17 H6 positional CLI 实际 bitcode 验收

- 使用真实旧版 positional CHIR CLI 输入，经生产 `LegacyCjmpCompilationDriver` 导入 common CHIR、actualize specific/common 包并调用 LLVM 后端；显式输出 `.bc`，检查 bitcode 魔数，并核对同次写出的 `.ll` 含 actualized 调用目标及预期返回值。
- `:compiler:cli:test --tests "*CangJieCLICompilerTest.legacy positional CHIR compiles a specific call through LLVM and writes bitcode"` 通过。执行时以 LLVM 19 native artifact 与项目要求的 LLVM 18 host compiler 配置，解除此前 LLVM 18/本机 LLVM 15 的环境版本门。
- 该端到端证据满足 H6 最后一项验收：H6 从 6/7 闭环至 7/7，增加 `1/7` 原计划分值。按原70项口径从 **70.76%** 增加 `1/7 ÷ 70`，重算为 **70.96%**（48 项整项闭环、3 项部分计分、19 项尚无可计分子要求），剩余 **29.04%**。P0 跨版本取证与 P0–P10 总体验收仍开放。

### 2026-10-18 H6 String ABI 修复与最终复验

- 独立 codegen 复审提出的缺口已修复：`std.core.String` 的 `RawArray<UInt8>` 字段在 tuple 构造、按名读取和按名写入时按运行时 `ptr addrspace(1)` 布局转换；官方 `NullLiteral` 在导入、CHIR package 往返与 LLVM lowering 中保留独立身份，不再与内容为 `"null"` 的 `StringLiteral` 混淆。
- `:chir:chir-tree:test` 的 CHIR codec/importer 回归及 `:compiler:codegen:test` 的 String/aggregate lowering 定向测试通过。JNI 版本查询改为读取实际链接的 LLVM 头文件版本；`:llvm-interop:llvm-interop-jni:test` 和 `LlvmBackendFactoryTest` 定向验证通过，Windows native artifact 同步包含 `dumpbin /dependents` 确认的 MinGW 运行库。
- positional CLI 端到端测试使用实际 native runtime 重跑后失败：codegen 要求 LLVM 主版本 18，当前工作树链接的 LLVM 为 **15.0.4**。此前仅凭配置属性通过的 bitcode 运行不能满足此版本门，因此不作为 H6 的最后一项验收。
- H6 保持 6/7，按原70项口径为 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求），剩余 **29.24%**。复审代理在提出 String ABI 与 NullLiteral 问题后因额度耗尽退出，修复后尚无新的独立 ACCEPT；P0 跨版本取证及 P0–P10 总体验收仍开放。

### 2026-10-19 P0 CLI/LL alpha 边界测试补充

- 修正 inferred-return CLI 回归：alpha.66 的预期 `CFIR_NOT_MATCHED` 会阻止 pipeline 发布最终 artifact，测试改为核验精确诊断；同时验证兼容的 `inferredSame` 不产生同类诊断。
- 新增 CLI 参数默认值边界：alpha.65 platform 默认值由 parser 拒绝；alpha.66 common 单侧默认值可匹配，双侧默认值进入语义诊断。新增 LL caller-first alpha.66/alpha.68 推断返回类型对照，并将三份历史版本 fixture 的声明角色拼写统一为官方使用的 `platform`。
- 独立框架复审静态 **ACCEPT**。受宿主可用物理内存不足影响，本次新增的 CLI/LL 回归尚未运行，不能计作通过；历史 alpha cjc 二进制仍不可用。该测试补充不改变原70项分值：总体维持 **70.96%**（48 项整项闭环、3 项部分计分、19 项尚无可计分子要求），剩余 **29.04%**；P0 与 P0–P10 总体验收仍开放。

### 2026-10-19 H6 positional CLI 独立复审复算

- 独立复审发现 positional CLI 路径仍有三项未闭环的 CHIR 调用/类型契约：CFIR class-like type lowering 未保留 CHIR 引用可变性；Regular 实例调用没有按虚方法语义生成动态分派上下文；泛型调用未传递实例化类型实参，因而不能满足运行时 TypeInfo ABI。
- 这些缺口使 10 月 17 日的端到端用例不足以证明 H6 最后一项已完成，H6 从 7/7 退回 6/7。按原70项口径撤回 `1/7` 项分值：总体 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求），剩余 **29.24%**。10 月 19 日新增 P0 回归仍未运行，不计为通过；P0 跨版本取证及 P0–P10 总体验收仍开放。

### 2026-10-19 P0/LL 回归复验

- CLI generic parser、parameter default 与 inferred return alpha 边界通过，3/3；LL `CfirCjmpCallerFirstDiagnosticsTest` 通过，12/12；`CfirCjmpImplicitCommonSignatureTest` 通过，9/9。P0 的官方 alpha cjc 源码/二进制取证仍未闭环。
- alpha.66 LL caller-first 回归额外证明 caller 不调用 specific 实现时，common-side 包级 checker 会先稳定 implicit `Bool` 返回类型并完成最终 family 快照。独立 Kotlin FIR 阶段对位与测试语义复核未发现具体缺陷，提交 `6f1ae87ca`。
- 本次验证不改变原70项分值：总体仍为 **70.76%**（47 项整项闭环、4 项部分计分、19 项尚无可计分子要求），剩余 **29.24%**；H6 为 6/7，P0 与 P0–P10 总体验收仍开放。

### 2026-11-02 E7 当前工作树复验

- 2026-11-03 核查原计划 E8：当前 `CfirCommonSpecificChecker` 已把配对快照的 `typeParameterMapping` 传给 `CfirCjmpMatchingContext`，后者将其作为 common 约束替换器输入共享比较器；旧表“没有传外层映射”不是当前源码状态。外层等价约束、更严格外层约束、顶层和类约束共四个 fixture 在 PSI 与 LightTree 入口 8/8 通过，类型别名专用入口 4 项跳过。完整低层 API、跨版本及全量验收未在本次完成，不据此重新计算总进度。
- 2026-11-03 复验原计划 E10/E11：抽象函数和属性由 `CfirMemberBodyDeclarationChecker` 检查；common/specific 抽象成员、open 到 abstract 及属性 mut 优先级三个 fixture 的 PSI 与 LightTree 入口 6/6 通过，类型别名专用入口 3 项跳过。旧表把这些源码项全部列为未实现已不反映当前状态；本次没有复跑计划所列全部两阶段与 CJO 验收，不改变总体计分。
- 2026-11-03 核查原计划 E12：当前已存在共享 `AbstractCjmpChecker`，CFIR 匹配语境委托其计算；collector 按 `MppCheckerKind` 分组，common 侧检查使用 Platform visitor。`AbstractCjmpCheckerTest` 16/16、低层 `CfirCjmpCallerFirstDiagnosticsTest` 17/17 通过。后者测试辅助代码显式设置 session 模式，不代表生产 session 工厂和全图 collector 已完全验收；不改变总体计分。
- 2026-11-03 核查原计划 E13：PSI 和 LightTree raw builder 均将函数/属性事实交给 `CfirImplicitAbstractStatusResolver`。common 与 specific 抽象类成员诊断 fixture 在 PSI、LightTree 入口 4/4 通过，类型别名专用入口 2 项跳过；`DeclarationModeRawCfirStatusTest` 15/15 通过。本次未完成所有版本和完整 STATUS 阶段验收，不改变总体计分。
- 2026-11-03 重新核对计划原始 E7 注解条目：官方 v1.1.3 `CheckCJMPAnnotations.cpp` 的禁止集合与当前 `CjmpAnnotationMatchingPolicy` 对应版本分类一致；`CfirCAnnotationChecker` 和 `CfirCommonSpecificDeclarationChecker` 均已注册，前者不存在旧审计所述的 common/specific 提前跳过。分类策略定向测试 6/6 通过；三个注解诊断 fixture 的 PSI、LightTree 及无别名入口共 9 项中 6 通过、3 跳过。此证据修正旧表中的源码描述，但尚未覆盖所有版本和目标，不据此宣布整项验收。以下文件角色工作与 E7 注解禁用集是不同的待验收问题，不能混为一项。
- 使用 `:cfir:raw-cfir:light-tree2cfir:test --tests '*CjmpFileRoleRawCfirTest*' --no-build-cache --console=plain` 复验：20 项中 18 项通过，`testPsiCommonModeRejectsSpecific` 和 `testPsiSpecificModeRejectsCommon` 失败。LightTree 对应两项通过；不能将其视作 PSI/stub 跨会话角色处理完成。
- `PsiRawCfirBuilder.convertDeclarationStatus` 当前只对宏首根消费拒绝事实，普通声明尚未消费角色检查结果。文件角色事件回放和 stub 快照虽已存在，但尚未接入生产消费；快照完整性、声明身份和目标 session 语境须共同确定，不能直接把 SyntaxOnly 的检查结果当作目标会话的结论。
- 新增 `testSyntaxOnlyPsiUsesEachOwnerSessionForRoleChecks`：同一份先以 SyntaxOnly 加载的 PSI 分别交给 common 和 specific session。单项实测失败：common session 预期 `[isSpecific=false, isUnsafe=false]`，实际 `[true, true]`；specific 分支的断言因前一断言失败尚未执行。LL `LAZY_BODIES` 禁止加载 AST，文件快照可能缺失或为 PARTIAL，因此不能通过强制展开 AST 或按 session 重用已有三态事实解决。
- PSI 定向探针证实惰性函数体的 `Unknown` 按检查顺序位于函数自身和后续顶层声明事件之间；当前展开局部函数不会将该未知事件替换到文件快照。事件关联必须保持检查顺序、内容代次及可用性，不能仅按源码偏移或名字推导身份。针对该边界的回归还检查已发布快照在展开时保持不可变。
- 2026-11-03 复验 `CjmpFileRoleRawCfirTest`：21 项中 18 通过，普通 PSI 两个错误角色和 SyntaxOnly PSI 跨 session 共 3 项失败。共享重放现在对缺失前缀或未知事件保留所有可能文件角色，仅发布所有可能状态一致的接受/拒绝结论，并在状态汇合时记录可确定角色；不完整输入仍为非权威结果。新增测试穷举编译模式、声明角色及全部前置文件角色，并检查部分输入和状态汇合；`:common:test --no-build-cache --console=plain --max-workers=1` 75/75 通过。该能力尚未接入 PSI/stub 的事件身份与诊断发布，不能视为上述 3 项失败已修复。
- 已建立 AST 关键字到解析事务事件的身份关联：节点只接受当前快照中同一对象的事件；增量比较对事件载体和文件结果按事务身份判断，缺失或不同代次返回未知。同值不同事务、比较器、stub 生成和角色事务的定向测试按最终代码复验 11/11 通过。stub 序列化会重建事件对象，仍需保存并验证声明与事件的持久身份；PSI/raw 消费及上面 3 项失败尚未修复。
- 构建后从独立声明 stub 的 `psi.node` 回读来源 AST 的探针触发 IntelliJ `notBoundInExistingAst` 断言，不能通过该方式绑定；探针已移除，原定向测试重新 11/11 通过。项目实际使用的 IntelliJ 253 `DefaultStubBuilder.StubBuildingWalkingVisitor` 提供受保护的 `createStub(parent, node)`，理论上可在平台遍历时同时捕获节点与新 stub；此入口的 Kotlin 可访问性、与平台构建行为的等价性、路径序列化和反序列化验证尚待实测。
- 实测访问器钩子可在实际创建时关联 AST 事件和声明 stub；源文件 stub 现保存结构路径与事件序号，并通过文件快照编码，stub 版本升至 226。定向测试 12/12 通过，覆盖类与成员身份、外部树拒绝、树深复制，以及文件快照反序列化后结合复制子树恢复关联；尚未覆盖所有声明形态和完整 IntelliJ 持久化流程。事件重放尚未接入 PSI/raw 消费，E7 的三项失败仍未修复。
- 核查 parser 证实 SyntaxOnly 的 `specific`、历史 `platform` 与主构造器角色修饰符受不同语法门控制，不能对跨 session 快照一律声明语法等价。stub 事件绑定已增加严格递增和重复事件检查，并在捕获时按检查序号排序；相关 PSI 定向测试 13/13 通过。
- 扩展真实 source stub 覆盖：class、struct、extend 和顶层函数的角色事件均能绑定到所建 stub；`CjmpRoleFileStubTimingTest` 11/11 通过。LL 的 `LAZY_BODIES` 使用 `AstLoadingFilter.disallowTreeLoading`，因此后续 session 语境校验与重放不能依赖展开 PSI AST；事件绑定本身不证明跨版本语法等价。
- 新增快照级角色重放接口，以事件序号关联公共重放结果，并校验事件确实来自当前快照；语法等价性必须由调用方显式提供。PSI 定向测试 15/15 通过，覆盖确定拒绝、语法未知和跨事务事件；该接口尚未接入 PSI/raw 或诊断发布，不能视为 E7 闭环。
- 在 `AstLoadingFilter.disallowTreeLoading` 下，对反序列化文件快照与复制子树执行事件查找和角色重放，测试通过；`CjmpRoleFileStubTimingTest` 12/12 通过。这只验证相关 API 不加载 AST，不证明真实 LL session 已消费该结果，也不证明跨 session 的语法身份等价。
- 新增真实 parser 跨语境对照：同一 `platform func` 在 SyntaxOnly 解析中记录 platform 角色事件，在禁用该历史拼写的编译语境下事件流不同；`CjmpDeclarationRoleParsingTest` 12/12 通过。该反例排除将所有 SyntaxOnly 文件统一当作目标 session 语法等价的方案；仍需针对不同语境建立完整的可验证身份协议。
- PSI 定向测试验证未加载树的文件可在 `AstLoadingFilter.disallowTreeLoading` 下通过 `viewProvider.contents` 读取文本，`CjmpRoleFileStubTimingTest` 13/13 通过。临时探针发现测试基础设施通过 `LightVirtualFile` 创建的 PSI 文件在文档修改后 `PsiDocumentManager.isCommitted` 仍返回 true；探针已移除，不能依赖该标志单独证明所有文件的文本与 stub 同代。普通磁盘虚拟文件、未保存文档、dangling/copy 和并发修改的代次协议尚待验证。
- 2026-11-04 当前工作树再次执行 `CjmpFileRoleRawCfirTest`：21 项中 18 通过，普通 PSI 错误角色两项及 SyntaxOnly 跨 session 一项失败。只读复核确认 `discardCollapsedChildren` 将区域内每个已有事件分别改成 `Unknown`，且 lazy 重解析使用独立 journal；一个折叠区域不保证只对应一个未知事件，局部序号也不是全局身份。仅按偏移替换或直接拼接局部事件会丢失检查顺序和事务边界。
- 待实现的角色事务协议须将每个惰性根表示为父事件流中的独立区域插槽，保存父子区域身份、完整入口 seed、源内容代次和最终范围；折叠与 rollback 在同一 journal 中按区域处理。重解析候选绑定父快照、区域、语境和内容代次，仅在 AST 更新成功且这些身份未变化时原子替换，重新生成事件顺序及 AST/stub 绑定。嵌套区域、lambda 参数预解析与回滚、空区域、quote、错误恢复、不同展开顺序及过期并发提交均需与完整展开解析差分验证。该协议尚未实现；现有指纹和序号不足以证明语法等价或并发安全。
- 2026-11-04 对 `LightVirtualFile` 增加文档修改回归：修改后 `viewProvider.contents` 与文档新文本一致；该类测试 14/14 通过。结合前述提交状态探针，获取到新文本并不自动证明现存 stub 是同一代；普通磁盘文件及实际 LL 并发情形尚未验证。
- 角色快照现保存 SHA-256 源内容指纹：按 UTF-16 代码单元编码，保留换行和未配对代理字符，随 stub 持久化并可与当前内容比较；无指纹返回未知。最终版本 PSI 定向测试 18/18 通过，覆盖序列化、文档变化、换行与未配对代理字符。该校验不证明不同 session 的语法等价，也不解决读取期间并发修改；真实 LL 消费尚未接入。
- 解析事务对象的 `copy(sourceText = ...)` 原先会继承旧指纹；测试使用真实解析结果复现不变量失效。现将指纹改为由该事务不可变文本惰性派生，替换文本的副本不能携带旧值；角色事件等其他字段的复制仍保持同内容指纹。`CjmpRoleFileStubTimingTest` 和 `DeclarationRoleCheckJournalTest` 合计 21/21 通过。当前生产 `copy` 调用仅替换事件，尚未观察到生产路径实际替换文本；此修复不等于 session 或并发事务闭环。
- 快照重放的声明事件查询现在拒绝空列表、重复或倒序事件，避免将缺乏事件身份的输入误作成功结果；已解析的空区域仍需将来由区域事务协议明确表达。新增对照及上述 PSI/stub、journal 定向回归合计 21/21 通过；真实 PSI/raw 消费、折叠区域重建和跨 session 语法身份仍未接入，不改变整体计分。
- 2026-11-04 `LightVirtualFile` 文档 A→B→A 测试中，view provider 的三次修改戳均不同，`CjmpRoleFileStubTimingTest` 17/17 通过。实际 SDK 的 view provider 修改戳委托当前 Content；该结果仅验证此测试文件类型，不能证明普通磁盘文件、所有副本或并发场景的完整事务语义。
- 2026-11-04 G5 进展：eager/LL 共用 extend 声明头及 `This` 上下文；LL 指定声明的外围类型参数、类体作用域和 extend 语境由共享 transformer 构造，删除 LL 配置副本。cjc 1.1.3 对 `lookup/bugfix1` 同形源码报告 4 条 `sema_not_a_type`；修复前 LL 漏报 4 条，修复后新测试的 4 个名称及位置均匹配。最终定向回归：LL 遮蔽 1/1、源码 extend 依赖 4/4、caller-first 17/17，eager 原 fixture PSI/LightTree 2/2 通过；此前 `This` 切片 32/32 通过。嵌套类作用域、extend 头中的错误 `This`、构造器 owner 回查删除及全量验收仍开放，G5 当前不增加计分。
- G5 类头边界补充：类体成员与泛型约束中的外部类型同名时，官方 cjc 1.1.3 接受 `classHeaderBeforeBody.cj`；`CfirTypeScopeDiagnosticsTest` 新增该对照，与已有成员遮蔽反例合计 2/2 通过。此结果只覆盖单层类头，嵌套作用域与构造器 owner 等剩余验收仍开放，整体估算保持 90.51%。
- G5 构造器 owner 补充：移除 TYPES 阶段按 ClassId 反查的旁路，改用真实声明路径提供的 owner。cjc 1.1.3 确认同名泛型类产生重声明诊断；LL 测试验证两个构造器各保留所属类的类型参数。最终 LL 遮蔽/重声明、主构造器字段、源码 extend 和 caller-first 合计 27/27 通过，eager lookup fixture PSI/LightTree 2/2 通过。完整嵌套作用域和 extend 错误 `This` 矩阵仍需验证，按本轮保守拆分 G5 计 1/2，整体估算 91.22%。
- G5 嵌套语法取证：cjc 1.1.3 对类体内嵌套 class 报 `parse_unexpected_declaration_in_scope`，不能把它作为合法正向场景；局部函数参数中的类型被外层类成员遮蔽时，官方报一条 `sema_not_a_type`。对应 LL fixture 校验诊断位置，`CfirTypeScopeDiagnosticsTest` 4/4 通过。此结果不覆盖其他历史语言版本，也不能替代完整作用域矩阵。
- G5 的 `This` 语法边界：cjc 1.1.3 对 `extend R { func foo(): This { return this } }` 报 `parse_this_type_not_allow`，而不是把它当作合法 extend 成员返回类型。官方 `v1.1.3` 的 `ParseDecl.cpp` 仅在类体函数返回位置、且首 token 是 `This` 时启用该类型；`ParseType.cpp` 其余位置生成解析诊断及 invalid type。仓库 `parseThisType` 当前无对应位置门，既有 `class_thistype_invalid_5.cj` 只标记类静态函数的 CFIR 诊断。该差异尚未修复；不能用该源码作为 extend `This` 正向验收，也不能将其误写成单纯 LL 类型解析差异。
- `This` 位置门现已接入共享 PSI/LightTree parser：仅类体函数直接返回 `This` 时启用，其他位置产生解析错误并保留范围，返回类型解析后复位。cjc 1.1.3 的类、接口、顶层和 extend 探针以及官方 v1.0.0、v1.0.5、v1.1.3、v1.2 alpha.20、v1.3 alpha.09 源码支持该边界。新增 PSI/LightTree 位置测试通过；完整 `:psi:test` 440/440、既有 `This` CFIR 切片 32/32、LL 类型作用域 4/4 通过。官方解析诊断附加 note 尚无对应载体，更多版本与宏片段边界仍未验收；G5 不增分，总体估算仍为 91.22%。
- `This` 的宏片段与惰性正文边界补充：PSI/LightTree 宏片段在 CLASS_BODY 保留直接返回 `This`，在 TOPLEVEL、INTERFACE_BODY、EXTEND_BODY 和 FUNC_BODY 报位置错误；局部函数不继承外层类方法的返回类型许可，该反例经 cjc 1.1.3 确认。`ScopedMacroFragmentParsingTest` 与 `ThisTypePositionParsingTest` 合计 45/45 通过。诊断附加 note 和完整历史版本矩阵仍未闭环。
- 本次复验不改变 2026-10-26 的历史 84.32% 审计值，也不证明当前工作树达到该值；E7 与 P0–P10 总体验收继续开放。

### 2026-11-02 E9 raw mangling 碰撞复现

- 无效继承类型边界：cjc 1.1.3 对 `common extend Int64 <: Missing` 报未声明类型及非接口，但它的 private 函数不与无继承列表的扩展冲突；两个无继承列表扩展之间仍报告重复。原实现在 PSI/LightTree 两条路径错误地把第二个扩展判重，且漏报非接口。已按语法结构编码目标和 `SUPER_TYPE_LIST`，并依据官方 `PreCheckExtend` 的错误类型规则报告非接口；官方对缺少泛型实参的接口只报泛型实参错误，该例外保留。新增对照和既有类型检查切片共 11 项，8 通过、3 跳过。E9 其他编码矩阵及独立终审仍开放，总体估算不变。
- 已将 cjc 的泛型接口缺少实参反例转为 PSI/LightTree fixture：它只产生 `GENERIC_TYPE_SHOULD_BE_USED_WITH_TYPE_ARGUMENT`，不产生 `EXTEND_NOT_INTERFACE`。与无效类型及非接口现有切片合计 9 项，6 通过、3 跳过；E9 完整矩阵和 PSI 跨会话角色仍未闭环。
- 无效继承列表对照补充了已解析的普通 class：cjc 1.1.3 对该继承类型报告非接口，且保留其语法编码，使它不与无继承列表的同名 private 成员冲突；两个无继承列表扩展仍判重。同形 fixture 的 PSI 和 LightTree 各通过，禁用 alias 入口跳过。此结果只覆盖未解析名称和普通 class 两种非法继承，E9 完整矩阵仍开放，总体估算不变。
- 对非法继承类型的别名拼写补充官方对照：cjc 1.1.3 将 `Plain`、`Alias` 和再次出现的 `Plain` 三个源码编码区分处理，仅第三个 private 成员报告重复；三处继承类型均报告非接口。同形 fixture 在 PSI 与 LightTree 各通过，禁用 alias 入口跳过；这不代表全部类型别名和错误恢复矩阵已完成。
- 命名参数默认值边界：cjc 1.1.3 对有默认值、无默认值、再次有不同默认值的同名 private 函数仅在第三项报告重复；与官方 `MangleFuncParameters` 的默认值存在标记一致。同形 fixture 的 PSI 与 LightTree 各通过，禁用 alias 入口跳过。E9 完整编码矩阵及独立终审仍未完成，整体估算不变。
- Unicode 泛型约束探针：cjc 1.1.3 对相同泛型扩展目标及规范等价约束名称的三处声明均无诊断；不能仅据普通具体类型的判重行为推断泛型场景。同形 fixture 在 PSI 与 LightTree 各通过，禁用 alias 入口跳过。该结果不单独证明官方内部类型指针身份，也不增加整体分值。
- Unicode 标识符对照：cjc 1.1.3 接受 `Café` 与分解形式 `Café` 指向同一类型，并仅对第三个重复的原始签名报告冲突。新增的 `commonSpecificExtensionUnicodeTypeSpelling.cj` 在 PSI 和 LightTree 两条路径各失败：分解形式被拆分，额外产生 `UNDECLARED_TYPE_NAME`；无 alias 入口跳过。官方 v1.1.3 使用 Unicode 15.0 XID_Start/XID_Continue 并归一化标识符，而当前 JFlex 依赖的内置 Unicode 数据最高为 12.1，不能直接用其属性替代官方规则。完整 Unicode 15 标识符识别、名称归一化及两条路径回归尚待实现；E9 保持未完成，总体估算仍为 91.22%。
- Unicode 15 边界补充：cjc 1.1.3 实际编译通过分解组合字符、U+11F02 标识符首字符和 U+11F00 后续字符；独立词法回归 `CangJieUnicodeIdentifierTest` 的三项均失败。官方 `ScanIdentifierContinue` 对不属于 XID_Continue 的非 ASCII 字符还会产生非法 Unicode 诊断，反引号标识符也调用同一字符规则；实现时除了完整字符集合和 NFC，还需覆盖这些词法错误行为及原始源码范围，不能只增加组合字符范围。
- 标识符词法集合已替换为官方 v1.1.3 的 Unicode 15.0 XID 区间，并逐区间校对：首字符 666 条、附加后续字符 375 条均一致；修正 `!in`/`!is` 后接补充平面字符时的 UTF-16 回退长度。完整 `:psi:test` 448/448 通过。E9 Unicode fixture 复验中 PSI 和 LightTree 仍各失败、无 alias 入口跳过：组合字符现已属于同一 token，但分解形式名称仍未解析到 NFC 声明；名称归一化、非法字符诊断和 E9 全量验收仍开放，整体估算不变。
- 名称身份取证：cjc 1.1.3 实测接受反引号声明 `élément` 被普通分解拼写引用及 NFC 等价的类型引用；同时声明普通 `café` 和反引号分解拼写会报告重载冲突。新增 `unicodeCanonicalIdentifierReferences.cj`，PSI 和 LightTree 两条路径均因类型名、函数名未解析失败，无 alias 入口跳过。官方 parser 将反引号状态单独保存而以去引号的 NFC 值作为名称；当前 `PsiConversionUtils` 有意将反引号留在 CFIR 名称身份中，此既有处理与实测不符，需要连同 LightTree、PSI/stub 索引、包名和二进制输入边界统一修正。JDK 17 内置 Unicode 版本不能直接证明等同官方 Unicode 15 NFC；源码范围必须保留原始 UTF-16 位置。按既有方案计分口径本轮无新增闭环，总体估算暂仍为 91.22%，相关既有验收需随修复重新审计。
- cjc 1.1.3 实测 `a` 后接 U+1E4EC、U+0300 与反序拼写在 common extend 中构成一次 private 成员冲突；JDK 17 内置 Normalizer 未识别该 Unicode 15 组合类顺序。新增 ICU4J 72.1 NFC 入口并用于 E9 名称编码，公共模块定向测试通过，checkers 编译通过；对应官方行为 fixture 在 PSI 和 LightTree 各通过，禁用 alias 入口跳过。已为手工聚合的前端/IDE 工件声明依赖并为 embeddable 增加 relocation；发布元数据、实际 shaded 资源加载及宿主版本冲突仍需验收。普通名称解析尚未接入 NFC，官方全部规范化数据与 ICU 的差分也未完成，本项不增加整体分值。
- 发布验证补充：前端、embeddable 及 IDE common 三个工件构建成功；前端与 IDE common 生成的 POM 均包含 ICU 72.1。embeddable 已包含重定位后的 ICU 类和 NFC 数据，在 Java 21 的独立 classpath 上对 U+1E4EC 探针得到预期结果。此轮生成的 embeddable 中既有 `Name` 和新增 `CangJieUnicode` 类均为 class file version 65，Java 17 无法加载；这与仓库操作指南所列 JDK 17 存在差异，实际工具链配置及 Java 17 兼容性仍待审计。宿主 ICU 版本冲突和完整 NFC 差分仍未完成。
- 源码名称身份推进：PSI 名称、常用 LightTree 声明/类型/引用/模式绑定接入 NFC 和完整反引号去除，保留原始节点范围；源码 stub 版本升至 228。cjc 1.1.3 已确认同包跨文件的规范等价包名、反引号声明与分解形式引用，以及类型模式绑定；这三组与 E9 两组对照在 PSI/LightTree 合计 10/10 通过，禁用 alias 入口 5 项跳过；完整 `:psi:test` 448/448 通过。限定宏/注解的手写头扫描仍无法完整处理 Unicode 和反引号，限定名逐段 source 及部分模式引用尚需复核，不能视为全部标识符入口已闭环。
- 扩大执行 `:cfir:raw-cfir:light-tree2cfir:test` 得到 227 项中 19 项失败，涉及文件角色复用、common 默认事实、惰性函数体和主构造器等多组；这些失败与本轮名称改动的因果关系尚未定位，不能计为通过或断言均为历史问题。独立复审指出宏 annotation token 源码基准和空类型模式绑定问题，已按语义修正；还需补充对应回归并定位该模块剩余失败。原 70 项无新增完整验收闭环，整体暂仍按 91.22% 保守估算，待角色及宏入口复审后重新核算。
- 对其中 10 项作源码追踪：PSI 普通声明的有效修饰符仍未按当前 session 消费角色结果，是 3 项文件角色失败的实际缺口；LightTree 对错误恢复的普通 `let`/`var` 参数误要求成员参数角色事实，是 2 项异常的直接原因。另有 common/specific 测试以默认 session 重解析却期待特定编译模式，以及 lazy body 期望与当前实现不一致的情况，需分别按官方语义和测试契约处理，不能为了通过测试改变框架语义。宏头扫描、限定名段及 ICU 宿主版本隔离仍未闭环。
- LightTree 参数角色现由所属签名的主构造器语法身份显式传入，不再把普通函数错误恢复中的 `let`/`var` 当作成员参数；缺少参数身份或实际成员参数缺失角色事实仍明确报错。角色契约与主构造成员参数定向测试 21/21 通过；完整 raw CFIR 测试复跑 228 项中 17 项失败，比上一轮少两项，其他失败尚未闭环。PSI 文件角色重放仍受快照完整性和跨语境身份证明约束，不能将未知结果当作有效角色。原 70 项本轮无完整验收闭环，上次整体估算 91.22% 暂不加分，仍需结合剩余失败复核。
- 两条 raw builder 的宏头扫描已改用共享 lexer：名称按 token 分段并保留 UTF-16 源码范围，属性扫描处理字符串、注释、嵌套和转义括号；LightTree annotation 原文从实际源码切片，避免空白及注释丢失导致 token 偏移漂移。cjc 1.1.3 对普通和反引号分解 Unicode 宏名、带注释的宏头均仅报宏未声明；PSI/LightTree 对应名称及原文范围定向测试 4/4 通过，共享 scanner 测试 3/3 通过，相关宏 owner/枚举 annotation 切片 36/36 通过。完整 raw CFIR 套件此前复跑 230 项中仍有 17 项失败，最后一次 scanner 细修后未重跑全套。普通 PSI annotation 限定名和错误恢复路径仍需按语法节点处理；cjc 对反引号内含点的宏名报告解析错误，当前 lexer 的错误恢复与结构化名称边界仍待对照。未新增原 70 项完整闭环，整体估算继续以待复核的 91.22% 为参考。
- 最终细修后完整 raw CFIR 套件复跑 232 项，仍有 17 项失败；未见新增失败项。该结果不替代 PSI 跨会话角色、宏错误恢复及 P0–P10 最终验收。
- 后续复审修正了属性转义定界符、错误属性的原始 source 切片及注释后的输入括号判断；共享 scanner 现有 4 项定向测试通过，宏 owner 与 annotation 切片通过，最终完整 raw CFIR 套件仍为 232 项中 17 项失败。普通 PSI annotation 的逐段名称与 source、非法反引号标识符恢复和 ICU 宿主版本隔离仍待完成；没有新增 70 项完整闭环。
- PSI 异常属性也已统一由实际 annotation source 范围生成快照和重解析文本，非法转义探针两条 raw 路径的范围一致性测试通过；独立静态复审未发现该修补的直接缺陷。最后全量 raw CFIR 复跑为 234 项中 217 项通过、17 项失败；角色事实、部分测试的编译语境和 lazy body 契约仍需逐项处理，不能据定向结果宣布整体完成。
- 修复 Unicode 15 lexer 更新后遗漏的宏缓存版本变更：`MacroPayloadTokenizer.VERSION` 从 2 升至 3，真实前端构造回归验证当前版本进入 cache key 且与旧版本 hash 不同。新增宏 payload 测试验证组合字符和补充平面标识符的 token 及非零 UTF-16 坐标；共享 scanner 和 payload 测试共 5/5 通过，前端缓存定向回归通过。PSI 角色快照目前固定为 PARTIAL，lazy body 的事件尚未并入原文件事务，不能以空事件或文本指纹推断 COMPLETE；跨会话消费仍未完成。原 70 项无新增完整闭环，整体仍以待复核的 91.22% 为参考。
- 2026-11-04 新增常量拼写对照：官方 cjc 1.1.3 对两个 `VArray<Int64, $4>` private 函数报告一条重复诊断，而 `VArray<Int64, $0x4>` 不与其形成原始签名冲突。新增同形 fixture，PSI 与 LightTree 各 1/1 通过；无 alias 入口按配置跳过。该结果只验证这两种拼写，不替代完整常量或类型编码矩阵。
- 官方 cjc 1.1.3 对 `$10`、`$1_0`、重复 `$10` 的三个 private 函数只在第三个函数报告一次重复；同形 fixture 已加入分隔符对照，PSI 与 LightTree 各 1/1 通过，无 alias 入口按配置跳过。该证据不扩展到其他常量语法。
- 官方 cjc 1.1.3 对 `f<T>(x: T): T`、`f<U>(x: U): U` 及再次出现的 `f<T>(x: T): T` 只在第三项报告重复，证实泛型参数的源码名称参与此原始编码；同形 fixture 的 PSI 与 LightTree 各 1/1 通过，无 alias 入口按配置跳过。E9 完整编码矩阵及独立终审仍开放。
- 官方 v1.1.3 `ASTMangler` 对 `FuncType.isC` 使用 `CF` 前缀、普通函数类型使用 `F`；但官方 AST 的该标志默认 false，已核对的 parser 源码中未找到直接赋值，不能仅凭源码拼写 `CFunc<...>` 推断应使用 `CF`。此前两个 CFunc 签名无冲突探针也不足以确定所有表示；尚需用官方源码完整追踪 AST 形成和构造可区分的碰撞探针。
- `This` 解析错误的官方 note 无源码位置；当前 `ParsingDiagnosticHint` 与 `CompilerMessageRelatedLocation` 都要求范围，无法无损表达该 note。PSI、LightTree、宏失败重映射和消息收集器需共享无位置附属信息协议；不能借主错误范围伪造位置，也不能将 note 合并到主消息。该协议及 CLI 终端呈现尚未实现。
- 官方 cjc 1.1.3 对同一 common extend 目标中的 `f((Int64, Int64) -> Int64)` 与 `f((Int64) -> Int64, Int64)` 报告 private 函数冲突。官方 `v1.1.3` 的 `ASTMangler.cpp` 先编码函数类型返回值、再连续编码其参数，外层参数也连续拼接；两个参数序列均编码为 `Flll`。
- 新增 `commonSpecificExtensionRawMangleCollision.cj`。执行 `:cfir:analysis-tests:test --tests '*testCommonSpecificExtensionRawMangleCollision' --no-build-cache --console=plain --max-workers=1`，PSI 与 LightTree 两条入口均漏报预期诊断，2 项失败；禁用 alias 展开入口 1 项按现有配置跳过。不能把结构化类型树相等当作官方原始编码相等。
- 完整修复须对齐官方全部类型与声明编码、编码后约束排序和语言版本边界；不得针对上述碰撞形状添加特判。标识符转义/非 ASCII 长度及 C 函数类型来源仍需取证。本轮没有修改生产签名算法，不增加整体完成度。
- 后续按官方 v1.1.3 类型 AST 编码接入 common extend 判重，原始类型名长度采用去反引号后的源码 UTF-8 字节跨度，标识符值按 NFC 规范化；约束按编码的 UTF-8 字节顺序排序。最终代码状态执行 `:cfir:analysis-tests:test --tests '*testCommonSpecificExtension*' --no-build-cache --console=plain --max-workers=1` 成功：PSI 7/7、LightTree 7/7；禁用 alias 展开入口 7 项中 5 项跳过。此矩阵含上述碰撞回归。
- 官方 cjc 实测同名 Unicode 标识符的反引号和非反引号写法冲突、不同参数类型可以重载。新增回归在 PSI 与 LightTree 均复现漏报；名称编码去除反引号后，完整 common extend 定向矩阵重新运行成功。跨文件收集顺序、完整类型/异常语法及历史版本覆盖仍须验证；独立终审因模型服务用量限制未完成，E9 不计整项完成。
- 跨文件顺序的官方 cjc 1.1.3 探针：`a.cj` 与 `z.cj` 两个普通 private 同签名时，无论命令行文件参数顺序，重复诊断均落在 `z.cj:2:23`；`a.cj` 改为 common-private 后，两种参数顺序均只在 `a.cj:2:23` 报 common-private 冲突。这两个样本不支持“编译参数顺序决定遍历顺序”的假设，也不能证明所有文件收集情形一致。
- 官方 cjc 1.1.3 对 `CFunc<(Int64, Int64) -> Int64>` 和 `CFunc<(Int64) -> Int64>, Int64` 的同名 private 函数不报告冲突，探针退出码 0；该对照已加入 raw mangling 回归，PSI 与 LightTree 定向入口通过，禁用 alias 展开入口按配置跳过。此用例不证明所有 `CFunc` 或错误语法边界完整。
- 扩大运行 `:cfir:analysis-tests:test --tests '*CfirAnalysisDiagnostics2TestGenerated*CommonSpecific*' --tests '*CfirAnalysisDiagnostics2PsiTestGenerated*CommonSpecific*' --no-build-cache --console=plain --max-workers=1`，Gradle 成功；XML 中普通和 PSI 两条路径各 110 项，均无失败、错误或跳过。该切片包含 common-specific、gate 与 e2e，不替代全量 CFIR/LL 回归或 E9 独立终审。
- 未排除测试源运行 `:analysis:low-level-api-cfir:test --tests '*CfirCjmpImplicitCommonSignatureTest*' --tests '*CfirCjmpCallerFirstDiagnosticsTest*' --no-build-cache --console=plain --max-workers=1`：生产模块编译通过，但测试源在 `CfirSourceExtendDependenciesTest.kt:172` 报 `Unresolved reference 'renderMessage'`，两组测试均未运行。单独重跑 `compileTestKotlin` 得到相同错误；`renderMessage` 属于 `CjDiagnostic`，而此处元素静态类型为 `CjPsiDiagnostic`。该文件原已未跟踪，错误不能归因于 E9，也不能将被排除测试源的历史结果当作本次通过。
- 按 `CaAbstractCfirDiagnostic` 的既有约定将该测试的 PSI 诊断转换为 `CjDiagnostic` 后，测试源完整编译通过。上述两组定向测试实际运行 26 项，25 项通过；`uncalledMemberImplementationCallerFirst` 在调用 `item.used()` 时报告 `CFIR_AMBIGUOUS_FUNCTION_CALL`，候选含两个 `used`。单项复跑仍失败；尚未核实该问题与当前改动的因果关系，不能把本次 LL 测试记为通过。
- 增强失败信息并复跑确认：specific `used` 的匹配计划 `candidates=[]`，其物理 extend 的已发布 `commonContainers=[]`。因此当前可观察到的缺口位于成员匹配前的 common extend 容器候选准备；尚未确定是 provider 索引、模块依赖、类型 key 还是阶段准备导致，不能仅在调用候选中过滤同名成员。
- 后续复验确认 provider 能取到 common extend，但其 raw CFIR 的 `isCommon=false`：测试辅助代码在构建 raw 文件之后才注入 CJMP session 模式，而 extend 修饰符在 raw 构建时读取该模式。将测试配置改为先取得所属 session 并注入模式，再构建 raw 文件；移除会主动查询候选的临时探针后重新执行上述两组测试，caller-first 17/17、implicit common signature 9/9 通过。此结果验证测试初始化顺序，不能替代生产 LL session 工厂和 E7 的验收。
- 生产 LL source session 工厂已在创建 source session 时注册模块图和 CJMP 模式，早期 G1 的“完全未注册”描述不再是当前源码状态。未手动注入模式运行 `CfirSourceExtendDependenciesTest`：4 项中 3 项通过，`regularSourceExtendsRespectImportsVisibilityAndBounds` 失败，`privateMember.cj` 预期 `CFIR_NOT_MEMBER_OF`，实际 `CFIR_NO_MATCH_FUNCTION_DECLARATION_FOR_CALL`。尚需对照官方诊断和仓库候选解析链判定原因，不能将 G4 记为通过。
- 官方 cjc 1.1.3 两包探针确认跨包调用 private extend 函数报告 `sema_not_member_of`。共享可访问性判定此前假定跨包 private extend 成员必然已从导出面移除，但 extend 与目标类型同包时结构导出面仍包含它；现按声明包与使用包区分是否可发现。`CfirSourceExtendDependenciesTest` 复验 4/4 通过。额外运行 private 成员与 extend owner 诊断切片，18 项中 10 通过、6 跳过、2 失败；失败均为 `privateExtendOwnerGroups` 的 PSI/LightTree 入口，该用例在 2026-10-27 交接中也曾观察到失败，目前无同版本干净基线，不能判断本次改动是否引入。G4 整体和全量回归仍未验收。
- `:cfir:providers:test --no-build-cache --console=plain --max-workers=1` 完整模块复验 78/78 通过。`privateExtendOwnerGroups` 当前两条入口均缺少 `Leaf`、`InheritedDefaultOwner`、`PublicInheritedDefaultOwner`、`ExactLeaf` 四处泛型实例歧义诊断；历史记录只证明该文件曾失败，不能证明历史差异与本次完全相同。当前泛型实例检查使用 `isCallableVisibleFromPackage`，本轮改动位于调用候选的 `callableDisposition`；这条静态证据尚不足以排除间接影响。
- 以临时运行时探针复验该 fixture：PSI 和 LightTree 仍各失败，类型别名专用入口跳过。`Leaf` 与两个有界 extend owner 的具体成员图和泛型成员图均能观察到接口 default 候选，但接口候选未到达签名转换；有界 owner 的具体身份为 `DefaultContract<U>`，泛型身份表中对应项为 `DefaultContract<T>`，因此精确身份查表无法匹配。`Leaf` 的两种身份打印结果虽然同为 `DefaultContract<T>`，尚需核对类型参数符号或其他过滤条件，不能仅据文本判定两者相等。临时探针已移除；身份映射修复和回归仍未完成。
- 已追溯到共享成员作用域的父边传播：类型感知 provider 的 `provenanceType` 是父边原始声明中的类型，而 `type` 已代入当前 owner 实参。原先具体类型与来源类型相同时直接返回 provider 结果，导致跨多层继承重置来源类型参数；现使用已代入的父边类型继续传播身份。`privateExtendOwnerGroups`、`interface_default_implemented_func_generic_invalid_2`、`default_implement_19` 和 `privateFunctionsCauseGenericInstantiationAmbiguity` 两种树入口共 8/8 通过，类型别名专用入口跳过 1 项；`Import00` 两个歧义用例 4/4 通过；providers 模块 78/78 通过；接口默认实现和 private 成员扩展切片 55 项中 50 通过、5 跳过；`CjmpTwoPhaseCompilationTest` 91/91、`CfirSourceExtendDependenciesTest` 4/4 通过。完整诊断套件和计划其余验收尚未运行，不能据此宣布 D5 或总体完成。

### 2026-10-30 E7 文件角色与宏片段进行中

- 工作树中尚未提交的变更按原始 token 身份收集角色事件，保留检查执行顺序及惰性未解析区域；事件重放、PSI stub 持久化和消费端尚未贯通，不能视为 E7 完成。
- PSI 与 LightTree 的 extend 修饰符规则及宏首根前缀处理已通过定向验证：宏前缀 8 项、extend 6 项通过。此前 parser/角色事务目标测试通过；仍须在最终变更后重跑。
- 宏片段结果开始保留入口角色和解析语境，LightTree 文件结果保留完整文件入口与输入模块名。新增完整文件缓冲解析事务，在语境变化时重新解析并仅提交最终诊断，4 项定向回归通过（含声明文件、CRLF 和诊断位置）；既有已发布诊断的解析树入口、PSI stub 和宏片段跨会话消费仍未贯通，不能据此声称跨会话问题已解决。
- 已审计诊断所有权：旧语境的 listener 可能在构建前已发布诊断，内部重新解析无法撤回它们；需要以解析事务缓存并由最终消费方提交，或使用支持按事务替换的诊断存储。不得凭一个“已发送”布尔值在不同 collector 间抑制诊断，也不得将旧诊断与新语境结果混用。
- 新增跨会话回归显示：SyntaxOnly 解析的宏首根被 common 会话构建时，PSI 与 LightTree 均未拒绝 specific 前缀（2 项失败）。完整 LightTree 文件入口现已识别解析语境：未对外发布诊断的旧树可按目标 session 整体重解析；已交给外部 listener 的不匹配树明确拒绝；缓冲树须连同诊断事务消费。该路径针对跨会话角色、最终诊断、旧诊断淘汰及所有权的回归，以及声明模式测试共 22 项通过。宏片段和 PSI/stub 跨会话角色仍未完成，不可把原解析角色或三态结果当作目标 session 的权威结论。
- 官方 v1.1.3 的普通宏调用不会把输入声明修饰符直接写入宏调用自身的 modifiers；不得从输入声明推导宏展开前缀。非空 ParseNodes 前缀仍需按实际提供的原始 token 集合处理。
- 最新完整总体进度以 2026-10-26 的完整审计为准；本批未闭环工作不重算百分比。工作树含其他会话修改和已暂存文件，提交时只精确选择本批内容。
- 对 E9 的当前未提交实现复核：checker 已按目标类型等价及结构化成员签名判重，分支顺序与 v1.1.3 `CheckCommonExtensions` 一致；旧交接中“仅按类型文本和名字判重”的描述已过时。官方 `rawMangleName` 还包含排序后的 extend `inheritedTypes`，当前键未保存该项；接口过滤后是否存在可观察差异尚未证实，类型注解编码也未完成逐项比对，因此不能宣称 E9 闭环。
- E9 的 `CommonSpecificExtension` 定向回归在普通与 PSI 路径各 6 项通过，禁用 alias 展开路径 2 项通过、4 项跳过；该覆盖验证现有源码行为，不能替代完整 raw mangling 对照，也不改变完成计分。
- 下一步应为 `ParsingFileFacts` 明确保留角色来源：语法观察、具体编译语境和来源未知不能互相冒充；宏多轮展开还须保留上轮的可信入口，禁止仅因片段解析使用 compilation context 就把未知宿主角色升级为权威结果。现有宏 fragment 的语境字段只是来源记录，尚不构成完整性或权威证明。
