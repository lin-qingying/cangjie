package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.analysis.checkers.context.findClosestDeclaration
import org.cangnova.cangjie.cfir.analysis.diagnostics.CfirErrors
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirClassDeclaration
import org.cangnova.cangjie.cfir.declarations.CfirConstructor
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirFunction
import org.cangnova.cangjie.cfir.declarations.CfirInterface
import org.cangnova.cangjie.cfir.declarations.CfirTypeAlias
import org.cangnova.cangjie.cfir.declarations.functionBodyDiagnosticData
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticReporter
import org.cangnova.cangjie.cfir.diagnostics.reportOn
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCall
import org.cangnova.cangjie.cfir.expressions.CfirFunctionCallOrigin
import org.cangnova.cangjie.cfir.expressions.CfirWrappedExpression
import org.cangnova.cangjie.cfir.references.CfirNamedReference
import org.cangnova.cangjie.cfir.resolve.providers.canAccessPackageInternalDeclaration
import org.cangnova.cangjie.cfir.resolve.providers.classifyDeclaredSupertype
import org.cangnova.cangjie.cfir.resolve.providers.constructorDependencyTypeOrNull
import org.cangnova.cangjie.cfir.resolve.providers.getContainingClass
import org.cangnova.cangjie.cfir.resolve.providers.getContainingFile
import org.cangnova.cangjie.cfir.resolve.providers.cfirProvider
import org.cangnova.cangjie.cfir.session.cjmpDefaultParameterState
import org.cangnova.cangjie.cfir.resolve.providers.symbolProvider
import org.cangnova.cangjie.cfir.symbols.CfirClassLikeSymbol
import org.cangnova.cangjie.cfir.types.CfirResolvedTypeRef
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.cfir.types.ConeClassLikeType
import org.cangnova.cangjie.cfir.types.ConeEnumType
import org.cangnova.cangjie.cfir.types.ConePrimitiveType
import org.cangnova.cangjie.cfir.types.ConeStructType
import org.cangnova.cangjie.cfir.types.ConeTypeAliasType
import org.cangnova.cangjie.cfir.visitors.CfirVisitorVoid
import org.cangnova.cangjie.descriptors.Visibilities
import org.cangnova.cangjie.name.ClassId
import org.cangnova.cangjie.source.AbstractCjSourceElement
import org.cangnova.cangjie.source.CjFakeSourceElementKind
import org.cangnova.cangjie.source.CjOffsetsOnlySourceElement

/**
 * 对齐 Kotlin FIR 的 constructor delegation issues checker 思路：
 * - 构造器委托调用是“构造器语义”，不是普通函数调用；
 * - 参数匹配仍复用调用解析基础设施；
 * - delegation 的位置、循环与父类构造器要求在专门的 constructor checker 中统一处理。
 */
object CfirConstructorDelegationChecker : CfirConstructorChecker(MppCheckerKind.Common) {
    /**
     * 检查单个构造器的委托调用语义。
     *
     * 入口会统一处理重复主构造器、`this`/`super` 委托位置、委托参数中的成员访问、
     * 显式委托解析以及无显式委托时的隐式父构造器要求。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    override fun check(declaration: CfirConstructor) {
        val owner = context.findClosestDeclaration<CfirClassDeclaration>() ?: return
        val body = declaration.body

        declaration.checkMultiplePrimaryConstructors(owner)
        declaration.checkCurriedConstructor()

        val delegationCalls = body?.collectDelegationCalls().orEmpty()
        val firstStatementDelegation = body?.statements?.firstOrNull().asDelegationCallOrNull()
        val hasExplicitSuperDelegation = delegationCalls.any { delegation ->
            delegation.kind == ConstructorDelegationCallKind.SUPER && !delegation.isInsideDeferredFunction
        }

        delegationCalls
            .filter { delegation -> delegation.call !== firstStatementDelegation?.call }
            .forEach { delegation ->
                if (delegation.kind == ConstructorDelegationCallKind.THIS && declaration.isPrimary) {
                    reporter.reportOn(
                        source = delegation.call.delegationDiagnosticSource()
                            ?: declaration.source,
                        factory = CfirErrors.ILLEGAL_PLACE_OF_CALLING_THIS_PRIMARY_CONSTRUCTOR,
                    )
                    return@forEach
                }

                reporter.reportOn(
                    source = delegation.call.delegationDiagnosticSource()
                        ?: declaration.source,
                    factory = CfirErrors.ILLEGAL_PLACE_OF_CALLING_THIS_OR_SUPER,
                    a = delegation.kind.keyword,
                )
            }

        firstStatementDelegation?.checkArgumentMemberAccessBeforeInitialization(owner)
        // 生成调用的候选/失败已由 resolver 发布；不把它当显式语法，也不再匹配父构造器。
        val firstCall = body?.statements?.firstOrNull().let { statement ->
            if (statement is CfirFunctionCall) statement else null
        }
        if (firstCall?.origin == CfirFunctionCallOrigin.ImplicitConstructorDelegationSuper) return

        when (firstStatementDelegation?.kind) {
            ConstructorDelegationCallKind.THIS -> {
                if (declaration.isPrimary) {
                    reporter.reportOn(
                        source = firstStatementDelegation.call.delegationDiagnosticSource()
                            ?: declaration.source,
                        factory = CfirErrors.ILLEGAL_PLACE_OF_CALLING_THIS_PRIMARY_CONSTRUCTOR,
                    )
                    return
                }
            }
            ConstructorDelegationCallKind.SUPER -> Unit
            null -> {
                /*
                 * 官方只在缺失显式 `super(...)` 时诊断合成的隐式 `super()`。
                 * 非首语句 `super(...)` 仍是显式父构造调用：它要报告位置非法，但不能再叠加
                 * `NO_NON_PARAM_CONSTRUCTOR_IN_SUPER_CLASS`。
                 */
                if (!hasExplicitSuperDelegation) {
                    checkImplicitSuperRequirement(owner, declaration)
                }
            }
        }
    }

    /**
     * 检查构造器不能使用多个参数列表。
     *
     * 官方 `TypeChecker::CheckConstructor` 与
     * `CheckPrimaryCtorForClassOrStruct` 都把首个参数列表作为非法柯里化形态的
     * 诊断位置。CFIR 的真实构造器签名仍由首个参数列表建立，额外列表只保留在
     * raw 阶段的诊断元数据中，因此这里统一由构造器 checker 报告。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun CfirConstructor.checkCurriedConstructor() {
        val parameterLists = attributes.functionBodyDiagnosticData?.valueParameterLists.orEmpty()
        if (parameterLists.size <= 1) return

        reporter.reportOn(
            source = parameterLists.first().source.leftParenthesisSource(),
            factory = CfirErrors.CANNOT_CURRYING,
            a = "constructor",
        )
    }

    /** 将参数列表源码范围收窄到首个左括号，保持构造器与其他函数体声明一致。 */
    private fun AbstractCjSourceElement.leftParenthesisSource(): CjOffsetsOnlySourceElement {
        return CjOffsetsOnlySourceElement(
            startOffset = startOffset,
            endOffset = minOf(startOffset + 1, endOffset),
        )
    }

    /**
     * 检查同一 class-like 声明内是否出现多个主构造器。
     *
     * 第一个主构造器按源码偏移保留，后续主构造器报告 `MULTIPLE_PRIMARY_CONSTRUCTORS`。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun CfirConstructor.checkMultiplePrimaryConstructors(owner: CfirClassDeclaration) {
        if (!isPrimary || isImplicitPrimaryConstructor) return
        val primaryConstructors = owner.declarations
            .asSequence()
            .filterIsInstance<CfirConstructor>()
            .filter { it.isPrimary && !it.isImplicitPrimaryConstructor }
            .toList()
        val firstPrimary = primaryConstructors.minByOrNull { constructor ->
            constructor.source?.startOffset ?: Int.MAX_VALUE
        } ?: return
        if (this === firstPrimary) return

        reporter.reportOn(
            source = source ,
            factory = CfirErrors.MULTIPLE_PRIMARY_CONSTRUCTORS,
        )
    }

    /** 隐式默认构造器是错误恢复与调用解析用的合成节点，不代表第二个源码主构造器。 */
    private val CfirConstructor.isImplicitPrimaryConstructor: Boolean
        get() = origin == CfirDeclarationOrigin.ImplicitDefault || source?.kind == CjFakeSourceElementKind.ImplicitConstructor

    /**
     * 在构造器没有显式委托调用时检查是否允许隐式调用父类无参构造器。
     *
     * 该规则只作用于 class；struct、interface、enum 等其他 class-like 声明不在这里
     * 承担隐式 super 构造器约束。
     */
    context(context: CheckerContext, reporter: DiagnosticReporter)
    private fun checkImplicitSuperRequirement(
        owner: CfirClassDeclaration,
        declaration: CfirConstructor,
    ) {
        val implicitSuperConstructors = declaration.implicitSuperConstructorsOrNull(owner) ?: return
        if (implicitSuperConstructors.isNotEmpty()) return

        // 无论父类没有无参构造器，还是只有当前上下文不可访问的无参构造器，
        // 隐式 super() 都属于“父类没有可用的非参数构造器”语义。只有显式
        // super(...) 才进入普通调用解析并报告 NO_MATCH_FUNCTION_DECLARATION_FOR_CALL。
        reporter.reportOn(
            source = declaration.implicitPrimaryConstructorOwner(context)?.classLikeNameDiagnosticSource()
                ?: declaration.constructorNameDiagnosticSource(),
            factory = CfirErrors.NO_NON_PARAM_CONSTRUCTOR_IN_SUPER_CLASS,
        )
    }
}

/**
 * 判断构造器是否是由 class-like 声明隐式生成的主构造器。
 *
 * 官方对这种构造器的隐式 `super()` 诊断落在 owner 类型名，而不是父类型引用或
 * 合成构造器 source 内的最后一个标识符。
 */
private fun CfirConstructor.implicitPrimaryConstructorOwner(context: CheckerContext): CfirClassDeclaration? {
    val classId = symbol.callableId.classId ?: return null
    val owner =
        context.session.symbolProvider
            .getClassLikeSymbolByClassId(classId)
            ?.cfir as? CfirClassDeclaration
            ?: return null
    val constructorSource = source ?: return null
    val ownerSource = owner.source ?: return null
    return owner.takeIf {
        constructorSource.startOffset == ownerSource.startOffset &&
                constructorSource.endOffset == ownerSource.endOffset
    }
}

/**
 * 判断父类无参构造器能否作为当前构造器的隐式 `super()` 目标。
 *
 * 官方会为没有显式 `this(...)` / `super(...)` 的 class 构造器合成 `super()`，
 * 然后通过普通候选可访问性过滤；因此这里不能只看父类是否存在无参构造器。
 */
context(context: CheckerContext)
private fun CfirConstructor.isVisibleForImplicitSuperCall(): Boolean {
    return when (status.visibility) {
        Visibilities.Public -> true
        Visibilities.Internal -> canSeePackageInternalConstructor()
        // 当前检查点已经确认目标是直接父类构造器；protected 允许继承链访问。
        Visibilities.Protected -> true
        Visibilities.Private -> canSeePrivateConstructorOwner()
        else -> true
    }
}

/** 判断 internal 构造器是否对当前文件包可见。 */
context(context: CheckerContext)
private fun CfirConstructor.canSeePackageInternalConstructor(): Boolean {
    val useSiteFile = context.containingFileSymbol?.cfir ?: return false
    val declarationFile = symbol.getContainingFile() ?: return false
    return canAccessPackageInternalDeclaration(
        useSitePackage = useSiteFile.packageDirective.packageFqName,
        declarationPackage = declarationFile.packageDirective.packageFqName,
    )
}

/** 判断 private 构造器 owner 是否等于当前声明栈中的 nominal owner。 */
context(context: CheckerContext)
private fun CfirConstructor.canSeePrivateConstructorOwner(): Boolean {
    val ownerClassId = symbol.getContainingClass()?.classId
        ?: symbol.callableId.classId
        ?: return false
    return context.containingDeclarations
        .asSequence()
        .filterIsInstance<CfirClassLikeSymbol<*>>()
        .any { ownerSymbol -> ownerSymbol.classId == ownerClassId }
}

/**
 * 构造器委托调用的源码形态。
 */
internal enum class ConstructorDelegationCallKind(
    /**
     * 用于诊断参数的源码关键字文本。
     */
    val keyword: String,
) {
    /**
     * 当前类内部的 `this(...)` 构造器委托。
     */
    THIS("this"),

    /**
     * 指向直接父类构造器的 `super(...)` 构造器委托。
     */
    SUPER("super"),
}

/**
 * 从 CFIR 表达式中抽取出的构造器委托调用信息。
 */
private data class ConstructorDelegationCall(
    /**
     * 委托调用的种类，用于决定后续语义规则和诊断关键字。
     */
    val kind: ConstructorDelegationCallKind,

    /**
     * 承载 `this(...)` 或 `super(...)` 的函数调用节点。
     */
    val call: CfirFunctionCall,

    /** `true` 时该调用只会在嵌套函数体执行，不会替代构造器自己的隐式 `super()`。 */
    val isInsideDeferredFunction: Boolean,
)

/**
 * 检查构造器委托调用实参中的成员访问是否发生在对象初始化完成之前。
 *
 * `this(...)` 与 `super(...)` 的参数位置分别映射到不同的访问场景，后续由成员初始化
 * 检查器复用同一套 before-initialization 诊断逻辑。
 */
context(context: CheckerContext, reporter: DiagnosticReporter)
private fun ConstructorDelegationCall.checkArgumentMemberAccessBeforeInitialization(owner: CfirClassDeclaration) {
    val place = when (kind) {
        ConstructorDelegationCallKind.THIS -> ConstructorMemberAccessPlace.THIS_DELEGATION_ARGUMENT
        ConstructorDelegationCallKind.SUPER -> ConstructorMemberAccessPlace.SUPER_DELEGATION_ARGUMENT
    }
    call.argumentList.arguments.forEach { argument ->
        argument.checkConstructorMemberAccessBeforeInitialization(owner, place)
    }
}

/**
 * 构造器 delegation 相关诊断都应该尽量锚定在 `this` / `super` 关键字本身，
 * 这样既贴近 Kotlin FIR 的报错体验，也能避免把整段调用都染成同一类构造器语义错误。
 */
private fun CfirFunctionCall.delegationDiagnosticSource() = calleeReference.source ?: source

/**
 * 将任意 CFIR 元素识别为构造器委托调用。
 *
 * 包装表达式会被展开；只有可识别为 `this` 或 `super` 构造器委托的函数调用才会返回。
 */
private fun CfirElement?.asDelegationCallOrNull(
    isInsideDeferredFunction: Boolean = false,
): ConstructorDelegationCall? {
    val call = constructorDelegationCallOrNull() ?: return null
    val kind = call.constructorDelegationKindOrNull() ?: return null
    return ConstructorDelegationCall(kind, call, isInsideDeferredFunction)
}

/**
 * 从元素中抽取构造器委托函数调用。
 *
 * 该函数作为内部工具开放给其他构造器规则复用，统一处理 wrapped expression 与
 * `CfirFunctionCallOrigin` / callee 名称两种识别来源。
 */
internal fun CfirElement?.constructorDelegationCallOrNull(): CfirFunctionCall? {
    if (this is CfirWrappedExpression) {
        return expression.constructorDelegationCallOrNull()
    }
    val call = this as? CfirFunctionCall ?: return null
    return call.takeIf { it.constructorDelegationKindOrNull() != null }
}

/**
 * 判断函数调用是否表示 `this(...)` 或 `super(...)` 构造器委托。
 *
 * 优先使用解析阶段写入的调用 origin；当 origin 不完整时，再根据 callee 名称兼容
 * 早期或错误恢复路径生成的 CFIR。
 */
internal fun CfirFunctionCall.constructorDelegationKindOrNull(): ConstructorDelegationCallKind? {
    return when (origin.toDelegationKindOrNull()) {
        ConstructorDelegationCallKind.THIS -> ConstructorDelegationCallKind.THIS
        ConstructorDelegationCallKind.SUPER -> ConstructorDelegationCallKind.SUPER
        null -> when ((calleeReference as? CfirNamedReference)?.name?.asString()) {
            "this" -> ConstructorDelegationCallKind.THIS
            "super" -> ConstructorDelegationCallKind.SUPER
            else -> null
        }
    }
}

/**
 * 将函数调用 origin 映射为构造器委托种类。
 */
private fun CfirFunctionCallOrigin.toDelegationKindOrNull(): ConstructorDelegationCallKind? {
    return when (this) {
        CfirFunctionCallOrigin.ConstructorDelegationThis -> ConstructorDelegationCallKind.THIS
        CfirFunctionCallOrigin.ConstructorDelegationSuper -> ConstructorDelegationCallKind.SUPER
        else -> null
    }
}

/**
 * 收集构造器 body 中出现的所有 `this(...)` / `super(...)` 委托调用。
 *
 * 该遍历会深入子表达式，因此可以发现非法位置上的委托调用，随后由入口检查器统一报告。
 */
private fun org.cangnova.cangjie.cfir.expressions.CfirBlock.collectDelegationCalls(): List<ConstructorDelegationCall> {
    val result = mutableListOf<ConstructorDelegationCall>()
    var insideDeferredFunction = false
    acceptChildren(object : CfirVisitorVoid() {
        override fun visitElement(element: CfirElement) {
            val previousDeferredState = insideDeferredFunction
            if (element is CfirFunction) insideDeferredFunction = true
            try {
                element.asDelegationCallOrNull(insideDeferredFunction)?.let(result::add)
                element.acceptChildren(this, null)
            } finally {
                insideDeferredFunction = previousDeferredState
            }
        }
    }, null)
    return result
}

/**
 * 返回该构造器可隐式委托到的直接父类无必填参数构造器。
 *
 * 显式父类委托会取代合成 `super()`；首条 `this(...)` 则把父类委托责任交给目标构造器。
 * 嵌套函数体里的委托调用不属于构造器的直接执行路径，不能改变这项判定。
 */
context(context: CheckerContext)
internal fun CfirConstructor.implicitSuperConstructorsOrNull(owner: CfirClassDeclaration): List<CfirConstructor>? {
    if (owner !is CfirClass) return null

    val firstStatementDelegation = body?.statements?.firstOrNull().asDelegationCallOrNull()
    if (firstStatementDelegation?.kind == ConstructorDelegationCallKind.THIS) return null

    val delegationCalls = body?.collectDelegationCalls().orEmpty()
    if (delegationCalls.any { call ->
            call.kind == ConstructorDelegationCallKind.SUPER && !call.isInsideDeferredFunction
        }
    ) {
        return null
    }

    val superDeclaration = owner.directConcreteSuperDeclaration(context) ?: return null
    return superDeclaration.declarations
        .filterIsInstance<CfirConstructor>()
        .filter { constructor -> constructor.requiredParameterCount() == 0 }
        .filter { constructor -> constructor.isVisibleForImplicitSuperCall() }
}

/**
 * 计算构造器调用必须提供实参的参数数量。
 *
 * 带默认值的参数不计入必填数量，用于实参数量诊断和隐式无参构造器判断。
 */
internal fun CfirConstructor.requiredParameterCount(): Int =
    valueParameters.count { !it.cjmpDefaultParameterState().hasInitial }

/**
 * 解析 class-like 声明的直接具体父类声明。
 *
 * 接口父类型会被过滤；父类型分类统一决定合法父边和间接继承环是否进入构造器依赖。
 */
internal fun CfirClassDeclaration.directConcreteSuperDeclaration(
    context: CheckerContext,
): CfirClassDeclaration? {
    return superTypeRefs
        .mapNotNull { superTypeRef ->
            val dependencyType = superTypeRef
                .classifyDeclaredSupertype(context.session)
                .constructorDependencyTypeOrNull()
                ?: return@mapNotNull null
            dependencyType.toResolvedSuperDeclaration(context)
        }
        .firstOrNull { superDeclaration -> superDeclaration !is CfirInterface }
}

/**
 * 根据 cone 类型解析对应的 class-like 声明。
 *
 * 类型别名会先完全展开；解析优先使用 CFIR provider，缺失时再查询 symbol provider，
 * 覆盖源码声明与反序列化声明两类来源。
 */
private fun ConeCangJieType.toResolvedSuperDeclaration(context: CheckerContext): CfirClassDeclaration? {
    val expanded = fullyExpandTypeAlias(context)
    val classId = when (expanded) {
        is ConePrimitiveType -> expanded.kind.classId
        is ConeClassLikeType -> expanded.classId
        is ConeStructType -> expanded.classId
        is ConeEnumType -> expanded.classId
        is ConeTypeAliasType -> expanded.classId
        else -> null
    } ?: return null

    return (
        context.session.cfirProvider.getCfirClassifierByFqName(classId)
            ?: context.session.symbolProvider
                .getClassLikeSymbolByClassId(classId)
                ?.cfir
    ) as? CfirClassDeclaration
}

/**
 * 在构造器父类型解析场景下递归展开类型别名。
 *
 * visitedAliases 用于阻止循环类型别名导致无限展开；当内嵌 expandedType 缺失时回到
 * provider 查询 typealias 声明并读取其 resolved expanded typeRef。
 */
private fun ConeCangJieType.fullyExpandTypeAlias(context: CheckerContext): ConeCangJieType {
    var current = this
    val visitedAliases = linkedSetOf<ClassId>()
    while (current is ConeTypeAliasType && visitedAliases.add(current.classId)) {
        val embeddedExpandedType = current.expandedType
        if (embeddedExpandedType != null) {
            current = embeddedExpandedType
            continue
        }
        val typeAlias = context.session.cfirProvider.getCfirClassifierByFqName(current.classId) as? CfirTypeAlias
            ?: context.session.symbolProvider.getClassLikeSymbolByClassId(current.classId)?.cfir as? CfirTypeAlias
            ?: break
        val expandedType = (typeAlias.expandedTypeRef as? CfirResolvedTypeRef)?.coneType ?: break
        current = expandedType
    }
    return current
}

/**
 * 将 CFIR 原始类型种类映射为对应的内建 classId。
 */
private val org.cangnova.cangjie.cfir.types.PrimitiveTypeKind.classId: ClassId
    get() = ClassId.fromString(typeName)
