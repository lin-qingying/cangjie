/*
 * Copyright 2026 LinQingYing. and contributors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * The use of this source code is governed by the Apache License 2.0,
 * which allows users to freely use, modify, and distribute the code,
 * provided they adhere to the terms of the license.
 *
 * The software is provided "as-is", and the authors are not responsible for
 * any damages or issues arising from its use.
 *
 */

package org.cangnova.cangjie.test.frontend

import org.cangnova.cangjie.cfir.analysis.checkers.MppCheckerKind

import org.cangnova.cangjie.cfir.declarations.CfirFile
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnostic
import org.cangnova.cangjie.cfir.diagnostics.Severity
import org.cangnova.cangjie.cfir.diagnostics.impl.DiagnosticsCollectorImpl
import org.cangnova.cangjie.cfir.pipeline.runCheckers
import org.cangnova.cangjie.cfir.pipeline.reportParsingDiagnostics
import org.cangnova.cangjie.cfir.session.lazyDeclarationResolver
import org.cangnova.cangjie.test.model.DependencyKind
import org.cangnova.cangjie.test.model.TestModule
import org.cangnova.cangjie.test.services.TestService
import org.cangnova.cangjie.test.services.TestServices

/**
 * 定义 `CfirDiagnosticsMap` 类型别名，统一CFIR 前端测试中的回调或构造签名。
 */
private typealias CfirDiagnosticsMap = Map<CfirFile, List<CjDiagnostic>>

/**
 * 表示 `CfirDiagnosticCollectorService`，承载CFIR 前端测试中的配置数据、测试产物或处理步骤。
 */
open class CfirDiagnosticCollectorService(
    @Suppress("UNUSED_PARAMETER") val testServices: TestServices,
) : TestService {
    /**
     * 保存 `cache`，供CFIR 前端测试在测试执行期间读取或传递。
     */
    private val cache: MutableMap<CfirOutputArtifact, CfirDiagnosticsMap> = mutableMapOf()

    /**
     * 提供 `getFrontendDiagnosticsForModule` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    open fun getFrontendDiagnosticsForModule(info: CfirOutputArtifact): CfirDiagnosticsMap {
        return cache.getOrPut(info) { computeDiagnostics(info) }
    }

    /**
     * 保存 `containsErrorDiagnostics`，供CFIR 前端测试在测试执行期间读取或传递。
     */
    val containsErrorDiagnostics: Boolean
        get() = cache.values.any { perFile ->
            perFile.values.flatten().any { it.severity == Severity.ERROR }
        }

    /**
     * 执行 `containsErrors` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    fun containsErrors(info: CfirOutputArtifact): Boolean {
        return getFrontendDiagnosticsForModule(info).values.flatten().any { it.severity == Severity.ERROR }
    }

    /**
     * 提供 `computeDiagnostics` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun computeDiagnostics(info: CfirOutputArtifact): CfirDiagnosticsMap {
        val allFiles = info.partsForDependsOnModules.flatMap { it.firFilesByTestFile.values }
        val diagnosticsByFile = linkedMapOf<CfirFile, MutableList<CjDiagnostic>>()
        allFiles.forEach { diagnosticsByFile[it] = mutableListOf() }
        val platformPart = info.partsForDependsOnModules.last()
        // 依赖 part 的语法已经在其自身 frontend invocation 中发布；当前单元只重放本 part 的输入。
        // Common/Platform 语义轮次仍读取完整依赖图，不能借其依赖文件集合重复发布 parser WARNING。
        val parsingCollector = DiagnosticsCollectorImpl()
        val parsingFiles = platformPart.firFilesByTestFile.values
        parsingCollector.reportParsingDiagnostics(parsingFiles)
        for (file in parsingFiles) {
            diagnosticsByFile.getValue(file).addAll(parsingCollector.diagnosticsByFilePath[file.sourceFile?.path].orEmpty())
        }

        val lazyDeclarationResolver = platformPart.session.lazyDeclarationResolver

        lazyDeclarationResolver.disableLazyResolveContractChecksInside {
            for (part in info.partsForDependsOnModules) {
                val diagnosticsCollector = DiagnosticsCollectorImpl()
                val diagnostics = part.session.runCheckers(
                    scopeSession = part.scopeSession,
                    firFiles = part.firFilesByTestFile.values,
                    diagnosticsCollector = diagnosticsCollector,
                    mppCheckerKind = MppCheckerKind.Common,
                    includeParsingDiagnostics = false,
                )
                appendComputedDiagnostics(diagnostics, diagnosticsByFile)
            }
            val partsByModule = info.partsForDependsOnModules.associateBy { it.module }
            val dependsOnClosureByModule =
                info.partsForDependsOnModules.associate { part ->
                    part.module to collectTransitiveDependsOnModules(part.module, partsByModule.keys)
                }
            val refinedModules = dependsOnClosureByModule.values.flatten().toSet()
            for (part in info.partsForDependsOnModules) {
                // 只有作为 CJMP refinement (dependsOn) 依赖的 common 模块才交由下游平台 session 检查；
                // 普通 source 依赖模块（如 main(dep) -> dep(labels) 中的 labels）不在下游 session 的直接依赖中，
                // 必须留在自身 session 中运行 Platform checkers。
                if (part.module in refinedModules) continue
                val platformFiles =
                    buildList {
                        dependsOnClosureByModule.getValue(part.module).forEach { refinedModule ->
                            partsByModule[refinedModule]?.firFilesByTestFile?.values?.let(::addAll)
                        }
                        addAll(part.firFilesByTestFile.values)
                    }
                appendComputedDiagnostics(
                    part.session.runCheckers(
                        scopeSession = part.scopeSession,
                        firFiles = platformFiles,
                        diagnosticsCollector = DiagnosticsCollectorImpl(),
                        mppCheckerKind = MppCheckerKind.Platform,
                        includeParsingDiagnostics = false,
                    ),
                    diagnosticsByFile,
                )
            }
        }

        return diagnosticsByFile.mapValues { (_, value) -> value.toList() }
    }

    /** 收集 [module] 在当前 artifact 中可见的传递 `dependsOn` 源模块集合（不含自身）。 */
    private fun collectTransitiveDependsOnModules(
        module: TestModule,
        availableModules: Set<TestModule>,
    ): Set<TestModule> {
        val result = linkedSetOf<TestModule>()

        fun visit(current: TestModule) {
            for (dependency in current.dependsOnDependencies) {
                if (dependency.kind != DependencyKind.Source) continue
                val target = dependency.dependencyModule ?: continue
                if (target in availableModules && target != module && result.add(target)) {
                    visit(target)
                }
            }
        }
        visit(module)
        return result
    }

    /**
     * 提供 `appendComputedDiagnostics` 对应的CFIR 前端测试流程，维持测试框架的阶段契约。
     */
    private fun appendComputedDiagnostics(
        diagnostics: CfirDiagnosticsMap,
        destination: MutableMap<CfirFile, MutableList<CjDiagnostic>>,
    ) {
        for ((file, fileDiagnostics) in diagnostics) {
            if (fileDiagnostics.isEmpty()) continue
            destination.getOrPut(file) { mutableListOf() }.addAll(fileDiagnostics)
        }
    }
}

/**
 * 保存 `TestServices.cfirDiagnosticCollectorService`，供CFIR 前端测试在测试执行期间读取或传递。
 */
val TestServices.cfirDiagnosticCollectorService: CfirDiagnosticCollectorService by TestServices.testServiceAccessor()
