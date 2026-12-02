# ci-test-orchestration

## 新增需求

### 需求：测试按领域运行

CI **必须**提供可独立执行的前端、后端和中间件/集成测试组，并允许在领域内继续拆分测试子组。CFIR 与基于 CFIR 的分析测试**必须**归属前端组。测试分类**必须**基于测试实际依赖，不能只凭 Gradle 模块名称推断 SDK 依赖。

#### 场景：前端与后端分别执行

- **当** PR 触发主测试 workflow
- **那么** 前端和后端测试作为独立 job/子组运行，分别报告结果与耗时
- **并且** 后端测试不因 SDK 版本数量重复执行

#### 场景：CFIR 归类

- **当** CI 选择 CFIR diagnostics、resolution、Analysis API 或 low-level CFIR 测试
- **那么** 这些测试归入前端任务

#### 场景：领域内拆分

- **当** 某个领域的耗时接近 job 超时预算
- **那么** 该领域可按 parser/CFIR/analysis API、IR/JVM/LLVM、macro/LSP/SDK compatibility 等边界拆出子组
- **并且** 子组可单独重跑且有独立 timeout 和 artifact 名称

### 需求：普通测试只执行一次

主 PR 流程中的语言语义、普通前端/后端单测**必须**只执行一次。多 SDK matrix **不得**再对每个 SDK 运行整仓 `./gradlew test`。

#### 场景：SDK matrix 受限

- **当** CI 为多个 SDK 建立兼容性 matrix
- **那么**每个 SDK job 只运行显式标记的 SDK compatibility task
- **并且**普通 parser、CFIR、Analysis API、CHIR/JVM codegen 与 LLVM/JNI 单测不随 SDK 重复

#### 场景：JNI native library

- **当**后端 LLVM/JNI integration 需要本机动态库
- **那么**动态库构建一次并作为 artifact 使用
- **并且**其 synthetic compiler/API 用例不与 SDK matrix 相乘

#### 场景：普通 CI task 排除 SDK 标签

- **当**CI 运行 frontend/backend/middleware 的普通任务
- **那么**Gradle 排除 `sdkRequired` 与 `realProject` 标签
- **并且**开发者本地默认 `test` 仍保留完整测试集

#### 场景：SDK compatibility task 精确选择用例

- **当**Action 为某个 SDK 创建 matrix job
- **那么**job 调用根级 suite 入口并传入 `suiteId`，由注册表解析到该 suite 的 Gradle task
- **并且**该 job 只运行这个 suite 中标记 `sdkCompatibility` 的测试，不运行其它 suite
- **并且**JUnit tag/生成测试方法筛选结果为空时任务失败

#### 场景：动态 matrix 在前置 job 生成

- **当**workflow 需要 suite × SDK 的动态 matrix
- **那么**`prepare_sdk_matrix` job 在安装 SDK 前运行 `resolveSdkTestMatrix` 并发布 job output
- **并且**实际 suite matrix job 通过 `needs` 读取该 output
- **并且**resolver 不编译或执行测试，也不依赖当前机器已安装 CJC
- **并且**matrix entry 携带 registry 解析出的 suite task、required components 和 SDK/CJC identity

#### 场景：固定版本 task 不扩成版本矩阵

- **当**用例需要真实 SDK 但断言不是跨版本兼容性
- **那么**Action 对未固定的 SDK-required suite 选择组件匹配的最新支持 SDK 并调用 `sdkRequiredTest` 一次；对固定版本 suite 从 `pinnedRegressions` 安装精确 SDK 并调用 pinned-version task
- **并且**它不进入 `sdkCompatibilityTest` 的 PR 多 SDK matrix

### 需求：长耗时验收单独调度

真实项目 clone/build/analysis **必须**从 PR 普通测试组中独立调度，nightly 按完整支持 SDK profile 执行；workflow_dispatch 可选择 SDK profile。

#### 场景：真实项目测试

- **当**`realProject` 测试被选中
- **那么**workflow 显式选择它的任务和 SDK 策略
- **并且**JUnit tag 不能被当作自动排除依据
- **并且**nightly 对 manifest 中所有受支持 SDK 执行，而不是固定在单个 SDK
- **并且**三个项目与 SDK 版本拆成独立 matrix 维度，分别报告 timeout 和 artifact

### 需求：发布 workflow 使用统一测试策略

发布与预发布 workflow **必须**调用共享的测试入口，不能各自恢复无分组的全仓测试命令。

#### 场景：publish 与 release 验证

- **当**运行 preview、dev 或 release workflow
- **那么**其测试依赖 PR 快速组或 release 完整兼容组
- **并且**测试组、SDK 清单和 timeout 来自统一定义

#### 场景：预览包发布

- **当**同仓库 PR 的快速测试和提交信息校验都成功
- **那么**`main-tests` 才调用只负责发布的 `publish-preview.yml`
- **并且**测试失败、提交校验失败或 PR 来自 fork 时不发布预览包
