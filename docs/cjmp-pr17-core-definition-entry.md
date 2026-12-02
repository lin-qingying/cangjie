> PR #17 接续归档：以下为原 R39 实施映射，来自原 CJMP 工作树的 `build/r39-core-definition-product-mapping.md`。限定 `CjoDefinitionSnapshot` 请求、loader 和 provider 已在当前集成分支实现；完整当前 Core 定义产品及逐 use 的 CURRENT 授权仍未接通。下面“新增/迁移”的时态属于原映射，不能视为当前实施或验收结果。原 R41 `metadata.imports.isEmpty()` 断言保持。

# R39 — KotlinFrameworkMapper：Core 定义产品来源与生产调用链

## 交付边界与采用的前提

本文件是下一独立余额的实施映射，唯一写入位于 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie/build/r39-core-definition-product-mapping.md`。本角色没有生产编辑、测试编辑、Gradle 调用、历史会话联系或其它 70 项扩展。R38 的 SOURCE c 冻结窗口及其源/expected 不在本轮写入范围；下面所有“新增/迁移”均交给主线程在该窗口结束后实施。

已先读 `build/r34-same-package-definition-mapper.md` 与 `build/r34-stdcore-self-reference-authority.md`。本文采用 authority §7.1/§7.2 的两个合法输入合同：真实当前 Core 定义产品，或显式选定 SDK snapshot 的真实定义投影。身份、五 builtin、Native IMPORTED 分派和包语义考证不重做。**K 没有自动把同包库声明变成当前定义的 API；本文新增的 CJO 定义产品是 authority 已批准范围所需的本地格式合同，不冒称 Kotlin 原样存在的类。**

K 固定仓库为 `D:/code/intellij/cangjie/external/kotlin`，提交 `3c7a5041f238102285764d370665f56f587f9dc4`；本文 K 正文只由 `git show K:path` 读取，搜索只用 `git grep K -- path`。N 沿用 R34 已批准的 `14276740ffec1262b81b6b5236b1d840af270b37`，本轮没有需要重新裁定的语义差异，未读 N HEAD 或镜像工作文件。

主落点是 **Preparation 在最终分析冻结前交付实际定义产品及逐来源边绑定**。不是在 encoder 看到 `std.core` 时改 pkgId，也不是先写 Object 的空槽再删除 imports。

## 检查一：R38 后实际源码与缺口

以下 C 路径相对唯一实现树；`S` 表示 `cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/`，`P` 表示 `cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/`。

| 实读位置 | 当前产品/owner | R39 必须补齐的合同 |
| --- | --- | --- |
| `S/cjo/CfirCjoPackageMetadataProducer.kt:69–95,133–190` | `produce → Preparation.prepare → PreparedInputs → Context`。先准备 completeRoots，再获取 snapshots，第二次 prepare 返回 R38 `Result`，然后 analyze/capture/plan。 | `produce` 没有当前定义产品/SDK 定义选择输入；`PreparedInputs` 没有定义资格或来源边投影。只有 Source/family/builtin roots，不能凭 dependencies inventory 补定义。 |
| 同文件 `:142–154` | `definitionInputs` 沿 class/extend member、property accessor 收集；后续 plan 另存 TP/parameter/helper。 | 该列表不是完整 d/F/type/owner 闭包的证书；SDK Object 被类型引用不等于这里已有其定义产品。 |
| 同文件 `:324–360` | `prepareStdCoreBuiltins` 取五个真实 Synthetic.Default provider 根，排除有 CJO origin 的库 builtin，验证 kind/TP/无普通 body member/无 supertype。 | 原方法保持原职责；不能让它制造 Object/Any，不能让 SDK 快照的 builtin 替换这五个根。 |
| `P/CfirExportAnalysisInputPreparation.kt:36–67,70–95,149–213` | R38 `Result` 已冻结 declarations、签名/声明类型、按 session 的 Type、owner/file 和 files/roots/member/canonical graph 消费域。 | 这是语义准备产品，**不是输出定义授权**。公开 declarations 不能当成定义集合。内部 `Type`/owner/file getter 当前不能由 serialization 跨模块直接调用；若用于定义发现，需正式只读查询 API，不能反射或绕过 internal。 |
| 同文件 `:231–245` | Published 声明由原 provider 完成 normal annotation/default header；Owned 使用其实际字段。 | 原资格不授予函数 body/initializer 请求。R39 的定义内容需求必须另行显式请求。 |
| `S/cjo/CjoSourceStorage.kt:50–65` | snapshot 是原 context 发布的同 binder/session 完成产品；provider 仅有 `sourceExportSnapshotOf(declaration, includeContent)`。 | 缺选定 snapshot、限定定义/header roots、逐内容槽需求及 selection 结果。一个 Boolean 不能表达 Core definition scope。 |
| `S/cjo/CjoExportSourceSnapshots.kt:18–34` | 按原 declaration 查询 provider，按 binder 去重，整批同一个 includeContent。 | 缺同 binder 内多个 scope/需求的合并与重新发布合同；不能先保留旧窄 snapshot，再按 binder 去重吞掉后面的更完整请求。 |
| `S/provider/CfirDeserializedSymbolProvider.kt:96–99`；`AbstractCfirDeserializedSymbolProvider.kt:304–312,579–587` | 正式 provider 选实际 loaded snapshot 和其 deserializer，核原 canonical declaration，再调用 loader.load/loadHeaders。 | 有同 context 身份能力，无“批准当前输出定义”能力；owned copy 保留 origin 后不能用新对象向这里认领旧 canonical declaration。 |
| `S/deserialize/CfirSourceGraphLoader.kt:58–77,86–98,116–126,148–184` | `content(roots)` 消费 ownership request；owned header 先 bind，borrowed 只用已有 owning 产品；`loadHeaders` 仍从全包目录取 header/annotation/default roots。 | 现成限定 roots 引擎可用，但缺对外的 selected-definition snapshot 请求。header-only 也含 annotations/default，并不等于没有内容读取。 |
| `S/deserialize/CfirDeserializationContext.kt:721–726` | `sourceExportSnapshot` 发布 completedGraph 的不可变完成 maps；graph 只取 package source/headerSource。 | completed.declarations/types 包括本 binder 已完成的 inventory，未表达“这些项是本请求定义”。必须附加明确 selection，并选择该请求实际 graph，不能以缓存全集取得输出资格。 |
| `S/cjo/CjoFrozenSourceInputs.kt:169–177,193–241,382–390` | sourcesByDeclaration 覆盖 snapshot.declarations；所有 captured CJO 原声明先记录 External，再可能复制 formats；raw CURRENT 直接指原 snapshot d。 | 缺输出定义投影和每条 use 的来源绑定。format 存在只是存储事实；原 snapshot CURRENT 和新输出 CURRENT 必须经过同一实际定义产品。 |
| `S/cjo/CjoSourceExportPlan.kt:47–63,263–298,495–543` | 两遍 Builder 固定实际 reserve/save 集合；IMPORTED/SOURCE-imported 的 reserveTarget 早退。 | 必须消费已批准定义和边；保留普通 imported 早退，禁止删 guard 扩大到所有库声明。 |
| `S/cjo/CjoDeclarationDependencyInputs.kt:29–39` | Collected 初始化依赖仍直接按 precedingFacts.isImported 判 External。 | 此处也是 caller，不能只迁移 encoder/supertype；需用同一冻结来源边合同。 |
| Producer `:992–1004,1102–1138,1260–1268,1369` | IMPORTED 明确外部；SOURCE 优先 isImported；保存类型/保存 FullId 另有路径。 | 所有路径都需取得已冻结的 use 决策，而不是多个方法各自查包名或 d 槽。 |

## 检查二：固定 K 的增量映射与 owner

R34 已列 serializer/declaration table，不重复整份表。这里补齐“构造当前定义”和“原身份→输出身份”的依据。

| K 固定路径/成员 | 实际机制 | C 复用/新增边界 |
| --- | --- | --- |
| `compiler/ir/ir.tree/src/org/jetbrains/kotlin/ir/util/DeepCopyIrTreeWithSymbols.kt:17–33` | `deepCopyWithSymbols → deepCopyImpl`，先 `acceptVoid(DeepCopySymbolRemapper)`，再 type remapper/树 transformer，最后 `patchDeclarationParents(initialParent)`。 | 真正新拥有树由 `cfir:cfir-tree` 的 copy owner 建立符号/type/parent 映射。serializer 不能分配临时 CFIR Object/Any symbol。纯输出定义投影无需复制 CFIR 树。 |
| 同目录 `DeepCopySymbolRemapper.kt:40–54,120–139,162–168` | 沿真实拥有 children 登记新 declared symbol；未登记的 declared symbol 硬拒。reference 未被映射时保留原 symbol，不扩大声明域。blob `edd6b57de5be5883fa987832353b74c0d0c5f8a6`。 | C 的 `deepCopyOwnedGraphs`/`getCopied`/`getCopiedSymbol`/`forEachCopied` 可证明复制身份；borrowed symbol 留原域不是同包替换缺陷。CType/builtin 替换必须预先有明确 binding，不能靠 copy 顺便按名查找。 |
| `compiler/ir/serialization.common/src/org/jetbrains/kotlin/backend/common/serialization/DeclarationTable.kt:93–95` | `addDeserializedDeclarationAndSignature` 给真实反序列化 declaration 登记 signature，重复登记失败。唯一外部调用在 `backend/common/overrides/FakeOverrides.kt:319`。 | 这是 identity/signature 登记，不是导入库定义的通用工厂，更不是 same-package rebuild。C 输出 identity 单独绑定原符号/来源；不能拿该 API 名义批准所有库声明成为当前定义。 |
| 同目录 `IrFileSerializer.kt:1530–1549,1567–1575` | 遍历实际 file.declarations，受真实输出政策过滤；serializer 持独立 types/signatures/bodies/declarations 池。K 此版本跳过 IrTypeAlias，不能移植为仓颉别名政策。 | 当前定义输入由 preparation 完成，Context 只分配当前 d/t/e/v 编号；旧 SDK raw index 不穿透输出池。CJO 包池、别名保存、F/P 槽是 authority 允许的格式差异。 |
| 同文件 `:312–338,1180–1208`；`IrModuleSerializer.kt:57–72` | 原 bound symbol.owner/signature；实际 function.body 与保存政策分开；imported signature index 是 referenced 减实际 exported。 | 定义集合、来源引用、body availability 和输出内容选择四者分开。库头存在不证明已存 body 可被读取；CURRENT 必须落到真实已写定义。 |

K 映射是 `ir.tree 构造/拷贝 → 实际 module/file 定义产品 → serialization.common table/file serializer`。C 对应 `cfir-tree 拷贝（确需新树时）/resolve 正式完成 → entrypoint/frontend 或 CJO preparation 定义产品 → cfir-serialization frozen plan/Context`。把 SDK reader、树复制、语义解析塞入 Context 不符合这一 owner 链。

## 检查三：两个输入模式与唯一输出定义身份

新增合同归 `cfir:cfir-serialization`、`org.cangnova.cangjie.cfir.serialization.cjo`，建议文件 `CjoCurrentPackageDefinitionProduct.kt`，Core 策略放 `CjoCoreDefinitionPreparation.kt`。它们是 CJO 保存输入抽象，不放到语义 `Result` 里、不在 providers 模块引入 CJO/FlatBuffers 依赖。

### 3.1 明确入口；没有隐式同包投影

新增 `CjoCurrentPackageDefinitionRequest`，用封闭的两种输入表示：

- `CurrentCore`：本次真实 Core files/声明树及其已完成语义、canonical graph、原 owning 输入。Object/Any 已由正常 frontend 构造解析；Source Box、CType 和原五 builtin 进入同一个选择产品。
- `SelectedSdkCore`：本次调用显式选定的 `CjoSourceExportSnapshot` 来源能力、原 binder/session、原 canonical seed 声明、真实 source roots、五 builtin 和必要的覆盖 bindings。选定必须保存实际 source 对象，path/hash/version 用于核对，不能以 path/hash 相等代替对象身份。

`CjoCoreDefinitionPreparation.prepare(request, options)` 返回非空的完成 `CjoCurrentPackageDefinitionProduct`。没有足够定义来源、两个实际 SDK 候选不一致、缺覆盖证明、内容需求无法完成时硬拒。不得失败后改用空 Object/Any 或另一版本 SDK。

`produce` 增加 `definitionRequest` 输入，并将完成产品放入 `PreparedInputs`。保持原直接 `produce(files)` 的业务入口：其 preparation 在 **Core self-build 业务模式** 中调用正式 `CjoCoreDefinitionPreparation.requestFor(files, roots, builtins, completedSeedInputs)`，生成一个可审的显式 request；普通包不启用该策略。这个入口不能只装一个默认空 product 后指望 caller 自行修测试。

`requestFor` 的限定算法：先根据本次编译实际 Core 输出意图启动；再读取 Source roots 已绑定的真实 nominal/parent/type 依赖，取得原 provider 的真实 Core definition 能力，将需要的原 seed 和唯一 binder 写入 `SelectedSdkCore`。包名只检查已选来源是否符合 Core self-build 资格。不能遍历所有同名 package 的库 roots 当作候选，不能把普通 IMPORTED 表自动加进 request。如果真实 Object/Any 本来就在当前定义产品，采用 `CurrentCore`，不额外引入 SDK 同名定义。

对于原测试，Source Box 的真实父 target 是选择 seed 的证据，source CType 是现有定义，builtin-first provider 给五个原根；**这些事实触发构造实际产品，不能直接触发 wire CURRENT**。`SelectedSdkCore` 必须在 freeze 前完成后续所有验证。当前源码没有这个业务入口，本报告不声称原 `produce(files)` 已具备它。

### 3.2 产品接口与各方法的完整合同（均为待新增 API）

| 接口/方法 | 输入/返回 | 必须拥有的事实及调用条件 |
| --- | --- | --- |
| `CjoCurrentPackageDefinitionProduct.identity` | 不透明本次产品身份 | 每次 construction/selection 一次，禁止按包名结构化 equals。 |
| `definitions` / `roots` | 只读有序实际定义/根列表 | 每个定义有真实 canonical declaration/symbol、definition identity、来源、header/type/owner。roots 不能包含 borrowed inventory 全集。 |
| `definitionOf(declaration)` | 已选定义记录或明确未选 | 按对象/symbol 身份查询；TP 原 symbol、substitution override canonical 化必须与原 origin 核对。未选不生成记录。 |
| `definitionForOriginal(snapshot, binder, domain, tableEntry, originalSymbol)` | 精确原槽到实际输出定义记录 | 同时核原 snapshot/binder/session、表域/raw index、原 declaration 和原 symbol。F/P 不能冒充 d；没有正式映射即拒绝。 |
| `ownerOf(definition)` / `membersOf(definition)` | 实际输出 owner/有序拥有成员 | 同时保留原 owner 证据与输出 owner；成员来自原保存 header/当前树，不用被过滤的普通 ClassMethods 代替原 members 全集。 |
| `headerOf(definition)` | 当前 source header 产品或选定 SDK 原 header 产品 | function F、param/helper、TP/constraint、属性/accessor、alias、nominal inherited/body、注解及标量均有实际来源。Source 覆盖节点不能拼接 SDK 的 header/default/位置。 |
| `typeInputs` / `canonicalSources` | 分 session 的已选 type use 与实际 scoped graph | 类型 identity 保留原 domain；相同 Cone 文本不是同输入。记录每个原 t/保存 typeRef 对应哪个输出 use，输出编号由 Context 分配。 |
| `contentOf(definition, slot)` | 明确的存储 availability 及完成产品 | body/default/initializer/annotation 分槽、分别授权；不得以 `null` 统一表示所有状态。见检查六。 |
| `bindUse(use)` | `Current(真实输出定义)`、`External(原外包身份)`、Package、Invalid 或明确 suppressed | 消费已捕获的逐来源边身份，不能现场 provider lookup。只有已选定义及本 use 的绑定资格同时成立才能 Current。 |
| `validateInputsUnchanged()` | Unit，硬核对 | 核 request 的原 snapshot/binder、当前 files/member/owner、原 symbols/header/types、复制 mapping、覆盖 proof 与内容产品不漂移。不能变化后重抓基准。 |

一个 `CjoCurrentPackageDefinition` 记录至少包含 `productIdentity`、真实 `declaration`/`symbol`、原输入身份、header/type 输入、原 owner/输出 owner 和入选原因。纯 SDK 输出投影可以让 `declaration` 就是原 canonical 库对象：新增的是**本次输出定义身份和绑定产品**，原 origin/moduleData/flags/phase 仍是原库事实。Context 的 `declarationIndex` 给这个实际定义分配新 d；不必为此复制或改原 AST。

落实时接口形状如下。代码块是新增 API 合同，引用的 `CjoDefinition*` 记录由同一产品 owner 构造，不是已存在的源码声明；构造器保持 internal，不能由 caller 只填一个 symbol 伪造完成资格。

```kotlin
/** 本次真实定义与来源边的完成保存产品；不推进解析或装载。 */
internal interface CjoCurrentPackageDefinitionProduct {
    val identity: Any
    val definitions: List<CjoCurrentPackageDefinition>
    val roots: List<CjoCurrentPackageDefinition>
    val typeInputs: Map<CfirSession, List<CjoDefinitionTypeInput>>
    val canonicalSources: List<CfirSourceGraph>

    fun definitionOf(declaration: CfirDeclaration): CjoCurrentPackageDefinition?
    fun definitionForOriginal(origin: CjoDefinitionOrigin.Loaded): CjoCurrentPackageDefinition
    fun ownerOf(definition: CjoCurrentPackageDefinition): CjoCurrentPackageDefinition?
    fun membersOf(definition: CjoCurrentPackageDefinition): List<CjoCurrentPackageDefinition>
    fun headerOf(definition: CjoCurrentPackageDefinition): CjoDefinitionHeaderInput
    fun contentOf(definition: CjoCurrentPackageDefinition, slot: CjoDefinitionContentSlot): CjoDefinitionContentAvailability
    fun bindUse(use: CjoDefinitionUse): CjoFrozenDeclarationTarget
    fun validateInputsUnchanged(): Unit
}

/** 原位置属于原 binder；当前输出身份另由 product 持有。 */
internal sealed interface CjoDefinitionOrigin {
    class Source internal constructor(
        val file: CfirFile,
        val declaration: CfirDeclaration,
        val symbol: CfirBasedSymbol<*>,
        val owner: CfirDeclaration?,
    ) : CjoDefinitionOrigin

    class Loaded internal constructor(
        val snapshot: CjoSourceExportSnapshot,
        val entry: CjoSnapshotTableEntry,
        val originalDeclaration: CfirDeclaration,
        val originalSymbol: CfirBasedSymbol<*>,
        val originalOwner: CfirDeclaration?,
    ) : CjoDefinitionOrigin
}
```

`Loaded` 构造时必须核 `entry.snapshot === snapshot.source`、DECLARATION 域、`snapshot.declarations[rawIndex] === originalDeclaration`、`originalDeclaration.symbol === originalSymbol`，并保存 snapshot.binderIdentity/domain；symbol 和 snapshot 相互独立，不能只保留其一。Synthetic builtin 的来源另用原 provider/session/symbol 的明确记录，不能冒充 Source 文件槽或 Loaded d。若采用新树复制，definition 另带原→新 copy proof；原 Loaded 身份仍指旧原 declaration，不能把它的字段换成 copied object。

`CjoDefinitionTypeInput` 必须包含实际 owner/context、原 session、Cone/typeRef 或保存 t 槽、该 use 的绑定 identity；`CjoDefinitionHeaderInput` 分 Source 与 Loaded，Loaded 含原 d/header/F 的完整保存事实及 scoped selection，Source 含实际 sourceFormats/完成 header 输入。`CjoDefinitionContentSlot` 包含 FUNCTION_BODY、VARIABLE_INITIALIZER、PARAMETER_DEFAULT、DECLARATION_ANNOTATIONS；它比现 encoder 的三个内容槽多一个 annotation 资格，不能省掉注解。suppressed 在 bindUse 返回原 Invalid 前单独保留其原因记录；没有定义/来源资格的未知 use 直接失败，不返回 null。

### 3.3 scoped snapshot 能力；必须迁移正式 loader

扩展 `CjoSourceExportSnapshotProvider`：

`definitionExportSnapshotOf(request: CjoDefinitionSnapshotRequest): CjoDefinitionSnapshotResult`

request 包含原选定 loaded source、binder/session、实际 canonical d seeds、明确 header/annotation/default roots 和逐 F/body/initializer 内容需求。result 必须区分“provider 不拥有该输入”与“拥有但请求无法完成”；不能以 null 让已匹配来源的失败被其它 provider 掩盖。成功返回原 `CjoSourceExportSnapshot` 加 `CjoDefinitionSnapshotSelection`（实际选中 d/F/P/t/e/v/FILE 范围、owner 和借用边），没有第二套 raw reader。

正式调用链：

`CjoCoreDefinitionPreparation → CjoExportSourceSnapshots.definitionExportSnapshots(requests) → CfirDeserializedSymbolProvider.definitionExportSnapshotOf → AbstractCfirDeserializedSymbolProvider.importedDefinitionExportSnapshot → 原 DeserializedPackage/context → CfirSourceGraphLoader.definitionSnapshot(selection) → CjoSourceOwnershipPlan.discover/request → OwnedDeclarations.prepare → CfirCanonicalSourceDecoder.decode → context.materialize 完成提交 → CfirDeserializationContext.definitionExportSnapshot → result`。

其中 `definitionSnapshot`/`definitionExportSnapshot` 是待加的方法，复用现有 `content(roots)`、formal Decl/Type binder、完成事务和 snapshot publication。头请求沿原 class/member/TP/参数/alias 等 d/header 拥有槽收敛；正文只沿显式选中保存槽 discover。borrowed e 必须已有其真正 owning 产品，缺失则要求业务端明确请求该 owner；不能在 borrowed binder 中扩张拥有域。

同一 binder 多个请求在 materialize 前合并真实选择；发布一次最终 scoped result，或明确返回同 binder 多个不可变 scoped result 并验证共同输入。不能采用现 `sourceExportSnapshots` 的“第一个 snapshot 赢”方式。context 完成 maps 可以比 selection 大，消费者只能使用 selection 证明的 definition/contents；缓存中顺带存在的 Object、CType 或其它函数不取得授权。

普通已有 `sourceExportSnapshotOf(declaration, includeContent)` 的包导出业务保留其明确包请求语义；它的内部实现可转为同一 scoped engine 的 Package 请求。Core 不再用整批 `includeContent=true → loader.load()` 取全 SDK 正文。仅取得字节的 CjoManager 不负责定义资格或语义 binder。

## 检查四：完整闭包、唯一 builtin/CType 与来源边

### 4.1 从真实 seed 到定义产品的固定点

1. 在 Preparation 中收集原 Source/family roots、原五 builtin，以及 actual completed type/reference seeds；不改 file.declarations 或依赖 provider 注册的原对象。
2. 对明确 selected SDK seed 请求正式 owning header：真实 Object → 原 Any supertype，以及 Object 原 constructor/member/TP/param/annotation/type/constraint/alias/default/helper 所需槽。不能把 `Object <: Any` 的两个文本名字作为发现或构造算法。
3. 为每个定义登记原 d 与真实 owner；为嵌套 F 登记原 function identity/context，P 登记实际 pattern/ordinal owning 事实。F/P 即使不在 allDecls 也须有该保存槽的正式绑定。d、t、e、v、FILE 各用原表域；增加 F/P 的带 binder owning-slot 身份，不将它们塞进 `CjoSnapshotTableEntry.DECLARATION`。
4. 从已入选 header/内容的实际边继续请求必要定义；不是从 `Result.declarations` 或 `snapshot.declarations.values` 全集继续扩张。闭包分“必须拥有并输出”和“只需绑定外部 target”；合法外包依赖保持 External。对 complete Core 产品无法闭合的真正外包输入报告真实缺口，不能为了 empty imports 改包。
5. 按 identity 单调收敛，检验拥有树无冲突/循环、所有引用有来源证明、所有 Current 必需槽有真实定义、已选内容所需 owning 产品完成。引用图可以递归；禁止用次数上限或移除递归边实现终止。
6. 定义选择/来源边/内容需求全部稳定后，才发布最终产品和 R38 最终 `Result`；进入 analyze/freeze 后不再 provider lookup、load 或扩大 definitions。

### 4.2 五 builtin 和 CType 的唯一来源

`prepareStdCoreBuiltins` 保持五个原 provider declarations、原 TP/CPointer bound、原 flags/顺序。原测试准确期望仍是 `RawArray, VArray, CPointer, CString, CFunc`，BuiltInDecl 都 topLevel，Box/CType 与 `metadata.imports.isEmpty()` 均不修改。plan `:125–129` 的重复定义检查保留。

SDK snapshot 中五 builtin 即使已经加载，也不成为本次 roots。若真实 selected Core header/type use 指向 SDK builtin，该 use 需要 product construction 的正式 builtin binding：原 snapshot/d/kind/TP owning 证据 → 本次唯一 provider builtin/对应 TP。该 binding 不搬 SDK body、generic 标量到 synthetic root，不消除原 provider 的 constraints；任何不一致硬拒。

CType 的本次唯一 current definition 是既有 Source CType。CPointer 的 CType 上界是 provider 真正声明的类型引用（`P/CfirBuiltinSymbolProvider.kt:190–192`），其 Source 域和库域查询不能合并。必须逐条核实最终准备得到的 target：

- 已绑定 Source CType 的 use 直接登记该 current definition，不增加 SDK CType。
- SDK owning closure 根本未需要 CType 时，不让全包 snapshot inventory 泄漏制造第二个 CType。
- 若真实 required edge 指向 SDK CType，需 `CjoCoreDefinitionBinding` 的明确 input/output 声明及完整 definition-owner proof。可由实际 Core construction 的替换选择发布；ClassId 相等或“空 interface 看起来一样”不是 proof。TP/参数/member/header 覆盖也要明确，不能只映射顶层 symbol。
- 没有上述 proof 就拒绝该混合定义产品。不能在 Context 按 ClassId 任选 Source CType、丢掉 SDK CType 定义后留下其 t/owner/default、或修改原对象的 IMPORTED/origin。

本轮仅确认 Source CType/五 builtin 原身份与边界，不认证一个尚未实现的 SDK→Source CType 覆盖 proof。主线程需要把该 proof 纳入产品实际验收；仅保留一个名字不能关闭此余额。

### 4.3 必须按 use 绑定；目标有本地 d 不能覆盖普通 IMPORTED

新增不可变 `CjoDefinitionUse`/`CjoCoreDefinitionBinding`，归 cjo 产品层。use key 包含实际语义域、原 owner/context、原 target symbol/canonical identity，以及以下真实入口之一：

| 来源 use | 精确 key | Current 授权条件 |
| --- | --- | --- |
| Source semantic supertype/nominal/alias/TP bound | 原 source owner + `CfirExportTypeElement`/实际 typeRef identity + session + 原 target | 正式 Core 产品明确将此依赖边绑定到其已选定义；Box→真实 Object 走此路径，原 Any 依赖同理。 |
| 原 snapshot t/Decl header FullId | 原 snapshot/binder/domain + table entry + 字段/ordinal + 原 FullId 绑定结果 | 原 CURRENT d 经 `definitionForOriginal` 到本次真实定义；外部 FullId 保留 External，除非该**具体边**有 construction binding。 |
| canonical graph reference/annotation/array initializer/resource target | 原 graph/expression/annotation identity + owner + slot/ordinal + `targetKind` | 只消费本次产品给该入口发布的 binding；不能因 declaration 在 definitions 中改全图。 |
| `CjoSavedSourceReference` | 原 saved-reference identity + binder + 实际保存槽 | 保留原 Missing/Invalid/Package 及非 Current 标量；原 Current 对应 selected definition 后才重编号。 |
| 初始化/声明 dependencies、genericDecl、constant field target | 原 owner + 宿主槽/ordinal + 原 target/其 domain | 与上面同一产品，同一声明在不同来源边可以有不同正确分类。 |

`bindUse` 的规则：显式 suppressed/Invalid/Package 保持原规则；有当前产品 binding 且目标实际定义已选则 Current；普通 IMPORTED 即使有同名或甚至同 symbol 的本地重导出槽仍保持 External；其它 SOURCE/CURRENT 按实际当前定义资格严格验证。unknown 不自动转 External，也不按 d 表命中临时转 Current。

因此若一个原 Object 同时被 Core construction 的 Box 父边引用和某普通 IMPORTED 表引用，前者 Current、后者 External 完全可同时成立。原对象 flags 无需改变。`definitionOf(target)` 是必要条件之一，不是把所有 use 本地化的充分条件。

`CjoCanonicalSourceEncodingContext.declarationTarget(declaration, kind)` 当前只传 target/kind，**无法区分同一 target 的不同 owner/slot 来源边**。必须新增带 use 的契约（或传已冻结 `CjoFrozenDeclarationTarget`），迁移所有 encoder 调用。type 也不能只用 `(Cone, session)` 的单一 map 覆盖所有 owner：若同 Cone 在两个 use 中分类不同，冻结 key 必须是 type-use/context，输出 type memo 也要包含该绑定/投影身份。否则会把先编码的一方错误复用到另一方。

## 检查五：主线程生产落点与全 caller 迁移

### 5.1 Preparation/R38 Result

保持 `CfirExportAnalysisInputPreparation.Result` 不可变签名和消费域核对。若定义发现需要其内部 Type/owner/file，新增 providers 层只读接口 `CfirPreparedExportDependencyInputs`，由 Result 实现，公开 `declarationTypeOf`、`typeDependenciesOf(type, session)`、`owningParentOf`、`sourceFileOf`，返回 providers 自己的真实身份产品；不暴露 mutable maps，不在其内部添加 wire Current 或 CJO snapshot。

当前第一次 `prepare` 的返回值被丢弃。R39 可以把它作为定义发现用的准备快照，但不能在后续正式 loader 新增/完成字段后把它当成最终基准，不能刷新它的 maps/signatures 或绕过其 validateDomain。若需要多轮 completion，使用 Preparation 自己的未发布工作态完成固定点；最终 `Result` 仍只在最后生产动作之后发布。读取初期 inventory 仅发现实际边，不能给其全量 declarations 授输出权。

生产顺序替换为：

`collect roots/family/builtins → complete seed semantic headers → requestFor/明确 CurrentCore 或 SelectedSdkCore → 正式 scoped definition/header/content completion → freeze 定义 product + uses → 最终 CfirExportAnalysisInputPreparation.prepare(精确 roots/members/graphs/selected types/declarations) → capture initialization inputs → CfirExportAnalysis.analyze(preparedInput=同一最终 Result) → CjoFrozenSourceInputs.capture(product, analysis, scoped snapshots, ...) → attributes/dependencies → CjoSourceExportPlan.prepare(product, ...) → 输入不变验证 → PreparedInputs(product, ...) → Context`。

额外 selected 声明加入最终语义 inventory 时仍是原语义对象；对未输出的中间初始化 target 保留 R38 完成/capture 资格。它们不能因在 Result 中就进入 definitions。`analysis.validateSourceUnchanged`、`sourceFormats.validateUnchanged`、`initializationInputs.validateUnchanged` 及新增 product 校验全部保留。

### 5.2 freeze 与 plan

`CjoFrozenSourceInputs.capture` 增加完成 product。保留 `canonicalDeclarations`、`declarationOrigins`、`externalDeclarations` 的原来源事实；另发布 use→冻结 target 与 definition identity 映射。`formats` 只为 selected definition 复制其被授权 source/header，不能让 sourcesByDeclaration 全 inventory 变成定义格式资格。

以下全迁移，不只 Object 父边：

1. `Capture.target(snapshot, FullId)`（当前 `:382`）、`typeTargets` 构造（`:222`）：改成原 header/type use→产品绑定；原 CURRENT 必须证明选中定义/闭包。类型 raw 事实仍来自原 snapshot。
2. `savedReferences`（`:272–287`）：同 binder/真实 slot 绑定，不覆盖原 Missing/Invalid/Package/declarationKey/index 保存事实。
3. `declaration(...)` 的 genericDecl/dependencies/nominal body/getter/setter/generic parameters/bounds、positions/constants：逐 owning 或引用槽调用同产品；Source 覆盖只消费 Source 自己的 header。
4. `CjoDeclarationDependencyInputs`：Collected/原 saved vector 都用冻结 dependency-use，不再自己用 isImported 拼决策；`fileOf` 保留实际 Source/loaded FILE 身份，Unknown 不造文件。两遍 plan 和最终 dependency metadata 消费同一个输入实例/同一产品。
5. `CjoSourceExportPlan.prepare/Builder` 两遍均传相同 product。`finalRoots/bodyMembers/parentOf` 消费选定拥有闭包；`reserveTarget` 消费冻结 use 分类，普通 Imported 不 reserve；已授权 Current 即使原 isImported 仍按实际 output definition reserve/save，且 header 完整检查不可豁免。
6. `reserveTypeDeclarations` 同步取得 owner/type-use 的投影分类；`saveFunction/saveGeneric` 使用实际 header/TP/helper，所有实际拥有 parent 先进入产品。保持 PRE_CONTENT/FINAL 顺序、partialFunction 规则和 reserve=save 验证，不为新增 SDK 定义统一强制 PRE_CONTENT。

### 5.3 Context/encoder 所有引用入口

| 现有 caller | 迁移内容 |
| --- | --- |
| `registerDeclarationIdentities`（Producer `:563` 附近） | 本次唯一输出 d owner；为产品真实定义分配 1-based index，登记 selected 原 origin→实际输出 index。definition identity 冲突硬拒，不搬 SDK index。 |
| `currentTarget/frozenTarget`（`:652–665`） | Current 使用 product 实际定义与新 d；保留 family 原 formal counterpart 映射并核与 Core binding 无冲突。禁止 lookup miss 后加临时 d。 |
| `declarationReference/ownedDeclarationTarget`（`:991,998`） | owning 槽必须是已选实际定义；参数/F header/TP/body member 的直接 d 引用也统一验证。 |
| `declarationTarget`（`:992`）与 `sourceExpressionTarget`（`:1102`） | 接收 use/冻结 target，不自行按原 isImported 或本地 index 再判归属；普通 IMPORTED 结果仍 External。 |
| `savedReferenceTarget`（`:999`） | Current 重映射新 d；非 Current 保留原 index/key 规则，不能全部替成新 index。 |
| `compositeInfo`（`:1369`）、保存 nominal/type/alias/TP 分支（`:1260–1268,1330`） | semantic、raw saved、generic 与子类型共用 use binding。type memo 包含实际 projection，不能跨 owner/来源决策复用错误 target。 |
| genericDecl/dependencies/annotation metadata（`:766,798`） | 消费冻结 use，与 plan 选择完全一致。 |
| `CjoCanonicalSourceEncoder.kt:121,222,228` 及其 payload 方法 | annotation target、array saved/semantic initializer、reference、return/resource/spawn 等由实际 record/slot 创建 use。函数签名从 header 原参数/return 来，不借 body 补缺 header。 |
| `externalCjoDeclarationReference/externalPackageIndex` | 前者只为已经判定 External 的 use 读取原来源；后者按真实 External 输出 imports。禁止过滤输出包名来“修”self-import。 |

`consumeSavePlan`（`:587–609`）仍只消费 Reserve/Type/Save 事件；缺定义/header/content 要在准备/plan 中发现。Context 不读 `source.pkg`、不调用 provider、copy 或 resolver。最终检查每个 Current definition 的 d 确实 fill，不能只有索引无保存数据。

### 5.4 正式入口/能力 caller 清单

- **生产入口唯一命中**：`compiler/frontend/src/org/cangnova/cangjie/frontend/pipeline/CfirFrontendPipelinePhase.kt:247–294` 的 `writeLiveCjoOutputs`。新增明确本包 definition request/产品传递；files 按包组装、family/common 和 loadedPackages 原身份仍保留。CLI 已显式传 options，不能漏掉 Core request 而让 CLI 与直接 produce 走不同含义。
- **正式 session/capability owner**：`cfir/entrypoint/.../CfirDefaultSessionFactory.kt:135–167` 的 library provider construction；CJO definition 能力由实际 deserialized provider 暴露，source self-build 使用其既有 dependencies。若选用 request 由 session 发布，必须在 factory 正式装配，不增加测试专用注册点；`createSourceSession`/shared additional providers/composite 枚举也要传播该能力，跨 binder 冲突硬拒。
- **snapshot 能力链**：`CjoSourceExportSnapshotProvider`、`CjoExportSourceSnapshots`、`CfirDeserializedSymbolProvider`、`AbstractCfirDeserializedSymbolProvider` 的外层/内层方法、`CfirSourceGraphLoader`、`CfirDeserializationContext` 全迁移。原 packageSourceGraphOf/sourceBodyOf/sourceInitializerOf 继续各自显式业务范围；不能用它们替代 defined scope。
- **R38 API 消费**：`CfirExportAnalysis.analyze` 的默认 preparation 和 `CfirExportAnalysisInputSnapshot.capture` 的默认 preparation（`P/CfirExportAnalysis.kt:131`、`P/CfirExportAnalysisInputSnapshot.kt:356`）继续验证同一最终域。若新增只读 prepared 接口，不改变这些入口的最终 Result 合同。
- **原测试/非生产 caller**：检索 `CfirCjoPackageMetadataProducer.produce` 的 serialization、analysis-tests 调用，以及 `CjoExportSourceSnapshots.sourceExportSnapshots`/provider snapshot 的 encoder/review/lifecycle 调用。本轮不编辑这些文件。实现需保持原直接 produce 与包 snapshot 的业务入口；不能要求改原 fixture 来传一个手工 Object/Any，不能改 Box/CType/五 builtin/emptyImports 原断言。后续若做 API 机械迁移，也必须保留原源与 expected，不能以新参数掩盖缺生产入口。

此清单只覆盖 Core 产品相关 API 的实际 caller，不宣称审查其它余额。新增 API 应由编译期类型保证所有调用传递来源 use，避免旧 overload 暗中保留名字判定。

## 检查六：owned copy、存储 availability 与正文权限

### 6.1 已有 owned copy 可以做什么，不能做什么

实读 `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/copy/CfirOwnedGraphCopy.kt`：

- `:51–79` 每个 Published source 只捕获一次 passive completed snapshot。`CfirContentSource.kt:28–34` 的 nullable body/default/initializer 仅表示未选择并完成，不能证明原 wire body=0。
- `:96–161` 真实 owning children 收集、fresh symbol 两阶段分配回填；显式 rebindings 不扩大 owning 域。给已拥有 declaration 重绑定的 destination 必须 fresh/unbound；**不能把已 bound 的 Source CType/provider builtin 当作 SDK owned CType 的 fresh destination**。
- `:192–205` 原未选 annotations 被明确标记 Unselected；复制不会替调用方请求原 provider 补内容。
- `:217–254` 新对象 contentSource=Owned，CFG 不复制，已解析 owner 进入 PENDING/NO_BODY_ANALYSIS 的真实状态。
- `:447–469` result 的 `getCopied/getCopiedSymbol/forEachCopied/requireAnalysisReady` 是现成复制与分析证明入口。

因此本余额优先采用 **真实 canonical 对象的输出定义投影**，不为改变 wire 归属做整包 owned copy。它保持原对象 flags/moduleData/phase，不要求将原 Library symbol 改 Source。

确实要建立新的当前树时：在原 loader 显式完成所需内容和完整 header 后，交 `deepCopyOwnedGraphs` 同一个拥有域；利用 `forEachCopied` 为新 d/F/P/header/type/graph 所有派生槽发布原→新映射。现有 copy result 不自动产生 `CjoSourceExportSnapshot`/Core definition selection；这两项 API 缺口必须由 product owner 显式补齐。不能给 copied declaration 保留 origin 后调用旧 `sourceExportSnapshotOf(copy, ...)`，它会正确拒绝非原 canonical 对象。

已解析新树走 `cfir/resolve/.../body/CfirResolvedGraphAnalysisRebuilder.kt` 的 `rebuild(copy, ownerContext)` 并 `requireAnalysisReady`；原 `:71–77` 要求新对象 session 与真实 ownerContext 一致。当前 deep copy 并没有通用 moduleData/session 迁移证明；不能改 moduleData 越域来伪造当前源码树。真正跨 session construction 需要完整正式 factory/owner 输入，不能当作现成能力。输出投影无需这条路径。

### 6.2 availability 与保存决定用两份产品

现 `cfir/semantics.api/.../source/CfirSourceGraph.kt:91–127` 的 `CfirSourceImportedFunctionHeader.bodyAvailable` 是实际原 header 的 body 槽存在事实；`CjoFrozenFunctionInfo.hasFunctionBody` 表示 F 结构存在。两个布尔不是同一个事实。

新增 `CjoDefinitionContentAvailability` 按实际宿主槽表示：

| 状态 | 证据 | 保存端允许行为 |
| --- | --- | --- |
| 原 FuncInfo 没有 F | 原 raw union/header | 不生成 F；不能与 F 中 body=0 合并。 |
| `StoredAbsent` | 实际 F/default/initializer 的原 reference=0，或正常当前树及其完成资格证明无内容 | header 原参数/return/always/capture/signature 仍正常保存；原不存在 body 可输出 0。 |
| `StoredUnmaterialized(slot)` | 原 nonzero owning 槽，header.bodyAvailable=true，但该内容未完成 | 如果本次政策实际需要该槽，正式请求原 owner 完成；不能把 null 编成“原 body=0”。 |
| `Completed(slot, graph/root)` | 同 binder/domain 完成的 scoped SOURCE 图及实际 owning identity | 按保存阶段/Native policy 选择真实 root，重映射新 e；不直接搬原索引。 |
| `Unknown` | 只有普通 getter/null，缺原保存或当前完成资格 | 产品准备硬拒需要保存的槽；不能宣称 Absent。 |

另有明确 `CjoDefinitionContentSaveDecision`：按现 `CjoDeclarationExportSelection` 的 Native PRE_CONTENT/FINAL、canInline/isConst/common/partial/宏与 exportContent 合同选择“保存真实 root”或“本次政策省略（带原因）”。**政策省略产生输出 body=0 不等于 StoredAbsent**。这两个事实在验收中分别记录。

当前 `CjoCanonicalSourceEncoder.functionBody` 使用 `body.body?.let(::expression) ?: 0u`。R39 要求进入该方法之前有确定的上述 save decision；缺所需 body product 时在 preparation/plan 硬拒，不能仍凭该 null 分支造 0。不改变原 Native partial empty F 合同，也不改成 TYPED_SCHEMA 偷换本测试的 SOURCE 保存要求。

Core header 定义 selection、normal borrowed annotation/default readiness、函数/initializer 的内容 selection、wire 输出 selection 是四个分域。请求 SDK Object 的 header 不自动请求全 SDK body；请求其实际需要的 const/init body 不授权无关函数。SDK 原 Object constructor/Any header 缺失时不可从文档“空类”造函数或省去其原 metadata。

## 检查七：验收与移交闸口（未执行）

主线程只有在 SOURCE c 终态/冻结解除后才编辑上述生产落点。以下是实现后的独立验收清单，本报告没有运行这些检查，也没有把 R38 或原 SOURCE 的状态升级为通过。

1. **原用例完整保留**：`stdCoreProducerInjectsProviderBuiltinsAsPackageRoots` 的原 Box/CType/source、原 builtin-first dependencies、五个 builtin 顺序/topLevel/泛型/flags 和 `metadata.imports.isEmpty()` 一字不弱化；metadata 中 CType 仅一个、每 kind builtin 仅一个，原数量/links 全部满足。
2. **实际 Object/Any 证明**：检查从 Source Box 原父 target 到 selected SDK/context/header，再到本次 definition identity/new d 的链。Object→Any、原 constructor/member/TP/parameter/helper/annotation/default/type/FILE 来源逐项完整；CURRENT 引用全部有实际 fill 的定义与正确 owner。禁止空 nominal shell/no-member Object/Any 通过。
3. **普通 IMPORTED 的反例**：相同包名不同 module/snapshot/binder、同 target 同时有 selected definition 与普通 Imported use，后者仍写 External 原 key/pkgId；前者只有明确 binding 才 Current。不能用删除 std.core imports 保证测试绿；无投影证明输入应拒绝或保持其真实外部引用，而不是自动本地化。
4. **真实存储与正文**：原 F 缺失、F 存在 body=0、body 非零未 materialized、completed body 和 policy omitted 分别核对；需要保存的真实 const/init/inline 内容必须完成。无关 SDK body/initializer 不被请求。header-only 和 Original Source encoding 仍保持正式政策。
5. **全路径一致**：semantic type/保存 t、alias/TP bounds/genericDecl、初始化依赖、annotation/resource/reference/array saved initializer、owning d/F/P/常量字段均核对 use binding；type memo 不混淆相同 Cone 的不同输出绑定。plan 与编码器得出同一 Current/External 决定。
6. **身份及权限拒绝**：旧 Result 配新 header/typeRef/roots/member/graph、另一代同路径 snapshot、wrong binder、origin/raw d 错配、copied object 冒领原 provider、borrowed e 无 owning product、重复 CType/builtin、无真实 header/body 证明全部拒绝；不重抓已冻结基准、不改 flags/phase。
7. **两种产品路径**：真实 CurrentCore 输入与明确 SelectedSdkCore 输入分别有 end-to-end definition/header/type/owner 证明；CLI `writeLiveCjoOutputs` 与直接 produce 通过同一生产 preparation。所有新增 public API 及正式 caller 编译完整，原包 snapshot 业务不退化为无资格默认值。
8. **冻结与不漂移**：最终 Result、definition product、sourceFormats、initialization inputs 的 unchanged 检查保留；原对象、SDK bytes、test source/expected 前后同 fingerprint。新增定义及内容只由准备端完成，Context 期间 provider/loader/resolve/copy 调用为零。

实现完成后主线程按受影响模块及相关原用例验证并交独立 gate；本轮仅提交这份可落实的接口/owner/caller 映射。不能用 empty imports 单项通过、body 一律 0 或只补一个 Object d 槽关闭 Core 定义来源余额。
