package com.somnia

import android.content.Context
import com.somnia.alarm.SmartAlarmScheduler
import com.somnia.data.backup.BackupManager
import com.somnia.data.db.SomniaDatabase
import com.somnia.data.repository.GamePrefs
import com.somnia.data.repository.GameRepository
import com.somnia.data.repository.NightProcessor
import com.somnia.data.repository.ProfileRepository
import com.somnia.data.repository.SleepRepository
import com.somnia.reminders.ReminderPrefs
import com.somnia.reminders.ReminderScheduler
import com.somnia.tracking.PhoneUsageDetector

/** Injection de dépendances manuelle : un seul graphe d'objets pour toute l'app. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: SomniaDatabase = SomniaDatabase.create(appContext)
    val sleepRepository = SleepRepository(database.sleepDao())
    val profileRepository = ProfileRepository(database.profileDao())
    val gamePrefs = GamePrefs(appContext)
    val gameRepository = GameRepository(database)
    val teaPrefs = com.somnia.data.repository.TeaPrefs(appContext)
    val tracksPrefs = com.somnia.data.repository.TracksPrefs(appContext)
    val alarmScheduler = SmartAlarmScheduler(appContext)
    val usageDetector = PhoneUsageDetector(appContext)
    val reminderPrefs = ReminderPrefs(appContext)
    val backupManager = BackupManager(appContext, database)
    val nightProcessor = NightProcessor(
        database, { gamePrefs.activeEvent() }, { reminderPrefs.morningLightDay }, { usageDetector.sleepGapBefore(it) },
        { reminderPrefs.isExceptional(it) }, { teaPrefs.state.value.brews[it] },
        { tracksPrefs.followed.value[it] }, { reminderPrefs.riseTrimmed = it },
    )
    val reminderScheduler = ReminderScheduler(appContext, reminderPrefs, profileRepository)
}
