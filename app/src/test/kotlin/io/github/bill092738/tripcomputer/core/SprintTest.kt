package io.github.bill092738.tripcomputer.core

import io.github.bill092738.tripcomputer.core.Sprint.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SprintTest {
    private val sprint = Sprint(60.0)

    /** Standing for [stand] s, then [perSecond] mph more each second; the clock of the GPS is [offset] ms off. */
    private fun start(perSecond: Double, offset: Long = 0, from: Long = 0, stand: Int = 3): State {
        var s = sprint.state
        for (i in 0..40) {
            val t = from + i * 1000L + offset
            s = sprint.on(maxOf(0.0, (t - from - stand * 1000) / 1000.0 * perSecond), t)
            if (s is State.Done) break
        }
        return s
    }

    @Test fun aSteadyStartIsTimedBetweenTheFixes() {
        for (offset in listOf(0L, 130L, 500L, 870L)) {
            val s = Sprint(60.0).let { sp -> (0..40).map { i -> val t = i * 1000L + offset; sp.on(maxOf(0.0, (t - 3000) / 1000.0 * 7), t) }.first { it is State.Done } }
            assertEquals("$offset", 60_000 / 7.0, (s as State.Done).ms.toDouble(), 150.0)
        }
    }

    @Test fun theCarHasToStandFirst() {
        assertEquals(State.Stop, sprint.on(30.0, 0))
        assertEquals(State.Stop, sprint.on(70.0, 1000))
        assertEquals(State.Ready, sprint.on(0.0, 2000))
        assertTrue(sprint.on(5.0, 3000) is State.Running)
    }

    @Test fun trafficEndsIt() {
        for ((i, v) in listOf(0.0, 8.0, 16.0, 24.0, 18.0).withIndex()) sprint.on(v, i * 1000L)
        assertEquals(State.Stop, sprint.state)
    }

    @Test fun aHoleEndsIt() {
        sprint.on(0.0, 0); sprint.on(8.0, 1000)
        assertEquals(State.Stop, sprint.on(null, 2000))
        sprint.on(0.0, 3000); sprint.on(8.0, 4000)
        assertEquals(State.Stop, sprint.on(50.0, 9000))
    }

    @Test fun theResultStaysUntilTheNextStart() {
        val done = start(10.0)
        assertEquals(done, sprint.on(75.0, 60_000).let { sprint.state })
        assertEquals(done, sprint.on(0.0, 61_000))
        assertTrue(sprint.on(9.0, 62_000) is State.Running)
    }

    @Test fun cruisingOffSlowlyIsNoSprint() {
        sprint.on(0.0, 0)
        for (i in 1..70) sprint.on(minOf(i * 0.8, 50.0), i * 1000L)
        assertEquals(State.Stop, sprint.state)
    }
}
