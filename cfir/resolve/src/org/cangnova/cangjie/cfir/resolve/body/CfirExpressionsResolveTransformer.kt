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

package org.cangnova.cangjie.cfir.resolve.body

import com.intellij.openapi.progress.ProgressManager
import org.cangnova.cangjie.LanguageFeature
import org.cangnova.cangjie.annotations.CangjieAnnotationIdentity
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirImplementationDetail
import org.cangnova.cangjie.cfir.calls.ImplicitDispatchReceiverValue
import org.cangnova.cangjie.cfir.calls.InaccessibleImplicitReceiverValue
import org.cangnova.cangjie.cfir.calls.qualifierScopeOrNull
import org.cangnova.cangjie.cfir.calls.resolvedQualifierClassifier
import org.cangnova.cangjie.cfir.copy
import org.cangnova.cangjie.cfir.copy.CfirOwnedAttributeRemapper
import org.cangnova.cangjie.cfir.copy.CfirOwnedGraphCopyContext
import org.cangnova.cangjie.cfir.copy.CfirTypeRefRemapper
import org.cangnova.cangjie.cfir.copy.deepCopyOwnedGraphs
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirIfAvailableBranchContext
import org.cangnova.cangjie.cfir.declarations.CfirIfAvailableBranchKind
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirMemberDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.declarations.constructorNameOrNull
import org.cangnova.cangjie.cfir.declarations.expandedPatternEnumType
import org.cangnova.cangjie.cfir.declarations.ifAvailableBranchContext
import org.cangnova.cangjie.cfir.declarations.ownerQualifier
import org.cangnova.cangjie.cfir.declarations.ownerQualifierMatchesSubject
import org.cangnova.cangjie.cfir.declarations.payloadArity
import org.cangnova.cangjie.cfir.declarations.payloadOwnerType
import org.cangnova.cangjie.cfir.declarations.publishAnnotationInfo
import org.cangnova.cangjie.cfir.declarations.publishInteropInfo
import org.cangnova.cangjie.cfir.declarations.substitutedPayloadParameterTypes
import org.cangnova.cangjie.cfir.diagnostic.ConeAmbiguityError
import org.cangnova.cangjie.cfir.diagnostic.ConeCommandHandleTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeCommandIncompatibleTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeConstraintSystemHasContradiction
import org.cangnova.cangjie.cfir.diagnostic.ConeEffectsFeatureDisabledError
import org.cangnova.cangjie.cfir.diagnostic.ConeIllegalAccessNonStaticMemberError
import org.cangnova.cangjie.cfir.diagnostic.ConeImplicitResumeOutsideHandlerError
import org.cangnova.cangjie.cfir.diagnostic.ConeInapplicableCandidateError
import org.cangnova.cangjie.cfir.diagnostic.ConeIncompatibleExpressionTypesError
import org.cangnova.cangjie.cfir.diagnostic.ConeInconsistentArrayLiteralElementTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidCatchTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidEnumMemberAccessError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidNodeAfterCheckError
import org.cangnova.cangjie.cfir.diagnostic.ConeInvalidUnaryExprWithTargetError
import org.cangnova.cangjie.cfir.diagnostic.ConeMismatchedTypesMultipleAssignError
import org.cangnova.cangjie.cfir.diagnostic.ConeMismatchingCatchBlockError
import org.cangnova.cangjie.cfir.diagnostic.ConeMismatchingHandleBlockError
import org.cangnova.cangjie.cfir.diagnostic.ConeNoConstructorError
import org.cangnova.cangjie.cfir.diagnostic.ConeNoMatchingInvokeOperatorError
import org.cangnova.cangjie.cfir.diagnostic.ConeNumericLiteralOverflowError
import org.cangnova.cangjie.cfir.diagnostic.ConeOptionalChainNonOptionalError
import org.cangnova.cangjie.cfir.diagnostic.ConeResumeNoWithError
import org.cangnova.cangjie.cfir.diagnostic.ConeResumeThrowingMismatchTypeError
import org.cangnova.cangjie.cfir.diagnostic.ConeTupleElementCmpNotBoolError
import org.cangnova.cangjie.cfir.diagnostic.ConeTypeMismatchError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedNameError
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.diagnostics.ConeSimpleDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticKind
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationResolveState
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirAssignmentRhsRootValidity
import org.cangnova.cangjie.cfir.expressions.CfirAssignmentTypeMismatchPrimaryDiagnostic
import org.cangnova.cangjie.cfir.expressions.CfirAugmentedAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBinaryExpression
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOp
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOpKind
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirBreakExpression
import org.cangnova.cangjie.cfir.expressions.CfirCallExpression
import org.cangnova.cangjie.cfir.expressions.CfirCatch
import org.cangnova.cangjie.cfir.expressions.CfirComparisonExpression
import org.cangnova.cangjie.cfir.expressions.CfirContinueExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionArgument
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirHandleClause
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
import org.cangnova.cangjie.cfir.expressions.CfirIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.CfirLetPatternExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.expressions.CfirLoopExpression
import org.cangnova.cangjie.cfir.expressions.CfirLoopJump
import org.cangnova.cangjie.cfir.expressions.CfirMatchBranch
import org.cangnova.cangjie.cfir.expressions.CfirMatchExhaustivenessStatus
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalExpression
import org.cangnova.cangjie.cfir.expressions.CfirPerformExpression
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirQuoteExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvable
import org.cangnova.cangjie.cfir.expressions.CfirResolvedArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.CfirResumeExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.expressions.CfirStatement
import org.cangnova.cangjie.cfir.expressions.CfirStringInterpolation
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.CfirSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirSynchronizedExpression
import org.cangnova.cangjie.cfir.expressions.CfirThisReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirThrowExpression
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.expressions.CfirTypeConversion
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperationKind
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperator
import org.cangnova.cangjie.cfir.expressions.CfirUnaryExpression
import org.cangnova.cangjie.cfir.expressions.CfirUnsafeExpression
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.expressions.InaccessibleReceiverKind
import org.cangnova.cangjie.cfir.expressions.builder.buildArgumentList
import org.cangnova.cangjie.cfir.expressions.builder.buildArrayLiteralCopy
import org.cangnova.cangjie.cfir.expressions.builder.buildAssignment
import org.cangnova.cangjie.cfir.expressions.builder.buildErrorExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildFunctionCall
import org.cangnova.cangjie.cfir.expressions.builder.buildLiteralExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.builder.buildOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.builtInDescriptor
import org.cangnova.cangjie.cfir.expressions.impl.CfirAnnotationArgumentMappingImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirSynchronizedExpressionImpl
import org.cangnova.cangjie.cfir.expressions.optionalChainSubjects
import org.cangnova.cangjie.cfir.expressions.resolveBuiltinAnnotationIdentity
import org.cangnova.cangjie.cfir.expressions.resolvePlatformAnnotationIdentity
import org.cangnova.cangjie.cfir.expressions.toAnnotationArgumentView
import org.cangnova.cangjie.cfir.expressions.toOperatorName
import org.cangnova.cangjie.cfir.expressions.unwrapAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.hasImplicitOrInferredReturnType
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirCatchPattern
import org.cangnova.cangjie.cfir.patterns.CfirCommandTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirExpressionPattern
import org.cangnova.cangjie.cfir.patterns.CfirOrPattern
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.CfirPatternTreeOwner
import org.cangnova.cangjie.cfir.patterns.CfirTuplePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirWildcardPattern
import org.cangnova.cangjie.cfir.patterns.bindingVariables
import org.cangnova.cangjie.cfir.patterns.builder.buildBindingPattern
import org.cangnova.cangjie.cfir.patterns.builder.buildEnumPattern
import org.cangnova.cangjie.cfir.patterns.visibleBindingVariables
import org.cangnova.cangjie.cfir.psi
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirThisReference
import org.cangnova.cangjie.cfir.references.builder.buildErrorNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildNamedReference
import org.cangnova.cangjie.cfir.references.builder.buildResolvedNamedReference
import org.cangnova.cangjie.cfir.references.impl.CfirNamedReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedAppliedCallableReference
import org.cangnova.cangjie.cfir.resolve.CfirMissingRangeEndpoint
import org.cangnova.cangjie.cfir.resolve.CfirResolutionSnapshot
import org.cangnova.cangjie.cfir.resolve.CfirTypeResolutionConfiguration
import org.cangnova.cangjie.cfir.resolve.ResolutionMode
import org.cangnova.cangjie.cfir.resolve.SYNC_PACKAGE_FQ_NAME
import org.cangnova.cangjie.cfir.resolve.calls.candidate.Candidate
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirContextDependentNamedReference
import org.cangnova.cangjie.cfir.resolve.calls.candidate.CfirNamedReferenceWithCandidate
import org.cangnova.cangjie.cfir.resolve.calls.isClosedOperatorInputType
import org.cangnova.cangjie.cfir.resolve.coalescingTargetType
import org.cangnova.cangjie.cfir.resolve.constants.CfirIntConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.constants.explicitNumericLiteralType
import org.cangnova.cangjie.cfir.resolve.constants.numericLiteralBoxTargetType
import org.cangnova.cangjie.cfir.resolve.createCurrentScopeList
import org.cangnova.cangjie.cfir.resolve.defaultType
import org.cangnova.cangjie.cfir.resolve.dfa.CfirForInLoopExecution
import org.cangnova.cangjie.cfir.resolve.expandedArrayLiteralElementType
import org.cangnova.cangjie.cfir.resolve.expectedType
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.importsPackageOrMember
import org.cangnova.cangjie.cfir.resolve.inference.CfirInferenceVariableRole
import org.cangnova.cangjie.cfir.resolve.inference.CfirPCLAInferenceSession
import org.cangnova.cangjie.cfir.resolve.inference.isExpectedTypeRootMismatchOnly
import org.cangnova.cangjie.cfir.resolve.initialTypeOfCandidate
import org.cangnova.cangjie.cfir.resolve.isDefiniteCoalescingRightMismatch
import org.cangnova.cangjie.cfir.resolve.isOperatorOperandInference
import org.cangnova.cangjie.cfir.resolve.isValueDiscarded
import org.cangnova.cangjie.cfir.resolve.iterableElementTypeOrNull
import org.cangnova.cangjie.cfir.resolve.match.exhaustive.ExhaustivenessAnalyzer
import org.cangnova.cangjie.cfir.resolve.match.exhaustive.ExhaustivenessResult
import org.cangnova.cangjie.cfir.resolve.mode
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.resolve.providers.classifyDeclaredSupertype
import org.cangnova.cangjie.cfir.resolve.providers.constructorDependencyTypeOrNull
import org.cangnova.cangjie.cfir.resolve.providers.scopeTraversalTypeOrNull
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.rangeTypeForExpectedType
import org.cangnova.cangjie.cfir.resolve.substitution.asCone
import org.cangnova.cangjie.cfir.resolve.transformers.CfirSpecificTypeResolverTransformer
import org.cangnova.cangjie.cfir.resolve.transformers.CfirUnanalyzedCallArgumentTransformer
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.CfirTowerDataMode
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.LoopJumpScope
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.LoopJumpTargetResolver
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.firstErrorTypeOrNull
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.firstSourceErrorOrPending
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.isPostponedInference
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.resultType
import org.cangnova.cangjie.cfir.resolve.transformers.body.resolve.writeResultType
import org.cangnova.cangjie.cfir.resolve.tupleLiteralTargetTypeOrNull
import org.cangnova.cangjie.cfir.resolve.typeFromCallee
import org.cangnova.cangjie.cfir.resolve.withExpectedType
import org.cangnova.cangjie.cfir.resolvedTypeFromPrototype
import org.cangnova.cangjie.cfir.resovle.calls.ConeTypeVariableForLambdaParameterType
import org.cangnova.cangjie.cfir.resovle.calls.ConeTypeVariableForPostponedAtom
import org.cangnova.cangjie.cfir.scopes.impl.CfirClassMemberScopeKind
import org.cangnova.cangjie.cfir.semantics.AbstractCallCandidate
import org.cangnova.cangjie.cfir.semantics.AbstractCandidate
import org.cangnova.cangjie.cfir.semantics.ErrorTypeInArguments
import org.cangnova.cangjie.cfir.session.builtinTypes
import org.cangnova.cangjie.cfir.session.cangjieScopeProvider
import org.cangnova.cangjie.cfir.session.isCjmpSpecificCompilationEnabled
import org.cangnova.cangjie.cfir.session.languageVersionSettings
import org.cangnova.cangjie.cfir.session.typeResolver
import org.cangnova.cangjie.cfir.source.CfirSourceOperator
import org.cangnova.cangjie.cfir.symbols.CfirBuiltInTypeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumSymbol
import org.cangnova.cangjie.cfir.symbols.CfirInterfaceSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPrimitiveTypeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirStructSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterTypeImpl
import org.cangnova.cangjie.cfir.symbols.constructType
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.toCfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.BuiltinPrimitiveOperatorSignature
import org.cangnova.cangjie.cfir.types.BuiltinPrimitiveOperators
import org.cangnova.cangjie.cfir.types.CfirBasicTypeRef
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeCoalescingLeftOperandInvalid
import org.cangnova.cangjie.cfir.types.ConeCoalescingRightOperandMismatch
import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFlowInvalidFunctionOperand
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeInferenceContext
import org.cangnova.cangjie.cfir.types.ConeInvalidFlowBinaryExpr
import org.cangnova.cangjie.cfir.types.ConeOperatorOperandClassification
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeRigidType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeStubType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeProjection
import org.cangnova.cangjie.cfir.types.ConeTypeVariableType
import org.cangnova.cangjie.cfir.types.ConeUnionType
import org.cangnova.cangjie.cfir.types.ConeUnreportedDuplicateDiagnostic
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.FlowInvalidOperandKeyword
import org.cangnova.cangjie.cfir.types.IdealTypeResolver
import org.cangnova.cangjie.cfir.types.PrimitiveTypeKind
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.approximateThisTypeForDeclaration
import org.cangnova.cangjie.cfir.types.arrayElementType
import org.cangnova.cangjie.cfir.types.arrayLiteralElementType
import org.cangnova.cangjie.cfir.types.asPropagatedErrorType
import org.cangnova.cangjie.cfir.types.builder.buildErrorTypeRef
import org.cangnova.cangjie.cfir.types.classId
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.classifyOperatorOperand
import org.cangnova.cangjie.cfir.types.commonSuperTypeOrNull
import org.cangnova.cangjie.cfir.types.commonVisibleSuperTypeOrNull
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.coneTypeOrNull
import org.cangnova.cangjie.cfir.types.constructStandardArrayType
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.containsErrorType
import org.cangnova.cangjie.cfir.types.hasInvalidDeclaredUpperBounds
import org.cangnova.cangjie.cfir.types.hasResolvedType
import org.cangnova.cangjie.cfir.types.isOption
import org.cangnova.cangjie.cfir.types.optionElementType
import org.cangnova.cangjie.cfir.types.resolvedType
import org.cangnova.cangjie.cfir.types.type
import org.cangnova.cangjie.cfir.types.typeContext
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.cfir.visitors.transformSingle
import org.cangnova.cangjie.cfir.whileAnalysing
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.requireFeatureSupport
import org.cangnova.cangjie.resolve.calls.inference.buildCurrentSubstitutor
import org.cangnova.cangjie.resolve.calls.inference.isSubtypeConstraintCompatible
import org.cangnova.cangjie.resolve.calls.tower.ApplicabilityDetail
import org.cangnova.cangjie.resolve.calls.tower.CandidateApplicability
import org.cangnova.cangjie.resolve.calls.tower.isSuccess
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjLightSourceElement
import org.cangnova.cangjie.source.CjPsiSourceElement
import org.cangnova.cangjie.source.CjSourceElement
import org.cangnova.cangjie.source.CjSourceElementOffsetStrategy
import org.cangnova.cangjie.source.fakeElement
import org.cangnova.cangjie.source.realElement
import org.cangnova.cangjie.type.AbstractTypeChecker
import org.cangnova.cangjie.type.model.TypeConstructorMarker
import java.math.BigInteger

/**
 * Expression resolve transformer.
 *
 * Responsibility: compute and propagate expression types only.
 * This includes literals, accesses, calls, patterns, control-flow, and lambdas.
 *
 * Diagnostic reporting is intentionally NOT performed here. Resolution keeps
 * candidate diagnostics attached to the resolver/completion pipeline output,
 * and a dedicated checker pass reports them after body resolve completes.
 */
@OptIn(CfirImplementationDetail::class, ApplicabilityDetail::class)
open class CfirExpressionsResolveTransformer(
    transformer: CfirAbstractBodyResolveTransformerDispatcher,
) : CfirPartialBodyResolveTransformer(transformer) {
    /**
     * effect handler 解析过程中可恢复的 handler 上下文。
     *
     * 当前只需要记录 command/resume 之间传递的命令结果类型。
     */
    private data class EffectHandlerContext(
        /** 当前 handler 期望 resume 返回的 command result 类型。 */
        val commandResultType: ConeCangJieType,
    )

    /** overload-by-lambda 试跑中数组元素逐项解析的结果。 */
    private data class ArrayLiteralCandidateTrialResult(
        val arrayLiteral: CfirArrayLiteral,
        val stoppedOnFailure: Boolean,
    )

    /** 多重赋值中按源码顺序发现的首个结构或分量类型不兼容。 */
    private data class MultipleAssignmentTypeMismatch(
        val expectedType: ConeCangJieType,
        val actualType: ConeCangJieType,
    )

    /**
     * 构造器委托调用的名义目标。
     *
     * [declaration] 提供构造器声明集合，[constructedType] 保留当前继承边上的完整类型实参，
     * 后续必须基于该具体类型生成 substitution override，不能再退化为原始声明签名。
     */
    private data class DelegatingConstructorTarget(
        val declaration: CfirClassDeclaration,
        val constructedType: ConeCangJieType,
    )

    /** 当前会话的内建类型集合。 */

    /** 注解与普通表达式共享调用解析，数据流在独立上下文内完成，不能污染宿主函数 CFG。 */
    override fun transformAnnotationCall(
        annotationCall: CfirAnnotationCall,
        data: ResolutionMode,
    ): CfirAnnotationCall {
        if (annotationCall.annotationResolveState == CfirAnnotationResolveState.UNRESOLVED) {
            if (annotationCall.resolveBuiltinAnnotationIdentity() == null) {
                annotationCall.replaceTypeRef(
                    transformer.transformTypeRef(annotationCall.typeRef, ResolutionMode.ContextIndependent),
                )
                val classId = annotationCall.typeRef.coneTypeOrNull?.classId
                annotationCall.replaceAnnotationClassId(classId)
                if (!annotationCall.resolvePlatformAnnotationIdentity()) {
                    annotationCall.replaceAnnotationIdentity(
                        classId?.asSingleFqName()?.let(CangjieAnnotationIdentity::Custom)
                            ?: CangjieAnnotationIdentity.Unknown,
                    )
                    annotationCall.replaceAnnotationResolveState(
                        if (annotationCall.typeRef is CfirErrorTypeRef) {
                            CfirAnnotationResolveState.ERROR
                        } else {
                            CfirAnnotationResolveState.TYPE_RESOLVED
                        },
                    )
                }
            }
        }
        if (annotationCall.annotationResolveState == CfirAnnotationResolveState.SEMANTIC_RESOLVED ||
            annotationCall.annotationResolveState == CfirAnnotationResolveState.ERROR
        ) {
            return annotationCall
        }
        return components.dataFlowAnalyzer.withIsolatedContext {
            context.withAnnotationContext {
                val builtin = annotationCall.builtInDescriptor
                if (builtin != null) {
                    if (builtin.origin == org.cangnova.cangjie.annotations.CangjieAnnotationOrigin.PACKAGE_DIRECTIVE) {
                        org.cangnova.cangjie.cfir.resolve.transformers.plugin
                            .resolvePackageDirectiveAnnotation(annotationCall)
                    } else {
                        org.cangnova.cangjie.cfir.resolve.transformers.plugin.resolveBuiltinAnnotationArguments(
                            annotationCall,
                            builtin,
                            transformer,
                        )
                    }
                } else {
                    context.withCallArgumentResolution {
                        annotationCall.replaceArgumentList(
                            annotationCall.argumentList.transform(transformer, ResolutionMode.ContextDependent),
                        )
                    }
                    components.callResolver.resolveAnnotationCall(annotationCall)
                    val candidate = (annotationCall.calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
                    val completed =
                        components.callCompleter.completeCall(
                            annotationCall,
                            ResolutionMode.ContextIndependent,
                        )
                    publishResolvedAnnotationCall(completed, candidate)
                    if (completed.annotationResolveState == CfirAnnotationResolveState.ARGUMENTS_RESOLVED) {
                        completed.replaceAnnotationResolveState(CfirAnnotationResolveState.SEMANTIC_RESOLVED)
                    }
                    completed.publishContainingDeclarationInteropInfo()
                    return@withAnnotationContext completed
                }
                annotationCall.publishContainingDeclarationInteropInfo()
                annotationCall
            }
        }
    }

    /**
     * Body resolve is the owner that has the completed annotation argument
     * mapping.  Refresh the declaration-owned interop snapshot through the
     * canonical publisher after that mapping is available; Analysis API and
     * checkers consume the snapshot and never reconstruct it themselves.
     */
    private fun CfirAnnotationCall.publishContainingDeclarationInteropInfo() {
        (containingDeclarationSymbol.cfir as? CfirMemberDeclaration)
            ?.publishInteropInfo(session)
    }

    /**
     * 发布自定义 annotation 的解析结果。
     *
     * 参数 mapping、argument view 和 resolve state 属于 annotation resolve owner；
     * call-completion writer 只负责把普通调用的完成结果写回 annotation 节点，
     * 不能在通用 completion 阶段发布 annotation 语义。
     */
    private fun publishResolvedAnnotationCall(
        annotation: CfirAnnotationCall,
        candidate: Candidate?,
    ) {
        if (annotation.calleeReference is CfirDiagnosticHolder || candidate == null) {
            annotation.replaceAnnotationResolveState(CfirAnnotationResolveState.ERROR)
            return
        }
        val resolved = annotation.argumentList as? CfirResolvedArgumentList
        val parameters = (candidate.symbol.cfir as? CfirFunction)?.valueParameters.orEmpty()
        if (resolved == null || candidate.argumentMappingOutcome?.hasMappingFailure == true ||
            (parameters.isEmpty() && resolved.mapping.isNotEmpty())
        ) {
            annotation.replaceAnnotationResolveState(CfirAnnotationResolveState.ERROR)
            return
        }
        annotation.replaceArgumentMapping(
            CfirAnnotationArgumentMappingImpl(
                annotation.source,
                resolved.mapping.entries.associate { (argument, parameter) ->
                    parameter.name to ((argument as? CfirNamedArgumentExpression)?.expression ?: argument)
                },
            ),
        )
        annotation.replaceArgumentView(resolved.toAnnotationArgumentView(parameters, parameters.associateWith { it.defaultValue }))
        annotation.replaceAnnotationResolveState(CfirAnnotationResolveState.ARGUMENTS_RESOLVED)
    }

    private val builtinTypes get() = session.builtinTypes

    /** 表达式中显式类型引用的专用解析器。 */
    private val specificTypeResolverTransformer = CfirSpecificTypeResolverTransformer(session)

    /** 当前 body resolve 组件中的调用解析器。 */
    private val callResolver get() = components.callResolver

    /** `quote` 表达式解糖后的 token 流类型。 */
    private val stdAstTokensClassId = ClassId(FqName("std.ast"), Name.identifier("Tokens"))

    /** 标准库 `Option.Some` 模式构造器名称。 */
    private val optionSomeConstructorName = Name.identifier("Some")

    /** 标准库 `Option.None` 模式构造器名称。 */
    private val optionNoneConstructorName = Name.identifier("None")

    /** PCLA 中为 `match` Option 模式创建元素类型变量时使用的稳定调试名前缀。 */
    private var optionPatternElementTypeVariableIndex: Int = 0

    /** 嵌套 effect handler 上下文栈。 */
    private val effectHandlerStack = ArrayDeque<EffectHandlerContext>()

    /**
     * 当前正在为 primitive binary operator 探测左接收者类型的深度。
     *
     * 裸 literal 右操作数需要先独立解析左侧以取得 concrete primitive target；
     * 探测过程中遇到嵌套 operator 时不能再次开启同一探测，否则左结合表达式会
     * 重复遍历自身的前缀链，甚至形成无限递归。
     */
    private var builtinOperatorReceiverProbeDepth: Int = 0

    /** 当前 body transformer 持有首次 RAW 模板，候选完成和目标重入复用相同源码身份。 */
    private val exponentiationArgumentTrials = java.util.IdentityHashMap<CfirFunctionCall, CfirIndependentCallTrial>()

    /** 资源依赖跳转保留入口处的 effect handler；每次试算仍使用独立的表达式 transformer。 */
    internal fun captureLocalDeclarationExpressionContext(): (CfirExpressionsResolveTransformer) -> Unit {
        val handlers = effectHandlerStack.toList()
        return { target -> target.effectHandlerStack.addAll(handlers) }
    }

    /** 构造表达式解析阶段使用的错误类型。 */
    private fun errorType(
        reason: String,
        kind: DiagnosticKind = DiagnosticKind.Other,
        delegatedType: ConeCangJieType? = null,
    ): ConeErrorType = ConeErrorType(ConeSimpleDiagnostic(reason, kind), delegatedType = delegatedType)

    /**
     * 将已经由子表达式承载的错误类型向外传播，避免组合表达式重新报告同一个根因。
     */
    private fun ConeCangJieType.propagatedErrorTypeOrNull(): ConeErrorType? {
        val errorType = this as? ConeErrorType ?: return null
        return errorType.asPropagatedErrorType()
    }

    init {
        components.callResolver.initTransformer(this)
    }

    // ── Literals ─────────────────────────────────────────────────────────────

    /**
     * 通用表达式解析入口。
     *
     * 特殊表达式由具体 override 处理；没有专用类型计算的表达式会得到 inference error 类型。
     */
    override fun transformExpression(
        expression: CfirExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (expression is CfirThisReceiverExpression) {
            return transformThisReceiverExpression(expression, data)
        }
        if (!expression.hasResolvedType && expression !is CfirWrappedExpression) {
            expression.resultType =
                ConeErrorType(
                    ConeSimpleDiagnostic(
                        "Type calculating for ${expression::class} is not supported",
                        DiagnosticKind.InferenceError,
                    ),
                )
        }
        return (expression.transformChildren(transformer, data) as CfirExpression)
    }

    /** 已保存调用使用实际接收者和实参槽，保留完成的类型与绑定。 */
    override fun transformCallExpression(
        callExpression: CfirCallExpression,
        data: ResolutionMode,
    ): CfirExpression {
        check(callExpression.hasResolvedType)
        callExpression.transformAnnotations(transformer, data)
        callExpression.transformBase(transformer, ResolutionMode.ContextIndependent)
        callExpression.transformArguments(transformer, ResolutionMode.ContextIndependent)
        components.dataFlowAnalyzer.exitCallExpression(callExpression)
        return callExpression
    }

    override fun transformFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: ResolutionMode,
    ): CfirExpression {
        functionArgument.transformChildren(transformer, data)
        return functionArgument
    }

    override fun transformUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: ResolutionMode,
    ): CfirExpression {
        check(unaryExpression.hasResolvedType)
        unaryExpression.transformAnnotations(transformer, data)
        unaryExpression.transformOperand(transformer, ResolutionMode.ContextIndependent)
        components.dataFlowAnalyzer.exitUnaryExpression(unaryExpression)
        return unaryExpression
    }

    /** 已保存逻辑运算沿短路事件解析其真实操作数。 */
    override fun transformBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: ResolutionMode,
    ): CfirExpression {
        check(binaryExpression.hasResolvedType)
        binaryExpression.transformAnnotations(transformer, data)
        val analyzer = components.dataFlowAnalyzer
        val shortCircuit =
            binaryExpression.operation == org.cangnova.cangjie.cfir.source.CfirSourceOperator.LOGICAL_AND ||
                binaryExpression.operation == org.cangnova.cangjie.cfir.source.CfirSourceOperator.LOGICAL_OR
        if (shortCircuit) analyzer.enterBooleanOperatorExpression(binaryExpression)
        binaryExpression.transformLeft(transformer, ResolutionMode.ContextIndependent)
        if (shortCircuit) analyzer.exitLeftBooleanOperatorExpressionArgument(binaryExpression)
        binaryExpression.transformRight(transformer, ResolutionMode.ContextIndependent)
        if (shortCircuit) {
            analyzer.exitBooleanOperatorExpression(binaryExpression)
        } else {
            analyzer.exitBinaryExpression(binaryExpression)
        }
        return binaryExpression
    }

    /** 解析 wrapped expression，并把内部表达式类型提升到 wrapper。 */
    override fun transformWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: ResolutionMode,
    ): CfirExpression {
        wrappedExpression.transformChildren(transformer, data)
        wrappedExpression.replaceConeTypeOrNull(wrappedExpression.expression.coneTypeOrNull)
        components.dataFlowAnalyzer.exitWrappedExpression(wrappedExpression)
        return wrappedExpression
    }

    /**
     * 检查一个 `?` 的接收者并保存解包后的类型。
     *
     * 该节点对应官方 Some(v) 的绑定及 FIR checked safe-call subject；selector 复用
     * 已检查的类型，不再次解析原接收者。候选事务通过 CfirResolutionSnapshot 恢复此状态。
     */
    override fun transformOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (optionalExpression.hasResolvedType) return optionalExpression
        optionalExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        optionalExpression.transformExpression(transformer, ResolutionMode.ReceiverResolution)
        val expressionType = checkNotNull(optionalExpression.expression.coneTypeOrNull)
        val expandedType = expressionType.fullyExpandedType(session)
        val resultType =
            when {
                expressionType is ConeErrorType -> checkNotNull(expressionType.propagatedErrorTypeOrNull())
                expandedType is ConeErrorType -> checkNotNull(expandedType.propagatedErrorTypeOrNull())
                !expandedType.isOption -> ConeErrorType(ConeOptionalChainNonOptionalError(expressionType))
                else -> checkNotNull(expandedType.optionElementType) { "Option must have one payload type" }
            }
        optionalExpression.replaceConeTypeOrNull(resultType)
        return optionalExpression
    }

    /**
     * 按源码顺序检查每个可选接收者，再综合 selector；错误边界之后不分析实参或赋值右侧。
     * 官方 ChkOptionalChainExpr 先综合整条链再检查外部目标，因此这里不向 selector 下传目标类型。
     */
    override fun transformOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: ResolutionMode,
    ): CfirExpression {
        components.dataFlowAnalyzer.enterOptionalChain(optionalChainExpression)
        optionalChainExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        for (subject in optionalChainExpression.expression.optionalChainSubjects()) {
            subject.transformSingle(transformer, ResolutionMode.ReceiverResolution)
            val subjectError = subject.coneTypeOrNull as? ConeErrorType ?: continue
            val propagatedError = checkNotNull(subjectError.propagatedErrorTypeOrNull())
            completeUnanalyzedArguments(listOf(optionalChainExpression.expression), propagatedError)
            optionalChainExpression.replaceConeTypeOrNull(propagatedError)
            components.dataFlowAnalyzer.exitOptionalChain(optionalChainExpression)
            return optionalChainExpression
        }
        optionalChainExpression.transformExpression(transformer, ResolutionMode.ContextIndependent)
        val selector = optionalChainExpression.expression
        val selectorType = checkNotNull(selector.coneTypeOrNull)
        optionalChainExpression.replaceConeTypeOrNull(
            when {
                selectorType is ConeErrorType -> checkNotNull(selectorType.propagatedErrorTypeOrNull())
                selector is CfirAssignment || selector is CfirIncrementDecrementExpression -> builtinTypes.unitType
                else -> liftOptionalChainResultType(selectorType)
            },
        )
        components.dataFlowAnalyzer.exitOptionalChain(optionalChainExpression)
        return optionalChainExpression
    }

    /**
     * 解析官方 `@IfAvailable` 特殊表达式。
     *
     * 官方前端先把它视为条件可用性表达式，再以 `() -> Unit` 检查两个 lambda，
     * 最终脱糖为 Unit 结果的普通条件分支。这里保留特殊节点到 checker/desugar
     * 边界，避免把条件名、lambda 形状或 API/syscap 上下文重新从源码文本恢复。
     */
    override fun transformIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (ifAvailableExpression.hasResolvedType) return ifAvailableExpression

        ifAvailableExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        ifAvailableExpression.condition?.transformSingle(transformer, ResolutionMode.ContextIndependent)

        // 两个分支都必须满足 `() -> Unit`。把完整函数类型下推到匿名函数入口，
        // 参数数量、显式参数类型和 body 返回类型由既有 lambda owner 完成。
        val expectedLambdaType =
            ConeFunctionType(
                parameterTypes = emptyList(),
                returnType = builtinTypes.unitType,
            )
        val lambdaMode = withExpectedType(expectedLambdaType)
        ifAvailableExpression.thenBranch.markIfAvailableBranch(CfirIfAvailableBranchKind.THEN, ifAvailableExpression)
        ifAvailableExpression.transformThenBranch(transformer, lambdaMode)
        ifAvailableExpression.elseBranch.markIfAvailableBranch(CfirIfAvailableBranchKind.ELSE, ifAvailableExpression)
        ifAvailableExpression.transformElseBranch(transformer, lambdaMode)

        val childError =
            listOfNotNull(
                ifAvailableExpression.condition?.coneTypeOrNull,
                ifAvailableExpression.thenBranch.coneTypeOrNull,
                ifAvailableExpression.elseBranch.coneTypeOrNull,
            ).filterIsInstance<ConeErrorType>().firstOrNull()

        // IfAvailable 的脱糖结果是带 else 的 if；两个 lambda body 的合法结果均为
        // Unit。错误只传播已有诊断，不在特殊节点再次生成级联错误。
        ifAvailableExpression.replaceConeTypeOrNull(
            childError?.propagatedErrorTypeOrNull() ?: builtinTypes.unitType,
        )
        return ifAvailableExpression
    }

    /** 把 IfAvailable 的条件事实附着到合法匿名函数声明，供后置 checker 消费。 */
    private fun CfirExpression.markIfAvailableBranch(
        kind: CfirIfAvailableBranchKind,
        expression: CfirIfAvailableExpression,
    ) {
        val anonymousFunction = (this as? CfirAnonymousFunctionExpression)?.anonymousFunction ?: return
        anonymousFunction.ifAvailableBranchContext =
            CfirIfAvailableBranchContext(
                kind = kind,
                conditionName = expression.conditionName.asString(),
                conditionValue =
                    expression.condition
                        ?.let { condition ->
                            (condition as? CfirLiteralExpression)?.value?.toString().orEmpty()
                        }.orEmpty(),
            )
    }

    /** 解析 `this` receiver 表达式的绑定符号和结果类型。 */
    private fun transformThisReceiverExpression(
        thisReceiverExpression: CfirThisReceiverExpression,
        data: ResolutionMode,
    ): CfirExpression {
        thisReceiverExpression.transformAnnotations(transformer, data)

        if (thisReceiverExpression.coneTypeOrNull == null) {
            val thisReference = thisReceiverExpression.calleeReference
            val resultType = components.typeFromCallee(thisReference)
            thisReceiverExpression.replaceConeTypeOrNull(resultType)
            thisReference.replaceDiagnostic((resultType as? ConeErrorType)?.diagnostic)

            if (thisReference.boundSymbol == null && resultType !is ConeErrorType) {
                components.implicitValueStorage.receiversForThisReference().singleOrNull()?.let { implicitReceiver ->
                    thisReference.replaceBoundSymbol(implicitReceiver.boundSymbol)
                }
            }
        }

        data.expectedTypeOrNull?.let { expectedType ->
            context.inferenceSession.addSubtypeConstraintIfCompatible(
                checkNotNull(thisReceiverExpression.coneTypeOrNull),
                expectedType,
                thisReceiverExpression,
            )
        }
        return thisReceiverExpression
    }

    /** 解析 `super` receiver 的显式或隐式 super type。 */
    override fun transformSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: ResolutionMode,
    ): CfirExpression {
        superReceiverExpression.transformAnnotations(transformer, data)

        // 同一个已选择的真实 receiver 同时提供对象与 selector 的声明输入。
        // 不以 container stack、ClassId 或父目标重新拼出另一个 owner。
        // finalizer 仍拥有本类物理实例；其函数/属性限制由正式 inaccessible 角色保留。
        // constructor header 等其他不可访问环境不因此取得 super 的实例权限。
        val implicitReceiver =
            context.implicitValueStorage.receiversAsReversed().firstOrNull {
                it is ImplicitDispatchReceiverValue ||
                    (it is InaccessibleImplicitReceiverValue && it.kind == InaccessibleReceiverKind.FINALIZER)
            }
        superReceiverExpression.replaceDispatchReceiver(implicitReceiver?.receiverExpression)

        val superReference = superReceiverExpression.calleeReference
        val resolvedSuperTypeRef = resolveSuperTypeRef(superReference.superTypeRef)
        if (resolvedSuperTypeRef !== superReference.superTypeRef) {
            superReference.replaceSuperTypeRef(resolvedSuperTypeRef)
        }

        val owner = implicitReceiver?.boundSymbol?.cfir as? CfirClassDeclaration
        val receiverType =
            when {
                owner == null -> errorType("`super` is only allowed inside class-like declarations")
                resolvedSuperTypeRef is CfirResolvedTypeRef -> resolveExplicitSuperReceiverType(owner, resolvedSuperTypeRef)
                else -> resolveImplicitSuperReceiverType(owner)
            }

        superReceiverExpression.replaceConeTypeOrNull(receiverType)
        superReference.replaceSuperTypeRef(
            superReference.superTypeRef.resolvedTypeFromPrototype(receiverType, superReference.superTypeRef.source),
        )
        return superReceiverExpression
    }

    /** 解析字面量表达式，并按 expected type 对 ideal 类型做收敛。 */
    override fun transformLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: ResolutionMode,
    ): CfirExpression {
        resolveLiteralType(literalExpression, data)
        components.dataFlowAnalyzer.exitLiteralExpression(literalExpression)
        return literalExpression
    }

    /** 字面量定型与 CFG 求值分离；后续 operand completion 只更新类型，不重复创建求值节点。 */
    private fun resolveLiteralType(
        literalExpression: CfirLiteralExpression,
        data: ResolutionMode,
    ) {
        val synthesized = literalExpression.explicitNumericLiteralType() ?: synthesizeLiteralType(literalExpression.kind)
        val expectedType = data.expectedTypeOrNull
        val semanticExpectedType = expectedType?.fullyExpandedType(session)
        val boxedNumericType =
            semanticExpectedType?.let {
                literalExpression.numericLiteralBoxTargetType(it, session)
            }
        val resolvedType =
            when {
                boxedNumericType != null -> {
                    boxedNumericType
                }

                // 官方声明初始化/赋值消费点上的单字符 String 目标类型改写（Rune/UInt8）。
                semanticExpectedType != null &&
                    (
                        context.variableBeingInitialized != null ||
                            context.fieldBeingInitialized != null ||
                            context.isInsideAssignmentOrInitializerValue
                    ) -> {
                    literalExpression.singleQuoteStringConversionTargetOrNull(semanticExpectedType, session)
                        ?: IdealTypeResolver.resolveIfIdeal(synthesized, semanticExpectedType)
                }

                semanticExpectedType != null -> {
                    IdealTypeResolver.resolveIfIdeal(synthesized, semanticExpectedType)
                }

                // 成员接收者先由既有 ideal 作用域选候选，再由 completion writer 按真实 receiver target 定型。
                data is ResolutionMode.ReceiverResolution && !data.forCallableReference -> {
                    synthesized
                }

                // 独立综合/完整消费须在本次求值事件前落成实际类型；待目标推断仍保留 Ideal。
                data.forceFullCompletion -> {
                    IdealTypeResolver.resolveIfIdeal(synthesized)
                }

                else -> {
                    synthesized
                }
            }
        literalExpression.replaceConeTypeOrNull(resolvedType)
        recordAssignmentRhsLiteralMismatch(literalExpression, resolvedType)
    }

    /**
     * 在字面量 owner 仍持有失效前实际类型时完成 assignment RHS 的目标类型结论。
     *
     * 官方 `Check(ctx, lTy, lit)` 对直接 Bool/Int/Float/Rune 使用
     * `CANNOT_CONVERT_LITERAL`；String 保留有效根类型并由赋值层追加 wrapper，Unit
     * 虽保留 Unit 值类型但根检查失败后不允许 wrapper。
     */
    private fun recordAssignmentRhsLiteralMismatch(
        literalExpression: CfirLiteralExpression,
        actualType: ConeCangJieType,
    ) {
        val expectedType = context.assignmentExpectedTypeForRoot(literalExpression) ?: return
        // `ChkLitConstExprOf*` uses the Option payload as the numeric target.
        // resolveLiteralType has already recorded that payload type in the
        // literal, so a subtype check against the outer Option would
        // incorrectly manufacture CANNOT_CONVERT_LITERAL for `?UInt8 { 1i32 }`
        // and `?Float32 { 1.0f64 }`.  Range/overflow checking remains a separate
        // owner and still runs for values such as `256i32` boxed into UInt8.
        if (literalExpression.numericLiteralBoxTargetType(expectedType, session) != null) return
        val integerRangeMismatch = literalExpression.isOutOfAssignmentIntegerRange(expectedType)
        if (!integerRangeMismatch &&
            AbstractTypeChecker.isSubtypeOf(session.typeContext, actualType, expectedType) == true
        ) {
            return
        }

        val (primaryDiagnostic, rootValidity) =
            when (literalExpression.kind) {
                CfirLiteralKind.BOOLEAN -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.CannotConvertLiteral("boolean") to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }

                CfirLiteralKind.INT -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.CannotConvertLiteral("integer") to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }

                CfirLiteralKind.FLOAT -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.CannotConvertLiteral("floating-point") to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }

                CfirLiteralKind.RUNE -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.CannotConvertLiteral("character") to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }

                // 官方 `b'…'` 走 `ChkLitConstExprOfTypeInteger`，失败文案同整数字面量。
                CfirLiteralKind.BYTE -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.CannotConvertLiteral("integer") to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }

                CfirLiteralKind.STRING, CfirLiteralKind.JSTRING -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.TypeMismatch to
                        CfirAssignmentRhsRootValidity.VALID_AFTER_MISMATCH
                }

                CfirLiteralKind.UNIT -> {
                    CfirAssignmentTypeMismatchPrimaryDiagnostic.TypeMismatch to
                        CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH
                }
            }
        context.recordExpectedTypeRootMismatch(
            expression = literalExpression,
            actualType = actualType,
            primaryDiagnostic = primaryDiagnostic,
            rhsRootValidity = rootValidity,
        )
    }

    /**
     * 判断无显式后缀的正整数字面量是否超出赋值目标 primitive/VArray 元素范围。
     *
     * 目标类型可能是窄元素 VArray；不能只比较 IdealInt 归一化后的 cone 类型，否则
     * `1000` 会先被解析成目标类型而丢失官方 `CANNOT_CONVERT_LITERAL` 语义。
     */
    private fun CfirLiteralExpression.isOutOfAssignmentIntegerRange(expectedType: ConeCangJieType): Boolean {
        if (kind != CfirLiteralKind.INT) return false
        val parsed = CfirIntConstantEvalUtils.parseIntLiteral(this) ?: return false
        if (parsed.explicitSuffix != null) return false
        val targetType = expectedType.expandedArrayLiteralElementType(session) ?: expectedType
        val range = CfirIntConstantEvalUtils.rangeForIntLiteralValueTargetType(targetType, parsed.value) ?: return false
        return !range.contains(parsed.value)
    }

    /** 根据字面量种类合成初始类型。 */
    private fun synthesizeLiteralType(kind: CfirLiteralKind): ConeCangJieType =
        when (kind) {
            CfirLiteralKind.INT -> ConePrimitiveType.IDEAL_INT

            CfirLiteralKind.FLOAT -> ConePrimitiveType.IDEAL_FLOAT

            CfirLiteralKind.BOOLEAN -> builtinTypes.boolType

            CfirLiteralKind.RUNE -> ConePrimitiveType.RUNE

            // 官方 `GetNumLitTypeKind` 对 RUNE_BYTE 固定返回 TYPE_UINT8。
            CfirLiteralKind.BYTE -> ConePrimitiveType.UINT8

            CfirLiteralKind.STRING, CfirLiteralKind.JSTRING -> stdlibStringType()

            CfirLiteralKind.UNIT -> builtinTypes.unitType
        }

    // ── Named Access ─────────────────────────────────────────────────────────

    /** 解析命名访问表达式。 */
    override fun transformNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: ResolutionMode,
    ): CfirExpression =
        transformQualifiedAccessExpression(
            qualifiedAccessExpression = namedAccessExpression,
            data = data,
            isUsedAsReceiver = data is ResolutionMode.ReceiverResolution,
            isUsedAsGetClassReceiver = false,
        ).also { resolved ->
            if (resolved is CfirNamedAccessExpression) completePropertyGetter(resolved)
        }

    // ── Qualified Access ──────────────────────────────────────────────────────

    /** 解析限定访问表达式。 */

    /** 完成 qualifier 只变换拥有字段；包/类型身份不再按文件 import 和名字重新查找。 */
    override fun transformResolvedQualifier(
        qualifier: CfirResolvedQualifier,
        data: ResolutionMode,
    ): CfirResolvedQualifier {
        qualifier.transformAnnotations(transformer, data)
        qualifier.transformExplicitParent(transformer, data)
        qualifier.transformTypeArguments(transformer, data)
        return qualifier
    }

    override fun transformQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: ResolutionMode,
    ): CfirExpression =
        transformQualifiedAccessExpression(
            qualifiedAccessExpression = qualifiedAccessExpression,
            data = data,
            isUsedAsReceiver = data is ResolutionMode.ReceiverResolution,
            isUsedAsGetClassReceiver = false,
        )

    /** 限定访问解析的内部入口，可区分 receiver 解析和 getClass receiver 场景。 */
    private fun transformQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: ResolutionMode,
        isUsedAsReceiver: Boolean,
        isUsedAsGetClassReceiver: Boolean,
    ): CfirExpression =
        whileAnalysing(session, qualifiedAccessExpression) {
            val calleeReference = qualifiedAccessExpression.calleeReference
            val importedPackageQualifier =
                qualifiedAccessExpression.importedPackageQualifierOrNull(components.file, components.session)
            if (calleeReference is CfirContextDependentNamedReference) {
                if (data is ResolutionMode.ContextDependent) return@whileAnalysing qualifiedAccessExpression
                qualifiedAccessExpression.replaceCalleeReference(
                    buildNamedReference {
                        source = calleeReference.source
                        name = calleeReference.name
                    },
                )
            }
            if (isUsedAsReceiver && importedPackageQualifier != null) {
                return@whileAnalysing callResolver.resolveImportedPackageQualifier(
                    qualifiedAccessExpression,
                    importedPackageQualifier,
                )
            }

            if (qualifiedAccessExpression.coneTypeOrNull != null && calleeReference !is CfirNamedReferenceImpl) {
                // 已绑定访问保留自己的类型与符号，求值仍在当前 CFG 中发生。
                if (calleeReference is CfirResolvedNamedReference) {
                    val explicit = qualifiedAccessExpression.explicitReceiver
                    val dispatch = qualifiedAccessExpression.dispatchReceiver
                    val resolvedExplicit =
                        explicit?.transform<CfirExpression, ResolutionMode>(
                            transformer,
                            ResolutionMode.ContextIndependent,
                        )
                    qualifiedAccessExpression.replaceExplicitReceiver(resolvedExplicit)
                    val resolvedDispatch =
                        if (dispatch === explicit) {
                            resolvedExplicit
                        } else {
                            dispatch?.transform<CfirExpression, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
                        }
                    qualifiedAccessExpression.replaceDispatchReceiver(resolvedDispatch)
                    components.dataFlowAnalyzer.exitQualifiedAccessExpression(qualifiedAccessExpression)
                }
                return@whileAnalysing qualifiedAccessExpression
            }

            qualifiedAccessExpression.transformAnnotations(transformer, data)
            resolveAccessTypeArguments(qualifiedAccessExpression)

            val resolvedExpression =
                when (qualifiedAccessExpression.calleeReference) {
                    is CfirThisReference -> {
                        if (qualifiedAccessExpression.coneTypeOrNull == null) {
                            val resultType = components.typeFromCallee(qualifiedAccessExpression)
                            qualifiedAccessExpression.replaceConeTypeOrNull(resultType)
                            (qualifiedAccessExpression.calleeReference as? CfirThisReference)
                                ?.replaceDiagnostic((resultType as? ConeErrorType)?.diagnostic)
                        }
                        qualifiedAccessExpression
                    }

                    is CfirErrorNamedReference -> {
                        if (qualifiedAccessExpression.coneTypeOrNull == null) {
                            storeTypeFromCallee(qualifiedAccessExpression)
                        }
                        qualifiedAccessExpression
                    }

                    is CfirResolvedNamedReference -> {
                        qualifiedAccessExpression.replaceInitializerReferenceIfNeeded()?.let {
                            return@whileAnalysing it
                        }
                        if (qualifiedAccessExpression.coneTypeOrNull == null) {
                            storeTypeFromCallee(qualifiedAccessExpression)
                        }
                        qualifiedAccessExpression
                    }

                    is CfirNamedReference -> {
                        val transformedCallee =
                            resolveQualifiedAccessAndSelectCandidate(
                                qualifiedAccessExpression = qualifiedAccessExpression,
                                isUsedAsReceiver = isUsedAsReceiver,
                                isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
                                callSite = qualifiedAccessExpression,
                                data = data,
                            )
                        if (transformedCallee is CfirQualifiedAccessExpression) {
                            val candidateReference = transformedCallee.calleeReference as? CfirNamedReferenceWithCandidate
                            if (candidateReference != null) {
                                if (transformedCallee is CfirNamedAccessExpression &&
                                    candidateReference.candidate.symbol is CfirPropertySymbol
                                ) {
                                    completePropertyGetter(transformedCallee, data)
                                }
                                completeResolvedAccess(transformedCallee, data)
                            } else {
                                when (transformedCallee.calleeReference) {
                                    is CfirResolvedNamedReference,
                                    is CfirErrorNamedReference,
                                    is CfirThisReference,
                                    -> {
                                        transformedCallee.replaceInitializerReferenceIfNeeded()?.let {
                                            return@whileAnalysing it
                                        }
                                        if (transformedCallee.coneTypeOrNull == null) {
                                            storeTypeFromCallee(transformedCallee)
                                        }
                                        transformedCallee
                                    }

                                    else -> {
                                        transformedCallee
                                    }
                                }
                            }
                        } else {
                            transformedCallee
                        }
                    }

                    else -> {
                        qualifiedAccessExpression.transformChildren(transformer, ResolutionMode.ContextIndependent)
                        if (qualifiedAccessExpression.coneTypeOrNull == null) {
                            qualifiedAccessExpression.replaceConeTypeOrNull(
                                ConeErrorType(ConeSimpleDiagnostic("non-name reference", DiagnosticKind.Other)),
                            )
                        }
                        qualifiedAccessExpression
                    }
                }
            components.dataFlowAnalyzer.exitQualifiedAccessExpression(qualifiedAccessExpression)
            recordAssignmentRhsTypeMismatchIfNeeded(
                expression = qualifiedAccessExpression,
                actualType = resolvedExpression.coneTypeOrNull,
            )
            resolvedExpression
        }

    // ── Function Call ─────────────────────────────────────────────────────────

    /** 解析普通函数调用表达式。 */
    override fun transformFunctionCall(
        functionCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirExpression = transformFunctionCallInternal(functionCall, data, CallResolutionMode.REGULAR)

    /** 解析 `++` / `--` 表达式。合法表达式的结果类型固定为 Unit。 */
    override fun transformIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: ResolutionMode,
    ): CfirExpression =
        whileAnalysing(session, incrementDecrementExpression) {
            incrementDecrementExpression.transformAnnotations(transformer, data)
            incrementDecrementExpression.transformExpression(transformer, ResolutionMode.ContextIndependent)

            // 官方 SynIncOrDecExpr：操作数类型为错误，或不是整数类型时，整个表达式类型为 invalid，
            // 只有整数操作数的合法自增自减表达式结果类型才固定为 Unit。错误类型短路后，
            // 外层对自增自减结果的操作（如 `x++ + 1`）不再产生级联诊断。
            // 非整数操作数的 TYPE_MISMATCH 由 CfirIncrementDecrementTypeChecker 单独报告。
            incrementDecrementExpression.replaceConeTypeOrNull(
                incrementDecrementExpression.incrementDecrementResultType() ?: builtinTypes.unitType,
            )
            if (incrementDecrementExpression.coneTypeOrNull !is ConeErrorType && !incrementDecrementExpression.isPrefix) {
                val operand = incrementDecrementExpression.expression
                val operandType = checkNotNull(operand.coneTypeOrNull)
                val operation =
                    when (incrementDecrementExpression.operationName) {
                        OperatorNameConventions.INC -> OperatorNameConventions.PLUS
                        OperatorNameConventions.DEC -> OperatorNameConventions.MINUS
                        else -> error("Invalid increment/decrement operation")
                    }
                val lowered =
                    components.dataFlowAnalyzer.withIsolatedContext {
                        transformAssignment(
                            buildAssignment {
                                source = incrementDecrementExpression.source
                                lValue = operand
                                augmentedOperation = operation
                                rValue =
                                    buildFunctionCall {
                                        source = incrementDecrementExpression.source
                                        explicitReceiver = operand
                                        origin = CfirFunctionCallOrigin.Operator
                                        calleeReference =
                                            buildNamedReference {
                                                source = incrementDecrementExpression.operationSource
                                                name = operation
                                            }
                                        argumentList =
                                            buildArgumentList {
                                                arguments +=
                                                    buildLiteralExpression {
                                                        source = incrementDecrementExpression.operationSource
                                                        kind = CfirLiteralKind.INT
                                                        value = BigInteger.ONE
                                                        coneTypeOrNull = operandType
                                                    }
                                            }
                                    }
                            },
                            ResolutionMode.ContextIndependent,
                        )
                    }
                incrementDecrementExpression.replaceResolvedAssignment(lowered)
            }
            // 专用语法节点不经过 transformAssignment；在 operand 完成求值后显式写入 CFG。
            components.dataFlowAnalyzer.exitIncrementDecrementExpression(incrementDecrementExpression)
            incrementDecrementExpression
        }

    /**
     * 自增自减表达式的结果类型。
     *
     * 官方 `SynIncOrDecExpr` 中，当操作数类型为错误类型，或不是整数类型时，`ide.ty`
     * 被设为 invalid。这里返回一个可被外层短路的错误类型；返回 `null` 表示操作数是合法
     * 整数，表达式结果类型应固定为 `Unit`。
     */
    private fun CfirIncrementDecrementExpression.incrementDecrementResultType(): ConeErrorType? {
        val operandType = expression.coneTypeOrNull ?: return null
        if (operandType is ConeErrorType) {
            return operandType.propagatedErrorTypeOrNull() ?: operandType
        }
        if ((operandType.fullyExpandedType(session) as? ConePrimitiveType)?.kind?.isInteger == true) {
            return null
        }
        // 非整数操作数：置为 invalid 以便外层短路；实际 TYPE_MISMATCH 由
        // CfirIncrementDecrementTypeChecker 报告，这里用不可上报的诊断承载错误状态。
        return ConeErrorType(
            ConeUnreportedDuplicateDiagnostic(
                ConeSimpleDiagnostic(
                    "increment or decrement operand is not of integer type",
                    DiagnosticKind.Other,
                ),
            ),
        )
    }

    /**
     * 函数调用解析的统一入口。
     *
     * 负责处理构造器委托、mock intrinsic、显式 receiver、实参、内建操作符、
     * 普通调用候选选择、隐式 invoke 和最终调用补全。
     */
    internal fun transformFunctionCallInternal(
        functionCall: CfirFunctionCall,
        data: ResolutionMode,
        callResolutionMode: CallResolutionMode,
    ): CfirExpression =
        withExponentiationArgumentTrial(functionCall) {
            whileAnalysing(session, functionCall) {
                if (functionCall.origin.isConstructorDelegation) {
                    return@whileAnalysing transformConstructorDelegationCall(functionCall, data)
                }
                if (functionCall.origin == CfirFunctionCallOrigin.MockIntrinsic) {
                    return@whileAnalysing transformMockIntrinsicCall(functionCall, data)
                }

                val calleeReference = functionCall.calleeReference
                if (
                    (calleeReference is CfirResolvedNamedReference || calleeReference is CfirErrorNamedReference) &&
                    functionCall.coneTypeOrNull == null
                ) {
                    storeTypeFromCallee(functionCall)
                }
                if (calleeReference is org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference) {
                    if (functionCall.coneTypeOrNull == null) {
                        functionCall.replaceConeTypeOrNull(ConePrimitiveType(calleeReference.signature.returnKind))
                    }
                    return@whileAnalysing functionCall
                }
                if (calleeReference is CfirNamedReferenceWithCandidate) {
                    /*
                     * 子树可能已经在无上下文遍历中完成了一轮候选解析；随后外层 binary
                     * check-mode 才把确定的 operand target 传入。普通的 candidate 快速路径
                     * 不能继续复用那一轮已经默认化的泛型调用（例如 `id(1)` 的 IdealInt
                     * 已被固化为 Int64），必须清除候选并在当前 expected type 下重跑完整
                     * call-resolution stages，让返回类型约束先于字面量默认化进入同一系统。
                     * 这是所有“先独立解析、后获得 expected type”的调用共用的阶段边界，
                     * 不针对某个 operator 或测试用例。
                     */
                    if (
                        data.expectedType != null &&
                        calleeReference.candidate.callInfo.resolutionMode.expectedType == null
                    ) {
                        functionCall.replaceCalleeReference(
                            buildNamedReference {
                                source = calleeReference.source
                                name = calleeReference.name
                            },
                        )
                        return@whileAnalysing transformFunctionCallInternal(functionCall, data, callResolutionMode)
                    }
                    if (functionCall.coneTypeOrNull == null) {
                        storeTypeFromCallee(functionCall)
                    }
                    return@whileAnalysing functionCall
                }
                if (calleeReference !is CfirNamedReferenceImpl) {
                    if (calleeReference !is CfirResolvedNamedReference) {
                        functionCall.transformChildren(transformer, ResolutionMode.ContextIndependent)
                    }
                    return@whileAnalysing functionCall
                }

                functionCall.transformAnnotations(transformer, data)
                resolveAccessTypeArguments(functionCall)

                val choosingOptionForAugmentedAssignment = callResolutionMode == CallResolutionMode.OPTION_FOR_AUGMENTED_ASSIGNMENT
                val withTransformedArguments =
                    if (!choosingOptionForAugmentedAssignment) {
                        components.dataFlowAnalyzer.enterCallArguments(functionCall, functionCall.argumentList.arguments)

                    /*
                     * 内建同构 primitive binary operator 先从上下文或右侧源码形态取得
                     * primitive target，再按实际求值顺序检查两侧。这样
                     * `id(1) + id(2) + Int32(3)` 的最右侧 Int32 能在左树中的泛型调用被
                     * receiver completion 固定前参与推断。
                     */
                        val operandsResolvedAgainstTarget =
                            callResolutionMode != CallResolutionMode.PROVIDE_DELEGATE &&
                                functionCall.tryTransformHomogeneousBuiltinOperatorOperands(data)
                        val withResolvedExplicitReceiver =
                            when {
                                operandsResolvedAgainstTarget -> {
                                    functionCall
                                }

                                callResolutionMode == CallResolutionMode.PROVIDE_DELEGATE -> {
                                    functionCall
                                }

                                else -> {
                                    transformExplicitReceiverOf(
                                        functionCall,
                                        receiverResolutionMode =
                                            functionCall.builtinExponentiationReceiverResolutionMode(data)
                                                ?: functionCall.builtinShiftReceiverResolutionMode(data)
                                                ?: functionCall.controlFlowOperatorReceiverResolutionMode(),
                                    )
                                }
                            }

                        components.dataFlowAnalyzer.exitCallExplicitReceiver()
                        if (withResolvedExplicitReceiver.hasErrorExplicitReceiver()) {
                            if (!operandsResolvedAgainstTarget && withResolvedExplicitReceiver.origin == CfirFunctionCallOrigin.Operator) {
                                // 官方 SynLiteralInBinaryExprFromLeft 在左侧失败后仍独立综合右侧，
                                // 以保留两侧各自的名字绑定/调用错误；此时不能继续传递无效的左侧类型。
                                val arguments: CfirArgumentList =
                                    context.withCallArgumentResolution {
                                        withResolvedExplicitReceiver.argumentList.transform(transformer, ResolutionMode.ContextIndependent)
                                    }
                                withResolvedExplicitReceiver.replaceArgumentList(arguments)
                            } else if (withResolvedExplicitReceiver.origin != CfirFunctionCallOrigin.Operator) {
                                val receiverError = withResolvedExplicitReceiver.explicitReceiver!!.coneTypeOrNull as ConeErrorType
                                withResolvedExplicitReceiver.completeUnanalyzedCallArguments(
                                    withResolvedExplicitReceiver.argumentList.arguments,
                                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(receiverError.diagnostic)),
                                )
                            }
                            components.dataFlowAnalyzer.exitCallArguments()
                            withResolvedExplicitReceiver
                        } else if (operandsResolvedAgainstTarget) {
                            components.dataFlowAnalyzer.exitCallArguments()
                            withResolvedExplicitReceiver
                        } else {
                            if (withResolvedExplicitReceiver.commitCallArgumentPrecheckFailure(data)) {
                                components.dataFlowAnalyzer.exitCallArguments()
                                return@whileAnalysing completeFunctionCall(
                                    withResolvedExplicitReceiver,
                                    data,
                                    skipEvenPartialCompletion = false,
                                )
                            }

                            val argumentResolutionMode =
                                withResolvedExplicitReceiver.builtinExponentiationArgumentResolutionMode()
                                    ?: withResolvedExplicitReceiver.builtinShiftArgumentResolutionMode()
                                    ?: withResolvedExplicitReceiver.controlFlowOperatorArgumentResolutionMode()
                                    ?: ResolutionMode.ContextDependent
                            val transformedArgumentList: CfirArgumentList =
                                context.withCallArgumentResolution {
                                    withResolvedExplicitReceiver.argumentList.transform(transformer, argumentResolutionMode)
                                }
                            withResolvedExplicitReceiver.replaceArgumentList(transformedArgumentList)
                            components.dataFlowAnalyzer.exitCallArguments()
                            withResolvedExplicitReceiver
                        }
                    } else {
                        functionCall
                    }

                tryResolveBuiltinOperatorCall(withTransformedArguments, data)?.let { builtinOperatorCall ->
                    // 内建运算仍是正式源码调用，已知类型不能跳过新建正文图的调用生命周期。
                    if (!choosingOptionForAugmentedAssignment) {
                        components.dataFlowAnalyzer.enterFunctionCall(builtinOperatorCall)
                    }
                    recordAssignmentRhsTypeMismatchIfNeeded(
                        expression = builtinOperatorCall,
                        actualType = builtinOperatorCall.coneTypeOrNull,
                    )
                    if (!choosingOptionForAugmentedAssignment) {
                        components.dataFlowAnalyzer.exitFunctionCall(builtinOperatorCall, callCompleted = true)
                    }
                    return@whileAnalysing builtinOperatorCall
                }

                if (!choosingOptionForAugmentedAssignment) {
                    tryResolveFreshValueParameterInvokeCall(withTransformedArguments, data)?.let { freshInvokeCall ->
                        return@whileAnalysing completeFunctionCall(
                            freshInvokeCall,
                            data,
                            skipEvenPartialCompletion = false,
                        )
                    }
                }

                // 保存原始引用，resolveCallAndSelectCandidate 会原地修改 calleeReference
                val originalCalleeReference = withTransformedArguments.calleeReference
                val resolvedCall = callResolver.resolveCallAndSelectCandidate(withTransformedArguments, data)
                val callForCompletion =
                    if (!choosingOptionForAugmentedAssignment) {
                        tryResolveImplicitInvokeCall(originalCalleeReference, withTransformedArguments, resolvedCall, data) ?: resolvedCall
                    } else {
                        resolvedCall
                    }

                if (!choosingOptionForAugmentedAssignment) {
                    components.dataFlowAnalyzer.enterFunctionCall(callForCompletion)
                }

                val result =
                    components.callCompleter.completeCall(
                        callForCompletion,
                        data,
                        skipEvenPartialCompletion = choosingOptionForAugmentedAssignment,
                    )

                if (!choosingOptionForAugmentedAssignment) {
                    components.dataFlowAnalyzer.exitFunctionCall(result, data.forceFullCompletion)
                }

                result.restoreInvalidSourceOperatorCall(data)
            }
        }

    /** 在首次变换实参前保存 RAW 输入，生命周期归当前 body transformer。 */
    private fun <T> withExponentiationArgumentTrial(
        functionCall: CfirFunctionCall,
        block: () -> T,
    ): T {
        val callee = functionCall.calleeReference as? CfirNamedReferenceImpl
        val argument = functionCall.argumentList.arguments.singleOrNull()
        val requiresTrial =
            functionCall.origin == CfirFunctionCallOrigin.Operator &&
                callee?.name == OperatorNameConventions.EXPONENTIATION &&
                argument != null && argument.exponentiationLiteralKindOrNull() == null
        if (requiresTrial && !exponentiationArgumentTrials.containsKey(functionCall)) {
            exponentiationArgumentTrials[functionCall] = CfirIndependentCallTrial.prepare(checkNotNull(argument), components)
        }
        return block()
    }

    /**
     * 显式 receiver 已经是错误类型时，当前调用的参数只会制造级联诊断。
     */
    private fun CfirFunctionCall.hasErrorExplicitReceiver(): Boolean = explicitReceiver?.coneTypeOrNull is ConeErrorType

    /**
     * 在实参值解析前提交已经确定的 callee 或命名实参绑定失败。
     *
     * probe 复用调用候选收集入口，因此普通函数、enum constructor 与 class constructor 共享同一套
     * 名字查找规则；隔离副本保证未命中时不会把候选、错误引用或约束系统写回原调用。
     * callee 错误要求已唯一解析的变量具有错误类型；命名映射错误要求全部最佳候选仅含
     * [NeedNamedArgument]。两者都不依赖尚未取得的实参类型，不会提前锁定 overload 失败。
     */
    private fun CfirFunctionCall.commitCallArgumentPrecheckFailure(resolutionMode: ResolutionMode): Boolean {
        val failure =
            callResolver.resolveCallArgumentPrecheckFailure(this, resolutionMode)
                ?: return false

        /*
         * 官方 PreCheck 会在调用值检查前解析显式类型引用。命名实参形态已经使实参值无效时，
         * 仍需保留该子树中独立的 type-ref 诊断，但绝不能进入表达式 body resolve。
         * SpecificTypeResolver 是纯类型引用树 transformer，正好提供这条阶段边界。
         */
        val argumentError = (failure as? CallArgumentPrecheckFailure.ErroneousCallee)?.errorType
        completeUnanalyzedCallArguments(failure.arguments, argumentError)

        val resolvedProbe = failure.resolvedCall
        replaceCalleeReference(resolvedProbe.calleeReference)
        replaceDispatchReceiver(resolvedProbe.dispatchReceiver)
        replaceConeTypeOrNull(resolvedProbe.coneTypeOrNull)
        return true
    }

    /** 只完成尚未分析子树的类型引用与错误状态；没有进入调用帧的可选链不产生撤销事件。 */
    private fun completeUnanalyzedArguments(
        arguments: List<CfirExpression>,
        errorType: ConeErrorType?,
    ) {
        val typeResolutionConfiguration = currentTypeResolutionConfiguration()
        for (argument in arguments) {
            argument.transformSingle(specificTypeResolverTransformer, typeResolutionConfiguration)
            argument.transformSingle(CfirUnanalyzedCallArgumentTransformer, errorType)
        }
    }

    /** 已进入真实调用实参帧的 callee/形态拒绝，才撤销该帧登记的 postponed lambda。 */
    private fun CfirFunctionCall.completeUnanalyzedCallArguments(
        arguments: List<CfirExpression>,
        errorType: ConeErrorType?,
    ) {
        completeUnanalyzedArguments(arguments, errorType)
        components.dataFlowAnalyzer.discardUnanalyzedCallArguments(arguments)
    }

    /**
     * 解析 PCLA 中 fresh value-parameter 的直接调用。
     *
     * 普通无 receiver 调用查找函数声明；lambda 参数 `g` 的类型尚未固定为函数类型时，
     * 不能等普通查找失败后才补语义，否则 `g(0)` 的函数形状约束无法进入同一轮 body 推断。
     */
    private fun tryResolveFreshValueParameterInvokeCall(
        originalCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirFunctionCall? {
        if (originalCall.explicitReceiver != null) return null
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return null
        val originalCallee = originalCall.calleeReference as? CfirNamedReference ?: return null
        if (originalCallee.name == OperatorNameConventions.INVOKE) return null

        val resolvedAccess =
            callResolver.resolveNamedValueAccessAndSelectCandidate(
                qualifiedAccess =
                    buildNamedAccessExpression {
                        source = originalCallee.source?.fakeElement(CjFakeSourceElementKind.ImplicitInvokeCall)
                        calleeReference =
                            buildNamedReference {
                                source = originalCallee.source?.fakeElement(CjFakeSourceElementKind.ImplicitInvokeCall)
                                name = originalCallee.name
                            }
                        typeArguments.addAll(originalCall.typeArguments)
                    }.also { access ->
                        // receiver 的推断槽与随后新建的 invoke 调用都归真实源码调用，不按 source 范围重新定位。
                        context.implicitTypeComputationScope?.registerDerivedElement(originalCall, access)
                    },
                isUsedAsReceiver = true,
                isUsedAsGetClassReceiver = false,
                callSite = originalCall,
                resolutionMode = data,
                purpose = NamedValueAccessPurpose.ImplicitInvokeReceiver,
            ) as? CfirQualifiedAccessExpression ?: return null

        val receiverType =
            resolvedAccess.variableTypeFromResolvedReferenceOrNull() as? ConeTypeVariableType
                ?: return null
        if (receiverType.typeConstructor.originalTypeParameter != null) return null
        resolvedAccess.replaceConeTypeOrNull(receiverType)
        resolvedAccess.applyFreshFunctionInvokeShape(originalCall.argumentList.arguments) ?: return null

        val invokeCall =
            buildFunctionCall {
                source = originalCall.source
                calleeReference =
                    buildNamedReference {
                        source = originalCallee.source
                        name = OperatorNameConventions.INVOKE
                    }
                explicitReceiver = resolvedAccess
                argumentList =
                    buildArgumentList {
                        arguments.addAll(originalCall.argumentList.arguments)
                    }
                origin = originalCall.origin
            }

        context.implicitTypeComputationScope?.registerDerivedElement(originalCall, invokeCall)
        return callResolver
            .resolveCallAndSelectCandidate(invokeCall, data)
            .takeUnless { (it.calleeReference as? CfirDiagnosticHolder)?.diagnostic is ConeUnresolvedNameError }
    }

    /** 对已经选中候选的函数调用执行补全，并维护 DFA 调用边界。 */
    private fun completeFunctionCall(
        callForCompletion: CfirFunctionCall,
        data: ResolutionMode,
        skipEvenPartialCompletion: Boolean,
    ): CfirExpression {
        components.dataFlowAnalyzer.enterFunctionCall(callForCompletion)
        val result =
            components.callCompleter.completeCall(
                callForCompletion,
                data,
                skipEvenPartialCompletion = skipEvenPartialCompletion,
            )
        components.dataFlowAnalyzer.exitFunctionCall(result, data.forceFullCompletion)
        return result.restoreInvalidSourceOperatorCall(data)
    }

    /**
     * 把无法产生有效结果的 operator 解糖调用恢复为源码运算的根诊断。
     *
     * 运算符在 raw CFIR 中以普通 [CfirFunctionCall] 表示，然而官方二元表达式检查会在
     * 解糖调用不能产生有效结果时回到原 operator token 报错。候选歧义与选中候选后返回类型
     * 推断失败都属于同一边界：失败的解糖候选不能继续充当最终引用目标，导入使用分析也只
     * 读取恢复后的引用。子表达式错误继续由其原始节点拥有，外层只传播不重复报告的错误；
     * receiver 与实参均有效时才在 operator 上创建新的根诊断。
     */
    private fun CfirExpression.restoreInvalidSourceOperatorCall(data: ResolutionMode): CfirExpression {
        val functionCall = this as? CfirFunctionCall ?: return this
        if (functionCall.origin != CfirFunctionCallOrigin.Operator) return functionCall
        val callee = functionCall.calleeReference as? CfirNamedReference ?: return functionCall
        // 名称解析器已把上界或 receiver 的失败归属给其他节点，不能重新创建 operator 根错误。
        if ((callee as? CfirDiagnosticHolder)?.diagnostic is ConeUnreportedDuplicateDiagnostic) return functionCall
        val resultType = functionCall.coneTypeOrNull as? ConeErrorType ?: return functionCall
        val receiver = functionCall.explicitReceiver ?: return functionCall
        val operatorToken = OperatorNameConventions.TOKENS_BY_OPERATOR_NAME[callee.name] ?: return functionCall
        functionCall.completeFailedNativeOperatorLiteralInputs(data)
        val operandError =
            receiver.rootErrorDiagnosticOrNull()
                ?: functionCall.argumentList.arguments.firstNotNullOfOrNull { it.rootErrorDiagnosticOrNull() }
        val expectedType = data.expectedTypeOrNull
        val diagnostic =
            if (operandError != null) {
                ConeUnreportedDuplicateDiagnostic(operandError.unwrapUnreportedDuplicate())
            } else if (functionCall.argumentList.arguments.isEmpty() && expectedType != null) {
                val receiverType = receiver.coneTypeOrNull ?: return functionCall
                ConeInvalidUnaryExprWithTargetError(
                    operator = operatorToken,
                    type = receiver.invalidBinaryOperatorOperandType(receiverType),
                    returnType = expectedType,
                )
            } else {
                val receiverType = receiver.coneTypeOrNull ?: return functionCall
                val argumentTypes =
                    functionCall.argumentList.arguments.map { argument ->
                        argument.coneTypeOrNull ?: return functionCall
                    }
                ConeUnresolvedNameError(
                    name = callee.name,
                    operator = operatorToken,
                    receiverType = receiver.invalidBinaryOperatorOperandType(receiverType),
                    argumentTypes =
                        functionCall.argumentList.arguments.zip(argumentTypes) { argument, argumentType ->
                            argument.invalidBinaryOperatorOperandType(argumentType)
                        },
                )
            }
        functionCall.replaceCalleeReference(
            buildErrorNamedReference {
                source = callee.source
                name = callee.name
                this.diagnostic = diagnostic
            },
        )
        functionCall.replaceConeTypeOrNull(ConeErrorType(diagnostic, delegatedType = resultType.delegatedType))
        return functionCall
    }

    /**
     * 普通 operator 候选已经全部失败后，才提交原生签名的 literal 失败。
     * 源接收者、同型形参和实际结果目标共同确定检查域；合法异型 overload 不会被早期试算截断。
     */
    private fun CfirFunctionCall.completeFailedNativeOperatorLiteralInputs(data: ResolutionMode) {
        val receiver = explicitReceiver ?: return
        val name = (calleeReference as? CfirNamedReference)?.name ?: return
        val target =
            receiver
                .takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull() ?: return
        if (!hasSameOperandBuiltinOperatorSignature(target)) return
        val signatures =
            BuiltinPrimitiveOperators
                .signaturesForOperator(name, argumentList.arguments.size)
                .filter { it.receiverKind == target.kind && it.parameterKinds.all { kind -> kind == target.kind } }
        val expected =
            (data.expectedTypeOrNull ?: context.assignmentExpectedTypeForRoot(this))
                ?.fullyExpandedType(session)
        if (expected != null && !expected.isClosedOperatorInputType()) return
        if (expected != null &&
            signatures.none { AbstractTypeChecker.isSubtypeOf(session.typeContext, ConePrimitiveType(it.returnKind), expected) }
        ) {
            return
        }
        for (argument in argumentList.arguments) {
            var operand = argument
            while (operand is CfirWrappedExpression) operand = operand.expression
            val literal = operand as? CfirLiteralExpression ?: continue
            val explicitType = literal.explicitNumericLiteralType()
            if (explicitType != null && explicitType != target) continue
            if (!CfirIntConstantEvalUtils.isOutOfRangeForExpectedType(literal, target)) continue
            val parsed = checkNotNull(CfirIntConstantEvalUtils.parseIntLiteral(literal))
            literal.replaceConeTypeOrNull(
                ConeErrorType(ConeNumericLiteralOverflowError(parsed.originalText, target), delegatedType = target),
            )
        }
    }

    /** 尝试直接解析内建操作符调用，避免进入普通 overload resolution。 */
    private fun tryResolveBuiltinOperatorCall(
        functionCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirFunctionCall? {
        if (functionCall.origin != CfirFunctionCallOrigin.Operator) return null
        val callee = functionCall.calleeReference as? CfirNamedReference ?: return null
        val explicitReceiver = functionCall.explicitReceiver ?: return null
        functionCall
            .tryResolveBuiltinOperatorWithFreshLambdaOperands(callee.name, data.expectedTypeOrNull)
            ?.let { return it }
        functionCall.tryResolveOperatorWithOnlyFreshLambdaOperands(callee.name)?.let { return it }
        // 官方 SynLiteralInBinaryExprFromRight 在右侧泛型类型无法提供 primitive target 时结束综合。
        // 左侧已经综合出的 primitive 不能把本次综合改成目标检查；外层真实 expected type 仍可检查上界。
        if (data.expectedTypeOrNull == null) {
            val rightOperand =
                functionCall.argumentList.arguments
                    .singleOrNull()
                    ?.coneTypeOrNull
                    ?.classifyOperatorOperand(session)
            if (rightOperand is ConeOperatorOperandClassification.PrimitiveUpperBoundTypeParameter &&
                rightOperand.hasInvalidDeclaredUpperBounds
            ) {
                return functionCall.invalidPrimitiveBoundBinaryOperatorOrNull(callee)
            }
        }
        // source 值的完成在 operator 试算快照之前；失败签名不能恢复出指向已 Frozen CS 的旧 candidate。
        val outerExpectedTarget =
            (data.expectedTypeOrNull ?: context.assignmentExpectedTypeForRoot(functionCall))
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { functionCall.hasHomogeneousBuiltinOperatorSignature(it) }
        // 非法 primitive 上界不把泛型值变成 primitive，但仍可检查到直接上界对应的
        // 具体右操作数类型；裸 literal 在这个综合入口使用其默认 Int64 / Float64。
        val primitiveBoundReceiver =
            explicitReceiver.coneTypeOrNull?.classifyOperatorOperand(session) as?
                ConeOperatorOperandClassification.PrimitiveUpperBoundTypeParameter
        val rightCheckTarget =
            if (primitiveBoundReceiver?.hasInvalidDeclaredUpperBounds == true) {
                functionCall.argumentList.arguments
                    .singleOrNull()
                    ?.coneTypeOrNull
                    ?.primitiveOperatorCheckTargetOrNull()
                    ?.takeIf { functionCall.hasSameOperandBuiltinOperatorSignature(it) }
            } else {
                null
            }
        val sourceTarget =
            explicitReceiver
                .takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { functionCall.hasSameOperandBuiltinOperatorSignature(it) }
                ?: functionCall.argumentList.arguments
                    .singleOrNull()
                    ?.takeUnless { it.isSoftOperatorLiteral() }
                    ?.coneTypeOrNull
                    ?.concretePrimitiveOperatorCheckTargetOrNull()
                    ?.takeIf { functionCall.hasSameOperandBuiltinOperatorSignature(it) }
                ?: outerExpectedTarget
                ?: rightCheckTarget
        if (sourceTarget == null) explicitReceiver.completePendingOperatorOperand(null)
        val receiverValue = explicitReceiver.coneTypeOrNull
        if (receiverValue?.isClosedOperatorInputType() == true &&
            receiverValue.classifyOperatorOperand(session) is ConeOperatorOperandClassification.Other
        ) {
            return null
        }
        val valueTarget =
            explicitReceiver
                .takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { functionCall.hasSameOperandBuiltinOperatorSignature(it) }
                ?: sourceTarget
        if (valueTarget != null) {
            explicitReceiver.completePendingOperatorOperand(valueTarget)
            functionCall.argumentList.arguments.forEach { it.completePendingOperatorOperand(valueTarget) }
        }

        // 复合赋值的目标只来自已建立的实际 RHS 根帧，候选试算仍由完整 operand 事务提交。
        (valueTarget ?: outerExpectedTarget)
            ?.takeIf { operandType -> functionCall.resolveSameOperandBuiltinOperatorAgainst(operandType) }
            ?.let { return functionCall }

        /*
         * 官方 ChkArithmeticExpr / SynLiteralInBinaryExpr 会以当前候选 primitive 类型重新检查两个 operand。
         * 当左侧已经是确定 primitive、右侧却是先独立综合出的嵌套 operator 或字面量时，必须
         * 先把右侧子树放回左侧 target 下重检；否则例如 `x: Int8 / (7 | 1)` 或 `a1 != 10` 会把
         * 右树的 ideal literal 默认成 Int64，丢失官方对目标 primitive 候选的检查机会。
         */
        if (callee.name != OperatorNameConventions.EXPONENTIATION) {
            val leftCheckTarget =
                explicitReceiver.coneTypeOrNull
                    ?.concretePrimitiveOperatorCheckTargetOrNull()
            val nestedArgument = functionCall.argumentList.arguments.singleOrNull()
            // 两方向目标取自试算前已经解析的 operand；不能把本轮写回结果反作另一方向的依据。
            val rightCheckTarget =
                nestedArgument
                    ?.coneTypeOrNull
                    ?.concretePrimitiveOperatorCheckTargetOrNull()
            if (leftCheckTarget != null && nestedArgument != null &&
                functionCall.resolveSameOperandBuiltinOperatorAgainst(leftCheckTarget)
            ) {
                return functionCall
            }

            if (rightCheckTarget != null &&
                (
                    explicitReceiver is CfirFunctionCall ||
                        explicitReceiver.hasControlFlowResult() ||
                        explicitReceiver.isSoftOperatorLiteral()
                )
            ) {
                if (functionCall.resolveSameOperandBuiltinOperatorAgainst(rightCheckTarget)) return functionCall
            }
        }

        val receiverType =
            explicitReceiver.stableBuiltinOperatorOperandTypeOrNull() ?: return functionCall
                .invalidPrimitiveBoundBinaryOperatorOrNull(callee)
        val argumentTypes =
            functionCall.argumentList.arguments.map { argument ->
                argument.stableBuiltinOperatorOperandTypeOrNull() ?: return functionCall
                    .invalidPrimitiveBoundBinaryOperatorOrNull(callee)
            }
        val propagatedArgumentError =
            argumentTypes.firstNotNullOfOrNull { argumentType ->
                argumentType.propagatedErrorTypeOrNull()
            }
        if (
            callee.name == OperatorNameConventions.EXPONENTIATION &&
            propagatedArgumentError != null &&
            BuiltinPrimitiveOperators.isBuiltinPrimitiveOperand(receiverType)
        ) {
            return functionCall.invalidExponentiationOperatorOrNull(callee, receiverType, argumentTypes)
        }
        (receiverType.propagatedErrorTypeOrNull() ?: propagatedArgumentError)?.let { propagatedErrorType ->
            return CfirBuiltinOperatorResolver.publishFailure(functionCall, propagatedErrorType, propagated = true)
        }
        if (callee.name == OperatorNameConventions.EXPONENTIATION &&
            functionCall.hasMultipleExponentiationTargets(receiverType, argumentTypes)
        ) {
            return functionCall.invalidExponentiationOperatorOrNull(callee, receiverType, argumentTypes)
        }
        val builtinMatch =
            CfirBuiltinOperatorResolver.tryResolveBuiltinOperator(
                callee.name,
                receiverType,
                argumentTypes,
                session,
            ) ?: return functionCall.invalidExponentiationOperatorOrNull(callee, receiverType, argumentTypes)
        val operands = listOf(explicitReceiver) + functionCall.argumentList.arguments
        val operandTargets = listOf(builtinMatch.signature.receiverKind) + builtinMatch.signature.parameterKinds
        if (operands.zip(operandTargets).any { (operand, kind) ->
                !CfirIntConstantEvalUtils.fitsIntegerLiteralTarget(operand, ConePrimitiveType(kind))
            }
        ) {
            // builtin target 试算不能发布失败的值域类型；普通 member lookup 必须重新消费 ideal source，
            // 与 Native binary Clear 后的 operator discovery 同形。已完成调用/非 literal 输入不改动。
            if (data.expectedTypeOrNull == null) {
                operands
                    .filterIsInstance<CfirLiteralExpression>()
                    .filter { it.explicitNumericLiteralType() == null }
                    .forEach { it.replaceConeTypeOrNull(synthesizeLiteralType(it.kind)) }
            }
            return null
        }
        val returnType =
            if (callee.name == OperatorNameConventions.EXPONENTIATION) {
                builtinMatch.returnType
            } else {
                data.expectedTypeOrNull?.let { expectedType ->
                    IdealTypeResolver.resolveIfIdeal(builtinMatch.returnType, expectedType)
                } ?: builtinMatch.returnType
            }
        return CfirBuiltinOperatorResolver.publishResult(functionCall, builtinMatch.signature, returnType)
    }

    /**
     * 按官方 binary check-mode 解析可能为内建 primitive 运算的操作数。
     *
     * `+` 等 token 同时可以解析为用户定义操作符，因此只有源级 operator 名称存在内建
     * primitive 签名时才改变操作数解析方向；最终是否使用内建签名仍由
     * [tryResolveBuiltinOperatorCall] 的完整类型检查决定。右侧无法提供 primitive target
     * 时，左接收者保持常规 receiver 解析，避免把没有语义依据的 expected type 注入调用。
     */
    private fun CfirFunctionCall.tryTransformHomogeneousBuiltinOperatorOperands(data: ResolutionMode): Boolean {
        if (origin != CfirFunctionCallOrigin.Operator) return false
        val callee = calleeReference as? CfirNamedReference ?: return false
        if (!callee.name.isHomogeneousResultOperator()) return false
        if (explicitReceiver == null || argumentList.arguments.size != 1) return false
        if (BuiltinPrimitiveOperators.signaturesForOperator(callee.name, argumentList.arguments.size).isEmpty()) return false

        val expectedTarget =
            data.expectedTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { target -> hasHomogeneousBuiltinOperatorSignature(target) }
        val syntacticRightTarget =
            argumentList.arguments
                .single()
                .syntacticPrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { target -> hasHomogeneousBuiltinOperatorSignature(target) }
        /*
         * 只有已经由外层上下文或源码显式构造确定的 primitive 才能改变解析方向。
         * 普通调用和嵌套 operator 的 concrete type 都是其自身解析过程的结果，不能反过来
         * 作为同构运算的目标；否则会把正常的 widening、幂运算和参数形状诊断错误地改写
         * 为 homogeneous operator 检查。裸数值字面量例外：官方 binary check-mode 会先
         * 合成并替换其 ideal 类型，整数/浮点分别得到默认 Int64/Float64，再检查左树。
         */
        val rightOperandIsLiteral = argumentList.arguments.single().isNumericLiteralOperand()
        /*
         * 裸 literal 的 ideal 类型不是左操作数的目标类型。官方 binary check-mode
         * 会让已经确定的左 primitive 决定 literal 的最终类型；否则
         * `Data().foo() - 4` 会先把 `4` 的默认 Int64 反向传给 Int32 返回值的
         * `foo()`，而 `S() + 1` 甚至会把结构体构造器错误地按 Int64 返回值筛掉。
         * 因此 literal 右操作数必须先在无 expected type 下解析 receiver。
         */
        val receiverTarget =
            if (rightOperandIsLiteral && expectedTarget == null && builtinOperatorReceiverProbeDepth == 0) {
                builtinOperatorReceiverProbeDepth++
                try {
                    val mode =
                        if (explicitReceiver?.isSoftOperatorLiteral() == true) {
                            ResolutionMode.ReceiverResolution
                        } else {
                            ResolutionMode.ContextIndependent
                        }
                    transformExplicitReceiver(
                        transformer,
                        mode,
                    )
                    explicitReceiver
                        ?.coneTypeOrNull
                        ?.primitiveOperatorCheckTargetOrNull()
                        ?.takeIf { target -> hasHomogeneousBuiltinOperatorSignature(target) }
                } finally {
                    builtinOperatorReceiverProbeDepth--
                }
            } else {
                null
            }
        if (
            rightOperandIsLiteral &&
            receiverTarget == null &&
            explicitReceiver?.coneTypeOrNull?.let { receiverType ->
                receiverType !is ConeErrorType &&
                    receiverType.classifyOperatorOperand(session) is ConeOperatorOperandClassification.Other
            } == true
        ) {
            // 非 primitive receiver 的 literal 运算可能是用户定义 operator；它必须进入
            // 普通 callable resolution，不能被 builtin operator 的 expected type 预解析截断。
            return false
        }
        val target = receiverTarget ?: expectedTarget ?: syntacticRightTarget ?: return false
        // target 已由外层上下文或源码形态确定；两侧均继承它，但 CFG 必须按先左后右求值。
        // 官方 TranslateBinaryExpr 同样先保存 lhs 的值，右侧的赋值不能改变该值。
        if (receiverTarget == null) {
            val receiverMode = withExpectedType(target, isOperatorOperandInference = true)
            transformExplicitReceiver(transformer, receiverMode)
        }
        // 控制流的 target check 可能失败；先保留合法综合结果，再由结果完成事务检查目标。
        val actualReceiverType = explicitReceiver?.coneTypeOrNull
        if (actualReceiverType?.isClosedOperatorInputType() == true &&
            actualReceiverType.classifyOperatorOperand(session) is ConeOperatorOperandClassification.Other
        ) {
            return false
        }
        val actualReceiverTarget =
            explicitReceiver
                ?.takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { hasHomogeneousBuiltinOperatorSignature(it) }
        val argumentResolutionMode = withExpectedType(actualReceiverTarget ?: target, isOperatorOperandInference = true)
        val transformedArgumentList: CfirArgumentList =
            context.withCallArgumentResolution {
                argumentList.transform(transformer, argumentResolutionMode)
            }
        replaceArgumentList(transformedArgumentList)
        explicitReceiver?.materializeResolvedReceiverType()
        return true
    }

    /**
     * 同操作数 primitive 的左控制流值/调用/裸字面量保留待定形态，待右值类型确定后完成。
     * 条件和分支仍按先左后右建立 CFG；普通成员 receiver 与幂运算沿原独立解析路径。
     */
    private fun CfirFunctionCall.controlFlowOperatorReceiverResolutionMode(): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator || argumentList.arguments.size != 1 ||
            explicitReceiver?.let {
                it.hasControlFlowResult() || it is CfirFunctionCall || it.isSoftOperatorLiteral()
            } != true
        ) {
            return null
        }
        val callee = calleeReference as? CfirNamedReference ?: return null
        if (!callee.name.isSameOperandBinaryOperator()) return null
        val signatures = BuiltinPrimitiveOperators.signaturesForOperator(callee.name, argumentList.arguments.size)
        return ResolutionMode.ContextDependent.ForOperatorOperandInference.takeIf {
            signatures.any { signature ->
                signature.parameterKinds.all { it == signature.receiverKind }
            }
        }
    }

    /** receiver 的 proper 值已知时先传实际目标；其余 operator 实参等待真实候选参数。 */
    private fun CfirFunctionCall.controlFlowOperatorArgumentResolutionMode(): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator) return null
        // lambda 是原 operator 的 postponed argument；primitive 端点不能成为它的独立 FULL 目标。
        if (argumentList.arguments.any { it.unwrapAnonymousFunctionExpression() != null }) {
            return ResolutionMode.ContextDependent
        }
        val receiverTarget =
            explicitReceiver
                ?.takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { hasSameOperandBuiltinOperatorSignature(it) }
        return receiverTarget?.let { withExpectedType(it, isOperatorOperandInference = true) }
            ?: ResolutionMode.ContextDependent.ForOperatorOperandInference
    }

    /** 只识别具有独立结果分支的语法结构，不从文本或最终偶然类型猜测。 */
    private fun CfirExpression.hasControlFlowResult(): Boolean =
        when (this) {
            is CfirMatchExpression, is CfirIfExpression, is CfirTryExpression, is CfirBlock -> true
            is CfirWrappedExpression -> expression.hasControlFlowResult()
            else -> false
        }

    /** 同操作数运算的全部操作数落在同一 primitive 类型（涵盖算术/位运算以及比较/相等运算）。 */
    private fun CfirFunctionCall.hasSameOperandBuiltinOperatorSignature(operandType: ConePrimitiveType): Boolean {
        val callee = calleeReference as? CfirNamedReference ?: return false
        if (!callee.name.isSameOperandBinaryOperator()) return false
        val signatures =
            BuiltinPrimitiveOperators
                .signaturesForOperator(callee.name, argumentList.arguments.size)
                .filter { it.receiverKind == operandType.kind }
        return signatures.isNotEmpty() &&
            signatures.all { candidate ->
                candidate.parameterKinds.all { parameterKind -> parameterKind == operandType.kind }
            }
    }

    /** 同构结果运算的全部实参签名与返回类型都继承 expectedType；布尔结果比较不从外层 Bool 目标反推操作数。 */
    private fun CfirFunctionCall.hasHomogeneousBuiltinOperatorSignature(expectedType: ConePrimitiveType): Boolean {
        val callee = calleeReference as? CfirNamedReference ?: return false
        if (!callee.name.isHomogeneousResultOperator()) return false
        val signatures =
            BuiltinPrimitiveOperators
                .signaturesForOperator(callee.name, argumentList.arguments.size)
                .filter { it.receiverKind == expectedType.kind }
        return signatures.isNotEmpty() &&
            signatures.all { candidate ->
                candidate.returnKind == expectedType.kind &&
                    candidate.parameterKinds.all { parameterKind -> parameterKind == expectedType.kind }
            }
    }

    /**
     * 仅将已经是 concrete primitive 的外层期望类型作为 binary check-mode target。
     *
     * [primitiveOperatorCheckTargetOrNull] 会为实际内建运算把理想字面量归一化为默认
     * Int64/Float64；该归一化不代表调用上下文已经选择了目标类型，因而不能用于决定
     * 操作数解析顺序。
     */
    private fun ConeCangJieType.concretePrimitiveOperatorCheckTargetOrNull(): ConePrimitiveType? {
        if (!isClosedOperatorInputType()) return null
        val primitive =
            classifyOperatorOperand(session) as? ConeOperatorOperandClassification.Primitive
                ?: return null
        if (primitive.kind.isIdeal || primitive.kind == PrimitiveTypeKind.NOTHING) return null
        return ConePrimitiveType(primitive.kind)
    }

    /**
     * 识别 binary check-mode 可以直接确定的右操作数 primitive 目标。
     *
     * 官方 `SynLiteralInBinaryExprFromRight` 会先把裸整数/浮点字面量的 ideal 类型收敛
     * 为默认 `Int64`/`Float64`；显式 primitive 转换则直接使用其转换目标，例如 `Int32(3)`。
     * 普通调用和嵌套 operator 不在这里提供目标，它们必须在自己的解析过程中定型。
     */
    private fun CfirExpression.syntacticPrimitiveOperatorCheckTargetOrNull(): ConePrimitiveType? =
        when (this) {
            is CfirLiteralExpression -> {
                when (kind) {
                    CfirLiteralKind.INT, CfirLiteralKind.FLOAT -> {
                        (explicitNumericLiteralType() ?: synthesizeLiteralType(kind)).primitiveOperatorCheckTargetOrNull()
                    }

                    else -> {
                        null
                    }
                }
            }

            else -> {
                explicitPrimitiveConversionTargetOrNull()
            }
        }

    /**
     * 识别源码直接写出的 primitive 数值转换，例如 `Int32(3)`。
     *
     * raw CFIR 在 PSI 和 LightTree 路径都会把这类语法规范化为 [CfirTypeConversion]，
     * 因而必须从 [CfirBasicTypeRef] 读取其目标名称，而不能把它误当成普通函数调用。
     * 这是无需先解析左子树即可确定的右侧 target；Ideal/Nothing 等内部类型不参与。
     */
    private fun CfirExpression.explicitPrimitiveConversionTargetOrNull(): ConePrimitiveType? {
        val conversion = this as? CfirTypeConversion ?: return null
        val targetTypeRef = conversion.targetTypeRef as? CfirBasicTypeRef ?: return null
        val primitiveKind =
            PrimitiveTypeKind.entries.singleOrNull { primitiveKind ->
                primitiveKind.typeName == targetTypeRef.name.asString() &&
                    !primitiveKind.isIdeal &&
                    primitiveKind != PrimitiveTypeKind.NOTHING
            } ?: return null
        return ConePrimitiveType(primitiveKind)
    }

    /**
     * 按对端操作数或外层给出的确定 primitive 目标重新检查同操作数 operator 子树。
     *
     * 这对应官方 binary check-mode / `SynLiteralInBinaryExpr`：算术/位运算与关系/相等比较
     * 共用相同的操作数目标传播规则；当作为外层操作数子表达式递归检查时（`requireMatchingReturnType = true`），
     * 仅允许结果类型同样等于 [operandType] 的同构运算命中，避免把布尔比较结果误当成操作数目标。
     */
    private fun CfirFunctionCall.resolveSameOperandBuiltinOperatorAgainst(
        operandType: ConePrimitiveType,
        requireMatchingReturnType: Boolean = false,
    ): Boolean {
        if (origin != CfirFunctionCallOrigin.Operator) return false
        val callee = calleeReference as? CfirNamedReference ?: return false
        if (requireMatchingReturnType) {
            if (!callee.name.isHomogeneousResultOperator()) return false
        } else {
            if (!callee.name.isSameOperandBinaryOperator()) return false
        }
        val argumentExpressions = argumentList.arguments
        val signature =
            BuiltinPrimitiveOperators
                .signaturesForOperator(callee.name, argumentExpressions.size)
                .singleOrNull { candidate ->
                    candidate.receiverKind == operandType.kind &&
                        candidate.parameterKinds.all { parameterKind -> parameterKind == operandType.kind } &&
                        (!requireMatchingReturnType || candidate.returnKind == operandType.kind)
                } ?: return false
        if (
            callee is org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference &&
            callee.signature == signature &&
            coneTypeOrNull == ConePrimitiveType(signature.returnKind)
        ) {
            return true
        }
        val receiver = explicitReceiver ?: return false
        val snapshot = CfirResolutionSnapshot.capture(this)
        var committed = false
        try {
            val receiverResolved = receiver.resolvePrimitiveOperatorOperandAgainst(ConePrimitiveType(signature.receiverKind))
            if (!receiverResolved) return false
            for ((argument, parameterKind) in argumentExpressions.zip(signature.parameterKinds)) {
                val argumentResolved = argument.resolvePrimitiveOperatorOperandAgainst(ConePrimitiveType(parameterKind))
                if (!argumentResolved) return false
            }

            CfirBuiltinOperatorResolver.publishResult(this, signature, ConePrimitiveType(signature.returnKind))
            committed = true
            return true
        } finally {
            if (!committed) snapshot.restore()
        }
    }

    /** 原 source 求值只补类型；不重跑 receiver/arguments/selector/CFG，也不触碰已 FULL 的引用。 */
    private fun CfirExpression.completePendingOperatorOperand(target: ConePrimitiveType?): Boolean {
        when (this) {
            is CfirWrappedExpression -> {
                if (!expression.completePendingOperatorOperand(target)) return false
                replaceConeTypeOrNull(expression.coneTypeOrNull)
            }

            is CfirBlock -> {
                val tail = statements.lastOrNull() as? CfirExpression ?: return false
                if (!tail.completePendingOperatorOperand(target)) return false
                writeResultType(session)
            }

            else -> {
                if (this !is CfirResolvable) return false
                val actual = (calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
                if (actual != null && !actual.callInfo.resolutionMode.isOperatorOperandInference) return false
                if (!components.callCompleter.tryCompletePendingSourceCall(
                        this,
                        target?.let {
                            withExpectedType(it, isOperatorOperandInference = true)
                        } ?: ResolutionMode.ContextIndependent,
                    )
                ) {
                    return false
                }
            }
        }
        return true
    }

    /** 无后缀 literal 的独立默认类型不充当另一 operand 的 proper source 目标。 */
    private fun CfirExpression.isSoftOperatorLiteral(): Boolean {
        var value = this
        while (value is CfirWrappedExpression) value = value.expression
        return value.isNumericLiteralOperand() &&
            (value as CfirLiteralExpression).explicitNumericLiteralType() == null
    }

    /** 只有数值字面量参与 primitive target 试算，Unit/Bool/String 走正常 operator 候选路径。 */
    private fun CfirExpression.isNumericLiteralOperand(): Boolean =
        this is CfirLiteralExpression && (kind == CfirLiteralKind.INT || kind == CfirLiteralKind.FLOAT)

    /** 将单个表达式按确定 primitive operator 形参类型检查并写回。 */
    private fun CfirExpression.resolvePrimitiveOperatorOperandAgainst(expectedType: ConePrimitiveType): Boolean {
        // 先处理实际 source candidate，未获准的引用不能绕过准入而命中内层 operator 的类型快捷返回。
        if (this is CfirFunctionCall && calleeReference is CfirNamedReferenceWithCandidate &&
            !components.callCompleter.tryCompletePendingSourceCall(
                this,
                withExpectedType(expectedType, isOperatorOperandInference = true),
            )
        ) {
            return false
        }
        if (this is CfirLiteralExpression) {
            /*
             * 官方 binary check-mode 会在每个候选 target 下清除 operand 后重新检查。
             * 这里不能直接复用第一次综合得到的 Int64/Float64，否则裸字面量无法
             * 接受当前候选的窄 primitive target。
             */
            resolveLiteralType(this, withExpectedType(expectedType, isOperatorOperandInference = true))
            if (!CfirIntConstantEvalUtils.fitsIntegerLiteralTarget(this, expectedType)) return false
        }
        if (this is CfirFunctionCall && resolveSameOperandBuiltinOperatorAgainst(expectedType, requireMatchingReturnType = true)) {
            return true
        }
        if (this is CfirFunctionCall && origin == CfirFunctionCallOrigin.Operator &&
            coneTypeOrNull?.let(BuiltinPrimitiveOperators::primitiveOperandKind)?.isIdeal == true
        ) {
            // 子树的目标检查已失败，不能只把根 IdealInt/IdealFloat 改成目标类型而绕过子操作数。
            return false
        }
        if (this is CfirFunctionCall && refineGenericOperatorOperand(expectedType)) return true
        if (hasControlFlowResult() || this is CfirWrappedExpression) {
            if (!completePrimitiveControlFlowResult(expectedType)) return false
        }
        val operandType = coneTypeOrNull ?: return false
        return when (val operand = operandType.classifyOperatorOperand(session)) {
            is ConeOperatorOperandClassification.Primitive -> {
                val actualType = IdealTypeResolver.resolveIfIdeal(operand.type, expectedType)
                val actualKind = BuiltinPrimitiveOperators.primitiveOperandKind(actualType)
                if (actualKind != expectedType.kind && actualKind != PrimitiveTypeKind.NOTHING) return false
                if (actualType != operandType) replaceConeTypeOrNull(actualType)
                true
            }

            is ConeOperatorOperandClassification.PrimitiveUpperBoundTypeParameter -> {
                operand.hasInvalidDeclaredUpperBounds &&
                    operand.primitiveUpperBounds.any { upperBound -> upperBound.kind == expectedType.kind }
            }

            is ConeOperatorOperandClassification.Error,
            is ConeOperatorOperandClassification.Other,
            -> {
                false
            }
        }
    }

    /**
     * 用首次名字查找的 discovery 重新定型泛型操作数，不再遍历已经求值的实参或改变作用域。
     * 官方 binary check-mode 对失败候选不提交试算诊断；同样通过完整节点快照保留原始综合结果。
     */
    private fun CfirFunctionCall.refineGenericOperatorOperand(expectedType: ConePrimitiveType): Boolean {
        val actualType = coneTypeOrNull ?: return false
        if (actualType is ConeErrorType || actualType == expectedType) return false
        val discoveries = callResolver.expectedTypeRefinementDiscovery(this) ?: return false
        if (discoveries.none { it.deterministicReturnType == null }) return false
        if (typeArguments.any { it.source != null }) return false

        val snapshot = CfirResolutionSnapshot.capture(this)
        var committed = false
        try {
            // completion 写回的无 source 类型实参不属于源码显式实例化。
            replaceTypeArguments(typeArguments.filter { it.source != null })
            val mode = withExpectedType(expectedType, isOperatorOperandInference = true)
            val (candidate, call) =
                callResolver.resolveCallFromPrecollectedCandidates(this, mode, discoveries)
                    ?: return false
            if (!candidate.isSuccessful) return false
            components.callCompleter.completeCall(call, mode)
            val kind = call.coneTypeOrNull?.let(BuiltinPrimitiveOperators::primitiveOperandKind)
            committed = kind == expectedType.kind || kind == PrimitiveTypeKind.NOTHING
            return committed
        } finally {
            if (!committed) snapshot.restore()
        }
    }

    /**
     * 对齐 Kotlin completion writer 的分支结果写回：只完成 block 尾表达式及结果分支。
     * selector、condition、guard、非尾语句和 finally 已按源码顺序求值，不得二次解析或重建 CFG。
     */
    private fun CfirExpression.completePrimitiveControlFlowResult(expectedType: ConePrimitiveType): Boolean {
        when (this) {
            is CfirWrappedExpression -> {
                if (!expression.resolvePrimitiveOperatorOperandAgainst(expectedType)) return false
                replaceConeTypeOrNull(checkNotNull(expression.coneTypeOrNull))
            }

            is CfirBlock -> {
                val tail = statements.lastOrNull() as? CfirExpression ?: return false
                if (!tail.resolvePrimitiveOperatorOperandAgainst(expectedType)) return false
                writeResultType(session)
            }

            is CfirIfExpression, is CfirMatchExpression, is CfirTryExpression -> {
                // 同一次 source 求值留下的实际 select candidate 只补类型；不再次遍历条件、分支或 CFG。
                check(this is CfirResolvable) { "Control-flow result must own its select reference" }
                if (calleeReference is CfirNamedReferenceWithCandidate &&
                    !components.callCompleter.tryCompletePendingSourceCall(
                        this,
                        withExpectedType(expectedType, isOperatorOperandInference = true),
                    )
                ) {
                    return false
                }
            }

            else -> {
                return false
            }
        }
        val actual = coneTypeOrNull ?: return false
        return actual == expectedType || actual.isNothing
    }

    /** 把 primitive/ideal 操作数规范化为 binary check-mode 可使用的目标类型。 */
    private fun ConeCangJieType.primitiveOperatorCheckTargetOrNull(): ConePrimitiveType? {
        val primitiveKind =
            (classifyOperatorOperand(session) as? ConeOperatorOperandClassification.Primitive)
                ?.kind
                ?: return null
        val targetKind =
            when (primitiveKind) {
                PrimitiveTypeKind.IDEAL_INT -> PrimitiveTypeKind.INT64
                PrimitiveTypeKind.IDEAL_FLOAT -> PrimitiveTypeKind.FLOAT64
                PrimitiveTypeKind.NOTHING -> return null
                else -> primitiveKind
            }
        return ConePrimitiveType(targetKind)
    }

    /**
     * 非法 primitive 声明上界参与二元运算时生成独立 operator 根诊断。
     */
    private fun CfirFunctionCall.invalidPrimitiveBoundBinaryOperatorOrNull(callee: CfirNamedReference): CfirFunctionCall? {
        val receiver = explicitReceiver ?: return null
        val argument = argumentList.arguments.singleOrNull() ?: return null
        val receiverType = receiver.coneTypeOrNull ?: return null
        val argumentType = argument.coneTypeOrNull ?: return null
        val hasInvalidPrimitiveBoundOperand =
            listOf(receiverType, argumentType).any { operandType ->
                val operand = operandType.classifyOperatorOperand(session)
                operand is ConeOperatorOperandClassification.PrimitiveUpperBoundTypeParameter &&
                    operand.hasInvalidDeclaredUpperBounds
            }
        if (!hasInvalidPrimitiveBoundOperand) return null
        val operatorToken = OperatorNameConventions.TOKENS_BY_OPERATOR_NAME[callee.name] ?: return null
        val diagnostic =
            ConeUnresolvedNameError(
                callee.name,
                operatorToken,
                receiver.invalidBinaryOperatorOperandType(receiverType),
                listOf(argument.invalidBinaryOperatorOperandType(argumentType)),
            )
        replaceCalleeReference(
            buildErrorNamedReference {
                source = callee.source
                name = callee.name
                this.diagnostic = diagnostic
            },
        )
        replaceConeTypeOrNull(ConeErrorType(diagnostic))
        return this
    }

    /**
     * 返回可供 primitive operator 表消费的稳定操作数类型。
     *
     * 泛型调用作为 operator 操作数时，调用仍处于 partial completion，结果 fresh variable
     * 尚未写回表达式节点；但它可能已经被调用自身实参约束为唯一 primitive lower/equality。
     * 这里只读取候选约束系统的结构化结果，不固定变量、不修改子调用 AST，也不消费 outer
     * expected-type 约束，因此不会把上下文相关的泛型调用提前完成。
     */
    private fun CfirExpression.stableBuiltinOperatorOperandTypeOrNull(): ConeCangJieType? {
        coneTypeOrNull?.let { type ->
            if (type is ConeErrorType) return type
            if (BuiltinPrimitiveOperators.isBuiltinPrimitiveOperand(type)) return type
        }

        val call = this as? CfirFunctionCall ?: return null
        val candidate = (call.calleeReference as? CfirNamedReferenceWithCandidate)?.candidate ?: return null
        if (candidate.isSourceCompletionWithdrawn ||
            candidate.implicitTypeComputationScope?.graph?.isCandidateWithdrawn(candidate) == true
        ) {
            return null
        }
        val storage = candidate.withConstraintSystemForCompletionResults { it.captureStorage() }
        val returnType = candidate.substitutedReturnTypeFromCalculator()
        val currentType =
            storage
                .buildCurrentSubstitutor(session.typeContext, emptyMap())
                .asCone()
                .substituteOrSelf(returnType)
        if (BuiltinPrimitiveOperators.isBuiltinPrimitiveOperand(currentType)) return currentType
        val returnVariable = currentType as? ConeTypeVariableType ?: return null
        val constraints =
            storage.notFixedTypeVariables[returnVariable.typeConstructor]
                ?.constraints
                ?: return null
        val stableTypes =
            constraints
                .asSequence()
                .filter { constraint ->
                    constraint.kind == org.cangnova.cangjie.resolve.calls.inference.model.ConstraintKind.LOWER ||
                        constraint.kind == org.cangnova.cangjie.resolve.calls.inference.model.ConstraintKind.EQUALITY
                }.mapNotNull { constraint -> constraint.type as? ConeCangJieType }
                .map { type -> IdealTypeResolver.resolveIfIdeal(type) }
                .filter(BuiltinPrimitiveOperators::isBuiltinPrimitiveOperand)
                .distinct()
                .toList()
        return stableTypes.singleOrNull()
    }

    /**
     * 无上下文 lambda 中 operator 的所有操作数都只是 placeholder 时，仍要给表达式本身一个类型。
     *
     * 这里仅写入由语法确定的约束：逻辑运算直接约束为 Bool；其余同构 primitive 运算把
     * 所有 operand 与结果 fresh type 连接起来，等待外层 expected type、字面量或调用实参继续定型。
     */
    private fun CfirFunctionCall.tryResolveOperatorWithOnlyFreshLambdaOperands(operatorName: Name): CfirFunctionCall? {
        val operandExpressions = listOfNotNull(explicitReceiver) + argumentList.arguments
        if (operandExpressions.isEmpty()) return null
        val operandTypes =
            operandExpressions.map { expression ->
                expression.lambdaPrimitiveOperandTypeOrNull() ?: return null
            }
        if (operandTypes.any { it.operatorInferenceTypeVariableConstructorOrNull() == null }) return null

        when {
            operatorName.isBooleanResultOperator() -> {
                linkFreshOperatorOperandsTo(operandTypes.first(), operandTypes.drop(1))
                replaceConeTypeOrNull(ConePrimitiveType(PrimitiveTypeKind.BOOLEAN))
            }

            operatorName.isHomogeneousResultOperator() -> {
                val resultType = operandTypes.first()
                linkFreshOperatorOperandsTo(resultType, operandTypes.drop(1))
                replaceConeTypeOrNull(resultType)
            }

            else -> {
                return null
            }
        }
        return this
    }

    /**
     * 用官方 primitive operator 签名为无上下文 lambda 参数 placeholder 注入约束。
     *
     * 完整 primitive 运算仍由 [tryResolveBuiltinOperatorCall] 的普通路径处理；这里仅覆盖
     * PCLA 中操作数尚含 fresh lambda type variable 的场景。若已知操作数无法筛出唯一
     * 内建签名，则保持未解析状态，交给后续 completion 报告 lambda 参数无法推断。
     */
    private fun CfirFunctionCall.tryResolveBuiltinOperatorWithFreshLambdaOperands(
        operatorName: Name,
        expectedReturnType: ConeCangJieType?,
    ): CfirFunctionCall? {
        val signature =
            inferUniqueBuiltinPrimitiveOperatorSignature(
                operatorName = operatorName,
                expectedReturnType = expectedReturnType,
                receiverExpression = explicitReceiver ?: return null,
                argumentExpressions = argumentList.arguments,
            ) ?: return null
        applyBuiltinPrimitiveOperatorSignature(signature)
        return CfirBuiltinOperatorResolver.publishResult(this, signature, ConePrimitiveType(signature.returnKind))
    }

    /**
     * 从 primitive 内建签名表中筛选唯一可用签名。
     */
    private fun inferUniqueBuiltinPrimitiveOperatorSignature(
        operatorName: Name,
        expectedReturnType: ConeCangJieType?,
        receiverExpression: CfirExpression,
        argumentExpressions: List<CfirExpression>,
    ): BuiltinPrimitiveOperatorSignature? {
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return null

        val operandExpressions = listOf(receiverExpression) + argumentExpressions
        val operandTypes = operandExpressions.map { it.lambdaPrimitiveOperandTypeOrNull() ?: return null }
        val expectedReturnKind =
            expectedReturnType
                ?.takeUnless { it.isUnit }
                ?.let { BuiltinPrimitiveOperators.primitiveOperandKind(it) }
        val freshConstructors = operandTypes.map { it.operatorInferenceTypeVariableConstructorOrNull() }
        if (freshConstructors.all { it == null }) return null

        val signatures = BuiltinPrimitiveOperators.signaturesForOperator(operatorName, argumentExpressions.size)
        // 全部操作数都是待推断类型变量且无期望返回类型时，官方靠播种 sum 上的操作符可用性
        // 收窄（`{x => x+x}` 中 Unit 无内建 `+`，sum={Int64,Unit} 收窄到唯一 Int64）；
        // 这里向会话查询 owner-sum 并做同一收窄，恰有一个 owner 支持时按已知类型参与筛选。
        // ** 的合法类型对由官方 CheckExponentByBaseTy 独立规定；相同变量同时占据
        // 两个位置时，签名一致性即可唯一确定 Float64，不要求预先有 nominal owner 候选。
        val effectiveOperandTypes =
            if (freshConstructors.all { it != null } && expectedReturnKind == null &&
                operatorName != OperatorNameConventions.EXPONENTIATION
            ) {
                narrowAllFreshOperandTypesByOwnerOperatorSupport(
                    signatures = signatures,
                    operandTypes = operandTypes,
                    freshConstructors = freshConstructors,
                ) ?: return null
            } else {
                operandTypes
            }
        return signatures
            .filter { signature ->
                if (expectedReturnKind != null && signature.returnKind != expectedReturnKind) return@filter false

                val expectedKinds = listOf(signature.receiverKind) + signature.parameterKinds
                operandTypes.indices.all { index ->
                    val type = effectiveOperandTypes[index]
                    type.operatorInferenceTypeVariableConstructorOrNull() != null ||
                        type.matchesPrimitiveOperatorExpectedKind(expectedKinds[index])
                } && sameFreshOperandsHaveSameExpectedKind(freshConstructors, expectedKinds)
            }.singleOrNull()
    }

    /**
     * 全 fresh 操作数场景下按会话维护 owner-sum 的操作符可用性收窄操作数类型。
     *
     * 对每个涉及的类型变量读取其候选 owner 集合，淘汰不支持该操作符（签名表无任何
     * 签名能同时容纳该 owner 出现的全部位置）的 owner；恰有一个幸存者时把它作为该
     * 变量的已知类型替换进操作数列表，后续筛选即等价于官方把 sum 收窄到该 owner。
     * 任一变量缺少 owner 记录、owner 均不支持或多个 owner 都支持（如双数值 owner 的 `*`，
     * 官方同样解不出）时返回 null，保持既有放弃行为。
     */
    private fun narrowAllFreshOperandTypesByOwnerOperatorSupport(
        signatures: List<BuiltinPrimitiveOperatorSignature>,
        operandTypes: List<ConeCangJieType>,
        freshConstructors: List<TypeConstructorMarker?>,
    ): List<ConeCangJieType>? {
        val resolvedByConstructor = linkedMapOf<TypeConstructorMarker, ConeCangJieType>()
        for (constructor in freshConstructors.filterNotNull().distinct()) {
            val ownerTypes =
                components.context.inferenceSession
                    .knownCandidateOwnerTypesForFreshReceiver(constructor)
            if (ownerTypes.isEmpty()) return null
            val freshPositions = operandTypes.indices.filter { freshConstructors[it] == constructor }
            val supportedOwners =
                ownerTypes.filter { owner ->
                    val ownerKind = BuiltinPrimitiveOperators.primitiveOperandKind(owner)
                    signatures.any { signature ->
                        val expectedKinds = listOf(signature.receiverKind) + signature.parameterKinds
                        freshPositions.all { position -> expectedKinds[position] == ownerKind }
                    }
                }
            val uniqueOwner = supportedOwners.singleOrNull() ?: return null
            resolvedByConstructor[constructor] = uniqueOwner
        }
        return operandTypes.map { type ->
            type
                .operatorInferenceTypeVariableConstructorOrNull()
                ?.let { resolvedByConstructor[it] }
                ?: type
        }
    }

    /**
     * 同一个 fresh lambda 参数在同一个运算中出现多次时，签名的对应 operand 类型必须一致。
     */
    private fun sameFreshOperandsHaveSameExpectedKind(
        freshConstructors: List<TypeConstructorMarker?>,
        expectedKinds: List<PrimitiveTypeKind>,
    ): Boolean {
        val expectedByConstructor = linkedMapOf<TypeConstructorMarker, PrimitiveTypeKind>()
        for ((constructor, expectedKind) in freshConstructors.zip(expectedKinds)) {
            constructor ?: continue
            val previous = expectedByConstructor.putIfAbsent(constructor, expectedKind)
            if (previous != null && previous != expectedKind) return false
        }
        return true
    }

    /**
     * 将唯一 primitive 签名写回 operand 类型和 PCLA 约束系统。
     */
    private fun CfirFunctionCall.applyBuiltinPrimitiveOperatorSignature(signature: BuiltinPrimitiveOperatorSignature) {
        val operandExpressions = listOfNotNull(explicitReceiver) + argumentList.arguments
        val expectedTypes = (listOf(signature.receiverKind) + signature.parameterKinds).map(::ConePrimitiveType)
        for ((expression, expectedType) in operandExpressions.zip(expectedTypes)) {
            expression.applyPrimitiveOperatorExpectedType(expectedType)
        }
    }

    /**
     * 对 fresh lambda operand 加入 subtype 约束；对 ideal literal operand 则按签名目标类型落地。
     */
    private fun CfirExpression.applyPrimitiveOperatorExpectedType(expectedType: ConePrimitiveType) {
        val currentType = lambdaPrimitiveOperandTypeOrNull() ?: return
        if (currentType.operatorInferenceTypeVariableConstructorOrNull() != null) {
            components.context.inferenceSession.addSubtypeConstraintIfCompatible(currentType, expectedType, this)
            return
        }

        val approximatedType = IdealTypeResolver.resolveIfIdeal(currentType, expectedType)
        if (approximatedType != currentType) {
            replaceConeTypeOrNull(approximatedType)
        }
    }

    /**
     * 判断类型是否为无上下文 lambda 参数 placeholder 对应的 fresh type variable。
     */
    private fun ConeCangJieType.freshLambdaTypeVariableConstructorOrNull(): TypeConstructorMarker? =
        (this as? ConeTypeVariableType)
            ?.typeConstructor
            ?.takeIf { it.originalTypeParameter == null }

    /**
     * operator 语法可反推当前候选约束系统中的类型变量。
     *
     * 无上下文 lambda placeholder 和外层泛型候选变量都需要参与；后者对应
     * `f<T>({ x => x + 1 })` 这类通过 lambda body 反推 `T` 的场景。
     */
    private fun ConeCangJieType.operatorInferenceTypeVariableConstructorOrNull(): TypeConstructorMarker? =
        (this as? ConeTypeVariableType)?.typeConstructor

    /** 在 PCLA 里用双向 subtype 约束表达 operator operand 与结果的同构关系。 */
    private fun CfirFunctionCall.linkFreshOperatorOperandsTo(
        resultType: ConeCangJieType,
        operandTypes: List<ConeCangJieType>,
    ) {
        for (operandType in operandTypes) {
            components.context.inferenceSession.addSubtypeConstraintIfCompatible(operandType, resultType, this)
            components.context.inferenceSession.addSubtypeConstraintIfCompatible(resultType, operandType, this)
        }
    }

    /** 比较/相等 operator：结果由语法确定为 Bool，operand 类型仍等待后续证据。 */
    private fun Name.isBooleanResultOperator(): Boolean =
        this == OperatorNameConventions.EQUALS ||
            this == OperatorNameConventions.NOT_EQUALS ||
            this == OperatorNameConventions.COMPARE_LT ||
            this == OperatorNameConventions.COMPARE_LTEQ ||
            this == OperatorNameConventions.COMPARE_GT ||
            this == OperatorNameConventions.COMPARE_GTEQ

    /** 同操作数二元 operator：左右操作数共享同一 primitive 种类。 */
    private fun Name.isSameOperandBinaryOperator(): Boolean = isHomogeneousResultOperator() || isBooleanResultOperator()

    /** 同构结果 operator：结果类型与 operand 类型相同。 */
    private fun Name.isHomogeneousResultOperator(): Boolean =
        this == OperatorNameConventions.UNARY_MINUS ||
            this == OperatorNameConventions.PLUS ||
            this == OperatorNameConventions.MINUS ||
            this == OperatorNameConventions.TIMES ||
            this == OperatorNameConventions.DIV ||
            this == OperatorNameConventions.REM ||
            this == OperatorNameConventions.AND ||
            this == OperatorNameConventions.OR ||
            this == OperatorNameConventions.XOR

    /**
     * 读取 operand 类型；当表达式是 lambda 参数引用但表达式节点尚未写入类型时，
     * 从参数声明的 placeholder type ref 恢复类型并同步到表达式。
     */
    private fun CfirExpression.lambdaPrimitiveOperandTypeOrNull(): ConeCangJieType? {
        coneTypeOrNull?.let { return it }
        val parameterType = lambdaValueParameterTypeOrNull() ?: return null
        replaceConeTypeOrNull(parameterType)
        return parameterType
    }

    /**
     * 从 lambda 参数引用中取得声明侧 placeholder 类型。
     */
    private fun CfirExpression.lambdaValueParameterTypeOrNull(): ConeCangJieType? {
        val access = this as? CfirQualifiedAccessExpression ?: return null
        val symbol =
            when (val reference = access.calleeReference) {
                is CfirResolvedNamedReference -> reference.resolvedSymbol
                is CfirNamedReferenceWithCandidate -> reference.candidateSymbol
                else -> null
            } as? CfirValueParameterSymbol ?: return null
        return symbol.cfir.returnTypeRef.coneTypeOrNull
    }

    /**
     * 判断已知 operand 是否可按官方 primitive operator 规则视为目标 primitive 种类。
     */
    private fun ConeCangJieType.matchesPrimitiveOperatorExpectedKind(expectedKind: PrimitiveTypeKind): Boolean {
        val normalizedType = IdealTypeResolver.resolveIfIdeal(this)
        val actualKind = BuiltinPrimitiveOperators.primitiveOperandKind(normalizedType) ?: return false
        return actualKind == expectedKind || actualKind == PrimitiveTypeKind.NOTHING
    }

    /** 为内建幂运算选择实参解析模式。 */
    private fun CfirFunctionCall.builtinExponentiationArgumentResolutionMode(): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator) return null
        val callee = calleeReference as? CfirNamedReference ?: return null
        if (callee.name != OperatorNameConventions.EXPONENTIATION) return null
        val expectedKinds = BuiltinPrimitiveOperators.exponentiationArgumentExpectedKinds(explicitReceiver?.coneTypeOrNull)
        if (expectedKinds.isEmpty()) return null
        val argument = argumentList.arguments.singleOrNull() ?: return null
        if (argument.looksLikeConstructorCall()) {
            return ResolutionMode.ContextIndependent
        }
        if (expectedKinds.size == 1) {
            val expectedKind = expectedKinds.single()
            if (
                expectedKind == PrimitiveTypeKind.UINT64 &&
                CfirIntConstantEvalUtils.parseSignedIntExpression(argument)?.value?.let { it < BigInteger.ZERO } == true
            ) {
                return ResolutionMode.ContextIndependent
            }
            return withExpectedType(ConePrimitiveType(expectedKind))
        }

        val literalKind = argument.exponentiationLiteralKindOrNull()
        if (literalKind == null) {
            // 多个指数目标先保留源码实参的候选发现，再逐目标独立检查。
            return ResolutionMode.ContextIndependent
        }
        val expectedKind =
            when {
                literalKind == CfirLiteralKind.INT && PrimitiveTypeKind.INT64 in expectedKinds -> PrimitiveTypeKind.INT64
                literalKind == CfirLiteralKind.FLOAT && PrimitiveTypeKind.FLOAT64 in expectedKinds -> PrimitiveTypeKind.FLOAT64
                else -> return null
            }
        return withExpectedType(ConePrimitiveType(expectedKind))
    }

    /**
     * 按官方指数运算的 target-based type-check 先检查底数。
     *
     * `-2 ** 63` 的底数必须在外层 `Int64` 目标下完成，随后指数才能以 `UInt64`
     * 重新检查。若仍按普通 receiver-resolution 先独立完成负数字面量，调用完成阶段会
     * 在指数签名匹配前丢失该目标，最终把合法指数运算误判为无效二元运算。
     */
    private fun CfirFunctionCall.builtinExponentiationReceiverResolutionMode(data: ResolutionMode): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator) return null
        val callee = calleeReference as? CfirNamedReference ?: return null
        if (callee.name != OperatorNameConventions.EXPONENTIATION) return null

        val expectedType = data.expectedTypeOrNull?.fullyExpandedType() as? ConePrimitiveType ?: return null
        return when (expectedType.kind) {
            PrimitiveTypeKind.INT64,
            PrimitiveTypeKind.FLOAT64,
            -> withExpectedType(expectedType)

            else -> null
        }
    }

    /**
     * 按官方 `ChkShiftExpr` 将外层整数目标类型下推到移位左操作数。
     *
     * 移位运算符 `<<` / `>>` 的结果类型等于左操作数类型，右操作数为独立整数移位量，
     * 不能像同操作数运算那样依赖右侧类型反推左操作数。
     */
    private fun CfirFunctionCall.builtinShiftReceiverResolutionMode(data: ResolutionMode): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator) return null
        val callee = calleeReference as? CfirNamedReference ?: return null
        if (callee.name != OperatorNameConventions.LEFT_SHIFT &&
            callee.name != OperatorNameConventions.RIGHT_SHIFT
        ) {
            return null
        }

        val expectedType =
            (data.expectedTypeOrNull ?: context.assignmentExpectedTypeForRoot(this))
                ?.fullyExpandedType() as? ConePrimitiveType ?: return null
        val supportsShiftTarget =
            BuiltinPrimitiveOperators
                .signaturesForOperator(callee.name, argumentList.arguments.size)
                .any { it.receiverKind == expectedType.kind && it.returnKind == expectedType.kind }
        return if (supportsShiftTarget) {
            withExpectedType(expectedType, isOperatorOperandInference = true)
        } else {
            null
        }
    }

    /** 按官方 `ChkShiftExpr` 独立综合移位右操作数，避免把左侧目标类型或悬空推断模式传给移位量。 */
    private fun CfirFunctionCall.builtinShiftArgumentResolutionMode(): ResolutionMode? {
        if (origin != CfirFunctionCallOrigin.Operator) return null
        val callee = calleeReference as? CfirNamedReference ?: return null
        if (callee.name != OperatorNameConventions.LEFT_SHIFT &&
            callee.name != OperatorNameConventions.RIGHT_SHIFT
        ) {
            return null
        }
        val receiverType = explicitReceiver?.coneTypeOrNull ?: return null
        if (receiverType.isClosedOperatorInputType() &&
            receiverType.classifyOperatorOperand(session) is ConeOperatorOperandClassification.Other
        ) {
            return null
        }
        return ResolutionMode.ContextIndependent
    }

    /** 判断表达式形态是否像无参类型构造调用。 */
    private fun CfirExpression.looksLikeConstructorCall(): Boolean {
        val call = this as? CfirFunctionCall ?: return false
        if (call.explicitReceiver != null || call.argumentList.arguments.isNotEmpty()) return false
        val callee = call.calleeReference as? CfirNamedReference ?: return false
        return callee.name
            .asString()
            .firstOrNull()
            ?.isUpperCase() == true
    }

    /** 提取幂运算实参中的字面量种类，支持一元正负包装。 */
    private fun CfirExpression.exponentiationLiteralKindOrNull(): CfirLiteralKind? {
        (this as? CfirLiteralExpression)?.let { return it.kind }
        val call = this as? CfirFunctionCall ?: return null
        if (call.argumentList.arguments.isNotEmpty()) return null
        val reference = call.calleeReference as? CfirNamedReference ?: return null
        if (
            reference.name != OperatorNameConventions.UNARY_MINUS &&
            reference.name != OperatorNameConventions.UNARY_PLUS
        ) {
            return null
        }
        return (call.explicitReceiver as? CfirLiteralExpression)?.kind
    }

    /** 幂运算非法时构造 unresolved operator 诊断并回写调用。 */
    private fun CfirFunctionCall.invalidExponentiationOperatorOrNull(
        callee: CfirNamedReference,
        receiverType: ConeCangJieType,
        argumentTypes: List<ConeCangJieType>,
    ): CfirFunctionCall? {
        if (callee.name != OperatorNameConventions.EXPONENTIATION) return null
        if (argumentTypes.size != 1) return null
        if (!BuiltinPrimitiveOperators.isBuiltinPrimitiveOperand(receiverType)) return null

        val operatorToken = OperatorNameConventions.TOKENS_BY_OPERATOR_NAME[callee.name] ?: return null
        val diagnostic =
            ConeUnresolvedNameError(
                callee.name,
                operatorToken,
                explicitReceiver?.invalidBinaryOperatorOperandType(receiverType) ?: receiverType,
                listOf(argumentList.arguments.single().invalidBinaryOperatorOperandType(argumentTypes.single())),
            )
        replaceCalleeReference(
            buildErrorNamedReference {
                source = callee.source
                name = callee.name
                this.diagnostic = diagnostic
            },
        )
        replaceConeTypeOrNull(ConeErrorType(diagnostic))
        argumentList.arguments.single().dropExponentiationExpectedTypeMismatch()
        return this
    }

    /** 删除幂运算实参上由 expected type 造成的派生 type mismatch。 */
    private fun CfirExpression.dropExponentiationExpectedTypeMismatch() {
        val errorType = coneTypeOrNull as? ConeErrorType ?: return
        val typeMismatch = errorType.diagnostic as? ConeTypeMismatchError ?: return
        replaceConeTypeOrNull(typeMismatch.actualType)
    }

    /** 对齐官方 ChkExpoExprExponent：同一指数通过两个独立的目标类型检查时，幂运算失败。 */
    private fun CfirFunctionCall.hasMultipleExponentiationTargets(
        receiverType: ConeCangJieType,
        argumentTypes: List<ConeCangJieType>,
    ): Boolean {
        val targets = BuiltinPrimitiveOperators.exponentiationArgumentExpectedKinds(receiverType)
        if (targets.size < 2) return false
        val actualKind = BuiltinPrimitiveOperators.primitiveOperandKind(argumentTypes.singleOrNull()) ?: return false
        if (actualKind !in targets) return false
        val trial = exponentiationArgumentTrials[this] ?: return false
        return targets.any { target ->
            if (target == actualKind) return@any false
            val mode = withExpectedType(ConePrimitiveType(target))
            trial
                .resolveType(mode, components, captureLocalDeclarationExpressionContext())
                ?.matchesPrimitiveOperatorExpectedKind(target) == true
        }
    }

    /** 展示消费真实操作数类型；仍待定的类型仅使用统一 ideal 默认化，不根据数值反猜 member owner。 */
    private fun CfirExpression.invalidBinaryOperatorOperandType(type: ConeCangJieType): ConeCangJieType =
        IdealTypeResolver.resolveIfIdeal(type)

    /** 解析 `this(...)` / `super(...)` 构造器委托调用。 */
    private fun transformConstructorDelegationCall(
        functionCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirFunctionCall {
        when (functionCall.calleeReference) {
            is CfirResolvedNamedReference,
            is CfirErrorNamedReference,
            -> {
                // callee 与结果类型已经由同一完成器发布；constructor body 的第二次
                // 遍历不能把已完成的名义结果或真实错误类型改成 Unit。
                return functionCall
            }

            else -> {
                Unit
            }
        }

        functionCall.transformAnnotations(transformer, data)
        resolveAccessTypeArguments(functionCall)

        val containingConstructor = context.containers.lastOrNull() as? CfirConstructor
        val containingClass =
            context.containers
                .dropLast(1)
                .lastOrNull { declaration -> declaration is CfirClassDeclaration } as? CfirClassDeclaration
        val target =
            when (functionCall.origin) {
                CfirFunctionCallOrigin.ConstructorDelegationThis -> containingClass?.constructorDelegationSelfTargetOrNull()

                CfirFunctionCallOrigin.ConstructorDelegationSuper,
                CfirFunctionCallOrigin.ImplicitConstructorDelegationSuper,
                -> containingClass?.directConcreteSuperConstructorTargetOrNull()

                else -> null
            }

        if (
            containingConstructor == null ||
            target == null
        ) {
            components.dataFlowAnalyzer.enterCallArguments(functionCall, functionCall.argumentList.arguments)
            functionCall.replaceArgumentList(
                functionCall.argumentList.transform(transformer, ResolutionMode.ContextIndependent),
            )
            components.dataFlowAnalyzer.exitCallArguments()
            val errorType = functionCall.invalidConstructorDelegationCallType()
            functionCall.replaceConeTypeOrNull(errorType)
            val callee = functionCall.calleeReference
            if (callee is CfirNamedReference &&
                callee !is CfirResolvedNamedReference &&
                callee !is CfirErrorNamedReference
            ) {
                functionCall.replaceCalleeReference(
                    buildErrorNamedReference {
                        source = callee.source ?: functionCall.source
                        name = callee.name
                        diagnostic = errorType.diagnostic
                    },
                )
            }
            return functionCall
        }

        val isConstructorHeaderCall = context.towerDataMode == CfirTowerDataMode.CONSTRUCTOR_HEADER
        if (!isConstructorHeaderCall) {
            components.dataFlowAnalyzer.enterCallArguments(functionCall, functionCall.argumentList.arguments)
            functionCall.replaceArgumentList(
                functionCall.argumentList.transform(transformer, ResolutionMode.ContextDependent),
            )
            components.dataFlowAnalyzer.exitCallArguments()
        } else {
            components.dataFlowAnalyzer.enterCallArguments(functionCall, functionCall.argumentList.arguments)
            context.forDelegatedConstructorCallChildren(containingConstructor, containingClass, components) {
                functionCall.replaceArgumentList(
                    functionCall.argumentList.transform(transformer, ResolutionMode.ContextDependent),
                )
            }
            components.dataFlowAnalyzer.exitCallArguments()
        }

        /*
         * 参数映射与候选诊断必须始终由调用解析器统一产生。非首语句的 delegation
         * 虽然还会由 declaration checker 报告位置非法，但不能因此跳过调用解析，
         * 否则参数数量、无构造器和歧义会退回到 checker 的第二套实现。
         */
        val resolveCall = {
            callResolver.resolveDelegatingConstructorCallAndSelectCandidate(
                functionCall,
                target.declaration,
                target.constructedType,
                ResolutionMode.ContextIndependent,
            )
        }
        val resolvedCall =
            if (isConstructorHeaderCall) {
                context.forDelegatedConstructorCallResolution(resolveCall)
            } else {
                resolveCall()
            }

        components.dataFlowAnalyzer.enterFunctionCall(resolvedCall)
        val result = components.callCompleter.completeCall(resolvedCall, ResolutionMode.ContextIndependent)
        components.dataFlowAnalyzer.exitFunctionCall(result, data.forceFullCompletion)
        // Native GetCallTy 使用应用后的构造器签名。保留正常完成器的成功/错误结果，
        // header 控制流位置不另行改写表达式类型。
        return result
    }

    /**
     * 构造器外部的 `this(...)` / `super(...)` 已由 checker 报告专用诊断。
     * 解析阶段保留一个不再二次上报的错误类型，避免赋值/成员访问继续产生级联误报。
     */
    private fun CfirFunctionCall.invalidConstructorDelegationCallType(): ConeErrorType =
        ConeErrorType(
            ConeUnreportedDuplicateDiagnostic(
                ConeSimpleDiagnostic(
                    "constructor delegation call is outside constructor",
                    DiagnosticKind.SuperNotAllowed,
                ),
            ),
        )

    /**
     * 为 `this(...)` 构造当前声明自身的实例化目标。
     *
     * 自身类型参数仍作为类型实参保留，使同类构造器委托和父类构造器委托经过同一 substitution seam。
     */
    private fun CfirClassDeclaration.constructorDelegationSelfTargetOrNull(): DelegatingConstructorTarget? {
        val classSymbol = symbol as? CfirClassLikeSymbol<*> ?: return null
        val typeArguments =
            typeParameters.map { parameter ->
                ConeTypeParameterTypeImpl(parameter.symbol.toLookupTag())
            }
        return DelegatingConstructorTarget(
            declaration = this,
            constructedType = constructClassLikeType(classSymbol, classSymbol.classId, typeArguments),
        )
    }

    /** 返回 class-like 的第一个直接具体父类型及其声明。 */
    private fun CfirClassDeclaration.directConcreteSuperConstructorTargetOrNull(): DelegatingConstructorTarget? =
        superTypeRefs
            .mapNotNull { superTypeRef -> superTypeRef.toDelegatingConstructorTargetOrNull() }
            .firstOrNull { target -> target.declaration !is CfirInterface }

    /** 从 resolved super typeRef 同时保留完整父类型和对应声明。 */
    private fun CfirTypeRef.toDelegatingConstructorTargetOrNull(): DelegatingConstructorTarget? {
        val constructedType =
            classifyDeclaredSupertype(session)
                .constructorDependencyTypeOrNull()
                ?: return null
        val declaration = constructedType.toResolvedSuperDeclarationOrNull() ?: return null
        return DelegatingConstructorTarget(declaration, constructedType)
    }

    /** 从 cone type 解析对应 class-like 声明。 */
    private fun ConeCangJieType.toResolvedSuperDeclarationOrNull(): CfirClassDeclaration? {
        val expanded = fullyExpandTypeAliasForConstructorDelegation()
        val classId =
            when (expanded) {
                is ConePrimitiveType -> expanded.kind.classId
                is ConeClassLikeType -> expanded.classId
                is ConeStructType -> expanded.classId
                is ConeEnumType -> expanded.classId
                is ConeTypeAliasType -> expanded.classId
                else -> null
            } ?: return null

        return (
            session.cfirProvider.getCfirClassifierByFqName(classId)
                ?: session.symbolProvider.getClassLikeSymbolByClassId(classId)?.cfir
        ) as? CfirClassDeclaration
    }

    /** 为构造器委托目标解析展开 typealias。 */
    private fun ConeCangJieType.fullyExpandTypeAliasForConstructorDelegation(): ConeCangJieType {
        var current = this
        while (current is ConeTypeAliasType && current.expandedType != null) {
            current = current.expandedType ?: break
        }
        return current
    }

    /**
     * mock intrinsic 调用不能退化成普通 unresolved call。
     *
     * 官方编译器会先把这类调用识别成 intrinsic call，再由 test/mock 语义阶段处理。
     * 本地先在 resolve 阶段保留其特殊 owner：
     * 1. 解析类型参数和实参，保证 checker 拿到稳定的目标类型；
     * 2. 不再让普通 call resolver 产出 `UNRESOLVED_REFERENCE` 噪声。
     */
    private fun transformMockIntrinsicCall(
        functionCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirFunctionCall {
        functionCall.transformAnnotations(transformer, data)
        resolveAccessTypeArguments(functionCall)

        components.dataFlowAnalyzer.enterCallArguments(functionCall, functionCall.argumentList.arguments)
        val withResolvedExplicitReceiver =
            transformExplicitReceiverOf(functionCall).also {
                components.dataFlowAnalyzer.exitCallExplicitReceiver()
                it.replaceArgumentList(
                    it.argumentList.transform(transformer, ResolutionMode.ContextDependent),
                )
                components.dataFlowAnalyzer.exitCallArguments()
            }

        if (withResolvedExplicitReceiver.coneTypeOrNull == null) {
            withResolvedExplicitReceiver.replaceConeTypeOrNull(
                withResolvedExplicitReceiver.typeArguments.firstOrNull()?.coneTypeOrNull,
            )
        }

        return withResolvedExplicitReceiver
    }

    /** 在普通调用失败后尝试把值访问改写为隐式 invoke 调用。 */
    private fun tryResolveImplicitInvokeCall(
        originalCalleeReference: CfirReference,
        originalCall: CfirFunctionCall,
        resolvedCall: CfirFunctionCall,
        data: ResolutionMode,
    ): CfirFunctionCall? {
        val originalCallee = originalCalleeReference as? CfirNamedReference ?: return null
        val resolvedCalleeReference = resolvedCall.calleeReference
        val diagnostic = (resolvedCalleeReference as? CfirDiagnosticHolder)?.diagnostic
        val noArgEnumValueInvocation = resolvedCalleeReference.isNoArgEnumValueInvocation()
        val noConstructorDiagnostic = diagnostic === ConeNoConstructorError
        val noArgEnumValueOnValueReceiver =
            diagnostic is ConeInvalidEnumMemberAccessError &&
                callResolver.isNoArgEnumConstructorOnValueReceiver(
                    originalCall.explicitReceiver,
                    originalCallee.name,
                )
        val isVArraySizeCall = originalCall.isVArraySizeCall()
        if (
            originalCall.explicitReceiver != null &&
            !noArgEnumValueInvocation &&
            !noArgEnumValueOnValueReceiver &&
            !isVArraySizeCall
        ) {
            return null
        }

        val shouldPreserveOriginalDiagnostic =
            diagnostic !is ConeUnresolvedNameError &&
                !noArgEnumValueInvocation &&
                !noArgEnumValueOnValueReceiver
        val canTryImplicitInvoke =
            noArgEnumValueInvocation ||
                when (diagnostic) {
                    is ConeUnresolvedNameError -> {
                        true
                    }

                    is ConeInvalidEnumMemberAccessError -> {
                        noArgEnumValueOnValueReceiver
                    }

                    is ConeInapplicableCandidateError -> {
                        !diagnostic.candidate.isFunctionTypeCallableValueCandidate() &&
                            (
                                diagnostic.candidateSymbol is CfirEnumConstructorSymbol ||
                                    diagnostic.candidateSymbol is CfirVariableSymbol<*>
                            )
                    }

                    is ConeConstraintSystemHasContradiction -> {
                        !diagnostic.candidate.isFunctionTypeCallableValueCandidate() &&
                            (
                                diagnostic.candidateSymbol is CfirEnumConstructorSymbol ||
                                    diagnostic.candidateSymbol is CfirVariableSymbol<*>
                            )
                    }

                    is ConeAmbiguityError -> {
                        !diagnostic.applicability.isSuccess &&
                            diagnostic.candidateSymbols.all { it is CfirEnumConstructorSymbol }
                    }

                    ConeNoConstructorError -> {
                        true
                    }

                    else -> {
                        false
                    }
                }
        if (!canTryImplicitInvoke) return null

        if (originalCallee.name == OperatorNameConventions.INVOKE) return null

        val resolvedAccess =
            callResolver.resolveNamedValueAccessAndSelectCandidate(
                qualifiedAccess =
                    buildNamedAccessExpression {
                        source = originalCallee.source?.fakeElement(CjFakeSourceElementKind.ImplicitInvokeCall)
                        calleeReference =
                            buildNamedReference {
                                source = originalCallee.source?.fakeElement(CjFakeSourceElementKind.ImplicitInvokeCall)
                                name = originalCallee.name
                            }
                        explicitReceiver = originalCall.explicitReceiver
                        typeArguments.addAll(originalCall.typeArguments)
                    }.also { access ->
                        context.implicitTypeComputationScope?.registerDerivedElement(originalCall, access)
                    },
                isUsedAsReceiver = true,
                isUsedAsGetClassReceiver = false,
                callSite = originalCall,
                // receiver 的值类型不能被整个 invoke 表达式的期望返回类型约束。
                // `Entry(args)` 先解析为 `Entry`，再以该 enum 值作为 `operator ()` 的 receiver；
                // 外层 expected type 只应参与后面的 invoke call。
                resolutionMode = ResolutionMode.ContextIndependent,
                purpose = NamedValueAccessPurpose.ImplicitInvokeReceiver,
            ) as? CfirQualifiedAccessExpression ?: return null
        // 构造器匹配已有诊断时，只有裸 enum value 访问本身成功，才继续尝试 `operator ()`。
        // 否则保留原构造器参数映射诊断，避免被裸访问的派生错误覆盖。
        if (
            shouldPreserveOriginalDiagnostic &&
            (resolvedAccess.calleeReference as? CfirDiagnosticHolder)?.diagnostic != null
        ) {
            return null
        }

        when (resolvedAccess.calleeReference) {
            is CfirResolvedNamedReference,
            is CfirNamedReferenceWithCandidate,
            -> Unit

            else -> return null
        }
        // `NO_CONSTRUCTOR` 也可能来自普通 class-like 调用。只有真正恢复为无 payload
        // enum 值时，才允许把源码 `Entry(args)` 改写成该值的 `operator ()` 调用。
        if (noConstructorDiagnostic && !resolvedAccess.isNoArgEnumConstructorValueAccess()) return null

        resolvedAccess.materializeResolvedReceiverType()
        resolvedAccess.applyFreshFunctionInvokeShape(originalCall.argumentList.arguments)

        val invokeCall =
            buildFunctionCall {
                source = originalCall.source
                calleeReference =
                    buildNamedReference {
                        source = originalCallee.source
                        name = OperatorNameConventions.INVOKE
                    }
                explicitReceiver = resolvedAccess
                argumentList =
                    buildArgumentList {
                        arguments.addAll(originalCall.argumentList.arguments)
                    }
                origin = originalCall.origin
            }

        context.implicitTypeComputationScope?.registerDerivedElement(originalCall, invokeCall)
        val invokeResult =
            callResolver
                .resolveCallAndSelectCandidate(invokeCall, data)
                .takeUnless { (it.calleeReference as? CfirDiagnosticHolder)?.diagnostic is ConeUnresolvedNameError }

        if (invokeResult != null) return invokeResult

        if (shouldPreserveOriginalDiagnostic) return null

        // 接收者自身已携带错误类型时，调用失败只是既有错误的级联，不再生成 callee 未解析诊断。
        val receiverType = resolvedAccess.coneTypeOrNull
        if (receiverType is ConeErrorType) {
            resolvedCall.replaceConeTypeOrNull(receiverType)
            return resolvedCall
        }

        // 变量已解析但类型上没有 invoke 操作符 → 报告专用诊断
        if (receiverType != null && receiverType !is ConeErrorType) {
            val diagnosticSource =
                if (isVArraySizeCall) {
                    originalCall.explicitReceiver?.source ?: originalCallee.source
                } else if (noArgEnumValueOnValueReceiver) {
                    // 运行时 enum 值上的非法 constructor 成员只突出 selector；
                    // 类型限定的 `Enum.Entry(args)` 仍突出完整 enum value 表达式。
                    originalCallee.source
                } else {
                    originalCallee.source.enumValueAccessSource(originalCall.explicitReceiver?.source)
                }
            // 隐式 invoke 失败后，原调用仍然是一个有确定 receiver 类型的错误表达式。
            // 必须把该类型写回调用节点，才能让外层 operator/调用把它作为错误级联处理；
            // 否则后续函数类型 tower 会对未完成的 CfirFunctionCall 读取 resolvedType，
            // 将一个可恢复的语义错误升级为 CFIR phase-ordering 异常。
            resolvedCall.replaceConeTypeOrNull(receiverType)
            resolvedCall.replaceCalleeReference(
                buildErrorNamedReference {
                    source = diagnosticSource
                    name = originalCallee.name
                    this.diagnostic = ConeNoMatchingInvokeOperatorError(originalCallee.name, receiverType)
                },
            )
            return resolvedCall
        }

        return null
    }

    /** 函数类型调用已经拥有自己的参数映射语义，不能被 operator-invoke 恢复覆盖。 */
    private fun AbstractCallCandidate<*>.isFunctionTypeCallableValueCandidate(): Boolean =
        (this as? Candidate)?.isFunctionTypeCallableValueCall == true

    /** 判断 named-value 恢复是否已解析为可作为运行值使用的无 payload enum entry。 */
    private fun CfirQualifiedAccessExpression.isNoArgEnumConstructorValueAccess(): Boolean {
        val symbol =
            when (val reference = calleeReference) {
                is CfirResolvedNamedReference -> reference.resolvedSymbol
                is CfirNamedReferenceWithCandidateBase -> reference.candidateSymbol
                else -> null
            }
        return symbol
            ?.takeIf { it.isBound }
            ?.cfir
            .let { it as? CfirEnumConstructor }
            ?.valueParameters
            ?.isEmpty() == true
    }

    /**
     * 无上下文 lambda 参数被直接调用时，把 fresh 参数类型变量约束为函数类型。
     *
     * `g(0)` 这类形态没有显式 receiver，普通函数类型 tower level只有在 `g` 已经是
     * 函数类型时才会生效。官方 `SynLamExpr` 会把该调用语法作为输入约束，这里在
     * 隐式 invoke 改写前补齐 `(argTypes...) -> R` 形状，让后续统一走 function-type invoke。
     */
    private fun CfirQualifiedAccessExpression.applyFreshFunctionInvokeShape(arguments: List<CfirExpression>): ConeFunctionType? {
        val receiverType = coneTypeOrNull ?: variableTypeFromResolvedReferenceOrNull() ?: return null
        if (coneTypeOrNull == null) {
            replaceConeTypeOrNull(receiverType)
        }
        val receiverVariableType = receiverType as? ConeTypeVariableType ?: return null
        if (receiverVariableType.typeConstructor.originalTypeParameter != null) return null
        val pclaSession = components.context.inferenceSession as? CfirPCLAInferenceSession ?: return null

        val parameterTypes =
            arguments.mapIndexed { index, argument ->
                argument.coneTypeOrNull
                    ?.let(IdealTypeResolver::resolveIfIdeal)
                    ?: context
                        .createInferenceVariable(
                            this,
                            CfirInferenceVariableRole.INVOKE_PARAMETER,
                            index,
                        ) { ConeTypeVariableForLambdaParameterType("InvokeParameter$index") }
                        .also(pclaSession::registerInferenceVariable)
                        .defaultType
            }
        val returnVariable =
            context
                .createInferenceVariable(
                    this,
                    CfirInferenceVariableRole.INVOKE_RETURN,
                ) { ConeTypeVariableForPostponedAtom("InvokeReturn") }
                .also(pclaSession::registerInferenceVariable)
        val functionType =
            ConeFunctionType(
                parameterTypes = parameterTypes,
                returnType = returnVariable.defaultType,
            )
        pclaSession.addSubtypeConstraintIfCompatible(receiverVariableType, functionType, this)
        replaceConeTypeOrNull(functionType)
        return functionType
    }

    /**
     * 从已解析的变量引用中恢复声明侧类型。
     *
     * 隐式 invoke 的 receiver 不只可能是 lambda 参数，也可能来自局部字段或模式绑定；
     * 它们统一由 [CfirVariableSymbol] 承载，必须走同一声明类型恢复路径。
     */
    private fun CfirQualifiedAccessExpression.variableTypeFromResolvedReferenceOrNull(): ConeCangJieType? {
        val symbol =
            when (val reference = calleeReference) {
                is CfirResolvedNamedReference -> reference.resolvedSymbol
                is CfirNamedReferenceWithCandidate -> reference.candidateSymbol
                else -> null
            } as? CfirVariableSymbol<*> ?: return null
        return symbol.cfir.returnTypeRef.coneTypeOrNull
    }

    /** 判断调用是否是 VArray 的 size 访问。 */
    private fun CfirFunctionCall.isVArraySizeCall(): Boolean {
        val callee = calleeReference as? CfirNamedReference ?: return false
        if (callee.name.asString() != "size") return false
        return explicitReceiver?.coneTypeOrNull?.fullyExpandedType(session) is ConeVArrayType
    }

    /** 构造 enum value 访问诊断使用的合成 source。 */
    private fun CjSourceElement?.enumValueAccessSource(explicitReceiverSource: CjSourceElement?): CjSourceElement? {
        if (this == null || explicitReceiverSource == null) return this
        return realElement().fakeElement(
            CjFakeSourceElementKind.ReferenceInAtomicQualifiedAccess,
            CjSourceElementOffsetStrategy.Custom.Delegated(
                startOffsetAnchor = explicitReceiverSource,
                endOffsetAnchor = this,
            ),
        )
    }

    /**
     * 仓颉无参 enum constructor 是 enum 值，不是可调用声明。
     *
     * 无论括号内是否有实参，`Enum.Entry(...)` 都必须先把 `Entry` 解析为值，再统一查找
     * `operator ()`。成功候选也必须参与该分类：零实参调用会让普通 constructor 参数映射
     * 成功，若只检查错误诊断就会把 `Enum.Entry()` 错当成合法构造调用。
     */
    private fun CfirReference.isNoArgEnumValueInvocation(): Boolean {
        /** 判断候选是否绑定到无参 enum constructor。 */
        fun AbstractCandidate.isNoArgEnumConstructorCandidate(): Boolean {
            val enumConstructor = symbol.takeIf { it.isBound }?.cfir as? CfirEnumConstructor ?: return false
            return enumConstructor.valueParameters.isEmpty()
        }

        if (this is CfirNamedReferenceWithCandidate && candidate.isNoArgEnumConstructorCandidate()) return true

        return when (val diagnostic = (this as? CfirDiagnosticHolder)?.diagnostic) {
            is ConeInapplicableCandidateError -> {
                diagnostic.candidate.isNoArgEnumConstructorCandidate()
            }

            is ConeConstraintSystemHasContradiction -> {
                diagnostic.candidate.isNoArgEnumConstructorCandidate()
            }

            is ConeAmbiguityError -> {
                !diagnostic.applicability.isSuccess &&
                    diagnostic.candidates.all { it.isNoArgEnumConstructorCandidate() }
            }

            else -> {
                false
            }
        }
    }

    /** 从函数调用的 callee 写回结果类型。 */
    private fun storeTypeFromCallee(functionCall: CfirFunctionCall) {
        storeTypeFromCallee(functionCall as CfirQualifiedAccessExpression)
    }

    /** 从限定访问的 callee 写回结果类型。 */
    internal fun storeTypeFromCallee(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        @Suppress("UNUSED_PARAMETER") isLhsOfAssignment: Boolean = false,
    ) {
        qualifiedAccessExpression.replaceConeTypeOrNull(components.typeFromCallee(qualifiedAccessExpression))
    }

    /** 解析限定访问或调用的显式 receiver。 */
    fun <Q : CfirQualifiedAccessExpression> transformExplicitReceiverOf(
        qualifiedAccessExpression: Q,
        receiverResolutionMode: ResolutionMode? = null,
    ): Q {
        if (qualifiedAccessExpression.explicitReceiver == null) return qualifiedAccessExpression
        val effectiveReceiverResolutionMode =
            receiverResolutionMode
                ?: qualifiedAccessExpression.explicitReceiverResolutionMode()
        qualifiedAccessExpression.transformExplicitReceiver(
            transformer,
            effectiveReceiverResolutionMode,
        )
        qualifiedAccessExpression.explicitReceiver?.materializeResolvedReceiverType()
        return qualifiedAccessExpression
    }

    /**
     * 函数类型 `invoke` 的接收者可以是另一个仍待外层实参约束的调用。
     *
     * 这类 receiver 若按独立 `ReceiverResolution` 强制完成，会提前把只出现在
     * 返回函数类型中的泛型变量报告为无法推断；实际语义需要由外层 `invoke`
     * 的实参继续约束它们。
     */
    private fun CfirQualifiedAccessExpression.explicitReceiverResolutionMode(): ResolutionMode {
        val callee = calleeReference as? CfirNamedReference ?: return ResolutionMode.ReceiverResolution
        if (explicitReceiver?.let(callResolver::isContextDependentBareEnumConstructorReceiverCandidate) == true) {
            return ResolutionMode.ContextDependent
        }
        if (callee.name != OperatorNameConventions.INVOKE) return ResolutionMode.ReceiverResolution
        return if (explicitReceiver?.requiresOuterInvokeConstraints() == true) {
            ResolutionMode.ContextDependent
        } else {
            ResolutionMode.ReceiverResolution
        }
    }

    /**
     * 判断函数类型 `invoke` 的接收者调用是否确实需要由外层实参继续固定返回类型。
     *
     * 首次解析时尚无候选，先保留一轮外层约束入口；候选形成后，仅返回类型仍含本候选
     * 系统未固定变量的调用继续延迟。无论哪一轮，receiver 调用都会立即暴露当前结构化结果类型。
     */
    private fun CfirExpression.requiresOuterInvokeConstraints(): Boolean =
        when (this) {
            is CfirFunctionCall -> {
                val candidate = (calleeReference as? CfirNamedReferenceWithCandidate)?.candidate
                if (candidate == null) {
                    // 首次进入 nested invoke 时尚未收集内层候选，必须先保留外层约束入口。
                    coneTypeOrNull == null
                } else {
                    val notFixedTypeVariables = candidate.system.currentStorage().notFixedTypeVariables
                    notFixedTypeVariables.isNotEmpty() &&
                        candidate.substitutedReturnTypeFromCalculator().contains { type ->
                            type is ConeTypeVariableType && type.typeConstructor in notFixedTypeVariables
                        }
                }
            }

            is CfirWrappedExpression -> {
                expression.requiresOuterInvokeConstraints()
            }

            else -> {
                false
            }
        }

    /**
     * 把 receiver 调用当前已经确定的候选结果类型暴露给外层 tower。
     *
     * PSI 操作符 lowering 会把已解析调用直接复用为下一个 operator call 的 dispatch receiver；
     * 即使失败候选未进入 completion writer，receiver 转换契约也必须在返回前写入候选初始类型。
     * Context-dependent 调用仍保留 fresh variables 和约束系统供外层 `invoke` 继续求解。
     */
    private fun CfirExpression.materializeResolvedReceiverType() {
        when (this) {
            is CfirQualifiedAccessExpression -> {
                if (coneTypeOrNull != null) return
                when (val ref = calleeReference) {
                    is CfirNamedReferenceWithCandidate -> {
                        replaceConeTypeOrNull(components.initialTypeOfCandidate(ref.candidate))
                    }

                    is CfirResolvedNamedReference,
                    is CfirErrorNamedReference,
                    is CfirThisReference,
                    -> {
                        storeTypeFromCallee(this)
                    }

                    else -> {
                        Unit
                    }
                }
            }

            is CfirWrappedExpression -> {
                expression.materializeResolvedReceiverType()
                if (coneTypeOrNull == null) {
                    replaceConeTypeOrNull(expression.coneTypeOrNull)
                }
            }
        }
    }

    /** 执行命名值访问解析并选择候选。 */
    protected open fun resolveQualifiedAccessAndSelectCandidate(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        isUsedAsReceiver: Boolean,
        isUsedAsGetClassReceiver: Boolean,
        callSite: CfirElement,
        data: ResolutionMode,
    ): CfirExpression =
        callResolver.resolveNamedValueAccessAndSelectCandidate(
            qualifiedAccess = qualifiedAccessExpression,
            isUsedAsReceiver = isUsedAsReceiver,
            isUsedAsGetClassReceiver = isUsedAsGetClassReceiver,
            callSite = callSite,
            resolutionMode = data,
        )

    /** 函数调用解析模式。 */
    internal enum class CallResolutionMode {
        /** 普通调用解析模式。 */
        REGULAR,

        /**
         * For PROVIDE_DELEGATE we skip transforming explicit receiver of the call since it's already been resolved
         * at [CfirDeclarationsResolveTransformer.transformPropertyAccessorsWithDelegate]
         */
        PROVIDE_DELEGATE,

        /**
         * When we're resolving an operator like `a += b` we try to resolve it with different options of desugaring like
         * `a = a.plus(b)` and `a.plusAssign(b)` until find something that looks successful.
         * But at this stage, we skip transformation of receiver, arguments and skip completion in any form.
         */
        OPTION_FOR_AUGMENTED_ASSIGNMENT,
    }

    // ── Block ─────────────────────────────────────────────────────────────────

    /**
     * 解析 `unsafe` 块表达式。
     *
     * `unsafe` 只放开非安全操作，不改变结果类型：表达式类型即块体类型。官方探针
     * `let v: Int64 = unsafe { this }` 报告 `found 'This'`，即 `This` 视图也原样穿过。
     * 若 block 内已经存在错误，则将其作为未上报重复诊断传播到 `unsafe` 结果，避免
     * 外层组合表达式把 block 中的原始错误误判成新的操作符错误。
     */
    override fun transformUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: ResolutionMode,
    ): CfirExpression {
        components.dataFlowAnalyzer.enterUnsafeExpression(unsafeExpression)
        unsafeExpression.transformBody(transformer, data)
        val bodyType = unsafeExpression.body.coneTypeOrNull
        unsafeExpression.replaceConeTypeOrNull(
            unsafeExpression.body.firstErrorTypeOrNull(session)?.propagatedErrorTypeOrNull() ?: bodyType,
        )
        components.dataFlowAnalyzer.exitUnsafeExpression(unsafeExpression)
        return unsafeExpression
    }

    /**
     * 解析块表达式并把块类型同步为尾表达式类型。
     *
     * 非尾语句独立解析，尾语句继承外层 expected type；这保证 `if`、`try`、`match`
     * 等把块作为结果表达式的结构能够把上下文类型继续下推到真正产生值的位置。
     */
    override fun transformBlock(
        block: CfirBlock,
        data: ResolutionMode,
    ): CfirExpression {
        components.dataFlowAnalyzer.enterBlock(block)
        val statements =
            block.statements as? MutableList<CfirStatement>
                ?: error("CfirBlock statements must be mutable during body resolve")
        val lastIndex = statements.lastIndex

        /**
         * 对齐 Kotlin `FirExpressionsResolveTransformer.transformBlockInCurrentScope`：
         * - 非尾语句独立解析，并按官方 DiscardedHelper 标记其结果被丢弃；
         * - 尾语句继承外层 `ResolutionMode`；
         * - 若外层带 expected type，则显式标记 `lastStatementInBlock`。
         *
         * 这样 try/catch/if/match 等通过 block 承载结果值的路径，才能把 expected
         * type 准确传到尾表达式，而不是被 block 这一层截断。
         */
        for (index in statements.indices) {
            ProgressManager.checkCanceled()
            statements[index] = transformStatementInBlock(statements[index], index == lastIndex, data)
        }
        block.transformOtherChildren(transformer, data)
        block.writeResultType(session)
        recordAssignmentRhsTypeMismatchIfNeeded(block, block.resultType)
        components.dataFlowAnalyzer.exitBlock(block)
        return block
    }

    /**
     * 普通与 partial body 共用同一语句消费边界：非尾值丢弃，只有真实尾语句继承 expected type。
     * 语句定型及 PCLA 队列提交不可在 LL 的局部路径中遗漏。
     */
    protected fun transformStatementInBlock(
        statement: CfirStatement,
        isLast: Boolean,
        data: ResolutionMode,
    ): CfirStatement {
        val statementMode =
            when {
                !isLast || data.isValueDiscarded -> ResolutionMode.ContextIndependent.ForDiscardedValue
                data is ResolutionMode.WithExpectedType -> data.copy(lastStatementInBlock = true)
                else -> data
            }
        val transformed = statement.transform<CfirStatement, ResolutionMode>(transformer, statementMode)
        // 与 K2 block 的最后语句模式相同：operator 待目标尾值仍属于外层完成域。
        // 提前默认化 literal 会为 select 添加伪 proper Int64 约束；真正完整消费和非尾语句照常定型。
        val function = context.containers.lastOrNull { it is CfirFunction }
        val pendingLambdaResult =
            isLast && !statementMode.forceFullCompletion &&
                function?.symbol in context.anonymousFunctionsAnalyzedInDependentContext
        if (!pendingLambdaResult && (!statementMode.isOperatorOperandInference || statementMode.forceFullCompletion)) {
            (transformed as? CfirExpression)?.replaceIdealTypeInPlace()
        }
        components.context.inferenceSession.onStatementResolved(transformed)
        return transformed
    }

    // ── Match ─────────────────────────────────────────────────────────────────

    /**
     * 解析 `match` 表达式的 subject、分支模式、guard 与分支体。
     *
     * subject 错误会以未上报重复诊断形式传播到整个表达式；正常路径中分支体会接收
     * 外层 expected type，随后计算穷尽性和分支结果 Join 类型。
     */
    override fun transformMatchExpression(
        matchExpression: CfirMatchExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (matchExpression.calleeReference is org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference &&
            matchExpression.coneTypeOrNull != null
        ) {
            return matchExpression
        }
        if (data.isValueDiscarded) matchExpression.branches.forEach { it.body.unitifyDiscardedBranch() }
        components.dataFlowAnalyzer.enterMatchExpression(matchExpression)
        matchExpression.subject?.resolveIndependently()
        val subjectType =
            matchExpression.subject
                ?.coneTypeOrNull
                ?.fullyExpandedType(session)
                ?.let { IdealTypeResolver.replaceIdealTypes(it) }
                ?: matchExpression.subject?.lambdaPrimitiveOperandTypeOrNull()
        // Syn/ChkMatchExpr 都先完成 selector 默认化，pattern 不得反向把其中的 ideal 改成其它 primitive。
        if (subjectType != null) matchExpression.subject?.replaceConeTypeOrNull(subjectType)
        val subjectErrorType = subjectType as? ConeErrorType
        if (matchExpression.subject != null && subjectErrorType != null) {
            val branchError = ConeErrorType(ConeUnreportedDuplicateDiagnostic(subjectErrorType.diagnostic))
            // 官方在 selector 失败后跳过 case 检查；仍给真实绑定发布可查询的错误类型。
            for (branch in matchExpression.branches) {
                branch.pattern.completeBindingsAfterSelectorFailure(subjectErrorType)
            }
            matchExpression.replaceExhaustiveness(CfirMatchExhaustivenessStatus.Unknown)
            matchExpression.replaceConeTypeOrNull(branchError)
            components.dataFlowAnalyzer.exitMatchExpression(
                matchExpression,
                syntheticElseDecision = components.dataFlowAnalyzer.matchSyntheticElseDecision(matchExpression),
                callCompleted = data.forceFullCompletion,
            )
            return matchExpression
        }

        val branchResolutionMode = controlFlowBranchResolutionMode(data)
        val patternSubjectType = inferOptionSubjectTypeFromFreshSelector(matchExpression, subjectType) ?: subjectType
        val branchTypes =
            matchExpression.branches.map { branch ->
                resolveBranch(branch, patternSubjectType, branchResolutionMode, matchExpression)
            }

        matchExpression.replaceExhaustiveness(
            if (branchTypes.any { it is ConeErrorType && !it.isPostponedInference }) {
                CfirMatchExhaustivenessStatus.Unknown
            } else {
                resolveMatchExhaustiveness(matchExpression)
            },
        )
        if (matchExpression.branches.isEmpty()) {
            matchExpression.replaceConeTypeOrNull(builtinTypes.unitType)
        } else {
            // 与 Kotlin when 相同：原 match 是 select carrier；实际分支和子调用交给普通 completion。
            components.syntheticCallGenerator.generateCalleeForMatchExpression(
                matchExpression,
                transformer.resolutionContext,
                data,
            )
            components.callCompleter.completeCall(
                matchExpression,
                if (matchExpression.exhaustiveness is CfirMatchExhaustivenessStatus.NonExhaustive) {
                    ResolutionMode.ContextIndependent
                } else {
                    data
                },
            )
        }
        recordAssignmentRhsTypeMismatchIfNeeded(matchExpression, matchExpression.coneTypeOrNull)
        components.dataFlowAnalyzer.exitMatchExpression(
            matchExpression,
            syntheticElseDecision = components.dataFlowAnalyzer.matchSyntheticElseDecision(matchExpression),
            callCompleted = data.forceFullCompletion,
        )
        return matchExpression
    }

    /**
     * BODY_RESOLVE 阶段将 shared semantics 的穷尽性结论正式回写到 tree。
     *
     * 若 shared analyzer 暂时无法给出稳定结论，则保持 `Unknown`，
     * 让 CFG 走“保守地补 synthetic else”而不是把内部分析失败固化成 tree-level Error。
     */
    internal fun resolveMatchExhaustiveness(matchExpression: CfirMatchExpression): CfirMatchExhaustivenessStatus {
        // 尚未固定的 selector 只提供模式投影约束；最终穷尽性由同一 match 的完成入口发布。
        if (matchExpression.subject?.coneTypeOrNull?.contains { it is ConeTypeVariableType || it is ConeStubType } == true) {
            return CfirMatchExhaustivenessStatus.Unknown
        }
        return when (val result = ExhaustivenessAnalyzer.checkMatch(matchExpression, session)) {
            ExhaustivenessResult.Exhaustive -> {
                CfirMatchExhaustivenessStatus.Exhaustive(
                    source = CfirMatchExhaustivenessStatus.Source.BodyResolve,
                )
            }

            is ExhaustivenessResult.NonExhaustive -> {
                CfirMatchExhaustivenessStatus.NonExhaustive(
                    missingCaseTexts = result.getMissingPatternTexts(),
                    source = CfirMatchExhaustivenessStatus.Source.BodyResolve,
                )
            }

            is ExhaustivenessResult.Error,
            ExhaustivenessResult.Skipped,
            -> {
                CfirMatchExhaustivenessStatus.Unknown
            }
        }
    }

    /**
     * 在 PCLA 中，`match (x) { case Some(v) => ... }` 的 selector 可能仍是无上下文
     * lambda 参数 placeholder。标准库 `Some`/`None` 模式本身要求 selector 为
     * `Option<T>`，因此这里先创建共享的 `T` 并把 `x <: Option<T>` 注入当前
     * common system，再让普通模式绑定路径把 `T` 传给 payload binding。
     */
    private fun inferOptionSubjectTypeFromFreshSelector(
        matchExpression: CfirMatchExpression,
        subjectType: ConeCangJieType?,
    ): ConeCangJieType? {
        if (subjectType == null || subjectType.freshLambdaTypeVariableConstructorOrNull() == null) return null
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return null
        if (matchExpression.branches.none { branch -> branch.pattern.containsStdlibOptionPatternShape() }) return null

        val elementVariable =
            context.createInferenceVariable(matchExpression, CfirInferenceVariableRole.OPTION_PATTERN_ELEMENT) {
                ConeTypeVariableForLambdaParameterType("OptionPatternElement${optionPatternElementTypeVariableIndex++}")
            }
        components.context.inferenceSession.registerInferenceVariable(elementVariable)
        val optionType =
            constructNamedType(
                classId = StdlibClassIds.Option,
                typeArguments = listOf(elementVariable.defaultType),
            )
        components.context.inferenceSession.addSubtypeConstraintIfCompatible(subjectType, optionType, matchExpression)
        return optionType
    }

    /** 判断模式语法是否包含标准库 `Option` 构造器形态。 */
    private fun CfirPattern.containsStdlibOptionPatternShape(): Boolean =
        when (this) {
            is CfirEnumPattern -> {
                isStdlibOptionPatternShape() ||
                    arguments.any { argument -> argument.containsStdlibOptionPatternShape() }
            }

            is CfirVarOrEnumPattern -> {
                name == optionNoneConstructorName
            }

            is CfirBindingPattern -> {
                nestedPattern?.containsStdlibOptionPatternShape() == true
            }

            is CfirTuplePattern -> {
                elements.any { element -> element.containsStdlibOptionPatternShape() }
            }

            is CfirOrPattern -> {
                alternatives.any { alternative -> alternative.containsStdlibOptionPatternShape() }
            }

            else -> {
                false
            }
        }

    /** `Some(payload)` / `None` 在语法层对应标准库 Option 模式构造器。 */
    private fun CfirEnumPattern.isStdlibOptionPatternShape(): Boolean {
        val name = constructorNameOrNull() ?: return false
        return when (name) {
            optionSomeConstructorName -> arguments.size == 1
            optionNoneConstructorName -> arguments.isEmpty()
            else -> false
        }
    }

    /**
     * 在独立局部作用域中解析单个 `match` 分支。
     *
     * 分支解析包括延迟模式判定、模式绑定类型写回、绑定符号注册、guard 解析和分支体解析；
     * 返回值是分支体的最终类型，用于外层 `match` 结果类型合成。
     */
    private fun resolveBranch(
        branch: CfirMatchBranch,
        subjectType: ConeCangJieType?,
        bodyResolutionMode: ResolutionMode,
        optionInferenceOwner: CfirMatchExpression,
    ): ConeCangJieType =
        withNewLocalScope {
            components.dataFlowAnalyzer.enterMatchBranchCondition(branch)
            resolvePatternValueExpressions(branch.pattern, subjectType)
            branch.replacePattern(
                resolveDeferredMatchPattern(branch.pattern, subjectType, BareNamePatternPosition.MATCHING),
            )
            val patternError = resolvePatternBindingTypes(branch.pattern, subjectType, specificTypeResolverTransformer)
            transformer.declarationsTransformer.resolvePatternBindingStatuses(branch.pattern, ResolutionMode.ContextIndependent)
            val adoptedElement = patternError ?: subjectType?.optionElementType?.fullyExpandedType(session)
            if (adoptedElement != null) {
                context.consumeInferenceType(optionInferenceOwner, CfirInferenceVariableRole.OPTION_PATTERN_ELEMENT, adoptedElement)
            }
            val bindingError = registerScopedPatternBindings(branch.pattern, CfirPatternBindingScope(branch.body), subjectType)

            components.dataFlowAnalyzer.exitMatchBranchCondition(branch) {
                branch.transformGuard(transformer, withExpectedType(builtinTypes.boolType))
            }
            // 模式绑定和直接分支体属于同一作用域，嵌套 block 再自行引入新作用域。
            transformBlock(branch.body, bodyResolutionMode)
            components.dataFlowAnalyzer.exitMatchBranchResult(branch)

            val bodyType =
                patternError ?: bindingError ?: matchGuardErrorType(branch.guard)
                    ?: branch.body.coneTypeOrNull ?: builtinTypes.unitType
            branch.replaceConeTypeOrNull(bodyType)
            bodyType
        }

    /**
     * guard 失败使整个 case 无效，但保留 guard 的实际类型供独立 checker 精确报告。
     * 尚未固定的推断变量由 expected Bool 约束继续完成，不提前定性为类型错误。
     */
    private fun matchGuardErrorType(guard: CfirExpression?): ConeErrorType? {
        val type = guard?.coneTypeOrNull ?: return null
        type.propagatedErrorTypeOrNull()?.let { return it }
        if (type.contains { it is ConeTypeVariableType }) return null
        if (AbstractTypeChecker.isSubtypeOf(session.typeContext, type, builtinTypes.boolType) == true) return null
        return ConeErrorType(ConeUnreportedDuplicateDiagnostic(ConeSimpleDiagnostic("Match guard does not have Bool type")))
    }

    /** 裸名字模式（[CfirVarOrEnumPattern]）所处的语法位置，决定它如何消解。 */
    private enum class BareNamePatternPosition {
        /**
         * `match` 分支与 `let` 条件：名字是可见 enum constructor 时为 enum pattern，否则为绑定变量
         * （官方 `ChkVarOrEnumPattern`）。
         */
        MATCHING,

        /**
         * 声明位置（`for-in` 的循环变量模式）：名字永远是绑定变量，嵌套在 tuple / enum 模式内的
         * 裸名字同样如此，与是否存在同名 enum constructor 无关。
         *
         * 官方在语法分析阶段就以 `inDecl` 直接产出 `VarPattern`
         * （`external/cangjie_compiler/src/Parse/ParseAtom.cpp` 的 `ParseForInExpr`、
         * `ParsePattern.cpp` 的 `ParseTypePatternOrVarOrEnumPattern`）；本项目的语法树在该位置
         * 仍保留延迟节点，由 resolver 在这里完成同一判定。`let` / `var` 声明的模式在语法分析阶段
         * 已经是绑定模式，不会带着延迟节点到达这里。
         */
        DECLARATION,
    }

    /**
     * 对齐官方 `VarOrEnumPattern` 的延迟决议：
     * 先保留裸名字歧义，进入 body resolve 后再按 [position] 与当前作用域中是否可见 enum constructor
     * 决定它究竟是 enum pattern 还是 binding pattern。[position] 沿模式结构原样传给全部子模式。
     */

    /** completion 在保存的 tower 上下文中复用正式模式决议，保持 constructor 与 binder 的语义身份。 */
    internal fun completePatternBindingProjection(
        owner: CfirPatternTreeOwner,
        expectedType: ConeCangJieType,
    ) {
        val pattern = owner.patternTreeRoot() as? CfirPattern ?: return
        val position =
            if (owner is CfirForInExpression || owner is CfirPatternVariable) {
                BareNamePatternPosition.DECLARATION
            } else {
                BareNamePatternPosition.MATCHING
            }
        val resolvedPattern = resolveDeferredMatchPattern(pattern, expectedType, position)
        owner.replacePatternTreeRoot(resolvedPattern)
        resolvePatternBindingTypes(resolvedPattern, expectedType, specificTypeResolverTransformer)
    }

    private fun resolveDeferredMatchPattern(
        pattern: CfirPattern,
        expectedType: ConeCangJieType?,
        position: BareNamePatternPosition,
    ): CfirPattern {
        return when (pattern) {
            is CfirVarOrEnumPattern -> {
                resolveVarOrEnumPattern(pattern, expectedType, position)
            }

            is CfirBindingPattern -> {
                val nestedPattern = pattern.nestedPattern ?: return pattern
                val nestedExpectedType = (pattern.typeRef as? CfirResolvedTypeRef)?.coneType ?: expectedType
                val resolvedNestedPattern = resolveDeferredMatchPattern(nestedPattern, nestedExpectedType, position)
                if (resolvedNestedPattern !== nestedPattern) pattern.replaceNestedPattern(resolvedNestedPattern)
                pattern
            }

            is CfirTuplePattern -> {
                val tupleType = expectedType as? ConeTupleType
                val resolvedElements =
                    pattern.elements.mapIndexed { index, element ->
                        resolveDeferredMatchPattern(element, tupleType?.elementTypes?.getOrNull(index), position)
                    }
                if (resolvedElements.zip(pattern.elements).any { (resolved, original) -> resolved !== original }) {
                    pattern.replaceElements(resolvedElements)
                }
                pattern
            }

            is CfirEnumPattern -> {
                val resolvedReference = resolveEnumPatternConstructorReference(pattern, expectedType)
                val access =
                    when (val constructor = pattern.constructor) {
                        is CfirQualifiedAccessExpression -> constructor
                        is CfirCallExpression -> constructor.base as? CfirQualifiedAccessExpression
                        else -> null
                    }
                if (resolvedReference != null && access != null) {
                    if (access.calleeReference !== resolvedReference) access.replaceCalleeReference(resolvedReference)
                    if (access.coneTypeOrNull == null &&
                        (resolvedReference is CfirResolvedNamedReference || resolvedReference is CfirErrorNamedReference)
                    ) {
                        storeTypeFromCallee(access)
                    }
                    if (expectedType != null && pattern.ownerQualifierMatchesSubject(expectedType, session)) {
                        access.specializeEnumPatternConstructorType(expectedType)
                    }
                }
                val argumentTypes = resolveEnumArgumentTypesForDeferredPattern(pattern, expectedType)
                val resolvedArguments =
                    pattern.arguments.mapIndexed { index, argument ->
                        resolveDeferredMatchPattern(argument, argumentTypes.getOrNull(index), position)
                    }
                if (resolvedArguments.zip(pattern.arguments).any { (resolved, original) -> resolved !== original }) {
                    pattern.replaceArguments(resolvedArguments)
                }
                pattern
            }

            is CfirOrPattern -> {
                val resolvedAlternatives =
                    pattern.alternatives.map { alternative ->
                        resolveDeferredMatchPattern(alternative, expectedType, position)
                    }
                if (resolvedAlternatives.zip(pattern.alternatives).any { (resolved, original) -> resolved !== original }) {
                    pattern.replaceAlternatives(resolvedAlternatives)
                }
                pattern
            }

            else -> {
                pattern
            }
        }
    }

    /**
     * 将裸名字模式解析为 enum 构造模式或绑定模式。
     *
     * 声明位置（[BareNamePatternPosition.DECLARATION]）的裸名字永远是绑定变量；匹配位置按
     * [bareNameEnumConstructorReferenceOrNull] 判定名字是否是 enum constructor。
     */
    private fun resolveVarOrEnumPattern(
        pattern: CfirVarOrEnumPattern,
        expectedType: ConeCangJieType?,
        position: BareNamePatternPosition,
    ): CfirPattern {
        val enumConstructorReference =
            when (position) {
                BareNamePatternPosition.DECLARATION -> null
                BareNamePatternPosition.MATCHING -> bareNameEnumConstructorReferenceOrNull(pattern, expectedType)
            }
        if (enumConstructorReference == null) {
            return buildBindingPattern {
                source = pattern.source
                name = pattern.name
                bindingVariable = pattern.bindingVariable
            }
        }
        return buildEnumPattern {
            source = pattern.source
            constructor =
                buildNamedAccessExpression {
                    source = pattern.source
                    calleeReference = enumConstructorReference
                }.also { access ->
                    storeTypeFromCallee(access)
                    access.specializeEnumPatternConstructorType(expectedType)
                }
        }
    }

    /** 用已确认的 selector 类型定型真实的模式构造器，保留其导航符号。 */
    private fun CfirQualifiedAccessExpression.specializeEnumPatternConstructorType(expectedType: ConeCangJieType?) {
        val constructor = (calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol as? CfirEnumConstructorSymbol ?: return
        val subject = patternSubjectEnumOrNull(expectedType) ?: return
        if (subject.declaration.declarations.any { it is CfirEnumConstructor && it.symbol === constructor }) {
            replaceConeTypeOrNull(subject.type)
        }
    }

    /**
     * 匹配位置的裸名字作为 enum pattern 时的 constructor 引用；名字不是 enum constructor 时返回 null，
     * 由调用方按绑定变量处理。
     *
     * 对齐官方 `ChkVarOrEnumPattern`（`external/cangjie_compiler/src/Sema/TypeCheckPattern.cpp`），分两步：
     *
     * 1. **分类**——名字是否是一个 enum constructor。subject enum 自身的无载荷构造器直接命中；
     *    否则询问当前作用域里有没有同名 enum constructor
     *    （[CfirCallResolver.collectEnumConstructorsForBareNamePattern]，对应官方
     *    `ASTContext::IsEnumConstructor`）。分类只看「有没有」：同名局部变量或形参不遮蔽它，
     *    多个 enum 声明同名构造器、或同一 enum 按 payload 个数重载也不改变结论。
     * 2. **定位**——一旦判定为 enum pattern，构造器目标只在 subject enum 声明内查找
     *    （官方 `FindEnumPatternTarget` → `FieldLookup`，见 [enumPatternTargetReference]）。
     *    作用域里可见的同名构造器只参与分类，不能充当目标：`match (e: E) { case X => ... }`
     *    中 `X` 若是另一个 enum 的构造器，官方报 `sema_undeclared_identifier`，
     *    不能悄悄绑定到那个 enum 而把诊断吞掉。
     *
     * subject 不是 enum（或类型尚未确定）时没有可供定位的 enum 声明，引用落到作用域里的同名
     * 构造器上以保持可导航；「enum pattern 与 subject 类型不匹配」由 pattern legality checker
     * 报告 `PATTERN_NOT_MATCH`（官方 `sema_pattern_not_match`）。
     *
     * 已知偏差：第 1 步里「subject enum 自身的无载荷构造器直接命中」不询问作用域。subject enum
     * 没有被当前包的任何文件 import、其类型只靠推断流入时，官方的名字表里没有它的构造器，
     * 会把该名字当作绑定变量；这里仍按 enum pattern 处理。
     */
    private fun bareNameEnumConstructorReferenceOrNull(
        pattern: CfirVarOrEnumPattern,
        expectedType: ConeCangJieType?,
    ): CfirReference? {
        val subjectEnum = patternSubjectEnumOrNull(expectedType)
        // 裸名字不携带 payload：下面三处的 payload 个数都是 0。
        // subject enum 内只有无载荷构造器能直接完成分类与定位。
        val ownConstructor =
            subjectEnum
                ?.declaration
                ?.enumConstructorsNamed(pattern.name)
                ?.firstOrNull { constructor -> constructor.payloadArity() == 0 }
        if (ownConstructor != null) {
            return buildResolvedNamedReference {
                source = pattern.source
                name = pattern.name
                resolvedSymbol = ownConstructor.symbol
            }
        }

        val visibleConstructors =
            callResolver
                .collectEnumConstructorsForBareNamePattern(pattern.name, pattern.source)
                .map { symbol -> symbol.cfir }
        if (visibleConstructors.isEmpty()) return null

        if (subjectEnum != null) {
            return enumPatternTargetReference(
                enumDeclaration = subjectEnum.declaration,
                constructorName = pattern.name,
                payloadCount = 0,
                referenceSource = pattern.source,
            )
        }

        val visibleConstructor =
            visibleConstructors.selectByPayloadCount(payloadCount = 0)
                ?: return null
        return buildResolvedNamedReference {
            source = pattern.source
            name = pattern.name
            resolvedSymbol = visibleConstructor.symbol
        }
    }

    /** pattern 的 subject enum：use-site 类型及其声明。 */
    private class PatternSubjectEnum(
        /** 归一化后的 enum use-site 类型，携带类型实参。 */
        val type: ConeEnumType,
        /** [type] 对应的 enum 声明。 */
        val declaration: CfirEnum,
    )

    /**
     * 从 pattern 的 expected type 恢复 subject enum。
     *
     * 标准库 `Option<T>` 等类型在部分路径上以 class-like 形态流入，统一经 providers 的
     * [expandedPatternEnumType] 归一化为 [ConeEnumType] 后再取声明。expected type 不是 enum、
     * 或声明不可得时返回 null。
     */
    private fun patternSubjectEnumOrNull(expectedType: ConeCangJieType?): PatternSubjectEnum? {
        val enumType = expectedType?.expandedPatternEnumType(session) ?: return null
        val enumDeclaration =
            session.symbolProvider.getClassLikeSymbolByClassId(enumType.classId)?.cfir as? CfirEnum
                ?: return null
        return PatternSubjectEnum(enumType, enumDeclaration)
    }

    /** enum 声明内名为 [name] 的全部构造器；仓颉允许同名构造器按 payload 个数重载。 */
    private fun CfirEnum.enumConstructorsNamed(name: Name): List<CfirEnumConstructor> =
        declarations.filterIsInstance<CfirEnumConstructor>().filter { constructor -> constructor.name == name }

    /**
     * 在一组同名 enum constructor 里选出 pattern 的目标：优先 payload 个数匹配者，否则退回第一个。
     *
     * 对应官方 `FindEnumPatternTarget` 逐个比对目标形状的循环。个数都不匹配时仍给出一个同名
     * constructor，让引用保持可导航；个数错误由 pattern legality checker 报告。列表为空时返回 null。
     */
    private fun List<CfirEnumConstructor>.selectByPayloadCount(payloadCount: Int): CfirEnumConstructor? =
        firstOrNull { constructor -> constructor.payloadArity() == payloadCount } ?: firstOrNull()

    /**
     * 在 subject enum 声明内定位 pattern 的构造器目标，并构造 resolved / error 引用。
     *
     * 对齐官方 `FindEnumPatternTarget`（`external/cangjie_compiler/src/Sema/TypeCheckPattern.cpp`）：
     * - 同名构造器存在：优先取 payload 个数匹配者；个数都不匹配时仍绑定到同名构造器，
     *   由 pattern legality checker 报告 `ENUM_PATTERN_PARAM_SIZE_ERROR`
     *   （官方 `sema_enum_pattern_param_size_error`）；
     * - 同名构造器不存在：构造带 [ConeUnresolvedNameError] 的 error reference，由标准错误节点
     *   收集链路产出 `UNRESOLVED_REFERENCE`（官方 `sema_undeclared_identifier`）。
     *
     * 裸名字与限定名两条 pattern 路径都必须经过这里：「owner enum 中不存在该构造器」
     * 只有 resolver 这一个生产者，checker 不再按名字重新判定。
     *
     * @param enumDeclaration 查找 constructor 的 enum：裸名字模式是 subject enum，限定名模式是限定符
     *   指向的 enum。
     */
    private fun enumPatternTargetReference(
        enumDeclaration: CfirEnum,
        constructorName: Name,
        payloadCount: Int,
        referenceSource: CjSourceElement?,
    ): CfirReference {
        val constructor =
            enumDeclaration.enumConstructorsNamed(constructorName).selectByPayloadCount(payloadCount)
                ?: return unresolvedEnumPatternConstructorReference(constructorName, referenceSource)
        return buildResolvedNamedReference {
            source = referenceSource
            name = constructorName
            resolvedSymbol = constructor.symbol
        }
    }

    /** pattern 的 constructor 名字找不到目标时的 error reference，由标准错误节点收集链路上报。 */
    private fun unresolvedEnumPatternConstructorReference(
        constructorName: Name,
        referenceSource: CjSourceElement?,
    ): CfirReference =
        buildErrorNamedReference {
            source = referenceSource
            name = constructorName
            diagnostic = ConeUnresolvedNameError(constructorName)
        }

    /**
     * 把 enum pattern 的 constructor 引用解析成 resolved/error 引用。
     *
     * pattern 与普通表达式一样需要可导航的引用目标。对齐官方 `FindEnumPatternTargets`
     * （`external/cangjie_compiler/src/Sema/TypeCheckPattern.cpp`），constructor 在哪个 enum 里找取决于
     * 写法：
     * - 无限定符（`B(x)`）：在 subject enum 里找；subject 不是 enum 时保持未解析，由 pattern legality
     *   checker 报告 `PATTERN_NOT_MATCH`。
     * - 有限定符（`E.B(x)` / `Alias<Int64>.B(x)`）：在**限定符指向的 enum** 里找，与 subject 无关
     *   （官方对 `MemberAccess` 走 `InferMemberAccess`）。因此 `Color.Red` 即使 subject 是别的 enum
     *   也解析到 `Color.Red`；owner 与 subject 是否一致是之后的类型相等检查，同样由 checker 报告。
     *   限定符指向的不是 enum（或根本不是类型）时，constructor 名字无处可找，按未声明处理。
     *
     * 限定符由 [resolvePatternValueExpressions] 先行解析；它自身解析失败时这里不再叠加诊断。
     */
    private fun resolveEnumPatternConstructorReference(
        pattern: CfirEnumPattern,
        expectedType: ConeCangJieType?,
    ): CfirReference? {
        val current = pattern.constructorReference ?: return null
        if (current is CfirResolvedNamedReference || current is CfirErrorNamedReference) return current
        val constructorName = pattern.constructorNameOrNull() ?: return current

        val qualifier = pattern.ownerQualifier
        val ownerEnum =
            if (qualifier == null) {
                patternSubjectEnumOrNull(expectedType)?.declaration ?: return current
            } else {
                val ownerClassifier = qualifier.resolvedQualifierClassifier(session)
                if (ownerClassifier == null && qualifier.hasUnresolvedCallee()) return current
                ownerClassifier?.takeIf { classifier -> classifier.isBound }?.cfir as? CfirEnum
                    ?: return unresolvedEnumPatternConstructorReference(constructorName, current.source)
            }
        return enumPatternTargetReference(
            enumDeclaration = ownerEnum,
            constructorName = constructorName,
            payloadCount = pattern.arguments.size,
            referenceSource = current.source,
        )
    }

    /** 限定符自身已经解析失败：根诊断在限定符上，依赖它的 constructor 查找不再报告。 */
    private fun CfirExpression.hasUnresolvedCallee(): Boolean =
        coneTypeOrNull is ConeErrorType || (this as? CfirResolvable)?.calleeReference is CfirDiagnosticHolder

    /**
     * 为延迟解析后的 enum pattern 计算每个 payload pattern 对应的 expected type。
     *
     * 解析过程会根据 expected enum 类型、constructor 名称和实参个数定位 enum constructor，
     * 并把构造项载荷参数类型按 enum 实例类型完成替换。
     */
    private fun resolveEnumArgumentTypesForDeferredPattern(
        pattern: CfirEnumPattern,
        expectedType: ConeCangJieType?,
    ): List<ConeCangJieType> {
        val payloadOwner = expectedType?.let { pattern.payloadOwnerType(it, session) } ?: return emptyList()
        val optionArgumentTypes = resolveStdlibOptionArgumentTypesForDeferredPattern(pattern, payloadOwner)
        if (optionArgumentTypes != null) return optionArgumentTypes

        val subjectEnum = patternSubjectEnumOrNull(payloadOwner) ?: return emptyList()
        val constructorName = pattern.constructorNameOrNull() ?: return emptyList()
        val enumConstructor =
            subjectEnum.declaration
                .enumConstructorsNamed(constructorName)
                .firstOrNull { constructor -> constructor.payloadArity() == pattern.arguments.size }
                ?: return emptyList()

        return enumConstructor.substitutedPayloadParameterTypes(subjectEnum.declaration, subjectEnum.type)
    }

    /**
     * 延迟模式解析阶段的标准库 `Option<T>` payload 类型投影。
     *
     * 绑定变量写回阶段已经支持 Option，这里补齐的是嵌套 pattern 的 expected type 传递，
     * 例如 `case Some(None)` 中内层 `None` 也必须按 `Option<T>` 模式解析。
     */
    private fun resolveStdlibOptionArgumentTypesForDeferredPattern(
        pattern: CfirEnumPattern,
        expectedType: ConeCangJieType,
    ): List<ConeCangJieType>? {
        val optionArgumentType = expectedType.optionElementType?.fullyExpandedType(session) ?: return null
        val constructorName =
            pattern
                .constructorNameOrNull()
                ?.takeIf { pattern.ownerQualifierMatchesSubject(expectedType, session) }
                ?: return null
        return when {
            constructorName == optionSomeConstructorName && pattern.arguments.size == 1 -> listOf(optionArgumentType)
            constructorName == optionNoneConstructorName && pattern.arguments.isEmpty() -> emptyList()
            constructorName == optionSomeConstructorName || constructorName == optionNoneConstructorName -> emptyList()
            else -> null
        }
    }

    /**
     * 控制流表达式的分支继承外层完成义务。
     *
     * 官方 SynNormalMatchCaseBody / SynIfExpr / SynTryExpr 独立综合各分支后再 Join。
     * 只有外层仍依赖调用上下文时才允许延迟分支 lambda；独立表达式没有后续候选替它完成。
     */
    private fun controlFlowBranchResolutionMode(data: ResolutionMode): ResolutionMode =
        if (data.isValueDiscarded) {
            data
        } else {
            (data as? ResolutionMode.WithExpectedType)
                ?.takeUnless { it.fromCast }
                ?.copy(forceFullCompletion = false)
                ?: if (data.isOperatorOperandInference) {
                    ResolutionMode.ContextDependent.ForOperatorOperandInference
                } else {
                    ResolutionMode.ContextDependent
                }
        }

    /**
     * 只有已确定的 target 才能作为官方 ChkIfExpr / CheckMatchExprSetTy 的表达式结果。
     * 推断变量仍须下传给分支并参与候选约束，但它还不是已检查成功的目标类型，
     * 不能在可见 Join 失败时用它替换错误（无上下文 lambda 的返回占位也遵守此规则）。
     */
    private fun ConeCangJieType.checkedControlFlowTargetOrNull(): ConeCangJieType? =
        takeUnless { contains { it is ConeTypeVariableType || it is ConeErrorType } }

    /**
     * 对齐官方 DiscardedHelper::DesugarBrExpr：在丢弃结果的分支末尾补真正的 Unit 节点。
     * return/throw/break/continue 保留 Nothing；正常语句仍参与完整解析和诊断。
     * Unit 留在正式 IR 中，completion、CFG 和快照因此共用同一个结果，不能只跳过 Join 诊断。
     */
    private fun CfirBlock.unitifyDiscardedBranch() {
        val last = statements.lastOrNull()
        if (last is CfirLiteralExpression && last.kind == CfirLiteralKind.UNIT) return
        if (last is CfirReturnExpression || last is CfirThrowExpression ||
            last is CfirBreakExpression || last is CfirContinueExpression
        ) {
            return
        }
        val mutableStatements =
            statements as? MutableList<CfirStatement>
                ?: error("CfirBlock statements must be mutable during discarded-value desugaring")
        mutableStatements +=
            buildLiteralExpression {
                kind = CfirLiteralKind.UNIT
                value = null
                coneTypeOrNull = builtinTypes.unitType
            }
    }

    // ── If ────────────────────────────────────────────────────────────────────

    /**
     * 解析 `if` 表达式的条件与分支，并合成整个表达式类型。
     *
     * 条件中包含 `let` pattern 时会为 then 分支建立局部绑定作用域；
     * 普通条件按 `Bool` expected type 解析。分支类型错误只传播错误类型，不重复上报诊断。
     */
    override fun transformIfExpression(
        ifExpression: CfirIfExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (ifExpression.calleeReference is org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference &&
            ifExpression.coneTypeOrNull != null
        ) {
            return ifExpression
        }

        val isIfWithoutEndingElse = ifExpression.isIfExpressionWithoutEndingElse()
        if (data.isValueDiscarded && ifExpression.elseBranch != null) {
            ifExpression.thenBranch.unitifyDiscardedBranch()
            (ifExpression.elseBranch as? CfirBlock)?.unitifyDiscardedBranch()
        }
        val hasValueBranches = !isIfWithoutEndingElse && !data.isValueDiscarded
        val branchResolutionMode =
            if (!hasValueBranches) {
                ResolutionMode.ContextIndependent.ForDiscardedValue
            } else {
                controlFlowBranchResolutionMode(data)
            }

        components.dataFlowAnalyzer.enterIfExpression(ifExpression)
        if (ifExpression.condition.containsLetPatternCondition()) {
            withNewLocalScope {
                val bindingScope = CfirPatternBindingScope(ifExpression.thenBranch)
                resolveConditionWithPatternBindings(ifExpression.condition, bindingScope)
                components.dataFlowAnalyzer.exitIfCondition(ifExpression)
                transformBlock(ifExpression.thenBranch, branchResolutionMode)
                components.dataFlowAnalyzer.exitIfThenBranch(ifExpression)
            }
        } else {
            ifExpression.transformCondition(transformer, withExpectedType(builtinTypes.boolType))
            components.dataFlowAnalyzer.exitIfCondition(ifExpression)
            ifExpression.transformThenBranch(transformer, branchResolutionMode)
            components.dataFlowAnalyzer.exitIfThenBranch(ifExpression)
        }
        ifExpression.transformElseBranch(transformer, branchResolutionMode)

        val result =
            if (hasValueBranches) {
                components.syntheticCallGenerator.generateCalleeForIfExpression(
                    ifExpression,
                    transformer.resolutionContext,
                    data,
                )
                components.callCompleter.completeCall(ifExpression, data).also { completed ->
                    val branchType =
                        sequenceOf(
                            ifExpression.condition.coneTypeOrNull as? ConeErrorType,
                            ifExpression.thenBranch.coneTypeOrNull as? ConeErrorType,
                            ifExpression.elseBranch?.coneTypeOrNull as? ConeErrorType,
                        ).firstSourceErrorOrPending()
                    if (branchType != null && !branchType.isPostponedInference) {
                        completed.replaceConeTypeOrNull(ConeErrorType(ConeUnreportedDuplicateDiagnostic(branchType.diagnostic)))
                    } else if (data.expectedTypeOrNull?.checkedControlFlowTargetOrNull() == null) {
                        // SynIfExpr 将推导所得的 This 结果投影为普通 owner 类型；带目标类型的分支保持 This。
                        val resultType = completed.coneTypeOrNull
                        if (resultType != null && resultType !is ConeErrorType) {
                            completed.replaceConeTypeOrNull(resultType.approximateThisTypeForDeclaration())
                        }
                    }
                    completed.coneTypeOrNull?.let { recordAssignmentRhsTypeMismatchIfNeeded(completed, it) }
                }
            } else {
                // 官方没有最终 else 或丢弃结果时为 Unit；已有条件/分支错误仍只传播一次。
                val inputErrorType =
                    sequenceOf(
                        ifExpression.condition.coneTypeOrNull as? ConeErrorType,
                        ifExpression.thenBranch.coneTypeOrNull as? ConeErrorType,
                        ifExpression.elseBranch?.coneTypeOrNull as? ConeErrorType,
                    ).firstSourceErrorOrPending()
                val resultType =
                    inputErrorType?.let { ConeErrorType(ConeUnreportedDuplicateDiagnostic(it.diagnostic)) }
                        ?: builtinTypes.unitType
                recordAssignmentRhsTypeMismatchIfNeeded(ifExpression, resultType)
                ifExpression.replaceConeTypeOrNull(resultType)
                ifExpression
            }
        components.dataFlowAnalyzer.exitIfExpression(result, callCompleted = data.forceFullCompletion)
        return result
    }

    /**
     * 对齐官方 `IsIfExprWithoutElse`：`if/else if` 链只有最终存在普通 `else`，
     * 才能作为双分支表达式参与 Join 或继承外层 target type；否则整个表达式类型固定为 `Unit`。
     */
    private fun CfirIfExpression.isIfExpressionWithoutEndingElse(): Boolean {
        val elseBranch = elseBranch?.unwrapIfElseChainWrapper() ?: return true
        return elseBranch is CfirIfExpression && elseBranch.isIfExpressionWithoutEndingElse()
    }

    /** 去掉 else 分支外层包装，识别源码上的 `else if` 链。 */
    private fun CfirExpression.unwrapIfElseChainWrapper(): CfirExpression {
        var current = this
        while (current is CfirWrappedExpression) {
            current = current.expression
        }
        return current
    }

    /**
     * 解析独立出现的 `let pattern` 条件表达式。
     *
     * 该入口只完成 initializer、pattern 和布尔结果类型的解析，不向外层作用域注册绑定；
     * 条件控制流入口会在需要时调用 [resolveConditionWithPatternBindings] 完成注册。
     */
    override fun transformLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: ResolutionMode,
    ): CfirExpression {
        resolveLetPatternExpression(letPatternExpression, bindingScope = null)
        return letPatternExpression
    }

    /** 判断条件表达式中是否包含需要给分支引入绑定的 `let pattern`。 */
    private fun CfirExpression.containsLetPatternCondition(): Boolean =
        when (this) {
            is CfirLetPatternExpression -> {
                true
            }

            is CfirBinaryOp -> {
                (kind == CfirBinaryOpKind.AND || kind == CfirBinaryOpKind.OR) &&
                    (left.containsLetPatternCondition() || right.containsLetPatternCondition())
            }

            else -> {
                false
            }
        }

    /**
     * 解析条件表达式并注册其中的 pattern binding。
     *
     * `&&` / `||` 条件保持布尔结果类型，同时递归解析左右侧以保证嵌套 pattern 的绑定信息
     * 能进入当前控制流作用域；非 pattern 条件退回普通 `Bool` expected type 解析。
     */
    private fun resolveConditionWithPatternBindings(
        condition: CfirExpression,
        bindingScope: CfirPatternBindingScope,
    ): CfirExpression =
        when (condition) {
            is CfirLetPatternExpression -> {
                resolveLetPatternExpression(condition, bindingScope)
                condition
            }

            is CfirBinaryOp if condition.kind == CfirBinaryOpKind.AND || condition.kind == CfirBinaryOpKind.OR -> {
                condition.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
                components.dataFlowAnalyzer.enterBooleanOperatorExpression(condition)
                resolveConditionWithPatternBindings(condition.left, bindingScope)
                components.dataFlowAnalyzer.exitLeftBooleanOperatorExpressionArgument(condition)
                resolveConditionWithPatternBindings(condition.right, bindingScope)
                condition.replaceConeTypeOrNull(
                    condition.left.coneTypeOrNull?.propagatedErrorTypeOrNull()
                        ?: condition.right.coneTypeOrNull?.propagatedErrorTypeOrNull()
                        ?: builtinTypes.boolType,
                )
                components.dataFlowAnalyzer.exitBooleanOperatorExpression(condition)
                condition
            }

            else -> {
                condition.transform<CfirExpression, ResolutionMode>(transformer, withExpectedType(builtinTypes.boolType))
            }
        }

    /**
     * 解析 `let pattern` 的 initializer、模式结构和绑定变量类型。
     *
     * 延迟的裸名字模式会在 initializer 类型已知后再决定是 enum pattern 还是 binding pattern；
     * [bindingScope] 表示条件与分支体共享的声明空间；独立 let-expression 不发布绑定。
     */
    private fun resolveLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        bindingScope: CfirPatternBindingScope?,
    ) {
        letPatternExpression.transformInitializer(transformer, ResolutionMode.ContextIndependent)
        resolvePatternValueExpressions(letPatternExpression.pattern, letPatternExpression.initializer.coneTypeOrNull)
        val patternExpectedType =
            inferPatternExpectedTypeFromFreshInitializer(
                pattern = letPatternExpression.pattern,
                initializerType = letPatternExpression.initializer.coneTypeOrNull,
            ) ?: letPatternExpression.initializer.coneTypeOrNull
        letPatternExpression.replacePattern(
            resolveDeferredMatchPattern(
                pattern = letPatternExpression.pattern,
                expectedType = patternExpectedType,
                position = BareNamePatternPosition.MATCHING,
            ),
        )
        val patternError =
            resolvePatternBindingTypes(
                pattern = letPatternExpression.pattern,
                expectedType = patternExpectedType,
                typeResolver = specificTypeResolverTransformer,
            )
        // 声明自身的语义完成独立于条件作用域是否接纳其名称。
        transformer.declarationsTransformer.resolvePatternBindingStatuses(letPatternExpression.pattern, ResolutionMode.ContextIndependent)
        val bindingError =
            bindingScope?.let {
                registerScopedPatternBindings(letPatternExpression.pattern, it, patternExpectedType)
            }
        letPatternExpression.replaceConeTypeOrNull(
            patternError ?: bindingError ?: letPatternExpression.initializer.coneTypeOrNull?.propagatedErrorTypeOrNull()
                ?: builtinTypes.boolType,
        )
        components.dataFlowAnalyzer.exitLetPatternExpression(letPatternExpression)
    }

    /**
     * 在 PCLA let-pattern 中根据模式形态补充 fresh initializer 的 expected type。
     *
     * `while (let (Some(x), y) <- (a, b))` 这类条件里，initializer tuple 的元素可能仍是
     * lambda 参数 placeholder。标准库 Option 模式要求对应元素为 `Option<T>`；这里先把
     * 该约束写入 common system，并把 refined tuple expected type 传给后续 pattern 解析。
     */
    private fun inferPatternExpectedTypeFromFreshInitializer(
        pattern: CfirPattern,
        initializerType: ConeCangJieType?,
    ): ConeCangJieType? {
        if (initializerType == null) return null
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return null
        return inferPatternExpectedTypeFromFreshInitializerInternal(pattern, initializerType)
    }

    /** 递归计算 pattern 对 initializer fresh 类型的 refined expected type。 */
    private fun inferPatternExpectedTypeFromFreshInitializerInternal(
        pattern: CfirPattern,
        initializerType: ConeCangJieType,
    ): ConeCangJieType? {
        if (initializerType.freshLambdaTypeVariableConstructorOrNull() != null &&
            pattern.containsStdlibOptionPatternShape()
        ) {
            val elementVariable =
                context.createInferenceVariable(pattern, CfirInferenceVariableRole.OPTION_PATTERN_ELEMENT) {
                    ConeTypeVariableForLambdaParameterType("OptionPatternElement${optionPatternElementTypeVariableIndex++}")
                }
            components.context.inferenceSession.registerInferenceVariable(elementVariable)
            val optionType =
                constructNamedType(
                    classId = StdlibClassIds.Option,
                    typeArguments = listOf(elementVariable.defaultType),
                )
            components.context.inferenceSession.addEqualityConstraintIfCompatible(initializerType, optionType)
            return optionType
        }

        if (pattern is CfirTuplePattern && initializerType is ConeTupleType) {
            var changed = false
            val elementTypes =
                pattern.elements.mapIndexed { index, elementPattern ->
                    val elementType =
                        initializerType.elementTypes.getOrNull(index)
                            ?: return@mapIndexed null
                    inferPatternExpectedTypeFromFreshInitializerInternal(elementPattern, elementType)
                        ?.also { changed = true }
                        ?: elementType
                }
            if (changed && elementTypes.all { it != null }) {
                return ConeTupleType(elementTypes.filterNotNull(), initializerType.attributes)
            }
        }

        if (pattern is CfirBindingPattern && pattern.nestedPattern != null) {
            return inferPatternExpectedTypeFromFreshInitializerInternal(pattern.nestedPattern!!, initializerType)
        }

        return null
    }

    /**
     * 解析 `quote` 表达式并合成 libast token 流类型。
     *
     * 官方 `SynQuoteExpr` 使用 desugarExpr 的类型；quote 在官方 DesugarMacro 中解糖为
     * `std.ast.Tokens(...)` 调用，因此 CFIR 在 resolve 阶段统一落到 `std.ast.Tokens`。
     */
    override fun transformQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: ResolutionMode,
    ): CfirExpression {
        quoteExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        quoteExpression.transformInterpolations(transformer, ResolutionMode.ContextIndependent)
        quoteExpression.ensureQuoteExpressionType()
        return quoteExpression
    }

    /**
     * 为 quote 节点补齐 libast 公共类型。
     */
    private fun CfirQuoteExpression.ensureQuoteExpressionType() {
        replaceConeTypeOrNull(constructNamedType(stdAstTokensClassId))
    }

    // ── Return / Throw ────────────────────────────────────────────────────────

    /**
     * 解析 `return` 表达式并把结果表达式按目标 callable 的返回类型检查。
     *
     * 解析完成后 `return` 自身类型固定为 `Nothing`，并通知数据流分析器完成 jump 边。
     */
    override fun transformReturnExpression(
        returnExpression: CfirReturnExpression,
        data: ResolutionMode,
    ): CfirExpression {
        components.dataFlowAnalyzer.enterJump(returnExpression)
        val targetFunction = returnExpression.target.labeledElement
        val pendingLambdaResult = targetFunction.symbol in context.anonymousFunctionsAnalyzedInDependentContext
        val expectedReturnTypeRef =
            (
                targetFunction.returnTypeRef.takeUnless {
                    pendingLambdaResult ||
                        (
                            targetFunction is CfirFunction && targetFunction !is CfirAnonymousFunction &&
                                targetFunction.hasImplicitOrInferredReturnType()
                        )
                } as? CfirResolvedTypeRef
            )?.takeUnless { it.coneType is ConeErrorType }
        // ReturnExpr 对无目标值执行独立综合；不能让另一返回分支提供后来才出现的 lambda 形参目标。
        // 实际 call-position 的 lambda 返回槽仍是输入，虽使用 SEMANTIC 引用也必须按该目标检查。
        val resultResolutionMode = expectedReturnTypeRef?.let(::withExpectedType) ?: ResolutionMode.ContextIndependent
        context.withExplicitReturnResult {
            returnExpression.transformResult(transformer, resultResolutionMode)
        }
        if (!pendingLambdaResult) returnExpression.result.replaceIdealTypeInPlace()
        returnExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        returnExpression.replaceConeTypeOrNull(ConePrimitiveType.NOTHING)
        components.dataFlowAnalyzer.exitJump(returnExpression)
        return returnExpression
    }

    /**
     * 在 block 汇总类型前默认化语句表达式，或在显式 return 推导前默认化其结果。
     *
     * 官方分别在 Block 与 ReturnExpr 节点上执行 ReplaceIdealTy；在这两个边界同步更新
     * CFIR 节点类型，保证父 block 缓存和后续逐表达式消费者看到同一份类型事实。
     */
    private fun CfirExpression.replaceIdealTypeInPlace() {
        val originalType = coneTypeOrNull ?: return
        // 官方 ReplaceIdealTy 在 IsTyCorrect 为 false 时不触碰非法类型树中的有效子项。
        if (originalType.containsErrorType()) return

        val replacedType = IdealTypeResolver.replaceIdealTypes(originalType)
        if (replacedType !== originalType) {
            replaceConeTypeOrNull(replacedType)
        }
    }

    /**
     * 解析抽象 loop jump 节点。
     *
     * 该入口服务于通用 visitor 分发；具体 `break`、`continue` 节点也会复用同一套类型与 CFG 处理。
     */
    override fun transformLoopJump(
        loopJump: CfirLoopJump,
        data: ResolutionMode,
    ): CfirExpression = transformLoopJumpLike(loopJump, data)

    /**
     * 在 [scope] 区域中执行 [block]，用于维护 loop jump 可见性区域栈。
     *
     * 区域栈按循环结构压栈/出栈，保证 `while (break)` 与 `do {} while (break)`
     * 这类“jump 位于条件内”的场景能按官方 `IsRefLoop` 语义绑定到外层循环。
     */
    private inline fun <T> withLoopJumpScope(
        scope: LoopJumpScope,
        block: () -> T,
    ): T {
        components.context.loopJumpScopes.addLast(scope)
        return try {
            block()
        } finally {
            components.context.loopJumpScopes.removeLast()
        }
    }

    /** 解析 `break` 表达式，并将其类型固定为 `Nothing`。 */
    override fun transformBreakExpression(
        breakExpression: CfirBreakExpression,
        data: ResolutionMode,
    ): CfirExpression {
        LoopJumpTargetResolver.bindLoopJump(breakExpression, components.context.loopJumpScopes)
        return transformLoopJumpLike(breakExpression, data)
    }

    /** 解析 `continue` 表达式，并将其类型固定为 `Nothing`。 */
    override fun transformContinueExpression(
        continueExpression: CfirContinueExpression,
        data: ResolutionMode,
    ): CfirExpression {
        LoopJumpTargetResolver.bindLoopJump(continueExpression, components.context.loopJumpScopes)
        return transformLoopJumpLike(continueExpression, data)
    }

    /**
     * loop jump 的公共 resolve 入口。
     *
     * Kotlin FIR 的基础 transformer 不会把 break/continue 自动委派到 loop-jump 抽象层，
     * 因此需要由具体节点 override 显式复用这段处理逻辑。
     */
    private fun transformLoopJumpLike(
        jumpExpression: CfirLoopJump,
        data: ResolutionMode,
    ): CfirExpression {
        jumpExpression.transformAnnotations(transformer, data)
        if (jumpExpression.coneTypeOrNull == null) {
            jumpExpression.replaceConeTypeOrNull(ConePrimitiveType.NOTHING)
        }
        components.dataFlowAnalyzer.exitJump(jumpExpression)
        return jumpExpression
    }

    /**
     * 解析 `throw` 表达式。
     *
     * 子表达式独立解析，表达式本身类型为 `Nothing`，并在数据流图中关闭异常抛出边。
     */
    override fun transformThrowExpression(
        throwExpression: CfirThrowExpression,
        data: ResolutionMode,
    ): CfirExpression {
        throwExpression.transformChildren(transformer, ResolutionMode.ContextIndependent)
        throwExpression.replaceConeTypeOrNull(ConePrimitiveType.NOTHING)
        components.dataFlowAnalyzer.exitThrowException(throwExpression)
        return throwExpression
    }

    /**
     * 解析 effect `perform` 表达式。
     *
     * feature 未启用时产生特性禁用错误；启用后要求 operand 类型最终能关联到
     * `Command<T>`，并把 `perform` 的结果类型设为命令结果 `T`。
     *
     * operand 自身已带错误类型时（例如操作数二元表达式已报 INVALID_BINARY_OPERATOR），
     * 错误已在更深的 pivot 节点上报告过，官方对 `perform ("Hello" + 45)` 类输入只报
     * `sema_invalid_binary_expr` 一个诊断，因此 perform 不追加 COMMAND_INCOMPATIBLE_TYPE，
     * 仅以非报告错误包装传播，保证外层节点仍把 perform 视为错误类型。
     */
    override fun transformPerformExpression(
        performExpression: CfirPerformExpression,
        data: ResolutionMode,
    ): CfirExpression {
        performExpression.transformChildren(transformer, ResolutionMode.ContextIndependent)

        if (!session.languageVersionSettings.requireFeatureSupport(LanguageFeature.EffectHandlers)) {
            performExpression.replaceConeTypeOrNull(
                ConeErrorType(ConeEffectsFeatureDisabledError("perform")),
            )
            return performExpression
        }

        val operandType = performExpression.expression.coneTypeOrNull
        val operandErrorType = operandType as? ConeErrorType
        if (operandErrorType != null) {
            performExpression.replaceConeTypeOrNull(
                ConeErrorType(ConeUnreportedDuplicateDiagnostic(operandErrorType.diagnostic)),
            )
            return performExpression
        }

        val commandSupertype = findCommandSupertype(operandType)
        performExpression.replaceConeTypeOrNull(
            commandSupertype?.typeArguments?.firstOrNull()?.type
                ?: ConeErrorType(
                    ConeCommandIncompatibleTypeError(operandType),
                ),
        )
        return performExpression
    }

    /**
     * 解析 effect handler 中的 `resume` 表达式。
     *
     * 该入口校验 feature 开关、当前 handler 上下文、`throwing` 异常类型以及缺省 resume
     * 是否允许省略 `with` 值；表达式静态类型保持 `Nothing`。
     */
    override fun transformResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: ResolutionMode,
    ): CfirExpression {
        resumeExpression.transformChildren(transformer, ResolutionMode.ContextIndependent)

        if (!session.languageVersionSettings.requireFeatureSupport(LanguageFeature.EffectHandlers)) {
            resumeExpression.replaceConeTypeOrNull(
                ConeErrorType(ConeEffectsFeatureDisabledError("resume")),
            )
            return resumeExpression
        }

        val handlerContext = effectHandlerStack.lastOrNull()
        if (handlerContext == null) {
            resumeExpression.replaceConeTypeOrNull(
                ConeErrorType(ConeImplicitResumeOutsideHandlerError),
            )
            return resumeExpression
        }

        resumeExpression.replaceConeTypeOrNull(builtinTypes.nothingType)

        val throwingType = resumeExpression.throwingExpression?.coneTypeOrNull
        if (throwingType != null && !isExceptionLikeType(throwingType)) {
            resumeExpression.replaceConeTypeOrNull(
                ConeErrorType(
                    ConeResumeThrowingMismatchTypeError(throwingType),
                    delegatedType = builtinTypes.nothingType,
                ),
            )
            return resumeExpression
        }

        if (resumeExpression.withExpression == null && resumeExpression.throwingExpression == null) {
            if (AbstractTypeChecker.isSubtypeOf(session.typeContext, handlerContext.commandResultType, builtinTypes.unitType) != true) {
                resumeExpression.replaceConeTypeOrNull(
                    ConeErrorType(
                        ConeResumeNoWithError(handlerContext.commandResultType),
                        delegatedType = builtinTypes.nothingType,
                    ),
                )
            }
        }

        return resumeExpression
    }

    // ── Assignment ────────────────────────────────────────────────────────────

    /**
     * 将 raw CFIR 的复合赋值在候选解析阶段解糖为带操作来源的普通赋值。
     *
     * raw 阶段保留 [CfirAugmentedAssignment]，使复合赋值专有的语义检查能够先于普通
     * assignment mismatch 执行；只在此处构造 `a = a.<op>(b)` 的解析形态。
     */
    override fun transformAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: ResolutionMode,
    ): CfirExpression {
        // 复合赋值的语法 token（例如 `+=`）与其实际解析的二元 operator（`+`）不是同一个
        // source。Kotlin FIR 在脱糖调用中保留 operation reference；这里同样保留真实的
        // operator 锚点，并把复合 token 的尾部 `=` 排除，避免错误诊断覆盖整个 `+=`。
        val operationSource =
            augmentedAssignment.operationSource
                ?.desugaredAugmentedAssignOperatorSource(augmentedAssignment.operation)
        val assignment =
            buildAssignment {
                source = augmentedAssignment.source
                annotations.addAll(augmentedAssignment.annotations)
                lValue = augmentedAssignment.leftArgument
                rValue =
                    buildFunctionCall {
                        source = augmentedAssignment.source
                        calleeReference =
                            buildNamedReference {
                                source = operationSource ?: augmentedAssignment.source
                                name = augmentedAssignment.operation
                            }
                        argumentList =
                            buildArgumentList {
                                arguments.add(augmentedAssignment.rightArgument)
                            }
                        // 赋值随后整体进入可选链的成功分支，读操作须复用解包后的目标，不能重新提升为 Option。
                        explicitReceiver =
                            when (val target = augmentedAssignment.leftArgument) {
                                is CfirOptionalChainExpression -> target.expression
                                else -> target
                            }
                        origin = CfirFunctionCallOrigin.Operator
                    }
                augmentedOperation = augmentedAssignment.operation
            }
        components.dataFlowAnalyzer.rebindAssignment(augmentedAssignment, assignment)
        return transformAssignment(assignment, data)
    }

    /**
     * 将复合赋值 token 的 source 归一为脱糖后二元 operator 的 source。
     *
     * raw builder 保存的是用户实际写出的 `+=`/`<<=` 等完整 token，而 operator call
     * 解析与诊断对应的是 `+`/`<<`。使用带自定义 offset 的 fake source 同时保留 PSI/
     * LightTree 所需的 source 类型和脱糖 provenance。
     */
    private fun CjSourceElement.desugaredAugmentedAssignOperatorSource(operation: Name): CjSourceElement {
        val operatorText = OperatorNameConventions.TOKENS_BY_OPERATOR_NAME[operation] ?: return this
        val sourceEnd = (startOffset + operatorText.length).coerceAtMost(endOffset)
        if (sourceEnd <= startOffset) return this
        val sourceKind =
            when (operation) {
                OperatorNameConventions.PLUS -> CjFakeSourceElementKind.DesugaredPlusAssign
                OperatorNameConventions.MINUS -> CjFakeSourceElementKind.DesugaredMinusAssign
                OperatorNameConventions.TIMES -> CjFakeSourceElementKind.DesugaredTimesAssign
                OperatorNameConventions.DIV -> CjFakeSourceElementKind.DesugaredDivAssign
                OperatorNameConventions.REM -> CjFakeSourceElementKind.DesugaredRemAssign
                else -> CjFakeSourceElementKind.CalleeReferenceForOperatorOfCall
            }
        return fakeElement(
            sourceKind,
            CjSourceElementOffsetStrategy.Custom.Initialized(startOffset, sourceEnd),
        )
    }

    /**
     * 解析赋值表达式。
     *
     * 下标赋值会解糖到 `set` 操作符解析；普通赋值独立解析左右值并通知数据流分析器记录变量写入。
     * 赋值表达式自身类型固定为 `Unit`。
     */
    override fun transformAssignment(
        assignment: CfirAssignment,
        data: ResolutionMode,
    ): CfirExpression {
        val optionalTarget = assignment.lValue as? CfirOptionalChainExpression
        if (optionalTarget != null) {
            // 官方把整个赋值放入 Some 分支；让共享赋值入口看到真实目标，保留下标 set 和不可变值检查。
            val successAssignment =
                buildAssignment {
                    source = assignment.source
                    annotations.addAll(assignment.annotations)
                    lValue = optionalTarget.expression
                    rValue = assignment.rValue
                    augmentedOperation = assignment.augmentedOperation
                }
            components.dataFlowAnalyzer.rebindAssignment(assignment, successAssignment)
            return transformOptionalChainExpression(
                buildOptionalChainExpression {
                    source = optionalTarget.source
                    expression = successAssignment
                },
                data,
            )
        }
        assignment.replaceTypeMismatchOutcome(null)
        val subscriptLValue = assignment.lValue as? CfirSubscriptExpression
        if (subscriptLValue != null) {
            assignment.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
            subscriptLValue.transformReceiver(transformer, ResolutionMode.ReceiverResolution)
            subscriptLValue.transformIndices(transformer, ResolutionMode.ContextIndependent)
            val isArrayRangeSubscript =
                subscriptLValue.receiver.coneTypeOrNull
                    ?.fullyExpandedType(session)
                    ?.arrayElementType != null &&
                    subscriptLValue.indices.any { it is CfirRangeExpression }
            if (assignment.augmentedOperation != null && isArrayRangeSubscript) {
                /*
                 * 官方 AssignExpr 会先判定 Array 的 Range 下标不支持复合 set，
                 * 不会先把 `Array<T> += Array<T>` 作为普通二元运算报告。只解析
                 * 原始右实参，保留其自身诊断，随后由 set 入口生成专用诊断。
                 */
                (assignment.rValue as? CfirFunctionCall)?.argumentList?.transformArguments(
                    transformer,
                    ResolutionMode.ContextIndependent,
                )
            } else {
                assignment.transformRValue(transformer, ResolutionMode.ContextIndependent)
            }

            /*
             * 复合下标赋值的 rValue 会以同一个 subscript 节点作为 operator receiver，
             * 因而上一步已经按 get 语义解析出元素类型。set 调用只验证回写是否合法，
             * 其 Unit 返回类型不能覆盖左值元素类型，否则后续会把 `a[i] += x` 误判为
             * `Unit <op> T`。这与 Kotlin FIR 对 indexed augmented assignment 分离
             * lhsGetCall 和 setCall 的结构一致。
             */
            val compoundElementType = assignment.compoundSubscriptElementTypeOrNull(subscriptLValue)
            val compoundOperationFailed =
                assignment.augmentedOperation != null &&
                    compoundElementType != null &&
                    assignment.rValue.coneTypeOrNull is ConeErrorType
            if (compoundOperationFailed) {
                // get 已成功得到 lhs 元素类型、但 op 失败时，官方只报告 op 的根诊断。
                // 不能再尝试 set 并用其失败覆盖该元素类型，否则错误 collector 会把 op
                // 误判为「错误接收者上的级联」。
                subscriptLValue.replaceConeTypeOrNull(compoundElementType)
            } else {
                resolveSubscriptSetAssignment(assignment, subscriptLValue, data)
                if (compoundElementType != null && subscriptLValue.coneTypeOrNull !is ConeErrorType) {
                    subscriptLValue.replaceConeTypeOrNull(compoundElementType)
                }
            }
            assignment.replaceConeTypeOrNull(builtinTypes.unitType)
            publishAssignmentCanonicalForm(assignment)
            components.dataFlowAnalyzer.exitVariableAssignment(assignment)
            return assignment
        }

        assignment.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        when {
            // 丢弃占位 `_` 作为唯一左值：官方 `WildcardExpr` 不解析名字，也没有可写性或
            // 初始化语义（cjc 实测 `_ = 1 + f()` 零诊断），这里跳过左值解析即可。
            assignment.lValue.isWildcardDiscardTarget() -> {
                Unit
            }

            assignment.lValue is CfirTupleLiteral -> {
                // 多重赋值的左值是**目标集合**而不是读取表达式：官方把 `(t1, ..., tn) = rhs`
                // 脱糖为逐元素单赋值（`Sema/Desugar/DesugarBeforeTypeCheck.cpp` 的
                // `DesugarAssignExprRecursively`），下标槽位只走 `set` 语义，从不作为读取表达式
                // 解析。若在这里按普通表达式求值元组左值，读侧诊断会泄漏到赋值目标上。
                assignment.lValue.resolveAsAssignmentTarget()
            }

            else -> {
                assignment.transformLValue(transformer, ResolutionMode.ContextIndependent)
            }
        }
        val lValueType = assignment.lValue.coneTypeOrNull?.takeUnless { it is ConeErrorType }
        // 复合赋值先独立解析解糖后的 operator call，再由 AssignExpr 层比较其结果与左值。
        // 官方 Sema 也先尝试完整的 operator-overload assignment，再对未重载情形执行
        // compound-assignment precheck。若把左值类型直接传给 operator call，会在候选完成前
        // 丢失真实返回类型，既无法判断非内建左值是否合法，也无法生成专有 TYPE_INCOMPATIBLE。
        val rValueMode =
            when {
                assignment.augmentedOperation != null -> ResolutionMode.ContextIndependent

                // 多重赋值的右值是独立表达式：左值元组类型不是它的目标类型，结构、元数与分量
                // 兼容性由随后的 `firstMultipleAssignmentTypeMismatch` 按 tuple 结构判定。
                // 若把左值元组类型当作期望类型传入，会污染右值内部的调用/字面量解析
                // （例：`f()` 以元组为期望类型时会丢掉 lambda 变量的可调用性）。
                assignment.lValue is CfirTupleLiteral -> ResolutionMode.ContextIndependent

                lValueType != null -> withExpectedType(lValueType)

                else -> ResolutionMode.ContextIndependent
            }
        val ordinaryExpectedType = lValueType.takeUnless { assignment.lValue is CfirTupleLiteral }
        val assignmentRhsRoot = assignment.rValue
        val typeMismatchOutcome =
            context.withAssignmentRhs(
                rootExpression = assignmentRhsRoot,
                expectedType = ordinaryExpectedType,
            ) {
                assignment.transformRValue(transformer, rValueMode)
                recordAssignmentRhsTypeMismatchIfNeeded(
                    expression = assignmentRhsRoot,
                    actualType = assignment.rValue.coneTypeOrNull,
                )
            }
        assignment.rValue.applySingleQuoteStringConversion(lValueType, session)
        val resolvedRValueType = assignment.rValue.coneTypeOrNull
        if (assignment.augmentedOperation == null && ordinaryExpectedType != null && resolvedRValueType != null) {
            context.inferenceSession.addSubtypeConstraintIfCompatible(
                resolvedRValueType,
                ordinaryExpectedType,
                assignment,
            )
        }
        assignment.replaceTypeMismatchOutcome(typeMismatchOutcome)
        val multipleAssignmentMismatch =
            (assignment.lValue as? CfirTupleLiteral)
                ?.let { tupleTarget ->
                    resolveMultipleAssignmentSetCalls(tupleTarget, assignment.rValue)
                    resolvedRValueType?.let { actualType ->
                        tupleTarget.firstMultipleAssignmentTypeMismatch(actualType, assignment.rValue)
                    }
                }
        assignment.replaceConeTypeOrNull(
            when {
                multipleAssignmentMismatch != null -> {
                    ConeErrorType(
                        ConeUnreportedDuplicateDiagnostic(
                            ConeMismatchedTypesMultipleAssignError(
                                expectedType = multipleAssignmentMismatch.expectedType,
                                actualType = multipleAssignmentMismatch.actualType,
                            ),
                        ),
                        delegatedType = builtinTypes.unitType,
                    )
                }

                assignment.lValue is CfirTupleLiteral && resolvedRValueType is ConeErrorType -> {
                    resolvedRValueType.propagatedErrorTypeOrNull() ?: resolvedRValueType
                }

                else -> {
                    builtinTypes.unitType
                }
            },
        )
        components.dataFlowAnalyzer.recordAssignment(assignment)
        publishAssignmentCanonicalForm(assignment)
        completePropertySetter(assignment)
        components.dataFlowAnalyzer.exitVariableAssignment(assignment)
        return assignment
    }

    /** 已选属性声明的访问器直接进入普通候选完成阶段，派生调用不重复加入外层 CFG。 */
    private fun completePropertyAccessor(
        access: CfirNamedAccessExpression,
        accessor: CfirPropertyAccessor,
        arguments: List<CfirExpression>,
        hasSideEffect: Boolean,
        data: ResolutionMode = ResolutionMode.ContextIndependent,
    ): CfirFunctionCall {
        val call =
            buildFunctionCall {
                source = access.source
                explicitReceiver = access.explicitReceiver
                dispatchReceiver = access.dispatchReceiver
                origin =
                    if (access.explicitReceiver is CfirSuperReceiverExpression || access.dispatchReceiver is CfirSuperReceiverExpression) {
                        CfirFunctionCallOrigin.SuperMember
                    } else {
                        CfirFunctionCallOrigin.Regular
                    }
                sourceCallHasSideEffect = hasSideEffect
                calleeReference =
                    buildNamedReference {
                        source = access.calleeReference.source
                        name = Name.identifier(if (accessor.isGetter) "get" else "set")
                    }
                argumentList = buildArgumentList { this.arguments.addAll(arguments) }
            }
        return components.dataFlowAnalyzer.withIsolatedContext {
            val resolved =
                callResolver.resolvePropertyAccessorCallAndSelectCandidate(
                    call,
                    access,
                    accessor,
                    data,
                )
            components.callCompleter.completeCall(resolved, data)
        }
    }

    /**
     * 仅当属性访问已完成候选绑定且非错误引用/错误类型时，才允许进入访问器完成流水线。
     *
     * 例如不可见属性（`CfirResolvedErrorReference`）或类型解析失败的属性访问不会升级为
     * [CfirResolvedAppliedCallableReference]，也不存在可用于推导 getter/setter 接收者的
     * `callableDiscovery`，不能强制送入 [CfirCallResolver.resolvePropertyAccessorCallAndSelectCandidate]。
     */
    private fun propertySymbolForAccessorCompletion(access: CfirNamedAccessExpression): CfirPropertySymbol? {
        if (access.coneTypeOrNull is ConeErrorType) return null
        val symbol =
            when (val reference = access.calleeReference) {
                is CfirNamedReferenceWithCandidate -> reference.candidate.symbol
                is CfirResolvedAppliedCallableReference -> reference.resolvedSymbol.takeIf { reference.callableDiscovery != null }
                else -> null
            }
        return symbol as? CfirPropertySymbol
    }

    internal fun completePropertyGetter(
        access: CfirNamedAccessExpression,
        data: ResolutionMode = ResolutionMode.ContextIndependent,
    ) {
        if (access.resolvedGetterCall != null) return
        val symbol = propertySymbolForAccessorCompletion(access)
        if (symbol == null) {
            if (access.coneTypeOrNull is ConeErrorType) {
                access.replaceResolvedGetterCall(null)
            }
            return
        }
        val getter = symbol.cfir.getter ?: return
        access.replaceResolvedGetterCall(completePropertyAccessor(access, getter, emptyList(), false, data))
    }

    private fun completePropertySetter(assignment: CfirAssignment) {
        assignment.replaceResolvedSetterCall(null)
        val access = assignment.lValue as? CfirNamedAccessExpression ?: return
        val symbol = propertySymbolForAccessorCompletion(access) ?: return
        val setter = symbol.cfir.setter ?: return
        if (assignment.rValue.coneTypeOrNull is ConeErrorType) return
        assignment.replaceResolvedSetterCall(
            completePropertyAccessor(access, setter, listOf(assignment.rValue), assignment.augmentedOperation != null),
        )
    }

    /** 原复合语法留给诊断；完成的 native 运算身份与映射由共享赋值解析一次发布。 */
    internal fun publishAssignmentCanonicalForm(assignment: CfirAssignment) {
        val operation = assignment.augmentedOperation
        if (operation == null) return
        assignment.replaceOperation(CfirSourceOperator.ASSIGN)
        assignment.replaceIsCompound(false)
        val call = assignment.rValue as? CfirFunctionCall ?: return
        if (call.coneTypeOrNull is ConeErrorType) return
        val reference = call.calleeReference
        if (reference !is CfirResolvedNamedReference && reference !is CfirResolvedBuiltinOperatorReference) return
        val receiver = checkNotNull(call.explicitReceiver ?: call.dispatchReceiver)
        val argumentTypes = call.argumentList.arguments.map { checkNotNull(it.coneTypeOrNull).fullyExpandedType(session) }
        val match = BuiltinPrimitiveOperators.resolve(operation, receiver.coneTypeOrNull?.fullyExpandedType(session), argumentTypes)
        if (match != null) {
            assignment.replaceOperation(compoundAssignmentOperator(operation))
            assignment.replaceIsCompound(true)
        }
        val target = assignment.lValue
        val mapped = mutableListOf<CfirExpression>()
        when (target) {
            is CfirSubscriptExpression -> {
                target.receiver.replaceMappedExpression(target.receiver)
                target.indices.forEach { it.replaceMappedExpression(it) }
                mapped += target.receiver
                mapped += target.indices
            }

            is CfirNamedAccessExpression -> {
                val property = (target.calleeReference as? CfirResolvedNamedReference)?.resolvedSymbol is CfirPropertySymbol
                val origin = if (property) target.explicitReceiver else target.takeUnless { assignment.isCompound }
                origin?.replaceMappedExpression(origin)
                origin?.let(mapped::add)
            }
        }
        if (mapped.isEmpty()) return
        val operatorReceiver = checkNotNull(call.explicitReceiver ?: call.dispatchReceiver)
        if (operatorReceiver !== target) return
        // PARTIAL 只发布已经确定的运算形态；读侧复制等待所有真实语义调用完成。
        // 最终 writer 在同一 owner 的完成边界再次发布，不把 pending Candidate 输入复制器。
        val visited = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<CfirElement, Boolean>())
        var hasPendingCall = false
        target.accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (!visited.add(element) || element is CfirControlFlowGraphReference) return
                    if (element is CfirNamedReferenceWithCandidateBase) hasPendingCall = true
                    element.acceptSourceChildren(this)
                }
            },
        )
        if (hasPendingCall) return
        val copy = copyCompoundReadTarget(target)
        when (copy) {
            is CfirSubscriptExpression -> {
                copy.receiver.replaceMappedExpression((target as CfirSubscriptExpression).receiver)
                copy.indices.zip(target.indices).forEach { (clone, original) -> clone.replaceMappedExpression(original) }
            }

            is CfirNamedAccessExpression -> {
                val original = target as CfirNamedAccessExpression
                if (original.resolvedGetterCall != null) {
                    copy.explicitReceiver?.replaceMappedExpression(original.explicitReceiver)
                } else if (!assignment.isCompound) {
                    copy.replaceMappedExpression(original)
                }
            }
        }
        call.replaceExplicitReceiver(copy)
        if (call.dispatchReceiver === target) call.replaceDispatchReceiver(copy)
    }

    /** 读侧复制复用正式拥有图复制器；外部声明和类型身份保留，只有定位表达式产生新节点。 */
    private fun copyCompoundReadTarget(target: CfirExpression): CfirExpression {
        val attributes =
            object : CfirOwnedAttributeRemapper {
                override fun collectOwnedChildren(
                    key: String,
                    value: Any,
                    visit: (CfirElement) -> Unit,
                ): Unit = error("Compound locator cannot own undeclared declaration metadata: $key")

                override fun copyAttribute(
                    key: String,
                    value: Any,
                    context: CfirOwnedGraphCopyContext,
                ): Any = error("Compound locator cannot copy undeclared declaration metadata: $key")
            }
        val remapper =
            object : CfirTypeRefRemapper {
                override fun remapType(
                    type: ConeCangJieType,
                    context: CfirOwnedGraphCopyContext,
                ): ConeCangJieType = type

                // 左值定位克隆仍在同一函数/session 内，所有成员发现 scope 均为域外借用对象。
                override fun remapScope(
                    scope: org.cangnova.cangjie.cfir.scopes.CfirScope,
                    context: CfirOwnedGraphCopyContext,
                ): org.cangnova.cangjie.cfir.scopes.CfirScope = scope
            }
        return deepCopyOwnedGraphs(listOf(target), remapper, attributes).getCopied(target)
    }

    private fun compoundAssignmentOperator(operation: Name): CfirSourceOperator =
        when (operation) {
            OperatorNameConventions.PLUS -> CfirSourceOperator.ADD_ASSIGN
            OperatorNameConventions.MINUS -> CfirSourceOperator.SUBTRACT_ASSIGN
            OperatorNameConventions.TIMES -> CfirSourceOperator.MULTIPLY_ASSIGN
            OperatorNameConventions.DIV -> CfirSourceOperator.DIVIDE_ASSIGN
            OperatorNameConventions.REM -> CfirSourceOperator.REMAINDER_ASSIGN
            OperatorNameConventions.EXPONENTIATION -> CfirSourceOperator.POWER_ASSIGN
            OperatorNameConventions.LEFT_SHIFT -> CfirSourceOperator.SHIFT_LEFT_ASSIGN
            OperatorNameConventions.RIGHT_SHIFT -> CfirSourceOperator.SHIFT_RIGHT_ASSIGN
            OperatorNameConventions.AND -> CfirSourceOperator.BIT_AND_ASSIGN
            OperatorNameConventions.OR -> CfirSourceOperator.BIT_OR_ASSIGN
            OperatorNameConventions.XOR -> CfirSourceOperator.BIT_XOR_ASSIGN
            OperatorNameConventions.ANDAND -> CfirSourceOperator.LOGICAL_AND_ASSIGN
            OperatorNameConventions.OROR -> CfirSourceOperator.LOGICAL_OR_ASSIGN
            else -> error("Invalid compound assignment operation: $operation")
        }

    /**
     * 按多重赋值解糖后的目标顺序检查 tuple 结构、元数和分量兼容性。
     *
     * RHS 已在进入该函数前完整完成解析；这里只分类首个失败，不改变求值顺序。
     * 嵌套 tuple 递归保持相同规则，下划线目标不要求分量类型。
     */
    private fun CfirExpression.firstMultipleAssignmentTypeMismatch(
        actualType: ConeCangJieType,
        actualExpression: CfirExpression? = null,
    ): MultipleAssignmentTypeMismatch? {
        if (actualType is ConeErrorType) return null
        if (isMultipleAssignmentDiscardTarget()) return null

        val expectedType = coneTypeOrNull ?: return null
        if (expectedType is ConeErrorType) {
            return MultipleAssignmentTypeMismatch(expectedType, actualType)
        }

        if (this is CfirTupleLiteral) {
            val expandedActualType = actualType.fullyExpandedType()
            val actualElementTypes =
                (expandedActualType as? ConeTupleType)?.elementTypes
                    ?: return MultipleAssignmentTypeMismatch(expectedType, actualType)
            if (elements.size != actualElementTypes.size) {
                return MultipleAssignmentTypeMismatch(expectedType, actualType)
            }
            for (index in elements.indices) {
                elements[index]
                    .firstMultipleAssignmentTypeMismatch(
                        actualElementTypes[index],
                        (actualExpression as? CfirTupleLiteral)?.elements?.getOrNull(index),
                    )?.let { return it }
            }
            return null
        }

        // 官方对元组下标目标（IsAssignableSubscriptExpr 的 isTupleAccess 分支）只报
        // "tuple element 不可赋值"，且该槽位不计入多重赋值的结构比对——对应
        // CheckMatchOfDimensionAndTypes 里 tysOfExpr 的 IsTyCorrect 逃逸。
        if (isTupleElementAssignmentTarget()) return null

        val setterExpectedType =
            (this as? CfirSubscriptExpression)
                ?.resolvedSetCall
                ?.argumentList
                ?.let { it as? CfirResolvedArgumentList }
                ?.mapping
                ?.values
                ?.lastOrNull()
                ?.returnTypeRef
                ?.coneTypeOrNull
        val expandedExpectedType = (setterExpectedType ?: expectedType).fullyExpandedType()
        val expandedActualType = actualType.fullyExpandedType()
        return if (
            AbstractTypeChecker.isSubtypeOf(
                session.typeContext,
                expandedActualType,
                expandedExpectedType,
            ) == true
        ) {
            null
        } else {
            MultipleAssignmentTypeMismatch(expectedType, actualType)
        }
    }

    /**
     * 按“赋值目标”语义解析多重赋值的左值子树。
     *
     * 官方把 `(t1, ..., tn) = rhs` 展开成逐元素的单赋值后再合成
     * （`Sema/Desugar/DesugarBeforeTypeCheck.cpp` 的 `DesugarAssignExprRecursively`），
     * 所以每个槽位只承担**写入**语义：
     *
     * - 元组槽位递归到叶子，并按叶子的写入类型重建元组类型；
     * - 丢弃占位 `_` 不参与名称解析（官方 `WildcardExpr` 同样没有可解析的名字），
     *   它的“不受分量类型约束”由 [firstMultipleAssignmentTypeMismatch] 负责；
     * - 下标槽位只解析接收者与下标，`set` 语义留到右值就绪后由
     *   [resolveMultipleAssignmentSetCalls] 完成，避免解析成读取表达式；
     * - 其余槽位（名称、成员、可选链）按普通写目标解析，可写性由检查器阶段判定。
     */
    private fun CfirExpression.resolveAsAssignmentTarget(): CfirExpression {
        if (isMultipleAssignmentDiscardTarget()) return this
        when (this) {
            is CfirTupleLiteral -> {
                val elements =
                    this.elements as? MutableList<CfirExpression>
                        ?: error("CfirTupleLiteral elements must be mutable during body resolve")
                for (index in elements.indices) {
                    elements[index] = elements[index].resolveAsAssignmentTarget()
                }
                replaceConeTypeOrNull(
                    ConeTupleType(
                        elements.map { it.coneTypeOrNull ?: errorType("unresolved multiple-assignment target") },
                    ),
                )
            }

            is CfirSubscriptExpression -> {
                transformReceiver(transformer, ResolutionMode.ReceiverResolution)
                transformIndices(transformer, ResolutionMode.ContextIndependent)
            }

            else -> {
                transform(transformer, ResolutionMode.ContextIndependent)
            }
        }
        return this
    }

    /** Resolve user `set` operators for subscript leaves inside a multiple assignment. */
    private fun resolveMultipleAssignmentSetCalls(
        target: CfirExpression,
        value: CfirExpression,
    ) {
        when (target) {
            is CfirTupleLiteral -> {
                target.elements.forEachIndexed { index, element ->
                    value
                        .takeIf { it is CfirTupleLiteral }
                        ?.let { it as CfirTupleLiteral }
                        ?.elements
                        ?.getOrNull(index)
                        ?.let { resolveMultipleAssignmentSetCalls(element, it) }
                }
            }

            is CfirSubscriptExpression -> {
                if (target.resolvedSetCall != null) return
                resolveSubscriptSetAssignment(
                    buildAssignment {
                        source = target.source
                        lValue = target
                        rValue = value
                    },
                    target,
                    ResolutionMode.ContextIndependent,
                )
                // 写入类型（`set` 的 `value!` 形参类型）是槽位在多重赋值比对中的期望类型：
                // 官方 `CheckMatchOfDimensionAndTypes` 比较的正是脱糖后单赋值左值的类型。
                // `set` 失败时保留其错误类型，供结构比对生成整条赋值的诊断。
                target.replaceConeTypeOrNull(
                    target.setterValueTypeOrNull() ?: target.coneTypeOrNull,
                )
            }

            is CfirNamedAccessExpression -> {
                val property = propertySymbolForAccessorCompletion(target) ?: return
                val setter = property.cfir.setter ?: return
                if (value.coneTypeOrNull is ConeErrorType) return
                // 原 tuple RHS 分量与属性叶子一一对应，写回由同一已完成访问器调用表示。
                val assignment =
                    buildAssignment {
                        source = target.source
                        lValue = target
                        rValue = value
                        coneTypeOrNull = builtinTypes.unitType
                    }
                assignment.replaceResolvedSetterCall(completePropertyAccessor(target, setter, listOf(value), false))
                target.replaceResolvedMultipleWrite(assignment)
            }

            else -> {
                Unit
            }
        }
    }

    /**
     * 取得下标槽位 `set` 解析成功后的写入类型。
     *
     * `set(receiver, index..., value)` 的最后一个实参就是被写入的值，其在已解析实参映射中的
     * 期望类型即该槽位接受的类型。
     */
    private fun CfirSubscriptExpression.setterValueTypeOrNull(): ConeCangJieType? =
        resolvedSetCall
            ?.argumentList
            ?.let { it as? CfirResolvedArgumentList }
            ?.mapping
            ?.values
            ?.lastOrNull()
            ?.returnTypeRef
            ?.coneTypeOrNull

    /** 判断当前目标是否为多重赋值中的丢弃占位 `_`。 */
    private fun CfirExpression.isMultipleAssignmentDiscardTarget(): Boolean {
        val access = this as? CfirQualifiedAccessExpression ?: return false
        val reference = access.calleeReference as? CfirNamedReference ?: return false
        return reference.name.asString() == "_"
    }

    /** 判断槽位是否为元组下标目标：官方只报左值合法性，不参与结构比对。 */
    private fun CfirExpression.isTupleElementAssignmentTarget(): Boolean {
        val subscript = this as? CfirSubscriptExpression ?: return false
        return subscript.receiver.coneTypeOrNull?.fullyExpandedType() is ConeTupleType
    }

    /** 判断左值是否为丢弃占位 `_`（既覆盖元组槽位，也覆盖 `_ = rhs` 的唯一左值）。 */
    private fun CfirExpression.isWildcardDiscardTarget(): Boolean = isMultipleAssignmentDiscardTarget()

    /**
     * 取得复合下标赋值中已经按 get 语义解析出的元素类型。
     *
     * raw builder 使用 operator call 表示 `a[i] <op>= value`，并把同一个 subscript
     * 节点作为 call receiver；普通 `a[i] = value` 不满足该结构，因此不会误入。
     */
    private fun CfirAssignment.compoundSubscriptElementTypeOrNull(subscriptExpression: CfirSubscriptExpression): ConeCangJieType? {
        val operatorCall = rValue as? CfirFunctionCall ?: return null
        if (operatorCall.origin != CfirFunctionCallOrigin.Operator) return null
        if (operatorCall.source != source) return null
        val operatorReceiver = operatorCall.explicitReceiver as? CfirSubscriptExpression ?: return null
        if (operatorReceiver !== subscriptExpression && operatorReceiver.source != subscriptExpression.source) return null
        return operatorReceiver.coneTypeOrNull?.takeUnless { it is ConeErrorType }
    }

    // ── Tuple / Array / String Literals ──────────────────────────────────────

    /** 解析 tuple 字面量，并按元素的解析后类型构造 [ConeTupleType]。 */
    override fun transformTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: ResolutionMode,
    ): CfirExpression {
        tupleLiteral.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        components.dataFlowAnalyzer.enterTupleLiteral(tupleLiteral)
        val expectedTupleType = data.expectedTypeOrNull?.tupleLiteralTargetTypeOrNull(session)
        val expectedElementTypes = expectedTupleType?.elementTypes
        val elements =
            tupleLiteral.elements as? MutableList<CfirExpression>
                ?: error("CfirTupleLiteral elements must be mutable during body resolve")
        for (index in elements.indices) {
            val elementMode =
                elements[index].literalElementResolutionMode(
                    expectedElementTypes?.getOrNull(index)?.takeUnless { it is ConeErrorType },
                    data,
                )
            elements[index] = elements[index].transform(transformer, elementMode)
            components.dataFlowAnalyzer.exitTupleLiteralElement(tupleLiteral, index, elements[index])
        }
        val elementTypes =
            tupleLiteral.elements.map {
                it.coneTypeOrNull ?: errorType("unresolved element")
            }
        val targetTypeIsUsable =
            expectedTupleType != null &&
                expectedTupleType.elementTypes.size == elementTypes.size &&
                elementTypes.indices.all { index ->
                    val elementType = elementTypes[index]
                    val expectedElementType = expectedTupleType.elementTypes[index]
                    elementType !is ConeErrorType &&
                        expectedElementType !is ConeErrorType &&
                        (
                            AbstractTypeChecker.equalTypes(session.typeContext, elementType, expectedElementType) ||
                                AbstractTypeChecker.isSubtypeOf(
                                    session.typeContext,
                                    elementType,
                                    expectedElementType,
                                ) == true
                        )
                }
        val resultType = if (targetTypeIsUsable) expectedTupleType else ConeTupleType(elementTypes)
        recordAssignmentRhsTypeMismatchIfNeeded(tupleLiteral, resultType)
        tupleLiteral.replaceConeTypeOrNull(resultType)
        components.dataFlowAnalyzer.exitTupleLiteral(tupleLiteral)
        return tupleLiteral
    }

    /**
     * 嵌套字面量保留父容器的目标等待状态；普通元素先综合出供数组 Join 使用的值类型。
     * lambda 有自己的 synthetic call 完成入口，不能无主地挂起后让数组失去元素类型。
     */
    private fun CfirExpression.literalElementResolutionMode(
        expectedType: ConeCangJieType?,
        outerMode: ResolutionMode,
    ): ResolutionMode =
        when {
            expectedType != null -> {
                withExpectedType(expectedType)
            }

            this is CfirWrappedExpression -> {
                expression.literalElementResolutionMode(null, outerMode)
            }

            !outerMode.forceFullCompletion && this is CfirLiteralExpression &&
                kind in setOf(CfirLiteralKind.INT, CfirLiteralKind.FLOAT) && explicitNumericLiteralType() == null -> {
                ResolutionMode.ContextDependent
            }

            !outerMode.forceFullCompletion && (this is CfirArrayLiteral || this is CfirTupleLiteral) -> {
                ResolutionMode.ContextDependent
            }

            else -> {
                ResolutionMode.ContextIndependent
            }
        }

    /**
     * 解析数组字面量并推断 `Array<T>` 或 `VArray<T, N>` 类型。
     *
     * 当外层 expected type 提供元素类型时，会把该类型下推到每个元素并在元素级报告不匹配；
     * 没有 expected type 时通过元素公共父类型推断，无法形成可接受公共类型则产生数组字面量错误。
     */
    override fun transformArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: ResolutionMode,
    ): CfirExpression {
        val expectedType = data.expectedTypeOrNull?.fullyExpandedType()
        val expectedElementType = expectedType?.arrayLiteralElementType
        // InvalidTy 可能包在已解析的外层类型或 typealias 展开结果中；这时数组字面量只能
        // 独立恢复自身类型，不能因为无效 target 没有元素类型而派生 TYPE_MISMATCH。
        if (expectedType?.containsErrorType() == true) {
            arrayLiteral.transformChildren(transformer, ResolutionMode.ContextIndependent)
            if (arrayLiteral.coneTypeOrNull == null) {
                arrayLiteral.replaceConeTypeOrNull(
                    arrayLiteral.constructArrayTypeFromElements(),
                )
            }
            return arrayLiteral
        }

        if (expectedType != null && expectedElementType == null) {
            arrayLiteral.transformChildren(transformer, ResolutionMode.ContextIndependent)
            val actualType = arrayLiteral.constructArrayTypeFromElements()
            recordAssignmentRhsTypeMismatchIfNeeded(arrayLiteral, actualType)
            return if (context.assignmentExpectedTypeForRoot(arrayLiteral) != null && actualType !is ConeErrorType) {
                // assignment frame 负责根诊断；节点保留失效前类型，避免通用错误节点
                // collector 再次报告同一个类型不匹配。
                arrayLiteral.replaceConeTypeOrNull(actualType)
                arrayLiteral
            } else {
                val mismatch =
                    arrayLiteral.asTypeMismatchExpression(
                        expectedType = expectedType,
                        actualType = actualType,
                    )
                mismatch
            }
        }

        val elementResolutionMode = expectedElementType?.let(::withExpectedType) ?: ResolutionMode.ContextIndependent
        val resolvedArrayLiteral =
            if (
                expectedElementType != null &&
                components.context.shouldShortCircuitOverloadByLambdaTargetChecks()
            ) {
                val trialResult =
                    arrayLiteral.transformElementsForOverloadByLambdaCandidateTrial(
                        expectedElementType,
                        elementResolutionMode,
                    )
                if (trialResult.stoppedOnFailure) return trialResult.arrayLiteral
                trialResult.arrayLiteral
            } else {
                arrayLiteral.transformAnnotations(transformer, elementResolutionMode)
                arrayLiteral.replaceElementsIfNeeded(
                    arrayLiteral.elements.map { element ->
                        element.transform<CfirExpression, ResolutionMode>(
                            transformer,
                            element.literalElementResolutionMode(expectedElementType, data),
                        )
                    },
                )
            }
        resolvedArrayLiteral.ensureQuoteElementTypes()

        val assignmentRootActualType =
            resolvedArrayLiteral.actualArrayTypeBeforeExpectedElementFailure(
                expectedType = expectedType,
            )
        val hasExpectedElementTypeMismatch =
            expectedElementType != null &&
                resolvedArrayLiteral.elements.any { element ->
                    val actualType = element.coneTypeOrNull
                    actualType != null &&
                        actualType !is ConeErrorType &&
                        !actualType.isCompatibleWith(expectedElementType)
                }
        if (assignmentRootActualType != null && context.assignmentExpectedTypeForRoot(arrayLiteral) != null) {
            recordAssignmentRhsTypeMismatchIfNeeded(arrayLiteral, assignmentRootActualType)
            val assignmentExpectedType = context.assignmentExpectedTypeForRoot(arrayLiteral)
            if (assignmentExpectedType != null &&
                !hasExpectedElementTypeMismatch &&
                AbstractTypeChecker.isSubtypeOf(
                    session.typeContext,
                    assignmentRootActualType,
                    assignmentExpectedType,
                ) != true
            ) {
                // 外层 assignment 负责该根类型不匹配；不要再制造子元素诊断，
                // 以免掩盖官方根 Check 的结果。
                resolvedArrayLiteral.replaceConeTypeOrNull(assignmentRootActualType)
                return resolvedArrayLiteral
            }
        }

        val arrayLiteralWithElementDiagnostics =
            if (expectedElementType != null) {
                resolvedArrayLiteral.withElementTypeDiagnostics(expectedElementType)
            } else {
                resolvedArrayLiteral
            }

        /*
         * 数组元素内部已有解析根错误时，数组仍需保留可恢复的目标 Array/VArray 形状，
         * 但其顶层类型必须继续是 error type。否则元素错误被下面的类型收集过滤后，外层
         * constructor/call 会把数组当作正常实参并派生新的候选或类型诊断。
         */
        val nestedElementDiagnostic =
            arrayLiteralWithElementDiagnostics.elements
                .firstNotNullOfOrNull { element -> element.rootErrorDiagnosticOrNull() }
                ?.unwrapUnreportedDuplicate()
        if (nestedElementDiagnostic != null) {
            val delegatedArrayType =
                expectedElementType?.let { elementType ->
                    constructArrayLiteralType(
                        expectedType,
                        elementType,
                        arrayLiteralWithElementDiagnostics.elements.size,
                    )
                }
            arrayLiteralWithElementDiagnostics.replaceConeTypeOrNull(
                ConeErrorType(
                    ConeUnreportedDuplicateDiagnostic(nestedElementDiagnostic),
                    delegatedType = delegatedArrayType,
                ),
            )
            return arrayLiteralWithElementDiagnostics
        }

        if (expectedElementType == null && data.forceFullCompletion) {
            // 官方 SynArrayLit 对每个已综合元素执行 ReplaceIdealTy，再构造标准库 Array struct。
            // 调用实参的 ContextDependent 阶段仍需等待 Collection/Iterable 等形参提供元素目标。
            for (element in arrayLiteralWithElementDiagnostics.elements) {
                element.coneTypeOrNull?.let { type ->
                    element.replaceConeTypeOrNull(IdealTypeResolver.replaceIdealTypes(type))
                }
            }
        }
        val elementTypes =
            arrayLiteralWithElementDiagnostics.elements
                .mapNotNull { it.coneTypeOrNull }
                .filterNot { it is ConeErrorType }
        val elementType = expectedElementType ?: arrayLiteralWithElementDiagnostics.inferredElementTypeOrNull(elementTypes)

        if (elementType == null) {
            if (elementTypes.isEmpty()) {
                arrayLiteralWithElementDiagnostics.replaceConeTypeOrNull(
                    errorType("array literal type cannot be inferred", DiagnosticKind.EmptyArrayLiteralTypeUndefined),
                )
                return arrayLiteralWithElementDiagnostics
            }
            return arrayLiteralWithElementDiagnostics.asInconsistentElementTypeExpression()
        }
        arrayLiteralWithElementDiagnostics.replaceConeTypeOrNull(
            constructArrayLiteralType(expectedType, elementType, arrayLiteralWithElementDiagnostics.elements.size),
        )
        return arrayLiteralWithElementDiagnostics
    }

    /** 在数组元素被 expected-type 包装成错误节点前保留数组根的实际推断类型。 */
    private fun CfirArrayLiteral.actualArrayTypeBeforeExpectedElementFailure(expectedType: ConeCangJieType?): ConeCangJieType? {
        val elementTypes =
            elements
                .mapNotNull { it.coneTypeOrNull }
                .filterNot { it is ConeErrorType }
        val elementType = inferredElementTypeOrNull(elementTypes) ?: return null
        return constructArrayLiteralType(expectedType, elementType, elements.size)
    }

    /**
     * overload-by-lambda rollback 试跑中的目标类型数组检查。
     *
     * 官方 `ChkArrayLit` 在第一个目标元素检查失败后停止。这里仅在 speculative 候选试跑中
     * 采用同样的首个失败点短路；普通路径和最终选中候选仍走完整 `transformChildren`。
     */
    private fun CfirArrayLiteral.transformElementsForOverloadByLambdaCandidateTrial(
        expectedElementType: ConeCangJieType,
        elementResolutionMode: ResolutionMode,
    ): ArrayLiteralCandidateTrialResult {
        transformAnnotations(transformer, elementResolutionMode)

        val checkedElements = elements.toMutableList()
        for (index in checkedElements.indices) {
            val transformedElement =
                checkedElements[index].transform<CfirExpression, ResolutionMode>(
                    transformer,
                    elementResolutionMode,
                )
            val actualType = transformedElement.coneTypeOrNull
            val elementToStore =
                if (
                    actualType != null &&
                    actualType !is ConeErrorType &&
                    !actualType.isCompatibleWith(expectedElementType)
                ) {
                    transformedElement.asTypeMismatchExpression(expectedElementType, actualType)
                } else {
                    transformedElement
                }
            checkedElements[index] = elementToStore

            val shouldStop =
                elementToStore !== transformedElement ||
                    transformedElement.hasOverloadByLambdaArrayElementFailure()
            if (shouldStop) {
                components.context.reportOverloadByLambdaCandidateDiagnostic(ErrorTypeInArguments)
                val failedArrayLiteral = replaceElementsIfNeeded(checkedElements)
                failedArrayLiteral.replaceConeTypeOrNull(
                    errorType("array literal element type mismatch", DiagnosticKind.Other),
                )
                return ArrayLiteralCandidateTrialResult(failedArrayLiteral, stoppedOnFailure = true)
            }
        }

        return ArrayLiteralCandidateTrialResult(
            replaceElementsIfNeeded(checkedElements),
            stoppedOnFailure = false,
        )
    }

    /** 判断已解析数组元素是否已经足以判定当前 OBL 试跑候选失败。 */
    private fun CfirExpression.hasOverloadByLambdaArrayElementFailure(): Boolean =
        coneTypeOrNull is ConeErrorType ||
            rootErrorDiagnosticOrNull() != null ||
            hasErrorCalleeReferenceOrFailedCandidate() ||
            components.context.hasCurrentShortCircuitableOverloadByLambdaCandidateFailure() ||
            components.context.hasCurrentInferenceSessionContradiction()

    /** 递归查找元素树中已经解析出的错误引用或失败候选引用。 */
    private fun CfirExpression.hasErrorCalleeReferenceOrFailedCandidate(): Boolean {
        var result = false
        accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (result) return
                    val reference = (element as? CfirResolvable)?.calleeReference
                    when (reference) {
                        is CfirErrorNamedReference -> {
                            result = true
                            return
                        }

                        is CfirNamedReferenceWithCandidate -> {
                            if (!reference.candidate.isSuccessful) {
                                result = true
                                return
                            }
                        }

                        else -> {
                            Unit
                        }
                    }
                    element.acceptChildren(this)
                }
            },
        )
        return result
    }

    /**
     * 数组元素类型收集前确保 quote 元素已经完成类型合成。
     */
    private fun CfirArrayLiteral.ensureQuoteElementTypes() {
        elements.forEach { element ->
            if (element is CfirQuoteExpression && element.coneTypeOrNull == null) {
                element.ensureQuoteExpressionType()
            }
        }
    }

    /**
     * 按 expected element type 为数组字面量元素补充类型不匹配错误节点。
     *
     * 已经是错误类型或缺失类型的元素保持原样，避免在同一元素上重复诊断。
     */
    private fun CfirArrayLiteral.withElementTypeDiagnostics(expectedElementType: ConeCangJieType): CfirArrayLiteral {
        val checkedElements =
            elements.map { element ->
                val actualType = element.coneTypeOrNull
                if (actualType == null || actualType is ConeErrorType ||
                    actualType.isCompatibleWith(expectedElementType)
                ) {
                    element
                } else {
                    element.asTypeMismatchExpression(expectedElementType, actualType)
                }
            }
        return replaceElementsIfNeeded(checkedElements)
    }

    /**
     * 从数组元素类型集合推断可接受的数组元素类型。
     *
     * 推断结果会先消解 ideal type，再过滤掉只能退到不可见/过宽 `Any` 的组合。
     */
    private fun CfirArrayLiteral.inferredElementTypeOrNull(elementTypes: List<ConeCangJieType>): ConeCangJieType? {
        if (elementTypes.all { it is ConePrimitiveType } && !elementTypes.haveUniformPrimitiveArrayElementTypes()) {
            return null
        }
        elementTypes.firstOrNull()?.let { firstType ->
            if (elementTypes.all { it == firstType }) {
                return IdealTypeResolver.resolveIfIdeal(firstType)
            }
        }
        val commonType = session.typeContext.commonSuperTypeOrNull(elementTypes) ?: return null
        val resolvedType = IdealTypeResolver.resolveIfIdeal(commonType)
        return resolvedType.takeIf { it.isAcceptableInferredArrayElementType(elementTypes) }
    }

    /**
     * 判断只含 primitive 的数组元素是否能按同一具体类型解释。
     *
     * primitive 在公共父类型计算中会通过标准库接口产生交叉类型，但这不是仓颉
     * `SynArrayLit` 可接受的元素类型。IdealInt/IdealFloat 只允许与对应的具体
     * 数值类型合并；不同的具体 primitive 必须保留数组字面量不一致错误。
     */
    private fun List<ConeCangJieType>.haveUniformPrimitiveArrayElementTypes(): Boolean {
        val kinds = map { (it as ConePrimitiveType).kind }
        val concreteKinds = kinds.filterNot { it.isIdeal }.distinct()
        if (concreteKinds.size > 1) return false
        val concreteKind = concreteKinds.singleOrNull() ?: return kinds.distinct().size == 1
        return kinds.all { kind ->
            kind == concreteKind ||
                kind == PrimitiveTypeKind.IDEAL_INT && concreteKind.isInteger ||
                kind == PrimitiveTypeKind.IDEAL_FLOAT && concreteKind.isFloat
        }
    }

    /**
     * `JoinAsVisibleTy` 失败不能被 `Any` 顶类型吞掉。
     *
     * 仓颉官方数组字面量推断要求元素类型存在可见公共父类型；纯值类型/基本类型组合
     * 只能退化到 `Any` 时，应报告元素类型不一致，而不是推断为 `Array<Any>`。
     */
    private fun ConeCangJieType.isAcceptableInferredArrayElementType(elementTypes: List<ConeCangJieType>): Boolean {
        if (!isAnyType()) return true
        return elementTypes.any { it is ConeClassLikeType && !it.isAnyType() }
    }

    /** 判断类型是否是仓颉顶层 `Any`，用于数组公共元素类型过滤。 */
    private fun ConeCangJieType.isAnyType(): Boolean = this === ConeAnyType || (this is ConeClassLikeType && classId == StdlibClassIds.Any)

    /**
     * 在数组元素列表发生改变时构造拷贝；未改变时复用原字面量节点。
     *
     * 这避免纯检查路径不必要地替换 CFIR 节点，同时保证错误元素包装能写回树。
     */
    private fun CfirArrayLiteral.replaceElementsIfNeeded(newElements: List<CfirExpression>): CfirArrayLiteral {
        if (newElements == elements) return this
        return buildArrayLiteralCopy(this) {
            elements.clear()
            elements.addAll(newElements)
        }
    }

    /** 判断实际类型是否可以作为 expected type 的元素值使用。 */
    private fun ConeCangJieType.isCompatibleWith(expectedType: ConeCangJieType): Boolean =
        AbstractTypeChecker.equalTypes(session.typeContext, this, expectedType) ||
            AbstractTypeChecker.isSubtypeOf(session.typeContext, this, expectedType)

    /** 将普通表达式包装成携带类型不匹配诊断的错误表达式。 */
    private fun CfirExpression.asTypeMismatchExpression(
        expectedType: ConeCangJieType,
        actualType: ConeCangJieType,
    ): CfirErrorExpression =
        buildErrorExpression {
            source = this@asTypeMismatchExpression.source
            diagnostic = ConeTypeMismatchError(expectedType, actualType)
            nonExpressionElement = this@asTypeMismatchExpression
        }

    /** 为无法推断出统一元素类型的数组字面量构造错误表达式。 */
    private fun CfirArrayLiteral.asInconsistentElementTypeExpression(): CfirErrorExpression =
        buildErrorExpression {
            source = this@asInconsistentElementTypeExpression.source
            diagnostic = ConeInconsistentArrayLiteralElementTypeError()
        }

    /**
     * 在没有 expected type 时，根据当前元素类型合成数组类型。
     *
     * 该函数用于错误恢复路径，因此无法得到公共父类型时会返回携带简单诊断的错误元素类型。
     */
    private fun CfirArrayLiteral.constructArrayTypeFromElements(): ConeCangJieType {
        val elementType =
            elements
                .mapNotNull { it.coneTypeOrNull }
                .filterNot { it is ConeErrorType }
                .let { session.typeContext.commonSuperTypeOrNull(it) }
                ?: ConeErrorType(ConeSimpleDiagnostic("array literal element type"))
        return constructArrayType(elementType)
    }

    /** 构造标准库 `Array<elementType>` 类型。 */
    private fun constructArrayType(elementType: ConeCangJieType): ConeCangJieType = session.constructStandardArrayType(elementType)

    /**
     * 根据 expected type 和元素个数构造数组字面量最终类型。
     *
     * expected type 为 `VArray` 时保留其属性并把 size 固定为字面量元素个数；
     * 其他情况按普通 `Array<T>` 处理。
     */
    private fun constructArrayLiteralType(
        expectedType: ConeCangJieType?,
        elementType: ConeCangJieType,
        elementCount: Int,
    ): ConeCangJieType =
        when (expectedType) {
            is ConeVArrayType -> {
                ConeVArrayType(
                    elementType = elementType,
                    size = elementCount.toLong(),
                    attributes = expectedType.attributes,
                )
            }

            is ConeStructType -> {
                if (expectedType.classId == StdlibClassIds.Array) {
                    ConeStructType(expectedType.lookupTag, listOf(elementType), expectedType.attributes)
                } else {
                    constructArrayType(elementType)
                }
            }

            else -> {
                constructArrayType(elementType)
            }
        }

    /**
     * 解析字符串插值表达式，子表达式独立解析，整体类型固定为标准库 `String`。
     *
     * 官方 `SynLitConstStringExpr` 会综合每个插值块并要求 `${expr}` 的类型满足
     * `core.ToString`。这里把同一语义作为 PCLA 约束写入当前推断会话，使
     * `{ x => "${x}" }`、`{ g => "${g(0)}" }` 这类无上下文 lambda 能通过插值
     * 语法反推出参数和嵌套函数返回边界。
     */
    override fun transformStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: ResolutionMode,
    ): CfirExpression {
        stringInterpolation.transformChildren(transformer, ResolutionMode.ContextIndependent)
        stringInterpolation.addStringInterpolationToStringConstraints()
        val stringType = stdlibStringType()
        val partErrorType =
            stringInterpolation.parts.firstNotNullOfOrNull { part ->
                part.coneTypeOrNull?.propagatedErrorTypeOrNull()
            }
        stringInterpolation.replaceConeTypeOrNull(
            partErrorType?.withStringInterpolationDelegatedType(stringType) ?: stringType,
        )
        return stringInterpolation
    }

    /**
     * 插值字符串的局部错误应让整个表达式成为错误类型，同时保留 String 的近似结果类型。
     */
    private fun ConeErrorType.withStringInterpolationDelegatedType(stringType: ConeCangJieType): ConeErrorType =
        ConeErrorType(
            diagnostic,
            isUninferredParameter = isUninferredParameter,
            delegatedType = stringType,
            typeArguments = typeArguments,
            attributes = attributes,
        )

    /** 为字符串插值中的表达式部分添加 `expr <: ToString` 约束。 */
    private fun CfirStringInterpolation.addStringInterpolationToStringConstraints() {
        val toStringType = constructNamedType(StdlibClassIds.ToString)
        for (part in parts) {
            if (part is CfirLiteralExpression) continue
            val partType = part.coneTypeOrNull ?: continue
            if (partType is ConeErrorType) continue
            components.context.inferenceSession.addSubtypeConstraintIfCompatible(partType, toStringType, part)
        }
    }

    // ── Comparison / Binary / Type Operators ──────────────────────────────────

    /**
     * 解析比较表达式。
     *
     * 普通操作数独立解析，函数实参由选中的运算符提供期望类型。
     * 内建比较返回 `Bool`，重载比较保留调用的实际结果和诊断。
     */
    override fun transformComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: ResolutionMode,
    ): CfirExpression {
        val operatorName = comparisonExpression.operation.toOperatorName()
        if (
            comparisonExpression.right is CfirAnonymousFunctionExpression ||
            (operatorName != OperatorNameConventions.EQUALS && operatorName != OperatorNameConventions.NOT_EQUALS)
        ) {
            return transformFunctionCall(comparisonExpression.buildOperatorCall(), data)
        }
        comparisonExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        val leftMode =
            if (
                comparisonExpression.left.hasControlFlowResult() ||
                comparisonExpression.left is CfirFunctionCall ||
                comparisonExpression.left.isSoftOperatorLiteral()
            ) {
                ResolutionMode.ContextDependent.ForOperatorOperandInference
            } else {
                ResolutionMode.ContextIndependent
            }
        comparisonExpression.transformLeft(transformer, leftMode)
        comparisonExpression.left.materializeResolvedReceiverType()

        val leftError = comparisonExpression.left.coneTypeOrNull is ConeErrorType
        val leftPrimitiveTarget =
            comparisonExpression.left
                .takeUnless { it.isSoftOperatorLiteral() }
                ?.coneTypeOrNull
                ?.concretePrimitiveOperatorCheckTargetOrNull()
                ?.takeIf { target ->
                    BuiltinPrimitiveOperators
                        .signaturesForOperator(operatorName, 1)
                        .any { it.receiverKind == target.kind && it.parameterKinds.singleOrNull() == target.kind }
                }
        val rightMode =
            when {
                leftError -> ResolutionMode.ContextIndependent
                leftPrimitiveTarget != null -> withExpectedType(leftPrimitiveTarget, isOperatorOperandInference = true)
                comparisonExpression.left.coneTypeOrNull is ConeTupleType -> ResolutionMode.ContextIndependent
                else -> ResolutionMode.ContextDependent.ForOperatorOperandInference
            }
        comparisonExpression.transformRight(transformer, rightMode)
        comparisonExpression.right.materializeResolvedReceiverType()
        return resolveComparisonExpression(comparisonExpression, data)
    }

    /**
     * 计算比较表达式的结果类型。
     *
     * 依次处理 tuple 相等比较、内建操作符与用户定义操作符。
     */
    private fun resolveComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: ResolutionMode,
    ): CfirExpression {
        val leftType = comparisonExpression.left.coneTypeOrNull
        val rightType = comparisonExpression.right.coneTypeOrNull
        if (leftType == null || rightType == null) {
            comparisonExpression.replaceConeTypeOrNull(errorType("unresolved comparison operand"))
            return comparisonExpression
        }

        val operatorName = comparisonExpression.operation.toOperatorName()
        if (
            (operatorName == OperatorNameConventions.EQUALS || operatorName == OperatorNameConventions.NOT_EQUALS) &&
            leftType is ConeTupleType &&
            rightType is ConeTupleType &&
            leftType.elementTypes.size == rightType.elementTypes.size
        ) {
            comparisonExpression.left.completePendingOperatorOperand(null)
            comparisonExpression.right.completePendingOperatorOperand(null)
            // 官方 `sema_tuple_element_cmp_not_bool`：仅在具有期望类型的 Check 路径下逐元素校验
            // `==` 运算符返回类型是否为 Bool；无期望类型的 synthesize 路径保持现有行为（不报本诊断）。
            if (data.expectedTypeOrNull != null) {
                for (i in leftType.elementTypes.indices) {
                    val elementLeft = leftType.elementTypes[i]
                    val elementRight = rightType.elementTypes[i]
                    if (!isTupleElementEqualityBool(elementLeft, elementRight)) {
                        comparisonExpression.replaceConeTypeOrNull(
                            ConeErrorType(
                                ConeTupleElementCmpNotBoolError(elementLeft.toString(), elementRight.toString()),
                                delegatedType = builtinTypes.boolType,
                            ),
                        )
                        return comparisonExpression
                    }
                }
            }
            comparisonExpression.replaceConeTypeOrNull(builtinTypes.boolType)
            return comparisonExpression
        }

        // 实际调用携带内建绑定或声明符号，供数据流和下游消费者读取。
        val comparisonCall = comparisonExpression.buildOperatorCall()

        // The operands were already evaluated above. The retained call still owns its invocation frame.
        val dataFlowAnalyzer = components.dataFlowAnalyzer
        dataFlowAnalyzer.enterCallArguments(comparisonCall, emptyList())
        dataFlowAnalyzer.exitCallExplicitReceiver()
        dataFlowAnalyzer.exitCallArguments()

        tryResolveBuiltinOperatorCall(comparisonCall, data)?.let { builtinCall ->
            dataFlowAnalyzer.enterFunctionCall(builtinCall)
            dataFlowAnalyzer.exitFunctionCall(builtinCall, callCompleted = true)
            return builtinCall
        }

        val resolvedCall = callResolver.resolveCallAndSelectCandidate(comparisonCall, data)
        return completeFunctionCall(resolvedCall, data, skipEvenPartialCompletion = false)
    }

    private fun CfirComparisonExpression.buildOperatorCall(): CfirFunctionCall =
        buildFunctionCall {
            source = this@buildOperatorCall.source
            annotations.addAll(this@buildOperatorCall.annotations)
            calleeReference =
                buildNamedReference {
                    source = this@buildOperatorCall.source
                    name = operation.toOperatorName()
                }
            explicitReceiver = left
            argumentList =
                buildArgumentList {
                    source = this@buildOperatorCall.source
                    arguments.add(right)
                }
            origin = CfirFunctionCallOrigin.Operator
        }

    /**
     * 判断两个元素的 `==` 运算符（官方 `operator func ==`）返回类型是否为 `Bool`。
     *
     * 对齐官方 `sema_tuple_element_cmp_not_bool`：tuple `==`/`!=` 元素逐一比较，等元数下若某元素
     * 的 `==` 运算符返回类型非 `Bool` 即报错。内建基础类型运算符直接判定；用户类型则在类成员作用域
     * 中查找 `equals` 运算符并校验其返回类型。
     */
    private fun isTupleElementEqualityBool(
        leftElement: ConeCangJieType,
        rightElement: ConeCangJieType,
    ): Boolean {
        val builtin =
            CfirBuiltinOperatorResolver.tryResolveBuiltinOperator(
                OperatorNameConventions.EQUALS,
                leftElement,
                listOf(rightElement),
            )
        if (builtin != null) {
            return builtin.returnType is ConePrimitiveType && builtin.returnType.kind == PrimitiveTypeKind.BOOLEAN
        }

        val classId = leftElement.classIdOrPrimitiveClassId ?: return true
        val classSymbol = session.symbolProvider.getClassLikeSymbolByClassId(classId) as? CfirClassDeclarationSymbol<*> ?: return true
        val scope =
            session.cangjieScopeProvider.getUseSiteMemberScope(
                scopeSession = components.scopeSession,
                useSiteSession = session,
                classSymbol = classSymbol,
                symbolProvider = session.symbolProvider,
                ownerType = leftElement,
                scopeKind = CfirClassMemberScopeKind.USE_SITE,
                extendProvider = null,
                directSupertypeProvider = null,
                memberRequiredPhase =
                    if (session.isCjmpSpecificCompilationEnabled()) CfirResolvePhase.CJMP_MATCHING else CfirResolvePhase.STATUS,
            )
        var foundBoolReturning = false
        var foundNonBoolReturning = false
        scope.processFunctionsByName(OperatorNameConventions.EQUALS) { symbol ->
            if (!symbol.isBound) return@processFunctionsByName
            val declaration = symbol.cfir as? CfirFunction ?: return@processFunctionsByName
            if (declaration.valueParameters.size != 1) return@processFunctionsByName
            val parameterType =
                declaration.valueParameters
                    .single()
                    .returnTypeRef.coneTypeOrNull ?: return@processFunctionsByName
            if (!AbstractTypeChecker.isSubtypeOf(session.typeContext, rightElement, parameterType)) return@processFunctionsByName
            val returnType = declaration.returnTypeRef.coneTypeOrNull ?: return@processFunctionsByName
            if (returnType is ConePrimitiveType && returnType.kind == PrimitiveTypeKind.BOOLEAN) {
                foundBoolReturning = true
            } else {
                foundNonBoolReturning = true
            }
        }
        // 仅当存在返回非 Bool 的 `==` 且不存在返回 Bool 的 `==` 时才判不合格。
        return foundBoolReturning || !foundNonBoolReturning
    }

    /**
     * 解析二元逻辑、合并、pipeline 和 composition 表达式。
     *
     * 逻辑运算固定为 `Bool`，`??` 走 Option 元素类型规则，flow 运算会解糖成普通函数调用。
     */
    override fun transformBinaryOp(
        binaryOp: CfirBinaryOp,
        data: ResolutionMode,
    ): CfirExpression {
        val resultType =
            when (binaryOp.kind) {
                CfirBinaryOpKind.AND,
                CfirBinaryOpKind.OR,
                -> {
                    components.dataFlowAnalyzer.enterBooleanOperatorExpression(binaryOp)
                    binaryOp.transformLeft(transformer, withExpectedType(builtinTypes.boolType))
                    components.dataFlowAnalyzer.exitLeftBooleanOperatorExpressionArgument(binaryOp)
                    binaryOp.transformRight(transformer, withExpectedType(builtinTypes.boolType))
                    binaryOp.applyLogicalOperatorOperandConstraints()
                    resolveLogicalOperatorType(binaryOp)
                }

                CfirBinaryOpKind.COALESCING -> {
                    components.dataFlowAnalyzer.enterCoalescingExpression(binaryOp)
                    transformCoalescingExpression(binaryOp, data)
                }

                CfirBinaryOpKind.PIPELINE,
                CfirBinaryOpKind.COMPOSITION,
                -> {
                    return transformFlowExpression(binaryOp, data)
                }
            }
        binaryOp.replaceConeTypeOrNull(resultType)
        // 实际出口先取得已解析的结果类型，再建立同次值事件和短路蕴含，不能使用尚无值的条件。
        if (binaryOp.kind == CfirBinaryOpKind.AND || binaryOp.kind == CfirBinaryOpKind.OR) {
            components.dataFlowAnalyzer.exitBooleanOperatorExpression(binaryOp)
        } else if (binaryOp.kind == CfirBinaryOpKind.COALESCING) {
            components.dataFlowAnalyzer.exitCoalescingExpression(binaryOp)
        }
        return binaryOp
    }

    /**
     * `&&` / `||` 是不可重载的二元逻辑运算；左右操作数必须都是 Bool。
     *
     * 非法逻辑表达式仍挂在二元表达式根节点上，后续 error collector 会通过统一的
     * `ConeUnresolvedNameError` -> `INVALID_BINARY_OPERATOR` 映射报告操作符诊断。
     */
    internal fun resolveLogicalOperatorType(binaryOp: CfirBinaryOp): ConeCangJieType {
        val leftType = binaryOp.left.coneTypeOrNull ?: return builtinTypes.boolType
        val rightType = binaryOp.right.coneTypeOrNull ?: return builtinTypes.boolType

        (leftType.propagatedErrorTypeOrNull() ?: rightType.propagatedErrorTypeOrNull())?.let { errorType ->
            return errorType
        }

        val operatorName = binaryOp.logicalOperatorName()
        val boolType = builtinTypes.boolType

        fun acceptsBoolean(type: ConeCangJieType): Boolean {
            val inference = context.inferenceSession as? CfirPCLAInferenceSession
            if (type is ConeTypeVariableType && inference != null &&
                type.typeConstructor in inference.currentCommonSystem.currentStorage().notFixedTypeVariables
            ) {
                // primitive 约束已经属于当前 PCLA，未固定的源码参数不应先变成 operator 错误。
                return inference.currentCommonSystem.getBuilder().isSubtypeConstraintCompatible(type, boolType)
            }
            return AbstractTypeChecker.isSubtypeOf(session.typeContext, type, boolType)
        }
        if (acceptsBoolean(leftType) && acceptsBoolean(rightType)) {
            return boolType
        }

        val diagnostic =
            ConeUnresolvedNameError(
                operatorName,
                OperatorNameConventions.TOKENS_BY_OPERATOR_NAME.getValue(operatorName),
                binaryOp.left.invalidBinaryOperatorOperandType(leftType),
                listOf(binaryOp.right.invalidBinaryOperatorOperandType(rightType)),
            )
        return ConeErrorType(diagnostic, delegatedType = builtinTypes.boolType)
    }

    /** 将 CFIR logical binary kind 映射到内部操作符名称。 */
    private fun CfirBinaryOp.logicalOperatorName(): Name =
        when (kind) {
            CfirBinaryOpKind.AND -> OperatorNameConventions.ANDAND
            CfirBinaryOpKind.OR -> OperatorNameConventions.OROR
            else -> error("Expected logical binary operation, got $kind")
        }

    /**
     * `&&` / `||` 的 primitive 语义要求左右 operand 都是 Bool。
     *
     * 普通非法逻辑表达式的诊断仍由现有 checker surface 处理；这里仅在 PCLA 中将
     * fresh lambda 参数 placeholder 约束为 Bool，避免成功 lambda 被错误保留为未推断。
     */
    private fun CfirBinaryOp.applyLogicalOperatorOperandConstraints() {
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return
        val boolType = ConePrimitiveType(PrimitiveTypeKind.BOOLEAN)
        val leftType = left.coneTypeOrNull ?: return
        val rightType = right.coneTypeOrNull ?: return
        if (leftType.freshLambdaTypeVariableConstructorOrNull() == null &&
            rightType.freshLambdaTypeVariableConstructorOrNull() == null
        ) {
            return
        }
        if (leftType.freshLambdaTypeVariableConstructorOrNull() == null &&
            !leftType.matchesPrimitiveOperatorExpectedKind(PrimitiveTypeKind.BOOLEAN)
        ) {
            return
        }
        if (rightType.freshLambdaTypeVariableConstructorOrNull() == null &&
            !rightType.matchesPrimitiveOperatorExpectedKind(PrimitiveTypeKind.BOOLEAN)
        ) {
            return
        }
        left.applyPrimitiveOperatorExpectedType(boolType)
        right.applyPrimitiveOperatorExpectedType(boolType)
    }

    /**
     * 仓颉 flow 表达式对齐官方 `DesugarFlowExpr`：
     * `a |> f` 解糖为 `f(a)`，`f ~> g` 解糖为 `std.core.composition(f, g)`。
     * 解糖后的调用继续走统一调用解析，复用函数类型 invoke、泛型约束与变参映射。
     */
    private fun transformFlowExpression(
        binaryOp: CfirBinaryOp,
        data: ResolutionMode,
    ): CfirExpression {
        binaryOp.transformAnnotations(transformer, data)
        // 官方 `ChkFlowExpr` 的 flow 操作数判据（`BinaryExpr.cpp:1044-1049`）：
        // `(op == COMPOSITION && !isThisExpr(left)) || !isThisExpr(right)`。
        // 命中时官方不再解糖、整个 flow 表达式置 InvalidTy；这里同样短路：解糖会把裸
        // `this`/`super` 变成合成 invoke 调用或 `operator ()` 访问的接收者，从而产出
        // 官方不存在的 NOT_MEMBER_OF / UNRESOLVED_REFERENCE。
        binaryOp.invalidFlowFunctionOperandOrNull()?.let { operand ->
            binaryOp.transformFlowOperandsForInvalidFunctionOperand(operand)
            binaryOp.replaceConeTypeOrNull(
                ConeErrorType(
                    ConeFlowInvalidFunctionOperand(
                        reason = "'${operand.keyword.sourceText}' is not allowed to be used in flow expressions",
                        keyword = operand.keyword,
                        isLeftOperand = operand.isLeftOperand,
                    ),
                ),
            )
            return binaryOp
        }
        // 官方 `ChkFlowExpr` 在解糖**之前**独立综合两侧操作数（`BinaryExpr.cpp:1021-1022`），
        // `DiagnoseForBinaryExpr` 渲染的正是这一阶段得到的类型。两个操作数都必须检查；
        // 直接函数引用一律按 callable reference 综合（官方 `isInFlowExpr` 语境的对位）。
        // 有根错误时保留原表达式树，不创建解糖调用。
        when (binaryOp.kind) {
            CfirBinaryOpKind.COMPOSITION -> {
                binaryOp.transformLeft(transformer, ResolutionMode.ContextIndependent)
                val rightMode =
                    if (binaryOp.right.isDirectFlowFunctionReference()) {
                        ResolutionMode.ContextDependent.ForCallableReference
                    } else {
                        ResolutionMode.ContextIndependent
                    }
                binaryOp.transformRight(transformer, rightMode)
                // 有根错误时保留原表达式树，不创建 composition 合成调用。
                binaryOp.flowOperandRootErrorOrNull(delegatedType = null)?.let { errorType ->
                    binaryOp.replaceConeTypeOrNull(errorType)
                    return binaryOp
                }
            }

            else -> {
                // `|>` 的右操作数随后以**引用副本**充当解糖调用的 callee，原节点不会再被综合，
                // 因此其类型只能在这里取。只综合直接函数引用（与 `~>` 同一模式）；调用表达式
                // 与 lambda 形态留给解糖调用自然综合——提前综合会破坏其参数与泛型实参推断
                // （`|> map {x => …}`、`|> any {x => …}` 会报出官方不存在的诊断，
                // `x |> …` 一类以未定型 lambda 形参作左操作数时还会触发内部异常）。
                if (binaryOp.right.isDirectFlowFunctionReference()) {
                    binaryOp.transformRight(transformer, ResolutionMode.ContextDependent.ForCallableReference)
                }
            }
        }
        // 解糖前快照左操作数类型：解糖调用失败会把实参写成错误类型，而操作符诊断渲染的是
        // 综合阶段的类型。`|>` 的左操作数此刻尚未综合（它由解糖调用自身综合），取到空值时
        // 由 checker 回退到节点上的实际类型。
        val leftOperandType = binaryOp.left.coneTypeOrNull
        val desugaredCall =
            when (binaryOp.kind) {
                CfirBinaryOpKind.PIPELINE -> buildPipelineCall(binaryOp)
                CfirBinaryOpKind.COMPOSITION -> buildCompositionCall(binaryOp)
                else -> error("Expected flow binary operation, got ${binaryOp.kind}")
            }
        val callResolutionMode = data.takeFlowCallExpectedTypeIntoAccount(binaryOp.kind)
        val resolvedCall =
            transformFunctionCallInternal(
                desugaredCall,
                callResolutionMode,
                CallResolutionMode.REGULAR,
            )
        val resultType = resolvedCall.coneTypeOrNull
        val callFailed =
            resolvedCall.hasReportedCallDiagnostic() ||
                resultType == null ||
                resultType.containsErrorType()
        // 官方 `ChkFlowExpr` 第二阶段(`BinaryExpr.cpp:1054-1066`)：解糖调用失败时丢弃调用
        // 自身的全部诊断，`RecoverToBinaryExpr` 恢复成二元节点后再由 `DiagnoseForBinaryExpr`
        // 裁决。这里同样**整棵丢弃合成调用**并回退到二元节点：合成调用的 `operator ()` 包装
        // 会把「类型可解析但操作符无重载」重述成操作数上的 UNRESOLVED_REFERENCE /
        // NO_MATCHING_OPERATOR_INVOKE / ARGUMENT_TYPE_MISMATCH，这些都是官方不存在的诊断。
        // 诊断由 `CfirFlowBinaryOpChecker` 消费标记后报告。
        if (callFailed) {
            // 官方 `DiagnoseForBinaryExpr`（`BinaryExpr.cpp:795-826`）先判定两侧操作数的
            // **自身**综合是否成立，只有两侧都正确时才在操作符上报 `sema_invalid_binary_expr`
            // （`BinaryExpr.cpp:838-843`）。解糖调用的实参检查会把失配的错误类型写回操作数
            // （`|>` 的实参节点与左操作数是同一对象，见 `buildPipelineCall`），因此归属类型
            // 必须在此重新取操作数自身的综合结果，否则会把调用侧错误误判成操作数根错误。
            val ownError =
                binaryOp.left.flowOperandOwnErrorOrNull()
                    ?: binaryOp.right.flowOperandOwnErrorOrNull()
            if (ownError != null) {
                // 操作数自身的根错误（名字解析失败等）：诊断归属于操作数自身，flow 只做
                // 错误类型传播，不派生操作符诊断。官方同一分支(`BinaryExpr.cpp:805-810`)。
                val errorType =
                    ConeErrorType(
                        ConeUnreportedDuplicateDiagnostic(ownError),
                        delegatedType = binaryOp.flowDelegatedResultType(resultType),
                    )
                resolvedCall.replaceConeTypeOrNull(errorType)
                binaryOp.replaceConeTypeOrNull(errorType)
                return resolvedCall
            }
            binaryOp.replaceConeTypeOrNull(
                ConeErrorType(
                    ConeInvalidFlowBinaryExpr(
                        reason = "flow expression desugared call failed",
                        leftOperandType = binaryOp.left.coneTypeOrNull ?: leftOperandType,
                        rightOperandType = binaryOp.right.coneTypeOrNull,
                    ),
                ),
            )
            return binaryOp
        }
        binaryOp.flowOperandRootErrorOrNull(resultType)?.let { errorType ->
            // 操作数内部已有根错误（名字解析失败等）：诊断归属于操作数自身，flow 只做
            // 错误类型传播，不派生操作符诊断。官方同一分支(`BinaryExpr.cpp:1022-1032`)。
            resolvedCall.replaceConeTypeOrNull(errorType)
            binaryOp.replaceConeTypeOrNull(errorType)
            return resolvedCall
        }
        binaryOp.replaceConeTypeOrNull(resultType)
        return resolvedCall
    }

    /**
     * 解糖调用失败后取操作数**自身**综合的根错误，对位官方 `DiagnoseForBinaryExpr`
     * （`external/cangjie_compiler/src/Sema/TypeCheckExpr/BinaryExpr.cpp:795-826`）。
     *
     * 官方在该处先看操作数是否已定型（`Ty::IsInitialTy`，:795/:813），未定型则在抑制器内
     * 补一次综合；仍不正确时于抑制器之外重新综合一次，使其**自身**的诊断成为根诊断
     * （:805、:823）。只有两侧都正确时才继续到 `DiagInvalidBinaryExpr`（:838-843）。
     *
     * 这里的对位是：调用失败后操作数上残留的类型可能来自实参映射的写回而非其自身综合，
     * 因此重新综合一次取回自身结果。已有正确类型时保持不动（对位官方 `IsChecked` 的
     * 缓存命中原语，见 `TypeChecker.cpp:837-846`；本仓同类先例见
     * `transformOptionalExpression` 的 `hasResolvedType` 短路）。
     */
    private fun CfirExpression.flowOperandOwnErrorOrNull(): ConeDiagnostic? {
        val current = coneTypeOrNull
        if (current == null || current.containsErrorType()) {
            transform<CfirExpression, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
        }
        return rootErrorDiagnosticOrNull()
    }

    /**
     * pipeline 的目标类型属于 flow 表达式整体，但解糖调用仍需使用同一个 expected type
     * 完成候选检查；只有代码块尾表达式专用的 `lastStatementInBlock` 标志必须清除。
     *
     * 官方 `ChkFlowExpr` 先综合 flow 两侧并检查解糖调用。当解糖后的调用返回类型不符合
     * 目标类型时，诊断归属于 flow 表达式，而不是把函数返回值错误分类成外层 return mismatch。
     * 保留 composition 的 expected type，因为 composition 本身返回函数值，目标类型会
     * 参与其泛型函数类型合成。
     */
    private fun ResolutionMode.takeFlowCallExpectedTypeIntoAccount(kind: CfirBinaryOpKind): ResolutionMode =
        when (kind) {
            // 官方 ChkFlowExpr 在解糖调用中使用 flow 自身的 target 做最终检查，
            // 但不能让它参与普通候选发现/淘汰；否则 `0 |> f` 会把 f 的实参错误
            // 错误地变成 `|>` 上的 unresolved。flow 结果的 target 检查由外层 owner
            // 继续完成，合成调用必须先独立保留真实 callable 和参数诊断。
            CfirBinaryOpKind.PIPELINE -> ResolutionMode.ContextIndependent

            CfirBinaryOpKind.COMPOSITION -> this

            else -> this
        }

    /**
     * 将 pipeline 表达式 `a |> f` 构造成 `f(a)` 形式的函数调用节点。
     *
     * 右侧函数部分保持函数调用 callee 形态，让实参映射、重载和函数值 invoke
     * 继续由统一调用解析流程处理。
     */
    private fun buildPipelineCall(binaryOp: CfirBinaryOp): CfirFunctionCall {
        val functionPart = binaryOp.right.asFlowFunctionCallPart()
        return buildFunctionCall {
            source = binaryOp.source
            calleeReference = functionPart.reference
            explicitReceiver = functionPart.receiver
            argumentList =
                buildArgumentList {
                    source = binaryOp.source
                    arguments.add(binaryOp.left)
                }
            typeArguments.addAll(functionPart.typeArguments)
            origin = CfirFunctionCallOrigin.Pipeline
        }
    }

    /**
     * 将 composition 表达式 `f ~> g` 构造成标准库 `composition(f, g)` 调用。
     *
     * 两个操作数先按 flow 函数值语境规整：函数引用保持命名访问形态，非函数值
     * 转为 `operator ()` 的命名值访问，再交给 `composition` 的形参约束解析。
     */
    private fun buildCompositionCall(binaryOp: CfirBinaryOp): CfirFunctionCall =
        buildFunctionCall {
            source = binaryOp.source
            calleeReference =
                buildNamedReference {
                    source = binaryOp.source
                    name = Name.identifier("composition")
                }
            argumentList =
                buildArgumentList {
                    source = binaryOp.source
                    arguments.add(binaryOp.left.asFlowFunctionValue())
                    arguments.add(binaryOp.right.asFlowFunctionValue())
                }
            origin = CfirFunctionCallOrigin.CompilerCoreIntrinsic
        }

    /**
     * flow 函数部分的调用结构。
     */
    private data class FlowFunctionCallPart(
        val reference: CfirReference,
        val receiver: CfirExpression?,
        val typeArguments: List<CfirTypeRef>,
    )

    /**
     * 对齐官方 `TryDesugarFunctionCallExpr`：函数引用保持 callee，其他表达式作为
     * `operator ()` 接收者处理，由现有隐式/显式 invoke 候选解析完成后续语义。
     */
    private fun CfirExpression.asFlowFunctionCallPart(): FlowFunctionCallPart {
        val access = this as? CfirQualifiedAccessExpression
        val reference = access?.calleeReference as? CfirNamedReference
        return if (access != null && access !is CfirFunctionCall && reference != null) {
            FlowFunctionCallPart(
                reference =
                    buildNamedReference {
                        source = reference.source
                        name = reference.name
                    },
                receiver = access.explicitReceiver,
                typeArguments = access.typeArguments,
            )
        } else {
            FlowFunctionCallPart(
                reference =
                    buildNamedReference {
                        source = this@asFlowFunctionCallPart.source
                        name = OperatorNameConventions.INVOKE
                    },
                receiver = this,
                typeArguments = emptyList(),
            )
        }
    }

    /**
     * composition 的操作数是函数值；非函数类型的普通值通过 `operator ()` 取函数值。
     */
    private fun CfirExpression.asFlowFunctionValue(): CfirExpression {
        val resolved = transform<CfirExpression, ResolutionMode>(transformer, ResolutionMode.ContextDependent)
        val expandedType = resolved.coneTypeOrNull?.fullyExpandedType(session)
        if (expandedType == null || expandedType is ConeFunctionType || expandedType is ConeErrorType) return resolved

        return buildNamedAccessExpression {
            source = resolved.source
            calleeReference =
                buildNamedReference {
                    source = resolved.source
                    name = OperatorNameConventions.INVOKE
                }
            explicitReceiver = resolved
        }
    }

    /** Raw CFIR 去掉了分组括号；flow 上下文仍只属于源码中的直接命名操作数。 */
    private fun CfirExpression.isDirectFlowFunctionReference(): Boolean {
        if (this !is CfirNamedAccessExpression) return false
        return when (val expressionSource = source) {
            is CjPsiSourceElement -> {
                expressionSource.psi.parent
                    ?.node
                    ?.elementType != CjNodeTypes.PARENTHESIZED
            }

            is CjLightSourceElement -> {
                expressionSource.treeStructure.getParent(expressionSource.lighterASTNode)?.tokenType != CjNodeTypes.PARENTHESIZED
            }

            else -> {
                false
            }
        }
    }

    /** 判断解糖后的 flow 调用是否已经携带调用层诊断（官方 `!ChkCallExpr(...)` 的一半）。 */
    private fun CfirExpression.hasReportedCallDiagnostic(): Boolean =
        ((this as? CfirResolvable)?.calleeReference as? CfirDiagnosticHolder)?.diagnostic != null

    /** flow 操作数判据命中的一侧。 */
    private data class InvalidFlowFunctionOperand(
        val keyword: FlowInvalidOperandKeyword,
        val isLeftOperand: Boolean,
    )

    /**
     * 官方 `ChkFlowExpr` 的 flow 操作数判据（`BinaryExpr.cpp:1044-1049`）。
     *
     * `~>` 的两侧、`|>` 的函数部分（右侧）都不允许是裸 `this`：`this |> f` 合法，
     * `this ~> f` 与 `f ~> this` 非法。官方同一判据只认 `this`；裸 `super` 由
     * `InferSuperExpr` 单独处理，这里对 super 做同样的短路，但不产生 flow 专属诊断。
     * 判定顺序对齐官方的 `||` 短路：`~>` 先看左操作数，命中即不再看右侧。
     */
    private fun CfirBinaryOp.invalidFlowFunctionOperandOrNull(): InvalidFlowFunctionOperand? {
        if (kind != CfirBinaryOpKind.PIPELINE && kind != CfirBinaryOpKind.COMPOSITION) return null
        if (kind == CfirBinaryOpKind.COMPOSITION) {
            left.bareThisOrSuperKeywordOrNull()?.let { return InvalidFlowFunctionOperand(it, isLeftOperand = true) }
        }
        return right.bareThisOrSuperKeywordOrNull()?.let { InvalidFlowFunctionOperand(it, isLeftOperand = false) }
    }

    /**
     * 表达式是否是裸 `this` / `super`（官方 `RefExpr.isAlone`）。
     *
     * `this.f` / `super.f` 在 Raw CFIR 里是带 receiver 的访问表达式，操作数本身不是
     * receiver 节点，因此不会被判为裸引用。
     */
    private fun CfirExpression.bareThisOrSuperKeywordOrNull(): FlowInvalidOperandKeyword? =
        when (this) {
            is CfirThisReceiverExpression -> FlowInvalidOperandKeyword.THIS
            is CfirSuperReceiverExpression -> FlowInvalidOperandKeyword.SUPER
            else -> null
        }

    /**
     * 命中判据后按官方语义决定哪些操作数仍要解析。
     *
     * 裸 `this` 命中时官方直接以失败收尾，命中侧不再参与后续解析；另一侧仍按常规模式解析，
     * 保留其自身的诊断。裸 `super` 命中时官方先综合了两侧，且 flow 失败本身要渲染两侧类型
     * 形成二元运算符诊断，因此两侧都解析。命中的 `super` 不再被包装成合成调用的接收者，
     * 使既有的 `ILLEGAL_SUPER_ALONE` 规则能在裸操作数上正常生效。
     */
    private fun CfirBinaryOp.transformFlowOperandsForInvalidFunctionOperand(operand: InvalidFlowFunctionOperand) {
        val resolvesBothOperands = operand.keyword == FlowInvalidOperandKeyword.SUPER
        if (resolvesBothOperands || !operand.isLeftOperand) {
            transformLeft(transformer, ResolutionMode.ContextIndependent)
        }
        if (resolvesBothOperands || operand.isLeftOperand) {
            val rightMode =
                if (right.isDirectFlowFunctionReference()) {
                    ResolutionMode.ContextDependent.ForCallableReference
                } else {
                    ResolutionMode.ContextIndependent
                }
            transformRight(transformer, rightMode)
        }
    }

    /**
     * flow 任一操作数内部已有根错误时，外层 flow 结果保持错误类型，避免再派生
     * 赋值、返回值或后续调用的二次诊断。
     */
    private fun CfirBinaryOp.flowOperandRootErrorOrNull(delegatedType: ConeCangJieType?): ConeErrorType? =
        left.rootErrorDiagnosticOrNull()?.let { diagnostic ->
            ConeErrorType(
                ConeUnreportedDuplicateDiagnostic(diagnostic),
                delegatedType = flowDelegatedResultType(delegatedType),
            )
        } ?: right.rootErrorDiagnosticOrNull()?.let { diagnostic ->
            ConeErrorType(
                ConeUnreportedDuplicateDiagnostic(diagnostic),
                delegatedType = flowDelegatedResultType(delegatedType),
            )
        }

    /**
     * composition 已经完成函数类型推断时保留该类型的 IDE 信息。
     * 预检查即失败的组合只有错误类型；函数签名必须来自真实的调用解析结果。
     */
    private fun CfirBinaryOp.flowDelegatedResultType(delegatedType: ConeCangJieType?): ConeCangJieType? {
        if (kind != CfirBinaryOpKind.COMPOSITION) return null
        if (delegatedType?.fullyExpandedType(session) is ConeFunctionType) return delegatedType
        return null
    }

    /**
     * 递归提取表达式树中已经确定的解析错误。
     */
    private fun CfirExpression.rootErrorDiagnosticOrNull(): ConeDiagnostic? {
        var result: ConeDiagnostic? = null
        accept(
            object : CfirVisitorVoid() {
                override fun visitElement(element: CfirElement) {
                    if (result != null) return
                    val expression = element as? CfirExpression
                    var errorType: ConeErrorType? = null
                    expression?.coneTypeOrNull?.contains { type ->
                        if (type is ConeErrorType) errorType = type
                        errorType != null
                    }
                    if (errorType != null) {
                        result = errorType.diagnostic
                        return
                    }
                    val referenceDiagnostic =
                        (element as? CfirResolvable)
                            ?.calleeReference
                            ?.let { it as? CfirDiagnosticHolder }
                            ?.diagnostic
                    if (referenceDiagnostic != null) {
                        result = referenceDiagnostic
                        return
                    }
                    element.acceptChildren(this)
                }
            },
        )
        return result
    }

    /** 展开错误恢复传播过程中叠加的“不重复上报”包装。 */
    private tailrec fun ConeDiagnostic.unwrapUnreportedDuplicate(): ConeDiagnostic =
        if (this is ConeUnreportedDuplicateDiagnostic) original.unwrapUnreportedDuplicate() else this

    /**
     * 对齐官方 `ChkCoalescingExpr`：`left: Option<T>` 时，`left ?? right`
     * 先以 `T` 检查右操作数，并且整个表达式的类型为 `T`。
     */
    private fun transformCoalescingExpression(
        binaryOp: CfirBinaryOp,
        data: ResolutionMode,
    ): ConeCangJieType {
        binaryOp.transformAnnotations(transformer, data)
        binaryOp.transformLeft(transformer, ResolutionMode.ContextIndependent)
        components.dataFlowAnalyzer.exitLeftCoalescingOperand(binaryOp)

        val knownElementType = binaryOp.left.coneTypeOrNull?.optionElementType
        val leftElementType = knownElementType ?: binaryOp.inferCoalescingElementTypeFromFreshLeftOperand(data)
        if (leftElementType == null) {
            binaryOp.transformRight(transformer, ResolutionMode.ContextIndependent)
            // 官方 `ChkCoalescingExpr`：左操作数已定型且不是 Option 时报 sema_invalid_coalescing；
            // 左操作数本身有错或仍是 PCLA placeholder 时只毒化不报（CanSkipDiag 语义）。
            val leftType = binaryOp.left.coneTypeOrNull
            val leftDefinitelyNotOption =
                leftType != null &&
                    leftType !is ConeErrorType &&
                    leftType.freshLambdaTypeVariableConstructorOrNull() == null
            return if (leftDefinitelyNotOption) {
                ConeErrorType(ConeCoalescingLeftOperandInvalid("coalescing left operand must be Option"))
            } else {
                errorType("coalescing left operand must be Option")
            }
        }

        val resultType = coalescingTargetType(leftElementType, data.expectedTypeOrNull, session)
        binaryOp.transformRight(transformer, withExpectedType(resultType))
        // 官方 `ChkCoalescingExpr`：右操作数检查失败时整个 `??` 为 InvalidTy，外层运算符不再派生诊断
        // （`DiagnoseForBinaryExpr` 遇到 ill-typed operand 直接下钻返回）；右操作数自身的诊断由
        // `CfirCoalescingTypeMismatchChecker` 锚在该操作数上报告，这里只承担类型毒化。
        val rightType = binaryOp.right.coneTypeOrNull
        if (rightType != null && rightType !is ConeErrorType) {
            // ChkCoalescingExpr 用实际 RHS 检查 payload 目标；目标含未定变量时也必须提交约束。
            // 否则只剩 left <: Option<R> 与 R <: R，字面量无法为同一推断系统提供类型锚。
            components.context.inferenceSession.addSubtypeConstraintIfCompatible(rightType, resultType, binaryOp.right)
        }
        if (rightType != null && isDefiniteCoalescingRightMismatch(rightType, resultType, session)) {
            return ConeErrorType(
                ConeCoalescingRightOperandMismatch("coalescing right operand type mismatch", resultType),
                delegatedType = resultType,
            )
        }
        return resultType
    }

    /**
     * PCLA 中 `x ?? y` 的左操作数可能仍是无上下文 lambda 参数 placeholder。
     *
     * 官方 `??` 语义要求左侧为 `Option<T>` 且表达式结果为 `T`。当左侧还没有定型时，
     * 这里用外层 expected type 或右操作数推断出的 `T` 反向约束左侧 placeholder 为
     * `Option<T>`，让后续 completion 固定 lambda 参数类型，而不是提前把 `??` 标为错误。
     */
    private fun CfirBinaryOp.inferCoalescingElementTypeFromFreshLeftOperand(data: ResolutionMode): ConeCangJieType? {
        val leftType =
            left.lambdaPrimitiveOperandTypeOrNull()
                ?: left.coneTypeOrNull
                ?: return null
        if (leftType.freshLambdaTypeVariableConstructorOrNull() == null) return null
        if (components.context.inferenceSession !is CfirPCLAInferenceSession) return null

        val expectedElementType = data.expectedTypeOrNull
        if (expectedElementType != null) {
            left.applyCoalescingLeftExpectedType(expectedElementType)
            return expectedElementType
        }

        // 这里只探测 RHS 类型，不要先解析原始 CFIR：函数调用会替换 callee reference，后续正式 BODY
        // 会命中已解析引用快路径，导致该调用不进入 owner CFG，也无法发布自己的值事件。
        val rightType =
            CfirIndependentCallTrial
                .prepare(right, components)
                .resolveCoalescingElementType(
                    ResolutionMode.ContextDependent,
                    components,
                    captureLocalDeclarationExpressionContext(),
                )
                ?: return null
        if (rightType is ConeErrorType) return null

        left.applyCoalescingLeftExpectedType(rightType)
        return rightType
    }

    /**
     * 将 fresh lambda 左操作数约束为 `Option<elementType>`。
     */
    private fun CfirExpression.applyCoalescingLeftExpectedType(elementType: ConeCangJieType) {
        val currentType = lambdaPrimitiveOperandTypeOrNull() ?: coneTypeOrNull ?: return
        if (currentType.freshLambdaTypeVariableConstructorOrNull() == null) return
        val optionType =
            constructNamedType(
                classId = StdlibClassIds.Option,
                typeArguments = listOf(elementType),
            )
        components.context.inferenceSession.addSubtypeConstraintIfCompatible(currentType, optionType, this)
    }

    /**
     * 解析 `is` / `as` 类型操作表达式。
     *
     * `is` 固定返回 `Bool`；仓颉 `as` 为安全转换，静态结果类型为 `Option<T>`。
     */
    override fun transformTypeOperator(
        typeOperator: CfirTypeOperator,
        data: ResolutionMode,
    ): CfirExpression {
        typeOperator.transformChildren(transformer, ResolutionMode.ContextIndependent)
        val resultType =
            when (typeOperator.operation) {
                CfirTypeOperationKind.IS -> {
                    builtinTypes.boolType
                }

                CfirTypeOperationKind.AS -> {
                    val typeRef = typeOperator.typeRef
                    // 仓颉 `as` 是安全转换，静态结果类型为 Option<T>，成功为 Some(value)，失败为 None。
                    if (typeRef is CfirResolvedTypeRef) {
                        constructNamedType(
                            classId = StdlibClassIds.Option,
                            typeArguments = listOf(typeRef.coneType),
                        )
                    } else {
                        errorType("unresolved type in as-expression")
                    }
                }
            }
        typeOperator.replaceConeTypeOrNull(resultType)
        components.dataFlowAnalyzer.exitTypeOperatorCall(typeOperator)
        return typeOperator
    }

    /**
     * 解析基础数值类型转换表达式。
     *
     * 目标类型和实参先独立解析；随后校验目标必须是 primitive，实参必须符合官方数值转换规则。
     * 外层 expected type 只作为上下文提示，类型不匹配由对应 checker 统一报告。
     */
    override fun transformTypeConversion(
        typeConversion: CfirTypeConversion,
        data: ResolutionMode,
    ): CfirExpression {
        typeConversion.transformAnnotations(transformer, data)
        typeConversion.transformTargetTypeRef(transformer, ResolutionMode.ContextIndependent)
        typeConversion.transformArgument(transformer, ResolutionMode.ContextIndependent)

        val targetType = typeConversion.targetTypeRef.coneTypeOrNull
        val targetPrimitiveType = targetType as? ConePrimitiveType
        if (targetPrimitiveType == null) {
            val resultType =
                when (targetType) {
                    is ConeErrorType -> ConeErrorType(ConeUnreportedDuplicateDiagnostic(targetType.diagnostic))
                    else -> errorType("type conversion target is not a primitive type")
                }
            typeConversion.replaceConeTypeOrNull(resultType)
            return typeConversion
        }

        val argumentType = typeConversion.argument.coneTypeOrNull
        if (argumentType == null) {
            typeConversion.replaceConeTypeOrNull(errorType("type conversion argument type is unresolved"))
            return typeConversion
        }
        if (argumentType is ConeErrorType) {
            typeConversion.replaceConeTypeOrNull(ConeErrorType(ConeUnreportedDuplicateDiagnostic(argumentType.diagnostic)))
            return typeConversion
        }

        val normalizedArgumentType = IdealTypeResolver.resolveIfIdeal(argumentType)
        if (normalizedArgumentType != argumentType) {
            typeConversion.argument.replaceConeTypeOrNull(normalizedArgumentType)
        }

        val synthesizedType =
            if (targetPrimitiveType.canConvertFrom(normalizedArgumentType)) {
                targetPrimitiveType
            } else {
                // 官方 SynNumTypeConvExpr（TypeConvExpr.cpp:97-99）：转换失败报
                // sema_numeric_convert_must_be_numeric，并把表达式类型置为 invalid。
                ConeErrorType(
                    ConeSimpleDiagnostic("numeric conversion requires numeric operand", DiagnosticKind.NumericConvertMustBeNumeric),
                )
            }

        typeConversion.replaceConeTypeOrNull(synthesizedType)
        return typeConversion
    }

    /**
     * 对齐官方 `SynNumTypeConvExpr`：
     * - `Nothing` 可转换到 `Rune` 或任意数值类型；
     * - `Rune` 可转换到 `UInt32`；
     * - 整数可转换到 `Rune`；
     * - 数值类型之间可相互转换。
     */
    private fun ConePrimitiveType.canConvertFrom(argumentType: ConeCangJieType): Boolean {
        val sourceKind = (argumentType as? ConePrimitiveType)?.kind ?: return false
        val targetKind = kind
        val isNothingToRuneOrNumeric =
            sourceKind == PrimitiveTypeKind.NOTHING && (targetKind == PrimitiveTypeKind.RUNE || targetKind.isNumeric)
        val isRuneToUInt32 =
            sourceKind == PrimitiveTypeKind.RUNE && targetKind == PrimitiveTypeKind.UINT32
        val isIntegerToRune =
            targetKind == PrimitiveTypeKind.RUNE && sourceKind.isInteger
        val isBetweenNumeric =
            targetKind.isNumeric && sourceKind.isNumeric
        return isNothingToRuneOrNumeric || isRuneToUInt32 || isIntegerToRune || isBetweenNumeric
    }

    // ── For-In / Loop ─────────────────────────────────────────────────────────

    /**
     * 解析 `for-in` 表达式。
     *
     * 迭代对象先独立定型，再由 iterable 类型推断循环变量 pattern 的 expected type；
     * pattern binding 会注册到循环体局部作用域，整个循环表达式类型固定为 `Unit`。
     */
    override fun transformForInExpression(
        forInExpression: CfirForInExpression,
        data: ResolutionMode,
    ): CfirExpression {
        forInExpression.transformAnnotations(transformer, data)
        val execution = CfirForInLoopExecution.read(forInExpression)
        val analyzer = components.dataFlowAnalyzer
        // compiler temporaries 的作用域贯穿 init/check/latch；每轮 P 使用独立成功域。
        withNewLocalScope {
            execution.accept(
                object : CfirForInLoopExecution.Visitor {
                    override fun expression(expression: CfirExpression) {
                        withLoopJumpScope(LoopJumpScope.ConditionPart(forInExpression)) { expression.resolveIndependently() }
                    }

                    override fun initialize(variable: CfirVariable) {
                        withLoopJumpScope(LoopJumpScope.ConditionPart(forInExpression)) {
                            // 存储槽是局部初始化声明，即使 reader 使用了模式绑定变量的表示。
                            variable.transform<CfirVariable, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
                        }
                    }

                    override fun enterLoop(execution: CfirForInLoopExecution) = analyzer.enterForInLoop(forInExpression)

                    override fun enterIteration(execution: CfirForInLoopExecution) = analyzer.enterForInLoopIteration(forInExpression)

                    override fun enterCondition(execution: CfirForInLoopExecution) = analyzer.enterForInLoopCondition(forInExpression)

                    override fun initialCheck(execution: CfirForInLoopExecution) {
                        if (execution is CfirForInLoopExecution.Range) {
                            expression(execution.comparison)
                        } else {
                            checkOperands(execution)
                        }
                        analyzer.exitForInLoopInitialCheck(forInExpression)
                    }

                    private fun checkOperands(execution: CfirForInLoopExecution) {
                        when (execution) {
                            is CfirForInLoopExecution.Range -> {
                                analyzer.exitForInLoopRangeCheck(execution.comparison, execution.index, execution.bound)
                            }

                            is CfirForInLoopExecution.StringIteration -> {
                                analyzer.exitForInLoopStringCheck(forInExpression, execution.index, execution.bound)
                            }

                            is CfirForInLoopExecution.Iterator -> {
                                analyzer.exitForInLoopIteratorCheck(
                                    forInExpression,
                                    execution.next,
                                    execution.some.constructorReference as CfirResolvedNamedReference,
                                    (execution.some.constructorReference as CfirResolvedNamedReference).resolvedSymbol,
                                )
                            }

                            is CfirForInLoopExecution.Direct -> {
                                Unit
                            }
                        }
                    }

                    override fun check(execution: CfirForInLoopExecution) {
                        checkOperands(execution)
                        analyzer.exitForInLoopIteration(forInExpression)
                    }

                    override fun bindAndBody(execution: CfirForInLoopExecution) {
                        withNewLocalScope {
                            val expected =
                                if (execution is CfirForInLoopExecution.Direct) {
                                    inferIterableElementType(execution.sequence.coneTypeOrNull, forInExpression).also { elementType ->
                                        context.consumeInferenceType(
                                            forInExpression,
                                            CfirInferenceVariableRole.ITERABLE_ELEMENT,
                                            elementType,
                                        )
                                    }
                                } else {
                                    checkNotNull(execution.pattern.semanticTypeRef?.coneTypeOrNull) {
                                        "Native For binding must retain its completed pattern type"
                                    }
                                }
                            forInExpression.replacePatternInputType(expected)
                            resolvePatternValueExpressions(execution.pattern, expected)
                            val pattern =
                                if (execution is CfirForInLoopExecution.Direct) {
                                    resolveDeferredMatchPattern(
                                        forInExpression.pattern,
                                        expected,
                                        BareNamePatternPosition.DECLARATION,
                                    ).also(forInExpression::replacePattern)
                                } else {
                                    execution.pattern
                                }
                            resolvePatternBindingTypes(pattern, expected, specificTypeResolverTransformer)
                            transformer.declarationsTransformer.resolvePatternBindingStatuses(pattern, ResolutionMode.ContextIndependent)
                            // 只有成功取得元素才执行绑定。RANGE/STRING 保留原 initializer，
                            // ITERATOR 从本次 Some 的载荷绑定，声明仍进入同一 CFG。
                            transformer.declarationsTransformer.transformForInBindingInitializers(pattern.visibleBindingVariables())
                            registerPatternBindings(pattern)
                            withLoopJumpScope(LoopJumpScope.ConditionPart(forInExpression)) {
                                forInExpression.transformPatternGuard(transformer, withExpectedType(builtinTypes.boolType))
                            }
                            analyzer.exitForInLoopGuard(forInExpression)
                            withLoopJumpScope(LoopJumpScope.Body(forInExpression)) {
                                forInExpression.transformBody(transformer, ResolutionMode.ContextIndependent.ForDiscardedValue)
                            }
                        }
                    }

                    override fun exitBody(execution: CfirForInLoopExecution) = analyzer.exitForInLoopBody(forInExpression)

                    override fun updateString(execution: CfirForInLoopExecution.StringIteration) =
                        analyzer.exitForInLoopStringUpdate(forInExpression, execution.index)

                    override fun exitLoop(execution: CfirForInLoopExecution) = analyzer.exitForInLoop(forInExpression)
                },
            )
        }
        forInExpression.replaceConeTypeOrNull(builtinTypes.unitType)
        return forInExpression
    }

    /**
     * 从 iterable 类型推断 `for-in` 元素类型。
     *
     * 判别逻辑统一由 [iterableElementTypeOrNull] 提供（与 checker 的
     * `EXPR_IN_FORIN_MUST_HAS_ITERATOR` 判定共享单一实现）；无法识别时返回错误类型，
     * 使循环变量仍能继续以错误恢复类型参与后续解析。
     */
    private fun inferIterableElementType(
        iterableType: ConeCangJieType?,
        owner: CfirForInExpression,
    ): ConeCangJieType {
        if (iterableType == null) return errorType("iterable has no type")
        if (iterableType is ConeTypeVariableType && components.context.inferenceSession is CfirPCLAInferenceSession) {
            // 官方 GetIterableTy 对 placeholder 使用 Iterable<T-Fly> 构造器约束，
            // 元素变量属于同一个 lambda 系统，循环体中的使用继续约束它。
            val elementVariable =
                context.createInferenceVariable(owner, CfirInferenceVariableRole.ITERABLE_ELEMENT) {
                    ConeTypeVariableForLambdaParameterType("IterableElement")
                }
            components.context.inferenceSession.registerInferenceVariable(elementVariable)
            val iterableShape = constructNamedType(StdlibClassIds.Iterable, listOf(elementVariable.defaultType))
            components.context.inferenceSession.addEqualityConstraintIfCompatible(iterableType, iterableShape)
            return elementVariable.defaultType
        }
        return iterableType.iterableElementTypeOrNull(session)
            ?: errorType("cannot infer element type from: $iterableType")
    }

    /**
     * 解析 `while` / `do-while` 循环表达式。
     *
     * 入口负责按循环形态通知 CFG 分析器，并处理条件中的 `let pattern` 作用域；
     * 循环表达式本身不产生值，类型固定为 `Unit`。
     */
    override fun transformLoopExpression(
        loopExpression: CfirLoopExpression,
        data: ResolutionMode,
    ): CfirExpression {
        loopExpression.transformAnnotations(transformer, data)
        if (loopExpression.isDoWhile) {
            components.dataFlowAnalyzer.enterDoWhileLoop(loopExpression)
            withLoopJumpScope(LoopJumpScope.Body(loopExpression)) {
                loopExpression.transformBody(transformer, ResolutionMode.ContextIndependent.ForDiscardedValue)
            }
            components.dataFlowAnalyzer.enterDoWhileLoopCondition(loopExpression)
            withLoopJumpScope(LoopJumpScope.ConditionPart(loopExpression)) {
                loopExpression.transformCondition(transformer, ResolutionMode.ContextIndependent)
            }
            components.dataFlowAnalyzer.exitDoWhileLoop(loopExpression)
        } else {
            components.dataFlowAnalyzer.enterWhileLoop(loopExpression)
            if (loopExpression.condition.containsLetPatternCondition()) {
                withNewLocalScope {
                    val bindingScope = CfirPatternBindingScope(loopExpression.body)
                    withLoopJumpScope(LoopJumpScope.ConditionPart(loopExpression)) {
                        resolveConditionWithPatternBindings(loopExpression.condition, bindingScope)
                    }
                    components.dataFlowAnalyzer.exitWhileLoopCondition(loopExpression)
                    withLoopJumpScope(LoopJumpScope.Body(loopExpression)) {
                        transformBlock(loopExpression.body, ResolutionMode.ContextIndependent)
                    }
                    components.dataFlowAnalyzer.exitWhileLoop(loopExpression)
                }
            } else {
                withLoopJumpScope(LoopJumpScope.ConditionPart(loopExpression)) {
                    loopExpression.transformCondition(transformer, ResolutionMode.ContextIndependent)
                }
                components.dataFlowAnalyzer.exitWhileLoopCondition(loopExpression)
                withLoopJumpScope(LoopJumpScope.Body(loopExpression)) {
                    loopExpression.transformBody(transformer, ResolutionMode.ContextIndependent.ForDiscardedValue)
                }
                components.dataFlowAnalyzer.exitWhileLoop(loopExpression)
            }
        }
        loopExpression.replaceConeTypeOrNull(builtinTypes.unitType)
        return loopExpression
    }

    // ── Try / Catch ───────────────────────────────────────────────────────────

    /**
     * 解析 effect `handle` 子句。
     *
     * 命令模式类型引用先解析；feature 开启时根据 `Command<T>` 建立 handler 上下文，
     * body 解析完成后以 body 类型作为 handle 子句类型，命令不匹配则保留 delegated body 类型。
     */
    override fun transformHandleClause(
        handleClause: CfirHandleClause,
        data: ResolutionMode,
    ): CfirExpression {
        handleClause.transformAnnotations(transformer, data)
        val effectsEnabled = session.languageVersionSettings.requireFeatureSupport(LanguageFeature.EffectHandlers)
        val pattern = handleClause.commandPattern
        resolveCommandPatternTypeRefs(pattern)
        val commandTypeRef = pattern.typeRefs.firstOrNull() as CfirResolvedTypeRef?
        val commandType = commandTypeRef?.coneType
        val commandResultType = findCommandSupertype(commandType)?.typeArguments?.firstOrNull()?.type
        val commandError =
            when {
                commandTypeRef == null -> {
                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(ConeInvalidNodeAfterCheckError()))
                }

                commandType is ConeErrorType -> {
                    commandType.propagatedErrorTypeOrNull()
                }

                commandResultType == null -> {
                    val error = ConeErrorType(ConeCommandHandleTypeError(commandType))
                    // 命令合约诊断属于显式类型注解。模式、命令绑定和子句只传播该结果。
                    if (effectsEnabled) {
                        val errorTypeRef =
                            buildErrorTypeRef {
                                source = commandTypeRef.source
                                annotations += commandTypeRef.annotations
                                delegatedTypeRef = commandTypeRef.delegatedTypeRef
                                coneType = error
                                diagnostic = error.diagnostic
                            }
                        pattern.replaceTypeRefs(pattern.typeRefs.map { if (it === commandTypeRef) errorTypeRef else it })
                    }
                    error.propagatedErrorTypeOrNull()
                }

                else -> {
                    null
                }
            }
        val patternType = commandError ?: checkNotNull(commandType)
        pattern.replaceSemanticTypeRef(patternType.toCfirResolvedTypeRef(pattern.source))

        context.forBlock(session) {
            val inner = pattern.nestedPattern
            resolvePatternBindingTypes(inner, patternType, specificTypeResolverTransformer)
            transformer.declarationsTransformer.resolvePatternBindingStatuses(inner, ResolutionMode.ContextIndependent)
            registerPatternBindings(inner)
            if (effectsEnabled) {
                // Command<T> 的 T 仅决定 resume 结果；命令绑定保持 pattern 本体类型。
                effectHandlerStack.addLast(EffectHandlerContext(commandResultType ?: checkNotNull(commandError)))
            }
            try {
                transformBlock(handleClause.body, ResolutionMode.ContextIndependent)
            } finally {
                if (effectsEnabled) effectHandlerStack.removeLast()
            }
        }

        val bodyType = checkNotNull(handleClause.body.coneTypeOrNull)
        val normalizedBodyType = normalizeTypeForJoin(bodyType) ?: bodyType
        val error =
            if (!effectsEnabled) {
                ConeEffectsFeatureDisabledError("handle")
            } else {
                commandError?.diagnostic
            }
        handleClause.replaceConeTypeOrNull(
            if (error != null) ConeErrorType(error, delegatedType = normalizedBodyType) else normalizedBodyType,
        )
        return handleClause
    }

    /**
     * 解析 `try` 表达式及其 resources、catch、handle、finally 子结构。
     *
     * 普通 try/catch 会把外层 expected type 下推到各结果 block；try-with-resources 固定为 `Unit`。
     * 最终类型由 try block、catch block 和 handle block 逐步 Join 得到，并保留 handler 类型不匹配诊断。
     */
    override fun transformTryExpression(
        tryExpression: CfirTryExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (tryExpression.calleeReference is org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference &&
            tryExpression.coneTypeOrNull != null
        ) {
            return tryExpression
        }
        if (data.isValueDiscarded) {
            tryExpression.tryBlock.unitifyDiscardedBranch()
            tryExpression.catches.forEach { it.body.unitifyDiscardedBranch() }
            tryExpression.handlers.forEach { it.body.unitifyDiscardedBranch() }
        }
        tryExpression.transformAnnotations(transformer, data)
        components.dataFlowAnalyzer.enterTryExpression(tryExpression)
        val isTryWithResources = tryExpression.resources.isNotEmpty()
        // 资源 try 的 Unit 与 effect handler 有各自官方语义；普通 try/catch 对位 Kotlin select。
        val usesResultSelect = !isTryWithResources && tryExpression.handlers.isEmpty()
        val expectedType = data.expectedTypeOrNull?.checkedControlFlowTargetOrNull()
        val branchResolutionMode =
            when {
                isTryWithResources -> {
                    ResolutionMode.ContextIndependent
                }

                usesResultSelect -> {
                    controlFlowBranchResolutionMode(data)
                }

                data.isValueDiscarded -> {
                    data
                }

                else -> {
                    (data as? ResolutionMode.WithExpectedType)?.takeUnless { it.fromCast }
                        ?: if (data.forceFullCompletion) ResolutionMode.ContextIndependent else ResolutionMode.ContextDependent
                }
            }
        context.forBlock(session) {
            // 官方资源声明共享 try 正文作用域，名字不受声明顺序限制。
            // 先建立全部资源的显式类型和绑定身份，再按源码顺序解析初始化器。
            tryExpression.resources.forEach { resource ->
                resource.transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
                context.storeVariable(resource, session)
            }
            if (isTryWithResources) {
                val resourceCalculator =
                    ResourceVariableReturnTypeCalculator(
                        components,
                        tryExpression.resources,
                        tryExpression,
                        constructNamedType(StdlibClassIds.Resource),
                    )
                context.withReturnTypeCalculator(resourceCalculator) {
                    tryExpression.replaceResources(
                        tryExpression.resources.map { resource ->
                            resourceCalculator.resolveResource(resource) {
                                resource.transformSingle(transformer, ResolutionMode.ContextIndependent)
                            }
                        },
                    )
                }
            }
            transformBlock(tryExpression.tryBlock, branchResolutionMode)
            components.dataFlowAnalyzer.exitTryMainBlock()
        }
        // 官方先检查所有 catch 模式，首个无效模式之后只保留类型引用阶段的诊断。
        // 后续正文仍解析，但其绑定变量不能获得未经检查的异常类型。
        var catchPatternError: ConeErrorType? = null
        for (catchClause in tryExpression.catches) {
            val pattern = catchClause.pattern
            val previousError = catchPatternError
            if (previousError == null) {
                resolveCatchPatternType(pattern)
                catchPatternError = pattern.semanticTypeRef?.coneTypeOrNull as? ConeErrorType
            } else {
                resolveCatchPatternTypeRefs(pattern)
                pattern.replaceSemanticTypeRef(
                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(previousError.diagnostic))
                        .toCfirResolvedTypeRef(pattern.source),
                )
            }
        }
        for (catchClause in tryExpression.catches) {
            components.dataFlowAnalyzer.enterCatchClause(catchClause)
            catchClause.transform<CfirElement, ResolutionMode>(transformer, branchResolutionMode)
            components.dataFlowAnalyzer.exitCatchClause(catchClause)
        }
        if (usesResultSelect) {
            components.syntheticCallGenerator.generateCalleeForTryExpression(
                tryExpression,
                transformer.resolutionContext,
                data,
            )
            components.callCompleter.completeCall(tryExpression, data)
        }
        for (handleClause in tryExpression.handlers) {
            components.dataFlowAnalyzer.enterHandleClause(handleClause)
            handleClause.transform<CfirElement, ResolutionMode>(transformer, branchResolutionMode)
            components.dataFlowAnalyzer.exitHandleClause(handleClause)
        }
        if (tryExpression.finallyBlock != null) {
            components.dataFlowAnalyzer.enterFinallyBlock()
            tryExpression.transformFinallyBlock(transformer, ResolutionMode.ContextIndependent.ForDiscardedValue)
            components.dataFlowAnalyzer.exitFinallyBlock()
        }
        components.dataFlowAnalyzer.exitTryExpression(data.forceFullCompletion)

        if (usesResultSelect) {
            // finally 仍执行和检查，但不贡献 select 结果；catch pattern 错误仍由原 source owner 上报。
            val inputError =
                sequenceOf(
                    catchPatternError,
                    tryExpression.finallyBlock?.firstErrorTypeOrNull(session),
                ).firstSourceErrorOrPending()
            if (inputError != null) {
                tryExpression.replaceConeTypeOrNull(ConeErrorType(ConeUnreportedDuplicateDiagnostic(inputError.diagnostic)))
            }
            return tryExpression
        }

        val tryBodyError = tryExpression.tryBlock.firstErrorTypeOrNull(session)
        val catchBodyErrors = tryExpression.catches.associateWith { it.body.firstErrorTypeOrNull(session) }
        val inputError =
            if (isTryWithResources) {
                tryExpression.resourceTryInputError(session)
            } else {
                (
                    sequenceOf(tryBodyError, catchPatternError) +
                        catchBodyErrors.values.asSequence() +
                        tryExpression.handlers.asSequence().map { it.firstErrorTypeOrNull(session) } +
                        sequenceOf(tryExpression.finallyBlock?.firstErrorTypeOrNull(session))
                ).firstSourceErrorOrPending()
            }
        var currentJoinType =
            if (tryBodyError != null) {
                ConePrimitiveType.NOTHING
            } else {
                checkNotNull(tryExpression.tryBlock.coneTypeOrNull)
            }
        var catchJoinError: ConeErrorType? = null
        if (!isTryWithResources && expectedType == null) {
            for (catchClause in tryExpression.catches) {
                if (catchBodyErrors[catchClause] != null) continue
                val catchType = checkNotNull(catchClause.body.coneTypeOrNull)
                val joined = session.typeContext.commonVisibleSuperTypeOrNull(listOf(currentJoinType, catchType))
                if (joined == null) {
                    val errorType = ConeErrorType(ConeMismatchingCatchBlockError(catchType, currentJoinType))
                    catchClause.replaceConeTypeOrNull(errorType)
                    if (catchJoinError == null) catchJoinError = errorType
                    // 保留前面的 Join，继续独立检查后面的 catch，与官方的错误定位顺序一致。
                } else {
                    currentJoinType = joined
                }
            }
        }

        var handleMismatchDiagnostic: ConeMismatchingHandleBlockError? = null
        tryExpression.handlers.forEach { handleClause ->
            val handleType =
                normalizeTypeForJoin(handleClause.coneTypeOrNull ?: handleClause.body.coneTypeOrNull)
                    ?: builtinTypes.unitType
            val joinedType = commonSupertype(listOf(currentJoinType, handleType))
            if (joinedType is ConeUnionType) {
                val diagnostic = ConeMismatchingHandleBlockError(handleType, currentJoinType)
                handleClause.replaceConeTypeOrNull(
                    ConeErrorType(
                        diagnostic,
                        delegatedType = joinedType,
                    ),
                )
                handleMismatchDiagnostic = diagnostic
            } else {
                currentJoinType = joinedType
            }
        }

        tryExpression.replaceConeTypeOrNull(
            when {
                inputError != null && !inputError.isPostponedInference -> {
                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(inputError.diagnostic))
                }

                catchJoinError != null -> {
                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(catchJoinError.diagnostic))
                }

                handleMismatchDiagnostic != null -> {
                    ConeErrorType(
                        handleMismatchDiagnostic!!,
                        delegatedType = currentJoinType,
                    )
                }

                inputError != null -> {
                    ConeErrorType(ConeUnreportedDuplicateDiagnostic(inputError.diagnostic))
                }

                /**
                 * 官方仓颉 `SynTryWithResourcesExpr` 会综合资源声明和 try block，
                 * 但 try-with-resources 表达式自身类型固定为 `Unit`，不会把外层
                 * target type 下推到 try block 尾表达式。
                 */
                isTryWithResources -> {
                    builtinTypes.unitType
                }

                /**
                 * 官方仓颉 `ChkTryExpr` 在存在外层 target type 时，以 target type
                 * 逐个检查 try/catch block，并把整个 try 视为该 target type。
                 * 这样分支上的类型错误会定位到尾表达式，而不会再向外层 `return try`
                 * 额外扩散一个 `RETURN_TYPE_MISMATCH`。
                 */
                expectedType != null && tryExpression.handlers.isEmpty() -> {
                    expectedType
                }

                else -> {
                    currentJoinType
                }
            },
        )
        return tryExpression
    }

    /**
     * 解析单个 `catch` 子句。
     *
     * catch pattern 的类型引用会先被解析并写回 binding variable，再在新的 block 作用域中解析子句体；
     * 有效子句使用 body 类型，模式或正文错误则作为已报告错误传播。
     */
    override fun transformCatch(
        catch: CfirCatch,
        data: ResolutionMode,
    ): CfirExpression {
        catch.transformAnnotations(transformer, data)
        context.forBlock(session) {
            if (catch.pattern.semanticTypeRef == null) resolveCatchPatternType(catch.pattern)
            resolveCatchPattern(catch.pattern)
            transformBlock(catch.body, data)
        }

        val errorType =
            sequenceOf(
                catch.pattern.semanticTypeRef?.coneTypeOrNull as? ConeErrorType,
                catch.body.firstErrorTypeOrNull(session),
            ).firstSourceErrorOrPending()
        catch.replaceConeTypeOrNull(
            if (errorType != null) {
                ConeErrorType(ConeUnreportedDuplicateDiagnostic(errorType.diagnostic))
            } else {
                checkNotNull(catch.body.coneTypeOrNull)
            },
        )
        return catch
    }

    // ── Subscript ─────────────────────────────────────────────────────────────

    /**
     * 解析下标访问表达式。
     *
     * tuple 和 VArray 走结构化快速路径；普通数组和用户类型会解析内建 `[]` 或 `get` 操作符。
     * 接收者或索引上的错误类型会优先传播，避免派生出重复的下标诊断。
     */
    override fun transformSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: ResolutionMode,
    ): CfirExpression {
        subscriptExpression.replaceResolvedGetCall(null)
        subscriptExpression.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
        subscriptExpression.transformReceiver(transformer, ResolutionMode.ReceiverResolution)
        subscriptExpression.transformIndices(transformer, ResolutionMode.ContextIndependent)
        val receiverType = subscriptExpression.receiver.coneTypeOrNull
        val receiverErrorType = receiverType?.propagatedErrorTypeOrNull()
        val indexErrorType =
            subscriptExpression.indices.firstNotNullOfOrNull { index ->
                index.coneTypeOrNull?.propagatedErrorTypeOrNull()
            }
        if (receiverErrorType != null || indexErrorType != null) {
            subscriptExpression.replaceConeTypeOrNull(
                receiverErrorType ?: indexErrorType ?: errorType("subscript operand has error type"),
            )
            return subscriptExpression
        }
        val expandedReceiverType = receiverType?.fullyExpandedType(session)
        val resultType =
            if (subscriptExpression.receiver.isTypeQualifierReceiver()) {
                if (receiverType != null) {
                    resolveSubscriptExpressionType(subscriptExpression, receiverType, data)
                } else {
                    errorType("receiver has no type")
                }
            } else {
                when (val effectiveReceiverType = expandedReceiverType ?: receiverType) {
                    is ConeTupleType -> {
                        val indexValue = extractConstantIntIndex(subscriptExpression.indices.firstOrNull())
                        if (indexValue != null && indexValue in effectiveReceiverType.elementTypes.indices) {
                            val elementType = effectiveReceiverType.elementTypes[indexValue]
                            elementType.propagatedErrorTypeOrNull() ?: elementType
                        } else {
                            errorType("tuple index out of bounds or non-constant")
                        }
                    }

                    is ConeVArrayType -> {
                        effectiveReceiverType.elementType.propagatedErrorTypeOrNull()
                            ?: effectiveReceiverType.elementType
                    }

                    else -> {
                        // 普通 Array 与用户下标共用调用完成；元素类型不能替代 getter 的实际绑定。
                        if (receiverType != null) {
                            resolveSubscriptExpressionType(subscriptExpression, receiverType, data)
                        } else {
                            errorType("receiver has no type")
                        }
                    }
                }
            }
        subscriptExpression.replaceConeTypeOrNull(resultType)
        return subscriptExpression
    }

    /** 类型 qualifier 不是运行时数组值，不能走 tuple/VArray/Array 快速元素访问路径。 */
    private fun CfirExpression.isTypeQualifierReceiver(): Boolean = qualifierScopeOrNull(session, components.scopeSession) != null

    /**
     * 下标脱糖调用的诊断归一化，对应官方 `ChkSubscriptExpr` 的 `DiagSuppressor` 语义。
     *
     * 官方把 `a[i]` 脱糖成携带 `sourceExpr` 的 `a.[](i)`（`Desugar/DesugarInTypeCheck.cpp`），
     * 挂在调用表达式上的诊断因 `Node::ShouldDiagnose()` 为 false 被静默丢弃
     * （`Diags.cpp` 的 `DiagWrongNumberOfArguments`、`TypeCheckCall.cpp` 的 `DiagnoseForCall`
     * 都以 `ShouldDiagnose(true)` / `sourceExpr` 为前置）；随后 `ChkSubscriptExpr`
     * （`TypeCheckExpr/SubscriptExpr.cpp:48-79`）在 `!ds.HasError()` 时报告
     * `sema_invalid_subscript_expr`。锚在**实参**节点上的诊断（索引类型不匹配由
     * `CheckCallCompatible` 报在实参上）不被抑制，`HasError()` 成立，下标诊断反而被抑制。
     *
     * CFIR 用 `ConeUnresolvedNameError(operator = "[]")` 承载「下标无法解析」这一结构化事实
     * （`mapSubscriptOperatorDiagnostic` 只认它），因此这里只把**调用级**映射失败
     * （`INAPPLICABLE_ARGUMENTS_MAPPING_ERROR`：参数个数/参数映射错误）归一化成该载体；
     * `INAPPLICABLE`（索引类型不匹配）等实参锚定失败保持原诊断。
     */
    private fun ConeDiagnostic.normalizedSubscriptGetDiagnostic(
        receiverType: ConeCangJieType,
        argumentTypes: List<ConeCangJieType>,
    ): ConeDiagnostic {
        val isCallLevelMappingFailure =
            this is ConeInapplicableCandidateError &&
                applicability == CandidateApplicability.INAPPLICABLE_ARGUMENTS_MAPPING_ERROR
        if (!isCallLevelMappingFailure) return this
        return ConeUnresolvedNameError(
            name = OperatorNameConventions.GET,
            operator = "[]",
            receiverType = receiverType,
            argumentTypes = argumentTypes,
        )
    }

    /**
     * 解析普通下标访问的结果类型。
     *
     * 优先匹配内建 `[]` 操作符；没有内建匹配时构造 `get` 调用并走统一调用解析与调用完成流程。
     */
    private fun resolveSubscriptExpressionType(
        subscriptExpression: CfirSubscriptExpression,
        receiverType: ConeCangJieType,
        data: ResolutionMode,
    ): ConeCangJieType {
        val argTypes = subscriptExpression.indices.mapNotNull { it.coneTypeOrNull }
        CfirBuiltinOperatorResolver
            .tryResolveBuiltinOperator(
                Name.identifier("[]"),
                receiverType,
                argTypes,
            )?.let { return it.returnType }

        val getCall =
            buildFunctionCall {
                source = subscriptExpression.source
                calleeReference =
                    buildNamedReference {
                        source = subscriptExpression.source
                        name = OperatorNameConventions.GET
                    }
                explicitReceiver = subscriptExpression.receiver
                argumentList =
                    buildArgumentList {
                        arguments.addAll(subscriptExpression.indices)
                    }
                origin = CfirFunctionCallOrigin.Operator
            }
        context.implicitTypeComputationScope?.registerDerivedElement(subscriptExpression, getCall)

        fun resolveGetCall(): ConeCangJieType {
            val resolvedCall = callResolver.resolveCallAndSelectCandidate(getCall, data)
            val expectedTypeRootMismatchOnly =
                (resolvedCall.calleeReference as? CfirNamedReferenceWithCandidate)
                    ?.isExpectedTypeRootMismatchOnly(resolvedCall, context) == true
            (resolvedCall.calleeReference as? CfirDiagnosticHolder)?.diagnostic?.let { diagnostic ->
                if (!expectedTypeRootMismatchOnly) {
                    return ConeErrorType(diagnostic.normalizedSubscriptGetDiagnostic(receiverType, argTypes))
                }
            }

            val completedCall = components.callCompleter.completeCall(resolvedCall, data)
            (completedCall.calleeReference as? CfirDiagnosticHolder)?.diagnostic?.let { diagnostic ->
                return ConeErrorType(diagnostic.normalizedSubscriptGetDiagnostic(receiverType, argTypes))
            }

            subscriptExpression.replaceResolvedGetCall(completedCall)
            return completedCall.coneTypeOrNull ?: errorType("no subscript operator for: $receiverType")
        }

        // 源下标是目标类型的消费根；派生 getter 完成沿用该真实目标，之后仍由源下标报告不匹配。
        val rootExpectedType = context.expectedTypeForRoot(subscriptExpression)
        return if (rootExpectedType != null) {
            context.withInitializerExpectedType(getCall, rootExpectedType, ::resolveGetCall)
        } else {
            resolveGetCall()
        }
    }

    /**
     * 解析下标赋值的 `set` 操作符。
     *
     * VArray 赋值直接以元素类型作为下标表达式类型；其他接收者会构造 `set(receiver, indices, value)`
     * 对应的操作符调用，并把调用完成结果写回下标表达式。
     */
    private fun resolveSubscriptSetAssignment(
        assignment: CfirAssignment,
        subscriptExpression: CfirSubscriptExpression,
        data: ResolutionMode,
    ) {
        subscriptExpression.replaceResolvedSetCall(null)
        val receiverType = subscriptExpression.receiver.coneTypeOrNull?.fullyExpandedType(session)
        if (receiverType is ConeVArrayType && !subscriptExpression.receiver.isTypeQualifierReceiver()) {
            subscriptExpression.replaceConeTypeOrNull(receiverType.elementType)
            return
        }

        /*
         * 官方 `MaySubscriptAssignOnlyBeOverload`（Sema/TypeCheckExpr/AssignExpr.cpp:60-64）
         * 对元组接收者不做 `set` 重载尝试："tuple element 不可赋值"由左值合法性检查
         * （`IsAssignableSubscriptExpr` 的 isTupleAccess 分支）报告。槽位类型沿用本文件对
         * “作为赋值目标的下标”的既有约定（`set` 成功后为 Unit），使多重赋值的结构比对
         * 不再因该槽位产生整条赋值的不匹配——对应官方 `tysOfExpr` 的 IsTyCorrect 逃逸。
         */
        if (receiverType is ConeTupleType) {
            subscriptExpression.replaceConeTypeOrNull(builtinTypes.unitType)
            return
        }

        /*
         * Array 的 Range 下标读操作产生 Array<T>，普通赋值只有在右值也是相同元素
         * 类型的 Array 时才成立；它不是普通单元素 `set`。复合赋值必须先读取左值
         * 再回写，而 Range 没有对应的可写 `set` 运算符。两种失败都保留 operator
         * `[]` 的 unresolved 语义，让统一诊断映射定位到整个 subscript，而不是
         * 错误的 Range 参数节点。
         */
        val rangeElementType =
            receiverType?.arrayElementType?.takeIf {
                subscriptExpression.indices.any { it is CfirRangeExpression }
            }
        if (rangeElementType != null) {
            val rangeValueElementType = assignment.rValue.coneTypeOrNull?.arrayElementType
            val isValidRangeAssignment =
                assignment.augmentedOperation == null &&
                    rangeValueElementType != null &&
                    AbstractTypeChecker.equalTypes(session.typeContext, rangeElementType, rangeValueElementType)
            if (!isValidRangeAssignment) {
                val diagnostic =
                    ConeUnresolvedNameError(
                        name = OperatorNameConventions.SET,
                        operator = "[]",
                        receiverType = receiverType,
                        argumentTypes =
                            subscriptExpression.indices.mapNotNull { it.coneTypeOrNull } +
                                listOf(assignment.rValue.coneTypeOrNull ?: errorType("subscript assignment value has no type")),
                    )
                subscriptExpression.replaceConeTypeOrNull(
                    ConeErrorType(diagnostic, delegatedType = builtinTypes.unitType),
                )
                return
            }
        }

        val setCall =
            buildFunctionCall {
                source = subscriptExpression.source
                sourceCallHasSideEffect = assignment.augmentedOperation != null
                calleeReference =
                    buildNamedReference {
                        source = subscriptExpression.source
                        name = OperatorNameConventions.SET
                    }
                explicitReceiver = subscriptExpression.receiver
                argumentList =
                    buildArgumentList {
                        arguments.addAll(subscriptExpression.indices)
                        arguments.add(assignment.rValue)
                    }
                origin = CfirFunctionCallOrigin.Operator
            }

        /*
         * `set(receiver, index..., value)` 是为验证下标赋值能力而构造的临时调用。
         * 官方 Sema 在这段脱糖期间抑制参数检查诊断；如果调用失败，则恢复原始
         * subscript/assignment，再根据原始操作数是否有效决定报告整个下标赋值错误。
         *
         * 这里的调用参数复用了原始 CFIR 节点。没有快照时，ArgumentCheckingProcessor
         * 会把合成 set 的 expected type 写回原始 index（例如把 Rune 标成
         * CANNOT_CONVERT_LITERAL），使本应落在 `b[r'c']` 上的
         * CANNOT_ASSIGN_TO_SUBSCRIPT 被错误地挪到参数节点。
         */
        val resolutionSnapshot = CfirResolutionSnapshot.capture(assignment)
        var resolutionCommitted = false
        var snapshotRestored = false

        fun restoreOriginalResolutionState() {
            if (snapshotRestored) return
            resolutionSnapshot.restore()
            snapshotRestored = true
        }

        try {
            var setResolutionFailed = false
            var setAccessDiagnostic: ConeDiagnostic? = null
            var completedSetType: ConeCangJieType? = null
            var completedSetCall: CfirFunctionCall? = null

            components.dataFlowAnalyzer.withIsolatedContext {
                val resolvedCall = callResolver.resolveCallAndSelectCandidate(setCall, data)
                val resolutionDiagnostic = (resolvedCall.calleeReference as? CfirDiagnosticHolder)?.diagnostic
                if (resolutionDiagnostic != null) {
                    setResolutionFailed = true
                    setAccessDiagnostic = resolutionDiagnostic
                    return@withIsolatedContext
                }

                val completedCall = components.callCompleter.completeCall(resolvedCall, data)
                val completionDiagnostic = (completedCall.calleeReference as? CfirDiagnosticHolder)?.diagnostic
                if (completionDiagnostic != null) {
                    setResolutionFailed = true
                    setAccessDiagnostic = completionDiagnostic
                    return@withIsolatedContext
                }
                completedSetType = completedCall.coneTypeOrNull
                completedSetCall = completedCall
            }

            if (setResolutionFailed) {
                restoreOriginalResolutionState()
                val accessDiagnostic = setAccessDiagnostic

                /*
                 * 类型 qualifier 的下标赋值仍然走真实 `set` 候选；如果候选已在
                 * dispatch-receiver 阶段识别出非静态成员访问，不能把该结构化诊断
                 * 丢弃后重新合成 `CANNOT_ASSIGN_TO_SUBSCRIPT`。后者只表示确实没有
                 * 可用 set 运算符，无法表达官方对 `Array<T>[i] = value` 的判定。
                 */
                if (accessDiagnostic is ConeIllegalAccessNonStaticMemberError) {
                    subscriptExpression.replaceConeTypeOrNull(
                        ConeErrorType(
                            diagnostic = accessDiagnostic,
                            delegatedType = builtinTypes.unitType,
                        ),
                    )
                    return
                }

                val operands =
                    buildList {
                        add(subscriptExpression.receiver)
                        addAll(subscriptExpression.indices)
                        add(assignment.rValue)
                    }
                val operandDiagnostic =
                    operands
                        .asSequence()
                        .mapNotNull { operand -> operand.rootErrorDiagnosticOrNull() }
                        .firstOrNull()
                val hasOperandError =
                    operandDiagnostic != null ||
                        operands.any { operand ->
                            operand.coneTypeOrNull?.containsErrorType() == true
                        }

                if (hasOperandError) {
                    // 子表达式自己的诊断优先；下标根只承载不重复传播的错误类型，
                    // 不再把合成 set 的失败原因写成新的用户诊断。
                    operandDiagnostic?.let { diagnostic ->
                        subscriptExpression.replaceConeTypeOrNull(
                            ConeErrorType(
                                ConeUnreportedDuplicateDiagnostic(diagnostic),
                                delegatedType = builtinTypes.unitType,
                            ),
                        )
                    }
                    return
                }

                val diagnostic =
                    ConeUnresolvedNameError(
                        name = OperatorNameConventions.SET,
                        operator = "[]",
                        receiverType = receiverType,
                        argumentTypes =
                            subscriptExpression.indices.mapNotNull { it.coneTypeOrNull } +
                                listOf(assignment.rValue.coneTypeOrNull ?: errorType("subscript assignment value has no type")),
                    )
                subscriptExpression.replaceConeTypeOrNull(
                    ConeErrorType(diagnostic, delegatedType = builtinTypes.unitType),
                )
                return
            }

            subscriptExpression.replaceConeTypeOrNull(completedSetType ?: builtinTypes.unitType)
            subscriptExpression.replaceResolvedSetCall(checkNotNull(completedSetCall))
            resolutionCommitted = true
        } finally {
            if (!resolutionCommitted) {
                restoreOriginalResolutionState()
            }
        }
    }

    /**
     * 从下标表达式中提取非负 Int 范围内的编译期整数字面量索引。
     *
     * 该函数只接受无显式后缀或 `i64` 后缀的整数字面量，用于 tuple 静态下标检查。
     */
    private fun extractConstantIntIndex(expr: CfirExpression?): Int? {
        val parsed = expr?.let(CfirIntConstantEvalUtils::parseSignedIntExpression) ?: return null
        if (parsed.explicitSuffix != null && parsed.explicitSuffix != "i64") return null
        if (parsed.value < BigInteger.ZERO || parsed.value > BigInteger.valueOf(Int.MAX_VALUE.toLong())) return null
        return parsed.value.toInt()
    }

    // ── Lambda ────────────────────────────────────────────────────────────────

    /**
     * 解析匿名函数表达式。
     *
     * 显式返回类型和形参类型先独立解析；上下文相关模式下只存储延迟解析上下文，
     * 有 expected function type 时通过 synthetic outer call 完成参数和返回类型约束。
     */
    override fun transformAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: ResolutionMode,
    ): CfirExpression {
        return withClearedEffectHandlers {
            val anonFunc = anonymousFunctionExpression.anonymousFunction
            // 签名注解在保存 lambda tower context、安装参数 scope 之前完成。
            anonFunc.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
            anonFunc.publishAnnotationInfo(session)
            anonFunc.transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
            anonFunc.valueParameters.forEach { parameter ->
                context.withContainer(parameter) {
                    parameter.transformAnnotations(transformer, ResolutionMode.ContextIndependent)
                    parameter.publishAnnotationInfo(session)
                    parameter.transformReturnTypeRef(transformer, ResolutionMode.ContextIndependent)
                }
            }

            resolveAnonymousFunctionExplicitParameterTypes(anonFunc)

            if (data is ResolutionMode.ContextDependent ||
                data is ResolutionMode.WithExpectedType && !data.forceFullCompletion
            ) {
                // 已有 expected shape 不等于本层获准 FULL；候选 atom 负责后续真正的 body completion。
                components.dataFlowAnalyzer.enterAnonymousFunctionExpression(anonymousFunctionExpression)
                context.storeContextForAnonymousFunction(anonFunc)
                return@withClearedEffectHandlers anonymousFunctionExpression
            }

            components.syntheticCallGenerator.resolveAnonymousFunctionExpressionWithSyntheticOuterCall(
                anonymousFunctionExpression = anonymousFunctionExpression,
                expectedTypeData = data as? ResolutionMode.WithExpectedType,
                context = transformer.resolutionContext,
            )
        }
    }

    /**
     * 解析 lambda 显式形参类型。
     *
     * 匿名函数没有 expected function type 时仍然可以通过显式形参类型独立定型；
     * 如果先按未解析 typeRef 判断是否推迟，会让 `let f = {x: T => ...}` 这类声明
     * 在隐式声明缓存写回时保留 `CfirImplicitTypeRef`。
     */
    private fun resolveAnonymousFunctionExplicitParameterTypes(anonymousFunction: CfirAnonymousFunction) {
        val config = currentTypeResolutionConfiguration()

        for (parameter in anonymousFunction.valueParameters) {
            val typeRef = parameter.returnTypeRef
            if (typeRef is CfirImplicitTypeRef || typeRef is CfirResolvedTypeRef) continue
            parameter.replaceReturnTypeRef(
                specificTypeResolverTransformer.transformTypeRef(typeRef, config),
            )
        }
    }

    /**
     * 表达式阶段解析局部类型引用时，必须携带当前容器链上的类型参数。
     * Kotlin FIR 通过 tower data 的 member type-parameter scope 统一暴露；
     * CFIR 的显式 typeRef 解析配置在这里补齐同一作用域信息。
     */
    private fun currentTypeResolutionConfiguration(): CfirTypeResolutionConfiguration {
        val additionalTypeParameters =
            context.containers
                .asSequence()
                .flatMap { extractTypeParameters(it).asSequence() }
                .toList()

        return CfirTypeResolutionConfiguration(
            scopes = components.createCurrentScopeList(),
            containingClassDeclarations = context.containingClassDeclarations.toList(),
            useSiteFile = context.file,
            topContainer = context.containerIfAny,
        ).withAdditionalTypeParameters(additionalTypeParameters)
    }

    // ── Range ─────────────────────────────────────────────────────────────────

    /**
     * 解析 range 表达式并构造 `Range<T>` 类型。
     *
     * 外层目标既可能直接是 `Range<T>`，也可能是由 Range 实现的接口；两者都必须
     * 先反推出具体 `Range<T>`，再以 `T` 检查两个端点。没有可用目标时才按端点类型推断。
     */
    override fun transformRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: ResolutionMode,
    ): CfirExpression {
        val expectedRangeType = data.expectedTypeOrNull?.rangeTypeForExpectedType(session)
        val elementType = expectedRangeType?.typeArguments?.singleOrNull()?.type
        val endpointResolutionMode =
            elementType?.let(::withExpectedType)
                ?: ResolutionMode.ContextDependent
        rangeExpression.transformAnnotations(transformer, data)
        if (!CfirMissingRangeEndpoint.isStart(rangeExpression.start)) {
            rangeExpression.transformStart(
                transformer,
                if (elementType == null && rangeExpression.start !is CfirLiteralExpression) {
                    ResolutionMode.ContextIndependent
                } else {
                    endpointResolutionMode
                },
            )
        }
        if (!CfirMissingRangeEndpoint.isEnd(rangeExpression.end)) {
            rangeExpression.transformEnd(
                transformer,
                if (elementType == null && rangeExpression.end !is CfirLiteralExpression) {
                    ResolutionMode.ContextIndependent
                } else {
                    endpointResolutionMode
                },
            )
        }
        rangeExpression.transformStep(transformer, withExpectedType(ConePrimitiveType.INT64))
        val resolvedElementType = elementType ?: inferRangeElementType(rangeExpression)
        // 类型综合结束后再定型 literal；复用首次求值节点，不重放 CFG 求值事件。
        for (endpoint in listOf(rangeExpression.start, rangeExpression.end)) {
            if (endpoint is CfirLiteralExpression) resolveLiteralType(endpoint, withExpectedType(resolvedElementType))
        }
        // 官方 ChkRangeExpr/SynRangeExpr：端点用推断出的元素类型检查失败（端点为错误表达式）时，
        // 整个 range 表达式为 invalid 类型，而不是 Range<elemTy>。错误类型短路后，
        // 外层对 range 的操作（+、invoke 等）不再产生级联诊断。
        val errorEndpointType = rangeExpression.errorEndpointTypeOrNull()
        rangeExpression.replaceConeTypeOrNull(
            if (errorEndpointType != null) {
                errorEndpointType.propagatedErrorTypeOrNull() ?: errorEndpointType
            } else {
                constructNamedType(
                    classId = StdlibClassIds.Range,
                    typeArguments = listOf(resolvedElementType),
                )
            },
        )
        return rangeExpression
    }

    /**
     * 返回 range 表达式中类型为错误的端点类型（start/end/step），用于错误类型短路。
     */
    private fun CfirRangeExpression.errorEndpointTypeOrNull(): ConeCangJieType? {
        val endpointTypes =
            listOfNotNull(
                start.coneTypeOrNull.takeUnless { CfirMissingRangeEndpoint.isStart(start) },
                end.coneTypeOrNull.takeUnless { CfirMissingRangeEndpoint.isEnd(end) },
                step?.coneTypeOrNull,
            )
        return endpointTypes
            .firstOrNull { it is ConeErrorType }
    }

    // ── Spawn ─────────────────────────────────────────────────────────────────

    /**
     * 解析 `spawn` 表达式。
     *
     * 官方 `ChkSpawnExpr` 在外层目标类型是 `Future<T>` 时，会把 task 按 `() -> T`
     * 检查；没有目标类型时才先综合 task 返回类型再构造 `Future<returnType>`。
     */
    override fun transformSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: ResolutionMode,
    ): CfirExpression {
        if (spawnExpression.calleeReference is CfirResolvedNamedReference && spawnExpression.coneTypeOrNull != null) return spawnExpression
        spawnExpression.transformAnnotations(transformer, data)
        spawnExpression.transformThreadContextArgument(transformer, ResolutionMode.ContextIndependent)
        // 独立函数 target 和 tower 上下文来自 RAW task；正文由普通 postponed lambda 完成，
        // Future<Int8>/Unit 的外部约束在第一次真正正文解析前进入同一候选系统。
        spawnExpression.transformTask(transformer, ResolutionMode.ContextDependent)
        components.syntheticCallGenerator.generateCalleeForSpawnExpression(spawnExpression, transformer.resolutionContext, data)
        components.callCompleter.completeCall(spawnExpression, data, skipEvenPartialCompletion = !data.forceFullCompletion)
        components.dataFlowAnalyzer.exitSpawnExpression(spawnExpression)
        return spawnExpression
    }

    /**
     * 解析 `synchronized(monitor) { body }` 表达式。
     *
     * 对齐官方 `ChkSyncExpr`（`external/cangjie_compiler/src/Sema/TypeCheckExpr/SynchronizedExpr.cpp`）：
     * - 锁对象按 `std.sync.Lock` 检查，非 `Lock` 时对锁对象报告类型不匹配；即使锁对象 ill-typed 也会继续检查同步体；
     * - 同步体在外层期望类型下检查（`tgtTy`），整个 `synchronized` 表达式的结果类型等于同步体类型；
     * - 同步体综合错误时整个表达式为错误类型，避免外层对未来错误结果的成员访问产生级联诊断。
     */
    override fun transformSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: ResolutionMode,
    ): CfirExpression {
        synchronizedExpression.transformAnnotations(transformer, data)
        components.dataFlowAnalyzer.enterSynchronizedExpression(synchronizedExpression)

        // 锁对象：先独立综合自身类型，再按 std.sync.Lock 校验；不匹配时把锁对象改写为 TYPE_MISMATCH 错误表达式。
        synchronizedExpression.transformMonitor(transformer, ResolutionMode.ContextIndependent)
        checkSynchronizedMonitor(synchronizedExpression)

        // 同步体：继承外层期望类型（ChkSyncExpr 在目标 tgtTy 下检查 body），结果类型 = 同步体类型。
        synchronizedExpression.transformBody(
            transformer,
            if (data.isValueDiscarded) data else withExpectedType(data.expectedTypeOrNull),
        )

        val bodyType = synchronizedExpression.body.coneTypeOrNull ?: builtinTypes.unitType
        val resultType =
            if (bodyType is ConeErrorType) {
                bodyType.propagatedErrorTypeOrNull() ?: bodyType
            } else {
                IdealTypeResolver.resolveIfIdeal(bodyType, data.expectedTypeOrNull)
            }
        synchronizedExpression.replaceConeTypeOrNull(resultType)
        components.dataFlowAnalyzer.exitSynchronizedExpression(synchronizedExpression)
        return synchronizedExpression
    }

    /**
     * 校验 `synchronized` 表达式的锁对象是否为 `std.sync.Lock` 类型。
     *
     * 官方 `ChkSyncExpr` 用 `Check(ctx, lockDecl->ty, se.mutex)` 检查锁对象：不匹配时报类型不匹配，
     * 但仍需继续检查同步体，因此这里只改写锁对象节点本身，不短路同步体解析。
     */
    private fun checkSynchronizedMonitor(synchronizedExpression: CfirSynchronizedExpression) {
        val monitorType = synchronizedExpression.monitor.coneTypeOrNull ?: return
        if (monitorType is ConeErrorType) return
        // 官方 `ChkSyncExpr` 取锁声明用的是 `importManager.GetSyncDecl("Lock")`，而该查询只在
        // `sync` 包被导入（其 CJO 已装载）时才有结果：未导入时官方不校验锁对象，
        // 只在锁对象上报 `sema_use_expr_without_import`（由 `CfirExpressionImportChecker` 承担）。
        if (!components.file.importsPackageOrMember(SYNC_PACKAGE_FQ_NAME)) return
        // `std.sync.Lock` 是编译器内建锁接口；无法解析时跳过锁校验，避免 std 缺失场景下引入噪音。
        val lockClassId = ClassId(SYNC_PACKAGE_FQ_NAME, Name.identifier("Lock"))
        val lockDeclaration =
            session.typeResolver.resolveClass(lockClassId)
                ?: return
        if (lockDeclaration !is CfirInterface) return
        // 库类型使用固定 symbol lookup tag，必须从真实声明构造，不能手造同名的另一 constructor。
        val lockType = lockDeclaration.symbol.constructType()
        if (AbstractTypeChecker.isSubtypeOf(session.typeContext, monitorType, lockType) == true) return
        val wrappedMonitor = synchronizedExpression.monitor.asTypeMismatchExpression(lockType, monitorType)
        (synchronizedExpression as CfirSynchronizedExpressionImpl).monitor = wrappedMonitor
    }

    /**
     * 对已经完成候选选择的访问表达式补齐调用完成或 callee 类型。
     *
     * 带候选的引用交给 call completer；已解析命名引用但表达式类型缺失时，从 callee 元素合成类型。
     */
    private fun <T> completeResolvedAccess(
        access: T,
        data: ResolutionMode,
    ): T where T : CfirExpression, T : CfirResolvable {
        val candidateReference = access.calleeReference as? CfirNamedReferenceWithCandidate
        if (candidateReference != null) {
            access.replaceInitializerReferenceIfNeeded()?.let { return it }
            return components.callCompleter.completeCall(access, data)
        }

        access.replaceInitializerReferenceIfNeeded()?.let { return it }

        if (access.coneTypeOrNull == null) {
            when (access.calleeReference) {
                is CfirResolvedNamedReference,
                is CfirErrorNamedReference,
                -> access.replaceConeTypeOrNull(components.typeFromCallee(access))

                else -> Unit
            }
        }
        return access
    }

    /**
     * initializer 中需要在解析阶段改写的自引用。
     */
    private fun <T> T.replaceInitializerReferenceIfNeeded(): T? where T : CfirExpression, T : CfirResolvable =
        replaceCurrentFieldInitializerReferenceIfNeeded()

    /**
     * 字段 initializer 中，裸名字引用当前字段自身时，官方解析阶段报未声明名。
     *
     * 显式 `this.a` 保持为成员访问，交给初始化检查报告初始化前使用。
     */
    private fun <T> T.replaceCurrentFieldInitializerReferenceIfNeeded(): T? where T : CfirExpression, T : CfirResolvable {
        val field = context.fieldBeingInitialized ?: return null
        if ((this as? CfirQualifiedAccessExpression)?.explicitReceiver != null) return null
        val reference = calleeReference
        val resolvedSymbol =
            when (reference) {
                is CfirNamedReferenceWithCandidate -> reference.candidateSymbol
                is CfirResolvedNamedReference -> reference.resolvedSymbol
                else -> return null
            }
        if (resolvedSymbol != field.symbol) return null

        val namedReference = reference as? CfirNamedReference ?: return null
        val diagnostic = ConeUnresolvedNameError(namedReference.name)
        replaceCalleeReference(
            buildErrorNamedReference {
                source = namedReference.source
                name = namedReference.name
                this.diagnostic = diagnostic
            },
        )
        replaceConeTypeOrNull(ConeErrorType(diagnostic))
        return this
    }

    // ── Stdlib / ClassId Helpers ──────────────────────────────────────────────

    /**
     * 构造标准库 `String` 类型。
     *
     * 优先使用当前 session 中可见的类符号以保留具体分类；符号缺失时构造 lookup-tag 类型用于恢复。
     */
    private fun stdlibStringType(): ConeCangJieType {
        val symbol = components.symbolProvider.getClassLikeSymbolByClassId(StdlibClassIds.String)
        if (symbol != null) {
            return constructClassLikeType(symbol, StdlibClassIds.String, emptyList())
        }
        return ConeClassLikeType(StdlibClassIds.String.toLookupTag())
    }

    /**
     * 根据 [ClassId] 和类型实参构造分类器类型。
     *
     * 若符号可解析，则按实际声明种类构造 class/interface/struct/enum/typealias/primitive 类型；
     * 否则保留 lookup tag 以便后续阶段继续错误恢复。
     */
    private fun constructNamedType(
        classId: ClassId,
        typeArguments: List<ConeTypeProjection> = emptyList(),
    ): ConeCangJieType {
        val symbol = components.symbolProvider.getClassLikeSymbolByClassId(classId)
        return if (symbol != null) {
            constructClassLikeType(symbol, classId, typeArguments)
        } else {
            ConeClassLikeType(classId.toLookupTag(), typeArguments)
        }
    }

    /**
     * optional chain 的结果语义始终是 `Option<result>`。
     *
     * 对位最内层 Some(selector)，即使 selector 已经是 Option 也保留新的一层。
     */
    private fun liftOptionalChainResultType(resultType: ConeCangJieType): ConeCangJieType =
        constructNamedType(
            classId = StdlibClassIds.Option,
            typeArguments = listOf(resultType),
        )

    /**
     * 按已解析符号种类构造对应的 Cone 类型。
     *
     * 该函数集中维护标准库 helper 对 class-like、typealias、primitive、struct 和 enum 的类型映射。
     */
    private fun constructClassLikeType(
        symbol: CfirClassLikeSymbol<*>,
        classId: ClassId,
        typeArguments: List<ConeTypeProjection>,
    ): ConeCangJieType =
        when (symbol) {
            is CfirTypeAliasSymbol -> {
                ConeTypeAliasType(classId, typeArguments = typeArguments)
            }

            is CfirPrimitiveTypeSymbol -> {
                ConePrimitiveType(symbol.kind)
            }

            is CfirBuiltInTypeSymbol -> {
                error(
                    "Built-in type ${symbol.name} has no Cone mapping yet; complete its semantic type construction before using it",
                )
            }

            is CfirInterfaceSymbol -> {
                ConeClassLikeType(symbol.toLookupTag(), typeArguments, isInterface = true)
            }

            is CfirStructSymbol -> {
                ConeStructType(symbol.toLookupTag(), typeArguments)
            }

            is CfirEnumSymbol -> {
                ConeEnumType(symbol.toLookupTag(), typeArguments, isRefEnum = symbol.isRefEnum)
            }

            else -> {
                ConeClassLikeType(symbol.toLookupTag(), typeArguments)
            }
        }

    // ── Common Supertype ──────────────────────────────────────────────────────

    /** 最终表达式类型使用仓颉可见 Join，已有子诊断只传播，不转成新的 Join 错误。 */
    private fun visibleControlFlowResultType(
        types: List<ConeCangJieType>,
        constructName: String,
    ): ConeCangJieType {
        types.filterIsInstance<ConeErrorType>().firstOrNull()?.let {
            return ConeErrorType(ConeUnreportedDuplicateDiagnostic(it.diagnostic))
        }
        return session.typeContext.commonVisibleSuperTypeOrNull(types)
            ?: ConeErrorType(ConeIncompatibleExpressionTypesError(constructName, types))
    }

    /**
     * 计算表达式分支类型的公共父类型。
     *
     * `Nothing` 不参与非空分支 Join；所有分支均为 `Nothing` 时保持 `Nothing`，
     * 类型上下文无法给出公共父类型时使用 `Any` 作为恢复类型。
     */
    private fun commonSupertype(types: List<ConeCangJieType>): ConeCangJieType {
        if (types.isEmpty()) return builtinTypes.unitType
        val first = types.first()
        if (types.all { it == first }) return first

        val nonNothing = types.filter { it != ConePrimitiveType.NOTHING }
        if (nonNothing.isEmpty()) return ConePrimitiveType.NOTHING
        if (nonNothing.size == 1) return nonNothing.first()

        return session.typeContext.commonSuperTypeOrNull(nonNothing) ?: ConeAnyType
    }

    /**
     * 解析 effect command pattern 中的类型引用。
     *
     * 配置会补充当前容器链上的类型参数，保证 handler 内的局部/成员类型参数能够被 pattern 类型引用看到。
     */
    private fun resolveCommandPatternTypeRefs(commandPattern: CfirCommandTypePattern) {
        commandPattern.transformTypeRefs(
            specificTypeResolverTransformer,
            currentTypeResolutionConfiguration(),
        )
    }

    /**
     * 解析 catch pattern 并把 catch binding 变量写入当前作用域。
     *
     * 多个 catch 类型会合成公共父类型；没有显式类型时使用标准库 `Exception` 作为绑定变量类型。
     */
    private fun resolveCatchPattern(pattern: CfirPattern) {
        val type = checkNotNull(pattern.semanticTypeRef?.coneTypeOrNull)
        val bindingType = if (type is ConeErrorType) ConeErrorType(ConeUnreportedDuplicateDiagnostic(type.diagnostic)) else type
        val inner =
            when (pattern) {
                is CfirCatchPattern -> pattern.nestedPattern
                is CfirWildcardPattern, is CfirExpressionPattern -> pattern
                else -> error("Catch must retain its exception, wildcard or error pattern role")
            }
        resolvePatternBindingTypes(inner, bindingType, specificTypeResolverTransformer)
        for (binding in inner.bindingVariables()) {
            binding.transform<CfirElement, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
            context.storeVariable(binding, session)
        }
    }

    /** Native ChkExceptTypePattern 拒绝空类型集合；Wildcard 由独立模式表达，不补一个异常类型列表。 */
    private fun resolveCatchPatternType(pattern: CfirPattern) {
        when (pattern) {
            is CfirCatchPattern -> {
                resolveCatchPatternTypeRefs(pattern)
                pattern.replaceTypeRefs(
                    pattern.typeRefs.map { reference ->
                        val type = checkNotNull(reference.coneTypeOrNull)
                        if (type is ConeErrorType) {
                            reference
                        } else if (!type.fullyExpandedType(session).isNothing && isExceptionLikeType(type)) {
                            reference
                        } else {
                            reference.resolvedTypeFromPrototype(ConeErrorType(ConeInvalidCatchTypeError), reference.source)
                        }
                    },
                )
                val types = pattern.typeRefs.map { checkNotNull(it.coneTypeOrNull) }
                val error = types.filterIsInstance<ConeErrorType>().firstOrNull()
                val result =
                    when {
                        error != null -> {
                            ConeErrorType(ConeUnreportedDuplicateDiagnostic(error.diagnostic))
                        }

                        types.isEmpty() -> {
                            ConeErrorType(ConeUnreportedDuplicateDiagnostic(ConeInvalidCatchTypeError))
                        }

                        else -> {
                            session.typeContext.commonVisibleSuperTypeOrNull(types)
                                ?: ConeErrorType(ConeIncompatibleExpressionTypesError("pattern", types))
                        }
                    }
                pattern.replaceSemanticTypeRef(result.toCfirResolvedTypeRef(pattern.source))
            }

            is CfirWildcardPattern -> {
                pattern.replaceSemanticTypeRef(constructNamedType(StdlibClassIds.Exception).toCfirResolvedTypeRef(pattern.source))
            }

            is CfirExpressionPattern -> {
                pattern.transformExpression(transformer, ResolutionMode.ContextIndependent)
                val error =
                    checkNotNull(pattern.expression.coneTypeOrNull as? ConeErrorType) {
                        "Recovered catch pattern must retain its real error expression"
                    }
                pattern.replaceSemanticTypeRef(error.toCfirResolvedTypeRef(pattern.source))
            }

            else -> {
                error("Catch must retain its exception, wildcard or error pattern role")
            }
        }
    }

    /** catch 类型头只解析实际异常 Type 槽；整体 P 类型由完整模式检查发布。 */
    private fun resolveCatchPatternTypeRefs(pattern: CfirPattern) {
        when (pattern) {
            is CfirCatchPattern -> pattern.transformTypeRefs(specificTypeResolverTransformer, currentTypeResolutionConfiguration())
            is CfirWildcardPattern -> Unit
            is CfirExpressionPattern -> pattern.transformExpression(transformer, ResolutionMode.ContextIndependent)
            else -> error("Catch must retain its exception, wildcard or error pattern role")
        }
    }

    /** 在类型的超类型链上查找标准库 effect `Command` 类型。 */
    private fun findCommandSupertype(type: ConeCangJieType?): ConeClassLikeType? {
        if (type == null) return null
        return collectSupertypeChain(type, session.typeContext)
            .filterIsInstance<ConeClassLikeType>()
            .firstOrNull { it.lookupTag.classId == StdlibClassIds.Command }
    }

    /** 判断类型是否可以作为 `resume throwing` 的异常类结果。 */
    private fun isExceptionLikeType(type: ConeCangJieType): Boolean {
        val exceptionType = constructNamedType(StdlibClassIds.Exception)
        val errorType = constructNamedType(StdlibClassIds.Error)
        return AbstractTypeChecker.isSubtypeOf(session.typeContext, type, exceptionType) == true ||
            AbstractTypeChecker.isSubtypeOf(session.typeContext, type, errorType) == true
    }

    /**
     * 归一化参与 Join 的类型。
     *
     * 错误类型如果携带 delegated type，则使用 delegated type 参与分支合成，
     * 保留错误诊断的同时避免 Join 被错误包装阻断。
     */
    private fun normalizeTypeForJoin(type: ConeCangJieType?): ConeCangJieType? =
        when (type) {
            is ConeErrorType -> type.delegatedType ?: type
            else -> type
        }

    /**
     * 在解析匿名函数时暂时清空 effect handler 栈。
     *
     * handler 上下文不应跨越函数边界进入 lambda/body，因此这里保存外层快照，
     * block 执行完成后再恢复。
     */
    private inline fun <T> withClearedEffectHandlers(block: () -> T): T {
        if (effectHandlerStack.isEmpty()) return block()

        val snapshot = effectHandlerStack.toList()
        effectHandlerStack.clear()
        return try {
            block()
        } finally {
            effectHandlerStack.addAll(snapshot)
        }
    }

    /**
     * 广度优先收集一个类型的超类型闭包。
     *
     * 该 helper 服务于 effect command / exception-like 判定，使用 visited 集合避免递归继承环导致无限遍历。
     */
    private fun collectSupertypeChain(
        type: ConeCangJieType,
        context: ConeInferenceContext,
    ): List<ConeCangJieType> {
        val result = mutableListOf<ConeCangJieType>()
        val visited = mutableSetOf<ConeCangJieType>()
        val queue = ArrayDeque<ConeCangJieType>()
        queue.add(type)
        visited.add(type)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            result += current
            val constructor = with(context) { (current as? ConeRigidType)?.typeConstructor() } ?: continue
            val supertypes =
                with(context) {
                    constructor.supertypes().mapNotNull { it as? ConeCangJieType }
                }
            supertypes.forEach { supertype ->
                if (visited.add(supertype)) queue.add(supertype)
            }
        }
        return result
    }

    // ── Scope Utilities ───────────────────────────────────────────────────────

    /** 在新的空局部作用域里执行 [block]，退出后恢复外层作用域。薄壳包装 `context.forBlock`。 */
    private inline fun <T> withNewLocalScope(crossinline block: () -> T): T = context.forBlock(session) { block() }

    /**
     * `super` receiver 的定型和合法性诊断分离：
     * 1. class 内的合法 `super` 仍只绑定当前 class 声明的直接 concrete 父类型；
     * 2. interface 内的非法 `super` 先绑定直接父接口做错误恢复，避免 selector/call 级联；
     * 3. struct/enum 等非 class/interface owner 不合成可用 receiver 类型。
     *
     * 合法性本身由 `CfirIllegalSuperReferenceChecker` 按官方规则统一报告。
     */
    private fun resolveImplicitSuperReceiverType(owner: CfirClassDeclaration): ConeCangJieType {
        val directReceiverSuperTypes = owner.directSuperReceiverTypes()
        return when (directReceiverSuperTypes.size) {
            1 -> directReceiverSuperTypes.single()
            0 -> errorType("`super` requires a direct receiver supertype in ${owner.name}")
            else -> errorType("`super` is ambiguous because ${owner.name} declares multiple direct receiver supertypes")
        }
    }

    /**
     * 预留给未来显式 `super<T>` / `super<Base>` 语法：
     * 即使语法层已经指定了目标类型，也必须严格受当前 owner 可绑定的直接父类型约束。
     */
    private fun resolveExplicitSuperReceiverType(
        owner: CfirClassDeclaration,
        resolvedSuperTypeRef: CfirResolvedTypeRef,
    ): ConeCangJieType {
        val requestedType = resolvedSuperTypeRef.coneType
        if (!requestedType.isDirectSuperReceiverTypeFor(owner)) {
            return errorType("`super` can only target a direct receiver supertype of ${owner.name}")
        }

        val directReceiverSuperTypes = owner.directSuperReceiverTypes()
        if (directReceiverSuperTypes.none { it == requestedType }) {
            return errorType("`super` can only target a direct receiver supertype of ${owner.name}")
        }

        return requestedType
    }

    /**
     * 提取当前 owner 中可用于 `super` receiver 恢复的直接父类型。
     *
     * class 的合法 receiver 只取 concrete 父类型；若源码只声明接口父类型，则按官方
     * `AddObjectSuperClass` 语义补入隐式 `Object` receiver。interface 分支只服务非法
     * `super` 后续成员解析恢复，因此只取直接父接口，合法性不在这里放行。
     */
    private fun CfirClassDeclaration.directSuperReceiverTypes(): List<ConeCangJieType> {
        val declaredReceiverTypes =
            superTypeRefs
                .mapNotNull { superTypeRef ->
                    superTypeRef.classifyDeclaredSupertype(session).scopeTraversalTypeOrNull()
                }.filter { candidate -> candidate.isDirectSuperReceiverTypeFor(this) }
        return declaredReceiverTypes.withImplicitClassObjectSuperReceiverType(this)
    }

    /**
     * 普通 class 没有显式 concrete 父类时，官方前置检查会补 `std.core.Object`。
     * body resolve 的 `super` receiver 候选需要与类型系统和 member scope 共享同一层继承语义。
     */
    private fun List<ConeCangJieType>.withImplicitClassObjectSuperReceiverType(owner: CfirClassDeclaration): List<ConeCangJieType> {
        if (owner !is CfirClass) return this
        if (owner.symbol.classId == StdlibClassIds.Object) return this
        if (any { candidate -> candidate.isConcreteSuperclassCandidate() }) return this

        val implicitObject = ConeClassLikeType(StdlibClassIds.Object.toLookupTag())
        return (this + implicitObject).distinct()
    }

    /** 判断类型是否可作为当前 owner 的 `super` receiver 类型。 */
    private fun ConeCangJieType.isDirectSuperReceiverTypeFor(owner: CfirClassDeclaration): Boolean =
        when (owner) {
            is CfirClass -> this is ConeClassLikeType && !isInterface
            is CfirInterface -> this is ConeClassLikeType && isInterface
            else -> false
        }

    /** 判断类型是否占用 class 的 concrete 父类槽位。 */
    private fun ConeCangJieType.isConcreteSuperclassCandidate(): Boolean = this is ConeClassLikeType && !isInterface

    // ── Small Extension Utilities ─────────────────────────────────────────────

    /** 按上下文无关模式解析当前表达式，用于 subject、iterable、receiver 等独立定型位置。 */
    private fun CfirExpression.resolveIndependently() {
        transform<CfirElement, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
    }

    /** 在表达式已独立定型后，按上下文无关模式解析可选 block 体。 */
    private fun CfirExpression.resolveIndependently(body: CfirBlock?) {
        body?.transform<CfirElement, ResolutionMode>(transformer, ResolutionMode.ContextIndependent)
    }

    /**
     * 从解析模式中提取外层 expected type。
     *
     * 只有 [ResolutionMode.WithExpectedType] 携带 expected type；其他模式返回 `null`。
     */
    private val ResolutionMode.expectedTypeOrNull: ConeCangJieType?
        get() = (this as? ResolutionMode.WithExpectedType)?.expectedTypeRef?.coneType

    /**
     * 由当前组合表达式的 result-type owner 固化 assignment RHS mismatch。
     *
     * 该 helper 只读取当前 frame 的根 identity；调用方必须传入结果类型 owner 算出的实际类型，
     * 因而不会依据 assignment 的 receiver、RHS 语法或最终 ConeErrorType 逆向猜测语义。
     */
    private fun recordAssignmentRhsTypeMismatchIfNeeded(
        expression: CfirExpression,
        actualType: ConeCangJieType?,
        rhsRootValidity: CfirAssignmentRhsRootValidity =
            CfirAssignmentRhsRootValidity.INVALID_AFTER_MISMATCH,
        primaryDiagnostic: CfirAssignmentTypeMismatchPrimaryDiagnostic =
            CfirAssignmentTypeMismatchPrimaryDiagnostic.TypeMismatch,
    ) {
        val actual = actualType ?: return
        if (actual is ConeErrorType) return
        val expected = context.assignmentExpectedTypeForRoot(expression) ?: return
        // 未固定输入先进入同一赋值约束系统；完成后才发布最终的类型不匹配产品。
        if (actual.contains { it is ConeTypeVariableType || it is ConeStubType } ||
            expected.contains { it is ConeTypeVariableType || it is ConeStubType }
        ) {
            return
        }
        if (AbstractTypeChecker.isSubtypeOf(session.typeContext, actual, expected) == true) return
        context.recordExpectedTypeRootMismatch(
            expression = expression,
            actualType = actual,
            primaryDiagnostic = primaryDiagnostic,
            rhsRootValidity = rhsRootValidity,
        )
    }

    /** 最终 lhs/rhs 已落树后补齐本次赋值的结果产品，保留已经确定的源码失败。 */
    internal fun completeAssignmentTypeMismatch(assignment: CfirAssignment) {
        if (assignment.typeMismatchOutcome != null || assignment.augmentedOperation != null ||
            assignment.lValue is CfirTupleLiteral
        ) {
            return
        }
        val outcome =
            context.withAssignmentRhs(assignment.rValue, assignment.lValue.coneTypeOrNull) {
                recordAssignmentRhsTypeMismatchIfNeeded(assignment.rValue, assignment.rValue.coneTypeOrNull)
            }
        assignment.replaceTypeMismatchOutcome(outcome)
    }

    /**
     * 对齐官方 `SynRangeExprInferElemTy` 的推断顺序。
     */
    private fun inferRangeElementType(rangeExpression: CfirRangeExpression): ConeCangJieType {
        val startType = rangeExpression.start.coneTypeOrNull
        val useStartType = rangeExpression.start !is CfirLiteralExpression || rangeExpression.end is CfirLiteralExpression
        if (startType != null && startType !is ConeErrorType && !startType.isNothing && useStartType) {
            return normalizeRangeElementType(startType)
        }

        val endType = rangeExpression.end.coneTypeOrNull
        if (endType != null && endType !is ConeErrorType && !endType.isNothing) {
            return normalizeRangeElementType(endType)
        }

        if (startType != null && startType !is ConeErrorType) {
            return normalizeRangeElementType(startType)
        }

        return ConePrimitiveType.INT64
    }

    /**
     * 归一化 range 元素类型。
     *
     * ideal integer 在没有更强上下文时按仓颉默认规则落到 `Int64`，其他 ideal type 通过统一 resolver 消解。
     */
    private fun normalizeRangeElementType(type: ConeCangJieType): ConeCangJieType {
        val normalized = IdealTypeResolver.resolveIfIdeal(type, null)
        return if (normalized is ConePrimitiveType && normalized.kind == PrimitiveTypeKind.IDEAL_INT) {
            ConePrimitiveType.INT64
        } else {
            normalized
        }
    }

    /**
     * 解析限定访问上的显式类型实参。
     *
     * 访问表达式可能出现在局部/成员泛型上下文中，因此这里补齐当前容器链类型参数后再解析 typeRef。
     */
    private fun <T : CfirQualifiedAccessExpression> resolveAccessTypeArguments(access: T): T {
        if (access.typeArguments.isEmpty()) return access
        val config = currentTypeResolutionConfiguration()

        val resolvedTypeArguments =
            access.typeArguments.map { typeRef ->
                when (typeRef) {
                    is CfirResolvedTypeRef -> typeRef
                    is CfirImplicitTypeRef -> typeRef
                    else -> specificTypeResolverTransformer.transformTypeRef(typeRef, config)
                }
            }

        access.replaceTypeArguments(resolvedTypeArguments)
        return access
    }

    /**
     * 解析显式 `super<T>` 目标类型引用。
     *
     * 已解析或隐式 typeRef 直接复用；普通 typeRef 使用当前容器类型参数上下文完成解析。
     */
    private fun resolveSuperTypeRef(typeRef: CfirTypeRef): CfirTypeRef {
        if (typeRef is CfirResolvedTypeRef || typeRef is CfirImplicitTypeRef) return typeRef
        return specificTypeResolverTransformer.transformTypeRef(
            typeRef,
            currentTypeResolutionConfiguration(),
        )
    }

    /**
     * 提取声明自身携带的类型参数列表。
     *
     * 该 helper 用于构造局部 typeRef 解析配置，覆盖 class、callable、extend、pattern variable
     * 和宏声明等可能把类型参数暴露给表达式阶段的声明节点。
     */
    private fun extractTypeParameters(declaration: CfirDeclaration): List<CfirTypeParameter> =
        when (declaration) {
            is CfirClass -> declaration.typeParameters
            is CfirInterface -> declaration.typeParameters
            is CfirStruct -> declaration.typeParameters
            is CfirEnum -> declaration.typeParameters
            is CfirMacroDeclaration -> declaration.typeParameters
            is CfirMainFunction -> declaration.typeParameters
            is CfirFinalizer -> declaration.typeParameters
            is CfirConstructor -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()
            is CfirFunction -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()
            is CfirProperty -> declaration.typeParameters
            is CfirFieldVariable -> declaration.typeParameters
            is CfirValueParameter -> declaration.typeParameters
            is CfirExtend -> declaration.typeParameters
            is CfirTypeAlias -> declaration.typeParameters
            is CfirPatternVariable -> declaration.typeParameters
            is CfirEnumConstructor -> declaration.typeParameters.filterIsInstance<CfirTypeParameter>()
            else -> emptyList()
        }
}
