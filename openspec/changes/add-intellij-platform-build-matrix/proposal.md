## 为什么

主仓库当前只按 261 SDK 构建，IDE 插件却需要支持 261、262、263。平台 API 和传递依赖会变化，单个前端工件不能凭验证器结果承诺所有版本；必须在主仓库建立可重复的分平台编译、发布及宿主验收链路。

## 变更内容

- 增加三个平台的固定构建 profile，统一 SDK、Kotlin、工具链、JVM 目标、平台库和兼容区间。
- **BREAKING**：IDE 工件使用带 `ij<平台>` 的独立版本和完整发布集契约；普通前端发布与 IDE 发布分开。
- 全部八个生产门面及两个测试门面逐平台重建，工件记录来源、SDK、版本和发布集身份。
- 宿主仓库保持独立 Maven 消费，打包前校验整个发布集与平台目标，拒绝漏包、混包和旧工件。
- CI 独立 checkout 构建三平台，先验收完整工件集再发布完成标记，禁止提前切换消费者版本。

## 功能 (Capabilities)

### 新增功能

- `intellij-platform-build-matrix`：主仓库分平台编译、输出隔离、工件集契约与发布验收。
- `intellij-platform-consumer-contract`：宿主分平台 Maven 解析、完整工件集验证及兼容声明。

### 修改功能

无。

## 影响

主仓库 settings、Gradle 构建约定、prepare 门面、发布任务和 CI；独立 `intellij-ide` 仓库的平台 profile、构建约定、打包验证、平台测试和 CI。编译器语言版本、CJC SDK 矩阵和 embeddable 语义独立保留。
