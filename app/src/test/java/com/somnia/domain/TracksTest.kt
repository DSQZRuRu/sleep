package com.somnia.domain

import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.game.NightSummary
import com.somnia.domain.game.Rarity
import com.somnia.domain.game.Tracks
import com.somnia.domain.sleep.SleepType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TracksTest {
    private fun night(sleep: Int = 450, deep: Float = 0.2f, bed: Int = 23 * 60, restless: Boolean = false) = NightSummary(
        1, 20_000, bed, 7 * 60, sleep, 0.9f, 80, deep, restless, 23 * 60, 7 * 60)

    @Test fun threeTracksOnePerSleepTypeStableAllDay() {
        val a = Tracks.forEvening(20_000, emptySet())
        assertEquals(SleepType.entries.toList(), a.map { it.creature.type })
        assertEquals(a, Tracks.forEvening(20_000, emptySet()))
        assertTrue((20_000L..20_030L).map { d -> Tracks.forEvening(d, emptySet()).map { it.creature.id } }.distinct().size > 10)
    }

    @Test fun unknownSpeciesComeFirst() {
        for (d in 20_000L..20_060L) {
            val first = Tracks.forEvening(d, emptySet())
            val next = Tracks.forEvening(d, setOf(first[0].creature.id))
            val mates = DreamCreatureCatalog.ofType(first[0].creature.type).count { it.rarity == first[0].creature.rarity }
            if (mates > 1) assertTrue(next[0].creature.id != first[0].creature.id)
            assertEquals(first.drop(1), next.drop(1))
        }
    }

    @Test fun rareTracksStayRare() {
        val r = (0L until 3_000L).flatMap { d -> Tracks.forEvening(d, emptySet()).map { it.creature.rarity } }
        assertTrue(r.count { it == Rarity.COMMON } > r.size / 2)
        assertTrue(r.count { it == Rarity.LEGENDARY } < r.size * 4 / 100)
    }

    @Test fun conditionsRewardGoodHabits() {
        assertTrue(Tracks.met(SleepType.LIGHT, night()))
        assertFalse(Tracks.met(SleepType.LIGHT, night(sleep = 330)))
        assertFalse(Tracks.met(SleepType.DEEP, night(deep = 0.1f)))
        assertTrue(Tracks.met(SleepType.RESTLESS, night()))
        assertFalse(Tracks.met(SleepType.RESTLESS, night(bed = 2 * 60)))
        SleepType.entries.forEach { assertFalse(Tracks.met(it, night(sleep = 120))) }
    }

    @Test fun followedCreatureReplacesAnOrdinaryVisitor() {
        val deep = DreamCreatureCatalog.ofType(SleepType.DEEP)
        val followed = deep.first { it.rarity == Rarity.RARE }
        val common = deep.first { it.rarity == Rarity.COMMON }
        val epic = deep.first { it.rarity == Rarity.EPIC }
        assertEquals(listOf(epic, followed), Tracks.apply(listOf(epic, common), followed, night()))
        assertEquals(listOf(epic, followed), Tracks.apply(listOf(epic), followed, night()))
        assertEquals(listOf(common), Tracks.apply(listOf(common), followed, night(deep = 0.05f)))
        assertEquals(listOf(followed), Tracks.apply(listOf(followed), followed, night()))
        assertEquals(listOf(common), Tracks.apply(listOf(common), null, night()))
    }

    @Test fun homeGamesOpenOneByOne() {
        val U = com.somnia.domain.game.Unlock
        assertTrue(U.open(0).isEmpty())
        assertEquals(1, U.open(2).size)
        assertEquals(com.somnia.domain.game.Unlock.TEA, U.justOpened(3))
        assertEquals(null, U.justOpened(4))
    }
}
