# 官方 `stdx.effect` 测试库输入

`stdx/stdx.effect.cjo.b64` 是官方 Windows 发行包
`cangjie-stdx-windows-x64-1.1.3.1` 中
`dynamic/stdx/stdx.effect.cjo` 的完整 Base64 编码。
原 CJO 保持不变，包含全部 89 个声明，包括抽象类 `Command<Res>`。
该资源用于读取官方库元数据；测试不执行其中的平台代码。

| 项目 | 值 |
| --- | --- |
| 官方仓库 | `Cangjie/cangjie_stdx` |
| 源码标签 | `v1.1.3` |
| `Command` 源文件 | [`src/stdx/effect/effect.cj`](https://gitcode.com/Cangjie/cangjie_stdx/blob/v1.1.3/src/stdx/effect/effect.cj) |
| Windows 发行版本 | `1.1.3.1` |
| CJO 编译器版本 | `1.1.3` |
| 包名 | `stdx.effect` |
| 原始文件大小 | `32608` 字节 |
| 声明总数 | `89` |
| 依赖包 | `std.core` |
| 原始文件 SHA-256 | `BF05D4F37568CD7800D783D924932E1A435714448D9EA5439E6EE507808904E5` |

测试资源处理将 Base64 解码到
`build/resources/test/officialEffect113/stdx/stdx.effect.cjo`。
`hostBindingSymbols/commands*.cj` 通过显式 `IMPORT_PATH` 引用该路径。
源资源目录仅保存编码文本；解码应复原原始文件的全部字节和上述 SHA-256。

这是官方 Windows CJO 的直接阅读输入，未重新编译或裁剪。
Linux 上读取该 Windows 元数据的行为需要由 Linux CI 验证。

`LICENSE` 原样保留同一发行包的 Apache-2.0 与 Runtime Library Exception
许可文本。`NOTICE` 保留该发行包 `Open_Source_Software_Notice.docx`
中的归属与许可文字。
