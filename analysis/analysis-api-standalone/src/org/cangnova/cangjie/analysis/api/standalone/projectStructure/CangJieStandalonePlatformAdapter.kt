package org.cangnova.cangjie.analysis.api.standalone.projectStructure

import com.intellij.openapi.extensions.ExtensionDescriptor
import com.intellij.openapi.extensions.PluginDescriptor
import com.intellij.openapi.extensions.impl.ExtensionPointImpl

/** Standalone 容器的平台协议；SDK 内部 API 标记的变化只在编译期平台实现中处理。 */
internal interface CangJieStandalonePlatformAdapter {
    /** 按平台的完整扩展注册协议装配 XML 声明，保持插件来源及延迟通知语义。 */
    fun <T : Any> registerExtensions(
        point: ExtensionPointImpl<T>,
        descriptors: List<ExtensionDescriptor>,
        pluginDescriptor: PluginDescriptor,
    )
}
