本次只核证固定 Native 对象 14276740ffec1262b81b6b5236b1d840af270b37 的函数角色；未新增 cjc 病例、未运行 Gradle。新增补证位于 source/forward-collector-role-excerpts.txt，行号标注为原文件行号。

| 角色 | 固定 Native 依据与限制 |
|---|---|
| G factory 与 source | GlobalVarChecker.cpp 213–225、558–577：used 取引用名；initOwner 取初始化根 def 名，展开函数不能改 owner。成员引用 refPos 取 field.Begin()，普通引用取 begin。DiagnosticEngine.h 831–850 使用 [pos,pos+1)，即非宏原生病例的首字节 POINT。静态初始化器 owner 带 outerDecl 前缀；模式声明另取 usage.refNode.GetTarget()->identifier。 |
| U factory 与 source | InitializationChecker.cpp 756–817：先获得已绑定真实 target，并执行 CanSkipInitCheck、IsOrderRelated 等原有门槛；global、同文件且 ref.begin < target.begin 才发 sema_undefined_variable。不能以 UNRESOLVED_REFERENCE 表示。非宏 RefExpr 原生病例的 U 跨度覆盖引用名，不使用 G 的 POINT。 |
| 两阶段协调 | GlobalVarChecker.cpp 540–577、660–667：samefile 比较初始化 owner 与依赖声明的文件，而不是引用节点所在文件；每 def 首违规 G，仍继续其他 def；anySamefileError 仅跳过本图 crossfile。LegalityOfUsage.cpp 83–86 先调用独立 InitializationChecker，再无错误数门槛地调用 CheckGlobalVarInitialization；disableSemaVic 只控制前者。 |
| Constructor 默认成员 | GlobalVarChecker.cpp 430–445：已解析 FUNC_DECL 且非 UNSAFE/IMPORTED/FOREIGN，具有 outerDecl 并满足 IsInstanceConstructor 才额外入队默认成员；函数体照常遍历。Utils.h 46–48：CONSTRUCTOR 且非 STATIC。GetDefaultInitVariables 382–403 仅 class/struct 直接 body 的非 static VAR_DECL，甚至没有 initializer 的成员也入队；VAR_DECL 分支只遍历非 lambda initializer。不是继承层级、属性、enum、static init 的统一扫描，也不是构造函数参数默认值清单。 |
| Named function 引用 | GlobalVarChecker.cpp 78–92、487–493：命名函数 RefExpr/MemberAccess 的已绑定目标为 FUNC_DECL 就入队，不要求 CallExpr。BFS visited 为每个初始化根独立集合（406–419），防递归重复处理；不是全包共享函数 visited。上一轮02已核实仅存函数引用仍有 G。 |
| Lambda 参数 | GlobalVarChecker.cpp 447–497：只有 VAR_DECL initializer 或 ASSIGN_EXPR RHS 恰为 LAMBDA_EXPR 才跳过；立即调用、参数 lambda 通过普通 walker 保守进入体。不是是否真正调用的分析，也不应全局跳过 lambda。模式声明没有同样的 lambda 排除。上一轮07中 ignore 不执行 lambda 仍有 G。 |
| 自增/自减 | DesugarBeforeTypeCheck.cpp 284–310：a++/a-- 先变为 isCompound=true 的 a+=1/a-=1；原操作数被移入 LHS。IncOrDecExpr.cpp 30–48 限整数，表达式类型为 Unit。只有此阶段不能证明图中有左侧读取。 |
| 复合运算脱糖 | DesugarInTypeCheck.cpp 440–482：尝试 a=a.op(rhs)，克隆左侧用于 RHS receiver，并移除 LEFT_VALUE。AssignExpr.cpp 275–292：内建 binary 成功会 RecoverToAssignExpr；RecoverDesugar.cpp 170–178 恢复原 LHS/RHS并清空 desugarExpr。因此内建复合并不永久保留额外 RHS 左读。 |
| 图的复合限制 | GlobalVarChecker.cpp 425–427 优先遍历存在的 desugarExpr，并跳过原树；468–477 无 isCompound 分支，普通变量 LHS不收集。固定源码因而不能支持“全部 +=/++ 的左读已由 Native 图覆盖”的断言。保留下来的重载脱糖可带 receiver 读取；内建路径需与上述恢复行为严格区分。这是源码结论，未新增 SDK 实测。 |
| 独立复合读检查 | InitializationChecker.cpp 866–878 显式把 compound LHS 取消 LEFT_VALUE 后作为读检查，再恢复标志；905–921 优先跟随 desugarExpr，949–953 另有原 IncOrDecExpr 分支。不能用该检查的 U/I 替代全包 G，亦不能据它推定图已建依赖。 |
| 属性时序 | TypeChecker.cpp 2062、2070：图检查在 DesugarForPropDecl 前。GetTargetIfShouldCollect + TypeCheckUtil.cpp 424–433 根据 LEFT_VALUE 选择已存在 getter/setter，只有实际 FUNC_DECL 才递归。尚未脱糖的 compound 属性赋值，图的 ASSIGN_EXPR 分支只选择 setter；不能引用后置 getter+setter 脱糖来声称图已覆盖两者。 |

参数类型 GLOBAL_VAR_USED_BEFORE_INITIALIZATION(Name used, Name initOwner) 与 UNDEFINED_VARIABLE(Name used) 可以承载本次普通 global/static 名字；owner 的静态初始化器前缀与模式声明分支应保留，不应一律替换成被展开的函数名字。若补充内建 compound/++ 的左读依赖，应明确这是针对固定 Native 图限制的完善，不能称为原样照搬已有 Native desugar 行为。
