package com.somnia.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Téléphone redémarré, pas encore déverrouillé : AlarmManager a tout oublié, on remet le réveil. */
class AlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        val store = AlarmStore(context)
        val now = System.currentTimeMillis()
        val at = store.next
        when {
            at > now -> SmartAlarmScheduler(context).schedule(at)
            // L'heure est passée pendant le redémarrage : mieux vaut sonner en retard que pas du tout.
            at > now - LATE_MS -> SmartAlarmScheduler(context).schedule(now + 3_000L)
        }
    }

    companion object { const val LATE_MS = 45 * 60_000L }
}
