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
import org.cangnova.cangjie.psi.CjBlockExpression
import org.cangnova.cangjie.psi.CjCaseBlockExpression
import com.intellij.lang.ASTNode
import com.intellij.lang.Language
import com.intellij.openapi.project.Project
import com.intellij.psi.tree.ICompositeElementType
import com.intellij.psi.tree.IErrorCounterReparseableElementType
/**
 * 表示 `CaseBlockExpressionElementType`，承载PSI Stub中的语法节点、索引桩或辅助模型。
 */
class CaseBlockExpressionElementType : BlockExpressionElementType("CASE_BLOCK") {
    /**
     * 实现 `parseContents` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun parseContents(chameleon: ASTNode): ASTNode {
        val project = chameleon.psi.project
        val builder = createCangJiePsiBuilder(project, chameleon, CangJieLanguage)

        return CangJieParser.parseBlockExpression(
            builder, chameleon.requireParserSeed(),
        ).firstChildNode
    }

    /**
     * 实现 `createCompositeNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createCompositeNode() = CjCaseBlockExpression(null)

    /**
     * 实现 `createNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createNode(text: CharSequence?) = CjCaseBlockExpression(text)
}

/**
 * 表示 `BlockExpressionElementType`，承载PSI Stub中的语法节点、索引桩或辅助模型。
 */
open class BlockExpressionElementType(debugName: String = "BLOCK") :
    IErrorCounterReparseableElementType(debugName, CangJieLanguage),
    ICompositeElementType {

    init {
//            DummyHolderFactory.setFactory(CangJieDummyHolderFactory())
    }

    /**
     * 实现 `createCompositeNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createCompositeNode() = CjBlockExpression(null)

    /**
     * 实现 `createNode` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun createNode(text: CharSequence?) = CjBlockExpression(text)

    override fun isValidReparse(oldNode: ASTNode, newNode: ASTNode): Boolean =
        copyParserSeedForReparse(oldNode, newNode)

    /**
     * 实现 `isParsable` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun isParsable(parent: ASTNode?, buffer: CharSequence, fileLanguage: Language, project: Project) =
        fileLanguage.isKindOf(CangJieLanguage) &&
            isAllowedParentNode(parent) &&
            isReparseableBlock(buffer) &&
            super.isParsable(buffer, fileLanguage, project)

    /**
     * 实现 `getErrorsCount` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun getErrorsCount(seq: CharSequence, fileLanguage: Language, project: Project) =
        ElementTypeUtils.getCangJieBlockImbalanceCount(seq)

    /**
     * 实现 `parseContents` 的PSI Stub协议回调，保持与 IntelliJ PSI 访问契约一致。
     */
    override fun parseContents(chameleon: ASTNode): ASTNode {

        val project = chameleon.psi.project
        val builder = createCangJiePsiBuilder(project, chameleon, CangJieLanguage)

        return CangJieParser.parseBlockExpression(
            builder, chameleon.requireParserSeed(),
        ).firstChildNode
    }

    companion object {

        private fun isAllowedParentNode(node: ASTNode?) =
            node != null

        fun isReparseableBlock(blockText: CharSequence): Boolean {
            fun advanceWhitespacesCheckIsEndOrArrow(lexer: CangJieLexer): Boolean {
                lexer.advance()
                while (lexer.tokenType != null && lexer.tokenType != CjTokens.EOF) {
                    // 仓颉 lambda 使用 `=>`（DOUBLE_ARROW），`->`（ARROW）属于函数类型语法。
                    if (lexer.tokenType == CjTokens.DOUBLE_ARROW) return true
                    if (!CjTokens.ALL_WHITESPACE_TOKENS.contains(lexer.tokenType)) return false
                    lexer.advance()
                }
                return true
            }

            val lexer = CangJieLexer()
            lexer.start(blockText)

            // 尝试解析后面跟一个箭头的简单名称列表
            //   {a -> ...}
            //   {a, b -> ...}
            //   {(a, b) -> ... }
            if (lexer.tokenType != CjTokens.LBRACE) return false

            if (advanceWhitespacesCheckIsEndOrArrow(lexer)) return false

            if (lexer.tokenType != CjTokens.COLON &&
                lexer.tokenType != CjTokens.IDENTIFIER &&
                lexer.tokenType != CjTokens.LPAR
            ) {
                return true
            }

            val searchForRPAR = lexer.tokenType == CjTokens.LPAR

            if (advanceWhitespacesCheckIsEndOrArrow(lexer)) return false

            val preferParamsToExpressions = lexer.tokenType == CjTokens.COMMA || lexer.tokenType == CjTokens.COLON

            while (true) {
                if (lexer.tokenType == CjTokens.LBRACE) return true
                if (lexer.tokenType == CjTokens.RBRACE) return !preferParamsToExpressions

                if (searchForRPAR && lexer.tokenType == CjTokens.RPAR) {
                    return !advanceWhitespacesCheckIsEndOrArrow(lexer)
                }

                if (advanceWhitespacesCheckIsEndOrArrow(lexer)) return false
            }
        }
    }
}
