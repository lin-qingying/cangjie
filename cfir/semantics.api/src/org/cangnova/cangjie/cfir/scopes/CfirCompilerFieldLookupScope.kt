package org.cangnova.cangjie.cfir.scopes

import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.types.ConeCangJieType
import org.cangnova.cangjie.name.Name

/** 编译器字段查找保留声明、实例化 owner 和 extend 来源，不执行用户成员访问检查。 */
data class CfirCompilerFieldLookupCandidate(
    val symbol: CfirBasedSymbol<*>,
    val ownerType: ConeCangJieType?,
    val provenance: CfirCallableLookupProvenance,
)

/**
 * 对应官方 FieldLookup 的编译器查询；使用已准备父图，并保留私有成员和非函数声明。
 *
 * 与普通用户调用的 effective scope 分开表达语义，避免修改用户可见的继承与访问规则。
 */
interface CfirCompilerFieldLookupScope {
    fun processCompilerFieldsByName(
        name: Name,
        useSiteFile: CfirFile,
        processor: (CfirCompilerFieldLookupCandidate) -> Unit,
    )
}
