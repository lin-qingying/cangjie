/*
 * Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors.
 * Use of this source code is governed by the Apache 2.0 license that can be found in the license/LICENSE.txt file.
 */

package org.cangnova.cangjie.generators.tree.imports

import java.util.SortedMap
import java.util.SortedSet

/**
 * 用于收集 [TypeRef] 所需导入，并输出 import 列表。
 */
internal class ImportCollector(currentPackage: String) : ImportCollecting {

    companion object {
        private val STAR = sortedSetOf("*")
    }

    /**
     * 包名到导入实体集合的映射。
     */
    private val imports: SortedMap<String, SortedSet<String>> = sortedMapOf()

    /**
     * 这些包中的实体不会显式导入。
     *
     * 参见 [默认导入列表](https://kotlinlang.org/docs/packages.html#default-imports)。
     */
    private val ignoredPackages =
        hashSetOf(
            currentPackage,
            "kotlin",
            "kotlin.annotation",
            "kotlin.collections",
            "kotlin.comparisons",
            "kotlin.io",
            "kotlin.ranges",
            "kotlin.sequences",
            "kotlin.text",
            "java.lang",
        )

    /**
     * 保留模型实际请求的显式导入，避免字段数量变化使生成文件突然产生通配符导入。
     * 只有模型显式请求整个包时才输出星号导入。
     */
    private fun addImport(
        packageName: String,
        entity: String,
    ) {
        if (packageName in ignoredPackages) return
        val entities = imports.computeIfAbsent(packageName) { sortedSetOf() }
        if (entities === STAR) return
        if (entity == "*") {
            imports[packageName] = STAR
            return
        }
        entities.add(entity)
    }

    /**
     * 添加 importable 描述的导入。
     */
    override fun addImport(importable: Importable) {
        addImport(importable.packageName, importable.typeName)
    }

    /**
     * 按完整限定名字母序输出导入，并把 JVM/Kotlin 平台导入放在末尾。
     *
     * @return 若至少输出了一条导入则为 `true`，否则为 `false`。
     */
    fun printAllImports(printer: Appendable): Boolean {
        val qualifiedImports =
            imports
                .flatMap { (packageName, entities) ->
                    entities.map { entity -> "$packageName.$entity" }
                }.sortedWith(
                    compareBy<String> { qualifiedName ->
                        when {
                            qualifiedName.startsWith("java.") -> 1
                            qualifiedName.startsWith("javax.") -> 2
                            qualifiedName.startsWith("kotlin.") -> 3
                            else -> 0
                        }
                    }.thenBy { it },
                )
        for (qualifiedName in qualifiedImports) {
            printer.append("import ", qualifiedName, "\n")
        }
        return qualifiedImports.isNotEmpty()
    }
}
