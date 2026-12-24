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

    @Test fun brumiNeverSaysHelloWhileAsleep() {
        for (h in 0..23) for (short in listOf(true, false))
            assertTrue("jour" !in BrumiTalk.greeting(DayPhase.NIGHT, h, CompanionMood.RADIANT, 200, short))
        assertTrue(BrumiTalk.greeting(DayPhase.DAWN, 7, CompanionMood.CALM, 0, false).startsWith("Bonjour"))
    }

    @Test fun nothingInventedWhenAlone() {
        assertTrue(DayPhase.entries.all { BrumiTalk.aboutAround(it, BrumiTalk.Around()).isEmpty() })
    }
}
