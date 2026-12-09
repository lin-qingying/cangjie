# Core 定义产品与 self import：KotlinFrameworkMapper（2026-11-30）

## 固定输入与职责

- 当前树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`，读取 HEAD `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`。已读 AGENTS.md，继续按 `kotlin-cangjie-frontend-parity` 的 KotlinFrameworkMapper 职责只读考证。
- 入口：`docs/cjmp-pr17-core-definition-entry.md`。其第1行明确原 R39 新增建议是历史映射：限定 definition snapshot 已实现，当前 Core 定义产品及逐 use CURRENT 尚未接通。本文以当前源码重新核对，不复制其旧“缺少 API”结论。
- Kotlin 固定对象：`D:/code/intellij/cangjie/external/kotlin@3c7a5041f238102285764d370665f56f587f9dc4`；通过 `git show SHA:path` / `git grep SHA -- path` 读取，`git cat-file -t` 为 commit。
- 只写本报告，使用 apply_patch；不改生产/测试/期望，不跑 Gradle、编译器或行为测试，不推送。并行主线程的 Linux/CI/Qodana 文件不属于本 mapper 修改。
- 下文 `C:` 路径相对上述 Cangjie 树，`K:` 路径相对 Kotlin 固定对象。所有“建议新增”均不是已存在 API，也不是本次实现。

## 检查一：原 Core 失败的具体 use 和编码闭包

### 原失败证据与必须保留的输入

`C:build/pr17-resume/remote-targeted-r1-results.json` 记录实际受测 SHA `04e1ef1fd3e84778429de4a057e610762c8415fc`、结束时间 `2026-11-29T15:42:49.04469+08:00`，原 testcase 为：

```text
org.cangnova.cangjie.cfir.serialization.cjo.CfirInitializationDependencySerializationTest
  #stdCoreProducerInjectsProviderBuiltinsAsPackageRoots()
failure: junit.framework.AssertionFailedError
         CfirInitializationDependencySerializationTest.kt:255
```

当前 `C:cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CfirInitializationDependencySerializationTest.kt:231–255`：

- COMMON 模式；实际输出包 std.core；保留 Source Box、Source CType。
- target 字段类型是 RawArray<Int64>。
- dependency provider 顺序为真实 `CfirBuiltinSymbolProvider(module.session, module)`，随后原库 dependencies provider。
- `produce(listOf(fixture.file))` 没有传入虚构 SDK roots 或 Core definition request。
- 原五 BuiltInDecl 顺序为 RawArray、VArray、CPointer、CString、CFunc；均 top-level；`255` 为严格 `metadata.imports.isEmpty()`。
- `267–313`、`395–415` 还要求五 builtin 的真实 attributes、类型/自有泛型绑定、显式 CType bound；`411–415` 检查 CPointer 的 bound 指向当前输出 Source CType 的 d。

原 JSON 的 failure 只有 assertTrue 栈，没有逐条 imports 或 type use dump。因此以下是**当前源码可以证明的具体 self import 生产路径**，不冒称已在 f3bc1bad4 重新运行，也不猜 SDK Object/Any 的原 raw d、exportId、最终 pkgId 或全部 imports 条目。

### Source Box 的 Object 父引用是直接 self import use

1. 测试 `sourceFile:625–740` 建立 Source Box，初始未手填 superTypeRefs；`633` 的 Module 使用实际 officialCoreRoot。`735–739` 登记原 Source、安装依赖、正式完成 STATUS/header/body。
2. `C:cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CjoSourceFixtureRegistration.kt:35–38` 将会话 symbolProvider 设置为 `[sourceProvider, dependencies]`，安装库依赖不替换 Source 声明索引。
3. `C:cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CjoSourceFixtureStatusResolver.kt:26–33,120–147` 先通过原 directSupertypeProvider 和 `runSupertypeResolvePhaseForNonLocalClassLikeDeclaration` 完成真实 SUPER_TYPES，再运行 status。`125–132` 要求 Box 的缺省 superclass 对应真实已绑定 SDK Object，不能提供空壳。
4. `C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/transformers/CfirSupertypesResolution.kt:1013–1043`，`addImplicitObjectSuperclass` 在 Source class 无 concrete 父类时，通过原 `session.symbolProvider` 取得实际 Object symbol，生成 COMPILER_ADDED resolved typeRef，返回 `[ObjectRef] + refs`。
5. `C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/source/CfirSourceGraphProducer.kt:136–145` 将真实 `declaration.superTypeRefs` 交给 canonical graph；没有把 Box 的父引用清空。
6. `C:cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/CfirExportTypeUseGraph.kt:90–92` 按 canonical inheritedTypeReferences 或捕获的 superTypeReferences 冻结 inherited uses；`superTypes(declaration):46` 是正式保存入口。
7. `C:cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoSourceExportPlan.kt:330–333` 把 Box 的 inherited use 保存为 Type 事件；`537–555` 保留原 owner/domain，尝试 reserve 引用目标。
8. 同目录 `CfirCjoPackageMetadataProducer.kt:627–645` 消费 Type 事件；`1193` 的 use 转换及 `1286–1299` 的 Nominal shape 持真实 target declaration 和原 serialized target；`1380–1384 → compositeInfo:1407–1413` 编码父类类型的 FullId。
9. 原 Source Box 父边若没有保存的 SDK type target，走 `sourceExpressionTarget(Object):1141–1154`。**IMPORTED 在本地 declarationIndex 查询之前判断**，使用已冻结外部引用；`externalPackageIndex:711–713` 将原 source.header.fullPkgName 加入 externalImports。输出包与 SDK 目标包都是 std.core，这条真实外部 use 产生 self import。

`C:cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/deserialize/CfirDeclDeserializer.kt:593–603` 按原加载事实设 isImported：普通 SDK 加载不因 caller 输出同包而变成当前定义。`CjoFrozenSourceInputs.Capture.run:193–221` 将原 canonical/CJO provenance 和 `source.header.fullPkgName + raw.exportId/identifier` 冻结为 External。不能在这里按 std.core 字符串替换身份。

Source CType 还存在第二条直接同包父 use：`withImplicitStdCoreSupertypes:989–1009` 在非 stdlibCompilation 的 core interface 无父类型、且非 Any 时补实际 Any typeRef。原 Module `1019–1092` 沿默认语言设置/正规库会话，不设置 stdlibCompilation 来绕过该路径。它随后沿同一个 `typeUseGraph.superTypes(CType) → compositeInfo → sourceExpressionTarget(Any)` 进入外部引用。Object 自己原继承的 Any 是未来 SDK 定义闭包中的另一条保存 use，不能与 Source CType 的 use 合并成“同包均 CURRENT”。

### RawArray 与 CType 不是同包兜底入口

`prepareStdCoreBuiltins:363–399` 已完成五个真实 Synthetic.Default BuiltInDecl root 注入；拒绝有 CJO origin 的库 BuiltInDecl，验证 kind/ClassId/TP 个数，并要求没有普通成员或 supertype。它没有构造 Object/Any，也不应增加这项职责。

`C:cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/CfirBuiltinSymbolProvider.kt:45–49,169–185` 保持 builtin owner 在原 Source session；CPointer 的显式 bound 是 CType 的 lookupTag。该会话的 Source provider 优先，已有真实 Source CType 输入。新 Core 产品必须保留此实际绑定与原 `415` 断言；SDK selection 不自动引入同名 CType，不替换五 builtin。若 SDK 选中闭包确有另一条保存的 CType binding，需要原/输出 owner、symbol 和 use 证明，不能靠相同 ClassId 替换。

## 检查二：当前 API 与原 R39 时态差异

### 当前 Producer、分析冻结和所谓 FrozenContext

当前源码不存在名为 `FrozenContext` 的类/接口。实际编码 owner 是 `CfirCjoPackageMetadataProducer.Context:404`，实现 `CjoCanonicalSourceEncodingContext`。它消费 `PreparedInputs`、`CjoFrozenSourceInputs` 和 `CfirDeclarationExportAnalysis`；分析返回的是 `CfirExportAnalysis.FrozenAnalysis:768`。下面按真实名字给落点，避免新增第二个“FrozenContext”模拟层。

| 当前已有文件 / API | 实际职责 | 不授予的资格 |
| --- | --- | --- |
| `CfirCjoPackageMetadataProducer.kt:69–81 produce(files, familySnapshot, loadedPackages, exportOptions, canonicalSources)` | Preparation 后在 publication/analysis 只读域中构建 Context | 没有当前 definition request/product 参数；loadedPackages 是实际来源 inventory，不是输出定义批准 |
| 同文件 `PreparedInputs:87–102` | files/family/options/roots/builtins/sourceFiles/analysis/sources/plan/formats/初始化与属性依赖/出版输入 | 没有当前定义身份集合与逐 use 输出绑定 |
| 同文件 `Preparation.prepare:140–197` | completeRoots；`Work.complete`；普通 snapshot completion 固定点；最后 capture 初始化依赖、`work.freeze → analyze` | 不能把 `work.declarations` 全量转成输出 roots；其中包含 borrowed/imported 语义依赖 |
| `CfirPreparedExportDependencyInputs.kt:14–34`（providers） | 已公开 declarations、declarationTypeOf、typeDependenciesOf、owningParentOf、sourceFileOf；类型依赖保留 domain、原/展开/缩写 declaration 与 children | 是跨模块完成事实查询，不是 CJO 定义授权。原 R39 声称此 API 缺少，**现在已存在** |
| `CfirExportAnalysisInputPreparation.kt:193–298 Work` | complete/dependencyRevision/withReadOnlyInput/**withCompletedInputs**/freeze；观察回调线程及 active 范围核验，退出即撤销，失败工作集不能重用 | withCompletedInputs 内禁止下一轮 complete、freeze；不能让视图逃逸到 loader 或 Context |
| 同文件 `Result:37–91` | 实现上述公开依赖接口；保留签名、关联、files/roots/members/graphs/type-domain 核验 | internal `Type` 等实现仍不跨模块暴露；不需要反射读取它们 |
| `CfirExportAnalysis.kt:124–135 analyze(..., preparedInput)`、`267–269` | 捕获同一最终 Result；收敛 export/linkage；冻结 typeUseGraph，返回 FrozenAnalysis | isExported/linkage/sourceExportedDeclarations 不等于当前输出定义批准；analysis 不应改 imported 来源位 |
| `CjoFrozenSourceInputs.kt:135–159,193–243` | canonical/origin/external/header/type/saved reference/FILE 等原来源事实；capture 在编码前读取 raw | typeTargets 当前 key 是 domain + Cone identity，来自原 snapshot FullId，不是逐新输出 use 的绑定 |
| `CjoSourceExportPlan.kt:47–63` | 两遍 reserve/save inventory，第二遍核 PreSave 不扩大定义集合；保存 stage/content decision | 普通 SOURCE-imported 在 `reserveTarget:507–510` 早退；不能删除 guard 扩为任意库定义 |
| `CjoGraphTable.kt:11–43`；Producer `declarationTable:433`、`typeTable:449` | 一基 reserve/fill/finish、恰好填一次与未完成槽拒绝；Context `consumeSavePlan:627–648` 消费固定事件 | 表驻留/本地 index 本身不批准 imported use CURRENT，不需要再建一套输出池 |

原 R39 的“第一次 prepare 返回值丢弃”也已过时：当前 `Work` 是生产态，最终 Result 在 `187` 才发布；不要为 Core 把它改回重复刷新 frozen Result。

### 限定 definition snapshot 已经实现到哪些层

所有以下 CJO 路径归 `:cfir:cfir-serialization` / `org.cangnova.cangjie.cfir.serialization`，不在 providers 引入 FlatBuffers/CJO 依赖。

| 当前方法 / 文件 | 已存在合同与调用闭包 |
| --- | --- |
| `cjo/CjoDefinitionSnapshot.kt:19–29 CjoDefinitionSnapshotRequest` | internal 构造；source、binderIdentity、domain、真实 canonical seeds、逐 content requirement；非空 seeds。它不是“当前输出 Core 定义产品” |
| 同文件 `CjoDefinitionSnapshotSelection:39–65` | definitions / borrowedHeaders 分开；IdentityHashMap owners；原 F/P tablePosition 保持；roots/declarationBindings/typeBindings/positionFiles；注释明确原绑定不等于新输出 CURRENT |
| 同文件 `CjoDefinitionSnapshotResult:69–72` | NotOwner / Failure / Completed(snapshot,selection)，匹配失败不能继续择其它来源 |
| `cjo/CjoSourceStorage.kt:84–91 CjoSourceExportSnapshotProvider` | 已有主动 definitionExportSnapshotOf 和被动 completedDefinitionExportSnapshotOf；原 loaded context 能力不是 manager 按包名重开 |
| `provider/CfirDeserializedSymbolProvider.kt:126–130` | 暴露上述两 provider 方法 |
| `provider/AbstractCfirDeserializedSymbolProvider.kt:349–354,582–591` | existing contexts 按 source/binder/domain 匹配；限定唯一 owner；主动到 loader，被动只查原成功 scope，未完成返回 Failure |
| `deserialize/CfirSourceGraphLoader.kt:111–167 definitionSnapshot` | canonical d seeds → owning header d/F/P 固定点 → declaration header/annotations/参数 default roots → 显式 body/initializer roots → ownership discovery → content → registerDefinitionScope |
| `deserialize/CfirDeserializationContext.kt:1099–1112` | 联合校验 source/binder/session；原 bound canonical d/contentSource/publishedGraph binding，不接受 copied declaration 冒领 |
| 同文件 `1114–1160` | 保存 request 的成功 scope；completedDefinitionSnapshot 交 selection，借用 headers 与定义分开，原 binding site/类型/FILE 事实保留 |
| `cjo/CjoExportSourceSnapshots.kt:59–85` | definitionExportSnapshots 批量主动完成后统一被动读取；Failure 传播、唯一 provider owner；不同 request 不按 binder 丢弃 |
| 同文件 `completedInputs:89–137`、`CjoSourcePublicationInputs:194–218` | 已接受 definitionResults，并纳入 publication、graphs、sameInputs 和只读防护。Producer 当前各 completedInputs 调用没传它，默认仍为空 |

全生产源码搜索 `CjoDefinitionSnapshotRequest(` 没有构造调用；只有定义类及测试构造。普通 producer 的 `definitionInputs` 只是源/family/builtin 的拥有遍历，之后调用普通 sourceExportSnapshots；没有将 SDK Object/Any 转成显式 request 的生产入口。

限定 SDK request 的现有构造参考为 `test/.../CjoDefinitionSnapshotTest.kt:703–709`：从真实 seed.contentSource 的 CjoSourceGraphPublicationOwner 取得 binder，再加原 loaded source 与 seed session。**为构造 request 不调用全包 sourceExportSnapshotOf/loadHeaders**。生产 preparation 可以在同 serialization 模块复用这些已有能力，不能把测试工厂搬进生产。

`CjoDefinitionSnapshotTest.sdkObjectAnyHeadersSelectOnlyTheirOwningClosure:80–85` 及 `assertSdkHeaderScope:497–538` 已有结构断言：显式选中的 Object、Any、constructor 的原 d/owner/F、借用 header 分离、无 whole body loading；header.bodyAvailable=true、constructor.body=null/unloaded 都同时保留。`explicitConstConstructorBody...:89–116` 另有明确 body request、不同 request publication 与旧 FILE scope 不扩张检查。本文没有运行这些测试，不能补记“本次通过”。

## 检查三：固定 Kotlin 的 declarationTable / 当前文件 / 外部引用

固定职责位于 `compiler/ir/serialization.common` / `org.jetbrains.kotlin.backend.common.serialization`。CJO 的 package pool 和逐 use CURRENT 是本地格式合同，不能称 Kotlin 原样有 CjoDefinitionSnapshot/CoreProduct 类。

| 固定 Kotlin 文件 / 方法 | 实际证据 | 本仓库落点与禁止误读 |
| --- | --- | --- |
| `K:compiler/ir/serialization.common/src/org/jetbrains/kotlin/backend/common/serialization/DeclarationTable.kt:21–50 GlobalDeclarationTable` | 原 IrDeclaration → IdSignature；loadKnownBuiltins 只预登记真实 builtin 的 signature/clash record | 对位身份/signature owner；不是输出 d pool，也不是制造 Object/Any 或 SDK 定义工厂 |
| 同文件 `DeclarationTable:57–95` | `signatureByDeclaration` 按实际 mangler export policy 选择 local/global signature；`inFile(file)` 传实际 IrFileSymbol；`addDeserializedDeclarationAndSignature` 只登记给定 declaration 的 signature并拒重复 | signature 已登记不代表 declaration 被序列化为当前文件定义；不能把同包库 symbol 视为当前输出根 |
| `K:.../signature/IdSignatureComputers.kt:40–48,68–69` 与 `IdSignatureBuilder.kt:118–122` | currentFileSignature 是真实 IrFileSymbol 的 FileSignature；顶层 private signature需它作为 container | 文件身份服务签名/私有域；包名一致不是当前文件等价证明 |
| `K:.../IrFileSerializer.kt:111–118,1520–1527` | 独立 serializer持 declarationTable、fileBeingSerialized；inFile 保存/恢复原 file、委托 table.inFile | 对位 producer 已完成的 files/sourceFiles/frozen FILE inputs；不在编码时重新查库 |
| 同文件 `serializeIrFile:1530–1549,1567–1575` | 只遍历实际 file.declarations，按写出政策筛选，再 serializeTopLevelDeclaration；types/signatures/bodies/declarations 池分别输出 | 当前定义必须来自真实已选定义产品。固定 Kotlin跳过 IrTypeAlias 不能照搬成仓颉别名政策 |
| 同文件 `serializeDeclaration:1359–1378`、`serializeIrDeclarationBase:1136–1143` | 实际拥有 declaration 转 proto；声明 symbol 调 serializeIrSymbol(isDeclared=true) | isDeclared 参数实际控制 signature clash tracking，不是同包 CURRENT 开关 |
| 同文件 `serializeSimpleType:375–385`、`serializeIrSymbol:312–338` | 类型只保存 classifier symbol引用；bound symbol 用原 owner 算 signature，unbound 必须已有 signature；不会因引用一个 symbol 就 serialize 其声明树 | 对位 CJO reference→冻结目标→输出引用，与 reserve actual definition分开；不能通过类型引用自动把 imported 库类塞进 roots |
| 同文件 `signaturesOfTopLevelReferencedDeclarations:167–173`、`serializeTopLevelDeclaration:1630–1645` | 引用 signature 集合与实际写出的 public top-level signature 集合分开收集 | 定义库存、symbol引用、actual emitted roots分别保存，不以包名消除外部引用 |
| `K:.../IrModuleSerializer.kt:57–72` | 实际 module.files 序列化；importedTopLevelSignatures = referenced − actual exported | current/external职责依据实际输出产品身份；CJO imports不能通过过滤等于输出包名的字符串修复 |
| `K:.../IrFileSerializer.kt:533–547` | fileBeingSerialized.fileEntry 只控制跨文件 inline行号保存范围 | 不是 same-package library classifier 本地化 API |
| `K:.../overrides/FakeOverrides.kt:318–320` | `enqueueClass` 的实际调用使用 addDeserializedDeclarationAndSignature，再加入 fakeOverrideCandidates | 该 table API 的真实调用是 fake override signature登记，非通用导入 SDK definitions 操作 |

Kotlin 的 function.body 存在性与保存政策也分开：`IrFileSerializer.kt:1206–1207` 先判 bodiesOnlyForInlines/inline/public ABI政策，再保存原 body。CJO 已有 `CjoSourceContent`、save stage及 imported function header.bodyAvailable，不需要另一套大范围内容调度器；但 Core definition preparation必须证明本次真正需要的 nonzero槽已完成，不能把 unloaded/null 当 StoredAbsent。

## 检查四：真正缺少的产品与可实施文件/方法闭包

### 当前缺口，不重复实现已有抽象

1. **当前输出定义产品缺少**：生产入口没有显式 CurrentCore/SelectedSdkCore 输入及完成产品，没有把 Source roots、五 builtin、所选 SDK canonical d/F/P/owner/header/type/content/FILE 聚合为本次定义身份。`CjoDefinitionSnapshotSelection.definitions` 是已完成原 scope，不是本次 d 池输出许可。
2. **逐 use 输出绑定缺少**：`CjoFrozenDeclarationTarget.Current/External` 已有，但当前捕获/调用多按 target 或原 FullId分类；没有 Source Box inherited use、Source CType inherited use、原 SDK type/FullId binding site各自到本次 definition identity 的批准关系。相同 target 的普通 IMPORTED use不能因此变 Current。
3. **类型 memo缺 use 绑定身份**：`CjoFrozenSourceInputs.typeTargets` 只按 domain + Cone identity；Producer `sourceTypeIndices` 按 type element + TP projection、`typeIndex` 按 FrozenTypeShape。新增 Core use可与普通 Imported use引用同一个 Cone；必须把输出绑定/投影身份保留到 shape/memo，不能全局 overwrite(type→Current)。
4. **完成结果尚未进入 Producer 固定点**：已有 definitionResults参数、publication验证、Work观察接口，但 Preparation不建 request、不调用限定 completion，也不传 definitionResults到 completedInputs。不能只新增类不接业务入口。
5. **encoder/preSave仍可独立分类**：`reserveTarget`、`sourceExpressionTarget`、`declarationTarget`、`Capture.target(snapshot,FullId)`、初始化依赖都需要同一已经冻结的 use决定；仅改 compositeInfo会留下其它 caller差异。

### 建议实施顺序和精确落点（本次未实现）

| 落点 | 复用已有产品 | 必须补齐的职责 |
| --- | --- | --- |
| 建议新增 `cjo/CjoCurrentPackageDefinitionProduct.kt` | CjoDefinitionSnapshotSelection、CjoSnapshotTableEntry、CjoFrozenDeclarationTarget、CjoSourceBindingSite | 不透明本次 definition identity；源/原SDK定义与借用库存分开；真实 symbol/canonical/origin/原owner/输出owner；每条 use绑定及验证。只读完成产品，不包含 resolver/loader |
| 建议新增 `cjo/CjoCoreDefinitionPreparation.kt` | Work.withCompletedInputs、CfirPreparedExportDependencyInputs、CjoExportSourceSnapshots.loadedPackage、原 publication owner binder、CjoDefinitionSnapshotRequest | 先从真实 source header/type-use依赖发现候选，明确 actual Core输出意图及 Source/SelectedSdk模式，原 source/binder/domain联合选择；不按 std.core 扫库，不造 Object/Any、不更换 SDK |
| `CfirCjoPackageMetadataProducer. produce/PreparedInputs/Preparation.prepare/finishPreparation` | 当前 completeRoots / Work固定点 / snapshots / publication /初始化 capture | 接入产品。发现回调只读并生成请求描述；退出 withCompletedInputs 后才主动完成 scoped requests，再将选中类型/声明/graphs补入 Work；最后只freeze一次，把定义产品/use映射交 Context |
| `CjoExportSourceSnapshots.completedInputs` | definitionResults已有 | 传真实完成结果；保持不同 request与publication身份。所选SDK定义不能被加入普通 definitionInputs后通过旧 whole-package sourceExportSnapshots误扩大scope |
| `CjoFrozenSourceInputs.Capture.run/target/typeTargets/savedReferences` | 原canonical/provenance/FILE/header/保存 FullId事实 | 原 CURRENT、External、source inherited uses分别映射本次定义；原 raw索引/domain保持作为来源证据，输出索引另由表分配。原 formats/externalDeclarations不能互相删掉或改来源位 |
| `CjoSourceExportPlan.prepare/Builder.reserveTarget/reserveTypeDeclarations` | 两遍 inventory、reserve/fill、stage/content、family counterpart映射 | reserve本次批准的定义闭包，普通 Imported仍早退；Type.use须带绑定身份，plan和Context消费同一决定。不要重做已有save plan |
| `Producer.Context.currentTarget/frozenTarget/sourceExpressionTarget/declarationTarget/savedReferenceTarget` | 已存在 Current/External encoding、current missing slot硬拒 | 参数携带已冻结use/目标决策，CURRENT必须指向实际plan预留并fill的定义；保留family counterpart身份规则和独立普通Imported路径。编码期间不发现/装载/复制 |
| `Producer.frozenTypeUseShape/frozenTypeShape/type/compositeInfo` | typeUseGraph、TP projection、FrozenTypeShape、typeTable | 保留每条use的原类型节点身份，并把本次绑定identity纳入memo；不改Cone/global classifier身份，不能相同类型文本就共享两种输出绑定 |
| `CjoDeclarationDependencyInputs:29–37` | 冻结初始化依赖、directTargets/plannedTargets/actual FILE | Collected路径目前按 target.isImported分类；改消费同一来源use绑定，保留原 saved依赖vector及正式DFS/PreSave |
| `CjoCanonicalSourceEncodingContext` / `CjoCanonicalSourceEncoder` | 同一Context输出池、真实payload引用 | declarationTarget(declaration,kind)缺 owner/slot；改传冻结use或批准target。迁移reference、array initializer、annotation/资源/常量等真正调用，不留按包名的旧overload |
| `compiler/frontend/.../pipeline/CjoWritePipelinePhase.kt:57–104 writeLiveCjoOutputs` | 实际按包files、family、loadedPackages、exportOptions、canonicalSources | 当前正式caller已从原R39的CfirFrontendPipelinePhase移到此文件。直接produce与CLI走同一definition preparation；保持原源码、输出选项及实际SDK依赖，不靠fixture私有额外入口 |

推荐闭包：

```text
真实 files/source roots + family roots + 原五 builtin
 → Work.complete(已解析 header/type/owning 事实)
 → Work.withCompletedInputs(只读发现原绑定；视图不逃逸)
 → 明确 CurrentCore / SelectedSdkCore 请求
 → definitionExportSnapshots(既有正式限定 owner/content completion)
 → completedInputs(... definitionResults) + Work.complete(选择增量)
 → 固定点稳定，完成实际必要body/default/initializer/header/type/FILE
 → 最终definition product + per-use输出绑定
 → work.freeze → ExportAnalysis.analyze(同一最终Result)
 → FrozenSourceInputs / 属性与初始化依赖 / SourceExportPlan
 → Context.reserve/type/fill(无loader/resolver/copy)
 → table.finish / metadata / PackageWriter
```

真实当前 Core树模式直接使用本次已经完成的 Object/Any Source definitions；所选SDK模式使用真实 canonical库对象作为原来源，另建立**本次输出定义身份**。纯输出投影不必须复制 CFIR；需要新拥有树时才用现有 owned graph copy并证明原→新symbols/owners/type/header/uses。保持原 origin、flags、phase、SDK字节，不伪造新Source Object/Any。

### 验收界限

- 保留原 Box/CType/RawArray<Int64>、五builtin顺序/TP/attributes/topLevel以及 emptyImports、CPointer→唯一Source CType断言。不能改stdlibCompilation、去掉Box/父边、过滤self imports或切换typed schema逃避。
- 所有输出 CURRENT需真正selected canonical definition + 本use批准 + 新d fill；同target普通IMPORTED use保留External原key。Source CType与SDK CType不能按包名/ClassId互换。
- SDK Object/Any的真实成员/constructor/F/参数/type/default/annotation/FILE闭包保留，header-only不伪装body=0；政策不需要body时可明确省略，但与原StoredAbsent/Unloaded分开。
- 错source/binder/domain、copied冒领、视图逃逸、publication变化、借用库存扩大、同Cone不同绑定memo混代继续硬拒。
- 本次没有执行新验证，没有关闭Core、原70/P0–P10或SOURCE余额；原remote-targeted-r1的255行失败保持历史失败。限定snapshot测试存在不等于原producer已交付完整Core定义产品。
