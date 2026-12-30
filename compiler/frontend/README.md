# compiler/frontend/ — 共享前端与宏语义编排

组装 `:psi`、`:cfir:*`、`:macro:*` 的共享源码收集、宏构造及语义服务，供 CLI、IDE 和 LSP 消费。完整编译器管线产物、阶段组合及 CFIR/CJO/JVM 执行序列位于 `:compiler:cli`；Core 环境位于 `:compiler:cli:cli-base`。本模块的生产代码不依赖 CLI 或 headless 环境。

## 关键包

| 包 | 职责 |
|---|---|
| `org.cangnova.cangjie.frontend.environment` | 共享 VFS 项目环境与文件读取抽象 |
| `org.cangnova.cangjie.frontend.pipeline` | 共享宏语义引擎、构造、fragment parser、artifact 准备和 stable splice |
| `org.cangnova.cangjie.frontend.arguments` | 前端参数处理 |
| `org.cangnova.cangjie.frontend.sources` | 源码输入抽象（`CONTENT_ROOTS` 模型，对齐 Kotlin 的 Content Roots） |
| `org.cangnova.cangjie.extensions` | 前端扩展点 |

## 源码输入

统一使用 `CONTENT_ROOTS` 作为源码输入入口（对齐 Kotlin Content Roots）。`CLI_SOURCE_FILE_PATHS` 已进入弃用周期，仅用于兼容历史脚本。

## 依赖

- `:compiler:phaser`（api）、`:compiler:config`
- `:cfir:entrypoint`、`:macro:macro-common`、`:chir:cfir2chir`、`:compiler:jvm-codegen`
- `:dependencies:intellij-core`（compileOnly）
- 前端参数类由 `:compiler:frontend-arguments-generator` 生成到 `gen/`（`generateFrontendArguments` 任务）

## 命令

```bash
./gradlew :compiler:frontend:assemble
./gradlew :compiler:frontend:test
```

## 测试

- 共享前端测试使用正式测试基础设施，完整 CLI 管线测试通过 `:compiler:cli` 执行。直接核验 CLI 内部组合和耗时输出的测试随其实现放在 CLI 模块。

## 上游接入

本模块由 `:prepare:frontend` / `:prepare:frontend-embeddable` 聚合为发布工件 `cangjie-frontend` / `cangjie-frontend-embeddable`。

## 相关文档

- `../../docs/cjfir-compiler-stages.md` — 完整阶段设计
- `../../TESTING_CONVENTIONS.md` — 全项目测试约定
