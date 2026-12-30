package org.cangnova.cangjie

import com.intellij.lang.LanguageParserDefinitions
import com.intellij.model.Symbol
import com.intellij.model.psi.PsiSymbolReferenceHints
import com.intellij.model.psi.PsiSymbolReferenceService
import com.intellij.model.psi.PsiSymbolService
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.AsyncExecutionService
import com.intellij.openapi.application.TransactionGuard
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.fileTypes.FileTypeRegistry
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.TextRange
import com.intellij.openapi.vfs.VirtualFileSetFactory
import com.intellij.pom.PomModel
import com.intellij.psi.FileContextProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiManager
import com.intellij.psi.PsiPolyVariantReferenceBase
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiTreeChangeListener
import com.intellij.psi.ResolveResult
import com.intellij.psi.codeStyle.CodeStyleManager
import com.intellij.psi.impl.PsiTreeChangePreprocessor
import com.intellij.psi.impl.smartPointers.SmartPointerAnchorProvider
import com.intellij.psi.impl.source.PostprocessReformattingAspect
import com.intellij.psi.impl.source.PostprocessReformattingAspectImpl
import com.intellij.psi.search.PsiSearchHelper
import com.intellij.psi.util.PsiModificationTracker
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.config.CompilerConfiguration
import org.cangnova.cangjie.config.targetPlatform
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lang.CangJieLanguage
import org.cangnova.cangjie.lang.declarations.CangJieBuiltInFileType
import org.cangnova.cangjie.platform.CangJiePlatforms
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CangJieResolveResult
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjUserType
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.GraphicsEnvironment

/**
 * 覆盖仓颉 core headless 环境的 application、project、写动作和基础配置装配。
 */
class CangJieCoreEnvironmentTest {
    /** 两个独立项目保留真实 PSI 服务；释放前者不能撤销后者的全局平台写权限。 */
    @Test
    fun `live projects share one application until the last project is disposed`() {
        val firstRoot = Disposer.newDisposable("first core project")
        val secondRoot = Disposer.newDisposable("second core project")
        val first = CangJieCoreEnvironment.createForTests(firstRoot)
        val second = CangJieCoreEnvironment.createForTests(secondRoot)
        val application = first.applicationEnvironment.application
        try {
            assertSame(application, second.applicationEnvironment.application)
            assertNotSame(first.project, second.project)
            PsiManager.getInstance(first.project)
            PsiManager.getInstance(second.project)
            application.runWriteAction { Disposer.dispose(firstRoot) }
            assertTrue(first.project.isDisposed)
            assertFalse(second.project.isDisposed)
            assertFalse(application.isDisposed)
            assertSame(application, ApplicationManager.getApplication())
            application.runWriteAction {
                assertTrue(application.isWriteAccessAllowed)
                assertInstanceOf(
                    CjFile::class.java,
                    PsiFileFactory
                        .getInstance(second.project)
                        .createFileFromText("remaining.cj", CangJieFileType.INSTANCE, "package remaining\n"),
                )
            }
        } finally {
            application.runWriteAction {
                Disposer.dispose(firstRoot)
                Disposer.dispose(secondRoot)
            }
        }
        assertTrue(application.isDisposed)
    }

    /** 同一个父 lifetime 创建两个真实项目，释放时项目服务必须先于唯一 Application。 */
    @Test
    fun `one parent lifetime keeps both project releases before application teardown`() {
        val root = Disposer.newDisposable("two projects in one core lifetime")
        val first = CangJieCoreEnvironment.createForTests(root)
        val second = CangJieCoreEnvironment.createForTests(root)
        val application = first.applicationEnvironment.application
        try {
            assertSame(application, second.applicationEnvironment.application)
            assertNotSame(first.project, second.project)
            PsiManager.getInstance(first.project)
            PsiManager.getInstance(second.project)
        } finally {
            application.runWriteAction { Disposer.dispose(root) }
        }
        assertTrue(first.project.isDisposed)
        assertTrue(second.project.isDisposed)
        assertTrue(application.isDisposed)
    }

    /**
     * 验证 application 环境注册 IntelliJ 平台服务和仓颉依赖的基础扩展点。
     */
    @Test
    fun `application environment registers platform services and extension points`() {
        withEnvironment { environment ->
            val application = environment.applicationEnvironment.application
            val extensionArea = application.extensionArea

            assertNotNull(application.getService(TransactionGuard::class.java))
            assertNotNull(application.getService(AsyncExecutionService::class.java))
            assertNotNull(application.getService(PsiSymbolService::class.java))
            assertNotNull(application.getService(PsiSymbolReferenceService::class.java))
            assertNotNull(application.getService(VirtualFileSetFactory::class.java))

            assertTrue(extensionArea.hasExtensionPoint(PsiReferenceContributor.EP_NAME.name))
            assertTrue(extensionArea.hasExtensionPoint("com.intellij.psi.symbolReferenceProvider"))
            assertTrue(extensionArea.hasExtensionPoint("com.intellij.psi.implicitReferenceProvider"))
            assertTrue(extensionArea.hasExtensionPoint("com.intellij.psi.declarationProvider"))
            assertTrue(extensionArea.hasExtensionPoint("com.intellij.referencesSearch"))
            assertTrue(extensionArea.hasExtensionPoint(SmartPointerAnchorProvider.EP_NAME.name))
            assertTrue(extensionArea.hasExtensionPoint(FileContextProvider.EP_NAME.name))
        }
    }

    /**
     * 验证 project 环境可以直接提供仓颉 PSI、文件类型和项目级扩展基础设施。
     */
    @Test
    fun `project environment exposes CangJie psi infrastructure directly from core environment`() {
        withEnvironment { environment ->
            val project = environment.project
            val extensionArea = project.extensionArea

            assertTrue(extensionArea.hasExtensionPoint(PsiTreeChangePreprocessor.EP.name))
            assertTrue(extensionArea.hasExtensionPoint(PsiTreeChangeListener.EP.name))
            assertNotNull(project.getService(PsiSearchHelper::class.java))

            assertNotNull(LanguageParserDefinitions.INSTANCE.forLanguage(CangJieLanguage))
            assertSame(CangJieFileType.INSTANCE, FileTypeRegistry.getInstance().getFileTypeByFileName("sample.cj"))
            assertSame(CangJieBuiltInFileType, FileTypeRegistry.getInstance().getFileTypeByFileName("stdlib.cjo"))

            val psiFile =
                PsiFileFactory.getInstance(project).createFileFromText(
                    "sample.cj",
                    CangJieFileType.INSTANCE,
                    "package sample\n",
                )

            assertInstanceOf(CjFile::class.java, psiFile)
        }
    }

    /** 真实类型名引用由 headless 服务投影到包装节点，范围与 hint 均保持宿主坐标。 */
    @Test
    fun `headless symbol references preserve type wrapper ranges and offset hints`() {
        withEnvironment { environment ->
            val fixture = createTypeReferenceFixture(environment)
            val references = PsiSymbolReferenceService.getService()
            val symbols = PsiSymbolService.getInstance()

            for (host in listOf(fixture.name, fixture.userType, fixture.typeReference)) {
                val actual = references.getReferences(host).single()
                val nameStart = host.text.indexOf("Box")
                assertTrue(nameStart >= 0)
                val expectedRange = TextRange(nameStart, nameStart + "Box".length)
                assertSame(host, actual.element)
                assertEquals(expectedRange, actual.rangeInElement)
                assertEquals(fixture.name.textRange, actual.absoluteRange)
                assertSame(fixture.box, symbols.extractElementFromSymbol(actual.resolveReference().single()))
                assertSame(actual, references.getReferences(host).single(), "同代查询应复用正式服务的缓存。")
                assertSame(actual, references.getReferences(host, PsiSymbolReferenceHints.offsetHint(nameStart + 1)).single())

                if (host !== fixture.name) {
                    assertTrue(nameStart > 0, "qualified type 必须实际验证内部名称到宿主的非零偏移。")
                    assertTrue(references.getReferences(host, PsiSymbolReferenceHints.offsetHint(0)).isEmpty())
                    val typeArgumentStart = host.text.indexOf("Int64")
                    assertTrue(typeArgumentStart >= 0)
                    assertTrue(references.getReferences(host, PsiSymbolReferenceHints.offsetHint(typeArgumentStart + 1)).isEmpty())
                }

                val matchingTarget =
                    object : PsiSymbolReferenceHints {
                        override fun getTarget(): Symbol = symbols.asSymbol(fixture.box)
                    }
                val otherTarget =
                    object : PsiSymbolReferenceHints {
                        override fun getTarget(): Symbol = symbols.asSymbol(fixture.navigation)
                    }
                assertSame(actual, references.getReferences(host, matchingTarget).single())
                assertTrue(references.getReferences(host, otherTarget).isEmpty())
            }
        }
    }

    /** 正式 ResolveResult 可以区分声明与导航位置；服务不能把导航位置包装成声明 Symbol。 */
    @Test
    fun `headless symbol references retain canonical declarations independently of navigation`() {
        withEnvironment { environment ->
            val fixture = createTypeReferenceFixture(environment, separateNavigation = true)
            val symbols = PsiSymbolService.getInstance()
            val references = PsiSymbolReferenceService.getService()
            val sourceReference = fixture.name.references.single()
            assertSame(fixture.navigation, sourceReference.resolve())
            assertNotSame(fixture.box, sourceReference.resolve())
            assertSame(
                fixture.box,
                symbols.extractElementFromSymbol(symbols.asSymbolReference(sourceReference).resolveReference().single()),
            )

            for (host in listOf(fixture.name, fixture.userType, fixture.typeReference)) {
                val symbol =
                    references
                        .getReferences(host)
                        .single()
                        .resolveReference()
                        .single()
                assertSame(fixture.box, symbols.extractElementFromSymbol(symbol))
                assertSame(fixture.box, symbols.extractElementFromSymbol(requireNotNull(symbol.createPointer().dereference())))
            }
        }
    }

    /** 改动同一真实 PSI 文件的声明会使原包装节点的缓存失效，不手工递增修改计数。 */
    @Test
    fun `headless symbol reference cache follows real declaration edits`() {
        withEnvironment { environment ->
            val fixture = createTypeReferenceFixture(environment)
            val references = PsiSymbolReferenceService.getService()
            val symbols = PsiSymbolService.getInstance()
            val tracker = PsiModificationTracker.getInstance(environment.project)
            val initial = references.getReferences(fixture.typeReference).single()
            assertSame(initial, references.getReferences(fixture.typeReference).single())
            assertSame(fixture.box, symbols.extractElementFromSymbol(initial.resolveReference().single()))
            references.getReferences(fixture.userType).single()

            val beforeRename = tracker.modificationCount
            WriteCommandAction.runWriteCommandAction(environment.project) {
                assertNotNull(fixture.box.setName("Crate"))
            }
            assertEquals("Crate", fixture.box.name)
            assertTrue(tracker.modificationCount > beforeRename, "实际 PSI 修改必须驱动正式缓存失效。")
            assertTrue(fixture.typeReference.isValid)
            assertTrue(fixture.userType.isValid)
            assertEquals("projection.Box<Int64>", fixture.typeReference.text)
            val unresolved = references.getReferences(fixture.typeReference).single()
            assertNotSame(initial, unresolved, "实际 PSI 编辑必须撤销原包装引用缓存。")
            assertTrue(unresolved.resolveReference().isEmpty(), "失去声明后仍有名称引用，但不能消费旧声明结果。")
            assertTrue(
                references
                    .getReferences(fixture.userType)
                    .single()
                    .resolveReference()
                    .isEmpty(),
            )

            WriteCommandAction.runWriteCommandAction(environment.project) {
                assertNotNull(fixture.box.setName("Box"))
            }
            val restored = references.getReferences(fixture.typeReference).single()
            assertNotSame(initial, restored)
            assertNotSame(unresolved, restored)
            assertSame(fixture.box, symbols.extractElementFromSymbol(restored.resolveReference().single()))
            assertSame(
                fixture.box,
                symbols.extractElementFromSymbol(
                    references
                        .getReferences(fixture.userType)
                        .single()
                        .resolveReference()
                        .single(),
                ),
            )
        }
    }

    /** Core 不装配 Analysis API；通过公开引用服务发布同一源码中真实类声明的标准 PSI 引用。 */
    private fun createTypeReferenceFixture(
        environment: CangJieCoreEnvironment,
        separateNavigation: Boolean = false,
    ): TypeReferenceFixture {
        val file =
            PsiFileFactory.getInstance(environment.project).createFileFromText(
                "typeProjection.cj",
                CangJieFileType.INSTANCE,
                """
                package projection
                class Box<T> {}
                class Navigation {}
                func accept(value: projection.Box<Int64>): Unit {}
                """.trimIndent(),
                0L,
                true,
            ) as CjFile
        val classes = file.declarations.filterIsInstance<CjClass>()
        val box = classes.single { it.name == "Box" }
        val navigation = classes.single { it.name == "Navigation" }
        val typeReference =
            PsiTreeUtil
                .findChildrenOfType(file, CjTypeReference::class.java)
                .single { it.text == "projection.Box<Int64>" }
        val userType = typeReference.typeElement as CjUserType
        val name = requireNotNull(userType.referenceExpression)
        val provider =
            object : CangJieReferenceProvidersService() {
                override fun getReferences(psiElement: PsiElement): Array<PsiReference> {
                    if (psiElement !is CjSimpleNameExpression || psiElement.parent !is CjUserType || psiElement.referencedName != "Box") {
                        return PsiReference.EMPTY_ARRAY
                    }
                    val declaration =
                        (psiElement.containingFile as CjFile)
                            .declarations
                            .filterIsInstance<CjClass>()
                            .singleOrNull { it.name == psiElement.referencedName }
                    return arrayOf(
                        object : PsiPolyVariantReferenceBase<CjSimpleNameExpression>(psiElement, TextRange(0, psiElement.textLength)) {
                            override fun multiResolve(incompleteCode: Boolean): Array<ResolveResult> {
                                val target = declaration ?: return emptyArray()
                                return arrayOf(CangJieResolveResult(target, if (separateNavigation) navigation else target))
                            }

                            override fun getVariants(): Array<Any> = emptyArray()
                        },
                    )
                }
            }
        environment.projectEnvironment.project.registerService(CangJieReferenceProvidersService::class.java, provider)
        assertSame(provider, CangJieReferenceProvidersService.getInstance(environment.project))
        return TypeReferenceFixture(box, navigation, typeReference, userType, name)
    }

    private data class TypeReferenceFixture(
        val box: CjClass,
        val navigation: CjClass,
        val typeReference: CjTypeReference,
        val userType: CjUserType,
        val name: CjSimpleNameExpression,
    )

    /**
     * 验证单测 application 只在显式写动作内部报告写权限。
     */
    @Test
    fun `unit test application only allows write access inside write action`() {
        withEnvironment { _ ->
            val application = ApplicationManager.getApplication()
            assertTrue(application.isUnitTestMode)
            assertFalse(application.isWriteAccessAllowed)

            application.runWriteAction {
                assertTrue(application.isWriteAccessAllowed)
            }

            assertFalse(application.isWriteAccessAllowed)
        }
    }

    /** 标准服务必须进入真实后处理事务；嵌套调用及异常都应恢复原来的格式化状态。 */
    @Test
    fun `formatter disabled action restores the real postprocess aspect after failure`() {
        withEnvironment { environment ->
            val project = environment.project
            val model = requireNotNull(project.getService(PomModel::class.java))
            val aspect = requireNotNull(model.getModelAspect(PostprocessReformattingAspectImpl::class.java))
            assertSame(aspect, model.getModelAspect(PostprocessReformattingAspect::class.java))
            val manager = requireNotNull(project.getService(CodeStyleManager::class.java))
            assertFalse(aspect.isDisabled)
            val expected = IllegalStateException("formatter action failure")
            val actual =
                assertThrows(IllegalStateException::class.java) {
                    manager.performActionWithFormatterDisabled(
                        Runnable {
                            assertTrue(aspect.isDisabled)
                            manager.performActionWithFormatterDisabled(Runnable { assertTrue(aspect.isDisabled) })
                            assertTrue(aspect.isDisabled)
                            throw expected
                        },
                    )
                }
            assertSame(expected, actual)
            assertFalse(aspect.isDisabled)
        }
    }

    /**
     * 验证 standalone bootstrap 会强制设置 AWT headless 模式。
     */
    @Test
    fun `core environment forces awt headless mode for standalone bootstrap`() {
        withEnvironment { _ ->
            assertSame("true", System.getProperty("java.awt.headless"))
            assertTrue(GraphicsEnvironment.isHeadless())
        }
    }

    /**
     * 验证编译配置可以存储并读取 CJVM 目标平台占位对象。
     */
    @Test
    @OptIn(CompilerConfiguration.Internals::class)
    fun `compiler configuration stores cjvm target platform placeholder`() {
        val configuration = CompilerConfiguration()

        configuration.targetPlatform = CangJiePlatforms.cjvm

        assertSame(CangJiePlatforms.cjvm, configuration.targetPlatform)
    }

    /**
     * 创建 core 测试环境并保证 disposable 在写动作中释放。
     */
    private fun withEnvironment(action: (CangJieCoreEnvironment) -> Unit) {
        val disposable = Disposer.newDisposable("CangJieCoreEnvironmentTest")
        try {
            val environment = CangJieCoreEnvironment.createForTests(disposable)
            action(environment)
        } finally {
            val application = ApplicationManager.getApplication()
            if (application != null) {
                application.runWriteAction {
                    Disposer.dispose(disposable)
                }
            } else {
                Disposer.dispose(disposable)
            }
        }
    }
}
