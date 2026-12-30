# lsp/ — 仓颉 Language Server 框架

基于 [`lsp4j`](https://github.com/eclipse-lsp4j/lsp4j) 的仓颉 Language Server **框架模块**。提供 LSP 协议的完整脚手架：能力协商、文档同步、工作区状态、与真实分析模块解耦的 `AnalysisFacade` 接缝。

框架层之外，通过 `AnalysisFacade` 接缝已对接真实 Analysis API 与共享 code-insight 能力（补全、inlay hints、semantic tokens、重命名等），而非 `TODO` 占位。

## 关键包

| 包 | 职责 |
|---|---|
| `cangjie.lsp.server` | `CangjieLanguageServer` 主实现、`TextDocumentService` / `WorkspaceService` / `NotebookDocumentService`、请求执行器（`CangjieRequestExecutor`） |
| `cangjie.lsp.capabilities` | 服务器能力描述与协商 |
| `cangjie.lsp.state` | 文档状态仓库、工作区状态管理 |
| `cangjie.lsp.analysis` | `AnalysisFacade` 接缝（`AnalysisApiCangjieAnalysisFacade` 对接 `:analysis:analysis-api`） |
| `cangjie.lsp.completion` | LSP 补全接入（item 转换、编辑计算、import 编辑、排序） |
| `cangjie.lsp.hints` | inlay hints 转换 |
| `cangjie.lsp.semantic` | semantic tokens 生成 |
| `org.cangnova.cangjie.formatter` | LSP 格式化宿主装配与临时代码风格工厂；语言模型和格式化执行仍由共享 editor 模块提供 |
| `org.cangnova.cangjie.codeinsight.refactoring` | 无界面重命名执行和平台服务装配；语言 rename processor 仍由共享 refactoring 模块提供 |

## testFixtures

提供 LSP 测试共用的辅助。

## CJMP 源码模块图

`initializationOptions.multiModuleOption` 中，每个模块可提供 `cjmp_mode`（`NONE`、`COMMON`、`SPECIFIC`）和 `depends_on`（refinement 父模块名列表）。`requires` 表达普通依赖，`depends_on` 表达 common/specific 层级；两种依赖分别进入模块模型。

```json
{
  "multiModuleOption": {
    "file:///workspace/base": {
      "name": "base-definitions",
      "cjmp_mode": "COMMON",
      "source_sets": {
        "main": { "source_roots": ["file:///workspace/base/src"] }
      }
    },
    "file:///workspace/native": {
      "name": "native-implementation",
      "cjmp_mode": "SPECIFIC",
      "depends_on": ["base-definitions"],
      "source_sets": {
        "main": { "source_roots": ["file:///workspace/native/src"] }
      }
    }
  }
}
```

角色属于模块，不由机器目标平台决定。未指定角色时，模块模型根据 refinement 图确定角色；显式 `NONE` 保持关闭。模块数据绑定角色快照，LL 会话直接消费同一事实。refinement 层级按拓扑顺序提供，未知或歧义父模块、self-edge 和环会在模块图发布前被拒绝。

## 与 IDE 的关系

宏快照的发布、失效或失败回调只刷新打开文档与未打开文件的宏 construction 诊断。
专项查询由 Analysis API 的 `collectMacroConstructionDiagnostics` 下沉到 LL 诊断组件，复用正式
诊断工厂、来源映射及 pending 提交，不运行普通 checker 或推进声明体。无宏、取消与输入变化
终态不产生新的诊断刷新。显式的工作区诊断请求仍收集所有源码的完整诊断。

引用查询按 reference 的 `resolvesByNames` 和本文件 import alias 筛选候选，再用真实符号身份
核验，避免为一次类型引用请求解析无关函数体。操作符使用 convention 名，`this` / `super`
等无名称引用继续走正式语义核验。

`:lsp` 是**仓颉端**的 Language Server 实现（如果未来需要把仓颉前端作为 LSP server 暴露给其它编辑器）；
而 `intellij-ide/` 子项目里的 `:modules:ide:lsp` 是 **IDE 客户端**（基于 RedHat LSP4IJ 接入外部 LSP server）。两者方向相反，不冲突。

## 依赖

- Analysis：`:analysis:analysis-api` / `:analysis:analysis-api-cfir` / `:analysis:analysis-api-impl-base` / `:analysis:analysis-api-standalone` / `:analysis:analysis-api-platform-interface` / `:analysis:macro-expansion` / `:analysis:cj-references`
- Code Insight：`:code-insight:api` / `:code-insight:completion` / `:code-insight:editor` / `:code-insight:code-actions` / `:code-insight:hints` / `:code-insight:refactoring` / `:code-insight:highlighting`（与 IDE 共用的编辑器能力）
- 编译器与宏：`:compiler:config`、`:compiler:frontend`、`:macro:macro-process`（LSP 进程内宏展开）
- 第三方 / 平台：`lsp4j`（+ `jsonrpc`）、`intellijCore()`、IntelliJ `analysis` / `code-style` / `indexing` / `refactoring` / `usage-view`

## 命令

```bash
./gradlew :lsp:compileKotlin
./gradlew :lsp:test
```

