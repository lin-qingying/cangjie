package org.cangnova.cangjie.frontend.pipeline

import PackageFormat.DeclKind
import org.cangnova.cangjie.cfir.common.CfirModuleData
import org.cangnova.cangjie.cfir.common.CfirPlatform
import org.cangnova.cangjie.cfir.common.CfirSourceModuleData
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationAttributes
import org.cangnova.cangjie.cfir.declarations.CfirDeclarationOrigin
import org.cangnova.cangjie.cfir.declarations.CfirResolvePhase
import org.cangnova.cangjie.cfir.declarations.builder.buildFile
import org.cangnova.cangjie.cfir.declarations.builder.buildImport
import org.cangnova.cangjie.cfir.declarations.builder.buildPackageDirective
import org.cangnova.cangjie.cfir.resolve.providers.macro.CfirAnnotationMetadataBuilder
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroDefinitionEntry
import org.cangnova.cangjie.cfir.resolve.providers.macro.MacroResolutionContext
import org.cangnova.cangjie.cfir.resolve.providers.macro.PreMacroCfirFile
import org.cangnova.cangjie.cfir.resolve.providers.macro.bindMacroImports
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildMacroSymbolIndex
import org.cangnova.cangjie.cfir.resolve.providers.macro.buildPreMacroRawFiles
import org.cangnova.cangjie.cfir.serialization.cjo.CjoFunctionBodyInfo
import org.cangnova.cangjie.cfir.serialization.cjo.CjoFunctionInfo
import org.cangnova.cangjie.cfir.serialization.cjo.CjoPackageDeclaration
import org.cangnova.cangjie.cfir.serialization.cjo.CjoParameterInfo
import org.cangnova.cangjie.cfir.session.CfirSession
import org.cangnova.cangjie.cfir.symbols.CfirFileSymbol
import org.cangnova.cangjie.metadata.Attribute
import org.cangnova.cangjie.metadata.AttributePack
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.platform.CangJiePlatforms

/** 显式构造测试声明属性；实际 CJO 的属性仍必须来自原始元数据。 */
internal fun macroCjoTestAttributes(isMacro: Boolean): List<ULong> =
    AttributePack().apply { if (isMacro) setAttr(Attribute.MACRO_FUNC) }.toULongList()

/**
 * 构造完整的测试函数签名与参数声明。
 *
 * 默认夹具表达一参数普通宏；重载测试显式传入每个物理声明的参数数量。
 * 参数引用遵循 Package.allDecls 的 1-based 索引，不让生产 writer 推断缺失签名。
 */
internal fun macroCjoTestDeclarations(
    names: List<String>,
    macroNames: Set<String> = names.toSet(),
    parameterCounts: List<Int> = List(names.size) { 1 },
): List<CjoPackageDeclaration> {
    require(parameterCounts.size == names.size)
    require(parameterCounts.all { it >= 0 })
    val parameters = mutableListOf<CjoPackageDeclaration>()
    val functions =
        names.mapIndexed { functionIndex, name ->
            val count = parameterCounts[functionIndex]
            val references =
                List(count) { parameterIndex ->
                    val reference = (names.size + parameters.size + 1).toUInt()
                    parameters +=
                        CjoPackageDeclaration(
                            identifier = if (count == 2 && parameterIndex == 0) "attr" else "input$parameterIndex",
                            kind = DeclKind.FuncParam,
                            isTopLevel = false,
                            info = CjoParameterInfo(isNamed = false, isMember = false),
                        )
                    reference
                }
            CjoPackageDeclaration(
                identifier = name,
                attributes = macroCjoTestAttributes(name in macroNames),
                info =
                    CjoFunctionInfo(
                        body =
                            CjoFunctionBodyInfo(
                                parameterLists = listOf(references),
                                desugaredParameterLists = listOf(emptyList()),
                            ),
                    ),
            )
        }
    return functions + parameters
}

/** 把实际 artifact resolver 的定义交给公共文件级导入解析链，验证宏调用形态。 */
internal fun macroArtifactTestResolutionContext(definitions: List<MacroDefinitionEntry>): MacroResolutionContext {
    val session = object : CfirSession(CfirSession.Kind.Source) {}
    val module =
        CfirSourceModuleData(
            name = Name.identifier("macro-artifact-test"),
            dependencies = emptyList(),
            refinementDependencies = emptyList(),
            targetPlatform = CangJiePlatforms.defaultCangJiePlatform,
            platform = CfirPlatform.DEFAULT,
        ).also {
            it.bindSession(session)
            session.register(CfirModuleData::class, it)
        }
    val file =
        buildFile {
            source = null
            moduleData = module
            resolvePhase = CfirResolvePhase.RAW_CFIR
            origin = CfirDeclarationOrigin.Library
            attributes = CfirDeclarationAttributes.EMPTY
            symbol = CfirFileSymbol()
            name = "macro-artifact-test.cj"
            sourceFile = null
            sourceFileLinesMapping = null
            packageDirective =
                buildPackageDirective {
                    packageFqName = FqName("app")
                    isMacroPackage = false
                }
            imports +=
                definitions.map { it.packageFqName }.distinct().map { packageName ->
                    buildImport {
                        importedFqName = packageName
                        isAllUnder = true
                        aliasName = null
                        aliasSource = null
                    }
                }
        }
    val pre =
        buildPreMacroRawFiles(
            session,
            listOf(PreMacroCfirFile(file, annotationMetadata = CfirAnnotationMetadataBuilder())),
        )
    return bindMacroImports(pre, buildMacroSymbolIndex(pre, macroArtifactDefinitions = definitions)).forFile(file)
}
