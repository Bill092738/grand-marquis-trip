package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SiteTest {
    /** Reads the code as a phone would, short of correcting errors: version 3-L has all its data in one piece. */
    @Test fun theCodeSaysTheAddress() {
        val n = 29
        assertEquals(n, SITE_QR.size)
        fun dark(r: Int, c: Int) = SITE_QR[r][c] == '#'
        val mask = (2..4).fold(0) { m, c -> m * 2 + if (dark(8, c)) 1 else 0 } xor 0b101
        fun flipped(r: Int, c: Int) = when (mask) {
            0 -> (r + c) % 2; 1 -> r % 2; 2 -> c % 3; 3 -> (r + c) % 3
            4 -> (r / 2 + c / 3) % 2; 5 -> r * c % 2 + r * c % 3; 6 -> (r * c % 2 + r * c % 3) % 2; else -> ((r + c) % 2 + r * c % 3) % 2
        } == 0
        fun fixed(r: Int, c: Int) = r < 9 && c < 9 || r < 9 && c >= n - 8 || r >= n - 8 && c < 9 || r == 6 || c == 6 || r in 20..24 && c in 20..24
        val bits = mutableListOf<Int>()
        var up = true
        for (right in listOf(28, 26, 24, 22, 20, 18, 16, 14, 12, 10, 8, 5, 3, 1)) {
            for (r in if (up) n - 1 downTo 0 else 0 until n) for (c in listOf(right, right - 1)) {
                if (!fixed(r, c)) bits += if (dark(r, c) != flipped(r, c)) 1 else 0
            }
            up = !up
        }
        fun number(from: Int, count: Int) = bits.subList(from, from + count).fold(0) { v, b -> v * 2 + b }
        assertEquals("bytes", 4, number(0, 4))
        assertEquals(SITE, String(ByteArray(number(4, 8)) { number(12 + it * 8, 8).toByte() }))
    }
}
