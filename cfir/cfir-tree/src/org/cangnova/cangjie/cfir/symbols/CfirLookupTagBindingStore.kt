package org.cangnova.cangjie.cfir.symbols

import com.google.common.collect.MapMaker
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.session.CfirSessionComponent

/**
 * 一个 session 内动态 classifier 绑定的弱身份登记。
 *
 * 仓颉宏发布会在原 session 中切换 source provider 的完整产品。动态 tag 的旧正/负缓存
 * 必须随该视图撤销；fixed-symbol tag 表达显式声明身份，不属于此登记。weakKeys 按对象
 * 身份保存，不能用仅按 ClassId 相等的普通弱 Map 合并多个使用点。
 */
private class CfirLookupTagBindingStore : CfirSessionComponent {
    private val tags = MapMaker().weakKeys().makeMap<ConeClassLikeLookupTagImpl, Boolean>()

    fun register(tag: ConeClassLikeLookupTagImpl) {
        tags[tag] = true
    }

    fun invalidate(session: CfirSession) {
        tags.keys.forEach { tag ->
            if (tag.boundSymbol?.first === session) tag.boundSymbol = null
        }
        tags.clear()
    }
}

private val CfirSession.lookupTagBindingStoreOrNull: CfirLookupTagBindingStore?
    by CfirSession.nullableSessionComponentAccessor()

/** 所有动态赋值共用登记，包括 raw 深复制直接写入的绑定。 */
internal fun CfirSession.registerLookupTagBinding(tag: ConeClassLikeLookupTagImpl) {
    val store =
        lookupTagBindingStoreOrNull ?: synchronized(this) {
            lookupTagBindingStoreOrNull ?: CfirLookupTagBindingStore().also {
                register(CfirLookupTagBindingStore::class, it)
            }
        }
    store.register(tag)
}

/** 调用方在语义视图切换的写屏障中撤销绑定，后续读取重新使用当前 symbol provider。 */
fun CfirSession.invalidateLookupTagBindings() {
    lookupTagBindingStoreOrNull?.invalidate(this)
}
