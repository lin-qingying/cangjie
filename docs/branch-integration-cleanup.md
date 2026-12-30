# 历史工作分支整合与清理

2026 年 12 月 30 日，以主仓 main `02ce932edff45bbea20a64bf0307537adace3952` 和独立插件 main `7dec1064943402726eafd75ea2cf9e368eac3a04` 核对本地及 GitHub 分支。分支保留或删除依据实际源码与回归合同，不能将 `git cherry` 的补丁计数直接视为遗漏功能数。

## 主仓候选分支

| 分支 | 原提交 | 整合结果 |
| --- | --- | --- |
| `codex/cjmp-core-constraints` | `125b0902be600a76ce59845fce3b4873b2fcedbb` | class-like 导入已逐字包含；模块逻辑身份、两组泛型约束与真实 LL 回归已在 main 的当前实现及 CJMP 验收中保留。 |
| `codex/cjmp-g5` | `017c24212774951a4947827ce7c29eb7f9a4548c` | 共享 TYPES 词法配置、LSP 先等待请求收尾再释放分析资源、完整测试分组及 CJMP 门禁均由 main 后续实现承接。 |
| `codex/cjmp-regressions` | `7e9024ad0665e05291b01010eff3a7fd75205c6d` | 当前 main 保留真实依赖/阶段装配、名称 provider 合同与 canonical supertype 错误处理；旧删除的 fixture 在 main 同样已删除，不能将不存在的路径误判为遗漏。 |
| `codex/cjmp-main-integration` | `1dadc6acd111190b7447be1385c40d9b83665659` | 注解及函数值调用的源码身份已由 main 当前实现承接；宏转义改用 `MACRO_TOKEN_ESCAPE` 承载相邻原叶并供 Tokens/高亮消费。补入遗漏的统一实参映射及原回归测试。 |
| `codex/cjmp-framework-implementation` | `c030a336d2de655c5a963af1872a231faa8c610b` | 旧工作区快照包含大量生成物、验证输出和外部参考内容。当前一方框架由 main 后续实现承接，不重新引入旧快照的生成物、外部镜像或过期版本配置。 |

统一实参映射由完成器提供参数绑定，Analysis API 负责恢复原编辑 PSI：展开合成变参数组、解开 named/inout 包装、保留脱糖 block 的整体来源与括号表达式边界。函数、枚举构造器及错误候选共同使用这一入口，不再分别维护来源投影。变参数组遇到缺失来源时保留已经映射的真实参数并终止该组，保持旧分支原回归合同。

本地验证包括原 `ArgumentSourceMappingContractTest`、公开引用服务、签名、函数值调用、枚举构造器和错误调用合同，共 17 项通过，失败/错误/跳过均为 0。新文件经 ktlint 验证；正式版本保持主仓 `1.2.0`、插件 `2.2.0`。

## 分支清理与工作区保留

已经由 main 包含的分支、补丁等价分支和本次正式发布整合分支不再保留。插件的 `psi`、inlay hints 和发布分支已由其 main 完整包含；无共同祖先的 `analyze`、`master` 是旧插件历史。主仓旧 release-please 分支只修改发布日志和版本并提出 `3.0.0`，不符合本次 `1.2.0` 发布要求。

工作树中存在大量未提交修改。清理已检出分支时，只把对应工作树 HEAD 固定在其原提交，再删除分支引用；不删除工作树目录，不改变源码或 index。旧工作区保留在原提交上，本地 main 引用快进到远端 main。原分支提交身份及清理结果保存在本次工作区的 `build/branch-cleanup/`，该目录不参与产品构建和发布。
