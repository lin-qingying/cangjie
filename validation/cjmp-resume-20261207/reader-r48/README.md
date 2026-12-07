# R48 CJO 读取端统一验证

工作树：`codex/pr20-source-dec03`，基线 HEAD：
`e7653116bb1830145b3304aa4e799ea7fc4dfe32`，包含未提交修订。

工具链为 JDK 17.0.17、仓颉 SDK 1.1.3。命令通过全局 Gradle queue 执行，
使用 `--continue --max-workers=2`。准确参数见 [command.ps1](command.ps1)，
原始输出见 [gradle.log](gradle.log)。

## 终态

Gradle 退出码 1，耗时 20 分 28 秒，231 个任务（99 执行，132 up-to-date）。
该窗口生产源码编译通过；此结论不涵盖随后修改的符号协变合同和生成文件。

本目录保存该窗口实际生成的 25 份 JUnit XML，共 156 项，
16 failures、0 errors、0 skipped。未生成本轮 XML 的模块不能算作通过。

- providers、frontend、decompiler-to-stubs 的测试编译仍使用旧 owner 接口或缺少参数。
- serialization 测试编译遇到 Kotlin 内部 `ConeCapturedTypeConstructor` 错误。
- Analysis API：10 项，4 失败，均为直接观察 CFIR source 的资源 PSI 身份断言。
- LL：33 项，12 失败。其中 SOURCE 诊断 25 项、6 失败：
  5 个 alias 用例被错误分派到函数组预检查，1 个宏注解用例报告 `NOT_A_TYPE`。
  另有 SDK fixture root 的 5 个断言失败，以及 common binary module 的 owner 不一致。

SDK fixture 的五个失败发生在 `isInBuiltinRoot` 断言：统一命令选择用户 SDK，
而测试要求仓库内固定 CJO fixture。失败尚未进入状态读取，不能归为反序列化状态错误。

XML 仅归档修改时间处于 2026-12-07 02:39:00–03:01:00 的文件。
后续验证单独登记，不覆盖本轮证据，不跨窗口累计通过数。

原始证据 SHA-256：

- `gradle.log`：`B1F0EC4ECCAFC2EA334261928A0DF6E56715812936F8431B196D279909F8879C`
- `command.ps1`：`C7DDAA6C6D790517F28A65DED588F9856C75A71F6D2C6D8180329CA07F41E406`
