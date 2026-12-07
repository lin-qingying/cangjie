# PR #20 名义类体与 classifier 分层接续（执行中）

本轮从 `codex/pr20-source-dec03` 工作树继续，Git 基线为
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`。工作树已有未提交的 SOURCE、LL、
CJO 和 alias 修订；本轮验证不得称为该 SHA 的干净 checkout 验证。
PR 保持 Draft，LSP 暂停，后端工作跳过。

## 根因与实现边界

上一会话的 R22 在 `SourcePostSemaDiagnosticsTest.typeAliasesAreBodyLeaves` 中失败：
`DeclarationCheckersDiagnosticComponent.visitTypeAlias` 分派
`CfirOverrideChecker`，继而在父类型 scope 构造处违反真实 owner 不变量。
R23 的临时 `aliasGroups` 方案虽编译通过，但没有 Kotlin 框架对应。

本轮删除 `aliasGroups`，使用真实的 `CfirClassDeclaration` /
`CfirClassDeclarationSymbol` 父层。四种仓颉语法节点 class、struct、interface、
enum 共享 Kotlin `FirClass` 的成员、继承和 CFG owner 角色；现有具体
`CfirClass` 保持仓颉 class 语法角色。类型别名保持 classifier 身份和自身检查，
不拥有 RHS 目标的成员或继承列表。

同步范围包括生成模型、builder、visitor、owned copy、符号、checker 注册及
helper、成员 scope、初始化 owner、LL 结构/递归解析和 SOURCE/CJO 消费。
内建声明和 primitive 保持专用语义身份与处理路径；共享内部成员 owner 协议
不将它们改为源码 class。

## 考证

Kotlin 本地镜像：`D:/code/intellij/cangjie/external/kotlin`。

- `compiler/fir/tree/gen/.../declarations/FirClassLikeDeclaration.kt`、
  `FirClass.kt`、`FirRegularClass.kt`：classifier 与真实类体父链。
- `compiler/fir/tree/src/.../symbols/impl/FirClassLikeSymbol.kt`：
  `FirClassSymbol` 拥有 resolved super types 与直接声明符号。
- `compiler/fir/tree/tree-generator/src/.../BuilderConfigurator.kt`：
  class builder 的共同字段与 leaf builder 继承。
- `compiler/fir/checkers/checkers-component-generator/src/.../Main.kt`、
  `CheckersConfiguration.kt`、`Generator.kt`：按真实类型父链组合 checker。
- `analysis/low-level-api-fir/src/.../api/targets`、`file/structure`、
  `diagnostics`、`util/declarationUtils.kt`：类体容器与声明叶子的解析、记录和提交。

官方仓颉本地镜像：`D:/code/intellij/cangjie/external/cangjie_compiler`。

- `include/cangjie/AST/Node.h:1313`：`TypeAliasDecl` 没有类体。
- `src/Sema/Collector.cpp:389`、`TypeChecker.cpp:954`、
  `TypeCheckDecl.cpp:801`：alias 独立收集和检查自身泛型、访问级别与 RHS。
- `src/Parse/ParserModifierRules.cpp:424`：alias 与名义类型声明的顶层语法边界。
- `src/Sema/TypeCheckExpr.cpp:360`、
  `TypeCheckExpr/NameReferenceExpr.cpp:840`：经 alias 使用真实类型成员。
- `include/cangjie/AST/Node.h:1162`、`src/Sema/TypeCheckBuiltinExpr.cpp:82`、
  `src/Sema/PreCheck.cpp:862`：BuiltInDecl 的真实成员拥有关系及专用解析。
- `src/Sema/TypeCheckExpr/NameReferenceExpr.cpp:1538`、
  `src/Sema/TypeCheckBuiltinExpr.cpp:639`：primitive 成员的 extend 路径与转换调用。

## 已获得证据

- R24：旧临时分组方案下所选两个 LL 测试通过，Gradle exit 0。
  该记录只用于接手定位，不授予新父层验收。
- 官方 cjc 1.1.3 静态 probe：四种名义声明、四种 alias、静态成员、实例成员、
  接口参数和 enum alias constructor 使用，exit 0、无诊断。
  原始输入和产物在 `.gradle/semantics-authority-alias-probe/`；
  输入 SHA256：
  `86CA712A528331957B2DE7FF02AB4B458B8FFE2F100AC48E813B3E541BF854EF`。
  没有实际程序运行证明。
- 新父层的 tree、semantics.api、providers 已经过编译；完整消费者与测试仍在收敛。
- 当前窄验证入口：
  `:cfir:checkers:test --tests '*CfirClassCheckerDispatchTest*'`，
  当前日志 `.gradle/pr20-nominal-dispatch-r36.log`。

## 剩余验收

1. 收敛所有前端成员 owner 接口，完成 checker、resolve、CJO、LL、Analysis API 编译。
2. 运行新 checker 分派与四 nominal/alias LL 测试，复验既有 six-alias BODY leaf。
3. 复验 alias 消费、继承、初始化、owned copy、SOURCE 正式消费及相关重建矩阵。
4. 完成最终 Kotlin 框架、官方语义、测试语义审查与改动行 KtLint。
5. 保存同一最终源码状态的日志、JUnit、源码 SHA，更新进度并提交到 PR #20。

原 70 项、P0–P10 和 SOURCE S0–S7 继续 OPEN；本执行中记录不构成完整验收。
