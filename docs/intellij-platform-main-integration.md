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
