package com.somnia.domain

import com.somnia.domain.sleep.EpochGaps
import com.somnia.domain.sleep.SleepStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EpochGapsTest {
    private val min = 60_000L
    private val asleep = List(60) { SleepStage.LIGHT }

    @Test fun continuousNightIsUntouched() {
        val ts = List(60) { it * min + (it % 7) * 900L } // légère dérive de l'horloge
        val r = EpochGaps.fill(ts, asleep, ts.last() + min)
        assertEquals((0 until 60).toList(), r.map { it.index })
    }

    @Test fun interruptionDuringSleepKeepsItsMinutes() {
        val ts = List(60) { (if (it < 30) it else it + 90) * min }
        val r = EpochGaps.fill(ts, asleep, ts.last() + min)
        assertEquals(150, r.size)
        assertEquals(90, r.count { it.index == null })
        assertTrue(r.zipWithNext { a, b -> b.timestamp - a.timestamp }.all { it == min })
        assertTrue(r.all { it.stage == SleepStage.LIGHT })
    }

    @Test fun trackingLostUntilTheAlarm() {
        val ts = List(60) { it * min }
        assertEquals(180, EpochGaps.fill(ts, asleep, 180 * min).size)
        // Plus de quatre heures sans rien : on n'invente pas.
        assertEquals(60, EpochGaps.fill(ts, asleep, 400 * min).size)
    }

    @Test fun interruptionWhileAwakeStaysAwake() {
        val ts = List(60) { (if (it < 30) it else it + 20) * min }
        val r = EpochGaps.fill(ts, List(60) { SleepStage.AWAKE }, ts.last() + min)
        assertTrue(r.filter { it.index == null }.let { l -> l.size == 20 && l.all { it.stage == SleepStage.AWAKE } })
    }
}
