# PR17 parser：KotlinParityGatekeeper 设计审查（2026-11-30）

> 接续范围说明：本文前四项检查保留为 `f3bc1bad4` 时提出 string helper 方案的历史审计。2026-11-30 接续到 `76f693287` 后，用户明确取消本任务的 string helper 实施，native 恢复值/raw 表示差异不扩 scope。下文“追加 gate”是本次有效结论；旧 S-F/S-S 条件和旧 golden 修改建议不作为这次 journal 两行修复的放行前提，primary 的独立语义门仍保留。

角色：KotlinParityGatekeeper。审查对象是主线程准备实施的 PSI/LT string 共用转换设计；本轮没有取得新生产补丁，不签发实现已通过的结论。

## 输入与证据身份

- 工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`；读取开始、报告写入前 HEAD 均为 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`。
- 已先读根 `AGENTS.md`、`validation/pr17-resume/parser-kotlin-mapping-20261130.md`、`validation/pr17-resume/parser-official-authority-20261130.md`；补读 `CLAUDE.md` 和 `D:/code/intellij/cangjie/.agents/skills/kotlin-cangjie-frontend-parity/SKILL.md`。本轮遵守用户指定的只读生产范围，唯一写入是本报告，使用 apply_patch。
- Kotlin 固定对象：`3c7a5041f238102285764d370665f56f587f9dc4`，参考仓库 `D:/code/intellij/cangjie/external/kotlin`。下文 K 路径和行号来自该对象的 `git show`，不使用 floating HEAD。
- 官方固定对象：`14276740ffec1262b81b6b5236b1d840af270b37`，参考仓库 `D:/code/intellij/cangjie/external/cangjie_compiler`。下文 N 路径和行号同样来自固定对象。
- C 路径表示本工作树相对路径；K/N 路径表示上述固定 Git 对象内路径。当前源码、固定上游实现、Authority 的既有二进制观察、尚待执行的验收要求分别陈述。
- 没有运行 Gradle、cjc、本仓 parser 或行为测试，没有修改生产、fixture、golden，没有提交或推送。Authority 已运行的 cjc 观察是引用输入报告，不是本 Gatekeeper 的新执行结果。
- 原冻结窗口 `validation/raw-parameter-grammar-frozen-replay/` 的原六项完整 key/断言和双 dump 仍未由输入报告取得；本次不拿其它 XML、其它 SHA 或静态推导填补历史执行余额。

## 检查一：固定 Kotlin 的字符串 owner、helper 与调用形状

**设计方向允许进入主线程实施：共同合并职责归属 raw-cfir-common 的 AbstractRawCfirBuilder。当前设计仍为 NEEDS_REVISION；不能据此宣称 100% framework parity ACCEPT。**

### 必须保留的对位

| 职责 | 固定 Kotlin 对位 | 本仓设计要求 |
| --- | --- | --- |
| 共享转换 owner | K:`compiler/fir/raw-fir/raw-fir.common/src/org/jetbrains/kotlin/fir/builder/AbstractRawFirBuilder.kt:346–416` | C:`cfir/raw-cfir/raw-cfir-common/src/org/cangnova/cangjie/cfir/builder/AbstractRawCfirBuilder.kt`，成员扩展 `List<T?>.toInterpolatingCall`，返回 `CfirExpression` |
| 节点分类合同 | 同 K 文件 `96–99`，四个 protected abstract 节点 predicate | quote/prefix、literal entry、escape entry、short/long entry 的判定留在树访问职责；共享 owner 不依赖 PSI 或 FlyweightTree 的具体实现 |
| PSI 分类实现 | K:`compiler/fir/raw-fir/psi2fir/src/org/jetbrains/kotlin/fir/builder/PsiRawFirBuilder.kt:122–135` | `PsiRawCfirBuilder` 对应判定；不能在 Visitor 单独持有第二套合并逻辑 |
| PSI 调用点 | 同 K 文件 `3017–3024`，`entries.asList().toInterpolatingCall(base, convertTemplateEntry, prefix)` | C:`PsiRawCfirBuilder.Visitor.convertStringTemplate` 消费真实 entries，以整个 template 为 base，callback 只转换 entry 内表达式 |
| LT 分类 owner | K:`compiler/fir/raw-fir/light-tree2fir/src/org/jetbrains/kotlin/fir/lightTree/converter/AbstractTreeRawFirBuilder.kt:23–26,44–57` | 判定在树抽象 owner 的对应层；不能把此方法误记为 Kotlin AbstractLightTreeRawFirBuilder 的实现 |
| LT 访问 owner | K 同目录 `AbstractLightTreeRawFirBuilder.kt:21–25,45–47`，继承 AbstractTreeRawFirBuilder，getChildren 委托上游 utility | 当前 C:`AbstractLightTreeRawCfirBuilder` 直接继承 AbstractRawCfirBuilder、位于 lightTree 根包，是已有结构差异；若沿用此位置，须明确记录对位未完成，不能给全层级 ACCEPT |
| LT 调用点与表达式 helper | K 同目录 `TreeRawFirExpressionBuilderProxy.kt:941–958`，`convertStringTemplate` 调 shared owner；`Node?.convertShortOrLongStringTemplate(errorReason): Collection<FirExpression>` | 当前 C:`LightTreeRawCfirExpressionBuilder.convertStringTemplate` 是职责对应点；entry 转换 helper 属 LT 表达式层，公共层不访问具体 child tree |
| LT 子节点 utility | K:`compiler/frontend.common/src/org/jetbrains/kotlin/util/LightTreeUtils.kt:12–16`，按实际 count 返回 children | 不得将本仓 `LightTreeUtil.forEachChildren(tree receiver)` 或基类 `node.forEachChildren` 冒称为该方法；前者不滤 typed error，后者会滤 error/trivia |

固定 helper 的控制结构是：逐 entry 分类 → literal/escape 建 part 并累计字符串 → 表达式 callback 返回 collection → 缺表达式与未知 entry 建 error → 设置整个 template source → 仅在无表达式且无 error part 时折叠成 literal。`null` 节点可按上游跳过，**非 null 插值 entry 中表达式缺失不能跳过**。

K 的签名为 `convertTemplateEntry: Node?.(String) -> Collection<FirExpression>`，另有独立 `prefix: () -> String`。名字本地化、`FirExpression` 对应 `CfirExpression` 可直接对位。仓颉没有获证的 Kotlin 多美元 prefix 语义，不得导入；若裁剪 prefix 参数，要在方法对照中标明语义裁剪，不能偷偷拿 prefix callback 传闭合状态、raw value 或错误筛选策略。没有依据增加泛用 adapter/shim、恢复专用第二入口或独立合并 utility。

### CfirStringInterpolation 的语义适配边界

K `buildStringConcatenationCall/argumentList.arguments` 在本仓适配为 `buildStringInterpolation/parts` 有现成目标模型：C:`cfir/cfir-tree/gen/org/cangnova/cangjie/cfir/expressions/CfirStringInterpolation.kt:20–27`。N:`src/Parse/ParseAtom.cpp:338–360` 保存 `StrInterpolationExpr/strPartExprs` 并挂在字面量 `siExpr` 上，证明仓颉有自己的插值表达式产品；这不证明两种 AST 形状逐字段相同。

可接受适配是保留 ordered parts、表达式/error part、整个 template 与各 part 的 source，并继续消费现有插值解析与类型检查产品。C:`cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/body/CfirExpressionsResolveTransformer.kt:4952–4982` 已有 parts 转换、错误类型传播与 ToString 约束。不能用 Kotlin 拼接调用的虚构 callee 替换它，也不能在 raw helper 提前模拟调用/求值或吞掉错误以便 literal 快路径成立。

### 框架阻塞条件

1. **S-F1：owner/helper 分叉。** helper 在 PSI/LT utility、顶层 helper 或新 facade；PSI 仍走 `!hasInterpolation() → stringContent`；LT 仍有独立 `joinToString`。任何一项存在均拒绝。
2. **S-F2：错误被抹去。** 保留 `mapNotNull { entry.expression?... }`、`findFirstExpression == null` 就不加 part，或把未知非 null entry 静默忽略，使错误输入折叠成正常 literal，均拒绝。当前两入口分别在 C:`PsiRawCfirBuilder.kt:2488–2499`、C:`LightTreeRawCfirExpressionBuilder.kt:292–304` 存在此问题。
3. **S-F3：虚假全框架通过。** 只增加同名 helper，而新 predicate/helper owner、LT converter 包/类分解、继承层级仍不对位，或没有逐项说明已证明的仓颉语义差异，就拒绝“100% 对齐”结论。既有缺少 AbstractTree/proxy 分解不能由字符串行为一致自动豁免；本轮也不授权无关生产重构。
4. **S-F4：改抽象来绕合同。** 为旧调用方增加默认 predicate、拓宽 nullable、隐藏原 entry 错误或提供兼容入口，没有固定 Kotlin 对位及真实仓颉语义必要性，均拒绝。

## 检查二：官方载荷、规范化及保存阶段

### 必须区分的三个字符串量

| 时点 | 固定官方证据 | 审查合同 |
| --- | --- | --- |
| 合法单行 token/STR 原文 | N:`src/Lex/Lexer.cpp:1040,1054,1068`，合法内容以开引号后一字节起、止于真实闭引号前 | 源码拼写包含 escape 文本，不含合法分隔符；完整 source 仍保存原分隔符与位置 |
| 原未闭合 fixture 的 token/STR | N 同文件 `1056–1058,1077–1096`，以 pStart 到 pCurrent 保存单个 STR | 开引号属于恢复载荷；恢复末端不包含 LF/CRLF，不伪造闭引号 |
| AST rawString 与 stringValue | N:`src/Parse/ParseAtom.cpp:249–269`，`rawString=value`，`stringValue=Normalize(value)` | 原文与规范值独立。Normalize 不删除恢复开引号，不能把 rawString 当成已规范化值 |
| 官方 CJO 写入与加载 | N:`src/Modules/ASTSerialization/ExprWriter.cpp:233–242` 写 `lce.stringValue`；`ExprLoader.cpp:141–151` 读 strValue 并计算 codepoint | writer 保存规范值；该 loader 函数没有再次 Normalize。保存顺序不授权在任意原始值上重复解码 |

**原 `unterminatedString.cj` 固定值合同：** ASCII 13 字节，首字节 `0x22`，其后 12 个字母 `unterminated`；JSON 值为 `"\"unterminated"`。这是该恢复输入的官方合同，不是合法字符串规则。Authority 的既有 cjc 1.1.3 观察给出表达式范围 `5:12 → 5:25`，缺引号主诊断范围 `5:12 → 5:26`，保留函数闭合 `}`；两个末端不得混用。Authority 明确没有证明发行 exe 与固定源 commit 的构建身份相同。

因此，**单纯改成 entries 并按 K 无条件跳过 quote 仍然不合格**。PSI entries 不包含 OPEN_QUOTE；LT 即使包含 quote 也会被 K predicate 跳过。共同 helper 必须根据真实 template 词法/闭合事实执行仓颉恢复载荷投影，并在两端使用同一规则。不能依赖“第一个/最后一个 child 必然是引号”、对 template 任意 trim、给 fixture 名加分支或两端分别截字符串。额外读取闭合/恢复事实若需要新增抽象，必须给出仓颉语义必要性及与既有节点访问抽象的关系；本报告不发明一个未经审查的 Kotlin helper 名称来批准该差异。

### 当前本仓的规范化位置已经可核

- C:`PsiRawCfirBuilder.kt:2481–2496` 把 `psi.stringContent` 或 `entry.text` 放入 STRING value；C:`LightTreeRawCfirExpressionBuilder.kt:284–308` 保存 `child.asText()` 或拼接结果。合法 escape 的 raw payload 目前是原始拼写，没有看到这两处先解码。
- C:`cfir/cfir-common/src/org/cangnova/cangjie/cfir/CfirStringLiteralValueNormalizer.kt` 的 `normalizeSourceLiteral` 从完整合法 source 去分隔符、处理 raw/multiline，再解码。它要求真实 closing delimiter，未闭合输入返回 null，不能拿它当恢复值兜底，也不能把不带分隔符的任意 part 当完整字面量传入。
- C:`cfir/cfir-tree/src/org/cangnova/cangjie/cfir/expressions/CfirCjmpLiteralConstant.kt:45–61` 对源码 literal 从 source 求规范比较值；对 `CjBinarySourceElement` 使用已恢复的 value，注释明确禁止重读二进制调试文本。
- C:`cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/source/CfirSourceGraphProducer.kt:827–835` 对有 source 的 STRING/JSTRING 从 source 求规范值；无 source 时使用 literal.value。这条分支不等于“当前 raw value 处处已规范化”。
- C:`cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/cjo/CjoCanonicalSourceEncoder.kt:150–157` 将 SOURCE literal text 传入 metadata；`CjoPackageWriter.kt:925–932` 直接保存 metadata literal.value。保存前必须已经是规范值，writer 没有解码职责。
- C:`cfir/cfir-tree/src/org/cangnova/cangjie/cfir/renderer/CfirRenderer.kt:911–920` 直接把 value 包在展示引号内，没有对 payload 做 escape 编码。因此看到 dump 的 `\n` 文本不能推断它是运行值换行；需要直接核对 payload 字符/字节。

### 阶段阻塞条件

1. **S-S1：载荷与换行错误。** 新 helper 输出只有 `unterminated`、空值、丢末字母、包含恢复末尾换行，或源范围吞掉后续 `}`，均拒绝。原值的开引号必须保留；诊断仍由原解析 publication 产生。
2. **S-S2：LT typed error 与 trivia 合同缺失。** K PSI 输入 entries，LT 输入全部 children；K shared helper 的 `else` 会产生 error part。本仓的恢复 typed error 与 trivia 若作为未知 entry 直接输入，会把该原例变成插值 error；若使用基类过滤，则又可能丢失 entry 内必要错误。必须先提供 PSI/LT template 直接 children 的类型、文本、范围、父归属，说明外围 parser 缺引号诊断如何与 entry 内缺表达式区别。未给此证据，拒绝“直接 children 原样照搬就能等价”及“所有 error 都过滤即可”的结论。
3. **S-S3：二次 decode 或契约漂移。** 不能机械移植 K 的 `escapedStringToCharacter` 后继续把同一个已解码 value 当 raw 再 Normalize，也不能以恢复 case 为由悄悄改变所有合法字符串 raw golden。主线程须冻结 source、raw payload、规范值、CJO 载荷四列。可以保留现有 raw 拼写并在既定规范化边界得到 stringValue；若把规范化移到 shared raw helper，则属于跨消费者合同变更，必须同时证明所有后续消费者与无 source/二进制路径只使用规范值。不是加一个 compatibility flag 后任选两条解码链。
4. **S-S4：错误判定与值解码混淆。** escape part 保存原文不等于合法性无需检查；合法性/诊断仍须符合真实仓颉词法规则。不得导入 Kotlin escape 表或单 UTF-16 Char 限制。N:`src/Basic/StringConvertor.cpp:153–168,175–207` 按 Unicode codepoint 转 UTF-8；单纯套 K character decoder 不能证明仓颉 `\u{...}` 与非 BMP 值正确。
5. **S-S5：误把恢复值送入正常保存产品。** 修复错误 AST 的载荷不等于允许带诊断的源码产生正式 SOURCE/CJO。当前 normalizeSourceLiteral 对缺闭引号拒绝是正常保存产品的边界，不能新增失败时回取 raw/value/空串的兜底。
6. **S-S6：过度外推。** 不能由原 ASCII 单行见证批准所有 malformed/raw/multiline/JString 或已有插值的未闭合输入。官方 LF/CRLF 与孤立 CR 的区别已有 Authority 证据；EOF、空未闭合、后续声明及多行/raw 模式须按各自实际词法规则验证，不能一律用 trimEnd 或 endsWith 判定。

在现有 raw 拼写合同下，仅 `unterminatedString.txt` 的载荷预期会需要独立修订：旧 golden 不含恢复开引号，不能继续作为官方期望。本报告未修改它，也不批准批量重写合法 escape golden。准确渲染结果必须由新补丁的实际 dump 给出；上述值合同不是新 dump 的执行记录。

## 检查三：primary 共享字段与 constructor 排序的独立语义门

**状态：HOLD。字符串 owner 收敛、两树比较通过、Authority 给出官方 append 顺序，均不自动批准 primary 旧 golden 或共享字段断言修订。**

### 已核的两种表示与阶段不能混为一谈

固定 K 的 raw 声明链是 primary → 参数 property → body：PSI `extractSuperTypeListEntriesTo` 在 `1267` 添加 primary，`visitClassOrObject:1952–1969` 添加 val/var property 后 body；LT `TreeRawFirDeclarationBuilderProxy.kt:714–748` 同样排序。K 没有在该链末尾 remove 原 primary 再 append 的 helper。

固定 N 的 parse 顺序保留原 body declarations；脱糖在 `src/Sema/Desugar/DesugarInTypeCheck.cpp:153–185,242–280` 追加成员参数 VarDecl，再追加独立 FuncDecl init，原 PrimaryCtorDecl 不被该代码移走。官方顺序是原成员（含原 P）→ F → G。官方 init 的执行顺序另为 leading super（若有）→ 成员参数赋值 → 用户正文（同文件 `672–682`）。原 fixture 注释所称正文末尾才追加赋值没有语义效力。

当前 C 以一个 CfirConstructor 表示 primary，字段物化器在 C:`cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/PrimaryConstructorParameterFields.kt:39–55,107–110` 追加字段后调用 C:`ImplicitConstructorDeclarations.kt:74–79` 的 `appendPreparedConstructor`；后者 remove 同一个 constructor 再 add。这不是官方“保留原 P 并创建 G”的逐对象照搬，也没有直接 Kotlin counterpart。

PctorRect 当前列表操作可静态推出：`[primary, area] → [primary, area, widthField, heightField] → [area, widthField, heightField, primary]`。原 ordinary/lazy golden 是 `init → prop width → prop height → area`。其中 **field 对 property、追加字段位置、移动 constructor 位置** 是三个独立变化，不能统称 renderer 排序。

### 必须独立解除的阻塞

1. **P-G1：阶段与表示未证明。** 必须明确 raw、字段物化完成、正式 construction、最终 SOURCE/CJO 各时点表示 P 还是 G；若用一个 CfirConstructor 合并两者，须证明源码身份、symbol、参数/字段关系、body 与来源保留。Authority 仅说明官方 G 在末尾，没有替此合并签发框架等价结论。没有表示证明，拒绝移动原 primary 的 raw 断言变更。
2. **P-G2：真实字段语义未逐项核验。** let/var 成员参数才派生字段，普通参数不派生；字段 kind/status/访问性/注解与参数字段双向绑定必须独立核验。不能为旧 `prop` golden 回退为 Kotlin getter/setter/backing-field property，也不能只把文字 prop 换 field 后放行。
3. **P-G3：原共享字段断言被削弱。** C:`cfir/raw-cfir/light-tree2cfir/test/org/cangnova/cangjie/cfir/lightTree/PrimaryConstructorMemberFieldRawCfirTest.kt:251–300` 的 `288` 明确断言 `originalDeclarations + generated == declarations`。当前首 primary 被移动与此直接冲突，属于对象列表契约；禁止替成无序比较、按名字排序或只验证存在。修订前必须证明该断言所测阶段确应采用 G 投影，并重新约束未生成成员相对顺序、constructor 唯一对象、字段参数身份及普通/lazy body 身份。
4. **P-G4：错误恢复 fixture 被当合法见证。** 上述 Boundary 输入同时含多个 primary、STATIC 成员参数、成员后普通参数等；官方 TypeChecker/Parser 的负面约束已在 Authority 报告列出。它测原始字段边界，不等于合法程序脱糖证明。选择首 primary 生成字段不能被解释为第二个 primary 已语义接受，不能以该输入的列表变化批准全部合法 golden。
5. **P-G5：默认构造器与执行顺序混淆。** 原 primaryConstructorForms 的 PctorSub 已有普通实例 init，PctorEmpty 有显式零参数 primary；原 15 个类型不应额外获得默认实例构造器。必须保留普通 init、重载和泛型 owner；不得因无 primary/无成员参数就合成第二个 init。不得把 declaration 末尾排列解释成参数赋值在用户正文之后。
6. **P-G6：测试身份及正式边界证据缺失。** 先恢复原六项完整 key/selector/断言及受测 SHA，再分账记录 ordinary、lazy AST/stub、LT、shared-field completion。primary 修改还须给出 raw/字段物化/construction 的顺序与对象身份，以及正式 SOURCE/CJO 消费证据。不能只更新 golden 后跑新 selector 宣称原失败已关闭；本轮没有这些新证据，保持 HOLD。

PctorCounter 与 PctorNamed 的官方 assignment 先后已有源码及 Authority AST 摘录，足以否定旧注释，但没有本轮运行值证据。默认 init 的官方 role 排除条件与本仓 COMMON/SPECIFIC/interop 条件需另按合并阶段核验；不能从 native 函数旁注批准本仓额外 SPECIFIC 排除。

## 检查四：主线程下一版需要提交的验收输入

以下是解除门的要求，本 Gatekeeper 没有执行这些命令或验证：

1. 新补丁的模块/包/文件/类/成员扩展/predicate/callback 对照；所有偏离固定 K 的项目附明确仓颉语义依据。shared helper 是两端唯一合并与错误折叠路径。
2. 原未闭合 fixture 的两端原始 template children、raw payload 字节、表达式 source 范围、诊断范围与后续 `}`；同输入原普通/lazy 与 compare selector，lazy 通过不替代正常正文。
3. 合法 plain/empty、escape、`\\n` 与 `\n`、Unicode（含非 BMP）、插值缺表达式、raw/multiline/JString 的 source/raw/规范值/保存值证据。`\\n` 一次规范化后必须仍为反斜杠和 n，不能被第二次解码变成换行。无 source 和二进制来源独立核验。
4. primary 修订单独给出源文不变的证据、逐类 field/status/constructor 顺序与身份对照、普通/lazy body 身份、旧原断言的必要性说明；不得混入字符串修复默认放行。
5. 原受测集合与受测 SHA 绑定，逐输入保留结果。交接里的原 25/原 6、338/339 是历史记录；本轮没有新增计数，不关闭原 70/P0–P10 或正式 SOURCE/CJO 消费余额。

最终门状态：**字符串共同 owner 方向可实施，框架与保存合同尚未 ACCEPT；primary golden/共享字段排序保持独立 HOLD。** 后续主线程应按阻塞编号提供补丁与证据，再请求复审。本轮交付范围仅此设计报告。

## 追加 gate：55ad08002 零宽恢复词元与 source-token 台账

**静态代码门：ACCEPT，范围仅限这两行修复。** 它保留 parser 对 synthetic 恢复词元的消费与报错，排除的是无源码宽度的 capture，不是恢复词元本身。需要按真实生产路径保留回归证据，不需要修改正确 fixture；本 gate 没有新跑 production test。

### 接续提交与证据边界

- 本轮读取 HEAD：`76f693287448722c62d081c44802f11468152dc8`；本地对象可解析，`git merge-base --is-ancestor 55ad08002 76f693287` 成功。本轮没有 fetch/重新核远端，也不把用户所述 latest 扩写成远端额外状态断言。
- 审查补丁：`55ad080025f8c6fb21ea10ca41def1cbfcdbb89b`，parent 为 `f3bc1bad4`；只有 C:`psi/src/org/cangnova/cangjie/parsing/SemanticWhitespaceAwarePsiBuilderImpl.kt` 增加一行解释及一行 guard。guard 位于 `recordCurrentTokenEndOffset:361–370`：`if (type == CjTokens.DANGLING_NEWLINE && tokenText.isEmpty()) return`。接续 `76f693287` 仅更新 handoff 文档。
- 下列 C 行号以此次 `76f693287` 工作树为准；K/N 仍是前述两个固定对象。
- `docs/cjmp-framework-handoff-20261117.md:105` 记录候选覆盖类回放：原 PSI 普通、AST lazy、stub lazy、LT 共 4/4，compare-all 339/339，原 golden 不变，SDK 1.1.0 对原文件仍报未闭合单行字符串。记录的环境为 Temurin 21.0.13+9、SDK 1.1.0、冻结 Gradle 运行依赖；不能写成新 remote 整套 production 重建已验收。
- 该记录的归档为 `unterminated-string-recovery-evidence.tar.gz`，SHA-256 `7f1eeefd843966195b643ecb43f446877700d80a06c2cb887eecae6943c854a1`。本地本轮没有取得并独立核验该完整归档，4/4 与 339/339 是接续文档的既有执行记录，不是本 Gatekeeper 的实跑结果。
- 已核 `55ad08002^` 与 `76f693287` 的原 fixture blob 相等：`unterminatedString.cj` 为 `e7b3ef364b1f7abc26248d436f66f7c658e26ec9`，`.txt` 为 `7e59b684603e2af3542f4e858c395d57cd27e2cb`。两提交间这两个文件、MacroParsingJournal 和 CjLexicalSourceInput 无 diff。

### 追加检查一：原台账不变量与 rollback

C:`MacroParsingJournal.kt:165–182` 原合同完全保留：

1. `captureSourceToken` 仍要求 `offset in 0 until endOffset` 且 `endOffset <= inputLength`，实际源码 capture 必须非零宽。
2. `sourceTokenAt` 仍要求有实际 parser capture，并核对冻结词法 token 的 endOffset 与 kind；没有按猜测长度、消息、位置重建 source-token 身份。
3. `Change.SourceToken` 的撤销仍在 `419–420`；`freeze:434–476` 仍验证输入、按真实 capture 发布所需 source-token 身份。没有放松 journal invariant 或 freeze 校验。
4. C:`SemanticWhitespaceAwarePsiBuilderImpl.kt:58–66,94–100` 的 marker checkpoint、precede 和 rollback 仍恢复原 `lastConsumedOffset`。零宽 guard 不产生 SourceToken change，也不更新 consumed end；真实 token 的 capture 与回滚不受该 predicate 排除。

修复前 synthetic `[p,p)` 被送进上述严格 require，违反了 capture 自身的非零宽合同；这两行在 producer 处区分控制词元和实际源区间，而不是把 require 改成允许零宽。C:`CjLexicalSourceInput.kt:32–52,92–118` 的全文重 lex 与 SDK 全 raw 序列核验仍保留 synthetic 项；因此不能表述为“从所有词法序列删除零宽 token”。移除的仅是 journal 的非零源码 capture 请求。

同 offset 的零宽 DANGLING_NEWLINE 后面仍有真实 NL：冻结 `tokens` 按词序收集两者，`indicesByStart` 按后出现的真实 NL 定位。`sourceTokenAt(p)` 必须匹配真实 NL 的 extent/kind，不能用 synthetic `[p,p)` 冒充它。guard 没有改动该定位规则。

### 追加检查二：非零恢复标记与其它真实词元

predicate 是 **DANGLING_NEWLINE 且 tokenText 为空**，不是“所有 recovery/error token”或“所有空文本”。

| 输入类别 | 此两行的静态行为 | 保留的约束 |
| --- | --- | --- |
| 零宽 DANGLING_NEWLINE | 只返回 capture helper；外层仍 advance | 不登记假源码区间，不更新 lastConsumedOffset |
| 非零 DANGLING_NEWLINE | guard 为 false，走原 capture | 非零 extent、输入范围、真实词法 kind 校验不被豁免；不承诺任何伪造非零输入会被接受 |
| 真实 NL/普通词元/UNKNOWN_TOKEN_START/BAD_CHARACTER | type 条件不命中 | 保留原 capture/诊断生产路径与 source-token 检查 |
| 其它非 null kind 的零宽文本 | 不命中此特例 | 原 capture 的非零 require 仍拒绝，不能扩大成 `if (tokenText.isEmpty()) return` |

本仓正常 lexer 的两个单行恢复分支会回推全部 LINE_TERMINATOR，属于零宽恢复见证；本轮没有运行或构造“非零 DANGLING_NEWLINE”测试。表中非零项是 predicate 的代码覆盖范围审查，不是新 lexer 行为记录。

### 追加检查三：正常换行、真实换行与 consumed end

C:`CangJieLexer.flex:245,550–553,567–570` 定义 LINE_TERMINATOR 为 LF/CRLF，单/双引号恢复均 `popState → yypushback(yylength()) → DANGLING_NEWLINE`；实际 LF/CRLF 未由该词元消耗。`713–715` 在外层/长插值词法状态返回真实 NL。

C:`SemanticWhitespaceAwarePsiBuilderImpl.kt:351–359` 调用 record helper 后仍执行 `super.advanceLexer()`，所以零宽 return 不会卡住 parser 游标、反复读同一恢复词元或额外吞字符。正常 NL 的策略在 `323–328`：skipNL 开启时按既有 SDK remap/rawAdvance 作为 trivia 忽略；关闭时由显式 advance 消费并 capture。该逻辑没有修改。

“换行仍被 capture”应区分两条已有链：全文 `CjLexicalSourceInput` 重 lex 始终收集真实 NL；journal 只登记 parser 实际显式消费的词元，skipNL 下不会把被忽略 NL 当作表达式实际 consumed token。因此不能要求每个 trivia NL 都更新 lastConsumedOffset，否则会改变现有 EOF/表达式区间合同。

C:`CangJieExpressionParsing.kt:107–125` 以 consumed end 确定表达式末端，以 syntaxErrorCount 判断 broken；C:`AbstractCangJieParsing.kt:753–758` 用最后实际消费末端报告 EOF 位置。synthetic 标记不更新 consumed end 与这些用途一致。真实闭引号、真实 NL、后续 `}` 的非零消费没有被 guard 删除。孤立 CR、EOF 及多行/raw 模式不得从 LF 原例外推新行为，本改动也没有改它们的词法规则。

### 追加检查四：固定 Kotlin synthetic 恢复与官方 Lexer

| 固定证据 | 对本次修复的约束 |
| --- | --- |
| K:`compiler/psi/parser/src/org/jetbrains/kotlin/lexer/Kotlin.flex:161`：`<STRING> \n { popState(); yypushback(1); return DANGLING_NEWLINE; }` | Kotlin 同样用回推换行后的 synthetic 控制词元恢复，不能把它当有换行文本的实际 token |
| K 同目录 `_JetLexer.java:797–802,847–848,911–915,1211`：token end=start+yylength，yypushback 缩回 zzMarkedPos | 完整回推使该匹配范围为零，下一次扫描重读换行；零宽是由词法状态协议产生，不是 fixture 伪造 |
| K:`compiler/psi/parser/src/org/jetbrains/kotlin/parsing/KotlinExpressionParsing.java:668–681` 与 `AbstractKotlinParsing.java:131–138` | parser 仍消费 DANGLING_NEWLINE 并 `errorAndAdvance` 报缺闭引号、完成 STRING_TEMPLATE；不能为台账免错而跳过这条诊断 |
| K 同目录 `SemanticWhitespaceAwarePsiBuilderImpl.java:156–170` | 原 builder 保留 SDK advance 委托，没有本仓 source-token journal；不能声称本仓新 guard 是上游已有的同名 journal 方法 |
| N:`src/Lex/Lexer.cpp:1036–1096`、`LexerDiag.cpp:149–162` | 官方遇终止符/EOF 报真实未闭合诊断，恢复 token/STR 不含末尾行终止符；诊断范围与 token 范围分别保存 |
| N:`src/Lex/Lexer.cpp:204–215` | pCurrent 指当前字符、pNext 已越过 LF/CRLF；官方不必另外返回 NL。不能强行把 native 的单 token 恢复改写成 Kotlin/PSI 的 synthetic+重 lex 布局 |

因此可对位的是 **恢复控制不冒充实际源码宽度、真实换行按原词法协议处理、保留真实报错与后续边界**。不能据这两行宣称 native/CFIR raw 字符串值表示已一致；原 native 开引号载荷与本仓 raw 表示的审计继续留档，本任务不改变该合同、不要求 string helper。

### 追加检查五：真实诊断 production 不被 capture guard 删除

C:`CangJieExpressionParsing.kt:1614–1619` 仍走原 `errorAndAdvance`。C:`AbstractCangJieParsing.kt:812–819` 仍创建错误 marker、推进恢复词元、完成错误；C:`SemanticWhitespaceAwarePsiBuilderImpl.kt:104–117` 的 `done/error` 仍创建 typed syntax error 并登记 syntaxErrorCount。零宽 source capture 不登记与零宽错误 production 仍存在是不同合同，不能将二者合并过滤。

C:`CjParsingErrorElementType.kt:27–45` 保留错误的左绑定、message、diagnosticOrder 和结构范围；LT publication 在 `CangJieLightParser.kt:239–253` 遍历错误树、恢复真实 producer 报告。PSI 在 `ParsingErrorReporter.kt:125–130` 要求实际 CjOrderedParsingErrorElement 的报告身份。UNKNOWN_TOKEN_START 的冻结 lexical report/source carrier 校验也未改动（同文件 `88–102,147–161`）。

静态上 guard 没有过滤错误、放宽 error reporter 或把 syntaxErrorCount 清零。接续文档的 SDK 未闭合诊断是 native 既有观察，不能替代本仓 typed error 的完整范围/次序控制测试；本轮不声称它们新实跑通过或与 native 的 DiagKind/范围完全相同。

### 追加检查六：回归门与 fixture 门

**应采用回归验证，不改变正确 fixture。** 旧 compare-all 失败已按接续记录由实际 journal 根因修复达到 339/339；这不是用新的 string literal 期望迁就输出。原 `.cj`/`.txt` 的 blob 保持不变，撤销把旧 string helper 方案或 native 表示差异作为本次 fixture 修订理由的要求。

本次两行影响的独立控制项，应先复用现有测试并核查接续归档是否已覆盖；已在同受测输入完成的项目不需无理由重复。本轮没有执行下列项目，也没有新写测试：

- `SemanticWhitespaceAwarePsiBuilderNLTest`：`ignoredNewlineRemappingRollsBackBeforeOpaqueConsumption`、`firstRootMarkerPreservesPhysicalStartAndRollbackRestoresConsumedEnd`、`completeFilesPreserveEveryLeafAndTheirPackageCarrier`、`eofAfterTrailingTriviaUsesLastConsumedNativeTokenEnd`。覆盖正常 NL、LF/CRLF 全叶文本、skip 开/关、rollback 和 EOF 末端。
- `CjParsingSourceInvariantTest`：`aKeywordCaptureMustRetainItsActualSdkExtent`、`remappedHardKeywordCannotClaimAnIdentifierSourceToken`、`skippedWhitespaceCannotHideTheActualDeclarationTokenStream`。仍须拒绝伪造 kind/extent 与把 grammar 词流伪装为 trivia；不能只验证恢复例不抛异常。
- `MacroParsingJournalMarkerTest` 与 `CjParsingDiagnosticOrderLifecycleTest.rollbackAndPrecedeRollbackRevokeReportsAndTheirReservedChildScope`：确认 capture/错误 production 的撤销身份及次序没有变化。
- `CangJieLexicalDiagnosticTest.lookaheadAndMarkerRollbackKeepOneDiagnosticForTheCachedLexicalToken`：保留真实未知字符载体及单次报告；用恢复 marker 的特例不能免除其它真实错误的检查。
- 若上述既有归档未覆盖本次专有边界，再由主线程补单/双引号 LF/CRLF 恢复、空未闭合、EOF、后续声明的定向见证，核 synthetic `[p,p)`、真实 NL `[p,q)`、typed error、lastConsumedOffset 与原两树产品。对非零 DANGLING_NEWLINE/其它零宽 token 的 guard 反例验证须区分伪造 SDK 输入与正常词法规则，不改原 fixture 语义。

追加 gate 的阻塞条件限定为：扩大 guard 至真实/nonzero token，删除 synthetic 的 SDK 消费，放宽实际 extent/kind/full-input 校验，损坏 NL remap/rollback 或 typed error publication，或者宣称未执行的生产测试通过。当前提交静态未出现这些改动。接续记录的 4/4、339/339不自动覆盖上述全部独立控制项，也不关闭 primary 尚余 5 项、LSP、Linux 全量或正式 SOURCE/CJO 的其它余额。

**本次有效结论：55ad08002 的两行 journal 修复静态 ACCEPT；原字符串 fixture 保留；新增控制项回归状态为本轮未执行，既有回放按 76f693287 handoff 引用。string helper 不实施，native/raw 表示差异仅历史审计，primary 仍走独立语义门。** 本轮唯一写入为同一报告的接续说明及追加 gate；未改生产、fixture/golden，未跑 Gradle/cjc/production test，未提交或推送。
