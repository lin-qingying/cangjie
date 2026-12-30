package org.cangnova.cangjie.cfir.scopes

import org.cangnova.cangjie.cfir.types.ConeDiagnostic
import org.cangnova.cangjie.name.Name

/** 名称空间尚未完成的语义依赖；没有候选时不能据此认定名称不存在。 */
interface CfirLookupCompletenessScope {
    val lookupIncompleteDiagnostics: List<ConeDiagnostic>

    /** 显式重导出只能影响实际导出的名字；完整名称空间查询仍使用上面的属性。 */
    fun lookupIncompleteDiagnostics(name: Name): List<ConeDiagnostic> = lookupIncompleteDiagnostics
}
