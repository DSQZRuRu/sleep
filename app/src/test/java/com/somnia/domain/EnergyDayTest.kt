package com.somnia.domain

import com.somnia.domain.sleep.EnergyDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyDayTest {
    private val day = EnergyDay.of(7 * 60, 23 * 60, 0)!!

    @Test fun peaksAndDipFallAtSensibleTimes() {
        assertTrue(day.morningPeak in 10 * 60..11 * 60 + 30)
        assertTrue(day.dip in 14 * 60..15 * 60)
        assertTrue(day.eveningPeak in 17 * 60 + 30..18 * 60 + 45)
        assertEquals(day.dip - 20, day.nap)
        fun l(m: Int) = day.level(day.elapsed(m)!!)
        assertTrue(l(day.morningPeak) > l(day.dip) && l(day.eveningPeak) > l(day.dip) && l(day.dip) > l(23 * 60))
    }

    @Test fun debtLowersTheCurveAndNightHasNoLevel() {
        val tired = EnergyDay.of(7 * 60, 23 * 60, 300)!!
        for (t in 0 until 960 step 30) assertTrue(tired.level(t) <= day.level(t) && tired.level(t) in 0f..1f)
        assertNull(day.elapsed(3 * 60))
    }

    @Test fun worksAcrossMidnightAndRefusesOddDays() {
        val late = EnergyDay.of(10 * 60, 2 * 60, 0)!!
        assertNotNull(late.elapsed(60))
        assertNull(EnergyDay.of(7 * 60, 12 * 60, 0))
    }
}
