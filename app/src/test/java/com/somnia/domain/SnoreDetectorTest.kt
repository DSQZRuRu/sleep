package com.somnia.domain

import com.somnia.domain.sleep.SnoreDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SnoreDetectorTest {
    /** Blocs de 0,5 s bruyants pour des bruits décrits en (début, durée) secondes. */
    private fun blocks(sounds: List<Pair<Double, Double>>) = (0 until 120).filter { b ->
        val t = b * 0.5
        sounds.any { (s, d) -> t + 0.5 > s + 0.1 && t < s + d - 0.1 }
    }.map { it * 500L }

    private fun snoring(rnd: Random, period: Double, length: Double, jitter: Double, miss: Double) = buildList {
        var t = rnd.nextDouble() * period
        while (t < 60) {
            if (rnd.nextDouble() >= miss) add(t to length)
            t += period * (1 + (rnd.nextDouble() * 2 - 1) * jitter)
        }
    }

    @Test fun regularSnoringIsRecognised() {
        for (period in listOf(3.2, 4.0, 5.0, 6.0)) {
            val hits = (0 until 200).count { k -> val r = Random(k); SnoreDetector.isSnoring(blocks(snoring(r, period, 1.3, 0.10, 0.03))) }
            assertTrue("période $period : $hits/200", hits >= 170)
        }
    }

    @Test fun otherNoisesAreNot() {
        assertFalse(SnoreDetector.isSnoring(emptyList()))
        assertFalse("bruit continu", SnoreDetector.isSnoring((0 until 120).map { it * 500L }))
        for ((name, count) in listOf("voix clairsemée" to 10, "télé" to 18, "conversation" to 30)) {
            val hits = (0 until 300).count { k ->
                val r = Random(k)
                SnoreDetector.isSnoring(blocks(List(count) { r.nextDouble() * 60 to 0.3 + r.nextDouble() * 2.2 }))
            }
            assertTrue("$name : $hits/300", hits <= 9)
        }
    }
}
