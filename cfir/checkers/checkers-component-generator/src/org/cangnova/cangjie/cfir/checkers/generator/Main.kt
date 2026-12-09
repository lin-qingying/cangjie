/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.cfir.checkers.generator

import org.cangnova.cangjie.cfir.checkers.generator.diagnostics.DIAGNOSTICS_LIST
import org.cangnova.cangjie.cfir.checkers.generator.diagnostics.model.ErrorListDiagnosticListRenderer
import org.cangnova.cangjie.cfir.checkers.generator.diagnostics.model.generateDiagnostics
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.expressions.*
import org.cangnova.cangjie.cfir.types.*
import java.io.File

/**
 * checker 与诊断生成器命令行入口。
 */
fun main(args: Array<String>) {
    val basePackage = "org.cangnova.cangjie.cfir.analysis"
    val packageName = "$basePackage.diagnostics"
    val generationPath = args.getOrNull(1)?.let(::File)
    val task = when {
        args.isEmpty() -> "all"
        args[0] == "checkers" || args[0] == "diagnostics" || args[0] == "all" -> args[0]
        else -> "diagnostics"
    }

    if (task == "checkers" || task == "diagnostics" || task == "all") {
        val checkersPath = generationPath ?: File("cfir/checkers/gen")
        val diagnosticsPath = File("cfir/checkers/gen")
        generateCheckersComponents(
            checkersPath,
            "$basePackage.checkers.type",
            "CfirTypeChecker",
            CfirTypeRef::class,
            CfirTypeRef::class,
        ) {
            alias<CfirTypeRef>("TypeRefChecker").let {
                visitAlso<CfirImplicitTypeRef>(it)
                visitAlso<CfirUnresolvedTypeRef>(it)
                visitAlso<CfirUserTypeRef>(it)
                visitAlso<CfirBasicTypeRef>(it)
                visitAlso<CfirParenthesizedTypeRef>(it)
                visitAlso<CfirFunctionTypeRef>(it)
                visitAlso<CfirOptionTypeRef>(it)
                visitAlso<CfirTupleTypeRef>(it)
                visitAlso<CfirVArrayTypeRef>(it)
            }
            alias<CfirResolvedTypeRef>("ResolvedTypeRefChecker").let {
                // CFIR: CfirErrorTypeRef is a subtype of CfirResolvedTypeRef in current tree model,
                // so it should share the same checker entrypoint instead of falling back to visitElement.
                visitAlso<CfirErrorTypeRef>(it)
            }
        }
        if (task == "checkers" || task == "all") {
            generateCheckersComponents(
                checkersPath,
                "$basePackage.checkers.expression",
                "CfirExpressionChecker",
                CfirStatement::class,
                CfirExpression::class,
            ) {
                alias<CfirStatement>("BasicExpressionChecker", false).let {
                    visitAlso<CfirExpression>(it)
                    visitAlso<CfirWrappedExpression>(it)
                    visitAlso<CfirAugmentedAssignment>(it)
                    visitAlso<CfirOptionalExpression>(it)
                    visitAlso<CfirOptionalChainExpression>(it)
                    visitAlso<CfirIfAvailableExpression>(it)
                    visitAlso<CfirBlock>(it)
                    visitAlso<CfirLazyBlock>(it)
                    visitAlso<CfirLazyExpression>(it)
                    visitAlso<CfirPerformExpression>(it)
                    visitAlso<CfirResumeExpression>(it)
                    visitAlso<CfirHandleClause>(it)
                    visitAlso<CfirMatchBranch>(it)
                    visitAlso<CfirCatch>(it)
                    visitAlso<CfirLoopExpression>(it)
                    visitAlso<CfirForInExpression>(it)
                    visitAlso<CfirAnonymousFunctionExpression>(it)
                    visitAlso<CfirArrayLiteral>(it)
                    visitAlso<CfirTupleLiteral>(it)
                    visitAlso<CfirSpawnExpression>(it)
                    visitAlso<CfirSynchronizedExpression>(it)
                    visitAlso<CfirUnsafeExpression>(it)
                    visitAlso<CfirQuoteExpression>(it)
                    visitAlso<CfirInoutArgumentExpression>(it)
                    visitAlso<CfirNamedArgumentExpression>(it)
                    visitAlso<CfirTypeConversion>(it)
                    visitAlso<CfirLetPatternExpression>(it)
                    visitAlso<CfirResolvedQualifier>(it)
                }
                alias<CfirLiteralExpression>("LiteralExpressionChecker")
                alias<CfirStringInterpolation>("StringInterpolationChecker")
                alias<CfirCall>("CallChecker", false)
                alias<CfirFunctionCall>("FunctionCallChecker")
                alias<CfirNamedAccessExpression>("NamedAccessChecker")
                alias<CfirQualifiedAccessExpression>("QualifiedAccessChecker")
                alias<CfirSuperReceiverExpression>("SuperReceiverExpressionChecker")
                alias<CfirAnnotation>("AnnotationChecker")
                alias<CfirAnnotationCall>("AnnotationCallChecker")
                alias<CfirAssignment>("AssignmentChecker")
                alias<CfirIncrementDecrementExpression>("IncrementDecrementExpressionChecker")
                alias<CfirBinaryOp>("BinaryOpChecker")
                alias<CfirComparisonExpression>("ComparisonExpressionChecker")
                alias<CfirTypeOperator>("TypeOperatorChecker")
                alias<CfirIfExpression>("IfExpressionChecker")
                alias<CfirMatchExpression>("MatchExpressionChecker")
                alias<CfirTryExpression>("TryExpressionChecker")
                alias<CfirThrowExpression>("ThrowExpressionChecker")
                alias<CfirReturnExpression>("ReturnExpressionChecker")
                alias<CfirLoopJump>("LoopJumpChecker", false).let {
                    visitAlso<CfirBreakExpression>(it)
                    visitAlso<CfirContinueExpression>(it)
                }
                alias<CfirRangeExpression>("RangeExpressionChecker")
                alias<CfirSubscriptExpression>("SubscriptExpressionChecker")
                alias<CfirErrorExpression>("ErrorExpressionChecker")
            }

            generateCheckersComponents(
                checkersPath,
                "$basePackage.checkers.declaration",
                "CfirDeclarationChecker",
                CfirDeclaration::class,
                CfirDeclaration::class,
            ) {
                alias<CfirDeclaration>("BasicDeclarationChecker").let {
                    visitAlso<CfirCodeFragment>(it)
                }
                alias<CfirMemberDeclaration>("MemberDeclarationChecker", false)
                alias<CfirCallableDeclaration>("CallableDeclarationChecker", false).let {
                    visitAlso<CfirVariable>(it)
                    visitAlso<CfirPatternBindingVariable>(it)
                    // 资源是专用局部变量，仍须经过 callable 的公共声明检查通道。
                    visitAlso<CfirResourceVariable>(it)
                }
                alias<CfirFunction>("FunctionChecker", false).let {
                    visitAlso<CfirMacroDeclaration>(it)
                    visitAlso<CfirFinalizer>(it)
                    // Error functions still carry the complete function
                    // declaration shape and must run the function-level
                    // checkers before any diagnostic traversal fallback.
                    visitAlso<CfirErrorFunction>(it)
                }
                alias<CfirEnumConstructor>("EnumConstructorChecker")
                alias<CfirNamedFunction>("SimpleFunctionChecker")
                alias<CfirProperty>("PropertyChecker")
                alias<CfirClassLikeDeclaration>("ClassLikeChecker", false)
                // checker 集合沿真实 CFIR 父类型组合，typealias 不继承名义类体检查。
                alias<CfirClassDeclaration>("ClassChecker", false).let {
                    visitAlso<CfirClass>(it)
                    visitAlso<CfirInterface>(it)

                    visitAlso<CfirStruct>(it)

                    visitAlso<CfirEnum>(it)


                }
                alias<CfirAnonymousFunction>("AnonymousFunctionChecker")
                alias<CfirPropertyAccessor>("PropertyAccessorChecker")

                alias<CfirConstructor>("ConstructorChecker")
                alias<CfirFile>("FileChecker")
                alias<CfirTypeParameter>("CfirTypeParameterChecker")
                alias<CfirExtend>("ExtendChecker")
                alias<CfirMainFunction>("MainFunctionChecker")
                alias<CfirPatternVariable>("PatternVariableChecker")
                alias<CfirFieldVariable>("FieldVariableChecker")
                alias<CfirTypeAlias>("TypeAliasChecker")
                alias<CfirValueParameter>("ValueParameterChecker")
                alias<CfirInvalidDeclaration>("InvalidDeclarationChecker")
            }
        }

        generateDiagnostics(
            diagnosticsPath,
            packageName,
            DIAGNOSTICS_LIST,
            starImportsToAdd = setOf(
                ErrorListDiagnosticListRenderer.BASE_PACKAGE,
                ErrorListDiagnosticListRenderer.DIAGNOSTICS_PACKAGE,
            ),
        )
        generateNonSuppressibleErrorNamesFile(diagnosticsPath, packageName)
    }
}
