# IntelliJ 平台发布改造合并到 main

2026 年 12 月 30 日，将 `release/cangjie-1.2.0-ij-matrix` 的平台构建与正式发布改造整合为主仓 `main` 的 PR #53。采用一个 squash 整合提交，来源为发布分支 `53385b757f83fc1bc1cd2e144dd31b8fc69d2465` 和原 main `16f684be55a1e89d473c58c2dae426d533e51380`，发布分支保留原始提交记录。

合并保留 main 的 PSI 修改、二进制声明隔离、并发容器查询、入口函数符号和宏需求运行期修复，并保留平台发布分支的 261/262/263 构建矩阵、完整工件契约及公共 Kotlin 编译器配置。八处冲突按语义处理，没有覆盖整边。main 的 Maven 镜像、flatc 下载和固定 stdx 直链/SHA 配置继续保留。`gradle.properties` 和 release-please manifest 统一记录主仓正式版本 `1.2.0`。

本地在独立 worktree 验证整合后的实际源码，主工作区及用户 Git index 保持原状。所有 Gradle 调用经过主仓串行队列。新增 CI 镜像的仓库身份无法复用本机已下载依赖，因此本地验收使用独立 init script 和 `--offline`，只读取此前已缓存的官方原始仓库，不改变版本、源码或 CI 配置。

| 定向测试 | 通过数 | 失败/错误/跳过 |
| --- | ---: | --- |
| MainAndFinalizerBodyModificationTest | 6 | 0/0/0 |
| FunctionBodyModificationTest | 18 | 0/0/0 |
| SourceContainerDiagnosticQueryTest | 20 | 0/0/0 |
| AnalysisApiReferenceServiceTest | 10 | 0/0/0 |
| AnalysisApiSignatureExecutionTest | 1 | 0/0/0 |
| MacroPackageCompilationOrchestrationTest | 43 | 0/0/0 |

上述 98 项定向测试所在 Gradle 调用成功；发布边界 Python 测试另有 7 项通过。首次验证因本机磁盘耗尽而中断，清理本次任务已经解压的重复 IDE 下载 ZIP 后，结束失效 Gradle 进程并用独立进程重跑通过；正式 ZIP、源码、IDE 解压目录和报告均保留。未执行主仓全仓测试，也未重新发布已完成的不可变 Maven 坐标。

宿主 `lin-qingying/intellij-cangjie` 的远端 main 已包含内部 API 修复。正式发布源码为 `1dbb278d1ca61006015a69bff5921da6a4d72dc1`，运行 `52648368104` 从 main 使用插件版本 `2.2.0`。默认渠道门禁只接受数字 `X.Y.Z`，并要求从 main 发布；261/262/263 后缀由构建 profile 自动追加。

## 必需检查发现的生命周期问题

主仓 PR #53 的完整 CI 发现了源码模块归属、真实宏测试输入、库宏符号以及同会话宏失效后的缓存问题。源码 provider 现在按真实模块 owner 过滤重叠根，并避免为导出清单提前物化无导入的文件。Standalone 的目录符号链接使用文件系统的真实 canonical 路径。标准库测试输入统一使用唯一 SDK 根，CJO 的默认参数和宏声明身份由真实元数据核验。

宏符号缓存共同使用“宏发布代次 + RAW 表清空代次”，计算结果在代次仍一致时才能返回。源码、合并 provider 和枚举项采用同一规则，保持当前声明必须实际属于当前 CFIR 树的不变量。库宏按 callable 身份、声明种类及完整签名恢复稳定指针；源码宏保持真实 PSI 指针，模块失效后不复用旧 token。

| 整合后定向回归 | 通过数 | 失败/错误/跳过 |
| --- | ---: | --- |
| 宏构造诊断，PSI + LightTree | 10 | 0/0/0 |
| MacroSignatureLazyResolveTest + MacroSymbolPointerInvalidationTest | 5 | 0/0/0 |
| CfirSourceExtendDependenciesTest + CfirSourceExtendDiscoveryCacheTest + CfirSourceScopeCacheLifecycleTest | 12 | 0/0/0 |
| LspMacroFailureDiagnosticsIntegrationTest + LspSourceExtendQueryScopeTest | 9 | 0/0/0 |

相同扩展模型的全量查询保持同一发布版本；作用域缓存退役测试以第二份真实扩展源码触发新模型发布。不会为满足旧断言重复发布相同索引。默认 IDE 文件头诊断保持正文惰性，完整的未使用导入检查归 IDE EXTRA；CLI 继续默认执行同一个检查器。

三平台正式插件版本均为 `2.2.0-ij<平台>`。从 main 成功上传的 Marketplace 更新为 `1243995`、`1243996`、`1243997`，核验时处于 Under review；错误的 r1 产品更新已隐藏。三平台正式验收各 532 个独立用例、最终失败 0、强制真实宏 2 项通过，Verifier 的 Internal API 和 Override-only 使用均为 0。正式版本编号、上传回执和完整包摘要见独立宿主仓库的 `platform/INTERNAL_API_ACCEPTANCE.md`。

独立宿主验收默认读取 GitHub 的 `lin-qingying/intellij-cangjie` main；此前的 Gitee 默认地址没有 main，导致已经完成前端构建的矩阵在宿主 checkout 时失败。同一 PR 的新 validation 取消旧 validation；真正发布仍按不可变 Maven 基础版本跨 ref 串行执行。
