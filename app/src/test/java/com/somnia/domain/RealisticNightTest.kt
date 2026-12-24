package com.somnia.domain

import com.somnia.domain.sleep.EpochInput
import com.somnia.domain.sleep.SleepStage
import com.somnia.domain.sleep.SleepStageClassifier
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln
import kotlin.random.Random

/** Nuits simulées avec un hypnogramme connu : l'estimation doit rester plausible quel que soit le dormeur ou le capteur. */
class RealisticNightTest {
    private enum class Phase(val movesEvery: Float) { AWAKE(2f), LIGHT(11f), DEEP(45f), REM(9f) }

    /** Cycles de 80 à 110 min ; le profond se concentre en début de nuit, le paradoxal en fin de nuit. */
    private fun phases(rnd: Random, minutes: Int): List<Phase> {
        val out = MutableList(minutes) { if (it < 15) Phase.AWAKE else Phase.LIGHT }
        var t = 15
        var cycle = 0
        while (t < minutes) {
            val length = 80 + rnd.nextInt(30)
            val deep = listOf(42, 28, 12).getOrNull(cycle)?.plus(rnd.nextInt(-6, 7)) ?: 0
            val rem = listOf(6, 16, 24, 30).getOrElse(cycle) { 34 }
            for (k in 0 until length) if (t + k < minutes) {
                if (k in 15 until 15 + deep) out[t + k] = Phase.DEEP else if (k >= length - rem) out[t + k] = Phase.REM
            }
            t += length; cycle++
        }
        for (i in minutes - 5 until minutes) out[i] = Phase.AWAKE
        return out
    }

    /** Mouvements en bouffées espacées ; [rate] : dormeur plus ou moins agité, [noise] : bruit du capteur. */
    private fun record(p: List<Phase>, rnd: Random, rate: Float, noise: Float) = p.mapIndexed { i, phase ->
        val body = when {
            phase == Phase.AWAKE -> 15 + rnd.nextFloat() * 40
            rnd.nextFloat() < rate / phase.movesEvery -> 3 - ln(1 - rnd.nextFloat()) * 9
            else -> 0f
        }
        EpochInput(i * 60_000L, body + rnd.nextFloat() * 2 * noise)
    }

    private val profiles = listOf(1f to 0f, 0.6f to 0f, 2f to 0f, 1f to 2f, 1f to 4f, 1.7f to 2f)

    @Test fun deepSleepStaysPlausibleForEveryone() {
        for ((rate, noise) in profiles) {
            var deep = 0f; var right = 0; var marked = 0; var slept = 0
            repeat(100) { k ->
                val rnd = Random(k * 7 + 1)
                val truth = phases(rnd, 480)
                val a = SleepStageClassifier.classify(record(truth, rnd, rate, noise))
                deep += a.deepRatio / 100; slept += a.totalSleepMin
                a.stages.forEachIndexed { i, s -> if (s == SleepStage.DEEP) { marked++; if (truth[i] == Phase.DEEP) right++ } }
            }
            val label = "agitation $rate, bruit $noise"
            assertTrue("$label : profond $deep", deep in 0.10f..0.27f) // vrai : 17 %
            assertTrue("$label : précision ${right.toFloat() / marked}", right > marked * 0.45f)
            assertTrue("$label : sommeil $slept", slept in 43_000..47_000)
        }
    }

    /** Un capteur bruyant ou un seul retournement ne doit pas faire sonner dès l'ouverture de la fenêtre. */
    @Test fun smartAlarmDoesNotJumpAtTheFirstTwitch() {
        for ((rate, noise) in profiles.filter { it.first <= 1f }) {
            var immediately = 0
            repeat(300) { k ->
                val rnd = Random(k * 3 + 2)
                val night = record(phases(rnd, 420), rnd, rate, noise).take(385)
                val still = SleepStageClassifier.stillThreshold(night.map { it.motionCount })
                if (SleepStageClassifier.isLightOrAwakeNow(night.takeLast(3), SleepStageClassifier.noiseFloor(night), still, early = true)) immediately++
            }
            assertTrue("agitation $rate, bruit $noise : $immediately/300", immediately <= 15)
        }
    }

    @Test fun clearAwakeningRingsAtOnce() {
        val recent = listOf(0f, 20f, 25f).mapIndexed { i, m -> EpochInput(i * 60_000L, m) }
        assertTrue(SleepStageClassifier.isLightOrAwakeNow(recent, 0f, early = true))
        val twitch = listOf(0f, 20f, 0f).mapIndexed { i, m -> EpochInput(i * 60_000L, m) }
        assertTrue(!SleepStageClassifier.isLightOrAwakeNow(twitch, 0f, early = true))
        assertTrue(SleepStageClassifier.isLightOrAwakeNow(twitch, 0f, early = false))
    }
}
