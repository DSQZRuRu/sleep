package com.somnia.domain

import com.somnia.domain.sleep.EpochInput
import com.somnia.domain.sleep.NightInsights
import com.somnia.domain.sleep.Reliability
import com.somnia.domain.sleep.SleepStage
import com.somnia.domain.sleep.WakeCause
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightInsightsTest {
    private val a = SleepStage.AWAKE
    private val l = SleepStage.LIGHT
    private fun night(vararg runs: Pair<SleepStage, Int>) = runs.flatMap { (s, n) -> List(n) { s } }
    private fun epochs(stages: List<SleepStage>, edit: (Int, EpochInput) -> EpochInput = { _, e -> e }) =
        stages.mapIndexed { i, s -> edit(i, EpochInput(i * 60_000L, if (s == a) 25f else 0f)) }

    @Test fun causes() {
        val st = night(a to 10, l to 60, a to 4, l to 60, a to 3, l to 60, a to 5, l to 10, a to 8)
        val found = NightInsights.awakenings(epochs(st) { i, e ->
            when (i) { 71 -> e.copy(phoneUsed = true); 133 -> e.copy(loudEvents = 2); else -> e }
        }, st)
        assertEquals(listOf(WakeCause.PHONE, WakeCause.NOISE, WakeCause.MOVEMENT), found.map { it.cause })
        assertEquals(listOf(4, 3, 5), found.map { it.minutes })
        assertEquals(70 * 60_000L, found.first().start)
    }

    @Test fun noAwakeningsWhenNeverAsleep() {
        assertTrue(NightInsights.awakenings(epochs(night(a to 30)), night(a to 30)).isEmpty())
        assertTrue(NightInsights.awakenings(emptyList(), emptyList()).isEmpty())
    }

    @Test fun longestStretch() {
        assertEquals(90, NightInsights.longestStretch(night(a to 5, l to 90, a to 3, l to 40)))
        assertEquals(51, NightInsights.longestStretch(night(l to 20, a to 1, l to 30)))
        assertEquals(0, NightInsights.longestStretch(night(a to 5)))
    }

    @Test fun reliability() {
        val moving = List(400) { EpochInput(it * 60_000L, if (it % 20 == 0) 10f else 0f) }
        assertEquals(Reliability.GOOD, NightInsights.reliability(moving, 405))
        assertEquals(Reliability.PARTIAL, NightInsights.reliability(moving, 480))
        assertEquals(Reliability.POOR, NightInsights.reliability(moving, 900))
        assertEquals(Reliability.POOR, NightInsights.reliability(List(400) { EpochInput(it * 60_000L, 0f) }, 400))
    }

    @Test fun handlingThePhoneDoesNotProveItIsOnTheBed() {
        // Table de nuit : 12 minutes d'usage, secousses avant, pendant et après, puis plus rien.
        val night = List(400) { EpochInput(it * 60_000L, if (it in 0..11 || it == 12 || it in 199..202) 30f else 0f, phoneUsed = it in 0..11 || it in 200..201) }
        assertEquals(Reliability.POOR, NightInsights.reliability(night, 400))
    }

    @Test fun retimeTrimsAndExtends() {
        val st = night(a to 10, l to 100)
        val m = 60_000L
        assertEquals(st, NightInsights.retime(0, st, 0, 110 * m, 15))
        assertEquals(night(l to 80), NightInsights.retime(0, st, 20 * m, 100 * m, 15))
        assertEquals(night(a to 15, l to 15, a to 10, l to 130), NightInsights.retime(0, st, -30 * m, 140 * m, 15))
        assertEquals(night(a to 5, a to 10, l to 100), NightInsights.retime(0, st, -5 * m, 110 * m, 15))
        assertTrue(NightInsights.retime(0, st, 10 * m, 5 * m, 15).isEmpty())
    }

    @Test fun wakeSummaryRanksCauses() {
        val st = night(a to 10, l to 60, a to 6, l to 60, a to 3, l to 60)
        val n = epochs(st) { i, e -> if (i == 72) e.copy(phoneUsed = true) else e } to st
        assertEquals(null, com.somnia.domain.sleep.WakeSummary.of(listOf(n, n)))
        val w = com.somnia.domain.sleep.WakeSummary.of(listOf(n, n, n, emptyList<EpochInput>() to emptyList()))!!
        assertEquals(3, w.nights)
        assertEquals(listOf(WakeCause.PHONE to 6f, WakeCause.MOVEMENT to 3f), w.minutesPerNight)
        assertEquals(2f, w.awakeningsPerNight)
        assertEquals(60, w.longestStretchMin)
    }
}
