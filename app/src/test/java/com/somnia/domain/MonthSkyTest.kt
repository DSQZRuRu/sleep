package com.somnia.domain

import com.somnia.domain.game.MonthSky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class MonthSkyTest {
    /** Quel que soit le mois, aucune étoile n'en cache une autre et tout reste dans le cadre. */
    @Test fun starsNeverOverlap() {
        assertEquals(12, MonthSky.figures.size)
        for (f in MonthSky.figures) for (days in 28..31) {
            val s = f.stars(days)
            assertEquals(days, s.size)
            assertTrue(f.name, s.all { it.first in 2f..98f && it.second in 2f..68f })
            for (i in s.indices) for (k in 0 until i) {
                val d = hypot(s[i].first - s[k].first, s[i].second - s[k].second)
                assertTrue("${f.name} $days : étoiles ${k + 1} et ${i + 1} à $d", d >= 2.2f)
            }
        }
    }

    @Test fun longestLineAndCompletion() {
        val sky = MonthSky.Sky(2026, 12, 31, listOf(1, 2, 3, 5, 6).associateWith { 80 })
        assertEquals(3, sky.longest)
        assertTrue(!sky.complete)
        assertTrue(MonthSky.Sky(2026, 2, 28, (1..28).associateWith { 50 }).complete)
    }
}
