## ADDED Requirements

### Requirement: 独立 Maven 消费
宿主 SHALL 从自身平台 profile 和 Maven 解析完整前端发布集，禁止依赖相邻主仓源码。所有前端依赖 SHALL 使用同一严格版本。

#### Scenario: 分平台打包
- **WHEN** 宿主选择 263
- **THEN** 使用 263 IDE 和 `ij263` 前端发布集，插件版本带平台标识，兼容下限不低于编译 SDK

### Requirement: 打包前校验完整工件集
宿主 SHALL 校验契约、完整工件清单、分支、SDK、来源、版本、JAR 元数据及 SHA-256；生产与测试 classpath 均不得混用平台或发布集。

#### Scenario: 混入另一平台
- **WHEN** 262 classpath 出现 261 工件
- **THEN** 打包和测试前失败，并指出工件和不匹配字段

#### Scenario: 缺少完成契约
- **WHEN** 解析到旧版或未完成的前端发布版本
- **THEN** 不允许打包，明确要求先发布完整契约

### Requirement: 真实产品验收
宿主 CI SHALL 对三个平台分别构建产品、运行平台声明与关键集成测试及 Plugin Verifier，兼容上限 SHALL 限定当前分支。

#### Scenario: SDK 最低补丁约束
- **WHEN** 使用完整 SDK build 编译
- **THEN** 描述符 sinceBuild 等于 profile 的完整最低 build，而非整个主分支
