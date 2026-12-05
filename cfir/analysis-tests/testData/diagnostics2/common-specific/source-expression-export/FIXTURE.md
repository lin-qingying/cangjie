# SOURCE expression export：v1.1.3 正文 fixture

本目录原有四个 `.cj` 文件分别构成一个包，均为合法正例，期望无错误、无警告。接口成员有正文时具有原生 DEFAULT 语义，因此这些正文实际满足 SOURCE 导出选择条件。没有伪造 `SOURCE` 注解、测试指令或私有 encoding。主线程负责接入 harness；本次没有运行本仓解析器、测试或 Gradle，也没有据其输出制定期望。

## 后续独立 regression fixture

`nothingTypeOperations.cj` 是后续新增的窄回归输入，不属于上面四个已由固定 v1.1.3 SDK 编译并解码的 golden 输入，也不扩写它们的 SDK 证据。它使用 open class selector 覆盖 `is Nothing` 和 `as Nothing`。期望的 `needRuntimeTypeCheck=false` 由本地官方源码 checkout `/workspace/cangjie_compiler` 的 `TypeCheckUtil.cpp::IsNeedRuntimeCheck` 明确规定；该 checkout HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 不是被冻结的 v1.1.3 commit，因此不把此检查冒称为固定 revision 复核。本文仓库侧的 PSI/LightTree 断言验证 SOURCE Match、`Option<Nothing>`、Some/None 和 TypePattern flags。该新输入的本地通过证据记在 `docs/cjmp-post-pr17-progress-20261202.md`，不声称由 v1.1.3 SDK 单独编译。

`inclusiveForIn.cj` 是另一份独立的当前源码回归输入，不属于四个 frozen v1.1.3 golden。它专门固定 `for (index in 1..=3)` 的 closed integer unit-step 路径：本地官方 checkout `/workspace/cangjie_compiler` 的 `src/Sema/Desugar/AfterTypeCheck/ForInExpr.cpp::IsClosedRangeOne` 与 `ReArrangeForInExpr`（位于 `CANGJIE_CODEGEN_CJNATIVE_BACKEND` 路径）对该形态直接返回，不走 `ReArrangeForInRangeExpr`/desugar lowering；SOURCE `ForIn` 因而应保持 `DIRECT`，iterable 是原生 inclusive Range call，不能制造 iter/stop 变量或 while 图。Range call 的 `start/end/step/hasStart/hasStop/isClosed` 六个实参顺序由同一 checkout 的 `src/Sema/Desugar/AfterTypeCheck/RangeExpr.cpp::CreateRangeExprArgs` 确认。该官方 checkout 的 HEAD 为 `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`，不是 frozen v1.1.3 commit。仓库断言使用 PSI 与 LightTree 验证实际 normal BODY 产品和 SOURCE graph；本地 harness language version 1.1.3 不代表该 fixture 经官方 SDK 独立编译。

`openRangeSlices.cj` 覆盖数组切片中省略起点或终点的 Range。仓库 raw CFIR 将缺失端点暂存为诊断原因为 `Missing range start/end` 的 `CfirErrorExpression`；官方 `CreateRangeExprArgs` 则要求缺失起点输出 `0`、缺失终点输出 `Int64.MAX_VALUE`，并分别把 `hasStart/hasStop` 置为 `false`。该测试锁定两种方向与原生六参数顺序，使用 PSI 与 LightTree 正常前端产品。官方源码 checkout 为 `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`；不是 frozen v1.1.3 revision，本仓 harness 也不等于官方 SDK 编译。

`descendingRangeForIn.cj` 是独立当前源码回归 fixture（SHA-256 `059f62b0391bb48febfba6f19b969ebaf9548a6ba92aeacc59574a00fcf0668d`），覆盖 `for (index in 3..0 : -1)`。本地官方源码 checkout `/workspace/cangjie_compiler` 的 `ForInExpr.cpp::IsStepOne` 接受常量步长 `±1`，`ReArrangeForInRangeExpr` 按负步长输出降序比较并保留 step 更新表达式；仓库 PSI/LightTree canonical graph 断言因此要求 RANGE iter/stop/update、`index > stop`，并检查保留步长表达式的值与 Int64 类型。该 checkout HEAD 为 `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`，不是 frozen v1.1.3 revision；本段不声称该新增 fixture 经官方 SDK 独立编译。

`spawn.cj` 是当前 SOURCE Spawn 回归输入（SHA-256 `bcd5a6326624b2e56e5b0998eecd8f9b9d0a9c66938f3445cd5ae18538d38d1a`），覆盖两个无显式 scheduler 的多语句 task block、task 内可变局部，以及明确的 task `return`。Spawn 位于一个外层 lambda 中，以便断言 task-local `var` 不会错误计入外层 lambda 的 capture kind。PSI 与 LightTree 断言要求每个 task block 以有独立 callable owner 的 Lambda 放入 `Future(task)` initializer 一次；两个 Spawn 本身都只引用 future，断言中没有 scheduler operand；task `return` 的 SOURCE target 指向该 Future 对应的 task callable。协议依据本地官方源码 checkout `/workspace/cangjie_compiler` HEAD `41b22350b8eb5b0c8244704f906b7b8d3096eb9c`：`src/Sema/Desugar/AfterTypeCheck/SpawnExpr.cpp::DesugarSpawnExpr` 将 task 移入 `Future(task)` 的 `futureObj`，显式 scheduler 可降为 `getSchedulerHandle()` 调用；`src/Modules/ASTSerialization/ExprWriter.cpp::SaveExpression(SpawnExpr)` 将 `futureObj` 写为 SpawnInfo 的 Future FullId，scheduler 是唯一可选 operand。已有 `cfir/analysis-tests/testData/llt/concurrency/spawn5.cj` 与 `REPAIR_LOG.md` 中的 `spawn5` 记录确认 task 内 `return` 产出 Future 值，不能指向外层函数。该无显式 scheduler fixture 不覆盖句柄调用；此前 `MainThreadContext` fixture 在 SOURCE harness 中触发类型不匹配，后续恢复的显式分支见下段。HEAD 不是 frozen v1.1.3 revision；该 fixture 的仓库 harness 通过不等于官方 SDK 独立编译。

`spawnScheduled.cj` 是独立的显式 scheduler SOURCE 回归输入（SHA-256 `5ab593bd2d938703074c81b757432349beae8fcfad3a5d6cd846e78100cc4c0d`，UTF-8 无 BOM、LF、末尾换行）。2026-12-03 读取官方源码 `D:/code/intellij/cangjie/external/cangjie_compiler` 的工作区文件，HEAD 为 `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`，并对照固定 v1.1.3 commit `14276740ffec1262b81b6b5236b1d840af270b37` 的相同文件：`src/Sema/TypeCheckExpr/SpawnExpr.cpp::CheckSpawnArgValid` 要求参数是 `std.core.ThreadContext` 子类型，且成员查找得到唯一的 `getSchedulerHandle(): CPointer<Unit>`；`src/Sema/Desugar/AfterTypeCheck/SpawnExpr.cpp::DesugarSpawnArgExpr` 将原参数降为真实成员 target 的零参 `CALL_DECLARED_FUNCTION`，结果为 `CPointer<Unit>`。同文件 `DesugarSpawnExpr` 将 task 移入真实 `std.core.Future` 唯一构造函数的单个 FuncArg，实例化类型取 task 的返回类型，本例为 `Unit`。

fixture 的包与类必须保持 `ohos.base.MainThreadContext`：两个官方版本的 `src/Sema/TypeCheckClassLike.cpp::CheckThreadContextInheritance` 明确按包与名称共同命中白名单，并禁止该类带 `open`。正文形态与已有 `cfir/analysis-tests/testData/llt/concurrency/spawn9.cj` 一致，类实现 `end(): Unit`、`hasEnded(): Bool` 和 `getSchedulerHandle(): CPointer<Unit>`，接口 `ScheduledSpawnGraph.submit(seed: Int64): Future<Unit>` 以 `spawn(MainThreadContext()) { println(seed) }` 为结果。文档 MCP `libs_std_core_package_interfaces_interface_ThreadContext_74` 只说明平台提供的上下文可传给 spawn，不允许一般用户自行实现接口；本 fixture 不扩大此白名单或验证实际平台调度行为。

`spawnUsesNativeSchedulerArgument` 在 PSI 与 LightTree 共用 harness 中接入 `SCHEDULED_SPAWN`，`spawnWithScheduler` 断言零参 DECLARED call、`CPointer<Unit>`、Member 的原 receiver 身份与真实 `getSchedulerHandle` 声明 target、真实 Future 构造绑定与 Unit 泛型实参，以及唯一 task Lambda 的原 body、`submit` 词法外层和 `seed` 引用身份。复用 `assertAppliedCall`：它先验证返回类型及正式参数数目，零参函数的实参循环自然为空，不需要跳过 call 检查。此次仅恢复 fixture、断言及证据说明，检查了实际文件字节和 digest；没有执行官方 cjc、仓库测试或 Gradle，checker 修复及 harness 运行由主线程完成。它不属于四个已编译、已解码的 frozen v1.1.3 golden，也不证明 CJO 写出、跨包消费或运行时 scheduler 正确。

`stringForIn.cj` 是 String ForIn 的独立 SOURCE regression fixture（SHA-256 `c62ce25ee784d582062e28ee46af502026d1282691ef45372d7066cb3bd961ec`）。冻结的 v1.1.3 native 源码与当前官方源码 checkout `41b22350b8eb5b0c8244704f906b7b8d3096eb9c` 的 `src/Sema/Desugar/AfterTypeCheck/ForInExpr.cpp` 具有相同 lowering：String 的 `ForInKind::STRING` iterable block 按 `iter`, `tmp`, `end` 排列；`iter` 是可变 Int64 `0`，`tmp` 只接收一次原 iterable，`end` 调用 String 的 `size` getter，简单 VarPattern 从 `tmp[iter]` 取值。普通 String ForIn 按 UTF-8 Byte 迭代；`runes()` 才是 Rune 迭代。源码审查对照的冻结版位置为 `ForInExpr.cpp:480–538, 893–917`，当前版为 `:510–570, 941–965`；两个版本都只改写 iterable，并保留外层 pattern、guard、body 和 loop-jump 关系。`size` getter 的 SOURCE Member 引用名按 native `CreateMemberAccess(getter)` wire field 记录为 `get`，Reference target 仍是 `String.size` 的 getter declaration；依据当前 HEAD `AST/Create.cpp:502`, `Parse/ParseDecl.cpp:404–406`, `Modules/ASTSerialization/ExprWriter.cpp:141`，encoder 会原样保存该 field。当前 HEAD 的 `StructInheritanceChecker.cpp:1033–1073` 禁止 extend 声明与本体同签名的 `[](Int64)`；native 对合成的 `tmp[iter]` 仍走普通 `SynthesizeWithoutRecover`。SOURCE 此窄实现直接引用 `String` 本体唯一的 `[](Int64)`；它没有实现一般重载解析器，其他可应用的不同签名 overload 场景仍未核验。该 checkout 没有冻结 commit 对象可供本地直接读取，扩展冲突规则及 getter field 名只对当前 HEAD 有本地源码证据，版本对照由独立只读语义审查报告；本 fixture 没有经 v1.1.3 SDK 单独编译。仓库 PSI/LightTree 用例锁定 `STRING` kind、三声明顺序、`get` getter field/真实声明 target、`[]` 实参绑定与原始 body；它是窄 canonicalization 证据，不关闭完整 S3 或任何 70 项。

## 官方证据身份与核验边界

核验日期：2026-11-14。已先读取 `kotlin-cangjie-frontend-parity/SKILL.md`。本角色只准备语言语义 fixture；没有宣称生产实现通过 KotlinParityGatekeeper。只读查看 Kotlin `compiler/testData/writeFlags/jvm8/defaults/all-compatibility/defaultImplementations.kt` 的接口正文 fixture 形态，不移植其 JVM DefaultImpls、默认实参或字节码语义。

- SDK：`C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie/bin/cjc.exe`。
- 实际版本输出：`Cangjie Compiler: 1.1.3 (cjnative)`，`Target: x86_64-w64-mingw32`。
- SDK 可执行文件 SHA-256：`dfebed3139afe00ee642f75322ab82d1d97651a5e9f10ebf4f6d86abac061257`。
- 官方源码只读目录：`D:/code/intellij/cangjie/external/cangjie_compiler`。当前 checkout 是 1.3 开发版本，本次所有协议判断读取 `git show v1.1.3:<path>`，固定 commit `14276740ffec1262b81b6b5236b1d840af270b37`。
- 解码工具：本工作树 `flatbuffers-gen/build/flatc/flatc.exe`，实际版本 `25.2.10`，SHA-256 `1688ff18cb5368133cbdf1e100d6992c33eb64733cdfdddec122cff447df811a`。
- 解码 schema：从该官方 commit 的 `schema/ModuleFormat.fbs` 经 apply_patch 保存到 `build/source-expression-export-v113/schema/ModuleFormat.fbs`；保存文件 SHA-256 `86153fd08c4c0de6e1c913378a36c93a6f9fd349fa9823f232cb645c5168ee75`。它的标识是 `CJOF`，不是 CHIR 的 `PackageFormat.fbs`，也不是本仓当前 ModuleFormat 的未经核对副本。
- 文档 MCP 已读取：`manual_source_zh_cn_interface`、`manual_source_zh_cn_handle`、`manual_source_zh_cn_typecast`、`manual_source_zh_cn_expression_break_与_continue_表达式_12`；lambda 语法另由 `manual_source_zh_cn_lambda` 搜索结果核对。这些文档描述语言规则，固定 v113 的 SDK 与源码决定本批具体图。

四个最终源文件均已实际编译为静态库，退出码全部为 0，stdout/stderr 全部为空；四个 CJO 均由上述 flatc 解码成功，`version="1.1.3"`、`cjoVersion={0,1,0}`。总计五次源码编译：首次 declarationsCalls 因 lambda 间接捕获可变变量而失败，修正该真实语义问题后只复编译此文件。其余三文件各一次；没有扩大 SDK 矩阵。

证据根目录为 `C:/Users/lin17/.codex/worktrees/cjmp-framework-implementation/cangjie/build/source-expression-export-v113/`。表中的相对位置均以此为根；`.a`、CJO、解码 JSON、stdout.log、stderr.log 及各阶段官方 AST 均在相应目录。AST 是官方编译产物，本次图判断主要核对 CJO JSON，没有做完整 AST 文本逐节点比较。

| 源文件 | 最终证据子目录 | CJO / JSON 文件名（只差扩展名） | allDecls / allExprs |
| --- | --- | --- | --- |
| declarationsCalls.cj | declarationsCalls/final | source_declarations_calls | 20 / 32 |
| controlFlow.cj | controlFlow | source_control_flow | 10 / 73 |
| operatorsConversions.cj | operatorsConversions | source_operators_conversions | 22 / 93 |
| exceptionsResources.cj | exceptionsResources | source_exceptions_resources | 29 / 163 |

| 文件 | 最终源 SHA-256 | CJO SHA-256 |
| --- | --- | --- |
| declarationsCalls.cj | bf8f88e2398ba1f562f848ab0814f68cef90c7803b96c3b1bc6394d145ad9002 | 0b574839813a640f3a330128624d59d529c49090b972dfb227ac2fb84eb089a6 |
| controlFlow.cj | 1d83b1b49f11f98adcb5c5a9e025dc1993ae396436633983624b5960c811930d | e872f6eae620aa79716898e64e121232ef38a2862cacf8a337e35f63e6b2d2f4 |
| operatorsConversions.cj | 5b237eb7082ec4d061f9cff7c341dfc8c39ee0af81018db489f0d5be0d2acb98 | af44dd5dc2007e24590d3e78a7346fbaf65d92643f5929f2860377453ab168da |
| exceptionsResources.cj | 4a017a550e5cd25d828c2750872bf2c1053746bd5e064a0252f7de4cc49d4858 | f4d9de7867e2fd41e366c0293ba83842f3947f29805729fb22c8087f7099aa3c |

## 图的共同约束

官方依据：v113 `include/cangjie/AST/Utils.h:174–195` 的 `IsDefaultImplementation/CanBeSrcExported`，`src/Modules/ASTSerialization/ASTWriter.cpp:1256–1293` 的 `SaveFuncBody`，以及 `src/Modules/ASTSerialization/ExprWriter.cpp` 的各节点 writer。导出选择仍要求真实 exportContent/exportFuncBody 阶段、正确类型和有效正文；不能因为某个函数有源码就导出所有函数正文。

所有索引都是对应表的 1-based ID，0 表示缺失。下文数字是本次固定产物的定位证据，不作为跨运行稳定 ID；harness 应按包、声明、节点和边对应关系比较，保留同一声明及表达式的共享身份。

- 从被选择函数的 `FuncInfo.funcBody.body` 进入 `Block`。Block.operands 混合声明与表达式 ID，必须用 BlockInfo.isExpr 的逐项标签区分表；其最后一个布尔值是 unsafe 标记，长度必须比 operands 多 1，不能当成额外子节点。
- 声明中的 initializer、函数和 lambda 的 FuncBody、pattern 子树和引用 FullId 都是图边。不能只递归 Expr.operands，也不能将 VarPattern.exprs 中的声明 ID 当成表达式 ID。
- `CallExpr.operands` 按 baseFunc、实参 wrapper 排列。v113 的 `SaveFuncArg` 没有设置 kind：本批实际 wrapper 是 `kind=InvalidExpr + info_type=FuncArgInfo`，每个显式实参 wrapper 含一个表达式 operand，`withInout=false,isDefaultVal=false`。这个有协议的 wrapper 不能被删掉，也不能发明 ExprKind_FuncArg；其他无协议的 InvalidExpr 不能因此获准。
- `MemberAccess.operands=[receiver]`，ReferenceInfo 包含被解析的函数/成员身份、instTys 和 matchedParentTy。当前包 FullId 的 pkgId 为 -2；0 不是当前包编号。
- `GetRealExpr` 跟随 desugarExpr，并去除 ParenExpr 包装。不能要求每一个表面语法都保留同名 SOURCE ExprKind；官方生成节点的源码行列可能为 0，不能用人工位置代替官方证据。

## declarationsCalls.cj：局部声明、引用、receiver、lambda 与返回

`evaluate` 将普通 private 函数作为函数值存入 `step`，声明可变局部量及局部函数，将调用局部函数的 lambda 存入 `transform`，再赋值并通过 receiver 调用成员。lambda 经 nested 只捕获不可变参数 input；可变 local 不进入捕获链。`implicitValue` 最后一个表达式产生返回值，`explicitUnit` 的裸 return 返回 Unit。

实际 SDK 图：evaluate 的 Decl#1.body=Expr#1，Block.operands=`[5,7,8,10,11,17]`，isExpr=`[false,false,false,false,true,true,false]`。Decl#5 step.initializer=Expr#2，RefExpr("privateStep").target=`{pkgId:-2,index:6}`；Decl#7 local.initializer=Expr#3；Decl#8 是 nested；Decl#10 transform.initializer=Expr#4 LambdaExpr，其 FuncBody.body=Expr#5。Decl#6 privateStep 的签名和返回类型存在而 body=0；本产物 nested.body=0、SourceReceiver.add.body=0，不能据源码存在发明它们的非零正文，也不把本例推广成所有局部函数正文必须为 0。

evaluate 的 ReturnExpr#17 → CallExpr#18 → MemberAccess#19 → receiver RefExpr#20，成员目标是 Decl#12 add。实参 wrapper Expr#21 → transform 调用 Expr#22，保留内层调用与 local 的声明引用。函数值调用在本次官方产物的 callKind 为 CallStructCreation，不能凭名称改写成 CallFunctionPtr。

implicitValue 的 Decl#13.body=Expr#26，Block 内先是 copy 声明，再是 SDK 生成的 ReturnExpr#28 → RefExpr#29(copy)。explicitUnit 的 Decl#16.body=Expr#30 → ReturnExpr#31 → Unit literal Expr#32。源码的 implicit/explicit 区别不能用于丢弃其最终 ReturnExpr。

原始失败证据保留于 `declarationsCalls/stderr.log`：`sema_func_capture_var_cannot_assign`，源位置 22:43，消息为 `lambda captured a mutable variable transitively, lambda cannot be assigned to a variable`。该日志属于修改前源码，不属于最终文件的诊断期望。

## controlFlow.cj：分支、三类循环与循环身份

walk 的 while 每轮先递增 index，跳过 2，超过 4 时退出；do-while 至少执行一次；for-in 遍历半开 Int64 区间 `0..limit`，在 1 时 continue，达到 3 时 break。choose 的最后一个 if/else 的两个分支均为 Int64，因此整个函数返回 Int64。所有 break/continue 均处于对应循环正文内，具备 Nothing 语义。

实际 SDK 图：walk Decl#1.body=Expr#1，choose Decl#8.body=Expr#66。WhileExpr#4.operands=`[5,8]`（condition, body）；DoWhileExpr#27.operands=`[28,32]`（body, condition）；ForInExpr#35.operands=`[37,0,46]`（inExpression, absent guard, body），ForInInfo.forInKind=Range、pattern=VarPattern，模式绑定必须指向 element 声明。区间及其生成节点按官方展开图读取，不发明 RangeExpr writer。

JumpExpr#17/#23 的 mapExpr 都为 WhileExpr#4；#52/#63 的 mapExpr 都为 ForInExpr#35。前者 isBreak=false，后者 isBreak=true。该字段复用为 refLoop，是回边；不能复制成不同循环身份，也不能作为普通树无限递归。没有 else 的 IfExpr 必须保留第 3 个 operand=0；有 else 的分支都必须存在。

本 SDK 把源码 index++ 导出为 AssignExpr#9，op=AddAssign、isCompound=true；不是 IncOrDecExpr。其余 +=/-= 同样保留 AssignInfo 的复合赋值信息。不能仅为覆盖 IncOrDec schema 而改造这个实际结果。

## operatorsConversions.cj：内建运算、tuple、数组、match 与转换

calculate 使用 Int64 一元负号、Bool 逻辑非、普通赋值、复合赋值、tuple 及其固定索引、数组字面量与数组读写；`Int32(...)` 和 `Int64(...)` 是语言支持的显式数值转换。整数运算及窄化可能在运行时溢出，这不使合法源文件成为负例；本次不执行函数。

实际 SDK 图：calculate Decl#1.body=Expr#1。AssignExpr#3 是 op=Assign、isCompound=false；#7 是 AddAssign、true。UnaryExpr#5.op=Subtract，#12.op=Not；保留 BinaryExpr 的左右 operand 顺序。ArrayLit 存在并携带真实 initFunc 身份。tuple 读取 SubscriptExpr#15/#35 的 isTupleAccess=true。Array<Int64> 的读写已展开为调用，不能要求这些操作也变成 tuple SubscriptExpr。TypeConvExpr#34/#40 各含一个 operand，目标类型由 Expr.type 表示，不虚构额外 cast info。

inspect Decl#8.body=Expr#47，结果是 `(Bool,Option<ConversionLeaf>)`。`is` 展开为 MatchExpr#50.operands=`[51,52,55]`，成功 type-pattern 分支返回 true，wildcard 分支返回 false；`as` 展开为 MatchExpr#58.operands=`[59,60,66]`，成功绑定分支调用 Some，失败分支为 None。两者 matchMode=true。这一规则由官方 `src/Sema/Desugar/AfterTypeCheck/IsExpr.cpp` 和 `AsExpr.cpp` 的变换及实际 CJO 共同确认，不使用假 IsExpr/AsExpr encoding。

select Decl#13.body=Expr#69：`let (left,right)=pair` 在 CJO 中是 Decl#15 VarWithPatternDecl，irrefutablePattern=TuplePattern，其中两个 VarPattern.exprs 分别引用 Decl#16/#17；initializer=Expr#70。此声明不是 LetPatternDestructor 表达式。后接 MatchExpr#72，包含 selector 和两个 MatchCase，case 的 guard=0 占位及模式、正文都须保留。predicate Decl#18.body=Expr#81，MatchExpr#83.matchMode=false、operands=`[84,90]`，为两个 MatchCaseOther，没有 selector。源码 `_` 的最终图还出现 WildcardExpr，不能套用有 selector 的 MatchCase 布局。

## exceptionsResources.cj：catch/finally、资源声明与展开图

SourceResource 实现真实 std.core.Resource 的 isClosed/close 契约，read 返回 7；无外部 I/O。recover 抛出可被 catch 捕获的 Exception，finally 在正常路径和异常路径均执行。withoutFinally 是合法 try/catch 值表达式，两分支分别返回 4、5。withResources 顺序创建 first、second，资源退出顺序为 second、first；catch 处理正文或资源操作产生的 Exception，finally 不改变资源表达式的 Unit 类型。语言规则由 handle 文档及官方 `src/Sema/Desugar/AfterTypeCheck/TryExpr.cpp` 核对。

实际 SDK 图：recover Decl#1.body=Expr#1，其 TryExpr#3.operands=`[4,17,22]`（try, catch, finally），catch pattern 为 ExceptTypePattern，内层 VarPattern 绑定 error 声明。withResources Decl#5.body=Expr#28，外层 TryExpr#30.operands=`[31,146,151]`；正文内部还有完整的异常保存、重新抛出、isClosed/close 调用、生成 MatchExpr 和嵌套 TryExpr。资源 first=Decl#9、second=Decl#13 均保留初始化器（Expr#33/#38）和真实构造函数引用。

官方 AfterTypeCheck 将 resourceSpec 移入局部 Block，并清空 resourceSpec、设置 desugarExpr；因此本批七个 TryExpr 的 TryInfo.resources **实际均为空**。资源语义由展开图中的声明和调用承担。不能为使表面语法与 schema 对称而往 TryInfo.resources 人工填入两个 FullId。本例已经核验资源语法与其完整展开；非空 TryInfo.resources 的直接 SOURCE 写出尚未获得本批 SDK 见证。

withoutFinally Decl#26.body=Expr#157，TryExpr#159.operands=`[160,162,0]`，最后的 0 不能删除。ThrowExpr 必须保留抛出值的单 operand；catch 模式中的声明与正文引用必须共享身份。SourceResource 的 init/read/isClosed/close 在本产物均 body=0，本例不要求通过 SOURCE 导出其普通方法正文。

## 主线程接入与尚未核验

以上是实际 SDK 已核验的源码与图，不是已接通的自动测试。主线程接 harness 时应保持四个源文件为原生合法正例，并对完整正文、类型表、声明表、引用、模式、占位和循环回边制定断言；不得为了本仓当前实现通过而删节点、放宽诊断期望或跳过不支持的子图。证据中的固定 ID 只供定位，必须在同一次导出的对应表内解释。

本批没有独立构造 const/frozen 正文，也没有默认实参 helper 的独立 clone/rebind 或跨包消费运行测试。本批 SDK 未观察到 PrimitiveTypeExpr、IncOrDecExpr、ArrayExpr、PointerExpr、PerformExpr、SpawnExpr、LetPatternDestructor 的 SOURCE 正文节点；它们的 writer 支持应沿 Authority 给出的源码协议实现，不把上述语法的展开结果改成这些节点。MatchCase/MatchCaseOther 和 FuncArgInfo wrapper 已实际观察到。没有为 IfAvailable、Resume 或 autodiff 的 schema-only 项增加任何 encoding 或 fixture。

后续复核可直接读取本目录源文件，无需生成临时源码。等价的实际编译参数为 `cjc <绝对源路径> --output-type=staticlib --output-dir <build下该例目录> -o <例名>.a --dump-ast --diagnostic-format=json`，先执行该固定 SDK 的 envsetup.ps1，工作目录设为同一输出目录。实际解码参数为 `flatc --json --strict-json --defaults-json -o <该例目录> <证据schema绝对路径> -- <CJO绝对路径>`。flatc 对官方 camelCase 字段产生的命名风格 warning 不来自源码编译诊断，不应修改官方 schema。

## S3 compoundAssignments.cj：普通与复合赋值、单次求值 fixture

`compoundAssignments.cj` 于 2026-12-03 按 authority 确认的普通 DEFAULT 目标及官方 grammar、lowering 准备为正例输入，SHA-256 为 `cb945fc90a0eb7ada3bd3d6805fcc426097227ea124c120cb20bd57ba81f259c`，文件为 UTF-8 无 BOM、LF、末尾换行。包名为 `source_compound_assignments`，唯一的 sameInterface owner 名为 `CompoundAssignments`，声明为 `public interface CompoundAssignments`，包含 13 个有完整正文的普通 `func`。原有 12 个方法均保留，新增 `propertyAssignment(state, delta)` 验收普通属性写入。harness 统一指定语言 1.1.3、NONE 模式与 FRONTEND 阶段，fixture 不重复声明这些指令。接口成员天然 public，不额外添加访问修饰符；有正文的非 abstract 成员提供原生 ordinary DEFAULT 实现。

该 case 在 PSI/LightTree 共用断言类中验收 13 个 ordinary DEFAULT 方法；普通属性赋值与复合属性赋值共用正式 setter 目标、实参绑定和 Unit 结果，并单独要求普通写入没有 getter 调用。2026-12-03 实现提交 `41a42a35df43cdb540785b4c17a05df1a0049753` 的统一验证共 148 passed、0 failures/errors、27 条件 skips，包含本 fixture 双 parser 与原控制流/运算符回归；详见 `validation/cjmp-resume-20261203/s3-compound/README.md`。TestGenerated 由生成任务更新，没有手工修改。本 fixture 未由官方 cjc 编译，也没有正式 CJO/解码消费证明；不属于前文四个 frozen v1.1.3 编译 golden。

官方 authority 为只读目录 `D:/code/intellij/cangjie/external/cangjie_compiler` 的 HEAD `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`，同时读取 `git show v1.1.3:<path>`，冻结 commit 为 `14276740ffec1262b81b6b5236b1d840af270b37`。文档 MCP 已读取 `manual_source_zh_cn_basic_operators`、`manual_source_zh_cn_operator_overloading`、`manual_source_zh_cn_prop`、`manual_source_zh_cn_interface`、`manual_source_zh_cn_define_struct`。文档规定 postfix `++/--` 只接受可赋值整数，表达式类型为 Unit；没有合法 prefix `++/--` 或用户自定义 `++` 重载。下标 setter 的真实签名是 `[](index: Int64, value!: Int64): Unit`，属性使用 `public mut prop`、`get()`、`set(value)`。本仓只读核对 `psi/src/org/cangnova/cangjie/parsing/CangJieParsing.kt::parseFunction/parsePropertyGet/parsePropertySet` 与 `CangJieExpressionParsing.kt::parsePrefixExpression/parsePostfixExpression` 的 grammar 接受形态，没有用本仓语义实现或测试结果制定期望。

本段的 SOURCE 预期来自以下官方源码，均读取当前工作区与冻结 v1.1.3 对应路径：

- `src/Parse/ParseDecl.cpp::SetDefaultFunc`：普通接口的非 abstract 成员正文产生原生 `DEFAULT`；本 fixture 使用 authority 确认的 ordinary DEFAULT 选择路径。`include/cangjie/AST/Utils.h::IsDefaultImplementation/CanBeSrcExported` 与 `src/Modules/ASTSerialization/ASTWriter.cpp::SaveFuncBody` 决定真实 SOURCE 选择，仍须满足 exportContent/exportFuncBody 和有效正文条件。
- `src/Sema/TypeCheckExpr/AssignExpr.cpp::InferAssignExprCheckCaseOverloading` 与 `src/Sema/BuiltInOperatorUtil.cpp::IsBuiltinBinaryExpr`：内建数值运算恢复为原 compound AssignExpr；Int64 与 Float64 均属内建算术类型，`%` 仅支持整数。String 与用户 Counter 的 `+` 成功时保留重载 lowering。
- `src/Sema/Desugar/DesugarInTypeCheck.cpp::DesugarOperatorOverloadExpr(AssignExpr&)`：重载 compound 产生普通 `ASSIGN`，新 AssignExpr 的 `isCompound=false`，右侧是真实二元 operator call；左值和 operator receiver 通过 `mapExpr` 对应同一左值。
- `src/Sema/Desugar/DesugarBeforeTypeCheck.cpp::DesugarIncOrDecExpr`：postfix 展开为 `+= 1` 或 `-= 1`；`src/Sema/Desugar/AfterTypeCheck.cpp::GetFuncArgsForDesugaredPropDecl/TrySetMappedExprForProp` 生成 property getter 与运算实参，并把非数值属性的 mapped 关系迁移到 receiver。setter 路径在 v1.1.3 为 `DesugarSetForPropDecl`，当前版本拆分普通与 compound 写入；最终调用真实 setter，结果 Unit。普通 `property = delta` 直接把 delta 作为 setter 唯一实参，不调用 getter，不携带 compound 的 SIDE_EFFECT 标志。
- `src/Sema/TypeCheckExpr/SubscriptExpr.cpp::ChkSubscriptExpr` 与 `src/Sema/Desugar/DesugarInTypeCheck.cpp::DesugarSubscriptOverloadExpr/CreateArgumentForCompoundAssignOverload`：Array 和自定义下标通过真实 `[]` getter/setter 调用处理；setter 实参中的 getter receiver/index 克隆通过 `mapExpr` 指回 setter 对应 receiver/index，不能重复求值。
- `src/Modules/ASTSerialization/ExprWriter.cpp::GetRealExpr/SaveBasicNodeInfo/SaveExpression(AssignExpr)`：跟随 desugarExpr，写入真实 mapExpr ID、AssignInfo.isCompound/op 和左右 operand；不能把展开后的节点改回表面语法的 IncOrDecExpr 或 compound。FuncArgInfo wrapper、callee/实参绑定、类型和声明 target 应按原生协议保留。

以下列出各方法的核心操作子图，外层局部声明与 return 仍须完整导出；表中 `get/set/+` 表示真实解析的声明 target，并非人为添加的 helper。没有固定 Expr/Decl ID，图身份和 mapped 关系须由同一次产品核验。

| ordinary DEFAULT method | 源码操作与预期 SOURCE 结构 |
| --- | --- |
| `numericInt(seed)` | 一个可变 Int64 局部；`+= 2`、`-= 1`、`*= 3`、`/= 2`、`%= 5` 共五个 `AssignExpr(isCompound=true)`，分别保持对应 compound op，操作表达式均为 Unit；return 引用同一局部声明。 |
| `numericFloat(seed)` | 一个可变 Float64 局部；`+= 2.0`、`-= 1.0`、`*= 3.0`、`/= 2.0` 共四个 `AssignExpr(isCompound=true)`，数值 operand 保持 Float64，操作表达式均为 Unit；不加入非法 Float64 `%=`。 |
| `integerPostfix(seed)` | Int64 局部的 `value++/value--` 分别展开为 compound ADD_ASSIGN/SUB_ASSIGN，右 operand 为 Int64 `1`，结果为 Unit；return 读取局部值，不读取自增表达式的旧值或新值。 |
| `stringVariable(seed, suffix)` | `value += suffix` 输出 `AssignExpr(op=ASSIGN,isCompound=false)`，右侧是 `String.+(suffix)` 的真实 operator call，返回 String；assignment 与 operator receiver 引用同一 `value` 声明。 |
| `counterVariable(seed, delta)` | 与 String 同样输出普通 ASSIGN/false，右侧 call target 唯一绑定本文件的 `Counter.+(other: Counter): Counter`，delta 实参绑定 other；无 `plusAssign`、`++` 或虚构 operator。 |
| `numericFieldReceiver(state, delta)` | `state.receiver().number += delta` 保持数值 compound AssignExpr，左 operand 是真实 number 字段 Member；receiver 调用只求值一次，delta 仍引用原参数。 |
| `counterFieldReceiver(state, delta)` | `state.receiver().field += delta` 输出普通 ASSIGN/false 与 Counter operator call；右侧 operator receiver 对应原 field 左值的 mapped 图身份，field receiver 的副作用只发生一次。 |
| `propertyAssignment(state, delta)` | `state.receiver().value = delta` 输出 `value.set(delta)`，绑定本文件该属性的真实 setter，唯一实参引用 delta 参数，结果 Unit，SIDE_EFFECT=false；拥有子图只包含一次 receiver 调用和一次 setter 调用，不包含 getter 调用。 |
| `propertyReceiver(state, delta)` | `state.receiver().value += delta` 输出 `value.set(value.get() + delta)`，get/set 为 `CALL_DECLARED_FUNCTION`、同一属性的真实 accessor target；Int64 Binary ADD 结果作为唯一 setter 实参，setter 结果 Unit，getter receiver 映射到 setter receiver。 |
| `counterPropertyReceiver(state, delta)` | `state.receiver().counter += delta` 输出 `counter.set(counter.get().+(delta))`；真实 Counter operator call 返回 Counter，setter 返回 Unit，operator lowering 的 mapped 关系迁移到 getter/setter receiver，共享一次 receiver 求值。 |
| `propertyPostfix(state)` | `state.receiver().value++` 输出真实 `value.set(value.get() + 1)`；get 返回 Int64、右 operand 为 Int64 `1`、set 返回 Unit，getter/setter receiver 具有共同 mapped 身份，不保留原生 IncOrDec 节点。 |
| `arrayIndex(state, delta)` | `state.receiver()[state.index()] += delta` 输出 Array 的 `[](index, value!: getter(index) + delta)`；Int64 getter、二元 ADD 和 Unit setter 均绑定真实声明/类型，getter receiver/index 分别映射到 setter 对应 receiver/index。 |
| `subscriptPostfix(state)` | `state.receiver()[state.index()]++` 输出 `CompoundSubscript.[](index, value!: getter(index) + 1)`；getter target 是本文件单参 `[]`，setter target 是本文件二参 `[]`，setter 的 value 正式参数接收 Int64 ADD 结果，整体 Unit；receiver/index 分别保持 mapped 单次求值。 |

`CompoundReceiver`、`CompoundArray`、`CompoundSubscript` 的 receiver/index 函数与 accessor 使用可观察计数，辅助正文使用普通赋值，避免混入额外 compound 案例。以新建对象调用相应方法一次时，字段方法的 receiverCalls 应增加 1；普通 `propertyAssignment` 的 receiverCalls/setterCalls 各增加 1、getterCalls 不变；复合属性方法的 receiverCalls/getterCalls/setterCalls 各应增加 1；Array 方法的 receiverCalls/indexCalls 各应增加 1；自定义下标方法的 receiverCalls/indexCalls/getterCalls/setterCalls 各应增加 1。这些是后续运行验证的语义要求，本次未执行。SOURCE 断言要保留 native 克隆节点及 mapExpr 对应身份，不能用两份结构相同的调用代替 mapped 关系，也不能强制所有普通 helper/构造函数正文一起 SOURCE 导出。
