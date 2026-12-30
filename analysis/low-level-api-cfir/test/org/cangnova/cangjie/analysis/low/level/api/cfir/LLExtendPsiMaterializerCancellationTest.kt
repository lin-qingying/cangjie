@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.progress.EmptyProgressIndicator
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.util.Computable
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieDeclarationProviderFactory
import org.cangnova.cangjie.analysis.api.platform.projectStructure.CangJieProjectStructureProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.LLCfirBuiltinsSessionFactory
import org.cangnova.cangjie.analysis.low.level.api.cfir.projectStructure.moduleData
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLExtendPsiMaterializer
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLExtendStructuralKeys
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.LLPsiBackedExtendProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.symbolProviders.factories.LLBinaryOriginLibrarySymbolProviderFactory
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.extensionSignatureKey
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.resolve.providers.CfirExtendProvider
import org.cangnova.cangjie.cfir.serialization.provider.CfirExtendProviderComposer
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.LockSupport

/** 使用真实 SDK 的 CJO、反编译 PSI 和进度服务验证 extend 物化的取消及成功缓存协议。 */
class LLExtendPsiMaterializerCancellationTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    /** 已消费的 PSI 必须在取消后恢复；外层 provider 不能把取消登记为二进制成功结果。 */
    @Test
    @Timeout(90)
    fun canceledMaterializationCanRetryWithoutPublishingBinaryFallback(mainFile: CjFile) {
        val fixture = fixture(mainFile)
        val attempts = AtomicInteger()
        val cancelNextTarget = AtomicBoolean(false)
        val indicator = EmptyProgressIndicator()
        val materializer =
            LLExtendPsiMaterializer(mainFile.project) { binary ->
                val packageName = fixture.binaryProvider.getPackageFqName(binary)
                if (binary === fixture.target) {
                    attempts.incrementAndGet()
                    if (cancelNextTarget.compareAndSet(true, false)) indicator.cancel()
                }
                packageName
            }
        val provider = LLPsiBackedExtendProvider(fixture.binaryProvider, mainFile.project, materializer::materialize)

        // 先用另一条真实 std.core extend 建好物化器的 PSI 队列和外层 provider 索引。
        // 取消随后发生在 packageOf 回调中；缓存命中后仍必须消费并恢复目标 PSI。
        val warmed = read { checkNotNull(provider.getExtendByStructuralKey(fixture.warmup.extensionSignatureKey())) }
        assertSame(fixture.warmupPsi, warmed.psi)
        cancelNextTarget.set(true)
        assertThrows(ProcessCanceledException::class.java) {
            ProgressManager.getInstance().runProcess(
                Runnable { read { provider.getExtendByStructuralKey(fixture.target.extensionSignatureKey()) } },
                indicator,
            )
        }
        assertEquals(1, attempts.get(), "目标必须实际进入物化路径后取消")

        val retried = read { checkNotNull(provider.getExtendByStructuralKey(fixture.target.extensionSignatureKey())) }
        assertEquals(2, attempts.get(), "取消不能污染物化器或外层 provider 的成功缓存")
        assertTargetMaterialized(fixture, retried)
        assertSame(retried, read { materializer.materialize(fixture.target) })
        assertSame(retried, read { provider.getExtendByStructuralKey(fixture.target.extensionSignatureKey()) })
        assertEquals(2, attempts.get(), "成功重试后才允许命中稳定缓存")
        assertSame(fixture.warmupPsi, read { materializer.materialize(fixture.warmup) }?.psi)
    }

    /** 真实线程已进入物化锁等待后，取消必须在原持有者释放前结束该等待。 */
    @Test
    @Timeout(90)
    fun canceledLockWaiterLeavesBeforeMaterializationHolderFinishes(mainFile: CjFile) {
        val fixture = fixture(mainFile)
        val holderEntered = CountDownLatch(1)
        val releaseHolder = CountDownLatch(1)
        val readerAttempted = CountDownLatch(1)
        val readerThread = AtomicReference<Thread>()
        val holdFirstTarget = AtomicBoolean(true)
        val targetAttempts = AtomicInteger()
        val materializer =
            LLExtendPsiMaterializer(mainFile.project) { binary ->
                val packageName = fixture.binaryProvider.getPackageFqName(binary)
                if (binary === fixture.target) {
                    targetAttempts.incrementAndGet()
                    if (holdFirstTarget.compareAndSet(true, false)) {
                        holderEntered.countDown()
                        check(releaseHolder.await(30, TimeUnit.SECONDS)) { "测试必须释放真实物化锁的持有者" }
                    }
                }
                packageName
            }
        assertSame(fixture.warmupPsi, read { materializer.materialize(fixture.warmup) }?.psi)
        val executor = Executors.newFixedThreadPool(2)
        val indicator = EmptyProgressIndicator()
        try {
            val holder =
                executor.submit<CfirExtend> {
                    ProgressManager.getInstance().runProcess(
                        Computable { read { checkNotNull(materializer.materialize(fixture.target)) } },
                        EmptyProgressIndicator(),
                    )
                }
            assertTrue(holderEntered.await(5, TimeUnit.SECONDS), "持有者必须先进入真实物化器的临界区")
            val reader =
                executor.submit<ProcessCanceledException?> {
                    try {
                        ProgressManager.getInstance().runProcess(
                            Runnable {
                                read {
                                    readerThread.set(Thread.currentThread())
                                    readerAttempted.countDown()
                                    assertNotNull(materializer.materialize(fixture.target))
                                }
                            },
                            indicator,
                        )
                        null
                    } catch (failure: ProcessCanceledException) {
                        failure
                    }
                }
            assertTrue(readerAttempted.await(5, TimeUnit.SECONDS))
            val waitingThread = checkNotNull(readerThread.get())
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
            while (!isWaitingForMaterializationLock(waitingThread) && System.nanoTime() < deadline) {
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(1))
            }
            assertTrue(
                isWaitingForMaterializationLock(waitingThread),
                "必须观察到真实 ReentrantLock.tryLock 等待，不能只取消尚未执行的任务",
            )
            indicator.cancel()
            assertNotNull(reader.get(5, TimeUnit.SECONDS), "被取消的等待读者必须传播 PCE")
            assertFalse(holder.isDone, "取消读者不能依赖原物化工作先结束")
            assertEquals(1L, releaseHolder.count)
            assertEquals(1, targetAttempts.get(), "被取消的读者不得进入 packageOf 或消费 PSI 队列")

            releaseHolder.countDown()
            val materialized = holder.get(10, TimeUnit.SECONDS)
            assertTargetMaterialized(fixture, materialized)
            assertSame(materialized, read { materializer.materialize(fixture.target) })
            assertEquals(1, targetAttempts.get(), "正常持有者完成后必须发布唯一稳定结果")
        } finally {
            releaseHolder.countDown()
            indicator.cancel()
            executor.shutdownNow()
            assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "物化测试的后台线程不得泄漏")
        }
    }

    /** 以实际线程栈确认争用位置，不读取或替换物化器的私有锁。 */
    private fun isWaitingForMaterializationLock(thread: Thread): Boolean {
        val stack = thread.stackTrace
        return stack.any { it.className == "java.util.concurrent.locks.ReentrantLock" && it.methodName == "tryLock" } &&
            stack.any { it.className == LLExtendPsiMaterializer::class.java.name && it.methodName == "materialize" }
    }

    /** 二进制与 PSI 必须完整对应，不能仅断言取消后某个非空结果。 */
    private fun assertTargetMaterialized(
        fixture: Fixture,
        materialized: CfirExtend,
    ) {
        assertSame(fixture.targetPsi, materialized.psi, "重试必须恢复并消费原目标 PSI")
        assertEquals(LLExtendStructuralKeys.of(fixture.target), LLExtendStructuralKeys.of(materialized))
        assertEquals(fixture.target.typeParameters.map { it.name }, materialized.typeParameters.map { it.name })
        assertEquals(fixture.target.superTypeRefs.size, materialized.superTypeRefs.size)
        assertTrue(
            materialized.declarations.filterIsInstance<CfirCallableDeclaration>().all { it.psi != null },
            "成功物化的全部成员必须带真实 PSI",
        )
        val size = materialized.declarations.filterIsInstance<CfirProperty>().single { it.name.asString() == "size" }
        assertNotNull(size.psi, "Array.size 必须仍有准确导航来源")
    }

    /** 从真实 builtins CJO 和声明工厂取得待测声明，暖机声明必须属于同包的另一个结构键。 */
    private fun fixture(mainFile: CjFile): Fixture =
        read {
            val project = mainFile.project
            val mainModule = CangJieProjectStructureProvider.getInstance(project).getModule(mainFile, null)
            val session = LLCfirBuiltinsSessionFactory.getInstance(project).getBuiltinsSession(mainModule.targetPlatform)
            val binaryProvider =
                CfirExtendProviderComposer.fromSymbolProviders(
                    listOf(LLBinaryOriginLibrarySymbolProviderFactory.createBuiltinsExtendProvider(session)),
                )
            val arrayExtends = binaryProvider.getExtendsForClass(StdlibClassIds.Array)
            val target =
                arrayExtends
                    .single { extend -> extend.declarations.any { it is CfirProperty && it.name.asString() == "size" } }
            assertEquals(1, arrayExtends.count { it.extensionSignatureKey() == target.extensionSignatureKey() })
            val packageName = checkNotNull(binaryProvider.getPackageFqName(target))
            assertEquals(FqName("std.core"), packageName)
            val int64Extends =
                binaryProvider
                    .getExtendsForBuiltinType(PrimitiveTypeKind.INT64)
                    .filter { binaryProvider.getPackageFqName(it) == packageName }
            // 外层的结构索引按接收者和父类型寻址，选用该索引下唯一的真实接口扩展。
            val warmup =
                int64Extends.first { candidate ->
                    candidate.superTypeRefs.isNotEmpty() &&
                        int64Extends.count { it.extensionSignatureKey() == candidate.extensionSignatureKey() } == 1
                }
            assertTrue(LLExtendStructuralKeys.of(target) != LLExtendStructuralKeys.of(warmup))
            assertTrue(target.source == null && warmup.source == null, "两个输入都必须是原始二进制声明")
            val module = session.moduleData.caModule
            val declarationProvider =
                CangJieDeclarationProviderFactory
                    .getInstance(project)
                    .createDeclarationProvider(module.contentScope, module)
            val psiExtends =
                declarationProvider
                    .getPackageFiles(packageName)
                    .flatMap { it.declarations.filterIsInstance<CjExtend>() }
            val targetPsi = psiExtends.single { LLExtendStructuralKeys.of(it) == LLExtendStructuralKeys.of(target) }
            val warmupPsi = psiExtends.single { LLExtendStructuralKeys.of(it) == LLExtendStructuralKeys.of(warmup) }
            return@read Fixture(binaryProvider, target, warmup, targetPsi, warmupPsi)
        }

    private fun <T> read(action: () -> T): T = ApplicationManager.getApplication().runReadAction(Computable { action() })

    private data class Fixture(
        val binaryProvider: CfirExtendProvider,
        val target: CfirExtend,
        val warmup: CfirExtend,
        val targetPsi: CjExtend,
        val warmupPsi: CjExtend,
    )
}
