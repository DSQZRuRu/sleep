package com.somnia.tracking

import android.content.Context
import com.somnia.SomniaApp
import com.somnia.alarm.AlarmStore
import com.somnia.domain.sleep.EpochGaps

/**
 * Certains téléphones tuent le suivi en pleine nuit sans le relancer. En ouvrant l'app ou en arrêtant le réveil,
 * la nuit restée ouverte reprend si elle n'est pas finie, sinon elle est analysée.
 */
object NightRecovery {
    suspend fun run(context: Context) {
        val app = context.applicationContext as SomniaApp
        val c = app.container
        if (TrackingState.status.value.let { it.running || it.ringing }) return
        val now = System.currentTimeMillis()
        val store = AlarmStore(app)
        if (store.snoozeUntil > now) return // « encore 9 min » : la nuit n'est pas finie
        val open = c.sleepRepository.openSession() ?: return
        val lastSeen = c.sleepRepository.lastEpochs(open.id, 1).firstOrNull()?.timestamp ?: open.startTime
        val target = open.alarmTargetTime
        val rung = target != null && target <= now && store.settled(target)
        when {
            // Levé avec le réveil : la nuit va jusqu'à la sonnerie, même si le suivi s'était arrêté avant.
            rung -> c.nightProcessor.closeStaleNight(0L, end = target)
            now - lastSeen > EpochGaps.MAX_MIN * 60_000L || open.isNap -> c.nightProcessor.closeStaleNight(0L)
            else -> SleepTrackingService.resume(app)
        }
    }
}
