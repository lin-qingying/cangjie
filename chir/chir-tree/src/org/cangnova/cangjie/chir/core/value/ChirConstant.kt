package org.cangnova.cangjie.chir.core.value

import org.cangnova.cangjie.chir.core.identity.ChirSemanticId
import org.cangnova.cangjie.chir.core.type.ChirTypeRef
import java.math.BigInteger

/**
 * Backend-neutral constant payload. Type information is carried by the owning value
 * or by [ChirTypedConstant] for children and declaration initializers.
 *
 * Floating values preserve IEEE bits (including signed zero and NaN payloads).
 * Symbol references use declaration identity rather than an emitted backend name.
 */
sealed interface ChirConstant {
    data class Integer(
        val value: BigInteger,
    ) : ChirConstant

    /** IEEE 754 binary16. No decimal or wider floating payload is retained. */
    data class Float16(
        val rawBits: UShort,
    ) : ChirConstant {
        companion object {
            /** Round directly from binary64 to binary16, ties to even (no double rounding via Float32). */
            fun fromDouble(value: Double): Float16 {
                val bits = value.toRawBits().toULong()
                val sign = ((bits shr 48) and 0x8000uL).toInt()
                val exp = ((bits shr 52) and 0x7ffuL).toInt()
                val mantissa = bits and 0x000f_ffff_ffff_ffffuL

                fun result(magnitude: Int) = Float16((sign or magnitude).toUShort())
                if (exp == 0x7ff) {
                    if (mantissa == 0uL) return result(0x7c00)
                    // Preserve high payload bits; a NaN must never become infinity.
                    return result(0x7c00 or (mantissa shr 42).toInt().coerceAtLeast(1))
                }
                if (exp == 0) return result(0)
                var halfExp = exp - 1023 + 15
                if (halfExp >= 31) return result(0x7c00)
                if (halfExp < -10) return result(0)

                fun rounded(
                    n: ULong,
                    shift: Int,
                ): Int {
                    val whole = n shr shift
                    val remainder = n and ((1uL shl shift) - 1uL)
                    val midpoint = 1uL shl (shift - 1)
                    return (whole + if (remainder > midpoint || (remainder == midpoint && whole and 1uL != 0uL)) 1uL else 0uL).toInt()
                }
                if (halfExp <= 0) return result(rounded(mantissa or (1uL shl 52), 43 - halfExp))
                var fraction = rounded(mantissa, 42)
                if (fraction == 0x400) {
                    fraction = 0
                    halfExp++
                }
                return result(if (halfExp >= 31) 0x7c00 else (halfExp shl 10) or fraction)
            }
        }
    }

    data class Float32(
        val rawBits: Int,
    ) : ChirConstant

    data class Float64(
        val rawBits: Long,
    ) : ChirConstant

    data class Bool(
        val value: Boolean,
    ) : ChirConstant

    data class Rune(
        val codePoint: Int,
    ) : ChirConstant {
        init {
            require(codePoint in 0..0x10ffff && codePoint !in 0xd800..0xdfff)
        }
    }

    data class Text(
        val value: String,
    ) : ChirConstant

    data object Null : ChirConstant

    data object Zero : ChirConstant

    data class Aggregate(
        val elements: List<ChirTypedConstant>,
    ) : ChirConstant

    data class SymbolAddress(
        val target: ChirSemanticId,
        val kind: ChirConstantSymbolKind,
    ) : ChirConstant

    /** Migration-only payload. New producers must construct typed constants instead. */
    data class LegacyText(
        val text: String,
    ) : ChirConstant
}

enum class ChirConstantSymbolKind { FUNCTION, GLOBAL }

data class ChirTypedConstant(
    val type: ChirTypeRef,
    val constant: ChirConstant,
)

/**
 * Compatibility projection for scalar-only legacy consumers. Deliberately refuses
 * aggregate/symbol payloads instead of inventing backend-specific literal syntax.
 */
fun ChirConstant.legacyLiteral(): String =
    when (this) {
        is ChirConstant.Integer -> {
            value.toString()
        }

        is ChirConstant.Float16 -> {
            java.lang.Float
                .float16ToFloat(rawBits.toShort())
                .toString()
        }

        is ChirConstant.Float32 -> {
            Float.fromBits(rawBits).toString()
        }

        is ChirConstant.Float64 -> {
            Double.fromBits(rawBits).toString()
        }

        is ChirConstant.Bool -> {
            value.toString()
        }

        is ChirConstant.Rune -> {
            codePoint.toString()
        }

        is ChirConstant.Text -> {
            value
        }

        ChirConstant.Null -> {
            "null"
        }

        ChirConstant.Zero -> {
            "zeroinitializer"
        }

        is ChirConstant.LegacyText -> {
            text
        }

        is ChirConstant.Aggregate, is ChirConstant.SymbolAddress -> {
            error("typed aggregate or symbol requires structured constant lowering")
        }
    }
