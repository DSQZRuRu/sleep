package com.somnia.domain

import com.somnia.domain.game.ChallengeCatalog
import com.somnia.domain.game.ChallengeKind
import com.somnia.domain.game.NightSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChallengeRotationTest {
    private val weeks = listOf(202653) + (202701..202752)

    @Test fun everyChallengeComesBackAndTriosVary() {
        val trios = weeks.map { w -> ChallengeCatalog.forWeek(w).map { it.id } }
        assertTrue(trios.all { it.toSet().size == 3 })
        assertEquals(ChallengeCatalog.all.map { it.id }.toSet(), trios.flatten().toSet())
        assertTrue("trios différents : ${trios.toSet().size}", trios.toSet().size >= 12)
        trios.zipWithNext { a, b -> assertNotEquals(a, b) }
    }

    @Test fun theWeekInProgressKeepsItsChallenges() =
        assertEquals(listOf("midnight5", "ontime5", "wake5"), ChallengeCatalog.forWeek(202652).map { it.id })

    @Test fun weekendChallengeOnlyCountsFridayAndSaturday() {
        val monday = LocalDate.of(2027, 1, 4).toEpochDay()
        val nights = (0L..6L).map {
            NightSummary(it, monday + it, 23 * 60, 7 * 60, 450, 0.9f, 85, 0.2f, false, 23 * 60, 7 * 60)
        }
        val c = ChallengeCatalog.all.first { it.kind == ChallengeKind.WEEKEND_ON_TIME }
        assertEquals(0, ChallengeCatalog.progress(c, nights.take(4)))
        assertEquals(2, ChallengeCatalog.progress(c, nights))
    }
}
