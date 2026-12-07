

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
 * Auto-generated by [org.cangnova.cangjie.cfir.tree.generator.printer.TransformerPrinter]
 */
abstract class CfirTransformer<in D> : CfirVisitor<CfirElement, D>() {

    abstract fun <E : CfirElement> transformElement(element: E, data: D): E

    final override fun visitElement(element: CfirElement, data: D): CfirElement {
        return transformElement(element, data)
    }

    open fun transformElementWithResolveState(elementWithResolveState: CfirElementWithResolveState, data: D): CfirElementWithResolveState {
        return transformElement(elementWithResolveState, data)
    }

    final override fun visitElementWithResolveState(elementWithResolveState: CfirElementWithResolveState, data: D): CfirElementWithResolveState {
        return transformElementWithResolveState(elementWithResolveState, data)
    }

    open fun transformAnnotationContainer(annotationContainer: CfirAnnotationContainer, data: D): CfirAnnotationContainer {
        return transformElement(annotationContainer, data)
    }

    final override fun visitAnnotationContainer(annotationContainer: CfirAnnotationContainer, data: D): CfirAnnotationContainer {
        return transformAnnotationContainer(annotationContainer, data)
    }

    open fun transformControlFlowGraphOwner(controlFlowGraphOwner: CfirControlFlowGraphOwner, data: D): CfirControlFlowGraphOwner {
        return transformElement(controlFlowGraphOwner, data)
    }

    final override fun visitControlFlowGraphOwner(controlFlowGraphOwner: CfirControlFlowGraphOwner, data: D): CfirControlFlowGraphOwner {
        return transformControlFlowGraphOwner(controlFlowGraphOwner, data)
    }

    open fun transformWrappedExpression(wrappedExpression: CfirWrappedExpression, data: D): CfirStatement {
        return transformElement(wrappedExpression, data)
    }

    final override fun visitWrappedExpression(wrappedExpression: CfirWrappedExpression, data: D): CfirStatement {
        return transformWrappedExpression(wrappedExpression, data)
    }

    open fun transformOptionalExpression(optionalExpression: CfirOptionalExpression, data: D): CfirStatement {
        return transformElement(optionalExpression, data)
    }

    final override fun visitOptionalExpression(optionalExpression: CfirOptionalExpression, data: D): CfirStatement {
        return transformOptionalExpression(optionalExpression, data)
    }

    open fun transformOptionalChainExpression(optionalChainExpression: CfirOptionalChainExpression, data: D): CfirStatement {
        return transformElement(optionalChainExpression, data)
    }

    final override fun visitOptionalChainExpression(optionalChainExpression: CfirOptionalChainExpression, data: D): CfirStatement {
        return transformOptionalChainExpression(optionalChainExpression, data)
    }

    open fun transformIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression, data: D): CfirStatement {
        return transformElement(ifAvailableExpression, data)
    }

    final override fun visitIfAvailableExpression(ifAvailableExpression: CfirIfAvailableExpression, data: D): CfirStatement {
        return transformIfAvailableExpression(ifAvailableExpression, data)
    }

    open fun transformFeaturesDirective(featuresDirective: CfirFeaturesDirective, data: D): CfirFeaturesDirective {
        return transformElement(featuresDirective, data)
    }

    final override fun visitFeaturesDirective(featuresDirective: CfirFeaturesDirective, data: D): CfirFeaturesDirective {
        return transformFeaturesDirective(featuresDirective, data)
    }

    open fun transformResolvable(resolvable: CfirResolvable, data: D): CfirResolvable {
        return transformElement(resolvable, data)
    }

    final override fun visitResolvable(resolvable: CfirResolvable, data: D): CfirResolvable {
        return transformResolvable(resolvable, data)
    }

    open fun transformPackageDirective(packageDirective: CfirPackageDirective, data: D): CfirPackageDirective {
        return transformElement(packageDirective, data)
    }

    final override fun visitPackageDirective(packageDirective: CfirPackageDirective, data: D): CfirPackageDirective {
        return transformPackageDirective(packageDirective, data)
    }

    open fun transformImport(import: CfirImport, data: D): CfirImport {
        return transformElement(import, data)
    }

    final override fun visitImport(import: CfirImport, data: D): CfirImport {
        return transformImport(import, data)
    }

    open fun transformResolvedImport(resolvedImport: CfirResolvedImport, data: D): CfirImport {
        return transformElement(resolvedImport, data)
    }

    final override fun visitResolvedImport(resolvedImport: CfirResolvedImport, data: D): CfirImport {
        return transformResolvedImport(resolvedImport, data)
    }

    open fun transformAnnotation(annotation: CfirAnnotation, data: D): CfirStatement {
        return transformElement(annotation, data)
    }

    final override fun visitAnnotation(annotation: CfirAnnotation, data: D): CfirStatement {
        return transformAnnotation(annotation, data)
    }

    open fun transformStatement(statement: CfirStatement, data: D): CfirStatement {
        return transformElement(statement, data)
    }

    final override fun visitStatement(statement: CfirStatement, data: D): CfirStatement {
        return transformStatement(statement, data)
    }

    open fun transformTypeParameterRef(typeParameterRef: CfirTypeParameterRef, data: D): CfirTypeParameterRef {
        return transformElement(typeParameterRef, data)
    }

    final override fun visitTypeParameterRef(typeParameterRef: CfirTypeParameterRef, data: D): CfirTypeParameterRef {
        return transformTypeParameterRef(typeParameterRef, data)
    }

    open fun transformDeclaration(declaration: CfirDeclaration, data: D): CfirDeclaration {
        return transformElement(declaration, data)
    }

    final override fun visitDeclaration(declaration: CfirDeclaration, data: D): CfirDeclaration {
        return transformDeclaration(declaration, data)
    }

    open fun transformTypeParameterRefsOwner(typeParameterRefsOwner: CfirTypeParameterRefsOwner, data: D): CfirTypeParameterRefsOwner {
        return transformElement(typeParameterRefsOwner, data)
    }

    final override fun visitTypeParameterRefsOwner(typeParameterRefsOwner: CfirTypeParameterRefsOwner, data: D): CfirTypeParameterRefsOwner {
        return transformTypeParameterRefsOwner(typeParameterRefsOwner, data)
    }

    open fun transformTypeParametersOwner(typeParametersOwner: CfirTypeParametersOwner, data: D): CfirTypeParametersOwner {
        return transformElement(typeParametersOwner, data)
    }

    final override fun visitTypeParametersOwner(typeParametersOwner: CfirTypeParametersOwner, data: D): CfirTypeParametersOwner {
        return transformTypeParametersOwner(typeParametersOwner, data)
    }

    open fun transformMemberDeclaration(memberDeclaration: CfirMemberDeclaration, data: D): CfirMemberDeclaration {
        return transformElement(memberDeclaration, data)
    }

    final override fun visitMemberDeclaration(memberDeclaration: CfirMemberDeclaration, data: D): CfirMemberDeclaration {
        return transformMemberDeclaration(memberDeclaration, data)
    }

    open fun transformCallableDeclaration(callableDeclaration: CfirCallableDeclaration, data: D): CfirCallableDeclaration {
        return transformElement(callableDeclaration, data)
    }

    final override fun visitCallableDeclaration(callableDeclaration: CfirCallableDeclaration, data: D): CfirCallableDeclaration {
        return transformCallableDeclaration(callableDeclaration, data)
    }

    open fun transformClassLikeDeclaration(classLikeDeclaration: CfirClassLikeDeclaration, data: D): CfirClassLikeDeclaration {
        return transformElement(classLikeDeclaration, data)
    }

    final override fun visitClassLikeDeclaration(classLikeDeclaration: CfirClassLikeDeclaration, data: D): CfirClassLikeDeclaration {
        return transformClassLikeDeclaration(classLikeDeclaration, data)
    }

    open fun transformClassDeclaration(classDeclaration: CfirClassDeclaration, data: D): CfirClassDeclaration {
        return transformElement(classDeclaration, data)
    }

    final override fun visitClassDeclaration(classDeclaration: CfirClassDeclaration, data: D): CfirClassDeclaration {
        return transformClassDeclaration(classDeclaration, data)
    }

    open fun transformFile(file: CfirFile, data: D): CfirFile {
        return transformElement(file, data)
    }

    final override fun visitFile(file: CfirFile, data: D): CfirFile {
        return transformFile(file, data)
    }

    open fun transformCodeFragment(codeFragment: CfirCodeFragment, data: D): CfirCodeFragment {
        return transformElement(codeFragment, data)
    }

    final override fun visitCodeFragment(codeFragment: CfirCodeFragment, data: D): CfirCodeFragment {
        return transformCodeFragment(codeFragment, data)
    }

    open fun transformClass(klass: CfirClass, data: D): CfirClass {
        return transformElement(klass, data)
    }

    final override fun visitClass(klass: CfirClass, data: D): CfirClass {
        return transformClass(klass, data)
    }

    open fun transformInterface(`interface`: CfirInterface, data: D): CfirInterface {
        return transformElement(`interface`, data)
    }

    final override fun visitInterface(`interface`: CfirInterface, data: D): CfirInterface {
        return transformInterface(`interface`, data)
    }

    open fun transformStruct(struct: CfirStruct, data: D): CfirStruct {
        return transformElement(struct, data)
    }

    final override fun visitStruct(struct: CfirStruct, data: D): CfirStruct {
        return transformStruct(struct, data)
    }

    open fun transformEnum(enum: CfirEnum, data: D): CfirEnum {
        return transformElement(enum, data)
    }

    final override fun visitEnum(enum: CfirEnum, data: D): CfirEnum {
        return transformEnum(enum, data)
    }

    open fun transformEnumConstructor(enumConstructor: CfirEnumConstructor, data: D): CfirEnumConstructor {
        return transformElement(enumConstructor, data)
    }

    final override fun visitEnumConstructor(enumConstructor: CfirEnumConstructor, data: D): CfirEnumConstructor {
        return transformEnumConstructor(enumConstructor, data)
    }

    open fun transformExtend(extend: CfirExtend, data: D): CfirExtend {
        return transformElement(extend, data)
    }

    final override fun visitExtend(extend: CfirExtend, data: D): CfirExtend {
        return transformExtend(extend, data)
    }

    open fun transformTypeAlias(typeAlias: CfirTypeAlias, data: D): CfirTypeAlias {
        return transformElement(typeAlias, data)
    }

    final override fun visitTypeAlias(typeAlias: CfirTypeAlias, data: D): CfirTypeAlias {
        return transformTypeAlias(typeAlias, data)
    }

    open fun transformFunction(function: CfirFunction, data: D): CfirStatement {
        return transformElement(function, data)
    }

    final override fun visitFunction(function: CfirFunction, data: D): CfirStatement {
        return transformFunction(function, data)
    }

    open fun transformNamedFunction(namedFunction: CfirNamedFunction, data: D): CfirStatement {
        return transformElement(namedFunction, data)
    }

    final override fun visitNamedFunction(namedFunction: CfirNamedFunction, data: D): CfirStatement {
        return transformNamedFunction(namedFunction, data)
    }

    open fun transformMainFunction(mainFunction: CfirMainFunction, data: D): CfirStatement {
        return transformElement(mainFunction, data)
    }

    final override fun visitMainFunction(mainFunction: CfirMainFunction, data: D): CfirStatement {
        return transformMainFunction(mainFunction, data)
    }

    open fun transformMacroDeclaration(macroDeclaration: CfirMacroDeclaration, data: D): CfirStatement {
        return transformElement(macroDeclaration, data)
    }

    final override fun visitMacroDeclaration(macroDeclaration: CfirMacroDeclaration, data: D): CfirStatement {
        return transformMacroDeclaration(macroDeclaration, data)
    }

    open fun transformFinalizer(finalizer: CfirFinalizer, data: D): CfirStatement {
        return transformElement(finalizer, data)
    }

    final override fun visitFinalizer(finalizer: CfirFinalizer, data: D): CfirStatement {
        return transformFinalizer(finalizer, data)
    }

    open fun transformConstructor(constructor: CfirConstructor, data: D): CfirStatement {
        return transformElement(constructor, data)
    }

    final override fun visitConstructor(constructor: CfirConstructor, data: D): CfirStatement {
        return transformConstructor(constructor, data)
    }

    open fun transformInvalidDeclaration(invalidDeclaration: CfirInvalidDeclaration, data: D): CfirInvalidDeclaration {
        return transformElement(invalidDeclaration, data)
    }

    final override fun visitInvalidDeclaration(invalidDeclaration: CfirInvalidDeclaration, data: D): CfirInvalidDeclaration {
        return transformInvalidDeclaration(invalidDeclaration, data)
    }

    open fun transformMacroExpansionDeclaration(macroExpansionDeclaration: CfirMacroExpansionDeclaration, data: D): CfirMacroExpansionDeclaration {
        return transformElement(macroExpansionDeclaration, data)
    }

    final override fun visitMacroExpansionDeclaration(macroExpansionDeclaration: CfirMacroExpansionDeclaration, data: D): CfirMacroExpansionDeclaration {
        return transformMacroExpansionDeclaration(macroExpansionDeclaration, data)
    }

    open fun transformProperty(property: CfirProperty, data: D): CfirProperty {
        return transformElement(property, data)
    }

    final override fun visitProperty(property: CfirProperty, data: D): CfirProperty {
        return transformProperty(property, data)
    }

    open fun transformPropertyAccessor(propertyAccessor: CfirPropertyAccessor, data: D): CfirStatement {
        return transformElement(propertyAccessor, data)
    }

    final override fun visitPropertyAccessor(propertyAccessor: CfirPropertyAccessor, data: D): CfirStatement {
        return transformPropertyAccessor(propertyAccessor, data)
    }

    open fun transformVariable(variable: CfirVariable, data: D): CfirStatement {
        return transformElement(variable, data)
    }

    final override fun visitVariable(variable: CfirVariable, data: D): CfirStatement {
        return transformVariable(variable, data)
    }

    open fun transformFieldVariable(fieldVariable: CfirFieldVariable, data: D): CfirStatement {
        return transformElement(fieldVariable, data)
    }

    final override fun visitFieldVariable(fieldVariable: CfirFieldVariable, data: D): CfirStatement {
        return transformFieldVariable(fieldVariable, data)
    }

    open fun transformResourceVariable(resourceVariable: CfirResourceVariable, data: D): CfirStatement {
        return transformElement(resourceVariable, data)
    }

    final override fun visitResourceVariable(resourceVariable: CfirResourceVariable, data: D): CfirStatement {
        return transformResourceVariable(resourceVariable, data)
    }

    open fun transformPatternVariable(patternVariable: CfirPatternVariable, data: D): CfirStatement {
        return transformElement(patternVariable, data)
    }

    final override fun visitPatternVariable(patternVariable: CfirPatternVariable, data: D): CfirStatement {
        return transformPatternVariable(patternVariable, data)
    }

    open fun transformPatternBindingVariable(patternBindingVariable: CfirPatternBindingVariable, data: D): CfirStatement {
        return transformElement(patternBindingVariable, data)
    }

    final override fun visitPatternBindingVariable(patternBindingVariable: CfirPatternBindingVariable, data: D): CfirStatement {
        return transformPatternBindingVariable(patternBindingVariable, data)
    }

    open fun transformValueParameter(valueParameter: CfirValueParameter, data: D): CfirStatement {
        return transformElement(valueParameter, data)
    }

    final override fun visitValueParameter(valueParameter: CfirValueParameter, data: D): CfirStatement {
        return transformValueParameter(valueParameter, data)
    }

    open fun transformTypeParameter(typeParameter: CfirTypeParameter, data: D): CfirTypeParameterRef {
        return transformElement(typeParameter, data)
    }

    final override fun visitTypeParameter(typeParameter: CfirTypeParameter, data: D): CfirTypeParameterRef {
        return transformTypeParameter(typeParameter, data)
    }

    open fun transformConstructedClassTypeParameterRef(constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef, data: D): CfirTypeParameterRef {
        return transformElement(constructedClassTypeParameterRef, data)
    }

    final override fun visitConstructedClassTypeParameterRef(constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef, data: D): CfirTypeParameterRef {
        return transformConstructedClassTypeParameterRef(constructedClassTypeParameterRef, data)
    }

    open fun transformDeclarationStatus(declarationStatus: CfirDeclarationStatus, data: D): CfirDeclarationStatus {
        return transformElement(declarationStatus, data)
    }

    final override fun visitDeclarationStatus(declarationStatus: CfirDeclarationStatus, data: D): CfirDeclarationStatus {
        return transformDeclarationStatus(declarationStatus, data)
    }

    open fun transformExpression(expression: CfirExpression, data: D): CfirStatement {
        return transformElement(expression, data)
    }

    final override fun visitExpression(expression: CfirExpression, data: D): CfirStatement {
        return transformExpression(expression, data)
    }

    open fun transformNativeMatchExpression(nativeMatchExpression: CfirNativeMatchExpression, data: D): CfirStatement {
        return transformElement(nativeMatchExpression, data)
    }

    final override fun visitNativeMatchExpression(nativeMatchExpression: CfirNativeMatchExpression, data: D): CfirStatement {
        return transformNativeMatchExpression(nativeMatchExpression, data)
    }

    open fun transformNativeMatchCase(nativeMatchCase: CfirNativeMatchCase, data: D): CfirStatement {
        return transformElement(nativeMatchCase, data)
    }

    final override fun visitNativeMatchCase(nativeMatchCase: CfirNativeMatchCase, data: D): CfirStatement {
        return transformNativeMatchCase(nativeMatchCase, data)
    }

    open fun transformNativeConditionMatchExpression(nativeConditionMatchExpression: CfirNativeConditionMatchExpression, data: D): CfirStatement {
        return transformElement(nativeConditionMatchExpression, data)
    }

    final override fun visitNativeConditionMatchExpression(nativeConditionMatchExpression: CfirNativeConditionMatchExpression, data: D): CfirStatement {
        return transformNativeConditionMatchExpression(nativeConditionMatchExpression, data)
    }

    open fun transformNativeConditionMatchCase(nativeConditionMatchCase: CfirNativeConditionMatchCase, data: D): CfirStatement {
        return transformElement(nativeConditionMatchCase, data)
    }

    final override fun visitNativeConditionMatchCase(nativeConditionMatchCase: CfirNativeConditionMatchCase, data: D): CfirStatement {
        return transformNativeConditionMatchCase(nativeConditionMatchCase, data)
    }

    open fun transformLetPatternDestructorExpression(letPatternDestructorExpression: CfirLetPatternDestructorExpression, data: D): CfirStatement {
        return transformElement(letPatternDestructorExpression, data)
    }

    final override fun visitLetPatternDestructorExpression(letPatternDestructorExpression: CfirLetPatternDestructorExpression, data: D): CfirStatement {
        return transformLetPatternDestructorExpression(letPatternDestructorExpression, data)
    }

    open fun transformNativeCatch(nativeCatch: CfirNativeCatch, data: D): CfirNativeCatch {
        return transformElement(nativeCatch, data)
    }

    final override fun visitNativeCatch(nativeCatch: CfirNativeCatch, data: D): CfirNativeCatch {
        return transformNativeCatch(nativeCatch, data)
    }

    open fun transformNativeTryExpression(nativeTryExpression: CfirNativeTryExpression, data: D): CfirStatement {
        return transformElement(nativeTryExpression, data)
    }

    final override fun visitNativeTryExpression(nativeTryExpression: CfirNativeTryExpression, data: D): CfirStatement {
        return transformNativeTryExpression(nativeTryExpression, data)
    }

    open fun transformPrimitiveTypeExpression(primitiveTypeExpression: CfirPrimitiveTypeExpression, data: D): CfirStatement {
        return transformElement(primitiveTypeExpression, data)
    }

    final override fun visitPrimitiveTypeExpression(primitiveTypeExpression: CfirPrimitiveTypeExpression, data: D): CfirStatement {
        return transformPrimitiveTypeExpression(primitiveTypeExpression, data)
    }

    open fun transformWildcardExpression(wildcardExpression: CfirWildcardExpression, data: D): CfirStatement {
        return transformElement(wildcardExpression, data)
    }

    final override fun visitWildcardExpression(wildcardExpression: CfirWildcardExpression, data: D): CfirStatement {
        return transformWildcardExpression(wildcardExpression, data)
    }

    open fun transformFunctionArgument(functionArgument: CfirFunctionArgument, data: D): CfirStatement {
        return transformElement(functionArgument, data)
    }

    final override fun visitFunctionArgument(functionArgument: CfirFunctionArgument, data: D): CfirStatement {
        return transformFunctionArgument(functionArgument, data)
    }

    open fun transformCallExpression(callExpression: CfirCallExpression, data: D): CfirStatement {
        return transformElement(callExpression, data)
    }

    final override fun visitCallExpression(callExpression: CfirCallExpression, data: D): CfirStatement {
        return transformCallExpression(callExpression, data)
    }

    open fun transformUnaryExpression(unaryExpression: CfirUnaryExpression, data: D): CfirStatement {
        return transformElement(unaryExpression, data)
    }

    final override fun visitUnaryExpression(unaryExpression: CfirUnaryExpression, data: D): CfirStatement {
        return transformUnaryExpression(unaryExpression, data)
    }

    open fun transformBinaryExpression(binaryExpression: CfirBinaryExpression, data: D): CfirStatement {
        return transformElement(binaryExpression, data)
    }

    final override fun visitBinaryExpression(binaryExpression: CfirBinaryExpression, data: D): CfirStatement {
        return transformBinaryExpression(binaryExpression, data)
    }

    open fun transformArrayCreationExpression(arrayCreationExpression: CfirArrayCreationExpression, data: D): CfirStatement {
        return transformElement(arrayCreationExpression, data)
    }

    final override fun visitArrayCreationExpression(arrayCreationExpression: CfirArrayCreationExpression, data: D): CfirStatement {
        return transformArrayCreationExpression(arrayCreationExpression, data)
    }

    open fun transformPointerExpression(pointerExpression: CfirPointerExpression, data: D): CfirStatement {
        return transformElement(pointerExpression, data)
    }

    final override fun visitPointerExpression(pointerExpression: CfirPointerExpression, data: D): CfirStatement {
        return transformPointerExpression(pointerExpression, data)
    }

    open fun transformResolvedSpawnExpression(resolvedSpawnExpression: CfirResolvedSpawnExpression, data: D): CfirStatement {
        return transformElement(resolvedSpawnExpression, data)
    }

    final override fun visitResolvedSpawnExpression(resolvedSpawnExpression: CfirResolvedSpawnExpression, data: D): CfirStatement {
        return transformResolvedSpawnExpression(resolvedSpawnExpression, data)
    }

    open fun transformBlock(block: CfirBlock, data: D): CfirStatement {
        return transformElement(block, data)
    }

    final override fun visitBlock(block: CfirBlock, data: D): CfirStatement {
        return transformBlock(block, data)
    }

    open fun transformLazyBlock(lazyBlock: CfirLazyBlock, data: D): CfirStatement {
        return transformElement(lazyBlock, data)
    }

    final override fun visitLazyBlock(lazyBlock: CfirLazyBlock, data: D): CfirStatement {
        return transformLazyBlock(lazyBlock, data)
    }

    open fun transformLazyExpression(lazyExpression: CfirLazyExpression, data: D): CfirStatement {
        return transformElement(lazyExpression, data)
    }

    final override fun visitLazyExpression(lazyExpression: CfirLazyExpression, data: D): CfirStatement {
        return transformLazyExpression(lazyExpression, data)
    }

    open fun transformLiteralExpression(literalExpression: CfirLiteralExpression, data: D): CfirStatement {
        return transformElement(literalExpression, data)
    }

    final override fun visitLiteralExpression(literalExpression: CfirLiteralExpression, data: D): CfirStatement {
        return transformLiteralExpression(literalExpression, data)
    }

    open fun transformStringInterpolation(stringInterpolation: CfirStringInterpolation, data: D): CfirStatement {
        return transformElement(stringInterpolation, data)
    }

    final override fun visitStringInterpolation(stringInterpolation: CfirStringInterpolation, data: D): CfirStatement {
        return transformStringInterpolation(stringInterpolation, data)
    }

    open fun transformNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase, data: D): CfirReference {
        return transformElement(namedReferenceWithCandidateBase, data)
    }

    final override fun visitNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase, data: D): CfirReference {
        return transformNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase, data)
    }

    open fun transformErrorPrimaryConstructor(errorPrimaryConstructor: CfirErrorPrimaryConstructor, data: D): CfirStatement {
        return transformElement(errorPrimaryConstructor, data)
    }

    final override fun visitErrorPrimaryConstructor(errorPrimaryConstructor: CfirErrorPrimaryConstructor, data: D): CfirStatement {
        return transformErrorPrimaryConstructor(errorPrimaryConstructor, data)
    }

    open fun transformFunctionCall(functionCall: CfirFunctionCall, data: D): CfirStatement {
        return transformElement(functionCall, data)
    }

    final override fun visitFunctionCall(functionCall: CfirFunctionCall, data: D): CfirStatement {
        return transformFunctionCall(functionCall, data)
    }

    open fun transformIncrementDecrementExpression(incrementDecrementExpression: CfirIncrementDecrementExpression, data: D): CfirStatement {
        return transformElement(incrementDecrementExpression, data)
    }

    final override fun visitIncrementDecrementExpression(incrementDecrementExpression: CfirIncrementDecrementExpression, data: D): CfirStatement {
        return transformIncrementDecrementExpression(incrementDecrementExpression, data)
    }

    open fun transformErrorNamedReference(errorNamedReference: CfirErrorNamedReference, data: D): CfirReference {
        return transformElement(errorNamedReference, data)
    }

    final override fun visitErrorNamedReference(errorNamedReference: CfirErrorNamedReference, data: D): CfirReference {
        return transformErrorNamedReference(errorNamedReference, data)
    }

    open fun transformArgumentList(argumentList: CfirArgumentList, data: D): CfirArgumentList {
        return transformElement(argumentList, data)
    }

    final override fun visitArgumentList(argumentList: CfirArgumentList, data: D): CfirArgumentList {
        return transformArgumentList(argumentList, data)
    }

    open fun transformInoutArgumentExpression(inoutArgumentExpression: CfirInoutArgumentExpression, data: D): CfirStatement {
        return transformElement(inoutArgumentExpression, data)
    }

    final override fun visitInoutArgumentExpression(inoutArgumentExpression: CfirInoutArgumentExpression, data: D): CfirStatement {
        return transformInoutArgumentExpression(inoutArgumentExpression, data)
    }

    open fun transformNamedArgumentExpression(namedArgumentExpression: CfirNamedArgumentExpression, data: D): CfirStatement {
        return transformElement(namedArgumentExpression, data)
    }

    final override fun visitNamedArgumentExpression(namedArgumentExpression: CfirNamedArgumentExpression, data: D): CfirStatement {
        return transformNamedArgumentExpression(namedArgumentExpression, data)
    }

    open fun transformCall(call: CfirCall, data: D): CfirStatement {
        return transformElement(call, data)
    }

    final override fun visitCall(call: CfirCall, data: D): CfirStatement {
        return transformCall(call, data)
    }

    open fun transformAnnotationArgumentMapping(annotationArgumentMapping: CfirAnnotationArgumentMapping, data: D): CfirAnnotationArgumentMapping {
        return transformElement(annotationArgumentMapping, data)
    }

    final override fun visitAnnotationArgumentMapping(annotationArgumentMapping: CfirAnnotationArgumentMapping, data: D): CfirAnnotationArgumentMapping {
        return transformAnnotationArgumentMapping(annotationArgumentMapping, data)
    }

    open fun transformAnnotationCall(annotationCall: CfirAnnotationCall, data: D): CfirStatement {
        return transformElement(annotationCall, data)
    }

    final override fun visitAnnotationCall(annotationCall: CfirAnnotationCall, data: D): CfirStatement {
        return transformAnnotationCall(annotationCall, data)
    }

    open fun transformSuperReference(superReference: CfirSuperReference, data: D): CfirReference {
        return transformElement(superReference, data)
    }

    final override fun visitSuperReference(superReference: CfirSuperReference, data: D): CfirReference {
        return transformSuperReference(superReference, data)
    }

    open fun transformThisReference(thisReference: CfirThisReference, data: D): CfirReference {
        return transformElement(thisReference, data)
    }

    final override fun visitThisReference(thisReference: CfirThisReference, data: D): CfirReference {
        return transformThisReference(thisReference, data)
    }

    open fun transformResolvedQualifier(resolvedQualifier: CfirResolvedQualifier, data: D): CfirStatement {
        return transformElement(resolvedQualifier, data)
    }

    final override fun visitResolvedQualifier(resolvedQualifier: CfirResolvedQualifier, data: D): CfirStatement {
        return transformResolvedQualifier(resolvedQualifier, data)
    }

    open fun transformErrorResolvedQualifier(errorResolvedQualifier: CfirErrorResolvedQualifier, data: D): CfirStatement {
        return transformElement(errorResolvedQualifier, data)
    }

    final override fun visitErrorResolvedQualifier(errorResolvedQualifier: CfirErrorResolvedQualifier, data: D): CfirStatement {
        return transformErrorResolvedQualifier(errorResolvedQualifier, data)
    }

    open fun transformNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression, data: D): CfirStatement {
        return transformElement(namedAccessExpression, data)
    }

    final override fun visitNamedAccessExpression(namedAccessExpression: CfirNamedAccessExpression, data: D): CfirStatement {
        return transformNamedAccessExpression(namedAccessExpression, data)
    }

    open fun transformQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression, data: D): CfirStatement {
        return transformElement(qualifiedAccessExpression, data)
    }

    final override fun visitQualifiedAccessExpression(qualifiedAccessExpression: CfirQualifiedAccessExpression, data: D): CfirStatement {
        return transformQualifiedAccessExpression(qualifiedAccessExpression, data)
    }

    open fun transformSuperReceiverExpression(superReceiverExpression: CfirSuperReceiverExpression, data: D): CfirStatement {
        return transformElement(superReceiverExpression, data)
    }

    final override fun visitSuperReceiverExpression(superReceiverExpression: CfirSuperReceiverExpression, data: D): CfirStatement {
        return transformSuperReceiverExpression(superReceiverExpression, data)
    }

    open fun transformErrorFunction(errorFunction: CfirErrorFunction, data: D): CfirStatement {
        return transformElement(errorFunction, data)
    }

    final override fun visitErrorFunction(errorFunction: CfirErrorFunction, data: D): CfirStatement {
        return transformErrorFunction(errorFunction, data)
    }

    open fun transformErrorNamedValue(errorNamedValue: CfirErrorNamedValue, data: D): CfirErrorNamedValue {
        return transformElement(errorNamedValue, data)
    }

    final override fun visitErrorNamedValue(errorNamedValue: CfirErrorNamedValue, data: D): CfirErrorNamedValue {
        return transformErrorNamedValue(errorNamedValue, data)
    }

    open fun transformAssignment(assignment: CfirAssignment, data: D): CfirStatement {
        return transformElement(assignment, data)
    }

    final override fun visitAssignment(assignment: CfirAssignment, data: D): CfirStatement {
        return transformAssignment(assignment, data)
    }

    open fun transformAugmentedAssignment(augmentedAssignment: CfirAugmentedAssignment, data: D): CfirStatement {
        return transformElement(augmentedAssignment, data)
    }

    final override fun visitAugmentedAssignment(augmentedAssignment: CfirAugmentedAssignment, data: D): CfirStatement {
        return transformAugmentedAssignment(augmentedAssignment, data)
    }

    open fun transformBinaryOp(binaryOp: CfirBinaryOp, data: D): CfirStatement {
        return transformElement(binaryOp, data)
    }

    final override fun visitBinaryOp(binaryOp: CfirBinaryOp, data: D): CfirStatement {
        return transformBinaryOp(binaryOp, data)
    }

    open fun transformComparisonExpression(comparisonExpression: CfirComparisonExpression, data: D): CfirStatement {
        return transformElement(comparisonExpression, data)
    }

    final override fun visitComparisonExpression(comparisonExpression: CfirComparisonExpression, data: D): CfirStatement {
        return transformComparisonExpression(comparisonExpression, data)
    }

    open fun transformTypeOperator(typeOperator: CfirTypeOperator, data: D): CfirStatement {
        return transformElement(typeOperator, data)
    }

    final override fun visitTypeOperator(typeOperator: CfirTypeOperator, data: D): CfirStatement {
        return transformTypeOperator(typeOperator, data)
    }

    open fun transformTypeConversion(typeConversion: CfirTypeConversion, data: D): CfirStatement {
        return transformElement(typeConversion, data)
    }

    final override fun visitTypeConversion(typeConversion: CfirTypeConversion, data: D): CfirStatement {
        return transformTypeConversion(typeConversion, data)
    }

    open fun transformLetPatternExpression(letPatternExpression: CfirLetPatternExpression, data: D): CfirStatement {
        return transformElement(letPatternExpression, data)
    }

    final override fun visitLetPatternExpression(letPatternExpression: CfirLetPatternExpression, data: D): CfirStatement {
        return transformLetPatternExpression(letPatternExpression, data)
    }

    open fun transformIfExpression(ifExpression: CfirIfExpression, data: D): CfirStatement {
        return transformElement(ifExpression, data)
    }

    final override fun visitIfExpression(ifExpression: CfirIfExpression, data: D): CfirStatement {
        return transformIfExpression(ifExpression, data)
    }

    open fun transformMatchExpression(matchExpression: CfirMatchExpression, data: D): CfirStatement {
        return transformElement(matchExpression, data)
    }

    final override fun visitMatchExpression(matchExpression: CfirMatchExpression, data: D): CfirStatement {
        return transformMatchExpression(matchExpression, data)
    }

    open fun transformOrPattern(orPattern: CfirOrPattern, data: D): CfirPattern {
        return transformElement(orPattern, data)
    }

    final override fun visitOrPattern(orPattern: CfirOrPattern, data: D): CfirPattern {
        return transformOrPattern(orPattern, data)
    }

    open fun transformExpressionPattern(expressionPattern: CfirExpressionPattern, data: D): CfirPattern {
        return transformElement(expressionPattern, data)
    }

    final override fun visitExpressionPattern(expressionPattern: CfirExpressionPattern, data: D): CfirPattern {
        return transformExpressionPattern(expressionPattern, data)
    }

    open fun transformMatchBranch(matchBranch: CfirMatchBranch, data: D): CfirStatement {
        return transformElement(matchBranch, data)
    }

    final override fun visitMatchBranch(matchBranch: CfirMatchBranch, data: D): CfirStatement {
        return transformMatchBranch(matchBranch, data)
    }

    open fun transformCatchPattern(catchPattern: CfirCatchPattern, data: D): CfirPattern {
        return transformElement(catchPattern, data)
    }

    final override fun visitCatchPattern(catchPattern: CfirCatchPattern, data: D): CfirPattern {
        return transformCatchPattern(catchPattern, data)
    }

    open fun transformCatch(catch: CfirCatch, data: D): CfirStatement {
        return transformElement(catch, data)
    }

    final override fun visitCatch(catch: CfirCatch, data: D): CfirStatement {
        return transformCatch(catch, data)
    }

    open fun transformCommandTypePattern(commandTypePattern: CfirCommandTypePattern, data: D): CfirPattern {
        return transformElement(commandTypePattern, data)
    }

    final override fun visitCommandTypePattern(commandTypePattern: CfirCommandTypePattern, data: D): CfirPattern {
        return transformCommandTypePattern(commandTypePattern, data)
    }

    open fun transformHandleClause(handleClause: CfirHandleClause, data: D): CfirStatement {
        return transformElement(handleClause, data)
    }

    final override fun visitHandleClause(handleClause: CfirHandleClause, data: D): CfirStatement {
        return transformHandleClause(handleClause, data)
    }

    open fun transformLoopExpression(loopExpression: CfirLoopExpression, data: D): CfirStatement {
        return transformElement(loopExpression, data)
    }

    final override fun visitLoopExpression(loopExpression: CfirLoopExpression, data: D): CfirStatement {
        return transformLoopExpression(loopExpression, data)
    }

    open fun transformForInExpression(forInExpression: CfirForInExpression, data: D): CfirStatement {
        return transformElement(forInExpression, data)
    }

    final override fun visitForInExpression(forInExpression: CfirForInExpression, data: D): CfirStatement {
        return transformForInExpression(forInExpression, data)
    }

    open fun transformTryExpression(tryExpression: CfirTryExpression, data: D): CfirStatement {
        return transformElement(tryExpression, data)
    }

    final override fun visitTryExpression(tryExpression: CfirTryExpression, data: D): CfirStatement {
        return transformTryExpression(tryExpression, data)
    }

    open fun transformThrowExpression(throwExpression: CfirThrowExpression, data: D): CfirStatement {
        return transformElement(throwExpression, data)
    }

    final override fun visitThrowExpression(throwExpression: CfirThrowExpression, data: D): CfirStatement {
        return transformThrowExpression(throwExpression, data)
    }

    open fun transformResolvedDeclarationStatus(resolvedDeclarationStatus: CfirResolvedDeclarationStatus, data: D): CfirDeclarationStatus {
        return transformElement(resolvedDeclarationStatus, data)
    }

    final override fun visitResolvedDeclarationStatus(resolvedDeclarationStatus: CfirResolvedDeclarationStatus, data: D): CfirDeclarationStatus {
        return transformResolvedDeclarationStatus(resolvedDeclarationStatus, data)
    }

    open fun transformPerformExpression(performExpression: CfirPerformExpression, data: D): CfirStatement {
        return transformElement(performExpression, data)
    }

    final override fun visitPerformExpression(performExpression: CfirPerformExpression, data: D): CfirStatement {
        return transformPerformExpression(performExpression, data)
    }

    open fun transformResumeExpression(resumeExpression: CfirResumeExpression, data: D): CfirStatement {
        return transformElement(resumeExpression, data)
    }

    final override fun visitResumeExpression(resumeExpression: CfirResumeExpression, data: D): CfirStatement {
        return transformResumeExpression(resumeExpression, data)
    }

    open fun transformReturnExpression(returnExpression: CfirReturnExpression, data: D): CfirStatement {
        return transformElement(returnExpression, data)
    }

    final override fun visitReturnExpression(returnExpression: CfirReturnExpression, data: D): CfirStatement {
        return transformReturnExpression(returnExpression, data)
    }

    open fun <E : CfirTargetElement> transformJump(jump: CfirJump<E>, data: D): CfirStatement {
        return transformElement(jump, data)
    }

    final override fun <E : CfirTargetElement> visitJump(jump: CfirJump<E>, data: D): CfirStatement {
        return transformJump(jump, data)
    }

    open fun transformLoopJump(loopJump: CfirLoopJump, data: D): CfirStatement {
        return transformElement(loopJump, data)
    }

    final override fun visitLoopJump(loopJump: CfirLoopJump, data: D): CfirStatement {
        return transformLoopJump(loopJump, data)
    }

    open fun transformBreakExpression(breakExpression: CfirBreakExpression, data: D): CfirStatement {
        return transformElement(breakExpression, data)
    }

    final override fun visitBreakExpression(breakExpression: CfirBreakExpression, data: D): CfirStatement {
        return transformBreakExpression(breakExpression, data)
    }

    open fun transformContinueExpression(continueExpression: CfirContinueExpression, data: D): CfirStatement {
        return transformElement(continueExpression, data)
    }

    final override fun visitContinueExpression(continueExpression: CfirContinueExpression, data: D): CfirStatement {
        return transformContinueExpression(continueExpression, data)
    }

    open fun transformAnonymousFunction(anonymousFunction: CfirAnonymousFunction, data: D): CfirStatement {
        return transformElement(anonymousFunction, data)
    }

    final override fun visitAnonymousFunction(anonymousFunction: CfirAnonymousFunction, data: D): CfirStatement {
        return transformAnonymousFunction(anonymousFunction, data)
    }

    open fun transformResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference, data: D): CfirReference {
        return transformElement(resolvedErrorReference, data)
    }

    final override fun visitResolvedErrorReference(resolvedErrorReference: CfirResolvedErrorReference, data: D): CfirReference {
        return transformResolvedErrorReference(resolvedErrorReference, data)
    }

    open fun transformAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression, data: D): CfirStatement {
        return transformElement(anonymousFunctionExpression, data)
    }

    final override fun visitAnonymousFunctionExpression(anonymousFunctionExpression: CfirAnonymousFunctionExpression, data: D): CfirStatement {
        return transformAnonymousFunctionExpression(anonymousFunctionExpression, data)
    }

    open fun transformRangeExpression(rangeExpression: CfirRangeExpression, data: D): CfirStatement {
        return transformElement(rangeExpression, data)
    }

    final override fun visitRangeExpression(rangeExpression: CfirRangeExpression, data: D): CfirStatement {
        return transformRangeExpression(rangeExpression, data)
    }

    open fun transformArrayLiteral(arrayLiteral: CfirArrayLiteral, data: D): CfirStatement {
        return transformElement(arrayLiteral, data)
    }

    final override fun visitArrayLiteral(arrayLiteral: CfirArrayLiteral, data: D): CfirStatement {
        return transformArrayLiteral(arrayLiteral, data)
    }

    open fun transformTupleLiteral(tupleLiteral: CfirTupleLiteral, data: D): CfirStatement {
        return transformElement(tupleLiteral, data)
    }

    final override fun visitTupleLiteral(tupleLiteral: CfirTupleLiteral, data: D): CfirStatement {
        return transformTupleLiteral(tupleLiteral, data)
    }

    open fun transformFunctionBodyOwner(functionBodyOwner: CfirFunctionBodyOwner, data: D): CfirFunctionBodyOwner {
        return transformElement(functionBodyOwner, data)
    }

    final override fun visitFunctionBodyOwner(functionBodyOwner: CfirFunctionBodyOwner, data: D): CfirFunctionBodyOwner {
        return transformFunctionBodyOwner(functionBodyOwner, data)
    }

    open fun transformIterationOwner(iterationOwner: CfirIterationOwner, data: D): CfirIterationOwner {
        return transformElement(iterationOwner, data)
    }

    final override fun visitIterationOwner(iterationOwner: CfirIterationOwner, data: D): CfirIterationOwner {
        return transformIterationOwner(iterationOwner, data)
    }

    open fun transformTargetElement(targetElement: CfirTargetElement, data: D): CfirTargetElement {
        return transformElement(targetElement, data)
    }

    final override fun visitTargetElement(targetElement: CfirTargetElement, data: D): CfirTargetElement {
        return transformTargetElement(targetElement, data)
    }

    open fun transformSpawnExpression(spawnExpression: CfirSpawnExpression, data: D): CfirStatement {
        return transformElement(spawnExpression, data)
    }

    final override fun visitSpawnExpression(spawnExpression: CfirSpawnExpression, data: D): CfirStatement {
        return transformSpawnExpression(spawnExpression, data)
    }

    open fun transformSynchronizedExpression(synchronizedExpression: CfirSynchronizedExpression, data: D): CfirStatement {
        return transformElement(synchronizedExpression, data)
    }

    final override fun visitSynchronizedExpression(synchronizedExpression: CfirSynchronizedExpression, data: D): CfirStatement {
        return transformSynchronizedExpression(synchronizedExpression, data)
    }

    open fun transformUnsafeExpression(unsafeExpression: CfirUnsafeExpression, data: D): CfirStatement {
        return transformElement(unsafeExpression, data)
    }

    final override fun visitUnsafeExpression(unsafeExpression: CfirUnsafeExpression, data: D): CfirStatement {
        return transformUnsafeExpression(unsafeExpression, data)
    }

    open fun transformQuoteExpression(quoteExpression: CfirQuoteExpression, data: D): CfirStatement {
        return transformElement(quoteExpression, data)
    }

    final override fun visitQuoteExpression(quoteExpression: CfirQuoteExpression, data: D): CfirStatement {
        return transformQuoteExpression(quoteExpression, data)
    }

    open fun transformSubscriptExpression(subscriptExpression: CfirSubscriptExpression, data: D): CfirStatement {
        return transformElement(subscriptExpression, data)
    }

    final override fun visitSubscriptExpression(subscriptExpression: CfirSubscriptExpression, data: D): CfirStatement {
        return transformSubscriptExpression(subscriptExpression, data)
    }

    open fun transformDiagnosticHolder(diagnosticHolder: CfirDiagnosticHolder, data: D): CfirDiagnosticHolder {
        return transformElement(diagnosticHolder, data)
    }

    final override fun visitDiagnosticHolder(diagnosticHolder: CfirDiagnosticHolder, data: D): CfirDiagnosticHolder {
        return transformDiagnosticHolder(diagnosticHolder, data)
    }

    open fun transformErrorExpression(errorExpression: CfirErrorExpression, data: D): CfirStatement {
        return transformElement(errorExpression, data)
    }

    final override fun visitErrorExpression(errorExpression: CfirErrorExpression, data: D): CfirStatement {
        return transformErrorExpression(errorExpression, data)
    }

    open fun transformPattern(pattern: CfirPattern, data: D): CfirPattern {
        return transformElement(pattern, data)
    }

    final override fun visitPattern(pattern: CfirPattern, data: D): CfirPattern {
        return transformPattern(pattern, data)
    }

    open fun transformConstPattern(constPattern: CfirConstPattern, data: D): CfirPattern {
        return transformElement(constPattern, data)
    }

    final override fun visitConstPattern(constPattern: CfirConstPattern, data: D): CfirPattern {
        return transformConstPattern(constPattern, data)
    }

    open fun transformWildcardPattern(wildcardPattern: CfirWildcardPattern, data: D): CfirPattern {
        return transformElement(wildcardPattern, data)
    }

    final override fun visitWildcardPattern(wildcardPattern: CfirWildcardPattern, data: D): CfirPattern {
        return transformWildcardPattern(wildcardPattern, data)
    }

    open fun transformBindingPattern(bindingPattern: CfirBindingPattern, data: D): CfirPattern {
        return transformElement(bindingPattern, data)
    }

    final override fun visitBindingPattern(bindingPattern: CfirBindingPattern, data: D): CfirPattern {
        return transformBindingPattern(bindingPattern, data)
    }

    open fun transformVarOrEnumPattern(varOrEnumPattern: CfirVarOrEnumPattern, data: D): CfirPattern {
        return transformElement(varOrEnumPattern, data)
    }

    final override fun visitVarOrEnumPattern(varOrEnumPattern: CfirVarOrEnumPattern, data: D): CfirPattern {
        return transformVarOrEnumPattern(varOrEnumPattern, data)
    }

    open fun transformTuplePattern(tuplePattern: CfirTuplePattern, data: D): CfirPattern {
        return transformElement(tuplePattern, data)
    }

    final override fun visitTuplePattern(tuplePattern: CfirTuplePattern, data: D): CfirPattern {
        return transformTuplePattern(tuplePattern, data)
    }

    open fun transformEnumPattern(enumPattern: CfirEnumPattern, data: D): CfirPattern {
        return transformElement(enumPattern, data)
    }

    final override fun visitEnumPattern(enumPattern: CfirEnumPattern, data: D): CfirPattern {
        return transformEnumPattern(enumPattern, data)
    }

    open fun transformTypePattern(typePattern: CfirTypePattern, data: D): CfirPattern {
        return transformElement(typePattern, data)
    }

    final override fun visitTypePattern(typePattern: CfirTypePattern, data: D): CfirPattern {
        return transformTypePattern(typePattern, data)
    }

    open fun transformTypeRef(typeRef: CfirTypeRef, data: D): CfirTypeRef {
        return transformElement(typeRef, data)
    }

    final override fun visitTypeRef(typeRef: CfirTypeRef, data: D): CfirTypeRef {
        return transformTypeRef(typeRef, data)
    }

    open fun transformResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef, data: D): CfirTypeRef {
        return transformElement(resolvedTypeRef, data)
    }

    final override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef, data: D): CfirTypeRef {
        return transformResolvedTypeRef(resolvedTypeRef, data)
    }

    open fun transformUnresolvedTypeRef(unresolvedTypeRef: CfirUnresolvedTypeRef, data: D): CfirTypeRef {
        return transformElement(unresolvedTypeRef, data)
    }

    final override fun visitUnresolvedTypeRef(unresolvedTypeRef: CfirUnresolvedTypeRef, data: D): CfirTypeRef {
        return transformUnresolvedTypeRef(unresolvedTypeRef, data)
    }

    open fun transformQualifierPart(qualifierPart: CfirQualifierPart, data: D): CfirQualifierPart {
        return transformElement(qualifierPart, data)
    }

    final override fun visitQualifierPart(qualifierPart: CfirQualifierPart, data: D): CfirQualifierPart {
        return transformQualifierPart(qualifierPart, data)
    }

    open fun transformParenthesizedTypeRef(parenthesizedTypeRef: CfirParenthesizedTypeRef, data: D): CfirTypeRef {
        return transformElement(parenthesizedTypeRef, data)
    }

    final override fun visitParenthesizedTypeRef(parenthesizedTypeRef: CfirParenthesizedTypeRef, data: D): CfirTypeRef {
        return transformParenthesizedTypeRef(parenthesizedTypeRef, data)
    }

    open fun transformUserTypeRef(userTypeRef: CfirUserTypeRef, data: D): CfirTypeRef {
        return transformElement(userTypeRef, data)
    }

    final override fun visitUserTypeRef(userTypeRef: CfirUserTypeRef, data: D): CfirTypeRef {
        return transformUserTypeRef(userTypeRef, data)
    }

    open fun transformBasicTypeRef(basicTypeRef: CfirBasicTypeRef, data: D): CfirTypeRef {
        return transformElement(basicTypeRef, data)
    }

    final override fun visitBasicTypeRef(basicTypeRef: CfirBasicTypeRef, data: D): CfirTypeRef {
        return transformBasicTypeRef(basicTypeRef, data)
    }

    open fun transformImplicitTypeRef(implicitTypeRef: CfirImplicitTypeRef, data: D): CfirTypeRef {
        return transformElement(implicitTypeRef, data)
    }

    final override fun visitImplicitTypeRef(implicitTypeRef: CfirImplicitTypeRef, data: D): CfirTypeRef {
        return transformImplicitTypeRef(implicitTypeRef, data)
    }

    open fun transformFunctionTypeRef(functionTypeRef: CfirFunctionTypeRef, data: D): CfirTypeRef {
        return transformElement(functionTypeRef, data)
    }

    final override fun visitFunctionTypeRef(functionTypeRef: CfirFunctionTypeRef, data: D): CfirTypeRef {
        return transformFunctionTypeRef(functionTypeRef, data)
    }

    open fun transformOptionTypeRef(optionTypeRef: CfirOptionTypeRef, data: D): CfirTypeRef {
        return transformElement(optionTypeRef, data)
    }

    final override fun visitOptionTypeRef(optionTypeRef: CfirOptionTypeRef, data: D): CfirTypeRef {
        return transformOptionTypeRef(optionTypeRef, data)
    }

    open fun transformTupleTypeRef(tupleTypeRef: CfirTupleTypeRef, data: D): CfirTypeRef {
        return transformElement(tupleTypeRef, data)
    }

    final override fun visitTupleTypeRef(tupleTypeRef: CfirTupleTypeRef, data: D): CfirTypeRef {
        return transformTupleTypeRef(tupleTypeRef, data)
    }

    open fun transformVArrayTypeRef(vArrayTypeRef: CfirVArrayTypeRef, data: D): CfirTypeRef {
        return transformElement(vArrayTypeRef, data)
    }

    final override fun visitVArrayTypeRef(vArrayTypeRef: CfirVArrayTypeRef, data: D): CfirTypeRef {
        return transformVArrayTypeRef(vArrayTypeRef, data)
    }

    open fun transformErrorTypeRef(errorTypeRef: CfirErrorTypeRef, data: D): CfirTypeRef {
        return transformElement(errorTypeRef, data)
    }

    final override fun visitErrorTypeRef(errorTypeRef: CfirErrorTypeRef, data: D): CfirTypeRef {
        return transformErrorTypeRef(errorTypeRef, data)
    }

    open fun transformReference(reference: CfirReference, data: D): CfirReference {
        return transformElement(reference, data)
    }

    final override fun visitReference(reference: CfirReference, data: D): CfirReference {
        return transformReference(reference, data)
    }

    open fun transformControlFlowGraphReference(controlFlowGraphReference: CfirControlFlowGraphReference, data: D): CfirReference {
        return transformElement(controlFlowGraphReference, data)
    }

    final override fun visitControlFlowGraphReference(controlFlowGraphReference: CfirControlFlowGraphReference, data: D): CfirReference {
        return transformControlFlowGraphReference(controlFlowGraphReference, data)
    }

    open fun transformNamedReference(namedReference: CfirNamedReference, data: D): CfirReference {
        return transformElement(namedReference, data)
    }

    final override fun visitNamedReference(namedReference: CfirNamedReference, data: D): CfirReference {
        return transformNamedReference(namedReference, data)
    }

    open fun transformResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference, data: D): CfirReference {
        return transformElement(resolvedNamedReference, data)
    }

    final override fun visitResolvedNamedReference(resolvedNamedReference: CfirResolvedNamedReference, data: D): CfirReference {
        return transformResolvedNamedReference(resolvedNamedReference, data)
    }

    open fun transformResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference, data: D): CfirReference {
        return transformElement(resolvedBuiltinOperatorReference, data)
    }

    final override fun visitResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference, data: D): CfirReference {
        return transformResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference, data)
    }

    open fun transformErrorReference(errorReference: CfirErrorReference, data: D): CfirReference {
        return transformElement(errorReference, data)
    }

    final override fun visitErrorReference(errorReference: CfirErrorReference, data: D): CfirReference {
        return transformErrorReference(errorReference, data)
    }
}
