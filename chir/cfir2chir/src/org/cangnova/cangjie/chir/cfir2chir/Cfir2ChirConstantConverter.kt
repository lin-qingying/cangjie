package org.cangnova.cangjie.chir.cfir2chir

import org.cangnova.cangjie.cfir.CfirElement
import org.cangnova.cangjie.cfir.expressions.CfirConstantValue
import org.cangnova.cangjie.cfir.expressions.CfirLiteralExpression
import org.cangnova.cangjie.cfir.expressions.CfirLiteralKind
import org.cangnova.cangjie.cfir.resolve.constants.CfirFloatConstantEvalUtils
import org.cangnova.cangjie.cfir.resolve.constants.CfirIntConstantEvalUtils
import org.cangnova.cangjie.chir.core.type.ChirPrimitiveType
import org.cangnova.cangjie.chir.core.type.ChirResolvedTypeRef
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import org.cangnova.cangjie.chir.core.value.ChirConstant
import org.cangnova.cangjie.chir.core.value.ChirTypedConstant
import org.cangnova.cangjie.source.text
import java.math.BigInteger

/** Materialize semantic constants exactly once at the CFIR-to-CHIR boundary. */
internal class Cfir2ChirConstantConverter(
    private val types: Cfir2ChirTypeMapper,
) {
    fun literal(expression: CfirLiteralExpression): ChirTypedConstant? {
        if (expression.kind == CfirLiteralKind.UNIT) return null
        val type =
            expression.coneTypeOrNull?.let(types::mapConeTypeRef)
                ?: fail("literal requires resolved Cone type", expression)
        val value =
            if (expression.kind == CfirLiteralKind.STRING) {
                expression.decodedStringLiteralValueOrNull() ?: fail("invalid string literal", expression)
            } else {
                expression.value
            }
        return ChirTypedConstant(type, primitive(expression.kind, value, type, expression))
    }

    fun evaluated(
        value: CfirConstantValue,
        source: CfirElement,
        depth: Int = 0,
    ): ChirTypedConstant? {
        if (depth > 64) fail("constant nesting exceeds limit", source)
        val type = types.mapConeTypeRef(value.type)
        val constant =
            when (value) {
                is CfirConstantValue.Primitive -> {
                    if (value.kind == CfirLiteralKind.UNIT) return null
                    primitive(value.kind, value.value, type, source)
                }

                is CfirConstantValue.Tuple -> {
                    ChirConstant.Aggregate(
                        value.elements.map {
                            evaluated(it, source, depth + 1) ?: fail("Unit tuple constant requires a dedicated representation", source)
                        },
                    )
                }

                is CfirConstantValue.VArray -> {
                    ChirConstant.Aggregate(
                        value.elements.map {
                            evaluated(it, source, depth + 1) ?: fail("Unit VArray element requires a dedicated representation", source)
                        },
                    )
                }

                is CfirConstantValue.ArrayValue -> {
                    fail("managed array constant requires object identity semantics", source)
                }

                is CfirConstantValue.ObjectValue -> {
                    fail("object constant requires identity-preserving CHIR model", source)
                }

                is CfirConstantValue.EnumValue -> {
                    fail("enum constant requires constructor-aware CHIR model", source)
                }
            }
        return ChirTypedConstant(type, constant)
    }

    private fun primitive(
        kind: CfirLiteralKind,
        value: Any?,
        type: ChirTypeRef,
        source: CfirElement,
    ): ChirConstant {
        val resolved = (type as? ChirResolvedTypeRef)?.type
        return when (kind) {
            CfirLiteralKind.INT, CfirLiteralKind.BYTE -> {
                val integer =
                    (value as? BigInteger) ?: CfirIntConstantEvalUtils.parseIntLiteralValue(value)?.value
                        ?: fail("invalid integer literal", source)
                integerConstant(integer, resolved as? ChirPrimitiveType, source)
            }

            CfirLiteralKind.FLOAT -> {
                val number =
                    when (value) {
                        is Double -> value
                        is Float -> value.toDouble()
                        is String -> CfirFloatConstantEvalUtils.parseFloatLiteral(value)
                        else -> null
                    } ?: fail("invalid floating literal", source)
                when (resolved) {
                    ChirPrimitiveType.FLOAT32 -> {
                        ChirConstant.Float32(
                            if (value is Float) value.toRawBits() else number.toFloat().toRawBits(),
                        )
                    }

                    ChirPrimitiveType.FLOAT64 -> {
                        ChirConstant.Float64(number.toRawBits())
                    }

                    ChirPrimitiveType.FLOAT16 -> {
                        ChirConstant.Float16.fromDouble(number)
                    }

                    else -> {
                        fail("floating literal type mismatch", source)
                    }
                }
            }

            CfirLiteralKind.BOOLEAN -> {
                if (resolved != ChirPrimitiveType.BOOL || value !is Boolean) fail("invalid boolean literal", source)
                ChirConstant.Bool(value)
            }

            CfirLiteralKind.RUNE -> {
                if (resolved != ChirPrimitiveType.RUNE) fail("rune literal type mismatch", source)
                val codePoint =
                    when (value) {
                        is Char -> {
                            value.code
                        }

                        is Int -> {
                            value
                        }

                        is Long -> {
                            value.takeIf { it in 0..0x10ffff }?.toInt()
                        }

                        is String -> {
                            val text = value.removePrefix("r")
                            if (text.length < 2 || text.first() != '\'' || text.last() != '\'') fail("invalid rune source literal", source)
                            val decoded =
                                decodeCfirEscapedLiteral(text.substring(1, text.lastIndex))
                                    ?: fail("invalid rune escape", source)
                            singleCodePoint(decoded, source)
                        }

                        else -> {
                            null
                        }
                    } ?: fail("invalid rune literal", source)
                rune(codePoint, source)
            }

            CfirLiteralKind.STRING, CfirLiteralKind.JSTRING -> {
                val text = value as? String ?: fail("invalid text literal", source)
                when (resolved) {
                    ChirPrimitiveType.RUNE -> rune(singleCodePoint(text, source), source)
                    ChirPrimitiveType.UINT8 -> integerConstant(BigInteger.valueOf(singleCodePoint(text, source).toLong()), ChirPrimitiveType.UINT8, source)
                    else -> ChirConstant.Text(text)
                }
            }

            CfirLiteralKind.UNIT -> {
                fail("Unit must not materialize a value", source)
            }
        }
    }

    private fun integerConstant(
        value: BigInteger,
        type: ChirPrimitiveType?,
        source: CfirElement,
    ): ChirConstant.Integer {
        val (width, signed) =
            when (type) {
                ChirPrimitiveType.INT8 -> 8 to true
                ChirPrimitiveType.INT16 -> 16 to true
                ChirPrimitiveType.INT32 -> 32 to true
                ChirPrimitiveType.INT64, ChirPrimitiveType.INT_NATIVE -> 64 to true
                ChirPrimitiveType.UINT8 -> 8 to false
                ChirPrimitiveType.UINT16 -> 16 to false
                ChirPrimitiveType.UINT32 -> 32 to false
                ChirPrimitiveType.UINT64, ChirPrimitiveType.UINT_NATIVE -> 64 to false
                else -> fail("integer literal type mismatch", source)
            }
        if ((signed && value.bitLength() >= width) || (!signed && (value.signum() < 0 || value.bitLength() > width))) {
            fail("integer literal out of range for $type", source)
        }
        return ChirConstant.Integer(value)
    }

    private fun singleCodePoint(
        text: String,
        source: CfirElement,
    ): Int {
        if (text.codePointCount(0, text.length) != 1) fail("expected one Unicode scalar", source)
        return text.codePointAt(0)
    }

    private fun rune(
        codePoint: Int,
        source: CfirElement,
    ): ChirConstant.Rune {
        if (codePoint !in 0..0x10ffff || codePoint in 0xd800..0xdfff) fail("invalid Unicode scalar", source)
        return ChirConstant.Rune(codePoint)
    }

    private fun fail(
        message: String,
        source: CfirElement,
    ): Nothing = throw Cfir2ChirConversionException(message, source)
}

/** Decode source literal payloads locally; CFIR remains an immutable input model. */
private fun CfirLiteralExpression.decodedStringLiteralValueOrNull(): String? {
    val literal = value as? String ?: return null
    val sourceText =
        source
            ?.text
            ?.toString()
            ?.trimStart()
            .orEmpty()
    val tripleQuoted = sourceText.startsWith("\"\"\"") || sourceText.startsWith("'''")
    val hashQuoted = sourceText.startsWith("#")
    if (hashQuoted) return literal
    if (tripleQuoted) {
        return when {
            literal.startsWith("\r\n") -> literal.substring(2)
            literal.startsWith('\n') || literal.startsWith('\r') -> literal.substring(1)
            else -> literal
        }
    }
    return decodeCfirEscapedLiteral(literal)
}

private fun decodeCfirEscapedLiteral(value: String): String? {
    if ('\\' !in value) return value
    val result = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        val character = value[index++]
        if (character != '\\') {
            result.append(character)
            continue
        }
        if (index >= value.length) return null
        when (val escaped = value[index++]) {
            'b' -> {
                result.append('\b')
            }

            'f' -> {
                result.append('\u000C')
            }

            'n' -> {
                result.append('\n')
            }

            'r' -> {
                result.append('\r')
            }

            't' -> {
                result.append('\t')
            }

            '0' -> {
                result.append('\u0000')
            }

            'u' -> {
                if (index >= value.length || value[index] != '{') {
                    result.append('u')
                    continue
                }
                val closingBrace = value.indexOf('}', startIndex = index + 1)
                if (closingBrace < 0) return null
                val codePoint = value.substring(index + 1, closingBrace).toIntOrNull(16) ?: return null
                if (!Character.isValidCodePoint(codePoint) || codePoint in 0xd800..0xdfff) return null
                result.appendCodePoint(codePoint)
                index = closingBrace + 1
            }

            else -> {
                result.append(escaped)
            }
        }
    }
    return result.toString()
}
