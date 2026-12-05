# CJO 共同事务内 metadata 工作复用（2026-12-05）

## 触发与实现

- 基线代码为诊断发布提交 `f5d0315fa`；其父提交 `34c594921` 已处理 metadata 持有和共同 publication。诊断验证 R2 的 worker 持续运行在 `CfirSourceGraphLoader.OwnedDeclarations.prepare`，沿外部 FullId 重新进入 `headerDeclaration`；原窗口19m08，包含父初始化36和receiver28。线程快照证实重复工作路径，尚未量化算法复杂度。
- `headerDeclaration` 在活动 SOURCE selection 中先检查当前 D 权限，然后允许读取实际已绑定身份，与既有 canonical declaration 入口一致。该路径不授予完成 phase、正文或 metadata proof。
- header owning 准备与 canonical decoder 的 request maps 分离：实际 D/F/T、外部引用、参数/helper/accessor校验、FuncBody header和词法context生产仍在准备阶段；只有decoder构造自身精确映射。
- 普通 declaration/type 根只有在包级真实完成工作排空并通过原不变量之后，才登记共同WORK临时绑定。该目录仅保存context/root、绑定和metadata代次，不持有selection、graph或闭包。
- metadata目录代次随实际registry增长，与CompletedGraph共同提交/回滚。WORK与已发布proof都检查代次；目录变化重新生成并实际准备单root，不把旧selection标成新代完成。包工作中的延后root同样实际执行barrier后再验证。
- publication只发布WORK中已完成验证且仍对应最终目录代次的proof，不在publication补物化。更新旧proof时保留原条目供回滚；进入catch先关闭并清空WORK，rollback observer不得重获资格或新增materialize。

## 固定依据与回归范围

- Kotlin `3c7a5041f238102285764d370665f56f587f9dc4`：`FirThreadUnsafeCacheWithPostCompute`先保存规范身份再完成postCompute，身份可重入与真实完成分别推进。
- Native `14276740ffec1262b81b6b5236b1d840af270b37`：`ASTLoaderImpl.h`146–159先登记节点壳；`ReferenceLoader.cpp`240–290分阶段加载声明类型/约束/引用与post-load修复；`CjoManager.cpp`360–393跨包声明完成后统一LoadRefs。壳和Ty命中均不等于完整header或body/default/annotation能力。
- 非生成lifecycle回归覆盖第一次shared read、重复root不换pending完成代、不提前公开proof、活动窄域拒绝、WORK失败回滚及真实重试、新shared read不继承工作目录。
- 原`CjoBodyDeserializerIntegrationTest.owningSeed`的真实ParameterDefault与named F保存槽覆盖lambda目录增长、WORK/public proof失效、重新验证和discovery回滚；未修改wire、源码或原fixture期望。
- 独立production与测试源码gate均ACCEPT。集中验证正在运行serialization全模块、parent36、receiver28和diagnostic24；结果未结束前不计作通过。

## 验证窗口

- R1 集中构建：生产代码和前端测试编译通过；前端88/88（parent36、receiver28、diagnostic24），0 failures/errors/skips。serialization测试在新增用例缺少`CjoSourceOwnershipPlan` import处编译失败，未运行该模块JUnit；已补显式import。Gradle退出码1、9m20，202 tasks（21 executed、181 up-to-date）。前端3份原始JUnit以`r1-`保存，完整日志在`.gradle/pr20-metadata-work-r1.log`。
- R2 仅运行serialization全模块，测试编译因主线程展开星号import遗漏`AnnoKind/LitConstKind/OverflowPolicy`失败，JUnit未启动；已一次补齐。Gradle退出码1、8m17，197 tasks（17 executed、180 up-to-date）。R3继续完整serialization验证，不重复前端88项。
- R3 serialization完整602 tests，595 passed、2 failures、5 conditional skips、0 errors，Gradle退出码1、2m42。两个真实lambda目录增长/回滚新增用例通过，BodyDeserializerIntegration14/14。两失败分别为新增observer在String实际绑定前读壳，以及已真实完成包根之后的WORK异常污染wire失败缓存。
- observer调整为首次FullId时确认尚未绑定、首次type返回后从pendingGraph取得真实String再验证身份/窄域。production以每个callback所属的包根完成事实区分回滚与实际wire失败，成功根仅撤销本轮新记录，不把联合事务晚失败标成wire损坏。此修订源码gate ACCEPT；R4全serialization正在复验，未终态不计通过。
- R4 serialization602 tests，596 passed、1 failure、5 conditional skips、0 errors；Gradle退出码1、7m32，142 tasks（18 executed、124 up-to-date）。lifecycle24/24与BodyDeserializerIntegration14/14全部通过，真实损坏wire/constant/lambda原负例保持。
- 唯一失败是旧FullId跨模块测试在成功读取两包metadata根后注入postCompute异常，仍要求有效目标wire进入Failed缓存。修订保留官方wire、失败注入、缓存撤销断言，并增加same-context真实重试、新TP符号、跨包规范身份、Ready记录及typeCache一致性；生产没有再改。R5只复验FullId整类。
- R5 FullId整类32/32通过，0 failures/errors/skips，Gradle退出码0、3m50，198 tasks（18 executed、180 up-to-date），原始JUnit以`r5-`保存。与R4未改的其余类独立记录，不重复累计测试数。
- KtLint1.8.0对488个PR Kotlin文件改动行检查0 findings，`git diff --check`通过。

最终KtLint为489个PR Kotlin文件改动行0 findings；生成目录内容diff为0。R1–R5完整本地日志分别在`.gradle/pr20-metadata-work-r1.log`至`r5.log`；SDK1.1.3，queue launcher Corretto17.0.17，原测试worker堆设置没有调整。production及最新断言终审均ACCEPT。

原SOURCE S0–S7、P0–P10和70项保持OPEN，PR #20保持Draft，LSP暂停，后端实施跳过。
