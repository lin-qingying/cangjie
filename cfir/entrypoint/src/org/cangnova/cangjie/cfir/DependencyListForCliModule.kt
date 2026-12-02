package org.cangnova.cangjie.cfir

import org.cangnova.cangjie.cfir.common.CfirBinaryDependenciesModuleData
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.deserialization.LibraryPathFilter
import org.cangnova.cangjie.cfir.deserialization.ModuleDataProvider
import org.cangnova.cangjie.cfir.deserialization.MultipleModuleDataProvider
import org.cangnova.cangjie.name.Name
import java.nio.file.Path
import java.nio.file.Paths

/**
 * CLI 源模块的依赖模块数据。
 *
 * 仓颉保留 Kotlin 的 regular / depends-on 依赖划分，但有意省略 friend dependencies，
 * 因为当前语言和模块模型不暴露 Kotlin friend-module 语义。
 *
 * @property regularDependencies 普通依赖模块。
 * @property dependsOnDependencies depends-on 依赖模块。
 * @property moduleDataProvider 按库路径查找模块数据的 provider。
 */
class DependencyListForCliModule internal constructor(
    /**
     * CLI 模块可见的普通二进制依赖模块。
     */
    val regularDependencies: List<CfirModuleData>,
    /**
     * CLI 模块通过 depends-on 关系继承的依赖模块。
     */
    val dependsOnDependencies: List<CfirModuleData>,
    /**
     * 根据库路径和模块数据查询依赖模块的 provider。
     */
    val moduleDataProvider: ModuleDataProvider,
) {
    /**
     * 依赖列表构建入口。
     */
    companion object {
        /**
         * 使用 builder DSL 构建依赖列表。
         */
        inline fun build(init: Builder.() -> Unit = {}): DependencyListForCliModule {
            return Builder().apply(init).build()
        }

        /**
         * 使用默认 regular / depends-on 依赖模块构建依赖列表。
         */
        inline fun build(
            mainModuleName: Name,
            init: Builder.BuilderForDefaultDependenciesModule.() -> Unit = {},
        ): DependencyListForCliModule {
            return build { defaultDependenciesSet(mainModuleName, init) }
        }
    }

    /**
     * CLI 依赖列表 builder。
     */
    class Builder {
        /**
         * 已注册的普通依赖模块。
         */
        private val allRegularDependencies: MutableSet<CfirBinaryDependenciesModuleData> = linkedSetOf()

        /**
         * 已注册的 depends-on 依赖模块。
         */
        private val allDependsOnDependencies: MutableSet<CfirBinaryDependenciesModuleData> = linkedSetOf()

        /** 默认 DSL 的 regular 模块负责承接显式 common 路径之外的剩余来源。 */
        @PublishedApi
        internal val defaultRegularDependencies: MutableList<CfirBinaryDependenciesModuleData> = mutableListOf()

        /**
         * 依赖模块到库路径过滤器输入的映射。
         */
        private val filtersMap: MutableMap<CfirBinaryDependenciesModuleData, MutableSet<Path>> = linkedMapOf()

        /**
         * 注册普通依赖模块及其可见路径。
         */
        fun dependencies(moduleData: CfirBinaryDependenciesModuleData, paths: Collection<String>) {
            dependencies(moduleData, paths, allRegularDependencies)
        }

        /**
         * 注册 depends-on 依赖模块及其可见路径。
         */
        fun dependsOnDependencies(moduleData: CfirBinaryDependenciesModuleData, paths: Collection<String>) {
            dependencies(moduleData, paths, allDependsOnDependencies)
        }

        /**
         * 创建并注册默认 regular / depends-on 依赖模块集合。
         */
        inline fun defaultDependenciesSet(
            mainModuleName: Name,
            init: BuilderForDefaultDependenciesModule.() -> Unit,
        ) {
            val dependencies = BuilderForDefaultDependenciesModule(
                regular = createData("<regular dependencies of ${mainModuleName.asString()}>"),
                dependsOn = createData("<dependsOn dependencies of ${mainModuleName.asString()}>"),
            )
            defaultRegularDependencies += dependencies.regular
            dependencies.apply(init)
        }

        /**
         * 创建二进制依赖模块数据。
         */
        fun createData(name: String): CfirBinaryDependenciesModuleData {
            return CfirBinaryDependenciesModuleData(Name.special(name))
        }

        /**
         * 默认依赖模块 DSL。
         *
         * @property regular 默认普通依赖模块。
         * @property dependsOn 默认 depends-on 依赖模块。
         */
        inner class BuilderForDefaultDependenciesModule(
            /**
             * 默认创建的普通依赖模块数据。
             */
            val regular: CfirBinaryDependenciesModuleData,
            /**
             * 默认创建的 depends-on 依赖模块数据。
             */
            val dependsOn: CfirBinaryDependenciesModuleData,
        ) {
            init {
                allRegularDependencies += regular
                allDependsOnDependencies += dependsOn
            }

            /**
             * 为默认普通依赖模块注册路径。
             */
            fun dependencies(paths: Collection<String>) {
                dependencies(regular, paths)
            }

            /**
             * 为默认 depends-on 依赖模块注册路径。
             */
            fun dependsOnDependencies(paths: Collection<String>) {
                paths.forEachIndexed { index, path ->
                    val parentModule = createData("${dependsOn.name.asString()}[${index + 1}]")
                    dependsOnDependencies(parentModule, listOf(path))
                }
            }
        }

        /**
         * 将依赖模块和路径写入指定目标集合。
         */
        private fun dependencies(
            moduleData: CfirBinaryDependenciesModuleData,
            paths: Collection<String>,
            destination: MutableSet<CfirBinaryDependenciesModuleData>,
        ) {
            destination += moduleData
            if (paths.isEmpty()) return

            val filterSet = filtersMap.getOrPut(moduleData) { linkedSetOf() }
            paths.mapTo(filterSet) { Paths.get(it).toAbsolutePath().normalize() }
        }

        /**
         * 构建不可变依赖列表。
         */
        fun build(): DependencyListForCliModule {
            val pathFiltersMap = filtersMap
                .filterValues { it.isNotEmpty() }
                .mapValues { (_, paths) ->
                    LibraryPathFilter.LibraryList(paths)
                }
                // common CJO 也可能出现在普通 classpath 中，其 depends-on 归属必须先确定。
                .entries.sortedBy {
                    when (it.key) {
                        in allDependsOnDependencies -> 1
                        in allRegularDependencies -> 3
                        else -> 4
                    }
                }.associate { (moduleData, filter) -> moduleData to filter }
                .toMutableMap<CfirModuleData, LibraryPathFilter>()

            val regularDependencies = allRegularDependencies.filterUsedModules(pathFiltersMap)
            val dependsOnDependencies = allDependsOnDependencies.filterUsedModules(pathFiltersMap)

            defaultRegularDependencies.singleOrNull()?.let { defaultRegular ->
                // depends-on 的精确 common 路径在前；默认 regular 接收剩余路径和无来源路径请求。
                pathFiltersMap.putIfAbsent(defaultRegular, LibraryPathFilter.TakeAll)
                if (defaultRegular !in regularDependencies) regularDependencies += defaultRegular
            }

            allRegularDependencies.singleOrNull()?.let { regularModule ->
                // 显式 regular 模块即使暂时没有登记路径仍属于 source module，但不扩大来源边界。
                val fallback = if (defaultRegularDependencies.any { it === regularModule }) {
                    LibraryPathFilter.TakeAll
                } else {
                    LibraryPathFilter.LibraryList(emptySet())
                }
                pathFiltersMap.putIfAbsent(regularModule, fallback)
                if (regularModule !in regularDependencies) {
                    regularDependencies += regularModule
                }
            }

            require(regularDependencies.isNotEmpty()) {
                "DependencyListForCliModule requires at least one regular dependency module"
            }

            val moduleDataProvider = MultipleModuleDataProvider(
                moduleDataWithFilters = pathFiltersMap,
                regularDependenciesModuleData = regularDependencies.first(),
                dependsOnDependenciesModuleData = dependsOnDependencies,
            )
            return DependencyListForCliModule(
                regularDependencies = regularDependencies,
                dependsOnDependencies = dependsOnDependencies,
                moduleDataProvider = moduleDataProvider,
            )
        }

        /**
         * 过滤出拥有路径过滤器的依赖模块。
         */
        private fun Collection<CfirBinaryDependenciesModuleData>.filterUsedModules(
            pathFiltersMap: Map<CfirModuleData, LibraryPathFilter>,
        ): MutableList<CfirBinaryDependenciesModuleData> {
            return filterTo(mutableListOf()) { it in pathFiltersMap }
        }
    }
}
