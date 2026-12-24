package com.somnia.domain

import com.somnia.domain.game.NightSummary
import com.somnia.domain.game.WeeklyRecapCalculator
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyRecapTest {
    private fun week(n: Int, sleep: Int, bed: (Int) -> Int = { 1380 }) = List(n) {
        NightSummary(it.toLong(), 20_000L + it, bed(it), 420, sleep, 0.9f, 80, 0.2f, false, 1380, 420)
    }
    private fun goal(nights: List<NightSummary>) = WeeklyRecapCalculator.compute(1, nights, 0).goal

    @Test fun oneGoalTheMostUseful() {
        assertTrue("5 nuits" in goal(week(2, 460)))
        assertTrue("plus tôt" in goal(week(6, 380)))
        assertTrue("même heure" in goal(week(6, 460) { if (it % 2 == 0) 1290 else 60 }))
        assertTrue("ce rythme" in goal(week(6, 460)))
    }
}
