package org.cangnova.cangjie.lsp.server

import com.intellij.openapi.application.ReadAction
import org.cangnova.cangjie.analysis.api.CaExperimentalApi
import org.cangnova.cangjie.analysis.api.analyze
import org.cangnova.cangjie.analysis.api.projectStructure.CaSourceModule
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getOrBuildCfirFile
import org.cangnova.cangjie.analysis.low.level.api.cfir.api.getResolutionFacade
import org.cangnova.cangjie.cfir.declarations.CfirClass
import org.cangnova.cangjie.cfir.declarations.CfirNamedFunction
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.resolvePhase
import org.cangnova.cangjie.cfir.expressions.CfirLazyBlock
import org.cangnova.cangjie.lsp.framework.AbstractLspIntegrationTest
import org.cangnova.cangjie.lsp.state.LspTextDocument
import org.cangnova.cangjie.lsp.testkit.LspIntegrationTestConnection
import org.cangnova.cangjie.lsp.testkit.LspWorkspaceFixtureBuilder
import org.cangnova.cangjie.psi.CjFile
import org.eclipse.lsp4j.ReferenceContext
import org.eclipse.lsp4j.ReferenceParams
import org.eclipse.lsp4j.TextDocumentIdentifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** 引用搜索只解析名称候选；无关文件的函数体不能因一次接口引用查询进入 BODY_RESOLVE。 */
class LspReferenceCandidateScopeTest : AbstractLspIntegrationTest() {
    override val autoCreateDefaultSession = false

    /** 导出指令清单换代必须重读实际 bridge overlay，保持别名名称而把目标与引用切到新的原始声明。 */
    @OptIn(CaExperimentalApi::class)
    @Test
    fun `changed source reexport target refreshes explicit and star aliases without old import inventory`() {
        val originals = "package base\npublic class OriginalA {}\npublic class OriginalB {}"
        val bridgeA = "package bridge\npublic import base.OriginalA as Alias"
        val bridgeB = "package bridge\npublic import base.OriginalB as Alias"
        val explicit = "package app\nimport bridge.Alias as LocalAlias\nfunc create(): LocalAlias { return LocalAlias() }"
        val star = "package other\nimport bridge.*\nfunc create(): Alias { return Alias() }"
        LspWorkspaceFixtureBuilder()
            .source("Originals.cj", originals)
            .source("Bridge.cj", bridgeA)
            .source("Explicit.cj", explicit)
            .source("Star.cj", star)
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { connection ->
                    connection.initialize(fixture.initializeParams())
                    connection.initialized()
                    val paths = listOf("Originals.cj", "Bridge.cj", "Explicit.cj", "Star.cj")
                    paths.forEach { file -> connection.openDocument(fixture.uri("src/$file"), fixture.text("src/$file")) }
                    paths.forEach { file ->
                        connection.awaitPublishedDiagnostics(fixture.uri("src/$file")) { report ->
                            report.version == 1 && report.diagnostics.none { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }
                        }
                    }
                    val context = connection.server.context
                    val project = context.environment.project
                    val structure = context.projectStructureState
                    val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single()
                    val oldSourceSession =
                        ReadAction.compute<org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession, RuntimeException> {
                            module.getResolutionFacade(project).useSiteCfirSession
                        }

                    fun assertImportedTargets(target: String) =
                        ReadAction.run<RuntimeException> {
                            for (file in module.psiRoots.filterIsInstance<CjFile>().filter {
                                it.name == "Explicit.cj" || it.name == "Star.cj"
                            }) {
                                analyze(file) {
                                    val visibleName = if (file.name == "Explicit.cj") "LocalAlias" else "Alias"
                                    val imports = file.importingScopeContext.scopes.filter { it.kind.isExplicitImporting }
                                    assertTrue(
                                        imports.any { entry ->
                                            entry.scope.getPossibleClassifierNames().any {
                                                it.asString() ==
                                                    visibleName
                                            }
                                        },
                                    )
                                    val symbols =
                                        imports.flatMap {
                                            it.scope
                                                .classifiers(
                                                    listOf(
                                                        org.cangnova.cangjie.name.Name
                                                            .identifier(visibleName),
                                                    ),
                                                ).toList()
                                        }
                                    assertTrue(symbols.isNotEmpty())
                                    assertEquals(
                                        setOf(target),
                                        symbols
                                            .filterIsInstance<org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol>()
                                            .map { it.classId?.asSingleFqName()?.asString() }
                                            .toSet(),
                                    )
                                }
                            }
                        }
                    val originalUri = fixture.uri("src/Originals.cj")
                    val document = LspTextDocument(originalUri, "cangjie", 1, originals)
                    val explicitDocument = LspTextDocument(fixture.uri("src/Explicit.cj"), "cangjie", 1, explicit)
                    val starDocument = LspTextDocument(fixture.uri("src/Star.cj"), "cangjie", 1, star)

                    fun references(name: String) =
                        connection.references(
                            ReferenceParams(
                                TextDocumentIdentifier(originalUri),
                                document.positionAt(originals.indexOf(name) + 1),
                                ReferenceContext(false),
                            ),
                        )

                    fun assertCallReferences(locations: List<org.eclipse.lsp4j.Location>) {
                        assertTrue(
                            locations.any {
                                it.uri == explicitDocument.uri &&
                                    it.range.start == explicitDocument.positionAt(explicit.indexOf("LocalAlias()"))
                            },
                            locations.toString(),
                        )
                        assertTrue(
                            locations.any {
                                it.uri == starDocument.uri &&
                                    it.range.start == starDocument.positionAt(star.indexOf("Alias()"))
                            },
                            locations.toString(),
                        )
                    }
                    assertImportedTargets("base.OriginalA")
                    assertCallReferences(references("OriginalA"))
                    assertTrue(references("OriginalB").isEmpty(), "未导出的原始 B 声明不能提前获得 A 的别名引用")
                    connection.clearPublishedDiagnostics()
                    val bridgeUri = fixture.uri("src/Bridge.cj")
                    connection.changeDocument(bridgeUri, bridgeB, 2)
                    connection.awaitPublishedDiagnostics(bridgeUri) { report ->
                        report.version == 2 && report.diagnostics.none { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }
                    }
                    for (file in listOf("Explicit.cj", "Star.cj")) {
                        connection.awaitPublishedDiagnostics(fixture.uri("src/$file")) { report ->
                            report.version == 1 && report.diagnostics.none { it.severity == org.eclipse.lsp4j.DiagnosticSeverity.Error }
                        }
                    }
                    assertFalse(oldSourceSession.isValid, "导出指令换代必须退休旧 source session")
                    val newSourceSession =
                        ReadAction.compute<org.cangnova.cangjie.analysis.low.level.api.cfir.sessions.LLCfirSession, RuntimeException> {
                            module.getResolutionFacade(project).useSiteCfirSession
                        }
                    assertNotSame(oldSourceSession, newSourceSession)
                    assertTrue(newSourceSession.isValid)
                    assertImportedTargets("base.OriginalB")
                    assertCallReferences(references("OriginalB"))
                    assertTrue(references("OriginalA").isEmpty(), "新导出指令不能复用旧 OriginalA 的 imports 清单或别名引用")
                    ReadAction.run<RuntimeException> {
                        val currentBridge = requireNotNull(structure.openDocumentSnapshot(bridgeUri))
                        assertEquals(2, currentBridge.document.version)
                        assertEquals(bridgeB, currentBridge.psiFile.text)
                    }
                }
            }
    }

    /** 正式 imported scope 的可见名保留改名重导出；文本 FQName 前筛不能丢失再次别名或 star 使用。 */
    @OptIn(CaExperimentalApi::class)
    @Test
    fun `references include renamed reexports through explicit and star imports`() {
        val original = "package base\npublic class Original {}"
        val explicit = "package app\nimport bridge.PublicAlias as LocalAlias\nfunc create(): LocalAlias { return LocalAlias() }"
        val star = "package other\nimport bridge.*\nfunc create(): PublicAlias { return PublicAlias() }"
        LspWorkspaceFixtureBuilder()
            .source("Original.cj", original)
            .source("Export.cj", "package bridge\npublic import base.Original as PublicAlias")
            .source("Explicit.cj", explicit)
            .source("Star.cj", star)
            .build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { session ->
                    session.initialize(fixture.initializeParams())
                    session.initialized()
                    val uri = fixture.uri("src/Original.cj")
                    session.openDocument(uri, original)
                    ReadAction.run<RuntimeException> {
                        val module =
                            session.server.context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        for (file in module.psiRoots.filterIsInstance<CjFile>().filter {
                            it.name == "Explicit.cj" || it.name == "Star.cj"
                        }) {
                            analyze(file) {
                                val expectedName = if (file.name == "Explicit.cj") "LocalAlias" else "PublicAlias"
                                val imported = file.importingScopeContext.scopes.filter { it.kind.isExplicitImporting }
                                assertTrue(
                                    imported.any { entry ->
                                        entry.scope.getPossibleClassifierNames().any {
                                            it.asString() ==
                                                expectedName
                                        }
                                    },
                                )
                                assertTrue(
                                    imported
                                        .flatMap {
                                            it.scope
                                                .classifiers(
                                                    listOf(
                                                        org.cangnova.cangjie.name.Name
                                                            .identifier(expectedName),
                                                    ),
                                                ).toList()
                                        }.any {
                                            (it as? org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol)
                                                ?.classId
                                                ?.asSingleFqName()
                                                ?.asString() ==
                                                "base.Original"
                                        },
                                )
                            }
                        }
                    }
                    val document = LspTextDocument(uri, "Cangjie", 1, original)
                    val references =
                        session.references(
                            ReferenceParams(
                                TextDocumentIdentifier(uri),
                                document.positionAt(original.indexOf("Original")),
                                ReferenceContext(false),
                            ),
                        )
                    val explicitDocument = LspTextDocument(fixture.uri("src/Explicit.cj"), "Cangjie", 1, explicit)
                    val starDocument = LspTextDocument(fixture.uri("src/Star.cj"), "Cangjie", 1, star)
                    assertTrue(
                        references.any {
                            it.uri == explicitDocument.uri &&
                                it.range.start == explicitDocument.positionAt(explicit.indexOf("LocalAlias()"))
                        },
                        references.toString(),
                    )
                    assertTrue(
                        references.any {
                            it.uri == starDocument.uri &&
                                it.range.start == starDocument.positionAt(star.indexOf("PublicAlias()"))
                        },
                        references.toString(),
                    )
                }
            }
    }

    @Test
    fun `interface references preserve unrelated function bodies`() {
        val text = "package sample\ninterface Used {}\nclass Consumer <: Used {}"
        LspWorkspaceFixtureBuilder()
            .source("Main.cj", text)
            .source(
                "Other.cj",
                (
                    "package sample\nimport std.core.String as number\nfunc unrelated(): Int64 { let " +
                        "number = 1; return number |> identity }\n"
                ) +
                    "func identity(value: Int64): Int64 { return value }\n" +
                    "class Other { private let value: Int64 = 1; func read(): Int64 { return this.value } }",
            ).build()
            .use { fixture ->
                LspIntegrationTestConnection.create(defaultServerOptions()).use { session ->
                    session.initialize(fixture.initializeParams())
                    session.initialized()
                    val uri = fixture.uri("src/Main.cj")
                    session.openDocument(uri, text)
                    ReadAction.run<RuntimeException> {
                        val module =
                            session.server.context.projectStructureState.allSourceLikeModules
                                .filterIsInstance<CaSourceModule>()
                                .single()
                        val file = module.psiRoots.filterIsInstance<CjFile>().single { it.name == "Other.cj" }
                        val cfir = file.getOrBuildCfirFile(module.getResolutionFacade(file.project))
                        val functions =
                            cfir.declarations.filterIsInstance<CfirNamedFunction>() +
                                cfir.declarations.filterIsInstance<CfirClass>().flatMap {
                                    it.declarations.filterIsInstance<CfirNamedFunction>()
                                }
                        assertTrue(functions.all { it.body is CfirLazyBlock }, "夹具前提：未查询的函数体应保持惰性")
                    }
                    val document = LspTextDocument(uri, "Cangjie", 1, text)
                    for (includeDeclaration in listOf(false, true)) {
                        val references =
                            session.references(
                                ReferenceParams(
                                    TextDocumentIdentifier(uri),
                                    document.positionAt(text.indexOf("Used")),
                                    ReferenceContext(includeDeclaration),
                                ),
                            )
                        assertEquals(if (includeDeclaration) 2 else 1, references.size)
                        assertTrue(references.any { it.range.start == document.positionAt(text.lastIndexOf("Used")) })
                    }
                    ReadAction.run<RuntimeException> {
                        val structure = session.server.context.projectStructureState
                        val module = structure.allSourceLikeModules.filterIsInstance<CaSourceModule>().single()
                        val file = module.psiRoots.filterIsInstance<CjFile>().single { it.name == "Other.cj" }
                        val cfir = file.getOrBuildCfirFile(module.getResolutionFacade(file.project))
                        val functions =
                            cfir.declarations.filterIsInstance<CfirNamedFunction>() +
                                cfir.declarations.filterIsInstance<CfirClass>().flatMap {
                                    it.declarations.filterIsInstance<CfirNamedFunction>()
                                }
                        assertTrue(functions.all { it.resolvePhase < CfirResolvePhase.BODY_RESOLVE })
                        assertTrue(functions.all { it.body is CfirLazyBlock })
                    }
                }
            }
    }
}
