package com.somnia.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.somnia.alarm.SmartAlarmScheduler
import com.somnia.data.repository.NightPlanner
import com.somnia.data.repository.ProfileRepository

/**
 * Programme les rappels du soir avec AlarmManager :
 *  - le rappel à l'heure du coucher (moins le décalage choisi) ;
 *  - le début de la surveillance de l'écran, 30 min avant le coucher, pendant 2 h 30.
 */
class ReminderScheduler(
    private val context: Context,
    private val prefs: ReminderPrefs,
    private val profiles: ProfileRepository,
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun reschedule() {
        val s = prefs.settings.value
        val p = profiles.get()
        if (s.weeklyRecap && p.onboardingDone) setExact(nextSundayEvening(), REQ_WEEKLY, ReminderReceiver.ACTION_WEEKLY)
        else cancel(REQ_WEEKLY, ReminderReceiver.ACTION_WEEKLY)
        // Bilan du mois : le 1er à 10 h (même réglage que le bilan de la semaine).
        if (s.weeklyRecap && p.onboardingDone) setExact(nextMonthStart(), REQ_MONTHLY, ReminderReceiver.ACTION_MONTHLY)
        else cancel(REQ_MONTHLY, ReminderReceiver.ACTION_MONTHLY)

        if (!p.onboardingDone) {
            cancel(REQ_CAFFEINE, ReminderReceiver.ACTION_CAFFEINE)
            cancel(REQ_WINDDOWN, ReminderReceiver.ACTION_WINDDOWN)
            cancel(REQ_BEDTIME, ReminderReceiver.ACTION_BEDTIME)
            cancel(REQ_WATCH_START, ReminderReceiver.ACTION_WATCH_START)
            stopWatch()
            return
        }
        val bed = ProfileRepository.idealBedtime(p)

        // Hygiène du sommeil : dernier café (8 h avant) et début du ralentissement (1 h avant).
        if (s.caffeineReminder) setExact(NightPlanner.nextOccurrence(bed - CAFFEINE_BEFORE_MIN), REQ_CAFFEINE, ReminderReceiver.ACTION_CAFFEINE)
        else cancel(REQ_CAFFEINE, ReminderReceiver.ACTION_CAFFEINE)
        if (s.windDownReminder) setExact(NightPlanner.nextOccurrence(bed - WINDDOWN_BEFORE_MIN), REQ_WINDDOWN, ReminderReceiver.ACTION_WINDDOWN)
        else cancel(REQ_WINDDOWN, ReminderReceiver.ACTION_WINDDOWN)

        if (s.bedtimeEnabled) {
            setExact(NightPlanner.nextOccurrence(bed - s.offsetMin), REQ_BEDTIME, ReminderReceiver.ACTION_BEDTIME)
        } else {
            cancel(REQ_BEDTIME, ReminderReceiver.ACTION_BEDTIME)
        }

        // Suivi automatique : 30 min avant le coucher, et/ou dès le branchement à partir de 3 h avant.
        if (s.autoAtBedtime) setExact(NightPlanner.nextOccurrence(bed - AUTO_BEFORE_BED_MIN), REQ_AUTO, ReminderReceiver.ACTION_AUTO_START)
        else cancel(REQ_AUTO, ReminderReceiver.ACTION_AUTO_START)
        if (s.autoOnCharge) {
            val next = NightPlanner.nextOccurrence(bed - CHARGE_WATCH_BEFORE_MIN)
            setExact(next, REQ_CHARGE_START, ReminderReceiver.ACTION_CHARGE_WATCH_START)
            val tonight = next - DAY_MS
            val now = System.currentTimeMillis()
            if (now in tonight until tonight + CHARGE_WATCH_DURATION_MS && prefs.chargeWatchUntil < now) {
                startChargeWatch(tonight + CHARGE_WATCH_DURATION_MS)
            }
        } else {
            cancel(REQ_CHARGE_START, ReminderReceiver.ACTION_CHARGE_WATCH_START)
            stopChargeWatch()
        }

        if (s.smartEnabled) {
            val nextStart = NightPlanner.nextOccurrence(bed - WATCH_BEFORE_MIN)
            setExact(nextStart, REQ_WATCH_START, ReminderReceiver.ACTION_WATCH_START)
            // Si l'on est déjà dans la fenêtre de ce soir, la surveillance démarre tout de suite.
            val tonightStart = nextStart - DAY_MS
            val now = System.currentTimeMillis()
            if (now in tonightStart until tonightStart + WATCH_DURATION_MS && prefs.watchUntil < now) {
                startWatch(tonightStart + WATCH_DURATION_MS)
            }
        } else {
            cancel(REQ_WATCH_START, ReminderReceiver.ACTION_WATCH_START)
            stopWatch()
        }
    }

    /** Prochain 1er du mois à 10 h (heure locale). */
    private fun nextMonthStart(): Long {
        val now = java.time.ZonedDateTime.now(com.somnia.data.repository.Clock.zone())
        var t = now.withDayOfMonth(1).withHour(10).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusMonths(1)
        return t.toInstant().toEpochMilli()
    }

    /** Prochain dimanche à 19 h (heure locale). */
    private fun nextSundayEvening(): Long {
        val now = java.time.ZonedDateTime.now(com.somnia.data.repository.Clock.zone())
        var t = now.with(java.time.temporal.TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SUNDAY))
            .withHour(19).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusWeeks(1)
        return t.toInstant().toEpochMilli()
    }

    fun startChargeWatch(until: Long) {
        prefs.chargeWatchUntil = until
        scheduleChargePoll(0)
    }

    fun stopChargeWatch() {
        prefs.chargeWatchUntil = 0L
        cancel(REQ_CHARGE_POLL, ReminderReceiver.ACTION_CHARGE_POLL)
    }

    fun scheduleChargePoll(delayMs: Long = CHARGE_POLL_MS) =
        setExact(System.currentTimeMillis() + delayMs, REQ_CHARGE_POLL, ReminderReceiver.ACTION_CHARGE_POLL)

    fun startWatch(until: Long) {
        prefs.watchUntil = until
        prefs.lastPollScreenOff = false
        schedulePoll()
    }

    fun stopWatch() {
        prefs.watchUntil = 0L
        cancel(REQ_POLL, ReminderReceiver.ACTION_WATCH_POLL)
    }

    fun schedulePoll(delayMs: Long = POLL_INTERVAL_MS) =
        setExact(System.currentTimeMillis() + delayMs, REQ_POLL, ReminderReceiver.ACTION_WATCH_POLL)

    private fun pending(request: Int, action: String): PendingIntent = PendingIntent.getBroadcast(
        context, request,
        Intent(context, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun setExact(at: Long, request: Int, action: String) {
        val pi = pending(request, action)
        if (SmartAlarmScheduler(context).canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancel(request: Int, action: String) = alarmManager.cancel(pending(request, action))

    companion object {
        private const val REQ_BEDTIME = 50
        private const val REQ_WATCH_START = 51
        private const val REQ_POLL = 52
        private const val REQ_WEEKLY = 53
        private const val REQ_AUTO = 54
        private const val REQ_CHARGE_START = 55
        private const val REQ_CHARGE_POLL = 56
        private const val REQ_CAFFEINE = 57
        private const val REQ_WINDDOWN = 58
        private const val REQ_MONTHLY = 59
        const val CAFFEINE_BEFORE_MIN = 6 * 60
        const val WINDDOWN_BEFORE_MIN = 60
        const val AUTO_BEFORE_BED_MIN = 30
        const val CHARGE_WATCH_BEFORE_MIN = 180
        const val CHARGE_WATCH_DURATION_MS = 7 * 3_600_000L
        const val CHARGE_POLL_MS = 3 * 60_000L
        const val WATCH_BEFORE_MIN = 30
        const val WATCH_DURATION_MS = 150 * 60_000L
        const val POLL_INTERVAL_MS = 2 * 60_000L
        const val SCREEN_OFF_THRESHOLD_MS = 2 * 60_000L
        private const val DAY_MS = 24 * 3_600_000L
    }
}
