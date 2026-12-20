# prepare/ — 发布工件门面

将一方模块按用途**聚合为发布工件**的门面模块。每个门面模块本身不承载新逻辑，只做依赖聚合 + maven 坐标 + POM 元数据。

## 子模块

### 前端发布工件

| 子模块 | 工件坐标 | 内容 |
|---|---|---|
| `frontend` | `cangjie-frontend` | 完整前端（含 PSI / CFIR / Analysis API） |
| `frontend-embeddable` | `cangjie-frontend-embeddable` | 内嵌型前端（重定位依赖、减少冲突） |
| `test-infrastructure` | `cangjie-frontend-test-infrastructure` | 测试基建（`:tests:test-infrastructure`） |
| `analysis-test-framework` | `cangjie-frontend-analysis-test-framework` | Analysis 测试框架 |

### IDE 插件依赖（fat jar）

`ide-plugin-dependencies/*` 把上游能力按功能分组打包为 fat jar，对齐 Kotlin `prepare/ide-plugin-dependencies`：

- `cangjie-frontend-common-for-ide`
- `cangjie-frontend-psi-for-ide`
- `cangjie-frontend-cfir-for-ide`（包含 `:cfir:*`、`:compiler:config`、`:compiler:frontend`、`:compiler:phaser`、`:chir:chir-tree`、`:chir:cfir2chir`、`:compiler:jvm-codegen` 与 `:common:diagnostics`；ASM 运行时依赖写入 POM）
- `cangjie-frontend-code-insight-for-ide`
- `cangjie-frontend-analysis-api-for-ide`
- `cangjie-frontend-analysis-api-cfir-for-ide`
- `cangjie-frontend-analysis-api-standalone-for-ide`
- `cangjie-frontend-macro-for-ide`（宏协议、宏执行器与 FlatBuffers 生成类型）

### IDE 插件依赖（module 形态）

`ide-plugin-dependencies-module/*` 与上述同名同结构，但产物为 IntelliJ 平台 module 形态（用于 Gradle Plugin 2.x 的 module dependencies）。

## 发布命令

```bash
./gradlew publishPublicArtifacts                # 发布到配置的 Maven 仓库
./gradlew installPublicArtifacts                # 安装到 Maven Local
```

注入发布目标与凭据：

```bash
./gradlew publishPublicArtifacts \
  -Pcangjie.build.deploy-url=https://maven.pkg.github.com/<OWNER>/<REPO> \
  -Pcangjie.build.deploy-username=<GITHUB_USERNAME> \
  -Pcangjie.build.deploy-password=<GITHUB_TOKEN>
```

仓库已内置 GitHub Packages workflow：`.github/workflows/publish-github-packages.yml`，支持 `workflow_dispatch` 与推送 `v*` tag 自动发布。

GitHub Packages 保留三个用途不同的版本通道：稳定版由原有 release-please/tag 流程发布；开发版在主分支推送后发布到固定的 `dev-SNAPSHOT` 坐标；同仓库 PR 在测试通过后发布 `基础版本-pr.<PR号>.<运行号>` 预览包，供该 PR 验证使用。

### 开发版依赖坐标

`.github/workflows/publish-dev.yml` 会将公开 Maven 工件发布到固定的 `dev-SNAPSHOT` 坐标。开发期间依赖不需要随主版本、工作流运行号或提交 SHA 更新：

```kotlin
implementation("org.cangnova.cangjie:cangjie-frontend:dev-SNAPSHOT")
```

Gradle 默认会缓存快照依赖的解析结果。若开发构建需要每次都检查新发布的快照，可配置：

```kotlin
configurations.configureEach {
    resolutionStrategy.cacheChangingModulesFor(0, "seconds")
}
```

## IDE 子项目联动

`intellij-ide/` 只从 GitHub Packages 消费已发布的 IDE 门面工件，不接入相邻主仓库源码。
发布门面的内容变更须先发布到 `dev-SNAPSHOT`，再由宿主刷新依赖；仅修改本地打包配置不会改变宿主当前解析到的 JAR。

## 相关文档

- `../README.md` 「发布」章节 — 发布命令与公开工件列表
- `../intellij-ide/CLAUDE.md` 「主仓库接入」 — IDE 子项目如何消费
