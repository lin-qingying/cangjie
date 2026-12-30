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

package org.cangnova.cangjie.parsing

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.lang.LanguageUtil
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.impl.source.PsiPlainTextFileImpl
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet
import org.cangnova.cangjie.lang.CangJieFileType
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.lexer.cdoc.lexer.CDocTokens
import org.cangnova.cangjie.lexer.cdoc.parser.CDocElementType
import org.cangnova.cangjie.lexer.cdoc.psi.impl.CDocLink
import org.cangnova.cangjie.psi.CjFile
import org.cangnova.cangjie.psi.CjNodeType
import org.cangnova.cangjie.psi.CjNodeTypes
import org.cangnova.cangjie.psi.stubs.elements.CjFileElementType
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementType

/**
 * 表示 `CangJieParserDefinition`，承载仓颉语法解析中的语法节点、索引桩或辅助模型。
 */
class CangJieParserDefinition : ParserDefinition {
    /**
     * 实现 `createLexer` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createLexer(project: Project?): Lexer = CangJieLexer()

    /**
     * 实现 `createParser` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createParser(project: Project?): PsiParser = CangJieParser(project!!)


    /**
     * 实现 `getFileNodeType` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getFileNodeType(): IFileElementType = CjFileElementType.INSTANCE


    /**
     * 实现 `getCommentTokens` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getCommentTokens(): TokenSet = CjTokens.COMMENTS

    /**
     * 实现 `getWhitespaceTokens` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getWhitespaceTokens(): TokenSet = CjTokens.WHITESPACES

    /**
     * 实现 `getStringLiteralElements` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getStringLiteralElements(): TokenSet = TokenSet.EMPTY

    /**
     * PSI 修改后平台会依据此契约调整 token 间空白。重新词法分析相邻 token，禁止把
     * public 与 func、mut 与 prop 等拼成另一个标识符；字符串模板片段保持原始内容边界。
     */
    override fun spaceExistenceTypeBetweenTokens(
        left: ASTNode,
        right: ASTNode,
    ): ParserDefinition.SpaceRequirements {
        if (left.elementType == CjTokens.EOL_COMMENT || left.elementType == CjTokens.SHEBANG_COMMENT) {
            return ParserDefinition.SpaceRequirements.MUST_LINE_BREAK
        }
        if (STRING_TEMPLATE_TOKENS.contains(left.elementType) || STRING_TEMPLATE_TOKENS.contains(right.elementType)) {
            return ParserDefinition.SpaceRequirements.MAY
        }
        return LanguageUtil.canStickTokensTogetherByLexer(left, right, CangJieLexer())
    }

    /**
     * 实现 `createElement` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createElement(astNode: ASTNode): PsiElement {
        return when (val elementType = astNode.elementType) {
            is CjStubElementType<*, *> -> elementType.createPsiFromAst(astNode)
            CjNodeTypes.TYPE_CODE_FRAGMENT, CjNodeTypes.EXPRESSION_CODE_FRAGMENT, CjNodeTypes.BLOCK_CODE_FRAGMENT,
            CjNodeTypes.MACRO_CODE_FRAGMENT -> ASTWrapperPsiElement(
                astNode,
            )

            is CDocElementType -> elementType.createPsi(astNode)
            CDocTokens.MARKDOWN_LINK -> CDocLink(astNode)
            else -> (elementType as CjNodeType).createPsi(astNode)
        }
    }

    /**
     * 实现 `createFile` 的仓颉语法解析协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createFile(viewProvider: FileViewProvider): PsiFile {


        return when (viewProvider.fileType) {
            is CangJieFileType -> CjFile(viewProvider, false)
            else -> PsiPlainTextFileImpl(viewProvider)
        }


    }


    companion object {
        /** 模板文本 token 依赖字符串词法状态，不能从代码初始状态重新分析后插入空白。 */
        private val STRING_TEMPLATE_TOKENS =
            TokenSet.create(
                CjTokens.OPEN_QUOTE,
                CjTokens.CLOSING_QUOTE,
                CjTokens.REGULAR_STRING_PART,
                CjTokens.ESCAPE_SEQUENCE,
                CjTokens.SHORT_TEMPLATE_ENTRY_START,
                CjTokens.LONG_TEMPLATE_ENTRY_START,
                CjTokens.LONG_TEMPLATE_ENTRY_END,
            )
    }
}

/**
 * 提供 `CangJieParserDefinitionUtil` 单例，集中承载仓颉语法解析的共享状态、工厂或工具行为。
 */
object CangJieParserDefinitionUtil {
    /**
     * 保存 `STD_SCRIPT_SUFFIX`，供仓颉语法解析流程读取节点结构或语义信息。
     */
    const val STD_SCRIPT_SUFFIX = "cj"


}
