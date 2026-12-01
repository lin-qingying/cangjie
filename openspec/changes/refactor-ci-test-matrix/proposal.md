# CI 测试分组与 SDK 版本诊断期望重构

## 为什么

当前 `.github/workflows/main-tests.yml` 动态发现镜像中的 SDK 版本，并在每个 SDK job 中执行整仓 `./gradlew test`。每个 job 的超时为 120 分钟。SDK 数量变化会直接扩大整仓测试的重复次数，而纯前端、后端单测也被放进 SDK 矩阵。

测试框架还存在两个相互独立的版本轴：测试指令 `LANGUAGE_VERSION` 控制仓库内 CFIR 前端语义；`CANGJIE_HOME` 决定外部 SDK/CJC 及其标准库。`LibraryBinaryDecompiled` 测试会由外部 `cjc` 编译 `.cjo`，但测试模块上的语言版本设置没有传入 `CjcTestModuleCompiler`。因此当前 SDK 矩阵既没有清晰表达语言版本覆盖，也没有明确限制哪些测试真的依赖 SDK 版本。

外部 `cjc` 进程在 `CjcTestModuleCompiler` 中没有超时。即使 Actions job 设置了 120 分钟超时，单次编译挂起仍会一直占用 job，直到 job 被杀掉。

## 变更内容

1. 将 CI 测试按前端、后端、中间件/集成拆分，并在每个领域内继续拆成可独立运行、可分别设置超时的测试组。CFIR 和 Analysis API 测试归入前端。
2. 普通测试每个提交运行一次；需要 SDK 但不要求跨版本验证的用例在一个 canonical/pinned SDK 上运行。多 SDK 矩阵只运行经明确分类的 SDK 兼容性测试；采用维护的支持版本清单，不再因镜像新增版本目录自动扩张整仓测试矩阵。
3. 为 SDK/CJC 版本相关的诊断期望增加区间规则。测试文件可声明当前版本轴，并为单条诊断指定区间；区间外预期该诊断不存在。
4. 显式记录测试所用 SDK/CJC 版本，给外部编译进程增加超时、退出清理和可定位日志，并按工具链与输入身份缓存 `.cjo` 测试产物。
5. 将真实项目、LLVM/JNI、LSP/宏及 SDK 二进制兼容测试安排到适合的 CI 组，避免被每个 SDK job 无差别重复。
6. 统一 `main-tests`、`publish-preview`、`publish-dev` 和 `release-please` 中的测试入口，避免多个 workflow 各自执行整仓测试。

本次变更迁移所有现有真实 SDK/CJC 测试：`.cjo` 编译/反编译、真实宏与 LSP、CJD sidecar、固定版本 SDK 回归及真实项目验收。触发策略决定运行哪些 suite，PR/nightly/release profile 决定已触发 suite 的 SDK 版本；不留待后续重构的测试类别。新增测试在已注册 suite 中加标签、suite 和组件声明即可自动进入对应 Gradle task 和 Action matrix。

## 功能 (Capabilities)

### 新增功能

- `ci-test-orchestration`: 前端、后端、中间件/集成测试分组、子分组、超时与产物治理。
- `versioned-diagnostic-expectations`: 基于 CJC 版本区间选择单条诊断的期望结果。
- `sdk-compatibility-test-scope`: 明确 SDK 支持矩阵与需要多 SDK 执行的测试集合。

### 修改功能

（无现存 OpenSpec 基线规范；本变更新增上述能力规范。）

## 影响

- GitHub Actions：`.github/workflows/main-tests.yml`、`publish-preview.yml`、`publish-dev.yml`、`release-please.yml` 及 SDK 安装/发现 action；
- 测试基础设施：`tests/test-infrastructure`、CFIR/LLT 诊断解析和比较器；
- SDK 编译测试框架：`analysis/analysis-test-framework` 的 `CjcTestModuleCompiler` 与 `CompiledLibraryProvider`；
- 测试数据：使用外部 CJC 或 SDK 生成/读取二进制产物的相关 fixtures；
- 构建配置：通用 Gradle 测试标签、组件能力、suite 聚合及 SDK matrix resolver，使新测试可以通过元数据加入现有任务。
