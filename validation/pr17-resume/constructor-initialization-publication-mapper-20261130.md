# Constructor initialization availability：KotlinFrameworkMapper（2026-11-30）

## 证据纠正与当前结论（优先于本轮最初归因）

**撤回 currentness 失效方向。** 本轮最初沿错误的测试行号，把原失败归入 `assertTrue(info.isCurrent())`，该归因不成立。已读取固定 `608d5aa251929084af1340f9a9d6148dd7e2919c` 的原测试：行165是 `assertTrue(info.isCurrent())`，行166实际是 **`assertFalse(info.hasUnavailableConstructors)`**。原失败经过 isCurrent；原 body 非空、全部 constructor 是 ordinary init、`!isPrimary`。不再假设 parent currentness 或成员/CFG/body 身份被替换。

本次 accepted scope 是**真实 SDK 依赖输入装配修正，已完成原构造器类整组验证**。主线程的正式 `constructor-sdk-r1@97a0067096438bed99f555d09c113944b0577c33` 原 `psiEarlyReturnRunsFinallyBeforeNormalExit()` 单例1/1通过；随后 `constructor-sdk-r2` 同SHA原类 **26/26通过、0失败、0跳过、inputDrift=[]**。只给测试配置补正式 SDK selector/stdlib root，生产CFIR与resolver未修改。原Source、真实body、normalExit、terminalFields、currentness、availability及负诊断一致性全部保留。这是已验证的真实依赖输入装配问题，不是本次出版lifetime或resolver失败；不能再以原未解析callee证明“丢transform返回值”是本例根因。

原CI `0ee` 未覆盖此类，不能记历史PASS。r2的raw6是up-to-date，**不计入这次实际执行的26**；原raw6/6由独立 `initialization-trace-r1@0f79280e1` 实际执行并归档。当前关闭范围仅为本构造器类的SDK输入装配及其原26例回归，不宣称原7条缺口全部关闭，也不覆盖原70项/P0–P10完整验收。

## 固定输入与只读边界

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`。读取期间由主线程从 `0f79280e1`、`827a5cdc90` 推进至 `97a0067096438bed99f555d09c113944b0577c33`。本报告源码行号注明实际文件与阶段；失败窗口使用其原SHA，不混用新增日志导致移动的行号。
- 继续应用 `D:/code/intellij/cangjie/.agents/skills/kotlin-cangjie-frontend-parity/SKILL.md` 的 KotlinFrameworkMapper 职责，已读仓库AGENTS及相关真实源码。
- Kotlin固定对象：`D:/code/intellij/cangjie/external/kotlin@3c7a5041f238102285764d370665f56f587f9dc4`，以 `git show` / `git grep` 读取。
- Native补充仅核隐式super生产语义：`D:/code/intellij/cangjie/external/cangjie_compiler@14276740ffec1262b81b6b5236b1d840af270b37`，读取固定对象，不借Kotlin推导仓颉语义。
- 本mapper仅用apply_patch新增本报告；不跑Gradle/编译器/行为测试，不改生产、测试或期望，不推送。下文 `C:` 为工作树相对路径，`K:` / `N:` 为各固定对象相对路径。

## 检查一：实际失败、受控修正与SDK classpath入口

### 两个原始失败窗口

`C:build/pr17-resume/primary-family-r1-results.json`：SHA `608d5aa251929084af1340f9a9d6148dd7e2919c`。按完整class筛选 `org.cangnova.cangjie.frontend.pipeline.CfirConstructorFinallySourceLifecycleTest`，26例、26失败；failure为assertFalse，位于 `assertSource:166`，未到后续正常出口比较。

`C:build/pr17-resume/delegation-trace-r1-results.json`：SHA `827a5cdc90a88390ab50ec20bcdd77a1f25ce41f`，原单例 `psiEarlyReturnRunsFinallyBeforeNormalExit()`，0/1，inputDrift=[]。原诊断明确为：

```text
availability=INVALID_DELEGATION
target=null
origin=ImplicitConstructorDelegationSuper
calleeType=org.cangnova.cangjie.cfir.references.impl.CfirNamedReferenceImpl
```

该窗口不是 HEADER_ONLY、不是 DELEGATION_CYCLE、不是 currentness失败。记录中只观察原单例的具体availability，不据此声称已取得另25例每个callee的实值。

### 唯一功能修正及通过边界

已核 `git diff 827a5cdc90... 97a006709...`：唯一变更文件为 `compiler/frontend/test/org/cangnova/cangjie/frontend/pipeline/CfirConstructorFinallySourceLifecycleTest.kt`。新增两条配置：

```kotlin
MacroSdkSelector.select(macroSdkHome).requireSelected()
addHostSdkStdlibRoot()
```

另仅给availability断言追加原诊断description字符串。未改resolver/initialization collector/CFG/fixture source或断言条件。97a当前 `isCurrent` 移到167、availability断言移到168，不能用旧行号反推新窗口失败。

主线程已报告 `constructor-sdk-r1` 同单例1/1通过、输入无漂移。本mapper没有运行该窗口；随后已读取本地 `constructor-sdk-r2-results.json`，按原完整class筛选26条实际passed结果，核对SHA、inputDrift及归档hash。单例与整组分别记录，不重复相加。

### 最新实际执行与独立raw窗口

| 窗口 | 实际SHA / 终态 | 核验与边界 |
| --- | --- | --- |
| `constructor-sdk-r2` | `97a0067096438bed99f555d09c113944b0577c33`；2026-11-30 05:42:40.863357 +08:00结束；26/26，0失败/跳过 | 已读 `C:build/pr17-resume/constructor-sdk-r2-results.json`：cases只含原构造器类，26条均passed、inputDrift=[]。raw6为up-to-date，未计入26 |
| `initialization-trace-r1` | `0f79280e1dcc860bdb30f0cba9c49a67afbf469a`；2026-11-30 05:03:27.354652 +08:00结束；整窗口6通过/1失败 | 已读 `C:build/pr17-resume/initialization-trace-r1-results.json`：raw6/6实际passed，包含普通/Ast lazy/Stub lazy各自的primaryConstructorForms与unterminatedString；修两lazy initializer后的结果单列。另1失败是SDK修正前的constructor单例，不能把该窗口记作7/7；inputDrift=[] |

已核原归档：`C:build/pr17-resume/linux-constructor-sdk-r2-evidence.tar.gz` SHA-256 `1488a11d0a7bd1f07e92e8f7a1b6ad92655d3bad6bb5efc526e7c40303cff15f`；`linux-initialization-trace-r1-evidence.tar.gz` SHA-256 `0900dd407e6dd5f81a12773d30f803ebc0db937b6cbdde2ea4934ea7391a96c3`。不使用up-to-date或旧XML重复计数。

### 缺失实际SDK输入如何产生plain callee

| 实际入口 | 源码证据与职责 |
| --- | --- |
| 失败配置 | `C:compiler/frontend/test/org/cangnova/cangjie/frontend/pipeline/CfirConstructorFinallySourceLifecycleTest.kt@827a:112–119` 仅message/diagnostics/module/parser/language/source root，没有SDK classpath；有languageVersion不等于库输入存在 |
| 已有同类真实装配 | `C:compiler/frontend/test/org/cangnova/cangjie/frontend/pipeline/CfirDeclarationInheritanceSourceLifecycleTest.kt:679–680`、`CfirReceiverSourceLifecycleTest.kt:165–166` 均调用正式selector及stdlib root helper |
| 正式SDKroot helper | `C:compiler/frontend/src/org/cangnova/cangjie/frontend/pipeline/MacroSdkSelection.kt:149–156`，`CompilerConfiguration.addHostSdkStdlibRoot()` 由当前选中SDK取得 `modules/<host>`；核实际 `std/std.core.cjo` 文件，按原path去重并 `addClasspathRoot`。不是手填Object/Any，也不是仅设置CANGJIE_HOME |
| classpath消费 | `C:compiler/frontend/src/org/cangnova/cangjie/frontend/pipeline/CfirFrontendPipelinePhase.kt:321` 取 `configuration.classpathRoots`；`buildSessions:338–386` 将实际paths交 `DependencyListForCliModule.build → dependencies → prepareSessions → factory.createLibrarySession(moduleDataProvider)`。没有从语言版本自动补SDK定义 |
| 缺省父产品 | `C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/transformers/CfirSupertypesResolution.kt:1013–1043` 的 `addImplicitObjectSuperclass` 通过真实session provider查Object；缺失时返回NoCoreObject错误typeRef，不能造默认Object |
| 委托目标解析 | `C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/body/CfirExpressionsResolveTransformer.kt:2395–2406` 的 `directConcreteSuperConstructorTargetOrNull → classifyDeclaredSupertype → constructorDependencyTypeOrNull → toResolvedSuperDeclarationOrNull` 只接受真实具体父类型与原声明；缺真实库输入不能完成target |
| 明确未解析分支 | 同文件 `transformConstructorDelegationCall:2296–2317`，containingConstructor或target为null时仅处理arguments/invalid call type，直接返回原call，**不替换plain callee**；这准确解释trace，不需要假设transform结果被丢才出现plain reference |
| availability消费者 | `C:cfir/checkers/src/org/cangnova/cangjie/cfir/analysis/checkers/declaration/CfirInitializationCheckers.kt:950–957`，有实际委托call却无resolved constructor symbol→INVALID_DELEGATION；`CfirClassInitializationInfo.hasUnavailableConstructors` 在 `C:cfir/semantics.api/src/org/cangnova/cangjie/cfir/declarations/CfirClassInitializationInfo.kt:142–144` 判定非COMPLETE |

受控SDK装配修正后原单例与原类26例全部通过，验证这条输入→父产品→target→availability链为当前根因。可信实现入口就是原测试配置调用正式 `MacroSdkSelector.select(...).requireSelected()` 与 `addHostSdkStdlibRoot()`；不需要生产委托或publication lifetime修复。不要在checker按“super”名字选Object、手工填symbol、删隐式call、改availability/flow或放宽断言。

## 检查二：availability分支及真实发布/诊断顺序

`CfirInitializationCheckers.collectClassInitializationInfo:895–1028` 的完整合同：

1. `896–898` 先获得实际parents的完成初始化产品、actual成员与fieldAliases；`900–901` 只复用matches同输入的缓存。此处parent当前性没有失败证据。
2. `907–919` class级Library/header-only产品保存IMPORTED_FIELDS/NO_IMPLEMENTATION，constructor map为空；与当前Source Holder的单ctor INVALID_DELEGATION分支区分。
3. `931–944` 筛选真实instance constructors；递归同一this-delegation symbol再次进入active集合才产生DELEGATION_CYCLE。
4. `946–949` **constructor.body==null** 才产生HEADER_ONLY。原测试已由assertRealBody证明body非空，此根因已排除。
5. `950–957` 从实际body首delegation的 `CfirResolvedNamedReference.resolvedSymbol → callable.unwrapSubstitutionOverrides → CfirConstructorSymbol` 捕获target。trace的plain CfirNamedReferenceImpl不满足这个完成合同。
6. `958–979` this委托递归实际同owner ctor；super委托按target symbol找到实际已准备parent，Source parent传播其availability/exits，Imported parent只消费其字段完成边界。普通Imported父没有完整Source body并不等于当前Source ctor HEADER_ONLY。
7. `981–998` 即使availability失败仍保留真实body分析/terminal状态，但仅COMPLETE保存正常exits；`1015–1017` 发布Info；`1018–1024` 只有无Unavailable ctor才从真实字段结果发布INITIALIZED。

已核实际frontend顺序：

```text
selected SDK roots → sessions/library providers
 → parser/raw construction/recordable source
 → buildAndResolveCfirAfterConstruction
 → CfirTotalResolveProcessor（含constructor/body/CFG）
 → prepareCjmpImportedSourceContent
 → runCheckers：SEMA声明检查与initialization info发布
 → collector文件错误门后独立post-Sema CFA诊断
 → frontend artifact
```

入口证据：`C:cfir/entrypoint/src/org/cangnova/cangjie/cfir/pipeline/analyse.kt:571–575` 登记真实expanded raw后 `runResolution`；`233–236` 调用TotalResolveProcessor；`249–267` 创建诊断collector并遍历文件。`C:compiler/frontend/src/org/cangnova/cangjie/frontend/pipeline/CfirFrontendPipelinePhase.kt:169–190` 先build/resolve，再runCheckers。

`C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/body/CfirDeclarationsResolveTransformer.kt:659–687`：准备隐式委托→enterFunction→constructor容器/参数→transformDelegatedConstructorCall→constructor body→exitFunction→replaceControlFlowGraphReference→publishCompletedFunctionBodyPhase。`forRegularClassBody:341–350` 在成员action完成后exitClass并发布class CFG。不是checker先发布Info、resolver随后再替换body而导致本例失效。

`C:cfir/checkers/src/org/cangnova/cangjie/cfir/analysis/collectors/AbstractDiagnosticCollector.kt:30–42` 先完整常规diagnostic pass，文件无error才进入postSema；`ControlFlowAnalysisDiagnosticComponent.kt:35–49` 退出函数后只消费实际CFG。它不是Source constructor initialization info的替代生产者。

`isCurrent:161–166` 的physicalMembers、classCFGref、constructor body/CFGref、field initializer及parent exact identity合同保持原样。当前失败已通过它，SDK修正单例也通过；没有依据重做这些签名、去掉parent检查或刷新旧缓存。

## 检查三：固定Kotlin框架对位（不导入Kotlin super语义）

| 固定对象模块 / 文件 / 方法 | 实际框架职责 | 仓颉对位与界限 |
| --- | --- | --- |
| `compiler/fir/entrypoint`，`K:compiler/fir/entrypoint/src/org/jetbrains/kotlin/fir/DependencyListForCliModule.kt:26–60` | regular/dependsOn/friend及原path过滤进入真实moduleDataProvider | CFIR buildSessions消费实际configuration.classpathRoots；语言设置不等于依赖定义产品 |
| 同模块 `session/FirAbstractSessionFactory.kt:164–200 createLibrarySession` | 库会话绑定真实dependency moduleData并配置原symbol providers | 用正式SDKselector/library provider加载Object；checker不能替代库输入 |
| `compiler/fir/resolve`，`.../transformers/body/resolve/FirDeclarationsResolveTransformer.kt:1218–1239 transformConstructorContent` | enterFunction→参数→`constructor.transformDelegatedConstructor`→body→exitFunction→CFG写回 | 仓颉delegate位于body首statement，应保留自身owned槽；普通init不能转成primary |
| `compiler/fir/tree`，`K:compiler/fir/tree/gen/org/jetbrains/kotlin/fir/declarations/impl/FirConstructorImpl.kt:135–142` | `delegatedConstructor = delegatedConstructor?.transform(...)`，body也赋回transform结果 | 证明owner必须接收返回值；不证明本case发生替换或丢失返回值。K拥有独立property，C目前getter只是body投影 |
| `compiler/fir/resolve`，`.../body/resolve/FirExpressionsResolveTransformer.kt:2026–2104 transformDelegatedConstructorCall` | 从真实this/super类型取得constructorType→统一resolver/candidate/completer→DFA exit→返回result | CFIR `transformConstructorDelegationCall:2278–2361` 同职责。K内置Any/外部constructor等语义分支不能移为仓颉缺SDK兜底 |
| `compiler/fir/tree`，`K:compiler/fir/tree/src/org/jetbrains/kotlin/fir/references/FirReferenceUtils.kt:32–38,81–83` | toResolvedConstructorSymbol要求resolved named reference，可显式discard error reference | 当前plain reference无target是正确availability判定；不是checker应容忍plain callee |
| `compiler/fir/resolve`，`.../dfa/FirDataFlowAnalyzer.kt:1290–1294` / `.../dfa/cfg/ControlFlowGraphBuilder.kt:1569–1576` | 对**完成后的call**创建delegated node并合并实际flow | 不造fake completed symbol/flow；成功和错误call都由原resolver生命周期发布 |
| 同模块 `FirDeclarationsResolveTransformer.forRegularClassBody:981–997` / `FirDataFlowAnalyzer.exitClass:432–445` / `cfg.ControlFlowGraphBuilder.exitClass:667–719` | 成员CFG完成后重建class member/static graph并写回；按真实declarations/构造器图建立依赖 | CFIR已有class/ctor CFG发布边界；本例当前性正常，不能先重构CFA冻结作为修复 |
| `compiler/fir/checkers/checkers.common`，`.../checkers/declaration/FirMemberPropertiesChecker.kt:35–44,80–94` | checker消费已完成class graph；PropertyInitializationInfoData固定点；NormalPath出口用于字段诊断 | 对位CFIR完成初始化Info/真实正常exits消费者；仓颉父边界、Native静态诊断是独立语义产品 |
| 同模块 `.../cfa/util/PropertyInitializationInfoCollector.kt:27–42,76–82` | 持properties/receiver/真实graph，lazy fixedpoint；赋值只认原resolved symbol及receiver | 不从文本伪造字段flow；本case修的是前置依赖输入，不改变finally语义 |
| 同模块 `.../checkers/declaration/FirCommonConstructorDelegationIssuesChecker.kt:104–107` | 先确保实际ctor BODY_RESOLVE，再读取delegatedcallee resolved constructor symbol | availability依赖真正完成委托，不用名称猜parent |

Kotlin初始化信息没有与本仓库 `CfirClassInitializationInfo.isCurrent/parents/nativeStaticDiagnostics` 原样同名的类，不能宣称整个当前产品已100%照搬；本报告限定到上述owner/完成顺序/真实候选职责。

## 检查四：返回值/owned首statement合同，仅独立静态风险

### 已证实的静态形状

- 当前实际方法名是 `CfirDeclarationsResolveTransformer.ensureDefaultSuperConstructorCall:698–720`（用户描述的ensureImplicit入口职责）。它在无first this/super、且body内无实际super时插入ImplicitConstructorDelegationSuper首call；callee初始plain named reference。
- `transformDelegatedConstructorCall:724–730` 当前读 `constructor.delegatedConstructor`，调用 `call.transform<CfirExpression,ResolutionMode>(transformer,data)`，返回值丢弃。
- `C:cfir/cfir-tree/src/org/cangnova/cangjie/cfir/declarations/CfirConstructorExtensions.kt:13–24` 的delegatedConstructor只是body首statement getter，没有独立可写property、没有复制调用；泛CfirWrappedExpression会越过不限named/inout的包装。
- 现有 `C:cfir/cfir-tree/src/org/cangnova/cangjie/cfir/expressions/CfirExpressionUtil.kt:4–9` 的tailrec `delegatedConstructorCallOrNull` 只剥named/inout且按origin判定；checker `firstDelegationCallOrNull:4580–4581` 已用它。
- completer确实允许返回不同对象：`C:cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/inference/CfirCallCompletionResultsWriterTransformer.kt:397–401` 会返回replacement；表达式委托入口 `2356–2361` 返回完成result。

### 为什么不能作为本单例根因

1. 本例缺SDK时先在 `transformConstructorDelegationCall:2307–2317` 走target-null，resolver/completer未执行，直接返回原call。不存在这条路径生成新resolved对象后被丢的证据。
2. 若正常走到 `CfirCallResolver.resolveDelegatingConstructorCallAndSelectCandidate:673–767`，原functionCall本身在 `763` 被替换成candidate/error reference；plaincallee不能单独证明最终completion返回值丢弃。
3. `CfirExpressionsResolveTransformer.transformBlock:2900–2922` **没有跳过首delegation**：`2915–2917` 转换并写回每个index；`transformStatementInBlock:2935–2938` 保留transform返回值。dispatcher及declarations的block入口也没有首语句skip。不能写“block永远跳过首委托”的推测。
4. `transformConstructorContent` 没有普通函数 `bodyResolved` 早退；`bodyResolved:383` 位于普通函数内容路径，不是该constructor分支。`hasCompletedBodyForPhasePublication:572–576` 检查真实body/type/CFG及签名，不等于delegated callee已成功；不能靠降低phase重跑掩盖输入缺失。
5. 唯一SDK配置修正即使此静态代码完全未变，原单例1/1及整组26/26仍通过。当前不要求生产修改、不能把其作为已验证根因或已修复项。

静态映射留档而不转为本次修复队列：固定K要求owner接收transform结果；仓颉对应槽是body真实firstStatement，资格可复用 `delegatedConstructorCallOrNull()`，named/inout包装及其它statement身份必须保留，Option不跨执行边界。此合同仅供未来有独立实际替换丢失证据时审查，当前不实施、不继续探索；本次26例通过未验证或关闭这一独立静态风险。

## 检查五：Native隐式super资格与最终验收边界

固定Native `N:src/Sema/TypeChecker.cpp:2256–2281`：只处理有真实funcBody/body的instance constructor；先SetFuncDeclConstructorCall；没有init/super首委托且非core.Object自身时调用AddDefaultSuperCall。`N:src/Sema/Utils.cpp:398–426`：实际body内已有super baseFunc则不插入，跳过嵌套FUNC_BODY；构造COMPILER_ADD super CallExpr并插到owned body首位。这证明仓颉ordinary init的隐式super来源，不授权checker造父定义，不涉及primary成员排序。

原回归 `assertRealBody` 继续核body全文、finally块数、assignment/return/throw/break/continue与实际target；正常exits、terminalFields、缺字段诊断在availability之后继续比较。不能把throws或finally return扭成“无正常出口即可”放过原义务。

当前验收分层：

- 原608窗口26/26失败保存为历史失败，原827trace单例INVALID_DELEGATION保留；不改旧ledger。
- 97a SDK输入装配修正的单例1/1与独立整组26/26均通过；原body/normalExit/terminals/currentness/availability/negative diagnostics保持，生产CFIR无修改。
- raw6在r2未执行，不计入26；独立0f79280e1初始化trace窗口原raw6/6实际执行并归档，其constructor1失败保留历史。
- 不记原CI0ee此类历史PASS；不存在coverage时明确未覆盖。
- 本mapper任务收尾于可信SDK输入装配入口及上述原回归证据，不声明原7条缺口全部关闭或原70项/P0–P10完成。
- 生产resolver/collector/currentness/flow均不作为本scope修改；getter/returnedcall owner仅独立静态风险，不继续无关fix。本报告没有运行任何Gradle验证或发布操作。
