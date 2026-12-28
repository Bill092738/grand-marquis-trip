package io.github.bill092738.tripcomputer.core

import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTest {
    private data class F(
        override val odometerMi: Double, override val gallons: Double, override val isFullTank: Boolean = true,
        override val totalCost: Double = 0.0, override val timestamp: Long = 0,
    ) : Fill

    @Test fun whatIsLeftInTheTank() {
        val full = F(1000.0, 9.0)
        assertNull(gallonsLeft(emptyList(), 0.0, 19.0, 18.0))
        assertNull(gallonsLeft(listOf(F(1000.0, 9.0, false)), 0.0, 19.0, 18.0))
        // However much went in, the tank is full.
        assertEquals(19.0, gallonsLeft(listOf(full), 0.0, 19.0, 18.0)!!, 1e-9)
        assertEquals(14.0, gallonsLeft(listOf(full), 90.0, 19.0, 18.0)!!, 1e-9)
        assertEquals(0.0, gallonsLeft(listOf(full), 900.0, 19.0, 18.0)!!, 1e-9)
        // 10 gallons burned, 5 put in, 1 burned.
        assertEquals(13.0, gallonsLeft(listOf(full, F(1180.0, 5.0, false)), 18.0, 19.0, 18.0)!!, 1e-9)
        // Never more than the tank holds, and never less than what was just put in.
        assertEquals(19.0, gallonsLeft(listOf(full, F(1018.0, 5.0, false)), 0.0, 19.0, 18.0)!!, 1e-9)
        assertEquals(5.0, gallonsLeft(listOf(full, F(1900.0, 5.0, false)), 0.0, 19.0, 18.0)!!, 1e-9)
    }

    @Test fun costNeedsEveryPriceOfATank() {
        assertNull(costPerMile(listOf(F(0.0, 10.0, true, 30.0))))
        // The first tank does not count; a partial one counts with the next full one.
        assertEquals(0.2, costPerMile(listOf(F(0.0, 10.0, true, 99.0), F(100.0, 5.0, false, 15.0), F(200.0, 8.0, true, 25.0)))!!, 1e-9)
        assertEquals(0.1, costPerMile(listOf(F(0.0, 10.0), F(200.0, 10.0), F(400.0, 10.0, true, 20.0)))!!, 1e-9)
        assertNull(costPerMile(listOf(F(0.0, 10.0), F(100.0, 5.0, false), F(200.0, 8.0, true, 25.0))))
    }

    @Test fun monthsGoByTheLocalCalendar() {
        val zone = ZoneId.of("America/New_York")
        fun at(s: String) = ZonedDateTime.of(LocalDateTime.parse(s), zone).toInstant().toEpochMilli()
        val list = months(listOf(
            F(1.0, 10.0, true, 30.0, at("2026-12-31T23:30")), F(2.0, 5.0, true, 0.0, at("2026-12-01T00:10")), F(3.0, 7.0, true, 21.0, at("2027-01-01T00:10")),
        ), zone)
        assertEquals(listOf(Month(YearMonth.of(2027, 1), 1, 7.0, 21.0, 0), Month(YearMonth.of(2026, 12), 2, 15.0, 30.0, 1)), list)
    }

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

    @Test fun whatATripCosts() {
        assertEquals(null, tripCost(50.0, null))
        assertEquals(8.5, tripCost(50.0, 0.17)!!, 1e-9)
        assertEquals("$0.00", dollars(tripCost(0.0, 0.17)!!))
        assertEquals("$13.31", dollars(13.312))
        assertEquals("$999.99", dollars(999.99))
        assertEquals("$1000", dollars(999.996))
        assertEquals("$1235", dollars(1234.56))
    }
}
