# R52 CJO 读取端统一验证

命令见 [command.ps1](command.ps1)，原始输出见 [main.log](main.log)、[fixture.log](fixture.log)。
工作树 `codex/pr20-source-dec03`，基线 HEAD `e7653116bb1830145b3304aa4e799ea7fc4dfe32`。

主矩阵退出 1，12 分 14 秒，236 个任务；固定状态 profile 退出 0，31 秒。
主矩阵保存 54 份 XML，550 项中 7 失败，0 errors/skipped；固定状态 5 项通过。
全部生产和所选测试编译通过，operator 原始/拷贝/序列化 3 项已通过。

282 个改动源码/配置路径（含删除记录）前后指纹均为：
`CA5CE5048652C01EA625E89BF12EA3133CF61DB23F3FCDD9558E5B12E57B5827`。

7 项失败准确归属：

- 三项 lifecycle：纯 metadata 热查询为保存 proof 创建空 WORK，重新冻结公开缓存容器。
- 一项 FullId 重入：旧断言把已经完成 initializer 的后置回调当作 RUNNING；
  此时完成 WORK 可以读取，公开缓存与 BODY phase 尚未发布。
- 一项 missing-version：高层 writer 的 null 参数实际写入当前版本，输入不是真正缺版本 wire。
- 一项 deferred format：测试 named CJO producer 未传原 ModuleDataProvider。
- 一项 LL `libraryMemberOverloadCall`：诊断隔离记录 `java.lang.OutOfMemoryError: Java heap space`，
  未取得该用例完整语义结果，不能改期望或计为通过。

全仓文档门另外保留同一组 223 条历史违规。

后续已统一编码：Published/Work metadata 收据分层，完成态 proof 不 fork/freeze，
最终提交校验全部规范 D/T 身份与代次并参与回滚；测试使用真实缺版本 FlatBuffers 输入、
精确路径 provider，以及正确 WORK/公开快照观察点。未增加生产兼容 getter或英文操作符映射。
下一轮补入原 P8 漏选的 common 诊断、note 范围、依赖排序和版本 owner 读取测试。
