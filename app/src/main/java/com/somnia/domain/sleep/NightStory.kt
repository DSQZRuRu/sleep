package com.somnia.domain.sleep

/** « La nuit racontée » : les quelques moments qui résument une nuit, dans l'ordre. */
object NightStory {
    enum class Kind { ASLEEP, DEEPEST, AWAKENING, VISIT, UP }

    data class Moment(val time: Long, val kind: Kind, val minutes: Int = 0, val cause: WakeCause? = null, val creatureId: String? = null)

    /** Au plus deux réveils, les plus longs : une nuit agitée reste lisible. */
    private const val MAX_AWAKENINGS = 2

    /**
     * [measured] : `false` si le téléphone n'était pas sur le lit (ni phases ni réveils à raconter).
     * Les visites tombent toujours sur une minute endormie : les créatures ne viennent pas quand on est réveillé.
     */
    fun of(epochs: List<EpochInput>, stages: List<SleepStage>, creatureIds: List<String>, measured: Boolean): List<Moment> {
        val n = minOf(epochs.size, stages.size)
        val asleep = (0 until n).filter { stages[it] != SleepStage.AWAKE }
        if (asleep.size < 60) return emptyList()
        val onset = asleep.first()
        val last = asleep.last()
        val out = mutableListOf(Moment(epochs[onset].timestamp, Kind.ASLEEP, onset))
        if (measured) {
            longestDeep(stages.subList(0, n))?.let { (from, len) -> out += Moment(epochs[from].timestamp, Kind.DEEPEST, len) }
            out += NightInsights.awakenings(epochs, stages).filter { it.minutes >= 3 }.sortedByDescending { it.minutes }.take(MAX_AWAKENINGS)
                .map { Moment(it.start, Kind.AWAKENING, it.minutes, it.cause) }
        }
        creatureIds.forEachIndexed { i, id ->
            val at = asleep[(asleep.size * (i + 1L) / (creatureIds.size + 1)).toInt()]
            out += Moment(epochs[at].timestamp, Kind.VISIT, creatureId = id)
        }
        out += Moment(epochs[last].timestamp + 60_000L, Kind.UP)
        return out.sortedBy { it.time } // tri stable : l'endormissement reste premier, le lever dernier
    }

    /** Début et durée de la plus longue plage profonde d'au moins 10 minutes. */
    private fun longestDeep(stages: List<SleepStage>): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var i = 0
        while (i < stages.size) {
            if (stages[i] != SleepStage.DEEP) { i++; continue }
            var j = i
            while (j + 1 < stages.size && stages[j + 1] == SleepStage.DEEP) j++
            val len = j - i + 1
            if (len >= 10 && len > (best?.second ?: 0)) best = i to len
            i = j + 1
        }
        return best
    }
}
