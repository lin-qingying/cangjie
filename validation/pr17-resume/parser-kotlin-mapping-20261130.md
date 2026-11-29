# PR17 parser 恢复与 primary 字段：KotlinFrameworkMapper 只读考证（2026-11-30）

## 输入、职责与证据边界

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`，本次读取 HEAD 为 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`。下文仓库源码行号属于该输入。
- Kotlin 参考树：`D:/code/intellij/cangjie/external/kotlin`；固定对象 `3c7a5041f238102285764d370665f56f587f9dc4`。`git cat-file -t` 返回 `commit`；参考树 HEAD 本次也等于该 SHA，但所有核心映射均通过 `git show SHA:path` / `git grep SHA -- path` 读取固定对象。
- 已读工作树 `AGENTS.md`、`docs/cjmp-framework-handoff-20261117.md` 的 parser 接续及最新远端/受测窗口部分，并应用 `D:/code/intellij/cangjie/.agents/skills/kotlin-cangjie-frontend-parity/SKILL.md`。本报告承担 KotlinFrameworkMapper；不替代 CangjieSemanticsAuthority 或 KotlinParityGatekeeper。
- 交接文档第 97 行记录：`8920ebb1d` 覆盖类复验原 25 项 parameter grammar 失败，19 项通过，原 6 项继续失败；339 个两树比较输入中 338 个一致，只剩 `syntax/recovery/unterminatedString.cj`。这是历史执行证据，本次没有重新执行。
- 交接指定的 `validation/raw-parameter-grammar-frozen-replay/` **不在本工作树磁盘中**。本地已有 `build/pr17-resume/` 的其它历史 XML 不等于该回放窗口；本次未取得原 6 项完整 classname/testcase/failure，也未取得该窗口的两份 unterminated dump。不能捏造精确换行差值、补记通过或把其它 SHA 的 XML算作本次结果。
- 本次仅阅读源码/既有记录，唯一写入是本报告，使用 `apply_patch`。没有改生产、测试、金样；没有执行 Gradle、编译器或行为测试，没有推送。主线程的 Linux 恢复与 CI 归档独立继续。

下文路径以两个固定根区分：`C:` 表示上述 Cangjie 工作树内路径，`K:` 表示上述 Kotlin 固定对象内路径；不是另一个 checkout 的行号。

## 检查一：unterminatedString 的实际两条 builder 调用链

### 本仓库真实入口

共同输入 `C:cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/recovery/unterminatedString.cj:4–6`：函数体中 `return "unterminated` 后换行，再关闭函数大括号。现有 `.txt:2–6` 要求 Return 内为 `STRING("unterminated")`。

两树比较本身的链路：

1. `C:cfir/raw-cfir/light-tree2cfir/test/org/cangnova/cangjie/cfir/lightTree/TreesCfirCompareTest.kt:22–47`，`testCompareAllRawBuilderTestData()` 逐 `.cj` 加载、trim 后调用 `doCompareTest`；`49–61` 统计并保留失败。339 是交接窗口计数，不是此测试源码中的固定常量。
2. `C:cfir/raw-cfir/light-tree2cfir/testFixtures/org/cangnova/cangjie/cfir/lightTree/AbstractLightTree2CfirConverterTestCase.kt:93–117`，`doCompareTest()` 各创建一个 session，分别构建/渲染 PSI 和 LightTree，再归一化文件名比较。
3. PSI 的 `CjFile.toCfirFile()` 位于 `C:cfir/raw-cfir/psi2cfir/testFixtures/org/cangnova/cangjie/cfir/builder/AbstractRawCfirBuilderTestCase.kt:93–101`，直接创建 `PsiRawCfirBuilder`、调用 `buildCfirFile()`，随后共享字段物化。这里没有正式宏 construction service 成功发布。
4. LightTree 的 `buildCfirFileFromLightTree()` 位于上述 LightTree testFixtures 文件 `52–74`：`parseLightFile → CangJieLightParser.parse → LightTree2Cfir.buildPreMacroCfirFile → materializePrimaryConstructorParameterFields`。

| 层 | PSI 实际方法 | LightTree 实际方法 |
| --- | --- | --- |
| 文件语法 | `C:psi/src/org/cangnova/cangjie/parsing/CangJieParser.kt:142–178`，`parse(PsiBuilder, PsiFile) → parseSeeded → CangJieParsing.parseFile`；`185–217` 完成实际树与 parser 结果 | `C:psi/src/org/cangnova/cangjie/parsing/CangJieLightParser.kt:217–253`，`parseWith → createForTopLevelNonLazy → parseAction(parseFile) → builder.lightTree → reportErrors` |
| Raw 文件 | `C:cfir/raw-cfir/psi2cfir/src/org/cangnova/cangjie/cfir/builder/PsiRawCfirBuilder.kt:292–309`，`buildCfirFile → file.accept(Visitor)` | `C:cfir/raw-cfir/light-tree2cfir/src/org/cangnova/cangjie/cfir/lightTree/LightTree2Cfir.kt:107–160`，`buildPreMacroCfirFile → buildAuthoritativeFile → LightTreeRawCfirDeclarationBuilder.buildCfirFile` |
| 函数正文 | 同 PSI builder 的 `convertFunction:1250`、`CjDeclarationWithBody.buildCfirBody:3948–3957 → toBlock:3961–3965 → convertBlock:2435–2453` | `C:cfir/raw-cfir/light-tree2cfir/src/org/cangnova/cangjie/cfir/lightTree/LightTreeRawCfirDeclarationBuilder.kt:769` 的 `convertFunction → extractBody:3305–3308 → expressionBuilder.convertBlock` |
| Block/Return | PSI builder `convertBlock:2438–2446 → stmt.toCfirStatement → convertExpression`；`2335` 分派 Return，`convertReturn:3383–3387 → returnedExpression → convertExpression` | `C:cfir/raw-cfir/light-tree2cfir/src/org/cangnova/cangjie/cfir/lightTree/LightTreeRawCfirExpressionBuilder.kt:227–248` 的 `convertBlock → toCfirStatement`，`153` 分派 Return，`convertReturn:1833–1838 → findFirstExpression → convertExpression` |
| String 分派 | PSI builder `2316 → convertStringTemplate:2480–2503` | LightTree expression builder `123 → convertStringTemplate:279–314` |

这次字符串链路不经过 `convertValueParameter`、primary 参数 grammar 或字段物化逻辑；不能再把最后恢复差异归入参数 grammar 已修/未修的统计。

### 已证实的字符串内容投影分叉

PSI `convertStringTemplate:2481–2486` 在 `!hasInterpolation()` 时直接读取 `psi.stringContent`。`C:psi/src/org/cangnova/cangjie/psi/CjStringTemplateExpression.kt:104–127` 的 `stringContent`：

- 从 `firstChild.treeNext` 开始拼接；
- 无条件在 `current === lastChild` 前停止；
- 不检查 lastChild 是否真的为 closing quote；
- 不按 `CjStringTemplateEntry` 筛选，被拼接的子节点文本可能含恢复节点或其旁边的 trivia。

该类其实已有 `entries:132–136`，以四种模板 entry 类型读取源顺序；`hasInterpolation:164–168` 只判断短/长插值节点。当前无插值快路径没有使用 entry 集合。

LightTree `convertStringTemplate:282–301` 用 `tree.forEachChildren(node)` 枚举全部直接子节点，只将 literal/escape entry 加入字符串 parts，并只将 short/long entry 视为插值；无插值时 `302–309` 拼接 parts。它不依赖首尾节点位置，也不把外围 trivia/error 文本拼入 literal。

**helper 所有权须区分**：这里真实调用的是 `C:cfir/raw-cfir/light-tree2cfir/src/org/cangnova/cangjie/cfir/lightTree/LightTreeUtil.kt:37–45` 的 tree-receiver 扩展，遍历全部非 null 子节点；不是 `AbstractLightTreeRawCfirBuilder.kt:115–120` 的 node-receiver 成员扩展，后者额外跳过 ignored/error token。不能引用后者解释本次 string converter 的过滤；本次过滤来自 `when(child.tokenType)` 自身。

结论：当前源码确实存在“任意首尾之间文本”与“模板 entry 文本”的独立内容投影，恢复输入会使首尾契约失效。**本次只能确认分叉的读取规则及恢复入口；没有原双 dump，不能声称已经实测某一端多出一个换行或少掉某个字符。** 尤其不能用 EOF 缺引号的推演冒充本例换行恢复的实际输出。

### 词法/恢复实际生产者

- `C:psi/src/org/cangnova/cangjie/lexer/CangJieLexer.flex:563–570`：进入 `STRING_DOUBLE` 后遇 `LINE_TERMINATOR`，`popState()`，`yypushback(yylength())`，返回 `DANGLING_NEWLINE`。换行会重新进入外层词流；这不是一个真实 closing quote。
- `C:psi/src/org/cangnova/cangjie/parsing/CangJieExpressionParsing.kt:1602–1619`，`parseStringTemplate()` 消耗 OPEN_QUOTE，逐 entry 解析，遇 CLOSING_QUOTE 或 DANGLING_NEWLINE 停止；DANGLING_NEWLINE 走 `errorAndAdvance`，随后 `template.done(STRING_TEMPLATE)`。
- 同文件 `1636–1644`：REGULAR_STRING_PART 与 ESCAPE_SEQUENCE 各自包装为对应 entry，literal 内容身份由这些节点提供。
- `C:psi/src/org/cangnova/cangjie/parsing/AbstractCangJieParsing.kt:812–819`，`errorAndAdvance` 保存 marker、推进词元并报告错误。
- `C:psi/src/org/cangnova/cangjie/parsing/SemanticWhitespaceAwarePsiBuilderImpl.kt:116–117`，本仓库 JournalMarker.error 实际转成 `done(CjSyntaxErrorElementType)`，不是直接使用 SDK error。
- `C:psi/src/org/cangnova/cangjie/parsing/CjParsingErrorElementType.kt:19–45`：动态错误类型以 `isLeftBound=true` 绑定；LightTree 保留动态类型，AST 是 `ERROR_ELEMENT`，由 `CjSyntaxErrorElementType.createCompositeNode` 创建实际 PSI 错误。
- `CangJieLightParser.parseWith:242–251` 单独完成 diagnostic publication；PSI `PsiRawCfirBuilder.buildCfirFile:300–307` 单独发布解析诊断。因此“字符串有效 entry 的内容”与“未闭合诊断”有现成的独立生产通道。修内容消费不应删除 parser 错误或改变换行恢复位置。

### 固定 Kotlin 对位：模块、类、方法与恢复入口

| 模块 / 包 | 固定 Kotlin 文件与方法 | 本仓库对位与差异 |
| --- | --- | --- |
| `compiler/psi/parser` / `org.jetbrains.kotlin.parsing` | `K:compiler/psi/parser/src/org/jetbrains/kotlin/parsing/KotlinParser.java:43–52`，`parse → KotlinParsing.createForTopLevel → parseFile → getTreeBuilt` | `:psi` / `org.cangnova.cangjie.parsing.CangJieParser`，PSI 解析入口；仓库的 seed/journal/publication 是另需语义证明的额外产品 |
| 同模块 / 包 | `K:compiler/psi/parser/src/org/jetbrains/kotlin/parsing/KotlinLightParser.kt:35–43`，`parse → createForTopLevelNonLazy → parseFile → builder.lightTree` | `CangJieLightParser.parse/parseWith`，两前端共用语法生产者而选择不同树产品 |
| 同模块 / 包 | `K:compiler/psi/parser/src/org/jetbrains/kotlin/parsing/KotlinExpressionParsing.java:654–681`，`parseStringTemplate`；`696–704`，`parseStringTemplateElement` | `CangJieExpressionParsing.parseStringTemplate/parseStringTemplateElement`，OPEN_QUOTE / entry / DANGLING_NEWLINE / CLOSING_QUOTE 的恢复控制链直接可对位；不复制 Kotlin 多美元插值语义 |
| 同模块 / 包 | `K:compiler/psi/parser/src/org/jetbrains/kotlin/parsing/AbstractKotlinParsing.java:131–138`，`errorAndAdvance` | `AbstractCangJieParsing.errorAndAdvance`；动态 typed error 属本仓库报告身份承载，不是 string builder 的内容来源 |
| `compiler/psi/psi-api` / `org.jetbrains.kotlin.psi` | `K:compiler/psi/psi-api/src/org/jetbrains/kotlin/psi/KtStringTemplateExpression.java:52–75`，四种 entry 的 `getEntries()` | `:psi` / `CjStringTemplateExpression.entries`；固定 Kotlin FIR 字符串入口不使用无条件首尾截取的 `stringContent` |
| `compiler/fir/raw-fir/psi2fir` / `org.jetbrains.kotlin.fir.builder` | `K:compiler/fir/raw-fir/psi2fir/src/org/jetbrains/kotlin/fir/builder/PsiRawFirBuilder.kt:3017–3024`，`Visitor.visitStringTemplateExpression → expression.entries.asList().toInterpolatingCall` | `:cfir:raw-cfir:psi2cfir` / `PsiRawCfirBuilder.Visitor.convertStringTemplate`；当前无插值快路径绕过 entry 及共享合并方法 |
| `compiler/fir/raw-fir/light-tree2fir` / `org.jetbrains.kotlin.fir.lightTree` | `K:compiler/fir/raw-fir/light-tree2fir/src/org/jetbrains/kotlin/fir/lightTree/LightTree2Fir.kt:25–37`，`buildFirFile → KotlinLightParser.buildLightTree → LightTreeRawFirDeclarationBuilder.convertFile` | `:cfir:raw-cfir:light-tree2cfir` / `LightTree2Cfir.buildPreMacroCfirFile` 及 authoritative file 入口 |
| 同模块 / `org.jetbrains.kotlin.fir.lightTree.converter` | `K:compiler/fir/raw-fir/light-tree2fir/src/org/jetbrains/kotlin/fir/lightTree/converter/LightTreeRawFirDeclarationBuilder.kt:22–44`，持有 expression/declaration 两 proxy，`convertFile → declarationConverter.convertFile` | 当前 `org.cangnova.cangjie.cfir.lightTree.LightTreeRawCfirDeclarationBuilder` 自己承担 declaration conversion；不是固定 Kotlin 的薄壳。不能把旧版 DeclarationConverter 名称当作当前固定对象 |
| 同模块 / 同包 | `K:compiler/fir/raw-fir/light-tree2fir/src/org/jetbrains/kotlin/fir/lightTree/converter/TreeRawFirExpressionBuilderProxy.kt:941–958`，`convertStringTemplate → children.toInterpolatingCall`，短/长 entry 由 `convertShortOrLongStringTemplate` 消费 | 当前 `LightTreeRawCfirExpressionBuilder.convertStringTemplate` 是 expression proxy 职责的对应点；当前独立合并实现尚未对位共享 owner |
| `compiler/fir/raw-fir/raw-fir.common` / `org.jetbrains.kotlin.fir.builder` | `K:compiler/fir/raw-fir/raw-fir.common/src/org/jetbrains/kotlin/fir/builder/AbstractRawFirBuilder.kt:346–416`，`List<Node?>.toInterpolatingCall` | 应对位 `:cfir:raw-cfir:raw-cfir-common` / `org.cangnova.cangjie.cfir.builder.AbstractRawCfirBuilder<T>`；当前不存在此共用 helper，不能放进 PSI utility 或仅 LightTree converter |
| `compiler/frontend.common` / `org.jetbrains.kotlin.util` | `K:compiler/frontend.common/src/org/jetbrains/kotlin/util/LightTreeUtils.kt:12–16`，`LighterASTNode.getChildren(tree)` 按实际 count 取子节点 | Kotlin `AbstractLightTreeRawFirBuilder.kt:45–47` 读取它；不要把本仓库 tree-receiver `LightTreeUtil.forEachChildren` 误写为此上游 helper 的同名方法 |

共享 helper 的实际职责：literal 累积、escape 转换及错误、插值表达式转换、缺插值表达式产生 `ConeSyntaxDiagnostic`，最后仅在没有表达式/错误时折叠成 String literal。对应 predicates 在 Kotlin PSI builder `122–135` 及 `AbstractTreeRawFirBuilder.kt:44–57`，分别以实际节点类型判定 quote/literal/escape/short-long entry。

**照搬恢复路径时不能略掉的区别**：固定 Kotlin PSI 给 helper 的是 entries，LightTree 给的是全部直接 children。`AbstractRawFirBuilder.toInterpolatingCall:394–399` 会把其它节点转为 syntax error expression；`LightTreeUtils.getChildren` 本身不滤 root error。不能凭这一映射宣称固定 Kotlin 在所有 malformed string 上已经两树同 dump，也不能机械地把 LightTree 所有 children 输入新 helper 而忽略本仓库 typed error/trivia。必须明确外围 parser 错误与 entry 内语法错误的消费合同。

### 可实施建议（由主线程实施）

1. 以 `AbstractRawFirBuilder.toInterpolatingCall` 为固定方法级原型，在 **raw-cfir-common 的 AbstractRawCfirBuilder** 完成统一模板 entry 转换职责。PSI/LT 只提供节点分类、文本、source、entry 内表达式；不要再各自实现 literal 合并与插值错误判定。
2. PSI 无插值路径改为消费真实 `entries`，取消 builder 对 `stringContent` 的依赖。不要只为 `unterminatedString.cj` 加“缺引号时取另一个 substring”的分支；其它 stringContent 宿主/注入调用方是否修改，需要另审 API 契约。
3. 先冻结本例两树 STRING_TEMPLATE 的**直接子节点类型、起止位置、文本及实际 error/trivia 父归属**，连同原两份 CFIR dump。按既有 publication 保留外围缺引号诊断；literal/escape entry 必须完整消费；entry 内缺表达式不能被 `mapNotNull` 静默丢弃。escape 的值语义和是否形成 CfirStringInterpolation 由仓颉语义职责确认，不能直接导入 Kotlin 的多美元语义或 AST 类型。
4. 不改 lexer 的回推换行、DANGLING_NEWLINE 恢复或 GOLDEN 来消除内容差异。两前端必须使用同一 entry 合同；正常字符串、EOF 缺引号、换行缺引号、缺插值表达式的原始输入各保留。
5. 正式回放保留原 compare-all selector 与 339 个逐输入结果，另保留 unterminated 原普通/lazy selector。Lazy 不解析正文，不能凭 lazy 通过关闭 NORMAL 字符串恢复。这里仅列验证入口，没有执行。

## 检查二：primaryConstructorForms 与生成字段顺序的原 6 项

### 本仓库真实声明/参数/字段链

1. `C:psi/src/org/cangnova/cangjie/parsing/CangJieParsing.kt:5426–5462`，`parsePrimaryInitFunc` 要求 primary grammar，读取真实 IDENTIFIER，与当前 nominal 名比较，通过 `parseInitFuncRest(declarationType = PRIMARY_CONSTRUCTOR, primaryParameterGrammar = grammar)` 生产专用节点。仓颉 primary 定义在 class/struct **体内**，这是与 Kotlin 类头 primary 的真实语法边界，不能靠同名普通 func 推断 primary。
2. PSI `PsiRawCfirBuilder.convertDeclaration:663–664` 按 `CjPrimaryConstructor` / `CjSecondaryConstructor` 分派；`convertClass:1054–1111 → convertClassMembers:4140–4154` 以 body 原遍历顺序加入转换后的声明。
3. LightTree `LightTreeRawCfirDeclarationBuilder.convertDeclaration:478–479` 按 PRIMARY_CONSTRUCTOR / SECONDARY_CONSTRUCTOR 分派；`convertClass:531–591 → extractClassMembers:3122–3166` 以实际 body 子节点顺序转换。
4. 两类 builder 的 `convertConstructor` 分别在 `1568–1628` 和 `1110–1164`，均先建立 constructor symbol、构造参数签名及 value params，保留原普通/lazy body，然后构造 primary / ordinary constructor、绑定 function target。body 并非字段物化器的输入。
5. 两条类链都调用 `AbstractRawCfirBuilder.orderClassLikeDeclarations:281–292`，输出 `entries + members + implicitInit`；`shouldSynthesizeImplicitPrimaryConstructor:320–323` 根据 actual instance constructor 与 specific 角色判定隐式构造。**此处没有重排显式 primary。**
6. PSI 参数 `recordMemberParameterFieldInfo:1761–1765` 和 LT `1321–1327` 保存 primary `let/var` 的独立字段事实，包含 mutable/status；`C:cfir/cfir-tree/src/org/cangnova/cangjie/cfir/CfirMemberParameterFieldInfo.kt:14–21` 保存 status 副本并按需新建字段 status。
7. 两条 raw test fixture 都调用 `C:cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/PrimaryConstructorParameterFields.kt:25` 的 `materializePrimaryConstructorParameterFields`。`materializeFields:39–110` 选择首个真实 declared primary，派生独立 `CfirFieldVariable` 与 type/source/annotation，绑定 parameter/field，先 `declarations.addAll(generated)`，**再** `appendPreparedConstructor(owner, primary)`。
8. `C:cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/ImplicitConstructorDeclarations.kt:74–79` 的 `appendPreparedConstructor`：按身份找到唯一 constructor，`removeAt(index)`，`add(constructor)`。这是实际改变显式 primary 排序的位置；不是 PSI 和 LT 各自的参数转换问题。

这一区别同时存在于普通与 lazy 模式：字段物化不读 constructor body，两种模式都执行上述列表 mutation。

### 原金样与当前产物的三种独立差异

`C:cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/declarations/primaryConstructorForms.txt:2–23` 的 PctorRect 要求顺序为：`init → prop width → prop height → area`；`.lazyBodies.txt:2–10` 要求同样顺序，body 是 LazyBlock。

从当前调用链可静态推出该类完成测试字段物化后的 declaration **对象**顺序：

```text
raw body:                       [primary, area]
append generated fields:        [primary, area, widthField, heightField]
appendPreparedConstructor:      [area, widthField, heightField, primary]
```

这是源码上确定的列表操作推导，不是本次运行得到的 dump。当前所有实例参数字段生成后均沿共享入口执行同样动作；无成员参数的显式 primary 也在 `PrimaryConstructorParameterFields.kt:50–54` 被移动到末尾。

此外，现有 golden 仍使用 `prop`，当前字段是 `CfirFieldVariable`。`C:cfir/cfir-tree/src/org/cangnova/cangjie/cfir/renderer/CfirRenderer.kt:792–802` 的 `visitFieldVariable` 输出 `let/var`；`780–785` 的 property 输出 `prop`。`withGoldenCompat:397` 返回普通 renderer，没有把字段重新装成 property。因此原 primaryForms 失败至少需要分别核对：

- 字段实际 kind 与 `prop` / `let/var` 表示；
- 显式 primary 相对原成员及 generated fields 的顺序；
- 参数事实派生的字段 visibility/status，不能沿用旧 property 默认 status 或擅自把正确成员参数修饰符抹掉。

本报告不改金样，也不由 Kotlin 的 property 类型推断仓颉字段必须回退成 property。

### 明确存在的顺序断言及原 6 项身份边界

`C:cfir/raw-cfir/light-tree2cfir/test/org/cangnova/cangjie/cfir/lightTree/PrimaryConstructorMemberFieldRawCfirTest.kt:251–288`：

- `Boundary` 输入有两个 primary 和一个 declared field。
- `277` 保存原 declarations，`278–281` 保留两个 primary 和原 declared 字段断言。
- `284` 运行字段物化，`286–287` 取得 kept/mutable 两个生成字段。
- `288` 严格要求 `originalDeclarations + generated == boundary.declarations`。

该断言与当前末尾移动首 primary 直接冲突：原 `[primary1, primary2, declared]` 的 `原列表 + fields` 是 `[primary1, primary2, declared, kept, mutable]`，当前则为 `[primary2, declared, kept, mutable, primary1]`。失败不能归咎于 renderer。

同一方法由 `77–80` 的四个 PSI/LT NORMAL/LAZY `test*SharedFieldCompletionBoundaries` 入口调用。交接历史只说“两项显式主构造器与生成字段顺序”，没有本地原 XML，**不能声称历史两项已经精确对应上述四入口中的哪两项**，也不能把四项都算作已观察失败。

保留原 6 项原始集合的分类：

| 历史类别 | 本地可核入口 | 本次可断言范围 |
| --- | --- | --- |
| 三项 primaryConstructorForms 普通/lazy golden | `RawCfirBuilderTestCaseGenerated.kt:1132`、`RawCfirBuilderLazyBodiesByAstTestGenerated.kt:1132`、`RawCfirBuilderLazyBodiesByStubTestGenerated.kt:1132` 的 `testPrimaryConstructorForms`；另有 `LightTree2CfirConverterTestGenerated.kt:1079` 同样输入入口 | 这些入口及金样真实存在；历史三项的完整嵌套 classname 和是否包含 LT，须从原窗口 ledger恢复，不能仅凭“三项”选择组合 |
| 两项 explicit primary/generated fields 顺序 | 上述 `PrimaryConstructorMemberFieldRawCfirTest.assertSharedFieldCompletionBoundaries:288` 及其四个 mode/parser selector | 已证实实际 mutation 与严格 append-only 断言冲突；历史精确两 key待原 XML，不改断言 |
| 一项 compare-all | `TreesCfirCompareTest.testCompareAllRawBuilderTestData:22` | 历史 338/339 与最后 unterminated 输入见交接；本次无新执行计数 |

### 固定 Kotlin 的准确 constructor/参数 property 映射

| 框架职责 | Kotlin 固定对象模块 / 文件 / 方法 | 本仓库对应与边界 |
| --- | --- | --- |
| primary 语法生产 | `compiler/psi/parser`，`K:compiler/psi/parser/src/org/jetbrains/kotlin/parsing/KotlinParsing.java:1070–1111` 的 `parseClassOrObject`：类头解析参数列表，完成 PRIMARY_CONSTRUCTOR；缺列表保留错误 | `:psi`，`CangJieParsing.parsePrimaryInitFunc → parseInitFuncRest`：nominal body 中生产 primary。不能照搬 Kotlin 类头语法或用普通 func 名替代节点种类 |
| PSI primary FIR 生成 | `compiler/fir/raw-fir/psi2fir` / `org.jetbrains.kotlin.fir.builder`，`PsiRawFirBuilder.Visitor.KtClassOrObject.extractSuperTypeListEntriesTo:1246–1267 → KtPrimaryConstructor?.toFirConstructor:1277` | `PsiRawCfirBuilder.Visitor.convertClass → convertClassMembers → convertConstructor(isPrimary)`；实际 nominal symbol/type parameters 与参数 owner 必须保持 |
| PSI 参数 property 生成 | 同模块 / 包，`KtParameter.toFirProperty:874–973`；`visitClassOrObject:1952–1969` 将 primary.valueParameters 与 FIR 参数 zip，hasValOrVar 才 addDeclaration，之后 add body declarations | 对位职责为字段参数事实与字段派生。仓库使用 `CfirFieldVariable` 及独立 parameter-field 双向关系，不能照搬 getter/setter/backing field 或 initializer 的 Kotlin property 语义 |
| LT primary FIR 生成 | `compiler/fir/raw-fir/light-tree2fir` / `org.jetbrains.kotlin.fir.lightTree.converter`，`TreeRawFirDeclarationBuilderProxy.convertClass:714–725 → convertPrimaryConstructor:1182–1214`，返回 `PrimaryConstructor<Node>` wrapper | 当前 LT declaration builder 的 convertClass/convertConstructor 对应实际转换职责；固定 Kotlin proxy/wrapper 的模块/包分解尚未在本仓库原样实现 |
| LT 参数 property 生成 | 同模块 / `org.jetbrains.kotlin.fir.lightTree.fir`，`ValueParameter.kt:49` 的 `ValueParameter<Node>`；`hasValOrVar:66`，`toFirPropertyFromPrimaryConstructor:115–220`；declaration proxy `729–748` 先加入参数 property，再加入 body declarations | 不应把当前字段物化器冒称成 Kotlin providers 模块里的同名实现：此固定对象的该职责位于 raw-fir 的 ValueParameter / PSI Visitor |
| 参数到派生产物的身份关系 | PSI builder `973`、LT `ValueParameter.kt:220` 设置 `firParameter.correspondingProperty` | `bindPrimaryConstructorParameterField` / `correspondingField` / `correspondingValueParameter`：可对位身份职责，kind 差异须以仓颉语义确认；禁止名称匹配重建绑定 |

固定 Kotlin 的 class declarations 顺序（排除 delegation/data-generated 成员细节）是 **primary → 参数 property → class body declarations**。primary 在 PSI `extractSuperTypeListEntriesTo:1267`、LT `convertClass:725` 加入；PSI `1959` / LT `743` 加入参数 property；PSI `1964` / LT `748` 再加 body。没有在这一链路末尾删除原 primary 再 append 的 Kotlin 对位方法。

这只能证明 Kotlin 的 framework owner/顺序；**不能证明仓颉 native 反糖之后的普通 FuncDecl、原 PrimaryCtorDecl 与生成 VarDecl 应采用同样顺序**。`appendPreparedConstructor` 的注释声称 native DesugarPrimaryCtor/AddDefaultCtor，此语义证明必须由 CangjieSemanticsAuthority 读取固定官方对象及原 dump 给出；本 mapper没有检查官方编译器，不认可注释本身为证据。

### 可实施建议（原断言全部保留）

1. 主线程先恢复原 25 项回放的完整原 XML/ledger与双树 dump，把原 6 项按 exact classname/testcase保存；普通、Ast lazy、Stub lazy、LT golden 不互相代替。不能用以上源码入口猜历史失败 selector。
2. 顺序实施入口是共享 `materializeFields → appendPreparedConstructor`。两 builder 的原成员遍历无需各补排序；render 阶段也不应排序掩盖实际对象图 mutation。
3. 要求语义职责分别给出 native **raw primary AST** 与 **反糖完成 AST** 的成员列表、节点 kind、原/新 constructor 身份。若 RAW 产物应保留 primary 原位，则字段物化只应追加字段，显式 primary 的原位不应在这里变化；若完成 native 产品确实生成新的普通 constructor并追加，则应由正式完成阶段提供明确的结构产品与调用入口，不能把同一原 primary 的 remove/add 当作该过程的完整实现。
4. `finalizeImplicitConstructorDeclarations` 中的隐式默认 constructor 策略与显式 primary 字段策略分别审查。没有显式构造时的 native 隐式尾部追加证据，不能自动授权移动已有显式 primary；也不能因 Kotlin primary 排首就把仓颉隐式默认构造器移首。
5. primaryFields 的图/annotation seal、首 declared-primary、static 参数排除、duplicate diagnostics、field type/source/owner/双向关联以及重复调用检查继续保留。修顺序不能提前物化 macro carrier，也不能读取 lazy body或用同名字段替换身份绑定。
6. 旧 primaryForms 的 `prop` 金样必须经过真实仓颉字段 kind/status及当前阶段的证据审查。原 `primaryConstructorForms.cj` 正文保留；不能为通过 golden 回退成 Kotlin property，不把新旧对象种类差异当纯排版。
7. 从 KotlinFrameworkMapper角度：共享 string helper 的 owner可明确实施；constructor 的当前重排**没有直接 Kotlin counterpart**。本报告不签发“100% framework parity ACCEPT”，也不关闭原 6 项、原70项/P0–P10或 SOURCE/正式消费余额。

## 后续验收输入（本次未执行）

主线程在 Linux 恢复后使用相同冻结 SHA/实际输入与原选择器，独立记录：原25逐例、原6原断言、compare-all逐339输入；unterminated 两份 raw dump与两树 template子节点；primary raw / 字段物化 / 正式construction三个时点的对象顺序与身份；普通与lazy的body身份。金样检查与两树一致性分别统计，二者都不能替代正式 SOURCE/CJO消费验证。

报告写入前工作树 HEAD仍为 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`。已观察主线程另有未跟踪 Linux 脚本，本 mapper不修改它们；不把并行产生的文件算作自己的变更。
