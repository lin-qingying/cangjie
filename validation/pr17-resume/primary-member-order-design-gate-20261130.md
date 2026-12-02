# Primary 成员顺序：KotlinParityGatekeeper 设计门（2026-11-30）

**采用主线程最后修正的职责落点：raw 字段 materializer 保留 source primary 槽位，仅追加 fields；Native 保存顺序在既有 CjoSourceExportPlan.Builder.bodyMembers(owner) 的筛选后、immutable 缓存前投影。该设计方向通过审查，具体补丁与行为仍待复审。** 不采用 raw 私有 state 输出 view，不将 Native 保存排序混入 Preparation.exportMemberInput。没有批准只删 append 而让 CJO body 回到 raw 顺序。

## 输入、受测状态与证据身份

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`。本轮开始及写入前 HEAD 均为 `06f3465f28f684e241d4208c7920f2da7fe39267`。
- 已读根 `AGENTS.md`、同目录 `parser-parity-gate-20261130.md`、`parser-kotlin-mapping-20261130.md` 与 `parser-official-authority-20261130.md`；继续采用 `kotlin-cangjie-frontend-parity` 的 Gatekeeper 标准。本任务只读生产，唯一写入为本报告，使用 apply_patch。
- 当前正式 Gradle 联合窗口 **由主线程提供**：PSI 6 项中 3 fail，LT 19 项中 5 fail，共 8 个 primary 失败，分类为 4 primaryForms golden + 4 sharedFieldCompletion。联合尚在 `frontend:test`，Linux 输入保持冻结。本轮没有读取该窗口完整终态 XML，不把旧“原 5/6 项”窗口当成当前 8 项，也不将此进行中窗口记为完整联合通过或结束。
- K 固定对象：`3c7a5041f238102285764d370665f56f587f9dc4`，根 `D:/code/intellij/cangjie/external/kotlin`；N 固定对象：`14276740ffec1262b81b6b5236b1d840af270b37`，根 `D:/code/intellij/cangjie/external/cangjie_compiler`。上游行号均由固定对象 `git show` 取得，未切换 checkout。
- C 路径为本工作树内相对路径，下文生产源码行号属于 `06f3465f2`。这是候选设计审查，没有新生产补丁，不签发实现已通过或 100% 全项目 parity 结论。
- 没有运行 Gradle/cjc/production test，没有改生产、expected 或 Linux 冻结输入，没有提交或推送。string helper 已取消；native string/raw 表示差异继续属于历史审计。

## 检查一：实际根因及 raw 完成产品边界（P-G1、P-G3）

C:`cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/PrimaryConstructorParameterFields.kt:21–25` 声明只完成字段、不授予 macro construction 完成身份；但 `materializeFields` 在两处移动原 source constructor：

1. `51`：无成员参数时调用 `appendPreparedConstructor`，随后创建字段 state。
2. `107–110`：追加生成 fields 后，同样调用该方法。

实际 mutation 在 C:`ImplicitConstructorDeclarations.kt:74–79`：按 `===` 查唯一原 constructor，`removeAt` 后 `add`。因此发生变化的不只是新增字段，而是旧语法成员槽位。这与 C:`cfir/raw-cfir/light-tree2cfir/test/org/cangnova/cangjie/cfir/lightTree/PrimaryConstructorMemberFieldRawCfirTest.kt:277–300` 的原列表加 fields、body 身份及字段关系合同直接冲突。

可静态推出两个例子：

| 输入 | 当前 materialize 后 | 候选 raw 合同 | Native 保存产品 |
| --- | --- | --- | --- |
| Rect `[P, area]`，派生 width/height | `[area, width, height, P]` | `[P, area, width, height]` | `[area, width, height, P_as_G]` |
| Boundary `[P1, P2, declared]`，只由选中 P1 派生 kept/mutable | `[P2, declared, kept, mutable, P1]` | `[P1, P2, declared, kept, mutable]` | 这是负面 raw 输入，不能从此推出合法 Native 输出或认可第二个 primary |

`P_as_G === P` 表示同一个真实 constructor 在保存格式中承担生成 init 输出职责，**不是复制一个节点、替换 symbol、删掉 source primary 或在字段 state 中模拟执行正文**。

必须保留 `materializeFields:59–110` 的参数 owner/module、独立 status/type/source/annotation、STATIC 参数排除、`bindPrimaryConstructorParameterField` 与 derived metadata slot；保留 `checkMaterializedFields:134–147` 的 primary/参数/type-parameter 身份、declarations 有序快照及双向关系校验。重复调用继续验证同代次图，不能按名字重绑、重新生成 fields 或接受改变后的成员列表。

取消上述两次移动后，state 的 declarations 快照应记录 **原语法列表 + 本代 fields**；无成员参数也记录原序列。state 继续证明本 materializer 的工作，不承担任意 SOURCE 输入准入或 Native 输出序列职责。

C:`MacroConstructionApi.kt:102–108,1381–1395` 的 materialize/check/seal/success 边界保持。`ImplicitConstructorDeclarations.finalizeImplicitConstructorDeclarations:34–65` 还有真正 implicit constructor 的 append/创建/移除职责，不得因删除 materializer 的两次调用而把该独立路径一并删除或搬到 raw字段 state。

## 检查二：无 raw state 的正确 SOURCE 输入（P-G1、P-G2）

已核 C:`cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CfirPrimaryConstructorMemberFieldSerializationTest.kt:93–153` 的 `producerRoundTripsMemberFieldsAndParametersWithoutAccessors`：

- `withRawLinks=false/true` 都直接调用正式 producer；false 明确断言 parameter/field 双向 links 全为 null。
- `sourceFile:192–259` 直接建立 source CfirConstructor 与 fields，decls 是 constructor + fields；没有调用 raw materializer，也没有其私有 PrimaryConstructorFields state。
- `239–244` 在 false 模式分别设置真实 `isMemberParameter` 位，在 true 模式绑定 raw links；两者均需输出独立 VarDecl/FuncParam 的成员位。
- `260–274` 使用正确 SOURCE fixture 注册、依赖与状态准备；`114–153` 要求 7 个 declaration、2 VarDecl、1 FuncDecl、0 PropDecl，并 round trip primary、参数位、field位与 let/var。

这是当前测试源码规定的正确输入合同，本轮没有执行它。**禁止给所有 Source primary 强制私有 raw state，禁止缺 state 时改用旧排序/重新 materialize/名称重建/兜底 view。** “已完成 SOURCE 输入”与“经 raw materializer 生成 fields”不是同一凭证。

因此，第一版“扩展 PrimaryConstructorFields，公开 Native members view”方案拒绝。第二版“正式 Preparation 根据已完成输入投影”不再依赖 raw state，准入方向成立；但主线程最后一版已有 save plan owner 更精确，无需新公开 view API。

## 检查三：Preparation 与既有 save plan 两个落点的比较

| 边界 | 当前职责与证据 | 审查判断 |
| --- | --- | --- |
| C:`CfirCjoPackageMetadataProducer.Preparation.exportMemberInput:248–260` | family 原成员选择/合并/抑制或物理 source/imported 成员，再做 packageDeclarationProjection | 保留原选择。它是分析输入边，不是仅用于最终 body 编码的排序边 |
| 同文件 `156,163,188` | 同一 callback 进入定义收集、ExportAnalysisInputPreparation.Work、CfirExportAnalysis.analyze | 在此排序虽可统一 CJO 输入链，但会让分析看到输出顺序，扩大本次两阶段修复的影响面 |
| C:`CfirExportAnalysisInputPreparation.kt:107–119,160–169` 与 `CfirExportAnalysisInputSnapshot.kt:331–334,723–731` | 冻结/校验 member input，另保留 physical 定义与 SOURCE owner 关联 | 不改这些输入或身份校验，不将 raw/source 槽位改成保存格式槽位 |
| C:`CjoSourceExportPlan.Builder.bodyMembers:289–292` | 读取 analysis.memberDeclarationsOf，执行 selection 与原 enum 排除，再 immutable 缓存 | **本次应放在此处**：筛选已完成，缓存是 Native 输出产品，不改变分析输入 |
| 同文件 `330–333` | 同一 bodyMembers 列表驱动成员保存递归及保存事件 | 投影必须发生在此列表形成时，不能仅在最终 ClassInfo 编码时排序 |
| C:`CfirCjoPackageMetadataProducer.Context.bodyMembers:746–748,920–930,962` | 只读 prepared.plan.bodyMembers，编码 Class/Struct/Interface/Enum/Extend body | Context 不添加第二套排序；writer、ref 池也不重新读 owner.declarations |

此处 save plan 在 C:`CfirCjoPackageMetadataProducer.finishPreparation:213–224` 的 read-only 完成边界内创建，仍属于正式 export preparation，符合用户补充的“从已完成产品生成有序输出 view”。“analysis 与 plan 使用不同有序 view”不是违约：它们分别记录 SOURCE 输入和 Native 保存产品；必须保持成员身份及 selection 来源相同，不能借顺序差异创造或删除成员。

`CjoSourceExportPlan.prepare:58–62` 有 inventory 与最终 planned 两次 Builder；投影要在两次都走同一个 `bodyMembers` 方法。结果 `bodyMembers` map 在 `140–142` 冻结，列表/IdentityHashMap 的 immutable 实现在 `573–575`。不要只改第二次 Builder、只改 Context，或暴露底层可变 backing list。

### 必须实施的精确输出规则

1. 先保留现有 family 选择、`selection.shouldExportBodyMember` 及 enum 排除得到列表 S。
2. 仅 class/struct 输出 owner，且是真正 captured SOURCE 定义，才适用本次源 primary 投影。imported/borrowed owner 保留原格式顺序；family 的物理定义身份与输出 owner 两条边保持既有 `familyOutputOwners` 产品。
3. 对 S 中合格的 source primary 做稳定身份分区：未命中成员保持相对顺序，命中的同一个 constructor 引用按原选择顺序进入 G 输出尾部。普通 init/secondary、enum、非 primary helper 不命中。不得按名称、源码文本或比较相等克隆/匹配 constructor。
4. S 中没有被选择的 constructor 不得补回。family common/specific 仍由旧选择决定，不能用 owner.declarations 或 raw state 覆盖 S，也不能额外用 distinctBy/name 去重。
5. 校验投影前后对象多重集合、symbol、parameters、所有权不变；这是排列，不是生成 fields 或 prepare body。不要使用 `firstOrNull/singleOrNull` 在多项/异常输入时静默换路径。
6. 非命中元素的相对顺序不变不等于任意 existing implicit 的绝对末位不变。合法实例 source primary 不应再有额外默认实例 init；用原资格规则验证此边界。若某受支持完成输入确有两者共存，必须独立证明其 Native 顺序，不能以稳定分区之名将原 implicit 尾项移到前面或新造兜底规则。负面 raw static/multiple-primary fixture 不授予这样的合法输出证据。

## 检查四：可复用的 primary 判据与 Native G 表示

本版本 CFIR constructor 模型暴露 `CfirConstructor.isPrimary`（C:`cfir/cfir-tree/gen/.../declarations/CfirConstructor.kt:43`），真实 primary 实现在 `impl/CfirPrimaryConstructor.kt:88`；本轮对相关模型与 CJO/provider 源码检索未找到可引用的 `ConstructorKind` enum，不能凭该概念名称发明已有 API。

可复用的完成输入判据是 `analysis.isSourceDeclaration`：C:`CfirExportAnalysisInputSnapshot.kt:202–204` 已冻结 `origin.fromSource && cjoOrigin == null` 且存在真实 sourceFiles 归属。不要仅凭 `source != null` 判定，二进制位置/借用 source 不授予 SOURCE 身份。

`isSourceDeclaration && isPrimary` 仍不够：C:`CfirImplicitConstructorBuilder.kt:22–34` 生成的 implicit constructor 也标 primary，origin `Synthetic.ImplicitConstructor` 本身 `fromSource=true`。C:`CjoSourceFormatInputs.kt:327–332` 已有 G 身份位的判据：constructor 写 CONSTRUCTOR，primary 且 origin 非 Synthetic.ImplicitConstructor 才写 PRIMARY_CONSTRUCTOR。save plan 应复用这套模型/完成分析事实的语义，不依赖 fields 是否存在、参数长度、raw links、body 是否非空或私有 raw state。

raw materializer 的 private `isDeclaredPrimary:151–152` 另排除 `source.kind == ImplicitConstructor`，不能直接导入为输出准入 API；它服务 raw 参数事实筛选，也没有输出 SOURCE captured ownership 检查。若需要局部 predicate，留在既有 save plan owner、按完成输入和显式/implicit 身份实现；不要为本次排序增加公开模型 enum、字段产品 view API 或通用 adapter。对 fake implicit source 标记与 origin 不一致的输入，应由原模型不变量拒绝，不能以它授予“另一种 G”。

### 固定上游证据与证明限度

- K:`compiler/fir/raw-fir/psi2fir/.../PsiRawFirBuilder.kt:1267,1952–1968` 在 raw owner 构建 primary、参数 property、body。K 没有在字段物化末尾移动既有 primary 的方法。本仓保留仓颉 body 源顺序与真正 fields；不导入 Kotlin property/accessor 语义。
- N:`src/Sema/Desugar/DesugarInTypeCheck.cpp:153–185,242–280` 在原 P 所在列表后追加 fields 与生成 FuncDecl init；G 保留 constructor/primary 属性，原 P 不由该代码移槽。`672–682` 的执行顺序为 leading super → 成员参数赋值 → 用户正文。
- N:`src/Modules/ASTSerialization/ASTWriter.cpp:451–507,1317–1323,1397–1404` 的 GetBody 在已脱糖成员上执行原 selection/specific 插入后写 body，证明 Native 保存 owner 有独立有序选择职责。N:`src/AST/Node.cpp:620–637` 保持 class/struct 原成员遍历序。
- C:`CjoSourceFormatInputs.kind:219–234` 将 CfirFunction（包括 constructor）编码为 FuncDecl；上述 PRIMARY_CONSTRUCTOR 位与 C:`CfirSourceGraphProducer.function/functionBody:203–238` 的完成签名/正文产品，支持 **同一 constructor 身份在保存时作为 G**，无须复制第二个可调用 symbol。

这些证据解除“必须移动 raw P 才能表达 G”的前提，不意味着每个 raw body 已具备完整 Native 脱糖语义。C:`CfirDeclarationsResolveTransformer.transformConstructorContent:659–686` 和 SOURCE 的函数完成检查必须保留；顺序投影不能生成 `this.field = parameter`、补 Unit/父调用或绕过 body readiness。现有 round-trip fixture constructor 可以没有正文，本测试并未证明 PctorCounter 的参数赋值/用户赋值执行语义。此项继续按原正式 SOURCE 正文门核验，不在本排序修复扩展后端或 body 实现。

## 检查五：SOURCE 图是否定义 nominal body 顺序

**核验结果：SOURCE 图记录声明身份/owner、表达式与函数正文，不持有 nominal 输出 body-members 列表。** C:`cfir/semantics.api/src/org/cangnova/cangjie/cfir/source/CfirSourceGraph.kt:368–393` 的 functionBodies、declarationOwners、functionContexts 等 map 没有 nominal body 序列。

C:`CfirSourceGraphProducer.produce/indexDeclaration:72–94,126–165` 从实际 source 图/family 访问成员登记 owner，继续遍历完成正文；顺序可影响生成图的遍历过程，但不决定 CJO ClassInfo.body 的顺序。CJO 的 memberBodies 在 `CfirExportAnalysisInputSnapshot:725–731` 单独捕获，save plan 又形成自己的输出 bodyMembers。

所以本候选 **不迁移 SOURCE producer 的成员 traversal，不修改 declarationOwners，不让保存排序回写 inherited/source child 边**。同 constructor 和 fields 身份不变时，无须因 nominal body 输出顺序不同而新增 SOURCE nominal-body product。SOURCE 也不只是一个“身份空壳”：其真正函数/initializer/expression 内容与完成校验仍须完整保留。

## 检查六：CHIR、布局、Wasm 与其它消费者的精确范围

### CHIR 的实际读取与静态影响

C:`chir/cfir2chir/src/.../Cfir2ChirFileConverter.kt:86,104–123` 先递归登记所有 header；`258–288` 在 class/struct 转换时直接消费 declaration.declarations；它没有调用 CJO export plan。故 CJO view 不会自动变成 CHIR 的成员序列。

但是，**本次不需要为了 CJO Native body 次序迁移 CHIR**，已有证据如下：

- `Cfir2ChirIds.kt:29–39` 的 declarationId/callableId 由同一 symbol.debugName 产生；保留对象和 symbol 只改变 primary 列表槽位，不改变这些 ID。`Cfir2ChirDeclarationStorage.kt:73–90` 按 symbol 保存 header/函数，全部 header 在 body conversion 前登记，不靠 primary 先后位置解析调用。
- class 的 field 子序列由 `memberDeclarations.filterIsInstance<ChirVariableDeclaration>()` 取得；struct 在 `Cfir2ChirFileConverter:280–288` 从同一 members 过滤 fields。将 P 留回原语法槽不改变 fields 与 fields 的相对顺序，原普通字段及派生 fields 的布局顺序不变。
- C:`compiler/codegen/src/.../types/LlvmAggregateMemberLayout.kt:28–35` 对 class 过滤 variables、对 struct 使用 fieldDeclarations；C:`compiler/wasm/wasm-codegen/src/.../lowering/WasmTypeMapper.kt:256–259` 同样按 field 子序列布局。因此仅 P 的位置变化没有字段 offset 改变的静态依据。
- C:`compiler/wasm/wasm-codegen/src/.../lowering/WasmCodegenPlan.kt:54–61,119–123` 从 allDeclarations 取函数，按 semanticId 排序，再生成名称/函数表索引；primary raw 槽位变更不改变同一函数集合的排序/调用目标索引。

这些是读取合同和排列的静态证明，不是新 Wasm 运行结果。不能写“真实 Wasm 行为已复验不变”，不能仅凭符号 ID 稳定证明任意 body、常量数据或 ABI 都正确。本轮不运行后端；原支持范围中的真实调用/字段访问/初始化回归由主线程后续窗口证明。

N:`src/CHIR/AST2CHIR/TranslateASTNode/TranslateClassDecl.cpp:71–88` 与 `TranslateStructDecl.cpp:31–48` 明确忽略原 PrimaryCtorDecl，只翻译已生成 FuncDecl。该 AST→CHIR 的 G 概念职责可以核对，但其代码并不要求本仓 CHIR 通用 memberDeclarations 必须保留 Native AST/CJO 混合声明列表的字节顺序。若未来任务要求 CHIR 序列与 Native 保存序列完全一致，应在 `Cfir2ChirFileConverter` 的 class/struct 输出边界单独迁移，并给出真实顺序消费者依据；不能为这次 raw+保存门引入 CJO 模块依赖或扩大 H6 支持范围。

### 本次应改与不应改的方法边界

| 消费者 | 本次职责 |
| --- | --- |
| `PrimaryConstructorParameterFields.materializeFields` | 取消两处对 source primary 的列表移动，保留 field append 与原 guard/state |
| `CjoSourceExportPlan.Builder.bodyMembers` | 在完成筛选后执行 source class/struct G 输出顺序投影，并冻入现有产品 |
| `Preparation.exportMemberInput/collectFamilyExportNode` | 保留 source/imported/family 原选择和顺序，不新增排序 |
| `CfirExportAnalysisInputPreparation/InputSnapshot/Analysis` | 保留原输入与 initialization/linkage/physical ownership 校验 |
| `CfirSourceGraphProducer` | 保留原身份及实际正文生产，nominal 输出排序无需迁移 |
| CJO `Context.bodyMembers`、writer | 继续统一读 plan；无第二次排序、无原对象 mutation |
| raw renderer、PSI/LT fixtures、macro seal | 保留 raw 完成合同和正确断言，不改 expected 迁就副作用 |
| `finalizeImplicitConstructorDeclarations` | 保留真正 implicit/default 构造职责与原尾部合同 |
| CHIR/LLVM/JVM/Wasm | 本次不要求生产迁移；静态字段/ID证据如上，实际行为没有新执行证据，原 H6 余额不扩展 |

## 检查七：P-G 状态、具体阻塞与验收输入

| 原门 | 本次设计状态 |
| --- | --- |
| P-G1 阶段/表示 | **设计方向解除**：raw P 不移，G 序列属于现成 save product；原 state 不当 SOURCE 凭证。待补丁实际无 mutation、源/input/view 身份与顺序证据 |
| P-G2 fields kind/status | **仍须保留并复验**：独立 fields/member 位/let-var，不改成 property；无 raw links 的正确输入也必须可导出 |
| P-G3 shared-field 原断言 | **根因已定位**：取消两次移动可静态恢复 append-only 合同；不能修改原断言。尚未运行候选，不记四项已绿 |
| P-G4 负面 raw | **保持独立门**：multiple/static/member-after-ordinary 输入不授予合法 Native 输出证据，不能以修 raw列表放宽诊断 |
| P-G5 默认/执行顺序 | **保留原门**：显式零参数 primary、普通 init 与 default资格分别处理；列表投影不改变赋值执行顺序 |
| P-G6 真实回归 | **OPEN**：当前 8 fail 是主线程正式窗口输入；候选未实跑，frontend:test 尚未终态，不补写通过数 |

拒绝以下具体变更：

1. 只删 append，没有在 save plan 的保存递归/最终 body 产品统一形成 G 尾序；或只在 Context 编码时临时排序。
2. 要求 raw private state/links/fields 存在，或缺 state 时退回另一条成员来源/排序；破坏 withRawLinks=false/true 的合法 SOURCE fixture。
3. 把排序放在分析前，回写 owner.declarations，或重造 constructor/field/symbol、参数/owner、macro 完成身份。
4. 在 projection 中重做 family 选择、补回受抑制 common、删除 imported/secondary/implicit、按名字去重；或不区分 Synthetic.ImplicitConstructor 与 source primary。
5. 修改正确 sharedFieldCompletion 断言或批量接受 primaryForms golden。取消移动只保证 raw append-only；旧 golden 还含 prop 对 field、派生字段槽位等差异，不能声称此设计自动修复全部 8 项。
6. 将身份/字段排列静态分析写成新 Wasm/production test 通过，或为取得 Native 输出列表原样排列扩大后端/H6 实施范围。

主线程候选应给出：raw `[原成员]+fields` 与原 body/双向关系 guard；plan S 与 G view 的逐对象顺序、多重集合、不可变性；Context 实际 ClassInfo/StructInfo body 对应；withRawLinks=false/true 正式 producer 和 round-trip；source/imported/family、secondary/explicit-empty/default 的原 selection 控制。保留实际原 8 selector/失败 key 和受测 SHA，不将四项 raw 边界解除等同四项 golden 或整个联合通过。成员参数执行语义、原支持范围内 Wasm 行为和其它余额按各自原门记账。

**最终设计门：ACCEPT_WITH_CONDITIONS，选 CjoSourceExportPlan.bodyMembers 的既有 Native 保存 owner；raw 字段产品只追加 fields。实现与测试门仍 OPEN。本报告没有修改生产/expected、没有执行 Gradle、没有改变当前冻结输入。**

## 追加实际补丁 gate：raw P 与 Native 保存顺序

**SCOPED PATCH ACCEPT。所审排序实现与本报告最后确定的 owner 边界一致，未发现需要阻塞本次排序补丁的生产代码修订。** 这只批准 raw 成员/字段顺序、CJO 保存计划投影及本次两份 golden 的语义修订，不批准完整 Native G 正文/全部属性/正式 SOURCE 闭合，也不宣称测试已通过。

### 审查版本与只读范围

- 读取开始 HEAD 为 `06f3465f28f684e241d4208c7920f2da7fe39267`，先取得用户所述未提交 diff；读取期间外部协作者将补丁提交为 `608d5aa251929084af1340f9a9d6148dd7e2919c`（2026-11-30 04:12:20 +08:00），tracked diff 随后清空。
- 本轮没有执行该提交、stage 或推送。为避免把空 diff 当成没有修改，已重核 **06f3465f2 → 608d5aa25 的固定差异**，其中仅多了已观察的格式整理与官方证据/交接文件。本节生产行号以 608d5aa25 为准；报告写入前该 HEAD 未再变化。
- 审查生产/测试/expected 共六个文件：字段 materializer、implicit helper 注释、save plan、原 serialization 测试，以及普通/lazy 两份 primaryForms golden。Preparation、Context、SOURCE producer、macro seal、共享字段原断言、CHIR/后端均无代码 diff。
- 执行的是 Git diff/行号阅读、`git diff --check`、文件 hash 和既有证据/文本的静态比对；没有运行 Gradle/cjc/production test，没有修改生产/expected 或冻结的 Linux 输入。当前八项旧失败不能由静态 ACCEPT 补记为八项通过。

### 追加检查一：字段物化与完成 state

C:`PrimaryConstructorParameterFields.kt` 的实际差异只删除无成员参数分支和生成字段分支的两次 `appendPreparedConstructor(owner, primary)`，并准确更新中文注释；`declarations.addAll(generated.map { it.second })` 保留。

原 parameter/type-parameter/primary 身份、field status/source/type/annotation 生成、双向绑定、metadata derived slot、state 记录和重复调用 `checkMaterializedFields` 均未改动。state 的 declarations 快照现在自然取得 raw 原成员 + 本代 fields；无成员参数分支保原列表。原 body 没有替换或插入赋值。此修改修正了字段完成方法越界移动原 source primary 的实际根因。

C:`ImplicitConstructorDeclarations.kt` 只有三行 KDoc 职责说明调整，`finalizeImplicitConstructorDeclarations` 和 implicit append 的方法体未改；没有删除真正默认实例 init、移动 secondary 或授予字段产品 macro completion 身份。

### 追加检查二：实际 save plan 投影

C:`CjoSourceExportPlan.kt:289–313` 已按原设计实施：

- `289–296` 先读取 analysis 成员、应用原 `selection.shouldExportBodyMember` 和 enum 排除，再调用 `prepareBodyMemberOrder`，最后经既有 immutable 包装与 members cache 发布。
- `307` 限定 class/struct 且 owner 为 `analysis.isSourceDeclaration`；其它 owner 返回已经筛选的原 selected 顺序。这是合法的保存域分类，不是“缺 raw state 回退”。
- `308–312` 使用 `selected.partition`，只移动 `CfirConstructor && isPrimary && origin != Synthetic.ImplicitConstructor && analysis.isSourceDeclaration(it)`。partition 保留两组内部相对顺序，列表元素仍是原引用；没有名字匹配、复制、去重、添删成员或修改源列表。
- Source 准入仍用 C:`CfirExportAnalysisInputSnapshot.kt:202–204` 的 captured origin/cjoOrigin/sourceFiles 事实。真正 synthetic implicit 虽可能 fromSource，仍被 origin 排除；imported primary 不被赋予 SOURCE 身份，secondary 的 isPrimary=false 不命中。
- `351–354` 保存递归消费同一 `bodyMembers`；`594–597` 的不可变列表/map 构造保留。原 inventory 与 planned 两次 Builder 都经过此方法，不存在只改编码最终 body 而保存递归仍用旧序的分叉。
- CJO Context 仍在 `CfirCjoPackageMetadataProducer.kt:746–748` 使用 `exportPlan.bodyMembers`；没有第二次排序。`Preparation.exportMemberInput` 与 family 原选择未改，SOURCE/input/initialization 分析仍看到原物理成员序列。

因此，scope 内真实 Source primary 的 Native 输出职责位于筛选后保存产品，raw P 原位不再承担 Native G 列表位置。selected 中的 imported/secondary/implicit 成员自身不命中并保留相对顺序；这不新增任意非法 static/multiple-primary 输入的 Native 成功资格，也不承诺某未证共存案例中 implicit 的绝对槽号不变。已有默认构造资格/负面诊断仍独立执行，本次未修改它们。

### 追加检查三：原 serialization 测试保留与新增断言

C:`CfirPrimaryConstructorMemberFieldSerializationTest.kt` 的固定差异保留全部 `withRawLinks=false/true` 原断言、7 项 declaration 计数、成员参数/字段位、let/var 和 round-trip；没有要求私有 PrimaryConstructorFields state，也没有在 false 模式补 links。

新增 `sourceMembers` 保存原序列，producer 后 `assertEquals(sourceMembers, owner.declarations)` 与 `assertSame(constructor, owner.declarations.first())` 检查原 source 列表及 primary 身份未被输出改动。`119–124` 从实际 `CjoClassInfo.body` 的引用读取声明 kind，要求 `[VarDecl, VarDecl, FuncDecl]`，覆盖直接正确 SOURCE 输入的 G 输出尾序。

该索引使用 `ref - 1` 与 producer 的一基 declaration index 合同一致（`CfirCjoPackageMetadataProducer.kt:613–614,976–978`），不是从全表枚举顺序猜 body。两个 VarDecl 的独立身份/类型顺序仍由原断言及稳定 partition 保留；新增 kind 检查本身不是完整 G body 或全部 family/imported 行为测试。本轮未执行此测试。

### 追加检查四：两份 golden 的独立语义门

已读并校验 `primary-official-dump-20261130/manifest.json`、原始 stdout/stderr、direct-members 工具摘要，以及 `primary-member-order-official-20261130.md`。实际文件 hash 与 manifest 一致：

| 证据 | SHA-256 / 事实 |
| --- | --- |
| 原 `.cj` | `7CCB9C8A76AEDBD064DC2979955CA2B3619EBEFF406292600F9F07452AE3E072`，06f3465f2/608d5aa25 Git blob 同为 `f58013551cf919e2c156f24b47ab960f6d2e3784` |
| 原始 stdout | `FA085104E5DBAC52E3C7E4F8DE5A1712D3D80FA65972A292D37682B901B72006`，7973 行 |
| 原始 stderr | `4B9C29CEC3F4BA1F519BD26FF09262C63FD2407880D96B11E946E95A510A139A`，唯一 `sema_missing_entry`；cjc 退出 1，不是编译成功 |

对普通/lazy 两份 golden 逐 owner/参数静态核对：各有 15 个派生 field，kind 与 let/var 均符合官方摘要；访问性为 13 INTERNAL、secret PRIVATE、level PROTECTED，零项不匹配。未继承 primary 的 public/private/protected/const 属性；没有把 native 后期 INITIALIZATION_CHECKED 等状态强塞 raw 期望。

派生字段现在位于各原 source 成员尾部，primary 保原语法槽。使用 15 个官方派生字段的 owner/name 键排除对应 old prop/new field 行后，两份 golden 的其它行各自与原版本相同（仅末尾换行规范化）。故用户原 constructor body、普通方法、PctorNamed.label、PctorPlain.stored、普通 init 与其它 raw 内容没有为过测试而改写。

此证据支持两份 golden 的 **Field kind/visibility + raw 成员位置** 修订，独立于输出 G 投影；本节没有把 native 完成 AST 顺序直接当 raw dump。原共享字段边界断言未改，不能用 golden 修订代替其四项实际回归。

### 追加检查五：正文历史余额与 scoped gate 状态

Authority 对 `06f3465f2` 的 SOURCE G 参数到字段赋值缺口已明确考证，排序提交没有修改 `CfirSourceGraphProducer`、原 body 或 encoder。该缺口及 G 全部属性/provenance 的其它未闭合事实继续记为历史 S3/SOURCE 余额，**本次排序门不要求因此扩展 body/后端实现，也不宣称完整 G 已验收**。

| 门 | 本次实际补丁结论 |
| --- | --- |
| P-G1 raw/source/保存顺序分层 | SCOPED ACCEPT：源列表不移动，完成 save product 投影同一对象 |
| P-G2 本次 15 Field kind/visibility | 静态语义核对通过；原 links=false/true 测试合同保留 |
| P-G3 append-only 原断言 | 代码根因修正、原断言保留；四项运行结果仍待实证 |
| P-G4/P-G5 | 原负面诊断、默认 init、执行正文门未放宽；本次不关闭完整执行语义 |
| P-G6 | 本轮没有新 Gradle/production test；八项旧失败及联合终态继续按主线程真实窗口记账 |
| CHIR/Wasm/H6 | 无生产改动；前节静态影响范围保留，不追加真实后端通过结论、不扩 H6 |

**当前无 scope 内代码 blocker。允许按现有排序补丁进入原定回归；不要求为历史 G body gap 扩大修改。最终结果须分别记录排序/字段回归与未闭合 S3/SOURCE 余额，不能把本 SCOPED PATCH ACCEPT 写成全 G、全模块或真实 Wasm 验收。** 本轮只追加本报告，没有修改生产/expected、运行 Gradle、提交或推送。
