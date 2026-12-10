@file:OptIn(org.cangnova.cangjie.analysis.api.CaPlatformInterface::class)

package org.cangnova.cangjie.analysis.low.level.api.cfir.file.builder

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.command.CommandProcessor
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.impl.PsiManagerImpl
import com.intellij.psi.impl.file.impl.FileManagerImpl
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieFileBasedDeclarationProvider
import org.cangnova.cangjie.analysis.api.platform.declarations.CangJieCompositeDeclarationProvider
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.parsing.CangJieParserDefinition
import org.cangnova.cangjie.name.CallableId
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.test.testFramework.CjParsingTestCase
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.awt.EventQueue
import org.junit.jupiter.api.Assertions.assertEquals as expectEquals
import org.junit.jupiter.api.Assertions.assertFalse as expectFalse
import org.junit.jupiter.api.Assertions.assertThrows as expectThrows
import org.junit.jupiter.api.Assertions.assertNotSame as expectNotSame
import org.junit.jupiter.api.Assertions.assertSame as expectSame
import org.junit.jupiter.api.Assertions.assertTrue as expectTrue

/** 直接使用平台 PSI/file manager 的 headless 协议，不以 IDE fixture 或合成 valid 标记代替 provider 退役。 */
class MacroSourcePsiGenerationProtocolTest : CjParsingTestCase(
    dataPath = "", fileExt = "cj", fileType = CangJieFileType.INSTANCE, CangJieParserDefinition(),
) {
    @BeforeEach fun setUpFixture() = setUp()
    @AfterEach fun tearDownFixture() = tearDown()

    @Test
    fun droppingCachesDoesNotInventANewPsiGeneration() {
        val file = source("unchanged", 42)
        val virtualFile = requireNotNull(file.virtualFile)
        val bytes = virtualFile.contentsToByteArray()
        val provider = file.viewProvider
        val lease = capture(file)
        ApplicationManager.getApplication().runWriteAction { PsiManager.getInstance(project).dropPsiCaches() }
        ReadAction.run<RuntimeException> {
            expectSame(file, current(virtualFile))
            expectSame(provider, file.viewProvider)
            expectTrue(bytes.contentEquals(virtualFile.contentsToByteArray()))
            lease.requireCurrent()
        }
    }

    @Test
    fun realProviderReloadRevokesTheLeaseBeforeOldIdentifierAccess() {
        val file = source("reload", 42)
        val virtualFile = requireNotNull(file.virtualFile)
        val provider = file.viewProvider
        val bytes = virtualFile.contentsToByteArray()
        val leaf = requireNotNull((file.declarations.single() as CjNamedFunction).nameIdentifier)
        val declarationProvider = CangJieFileBasedDeclarationProvider(file)
        val callableId = CallableId(FqName("sourcegeneration"), Name.identifier("target"))
        val oldDeclaration =
            ReadAction.compute<CjNamedFunction, RuntimeException> {
                declarationProvider.getTopLevelFunctions(callableId).single()
            }
        val lease = capture(file)
        reload(virtualFile)
        ReadAction.run<RuntimeException> {
            val fresh = current(virtualFile)
            expectNotSame(file, fresh)
            expectNotSame(provider, fresh.viewProvider)
            expectSame(fresh, declarationProvider.cangjieFile)
            val freshDeclaration = declarationProvider.getTopLevelFunctions(callableId).single()
            expectSame(fresh.declarations.single(), freshDeclaration)
            expectNotSame(oldDeclaration, freshDeclaration)
            expectTrue(fresh.isValid)
            expectTrue(bytes.contentEquals(virtualFile.contentsToByteArray()))
            var leafWasRead = false
            expectThrows(LLCfirSourcePsiInvalidatedException::class.java) {
                lease.requireCurrent()
                leafWasRead = true
                leaf.text
            }
            expectFalse(leafWasRead)
            expectTrue(capture(fresh).isCurrent())
        }
    }

    /** 同一物理文件中的名称修改必须撤销旧名称索引，而不是只让旧 PSI 对象改名。 */
    @Test
    fun declarationNameIndexFollowsPhysicalPsiEdits() {
        val file = source("renamed", 42)
        val declarationProvider = CangJieFileBasedDeclarationProvider(file)
        val originalId = CallableId(FqName("sourcegeneration"), Name.identifier("target"))
        val renamedId = CallableId(FqName("sourcegeneration"), Name.identifier("renamed"))
        val declaration =
            ReadAction.compute<CjNamedFunction, RuntimeException> {
                declarationProvider.getTopLevelFunctions(originalId).single()
            }
        EventQueue.invokeAndWait {
            CommandProcessor.getInstance().executeCommand(
                project,
                { ApplicationManager.getApplication().runWriteAction { declaration.setName("renamed") } },
                "修改声明索引测试名称",
                null,
            )
        }
        ReadAction.run<RuntimeException> {
            expectTrue(declarationProvider.getTopLevelFunctions(originalId).isEmpty())
            expectSame(declaration, declarationProvider.getTopLevelFunctions(renamedId).single())
            expectEquals(setOf(renamedId.callableName), declarationProvider.getTopLevelCallableNamesInPackage(renamedId.packageName))
        }
    }

    /** 分类索引保留重载和重定义，修改及 reload 后所有查询仍返回当前文件的真实 PSI。 */
    @Test
    fun classifiedDeclarationIndexKeepsAllEntriesAcrossEditsAndReload() {
        val file =
            createPsiFile(
                "classified",
                """
                package sourcegeneration
                class Box {}
                // 重定义是负例；索引必须保留两个声明，供后续诊断检查器判断。
                type Shared = Int64
                type Shared = Bool
                func target(value: Int64): Int64 { return value }
                func target(value: Bool): Bool { return value }
                let (left, right) = (1, 2)
                """.trimIndent(),
            ) as CjFile
        val provider = CangJieFileBasedDeclarationProvider(file)
        val packageName = FqName("sourcegeneration")
        val aliasId = ClassId(packageName, Name.identifier("Shared"))
        val renamedId = ClassId(packageName, Name.identifier("Updated"))
        val boxId = ClassId(packageName, Name.identifier("Box"))
        val targetId = CallableId(packageName, Name.identifier("target"))
        val alias =
            ReadAction.compute<CjTypeAlias, RuntimeException> {
                val expectedAliases = file.declarations.filterIsInstance<CjTypeAlias>()
                expectEquals(2, expectedAliases.size)
                val aliases = provider.getAllTypeAliasesByClassId(aliasId).toList()
                expectedAliases.zip(aliases).forEach { (expected, actual) -> expectSame(expected, actual) }
                expectEquals(2, aliases.size)
                expectSame(file.declarations.filterIsInstance<CjTypeStatement>().single(), provider.getAllClassesByClassId(boxId).single())
                expectSame(aliases.first(), provider.getClassLikeDeclarationByClassId(aliasId))
                expectEquals(2, provider.getTopLevelFunctions(targetId).size)
                expectEquals(
                    listOf("target", "left", "right").map(Name::identifier),
                    provider.getTopLevelCallableNamesInPackage(packageName).toList(),
                )
                val left = CallableId(packageName, Name.identifier("left"))
                expectEquals(1, provider.getTopLevelPatternBindings(left).size)
                expectSame(file, provider.getTopLevelCallableFiles(left).single())
                expectThrows(UnsupportedOperationException::class.java) {
                    (provider.getAllTypeAliasesByClassId(aliasId) as MutableCollection<CjTypeAlias>).clear()
                }
                aliases.first()
            }
        EventQueue.invokeAndWait {
            CommandProcessor.getInstance().executeCommand(
                project,
                { ApplicationManager.getApplication().runWriteAction { alias.setName("Updated") } },
                "修改分类声明索引测试名称",
                null,
            )
        }
        ReadAction.run<RuntimeException> {
            expectEquals(1, provider.getAllTypeAliasesByClassId(aliasId).size)
            expectSame(alias, provider.getAllTypeAliasesByClassId(renamedId).single())
            expectEquals(
                setOf("Box", "Shared", "Updated").mapTo(linkedSetOf(), Name::identifier),
                provider.getTopLevelCangJieClassLikeDeclarationNamesInPackage(packageName),
            )
        }
        reload(requireNotNull(file.virtualFile))
        ReadAction.run<RuntimeException> {
            val fresh = provider.getAllTypeAliasesByClassId(renamedId).single()
            expectNotSame(alias, fresh)
            expectSame(provider.cangjieFile, fresh.containingCjFile)
            expectEquals(1, provider.getAllTypeAliasesByClassId(aliasId).size)
            expectEquals(2, provider.getTopLevelFunctions(targetId).size)
        }
    }

    /** 包级投影保留全部同名枚举项与原始 PSI，嵌套 enum 仍属于其类作用域。 */
    @Test
    fun enumConstructorIndexKeepsOwnersAndTopLevelBoundary() {
        val first =
            createPsiFile(
                "firstEnum",
                """
                package sourcegeneration
                enum First { Shared | FirstOnly }
                enum Second { Shared | SecondOnly }
                class Outer { enum Nested { NestedOnly } }
                func Shared(): Int64 { return 1 }
                """.trimIndent(),
            ) as CjFile
        val second =
            createPsiFile(
                "secondEnum",
                "package sourcegeneration\nenum Third { Shared | ThirdOnly }",
            ) as CjFile
        val provider =
            CangJieCompositeDeclarationProvider.create(
                listOf(CangJieFileBasedDeclarationProvider(first), CangJieFileBasedDeclarationProvider(second)),
            )
        val callableId = CallableId(FqName("sourcegeneration"), Name.identifier("Shared"))
        ReadAction.run<RuntimeException> {
            val expected =
                (first.declarations + second.declarations)
                    .filterIsInstance<CjEnum>()
                    .flatMap(CjEnum::constructor)
                    .filter { it.name == "Shared" }
            expectEquals(3, expected.size)
            val actual = provider.getTopLevelEnumConstructors(callableId).toList()
            expectEquals(expected.size, actual.size)
            expected.zip(actual).forEach { (declaration, indexed) -> expectSame(declaration, indexed) }
            expectEquals(
                setOf("Shared", "FirstOnly", "SecondOnly", "ThirdOnly").mapTo(linkedSetOf(), Name::identifier),
                provider.getTopLevelEnumConstructorNamesInPackage(callableId.packageName),
            )
            expectEquals(1, provider.getTopLevelFunctions(callableId).size)
            expectTrue(provider.getTopLevelEnumConstructors(CallableId(callableId.packageName, Name.identifier("NestedOnly"))).isEmpty())
            expectTrue(provider.getTopLevelEnumConstructors(CallableId(FqName("elsewhere"), callableId.callableName)).isEmpty())
            expectTrue(provider.getTopLevelEnumConstructorNamesInPackage(FqName("elsewhere")).isEmpty())
            val memberId = CallableId(ClassId(callableId.packageName, Name.identifier("First")), callableId.callableName)
            expectTrue(provider.getTopLevelEnumConstructors(memberId).isEmpty())
        }
    }

    /** 名称编辑和真实 provider reload 都必须撤销枚举项投影，不能复用旧代 PSI。 */
    @Test
    fun enumConstructorIndexFollowsPhysicalEditsAndReload() {
        val file = createPsiFile("editedEnum", "package sourcegeneration\nenum First { Original | Other }") as CjFile
        val provider = CangJieFileBasedDeclarationProvider(file)
        val originalId = CallableId(FqName("sourcegeneration"), Name.identifier("Original"))
        val renamedId = CallableId(originalId.packageName, Name.identifier("Renamed"))
        val original =
            ReadAction.compute<CjEnumConstructor, RuntimeException> {
                provider.getTopLevelEnumConstructors(originalId).single()
            }
        EventQueue.invokeAndWait {
            CommandProcessor.getInstance().executeCommand(
                project,
                { ApplicationManager.getApplication().runWriteAction { original.setName("Renamed") } },
                "修改枚举项索引测试名称",
                null,
            )
        }
        ReadAction.run<RuntimeException> {
            expectTrue(provider.getTopLevelEnumConstructors(originalId).isEmpty())
            expectSame(original, provider.getTopLevelEnumConstructors(renamedId).single())
            expectEquals(
                setOf("Renamed", "Other").mapTo(linkedSetOf(), Name::identifier),
                provider.getTopLevelEnumConstructorNamesInPackage(originalId.packageName),
            )
        }
        reload(requireNotNull(file.virtualFile))
        ReadAction.run<RuntimeException> {
            val fresh = provider.getTopLevelEnumConstructors(renamedId).single()
            expectNotSame(original, fresh)
            expectSame(provider.cangjieFile, fresh.containingCjFile)
            expectTrue(provider.getTopLevelEnumConstructors(originalId).isEmpty())
        }
    }

    @Test
    fun reloadingOnlyTheSecondFileRevokesTheAlreadyReadCohort() {
        val first = source("first", 40)
        val second = source("second", 2)
        val firstFile = requireNotNull(first.virtualFile)
        val secondFile = requireNotNull(second.virtualFile)
        val firstProvider = first.viewProvider
        val secondProvider = second.viewProvider
        val firstBytes = firstFile.contentsToByteArray()
        val secondBytes = secondFile.contentsToByteArray()
        val secondLeaf = requireNotNull((second.declarations.single() as CjNamedFunction).nameIdentifier)
        val cohort = capture(first, second)
        ReadAction.run<RuntimeException> {
            cohort.requireCurrent()
            expectTrue(first.text.contains("return 40"))
        }
        reload(secondFile)
        ReadAction.run<RuntimeException> {
            expectSame(first, current(firstFile))
            expectSame(firstProvider, first.viewProvider)
            val freshSecond = current(secondFile)
            expectNotSame(second, freshSecond)
            expectNotSame(secondProvider, freshSecond.viewProvider)
            expectTrue(firstBytes.contentEquals(firstFile.contentsToByteArray()))
            expectTrue(secondBytes.contentEquals(secondFile.contentsToByteArray()))
            var leafWasRead = false
            expectThrows(LLCfirSourcePsiInvalidatedException::class.java) {
                cohort.requireCurrent()
                leafWasRead = true
                secondLeaf.text
            }
            expectFalse(leafWasRead)
            expectTrue(capture(first, freshSecond).isCurrent())
        }
    }

    @Test
    fun identicalNonPhysicalCopiesKeepDistinctPsiOwners() {
        val physical = source("copies", 42)
        val first = physical.copy() as CjFile
        val second = physical.copy() as CjFile
        expectFalse(first.isPhysical || second.isPhysical)
        expectNotSame(first, second)
        expectEquals(first.text, second.text)
        val firstProvider = CangJieFileBasedDeclarationProvider(first)
        val secondProvider = CangJieFileBasedDeclarationProvider(second)
        val cohort = capture(first, second)
        ReadAction.run<RuntimeException> {
            expectSame(first, firstProvider.cangjieFile)
            expectSame(second, secondProvider.cangjieFile)
            expectSame(first, cohort.files[0])
            expectSame(second, cohort.files[1])
            cohort.requireCurrent()
        }
    }

    private fun source(name: String, value: Int): CjFile {
        val file = createPsiFile(name, "package sourcegeneration\nfunc target(): Int64 { return $value }") as CjFile
        expectTrue(file.isPhysical)
        ReadAction.run<RuntimeException> { expectSame(file, current(requireNotNull(file.virtualFile))) }
        return file
    }

    private fun current(file: VirtualFile): CjFile = requireNotNull(PsiManager.getInstance(project).findFile(file)) as CjFile

    private fun capture(vararg files: CjFile): LLCfirSourcePsiGeneration =
        ReadAction.compute<LLCfirSourcePsiGeneration, RuntimeException> {
            LLCfirSourcePsiGeneration.capture(files.toList())
        }

    /** 使用实际平台 file manager 撤销 provider，保留 VirtualFile 和源码 bytes。 */
    private fun reload(file: VirtualFile) {
        ApplicationManager.getApplication().runWriteAction {
            val fileManager = (PsiManager.getInstance(project) as PsiManagerImpl).fileManager as FileManagerImpl
            fileManager.forceReload(file)
        }
    }
}
