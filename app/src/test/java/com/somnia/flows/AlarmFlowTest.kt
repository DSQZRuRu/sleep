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
