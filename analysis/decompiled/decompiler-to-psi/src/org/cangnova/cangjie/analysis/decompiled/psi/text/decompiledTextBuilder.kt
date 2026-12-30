package org.cangnova.cangjie.analysis.decompiled.psi.text

import com.intellij.psi.PsiElement
import org.cangnova.cangjie.analysis.api.renderer.base.PrettyPrinter
import org.cangnova.cangjie.analysis.decompiler.stub.COMPILED_DEFAULT_INITIALIZER
import org.cangnova.cangjie.lexer.CjKeywordToken
import org.cangnova.cangjie.lexer.CjSingleValueToken
import org.cangnova.cangjie.lexer.CjTokens
import org.cangnova.cangjie.name.Name
import org.cangnova.cangjie.name.OperatorNameConventions
import org.cangnova.cangjie.name.OperatorNameConventions.asOperatorString
import org.cangnova.cangjie.psi.CjAnnotated
import org.cangnova.cangjie.psi.CjBinaryExpression
import org.cangnova.cangjie.psi.CjBindingPattern
import org.cangnova.cangjie.psi.CjCallExpression
import org.cangnova.cangjie.psi.CjCasePatternElement
import org.cangnova.cangjie.psi.CjCollectionLiteralExpression
import org.cangnova.cangjie.psi.CjConstantExpression
import org.cangnova.cangjie.psi.CjDeclaration
import org.cangnova.cangjie.psi.CjDotQualifiedExpression
import org.cangnova.cangjie.psi.CjEnum
import org.cangnova.cangjie.psi.CjEnumConstructor
import org.cangnova.cangjie.psi.CjEnumPattern
import org.cangnova.cangjie.psi.CjExpression
import org.cangnova.cangjie.psi.CjExtend
import org.cangnova.cangjie.psi.CjFieldVariable
import org.cangnova.cangjie.psi.CjFinalizer
import org.cangnova.cangjie.psi.CjLiteralStringTemplateEntry
import org.cangnova.cangjie.psi.CjMacroDeclaration
import org.cangnova.cangjie.psi.CjMainFunction
import org.cangnova.cangjie.psi.CjModifierList
import org.cangnova.cangjie.psi.CjNameBasicReferenceExpression
import org.cangnova.cangjie.psi.CjNameReferenceExpression
import org.cangnova.cangjie.psi.CjNamedFunction
import org.cangnova.cangjie.psi.CjParameter
import org.cangnova.cangjie.psi.CjParameterList
import org.cangnova.cangjie.psi.CjPatternVariable
import org.cangnova.cangjie.psi.CjPostfixExpression
import org.cangnova.cangjie.psi.CjPrefixExpression
import org.cangnova.cangjie.psi.CjPrimaryConstructor
import org.cangnova.cangjie.psi.CjProperty
import org.cangnova.cangjie.psi.CjPropertyAccessor
import org.cangnova.cangjie.psi.CjSecondaryConstructor
import org.cangnova.cangjie.psi.CjStringTemplateExpression
import org.cangnova.cangjie.psi.CjTuplePattern
import org.cangnova.cangjie.psi.CjTypeAlias
import org.cangnova.cangjie.psi.CjTypeConstraint
import org.cangnova.cangjie.psi.CjTypeConstraintList
import org.cangnova.cangjie.psi.CjTypeParameter
import org.cangnova.cangjie.psi.CjTypeParameterList
import org.cangnova.cangjie.psi.CjTypeStatement
import org.cangnova.cangjie.psi.CjValueArgumentList
import org.cangnova.cangjie.psi.CjVisitorUnit
import org.cangnova.cangjie.psi.CjWildcardPattern
import org.cangnova.cangjie.psi.stubs.CangJieConstantExpressionStub
import org.cangnova.cangjie.psi.stubs.CangJieFileStubKind
import org.cangnova.cangjie.psi.stubs.CangJieImportDirectiveStub
import org.cangnova.cangjie.psi.stubs.CangJiePackageDirectiveStub
import org.cangnova.cangjie.psi.stubs.elements.CjStubElementTypes
import org.cangnova.cangjie.psi.stubs.elements.CjTokenSets.FILE_DECLARATION_TYPES
import org.cangnova.cangjie.psi.stubs.impl.CangJieFileStubImpl
import org.cangnova.cangjie.psi.stubs.impl.ModifierMaskUtils

/**
 * 反编译文本中用于替代真实函数体、初始化器或访问器实现的固定占位注释。
 */
private const val DECOMPILED_CODE_COMMENT = "/* compiled code */"

/** 从脱离源文件 AST 的注解参数 Stub 子树重建仓颉实参文本。 */
private fun renderAnnotationArguments(argumentList: CjValueArgumentList): String = renderValueArguments(argumentList, "[", "]")

/** 按 Cangjie 调用语法渲染已持久化的值实参。 */
private fun renderValueArguments(
    argumentList: CjValueArgumentList,
    open: String,
    close: String,
): String =
    argumentList.arguments.joinToString(prefix = open, postfix = close, separator = ", ") { argument ->
        buildString {
            argument.getArgumentName()?.let { name ->
                append(name.asName.asString())
                append(": ")
            }
            val expression =
                requireNotNull(argument.getArgumentExpression()) {
                    "Compiled annotation argument has no expression stub"
                }
            append(renderAnnotationExpression(expression))
        }
    }

/** 从持久化表达式节点读取注解常量，不通过 PSI.text 触发 file AST 构建。 */
private fun renderAnnotationExpression(expression: CjExpression): String =
    when (expression) {
        is CjStringTemplateExpression -> {
            buildString {
                append('"')
                expression.entries.forEach { entry ->
                    val entryText =
                        requireNotNull(entry.stub) {
                            "Compiled annotation string entry has no text stub: ${entry::class.simpleName}"
                        }.text()
                    if (entry is CjLiteralStringTemplateEntry) {
                        appendEscapedStringLiteral(entryText)
                    } else {
                        append(entryText)
                    }
                }
                append('"')
            }
        }

        is CjBinaryExpression -> {
            val left = requireNotNull(expression.left) { "Compiled binary annotation has no left operand stub" }
            val right = requireNotNull(expression.right) { "Compiled binary annotation has no right operand stub" }
            val operation =
                requireNotNull(expression.operationReference.operationSignTokenType) {
                    "Compiled binary annotation has no operation token stub"
                }
            "${renderBinaryOperand(left)} ${operation.value} ${renderBinaryOperand(right)}"
        }

        is CjPrefixExpression -> {
            val operand = requireNotNull(expression.baseExpression) { "Compiled prefix expression has no operand stub" }
            val operation =
                requireNotNull(expression.operationReference.referencedNameElementType as? CjSingleValueToken) {
                    "Compiled prefix expression has no operation token stub"
                }
            val operandText = renderAnnotationExpression(operand)
            val groupedOperand = if (operand is CjBinaryExpression) "($operandText)" else operandText
            "${operation.value}$groupedOperand"
        }

        is CjPostfixExpression -> {
            val operand = requireNotNull(expression.baseExpression) { "Compiled postfix expression has no operand stub" }
            val operation =
                requireNotNull(expression.operationReference.referencedNameElementType as? CjSingleValueToken) {
                    "Compiled postfix expression has no operation token stub"
                }
            val operandText = renderAnnotationExpression(operand)
            val groupedOperand = if (operand is CjBinaryExpression) "($operandText)" else operandText
            "$groupedOperand${operation.value}"
        }

        is CjCallExpression -> {
            buildString {
                val callee = requireNotNull(expression.calleeExpression) { "Compiled call has no callee stub" }
                append(renderAnnotationExpression(callee))
                val typeArguments = expression.typeArgumentList?.arguments.orEmpty()
                if (typeArguments.isNotEmpty()) {
                    append(
                        typeArguments.joinToString(prefix = "<", postfix = ">", separator = ", ") { projection ->
                            requireNotNull(projection.typeReference) { "Compiled call type argument has no type stub" }.getTypeText()
                        },
                    )
                }
                val argumentList = expression.valueArgumentList
                append(if (argumentList == null) "()" else renderValueArguments(argumentList, "(", ")"))
            }
        }

        is CjCollectionLiteralExpression -> {
            expression.innerExpressions.joinToString(
                prefix = "[",
                postfix = "]",
                separator = ", ",
                transform = ::renderAnnotationExpression,
            )
        }

        is CjConstantExpression -> {
            requireNotNull(expression.stub as? CangJieConstantExpressionStub) {
                "Compiled annotation constant has no value stub"
            }.value()
        }

        is CjDotQualifiedExpression -> {
            val selector =
                requireNotNull(expression.selectorExpression) {
                    "Compiled qualified annotation reference has no selector stub"
                }
            "${renderAnnotationExpression(expression.receiverExpression)}.${renderAnnotationExpression(selector)}"
        }

        is CjNameReferenceExpression -> {
            expression.referencedName
        }

        is CjNameBasicReferenceExpression -> {
            expression.referencedName
        }

        else -> {
            error("Unsupported compiled annotation expression stub: ${expression::class.qualifiedName}")
        }
    }

/** 嵌套二元 Stub 会编码括号分组；反编译文本显式恢复该分组。 */
private fun renderBinaryOperand(expression: CjExpression): String {
    val rendered = renderAnnotationExpression(expression)
    return if (expression is CjBinaryExpression) "($rendered)" else rendered
}

/** 将字符串字面片段转义为双引号仓颉字符串的规范写法。 */
private fun StringBuilder.appendEscapedStringLiteral(text: String) {
    text.forEach { char ->
        when (char) {
            '\\' -> {
                append('\\').append('\\')
            }

            '"' -> {
                append('\\').append('"')
            }

            '$' -> {
                append('\\').append('$')
            }

            '\n' -> {
                append('\\').append('n')
            }

            '\r' -> {
                append('\\').append('r')
            }

            '\t' -> {
                append('\\').append('t')
            }

            else -> {
                if (char.code < 32) {
                    append("\\u{")
                    append(char.code.toString(16))
                    append('}')
                } else {
                    append(char)
                }
            }
        }
    }
}

/**
 * 对齐 Kotlin `decompiledTextBuilder.kt`：
 * 这里只接受 compiled file stub，并在函数内部声明 visitor 驱动 stub-backed PSI 渲染。
 */
internal fun buildDecompiledText(fileStub: CangJieFileStubImpl): String =
    PrettyPrinter(indentSize = 4)
        .apply {
            (fileStub.kind as? CangJieFileStubKind.Invalid)?.errorMessage?.let {
                return it
            }

            appendLine("// IntelliJ API Decompiler stub source generated from a .cjo file")
            appendLine("// Implementation of declarations is not available")
            appendLine()

            // 仅对 hard 关键字（isSoft == false）转义：soft 关键字（get/set/file/vararg）与 soft modifier
            // （sealed/abstract/open）在标识符位置官方 lexer 不识别为关键字，加反引号属冗余转义。
            val keywordNames =
                CjTokens.KEYWORDALL.types
                    .filterIsInstance<CjKeywordToken>()
                    .filter { keyword -> !keyword.isSoft }
                    .mapTo(hashSetOf()) { keyword -> keyword.value }

            fun renderIdentifier(identifier: String): String = if (identifier in keywordNames) "`$identifier`" else identifier

            /** 构造器路径由原表达式 stub 提供；类型实参保持在各自引用节点上。 */
            fun renderPatternConstructor(expression: CjExpression): String =
                when (expression) {
                    is CjNameReferenceExpression -> {
                        buildString {
                            append(renderIdentifier(expression.referencedName))
                            if (expression.typeArguments.isNotEmpty()) {
                                append(
                                    expression.typeArguments.joinToString(prefix = "<", postfix = ">", separator = ", ") {
                                        requireNotNull(
                                            it.typeReference,
                                        ) { "Compiled enum pattern type argument has no type stub" }.getTypeText()
                                    },
                                )
                            }
                        }
                    }

                    is CjDotQualifiedExpression -> {
                        renderPatternConstructor(expression.receiverExpression) + "." +
                            renderPatternConstructor(
                                requireNotNull(expression.selectorExpression) {
                                    "Compiled enum pattern constructor has no selector stub"
                                },
                            )
                    }

                    else -> {
                        error("Compiled declaration pattern requires its actual constructor reference: ${expression::class.simpleName}")
                    }
                }

            /** 声明文本递归读取已验证的真实模式树，不能把解构或表达式模式改成通配绑定。 */
            fun renderDeclarationPattern(pattern: CjCasePatternElement): String =
                when (pattern) {
                    is CjBindingPattern -> {
                        renderIdentifier(requireNotNull(pattern.name) { "Compiled binding pattern has no name" })
                    }

                    is CjWildcardPattern -> {
                        "_"
                    }

                    is CjTuplePattern -> {
                        pattern.patterns.joinToString(prefix = "(", postfix = ")", separator = ", ") {
                            renderDeclarationPattern(it)
                        }
                    }

                    is CjEnumPattern -> {
                        renderPatternConstructor(
                            requireNotNull(pattern.expression) {
                                "Compiled enum pattern has no constructor reference stub"
                            },
                        ) +
                            pattern.patterns.joinToString(prefix = "(", postfix = ")", separator = ", ") {
                                renderDeclarationPattern(it)
                            }
                    }

                    else -> {
                        error("This pattern cannot form a compiled declaration header: ${pattern::class.simpleName}")
                    }
                }

            fun renderFqName(fqName: org.cangnova.cangjie.name.FqName): String =
                fqName.pathSegments().joinToString(".") { segment -> segment.asString() }

            val packageFqName = fileStub.getPackageFqName()
            if (!packageFqName.isRoot) {
                val isMacroPackage =
                    fileStub.childrenStubs
                        .filterIsInstance<CangJiePackageDirectiveStub>()
                        .firstOrNull()
                        ?.isMacroPackage == true
                if (isMacroPackage) {
                    append("macro ")
                }
                append("package ")
                appendLine(renderFqName(packageFqName))
                appendLine()
            }

            fun renderImportItem(importItem: CangJieImportDirectiveStub.ImportItemInfo): String? {
                val importedFqName = importItem.importedFqName ?: return null
                return buildString {
                    importItem.organizationName?.let {
                        append(renderIdentifier(it.asString()))
                        append("::")
                    }
                    append(renderFqName(importedFqName))
                    if (importItem.isAllUnder) {
                        append(".*")
                    }
                    importItem.aliasName?.takeIf(String::isNotBlank)?.let { aliasName: String ->
                        append(" as ")
                        append(renderIdentifier(aliasName))
                    }
                }
            }

            fun printImportDirective(importDirective: CangJieImportDirectiveStub) {
                val renderedImportItems =
                    importDirective.getImportItems().mapNotNull { importItem: CangJieImportDirectiveStub.ImportItemInfo ->
                        renderImportItem(importItem)
                    }
                renderedImportItems.forEachIndexed { index: Int, importItem: String ->
                    if (index > 0) {
                        appendLine()
                    }
                    append("import ")
                    append(importItem)
                }
            }

            val importDirectives =
                fileStub
                    .findChildStubByType(CjStubElementTypes.IMPORT_LIST)
                    ?.childrenStubs
                    ?.filterIsInstance<CangJieImportDirectiveStub>()
                    .orEmpty()
            printCollectionIfNotEmpty(importDirectives, separator = "\n", postfix = "\n\n") { importDirective ->
                printImportDirective(importDirective)
            }

            // The visitor is declared as local to capture the pretty printer as a context
            val visitor =
                object : CjVisitorUnit() {
                    private inline val explicitThis get() = this

                    override fun visitClass(cclass: org.cangnova.cangjie.psi.CjClass) {
                        renderAnnotations(cclass)
                        renderTypeStatement(cclass)
                    }

                    override fun visitStruct(cstruct: org.cangnova.cangjie.psi.CjStruct) {
                        renderAnnotations(cstruct)
                        renderTypeStatement(cstruct)
                    }

                    override fun visitInterface(cinterface: org.cangnova.cangjie.psi.CjInterface) {
                        renderAnnotations(cinterface)
                        renderTypeStatement(cinterface)
                    }

                    override fun visitExtend(extend: CjExtend) {
                        renderAnnotations(extend)
                        // extend 的目标是类型位置，不能对 Unit/Int64 等类型关键字做 renderIdentifier（会包 ``）
                        renderTypeStatement(
                            typeStatement = extend,
                            nameText =
                                extend.receiverTypeReceiver?.getTypeText()?.takeIf(String::isNotBlank)
                                    ?: extend.name,
                        )
                    }

                    override fun visitEnum(cenum: CjEnum) {
                        renderAnnotations(cenum)
                        renderTypeStatement(cenum)
                    }

                    /** 将 CJO/CFIR annotation stub 投影回反编译源码前缀。 */
                    private fun renderAnnotations(declaration: CjAnnotated) {
                        declaration.annotationEntries.forEach { annotation ->
                            append(if (annotation.isCompileTimeVisible) "@!" else "@")
                            append(annotation.shortName?.asString().orEmpty())
                            annotation.valueArgumentList?.let { append(renderAnnotationArguments(it)) }
                            appendLine()
                        }
                    }

                    private fun renderTypeStatement(
                        typeStatement: CjTypeStatement,
                        nameText: String? = typeStatement.name?.let(::renderIdentifier),
                    ) {
                        withSuffix(" ") { typeStatement.modifierList?.accept(this) }
                        append(typeStatement.typeName)
                        withPrefix(" ") { nameText?.takeIf(String::isNotBlank)?.let(::append) }
                        typeStatement.typeParameterList?.accept(this)

                        val superTypes =
                            buildList {
                                addAll(typeStatement.superTypeListEntries.mapNotNull { entry -> entry.typeReference?.getTypeText() })
                            }
                        withPrefix(" <: ") {
                            if (superTypes.isNotEmpty()) {
                                append(superTypes.joinToString(" & "))
                            }
                        }

                        withPrefix(" ") { typeStatement.typeConstraintList?.accept(this) }
                        appendLine(" {")
                        withIndent {
                            if (typeStatement is CjEnum) {
                                // 枚举构造项也属于类体声明，先划分再渲染，避免源码文本重复写出同一构造项。
                                val (enumEntries, members) = typeStatement.declarations.partition { it is CjEnumConstructor }
                                withSuffix("\n") {
                                    "\n\n".separated(
                                        {
                                            if (enumEntries.isNotEmpty()) {
                                                printCollection(enumEntries, prefix = "| ", separator = "\n\n| ") {
                                                    it.accept(explicitThis)
                                                }
                                            }
                                        },
                                        {
                                            printCollectionIfNotEmpty(members, separator = "\n\n") {
                                                it.accept(explicitThis)
                                            }
                                        },
                                    )
                                }
                            } else {
                                withSuffix("\n") {
                                    printCollectionIfNotEmpty(typeStatement.declarations, separator = "\n\n") {
                                        it.accept(explicitThis)
                                    }
                                }
                            }
                        }
                        append("}")
                    }

                    override fun visitEnumConstructor(enumConstructor: CjEnumConstructor) {
                        renderAnnotations(enumConstructor)
                        withSuffix(" ") { enumConstructor.modifierList?.accept(this) }
                        append(enumConstructor.name?.let(::renderIdentifier).orEmpty())
                        if (enumConstructor.hasParameters()) {
                            append(
                                enumConstructor.typeReferences.joinToString(prefix = "(", postfix = ")") { typeReference ->
                                    typeReference.getTypeText()
                                },
                            )
                        }
                    }

                    override fun visitTypeAlias(typeAlias: CjTypeAlias) {
                        renderAnnotations(typeAlias)
                        withSuffix(" ") { typeAlias.modifierList?.accept(this) }
                        append("type ")
                        append(typeAlias.name?.let(::renderIdentifier).orEmpty())
                        typeAlias.typeParameterList?.accept(this)
                        withPrefix(" ") { typeAlias.typeConstraintList?.accept(this) }
                        withPrefix(" = ") {
                            typeAlias
                                .getTypeReference()
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                    }

                    override fun visitNamedFunction(function: CjNamedFunction) {
                        renderAnnotations(function)
                        withSuffix(" ") { function.modifierList?.accept(this) }
                        if (function.name == "init") {
                            append("init")
                            function.valueParameterList?.accept(this) ?: append("()")
                            printBody(hasBody = true)
                            return
                        }
                        append("func ")
                        append(
                            function.name
                                ?.let { name ->
                                    val nameId = Name.identifier(name)
                                    // operator 修饰符或内部 *operator_* 名都应还原为源码操作符文本
                                    if (function.hasModifier(CjTokens.OPERATOR_KEYWORD) ||
                                        nameId in OperatorNameConventions.TOKENS_BY_OPERATOR_NAME
                                    ) {
                                        nameId.asOperatorString()
                                    } else {
                                        renderIdentifier(name)
                                    }
                                }.orEmpty(),
                        )
                        function.typeParameterList?.accept(this)
                        function.valueParameterList?.accept(this) ?: append("()")
                        withPrefix(": ") {
                            function.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        withPrefix(" ") { function.typeConstraintList?.accept(this) }
                        printBody(function.hasBody())
                    }

                    override fun visitMacroDeclaration(function: CjMacroDeclaration) {
                        renderAnnotations(function)
                        withSuffix(" ") { function.modifierList?.accept(this) }
                        append("macro ")
                        append(function.name?.let(::renderIdentifier).orEmpty())
                        function.typeParameterList?.accept(this)
                        function.valueParameterList?.accept(this) ?: append("()")
                        withPrefix(": ") {
                            function.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        withPrefix(" ") { function.typeConstraintList?.accept(this) }
                        printBody(function.hasBody())
                    }

                    override fun visitMainFunction(mainFunction: CjMainFunction) {
                        renderAnnotations(mainFunction)
                        withSuffix(" ") { mainFunction.modifierList?.accept(this) }
                        append("main")
                        mainFunction.valueParameterList?.accept(this) ?: append("()")
                        withPrefix(": ") {
                            mainFunction.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        withPrefix(" ") { mainFunction.typeConstraintList?.accept(this) }
                        printBody(mainFunction.hasBody())
                    }

                    override fun visitSecondaryConstructor(constructor: CjSecondaryConstructor) {
                        renderAnnotations(constructor)
                        withSuffix(" ") { constructor.modifierList?.accept(this) }
                        append("init")
                        constructor.valueParameterList?.accept(this) ?: append("()")
                        printBody(hasBody = true)
                    }

                    override fun visitPrimaryConstructor(constructor: CjPrimaryConstructor) {
                        renderAnnotations(constructor)
                        withSuffix(" ") { constructor.modifierList?.accept(this) }
                        append(constructor.name?.let(::renderIdentifier).orEmpty())
                        constructor.valueParameterList?.accept(this) ?: append("()")
                        printBody(hasBody = true)
                    }

                    override fun visitFinalizer(constructor: CjFinalizer) {
                        renderAnnotations(constructor)
                        withSuffix(" ") { constructor.modifierList?.accept(this) }
                        append("~init")
                        constructor.valueParameterList?.accept(this) ?: append("()")
                        printBody(constructor.hasBody())
                    }

                    override fun visitProperty(property: CjProperty) {
                        renderAnnotations(property)
                        property.modifierList
                            ?.let { modifierList -> renderedModifiers(modifierList, excludedModifiers = setOf(CjTokens.MUT_KEYWORD)) }
                            ?.takeIf(String::isNotBlank)
                            ?.let { modifiers ->
                                append(modifiers)
                                append(" ")
                            }
                        append(if (property.isVar) "mut prop " else "prop ")
                        append(property.name?.let(::renderIdentifier).orEmpty())
                        withPrefix(": ") {
                            property.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        val accessors = property.accessors
                        if (accessors.isEmpty()) return
                        appendLine(" {")
                        withIndent {
                            printCollection(accessors, separator = "\n") {
                                it.accept(explicitThis)
                            }
                        }
                        appendLine()
                        append("}")
                    }

                    override fun visitFieldVariable(field: CjFieldVariable) {
                        renderAnnotations(field)
                        withSuffix(" ") { field.modifierList?.accept(this) }
                        append(
                            when {
                                field.isConst -> "const "
                                field.isVar -> "var "
                                else -> "let "
                            },
                        )
                        append(field.name?.let(::renderIdentifier).orEmpty())
                        withPrefix(": ") {
                            field.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        if (field.hasInitializer()) {
                            renderCompiledInitializer()
                        }
                    }

                    override fun visitPatternVariable(variable: CjPatternVariable) {
                        renderAnnotations(variable)
                        withSuffix(" ") { variable.modifierList?.accept(this) }
                        append(
                            when {
                                variable.isConst -> "const "
                                variable.isVar -> "var "
                                else -> "let "
                            },
                        )
                        append(
                            renderDeclarationPattern(requireNotNull(variable.pattern) { "Compiled pattern variable has no pattern stub" }),
                        )
                        withPrefix(": ") {
                            variable.typeReference
                                ?.getTypeText()
                                ?.takeIf(String::isNotBlank)
                                ?.let(::append)
                        }
                        if (variable.hasInitializer()) {
                            renderCompiledInitializer()
                        }
                    }

                    override fun visitPropertyAccessor(accessor: CjPropertyAccessor) {
                        renderAnnotations(accessor)
                        withSuffix(" ") { accessor.modifierList?.accept(this) }
                        append(if (accessor.isGetter) "get" else "set")
                        printPropertyAccessorParameterList(accessor)
                        printBody(accessor.hasBody())
                    }

                    override fun visitParameterList(list: CjParameterList) {
                        printCollection(list.parameters, prefix = "(", postfix = ")") {
                            it.accept(explicitThis)
                        }
                    }

                    override fun visitParameter(parameter: CjParameter) {
                        withSuffix(" ") { parameter.modifierList?.accept(this) }
                        append(parameter.name?.let(::renderIdentifier).orEmpty())
                        if (parameter.isNamed) append("!")
                        append(": ")
                        parameter.typeReference
                            ?.getTypeText()
                            ?.takeIf(String::isNotBlank)
                            ?.let(::append)
                        if (parameter.hasDefaultValue()) {
                            renderCompiledInitializer()
                        }
                    }

                    override fun visitTypeParameterList(list: CjTypeParameterList) {
                        printCollection(list.parameters, prefix = "<", postfix = ">") {
                            it.accept(explicitThis)
                        }
                    }

                    override fun visitTypeParameter(parameter: CjTypeParameter) {
                        withSuffix(" ") { parameter.modifierList?.accept(this) }
                        append(parameter.name?.let(::renderIdentifier).orEmpty())
                    }

                    override fun visitTypeConstraintList(list: CjTypeConstraintList) {
                        append("where ")
                        printCollection(list.constraints, separator = ", ") {
                            it.accept(explicitThis)
                        }
                    }

                    override fun visitTypeConstraint(constraint: CjTypeConstraint) {
                        // 类型参数名走 renderIdentifier：与 hard 关键字重名时（如 where func : Base）必须转义，
                        // 否则 parser 重新解析会把 func 当关键字，where 子句语法错。
                        append(
                            constraint.subjectTypeParameterName
                                ?.referencedName
                                ?.let(::renderIdentifier)
                                .orEmpty(),
                        )
                        append(" : ")
                        constraint.boundTypeReference
                            ?.getTypeText()
                            ?.takeIf(String::isNotBlank)
                            ?.let(::append)
                    }

                    override fun visitModifierList(list: CjModifierList) {
                        append(renderedModifiers(list))
                    }

                    override fun visitElement(element: PsiElement) {
                        append("/* !${element::class.simpleName}! */")
                        super.visitElement(element)
                    }

                    private fun printBody(hasBody: Boolean) {
                        if (!hasBody) {
                            return
                        }
                        append(" { ")
                        append(DECOMPILED_CODE_COMMENT)
                        append(" }")
                    }

                    private fun renderCompiledInitializer() {
                        append(" = ")
                        append(COMPILED_DEFAULT_INITIALIZER)
                        append(" ")
                        append(DECOMPILED_CODE_COMMENT)
                    }

                    private fun printPropertyAccessorParameterList(accessor: CjPropertyAccessor) {
                        if (accessor.isGetter) {
                            append("()")
                            return
                        }

                        val setterParameterName =
                            accessor.parameter
                                ?.name
                                ?.takeIf(String::isNotBlank)
                                ?.let(::renderIdentifier)
                                ?: "value"
                        append("(")
                        append(setterParameterName)
                        append(")")
                    }

                    private fun renderedModifiers(
                        list: CjModifierList,
                        excludedModifiers: Set<CjKeywordToken> = emptySet(),
                    ): String =
                        ModifierMaskUtils.modifierKeywords
                            .filter { modifier -> modifier !in excludedModifiers && list.hasModifier(modifier) }
                            .map { modifier -> modifier.value }
                            .joinToString(" ")
                }

            val declarations = fileStub.getChildrenByType(FILE_DECLARATION_TYPES, CjDeclaration.ARRAY_FACTORY).asList()
            printCollectionIfNotEmpty(declarations, separator = "\n\n", postfix = "\n") {
                it.accept(visitor)
            }
        }.toString()
