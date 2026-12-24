package com.somnia.domain.sleep

/**
 * Levé sans arrêter le suivi, téléphone resté sur le lit : un grand mouvement, puis plus rien du tout
 * jusqu'à ce qu'on revienne le chercher. Un dormeur, lui, bouge régulièrement en fin de nuit.
 */
object RiseDetector {
    /** Plus court, ce pourrait être un dormeur calme. */
    private const val MIN_STILL = 75
    /** Plus long, c'est plutôt un capteur coupé par le téléphone : on ne touche à rien. */
    private const val MAX_STILL = 240
    /** Un lever ne se cherche qu'après une vraie portion de nuit. */
    private const val MIN_BEFORE = 240
    /** Minutes de fin où l'on reprend le téléphone en main. */
    private const val PICK_UP = 12

    /** @return la minute du lever (première à retirer), ou null si rien ne prouve un lever oublié. */
    fun riseIndex(epochs: List<EpochInput>): Int? {
        if (epochs.size < MIN_BEFORE + MIN_STILL) return null
        val raw = epochs.map { it.motionCount }
        val limit = SleepStageClassifier.noiseFloor(epochs) + SleepStageClassifier.stillThreshold(raw)
        fun moves(i: Int) = epochs[i].phoneUsed || raw[i] > limit

        var end = epochs.lastIndex
        while (end >= 0 && end > epochs.lastIndex - PICK_UP && moves(end)) end--
        var start = end
        while (start > 0 && !moves(start - 1)) start--
        val still = end - start + 1
        if (still !in MIN_STILL..MAX_STILL || start < MIN_BEFORE) return null

        // Un lit vide est aussi calme que les moments les plus calmes de la nuit. Une petite agitation continue,
        // elle, vient d'un dormeur, même si elle reste sous le seuil des mouvements.
        fun quiet(from: Int, to: Int) = SleepStageClassifier.percentile(raw.subList(from, to), 0.30f)
        if (quiet(start, end + 1) > quiet(0, start) + 0.5f) return null

        // Juste avant : un vrai remue-ménage, pas un simple retournement.
        val stirred = (start - 6 until start).count { epochs[it].phoneUsed || raw[it] >= SleepStageClassifier.AWAKE_THRESHOLD }
        if (stirred < 2) return null
        // Téléphone vraiment sur le matelas avant cela : sinon, le calme ne prouve rien.
        val before = (0 until start - 6).filter { i -> (i - 1..i + 1).none { epochs.getOrNull(it)?.phoneUsed == true } }
        val moving = before.count { moves(it) }
        return start.takeIf { moving * 40 >= before.size }
    }
}
