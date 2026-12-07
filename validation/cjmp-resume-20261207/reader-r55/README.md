# R55 无 JFR 的 CJO 读取端统一复验

R54 的主矩阵 568 项和固定状态 5 项全部通过，但此前两轮 LL OOM 尚未取得因果证明。
本轮关闭 JFR、保留原 512 MiB heap 和全部原输入统一复验。
只在发生 OOM 时保存对象图；不提前记录分配事件，也不修改任何期望或 fixture。
命令为 `.gradle/pr20-reader-unified.ps1 -readerRound r55 -readerHeapDump`。

R54 后测试源码修改是纠正 `libraryMemberOverloadCall` 的 KDoc，并展开同文件既有 visitor 方法的
参数换行以满足改动行格式检查：
其 lib/main 实际为 Source 依赖，CJO 读取来自 SDK/builtins provider。
原测试方法、MODULE_KIND、源码 fixture 和断言保持。
此例不能被登记成自制 libpkg.cjo 的消费验收。

两个 profile 共用同一冻结源码，末尾重新核对组合字节指纹并归档本轮新 XML。
本轮已取得终态；本轮结果独立计数，不累计 R54 的通过项。

本轮已启动，285 个改动源码/配置路径（含删除记录）组合指纹：
`114C5779547735298CA7D4794F4A79ACA2A590F6F2560FA828DA33403F4D559B`。
KDoc 的真实模块边界与关闭 JFR 的验证方案经独立审查 ACCEPT，相关改动行 KtLint 无违规。

结束时源码指纹相同。主矩阵 57 份新 XML，568 项全部通过，0 failures/errors/skips；
固定 wire 状态 profile 1 份 XML，5 项全部通过。受影响的生产和测试代码编译通过。
主命令耗时 13 分 37 秒、退出 1，唯一失败是原有 223 条历史文档违规；
逐条与 R54 比较差异为 0。固定 profile 33 秒、退出 0。

实际 JVM 堆上限仍为 512 MiB，未启动 JFR，参数核证见 [ll-worker-heap.txt](ll-worker-heap.txt)。
`libraryMemberOverloadCall` 实际执行 46.367 秒并通过，未生成 OOM 对象图。
R52/R53 的该失败在 R54 和本轮均未出现；仍不把一次成功解释为已取得旧 OOM 的因果证明。

此结果完成当前读取矩阵的复验，不能登记自制 libpkg.cjo 重载消费或完整 SOURCE 写出通过。
最终全批次 HEAD 改动行扫描还发现继承修订的 KtLint 违规；246 个非生成 Kotlin 文件已扫描，
不能把五个最近修订文件的局部格式通过当作全批次通过。
PR 的 CI 还会检查生成文件，后续需集中完成格式收尾和差异审查再提交。
