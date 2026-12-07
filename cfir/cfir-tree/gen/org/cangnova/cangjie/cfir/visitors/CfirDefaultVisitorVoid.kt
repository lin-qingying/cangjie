

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir.visitors

import org.cangnova.cangjie.cfir.CfirFeaturesDirective
import org.cangnova.cangjie.cfir.CfirFunctionBodyOwner
import org.cangnova.cangjie.cfir.CfirIterationOwner
import org.cangnova.cangjie.cfir.CfirTargetElement
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirCodeFragment
import org.cangnova.cangjie.cfir.declarations.CfirConstructedClassTypeParameterRef
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirErrorPrimaryConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirInvalidDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMacroExpansionDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvedDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirResolvedImport
import org.cangnova.cangjie.cfir.declarations.CfirResourceVariable
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParametersOwner
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArrayCreationExpression
import org.cangnova.cangjie.cfir.expressions.CfirArrayLiteral
import org.cangnova.cangjie.cfir.expressions.CfirAssignment
import org.cangnova.cangjie.cfir.expressions.CfirAugmentedAssignment
import org.cangnova.cangjie.cfir.expressions.CfirBinaryExpression
import org.cangnova.cangjie.cfir.expressions.CfirBinaryOp
import org.cangnova.cangjie.cfir.expressions.CfirBlock
import org.cangnova.cangjie.cfir.expressions.CfirBreakExpression
import org.cangnova.cangjie.cfir.expressions.CfirCall
import org.cangnova.cangjie.cfir.expressions.CfirCallExpression
import org.cangnova.cangjie.cfir.expressions.CfirCatch
import org.cangnova.cangjie.cfir.expressions.CfirComparisonExpression
import org.cangnova.cangjie.cfir.expressions.CfirContinueExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionArgument
import org.cangnova.cangjie.cfir.expressions.CfirHandleClause
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirIncrementDecrementExpression
import org.cangnova.cangjie.cfir.expressions.CfirInoutArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirJump
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.cfir.expressions.CfirLazyExpression
import org.cangnova.cangjie.cfir.expressions.CfirLetPatternDestructorExpression
import org.cangnova.cangjie.cfir.expressions.CfirLetPatternExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLoopExpression
import org.cangnova.cangjie.cfir.expressions.CfirLoopJump
import org.cangnova.cangjie.cfir.expressions.CfirMatchBranch
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirNativeConditionMatchCase
import org.cangnova.cangjie.cfir.expressions.CfirNativeConditionMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNativeMatchCase
import org.cangnova.cangjie.cfir.expressions.CfirNativeMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNativeTryExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalChainExpression
import org.cangnova.cangjie.cfir.expressions.CfirOptionalExpression
import org.cangnova.cangjie.cfir.expressions.CfirPerformExpression
import org.cangnova.cangjie.cfir.expressions.CfirPointerExpression
import org.cangnova.cangjie.cfir.expressions.CfirPrimitiveTypeExpression
import org.cangnova.cangjie.cfir.expressions.CfirQuoteExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.CfirResolvedSpawnExpression
import org.cangnova.cangjie.cfir.expressions.CfirResumeExpression
import org.cangnova.cangjie.cfir.expressions.CfirReturnExpression
import org.cangnova.cangjie.cfir.expressions.CfirSpawnExpression
import org.cangnova.cangjie.cfir.expressions.CfirStatement
import org.cangnova.cangjie.cfir.expressions.CfirStringInterpolation
import org.cangnova.cangjie.cfir.expressions.CfirSubscriptExpression
import org.cangnova.cangjie.cfir.expressions.CfirSuperReceiverExpression
import org.cangnova.cangjie.cfir.expressions.CfirSynchronizedExpression
import org.cangnova.cangjie.cfir.expressions.CfirThrowExpression
import org.cangnova.cangjie.cfir.expressions.CfirTupleLiteral
import org.cangnova.cangjie.cfir.expressions.CfirTypeConversion
import org.cangnova.cangjie.cfir.expressions.CfirTypeOperator
import org.cangnova.cangjie.cfir.expressions.CfirUnaryExpression
import org.cangnova.cangjie.cfir.expressions.CfirUnsafeExpression
import org.cangnova.cangjie.cfir.expressions.CfirWildcardExpression
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.patterns.CfirBindingPattern
import org.cangnova.cangjie.cfir.patterns.CfirCatchPattern
import org.cangnova.cangjie.cfir.patterns.CfirCommandTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirConstPattern
import org.cangnova.cangjie.cfir.patterns.CfirEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirExpressionPattern
import org.cangnova.cangjie.cfir.patterns.CfirOrPattern
import org.cangnova.cangjie.cfir.patterns.CfirTuplePattern
import org.cangnova.cangjie.cfir.patterns.CfirTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirWildcardPattern
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.references.CfirErrorReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirSuperReference
import org.cangnova.cangjie.cfir.references.CfirThisReference
import org.cangnova.cangjie.cfir.types.CfirBasicTypeRef
import org.cangnova.cangjie.cfir.types.CfirFunctionTypeRef
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.cfir.types.CfirOptionTypeRef
import org.cangnova.cangjie.cfir.types.CfirParenthesizedTypeRef
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTupleTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.CfirUnresolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirUserTypeRef
import org.cangnova.cangjie.cfir.types.CfirVArrayTypeRef

/**
 * Auto-generated by [org.cangnova.cangjie.cfir.tree.generator.printer.DefaultVisitorVoidPrinter]
 */
abstract class CfirDefaultVisitorVoid : CfirVisitorVoid() {
    override fun visitWrappedExpression(wrappedExpression: CfirWrappedExpression) {
        visitExpression(wrappedExpression)
    }

    override fun visitOptionalExpression(optionalExpression: CfirOptionalExpression) {
        visitWrappedExpression(optionalExpression)
    }

    override fun visitOptionalChainExpression(optionalChainExpression: CfirOptionalChainExpression) {
        visitWrappedExpression(optionalChainExpression)
    }

    override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
        visitExpression(ifAvailableExpression)
    }

    override fun visitFeaturesDirective(featuresDirective: CfirFeaturesDirective) {
        visitAnnotationContainer(featuresDirective)
    }

    override fun visitResolvedImport(resolvedImport: CfirResolvedImport) {
        visitImport(resolvedImport)
    }

    override fun visitAnnotation(annotation: CfirAnnotation) {
        visitExpression(annotation)
    }

    override fun visitStatement(statement: CfirStatement) {
        visitAnnotationContainer(statement)
    }

    override fun visitTypeParametersOwner(typeParametersOwner: CfirTypeParametersOwner) {
        visitTypeParameterRefsOwner(typeParametersOwner)
    }

    override fun visitCallableDeclaration(callableDeclaration: CfirCallableDeclaration) {
        visitMemberDeclaration(callableDeclaration)
    }

    override fun visitClassLikeDeclaration(classLikeDeclaration: CfirClassLikeDeclaration) {
        visitMemberDeclaration(classLikeDeclaration)
    }

    override fun visitClassDeclaration(classDeclaration: CfirClassDeclaration) {
        visitClassLikeDeclaration(classDeclaration)
    }

    override fun visitCodeFragment(codeFragment: CfirCodeFragment) {
        visitDeclaration(codeFragment)
    }

    override fun visitClass(klass: CfirClass) {
        visitClassDeclaration(klass)
    }

    override fun visitInterface(`interface`: CfirInterface) {
        visitClassDeclaration(`interface`)
    }

    override fun visitStruct(struct: CfirStruct) {
        visitClassDeclaration(struct)
    }

    override fun visitEnum(enum: CfirEnum) {
        visitClassDeclaration(enum)
    }

    override fun visitEnumConstructor(enumConstructor: CfirEnumConstructor) {
        visitCallableDeclaration(enumConstructor)
    }

    override fun visitExtend(extend: CfirExtend) {
        visitMemberDeclaration(extend)
    }

    override fun visitTypeAlias(typeAlias: CfirTypeAlias) {
        visitClassLikeDeclaration(typeAlias)
    }

    override fun visitFunction(function: CfirFunction) {
        visitCallableDeclaration(function)
    }

    override fun visitNamedFunction(namedFunction: CfirNamedFunction) {
        visitFunction(namedFunction)
    }

    override fun visitMainFunction(mainFunction: CfirMainFunction) {
        visitFunction(mainFunction)
    }

    override fun visitMacroDeclaration(macroDeclaration: CfirMacroDeclaration) {
        visitFunction(macroDeclaration)
    }

    override fun visitFinalizer(finalizer: CfirFinalizer) {
        visitFunction(finalizer)
    }

    override fun visitConstructor(constructor: CfirConstructor) {
        visitFunction(constructor)
    }

    override fun visitInvalidDeclaration(invalidDeclaration: CfirInvalidDeclaration) {
        visitDeclaration(invalidDeclaration)
    }

    override fun visitMacroExpansionDeclaration(macroExpansionDeclaration: CfirMacroExpansionDeclaration) {
        visitDeclaration(macroExpansionDeclaration)
    }

    override fun visitProperty(property: CfirProperty) {
        visitCallableDeclaration(property)
    }

    override fun visitPropertyAccessor(propertyAccessor: CfirPropertyAccessor) {
        visitFunction(propertyAccessor)
    }

    override fun visitFieldVariable(fieldVariable: CfirFieldVariable) {
        visitVariable(fieldVariable)
    }

    override fun visitResourceVariable(resourceVariable: CfirResourceVariable) {
        visitVariable(resourceVariable)
    }

    override fun visitPatternVariable(patternVariable: CfirPatternVariable) {
        visitVariable(patternVariable)
    }

    override fun visitPatternBindingVariable(patternBindingVariable: CfirPatternBindingVariable) {
        visitVariable(patternBindingVariable)
    }

    override fun visitConstructedClassTypeParameterRef(constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef) {
        visitTypeParameterRef(constructedClassTypeParameterRef)
    }

    override fun visitExpression(expression: CfirExpression) {
        visitStatement(expression)
    }

    override fun visitNativeMatchExpression(nativeMatchExpression: CfirNativeMatchExpression) {
        visitExpression(nativeMatchExpression)
    }

    override fun visitNativeMatchCase(nativeMatchCase: CfirNativeMatchCase) {
        visitExpression(nativeMatchCase)
    }

    override fun visitNativeConditionMatchExpression(nativeConditionMatchExpression: CfirNativeConditionMatchExpression) {
        visitExpression(nativeConditionMatchExpression)
    }

    override fun visitNativeConditionMatchCase(nativeConditionMatchCase: CfirNativeConditionMatchCase) {
        visitExpression(nativeConditionMatchCase)
    }

    override fun visitLetPatternDestructorExpression(letPatternDestructorExpression: CfirLetPatternDestructorExpression) {
        visitExpression(letPatternDestructorExpression)
    }

    override fun visitNativeTryExpression(nativeTryExpression: CfirNativeTryExpression) {
        visitExpression(nativeTryExpression)
    }

    override fun visitPrimitiveTypeExpression(primitiveTypeExpression: CfirPrimitiveTypeExpression) {
        visitExpression(primitiveTypeExpression)
    }

    override fun visitWildcardExpression(wildcardExpression: CfirWildcardExpression) {
        visitExpression(wildcardExpression)
    }

    override fun visitFunctionArgument(functionArgument: CfirFunctionArgument) {
        visitExpression(functionArgument)
    }

    override fun visitCallExpression(callExpression: CfirCallExpression) {
        visitExpression(callExpression)
    }

    override fun visitUnaryExpression(unaryExpression: CfirUnaryExpression) {
        visitExpression(unaryExpression)
    }

    override fun visitBinaryExpression(binaryExpression: CfirBinaryExpression) {
        visitExpression(binaryExpression)
    }

    override fun visitArrayCreationExpression(arrayCreationExpression: CfirArrayCreationExpression) {
        visitExpression(arrayCreationExpression)
    }

    override fun visitPointerExpression(pointerExpression: CfirPointerExpression) {
        visitExpression(pointerExpression)
    }

    override fun visitResolvedSpawnExpression(resolvedSpawnExpression: CfirResolvedSpawnExpression) {
        visitExpression(resolvedSpawnExpression)
    }

    override fun visitBlock(block: CfirBlock) {
        visitExpression(block)
    }

    override fun visitLazyBlock(lazyBlock: CfirLazyBlock) {
        visitBlock(lazyBlock)
    }

    override fun visitLazyExpression(lazyExpression: CfirLazyExpression) {
        visitExpression(lazyExpression)
    }

    override fun visitLiteralExpression(literalExpression: CfirLiteralExpression) {
        visitExpression(literalExpression)
    }

    override fun visitStringInterpolation(stringInterpolation: CfirStringInterpolation) {
        visitExpression(stringInterpolation)
    }

    override fun visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase) {
        visitNamedReference(namedReferenceWithCandidateBase)
    }

    override fun visitErrorPrimaryConstructor(errorPrimaryConstructor: CfirErrorPrimaryConstructor) {
        visitConstructor(errorPrimaryConstructor)
    }

    override fun visitIncrementDecrementExpression(incrementDecrementExpression: CfirIncrementDecrementExpression) {
        visitExpression(incrementDecrementExpression)
    }

    override fun visitInoutArgumentExpression(inoutArgumentExpression: CfirInoutArgumentExpression) {
        visitWrappedExpression(inoutArgumentExpression)
    }

    override fun visitNamedArgumentExpression(namedArgumentExpression: CfirNamedArgumentExpression) {
        visitWrappedExpression(namedArgumentExpression)
    }

    override fun visitCall(call: CfirCall) {
        visitStatement(call)
    }

    override fun visitSuperReference(superReference: CfirSuperReference) {
        visitReference(superReference)
    }

    override fun visitThisReference(thisReference: CfirThisReference) {
        visitReference(thisReference)
    }

    override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
        visitExpression(resolvedQualifier)
    }

    override fun visitErrorResolvedQualifier(errorResolvedQualifier: CfirErrorResolvedQualifier) {
        visitExpression(errorResolvedQualifier)
    }

    override fun visitNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression) {
        visitQualifiedAccessExpression(namedAccessExpression)
    }

    override fun visitSuperReceiverExpression(superReceiverExpression: CfirSuperReceiverExpression) {
        visitQualifiedAccessExpression(superReceiverExpression)
    }

    override fun visitAssignment(assignment: CfirAssignment) {
        visitExpression(assignment)
    }

    override fun visitAugmentedAssignment(augmentedAssignment: CfirAugmentedAssignment) {
        visitExpression(augmentedAssignment)
    }

    override fun visitBinaryOp(binaryOp: CfirBinaryOp) {
        visitExpression(binaryOp)
    }

    override fun visitComparisonExpression(comparisonExpression: CfirComparisonExpression) {
        visitExpression(comparisonExpression)
    }

    override fun visitTypeOperator(typeOperator: CfirTypeOperator) {
        visitExpression(typeOperator)
    }

    override fun visitTypeConversion(typeConversion: CfirTypeConversion) {
        visitExpression(typeConversion)
    }

    override fun visitLetPatternExpression(letPatternExpression: CfirLetPatternExpression) {
        visitExpression(letPatternExpression)
    }

    override fun visitOrPattern(orPattern: CfirOrPattern) {
        visitPattern(orPattern)
    }

    override fun visitExpressionPattern(expressionPattern: CfirExpressionPattern) {
        visitPattern(expressionPattern)
    }

    override fun visitMatchBranch(matchBranch: CfirMatchBranch) {
        visitExpression(matchBranch)
    }

    override fun visitCatchPattern(catchPattern: CfirCatchPattern) {
        visitPattern(catchPattern)
    }

    override fun visitCatch(catch: CfirCatch) {
        visitExpression(catch)
    }

    override fun visitCommandTypePattern(commandTypePattern: CfirCommandTypePattern) {
        visitPattern(commandTypePattern)
    }

    override fun visitHandleClause(handleClause: CfirHandleClause) {
        visitExpression(handleClause)
    }

    override fun visitLoopExpression(loopExpression: CfirLoopExpression) {
        visitExpression(loopExpression)
    }

    override fun visitForInExpression(forInExpression: CfirForInExpression) {
        visitExpression(forInExpression)
    }

    override fun visitThrowExpression(throwExpression: CfirThrowExpression) {
        visitExpression(throwExpression)
    }

    override fun visitResolvedDeclarationStatus(resolvedDeclarationStatus: CfirResolvedDeclarationStatus) {
        visitDeclarationStatus(resolvedDeclarationStatus)
    }

    override fun visitPerformExpression(performExpression: CfirPerformExpression) {
        visitExpression(performExpression)
    }

    override fun visitResumeExpression(resumeExpression: CfirResumeExpression) {
        visitExpression(resumeExpression)
    }

    override fun visitReturnExpression(returnExpression: CfirReturnExpression) {
        visitJump(returnExpression)
    }

    override fun <E : CfirTargetElement> visitJump(jump: CfirJump<E>) {
        visitExpression(jump)
    }

    override fun visitLoopJump(loopJump: CfirLoopJump) {
        visitJump(loopJump)
    }

    override fun visitBreakExpression(breakExpression: CfirBreakExpression) {
        visitLoopJump(breakExpression)
    }

    override fun visitContinueExpression(continueExpression: CfirContinueExpression) {
        visitLoopJump(continueExpression)
    }

    override fun visitAnonymousFunction(anonymousFunction: CfirAnonymousFunction) {
        visitFunction(anonymousFunction)
    }

    override fun visitResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference) {
        visitResolvedNamedReference(resolvedErrorReference)
    }

    override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) {
        visitExpression(anonymousFunctionExpression)
    }

    override fun visitRangeExpression(rangeExpression: CfirRangeExpression) {
        visitExpression(rangeExpression)
    }

    override fun visitArrayLiteral(arrayLiteral: CfirArrayLiteral) {
        visitExpression(arrayLiteral)
    }

    override fun visitTupleLiteral(tupleLiteral: CfirTupleLiteral) {
        visitExpression(tupleLiteral)
    }

    override fun visitFunctionBodyOwner(functionBodyOwner: CfirFunctionBodyOwner) {
        visitTargetElement(functionBodyOwner)
    }

    override fun visitIterationOwner(iterationOwner: CfirIterationOwner) {
        visitTargetElement(iterationOwner)
    }

    override fun visitSpawnExpression(spawnExpression: CfirSpawnExpression) {
        visitExpression(spawnExpression)
    }

    override fun visitSynchronizedExpression(synchronizedExpression: CfirSynchronizedExpression) {
        visitExpression(synchronizedExpression)
    }

    override fun visitUnsafeExpression(unsafeExpression: CfirUnsafeExpression) {
        visitExpression(unsafeExpression)
    }

    override fun visitQuoteExpression(quoteExpression: CfirQuoteExpression) {
        visitExpression(quoteExpression)
    }

    override fun visitSubscriptExpression(subscriptExpression: CfirSubscriptExpression) {
        visitExpression(subscriptExpression)
    }

    override fun visitConstPattern(constPattern: CfirConstPattern) {
        visitPattern(constPattern)
    }

    override fun visitWildcardPattern(wildcardPattern: CfirWildcardPattern) {
        visitPattern(wildcardPattern)
    }

    override fun visitBindingPattern(bindingPattern: CfirBindingPattern) {
        visitPattern(bindingPattern)
    }

    override fun visitVarOrEnumPattern(varOrEnumPattern: CfirVarOrEnumPattern) {
        visitPattern(varOrEnumPattern)
    }

    override fun visitTuplePattern(tuplePattern: CfirTuplePattern) {
        visitPattern(tuplePattern)
    }

    override fun visitEnumPattern(enumPattern: CfirEnumPattern) {
        visitPattern(enumPattern)
    }

    override fun visitTypePattern(typePattern: CfirTypePattern) {
        visitPattern(typePattern)
    }

    override fun visitTypeRef(typeRef: CfirTypeRef) {
        visitAnnotationContainer(typeRef)
    }

    override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
        visitTypeRef(resolvedTypeRef)
    }

    override fun visitUnresolvedTypeRef(unresolvedTypeRef: CfirUnresolvedTypeRef) {
        visitTypeRef(unresolvedTypeRef)
    }

    override fun visitParenthesizedTypeRef(parenthesizedTypeRef: CfirParenthesizedTypeRef) {
        visitTypeRef(parenthesizedTypeRef)
    }

    override fun visitUserTypeRef(userTypeRef: CfirUserTypeRef) {
        visitUnresolvedTypeRef(userTypeRef)
    }

    override fun visitBasicTypeRef(basicTypeRef: CfirBasicTypeRef) {
        visitTypeRef(basicTypeRef)
    }

    override fun visitImplicitTypeRef(implicitTypeRef: CfirImplicitTypeRef) {
        visitTypeRef(implicitTypeRef)
    }

    override fun visitFunctionTypeRef(functionTypeRef: CfirFunctionTypeRef) {
        visitTypeRef(functionTypeRef)
    }

    override fun visitOptionTypeRef(optionTypeRef: CfirOptionTypeRef) {
        visitUnresolvedTypeRef(optionTypeRef)
    }

    override fun visitTupleTypeRef(tupleTypeRef: CfirTupleTypeRef) {
        visitTypeRef(tupleTypeRef)
    }

    override fun visitVArrayTypeRef(vArrayTypeRef: CfirVArrayTypeRef) {
        visitTypeRef(vArrayTypeRef)
    }

    override fun visitControlFlowGraphReference(controlFlowGraphReference: CfirControlFlowGraphReference) {
        visitReference(controlFlowGraphReference)
    }

    override fun visitNamedReference(namedReference: CfirNamedReference) {
        visitReference(namedReference)
    }

    override fun visitResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference) {
        visitNamedReference(resolvedNamedReference)
    }

    override fun visitResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference) {
        visitNamedReference(resolvedBuiltinOperatorReference)
    }

    override fun visitErrorReference(errorReference: CfirErrorReference) {
        visitReference(errorReference)
    }

}
