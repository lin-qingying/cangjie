# PSI 原始诊断与成员发现契约

实现提交：`98820b2837ea53a7a28d5ab676b2a40bd32179d3`；日期 2026-12-04。

- Collector 保留原始 hint 的来源、坐标和内容；mainRange/nativeHints 独立保存规范化来源与范围。
- 官方 operator 文案保留末尾空格；普通接口无体函数必须声明返回类型，英文大小写与 SDK 一致。
- 声明宏只暴露一次真实 input declaration。主/次构造器由宿主 typed getter 发现，真实 parent 仍为 macro input。
- 缺体错误的 native point 为 ')' 后；PSI/LT 比较同一发布范围，不把下一 token 处的零宽实体载体当作诊断坐标。
- abstract 的完整声明/keyword 两条范围逐一验证，并保留两个物理错误及真实直接成员，未制造整声明错误包装。
- lazy body 的 hint 可显式引用父快照，完整 LT 则可使用本输入来源。比较有效快照身份和绝对坐标；其他 DTO 字段、原生坐标独立算法及原始 hint 保真检查全部保留。

## 验证窗口

| 窗口 | common | PSI |
| --- | --- | --- |
| R1 | 96 passed、0 failures/errors/skips | 895 passed、2 failed；原 9 个 CI 失败均通过，余两项为 lazy/eager hint 表示比较 |
| R2 | UP-TO-DATE，不重复计执行数 | 897 passed、0 failures/errors/skips |

R2 exit 0，BUILD SUCCESSFUL in 1m 22s。common 的生产代码在 R1→R2 未变化。
改动行 KtLint 1.8.0：435 个文件，0 findings；Git diff --check 通过。
原始输入 SHA/JUnit suite 见 inputs.json；105 份完整 JUnit、两轮日志与官方 SDK JSON 见 evidence.zip。
SDK 1.1.3 验证消息与范围；源码语义核对固定 N `14276740ffec1262b81b6b5236b1d840af270b37`、K `3c7a5041f238102285764d370665f56f587f9dc4`。
PSI 诊断/声明契约及 hint 比较分别获 scoped ACCEPT；没有手改生成类。

## 后续

c5d546a68 的新 CI 已证明基线 SDK 1.1.3 成功安装，原 Macro SDK/core 缺失组消失。
frontend-syntax 仍有两个 SOURCE 类型完成失败（IdealInt 与 tuple of IdealInt）；CLI 独立写出阶段/配置副本断言、macro token completion guard 另行处理。后端 JNI 失败不进入当前实施范围。
本切片不关闭原 70 项、P0–P10、完整 SOURCE/类型系统。账本仍为 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验。PR #20 保持 Draft，LSP 暂停，后端实施跳过。
