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

package org.cangnova.cangjie.cfir.analysis.checkers.declaration

import com.intellij.lang.LighterASTNode
import com.intellij.openapi.util.Ref
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.diff.FlyweightCapableTreeStructure
import org.cangnova.cangjie.cfir.analysis.checkers.context.CheckerContext
import org.cangnova.cangjie.cfir.declarations.*
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRelatedInformation
import org.cangnova.cangjie.cfir.diagnostics.CjDiagnosticRelatedSourceLocation
import org.cangnova.cangjie.cfir.diagnostics.DiagnosticContext
import org.cangnova.cangjie.cfir.diagnostics.SourceElementPositioningStrategies
import org.cangnova.cangjie.cfir.resolve.providers.getContainingFile
import org.cangnova.cangjie.cfir.symbols.CfirBasedSymbol
import org.cangnova.cangjie.cfir.types.CfirImplicitTypeRef
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions.asOperatorString
import org.cangnova.cangjie.psi.*
import org.cangnova.cangjie.source.*
import org.cangnova.cangjie.psi.CjClassLikeDeclaration as CjPsiClassLikeDeclaration

/**
 * 让诊断按其 source 的真实声明 owner 文件提交。
 *
 * 在平台 session 中检查 common 声明时，诊断源可能属于另一个 session 的文件。若沿用当前
 * specific 文件的 pending source context，source offset 会被 specific 文件中的同偏移节点消费。
 * 这里保留 checker 的 suppression 语义，同时让跨文件 source 走明确的 owner 路径。
 */
internal fun CheckerContext.forDiagnosticSourceOwner(
    declaration: CfirBasedSymbol<*>,
    source: AbstractCjSourceElement?,
): DiagnosticContext {
    val declarationFile = declaration.getContainingFile()
    val sourceFilePath = (source as? CjBinarySourceElement)?.binaryFilePath
        ?: declarationFile?.sourceFile?.path
        ?: (source as? CjPsiSourceElement)?.psi?.containingFile?.virtualFile?.path
    if (sourceFilePath == null || sourceFilePath == containingFilePath) return this

    return object : DiagnosticContext by this {
        override val containingFilePath: String = sourceFilePath
        override val isCrossFileDiagnostic: Boolean = true
    }
}

/**
 * CFIR checker 统一使用的声明名称诊断位置。
 *
 * 宏构造后的声明可能没有 PSI，且声明 source 可能覆盖注解与声明整体；
 * checker 报错需要稳定落到声明名或函数名，不能依赖 PSI fallback。
 */
internal fun CfirClassLikeDeclaration.classLikeNameDiagnosticSource(
    includeTypeParameters: Boolean = false,
): AbstractCjSourceElement? {
    source?.psi?.let { psi ->
        val classLikePsi = when (psi) {
            is CjPsiClassLikeDeclaration -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjPsiClassLikeDeclaration::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjPsiClassLikeDeclaration::class.java)
        }
        val nameIdentifier = classLikePsi?.nameIdentifier
        if (nameIdentifier != null) {
            if (includeTypeParameters) {
                val typeParameterList = (classLikePsi as? CjTypeParameterListOwner)?.typeParameterList
                if (typeParameterList != null &&
                    typeParameterList.textRange.endOffset > nameIdentifier.textRange.endOffset
                ) {
                    return CjOffsetsOnlySourceElement(
                        startOffset = nameIdentifier.textRange.startOffset,
                        endOffset = typeParameterList.textRange.endOffset,
                    )
                }
            }
            return nameIdentifier.toCjPsiSourceElement()
        }
    }
    return (source as? CjSourceElement)?.findClassLikeNameSource(symbol.name, includeTypeParameters) ?: source
}

/**
 * 使用 class-like 声明作为语法锚点，并保留名称范围。
 *
 * 部分诊断工厂的 PSI 类型是 [CjNamedDeclaration]，但 nameIdentifier 本身是 leaf PSI；
 * 这类诊断在声明 PSI 上投影名称范围。
 */
internal fun CfirClassLikeDeclaration.classLikeNameOffsetsDiagnosticSource(
    includeTypeParameters: Boolean = false,
): AbstractCjSourceElement? {
    source?.psi?.let { psi ->
        val classLikePsi = when (psi) {
            is CjPsiClassLikeDeclaration -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjPsiClassLikeDeclaration::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjPsiClassLikeDeclaration::class.java)
        }
        val nameIdentifier = classLikePsi?.nameIdentifier ?: return null
        if (includeTypeParameters) {
            val typeParameterList = (classLikePsi as? CjTypeParameterListOwner)?.typeParameterList
            if (typeParameterList != null &&
                typeParameterList.textRange.endOffset > nameIdentifier.textRange.endOffset
            ) {
                return CjOffsetsOnlySourceElement(
                    startOffset = nameIdentifier.textRange.startOffset,
                    endOffset = typeParameterList.textRange.endOffset,
                    sourceAnchor = classLikePsi.toCjPsiSourceElement(),
                )
            }
        }
        return CjOffsetsOnlySourceElement(
            startOffset = nameIdentifier.textRange.startOffset,
            endOffset = nameIdentifier.textRange.endOffset,
            sourceAnchor = classLikePsi.toCjPsiSourceElement(),
        )
    }
    return (source as? CjSourceElement)?.findClassLikeNameSource(symbol.name, includeTypeParameters)
}

/**
 * 类型声明头部诊断位置：从声明起点到声明名（含类型参数）结束。
 *
 * 官方 cjc 对部分类型声明诊断使用 Decl/Node 起点作为主位置；LLT inline
 * 需要稳定范围时，使用声明头部而不是 Kotlin 的 name-only 位置。
 */
internal fun CfirClassLikeDeclaration.classLikeDeclarationHeaderDiagnosticSource(): AbstractCjSourceElement? {
    val declarationSource = source ?: return null
    val nameSource = classLikeNameDiagnosticSource(includeTypeParameters = true) ?: return declarationSource
    source?.psi?.let { psi ->
        val classLikePsi = when (psi) {
            is CjPsiClassLikeDeclaration -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjPsiClassLikeDeclaration::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjPsiClassLikeDeclaration::class.java)
        }
        val keyword = (classLikePsi as? CjTypeStatement)?.declarationKeyword
        if (keyword != null) {
            return CjOffsetsOnlySourceElement(
                startOffset = keyword.textRange.startOffset,
                endOffset = nameSource.endOffset,
            )
        }
    }

    (declarationSource as? CjSourceElement)?.findClassLikeDeclarationHeaderSource()?.let { return it }
    return CjOffsetsOnlySourceElement(
        startOffset = declarationSource.startOffset,
        endOffset = nameSource.endOffset,
    )
}

/**
 * class-like 声明级诊断范围：覆盖首末语法 token，去掉声明边界上附着的注释和空白。
 *
 * PSI 与 LightTree 的声明节点都可能把前置注释纳入节点偏移；默认 offset 定位策略不会像 Kotlin
 * PSI 定位策略那样跳过边界 filler，因此诊断位置需要从共享语法树中取首末完整 token。
 */
internal fun CfirClassLikeDeclaration.classLikeWholeDeclarationDiagnosticSource(): AbstractCjSourceElement? {
    return wholeDeclarationDiagnosticSource()
}

/** 互操作环境错误标记声明主体，排除前置注解、注释和空白。 */
internal fun CfirDeclaration.declarationWithoutAnnotationsDiagnosticSource(): AbstractCjSourceElement? {
    val treeSource = source as? CjSourceElement ?: return null
    val annotationEnd = annotations.mapNotNull { it.source?.endOffset }.maxOrNull() ?: treeSource.startOffset
    val tokens =
        treeSource.collectLeafTokens().filter {
            !it.isCommentOrWhitespace() && treeSource.treeStructure.getStartOffset(it) >= annotationEnd
        }
    val first = tokens.firstOrNull() ?: return null
    val last = tokens.lastOrNull() ?: return null
    return CjOffsetsOnlySourceElement(
        treeSource.treeStructure.getStartOffset(first),
        treeSource.treeStructure.getEndOffset(last),
        sourceAnchor = treeSource,
    )
}

/**
 * 返回任意 CFIR 声明的完整语法 token 范围。
 *
 * 仅从声明自身的语法树节点取首末非注释 token；无法获得语法树或有效 token 时返回 null，
 * 不以文件 source 或整个 declaration.source 作为静默兜底。PSI 与 LightTree 共用同一套 token 偏移。
 */
internal fun CfirDeclaration.wholeDeclarationDiagnosticSource(): AbstractCjSourceElement? {
    val treeSource = source as? CjSourceElement ?: return null
    val tokens = treeSource.collectLeafTokens()
    val firstToken = tokens.firstOrNull { !it.isCommentOrWhitespace() } ?: return null
    val lastToken = tokens.lastOrNull { !it.isCommentOrWhitespace() } ?: return null
    val startOffset = treeSource.treeStructure.getStartOffset(firstToken)
    val endOffset = treeSource.treeStructure.getEndOffset(lastToken)
    if (startOffset >= endOffset) return null

    return CjOffsetsOnlySourceElement(
        startOffset = startOffset,
        endOffset = endOffset,
        sourceAnchor = treeSource,
    )
}

/** 返回函数声明的完整 token 范围并剔除前后注释和空白，供 declaration 级诊断复用。 */
internal fun CfirFunction.wholeFunctionDeclarationDiagnosticSource(): AbstractCjSourceElement? =
    wholeDeclarationDiagnosticSource()

/**
 * 继承环是声明级错误，IDE 侧按项目范围策略标到声明头：
 * class/interface/struct/enum 从关键字到名称，extend 从关键字到接收者类型。
 */
internal fun CjSourceElement.inheritanceCycleDiagnosticSource(): AbstractCjSourceElement {
    psi?.let { psi ->
        val extendPsi = when (psi) {
            is CjExtend -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjExtend::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjExtend::class.java)
        }
        if (extendPsi != null) {
            val keyword = extendPsi.declarationKeyword
            val endElement = extendPsi.receiverTypeReceiver ?: extendPsi.nameIdentifier
            if (endElement != null) {
                return CjOffsetsOnlySourceElement(
                    startOffset = keyword?.textRange?.startOffset ?: startOffset,
                    endOffset = endElement.textRange.endOffset,
                )
            }
        }

        val classLikePsi = when (psi) {
            is CjPsiClassLikeDeclaration -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjPsiClassLikeDeclaration::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjPsiClassLikeDeclaration::class.java)
        }
        val endElement = (classLikePsi as? CjTypeParameterListOwner)?.typeParameterList
            ?: classLikePsi?.nameIdentifier
        if (endElement != null) {
            val keyword = (classLikePsi as? CjTypeStatement)?.declarationKeyword
            return CjOffsetsOnlySourceElement(
                startOffset = keyword?.textRange?.startOffset ?: startOffset,
                endOffset = endElement.textRange.endOffset,
            )
        }
    }

    return findInheritanceCycleHeaderSource() ?: this
}

/**
 * typealias 声明级诊断位置：从 `type` 关键字到名称/类型参数列表结束。
 *
 * Kotlin FIR 的 typealias checker 直接在 declaration source 上报告；本仓颉前端需要
 * 明确收窄到声明头部，避免包含右侧展开类型导致 LLT 范围不稳定。
 */
internal fun CfirTypeAlias.typeAliasDeclarationHeaderDiagnosticSource(): AbstractCjSourceElement? {
    val declarationSource = source ?: return null
    source?.psi?.let { psi ->
        val typeAliasPsi = when (psi) {
            is CjTypeAlias -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjTypeAlias::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjTypeAlias::class.java)
        }
        val keyword = typeAliasPsi?.getTypeAliasKeyword()
        val endElement = typeAliasPsi?.typeParameterList ?: typeAliasPsi?.nameIdentifier
        if (keyword != null && endElement != null) {
            return CjOffsetsOnlySourceElement(
                startOffset = keyword.textRange.startOffset,
                endOffset = endElement.textRange.endOffset,
            )
        }
    }
    return (declarationSource as? CjSourceElement)?.findTypeAliasHeaderSource(name) ?: declarationSource
}

/**
 * typealias 声明名诊断位置。
 *
 * 官方 `MakeRangeForDeclIdentifier`（`Sema/Diags.cpp:109`）对普通声明返回 `MakeRange(decl.identifier)`，
 * 因此 `sema_accessibility` 锚在别名名而不是整条声明；本仓颉前端对其他声明类别（class/interface/
 * struct/enum/函数/属性/字段）也统一锚在声明名，typealias 需要同一口径。
 */
internal fun CfirTypeAlias.typeAliasNameDiagnosticSource(): AbstractCjSourceElement? {
    source?.psi?.let { psi ->
        val typeAliasPsi = when (psi) {
            is CjTypeAlias -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjTypeAlias::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjTypeAlias::class.java)
        }
        val nameIdentifier = typeAliasPsi?.nameIdentifier
        if (nameIdentifier != null) {
            return CjOffsetsOnlySourceElement(
                startOffset = nameIdentifier.textRange.startOffset,
                endOffset = nameIdentifier.textRange.endOffset,
            )
        }
    }
    return (source as? CjSourceElement)?.findTypeAliasNameSource(name) ?: source
}

/**
 * 官方 cjc 的部分声明级诊断锚定在声明节点起始位置，JSON 主范围只有首字符。
 * 使用 offsets-only source 避免 PSI 默认范围扩展到整条声明。
 */
internal fun AbstractCjSourceElement.firstCharacterDiagnosticSource(): AbstractCjSourceElement =
    if (this is CjBinarySourceElement) {
        this
    } else {
        CjOffsetsOnlySourceElement(
            startOffset = startOffset,
            endOffset = (startOffset + 1).coerceAtMost(endOffset),
            sourceAnchor =
                when (this) {
                    is CjSourceElement -> this
                    is CjOffsetsOnlySourceElement -> sourceAnchor
                },
        )
    }

/** extend 没有独立声明名；声明级诊断覆盖完整的 extend 关键字。 */
internal fun CfirExtend.extendKeywordDiagnosticSource(): AbstractCjSourceElement? {
    val declarationSource = source ?: return null
    val keyword = declarationSource.collectLeafTokens().firstOrNull { it.tokenType == CjTokens.EXTEND_KEYWORD }
        ?: return declarationSource
    return CjOffsetsOnlySourceElement(
        startOffset = declarationSource.treeStructure.getStartOffset(keyword),
        endOffset = declarationSource.treeStructure.getEndOffset(keyword),
    )
}

/**
 * 取得命名函数名称的诊断 source。
 *
 * PSI 可用时直接使用函数名或 operator name；light-tree source 则通过 token 扫描定位
 * `func` 关键字后的函数名，失败时回退到声明 source。
 */
/** 泛型签名约束覆盖完整类型形参列表，PSI 与 LightTree 共用源码树位置。 */
internal fun CfirFunction.typeParameterListDiagnosticSource(): AbstractCjSourceElement? {
    val declarationSource = source ?: return null
    val node = declarationSource.collectSourceNodes().firstOrNull { it.tokenType == CjNodeTypes.TYPE_PARAMETER_LIST } ?: return null
    return CjOffsetsOnlySourceElement(declarationSource.treeStructure.getStartOffset(node), declarationSource.treeStructure.getEndOffset(node))
}

/** 返回命名函数 `func` 关键字后的函数名 source；非 PSI source 或找不到名节点时回退声明 source。 */
internal fun CfirNamedFunction.functionNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val functionPsi = when (psi) {
            is CjNamedFunction -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjNamedFunction::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjNamedFunction::class.java)
        }
        val nameElement = functionPsi?.nameIdentifier
            ?: functionPsi?.let { PsiTreeUtil.findChildOfType(it, CjOperationName::class.java) }
        nameElement?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findFunctionNameSource(name)
        ?: source

/**
 * 构造以声明名称为锚点的相关说明；CJO 与源码声明在这里统一解析位置。
 * CJO 使用其序列化的 identifierPos，源码声明通过共享定位策略保留名称 token 的 PSI/LightTree 身份。
 */
internal fun CfirDeclaration.relatedInformation(message: String): CjDiagnosticRelatedInformation {
    val cjoSource = cjoDeclarationSourceElement
    if (cjoSource != null) {
        val sourceLocation = cjoSource.relatedInformationLocation?.let { location ->
            CjDiagnosticRelatedSourceLocation(location.filePath, location.line, location.column)
        }
        return CjDiagnosticRelatedInformation(cjoSource, message, sourceLocation)
    }

    val declarationSource = source as? CjSourceElement ?: return CjDiagnosticRelatedInformation(null, message)
    val range = SourceElementPositioningStrategies.ACTUAL_DECLARATION_NAME
        .markOrNull(declarationSource)
        ?.singleOrNull()
        ?: return CjDiagnosticRelatedInformation(null, message)
    val source = declarationSource.sourceElementAt(range)
    return CjDiagnosticRelatedInformation(source, message)
}

/** Native 未实现成员说明使用声明 GetBegin；它与返回冲突的名称锚点是不同协议。 */
internal fun CfirDeclaration.relatedInformationAtDeclarationBegin(message: String): CjDiagnosticRelatedInformation {
    val binary = cjoDeclarationSourceElement
    if (binary != null) {
        val location = binary.declarationPosition?.declarationLocation
        return CjDiagnosticRelatedInformation(binary, message, location?.let {
            CjDiagnosticRelatedSourceLocation(it.filePath, it.line, it.column)
        })
    }
    return CjDiagnosticRelatedInformation(source?.firstCharacterDiagnosticSource(), message)
}

/** 将共享定位策略给出的名称范围还原为具体 PSI/LightTree token，以保留 IDE 导航身份。 */
private fun CjSourceElement.sourceElementAt(range: TextRange): CjSourceElement? = when (this) {
    is CjPsiSourceElement -> psi.containingFile?.findElementAt(range.startOffset)
        ?.takeIf { it.textRange == range }
        ?.toCjPsiSourceElement(kind)

    is CjLightSourceElement -> collectLeafTokens()
        .singleOrNull { token ->
            treeStructure.getStartOffset(token) == range.startOffset &&
                treeStructure.getEndOffset(token) == range.endOffset
        }
        ?.toCjLightSourceElement(
            tree = treeStructure,
            kind = kind,
            startOffset = range.startOffset,
            endOffset = range.endOffset,
        )

    else -> null
}

/**
 * 函数名的 offsets-only 诊断位置。
 *
 * 声明类诊断工厂不能绑定到 `CjOperationName` 等名称 PSI；转换为纯范围 source 后，
 * PSI 与 LightTree 都能保留完整函数名 token 的锚点。
 */
internal fun CfirNamedFunction.functionNameOffsetsDiagnosticSource(): AbstractCjSourceElement? =
    functionNameDiagnosticSource()?.let { nameSource ->
        CjOffsetsOnlySourceElement(nameSource.startOffset, nameSource.endOffset)
    }

/**
 * 宏声明名称诊断位置：官方 `redefinition of macro 'm'` 锚定宏名 token（cjc 1.0.5/1.1.3
 * 实测均为名称位置），而非整条声明。
 */
internal fun CfirMacroDeclaration.macroNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val macroPsi = when (psi) {
            is CjMacroDeclaration -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjMacroDeclaration::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjMacroDeclaration::class.java)
        }
        macroPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findMacroNameSource(name)
        ?: source

private fun CjSourceElement.findMacroNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectSourceNodes()
    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.MACRO_KEYWORD) continue
        val nameToken = tokens.asSequence()
            .drop(index + 1)
            .firstOrNull { node ->
                node.tokenType == CjTokens.IDENTIFIER &&
                    treeStructure.toString(node).toString() == name.asString()
            }
            ?: continue
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(nameToken),
            endOffset = treeStructure.getEndOffset(nameToken),
        )
    }
    return null
}

/**
 * 取得 `operator []` setter 返回类型诊断的源码范围。
 *
 * 有显式返回类型时，诊断归属于完整返回类型；省略返回类型时，归属于 `[]` 操作名。
 * 这里必须使用 offsets-only source：返回类型 PSI 通常是 `CjTypeReference`，操作名是
 * leaf PSI，而 `INVALID_SUBSCRIPT_ASSIGN_RETURN` 的诊断工厂参数类型是声明节点。
 */
internal fun CfirNamedFunction.subscriptAssignmentReturnDiagnosticSource(): AbstractCjSourceElement? {
    if (returnTypeRef !is CfirImplicitTypeRef) {
        return returnTypeRef.source?.let { typeSource ->
            CjOffsetsOnlySourceElement(typeSource.startOffset, typeSource.endOffset)
        } ?: functionNameDiagnosticSource()?.let { nameSource ->
            CjOffsetsOnlySourceElement(nameSource.startOffset, nameSource.endOffset)
        }
    }

    return functionNameDiagnosticSource()?.let { nameSource ->
        CjOffsetsOnlySourceElement(nameSource.startOffset, nameSource.endOffset)
    }
}

/**
 * 取得程序入口 `main` 名称的诊断 source。
 *
 * `main` 在 CFIR 中有独立节点类型，PSI/light-tree 都需要显式收窄到名称 token，
 * 避免入口签名诊断落到整条声明。
 */
internal fun CfirMainFunction.mainFunctionNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val mainPsi = when (psi) {
            is CjMainFunction -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjMainFunction::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjMainFunction::class.java)
        }
        mainPsi?.node?.findChildByType(CjTokens.MAIN_KEYWORD)?.psi?.toCjPsiSourceElement()
            ?: mainPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findMainFunctionNameSource()
        ?: source

/**
 * 取得构造器名称或 `init` 关键字的诊断 source。
 *
 * includeConstKeyword 为 true 时会把前置 `const` 关键字一并纳入范围，用于需要标记
 * `const init` 整体的构造器诊断。
 */
internal fun CfirConstructor.constructorNameDiagnosticSource(
    includeConstKeyword: Boolean = false,
): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val constructorPsi = when (psi) {
            is CjConstructor<*> -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjConstructor::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjConstructor::class.java)
        }
        val initKeyword = constructorPsi?.getInitKeyword()
        if (initKeyword != null) {
            if (includeConstKeyword) {
                val constKeyword = constructorPsi.modifierList?.getModifier(CjTokens.CONST_KEYWORD)
                    ?: constructorPsi.node.findChildByType(CjTokens.CONST_KEYWORD)?.psi
                if (constKeyword != null && constKeyword.textRange.startOffset <= initKeyword.textRange.startOffset) {
                    return CjOffsetsOnlySourceElement(
                        startOffset = constKeyword.textRange.startOffset,
                        endOffset = initKeyword.textRange.endOffset,
                    )
                }
            }
            return initKeyword.toCjPsiSourceElement()
        }
        constructorPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findConstructorNameSource(includeConstKeyword)
        ?: source

/**
 * 取得字段变量名称的诊断 source。
 */
internal fun CfirFieldVariable.fieldVariableNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val fieldPsi = when (psi) {
            is CjFieldVariable -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjFieldVariable::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjFieldVariable::class.java)
        }
        fieldPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findFieldVariableNameSource(name)
        ?: source

/**
 * 取得属性名称的诊断 source。
 */
internal fun CfirProperty.propertyNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val propertyPsi = when (psi) {
            is CjProperty -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjProperty::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjProperty::class.java)
        }
        propertyPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findPropertyNameSource(name)
        ?: source

/**
 * 取得值参数名称的诊断 source。
 *
 * 参数声明 source 通常覆盖 `name: Type` 整体；unused-variable 等名称级诊断必须收窄到参数名。
 */
internal fun CfirValueParameter.valueParameterNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val parameterPsi = when (psi) {
            is CjParameter -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjParameter::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjParameter::class.java)
        }
        parameterPsi?.nameIdentifier?.toCjPsiSourceElement()
    }
        ?: (source as? CjSourceElement)?.findValueParameterNameSource(name)
        ?: source

/**
 * 值参数名称的 offsets-only 诊断位置。
 *
 * 声明类诊断工厂需要把名称 token 范围与参数 PSI 类型解耦，不能直接绑定名称叶子 PSI。
 */
internal fun CfirValueParameter.valueParameterNameOffsetsDiagnosticSource(): AbstractCjSourceElement? =
    valueParameterNameDiagnosticSource()?.let { nameSource ->
        CjOffsetsOnlySourceElement(nameSource.startOffset, nameSource.endOffset)
    }

/**
 * 取得 finalizer 名称区域的诊断 source。
 *
 * finalizer 在语法上由 `~init` 表示，因此优先返回从 `~` 到 `init` 的连续范围。
 */
internal fun CfirFinalizer.finalizerNameDiagnosticSource(): AbstractCjSourceElement? =
    source?.psi?.let { psi ->
        val finalizerPsi = when (psi) {
            is CjFinalizer -> psi
            else -> PsiTreeUtil.getParentOfType(psi, CjFinalizer::class.java, false)
                ?: PsiTreeUtil.findChildOfType(psi, CjFinalizer::class.java)
        }
        val tilde = finalizerPsi?.node?.findChildByType(CjTokens.TILDE)?.psi
        val init = finalizerPsi?.initKeyword
        if (tilde != null && init != null) {
            CjOffsetsOnlySourceElement(
                startOffset = tilde.textRange.startOffset,
                endOffset = init.textRange.endOffset,
            )
        } else {
            init?.toCjPsiSourceElement()
        }
    }
        ?: (source as? CjSourceElement)?.findFinalizerNameSource()
        ?: source

/**
 * 在 light-tree source 中查找 class-like 声明名称。
 *
 * includeTypeParameters 为 true 时返回名称到类型参数列表末尾的范围；否则只返回名称 token。
 */
private fun CjSourceElement.findClassLikeNameSource(
    name: Name,
    includeTypeParameters: Boolean,
): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType !in classLikeDeclarationKeywords) continue
        val nameToken = tokens.asSequence()
            .drop(index + 1)
            .firstOrNull { it.tokenType == CjTokens.IDENTIFIER && treeStructure.toString(it).toString() == name.asString() }
            ?: continue
        if (includeTypeParameters) {
            val endToken = tokens.asSequence()
                .drop(tokens.indexOf(nameToken) + 1)
                .takeWhile { it.tokenType != CjTokens.LTCOLON && it.tokenType != CjTokens.LBRACE }
                .filter { treeStructure.toString(it).toString().isNotBlank() }
                .lastOrNull()
            if (endToken != null && treeStructure.getEndOffset(endToken) > treeStructure.getEndOffset(nameToken)) {
                return CjOffsetsOnlySourceElement(
                    startOffset = treeStructure.getStartOffset(nameToken),
                    endOffset = treeStructure.getEndOffset(endToken),
                    sourceAnchor = this,
                )
            }
        }
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(nameToken),
            endOffset = treeStructure.getEndOffset(nameToken),
            sourceAnchor = this,
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找继承环诊断使用的声明头范围。
 *
 * class-like 声明使用关键字到名称/类型参数，extend 声明使用 extend 关键字到接收者类型。
 */
private fun CjSourceElement.findInheritanceCycleHeaderSource(): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType !in inheritanceCycleDeclarationKeywords) continue
        val endToken = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.LTCOLON && it.tokenType != CjTokens.LBRACE }
            .filter { treeStructure.toString(it).toString().isNotBlank() }
            .lastOrNull()
            ?: token
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(token),
            endOffset = treeStructure.getEndOffset(endToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找 class-like 声明头范围。
 *
 * 范围从 `class`/`struct`/`interface`/`enum` 关键字开始，到名称/类型参数结束；
 * 前置访问控制与 open/abstract 等修饰符不属于声明头诊断的核心范围。
 */
private fun CjSourceElement.findClassLikeDeclarationHeaderSource(): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType !in classLikeDeclarationKeywords) continue
        val endToken = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.LTCOLON && it.tokenType != CjTokens.LBRACE }
            .filter { treeStructure.toString(it).toString().isNotBlank() }
            .lastOrNull()
            ?: token
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(token),
            endOffset = treeStructure.getEndOffset(endToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找 typealias 声明头范围。
 *
 * 范围从 `type` 关键字开始，到别名名称或类型参数列表结束，排除右侧展开类型。
 */
/**
 * 在给定的 light-tree leaf token 流中定位 typealias 名称 token 的下标。
 *
 * 必须复用调用方已经取到的 token 列表：`collectLeafTokens()` 每次调用都会重建节点对象，
 * 跨调用比较 token 身份会得到 -1，从而把范围计算带偏。
 */
private fun CjSourceElement.findTypeAliasNameTokenIndex(tokens: List<LighterASTNode>, name: Name): Int? {
    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.TYPE_KEYWORD) continue
        val offsetFromKeyword = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.EQ && it.tokenType != CjTokens.LBRACE }
            .indexOfFirst { it.tokenType == CjTokens.IDENTIFIER && treeStructure.toString(it).toString() == name.asString() }
        if (offsetFromKeyword >= 0) return index + 1 + offsetFromKeyword
    }

    return null
}

/**
 * 在 light-tree source 中查找 typealias 声明名范围。
 */
private fun CjSourceElement.findTypeAliasNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()
    val nameIndex = findTypeAliasNameTokenIndex(tokens, name) ?: return null
    val nameToken = tokens[nameIndex]
    return CjOffsetsOnlySourceElement(
        startOffset = treeStructure.getStartOffset(nameToken),
        endOffset = treeStructure.getEndOffset(nameToken),
    )
}

/**
 * 在 light-tree source 中查找 typealias 声明头部范围。
 * 范围从 `type` 关键字开始，到别名名称或类型参数列表结束，排除右侧展开类型。
 */
private fun CjSourceElement.findTypeAliasHeaderSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()
    val nameIndex = findTypeAliasNameTokenIndex(tokens, name) ?: return null
    val nameToken = tokens[nameIndex]
    val keywordIndex = tokens.take(nameIndex).indexOfLast { it.tokenType == CjTokens.TYPE_KEYWORD }
    if (keywordIndex < 0) return null
    val endToken = tokens.asSequence()
        .drop(nameIndex + 1)
        .takeWhile { it.tokenType != CjTokens.EQ && it.tokenType != CjTokens.LBRACE }
        .filter { treeStructure.toString(it).toString().isNotBlank() }
        .lastOrNull()
        ?.takeIf { treeStructure.getEndOffset(it) > treeStructure.getEndOffset(nameToken) }
        ?: nameToken
    return CjOffsetsOnlySourceElement(
        startOffset = treeStructure.getStartOffset(tokens[keywordIndex]),
        endOffset = treeStructure.getEndOffset(endToken),
    )
}

/**
 * 在 light-tree source 中查找函数名称 token。
 */
private fun CjSourceElement.findFunctionNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectSourceNodes()
    val acceptedTexts = setOf(name.asString(), name.asOperatorString())

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.FUNC_KEYWORD) continue
        val nameToken = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.LPAR && it.tokenType != CjTokens.COLON && it.tokenType != CjTokens.LBRACE }
            .firstOrNull { node ->
                node.tokenType in functionNameTokenTypes &&
                    treeStructure.toString(node).toString() in acceptedTexts
            }
            ?: continue
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(nameToken),
            endOffset = treeStructure.getEndOffset(nameToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找程序入口 `main` 关键字。
 */
private fun CjSourceElement.findMainFunctionNameSource(): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()
    val mainToken = tokens.firstOrNull { it.tokenType == CjTokens.MAIN_KEYWORD } ?: return null
    return CjOffsetsOnlySourceElement(
        startOffset = treeStructure.getStartOffset(mainToken),
        endOffset = treeStructure.getEndOffset(mainToken),
    )
}

/**
 * 在 light-tree source 中查找字段变量名称 token。
 */
private fun CjSourceElement.findFieldVariableNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectSourceNodes()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType !in fieldVariableDeclarationKeywords) continue
        val nameToken = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.COLON && it.tokenType != CjTokens.EQ && it.tokenType != CjTokens.LBRACE }
            .firstOrNull { node ->
                node.tokenType in fieldVariableNameTokenTypes &&
                        treeStructure.toString(node).toString() == name.asString()
            }
            ?: continue
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(nameToken),
            endOffset = treeStructure.getEndOffset(nameToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找属性名称 token。
 */
private fun CjSourceElement.findPropertyNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectSourceNodes()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.PROP_KEYWORD) continue
        val nameToken = tokens.asSequence()
            .drop(index + 1)
            .takeWhile { it.tokenType != CjTokens.COLON && it.tokenType != CjTokens.LBRACE }
            .firstOrNull { node ->
                node.tokenType in propertyNameTokenTypes &&
                        treeStructure.toString(node).toString() == name.asString()
            }
            ?: continue
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(nameToken),
            endOffset = treeStructure.getEndOffset(nameToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找值参数名称 token。
 */
private fun CjSourceElement.findValueParameterNameSource(name: Name): AbstractCjSourceElement? {
    val tokens = collectSourceNodes()

    val nameToken = tokens.asSequence()
        .takeWhile { it.tokenType != CjTokens.COLON && it.tokenType != CjTokens.EQ && it.tokenType != CjTokens.COMMA }
        .firstOrNull { node ->
            node.tokenType == CjTokens.IDENTIFIER &&
                    treeStructure.toString(node).toString() == name.asString()
        }
        ?: return null
    return CjOffsetsOnlySourceElement(
        startOffset = treeStructure.getStartOffset(nameToken),
        endOffset = treeStructure.getEndOffset(nameToken),
    )
}

/**
 * 在 light-tree source 中查找构造器名称区域。
 *
 * 普通构造器优先返回 `init` 关键字；主构造器没有 init token 时返回声明头中的最后一个
 * 标识符作为构造器名称位置。
 */
private fun CjSourceElement.findConstructorNameSource(
    includeConstKeyword: Boolean,
): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.INIT_KEYWORD) continue
        val startToken = if (includeConstKeyword) {
            tokens.asSequence()
                .take(index)
                .lastOrNull { it.tokenType == CjTokens.CONST_KEYWORD }
                ?: token
        } else {
            token
        }
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(startToken),
            endOffset = treeStructure.getEndOffset(token),
        )
    }

    val primaryConstructorNameToken = tokens.asSequence()
        .takeWhile { it.tokenType != CjTokens.LPAR && it.tokenType != CjTokens.LBRACE }
        .filter { node -> node.tokenType == CjTokens.IDENTIFIER }
        .lastOrNull()
    if (primaryConstructorNameToken != null) {
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(primaryConstructorNameToken),
            endOffset = treeStructure.getEndOffset(primaryConstructorNameToken),
        )
    }

    return null
}

/**
 * 在 light-tree source 中查找 finalizer 的 `~init` 范围。
 */
private fun CjSourceElement.findFinalizerNameSource(): AbstractCjSourceElement? {
    val tokens = collectLeafTokens()

    for ((index, token) in tokens.withIndex()) {
        if (token.tokenType != CjTokens.TILDE) continue
        val initToken = tokens.asSequence()
            .drop(index + 1)
            .firstOrNull { it.tokenType == CjTokens.INIT_KEYWORD }
            ?: continue
        return CjOffsetsOnlySourceElement(
            startOffset = treeStructure.getStartOffset(token),
            endOffset = treeStructure.getEndOffset(initToken),
        )
    }

    return null
}

/**
 * 函数名称可接受的 light-tree token 类型集合。
 */
private val functionNameTokenTypes = setOf(
    CjTokens.IDENTIFIER,
    CjNodeTypes.OPERATION_NAME,
)

/**
 * 字段变量声明关键字 token 集合。
 */
private val fieldVariableDeclarationKeywords = setOf(
    CjTokens.LET_KEYWORD,
    CjTokens.CONST_KEYWORD,
    CjTokens.VAR_KEYWORD,
)

/**
 * 字段变量名称可接受的 light-tree token 类型集合。
 */
private val fieldVariableNameTokenTypes = setOf(
    CjTokens.IDENTIFIER,
    CjTokens.FIELD_IDENTIFIER,
)

/**
 * 属性名称可接受的 light-tree token 类型集合。
 */
private val propertyNameTokenTypes = setOf(
    CjTokens.IDENTIFIER,
    CjTokens.FIELD_IDENTIFIER,
)

/**
 * 收集 source 对应 light-tree 子树中的所有节点。
 *
 * 与 leaf-token 收集不同，该方法保留中间语法节点，用于函数/属性等可能由复合节点
 * 表示名称的诊断定位。
 */
private fun CjSourceElement.collectSourceNodes(): List<LighterASTNode> {
    val nodes = mutableListOf<LighterASTNode>()

    fun collect(node: LighterASTNode) {
        nodes += node
        treeStructure.children(node).forEach(::collect)
    }

    collect(lighterASTNode)
    return nodes
}

/**
 * 收集 source 对应 light-tree 子树中的叶子 token。
 */
private fun CjSourceElement.collectLeafTokens(): List<LighterASTNode> {
    val tokens = mutableListOf<LighterASTNode>()

    fun collectLeaves(node: LighterASTNode) {
        val children = treeStructure.children(node)
        if (children.isEmpty()) {
            tokens += node
            return
        }
        children.forEach(::collectLeaves)
    }

    collectLeaves(lighterASTNode)
    return tokens
}

/** 用于声明范围定位的边界 filler；声明内部的注释仍处于首末语法 token 之间。 */
private fun LighterASTNode.isCommentOrWhitespace(): Boolean =
    tokenType == CjTokens.WHITE_SPACE || CjTokens.COMMENTS.contains(tokenType)

/**
 * class-like 声明关键字 token 集合。
 */
private val classLikeDeclarationKeywords = setOf(
    CjTokens.CLASS_KEYWORD,
    CjTokens.STRUCT_KEYWORD,
    CjTokens.INTERFACE_KEYWORD,
    CjTokens.ENUM_KEYWORD,
)

/**
 * 继承环诊断允许作为声明头起点的关键字 token 集合。
 */
private val inheritanceCycleDeclarationKeywords = classLikeDeclarationKeywords + CjTokens.EXTEND_KEYWORD

/**
 * 读取 flyweight light-tree 节点的非空子节点列表。
 */
private fun FlyweightCapableTreeStructure<LighterASTNode>.children(
    node: LighterASTNode,
): List<LighterASTNode> {
    val childrenRef = Ref<Array<LighterASTNode?>>()
    getChildren(node, childrenRef)
    return childrenRef.get()?.filterNotNull().orEmpty()
}
