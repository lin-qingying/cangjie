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
package org.cangnova.cangjie.psi.stubs.elements

import org.cangnova.cangjie.psi.ElementTypeUtils
import org.cangnova.cangjie.lang.CangJieLanguage
import org.cangnova.cangjie.lexer.CangJieLexer
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.parsing.CangJieParser
import org.cangnova.cangjie.parsing.createCangJiePsiBuilder
import org.cangnova.cangjie.parsing.requireParserSeed
import org.cangnova.cangjie.parsing.copyParserSeedForReparse
import org.cangnova.cangjie.psi.CjFunctionLiteral
import org.cangnova.cangjie.psi.CjLambdaExpression
import org.cangnova.cangjie.psi.CjParameterList
import com.intellij.lang.ASTNode
import com.intellij.lang.Language
import com.intellij.lexer.Lexer
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.ICompositeElementType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.IErrorCounterReparseableElementType
import com.intellij.psi.util.PsiTreeUtil

  /**
   * 表示 `LambdaExpressionElementType`，承载PSI Stub中的语法节点、索引桩或辅助模型。
   */
  class LambdaExpressionElementType :
    IErrorCounterReparseableElementType("LAMBDA_EXPRESSION", CangJieLanguage),
    ICompositeElementType {
    /**
     * 实现 `createCompositeNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createCompositeNode(): ASTNode {
        return CjLambdaExpression(null)
    }

    /**
     * 实现 `parseContents` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun parseContents(chameleon: ASTNode): ASTNode {
        val project = chameleon.psi.project
        val builder = createCangJiePsiBuilder(project, chameleon, CangJieLanguage)
        return CangJieParser.parseLambdaExpression(
            builder, chameleon.requireParserSeed(),
        ).firstChildNode
    }

    /**
     * 实现 `createNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createNode(text: CharSequence?): ASTNode {
        return CjLambdaExpression(text)
    }

    override fun isValidReparse(oldNode: ASTNode, newNode: ASTNode): Boolean =
        copyParserSeedForReparse(oldNode, newNode)

    /**
     * 实现 `isParsable` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun isParsable(parent: ASTNode?, buffer: CharSequence, fileLanguage: Language, project: Project): Boolean {
        return super.isParsable(parent, buffer, fileLanguage, project) && !wasArrowMovedOrDeleted(
            parent,
            buffer,
        ) && !wasParameterCommaMovedOrDeleted(parent, buffer)
    }

    /**
     * 实现 `getErrorsCount` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getErrorsCount(seq: CharSequence, fileLanguage: Language?, project: Project?): Int {
        return ElementTypeUtils.getCangJieBlockImbalanceCount(seq)
    }

    companion object {
        private fun wasArrowMovedOrDeleted(parent: ASTNode?, buffer: CharSequence): Boolean {
            val lambdaExpression: CjLambdaExpression? = findLambdaExpression(parent)
            if (lambdaExpression == null) {
                return false
            }

            val literal: CjFunctionLiteral = lambdaExpression.functionLiteral
            val arrow: PsiElement? = literal.arrow

            // No arrow in original node
            if (arrow == null) return false

            val arrowOffset: Int = arrow.startOffsetInParent + literal.startOffsetInParent

            return hasTokenMoved(lambdaExpression.text, buffer, arrowOffset, CjTokens.DOUBLE_ARROW)
        }

        private fun wasParameterCommaMovedOrDeleted(parent: ASTNode?, buffer: CharSequence): Boolean {
            val lambdaExpression: CjLambdaExpression? = findLambdaExpression(parent)
            if (lambdaExpression == null) {
                return false
            }

            val literal: CjFunctionLiteral = lambdaExpression.functionLiteral
            val valueParameterList: CjParameterList? = literal.valueParameterList
            if (valueParameterList == null || valueParameterList.parameters.size <= 1) {
                return false
            }

            val comma: PsiElement? = valueParameterList.firstComma
            if (comma == null) {
                return false
            }

            val commaOffset: Int = comma.textOffset - lambdaExpression.textOffset
            return hasTokenMoved(lambdaExpression.text, buffer, commaOffset, CjTokens.COMMA)
        }

        private fun findLambdaExpression(parent: ASTNode?): CjLambdaExpression? {
            if (parent == null) return null

            val parentPsi: PsiElement? = parent.psi
            val lambdaExpressions: Array<CjLambdaExpression?>? =
                PsiTreeUtil.getChildrenOfType(parentPsi, CjLambdaExpression::class.java)
            if (lambdaExpressions == null || lambdaExpressions.size != 1) return null

            // Now works only when actual node can be spotted ambiguously. Need change in API.
            return lambdaExpressions[0]
        }

        private fun hasTokenMoved(
            oldText: String,
            buffer: CharSequence,
            oldOffset: Int,
            tokenType: IElementType?,
        ): Boolean {
            val oldLexer: Lexer = CangJieLexer()
            oldLexer.start(oldText)

            val newLexer: Lexer = CangJieLexer()
            newLexer.start(buffer)

            while (true) {
                val oldType = oldLexer.tokenType
                if (oldType == null) break // Didn't find an expected token. Consider it as no token was present.

                val newType = newLexer.tokenType
                if (newType == null) return true // New text was finished before reaching expected token in old text

                if (newType !== oldType) {
                    if (CjTokens.ALL_WHITESPACE_TOKENS.contains(newType)) {
                        newLexer.advance()
                        continue
                    } else if (CjTokens.ALL_WHITESPACE_TOKENS.contains(oldType)) {
                        oldLexer.advance()
                        continue
                    }

                    return true // Expected token was moved or deleted
                }

                if (oldType === tokenType && oldLexer.currentPosition.offset == oldOffset) {
                    break
                }

                oldLexer.advance()
                newLexer.advance()
            }

            return false
        }
    }
}
