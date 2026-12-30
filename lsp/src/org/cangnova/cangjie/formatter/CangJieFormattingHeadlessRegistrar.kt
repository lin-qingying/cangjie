package org.cangnova.cangjie.formatter

import com.intellij.core.CoreApplicationEnvironment
import com.intellij.formatting.Formatter
import com.intellij.formatting.FormatterImpl
import com.intellij.formatting.FormattingProgressCallbackFactory
import com.intellij.formatting.FormattingProgressTaskFactory
import com.intellij.formatting.service.CoreFormattingService
import com.intellij.formatting.service.FormattingService
import com.intellij.lang.LanguageFormattingRestriction
import com.intellij.mock.MockApplication
import com.intellij.mock.MockProject
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.impl.DocumentWriteAccessGuard
import com.intellij.openapi.extensions.LoadingOrder
import com.intellij.openapi.project.Project
import com.intellij.pom.PomModel
import com.intellij.pom.PomModelAspect
import com.intellij.pom.core.impl.PomModelImpl
import com.intellij.pom.event.PomModelEvent
import com.intellij.pom.tree.TreeAspect
import com.intellij.psi.PsiFile
import com.intellij.psi.codeStyle.AppCodeStyleSettingsManager
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.codeStyle.CodeStyleSettingsManager
import com.intellij.psi.codeStyle.ExternalFormatProcessor
import com.intellij.psi.codeStyle.FileIndentOptionsProvider
import com.intellij.psi.codeStyle.ProjectCodeStyleSettingsManager
import com.intellij.psi.impl.source.PostprocessReformattingAspect
import com.intellij.psi.impl.source.PostprocessReformattingAspectImpl
import com.intellij.psi.impl.source.codeStyle.CodeStyleManagerImpl
import com.intellij.psi.impl.source.codeStyle.IndentHelper
import com.intellij.psi.impl.source.codeStyle.PostFormatProcessor
import com.intellij.psi.impl.source.codeStyle.PreFormatProcessor

/** LSP 在请求启动前装配完整格式化容器；语言模型和规则仍由共享 editor 模块提供。 */
object CangJieFormattingHeadlessRegistrar {
    /** 注册 application 与 project 服务，之后才允许格式化或 ModCommand 构造编辑。 */
    fun registerProjectServices(project: Project) {
        ensureFormattingInfrastructureRegistered()
        ensureProjectCodeStyleSettingsManager(project)
        // 平台对default project选择application manager，必须按相同公开分派发布默认样式。
        val settingsManager = CodeStyleSettingsManager.getInstance(project)
        if (settingsManager.mainProjectCodeStyle == null) {
            // 无界面宿主没有IDE方案UI；首次装配发布语言默认项目样式，客户端设置继续按请求覆盖。
            settingsManager.setMainProjectCodeStyle(CangJieCodeStyleSettingsFactory.createDefaultSettings())
        }
        // headless 使用已配置的项目样式，没有全局IDE方案服务可供回读。
        settingsManager.USE_PER_PROJECT_SETTINGS = true
        CangJieFormatter.ensureFormattingModelRegistered()
    }

    private fun ensureFormattingInfrastructureRegistered() {
        val application = ApplicationManager.getApplication() as? MockApplication ?: return
        val extensionArea = application.extensionArea
        // ModCommand 的延期重排走平台 FormattingService；注册原生 core 引擎并保持其末位顺序。
        if (!extensionArea.hasExtensionPoint(FormattingService.EP_NAME.name)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                FormattingService.EP_NAME.name,
                FormattingService::class.java,
            )
        }
        val formattingServices = extensionArea.getExtensionPoint<FormattingService>(FormattingService.EP_NAME.name)
        if (formattingServices.extensionList.none { it is CoreFormattingService }) {
            formattingServices.registerExtension(CoreFormattingService(), LoadingOrder.LAST, application)
        }
        if (!extensionArea.hasExtensionPoint(FORMATTER_RESTRICTION_EXTENSION_POINT)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                FORMATTER_RESTRICTION_EXTENSION_POINT,
                LanguageFormattingRestriction::class.java,
            )
        }
        if (!extensionArea.hasExtensionPoint(EXTERNAL_FORMAT_PROCESSOR_EXTENSION_POINT)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                EXTERNAL_FORMAT_PROCESSOR_EXTENSION_POINT,
                ExternalFormatProcessor::class.java,
            )
        }
        if (!extensionArea.hasExtensionPoint(PRE_FORMAT_PROCESSOR_EXTENSION_POINT)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                PRE_FORMAT_PROCESSOR_EXTENSION_POINT,
                PreFormatProcessor::class.java,
            )
        }
        if (!extensionArea.hasExtensionPoint(POST_FORMAT_PROCESSOR_EXTENSION_POINT)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                POST_FORMAT_PROCESSOR_EXTENSION_POINT,
                PostFormatProcessor::class.java,
            )
        }
        if (!extensionArea.hasExtensionPoint(FILE_INDENT_OPTIONS_PROVIDER_EXTENSION_POINT)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                FILE_INDENT_OPTIONS_PROVIDER_EXTENSION_POINT,
                FileIndentOptionsProvider::class.java,
            )
        }
        if (!extensionArea.hasExtensionPoint(DocumentWriteAccessGuard.EP_NAME.name)) {
            CoreApplicationEnvironment.registerExtensionPoint(
                extensionArea,
                DocumentWriteAccessGuard.EP_NAME.name,
                HeadlessDocumentWriteAccessGuard::class.java,
            )
        }
        if (application.getService(Formatter::class.java) == null) {
            application.registerService(Formatter::class.java, FormatterImpl::class.java)
        }
        // 复用 LangExtensions.xml 的原生工厂；headless 是否创建回调由平台工厂自身判断。
        if (application.getService(FormattingProgressCallbackFactory::class.java) == null) {
            application.registerService(FormattingProgressCallbackFactory::class.java, FormattingProgressTaskFactory::class.java)
        }
        ensureIndentHelper(application)
        ensureApplicationCodeStyleSettingsManager(application)
        ensureSmartPointerInfrastructureInitialized()
    }

    /**
     * FormattingDocumentModel 在格式化期间会回读项目级 code style settings manager。
     * IntelliJ 平台实际读取的是 `ProjectCodeStyleSettingsManager`，不是
     * `CodeStyleSettingsManager` 本体；headless 项目默认没有这对 service，
     * 因此 LSP 宿主在请求启动前按平台真实 service 形状显式注册。
     */
    private fun ensureProjectCodeStyleSettingsManager(project: com.intellij.openapi.project.Project): CodeStyleSettingsManager {
        ensureProjectCodeStyleManager(project)
        ensureModifiablePsiProjectServices(project)
        project.getService(ProjectCodeStyleSettingsManager::class.java)?.let { return it }

        val mockProject =
            project as? MockProject
                ?: error("Headless formatting requires ProjectCodeStyleSettingsManager on project `${project.name}`")
        mockProject.registerService(ProjectCodeStyleSettingsManager::class.java, ProjectCodeStyleSettingsManager::class.java)
        return mockProject.getService(ProjectCodeStyleSettingsManager::class.java)
            ?: error("Failed to register ProjectCodeStyleSettingsManager for project `${project.name}`")
    }

    /**
     * `PsiBasedFormattingModel` 在应用 whitespace 变更时会通过
     * `CodeStyleManager.getInstance(project)` 进入平台的格式化禁用保护区。
     * headless 项目同样需要注册 IntelliJ 原生 `CodeStyleManagerImpl`。
     */
    private fun ensureProjectCodeStyleManager(project: com.intellij.openapi.project.Project) {
        if (project.getService(CodeStyleManager::class.java) != null) return

        val mockProject =
            project as? MockProject
                ?: error("Headless formatting requires CodeStyleManager on project `${project.name}`")
        mockProject.registerService(CodeStyleManager::class.java, CodeStyleManagerImpl::class.java)
    }

    /**
     * Kotlin 的 modifiable PSI 测试环境会额外注册 `TreeAspect` / `PomModel`，
     * `CodeStyleManagerImpl` 在执行 whitespace 替换时也依赖同一组服务。
     */
    private fun ensureModifiablePsiProjectServices(project: com.intellij.openapi.project.Project) {
        val mockProject =
            project as? MockProject
                ?: error("Headless formatting requires modifiable PSI services on project `${project.name}`")
        if (mockProject.getService(TreeAspect::class.java) == null) {
            mockProject.registerService(TreeAspect::class.java)
        }
        if (mockProject.getService(PostprocessReformattingAspect::class.java) == null) {
            mockProject.registerService(PostprocessReformattingAspect::class.java, PostprocessReformattingAspectImpl::class.java)
        }
        val pomModel = mockProject.getService(PomModel::class.java)
        if (pomModel?.getModelAspect(PostprocessReformattingAspect::class.java) == null) {
            mockProject.picoContainer.unregisterComponent(PomModel::class.java.name)
            mockProject.registerService(PomModel::class.java, HeadlessFormattingPomModel::class.java)
        }
    }

    /**
     * `ProjectCodeStyleSettingsManager` 初始化默认方案时会回读 application 级
     * `AppCodeStyleSettingsManager`，headless 宿主同样需要把这层 service 补齐。
     */
    private fun ensureApplicationCodeStyleSettingsManager(application: MockApplication) {
        CangJieCodeStyleSettingsFactory.ensureCodeStyleSettingsServiceRegistered()
        if (application.getService(AppCodeStyleSettingsManager::class.java) == null) {
            application.registerService(AppCodeStyleSettingsManager::class.java, AppCodeStyleSettingsManager::class.java)
        }
    }

    /**
     * 注册 headless formatter 所需的 IndentHelper service。
     */
    private fun ensureIndentHelper(application: MockApplication) {
        if (application.getService(IndentHelper::class.java) == null) {
            application.registerService(IndentHelper::class.java, HeadlessIndentHelper::class.java)
        }
    }

    /**
     * `SmartPointerManagerImpl.dispose()` 会在销毁阶段触发 `SmartPointerTracker` 的类初始化。
     * 如果首次初始化发生在 application 已经销毁之后，`LowMemoryWatcher.register()` 会向
     * 已销毁的根 disposable 挂子节点并直接抛错。
     *
     * 共享 formatter 会创建可修改 PSI，因此宿主在基础设施初始化阶段提前完成 smart
     * pointer 相关类初始化，保证 watcher 绑定发生在 application 生命周期内。
     */
    private fun ensureSmartPointerInfrastructureInitialized() {
        Class.forName(
            "com.intellij.psi.impl.smartPointers.SmartPointerTracker",
            true,
            CangJieFormattingHeadlessRegistrar::class.java.classLoader,
        )
    }

    /** formatter restriction 扩展点名称。 */
    private const val FORMATTER_RESTRICTION_EXTENSION_POINT = "com.intellij.lang.formatter.restriction"

    /** 外部格式化处理器扩展点名称。 */
    private const val EXTERNAL_FORMAT_PROCESSOR_EXTENSION_POINT = "com.intellij.externalFormatProcessor"

    /** 格式化前处理器扩展点名称。 */
    private const val PRE_FORMAT_PROCESSOR_EXTENSION_POINT = "com.intellij.preFormatProcessor"

    /** 格式化后处理器扩展点名称。 */
    private const val POST_FORMAT_PROCESSOR_EXTENSION_POINT = "com.intellij.postFormatProcessor"

    /** 文件缩进选项 provider 扩展点名称。 */
    private const val FILE_INDENT_OPTIONS_PROVIDER_EXTENSION_POINT = "com.intellij.fileIndentOptionsProvider"
}

/**
 * Headless formatter 中允许文档写入的访问守卫。
 */
@Suppress("UnstableApiUsage")
private class HeadlessDocumentWriteAccessGuard : DocumentWriteAccessGuard() {
    /**
     * Headless 格式化文档始终允许写入。
     */
    override fun isWritable(document: Document): Result = success()
}

/**
 * Headless formatter 使用的最小缩进 helper。
 */
private class HeadlessIndentHelper : IndentHelper() {
    /**
     * 返回默认缩进值。
     */
    override fun getIndent(
        file: PsiFile,
        element: com.intellij.lang.ASTNode,
    ): Int = 0

    /**
     * 返回默认缩进值，忽略非空白字符开关。
     */
    override fun getIndent(
        file: PsiFile,
        element: com.intellij.lang.ASTNode,
        includeNonSpace: Boolean,
    ): Int = 0
}

/**
 * `PomModelImpl` 默认只暴露 `TreeAspect` 与 `PsiEventWrapperAspect`。
 * formatter 在 `CodeStyleManagerImpl.performActionWithFormatterDisabled()` 中
 * 还会通过 `PomManager.getModel(project).getModelAspect(PostprocessReformattingAspect)` 读取
 * postprocess aspect，因此 headless formatter 需要在标准 `PomModelImpl` 之上补齐这层能力。
 */
private class HeadlessFormattingPomModel(
    project: Project,
) : PomModelImpl(project) {
    /**
     * headless formatter 需要额外暴露的 postprocess reformatting aspect。
     * POM 与 ModCommand 共享已注册的真实 project aspect，不能各建一份格式化状态。
     */
    private val postprocessAspect = checkNotNull(project.getService(PostprocessReformattingAspect::class.java))

    /**
     * 返回 PomModel aspect，补齐 PostprocessReformattingAspect。
     */
    override fun <T : PomModelAspect?> getModelAspect(aClass: Class<T>): T? {
        if (aClass == PostprocessReformattingAspect::class.java) {
            @Suppress("UNCHECKED_CAST")
            return postprocessAspect as T
        }
        return super.getModelAspect(aClass)
    }

    /**
     * 更新依赖 aspect，同时同步 postprocess aspect。
     */
    override fun updateDependentAspects(event: PomModelEvent) {
        super.updateDependentAspects(event)
        postprocessAspect.update(event)
    }
}
