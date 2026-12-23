package com.somnia.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager

/**
 * Joue le réveil : carillon doux ou sonnerie. Sans réponse après quelques minutes, le carillon laisse
 * place à la sonnerie ; si la sonnerie du téléphone est illisible, le carillon la remplace à plein volume.
 */
object AlarmPlayer {
    private const val REINFORCE_MS = 3 * 60_000L
    private const val WAKE_MS = 60 * 60_000L
    private val handler = Handler(Looper.getMainLooper())
    private var wakeLock: PowerManager.WakeLock? = null

    fun start(context: Context, gentle: Boolean) {
        val app = context.applicationContext
        stop()
        wakeLock = app.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Somnia:alarm").apply { setReferenceCounted(false); acquire(WAKE_MS) }
        if (gentle) {
            GentleAlarm.start(app, onFailure = { handler.post { loud(app) } })
            handler.postDelayed({ loud(app) }, REINFORCE_MS)
        } else loud(app)
    }

    private fun loud(app: Context) {
        GentleAlarm.stop()
        if (AlarmSound.start(app)) GentleAlarm.vibrate(app, strong = true) else GentleAlarm.start(app, fullVolume = true)
    }

    fun stop() {
        handler.removeCallbacksAndMessages(null)
        AlarmSound.stop()
        GentleAlarm.stop()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }
}

/** Sonnerie d'alarme du téléphone, en boucle, sur le volume des alarmes. */
object AlarmSound {
    private var player: MediaPlayer? = null

    @Synchronized
    fun start(context: Context): Boolean {
        if (player != null) return true
        // D'abord le son choisi dans la catégorie « Réveil », puis ceux du téléphone.
        val candidates = listOfNotNull(
            Notifications.alarmChannelSound(context),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        ).distinct()
        for (uri in candidates) {
            val p = MediaPlayer()
            val ok = runCatching {
                p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                p.setDataSource(context.applicationContext, uri)
                p.isLooping = true
                p.prepare()
                p.start()
            }.isSuccess
            if (ok) { player = p; return true }
            p.release()
        }
        return false
    }

    @Synchronized
    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
    }
}
