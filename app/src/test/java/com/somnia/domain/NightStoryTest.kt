package com.somnia.domain

import com.somnia.domain.sleep.EpochInput
import com.somnia.domain.sleep.NightStory
import com.somnia.domain.sleep.NightStory.Kind
import com.somnia.domain.sleep.SleepStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightStoryTest {
    private val a = SleepStage.AWAKE
    private val l = SleepStage.LIGHT
    private val d = SleepStage.DEEP
    private fun night(vararg runs: Pair<SleepStage, Int>) = runs.flatMap { (s, n) -> List(n) { s } }
    private fun epochs(stages: List<SleepStage>) = stages.mapIndexed { i, s -> EpochInput(i * 60_000L, if (s == a) 25f else 0f) }

    @Test fun tellsTheNightInOrder() {
        val st = night(a to 12, l to 40, d to 30, l to 60, a to 5, l to 30, a to 9, d to 20, l to 90, a to 4, l to 30, a to 6)
        val story = NightStory.of(epochs(st), st, listOf("x", "y"), measured = true)
        assertEquals(Kind.ASLEEP, story.first().kind)
        assertEquals(12, story.first().minutes)
        assertEquals(Kind.UP, story.last().kind)
        assertEquals((st.size - 6) * 60_000L, story.last().time)
        assertEquals(story.map { it.time }.sorted(), story.map { it.time })
        assertEquals(30, story.single { it.kind == Kind.DEEPEST }.minutes)
        assertEquals(listOf(5, 9), story.filter { it.kind == Kind.AWAKENING }.map { it.minutes })
        val visits = story.filter { it.kind == Kind.VISIT }
        assertEquals(listOf("x", "y"), visits.map { it.creatureId })
        assertTrue(visits.all { st[(it.time / 60_000L).toInt()] != a })
    }

    @Test fun withoutMeasureOnlyFactsWeKnow() {
        val st = night(a to 15, l to 200, a to 4, l to 200)
        assertEquals(listOf(Kind.ASLEEP, Kind.VISIT, Kind.UP), NightStory.of(epochs(st), st, listOf("x"), measured = false).map { it.kind })
    }

    @Test fun nothingToTellWithoutSleep() {
        val st = night(a to 200, l to 20)
        assertTrue(NightStory.of(epochs(st), st, emptyList(), true).isEmpty())
    }
}
