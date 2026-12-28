package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class RestWatchTest {
    private val watch = RestWatch()
    private var now = 0L

    /** Minutes, with a fix every second; when it spoke up, in minutes from the start. */
    private fun go(minutes: Int, driving: Boolean) = buildList { repeat(minutes * 60) { if (watch.on(driving, now)) add((now / 60_000).toInt()); now += 1000 } }

    @Test fun onceAfterTwoHours() {
        assertEquals(listOf(120), go(300, true))
    }

    @Test fun aRedLightIsNoBreak() {
        assertEquals(emptyList<Int>(), go(60, true) + go(5, false))
        assertEquals(listOf(120), go(90, true))
    }

    @Test fun aBreakStartsOver() {
        go(119, true)
        go(11, false)
        assertEquals(emptyList<Int>(), go(119, true))
        assertEquals(listOf(250), go(5, true))
    }

    @Test fun afterItWasToldAndABreakItCountsAnew() {
        assertEquals(listOf(120), go(150, true))
        go(15, false)
        assertEquals(listOf(285), go(121, true))
    }

    @Test fun aLongTimeWithoutAnyFixIsABreak() {
        go(100, true)
        now += 60 * 60_000L
        assertEquals(emptyList<Int>(), go(100, true))
    }
}
