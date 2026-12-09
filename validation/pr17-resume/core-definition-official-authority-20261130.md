# Core definition product 官方依据（2026-11-30）

角色：CangjieSemanticsAuthority，按 `kotlin-cangjie-frontend-parity` 技能只读考证。本报告区分固定官方已实现行为、本仓当前事实、以及 selected SDK 输出投影仍需提供的证明；不替 KotlinFrameworkMapper / Gatekeeper 授予框架验收。

**固定官方的 IMPORTED 引用分派已经明确：声明被保存/预登记到 d 表，不会使它的 IMPORTED 引用自动变成 CURRENT。** R41 要求的完整当前 Core 定义产品需要在保存准备阶段提供真实定义及引用投影资格，不能通过移除该 guard、过滤同包 imports 或伪造 Object/Any 完成。

## 输入和固定版本

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`。本任务读到 HEAD `76f693287448722c62d081c44802f11468152dc8`。所给 Kotlin mapping 记录的 HEAD 为 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`；两者差分只有 handoff 和 `SemanticWhitespaceAwarePsiBuilderImpl.kt`，本次所查 Core 生产/测试文件未在该差分中改变。
- 已读根 AGENTS.md、`docs/cjmp-pr17-core-definition-entry.md` 和 `validation/pr17-resume/core-definition-kotlin-mapping-20261130.md`。入口是历史 R39 方案，不能把其“待新增”字样当成当前源码缺口；本轮同时核对已有 API。
- 两个指定输入文档 SHA-256 分别为 `01DADAAAE946A70DD5DB07E5AFA801CF162D41C65A9C36112CF1D1142F77C253`、`E9CC662483D5A96A015A5F276A0F18869EC784FB85912B239DFF5417B9C3906E`。
- 唯一官方语义对象：`D:/code/intellij/cangjie/external/cangjie_compiler@14276740ffec1262b81b6b5236b1d840af270b37`，commit，2026-05-14，`!1689 merge 14216_revert into release/1.1`。
- 官方 checkout HEAD 实际为 `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`。下文官方行号只来自 `git show 14276740ffec1262b81b6b5236b1d840af270b37:<path>`，检索使用同对象 git grep，未读取 checkout 正文或切换 external。
- 本轮只新增此文件；未改生产、Source Box/CType、五 builtin、fixture 期望、SDK 字节，未运行 Gradle/cjc/行为测试或推送。并行任务的 Qodana/脚本变更不属于本角色。

关键官方对象证据：

| 对象内路径 | blob SHA-1 |
| --- | --- |
| `src/Modules/ASTSerialization/ASTWriter.cpp` | `c35e041978f506899c9ccee1798fe0a0fc0eb4e9` |
| `src/Modules/ASTSerialization/ASTWriterImpl.h` | `c20d39288191e354250834d708d13ee93075fc38` |
| `src/Modules/ASTSerialization/ASTLoader.cpp` | `702db3ead324744182b13e3f11c76be0c7a6b5c3` |
| `src/Modules/ASTSerialization/ExprLoader.cpp` | `834d3dcafe4ef87f45b5e62958b175005b95cbfe` |
| `src/Modules/ImportManager.cpp` | `8d196d2f4a156c583da6c7961538e0625e2d5fa8` |
| `src/Modules/CjoManager.cpp` | `058d6951f9757559eaa2ebd4c43dc947d9c3e35e` |
| `src/Sema/TypeChecker.cpp` | `b7806418d74a170165ecd4a2d5de0643efc4a120` |
| `src/Sema/TypeCheckClassLike.cpp` | `ea9b7526c29d4aaa3e112bffe103bc756f13f20a` |
| `src/Sema/TypeCheckExpr.cpp` | `1400735e221d123b61930a5164aed480dccb3ade` |
| `src/Sema/PreCheck.cpp` | `08e3b61aef139a27bd6373b7bfaaf39345f1f514` |
| `include/cangjie/AST/Utils.h` | `61988469c6601eba29fe8cdccff958b1957acb1f` |
| `include/cangjie/Modules/ImportManager.h` | `7335a33a02123f991c5ee0a685418aaf8bce3089` |

复查示例（PowerShell 7，只输出）：

```powershell
$nativeRepo = 'D:/code/intellij/cangjie/external/cangjie_compiler'
$nativeRef = '14276740ffec1262b81b6b5236b1d840af270b37'
git -C $nativeRepo rev-parse "${nativeRef}:src/Modules/ASTSerialization/ASTWriter.cpp"
$line = 0
git -C $nativeRepo show "${nativeRef}:src/Modules/ASTSerialization/ASTWriter.cpp" |
    ForEach-Object { $line++; if ($line -ge 769 -and $line -le 808) { '{0}: {1}' -f $line, $_ } }
```

## 检查一：ASTWriter 的定义登记与引用分类

### d 槽存在不是 IMPORTED 引用本地化许可

| 官方位置 | 已实现合同 |
| --- | --- |
| `ASTWriterImpl.h:106–126` | savedDeclMap 按实际 Decl 指针；PreSaveDecl 首次分配一基 d index、建立空槽并登记 preSavedDecls，重复返回同 index。没有按包名、ClassId 或 exportId 将另一对象认作该声明。 |
| `ASTWriter.cpp:769–784`，GetDeclIndex | 直接声明保存入口；空指针返回 invalid；完成槽复用，未完成槽走 SaveDecl。该入口本身没有 IMPORTED 早退，不能据此反推 FullId 分派。 |
| `ASTWriter.cpp:1547–1550,1632–1641`，SaveDecl | 预登记/解除 preSaved 状态，按原实际 ASTKind 保存完整声明信息，最后用实际 offset 回填同一槽；不是给一个名字占位就完成定义。 |
| `ASTWriter.cpp:791–808`，GetFullDeclIndex | 先 null/doNotExport → INVALID；PACKAGE_DECL → package reference；**IMPORTED → SavePackageName(fullPackageName) + exportId/identifier**；只有非 IMPORTED → PreSaveDecl + CURRENT index。未检查输出包名是否相同，未检查已有本地 d 以覆盖 IMPORTED。 |
| `ASTWriter.cpp:870–881,724–739` | SavePackageName 登记真实外包名及零基 imports index；AST2FB 直接输出 allPackages/allDecls/allTypes，没有“去掉与输出包同名 import”的步骤。 |
| `ASTLoader.cpp:536–562` | CURRENT 按本加载上下文的 allLoadedDecls[index]；普通外包按 imports[pkgId] 与 exportId 查原包。两种身份不是相同包字符串的两个别名。 |

由此可严格判断：即使某 imported declaration 因实际保存入口已有 d，`GetFullDeclIndex(imported)` 仍返回 External。这是**引用身份与保存定义集合分开**的官方证据，不是漏查 d 表的 bug。输出位置也不决定引用身份：`ASTWriter.cpp:1605–1616` 允许真正 cloned default member 仍用原外包 curFile/位置，另建相应 file/package 映射。不能把“有外包源码位置”与“定义一定是 External”或“同包位置一定 Current”互相替代。

native 的真实特例是 `ASTLoader.cpp:591–607`：加载时先复制实际 attrs；只有 `FROM_COMMON_PART` 且当前 loader 确为 `deserializingCommon` 才不追加 IMPORTED。它有真实 CJMP 来源与加载模式条件，不能移植为“正在输出 std.core，所以普通 SDK decl 不算 imported”。

### PreSave 和最终输出的实际输入

- `ASTWriter.cpp:514–542`：PreSaveFullExportDecls 从传入 Package.files 登记 FILE，再从该 package 的实际顶层声明按 ShouldAlwaysExport 建队列。不是以 cjoManager 全库缓存作为定义根。
- `ASTWriter.cpp:161–173,212–236`：导出资格受真实 export/linkage/common/default/const/inline/frozen 等事实控制；函数及参数 desugar helper 的内容收集遵循实际节点。
- `ASTWriter.cpp:182–197`：正文依赖收集仅把非 IMPORTED、GLOBAL 的真实 target 加入队列。正文引用普通 SDK target 不会自动使其成为当前源定义。
- `ASTWriter.cpp:604–640,674–705`：最终从 package.srcPackage.files 的真实 decls 收集；dependentFile.curPackage 必须与当前 File.curPackage 是同一个对象才递归，原文件/声明顺序和真实投影保留；最终 GetDeclIndex 保存实际根/成员。
- `ASTWriter.cpp:451–507`：class/interface/struct 等成员列表由实际 GetMemberDeclPtrs 决定，受 visible/common/incremental/linkage 政策过滤；可见类型的实例字段因布局要求保存。不能用“库类当前普通 methods 列表为空”代替完整原 header 成员。
- `ASTWriter.cpp:724–762`：封包只是输出已建各池，本函数不装载缺失 SDK header/body，也没有在封包前自动完成所有 PreSave 空槽的通用循环。当前产品必须先有实际定义与完整保存流程。

因此当前 Core definition product 应证明实际输出定义集合、原 owner/FILE、允许的内容及引用闭包；分析工作集中顺带出现 imported target、缓存命中或 d 表预留都不能单独充当该证明。

## 检查二：SaveType 的身份及递归合同

| 官方位置 | 类型保存行为 |
| --- | --- |
| `ASTWriter.cpp:922–949` | initial/null Ty 返回 INVALID；按实际 Ty 指针复用；先登记一基 t 空槽处理真实递归，再保存内容。`src/AST/Types.cpp:1027–1029` 明确 IsInitialTy 为 null 或 TYPE_INITIAL。类型 invalid index 的 0 与 F.body 的 0 是不同槽，不可混为“无正文”。 |
| `ASTWriter.cpp:892–940,951–954` | 仅有真实 class/struct/enum 的 specificImplementation 指针及实际 Ty 对应条件时共享该 type index；不是按包名/类型文本选另一声明。该机制不证明 SDK CType interface 或五 builtin 的任意替换。 |
| `ASTWriter.cpp:995–1012` | SaveNominalTy 用 `Ty::GetDeclPtrOfTy` 的真实 target 调 GetFullDeclIndex，递归保存真实 typeArgs，再写 CompositeTyInfo。nominal 的 Current/External 完全继承上一节规则。 |
| `ASTWriter.cpp:1015–1029` | GenericTyInfo 的 decl 也调 GetFullDeclIndex；上界分别递归 SaveType。实际 TP owning declaration 与 CType 等上界都需保留身份。 |
| `ASTWriter.cpp:965–987` | Pointer/Array/VArray/Func/Tuple 各有其真实 type kind/子类型保存；Primitive/This/CString 等只按相应 kind 保存。不能把 type-kind 编码与 BuiltInDecl 根定义混为一件事。 |
| `ASTWriterImpl.h:209–216` | nominal inheritedTypes 遍历原每个 Type，经 typeManager.ObtainsAliasType → SaveType；不能只迁移一个 Object 名字而遗漏父边/alias/TP。 |

native savedTypeMap 使用 Ty 指针，是因为同一 Ty 的真实 classifier identity 和引用属性已经确定；它**没有**“同一 imported target 在不同 owner/use 中一边 Current 一边 External”的自定义映射接口。本仓若采用保留原库对象的输出投影，就必须把该新投影的 use/definition identity 纳入冻结 type shape 和 memo，不能全局改同一 Cone 的 target。此项是本仓表示合同的必要适配，不冒称 native 已有同名能力。

## 检查三：真实 std.core 的 Object、Any 与五 builtin 来源

### Object/Any 是实际声明，不是缺库壳

固定正常前端链：

1. `ImportManager.cpp:913–948` 在解析导入依赖前，先把本次实际 source packages 登记到 CjoManager；`CjoManager.cpp:527–531` 持真实 Package 和 PackageDecl。
2. `CjoManager.cpp:568–591` 从登记 package 的实际 files/decls 建 declMap，另收真实 exportedInternal/IMPLICIT_USED；`220–250` 从该实际 package info 取成员。包名用于查询已存在的 package，不是声明工厂。
3. `ImportManager.h:172–179` 的 GetCoreDecl 委托实际 GetImportedDecl；`ImportManager.cpp:1277–1284` 返回 CjoManager 实际 member/implicit member 对象。方法名字带 Imported 不意味着它返回的所有对象都设 IMPORTED；它也可查询已经登记的 Source Package 成员。
4. `src/Sema/PreCheck.cpp:1161–1178` 对缺 concrete superclass 的 class 调 AddObjectSuperClass；`TypeCheckClassLike.cpp:183–197` 只生成指向真实 GetCoreDecl(Object) 的 RefType。Object 自身不再加 Object；缺 Object 诊断 sema_no_core_object，不创建 ClassDecl shell。
5. `TypeCheckExpr.cpp:33–49` 用真实 InterfaceDecl Any/CType 的正确 Ty 更新 TypeManager；`PreCheck.cpp:2018–2020` 在正常语义阶段执行。TypeManager 的临时 Any/CType 类型访问机制不提供 d/F/owner/header 定义；不能用 placeholder Ty 拼成输出 Any/CType 壳。

真实 CurrentCore 模式因此应由本次标准库源文件提供实际 Object/Any 定义及其完整解析产品，或由经明确证明的定义 construction 提供等价输出产品。此固定 compiler 对象不提供本轮 selected SDK 的 Object/Any 库源文件、原 d/exportId、完整成员和 ctor F/body 内容；上述源码只能证明查找/绑定/保存机制，不能凭空给出它们的完整实际库定义。

另外，固定 `CheckInterfaceDecl`（`TypeCheckClassLike.cpp:245–264`）逐个处理实际 inheritedTypes；它不是“任意空 interface 都在保存时加 Any”的序列化规则。本仓 Source CType 的 Any 父边由本仓已完成 supertypes 产品提供，是否在本次输出获 Current 资格必须检查实际 typeRef/use。Object 自己的 Any 继承也必须来自所选真实源 header，不能由两个标准名字补造。

### 五 builtin 的官方 construction

`src/Sema/TypeChecker.cpp:2086–2112` 在 primary/merge/默认函数准备之后，仅对实际非 IMPORTED、非空的 std.core Package 调五个构造函数：

| 官方 construction | 实际定义来源 |
| --- | --- |
| `1797–1808 AddBuiltInArrayDecl` | BuiltInDecl ARRAY，RawArray，自有 T，T.outerDecl 指该实际 builtin，复制当前 fileID 后追加 pkg.files[0].decls。 |
| `1837–1850 AddBuiltInVArrayDecl` | BuiltInDecl VARRAY，自有 T 和同样真实 owner/FILE。 |
| `1811–1824 AddBuiltInPointerDecl` | BuiltInDecl POINTER，自有 T，并创建真实 CType generic constraint；不是复制 SDK CPointer 的任意 header。 |
| `1853–1866 AddBuiltinCFuncDecl` | BuiltInDecl CFUNC，自有 T、真实 owner/FILE。 |
| `1827–1834 AddBuiltInCStringDecl` | BuiltInDecl CSTRING，无 generic。 |

`ASTWriter.cpp:1464–1476` 保存 BuiltInDecl 的真实 builtInType 与 Generic；`include/cangjie/AST/Node.h:1071–1080` 表明 BuiltInDecl 是独立 ASTKind，不是 Object/Any 的类/接口替身。

固定源码构造调用顺序是 RawArray、VArray、CPointer、CFunc、CString；本仓 R41 原期望输出顺序是 RawArray、VArray、CPointer、CString、CFunc。这里不能把 construction 插入顺序冒称所有 SDK/所有输出 CJO 的最终顺序，也不据此改原测试。保持用户指定的当前五个根、顺序、TP 与属性要求，最终输出一致性另用实际 selected SDK/CJO 证明。

## 检查四：保存正文政策与存储 availability

### 官方保存政策并非“Core 一律正文”或“Core 一律 body0”

- `ImportManager.cpp:335–353` 在实际 exportContent 配置下持久保留已 PreSave 的 writer；`289–313` 最终复用它后 ExportAST/AST2FB。PreSave 在语义脱糖后、泛型实例化前（`ASTWriter.cpp:510–514`）。
- `ASTWriter.cpp:526–529` 在 exportContent=false 或宏包时跳过定义正文收集；不是 std.core 名字特殊决定 body。
- `212–236` 收集实际 const/inline/frozen/interface default/common generic 及所需 desugared 参数 helper；已被 specific 替换的 common 不重复保存。
- `1258–1291` 保存 F：partial generic instantiated 函数第 1262–1265 行刻意输出空参数列表、无返回/正文的 F；普通路径仍先保存实际参数列表/return type。正文须同时满足 exportContent、PreSave 阶段 exportFuncBody、CanBeSrcExported 或 generic common、正确 Ty 和实际 body，才 SaveExpr。
- `include/cangjie/AST/Utils.h:181–192` 是 CanBeSrcExported 的实际 inline/const/frozen/default 条件。`ASTWriter.cpp:676` 在 FINAL ExportAST 关闭 exportFuncBody。不能为 selected Core 根把所有函数强制 PRE_CONTENT 或不分条件加载 whole SDK body。
- `ASTWriter.cpp:1172–1185` 参数默认值有独立 TOOL_ADD/const/literal 保存条件；`310–345,1219–1224` initializer 另有真实来源/导出政策，普通 IMPORTED VarDecl 在 ShouldExportSource 开头被拒。注解另经 `SaveDecl:1624` 和 `SaveAnnotations:1648...` 保存，不能由“没选函数正文”省掉所需 header/default/annotation。

### 为什么当前 getter null 不能等同原 body0

固定 loader 的直接证据：`ExprLoader.cpp:488–513` 总是创建 FuncBody 并加载参数列表，但仅在 `importSrcCode && (body.always || isInline || isConst)` 时 LoadExpr(body.body)。**原 body reference 可以非零而当前 funcBody.body 仍 null。** `ASTLoader.cpp:794–815` 另恢复原 function flags、真实 F 与 generic/owner；正文已加载时才有相应 SRC_IMPORTED 事实。

普通 native FUNC_DECL 的 writer `ASTWriter.cpp:1294–1298` 和 loader `ASTLoader.cpp:805–806` 都要求实际 F。原 FuncInfo 没有 F 与 F.body=0 不是同一状态，不能凭未装载的 getter生成一个空 F。

当前定义产品应至少分开记录：

| 实际来源事实 | 本次保存允许行为 |
| --- | --- |
| 原真实 F/body reference 为 0，或完成 Source tree 明确无正文 | 保留真实完整 header；若属合法该形态，可输出 body0，并记录原不存在。 |
| 原 F.body 非零，所需正文尚未 materialize | 若本次政策要保存，必须向真实 owner 请求完成；null getter 不能证 absent。 |
| 原非零正文已完成，含同 source/binder/domain 的图/root | 按真实政策保存并重映射新 e/引用，不能搬原裸 index。 |
| 原正文非零，但本次政策明确不保存 | 可以有带原因的 policy-omitted 输出 body0；不得把原存储事实改记为 absent。 |
| 只有 getter/null，缺原 wire 槽或 Source 完成事实 | 没有可审的 availability；需要保存时不可批准产品。 |
| native partial generic 的刻意空 F | 按原 partial 合同保留；不用于伪装普通 Object/Any/constructor 的 header。 |

官方源码证明的是这种区分的必要性，不证明当前 R41 selected SDK constructor 必须存或必须省某一个 body。它的实际 isConst/isInline/owner/common/partial、原 F 槽、原 body index、原图 availability 和本次选项都需要真实产品证据。

## 检查五：当前 R41 实际输入与缺口

本仓原测试 `cfir/cfir-serialization/test/org/cangnova/cangjie/cfir/serialization/cjo/CfirInitializationDependencySerializationTest.kt` 的源 blob 为 `e5c94a575f6c0370ab1195e3d5ba3c717df4363d`，SHA-256 `13CF144E8A32F672C992DF9DEB3DE7F5124058A0AC8C23AA081826CEFF66B257`，磁盘与 HEAD 相同。本轮未执行测试或读取 SDK 输出推断 fresh result。

实际输入：

- 第 231–247 行保留 COMMON、目标包 std.core、Source Box、Source CType、RawArray<Int64> 字段类型、builtin-first 后跟原 dependencies provider；第 248–255 行直接 produce(files)、五根顺序/topLevel 和 empty imports 原断言。
- 第 101–108 行的库来源是 classpath 资源 `cjo-sdk/windows_x86_64_cjnative/std/std.core.cjo`，复制到测试原 officialCoreRoot。资源路径是选定字节入口，不是当前源定义资格；不能据路径断言它正是固定 compiler commit 构建或其内容已经通过本次验证。
- 第 633–640,725–739 行建立实际 Source file、CType/Box、原 session/provider 注册，正式完成 header/status/body。第 1019–1048 行是正常 factory/module/default language settings，不允许为过 empty imports 改 stdlibCompilation 或删源父边。
- 本仓 `CfirSupertypesResolution.kt:1013–1043` 将实际 SDK Object 绑定到无 concrete 父类的 Source Box；`:989–1009` 在当前非 stdlibCompilation 的 core CType 等类型上提供 Any 依赖。这里两个 use 分别属于 Source Box 与 Source CType。SDK Object 自己原 header 的 Any 又是另一个 use，不应按一个 target 名字合并。
- 本仓 `CfirBuiltinSymbolProvider.kt:169–185` 保留原 builtin T 的真实 owner，CPointer 的 CType bound；原测试 `411–415` 要求 bound 指向唯一 Source CType 的当前 d。这些输入不改。

当前产品状态经源码复核：

- `CfirCjoPackageMetadataProducer.kt:69–102,140–197` 的 produce/PreparedInputs 仍没有本次 Core output definition product；roots/builtins/Work 完成集与 borrowed/imported inventory 不是同一个定义授权集合。
- `prepareStdCoreBuiltins:363–399` 已有五个原 Synthetic.Default provider 根及 kind/TP/空 ordinary members/supertype 检查，拒有 CJO origin 的 SDK builtin。此职责不能扩为造 Object/Any。
- `cjo/CjoDefinitionSnapshot.kt:19–72` 已有 request/selection/result，selection 明确原源 binding 不授本次输出 CURRENT；`CjoExportSourceSnapshots.kt:59–85,89–137` 已能主动/被动限定完成并接受 definitionResults。生产源码查不到 `CjoDefinitionSnapshotRequest(` 的 construction 调用；producer 现 completedInputs 调用没有传实际 definitionResults。
- `CjoDefinitionSnapshotTest.kt:497–538` 已编写真实 Object/Any/constructor owner/F、borrowed header、原 Any FullId、FILE 与 bodyAvailable=true/unloaded 的断言。它是现有验收结构，不是本轮通过结果，更不是 Core producer 已接通的证明。
- `CfirCjoPackageMetadataProducer.kt:1141–1154` 的 IMPORTED 先行路径与官方一致；`:711–713` 因真实 External use登记外包名。不能把这段改为“同包先命中 d 就 Current”来替代缺失的产品。

**R41 完整当前 Core product 的实际语义**应为：保留原 Source Box/CType 与五个 provider builtin，在明确的当前 Core 输出 construction 中补入真实 Object/Any 及其必要定义闭包；每个实际来源、声明/TP/F/P/FILE/header/type/content 和使用边均有原身份→本次输出身份证明。complete 是该本次输出合同完整，不意味着把所选 SDK 的全部缓存库存或全部正文导出。只补 Object/Any 两个名字、让 imports 空、或单个 d 槽存在均不满足该语义。

## 检查六：混合 selected SDK 覆盖许可——已证与待证明

### 固定官方直接支持的范围

已证：真实 Package/file/AST 声明是输出来源；普通 IMPORTED 引用继续 External；非 imported current 定义可预登记及保存；真实 default/特定 specific construction 保留其既有语义条件和来源位置；参数、type、header、正文、annotation 各按实际来源/政策保存；不靠 source-null 判断原存储缺失。

**未在该固定对象找到**通用“选择同包 SDK canonical declaration，保留其 IMPORTED 属性，再按任意 per-use将它发为 CURRENT”的 API，也没有“同 ClassId 的 SDK CType/builtin自动映射到 Source CType/provider builtin”的规则。历史 R39 文档允许的 SelectedSdkCore 是本仓明确请求的输出产品设计，不能写成 native 原样实现或固定源码已经认证某份 SDK/Source 覆盖。

### 可接受的本仓产品语义边界（有条件，非本轮已批准的实例）

允许定义 preparation 基于**显式选定的真实 SDK 来源**构造本次输出定义投影，保留库原对象/flags/phase不改；输出 identity 独立于原 IMPORTED 引用 identity。该设计必须满足下面可审的 construction proof，才可给特定 use发 Current，普通 IMPORTED use仍保持原外部键。这里的许可来自当前任务所要求的完整产品合同；固定官方提供其保存/身份边界依据，不直接提供这份投影证明。

| 需要证明的事项 | 足够证据应包含什么 | 本轮状态 |
| --- | --- | --- |
| SDK 来源唯一且真实选定 | 原 loaded source对象、实际字节/发行标识、binder/domain/publication身份；原canonical seed来自其实际 provider。hash/path只辅助核对，不能替代对象身份 | 读到资源入口和现有 API；未请求或加载本轮实际 selection |
| Object/Any完整定义 | 原 d/exportId/ASTKind、全部按政策需保存的成员、constructor/F/TP/owner/header/type/annotation/FILE；必要源正文独立availability | 官方查找/保存机制已证；实际selected内容待 proof，不能造 shell |
| 输出拥有闭包 | 从已选定义的真实 owning header/selected内容发现；d/F/P/t/e/v各域分别认原身份；borrowed inventory不扩大为definitions | 现有selection能力已读，生产产品未接 |
| Source Box/CType保持 | 原source对象、symbol、source/header/FILE/初始化事实与本次定义identity；不得拿SDK header/default/body拼到Source CType | 用户与原输入明确要求；未改 |
| SDK CType覆盖 | 只有确实 required的原SDK CType/use，才需要完整input/output declaration、owner/成员/TP/类型和引用投影proof；同名/同ClassId/空interface不是证据 | 无通用官方覆盖依据；未批准具体覆盖 |
| SDK builtin覆盖 | 原snapshot d/kind/TP owning/type-use → 唯一原provider builtin/其T；形态与真实bound对应；不复制SDK body/attrs替代Source根 | 五种construction已证；具体SDK→provider proof未建立 |
| 每个Current引用 | 原owner/context/slot/ordinal、原FullId/target/binder身份 → 当前实际已选definition与新d回填；包括Box父、CType父、SDK inherited、alias/TP/default/annotation/initializer/保存refs | official分派边界已证；本仓新use投影未接 |
| 同Cone不同投影 | 原use identity保持到冻结shape/type memo，不能把普通Imported use因另一边Current而全局覆盖 | native指针memo已证；本仓新memo proof待实现 |
| 正文与政策 | 原F有无、body0/非零、未选/完成root、本次save decision分别可审；需要内容就向真实owner主动完成 | 官方必要性已证；实际selected槽待 proof |
| 最终闭包与emptyImports | 每条必要边真实绑定；可能还需要Object/Any之外的core定义，不能猜只有这两根就闭合；真正外包依赖按事实处理 | 没有本轮真实closure/输出，对原断言不作已满足声明 |

如果所选 SDK 的必要闭包并不引用 SDK CType或SDK builtin，不应从全包 inventory人为引入覆盖工作。若确实引用，不能删SDK对应定义后残留其owner/TP/t/default/引用，也不能把已bound Source CType/provider builtin当作另一个SDK owning声明的fresh copy destination。任何“不需要proof，因为名字一样”的覆盖都不获本报告许可。

### 下一真实验证所需证据（本轮未执行）

1. preparation在原直接produce与正式caller都交付同一不可变当前definition产品；记录所选原来源及原Source/builtin输入未漂移，主动completion在freeze之前发生。
2. 为每个Current保存use输出可追踪的原site→definition identity→新d；对同target普通Imported use验证仍External，原SDK raw index不当成新输出编号。
3. 检查实际所选Object/Any及必要其他Core根的header/owned成员/F/TP/FILE和type闭包，再按原const/inline/default/common/partial/宏/选项做明确内容决策，body nonzero未加载不得编码为absence。
4. 按真实必要边核Source CType/provider builtin覆盖；无同ClassId捷径，不改原Box/CType/五builtin/CPointer→Source CType和emptyImports断言。
5. 独立验证原R41完整输出与负来源/错binder/错domain/借用库存/类型memo/所需未完成body拒绝；保留原历史失败。本轮只提交源码考证，不新增通过计数，不关闭Core或原70/P0–P10余额。
