package com.somnia

import android.app.Application
import com.somnia.alarm.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SomniaApp : Application() {
    /** Créé au premier accès : la base et les réglages sont illisibles avant le premier déverrouillage. */
    val container: AppContainer by lazy { AppContainer(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        // Tests d'interface (Robolectric) : pas de tâches de fond ni d'alarmes.
        if (android.os.Build.FINGERPRINT == "robolectric") return
        if (com.somnia.alarm.AlarmStore.unlocked(this)) startBackgroundWork()
        else registerReceiver(
            object : android.content.BroadcastReceiver() {
                override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
                    unregisterReceiver(this)
                    startBackgroundWork()
                }
            },
            android.content.IntentFilter(android.content.Intent.ACTION_USER_UNLOCKED),
        )
    }

    private fun startBackgroundWork() {
        // Sauvegarde quotidienne dans Téléchargements/Somnia (survit à une désinstallation).
        appScope.launch {
            if (container.profileRepository.get().onboardingDone) container.backupManager.autoBackup()
        }
        // Nouvelle règle de série (régularité par rapport à l'heure habituelle) : recalcul une fois.
        appScope.launch {
            val prefs = getSharedPreferences("migrations", MODE_PRIVATE)
            if (!prefs.getBoolean("streak_rules_v2", false)) {
                runCatching { container.nightProcessor.recomputeStreak() }
                prefs.edit().putBoolean("streak_rules_v2", true).apply()
            }
        }
        // Sommeil profond mieux estimé, puis durée de cycle réapprise : une fois (et après une restauration).
        appScope.launch {
            val prefs = getSharedPreferences("migrations", MODE_PRIVATE)
            if (!prefs.getBoolean("deep_v2", false)) {
                runCatching { container.nightProcessor.remeasureDeep(); container.nightProcessor.relearnCycle() }
                    .onSuccess { prefs.edit().putBoolean("deep_v2", true).apply() }
            }
        }
        // Le widget suit l'état du suivi (nuit en cours ou non).
        appScope.launch {
            com.somnia.tracking.TrackingState.status.collectLatest { com.somnia.widget.SomniaWidget.refresh(this@SomniaApp) }
        }
        // Réveil de secours : toujours programmé à l'heure de lever, suivi lancé ou non.
        appScope.launch {
            val prefs = container.reminderPrefs
            kotlinx.coroutines.flow.combine(
                container.profileRepository.profile, prefs.alarmOverride, prefs.alarmDays, prefs.exceptionalDays,
                com.somnia.tracking.TrackingState.status.map { it.running || it.ringing }.distinctUntilChanged(),
            ) { p, o, d, e, busy -> listOf(p.targetWakeMin, p.onboardingDone, o, d, e, busy) }
                .distinctUntilChanged()
                .collectLatest {
                    com.somnia.alarm.AlarmSync.sync(this@SomniaApp)
                    com.somnia.widget.SomniaWidget.refresh(this@SomniaApp)
                }
        }
        // Reprogramme les rappels dès que le profil (heure de coucher) ou leurs réglages changent.
        appScope.launch {
            combine(container.profileRepository.profile, container.reminderPrefs.settings) { p, s -> p to s }
                .collectLatest {
                    container.reminderScheduler.reschedule()
                    com.somnia.widget.SomniaWidget.refresh(this@SomniaApp)
                }
        }
    }
}
