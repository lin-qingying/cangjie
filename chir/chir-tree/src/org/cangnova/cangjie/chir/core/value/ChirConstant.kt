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
        is ChirConstant.Integer -> value.toString()
        is ChirConstant.Float32 -> Float.fromBits(rawBits).toString()
        is ChirConstant.Float64 -> Double.fromBits(rawBits).toString()
        is ChirConstant.Bool -> value.toString()
        is ChirConstant.Rune -> codePoint.toString()
        is ChirConstant.Text -> value
        ChirConstant.Null -> "null"
        ChirConstant.Zero -> "zeroinitializer"
        is ChirConstant.LegacyText -> text
        is ChirConstant.Aggregate, is ChirConstant.SymbolAddress -> error("typed aggregate or symbol requires structured constant lowering")
    }
