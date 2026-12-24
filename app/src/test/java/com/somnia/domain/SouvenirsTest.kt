package com.somnia.domain

import com.somnia.domain.game.Expedition
import com.somnia.domain.game.ExpeditionState
import com.somnia.domain.game.Souvenirs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SouvenirsTest {
    @Test fun everyRegionHasThreeAndTheLastComesOnArrival() {
        Expedition.regions.forEach { r ->
            assertEquals(3, Souvenirs.of(r).size)
            assertEquals(r.steps, Souvenirs.stepsFor(r.steps, 2))
            assertTrue(Souvenirs.stepsFor(r.steps, 0) >= 1)
        }
        assertEquals(18, Souvenirs.total)
        assertEquals(18, Souvenirs.found(ExpeditionState(6, 0)).size)
        assertEquals(0, Souvenirs.found(ExpeditionState()).size)
    }

    /** Nuit après nuit, chaque souvenir est annoncé une fois et une seule, voyages libres compris. */
    @Test fun eachSouvenirIsAnnouncedExactlyOnce() {
        for (pattern in listOf(listOf(1), listOf(2), listOf(3), listOf(3, 1, 2))) {
            var state = ExpeditionState()
            val announced = mutableListOf<String>()
            repeat(90) { night ->
                val steps = pattern[night % pattern.size]
                val r = Expedition.advance(state, steps)
                state = r.state
                announced += Souvenirs.justFound(state, steps, r.completed.size).map { it.name }
            }
            assertEquals(18, announced.size)
            assertEquals(18, announced.toSet().size)
        }
    }
}
