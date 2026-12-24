package com.somnia.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.somnia.MainActivity
import com.somnia.R
import com.somnia.tracking.SleepTrackingService
import java.text.DateFormat
import java.util.Date

object Notifications {
    const val CHANNEL_TRACKING = "tracking"
    const val CHANNEL_ALARM = "alarm_v1"
    const val CHANNEL_INFO = "info"
    const val CHANNEL_ALARM_SOFT = "alarm_soft"
    const val CHANNEL_REMINDER = "reminder"
    const val CHANNEL_REMINDER_LOUD = "reminder_loud"

    const val ID_TRACKING = 1
    const val ID_ALARM = 2
    const val ID_NIGHT_READY = 3
    const val ID_REMINDER = 4
    const val ID_TEST = 5
    const val ID_WEEKLY = 6
    const val ID_HABIT = 7
    const val ID_MONTHLY = 8

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TRACKING, "Suivi de la nuit", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notification discrète pendant que Somnia veille sur votre sommeil"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM, "Réveil · sonnerie", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Sonnerie du réveil intelligent"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 900)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALARM_SOFT, "Réveil · affichage", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Affiche le réveil à l'écran ; le son est joué par Somnia"
                setSound(null, null)
                enableVibration(false)
                setBypassDnd(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_INFO, "Récompenses du matin", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER, "Rappels du coucher", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rappel pour lancer le suivi de la nuit (respecte le mode vibreur)"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDER_LOUD, "Rappels du coucher (même en vibreur)", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rappel joué sur le volume des alarmes : il sonne même en mode vibreur"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                enableVibration(true)
            }
        )
    }

    /**
     * Rappel de lancer le suivi. [smart] : déclenché parce que l'écran s'est éteint
     * vers l'heure du coucher sans suivi en cours.
     */
    fun bedtimeReminder(context: Context, smart: Boolean, loud: Boolean): Notification {
        val start = PendingIntent.getForegroundService(
            context, 40, SleepTrackingService.startWithDefaultAlarmIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val battery = AlarmHealth.lowBattery(context)
        val text = if (battery != null) "Batterie à $battery % : branchez le téléphone, éteint il ne pourrait pas vous réveiller."
        else if (smart) "L'écran est éteint mais le suivi n'est pas lancé. Brumi vous attend !"
        else "Pensez à lancer le suivi de votre nuit dans Somnia."
        return NotificationCompat.Builder(context, if (loud) CHANNEL_REMINDER_LOUD else CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(if (smart) "Vous allez dormir ? 🌙" else "C'est l'heure de se coucher 🌙")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, com.somnia.ui.navigation.PendingNav.RITUAL))
            .addAction(0, "Lancer le suivi", start)
            .addAction(0, "Rituel du soir", openAppIntent(context, com.somnia.ui.navigation.PendingNav.RITUAL))
            .build()
    }

    fun test(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_REMINDER)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Notification de test ✓")
            .setContentText("Les notifications de Somnia fonctionnent.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()

    private fun openAppIntent(context: Context, open: String? = null): PendingIntent = PendingIntent.getActivity(
        context, 10 + (open?.hashCode()?.and(0xFF) ?: 0),
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply { open?.let { putExtra(com.somnia.ui.navigation.PendingNav.EXTRA_OPEN, it) } },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun monthlyRecap(context: Context, month: java.time.LocalDate, nights: Int): Notification {
        val name = month.month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, java.util.Locale.FRENCH)
        return NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("🗓 Votre mois de $name en Somnia")
            .setContentText("$nights nuits suivies : découvrez votre titre du mois et ce qui vous a réussi (Stats › 30 jours).")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, com.somnia.ui.navigation.PendingNav.STATS))
            .build()
    }

    fun caffeineCutoff(context: Context, bedMin: Int): Notification =
        NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("☕ Dernier café de la journée")
            .setContentText("Coucher idéal à ${com.somnia.domain.sleep.TimeMath.format(bedMin)} : la caféine agit encore des heures. Passez au déca ou à une tisane.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Coucher idéal à ${com.somnia.domain.sleep.TimeMath.format(bedMin)}. La caféine (café, thé, cola, boissons énergisantes) " +
                    "prise 6 h avant le coucher réduit encore le sommeil d'environ une heure, même si l'on s'endort. Passez au déca ou à une tisane."))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, null))
            .build()

    fun windDown(context: Context, bedMin: Int): Notification =
        NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("🌙 On ralentit doucement")
            .setContentText("Coucher vers ${com.somnia.domain.sleep.TimeMath.format(bedMin)} : lumière tamisée, écrans de côté, et le rituel de Brumi ?")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, com.somnia.ui.navigation.PendingNav.RITUAL))
            .build()

    fun weeklyRecap(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Votre bilan de la semaine est prêt ✦")
            .setContentText("Nuits, régularité, créatures rencontrées : voyez comment s'est passée votre semaine.")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, com.somnia.ui.navigation.PendingNav.RECAP))
            .build()

    fun tracking(context: Context, alarmAt: Long?, micActive: Boolean, auto: Boolean = false): Notification {
        val stop = PendingIntent.getService(
            context, 11, SleepTrackingService.stopIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmText = alarmAt?.let { "Réveil intelligent avant ${DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it))}" }
            ?: "Sans réveil"
        return NotificationCompat.Builder(context, CHANNEL_TRACKING)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle(if (auto) "Somnia attend que vous dormiez ☾" else "Somnia veille sur votre nuit")
            .setContentText(if (micActive) "$alarmText · micro actif (rien n'est enregistré)" else alarmText)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openAppIntent(context))
            .apply {
                if (auto) {
                    val cancel = PendingIntent.getService(
                        context, 12, SleepTrackingService.cancelIntent(context),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    setContentText("Suivi automatique : la nuit commencera quand vous lâcherez le téléphone.")
                    addAction(0, "Pas ce soir", cancel)
                }
            }
            .apply {
                if (alarmAt != null) {
                    val skip = PendingIntent.getService(
                        context, 13, SleepTrackingService.skipAlarmIntent(context),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    addAction(0, "Pas de réveil demain", skip)
                }
            }
            .addAction(0, "Terminer la nuit", stop)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    /** @param systemSound la notification sonne elle-même (repli) ; sinon Somnia joue le son. */
    fun alarm(context: Context, systemSound: Boolean = false): Notification {
        val fullScreen = PendingIntent.getActivity(
            context, 20,
            Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val dismiss = PendingIntent.getBroadcast(
            context, 21, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_DISMISS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val snooze = PendingIntent.getBroadcast(
            context, 22, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_SNOOZE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val backToSleep = PendingIntent.getBroadcast(
            context, 23, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_BACK_TO_SLEEP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, if (systemSound) CHANNEL_ALARM else CHANNEL_ALARM_SOFT)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Bonjour !")
            .setContentText(if (com.somnia.tracking.TrackingState.status.value.test) "Essai du réveil" else "C'est l'heure de vous lever en douceur.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, "Je me lève", dismiss)
            .addAction(0, "Encore 9 min", snooze)
            .addAction(0, "Je me rendors", backToSleep)
            .build()
        if (systemSound) n.flags = n.flags or Notification.FLAG_INSISTENT
        return n
    }

    fun nightReady(context: Context): Notification =
        NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Votre nuit est analysée")
            .setContentText("Brumi et les créatures du rêve vous attendent ✨")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()

    fun napDone(context: Context, sleptMin: Int): Notification =
        NotificationCompat.Builder(context, CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_moon)
            .setContentTitle("Sieste terminée ✦")
            .setContentText(if (sleptMin > 0) "Environ $sleptMin min de sommeil léger : de quoi repartir en forme." else "Un moment de repos, c'est déjà bien.")
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Sonnerie choisie par l'utilisateur dans la catégorie « Réveil » (null = aucune). */
    fun alarmChannelSound(context: Context): android.net.Uri? =
        context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL_ALARM)?.sound

    /** Vrai si la catégorie « Réveil » ne produirait aucun son (désactivée, muette ou sans sonnerie). */
    fun alarmChannelSilent(context: Context): Boolean {
        val c = context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL_ALARM) ?: return true
        return c.importance < NotificationManager.IMPORTANCE_DEFAULT || c.sound == null
    }

    @Suppress("MissingPermission")
    fun post(context: Context, id: Int, notification: Notification): Boolean {
        if (!canPost(context)) return false
        return try {
            NotificationManagerCompat.from(context).notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context, id: Int) = NotificationManagerCompat.from(context).cancel(id)
}
