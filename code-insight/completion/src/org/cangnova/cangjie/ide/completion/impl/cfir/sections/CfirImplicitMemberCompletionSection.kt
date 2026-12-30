package org.cangnova.cangjie.ide.completion.impl.cfir.sections

import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.completion.CaExtensionApplicabilityResult
import org.cangnova.cangjie.analysis.api.components.CaScopeKind
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaExtendSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaFileSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolUnavailableException
import org.cangnova.cangjie.analysis.api.types.CaType
import org.cangnova.cangjie.ide.completion.api.CompletionItemKind
import org.cangnova.cangjie.ide.completion.api.CompletionRequest
import org.cangnova.cangjie.ide.completion.api.CompletionSnapshot
import org.cangnova.cangjie.ide.completion.api.lookup.CompletionOrigin
import org.cangnova.cangjie.ide.completion.impl.cfir.CfirCompletionSection
import org.cangnova.cangjie.ide.completion.impl.shared.context.CompletionPositionKind
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjFile

/**
 * 隐式接收者与外围类型作用域成员候选。
 *
 * 在类/结构体/枚举/扩展的方法、属性访问器、构造器等非成员访问表达式位置，
 * 解析塔中包含当前外围类型的 [CaScopeKind.TYPE_SCOPE]（实例成员及继承成员）和
 * [CaScopeKind.STATIC_MEMBER_SCOPE]（静态成员）。本区段直接消费 Analysis 投影出的
 * 类型作用域与隐式接收者，不通过 PSI 遍历类体，确保继承成员、静态上下文过滤、
 * extend 成员和可见性与编译器解析塔同源，并赋予 [CompletionOrigin.MEMBER] 排序来源
 * 使其稳定排在顶层和库索引候选之前。
 */
@OptIn(CaExperimentalApi::class)
class CfirImplicitMemberCompletionSection :
    CfirCompletionSection(
        id = ID,
        executionPriority = PRIORITY,
        supportedPositionKinds =
            setOf(
                CompletionPositionKind.EXPRESSION,
                CompletionPositionKind.FUNCTION_BODY,
                CompletionPositionKind.CODE_FRAGMENT_EXPRESSION,
                CompletionPositionKind.CODE_FRAGMENT_BLOCK,
                CompletionPositionKind.NAMED_ARGUMENT,
                CompletionPositionKind.OPERATOR,
            ),
    ) {
    /**
     * 计算当前位置通过隐式接收者或外围类型直接可达的成员候选。
     */
    override fun compute(request: CompletionRequest): List<CompletionSnapshot> {
        val position = request.completionPosition
        val prefix = request.prefix
        val file = position.containingCjFile ?: return emptyList()
        return analyze(file) {
            val scopeContext = file.scopeContext(position)
            val memberScopes =
                scopeContext.scopes.filter {
                    it.kind == CaScopeKind.TYPE_SCOPE || it.kind == CaScopeKind.STATIC_MEMBER_SCOPE
                }
            val implicitReceivers = scopeContext.implicitReceivers
            if (memberScopes.isEmpty() && implicitReceivers.isEmpty()) return@analyze emptyList()

            val fileSymbol: CaFileSymbol = file.symbol
            val visibilityChecker = createUseSiteVisibilityChecker(fileSymbol, null, position)

            // 先收集隐式接收者上适用且可见的 extend 成员，确保后续将来自 extend 的成员正确归类为 EXTEND_MEMBER。
            val extendMembers = linkedMapOf<String, CaCallableSymbol>()
            for (receiver in implicitReceivers) {
                for (extend in getExtendSymbols(receiver.type)) {
                    if (!appliesTo(extend, receiver.type, position)) continue
                    for (symbol in extend.declaredMemberScope.callables { true }) {
                        if (!symbol.isCompletableIdentifier()) continue
                        if (!symbol.matchesPrefix(prefix)) continue
                        if (!visibilityChecker.isVisible(symbol)) continue
                        extendMembers.putIfAbsent(callableIdentityKey(symbol), symbol)
                    }
                }
            }

            buildList<CompletionSnapshot> {
                for (entry in memberScopes) {
                    val isStaticScope = entry.kind == CaScopeKind.STATIC_MEMBER_SCOPE
                    for (symbol in entry.scope.callables { true }) {
                        if (!symbol.isCompletableIdentifier()) continue
                        if (!symbol.matchesPrefix(prefix)) continue
                        if (!visibilityChecker.isVisible(symbol)) continue
                        val fromExtend = !isStaticScope && callableIdentityKey(symbol) in extendMembers
                        val itemKind =
                            when {
                                fromExtend -> CompletionItemKind.EXTEND_MEMBER
                                isStaticScope -> CompletionItemKind.STATIC_MEMBER
                                else -> CompletionItemKind.MEMBER
                            }
                        val origin = if (fromExtend) CompletionOrigin.EXTEND else CompletionOrigin.MEMBER
                        snapshotOrNull {
                            callableSnapshot(
                                symbol = symbol,
                                kind = itemKind,
                                origin = origin,
                                documentStamp = request.documentStamp,
                            )
                        }?.let(::add)
                    }
                }
                for (symbol in extendMembers.values) {
                    val key = callableIdentityKey(symbol)
                    if (none { it.identity.deduplicationKey == key }) {
                        snapshotOrNull {
                            callableSnapshot(
                                symbol = symbol,
                                kind = CompletionItemKind.EXTEND_MEMBER,
                                origin = CompletionOrigin.EXTEND,
                                documentStamp = request.documentStamp,
                            )
                        }?.let(::add)
                    }
                }
            }.distinctByIdentity()
        }
    }

    /** 隔离单个不可恢复符号，避免拖垮整段隐式成员补全。 */
    private inline fun snapshotOrNull(render: () -> CompletionSnapshot): CompletionSnapshot? =
        try {
            render()
        } catch (unavailable: CaSymbolUnavailableException) {
            unavailable.logCompletionDegradation("implicit member")
            null
        }

    /**
     * 判断 extend 是否对隐式接收者适用；未知状态保留候选避免误杀。
     */
    private fun CaSession.appliesTo(
        extend: CaExtendSymbol,
        receiverType: CaType,
        useSite: CjElement,
    ): Boolean =
        when (checkExtensionApplicability(extend, receiverType, useSite)) {
            is CaExtensionApplicabilityResult.ReceiverMismatch -> false
            is CaExtensionApplicabilityResult.ConstraintUnsatisfied -> false
            else -> true
        }

    companion object {
        /** 区段标识。 */
        const val ID: String = "cfir.implicitMember"

        /**
         * 执行优先级：位于局部词法区段（10）之后、显式成员区段（20）与顶层/索引区段（30/60）之前。
         */
        const val PRIORITY: Int = 15
    }
}
