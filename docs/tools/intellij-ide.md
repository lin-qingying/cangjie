# IntelliJ Platform 集成

[English](intellij-ide.en.md) | [文档索引](../README.zh-CN.md) | [前端工件](../../prepare/README.md)

IntelliJ 宿主位于独立版本管理的仓库，可单独 clone；在主仓库旁使用 `intellij-ide/` 作为本地目录名时，该目录由 `.gitignore` 排除。本指南由前端仓库维护，使两边都能读取发布工件合同及中英文入口。

下文的宿主文件路径指独立宿主 checkout。其 `settings.gradle.kts`、`build.gradle.kts`、版本目录和 `build-logic/` 定义宿主实现与支持的平台版本。宿主通过 GitHub Packages 消费前端 IDE 门面工件，开发版使用 `dev-SNAPSHOT`；主仓库 API 修改须先发布后再由宿主构建消费。

## 职责归属

| 层 | 职责 |
| --- | --- |
| 前端模块 | 解析、CFIR、类型解析、诊断、`.cjo` 加载、Analysis API、引用与 code insight；见[模块目录](../architecture/module-catalog.md)。 |
| 宿主领域模块 | `modules/domain/` 下的工具链、项目模型、包管理和遥测服务。 |
| 宿主 IDE 模块 | `modules/ide/` 下连接 UX、语言服务、工程、运行配置、宏、LSP 和调试器的平台适配。 |
| 宿主产品 | 插件描述符、运行时依赖、宿主模块组合、沙箱和插件发行包。 |

宿主根产品使用 `cangjie.intellij-product`，将宿主模块组合进插件，并集中声明前端运行时工件。语言和分析改动由前端模块承载；宿主适配层把这些公共合同接入平台服务。

## 消费已发布的前端工件

宿主 settings 从 GitHub Packages 解析主仓库 IDE 门面工件，不接入相邻主仓库源码、`build/repo` 或 Maven Local。版本集中配置在宿主 `gradle/libs.versions.toml`；开发版坐标为 `dev-SNAPSHOT`，包括 common、PSI、code insight、CFIR、Analysis API 和 macro 工件。

| 配置 | 合同 |
| --- | --- |
| `gradle/libs.versions.toml` 的 `cangjie` | 选择所有主仓库 IDE 门面工件的共同版本。 |
| `GITHUB_PACKAGES_USERNAME` / `GITHUB_PACKAGES_TOKEN` | GitHub Packages Maven 仓库认证。 |
| 快照依赖缓存 | Gradle 对 changing modules 设置零秒缓存，后续构建会检查新快照。 |

主仓库 API 修改须先完成主仓库验证并发布工件；随后宿主构建通过 `dev-SNAPSHOT` 消费更新。[发布工件门面](../../prepare/README.md)列出对外坐标。

## 工具链与平台

宿主 Kotlin convention 使用 JDK 21；前端保留自身的 JDK 17 工具链。`baseIDE` 与 `platformVersion` 选择宿主平台；`ideRunVersion`、`ideToRunType` 和 `ideLocalPath` 控制开发 IDE；`sinceBuild` 和 `untilBuild` 定义插件兼容范围；`pluginVersion` 与 `versionSuffix` 组成产品版本。

使用所选分支宿主属性与 convention plugin 中的实际值。仓颉工程配置的运行时 SDK 和标准库根应对应该工程的真实工具链。

## 构建

在独立的 IntelliJ 宿主 checkout 根目录使用 PowerShell 7：

```powershell
.\gradlew.bat buildPlugin
```

`buildPlugin` 在宿主 `build/distributions/` 中生成发行包。产品资源位于 `product/idea-plugin/src/main/resources`。宿主根构建拥有运行时依赖声明和模块组合；模块的编译依赖声明本身不能定义插件分发内容。

## 验证

主仓库前端改动在主仓库独立 checkout 中按[测试约定](../../TESTING_CONVENTIONS.zh-CN.md)运行受影响模块测试，并通过发布工作流更新工件。宿主测试覆盖平台适配；产品 convention 还定义集成和 UI 测试 source set，并配置 `testIdeUi`。针对改动的集成面选择相应宿主任务。

需要交互式开发 IDE 时，在宿主 checkout 中执行 `./gradlew runIde`。在沙箱中核验工程 SDK 根、源码与库模块、诊断、引用、宏以及受影响的编辑器操作。无界面的前端测试、插件打包和沙箱行为分别提供验证证据。

宏集成测试可以注入协议级 executor；实际宏执行还需要已配置的 SDK 宏服务。报告结果时分别记录协议测试与使用该服务的执行结果。

[编译阶段](../guide/cjfir-compiler-stages.md)和[架构图](../guide/project-architecture-diagram.md)描述宿主消费的前端边界。
