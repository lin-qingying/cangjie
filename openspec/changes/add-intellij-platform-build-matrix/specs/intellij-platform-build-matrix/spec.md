## ADDED Requirements

### Requirement: 显式平台构建
系统 SHALL 使用固定 261、262、263 profile 选择 SDK、编译工具和独立输出目录，拒绝未知平台及冲突覆盖；普通发布和平台发布 SHALL 分开。

#### Scenario: 选择 262
- **WHEN** 使用 `-PintellijPlatform=262`
- **THEN** 全部一方模块编译使用 262 SDK，IDE 发布版本带 `ij262`，输出不得覆盖 261 或普通产物

#### Scenario: 未知平台
- **WHEN** 选择未声明的平台
- **THEN** 构建在配置阶段明确失败

### Requirement: 完整不可混用的发布集
系统 SHALL 重编八个生产门面和两个测试门面，记录统一身份并生成带 SHA-256 的完整发布契约。契约 SHALL 在所有工件上传及远端校验成功后发布。

#### Scenario: 部分上传失败
- **WHEN** 任意 JAR/POM 未上传或校验失败
- **THEN** 不发布该版本的完成契约，消费者版本指针不得切换

#### Scenario: 门面内容冲突
- **WHEN** 两个门面包含相同路径但不同内容的类
- **THEN** 完整工件集验证明确失败

### Requirement: 平台矩阵验收
CI SHALL 在独立 checkout 中逐平台执行完整工件构建、PSI、Analysis、stubs、增量失效、宏和 code-insight 定向验收；失败平台不得发布完成契约。

#### Scenario: 增加平台
- **WHEN** 新增平台 profile
- **THEN** 必须同时扩展主仓和宿主验收矩阵
