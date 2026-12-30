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

package org.cangnova.cangjie.cfir.builder

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.AstLoadingFilter
import org.cangnova.cangjie.CjPsiSourceFile
import org.cangnova.cangjie.CjSourceKind
import org.cangnova.cangjie.CjmpDeclarationRoleResolver
import org.cangnova.cangjie.annotations.BuiltInAnnotationKind
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirFeaturesDirective
import org.cangnova.cangjie.cfir.CfirFunctionTarget
import org.cangnova.cangjie.cfir.builder.macro.MacroExpressionHeadScanner
import org.cangnova.cangjie.cfir.builder.macro.MacroExpressionHeadSyntax
import org.cangnova.cangjie.cfir.builder.macro.MacroExpressionTextRange
import org.cangnova.cangjie.cfir.builder.macro.MacroPayloadTokenizer
import org.cangnova.cangjie.cfir.copy
import org.cangnova.cangjie.cfir.declarations.CfirBodyPresence
import org.cangnova.cangjie.cfir.declarations.CfirClassKind
import org.cangnova.cangjie.cfir.declarations.CfirCodeFragment
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirFunctionBodyDiagnosticData
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirMemberDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirPackageDirective
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirResourceVariable
import org.cangnova.cangjie.cfir.declarations.CfirTypeConstraintDiagnosticData
import org.cangnova.cangjie.cfir.declarations.CfirTypeConstraintReference
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameterListReference
import org.cangnova.cangjie.cfir.declarations.DEFAULT_STATUS_FOR_STATUSLESS_DECLARATIONS
import org.cangnova.cangjie.cfir.declarations.builder.buildAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildClass
import org.cangnova.cangjie.cfir.declarations.builder.buildCodeFragment
import org.cangnova.cangjie.cfir.declarations.builder.buildConstructor
import org.cangnova.cangjie.cfir.declarations.builder.buildEnum
import org.cangnova.cangjie.cfir.declarations.builder.buildEnumConstructor
import org.cangnova.cangjie.cfir.declarations.builder.buildExtend
import org.cangnova.cangjie.cfir.declarations.builder.buildFieldVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildFinalizer
import org.cangnova.cangjie.cfir.declarations.builder.buildImport
import org.cangnova.cangjie.cfir.declarations.builder.buildInterface
import org.cangnova.cangjie.cfir.declarations.builder.buildInvalidDeclaration
import org.cangnova.cangjie.cfir.declarations.builder.buildMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.builder.buildMacroExpansionDeclaration
import org.cangnova.cangjie.cfir.declarations.builder.buildMainFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildNamedFunction
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirectiveCopy
import org.cangnova.cangjie.cfir.declarations.builder.buildPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildPatternVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildPrimaryConstructor
import org.cangnova.cangjie.cfir.declarations.builder.buildProperty
import org.cangnova.cangjie.cfir.declarations.builder.buildPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.builder.buildResourceVariable
import org.cangnova.cangjie.cfir.declarations.builder.buildStruct
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeAlias
import org.cangnova.cangjie.cfir.declarations.builder.buildTypeParameter
import org.cangnova.cangjie.cfir.declarations.builder.buildValueParameter
import org.cangnova.cangjie.cfir.declarations.cjmpSourceNominalHasDefault
import org.cangnova.cangjie.cfir.declarations.cloneDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.defaultAssignmentSyntaxFacts
import org.cangnova.cangjie.cfir.declarations.enumConstructorPayloadParameterName
import org.cangnova.cangjie.cfir.declarations.exportFacts
import org.cangnova.cangjie.cfir.declarations.functionBodyDiagnosticData
import org.cangnova.cangjie.cfir.declarations.hasGenericNode
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.isLambdaParameterTypeOmitted
import org.cangnova.cangjie.cfir.declarations.parserSettings
import org.cangnova.cangjie.cfir.declarations.parsingDiagnosticPublication
import org.cangnova.cangjie.cfir.declarations.publishParsingDiagnostics
import org.cangnova.cangjie.cfir.declarations.publishParsingFileFacts
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.declarations.typeConstraintDiagnosticData
import org.cangnova.cangjie.cfir.declarations.utils.addDefaultBoundIfNecessary
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
import org.cangnova.cangjie.cfir.expressions.CfirLetPatternExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.CfirLoopExpression
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirPerformExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResumeExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirStatement
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.CfirThrowExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperationKind
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperator
import org.cangnova.cangjie.cfir.expressions.buildThisReceiverExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildAnnotationCall
import org.cangnova.cangjie.cfir.expressions.builder.buildAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildArgumentList
import org.cangnova.cangjie.cfir.expressions.builder.buildArrayLiteral
import org.cangnova.cangjie.cfir.expressions.builder.buildAssignment
import org.cangnova.cangjie.cfir.expressions.builder.buildAugmentedAssignment
import org.cangnova.cangjie.cfir.expressions.builder.buildBinaryOp
import org.cangnova.cangjie.cfir.expressions.builder.buildBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildBreakExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildCatch
import org.cangnova.cangjie.cfir.expressions.builder.buildComparisonExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildContinueExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildErrorExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildForInExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.expressions.builder.buildHandleClause
import org.cangnova.cangjie.cfir.expressions.builder.buildIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildIfExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildInoutArgumentExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildLazyBlock
import org.cangnova.cangjie.cfir.expressions.builder.buildLazyExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildLetPatternExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildLoopExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildMatchBranch
import org.cangnova.cangjie.cfir.expressions.builder.buildMatchExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildOptionalExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildPerformExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildQuoteExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildRangeExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildResumeExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildSpawnExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildStringInterpolation
import org.cangnova.cangjie.cfir.expressions.builder.buildSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildSynchronizedExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildThrowExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTryExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildTupleLiteral
import org.cangnova.cangjie.cfir.expressions.builder.buildTypeConversion
import org.cangnova.cangjie.cfir.expressions.builder.buildTypeOperator
import org.cangnova.cangjie.cfir.expressions.builder.buildUnsafeExpression
import org.cangnova.cangjie.cfir.patterns.CfirCatchPattern
import org.cangnova.cangjie.cfir.patterns.CfirCommandTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildBindingPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildCatchPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildCommandTypePattern
import org.cangnova.cangjie.cfir.patterns.builder.buildConstPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildEnumPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildExpressionPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildOrPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildTuplePattern
import org.cangnova.cangjie.cfir.patterns.builder.buildTypePattern
import org.cangnova.cangjie.cfir.patterns.builder.buildVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildWildcardPattern
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.recordMemberParameterFieldInfo
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildSuperReference
import org.cangnova.cangjie.cfir.references.builder.buildThisReference
import org.cangnova.cangjie.cfir.resolve.constants.CfirFloatConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationMetadataBuilder
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationReplaceCarrier
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationSlotSnapshot
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirReplaceHandle
import org.cangnova.cangjie.cfir.resolve.providers.macro.IfAvailableSurface
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroCallSite
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroFragmentPayload
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroParameterSignature
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroRawOwnerSnapshot
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurface
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceContainerContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceDecl
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceExpr
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceIdGenerator
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceParam
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceScopeContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceSourceRange
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroSurfaceToken
import org.cangnova.cangjie.cfir.resolve.providers.macro.PreMacroCfirFile
import org.cangnova.cangjie.cfir.scopes.CfirScopeProvider
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.cjmpSettings
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.cfir.symbols.CfirAnonymousFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCodeFragmentSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFinalizerSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInvalidDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroExpansionDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMainFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirResourceVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.builder.buildBasicTypeRef
import org.cangnova.cangjie.cfir.types.builder.buildUserTypeRef
import org.cangnova.cangjie.cfir.types.isExposedBuiltinClassifier
import org.cangnova.cangjie.descriptors.Modality
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.descriptors.Visibility
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.name.SpecialNames
import org.cangnova.cangjie.parsing.CjJavaMirrorBodyFacts
import org.cangnova.cangjie.parsing.CjMacroDeclarationPrefix
import org.cangnova.cangjie.parsing.CjMemberBodyFacts
import org.cangnova.cangjie.parsing.CjMemberBodyPolicy
import org.cangnova.cangjie.parsing.CjMemberParsingContext
import org.cangnova.cangjie.parsing.CjParameterGrammar
import org.cangnova.cangjie.parsing.CjParsingSourceBindingScope
import org.cangnova.cangjie.parsing.CjScopeKind
import org.cangnova.cangjie.parsing.CjVariadicParameterRules
import org.cangnova.cangjie.parsing.CjmpModifierDeclarationKind
import org.cangnova.cangjie.parsing.CjmpOverlayFacts
import org.cangnova.cangjie.parsing.cjModifierKindOrNull
import org.cangnova.cangjie.parsing.collectParsingDiagnosticPublication
import org.cangnova.cangjie.parsing.compilationParsingResultOrNull
import org.cangnova.cangjie.parsing.parsedFileFacts
import org.cangnova.cangjie.parsing.parsingSettingsOrNull
import org.cangnova.cangjie.parsing.parsingSourceContextOrNull
import org.cangnova.cangjie.parsing.token
import org.cangnova.cangjie.psi.CjAnnotated
import org.cangnova.cangjie.psi.CjAnnotatedExpression
import org.cangnova.cangjie.psi.CjAnnotation
import org.cangnova.cangjie.psi.CjAnnotationCallingConv
import org.cangnova.cangjie.psi.CjAnnotationOverflowStrategy
import org.cangnova.cangjie.psi.CjAnnotations
import org.cangnova.cangjie.psi.CjAnntationAttrInAttrbute
import org.cangnova.cangjie.psi.CjArrayAccessExpression
import org.cangnova.cangjie.psi.CjBinaryExpression
import org.cangnova.cangjie.psi.CjBinaryExpressionWithTypeRHS
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjBlockCodeFragment
import org.cangnova.cangjie.psi.CjBlockExpression
import org.cangnova.cangjie.psi.CjBreakExpression
import org.cangnova.cangjie.psi.CjBuiltInAnnotation
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjCasePatternElement
import org.cangnova.cangjie.psi.CjCatchClause
import org.cangnova.cangjie.psi.CjClass
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjCodeFragment
import org.cangnova.cangjie.psi.CjCollectionLiteralExpression
import org.cangnova.cangjie.psi.CjCommandTypePattern
import org.cangnova.cangjie.psi.CjConstantExpression
import org.cangnova.cangjie.psi.CjConstantPattern
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjContinueExpression
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDeclarationWithBody
import org.cangnova.cangjie.psi.CjDoWhileExpression
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjEnumPattern
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjExpressionCodeFragment
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFeaturesDirective
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjFinalizer
import org.cangnova.cangjie.psi.CjForExpression
import org.cangnova.cangjie.psi.CjForeignBody
import org.cangnova.cangjie.psi.CjForeignDirective
import org.cangnova.cangjie.psi.CjFunction
import org.cangnova.cangjie.psi.CjIfAvailableExpression
import org.cangnova.cangjie.psi.CjIfExpression
import org.cangnova.cangjie.psi.CjInterface
import org.cangnova.cangjie.psi.CjInvalidDeclaration
import org.cangnova.cangjie.psi.CjIsExpression
import org.cangnova.cangjie.psi.CjLambdaArgument
import org.cangnova.cangjie.psi.CjLambdaExpression
import org.cangnova.cangjie.psi.CjLetExpression
import org.cangnova.cangjie.psi.CjMacroAttr
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjMacroExpression
import org.cangnova.cangjie.psi.CjMacroFragmentContents
import org.cangnova.cangjie.psi.CjMacroTokenPayload
import org.cangnova.cangjie.psi.CjMainFunction
import org.cangnova.cangjie.psi.CjMatchConditionWithExpression
import org.cangnova.cangjie.psi.CjMatchExpression
import org.cangnova.cangjie.psi.CjModifierList
import org.cangnova.cangjie.psi.CjModifierListOwner
import org.cangnova.cangjie.psi.CjNameBasicReferenceExpression
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNodeTypes.BODY
import org.cangnova.cangjie.psi.CjNodeTypes.BOOLEAN_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.CALL_EXPRESSION
import org.cangnova.cangjie.psi.CjNodeTypes.CHARACTER_BYTE_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.CLASS
import org.cangnova.cangjie.psi.CjNodeTypes.CLASS_BODY
import org.cangnova.cangjie.psi.CjNodeTypes.ENUM
import org.cangnova.cangjie.psi.CjNodeTypes.ENUM_BODY
import org.cangnova.cangjie.psi.CjNodeTypes.EXTEND
import org.cangnova.cangjie.psi.CjNodeTypes.FLOAT_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.INTEGER_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.INTERFACE
import org.cangnova.cangjie.psi.CjNodeTypes.INTERFACE_BODY
import org.cangnova.cangjie.psi.CjNodeTypes.MACRO_EXPRESSION
import org.cangnova.cangjie.psi.CjNodeTypes.OPERATION_REFERENCE
import org.cangnova.cangjie.psi.CjNodeTypes.PRIMARY_CONSTRUCTOR
import org.cangnova.cangjie.psi.CjNodeTypes.QUOTE_INTERPOLATE
import org.cangnova.cangjie.psi.CjNodeTypes.QUOTE_PARAMETERS
import org.cangnova.cangjie.psi.CjNodeTypes.REFERENCE_EXPRESSION
import org.cangnova.cangjie.psi.CjNodeTypes.RUNE_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.SECONDARY_CONSTRUCTOR
import org.cangnova.cangjie.psi.CjNodeTypes.SLICE_EXPRESSION
import org.cangnova.cangjie.psi.CjNodeTypes.STRUCT
import org.cangnova.cangjie.psi.CjNodeTypes.UNIT_CONSTANT
import org.cangnova.cangjie.psi.CjNodeTypes.VARIABLE
import org.cangnova.cangjie.psi.CjOptionalChainExpression
import org.cangnova.cangjie.psi.CjOptionalExpression
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjParameterList
import org.cangnova.cangjie.psi.CjParenthesizedExpression
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjPerformExpression
import org.cangnova.cangjie.psi.CjPostfixExpression
import org.cangnova.cangjie.psi.CjPrefixExpression
import org.cangnova.cangjie.psi.CjPrimaryConstructor
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjPsiFactory
import org.cangnova.cangjie.psi.CjPsiUtil
import org.cangnova.cangjie.psi.CjQualifiedExpression
import org.cangnova.cangjie.psi.CjQuoteExpression
import org.cangnova.cangjie.psi.CjQuoteInterpolate
import org.cangnova.cangjie.psi.CjRangeExpression
import org.cangnova.cangjie.psi.CjResumeExpression
import org.cangnova.cangjie.psi.CjReturnExpression
import org.cangnova.cangjie.psi.CjSafeQualifiedExpression
import org.cangnova.cangjie.psi.CjSecondaryConstructor
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.CjSliceExpression
import org.cangnova.cangjie.psi.CjSpawnExpression
import org.cangnova.cangjie.psi.CjStringTemplateEntryWithExpression
import org.cangnova.cangjie.psi.CjStringTemplateExpression
import org.cangnova.cangjie.psi.CjStruct
import org.cangnova.cangjie.psi.CjSuperExpression
import org.cangnova.cangjie.psi.CjSynchronizedExpression
import org.cangnova.cangjie.psi.CjThisExpression
import org.cangnova.cangjie.psi.CjThrowExpression
import org.cangnova.cangjie.psi.CjTryExpression
import org.cangnova.cangjie.psi.CjTryResource
import org.cangnova.cangjie.psi.CjTupleExpression
import org.cangnova.cangjie.psi.CjTuplePattern
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeCodeFragment
import org.cangnova.cangjie.psi.CjTypeParameter
import org.cangnova.cangjie.psi.CjTypeParameterListOwner
import org.cangnova.cangjie.psi.CjTypePattern
import org.cangnova.cangjie.psi.CjTypeReference
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.CjUnsafeExpression
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.CjValueArgument
import org.cangnova.cangjie.psi.CjVarOrEnumPattern
import org.cangnova.cangjie.psi.CjVisitor
import org.cangnova.cangjie.psi.CjWhileExpression
import org.cangnova.cangjie.psi.CjWildcardPattern
import org.cangnova.cangjie.psi.ValueArgument
import org.cangnova.cangjie.psi.getTypeArgumentList
import org.cangnova.cangjie.psi.getTypeArguments
import org.cangnova.cangjie.psi.getTypeReference
import org.cangnova.cangjie.psi.psiUtil.parsedDeclarationModifiersOrNull
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjPsiSourceFileLinesMapping
import org.cangnova.cangjie.source.CjRealSourceElementKind
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.CjSourceElementKind
import org.cangnova.cangjie.source.CjSourceElementOffsetStrategy
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.source.text
import org.cangnova.cangjie.source.toCjPsiSourceElement
import org.cangnova.cangjie.source.withRange
import org.cangnova.cangjie.cfir.expressions.builder.buildErrorExpression as buildErrorExpressionNode
import org.cangnova.cangjie.source.fakeElement as unprojectedFakeElement

/**
 * 声明**所属源文件**的种类。
 *
 * PSI 天然持有文件回指（[CjDeclaration.containingFile]），因此模式不需要经构造参数传递——
 * 与 LightTree 路径（LightTreeRawCfirDeclarationBuilder 的 `sourceKind` 构造参数）形成对照：
 * 两条路径的事实来源同为 [CjFile.sourceKind]，不存在第二个真源。
 */
private val CjDeclaration.sourceKind: CjSourceKind
    get() =
        (containingFile as? CjFile)?.let { file -> file.parsedFileFacts?.sourceKind ?: file.sourceKind }
            ?: CjSourceKind.SOURCE

/**
 * `PSI -> Raw CFIR` 构建器，对齐 Kotlin 的 `PsiRawFirBuilder`。
 * 遍历 PSI 语法树，生成 Raw CFIR 中间表示。
 * 在 `RAW_CFIR` 阶段：
 * - 所有类型引用都保持为 `CfirUserTypeRef`，尚未解析
 * - 所有符号引用都保持为 `CfirNamedReference`，尚未绑定
 * - 不做类型推断和重载解析，这些工作留给 `CFIR_RESOLVE`
 *
 * @property baseScopeProvider PSI raw 构建使用的基础 scope provider。
 * @property bodyBuildingMode body 构建策略，用于普通构建与 lazy body 构建分流。
 */
open class PsiRawCfirBuilder(
    session: CfirSession,
    /** PSI raw 构建使用的基础 scope provider。 */
    @Suppress("unused")
    val baseScopeProvider: CfirScopeProvider = session.cangjieScopeProvider,
    /** body 构建策略，用于普通构建与 lazy body 构建分流。 */
    private val bodyBuildingMode: BodyBuildingMode = BodyBuildingMode.NORMAL,
    /** 当前文件构建代次的私有 metadata；fragment 必须继承宿主事务。 */
    val annotationMetadata: CfirAnnotationMetadataBuilder = CfirAnnotationMetadataBuilder(),
    /** 宏构造快照已建立后，分析期重建只保留 annotation CFIR，不再登记构造元数据。 */
    private val macroSurfaceCollectionMode: MacroSurfaceCollectionMode = MacroSurfaceCollectionMode.CONSTRUCTION,
    /** 原始源码或宏 fragment 的统一 source/token 工厂。 */
    private val sourceElementFactory: CfirRawSourceElementFactory = CfirRawSourceElementFactory.Original(),
) : AbstractRawCfirBuilder<PsiElement>(session) {
    /** 只覆盖 body 构建模式的便捷构造函数。 */
    constructor(
        session: CfirSession,
        bodyBuildingMode: BodyBuildingMode,
        annotationMetadata: CfirAnnotationMetadataBuilder,
    ) : this(
        session = session,
        baseScopeProvider = session.cangjieScopeProvider,
        bodyBuildingMode = bodyBuildingMode,
        annotationMetadata = annotationMetadata,
    )

    /**
     * Macro construction-only surface 累加器（baseline Batch 4b）。
     *
     * 由 [Converter.convertMacroExpression] 在转换每个 `@Foo(...)` 调用时 push 一条
     * [MacroSurfaceExpr]；上层 raw-build 入口经
     * [consumeCollectedMacroSurfaces] 取出列表，并交给
     * `org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles`。
     *
     * expression surface 使用 typed error carrier 作为稳定替换锚点；
     * raw builder 不再为新 macro 调用生成旧 CFIR macro-expression carrier。
     */
    private val collectedMacroSurfaces: MutableList<MacroSurface> = mutableListOf()

    /** 提取并清空当前累加的 macro surface 列表。 */
    fun consumeCollectedMacroSurfaces(): List<MacroSurface> {
        val snapshot = collectedMacroSurfaces.toList()
        collectedMacroSurfaces.clear()
        return snapshot
    }

    // ===== AbstractRawCfirBuilder 抽象方法实现 =====

    /** 所有 PSI raw source 都经同一工厂创建，不在 Analysis getter 中恢复身份。 */
    override fun PsiElement.toSourceElement(): CjSourceElement = toRawSourceElement()

    private fun PsiElement.toUnmappedSourceElement(kind: CjSourceElementKind = CjRealSourceElementKind): CjPsiSourceElement =
        toCjPsiSourceElement(kind)

    private fun PsiElement.toRawSourceElement(
        kind: CjSourceElementKind = CjRealSourceElementKind,
        offsetStrategy: CjSourceElementOffsetStrategy = CjSourceElementOffsetStrategy.Default,
    ): CjSourceElement {
        val raw = toUnmappedSourceElement(kind)
        val ranged =
            if (offsetStrategy is CjSourceElementOffsetStrategy.Custom) {
                raw.withRange(offsetStrategy.startOffset, offsetStrategy.endOffset)
            } else {
                raw
            }
        return sourceElementFactory.createSource(ranged)
    }

    /** default fake 派生仍登记来源；显式 custom range 必须先在未投影坐标中构造。 */
    private fun CjSourceElement.fakeElement(
        kind: CjFakeSourceElementKind,
        offsetStrategy: CjSourceElementOffsetStrategy = CjSourceElementOffsetStrategy.Default,
    ): CjSourceElement = sourceElementFactory.createDerivedSource(this, unprojectedFakeElement(kind, offsetStrategy))

    /** 返回 PSI 节点 element type。 */
    override fun PsiElement.elementType(): IElementType = node.elementType

    /** 返回 PSI 元素源码文本。 */
    override fun PsiElement.asText(): String = text

    /** 当前 body 构建模式；由构造参数初始化，对外只读。 */
    var mode: BodyBuildingMode = bodyBuildingMode
        private set

    /** 在当前 [mode] 下执行 [body]，lazy body 模式会禁止 AST 加载。 */
    private inline fun <T> runOnStubs(crossinline body: () -> T): T =
        when (mode) {
            BodyBuildingMode.NORMAL -> {
                body()
            }

            BodyBuildingMode.LAZY_BODIES -> {
                AstLoadingFilter.disallowTreeLoading<T, Nothing> { body() }
            }
        }

    /** 按当前 [mode] 在立即构建与 lazy 构建之间选择。 */
    private inline fun <T> buildOrLazy(
        build: () -> T,
        noinline lazy: () -> T,
    ): T =
        when (mode) {
            BodyBuildingMode.NORMAL -> build()
            BodyBuildingMode.LAZY_BODIES -> runOnStubs(lazy)
        }

    /** 对位 Kotlin 的表达式惰性入口，调用方用 stub 的存在性标志避免提前读取正文 AST。 */
    private inline fun buildOrLazyExpression(
        sourceElement: CjSourceElement?,
        buildExpression: () -> CfirExpression,
    ): CfirExpression =
        buildOrLazy(buildExpression) {
            buildLazyExpression { source = sourceElement }
        }

    /** 构建 body block；lazy body 模式下返回 lazy block 占位。 */
    private inline fun buildOrLazyBlock(buildBlock: () -> CfirBlock?): CfirBlock? = buildOrLazy(buildBlock) { buildLazyBlock() }

    /** annotation macro surface 附着的语义目标。 */
    private enum class AnnotationSurfaceTarget {
        /** annotation 附着到声明。 */
        DECLARATION,

        /** annotation 附着到参数。 */
        PARAMETER,
    }

    private companion object {
        /**
         * `@IfAvailable` 是 builtin non-macro surface（baseline 第 8 节）：
         * 不送 macro executor，必须在 stable splice 之前 desugar。
         *
         * 名称与 `MacroBuiltinRegistries.DEFAULT.nonMacros` 同源，改动需同步两侧。
         */
        private const val IF_AVAILABLE_ANNOTATION_NAME: String = "IfAvailable"
    }

    // ===== Public API =====

    /** 源文件、惰性子树与宏片段均读取自身 parser 来源，不能按目标包名补授内置身份。 */
    private var sourceBindingScope: CjParsingSourceBindingScope? = null

    protected fun <R> withSourceModuleContext(
        element: PsiElement,
        block: () -> R,
    ): R {
        val previous = sourceBindingScope
        sourceBindingScope = CjParsingSourceBindingScope(element.containingFile as CjFile)
        return try {
            context.withSourceModuleName(
                org.cangnova.cangjie.parsing.CangJieParser
                    .languageModuleNameForContext(element),
                block,
            )
        } finally {
            sourceBindingScope = previous
        }
    }

    private fun sourceBoundParsingFacts(
        facts: org.cangnova.cangjie.parsing.MacroParsingFacts?,
        sourceOwner: PsiElement,
    ): org.cangnova.cangjie.parsing.MacroParsingFacts? {
        if (facts == null) return null
        return facts.copy(declarationPrefix = checkNotNull(sourceBindingScope).bind(facts.declarationPrefix, sourceOwner))
    }

    /**
     * 构建 `CfirFile`，作为文件级入口点。
     */
    fun buildPreMacroCfirFile(file: CjFile): PreMacroCfirFile {
        val cfirFile = buildCfirFile(file)
        return PreMacroCfirFile(
            cfirFile,
            consumeCollectedMacroSurfaces(),
            annotationMetadata,
            checkNotNull(cfirFile.parsingDiagnosticPublication),
            checkNotNull(cfirFile.parserSettings),
        )
    }

    /** 只构造私有 raw 图，metadata 仍由调用方持有的事务拥有。 */
    fun buildCfirFile(file: CjFile): CfirFile {
        // PSI 路径的 raw 构建耗时：宿主注册观察者时才取单调时钟，否则直接构建。
        val observer = baseSession.rawBuildTimingObserverOrNull
        val result =
            observer.measureRawBuild(CfirRawBuildSource.PSI, CfirRawBuildStage.CONVERT, mode) {
                runOnStubs {
                    withSourceModuleContext(file) { file.accept(Visitor(), null) as CfirFile }
                }
            }
        if (mode == BodyBuildingMode.NORMAL) {
            val product = file.compilationParsingResultOrNull()
            if (product == null) {
                result.publishParsingDiagnostics(file.collectParsingDiagnosticPublication(), checkNotNull(file.parsingSettingsOrNull()))
            } else {
                product.requireConsistentInput()
                result.publishParsingDiagnostics(product.diagnosticPublication, product.actualInputSeed.settings)
            }
        }
        return result
    }

    // ===== Visitor（私有访问器类型，对齐 Kotlin 的 PsiRawFirBuilder.Visitor）=====

    /** PSI visitor 分派器实例。 */
    private val visitor = Visitor()

    /** 从通用 PSI 元素构建 CFIR 元素。 */
    override fun buildElement(element: PsiElement): CfirElement {
        val cjElement =
            element as? CjElement
                ?: error("Expected CjElement but was ${element::class.qualifiedName}")
        return withSourceModuleContext(element) {
            cjElement.accept(visitor, null)
                ?: error("Unsupported PSI element: ${element::class.qualifiedName}")
        }
    }

    /** 从通用 PSI 元素构建 CFIR 文件。 */
    override fun buildFile(file: PsiElement): CfirFile {
        val cjFile = file as? CjFile ?: error("Expected CjFile but was ${file::class.qualifiedName}")
        return buildCfirFile(cjFile)
    }

    /** 从通用 PSI 元素构建 CFIR 声明。 */
    override fun buildDeclaration(declaration: PsiElement): CfirDeclaration {
        val cjDeclaration =
            declaration as? CjDeclaration
                ?: error("Expected CjDeclaration but was ${declaration::class.qualifiedName}")
        return withSourceModuleContext(cjDeclaration) { visitor.convertDeclaration(cjDeclaration) }
    }

    /**
     * 声明片段沿文件声明收集入口转换，保留宏包装、前置注解及声明本身的唯一归属。
     * 当前 replacement slot 接受一个声明；数量不符交由片段解析器报告失败。
     */
    fun buildDeclarationFragment(
        file: CjFile,
        ownerSnapshot: MacroRawOwnerSnapshot,
    ): CfirDeclaration? =
        withSourceModuleContext(file) {
            context.withMacroOwner(ownerSnapshot) {
                visitor.withMacroFragmentRootVisibility(ownerSnapshot.generatedDeclarationVisibility) {
                    visitor.convertFileDeclarations(file).map { it.bindMacroFragmentOwner() }.singleOrNull()
                }
            }
        }

    /**
     * 转换原生 macro fragment 的全部直接语法根，按 parser 顺序保留各自类型。
     * 片段根不经过文件收集器，参数签名和 owner 继续使用真实替换槽快照。
     */
    fun buildMacroFragmentPayload(
        contents: CjMacroFragmentContents,
        ownerSnapshot: MacroRawOwnerSnapshot,
    ): MacroFragmentPayload? =
        withSourceModuleContext(contents) {
            val entryRole = requireNotNull(contents.parsingInfo.entryFileRole) { "Macro fragment has no verified entry role." }
            val targetContext =
                baseSession.cjmpSettings
                    .toParsingContext(baseSession.languageVersionSettings)
                    .copy(initialFileRole = entryRole)
            val parsedContext = contents.parsingInfo.parsingContext as? org.cangnova.cangjie.parsing.CjmpParsingContext.Compilation
            require(parsedContext?.copy(initialFileRole = entryRole) == targetContext) {
                "Macro fragment must be parsed in the target session context before raw construction."
            }
            context.withMacroOwner(ownerSnapshot) {
                val convertedRoots = mutableListOf<MacroFragmentPayload.Root>()
                for ((index, root) in contents.roots.withIndex()) {
                    val converted =
                        when (root) {
                            is CjParameter -> {
                                val signature =
                                    ownerSnapshot.signature as? MacroParameterSignature.Declaration
                                        ?: return@withMacroOwner null
                                MacroFragmentPayload.Root.Parameter(
                                    index,
                                    visitor.convertValueParameter(root, signature.owner, signature),
                                )
                            }

                            is CjDeclaration -> {
                                MacroFragmentPayload.Root.Declaration(
                                    index,
                                    visitor
                                        .withMacroFragmentRootVisibility(ownerSnapshot.generatedDeclarationVisibility) {
                                            visitor.convertDeclaration(root)
                                        }.bindMacroFragmentOwner(),
                                )
                            }

                            is CjExpression -> {
                                MacroFragmentPayload.Root.Expression(
                                    index,
                                    visitor.convertExpression(root),
                                )
                            }

                            else -> {
                                return@withMacroOwner null
                            }
                        }
                    convertedRoots += converted
                }
                MacroFragmentPayload(convertedRoots, contents.parsingInfo)
            }
        }

    /** 解析文件级宏输出，保留 parser 返回的直接声明顺序。 */
    fun buildDeclarationFragmentInPackage(
        file: CjFile,
        packageFqName: FqName,
    ): List<CfirDeclaration> =
        withSourceModuleContext(file) {
            withPackageContext(packageFqName) { visitor.convertFileDeclarations(file) }
        }

    /** 从通用 PSI 元素构建 CFIR 表达式。 */
    override fun buildExpression(expression: PsiElement): CfirExpression {
        val cjExpression =
            expression as? CjExpression
                ?: error("Expected CjExpression but was ${expression::class.qualifiedName}")
        return withSourceModuleContext(cjExpression) { visitor.convertExpression(cjExpression) }
    }

    /**
     * Macro expression fragment reparse 入口。
     */
    fun buildExpressionFragment(
        expression: CjExpression,
        ownerSnapshot: MacroRawOwnerSnapshot,
    ): CfirExpression =
        withSourceModuleContext(expression) {
            context.withMacroOwner(ownerSnapshot) {
                visitor.convertExpression(expression)
            }
        }

    /**
     * Macro parameter fragment reparse 入口。
     *
     * 参数 fragment 必须复用原宿主 callable symbol；不能通过临时 wrapper
     * 函数生成新的 containing symbol 后再放回原函数参数列表。
     */
    fun buildValueParameterFragment(
        parameter: CjParameter,
        ownerSnapshot: MacroRawOwnerSnapshot,
    ): CfirValueParameter =
        withSourceModuleContext(parameter) {
            context.withMacroOwner(ownerSnapshot) {
                val signature = checkNotNull(ownerSnapshot.signature) { "A parameter fragment must have its actual signature owner." }
                require(signature is MacroParameterSignature.Declaration) { "Lambda parameters have no declaration macro grammar." }
                visitor.convertValueParameter(parameter, signature.owner, signature)
            }
        }

    /**
     * Macro custom annotation fragment reparse 入口。
     *
     * 只构造 annotation payload，不借用参数或声明 fragment 包装，确保
     * `CUSTOM_ANNOTATION` 消费的是 annotation slot snapshot 的完整语法。
     */
    fun buildAnnotationCallFragment(
        annotation: CjAnnotation,
        containingSymbol: CfirBasedSymbol<*>,
        ownerSnapshot: MacroRawOwnerSnapshot,
        sourceOverride: CjSourceElement? = null,
        argumentListSourceOverride: CjSourceElement? = null,
    ): CfirAnnotationCall =
        withSourceModuleContext(annotation) {
            context.withMacroOwner(ownerSnapshot) {
                val sourceOffsetDelta = sourceOffsetDelta(sourceOverride, annotation)
                visitor.convertAnnotationCall(
                    annotation = annotation,
                    containingSymbol = containingSymbol,
                    sourceOverride = sourceOverride,
                    typeRefOverride =
                        annotation.typeReference?.let {
                            visitor.buildAnnotationTypeRef(it, sourceOffsetDelta)
                        },
                    calleeReferenceSourceOverride =
                        (annotation.typeReference?.typeElement as? CjUserType)
                            ?.referenceExpression
                            ?.shiftedBy(sourceOffsetDelta)
                            ?: sourceOverride,
                    argumentListSourceOverride = argumentListSourceOverride,
                    macroAttributeOverride = PsiTreeUtil.findChildOfType(annotation, CjMacroAttr::class.java),
                )
            }
        }

    /** 使用 [symbol] 创建 source declaration，并保持符号与声明的类型关系。 */
    private inline fun <D : CfirDeclaration, S : CfirBasedSymbol<D>> buildSourceDeclaration(
        symbol: S,
        builder: (S) -> D,
    ): D {
        val declaration = builder(symbol)
        return declaration
    }

    /**
     * Visitor 负责把 PSI 节点分派转换为 CFIR 节点。
     * 对齐 Kotlin 的 `PsiRawFirBuilder.Visitor : KtVisitor<FirElement, FirElement?>`。
     */
    protected open inner class Visitor : CjVisitor<CfirElement, CfirElement?>() {
        /** 仅声明宏片段的直接声明继承 carrier 默认可见性。 */
        private var macroFragmentRootVisibility: Visibility? = null
        private var declarationConversionDepth: Int = 0

        fun <R> withMacroFragmentRootVisibility(
            visibility: Visibility?,
            block: () -> R,
        ): R {
            val previous = macroFragmentRootVisibility
            macroFragmentRootVisibility = visibility
            return try {
                block()
            } finally {
                macroFragmentRootVisibility = previous
            }
        }

        /** 原样对位 Kotlin Visitor.convertElement；replacement 沿实际 PSI accept 分派至覆写方法。 */
        fun convertElement(
            element: CjElement,
            original: CfirElement? = null,
        ): CfirElement? = element.accept(this, original)

        /** 构建文件节点。 */
        override fun visitCjFile(
            file: CjFile,
            data: CfirElement?,
        ): CfirElement {
            // 片段在其真实宿主包中求值；仓颉 internal 可见性依赖包，不能用无 package 的片段 root。
            val contextFile =
                (file as? CjCodeFragment)?.context?.let { context ->
                    (context as? CjFile) ?: context.containingFile as? CjFile
                }
            val effectivePackage = contextFile?.packageFqName ?: file.packageFqName
            return withPackageContext(effectivePackage) {
                val symbol = CfirFileSymbol()
                buildSourceDeclaration(symbol) { fileSymbol ->
                    buildFile {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = file.toRawSourceElement()
                        this.symbol = fileSymbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = CfirDeclarationAttributes.EMPTY
                        name = file.name
                        sourceFile = CjPsiSourceFile(file)
                        sourceFileLinesMapping = CjPsiSourceFileLinesMapping(file)
                        featuresDirective = file.featuresDirective?.let { convertFeaturesDirective(it, fileSymbol) }
                        val parsedPackage = buildPackageDirective(file.packageDirective)
                        packageDirective =
                            if (contextFile == null) {
                                parsedPackage
                            } else {
                                buildPackageDirectiveCopy(parsedPackage) {
                                    packageFqName = effectivePackage
                                }
                            }
                        imports.addAll(this@PsiRawCfirBuilder.buildImports(file))
                        if (file is CjCodeFragment) {
                            declarations.add(convertCodeFragment(file))
                        } else {
                            declarations.addAll(convertFileDeclarations(file))
                        }
                    }.also { rawFile ->
                        // code fragment 没有独立文件角色；完整文件必须由 parser 发布事实。
                        val facts =
                            if (file is CjCodeFragment) {
                                file.parsedFileFacts
                            } else {
                                checkNotNull(file.parsedFileFacts) { "File parser must publish syntax facts before raw construction." }
                            }
                        if (facts != null) {
                            rawFile.publishParsingFileFacts(
                                facts,
                                checkNotNull(file.parsingSourceContextOrNull()) {
                                    "A source raw file requires its actual published parser input."
                                },
                            )
                        }
                    }
                }
            }
        }

        /** 构建声明节点。 */
        override fun visitDeclaration(
            dcl: CjDeclaration,
            data: CfirElement?,
        ): CfirElement = convertDeclaration(dcl)

        /** 构建表达式节点。 */
        override fun visitExpression(
            expression: CjExpression,
            data: CfirElement?,
        ): CfirElement = convertExpression(expression)

        // 声明、表达式、类型、annotation、pattern 转换共用该实际 Visitor，避免丢失指定声明的覆写分派。

        /** 将文件前导 `features` directive 转换为独立 CFIR metadata 节点。 */
        fun convertFeaturesDirective(
            psi: CjFeaturesDirective,
            containingSymbol: CfirBasedSymbol<*>,
        ): CfirFeaturesDirective =
            buildFeaturesDirective {
                source = psi.toRawSourceElement()
                annotations.addAll(
                    psi.annotationEntries.map { annotation ->
                        convertAnnotationCall(annotation, containingSymbol)
                    },
                )
                featureIds.addAll(psi.featureIds)
            }

        // ===== 声明转换 =====

        /** 转换文件中的顶层声明与顶层 macro declaration surface。 */
        fun convertFileDeclarations(file: CjFile): List<CfirDeclaration> {
            return buildList {
                for (child in file.children) {
                    when (child) {
                        is CjPackageDirective -> {
                            Unit
                        }

                        is CjDeclaration -> {
                            add(convertDeclaration(child))
                        }

                        is CjForeignDirective -> {
                            // The official parser clones annotations written before
                            // `foreign { ... }` onto every function in the block.
                            // The PSI node keeps that prefix on the foreign directive,
                            // so CFIR must perform the same declaration-level clone
                            // before the functions enter the file declaration list.
                            val foreignBlockAnnotations = child.annotationEntries
                            child.body?.children?.forEach { foreignElement ->
                                val declaration =
                                    when (foreignElement) {
                                        is CjDeclaration -> {
                                            convertDeclaration(foreignElement)
                                        }

                                        is CjMacroExpression -> {
                                            convertMacroDeclarationListEntry(foreignElement)
                                                ?: return@forEach
                                        }

                                        else -> {
                                            return@forEach
                                        }
                                    }
                                if (foreignBlockAnnotations.isNotEmpty()) {
                                    val inheritedAnnotations =
                                        foreignBlockAnnotations.map { annotation ->
                                            convertAnnotationCall(annotation, declaration.symbol)
                                        }
                                    declaration.replaceAnnotations(inheritedAnnotations + declaration.annotations)
                                }
                                add(declaration)
                            }
                        }

                        is CjMacroExpression -> {
                            convertMacroDeclarationListEntry(child)?.let(::add)
                        }
                    }
                }
            }
        }

        /** 转换 IDE code fragment，按 fragment 类型构造对应的 raw block。 */
        fun convertCodeFragment(file: CjCodeFragment): CfirCodeFragment {
            val symbol = CfirCodeFragmentSymbol()
            return buildCodeFragment {
                resolvePhase = CfirResolvePhase.RAW_CFIR
                source = file.toRawSourceElement()
                moduleData = baseModuleData
                origin = CfirDeclarationOrigin.Source
                attributes = CfirDeclarationAttributes.EMPTY
                this.symbol = symbol
                block = buildOrLazyBlock {
                    withContainerSymbol(symbol) {
                        withLocalContext {
                            when (file) {
                                is CjExpressionCodeFragment -> {
                                    val expression = file.getContentElement()
                                    if (expression != null) {
                                        buildBlock {
                                            // 与 Kotlin SingleExpressionBlock 一致，合成容器不能抢占真实调用的 PSI 映射。
                                            source =
                                                expression.toRawSourceElement().fakeElement(CjFakeSourceElementKind.SingleExpressionBlock)
                                            statements.add(convertExpression(expression))
                                        }
                                    } else {
                                        buildBlock {
                                            source = file.toRawSourceElement()
                                        }
                                    }
                                }

                                is CjBlockCodeFragment -> {
                                    convertBlock(file.getContentElement())
                                }

                                is CjTypeCodeFragment -> {
                                    buildBlock {
                                        source = file.getContentElement()?.toRawSourceElement()
                                            ?: file.toRawSourceElement()
                                    }
                                }

                                else -> {
                                    error("Unexpected code fragment type: ${file::class}")
                                }
                            }
                        }
                    }
                } ?: buildBlock {
                    source = file.toRawSourceElement()
                }
            }
        }

        /** 按 PSI 声明具体类型分派为对应 raw CFIR 声明。 */
        fun convertDeclaration(psi: CjDeclaration): CfirDeclaration = convertDeclaration(psi, emptyList())

        private fun convertDeclaration(
            psi: CjDeclaration,
            annotationWrappers: List<CjMacroExpression>,
        ): CfirDeclaration {
            ProgressManager.checkCanceled()
            declarationConversionDepth++
            return try {
                convertDeclarationImpl(psi, annotationWrappers)
            } finally {
                declarationConversionDepth--
            }
        }

        private fun convertDeclarationImpl(
            psi: CjDeclaration,
            annotationWrappers: List<CjMacroExpression>,
        ): CfirDeclaration {
            val declaration =
                when (psi) {
                    is CjInvalidDeclaration -> {
                        buildSourceDeclaration(CfirInvalidDeclarationSymbol()) { symbol ->
                            buildInvalidDeclaration {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData
                                attributes = CfirDeclarationAttributes.EMPTY
                                reason = "Invalid declaration in source syntax"
                            }
                        }
                    }

                    is CjClass -> {
                        convertClass(psi, CfirClassKind.CLASS)
                    }

                    is CjInterface -> {
                        convertClass(psi, CfirClassKind.INTERFACE)
                    }

                    is CjStruct -> {
                        convertClass(psi, CfirClassKind.STRUCT)
                    }

                    is CjEnum -> {
                        convertClass(psi, CfirClassKind.ENUM)
                    }

                    is CjEnumConstructor -> {
                        convertEnumConstructor(psi)
                    }

                    is CjExtend -> {
                        convertExtend(psi)
                    }

                    is CjMainFunction -> {
                        convertMainFunction(psi)
                    }

                    is CjMacroDeclaration -> {
                        convertMacroDeclaration(psi)
                    }

                    is CjNamedFunction -> {
                        convertFunction(psi)
                    }

                    is CjFinalizer -> {
                        convertFinalizer(psi)
                    }

                    is CjProperty -> {
                        convertProperty(psi)
                    }

                    is CjFieldVariable -> {
                        convertFieldVariable(psi)
                    }

                    is CjPatternVariable -> {
                        convertPatternVariable(psi)
                    }

                    is CjPrimaryConstructor -> {
                        convertConstructor(psi, isPrimary = true)
                    }

                    is CjSecondaryConstructor -> {
                        convertConstructor(psi, isPrimary = false)
                    }

                    is CjTypeAlias -> {
                        convertTypeAlias(psi)
                    }

                    else -> {
                        buildSourceDeclaration(CfirInvalidDeclarationSymbol()) { symbol ->
                            buildInvalidDeclaration {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData

                                attributes = CfirDeclarationAttributes.EMPTY
                                reason = "Unsupported declaration: ${psi.javaClass.simpleName}"
                            }
                        }
                    }
                }
            // 在发布 slot 前按源码顺序收集：包装层前缀、包装层自身、最终声明前缀。
            // parser 已完整保留这些节点；再次扫描 input 文本会重复登记内层宏。
            for (wrapper in annotationWrappers) {
                collectMacroAnnotationSurfaces(wrapper, AnnotationSurfaceTarget.DECLARATION, declaration)
                applyTopLevelMacroExpression(wrapper, psi, declaration)
            }
            collectMacroAnnotationSurfaces(psi, AnnotationSurfaceTarget.DECLARATION, declaration)
            return declaration
        }

        /**
         * 文件级 `@Macro decl` 在 PSI 中是 [CjMacroExpression]，其 input
         * 承载真实声明。这里先构造 carrier 声明，再用同一个对象身份建立
         * declaration surface 的 stable replace handle。
         */
        private fun convertTopLevelMacroDeclaration(psi: CjMacroExpression): CfirDeclaration? {
            val chain = resolveMacroDeclarationChain(psi) ?: return null
            val (declaration, macroExpressions) = chain
            return convertDeclaration(declaration, macroExpressions)
        }

        private fun convertMacroDeclarationListEntry(psi: CjMacroExpression): CfirDeclaration? =
            convertTopLevelMacroDeclaration(psi)
                ?: if (macroSurfaceCollectionMode == MacroSurfaceCollectionMode.CONSTRUCTION) {
                    convertStandaloneMacroDeclaration(psi)
                } else {
                    null
                }

        /**
         * 将声明列表中的独立宏调用保留为真实 CFIR 声明节点，并以节点身份建立 splice 槽。
         * 该节点仅存在于 construction 阶段；宏展开器会在同一声明列表位置替换它。
         */
        private fun convertStandaloneMacroDeclaration(psi: CjMacroExpression): CfirDeclaration {
            val surfaceId = MacroSurfaceIdGenerator.next()
            val declaration =
                buildSourceDeclaration(CfirMacroExpansionDeclarationSymbol()) { symbol ->
                    buildMacroExpansionDeclaration {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData
                        attributes = CfirDeclarationAttributes.EMPTY
                    }
                }
            val text = psi.text.orEmpty()
            val headSyntax =
                checkNotNull(psi.macroExpressionHeadSyntax()) {
                    "A declaration macro call must retain its invocation head syntax."
                }
            val input = psi.input
            val annotation = psi.asDeclarationMacroAnnotation()
            val metadataSource = psi.toUnmappedSourceElement()
            val inputPayload =
                input?.let {
                    if (it.hasParenthesisDelimiters) it.parenthesizedPayload else it.declarationPayload
                }
            val source =
                psi.sliceMacroExpressionSource(
                    MacroExpressionTextRange(headSyntax.annotationStartOffset, text.length),
                )
            val qualifiedName = psi.macroExpressionQualifiedName(context.packageFqName)
            collectedMacroSurfaces +=
                MacroSurfaceDecl(
                    surfaceId = surfaceId,
                    qualifiedName = qualifiedName,
                    isQualifiedName = headSyntax.segmentRanges.size > 1,
                    kind = if (annotation?.isCompileTimeVisible == true) MacroSurface.Kind.FORCED else MacroSurface.Kind.PLAIN,
                    parsingFacts =
                        checkNotNull(sourceBoundParsingFacts(psi.parsingFacts, psi)) {
                            "A declaration macro surface must retain facts from the parser root that created it."
                        },
                    hasParenthesis = psi.input?.hasParenthesizedInput == true,
                    attrTokens =
                        MacroPayloadTokenizer
                            .tokenize(
                                psi.attr?.payload?.text,
                                psi.attr?.payload?.startOffset ?: 0,
                            ).toMacroSurfaceTokens(metadataSource, sourceElementFactory),
                    hasAttr = psi.attr != null,
                    inputTokens =
                        MacroPayloadTokenizer
                            .tokenize(
                                inputPayload?.text,
                                inputPayload?.startOffset ?: 0,
                            ).toMacroSurfaceTokens(metadataSource, sourceElementFactory),
                    sourceRange =
                        MacroSurfaceSourceRange(
                            source = source,
                            startOffset = source.startOffset,
                            endOffset = source.endOffset,
                        ),
                    scopeContext = macroSurfaceScopeContext(),
                    modifiers = emptyList(),
                    carriedAnnotations = emptyList(),
                    capturedRawSyntax = text.substring(headSyntax.annotationStartOffset),
                    containerContext =
                        MacroSurfaceContainerContext(
                            outerDeclarationKind = macroOuterDeclarationKind(AnnotationSurfaceTarget.DECLARATION),
                            isInsidePrimaryConstructor = psi.hasParentOfType<CjPrimaryConstructor>(),
                            isInsideEnumBody = containerSymbolIfAny is CfirEnumSymbol || psi.hasParentOfType<CjEnum>(),
                            isInsideBlock = context.inLocalContext,
                        ),
                    replaceHandle =
                        CfirReplaceHandle(
                            handleId = surfaceId,
                            ownerSnapshot = context.snapshotMacroOwner(),
                            carrier = declaration,
                        ),
                )
            return declaration
        }

        /**
         * 顶层 `@Anno @Anno decl` 在 PSI 上会形成多层 [CjMacroExpression] 链。
         * raw builder 必须沿链找到最终声明，并按源码顺序把每层 annotation-site
         * 回放到同一个 carrier 上，不能只消费最外层 wrapper。
         */
        private fun resolveMacroDeclarationChain(root: CjMacroExpression): Pair<CjDeclaration, List<CjMacroExpression>>? {
            val macroExpressions = mutableListOf<CjMacroExpression>()
            var current: CjMacroExpression? = root

            while (current != null) {
                macroExpressions += current
                val input = current.input ?: return null
                val next = input.children.firstOrNull { it is CjMacroExpression } as? CjMacroExpression
                if (next != null) {
                    current = next
                    continue
                }
                input.declarations?.let { declaration ->
                    return declaration to macroExpressions.toList()
                }
                current = null
            }

            return null
        }

        /**
         * 将顶层 [CjMacroExpression] 回放为 declaration macro surface。
         *
         * 该函数先确保 builtin annotation macro 已经走普通 annotation 路径，
         * 其余 macro expression 才建立 [MacroSurfaceDecl] 与 stable replace handle。
         */
        private fun applyTopLevelMacroExpression(
            psi: CjMacroExpression,
            annotatedDeclaration: CjDeclaration,
            carrier: CfirDeclaration,
        ) {
            if (applyBuiltinAnnotationMacroExpression(psi, carrier)) return

            val surfaceId = MacroSurfaceIdGenerator.next()
            val text = psi.text.orEmpty()
            val currentPackage = context.packageFqName
            val qualifiedName = psi.macroExpressionQualifiedName(currentPackage)
            val headSyntax = psi.macroExpressionHeadSyntax() ?: return
            val source =
                psi.sliceMacroExpressionSource(
                    MacroExpressionTextRange(headSyntax.annotationStartOffset, text.length),
                )
            val input = psi.input
            val inputPayload =
                input?.let {
                    if (it.hasParenthesisDelimiters) it.parenthesizedPayload else it.declarationPayload
                }
            val containingSymbol =
                when (carrier) {
                    is CfirValueParameter -> carrier.containingDeclarationSymbol
                    else -> carrier.symbol
                }
            val macroAttributeText = psi.macroAttributeText(headSyntax)
            val macroAttributeSource = psi.macroAttributeSourceElement(headSyntax)
            val annotationSource = psi.annotationSourceElement(headSyntax)
            val rawAnnotationSyntax =
                text.substring(
                    annotationSource.startOffset - psi.textRange.startOffset,
                    annotationSource.endOffset - psi.textRange.startOffset,
                )
            val macroAnnotation = psi.asDeclarationMacroAnnotation()
            val annotationCarrier =
                macroAnnotation?.let { annotation ->
                    val isCompileTimeVisible = annotation.isCompileTimeVisible
                    val annotationCall =
                        convertAnnotationCall(
                            annotation = annotation,
                            containingSymbol = containingSymbol,
                            sourceOverride = annotationSource,
                            typeRefOverride = psi.toAnnotationTypeRefOverride(),
                            calleeReferenceSourceOverride = psi.referenceExpression?.toRawSourceElement(),
                            argumentListSourceOverride = macroAttributeSource,
                            macroAttributeOverride = psi.attr,
                            macroAttributeTextOverride = macroAttributeText,
                            macroAttributeStartOffsetOverride = macroAttributeSource?.startOffset,
                        )
                    val annotationIndex = carrier.annotations.size
                    carrier.replaceAnnotations(carrier.annotations + annotationCall)
                    if (macroSurfaceCollectionMode != MacroSurfaceCollectionMode.EXPRESSION_ONLY) {
                        annotationMetadata.record(
                            CfirAnnotationSlotSnapshot(
                                owner = carrier,
                                annotationIndex = annotationIndex,
                                originalAnnotation = annotationCall,
                                rawSyntax = rawAnnotationSyntax,
                                forcedCustom = isCompileTimeVisible,
                                isCompileTimeVisible = isCompileTimeVisible,
                                annotationSource = annotationSource,
                                qualifiedName = qualifiedName,
                                argumentText = macroAttributeText,
                                tokens =
                                    MacroPayloadTokenizer
                                        .tokenize(
                                            rawAnnotationSyntax,
                                            annotationSource.startOffset,
                                        ).toMacroSurfaceTokens(psi.toUnmappedSourceElement(), sourceElementFactory),
                                callSite = MacroCallSite.DECLARATION,
                            ),
                        )
                    } else {
                        null
                    }
                }
            if (macroSurfaceCollectionMode == MacroSurfaceCollectionMode.EXPRESSION_ONLY) return
            val surfaceKind =
                if (macroAnnotation?.isCompileTimeVisible == true) {
                    MacroSurface.Kind.FORCED
                } else {
                    MacroSurface.Kind.PLAIN
                }
            val attrTokens =
                MacroPayloadTokenizer
                    .tokenize(
                        psi.attr?.payload?.text,
                        psi.attr?.payload?.startOffset ?: 0,
                    ).toMacroSurfaceTokens(psi.toUnmappedSourceElement(), sourceElementFactory)
            val inputTokens =
                MacroPayloadTokenizer
                    .tokenize(
                        inputPayload?.text,
                        inputPayload?.startOffset ?: 0,
                    ).toMacroSurfaceTokens(psi.toUnmappedSourceElement(), sourceElementFactory)
            val sourceRange =
                MacroSurfaceSourceRange(
                    source = source,
                    startOffset = source.startOffset,
                    endOffset = source.endOffset,
                )
            val containerContext = macroContainerContext(annotatedDeclaration, AnnotationSurfaceTarget.DECLARATION)
            val replaceHandle =
                CfirReplaceHandle(
                    handleId = surfaceId,
                    ownerSnapshot =
                        context.snapshotMacroOwner(
                            generatedDeclarationVisibility = (carrier as? CfirMemberDeclaration)?.status?.visibility,
                        ),
                    carrier = carrier,
                    annotationCarrier = annotationCarrier,
                )
            val isQualifiedName = headSyntax.segmentRanges.size > 1
            // `@IfAvailable[...]` 包住声明时 PSI 走的是 MACRO_EXPRESSION（不是 annotation，
            // 也不是 CjIfAvailableExpression）；它是 builtin non-macro surface：不送 executor，
            // 也不进 stable splice，否则会按声明宏把 carrier 拼成自身副本。
            if (!isQualifiedName && qualifiedName?.shortName()?.asString() == IF_AVAILABLE_ANNOTATION_NAME) {
                collectedMacroSurfaces +=
                    IfAvailableSurface(
                        surfaceId = surfaceId,
                        qualifiedName = qualifiedName,
                        isQualifiedName = false,
                        kind = surfaceKind,
                        parsingFacts = sourceBoundParsingFacts(psi.parsingFacts, psi),
                        hasParenthesis = psi.input?.hasParenthesizedInput == true,
                        attrTokens = attrTokens,
                        hasAttr = psi.attr != null,
                        inputTokens = inputTokens,
                        sourceRange = sourceRange,
                        scopeContext = macroSurfaceScopeContext(),
                        modifiers = emptyList(),
                        carriedAnnotations = emptyList(),
                        capturedRawSyntax = text.substring(headSyntax.annotationStartOffset),
                        containerContext = containerContext,
                        replaceHandle = replaceHandle,
                        // 父宏可见 token 就是 `@IfAvailable[...]` 包裹的声明输入。
                        branchTokens = inputTokens,
                    )
                return
            }
            collectedMacroSurfaces +=
                MacroSurfaceDecl(
                    surfaceId = surfaceId,
                    qualifiedName = qualifiedName,
                    isQualifiedName = isQualifiedName,
                    kind = surfaceKind,
                    parsingFacts =
                        checkNotNull(sourceBoundParsingFacts(psi.parsingFacts, psi)) {
                            "A declaration macro surface must retain facts from the parser root that created it."
                        },
                    hasParenthesis = psi.input?.hasParenthesizedInput == true,
                    attrTokens = attrTokens,
                    hasAttr = psi.attr != null,
                    inputTokens = inputTokens,
                    sourceRange = sourceRange,
                    scopeContext = macroSurfaceScopeContext(),
                    modifiers = emptyList(),
                    carriedAnnotations = emptyList(),
                    capturedRawSyntax = text.substring(headSyntax.annotationStartOffset),
                    containerContext = containerContext,
                    replaceHandle = replaceHandle,
                )
        }

        /**
         * PSI 语法把文件级 `@Anno decl` 与 declaration macro 共用 [CjMacroExpression]。
         * raw CFIR 必须先为该 annotation-site 建立真实 annotation slot，后续
         * classification 再决定它是 declaration macro 还是 custom annotation。
         */
        private fun CjMacroExpression.asDeclarationMacroAnnotation(): CjAnnotation? {
            val headSyntax = macroExpressionHeadSyntax() ?: return null
            val source = annotationSourceElement(headSyntax)
            val rawAnnotation = text.substring(source.startOffset - textRange.startOffset, source.endOffset - textRange.startOffset)
            return CjPsiFactory
                .contextual(this)
                .createAnnotations(rawAnnotation)
                .entries
                .singleOrNull()
        }

        /** 提取 macro expression 的完整引用文本，保留包限定前缀。 */
        private fun CjMacroExpression.macroReferenceText(): String? =
            macroExpressionHeadSyntax()?.rawName
                ?: referenceExpression?.text?.trim()?.takeIf { it.isNotEmpty() }
                ?: shortName?.asString()?.takeIf { it.isNotBlank() }

        /** 将 macro expression 引用文本提升为 construction surface 使用的 FQN。 */
        private fun CjMacroExpression.macroExpressionQualifiedName(currentPackage: FqName): FqName? {
            val head = macroExpressionHeadSyntax() ?: return null
            val names = head.segmentRanges.map { range -> CjPsiUtil.unquoteIdentifier(text.substring(range.startOffset, range.endOffset)) }
            if (names.size > 1) return FqName.fromSegments(names)
            val name = Name.identifier(names.single())
            return if (currentPackage.isRoot) FqName.topLevel(name) else currentPackage.child(name)
        }

        /** 转换完全由 builtin annotation macro 组成的顶层 wrapper 链。 */
        private fun convertBuiltinAnnotationMacroDeclaration(psi: CjMacroExpression): CfirDeclaration? {
            val chain = resolveMacroDeclarationChain(psi) ?: return null
            val (declaration, macroExpressions) = chain
            if (macroExpressions.any { !it.isBuiltinAnnotationMacroExpression() }) return null

            return convertDeclaration(declaration, macroExpressions)
        }

        /** 判定 [CjMacroExpression] 是否只是内建普通 annotation 的语法包装。 */
        private fun CjMacroExpression.isBuiltinAnnotationMacroExpression(): Boolean {
            val sourceName = macroReferenceText() ?: return false
            return org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry.resolveLanguageBuiltIn(
                sourceName = sourceName,
                forcedCustom = false,
                moduleName = this@PsiRawCfirBuilder.context.sourceModuleName,
            ) != null
        }

        /** 把 builtin annotation macro expression 作为普通 annotation 写入 [carrier]。 */
        private fun applyBuiltinAnnotationMacroExpression(
            psi: CjMacroExpression,
            carrier: CfirDeclaration,
        ): Boolean {
            if (!psi.isBuiltinAnnotationMacroExpression()) return false
            val annotation = psi.asDeclarationMacroAnnotation() ?: return false
            val containingSymbol =
                when (carrier) {
                    is CfirValueParameter -> carrier.containingDeclarationSymbol
                    else -> carrier.symbol
                }
            val headSyntax = psi.macroExpressionHeadSyntax()
            val macroAttributeText = psi.macroAttributeText(headSyntax)
            val macroAttributeSource = psi.macroAttributeSourceElement(headSyntax)
            val annotationSource = psi.annotationSourceElement(headSyntax)
            val annotationCall =
                convertAnnotationCall(
                    annotation = annotation,
                    containingSymbol = containingSymbol,
                    sourceOverride = annotationSource,
                    typeRefOverride = psi.toAnnotationTypeRefOverride(),
                    calleeReferenceSourceOverride = psi.referenceExpression?.toRawSourceElement(),
                    argumentListSourceOverride = macroAttributeSource,
                    macroAttributeOverride = psi.attr,
                    macroAttributeTextOverride = macroAttributeText,
                    macroAttributeStartOffsetOverride = macroAttributeSource?.startOffset,
                )
            val annotationIndex = carrier.annotations.size
            carrier.replaceAnnotations(carrier.annotations + annotationCall)
            if (macroSurfaceCollectionMode != MacroSurfaceCollectionMode.EXPRESSION_ONLY) {
                annotationMetadata.record(
                    CfirAnnotationSlotSnapshot(
                        owner = carrier,
                        annotationIndex = annotationIndex,
                        originalAnnotation = annotationCall,
                        rawSyntax = annotation.text,
                        forcedCustom = false,
                        isCompileTimeVisible = false,
                        annotationSource = annotationSource,
                        qualifiedName = FqName.topLevel(psi.shortName!!),
                        argumentText = macroAttributeText,
                        tokens =
                            MacroPayloadTokenizer
                                .tokenize(
                                    annotation.text,
                                    annotation.textRange.startOffset,
                                ).toMacroSurfaceTokens(
                                    annotation.toUnmappedSourceElement(),
                                    CfirRawSourceElementFactory.Original(),
                                ),
                        callSite = MacroCallSite.DECLARATION,
                    ),
                )
            }
            return true
        }

        /** 转换 class、interface、struct、enum 等 class-like 声明。 */
        private fun convertClass(
            psi: CjClassLikeDeclaration,
            classKind: CfirClassKind,
        ): CfirDeclaration {
            val name = psi.cfirNameAsSafeName
            if (!canDeclareTopLevelClassLike()) {
                return buildInvalidClassLikeDeclaration(
                    source = psi.toRawSourceElement(),
                    kind = classKind.name.lowercase(),
                    name = name,
                )
            }

            val classId = topLevelClassId(name)
            return context.withNominalSyntax({
                CjMemberParsingContext(
                    kind =
                        when (classKind) {
                            CfirClassKind.CLASS -> CjMemberParsingContext.Kind.CLASS
                            CfirClassKind.STRUCT -> CjMemberParsingContext.Kind.STRUCT
                            CfirClassKind.INTERFACE -> CjMemberParsingContext.Kind.INTERFACE
                            CfirClassKind.ENUM -> CjMemberParsingContext.Kind.ENUM
                        },
                    declarationName = psi.nameIdentifier?.rawIdentifierTokenText(),
                )
            }) {
                when (classKind) {
                    CfirClassKind.CLASS -> {
                        buildSourceDeclaration(CfirClassSymbol(classId)) { symbol ->
                            buildClass {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                val (classTypeParameters, classDeclarations) =
                                    withContainerSymbol(symbol) {
                                        val typeParameters = convertTypeParameters(psi, symbol)
                                        val declarations =
                                            withClassLikeMembers(
                                                symbol.rawDispatchReceiverType(typeParameters),
                                                psi.toRawSourceElement(),
                                                typeParameters,
                                                isConstructible = true,
                                            ) {
                                                val members = convertClassMembers(psi)
                                                orderClassLikeDeclarations(
                                                    shape =
                                                        RawClassShape(
                                                            classKind,
                                                            hasExplicitPrimaryConstructor =
                                                                !shouldSynthesizeImplicitPrimaryConstructor(
                                                                    isSpecific = cjmpDeclarationRole(psi).isSpecific,
                                                                    declarations = members,
                                                                ),
                                                        ),
                                                    entries = emptyList(),
                                                    members = members,
                                                    buildImplicitInit = { buildImplicitPrimaryConstructor(psi) },
                                                )
                                            }
                                        typeParameters to declarations
                                    }
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData
                                scopeProvider = baseScopeProvider
                                attributes = declarationAttributes(psi)
                                status = convertDeclarationStatus(psi)
                                typeParameters.addAll(classTypeParameters)
                                superTypeRefs.addAll(convertSuperTypeRefs(psi))
                                declarations.addAll(classDeclarations)
                                this.name = name
                            }
                        }
                    }

                    CfirClassKind.INTERFACE -> {
                        buildSourceDeclaration(CfirInterfaceSymbol(classId)) { symbol ->
                            buildInterface {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                val (classTypeParameters, classDeclarations) =
                                    withContainerSymbol(symbol) {
                                        val typeParameters = convertTypeParameters(psi, symbol)
                                        val declarations =
                                            withClassLikeMembers(
                                                symbol.rawDispatchReceiverType(typeParameters),
                                                psi.toRawSourceElement(),
                                                typeParameters,
                                                isConstructible = false,
                                            ) {
                                                convertClassMembers(psi).toMutableList()
                                            }
                                        typeParameters to declarations
                                    }
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData
                                scopeProvider = baseScopeProvider
                                attributes = declarationAttributes(psi)
                                status = convertDeclarationStatus(psi)
                                typeParameters.addAll(classTypeParameters)
                                superTypeRefs.addAll(convertSuperTypeRefs(psi))
                                declarations.addAll(classDeclarations)
                                this.name = name
                            }
                        }
                    }

                    CfirClassKind.STRUCT -> {
                        buildSourceDeclaration(CfirStructSymbol(classId)) { symbol ->
                            buildStruct {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                val (classTypeParameters, classDeclarations) =
                                    withContainerSymbol(symbol) {
                                        val typeParameters = convertTypeParameters(psi, symbol)
                                        val declarations =
                                            withClassLikeMembers(
                                                symbol.rawDispatchReceiverType(typeParameters),
                                                psi.toRawSourceElement(),
                                                typeParameters,
                                                isConstructible = true,
                                            ) {
                                                val members = convertClassMembers(psi)
                                                orderClassLikeDeclarations(
                                                    shape =
                                                        RawClassShape(
                                                            classKind,
                                                            hasExplicitPrimaryConstructor =
                                                                !shouldSynthesizeImplicitPrimaryConstructor(
                                                                    isSpecific = cjmpDeclarationRole(psi).isSpecific,
                                                                    declarations = members,
                                                                ),
                                                        ),
                                                    entries = emptyList(),
                                                    members = members,
                                                    buildImplicitInit = { buildImplicitPrimaryConstructor(psi) },
                                                )
                                            }
                                        typeParameters to declarations
                                    }
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData
                                scopeProvider = baseScopeProvider
                                attributes = declarationAttributes(psi)
                                status = convertDeclarationStatus(psi)
                                typeParameters.addAll(classTypeParameters)
                                superTypeRefs.addAll(convertSuperTypeRefs(psi))
                                declarations.addAll(classDeclarations)
                                this.name = name
                            }
                        }
                    }

                    CfirClassKind.ENUM -> {
                        buildSourceDeclaration(CfirEnumSymbol(classId)) { symbol ->
                            buildEnum {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                val (classTypeParameters, classDeclarations) =
                                    withContainerSymbol(symbol) {
                                        val typeParameters = convertTypeParameters(psi, symbol)
                                        // 官方 EnumDecl 只有命名构造项，没有 init；不合成隐式主构造。
                                        val declarations =
                                            withClassLikeMembers(
                                                symbol.rawDispatchReceiverType(typeParameters),
                                                psi.toRawSourceElement(),
                                                typeParameters,
                                                isConstructible = true,
                                            ) {
                                                convertClassMembers(psi).toMutableList()
                                            }
                                        typeParameters to declarations
                                    }
                                source = psi.toRawSourceElement()
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData
                                scopeProvider = baseScopeProvider
                                attributes = declarationAttributes(psi)
                                status = convertDeclarationStatus(psi)
                                typeParameters.addAll(classTypeParameters)
                                superTypeRefs.addAll(convertSuperTypeRefs(psi))
                                declarations.addAll(classDeclarations)
                                this.name = name
                                this.isRefEnum = false
                                this.isNonExhaustive = (psi as? CjEnum)?.isNonExhaustive == true
                            }.also { it.initConstructorCjmpStatus() }
                        }
                    }
                }
            }
        }

        /** 转换仓颉 extend 声明，保留扩展目标类型、约束与成员声明。 */
        private fun convertExtend(psi: CjExtend): CfirExtend {
            val extendedTypeRef = convertTypeRef(psi.receiverTypeReceiver)
            val superTypes = psi.superTypeListEntries.map { convertTypeRef(it.typeReference) }

            val extend =
                buildSourceDeclaration(CfirExtendSymbol()) { symbol ->
                    buildExtend {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        val (typeParametersForExtend, members) =
                            withContainerSymbol(symbol) {
                                context.withNominalSyntax({ CjMemberParsingContext(CjMemberParsingContext.Kind.EXTEND, null) }) {
                                    val typeParameters = convertTypeParameters(psi, symbol)
                                    val declarations =
                                        withCapturedTypeParameters(false, psi.toRawSourceElement(), typeParameters) {
                                            convertClassMembers(psi)
                                        }
                                    typeParameters to declarations
                                }
                            }
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        status = convertDeclarationStatus(psi, defaultVisibility = Visibilities.Public)
                        typeParameters.addAll(typeParametersForExtend)
                        this.extendedTypeRef = extendedTypeRef
                        superTypeRefs.addAll(superTypes)
                        declarations.addAll(members)
                    }
                }
            extend.bindMemberOwners()
            return extend
        }

        /** 转换普通命名函数声明。 */
        fun convertFunction(psi: CjNamedFunction): CfirFunction {
            val name = psi.cfirNameAsSafeName
            val funcSymbol = CfirNamedFunctionSymbol(callableIdFor(name))
            return withContainerSymbol(funcSymbol) {
                val typeParametersForFunction = convertFunctionTypeParameters(psi, funcSymbol)
                val returnTypeRef = convertTypeRef(psi.typeReference).withEmptyFunctionBodyReturnType(psi.hasEmptyBlockBody())
                val parameterProjection =
                    CjVariadicParameterRules.select(
                        CjmpModifierDeclarationKind.FUNCTION,
                        psi.valueParameterLists.size,
                        hasEffectiveModifier(psi, CjTokens.FOREIGN_KEYWORD),
                        psi.valueParameters.map { it.isVariableLengthParameter() },
                    )
                val hasVariableLenArg = parameterProjection.hasVariableLengthArgument
                val valueParams =
                    psi.valueParameters
                        .filterIndexed { index, _ -> parameterProjection.retains(index) }
                        .map {
                            convertValueParameter(
                                it,
                                funcSymbol,
                                MacroParameterSignature.Declaration(containerSymbol, CjParameterGrammar.REGULAR_TYPED),
                            )
                        }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body =
                    withCapturedTypeParameters(true, psi.toRawSourceElement(), typeParametersForFunction) {
                        psi.buildCfirBody(functionTarget)
                    }

                buildSourceDeclaration(funcSymbol) { symbol ->
                    buildNamedFunction {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        typeParameters.addAll(typeParametersForFunction)
                        this.returnTypeRef = returnTypeRef
                        this.name = name
                        valueParameters.addAll(valueParams)
                        this.hasVariableLenArg = hasVariableLenArg
                        this.body = body
                        isMut = psi.isMut
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            }
        }

        /** 转换属性声明；无有效名称时显式构造 invalid declaration。 */
        fun convertProperty(psi: CjProperty): CfirDeclaration {
            if (psi.name == null) {
                return buildSourceDeclaration(CfirInvalidDeclarationSymbol()) { symbol ->
                    buildInvalidDeclaration {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData
                        attributes = CfirDeclarationAttributes.EMPTY
                        reason = "Property declaration has no valid name"
                    }
                }
            }

            val name = psi.cfirNameAsSafeName
            val typeRef = convertTypeRef(psi.typeReference)
            val propertySymbol = CfirPropertySymbol(callableIdFor(name))
            return withContainerSymbol(propertySymbol) {
                val getter =
                    psi.getter?.let { accessor ->
                        convertPropertyAccessor(
                            psi = accessor,
                            accessorName = Name.special("<get-${name.asString()}>"),
                            propertyTypeRef = typeRef,
                            propertySymbol = propertySymbol,
                        )
                    }
                val setter =
                    psi.setter?.let { accessor ->
                        convertPropertyAccessor(
                            psi = accessor,
                            accessorName = Name.special("<set-${name.asString()}>"),
                            propertyTypeRef = typeRef,
                            propertySymbol = propertySymbol,
                        )
                    }

                buildSourceDeclaration(propertySymbol) { symbol ->
                    buildProperty {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        this.returnTypeRef = typeRef
                        this.name = name
                        this.getter = getter
                        this.setter = setter
                    }
                }
            }
        }

        /**
         * property accessor 在公开 Analysis API 中是独立 symbol，
         * 因此 Raw CFIR 必须为 getter / setter 保留明确的函数声明节点与 source PSI。
         */

        /** 仓颉宏使用实际词法 accessor；私有副本声明仍绑定独立 fresh symbol。 */
        protected open fun accessorContainerSymbol(
            psi: CjPropertyAccessor,
            declarationSymbol: CfirPropertyAccessorSymbol,
        ): CfirPropertyAccessorSymbol = declarationSymbol

        private fun convertPropertyAccessor(
            psi: CjPropertyAccessor,
            accessorName: Name,
            propertyTypeRef: CfirTypeRef,
            propertySymbol: CfirPropertySymbol,
        ): CfirPropertyAccessor {
            val accessorSymbol = CfirPropertyAccessorSymbol()
            return withContainerSymbol(accessorContainerSymbol(psi, accessorSymbol)) {
                val valueParams =
                    psi.valueParameters.map { parameter ->
                        convertValueParameter(
                            parameter,
                            accessorSymbol,
                            MacroParameterSignature.Declaration(containerSymbol, CjParameterGrammar.ACCESSOR_NAME_ONLY),
                        )
                    }
                if (!psi.isGetter) {
                    valueParams
                        .firstOrNull()
                        ?.takeIf { it.returnTypeRef is CfirImplicitTypeRef }
                        ?.replaceReturnTypeRef(propertyTypeRef)
                }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body = psi.buildCfirBody(functionTarget)
                val source = psi.toRawSourceElement()

                buildSourceDeclaration(accessorSymbol) { symbol ->
                    buildPropertyAccessor {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        this.source = source
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        returnTypeRef = psi.returnTypeReference?.let(::convertTypeRef)
                            ?: if (psi.isGetter) propertyTypeRef else ConePrimitiveType.UNIT.toCfirResolvedTypeRef(source)
                        this.propertySymbol = propertySymbol
                        this.isGetter = psi.isGetter
                        valueParameters.addAll(valueParams)
                        this.body = body
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            }
        }

        /** 转换字段变量声明。 */
        private fun convertFieldVariable(psi: CjFieldVariable): CfirFieldVariable {
            val name = psi.cfirNameAsSafeName
            val fieldSymbol = CfirFieldVariableSymbol(callableIdFor(name))
            return withContainerSymbol(fieldSymbol) {
                buildSourceDeclaration(fieldSymbol) { symbol ->
                    buildFieldVariable {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData
                        this.name = name
                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        this.returnTypeRef = convertTypeRef(psi.typeReference)
                        this.isTypeImplicit = psi.typeReference == null

                        initializer =
                            if (bodyBuildingMode == BodyBuildingMode.LAZY_BODIES) {
                                if (psi.hasInitializer()) buildLazyExpression() else null
                            } else {
                                psi.initializer?.let { convertExpression(it) }
                            }
                        isVar = psi.isVar
                    }
                }
            }
        }

        /** 转换仓颉入口 main 函数声明。 */
        fun convertMainFunction(psi: CjMainFunction): CfirMainFunction {
            val mainFunctionSymbol = CfirMainFunctionSymbol(callableIdFor(Name.identifier("main")))
            return withContainerSymbol(mainFunctionSymbol) {
                val valueParams =
                    psi.valueParameters.map {
                        convertValueParameter(
                            it,
                            mainFunctionSymbol,
                            MacroParameterSignature.Declaration(containerSymbol, CjParameterGrammar.REGULAR_TYPED),
                        )
                    }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body =
                    withCapturedTypeParameters(true, psi.toRawSourceElement(), emptyList()) {
                        psi.buildCfirBody(functionTarget)
                    }

                buildSourceDeclaration(mainFunctionSymbol) { symbol ->
                    buildMainFunction {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertMainFunctionStatus(psi)
                        returnTypeRef = convertTypeRef(psi.typeReference)
                        valueParameters.addAll(valueParams)
                        this.body = body
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            }
        }

        /** 转换 macro declaration；该声明只进入 macro symbol index，不进入最终 source provider。 */
        fun convertMacroDeclaration(psi: CjMacroDeclaration): CfirMacroDeclaration {
            val name = psi.cfirNameAsSafeName
            val macroSymbol = CfirMacroDeclarationSymbol(callableIdFor(name))
            return withContainerSymbol(macroSymbol) {
                val valueParams =
                    psi.valueParameters.map {
                        convertValueParameter(
                            it,
                            macroSymbol,
                            MacroParameterSignature.Declaration(containerSymbol, CjParameterGrammar.REGULAR_TYPED),
                        )
                    }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body =
                    withCapturedTypeParameters(true, psi.toRawSourceElement(), emptyList()) {
                        psi.buildCfirBody(functionTarget)
                    }

                buildSourceDeclaration(macroSymbol) { symbol ->
                    buildMacroDeclaration {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        returnTypeRef =
                            if (psi.typeReference != null) {
                                convertTypeRef(psi.typeReference)
                            } else {
                                buildDefaultMacroReturnTypeRef(psi.toRawSourceElement())
                            }
                        this.name = name
                        valueParameters.addAll(valueParams)
                        this.body = body
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            }
        }

        /** 转换 finalizer 声明，返回类型固定为 Unit。 */
        fun convertFinalizer(psi: CjFinalizer): CfirFinalizer {
            val finalizerSymbol = CfirFinalizerSymbol(callableIdFor(SpecialNames.END_INIT))
            return withContainerSymbol(finalizerSymbol) {
                val typeParametersForFinalizer = convertFunctionTypeParameters(psi, finalizerSymbol)
                val valueParams =
                    psi.valueParameters.map {
                        convertValueParameter(
                            it,
                            finalizerSymbol,
                            MacroParameterSignature.Declaration(containerSymbol, CjParameterGrammar.REGULAR_TYPED),
                        )
                    }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body =
                    withCapturedTypeParameters(true, psi.toRawSourceElement(), typeParametersForFinalizer) {
                        psi.buildCfirBody(functionTarget)
                    }

                buildSourceDeclaration(finalizerSymbol) { symbol ->
                    buildFinalizer {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        isLocal = context.inLocalContext
                        dispatchReceiverType = currentDispatchReceiverType()
                        status = convertDeclarationStatus(psi)
                        typeParameters.addAll(typeParametersForFinalizer)
                        returnTypeRef = ConePrimitiveType.UNIT.toCfirResolvedTypeRef(source)
                        valueParameters.addAll(valueParams)
                        this.body = body
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            }
        }

        /** 转换 pattern variable 声明，保留 pattern 与 initializer。 */
        private fun convertPatternVariable(psi: CjPatternVariable): CfirPatternVariable {
            val status = convertDeclarationStatus(psi)
            val returnTypeRef = convertTypeRef(psi.typeReference)
            val patternSymbol = CfirPatternVariableSymbol(callableIdFor(Name.special("<pattern-variable>")))
            return withContainerSymbol(patternSymbol) {
                buildSourceDeclaration(patternSymbol) { symbol ->
                    buildPatternVariable {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = declarationAttributes(psi)
                        isLocal = context.inLocalContext
                        this.status = status
                        this.returnTypeRef = returnTypeRef
                        this.isTypeImplicit = psi.typeReference == null
                        pattern =
                            convertCasePattern(
                                pattern = psi.pattern,
                                ownerStatus = status,
                                ownerIsLocal = context.inLocalContext,
                                ownerIsVar = psi.isVar,
                            )
                        initializer =
                            if (bodyBuildingMode == BodyBuildingMode.LAZY_BODIES) {
                                if (psi.hasInitializer()) buildLazyExpression() else null
                            } else {
                                psi.initializer?.let { convertExpression(it) }
                            }
                        isVar = psi.isVar
                    }
                }
            }
        }

        /** 转换主构造或次构造函数声明。 */
        protected fun convertConstructor(
            psi: CjConstructor<*>,
            isPrimary: Boolean,
        ): CfirConstructor {
            val constructorSymbol = CfirConstructorSymbol(callableIdFor(SpecialNames.INIT))
            // 实例构造器借用所属名义类型的参数；static init 不借用。须在自身容器帧入栈前读取。
            val constructedClassTypeParameters =
                if (hasEffectiveModifier(psi, CjTokens.STATIC_KEYWORD)) {
                    emptyList()
                } else {
                    constructorTypeParametersFromConstructedClass()
                }
            return withContainerSymbol(constructorSymbol) {
                // 自有泛型是 cjc sema_forbid_generic_constructor 的错误输入；保留声明以供解析与诊断。
                val typeParametersForConstructor =
                    constructedClassTypeParameters + convertFunctionTypeParameters(psi, constructorSymbol)
                val kind =
                    if (isPrimary) {
                        CjmpModifierDeclarationKind.PRIMARY_CONSTRUCTOR
                    } else {
                        CjmpModifierDeclarationKind.SECONDARY_CONSTRUCTOR
                    }
                val parameterProjection =
                    CjVariadicParameterRules.select(
                        kind,
                        psi.valueParameterLists.size,
                        hasEffectiveModifier(psi, CjTokens.FOREIGN_KEYWORD),
                        psi.valueParameters.map { it.isVariableLengthParameter() },
                    )
                val valueParams =
                    psi.valueParameters
                        .filterIndexed { index, _ -> parameterProjection.retains(index) }
                        .map {
                            convertValueParameter(
                                it,
                                constructorSymbol,
                                context.constructorParameterSignature(containerSymbol, isPrimary),
                            )
                        }
                val functionTarget = CfirFunctionTarget(labelName = null, isLambda = false)
                val body = psi.buildCfirBody(functionTarget)

                buildSourceDeclaration(constructorSymbol) { symbol ->
                    if (isPrimary) {
                        buildPrimaryConstructor {
                            resolvePhase = CfirResolvePhase.RAW_CFIR
                            source = psi.toRawSourceElement()
                            this.symbol = symbol
                            origin = CfirDeclarationOrigin.Source
                            moduleData = baseModuleData

                            attributes = declarationAttributes(psi)
                            isLocal = context.inLocalContext
                            dispatchReceiverType = currentDispatchReceiverType()
                            status = convertDeclarationStatus(psi)
                            typeParameters.addAll(typeParametersForConstructor)
                            returnTypeRef = buildImplicitTypeRef()
                            valueParameters.addAll(valueParams)
                            hasVariableLenArg = parameterProjection.hasVariableLengthArgument
                            this.body = body
                        }
                    } else {
                        buildConstructor {
                            resolvePhase = CfirResolvePhase.RAW_CFIR
                            source = psi.toRawSourceElement()
                            this.symbol = symbol
                            origin = CfirDeclarationOrigin.Source
                            moduleData = baseModuleData

                            attributes = declarationAttributes(psi)
                            isLocal = context.inLocalContext
                            dispatchReceiverType = currentDispatchReceiverType()
                            status = convertDeclarationStatus(psi)
                            typeParameters.addAll(typeParametersForConstructor)
                            returnTypeRef = buildImplicitTypeRef()
                            valueParameters.addAll(valueParams)
                            hasVariableLenArg = parameterProjection.hasVariableLengthArgument
                            this.body = body
                        }
                    }
                }.also {
                    it.initContainingClassAttr()
                    bindFunctionTarget(functionTarget, it)
                }
            }
        }

        /** 转换 typealias 声明；非法嵌套时显式构造 invalid declaration。 */
        private fun convertTypeAlias(psi: CjTypeAlias): CfirDeclaration {
            val name = psi.cfirNameAsSafeName
            val expandedType = convertTypeRef(psi.getTypeReference())

            if (!canDeclareTopLevelClassLike()) {
                return buildInvalidClassLikeDeclaration(
                    source = psi.toRawSourceElement(),
                    kind = "typealias",
                    name = name,
                )
            }

            return buildSourceDeclaration(CfirTypeAliasSymbol(topLevelClassId(name))) { symbol ->
                buildTypeAlias {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    val typeParametersForAlias = convertTypeAliasTypeParameters(psi, symbol)
                    source = psi.toRawSourceElement()
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData
                    scopeProvider = baseScopeProvider

                    attributes = declarationAttributes(psi)
                    status = convertDeclarationStatus(psi)
                    typeParameters.addAll(typeParametersForAlias)
                    this.name = name
                    expandedTypeRef = expandedType
                }
            }
        }

        /** 转换枚举构造项及其 payload 类型参数。 */
        private fun convertEnumConstructor(psi: CjEnumConstructor): CfirEnumConstructor {
            val enumConstructorName =
                psi.name?.let { Name.identifier(it) } ?: Name.special("<anonymous-enum-constructor>")
            val valueTypeRefs = psi.typeReferences.map { convertTypeRef(it) }
            val constructedClassTypeParameters = constructorTypeParametersFromConstructedClass()
            val enumConstructor =
                buildSourceDeclaration(CfirEnumConstructorSymbol(callableIdFor(enumConstructorName))) { symbol ->
                    val valueParameters =
                        valueTypeRefs.mapIndexed { index, valueTypeRef ->
                            buildEnumConstructorValueParameter(
                                source = valueTypeRef.source ?: psi.toRawSourceElement(),
                                name = enumConstructorPayloadParameterName(index),
                                returnTypeRef = valueTypeRef,
                                containingDeclarationSymbol = symbol,
                            )
                        }
                    buildEnumConstructor {
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = context.inLocalContext
                        status = DEFAULT_STATUS_FOR_STATUSLESS_DECLARATIONS
                        typeParameters.addAll(constructedClassTypeParameters)
                        returnTypeRef =
                            checkNotNull(currentDispatchReceiverType()) {
                                "Enum constructor must be built in its enum self-type context"
                            }.toCfirResolvedTypeRef()
                        this.valueParameters.addAll(valueParameters)
                        name = enumConstructorName
                    }
                }
            enumConstructor.initContainingClassAttr()
            enumConstructor.exportFacts = enumConstructor.exportFacts.copy(enumConstructorHasParameterList = psi.typeEntry != null)
            return enumConstructor
        }

        /** 为没有显式构造函数的 class-like 声明构造隐式主构造。 */
        protected fun buildImplicitPrimaryConstructor(psi: CjClassLikeDeclaration): CfirConstructor {
            val constructedClassTypeParameters = constructorTypeParametersFromConstructedClass()
            return buildSourceDeclaration(CfirConstructorSymbol(callableIdFor(SpecialNames.INIT))) { symbol ->
                org.cangnova.cangjie.cfir.builder.buildImplicitPrimaryConstructor(
                    symbol,
                    psi.toRawSourceElement().fakeElement(CjFakeSourceElementKind.ImplicitConstructor),
                    baseModuleData,
                    context.inLocalContext,
                    currentDispatchReceiverType(),
                    constructedClassTypeParameters,
                )
            }.also { it.initContainingClassAttr() }
        }

        // ===== 参数转换 =====

        /** 转换函数、构造函数、宏或 lambda 的值参数。 */
        fun convertValueParameter(
            psi: CjParameter,
            containingDeclarationSymbol: CfirBasedSymbol<*>,
            signature: MacroParameterSignature,
        ): CfirValueParameter =
            withNonFunctionContext {
                context.withParameterSignature(signature) {
                    // 结构所属与词法签名独立：复制整个声明时参数属于 fresh 声明，payload 仍使用旧词法目标。
                    val containingSymbol = containingDeclarationSymbol
                    val requiresExplicitType =
                        when (signature) {
                            is MacroParameterSignature.Declaration -> signature.grammar != CjParameterGrammar.ACCESSOR_NAME_ONLY
                            is MacroParameterSignature.Lambda -> false
                        }
                    val isPrimaryConstructorParameter =
                        signature is MacroParameterSignature.Declaration && signature.grammar.isPrimaryConstructor
                    val parameterSource = psi.toRawSourceElement()
                    val parameterName = psi.cfirNameAsSafeName
                    val parameter =
                        buildSourceDeclaration(CfirValueParameterSymbol(callableIdFor(parameterName))) { symbol ->
                            buildValueParameter {
                                resolvePhase = CfirResolvePhase.RAW_CFIR
                                source = parameterSource
                                this.symbol = symbol
                                origin = CfirDeclarationOrigin.Source
                                moduleData = baseModuleData

                                attributes = CfirDeclarationAttributes.EMPTY
                                isLocal = false
                                isNamed = psi.isNamed
                                returnTypeRef =
                                    when {
                                        psi.typeReference != null -> convertTypeRef(psi.typeReference)
                                        requiresExplicitType -> createNoTypeForParameterTypeRef(parameterSource)
                                        else -> buildImplicitTypeRef()
                                    }
                                name = parameterName
                                defaultValue =
                                    if (psi.hasDefaultValue()) {
                                        buildOrLazyExpression(null) {
                                            convertExpression(checkNotNull(psi.defaultValue))
                                        }
                                    } else {
                                        null
                                    }
                                this.containingDeclarationSymbol = containingSymbol
                            }
                        }
                    parameter.defaultAssignmentSyntaxFacts =
                        psi.defaultValue?.let { expression ->
                            captureDefaultAssignmentSyntaxFacts(
                                expression.node,
                                typeOf = { it.elementType },
                                childrenOf = { it.getChildren(null).toList() },
                                isExpression = { it.psi is CjExpression },
                            ).copy(source = expression.toRawSourceElement())
                        }
                    if (isPrimaryConstructorParameter && psi.hasLetOrVar()) {
                        parameter.recordMemberParameterFieldInfo(
                            isVar = psi.isMutable,
                            status = convertDeclarationStatus(psi, isPrimaryConstructorParameter = isPrimaryConstructorParameter),
                        )
                    }
                    collectMacroAnnotationSurfaces(psi, AnnotationSurfaceTarget.PARAMETER, parameter)
                    parameter
                }
            }

        /** `...` 是 foreign 函数的签名标记，不是拥有名称/类型的值参数。 */
        private fun CjParameter.isVariableLengthParameter(): Boolean = node.findChildByType(CjTokens.ELLIPSIS) != null

        /**
         * 声明和参数上的注解在 PSI raw builder 层提取为 macro construction surface，
         * 与 Kotlin raw FIR builder 在 raw builder helper 中集中采集 annotation 的层级保持一致。
         */
        private fun collectMacroAnnotationSurfaces(
            annotated: CjAnnotated,
            target: AnnotationSurfaceTarget,
            carrier: CfirDeclaration,
        ) {
            collectMacroAnnotationSurfaces(
                annotated = annotated,
                entries = annotated.annotationEntries,
                target = target,
                carrier = carrier,
            )
        }

        /** 使用显式 annotation 列表采集 macro annotation surface。 */
        private fun collectMacroAnnotationSurfaces(
            annotated: CjAnnotated,
            entries: List<CjAnnotation>,
            target: AnnotationSurfaceTarget,
            carrier: CfirDeclaration,
            sourceOwnerEndOffset: Int? = null,
        ) {
            if (entries.isEmpty()) return
            val metadataRegistry = annotationMetadata
            val collectSurfaces = macroSurfaceCollectionMode != MacroSurfaceCollectionMode.EXPRESSION_ONLY

            val modifiers =
                if (collectSurfaces) {
                    (annotated as? CjModifierListOwner)
                        ?.modifierList
                        ?.let(::collectModifierNames)
                        .orEmpty()
                } else {
                    emptyList()
                }
            val carriedAnnotations = if (collectSurfaces) entries.map { it.text } else emptyList()
            val containerContext = if (collectSurfaces) macroContainerContext(annotated, target) else null

            for (annotation in entries) {
                val macroAttribute = PsiTreeUtil.findChildOfType(annotation, CjMacroAttr::class.java)
                val annotationCall = buildRawAnnotationCall(annotation, carrier)
                val annotationIndex = carrier.annotations.size
                carrier.replaceAnnotations(carrier.annotations + annotationCall)
                val annotationSource = annotation.toUnmappedSourceElement()
                // `@!` is syntax provenance.  Read the token-backed PSI
                // property so whitespace/comments or a reparsed fragment
                // cannot change the annotation identity.
                val isCompileTimeVisible = annotation.isCompileTimeVisible
                if (!collectSurfaces) continue
                val snapshot =
                    CfirAnnotationSlotSnapshot(
                        owner = carrier,
                        annotationIndex = annotationIndex,
                        originalAnnotation = annotationCall,
                        rawSyntax = annotation.text,
                        forcedCustom = isCompileTimeVisible,
                        isCompileTimeVisible = isCompileTimeVisible,
                        annotationSource = annotationSource,
                        qualifiedName = annotationQualifiedName(annotation),
                        argumentText = annotation.valueArgumentList?.text ?: macroAttribute?.text,
                        tokens =
                            MacroPayloadTokenizer
                                .tokenize(
                                    annotation.text,
                                    annotation.textRange.startOffset,
                                ).toMacroSurfaceTokens(annotationSource, sourceElementFactory),
                        callSite =
                            when (target) {
                                AnnotationSurfaceTarget.DECLARATION -> MacroCallSite.DECLARATION
                                AnnotationSurfaceTarget.PARAMETER -> MacroCallSite.PARAMETER
                            },
                    )
                val annotationCarrier = metadataRegistry.record(snapshot)
                collectedMacroSurfaces +=
                    buildMacroAnnotationSurface(
                        owner = annotated,
                        annotation = annotation,
                        target = target,
                        carrier = carrier,
                        annotationCarrier = annotationCarrier,
                        modifiers = modifiers,
                        carriedAnnotations = carriedAnnotations,
                        containerContext = checkNotNull(containerContext),
                        sourceOwnerEndOffset = sourceOwnerEndOffset,
                    )
            }
        }

        /** 转换单个 annotation call，供普通 annotation 与 macro custom annotation reparse 共用。 */
        fun convertAnnotationCall(
            annotation: CjAnnotation,
            containingSymbol: CfirBasedSymbol<*>,
            sourceOverride: CjSourceElement? = null,
            typeRefOverride: CfirTypeRef? = null,
            calleeReferenceSourceOverride: CjSourceElement? = null,
            argumentListSourceOverride: CjSourceElement? = null,
            macroAttributeOverride: CjMacroAttr? = null,
            macroAttributeTextOverride: String? = null,
            macroAttributeStartOffsetOverride: Int? = null,
        ): CfirAnnotationCall {
            val sourceOffsetDelta = sourceOffsetDelta(sourceOverride, annotation)
            val arguments =
                convertAnnotationArguments(
                    annotation = annotation,
                    macroAttribute = macroAttributeOverride,
                    macroAttributeTextOverride = macroAttributeTextOverride,
                    macroAttributeStartOffsetOverride = macroAttributeStartOffsetOverride,
                    sourceOffsetDelta = sourceOffsetDelta,
                )
            // Keep the complete type spelling in raw CFIR.  A qualified custom
            // annotation such as `@user.C` must not be upgraded to the language
            // builtin `@C` merely because both share the same short name.
            val annotationName =
                annotation.typeReference
                    ?.text
                    ?.trim()
                    ?.takeIf(String::isNotEmpty)
                    ?: annotation.shortName?.asString()
            val compileTimeVisible = annotation.isCompileTimeVisible
            return buildAnnotationCall {
                source = sourceOverride?.let(sourceElementFactory::createSource) ?: annotation.toRawSourceElement()
                typeRef =
                    (typeRefOverride ?: convertTypeRef(annotation.typeReference)).also {
                        it.replaceTypeUseOrigin(org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin.SEMANTIC)
                        (it as? CfirUserTypeRef)?.qualifier?.forEach { part ->
                            part.replaceTypeUseOrigin(org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin.SEMANTIC)
                        }
                    }
                initializeRawAnnotationSyntax(compileTimeVisible, annotationName, context.sourceModuleName, sourceElementFactory)
                argumentList =
                    buildArgumentList {
                        source =
                            argumentListSourceOverride?.let(sourceElementFactory::createSource)
                                ?: annotation.valueArgumentList?.toRawSourceElement()
                        this.arguments.addAll(arguments)
                    }
                calleeReference =
                    buildNamedReference(
                        annotation.shortName ?: Name.identifier("<error>"),
                        // callee 只拥有注解名称；完整 annotation source 会被错误收集器识别为
                        // 注解节点，从而把名称未解析诊断当成重复错误吞掉。无名称的恢复节点
                        // 才保留 annotation 本身作为唯一可用的 source。
                        calleeReferenceSourceOverride
                            ?: annotation.typeReference?.toRawSourceElement()
                            ?: annotation.toRawSourceElement(),
                    )
                containingDeclarationSymbol = containingSymbol
            }
        }

        /** 从 declaration macro expression 直接构造 annotation type ref override。 */
        private fun CjMacroExpression.toAnnotationTypeRefOverride(): CfirTypeRef? {
            val head = macroExpressionHeadSyntax() ?: return null
            val source = sliceMacroExpressionSource(head.nameRange)
            return buildUserTypeRef {
                this.source = source
                qualifier +=
                    head.segmentRanges.map { range ->
                        buildQualifierPart {
                            this.source = sliceMacroExpressionSource(range)
                            name = Name.identifier(CjPsiUtil.unquoteIdentifier(text.substring(range.startOffset, range.endOffset)))
                        }
                    }
            }
        }

        /** 为 annotation type reference 构造不经普通类型解析的 user type ref。 */
        fun buildAnnotationTypeRef(
            typeReference: CjTypeReference,
            sourceOffsetDelta: Int = 0,
        ): CfirTypeRef = typeReference.toCfirOrImplicitTypeRef { it.shiftedBy(sourceOffsetDelta) }

        /** 转换 annotation 参数；CallingConv 特殊语法转换为字符串 literal 参数。 */
        private fun convertAnnotationArguments(
            annotation: CjAnnotation,
            macroAttribute: CjMacroAttr? = null,
            macroAttributeTextOverride: String? = null,
            macroAttributeStartOffsetOverride: Int? = null,
            sourceOffsetDelta: Int = 0,
        ): List<CfirExpression> {
            if (macroAttributeTextOverride != null && macroAttributeStartOffsetOverride != null) {
                return convertMacroAttributeArguments(
                    rawText = macroAttributeTextOverride,
                    startOffset = macroAttributeStartOffsetOverride,
                    factoryContext = annotation,
                )
            }

            if (annotation.valueArgumentList != null) {
                return annotation.valueArguments.mapNotNull(::convertCallArgument)
            }

            if (macroAttribute != null) {
                return convertMacroAttributeArguments(
                    rawText = macroAttribute.text,
                    startOffset = macroAttribute.textRange.startOffset + sourceOffsetDelta,
                    factoryContext = annotation,
                )
            }

            when (annotation.builtInAnnotation?.kind) {
                org.cangnova.cangjie.annotations.BuiltInAnnotationKind.ATTRIBUTE -> {
                    val attributeNode =
                        PsiTreeUtil.findChildOfType(
                            annotation,
                            CjAnntationAttrInAttrbute::class.java,
                        ) ?: return emptyList()
                    // A bare attribute token may be represented by a leaf
                    // below the specialized wrapper rather than by a direct
                    // PSI child.  Collect both token forms from the AST and
                    // restore the official source order by offsets.
                    val attributeItems =
                        buildList {
                            addAll(
                                PsiTreeUtil
                                    .collectElements(attributeNode) { element ->
                                        element.node?.elementType == CjTokens.IDENTIFIER
                                    }.toList(),
                            )
                            addAll(PsiTreeUtil.findChildrenOfType(attributeNode, CjStringTemplateExpression::class.java))
                        }.sortedBy { it.textRange.startOffset }
                    return attributeItems.map { item ->
                        when (item) {
                            is CjStringTemplateExpression -> {
                                convertExpression(item)
                            }

                            else -> {
                                buildLiteralExpression {
                                    source = item.toRawSourceElement()
                                    kind = CfirLiteralKind.STRING
                                    value = item.text
                                }
                            }
                        }
                    }
                }

                org.cangnova.cangjie.annotations.BuiltInAnnotationKind.NUMERIC_OVERFLOW -> {
                    val strategy =
                        PsiTreeUtil.findChildOfType(
                            annotation,
                            CjAnnotationOverflowStrategy::class.java,
                        ) ?: return emptyList()
                    val strategyName =
                        strategy.getOverflowStrategyText()?.trim()?.takeIf(String::isNotEmpty)
                            ?: return emptyList()
                    return listOf(
                        buildNamedAccessExpression {
                            source = strategy.toRawSourceElement()
                            calleeReference =
                                buildNamedReference(
                                    Name.identifier(strategyName),
                                    strategy.toRawSourceElement(),
                                )
                        },
                    )
                }

                org.cangnova.cangjie.annotations.BuiltInAnnotationKind.WHEN -> {
                    val condition = annotation.whenConditionExpression ?: return emptyList()
                    return listOf(convertExpression(condition))
                }

                else -> {
                    Unit
                }
            }

            val callingConvention = PsiTreeUtil.findChildOfType(annotation, CjAnnotationCallingConv::class.java)
            if (callingConvention != null) {
                val source = callingConvention.toRawSourceElement()
                val conventionName = callingConvention.getCallingConventionText() ?: return emptyList()
                return listOf(
                    buildNamedAccessExpression {
                        this.source = source
                        calleeReference =
                            buildNamedReference(
                                Name.identifier(conventionName),
                                source,
                            )
                    },
                )
            }

            return emptyList()
        }

        /**
         * 将宏式 annotation attr `[a: b]` 解析成标准 call argument list。
         *
         * `CjMacroAttr` 和 macro-expression wrapper 头部 attr 的内部都是
         * quote-token 风格文本；这里复用仓颉调用参数
         * parser，使 `@!APILevel[since: "21"]` 和普通 annotation call 产出同一种
         * `CfirNamedArgumentExpression`，供 checker/resolve/import owner 统一消费。
         */
        private fun convertMacroAttributeArguments(
            rawText: String?,
            startOffset: Int?,
            factoryContext: CjAnnotation,
        ): List<CfirExpression> {
            if (rawText == null || startOffset == null) return emptyList()
            val openBracketIndex = rawText.indexOf('[')
            val closeBracketIndex = rawText.lastIndexOf(']')
            if (openBracketIndex < 0 || closeBracketIndex <= openBracketIndex) return emptyList()

            val content = rawText.substring(openBracketIndex + 1, closeBracketIndex)
            if (content.isBlank()) return emptyList()

            val prefix =
                (if (factoryContext.isCompileTimeVisible) "@!" else "@") +
                    checkNotNull(factoryContext.typeReference).text
            val annotationStartOffset = startOffset + openBracketIndex - prefix.length
            // 使用注解自身语法重解析 attr；虚构调用前缀可能长于文件开头的 @A[1]，
            // 以补空格截断该差值会让所有参数 source 偏移。这里保留真实方括号位置。
            val annotationText =
                buildString {
                    repeat(annotationStartOffset) { append(' ') }
                    append(prefix)
                    append(rawText.substring(openBracketIndex, closeBracketIndex + 1))
                    append("\nfunc __annotation_arguments__() {}")
                }
            val file = CjPsiFactory.contextual(factoryContext).createAnnotationOnlyFile(annotationText)
            val annotation =
                checkNotNull(
                    PsiTreeUtil.getParentOfType(file.findElementAt(annotationStartOffset), CjAnnotation::class.java, false),
                )
            return annotation.valueArguments.mapNotNull(::convertCallArgument)
        }

        /** 基于 carrier 推导 containing symbol，并构造 raw annotation call。 */
        private fun buildRawAnnotationCall(
            annotation: CjAnnotation,
            carrier: CfirDeclaration,
        ): CfirAnnotationCall {
            val containingSymbol =
                when (carrier) {
                    is CfirValueParameter -> carrier.containingDeclarationSymbol
                    else -> carrier.symbol
                }
            // 宏式 `annotation attr` 在 PSI 中由 `CjMacroAttr` 承载（节点覆盖 `[` 到 `]`），
            // `CjAnnotation.valueArguments` 为空；这里把 attr 文本与起始偏移一并下传，
            // 让 `convertAnnotationArguments` 走宏分支重解析成标准具名实参，与声明宏路径保持一致。
            val macroAttr = PsiTreeUtil.findChildOfType(annotation, CjMacroAttr::class.java)
            return convertAnnotationCall(
                annotation = annotation,
                containingSymbol = containingSymbol,
                macroAttributeOverride = macroAttr,
                macroAttributeTextOverride = macroAttr?.text,
                macroAttributeStartOffsetOverride = macroAttr?.textRange?.startOffset,
            )
        }

        /** 构造 annotation-site macro surface，并区分 declaration、parameter 与 builtin non-macro。 */
        private fun buildMacroAnnotationSurface(
            owner: CjAnnotated,
            annotation: CjAnnotation,
            target: AnnotationSurfaceTarget,
            carrier: CfirDeclaration,
            annotationCarrier: CfirAnnotationReplaceCarrier,
            modifiers: List<String>,
            carriedAnnotations: List<String>,
            containerContext: MacroSurfaceContainerContext,
            sourceOwnerEndOffset: Int?,
        ): MacroSurface {
            val surfaceId = MacroSurfaceIdGenerator.next()
            val rawSyntax = annotation.text
            val kind =
                if (annotation.isCompileTimeVisible) {
                    MacroSurface.Kind.FORCED
                } else {
                    MacroSurface.Kind.PLAIN
                }
            val qualifiedName = annotationQualifiedName(annotation)
            val valueArgumentList = annotation.valueArgumentList
            val macroAttr = PsiTreeUtil.findChildOfType(annotation, CjMacroAttr::class.java)
            // metadata 切片始终属于当前未投影 PSI 文本；CFIR source 在创建时单独投影。
            val annotationSource = annotation.toUnmappedSourceElement()
            val ownerEndOffset = sourceOwnerEndOffset ?: owner.textRange.endOffset
            val fileText = annotation.containingFile.text
            // annotation slot 只拥有头部；原始宏调用还拥有后续声明/参数输入。
            // 两个范围必须分开，否则 original-call forest 的顺序诊断会丢失完整调用范围。
            val inputTokens =
                MacroPayloadTokenizer
                    .tokenize(
                        fileText.substring(annotationSource.endOffset, ownerEndOffset),
                        annotationSource.endOffset,
                    ).toMacroSurfaceTokens(annotation.toUnmappedSourceElement(), sourceElementFactory)
            val attributePayload =
                macroAttr?.payload ?: valueArgumentList?.let {
                    CjMacroTokenPayload.fromDelimitedElement(
                        element = it,
                        leftDelimiterType = CjTokens.LBRACKET,
                        rightDelimiterType = CjTokens.RBRACKET,
                        tokenContainer = it,
                    )
                }
            val attrTokens =
                MacroPayloadTokenizer
                    .tokenize(
                        attributePayload?.text,
                        attributePayload?.startOffset ?: 0,
                    ).toMacroSurfaceTokens(annotation.toUnmappedSourceElement(), sourceElementFactory)
            val source =
                CjLightSourceElement(
                    lighterASTNode = annotationSource.lighterASTNode,
                    startOffset = annotationSource.startOffset,
                    endOffset = ownerEndOffset,
                    treeStructure = annotationSource.treeStructure,
                    kind = annotationSource.kind,
                )
            val sourceRange =
                MacroSurfaceSourceRange(
                    source = source,
                    startOffset = source.startOffset,
                    endOffset = source.endOffset,
                )
            val scopeContext = macroSurfaceScopeContext()
            val parsingFacts = sourceBoundParsingFacts(annotation.parsingFacts, annotation)
            val replaceHandle =
                CfirReplaceHandle(
                    handleId = surfaceId,
                    ownerSnapshot =
                        context.snapshotMacroOwner(
                            generatedDeclarationVisibility =
                                if (target == AnnotationSurfaceTarget.DECLARATION) {
                                    (carrier as? CfirMemberDeclaration)?.status?.visibility
                                } else {
                                    null
                                },
                        ),
                    carrier = carrier,
                    annotationCarrier = annotationCarrier,
                )

            return when (target) {
                AnnotationSurfaceTarget.DECLARATION -> {
                    MacroSurfaceDecl(
                        surfaceId = surfaceId,
                        qualifiedName = qualifiedName,
                        isQualifiedName = (annotation.typeReference?.typeElement as? CjUserType)?.qualifier != null,
                        kind = kind,
                        parsingFacts = parsingFacts,
                        hasParenthesis = false,
                        attrTokens = attrTokens,
                        hasAttr = macroAttr != null || valueArgumentList != null,
                        inputTokens = inputTokens,
                        sourceRange = sourceRange,
                        scopeContext = scopeContext,
                        modifiers = modifiers,
                        carriedAnnotations = carriedAnnotations,
                        capturedRawSyntax = fileText.substring(source.startOffset, source.endOffset),
                        containerContext = containerContext,
                        replaceHandle = replaceHandle,
                    )
                }

                AnnotationSurfaceTarget.PARAMETER -> {
                    MacroSurfaceParam(
                        surfaceId = surfaceId,
                        qualifiedName = qualifiedName,
                        isQualifiedName = (annotation.typeReference?.typeElement as? CjUserType)?.qualifier != null,
                        kind = kind,
                        parsingFacts = parsingFacts,
                        hasParenthesis = false,
                        attrTokens = attrTokens,
                        hasAttr = macroAttr != null || valueArgumentList != null,
                        inputTokens = inputTokens,
                        sourceRange = sourceRange,
                        scopeContext = scopeContext,
                        modifiers = modifiers,
                        carriedAnnotations = carriedAnnotations,
                        capturedRawSyntax = fileText.substring(source.startOffset, source.endOffset),
                        containerContext = containerContext,
                        replaceHandle = replaceHandle,
                    )
                }
            }
        }

        /** 提取 annotation 的 macro surface 限定名。 */
        private fun annotationQualifiedName(annotation: CjAnnotation): FqName? {
            var type = annotation.typeReference?.typeElement as? CjUserType ?: return null
            val segments = mutableListOf<Name>()
            while (true) {
                segments.add(0, type.referenceExpression?.referencedNameAsName ?: return null)
                type = type.qualifier ?: break
            }
            return if (segments.size == 1) {
                macroSurfaceQualifiedName(segments.single())
            } else {
                FqName.fromSegments(segments.map(Name::asString))
            }
        }

        /** 把短名按当前包上下文提升为 surface 使用的 FQN。 */
        private fun macroSurfaceQualifiedName(name: Name): FqName =
            if (context.packageFqName.isRoot) {
                FqName.topLevel(name)
            } else {
                context.packageFqName.child(name)
            }

        /** 从 modifier list 中按稳定顺序采集 modifier 名称。 */
        private fun collectModifierNames(modifierList: CjModifierList): List<String> =
            CjTokens.MODIFIER_KEYWORDS_ARRAY
                .filter { modifierList.hasModifier(it) }
                .map { it.value }

        /** 直接注解和声明宏使用同一份词法容器符号，保留类及函数作用域。 */
        private fun macroSurfaceScopeContext(): MacroSurfaceScopeContext =
            MacroSurfaceScopeContext(
                packageFqName = context.packageFqName,
                sourceModuleName = context.sourceModuleName,
                enclosingClassFqName = context.containingClassSymbolIfAny?.classId?.asSingleFqName(),
                enclosingFunctionName = enclosingFunctionName(),
            )

        /** 构造 macro surface 所需的语法容器上下文。 */
        private fun macroContainerContext(
            annotated: CjAnnotated,
            target: AnnotationSurfaceTarget,
        ): MacroSurfaceContainerContext =
            MacroSurfaceContainerContext(
                outerDeclarationKind = macroOuterDeclarationKind(target),
                isInsidePrimaryConstructor = annotated.hasParentOfType<CjPrimaryConstructor>(),
                isInsideEnumBody = containerSymbolIfAny is CfirEnumSymbol || annotated.hasParentOfType<CjEnum>(),
                isInsideBlock = context.inLocalContext,
            )

        /** 根据当前 raw builder 上下文推导 macro surface 的外层声明种类。 */
        private fun macroOuterDeclarationKind(target: AnnotationSurfaceTarget): MacroSurfaceContainerContext.OuterDeclarationKind {
            if (context.inLocalContext) {
                return MacroSurfaceContainerContext.OuterDeclarationKind.FUNCTION_BODY
            }

            return when (context.containingClassSymbolIfAny) {
                is CfirInterfaceSymbol -> {
                    MacroSurfaceContainerContext.OuterDeclarationKind.INTERFACE_BODY
                }

                is CfirStructSymbol -> {
                    MacroSurfaceContainerContext.OuterDeclarationKind.STRUCT_BODY
                }

                is CfirEnumSymbol -> {
                    MacroSurfaceContainerContext.OuterDeclarationKind.ENUM_BODY
                }

                is CfirClassLikeSymbol<*> -> {
                    MacroSurfaceContainerContext.OuterDeclarationKind.CLASS_BODY
                }

                else -> {
                    when (target) {
                        AnnotationSurfaceTarget.DECLARATION -> MacroSurfaceContainerContext.OuterDeclarationKind.TOP_LEVEL
                        AnnotationSurfaceTarget.PARAMETER -> MacroSurfaceContainerContext.OuterDeclarationKind.NONE
                    }
                }
            }
        }

        /** 返回当前容器函数名，用于 macro surface scope context。 */
        private fun enclosingFunctionName(): Name? =
            when (val symbol = containerSymbolIfAny) {
                is CfirNamedFunctionSymbol -> symbol.callableId.callableName
                is CfirMainFunctionSymbol -> symbol.callableId.callableName
                is CfirMacroDeclarationSymbol -> symbol.callableId.callableName
                is CfirPropertyAccessorSymbol -> symbol.callableId.callableName
                else -> null
            }

        /** 判断当前 PSI 元素是否拥有指定类型的父节点。 */
        private inline fun <reified T : PsiElement> PsiElement.hasParentOfType(): Boolean {
            var current = parent
            while (current != null) {
                if (current is T) return true
                current = current.parent
            }
            return false
        }

        /** 转换单个类型参数，并合并 where/type constraint 收集到的额外上界。 */
        private fun convertTypeParameter(
            psi: CjTypeParameter,
            containingDeclarationSymbol: CfirBasedSymbol<*>,
            additionalBounds: List<CfirTypeRef> = emptyList(),
        ): CfirTypeParameter {
            val name = Name.identifier(psi.name ?: "<error>")

            return buildSourceDeclaration(CfirTypeParameterSymbol()) { symbol ->
                buildTypeParameter {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    source = psi.toRawSourceElement()
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData

                    attributes = CfirDeclarationAttributes.EMPTY
                    this.containingDeclarationSymbol = containingDeclarationSymbol
                    this.name = name
                    this.bounds.addAll(additionalBounds)
                    addDefaultBoundIfNecessary()
                }
            }
        }

        // ===== 琛ㄨ揪寮忚浆鎹?=====

        /** 按 PSI 表达式具体类型分派到对应 raw CFIR 表达式构建函数。 */
        fun convertExpression(psi: CjExpression): CfirExpression =
            when (psi) {
                is CjBlockExpression -> {
                    convertBlock(psi)
                }

                is CjConstantExpression -> {
                    convertLiteral(psi)
                }

                is CjStringTemplateExpression -> {
                    convertStringTemplate(psi)
                }

                is CjBinaryExpressionWithTypeRHS -> {
                    convertTypeOperator(psi)
                }

                is CjRangeExpression -> {
                    convertRange(psi)
                }

                is CjBinaryExpression -> {
                    convertBinary(psi)
                }

                is CjSliceExpression -> {
                    convertSlice(psi)
                }

                is CjPrefixExpression -> {
                    convertPrefix(psi)
                }

                is CjPostfixExpression -> {
                    convertPostfix(psi)
                }

                is CjUnsafeExpression -> {
                    convertUnsafe(psi)
                }

                is CjOptionalExpression -> {
                    convertOptionalExpression(psi)
                }

                is CjOptionalChainExpression -> {
                    convertOptionalChainExpression(psi)
                }

                is CjDotQualifiedExpression -> {
                    convertDotQualified(psi)
                }

                is CjSafeQualifiedExpression -> {
                    convertDotQualified(psi)
                }

                is CjSimpleNameExpression -> {
                    convertNameReference(psi)
                }

                is CjIfExpression -> {
                    convertIf(psi)
                }

                is CjMatchExpression -> {
                    convertMatch(psi)
                }

                is CjLetExpression -> {
                    convertLetPatternExpression(psi)
                }

                is CjForExpression -> {
                    convertFor(psi)
                }

                is CjWhileExpression -> {
                    convertWhile(psi)
                }

                is CjDoWhileExpression -> {
                    convertDoWhile(psi)
                }

                is CjReturnExpression -> {
                    convertReturn(psi)
                }

                is CjBreakExpression -> {
                    buildBreakExpression(psi.toRawSourceElement())
                }

                is CjContinueExpression -> {
                    buildContinueExpression(psi.toRawSourceElement())
                }

                is CjThrowExpression -> {
                    convertThrow(psi)
                }

                is CjPerformExpression -> {
                    convertPerform(psi)
                }

                is CjResumeExpression -> {
                    convertResume(psi)
                }

                is CjTryExpression -> {
                    convertTry(psi)
                }

                is CjLambdaExpression -> {
                    convertLambda(psi)
                }

                is CjAnnotatedExpression -> {
                    convertAnnotatedExpression(psi)
                }

                is CjIfAvailableExpression -> {
                    convertIfAvailable(psi)
                }

                is CjParenthesizedExpression -> {
                    psi.expression?.let { convertExpression(it) }
                        ?: buildErrorExpression(psi.toSourceElement(), "Empty parenthesized expression")
                }

                is CjArrayAccessExpression -> {
                    convertSubscript(psi)
                }

                is CjCollectionLiteralExpression -> {
                    convertArrayLiteral(psi)
                }

                is CjTupleExpression -> {
                    convertTupleLiteral(psi)
                }

                is CjIsExpression -> {
                    convertTypeCheck(psi)
                }

                is CjSynchronizedExpression -> {
                    convertSynchronized(psi)
                }

                is CjQuoteExpression -> {
                    convertQuote(psi)
                }

                is CjMacroExpression -> {
                    convertMacroExpression(psi)
                }

                is CjCallExpression -> {
                    convertCall(psi)
                }

                is CjThisExpression -> {
                    buildThisReceiverExpression {
                        source = psi.toRawSourceElement()
                        calleeReference =
                            buildThisReference {
                                source = psi.toRawSourceElement()
                                isImplicit = false
                            }
                    }
                }

                is CjSuperExpression -> {
                    buildSuperReceiverExpression {
                        val sourceElement = psi.toRawSourceElement()
                        source = sourceElement
                        calleeReference =
                            buildSuperReference {
                                source = sourceElement.fakeElement(CjFakeSourceElementKind.ReferenceInAtomicQualifiedAccess)
                                superTypeRef = buildImplicitTypeRef()
                            }
                    }
                }

                // 与 LightTree 路径同形：错误节点用 PSI 节点类型名（`VARIABLE`、`SLICE_EXPRESSION` …）而不是
                // PSI 实现类名（`CjPatternVariable`、`CjSliceExpression` …），两条 raw builder 的渲染必须一致。
                else -> {
                    buildErrorExpression(psi.toSourceElement(), "Unsupported expression: ${psi.node.elementType}")
                }
            }

        /**
         * quest 后缀在 PSI 中先包装为 `CjOptionalExpression`。
         *
         * Raw CFIR 只承接这层语法包装，不在这里展开 optional chain 语义。
         */
        private fun convertOptionalExpression(psi: CjOptionalExpression): CfirExpression {
            val baseExpression =
                psi.children.filterIsInstance<CjExpression>().firstOrNull()
                    ?: return buildErrorExpression(psi.toSourceElement(), "Malformed optional expression: missing base expression")
            return buildOptionalExpression {
                source = psi.toRawSourceElement()
                expression = convertExpression(baseExpression)
            }
        }

        /**
         * 整条 optional chain 在 PSI 末尾统一封装为 `CjOptionalChainExpression`。
         *
         * 链内部的成员访问、调用、索引仍按普通表达式树构造，外层再由该节点统一承接。
         */
        private fun convertOptionalChainExpression(psi: CjOptionalChainExpression): CfirExpression {
            val chainExpression =
                psi.children.filterIsInstance<CjExpression>().firstOrNull()
                    ?: return buildErrorExpression(psi.toSourceElement(), "Malformed optional chain expression: missing chain body")
            return buildOptionalChainExpression {
                source = psi.toRawSourceElement()
                expression = convertExpression(chainExpression)
            }
        }

        /** 把声明或表达式 PSI 包装成可放入 block 的 CFIR statement。 */
        private inline fun CjElement.toCfirStatement(errorReasonLazy: () -> String): CfirStatement {
            val cfir =
                when (this) {
                    // 函数体中的 `@Anno decl` 与文件/类型体中的形状相同：PSI
                    // 将其表示为 CjMacroExpression。必须先恢复 declaration carrier，
                    // 让 annotation slot、macro surface 和 local scope 事实走同一入口；
                    // 作为普通 expression 转换会丢失 slot snapshot。
                    is CjMacroExpression -> {
                        convertTopLevelMacroDeclaration(this) ?: convertExpression(this)
                    }

                    is CjDeclaration -> {
                        convertDeclaration(this)
                    }

                    is CjExpression -> {
                        convertExpression(this)
                    }

                    else -> {
                        buildErrorExpressionNode {
                            source = toRawSourceElement()
                            diagnostic = ConeSimpleDiagnostic(errorReasonLazy())
                        }
                    }
                }

            return when (cfir) {
                is CfirStatement -> {
                    cfir
                }

                else -> {
                    buildErrorExpressionNode {
                        source = toRawSourceElement()
                        diagnostic = ConeSimpleDiagnostic(errorReasonLazy())
                        nonExpressionElement = cfir
                    }
                }
            }
        }

        /** 转换 block 表达式，并展开无 annotation 的普通嵌套 block。 */
        fun convertBlock(psi: CjBlockExpression): CfirBlock {
            val statements =
                withLocalContext {
                    buildList {
                        for (stmt in psi.statements) {
                            ProgressManager.checkCanceled()
                            val cfirStatement = stmt.toCfirStatement { "Statement expected: ${stmt.text}" }
                            val isForLoopBlock =
                                cfirStatement is CfirBlock && cfirStatement.source?.kind == CjFakeSourceElementKind.DesugaredForLoop
                            if (cfirStatement !is CfirBlock || isForLoopBlock || cfirStatement.annotations.isNotEmpty()) {
                                add(cfirStatement)
                            } else {
                                addAll(cfirStatement.statements)
                            }
                        }
                    }
                }
            return buildBlock {
                source = psi.toRawSourceElement()
                this.statements.addAll(statements)
            }
        }

        // ---- Literal ----

        /** 转换基础常量 literal 表达式。 */
        private fun convertLiteral(psi: CjConstantExpression): CfirLiteralExpression {
            val text = psi.text
            val elementType = psi.node.elementType
            val (kind, value) =
                when (elementType) {
                    INTEGER_CONSTANT -> CfirLiteralKind.INT to text
                    FLOAT_CONSTANT -> CfirLiteralKind.FLOAT to CfirFloatConstantEvalUtils.parseFloatLiteral(text)
                    RUNE_CONSTANT -> CfirLiteralKind.RUNE to text
                    CHARACTER_BYTE_CONSTANT -> CfirLiteralKind.BYTE to byteLiteralCodePointOrNull(text)
                    BOOLEAN_CONSTANT -> CfirLiteralKind.BOOLEAN to (text == "true")
                    UNIT_CONSTANT -> CfirLiteralKind.UNIT to null
                    else -> CfirLiteralKind.STRING to text
                }
            return buildLiteralExpression {
                source = psi.toRawSourceElement()
                this.kind = kind
                this.value = value
            }
        }

        /** 转换字符串模板；有插值时构造 string interpolation 表达式。 */
        private fun convertStringTemplate(psi: CjStringTemplateExpression): CfirExpression {
            if (!psi.hasInterpolation()) {
                return buildLiteralExpression {
                    source = psi.toRawSourceElement()
                    kind = CfirLiteralKind.STRING
                    value = psi.stringContent
                }
            }
            val parts =
                psi.entries.mapNotNull { entry ->
                    when (entry) {
                        is CjStringTemplateEntryWithExpression -> {
                            entry.expression?.let { convertExpression(it) }
                        }

                        else -> {
                            buildLiteralExpression {
                                source = entry.toRawSourceElement()
                                kind = CfirLiteralKind.STRING
                                value = entry.text
                            }
                        }
                    }
                }
            return buildStringInterpolation {
                source = psi.toRawSourceElement()
                this.parts.addAll(parts)
            }
        }

        // ---- Binary & Unary ----

        /** 转换二元表达式、赋值表达式和可重载二元运算。 */
        private fun convertBinary(psi: CjBinaryExpression): CfirExpression {
            val left =
                psi.left?.let { convertExpression(it) }
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing left operand")
            val right =
                psi.right?.let { convertExpression(it) }
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing right operand")
            val opToken = psi.operationToken

            if (opToken.isAssignmentToken()) {
                if (opToken == CjTokens.EQ) {
                    // 多重赋值 `(a, b, ...) = rhs` 保持结构化的元组左值，不在建树期脱糖：
                    // 官方 `Sema/TypeCheckExpr/AssignExpr.cpp` 的 `CheckMultipleAssignExpr`
                    // 一次性按 tuple 结构判定元数/嵌套/分量类型，并统一报
                    // `sema_mismatched_types_multiple_assign`（范围锚在 RHS）。脱糖成
                    // 「临时绑定 + 逐元素下标赋值」会让合成节点泄漏诊断（合成名字重复、
                    // RHS 短于目标数时的内建下标越界），也让 resolve 层的多重赋值判定失效。
                    return buildAssignment {
                        source = psi.toRawSourceElement()
                        lValue = left
                        rValue = right
                    }
                }
                val operation = opToken.toCompoundAssignName() ?: Name.identifier("<error>")
                return buildAugmentedAssignment {
                    source = psi.toRawSourceElement()
                    this.operation = operation
                    operationSource = psi.operationReference.toRawSourceElement()
                    leftArgument = left
                    rightArgument = right
                }
            }

            // 閫昏緫/绌哄悎/绠￠亾
            opToken.toBinaryOpKind()?.let { kind ->
                return buildBinaryOp {
                    source = psi.toRawSourceElement()
                    this.kind = kind
                    this.left = left
                    this.right = right
                }
            }

            // 姣旇緝
            opToken.toComparisonOp()?.let { op ->
                return buildComparisonExpression {
                    source = psi.toRawSourceElement()
                    operation = op
                    this.left = left
                    this.right = right
                }
            }

            // 可重载运算符转换为函数调用
            val operatorName = opToken.toBinaryName() ?: Name.identifier("<op:$opToken>")
            return buildFunctionCall {
                source = psi.toRawSourceElement()
                calleeReference = buildNamedReference(operatorName, psi.toRawSourceElement())
                argumentList =
                    buildArgumentList {
                        arguments.add(right)
                    }
                explicitReceiver = left
                origin = CfirFunctionCallOrigin.Operator
            }
        }

        /**
         * 把元组解构赋值脱糖为「临时绑定 + 逐元素赋值」的 block。
         *
         * `(a, b) = rhs` 展开为：
         * ```
         * let <destructuring-0> = rhs
         * a = <destructuring-0>[0]
         * b = <destructuring-0>[1]
         * ```
         *
         * 引入临时绑定是为了让右值只求值一次；每条合成赋值的 source 锚定在对应左值元素上，
         * 使左值可写性、初始化、const 求值等诊断落在元素本身而不是整条赋值上。
         *
         * 脱糖在建树期完成，因此所有下游消费方（赋值合法性检查、初始化流分析、const 求值、
         * DFA）看到的都是普通赋值，无需各自重新实现元组左值语义。
         */
        private fun desugarDestructuringAssignment(
            psi: CjBinaryExpression,
            targets: CfirTupleLiteral,
            rValue: CfirExpression,
        ): CfirExpression {
            val fakeSource =
                psi
                    .toRawSourceElement()
                    .fakeElement(CjFakeSourceElementKind.DesugaredDestructuringAssignment)
            val statements = mutableListOf<CfirStatement>()
            expandDestructuringTargets(targets, rValue, fakeSource, statements, nextTemporaryId = 0)
            return buildBlock {
                source = fakeSource
                this.statements.addAll(statements)
            }
        }

        /**
         * 逐层展开解构目标，把生成的临时绑定与赋值语句追加到 [out]。
         *
         * 嵌套元组各自分配临时绑定；名字必须逐层唯一，否则内层绑定会遮蔽外层，
         * 导致外层后续元素的下标读取解析到错误的绑定上。返回下一个可用的临时绑定编号。
         */
        private fun expandDestructuringTargets(
            targets: CfirTupleLiteral,
            rValue: CfirExpression,
            fakeSource: CjSourceElement,
            out: MutableList<CfirStatement>,
            nextTemporaryId: Int,
        ): Int {
            val temporaryName = Name.special("<destructuring-$nextTemporaryId>")
            var temporaryId = nextTemporaryId + 1
            out.add(buildDestructuringTemporary(temporaryName, rValue, fakeSource))

            targets.elements.forEachIndexed { index, target ->
                val elementRead =
                    buildSubscriptExpression {
                        source = fakeSource
                        receiver =
                            buildNamedAccessExpression {
                                source = fakeSource
                                calleeReference = buildNamedReference(temporaryName, fakeSource)
                            }
                        indices.add(
                            buildLiteralExpression {
                                source = fakeSource
                                kind = CfirLiteralKind.INT
                                value = index.toString()
                            },
                        )
                    }

                if (target is CfirTupleLiteral) {
                    temporaryId = expandDestructuringTargets(target, elementRead, fakeSource, out, temporaryId)
                } else {
                    out.add(
                        buildAssignment {
                            // 锚点落在左值元素上，而不是整条 `(a, b) = rhs`
                            source = target.source ?: fakeSource
                            this.lValue = target
                            this.rValue = elementRead
                        },
                    )
                }
            }
            return temporaryId
        }

        /**
         * 构造承载解构右值的不可变合成局部绑定。
         *
         * 仓颉的局部 `let` 是模式绑定，名字由 binding pattern 承载，
         * 因此这里构造 [CfirPatternVariable] 而非 property，
         * 使其能像普通局部变量一样在 body resolve 阶段进入作用域并被后续下标读取引用。
         */
        private fun buildDestructuringTemporary(
            name: Name,
            rValue: CfirExpression,
            fakeSource: CjSourceElement,
        ): CfirPatternVariable {
            val temporaryStatus = cloneDeclarationStatus(CfirDeclarationStatusImpl.DEFAULT)
            return buildSourceDeclaration(CfirPatternVariableSymbol(callableIdFor(name))) { symbol ->
                buildPatternVariable {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    source = fakeSource
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData

                    attributes = CfirDeclarationAttributes.EMPTY
                    isLocal = true
                    status = temporaryStatus
                    returnTypeRef = buildImplicitTypeRef()
                    isTypeImplicit = true
                    pattern =
                        buildBindingPattern {
                            source = fakeSource
                            this.name = name
                            bindingVariable =
                                createPatternBindingVariable(
                                    source = fakeSource,
                                    name = name,
                                    status = temporaryStatus,
                                    isLocal = true,
                                    isVar = false,
                                    returnTypeRef = buildImplicitTypeRef(),
                                )
                        }
                    initializer = rValue
                    isVar = false
                }
            }
        }

        private fun convertRange(psi: CjRangeExpression): CfirRangeExpression {
            val start =
                psi.startExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing range start")
            val end =
                psi.stopExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing range end")
            val step = psi.step?.let { convertExpression(it) }
            return buildRangeExpression {
                source = psi.toRawSourceElement()
                this.start = start
                this.end = end
                this.step = step
                isInclusive = psi.operationToken == CjTokens.RANGEEQ
            }
        }

        /**
         * 转换切片表达式（`SLICE_EXPRESSION`）。
         *
         * 解析器只在两种形态上产出该节点：操作符**前**有表达式（`x..`，`x` 是起点，缺终点，`CangJieExpressionParsing` 的
         * `RANGE RBRACKET` 分支）与操作符**后**有表达式（`..x`，`x` 是终点，缺起点，`parsePefixSliceExpression`）。
         * 与 `LightTreeRawCfirExpressionBuilder.convertSlice` 同形：CFIR 统一用 [CfirRangeExpression] 承接切片，缺失的一端保留为
         * error expression，这样区间类型推断与下标语义仍能沿用完整的 Range 管线（`..` token 是裸叶节点，没有 `OPERATION_REFERENCE`
         * 包裹，所以不能读 `CjUnaryExpression.operationToken`）。
         */
        private fun convertSlice(psi: CjSliceExpression): CfirExpression {
            val start =
                psi.startExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing range start")
            val end =
                psi.stopExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing range end")
            return buildRangeExpression {
                source = psi.toRawSourceElement()
                this.start = start
                this.end = end
                step = null
                isInclusive = psi.isInclusive
            }
        }

        /** 转换前缀一元表达式，递增/递减使用专用节点，其余转为 operator call。 */
        private fun convertPrefix(psi: CjPrefixExpression): CfirExpression {
            if (psi.operationToken == CjTokens.MINUS) {
                val baseLiteral = psi.baseExpression as? CjConstantExpression
                if (baseLiteral != null) {
                    // 官方 `ParserImpl::ParseNegativeLiteral`（`ParseAtom.cpp:154-173`）在解析期把 `-` 与
                    // INTEGER_LITERAL、FLOAT_LITERAL 合成同一个带符号 `LitConstExpr`；Kotlin psi2fir 的
                    // `convertUnaryPlusMinusCallOnIntegerLiteralIfNecessary`（`AbstractRawFirBuilder.kt:581-603`）
                    // 同形。符号进入字面量的 value，不留一个需要事后回扫源码文本才能还原符号的前缀表达式。
                    // 括号形态不折叠：官方此时把内层恢复为正字面量按其值域判断。
                    if (baseLiteral.node.elementType == INTEGER_CONSTANT) {
                        return buildLiteralExpression {
                            source = psi.toRawSourceElement()
                            kind = CfirLiteralKind.INT
                            value = "-${baseLiteral.text}"
                        }
                    }
                    if (baseLiteral.node.elementType == FLOAT_CONSTANT) {
                        val parsed = CfirFloatConstantEvalUtils.parseFloatLiteral(baseLiteral.text)
                        if (parsed != null) {
                            return buildLiteralExpression {
                                source = psi.toRawSourceElement()
                                kind = CfirLiteralKind.FLOAT
                                value = -parsed
                            }
                        }
                    }
                }
            }
            val base =
                psi.baseExpression?.let { convertExpression(it) }
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing prefix operand")
            val opName = psi.operationToken.toPrefixUnaryName() ?: Name.identifier("<prefix>")
            if (psi.operationToken == CjTokens.PLUSPLUS || psi.operationToken == CjTokens.MINUSMINUS) {
                return buildIncrementDecrementExpression {
                    source = psi.toRawSourceElement()
                    isPrefix = true
                    operationName = opName
                    expression = base
                    operationSource = psi.operationReference.toRawSourceElement()
                }
            }
            return buildFunctionCall {
                source = psi.toRawSourceElement()
                calleeReference = buildNamedReference(opName, psi.toRawSourceElement())
                argumentList = buildArgumentList()
                explicitReceiver = base
                origin = CfirFunctionCallOrigin.Operator
            }
        }

        /** 转换后缀一元表达式，递增/递减使用专用节点，其余转为 operator call。 */
        private fun convertPostfix(psi: CjPostfixExpression): CfirExpression {
            val base =
                psi.baseExpression?.let { convertExpression(it) }
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing postfix operand")
            val opName = psi.operationToken.toPostfixUnaryName() ?: Name.identifier("<postfix>")
            if (psi.operationToken == CjTokens.PLUSPLUS || psi.operationToken == CjTokens.MINUSMINUS) {
                return buildIncrementDecrementExpression {
                    source = psi.toRawSourceElement()
                    isPrefix = false
                    operationName = opName
                    expression = base
                    operationSource = psi.operationReference.toRawSourceElement()
                }
            }
            return buildFunctionCall {
                source = psi.toRawSourceElement()
                calleeReference = buildNamedReference(opName, psi.toRawSourceElement())
                argumentList = buildArgumentList()
                explicitReceiver = base
                origin = CfirFunctionCallOrigin.Operator
            }
        }

        // ---- Call & Access ----

        /** 转换调用表达式、spawn 表达式和仅带类型实参的 named access。 */
        private fun convertCall(psi: CjCallExpression): CfirExpression {
            if (psi is CjSpawnExpression) {
                val lambda = psi.lambdaExpression ?: return buildErrorExpression(psi.toRawSourceElement(), "spawn requires its task lambda")
                val task = convertLambda(lambda)
                val ctxArg =
                    psi.valueArgumentList
                        ?.arguments
                        ?.firstOrNull()
                        ?.getArgumentExpression()
                        ?.let { convertExpression(it) }
                return buildSpawnExpression {
                    source = psi.toRawSourceElement()
                    this.task = task
                    this.threadContextArgument = ctxArg
                }
            }

            val callee = psi.calleeExpression

            /**
             * 对齐 Kotlin FIR raw builder：
             *
             * `f(1) { ... }` 语义上仍然是一次对 `f` 的调用，
             * 尾随 lambda 只是最后一个实参，不应该在 CFIR 中退化成
             * “把 `f(1)` 当作 callee 名称的另一层调用”。
             *
             * 仓颉当前 PSI 把这类语法表示成：
             *   outerCall(callee = innerCall, lambdaArguments = [...])
             * 因此这里需要显式扁平化，把内层普通实参与外层尾随 lambda
             * 合并成同一个调用的 argument list。
             */
            if (callee is CjCallExpression && psi.valueArgumentList == null && psi.lambdaArguments.isNotEmpty()) {
                val flattenedCallee = callee.calleeExpression
                val flattenedArguments =
                    callee.valueArguments.mapNotNull(::convertCallArgument) +
                        psi.lambdaArguments.mapNotNull(::convertCallArgument)
                val flattenedTypeArguments = extractCallTypeArguments(callee, flattenedCallee)
                val (receiver, reference) = resolveCalleeReference(flattenedCallee)
                val varraySizeLiteral = extractVArraySizeLiteral(callee, flattenedCallee)

                return buildFunctionCall {
                    source = callee.toRawSourceElement()
                    calleeReference = reference
                    argumentList =
                        buildArgumentList {
                            source = callee.valueArgumentList?.toRawSourceElement()
                            arguments.addAll(flattenedArguments)
                        }
                    explicitReceiver = receiver
                    typeArguments.addAll(flattenedTypeArguments)
                    origin = callOriginFor(flattenedCallee)
                    hasTrailingLambda = true
                    this.varraySizeLiteral = varraySizeLiteral
                }
            }

            val typeArgs = extractCallTypeArguments(psi, callee)
            val varraySizeLiteral = extractVArraySizeLiteral(psi, callee)

            tryBuildTypeConversion(psi, callee, typeArgs)?.let { return it }

            // valueArguments 已经包含了 lambdaArguments，不需要再单独处理
            val allArgs = psi.valueArguments.mapNotNull(::convertCallArgument)
            val (receiver, reference) = resolveCalleeReference(callee)

            if (psi.valueArgumentList == null && psi.lambdaArguments.isEmpty() && typeArgs.isNotEmpty()) {
                return buildNamedAccessExpression {
                    source = psi.toRawSourceElement()
                    calleeReference = reference
                    explicitReceiver = receiver
                    typeArguments.addAll(typeArgs)
                }
            }

            return buildFunctionCall {
                source = psi.callSourceWithoutTrailingLambda()
                calleeReference = reference
                argumentList =
                    buildArgumentList {
                        source = psi.valueArgumentList?.toRawSourceElement()
                        arguments.addAll(allArgs)
                    }
                explicitReceiver = receiver
                typeArguments.addAll(typeArgs)
                origin = callOriginFor(callee)
                hasTrailingLambda = psi.lambdaArguments.isNotEmpty()
                this.varraySizeLiteral = varraySizeLiteral
            }
        }

        /**
         * 仓颉尾随 lambda 在 PSI 中属于外层 CALL_EXPRESSION，但 CFIR 的调用主体
         * source 应对应“callee + 普通实参/类型实参”本身；lambda 已作为独立实参保留。
         */
        private fun CjCallExpression.callSourceWithoutTrailingLambda(): CjSourceElement {
            if (lambdaArguments.isEmpty()) return toRawSourceElement()

            val startOffset = textRange.startOffset
            val fileText = containingFile?.text ?: return toRawSourceElement()
            var endOffset =
                lambdaArguments
                    .firstOrNull()
                    ?.asElement()
                    ?.textRange
                    ?.startOffset
                    ?: return toRawSourceElement()

            while (endOffset > startOffset && fileText.getOrNull(endOffset - 1)?.isWhitespace() == true) {
                endOffset--
            }
            if (endOffset <= startOffset) return toRawSourceElement()

            return toRawSourceElement(
                CjFakeSourceElementKind.SyntheticCall,
                CjSourceElementOffsetStrategy.Custom.Initialized(startOffset, endOffset),
            )
        }

        /** 将调用实参转换为结构化的 named/inout 包装表达式。 */
        private fun convertCallArgument(argument: ValueArgument): CfirExpression? {
            val convertedExpression =
                when (argument) {
                    is CjLambdaArgument -> {
                        argument.getLambdaExpression()?.let { lambda ->
                            convertLambda(lambda).also { anonymousFunctionExpression ->
                                anonymousFunctionExpression.replaceIsTrailingLambda(true)
                            }
                        }
                    }

                    else -> {
                        argument.getArgumentExpression()?.let { convertExpression(it) }
                    }
                } ?: return null

            val isInout = (argument as? CjValueArgument)?.isInout == true
            val wrapped =
                if (isInout) {
                    buildInoutArgumentExpression {
                        source = argument.getArgumentExpression()?.toRawSourceElement()
                            ?: argument.asElement().toRawSourceElement()
                        expression = convertedExpression
                    }
                } else {
                    convertedExpression
                }

            val argumentName = argument.getArgumentName() ?: return wrapped
            return buildNamedArgumentExpression {
                source = argument.asElement().toRawSourceElement()
                this.argumentName = argumentName.asName
                nameSource = argumentName.referenceExpression?.toRawSourceElement()
                expression = wrapped
            }
        }

        /** 尝试把 `Int(x)` 等基础类型调用直接构造成类型转换表达式。 */
        private fun tryBuildTypeConversion(
            psi: CjCallExpression,
            callee: CjExpression?,
            typeArgs: List<CfirTypeRef>,
        ): CfirExpression? {
            val targetKind =
                (callee as? CjNameBasicReferenceExpression)
                    ?.primitiveTypeConversionKindOrNull()
                    ?: return null
            if (psi.valueArgumentList == null || psi.lambdaArguments.isNotEmpty() || typeArgs.isNotEmpty()) {
                return buildErrorExpression(psi.toSourceElement(), "Malformed primitive type conversion")
            }

            val valueArgument =
                psi.valueArguments.singleOrNull()
                    ?: return buildErrorExpression(psi.toSourceElement(), "Malformed primitive type conversion")
            if (valueArgument.isNamed()) {
                return buildErrorExpression(psi.toSourceElement(), "Malformed primitive type conversion")
            }
            val argumentExpression =
                valueArgument.getArgumentExpression()
                    ?: return buildErrorExpression(
                        valueArgument.asElement().toSourceElement(),
                        "Missing primitive type conversion argument",
                    )

            return buildTypeConversion {
                source = psi.toRawSourceElement()
                argument = convertExpression(argumentExpression)
                targetTypeRef =
                    buildBasicTypeRef {
                        typeUseOrigin = org.cangnova.cangjie.cfir.types.CfirTypeRefOrigin.SOURCE
                        source = callee.toRawSourceElement()
                        name = Name.identifier(targetKind.typeName)
                    }
            }
        }

        /** 识别可由调用语法触发的基础类型转换目标。 */
        private fun CjNameBasicReferenceExpression.primitiveTypeConversionKindOrNull(): PrimitiveTypeKind? =
            PrimitiveTypeKind.entries.firstOrNull {
                it.isExposedBuiltinClassifier && it.typeName == referencedName
            }

        /** 把 callee 表达式拆成显式 receiver 与待解析的具名引用。 */
        private fun resolveCalleeReference(callee: CjExpression?): Pair<CfirExpression?, CfirNamedReference> {
            return when (callee) {
                is CjSimpleNameExpression -> {
                    null to
                        buildNamedReference(
                            callee.cfirReferencedNameAsName,
                            callee.toRawSourceElement(),
                        )
                }

                is CjThisExpression -> {
                    null to
                        buildNamedReference(
                            Name.identifier("this"),
                            callee.toRawSourceElement(),
                        )
                }

                is CjSuperExpression -> {
                    null to
                        buildNamedReference(
                            Name.identifier("super"),
                            callee.toRawSourceElement(),
                        )
                }

                is CjDotQualifiedExpression -> {
                    val selector = callee.selectorExpression
                    if (selector is CjCallExpression) {
                        return convertExpression(callee) to
                            buildNamedReference(
                                OperatorNameConventions.INVOKE,
                                callee.toRawSourceElement(),
                            )
                    }

                    val recv = convertExpression(callee.receiverExpression)
                    val ref =
                        when (selector) {
                            is CjSimpleNameExpression -> {
                                buildNamedReference(selector.cfirReferencedNameAsName, selector.toRawSourceElement())
                            }

                            else -> {
                                buildNamedReference(Name.identifier("<error>"), selector?.toRawSourceElement())
                            }
                        }
                    recv to ref
                }

                null -> {
                    null to buildNamedReference(Name.identifier("<error>"))
                }

                else -> {
                    convertExpression(callee) to
                        buildNamedReference(
                            OperatorNameConventions.INVOKE,
                            callee.toRawSourceElement(),
                        )
                }
            }
        }

        /**
         * 仓颉把构造器 delegation 写在 constructor body 里，但它仍然不是普通函数调用。
         * Raw CFIR 阶段先把这层语义入口显式编码到 origin 中，后续 resolve/checker 才能分流。
         */
        private fun callOriginFor(callee: CjExpression?): CfirFunctionCallOrigin =
            when (callee) {
                is CjThisExpression -> {
                    CfirFunctionCallOrigin.ConstructorDelegationThis
                }

                is CjSuperExpression -> {
                    CfirFunctionCallOrigin.ConstructorDelegationSuper
                }

                is CjSimpleNameExpression -> {
                    if (callee.referencedName in setOf("createMock", "createSpy")) {
                        CfirFunctionCallOrigin.MockIntrinsic
                    } else {
                        CfirFunctionCallOrigin.Regular
                    }
                }

                is CjQualifiedExpression -> {
                    val selector = callee.selectorExpression as? CjSimpleNameExpression
                    if (selector?.referencedName in setOf("createMock", "createSpy")) {
                        CfirFunctionCallOrigin.MockIntrinsic
                    } else {
                        CfirFunctionCallOrigin.Regular
                    }
                }

                else -> {
                    CfirFunctionCallOrigin.Regular
                }
            }

        /** 从调用表达式或 callee selector 中提取显式类型实参。 */
        private fun extractCallTypeArguments(
            callExpression: CjCallExpression,
            calleeExpression: CjExpression?,
        ): List<CfirTypeRef> {
            val directTypeArguments = callExpression.typeArguments.map { convertTypeRef(it.typeReference) }
            if (directTypeArguments.isNotEmpty()) return directTypeArguments

            val calleeTypeArguments =
                when (calleeExpression) {
                    is CjSimpleNameExpression -> {
                        calleeExpression.getTypeArguments().map { convertTypeRef(it.typeReference) }
                    }

                    is CjQualifiedExpression -> {
                        val selectorName = calleeExpression.selectorExpression as? CjSimpleNameExpression
                        selectorName?.getTypeArguments()?.map { convertTypeRef(it.typeReference) }.orEmpty()
                    }

                    else -> {
                        emptyList()
                    }
                }
            return calleeTypeArguments
        }

        /** 提取 `VArray` 构造调用携带的字面量大小。 */
        private fun extractVArraySizeLiteral(
            callExpression: CjCallExpression,
            calleeExpression: CjExpression?,
        ): String? {
            if ((calleeExpression as? CjSimpleNameExpression)?.referencedName != "VArray") return null
            return callExpression.typeArgumentList?.varrayLiteral?.text
                ?: calleeExpression.getTypeArgumentList()?.varrayLiteral?.text
        }

        /** 转换点访问或安全访问表达式。 */
        private fun convertDotQualified(psi: CjQualifiedExpression): CfirExpression {
            val receiver = convertExpression(psi.receiverExpression)
            val selector =
                psi.selectorExpression
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing selector")

            if (selector is CjCallExpression) {
                val callArguments = selector.valueArguments.mapNotNull(::convertCallArgument)
                val typeArgs = extractCallTypeArguments(selector, selector.calleeExpression)
                val callee = selector.calleeExpression
                val ref =
                    if (callee is CjSimpleNameExpression) {
                        buildNamedReference(callee.cfirReferencedNameAsName, callee.toRawSourceElement())
                    } else {
                        buildNamedReference(
                            Name.identifier(CjPsiUtil.unquoteIdentifier(callee?.text ?: "<error>")),
                            callee?.toRawSourceElement(),
                        )
                    }

                return buildFunctionCall {
                    source = psi.toRawSourceElement()
                    calleeReference = ref
                    argumentList =
                        buildArgumentList {
                            source = selector.valueArgumentList?.toRawSourceElement()
                            arguments.addAll(callArguments)
                        }
                    explicitReceiver = receiver
                    typeArguments.addAll(typeArgs)
                    origin = CfirFunctionCallOrigin.Regular
                    hasTrailingLambda = selector.lambdaArguments.isNotEmpty()
                }
            }

            if (selector is CjSimpleNameExpression) {
                val typeArgs = selector.getTypeArguments().map { convertTypeRef(it.typeReference) }
                if (typeArgs.isNotEmpty()) {
                    return buildNamedAccessExpression {
                        source = psi.toRawSourceElement()
                        calleeReference =
                            buildNamedReference(selector.cfirReferencedNameAsName, selector.toRawSourceElement())
                        explicitReceiver = receiver
                        typeArguments.addAll(typeArgs)
                    }
                }
                return buildNamedAccessExpression {
                    source = psi.toRawSourceElement()
                    calleeReference =
                        buildNamedReference(selector.cfirReferencedNameAsName, selector.toRawSourceElement())
                    explicitReceiver = receiver
                }
            }

            return buildErrorExpression(psi.toSourceElement(), "Unsupported selector: ${selector.javaClass.simpleName}")
        }

        /** 转换裸名称引用和带类型实参的名称访问。 */
        private fun convertNameReference(psi: CjSimpleNameExpression): CfirExpression {
            val referencedName = psi.cfirReferencedNameAsName
            val typeArguments = psi.getTypeArguments()
            if (referencedName.asString() == "this" && typeArguments.isEmpty()) {
                return buildThisReceiverExpression {
                    source = psi.toRawSourceElement()
                    calleeReference =
                        buildThisReference {
                            source = psi.toRawSourceElement()
                            isImplicit = false
                        }
                }
            }

            return buildNamedAccessExpression {
                source = psi.toRawSourceElement()
                calleeReference = buildNamedReference(referencedName, psi.toRawSourceElement())
                this.typeArguments.addAll(typeArguments.map { convertTypeRef(it.typeReference) })
            }
        }

        // ---- Control Flow ----

        /** 转换官方 `IfAvailableExpr`，保留条件与两个 lambda 分支。 */
        private fun convertIfAvailable(psi: CjIfAvailableExpression): CfirIfAvailableExpression {
            val condition =
                psi.condition?.let(::convertExpression)
                    ?: buildErrorExpression(psi.toRawSourceElement(), "Missing IfAvailable condition")
            val branchExpressions = psi.branchExpressions
            val thenBranch =
                branchExpressions.getOrNull(0)?.let(::convertExpression)
                    ?: buildErrorExpression(psi.toRawSourceElement(), "Missing IfAvailable then branch")
            val elseBranch =
                branchExpressions.getOrNull(1)?.let(::convertExpression)
                    ?: buildErrorExpression(psi.toRawSourceElement(), "Missing IfAvailable else branch")
            return buildIfAvailableExpression {
                source = psi.toRawSourceElement()
                conditionName = psi.conditionName?.let(Name::identifier) ?: Name.special("<missing>")
                conditionArgumentSource = psi.conditionArgument?.toRawSourceElement()
                conditionNameSource =
                    psi.conditionArgument
                        ?.getArgumentName()
                        ?.referenceExpression
                        ?.toRawSourceElement()
                this.condition = condition
                this.thenBranch = thenBranch
                this.elseBranch = elseBranch
            }
        }

        /** 转换 if 表达式，支持 let-pattern condition。 */
        private fun convertIf(psi: CjIfExpression): CfirIfExpression {
            val condition =
                psi.letExpression?.let { convertLetPatternExpression(it) }
                    ?: psi.condition?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing if condition")
            val thenBranch =
                psi.then?.let { toBlock(it) } ?: buildBlock {
                    source = psi.toRawSourceElement()
                }
            val elseBranch = psi.`else`?.let { convertExpression(it) }

            return buildIfExpression {
                source = psi.toRawSourceElement()
                this.condition = condition
                this.thenBranch = thenBranch
                this.elseBranch = elseBranch
            }
        }

        /** 转换 if/while 条件中的 let-pattern 表达式。 */
        private fun convertLetPatternExpression(psi: CjLetExpression): CfirLetPatternExpression {
            val status = cloneDeclarationStatus(CfirDeclarationStatusImpl.DEFAULT)
            val convertedPatterns =
                psi.patterns.map {
                    convertCasePattern(
                        pattern = it,
                        ownerStatus = status,
                        ownerIsLocal = true,
                        ownerIsVar = false,
                    )
                }
            val pattern =
                when (convertedPatterns.size) {
                    0 -> {
                        buildWildcardPattern { source = psi.toRawSourceElement() }
                    }

                    1 -> {
                        convertedPatterns.single()
                    }

                    else -> {
                        buildOrPattern {
                            source = psi.toRawSourceElement()
                            alternatives.addAll(convertedPatterns)
                        }
                    }
                }
            val initializer =
                psi.expression?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing let-pattern initializer")

            return buildLetPatternExpression {
                source = psi.toRawSourceElement()
                this.initializer = initializer
                this.pattern = pattern
            }
        }

        /** 转换 match 表达式，区分有主语模式匹配与无主语条件分支。 */
        private fun convertMatch(psi: CjMatchExpression): CfirMatchExpression {
            val subject = psi.subjectExpression?.let { convertExpression(it) }
            val hasSubject = subject != null

            val branches =
                psi.entries.map { entry ->
                    val (pattern, guard) =
                        when {
                            // 无主语的默认分支。带主语时必须保留全部模式，不能把含 `_` 的 OR 压成单个 wildcard。
                            entry.isElse && !hasSubject -> {
                                val conditions = entry.conditions.toList()
                                val p =
                                    buildWildcardPattern {
                                        source = conditions.firstOrNull()?.toRawSourceElement()
                                            ?: entry.toRawSourceElement()
                                    }
                                val g =
                                    entry.patternGuard
                                        ?.children
                                        ?.filterIsInstance<CjExpression>()
                                        ?.firstOrNull()
                                        ?.let { convertExpression(it) }
                                p to g
                            }

                            // ── 有主语：模式匹配，conditions 是 | 分隔的多个 pattern ──────────
                            hasSubject -> {
                                val conditions = entry.conditions.toList()
                                val p =
                                    when {
                                        conditions.isEmpty() -> {
                                            buildWildcardPattern {
                                                source = entry.toRawSourceElement()
                                            }
                                        }

                                        conditions.size == 1 -> {
                                            convertCasePattern(conditions.first())
                                        }

                                        else -> {
                                            buildOrPattern {
                                                source = entry.toRawSourceElement()
                                                alternatives.addAll(conditions.map { convertCasePattern(it) })
                                            }
                                        }
                                    }
                                val g =
                                    entry.patternGuard
                                        ?.children
                                        ?.filterIsInstance<CjExpression>()
                                        ?.firstOrNull()
                                        ?.let { convertExpression(it) }
                                p to g
                            }

                            // ── 无主语：条件表达式包装成 ExpressionPattern ────────────────────
                            else -> {
                                val conditions = entry.conditions.toList()
                                val p =
                                    if (conditions.isEmpty()) {
                                        buildWildcardPattern { source = entry.toRawSourceElement() }
                                    } else {
                                        val expr = (conditions.first() as? CjMatchConditionWithExpression)?.expression
                                        if (expr != null) {
                                            buildExpressionPattern {
                                                source = entry.toRawSourceElement()
                                                expression = convertExpression(expr)
                                            }
                                        } else {
                                            buildWildcardPattern { source = entry.toRawSourceElement() }
                                        }
                                    }
                                val g =
                                    entry.patternGuard
                                        ?.children
                                        ?.filterIsInstance<CjExpression>()
                                        ?.firstOrNull()
                                        ?.let { convertExpression(it) }
                                p to g
                            }
                        }

                    val body =
                        entry.expression?.let { convertBlock(it) }
                            ?: entry.body?.let { convertBlock(it) }
                            ?: buildBlock { source = entry.toRawSourceElement() }

                    buildMatchBranch {
                        source = entry.toRawSourceElement()
                        this.pattern = pattern
                        this.guard = guard
                        this.body = body
                    }
                }

            return buildMatchExpression {
                source = psi.toRawSourceElement()
                this.subject = subject
                this.branches.addAll(branches)
            }
        }
        // ---- Loops ----

        /** For 直接拥有真实模式、序列、guard 与正文；迭代检查由正常 BODY/CFG 负责。 */
        private fun convertFor(psi: CjForExpression): CfirForInExpression {
            val loopStatus = cloneDeclarationStatus(CfirDeclarationStatusImpl.DEFAULT)
            val loopPattern =
                psi.pattern?.let { pattern ->
                    convertCasePattern(
                        pattern = pattern,
                        ownerStatus = loopStatus,
                        ownerIsLocal = true,
                        ownerIsVar = false,
                    )
                } ?: buildWildcardPattern {
                    source = psi.toRawSourceElement()
                }
            val iterable =
                psi.loopRange?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing for-in iterable")
            val patternGuard =
                psi.patternGuard
                    ?.children
                    ?.filterIsInstance<CjExpression>()
                    ?.firstOrNull()
                    ?.let { convertExpression(it) }
            val loop =
                buildForInExpression {
                    source = psi.toRawSourceElement()
                    this.pattern = loopPattern
                    this.iterable = iterable
                    this.patternGuard = patternGuard
                    iterationKind = org.cangnova.cangjie.cfir.source.CfirSourceForInKind.DIRECT
                    this.body = psi.body?.let { toBlock(it) } ?: buildBlock {
                        source = psi.toRawSourceElement()
                    }
                }
            return loop
        }

        /** 转换 while 循环，支持 let-pattern condition。 */
        private fun convertWhile(psi: CjWhileExpression): CfirLoopExpression {
            val condition =
                psi.letExpression?.let { convertLetPatternExpression(it) }
                    ?: psi.condition?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing while condition")
            return buildLoopExpression {
                source = psi.toRawSourceElement()
                this.condition = condition
                this.body = psi.body?.let { toBlock(it) } ?: buildBlock {
                    source = psi.toRawSourceElement()
                }
                isDoWhile = false
            }
        }

        /** 转换 do-while 循环。 */
        private fun convertDoWhile(psi: CjDoWhileExpression): CfirLoopExpression {
            val condition =
                psi.condition?.let { convertExpression(it) }
                    ?: buildErrorExpression(reason = "Missing do-while condition")
            return buildLoopExpression {
                source = psi.toRawSourceElement()
                this.condition = condition
                this.body = psi.body?.let { toBlock(it) } ?: buildBlock {
                    source = psi.toRawSourceElement()
                }
                isDoWhile = true
            }
        }

        // ---- Jump & Exception ----

        /** 转换 return 表达式，并绑定当前函数 target。 */
        private fun convertReturn(psi: CjReturnExpression): CfirReturnExpression =
            buildReturnExpressionWithCurrentFunctionTarget(
                source = psi.toRawSourceElement(),
                result = psi.returnedExpression?.let { convertExpression(it) },
            )

        /** 转换 throw 表达式。 */
        private fun convertThrow(psi: CjThrowExpression): CfirThrowExpression {
            val exception =
                psi.thrownExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(psi.toSourceElement(), "Missing thrown expression")
            return buildThrowExpression {
                source = psi.toRawSourceElement()
                this.exception = exception
            }
        }

        /** 转换 effect perform 表达式。 */
        private fun convertPerform(psi: CjPerformExpression): CfirPerformExpression {
            val effectExpression =
                psi.expression?.let { convertExpression(it) }
                    ?: buildErrorExpression(psi.toSourceElement(), "Missing performed expression")
            return buildPerformExpression {
                source = psi.toRawSourceElement()
                expression = effectExpression
            }
        }

        /** 转换 effect resume 表达式。 */
        private fun convertResume(psi: CjResumeExpression): CfirResumeExpression =
            buildResumeExpression {
                source = psi.toRawSourceElement()
                withExpression = psi.withExpression?.let(::convertExpression)
                throwingExpression = psi.throwingExpression?.let(::convertExpression)
            }

        /** 转换 try handle 分支中的 command type pattern。 */
        private fun convertCommandTypePattern(psi: CjCommandTypePattern): CfirCommandTypePattern {
            val inner =
                when {
                    psi.isWildcard -> {
                        buildWildcardPattern { source = psi.wildcardElement?.toRawSourceElement() }
                    }

                    psi.bindingName != null -> {
                        val name = Name.identifier(checkNotNull(psi.bindingName))
                        buildBindingPattern {
                            source = psi.bindingNameElement?.toRawSourceElement()
                            this.name = name
                            bindingVariable =
                                createPatternBindingVariable(
                                    source = source,
                                    name = name,
                                    status = cloneDeclarationStatus(CfirDeclarationStatusImpl(Visibilities.Local, Modality.FINAL)),
                                    isLocal = true,
                                    isVar = false,
                                    returnTypeRef = buildImplicitTypeRef(),
                                )
                        }
                    }

                    else -> {
                        buildExpressionPattern {
                            source = psi.toRawSourceElement()
                            expression = buildErrorExpression(psi.toSourceElement(), "Missing command binding pattern")
                        }
                    }
                }
            return buildCommandTypePattern {
                source = psi.toRawSourceElement()
                nestedPattern = inner
                typeRefs.addAll(psi.typeReferences.map(::convertTypeRef))
            }
        }

        /** 转换 try-with-resource 独立局部资源声明。 */
        private fun convertTryResource(psi: CjTryResource): CfirResourceVariable {
            val parameter = psi.parameter
            val resourceName = parameter?.cfirNameAsSafeName ?: Name.special("<error>")
            val resourceStatus = cloneDeclarationStatus(CfirDeclarationStatusImpl(Visibilities.Local, Modality.FINAL))
            return buildSourceDeclaration(CfirResourceVariableSymbol(callableIdFor(resourceName))) { symbol ->
                buildResourceVariable {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    source = psi.toRawSourceElement()
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData
                    attributes = CfirDeclarationAttributes.EMPTY
                    isLocal = true
                    dispatchReceiverType = null
                    status = resourceStatus
                    returnTypeRef = convertTypeRef(parameter?.typeReference)
                    isTypeImplicit = parameter?.typeReference == null
                    name = resourceName
                    initializer = psi.expression?.let(::convertExpression)
                    isVar = false
                }
            }
        }

        /** 转换 try 表达式，包括 resource、handle、catch 与 finally 分支。 */
        private fun convertTry(psi: CjTryExpression): CfirTryExpression {
            val resources =
                psi.tryResourceList
                    ?.resources
                    ?.map(::convertTryResource)
                    .orEmpty()
            val tryBlock = convertBlock(psi.tryBlock)
            val handlers =
                psi.handleClauses.map { clause ->
                    val body =
                        clause.handleBody?.let(::convertBlock)
                            ?: buildBlock { source = clause.toRawSourceElement() }
                    val commandPattern =
                        clause.commandPattern?.let(::convertCommandTypePattern)
                            ?: buildCommandTypePattern {
                                source = clause.toRawSourceElement()
                                nestedPattern =
                                    buildExpressionPattern {
                                        source = clause.toRawSourceElement()
                                        expression = buildErrorExpression(clause.toSourceElement(), "Missing command pattern")
                                    }
                            }
                    buildHandleClause {
                        source = clause.toRawSourceElement()
                        this.commandPattern = commandPattern
                        this.body = body
                    }
                }
            val catches =
                psi.catchClauses.map { clause ->
                    val body =
                        clause.catchBody?.let {
                            if (it is CjBlockExpression) {
                                convertBlock(it)
                            } else {
                                buildBlock {
                                    source = it.toRawSourceElement()
                                }
                            }
                        }
                            ?: buildBlock { source = clause.toRawSourceElement() }
                    buildCatch {
                        source = clause.toRawSourceElement()
                        pattern = convertCatchPattern(clause)
                        this.body = body
                    }
                }
            val finallyBlock =
                psi.finallyBlock?.let { section ->
                    val expr = section.finalExpression
                    if (expr is CjBlockExpression) convertBlock(expr) else null
                }

            return buildTryExpression {
                source = psi.toRawSourceElement()
                this.resources.addAll(resources)
                this.tryBlock = tryBlock
                this.handlers.addAll(handlers)
                this.catches.addAll(catches)
                this.finallyBlock = finallyBlock
            }
        }

        // ---- Lambda ----

        /** 转换 lambda 表达式及其匿名函数声明。 */
        private fun convertLambda(psi: CjLambdaExpression): CfirAnonymousFunctionExpression {
            val anonymousFunctionSymbol = CfirAnonymousFunctionSymbol()
            val valueParams =
                psi.valueParameters.map {
                    convertValueParameter(
                        it,
                        anonymousFunctionSymbol,
                        MacroParameterSignature.Lambda(anonymousFunctionSymbol),
                    ).also { parameter ->
                        parameter.isLambdaParameterTypeOmitted = it.typeReference == null
                    }
                }
            // `=>` itself denotes an explicit (possibly empty) parameter list. Counting
            // parameters loses the distinction between `{ => body }` and an implicit lambda
            // `{ body }`, which prevents the expected function type from checking the former.
            val hasExplicitParameterList =
                psi.functionLiteral.node.findChildByType(CjTokens.DOUBLE_ARROW) != null
            val functionTarget = CfirFunctionTarget(labelName = null, isLambda = true)
            val body =
                withContainerSymbol(anonymousFunctionSymbol) {
                    withFunctionTarget(functionTarget) {
                        psi.bodyExpression?.let { convertBlock(it) }
                    }
                }

            val anonymousFunction =
                buildSourceDeclaration(anonymousFunctionSymbol) { symbol ->
                    buildAnonymousFunction {
                        source = psi.toRawSourceElement()
                        this.symbol = symbol
                        resolvePhase = CfirResolvePhase.RAW_CFIR
                        origin = CfirDeclarationOrigin.Source
                        moduleData = baseModuleData

                        attributes = CfirDeclarationAttributes.EMPTY
                        isLocal = true
                        returnTypeRef = buildImplicitTypeRef()
                        valueParameters.addAll(valueParams)
                        this.body = body
                        this.hasExplicitParameterList = hasExplicitParameterList
                        isLambda = true
                        typeRef = buildImplicitTypeRef()
                    }
                }.also { bindFunctionTarget(functionTarget, it) }
            return buildAnonymousFunctionExpression {
                source = psi.toRawSourceElement()
                this.anonymousFunction = anonymousFunction
                isTrailingLambda = false
            }
        }

        /** 将 annotation-lambda 的 annotation 归属恢复到匿名函数声明。 */
        private fun convertAnnotatedExpression(psi: CjAnnotatedExpression): CfirExpression {
            val base =
                psi.baseExpression
                    ?: return buildErrorExpression(psi.toRawSourceElement(), "Missing annotated expression")
            val converted = convertExpression(base)
            if (converted is CfirAnonymousFunctionExpression && psi.annotationEntries.isNotEmpty()) {
                val annotationCalls =
                    psi.annotationEntries.map { annotation ->
                        convertAnnotationCall(
                            annotation = annotation,
                            containingSymbol = converted.anonymousFunction.symbol,
                        )
                    }
                converted.anonymousFunction.replaceAnnotations(
                    converted.anonymousFunction.annotations + annotationCalls,
                )
            }
            return converted
        }

        // ---- Misc ----

        /** 转换数组或下标访问表达式。 */
        private fun convertSubscript(psi: CjArrayAccessExpression): CfirSubscriptExpression {
            val receiver =
                psi.arrayExpression?.let { convertExpression(it) }
                    ?: buildErrorExpression(psi.toSourceElement(), "Missing subscript receiver")
            return buildSubscriptExpression {
                source = psi.toRawSourceElement()
                this.receiver = receiver
                indices.addAll(psi.indexExpressions.map { convertExpression(it) })
            }
        }

        /** 转换数组字面量。 */
        private fun convertArrayLiteral(psi: CjCollectionLiteralExpression): CfirArrayLiteral =
            buildArrayLiteral {
                source = psi.toRawSourceElement()
                elements.addAll(psi.innerExpressions.map { convertExpression(it) })
            }

        /** 转换 tuple 字面量。 */
        private fun convertTupleLiteral(psi: CjTupleExpression): CfirTupleLiteral =
            buildTupleLiteral {
                source = psi.toRawSourceElement()
                elements.addAll(psi.expressions.map { convertExpression(it) })
            }

        /** 转换 `is` 类型检查表达式。 */
        private fun convertTypeCheck(psi: CjIsExpression): CfirTypeOperator {
            val argument =
                psi.leftHandSide.let { convertExpression(it) }
                    ?: buildErrorExpression(psi.toSourceElement(), "Missing is-check operand")
            return buildTypeOperator {
                source = psi.toRawSourceElement()
                operation = CfirTypeOperationKind.IS
                this.argument = argument
                typeRef = convertTypeRef(psi.typeReference)
            }
        }

        /** 转换 `as` 等带类型 RHS 的类型操作表达式。 */
        private fun convertTypeOperator(psi: CjBinaryExpressionWithTypeRHS): CfirTypeOperator {
            val operation =
                when (psi.operationReference.referencedNameElementType) {
                    CjTokens.AS_KEYWORD -> CfirTypeOperationKind.AS
                    else -> error("Unexpected binary type operator: ${psi.operationReference.referencedNameElementType}")
                }
            return buildTypeOperator {
                source = psi.toRawSourceElement()
                this.operation = operation
                argument = convertExpression(psi.left)
                typeRef = convertTypeRef(psi.right)
            }
        }

        /** 转换 catch clause 的绑定与类型 pattern。 */
        private fun convertCatchPattern(clause: CjCatchClause): CfirPattern {
            val parameter =
                clause.catchParameter ?: return buildExpressionPattern {
                    source = clause.toRawSourceElement()
                    expression = buildErrorExpression(clause.toSourceElement(), "Missing catch parameter")
                }
            val wildcard = parameter.node.findChildByType(CjTokens.UNDERLINE)?.psi
            val inner =
                if (wildcard != null) {
                    val pattern = buildWildcardPattern { source = wildcard.toRawSourceElement() }
                    if (parameter.colon == null) return pattern
                    pattern
                } else {
                    val name =
                        parameter.name?.let(Name::identifier) ?: return buildExpressionPattern {
                            source = parameter.toRawSourceElement()
                            expression = buildErrorExpression(parameter.toSourceElement(), "Missing catch binding name")
                        }
                    buildBindingPattern {
                        source = parameter.nameIdentifier?.toRawSourceElement()
                        this.name = name
                        bindingVariable =
                            createPatternBindingVariable(
                                source = source,
                                name = name,
                                status = cloneDeclarationStatus(CfirDeclarationStatusImpl(Visibilities.Local, Modality.FINAL)),
                                isLocal = true,
                                isVar = false,
                                returnTypeRef = buildImplicitTypeRef(),
                            )
                    }
                }
            return buildCatchPattern {
                source = parameter.toRawSourceElement()
                nestedPattern = inner
                typeRefs.addAll(parameter.typeReferences.map(::convertTypeRef))
            }
        }

        /** 转换 synchronized 表达式。 */
        private fun convertSynchronized(psi: CjSynchronizedExpression): CfirExpression {
            // 官方要求 `synchronized (lock) { }`；缺 `(` 时块是唯一子节点，而 `CjBlockExpression` 也是 `CjExpression`，
            // `findChildByClass(CjExpression)` 会把块当成 monitor。这里按 LightTree 路径同形排除块子节点。
            val mutex =
                psi.children
                    .filterIsInstance<CjExpression>()
                    .firstOrNull { it !is CjBlockExpression }
                    ?.let { convertExpression(it) }
                    ?: buildErrorExpression(psi.toSourceElement(), "Missing synchronized mutex expression")
            val body =
                psi.blockExpression?.let { convertBlock(it) } ?: buildBlock {
                    source = psi.toRawSourceElement()
                }
            return buildSynchronizedExpression {
                source = psi.toRawSourceElement()
                monitor = mutex
                this.body = body
            }
        }

        /** 转换 unsafe 表达式。 */
        private fun convertUnsafe(psi: CjUnsafeExpression): CfirExpression {
            val block =
                psi.block
                    ?: return buildErrorExpression(psi.toSourceElement(), "Missing unsafe block")
            val bodyExpression =
                when (block) {
                    is CjBlockExpression -> convertBlock(block)
                    else -> convertExpression(block)
                }
            return buildUnsafeExpression {
                source = psi.toRawSourceElement()
                body = bodyExpression
            }
        }

        /** 转换 quote 表达式并保留插值表达式列表。 */
        private fun convertQuote(psi: CjQuoteExpression): CfirExpression {
            return buildQuoteExpression {
                source = psi.toRawSourceElement()
                rawText = psi.text
                // QUOTE_INTERPOLATE 位于 QUOTE_PARAMETERS 之下，findChildrenByClass 只查直接
                // 子节点会把全部插值丢成空列表（quote($(-"")) 实测 interpolations=0），
                // 需用 collectElements 递归收集（先序遍历，顺序与源码一致）。
                interpolations.addAll(
                    PsiTreeUtil
                        .collectElements(psi) { it is CjQuoteInterpolate }
                        .filterIsInstance<CjQuoteInterpolate>()
                        .mapNotNull { interpolate ->
                            val exprPsi = interpolate.expression ?: return@mapNotNull null
                            // `$x` 简单插值：词法层是 FIELD_IDENTIFIER 词元（`$` 与名字一体，
                            // CangJieLexer.flex），包成 REFERENCE_EXPRESSION 后文本仍带 `$` 前缀。
                            // 官方语义（DesugarMacro desugarExpr）是引用去掉 `$` 之后的标识符。
                            val text = (exprPsi as? CjSimpleNameExpression)?.text
                            if (text != null && text.startsWith("$")) {
                                val exprSource = exprPsi.toRawSourceElement()
                                // 诊断 range 锚在去掉 `$` 之后的标识符本身（cjc undeclared
                                // identifier 的锚点是名字，`$` 只是插值 sigil）。
                                val nameSource =
                                    exprPsi.toRawSourceElement(
                                        CjFakeSourceElementKind.QuoteIdentifierInterpolation,
                                        CjSourceElementOffsetStrategy.Custom.Initialized(
                                            exprPsi.textRange.startOffset + 1,
                                            exprPsi.textRange.endOffset,
                                        ),
                                    )
                                buildNamedAccessExpression {
                                    source = exprSource
                                    calleeReference =
                                        buildNamedReference(
                                            Name.identifier(CjPsiUtil.unquoteIdentifier(text.removePrefix("$"))),
                                            nameSource,
                                        )
                                }
                            } else {
                                convertExpression(exprPsi)
                            }
                        },
                )
            }
        }

        /** 转换表达式位置的 macro call，并收集 [MacroSurfaceExpr]。 */
        private fun convertMacroExpression(psi: CjMacroExpression): CfirExpression {
            val surfaceId = MacroSurfaceIdGenerator.next()
            val text = psi.text.orEmpty()
            val isForced = psi.node.findChildByType(TokenSet.create(CjTokens.ATEXCL)) != null
            val parsingFacts =
                checkNotNull(sourceBoundParsingFacts(psi.parsingFacts, psi)) {
                    "A source macro expression must retain its facts from the parser root that created it."
                }
            val currentPackage = this@PsiRawCfirBuilder.context.packageFqName
            val metadataSource = psi.toUnmappedSourceElement()
            val source = sourceElementFactory.createSource(metadataSource)
            val macroInput = psi.input
            val inputPayload =
                when {
                    macroInput == null -> null
                    macroInput.hasParenthesisDelimiters -> macroInput.parenthesizedPayload
                    else -> macroInput.declarationPayload
                }
            val attributePayload = psi.attr?.payload
            val carrier =
                buildErrorExpressionNode {
                    this.source = source
                    diagnostic =
                        ConeSimpleDiagnostic(
                            (
                                "Macro expression `$text` is a construction-only surface and must be replaced " +
                                    "before final provider registration."
                            ),
                        )
                }
            val headSyntax =
                checkNotNull(psi.macroExpressionHeadSyntax()) {
                    "A macro expression must retain its invocation name tokens."
                }
            val qualifiedName = psi.macroExpressionQualifiedName(currentPackage)
            collectedMacroSurfaces +=
                MacroSurfaceExpr(
                    surfaceId = surfaceId,
                    qualifiedName = qualifiedName,
                    isQualifiedName = headSyntax.segmentRanges.size > 1,
                    kind = if (isForced) MacroSurface.Kind.FORCED else MacroSurface.Kind.PLAIN,
                    parsingFacts = parsingFacts,
                    hasParenthesis = psi.input?.hasParenthesizedInput == true,
                    attrTokens =
                        MacroPayloadTokenizer
                            .tokenize(
                                attributePayload?.text,
                                attributePayload?.startOffset ?: 0,
                            ).toMacroSurfaceTokens(psi.toUnmappedSourceElement(), sourceElementFactory),
                    hasAttr = psi.attr != null,
                    inputTokens =
                        MacroPayloadTokenizer
                            .tokenize(
                                inputPayload?.text,
                                inputPayload?.startOffset ?: 0,
                            ).toMacroSurfaceTokens(metadataSource, sourceElementFactory),
                    sourceRange =
                        MacroSurfaceSourceRange(
                            source = metadataSource,
                            startOffset = metadataSource.startOffset,
                            endOffset = metadataSource.endOffset,
                        ),
                    scopeContext =
                        MacroSurfaceScopeContext(
                            packageFqName = currentPackage,
                            sourceModuleName = context.sourceModuleName,
                            enclosingClassFqName = null,
                            enclosingFunctionName = null,
                        ),
                    modifiers = emptyList(),
                    carriedAnnotations = emptyList(),
                    capturedRawSyntax = text,
                    containerContext =
                        MacroSurfaceContainerContext(
                            outerDeclarationKind = MacroSurfaceContainerContext.OuterDeclarationKind.NONE,
                            isInsidePrimaryConstructor = false,
                            isInsideEnumBody = false,
                            isInsideBlock = false,
                        ),
                    replaceHandle =
                        CfirReplaceHandle(
                            handleId = surfaceId,
                            ownerSnapshot = context.snapshotMacroOwner(),
                            carrier = carrier,
                        ),
                )
            return carrier
        }

        /** 在 raw 文本中判断 macro input 是否显式包含括号。 */

        /**
         * 把 PSI pattern 构造成 CFIR pattern，同时为所有具名绑定同步创建独立的 binding variable。
         *
         * 外层 `CfirPatternVariable` 只保留容器职责，真正进入作用域的是这里生成的
         * `CfirPatternBindingVariable`。
         */
        private fun convertCasePattern(
            pattern: CjCasePatternElement?,
            ownerStatus: CfirDeclarationStatus = cloneDeclarationStatus(CfirDeclarationStatusImpl.DEFAULT),
            ownerIsLocal: Boolean = true,
            ownerIsVar: Boolean = false,
        ): CfirPattern =
            when (pattern) {
                is CjBindingPattern -> {
                    buildBindingPattern {
                        source = pattern.toRawSourceElement()
                        name = pattern.cfirNameAsSafeName
                        bindingVariable =
                            createPatternBindingVariable(
                                source = pattern.toRawSourceElement(),
                                name = pattern.cfirNameAsSafeName,
                                status = ownerStatus,
                                isLocal = ownerIsLocal,
                                isVar = ownerIsVar,
                                returnTypeRef = buildImplicitTypeRef(),
                            )
                    }
                }

                is CjTypePattern -> {
                    buildTypePattern {
                        source = pattern.toRawSourceElement()
                        typeRef = convertTypeRef(pattern.typeReference)
                        matchBeforeRuntime = true
                        needRuntimeTypeCheck = true
                        val name = pattern.cfirNameAsName
                        val nameElement = pattern.nameIdentifier ?: pattern.reference
                        val innerSource = nameElement?.toRawSourceElement()
                        nestedPattern =
                            if (name == null) {
                                buildWildcardPattern { this.source = innerSource }
                            } else {
                                buildBindingPattern {
                                    this.source = innerSource
                                    this.name = name
                                    this.typeRef = this@buildTypePattern.typeRef
                                    val nameRange = checkNotNull(nameElement).textRange
                                    bindingVariable =
                                        createPatternBindingVariable(
                                            source =
                                                pattern.toRawSourceElement(
                                                    CjFakeSourceElementKind.PatternBindingVariable,
                                                    CjSourceElementOffsetStrategy.Custom.Initialized(
                                                        nameRange.startOffset,
                                                        nameRange.endOffset,
                                                    ),
                                                ),
                                            name = name,
                                            status = ownerStatus,
                                            isLocal = ownerIsLocal,
                                            isVar = ownerIsVar,
                                            returnTypeRef = this@buildTypePattern.typeRef,
                                        )
                                }
                            }
                    }
                }

                is CjVarOrEnumPattern -> {
                    buildVarOrEnumPattern {
                        source = pattern.toRawSourceElement()
                        name = pattern.cfirNameAsSafeName
                        bindingVariable =
                            createPatternBindingVariable(
                                source = pattern.toRawSourceElement(),
                                name = pattern.cfirNameAsSafeName,
                                status = ownerStatus,
                                isLocal = ownerIsLocal,
                                isVar = ownerIsVar,
                                returnTypeRef = buildImplicitTypeRef(),
                            )
                    }
                }

                is CjTuplePattern -> {
                    buildTuplePattern {
                        source = pattern.toRawSourceElement()
                        elements.addAll(
                            pattern.patterns.map {
                                convertCasePattern(it, ownerStatus, ownerIsLocal, ownerIsVar)
                            },
                        )
                    }
                }

                is CjEnumPattern -> {
                    buildEnumPattern {
                        source = pattern.toRawSourceElement()
                        constructor = pattern.expression?.let(::convertExpression)
                            ?: buildErrorExpression(pattern.toSourceElement(), "Missing enum constructor expression")
                        arguments.addAll(
                            pattern.patterns.map {
                                convertCasePattern(it, ownerStatus, ownerIsLocal, ownerIsVar)
                            },
                        )
                    }
                }

                is CjConstantPattern -> {
                    buildConstPattern {
                        source = pattern.toRawSourceElement()
                        expression = pattern.expression?.let { convertExpression(it) }
                            ?: buildErrorExpression(pattern.toSourceElement(), "Missing constant pattern expression")
                    }
                }

                is CjWildcardPattern -> {
                    buildWildcardPattern { source = pattern.toRawSourceElement() }
                }

                else -> {
                    buildWildcardPattern { source = pattern?.toRawSourceElement() }
                }
            }

        /** 为 pattern 中的具名绑定创建独立 binding variable 声明。 */
        private fun createPatternBindingVariable(
            source: CjSourceElement?,
            name: Name,
            status: CfirDeclarationStatus,
            isLocal: Boolean,
            isVar: Boolean,
            returnTypeRef: CfirTypeRef,
        ): CfirPatternBindingVariable {
            val bindingStatus = cloneDeclarationStatus(status)
            return buildSourceDeclaration(CfirPatternBindingSymbol(callableIdFor(name))) { symbol ->
                org.cangnova.cangjie.cfir.declarations.builder.buildPatternBindingVariable {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    this.source = source?.fakeElement(CjFakeSourceElementKind.PatternBindingVariable)
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData
                    attributes = CfirDeclarationAttributes.EMPTY
                    this.isLocal = isLocal
                    dispatchReceiverType = null
                    this.status = bindingStatus
                    this.isVar = isVar
                    this.returnTypeRef = returnTypeRef
                    this.name = name
                }
            }
        }

        // ===== 辅助方法 =====

        /** 容器已经由完整声明转换建立；正文只进入自己的函数 target，不重新覆盖声明 owner。 */
        private fun CjDeclarationWithBody.buildCfirBody(functionTarget: CfirFunctionTarget): CfirBlock? {
            if (!hasBody()) return null

            return buildOrLazyBlock {
                withFunctionTarget(functionTarget) {
                    bodyExpression?.let(::toBlock)
                }
            }
        }

        /** 将任意表达式包装成 block；block 表达式直接复用 [convertBlock]。 */
        private fun toBlock(psi: CjExpression): CfirBlock {
            if (psi is CjBlockExpression) return convertBlock(psi)
            return buildBlock {
                source = psi.toRawSourceElement()
                statements.add(convertExpression(psi))
            }
        }

        /** 转换类型引用；缺失时生成 implicit type ref。 */
        private fun convertTypeRef(psi: CjTypeReference?): CfirTypeRef = psi.toCfirOrImplicitTypeRef { it.toSourceElement() }

        /** 收集 where/type constraint 语法中每个类型参数的额外上界。 */
        private fun collectTypeConstraintBounds(owner: CjTypeParameterListOwner): Map<Name, List<CfirTypeRef>> {
            if (owner.typeConstraints.isEmpty()) return emptyMap()

            val boundsByParameter = linkedMapOf<Name, MutableList<CfirTypeRef>>()
            for (constraint in owner.typeConstraints) {
                val parameterName = constraint.subjectTypeParameterName?.cfirReferencedNameAsName ?: continue
                val boundRefs = constraint.boundTypeReferences
                if (boundRefs.isEmpty()) continue

                boundsByParameter
                    .getOrPut(parameterName) { mutableListOf() }
                    .addAll(boundRefs.map(::convertTypeRef))
            }

            return boundsByParameter
        }

        /** 收集 type constraint 诊断定位数据，供 checker 报告重复/非法约束。 */
        private fun collectTypeConstraintDiagnosticData(owner: CjTypeParameterListOwner): CfirTypeConstraintDiagnosticData? {
            val typeConstraints =
                owner.typeConstraints.mapNotNull { constraint ->
                    val parameterName = constraint.subjectTypeParameterName?.cfirReferencedNameAsName ?: return@mapNotNull null
                    val parameterSource =
                        constraint.subjectTypeParameterName?.toRawSourceElement() ?: return@mapNotNull null
                    CfirTypeConstraintReference(
                        parameterName = parameterName,
                        source = parameterSource,
                        boundTypeRefs = constraint.boundTypeReferences.map(::convertTypeRef),
                        constraintSource = constraint.toRawSourceElement(),
                    )
                }

            if (typeConstraints.isEmpty()) return null

            return CfirTypeConstraintDiagnosticData(
                typeConstraints = typeConstraints,
            )
        }

        /** 收集函数体中额外参数列表的诊断定位数据。 */
        private fun collectFunctionBodyDiagnosticData(owner: CjElement): CfirFunctionBodyDiagnosticData? {
            val parameterLists =
                owner.children
                    .filterIsInstance<CjParameterList>()
                    .map { parameterList ->
                        CfirValueParameterListReference(
                            source = parameterList.toRawSourceElement(),
                        )
                    }

            if (parameterLists.size <= 1) return null

            return CfirFunctionBodyDiagnosticData(
                valueParameterLists = parameterLists,
            )
        }

        /** 汇总声明附加属性，包括 type constraint 与函数体诊断定位数据。 */
        private fun declarationAttributes(owner: CjElement?): CfirDeclarationAttributes {
            var hasAttributes = false
            val attributes = CfirDeclarationAttributes()

            if (owner is CjTypeStatement) {
                val facts =
                    checkNotNull(owner.cjmpNominalSyntaxFacts) {
                        "Source nominal declaration is missing its parser facts."
                    }
                attributes.cjmpSourceNominalHasDefault = facts.hasCjmpCommonDefault(baseSession.languageVersionSettings)
                hasAttributes = true
            }

            (owner as? CjTypeParameterListOwner)?.let { typeParameterOwner ->
                if (typeParameterOwner.typeParameterList != null) {
                    attributes.hasGenericNode = true
                    hasAttributes = true
                }
                collectTypeConstraintDiagnosticData(typeParameterOwner)?.let { diagnosticData ->
                    attributes.typeConstraintDiagnosticData = diagnosticData
                    hasAttributes = true
                }
            }

            val functionBodyDiagnosticOwner =
                when (owner) {
                    is CjFunction -> owner

                    // PSI 中 property accessor 不是 CjFunction，但官方 PropDecl 的 getter/setter
                    // 以 FuncDecl/FuncBody 保存参数列表，需要进入同一套函数体诊断数据。
                    is CjPropertyAccessor -> owner

                    else -> null
                }
            functionBodyDiagnosticOwner?.let { diagnosticOwner ->
                collectFunctionBodyDiagnosticData(diagnosticOwner)?.let { diagnosticData ->
                    attributes.functionBodyDiagnosticData = diagnosticData
                    hasAttributes = true
                }
            }

            return if (hasAttributes) attributes else CfirDeclarationAttributes.EMPTY
        }

        /** 转换 class-like 声明的类型参数列表。 */
        protected open fun convertTypeParameters(
            psi: CjClassLikeDeclaration,
            containingSymbol: CfirBasedSymbol<*>,
        ): List<CfirTypeParameter> {
            val owner = psi as? CjTypeParameterListOwner ?: return emptyList()
            val typeConstraintBounds = collectTypeConstraintBounds(owner)
            return owner.typeParameters.map { typeParameter ->
                convertTypeParameter(
                    typeParameter,
                    containingSymbol,
                    typeConstraintBounds[typeParameter.cfirNameAsSafeName].orEmpty(),
                )
            }
        }

        /** 转换 extend 声明的类型参数列表。 */
        protected open fun convertTypeParameters(
            psi: CjExtend,
            containingSymbol: CfirBasedSymbol<*>,
        ): List<CfirTypeParameter> {
            val owner = psi as? CjTypeParameterListOwner ?: return emptyList()
            val typeConstraintBounds = collectTypeConstraintBounds(owner)
            return owner.typeParameters.map { typeParameter ->
                convertTypeParameter(
                    typeParameter,
                    containingSymbol,
                    typeConstraintBounds[typeParameter.cfirNameAsSafeName].orEmpty(),
                )
            }
        }

        /** 转换 typealias 声明的类型参数列表。 */
        private fun convertTypeAliasTypeParameters(
            psi: CjTypeAlias,
            containingSymbol: CfirBasedSymbol<*>,
        ): List<CfirTypeParameter> {
            val owner = psi as? CjTypeParameterListOwner ?: return emptyList()
            val typeConstraintBounds = collectTypeConstraintBounds(owner)
            return owner.typeParameters.map { typeParameter ->
                convertTypeParameter(
                    typeParameter,
                    containingSymbol,
                    typeConstraintBounds[typeParameter.cfirNameAsSafeName].orEmpty(),
                )
            }
        }

        /** 转换函数、构造、finalizer、macro declaration 的类型参数列表。 */
        protected open fun convertFunctionTypeParameters(
            psi: CjFunction,
            containingDeclarationSymbol: CfirBasedSymbol<*>,
        ): List<CfirTypeParameter> {
            val typeConstraintBounds = collectTypeConstraintBounds(psi)
            return psi.typeParameters.map { typeParameter ->
                convertTypeParameter(
                    typeParameter,
                    containingDeclarationSymbol,
                    typeConstraintBounds[typeParameter.cfirNameAsSafeName].orEmpty(),
                )
            }
        }

        /** 转换 class-like 声明的直接父类型引用列表。 */
        private fun convertSuperTypeRefs(psi: CjClassLikeDeclaration): List<CfirTypeRef> {
            val typeStatement = psi as? CjTypeStatement ?: return emptyList()
            return typeStatement.superTypeListEntries.map { convertTypeRef(it.typeReference) }
        }

        /** 转换 class-like body 内成员，并处理分离 annotation 与 builtin annotation macro。 */
        private fun convertClassMembers(psi: CjClassLikeDeclaration): List<CfirDeclaration> {
            val typeStatement = psi as? CjTypeStatement ?: return emptyList()
            val body = typeStatement.body ?: return emptyList()
            val declarations = mutableListOf<CfirDeclaration>()
            val pendingAnnotations = mutableListOf<CjAnnotation>()
            for (child in body.children) {
                when (child) {
                    is CjAnnotations -> {
                        pendingAnnotations += child.entries
                    }

                    is CjDeclaration -> {
                        val declaration = convertDeclaration(child, emptyList())
                        collectDetachedClassMemberAnnotations(child, pendingAnnotations, declaration)
                        pendingAnnotations.clear()
                        declarations += declaration
                    }

                    is CjMacroExpression -> {
                        // 直接声明和宏包裹声明共用 convertDeclaration；枚举条目也只 lowering 一次。
                        val declaration =
                            convertBuiltinAnnotationMacroDeclaration(child)
                                ?: convertMacroDeclarationListEntry(child)
                        if (declaration == null) {
                            pendingAnnotations.clear()
                            continue
                        }
                        val annotatedDeclaration = child.unwrappedDeclaration
                        if (annotatedDeclaration != null) {
                            collectDetachedClassMemberAnnotations(annotatedDeclaration, pendingAnnotations, declaration)
                        } else if (pendingAnnotations.isNotEmpty()) {
                            collectMacroAnnotationSurfaces(
                                annotated = psi,
                                entries = pendingAnnotations,
                                target = AnnotationSurfaceTarget.DECLARATION,
                                carrier = declaration,
                                sourceOwnerEndOffset = child.textRange.endOffset,
                            )
                        }
                        pendingAnnotations.clear()
                        declarations += declaration
                    }
                }
            }
            return declarations
        }

        /** 将 class body 中与声明分离的 annotation 回挂到对应 carrier 声明。 */
        private fun collectDetachedClassMemberAnnotations(
            annotated: CjDeclaration,
            pendingAnnotations: List<CjAnnotation>,
            carrier: CfirDeclaration,
        ) {
            if (pendingAnnotations.isEmpty()) return
            val attachedRanges = annotated.annotationEntries.mapTo(mutableSetOf()) { it.textRange }
            val detachedAnnotations = pendingAnnotations.filter { it.textRange !in attachedRanges }
            collectMacroAnnotationSurfaces(
                annotated = annotated,
                entries = detachedAnnotations,
                target = AnnotationSurfaceTarget.DECLARATION,
                carrier = carrier,
            )
        }

        /**
         * 仓颉的 class-like 声明只允许出现在文件顶层。
         * 当 PSI 恢复出非法嵌套/局部 class-like 时，Raw CFIR 必须显式标记为 invalid，
         * 不能继续为其制造 `ClassId` 并伪装成合法声明。
         */
        private fun buildInvalidClassLikeDeclaration(
            source: AbstractCjSourceElement,
            kind: String,
            name: Name,
        ): CfirDeclaration =
            buildSourceDeclaration(CfirInvalidDeclarationSymbol()) { symbol ->
                buildInvalidDeclaration {
                    resolvePhase = CfirResolvePhase.RAW_CFIR
                    this.source = source as? CjSourceElement
                    this.symbol = symbol
                    origin = CfirDeclarationOrigin.Source
                    moduleData = baseModuleData
                    attributes = CfirDeclarationAttributes.EMPTY
                    reason =
                        "Cangjie only supports top-level $kind declarations, but found illegal non-top-level declaration: $name"
                }
            }

        /** 转换 main 函数 status，默认可见性为 public。 */
        private fun convertMainFunctionStatus(psi: CjMainFunction): CfirDeclarationStatus =
            convertDeclarationStatus(psi, defaultVisibility = Visibilities.Public)

        /** 源码声明消费真实 owner 的 parser 属性；词法查询契约不被语义查询替换。 */
        private fun declarationModifiers(
            owner: CjModifierListOwner,
            isPrimaryConstructorParameter: Boolean? = null,
        ): org.cangnova.cangjie.parsing.CjParsedDeclarationModifiers? {
            val declaration = owner as? CjDeclaration ?: return null
            if ((declaration.containingFile as CjFile).isCompiled || declaration is CjPropertyAccessor) return null
            if (declaration is CjParameter &&
                (
                    !checkNotNull(isPrimaryConstructorParameter) { "A parameter modifier result requires its actual signature grammar." } ||
                        !declaration.hasLetOrVar()
                )
            ) {
                return null
            }
            return checkNotNull(declaration.parsedDeclarationModifiersOrNull()) {
                "The actual declaration owner did not publish its parser modifier result."
            }
        }

        private fun hasEffectiveModifier(
            owner: CjModifierListOwner,
            token: org.cangnova.cangjie.lexer.CjKeywordToken,
        ): Boolean {
            val modifiers = declarationModifiers(owner)
            return if (modifiers == null) {
                owner.hasModifier(token)
            } else {
                token.cjModifierKindOrNull()?.let(modifiers::hasModifier) == true
            }
        }

        /** 根据声明文法返回的有效属性和当前容器构造 status。 */
        private fun convertDeclarationStatus(
            declaration: CjDeclaration,
            defaultVisibility: Visibility? = null,
            isPrimaryConstructorParameter: Boolean? = null,
        ): CfirDeclarationStatus {
            val owner = declaration
            val modifiers = declarationModifiers(owner, isPrimaryConstructorParameter)

            fun hasModifier(token: org.cangnova.cangjie.lexer.CjKeywordToken): Boolean =
                if (modifiers == null) {
                    owner.hasModifier(token)
                } else {
                    token.cjModifierKindOrNull()?.let(modifiers::hasModifier) == true
                }
            val role =
                modifiers?.role ?: CjmpDeclarationRoleResolver.resolve(
                    hasModifier(CjTokens.COMMON_KEYWORD),
                    hasModifier(CjTokens.SPECIFIC_KEYWORD),
                    hasModifier(CjTokens.PLATFORM_KEYWORD),
                    baseSession.languageVersionSettings,
                )

            val isVisibilityExplicit =
                hasModifier(CjTokens.PUBLIC_KEYWORD) ||
                    hasModifier(CjTokens.PRIVATE_KEYWORD) ||
                    hasModifier(CjTokens.PROTECTED_KEYWORD) ||
                    hasModifier(CjTokens.INTERNAL_KEYWORD)
            val isModalityExplicit =
                hasModifier(CjTokens.ABSTRACT_KEYWORD) ||
                    hasModifier(CjTokens.OPEN_KEYWORD) ||
                    hasModifier(CjTokens.SEALED_KEYWORD)
            val inheritedMacroVisibility = macroFragmentRootVisibility.takeIf { declarationConversionDepth == 1 }
            val effectiveDefaultVisibility =
                defaultVisibility ?: inheritedMacroVisibility ?: when {
                    // 官方 static init 的 PRIVATE 是隐含状态，不能依赖源码访问修饰符。
                    declaration is CjConstructor<*> && hasModifier(CjTokens.STATIC_KEYWORD) -> Visibilities.Private

                    context.inLocalContext -> Visibilities.Local

                    context.containingClassSymbolIfAny is CfirInterfaceSymbol -> Visibilities.Public

                    else -> Visibilities.Internal
                }

            return buildDeclarationStatus(
                visibility =
                    when {
                        hasModifier(CjTokens.PUBLIC_KEYWORD) -> Visibilities.Public
                        hasModifier(CjTokens.PRIVATE_KEYWORD) -> Visibilities.Private
                        hasModifier(CjTokens.PROTECTED_KEYWORD) -> Visibilities.Protected
                        hasModifier(CjTokens.INTERNAL_KEYWORD) -> Visibilities.Internal
                        else -> effectiveDefaultVisibility
                    },
                isVisibilityExplicit = isVisibilityExplicit,
                isModalityExplicit = isModalityExplicit,
                isAbstractExplicit = hasModifier(CjTokens.ABSTRACT_KEYWORD),
                isAbstract =
                    hasModifier(CjTokens.ABSTRACT_KEYWORD) ||
                        isImplicitAbstractClassLikeMember(declaration, owner),
                isOpen = hasModifier(CjTokens.OPEN_KEYWORD),
                isSealed = hasModifier(CjTokens.SEALED_KEYWORD),
                isStatic = hasModifier(CjTokens.STATIC_KEYWORD),
                isConst =
                    hasModifier(CjTokens.CONST_KEYWORD) ||
                        declaration.hasConstDeclarationKeyword(),
                isMut = hasModifier(CjTokens.MUT_KEYWORD),
                isOverride = hasModifier(CjTokens.OVERRIDE_KEYWORD),
                isRedef = hasModifier(CjTokens.REDEF_KEYWORD),
                isOperator = hasModifier(CjTokens.OPERATOR_KEYWORD),
                isUnsafe = hasModifier(CjTokens.UNSAFE_KEYWORD),
                isForeign =
                    hasModifier(CjTokens.FOREIGN_KEYWORD) ||
                        (owner !is CjParameter && declarationModifiers(owner) == null && declaration.parent is CjForeignBody),
                isDefault = isDefaultInterfaceMember(declaration),
                isCommon = role.isCommon,
                isSpecific = role.isSpecific,
                isDeclarationFile = declaration.sourceKind.isDeclaration,
                bodyPresence =
                    when (declaration) {
                        is CjNamedFunction -> {
                            if (declaration.hasBody()) CfirBodyPresence.PRESENT else CfirBodyPresence.ABSENT
                        }

                        is CjProperty -> {
                            if (
                                declaration.body != null || declaration.getter != null || declaration.setter != null
                            ) {
                                CfirBodyPresence.PRESENT
                            } else {
                                CfirBodyPresence.ABSENT
                            }
                        }

                        else -> {
                            CfirBodyPresence.UNKNOWN
                        }
                    },
            )
        }

        /** 按当前语言版本把早期 platform 与稳定 specific 修饰符归一到共享声明角色。 */
        private fun cjmpDeclarationRole(owner: CjModifierListOwner) =
            declarationModifiers(owner)?.role ?: CjmpDeclarationRoleResolver.resolve(
                hasCommonModifier = owner.hasModifier(CjTokens.COMMON_KEYWORD),
                hasSpecificModifier = owner.hasModifier(CjTokens.SPECIFIC_KEYWORD),
                hasPlatformModifier = owner.hasModifier(CjTokens.PLATFORM_KEYWORD),
                languageVersionSettings = baseSession.languageVersionSettings,
            )

        /** 判断声明语法本身是否带 const 声明关键字。 */
        private fun CjDeclaration.hasConstDeclarationKeyword(): Boolean =
            when (this) {
                is CjPatternVariable -> isConst
                is CjFieldVariable -> isConst
                else -> false
            }

        /** 依据 PSI 语法树提取事实，并交给两种 raw builder 共用的语言规则解析隐式 abstract。 */
        private fun isImplicitAbstractClassLikeMember(
            declaration: CjDeclaration,
            owner: CjModifierListOwner,
        ): Boolean {
            if (context.inLocalContext) return false
            val scopeKind =
                when (context.containingClassSymbolIfAny) {
                    is CfirClassSymbol -> CjScopeKind.CLASS_BODY
                    is CfirInterfaceSymbol -> CjScopeKind.INTERFACE_BODY
                    else -> return false
                }
            val hasBody =
                when (declaration) {
                    is CjNamedFunction -> declaration.hasBody()
                    is CjProperty -> declaration.body != null
                    else -> return false
                }
            val outer = PsiTreeUtil.getParentOfType(declaration, CjTypeStatement::class.java)
            val explicitAbstract = hasEffectiveModifier(owner, CjTokens.ABSTRACT_KEYWORD)
            val outerAbstract = outer?.let { hasEffectiveModifier(it, CjTokens.ABSTRACT_KEYWORD) } == true
            val outerRole = outer?.let(::cjmpDeclarationRole)
            val isObjCMirror = outer?.hasBuiltinAnnotation(BuiltInAnnotationKind.OBJ_C_MIRROR) == true
            val facts =
                CjMemberBodyFacts(
                    scopeKind = scopeKind,
                    hasBody = hasBody,
                    hasAccessors = declaration is CjProperty && (declaration.getter != null || declaration.setter != null),
                    isForeign =
                        hasEffectiveModifier(owner, CjTokens.FOREIGN_KEYWORD) ||
                            (owner !is CjParameter && declarationModifiers(owner) == null && declaration.parent is CjForeignBody),
                    isIntrinsic = declaration.hasBuiltinAnnotation(BuiltInAnnotationKind.INTRINSIC),
                    isDeclarationFile = declaration.sourceKind.isDeclaration,
                    cjmp =
                        CjmpOverlayFacts(
                            memberIsCommon = cjmpDeclarationRole(owner).isCommon,
                            memberIsExplicitAbstract = explicitAbstract,
                            enclosingClassIsAbstract = outerAbstract,
                            enclosingClassIsCommonOrSpecific = outerRole?.isCommon == true || outerRole?.isSpecific == true,
                            enclosingTypeIsInteropHost =
                                outer?.let {
                                    it.hasBuiltinAnnotation(BuiltInAnnotationKind.JAVA) ||
                                        it.hasBuiltinAnnotation(BuiltInAnnotationKind.JAVA_MIRROR) ||
                                        it.hasBuiltinAnnotation(BuiltInAnnotationKind.JAVA_IMPL) ||
                                        isObjCMirror
                                } == true,
                        ),
                    enclosingTypeIsObjCMirror = isObjCMirror,
                    javaMirror =
                        if (outer?.hasBuiltinAnnotation(BuiltInAnnotationKind.JAVA_MIRROR) == true) {
                            CjJavaMirrorBodyFacts(
                                enclosingClassIsAbstract = outerAbstract,
                                memberIsExplicitAbstract = explicitAbstract,
                                memberIsStatic = hasEffectiveModifier(owner, CjTokens.STATIC_KEYWORD),
                            )
                        } else {
                            null
                        },
                )
            if (declaration is CjNamedFunction) return CjMemberBodyPolicy.isImplicitAbstractFunction(facts)
            val decision = CjMemberBodyPolicy.applyJavaMirrorPropertyOverlay(CjMemberBodyPolicy.checkPropertyBody(facts), facts)
            return CjMemberBodyPolicy.applyCjmpOverlay(decision, facts).markImplicitAbstract
        }

        /**
         * 查询声明自身的语言内置注解身份。
         *
         * intrinsic 的无体规则必须在 raw builder 阶段排除；这里消费 PSI 已解析的
         * [CjBuiltInAnnotation.kind]，不扫描源码文本，也不把普通 custom annotation 当成
         * 语言内置注解。
         */
        private fun CjDeclaration.hasBuiltinAnnotation(kind: org.cangnova.cangjie.annotations.BuiltInAnnotationKind): Boolean =
            annotationEntries.any { it.builtInAnnotation?.kind == kind }

        /**
         * 判断 interface 成员是否应标记为 default 实现。
         *
         * 官方先执行 `CheckFuncBody`，之后执行 `SetDefaultFunc`。所以普通 `.cj` 中
         * 无体函数已带隐式 abstract，不获得 DEFAULT；`.cj.d` 跳过缺体推导，无体且
         * 没有显式 `abstract` / `foreign` 的接口函数获得 DEFAULT。
         */
        private fun isDefaultInterfaceMember(declaration: CjDeclaration): Boolean {
            if (context.inLocalContext || context.containingClassSymbolIfAny !is CfirInterfaceSymbol) return false

            return when (declaration) {
                is CjNamedFunction -> {
                    CjMemberBodyPolicy.isDefaultInterfaceFunction(
                        CjMemberBodyFacts(
                            scopeKind = CjScopeKind.INTERFACE_BODY,
                            hasBody = declaration.hasBody(),
                            isForeign =
                                hasEffectiveModifier(declaration, CjTokens.FOREIGN_KEYWORD) ||
                                    (
                                        declaration !is CjParameter &&
                                            declarationModifiers(declaration) == null &&
                                            declaration.parent is CjForeignBody
                                    ),
                            isDeclarationFile = declaration.sourceKind.isDeclaration,
                        ),
                        isExplicitAbstract = hasEffectiveModifier(declaration, CjTokens.ABSTRACT_KEYWORD),
                    )
                }

                is CjProperty -> {
                    !hasEffectiveModifier(declaration, CjTokens.ABSTRACT_KEYWORD) &&
                        !isImplicitAbstractClassLikeMember(declaration, declaration)
                }

                is CjPropertyAccessor -> {
                    declaration.hasBody()
                }

                else -> {
                    false
                }
            }
        }
    }

    // ===== 文件级构建辅助 =====

    /** 构造文件 package directive，缺失时使用 root package。 */
    private fun buildPackageDirective(psi: CjPackageDirective?): CfirPackageDirective {
        val fqName = psi?.fqName ?: FqName.ROOT
        return buildPackageDirective {
            source = psi?.toRawSourceElement()
            packageFqName = fqName
            organizationName = psi?.organizationName
            isMacroPackage = psi?.isMacroPackage == true
        }
    }

    /** 构造文件 import 列表。 */
    private fun buildImports(file: CjFile): List<CfirImport> {
        val importDirectives = file.importDirectives
        return importDirectives.flatMap { directive ->
            val importVisibility =
                when {
                    directive.hasModifier(CjTokens.PUBLIC_KEYWORD) -> Visibilities.Public
                    directive.hasModifier(CjTokens.PROTECTED_KEYWORD) -> Visibilities.Protected
                    directive.hasModifier(CjTokens.INTERNAL_KEYWORD) -> Visibilities.Internal
                    else -> Visibilities.Private
                }
            directive.importItems.mapNotNull { item ->
                val fqName = item.importedFqName ?: return@mapNotNull null
                buildImport {
                    source = item.toRawSourceElement()
                    importedFqName = fqName
                    organizationName = item.organizationName
                    visibility = importVisibility
                    isAllUnder = item.isAllUnder
                    aliasName = item.aliasName?.let { Name.identifier(it) }
                    condition =
                        PsiTreeUtil
                            .findChildrenOfType(directive, CjAnnotation::class.java)
                            .firstOrNull { it.builtInAnnotation == CjBuiltInAnnotation.WHEN }
                            ?.whenConditionExpression
                            ?.let(visitor::convertExpression)
                }
            }
        }
    }
}

/** raw CFIR 构建时 annotation surface 的采集职责。 */
enum class MacroSurfaceCollectionMode {
    /** 编译/宏构造输入阶段：采集 annotation 与 expression surfaces，并登记可替换槽位。 */
    CONSTRUCTION,

    /** 普通分析文件登记实际声明的 annotation 元数据，独立宏槽位由宏构造树持有。 */
    ANALYSIS,

    /** 分析期重建：只采集 expression surfaces，annotation 仅作为普通 CFIR 节点重建。 */
    EXPRESSION_ONLY,
}

/** 计算 reparse 后 PSI 与原始 source override 之间的偏移差。 */
private fun sourceOffsetDelta(
    sourceOverride: CjSourceElement?,
    reparsedPsi: PsiElement,
): Int = sourceOverride?.let { it.startOffset - reparsedPsi.textRange.startOffset } ?: 0

/**
 * 返回 macro-expression wrapper 中完整 annotation 的精确 source，不包含其输入声明。
 */
private fun CjMacroExpression.annotationSourceElement(
    headSyntax: MacroExpressionHeadSyntax? = macroExpressionHeadSyntax(),
): CjSourceElement {
    val wrapperSource = toCjPsiSourceElement()
    val annotationEndOffset =
        headSyntax?.let { syntax ->
            macroAttributeSourceElement(syntax)?.endOffset ?: (wrapperSource.startOffset + syntax.nameRange.endOffset)
        } ?: attr?.textRange?.endOffset
            ?: referenceExpression?.textRange?.endOffset
            ?: error("Macro annotation must contain a reference expression")
    check(annotationEndOffset in wrapperSource.startOffset..wrapperSource.endOffset) {
        "Macro annotation source must stay inside its wrapper source range."
    }
    return CjLightSourceElement(
        lighterASTNode = wrapperSource.lighterASTNode,
        startOffset = wrapperSource.startOffset + (headSyntax?.annotationStartOffset ?: 0),
        endOffset = annotationEndOffset,
        treeStructure = wrapperSource.treeStructure,
        kind = wrapperSource.kind,
    )
}

/** 从当前宏的直接 @ token 开始读头部，禁止把前置注解当成宏名称。 */
private fun CjMacroExpression.macroExpressionHeadSyntax(): MacroExpressionHeadSyntax? {
    val prefix = node.findChildByType(CjTokens.AT) ?: node.findChildByType(CjTokens.ATEXCL) ?: return null
    return scanMacroExpressionHeadSyntax(text, prefix.startOffset - textRange.startOffset)
}

/** 返回当前 wrapper 头部 attr 文本，优先使用源码扫描结果。 */
private fun CjMacroExpression.macroAttributeText(headSyntax: MacroExpressionHeadSyntax? = macroExpressionHeadSyntax()): String? {
    val rawText = text.orEmpty()
    return headSyntax
        ?.attrRange
        ?.let { range -> rawText.substring(range.startOffset, range.endOffset) }
        ?: attr?.text
}

/** 返回当前 wrapper 头部 attr source，优先使用源码扫描结果。 */
private fun CjMacroExpression.macroAttributeSourceElement(
    headSyntax: MacroExpressionHeadSyntax? = macroExpressionHeadSyntax(),
): CjSourceElement? =
    headSyntax
        ?.attrRange
        ?.let(::sliceMacroExpressionSource)
        ?: attr?.toCjPsiSourceElement()

/** 构造 wrapper 内局部文本区间对应的 source。 */
private fun CjMacroExpression.sliceMacroExpressionSource(range: MacroExpressionTextRange): CjSourceElement {
    val wrapperSource = toCjPsiSourceElement()
    return CjLightSourceElement(
        lighterASTNode = wrapperSource.lighterASTNode,
        startOffset = wrapperSource.startOffset + range.startOffset,
        endOffset = wrapperSource.startOffset + range.endOffset,
        treeStructure = wrapperSource.treeStructure,
        kind = wrapperSource.kind,
    )
}

/**
 * 从当前 macro-expression wrapper 文本开头扫描 annotation 名称与 attr。
 *
 * 扫描只消费 `@` / `@!` 后的限定名以及紧随其后的 `[attr]`，
 * 不进入 input declaration，因此可恢复 `@!APILevel[since: "21"] @M class A`
 * 的外层 attr，而不会误读内层 `@M`。
 */
private fun scanMacroExpressionHeadSyntax(
    rawText: String,
    startOffset: Int = 0,
): MacroExpressionHeadSyntax? = MacroExpressionHeadScanner.scan(rawText, startOffset)

/** 将 PSI source element 按 [delta] 平移，用于 macro fragment reparse 后恢复原始位置。 */
private fun PsiElement.shiftedBy(delta: Int): CjSourceElement {
    val source = toCjPsiSourceElement()
    if (delta == 0) return source
    return CjLightSourceElement(
        lighterASTNode = source.lighterASTNode,
        startOffset = source.startOffset + delta,
        endOffset = source.endOffset + delta,
        treeStructure = source.treeStructure,
        kind = source.kind,
    )
}

/** 将 raw-cfir-common 的 macro payload token 映射为 providers 层 macro surface token。 */
private fun List<org.cangnova.cangjie.cfir.builder.macro.MacroPayloadToken>.toMacroSurfaceTokens(
    source: CjSourceElement,
    sourceFactory: CfirRawSourceElementFactory,
): List<MacroSurfaceToken> =
    map { token ->
        val surfaceToken =
            MacroSurfaceToken(
                text = token.text,
                startOffset = token.startOffset,
                endOffset = token.endOffset,
                kindName = token.kindName,
                sourceRange = MacroSurfaceSourceRange(source, token.startOffset, token.endOffset),
                isSourceToken = true,
                isTrivia = token.kindName in CfirRawSourceElementFactory.TRIVIA_KINDS,
            )
        sourceFactory.createMacroToken(surfaceToken, source)
    }
