固定源码对象：14276740ffec1262b81b6b5236b1d840af270b37；所有官方源码通过 git show 读取，不声明参考仓库当前 HEAD 或 SDK 属于该对象。
SDK：C:/Users/lin17/.cangjie/sdks/cangjie-sdk-windows-x64-1.1.3/cangjie；cjc 1.1.3 (cjnative)，x86_64-w64-mingw32。
逐例命令：cjc.exe --output-type staticlib -p <病例绝对目录> --output-dir <病例目录>/out --diagnostic-format json --error-count-limit all。
未运行产物或 Gradle；只新增本目录证据。完整命令、退出码、消息、位置、源码/原始输出哈希见 manifest.json。

G=sema_global_var_used_before_initialization；U=sema_undefined_variable；I=sema_used_before_initialization；F=chir_file_might_circular_dependency。
下面每一项出现一次；a/b 指对应病例的 a.cj/b.cj，位置为行:[开始列,结束列)，列从1开始。

| 病例 | 精确诊断多重集 |
|---|---|
| 01 同文件直读（含 static） | U a3:[20,26)；I a7:[38,39)；G a3:[20,21)、a7:[45,46) |
| 02 函数调用与仅存函数引用 | G a6:[12,13)、a11:[12,13) |
| 03 跨文件合法 DAG | 空集；退出0；无原生 JSON 输出，diagnostics.json 为零字节捕获记录 |
| 04 纯跨文件环（global/static） | I b4:[38,39) |
| 05 仅顺序假边闭环 | F：File=""，Line=Column=-1，MainHint=null |
| 06 同文件错误并存跨文件环 | U a3:[20,26)；G a3:[20,21) |
| 07 立即 lambda 与参数 lambda | U a3:[30,35)、a11:[38,42)；I a7:[48,49)；G a3:[30,31)、a7:[55,56)、a11:[38,39) |
| 08 仅存 lambda、普通写目标 | U a3:[32,37)；I a20:[50,51)；没有 G |

除03外退出1；所有病例零警告。原始 JSON 未改写。05另有 forward05.cjo，但没有成功生成静态库。

固定源码依据（source/GlobalVarChecker.cpp 保留原行号）：
- DoCheck 660–667：先做全包同文件检查；任何一个失败即跳过跨文件阶段。CheckInSameFile 540–549 仍检查其他节点。
- CheckVarUsageForDefNode 558–577：比较依赖两端声明的 fileHash 与 visitOrder；used>=user（包括自依赖）违规；每个初始化节点只报告首条违规 usage。02 定位在函数体读取处，不在调用处。
- AddInitializationOrderEdge 603–615：只为顶层相邻 VAR_DECL 添加“后者依赖前者”的假边；不直接覆盖类/结构体内 static 或模式声明。使用链式相邻边，不是注释示例中的全连接边。
- CheckByToposort/ToposortDFS 618–657：三色 DFS，首次环即退出；报闭环边的真实 refPos。真实 MemberAccess 的位置取字段 token（213–225）；04因此定位 b.cj 内的 left，而非两文件或全部环成员。
- CollectVarUsageBFSImpl 422–502：递归遍历函数引用，未调用的命名函数也收集（02）；变量初始化/赋值 RHS 恰为 LAMBDA_EXPR 时跳过；立即调用及参数 lambda 保守收集（07）。普通赋值左目标不收集，属性 setter 可递归收集（468–477）。08 中 global/static 写目标、lambda 赋值没有 G。
- 假边 UseEdge 154–156 无 refName，refPos 默认零（Position.excerpt.txt）；05 SDK实际只发出无位置 CHIR 文件环诊断，不能伪造 Sema 引用跨度。
- U及08的I另来自 InitializationChecker（source/InitializationChecker.excerpt.txt，800–812、851–860）；不能因图收集跳过仅存 lambda，就认定整个程序合法。
- F 的固定源码发射点是 GlobalDeclAnalysis.cpp 911–925（source/GlobalDeclAnalysis.excerpt.txt），未传源码位置。
