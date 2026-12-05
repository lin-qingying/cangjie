# 非局部初始化器 CFG 与全局读取证明

源码提交：`8ca241e52784c31cbab73428c2974e126bdeaad8`。
CI 配置提交：`a8c9f5952`。日期：2026-12-04。

## 实现与验收

- FieldVariable 与 PatternVariable 共用真实 VariableInitializer 图；非局部 owner 自持图，局部声明的图引用保持 null，使用宿主函数图。
- normal/replay 均在 initializer 图内完成实际 binding 的 declaration transfer；保存成功图后发布 BODY。已完成事件按 owner/current RHS/type 校验复用，不能靠已知类型跳过新图。
- GlobalInitializer 证明来自当前 owner 图、真实声明出口、Entry 来源、RHS 完成值及当前 binding；不改 export initialized 位，不把 initializer 值直接复制为后续读取值，也不授予局部或实例字段全局证明。
- PATTERN_VARIABLE keeper 同代恢复图。PATTERN_BINDING 只保存/恢复 ownedInitializer，避开派生 initializer 的禁止写入路径。
- 生成类均由生成器更新，没有手改 TestGenerated。

## 同一 R3 窗口

| 模块 | 实际执行 |
| --- | --- |
| tree owned-copy / rebuild | 34 |
| resolve exceptional CFG / readonly / structural return | 41 |
| PSI + LightTree initializer / SOURCE canonical | 34 |
| LL cold explicit/inferred global / keeper / body edits / context | 32 |
| AA NormalSource / DependentSource / CodeFragment / LibraryBinary DataFlowInfo | 40 |

合计 **181 passed，0 failures/errors/skips**；Gradle exit 0，BUILD SUCCESSFUL in 14m 10s。
inputs-r3.json 保存工作区实际输入 SHA-256 和 JUnit suite 标识。R1/R2 失败日志分别保留，不叠加重复计数。
最终改动行 KtLint 1.8.0：431 文件，0 findings；Git diff --check 通过。
工具链：queue Corretto 17.0.17、Gradle/test Corretto 21.0.9。

官方 SDK cjc 1.1.3 静态编译了显式/推断全局 API 夹具和三份 LL 夹具，exit 0。
globalInitializerRuntime.cj 由官方 cjc 实际编译并执行，exit 0，stdout 为 seed、42、42 各一行，stderr 空。
此运行证明官方语言初始化一次的语义；本项目的 frontend CFG 由上述真实 binding/事件断言验证，没有运行本项目后端。

## CI 环境

cbca42166 的 frontend-syntax 原始 XML 显示 143 个 Macro SDK 未配置失败、42 个 core 缺失失败；9 个 PSI 差异单独处理。
默认前端/middleware domain job 现在复用既有 SDK setup action，从清单选唯一 linux-x64 1.1.3 条目，保留归档 URL/SHA/CJC identity、组件校验和缓存。ordinary/sdkRequired/pinned/compatibility 的筛选和矩阵保持原样，backend 配置未改。
actionlint 1.7.12（官方发行 asset digest 已验证）及实际 Node 清单选择脚本校验通过；配置门 scoped ACCEPT。新远端 CI 尚待运行证明，不能记为通过。

## 原始证据与余额

evidence.zip 保存 17 份 R3 原始 JUnit、三轮完整日志和官方编译/执行记录；SHA256SUMS 校验归档。
框架/语义阅读采用固定 Kotlin `3c7a5041f238102285764d370665f56f587f9dc4`、固定官方源码 `14276740ffec1262b81b6b5236b1d840af270b37`。
初始化器 ownership/event、全局读取证明、keeper 和 CI bootstrap 各自获 bounded/scoped ACCEPT。

下一项修复 9 个 PSI CI 差异；class initialization chain、forward initialization DAG 与完整 SOURCE/P0–P10/70 项继续开放。
原账本保持 0/70 完整关闭、17 明确未完成、53 待逐 item-key 复验。PR #20 保持 Open/Draft；LSP 暂停，后端实施跳过。
