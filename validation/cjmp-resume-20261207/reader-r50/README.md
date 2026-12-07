# R50 CJO 读取端统一验证

本轮已结束。命令见 [command.ps1](command.ps1)，
主矩阵日志见 [main.log](main.log)。
使用 `codex/pr20-source-dec03` 的同一冻结源码，基线 HEAD：
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`。

R49 的两处 `notATypeDiagnostic` 调用已完整传入当前解析上下文，
独立静态审查和改动行格式检查通过。每个所选测试任务明确重新执行，
不将 up-to-date 的旧 XML 算作本轮新结果。

主矩阵使用 SDK 1.1.3；随后固定 wire 状态 profile 使用仓库 CJO fixture roots，
仅运行 `CjoBinaryDeclarationStatusTest`，保持原 root、字节内容、compiled PSI 与状态断言。
两次都通过全局 Gradle queue 串行调用，JDK 17.0.17、PowerShell 7.6.9、2 个 workers。
每个 profile 结束后归档其实际新生成的 JUnit XML。

开始时的 281 个改动源码/配置路径（含删除记录）组合指纹为：
`EA31179FA2A197DA59CC1D758E9C2CEA916A6190A456447DC00494B8C649906B`。
结束时指纹完全相同，验证期间源码没有变化，不跨源码状态累计结果。
全仓文档门继续保留检查，其 223 条历史违规在 R49 已与旧两次报告逐项核对，
本轮维护文档没有新增违规。

## 终态

主矩阵退出 1，耗时 15 分 13 秒，234 个任务；固定状态 profile 退出 0，
耗时 38 秒，154 个任务。全部受影响生产代码编译通过。

主矩阵实际归档 28 份 XML，172 项中 4 失败，0 errors/skipped；
固定状态 profile 归档 1 份 XML，5 项通过，0 failures/errors/skipped。

| 模块 | 实际运行 | 失败 |
| --- | ---: | ---: |
| PSI | 3 | 0 |
| CFIR tree | 94 | 0 |
| checker dispatch | 3 | 0 |
| typealias resolve | 13 | 0 |
| frontend CJO 输入/版本/features/options | 16 | 0 |
| Analysis API | 10 | 0 |
| LL | 29 | 1 |
| decompiler-to-stubs | 4 | 3 |
| 固定 CJO wire 状态 | 5 | 0 |

R48 的 6 个 LL 诊断失败、模块查询失败、4 个资源 PSI 身份断言失败和
5 个固定 CJO 状态用例均已通过。

剩余失败：

- providers 测试编译：完整 classifier registry 被错误收窄，无法登记 alias。
- serialization 测试编译：`CjoBodyDeserializerIntegrationTest` 14 处仍使用已删除的旧 header API。
  原 Kotlin captured-type 内部错误不再出现。
- compiled operator 的 3 个测试在首次 stub PSI 创建前缺少平台 Application。
- 新增 LL 诊断测试没有给 named CJO producer 传入原 ModuleDataProvider，
  失败发生在初始化，尚未进入诊断收集。
- 全仓文档门继续报告同一组 223 条历史违规。

随后已编码测试集成修订：独立 nominal owners 与完整 classifier registry、
正式已发布 header/body 快照、共享平台 fixture/read action、
精确 CJO 路径对应的 ModuleDataProvider。原输入与断言保持，尚需 R51 统一复验。
