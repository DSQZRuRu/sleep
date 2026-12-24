package com.somnia.data.repository

import com.somnia.data.db.ProfileEntity
import java.time.ZonedDateTime

/** Calcule les prochaines occurrences des heures du profil (coucher, lever). */
object NightPlanner {

    /** Prochaine occurrence de [minuteOfDay] au moins [leadMin] minutes après maintenant. */
    fun nextOccurrence(minuteOfDay: Int, leadMin: Long = 1, now: ZonedDateTime = ZonedDateTime.now(Clock.zone())): Long {
        return com.somnia.domain.alarm.AlarmPlan.next(minuteOfDay, now, leadMin)
    }

    /** Heure limite du réveil pour une nuit qui commence maintenant. */
    fun nextWakeAt(profile: ProfileEntity): Long = nextOccurrence(profile.targetWakeMin, leadMin = 10)

    /** Réveil d'une nuit lancée maintenant ; null si l'alarme est coupée pour ce soir ou la soirée exceptionnelle. */
    fun wantedWakeAt(profile: ProfileEntity, prefs: com.somnia.reminders.ReminderPrefs): Long? = nextWakeAt(profile).takeIf {
        !prefs.isExceptional(Clock.nightDay(System.currentTimeMillis())) && prefs.alarmWanted(eveningOf(it), dayOfWeek(it))
    }

    /** Soir (epochDay) auquel appartient un réveil donné. */
    fun eveningOf(wakeAt: Long): Long = Clock.nightDay(wakeAt)

    fun dayOfWeek(ts: Long): Int = java.time.Instant.ofEpochMilli(ts).atZone(Clock.zone()).dayOfWeek.value
}
