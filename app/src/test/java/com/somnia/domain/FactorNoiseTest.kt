package com.somnia.domain

import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.FactorNight
import com.somnia.domain.sleep.SleepFactor
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** Les tendances personnelles ne doivent pas inventer d'effet là où il n'y a que du hasard. */
class FactorNoiseTest {
    private fun shown(effectMin: Int): Int = (0 until 400).count { k ->
        val rnd = Random(k.toLong())
        val nights = List(20) { i ->
            val alcohol = i % 4 == 0
            FactorNight(if (alcohol) setOf(SleepFactor.ALCOHOL) else emptySet(), (16 + rnd.nextGaussian() * 7).toInt(),
                (440 + rnd.nextGaussian() * 45).toInt() - if (alcohol) effectMin else 0, (78 + rnd.nextGaussian() * 9).toInt())
        }
        FactorInsights.compute(nights).any { it.factor == SleepFactor.ALCOHOL && it.sleepDelta <= -15 }
    }

    @Test fun chanceIsRarelyShownButRealEffectsAre() {
        val byChance = shown(0)
        val real = shown(75)
        assertTrue("hasard montré $byChance/400", byChance <= 50)
        assertTrue("vrai effet montré $real/400", real >= 300)
    }
}
