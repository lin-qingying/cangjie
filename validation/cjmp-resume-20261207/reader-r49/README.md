# R49 CJO 读取端统一验证

工作树为 `codex/pr20-source-dec03`，基线 HEAD：
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`，包含本轮未提交修订。
本轮已结束：主矩阵退出 1，耗时 5 分 11 秒；固定状态 profile 退出 1，耗时 32 秒。
两次均被 `CfirTypeResolver.kt` 的同一处 `configuration` 漏传阻塞。
主矩阵实际生成一份 JUnit XML，`CfirClassCheckerDispatchTest` 3 项通过；
其余未运行或未生成本轮结果的测试不算通过。

命令见 [command.ps1](command.ps1)。主矩阵输出见 [main.log](main.log)。
固定 wire 状态测试使用独立 worker，输出见 [fixture.log](fixture.log)。
两个 profile 均由全局 Gradle queue 串行调用，使用 JDK 17.0.17、
PowerShell 7.6.9、`--max-workers=2`。

- 主矩阵：实际 SDK 1.1.3，CJO 读取、输入与版本门、compiled stub、provider、
  classifier/alias、LL、Analysis API 及文档验证。
- 固定状态 profile：仓库 `cfir/cfir-serialization/testResources/cjo-sdk/windows_x86_64_cjnative`
  roots，仅运行 `CjoBinaryDeclarationStatusTest` 的五个固定 wire 状态测试。
  其 root 归属、内容字节、compiled PSI 及状态断言保持。

验证开始时，281 个改动源码/配置路径（含删除记录）的字节 SHA-256 组合指纹为：
`2D15CC11AAEF52F608BE1B226BAC13990FE9D94988E2C6A65F22919133350940`。
脚本结束时重新计算的指纹完全相同，本轮验证期间源码没有变化。
JUnit XML 在每个 profile 结束后立即归档，只收本轮新生成的文件；
不将旧 XML 或不同源码窗口的结果累计为本轮通过数。

`validateDocumentation` 同时报告 223 条违规。独立审查将其与历史两次
`pr20-forward-documentation-generation` 报告逐项比较，差异为 0；
本轮维护文档没有新增违规。这是已有全仓文档余额，仍保留失败记录。

漏传的调用位于简单名被非类型声明遮蔽的分支，随后已补入同一解析上下文。
后续 R50 重新运行完整矩阵，本轮结果不证明该后续源码已通过。
