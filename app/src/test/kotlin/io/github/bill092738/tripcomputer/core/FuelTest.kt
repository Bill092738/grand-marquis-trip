package io.github.bill092738.tripcomputer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTest {
    private data class F(override val odometerMi: Double, override val gallons: Double, override val isFullTank: Boolean = true) : Fill

    @Test fun oneTankSaysNothing() {
        assertNull(averageMpg(emptyList()))
        assertNull(averageMpg(listOf(F(1000.0, 15.0))))
        assertNull(averageMpg(listOf(F(1000.0, 15.0), F(1100.0, 5.0, false))))
    }

    @Test fun theFirstTankIsNotCounted() {
        val fills = listOf(F(1000.0, 99.0), F(1180.0, 10.0), F(1420.0, 10.0))
        assertEquals(listOf(null, 18.0, 24.0), mpgOfEach(fills))
        assertEquals(21.0, averageMpg(fills)!!, 1e-9)
    }

    @Test fun partialFillsCountTowardsTheNextFullTank() {
        val fills = listOf(F(900.0, 3.0, false), F(1000.0, 15.0), F(1100.0, 4.0, false), F(1200.0, 6.0), F(1250.0, 7.0, false))
        assertEquals(listOf(null, null, null, 20.0, null), mpgOfEach(fills))
        assertEquals(20.0, averageMpg(fills)!!, 1e-9)
    }

    @Test fun theAverageIsWeightedByFuel() {
        // 10 mpg on 1 gallon and 20 mpg on 19 gallons is not 15.
        assertEquals(19.5, averageMpg(listOf(F(0.0, 1.0), F(10.0, 1.0), F(390.0, 19.0)))!!, 1e-9)
    }

    @Test fun aWrongOdometerGivesNothingRatherThanNonsense() {
        assertNull(averageMpg(listOf(F(1000.0, 10.0), F(900.0, 10.0))))
        assertEquals(listOf(null, null, 20.0), mpgOfEach(listOf(F(1000.0, 10.0), F(900.0, 10.0), F(1100.0, 10.0))))
    }

    @Test fun slipsAreNoticed() {
        val before = F(100_000.0, 15.0)
        fun of(f: F, cost: Double = 45.0) = doubts(listOf(before, f), 1, cost, 19.0)
        assertEquals(emptySet<Doubt>(), of(F(100_270.0, 15.0)))
        assertEquals(emptySet<Doubt>(), of(F(100_270.0, 15.0), 0.0))
        assertEquals(setOf(Doubt.ODOMETER), of(F(10_270.0, 15.0)))
        assertEquals(setOf(Doubt.GALLONS, Doubt.PRICE, Doubt.MPG), of(F(100_270.0, 150.0)))
        assertEquals(setOf(Doubt.PRICE), of(F(100_270.0, 15.0), 450.0))
        assertEquals(setOf(Doubt.MPG), of(F(102_700.0, 15.0)))
        // Added afterwards, between two others.
        assertEquals(setOf(Doubt.ODOMETER), doubts(listOf(before, F(100_900.0, 15.0), F(100_500.0, 15.0)), 1, 45.0, 19.0))
    }

    @Test fun keypad() {
        fun type(keys: String, whole: Int = 3, decimals: Int = 3) = keys.fold("") { t, k -> typed(t, k, whole, decimals) }
        assertEquals("12.345", type("12.3456"))
        assertEquals("0.5", type(".5"))
        assertEquals("7", type("007"))
        assertEquals("1.23", type("1.2.3"))
        assertEquals("123", type("1234"))
        assertEquals("123456", type("123456.7", 6, 0))
    }
}
