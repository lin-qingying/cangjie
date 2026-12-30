package org.cangnova.cangjie.documentation.builtin

import org.cangnova.cangjie.annotations.AnnotationDefaultValue
import org.cangnova.cangjie.annotations.AnnotationDescriptor
import org.cangnova.cangjie.annotations.AnnotationParameterKind
import org.cangnova.cangjie.annotations.AnnotationParameterSchema
import org.cangnova.cangjie.annotations.BuiltInAnnotationRegistry
import org.cangnova.cangjie.documentation.api.DocumentationBody
import org.cangnova.cangjie.documentation.api.DocumentationContent
import org.cangnova.cangjie.documentation.resolve.DocumentationMode
import org.cangnova.cangjie.psi.CjPsiBundle
import org.cangnova.cangjie.rendering.CangJieSemanticKind
import org.cangnova.cangjie.rendering.CangJieTextAnnotation

/**
 * 为没有源码声明符号的语言内置注解、包指令与系统注解提供独立、可本地化的快速文档。
 *
 * 严格以 [BuiltInAnnotationRegistry] 为唯一事实来源：凡注册表登记的内置注解均通过同一
 * 协议生成定义头（含参数契约）与本地化说明，禁止针对单个注解写特判。
 */
internal object BuiltInAnnotationDocumentation {
    private val MESSAGE_KEYS: Map<String, String> =
        mapOf(
            "CallingConv" to "quick.doc.builtin.annotation.calling.conv",
            "C" to "quick.doc.builtin.annotation.c",
            "JavaMirror" to "quick.doc.builtin.annotation.java.mirror",
            "JavaImpl" to "quick.doc.builtin.annotation.java.impl",
            "JavaHasDefault" to "quick.doc.builtin.annotation.java.has.default",
            "ObjCMirror" to "quick.doc.builtin.annotation.objc.mirror",
            "ObjCImpl" to "quick.doc.builtin.annotation.objc.impl",
            "ObjCInit" to "quick.doc.builtin.annotation.objc.init",
            "ObjCOptional" to "quick.doc.builtin.annotation.objc.optional",
            "ForeignName" to "quick.doc.builtin.annotation.foreign.name",
            "ForeignGetterName" to "quick.doc.builtin.annotation.foreign.getter.name",
            "ForeignSetterName" to "quick.doc.builtin.annotation.foreign.setter.name",
            "Attribute" to "quick.doc.builtin.annotation.attribute",
            "Intrinsic" to "quick.doc.builtin.annotation.intrinsic",
            "OverflowThrowing" to "quick.doc.builtin.annotation.overflow.throwing",
            "OverflowWrapping" to "quick.doc.builtin.annotation.overflow.wrapping",
            "OverflowSaturating" to "quick.doc.builtin.annotation.overflow.saturating",
            "When" to "quick.doc.builtin.annotation.when",
            "FastNative" to "quick.doc.builtin.annotation.fast.native",
            "ConstSafe" to "quick.doc.builtin.annotation.const.safe",
            "Annotation" to "quick.doc.builtin.annotation.annotation",
            "Deprecated" to "quick.doc.builtin.annotation.deprecated",
            "Frozen" to "quick.doc.builtin.annotation.frozen",
            "EnsurePreparedToMock" to "quick.doc.builtin.annotation.ensure.prepared.to.mock",
            "NonProduct" to "quick.doc.builtin.annotation.non.product",
            "APILevel" to "quick.doc.builtin.annotation.api.level",
            "Hide" to "quick.doc.builtin.annotation.hide",
            "IfAvailable" to "quick.doc.builtin.annotation.if.available",
        )

    init {
        val missing = BuiltInAnnotationRegistry.bySourceName.keys - MESSAGE_KEYS.keys
        check(missing.isEmpty()) {
            "Built-in annotations missing quick documentation message keys: $missing"
        }
    }

    /** 根据注解源码名称构造内置注解文档；非内置注解返回 `null`。 */
    fun content(
        sourceName: String?,
        mode: DocumentationMode,
    ): DocumentationContent? {
        if (sourceName.isNullOrBlank()) return null
        val descriptor = BuiltInAnnotationRegistry.bySourceName[sourceName] ?: return null
        val messageKey = MESSAGE_KEYS[descriptor.sourceName] ?: return null
        val (definition, annotations) = renderDefinition(descriptor)
        val body =
            when (mode) {
                DocumentationMode.FULL -> {
                    DocumentationBody(
                        sections = emptyList(),
                        description = CjPsiBundle.message(messageKey),
                    )
                }

                DocumentationMode.HINT -> {
                    null
                }
            }
        return DocumentationContent(
            definition = definition,
            body = body,
            container = null,
            definitionAnnotations = annotations,
        )
    }

    private fun renderDefinition(descriptor: AnnotationDescriptor): Pair<String, List<CangJieTextAnnotation>> {
        val annotations = mutableListOf<CangJieTextAnnotation>()
        val text =
            buildString {
                val headStart = length
                append('@').append(descriptor.sourceName)
                annotations += CangJieTextAnnotation(headStart, length, CangJieSemanticKind.CLASS)

                val parameters = descriptor.argumentSchema.parameters
                if (parameters.isNotEmpty()) {
                    append('[')
                    parameters.forEachIndexed { index, param ->
                        if (index > 0) append(", ")
                        appendParameter(param, annotations)
                    }
                    append(']')
                }
            }
        return text to annotations
    }

    private fun StringBuilder.appendParameter(
        param: AnnotationParameterSchema,
        annotations: MutableList<CangJieTextAnnotation>,
    ) {
        val nameStart = length
        append(param.name)
        annotations += CangJieTextAnnotation(nameStart, length, CangJieSemanticKind.PARAMETER)
        if (!param.acceptsPositional) append('!')
        append(": ")
        val typeText = param.kind.displayTypeName()
        val typeStart = length
        append(typeText)
        annotations += CangJieTextAnnotation(typeStart, length, CangJieSemanticKind.CLASS)
        param.defaultValue?.let { defaultValue ->
            append(" = ")
            append(defaultValue.displayLiteral())
        }
    }

    private fun AnnotationParameterKind.displayTypeName(): String =
        when (this) {
            AnnotationParameterKind.STRING -> "String"
            AnnotationParameterKind.BOOLEAN -> "Bool"
            AnnotationParameterKind.INTEGER -> "Int64"
            AnnotationParameterKind.EXPRESSION -> "Expr"
            AnnotationParameterKind.REFERENCE -> "Identifier"
            AnnotationParameterKind.TARGET_ARRAY -> "Array<AnnotationKind>"
        }

    private fun AnnotationDefaultValue.displayLiteral(): String =
        when (this) {
            is AnnotationDefaultValue.StringValue -> "\"$value\""
            is AnnotationDefaultValue.BooleanValue -> value.toString()
        }
}
