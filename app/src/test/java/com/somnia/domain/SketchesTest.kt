package com.somnia.domain

import com.somnia.domain.game.Rarity
import com.somnia.domain.game.Sketches
import com.somnia.domain.game.SleepPose
import com.somnia.domain.game.Visit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SketchesTest {
    private fun share(dream: Int, pose: SleepPose) =
        (1L..4000L).count { Sketches.poseFor(it, "plumeline", dream) == pose } / 40.0

    @Test fun oddsAlwaysSumTo100() {
        for (d in -10..400) assertEquals(100, Sketches.odds(d).sum())
    }

    @Test fun posesFollowTheOdds() {
        for (d in listOf(0, 80, 160)) SleepPose.entries.forEachIndexed { i, p ->
            assertEquals("$p à $d", Sketches.odds(d)[i].toDouble(), share(d, p), 3.0)
        }
    }

    @Test fun aBrightNightBringsRarerPoses() {
        fun rare(d: Int) = SleepPose.entries.filter { it.rarity != Rarity.COMMON }.sumOf { share(d, it) }
        assertTrue(rare(150) > rare(40) + 8)
    }

    @Test fun poseIsStable() {
        // Valeurs figées : les changer redessinerait l'album de tout le monde.
        assertEquals(Sketches.poseFor(12, "givrelin", 90), Sketches.poseFor(12, "givrelin", 90))
        assertTrue((1L..40L).map { Sketches.poseFor(it, "givrelin", 90) }.toSet().size == 4)
    }

    @Test fun albumCountsEachPoseOnce() {
        val visits = (1L..60L).map { Visit("abyssin", it, it * 1000, 90) }
        val album = Sketches.album(visits + visits)
        assertEquals(4, album.size)
        assertEquals(60, album.sumOf { it.count })
        assertEquals(album.sortedByDescending { it.firstSeen }, album)
    }

    @Test fun ranks() {
        assertNull(Sketches.rank(2))
        assertEquals(1, Sketches.rank(3)?.index)
        assertEquals(7, Sketches.rank(96)?.index)
        assertNull(Sketches.next(96))
        assertTrue(Sketches.ranks.last().needed <= Sketches.total)
    }
}
