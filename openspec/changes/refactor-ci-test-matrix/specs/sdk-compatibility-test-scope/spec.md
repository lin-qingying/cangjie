# sdk-compatibility-test-scope

## 新增需求

### 需求：维护受支持 SDK 清单

SDK compatibility matrix **必须**来源于完整、仓库维护的支持版本清单，而不是运行时枚举镜像中的全部版本目录。`supportedSdks` **必须**记录每个版本的包名、固定校验和、实际 CJC 版本映射、平台和 SDK 组件能力；固定黄金使用的版本即使不再受支持，也必须通过 `pinnedRegressions` 独立保存包、校验和与生命周期。PR、nightly 与 release **可以**选择不同 SDK 子集；每个触发的 suite 必须运行该 suite 的完整测试集合。suite 的组件要求限定可运行该 suite 的 SDK，profile 决定该 suite 选择哪些 SDK 版本。触发策略决定运行哪些 suite，不改变测试分类。

#### 场景：镜像发布了新版本

- **当**SDK 镜像新增一个包目录
- **那么**CI matrix 不自动增加该版本
- **并且**只有更新仓库支持版本清单后它才进入受支持矩阵

#### 场景：新增版本化诊断边界

- **当**新增的测试 fixture 声明一个此前未出现的 CJC 版本阈值
- **那么**Gradle matrix resolver 根据受支持版本清单自动加入阈值两侧最近的 SDK
- **并且**若可用支持版本无法覆盖边界，resolver 在 matrix 创建前报告 fixture 和缺失边界

#### 场景：SDK_VERSION 轴使用 SDK release 边界

- **当**fixture 声明 `DIAGNOSTIC_VERSION_AXIS: SDK_VERSION`
- **那么**resolver 按 SDK release 版本而不是映射出的 CJC 版本选择两侧 package
- **并且**该 SDK 与 CJC 版本映射写入 test identity 和报告

#### 场景：固定版本不在当前支持矩阵中

- **当**一个回归仍需要已退役的固定 SDK
- **那么**安装器从 `pinnedRegressions` 读取精确 package、SHA-256 和 CJC identity
- **并且**该版本不会因此重新进入受支持 SDK compatibility matrix

#### 场景：SDK 安装缓存键随包校验和变化

- **当**SDK manifest 中某个 package 的 SHA-256 改变
- **那么**安装缓存键随之改变，旧缓存不能代表新 package
- **并且**cache hit 后仍校验 SDK release、实际 CJC identity 和 suite 所需组件

#### 场景：矩阵版本安装不匹配

- **当**matrix 声明一个 CJC/SDK 版本
- **并且**安装后的 `cjc --version` 与清单允许的身份不匹配
- **那么**job 在执行测试前失败并输出期望与实际版本

### 需求：SDK 测试显式声明依赖

SDK 依赖测试**必须**显式标记，并区分 `sdkRequired` 与 `sdkCompatibility`：所有多 SDK 用例必须需要 SDK；仅仅需要 SDK 的用例不因此自动进入多 SDK matrix。`sdkCompatibility` 用例**必须**同时带 `sdkRequired`。所有当前真实 SDK/CJC 用例都必须在本重构中迁移到明确 task；普通仓库单测不得因所处 Gradle 模块包含 SDK 测试而一并进入多 SDK matrix。生成式 fixture 使用 `TEST_SDK_SUITE`/组件 metadata，直接 Kotlin 测试使用 `@SdkTestMetadata`；新增测试不需修改 Action YAML。

#### 场景：同一 Gradle 模块混有普通测试和 SDK 测试

- **当**模块同时包含 SDK 无关与 SDK 兼容测试
- **那么**普通 CI task 排除 SDK 标签，SDK task 只选择 `sdkCompatibility`
- **并且**Gradle 不通过整个模块路径把普通测试重复放入每个 SDK job

#### 场景：SDK 单版本测试

- **当**用例需要固定 SDK 版本或仅作为一次性环境验收
- **那么**它标记为 `sdkRequired`，由单 SDK/pinned task 运行
- **并且**它不会只因需要 SDK 而进入多个 SDK 的 matrix

#### 场景：LibraryBinaryDecompiled 测试

- **当**测试框架将源码通过外部 `cjc` 编译为 `.cjo`
- **那么**实际调用 `CjcTestModuleCompiler` 的用例进入显式 `.cjo` 兼容性 corpus
- **并且**同模块内其它普通分析器用例不自动进入 SDK matrix
- **并且**standalone 的 `LibraryBinaryDecompiled` 输入通过 `CjcTestModuleCompiler` 调用真实 CJC 并进入 SDK suite

#### 场景：SDK 宏服务器 smoke

- **当**测试启动某 SDK 自带的 `LSPMacroServer` 并加载该 SDK 运行库
- **那么**该 smoke 按 PR/nightly/release SDK 策略运行

#### 场景：宏服务器协议集成

- **当**协议集成测试调用 SDK 自带 `LSPMacroServer` 或该 SDK 的 CJC
- **那么**全部相关协议测试进入 `sdkCompatibility` suite
- **并且**PR profile 对每个选定 SDK 执行它们，nightly/release 对完整支持版本执行

#### 场景：真实项目测试

- **当**测试从外部仓库检出项目并用 SDK 执行 `cjpm` 构建
- **那么**它进入独立的 real-project workflow/task
- **并且**nightly 在所有支持 SDK 上执行，PR 快速测试不因慢项目构建而扩展到全 SDK matrix

#### 场景：SDK 无关的 LLVM/JNI 测试

- **当**测试构造仓库内 synthetic IR 并调用 LLVM/JNI API
- **那么**它在 backend/native 组运行一次，不进入 Cangjie SDK 版本矩阵

#### 场景：CJD sidecar 按 SDK capability 执行

- **当**SDK manifest 声明一个版本提供 CJD sidecar
- **那么**CJD suite 从该 SDK descriptor 定位 sidecar 并执行真实验证
- **并且**逐版本 checked-in expected corpus 或明确的语义 oracle 验证声明覆盖；不能只遍历实际文件后把结果当作期望
- **并且**manifest 声明有 sidecar 但安装包缺少它时 job 失败；manifest 声明不支持时执行对应的 absence/capability 验证

### 需求：外部 CJC 调用可控且可复现

外部 `cjc` **必须**由明确 SDK descriptor 选择，进程**必须**有超时和进程树清理，日志**必须**提供排查所需的版本、命令、耗时和输出。缓存身份**必须**包含影响二进制产物的完整工具链与输入维度。

#### 场景：CJC 编译超过限制

- **当**外部 CJC 超过配置的单次编译等待时间
- **那么**测试框架终止该进程及其子进程，并报告模块、CJC 版本、命令、超时值及输出尾部
- **并且**该测试不依赖 GitHub job 超时才终止

#### 场景：相同测试输入跨 SDK job

- **当**相同源码在不同 CJC/SDK 版本下编译
- **那么**缓存键不同，禁止跨版本复用不兼容的 `.cjo`

#### 场景：缓存内容校验

- **当**命中编译产物缓存
- **那么**框架仍校验输出目录与 `.cjo` 内容完整性
- **并且**产物不完整时重新编译或明确失败

### 需求：SDK matrix 有可追踪的正向选择

SDK matrix **必须**调用显式 `sdkCompatibilityTest` Gradle task；生成测试数据以文件级标签选择，JUnit 5 测试以 JUnit tag 选择，JUnit 4 测试以 category 或 inventory 提供的精确 class filter 选择。matrix job **必须**证明至少运行了一条预期 SDK 测试，并记录测试 ID、fixture 路径和 SDK/CJC 身份。

需要 SDK 但不做版本矩阵的用例**必须**通过 `sdkRequiredTest` 在满足组件要求的最新支持 SDK 上执行一次；绑定特定历史版本的黄金通过 pinned-version task 执行。根级聚合 task 从 suite metadata 自动生成项目选择，不维护另一份模块白名单，也不能依赖“先跑所有测试再靠 assumption 跳过”。

#### 场景：版本化诊断的边界覆盖

- **当**测试输入以 `CJC_VERSION` 或 `SDK_VERSION` 作为诊断期望轴并声明版本区间
- **那么**它必须带 `sdkCompatibility` 标签，并由 SDK matrix 执行
- **并且**PR profile 必须按声明轴的版本来源覆盖区间阈值两侧可用的受支持 SDK 版本

#### 场景：新增同类测试可直接进入现有 workflow

- **当**开发者在已注册兼容 suite 的 Gradle 模块增加生成式 fixture 或 Kotlin 测试
- **并且**声明 `sdkRequired`、`sdkCompatibility` 及所需 SDK 组件
- **那么**Gradle 自动将它加入该 suite 的 test inventory 和 matrix task
- **并且**不需修改 GitHub Actions workflow、全局 module 白名单或重复维护测试类名

#### 场景：SDK fixture 映射到生成式或手写测试 ID

- **当**带 SDK suite 元数据的 fixture 由 test generator 生成测试，或由手写 Kotlin 测试方法执行
- **那么**`sdkTestInventory` 校验 generated `TestMetadata`，或校验 Kotlin `@SdkTestMetadata` 方法与 test-data 根目录/方法名的映射
- **并且**缺少测试 ID、suite、组件或 SDK 标签不匹配时 inventory 失败

#### 场景：重构完成时不存在未分类 SDK 测试

- **当**SDK 测试重构验收完成
- **那么**`sdkTestInventory` 中每条测试都映射到普通、sdkRequired、sdkCompatibility、realProject 或 pinned-version task
- **并且**所有环境变量 gate 都在相应 workflow 中有显式设置或显式缺失能力验证
- **并且**不以 assumption skip 作为 CI 中真实 SDK 测试的默认调度方式

#### 场景：suite 组件要求驱动 SDK 选择

- **当**fixture 或 Kotlin test 声明 `TEST_SDK_SUITE` / `@SdkTestMetadata` 和 SDK 组件
- **那么**`sdk-test-suites.yml` 将 suite 映射到 Gradle task、required components、触发策略、profile 与 timeout
- **并且**resolver 只为满足该 suite 全部 required components 的 SDK 生成矩阵 entry
- **并且**测试声明了 suite 未覆盖的组件时 inventory 校验失败，要求归入其它 suite 或扩展 suite 能力

#### 场景：matrix job 只执行选中的 suite

- **当**resolver 为某个 `suiteId` 和 SDK 生成 matrix entry
- **那么**entry 携带 registry 中该 suite 对应的 Gradle task
- **并且**job 只执行该 suite 的测试集合，不顺带执行其它 suite
- **并且**未注册的 suite id 或缺失的 Gradle task 在 matrix 生成阶段失败
