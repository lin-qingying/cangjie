

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir.visitors

import org.cangnova.cangjie.cfir.CfirAnnotationContainer
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.CfirElementWithResolveState
import org.cangnova.cangjie.cfir.CfirFeaturesDirective
import org.cangnova.cangjie.cfir.CfirFunctionBodyOwner
import org.cangnova.cangjie.cfir.CfirIterationOwner
import org.cangnova.cangjie.cfir.CfirQualifierPart
import org.cangnova.cangjie.cfir.CfirTargetElement
import org.cangnova.cangjie.cfir.declarations.CfirAnonymousFunction
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirClassLikeDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirCodeFragment
import org.cangnova.cangjie.cfir.declarations.CfirConstructedClassTypeParameterRef
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirControlFlowGraphOwner
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirEnum
import org.cangnova.cangjie.cfir.declarations.CfirEnumConstructor
import org.cangnova.cangjie.cfir.declarations.CfirErrorFunction
import org.cangnova.cangjie.cfir.declarations.CfirErrorNamedValue
import org.cangnova.cangjie.cfir.declarations.CfirErrorPrimaryConstructor
import org.cangnova.cangjie.cfir.declarations.CfirExtend
import org.cangnova.cangjie.cfir.declarations.CfirFieldVariable
import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.declarations.CfirFinalizer
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirImport
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirInvalidDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMacroDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMacroExpansionDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirMainFunction
import org.cangnova.cangjie.cfir.declarations.CfirMemberDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirPackageDirective
import org.cangnova.cangjie.cfir.declarations.CfirPatternBindingVariable
import org.cangnova.cangjie.cfir.declarations.CfirPatternVariable
import org.cangnova.cangjie.cfir.declarations.CfirProperty
import org.cangnova.cangjie.cfir.declarations.CfirPropertyAccessor
import org.cangnova.cangjie.cfir.declarations.CfirResolvedDeclarationStatus
import org.cangnova.cangjie.cfir.declarations.CfirResolvedImport
import org.cangnova.cangjie.cfir.declarations.CfirResourceVariable
import org.cangnova.cangjie.cfir.declarations.CfirStruct
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameter
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRef
import org.cangnova.cangjie.cfir.declarations.CfirTypeParameterRefsOwner
import org.cangnova.cangjie.cfir.declarations.CfirTypeParametersOwner
import org.cangnova.cangjie.cfir.declarations.CfirValueParameter
import org.cangnova.cangjie.cfir.declarations.CfirVariable
import org.cangnova.cangjie.cfir.diagnostics.CfirDiagnosticHolder
import org.cangnova.cangjie.cfir.expressions.CfirAnnotation
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationArgumentMapping
import org.cangnova.cangjie.cfir.expressions.CfirAnnotationCall
import org.cangnova.cangjie.cfir.expressions.CfirAnonymousFunctionExpression
import org.cangnova.cangjie.cfir.expressions.CfirArgumentList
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
import org.cangnova.cangjie.cfir.expressions.CfirErrorExpression
import org.cangnova.cangjie.cfir.expressions.CfirErrorResolvedQualifier
import org.cangnova.cangjie.cfir.expressions.CfirExpression
import org.cangnova.cangjie.cfir.expressions.CfirForInExpression
import org.cangnova.cangjie.cfir.expressions.CfirFunctionArgument
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirHandleClause
import org.cangnova.cangjie.cfir.expressions.CfirIfAvailableExpression
import org.cangnova.cangjie.cfir.expressions.CfirIfExpression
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
import org.cangnova.cangjie.cfir.expressions.CfirMatchExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirNamedArgumentExpression
import org.cangnova.cangjie.cfir.expressions.CfirNativeCatch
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
import org.cangnova.cangjie.cfir.expressions.CfirQualifiedAccessExpression
import org.cangnova.cangjie.cfir.expressions.CfirQuoteExpression
import org.cangnova.cangjie.cfir.expressions.CfirRangeExpression
import org.cangnova.cangjie.cfir.expressions.CfirResolvable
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
import org.cangnova.cangjie.cfir.expressions.CfirTryExpression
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
import org.cangnova.cangjie.cfir.patterns.CfirPattern
import org.cangnova.cangjie.cfir.patterns.CfirTuplePattern
import org.cangnova.cangjie.cfir.patterns.CfirTypePattern
import org.cangnova.cangjie.cfir.patterns.CfirVarOrEnumPattern
import org.cangnova.cangjie.cfir.patterns.CfirWildcardPattern
import org.cangnova.cangjie.cfir.references.CfirControlFlowGraphReference
import org.cangnova.cangjie.cfir.references.CfirErrorNamedReference
import org.cangnova.cangjie.cfir.references.CfirErrorReference
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.references.CfirNamedReferenceWithCandidateBase
import org.cangnova.cangjie.cfir.references.CfirReference
import org.cangnova.cangjie.cfir.references.CfirResolvedBuiltinOperatorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedErrorReference
import org.cangnova.cangjie.cfir.references.CfirResolvedNamedReference
import org.cangnova.cangjie.cfir.references.CfirSuperReference
import org.cangnova.cangjie.cfir.references.CfirThisReference
import org.cangnova.cangjie.cfir.types.CfirBasicTypeRef
import org.cangnova.cangjie.cfir.types.CfirErrorTypeRef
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
abstract class CfirVisitor<out R, in D> {

    abstract fun visitElement(
        element: CfirElement,
        data: D,
    ): R

    open fun visitElementWithResolveState(
        elementWithResolveState: CfirElementWithResolveState,
        data: D,
    ): R = visitElement(elementWithResolveState, data)

    open fun visitAnnotationContainer(
        annotationContainer: CfirAnnotationContainer,
        data: D,
    ): R = visitElement(annotationContainer, data)

    open fun visitControlFlowGraphOwner(
        controlFlowGraphOwner: CfirControlFlowGraphOwner,
        data: D,
    ): R = visitElement(controlFlowGraphOwner, data)

    open fun visitWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: D,
    ): R = visitElement(wrappedExpression, data)

    open fun visitOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: D,
    ): R = visitElement(optionalExpression, data)

    open fun visitOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: D,
    ): R = visitElement(optionalChainExpression, data)

    open fun visitIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: D,
    ): R = visitElement(ifAvailableExpression, data)

    open fun visitFeaturesDirective(
        featuresDirective: CfirFeaturesDirective,
        data: D,
    ): R = visitElement(featuresDirective, data)

    open fun visitResolvable(
        resolvable: CfirResolvable,
        data: D,
    ): R = visitElement(resolvable, data)

    open fun visitPackageDirective(
        packageDirective: CfirPackageDirective,
        data: D,
    ): R = visitElement(packageDirective, data)

    open fun visitImport(
        import: CfirImport,
        data: D,
    ): R = visitElement(import, data)

    open fun visitResolvedImport(
        resolvedImport: CfirResolvedImport,
        data: D,
    ): R = visitElement(resolvedImport, data)

    open fun visitAnnotation(
        annotation: CfirAnnotation,
        data: D,
    ): R = visitElement(annotation, data)

    open fun visitStatement(
        statement: CfirStatement,
        data: D,
    ): R = visitElement(statement, data)

    open fun visitTypeParameterRef(
        typeParameterRef: CfirTypeParameterRef,
        data: D,
    ): R = visitElement(typeParameterRef, data)

    open fun visitDeclaration(
        declaration: CfirDeclaration,
        data: D,
    ): R = visitElement(declaration, data)

    open fun visitTypeParameterRefsOwner(
        typeParameterRefsOwner: CfirTypeParameterRefsOwner,
        data: D,
    ): R = visitElement(typeParameterRefsOwner, data)

    open fun visitTypeParametersOwner(
        typeParametersOwner: CfirTypeParametersOwner,
        data: D,
    ): R = visitElement(typeParametersOwner, data)

    open fun visitMemberDeclaration(
        memberDeclaration: CfirMemberDeclaration,
        data: D,
    ): R = visitElement(memberDeclaration, data)

    open fun visitCallableDeclaration(
        callableDeclaration: CfirCallableDeclaration,
        data: D,
    ): R = visitElement(callableDeclaration, data)

    open fun visitClassLikeDeclaration(
        classLikeDeclaration: CfirClassLikeDeclaration,
        data: D,
    ): R = visitElement(classLikeDeclaration, data)

    open fun visitClassDeclaration(
        classDeclaration: CfirClassDeclaration,
        data: D,
    ): R = visitElement(classDeclaration, data)

    open fun visitFile(
        file: CfirFile,
        data: D,
    ): R = visitElement(file, data)

    open fun visitCodeFragment(
        codeFragment: CfirCodeFragment,
        data: D,
    ): R = visitElement(codeFragment, data)

    open fun visitClass(
        klass: CfirClass,
        data: D,
    ): R = visitElement(klass, data)

    open fun visitInterface(
        `interface`: CfirInterface,
        data: D,
    ): R = visitElement(`interface`, data)

    open fun visitStruct(
        struct: CfirStruct,
        data: D,
    ): R = visitElement(struct, data)

    open fun visitEnum(
        enum: CfirEnum,
        data: D,
    ): R = visitElement(enum, data)

    open fun visitEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: D,
    ): R = visitElement(enumConstructor, data)

    open fun visitExtend(
        extend: CfirExtend,
        data: D,
    ): R = visitElement(extend, data)

    open fun visitTypeAlias(
        typeAlias: CfirTypeAlias,
        data: D,
    ): R = visitElement(typeAlias, data)

    open fun visitFunction(
        function: CfirFunction,
        data: D,
    ): R = visitElement(function, data)

    open fun visitNamedFunction(
        namedFunction: CfirNamedFunction,
        data: D,
    ): R = visitElement(namedFunction, data)

    open fun visitMainFunction(
        mainFunction: CfirMainFunction,
        data: D,
    ): R = visitElement(mainFunction, data)

    open fun visitMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: D,
    ): R = visitElement(macroDeclaration, data)

    open fun visitFinalizer(
        finalizer: CfirFinalizer,
        data: D,
    ): R = visitElement(finalizer, data)

    open fun visitConstructor(
        constructor: CfirConstructor,
        data: D,
    ): R = visitElement(constructor, data)

    open fun visitInvalidDeclaration(
        invalidDeclaration: CfirInvalidDeclaration,
        data: D,
    ): R = visitElement(invalidDeclaration, data)

    open fun visitMacroExpansionDeclaration(
        macroExpansionDeclaration: CfirMacroExpansionDeclaration,
        data: D,
    ): R = visitElement(macroExpansionDeclaration, data)

    open fun visitProperty(
        property: CfirProperty,
        data: D,
    ): R = visitElement(property, data)

    open fun visitPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: D,
    ): R = visitElement(propertyAccessor, data)

    open fun visitVariable(
        variable: CfirVariable,
        data: D,
    ): R = visitElement(variable, data)

    open fun visitFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: D,
    ): R = visitElement(fieldVariable, data)

    open fun visitResourceVariable(
        resourceVariable: CfirResourceVariable,
        data: D,
    ): R = visitElement(resourceVariable, data)

    open fun visitPatternVariable(
        patternVariable: CfirPatternVariable,
        data: D,
    ): R = visitElement(patternVariable, data)

    open fun visitPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: D,
    ): R = visitElement(patternBindingVariable, data)

    open fun visitValueParameter(
        valueParameter: CfirValueParameter,
        data: D,
    ): R = visitElement(valueParameter, data)

    open fun visitTypeParameter(
        typeParameter: CfirTypeParameter,
        data: D,
    ): R = visitElement(typeParameter, data)

    open fun visitConstructedClassTypeParameterRef(
        constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef,
        data: D,
    ): R = visitElement(constructedClassTypeParameterRef, data)

    open fun visitDeclarationStatus(
        declarationStatus: CfirDeclarationStatus,
        data: D,
    ): R = visitElement(declarationStatus, data)

    open fun visitExpression(
        expression: CfirExpression,
        data: D,
    ): R = visitElement(expression, data)

    open fun visitNativeMatchExpression(
        nativeMatchExpression: CfirNativeMatchExpression,
        data: D,
    ): R = visitElement(nativeMatchExpression, data)

    open fun visitNativeMatchCase(
        nativeMatchCase: CfirNativeMatchCase,
        data: D,
    ): R = visitElement(nativeMatchCase, data)

    open fun visitNativeConditionMatchExpression(
        nativeConditionMatchExpression: CfirNativeConditionMatchExpression,
        data: D,
    ): R = visitElement(nativeConditionMatchExpression, data)

    open fun visitNativeConditionMatchCase(
        nativeConditionMatchCase: CfirNativeConditionMatchCase,
        data: D,
    ): R = visitElement(nativeConditionMatchCase, data)

    open fun visitLetPatternDestructorExpression(
        letPatternDestructorExpression: CfirLetPatternDestructorExpression,
        data: D,
    ): R = visitElement(letPatternDestructorExpression, data)

    open fun visitNativeCatch(
        nativeCatch: CfirNativeCatch,
        data: D,
    ): R = visitElement(nativeCatch, data)

    open fun visitNativeTryExpression(
        nativeTryExpression: CfirNativeTryExpression,
        data: D,
    ): R = visitElement(nativeTryExpression, data)

    open fun visitPrimitiveTypeExpression(
        primitiveTypeExpression: CfirPrimitiveTypeExpression,
        data: D,
    ): R = visitElement(primitiveTypeExpression, data)

    open fun visitWildcardExpression(
        wildcardExpression: CfirWildcardExpression,
        data: D,
    ): R = visitElement(wildcardExpression, data)

    open fun visitFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: D,
    ): R = visitElement(functionArgument, data)

    open fun visitCallExpression(
        callExpression: CfirCallExpression,
        data: D,
    ): R = visitElement(callExpression, data)

    open fun visitUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: D,
    ): R = visitElement(unaryExpression, data)

    open fun visitBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: D,
    ): R = visitElement(binaryExpression, data)

    open fun visitArrayCreationExpression(
        arrayCreationExpression: CfirArrayCreationExpression,
        data: D,
    ): R = visitElement(arrayCreationExpression, data)

    open fun visitPointerExpression(
        pointerExpression: CfirPointerExpression,
        data: D,
    ): R = visitElement(pointerExpression, data)

    open fun visitResolvedSpawnExpression(
        resolvedSpawnExpression: CfirResolvedSpawnExpression,
        data: D,
    ): R = visitElement(resolvedSpawnExpression, data)

    open fun visitBlock(
        block: CfirBlock,
        data: D,
    ): R = visitElement(block, data)

    open fun visitLazyBlock(
        lazyBlock: CfirLazyBlock,
        data: D,
    ): R = visitElement(lazyBlock, data)

    open fun visitLazyExpression(
        lazyExpression: CfirLazyExpression,
        data: D,
    ): R = visitElement(lazyExpression, data)

    open fun visitLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: D,
    ): R = visitElement(literalExpression, data)

    open fun visitStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: D,
    ): R = visitElement(stringInterpolation, data)

    open fun visitNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: D,
    ): R = visitElement(namedReferenceWithCandidateBase, data)

    open fun visitErrorPrimaryConstructor(
        errorPrimaryConstructor: CfirErrorPrimaryConstructor,
        data: D,
    ): R = visitElement(errorPrimaryConstructor, data)

    open fun visitFunctionCall(
        functionCall: CfirFunctionCall,
        data: D,
    ): R = visitElement(functionCall, data)

    open fun visitIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: D,
    ): R = visitElement(incrementDecrementExpression, data)

    open fun visitErrorNamedReference(
        errorNamedReference: CfirErrorNamedReference,
        data: D,
    ): R = visitElement(errorNamedReference, data)

    open fun visitArgumentList(
        argumentList: CfirArgumentList,
        data: D,
    ): R = visitElement(argumentList, data)

    open fun visitInoutArgumentExpression(
        inoutArgumentExpression: CfirInoutArgumentExpression,
        data: D,
    ): R = visitElement(inoutArgumentExpression, data)

    open fun visitNamedArgumentExpression(
        namedArgumentExpression: CfirNamedArgumentExpression,
        data: D,
    ): R = visitElement(namedArgumentExpression, data)

    open fun visitCall(
        call: CfirCall,
        data: D,
    ): R = visitElement(call, data)

    open fun visitAnnotationArgumentMapping(
        annotationArgumentMapping: CfirAnnotationArgumentMapping,
        data: D,
    ): R = visitElement(annotationArgumentMapping, data)

    open fun visitAnnotationCall(
        annotationCall: CfirAnnotationCall,
        data: D,
    ): R = visitElement(annotationCall, data)

    open fun visitSuperReference(
        superReference: CfirSuperReference,
        data: D,
    ): R = visitElement(superReference, data)

    open fun visitThisReference(
        thisReference: CfirThisReference,
        data: D,
    ): R = visitElement(thisReference, data)

    open fun visitResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: D,
    ): R = visitElement(resolvedQualifier, data)

    open fun visitErrorResolvedQualifier(
        errorResolvedQualifier: CfirErrorResolvedQualifier,
        data: D,
    ): R = visitElement(errorResolvedQualifier, data)

    open fun visitNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: D,
    ): R = visitElement(namedAccessExpression, data)

    open fun visitQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: D,
    ): R = visitElement(qualifiedAccessExpression, data)

    open fun visitSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: D,
    ): R = visitElement(superReceiverExpression, data)

    open fun visitErrorFunction(
        errorFunction: CfirErrorFunction,
        data: D,
    ): R = visitElement(errorFunction, data)

    open fun visitErrorNamedValue(
        errorNamedValue: CfirErrorNamedValue,
        data: D,
    ): R = visitElement(errorNamedValue, data)

    open fun visitAssignment(
        assignment: CfirAssignment,
        data: D,
    ): R = visitElement(assignment, data)

    open fun visitAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: D,
    ): R = visitElement(augmentedAssignment, data)

    open fun visitBinaryOp(
        binaryOp: CfirBinaryOp,
        data: D,
    ): R = visitElement(binaryOp, data)

    open fun visitComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: D,
    ): R = visitElement(comparisonExpression, data)

    open fun visitTypeOperator(
        typeOperator: CfirTypeOperator,
        data: D,
    ): R = visitElement(typeOperator, data)

    open fun visitTypeConversion(
        typeConversion: CfirTypeConversion,
        data: D,
    ): R = visitElement(typeConversion, data)

    open fun visitLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: D,
    ): R = visitElement(letPatternExpression, data)

    open fun visitIfExpression(
        ifExpression: CfirIfExpression,
        data: D,
    ): R = visitElement(ifExpression, data)

    open fun visitMatchExpression(
        matchExpression: CfirMatchExpression,
        data: D,
    ): R = visitElement(matchExpression, data)

    open fun visitOrPattern(
        orPattern: CfirOrPattern,
        data: D,
    ): R = visitElement(orPattern, data)

    open fun visitExpressionPattern(
        expressionPattern: CfirExpressionPattern,
        data: D,
    ): R = visitElement(expressionPattern, data)

    open fun visitMatchBranch(
        matchBranch: CfirMatchBranch,
        data: D,
    ): R = visitElement(matchBranch, data)

    open fun visitCatchPattern(
        catchPattern: CfirCatchPattern,
        data: D,
    ): R = visitElement(catchPattern, data)

    open fun visitCatch(
        catch: CfirCatch,
        data: D,
    ): R = visitElement(catch, data)

    open fun visitCommandTypePattern(
        commandTypePattern: CfirCommandTypePattern,
        data: D,
    ): R = visitElement(commandTypePattern, data)

    open fun visitHandleClause(
        handleClause: CfirHandleClause,
        data: D,
    ): R = visitElement(handleClause, data)

    open fun visitLoopExpression(
        loopExpression: CfirLoopExpression,
        data: D,
    ): R = visitElement(loopExpression, data)

    open fun visitForInExpression(
        forInExpression: CfirForInExpression,
        data: D,
    ): R = visitElement(forInExpression, data)

    open fun visitTryExpression(
        tryExpression: CfirTryExpression,
        data: D,
    ): R = visitElement(tryExpression, data)

    open fun visitThrowExpression(
        throwExpression: CfirThrowExpression,
        data: D,
    ): R = visitElement(throwExpression, data)

    open fun visitResolvedDeclarationStatus(
        resolvedDeclarationStatus: CfirResolvedDeclarationStatus,
        data: D,
    ): R = visitElement(resolvedDeclarationStatus, data)

    open fun visitPerformExpression(
        performExpression: CfirPerformExpression,
        data: D,
    ): R = visitElement(performExpression, data)

    open fun visitResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: D,
    ): R = visitElement(resumeExpression, data)

    open fun visitReturnExpression(
        returnExpression: CfirReturnExpression,
        data: D,
    ): R = visitElement(returnExpression, data)

    open fun <E : CfirTargetElement> visitJump(
        jump: CfirJump<E>,
        data: D,
    ): R = visitElement(jump, data)

    open fun visitLoopJump(
        loopJump: CfirLoopJump,
        data: D,
    ): R = visitElement(loopJump, data)

    open fun visitBreakExpression(
        breakExpression: CfirBreakExpression,
        data: D,
    ): R = visitElement(breakExpression, data)

    open fun visitContinueExpression(
        continueExpression: CfirContinueExpression,
        data: D,
    ): R = visitElement(continueExpression, data)

    open fun visitAnonymousFunction(
        anonymousFunction: CfirAnonymousFunction,
        data: D,
    ): R = visitElement(anonymousFunction, data)

    open fun visitResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: D,
    ): R = visitElement(resolvedErrorReference, data)

    open fun visitAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: D,
    ): R = visitElement(anonymousFunctionExpression, data)

    open fun visitRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: D,
    ): R = visitElement(rangeExpression, data)

    open fun visitArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: D,
    ): R = visitElement(arrayLiteral, data)

    open fun visitTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: D,
    ): R = visitElement(tupleLiteral, data)

    open fun visitFunctionBodyOwner(
        functionBodyOwner: CfirFunctionBodyOwner,
        data: D,
    ): R = visitElement(functionBodyOwner, data)

    open fun visitIterationOwner(
        iterationOwner: CfirIterationOwner,
        data: D,
    ): R = visitElement(iterationOwner, data)

    open fun visitTargetElement(
        targetElement: CfirTargetElement,
        data: D,
    ): R = visitElement(targetElement, data)

    open fun visitSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: D,
    ): R = visitElement(spawnExpression, data)

    open fun visitSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: D,
    ): R = visitElement(synchronizedExpression, data)

    open fun visitUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: D,
    ): R = visitElement(unsafeExpression, data)

    open fun visitQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: D,
    ): R = visitElement(quoteExpression, data)

    open fun visitSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: D,
    ): R = visitElement(subscriptExpression, data)

    open fun visitDiagnosticHolder(
        diagnosticHolder: CfirDiagnosticHolder,
        data: D,
    ): R = visitElement(diagnosticHolder, data)

    open fun visitErrorExpression(
        errorExpression: CfirErrorExpression,
        data: D,
    ): R = visitElement(errorExpression, data)

    open fun visitPattern(
        pattern: CfirPattern,
        data: D,
    ): R = visitElement(pattern, data)

    open fun visitConstPattern(
        constPattern: CfirConstPattern,
        data: D,
    ): R = visitElement(constPattern, data)

    open fun visitWildcardPattern(
        wildcardPattern: CfirWildcardPattern,
        data: D,
    ): R = visitElement(wildcardPattern, data)

    open fun visitBindingPattern(
        bindingPattern: CfirBindingPattern,
        data: D,
    ): R = visitElement(bindingPattern, data)

    open fun visitVarOrEnumPattern(
        varOrEnumPattern: CfirVarOrEnumPattern,
        data: D,
    ): R = visitElement(varOrEnumPattern, data)

    open fun visitTuplePattern(
        tuplePattern: CfirTuplePattern,
        data: D,
    ): R = visitElement(tuplePattern, data)

    open fun visitEnumPattern(
        enumPattern: CfirEnumPattern,
        data: D,
    ): R = visitElement(enumPattern, data)

    open fun visitTypePattern(
        typePattern: CfirTypePattern,
        data: D,
    ): R = visitElement(typePattern, data)

    open fun visitTypeRef(
        typeRef: CfirTypeRef,
        data: D,
    ): R = visitElement(typeRef, data)

    open fun visitResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: D,
    ): R = visitElement(resolvedTypeRef, data)

    open fun visitUnresolvedTypeRef(
        unresolvedTypeRef: CfirUnresolvedTypeRef,
        data: D,
    ): R = visitElement(unresolvedTypeRef, data)

    open fun visitQualifierPart(
        qualifierPart: CfirQualifierPart,
        data: D,
    ): R = visitElement(qualifierPart, data)

    open fun visitParenthesizedTypeRef(
        parenthesizedTypeRef: CfirParenthesizedTypeRef,
        data: D,
    ): R = visitElement(parenthesizedTypeRef, data)

    open fun visitUserTypeRef(
        userTypeRef: CfirUserTypeRef,
        data: D,
    ): R = visitElement(userTypeRef, data)

    open fun visitBasicTypeRef(
        basicTypeRef: CfirBasicTypeRef,
        data: D,
    ): R = visitElement(basicTypeRef, data)

    open fun visitImplicitTypeRef(
        implicitTypeRef: CfirImplicitTypeRef,
        data: D,
    ): R = visitElement(implicitTypeRef, data)

    open fun visitFunctionTypeRef(
        functionTypeRef: CfirFunctionTypeRef,
        data: D,
    ): R = visitElement(functionTypeRef, data)

    open fun visitOptionTypeRef(
        optionTypeRef: CfirOptionTypeRef,
        data: D,
    ): R = visitElement(optionTypeRef, data)

    open fun visitTupleTypeRef(
        tupleTypeRef: CfirTupleTypeRef,
        data: D,
    ): R = visitElement(tupleTypeRef, data)

    open fun visitVArrayTypeRef(
        vArrayTypeRef: CfirVArrayTypeRef,
        data: D,
    ): R = visitElement(vArrayTypeRef, data)

    open fun visitErrorTypeRef(
        errorTypeRef: CfirErrorTypeRef,
        data: D,
    ): R = visitElement(errorTypeRef, data)

    open fun visitReference(
        reference: CfirReference,
        data: D,
    ): R = visitElement(reference, data)

    open fun visitControlFlowGraphReference(
        controlFlowGraphReference: CfirControlFlowGraphReference,
        data: D,
    ): R = visitElement(controlFlowGraphReference, data)

    open fun visitNamedReference(
        namedReference: CfirNamedReference,
        data: D,
    ): R = visitElement(namedReference, data)

    open fun visitResolvedNamedReference(
        resolvedNamedReference: CfirResolvedNamedReference,
        data: D,
    ): R = visitElement(resolvedNamedReference, data)

    open fun visitResolvedBuiltinOperatorReference(
        resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference,
        data: D,
    ): R = visitElement(resolvedBuiltinOperatorReference, data)

    open fun visitErrorReference(
        errorReference: CfirErrorReference,
        data: D,
    ): R = visitElement(errorReference, data)
}
