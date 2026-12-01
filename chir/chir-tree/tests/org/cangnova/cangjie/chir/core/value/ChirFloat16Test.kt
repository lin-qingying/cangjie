package org.cangnova.cangjie.chir.core.value

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChirFloat16Test {
    @Test
    fun `every finite binary16 and infinity widens and narrows without change`() {
        for (bits in 0..0xffff) {
            val isNan = bits and 0x7c00 == 0x7c00 && bits and 0x03ff != 0
            if (isNan) continue
            val widened =
                java.lang.Float
                    .float16ToFloat(bits.toShort())
                    .toDouble()
            assertEquals(bits.toUShort(), ChirConstant.Float16.fromDouble(widened).rawBits, "bits=$bits")
        }
    }

    @Test
    fun `rounds direct binary64 ties to even at normal and subnormal boundaries`() {
        fun bits(value: Double) =
            ChirConstant.Float16
                .fromDouble(value)
                .rawBits
                .toInt()
        val midpoint = 1.0 + Math.scalb(1.0, -11)
        assertEquals(0x3c00, bits(midpoint))
        assertEquals(0x3c01, bits(Math.nextUp(midpoint)))
        assertEquals(0x3c02, bits(1.0 + 3.0 * Math.scalb(1.0, -11)))
        val subnormalMidpoint = Math.scalb(1.0, -25)
        assertEquals(0, bits(subnormalMidpoint))
        assertEquals(1, bits(Math.nextUp(subnormalMidpoint)))
        assertEquals(0x8000, bits(-subnormalMidpoint))
        assertEquals(0x0400, bits(Math.scalb(1.0, -14) - subnormalMidpoint))
        assertEquals(0x7bff, bits(65504.0))
        assertEquals(0x7c00, bits(65520.0))
        assertEquals(0x8000, bits(-0.0))
        assertEquals(0xfc00, bits(Double.NEGATIVE_INFINITY))
        assertEquals(0x7e12, bits(Double.fromBits(0x7ff8480000000000L)))
        assertEquals(0x7c01, bits(Double.fromBits(0x7ff0000000000001L)))
    }
}
