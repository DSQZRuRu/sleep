package com.somnia.domain.sleep

/**
 * Durée d'un cycle : écart entre les débuts de deux phases profondes successives.
 *
 * Diviser le sommeil total par le nombre de phases profondes surestimerait le cycle, car les
 * derniers cycles de la nuit contiennent souvent peu ou pas de sommeil profond.
 */
object CycleEstimator {
    /** En dessous, c'est la même phase profonde, coupée par un mouvement. */
    private const val MIN_GAP = 60
    /** Au-dessus, un cycle sans profond s'est probablement glissé entre les deux. */
    private const val MAX_GAP = 130

    /** @return la durée médiane en minutes, ou null si la nuit montre moins de deux écarts exploitables. */
    fun estimate(stages: List<SleepStage>): Int? {
        val starts = mutableListOf<Int>()
        for (i in stages.indices) {
            val begins = stages[i] == SleepStage.DEEP && (i == 0 || stages[i - 1] != SleepStage.DEEP)
            if (begins && (starts.isEmpty() || i - starts.last() >= MIN_GAP)) starts += i
        }
        val gaps = starts.zipWithNext { a, b -> b - a }.filter { it <= MAX_GAP }.sorted()
        if (gaps.size < 2) return null
        val mid = gaps.size / 2
        return if (gaps.size % 2 == 1) gaps[mid] else (gaps[mid - 1] + gaps[mid]) / 2
    }
}
