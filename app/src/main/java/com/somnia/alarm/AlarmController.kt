package com.somnia.alarm

import android.content.Context
import com.somnia.SomniaApp
import com.somnia.tracking.SleepTrackingService
import com.somnia.tracking.TrackingState

/**
 * Point d'entrée unique pour faire sonner, répéter ou arrêter le réveil.
 * Peut être appelé avant le premier déverrouillage du téléphone : les réglages et la base sont
 * alors illisibles, seul [AlarmStore] est disponible.
 */
object AlarmController {

    /** @param test essai depuis les réglages : ne touche ni au vrai réveil ni à la nuit en cours. */
    fun ring(context: Context, test: Boolean = false) {
        var already = false
        TrackingState.update {
            // Un vrai réveil prend le relais d'un essai en cours.
            already = it.ringing && !(it.test && !test)
            if (already) it else it.copy(ringing = true, test = test)
        }
        if (already) return
        com.somnia.sound.Soundscape.stop()
        if (!test) {
            SmartAlarmScheduler(context).cancel()
            AlarmStore(context).lastRang = System.currentTimeMillis()
        }
        play(context)
    }

    /** Android a relancé le processus pendant la sonnerie. */
    fun resumeRinging(context: Context) {
        TrackingState.update { it.copy(ringing = true, test = false) }
        AlarmPlayer.start(context, gentle(context))
    }

    private fun gentle(context: Context) =
        !AlarmStore.unlocked(context) || container(context).reminderPrefs.settings.value.gentleAlarm

    private fun play(context: Context) {
        AlarmPlayer.start(context, gentle(context))
        if (TrackingState.status.value.running) {
            // Le service de suivi garde déjà le processus en vie.
            Notifications.post(context, Notifications.ID_ALARM, Notifications.alarm(context))
        } else if (!AlarmRingService.start(context)) {
            fallback(context)
        }
    }

    /** Pas de service possible : la sonnerie est confiée au système, qui survit à l'arrêt de Somnia. */
    fun fallback(context: Context) {
        val systemRings = !Notifications.alarmChannelSilent(context) &&
            Notifications.post(context, Notifications.ID_ALARM, Notifications.alarm(context, systemSound = true))
        if (systemRings) AlarmPlayer.stop()
    }

    private fun container(context: Context) = (context.applicationContext as SomniaApp).container

    private fun silence(context: Context) {
        AlarmPlayer.stop()
        Notifications.cancel(context, Notifications.ID_ALARM)
    }

    /** Fin d'un essai : on coupe le son, rien d'autre ne change. */
    private fun endTest(context: Context): Boolean {
        if (!TrackingState.status.value.test) return false
        silence(context)
        TrackingState.update { it.copy(ringing = false, test = false) }
        return true
    }

    fun snooze(context: Context) {
        if (endTest(context)) return
        silence(context)
        val until = System.currentTimeMillis() + SmartAlarmScheduler.SNOOZE_MIN * 60_000L
        AlarmStore(context).snoozeUntil = until
        SmartAlarmScheduler(context).schedule(until)
        TrackingState.update { it.copy(ringing = false, alarmAt = if (it.running) until else it.alarmAt) }
    }

    /**
     * « Je me rendors » (réveil oublié) : la sonnerie s'arrête mais la nuit continue,
     * sans nouvelle sonnerie. Si le suivi n'était pas lancé, il repart : la nouvelle partie
     * sera regroupée avec la précédente le matin.
     */
    fun backToSleep(context: Context) {
        if (endTest(context)) return
        silence(context)
        SmartAlarmScheduler(context).cancel()
        AlarmStore(context).snoozeUntil = 0L
        val unlocked = AlarmStore.unlocked(context)
        if (unlocked && TrackingState.status.value.napMinutes == null) AlarmSync.markMorningHandled(context)
        TrackingState.update { it.copy(ringing = false, alarmAt = null) }
        if (unlocked && !TrackingState.status.value.running) {
            runCatching { SleepTrackingService.start(context, null) }
        }
    }

    /** Arrête la sonnerie et termine la nuit (analyse + récompenses). */
    fun dismiss(context: Context) {
        if (endTest(context)) return
        silence(context)
        SmartAlarmScheduler(context).cancel()
        AlarmStore(context).snoozeUntil = 0L
        val status = TrackingState.status.value
        val unlocked = AlarmStore.unlocked(context)
        // Une sieste ne dispense jamais du réveil du matin.
        if (unlocked && status.napMinutes == null) AlarmSync.markMorningHandled(context)
        TrackingState.update { it.copy(ringing = false) }
        if (status.running) {
            context.startService(SleepTrackingService.stopIntent(context))
        } else if (unlocked) {
            AlarmSync.request(context, recoverNight = true) // prochain réveil (demain)
        }
    }
}
