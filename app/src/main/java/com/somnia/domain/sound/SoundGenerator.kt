package com.somnia.domain.sound

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class SoundKind(val label: String, val emoji: String) {
    PINK("Bruit rose", "🌫"),
    BROWN("Bruit brun", "🟤"),
    WAVES("Vagues", "🌊"),
    RAIN("Pluie", "🌧"),
    FIRE("Feu de bois", "🔥"),
    PURR("Ronron de Brumi", "💤"),
}

/** Synthèse des sons d'endormissement, échantillon par échantillon, entre -1 et 1. */
class SoundGenerator(private val kind: SoundKind, private val rate: Int, private val rnd: Random = Random(System.nanoTime())) {
    private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var b3 = 0f; private var b4 = 0f; private var b5 = 0f; private var b6 = 0f
    private var brown = 0f
    private var t = 0L
    private var drop = 0f
    private var dropPhase = 0f

    private var low = 0f
    private var crackle = 0f
    private var body = 0f

    private fun white() = rnd.nextFloat() * 2f - 1f

    private fun pink(): Float {
        val w = white()
        b0 = 0.99886f * b0 + w * 0.0555179f; b1 = 0.99332f * b1 + w * 0.0750759f
        b2 = 0.96900f * b2 + w * 0.1538520f; b3 = 0.86650f * b3 + w * 0.3104856f
        b4 = 0.55000f * b4 + w * 0.5329522f; b5 = -0.7616f * b5 - w * 0.0168980f
        val p = b0 + b1 + b2 + b3 + b4 + b5 + b6 + w * 0.5362f
        b6 = w * 0.115926f
        return p * 0.11f
    }

    private fun brownNoise(): Float {
        // La fuite coupe les infra-basses (< 50 Hz) : inaudibles sur un téléphone, elles saturaient la sortie.
        brown = (brown + white() * 0.02f) * 0.985f
        return brown * 3.6f
    }

    /** Feu : souffle grave et régulier, petits craquements secs et, plus rarement, une bûche qui claque. */
    private fun fire(): Float {
        if (rnd.nextInt(rate / 7) == 0) crackle = 0.08f + rnd.nextFloat() * rnd.nextFloat() * 0.5f
        if (rnd.nextInt(rate * 9) == 0) crackle = 0.8f
        crackle *= 0.9965f
        // Le craquement est filtré : un claquement de bois, pas un clic numérique.
        body += (white() * crackle - body) * 0.35f
        val flicker = (0.85 + 0.15 * sin(2 * PI * t / rate * 0.23) * sin(2 * PI * t / rate * 0.61)).toFloat()
        return brownNoise() * 0.6f * flicker + pink() * 0.22f + body * 1.3f
    }

    /** Ronron : vibration grave (24 battements par seconde) qui suit une respiration lente de 4 s. */
    private fun purr(): Float {
        val s = t.toDouble() / rate
        val breath = (s / 4.0) % 1.0
        // Inspirer puis expirer, un peu plus fort ; très courte pause entre les deux.
        val swell = if (breath < 0.45) sin(PI * breath / 0.45) * 0.75 else if (breath < 0.95) sin(PI * (breath - 0.45) / 0.5) else 0.0
        val beat = (if (breath < 0.45) 26.0 else 23.0) * s
        val pulse = 0.5 + 0.5 * sin(2 * PI * beat)
        low += (white() - low) * 0.045f
        val tone = low * 2.6 * pulse * pulse + 0.16 * sin(2 * PI * beat * 3) * pulse
        return (tone * (0.12 + 0.88 * swell)).toFloat() * 1.4f + brownNoise() * 0.06f
    }

    fun next(): Float {
        t++
        return when (kind) {
            SoundKind.FIRE -> fire()
            SoundKind.PURR -> purr()
            SoundKind.PINK -> pink()
            SoundKind.BROWN -> brownNoise()
            SoundKind.WAVES -> {
                val s = (t.toDouble() / rate)
                val swell = (0.55 + 0.45 * sin(2 * PI * s / 9.0)).toFloat()
                brownNoise() * swell * swell + pink() * 0.15f * swell
            }
            SoundKind.RAIN -> {
                if (drop <= 0.001f && rnd.nextInt(rate / 30) == 0) { drop = 0.4f + rnd.nextFloat() * 0.5f; dropPhase = 0f }
                var d = 0f
                if (drop > 0.001f) {
                    dropPhase += 0.9f
                    d = sin(dropPhase) * drop * 0.3f
                    drop *= 0.992f
                }
                pink() * 0.7f + d
            }
        }
    }
}
