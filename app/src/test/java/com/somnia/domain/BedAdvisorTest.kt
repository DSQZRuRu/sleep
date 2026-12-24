package com.somnia.domain

import com.somnia.domain.game.BadgeCatalog
import com.somnia.domain.game.BadgeFamily
import com.somnia.domain.game.BedAdvisor
import com.somnia.domain.game.BonusKind
import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.game.EquippedCreature
import com.somnia.domain.game.NightSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BedAdvisorTest {
    /** Nuits longues et calmes, mais couchers toujours très en retard sur l'objectif. */
    private val late = List(7) { NightSummary(it.toLong(), 100L + it, 90, 9 * 60, 450, 0.93f, 82, 0.2f, false, 23 * 60, 7 * 60) }
    private fun owned(vararg inBed: String) =
        DreamCreatureCatalog.all.map { BedAdvisor.Candidate(EquippedCreature(it, 1), it.id in inBed) }

    @Test fun choosesCreaturesWhoseConditionIsReallyMet() {
        val idea = BedAdvisor.suggest(owned(), 3, late, 0, null)!!
        assertEquals(3, idea.ids.toSet().size)
        val kinds = idea.ids.map { DreamCreatureCatalog.byId(it)!!.bonus }
        assertTrue("$kinds", kinds.none { it == BonusKind.ON_TIME_BED || it == BonusKind.WAKE_ON_TIME || it == BonusKind.STREAK })
        // Une fois le lit composé, il n'y a plus rien à proposer.
        assertNull(BedAdvisor.suggest(owned(*idea.ids.toTypedArray()), 3, late, 0, null))
    }

    @Test fun respectsSlotsAndNeedsNights() {
        assertEquals(1, BedAdvisor.suggest(owned(), 1, late, 0, null)!!.ids.size)
        assertNull(BedAdvisor.suggest(owned(), 3, late.take(2), 0, null))
        assertNull(BedAdvisor.suggest(emptyList(), 3, late, 0, null))
    }

    @Test fun badgesHaveDistinctDrawingsAndEveryFamilyIsUsed() {
        assertEquals(BadgeCatalog.all.size, BadgeCatalog.all.map { it.symbol }.toSet().size)
        assertEquals(BadgeFamily.entries.toSet(), BadgeCatalog.all.map { it.family }.toSet())
    }
}
