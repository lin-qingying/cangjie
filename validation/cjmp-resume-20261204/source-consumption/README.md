# SOURCE 正式消费与解析规则验证

2026-12-04，PR #20 的前端/SOURCE 切片。未合并 PR，未关闭原 70 项或 S1–S7 总项。

完成的行为：

- canonical 输入经公开 frontend/SAVE_CJO 写出，再以 fresh library session 消费；原 SOURCE14、引用及 wire/count 断言保留。
- 真实 consumer 调用覆盖普通 compound 库、common 库的普通 import、同包 specific depends-on。检查真实调用目标、moduleData 依赖边、单函数/整包 canonical 身份、普通正文 owning 发布、参数/header 复用及无 CFG 就绪。
- Spawn task 使用完成的 native AST 函数类型，不混入 CHIR closure 标志；scheduler 在 resolved IR 中保留 Expr 合同。保存端 ABI 守卫未放宽。
- primary constructor/成员参数共用版本规则；参数检查及冻结与宿主默认值作用域分离。发布器按同一快照及实际输入范围归一化 hints，保留外部来源。枚举构造项、modifier 冲突和非法目标遵循各自 native 诊断合同。
- 导入生成器保留显式依赖并排序；builder 默认值及发布检查登记实际引用类型。生成代码由任务更新，未手改 TestGenerated。

## 联合验证

`pr20-source-parser-joint-complete.log`：BUILD SUCCESSFUL，22m 55s，exit 0。

| 模块 | tests | failures | errors | skipped |
| --- | ---: | ---: | ---: | ---: |
| common | 8 | 0 | 0 | 0 |
| psi | 82 | 0 | 0 | 0 |
| cfir-tree | 54 | 0 | 0 | 0 |
| compiler/frontend | 10 | 0 | 0 | 0 |
| cfir-serialization | 96 | 0 | 0 | 0 |
| analysis-tests | 48 | 0 | 0 | 0 |
| 合计 | 298 | 0 | 0 | 0 |

最后两个 scope 显式引用修复后，`pr20-parser-final-scope-validation.log` 从当前源码重编译并复验 common 8 / psi 82，BUILD SUCCESSFUL，1m 30s，exit 0；这 90 项不重复叠加到联合总数。

KtLint 1.8.0 按 PR base `51d08b6d30c4471b50daac1a56aac79049bad6b9` 到工作树检查 347 个 Kotlin 文件新增行，0 findings；包含生成输出。`git diff --cached --check` 通过。

证据 ZIP 保存最终日志、逐 suite JUnit XML、lint JSON，以及相关失败窗口原日志。环境为 Windows x86_64、Gradle 9.4.0，launcher Corretto 17.0.17，部分构建/测试组件使用约定选择的 JDK 21。未执行新输入的官方 cjc 编译或实际程序求值次数验证；本轮不选择后端/LSP 测试。
