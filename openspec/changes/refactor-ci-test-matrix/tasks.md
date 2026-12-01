# 任务：CI 测试分组与 SDK 版本诊断期望重构

## 1. 测试清点与基线

- [x] 1.1 清点所有 workflow 中执行的 Gradle 测试命令、SDK 安装、timeout、artifact 与触发条件。
- [x] 1.2 按行为给测试分类：frontend、backend、middleware/mock、SDK compatibility、real project、native/JNI；明确 CFIR 归 frontend。
- [x] 1.3 生成“测试类/生成式测试数据 → 领域/SDK 依赖/suite”的可审查清单，标出混合 Gradle 模块和 `LibraryBinaryDecompiled` 数据；耗时基线另由 1.4 收集。
- [ ] 1.4 收集各测试域、SDK suite 和 real-project suite 的基线耗时/慢测分布，据此确定最终 job 切分、并行度及每组 timeout 预算；历史整仓与模块耗时样本记于 `ci-duration-baseline.md`，独立 suite/job 分布待 7.5 的新流程完成后补齐；所有现有测试类别在本变更中都有明确归宿。
- [x] 1.5 核实 `CANGJIE_CJD_SDK_DIR`、真实 SDK 宏测试、RealProject 与 LLVM/JNI 在各 workflow 下的实际启用/跳过状态。

## 2. 版本化诊断期望

- [x] 2.1 定义并文档化 `DIAGNOSTIC_VERSION_AXIS` 与每条诊断区间标记语法；锁定 `[lower, upper)`、`*`、比较式、精确版本、无区间标记和数值版本比较语义，明确 `CJC_VERSION` 取 manifest 的实际编译器版本映射、`SDK_VERSION` 取 SDK release 版本。
- [x] 2.2 实现通用 `ExpectedDiagnostic` 模型：诊断名、源码区间、版本轴和可选版本区间。
- [x] 2.3 统一/复用 CFIR inline marker、analysis diagnostics 和 CJC golden verifier 的诊断期望解析，避免各 verifier 独立实现不同语法。
- [x] 2.4 从测试上下文提供经验证的 SDK release 与实际 CJC 版本，并按声明的 axis 选择对应版本过滤期望集合；区间外仍执行精确比较并捕获 unexpected diagnostics。
- [x] 2.5 增加边界用例：下界命中、上界不命中、精确版本命中、从指定版本后消失、区间中出现、无区间全版本、诊断缺失、区间外意外出现、区间逗号不被当成诊断分隔符。
- [x] 2.6 增加非法语法与 fail-fast 用例：未知 axis、无法解析版本、倒置区间、重复/冲突规则和未声明版本来源。
- [x] 2.7 审查真实 SDK/CJC 诊断 fixtures；当前未发现按 CJC/SDK 版本分叉的活动诊断 fixture，因此不虚构区间期望。保留既有 `LANGUAGE_VERSION` 语义用例，并由版本化 parser 单元用例覆盖两条外部工具链轴。

## 3. SDK descriptor 与外部编译器

- [x] 3.1 引入统一的测试 SDK descriptor，携带 SDK 路径、声明版本、实际 CJC 版本、平台、标准库和 sidecar/macros 等组件路径与可用能力。
- [x] 3.2 CI 通过 `CANGJIE_HOME` 和显式版本属性选择 CJC；校验 `cjc --version`，移除 CI 对 runner 用户目录扫描 SDK 的隐式回退。
- [x] 3.3 审查 `CjcTestModuleCompiler` 与 `TestModule.languageVersionSettings` 的关系；当前调用不向 CJC 传入仓库语言版本参数，版本期望只读取外部 CJC/SDK identity，避免混淆两种版本轴。
- [x] 3.4 给 `CjcTestModuleCompiler` 实现输出并行读取、有限等待、超时销毁进程树、完整失败上下文和可配置单编译 timeout。
- [x] 3.5 实现 `.cjo` 缓存，键包含 CJC/SDK 版本、平台、源码/依赖摘要、参数、标准库身份及实际使用的语言版本参数。
- [x] 3.6 对缓存 artifact 校验内容与来源身份，并提供禁用缓存的排障方式。
- [x] 3.7 将 LSP 宏真实集成、CJC golden/LLT 等所有外部编译器调用接入同一 bounded process runner；逐个清除无 timeout 的 `readText()` + `waitFor()` 路径。
- [x] 3.8 全仓搜集 `ProcessBuilder`/`CjcProcessRunner`/SDK executable 调用：CJC、宏包编译和 cjpm 统一使用 `util` 的 bounded process runner；SDK LSPMacroServer 保留协议管道/Windows Job 专用启动，以 300 秒默认的可配置 send/receive deadline、stderr reader 和强制终止处理超时；其余直接进程调用是 Git、测试用 JVM 或 LLVM 工具，不属于 CJC/SDK server。

## 4. Gradle 测试分组

- [x] 4.1 建立 frontend 子任务：语法/PSI、编译器前端与 CFIR、Analysis API/low-level API。
- [x] 4.2 建立 backend 子任务：IR 与序列化纯单测、JVM codegen、LLVM/JNI integration。
- [x] 4.3 建立 middleware 子任务：macro mock/process、LSP 协议与端到端、SDK runtime/binary compatibility。
- [x] 4.4 实现生成式测试文件级 `// TEST_SDK_SUITE:`、`// TEST_TAGS:` 与 `// TEST_SDK_COMPONENTS:` 元数据；复用已有 `TestEntityModel.tags` / JUnit5 `@Tag` 生成功能，确保 `.cj` 用例逐条路由到 suite 并校验组件要求。
- [x] 4.5 将 `RealProjectAnalysisTest` 拆为按 projectId 可选的独立 task/profile；补齐 `sdkCompatibility + realProject` 元数据，分别设置 PR/nightly/manual 的触发和 SDK profile。
- [x] 4.6 保留开发者本地运行完整测试的入口；确认 CI 的领域任务不会隐式再次调度根级全仓 `test`。
- [x] 4.7 为每个 CI job 提供独立测试结果 artifact 名称与 timeout。
- [x] 4.8 增加根级 Gradle orchestration profile：`sdkRequiredTest`、按 suite 的 `sdkCompatibilityTest`、`pinnedSdkTest`、`realProjectTest` 与普通 CI；当前 SDK 测试均使用 JUnit 5 tag 正向筛选，本地 `test` 仍跑全量，SDK task 要求至少发现一条测试。
- [x] 4.9 新增 `sdkTestInventory`，运行 test-generator task 后读取 generated `TestMetadata`/JUnit tags，并将直接 Kotlin `@SdkTestMetadata` 方法按 test-data 根目录与方法名映射到 fixture；输出测试 ID、源码位置、fixture、组件与 suite，并拒绝未分类或没有测试 ID 的 SDK fixture。
- [x] 4.10 根级 Gradle orchestration 按领域路径归组，并从测试元数据生成 SDK suite 项目集合；新增 SDK 测试到已注册 suite 后不需维护模块白名单或修改 Action workflow。
- [x] 4.11 新增 `resolveSdkTestMatrix`，只读取 SDK manifest、suite 注册表和源码版本区间（不安装 SDK、不编译/运行测试），生成可供 GitHub Actions prepare job 使用的精确矩阵 JSON；CJC 与 SDK 轴分别按正确版本来源选择边界。
- [x] 4.12 实现 `@SdkTestMetadata(suite, components)` 并为直接 Kotlin SDK 测试补全元数据；SDK descriptor/process runner 验证工具链身份并输出身份日志，静态扫描测试源码中已知 SDK 路径/CJC runner 使用，拒绝漏标。
- [x] 4.13 新增 `sdk-test-suites.yml`，为每个 suite 注册 Gradle task、组件、触发策略、profile、timeout、artifact 命名及支持平台；校验 fixture/direct test 指定的 suite 存在且组件要求被满足。

## 5. SDK 支持矩阵

- [x] 5.1 新增完整仓库 SDK manifest，`supportedSdks` 记录 compatibility SDK；另设 `pinnedRegressions` 保存固定 1.0.0/1.1.3 等回归所需的精确包名、SHA-256、CJC 映射和 lifecycle，即使其不再受支持也可复现安装。
- [x] 5.2 实现 PR / nightly / release 三档 SDK 选择：PR 覆盖最低、最新及版本化诊断阈值两侧的受支持版本；nightly/release 可覆盖全部支持版本。
- [x] 5.3 修改 SDK discovery action：只使用 Gradle matrix resolver 与仓库 manifest 输出 suite/version/package/checksum；禁止镜像目录动态扩展矩阵。
- [x] 5.4 迁移全部现有 SDK 兼容用例：18 个真实 `CjcTestModuleCompiler` `.cjo` 输入及匹配的手写 Kotlin test IDs、真实 SDK macro/LSP 用例、所有真实 SDK CJD sidecar 分支；审查未发现活动的版本分叉诊断 fixture，区间语法通过 parser 单元用例覆盖。
- [x] 5.5 将真实 SDK CJD 分支从 assumption-skipped 状态迁入兼容 suite：由 SDK descriptor 定位 sidecar；移除固定 38 文件断言，使用逐版本 checked-in expected corpus/语义 oracle，验证缺失和新增声明，不得仅扫描实际内容自适应通过。
- [x] 5.6 区分 `sdkRequired`、`sdkCompatibility` 与 pinned：单 SDK 测试运行一次，固定 1.0.0/1.1.3 modules 黄金运行 pinned task，real-project 使用独立 profile；普通 CFIR/Analysis API、后端和 LLVM/JNI 不随 SDK matrix 重复。
- [x] 5.7 用 `ci/scripts/test_resolve_sdk_test_matrix.py` 验证故意不同的 SDK/CJC 映射按对应 axis 选阈值两侧、精确规则选目标与邻接版本、缺失边界报告 fixture/axis/侧别；当前真实 manifest 的 PR resolver 输出同时携带 SDK/CJC 版本。真实编译器诊断 fixture 的端到端覆盖保留在 7.3。
- [ ] 5.8 对支持清单中的每个 SDK/capability 执行安装布局验证，确认 `cjc`、stdlib、macro server、CJD sidecar 与声明一致。
- [ ] 5.9 用真实归档继续核验所有支持 SDK 的 sidecar presence/absence；当前 1.1.5 与 1.2.0 的安装日志证明旧声明错误，已移除该能力，并由 CJO suite 的 `SdkComponentCapabilityTest` 校验实际运行版本。暂无正向 CJD SDK；保留 checked-in 语义 oracle，待发布含 `.cj.d` 的归档后运行。

## 6. GitHub Actions workflow

- [x] 6.1 重构 `main-tests.yml` 为 frontend、backend、middleware、`prepare_sdk_matrix`、SDK compatibility suite/version matrix、pinned SDK 与慢速 real-project 等完整 job 集合；所有动态 matrix job `needs` prepare job output。
- [x] 6.2 普通 frontend/backend/middleware job 不安装 SDK，只调用领域 Gradle task 并排除 `sdkRequired`/`realProject`；SDK compatibility 由专用 task 执行，本地 `test` 默认仍运行全量。
- [x] 6.3 将 `build_llvm_jni` 构建与 backend/native 测试通过单次 artifact 连接，不与 SDK matrix 相乘。
- [x] 6.4 为每个 job 设置独立 timeout，CJC 单次编译 timeout 小于 job timeout；基于真实耗时分布调优留待 1.4/7.5 的运行验收。
- [x] 6.5 为每个 job / SDK / 子组生成唯一测试结果 artifact 名称，并保留失败 job 的 XML 与报告。
- [x] 6.6 让 PR 快速测试只由 `main-tests.yml` 执行；快速测试和提交信息校验均成功且符合仓库发布规则后，调用仅负责发布的 `publish-preview.yml`。`publish-dev.yml`、`release-please.yml` 复用共享测试策略；删除重复的无分组全仓 test 命令。
- [x] 6.7 配置 workflow concurrency 与 matrix `max-parallel`，避免共享 runner 资源造成过载；并行度不替代单 job timeout 治理。
- [x] 6.8 SDK compatibility jobs 使用 `resolveSdkTestMatrix` 输出的 suite/version matrix，传入 `suiteId` 调用注册表解析出的单一 Gradle suite task，并传入同一 SDK descriptor；禁止一个 matrix entry 执行其它 suite。
- [x] 6.9 `discover-cangjie-sdk-versions`/setup action 从 supported 或 pinned manifest entry 安装精确 package；SDK archive cache 在 hit/miss 后均先校验 manifest SHA-256，再校验 `cjc --version` 和所有声明组件。缓存 key 包含 SDK version、archive SHA 与平台。
- [x] 6.10 将真实项目 test 搬到独立慢速 workflow；matrix 使用 `projectId × sdkVersion`，每个项目有独立 Gradle selector、timeout 和结果 artifact；nightly 使用所有支持版本，手动触发支持指定 profile。
- [x] 6.11 pinned SDK regression jobs 为 1.0.0 / 1.1.3 传入精确 descriptor，避免通过 Windows 默认路径或 runner 本机扫描隐式跳过/选错。

## 7. 迁移与验收

- [ ] 7.1 迁移验证期间以旧 CI 报告作为对照，比较发现数、失败数、耗时和 SDK 覆盖；发布重构结果前不保留旧的整仓多 SDK 路径。
- [ ] 7.2 对比新旧测试报告，证明没有测试因 tag/filter/生成式测试选择而遗漏或重复运行。
- [ ] 7.3 用至少两个真实 SDK/CJC 映射运行同一份版本区间诊断 fixture，分别验证 CJC_VERSION 与 SDK_VERSION 轴边界和实际版本来源。
- [x] 7.4 CI run `46729335591` 中 `BoundedProcessRunnerTest` 的输出截断与进程树清理用例均通过；CJC timeout/error 路径报告命令、SDK/CJC 身份和输出尾部。
- [ ] 7.5 将 PR 主流程的每个 job 控制在其独立 timeout 内，并记录拆分前后的 p50/p95 与总 wall-clock 时间。
- [x] 7.6 移除旧的“每个发现 SDK 执行整仓测试”路径；更新 CI 维护文档和本变更的实施记录。
- [x] 7.7 静态验证 `prepare_sdk_matrix` 只解析 manifest/源码 metadata、无 SDK 安装或测试生成步骤，动态 job 通过 Actions `needs` 消费输出；实际版本阈值边界由 5.7/7.3 验收。
- [x] 7.8 核对 CJD 正向语义 oracle：固定 `std.math.RoundingMode` 的 APILevel 与成员集合，以及 `std.console` 三个 Byte 别名边界；全量审计拒绝歧义和未归因声明。absence/capability 用例将 manifest 预期与实际 sidecar 存在性比较；真实含 sidecar 发布包的执行验收仍留在 5.9。
- [x] 7.9 CI run `46729335591` 中 SDK 1.0.0 首次下载并校验归档 SHA，SDK 1.2.1 后续命中归档 cache 后再次校验 SHA；两条路径均核对 CJC 身份与声明组件，且 `sdkCacheEnabled=false` 可绕过缓存。
- [x] 7.10 resolver 输出核验 PR 的 6 个与 nightly 的 24 个唯一 `projectId × SDK` 组合；每行有 45 分钟 timeout 和唯一 artifact。`real-project-tests.yml` 将行直接交给 GitHub matrix，每行独立运行/重跑并上传报告。
