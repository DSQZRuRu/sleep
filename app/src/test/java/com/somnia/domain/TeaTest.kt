package com.somnia.domain

import com.somnia.domain.game.BonusKind
import com.somnia.domain.game.Brew
import com.somnia.domain.game.Ingredient
import com.somnia.domain.game.Tea
import com.somnia.domain.game.TeaState
import com.somnia.domain.sleep.SleepType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeaTest {
    private val t0 = 1_700_000_000_000L
    private val hour = 3_600_000L
    private val team = listOf(null, SleepType.LIGHT, SleepType.DEEP)

    @Test fun basketFillsWithTimeAndStopsWhenFull() {
        assertEquals(0, Tea.basket(t0, t0 + 2 * hour, team, false).values.sum())
        assertEquals(3, Tea.basket(t0, t0 + 3 * hour, team, false).values.sum())
        assertEquals(12, Tea.basket(t0, t0 + 300 * hour, team, false).values.sum())
        assertEquals(0, Tea.basket(t0, t0 - hour, team, false).values.sum())
        assertTrue(Tea.basket(t0, t0 + 7 * hour, team, true).values.sum() > Tea.basket(t0, t0 + 7 * hour, team, false).values.sum())
    }

    @Test fun creaturesPickWhatSuitsThem() {
        val all = (1..200).map { Tea.basket(t0 + it * 60_000L, t0 + it * 60_000L + 3 * hour, listOf(SleepType.DEEP), false) }
        val total = Ingredient.entries.associateWith { g -> all.sumOf { it[g] ?: 0 } }
        assertTrue(total.getValue(Ingredient.LAVANDE) > 110)
        assertEquals(0, total[Ingredient.CAMOMILLE])
        assertTrue(total.getValue(Ingredient.MIEL) in 20..60 && total.getValue(Ingredient.ZESTE) in 6..36)
    }

    @Test fun collectKeepsPartialTime() {
        val s = Tea.collect(TeaState(since = t0), t0 + 4 * hour, team, false)
        assertEquals(3, s.pantry.values.sum())
        assertEquals(t0 + 3 * hour, s.since)
        assertEquals(s, Tea.collect(s, t0 + 5 * hour, team, false))
    }

    @Test fun brewUsesIngredientsOncePerEvening() {
        val s = Tea.start(TeaState(), t0)
        assertNull(Tea.brew(s, mapOf(Ingredient.CAMOMILLE to 2), 100))
        assertNull(Tea.brew(s, mapOf(Ingredient.LAVANDE to 3), 100))
        val (after, r) = Tea.brew(s, mapOf(Ingredient.CAMOMILLE to 3), 100)!!
        assertEquals("pre", r.id)
        assertTrue(after.pantry.isEmpty())
        assertEquals(Brew("pre", 4), after.brews[100])
        val more = after.copy(pantry = mapOf(Ingredient.CAMOMILLE to 9))
        assertNull(Tea.brew(more, mapOf(Ingredient.CAMOMILLE to 3), 100))
        assertNotNull(Tea.brew(more, mapOf(Ingredient.CAMOMILLE to 3), 101))
    }

    @Test fun unknownMixIsHouseBlendAndNotKept() {
        val s = TeaState(t0, mapOf(Ingredient.CAMOMILLE to 4))
        val (after, r) = Tea.brew(s, mapOf(Ingredient.CAMOMILLE to 4), 5)!!
        assertEquals(Tea.house, r)
        assertTrue(after.known.isEmpty())
    }

    @Test fun recipesAreDistinctAndFitThePot() {
        assertEquals(Tea.recipes.size, Tea.recipes.map { it.mix }.toSet().size)
        assertTrue(Tea.recipes.all { it.size in Tea.POT_MIN..Tea.POT_MAX && Tea.match(it.mix) == it && it.bonus != BonusKind.STREAK })
        assertEquals(7, Tea.pct(Tea.recipes.first(), 50))
    }

    @Test fun roundTrip() {
        val s = TeaState(t0, mapOf(Ingredient.MIEL to 2), mapOf("pre" to 4), mapOf(20_000L to Brew("pre", 5)))
        assertEquals(s, Tea.decode(Tea.encode(s)))
        assertEquals(TeaState(), Tea.decode(Tea.encode(TeaState())))
        assertEquals(TeaState(), Tea.decode(null))
        assertEquals(TeaState(), Tea.decode("n'importe quoi"))
    }
}
