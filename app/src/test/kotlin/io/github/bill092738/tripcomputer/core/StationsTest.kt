package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StationsTest {
    private val day = 86_400_000L
    private val now = 1000 * day
    private data class F(override val gallons: Double, override val totalCost: Double, override val timestamp: Long) : Fill {
        override val odometerMi = 0.0
        override val isFullTank = true
    }

    private fun f(note: String, price: Double, daysAgo: Int, gallons: Double = 10.0) = note to F(gallons, price * gallons, now - daysAgo * day)

    @Test fun theCheapestFirstByTheLastPrice() {
        val list = stations(listOf(f("Sunoco", 2.0, 60), f("Costco", 3.05, 30), f("Mobil", 3.55, 12, 6.0), f("Sunoco", 3.25, 2)), now)
        assertEquals(listOf("Costco", "Sunoco", "Mobil"), list.map { it.name })
        assertEquals(3.25, list[1].price, 1e-9)
        assertEquals(2, list[1].visits)
        assertEquals(now - 2 * day, list[1].at)
    }

    @Test fun oneStationHoweverItIsTyped() {
        assertEquals(listOf(Station("SUNOCO  Main St", 3.0, now - day, 3)), stations(listOf(f(" sunoco main st", 3.3, 9), f("Sunoco Main  St ", 3.1, 5), f("SUNOCO  Main St", 3.0, 1)), now))
    }

    @Test fun whatCannotBeComparedIsLeftOut() {
        assertEquals(emptyList<Station>(), stations(listOf(f("", 3.0, 1), f("  ", 3.0, 1), f("Shell", 0.0, 1), f("Shell", 3.0, 1, 0.0), f("Shell", 3.0, 91)), now))
        assertEquals(1, stations(listOf(f("Shell", 3.0, 90)), now).size)
    }
}
