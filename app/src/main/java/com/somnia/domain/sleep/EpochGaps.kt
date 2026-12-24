package com.somnia.domain.sleep

/**
 * Minutes perdues quand Android a coupé le suivi en pleine nuit. Sans elles, les morceaux seraient recollés
 * bout à bout : la nuit paraîtrait plus courte et les heures affichées seraient décalées.
 */
object EpochGaps {
    /** Au-delà, on ne sait plus rien de ce qui s'est passé : on n'invente pas. */
    const val MAX_MIN = 240
    /** Un ou deux battements manqués par l'horloge du téléphone ne sont pas une coupure. */
    private const val MIN_MIN = 3

    /** Une minute de la nuit : [index] renvoie à la mesure d'origine, null si elle est estimée. */
    data class Minute(val timestamp: Long, val stage: SleepStage, val index: Int?)

    /**
     * Les minutes manquantes comptent comme sommeil léger si l'on dormait avant ou après la coupure, sinon comme éveil.
     * @param end fin de la nuit : une coupure peut aussi avoir duré jusqu'au bout.
     */
    fun fill(timestamps: List<Long>, stages: List<SleepStage>, end: Long): List<Minute> {
        val out = ArrayList<Minute>(stages.size)
        for (i in stages.indices) {
            out += Minute(timestamps[i], stages[i], i)
            val next = timestamps.getOrNull(i + 1) ?: end
            val missing = ((next - timestamps[i] + 30_000L) / 60_000L).toInt() - 1
            if (missing !in MIN_MIN..MAX_MIN) continue
            val asleep = asleepNear(stages, i downTo (i - NEAR).coerceAtLeast(0)) ||
                asleepNear(stages, (i + 1)..(i + NEAR).coerceAtMost(stages.lastIndex))
            repeat(missing) { k -> out += Minute(timestamps[i] + (k + 1) * 60_000L, if (asleep) SleepStage.LIGHT else SleepStage.AWAKE, null) }
        }
        return out
    }

    private const val NEAR = 4
    private fun asleepNear(stages: List<SleepStage>, range: IntProgression) =
        range.count { stages[it] != SleepStage.AWAKE } >= 3
}
