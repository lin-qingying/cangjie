# R54 CJO 读取端统一验证

本轮验证 R53 后的三份生产源码及一个现有测试的修订：

- coordinator 允许同次读取按 Published 的实际来源复用已验证根；两个 prepared 查询分别核
  Published canonical 绑定和 Work 的真实完成产品，旧 generation 在目录增长后失效。
- Analysis API 所有 related notes 的公开 PSI 使用现有 `restoreCurrentCompiledPsi`，
  保留内部编译目标、原始 sourceLocation 与消息；缺真实一对一对应时不公开旧 PSI。
- 后置 lambda discovery 测试在首次真实 WORK 创建后捕获工作容器，固定点完成后核验复用；
  不为观察提前 fork、不再次触发类型请求，不改变原公开缓存和最终身份断言。

保留 R53 全部读取验收和失败项，同一源码运行主矩阵及固定 wire 状态 profile。
编译和测试统一执行，期间冻结生产及测试源码；结束时核对源码组合指纹并收集新 XML。
命令为 `.gradle/pr20-reader-unified.ps1 -readerRound r54 -readerDiagnostics`。

LL 主矩阵保留原 heap 配置，额外保存 JFR 分配样本和发生 OOM 时的对象图，
以定位 R52/R53 重复的 `libraryMemberOverloadCall` 失败。记录仅用于诊断，
不能把采样权重当作对象保留大小，也不能把 JFR 启用本身视为缺陷修复。
固定 wire profile 使用原命令，不启用额外诊断记录。

完整 SOURCE 写出/重导出、后端和暂停的 LSP 不作为本次读取验证前置。
本轮已取得终态；此结果不关闭原 P8/70 项。

本轮已启动，285 个改动源码/配置路径（含删除记录）组合指纹：
`87A82C9236B7FA588353B9DC200087BB4A93EF643D3F91C34EC4D217C6E02F36`。
三份生产文件的最终差异经 Kotlin 框架门审查 ACCEPT，AA 实际差异经官方语义审查 ACCEPT；
现有测试观察点经执行顺序审查 ACCEPT。四份文件的改动行 KtLint 均无违规，全差异检查通过。

结束时源码指纹相同。主矩阵 57 份新 XML，568 项全部通过，0 failures/errors/skips；
固定 wire 状态 profile 1 份 XML，5 项全部通过。
受影响的生产和测试代码均编译通过。主命令退出 1 的唯一原因是全仓文档门的
223 条历史违规；与 R53 报告逐条比较差异为 0。固定 profile 退出 0。

R53 的三项 Published prepared 失败和 AA note identity 失败均消除。
`libraryMemberOverloadCall` 本轮实际执行 28.789 秒并通过，未生成 OOM 对象图。
这证明当前源码在启用 JFR、实际 512 MiB heap 下通过该输入，
不证明已经找到此前 OOM 的因果链。实际堆读数见 [ll-worker-heap.txt](ll-worker-heap.txt)。
主 worker 实际使用 JDK `21.0.10+7-LTS`；queue 启动器使用 Corretto 17，
两者不可混写为同一工具链。

后续 R55 关闭 JFR 并保持原 heap 和原输入统一复验；只保留发生 OOM 时保存对象图的 JVM 选项，
不为取得通过调整测试期望、fixture、模块种类或内存上限。

原始 JFR 体积较大，保留在本地，不随工作快照推送。最终记录 `ll-reader.jfr`
为 102828263 字节，SHA-256：
`5ADC25B9674AC0BF13456AEF4B1BD9BD910CC60CCECF65F1FD03928EDF153DF7`。
