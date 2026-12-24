package com.somnia.domain

import com.somnia.domain.sleep.SampleGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SampleGateTest {
    private val ms = 1_000_000L

    /** Quelle que soit la cadence livrée, on garde environ 5 mesures par seconde. */
    @Test fun anyRateGivesTheSameCount() {
        for (period in listOf(5, 20, 66, 100, 180, 200, 205)) {
            val rnd = Random(period)
            val gate = SampleGate(200 * ms)
            var t = 0L
            var kept = 0
            while (t < 60_000 * ms) {
                if (gate.accept(t)) kept++
                t += period * ms + rnd.nextLong(-period * ms / 20, period * ms / 20 + 1)
            }
            assertTrue("période $period ms : $kept", kept in 285..315)
        }
    }

    @Test fun resumesAfterAGapOrAClockReset() {
        val gate = SampleGate(200 * ms)
        assertTrue(gate.accept(10_000 * ms))
        assertTrue(gate.accept(70_000 * ms))
        // Pas de rattrapage en rafale après la coupure.
        assertEquals(5, (1..50).count { gate.accept(70_000 * ms + it * 20 * ms) })
        assertTrue(gate.accept(5 * ms))
    }
}
