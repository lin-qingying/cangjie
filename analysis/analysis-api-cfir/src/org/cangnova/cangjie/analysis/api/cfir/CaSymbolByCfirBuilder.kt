package org.cangnova.cangjie.analysis.api.cfir

import com.intellij.openapi.project.Project
import org.cangnova.cangjie.analysis.api.CaPlatformInterface
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirEnumConstructorSignature
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirFunctionSubstitutorBasedSignature
import org.cangnova.cangjie.analysis.api.cfir.signatures.CaCfirVariableSubstitutorBasedSignature
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirAnonymousFunctionSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirClassSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirConstructorSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirEnumConstructorSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirExtendSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirFieldSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirFileSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirFinalizerSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirLocalVariableSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirMacroSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirMainFunctionSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirNamedFunctionSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPackageSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPatternBindingSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPatternVariableSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPropertyAccessorKind
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPropertyGetterSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPropertySetterSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirPropertySymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirTypeAliasSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirTypeParameterSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.CaCfirValueParameterSymbol
import org.cangnova.cangjie.analysis.api.cfir.symbols.resolveExtendIdentity
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirClassErrorType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirErrorType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirFunctionType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirGenericSubstitutor
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirIntersectionType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirMapBackedSubstitutor
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirNonClassErrorType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirPrimitiveType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirTupleType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirTypeParameterType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirUnionType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirUsualClassType
import org.cangnova.cangjie.analysis.api.cfir.types.CaCfirVArrayType
import org.cangnova.cangjie.analysis.api.cfir.utils.asPublicTypeProjection
import org.cangnova.cangjie.analysis.api.lifetime.CaLifetimeToken
import org.cangnova.cangjie.analysis.api.platform.packages.CangJiePackageProvider
import org.cangnova.cangjie.analysis.api.projectStructure.CaModule
import org.cangnova.cangjie.analysis.api.signatures.CaCallableSignature
import org.cangnova.cangjie.analysis.api.signatures.CaFunctionSignature
import org.cangnova.cangjie.analysis.api.signatures.CaVariableSignature
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassifierSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaConstructorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFieldSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFileSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaNamedFunctionSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertyAccessorSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPropertySymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeAliasSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaTypeParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaValueParameterSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaVariableSymbol
import org.cangnova.cangjie.analysis.api.types.CaSubstitutor
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.analysis.api.types.CaTypeProjection
import org.cangnova.cangjie.analysis.low.level.api.cfir.util.errorWithCfirSpecificEntries
import org.cangnova.cangjie.builtins.StandardNames
import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.declarations.CfirCallableDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.diagnostic.ConeUnmatchedTypeArgumentsError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedError
import org.cangnova.cangjie.cfir.diagnostic.ConeUnresolvedSymbolError
import org.cangnova.cangjie.cfir.expressions.CfirCatch
import org.cangnova.cangjie.cfir.expressions.CfirHandleClause
import org.cangnova.cangjie.cfir.expressions.withCfirSymbolEntry
import org.cangnova.cangjie.cfir.originalForSubstitutionOverride
import org.cangnova.cangjie.cfir.originalIfFakeOverride
import org.cangnova.cangjie.cfir.resolve.fullyExpandedType
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutor
import org.cangnova.cangjie.cfir.resolve.toSymbol
import org.cangnova.cangjie.cfir.scopes.impl.typeAliasConstructorInfo
import org.cangnova.cangjie.cfir.symbols.CfirAnonymousFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.symbols.CfirCallableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassSymbol
import org.cangnova.cangjie.cfir.symbols.CfirClassifierSymbol
import org.cangnova.cangjie.cfir.symbols.CfirConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirEnumConstructorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirExtendSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFieldVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFinalizerSymbol
import org.cangnova.cangjie.cfir.symbols.CfirFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMacroDeclarationSymbol
import org.cangnova.cangjie.cfir.symbols.CfirMainFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirNamedFunctionSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternBindingSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPatternVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertyAccessorSymbol
import org.cangnova.cangjie.cfir.symbols.CfirPropertySymbol
import org.cangnova.cangjie.cfir.symbols.CfirResourceVariableSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeAliasSymbol
import org.cangnova.cangjie.cfir.symbols.CfirTypeParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirValueParameterSymbol
import org.cangnova.cangjie.cfir.symbols.CfirVariableSymbol
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterLookupTag
import org.cangnova.cangjie.cfir.symbols.ConeTypeParameterType
import org.cangnova.cangjie.cfir.symbols.constructClassType
import org.cangnova.cangjie.cfir.symbols.toLookupTag
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.CfirTypeRef
import org.cangnova.cangjie.cfir.types.ConeAnyType
import org.cangnova.cangjie.cfir.types.ConeCStringType
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeLookupTag
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeClassifierType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConeErrorType
import org.cangnova.cangjie.cfir.types.ConeFunctionType
import org.cangnova.cangjie.cfir.types.ConeIntersectionType
import org.cangnova.cangjie.cfir.types.ConePointerType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeQuestType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeStubType
import org.cangnova.cangjie.cfir.types.ConeTupleType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.types.ConeTypeProjection
import org.cangnova.cangjie.cfir.types.ConeUnionType
import org.cangnova.cangjie.cfir.types.ConeVArrayType
import org.cangnova.cangjie.cfir.types.IdealTypeResolver
import org.cangnova.cangjie.cfir.types.StdlibClassIds
import org.cangnova.cangjie.cfir.types.classIdOrPrimitiveClassId
import org.cangnova.cangjie.cfir.types.coneType
import org.cangnova.cangjie.cfir.types.contains
import org.cangnova.cangjie.cfir.types.forEachType
import org.cangnova.cangjie.cfir.types.renderForDebugging
import org.cangnova.cangjie.cfir.types.withoutAbbreviation
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.utils.exceptions.errorWithAttachment
import org.cangnova.cangjie.utils.exceptions.requireWithAttachment

/**
 * 对齐 Kotlin `CaSymbolByCfirBuilder` 的 CFIR public symbol builder。
 *
 * 这里专门负责“如何从 CFIR 符号构造 public symbol”，
 * 而缓存键选择、pointer restore、session cache 仍由外围组件承担。
 * 这样可以把构造逻辑稳定收敛到 symbol builder 本身，
 * 而不是继续散落在中心化的 symbol factory / query 入口中。
 */
internal class CaSymbolByCfirBuilder(
    /**
     * 公开符号所属的 IntelliJ 项目。
     */
    private val project: Project,
    /**
     * 当前 CFIR Analysis API 会话。
     */
    val analysisSession: CaCfirSession,
    /**
     * 构造出的公开符号共享的生命周期令牌。
     */
    val token: CaLifetimeToken,
) {
/**
 * 符号构造过程中的共享错误处理工具。
 */
companion object{
    /**
     * 报告无法映射到公开 Analysis API 符号的 CFIR 符号。
     */
    private fun throwUnexpectedElementError(element: CfirBasedSymbol<*>): Nothing {
        errorWithAttachment("Unexpected ${element::class.simpleName}") {
            withCfirSymbolEntry("cfirSymbol", element)
        }
    }
}
    /**
     * 当前 use-site 范围内的包 provider。
     */
    @OptIn(CaPlatformInterface::class)
    private val packageProvider: CangJiePackageProvider
        get() = analysisSession.useSitePackageProvider

    /**
     * class-like 与 type parameter 符号构造器。
     */
    val classifierBuilder = ClassifierSymbolBuilder()

    /**
     * 函数、构造器、访问器等函数类符号构造器。
     */
    val functionBuilder = FunctionSymbolBuilder()

    /**
     * 属性、字段、模式绑定和值参数等变量类符号构造器。
     */
    val variableBuilder = VariableSymbolBuilder()

    /**
     * callable 符号的统一分派构造器。
     */
    val callableBuilder = CallableSymbolBuilder()

    /**
     * CFIR 类型到 Analysis API 公开类型的构造器。
     */
    val typeBuilder = TypeBuilder()

    /**
     * 从 CFIR 声明构造公开 Analysis API 符号。
     */
    fun buildSymbol(cfir: CfirDeclaration): CaSymbol = buildSymbol(cfir.symbol)

    /**
     * 按 CFIR 符号实际种类分派构造公开 Analysis API 符号。
     */
    fun buildSymbol(symbol: CfirBasedSymbol<*>): CaSymbol = when (symbol) {
        is CfirPatternVariableSymbol -> CaCfirPatternVariableSymbol(symbol, analysisSession)
        is CfirClassLikeSymbol<*> -> classifierBuilder.buildClassLikeSymbol(symbol)
        is CfirCallableSymbol<*> -> callableBuilder.buildCallableSymbol(symbol)
        is CfirTypeParameterSymbol -> classifierBuilder.buildTypeParameterSymbol(symbol)
        is CfirFileSymbol -> buildFileSymbol(symbol)
        is CfirExtendSymbol -> buildExtendSymbol(symbol)
        else -> error("Unsupported public symbol mapping for `${symbol::class.simpleName}`")
    }

    /**
     * 从 CFIR 文件符号构造公开文件符号。
     */
    fun buildFileSymbol(symbol: CfirFileSymbol): CaFileSymbol = CaCfirFileSymbol(symbol, analysisSession)

    /**
     * 判断指定包（含组织命名空间，且含仅作为已知子包前缀存在的祖先包，如 `std`）是否在当前会话中存在。
     *
     * 供 `createPackageSymbolIfOneExists` 与 `CaCfirScopeProvider.getPackageScope` 共享单一包存在性口径。
     */
    @OptIn(CaPlatformInterface::class)
    fun packageExists(
        packageFqName: FqName,
        organizationName: Name? = null,
    ): Boolean {
        if (packageFqName.isRoot) return true
        if (organizationName == null && packageProvider.doesPackageExist(packageFqName)) {
            return true
        }
        val cfirNamespaceExists =
            analysisSession.cfirSession.symbolProvider
                .getImportNamespace(
                    org.cangnova.cangjie.cfir.resolve.providers
                        .CfirImportNamespaceContext(packageFqName, organizationName),
                ).hasPackage(includeSubpackages = true)
        if (cfirNamespaceExists) return true
        if (organizationName != null) {
            return org.cangnova.cangjie.psi.CangJiePsiFacade
                .getInstance(analysisSession.project)
                .findPackage(packageFqName, analysisSession.analysisScope, organizationName) != null
        }
        return false
    }

    /**
     * 仅当包真实存在时构造公开包符号。
     */
    @OptIn(CaPlatformInterface::class)
    fun createPackageSymbolIfOneExists(
        packageFqName: FqName,
        organizationName: Name? = null,
    ): CaPackageSymbol? {
        if (!packageExists(packageFqName, organizationName)) {
            return null
        }
        return createPackageSymbol(packageFqName, organizationName)
    }

    /**
     * 为指定包名构造公开包符号。
     */
    fun createPackageSymbol(packageFqName: FqName, organizationName: Name? = null): CaPackageSymbol =
        CaCfirPackageSymbol(packageFqName, organizationName, analysisSession, analysisSession.useSiteModule, token)

    /**
     * 从 CFIR extend 符号构造公开 extend 符号，并附带稳定身份信息。
     */
    fun buildExtendSymbol(symbol: CfirExtendSymbol): CaExtendSymbol {
        val identity = analysisSession.resolveExtendIdentity(symbol)
            return CaCfirExtendSymbol(
                backingSymbol = symbol,
                extendPsi = identity.extendPsi,
                stableIdentity = identity.stableIdentity,
                stableExtendId = identity.extendId,
            extendPackageFqName = identity.packageFqName,
            analysisSession = analysisSession,
        )
    }

    /**
     * class-like、typealias 和 type parameter 符号构造器。
     */
    inner class ClassifierSymbolBuilder {
        /**
         * 按 CFIR class-like 符号实际类型构造公开 class-like 符号。
         */
        fun buildClassLikeSymbol(symbol: CfirClassLikeSymbol<*>): CaClassLikeSymbol = when (symbol) {
            is CfirTypeAliasSymbol -> CaCfirTypeAliasSymbol(symbol, analysisSession)
            is CfirClassDeclarationSymbol<*> -> CaCfirClassSymbol(symbol, analysisSession)
        }

        /**
         * 构造公开 class 符号。
         */
        fun buildClassSymbol(symbol: CfirClassSymbol): CaClassSymbol =
            CaCfirClassSymbol(symbol, analysisSession)

        /**
         * 构造公开 typealias 符号。
         */
        fun buildTypeAliasSymbol(symbol: CfirTypeAliasSymbol): CaTypeAliasSymbol =
            CaCfirTypeAliasSymbol(symbol, analysisSession)

        /**
         * 按 CFIR classifier 符号实际类型构造公开 classifier 符号。
         */
        fun buildClassifierSymbol(firSymbol: CfirClassifierSymbol<*>): CaClassifierSymbol = when (firSymbol) {
            is CfirClassLikeSymbol<*> -> classifierBuilder.buildClassLikeSymbol(firSymbol)
            is CfirTypeParameterSymbol -> buildTypeParameterSymbol(firSymbol)
        }

        /**
         * 构造公开 type parameter 符号。
         */
        fun buildTypeParameterSymbol(symbol: CfirTypeParameterSymbol): CaTypeParameterSymbol =
            CaCfirTypeParameterSymbol(symbol, analysisSession)

        /**
         * 通过 ClassId 从当前 session 的符号 provider 查找并构造 class-like 符号。
         */
        fun buildClassLikeSymbolByClassId(classId: ClassId): CaClassLikeSymbol? {
            val symbol = analysisSession.cfirSession.symbolProvider.getClassLikeSymbolByClassId(classId) ?: return null
            return buildClassLikeSymbol(symbol)
        }

        /**
         * 通过 Cone lookup tag 恢复并构造 class-like 符号。
         */
        fun buildClassLikeSymbolByLookupTag(lookupTag: ConeClassLikeLookupTag): CaClassLikeSymbol? {
            val symbol = lookupTag.toSymbol(analysisSession.cfirSession) ?: return null
            return buildClassLikeSymbol(symbol)
        }
    }

    /**
     * 函数类公开符号构造器。
     */
    inner class FunctionSymbolBuilder {
        /**
         * 构造构造器符号，并在需要时剥离 substitution override 包装。
         */
        fun buildConstructorSymbol(cfirSymbol: CfirConstructorSymbol): CaConstructorSymbol {
            val unwrapped = cfirSymbol.cfir.unwrapSubstitutionOverrideIfNeeded()?.symbol ?: cfirSymbol
            return CaCfirConstructorSymbol(unwrapped, analysisSession)
        }

        /**
         * 构造命名函数符号，并处理 fake override 与 stub type 特殊情况。
         */
        fun buildNamedFunctionSymbol(cfirSymbol: CfirNamedFunctionSymbol): CaNamedFunctionSymbol {
            cfirSymbol.cfir.unwrapSubstitutionOverrideIfNeeded()?.let {
                return buildNamedFunctionSymbol(it.symbol)
            }

            if (cfirSymbol.dispatchReceiverType?.contains { it is ConeStubType } == true) {
                return buildNamedFunctionSymbol(
                    cfirSymbol.originalIfFakeOverride()
                        ?: errorWithCfirSpecificEntries("Stub type in real declaration", cfir = cfirSymbol.cfir)
                )
            }


            check(cfirSymbol.origin != CfirDeclarationOrigin.SamConstructor)
            return CaCfirNamedFunctionSymbol(cfirSymbol, analysisSession)
        }

        /**
         * 从 CFIR 属性访问器符号恢复对应公开属性访问器符号。
         */
        fun buildPropertyAccessorSymbol(cfirSymbol: CfirPropertyAccessorSymbol): CaPropertyAccessorSymbol {
            val propertySymbol = variableBuilder.buildVariableSymbol(cfirSymbol.propertySymbol)
            requireWithAttachment(
                propertySymbol is CaPropertySymbol,
                { "Unexpected property symbol type: ${propertySymbol::class.simpleName}" },
            ) {
                withCfirSymbolEntry("propertySymbol", cfirSymbol.propertySymbol)
            }

            val accessorSymbol = if (cfirSymbol.isGetter) {
                propertySymbol.getter
            } else {
                propertySymbol.setter
            }
            requireWithAttachment(
                accessorSymbol != null,
                { "Inconsistent state: property accessor is null while property symbol is not null" },
            ) {
                withCfirSymbolEntry("propertySymbol", cfirSymbol.propertySymbol)
            }

            return accessorSymbol
        }

        /**
         * 根据拥有者属性和访问器种类构造公开属性访问器符号。
         */
        fun buildPropertyAccessorSymbol(
            backingSymbol: CfirCallableSymbol<*>,
            ownerSymbol: CaPropertySymbol,
            kind: CaCfirPropertyAccessorKind,
        ): CaSymbol =
            when (kind) {
                CaCfirPropertyAccessorKind.GETTER -> {
                    CaCfirPropertyGetterSymbol(ownerSymbol)
                }

                CaCfirPropertyAccessorKind.SETTER -> {
                    CaCfirPropertySetterSymbol(ownerSymbol)
                }
            }

        /**
         * 按 CFIR callable 符号实际类型构造公开函数类符号。
         */
        fun buildFunctionSymbol(symbol: CfirCallableSymbol<*>): CaFunctionSymbol =
            when (symbol) {
                is CfirAnonymousFunctionSymbol -> CaCfirAnonymousFunctionSymbol(symbol, analysisSession)
                is CfirMainFunctionSymbol -> CaCfirMainFunctionSymbol(symbol, analysisSession)
                is CfirMacroDeclarationSymbol -> CaCfirMacroSymbol(symbol, analysisSession)
                is CfirFinalizerSymbol -> CaCfirFinalizerSymbol(symbol, analysisSession)
                is CfirPropertyAccessorSymbol -> buildPropertyAccessorSymbol(symbol)
                is CfirConstructorSymbol -> buildConstructorSymbol(symbol)
                is CfirNamedFunctionSymbol -> buildNamedFunctionSymbol(symbol)
                else -> error("Unsupported function public symbol mapping for `${symbol::class.simpleName}`")
            }

        /**
         * 构造公开函数签名。
         */
        fun buildFunctionSignature(symbol: CfirFunctionSymbol<*>): CaFunctionSignature<CaFunctionSymbol> =
            when (symbol) {
                is CfirNamedFunctionSymbol -> buildNamedFunctionSignature(symbol)
                else -> CaCfirFunctionSubstitutorBasedSignature(token, symbol, this@CaSymbolByCfirBuilder)
            }

        /** 应用签名读取 scope 的原始符号，公开声明符号由 signature.symbol 独立恢复。 */
        fun buildNamedFunctionSignature(symbol: CfirNamedFunctionSymbol): CaFunctionSignature<CaNamedFunctionSymbol> =
            CaCfirFunctionSubstitutorBasedSignature(token, symbol, this@CaSymbolByCfirBuilder)
    }
    /**
     * N.B. This functions lifts only a single layer of SUBSTITUTION_OVERRIDE at a time.
     */
    private inline fun <reified T : CfirCallableDeclaration> T.unwrapSubstitutionOverrideIfNeeded(): T? {
        unwrapUseSiteSubstitutionOverride()?.let { return it }

        unwrapInheritanceSubstitutionOverrideIfNeeded()?.let { return it }

        return null
    }
    /**
     * We want to unwrap a SUBSTITUTION_OVERRIDE wrapper if it doesn't affect the declaration's signature in any way. If the signature
     * is somehow changed, then we want to keep the wrapper.
     *
     * Such substitute overrides happen because of inheritance.
     *
     * If the declaration references only its own type parameters, or parameters from the outer declarations, then
     * we consider that it's signature will not be changed by the SUBSTITUTION_OVERRIDE, so the wrapper can be unwrapped.
     *
     * This have a few caveats when it comes to the inner classes. TODO Provide a reference to some more in-detail description of that.
     *
     * @receiver A declaration that needs to be unwrapped.
     * @return An unsubstituted declaration ([originalForSubstitutionOverride]]) if it exists and if it does not have any change
     * in signature; `null` otherwise.
     */
    private inline fun <reified T : CfirCallableDeclaration> T.unwrapInheritanceSubstitutionOverrideIfNeeded(): T? {
        if (this is CfirConstructor && typeAliasConstructorInfo?.typeAliasSymbol != null) {
            return null
        }

        val originalDeclaration = originalForSubstitutionOverride ?: return null

        // 不需要 containingClass，只考虑声明自身的类型参数
        val allowedTypeParameters = originalDeclaration.typeParameters
            .map { it.symbol.toLookupTag() }
            .toSet()

        val usedTypeParameters = collectReferencedTypeParameters(originalDeclaration)

        return if (allowedTypeParameters.containsAll(usedTypeParameters)) {
            originalDeclaration
        } else {
            null
        }
    }

    /**
     * Use-site substitution override happens in situations like this:
     *
     * ```
     * interface List<A> { fun get(i: Int): A }
     *
     * fun take(list: List<String>) {
     *   list.get(10) // this call
     * }
     * ```
     *
     * In FIR, `List::get` symbol in the example will be a substitution override with a `String` instead of `A`.
     * We want to lift such substitution overrides.
     *
     * @receiver A declaration that needs to be unwrapped.
     * @return An unsubstituted declaration ([originalForSubstitutionOverride]]) if [this] is a use-site substitution override.
     */
    private inline fun <reified T : CfirCallableDeclaration> T.unwrapUseSiteSubstitutionOverride(): T? {
        val originalDeclaration = originalForSubstitutionOverride ?: return null
        return originalDeclaration.takeIf { this.origin is CfirDeclarationOrigin.SubstitutionOverride.CallSite }
    }

    /**
     * 变量类公开符号构造器。
     */
    inner class VariableSymbolBuilder {
        /**
         * 按 CFIR callable 符号实际类型构造公开变量类符号。
         */
        fun buildVariableSymbol(symbol: CfirCallableSymbol<*>): CaVariableSymbol = when (symbol) {
            is CfirPropertySymbol -> buildPropertySymbol(symbol)

            is CfirFieldVariableSymbol -> buildFieldSymbol(symbol)

            is CfirPatternBindingSymbol -> when (symbol.cfir.patternTreeOwner) {
                is CfirCatch, is CfirHandleClause -> buildLocalVariableSymbol(symbol)
                else -> CaCfirPatternBindingSymbol(symbol, analysisSession)
            }

            is CfirResourceVariableSymbol -> buildLocalVariableSymbol(symbol)

            is CfirValueParameterSymbol -> buildValueParameterSymbol(symbol)

            else -> error("Unsupported variable public symbol mapping for `${symbol::class.simpleName}`")
        }

        private fun buildLocalVariableSymbol(symbol: CfirCallableSymbol<*>): CaVariableSymbol =
            CaCfirLocalVariableSymbol(symbol, analysisSession, analysisSession.token)

        /** 对位 Kotlin property symbol builder，声明视图移除不改变原声明身份的替换层。 */
        fun buildPropertySymbol(symbol: CfirPropertySymbol): CaPropertySymbol {
            symbol.cfir.unwrapSubstitutionOverrideIfNeeded()?.let { return buildPropertySymbol(it.symbol) }
            return CaCfirPropertySymbol(symbol, analysisSession)
        }

        /** 字段声明与应用字段签名分离，公开符号保持原声明。 */
        fun buildFieldSymbol(symbol: CfirFieldVariableSymbol): CaFieldSymbol {
            symbol.cfir.unwrapSubstitutionOverrideIfNeeded()?.let { return buildFieldSymbol(it.symbol) }
            return CaCfirFieldSymbol(symbol, analysisSession)
        }

        /**
         * 构造值参数符号，并在参数来自 substitution override 时映射回原始参数。
         */
        fun buildValueParameterSymbol(symbol: CfirValueParameterSymbol): CaValueParameterSymbol {

            val functionSymbol = symbol.containingDeclarationSymbol

            (functionSymbol as? CfirFunctionSymbol)?.cfir?.unwrapSubstitutionOverrideIfNeeded()?.let { unwrappedFunction ->
                val originalIndex = functionSymbol.valueParameterSymbols.indexOf(symbol)
                if (originalIndex == -1) {
                    errorWithAttachment("Containing function doesn't have the corresponding parameter") {
                        withCfirSymbolEntry("valueParameter", symbol)
                        withCfirSymbolEntry("function", functionSymbol)
                    }
                }

                val unwrappedParameter = unwrappedFunction.symbol.valueParameterSymbols[originalIndex]
                return buildValueParameterSymbol(unwrappedParameter)
            }


            return when (functionSymbol) {

                else -> CaCfirValueParameterSymbol(symbol, analysisSession)
            }
        }

        /**
         * 构造变量类符号签名。
         */
        fun buildVariableLikeSignature(symbol: CfirVariableSymbol<*>): CaVariableSignature<CaVariableSymbol> =
            CaCfirVariableSubstitutorBasedSignature(token, symbol, this@CaSymbolByCfirBuilder)

        /**
         * 构造属性符号签名。
         */
        fun buildVariableLikeSignature(symbol: CfirPropertySymbol): CaVariableSignature<CaVariableSymbol> = buildPropertySignature(symbol)

        /** 属性应用签名直接保存 scope 返回的替换符号。 */
        fun buildPropertySignature(symbol: CfirPropertySymbol): CaVariableSignature<CaPropertySymbol> =
            CaCfirVariableSubstitutorBasedSignature(token, symbol, this@CaSymbolByCfirBuilder)
    }

    /**
     * callable 符号统一分派构造器。
     */
    inner class CallableSymbolBuilder {
        /**
         * 按 CFIR callable 符号实际类型分派到函数或变量构造器。
         */
        fun buildCallableSymbol(cfirSymbol: CfirCallableSymbol<*>): CaCallableSymbol = when (cfirSymbol) {
            is CfirFunctionSymbol<*> -> functionBuilder.buildFunctionSymbol(cfirSymbol)
            is CfirEnumConstructorSymbol -> CaCfirEnumConstructorSymbol(cfirSymbol, analysisSession)
            is CfirPropertySymbol -> variableBuilder.buildVariableSymbol(cfirSymbol)
            is CfirVariableSymbol<*> -> variableBuilder.buildVariableSymbol(cfirSymbol)
            else -> throwUnexpectedElementError(cfirSymbol)
        }

        /** 对位 Kotlin callable signature builder，不能先把应用符号还原成公开声明符号。 */
        fun buildCallableSignature(cfirSymbol: CfirCallableSymbol<*>): CaCallableSignature<*> =
            when (cfirSymbol) {
                is CfirFunctionSymbol<*> -> functionBuilder.buildFunctionSignature(cfirSymbol)
                is CfirEnumConstructorSymbol -> CaCfirEnumConstructorSignature(CaCfirEnumConstructorSymbol(cfirSymbol, analysisSession))
                is CfirPropertySymbol -> variableBuilder.buildPropertySignature(cfirSymbol)
                is CfirVariableSymbol<*> -> variableBuilder.buildVariableLikeSignature(cfirSymbol)
                else -> throwUnexpectedElementError(cfirSymbol)
            }
    }

    /**
     * 对齐 Kotlin `CaSymbolByCfirBuilder.TypeBuilder`：
     * 类型公共叶子的构造统一收敛到 builder，而不是分散在各个 helper 顶层函数里。
     */
    inner class TypeBuilder {
        /**
         * 从 CFIR type ref 构造公开类型。
         */
        fun buildType(coneType: CfirTypeRef): CaType = buildType(coneType.coneType)

        /**
         * 从 Cone 类型构造公开 Analysis API 类型。
         */
        fun buildType(coneType: ConeCangJieType): CaType {
            val expandedConeType = coneType.fullyExpandedType(analysisSession.cfirSession)
            // 与 Kotlin TypeBuilder 的 integer-literal 近似保持同一投影边界；公开 API 不暴露推断期 Ideal 标记。
            val publicConeType =
                IdealTypeResolver
                    .resolveIfIdeal(expandedConeType)
                    .withoutAbbreviation()

            return when (publicConeType) {
                is ConeClassLikeType,
                is ConeStructType,
                is ConeEnumType,
                is ConeTypeAliasType,
                -> {
                    buildClassLikeOrUnresolvedErrorType(publicConeType)
                }

                is ConePrimitiveType -> {
                    CaCfirPrimitiveType(publicConeType, analysisSession)
                }

                is ConeFunctionType -> {
                    CaCfirFunctionType(publicConeType, analysisSession)
                }

                is ConeTupleType -> {
                    CaCfirTupleType(publicConeType, analysisSession)
                }

                is ConeIntersectionType -> {
                    CaCfirIntersectionType(publicConeType, analysisSession)
                }

                is ConeUnionType -> {
                    CaCfirUnionType(publicConeType, analysisSession)
                }

                is ConeTypeParameterType -> {
                    CaCfirTypeParameterType(publicConeType, this@CaSymbolByCfirBuilder)
                }

                is ConeErrorType -> {
                    when (val diagnostic = publicConeType.diagnostic) {
                        is ConeUnresolvedError, is ConeUnmatchedTypeArgumentsError -> {
                            CaCfirClassErrorType(publicConeType, diagnostic, this@CaSymbolByCfirBuilder)
                        }

                        else -> {
                            CaCfirErrorType(publicConeType, this@CaSymbolByCfirBuilder)
                        }
                    }
                }

                is ConeQuestType -> {
                    CaCfirNonClassErrorType(
                        coneType = publicConeType,
                        analysisSession = analysisSession,
                        errorMessageImpl = "Quest type cannot be exposed as a stable public type",
                        presentableTextImpl = publicConeType.renderForDebugging(),
                    )
                }

                ConeAnyType -> {
                    buildClassLikeOrUnresolvedErrorType(
                        StdlibClassIds.Any.toLookupTag().constructClassType(),
                    )
                }

                is ConeCStringType -> {
                    buildClassLikeOrUnresolvedErrorType(
                        ClassId(StandardNames.FqNames.core, StandardNames.CSTRING).toLookupTag().constructClassType(),
                    )
                }

                is ConePointerType -> {
                    buildClassLikeOrUnresolvedErrorType(
                        ClassId(StandardNames.FqNames.core, StandardNames.CPOINTER).toLookupTag().constructClassType(
                            typeArguments = listOf(publicConeType.pointeeType),
                        ),
                    )
                }

                is ConeVArrayType -> {
                    CaCfirVArrayType(publicConeType, analysisSession)
                }

                else -> {
                    error("Unsupported CFIR public type projection: ${publicConeType::class.qualifiedName}")
                }
            }
        }

        /**
         * 构造常规 class-like 公开类型；当对应符号在当前 use-site session 中不可解析时
         * （例如二进制 `.cjo` 声明引用了未加载包或不可见内部类型），降级为 [CaCfirClassErrorType]，
         * 避免后续渲染 qualifiers 时抛出未解析符号异常。
         */
        private fun buildClassLikeOrUnresolvedErrorType(coneType: ConeCangJieType): CaType {
            val isResolved =
                when (coneType) {
                    is ConeClassifierType -> coneType.lookupTag.toSymbol(analysisSession.cfirSession) != null
                    is ConeTypeAliasType -> coneType.classId.toSymbol(analysisSession.cfirSession) != null
                    else -> true
                }
            if (isResolved) {
                return CaCfirUsualClassType(coneType, this@CaSymbolByCfirBuilder)
            }
            val classId = coneType.classIdOrPrimitiveClassId
            val typeArguments =
                when (coneType) {
                    is ConeClassifierType -> coneType.typeArguments
                    is ConeTypeAliasType -> coneType.typeArguments
                    else -> emptyList()
                }
            if (classId != null) {
                val diagnostic = ConeUnresolvedSymbolError(classId)
                val errorConeType =
                    ConeErrorType(
                        diagnostic = diagnostic,
                        delegatedType = coneType,
                        typeArguments = typeArguments,
                    )
                return CaCfirClassErrorType(errorConeType, diagnostic, this@CaSymbolByCfirBuilder)
            }
            return CaCfirNonClassErrorType(
                coneType = coneType,
                analysisSession = analysisSession,
                errorMessageImpl = "Unresolved class-like type: ${coneType.renderForDebugging()}",
                presentableTextImpl = coneType.renderForDebugging(),
            )
        }

        /**
         * 构造 class-like Cone 类型的公开类型实参列表。
         */
        fun buildTypeProjections(coneType: ConeCangJieType): List<CaTypeProjection> {
            val coneArguments: List<ConeTypeProjection> = when (coneType) {
                is ConeClassLikeType -> coneType.typeArguments
                is ConeStructType -> coneType.typeArguments
                is ConeEnumType -> coneType.typeArguments
                is ConeTypeAliasType -> coneType.typeArguments
                is ConePrimitiveType -> emptyList()
                else -> error("Only class-like CFIR types can expose type arguments: ${coneType::class.simpleName}")
            }
            return coneArguments.map { projection -> projection.asPublicTypeProjection(analysisSession) }
        }


        /**
         * 从 CFIR substitutor 构造公开 substitutor。
         */
        fun buildSubstitutor(substitutor: ConeSubstitutor): CaSubstitutor = when (substitutor) {
            ConeSubstitutor.Empty -> CaSubstitutor.Empty(analysisSession.token)
            is org.cangnova.cangjie.cfir.resolve.substitution.ConeSubstitutorByMap -> CaCfirMapBackedSubstitutor(substitutor, this@CaSymbolByCfirBuilder)
            else -> CaCfirGenericSubstitutor(substitutor, this@CaSymbolByCfirBuilder)
        }
    }
}




/**
 * 尝试从 CFIR 元素中提取声明并构造公开符号。
 */
internal fun CfirElement.buildSymbol(builder: CaSymbolByCfirBuilder): CaSymbol? = (this as? CfirDeclaration)?.symbol?.let(builder::buildSymbol)

/**
 * 从 CFIR 声明构造公开符号。
 */
internal fun CfirDeclaration.buildSymbol(builder: CaSymbolByCfirBuilder): CaSymbol = builder.buildSymbol(symbol)

/**
 * 从 CFIR 符号构造公开符号。
 */
internal fun CfirBasedSymbol<*>.buildSymbol(builder: CaSymbolByCfirBuilder): CaSymbol = builder.buildSymbol(this)

/**
 * 收集 callable 声明签名中实际引用到的类型参数。
 */
private fun collectReferencedTypeParameters(declaration: CfirCallableDeclaration): Set<ConeTypeParameterLookupTag> {
    val allUsedTypeParameters = mutableSetOf<ConeTypeParameterLookupTag>()
    declaration.accept(object : CfirVisitorVoid(){
        override fun visitElement(element: CfirElement) {
            element.acceptChildren(this)
        }


        override fun visitNamedFunction(namedFunction: CfirNamedFunction) {
            namedFunction.typeParameters.forEach { it.accept(this) }

            namedFunction.valueParameters.forEach { it.returnTypeRef.accept(this) }
            namedFunction.returnTypeRef.accept(this)
        }




        override fun visitResolvedTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
            super.visitResolvedTypeRef(resolvedTypeRef)

            handleTypeRef(resolvedTypeRef)
        }

        private fun handleTypeRef(resolvedTypeRef: CfirResolvedTypeRef) {
            val resolvedType = resolvedTypeRef.coneType

            resolvedType.forEachType {
                if (it is ConeTypeParameterType) {
                    allUsedTypeParameters.add(it.lookupTag)
                }
            }
        }
    })
    return allUsedTypeParameters

}
