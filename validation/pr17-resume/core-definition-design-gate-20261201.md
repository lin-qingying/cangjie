# Core 当前定义产品设计门（2026-12-01）

## 检查一：判定、版本和证据边界

**SCOPED DESIGN ACCEPT：接受本轮提出的职责划分；下列完整迁移合同属于设计的必要条件。未授予实现 ACCEPT、Kotlin 全框架一致性验收、R41 行为通过或 SOURCE/原70项关闭。**

审查角色为 KotlinParityGatekeeper。本角色只读生产和测试，唯一写入为本报告；未跑 Gradle、cjc 或生成子代理。CFIR 工作树为 `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie`，读取 HEAD 为 `64e320ce17dacdc8f15a317a01a09bd5350d30b6`；本报告写入前 `git diff --name-only HEAD -- cfir compiler docs` 无输出。其它角色正在修改 validation 下的运行配置，本角色未操作它们。

Kotlin 参考根为 `D:/code/intellij/cangjie/external/kotlin`，固定对象 `3c7a5041f238102285764d370665f56f587f9dc4`，沿用本会话已实读的固定对象正文，新增核对 FILE 序列化。下文 C 坐标是本工作树该 HEAD 的文件；每个源码门列出绝对文件坐标。K 坐标均为参考根中的固定对象。

本轮 authority 返回的实测事实：v1.1.0 用真正60个源码和 `--no-prelude` 编译 Core 成功，产物 `imports=[std.core]` 来自30个声明 Position，nominal/generic FullId 和 Object→Any 均为 Current；Windows 测试 CJO 实际版本为1.0.5。本文采用这些已返回主线程的事实，不冒称本角色重新执行或核验过原日志、产物/hash及逐位置账。测试资源路径不是其版本证明；不得再称其为宿主1.1.0。

用户明确保留 R41 `metadata.imports.isEmpty()`。因此本地目标是**比该官方一般产物更严格的、显式当前输出定义与位置来源映射合同**，不能由官方一般产物是否有 self-import 裁决此断言；也不能把 self-import 一律归为定义缺失。必须分别追踪 FullId、Position 和其它实际使用 imports 的槽。

## 检查二：Kotlin owner 边界

| 固定 K 源码坐标 | 本设计受约束的职责 |
| --- | --- |
| `D:/code/intellij/cangjie/external/kotlin/compiler/fir/fir2ir/jvm-backend/src/org/jetbrains/kotlin/fir/backend/jvm/FirBuiltinsSerializer.kt:38`，`FirBuiltInsSerializer.serialize`，58–66 | 实际文件声明和指定 provider 根在包内容装配时选定；serializer 不自动把同包库库存变成定义。C 的五 builtin 根装配保持独立，不造 Object/Any。 |
| `D:/code/intellij/cangjie/external/kotlin/compiler/fir/fir2ir/src/org/jetbrains/kotlin/fir/backend/Fir2IrDeclarationStorage.kt:230`，`getDependenciesIrModule`；245–273 | 外部声明保持原 module/owner。C 不改 canonical 库对象的 origin、symbol、moduleData、semantic isImported 或 content owner。 |
| `D:/code/intellij/cangjie/external/kotlin/compiler/ir/serialization.common/src/org/jetbrains/kotlin/backend/common/serialization/DeclarationTable.kt:27`、93、100 | builtin/signature table 登记只提供身份；不能代替输出定义选择。 |
| `D:/code/intellij/cangjie/external/kotlin/compiler/ir/serialization.common/src/org/jetbrains/kotlin/backend/common/serialization/IrFileSerializer.kt:1530`、1206 | 保存实际 file.declarations；实际 body 与保存政策分开。C 产品的 definition、availability、已完成内容和本次选中保存槽必须分别表达。 |
| 同一 `IrFileSerializer.kt:1402`，`serializeFileEntryId`；1420，`serializeFileEntry` | 序列化实际 IrFileEntry，保留名称和相关行信息，再由输出 FILE 池编号。它不能作为同名文件或同包位置自动提升权限的依据；CJO 的原 FILE/binder 与位置授权是本地格式合同。 |
| `D:/code/intellij/cangjie/external/kotlin/compiler/ir/serialization.common/src/org/jetbrains/kotlin/backend/common/serialization/IrModuleSerializer.kt:57`、68–72 | imported signatures 是 referenced 减 exported；这是引用定义集合，不能拿来解释 CJO Position imports。 |
| `D:/code/intellij/cangjie/external/kotlin/compiler/cli/cli-js/src/org/jetbrains/kotlin/cli/pipeline/web/WebKlibInliningPipelinePhase.kt:36`、58；同目录 `WebKlibSerializationPipelinePhase.kt:29` | preparation 的实际结果进入后续 serialization；编码阶段不补 provider 发现、loader、复制或解析。 |

`CjoCurrentPackageDefinitionProduct`、限定 SDK 定义投影和位置输出授权是用户要求的 CJO 保存合同；K 没有这些可照搬的同名类。接受的是这些合同与已核 K owner 边界一致，不能用它们宣称所有 Kotlin 模块/类已原样对齐。

## 检查三：产品的最小完整 owning 闭包

这里的“最小”指只闭合实际选择所需要的拥有边与保存槽，不缩减任何已选择产品的 header/content，不扩成整包 SDK 或全 providers 库存。

### 3.1 四类输入保持分离

1. Source 已有定义及实际 family 输出关系：原文件、原声明、Source header/type-use/graph、真实 owner/位置；包括原 Box、CType、五 builtin 以及 builtin 自有 TP。合成 builtin 单独保留其 factory 资格，不能当作具有源码位置的 Source 声明。
2. selected SDK 定义：限定 request 选出的 canonical 原对象、实际 source/binder/session、公有/私有原 header、输出 definition identity；完成输出投影不修改原树。
3. borrowed headers/类型/常量字段/位置来源：只提供其已完成输入，不能因为被 work/result/snapshot 捕获就成为输出定义。一个 borrowed header 若确需成为 Current target，必须通过真实的新定义选择和最终保存证明取得资格。
4. 内容及输出授权：每个 definition 的 annotation/default/body/initializer 保存 availability、完成结果、实际本次 selection 分开；FullId/类型 use 授权和 Position use 授权分开。

### 3.2 必须闭合的 owning 边

| 入口 | 完整闭包及边界 |
| --- | --- |
| selected nominal/extend | 原 owning parent 到真正 package root；保存的原 body 成员、nested owner、property/accessor、原 type/self/inherited/generic/constraint、各成员实际 lexical owner。不能用普通 class member 查询或过滤后的 ClassMethods 视图替代原保存 body；也不把所有 borrowed target 作为成员。 |
| selected callable/F | 原 F tablePosition 与 callable identity、签名的省略状态、参数分组、desugared 参数/helper 分组、自有 TP/bounds、return type、capture/always/availability；参数和 helper 的真实 owning parent 必须能在本次 d/F 输出表示中闭合。保持 constructor/enum constructor/partial function 的原特殊保存规则。 |
| default/helper | 原 ParameterDefault 与 desugared helper 关系分别保留；helper 是真实独立声明，其自有参数、泛型、header 和实际选中正文全部有来源。定义产品不制造 helper、不重新解析或下降 phase。 |
| 选中 SOURCE content | 原 e occurrence、d/F/P context/owner、local声明、匿名函数与循环/return/map/capture 回边、annotation arguments、patterns、常量与类型 storage。匿名 F 和 P 保留自己的身份域，不为了 d 闭包伪造 d row。 |
| P | 当前 selection 明确区分 owned/borrowed P。借用已完成 P header 不取得其 initializer/F.body/e；没有实际已完成 owning 产品即拒绝，不扩大选择。 |
| t/v 引用 | 所选 self/signature/inherited/RHS/constraint/instantiation/matched-parent，以及常量值/字段storage 类型均按原 domain 和逐 use 冻结。值字段 symbol 不取得成员拥有权。 |
| Position/FILE | 所选声明 begin/end/identifier、constraint begin/end、enum ellipsis、e begin/end、嵌套 pattern 和 borrowed e 的实际位置，以及实际已保存的其它 Position，均保留原 FILE 来源。FILE 闭包不意味着所指文件中的其它声明或正文被选择。 |

产品必须保留原 owning 关系与实际输出 owning 关系。最终每个获授 Current 的 target 必须在正式 plan 中有真实保存定义和已闭合 parent；只在 product inventory 中、只 reserve 未 fill、或只有 borrowed header 都不够。原 SDK 编号不能直接作为新 d/F/t/e/v/FILE 编号。

### 3.3 来源冲突与 Source 覆盖

Source CType/真实当前 Core 定义、五个 synthetic builtin 和 selected SDK 同名项不能按 ClassId、packageName 或名称静默合并。SDK 定义要映射到已有 Source 定义时，必须记录确切原 source/binder/domain/table-entry/symbol → 本次 definition 的绑定；保留 Source 自己的 header/type/位置，不能拼入 SDK 的其它字段。没有覆盖证明即拒绝冲突。family counterpart 映射也必须与此绑定相容，不能让一个 origin 同时获得两个输出 owner。

每个原 SDK use 的键至少保留：实际 source、binder、domain、原表域/下标、宿主及原 slot/ordinal/occurrence。当前 `CjoSnapshotTableEntry` 仅保存 loadedSource/表域/rawIndex，不能单独区分同一 loadedSource 下的两个真实 binders。现有类可继续表示存储项；新定义/授权键还须携带 semantic binder/domain。

Source type-use 保留实际宿主/入口（declaration self、ref、inherited ordinal、function return、alias RHS、constraint 等）、原 CfirExportTypeUse/typeRef/Cone identity 和 session。`CfirExportTypeUse` 的 Semantic 可能共享；仅用其对象或 Cone+session 作授权键不充分。

## 检查四：Position 与 original FILE 的独立授权合同

### 4.1 已有事实与目前断点

- `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoPositionFileBinding.kt:7`：Position 与 FullId 编号域不同。Position 本包 `pkg0/file一基`，外包 `pkg一基/file零基`；外包 file0 是合法第一个 FILE，不能归为 NoFile。
- 同文件 `CjoPositionFileBinding:10`、`Loaded:27`：已保存 originalSource/originalOwner/originalBinder/originalDomain、原 reference 和实际 FILE table entry。`NoFile` 只允许 pkg0/file0。
- `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/deserialize/CfirDeserializationContext.kt:1137`：限定 selection 发布 `positionFiles`；1164 的 `completeDefinitionPositionFiles` 按真正来源装配原 FILE，并在1209–1223处理声明/constraint/ellipsis/e/pattern位置。跨包 FILE 使用实际 importedSnapshot，未按名称伪造。
- `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoFrozenSourceInputs.kt:408`：当前 `position` 仍从 raw Position 的 pkgId 取 import 名，未消费上述限定 FILE binding/授权。
- `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CfirCjoPackageMetadataProducer.kt:716`：`frozenPosition` 据 importedPackage 调 `externalPackageIndex+1`；本地 FILE 只按 `CjoSnapshotTableEntry` 分配。尚无逐位置输出授权。

### 4.2 两份记录，禁止互相替代

产品必须分别拥有：

1. **原位置来源证据**：position宿主/槽/ordinal或source position identity、原source/binder/domain、原pkg/file标量、已完成的 CjoPositionFileBinding、目标原 FILE entry、原文件名称/目录事实、line/column/ignore；原源和实际被引用的 FILE source 均不可丢失。
2. **本次位置输出决定**：该具体 position-use 未授权外部保留，或显式授权引用本次 output FILE 的 product identity；授权须核对原 binding 与选定位置域，不能由 declaration 已选、pkgName==outputPackage、文件名/path/hash相等或 `belongsToOriginalContext` 自动产生。

同一个原 FILE 可以有授权与未授权的不同 position-use。输出 FILE 池可以在证明相同来源且输出属性兼容后复用 row；授权本身仍逐 use 保存，不能因为已分配 FILE row 就提升其它位置。

在 freeze 前复制实际 FILE 目录事实、验证选择来源、完成位置决定；Context 只分配新的 output FILE ordinal。已授权位置写 `Position.pkgId=0` 和本次一基 FILE index，保持 line/column/ignore；原 source identity 与原 pkg/file仍留在冻结映射中。未授权外部位置写真实外包的 import槽及其原外包零基 FILE ordinal，不改坐标、不置零、不过滤 self-import。原 NoFile 保持确切无文件含义，不能用它掩盖缺位置来源。

`CjoDefinitionSnapshotSelection.positionFiles` 目前按原 file reference 提供来源证明，并不证明每个 position-use 的当前输出授权。需在 CJO product/冻结层建立完整位置use目录；`CjoSourceBindingSlot` 当前没有 Position 槽，不能悄悄复用 TYPE/TARGET 来抹掉位置种类。原字面量相同的 begin/end 也不能因此合并其授权。

必须迁移所有当前 position caller：Producer 的 `declarationPositions:727`、`declarationIdentifierPosition:738`、`genericMetadata:750` constraint位置、`declarationInfo` enum ellipsis（934）、`positions:1054`；CanonicalEncoder 的 e位置（61）、annotation argument e和嵌套 pattern位置。若发现其余保存 Position 字段，纳入同一目录和授权门，不能只迁移那30个历史声明。

FILE 只是来源目录，不是本次 Source compilation unit。新 output FILE row 不能让 selected SDK 声明进入 sourceFormats/sourceDeclarations/源码offset向量或创建假 CfirFile。Producer 的 `allFiles:595`、`fileInfo:596`、`CjoSourceDeclarationKeys:562` 须保持各自定义；FileInfo 的选择/重编号遵守既有 schema 和真实来源，不能给 SDK FILE 造 Source imports/hash。版本为1.0.5的原FILE与宿主1.1.0不能混成同一来源。

## 检查五：必须迁移的源码 owner 门

新增产品接口/实现及 Core 策略归 `cfir:cfir-serialization` 的 `org.cangnova.cangjie.cfir.serialization.cjo`；建议新文件名为 `CjoCurrentPackageDefinitionProduct.kt`、`CjoCoreDefinitionPreparation.kt`，这是下一实施建议，当前尚不存在。providers 保持完成语义查询，不引入 CJO/FlatBuffers 依赖。

| 门 | 当前源码坐标/owner | 必须落实的完整变化 |
| --- | --- | --- |
| G1 完成事实发现 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/CfirExportAnalysisInputPreparation.kt:232`，`Work.withCompletedInputs`；同目录 `CfirPreparedExportDependencyInputs.kt:14` | 复用已有只读view选择真实 Source type dependencies 的 Core seeds，不扫全provider库存、不按包名认领定义。view只能留在回调中，退出后才能调用需要生产内容的loader；不得 complete/freeze于view中或留存view作编码查询。 |
| G2 限定请求 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoDefinitionSnapshot.kt:19`、39；同目录 `CjoExportSourceSnapshots.kt:59`、69 | 用 canonical seed 的真实content owner binder、原session和已加载source构造request；本轮原request identity稳定复用。NotOwner 可继续找owner，已匹配Failure传播。显式的annotation/default/body/initializer请求只属于owning closure。不能为获得binder先调用全包snapshot/loadHeaders。现成范例为本工作树 `cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CjoDefinitionSnapshotTest.kt:703`。 |
| G3 产品与固定点 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CfirCjoPackageMetadataProducer.kt:140`、164、168、187、211；同目录 `CjoExportSourceSnapshots.kt:89`、194 | 将definitionResults加入每次 completedInputs；selected/borrowed headers、保存类型/常量storage、graph owner和位置FILE映射进入同一Work。稳定性同时核request/selection/publication、依赖revision、Source-use/selected binding和FILE授权；禁止每轮新request让固定点永不稳定。最终product只交付一次，进入PreparedInputs；finalGraph/raw/snapshot始终同代，冻后不刷新基准。 |
| G4 来源冻结 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoFrozenSourceInputs.kt:153`、193、222、275、397、408、425 | 原origins/External事实保留；选中定义按product取得格式，borrowed库存不授予format/Current资格。raw Current必须通过原binding映到最终本次definition；genericDecl、dependencies、nominal body/getter/setter、generic/constraint、t、savedReference、constant来源统一迁移。全部位置消费originalFILE证据及位置use授权，而非raw包名。 |
| G5 定义和内容选择 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoSourceExportPlan.kt:47`、146、253、289、315、389、395、456、516、528、558；同目录 `CjoDeclarationExportSelection.kt:114`、199 | 两遍Builder同一product和冻结分类。Source保留原Native选择；selectedSDK成员/owner/F来自选定真实header。roots、parent、body、generic、parameter/helper、reference/type reserve共同闭合，不能只移除IMPORTED早退。授权Current必有真实保存，reserve=save、parent、borrowed-expression不变量保留。slot完成不强制PRE_CONTENT；actual save policy仍决定正文。 |
| G6 属性与初始化 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoDeclarationAttributeInputs.kt:24`、42；同目录 `CjoDeclarationDependencyInputs.kt:29`、52；Producer `finishPreparation:211`、`initializationDependencyMetadata:835` | output definition identity不能改semantic isImported。wire属性仍由正式格式owner和authority批准的策略投影，不靠清除IMPORTED位让后续代码误认Source。omitsType/partial/builtin initialization位原合同保留。Collected和saved vector均消费逐dependency-use授权；plan与Context同一冻结依赖实例/同一产品，保留未planned中间节点遍历。 |
| G7 类型与引用编码 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CfirCjoPackageMetadataProducer.kt:452`、493、608、692、700、750、1031、1038、1141、1180、1230、1341、1369、1407 | typeShapes/sourceTypeIndices/GenericTypeAnchor/pending bounds与typeTargets须携带完整授权投影。当前仅type identity+TP projection不足以区分同一Cone的授权与未授权uses。最终FrozenTypeShape应保留已裁定target，使相异wire target不驻留到同槽。d注册/Current lookup/FullId/genericDecl/type/alias/TP/constraint/init/source reference共用冻结决定，未授权IMPORTED保持External。family映射相容验证，缺项硬拒，不临时补d。 |
| G8 CanonicalEncoder调用合同 | `C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoCanonicalSourceEncoder.kt:18`、55、79、105、219、226、246 | 当前 declarationTarget只有declaration+kind，typeReference只有type/ref+context，缺完整slot/occurrence。须传或消费准备期冻结的use handle，使annotation target、reference/member、array init、instantiation/matchedParent、Spawn/owned target、F parameters/return、e/pattern位置等使用同一授权目录。不能据activeDeclaration或当前d存在猜许可，也不能以saved引用的格式开关绕开授权。 |
| G9 FILE和正式caller | Producer `produce:528`、`frozenPosition:716`、`positions:1054`；`C:/Users/lin17/.codex/worktrees/cjmp-pr17-dec01/cangjie/compiler/frontend/src/org/cangnova/cangjie/frontend/pipeline/CjoWritePipelinePhase.kt:57`、89 | output FILE分配消费冻结FILE/位置决定，输出metadata的allFiles/FileInfo/sourceKeys保持各自域；imports仅由实际External FullId/Position等使用登记。正式caller与直接produce(files)都接入同一准备业务入口。没有显式Core self-build意图/来源授权的普通同包引用不提升。 |

G7中的投影可以被完整、已证明等价的输出绑定复用，不要求所有相同类型强行产生多个t；但不能使用会丢失不同权限/目标的memo。G8可复用现有graph/binding site目录实现，不要求创造第二套解析/树模型。以上是必须闭合的owner，不授权无关重构或复制SDK源码。

## 检查六：源码与后续行为的独立拒绝条件

以下是主线程实施后的验收门，本角色没有运行或授予通过：

1. 原 R41 `CfirInitializationDependencySerializationTest.stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 全断言保持；emptyImports之外仍核Box/CType、五builtin、官方原attributes/类型/泛型关系及解码后Any/CType。版本/资源/产物hash按实际输入登记，不把宿主版本当原CJO版本。
2. 同一库canonical对象可同时参与授权与未授权use；前者Current指真实已保存definition，后者仍External。Source与SDK覆盖、同ClassId不同来源、同loadedSource不同binder、旧publication/跨session/不同table domain及伪造symbol要有拒绝证据。
3. header-only scope不读取未选body/initializer；显式选中内容必须保留实际非空/控制/owner产品。已有 `CjoDefinitionSnapshotTest` 的wrong binder/copy、body outside closure、malformed body rollback、P borrowed、foreignPosition各原用例不可弱化。
4. 独立验证FullId-only与Position-only外部引用。至少有：全部FullId Current而位置仍External；该位置被显式授权后映到本次FILE；同原FILE另一个未授权位置仍External；foreign file0合法、current file0 NoFile、同名不同来源/两个binder不混合。失败时不能过滤imports、删除position、置line/file为0或把SDKFILE包装成Source。
5. 逐槽核decl begin/end/identifier、constraint、ellipsis、e/annotation/pattern位置和FILE范围/目录；授权后原source/binder/原FILE事实可追溯。新增本次FILE index采用本包一基，未授权外部FILE使用其原零基；不得混用FullId的CURRENT负值与Position.pkg0。
6. 两遍plan的真实保存集合/parent/body/F参数helper/generic闭包一致，所有Current target指到填充完成的真实槽；types、Generic队列、constants、expressions和source publication不能未完成交付。初始化plan与最终metadata读取同一份冻结输入。
7. 冻后发生source/header/FILE/publication变更必须拒绝，不能重新capture变化基准；编码期不得调用provider/loader/resolve/copy。直接producer和正式PSI/LightTree→CJO→消费都保留独立验证入口。
8. 收集实际每条External使用来源账；emptyImports通过必须可解释为该测试所有必要输出FullId与Position均有明确合法映射，不能由集合差/按包名剔除制造。官方新实测的一般self-import不是本地失败根因的替代证据。

本设计下一生产入口为 Producer 的首次 `work.complete` 后调用现有完成事实view，建立真实Core定义及位置来源请求/绑定，再在现有固定点内完成最终product。实施、编译和当前SHA Linux运行结果均待主线程单独交付，本报告不补记通过。
