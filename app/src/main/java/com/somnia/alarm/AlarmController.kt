package com.somnia.alarm

import android.content.Context
import com.somnia.tracking.SleepTrackingService
import com.somnia.tracking.TrackingState

/** Point d'entrée unique pour faire sonner, répéter ou arrêter le réveil. */
object AlarmController {

    fun ring(context: Context) {
        var already = false
        TrackingState.update { already = it.ringing; it.copy(ringing = true) }
        if (already) return
        com.somnia.sound.Soundscape.stop()
        SmartAlarmScheduler(context).cancel()
        val prefs = (context.applicationContext as com.somnia.SomniaApp).container.reminderPrefs
        // Le réveil doux est joué par le processus : seulement si le suivi le maintient en vie.
        val gentle = prefs.settings.value.gentleAlarm && TrackingState.status.value.running
        val posted = Notifications.post(context, Notifications.ID_ALARM, Notifications.alarm(context, gentle))
        when {
            gentle -> GentleAlarm.start(context)
            // Notification refusée ou catégorie muette : Somnia joue la sonnerie elle-même.
            !posted || Notifications.alarmChannelSilent(context) -> AlarmSound.start(context)
        }
    }

    private fun prefs(context: Context) = (context.applicationContext as com.somnia.SomniaApp).container.reminderPrefs

    fun snooze(context: Context) {
        AlarmSound.stop()
        GentleAlarm.stop()
        Notifications.cancel(context, Notifications.ID_ALARM)
        val until = System.currentTimeMillis() + SmartAlarmScheduler.SNOOZE_MIN * 60_000L
        prefs(context).snoozeUntil = until
        TrackingState.update { it.copy(ringing = false) }
        SmartAlarmScheduler(context).schedule(until)
    }

    /**
     * « Je me rendors » (réveil oublié) : la sonnerie s'arrête mais la nuit continue,
     * sans nouvelle sonnerie. Si le suivi n'était pas lancé, il repart : la nouvelle partie
     * sera regroupée avec la précédente le matin.
     */
    fun backToSleep(context: Context) {
        AlarmSound.stop()
        GentleAlarm.stop()
        Notifications.cancel(context, Notifications.ID_ALARM)
        SmartAlarmScheduler(context).cancel()
        prefs(context).snoozeUntil = 0L
        TrackingState.update { it.copy(ringing = false, alarmAt = null) }
        if (!TrackingState.status.value.running) {
            runCatching { SleepTrackingService.start(context, null) }
        }
    }

    /** Arrête la sonnerie et termine la nuit (analyse + récompenses). */
    fun dismiss(context: Context) {
        AlarmSound.stop()
        GentleAlarm.stop()
        Notifications.cancel(context, Notifications.ID_ALARM)
        SmartAlarmScheduler(context).cancel()
        prefs(context).snoozeUntil = 0L
        AlarmSync.markMorningHandled(context)
        TrackingState.update { it.copy(ringing = false) }
        if (TrackingState.status.value.running) {
            context.startService(SleepTrackingService.stopIntent(context))
        } else {
            AlarmSync.request(context) // prochain réveil (demain)
        }
    }
}
