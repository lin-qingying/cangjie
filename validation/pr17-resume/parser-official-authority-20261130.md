# PR17 parser 官方语义证据（2026-11-30）

角色：CangjieSemanticsAuthority。按 `kotlin-cangjie-frontend-parity` 技能进行官方语义考证。本文件只交付语义边界，不代替 KotlinFrameworkMapper / KotlinParityGatekeeper 的框架审查。

## 输入、对象与审查边界

- 本仓工作树：`C:/Users/lin17/.codex/worktrees/cjmp-pr17-regression/cangjie`；实际 HEAD 为 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9`。
- 已读根 `AGENTS.md`，以及 `docs/cjmp-framework-handoff-20261117.md` 最新云端接续与分析/前端段落。该 handoff 第 93–97 行记录 parameter grammar 的剩余 primary 普通/lazy、字段顺序及 `unterminatedString.cj` 两 parser 比较问题；这只是定位信息，不是语义依据。
- 官方只读参考仓库：`D:/code/intellij/cangjie/external/cangjie_compiler`。
- 唯一官方语义对象：`14276740ffec1262b81b6b5236b1d840af270b37`（commit，2026-05-14，`!1689 merge 14216_revert into release/1.1`）。实际官方 checkout HEAD 为 `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc`，不能用 checkout 文件的行号冒充固定对象。
- 下文所有官方路径和行号均来自 `git show 14276740ffec1262b81b6b5236b1d840af270b37:<path>`；检索使用同对象的 `git grep`。未切换或修改 external checkout，未读旧 golden 反推语义。
- 不改生产源码、fixture 源文或期望；未运行 Gradle、提交或推送。仅新增本证据 Markdown。官方实现足以确定本次两项行为，未调用 docs MCP。

原始 fixture 字节标识（本轮前后核对一致）：

| 本仓相对路径 | SHA-256 |
| --- | --- |
| `cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/recovery/unterminatedString.cj` | `8C8B9F3A38F335CDF10D5B28BB22B198FE1933FE9BACBF7AFD9C5253210F935A` |
| `cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/declarations/primaryConstructorForms.cj` | `7CCB9C8A76AEDBD064DC2979955CA2B3619EBEFF406292600F9F07452AE3E072` |

固定官方关键 blob（对象身份独立于 checkout）：

| 官方对象内路径 | blob SHA-1 |
| --- | --- |
| `src/Lex/Lexer.cpp` | `0aa5c1bec974e2474b9e598768cf7db4d47c7754` |
| `src/Lex/LexerDiag.cpp` | `b96d400913fa66f540595970c5cd1da250e83bec` |
| `src/Parse/ParseAtom.cpp` | `87d00d9c3f24c06f53840262ad2a9b62e675ed38` |
| `src/Parse/ParseDecl.cpp` | `34d20dce190776e2cf9ad784957e4c88488d0b09` |
| `src/Sema/Desugar/DesugarInTypeCheck.cpp` | `7b0c63b1b4bf694caac61a91b41e9af30e7a2afc` |
| `src/Sema/TypeChecker.cpp` | `b7806418d74a170165ecd4a2d5de0643efc4a120` |
| `src/Sema/Utils.cpp` | `8e35838cb1484b8fa9560751afb057998134cef5` |
| `src/Basic/StringConvertor.cpp` | `8b43835f69ed6a2dd021db840354733e80b8d064` |
| `include/cangjie/Option/Options.inc` | `d9a9d301d02a0024322bf1a43058fd99ecef0350` |

复查对象与行号的方法（PowerShell 7，仅输出，不写文件）：

```powershell
$nativeRepo = 'D:/code/intellij/cangjie/external/cangjie_compiler'
$nativeRef = '14276740ffec1262b81b6b5236b1d840af270b37'
git -C $nativeRepo cat-file -t $nativeRef
git -C $nativeRepo rev-parse "${nativeRef}:src/Lex/Lexer.cpp"
$line = 0
git -C $nativeRepo show "${nativeRef}:src/Lex/Lexer.cpp" |
    ForEach-Object { $line++; if ($line -ge 1036 -and $line -le 1096) { '{0}: {1}' -f $line, $_ } }
```

## unterminatedString.cj：未闭合字符串恢复

原文第 4–6 行为函数、`return "unterminated`、右花括号。第 5 行开引号位于列 12，内容结束后换行位于列 25。

### 固定官方实现的调用链

| 官方位置 | 可直接由代码确定的行为 |
| --- | --- |
| `src/Lex/Lexer.cpp:1958–1965`，`ScanSingleOrMultiLineString` | 非三引号路径调用 `ScanStringOrJString`，不是多行字符串。 |
| `src/Lex/Lexer.cpp:1036–1058` | 从开引号开始扫描；遇行终止符或 EOF 调 `ProcessIllegalToken` 并返回失败标志。 |
| `src/Lex/Lexer.cpp:1077–1096`，`ProcessIllegalToken` | 报未闭合字符串诊断，但 token kind 仍是 `STRING_LITERAL`；token value 和单个 `StringPart::STR` 均为 `std::string(pStart, pCurrent)`，包括开引号、排除行终止符。不是 ILLEGAL token，也没有合成闭引号。 |
| `src/Lex/Lexer.cpp:204–215`，`ReadUTF8Char` | `pCurrent` 指向当前字符，`pNext` 已越过它；CRLF 一次前进两字节。因此恢复时行终止符已经被扫描，不能声称官方必定另返回一枚 NL token。 |
| `src/Basic/Utils.cpp:120–131`、`src/Lex/Lexer.cpp:65–70` | 行终止符为 LF 或 CRLF；孤立 CR 不被这个判断识别为行终止符。 |
| `src/Lex/LexerDiag.cpp:149–162` | 主诊断范围是开引号到 `GetPos(pCurrent) + (0,0,1)`；非 EOF、非 JString 情况增加多行字符串 note。诊断范围与 token/表达式范围不是同一个末端。 |
| `src/Parse/ParseAtom.cpp:181–182,327–336` | `STRING_LITERAL` 进入 `ProcessStringInterpolation`；只有一个 string part 时仍建字符串 `LitConstExpr`。 |
| `src/Parse/ParseAtom.cpp:252–269` | `rawString=value`；`stringValue=StringConvertor::Normalize(value)`；begin 从 token begin 取，end 从 token end 取。 |
| `src/Basic/StringConvertor.cpp:175–207` | Normalize 处理转义/CR，普通开引号直接保留；没有删除未闭合字符串的开引号。 |

所以原例恢复的字面量值是包含开引号的 13 字节 ASCII 内容（JSON 表示为 `"\"unterminated"`），不是空串，也不是只有 12 个字母的 `unterminated`。表达式止于第 5 行列 25，未吞掉第 6 行的 `}`。这属于错误输入的官方恢复表示，不能泛化为合法字符串的去引号规则。

### 对照本仓源文本

以下均为本仓 HEAD `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9` 的路径/行号：

- `psi/src/org/cangnova/cangjie/lexer/CangJieLexer.flex:563–570`：双引号进入 STRING_DOUBLE；换行时 popState、pushback，并返回 DANGLING_NEWLINE。
- `psi/src/org/cangnova/cangjie/parsing/CangJieExpressionParsing.kt:1602–1619`：保留 STRING_TEMPLATE，遇 DANGLING_NEWLINE 报缺闭引号并结束该模板。此类 PSI 细分 token 不需要机械变成官方单个 token，但恢复的源范围、载荷与后续声明边界需要正确。
- `psi/src/org/cangnova/cangjie/psi/CjStringTemplateExpression.kt:104–127`：`stringContent` 无条件跳过 firstChild 和 lastChild，并未检查 lastChild 是否真的 CLOSING_QUOTE。
- `cfir/raw-cfir/psi2cfir/src/org/cangnova/cangjie/cfir/builder/PsiRawCfirBuilder.kt:2480–2486`：无插值时直接把 `psi.stringContent` 写入 STRING literal。
- `cfir/raw-cfir/light-tree2cfir/src/org/cangnova/cangjie/cfir/lightTree/LightTreeRawCfirExpressionBuilder.kt:279–309`：只收集 literal/escape entry 并拼接，不包含 OPEN_QUOTE。

两个 raw 入口都需要审查未闭合情况下的载荷合同；“两棵树相等”不能独立证明它们符合固定官方恢复。`stringContent` 对最后子节点的处理还依赖实际错误树形状，本轮没有运行本仓 parser，不能据静态读取冒称已实测 PSI/LT 各自的值或已确定全部分叉根因。

### 本轮 cjc 实测

实际工具：`C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie/bin/cjc.exe`。

```text
Cangjie Compiler: 1.1.3 (cjnative)
Target: x86_64-w64-mingw32
SHA-256: DFEBED3139AFE00EE642F75322AB82D1D97651A5E9F10EBF4F6D86ABAC061257
```

在指定工作树直接读取原 `.cj`，实际命令：

```powershell
$env:CANGJIE_HOME = 'C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie'
& "$env:CANGJIE_HOME/bin/cjc.exe" --dump-ast --dump-to-screen --diagnostic-format json `
    'cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/recovery/unterminatedString.cj'
$LASTEXITCODE
```

退出 1；JSON 为 Errors=1、Warnings=0，唯一 DiagKind 是 `lex_unterminated_single_line_string`，Message 是 `unterminated single-line string`。Location 为 5:12；MainHint.Range 为 5:12 → 5:26；附 `consider using multi-line string if you intended to include '\n' in string` note。

本次 stdout 的相关 AST 摘录（省略地址与无关节点）：

```text
FuncDecl: unterminatedString
  position: (1, 4, 1) (1, 6, 2)
  ReturnExpr
    position: (1, 5, 5) (1, 5, 25)
    LitConstExpr: String "\"unterminated"
      position: (1, 5, 12) (1, 5, 25)
      ty: Struct-String
```

这次观察验证了值、范围、函数闭合和单条诊断。发行二进制的版本/哈希与固定源对象分别列明；没有证明该 exe 正是从指定 commit 构建，不能将两者身份等同。

## primaryConstructorForms.cj：主构造器、字段及隐式构造器

### 语法与字段来源

| 官方位置 | 真实语义 |
| --- | --- |
| `src/Parse/ParserImpl.h:421–424` | 主构造器识别仅在 class/struct body。 |
| `src/Parse/ParseDecl.cpp:1044–1103` | 创建 `PrimaryCtorDecl`；名字必须符合当前类型身份；第 1067–1075 行选择 class/struct 主构造器参数作用域，第 1077 行标 CONSTRUCTOR。 |
| `src/Parse/ParseDecl.cpp:2558–2572` | 只有这两个主构造器作用域中的 let/var 参数才设 `isMemberParam`；var 设 `isVar`。普通参数不是字段。 |
| `src/Parse/ParseDecl.cpp:2537–2539` | 遇到成员参数以后再出现普通参数时诊断；普通参数必须排在成员参数前面。 |
| `src/Parse/ParserModifierRules.cpp:327–333,419–421` | 主构造器允许 const 与 public/private/internal/protected；成员参数修饰符另由 `ParseDecl.cpp:2581–2597` 按 VARIABLE 检查，不从构造器访问性替代推导。 |
| `src/Sema/TypeChecker.cpp:1606–1637` | 每个类型选第一个 PrimaryCtorDecl；多个 primary、构造器自身泛型、柯里化分别诊断；未脱糖时调用 DesugarPrimaryCtor。类型本身的 T 与构造器自身泛型是两回事。 |

`PctorGeneric<T> where T <: Any` 的 T 来自类型，第 141 行 primary 使用该 T，并没有给构造器新声明泛型参数。`PctorNamed` 第 52 行的 label 是普通参数；width、height 才是成员参数。`PctorPlain` 第 151 行 value 是普通参数；它不额外生成字段。`PctorEmpty` 第 161 行是显式零参数 primary，不能因参数列表为空当成“没有构造器”。

### 声明列表顺序和执行顺序必须分开

**解析 AST 的声明顺序**：`src/Parse/ParseDecl.cpp:1120–1174`（class）与 `1597–1632`（struct）逐项解析、`emplace_back`，保留源码成员顺序。该时点只有原始 PrimaryCtorDecl，没有成员参数派生的 VarDecl 或对应生成 init。

**脱糖 AST 的声明顺序**：固定 `src/Sema/Desugar/DesugarInTypeCheck.cpp`：

1. 第 153–185 行遍历参数，仅对 `isMemberParam` 且参数自身非 STATIC 的项创建字段。字段保留 let/var、类型、参数修饰符/属性/注解及 owner，第 180 行标 COMPILER_ADD/IS_CLONED_SOURCE_CODE；第 182/184 行按参数顺序追加到类型原成员列表末尾。
2. 第 242–280 行创建独立 `FuncDecl`，identifier 为 `init`，identifierForLsp 保留原类型名，标 CONSTRUCTOR/PRIMARY_CONSTRUCTOR；第 273/280 行在派生字段之后追加该 init。
3. 此代码不 erase 或移动原 PrimaryCtorDecl，原节点仍在其源码位置。因此官方脱糖成员列表为：**全部原成员（含原 PrimaryCtorDecl）→ 按参数顺序的生成字段 → 对应生成 init**。

**生成 init 内执行顺序**：第 647–687 行的调用顺序是：

1. 第 672 行处理 class 原正文最前面的显式 `super(...)`（第 138–150 行，若确实存在）。
2. 第 673 行处理参数；第 187–207 行按成员参数顺序把 `this.name = name` 加入新正文。
3. 第 675–682 行才把剩余用户正文克隆进新正文。

所以执行顺序是 **显式 leading super（若有）→ 成员参数赋值 → 用户正文**。原 fixture 第 21 行注释“在函数体末尾追加”与固定对象相反；该注释本轮保持原文，不能作为期望依据。

原例第 32–33 行 `PctorCounter(var count)` 因而先赋 `this.count = count`，再执行 `this.count = count + this.offset()`。第 52–55 行 `PctorNamed` 先赋 width、height，再执行用户的 label、height 赋值。成员列表尾部的字段/init 排列并不意味着其赋值在用户正文后执行。

### 隐式默认构造器

- 阶段证据：`src/Sema/TypeChecker.cpp:2086–2104` 先 `CheckPrimaryCtorBeforeMerge`，再 CJMP merge/interop，后 `AddDefaultFunction`。
- `src/Sema/Utils.cpp:224–243` 的 primary 检查针对 FILE 直接 class/struct；`246–260` 的默认函数入口也从 FILE 开始。
- `src/Sema/TypeChecker.cpp:2218–2227` 的 `HasCtorForTypeDecl` 检查任意 **非 STATIC 的 CONSTRUCTOR**，不是只检查 PrimaryCtorDecl。第 2231–2254 行对未 broken 的 class/struct，仅在无实例构造器时调用 AddDefaultCtor。
- `src/Sema/Utils.cpp:369–395` 用 push_back 追加默认 init。原始成员的相对顺序保留，不把默认 init 前置。
- `src/Sema/Utils.cpp:309–346` 创建无参 `FuncDecl init`，实例默认访问性 PUBLIC，标 IMPLICIT_ADD/CONSTRUCTOR/COMPILER_ADD，绑定类型 owner；它并非源码 PrimaryCtorDecl。
- 排除项按该对象的实际代码陈述：AddDefaultCtor 排除 ObjC mirror/synthetic wrapper；struct 的代码排除 COMMON；class 的代码排除 COMMON/JAVA_MIRROR。该函数旁注提到 specific 合并语境，不能仅据旁注声称函数直接检查了 SPECIFIC 位。

原 `primaryConstructorForms.cj` 的 15 个类型中，14 个有显式 primary；PctorSub 第 131 行已有普通 `init()`。**该文件没有一个类型应再获得隐式默认实例构造器。** PctorOverloads 有 primary 和另一个 init，合法形成两个构造器重载；普通 init 需自行初始化 let value（原第 114 行确实如此）。PctorSub 没有 primary，却已有实例 init，也不合成默认 init。

### 本轮原文 cjc AST 对照

使用上文同一个 SDK/target/exe，对原 primary 文件实际运行：

```powershell
& "$env:CANGJIE_HOME/bin/cjc.exe" --dump-ast --dump-to-screen --diagnostic-format json `
    'cfir/raw-cfir/psi2cfir/testData/rawBuilder/syntax/declarations/primaryConstructorForms.cj'
$LASTEXITCODE
```

退出 1；唯一诊断是 1:1 的 `sema_missing_entry`，Message 为 `'main' is missing`，Errors=1、Warnings=0。这是 driver 的可执行程序入口要求，不能写成“本命令零诊断”或“编译成功”。该窗口已经输出包含派生字段和生成 init 的类型 AST，没有观察到原文的构造器/字段语义诊断。为避免截断，另一次同命令将 stdout/stderr 在 PowerShell 内存中收集（8013 行），只输出类型直接成员的缩进层级与诊断；没有写 dump 文件。

下表按该 AST 直接成员顺序列出；P 表示原 PrimaryCtorDecl，G 表示它生成的 FuncDecl init，F 表示成员参数生成的 VarDecl，普通字段/方法保留原名：

| 类型（原 `.cj` 行） | 官方脱糖后直接成员顺序 |
| --- | --- |
| PctorRect（23） | P → area → F width → F height → G |
| PctorCounter（31） | P → offset → bump → value → F count → G |
| PctorNamed（49） | label → P → describe → F width → F height → G |
| PctorModNone（62） | P → get → F v → G |
| PctorModInternal（70） | P → get → F v → G |
| PctorModProtected（78） | P → get → F v → G |
| PctorModPrivate（86） | P → get → F v → G |
| PctorModConst（94） | P → get → F v → G |
| PctorMemberMods（102） | P → sum → F secret → F level → G |
| PctorOverloads（110） | P → 原 init（113）→ get → F value → G（111） |
| PctorBase（122） | P → value → F seed → G |
| PctorSub（130） | 原 init（131）→ value；无 P、F、G 或额外默认实例 init |
| PctorGeneric（140） | P → get → F item → G |
| PctorPlain（148） | stored → P → get → G；无 F value |
| PctorEmpty（160） | P → get → G；无额外默认 init |

PctorCounter 的 G 中，两个同层 AssignExpr 在 stdout 的顺序为：32:25–32:41（参数派生赋值），33:9–33:43（用户赋值）。这与固定源码第 673 → 675–682 行相符，不能解释成“用户修改最终被参数赋值覆盖”。

### 对照本仓的表示层

本仓相对路径及固定 HEAD 行号：

- `cfir/raw-cfir/raw-cfir-common/src/org/cangnova/cangjie/cfir/builder/AbstractRawCfirBuilder.kt:281–292,320–323`：成员后追加早期隐式构造器；是否应创建实际按非 static CfirConstructor presence 判断。
- `cfir/raw-cfir/psi2cfir/src/org/cangnova/cangjie/cfir/builder/PsiRawCfirBuilder.kt:1080–1098,4140–4178`：读取源码成员后调用共同 order helper。LightTree 对应 `LightTreeRawCfirDeclarationBuilder.kt:531–591`；普通/成员参数事实分别在 PSI 第 1761–1765 行、LightTree 第 1321–1327 行登记。
- `cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/PrimaryConstructorParameterFields.kt:39–55,72–110`：取显式 primary、按参数生成字段；第 107 行追加字段、第 108 行调用 appendPreparedConstructor；零成员参数的 primary 在第 51 行也调用该 helper。
- `cfir/providers/src/org/cangnova/cangjie/cfir/resolve/providers/macro/ImplicitConstructorDeclarations.kt:34–65,74–79`：在最终源码图按实例构造器/角色检查早期默认项；appendPreparedConstructor 移除同一 CFIR constructor 当前槽并追加同一对象，不创建第二个 constructor。

本仓只用一个 CfirConstructor 表示 primary 构造职责，而固定官方同时保留原 PrimaryCtorDecl 和新 FuncDecl init。因此比较时必须先声明比较的是原语法声明还是准备后的构造职责。如果按本仓已合并表示比较准备后职责，则原其它成员保持顺序、派生字段按参数顺序、唯一对应 constructor 位于末尾，与官方 G 的追加顺序一致；不能额外凭旧 golden 强行把它放在列表首项，也不能未考证就复制一份 constructor 充当原 P。该表示合并是否符合 Kotlin 框架职责由 Mapper/Gatekeeper 另审，本角色没有授予框架等价结论。

## cjc 可复验方案与尚未执行的补充控制

1. 复跑本文件两个已验证的 `cjc.exe --dump-ast --dump-to-screen --diagnostic-format json` 命令，保持原 `.cj` SHA 不变。先核 exe 路径、version、target、SHA-256；分别记录退出码、诊断对象与 AST。错误字符串应保持上述一个词法诊断及含开引号载荷；primary 原文件应区分 missing-entry 和真实语义诊断。
2. 需要 primary 零诊断/运行验证时，用 apply_patch 在独立临时证据目录写原 source 的副本和额外入口，原 fixture 不改。可追加 `main(): Int64 { println(primaryConstructorForms()); return 0 }` 后用 cjc 指定绝对输出路径编译；另输出 PctorCounter(1).value()、PctorNamed("a",1,2).height，检查原正文确实在成员参数赋值之后生效。本轮未执行此运行控制，不报告实际运行值。
3. 验证默认 init 时，另用 apply_patch 写独立对照：`class NoCtor { public func f(): Int64 { return 0 } }` 与 `struct NoCtorS { public func f(): Int64 { return 0 } }`；AST 应为 f → 默认 init。再加只含 static init 的对照，以及只含普通实例 init 的对照：前者仍需要实例默认 init，后者不再追加。显式零参数 primary 应生成对应 G，但没有额外默认实例 init。本轮没有把这些对照写成 fixture，也没有执行。
4. 错误恢复边界补充需分别生成 LF、CRLF、孤立 CR、字符串处 EOF、空未闭合引号及后续独立函数的见证。按固定 lexer 的终止符定义逐项核载荷/范围/后续节点；EOF 若同时缺函数 `}`，额外 parser 诊断须单独判断，不能要求所有变体均只有一条词法诊断。本轮只实测原始 fixture。

命令适配事实：固定 `Options.inc:232–241` 定义 frontend dump-tokens/typecheck，而本机发行版 `cjc.exe` 与 `cjc-frontend.exe` 的 `--typecheck` 探测均被拒绝为 invalid option；`cjc.exe -frontend` 也被拒绝。本轮这些失败只是参数探测，没有构造语义验证意义。`cjc-frontend.exe` SHA-256 为 `BDDC62C5BC67A4553F814EBC9B66B875E46BA84AA1B189FC7157EB98FAA42587`。不能交付未经该发行版验证的 `-frontend --typecheck` 作为可运行方案。本文件实际观察均来自上文成功识别参数的 driver 命令；固定 `src/Frontend/CompilerInstance.cpp:199–203` 也说明提前结束时可向屏幕 dump AST。

本证据中的二进制观察摘录经过选择，不是完整原始 AST 归档；未保存完整 8013 行 stdout 文件，不用本报告代替正式回归原日志/ledger。本轮语义结论依据固定 Git 对象及原文 cjc 的对应观察，未读取或修改旧 golden。

## 2026-11-30 补充：raw CFIR 字符串载荷与共享 helper 的边界

本补充继续只读本仓 `f3bc1bad4529b9a072fa295e8c7a00d2bf45a0e9` 与同一固定官方对象。只更新本报告，不修改源码、fixture 或期望，不运行 Gradle。这里必须区分 **源码字符、native token value、native AST stringValue、本仓 raw literal.value、已规范化 SOURCE/CJO value**。它们并非同一载荷层。

### 本仓 raw builder 保存词法内容；CJO 消费可以保存规范值

两条 raw 字符串路径的直接证据：

| 本仓位置 | 载荷合同的实际代码证据 |
| --- | --- |
| `PsiRawCfirBuilder.kt:2480–2503` | 无插值写 `psi.stringContent`，有插值的文字项写 `entry.text`；没有 Normalize、unescapedValue 或转义解码调用。 |
| `LightTreeRawCfirExpressionBuilder.kt:279–309` | literal/escape entry 都写 `child.asText()`；无插值按 entry 顺序拼接，同样不解码。 |
| `psi/src/org/cangnova/cangjie/parsing/CangJieExpressionParsing.kt:1636–1644` | REGULAR_STRING_PART 与 ESCAPE_SEQUENCE 各包装成相应 entry，包装不会改变文本。 |
| `psi/src/org/cangnova/cangjie/psi/CjStringTemplateExpression.kt:104–127` | 当前 stringContent 拼接 firstChild 与 lastChild 之间的节点文本；没有语义规范化。其错误输入下无条件排除 lastChild 的问题仍需与实际 error tree 对照。 |
| `psi/src/org/cangnova/cangjie/psi/CjEscapeStringTemplateEntry.kt:53–54` | 虽有 `unescapedValue = StringUtil.unescapeStringCharacters(text)`，上述两个 raw builder 均未使用它。不能因为这个属性存在就说 raw 已解码；它也不是官方 Cangjie Normalize 的证据。 |
| `cfir/cfir-tree/gen/org/cangnova/cangjie/cfir/expressions/builder/CfirLiteralExpressionBuilder.kt:31–45` | builder 把 value 直接传给实现，无隐式解码。 |
| `cfir/cfir-tree/gen/org/cangnova/cangjie/cfir/expressions/impl/CfirLiteralExpressionImpl.kt:25–34` | value 为保存的 `Any?`，没有值转换逻辑。 |

结论限定为这两条 **raw source builder**：有效字符串去掉外层引号后仍保留转义拼写；插值的文字项也保留拼写。`"\u{41}"` 的 raw value 不是 A，`"\\u{41}"` 的 raw value 保留两个反斜杠。三引号 raw value 目前还保留源码中紧跟开引号的起始换行。这里的 raw CFIR 不是 fixed native `LitConstExpr.stringValue` 的逐字复制。

也不能反过来说“所有 CFIR String value 永远都是 lexical”。现有规范化边界为：

- `cfir/cfir-common/src/org/cangnova/cangjie/cfir/CfirStringLiteralValueNormalizer.kt:11–44,61–108`：从**完整源码字面量**识别引号/井号，剥外层分隔符、处理多行起始换行，再规范化。不是对任意 entry text 的解码 API。
- `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/expressions/CfirCjmpLiteralConstant.kt:45–62`：SOURCE 注解比较从真实 sourceText 规范化；CjBinarySourceElement 的 value 已由 loader 恢复，不重新解析调试文本。
- `cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/source/CfirSourceGraphProducer.kt:827–860`：STRING/JSTRING 的 SOURCE payload 从完整 source 规范化，无 source 的值直接使用。这个步骤不改写原 raw literal.value。
- `cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/deserialize/CfirCanonicalSourceDecoder.kt:307–317`：native LitConstInfo.strValue 直接进入 Literal payload，另保留 string kind。
- `cfir/cfir-serialization/src/org/cangnova/cangjie/cfir/serialization/deserialize/CfirBodyDeserializer.kt:172–179`：载入 Literal 时字符串 value 直接取该 payload.text，不再 decode。所以 CJO 载入的 CFIR 字符串值可以已经是 semantic normalized value。
- `cfir/resolve/src/org/cangnova/cangjie/cfir/resolve/source/CfirSourceAdditionalCanonicalizer.kt:55–59`：尚未完成 lowering 的 CfirStringInterpolation 不被直接当作普通 SOURCE literal，要求 completed String lowering product。不能凭普通 literal 的 SOURCE normalization 推断每个插值 entry 已完成语义处理。

因此不允许在通用 `buildLiteralExpression`、copy/loader 或“所有 STRING”入口增加一次 unescape。它会同时影响不同阶段的载荷，尤其可能对 CJO 的规范值二次解码。普通 renderer `cfir/cfir-tree/src/org/cangnova/cangjie/cfir/renderer/CfirRenderer.kt:911–920` 只是给 value 加展示引号；展示结果或旧 golden 不是词法/语义合同的依据。

### 固定官方 Token / GetTokens / Normalize 的分工

补充官方对象身份：

| 固定对象内路径 | blob SHA-1 |
| --- | --- |
| `include/cangjie/Lex/Token.h` | `5de3e39fc65fce06fce078fb5006a9a1a1673c60` |
| `src/Basic/Utils.cpp` | `25bd4d1e3f895d7c65f76d563b3631ce2380905c` |
| `src/AST/PrintNode.cpp` | `9773037e4d05668d9b9a5842e5a36fb87c2b7ad2` |

本次所查 lexer API 的准确名字是 `Next()` / `GetTokens()` / `GetStrParts()`，不是一个会自动 Normalize 的 GetToken：

- `include/cangjie/Lex/Token.h:134–147`：Value 原样返回 v；SetValue/SetValuePos 保存传入字符串。
- `src/Lex/Lexer.cpp:2007–2017,2124–2132`：Next 从 Scan 或缓存取 token；GetTokens 逐个调用 Next，排除 END；这两层不 Normalize。
- `src/Lex/Lexer.cpp:175–201`：GetStrParts 返回 lexer 保存的分段。输入为 vector<Token> 时，用 ProcessQuotaMarks 与外层引号重建临时 lexer 的分段；这是 token-backed 输入职责，不是对 semantic value 再做 Normalize 的许可。
- `src/Parse/ParseAtom.cpp:249–268`：GetLitConstExprFromStr 同时保存 rawString=value 与 stringValue=Normalize(value)。前者是 token/part 的 lexical payload，后者是 AST 规范值。
- `src/Basic/StringConvertor.cpp:170–207`：Normalize 面向可直接用于 codegen 的值，处理转义及 CR/CRLF；它**不剥外层引号**，剥引号是前面的 lexer 职责。
- `src/AST/PrintNode.cpp:969–975` 通过 `Recover(expr.stringValue)` 显示 AST；Recover 在 `src/Basic/StringConvertor.cpp:280–285` 重新把控制字符、反斜杠、引号等转为展示拼写。因此 cjc dump 中看到 `\t` 本身不能证明语义值中仍是两个字符，要结合 Recover 与 Normalize 的源码。

### 有效引号形态的逐层合同

下面 `⟨LF⟩` / `⟨CRLF⟩` 是实际行终止符的可读标记；其余反斜杠按源码字符计，不是 Markdown 自动解码后的值。

| 源码形态 | native Token.Value / STR part | native AST stringValue | 当前 source raw CFIR value / 文字 part |
| --- | --- | --- | --- |
| `"abc"` / `'abc'` | `abc`，不含外引号 | `abc` | `abc` |
| `""` / `''` | 空字符串；仍有一个 STR part | 空字符串 | 空字符串；单引号字符串不是带 r 前缀的 Rune |
| `"\u{41}"` | 六个源码字符 `\u{41}` | A | 仍为 `\u{41}` |
| `"\\u{41}"` | 两个反斜杠 + `u{41}` | 一个反斜杠 + `u{41}`，不是 A | 保留两个反斜杠 + `u{41}` |
| `"""⟨LF⟩abc⟨LF⟩"""` / 对应三个单引号 | 去三引号，且去紧跟开引号的一个真实 LF/CRLF；内容为 `abc⟨LF⟩` | 该内容经 Normalize；三引号内容的转义仍会解码 | 去外三引号，但目前保留首个 LF/CRLF 和内容拼写 |
| `#"abc"#` / `#'abc'#` / 多个匹配井号 | 去井号和一层引号；内容为 `abc` | Normalize(content, true) | 去外分隔符的源码内容 |
| `#"\n"#` | 反斜杠 + n | 仍为反斜杠 + n | 同样原样保留 |
| `#"⟨CRLF⟩abc⟨CRLF⟩"#` | 起始 CRLF **保留**，全部内容原样 | 即使 isRaw=true，Normalize 仍把实际 CR/CRLF 转为 LF | raw 保存实际 CRLF 拼写；不在 builder 改成 LF |
| `#""#` / `#''#` | 空内容 | 空内容 | 空内容 |
| `#""""""#` / `#''''''#` | **四个引号字符**，不是三引号空串 | 同样四个引号字符 | 应保留这四个实际内容引号 |

固定实现的依据：

- 普通双/单引号：`src/Lex/Lexer.cpp:1036–1074`。成功 token 截取 `pStart + 1` 到闭引号前；ProcessEscape 只扫描/检查，截取文本未被解码。
- 三双/三单引号：`src/Lex/Lexer.cpp:1219–1268`。第 1230–1238 行要求开三引号后有 LF/CRLF，并把它计入需排除的 begin offset；第 1246–1247 行调用 ProcessEscape；第 1260–1262 行排除两侧三引号。没有 trimIndent、trimMargin 或去正文末尾换行/空格。单独紧连的六个引号没有所需起始换行，会诊断，不能当有效空多行字面量。
- 井号原始字符串：`src/Lex/Lexer.cpp:1319–1373`。只认井号数和一层单/双引号；不查起始换行、不调用 ProcessEscape、不处理 `${...}`。不足数量的结束井号仍属内容；找到匹配数量后多出的井号留给后续词流。末尾第 1373 行的 bool 返回值也不能拿来当“是否有实际闭分隔符”的通用判据。
- Normalize：`src/Basic/StringConvertor.cpp:175–207`。普通/多行的 `\0 \\ \b \f \n \r \t \v \' \" \?` 和 `\u{...}` 在此转换；raw 模式跳过反斜杠转义分支，但第 195–202 行的实际 CR/CRLF 规范化仍执行。`src/Lex/Lexer.cpp:991–1005` 还允许字符串的 `\$`，Normalize 的转义表没有单独 `$` 项，而该扫描过程会丢掉反斜杠、保留下一轮的 `$`。不能把 Normalize 当非法转义 validator。

本仓 `CangJieLexer.flex:486–537` 虽把三引号状态命名 RAW_STRING_*，且注释说不处理转义，这只是本地 lexer 的状态/entry 表示；官方三引号不是井号 raw。`rawStrings.cj:2,4` 的“必须起始换行”与“emptyHash”说明也不能作为权威。固定官方扫描代码和本次 cjc 输出分别证明前者不要求换行，后者实际有四个引号。上述原注释及源码均未修改。

### 模板分段、escaped entry 与空未闭合字符串

**官方模板分段**：`src/Lex/Lexer.cpp:1059–1065,1198–1216,1246–1257` 先按词法扫描转义，只把实际 `${...}` 分出 EXPR；`\${...}` 作为文字保留在 lexical STR payload。普通 `$` 或 `$name` 不走这个 `${` 分支；井号 raw 整体没有插值分支。

第 1204–1205 行按实际文字跨度发 STR；普通字符串不存在的开头/中间文字段不会自动变成空段，multi 起始列的特殊情况按 interpolationAtBegin 处理。闭引号分支第 1054/1249 行仍追加尾 STR，尾段可以为空。`ParseAtom.cpp:327–360` 在只有一个 part 时生成普通 literal，多 part 时分别生成文字 LitConstExpr 与表达式 InterpolationExpr；文字 part 各在第 351 行进入 GetLitConstExprFromStr，分别 Normalize。外层还保留 tokenValue 的 rawString / stringValue 和 siExpr，不能把这个外层字符串当已经求值的整个插值结果。

**本仓 escaped entry**：无插值可拼接原 entry.text；有插值仍需保持 literal/escape entry 原顺序、表达式节点原身份与 source。例如 `"\\u{41}${x}"` 在 raw 文字 part 中保存两个反斜杠，官方对应文字 part 经一次 Normalize 后保存一个反斜杠；不能先取 unescapedValue 再把拼接串 Normalize。Unicode、转义引号、转义反斜杠、美元转义都需要这条“一次语义转换”的边界。

**空未闭合普通引号**：固定 `ScanStringOrJString:1056–1058` → `ProcessIllegalToken:1088–1095` 的截取起点仍是 pStart。源码只有 `"` 然后 LF/CRLF/EOF 时，native Token.Value 和唯一 STR part 是**一个双引号字符**；只有 `'` 时是一个单引号字符。Normalize 不移除该字符，故 native AST stringValue 同样为一个引号。它们与有效 `""` / `''` 的空内容不同。空未闭合三引号走相同 ProcessIllegalToken 的 multiLine 路径，会保留实际开三引号及已扫描文字；未闭合井号 raw 则按 `Lexer.cpp:1354–1366` 返回空 token value，不能泛用“所有未闭合都补开引号”。这些空未闭合结论来自固定代码，本补充没有创建新的输入文件，也没有冒称已执行这些新见证。

**对前节结论的限定**：前节 `unterminatedString.cj` 的带开引号值明确是 **native recovery token / native AST** 的事实。经本次完整路径考证，不能由这一个 native 恢复值直接宣布本仓 lexical raw fixture 期待错误，或要求所有 raw literal.value 都采用 native semantic stringValue。两者之间还需要选定并审查 raw 表示投影。

### 本轮共享 raw-builder helper 的建议职责

建议本轮 helper 的输出仍为 **raw 字符串正文/文字 entry 的 lexical 内容**，沿现有两个 builder 的载荷层统一提取，语义 Normalize 继续由已存在的正式比较/导出阶段承担。此建议不是新增实现或 fixture 期望的验收结论。

允许的范围：

1. 两个 frontend 提供实际开引号、实际闭引号是否存在、完整有序 entry、原 source/range 与已知错误状态；helper 统一无插值正文和文字 entry 的提取/拼接。只排除**真实分隔符 token**，不能无条件排除 lastChild，也不能把一个最后正文 entry 当闭引号。
2. 有效普通/单/三/井号字符串保持当前正确 raw 字节：不 unescape、不 Normalize、不 trim，不移除三引号 raw 当前保留的起始换行，不改 CRLF、缩进、末尾空格/换行或井号 raw 中的引号字符。
3. 未闭合普通字符串仍保留全部实际正文，不合成闭引号，不吞后续节点；在“正文 lexical 投影”合同下，只有开引号的错误输入的正文为空。这是该 raw 投影的建议结果，**不是** native ProcessIllegalToken 的一个引号值。要改为逐字复制 native recovery-token payload，必须显式更改错误载荷投影合同并经 Mapper/Gatekeeper 核对；不能假装这是 semantic Normalize 的必然要求。
4. 模板保持 expression 与文字 entry 的拥有关系和顺序；不能因合并 escaped entry 重扫 `${...}`、制造/删除表达式或宣称完成字符串求值。若 lexer 已把三引号中的 `\${...}` 或 `$name` 分错，属于另外的 lexer/parser 合同问题，正文 helper 不能通过重扫已解析表达式来补救。

明确禁止扩大为：通用 literal.value 转义解码；对 entry 调 normalizeSourceLiteral；把所有无闭引号形态套成普通字符串恢复；把井号 raw 当三引号；从 renderer/golden 还原源字节；让无 source 的 synthetic/CJO 规范值重新解码。现有 `CfirStringLiteralValueNormalizer.kt:29–41` 对未闭合源码会返回 null，并且其三引号起始换行接受孤立 CR 的本地判断与固定官方 LF/CRLF 判断不同，不能把它直接拿来充当本次 raw recovery helper。

二次解码的具体风险已由原文见证：`escapeForms.cj:12` 的 `"\\u{41}"`，官方一次 Normalize 后是一个反斜杠加 `u{41}`；若再 Normalize 这个值，就会变成 A。正确正文因此会被误改，即使最初的 unterminated 样本看起来修好了。

### 补充 cjc 观察及验证边界

继续使用前节已标识的 SDK 1.1.3、target 和 exe SHA-256。对下列**已有原文件**运行同一 driver 参数 `--dump-ast --dump-to-screen --diagnostic-format json`，stdout/stderr 收入 PowerShell 内存后筛出 VarDecl、LitConstExpr、StrInterpolationExpr 和诊断，没有写 dump 或临时源码。六次均退出 1，唯一诊断为 sema_missing_entry，Errors=1 / Warnings=0；不是成功编译窗口。

| 已有文件（路径前缀为 `cfir/raw-cfir/psi2cfir/testData/rawBuilder/`） | SHA-256 | 相关实际观察 |
| --- | --- | --- |
| `lexical/strings.cj` | `8BD2626723E808DD594A254C2D1B1FD1DFB1EC401DA00357D4725E3CAAB3219F` | 两种空引号均空值；两种 hello 均相同；`unicode` 的 AST 值为 `u你好`。 |
| `lexical/escapeForms.cj` | `D31096415FD4381FDC6B731D9618EA20D04B7D66382C47C2168D760DFAFB2154` | s0 dump 为 `LitConstExpr: String "\\u{41}"`，经 Recover 解释为一个实际反斜杠加 u{41}。 |
| `expressions/basics/rawStringEscapes.cj` | `4FC67668DEF0094C69A0C04A4D499DE0C98F1700B3DBF3A272013D3410F217F7` | 三引号 b 的 `\t` 已成为 TAB，正文缩进与末尾 LF/空格保留；变量名/注释中的 raw 不改变官方三引号语义。 |
| `lexical/rawStrings.cj` | `DA579D67CADD61B70361882EC23279968C36A806011A2A172B8197C03445AE17` | emptyHash / emptyHashSingle 实为四个引号；singleHash 保留起始 LF；twoHash 含 `"#` 正文并无起始 LF 要求；backslash 保留源码反斜杠。 |
| `lexical/stringInterpolation.cj` | `66486D645B22038A88D7215F5E91B50DE8D8617FC3D60B5B33234D6B2C2CD326` | escaped 的值为 `escaped ${x} literal`，无 siExpr；正常 variable 有 siExpr、前文字段和空尾段；多行文字段保留缩进/正文换行。 |
| `lexical/multilineStrings.cj` | `05B8EB578405C3419C1D8E710152FDC93E5D69B28207807AE17C48304272733B` | a/b 的所谓空内容仍各有八个缩进空格；c/d/e 排除首个必需换行但保留正文缩进、空行和末尾文字。 |

这六个观察验证 native AST 的对应值，不是本仓 raw helper 的测试执行。本补充没有运行两条 raw builder、没有改任何正确正文或期望，未从旧 golden 推导结论；空未闭合、escaped entry 与 CJO 二次解码的完整行为控制仍需主线程沿已确定载荷层实施与验证。
