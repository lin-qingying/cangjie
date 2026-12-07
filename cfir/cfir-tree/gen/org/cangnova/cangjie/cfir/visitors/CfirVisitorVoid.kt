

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
 * Auto-generated by [org.cangnova.cangjie.cfir.tree.generator.printer.VisitorVoidPrinter]
 */
abstract class CfirVisitorVoid : CfirVisitor<Unit, Nothing?>() {

    final override fun visitElement(
        element: CfirElement,
        data: Nothing?,
    ) {
        visitElement(element)
    }

    abstract fun visitElement(element: CfirElement)

    final override fun visitElementWithResolveState(
        elementWithResolveState: CfirElementWithResolveState,
        data: Nothing?,
    ) {
        visitElementWithResolveState(elementWithResolveState)
    }

    open fun visitElementWithResolveState(elementWithResolveState: CfirElementWithResolveState) {
        visitElement(elementWithResolveState)
    }

    final override fun visitAnnotationContainer(
        annotationContainer: CfirAnnotationContainer,
        data: Nothing?,
    ) {
        visitAnnotationContainer(annotationContainer)
    }

    open fun visitAnnotationContainer(annotationContainer: CfirAnnotationContainer) {
        visitElement(annotationContainer)
    }

    final override fun visitControlFlowGraphOwner(
        controlFlowGraphOwner: CfirControlFlowGraphOwner,
        data: Nothing?,
    ) {
        visitControlFlowGraphOwner(controlFlowGraphOwner)
    }

    open fun visitControlFlowGraphOwner(controlFlowGraphOwner: CfirControlFlowGraphOwner) {
        visitElement(controlFlowGraphOwner)
    }

    final override fun visitWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: Nothing?,
    ) {
        visitWrappedExpression(wrappedExpression)
    }

    open fun visitWrappedExpression(wrappedExpression: CfirWrappedExpression) {
        visitElement(wrappedExpression)
    }

    final override fun visitOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: Nothing?,
    ) {
        visitOptionalExpression(optionalExpression)
    }

    open fun visitOptionalExpression(optionalExpression: CfirOptionalExpression) {
        visitElement(optionalExpression)
    }

    final override fun visitOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: Nothing?,
    ) {
        visitOptionalChainExpression(optionalChainExpression)
    }

    open fun visitOptionalChainExpression(optionalChainExpression: CfirOptionalChainExpression) {
        visitElement(optionalChainExpression)
    }

    final override fun visitIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: Nothing?,
    ) {
        visitIfAvailableExpression(ifAvailableExpression)
    }

    open fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression) {
        visitElement(ifAvailableExpression)
    }

    final override fun visitFeaturesDirective(
        featuresDirective: CfirFeaturesDirective,
        data: Nothing?,
    ) {
        visitFeaturesDirective(featuresDirective)
    }

    open fun visitFeaturesDirective(featuresDirective: CfirFeaturesDirective) {
        visitElement(featuresDirective)
    }

    final override fun visitResolvable(
        resolvable: CfirResolvable,
        data: Nothing?,
    ) {
        visitResolvable(resolvable)
    }

    open fun visitResolvable(resolvable: CfirResolvable) {
        visitElement(resolvable)
    }

    final override fun visitPackageDirective(
        packageDirective: CfirPackageDirective,
        data: Nothing?,
    ) {
        visitPackageDirective(packageDirective)
    }

    open fun visitPackageDirective(packageDirective: CfirPackageDirective) {
        visitElement(packageDirective)
    }

    final override fun visitImport(
        import: CfirImport,
        data: Nothing?,
    ) {
        visitImport(import)
    }

    open fun visitImport(import: CfirImport) {
        visitElement(import)
    }

    final override fun visitResolvedImport(
        resolvedImport: CfirResolvedImport,
        data: Nothing?,
    ) {
        visitResolvedImport(resolvedImport)
    }

    open fun visitResolvedImport(resolvedImport: CfirResolvedImport) {
        visitElement(resolvedImport)
    }

    final override fun visitAnnotation(
        annotation: CfirAnnotation,
        data: Nothing?,
    ) {
        visitAnnotation(annotation)
    }

    open fun visitAnnotation(annotation: CfirAnnotation) {
        visitElement(annotation)
    }

    final override fun visitStatement(
        statement: CfirStatement,
        data: Nothing?,
    ) {
        visitStatement(statement)
    }

    open fun visitStatement(statement: CfirStatement) {
        visitElement(statement)
    }

    final override fun visitTypeParameterRef(
        typeParameterRef: CfirTypeParameterRef,
        data: Nothing?,
    ) {
        visitTypeParameterRef(typeParameterRef)
    }

    open fun visitTypeParameterRef(typeParameterRef: CfirTypeParameterRef) {
        visitElement(typeParameterRef)
    }

    final override fun visitDeclaration(
        declaration: CfirDeclaration,
        data: Nothing?,
    ) {
        visitDeclaration(declaration)
    }

    open fun visitDeclaration(declaration: CfirDeclaration) {
        visitElement(declaration)
    }

    final override fun visitTypeParameterRefsOwner(
        typeParameterRefsOwner: CfirTypeParameterRefsOwner,
        data: Nothing?,
    ) {
        visitTypeParameterRefsOwner(typeParameterRefsOwner)
    }

    open fun visitTypeParameterRefsOwner(typeParameterRefsOwner: CfirTypeParameterRefsOwner) {
        visitElement(typeParameterRefsOwner)
    }

    final override fun visitTypeParametersOwner(
        typeParametersOwner: CfirTypeParametersOwner,
        data: Nothing?,
    ) {
        visitTypeParametersOwner(typeParametersOwner)
    }

    open fun visitTypeParametersOwner(typeParametersOwner: CfirTypeParametersOwner) {
        visitElement(typeParametersOwner)
    }

    final override fun visitMemberDeclaration(
        memberDeclaration: CfirMemberDeclaration,
        data: Nothing?,
    ) {
        visitMemberDeclaration(memberDeclaration)
    }

    open fun visitMemberDeclaration(memberDeclaration: CfirMemberDeclaration) {
        visitElement(memberDeclaration)
    }

    final override fun visitCallableDeclaration(
        callableDeclaration: CfirCallableDeclaration,
        data: Nothing?,
    ) {
        visitCallableDeclaration(callableDeclaration)
    }

    open fun visitCallableDeclaration(callableDeclaration: CfirCallableDeclaration) {
        visitElement(callableDeclaration)
    }

    final override fun visitClassLikeDeclaration(
        classLikeDeclaration: CfirClassLikeDeclaration,
        data: Nothing?,
    ) {
        visitClassLikeDeclaration(classLikeDeclaration)
    }

    open fun visitClassLikeDeclaration(classLikeDeclaration: CfirClassLikeDeclaration) {
        visitElement(classLikeDeclaration)
    }

    final override fun visitClassDeclaration(
        classDeclaration: CfirClassDeclaration,
        data: Nothing?,
    ) {
        visitClassDeclaration(classDeclaration)
    }

    open fun visitClassDeclaration(classDeclaration: CfirClassDeclaration) {
        visitElement(classDeclaration)
    }

    final override fun visitFile(
        file: CfirFile,
        data: Nothing?,
    ) {
        visitFile(file)
    }

    open fun visitFile(file: CfirFile) {
        visitElement(file)
    }

    final override fun visitCodeFragment(
        codeFragment: CfirCodeFragment,
        data: Nothing?,
    ) {
        visitCodeFragment(codeFragment)
    }

    open fun visitCodeFragment(codeFragment: CfirCodeFragment) {
        visitElement(codeFragment)
    }

    final override fun visitClass(
        klass: CfirClass,
        data: Nothing?,
    ) {
        visitClass(klass)
    }

    open fun visitClass(klass: CfirClass) {
        visitElement(klass)
    }

    final override fun visitInterface(
        `interface`: CfirInterface,
        data: Nothing?,
    ) {
        visitInterface(`interface`)
    }

    open fun visitInterface(`interface`: CfirInterface) {
        visitElement(`interface`)
    }

    final override fun visitStruct(
        struct: CfirStruct,
        data: Nothing?,
    ) {
        visitStruct(struct)
    }

    open fun visitStruct(struct: CfirStruct) {
        visitElement(struct)
    }

    final override fun visitEnum(
        enum: CfirEnum,
        data: Nothing?,
    ) {
        visitEnum(enum)
    }

    open fun visitEnum(enum: CfirEnum) {
        visitElement(enum)
    }

    final override fun visitEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: Nothing?,
    ) {
        visitEnumConstructor(enumConstructor)
    }

    open fun visitEnumConstructor(enumConstructor: CfirEnumConstructor) {
        visitElement(enumConstructor)
    }

    final override fun visitExtend(
        extend: CfirExtend,
        data: Nothing?,
    ) {
        visitExtend(extend)
    }

    open fun visitExtend(extend: CfirExtend) {
        visitElement(extend)
    }

    final override fun visitTypeAlias(
        typeAlias: CfirTypeAlias,
        data: Nothing?,
    ) {
        visitTypeAlias(typeAlias)
    }

    open fun visitTypeAlias(typeAlias: CfirTypeAlias) {
        visitElement(typeAlias)
    }

    final override fun visitFunction(
        function: CfirFunction,
        data: Nothing?,
    ) {
        visitFunction(function)
    }

    open fun visitFunction(function: CfirFunction) {
        visitElement(function)
    }

    final override fun visitNamedFunction(
        namedFunction: CfirNamedFunction,
        data: Nothing?,
    ) {
        visitNamedFunction(namedFunction)
    }

    open fun visitNamedFunction(namedFunction: CfirNamedFunction) {
        visitElement(namedFunction)
    }

    final override fun visitMainFunction(
        mainFunction: CfirMainFunction,
        data: Nothing?,
    ) {
        visitMainFunction(mainFunction)
    }

    open fun visitMainFunction(mainFunction: CfirMainFunction) {
        visitElement(mainFunction)
    }

    final override fun visitMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: Nothing?,
    ) {
        visitMacroDeclaration(macroDeclaration)
    }

    open fun visitMacroDeclaration(macroDeclaration: CfirMacroDeclaration) {
        visitElement(macroDeclaration)
    }

    final override fun visitFinalizer(
        finalizer: CfirFinalizer,
        data: Nothing?,
    ) {
        visitFinalizer(finalizer)
    }

    open fun visitFinalizer(finalizer: CfirFinalizer) {
        visitElement(finalizer)
    }

    final override fun visitConstructor(
        constructor: CfirConstructor,
        data: Nothing?,
    ) {
        visitConstructor(constructor)
    }

    open fun visitConstructor(constructor: CfirConstructor) {
        visitElement(constructor)
    }

    final override fun visitInvalidDeclaration(
        invalidDeclaration: CfirInvalidDeclaration,
        data: Nothing?,
    ) {
        visitInvalidDeclaration(invalidDeclaration)
    }

    open fun visitInvalidDeclaration(invalidDeclaration: CfirInvalidDeclaration) {
        visitElement(invalidDeclaration)
    }

    final override fun visitMacroExpansionDeclaration(
        macroExpansionDeclaration: CfirMacroExpansionDeclaration,
        data: Nothing?,
    ) {
        visitMacroExpansionDeclaration(macroExpansionDeclaration)
    }

    open fun visitMacroExpansionDeclaration(macroExpansionDeclaration: CfirMacroExpansionDeclaration) {
        visitElement(macroExpansionDeclaration)
    }

    final override fun visitProperty(
        property: CfirProperty,
        data: Nothing?,
    ) {
        visitProperty(property)
    }

    open fun visitProperty(property: CfirProperty) {
        visitElement(property)
    }

    final override fun visitPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: Nothing?,
    ) {
        visitPropertyAccessor(propertyAccessor)
    }

    open fun visitPropertyAccessor(propertyAccessor: CfirPropertyAccessor) {
        visitElement(propertyAccessor)
    }

    final override fun visitVariable(
        variable: CfirVariable,
        data: Nothing?,
    ) {
        visitVariable(variable)
    }

    open fun visitVariable(variable: CfirVariable) {
        visitElement(variable)
    }

    final override fun visitFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: Nothing?,
    ) {
        visitFieldVariable(fieldVariable)
    }

    open fun visitFieldVariable(fieldVariable: CfirFieldVariable) {
        visitElement(fieldVariable)
    }

    final override fun visitResourceVariable(
        resourceVariable: CfirResourceVariable,
        data: Nothing?,
    ) {
        visitResourceVariable(resourceVariable)
    }

    open fun visitResourceVariable(resourceVariable: CfirResourceVariable) {
        visitElement(resourceVariable)
    }

    final override fun visitPatternVariable(
        patternVariable: CfirPatternVariable,
        data: Nothing?,
    ) {
        visitPatternVariable(patternVariable)
    }

    open fun visitPatternVariable(patternVariable: CfirPatternVariable) {
        visitElement(patternVariable)
    }

    final override fun visitPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: Nothing?,
    ) {
        visitPatternBindingVariable(patternBindingVariable)
    }

    open fun visitPatternBindingVariable(patternBindingVariable: CfirPatternBindingVariable) {
        visitElement(patternBindingVariable)
    }

    final override fun visitValueParameter(
        valueParameter: CfirValueParameter,
        data: Nothing?,
    ) {
        visitValueParameter(valueParameter)
    }

    open fun visitValueParameter(valueParameter: CfirValueParameter) {
        visitElement(valueParameter)
    }

    final override fun visitTypeParameter(
        typeParameter: CfirTypeParameter,
        data: Nothing?,
    ) {
        visitTypeParameter(typeParameter)
    }

    open fun visitTypeParameter(typeParameter: CfirTypeParameter) {
        visitElement(typeParameter)
    }

    final override fun visitConstructedClassTypeParameterRef(
        constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef,
        data: Nothing?,
    ) {
        visitConstructedClassTypeParameterRef(constructedClassTypeParameterRef)
    }

    open fun visitConstructedClassTypeParameterRef(constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef) {
        visitElement(constructedClassTypeParameterRef)
    }

    final override fun visitDeclarationStatus(
        declarationStatus: CfirDeclarationStatus,
        data: Nothing?,
    ) {
        visitDeclarationStatus(declarationStatus)
    }

    open fun visitDeclarationStatus(declarationStatus: CfirDeclarationStatus) {
        visitElement(declarationStatus)
    }

    final override fun visitExpression(
        expression: CfirExpression,
        data: Nothing?,
    ) {
        visitExpression(expression)
    }

    open fun visitExpression(expression: CfirExpression) {
        visitElement(expression)
    }

    final override fun visitNativeMatchExpression(
        nativeMatchExpression: CfirNativeMatchExpression,
        data: Nothing?,
    ) {
        visitNativeMatchExpression(nativeMatchExpression)
    }

    open fun visitNativeMatchExpression(nativeMatchExpression: CfirNativeMatchExpression) {
        visitElement(nativeMatchExpression)
    }

    final override fun visitNativeMatchCase(
        nativeMatchCase: CfirNativeMatchCase,
        data: Nothing?,
    ) {
        visitNativeMatchCase(nativeMatchCase)
    }

    open fun visitNativeMatchCase(nativeMatchCase: CfirNativeMatchCase) {
        visitElement(nativeMatchCase)
    }

    final override fun visitNativeConditionMatchExpression(
        nativeConditionMatchExpression: CfirNativeConditionMatchExpression,
        data: Nothing?,
    ) {
        visitNativeConditionMatchExpression(nativeConditionMatchExpression)
    }

    open fun visitNativeConditionMatchExpression(nativeConditionMatchExpression: CfirNativeConditionMatchExpression) {
        visitElement(nativeConditionMatchExpression)
    }

    final override fun visitNativeConditionMatchCase(
        nativeConditionMatchCase: CfirNativeConditionMatchCase,
        data: Nothing?,
    ) {
        visitNativeConditionMatchCase(nativeConditionMatchCase)
    }

    open fun visitNativeConditionMatchCase(nativeConditionMatchCase: CfirNativeConditionMatchCase) {
        visitElement(nativeConditionMatchCase)
    }

    final override fun visitLetPatternDestructorExpression(
        letPatternDestructorExpression: CfirLetPatternDestructorExpression,
        data: Nothing?,
    ) {
        visitLetPatternDestructorExpression(letPatternDestructorExpression)
    }

    open fun visitLetPatternDestructorExpression(letPatternDestructorExpression: CfirLetPatternDestructorExpression) {
        visitElement(letPatternDestructorExpression)
    }

    final override fun visitNativeCatch(
        nativeCatch: CfirNativeCatch,
        data: Nothing?,
    ) {
        visitNativeCatch(nativeCatch)
    }

    open fun visitNativeCatch(nativeCatch: CfirNativeCatch) {
        visitElement(nativeCatch)
    }

    final override fun visitNativeTryExpression(
        nativeTryExpression: CfirNativeTryExpression,
        data: Nothing?,
    ) {
        visitNativeTryExpression(nativeTryExpression)
    }

    open fun visitNativeTryExpression(nativeTryExpression: CfirNativeTryExpression) {
        visitElement(nativeTryExpression)
    }

    final override fun visitPrimitiveTypeExpression(
        primitiveTypeExpression: CfirPrimitiveTypeExpression,
        data: Nothing?,
    ) {
        visitPrimitiveTypeExpression(primitiveTypeExpression)
    }

    open fun visitPrimitiveTypeExpression(primitiveTypeExpression: CfirPrimitiveTypeExpression) {
        visitElement(primitiveTypeExpression)
    }

    final override fun visitWildcardExpression(
        wildcardExpression: CfirWildcardExpression,
        data: Nothing?,
    ) {
        visitWildcardExpression(wildcardExpression)
    }

    open fun visitWildcardExpression(wildcardExpression: CfirWildcardExpression) {
        visitElement(wildcardExpression)
    }

    final override fun visitFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: Nothing?,
    ) {
        visitFunctionArgument(functionArgument)
    }

    open fun visitFunctionArgument(functionArgument: CfirFunctionArgument) {
        visitElement(functionArgument)
    }

    final override fun visitCallExpression(
        callExpression: CfirCallExpression,
        data: Nothing?,
    ) {
        visitCallExpression(callExpression)
    }

    open fun visitCallExpression(callExpression: CfirCallExpression) {
        visitElement(callExpression)
    }

    final override fun visitUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: Nothing?,
    ) {
        visitUnaryExpression(unaryExpression)
    }

    open fun visitUnaryExpression(unaryExpression: CfirUnaryExpression) {
        visitElement(unaryExpression)
    }

    final override fun visitBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: Nothing?,
    ) {
        visitBinaryExpression(binaryExpression)
    }

    open fun visitBinaryExpression(binaryExpression: CfirBinaryExpression) {
        visitElement(binaryExpression)
    }

    final override fun visitArrayCreationExpression(
        arrayCreationExpression: CfirArrayCreationExpression,
        data: Nothing?,
    ) {
        visitArrayCreationExpression(arrayCreationExpression)
    }

    open fun visitArrayCreationExpression(arrayCreationExpression: CfirArrayCreationExpression) {
        visitElement(arrayCreationExpression)
    }

    final override fun visitPointerExpression(
        pointerExpression: CfirPointerExpression,
        data: Nothing?,
    ) {
        visitPointerExpression(pointerExpression)
    }

    open fun visitPointerExpression(pointerExpression: CfirPointerExpression) {
        visitElement(pointerExpression)
    }

    final override fun visitResolvedSpawnExpression(
        resolvedSpawnExpression: CfirResolvedSpawnExpression,
        data: Nothing?,
    ) {
        visitResolvedSpawnExpression(resolvedSpawnExpression)
    }

    open fun visitResolvedSpawnExpression(resolvedSpawnExpression: CfirResolvedSpawnExpression) {
        visitElement(resolvedSpawnExpression)
    }

    final override fun visitBlock(
        block: CfirBlock,
        data: Nothing?,
    ) {
        visitBlock(block)
    }

    open fun visitBlock(block: CfirBlock) {
        visitElement(block)
    }

    final override fun visitLazyBlock(
        lazyBlock: CfirLazyBlock,
        data: Nothing?,
    ) {
        visitLazyBlock(lazyBlock)
    }

    open fun visitLazyBlock(lazyBlock: CfirLazyBlock) {
        visitElement(lazyBlock)
    }

    final override fun visitLazyExpression(
        lazyExpression: CfirLazyExpression,
        data: Nothing?,
    ) {
        visitLazyExpression(lazyExpression)
    }

    open fun visitLazyExpression(lazyExpression: CfirLazyExpression) {
        visitElement(lazyExpression)
    }

    final override fun visitLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: Nothing?,
    ) {
        visitLiteralExpression(literalExpression)
    }

    open fun visitLiteralExpression(literalExpression: CfirLiteralExpression) {
        visitElement(literalExpression)
    }

    final override fun visitStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: Nothing?,
    ) {
        visitStringInterpolation(stringInterpolation)
    }

    open fun visitStringInterpolation(stringInterpolation: CfirStringInterpolation) {
        visitElement(stringInterpolation)
    }

    final override fun visitNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: Nothing?,
    ) {
        visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase)
    }

    open fun visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase) {
        visitElement(namedReferenceWithCandidateBase)
    }

    final override fun visitErrorPrimaryConstructor(
        errorPrimaryConstructor: CfirErrorPrimaryConstructor,
        data: Nothing?,
    ) {
        visitErrorPrimaryConstructor(errorPrimaryConstructor)
    }

    open fun visitErrorPrimaryConstructor(errorPrimaryConstructor: CfirErrorPrimaryConstructor) {
        visitElement(errorPrimaryConstructor)
    }

    final override fun visitFunctionCall(
        functionCall: CfirFunctionCall,
        data: Nothing?,
    ) {
        visitFunctionCall(functionCall)
    }

    open fun visitFunctionCall(functionCall: CfirFunctionCall) {
        visitElement(functionCall)
    }

    final override fun visitIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: Nothing?,
    ) {
        visitIncrementDecrementExpression(incrementDecrementExpression)
    }

    open fun visitIncrementDecrementExpression(incrementDecrementExpression: CfirIncrementDecrementExpression) {
        visitElement(incrementDecrementExpression)
    }

    final override fun visitErrorNamedReference(
        errorNamedReference: CfirErrorNamedReference,
        data: Nothing?,
    ) {
        visitErrorNamedReference(errorNamedReference)
    }

    open fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference) {
        visitElement(errorNamedReference)
    }

    final override fun visitArgumentList(
        argumentList: CfirArgumentList,
        data: Nothing?,
    ) {
        visitArgumentList(argumentList)
    }

    open fun visitArgumentList(argumentList: CfirArgumentList) {
        visitElement(argumentList)
    }

    final override fun visitInoutArgumentExpression(
        inoutArgumentExpression: CfirInoutArgumentExpression,
        data: Nothing?,
    ) {
        visitInoutArgumentExpression(inoutArgumentExpression)
    }

    open fun visitInoutArgumentExpression(inoutArgumentExpression: CfirInoutArgumentExpression) {
        visitElement(inoutArgumentExpression)
    }

    final override fun visitNamedArgumentExpression(
        namedArgumentExpression: CfirNamedArgumentExpression,
        data: Nothing?,
    ) {
        visitNamedArgumentExpression(namedArgumentExpression)
    }

    open fun visitNamedArgumentExpression(namedArgumentExpression: CfirNamedArgumentExpression) {
        visitElement(namedArgumentExpression)
    }

    final override fun visitCall(
        call: CfirCall,
        data: Nothing?,
    ) {
        visitCall(call)
    }

    open fun visitCall(call: CfirCall) {
        visitElement(call)
    }

    final override fun visitAnnotationArgumentMapping(
        annotationArgumentMapping: CfirAnnotationArgumentMapping,
        data: Nothing?,
    ) {
        visitAnnotationArgumentMapping(annotationArgumentMapping)
    }

    open fun visitAnnotationArgumentMapping(annotationArgumentMapping: CfirAnnotationArgumentMapping) {
        visitElement(annotationArgumentMapping)
    }

    final override fun visitAnnotationCall(
        annotationCall: CfirAnnotationCall,
        data: Nothing?,
    ) {
        visitAnnotationCall(annotationCall)
    }

    open fun visitAnnotationCall(annotationCall: CfirAnnotationCall) {
        visitElement(annotationCall)
    }

    final override fun visitSuperReference(
        superReference: CfirSuperReference,
        data: Nothing?,
    ) {
        visitSuperReference(superReference)
    }

    open fun visitSuperReference(superReference: CfirSuperReference) {
        visitElement(superReference)
    }

    final override fun visitThisReference(
        thisReference: CfirThisReference,
        data: Nothing?,
    ) {
        visitThisReference(thisReference)
    }

    open fun visitThisReference(thisReference: CfirThisReference) {
        visitElement(thisReference)
    }

    final override fun visitResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: Nothing?,
    ) {
        visitResolvedQualifier(resolvedQualifier)
    }

    open fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier) {
        visitElement(resolvedQualifier)
    }

    final override fun visitErrorResolvedQualifier(
        errorResolvedQualifier: CfirErrorResolvedQualifier,
        data: Nothing?,
    ) {
        visitErrorResolvedQualifier(errorResolvedQualifier)
    }

    open fun visitErrorResolvedQualifier(errorResolvedQualifier: CfirErrorResolvedQualifier) {
        visitElement(errorResolvedQualifier)
    }

    final override fun visitNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: Nothing?,
    ) {
        visitNamedAccessExpression(namedAccessExpression)
    }

    open fun visitNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression) {
        visitElement(namedAccessExpression)
    }

    final override fun visitQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: Nothing?,
    ) {
        visitQualifiedAccessExpression(qualifiedAccessExpression)
    }

    open fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression) {
        visitElement(qualifiedAccessExpression)
    }

    final override fun visitSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: Nothing?,
    ) {
        visitSuperReceiverExpression(superReceiverExpression)
    }

    open fun visitSuperReceiverExpression(superReceiverExpression: CfirSuperReceiverExpression) {
        visitElement(superReceiverExpression)
    }

    final override fun visitErrorFunction(
        errorFunction: CfirErrorFunction,
        data: Nothing?,
    ) {
        visitErrorFunction(errorFunction)
    }

    open fun visitErrorFunction(errorFunction: CfirErrorFunction) {
        visitElement(errorFunction)
    }

    final override fun visitErrorNamedValue(
        errorNamedValue: CfirErrorNamedValue,
        data: Nothing?,
    ) {
        visitErrorNamedValue(errorNamedValue)
    }

    open fun visitErrorNamedValue(errorNamedValue: CfirErrorNamedValue) {
        visitElement(errorNamedValue)
    }

    final override fun visitAssignment(
        assignment: CfirAssignment,
        data: Nothing?,
    ) {
        visitAssignment(assignment)
    }

    open fun visitAssignment(assignment: CfirAssignment) {
        visitElement(assignment)
    }

    final override fun visitAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: Nothing?,
    ) {
        visitAugmentedAssignment(augmentedAssignment)
    }

    open fun visitAugmentedAssignment(augmentedAssignment: CfirAugmentedAssignment) {
        visitElement(augmentedAssignment)
    }

    final override fun visitBinaryOp(
        binaryOp: CfirBinaryOp,
        data: Nothing?,
    ) {
        visitBinaryOp(binaryOp)
    }

    open fun visitBinaryOp(binaryOp: CfirBinaryOp) {
        visitElement(binaryOp)
    }

    final override fun visitComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: Nothing?,
    ) {
        visitComparisonExpression(comparisonExpression)
    }

    open fun visitComparisonExpression(comparisonExpression: CfirComparisonExpression) {
        visitElement(comparisonExpression)
    }

    final override fun visitTypeOperator(
        typeOperator: CfirTypeOperator,
        data: Nothing?,
    ) {
        visitTypeOperator(typeOperator)
    }

    open fun visitTypeOperator(typeOperator: CfirTypeOperator) {
        visitElement(typeOperator)
    }

    final override fun visitTypeConversion(
        typeConversion: CfirTypeConversion,
        data: Nothing?,
    ) {
        visitTypeConversion(typeConversion)
    }

    open fun visitTypeConversion(typeConversion: CfirTypeConversion) {
        visitElement(typeConversion)
    }

    final override fun visitLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: Nothing?,
    ) {
        visitLetPatternExpression(letPatternExpression)
    }

    open fun visitLetPatternExpression(letPatternExpression: CfirLetPatternExpression) {
        visitElement(letPatternExpression)
    }

    final override fun visitIfExpression(
        ifExpression: CfirIfExpression,
        data: Nothing?,
    ) {
        visitIfExpression(ifExpression)
    }

    open fun visitIfExpression(ifExpression: CfirIfExpression) {
        visitElement(ifExpression)
    }

    final override fun visitMatchExpression(
        matchExpression: CfirMatchExpression,
        data: Nothing?,
    ) {
        visitMatchExpression(matchExpression)
    }

    open fun visitMatchExpression(matchExpression: CfirMatchExpression) {
        visitElement(matchExpression)
    }

    final override fun visitOrPattern(
        orPattern: CfirOrPattern,
        data: Nothing?,
    ) {
        visitOrPattern(orPattern)
    }

    open fun visitOrPattern(orPattern: CfirOrPattern) {
        visitElement(orPattern)
    }

    final override fun visitExpressionPattern(
        expressionPattern: CfirExpressionPattern,
        data: Nothing?,
    ) {
        visitExpressionPattern(expressionPattern)
    }

    open fun visitExpressionPattern(expressionPattern: CfirExpressionPattern) {
        visitElement(expressionPattern)
    }

    final override fun visitMatchBranch(
        matchBranch: CfirMatchBranch,
        data: Nothing?,
    ) {
        visitMatchBranch(matchBranch)
    }

    open fun visitMatchBranch(matchBranch: CfirMatchBranch) {
        visitElement(matchBranch)
    }

    final override fun visitCatchPattern(
        catchPattern: CfirCatchPattern,
        data: Nothing?,
    ) {
        visitCatchPattern(catchPattern)
    }

    open fun visitCatchPattern(catchPattern: CfirCatchPattern) {
        visitElement(catchPattern)
    }

    final override fun visitCatch(
        catch: CfirCatch,
        data: Nothing?,
    ) {
        visitCatch(catch)
    }

    open fun visitCatch(catch: CfirCatch) {
        visitElement(catch)
    }

    final override fun visitCommandTypePattern(
        commandTypePattern: CfirCommandTypePattern,
        data: Nothing?,
    ) {
        visitCommandTypePattern(commandTypePattern)
    }

    open fun visitCommandTypePattern(commandTypePattern: CfirCommandTypePattern) {
        visitElement(commandTypePattern)
    }

    final override fun visitHandleClause(
        handleClause: CfirHandleClause,
        data: Nothing?,
    ) {
        visitHandleClause(handleClause)
    }

    open fun visitHandleClause(handleClause: CfirHandleClause) {
        visitElement(handleClause)
    }

    final override fun visitLoopExpression(
        loopExpression: CfirLoopExpression,
        data: Nothing?,
    ) {
        visitLoopExpression(loopExpression)
    }

    open fun visitLoopExpression(loopExpression: CfirLoopExpression) {
        visitElement(loopExpression)
    }

    final override fun visitForInExpression(
        forInExpression: CfirForInExpression,
        data: Nothing?,
    ) {
        visitForInExpression(forInExpression)
    }

    open fun visitForInExpression(forInExpression: CfirForInExpression) {
        visitElement(forInExpression)
    }

    final override fun visitTryExpression(
        tryExpression: CfirTryExpression,
        data: Nothing?,
    ) {
        visitTryExpression(tryExpression)
    }

    open fun visitTryExpression(tryExpression: CfirTryExpression) {
        visitElement(tryExpression)
    }

    final override fun visitThrowExpression(
        throwExpression: CfirThrowExpression,
        data: Nothing?,
    ) {
        visitThrowExpression(throwExpression)
    }

    open fun visitThrowExpression(throwExpression: CfirThrowExpression) {
        visitElement(throwExpression)
    }

    final override fun visitResolvedDeclarationStatus(
        resolvedDeclarationStatus: CfirResolvedDeclarationStatus,
        data: Nothing?,
    ) {
        visitResolvedDeclarationStatus(resolvedDeclarationStatus)
    }

    open fun visitResolvedDeclarationStatus(resolvedDeclarationStatus: CfirResolvedDeclarationStatus) {
        visitElement(resolvedDeclarationStatus)
    }

    final override fun visitPerformExpression(
        performExpression: CfirPerformExpression,
        data: Nothing?,
    ) {
        visitPerformExpression(performExpression)
    }

    open fun visitPerformExpression(performExpression: CfirPerformExpression) {
        visitElement(performExpression)
    }

    final override fun visitResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: Nothing?,
    ) {
        visitResumeExpression(resumeExpression)
    }

    open fun visitResumeExpression(resumeExpression: CfirResumeExpression) {
        visitElement(resumeExpression)
    }

    final override fun visitReturnExpression(
        returnExpression: CfirReturnExpression,
        data: Nothing?,
    ) {
        visitReturnExpression(returnExpression)
    }

    open fun visitReturnExpression(returnExpression: CfirReturnExpression) {
        visitElement(returnExpression)
    }

    final override fun <E : CfirTargetElement> visitJump(
        jump: CfirJump<E>,
        data: Nothing?,
    ) {
        visitJump(jump)
    }

    open fun <E : CfirTargetElement> visitJump(jump: CfirJump<E>) {
        visitElement(jump)
    }

    final override fun visitLoopJump(
        loopJump: CfirLoopJump,
        data: Nothing?,
    ) {
        visitLoopJump(loopJump)
    }

    open fun visitLoopJump(loopJump: CfirLoopJump) {
        visitElement(loopJump)
    }

    final override fun visitBreakExpression(
        breakExpression: CfirBreakExpression,
        data: Nothing?,
    ) {
        visitBreakExpression(breakExpression)
    }

    open fun visitBreakExpression(breakExpression: CfirBreakExpression) {
        visitElement(breakExpression)
    }

    final override fun visitContinueExpression(
        continueExpression: CfirContinueExpression,
        data: Nothing?,
    ) {
        visitContinueExpression(continueExpression)
    }

    open fun visitContinueExpression(continueExpression: CfirContinueExpression) {
        visitElement(continueExpression)
    }

    final override fun visitAnonymousFunction(
        anonymousFunction: CfirAnonymousFunction,
        data: Nothing?,
    ) {
        visitAnonymousFunction(anonymousFunction)
    }

    open fun visitAnonymousFunction(anonymousFunction: CfirAnonymousFunction) {
        visitElement(anonymousFunction)
    }

    final override fun visitResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: Nothing?,
    ) {
        visitResolvedErrorReference(resolvedErrorReference)
    }

    open fun visitResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference) {
        visitElement(resolvedErrorReference)
    }

    final override fun visitAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: Nothing?,
    ) {
        visitAnonymousFunctionExpression(anonymousFunctionExpression)
    }

    open fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression) {
        visitElement(anonymousFunctionExpression)
    }

    final override fun visitRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: Nothing?,
    ) {
        visitRangeExpression(rangeExpression)
    }

    open fun visitRangeExpression(rangeExpression: CfirRangeExpression) {
        visitElement(rangeExpression)
    }

    final override fun visitArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: Nothing?,
    ) {
        visitArrayLiteral(arrayLiteral)
    }

    open fun visitArrayLiteral(arrayLiteral: CfirArrayLiteral) {
        visitElement(arrayLiteral)
    }

    final override fun visitTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: Nothing?,
    ) {
        visitTupleLiteral(tupleLiteral)
    }

    open fun visitTupleLiteral(tupleLiteral: CfirTupleLiteral) {
        visitElement(tupleLiteral)
    }

    final override fun visitFunctionBodyOwner(
        functionBodyOwner: CfirFunctionBodyOwner,
        data: Nothing?,
    ) {
        visitFunctionBodyOwner(functionBodyOwner)
    }

    open fun visitFunctionBodyOwner(functionBodyOwner: CfirFunctionBodyOwner) {
        visitElement(functionBodyOwner)
    }

    final override fun visitIterationOwner(
        iterationOwner: CfirIterationOwner,
        data: Nothing?,
    ) {
        visitIterationOwner(iterationOwner)
    }

    open fun visitIterationOwner(iterationOwner: CfirIterationOwner) {
        visitElement(iterationOwner)
    }

    final override fun visitTargetElement(
        targetElement: CfirTargetElement,
        data: Nothing?,
    ) {
        visitTargetElement(targetElement)
    }

    open fun visitTargetElement(targetElement: CfirTargetElement) {
        visitElement(targetElement)
    }

    final override fun visitSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: Nothing?,
    ) {
        visitSpawnExpression(spawnExpression)
    }

    open fun visitSpawnExpression(spawnExpression: CfirSpawnExpression) {
        visitElement(spawnExpression)
    }

    final override fun visitSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: Nothing?,
    ) {
        visitSynchronizedExpression(synchronizedExpression)
    }

    open fun visitSynchronizedExpression(synchronizedExpression: CfirSynchronizedExpression) {
        visitElement(synchronizedExpression)
    }

    final override fun visitUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: Nothing?,
    ) {
        visitUnsafeExpression(unsafeExpression)
    }

    open fun visitUnsafeExpression(unsafeExpression: CfirUnsafeExpression) {
        visitElement(unsafeExpression)
    }

    final override fun visitQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: Nothing?,
    ) {
        visitQuoteExpression(quoteExpression)
    }

    open fun visitQuoteExpression(quoteExpression: CfirQuoteExpression) {
        visitElement(quoteExpression)
    }

    final override fun visitSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: Nothing?,
    ) {
        visitSubscriptExpression(subscriptExpression)
    }

    open fun visitSubscriptExpression(subscriptExpression: CfirSubscriptExpression) {
        visitElement(subscriptExpression)
    }

    final override fun visitDiagnosticHolder(
        diagnosticHolder: CfirDiagnosticHolder,
        data: Nothing?,
    ) {
        visitDiagnosticHolder(diagnosticHolder)
    }

    open fun visitDiagnosticHolder(diagnosticHolder: CfirDiagnosticHolder) {
        visitElement(diagnosticHolder)
    }

    final override fun visitErrorExpression(
        errorExpression: CfirErrorExpression,
        data: Nothing?,
    ) {
        visitErrorExpression(errorExpression)
    }

    open fun visitErrorExpression(errorExpression: CfirErrorExpression) {
        visitElement(errorExpression)
    }

    final override fun visitPattern(
        pattern: CfirPattern,
        data: Nothing?,
    ) {
        visitPattern(pattern)
    }

    open fun visitPattern(pattern: CfirPattern) {
        visitElement(pattern)
    }

    final override fun visitConstPattern(
        constPattern: CfirConstPattern,
        data: Nothing?,
    ) {
        visitConstPattern(constPattern)
    }

    open fun visitConstPattern(constPattern: CfirConstPattern) {
        visitElement(constPattern)
    }

    final override fun visitWildcardPattern(
        wildcardPattern: CfirWildcardPattern,
        data: Nothing?,
    ) {
        visitWildcardPattern(wildcardPattern)
    }

    open fun visitWildcardPattern(wildcardPattern: CfirWildcardPattern) {
        visitElement(wildcardPattern)
    }

    final override fun visitBindingPattern(
        bindingPattern: CfirBindingPattern,
        data: Nothing?,
    ) {
        visitBindingPattern(bindingPattern)
    }

    open fun visitBindingPattern(bindingPattern: CfirBindingPattern) {
        visitElement(bindingPattern)
    }

    final override fun visitVarOrEnumPattern(
        varOrEnumPattern: CfirVarOrEnumPattern,
        data: Nothing?,
    ) {
        visitVarOrEnumPattern(varOrEnumPattern)
    }

    open fun visitVarOrEnumPattern(varOrEnumPattern: CfirVarOrEnumPattern) {
        visitElement(varOrEnumPattern)
    }

    final override fun visitTuplePattern(
        tuplePattern: CfirTuplePattern,
        data: Nothing?,
    ) {
        visitTuplePattern(tuplePattern)
    }

    open fun visitTuplePattern(tuplePattern: CfirTuplePattern) {
        visitElement(tuplePattern)
    }

    final override fun visitEnumPattern(
        enumPattern: CfirEnumPattern,
        data: Nothing?,
    ) {
        visitEnumPattern(enumPattern)
    }

    open fun visitEnumPattern(enumPattern: CfirEnumPattern) {
        visitElement(enumPattern)
    }

    final override fun visitTypePattern(
        typePattern: CfirTypePattern,
        data: Nothing?,
    ) {
        visitTypePattern(typePattern)
    }

    open fun visitTypePattern(typePattern: CfirTypePattern) {
        visitElement(typePattern)
    }

    final override fun visitTypeRef(
        typeRef: CfirTypeRef,
        data: Nothing?,
    ) {
        visitTypeRef(typeRef)
    }

    open fun visitTypeRef(typeRef: CfirTypeRef) {
        visitElement(typeRef)
    }

    final override fun visitResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: Nothing?,
    ) {
        visitResolvedTypeRef(resolvedTypeRef)
    }

    open fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
        visitElement(resolvedTypeRef)
    }

    final override fun visitUnresolvedTypeRef(
        unresolvedTypeRef: CfirUnresolvedTypeRef,
        data: Nothing?,
    ) {
        visitUnresolvedTypeRef(unresolvedTypeRef)
    }

    open fun visitUnresolvedTypeRef(unresolvedTypeRef: CfirUnresolvedTypeRef) {
        visitElement(unresolvedTypeRef)
    }

    final override fun visitQualifierPart(
        qualifierPart: CfirQualifierPart,
        data: Nothing?,
    ) {
        visitQualifierPart(qualifierPart)
    }

    open fun visitQualifierPart(qualifierPart: CfirQualifierPart) {
        visitElement(qualifierPart)
    }

    final override fun visitParenthesizedTypeRef(
        parenthesizedTypeRef: CfirParenthesizedTypeRef,
        data: Nothing?,
    ) {
        visitParenthesizedTypeRef(parenthesizedTypeRef)
    }

    open fun visitParenthesizedTypeRef(parenthesizedTypeRef: CfirParenthesizedTypeRef) {
        visitElement(parenthesizedTypeRef)
    }

    final override fun visitUserTypeRef(
        userTypeRef: CfirUserTypeRef,
        data: Nothing?,
    ) {
        visitUserTypeRef(userTypeRef)
    }

    open fun visitUserTypeRef(userTypeRef: CfirUserTypeRef) {
        visitElement(userTypeRef)
    }

    final override fun visitBasicTypeRef(
        basicTypeRef: CfirBasicTypeRef,
        data: Nothing?,
    ) {
        visitBasicTypeRef(basicTypeRef)
    }

    open fun visitBasicTypeRef(basicTypeRef: CfirBasicTypeRef) {
        visitElement(basicTypeRef)
    }

    final override fun visitImplicitTypeRef(
        implicitTypeRef: CfirImplicitTypeRef,
        data: Nothing?,
    ) {
        visitImplicitTypeRef(implicitTypeRef)
    }

    open fun visitImplicitTypeRef(implicitTypeRef: CfirImplicitTypeRef) {
        visitElement(implicitTypeRef)
    }

    final override fun visitFunctionTypeRef(
        functionTypeRef: CfirFunctionTypeRef,
        data: Nothing?,
    ) {
        visitFunctionTypeRef(functionTypeRef)
    }

    open fun visitFunctionTypeRef(functionTypeRef: CfirFunctionTypeRef) {
        visitElement(functionTypeRef)
    }

    final override fun visitOptionTypeRef(
        optionTypeRef: CfirOptionTypeRef,
        data: Nothing?,
    ) {
        visitOptionTypeRef(optionTypeRef)
    }

    open fun visitOptionTypeRef(optionTypeRef: CfirOptionTypeRef) {
        visitElement(optionTypeRef)
    }

    final override fun visitTupleTypeRef(
        tupleTypeRef: CfirTupleTypeRef,
        data: Nothing?,
    ) {
        visitTupleTypeRef(tupleTypeRef)
    }

    open fun visitTupleTypeRef(tupleTypeRef: CfirTupleTypeRef) {
        visitElement(tupleTypeRef)
    }

    final override fun visitVArrayTypeRef(
        vArrayTypeRef: CfirVArrayTypeRef,
        data: Nothing?,
    ) {
        visitVArrayTypeRef(vArrayTypeRef)
    }

    open fun visitVArrayTypeRef(vArrayTypeRef: CfirVArrayTypeRef) {
        visitElement(vArrayTypeRef)
    }

    final override fun visitErrorTypeRef(
        errorTypeRef: CfirErrorTypeRef,
        data: Nothing?,
    ) {
        visitErrorTypeRef(errorTypeRef)
    }

    open fun visitErrorTypeRef(errorTypeRef: CfirErrorTypeRef) {
        visitElement(errorTypeRef)
    }

    final override fun visitReference(
        reference: CfirReference,
        data: Nothing?,
    ) {
        visitReference(reference)
    }

    open fun visitReference(reference: CfirReference) {
        visitElement(reference)
    }

    final override fun visitControlFlowGraphReference(
        controlFlowGraphReference: CfirControlFlowGraphReference,
        data: Nothing?,
    ) {
        visitControlFlowGraphReference(controlFlowGraphReference)
    }

    open fun visitControlFlowGraphReference(controlFlowGraphReference: CfirControlFlowGraphReference) {
        visitElement(controlFlowGraphReference)
    }

    final override fun visitNamedReference(
        namedReference: CfirNamedReference,
        data: Nothing?,
    ) {
        visitNamedReference(namedReference)
    }

    open fun visitNamedReference(namedReference: CfirNamedReference) {
        visitElement(namedReference)
    }

    final override fun visitResolvedNamedReference(
        resolvedNamedReference: CfirResolvedNamedReference,
        data: Nothing?,
    ) {
        visitResolvedNamedReference(resolvedNamedReference)
    }

    open fun visitResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference) {
        visitElement(resolvedNamedReference)
    }

    final override fun visitResolvedBuiltinOperatorReference(
        resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference,
        data: Nothing?,
    ) {
        visitResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference)
    }

    open fun visitResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference) {
        visitElement(resolvedBuiltinOperatorReference)
    }

    final override fun visitErrorReference(
        errorReference: CfirErrorReference,
        data: Nothing?,
    ) {
        visitErrorReference(errorReference)
    }

    open fun visitErrorReference(errorReference: CfirErrorReference) {
        visitElement(errorReference)
    }
}
