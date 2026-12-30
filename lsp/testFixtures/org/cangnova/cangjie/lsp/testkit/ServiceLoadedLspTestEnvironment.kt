package org.cangnova.cangjie.lsp.testkit

import com.intellij.mock.MockApplication
import com.intellij.mock.MockProject
import com.intellij.openapi.Disposable
import com.intellij.openapi.util.Disposer
import org.cangnova.cangjie.CangJieCoreEnvironmentMode
import org.cangnova.cangjie.analysis.macro.expansion.MacroSemanticExpansionEnvironment
import org.cangnova.cangjie.analysis.api.standalone.projectStructure.PluginStructureProvider
import org.cangnova.cangjie.lsp.CangjieLspEnvironment
import org.cangnova.cangjie.lsp.analysis.LspMacroExpansionOptions
import org.cangnova.cangjie.lsp.analysis.LspMacroSemanticExpansionEnvironment
import org.cangnova.cangjie.lsp.server.CangjieRequestExecutor

/**
 * 为 LSP 集成测试创建环境，并按插件 XML 的真实加载路径注册服务。
 */
object ServiceLoadedLspTestEnvironment {
    /** 直接驱动宏服务的测试同样需要真实发布队列；项目释放时关闭队列，保持服务器的生命周期协议。 */
    fun createWithMacroPublication(
        mode: CangJieCoreEnvironmentMode = CangJieCoreEnvironmentMode.UnitTest,
        macroExpansion: LspMacroExpansionOptions,
    ): CangjieLspEnvironment {
        val environment = create(mode = mode, macroExpansion = macroExpansion)
        val executor = CangjieRequestExecutor(threadNamePrefix = "cangjie-lsp-macro-test-worker")
        val macroEnvironment = MacroSemanticExpansionEnvironment.getInstance(environment.project) as LspMacroSemanticExpansionEnvironment
        macroEnvironment.attachPublicationExecutor(executor)
        Disposer.register(environment.project, Disposable { executor.close() })
        return environment
    }

    /**
     * 创建带可选插件 XML 服务注册的 LSP 测试环境。
     *
     * 该方法先构造核心环境，再将指定插件描述中的 application/project 服务注册到 mock 容器，
     * 用于复现 IDE 插件加载路径下的 LSP 集成测试环境。
     */
    fun create(
        mode: CangJieCoreEnvironmentMode = CangJieCoreEnvironmentMode.UnitTest,
        pluginXmlPaths: List<String> = emptyList(),
        macroExpansion: LspMacroExpansionOptions? = null,
    ): CangjieLspEnvironment {
        val environment = CangjieLspEnvironment.create(mode, macroExpansion)
        val application = environment.coreEnvironment.applicationEnvironment.application as? MockApplication
            ?: error("LSP test environment requires MockApplication")
        val project = environment.project as? MockProject
            ?: error("LSP test environment requires MockProject")

        pluginXmlPaths.forEach { pluginXmlPath ->
            PluginStructureProvider.registerApplicationServices(application, pluginXmlPath)
            PluginStructureProvider.registerProjectServices(project, pluginXmlPath)
        }

        return environment
    }
}
