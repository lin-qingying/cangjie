package org.cangnova.cangjie.analysis.low.level.api.cfir

import com.intellij.psi.PsiManager
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.decompiled.psi.BuiltinsVirtualFileProvider
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfir
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.resolveToCfirSymbol
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.configurators.analysisApiCfirSourceTestConfigurator
import org.cangnova.cangjie.analysis.low.level.api.cfir.test.getResolutionFacadeForTest
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjStruct
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.source.psi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * compiled 声明的模块解析必须按“文件所属模块”而不是 use-site module。
 *
 * 用户现场：completion 在临时文件中渲染库构造器参数时，`getModule(declaration, useSiteModule)`
 * 返回临时/source module，searcher 在错误的 session 中查 class-like 符号并抛
 * “We should be able to find a symbol for class-like declaration”。
 */
class CompiledDeclarationModuleResolutionTest :
    AbstractAnalysisApiExecutionTest(
        "analysis/low-level-api-cfir/testData/diagnostics",
    ) {
    override val configurator = analysisApiCfirSourceTestConfigurator(analyseInDependentSession = false)

    /** 源码 facade 查询 CJO 参数类型必须消费反序列化签名，不能创建源码解析产品。 */
    @Test
    fun compiledTypeReferenceFromSourceFacade(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val array = compiledArray(mainFile)
        val parameters = PsiTreeUtil.findChildrenOfType(array, CjConstructor::class.java).flatMap { it.valueParameters }
        assertTrue(parameters.isNotEmpty(), "真实 std.core Array 必须提供构造器参数")
        for (parameter in parameters) {
            val typeReference = requireNotNull(parameter.typeReference)
            val resolvedType = requireNotNull(typeReference.getOrBuildCfir(facade)) as CfirResolvedTypeRef
            val declaration = parameter.resolveToCfirSymbol(facade).cfir as CfirValueParameter
            assertSame(declaration.returnTypeRef, resolvedType, "签名类型必须直接来自该 CJO 声明")
            assertEquals(declaration.returnTypeRef.coneTypeOrNull, resolvedType.coneType)
            assertSame(typeReference, resolvedType.source?.psi)
            assertNotSame(facade.useSiteCfirSession, declaration.moduleData.session, "CJO 签名不能属于源码 use-site session")
        }
    }

    /** CJO 嵌套类型的 T 名称复用其类型引用分发；类型参数符号仍归属二进制声明会话。 */
    @Test
    fun compiledTypeSimpleNameFromSourceFacade(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val array = compiledArray(mainFile)
        val parameterTypes =
            PsiTreeUtil
                .findChildrenOfType(array, CjConstructor::class.java)
                .flatMap { it.valueParameters }
                .mapNotNull { it.typeReference }
        val userType =
            parameterTypes
                .asSequence()
                .flatMap { PsiTreeUtil.findChildrenOfType(it, CjUserType::class.java).asSequence() }
                .first { it.referenceExpression?.referencedName == "T" }
        val expression = requireNotNull(userType.referenceExpression)
        val typeReference = requireNotNull(PsiTreeUtil.getParentOfType(expression, CjTypeReference::class.java))
        val referenceType = requireNotNull(typeReference.getOrBuildCfir(facade)) as CfirResolvedTypeRef
        val simpleNameType = requireNotNull(expression.getOrBuildCfir(facade)) as CfirResolvedTypeRef
        val userTypeResult = requireNotNull(userType.getOrBuildCfir(facade)) as CfirResolvedTypeRef
        assertEquals(referenceType.coneType, simpleNameType.coneType)
        assertEquals(referenceType.coneType, userTypeResult.coneType)
        assertSame(typeReference, referenceType.source?.psi)
        val typeParameter = array.typeParameters.single { it.name == "T" }
        val declaration = typeParameter.resolveToCfirSymbol(facade).cfir as CfirTypeParameter
        assertNotSame(facade.useSiteCfirSession, declaration.moduleData.session)
        assertSame(typeParameter, declaration.source?.psi)
    }

    private fun compiledArray(sourceFile: CjFile): CjStruct {
        val stdCoreFile =
            BuiltinsVirtualFileProvider
                .getInstance()
                .getBuiltinVirtualFiles(sourceFile.project)
                .mapNotNull { PsiManager.getInstance(sourceFile.project).findFile(it) }
                .filterIsInstance<CjFile>()
                .first { it.name.contains("std.core") }
        assertTrue(stdCoreFile.isCompiled, "回归用例必须使用真正的 CJO 二进制 PSI")
        // std.core 同时包含 Array 的原始 struct 与多个 extend；只查询真实声明的完整 ClassId。
        return stdCoreFile.declarations.filterIsInstance<CjStruct>().single { it.getClassId() == StdlibClassIds.Array }
    }

    @Test
    fun compiledDeclarationModuleResolution(mainFile: CjFile) {
        val facade = mainFile.getResolutionFacadeForTest()
        val stdCoreFile = BuiltinsVirtualFileProvider.getInstance().getBuiltinVirtualFiles(mainFile.project)
            .mapNotNull { virtualFile -> PsiManager.getInstance(mainFile.project).findFile(virtualFile) }
            .filterIsInstance<CjFile>()
            .firstOrNull { file -> file.name.contains("std.core") }
        assertNotNull(stdCoreFile, "必须能定位 decompiled std.core PSI")

        val arrayDeclaration = PsiTreeUtil
            .findChildrenOfType(stdCoreFile!!, CjClassLikeDeclaration::class.java)
            .firstOrNull { declaration -> declaration.name == "Array" }
        assertNotNull(arrayDeclaration, "std.core 必须包含 Array 声明")

        val constructor = PsiTreeUtil
            .findChildrenOfType(arrayDeclaration!!, CjConstructor::class.java)
            .first { candidate ->
                PsiTreeUtil.findChildrenOfType(candidate, CjParameter::class.java).isNotEmpty()
            }
        val parameter = PsiTreeUtil
            .findChildrenOfType(constructor, CjParameter::class.java)
            .first()

        // facade 来自 source module（use-site），声明来自 builtins；必须解析到 builtins 模块的符号。
        val symbol = parameter.resolveToCfirSymbol(facade)
        assertNotNull(symbol)
    }
}
