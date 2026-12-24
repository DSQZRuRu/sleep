package com.somnia.domain

import com.somnia.domain.game.BrumiTalk
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.sleep.DayPhase
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BrumiTalkTest {
    @Test fun brumiSpeaksAboutWhatIsAroundHim() {
        val around = BrumiTalk.Around(listOf("Mousselin", "Abyssin"), lurking = true, eventId = "givres")
        val said = (0 until 400).map { BrumiTalk.line(DayPhase.DAY, CompanionMood.CALM, 0, null, Random(it), around) }.toSet()
        assertTrue(said.any { "Mousselin" in it }); assertTrue(said.any { "buisson" in it }); assertTrue(said.any { "lumières" in it })
    }

    @Test fun nothingInventedWhenAlone() {
        assertTrue(DayPhase.entries.all { BrumiTalk.aboutAround(it, BrumiTalk.Around()).isEmpty() })
    }
}
