# Primary P/G 成员顺序与字段官方事实（2026-11-30）

角色：CangjieSemanticsAuthority，沿 `kotlin-cangjie-frontend-parity` 做只读考证。

**候选的顺序分层有官方依据：raw 保留 P 原槽，派生字段追加；输出 G 位于字段之后。单一 CfirConstructor 可承载不同阶段的输出角色，但当前 06f346 的已有证据不足以认定该映射已完整成立。** 已证 CJO PRIMARY_CONSTRUCTOR 位和参数/字段双向身份；未证原 P 不动的不可变输出 member view，也未在该 SHA 找到 primary 参数赋值的正式 SOURCE 生成产品。只改成员顺序不能补齐后者。

## 固定输入与本轮产物

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`；本轮读取 HEAD `06f3465f28f684e241d4208c7920f2da7fe39267`。
- 已读原 `validation/pr17-resume/parser-official-authority-20261130.md` 的 primary 段，以及当前字段完成、CJO attrs、SOURCE producer、输出成员分析与保存路径。用户给出的正式联合 4 primaryForms golden + 4 sharedFieldCompletion 失败是本次定位输入；本轮未重跑该联合，也未由旧 golden 推断语义。
- 唯一官方参考：`D:/code/intellij/cangjie/external/cangjie_compiler@14276740ffec1262b81b6b5236b1d840af270b37`。checkout 仍为 `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`；结论引用的官方正文/行号全部经固定对象 git show/git grep 重核。
- 原 `.cj`：`cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/declarations/primaryConstructorForms.cj`；SHA-256 `7CCB9C8A76AEDBD064DC2979955CA2B3619EBEFF406292600F9F07452AE3E072`，cjc 前后及报告写入前一致。
- 本轮仅写此报告及获授权的 compiler 原始流/工具摘要。不改生产、fixture/expected，不运行 Gradle、不推送。

固定对象证据：

| 官方对象内路径 | blob SHA-1 |
| --- | --- |
| `src/Parse/ParseDecl.cpp` | `34d20dce190776e2cf9ad784957e4c88488d0b09` |
| `src/Parse/ParserModifierRules.cpp` | `41077c6dc40b5c363311e0b1847ae6c1f9a8ea1a` |
| `src/Sema/Desugar/DesugarInTypeCheck.cpp` | `7b0c63b1b4bf694caac61a91b41e9af30e7a2afc` |
| `src/AST/Clone.cpp` | `d43028b7be4451f759b7d95bd659c0cdbf2aee6e` |
| `src/Sema/CheckFunctionLinkage.cpp` | `ef37f4f030d57c35d73feb8a7fbe4dc12909e5a4` |

## 检查一：Native P、G、字段的不同职责

P = `PrimaryCtorDecl`，源码主构造语法；G = P 脱糖产生的 `FuncDecl init`，正常准备/调用/输出构造器。字段另为真实 `VarDecl`，不是 PropDecl。

| 维度 | P：原语法声明 | G：派生准备构造器 | 参数派生字段 |
| --- | --- | --- | --- |
| 创建 | `ParseDecl.cpp:1044–1103` | `DesugarInTypeCheck.cpp:242–280` | 同文件 `153–185` |
| 名字/kind | 类型名，PRIMARY_CTOR_DECL | init，FUNC_DECL；identifierForLsp 保留 P 名字 | 参数名，VAR_DECL；let/var 独立 |
| 源位置 | 实际源码 primary 范围/identifier/修饰符 | CopyBasicInfo(P)，identifier 位置仍为原类型名；并非无 source | CopyBasicInfo(原成员参数)，类型独立克隆，保留原参数范围 |
| 核心 attrs | CONSTRUCTOR、IN_STRUCT/IN_CLASSLIKE、P 自己的访问性/其它合法修饰符 | CloneAttrs(P) 后 COMPILER_ADD、IS_CLONED_SOURCE_CODE、CONSTRUCTOR、PRIMARY_CONSTRUCTOR | CloneAttrs(原成员参数) 后 COMPILER_ADD、IS_CLONED_SOURCE_CODE；不从 P 的访问性推导 |
| 参数 | 原 FuncParam 列表/语法身份 | `212–236` 创建新 FuncParam，克隆类型/default；保留名字位置、isNamedParam/isMemberParam | 只对 isMemberParam 且参数自身非 STATIC 的项建立 |
| 参数修饰符/注解 | 原成员参数保存 private/protected 等字段语法 | G 参数不把字段访问性当函数参数访问性；只克隆 DEPRECATED/CUSTOM 参数注解 | 字段克隆原参数全部 annotations/annotationsArray、字段修饰符/isVar/type |
| 正文 | 原源码正文；不在字段完成时重排源码语法 | leading 显式 super（若有）→ 参数到字段赋值→剩余用户正文；COMMON 无体原事实单独保存 | initializer 为 null；初始化动作位于 G 中，不伪造字段默认值 |
| owner | 所属 class/struct 的实际语法成员 | outerDecl 为同 class/struct；FuncBody.funcDecl 指 G，parentClassLike/parentStruct 指真实 owner | outerDecl 为所属 class/struct，不是参数或 P/G 函数 |
| 列表位置 | 原 source members 槽 | 在原全部 members 和新增 fields 后 push_back | 按原参数顺序追加到原 members 尾部 |

`CopyBasicInfo` 的精确范围见 `src/AST/Clone.cpp:35–44`：复制 begin/end、宏/注释/作用域信息；它本身不是 CloneAttrs。G/field 的 attrs 和 parent 各由明确后续代码设置，不能用一个“fake source”标记替代整份 provenance。

Native 脱糖**不移动或 erase P**：`DesugarInTypeCheck.cpp:182–184,273–280` 只追加 field/G。P 也不是另一份执行构造器：`CheckFunctionLinkage.cpp:342–345` 跳过 P；`InitializationChecker.cpp:1664–1675` 跳过 P、处理 G；`DeclAttributeChecker.cpp:221–224` 明确 primary 已脱糖为正常函数。

原 P 本身并非脱糖后所有属性都绝对不变：`DesugarInTypeCheck.cpp:225` 给原参数标 COMPILER_ADD，`:261` 把 P 注解移交 G；这不授予本仓字段生成阶段移动 raw P 的权限。本仓若保留 raw 语法产品，输出角色的 attrs/注解应由对应完成产品投影，不能把 raw 列表当 G 列表修改。

普通 native CJO writer 的 `ASTWriterImpl.h:157–178` FUNC_DECL/VAR_DECL 分派没有 PRIMARY_CTOR_DECL 专用保存器；`ASTWriter.cpp:1490–1497` 对未支持 kind 有明确诊断/InvalidDecl 路径。因此不能将 raw P 与 G 各输出为一个同签名 FuncDecl。具体 writer 可见成员过滤另按 linkage/输出政策处理；“P 在解析 AST 仍存在”不等于“需要另一份可执行 CJO 构造器”。

## 检查二：原文 cjc 原始证据

实际 SDK：`C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie/bin/cjc.exe`；1.1.3 cjnative，x86_64-w64-mingw32，exe SHA-256 `DFEBED3139AFE00EE642F75322AB82D1D97651A5E9F10EBF4F6D86ABAC061257`。

工具使用真实 Python 3.12 的 subprocess.capture_output，以 bytes 原样保存 stdout/stderr，没有通过 PowerShell 重编码。命令为上面 exe + `--dump-ast --dump-to-screen --diagnostic-format json` + 原 `.cj` 绝对路径。UTC 窗口 `2026-11-29T19:06:46.606421+00:00` → `19:06:47.015674+00:00`，对应北京时间 2026-11-30 03:06。

任务证据目录：`validation/pr17-resume/primary-official-dump-20261130/`：

| 文件 | 内容/校验 |
| --- | --- |
| `stdout.txt` | 完整原始 AST stdout，386,508 bytes，7973 行；SHA-256 `FA085104E5DBAC52E3C7E4F8DE5A1712D3D80FA65972A292D37682B901B72006` |
| `stderr.txt` | 完整原始 JSON 诊断，1647 bytes；SHA-256 `4B9C29CEC3F4BA1F519BD26FF09262C63FD2407880D96B11E946E95A510A139A` |
| `version.stdout.txt` / `version.stderr.txt` | 原版本 stdout/stderr |
| `manifest.json` | 原 argv、cwd、时间、退出码、source 前后 hash、exe hash和固定参考对象 |
| `direct-members.json` | 从原 stdout 缩进层级提取直接成员/kind/位置/attrs；每项带原 stdout 行号，属于工具摘要，不是 golden |

cjc 退出 **1**，唯一诊断 `sema_missing_entry`（原文件没有 main），Errors=1 / Warnings=0。不是编译通过窗口；已有完整正常语义 AST，可检查 P/G/field。二进制版本与固定对象分别标识，没有证明 exe 是指定 commit 的构建。

可直接核对：PctorRect P 在 stdout:29、G 在 :289，二者完整 source range 同为 24:5→24:61，但分别是 PUBLIC/IN_STRUCT/CONSTRUCTOR 和包含 COMPILER_ADD/PRIMARY_CONSTRUCTOR/IS_CLONED_SOURCE_CODE 的正常 G。PctorCounter G 的参数赋值在 stdout:1089（源码参数32:25→32:41），用户赋值在 :1143（33:9→33:43），先后顺序明确。

## 检查三：逐原 primaryConstructorForms.cj 的字段事实

以下均为固定官方创建路径加本轮原 stdout 的直接事实。**15 个参数派生项都是 VarDecl/字段，不是 property；13 个 INTERNAL，secret PRIVATE，level PROTECTED，没有一个 PUBLIC。** 未标访问修饰符的成员参数不会继承 public/protected/private primary 的访问性。`ParserModifierRules.cpp:623–636` 的默认 modifier attr 为 INTERNAL；字段实际 CloneAttrs(参数) 而非 CloneAttrs(P)。

| 类型 / 参数（原 `.cj` 行） | 类型与字段声明 | 字段 visibility | 原 stdout 起始行 |
| --- | --- | --- | --- |
| PctorRect.width（24） | Int64，let Field | INTERNAL | 239 |
| PctorRect.height（24） | Int64，let Field | INTERNAL | 264 |
| PctorCounter.count（32） | Int64，var Field | INTERNAL | 967 |
| PctorNamed.width（52） | Int64，let Field | INTERNAL | 1788 |
| PctorNamed.height（52） | Int64，var Field | INTERNAL | 1813 |
| PctorModNone.v（63） | Int64，let Field | INTERNAL | 2359 |
| PctorModInternal.v（71） | Int64，let Field | INTERNAL | 2669 |
| PctorModProtected.v（79） | Int64，let Field | INTERNAL；P protected 不传给字段 | 2980 |
| PctorModPrivate.v（87） | Int64，let Field | INTERNAL；P private 不传给字段 | 3291 |
| PctorModConst.v（95） | Int64，let Field；isConst=false | INTERNAL；P const 不传给字段 | 3602 |
| PctorMemberMods.secret（103） | Int64，var Field | PRIVATE，来自原参数 | 3993 |
| PctorMemberMods.level（103） | Int64，var Field | PROTECTED，来自原参数 | 4019 |
| PctorOverloads.value（111） | Int64，let Field | INTERNAL | 4615 |
| PctorBase.seed（123） | Int64，let Field | INTERNAL | 4943 |
| PctorGeneric.item（141） | 原 class 的 T，let Field；非新声明的 T | INTERNAL | 5540 |

共通状态/身份：

- 这些字段全为实例字段；native dump 无 STATIC/OPEN/ABSTRACT 位、isConst=0，initializer=null。不能把 primary const 或原参数 var 标志写到函数参数值的可变性上。
- 字段有真实 class/struct owner、IN_CLASSLIKE/IN_STRUCT；源范围取该成员参数完整范围（见 direct-members.json），类型独立克隆；生成 attrs 有 COMPILER_ADD/IS_CLONED_SOURCE_CODE。
- 本次 dump 字段另含 INITIALIZED、INITIALIZATION_CHECKED、IS_CHECK_VISITED，是 cjc 已经完成语义/检查的阶段事实；**不能把这些后期位整体复制为 RAW_CFIR golden/status**。
- 原文件所有参数/字段注解列表为空，不能在 golden 凭空增加 annotation/getter/setter。一般规则的 clone/目标责任见上一节；这个无注解原文不能单独证明有注解时的全部生命周期。
- Native G 创建的参数与 P 原参数是不同 AST 对象，但保持各自位置/名字/isNamedParam/isMemberParam；例如 stdout:4068 的 G.secret 没有 PRIVATE 位，字段在 :3993 有 PRIVATE。本仓可以按角色投影同一逻辑参数身份，不得把字段 status 重新赋给输出函数参数。
- PctorNamed.label（52）、PctorPlain.value（151）是普通参数，没有新字段。PctorNamed 的 label（源码50；stdout1267）和 PctorPlain 的 stored（源码149；stdout5741）是原普通 VarDecl，不是派生字段。PctorSub/PctorPlain/PctorEmpty 派生字段数均为0；PctorSub 只有普通 init，Plain/Empty 分别有普通参数/空参数 primary。

对 raw golden 可采用的纯字段事实：CfirFieldVariable（let/var），真实类型、INTERNAL/PRIVATE/PROTECTED、非 static/non-const、原 source/参数关联、无 property accessor。原正文保持；不能以改成 PUBLIC/prop 或套用 constructor status来消除比较失败。本报告不修改 expected，也不授权把 cjc 后期检查状态映射到 raw renderer 的每一个具体字样。

## 检查四：raw 槽与输出 member view 的准确投影

原 source/raw 的 P 保持原位，字段 append 后可有：

| 类型 | raw physical members（P 仍在原槽） | output role members（同一 constructor 代表 G，恰好一次） |
| --- | --- | --- |
| Rect | P, area, width, height | area, width, height, G |
| Counter | P, offset, bump, value, count | offset, bump, value, count, G |
| Named | label, P, describe, width, height | label, describe, width, height, G |
| ModNone/Internal/Protected/Private/Const | P, get, v | get, v, G |
| MemberMods | P, sum, secret, level | sum, secret, level, G |
| Overloads | P, 普通init(113), get, value | 普通init(113), get, value, G(111) |
| Base | P, value, seed | value, seed, G |
| Generic | P, get, item | get, item, G |
| Plain | stored, P, get | stored, get, G |
| Empty | P, get | get, G |
| Sub | 普通init(131), value | 同原顺序；没有 P/G/额外隐式构造器 |

完整 native 源 AST 在输出 G 之前还保留另一个 P；上表 output 列是**单逻辑 CfirConstructor 的角色投影**，不是声称 native 已把 P 改成同一个 AST 对象。普通 init与其它成员相对顺序不变；不能把所有 constructor（含普通 init）都移尾，也不能生成另一份同 symbol/signature的构造器。

当前 `PrimaryConstructorParameterFields.kt:51,108` 调 `appendPreparedConstructor`，后者 `ImplicitConstructorDeclarations.kt:74–79` removeAt/add 同一 constructor，实际移动了 physical P。该字段完成阶段行为不符合上述 raw/source 槽合同。它与专门处理早期**隐式**默认 constructor 的 finalize 路径不是同一职责，不能为修显式 P 把隐式/普通 init也一并改序。

## 检查五：单对象角色映射的已有证明与欠缺

### 已有、可复用的证据

- PSI raw `PsiRawCfirBuilder.kt:1568–1628` 创建一个 CfirConstructorSymbol，primary 对象使用 source/origin Source，值参数绑定该 symbol，body 为原 psi body。类泛型借用与自身非法构造泛型另行保存。无需为了列表位置另造 symbol。
- `CfirMemberParameterFieldInfo.kt:14–37` 冻结独立字段修饰符/var事实；`PrimaryConstructorParameterFields.kt:58–110` 创建实际 CfirFieldVariable，Source origin/FieldFromParameter source、同module/owner、复制参数type/annotations并派生 metadata；`ClassMembers.kt:210–224` 双向绑定原参数与生成字段。
- 当前 CJO `CjoSourceFormatInputs.kt:327–331` 对显式 primary 保存 CONSTRUCTOR/PRIMARY_CONSTRUCTOR；`CfirCjoPackageMetadataProducer.kt:895–917` 把 CfirFunction/constructor保存为正常function info。**这是 G 输出角色的已有依据，不是 native P/G 所有 attrs已经相同的证明。** `COMPILER_ADD` 在 :314 由 preceding facts取，不能因 PRIMARY_CONSTRUCTOR位存在就假设已具备 G全部 provenance/attrs。
- `CfirCjoPackageMetadataProducer.kt:248–260` 已有 output member callback；`CfirExportAnalysis.analyze:124–135` 接受 members；`CfirExportAnalysisInputSnapshot.kt:723–731` 将 output memberBodies 与 physicalMembers分开捕获。这些是实现不可变输出view的现成接点，不需改 raw source列表。

### 06f346 仍没有的充分证明

1. `PrimaryConstructorFields` 当前为私有状态，`:155–161` 保存 primary/原parameters/typeParameters/fields/physical declarations 的 toList，未发布包含 G角色的完成 output member view；`:134–146` 校验的也是 physical列表。不能直接把 physical snapshot换成重排view后还声称原 P未动。两份顺序应各自冻结、各自验证。
2. **参数到字段的 SOURCE 赋值产品未核实为已存在。** `CfirSourceGraphProducer.kt:203–228` 对function直接读原 body并调用 block；`:263–280` 对原 statements作映射，`:281–289` 对constructor补 Unit/Return，不生成this.field=parameter。当前 producer无correspondingField/memberParameterFieldInfo读取。
3. 唯一搜到的关联读取在 `CfirInitializationCheckers.kt:4523–4546` 等初始化/常量检查路径，是初始化字段状态/参数关联事实，不是CfirSourceExpressionPayload.Assignment规范图；不能把其存在性当成 SOURCE G body产品。
4. `CfirCjoPackageMetadataProducer.kt:871–885` 只消费 exportPlan.selected root和已有参数header，`CjoCanonicalSourceEncoder.kt:79–99` 只编码既有 root。二者均不补参数赋值。已有普通 Assignment生成能力不能证明上述G参数赋值发生。
5. 因而“已标PRIMARY_CONSTRUCTOR且SOURCE已有参数赋值规范产品”的前半句已证，后半句在所查 SHA 未证，并有明确调用链缺口。若另有更晚产品/分支，应提供其实际源文件/调用和graph记录再复审，不能用用户描述或旧通过窗口补证。

允许的候选边界：字段完成产品保原 P、参数/field关系和physical列表；独立发布 immutable output member view引用同一CfirConstructor一次，对其输出角色另证明nativeG attrs/provenance/参数/body/owner。无需第二个symbol。但必须在resolve/source canonical产品层完成G的leading-super→参数赋值→用户body，保持原raw body不变，所有 reference/parameter/field归属仍指同逻辑身份；encoder不能造额外赋值节点兜底。**当前结论为顺序设计有依据、已有单对象映射PARTIAL；不授完整G/SOURCE验收。**

## 检查六：必须贯通的 caller 闭包

| owner / 现有caller | 必须保留/消费的合同 |
| --- | --- |
| `PrimaryConstructorParameterFields.kt:25–35,39–110,115–146` | 字段一次完成，raw P原槽、字段按参数append；完成状态应分别持physical snapshot和immutable output role view。重入校验同primary/参数/TP/field身份，不按名字重建。 |
| `MacroConstructionApi.kt:1381–1385,104` | 原正式construction在macro结构替换后、seal/register之前完成；admission仍核本代完成状态。STRICT错误路径不被新view绕过。 |
| `LLCfirFileBuilder.kt:56` | LL字段完成同一路径；保source/raw owner、PSI映射，不能为输出view改变physical P顺序。 |
| `AbstractRawCfirBuilderTestCase.kt:100`、`AbstractLightTree2CfirConverterTestCase.kt:58` | 两个raw门继续得到raw physical顺序与实际Field；NORMAL/LAZY字段完成都不冒充G完整body完成。 |
| `CfirCjoPackageMetadataProducer.Preparation.exportMemberInput:248–260` | ordinary源类型取正式output view；family原合并成员也要经过同一最终role投影，不能用raw view覆盖family配对/抑制；imported/CJO已保存成员不重新派生P/G。 |
| 同Producer `prepare:149–163,187–193` | definitions owning遍历、Work的members、最终analyze传相同稳定output view；不在freeze后换view或移raw节点。 |
| `CfirExportAnalysisInputPreparation.kt:107–121` / InputSnapshot `723–731` / `CfirExportAnalysis.memberDeclarationsOf` | 捕获/校验output list与physical source域分别成立；physicalMembers仍登记真实定义，outputview只决定输出角色/顺序。不改ordinary分析默认physicalMembers入口为全局G列表。 |
| `CfirSourceGraphProducer.indexDeclaration:127–155,function:203–238,block:263–295` | raw owning/source域与G规范body分开；参数/field/constructor同逻辑身份，G规范赋值必须作为完成SOURCE产品供后续保存。已有alias/capture/return/owner规则保持。 |
| `CjoSourceFormatInputs.kt:314,327–331` / `CjoDeclarationAttributeInputs` | attrs对应输出G角色；raw/sourcefacts不被污染。visibility/const/annotation/位置/真正COMPILER_ADD等分项验证，不靠PRIMARY位代替。 |
| `CjoSourceExportPlan.bodyMembers:289–292`、保存type/params/selected body路径 | 消费analysis的同一output顺序及真实canonical根；PreSave/FINAL政策独立，不因G存在而强存所有body。 |
| Producer `sourceFunctionBodyInfo:871–885,declarationInfo:895...` / `CjoCanonicalSourceEncoder.functionBody:79–99` | 参数引用与G规范body来自同一完成产品，原类型/owner/const/body policy保留；不在encoder分配第二symbol或临时插赋值。 |
| 原copy/publication/invalidation与field关联consumer | 完成view含原节点身份；复制/结构更换后重新验证/派生本代产品，不复用上一代列表。原field参数映射、scope/初始化检查继续使用physical声明域。 |

这份闭包只涉及本次P/G/字段产品，不要求把所有声明消费者都改成outputview。原primaryForms golden如要修正，可使用上面15项纯官方Field kind/visibility事实和raw列顺序；SOURCE/G证明缺口应先由主线程处理，不能通过修改正确body/expected掩盖。报告本轮不修改任何期望，也不把compiler AST观察计作原联合测试通过。
