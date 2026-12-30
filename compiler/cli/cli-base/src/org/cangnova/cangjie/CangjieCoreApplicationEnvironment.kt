package org.cangnova.cangjie

import com.intellij.core.CoreApplicationEnvironment
import com.intellij.mock.MockApplication
import com.intellij.openapi.Disposable
import com.intellij.openapi.fileEditor.FileDocumentManager
import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.cli.common.localfs.CangJieLocalFileSystem

/**
 * 仓颉核心应用环境。
 *
 * 对齐 Kotlin `KotlinCoreApplicationEnvironment` 的职责：
 * - 承载 headless Application 容器
 * - 统一装配 IntelliJ PSI / Symbol / Target 所需的平台能力
 * - 统一装配仓颉语言自己的 FileType / ParserDefinition 基础设施
 */
class CangjieCoreApplicationEnvironment private constructor(
    parentDisposable: Disposable,
    /**
     * 当前核心环境运行模式，决定 Application 是否按单测模式创建。
     */
    private val environmentMode: CangJieCoreEnvironmentMode,
) : CoreApplicationEnvironment(parentDisposable, environmentMode == CangJieCoreEnvironmentMode.UnitTest) {
    init {
        CangJieHeadlessPlatformBootstrap.initializeApplicationEnvironment(this)
        Disposer.register(parentDisposable, localFileSystem as CangJieLocalFileSystem)
        (application.getService(FileDocumentManager::class.java) as CangJieCoreFileDocumentManager).installListeners(parentDisposable)
    }

    override fun createLocalFileSystem(): CangJieLocalFileSystem = CangJieLocalFileSystem()

    /** 核心默认 Mock 文档服务没有重载协议，在原服务装配入口选择完整的文件文档实现。 */
    override fun <T : Any> registerApplicationService(serviceInterface: Class<T>, serviceImplementation: T) {
        if (serviceInterface == FileDocumentManager::class.java) {
            super.registerApplicationService(FileDocumentManager::class.java, CangJieCoreFileDocumentManager())
        } else {
            super.registerApplicationService(serviceInterface, serviceImplementation)
        }
    }

    /**
     * 创建 Core application；运行模式保留上游创建顺序，两个模式共享实际平台读写互斥。
     */
    override fun createApplication(parentDisposable: Disposable): MockApplication {
        val application = super.createApplication(parentDisposable)
        return if (application.isUnitTestMode) {
            CangJieCoreUnitTestApplication(parentDisposable)
        } else {
            CangJieCoreHeadlessApplication(parentDisposable, unitTestMode = false)
        }
    }

    companion object {
        /**
         * 创建仓颉核心 application 环境，并在构造期间完成 headless 平台能力装配。
         */
        fun create(
            parentDisposable: Disposable,
            environmentMode: CangJieCoreEnvironmentMode = CangJieCoreEnvironmentMode.UnitTest,
        ): CangjieCoreApplicationEnvironment {
            return CangjieCoreApplicationEnvironment(parentDisposable, environmentMode)
        }
    }
}
