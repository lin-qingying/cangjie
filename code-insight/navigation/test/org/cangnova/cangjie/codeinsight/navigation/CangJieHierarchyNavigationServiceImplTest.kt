package org.cangnova.cangjie.codeinsight.navigation

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.standalone.cfir.test.configurators.CaCfirStandaloneAnalysisApiTestConfigurator
import org.cangnova.cangjie.analysis.test.framework.base.AbstractAnalysisApiExecutionTest
import org.cangnova.cangjie.codeinsight.api.navigation.CangJieHierarchyRelationKind
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjInterface
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjTypeStatement
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 仓颉继承层级与重写导航核心服务的端到端回归测试。
 *
 * 覆盖：
 * - 向上 Go to Super：类继承、接口实现、多级覆盖、省略 `override` 的接口方法、`extend` 实现、`prop` 访问器、`redef` 静态成员；
 * - 向下 Go to Implementations：直接/传递子类、`type` 别名链、`extend T <: I` 及其子类传播、函数重载隔离、存在性早停。
 */
@OptIn(CaExperimentalApi::class)
class CangJieHierarchyNavigationServiceImplTest :
    AbstractAnalysisApiExecutionTest(
        "code-insight/navigation/testData/hierarchy",
    ) {
    override val configurator = CaCfirStandaloneAnalysisApiTestConfigurator

    @Test
    fun hierarchyNavigation(hierarchyNavigation: CjFile) {
        val service = CangJieHierarchyNavigationServiceImpl(hierarchyNavigation.project)
        val scope = GlobalSearchScope.allScope(hierarchyNavigation.project)

        val greeter = findType<CjInterface>(hierarchyNavigation, "Greeter")
        val baseGreeter = findType<CjClass>(hierarchyNavigation, "BaseGreeter")
        val midGreeter = findType<CjClass>(hierarchyNavigation, "MidGreeter")
        val leafGreeter = findType<CjClass>(hierarchyNavigation, "LeafGreeter")
        val externalHost = findType<CjClass>(hierarchyNavigation, "ExternalHost")
        val subExternalHost = findType<CjClass>(hierarchyNavigation, "SubExternalHost")
        val extendDecl = PsiTreeUtil.findChildrenOfType(hierarchyNavigation, CjExtend::class.java).single()

        // 1. 向上：类型声明的直接父类/接口（不含隐式 Object）
        assertEquals(
            listOf(greeter),
            service.findDirectSuperTargets(baseGreeter).map { it.declaration },
            "BaseGreeter 的直接父类型应为 Greeter",
        )
        assertEquals(
            listOf(baseGreeter),
            service.findDirectSuperTargets(midGreeter).map { it.declaration },
            "通过 typealias 继承的 MidGreeter 直接父类应解析到 BaseGreeter",
        )
        assertEquals(
            listOf(greeter),
            service.findDirectSuperTargets(extendDecl).map { it.declaration },
            "extend ExternalHost <: Greeter 的直接超接口应为 Greeter",
        )
        assertTrue(
            service.findDirectSuperTargets(externalHost).isEmpty(),
            "无显式超类的 ExternalHost 不应暴露隐式 Object",
        )

        // 2. 向上：成员函数 / 属性 / 属性访问器 / extend 实现 / redef 静态方法
        val greeterGreet = findFunc(greeter, "greet")
        val baseGreetString =
            baseGreeter.declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "greet" && it.valueParameters.singleOrNull()?.name == "name" }
        val baseGreetCount =
            baseGreeter.declarations
                .filterIsInstance<CjNamedFunction>()
                .single { it.name == "greet" && it.valueParameters.singleOrNull()?.name == "count" }
        val leafGreet = findFunc(leafGreeter, "greet")
        val extendGreet = findFunc(extendDecl, "greet")

        val baseGreetSupers = service.findDirectSuperTargets(baseGreetString)
        assertEquals(listOf(greeterGreet), baseGreetSupers.map { it.declaration })
        assertEquals(CangJieHierarchyRelationKind.IMPLEMENTS, baseGreetSupers.single().relationKind)

        val leafGreetSupers = service.findDirectSuperTargets(leafGreet)
        assertEquals(listOf(baseGreetString), leafGreetSupers.map { it.declaration })
        assertEquals(CangJieHierarchyRelationKind.OVERRIDES, leafGreetSupers.single().relationKind)

        assertTrue(
            service.findDirectSuperTargets(baseGreetCount).isEmpty(),
            "签名不同的重载 greet(count: Int64) 不应误判为覆盖 Greeter.greet(String)",
        )

        val extendGreetSupers = service.findDirectSuperTargets(extendGreet)
        assertEquals(listOf(greeterGreet), extendGreetSupers.map { it.declaration })
        assertEquals(CangJieHierarchyRelationKind.IMPLEMENTS, extendGreetSupers.single().relationKind)

        // 属性与 getter 访问器
        val greeterLabel = findProp(greeter, "label")
        val baseLabel = findProp(baseGreeter, "label")
        val leafLabel = findProp(leafGreeter, "label")
        assertEquals(listOf(baseLabel), service.findDirectSuperTargets(leafLabel).map { it.declaration })
        val leafLabelGetter = requireNotNull(leafLabel.getter)
        assertEquals(
            listOf(baseLabel),
            service.findDirectSuperTargets(leafLabelGetter).map { it.declaration },
            "属性 getter 访问器应映射到父属性",
        )

        // 3. 向下：直接与传递继承/实现者（含 typealias 与 extend 传播）
        val directGreeterInheritors = collectInheritors(service, greeter, scope, deep = false)
        assertEquals(
            setOf<CjTypeStatement>(baseGreeter, extendDecl),
            directGreeterInheritors.toSet(),
            "Greeter 的直接实现者应包含 BaseGreeter 与 extend ExternalHost",
        )

        val allGreeterInheritors = collectInheritors(service, greeter, scope, deep = true)
        assertTrue(
            allGreeterInheritors.containsAll(listOf(baseGreeter, midGreeter, leafGreeter, extendDecl, subExternalHost)),
            "Greeter 的传递实现者应穿过 typealias 和 extend 到达 LeafGreeter 与 SubExternalHost，实际=$allGreeterInheritors",
        )

        val baseDirectSubtypes = collectInheritors(service, baseGreeter, scope, deep = false)
        assertEquals(
            setOf<CjTypeStatement>(midGreeter),
            baseDirectSubtypes.toSet(),
            "经由 typealias BaseAlias 继承的 MidGreeter 必须被召回",
        )

        assertFalse(
            service.hasInheritors(leafGreeter, scope),
            "非 open 的 LeafGreeter 不应有子类型",
        )
        assertTrue(service.hasInheritors(greeter, scope))

        // 4. 向下：查找成员重写/实现（含重载隔离、跨中间层、extend 实现、属性重写）
        val greeterGreetOverrides = collectOverridingMembers(service, greeterGreet, scope, deep = true)
        assertEquals(
            setOf(baseGreetString, leafGreet, extendGreet),
            greeterGreetOverrides.toSet(),
            "Greeter.greet(String) 的所有重写应包含 BaseGreeter/LeafGreeter/extend，且不包含 greet(Int64)",
        )
        assertFalse(greeterGreetOverrides.contains(baseGreetCount))

        val baseGreetOverrides = collectOverridingMembers(service, baseGreetString, scope, deep = true)
        assertEquals(setOf(leafGreet), baseGreetOverrides.toSet())
        assertTrue(collectOverridingMembers(service, baseGreetCount, scope, deep = true).isEmpty())

        val greeterLabelOverrides = collectOverridingMembers(service, greeterLabel, scope, deep = true)
        val extendLabel = findProp(extendDecl, "label")
        assertEquals(setOf(baseLabel, leafLabel, extendLabel), greeterLabelOverrides.toSet())

        // 静态成员 redef：向上与向下
        val greeterKind = findFunc(greeter, "kind")
        val baseKind = findFunc(baseGreeter, "kind")
        val leafKind = findFunc(leafGreeter, "kind")
        val extendKind = findFunc(extendDecl, "kind")

        val leafKindSupers = service.findDirectSuperTargets(leafKind)
        assertEquals(listOf(baseKind), leafKindSupers.map { it.declaration })
        assertEquals(CangJieHierarchyRelationKind.REDEFS, leafKindSupers.single().relationKind)

        val greeterKindOverrides = collectOverridingMembers(service, greeterKind, scope, deep = true)
        assertEquals(
            setOf(baseKind, leafKind, extendKind),
            greeterKindOverrides.toSet(),
            "Greeter.kind() 静态成员应召回所有 redef 与 extend 实现",
        )

        // 5. 早停契约验证：processor 返回 false 时必须立即终止
        var visitedCount = 0
        val completed =
            service.processOverridingMembers(greeterGreet, scope, deep = true) {
                visitedCount++
                false
            }
        assertFalse(completed, "processor 返回 false 时应早停返回 false")
        assertEquals(1, visitedCount, "命中第一个后即应停止回调")
    }

    private fun collectInheritors(
        service: CangJieHierarchyNavigationServiceImpl,
        typeStatement: CjTypeStatement,
        scope: GlobalSearchScope,
        deep: Boolean,
    ): List<CjTypeStatement> {
        val result = mutableListOf<CjTypeStatement>()
        service.processInheritors(typeStatement, scope, deep) { target ->
            (target.declaration as? CjTypeStatement)?.let(result::add)
            true
        }
        return result
    }

    private fun collectOverridingMembers(
        service: CangJieHierarchyNavigationServiceImpl,
        member: org.cangnova.cangjie.psi.CjDeclaration,
        scope: GlobalSearchScope,
        deep: Boolean,
    ): List<org.cangnova.cangjie.psi.CjDeclaration> {
        val result = mutableListOf<org.cangnova.cangjie.psi.CjDeclaration>()
        service.processOverridingMembers(member, scope, deep) { target ->
            result.add(target.declaration)
            true
        }
        return result
    }

    private inline fun <reified T : CjTypeStatement> findType(
        file: CjFile,
        name: String,
    ): T = PsiTreeUtil.findChildrenOfType(file, T::class.java).single { it.name == name }

    private fun findFunc(
        owner: CjTypeStatement,
        name: String,
    ): CjNamedFunction = owner.declarations.filterIsInstance<CjNamedFunction>().single { it.name == name }

    private fun findProp(
        owner: CjTypeStatement,
        name: String,
    ): CjProperty = owner.declarations.filterIsInstance<CjProperty>().single { it.name == name }
}
