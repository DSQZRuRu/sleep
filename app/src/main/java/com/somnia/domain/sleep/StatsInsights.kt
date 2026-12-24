package com.somnia.domain.sleep

import kotlin.math.abs

/** Une phrase utile tirée des statistiques ; [good] = point fort, sinon piste d'amélioration. */
data class StatsInsight(val emoji: String, val title: String, val text: String, val good: Boolean)

/** « À retenir » : ce que les chiffres veulent dire, en trois phrases au plus, le plus utile d'abord. */
object StatsInsights {
    const val MIN_NIGHTS = 3
    private const val MAX = 3

    fun pick(s: SleepStatsResult, jetlagMin: Int?, need: PersonalNeed.Result?): List<StatsInsight> {
        if (s.nightsCount < MIN_NIGHTS) {
            val left = MIN_NIGHTS - s.nightsCount
            return listOf(StatsInsight("🌱", "Encore $left nuit${if (left > 1) "s" else ""}",
                "et Somnia pourra vous dire ce qui marche pour vous.", true))
        }
        val tips = mutableListOf<StatsInsight>()
        val strengths = mutableListOf<StatsInsight>()
        val avg = s.avgSleep.value ?: 0
        val d = s.avgSleep.delta

        if (avg in 1 until 420) tips += StatsInsight("⏳", "Il vous manque du sommeil",
            "${TimeMath.formatDuration(avg)} en moyenne, pour un repère de 7 h minimum. Commencez par avancer le coucher de 15 min.", false)
        jetlagMin?.takeIf { it >= 60 }?.let { tips += StatsInsight("🧳", "Décalage le week-end",
            "Votre sommeil se décale de ${TimeMath.formatDuration(it)}, comme un petit voyage chaque lundi. Gardez un lever plus proche de la semaine.", false) }
        s.regularity.value?.let { r ->
            if (r < 50) tips += StatsInsight("🧭", "Horaires en dents de scie",
                "Régularité de $r/100. Un lever à heure fixe est le moyen le plus simple de la faire monter.", false)
            else if (r >= 80) strengths += StatsInsight("🧭", "Horloge bien réglée", "Régularité de $r/100 : vos horaires bougent peu.", true)
        }
        s.latency.value?.takeIf { it >= 30 }?.let { tips += StatsInsight("🕯", "Endormissement long",
            "$it min en moyenne. Couchez-vous quand le sommeil vient, et essayez le rituel du soir.", false) }
        if (d != null && abs(d) >= 20) {
            if (d > 0) strengths += StatsInsight("📈", "En progrès", "${TimeMath.formatDuration(d)} de sommeil en plus par nuit qu'à la période d'avant.", true)
            else tips += StatsInsight("📉", "Des nuits plus courtes", "${TimeMath.formatDuration(-d)} de moins par nuit qu'à la période d'avant.", false)
        }
        // Deux nuits ne font pas une habitude.
        need?.bestDuration?.takeIf { it.nights >= 3 }?.let { strengths += StatsInsight("😊", "Votre bonne durée",
            "Vous vous sentez le mieux après ${TimeMath.formatDuration(it.fromMin)} à ${TimeMath.formatDuration(it.fromMin + 30)} de sommeil.", true) }
        s.inRangePct?.takeIf { it >= 60 }?.let { strengths += StatsInsight("🎯", "Dans la bonne zone", "$it % de vos nuits font entre 7 et 9 h.", true) }

        // Toujours une bonne nouvelle quand il y en a une : deux pistes au plus dans ce cas.
        val picked = tips.take(if (strengths.isEmpty()) MAX else MAX - 1)
        return (picked + strengths).take(MAX).ifEmpty {
            listOf(StatsInsight("🌙", "Rien à signaler", "Vos nuits sont dans la moyenne et stables. Continuez à les suivre.", true))
        }
    }
}
