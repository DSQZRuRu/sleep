package com.somnia.alarm

import android.content.Context
import com.somnia.SomniaApp
import com.somnia.data.repository.NightPlanner
import com.somnia.tracking.TrackingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Réveil de secours : l'heure de lever est toujours programmée dans AlarmManager, même si le suivi
 * de la nuit ne démarre pas. Pendant un suivi, c'est le service qui gère le réveil (fenêtre
 * intelligente comprise) : on n'y touche pas.
 */
object AlarmSync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun request(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { sync(app) } }
    }

    /** À appeler quand la nuit se termine le matin ou que le réveil est arrêté. */
    fun markMorningHandled(context: Context) {
        val now = System.currentTimeMillis()
        val hour = java.time.Instant.ofEpochMilli(now).atZone(com.somnia.data.repository.Clock.zone()).hour
        if (hour in 3..16) {
            (context.applicationContext as SomniaApp).container.reminderPrefs.alarmHandledEvening =
                com.somnia.data.repository.Clock.nightDay(now)
        }
    }

    suspend fun sync(context: Context) {
        val c = (context.applicationContext as SomniaApp).container
        val status = TrackingState.status.value
        if (status.running || status.ringing) return
        if (System.currentTimeMillis() < c.reminderPrefs.snoozeUntil) return
        val scheduler = SmartAlarmScheduler(context)
        val profile = c.profileRepository.getOrNull()
        if (profile == null || !profile.onboardingDone) { scheduler.cancel(); return }
        val wake = planned(c, profile)
        if (wake != null) scheduler.schedule(wake) else scheduler.cancel()
    }

    /** Prochain réveil prévu hors suivi (null = aucun), d'après le profil et les préférences. */
    fun planned(c: com.somnia.AppContainer, profile: com.somnia.data.db.ProfileEntity): Long? {
        if (!profile.onboardingDone) return null
        var wake = NightPlanner.nextWakeAt(profile)
        // Matin déjà réglé (levé avant l'heure, nuit arrêtée) : on vise le lendemain.
        if (NightPlanner.eveningOf(wake) == c.reminderPrefs.alarmHandledEvening) wake += 86_400_000L
        val evening = NightPlanner.eveningOf(wake)
        val wanted = c.reminderPrefs.alarmWanted(evening, NightPlanner.dayOfWeek(wake)) && !c.reminderPrefs.isExceptional(evening)
        return if (wanted) wake else null
    }
}
