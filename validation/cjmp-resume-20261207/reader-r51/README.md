# R51 CJO 读取端统一验证

本轮已结束，命令见 [command.ps1](command.ps1)，主矩阵日志见 [main.log](main.log)。
工作树为 `codex/pr20-source-dec03`，基线 HEAD：
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`。

R50 的测试集成修订已统一编码：完整 classifier/alias registry 与独立名义 owner、
正式 header/body 发布快照、共享平台 fixture/read action、精确 CJO 路径的 ModuleDataProvider。
原输入、全部身份断言和无 AST 断言保持；静态审查与相关改动行格式检查通过。

开始时 282 个改动源码/配置路径（含删除记录）组合指纹：
`69827A5F1C559CE678A290520EB71D3228474E2870DE428A8B32EE8D7F8D8088`。
主矩阵与固定状态 profile 使用同一冻结源码，分别使用真实 SDK 1.1.3 和仓库固定 CJO fixture；
测试任务明确重新执行，profile 结束后立即保存本轮 XML。

主矩阵退出 1，耗时 11 分 24 秒，235 个任务。实际归档 32 份 XML，
285 项中 3 项失败，0 errors/skipped。固定状态 profile 退出 0，耗时 31 秒，
5 项通过。源码前后指纹完全相同。

失败为：

- serialization 测试编译：三处 `isPublishedDeclaration` 引用和两处 provenance owner 类型不一致。
- compiled operator 测试 3 项均在 `nameAsName` 断言失败；
  平台初始化已正常，无 AST 异常。输入将英文 `plus/minus/get/set` 直接当完成 CFIR 名称，
  绕过正式 CJO reader 的 canonical 转换。
- 全仓文档门仍为原 223 条历史违规。

随后已统一修订：完成声明用真实 `publishedDeclarationRoot` 精确身份核验，
provenance 用正式 `sourceGraphPublicationOwner` 比较；compiled stub 输入使用真实
canonical CFIR 名称，不新增英文运算符映射。8 个 case 与全部参数、setter、名称、
stub 身份和禁止 AST 加载断言保持。等待 R52 统一复验。
