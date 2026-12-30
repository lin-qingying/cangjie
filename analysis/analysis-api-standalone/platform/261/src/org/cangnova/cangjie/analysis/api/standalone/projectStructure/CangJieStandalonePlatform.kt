package org.cangnova.cangjie.analysis.api.standalone.projectStructure

import com.intellij.openapi.extensions.ExtensionDescriptor
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.extensions.impl.ExtensionPointImpl
import com.intellij.openapi.util.IntellijInternalApi

/** 261 的扩展装配入口要求显式声明平台内部 API opt-in。 */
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
