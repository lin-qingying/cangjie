# R53 CJO 读取端统一验证

本轮已结束，命令见 [command.ps1](command.ps1)，原始主矩阵日志见 [main.log](main.log)。
工作树为 `codex/pr20-source-dec03`，基线 HEAD：
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`。

本轮修订已通过独立静态审查及相关改动行格式检查：

- 完成态 metadata proof 使用 Published 收据，不创建空 WORK 或更换公开缓存容器。
- 实际 WORK 使用真实 RootCompletion 收据；两类来源共同参与固定点、最终代次与绑定校验、失败回滚。
- missing-version 用正式 FlatBuffers 省略版本字段；named provider 使用真实文件或 SDK 根归属。
- 后置完成 WORK 重入核同一完成 initializer，保留 TYPES、普通 initializer/public cache 未公开的断言；
  联合发表后才核 BODY 与 initializer 身份。
- 原 RUNNING guard 保留并静态核证；尚无可信的实际行为触发，不制造 hook 或伪 self-reference 覆盖。

保留 R52 全矩阵及失败项，补入原 P8 现有读取验收：4 个版本 owner 方法、7 个 common 输入/诊断/note
方法、5 个 DependencyList 排序归属方法、2 个 Analysis API 诊断/note 出口。
完整 SOURCE 写出/重导出、后端和暂停的 LSP 不作本轮读取前置。

开始时 284 个改动源码/配置路径（含删除记录）组合指纹：
`054E9456D97BB9DB8F37468CF428A6143E497AE4E166752FAE642C847F2B09C3`。
全部所选测试明确重新执行；主矩阵使用 SDK 1.1.3，固定状态 profile 使用仓库 CJO fixture。
两个 profile 共用同一冻结源码，结束时核对指纹并归档本轮 XML。
结束时指纹相同，验证期间生产和测试源码没有变动。

主矩阵退出 1：57 份本轮 XML，568 项测试，563 项通过、5 项失败、0 项跳过。
固定 wire 状态 profile 退出 0：1 份 XML，5 项全部通过。
受影响模块的生产和测试代码编译通过。全仓文档门仍报告原 223 条历史违规。

| 失败组 | 项数 | 实际结果与后续工作 |
| --- | --- | --- |
| `CjoBodyDeserializerIntegrationTest` | 3 | 同次读取登记 Published 根后，prepared 查询仅接受 Work，返回 `null`；需要分别核验并复用两种真实来源 |
| `AnalysisApiCfirDiagnosticsTest.extendCheckSequencePeerNote` | 1 | note 的 PSI 属于同名的另一份 `CjFile`；调查公开诊断的正式 original-source 映射 |
| `SourcePostSemaDiagnosticsTest.libraryMemberOverloadCall` | 1 | 隔离异常为 `OutOfMemoryError: Java heap space`，与 R52 同输入重复；尚未取得分配路径，不能判为诊断语义差异或已解决 |

R52 的空 WORK 热查询容器替换失败、缺版本输入和 named-provider 装配问题本轮均通过。
后续源码修订仍需独立统一验证，不能用本轮结果授予后续源码验收，也不能关闭整个 P8/70 项。
