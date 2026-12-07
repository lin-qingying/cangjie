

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

    abstract fun <E : CfirElement> transformElement(
        element: E,
        data: D,
    ): E

    final override fun visitElement(
        element: CfirElement,
        data: D,
    ): CfirElement = transformElement(element, data)

    open fun transformElementWithResolveState(
        elementWithResolveState: CfirElementWithResolveState,
        data: D,
    ): CfirElementWithResolveState = transformElement(elementWithResolveState, data)

    final override fun visitElementWithResolveState(
        elementWithResolveState: CfirElementWithResolveState,
        data: D,
    ): CfirElementWithResolveState = transformElementWithResolveState(elementWithResolveState, data)

    open fun transformAnnotationContainer(
        annotationContainer: CfirAnnotationContainer,
        data: D,
    ): CfirAnnotationContainer = transformElement(annotationContainer, data)

    final override fun visitAnnotationContainer(
        annotationContainer: CfirAnnotationContainer,
        data: D,
    ): CfirAnnotationContainer = transformAnnotationContainer(annotationContainer, data)

    open fun transformControlFlowGraphOwner(
        controlFlowGraphOwner: CfirControlFlowGraphOwner,
        data: D,
    ): CfirControlFlowGraphOwner = transformElement(controlFlowGraphOwner, data)

    final override fun visitControlFlowGraphOwner(
        controlFlowGraphOwner: CfirControlFlowGraphOwner,
        data: D,
    ): CfirControlFlowGraphOwner = transformControlFlowGraphOwner(controlFlowGraphOwner, data)

    open fun transformWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: D,
    ): CfirStatement = transformElement(wrappedExpression, data)

    final override fun visitWrappedExpression(
        wrappedExpression: CfirWrappedExpression,
        data: D,
    ): CfirStatement = transformWrappedExpression(wrappedExpression, data)

    open fun transformOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: D,
    ): CfirStatement = transformElement(optionalExpression, data)

    final override fun visitOptionalExpression(
        optionalExpression: CfirOptionalExpression,
        data: D,
    ): CfirStatement = transformOptionalExpression(optionalExpression, data)

    open fun transformOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: D,
    ): CfirStatement = transformElement(optionalChainExpression, data)

    final override fun visitOptionalChainExpression(
        optionalChainExpression: CfirOptionalChainExpression,
        data: D,
    ): CfirStatement = transformOptionalChainExpression(optionalChainExpression, data)

    open fun transformIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: D,
    ): CfirStatement = transformElement(ifAvailableExpression, data)

    final override fun visitIfAvailableExpression(
        ifAvailableExpression: CfirIfAvailableExpression,
        data: D,
    ): CfirStatement = transformIfAvailableExpression(ifAvailableExpression, data)

    open fun transformFeaturesDirective(
        featuresDirective: CfirFeaturesDirective,
        data: D,
    ): CfirFeaturesDirective = transformElement(featuresDirective, data)

    final override fun visitFeaturesDirective(
        featuresDirective: CfirFeaturesDirective,
        data: D,
    ): CfirFeaturesDirective = transformFeaturesDirective(featuresDirective, data)

    open fun transformResolvable(
        resolvable: CfirResolvable,
        data: D,
    ): CfirResolvable = transformElement(resolvable, data)

    final override fun visitResolvable(
        resolvable: CfirResolvable,
        data: D,
    ): CfirResolvable = transformResolvable(resolvable, data)

    open fun transformPackageDirective(
        packageDirective: CfirPackageDirective,
        data: D,
    ): CfirPackageDirective = transformElement(packageDirective, data)

    final override fun visitPackageDirective(
        packageDirective: CfirPackageDirective,
        data: D,
    ): CfirPackageDirective = transformPackageDirective(packageDirective, data)

    open fun transformImport(
        import: CfirImport,
        data: D,
    ): CfirImport = transformElement(import, data)

    final override fun visitImport(
        import: CfirImport,
        data: D,
    ): CfirImport = transformImport(import, data)

    open fun transformResolvedImport(
        resolvedImport: CfirResolvedImport,
        data: D,
    ): CfirImport = transformElement(resolvedImport, data)

    final override fun visitResolvedImport(
        resolvedImport: CfirResolvedImport,
        data: D,
    ): CfirImport = transformResolvedImport(resolvedImport, data)

    open fun transformAnnotation(
        annotation: CfirAnnotation,
        data: D,
    ): CfirStatement = transformElement(annotation, data)

    final override fun visitAnnotation(
        annotation: CfirAnnotation,
        data: D,
    ): CfirStatement = transformAnnotation(annotation, data)

    open fun transformStatement(
        statement: CfirStatement,
        data: D,
    ): CfirStatement = transformElement(statement, data)

    final override fun visitStatement(
        statement: CfirStatement,
        data: D,
    ): CfirStatement = transformStatement(statement, data)

    open fun transformTypeParameterRef(
        typeParameterRef: CfirTypeParameterRef,
        data: D,
    ): CfirTypeParameterRef = transformElement(typeParameterRef, data)

    final override fun visitTypeParameterRef(
        typeParameterRef: CfirTypeParameterRef,
        data: D,
    ): CfirTypeParameterRef = transformTypeParameterRef(typeParameterRef, data)

    open fun transformDeclaration(
        declaration: CfirDeclaration,
        data: D,
    ): CfirDeclaration = transformElement(declaration, data)

    final override fun visitDeclaration(
        declaration: CfirDeclaration,
        data: D,
    ): CfirDeclaration = transformDeclaration(declaration, data)

    open fun transformTypeParameterRefsOwner(
        typeParameterRefsOwner: CfirTypeParameterRefsOwner,
        data: D,
    ): CfirTypeParameterRefsOwner = transformElement(typeParameterRefsOwner, data)

    final override fun visitTypeParameterRefsOwner(
        typeParameterRefsOwner: CfirTypeParameterRefsOwner,
        data: D,
    ): CfirTypeParameterRefsOwner = transformTypeParameterRefsOwner(typeParameterRefsOwner, data)

    open fun transformTypeParametersOwner(
        typeParametersOwner: CfirTypeParametersOwner,
        data: D,
    ): CfirTypeParametersOwner = transformElement(typeParametersOwner, data)

    final override fun visitTypeParametersOwner(
        typeParametersOwner: CfirTypeParametersOwner,
        data: D,
    ): CfirTypeParametersOwner = transformTypeParametersOwner(typeParametersOwner, data)

    open fun transformMemberDeclaration(
        memberDeclaration: CfirMemberDeclaration,
        data: D,
    ): CfirMemberDeclaration = transformElement(memberDeclaration, data)

    final override fun visitMemberDeclaration(
        memberDeclaration: CfirMemberDeclaration,
        data: D,
    ): CfirMemberDeclaration = transformMemberDeclaration(memberDeclaration, data)

    open fun transformCallableDeclaration(
        callableDeclaration: CfirCallableDeclaration,
        data: D,
    ): CfirCallableDeclaration = transformElement(callableDeclaration, data)

    final override fun visitCallableDeclaration(
        callableDeclaration: CfirCallableDeclaration,
        data: D,
    ): CfirCallableDeclaration = transformCallableDeclaration(callableDeclaration, data)

    open fun transformClassLikeDeclaration(
        classLikeDeclaration: CfirClassLikeDeclaration,
        data: D,
    ): CfirClassLikeDeclaration = transformElement(classLikeDeclaration, data)

    final override fun visitClassLikeDeclaration(
        classLikeDeclaration: CfirClassLikeDeclaration,
        data: D,
    ): CfirClassLikeDeclaration = transformClassLikeDeclaration(classLikeDeclaration, data)

    open fun transformClassDeclaration(
        classDeclaration: CfirClassDeclaration,
        data: D,
    ): CfirClassDeclaration = transformElement(classDeclaration, data)

    final override fun visitClassDeclaration(
        classDeclaration: CfirClassDeclaration,
        data: D,
    ): CfirClassDeclaration = transformClassDeclaration(classDeclaration, data)

    open fun transformFile(
        file: CfirFile,
        data: D,
    ): CfirFile = transformElement(file, data)

    final override fun visitFile(
        file: CfirFile,
        data: D,
    ): CfirFile = transformFile(file, data)

    open fun transformCodeFragment(
        codeFragment: CfirCodeFragment,
        data: D,
    ): CfirCodeFragment = transformElement(codeFragment, data)

    final override fun visitCodeFragment(
        codeFragment: CfirCodeFragment,
        data: D,
    ): CfirCodeFragment = transformCodeFragment(codeFragment, data)

    open fun transformClass(
        klass: CfirClass,
        data: D,
    ): CfirClass = transformElement(klass, data)

    final override fun visitClass(
        klass: CfirClass,
        data: D,
    ): CfirClass = transformClass(klass, data)

    open fun transformInterface(
        `interface`: CfirInterface,
        data: D,
    ): CfirInterface = transformElement(`interface`, data)

    final override fun visitInterface(
        `interface`: CfirInterface,
        data: D,
    ): CfirInterface = transformInterface(`interface`, data)

    open fun transformStruct(
        struct: CfirStruct,
        data: D,
    ): CfirStruct = transformElement(struct, data)

    final override fun visitStruct(
        struct: CfirStruct,
        data: D,
    ): CfirStruct = transformStruct(struct, data)

    open fun transformEnum(
        enum: CfirEnum,
        data: D,
    ): CfirEnum = transformElement(enum, data)

    final override fun visitEnum(
        enum: CfirEnum,
        data: D,
    ): CfirEnum = transformEnum(enum, data)

    open fun transformEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: D,
    ): CfirEnumConstructor = transformElement(enumConstructor, data)

    final override fun visitEnumConstructor(
        enumConstructor: CfirEnumConstructor,
        data: D,
    ): CfirEnumConstructor = transformEnumConstructor(enumConstructor, data)

    open fun transformExtend(
        extend: CfirExtend,
        data: D,
    ): CfirExtend = transformElement(extend, data)

    final override fun visitExtend(
        extend: CfirExtend,
        data: D,
    ): CfirExtend = transformExtend(extend, data)

    open fun transformTypeAlias(
        typeAlias: CfirTypeAlias,
        data: D,
    ): CfirTypeAlias = transformElement(typeAlias, data)

    final override fun visitTypeAlias(
        typeAlias: CfirTypeAlias,
        data: D,
    ): CfirTypeAlias = transformTypeAlias(typeAlias, data)

    open fun transformFunction(
        function: CfirFunction,
        data: D,
    ): CfirStatement = transformElement(function, data)

    final override fun visitFunction(
        function: CfirFunction,
        data: D,
    ): CfirStatement = transformFunction(function, data)

    open fun transformNamedFunction(
        namedFunction: CfirNamedFunction,
        data: D,
    ): CfirStatement = transformElement(namedFunction, data)

    final override fun visitNamedFunction(
        namedFunction: CfirNamedFunction,
        data: D,
    ): CfirStatement = transformNamedFunction(namedFunction, data)

    open fun transformMainFunction(
        mainFunction: CfirMainFunction,
        data: D,
    ): CfirStatement = transformElement(mainFunction, data)

    final override fun visitMainFunction(
        mainFunction: CfirMainFunction,
        data: D,
    ): CfirStatement = transformMainFunction(mainFunction, data)

    open fun transformMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: D,
    ): CfirStatement = transformElement(macroDeclaration, data)

    final override fun visitMacroDeclaration(
        macroDeclaration: CfirMacroDeclaration,
        data: D,
    ): CfirStatement = transformMacroDeclaration(macroDeclaration, data)

    open fun transformFinalizer(
        finalizer: CfirFinalizer,
        data: D,
    ): CfirStatement = transformElement(finalizer, data)

    final override fun visitFinalizer(
        finalizer: CfirFinalizer,
        data: D,
    ): CfirStatement = transformFinalizer(finalizer, data)

    open fun transformConstructor(
        constructor: CfirConstructor,
        data: D,
    ): CfirStatement = transformElement(constructor, data)

    final override fun visitConstructor(
        constructor: CfirConstructor,
        data: D,
    ): CfirStatement = transformConstructor(constructor, data)

    open fun transformInvalidDeclaration(
        invalidDeclaration: CfirInvalidDeclaration,
        data: D,
    ): CfirInvalidDeclaration = transformElement(invalidDeclaration, data)

    final override fun visitInvalidDeclaration(
        invalidDeclaration: CfirInvalidDeclaration,
        data: D,
    ): CfirInvalidDeclaration = transformInvalidDeclaration(invalidDeclaration, data)

    open fun transformMacroExpansionDeclaration(
        macroExpansionDeclaration: CfirMacroExpansionDeclaration,
        data: D,
    ): CfirMacroExpansionDeclaration = transformElement(macroExpansionDeclaration, data)

    final override fun visitMacroExpansionDeclaration(
        macroExpansionDeclaration: CfirMacroExpansionDeclaration,
        data: D,
    ): CfirMacroExpansionDeclaration = transformMacroExpansionDeclaration(macroExpansionDeclaration, data)

    open fun transformProperty(
        property: CfirProperty,
        data: D,
    ): CfirProperty = transformElement(property, data)

    final override fun visitProperty(
        property: CfirProperty,
        data: D,
    ): CfirProperty = transformProperty(property, data)

    open fun transformPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: D,
    ): CfirStatement = transformElement(propertyAccessor, data)

    final override fun visitPropertyAccessor(
        propertyAccessor: CfirPropertyAccessor,
        data: D,
    ): CfirStatement = transformPropertyAccessor(propertyAccessor, data)

    open fun transformVariable(
        variable: CfirVariable,
        data: D,
    ): CfirStatement = transformElement(variable, data)

    final override fun visitVariable(
        variable: CfirVariable,
        data: D,
    ): CfirStatement = transformVariable(variable, data)

    open fun transformFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: D,
    ): CfirStatement = transformElement(fieldVariable, data)

    final override fun visitFieldVariable(
        fieldVariable: CfirFieldVariable,
        data: D,
    ): CfirStatement = transformFieldVariable(fieldVariable, data)

    open fun transformResourceVariable(
        resourceVariable: CfirResourceVariable,
        data: D,
    ): CfirStatement = transformElement(resourceVariable, data)

    final override fun visitResourceVariable(
        resourceVariable: CfirResourceVariable,
        data: D,
    ): CfirStatement = transformResourceVariable(resourceVariable, data)

    open fun transformPatternVariable(
        patternVariable: CfirPatternVariable,
        data: D,
    ): CfirStatement = transformElement(patternVariable, data)

    final override fun visitPatternVariable(
        patternVariable: CfirPatternVariable,
        data: D,
    ): CfirStatement = transformPatternVariable(patternVariable, data)

    open fun transformPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: D,
    ): CfirStatement = transformElement(patternBindingVariable, data)

    final override fun visitPatternBindingVariable(
        patternBindingVariable: CfirPatternBindingVariable,
        data: D,
    ): CfirStatement = transformPatternBindingVariable(patternBindingVariable, data)

    open fun transformValueParameter(
        valueParameter: CfirValueParameter,
        data: D,
    ): CfirStatement = transformElement(valueParameter, data)

    final override fun visitValueParameter(
        valueParameter: CfirValueParameter,
        data: D,
    ): CfirStatement = transformValueParameter(valueParameter, data)

    open fun transformTypeParameter(
        typeParameter: CfirTypeParameter,
        data: D,
    ): CfirTypeParameterRef = transformElement(typeParameter, data)

    final override fun visitTypeParameter(
        typeParameter: CfirTypeParameter,
        data: D,
    ): CfirTypeParameterRef = transformTypeParameter(typeParameter, data)

    open fun transformConstructedClassTypeParameterRef(
        constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef,
        data: D,
    ): CfirTypeParameterRef = transformElement(constructedClassTypeParameterRef, data)

    final override fun visitConstructedClassTypeParameterRef(
        constructedClassTypeParameterRef: CfirConstructedClassTypeParameterRef,
        data: D,
    ): CfirTypeParameterRef = transformConstructedClassTypeParameterRef(constructedClassTypeParameterRef, data)

    open fun transformDeclarationStatus(
        declarationStatus: CfirDeclarationStatus,
        data: D,
    ): CfirDeclarationStatus = transformElement(declarationStatus, data)

    final override fun visitDeclarationStatus(
        declarationStatus: CfirDeclarationStatus,
        data: D,
    ): CfirDeclarationStatus = transformDeclarationStatus(declarationStatus, data)

    open fun transformExpression(
        expression: CfirExpression,
        data: D,
    ): CfirStatement = transformElement(expression, data)

    final override fun visitExpression(
        expression: CfirExpression,
        data: D,
    ): CfirStatement = transformExpression(expression, data)

    open fun transformNativeMatchExpression(
        nativeMatchExpression: CfirNativeMatchExpression,
        data: D,
    ): CfirStatement = transformElement(nativeMatchExpression, data)

    final override fun visitNativeMatchExpression(
        nativeMatchExpression: CfirNativeMatchExpression,
        data: D,
    ): CfirStatement = transformNativeMatchExpression(nativeMatchExpression, data)

    open fun transformNativeMatchCase(
        nativeMatchCase: CfirNativeMatchCase,
        data: D,
    ): CfirStatement = transformElement(nativeMatchCase, data)

    final override fun visitNativeMatchCase(
        nativeMatchCase: CfirNativeMatchCase,
        data: D,
    ): CfirStatement = transformNativeMatchCase(nativeMatchCase, data)

    open fun transformNativeConditionMatchExpression(
        nativeConditionMatchExpression: CfirNativeConditionMatchExpression,
        data: D,
    ): CfirStatement = transformElement(nativeConditionMatchExpression, data)

    final override fun visitNativeConditionMatchExpression(
        nativeConditionMatchExpression: CfirNativeConditionMatchExpression,
        data: D,
    ): CfirStatement = transformNativeConditionMatchExpression(nativeConditionMatchExpression, data)

    open fun transformNativeConditionMatchCase(
        nativeConditionMatchCase: CfirNativeConditionMatchCase,
        data: D,
    ): CfirStatement = transformElement(nativeConditionMatchCase, data)

    final override fun visitNativeConditionMatchCase(
        nativeConditionMatchCase: CfirNativeConditionMatchCase,
        data: D,
    ): CfirStatement = transformNativeConditionMatchCase(nativeConditionMatchCase, data)

    open fun transformLetPatternDestructorExpression(
        letPatternDestructorExpression: CfirLetPatternDestructorExpression,
        data: D,
    ): CfirStatement = transformElement(letPatternDestructorExpression, data)

    final override fun visitLetPatternDestructorExpression(
        letPatternDestructorExpression: CfirLetPatternDestructorExpression,
        data: D,
    ): CfirStatement = transformLetPatternDestructorExpression(letPatternDestructorExpression, data)

    open fun transformNativeCatch(
        nativeCatch: CfirNativeCatch,
        data: D,
    ): CfirNativeCatch = transformElement(nativeCatch, data)

    final override fun visitNativeCatch(
        nativeCatch: CfirNativeCatch,
        data: D,
    ): CfirNativeCatch = transformNativeCatch(nativeCatch, data)

    open fun transformNativeTryExpression(
        nativeTryExpression: CfirNativeTryExpression,
        data: D,
    ): CfirStatement = transformElement(nativeTryExpression, data)

    final override fun visitNativeTryExpression(
        nativeTryExpression: CfirNativeTryExpression,
        data: D,
    ): CfirStatement = transformNativeTryExpression(nativeTryExpression, data)

    open fun transformPrimitiveTypeExpression(
        primitiveTypeExpression: CfirPrimitiveTypeExpression,
        data: D,
    ): CfirStatement = transformElement(primitiveTypeExpression, data)

    final override fun visitPrimitiveTypeExpression(
        primitiveTypeExpression: CfirPrimitiveTypeExpression,
        data: D,
    ): CfirStatement = transformPrimitiveTypeExpression(primitiveTypeExpression, data)

    open fun transformWildcardExpression(
        wildcardExpression: CfirWildcardExpression,
        data: D,
    ): CfirStatement = transformElement(wildcardExpression, data)

    final override fun visitWildcardExpression(
        wildcardExpression: CfirWildcardExpression,
        data: D,
    ): CfirStatement = transformWildcardExpression(wildcardExpression, data)

    open fun transformFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: D,
    ): CfirStatement = transformElement(functionArgument, data)

    final override fun visitFunctionArgument(
        functionArgument: CfirFunctionArgument,
        data: D,
    ): CfirStatement = transformFunctionArgument(functionArgument, data)

    open fun transformCallExpression(
        callExpression: CfirCallExpression,
        data: D,
    ): CfirStatement = transformElement(callExpression, data)

    final override fun visitCallExpression(
        callExpression: CfirCallExpression,
        data: D,
    ): CfirStatement = transformCallExpression(callExpression, data)

    open fun transformUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: D,
    ): CfirStatement = transformElement(unaryExpression, data)

    final override fun visitUnaryExpression(
        unaryExpression: CfirUnaryExpression,
        data: D,
    ): CfirStatement = transformUnaryExpression(unaryExpression, data)

    open fun transformBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: D,
    ): CfirStatement = transformElement(binaryExpression, data)

    final override fun visitBinaryExpression(
        binaryExpression: CfirBinaryExpression,
        data: D,
    ): CfirStatement = transformBinaryExpression(binaryExpression, data)

    open fun transformArrayCreationExpression(
        arrayCreationExpression: CfirArrayCreationExpression,
        data: D,
    ): CfirStatement = transformElement(arrayCreationExpression, data)

    final override fun visitArrayCreationExpression(
        arrayCreationExpression: CfirArrayCreationExpression,
        data: D,
    ): CfirStatement = transformArrayCreationExpression(arrayCreationExpression, data)

    open fun transformPointerExpression(
        pointerExpression: CfirPointerExpression,
        data: D,
    ): CfirStatement = transformElement(pointerExpression, data)

    final override fun visitPointerExpression(
        pointerExpression: CfirPointerExpression,
        data: D,
    ): CfirStatement = transformPointerExpression(pointerExpression, data)

    open fun transformResolvedSpawnExpression(
        resolvedSpawnExpression: CfirResolvedSpawnExpression,
        data: D,
    ): CfirStatement = transformElement(resolvedSpawnExpression, data)

    final override fun visitResolvedSpawnExpression(
        resolvedSpawnExpression: CfirResolvedSpawnExpression,
        data: D,
    ): CfirStatement = transformResolvedSpawnExpression(resolvedSpawnExpression, data)

    open fun transformBlock(
        block: CfirBlock,
        data: D,
    ): CfirStatement = transformElement(block, data)

    final override fun visitBlock(
        block: CfirBlock,
        data: D,
    ): CfirStatement = transformBlock(block, data)

    open fun transformLazyBlock(
        lazyBlock: CfirLazyBlock,
        data: D,
    ): CfirStatement = transformElement(lazyBlock, data)

    final override fun visitLazyBlock(
        lazyBlock: CfirLazyBlock,
        data: D,
    ): CfirStatement = transformLazyBlock(lazyBlock, data)

    open fun transformLazyExpression(
        lazyExpression: CfirLazyExpression,
        data: D,
    ): CfirStatement = transformElement(lazyExpression, data)

    final override fun visitLazyExpression(
        lazyExpression: CfirLazyExpression,
        data: D,
    ): CfirStatement = transformLazyExpression(lazyExpression, data)

    open fun transformLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: D,
    ): CfirStatement = transformElement(literalExpression, data)

    final override fun visitLiteralExpression(
        literalExpression: CfirLiteralExpression,
        data: D,
    ): CfirStatement = transformLiteralExpression(literalExpression, data)

    open fun transformStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: D,
    ): CfirStatement = transformElement(stringInterpolation, data)

    final override fun visitStringInterpolation(
        stringInterpolation: CfirStringInterpolation,
        data: D,
    ): CfirStatement = transformStringInterpolation(stringInterpolation, data)

    open fun transformNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: D,
    ): CfirReference = transformElement(namedReferenceWithCandidateBase, data)

    final override fun visitNamedReferenceWithCandidateBase(
        namedReferenceWithCandidateBase: CfirNamedReferenceWithCandidateBase,
        data: D,
    ): CfirReference = transformNamedReferenceWithCandidateBase(namedReferenceWithCandidateBase, data)

    open fun transformErrorPrimaryConstructor(
        errorPrimaryConstructor: CfirErrorPrimaryConstructor,
        data: D,
    ): CfirStatement = transformElement(errorPrimaryConstructor, data)

    final override fun visitErrorPrimaryConstructor(
        errorPrimaryConstructor: CfirErrorPrimaryConstructor,
        data: D,
    ): CfirStatement = transformErrorPrimaryConstructor(errorPrimaryConstructor, data)

    open fun transformFunctionCall(
        functionCall: CfirFunctionCall,
        data: D,
    ): CfirStatement = transformElement(functionCall, data)

    final override fun visitFunctionCall(
        functionCall: CfirFunctionCall,
        data: D,
    ): CfirStatement = transformFunctionCall(functionCall, data)

    open fun transformIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: D,
    ): CfirStatement = transformElement(incrementDecrementExpression, data)

    final override fun visitIncrementDecrementExpression(
        incrementDecrementExpression: CfirIncrementDecrementExpression,
        data: D,
    ): CfirStatement = transformIncrementDecrementExpression(incrementDecrementExpression, data)

    open fun transformErrorNamedReference(
        errorNamedReference: CfirErrorNamedReference,
        data: D,
    ): CfirReference = transformElement(errorNamedReference, data)

    final override fun visitErrorNamedReference(
        errorNamedReference: CfirErrorNamedReference,
        data: D,
    ): CfirReference = transformErrorNamedReference(errorNamedReference, data)

    open fun transformArgumentList(
        argumentList: CfirArgumentList,
        data: D,
    ): CfirArgumentList = transformElement(argumentList, data)

    final override fun visitArgumentList(
        argumentList: CfirArgumentList,
        data: D,
    ): CfirArgumentList = transformArgumentList(argumentList, data)

    open fun transformInoutArgumentExpression(
        inoutArgumentExpression: CfirInoutArgumentExpression,
        data: D,
    ): CfirStatement = transformElement(inoutArgumentExpression, data)

    final override fun visitInoutArgumentExpression(
        inoutArgumentExpression: CfirInoutArgumentExpression,
        data: D,
    ): CfirStatement = transformInoutArgumentExpression(inoutArgumentExpression, data)

    open fun transformNamedArgumentExpression(
        namedArgumentExpression: CfirNamedArgumentExpression,
        data: D,
    ): CfirStatement = transformElement(namedArgumentExpression, data)

    final override fun visitNamedArgumentExpression(
        namedArgumentExpression: CfirNamedArgumentExpression,
        data: D,
    ): CfirStatement = transformNamedArgumentExpression(namedArgumentExpression, data)

    open fun transformCall(
        call: CfirCall,
        data: D,
    ): CfirStatement = transformElement(call, data)

    final override fun visitCall(
        call: CfirCall,
        data: D,
    ): CfirStatement = transformCall(call, data)

    open fun transformAnnotationArgumentMapping(
        annotationArgumentMapping: CfirAnnotationArgumentMapping,
        data: D,
    ): CfirAnnotationArgumentMapping = transformElement(annotationArgumentMapping, data)

    final override fun visitAnnotationArgumentMapping(
        annotationArgumentMapping: CfirAnnotationArgumentMapping,
        data: D,
    ): CfirAnnotationArgumentMapping = transformAnnotationArgumentMapping(annotationArgumentMapping, data)

    open fun transformAnnotationCall(
        annotationCall: CfirAnnotationCall,
        data: D,
    ): CfirStatement = transformElement(annotationCall, data)

    final override fun visitAnnotationCall(
        annotationCall: CfirAnnotationCall,
        data: D,
    ): CfirStatement = transformAnnotationCall(annotationCall, data)

    open fun transformSuperReference(
        superReference: CfirSuperReference,
        data: D,
    ): CfirReference = transformElement(superReference, data)

    final override fun visitSuperReference(
        superReference: CfirSuperReference,
        data: D,
    ): CfirReference = transformSuperReference(superReference, data)

    open fun transformThisReference(
        thisReference: CfirThisReference,
        data: D,
    ): CfirReference = transformElement(thisReference, data)

    final override fun visitThisReference(
        thisReference: CfirThisReference,
        data: D,
    ): CfirReference = transformThisReference(thisReference, data)

    open fun transformResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: D,
    ): CfirStatement = transformElement(resolvedQualifier, data)

    final override fun visitResolvedQualifier(
        resolvedQualifier: CfirResolvedQualifier,
        data: D,
    ): CfirStatement = transformResolvedQualifier(resolvedQualifier, data)

    open fun transformErrorResolvedQualifier(
        errorResolvedQualifier: CfirErrorResolvedQualifier,
        data: D,
    ): CfirStatement = transformElement(errorResolvedQualifier, data)

    final override fun visitErrorResolvedQualifier(
        errorResolvedQualifier: CfirErrorResolvedQualifier,
        data: D,
    ): CfirStatement = transformErrorResolvedQualifier(errorResolvedQualifier, data)

    open fun transformNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: D,
    ): CfirStatement = transformElement(namedAccessExpression, data)

    final override fun visitNamedAccessExpression(
        namedAccessExpression: CfirNamedAccessExpression,
        data: D,
    ): CfirStatement = transformNamedAccessExpression(namedAccessExpression, data)

    open fun transformQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: D,
    ): CfirStatement = transformElement(qualifiedAccessExpression, data)

    final override fun visitQualifiedAccessExpression(
        qualifiedAccessExpression: CfirQualifiedAccessExpression,
        data: D,
    ): CfirStatement = transformQualifiedAccessExpression(qualifiedAccessExpression, data)

    open fun transformSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: D,
    ): CfirStatement = transformElement(superReceiverExpression, data)

    final override fun visitSuperReceiverExpression(
        superReceiverExpression: CfirSuperReceiverExpression,
        data: D,
    ): CfirStatement = transformSuperReceiverExpression(superReceiverExpression, data)

    open fun transformErrorFunction(
        errorFunction: CfirErrorFunction,
        data: D,
    ): CfirStatement = transformElement(errorFunction, data)

    final override fun visitErrorFunction(
        errorFunction: CfirErrorFunction,
        data: D,
    ): CfirStatement = transformErrorFunction(errorFunction, data)

    open fun transformErrorNamedValue(
        errorNamedValue: CfirErrorNamedValue,
        data: D,
    ): CfirErrorNamedValue = transformElement(errorNamedValue, data)

    final override fun visitErrorNamedValue(
        errorNamedValue: CfirErrorNamedValue,
        data: D,
    ): CfirErrorNamedValue = transformErrorNamedValue(errorNamedValue, data)

    open fun transformAssignment(
        assignment: CfirAssignment,
        data: D,
    ): CfirStatement = transformElement(assignment, data)

    final override fun visitAssignment(
        assignment: CfirAssignment,
        data: D,
    ): CfirStatement = transformAssignment(assignment, data)

    open fun transformAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: D,
    ): CfirStatement = transformElement(augmentedAssignment, data)

    final override fun visitAugmentedAssignment(
        augmentedAssignment: CfirAugmentedAssignment,
        data: D,
    ): CfirStatement = transformAugmentedAssignment(augmentedAssignment, data)

    open fun transformBinaryOp(
        binaryOp: CfirBinaryOp,
        data: D,
    ): CfirStatement = transformElement(binaryOp, data)

    final override fun visitBinaryOp(
        binaryOp: CfirBinaryOp,
        data: D,
    ): CfirStatement = transformBinaryOp(binaryOp, data)

    open fun transformComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: D,
    ): CfirStatement = transformElement(comparisonExpression, data)

    final override fun visitComparisonExpression(
        comparisonExpression: CfirComparisonExpression,
        data: D,
    ): CfirStatement = transformComparisonExpression(comparisonExpression, data)

    open fun transformTypeOperator(
        typeOperator: CfirTypeOperator,
        data: D,
    ): CfirStatement = transformElement(typeOperator, data)

    final override fun visitTypeOperator(
        typeOperator: CfirTypeOperator,
        data: D,
    ): CfirStatement = transformTypeOperator(typeOperator, data)

    open fun transformTypeConversion(
        typeConversion: CfirTypeConversion,
        data: D,
    ): CfirStatement = transformElement(typeConversion, data)

    final override fun visitTypeConversion(
        typeConversion: CfirTypeConversion,
        data: D,
    ): CfirStatement = transformTypeConversion(typeConversion, data)

    open fun transformLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: D,
    ): CfirStatement = transformElement(letPatternExpression, data)

    final override fun visitLetPatternExpression(
        letPatternExpression: CfirLetPatternExpression,
        data: D,
    ): CfirStatement = transformLetPatternExpression(letPatternExpression, data)

    open fun transformIfExpression(
        ifExpression: CfirIfExpression,
        data: D,
    ): CfirStatement = transformElement(ifExpression, data)

    final override fun visitIfExpression(
        ifExpression: CfirIfExpression,
        data: D,
    ): CfirStatement = transformIfExpression(ifExpression, data)

    open fun transformMatchExpression(
        matchExpression: CfirMatchExpression,
        data: D,
    ): CfirStatement = transformElement(matchExpression, data)

    final override fun visitMatchExpression(
        matchExpression: CfirMatchExpression,
        data: D,
    ): CfirStatement = transformMatchExpression(matchExpression, data)

    open fun transformOrPattern(
        orPattern: CfirOrPattern,
        data: D,
    ): CfirPattern = transformElement(orPattern, data)

    final override fun visitOrPattern(
        orPattern: CfirOrPattern,
        data: D,
    ): CfirPattern = transformOrPattern(orPattern, data)

    open fun transformExpressionPattern(
        expressionPattern: CfirExpressionPattern,
        data: D,
    ): CfirPattern = transformElement(expressionPattern, data)

    final override fun visitExpressionPattern(
        expressionPattern: CfirExpressionPattern,
        data: D,
    ): CfirPattern = transformExpressionPattern(expressionPattern, data)

    open fun transformMatchBranch(
        matchBranch: CfirMatchBranch,
        data: D,
    ): CfirStatement = transformElement(matchBranch, data)

    final override fun visitMatchBranch(
        matchBranch: CfirMatchBranch,
        data: D,
    ): CfirStatement = transformMatchBranch(matchBranch, data)

    open fun transformCatchPattern(
        catchPattern: CfirCatchPattern,
        data: D,
    ): CfirPattern = transformElement(catchPattern, data)

    final override fun visitCatchPattern(
        catchPattern: CfirCatchPattern,
        data: D,
    ): CfirPattern = transformCatchPattern(catchPattern, data)

    open fun transformCatch(
        catch: CfirCatch,
        data: D,
    ): CfirStatement = transformElement(catch, data)

    final override fun visitCatch(
        catch: CfirCatch,
        data: D,
    ): CfirStatement = transformCatch(catch, data)

    open fun transformCommandTypePattern(
        commandTypePattern: CfirCommandTypePattern,
        data: D,
    ): CfirPattern = transformElement(commandTypePattern, data)

    final override fun visitCommandTypePattern(
        commandTypePattern: CfirCommandTypePattern,
        data: D,
    ): CfirPattern = transformCommandTypePattern(commandTypePattern, data)

    open fun transformHandleClause(
        handleClause: CfirHandleClause,
        data: D,
    ): CfirStatement = transformElement(handleClause, data)

    final override fun visitHandleClause(
        handleClause: CfirHandleClause,
        data: D,
    ): CfirStatement = transformHandleClause(handleClause, data)

    open fun transformLoopExpression(
        loopExpression: CfirLoopExpression,
        data: D,
    ): CfirStatement = transformElement(loopExpression, data)

    final override fun visitLoopExpression(
        loopExpression: CfirLoopExpression,
        data: D,
    ): CfirStatement = transformLoopExpression(loopExpression, data)

    open fun transformForInExpression(
        forInExpression: CfirForInExpression,
        data: D,
    ): CfirStatement = transformElement(forInExpression, data)

    final override fun visitForInExpression(
        forInExpression: CfirForInExpression,
        data: D,
    ): CfirStatement = transformForInExpression(forInExpression, data)

    open fun transformTryExpression(
        tryExpression: CfirTryExpression,
        data: D,
    ): CfirStatement = transformElement(tryExpression, data)

    final override fun visitTryExpression(
        tryExpression: CfirTryExpression,
        data: D,
    ): CfirStatement = transformTryExpression(tryExpression, data)

    open fun transformThrowExpression(
        throwExpression: CfirThrowExpression,
        data: D,
    ): CfirStatement = transformElement(throwExpression, data)

    final override fun visitThrowExpression(
        throwExpression: CfirThrowExpression,
        data: D,
    ): CfirStatement = transformThrowExpression(throwExpression, data)

    open fun transformResolvedDeclarationStatus(
        resolvedDeclarationStatus: CfirResolvedDeclarationStatus,
        data: D,
    ): CfirDeclarationStatus = transformElement(resolvedDeclarationStatus, data)

    final override fun visitResolvedDeclarationStatus(
        resolvedDeclarationStatus: CfirResolvedDeclarationStatus,
        data: D,
    ): CfirDeclarationStatus = transformResolvedDeclarationStatus(resolvedDeclarationStatus, data)

    open fun transformPerformExpression(
        performExpression: CfirPerformExpression,
        data: D,
    ): CfirStatement = transformElement(performExpression, data)

    final override fun visitPerformExpression(
        performExpression: CfirPerformExpression,
        data: D,
    ): CfirStatement = transformPerformExpression(performExpression, data)

    open fun transformResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: D,
    ): CfirStatement = transformElement(resumeExpression, data)

    final override fun visitResumeExpression(
        resumeExpression: CfirResumeExpression,
        data: D,
    ): CfirStatement = transformResumeExpression(resumeExpression, data)

    open fun transformReturnExpression(
        returnExpression: CfirReturnExpression,
        data: D,
    ): CfirStatement = transformElement(returnExpression, data)

    final override fun visitReturnExpression(
        returnExpression: CfirReturnExpression,
        data: D,
    ): CfirStatement = transformReturnExpression(returnExpression, data)

    open fun <E : CfirTargetElement> transformJump(
        jump: CfirJump<E>,
        data: D,
    ): CfirStatement = transformElement(jump, data)

    final override fun <E : CfirTargetElement> visitJump(
        jump: CfirJump<E>,
        data: D,
    ): CfirStatement = transformJump(jump, data)

    open fun transformLoopJump(
        loopJump: CfirLoopJump,
        data: D,
    ): CfirStatement = transformElement(loopJump, data)

    final override fun visitLoopJump(
        loopJump: CfirLoopJump,
        data: D,
    ): CfirStatement = transformLoopJump(loopJump, data)

    open fun transformBreakExpression(
        breakExpression: CfirBreakExpression,
        data: D,
    ): CfirStatement = transformElement(breakExpression, data)

    final override fun visitBreakExpression(
        breakExpression: CfirBreakExpression,
        data: D,
    ): CfirStatement = transformBreakExpression(breakExpression, data)

    open fun transformContinueExpression(
        continueExpression: CfirContinueExpression,
        data: D,
    ): CfirStatement = transformElement(continueExpression, data)

    final override fun visitContinueExpression(
        continueExpression: CfirContinueExpression,
        data: D,
    ): CfirStatement = transformContinueExpression(continueExpression, data)

    open fun transformAnonymousFunction(
        anonymousFunction: CfirAnonymousFunction,
        data: D,
    ): CfirStatement = transformElement(anonymousFunction, data)

    final override fun visitAnonymousFunction(
        anonymousFunction: CfirAnonymousFunction,
        data: D,
    ): CfirStatement = transformAnonymousFunction(anonymousFunction, data)

    open fun transformResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: D,
    ): CfirReference = transformElement(resolvedErrorReference, data)

    final override fun visitResolvedErrorReference(
        resolvedErrorReference: CfirResolvedErrorReference,
        data: D,
    ): CfirReference = transformResolvedErrorReference(resolvedErrorReference, data)

    open fun transformAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: D,
    ): CfirStatement = transformElement(anonymousFunctionExpression, data)

    final override fun visitAnonymousFunctionExpression(
        anonymousFunctionExpression: CfirAnonymousFunctionExpression,
        data: D,
    ): CfirStatement = transformAnonymousFunctionExpression(anonymousFunctionExpression, data)

    open fun transformRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: D,
    ): CfirStatement = transformElement(rangeExpression, data)

    final override fun visitRangeExpression(
        rangeExpression: CfirRangeExpression,
        data: D,
    ): CfirStatement = transformRangeExpression(rangeExpression, data)

    open fun transformArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: D,
    ): CfirStatement = transformElement(arrayLiteral, data)

    final override fun visitArrayLiteral(
        arrayLiteral: CfirArrayLiteral,
        data: D,
    ): CfirStatement = transformArrayLiteral(arrayLiteral, data)

    open fun transformTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: D,
    ): CfirStatement = transformElement(tupleLiteral, data)

    final override fun visitTupleLiteral(
        tupleLiteral: CfirTupleLiteral,
        data: D,
    ): CfirStatement = transformTupleLiteral(tupleLiteral, data)

    open fun transformFunctionBodyOwner(
        functionBodyOwner: CfirFunctionBodyOwner,
        data: D,
    ): CfirFunctionBodyOwner = transformElement(functionBodyOwner, data)

    final override fun visitFunctionBodyOwner(
        functionBodyOwner: CfirFunctionBodyOwner,
        data: D,
    ): CfirFunctionBodyOwner = transformFunctionBodyOwner(functionBodyOwner, data)

    open fun transformIterationOwner(
        iterationOwner: CfirIterationOwner,
        data: D,
    ): CfirIterationOwner = transformElement(iterationOwner, data)

    final override fun visitIterationOwner(
        iterationOwner: CfirIterationOwner,
        data: D,
    ): CfirIterationOwner = transformIterationOwner(iterationOwner, data)

    open fun transformTargetElement(
        targetElement: CfirTargetElement,
        data: D,
    ): CfirTargetElement = transformElement(targetElement, data)

    final override fun visitTargetElement(
        targetElement: CfirTargetElement,
        data: D,
    ): CfirTargetElement = transformTargetElement(targetElement, data)

    open fun transformSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: D,
    ): CfirStatement = transformElement(spawnExpression, data)

    final override fun visitSpawnExpression(
        spawnExpression: CfirSpawnExpression,
        data: D,
    ): CfirStatement = transformSpawnExpression(spawnExpression, data)

    open fun transformSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: D,
    ): CfirStatement = transformElement(synchronizedExpression, data)

    final override fun visitSynchronizedExpression(
        synchronizedExpression: CfirSynchronizedExpression,
        data: D,
    ): CfirStatement = transformSynchronizedExpression(synchronizedExpression, data)

    open fun transformUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: D,
    ): CfirStatement = transformElement(unsafeExpression, data)

    final override fun visitUnsafeExpression(
        unsafeExpression: CfirUnsafeExpression,
        data: D,
    ): CfirStatement = transformUnsafeExpression(unsafeExpression, data)

    open fun transformQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: D,
    ): CfirStatement = transformElement(quoteExpression, data)

    final override fun visitQuoteExpression(
        quoteExpression: CfirQuoteExpression,
        data: D,
    ): CfirStatement = transformQuoteExpression(quoteExpression, data)

    open fun transformSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: D,
    ): CfirStatement = transformElement(subscriptExpression, data)

    final override fun visitSubscriptExpression(
        subscriptExpression: CfirSubscriptExpression,
        data: D,
    ): CfirStatement = transformSubscriptExpression(subscriptExpression, data)

    open fun transformDiagnosticHolder(
        diagnosticHolder: CfirDiagnosticHolder,
        data: D,
    ): CfirDiagnosticHolder = transformElement(diagnosticHolder, data)

    final override fun visitDiagnosticHolder(
        diagnosticHolder: CfirDiagnosticHolder,
        data: D,
    ): CfirDiagnosticHolder = transformDiagnosticHolder(diagnosticHolder, data)

    open fun transformErrorExpression(
        errorExpression: CfirErrorExpression,
        data: D,
    ): CfirStatement = transformElement(errorExpression, data)

    final override fun visitErrorExpression(
        errorExpression: CfirErrorExpression,
        data: D,
    ): CfirStatement = transformErrorExpression(errorExpression, data)

    open fun transformPattern(
        pattern: CfirPattern,
        data: D,
    ): CfirPattern = transformElement(pattern, data)

    final override fun visitPattern(
        pattern: CfirPattern,
        data: D,
    ): CfirPattern = transformPattern(pattern, data)

    open fun transformConstPattern(
        constPattern: CfirConstPattern,
        data: D,
    ): CfirPattern = transformElement(constPattern, data)

    final override fun visitConstPattern(
        constPattern: CfirConstPattern,
        data: D,
    ): CfirPattern = transformConstPattern(constPattern, data)

    open fun transformWildcardPattern(
        wildcardPattern: CfirWildcardPattern,
        data: D,
    ): CfirPattern = transformElement(wildcardPattern, data)

    final override fun visitWildcardPattern(
        wildcardPattern: CfirWildcardPattern,
        data: D,
    ): CfirPattern = transformWildcardPattern(wildcardPattern, data)

    open fun transformBindingPattern(
        bindingPattern: CfirBindingPattern,
        data: D,
    ): CfirPattern = transformElement(bindingPattern, data)

    final override fun visitBindingPattern(
        bindingPattern: CfirBindingPattern,
        data: D,
    ): CfirPattern = transformBindingPattern(bindingPattern, data)

    open fun transformVarOrEnumPattern(
        varOrEnumPattern: CfirVarOrEnumPattern,
        data: D,
    ): CfirPattern = transformElement(varOrEnumPattern, data)

    final override fun visitVarOrEnumPattern(
        varOrEnumPattern: CfirVarOrEnumPattern,
        data: D,
    ): CfirPattern = transformVarOrEnumPattern(varOrEnumPattern, data)

    open fun transformTuplePattern(
        tuplePattern: CfirTuplePattern,
        data: D,
    ): CfirPattern = transformElement(tuplePattern, data)

    final override fun visitTuplePattern(
        tuplePattern: CfirTuplePattern,
        data: D,
    ): CfirPattern = transformTuplePattern(tuplePattern, data)

    open fun transformEnumPattern(
        enumPattern: CfirEnumPattern,
        data: D,
    ): CfirPattern = transformElement(enumPattern, data)

    final override fun visitEnumPattern(
        enumPattern: CfirEnumPattern,
        data: D,
    ): CfirPattern = transformEnumPattern(enumPattern, data)

    open fun transformTypePattern(
        typePattern: CfirTypePattern,
        data: D,
    ): CfirPattern = transformElement(typePattern, data)

    final override fun visitTypePattern(
        typePattern: CfirTypePattern,
        data: D,
    ): CfirPattern = transformTypePattern(typePattern, data)

    open fun transformTypeRef(
        typeRef: CfirTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(typeRef, data)

    final override fun visitTypeRef(
        typeRef: CfirTypeRef,
        data: D,
    ): CfirTypeRef = transformTypeRef(typeRef, data)

    open fun transformResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(resolvedTypeRef, data)

    final override fun visitResolvedTypeRef(
        resolvedTypeRef: CfirResolvedTypeRef,
        data: D,
    ): CfirTypeRef = transformResolvedTypeRef(resolvedTypeRef, data)

    open fun transformUnresolvedTypeRef(
        unresolvedTypeRef: CfirUnresolvedTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(unresolvedTypeRef, data)

    final override fun visitUnresolvedTypeRef(
        unresolvedTypeRef: CfirUnresolvedTypeRef,
        data: D,
    ): CfirTypeRef = transformUnresolvedTypeRef(unresolvedTypeRef, data)

    open fun transformQualifierPart(
        qualifierPart: CfirQualifierPart,
        data: D,
    ): CfirQualifierPart = transformElement(qualifierPart, data)

    final override fun visitQualifierPart(
        qualifierPart: CfirQualifierPart,
        data: D,
    ): CfirQualifierPart = transformQualifierPart(qualifierPart, data)

    open fun transformParenthesizedTypeRef(
        parenthesizedTypeRef: CfirParenthesizedTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(parenthesizedTypeRef, data)

    final override fun visitParenthesizedTypeRef(
        parenthesizedTypeRef: CfirParenthesizedTypeRef,
        data: D,
    ): CfirTypeRef = transformParenthesizedTypeRef(parenthesizedTypeRef, data)

    open fun transformUserTypeRef(
        userTypeRef: CfirUserTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(userTypeRef, data)

    final override fun visitUserTypeRef(
        userTypeRef: CfirUserTypeRef,
        data: D,
    ): CfirTypeRef = transformUserTypeRef(userTypeRef, data)

    open fun transformBasicTypeRef(
        basicTypeRef: CfirBasicTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(basicTypeRef, data)

    final override fun visitBasicTypeRef(
        basicTypeRef: CfirBasicTypeRef,
        data: D,
    ): CfirTypeRef = transformBasicTypeRef(basicTypeRef, data)

    open fun transformImplicitTypeRef(
        implicitTypeRef: CfirImplicitTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(implicitTypeRef, data)

    final override fun visitImplicitTypeRef(
        implicitTypeRef: CfirImplicitTypeRef,
        data: D,
    ): CfirTypeRef = transformImplicitTypeRef(implicitTypeRef, data)

    open fun transformFunctionTypeRef(
        functionTypeRef: CfirFunctionTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(functionTypeRef, data)

    final override fun visitFunctionTypeRef(
        functionTypeRef: CfirFunctionTypeRef,
        data: D,
    ): CfirTypeRef = transformFunctionTypeRef(functionTypeRef, data)

    open fun transformOptionTypeRef(
        optionTypeRef: CfirOptionTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(optionTypeRef, data)

    final override fun visitOptionTypeRef(
        optionTypeRef: CfirOptionTypeRef,
        data: D,
    ): CfirTypeRef = transformOptionTypeRef(optionTypeRef, data)

    open fun transformTupleTypeRef(
        tupleTypeRef: CfirTupleTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(tupleTypeRef, data)

    final override fun visitTupleTypeRef(
        tupleTypeRef: CfirTupleTypeRef,
        data: D,
    ): CfirTypeRef = transformTupleTypeRef(tupleTypeRef, data)

    open fun transformVArrayTypeRef(
        vArrayTypeRef: CfirVArrayTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(vArrayTypeRef, data)

    final override fun visitVArrayTypeRef(
        vArrayTypeRef: CfirVArrayTypeRef,
        data: D,
    ): CfirTypeRef = transformVArrayTypeRef(vArrayTypeRef, data)

    open fun transformErrorTypeRef(
        errorTypeRef: CfirErrorTypeRef,
        data: D,
    ): CfirTypeRef = transformElement(errorTypeRef, data)

    final override fun visitErrorTypeRef(
        errorTypeRef: CfirErrorTypeRef,
        data: D,
    ): CfirTypeRef = transformErrorTypeRef(errorTypeRef, data)

    open fun transformReference(
        reference: CfirReference,
        data: D,
    ): CfirReference = transformElement(reference, data)

    final override fun visitReference(
        reference: CfirReference,
        data: D,
    ): CfirReference = transformReference(reference, data)

    open fun transformControlFlowGraphReference(
        controlFlowGraphReference: CfirControlFlowGraphReference,
        data: D,
    ): CfirReference = transformElement(controlFlowGraphReference, data)

    final override fun visitControlFlowGraphReference(
        controlFlowGraphReference: CfirControlFlowGraphReference,
        data: D,
    ): CfirReference = transformControlFlowGraphReference(controlFlowGraphReference, data)

    open fun transformNamedReference(
        namedReference: CfirNamedReference,
        data: D,
    ): CfirReference = transformElement(namedReference, data)

    final override fun visitNamedReference(
        namedReference: CfirNamedReference,
        data: D,
    ): CfirReference = transformNamedReference(namedReference, data)

    open fun transformResolvedNamedReference(
        resolvedNamedReference: CfirResolvedNamedReference,
        data: D,
    ): CfirReference = transformElement(resolvedNamedReference, data)

    final override fun visitResolvedNamedReference(
        resolvedNamedReference: CfirResolvedNamedReference,
        data: D,
    ): CfirReference = transformResolvedNamedReference(resolvedNamedReference, data)

    open fun transformResolvedBuiltinOperatorReference(
        resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference,
        data: D,
    ): CfirReference = transformElement(resolvedBuiltinOperatorReference, data)

    final override fun visitResolvedBuiltinOperatorReference(
        resolvedBuiltinOperatorReference: CfirResolvedBuiltinOperatorReference,
        data: D,
    ): CfirReference = transformResolvedBuiltinOperatorReference(resolvedBuiltinOperatorReference, data)

    open fun transformErrorReference(
        errorReference: CfirErrorReference,
        data: D,
    ): CfirReference = transformElement(errorReference, data)

    final override fun visitErrorReference(
        errorReference: CfirErrorReference,
        data: D,
    ): CfirReference = transformErrorReference(errorReference, data)
}
