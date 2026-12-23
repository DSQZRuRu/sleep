package com.somnia.domain.alarm

import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/** Calcul unique de la prochaine sonnerie, partagé par l'accueil, le widget et la programmation. */
object AlarmPlan {
    /** Levé jusqu'à 3 h avant l'heure : le réveil du matin est considéré comme fait. */
    const val EARLY_MS = 3 * 3_600_000L

    /**
     * Prochaine occurrence de [minuteOfDay] à plus de [leadMin] minutes de [now], en sautant le réveil
     * déjà réglé ([handledUntil] = instant de ce réveil). L'heure affichée est respectée les jours de
     * changement d'heure : on avance d'un jour de calendrier, pas de 24 h.
     */
    fun next(minuteOfDay: Int, now: ZonedDateTime, leadMin: Long = 0, handledUntil: Long = 0L): Long {
        val m = ((minuteOfDay % 1440) + 1440) % 1440
        val time = LocalTime.of(m / 60, m % 60)
        val nowMs = now.toInstant().toEpochMilli()
        // Valeur aberrante (horloge du téléphone reculée) : ne jamais sauter plusieurs jours de réveil.
        val handled = handledUntil.takeIf { it <= nowMs + EARLY_MS } ?: 0L
        var date = now.toLocalDate()
        while (true) {
            val at = ZonedDateTime.of(date, time, now.zone).toInstant().toEpochMilli()
            if (at > nowMs + leadMin * 60_000L && at > handled) return at
            date = date.plusDays(1)
        }
    }

    /** L'utilisateur vient de se lever à [now] : réveil à considérer comme fait, ou null s'il est trop loin. */
    fun handledBy(now: Long, nextAlarm: Long): Long? = nextAlarm.takeIf { it - now in 0..EARLY_MS }

    /** « aujourd'hui », « demain » ou « dans n jours ». */
    fun dayWord(at: Long, now: ZonedDateTime): String {
        val days = Instant.ofEpochMilli(at).atZone(now.zone).toLocalDate().toEpochDay() - now.toLocalDate().toEpochDay()
        return when (days) { 0L -> "aujourd'hui"; 1L -> "demain"; else -> "dans $days jours" }
    }
}
