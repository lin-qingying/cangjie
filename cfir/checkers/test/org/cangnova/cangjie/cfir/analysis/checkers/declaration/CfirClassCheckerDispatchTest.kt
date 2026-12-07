@file:OptIn(org.cangnova.cangjie.cfir.analysis.CheckersComponentInternal::class)

package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.analysis.checkers.CommonDeclarationCheckers
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 名义声明与类型别名共享 classifier 检查，但只有实际类体拥有成员、继承和初始化检查。 */
class CfirClassCheckerDispatchTest {
    @Test
    fun allNominalKindsHaveARealClassParentWhileTypeAliasesRemainClassifiers() {
        val classParent = CfirClassDeclaration::class.java
        val nominalKinds =
            listOf(CfirClass::class.java, CfirStruct::class.java, CfirInterface::class.java, CfirEnum::class.java)
        for (nominalKind in nominalKinds) {
            assertTrue(classParent.isAssignableFrom(nominalKind), "$nominalKind 必须继承真实的名义声明父层。")
        }
        assertFalse(classParent.isAssignableFrom(CfirTypeAlias::class.java), "typealias 不拥有独立类体。")
    }

    @Test
    fun productionRegistryKeepsClassBodyChecksOutOfTypeAliases() {
        assertClassAndAliasSeparation(CommonDeclarationCheckers)
    }

    @Test
    fun composedRegistryPreservesClassAndAliasOwnership() {
        val composed = ComposedDeclarationCheckers { true }
        composed.register(CommonDeclarationCheckers)
        assertClassAndAliasSeparation(composed)
    }

    private fun assertClassAndAliasSeparation(registry: DeclarationCheckers) {
        val nominalChecks: Set<CfirDeclarationChecker<*>> = registry.allClassCheckers.toSet()
        val aliasChecks: Set<CfirDeclarationChecker<*>> = registry.allTypeAliasCheckers.toSet()
        val sharedChecks: List<CfirDeclarationChecker<*>> =
            registry.basicDeclarationCheckers.toList() +
                registry.memberDeclarationCheckers.toList() +
                registry.classLikeCheckers.toList()
        for (checker in sharedChecks) {
            assertTrue(checker in nominalChecks, "名义声明不能遗漏共享声明检查 $checker。")
            assertTrue(checker in aliasChecks, "类型别名不能遗漏共享声明检查 $checker。")
        }

        for (checker in listOf(CfirOverrideChecker, CfirSupertypesChecker, CfirClassLikeInitializationChecker)) {
            assertTrue(checker in nominalChecks, "真实类体必须保留 $checker。")
            assertFalse(checker in aliasChecks, "类型别名不能接受类体检查 $checker。")
        }
        val aliasSpecificCheckers =
            listOf(
                CfirTypeAliasAccessChecker,
                CfirTypeAliasCycleChecker,
                CfirTypeAliasExpandedTypeChecker,
                CfirTypeAliasUnusedTypeParameterChecker,
            )
        for (checker in aliasSpecificCheckers) {
            assertTrue(checker in aliasChecks, "类型别名必须保留自身检查 $checker。")
            assertFalse(checker in nominalChecks, "名义声明不能接受类型别名检查 $checker。")
        }

        val fileChecks: Set<CfirDeclarationChecker<*>> = registry.allFileCheckers.toSet()
        val extendChecks: Set<CfirDeclarationChecker<*>> = registry.allExtendCheckers.toSet()
        assertTrue(CfirFileFunctionGroupPreCheckChecker in fileChecks, "包级函数组必须由真实文件入口检查。")
        assertTrue(CfirClassFunctionGroupPreCheckChecker in nominalChecks, "名义成员函数组必须由真实类体入口检查。")
        assertTrue(CfirExtendFunctionGroupPreCheckChecker in extendChecks, "扩展成员函数组必须由真实 extend 入口检查。")
        val functionGroupCheckers =
            listOf(
                CfirFileFunctionGroupPreCheckChecker,
                CfirClassFunctionGroupPreCheckChecker,
                CfirExtendFunctionGroupPreCheckChecker,
            )
        for (checker in functionGroupCheckers) {
            assertFalse(checker in aliasChecks, "typealias 没有函数组，不能取得 $checker。")
        }

        assertEquals(registry.allClassCheckers.size, nominalChecks.size, "每个名义声明检查器只能执行一次。")
        assertEquals(registry.allTypeAliasCheckers.size, aliasChecks.size, "每个类型别名检查器只能执行一次。")
    }
}
