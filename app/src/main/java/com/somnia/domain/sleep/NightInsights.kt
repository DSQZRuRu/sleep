package com.somnia.domain.sleep

enum class WakeCause(val label: String, val symbol: String) {
    PHONE("Téléphone utilisé", "📱"),
    NOISE("Bruit juste avant", "🟤"),
    MOVEMENT("Mouvements", "🌊"),
    UNKNOWN("Sans mesure", "⏳"),
}

data class Awakening(val start: Long, val minutes: Int, val cause: WakeCause)

enum class Reliability(val label: String) { GOOD("Mesure fiable"), PARTIAL("Mesure partielle"), POOR("Mesure peu fiable") }

/** Lecture d'une nuit minute par minute : d'où viennent les réveils, et quelle confiance accorder à la mesure. */
object NightInsights {
    /** Un pic sonore jusqu'à 2 minutes avant le réveil est tenu pour responsable. */
    private const val NOISE_LOOKBACK = 2

    fun awakenings(epochs: List<EpochInput>, stages: List<SleepStage>): List<Awakening> {
        val n = minOf(epochs.size, stages.size)
        val onset = (0 until n).firstOrNull { stages[it] != SleepStage.AWAKE } ?: return emptyList()
        val last = (n - 1 downTo onset).first { stages[it] != SleepStage.AWAKE }
        val out = mutableListOf<Awakening>()
        var i = onset
        while (i <= last) {
            if (stages[i] != SleepStage.AWAKE) { i++; continue }
            var j = i
            while (j + 1 <= last && stages[j + 1] == SleepStage.AWAKE) j++
            if (j - i + 1 >= 2) {
                val run = epochs.subList(i, j + 1)
                val before = epochs.subList((i - NOISE_LOOKBACK).coerceAtLeast(0), i + 1)
                val cause = when {
                    run.any { it.phoneUsed } -> WakeCause.PHONE
                    before.any { it.loudEvents > 0 } -> WakeCause.NOISE
                    run.any { it.motionCount > SleepStageClassifier.STILL_THRESHOLD } -> WakeCause.MOVEMENT
                    else -> WakeCause.UNKNOWN
                }
                out += Awakening(epochs[i].timestamp, j - i + 1, cause)
            }
            i = j + 1
        }
        return out
    }

    /** Plus longue plage de sommeil sans réveil (de 2 min ou plus), en minutes. */
    fun longestStretch(stages: List<SleepStage>): Int {
        var best = 0
        var run = 0
        var awake = 0
        for (s in stages) {
            if (s == SleepStage.AWAKE) {
                awake++
                if (awake == 2) { best = maxOf(best, run); run = 0 }
            } else {
                if (awake == 1 && run > 0) run++ // minute isolée : on n'interrompt pas la plage
                awake = 0
                run++
            }
        }
        return maxOf(best, run)
    }

    /** [spanMin] : durée de la nuit ; des minutes manquantes signifient que le téléphone a coupé le suivi. */
    fun reliability(motion: List<Float>, spanMin: Int): Reliability {
        val coverage = if (spanMin <= 0) 0f else motion.size / spanMin.toFloat()
        return when {
            FactorInsights.phoneProbablyNotOnBed(motion) || coverage < 0.6f -> Reliability.POOR
            coverage < 0.93f -> Reliability.PARTIAL
            else -> Reliability.GOOD
        }
    }

    /**
     * Téléphone loin du lit : l'immobilité du capteur ne prouve pas un sommeil profond. On ne garde que
     * « éveillé » (téléphone utilisé) et « endormi », avec au moins le temps d'endormissement habituel.
     */
    fun withoutPhases(stages: List<SleepStage>, latencyMin: Int): List<SleepStage> =
        stages.mapIndexed { i, s -> if (i < latencyMin) SleepStage.AWAKE else if (s == SleepStage.DEEP) SleepStage.LIGHT else s }

    /**
     * Phases d'une nuit dont on corrige les heures. Les minutes mesurées sont gardées ; celles ajoutées avant
     * commencent par l'endormissement habituel puis du sommeil léger, celles ajoutées après sont du sommeil léger.
     */
    fun retime(start: Long, stages: List<SleepStage>, newStart: Long, newEnd: Long, latencyMin: Int): List<SleepStage> {
        val minutes = ((newEnd - newStart) / 60_000L).toInt().coerceAtLeast(0)
        val shift = Math.floorDiv(newStart - start, 60_000L).toInt()
        val lead = -shift
        return List(minutes) { i ->
            val src = i + shift
            when {
                src in stages.indices -> stages[src]
                src < 0 && i < latencyMin.coerceAtMost(lead) -> SleepStage.AWAKE
                else -> SleepStage.LIGHT
            }
        }
    }
}

/** Bilan des réveils sur plusieurs nuits mesurées. */
data class WakeSummary(
    val nights: Int,
    /** Minutes d'éveil par nuit et par cause, de la plus coûteuse à la moins coûteuse. */
    val minutesPerNight: List<Pair<WakeCause, Float>>,
    val awakeningsPerNight: Float,
    val longestStretchMin: Int,
) {
    val advice: String get() = when (minutesPerNight.firstOrNull()?.first) {
        null -> "Presque aucun réveil : gardez vos habitudes."
        WakeCause.PHONE -> "Le téléphone est votre premier voleur de sommeil. Si vous vous réveillez, laissez-le face contre le matelas : regarder l'heure suffit à relancer l'éveil."
        WakeCause.NOISE -> "Le bruit vous coûte le plus. Bouchons d'oreilles, porte fermée ou bruit rose à faible volume peuvent masquer les pics."
        WakeCause.MOVEMENT -> "Vos réveils viennent surtout de l'agitation. Une chambre vers 18 °C, un dîner plus tôt et moins d'alcool aident à rester calme."
        WakeCause.UNKNOWN -> "Des minutes manquent dans la mesure : vérifiez « Batterie sans restriction » dans les réglages."
    }

    companion object {
        const val MIN_NIGHTS = 3

        fun of(nights: List<Pair<List<EpochInput>, List<SleepStage>>>): WakeSummary? {
            val measured = nights.filter { (e, s) -> e.isNotEmpty() && s.any { it != SleepStage.AWAKE } }
            if (measured.size < MIN_NIGHTS) return null
            val n = measured.size.toFloat()
            val all = measured.flatMap { (e, s) -> NightInsights.awakenings(e, s) }
            return WakeSummary(
                measured.size,
                all.groupBy { it.cause }.mapValues { (_, l) -> l.sumOf { it.minutes } / n }.toList().sortedByDescending { it.second },
                all.size / n,
                measured.map { (_, s) -> NightInsights.longestStretch(s) }.average().toInt(),
            )
        }
    }
}
