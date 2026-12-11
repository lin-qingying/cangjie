package org.cangnova.cangjie.cfir.resolve.providers

import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol

/** 不可访问声明进入各解析入口后的统一处置。 */
enum class CfirLookupDisposition {
    /** 不参与名字/成员发现，保留普通 unresolved 或 not-member 路径。 */
    NOT_DISCOVERABLE,

    /** 不参与函数重载集，保留调用层的 no-match 结果。 */
    EXCLUDE_CALLABLE,

    /** 保留解析目标，由诊断层报告访问控制错误。 */
    REPORT_ACCESS_ERROR,
}

/** 共享 checker 的结构化结果。 */
sealed interface CfirAccessibilityResult {
    data object Accessible : CfirAccessibilityResult

    data class Inaccessible(
        /** 应作为诊断 owner 的真实声明符号。 */
        val reportingOwner: CfirBasedSymbol<*>,
        /** 当前入口如何消费不可访问结果。 */
        val disposition: CfirLookupDisposition,
    ) : CfirAccessibilityResult
}
