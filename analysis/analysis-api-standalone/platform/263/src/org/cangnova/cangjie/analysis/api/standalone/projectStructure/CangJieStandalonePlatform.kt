package org.cangnova.cangjie.analysis.api.standalone.projectStructure

import com.intellij.openapi.extensions.ExtensionDescriptor
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.extensions.impl.ExtensionPointImpl

/** 263 已移除 IntellijInternalApi 标记，扩展注册仍调用同一 SDK 入口。 */
internal object CangJieStandalonePlatform : CangJieStandalonePlatformAdapter {
    override fun <T : Any> registerExtensions(
        point: ExtensionPointImpl<T>,
        descriptors: List<ExtensionDescriptor>,
        pluginDescriptor: PluginDescriptor,
    ) {
        point.registerExtensions(descriptors, pluginDescriptor, null)
    }
}
