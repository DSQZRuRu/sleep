package com.somnia.domain.sleep

import kotlin.math.PI
import kotlin.math.cos

/** Une phase de respiration : libellé, durée, et poumons pleins (1) ou vides (0) à la fin. */
data class BreathStep(val label: String, val seconds: Int, val target: Float)

enum class BreathPattern(val label: String, val description: String, val steps: List<BreathStep>) {
    COHERENCE("Calme 5-5", "Inspirez 5 s, expirez 5 s. La plus simple pour commencer.",
        listOf(BreathStep("Inspirez", 5, 1f), BreathStep("Expirez", 5, 0f))),
    RELAX("Profonde 4-7-8", "Inspirez 4 s, retenez 7 s, expirez 8 s. Si la tête tourne, reprenez votre souffle normal.",
        listOf(BreathStep("Inspirez", 4, 1f), BreathStep("Retenez", 7, 1f), BreathStep("Expirez", 8, 0f)));

    val cycleMs: Long get() = steps.sumOf { it.seconds } * 1000L

    /** Environ 3 minutes, en cycles entiers : on finit toujours sur une expiration. */
    val totalMs: Long get() = (SESSION_MS + cycleMs - 1) / cycleMs * cycleMs

    companion object { const val SESSION_MS = 180_000L }
}

/** Où l'on en est : [index] compte les phases depuis le début, [level] va de 0 (vide) à 1 (plein). */
data class BreathNow(val step: BreathStep, val index: Int, val secondsLeft: Int, val level: Float, val finished: Boolean)

object Breathing {
    fun at(pattern: BreathPattern, elapsedMs: Long): BreathNow {
        val finished = elapsedMs >= pattern.totalMs
        val ms = elapsedMs.coerceIn(0, pattern.totalMs - 1)
        val cycle = (ms / pattern.cycleMs).toInt()
        var inCycle = ms % pattern.cycleMs
        var from = pattern.steps.last().target
        pattern.steps.forEachIndexed { i, s ->
            val len = s.seconds * 1000L
            if (inCycle < len) {
                val eased = ((1 - cos(PI * inCycle / len)) / 2).toFloat()
                return BreathNow(s, cycle * pattern.steps.size + i, ((len - inCycle + 999) / 1000).toInt(), from + (s.target - from) * eased, finished)
            }
            inCycle -= len
            from = s.target
        }
        error("phase introuvable")
    }
}
