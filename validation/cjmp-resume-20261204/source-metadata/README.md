# SOURCE metadata 持有与共同提交（2026-12-04）

## 修复范围

- 普通 header 的空 wire 注解直接进入共同 metadata 完成阶段，保留 sidecar、serialized annotation info、deprecation 和 interop 合并；真实 default/initializer/annotation 槽仍独立完成。
- 排队工作仅保存 roots 与策略，执行时才构造 selection。普通 metadata 热查询保留已验证的完成对象身份，不长期保存整个传递闭包。
- 共享 coordinator 先完成所有普通 d/t publication，再登记 metadata proof；失败先撤销本轮新增 proof，再恢复包数据。重复重抛原异常不会因 self-suppression 阻断其他回滚。
- HEADER_REGISTRY 采用保序持久目录与增量子边、function 索引；直接 metadata facts 按版本继承，lambda occurrence 改变时使对应 Function facts 失效，旧版本保持不变。
- 每个请求的 d/F/P/type 投影严格保留自己的键域和 fixed-point 顺序；共享查找节点不授予其他 root 的 header 或内容权限。
- semantics.api 通过 typed metadata snapshot 接口隔离装载实现。CFIR 的 owners、contexts、headers、constants 和 unloaded-body 集合按真实对象身份共享；工作存储随 CompletedGraph fork、提交、回滚，旧图不读取可变工作存储。
- 完成图复用自身 functionHeaders。Windows receiver harness 的快照与诊断 offset 使用平台 LF 输入域，不修改仓颉 fixture 或 native CJO。生产 readSourceFileWithMapping 明确将 CR、LF、CRLF 统一为 LF，PSI 使用平台文件文本。

## 证据与验证窗口

原 db2c CI 的 frontend-syntax 在 CjoSourceContentRequest.validateSourceAncestry.lexical 处发生 Java heap space。旧 frontend-analysis 后来 cancelled，不作为通过证据。

| 窗口 | serialization | frontend | completion |
| --- | --- | --- | --- |
| R1（初版，18m04s） | 590 tests，2 新增回归失败，5 skipped | 报告235 tests、16 failures、1 skipped，且 executor46 Java heap space，整体未完整结束 | 174 passed，0 failures/errors/skips |
| R2（存储/提交修订，36m48s） | 595 tests，10 failures，5 skipped；新增投影所在63项全部通过 | 完整403 tests，8 failures；未再出现heap异常 | 174 passed，0 failures/errors/skips |
| R3（type owning/扫描修订，22m03s） | 595 tests，1 晚发布重试失败，5 skipped | 完整403 tests，8 failures；7个LightTree为SOURCE文本/行映射代际，另1个EmitJvmExecution | 174 passed，0 failures/errors/skips |
| R4（2026-12-05，缓存回滚/捕获文本，52m55s） | 595 tests，0 failures/errors，5 conditional skips | 完整403 tests，402 passed，1 EmitJvmExecution failure；receiver28/28、两阶段93/93通过 | 174 passed，0 failures/errors/skips |

R1 两个新失败分别揭露 proof 登记早于共同 publication，以及新增测试把 normal 根的容器身份与热 metadata 的身份合同混为一谈。修复提交时序，保留首次 proof 断言；normal 读取后的快照只围住纯 metadata 热查询，所有产品对象身份断言保持。

R1 receiver 的16个失败是 CRLF 磁盘文本与 LF 解析输入、offset 的比较；独立平台 StringUtil 作为 harness 的输入规范 oracle。原正确 fixture 的文本、语法、native 期望及 CJO 均未改。

完整修订覆盖宽 root 后的窄授权、各 root 原始顺序、旧 selection/entries 不可变、首次 default/注解共同完成、提交前 proof 缺失、晚发布失败回滚及成功重试。没有用增加暖读绕过首次完成断言。

R2 进一步证实普通 type 根仅完成 root 类型时，计划中的其他 D/T 尚未全部绑定；proof 检查没有放宽。R3 在同一 scope/事务中先完成 root，再复用现有 metadata owning barrier，纯 type-first 不选择 annotation/default/body。全部已发表 D/T 的完整缓存资格检查保留纯读取身份合同。

R2 frontend的7个LightTree receiver失败为完整管线错误状态检查，新增上下文保留真实诊断与收集器身份；另1项为EmitJvmExecution。架构守门扫描此前遍历构建输出后才过滤，worker约28分钟停留于文件枚举；R3用同一四目录规则提前剪枝并只枚举一次源码目录。R2 worker在计划终止操作前已自行结束，身份校验阻止了终止命令，没有进程被误停。

各窗口沿用同一 SDK 1.1.3 和原512 MB worker 堆，通过全局 Gradle queue 一次执行 serialization、完整 frontend、completion 的编译与测试。R3改动行 KtLint 为474个 PR Kotlin 文件、0 findings。源码只读终审 ACCEPT；该结论不替代实际测试终态。

R4 修复共同发布失败的 Header/Ready、anonymous 与七类 provider 成功缓存副作用：仅撤销本轮实际插入的同一对象，不把提交失败当作 wire 解码失败。public symbol 热缓存读取位于同一 coordinator 锁内。SOURCE格式输入的非PSI文本来自实际 parsing snapshot，并检查snapshot身份；不以物理CRLF重建解析输入，原text/line mapping检查保持。R4改动行KtLint477文件、0findings，最终只读gate ACCEPT。

R4 原始相关 JUnit 保存在 r4；serialization 生命周期19项全部通过，包含首次proof、提交前不可见、晚发布失败撤销和成功重试。前端完整运行没有heap异常；跨窗口不合并重复测试数。EmitJvmExecution仍失败，记录原始异常，当前后端实施暂停；不将其计作通过。

各次修订均未手改生成类。现有CJfixture/native期望未变；新增或修订的非生成测试只按实际输入域、缓存身份和共同提交合同验证。完整目标没有按本切片关闭。

完整 SOURCE S0–S7、P0–P10 与原70项继续 OPEN。PR #20 保持 Draft；LSP 暂停、后端实施跳过。
