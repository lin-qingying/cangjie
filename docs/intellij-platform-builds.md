# IntelliJ 平台构建与完整发布集

主仓库普通构建、261/262/263 平台构建和宿主统一使用 Kotlin **2.4.21 编译器**、语言/API 版本 2.3。261 使用 JDK/JVM 21；262/263 使用 JDK/JVM 25，因为 SDK 的 analysis 等 JAR 和公共 inline API 已包含 major 69 字节码：JDK 21 的 javac 无法读取，JVM 21 目标也无法内联这些 API。主仓对三个平台使用同一套仓颉源码，分别编译完整前端门面。IDE 自带的标准库、协程、不可变集合和遥测库按 profile 对齐。

| 平台 | 编译 SDK / 最低兼容 build | Kotlin 标准库 | 协程核心 | 遥测 |
| --- | --- | --- | --- | --- |
| 261 | 261.27258.48 | 2.3.20-RC2 | 1.10.2-intellij-1 | 1.48.0 |
| 262 | 262.13339.17 | 2.4.0 | 1.10.2-intellij-2 | 1.48.0 |
| 263 | 263.9005.84 | 2.4.21-RC | 1.11.0-intellij-1 | 1.66.0 |

上述依赖来自对应 SDK 的 core、util、ide-impl 和 diagnostic-telemetry-impl POM。共享工具链在 `gradle/intellij-platforms/toolchain.properties`；各平台库在同目录的数字 profile。普通前端、embeddable、CLI 和 LSP 继续使用普通发布版本轴，IDE 门面只能由平台构建发布。

262/263 的取消异常等公共类型位于 `util-base-multiplatform`，工具库和图标 API 也拆分为独立模块。profile 的 `coreApiModules` 显式加入这些编译 API；不能因为 SDK POM 把它们列为 runtime 依赖，就误以为 `compileOnly(intellijCore())` 已经完整暴露公共类型。

Headless 的平台差异由 `CangJieHeadlessPlatformAdapter` 承接：261 清理无效 PSI 缓存，262/263 调用新的 VFS move/delete 更新协议；transferred write 的后台接口在 262 带泛型、263 已去掉泛型，三份编译期实现分别匹配真实 SDK。公共前端不包含运行期版本分支或反射探测。

Standalone 扩展装配由 `CangJieStandalonePlatformAdapter` 承接：261/262 的 `registerExtensions` 需要 `IntellijInternalApi` opt-in，263 已移除这个标记。三份平台实现均调用原有扩展注册入口并保留插件来源与通知参数，公共源码不引用已移除的注解。普通 standalone 与 CLI 明确使用 261 编译基线的实现。

## 本地构建

从主仓根目录使用 PowerShell 7。三个平台串行执行，所有一方模块输出位于各自的 `build/intellij/<branch>`；共享生成源码也由队列串行保护。

```powershell
.\gradlew-queue.bat generateIdeReleaseSet -PintellijPlatform=261 --no-configuration-cache
.\gradlew-queue.bat generateIdeReleaseSet -PintellijPlatform=262 --no-configuration-cache
.\gradlew-queue.bat generateIdeReleaseSet -PintellijPlatform=263 --no-configuration-cache
```

基础版本 `1.2.0` 对应 `1.2.0-ij261`、`1.2.0-ij262`、`1.2.0-ij263`。`cangjieVersion` 不得预先包含 `ij` 后缀，IDE 发布集禁止 SNAPSHOT。开发版本使用 `<base>-dev.<run>.<attempt>.g<commit>-ij<branch>`，每次发布不可变。本地构建身份包含工作树内容摘要；CI 必须显式传入 `cangjieBuildId`。

完整集包含八个生产门面及两个测试门面。每个 JAR 的 `META-INF/cangjie/intellij-platform/<artifactId>.properties` 记录版本、平台、SDK、commit、构建身份和工作树摘要。`generateIdeReleaseSet` 检查完整性、所有身份字段以及重复类内容，生成带每件 SHA-256 的 `cangjie-frontend-ide-release-<version>.properties`。

## 本地 Maven 与宿主验收

先发布 JAR/POM，再发布完成契约。完成阶段读取前一阶段已构建、已验证的契约，直接检查 Maven 中全部文件；禁止在验证之后重建或替换另一份工件。漏包、目标不匹配或内容不一致会失败。

```powershell
.\gradlew-queue.bat publishIdeArtifacts -PintellijPlatform=261 -Pcangjie.build.deploy-path=build/ide-acceptance/maven --no-configuration-cache
.\gradlew-queue.bat publishIdeReleaseContract -PintellijPlatform=261 -Pcangjie.build.deploy-path=build/ide-acceptance/maven --no-configuration-cache
```

在独立 `intellij-ide` 仓库构建匹配平台：

```powershell
.\gradlew-queue.bat validateFrontendReleaseSet buildPlugin -PplatformVersion=261 '-PcangjieFrontendVersion=1.2.0-r1-ij261' '-PcangjieLocalRepository=D:/code/intellij/cangjie/build/ide-acceptance/maven' --no-configuration-cache
```

宿主仍需其既有 GitHub Packages 凭据配置。宿主只消费 Maven，不接入相邻主仓源码；本地仓库参数也遵守完整契约。编译、测试及打包前解析整个发布集，校验平台、SDK、统一编译器、完整版本、来源、SHA-256 和重复类内容。缺少完成契约的旧发布不能通过。插件版本带 `-ij<branch>`，sinceBuild 为完整 SDK build，untilBuild 限定 `<branch>.*`。

显式设置本地 Maven 仓库时，前端依赖会重新读取本地文件，避免多轮验收使用 Gradle 缓存中的旧契约或旧 JAR；远端发布的不可变版本策略不受此影响。

## CI 发布顺序

`publish-ide-platforms.yml` 根据主仓 profile 生成矩阵，各平台使用独立 Windows checkout。先构建完整工件集，再跑 PSI、增量 Analysis、状态保持、stubs、宏协议和编辑器能力测试；随后把完整集暂存到本地 Maven，checkout 独立宿主仓库，执行匹配平台的产品构建、平台声明、宏语义快照、二进制导航文档测试及 Plugin Verifier。真实宏测试使用官方 Windows 1.1.3 SDK，归档摘要和组件由 `.github/actions/setup-macro-acceptance-sdk` 固定并校验；两项宏用例报告必须全部执行且没有失败或跳过。全部通过后上传所有 JAR/POM。Python 脚本逐件重新下载远端 JAR 与 POM，校验摘要、坐标及主仓依赖版本，产生与当前契约摘要绑定的验证凭据。最后单独调用 `publishIdeReleaseContract`。

跨仓验收的 `hostSource` 默认使用正式发布所在的 GitHub 宿主仓库 `https://github.com/lin-qingying/intellij-cangjie.git`，`hostRef` 默认 main，可指定已包含本次消费改造的分支/tag/commit。两个仓库的改造需要协调提交；主仓验收不接受缺少平台 profile 或完整契约校验的旧宿主。暂存 Maven 用于验收，不构成外部完成版本。

Maven 上传不是事务。部分失败时禁止复用版本，改用新的不可变版本。消费者版本指针只能在完成契约已经存在且宿主三平台构建、真实产品测试及 Plugin Verifier 通过后提交。主仓普通 `1.2.0` 和原平台发布集已经发布；平台修复集 `1.2.0-r1-ij261/262/263` 由运行 `52557684176` 发布并独立核验成功。宿主 profile 默认选择对应的 `1.2.0-r1-ij<branch>`，插件正式基础版本为 `2.2.0`。

普通 `publishPublicArtifacts` 只发布四个普通门面；IDE `publishIdeArtifacts` 发布十个 SDK 相关门面。不要把普通发布任务按平台重复执行。对远端直接发布完成契约，必须提供 `cangjieIdeReleaseVerification`，且凭据指向同一仓库、同一契约摘要。

## 新增平台或升级 SDK

增加主仓数字 profile，核对 SDK 的标准库及相关 POM；共用编译器应能读取最高平台 metadata，公共 API 仍受最低平台标准库约束。主仓中的真实 API 差异使用模块 `platform/<branch>/src` 的编译期实现，公共接口留在共享源码。

同时增加宿主 profile、平台目录和 CI 矩阵。运行主仓完整构建与定向测试，再用匹配完整集构建宿主并执行产品测试和 Plugin Verifier。提高 SDK 后相应提高完整 sinceBuild；如需覆盖更早补丁，应使用更早 SDK 编译并增加该最低版本的真实验收。
