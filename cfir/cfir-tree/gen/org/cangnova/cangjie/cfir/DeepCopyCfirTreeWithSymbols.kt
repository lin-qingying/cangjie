

// 本文件由生成器自动生成。参见 cfir/cfir-tree/tree-generator/Readme.md.
// 请勿手动修改。

package org.cangnova.cangjie.cfir

import org.cangnova.cangjie.cfir.declarations.impl.CfirAnonymousFunctionImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirClassImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirCodeFragmentImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirConstructedClassTypeParameterRefImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirConstructorImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirEnumConstructorImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirEnumImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirErrorFunctionImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirErrorNamedValueImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirErrorPrimaryConstructorImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirExtendImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirFieldVariableImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirFileImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirFinalizerImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirImportImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirInterfaceImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirInvalidDeclarationImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirMacroDeclarationImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirMacroExpansionDeclarationImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirMainFunctionImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirNamedFunctionImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirPackageDirectiveImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirPatternBindingVariableImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirPatternVariableImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirPrimaryConstructor
import org.cangnova.cangjie.cfir.declarations.impl.CfirPropertyAccessorImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirPropertyImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirResolvedDeclarationStatusImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirResolvedImportImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirResourceVariableImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirStructImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirTypeAliasImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirTypeParameterImpl
import org.cangnova.cangjie.cfir.declarations.impl.CfirValueParameterImpl
import org.cangnova.cangjie.cfir.expressions.CfirEmptyArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirResolvedArgumentList
import org.cangnova.cangjie.cfir.expressions.CfirResolvedArgumentListForErrorCall
import org.cangnova.cangjie.cfir.expressions.CfirResolvedArgumentListImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirAnnotationArgumentMappingImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirAnnotationCallImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirAnonymousFunctionExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirArgumentListImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirArrayCreationExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirArrayLiteralImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirAssignmentImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirAugmentedAssignmentImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirBinaryExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirBinaryOpImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirBlockImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirBreakExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirCallExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirCatchImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirComparisonExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirContinueExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirEmptyAnnotationArgumentMapping
import org.cangnova.cangjie.cfir.expressions.impl.CfirErrorExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirErrorResolvedQualifierImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirExpressionStub
import org.cangnova.cangjie.cfir.expressions.impl.CfirForInExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirFunctionArgumentImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirFunctionCallImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirHandleClauseImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirIfAvailableExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirIfExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirIncrementDecrementExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirInoutArgumentExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLazyBlockImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLazyExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLetPatternDestructorExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLetPatternExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLiteralExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirLoopExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirMatchBranchImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirMatchExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNamedAccessExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNamedArgumentExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeCatchImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeConditionMatchCaseImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeConditionMatchExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeMatchCaseImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeMatchExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirNativeTryExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirOptionalChainExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirOptionalExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirPerformExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirPointerExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirPrimitiveTypeExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirQualifiedAccessExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirQuoteExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirRangeExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirResolvedQualifierImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirResolvedSpawnExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirResumeExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirReturnExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirSpawnExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirStringInterpolationImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirSubscriptExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirSuperReceiverExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirSynchronizedExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirThrowExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirTryExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirTupleLiteralImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirTypeConversionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirTypeOperatorImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirUnaryExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirUnsafeExpressionImpl
import org.cangnova.cangjie.cfir.expressions.impl.CfirWildcardExpressionImpl
import org.cangnova.cangjie.cfir.impl.CfirFeaturesDirectiveImpl
import org.cangnova.cangjie.cfir.impl.CfirQualifierPartImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirBindingPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirCatchPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirCommandTypePatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirConstPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirEnumPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirExpressionPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirOrPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirTuplePatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirTypePatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirVarOrEnumPatternImpl
import org.cangnova.cangjie.cfir.patterns.impl.CfirWildcardPatternImpl
import org.cangnova.cangjie.cfir.references.CfirStubReference
import org.cangnova.cangjie.cfir.references.impl.CfirErrorNamedReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirErrorReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirNamedReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirNamedReferenceWithCandidateBaseImpl
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedBuiltinOperatorReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedErrorReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirResolvedNamedReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirSuperReferenceImpl
import org.cangnova.cangjie.cfir.references.impl.CfirThisReferenceImpl
import org.cangnova.cangjie.cfir.types.impl.CfirBasicTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirErrorTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirFunctionTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirImplicitTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirOptionTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirParenthesizedTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirResolvedTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirTupleTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirUserTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.CfirVArrayTypeRefImpl
import org.cangnova.cangjie.cfir.types.impl.ResolvedImplicitTypeRef
import org.cangnova.cangjie.cfir.visitors.CfirVisitor

/**
 * RAW initializer 深复制；未知运行时实现和缺失字段策略明确失败。metadata hooks 与树节点共享 source2clone。
 *
 * Auto-generated by [org.cangnova.cangjie.cfir.tree.generator.printer.DeepCopyCfirTreeWithSymbolsPrinter]
 */
@OptIn(CfirImplementationDetail::class)
class DeepCopyCfirTreeWithSymbols(
    private val context: CfirRawCopyContext,
) : CfirVisitor<CfirElement, Nothing?>() {
    init { context.state.attachCopier(::copyElement) }

    /** 只对一个 RAW root 执行 first pass、复制和 deferred-reference 完成。 */
    fun <E : CfirElement> copyRoot(source: E): E {
        return try {
            context.state.beginScan()
            scanOwned(source)
            context.state.beginCopy()
            val target = copyElement(source)
            context.state.finishReferences()
            @Suppress("UNCHECKED_CAST")
            target as E
        } catch (failure: Throwable) {
            context.state.fail()
            throw failure
        }
    }

    private fun copyElement(source: CfirElement): CfirElement {
        context.state.lookup(source)?.let { return it }
        context.validateRawNode(source)
        context.state.enterConstruction(source)
        return try {
            when (source.javaClass) {
                CfirOptionalExpressionImpl::class.java -> copyCfirOptionalExpressionImpl(source as CfirOptionalExpressionImpl)
                CfirOptionalChainExpressionImpl::class.java -> copyCfirOptionalChainExpressionImpl(source as CfirOptionalChainExpressionImpl)
                CfirIfAvailableExpressionImpl::class.java -> copyCfirIfAvailableExpressionImpl(source as CfirIfAvailableExpressionImpl)
                CfirFeaturesDirectiveImpl::class.java -> copyCfirFeaturesDirectiveImpl(source as CfirFeaturesDirectiveImpl)
                CfirPackageDirectiveImpl::class.java -> copyCfirPackageDirectiveImpl(source as CfirPackageDirectiveImpl)
                CfirImportImpl::class.java -> copyCfirImportImpl(source as CfirImportImpl)
                CfirResolvedImportImpl::class.java -> copyCfirResolvedImportImpl(source as CfirResolvedImportImpl)
                CfirFileImpl::class.java -> copyCfirFileImpl(source as CfirFileImpl)
                CfirCodeFragmentImpl::class.java -> copyCfirCodeFragmentImpl(source as CfirCodeFragmentImpl)
                CfirClassImpl::class.java -> copyCfirClassImpl(source as CfirClassImpl)
                CfirInterfaceImpl::class.java -> copyCfirInterfaceImpl(source as CfirInterfaceImpl)
                CfirStructImpl::class.java -> copyCfirStructImpl(source as CfirStructImpl)
                CfirEnumImpl::class.java -> copyCfirEnumImpl(source as CfirEnumImpl)
                CfirEnumConstructorImpl::class.java -> copyCfirEnumConstructorImpl(source as CfirEnumConstructorImpl)
                CfirExtendImpl::class.java -> copyCfirExtendImpl(source as CfirExtendImpl)
                CfirTypeAliasImpl::class.java -> copyCfirTypeAliasImpl(source as CfirTypeAliasImpl)
                CfirNamedFunctionImpl::class.java -> copyCfirNamedFunctionImpl(source as CfirNamedFunctionImpl)
                CfirMainFunctionImpl::class.java -> copyCfirMainFunctionImpl(source as CfirMainFunctionImpl)
                CfirMacroDeclarationImpl::class.java -> copyCfirMacroDeclarationImpl(source as CfirMacroDeclarationImpl)
                CfirFinalizerImpl::class.java -> copyCfirFinalizerImpl(source as CfirFinalizerImpl)
                CfirConstructorImpl::class.java -> copyCfirConstructorImpl(source as CfirConstructorImpl)
                CfirPrimaryConstructor::class.java -> copyCfirPrimaryConstructor(source as CfirPrimaryConstructor)
                CfirInvalidDeclarationImpl::class.java -> copyCfirInvalidDeclarationImpl(source as CfirInvalidDeclarationImpl)
                CfirMacroExpansionDeclarationImpl::class.java -> copyCfirMacroExpansionDeclarationImpl(source as CfirMacroExpansionDeclarationImpl)
                CfirPropertyImpl::class.java -> copyCfirPropertyImpl(source as CfirPropertyImpl)
                CfirPropertyAccessorImpl::class.java -> copyCfirPropertyAccessorImpl(source as CfirPropertyAccessorImpl)
                CfirFieldVariableImpl::class.java -> copyCfirFieldVariableImpl(source as CfirFieldVariableImpl)
                CfirResourceVariableImpl::class.java -> copyCfirResourceVariableImpl(source as CfirResourceVariableImpl)
                CfirPatternVariableImpl::class.java -> copyCfirPatternVariableImpl(source as CfirPatternVariableImpl)
                CfirPatternBindingVariableImpl::class.java -> copyCfirPatternBindingVariableImpl(source as CfirPatternBindingVariableImpl)
                CfirValueParameterImpl::class.java -> copyCfirValueParameterImpl(source as CfirValueParameterImpl)
                CfirTypeParameterImpl::class.java -> copyCfirTypeParameterImpl(source as CfirTypeParameterImpl)
                CfirConstructedClassTypeParameterRefImpl::class.java -> copyCfirConstructedClassTypeParameterRefImpl(source as CfirConstructedClassTypeParameterRefImpl)
                CfirExpressionStub::class.java -> copyCfirExpressionStub(source as CfirExpressionStub)
                CfirNativeMatchExpressionImpl::class.java -> copyCfirNativeMatchExpressionImpl(source as CfirNativeMatchExpressionImpl)
                CfirNativeMatchCaseImpl::class.java -> copyCfirNativeMatchCaseImpl(source as CfirNativeMatchCaseImpl)
                CfirNativeConditionMatchExpressionImpl::class.java -> copyCfirNativeConditionMatchExpressionImpl(source as CfirNativeConditionMatchExpressionImpl)
                CfirNativeConditionMatchCaseImpl::class.java -> copyCfirNativeConditionMatchCaseImpl(source as CfirNativeConditionMatchCaseImpl)
                CfirLetPatternDestructorExpressionImpl::class.java -> copyCfirLetPatternDestructorExpressionImpl(source as CfirLetPatternDestructorExpressionImpl)
                CfirNativeCatchImpl::class.java -> copyCfirNativeCatchImpl(source as CfirNativeCatchImpl)
                CfirNativeTryExpressionImpl::class.java -> copyCfirNativeTryExpressionImpl(source as CfirNativeTryExpressionImpl)
                CfirPrimitiveTypeExpressionImpl::class.java -> copyCfirPrimitiveTypeExpressionImpl(source as CfirPrimitiveTypeExpressionImpl)
                CfirWildcardExpressionImpl::class.java -> copyCfirWildcardExpressionImpl(source as CfirWildcardExpressionImpl)
                CfirFunctionArgumentImpl::class.java -> copyCfirFunctionArgumentImpl(source as CfirFunctionArgumentImpl)
                CfirCallExpressionImpl::class.java -> copyCfirCallExpressionImpl(source as CfirCallExpressionImpl)
                CfirUnaryExpressionImpl::class.java -> copyCfirUnaryExpressionImpl(source as CfirUnaryExpressionImpl)
                CfirBinaryExpressionImpl::class.java -> copyCfirBinaryExpressionImpl(source as CfirBinaryExpressionImpl)
                CfirArrayCreationExpressionImpl::class.java -> copyCfirArrayCreationExpressionImpl(source as CfirArrayCreationExpressionImpl)
                CfirPointerExpressionImpl::class.java -> copyCfirPointerExpressionImpl(source as CfirPointerExpressionImpl)
                CfirResolvedSpawnExpressionImpl::class.java -> copyCfirResolvedSpawnExpressionImpl(source as CfirResolvedSpawnExpressionImpl)
                CfirBlockImpl::class.java -> copyCfirBlockImpl(source as CfirBlockImpl)
                CfirLazyBlockImpl::class.java -> copyCfirLazyBlockImpl(source as CfirLazyBlockImpl)
                CfirLazyExpressionImpl::class.java -> copyCfirLazyExpressionImpl(source as CfirLazyExpressionImpl)
                CfirLiteralExpressionImpl::class.java -> copyCfirLiteralExpressionImpl(source as CfirLiteralExpressionImpl)
                CfirStringInterpolationImpl::class.java -> copyCfirStringInterpolationImpl(source as CfirStringInterpolationImpl)
                CfirNamedReferenceWithCandidateBaseImpl::class.java -> copyCfirNamedReferenceWithCandidateBaseImpl(source as CfirNamedReferenceWithCandidateBaseImpl)
                CfirErrorPrimaryConstructorImpl::class.java -> copyCfirErrorPrimaryConstructorImpl(source as CfirErrorPrimaryConstructorImpl)
                CfirFunctionCallImpl::class.java -> copyCfirFunctionCallImpl(source as CfirFunctionCallImpl)
                CfirIncrementDecrementExpressionImpl::class.java -> copyCfirIncrementDecrementExpressionImpl(source as CfirIncrementDecrementExpressionImpl)
                CfirErrorNamedReferenceImpl::class.java -> copyCfirErrorNamedReferenceImpl(source as CfirErrorNamedReferenceImpl)
                CfirArgumentListImpl::class.java -> copyCfirArgumentListImpl(source as CfirArgumentListImpl)
                CfirInoutArgumentExpressionImpl::class.java -> copyCfirInoutArgumentExpressionImpl(source as CfirInoutArgumentExpressionImpl)
                CfirNamedArgumentExpressionImpl::class.java -> copyCfirNamedArgumentExpressionImpl(source as CfirNamedArgumentExpressionImpl)
                CfirAnnotationCallImpl::class.java -> copyCfirAnnotationCallImpl(source as CfirAnnotationCallImpl)
                CfirSuperReferenceImpl::class.java -> copyCfirSuperReferenceImpl(source as CfirSuperReferenceImpl)
                CfirThisReferenceImpl::class.java -> copyCfirThisReferenceImpl(source as CfirThisReferenceImpl)
                CfirResolvedQualifierImpl::class.java -> copyCfirResolvedQualifierImpl(source as CfirResolvedQualifierImpl)
                CfirErrorResolvedQualifierImpl::class.java -> copyCfirErrorResolvedQualifierImpl(source as CfirErrorResolvedQualifierImpl)
                CfirNamedAccessExpressionImpl::class.java -> copyCfirNamedAccessExpressionImpl(source as CfirNamedAccessExpressionImpl)
                CfirQualifiedAccessExpressionImpl::class.java -> copyCfirQualifiedAccessExpressionImpl(source as CfirQualifiedAccessExpressionImpl)
                CfirSuperReceiverExpressionImpl::class.java -> copyCfirSuperReceiverExpressionImpl(source as CfirSuperReceiverExpressionImpl)
                CfirErrorFunctionImpl::class.java -> copyCfirErrorFunctionImpl(source as CfirErrorFunctionImpl)
                CfirErrorNamedValueImpl::class.java -> copyCfirErrorNamedValueImpl(source as CfirErrorNamedValueImpl)
                CfirAssignmentImpl::class.java -> copyCfirAssignmentImpl(source as CfirAssignmentImpl)
                CfirAugmentedAssignmentImpl::class.java -> copyCfirAugmentedAssignmentImpl(source as CfirAugmentedAssignmentImpl)
                CfirBinaryOpImpl::class.java -> copyCfirBinaryOpImpl(source as CfirBinaryOpImpl)
                CfirComparisonExpressionImpl::class.java -> copyCfirComparisonExpressionImpl(source as CfirComparisonExpressionImpl)
                CfirTypeOperatorImpl::class.java -> copyCfirTypeOperatorImpl(source as CfirTypeOperatorImpl)
                CfirTypeConversionImpl::class.java -> copyCfirTypeConversionImpl(source as CfirTypeConversionImpl)
                CfirLetPatternExpressionImpl::class.java -> copyCfirLetPatternExpressionImpl(source as CfirLetPatternExpressionImpl)
                CfirIfExpressionImpl::class.java -> copyCfirIfExpressionImpl(source as CfirIfExpressionImpl)
                CfirMatchExpressionImpl::class.java -> copyCfirMatchExpressionImpl(source as CfirMatchExpressionImpl)
                CfirOrPatternImpl::class.java -> copyCfirOrPatternImpl(source as CfirOrPatternImpl)
                CfirExpressionPatternImpl::class.java -> copyCfirExpressionPatternImpl(source as CfirExpressionPatternImpl)
                CfirMatchBranchImpl::class.java -> copyCfirMatchBranchImpl(source as CfirMatchBranchImpl)
                CfirCatchPatternImpl::class.java -> copyCfirCatchPatternImpl(source as CfirCatchPatternImpl)
                CfirCatchImpl::class.java -> copyCfirCatchImpl(source as CfirCatchImpl)
                CfirCommandTypePatternImpl::class.java -> copyCfirCommandTypePatternImpl(source as CfirCommandTypePatternImpl)
                CfirHandleClauseImpl::class.java -> copyCfirHandleClauseImpl(source as CfirHandleClauseImpl)
                CfirLoopExpressionImpl::class.java -> copyCfirLoopExpressionImpl(source as CfirLoopExpressionImpl)
                CfirForInExpressionImpl::class.java -> copyCfirForInExpressionImpl(source as CfirForInExpressionImpl)
                CfirTryExpressionImpl::class.java -> copyCfirTryExpressionImpl(source as CfirTryExpressionImpl)
                CfirThrowExpressionImpl::class.java -> copyCfirThrowExpressionImpl(source as CfirThrowExpressionImpl)
                CfirResolvedDeclarationStatusImpl::class.java -> copyCfirResolvedDeclarationStatusImpl(source as CfirResolvedDeclarationStatusImpl)
                CfirPerformExpressionImpl::class.java -> copyCfirPerformExpressionImpl(source as CfirPerformExpressionImpl)
                CfirResumeExpressionImpl::class.java -> copyCfirResumeExpressionImpl(source as CfirResumeExpressionImpl)
                CfirReturnExpressionImpl::class.java -> copyCfirReturnExpressionImpl(source as CfirReturnExpressionImpl)
                CfirBreakExpressionImpl::class.java -> copyCfirBreakExpressionImpl(source as CfirBreakExpressionImpl)
                CfirContinueExpressionImpl::class.java -> copyCfirContinueExpressionImpl(source as CfirContinueExpressionImpl)
                CfirAnonymousFunctionImpl::class.java -> copyCfirAnonymousFunctionImpl(source as CfirAnonymousFunctionImpl)
                CfirResolvedErrorReferenceImpl::class.java -> copyCfirResolvedErrorReferenceImpl(source as CfirResolvedErrorReferenceImpl)
                CfirAnonymousFunctionExpressionImpl::class.java -> copyCfirAnonymousFunctionExpressionImpl(source as CfirAnonymousFunctionExpressionImpl)
                CfirRangeExpressionImpl::class.java -> copyCfirRangeExpressionImpl(source as CfirRangeExpressionImpl)
                CfirArrayLiteralImpl::class.java -> copyCfirArrayLiteralImpl(source as CfirArrayLiteralImpl)
                CfirTupleLiteralImpl::class.java -> copyCfirTupleLiteralImpl(source as CfirTupleLiteralImpl)
                CfirSpawnExpressionImpl::class.java -> copyCfirSpawnExpressionImpl(source as CfirSpawnExpressionImpl)
                CfirSynchronizedExpressionImpl::class.java -> copyCfirSynchronizedExpressionImpl(source as CfirSynchronizedExpressionImpl)
                CfirUnsafeExpressionImpl::class.java -> copyCfirUnsafeExpressionImpl(source as CfirUnsafeExpressionImpl)
                CfirQuoteExpressionImpl::class.java -> copyCfirQuoteExpressionImpl(source as CfirQuoteExpressionImpl)
                CfirSubscriptExpressionImpl::class.java -> copyCfirSubscriptExpressionImpl(source as CfirSubscriptExpressionImpl)
                CfirErrorExpressionImpl::class.java -> copyCfirErrorExpressionImpl(source as CfirErrorExpressionImpl)
                CfirConstPatternImpl::class.java -> copyCfirConstPatternImpl(source as CfirConstPatternImpl)
                CfirWildcardPatternImpl::class.java -> copyCfirWildcardPatternImpl(source as CfirWildcardPatternImpl)
                CfirBindingPatternImpl::class.java -> copyCfirBindingPatternImpl(source as CfirBindingPatternImpl)
                CfirVarOrEnumPatternImpl::class.java -> copyCfirVarOrEnumPatternImpl(source as CfirVarOrEnumPatternImpl)
                CfirTuplePatternImpl::class.java -> copyCfirTuplePatternImpl(source as CfirTuplePatternImpl)
                CfirEnumPatternImpl::class.java -> copyCfirEnumPatternImpl(source as CfirEnumPatternImpl)
                CfirTypePatternImpl::class.java -> copyCfirTypePatternImpl(source as CfirTypePatternImpl)
                CfirResolvedTypeRefImpl::class.java -> copyCfirResolvedTypeRefImpl(source as CfirResolvedTypeRefImpl)
                CfirQualifierPartImpl::class.java -> copyCfirQualifierPartImpl(source as CfirQualifierPartImpl)
                CfirParenthesizedTypeRefImpl::class.java -> copyCfirParenthesizedTypeRefImpl(source as CfirParenthesizedTypeRefImpl)
                CfirUserTypeRefImpl::class.java -> copyCfirUserTypeRefImpl(source as CfirUserTypeRefImpl)
                CfirBasicTypeRefImpl::class.java -> copyCfirBasicTypeRefImpl(source as CfirBasicTypeRefImpl)
                CfirImplicitTypeRefImpl::class.java -> copyCfirImplicitTypeRefImpl(source as CfirImplicitTypeRefImpl)
                CfirFunctionTypeRefImpl::class.java -> copyCfirFunctionTypeRefImpl(source as CfirFunctionTypeRefImpl)
                CfirOptionTypeRefImpl::class.java -> copyCfirOptionTypeRefImpl(source as CfirOptionTypeRefImpl)
                CfirTupleTypeRefImpl::class.java -> copyCfirTupleTypeRefImpl(source as CfirTupleTypeRefImpl)
                CfirVArrayTypeRefImpl::class.java -> copyCfirVArrayTypeRefImpl(source as CfirVArrayTypeRefImpl)
                CfirErrorTypeRefImpl::class.java -> copyCfirErrorTypeRefImpl(source as CfirErrorTypeRefImpl)
                CfirNamedReferenceImpl::class.java -> copyCfirNamedReferenceImpl(source as CfirNamedReferenceImpl)
                CfirResolvedNamedReferenceImpl::class.java -> copyCfirResolvedNamedReferenceImpl(source as CfirResolvedNamedReferenceImpl)
                CfirResolvedBuiltinOperatorReferenceImpl::class.java -> copyCfirResolvedBuiltinOperatorReferenceImpl(source as CfirResolvedBuiltinOperatorReferenceImpl)
                CfirErrorReferenceImpl::class.java -> copyCfirErrorReferenceImpl(source as CfirErrorReferenceImpl)
                ResolvedImplicitTypeRef::class.java -> recordExternal(source, context.resolvedImplicitTypeRef(source as ResolvedImplicitTypeRef))
                CfirDeclarationStatusImpl::class.java -> recordExternal(source, context.status(source as CfirDeclarationStatusImpl))
                CfirEmptyArgumentList::class.java -> recordExternal(source, context.emptyArgumentList(source as CfirEmptyArgumentList))
                CfirResolvedArgumentListImpl::class.java -> recordExternal(source, context.resolvedArgumentList(source as CfirResolvedArgumentListImpl))
                CfirResolvedArgumentListForErrorCall::class.java -> recordExternal(source, context.resolvedArgumentList(source as CfirResolvedArgumentListForErrorCall))
                CfirAnnotationArgumentMappingImpl::class.java -> recordExternal(source, context.annotationMapping(source as CfirAnnotationArgumentMappingImpl))
                CfirEmptyAnnotationArgumentMapping::class.java -> recordExternal(source, context.annotationMapping(source as CfirEmptyAnnotationArgumentMapping))
                CfirStubReference::class.java -> {
                    context.state.allowSharedImmutable(source)
                    recordExternal(source, source)
                }
                else -> error("Unknown RAW CFIR implementation: ${source.javaClass.name}")
            }
        } finally { context.state.leaveConstruction(source) }
    }

    private fun recordExternal(source: CfirElement, target: CfirElement): CfirElement {
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanOwned(source: CfirElement) {
        if (!context.state.registerOwnedElement(source)) return
        context.validateRawNode(source)
        when (source.javaClass) {
            CfirOptionalExpressionImpl::class.java -> scanCfirOptionalExpressionImpl(source as CfirOptionalExpressionImpl)
            CfirOptionalChainExpressionImpl::class.java -> scanCfirOptionalChainExpressionImpl(source as CfirOptionalChainExpressionImpl)
            CfirIfAvailableExpressionImpl::class.java -> scanCfirIfAvailableExpressionImpl(source as CfirIfAvailableExpressionImpl)
            CfirFeaturesDirectiveImpl::class.java -> scanCfirFeaturesDirectiveImpl(source as CfirFeaturesDirectiveImpl)
            CfirPackageDirectiveImpl::class.java -> scanCfirPackageDirectiveImpl(source as CfirPackageDirectiveImpl)
            CfirImportImpl::class.java -> scanCfirImportImpl(source as CfirImportImpl)
            CfirResolvedImportImpl::class.java -> scanCfirResolvedImportImpl(source as CfirResolvedImportImpl)
            CfirFileImpl::class.java -> scanCfirFileImpl(source as CfirFileImpl)
            CfirCodeFragmentImpl::class.java -> scanCfirCodeFragmentImpl(source as CfirCodeFragmentImpl)
            CfirClassImpl::class.java -> scanCfirClassImpl(source as CfirClassImpl)
            CfirInterfaceImpl::class.java -> scanCfirInterfaceImpl(source as CfirInterfaceImpl)
            CfirStructImpl::class.java -> scanCfirStructImpl(source as CfirStructImpl)
            CfirEnumImpl::class.java -> scanCfirEnumImpl(source as CfirEnumImpl)
            CfirEnumConstructorImpl::class.java -> scanCfirEnumConstructorImpl(source as CfirEnumConstructorImpl)
            CfirExtendImpl::class.java -> scanCfirExtendImpl(source as CfirExtendImpl)
            CfirTypeAliasImpl::class.java -> scanCfirTypeAliasImpl(source as CfirTypeAliasImpl)
            CfirNamedFunctionImpl::class.java -> scanCfirNamedFunctionImpl(source as CfirNamedFunctionImpl)
            CfirMainFunctionImpl::class.java -> scanCfirMainFunctionImpl(source as CfirMainFunctionImpl)
            CfirMacroDeclarationImpl::class.java -> scanCfirMacroDeclarationImpl(source as CfirMacroDeclarationImpl)
            CfirFinalizerImpl::class.java -> scanCfirFinalizerImpl(source as CfirFinalizerImpl)
            CfirConstructorImpl::class.java -> scanCfirConstructorImpl(source as CfirConstructorImpl)
            CfirPrimaryConstructor::class.java -> scanCfirPrimaryConstructor(source as CfirPrimaryConstructor)
            CfirInvalidDeclarationImpl::class.java -> scanCfirInvalidDeclarationImpl(source as CfirInvalidDeclarationImpl)
            CfirMacroExpansionDeclarationImpl::class.java -> scanCfirMacroExpansionDeclarationImpl(source as CfirMacroExpansionDeclarationImpl)
            CfirPropertyImpl::class.java -> scanCfirPropertyImpl(source as CfirPropertyImpl)
            CfirPropertyAccessorImpl::class.java -> scanCfirPropertyAccessorImpl(source as CfirPropertyAccessorImpl)
            CfirFieldVariableImpl::class.java -> scanCfirFieldVariableImpl(source as CfirFieldVariableImpl)
            CfirResourceVariableImpl::class.java -> scanCfirResourceVariableImpl(source as CfirResourceVariableImpl)
            CfirPatternVariableImpl::class.java -> scanCfirPatternVariableImpl(source as CfirPatternVariableImpl)
            CfirPatternBindingVariableImpl::class.java -> scanCfirPatternBindingVariableImpl(source as CfirPatternBindingVariableImpl)
            CfirValueParameterImpl::class.java -> scanCfirValueParameterImpl(source as CfirValueParameterImpl)
            CfirTypeParameterImpl::class.java -> scanCfirTypeParameterImpl(source as CfirTypeParameterImpl)
            CfirConstructedClassTypeParameterRefImpl::class.java -> scanCfirConstructedClassTypeParameterRefImpl(source as CfirConstructedClassTypeParameterRefImpl)
            CfirExpressionStub::class.java -> scanCfirExpressionStub(source as CfirExpressionStub)
            CfirNativeMatchExpressionImpl::class.java -> scanCfirNativeMatchExpressionImpl(source as CfirNativeMatchExpressionImpl)
            CfirNativeMatchCaseImpl::class.java -> scanCfirNativeMatchCaseImpl(source as CfirNativeMatchCaseImpl)
            CfirNativeConditionMatchExpressionImpl::class.java -> scanCfirNativeConditionMatchExpressionImpl(source as CfirNativeConditionMatchExpressionImpl)
            CfirNativeConditionMatchCaseImpl::class.java -> scanCfirNativeConditionMatchCaseImpl(source as CfirNativeConditionMatchCaseImpl)
            CfirLetPatternDestructorExpressionImpl::class.java -> scanCfirLetPatternDestructorExpressionImpl(source as CfirLetPatternDestructorExpressionImpl)
            CfirNativeCatchImpl::class.java -> scanCfirNativeCatchImpl(source as CfirNativeCatchImpl)
            CfirNativeTryExpressionImpl::class.java -> scanCfirNativeTryExpressionImpl(source as CfirNativeTryExpressionImpl)
            CfirPrimitiveTypeExpressionImpl::class.java -> scanCfirPrimitiveTypeExpressionImpl(source as CfirPrimitiveTypeExpressionImpl)
            CfirWildcardExpressionImpl::class.java -> scanCfirWildcardExpressionImpl(source as CfirWildcardExpressionImpl)
            CfirFunctionArgumentImpl::class.java -> scanCfirFunctionArgumentImpl(source as CfirFunctionArgumentImpl)
            CfirCallExpressionImpl::class.java -> scanCfirCallExpressionImpl(source as CfirCallExpressionImpl)
            CfirUnaryExpressionImpl::class.java -> scanCfirUnaryExpressionImpl(source as CfirUnaryExpressionImpl)
            CfirBinaryExpressionImpl::class.java -> scanCfirBinaryExpressionImpl(source as CfirBinaryExpressionImpl)
            CfirArrayCreationExpressionImpl::class.java -> scanCfirArrayCreationExpressionImpl(source as CfirArrayCreationExpressionImpl)
            CfirPointerExpressionImpl::class.java -> scanCfirPointerExpressionImpl(source as CfirPointerExpressionImpl)
            CfirResolvedSpawnExpressionImpl::class.java -> scanCfirResolvedSpawnExpressionImpl(source as CfirResolvedSpawnExpressionImpl)
            CfirBlockImpl::class.java -> scanCfirBlockImpl(source as CfirBlockImpl)
            CfirLazyBlockImpl::class.java -> scanCfirLazyBlockImpl(source as CfirLazyBlockImpl)
            CfirLazyExpressionImpl::class.java -> scanCfirLazyExpressionImpl(source as CfirLazyExpressionImpl)
            CfirLiteralExpressionImpl::class.java -> scanCfirLiteralExpressionImpl(source as CfirLiteralExpressionImpl)
            CfirStringInterpolationImpl::class.java -> scanCfirStringInterpolationImpl(source as CfirStringInterpolationImpl)
            CfirNamedReferenceWithCandidateBaseImpl::class.java -> scanCfirNamedReferenceWithCandidateBaseImpl(source as CfirNamedReferenceWithCandidateBaseImpl)
            CfirErrorPrimaryConstructorImpl::class.java -> scanCfirErrorPrimaryConstructorImpl(source as CfirErrorPrimaryConstructorImpl)
            CfirFunctionCallImpl::class.java -> scanCfirFunctionCallImpl(source as CfirFunctionCallImpl)
            CfirIncrementDecrementExpressionImpl::class.java -> scanCfirIncrementDecrementExpressionImpl(source as CfirIncrementDecrementExpressionImpl)
            CfirErrorNamedReferenceImpl::class.java -> scanCfirErrorNamedReferenceImpl(source as CfirErrorNamedReferenceImpl)
            CfirArgumentListImpl::class.java -> scanCfirArgumentListImpl(source as CfirArgumentListImpl)
            CfirInoutArgumentExpressionImpl::class.java -> scanCfirInoutArgumentExpressionImpl(source as CfirInoutArgumentExpressionImpl)
            CfirNamedArgumentExpressionImpl::class.java -> scanCfirNamedArgumentExpressionImpl(source as CfirNamedArgumentExpressionImpl)
            CfirAnnotationCallImpl::class.java -> scanCfirAnnotationCallImpl(source as CfirAnnotationCallImpl)
            CfirSuperReferenceImpl::class.java -> scanCfirSuperReferenceImpl(source as CfirSuperReferenceImpl)
            CfirThisReferenceImpl::class.java -> scanCfirThisReferenceImpl(source as CfirThisReferenceImpl)
            CfirResolvedQualifierImpl::class.java -> scanCfirResolvedQualifierImpl(source as CfirResolvedQualifierImpl)
            CfirErrorResolvedQualifierImpl::class.java -> scanCfirErrorResolvedQualifierImpl(source as CfirErrorResolvedQualifierImpl)
            CfirNamedAccessExpressionImpl::class.java -> scanCfirNamedAccessExpressionImpl(source as CfirNamedAccessExpressionImpl)
            CfirQualifiedAccessExpressionImpl::class.java -> scanCfirQualifiedAccessExpressionImpl(source as CfirQualifiedAccessExpressionImpl)
            CfirSuperReceiverExpressionImpl::class.java -> scanCfirSuperReceiverExpressionImpl(source as CfirSuperReceiverExpressionImpl)
            CfirErrorFunctionImpl::class.java -> scanCfirErrorFunctionImpl(source as CfirErrorFunctionImpl)
            CfirErrorNamedValueImpl::class.java -> scanCfirErrorNamedValueImpl(source as CfirErrorNamedValueImpl)
            CfirAssignmentImpl::class.java -> scanCfirAssignmentImpl(source as CfirAssignmentImpl)
            CfirAugmentedAssignmentImpl::class.java -> scanCfirAugmentedAssignmentImpl(source as CfirAugmentedAssignmentImpl)
            CfirBinaryOpImpl::class.java -> scanCfirBinaryOpImpl(source as CfirBinaryOpImpl)
            CfirComparisonExpressionImpl::class.java -> scanCfirComparisonExpressionImpl(source as CfirComparisonExpressionImpl)
            CfirTypeOperatorImpl::class.java -> scanCfirTypeOperatorImpl(source as CfirTypeOperatorImpl)
            CfirTypeConversionImpl::class.java -> scanCfirTypeConversionImpl(source as CfirTypeConversionImpl)
            CfirLetPatternExpressionImpl::class.java -> scanCfirLetPatternExpressionImpl(source as CfirLetPatternExpressionImpl)
            CfirIfExpressionImpl::class.java -> scanCfirIfExpressionImpl(source as CfirIfExpressionImpl)
            CfirMatchExpressionImpl::class.java -> scanCfirMatchExpressionImpl(source as CfirMatchExpressionImpl)
            CfirOrPatternImpl::class.java -> scanCfirOrPatternImpl(source as CfirOrPatternImpl)
            CfirExpressionPatternImpl::class.java -> scanCfirExpressionPatternImpl(source as CfirExpressionPatternImpl)
            CfirMatchBranchImpl::class.java -> scanCfirMatchBranchImpl(source as CfirMatchBranchImpl)
            CfirCatchPatternImpl::class.java -> scanCfirCatchPatternImpl(source as CfirCatchPatternImpl)
            CfirCatchImpl::class.java -> scanCfirCatchImpl(source as CfirCatchImpl)
            CfirCommandTypePatternImpl::class.java -> scanCfirCommandTypePatternImpl(source as CfirCommandTypePatternImpl)
            CfirHandleClauseImpl::class.java -> scanCfirHandleClauseImpl(source as CfirHandleClauseImpl)
            CfirLoopExpressionImpl::class.java -> scanCfirLoopExpressionImpl(source as CfirLoopExpressionImpl)
            CfirForInExpressionImpl::class.java -> scanCfirForInExpressionImpl(source as CfirForInExpressionImpl)
            CfirTryExpressionImpl::class.java -> scanCfirTryExpressionImpl(source as CfirTryExpressionImpl)
            CfirThrowExpressionImpl::class.java -> scanCfirThrowExpressionImpl(source as CfirThrowExpressionImpl)
            CfirResolvedDeclarationStatusImpl::class.java -> scanCfirResolvedDeclarationStatusImpl(source as CfirResolvedDeclarationStatusImpl)
            CfirPerformExpressionImpl::class.java -> scanCfirPerformExpressionImpl(source as CfirPerformExpressionImpl)
            CfirResumeExpressionImpl::class.java -> scanCfirResumeExpressionImpl(source as CfirResumeExpressionImpl)
            CfirReturnExpressionImpl::class.java -> scanCfirReturnExpressionImpl(source as CfirReturnExpressionImpl)
            CfirBreakExpressionImpl::class.java -> scanCfirBreakExpressionImpl(source as CfirBreakExpressionImpl)
            CfirContinueExpressionImpl::class.java -> scanCfirContinueExpressionImpl(source as CfirContinueExpressionImpl)
            CfirAnonymousFunctionImpl::class.java -> scanCfirAnonymousFunctionImpl(source as CfirAnonymousFunctionImpl)
            CfirResolvedErrorReferenceImpl::class.java -> scanCfirResolvedErrorReferenceImpl(source as CfirResolvedErrorReferenceImpl)
            CfirAnonymousFunctionExpressionImpl::class.java -> scanCfirAnonymousFunctionExpressionImpl(source as CfirAnonymousFunctionExpressionImpl)
            CfirRangeExpressionImpl::class.java -> scanCfirRangeExpressionImpl(source as CfirRangeExpressionImpl)
            CfirArrayLiteralImpl::class.java -> scanCfirArrayLiteralImpl(source as CfirArrayLiteralImpl)
            CfirTupleLiteralImpl::class.java -> scanCfirTupleLiteralImpl(source as CfirTupleLiteralImpl)
            CfirSpawnExpressionImpl::class.java -> scanCfirSpawnExpressionImpl(source as CfirSpawnExpressionImpl)
            CfirSynchronizedExpressionImpl::class.java -> scanCfirSynchronizedExpressionImpl(source as CfirSynchronizedExpressionImpl)
            CfirUnsafeExpressionImpl::class.java -> scanCfirUnsafeExpressionImpl(source as CfirUnsafeExpressionImpl)
            CfirQuoteExpressionImpl::class.java -> scanCfirQuoteExpressionImpl(source as CfirQuoteExpressionImpl)
            CfirSubscriptExpressionImpl::class.java -> scanCfirSubscriptExpressionImpl(source as CfirSubscriptExpressionImpl)
            CfirErrorExpressionImpl::class.java -> scanCfirErrorExpressionImpl(source as CfirErrorExpressionImpl)
            CfirConstPatternImpl::class.java -> scanCfirConstPatternImpl(source as CfirConstPatternImpl)
            CfirWildcardPatternImpl::class.java -> scanCfirWildcardPatternImpl(source as CfirWildcardPatternImpl)
            CfirBindingPatternImpl::class.java -> scanCfirBindingPatternImpl(source as CfirBindingPatternImpl)
            CfirVarOrEnumPatternImpl::class.java -> scanCfirVarOrEnumPatternImpl(source as CfirVarOrEnumPatternImpl)
            CfirTuplePatternImpl::class.java -> scanCfirTuplePatternImpl(source as CfirTuplePatternImpl)
            CfirEnumPatternImpl::class.java -> scanCfirEnumPatternImpl(source as CfirEnumPatternImpl)
            CfirTypePatternImpl::class.java -> scanCfirTypePatternImpl(source as CfirTypePatternImpl)
            CfirResolvedTypeRefImpl::class.java -> scanCfirResolvedTypeRefImpl(source as CfirResolvedTypeRefImpl)
            CfirQualifierPartImpl::class.java -> scanCfirQualifierPartImpl(source as CfirQualifierPartImpl)
            CfirParenthesizedTypeRefImpl::class.java -> scanCfirParenthesizedTypeRefImpl(source as CfirParenthesizedTypeRefImpl)
            CfirUserTypeRefImpl::class.java -> scanCfirUserTypeRefImpl(source as CfirUserTypeRefImpl)
            CfirBasicTypeRefImpl::class.java -> scanCfirBasicTypeRefImpl(source as CfirBasicTypeRefImpl)
            CfirImplicitTypeRefImpl::class.java -> scanCfirImplicitTypeRefImpl(source as CfirImplicitTypeRefImpl)
            CfirFunctionTypeRefImpl::class.java -> scanCfirFunctionTypeRefImpl(source as CfirFunctionTypeRefImpl)
            CfirOptionTypeRefImpl::class.java -> scanCfirOptionTypeRefImpl(source as CfirOptionTypeRefImpl)
            CfirTupleTypeRefImpl::class.java -> scanCfirTupleTypeRefImpl(source as CfirTupleTypeRefImpl)
            CfirVArrayTypeRefImpl::class.java -> scanCfirVArrayTypeRefImpl(source as CfirVArrayTypeRefImpl)
            CfirErrorTypeRefImpl::class.java -> scanCfirErrorTypeRefImpl(source as CfirErrorTypeRefImpl)
            CfirNamedReferenceImpl::class.java -> scanCfirNamedReferenceImpl(source as CfirNamedReferenceImpl)
            CfirResolvedNamedReferenceImpl::class.java -> scanCfirResolvedNamedReferenceImpl(source as CfirResolvedNamedReferenceImpl)
            CfirResolvedBuiltinOperatorReferenceImpl::class.java -> scanCfirResolvedBuiltinOperatorReferenceImpl(source as CfirResolvedBuiltinOperatorReferenceImpl)
            CfirErrorReferenceImpl::class.java -> scanCfirErrorReferenceImpl(source as CfirErrorReferenceImpl)
            ResolvedImplicitTypeRef::class.java -> scanOwned((source as ResolvedImplicitTypeRef).typeRef)
            CfirDeclarationStatusImpl::class.java -> context.collectOwnedMetadata(CfirRawCopyMetadataKind.STATUS, source, ::scanOwned)
            CfirEmptyArgumentList::class.java -> Unit
            CfirResolvedArgumentListImpl::class.java -> {
                val list = source as CfirResolvedArgumentList
                list.originalArgumentList?.let(::scanOwned)
                list.mappingIncludingContextArguments.keys.forEach(::scanOwned)
            }
            CfirResolvedArgumentListForErrorCall::class.java -> {
                val list = source as CfirResolvedArgumentList
                list.originalArgumentList?.let(::scanOwned)
                list.mappingIncludingContextArguments.keys.forEach(::scanOwned)
            }
            CfirAnnotationArgumentMappingImpl::class.java -> (source as CfirAnnotationArgumentMappingImpl).mapping.values.forEach(::scanOwned)
            CfirEmptyAnnotationArgumentMapping::class.java -> (source as CfirEmptyAnnotationArgumentMapping).mapping.values.forEach(::scanOwned)
            CfirStubReference::class.java -> Unit
            else -> error("Unknown RAW CFIR implementation during first pass: ${source.javaClass.name}")
        }
    }

    private fun copyCfirOptionalExpressionImpl(source: CfirOptionalExpressionImpl): CfirOptionalExpressionImpl {
        val target = CfirOptionalExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            expression = context.state.copyOwned(source.expression),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirOptionalExpressionImpl(source: CfirOptionalExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.expression)
    }

    private fun copyCfirOptionalChainExpressionImpl(source: CfirOptionalChainExpressionImpl): CfirOptionalChainExpressionImpl {
        val target = CfirOptionalChainExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            expression = context.state.copyOwned(source.expression),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirOptionalChainExpressionImpl(source: CfirOptionalChainExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.expression)
    }

    private fun copyCfirIfAvailableExpressionImpl(source: CfirIfAvailableExpressionImpl): CfirIfAvailableExpressionImpl {
        val target = CfirIfAvailableExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            conditionName = context.name(source.conditionName),
            conditionArgumentSource = source.conditionArgumentSource?.let { value -> context.source(value) },
            conditionNameSource = source.conditionNameSource?.let { value -> context.source(value) },
            condition = source.condition?.let { value -> context.state.copyOwned(value) },
            thenBranch = context.state.copyOwned(source.thenBranch),
            elseBranch = context.state.copyOwned(source.elseBranch),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirIfAvailableExpressionImpl(source: CfirIfAvailableExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.conditionName, ::scanOwned)
        source.conditionArgumentSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.conditionNameSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.condition?.let(::scanOwned)
        scanOwned(source.thenBranch)
        scanOwned(source.elseBranch)
    }

    private fun copyCfirFeaturesDirectiveImpl(source: CfirFeaturesDirectiveImpl): CfirFeaturesDirectiveImpl {
        val target = CfirFeaturesDirectiveImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            featureIds = source.featureIds.mapTo(mutableListOf()) { value -> value },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFeaturesDirectiveImpl(source: CfirFeaturesDirectiveImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.featureIds.forEach { value ->
        }
    }

    private fun copyCfirPackageDirectiveImpl(source: CfirPackageDirectiveImpl): CfirPackageDirectiveImpl {
        val target = CfirPackageDirectiveImpl(
            source = source.source?.let { value -> context.source(value) },
            packageFqName = context.fqName(source.packageFqName),
            organizationName = source.organizationName?.let { value -> context.name(value) },
            isMacroPackage = source.isMacroPackage,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPackageDirectiveImpl(source: CfirPackageDirectiveImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, source.packageFqName, ::scanOwned)
        source.organizationName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
    }

    private fun copyCfirImportImpl(source: CfirImportImpl): CfirImportImpl {
        val target = CfirImportImpl(
            source = source.source?.let { value -> context.source(value) },
            importedFqName = source.importedFqName?.let { value -> context.fqName(value) },
            organizationName = source.organizationName?.let { value -> context.name(value) },
            isAllUnder = source.isAllUnder,
            visibility = context.visibility(source.visibility),
            aliasName = source.aliasName?.let { value -> context.name(value) },
            aliasSource = source.aliasSource?.let { value -> context.source(value) },
            condition = source.condition?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirImportImpl(source: CfirImportImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.importedFqName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, it, ::scanOwned) }
        source.organizationName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.VISIBILITY, source.visibility, ::scanOwned)
        source.aliasName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
        source.aliasSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.condition?.let(::scanOwned)
    }

    private fun copyCfirResolvedImportImpl(source: CfirResolvedImportImpl): CfirResolvedImportImpl {
        val target = CfirResolvedImportImpl(
            condition = source.condition?.let { value -> context.state.copyOwned(value) },
            delegate = context.state.copyOwned(source.delegate),
            packageFqName = context.fqName(source.packageFqName),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedImportImpl(source: CfirResolvedImportImpl) {
        source.condition?.let(::scanOwned)
        scanOwned(source.delegate)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, source.packageFqName, ::scanOwned)
    }

    private fun copyCfirFileImpl(source: CfirFileImpl): CfirFileImpl {
        val target = CfirFileImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            symbol = context.state.declaredSymbol(source.symbol),
            name = source.name,
            sourceFile = source.sourceFile?.let { value -> context.sourceFile(value) },
            featuresDirective = source.featuresDirective?.let { value -> context.state.copyOwned(value) },
            packageDirective = context.state.copyOwned(source.packageDirective),
            imports = source.imports.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            sourceFileLinesMapping = source.sourceFileLinesMapping?.let { value -> context.lineMapping(value) },
            conditionalCompilationFailures = source.conditionalCompilationFailures.mapTo(mutableListOf()) { value -> context.conditionalCompilationFailure(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFileImpl(source: CfirFileImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
        source.sourceFile?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE_FILE, it, ::scanOwned) }
        source.featuresDirective?.let(::scanOwned)
        scanOwned(source.packageDirective)
        source.imports.forEach { value ->
            scanOwned(value)
        }
        source.sourceFileLinesMapping?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.LINE_MAPPING, it, ::scanOwned) }
        source.conditionalCompilationFailures.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONDITIONAL_COMPILATION_FAILURE, value, ::scanOwned)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirCodeFragmentImpl(source: CfirCodeFragmentImpl): CfirCodeFragmentImpl {
        val target = CfirCodeFragmentImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            symbol = context.state.declaredSymbol(source.symbol),
            block = context.state.copyOwned(source.block),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirCodeFragmentImpl(source: CfirCodeFragmentImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.block)
    }

    private fun copyCfirClassImpl(source: CfirClassImpl): CfirClassImpl {
        val target = CfirClassImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            scopeProvider = context.scopeProvider(source.scopeProvider),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            symbol = context.state.declaredSymbol(source.symbol),
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirClassImpl(source: CfirClassImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SCOPE_PROVIDER, source.scopeProvider, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.status)
        context.registerDeclaredSymbol(source, source.symbol)
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirInterfaceImpl(source: CfirInterfaceImpl): CfirInterfaceImpl {
        val target = CfirInterfaceImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            scopeProvider = context.scopeProvider(source.scopeProvider),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            symbol = context.state.declaredSymbol(source.symbol),
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirInterfaceImpl(source: CfirInterfaceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SCOPE_PROVIDER, source.scopeProvider, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.status)
        context.registerDeclaredSymbol(source, source.symbol)
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirStructImpl(source: CfirStructImpl): CfirStructImpl {
        val target = CfirStructImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            scopeProvider = context.scopeProvider(source.scopeProvider),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            symbol = context.state.declaredSymbol(source.symbol),
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirStructImpl(source: CfirStructImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SCOPE_PROVIDER, source.scopeProvider, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.status)
        context.registerDeclaredSymbol(source, source.symbol)
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirEnumImpl(source: CfirEnumImpl): CfirEnumImpl {
        val target = CfirEnumImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            scopeProvider = context.scopeProvider(source.scopeProvider),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            symbol = context.state.declaredSymbol(source.symbol),
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
            isRefEnum = source.isRefEnum,
            isNonExhaustive = source.isNonExhaustive,
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirEnumImpl(source: CfirEnumImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SCOPE_PROVIDER, source.scopeProvider, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.status)
        context.registerDeclaredSymbol(source, source.symbol)
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirEnumConstructorImpl(source: CfirEnumConstructorImpl): CfirEnumConstructorImpl {
        val target = CfirEnumConstructorImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            status = context.state.copyOwned(source.status),
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirEnumConstructorImpl(source: CfirEnumConstructorImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.body?.let(::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirExtendImpl(source: CfirExtendImpl): CfirExtendImpl {
        val target = CfirExtendImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            status = context.state.copyOwned(source.status),
            extendedTypeRef = context.state.copyOwned(source.extendedTypeRef),
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirExtendImpl(source: CfirExtendImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.status)
        scanOwned(source.extendedTypeRef)
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        source.declarations.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirTypeAliasImpl(source: CfirTypeAliasImpl): CfirTypeAliasImpl {
        val target = CfirTypeAliasImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            declarations = source.declarations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            superTypeRefs = source.superTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            scopeProvider = context.scopeProvider(source.scopeProvider),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            status = context.state.copyOwned(source.status),
            name = context.name(source.name),
            expandedTypeRef = context.state.copyOwned(source.expandedTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTypeAliasImpl(source: CfirTypeAliasImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.declarations.forEach { value ->
            scanOwned(value)
        }
        source.superTypeRefs.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SCOPE_PROVIDER, source.scopeProvider, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        scanOwned(source.expandedTypeRef)
    }

    private fun copyCfirNamedFunctionImpl(source: CfirNamedFunctionImpl): CfirNamedFunctionImpl {
        val target = CfirNamedFunctionImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            name = context.name(source.name),
            isMut = source.isMut,
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNamedFunctionImpl(source: CfirNamedFunctionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirMainFunctionImpl(source: CfirMainFunctionImpl): CfirMainFunctionImpl {
        val target = CfirMainFunctionImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirMainFunctionImpl(source: CfirMainFunctionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirMacroDeclarationImpl(source: CfirMacroDeclarationImpl): CfirMacroDeclarationImpl {
        val target = CfirMacroDeclarationImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirMacroDeclarationImpl(source: CfirMacroDeclarationImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirFinalizerImpl(source: CfirFinalizerImpl): CfirFinalizerImpl {
        val target = CfirFinalizerImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFinalizerImpl(source: CfirFinalizerImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirConstructorImpl(source: CfirConstructorImpl): CfirConstructorImpl {
        val target = CfirConstructorImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirConstructorImpl(source: CfirConstructorImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirPrimaryConstructor(source: CfirPrimaryConstructor): CfirPrimaryConstructor {
        val target = CfirPrimaryConstructor(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPrimaryConstructor(source: CfirPrimaryConstructor) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirInvalidDeclarationImpl(source: CfirInvalidDeclarationImpl): CfirInvalidDeclarationImpl {
        val target = CfirInvalidDeclarationImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            symbol = context.state.declaredSymbol(source.symbol),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            reason = source.reason,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirInvalidDeclarationImpl(source: CfirInvalidDeclarationImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
    }

    private fun copyCfirMacroExpansionDeclarationImpl(source: CfirMacroExpansionDeclarationImpl): CfirMacroExpansionDeclarationImpl {
        val target = CfirMacroExpansionDeclarationImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            symbol = context.state.declaredSymbol(source.symbol),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirMacroExpansionDeclarationImpl(source: CfirMacroExpansionDeclarationImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
    }

    private fun copyCfirPropertyImpl(source: CfirPropertyImpl): CfirPropertyImpl {
        val target = CfirPropertyImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            status = context.state.copyOwned(source.status),
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            name = context.name(source.name),
            getter = source.getter?.let { value -> context.state.copyOwned(value) },
            setter = source.setter?.let { value -> context.state.copyOwned(value) },
            bodyResolveState = context.propertyBodyState(source.bodyResolveState),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPropertyImpl(source: CfirPropertyImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.status)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.getter?.let(::scanOwned)
        source.setter?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.PROPERTY_BODY_STATE, source.bodyResolveState, ::scanOwned)
    }

    private fun copyCfirPropertyAccessorImpl(source: CfirPropertyAccessorImpl): CfirPropertyAccessorImpl {
        val target = CfirPropertyAccessorImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            propertySymbol = context.state.referencedSymbol(source.propertySymbol),
            isGetter = source.isGetter,
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPropertyAccessorImpl(source: CfirPropertyAccessorImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirFieldVariableImpl(source: CfirFieldVariableImpl): CfirFieldVariableImpl {
        val target = CfirFieldVariableImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            status = context.state.copyOwned(source.status),
            contentSource = context.contentSource(source.contentSource),
            initializer = source.initializer?.let { value -> context.state.copyOwned(value) },
            isVar = source.isVar,
            isTypeImplicit = source.isTypeImplicit,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFieldVariableImpl(source: CfirFieldVariableImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.initializer?.let(::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirResourceVariableImpl(source: CfirResourceVariableImpl): CfirResourceVariableImpl {
        val target = CfirResourceVariableImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            status = context.state.copyOwned(source.status),
            contentSource = context.contentSource(source.contentSource),
            initializer = source.initializer?.let { value -> context.state.copyOwned(value) },
            isVar = source.isVar,
            isTypeImplicit = source.isTypeImplicit,
            symbol = context.state.declaredSymbol(source.symbol),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResourceVariableImpl(source: CfirResourceVariableImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.initializer?.let(::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirPatternVariableImpl(source: CfirPatternVariableImpl): CfirPatternVariableImpl {
        val target = CfirPatternVariableImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            status = context.state.copyOwned(source.status),
            contentSource = context.contentSource(source.contentSource),
            initializer = source.initializer?.let { value -> context.state.copyOwned(value) },
            isVar = source.isVar,
            isTypeImplicit = source.isTypeImplicit,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            pattern = context.state.copyOwned(source.pattern),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPatternVariableImpl(source: CfirPatternVariableImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.initializer?.let(::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.returnTypeRef)
        scanOwned(source.pattern)
    }

    private fun copyCfirPatternBindingVariableImpl(source: CfirPatternBindingVariableImpl): CfirPatternBindingVariableImpl {
        val target = CfirPatternBindingVariableImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            status = context.state.copyOwned(source.status),
            contentSource = context.contentSource(source.contentSource),
            isVar = source.isVar,
            isTypeImplicit = source.isTypeImplicit,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            ownedInitializer = source.ownedInitializer?.let { value -> context.state.copyOwned(value) },
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPatternBindingVariableImpl(source: CfirPatternBindingVariableImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        scanOwned(source.status)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        source.ownedInitializer?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirValueParameterImpl(source: CfirValueParameterImpl): CfirValueParameterImpl {
        val target = CfirValueParameterImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            contentSource = context.contentSource(source.contentSource),
            isTypeImplicit = source.isTypeImplicit,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            containingDeclarationSymbol = context.state.referencedSymbol(source.containingDeclarationSymbol),
            isNamed = source.isNamed,
            status = context.state.copyOwned(source.status),
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            name = context.name(source.name),
            defaultValue = source.defaultValue?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirValueParameterImpl(source: CfirValueParameterImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.controlFlowGraphReference?.let(::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.status)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.defaultValue?.let(::scanOwned)
    }

    private fun copyCfirTypeParameterImpl(source: CfirTypeParameterImpl): CfirTypeParameterImpl {
        val target = CfirTypeParameterImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            containingDeclarationSymbol = context.state.referencedSymbol(source.containingDeclarationSymbol),
            symbol = context.state.declaredSymbol(source.symbol),
            name = context.name(source.name),
            bounds = source.bounds.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTypeParameterImpl(source: CfirTypeParameterImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.bounds.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirConstructedClassTypeParameterRefImpl(source: CfirConstructedClassTypeParameterRefImpl): CfirConstructedClassTypeParameterRefImpl {
        val target = CfirConstructedClassTypeParameterRefImpl(
            source = source.source?.let { value -> context.source(value) },
            symbol = context.state.referencedSymbol(source.symbol),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirConstructedClassTypeParameterRefImpl(source: CfirConstructedClassTypeParameterRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
    }

    private fun copyCfirExpressionStub(source: CfirExpressionStub): CfirExpressionStub {
        val target = CfirExpressionStub(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirExpressionStub(source: CfirExpressionStub) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
    }

    private fun copyCfirNativeMatchExpressionImpl(source: CfirNativeMatchExpressionImpl): CfirNativeMatchExpressionImpl {
        val target = CfirNativeMatchExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            selector = context.state.copyOwned(source.selector),
            cases = source.cases.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeMatchExpressionImpl(source: CfirNativeMatchExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.selector)
        source.cases.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirNativeMatchCaseImpl(source: CfirNativeMatchCaseImpl): CfirNativeMatchCaseImpl {
        val target = CfirNativeMatchCaseImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            patterns = source.patterns.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            guard = source.guard?.let { value -> context.state.copyOwned(value) },
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeMatchCaseImpl(source: CfirNativeMatchCaseImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.patterns.forEach { value ->
            scanOwned(value)
        }
        source.guard?.let(::scanOwned)
        scanOwned(source.body)
    }

    private fun copyCfirNativeConditionMatchExpressionImpl(source: CfirNativeConditionMatchExpressionImpl): CfirNativeConditionMatchExpressionImpl {
        val target = CfirNativeConditionMatchExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            cases = source.cases.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeConditionMatchExpressionImpl(source: CfirNativeConditionMatchExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.cases.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirNativeConditionMatchCaseImpl(source: CfirNativeConditionMatchCaseImpl): CfirNativeConditionMatchCaseImpl {
        val target = CfirNativeConditionMatchCaseImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            condition = context.state.copyOwned(source.condition),
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeConditionMatchCaseImpl(source: CfirNativeConditionMatchCaseImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.condition)
        scanOwned(source.body)
    }

    private fun copyCfirLetPatternDestructorExpressionImpl(source: CfirLetPatternDestructorExpressionImpl): CfirLetPatternDestructorExpressionImpl {
        val target = CfirLetPatternDestructorExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            initializer = context.state.copyOwned(source.initializer),
            patterns = source.patterns.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLetPatternDestructorExpressionImpl(source: CfirLetPatternDestructorExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.initializer)
        source.patterns.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirNativeCatchImpl(source: CfirNativeCatchImpl): CfirNativeCatchImpl {
        val target = CfirNativeCatchImpl(
            source = source.source?.let { value -> context.source(value) },
            pattern = context.state.copyOwned(source.pattern),
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeCatchImpl(source: CfirNativeCatchImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        scanOwned(source.pattern)
        scanOwned(source.body)
    }

    private fun copyCfirNativeTryExpressionImpl(source: CfirNativeTryExpressionImpl): CfirNativeTryExpressionImpl {
        val target = CfirNativeTryExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            resources = source.resources.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            tryBlock = context.state.copyOwned(source.tryBlock),
            catches = source.catches.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            finallyBlock = source.finallyBlock?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNativeTryExpressionImpl(source: CfirNativeTryExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.resources.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.tryBlock)
        source.catches.forEach { value ->
            scanOwned(value)
        }
        source.finallyBlock?.let(::scanOwned)
    }

    private fun copyCfirPrimitiveTypeExpressionImpl(source: CfirPrimitiveTypeExpressionImpl): CfirPrimitiveTypeExpressionImpl {
        val target = CfirPrimitiveTypeExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPrimitiveTypeExpressionImpl(source: CfirPrimitiveTypeExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
    }

    private fun copyCfirWildcardExpressionImpl(source: CfirWildcardExpressionImpl): CfirWildcardExpressionImpl {
        val target = CfirWildcardExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirWildcardExpressionImpl(source: CfirWildcardExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
    }

    private fun copyCfirFunctionArgumentImpl(source: CfirFunctionArgumentImpl): CfirFunctionArgumentImpl {
        val target = CfirFunctionArgumentImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            value = source.value?.let { value -> context.state.copyOwned(value) },
            isDefaultValue = source.isDefaultValue,
            withInout = source.withInout,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFunctionArgumentImpl(source: CfirFunctionArgumentImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.value?.let(::scanOwned)
    }

    private fun copyCfirCallExpressionImpl(source: CfirCallExpressionImpl): CfirCallExpressionImpl {
        val target = CfirCallExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            base = context.state.copyOwned(source.base),
            arguments = source.arguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            callKind = source.callKind,
            hasSideEffect = source.hasSideEffect,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirCallExpressionImpl(source: CfirCallExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.base)
        source.arguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirUnaryExpressionImpl(source: CfirUnaryExpressionImpl): CfirUnaryExpressionImpl {
        val target = CfirUnaryExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            operand = context.state.copyOwned(source.operand),
            operation = source.operation,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirUnaryExpressionImpl(source: CfirUnaryExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.operand)
    }

    private fun copyCfirBinaryExpressionImpl(source: CfirBinaryExpressionImpl): CfirBinaryExpressionImpl {
        val target = CfirBinaryExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            left = context.state.copyOwned(source.left),
            right = context.state.copyOwned(source.right),
            operation = source.operation,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBinaryExpressionImpl(source: CfirBinaryExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.left)
        scanOwned(source.right)
    }

    private fun copyCfirArrayCreationExpressionImpl(source: CfirArrayCreationExpressionImpl): CfirArrayCreationExpressionImpl {
        val target = CfirArrayCreationExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            arguments = source.arguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            initializerSymbol = source.initializerSymbol?.let { value -> context.state.referencedSymbol(value) },
            isValueArray = source.isValueArray,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirArrayCreationExpressionImpl(source: CfirArrayCreationExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.arguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirPointerExpressionImpl(source: CfirPointerExpressionImpl): CfirPointerExpressionImpl {
        val target = CfirPointerExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            argument = source.argument?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPointerExpressionImpl(source: CfirPointerExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.argument?.let(::scanOwned)
    }

    private fun copyCfirResolvedSpawnExpressionImpl(source: CfirResolvedSpawnExpressionImpl): CfirResolvedSpawnExpressionImpl {
        val target = CfirResolvedSpawnExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            argument = source.argument?.let { value -> context.state.copyOwned(value) },
            future = context.state.copyOwned(source.future),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedSpawnExpressionImpl(source: CfirResolvedSpawnExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.argument?.let(::scanOwned)
        scanOwned(source.future)
    }

    private fun copyCfirBlockImpl(source: CfirBlockImpl): CfirBlockImpl {
        val target = CfirBlockImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            statements = source.statements.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isUnsafe = source.isUnsafe,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBlockImpl(source: CfirBlockImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.statements.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirLazyBlockImpl(source: CfirLazyBlockImpl): CfirLazyBlockImpl {
        val target = CfirLazyBlockImpl(
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLazyBlockImpl(source: CfirLazyBlockImpl) {
        source.mappedExpression?.let(::scanOwned)
    }

    private fun copyCfirLazyExpressionImpl(source: CfirLazyExpressionImpl): CfirLazyExpressionImpl {
        val target = CfirLazyExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLazyExpressionImpl(source: CfirLazyExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
    }

    private fun copyCfirLiteralExpressionImpl(source: CfirLiteralExpressionImpl): CfirLiteralExpressionImpl {
        val target = CfirLiteralExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            kind = source.kind,
            value = source.value?.let { value -> context.literalValue(value) },
            stringKind = source.stringKind,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLiteralExpressionImpl(source: CfirLiteralExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.value?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.LITERAL_VALUE, it, ::scanOwned) }
    }

    private fun copyCfirStringInterpolationImpl(source: CfirStringInterpolationImpl): CfirStringInterpolationImpl {
        val target = CfirStringInterpolationImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            parts = source.parts.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirStringInterpolationImpl(source: CfirStringInterpolationImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.parts.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirNamedReferenceWithCandidateBaseImpl(source: CfirNamedReferenceWithCandidateBaseImpl): CfirNamedReferenceWithCandidateBaseImpl {
        val target = CfirNamedReferenceWithCandidateBaseImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            candidateSymbol = context.state.referencedSymbol(source.candidateSymbol),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNamedReferenceWithCandidateBaseImpl(source: CfirNamedReferenceWithCandidateBaseImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirErrorPrimaryConstructorImpl(source: CfirErrorPrimaryConstructorImpl): CfirErrorPrimaryConstructorImpl {
        val target = CfirErrorPrimaryConstructorImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            symbol = context.state.declaredSymbol(source.symbol),
            isPrimary = source.isPrimary,
            diagnostic = context.diagnostic(source.diagnostic),
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorPrimaryConstructorImpl(source: CfirErrorPrimaryConstructorImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
    }

    private fun copyCfirFunctionCallImpl(source: CfirFunctionCallImpl): CfirFunctionCallImpl {
        val target = CfirFunctionCallImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            dispatchReceiver = source.dispatchReceiver?.let { value -> context.state.copyOwned(value) },
            explicitReceiver = source.explicitReceiver?.let { value -> context.state.copyOwned(value) },
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            argumentList = context.state.copyOwned(source.argumentList),
            origin = source.origin,
            hasTrailingLambda = source.hasTrailingLambda,
            varraySizeLiteral = source.varraySizeLiteral,
            sourceCallHasSideEffect = source.sourceCallHasSideEffect,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFunctionCallImpl(source: CfirFunctionCallImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        source.dispatchReceiver?.let(::scanOwned)
        source.explicitReceiver?.let(::scanOwned)
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.argumentList)
    }

    private fun copyCfirIncrementDecrementExpressionImpl(source: CfirIncrementDecrementExpressionImpl): CfirIncrementDecrementExpressionImpl {
        val target = CfirIncrementDecrementExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            isPrefix = source.isPrefix,
            operationName = context.name(source.operationName),
            expression = context.state.copyOwned(source.expression),
            operationSource = source.operationSource?.let { value -> context.source(value) },
            resolvedAssignment = source.resolvedAssignment?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirIncrementDecrementExpressionImpl(source: CfirIncrementDecrementExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.operationName, ::scanOwned)
        scanOwned(source.expression)
        source.operationSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.resolvedAssignment?.let(::scanOwned)
    }

    private fun copyCfirErrorNamedReferenceImpl(source: CfirErrorNamedReferenceImpl): CfirErrorNamedReferenceImpl {
        val target = CfirErrorNamedReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            diagnostic = context.diagnostic(source.diagnostic),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorNamedReferenceImpl(source: CfirErrorNamedReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
    }

    private fun copyCfirArgumentListImpl(source: CfirArgumentListImpl): CfirArgumentListImpl {
        val target = CfirArgumentListImpl(
            source = source.source?.let { value -> context.source(value) },
            arguments = source.arguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirArgumentListImpl(source: CfirArgumentListImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.arguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirInoutArgumentExpressionImpl(source: CfirInoutArgumentExpressionImpl): CfirInoutArgumentExpressionImpl {
        val target = CfirInoutArgumentExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            expression = context.state.copyOwned(source.expression),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirInoutArgumentExpressionImpl(source: CfirInoutArgumentExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.expression)
    }

    private fun copyCfirNamedArgumentExpressionImpl(source: CfirNamedArgumentExpressionImpl): CfirNamedArgumentExpressionImpl {
        val target = CfirNamedArgumentExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            expression = context.state.copyOwned(source.expression),
            argumentName = context.name(source.argumentName),
            nameSource = source.nameSource?.let { value -> context.source(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNamedArgumentExpressionImpl(source: CfirNamedArgumentExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.expression)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.argumentName, ::scanOwned)
        source.nameSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
    }

    private fun copyCfirAnnotationCallImpl(source: CfirAnnotationCallImpl): CfirAnnotationCallImpl {
        val target = CfirAnnotationCallImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            typeRef = context.state.copyOwned(source.typeRef),
            argumentMapping = context.state.copyOwned(source.argumentMapping),
            annotationClassId = source.annotationClassId?.let { value -> context.classId(value) },
            annotationTarget = source.annotationTarget,
            forcedCustom = source.forcedCustom,
            annotationSourceName = source.annotationSourceName,
            sourceModuleName = source.sourceModuleName,
            annotationKind = source.annotationKind,
            annotationIdentity = source.annotationIdentity?.let { value -> context.annotationIdentity(value) },
            annotationOrigin = source.annotationOrigin,
            isCompileTimeVisible = source.isCompileTimeVisible,
            argumentList = context.state.copyOwned(source.argumentList),
            calleeReference = context.state.copyOwned(source.calleeReference),
            argumentView = source.argumentView?.let { value -> context.annotationView(value) },
            annotationResolveState = source.annotationResolveState,
            containingDeclarationSymbol = context.state.referencedSymbol(source.containingDeclarationSymbol),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirAnnotationCallImpl(source: CfirAnnotationCallImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.typeRef)
        scanOwned(source.argumentMapping)
        source.annotationClassId?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CLASS_ID, it, ::scanOwned) }
        source.annotationIdentity?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.ANNOTATION_IDENTITY, it, ::scanOwned) }
        scanOwned(source.argumentList)
        scanOwned(source.calleeReference)
        source.argumentView?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.ANNOTATION_VIEW, it, ::scanOwned) }
    }

    private fun copyCfirSuperReferenceImpl(source: CfirSuperReferenceImpl): CfirSuperReferenceImpl {
        val target = CfirSuperReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            superTypeRef = context.state.copyOwned(source.superTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirSuperReferenceImpl(source: CfirSuperReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        scanOwned(source.superTypeRef)
    }

    private fun copyCfirThisReferenceImpl(source: CfirThisReferenceImpl): CfirThisReferenceImpl {
        val target = CfirThisReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            boundSymbol = source.boundSymbol?.let { value -> context.state.referencedSymbol(value) },
            isImplicit = source.isImplicit,
            diagnostic = source.diagnostic?.let { value -> context.diagnostic(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirThisReferenceImpl(source: CfirThisReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.diagnostic?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, it, ::scanOwned) }
    }

    private fun copyCfirResolvedQualifierImpl(source: CfirResolvedQualifierImpl): CfirResolvedQualifierImpl {
        val target = CfirResolvedQualifierImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            packageFqName = context.fqName(source.packageFqName),
            relativeClassFqName = source.relativeClassFqName?.let { value -> context.fqName(value) },
            qualifierSymbol = source.qualifierSymbol?.let { value -> context.state.referencedSymbol(value) },
            explicitParent = source.explicitParent?.let { value -> context.state.copyOwned(value) },
            nonFatalDiagnostics = source.nonFatalDiagnostics.mapTo(mutableListOf()) { value -> context.diagnostic(value) }.toMutableOrEmpty(),
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            organizationName = source.organizationName?.let { value -> context.name(value) },
            referenceName = context.name(source.referenceName),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedQualifierImpl(source: CfirResolvedQualifierImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, source.packageFqName, ::scanOwned)
        source.relativeClassFqName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, it, ::scanOwned) }
        source.explicitParent?.let(::scanOwned)
        source.nonFatalDiagnostics.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, value, ::scanOwned)
        }
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
        source.organizationName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.referenceName, ::scanOwned)
    }

    private fun copyCfirErrorResolvedQualifierImpl(source: CfirErrorResolvedQualifierImpl): CfirErrorResolvedQualifierImpl {
        val target = CfirErrorResolvedQualifierImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            packageFqName = context.fqName(source.packageFqName),
            relativeClassFqName = source.relativeClassFqName?.let { value -> context.fqName(value) },
            qualifierSymbol = source.qualifierSymbol?.let { value -> context.state.referencedSymbol(value) },
            explicitParent = source.explicitParent?.let { value -> context.state.copyOwned(value) },
            nonFatalDiagnostics = source.nonFatalDiagnostics.mapTo(mutableListOf()) { value -> context.diagnostic(value) }.toMutableOrEmpty(),
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            organizationName = source.organizationName?.let { value -> context.name(value) },
            referenceName = context.name(source.referenceName),
            diagnostic = context.diagnostic(source.diagnostic),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorResolvedQualifierImpl(source: CfirErrorResolvedQualifierImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, source.packageFqName, ::scanOwned)
        source.relativeClassFqName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.FQ_NAME, it, ::scanOwned) }
        source.explicitParent?.let(::scanOwned)
        source.nonFatalDiagnostics.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, value, ::scanOwned)
        }
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
        source.organizationName?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.referenceName, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
    }

    private fun copyCfirNamedAccessExpressionImpl(source: CfirNamedAccessExpressionImpl): CfirNamedAccessExpressionImpl {
        val target = CfirNamedAccessExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            dispatchReceiver = source.dispatchReceiver?.let { value -> context.state.copyOwned(value) },
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            explicitReceiver = source.explicitReceiver?.let { value -> context.state.copyOwned(value) },
            resolvedGetterCall = source.resolvedGetterCall?.let { value -> context.state.copyOwned(value) },
            resolvedMultipleWrite = source.resolvedMultipleWrite?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNamedAccessExpressionImpl(source: CfirNamedAccessExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        source.dispatchReceiver?.let(::scanOwned)
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
        source.explicitReceiver?.let(::scanOwned)
        source.resolvedGetterCall?.let(::scanOwned)
        source.resolvedMultipleWrite?.let(::scanOwned)
    }

    private fun copyCfirQualifiedAccessExpressionImpl(source: CfirQualifiedAccessExpressionImpl): CfirQualifiedAccessExpressionImpl {
        val target = CfirQualifiedAccessExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            dispatchReceiver = source.dispatchReceiver?.let { value -> context.state.copyOwned(value) },
            explicitReceiver = source.explicitReceiver?.let { value -> context.state.copyOwned(value) },
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirQualifiedAccessExpressionImpl(source: CfirQualifiedAccessExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        source.dispatchReceiver?.let(::scanOwned)
        source.explicitReceiver?.let(::scanOwned)
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirSuperReceiverExpressionImpl(source: CfirSuperReceiverExpressionImpl): CfirSuperReceiverExpressionImpl {
        val target = CfirSuperReceiverExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            dispatchReceiver = source.dispatchReceiver?.let { value -> context.state.copyOwned(value) },
            explicitReceiver = source.explicitReceiver?.let { value -> context.state.copyOwned(value) },
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            calleeReference = context.state.copyOwned(source.calleeReference),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirSuperReceiverExpressionImpl(source: CfirSuperReceiverExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.dispatchReceiver?.let(::scanOwned)
        source.explicitReceiver?.let(::scanOwned)
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.calleeReference)
    }

    private fun copyCfirErrorFunctionImpl(source: CfirErrorFunctionImpl): CfirErrorFunctionImpl {
        val target = CfirErrorFunctionImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            diagnostic = context.diagnostic(source.diagnostic),
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceReturnTypeRef(context.state.copyOwned(source.returnTypeRef))
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorFunctionImpl(source: CfirErrorFunctionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirErrorNamedValueImpl(source: CfirErrorNamedValueImpl): CfirErrorNamedValueImpl {
        val target = CfirErrorNamedValueImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            diagnostic = context.diagnostic(source.diagnostic),
            name = context.name(source.name),
            symbol = context.state.declaredSymbol(source.symbol),
        )
        context.state.remember(source, target)
        target.replaceReturnTypeRef(context.state.copyOwned(source.returnTypeRef))
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorNamedValueImpl(source: CfirErrorNamedValueImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.status)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        context.registerDeclaredSymbol(source, source.symbol)
    }

    private fun copyCfirAssignmentImpl(source: CfirAssignmentImpl): CfirAssignmentImpl {
        val target = CfirAssignmentImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            lValue = context.state.copyOwned(source.lValue),
            rValue = context.state.copyOwned(source.rValue),
            augmentedOperation = source.augmentedOperation?.let { value -> context.name(value) },
            operation = source.operation,
            isCompound = source.isCompound,
            typeMismatchOutcome = source.typeMismatchOutcome?.let { value -> context.assignmentMismatch(value) },
            resolvedSetterCall = source.resolvedSetterCall?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirAssignmentImpl(source: CfirAssignmentImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.lValue)
        scanOwned(source.rValue)
        source.augmentedOperation?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, it, ::scanOwned) }
        source.typeMismatchOutcome?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.ASSIGNMENT_MISMATCH, it, ::scanOwned) }
        source.resolvedSetterCall?.let(::scanOwned)
    }

    private fun copyCfirAugmentedAssignmentImpl(source: CfirAugmentedAssignmentImpl): CfirAugmentedAssignmentImpl {
        val target = CfirAugmentedAssignmentImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            operation = context.name(source.operation),
            operationSource = source.operationSource?.let { value -> context.source(value) },
            leftArgument = context.state.copyOwned(source.leftArgument),
            rightArgument = context.state.copyOwned(source.rightArgument),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirAugmentedAssignmentImpl(source: CfirAugmentedAssignmentImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.operation, ::scanOwned)
        source.operationSource?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        scanOwned(source.leftArgument)
        scanOwned(source.rightArgument)
    }

    private fun copyCfirBinaryOpImpl(source: CfirBinaryOpImpl): CfirBinaryOpImpl {
        val target = CfirBinaryOpImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            kind = source.kind,
            left = context.state.copyOwned(source.left),
            right = context.state.copyOwned(source.right),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBinaryOpImpl(source: CfirBinaryOpImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.left)
        scanOwned(source.right)
    }

    private fun copyCfirComparisonExpressionImpl(source: CfirComparisonExpressionImpl): CfirComparisonExpressionImpl {
        val target = CfirComparisonExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            operation = source.operation,
            left = context.state.copyOwned(source.left),
            right = context.state.copyOwned(source.right),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirComparisonExpressionImpl(source: CfirComparisonExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.left)
        scanOwned(source.right)
    }

    private fun copyCfirTypeOperatorImpl(source: CfirTypeOperatorImpl): CfirTypeOperatorImpl {
        val target = CfirTypeOperatorImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            operation = source.operation,
            argument = context.state.copyOwned(source.argument),
            typeRef = context.state.copyOwned(source.typeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTypeOperatorImpl(source: CfirTypeOperatorImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.argument)
        scanOwned(source.typeRef)
    }

    private fun copyCfirTypeConversionImpl(source: CfirTypeConversionImpl): CfirTypeConversionImpl {
        val target = CfirTypeConversionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            argument = context.state.copyOwned(source.argument),
            targetTypeRef = context.state.copyOwned(source.targetTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTypeConversionImpl(source: CfirTypeConversionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.argument)
        scanOwned(source.targetTypeRef)
    }

    private fun copyCfirLetPatternExpressionImpl(source: CfirLetPatternExpressionImpl): CfirLetPatternExpressionImpl {
        val target = CfirLetPatternExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            initializer = context.state.copyOwned(source.initializer),
            pattern = context.state.copyOwned(source.pattern),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLetPatternExpressionImpl(source: CfirLetPatternExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.initializer)
        scanOwned(source.pattern)
    }

    private fun copyCfirIfExpressionImpl(source: CfirIfExpressionImpl): CfirIfExpressionImpl {
        val target = CfirIfExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            condition = context.state.copyOwned(source.condition),
            thenBranch = context.state.copyOwned(source.thenBranch),
            elseBranch = source.elseBranch?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirIfExpressionImpl(source: CfirIfExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        scanOwned(source.condition)
        scanOwned(source.thenBranch)
        source.elseBranch?.let(::scanOwned)
    }

    private fun copyCfirMatchExpressionImpl(source: CfirMatchExpressionImpl): CfirMatchExpressionImpl {
        val target = CfirMatchExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            subject = source.subject?.let { value -> context.state.copyOwned(value) },
            branches = source.branches.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            exhaustiveness = context.matchExhaustiveness(source.exhaustiveness),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirMatchExpressionImpl(source: CfirMatchExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        source.subject?.let(::scanOwned)
        source.branches.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MATCH_EXHAUSTIVENESS, source.exhaustiveness, ::scanOwned)
    }

    private fun copyCfirOrPatternImpl(source: CfirOrPatternImpl): CfirOrPatternImpl {
        val target = CfirOrPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            alternatives = source.alternatives.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirOrPatternImpl(source: CfirOrPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        source.alternatives.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirExpressionPatternImpl(source: CfirExpressionPatternImpl): CfirExpressionPatternImpl {
        val target = CfirExpressionPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            expression = context.state.copyOwned(source.expression),
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirExpressionPatternImpl(source: CfirExpressionPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.expression)
    }

    private fun copyCfirMatchBranchImpl(source: CfirMatchBranchImpl): CfirMatchBranchImpl {
        val target = CfirMatchBranchImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            pattern = context.state.copyOwned(source.pattern),
            guard = source.guard?.let { value -> context.state.copyOwned(value) },
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirMatchBranchImpl(source: CfirMatchBranchImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.pattern)
        source.guard?.let(::scanOwned)
        scanOwned(source.body)
    }

    private fun copyCfirCatchPatternImpl(source: CfirCatchPatternImpl): CfirCatchPatternImpl {
        val target = CfirCatchPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            nestedPattern = context.state.copyOwned(source.nestedPattern),
            typeRefs = source.typeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirCatchPatternImpl(source: CfirCatchPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.nestedPattern)
        source.typeRefs.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirCatchImpl(source: CfirCatchImpl): CfirCatchImpl {
        val target = CfirCatchImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            pattern = context.state.copyOwned(source.pattern),
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirCatchImpl(source: CfirCatchImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.pattern)
        scanOwned(source.body)
    }

    private fun copyCfirCommandTypePatternImpl(source: CfirCommandTypePatternImpl): CfirCommandTypePatternImpl {
        val target = CfirCommandTypePatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            nestedPattern = context.state.copyOwned(source.nestedPattern),
            typeRefs = source.typeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirCommandTypePatternImpl(source: CfirCommandTypePatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.nestedPattern)
        source.typeRefs.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirHandleClauseImpl(source: CfirHandleClauseImpl): CfirHandleClauseImpl {
        val target = CfirHandleClauseImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            commandPattern = context.state.copyOwned(source.commandPattern),
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirHandleClauseImpl(source: CfirHandleClauseImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.commandPattern)
        scanOwned(source.body)
    }

    private fun copyCfirLoopExpressionImpl(source: CfirLoopExpressionImpl): CfirLoopExpressionImpl {
        val target = CfirLoopExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            condition = context.state.copyOwned(source.condition),
            body = context.state.copyOwned(source.body),
            isDoWhile = source.isDoWhile,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirLoopExpressionImpl(source: CfirLoopExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.condition)
        scanOwned(source.body)
    }

    private fun copyCfirForInExpressionImpl(source: CfirForInExpressionImpl): CfirForInExpressionImpl {
        val target = CfirForInExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            patternInputType = source.patternInputType?.let { value -> context.type(value) },
            pattern = context.state.copyOwned(source.pattern),
            iterable = context.state.copyOwned(source.iterable),
            patternGuard = source.patternGuard?.let { value -> context.state.copyOwned(value) },
            body = context.state.copyOwned(source.body),
            iterationKind = source.iterationKind,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirForInExpressionImpl(source: CfirForInExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.patternInputType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        scanOwned(source.pattern)
        scanOwned(source.iterable)
        source.patternGuard?.let(::scanOwned)
        scanOwned(source.body)
    }

    private fun copyCfirTryExpressionImpl(source: CfirTryExpressionImpl): CfirTryExpressionImpl {
        val target = CfirTryExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            calleeReference = context.state.copyOwned(source.calleeReference),
            resources = source.resources.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            tryBlock = context.state.copyOwned(source.tryBlock),
            handlers = source.handlers.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            catches = source.catches.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            finallyBlock = source.finallyBlock?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTryExpressionImpl(source: CfirTryExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.calleeReference)
        source.resources.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.tryBlock)
        source.handlers.forEach { value ->
            scanOwned(value)
        }
        source.catches.forEach { value ->
            scanOwned(value)
        }
        source.finallyBlock?.let(::scanOwned)
    }

    private fun copyCfirThrowExpressionImpl(source: CfirThrowExpressionImpl): CfirThrowExpressionImpl {
        val target = CfirThrowExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            exception = context.state.copyOwned(source.exception),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirThrowExpressionImpl(source: CfirThrowExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.exception)
    }

    private fun copyCfirResolvedDeclarationStatusImpl(source: CfirResolvedDeclarationStatusImpl): CfirResolvedDeclarationStatusImpl {
        val target = context.status(source)
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target as CfirResolvedDeclarationStatusImpl
    }

    private fun scanCfirResolvedDeclarationStatusImpl(source: CfirResolvedDeclarationStatusImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.VISIBILITY, source.visibility, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODALITY, source.modality, ::scanOwned)
    }

    private fun copyCfirPerformExpressionImpl(source: CfirPerformExpressionImpl): CfirPerformExpressionImpl {
        val target = CfirPerformExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            expression = context.state.copyOwned(source.expression),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirPerformExpressionImpl(source: CfirPerformExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.expression)
    }

    private fun copyCfirResumeExpressionImpl(source: CfirResumeExpressionImpl): CfirResumeExpressionImpl {
        val target = CfirResumeExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            withExpression = source.withExpression?.let { value -> context.state.copyOwned(value) },
            throwingExpression = source.throwingExpression?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResumeExpressionImpl(source: CfirResumeExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.withExpression?.let(::scanOwned)
        source.throwingExpression?.let(::scanOwned)
    }

    private fun copyCfirReturnExpressionImpl(source: CfirReturnExpressionImpl): CfirReturnExpressionImpl {
        val target = CfirReturnExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            target = context.target(source.target),
            result = context.state.copyOwned(source.result),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirReturnExpressionImpl(source: CfirReturnExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.TARGET, source.target, ::scanOwned)
        scanOwned(source.result)
    }

    private fun copyCfirBreakExpressionImpl(source: CfirBreakExpressionImpl): CfirBreakExpressionImpl {
        val target = CfirBreakExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            target = context.target(source.target),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBreakExpressionImpl(source: CfirBreakExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.TARGET, source.target, ::scanOwned)
    }

    private fun copyCfirContinueExpressionImpl(source: CfirContinueExpressionImpl): CfirContinueExpressionImpl {
        val target = CfirContinueExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            target = context.target(source.target),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirContinueExpressionImpl(source: CfirContinueExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.TARGET, source.target, ::scanOwned)
    }

    private fun copyCfirAnonymousFunctionImpl(source: CfirAnonymousFunctionImpl): CfirAnonymousFunctionImpl {
        val target = CfirAnonymousFunctionImpl(
            source = source.source?.let { value -> context.source(value) },
            moduleData = context.moduleData(source.moduleData),
            resolvePhase = context.resolvePhase(source),
            contentSource = context.contentSource(source.contentSource),
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            origin = context.origin(source.origin),
            attributes = context.attributes(source.attributes),
            isLocal = source.isLocal,
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
            deprecationsProvider = context.deprecationsProvider(source.deprecationsProvider),
            dispatchReceiverType = source.dispatchReceiverType?.let { value -> context.type(value) },
            body = source.body?.let { value -> context.state.copyOwned(value) },
            status = context.state.copyOwned(source.status),
            valueParameters = source.valueParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            hasVariableLenArg = source.hasVariableLenArg,
            typeParameters = source.typeParameters.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            symbol = context.state.declaredSymbol(source.symbol),
            hasExplicitParameterList = source.hasExplicitParameterList,
            isLambda = source.isLambda,
            typeRef = context.state.copyOwned(source.typeRef),
            matchingParameterFunctionType = source.matchingParameterFunctionType?.let { value -> context.type(value) },
        )
        context.state.remember(source, target)
        target.replaceControlFlowGraphReference(source.controlFlowGraphReference?.let { value -> context.state.copyOwned(value) })
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirAnonymousFunctionImpl(source: CfirAnonymousFunctionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.MODULE_DATA, source.moduleData, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONTENT_SOURCE, source.contentSource, ::scanOwned)
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ORIGIN, source.origin, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.ATTRIBUTES, source.attributes, ::scanOwned)
        scanOwned(source.returnTypeRef)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DEPRECATIONS, source.deprecationsProvider, ::scanOwned)
        source.dispatchReceiverType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.controlFlowGraphReference?.let(::scanOwned)
        source.body?.let(::scanOwned)
        scanOwned(source.status)
        source.valueParameters.forEach { value ->
            scanOwned(value)
        }
        source.typeParameters.forEach { value ->
            scanOwned(value)
        }
        context.registerDeclaredSymbol(source, source.symbol)
        scanOwned(source.typeRef)
        source.matchingParameterFunctionType?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
    }

    private fun copyCfirResolvedErrorReferenceImpl(source: CfirResolvedErrorReferenceImpl): CfirResolvedErrorReferenceImpl {
        val target = CfirResolvedErrorReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            resolvedSymbol = context.state.referencedSymbol(source.resolvedSymbol),
            diagnostic = context.diagnostic(source.diagnostic),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedErrorReferenceImpl(source: CfirResolvedErrorReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
    }

    private fun copyCfirAnonymousFunctionExpressionImpl(source: CfirAnonymousFunctionExpressionImpl): CfirAnonymousFunctionExpressionImpl {
        val target = CfirAnonymousFunctionExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            anonymousFunction = context.state.copyOwned(source.anonymousFunction),
            isTrailingLambda = source.isTrailingLambda,
            supportMock = source.supportMock,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirAnonymousFunctionExpressionImpl(source: CfirAnonymousFunctionExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.anonymousFunction)
    }

    private fun copyCfirRangeExpressionImpl(source: CfirRangeExpressionImpl): CfirRangeExpressionImpl {
        val target = CfirRangeExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            start = context.state.copyOwned(source.start),
            end = context.state.copyOwned(source.end),
            step = source.step?.let { value -> context.state.copyOwned(value) },
            isInclusive = source.isInclusive,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirRangeExpressionImpl(source: CfirRangeExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.start)
        scanOwned(source.end)
        source.step?.let(::scanOwned)
    }

    private fun copyCfirArrayLiteralImpl(source: CfirArrayLiteralImpl): CfirArrayLiteralImpl {
        val target = CfirArrayLiteralImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            elements = source.elements.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            initializerSymbol = source.initializerSymbol?.let { value -> context.state.referencedSymbol(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirArrayLiteralImpl(source: CfirArrayLiteralImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.elements.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirTupleLiteralImpl(source: CfirTupleLiteralImpl): CfirTupleLiteralImpl {
        val target = CfirTupleLiteralImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            elements = source.elements.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTupleLiteralImpl(source: CfirTupleLiteralImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.elements.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirSpawnExpressionImpl(source: CfirSpawnExpressionImpl): CfirSpawnExpressionImpl {
        val target = CfirSpawnExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            body = context.state.copyOwned(source.body),
            threadContextArgument = source.threadContextArgument?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirSpawnExpressionImpl(source: CfirSpawnExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.body)
        source.threadContextArgument?.let(::scanOwned)
    }

    private fun copyCfirSynchronizedExpressionImpl(source: CfirSynchronizedExpressionImpl): CfirSynchronizedExpressionImpl {
        val target = CfirSynchronizedExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            monitor = context.state.copyOwned(source.monitor),
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirSynchronizedExpressionImpl(source: CfirSynchronizedExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.monitor)
        scanOwned(source.body)
    }

    private fun copyCfirUnsafeExpressionImpl(source: CfirUnsafeExpressionImpl): CfirUnsafeExpressionImpl {
        val target = CfirUnsafeExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            body = context.state.copyOwned(source.body),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirUnsafeExpressionImpl(source: CfirUnsafeExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.body)
    }

    private fun copyCfirQuoteExpressionImpl(source: CfirQuoteExpressionImpl): CfirQuoteExpressionImpl {
        val target = CfirQuoteExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            rawText = source.rawText,
            interpolations = source.interpolations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirQuoteExpressionImpl(source: CfirQuoteExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        source.interpolations.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirSubscriptExpressionImpl(source: CfirSubscriptExpressionImpl): CfirSubscriptExpressionImpl {
        val target = CfirSubscriptExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            coneTypeOrNull = source.coneTypeOrNull?.let { value -> context.type(value) },
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            receiver = context.state.copyOwned(source.receiver),
            indices = source.indices.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            isTupleAccess = source.isTupleAccess,
            resolvedGetCall = source.resolvedGetCall?.let { value -> context.state.copyOwned(value) },
            resolvedSetCall = source.resolvedSetCall?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirSubscriptExpressionImpl(source: CfirSubscriptExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.coneTypeOrNull?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, it, ::scanOwned) }
        source.mappedExpression?.let(::scanOwned)
        scanOwned(source.receiver)
        source.indices.forEach { value ->
            scanOwned(value)
        }
        source.resolvedGetCall?.let(::scanOwned)
        source.resolvedSetCall?.let(::scanOwned)
    }

    private fun copyCfirErrorExpressionImpl(source: CfirErrorExpressionImpl): CfirErrorExpressionImpl {
        val target = CfirErrorExpressionImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            mappedExpression = source.mappedExpression?.let { value -> context.state.copyOwned(value) },
            overflowStrategy = source.overflowStrategy,
            diagnostic = context.diagnostic(source.diagnostic),
            expression = source.expression?.let { value -> context.state.copyOwned(value) },
            nonExpressionElement = source.nonExpressionElement?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorExpressionImpl(source: CfirErrorExpressionImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.mappedExpression?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
        source.expression?.let(::scanOwned)
        source.nonExpressionElement?.let(::scanOwned)
    }

    private fun copyCfirConstPatternImpl(source: CfirConstPatternImpl): CfirConstPatternImpl {
        val target = CfirConstPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            expression = context.state.copyOwned(source.expression),
            operatorCall = source.operatorCall?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirConstPatternImpl(source: CfirConstPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.expression)
        source.operatorCall?.let(::scanOwned)
    }

    private fun copyCfirWildcardPatternImpl(source: CfirWildcardPatternImpl): CfirWildcardPatternImpl {
        val target = CfirWildcardPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirWildcardPatternImpl(source: CfirWildcardPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
    }

    private fun copyCfirBindingPatternImpl(source: CfirBindingPatternImpl): CfirBindingPatternImpl {
        val target = CfirBindingPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
            typeRef = source.typeRef?.let { value -> context.state.copyOwned(value) },
            bindingVariable = source.bindingVariable?.let { value -> context.state.copyOwned(value) },
            nestedPattern = source.nestedPattern?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBindingPatternImpl(source: CfirBindingPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.typeRef?.let(::scanOwned)
        source.bindingVariable?.let(::scanOwned)
        source.nestedPattern?.let(::scanOwned)
    }

    private fun copyCfirVarOrEnumPatternImpl(source: CfirVarOrEnumPatternImpl): CfirVarOrEnumPatternImpl {
        val target = CfirVarOrEnumPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            name = context.name(source.name),
            bindingVariable = source.bindingVariable?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirVarOrEnumPatternImpl(source: CfirVarOrEnumPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.bindingVariable?.let(::scanOwned)
    }

    private fun copyCfirTuplePatternImpl(source: CfirTuplePatternImpl): CfirTuplePatternImpl {
        val target = CfirTuplePatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            elements = source.elements.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTuplePatternImpl(source: CfirTuplePatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        source.elements.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirEnumPatternImpl(source: CfirEnumPatternImpl): CfirEnumPatternImpl {
        val target = CfirEnumPatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            constructor = context.state.copyOwned(source.constructor),
            arguments = source.arguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirEnumPatternImpl(source: CfirEnumPatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        scanOwned(source.constructor)
        source.arguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirTypePatternImpl(source: CfirTypePatternImpl): CfirTypePatternImpl {
        val target = CfirTypePatternImpl(
            source = source.source?.let { value -> context.source(value) },
            semanticTypeRef = source.semanticTypeRef?.let { value -> context.state.copyOwned(value) },
            constantValues = source.constantValues.mapTo(mutableListOf()) { value -> context.patternConstant(value) },
            contextExpression = source.contextExpression?.let { value -> context.state.copyOwned(value) },
            matchingKind = context.typePatternKind(source.matchingKind),
            typeRef = context.state.copyOwned(source.typeRef),
            nestedPattern = context.state.copyOwned(source.nestedPattern),
            matchBeforeRuntime = source.matchBeforeRuntime,
            needRuntimeTypeCheck = source.needRuntimeTypeCheck,
        )
        context.state.remember(source, target)
        context.state.deferReference {
            target.replacePatternTreeOwner(source.patternTreeOwner?.let { value -> context.patternOwner(value) })
        }
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTypePatternImpl(source: CfirTypePatternImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.semanticTypeRef?.let(::scanOwned)
        source.constantValues.forEach { value ->
            context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_CONSTANT, value, ::scanOwned)
        }
        source.contextExpression?.let(::scanOwned)
        source.patternTreeOwner?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.PATTERN_OWNER, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.TYPE_PATTERN_KIND, source.matchingKind, ::scanOwned)
        scanOwned(source.typeRef)
        scanOwned(source.nestedPattern)
    }

    private fun copyCfirResolvedTypeRefImpl(source: CfirResolvedTypeRefImpl): CfirResolvedTypeRefImpl {
        val target = CfirResolvedTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            coneType = context.type(source.coneType),
            delegatedTypeRef = source.delegatedTypeRef?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedTypeRefImpl(source: CfirResolvedTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, source.coneType, ::scanOwned)
        source.delegatedTypeRef?.let(::scanOwned)
    }

    private fun copyCfirQualifierPartImpl(source: CfirQualifierPartImpl): CfirQualifierPartImpl {
        val target = CfirQualifierPartImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            typeUseOrigin = source.typeUseOrigin,
            typeArguments = source.typeArguments.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirQualifierPartImpl(source: CfirQualifierPartImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
        source.typeArguments.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirParenthesizedTypeRefImpl(source: CfirParenthesizedTypeRefImpl): CfirParenthesizedTypeRefImpl {
        val target = CfirParenthesizedTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            innerTypeRef = context.state.copyOwned(source.innerTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirParenthesizedTypeRefImpl(source: CfirParenthesizedTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.innerTypeRef)
    }

    private fun copyCfirUserTypeRefImpl(source: CfirUserTypeRefImpl): CfirUserTypeRefImpl {
        val target = CfirUserTypeRefImpl(
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            source = context.source(source.source),
            qualifier = source.qualifier.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirUserTypeRefImpl(source: CfirUserTypeRefImpl) {
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, source.source, ::scanOwned)
        source.qualifier.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirBasicTypeRefImpl(source: CfirBasicTypeRefImpl): CfirBasicTypeRefImpl {
        val target = CfirBasicTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirBasicTypeRefImpl(source: CfirBasicTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirImplicitTypeRefImpl(source: CfirImplicitTypeRefImpl): CfirImplicitTypeRefImpl {
        val target = CfirImplicitTypeRefImpl(
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirImplicitTypeRefImpl(source: CfirImplicitTypeRefImpl) {
        source.annotations.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirFunctionTypeRefImpl(source: CfirFunctionTypeRefImpl): CfirFunctionTypeRefImpl {
        val target = CfirFunctionTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            parameterTypeRefs = source.parameterTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
            returnTypeRef = context.state.copyOwned(source.returnTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirFunctionTypeRefImpl(source: CfirFunctionTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.parameterTypeRefs.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.returnTypeRef)
    }

    private fun copyCfirOptionTypeRefImpl(source: CfirOptionTypeRefImpl): CfirOptionTypeRefImpl {
        val target = CfirOptionTypeRefImpl(
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            source = context.source(source.source),
            componentTypeRef = context.state.copyOwned(source.componentTypeRef),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirOptionTypeRefImpl(source: CfirOptionTypeRefImpl) {
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, source.source, ::scanOwned)
        scanOwned(source.componentTypeRef)
    }

    private fun copyCfirTupleTypeRefImpl(source: CfirTupleTypeRefImpl): CfirTupleTypeRefImpl {
        val target = CfirTupleTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            elementTypeRefs = source.elementTypeRefs.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirTupleTypeRefImpl(source: CfirTupleTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        source.elementTypeRefs.forEach { value ->
            scanOwned(value)
        }
    }

    private fun copyCfirVArrayTypeRefImpl(source: CfirVArrayTypeRefImpl): CfirVArrayTypeRefImpl {
        val target = CfirVArrayTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            customRenderer = source.customRenderer,
            typeUseOrigin = source.typeUseOrigin,
            elementTypeRef = context.state.copyOwned(source.elementTypeRef),
            sizeLiteral = source.sizeLiteral,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirVArrayTypeRefImpl(source: CfirVArrayTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        scanOwned(source.elementTypeRef)
    }

    private fun copyCfirErrorTypeRefImpl(source: CfirErrorTypeRefImpl): CfirErrorTypeRefImpl {
        check(!source.customRenderer) { "Handwritten error type ref has no custom-renderer constructor parameter" }
        val target = CfirErrorTypeRefImpl(
            source = source.source?.let { value -> context.source(value) },
            annotations = source.annotations.mapTo(mutableListOf()) { value -> context.state.copyOwned(value) }.toMutableOrEmpty(),
            typeUseOrigin = source.typeUseOrigin,
            typeOrNull = context.type(source.coneType),
            delegatedTypeRef = source.delegatedTypeRef?.let { value -> context.state.copyOwned(value) },
            diagnostic = context.diagnostic(source.diagnostic),
            partiallyResolvedTypeRef = source.partiallyResolvedTypeRef?.let { value -> context.state.copyOwned(value) },
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorTypeRefImpl(source: CfirErrorTypeRefImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        source.annotations.forEach { value ->
            scanOwned(value)
        }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.CONE_TYPE, source.coneType, ::scanOwned)
        source.delegatedTypeRef?.let(::scanOwned)
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.DIAGNOSTIC, source.diagnostic, ::scanOwned)
        source.partiallyResolvedTypeRef?.let(::scanOwned)
    }

    private fun copyCfirNamedReferenceImpl(source: CfirNamedReferenceImpl): CfirNamedReferenceImpl {
        val target = CfirNamedReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirNamedReferenceImpl(source: CfirNamedReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirResolvedNamedReferenceImpl(source: CfirResolvedNamedReferenceImpl): CfirResolvedNamedReferenceImpl {
        val target = CfirResolvedNamedReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            resolvedSymbol = context.state.referencedSymbol(source.resolvedSymbol),
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedNamedReferenceImpl(source: CfirResolvedNamedReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirResolvedBuiltinOperatorReferenceImpl(source: CfirResolvedBuiltinOperatorReferenceImpl): CfirResolvedBuiltinOperatorReferenceImpl {
        val target = CfirResolvedBuiltinOperatorReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            name = context.name(source.name),
            signature = source.signature,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirResolvedBuiltinOperatorReferenceImpl(source: CfirResolvedBuiltinOperatorReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
        context.collectOwnedMetadata(CfirRawCopyMetadataKind.NAME, source.name, ::scanOwned)
    }

    private fun copyCfirErrorReferenceImpl(source: CfirErrorReferenceImpl): CfirErrorReferenceImpl {
        val target = CfirErrorReferenceImpl(
            source = source.source?.let { value -> context.source(value) },
            reason = source.reason,
        )
        context.state.remember(source, target)
        context.validateCopiedNode(source, target)
        return target
    }

    private fun scanCfirErrorReferenceImpl(source: CfirErrorReferenceImpl) {
        source.source?.let { context.collectOwnedMetadata(CfirRawCopyMetadataKind.SOURCE, it, ::scanOwned) }
    }

    override fun visitElement(element: CfirElement, data: Nothing?): CfirElement = copyElement(element)
}
