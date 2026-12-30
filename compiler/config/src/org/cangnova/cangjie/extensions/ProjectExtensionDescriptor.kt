package org.cangnova.cangjie.extensions

import com.intellij.openapi.extensions.ExtensionPoint
import com.intellij.openapi.extensions.ExtensionPointName
import com.intellij.openapi.project.Project
import java.lang.reflect.Modifier

/**
 * Mirrors Kotlin's lightweight extension descriptor model.
 */
abstract class ExtensionPointDescriptor<T : Any>(
    /**
     * IntelliJ 扩展点名称。
     */
    val name: String,
    /**
     * 扩展点接受的扩展实例类型。
     */
    val extensionClass: Class<T>,
)

/**
 * 项目级扩展点描述符，负责在 headless project 环境中按需注册和读取扩展实例。
 */
open class ProjectExtensionDescriptor<T : Any>(
    name: String,
    extensionClass: Class<T>,
) : ExtensionPointDescriptor<T>(name, extensionClass) {
    /**
     * IntelliJ 平台使用的项目扩展点名称对象。
     */
    val extensionPointName: ExtensionPointName<T> = ExtensionPointName.create(name)

    /**
     * 在指定 project 的扩展区中注册该扩展点；已经注册时保持幂等。
     */
    fun registerExtensionPoint(project: Project) {
        if (project.extensionArea.hasExtensionPoint(extensionPointName.name)) return
        // 与Core helper相同的类型协议直接交给公开扩展区，不让配置模块依赖headless装配实现。
        val kind =
            if (extensionClass.isInterface || Modifier.isAbstract(extensionClass.modifiers)) {
                ExtensionPoint.Kind.INTERFACE
            } else {
                ExtensionPoint.Kind.BEAN_CLASS
            }
        project.extensionArea.registerExtensionPoint(
            extensionPointName.name,
            extensionClass.name,
            kind,
            false,
        )
    }

    /**
     * 在指定 project 中注册一个扩展实例。
     */
    fun registerExtension(project: Project, extension: T) {
        registerExtensionPoint(project)
        val extensionPoint = project.extensionArea.getExtensionPoint(extensionPointName)
        if (extension !in extensionPoint.extensions) {
            extensionPoint.registerExtension(extension, project)
        }
    }

    /**
     * 读取指定 project 中该扩展点的全部扩展实例。
     */
    fun getInstances(project: Project): List<T> {
        val projectArea = project.extensionArea
        if (!projectArea.hasExtensionPoint(extensionPointName.name)) return emptyList()
        return projectArea.getExtensionPoint(extensionPointName).extensions.toList()
    }
}
