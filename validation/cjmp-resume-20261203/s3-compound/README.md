# S3 赋值规范图与模式输入验证

实现提交：`41a42a35df43cdb540785b4c17a05df1a0049753`，基于 `a47a3c43b8d59c2b371af5f4742f0adc905a3b73`。最终统一测试在提交前相同生产源码上运行；提交封装该实现及生成器输出。

## 最终结果

最终日志：`s3-compound-validation-pattern-input.log`。Gradle exit 0，`BUILD SUCCESSFUL in 18m 39s`。

| 模块 | 实际通过 | 失败/错误 | 跳过 |
| --- | ---: | ---: | ---: |
| cfir-cones | 1 | 0 | 0 |
| cfir-tree | 54 | 0 | 0 |
| resolve | 1 | 0 | 0 |
| cfir-serialization | 23 | 0 | 0 |
| analysis-tests | 69 | 0 | 27 |

总计 175 个记录，148 passed、0 failures/errors、27 skipped。跳过来自 alias-only runner 的条件选择；没有删改失败用例的 inline 诊断期望。

SOURCE 双 parser 各执行 `compoundAssignments`、`controlFlow`、`operatorsConversions`。新增 fixture 验收 13 个普通接口 default 方法：整数/浮点复合赋值、合法 postfix、自定义 Counter/String 运算、字段、普通属性写入、属性复合写入/自增、Array 与自定义下标写回，以及原声明身份、实际形参映射和读写定位 map。其它测试覆盖拥有图复制/前向 discovery/失败 scope 迁移、分析重建、SOURCE 位置与 ForIn 投影、原属性/可见性/模式/CJMP/数组推断诊断。

KtLint 1.8.0 检查 41 个修改 Kotlin 文件的新增行，0 findings。报告与原始日志/JUnit XML 在 `evidence.zip`；文件完整性见 `SHA256SUMS`。

## 实现合同

- 在 BODY 的共享赋值路径发布最终 `operation/isCompound`，原 augmented 语法仍承担诊断 provenance。标准数值 compound 保留原生赋值；String/Counter 运算保留完整 operator call 和普通赋值。
- 访问器从已选属性及其 discovery 进入 CandidateFactory、stage runner 和正常 completion；getter/setter 不重新按名字发现。保留 receiver 角色、原属性访问权限和 super 调用身份；最终 writer 显式完成语义产品边。
- 合法 postfix 保留语法诊断 owner，完成赋值在实际 CFG 隔离语境中解析；SOURCE 消费完成的写回。原生禁止的 prefix ++/-- 未开放，浮点/自定义 ++ 未实现。
- 读侧定位表达式通过正式拥有图复制器产生独立节点，map 指向原写侧求值身份；复制等待实际候选子图完成。SOURCE 不修改 normal CFIR，也不以节点 ID 缓存代替 mapExpr。
- 不可变 discovery 与其依赖的纯数据下沉 tree，保持全限定名；行为仍由 providers/resolve 承担。复制器在声明绑定后回填 discovery，scope 迁移由调用者显式提供策略；不丢失前向符号或继承来源。
- Array 字面量、合成 Array 构造器和推断共用真实标准库符号身份，Collection 形参也使用真实接口；显式 Array 目标保留 attributes。缺 core 维持结构化错误类型，不创建伪 Array。
- 模式 semanticTypeRef 传播 inherited InvalidTy 时不重新取得根诊断报告权。ForIn 的检查输入与模式自身结果分开保存，最终代换及快照均维护该输入。包级 PreCheck 将 provider binding 归一到真实模式 owner 再去重，避免同一声明与自身冲突；匹配身份和现有诊断期望保留。

## 证据与语义边界

`compoundAssignments.cj` SHA-256：`cb945fc90a0eb7ada3bd3d6805fcc426097227ea124c120cb20bd57ba81f259c`。测试正文未为通过而删减，harness 统一设置语言 1.1.3、NONE、FRONTEND。参考包括官方 v1.1.3 `14276740ffec1262b81b6b5236b1d840af270b37` 及本地官方源码 `ec40e0096a7ae5a9d010c41fea5d6c5d65fec9bc` 的 AssignExpr/IncOrDecExpr/Desugar/ExprWriter/Pattern/Loop 路径；Kotlin 参考用于候选完成、替换成员身份与复制框架。分项静态审查发现的问题均由实现修正后进入统一测试。

Windows x86_64，Gradle 9.4.0，launcher 为 Corretto 17.0.17，构建约定/部分组件使用 JDK 21；不能称为全流程 JDK 17 验证。使用仓库 stdlib CJO，未运行官方 cjc 编译此 fixture。未选择后端测试，最终运行的 `chir:cfir2chir:compileKotlin` 是前端测试传递依赖的编译；没有修改后端逻辑。

旧失败日志分别保留：覆写返回类型、测试 API/指令、Array 身份、Unit 正文断言、泛型成员身份及既有模式错误传播/PreCheck 重复问题。最终结果不与旧失败混算。生成类和 TestGenerated 来自生成任务，未手工修生成输出。

本结果只证明以上源码图与定向回归，不证明实际程序运行次数、SOURCE→SAVE_CJO→普通/common/depends-on 消费、完整 S2/S3 或原 70 项。下一步进入正式 SOURCE 消费矩阵，保留现有 0/70 完整关闭、17 明确未完成、53 待逐项复验的总账；LSP 暂停，后端跳过，PR #20 保持 Draft。
