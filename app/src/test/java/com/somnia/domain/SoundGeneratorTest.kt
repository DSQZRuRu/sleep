package com.somnia.domain

import com.somnia.domain.sound.SoundGenerator
import com.somnia.domain.sound.SoundKind
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class SoundGeneratorTest {
    /** Passer d'un son à l'autre ne doit ni surprendre ni saturer. */
    @Test fun soundsHaveComparableLevelsAndDoNotClip() {
        for (kind in SoundKind.entries) {
            val g = SoundGenerator(kind, 22050, Random(7))
            val x = FloatArray(22050 * 30) { g.next() }
            val rms = sqrt(x.sumOf { (it * it).toDouble() } / x.size)
            val clipped = x.count { abs(it) > 1.5f }
            println("SON $kind niveau ${"%.3f".format(rms)} crête ${"%.2f".format(x.maxOf { abs(it) })} saturés $clipped")
            System.getenv("SOMNIA_WAV")?.let { dir ->
                val b = java.nio.ByteBuffer.allocate(x.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                x.forEach { b.putShort((it.coerceIn(-1f, 1f) * 16000).toInt().toShort()) }
                java.io.File(dir, "$kind.raw").writeBytes(b.array())
            }
            assertTrue("$kind : non fini", x.all { it.isFinite() })
            assertTrue("$kind : niveau $rms", rms in 0.03..0.35)
            assertTrue("$kind : $clipped échantillons saturés", clipped < x.size / 1000)
        }
    }
}
