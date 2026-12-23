package com.somnia.alarm

import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.somnia.tracking.TrackingState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Garde Somnia en vie tant que le réveil sonne, quand le suivi de la nuit ne tourne pas. */
class AlarmRingService : LifecycleService() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        val ok = runCatching {
            ServiceCompat.startForeground(this, Notifications.ID_ALARM, Notifications.alarm(this), type)
        }.isSuccess
        if (!ok) { AlarmController.fallback(this); stopSelf(); return START_NOT_STICKY }
        // Processus arrêté pendant la sonnerie puis relancé par Android : on reprend la sonnerie.
        if (flags and START_FLAG_REDELIVERY != 0 && !TrackingState.status.value.ringing) AlarmController.resumeRinging(this)
        lifecycleScope.launch {
            TrackingState.status.first { !it.ringing }
            ServiceCompat.stopForeground(this@AlarmRingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        return START_REDELIVER_INTENT
    }

    companion object {
        /** Faux si Android refuse le démarrage (alarmes exactes non autorisées, par exemple). */
        fun start(context: Context): Boolean = runCatching {
            ContextCompat.startForegroundService(context, Intent(context, AlarmRingService::class.java))
        }.isSuccess
    }
}
