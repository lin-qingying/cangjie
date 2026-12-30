@file:OptIn(
    org.cangnova.cangjie.analysis.api.CaExperimentalApi::class,
    org.cangnova.cangjie.analysis.api.CaNonPublicApi::class,
    org.cangnova.cangjie.psi.CjNonPublicApi::class,
    org.cangnova.cangjie.psi.CjImplementationDetail::class,
)

package org.cangnova.cangjie.documentation.resolve

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.cangnova.cangjie.analysis.api.CaSession
import org.cangnova.cangjie.analysis.api.components.containingDeclaration
import org.cangnova.cangjie.analysis.api.components.declaredMemberScope
import org.cangnova.cangjie.analysis.api.components.findCDoc
import org.cangnova.cangjie.analysis.api.components.getPackageScope
import org.cangnova.cangjie.analysis.api.components.packageScope
import org.cangnova.cangjie.analysis.api.components.renderAnnotated
import org.cangnova.cangjie.analysis.api.renderer.declarations.impl.CaDeclarationRendererForQuickDocumentation
import org.cangnova.cangjie.analysis.api.renderer.declarations.withSemanticAnnotations
import org.cangnova.cangjie.analysis.api.resolution.CaCall
import org.cangnova.cangjie.analysis.api.resolution.CaCallableMemberCall
import org.cangnova.cangjie.analysis.api.resolution.CaErrorCallInfo
import org.cangnova.cangjie.analysis.api.resolution.CaSuccessCallInfo
import org.cangnova.cangjie.analysis.api.symbols.CaCallableSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaClassLikeSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaDeclarationSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaPackageSymbol
import org.cangnova.cangjie.analysis.api.symbols.CaSymbolLocation
import org.cangnova.cangjie.analysis.api.symbols.bindingSymbol
import org.cangnova.cangjie.analysis.api.symbols.markers.CaDeclarationContainerSymbol
import org.cangnova.cangjie.analysis.api.symbols.markers.CaTypeParameterOwnerSymbol
import org.cangnova.cangjie.analysis.api.symbols.psiSafe
import org.cangnova.cangjie.analysis.api.symbols.symbol
import org.cangnova.cangjie.documentation.api.DeclarationsSection
import org.cangnova.cangjie.documentation.api.DocumentationBody
import org.cangnova.cangjie.documentation.api.DocumentationContainer
import org.cangnova.cangjie.documentation.api.DocumentationContent
import org.cangnova.cangjie.documentation.api.DocumentationLink
import org.cangnova.cangjie.documentation.api.DocumentationLinkKind
import org.cangnova.cangjie.documentation.api.LinkEntry
import org.cangnova.cangjie.documentation.api.SubpackagesSection
import org.cangnova.cangjie.documentation.builtin.BasicTypeDocumentation
import org.cangnova.cangjie.documentation.builtin.BuiltInAnnotationDocumentation
import org.cangnova.cangjie.documentation.cdoc.buildDocumentationDescription
import org.cangnova.cangjie.documentation.cdoc.buildDocumentationModel
import org.cangnova.cangjie.documentation.cdoc.findCDocByPsi
import org.cangnova.cangjie.idea.references.CjSimpleNameReference
import org.cangnova.cangjie.lang.CangJieLanguage
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.lexer.cdoc.psi.api.CDocCommentDescriptor
import org.cangnova.cangjie.lexer.cdoc.psi.impl.CDocCommentDescriptorImpl
import org.cangnova.cangjie.lexer.cdoc.psi.impl.CDocSection
import org.cangnova.cangjie.name.FqName
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.psi.CangJiePsiFacade
import org.cangnova.cangjie.psi.CangJieReferenceProvidersService
import org.cangnova.cangjie.psi.CjAbstractClassBody
import org.cangnova.cangjie.psi.CjAnnotation
import org.cangnova.cangjie.psi.CjBasicType
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjCallableDeclaration
import org.cangnova.cangjie.psi.CjClassLikeDeclaration
import org.cangnova.cangjie.psi.CjCompiledTopLevelSummaryProvider
import org.cangnova.cangjie.psi.CjConstructor
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjElement
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjImportItem
import org.cangnova.cangjie.psi.CjLightElement
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjMacroExpression
import org.cangnova.cangjie.psi.CjMacroInput
import org.cangnova.cangjie.psi.CjModifierList
import org.cangnova.cangjie.psi.CjNameBasicReferenceExpression
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjNamedDeclaration
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjNamedPattern
import org.cangnova.cangjie.psi.CjPackageDirective
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjReferenceExpression
import org.cangnova.cangjie.psi.CjSecondaryConstructor
import org.cangnova.cangjie.psi.CjSimpleNameExpression
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.CjUserType
import org.cangnova.cangjie.psi.CjValueArgumentList
import org.cangnova.cangjie.psi.packgae.CangJiePackage
import org.cangnova.cangjie.rendering.CangJieSemanticKind
import org.cangnova.cangjie.rendering.CangJieTextAnnotation
import java.util.concurrent.CancellationException

/** 定义完整文档与 HINT 的解析模式。 */
enum class DocumentationMode {
    FULL,
    HINT,
}

/**
 * 从文档请求的实际光标选取目标。使用处保留引用节点，由 use-site 会话解析其符号，
 * 因此反编译声明和宏生成 fragment 的 PSI 不会被误当成当前文件中的声明。
 */
fun findCangJieDocumentationTarget(file: PsiFile, element: PsiElement): PsiElement? {
    if (!file.language.`is`(CangJieLanguage)) return null
    if (element.isCangJieModifier()) return element
    val basicType = PsiTreeUtil.getParentOfType(element, CjBasicType::class.java, false)
        ?: PsiTreeUtil.getParentOfType(element, CjNameBasicReferenceExpression::class.java, false)
    if (basicType != null) return basicType

    val declaration = CangJieReferenceProvidersService.getInstance(file.project).getNamedDeclarationTarget(element)
    if (declaration != null) return declaration

    if (element.node?.elementType == CjTokens.MUL) {
        val importItem = element.parent as? CjImportItem
        if (importItem != null && importItem.isAllUnder) return importItem
    }

    val annotation = PsiTreeUtil.getParentOfType(element, CjAnnotation::class.java, false)
    if (annotation != null && element.isInAnnotationHead(annotation)) {
        return annotation
    }

    return PsiTreeUtil.getParentOfType(element, CjReferenceExpression::class.java, false)
        ?: PsiTreeUtil.getParentOfType(element, CjCallExpression::class.java, false)
}

/** 仅当光标位于注解头（`@` / `@!` / `calleeExpression`）内时返回注解自身，避免截获 `@When[...]`、`@CallingConv[...]`、`@Deprecated[...]` 等任意参数子树。 */
private fun PsiElement.isInAnnotationHead(annotation: CjAnnotation): Boolean {
    if (this === annotation.atSymbol) return true
    if (node?.elementType == CjTokens.ATEXCL && parent === annotation) return true
    return annotation.calleeExpression?.let { PsiTreeUtil.isAncestor(it, this, false) } == true
}

/** 一次文档请求携带的目标与 use-site 上下文。 */
data class DocumentationRequest(
    val element: PsiElement,
    val origin: PsiElement?,
    val useSiteFile: CjFile?,
    val mode: DocumentationMode,
)

/** 文档目标解析结果；每种失败原因都保留为独立状态。 */
sealed interface DocumentationResolution {
    data object NotTarget : DocumentationResolution

    data object MissingUseSiteContext : DocumentationResolution

    data object SymbolRecoveryFailed : DocumentationResolution

    data class Resolved(
        val content: DocumentationContent,
        /** 实际解析到的声明或包目标 PSI，供宿主在声明上下文中解析 CDoc 链接。 */
        val targetElement: PsiElement? = null,
    ) : DocumentationResolution
}

/** 元素、公开符号与文档内容之间的唯一解析入口。 */
interface DocumentationService {
    context(_: CaSession)
    fun resolve(request: DocumentationRequest): DocumentationResolution
}

/** 无状态服务；宿主在 Analysis session 中直接调用，不注册平台服务。 */
object DefaultDocumentationService : DocumentationService {
    context(_: CaSession)
    override fun resolve(request: DocumentationRequest): DocumentationResolution {
        val target = request.element
        val sourceCall = request.origin?.findEnclosingCalleeCall()
        if (sourceCall != null && target.navigationElement is CjMacroExpression) {
            return resolveCall(sourceCall, target, request)
        }

        target.basicTypeDocumentationName()?.let { typeName ->
            return resolveBasicTypeDocumentation(typeName, request)
        }

        return when {
            target.isCangJieModifier() -> {
                DocumentationResolution.NotTarget
            }

            target is CangJiePackage -> {
                resolvePackageWithSession(target, request.mode)
            }

            target is CjPackageDirective -> {
                resolvePackageDirective(target, request)
            }

            target is CjImportItem -> {
                resolveImportItem(target, request)
            }

            target is CjAnnotation -> {
                resolveAnnotation(target, request)
            }

            target is org.cangnova.cangjie.psi.CjCatchParameter ||
                target is org.cangnova.cangjie.psi.CjCommandTypePattern || target is org.cangnova.cangjie.psi.CjTryResource -> {
                resolveHostBinding(target as CjElement, request)
            }

            target is CjNamedPattern -> {
                resolveBindingPattern(target, request)
            }

            target is CjMacroExpression -> {
                val declaration =
                    target.referenceExpression?.resolveMacroDeclaration()
                        ?: return DocumentationResolution.NotTarget
                resolveElement(declaration, request)
            }

            target is CjNameReferenceExpression -> {
                resolveNameReference(target, request)
            }

            target is CjEnumConstructor -> {
                resolveDeclaration(target, request, enumOrdinal(target, request.mode))
            }

            target is CjDeclaration -> {
                resolveDeclaration(target, request)
            }

            target is CjLightElement<*, *> -> {
                val origin = target.cangjieOrigin ?: return DocumentationResolution.NotTarget
                resolveElement(origin, request.copy(element = origin))
            }

            target is CjValueArgumentList -> {
                resolveValueArgumentList(target, request)
            }

            target is CjCallExpression -> {
                val basicTypeReference = target.calleeReference() as? CjNameBasicReferenceExpression
                if (basicTypeReference != null) {
                    resolveBasicTypeDocumentation(basicTypeReference.referencedName, request)
                } else {
                    resolveCall(target, target, request)
                }
            }

            else -> DocumentationResolution.NotTarget
        }
    }

    /**
     * 直接为平台 [CangJiePackage] 构造包文档（不依赖 use-site [CaSession]），
     * 供 IDE 在 `PsiDocumentationTargetProvider` 直接传入包 PSI 时复用。
     */
    fun resolvePackage(
        psiPackage: CangJiePackage,
        mode: DocumentationMode,
    ): DocumentationResolution =
        resolvePackageInternal(
            psiPackage = psiPackage,
            mode = mode,
            exactFiles = psiPackage.getPackageFiles(),
            subpackageNames = emptyList(),
            scopeDeclarationNamesProvider = null,
        )

    context(session: CaSession)
    fun resolvePackageWithSession(
        psiPackage: CangJiePackage,
        mode: DocumentationMode,
    ): DocumentationResolution {
        val fqName =
            psiPackage.qualifiedName?.takeIf(String::isNotBlank)
                ?: return DocumentationResolution.NotTarget
        val pkgFqName = FqName(fqName)
        val orgName = psiPackage.organizationName
        val scope =
            with(session) {
                if (orgName != null) {
                    getPackageSymbol(pkgFqName, orgName)?.packageScope
                } else {
                    getPackageScope(pkgFqName)
                }
            }
        val subpackageNames =
            if (mode == DocumentationMode.FULL) {
                with(session) {
                    scope
                        ?.getPackageSymbols { true }
                        ?.map { it.fqName.shortName().asString() }
                        ?.distinct()
                        ?.sorted()
                        ?.toList()
                        .orEmpty()
                }
            } else {
                emptyList()
            }
        val exactFiles = psiPackage.getPackageFiles()
        val scopeDeclarationNamesProvider: (() -> List<String>)? =
            if (mode == DocumentationMode.FULL && scope != null) {
                {
                    with(session) {
                        (scope.getPossibleClassifierNames() + scope.getPossibleCallableNames())
                            .map { it.asString() }
                            .filter { name -> name.isNotBlank() && !name.startsWith("*operator_") && !name.startsWith('<') }
                            .distinct()
                            .sorted()
                    }
                }
            } else {
                null
            }
        return resolvePackageInternal(
            psiPackage = psiPackage,
            mode = mode,
            exactFiles = exactFiles,
            subpackageNames = subpackageNames,
            scopeDeclarationNamesProvider = scopeDeclarationNamesProvider,
        )
    }

    private fun resolvePackageInternal(
        psiPackage: CangJiePackage,
        mode: DocumentationMode,
        exactFiles: Collection<CjFile>,
        subpackageNames: List<String>,
        scopeDeclarationNamesProvider: (() -> List<String>)?,
    ): DocumentationResolution {
        val fqName =
            psiPackage.qualifiedName?.takeIf(String::isNotBlank)
                ?: return DocumentationResolution.NotTarget
        // 编译 `.cjo` 文件只读轻量二进制头摘要，绝不通过 `file.packageDirective` / `file.declarations` 强行触发整包反编译 Stub 构建。
        val isMacroPackage =
            exactFiles.any { file ->
                if (file.isCompiled) {
                    (file as? CjCompiledTopLevelSummaryProvider)?.compiledTopLevelSummary()?.isMacroPackage == true
                } else {
                    file.packageDirective?.isMacroPackage == true
                }
            }
        val organizationName = psiPackage.organizationName?.asString()
        val packageDirectiveWithDoc =
            exactFiles.firstNotNullOfOrNull { file ->
                if (file.isCompiled) null else file.packageDirective?.takeIf { it.docComment != null }
            }
        val descriptor =
            packageDirectiveWithDoc?.docComment?.let { cdoc ->
                CDocCommentDescriptorImpl(cdoc.getDefaultSection(), cdoc.getAllSections())
            }
        val compiledFileName = exactFiles.singleOrNull()?.takeIf { it.isCompiled }?.name
        val container = compiledFileName?.let { DocumentationContainer.Package(fqName, it) }
        val targetElement =
            packageDirectiveWithDoc
                ?: exactFiles.firstOrNull { !it.isCompiled }?.packageDirective
                ?: psiPackage
        val declarationNames =
            if (mode == DocumentationMode.FULL) {
                collectPackageDeclarationNames(exactFiles, scopeDeclarationNamesProvider)
            } else {
                emptyList()
            }
        return buildPackageResolution(
            fqName = fqName,
            organizationName = organizationName,
            isMacroPackage = isMacroPackage,
            descriptor = descriptor,
            container = container,
            mode = mode,
            targetElement = targetElement,
            declarationNames = declarationNames,
            subpackageNames = subpackageNames,
        )
    }

    context(_: CaSession)
    private fun resolveAnnotation(
        annotation: CjAnnotation,
        request: DocumentationRequest,
    ): DocumentationResolution {
        // 1. 真正的语言内置注解（非 `@!`、无包限定符且满足标准库模块约束）在语言语义上优先于同名用户类。
        val builtInDescriptor =
            annotation.builtInAnnotation?.let {
                org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry.bySourceName[annotation.shortName?.asString()]
            }
        if (builtInDescriptor != null) {
            BuiltInAnnotationDocumentation.content(builtInDescriptor.sourceName, request.mode)?.let { content ->
                return DocumentationResolution.Resolved(content, targetElement = annotation)
            }
        }
        // 2. 自定义注解、平台互操作注解（`@JavaMirror` 等）、`@!` 编译期自定义注解与包限定注解走符号解析。
        val reference = (annotation.typeReference?.typeElement as? CjUserType)?.referenceExpression as? CjNameReferenceExpression
        if (reference != null) {
            val userResolved = resolveNameReference(reference, request.copy(element = reference, origin = annotation))
            if (userResolved is DocumentationResolution.Resolved) {
                return userResolved
            }
        }
        // 3. 仅对非 `@!`、无限定符且不属于仅限 std 模块的语言内置项（如系统注解 `@APILevel` / `@Hide` / `@IfAvailable`）回退内置文档。
        val typeElement = annotation.typeReference?.typeElement as? CjUserType
        if (!annotation.isCompileTimeVisible && typeElement?.qualifier == null) {
            val name = annotation.shortName?.asString()
            val descriptor = name?.let(org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry.bySourceName::get)
            val stdlibRestricted =
                (descriptor as? org.cangnova.cangjie.annotations.BuiltInAnnotationDescriptor)?.standardLibraryOnly == true
            if (descriptor != null && !stdlibRestricted) {
                BuiltInAnnotationDocumentation.content(descriptor.sourceName, request.mode)?.let { content ->
                    return DocumentationResolution.Resolved(content, targetElement = annotation)
                }
            }
        }
        return DocumentationResolution.NotTarget
    }

    context(session: CaSession)
    private fun resolvePackageDirective(
        directive: CjPackageDirective,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val fqName = directive.qualifiedName
        if (fqName.isBlank()) return DocumentationResolution.NotTarget
        val psiPackage =
            CangJiePsiFacade
                .getInstance(directive.project)
                .findPackage(FqName(fqName), directive.resolveScope, directive.organizationName)
        if (psiPackage != null) {
            return resolvePackageWithSession(psiPackage, request.mode)
        }
        val descriptor =
            directive.docComment?.let { cdoc ->
                CDocCommentDescriptorImpl(cdoc.getDefaultSection(), cdoc.getAllSections())
            }
        val pkgFqName = FqName(fqName)
        val orgName = directive.organizationName
        val scope =
            with(session) {
                if (orgName != null) {
                    getPackageSymbol(pkgFqName, orgName)?.packageScope
                } else {
                    getPackageScope(pkgFqName)
                }
            }
        val subpackageNames =
            if (request.mode == DocumentationMode.FULL) {
                with(session) {
                    scope
                        ?.getPackageSymbols { true }
                        ?.map { it.fqName.shortName().asString() }
                        ?.distinct()
                        ?.sorted()
                        ?.toList()
                        .orEmpty()
                }
            } else {
                emptyList()
            }
        val declarationNames =
            if (request.mode == DocumentationMode.FULL && scope != null) {
                with(session) {
                    (scope.getPossibleClassifierNames() + scope.getPossibleCallableNames())
                        .map { it.asString() }
                        .filter { name -> name.isNotBlank() && !name.startsWith("*operator_") && !name.startsWith('<') }
                        .distinct()
                        .sorted()
                }
            } else {
                emptyList()
            }
        return buildPackageResolution(
            fqName = fqName,
            organizationName = directive.organizationName?.asString(),
            isMacroPackage = directive.isMacroPackage,
            descriptor = descriptor,
            container = null,
            mode = request.mode,
            targetElement = directive,
            declarationNames = declarationNames,
            subpackageNames = subpackageNames,
        )
    }

    context(_: CaSession)
    private fun resolveImportItem(
        importItem: CjImportItem,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val terminalRef =
            importItem.importedReference?.terminalSimpleNameReference()
                ?: return DocumentationResolution.NotTarget
        return resolveNameReference(terminalRef, request.copy(element = terminalRef))
    }

    private fun org.cangnova.cangjie.psi.CjExpression.terminalSimpleNameReference(): CjNameReferenceExpression? =
        when (this) {
            is CjDotQualifiedExpression -> selectorExpression?.terminalSimpleNameReference()
            is CjNameReferenceExpression -> this
            else -> null
        }

    context(session: CaSession)
    private fun resolvePackageSymbol(
        symbol: CaPackageSymbol,
        mode: DocumentationMode,
    ): DocumentationResolution {
        val fqName = symbol.fqName.asString()
        if (fqName.isBlank()) return DocumentationResolution.NotTarget
        val psiPackage = symbol.psi as? CangJiePackage
        val subpackageNames =
            if (mode == DocumentationMode.FULL) {
                with(session) {
                    symbol.packageScope
                        .getPackageSymbols { true }
                        .map { it.fqName.shortName().asString() }
                        .distinct()
                        .sorted()
                        .toList()
                }
            } else {
                emptyList()
            }
        val scopeDeclarationNamesProvider: (() -> List<String>)? =
            if (mode == DocumentationMode.FULL) {
                {
                    with(session) {
                        val scope = symbol.packageScope
                        (scope.getPossibleClassifierNames() + scope.getPossibleCallableNames())
                            .map { it.asString() }
                            .filter { name -> name.isNotBlank() && !name.startsWith("*operator_") && !name.startsWith('<') }
                            .distinct()
                            .sorted()
                    }
                }
            } else {
                null
            }
        if (psiPackage != null) {
            return resolvePackageInternal(
                psiPackage = psiPackage,
                mode = mode,
                exactFiles = psiPackage.getPackageFiles(),
                subpackageNames = subpackageNames,
                scopeDeclarationNamesProvider = scopeDeclarationNamesProvider,
            )
        }
        val declarationNames = scopeDeclarationNamesProvider?.invoke().orEmpty()
        return buildPackageResolution(
            fqName = fqName,
            organizationName = symbol.organizationName?.asString(),
            isMacroPackage = false,
            descriptor = null,
            container = null,
            mode = mode,
            targetElement = symbol.psi,
            declarationNames = declarationNames,
            subpackageNames = subpackageNames,
        )
    }

    private fun buildPackageResolution(
        fqName: String,
        organizationName: String?,
        isMacroPackage: Boolean,
        descriptor: CDocCommentDescriptor?,
        container: DocumentationContainer?,
        mode: DocumentationMode,
        targetElement: PsiElement?,
        declarationNames: List<String> = emptyList(),
        subpackageNames: List<String> = emptyList(),
    ): DocumentationResolution.Resolved {
        val annotations = mutableListOf<CangJieTextAnnotation>()
        val definition =
            buildString {
                if (isMacroPackage) {
                    annotations += CangJieTextAnnotation(length, length + "macro".length, CangJieSemanticKind.KEYWORD)
                    append("macro ")
                }
                annotations += CangJieTextAnnotation(length, length + "package".length, CangJieSemanticKind.KEYWORD)
                append("package ")
                if (!organizationName.isNullOrBlank()) {
                    annotations += CangJieTextAnnotation(length, length + organizationName.length, CangJieSemanticKind.PACKAGE)
                    append(organizationName)
                    append("::")
                }
                fqName.split('.').forEachIndexed { index, segment ->
                    if (index > 0) append('.')
                    if (segment.isNotEmpty()) {
                        annotations += CangJieTextAnnotation(length, length + segment.length, CangJieSemanticKind.PACKAGE)
                        append(segment)
                    }
                }
            }
        val body =
            if (mode == DocumentationMode.HINT) {
                null
            } else {
                val baseSections = descriptor?.let { buildDocumentationModel(it, emptySet()) }.orEmpty()
                val extraSections =
                    buildList {
                        if (declarationNames.isNotEmpty()) {
                            val visible =
                                declarationNames.take(MAX_PACKAGE_SUMMARY_ENTRIES).map { name ->
                                    LinkEntry(
                                        label = name,
                                        markdown = "",
                                        link =
                                            DocumentationLink(
                                                label = name,
                                                fqName = "$fqName.$name",
                                                kind = DocumentationLinkKind.PACKAGE_DECLARATION,
                                            ),
                                    )
                                }
                            add(DeclarationsSection(visible, (declarationNames.size - visible.size).coerceAtLeast(0)))
                        }
                        if (subpackageNames.isNotEmpty()) {
                            val visible =
                                subpackageNames.take(MAX_PACKAGE_SUMMARY_ENTRIES).map { name ->
                                    val childFqName = "$fqName.$name"
                                    LinkEntry(
                                        label = name,
                                        markdown = "",
                                        link =
                                            DocumentationLink(
                                                label = name,
                                                fqName = childFqName,
                                                kind = DocumentationLinkKind.PACKAGE,
                                            ),
                                    )
                                }
                            add(SubpackagesSection(visible, (subpackageNames.size - visible.size).coerceAtLeast(0)))
                        }
                    }
                DocumentationBody(
                    sections = baseSections + extraSections,
                    description = descriptor?.let { buildDocumentationDescription(it) },
                )
            }
        return DocumentationResolution.Resolved(
            content =
                DocumentationContent(
                    definition = definition,
                    body = body,
                    container = container,
                    definitionAnnotations = annotations,
                ),
            targetElement = targetElement,
        )
    }

    /**
     * 从包内文件提取非私有的顶层声明名称列表，按声明类别优先级与名称排序。
     *
     * 对已编译 `.cjo` 文件优先消费 [CjCompiledTopLevelSummaryProvider] 轻量文件头摘要，
     * 缺失摘要时优先回退到 `CaScope` 符号名（零反编译 Stub 树构建），仅在无会话时才读取 `file.declarations`。
     */
    private fun collectPackageDeclarationNames(
        files: Collection<CjFile>,
        scopeDeclarationNamesProvider: (() -> List<String>)? = null,
    ): List<String> {
        val prioritized = linkedMapOf<String, Int>()
        var needsScopeFallback = files.isEmpty()

        for (file in files) {
            if (file.isCompiled) {
                val summary = (file as? CjCompiledTopLevelSummaryProvider)?.compiledTopLevelSummary()
                if (summary != null) {
                    for (name in summary.classLikeNames) {
                        val text = name.asString()
                        if (text.isNotBlank() && !text.startsWith('<')) {
                            prioritized.putIfAbsent(text, 1)
                        }
                    }
                    for (name in summary.callableNames) {
                        val text = name.asString()
                        if (text.isNotBlank() && !text.startsWith("*operator_") && !text.startsWith('<')) {
                            prioritized.putIfAbsent(text, 2)
                        }
                    }
                    continue
                }
                if (scopeDeclarationNamesProvider != null) {
                    needsScopeFallback = true
                    continue
                }
            }

            for (declaration in file.declarations) {
                if (declaration.hasModifier(CjTokens.PRIVATE_KEYWORD)) continue
                when (declaration) {
                    is CjMacroDeclaration -> {
                        declaration.name?.takeIf(String::isNotBlank)?.let {
                            prioritized.putIfAbsent(it, 0)
                        }
                    }

                    is CjClassLikeDeclaration -> {
                        declaration.name?.takeIf(String::isNotBlank)?.let {
                            prioritized.putIfAbsent(it, 1)
                        }
                    }

                    is CjNamedFunction -> {
                        declaration.name?.takeIf { it.isNotBlank() && !it.startsWith("*operator_") }?.let {
                            prioritized.putIfAbsent(it, 2)
                        }
                    }

                    is CjProperty -> {
                        declaration.name?.takeIf(String::isNotBlank)?.let {
                            prioritized.putIfAbsent(it, 3)
                        }
                    }

                    is CjFieldVariable -> {
                        declaration.name?.takeIf(String::isNotBlank)?.let {
                            prioritized.putIfAbsent(it, 3)
                        }
                    }

                    is CjPatternVariable -> {
                        declaration.pattern
                            ?.let { pattern ->
                                PsiTreeUtil.collectElementsOfType(pattern, CjNamedPattern::class.java)
                            }.orEmpty()
                            .forEach { binding ->
                                binding.name?.takeIf(String::isNotBlank)?.let { prioritized.putIfAbsent(it, 3) }
                            }
                    }
                }
            }
        }

        if (needsScopeFallback && scopeDeclarationNamesProvider != null) {
            for (name in scopeDeclarationNamesProvider()) {
                prioritized.putIfAbsent(name, 2)
            }
        }

        return prioritized.entries
            .sortedWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
    }

    private const val MAX_PACKAGE_SUMMARY_ENTRIES: Int = 20

    private fun resolveBasicTypeDocumentation(
        typeName: String,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val content = BasicTypeDocumentation.content(typeName, request.mode)
            ?: return DocumentationResolution.NotTarget
        return DocumentationResolution.Resolved(content)
    }

    private fun PsiElement.basicTypeDocumentationName(): String? {
        var current: PsiElement? = this
        while (current != null) {
            val element = current
            val typeName = when (element) {
                is CjBasicType -> element.name
                is CjNameBasicReferenceExpression -> element.referencedName
                else -> null
            }
            if (typeName != null) return typeName
            current = element.parent
        }
        return null
    }

    context(_: CaSession)
    private fun resolveElement(
        element: PsiElement,
        request: DocumentationRequest,
    ): DocumentationResolution =
        when (element) {
            is org.cangnova.cangjie.psi.CjCatchParameter,
            is org.cangnova.cangjie.psi.CjCommandTypePattern, is org.cangnova.cangjie.psi.CjTryResource,
            -> {
                resolveHostBinding(element as CjElement, request.copy(element = element))
            }

            is CjNamedPattern -> {
                resolveBindingPattern(element, request.copy(element = element))
            }

            is CjDeclaration -> {
                resolveDeclaration(element, request.copy(element = element))
            }

            is CjLightElement<*, *> -> {
                val origin = element.cangjieOrigin ?: return DocumentationResolution.NotTarget
                resolveElement(origin, request.copy(element = origin))
            }

            else -> {
                DocumentationResolution.NotTarget
            }
        }

    context(session: CaSession)
    private fun resolveNameReference(
        referenceExpression: CjNameReferenceExpression,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val macroExpression =
            (referenceExpression.parent as? CjMacroExpression)
                ?.takeIf { it.referenceExpression == referenceExpression }
        if (macroExpression != null) {
            val macro = referenceExpression.resolveMacroDeclaration() ?: return DocumentationResolution.NotTarget
            return resolveElement(macro, request.copy(element = macro, origin = macroExpression))
        }

        val reference =
            referenceExpression.references.firstOrNull { it is CjSimpleNameReference } as? CjSimpleNameReference
                ?: return DocumentationResolution.NotTarget
        val resolved = reference.resolve()
        if (resolved is CangJiePackage) {
            return resolvePackageWithSession(resolved, request.mode)
        }
        val origin = request.origin ?: referenceExpression
        // 引用点的 Analysis 会话最准确；尤其是库声明：声明 PSI 来自反编译文件，
        // 直接 `declaration.symbol` 会退化成 symbol recovery failure。
        val referenceSymbol =
            recoverSymbol {
                with(session) { referenceExpression.resolveToSymbol() }
            }
        if (referenceSymbol is CaPackageSymbol) {
            return resolvePackageSymbol(referenceSymbol, request.mode)
        }
        val declaration = resolved as? CjElement
        if (declaration == null) {
            val enclosingAnnotation = PsiTreeUtil.getParentOfType(referenceExpression, CjAnnotation::class.java, false)
            if (enclosingAnnotation != null &&
                !PsiTreeUtil.isAncestor(enclosingAnnotation.valueArgumentList, referenceExpression, false)
            ) {
                val builtInContent =
                    BuiltInAnnotationDocumentation.content(
                        enclosingAnnotation.shortName?.asString(),
                        request.mode,
                    )
                if (builtInContent != null) {
                    return DocumentationResolution.Resolved(builtInContent, targetElement = enclosingAnnotation)
                }
            }
            return DocumentationResolution.NotTarget
        }
        if (declaration === referenceExpression) return DocumentationResolution.NotTarget
        if (referenceSymbol is CaDeclarationSymbol) {
            return createResolved(referenceSymbol, declaration, request.copy(element = declaration, origin = origin))
        }
        return resolveElement(declaration, request.copy(element = declaration, origin = origin))
    }

    context(_: CaSession)
    private fun resolveValueArgumentList(
        argumentList: CjValueArgumentList,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val reference = argumentList.prevSibling as? CjSimpleNameExpression ?: return DocumentationResolution.NotTarget
        val simpleNameReference = reference.references.firstOrNull { it is CjSimpleNameReference } as? CjSimpleNameReference
            ?: return DocumentationResolution.NotTarget
        val declaration = simpleNameReference.resolve() ?: return DocumentationResolution.NotTarget
        if (declaration !is CjCallableDeclaration && declaration !is CjEnumConstructor) {
            return DocumentationResolution.NotTarget
        }
        return resolveElement(declaration, request.copy(element = declaration))
    }

    context(_: CaSession)
    private fun resolveBindingPattern(
        bindingPattern: CjNamedPattern,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val symbol = bindingPattern.bindingSymbol ?: return DocumentationResolution.NotTarget
        return createResolved(symbol, bindingPattern, request)
    }

    context(session: CaSession)
    private fun resolveHostBinding(
        element: CjElement,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val symbol =
            with(session) {
                when (element) {
                    is org.cangnova.cangjie.psi.CjCatchParameter -> element.bindingSymbol
                    is org.cangnova.cangjie.psi.CjCommandTypePattern -> element.bindingSymbol
                    is org.cangnova.cangjie.psi.CjTryResource -> element.bindingSymbol
                    else -> null
                }
            } ?: return DocumentationResolution.NotTarget
        return createResolved(symbol, element, request)
    }

    context(_: CaSession)
    private fun resolveDeclaration(
        declaration: CjDeclaration,
        request: DocumentationRequest,
        enumOrdinal: Int? = null,
    ): DocumentationResolution {
        val namedDeclaration = declaration as? CjNamedDeclaration
        // 反编译/库 PSI 的符号只能从它自己的 Analysis 会话恢复；按 use-site scope
        // 重建会因 PSI 实例不同（isEquivalentTo）而失败。
        if (namedDeclaration != null && (namedDeclaration.containingFile as? CjFile)?.isCompiled == true) {
            val symbol = recoverSymbol { namedDeclaration.symbol } as? CaDeclarationSymbol
                ?: return DocumentationResolution.SymbolRecoveryFailed
            return createResolved(symbol, namedDeclaration, request, enumOrdinal)
        }
        val requiresUseSiteFile = declaration.requiresUseSiteFile(request)
        val lookup = when {
            namedDeclaration == null -> recoverSymbol { declaration.symbol }
                ?.let(SymbolLookup::Found)
                ?: SymbolLookup.Failed

            requiresUseSiteFile && request.useSiteFile == null -> SymbolLookup.MissingUseSiteContext
            !requiresUseSiteFile -> recoverSymbol { declaration.symbol }
                ?.let { SymbolLookup.Found(it) }
                ?: SymbolLookup.Failed

            else -> namedDeclaration.toPublicSymbol(requireNotNull(request.useSiteFile))
                ?.let(SymbolLookup::Found)
                ?: SymbolLookup.Failed
        }

        val symbol = when (lookup) {
            SymbolLookup.MissingUseSiteContext -> return DocumentationResolution.MissingUseSiteContext
            SymbolLookup.Failed -> return DocumentationResolution.SymbolRecoveryFailed
            is SymbolLookup.Found -> lookup.symbol
        }
        return createResolved(symbol, declaration, request, enumOrdinal)
    }

    context(session: CaSession)
    private fun resolveCall(
        callExpression: CjCallExpression,
        target: PsiElement,
        request: DocumentationRequest,
    ): DocumentationResolution {
        val callInfo = recoverSymbol { with(session) { callExpression.resolveToCall() } }
        val callSymbol = when (callInfo) {
            is CaSuccessCallInfo -> callInfo.call.toDeclarationSymbol()
            is CaErrorCallInfo -> {
                val candidates = callInfo.candidateCalls.mapNotNull { call -> call.toDeclarationSymbol() }
                candidates.singleOrNull()
                    ?: candidates.singleOrNull { it.matchesTarget(target) }
                    ?: candidates.singleOrNull { it.matchesNavigationTarget(target) }
            }

            else -> null
        }
        val callReference = callExpression.calleeReference() as? CjReferenceExpression
        val referenceSymbol = recoverSymbol {
            with(session) {
                (callReference ?: target as? CjReferenceExpression)?.resolveToSymbol() as? CaDeclarationSymbol
            }
        }
        val targetDeclaration = target as? CjDeclaration
        val symbol = referenceSymbol ?: callSymbol ?: targetDeclaration
            ?.takeIf { it.isPhysical }
            ?.let { recoverSymbol { it.symbol } as? CaDeclarationSymbol }
            ?: return DocumentationResolution.NotTarget
        val declaration = symbol.psiSafe<CjElement>() ?: target as? CjElement
        return createResolved(symbol, declaration, request)
    }

    context(_: CaSession)
    private fun createResolved(
        symbol: CaDeclarationSymbol,
        declaration: CjElement?,
        request: DocumentationRequest,
        enumOrdinal: Int? = null,
    ): DocumentationResolution.Resolved {
        val renderedDefinition =
            symbol.renderAnnotated(
                CaDeclarationRendererForQuickDocumentation.WITH_SHORT_NAMES.withSemanticAnnotations(),
            )
        val descriptor = findDocumentation(symbol, declaration)
        val body =
            if (request.mode == DocumentationMode.HINT) {
                null
            } else {
                descriptor?.let {
                    val typeParameterNames =
                        (symbol as? CaTypeParameterOwnerSymbol)
                            ?.typeParameters
                            ?.map { it.name.asString() }
                            ?.toSet()
                            .orEmpty()
                    DocumentationBody(
                        sections = buildDocumentationModel(it, typeParameterNames),
                        description = buildDocumentationDescription(it),
                        enumOrdinal = enumOrdinal,
                    )
                } ?: DocumentationBody(emptyList(), enumOrdinal = enumOrdinal)
            }

        return DocumentationResolution.Resolved(
            content =
                DocumentationContent(
                    definition = renderedDefinition.text,
                    body = body,
                    container = createContainer(symbol, declaration),
                    definitionAnnotations = renderedDefinition.annotations,
                ),
            targetElement = (symbol.psi?.navigationElement as? CjElement) ?: declaration,
        )
    }

    context(_: CaSession)
    private fun findDocumentation(
        symbol: CaDeclarationSymbol,
        declaration: CjElement?,
    ): CDocCommentDescriptor? {
        symbol.findCDoc()?.let { return it }
        val constructor =
            (symbol.psi?.navigationElement as? CjConstructor<*>)
                ?: declaration as? CjConstructor<*>
                ?: return null
        val cdocContent = constructor.findCDocByPsi() ?: return null
        return CDocCommentDescriptorImpl(cdocContent.contentTag, cdocContent.sections)
    }

    context(_: CaSession)
    private fun createContainer(
        symbol: CaDeclarationSymbol,
        declaration: CjElement?,
    ): DocumentationContainer? {
        val classLike = symbol.containingDeclaration as? CaClassLikeSymbol
        val isTopLevel = symbol.location == CaSymbolLocation.TOP_LEVEL
        val packageName = (declaration?.containingFile as? CjFile)
            ?.packageFqName
            ?.takeUnless { it.isRoot }
            ?.asString()
        val fqName = classLike?.classId?.asFqNameString() ?: packageName ?: return null
        if (classLike != null) return DocumentationContainer.ClassLike(fqName)
        val fileName = if (isTopLevel) {
            (declaration?.navigationElement?.containingFile as? CjFile)?.name
        } else {
            null
        }
        return DocumentationContainer.Package(fqName, fileName)
    }

    context(session: CaSession)
    private fun CjNamedDeclaration.toPublicSymbol(useSiteFile: CjFile): CaDeclarationSymbol? {
        // 库/反编译声明的 PSI 来自另一份 decompiled file，按 use-site scope 重建符号时
        // `psi.isEquivalentTo` 会因 PSI 实例不同而失败。导航已经证明 `declaration.symbol`
        // 可直接恢复，因此 compiled file 优先走符号直取，不参与 use-site 重建。
        if (containingCjFile.isCompiled) {
            return recoverSymbol { symbol } as? CaDeclarationSymbol
        }
        return when (this) {
            is CjClassLikeDeclaration -> getClassId()?.let(session::getClassLikeSymbol)
            is CjCallableDeclaration -> restoreCallableSymbol(useSiteFile)
            else -> recoverSymbol { symbol } as? CaDeclarationSymbol
        }
    }

    context(session: CaSession)
    private fun CjCallableDeclaration.restoreCallableSymbol(useSiteFile: CjFile): CaCallableSymbol? {
        if (!useSiteFile.isValid) return null
        val declarationName = recoverSymbol { nameAsSafeName } ?: return null
        val classBody = containingClassBody()
        if (classBody != null) {
            val owner = classBody.parent as? CjTypeStatement ?: return null
            val memberScope = when (owner) {
                is CjExtend -> {
                    // `extend` 是独立声明容器且没有 ClassId，需从包级 extend 查询恢复其公开符号。
                    val ownerPackage = (owner.containingFile as? CjFile)?.packageFqName ?: return null
                    val ownerExtendId = owner.getExtendId()
                    val extendSymbol = session.getTopLevelExtendSymbols(ownerPackage)
                        .singleOrNull { candidate -> candidate.extendId == ownerExtendId }
                        ?: return null
                    extendSymbol.declaredMemberScope
                }

                else -> {
                    val ownerSymbol =
                        owner.getClassId()?.let(session::getClassLikeSymbol) as? CaDeclarationContainerSymbol
                            ?: return null
                    ownerSymbol.declaredMemberScope
                }
            }
            return memberScope.callables(declarationName)
                .singleOrNull { candidate -> candidate.psi?.isEquivalentTo(this) == true }
        }

        val declarationPackage = (containingFile as? CjFile)?.packageFqName ?: return null
        return session.getTopLevelCallableSymbols(declarationPackage, declarationName)
            .singleOrNull { candidate -> candidate.psi?.isEquivalentTo(this) == true }
    }

    /** 仅越过声明宏的透传节点查找所属类体，避免把宏包装的成员误判为顶层声明。 */
    private fun CjCallableDeclaration.containingClassBody(): CjAbstractClassBody? {
        var current: PsiElement? = parent
        while (current != null) {
            current = when (val currentElement = current) {
                is CjAbstractClassBody -> return currentElement
                is CjMacroInput -> currentElement.parent
                is CjMacroExpression -> {
                    if (currentElement.unwrappedDeclaration !== this) return null
                    currentElement.parent
                }

                else -> return null
            }
        }
        return null
    }

    private fun CaCall.toDeclarationSymbol(): CaDeclarationSymbol? =
        (this as? CaCallableMemberCall<*, *>)
            ?.partiallyAppliedSymbol
            ?.signature
            ?.symbol as? CaDeclarationSymbol

    private fun CaDeclarationSymbol.matchesTarget(target: PsiElement): Boolean =
        psi?.isEquivalentTo(target) == true

    private fun CaDeclarationSymbol.matchesNavigationTarget(target: PsiElement): Boolean =
        psi?.navigationElement?.isEquivalentTo(target.navigationElement) == true

    private fun CjNameReferenceExpression.resolveMacroDeclaration(): CjMacroDeclaration? =
        references.singleOrNull()?.resolve() as? CjMacroDeclaration

    private fun CjNameReferenceExpression.findEnclosingCallExpression(): CjCallExpression? {
        var current: PsiElement? = parent
        while (current != null) {
            val call = current as? CjCallExpression
            if (call?.calleeReference() == this) return call
            current = current.parent
        }
        return null
    }

    private fun PsiElement.findEnclosingCalleeCall(): CjCallExpression? {
        if (this is CjCallExpression) return this
        var current: PsiElement? = this
        while (current != null) {
            if (current is CjNameReferenceExpression) return current.findEnclosingCallExpression()
            current = current.parent
        }
        return null
    }

    private fun CjCallExpression.calleeReference(): CjSimpleNameExpression? =
        referenceExpression
            ?: (calleeExpression as? org.cangnova.cangjie.psi.CjQualifiedExpression)
                ?.selectorExpression as? CjSimpleNameExpression

    private fun CjDeclaration.requiresUseSiteFile(request: DocumentationRequest): Boolean {
        val sourceFile = request.useSiteFile ?: request.origin?.containingFile ?: request.element.containingFile
        return sourceFile != null && containingFile != sourceFile
    }

    private fun enumOrdinal(element: CjEnumConstructor, mode: DocumentationMode): Int? {
        if (mode == DocumentationMode.HINT) return null
        val ordinal = element.parentEnum?.constructor?.indexOf(element) ?: return null
        return ordinal.takeIf { it >= 0 }
    }

    private fun <T> recoverSymbol(block: () -> T): T? = try {
        block()
    } catch (e: ProcessCanceledException) {
        throw e
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private sealed interface SymbolLookup {
        data object MissingUseSiteContext : SymbolLookup
        data object Failed : SymbolLookup
        data class Found(val symbol: CaDeclarationSymbol) : SymbolLookup
    }
}

/** Modifier PSI predicate shared by target discovery and content resolution. */
fun PsiElement.isCangJieModifier(): Boolean =
    parent is CjModifierList && CjTokens.MODIFIER_KEYWORDS_ARRAY.any { token -> token.value == text }
