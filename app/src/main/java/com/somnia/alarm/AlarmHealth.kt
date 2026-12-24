package com.somnia.alarm

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import com.somnia.ui.permissions.PermissionIntents
import com.somnia.ui.permissions.PermissionStatus

/** Vérifie tout ce qui peut empêcher le réveil de sonner, avec le moyen de le corriger. */
object AlarmHealth {
    enum class Issue(val title: String, val why: String) {
        NOTIFICATIONS("Notifications bloquées", "Sans elles, le réveil ne peut pas s'afficher."),
        CHANNEL("Catégorie « Réveil » coupée", "Il sonnera, mais sans s'afficher sur l'écran."),
        EXACT("Alarmes exactes refusées", "Le réveil pourrait sonner en retard."),
        VOLUME("Volume des alarmes presque à zéro", "Le réveil sonnerait sans que vous l'entendiez."),
        BATTERY("Batterie restreinte pour Somnia", "Certains téléphones arrêtent alors le suivi de la nuit."),
        SILENCE("« Ne pas déranger » en silence total", "Ce mode coupe aussi les alarmes."),
        FULL_SCREEN("Réveil en plein écran refusé", "Il sonnera, mais sans s'afficher sur l'écran verrouillé."),
    }

    /** Part minimale du volume maximal des alarmes. */
    private const val MIN_VOLUME = 0.2f
    private const val FIXED_VOLUME = 0.7f

    fun issues(c: Context): List<Issue> {
        val nm = c.getSystemService(NotificationManager::class.java)
        val audio = c.getSystemService(AudioManager::class.java)
        return buildList {
            if (!PermissionStatus.notifications(c) || !nm.areNotificationsEnabled()) add(Issue.NOTIFICATIONS)
            else if (blockedChannel(nm) != null) add(Issue.CHANNEL)
            if (!PermissionStatus.exactAlarms(c)) add(Issue.EXACT)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (max > 0 && audio.getStreamVolume(AudioManager.STREAM_ALARM) < max * MIN_VOLUME) add(Issue.VOLUME)
            if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE) add(Issue.SILENCE)
            if (!PermissionStatus.fullScreen(c)) add(Issue.FULL_SCREEN)
            // Restriction explicite seulement : le réglage par défaut d'Android convient.
            if (android.os.Build.VERSION.SDK_INT >= 28 &&
                c.getSystemService(android.app.ActivityManager::class.java).isBackgroundRestricted) add(Issue.BATTERY)
        }
    }

    /** En dessous, une nuit de suivi peut vider la batterie, et un téléphone éteint ne sonne pas. */
    const val LOW_BATTERY = 25

    /** Pourcentage restant s'il est trop bas pour la nuit et que le téléphone n'est pas branché, sinon `null`. */
    fun lowBattery(c: Context): Int? {
        val bm = c.getSystemService(android.os.BatteryManager::class.java) ?: return null
        if (bm.isCharging) return null
        return isLow(bm.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY))
    }

    /** Une valeur nulle ou négative veut dire que l'appareil ne sait pas répondre. */
    internal fun isLow(pct: Int): Int? = pct.takeIf { it in 1..LOW_BATTERY }

    private fun blockedChannel(nm: NotificationManager): String? =
        listOf(Notifications.CHANNEL_ALARM_SOFT)
            .firstOrNull { (nm.getNotificationChannel(it)?.importance ?: return@firstOrNull false) < NotificationManager.IMPORTANCE_DEFAULT }

    /** Corrige directement (volume) ou ouvre le bon écran de réglages. */
    fun fix(c: Context, issue: Issue) {
        val appNotifications = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)
        val intent = when (issue) {
            Issue.NOTIFICATIONS -> appNotifications
            Issue.CHANNEL -> blockedChannel(c.getSystemService(NotificationManager::class.java))?.let {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName).putExtra(Settings.EXTRA_CHANNEL_ID, it)
            } ?: appNotifications
            Issue.EXACT -> PermissionIntents.exactAlarms(c)
            Issue.BATTERY -> PermissionIntents.appDetails(c)
            Issue.FULL_SCREEN -> PermissionIntents.fullScreen(c)
            Issue.SILENCE -> Intent("android.settings.ZEN_MODE_SETTINGS")
            Issue.VOLUME -> {
                val audio = c.getSystemService(AudioManager::class.java)
                val target = (audio.getStreamMaxVolume(AudioManager.STREAM_ALARM) * FIXED_VOLUME).toInt().coerceAtLeast(1)
                val done = runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, AudioManager.FLAG_SHOW_UI) }.isSuccess
                if (done) return
                Intent(Settings.ACTION_SOUND_SETTINGS)
            }
        } ?: return
        runCatching { c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { c.startActivity(PermissionIntents.appDetails(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }
}
