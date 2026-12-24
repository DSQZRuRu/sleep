package com.somnia.domain.sleep

import kotlin.math.abs

/**
 * Reconnaît des ronflements probables dans une minute de son, à partir des seuls instants bruyants
 * (blocs de 0,5 s au-dessus du fond). Un ronflement suit la respiration : des bruits courts qui
 * reviennent à intervalle régulier. Une télé, une voix ou une rue passante n'ont pas ce rythme.
 */
object SnoreDetector {
    /** Deux blocs plus proches que cela forment un même bruit. */
    private const val JOIN_MS = 1_100L
    private const val MAX_BURST_MS = 3_000L
    private val BREATH_MS = 2_400L..7_500L
    /** Écart toléré entre deux respirations successives. */
    private const val TOLERANCE = 0.30f
    /** Respirations sonores d'affilée nécessaires. */
    private const val MIN_BREATHS = 6

    fun isSnoring(loudAt: List<Long>): Boolean {
        if (loudAt.size < MIN_BREATHS) return false
        // Débuts des bruits courts ; un bruit long (null) interrompt le rythme.
        val starts = mutableListOf<Long?>()
        var from = loudAt.first()
        var last = from
        fun close() { starts += from.takeIf { last - from <= MAX_BURST_MS } }
        for (t in loudAt.drop(1)) {
            if (t - last > JOIN_MS) { close(); from = t }
            last = t
        }
        close()

        var breaths = 1
        var period: Long? = null
        for ((a, b) in starts.zipWithNext()) {
            val gap = if (a == null || b == null) null else (b - a).takeIf { it in BREATH_MS }
            val before = period
            breaths = when {
                gap == null -> 1
                before == null || abs(gap - before) <= before * TOLERANCE -> breaths + 1
                else -> 2
            }
            if (breaths >= MIN_BREATHS) return true
            // Rythme suivi en douceur : la respiration varie un peu, la mesure est au demi-second près.
            period = if (gap == null) null else if (breaths == 2 || before == null) gap else (before * 2 + gap) / 3
        }
        return false
    }
}
