package com.somnia.domain.sleep

import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Une nuit notée au réveil (1 = épuisé … 5 = en pleine forme). */
data class RatedNight(val sleepMin: Int, val bedMin: Int, val rating: Int)

/**
 * Ce qui réussit à l'utilisateur, d'après son ressenti du matin : durée et heure de coucher
 * après lesquelles il se sent le mieux. Les besoins varient d'une personne à l'autre ;
 * ces repères personnels complètent la recommandation générale de 7 à 9 h.
 */
object PersonalNeed {
    const val MIN_NIGHTS = 6
    private const val MIN_PER_BUCKET = 2
    private const val BUCKET = 30

    /** Tranche de 30 min [fromMin, fromMin + 30[, avec sa note moyenne. */
    data class Bucket(val fromMin: Int, val avgRating: Float, val nights: Int)

    data class Result(
        val nights: Int,
        val avgRating: Float,
        val bestDuration: Bucket?,
        val worstDuration: Bucket?,
        /** Heure de coucher en minutes depuis minuit (début de la tranche). */
        val bestBed: Bucket?,
        /** Corrélation durée ↔ ressenti (−1 … 1), null si pas assez de variation. */
        val durationCorrelation: Float?,
    )

    fun compute(nights: List<RatedNight>): Result? {
        val rated = nights.filter { it.rating in 1..5 && it.sleepMin > 0 }
        if (rated.size < MIN_NIGHTS) return null

        fun buckets(key: (RatedNight) -> Int): List<Bucket> =
            rated.groupBy { key(it) / BUCKET * BUCKET }
                .filter { it.value.size >= MIN_PER_BUCKET }
                .map { (from, n) -> Bucket(from, n.map { it.rating }.average().toFloat(), n.size) }

        val durations = buckets { it.sleepMin }
        // Coucher : axe continu depuis 18 h pour que 23 h 30 et 0 h 30 restent voisins.
        val beds = buckets { SleepStats.toAxis(it.bedMin) }.map { it.copy(fromMin = SleepStats.fromAxis(it.fromMin)) }

        // À note égale, on préfère la tranche la plus fournie (plus fiable).
        val order = compareBy<Bucket>({ it.avgRating }, { it.nights })
        val best = durations.maxWithOrNull(order)
        val worst = durations.minWithOrNull(compareBy<Bucket>({ it.avgRating }, { -it.nights }))
        return Result(
            nights = rated.size,
            avgRating = rated.map { it.rating }.average().toFloat(),
            bestDuration = best,
            worstDuration = worst?.takeIf { best != null && it.fromMin != best.fromMin && best.avgRating - it.avgRating >= 0.5f },
            bestBed = beds.takeIf { it.size >= 2 }?.maxWithOrNull(order),
            durationCorrelation = pearson(rated.map { it.sleepMin.toDouble() }, rated.map { it.rating.toDouble() }),
        )
    }

    /**
     * Nombre de cycles qui correspond le mieux à la durée après laquelle on se sent le mieux
     * (milieu de la tranche), borné à 5–6 cycles comme [ProfileAdjuster] : moins de 5 cycles
     * passerait sous les 7 h recommandées et serait de toute façon annulé au prochain matin noté.
     */
    fun suggestedCycles(best: Bucket, cycleMin: Int): Int =
        Math.round((best.fromMin + BUCKET / 2).toFloat() / cycleMin.coerceAtLeast(60)).coerceIn(5, 6)

    fun pearson(x: List<Double>, y: List<Double>): Float? {
        if (x.size < 3 || x.size != y.size) return null
        val mx = x.average(); val my = y.average()
        var sxy = 0.0; var sxx = 0.0; var syy = 0.0
        for (i in x.indices) {
            val dx = x[i] - mx; val dy = y[i] - my
            sxy += dx * dy; sxx += dx * dx; syy += dy * dy
        }
        if (sxx == 0.0 || syy == 0.0) return null
        return ((sxy / sqrt(sxx * syy)) * 100).roundToInt() / 100f
    }
}
