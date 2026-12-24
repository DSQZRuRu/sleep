package com.somnia.flows

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.somnia.SomniaApp
import com.somnia.alarm.AlarmBootReceiver
import com.somnia.alarm.AlarmController
import com.somnia.alarm.AlarmReceiver
import com.somnia.alarm.AlarmRingService
import com.somnia.alarm.AlarmStore
import com.somnia.alarm.AlarmSync
import com.somnia.alarm.SmartAlarmScheduler
import com.somnia.data.db.ProfileEntity
import com.somnia.tracking.SleepTrackingService
import com.somnia.tracking.TrackingState
import com.somnia.tracking.TrackingStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Parcours complets du réveil sur un Android simulé : ce qui sonne, quand, et ce qui reste programmé. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AlarmFlowTest {
    private val app get() = ApplicationProvider.getApplicationContext<SomniaApp>()
    private val store get() = AlarmStore(app)
    private val alarms get() = shadowOf(app.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
    private val scheduler get() = SmartAlarmScheduler(app)
    private fun now() = System.currentTimeMillis()

    @Before fun before() { TrackingState.set(TrackingStatus()) }
    @After fun after() { AlarmController.dismiss(app); TrackingState.set(TrackingStatus()) }

    private fun waitFor(what: String, cond: () -> Boolean) {
        repeat(100) { shadowOf(Looper.getMainLooper()).idle(); if (cond()) return; Thread.sleep(50) }
        throw AssertionError("délai dépassé : $what")
    }

    private fun fire(action: String) = AlarmReceiver().onReceive(app, Intent(action))

    @Test fun deadlineRingsInAForegroundService() {
        fire(AlarmReceiver.ACTION_DEADLINE)
        assertTrue(TrackingState.status.value.ringing)
        assertEquals(AlarmRingService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
    }

    @Test fun testNeverTouchesTheRealAlarm() {
        val real = now() + 5 * 3_600_000L
        scheduler.schedule(real)
        scheduler.scheduleTest(now() + 10_000L)
        assertEquals(2, alarms.scheduledAlarms.size)
        fire(AlarmReceiver.ACTION_TEST)
        assertTrue(TrackingState.status.value.ringing)
        AlarmController.dismiss(app)
        assertFalse(TrackingState.status.value.ringing)
        assertEquals(real, store.next)
        assertEquals(0L, store.handledUntil)
        assertTrue(alarms.scheduledAlarms.any { it.triggerAtMs == real })
    }

    @Test fun realAlarmTakesOverARunningTest() {
        fire(AlarmReceiver.ACTION_TEST)
        fire(AlarmReceiver.ACTION_DEADLINE)
        assertTrue(TrackingState.status.value.ringing)
        assertFalse(TrackingState.status.value.test)
    }

    @Test fun rebootBeforeUnlockRestoresTheAlarm() {
        val real = now() + 3_600_000L
        store.next = real
        AlarmBootReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertEquals(real, alarms.scheduledAlarms.single().triggerAtMs)
    }

    @Test fun alarmMissedDuringRebootRingsRightAway() {
        store.next = now() - 10 * 60_000L
        AlarmBootReceiver().onReceive(app, Intent(Intent.ACTION_LOCKED_BOOT_COMPLETED))
        assertTrue(alarms.scheduledAlarms.single().triggerAtMs - now() < 10_000L)
    }

    @Test fun snoozeSurvivesAReboot() = runBlocking {
        app.container.profileRepository.save(ProfileEntity(onboardingDone = true))
        fire(AlarmReceiver.ACTION_DEADLINE)
        AlarmController.snooze(app)
        val until = store.snoozeUntil
        assertTrue(until - now() in 8 * 60_000L..9 * 60_000L)
        AlarmSync.sync(app)
        assertEquals(until, store.next)
    }

    /** Sonnerie déclenchée par AlarmManager pendant le suivi, puis « encore 9 min » : pas de sonnerie immédiate. */
    @Test fun trackingServiceLearnsThatTheAlarmRang() {
        runBlocking { app.container.profileRepository.save(ProfileEntity(onboardingDone = true)) }
        val service = Robolectric.buildService(
            SleepTrackingService::class.java,
            Intent(app, SleepTrackingService::class.java).setAction(SleepTrackingService.ACTION_START)
                .putExtra(SleepTrackingService.EXTRA_ALARM_AT, now() + 40 * 60_000L),
        ).create().startCommand(0, 1).get()
        fun alarmAt() = SleepTrackingService::class.java.getDeclaredField("alarmAt").apply { isAccessible = true }.get(service)
        waitFor("suivi lancé") { TrackingState.status.value.running }
        assertNotNull(alarmAt())
        shadowOf(Looper.getMainLooper()).idle()
        fire(AlarmReceiver.ACTION_DEADLINE)
        waitFor("service prévenu") { alarmAt() == null }
        AlarmController.snooze(app)
        assertEquals(store.snoozeUntil, store.next)
        assertEquals(store.snoozeUntil, TrackingState.status.value.alarmAt)
    }

    private fun startService(alarm: Long?): SleepTrackingService {
        val intent = Intent(app, SleepTrackingService::class.java).setAction(SleepTrackingService.ACTION_START)
        if (alarm != null) intent.putExtra(SleepTrackingService.EXTRA_ALARM_AT, alarm)
        return Robolectric.buildService(SleepTrackingService::class.java, intent).create().startCommand(0, 1).get().also {
            waitFor("suivi lancé") { TrackingState.status.value.running }
        }
    }

    private fun wakeIn(hours: Long): Pair<ProfileEntity, Long> {
        val at = java.time.ZonedDateTime.now().plusHours(hours).truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
        return ProfileEntity(onboardingDone = true, targetWakeMin = at.hour * 60 + at.minute) to at.toInstant().toEpochMilli()
    }

    private suspend fun openNight(startedMinAgo: Long, alarm: Long, nap: Boolean = false) = app.container.sleepRepository.startSession(
        start = now() - startedMinAgo * 60_000L, micEnabled = false, alarmTarget = alarm, targetBed = 0, targetWake = 0, isNap = nap)

    /** Suivi tué par Android la veille : « Dormir » doit programmer l'heure choisie, pas celle de l'ancienne session. */
    @Test fun leftoverNightNeverImposesItsOldAlarm() {
        val (profile, wake) = wakeIn(5)
        runBlocking { app.container.profileRepository.save(profile); openNight(startedMinAgo = 600, alarm = now() + 2 * 3_600_000L) }
        startService(wake)
        assertEquals(wake, TrackingState.status.value.alarmAt)
        assertEquals(wake, store.next)
    }

    /** Une vieille sieste, au réveil déjà passé, ne doit pas priver la nuit de réveil. */
    @Test fun leftoverNapNeverSilencesTheNight() {
        val (profile, wake) = wakeIn(5)
        runBlocking { app.container.profileRepository.save(profile); openNight(startedMinAgo = 300, alarm = now() - 4 * 3_600_000L, nap = true) }
        startService(wake)
        assertEquals(wake, store.next)
        assertEquals(null, TrackingState.status.value.napMinutes)
    }

    /** Heure changée pendant que le suivi était arrêté : la reprise et le réveil de secours suivent la nouvelle. */
    @Test fun alarmChangedWhileTrackingWasDeadIsFollowed() {
        val (profile, wake) = wakeIn(5)
        val id = runBlocking {
            app.container.profileRepository.save(profile)
            openNight(startedMinAgo = 60, alarm = now() + 2 * 3_600_000L).also { AlarmSync.sync(app) }
        }
        assertEquals(wake, store.next)
        startService(null)
        assertEquals(id, TrackingState.status.value.sessionId)
        assertEquals(wake, TrackingState.status.value.alarmAt)
        assertEquals(wake, store.next)
    }

    /** Réveil arrêté pendant que le suivi était interrompu : la reprise ne le fait pas resonner. */
    @Test fun handledAlarmDoesNotRingAgainOnResume() {
        val (profile, _) = wakeIn(5)
        val target = now() - 5 * 60_000L
        runBlocking { app.container.profileRepository.save(profile); openNight(startedMinAgo = 400, alarm = target) }
        store.handledUntil = target
        startService(null)
        assertEquals(null, TrackingState.status.value.alarmAt)
        assertFalse(TrackingState.status.value.ringing)
    }

    @Test fun lowBatteryIsReportedOnlyWhenUnplugged() {
        val bm = shadowOf(app.getSystemService(Context.BATTERY_SERVICE) as android.os.BatteryManager)
        bm.setIsCharging(false)
        bm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 14)
        assertEquals(14, com.somnia.alarm.AlarmHealth.lowBattery(app))
        val text = com.somnia.alarm.Notifications.bedtimeReminder(app, smart = false, loud = false).extras.getCharSequence("android.text").toString()
        assertTrue(text, "14 %" in text)
        bm.setIsCharging(true)
        assertEquals(null, com.somnia.alarm.AlarmHealth.lowBattery(app))
        bm.setIsCharging(false)
        bm.setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 80)
        assertEquals(null, com.somnia.alarm.AlarmHealth.lowBattery(app))
    }
}
