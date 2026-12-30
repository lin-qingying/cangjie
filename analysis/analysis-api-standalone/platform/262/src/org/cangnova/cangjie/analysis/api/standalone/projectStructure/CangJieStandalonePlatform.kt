package org.cangnova.cangjie.analysis.api.standalone.projectStructure

import com.intellij.openapi.extensions.ExtensionDescriptor
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.extensions.impl.ExtensionPointImpl
import com.intellij.openapi.util.IntellijInternalApi

/** 262 保留扩展注册的内部 API opt-in，注册与通知参数沿用完整 SDK 协议。 */
internal object CangJieStandalonePlatform : CangJieStandalonePlatformAdapter {
    @OptIn(IntellijInternalApi::class)
    override fun <T : Any> registerExtensions(
        point: ExtensionPointImpl<T>,
        descriptors: List<ExtensionDescriptor>,
        pluginDescriptor: PluginDescriptor,
    ) {
        point.registerExtensions(descriptors, pluginDescriptor, null)
    }
}
