package com.somnia.domain.game

import com.somnia.domain.sleep.SleepStatsResult
import com.somnia.domain.sleep.TimeMath

/** Titre ludique d'une période, choisi d'après ses statistiques (le plus marquant l'emporte). */
data class SleepTitle(val emoji: String, val name: String, val reason: String)

object SleepTitles {
    fun pick(s: SleepStatsResult): SleepTitle? {
        if (s.nightsCount < 3) return null
        val avg = s.avgSleep.value ?: 0
        val reg = s.regularity.value ?: 0
        val score = s.avgScore.value ?: 0
        val coverage = s.nightsCount * 100 / s.days.coerceAtLeast(1)
        return when {
            avg in 1 until 390 -> SleepTitle("🦉", "Chouette de nuit", "Moyenne de ${TimeMath.formatDuration(avg)} : visez une demi-heure de plus.")
            reg >= 85 && coverage >= 60 -> SleepTitle("⏱", "Horloge suisse", "Régularité de $reg/100 : votre horloge interne vous dit merci.")
            score >= 85 -> SleepTitle("👑", "Majesté du sommeil", "Score moyen de $score : des nuits royales.")
            avg in 450..540 && (s.inRangePct ?: 0) >= 70 -> SleepTitle("🎯", "Pile dans la zone", "${s.inRangePct} % de nuits entre 7 et 9 h.")
            (s.avgSleep.delta ?: 0) >= 20 -> SleepTitle("📈", "Grand rattrapage", "+${TimeMath.formatDuration(s.avgSleep.delta!!)} de sommeil par nuit par rapport à avant.")
            (s.regularity.delta ?: 0) >= 10 -> SleepTitle("🧭", "Cap retrouvé", "Régularité en hausse de ${s.regularity.delta} points.")
            coverage >= 90 -> SleepTitle("📅", "Fidèle au poste", "${s.nightsCount} nuits suivies sur ${s.days}.")
            else -> SleepTitle("🌱", "Dormeur en progrès", "Chaque nuit suivie aide Somnia à mieux vous conseiller.")
        }
    }

    /** Texte à partager (sans données personnelles au-delà des moyennes). */
    fun shareText(s: SleepStatsResult, title: SleepTitle?, periodLabel: String): String = buildString {
        append("Mon sommeil · $periodLabel (Somnia)\n")
        title?.let { append("${it.emoji} ${it.name} — ${it.reason}\n") }
        append("🌙 ${s.nightsCount} nuits suivies\n")
        s.avgSleep.value?.let { append("⏳ ${TimeMath.formatDuration(it)} de sommeil en moyenne\n") }
        s.avgScore.value?.let { append("✦ Score moyen $it/100\n") }
        s.regularity.value?.let { append("🧭 Régularité $it/100\n") }
        s.meanBed?.let { b -> append("🛏 Coucher moyen ${TimeMath.format(b)}") ; s.meanWake?.let { append(" · lever ${TimeMath.format(it)}") }; append("\n") }
    }.trimEnd()
}
