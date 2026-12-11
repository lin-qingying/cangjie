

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
 * Auto-generated by [org.cangnova.cangjie.cfir.tree.generator.printer.VisitorPrinter]
 */
abstract class CfirDefaultVisitor<out R, in D> : CfirVisitor<R, D>() {

    override fun visitWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: D,
    ): R = visitExpression(wrappedExpression, data)

    override fun visitOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: D,
    ): R = visitWrappedExpression(optionalExpression, data)

    override fun visitOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: D,
    ): R = visitWrappedExpression(optionalChainExpression, data)

    override fun visitIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: D,
    ): R = visitExpression(ifAvailableExpression, data)

    override fun visitFeaturesDirective(
        featuresDirective: CfirFeaturesDirective,
        data: D,
    ): R = visitAnnotationContainer(featuresDirective, data)

    override fun visitResolvedImport(
        resolvedImport: CfirResolvedImport,
        data: D,
    ): R = visitImport(resolvedImport, data)

    override fun visitAnnotation(
        annotation: CfirAnnotation,
        data: D,
    ): R = visitExpression(annotation, data)

    override fun visitStatement(
        statement: CfirStatement,
        data: D,
    ): R = visitAnnotationContainer(statement, data)

    override fun visitTypeParametersOwner(
        typeParametersOwner: CfirTypeParametersOwner,
        data: D,
    ): R = visitTypeParameterRefsOwner(typeParametersOwner, data)

    override fun visitCallableDeclaration(
        callableDeclaration: CfirCallableDeclaration,
        data: D,
    ): R = visitMemberDeclaration(callableDeclaration, data)

    override fun visitClassLikeDeclaration(
        classLikeDeclaration: CfirClassLikeDeclaration,
        data: D,
    ): R = visitMemberDeclaration(classLikeDeclaration, data)

    override fun visitClassDeclaration(
        classDeclaration: CfirClassDeclaration,
        data: D,
    ): R = visitClassLikeDeclaration(classDeclaration, data)

    override fun visitCodeFragment(
        codeFragment: CfirCodeFragment,
        data: D,
    ): R = visitDeclaration(codeFragment, data)

    override fun visitClass(
        klass: CfirClass,
        data: D,
    ): R = visitClassDeclaration(klass, data)

    override fun visitInterface(
        `interface`: CfirInterface,
        data: D,
    ): R = visitClassDeclaration(`interface`, data)

    override fun visitStruct(
        struct: CfirStruct,
        data: D,
    ): R = visitClassDeclaration(struct, data)

    override fun visitEnum(
        enum: CfirEnum,
        data: D,
    ): R = visitClassDeclaration(enum, data)

    override fun visitEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: D,
    ): R = visitCallableDeclaration(enumConstructor, data)

    override fun visitExtend(
        extend: CfirExtend,
        data: D,
    ): R = visitMemberDeclaration(extend, data)

    override fun visitTypeAlias(
        typeAlias: CfirTypeAlias,
        data: D,
    ): R = visitClassLikeDeclaration(typeAlias, data)

    override fun visitFunction(
        function: CfirFunction,
        data: D,
    ): R = visitCallableDeclaration(function, data)

    override fun visitNamedFunction(
        namedFunction: CfirNamedFunction,
        data: D,
    ): R = visitFunction(namedFunction, data)

    override fun visitMainFunction(
        mainFunction: CfirMainFunction,
        data: D,
    ): R = visitFunction(mainFunction, data)

    override fun visitMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: D,
    ): R = visitFunction(macroDeclaration, data)

    override fun visitFinalizer(
        finalizer: CfirFinalizer,
        data: D,
    ): R = visitFunction(finalizer, data)

    override fun visitConstructor(
        constructor: CfirConstructor,
        data: D,
    ): R = visitFunction(constructor, data)

    override fun visitInvalidDeclaration(
        invalidDeclaration: CfirInvalidDeclaration,
        data: D,
    ): R = visitDeclaration(invalidDeclaration, data)

    override fun visitMacroExpansionDeclaration(
        macroExpansionDeclaration: CfirMacroExpansionDeclaration,
        data: D,
    ): R = visitDeclaration(macroExpansionDeclaration, data)

    override fun visitProperty(
        property: CfirProperty,
        data: D,
    ): R = visitCallableDeclaration(property, data)

    override fun visitPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: D,
    ): R = visitFunction(propertyAccessor, data)

    override fun visitFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: D,
    ): R = visitVariable(fieldVariable, data)

    override fun visitResourceVariable(
        resourceVariable: CfirResourceVariable,
        data: D,
    ): R = visitVariable(resourceVariable, data)

    override fun visitPatternVariable(
        patternVariable: CfirPatternVariable,
        data: D,
    ): R = visitVariable(patternVariable, data)

    override fun visitPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: D,
    ): R = visitVariable(patternBindingVariable, data)

    override fun visitConstructedClassTypeParameterRef(
        constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef,
        data: D,
    ): R = visitTypeParameterRef(constructedClassTypeParameterRef, data)

    override fun visitExpression(
        expression: CfirExpression,
        data: D,
    ): R = visitStatement(expression, data)

    override fun visitNativeMatchExpression(
        nativeMatchExpression: CfirNativeMatchExpression,
        data: D,
    ): R = visitExpression(nativeMatchExpression, data)

    override fun visitNativeMatchCase(
        nativeMatchCase: CfirNativeMatchCase,
        data: D,
    ): R = visitExpression(nativeMatchCase, data)

    override fun visitNativeConditionMatchExpression(
        nativeConditionMatchExpression: CfirNativeConditionMatchExpression,
        data: D,
    ): R = visitExpression(nativeConditionMatchExpression, data)

    override fun visitNativeConditionMatchCase(
        nativeConditionMatchCase: CfirNativeConditionMatchCase,
        data: D,
    ): R = visitExpression(nativeConditionMatchCase, data)

    override fun visitLetPatternDestructorExpression(
        letPatternDestructorExpression: CfirLetPatternDestructorExpression,
        data: D,
    ): R = visitExpression(letPatternDestructorExpression, data)

    override fun visitNativeTryExpression(
        nativeTryExpression: CfirNativeTryExpression,
        data: D,
    ): R = visitExpression(nativeTryExpression, data)

    override fun visitPrimitiveTypeExpression(
        primitiveTypeExpression: CfirPrimitiveTypeExpression,
        data: D,
    ): R = visitExpression(primitiveTypeExpression, data)

    override fun visitWildcardExpression(
        wildcardExpression: CfirWildcardExpression,
        data: D,
    ): R = visitExpression(wildcardExpression, data)

    override fun visitFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: D,
    ): R = visitExpression(functionArgument, data)

    override fun visitCallExpression(
        callExpression: CfirCallExpression,
        data: D,
    ): R = visitExpression(callExpression, data)

    override fun visitUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: D,
    ): R = visitExpression(unaryExpression, data)

    override fun visitBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: D,
    ): R = visitExpression(binaryExpression, data)

    override fun visitArrayCreationExpression(
        arrayCreationExpression: CfirArrayCreationExpression,
        data: D,
    ): R = visitExpression(arrayCreationExpression, data)

    override fun visitPointerExpression(
        pointerExpression: CfirPointerExpression,
        data: D,
    ): R = visitExpression(pointerExpression, data)

    override fun visitResolvedSpawnExpression(
        resolvedSpawnExpression: CfirResolvedSpawnExpression,
        data: D,
    ): R = visitExpression(resolvedSpawnExpression, data)

    override fun visitBlock(
        block: CfirBlock,
        data: D,
    ): R = visitExpression(block, data)

    override fun visitLazyBlock(
        lazyBlock: CfirLazyBlock,
        data: D,
    ): R = visitBlock(lazyBlock, data)

    override fun visitLazyExpression(
        lazyExpression: CfirLazyExpression,
        data: D,
    ): R = visitExpression(lazyExpression, data)

    override fun visitLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: D,
    ): R = visitExpression(literalExpression, data)

    override fun visitStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: D,
    ): R = visitExpression(stringInterpolation, data)

    override fun visitNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: D,
    ): R = visitNamedReference(namedReferenceWithCandidateBase, data)

    override fun visitErrorPrimaryConstructor(
        errorPrimaryConstructor: CfirErrorPrimaryConstructor,
        data: D,
    ): R = visitConstructor(errorPrimaryConstructor, data)

    override fun visitIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: D,
    ): R = visitExpression(incrementDecrementExpression, data)

    override fun visitInoutArgumentExpression(
        inoutArgumentExpression: CfirInoutArgumentExpression,
        data: D,
    ): R = visitWrappedExpression(inoutArgumentExpression, data)

    override fun visitNamedArgumentExpression(
        namedArgumentExpression: CfirNamedArgumentExpression,
        data: D,
    ): R = visitWrappedExpression(namedArgumentExpression, data)

    override fun visitCall(
        call: CfirCall,
        data: D,
    ): R = visitStatement(call, data)

    override fun visitSuperReference(
        superReference: CfirSuperReference,
        data: D,
    ): R = visitReference(superReference, data)

    override fun visitThisReference(
        thisReference: CfirThisReference,
        data: D,
    ): R = visitReference(thisReference, data)

    override fun visitResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: D,
    ): R = visitExpression(resolvedQualifier, data)

    override fun visitErrorResolvedQualifier(
        errorResolvedQualifier: CfirErrorResolvedQualifier,
        data: D,
    ): R = visitExpression(errorResolvedQualifier, data)

    override fun visitNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: D,
    ): R = visitQualifiedAccessExpression(namedAccessExpression, data)

    override fun visitSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: D,
    ): R = visitQualifiedAccessExpression(superReceiverExpression, data)

    override fun visitAssignment(
        assignment: CfirAssignment,
        data: D,
    ): R = visitExpression(assignment, data)

    override fun visitAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: D,
    ): R = visitExpression(augmentedAssignment, data)

    override fun visitBinaryOp(
        binaryOp: CfirBinaryOp,
        data: D,
    ): R = visitExpression(binaryOp, data)

    override fun visitComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: D,
    ): R = visitExpression(comparisonExpression, data)

    override fun visitTypeOperator(
        typeOperator: CfirTypeOperator,
        data: D,
    ): R = visitExpression(typeOperator, data)

    override fun visitTypeConversion(
        typeConversion: CfirTypeConversion,
        data: D,
    ): R = visitExpression(typeConversion, data)

    override fun visitLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: D,
    ): R = visitExpression(letPatternExpression, data)

    override fun visitOrPattern(
        orPattern: CfirOrPattern,
        data: D,
    ): R = visitPattern(orPattern, data)

    override fun visitExpressionPattern(
        expressionPattern: CfirExpressionPattern,
        data: D,
    ): R = visitPattern(expressionPattern, data)

    override fun visitMatchBranch(
        matchBranch: CfirMatchBranch,
        data: D,
    ): R = visitExpression(matchBranch, data)

    override fun visitCatchPattern(
        catchPattern: CfirCatchPattern,
        data: D,
    ): R = visitPattern(catchPattern, data)

    override fun visitCatch(
        catch: CfirCatch,
        data: D,
    ): R = visitExpression(catch, data)

    override fun visitCommandTypePattern(
        commandTypePattern: CfirCommandTypePattern,
        data: D,
    ): R = visitPattern(commandTypePattern, data)

    override fun visitHandleClause(
        handleClause: CfirHandleClause,
        data: D,
    ): R = visitExpression(handleClause, data)

    override fun visitLoopExpression(
        loopExpression: CfirLoopExpression,
        data: D,
    ): R = visitExpression(loopExpression, data)

    override fun visitForInExpression(
        forInExpression: CfirForInExpression,
        data: D,
    ): R = visitExpression(forInExpression, data)

    override fun visitThrowExpression(
        throwExpression: CfirThrowExpression,
        data: D,
    ): R = visitExpression(throwExpression, data)

    override fun visitResolvedDeclarationStatus(
        resolvedDeclarationStatus: CfirResolvedDeclarationStatus,
        data: D,
    ): R = visitDeclarationStatus(resolvedDeclarationStatus, data)

    override fun visitPerformExpression(
        performExpression: CfirPerformExpression,
        data: D,
    ): R = visitExpression(performExpression, data)

    override fun visitResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: D,
    ): R = visitExpression(resumeExpression, data)

    override fun visitReturnExpression(
        returnExpression: CfirReturnExpression,
        data: D,
    ): R = visitJump(returnExpression, data)

    override fun <E : CfirTargetElement> visitJump(
        jump: CfirJump<E>,
        data: D,
    ): R = visitExpression(jump, data)

    override fun visitLoopJump(
        loopJump: CfirLoopJump,
        data: D,
    ): R = visitJump(loopJump, data)

    override fun visitBreakExpression(
        breakExpression: CfirBreakExpression,
        data: D,
    ): R = visitLoopJump(breakExpression, data)

    override fun visitContinueExpression(
        continueExpression: CfirContinueExpression,
        data: D,
    ): R = visitLoopJump(continueExpression, data)

    override fun visitAnonymousFunction(
        anonymousFunction: CfirAnonymousFunction,
        data: D,
    ): R = visitFunction(anonymousFunction, data)

    override fun visitResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: D,
    ): R = visitResolvedNamedReference(resolvedErrorReference, data)

    override fun visitAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: D,
    ): R = visitExpression(anonymousFunctionExpression, data)

    override fun visitRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: D,
    ): R = visitExpression(rangeExpression, data)

    override fun visitArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: D,
    ): R = visitExpression(arrayLiteral, data)

    override fun visitTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: D,
    ): R = visitExpression(tupleLiteral, data)

    override fun visitFunctionBodyOwner(
        functionBodyOwner: CfirFunctionBodyOwner,
        data: D,
    ): R = visitTargetElement(functionBodyOwner, data)

    override fun visitIterationOwner(
        iterationOwner: CfirIterationOwner,
        data: D,
    ): R = visitTargetElement(iterationOwner, data)

    override fun visitSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: D,
    ): R = visitExpression(spawnExpression, data)

    override fun visitSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: D,
    ): R = visitExpression(synchronizedExpression, data)

    override fun visitUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: D,
    ): R = visitExpression(unsafeExpression, data)

    override fun visitQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: D,
    ): R = visitExpression(quoteExpression, data)

    override fun visitSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: D,
    ): R = visitExpression(subscriptExpression, data)

    override fun visitConstPattern(
        constPattern: CfirConstPattern,
        data: D,
    ): R = visitPattern(constPattern, data)

    override fun visitWildcardPattern(
        wildcardPattern: CfirWildcardPattern,
        data: D,
    ): R = visitPattern(wildcardPattern, data)

    override fun visitBindingPattern(
        bindingPattern: CfirBindingPattern,
        data: D,
    ): R = visitPattern(bindingPattern, data)

    override fun visitVarOrEnumPattern(
        varOrEnumPattern: CfirVarOrEnumPattern,
        data: D,
    ): R = visitPattern(varOrEnumPattern, data)

    override fun visitTuplePattern(
        tuplePattern: CfirTuplePattern,
        data: D,
    ): R = visitPattern(tuplePattern, data)

    override fun visitEnumPattern(
        enumPattern: CfirEnumPattern,
        data: D,
    ): R = visitPattern(enumPattern, data)

    override fun visitTypePattern(
        typePattern: CfirTypePattern,
        data: D,
    ): R = visitPattern(typePattern, data)

    override fun visitTypeRef(
        typeRef: CfirTypeRef,
        data: D,
    ): R = visitAnnotationContainer(typeRef, data)

    override fun visitResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: D,
    ): R = visitTypeRef(resolvedTypeRef, data)

    override fun visitUnresolvedTypeRef(
        unresolvedTypeRef: CfirUnresolvedTypeRef,
        data: D,
    ): R = visitTypeRef(unresolvedTypeRef, data)

    override fun visitParenthesizedTypeRef(
        parenthesizedTypeRef: CfirParenthesizedTypeRef,
        data: D,
    ): R = visitTypeRef(parenthesizedTypeRef, data)

    override fun visitUserTypeRef(
        userTypeRef: CfirUserTypeRef,
        data: D,
    ): R = visitUnresolvedTypeRef(userTypeRef, data)

    override fun visitBasicTypeRef(
        basicTypeRef: CfirBasicTypeRef,
        data: D,
    ): R = visitTypeRef(basicTypeRef, data)

    override fun visitImplicitTypeRef(
        implicitTypeRef: CfirImplicitTypeRef,
        data: D,
    ): R = visitTypeRef(implicitTypeRef, data)

    override fun visitFunctionTypeRef(
        functionTypeRef: CfirFunctionTypeRef,
        data: D,
    ): R = visitTypeRef(functionTypeRef, data)

    override fun visitOptionTypeRef(
        optionTypeRef: CfirOptionTypeRef,
        data: D,
    ): R = visitUnresolvedTypeRef(optionTypeRef, data)

    override fun visitTupleTypeRef(
        tupleTypeRef: CfirTupleTypeRef,
        data: D,
    ): R = visitTypeRef(tupleTypeRef, data)

    override fun visitVArrayTypeRef(
        vArrayTypeRef: CfirVArrayTypeRef,
        data: D,
    ): R = visitTypeRef(vArrayTypeRef, data)

    override fun visitControlFlowGraphReference(
        controlFlowGraphReference: CfirControlFlowGraphReference,
        data: D,
    ): R = visitReference(controlFlowGraphReference, data)

    override fun visitNamedReference(
        namedReference: CfirNamedReference,
        data: D,
    ): R = visitReference(namedReference, data)

    override fun visitResolvedNamedReference(
        resolvedNamedReference: CfirResolvedNamedReference,
        data: D,
    ): R = visitNamedReference(resolvedNamedReference, data)

    override fun visitResolvedBuiltinOperatorReference(
        resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference,
        data: D,
    ): R = visitNamedReference(resolvedBuiltinOperatorReference, data)

    override fun visitErrorReference(
        errorReference: CfirErrorReference,
        data: D,
    ): R = visitReference(errorReference, data)
}
