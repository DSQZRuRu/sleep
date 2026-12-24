package com.somnia.domain.game

enum class ChallengeKind { BED_BEFORE_MIDNIGHT, HEALTHY_DURATION, ON_TIME_BED, EFFICIENT, WAKE_ON_TIME, DEEP_NIGHTS, WEEKEND_ON_TIME, SIX_HOURS, GOOD_SCORE }

data class Challenge(
    val id: String,
    val title: String,
    val description: String,
    val kind: ChallengeKind,
    val target: Int,
    val xpReward: Int,
)

data class ChallengeProgress(val challenge: Challenge, val progress: Int, val completed: Boolean)

object ChallengeCatalog {
    val all = listOf(
        Challenge("midnight5", "Avant les douze coups", "Se coucher avant minuit 5 soirs cette semaine", ChallengeKind.BED_BEFORE_MIDNIGHT, 5, 80),
        Challenge("healthy4", "Juste ce qu'il faut", "Dormir entre 7 et 9 h pendant 4 nuits", ChallengeKind.HEALTHY_DURATION, 4, 80),
        Challenge("ontime5", "Horloge interne", "Se coucher à ±30 min de l'heure idéale 5 soirs", ChallengeKind.ON_TIME_BED, 5, 100),
        Challenge("efficient4", "Au lit pour dormir", "Atteindre 85 % d'efficacité pendant 4 nuits", ChallengeKind.EFFICIENT, 4, 70),
        Challenge("wake5", "Lever constant", "Se lever à ±30 min de l'heure prévue 5 matins", ChallengeKind.WAKE_ON_TIME, 5, 90),
        Challenge("deep3", "Plongée profonde", "3 nuits avec au moins 15 % de sommeil profond estimé", ChallengeKind.DEEP_NIGHTS, 3, 60),
        Challenge("weekend2", "Même le week-end", "Vendredi et samedi, se coucher à ±45 min de l'heure idéale", ChallengeKind.WEEKEND_ON_TIME, 2, 80),
        Challenge("six6", "Jamais trop court", "Dormir au moins 6 h pendant 6 nuits", ChallengeKind.SIX_HOURS, 6, 80),
        Challenge("score3", "Trois belles nuits", "Obtenir un score de 80 ou plus, 3 nuits", ChallengeKind.GOOD_SCORE, 3, 70),
    )

    private val rhythm = listOf("midnight5", "wake5", "ontime5", "weekend2")
    private val duration = listOf("healthy4", "six6")
    private val quality = listOf("score3", "efficient4", "deep3")

    /**
     * 3 défis par semaine, un par thème (horaires, durée, qualité), choisis d'après le numéro de semaine.
     * Les semaines entamées avec l'ancien tirage le gardent : un défi en cours ne change pas de cible.
     */
    fun forWeek(weekKey: Int): List<Challenge> {
        if (weekKey <= LAST_OLD_WEEK) {
            val start = (weekKey * 7 + weekKey / 100) % 6
            return (0 until 3).map { all[(start + it * 2) % 6] }
        }
        val i = weekKey / 100 * 53 + weekKey % 100
        return listOf(rhythm[i % 4], duration[(i / 4 + i) % 2], quality[i % 3]).map { id -> all.first { it.id == id } }
    }

    private const val LAST_OLD_WEEK = 202652

    fun progress(challenge: Challenge, weekNights: List<NightSummary>): Int = weekNights.count {
        when (challenge.kind) {
            ChallengeKind.BED_BEFORE_MIDNIGHT -> it.beforeMidnight
            ChallengeKind.HEALTHY_DURATION -> it.healthyDuration
            ChallengeKind.ON_TIME_BED -> kotlin.math.abs(it.bedDeviation) <= 30
            ChallengeKind.EFFICIENT -> it.efficiency >= 0.85f
            ChallengeKind.WAKE_ON_TIME -> it.wokeOnTime
            ChallengeKind.DEEP_NIGHTS -> it.deepRatio >= 0.15f
            ChallengeKind.WEEKEND_ON_TIME -> java.time.LocalDate.ofEpochDay(it.nightDay).dayOfWeek.value in 5..6 &&
                kotlin.math.abs(it.bedDeviation) <= 45
            ChallengeKind.SIX_HOURS -> it.totalSleepMin >= 360
            ChallengeKind.GOOD_SCORE -> it.score >= 80
        }
    }.coerceAtMost(challenge.target)
}
