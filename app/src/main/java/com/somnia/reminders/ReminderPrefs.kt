package com.somnia.reminders

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReminderSettings(
    /** Notification programmée à l'heure du coucher (moins [offsetMin]). */
    val bedtimeEnabled: Boolean = false,
    val offsetMin: Int = 15,
    /** Rappel si l'écran s'éteint vers l'heure du coucher sans suivi lancé. */
    val smartEnabled: Boolean = false,
    /** Joue les rappels sur le volume des alarmes (sonne même en mode vibreur). */
    val loud: Boolean = false,
    /** Notification du bilan, le dimanche soir. */
    val weeklyRecap: Boolean = true,
    /** Réveil doux (carillon progressif) plutôt que la sonnerie d'alarme du téléphone. */
    val gentleAlarm: Boolean = true,
    /** Envoyer les nuits vers Health Connect. */
    val healthConnect: Boolean = false,
    /** Suivi automatique : démarre 30 min avant le coucher idéal. */
    val autoAtBedtime: Boolean = true,
    /** Suivi automatique : démarre quand le téléphone est branché le soir. */
    val autoOnCharge: Boolean = true,
    /** Rappel « dernier café » 8 h avant le coucher idéal (la caféine agit 5 à 8 h). */
    val caffeineReminder: Boolean = false,
    /** Rappel « on ralentit » 1 h avant le coucher : lumière tamisée, écrans de côté. */
    val windDownReminder: Boolean = false,
)

/** Réglages des rappels et état de la surveillance, en SharedPreferences (lisibles depuis les receivers). */
class ReminderPrefs(context: Context) {
    private val sp = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<ReminderSettings> = _settings.asStateFlow()

    private fun read() = ReminderSettings(
        bedtimeEnabled = sp.getBoolean("bedtime", false),
        offsetMin = sp.getInt("offset", 15),
        smartEnabled = sp.getBoolean("smart", false),
        loud = sp.getBoolean("loud", false),
        weeklyRecap = sp.getBoolean("weekly", true),
        gentleAlarm = sp.getBoolean("gentle", true),
        healthConnect = sp.getBoolean("health_connect", false),
        autoAtBedtime = sp.getBoolean("auto_bedtime", true),
        autoOnCharge = sp.getBoolean("auto_charge", true),
        caffeineReminder = sp.getBoolean("caffeine", false),
        windDownReminder = sp.getBoolean("winddown", false),
    )

    fun update(transform: (ReminderSettings) -> ReminderSettings) {
        val s = transform(_settings.value)
        sp.edit()
            .putBoolean("bedtime", s.bedtimeEnabled)
            .putInt("offset", s.offsetMin)
            .putBoolean("smart", s.smartEnabled)
            .putBoolean("loud", s.loud)
            .putBoolean("weekly", s.weeklyRecap)
            .putBoolean("gentle", s.gentleAlarm)
            .putBoolean("health_connect", s.healthConnect)
            .putBoolean("auto_bedtime", s.autoAtBedtime)
            .putBoolean("auto_charge", s.autoOnCharge)
            .putBoolean("caffeine", s.caffeineReminder)
            .putBoolean("winddown", s.windDownReminder)
            .apply()
        _settings.value = s
    }

    /** Fin de la surveillance de l'écran pour ce soir (0 = inactive). */
    /** Fin de la répétition (« encore 9 min ») en cours : le réveil de secours ne doit pas l'écraser. */
    var snoozeUntil: Long
        get() = sp.getLong("snooze_until", 0L)
        set(v) { sp.edit().putLong("snooze_until", v).apply() }

    /** Soir (epochDay) dont le réveil du matin est déjà passé (nuit terminée ou réveil arrêté). */
    var alarmHandledEvening: Long
        get() = sp.getLong("alarm_handled_evening", -1L)
        set(v) { sp.edit().putLong("alarm_handled_evening", v).apply() }

    var watchUntil: Long
        get() = sp.getLong("watch_until", 0L)
        set(v) = sp.edit().putLong("watch_until", v).apply()

    /** L'écran était éteint lors de la vérification précédente (repli sans accès aux données d'utilisation). */
    var lastPollScreenOff: Boolean
        get() = sp.getBoolean("last_poll_off", false)
        set(v) = sp.edit().putBoolean("last_poll_off", v).apply()

    // ---------- Quêtes du jour ----------
    data class QuestState(
        val day: Long = -1,
        val claimed: Set<String> = emptySet(),
        val chest: Boolean = false,
        val brumiDay: Long = -1,
        val tipDay: Long = -1,
    )

    private val _quests = MutableStateFlow(
        QuestState(
            sp.getLong("q_day", -1), sp.getStringSet("q_claimed", emptySet())!!.toSet(), sp.getBoolean("q_chest", false),
            sp.getLong("q_brumi", -1), sp.getLong("q_tip", -1),
        )
    )
    val quests: StateFlow<QuestState> = _quests.asStateFlow()

    fun updateQuests(transform: (QuestState) -> QuestState) {
        val q = transform(_quests.value)
        sp.edit().putLong("q_day", q.day).putStringSet("q_claimed", q.claimed).putBoolean("q_chest", q.chest)
            .putLong("q_brumi", q.brumiDay).putLong("q_tip", q.tipDay).apply()
        _quests.value = q
    }

    // ---------- Roue des rêves ----------
    private val _wheelDay = MutableStateFlow(sp.getLong("wheel_day", -1))
    val wheelDay: StateFlow<Long> = _wheelDay.asStateFlow()
    fun setWheelDay(day: Long) { sp.edit().putLong("wheel_day", day).apply(); _wheelDay.value = day }

    // ---------- Pass lunaire (saison = mois civil « aaaamm ») ----------
    data class PassState(val month: Int = 0, val questMoons: Int = 0, val claimed: Set<Int> = emptySet())

    private val _pass = MutableStateFlow(
        PassState(sp.getInt("pass_month", 0), sp.getInt("pass_moons", 0),
            sp.getStringSet("pass_claimed", emptySet())!!.mapNotNull { it.toIntOrNull() }.toSet())
    )
    val pass: StateFlow<PassState> = _pass.asStateFlow()

    /** Applique [transform] à l'état du mois [month] (remis à zéro si la saison a changé). */
    fun updatePass(month: Int, transform: (PassState) -> PassState) {
        val cur = _pass.value.let { if (it.month == month) it else PassState(month) }
        val q = transform(cur)
        sp.edit().putInt("pass_month", q.month).putInt("pass_moons", q.questMoons)
            .putStringSet("pass_claimed", q.claimed.map { it.toString() }.toSet()).apply()
        _pass.value = q
    }

    // ---------- Coach : programme de 7 jours en cours ----------
    data class CoachState(
        val programId: String? = null,
        val startDay: Long = 0,
        val anchorBedMin: Int = 0,
        val idealBedMin: Int = 0,
        val needMin: Int = 450,
        val claimed: Boolean = false,
        val completed: Int = 0,
    )

    private val _coach = MutableStateFlow(
        CoachState(
            sp.getString("coach_program", null), sp.getLong("coach_start", 0), sp.getInt("coach_anchor", 0),
            sp.getInt("coach_ideal", 0), sp.getInt("coach_need", 450), sp.getBoolean("coach_claimed", false),
            sp.getInt("coach_completed", 0),
        )
    )
    val coach: StateFlow<CoachState> = _coach.asStateFlow()

    fun setCoach(c: CoachState) {
        sp.edit().putString("coach_program", c.programId).putLong("coach_start", c.startDay).putInt("coach_anchor", c.anchorBedMin)
            .putInt("coach_ideal", c.idealBedMin).putInt("coach_need", c.needMin).putBoolean("coach_claimed", c.claimed)
            .putInt("coach_completed", c.completed).apply()
        _coach.value = c
    }

    // ---------- Jours du réveil ----------
    private val _alarmDays = MutableStateFlow(
        sp.getStringSet("alarm_days", null)?.mapNotNull { it.toIntOrNull() }?.toSet() ?: (1..7).toSet()
    )
    /** Matins (1 = lundi … 7 = dimanche) où le réveil sonne. */
    val alarmDays: StateFlow<Set<Int>> = _alarmDays.asStateFlow()

    fun setAlarmDays(days: Set<Int>) {
        sp.edit().putStringSet("alarm_days", days.map { it.toString() }.toSet()).apply()
        _alarmDays.value = days
    }

    private val _override = MutableStateFlow(sp.getLong("alarm_override_night", -1L) to sp.getBoolean("alarm_override_on", true))

    /** Exception pour une nuit précise (soir = epochDay) : réveil forcé ou supprimé. */
    val alarmOverride: StateFlow<Pair<Long, Boolean>> = _override.asStateFlow()

    fun setAlarmForNight(evening: Long, on: Boolean) {
        sp.edit().putLong("alarm_override_night", evening).putBoolean("alarm_override_on", on).apply()
        _override.value = evening to on
    }

    /** Le réveil doit-il sonner pour la nuit commencée le soir [evening], le matin [wakeDayOfWeek] ? */
    fun alarmWanted(evening: Long, wakeDayOfWeek: Int): Boolean {
        val (night, on) = _override.value
        return if (night == evening) on else wakeDayOfWeek in _alarmDays.value
    }

    // ---------- Soirées exceptionnelles ----------
    private val _exceptional = MutableStateFlow(readExceptional())
    /** Soirs (epochDay) déclarés « soirée exceptionnelle ». */
    val exceptionalDays: StateFlow<Set<Long>> = _exceptional.asStateFlow()

    private fun readExceptional(): Set<Long> =
        sp.getStringSet("exceptional_days", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet()

    fun setExceptional(day: Long, on: Boolean) {
        val next = (if (on) _exceptional.value + day else _exceptional.value - day)
            .filter { it >= day - 60 }.toSet() // on ne garde que les deux derniers mois
        sp.edit().putStringSet("exceptional_days", next.map { it.toString() }.toSet()).apply()
        _exceptional.value = next
    }

    fun isExceptional(day: Long) = day in _exceptional.value

    /** Jour (epochDay) où l'utilisateur a confirmé avoir pris la lumière du matin. */
    var morningLightDay: Long
        get() = sp.getLong("morning_light_day", -1L)
        set(v) = sp.edit().putLong("morning_light_day", v).apply()

    /** Fin de la surveillance du branchement pour ce soir (0 = inactive). */
    var chargeWatchUntil: Long
        get() = sp.getLong("charge_watch_until", 0L)
        set(v) = sp.edit().putLong("charge_watch_until", v).apply()

    /** Heure du dernier rituel du soir terminé. */
    var lastRitualAt: Long
        get() = sp.getLong("last_ritual", 0L)
        set(v) = sp.edit().putLong("last_ritual", v).apply()

    fun ritualRecent(now: Long = System.currentTimeMillis()) = now - lastRitualAt in 0..2 * 3_600_000L

    /** Nuit (epochDay) pour laquelle le rappel intelligent a déjà été envoyé : un seul par nuit. */
    var lastSmartNight: Long
        get() = sp.getLong("last_smart_night", -1L)
        set(v) = sp.edit().putLong("last_smart_night", v).apply()
}
