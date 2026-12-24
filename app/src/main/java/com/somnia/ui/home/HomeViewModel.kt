package com.somnia.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.db.GameStateEntity
import com.somnia.data.db.ProfileEntity
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.ProfileRepository
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.XpCalculator
import com.somnia.domain.sleep.BedtimeCalculator
import com.somnia.domain.tips.SleepTip
import com.somnia.domain.tips.SleepTipsCatalog
import com.somnia.tracking.PhoneUsageDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

data class HomeUi(
    val profile: ProfileEntity = ProfileEntity(),
    val options: List<BedtimeCalculator.Option> = emptyList(),
    val idealBed: Int = 23 * 60,
    val level: XpCalculator.LevelInfo = XpCalculator.levelFor(0),
    val game: GameStateEntity = GameStateEntity(),
    val stage: CompanionStage = CompanionStage.EGG,
    val mood: CompanionMood = CompanionMood.CALM,
    val lastNight: SleepSessionEntity? = null,
    val tip: SleepTip = SleepTipsCatalog.all.first(),
    val alarmTonight: Boolean = true,
    val usageEstimate: PhoneUsageDetector.Estimate? = null,
    val debt: com.somnia.domain.sleep.SleepDebt.Result? = null,
    val trackingStreak: Int = 0,
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {

    /** Réveil de la prochaine nuit, selon les jours choisis et l'éventuelle exception de ce soir. */
    private fun wantedTonight(profile: com.somnia.data.db.ProfileEntity): Boolean {
        val wake = com.somnia.alarm.AlarmSync.upcoming(c.appContext, profile)
        return c.reminderPrefs.alarmWanted(
            com.somnia.data.repository.NightPlanner.eveningOf(wake), com.somnia.data.repository.NightPlanner.dayOfWeek(wake),
        )
    }

    private val alarmTonight = MutableStateFlow(true)

    init {
        viewModelScope.launch {
            c.profileRepository.profile.collect { alarmTonight.value = wantedTonight(it) }
        }
    }
    private val usageEstimate = MutableStateFlow<PhoneUsageDetector.Estimate?>(null)

    val ui: StateFlow<HomeUi> = combine(
        c.profileRepository.profile, c.gameRepository.state, c.sleepRepository.history, alarmTonight, usageEstimate,
    ) { profile, game, history, alarm, estimate ->
        val stage = CompanionStage.forCare(game.companionCare)
        HomeUi(
            profile = profile,
            options = ProfileRepository.options(profile),
            idealBed = ProfileRepository.idealBedtime(profile),
            level = XpCalculator.levelFor(game.totalXp),
            game = game,
            stage = stage,
            mood = CompanionLogic.mood(history.take(3).map { it.score }.reversed()),
            lastNight = history.firstOrNull(),
            tip = SleepTipsCatalog.tipOfTheDay(Clock.today()),
            alarmTonight = alarm,
            usageEstimate = estimate,
            trackingStreak = com.somnia.domain.game.TrackingStreak.compute(
                history.map { Clock.nightDay(it.startTime) }.toSet(), Clock.today(),
            ).current,
            debt = history.take(7).takeIf { it.size >= 3 }?.let { nights ->
                com.somnia.domain.sleep.SleepDebt.compute(
                    nights.map { it.totalSleepMin },
                    (profile.preferredCycles * profile.cycleMin).coerceIn(420, 540),
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    val bed: StateFlow<List<com.somnia.data.repository.OwnedCreature>> = c.gameRepository.owned
        .map { owned -> owned.filter { it.slot != null }.sortedBy { it.slot } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val event: StateFlow<com.somnia.domain.game.SeasonalEvent?> = c.gamePrefs.eventOverride
        .map { com.somnia.domain.game.EventCalendar.active(LocalDate.now(Clock.zone()), it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val room: StateFlow<com.somnia.data.repository.RoomState?> = c.gameRepository.room
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _lightDone = MutableStateFlow(c.reminderPrefs.morningLightDay == Clock.today())
    val morningLightDone: StateFlow<Boolean> = _lightDone

    /** Défi lumière du matin : +15 ✦ une fois par jour. */
    fun confirmMorningLight() {
        if (_lightDone.value) return
        c.reminderPrefs.morningLightDay = Clock.today()
        _lightDone.value = true
        refreshQuests()
        viewModelScope.launch { c.gameRepository.addStardust(15) }
    }

    // ---------- Soirée exceptionnelle ----------
    val exceptionalDays: StateFlow<Set<Long>> = c.reminderPrefs.exceptionalDays

    /** Le « soir » en cours : avant midi, on est encore dans la nuit de la veille (ex. 3 h du matin). */
    fun tonight(): Long = Clock.nightDay(System.currentTimeMillis())

    fun exceptionalUsedThisWeek(days: Set<Long>): Int {
        val week = com.somnia.domain.game.WeekKey.of(tonight())
        return days.count { com.somnia.domain.game.WeekKey.of(it) == week }
    }

    fun setExceptionalTonight(on: Boolean) {
        c.reminderPrefs.setExceptional(tonight(), on)
        // Un suivi automatique déjà lancé ce soir est annulé : vous veillez.
        val status = com.somnia.tracking.TrackingState.status.value
        if (on && status.running && status.auto) {
            c.appContext.startService(com.somnia.tracking.SleepTrackingService.cancelIntent(c.appContext))
        }
    }

    /** Interrupteur « réveil demain » : mémorisé pour cette nuit uniquement. */
    // ---------- Quêtes du jour ----------
    data class QuestRow(val kind: com.somnia.domain.game.QuestKind, val done: Boolean, val claimed: Boolean)
    data class QuestsUi(val rows: List<QuestRow> = emptyList(), val chestClaimed: Boolean = false) {
        val allClaimed get() = rows.isNotEmpty() && rows.all { it.claimed }
    }

    private val questRefresh = MutableStateFlow(0)
    fun refreshQuests() { questRefresh.value++ }

    val quests: StateFlow<QuestsUi> = combine(c.sleepRepository.history, c.reminderPrefs.quests, questRefresh) { history, q, _ ->
        val today = Clock.today()
        val state = if (q.day == today) q else q.copy(day = today, claimed = emptySet(), chest = false)
        val lastNight = history.firstOrNull { Clock.nightDay(it.startTime) == today - 1 }
        val ritualAt = c.reminderPrefs.lastRitualAt
        val ctx = com.somnia.domain.game.QuestContext(
            lastNightRecorded = lastNight != null,
            lastNightOnTime = lastNight != null && !lastNight.exceptional &&
                com.somnia.domain.sleep.TimeMath.diff(Clock.minuteOfDay(lastNight.startTime), lastNight.targetBedMin) <= 15,
            factorsFilled = lastNight?.factors?.isNotBlank() == true,
            lightDone = c.reminderPrefs.morningLightDay == today,
            ritualDone = ritualAt > 0 && java.time.Instant.ofEpochMilli(ritualAt).atZone(Clock.zone()).toLocalDate().toEpochDay() == today,
            brumiTouched = state.brumiDay == today,
            tipRead = state.tipDay == today,
        )
        QuestsUi(
            com.somnia.domain.game.DailyQuests.forDay(today).map {
                QuestRow(it, com.somnia.domain.game.DailyQuests.done(it, ctx), it.name in state.claimed)
            },
            state.chest,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuestsUi())

    private fun todayQuestState() = c.reminderPrefs.quests.value.let {
        if (it.day == Clock.today()) it else it.copy(day = Clock.today(), claimed = emptySet(), chest = false)
    }

    fun claimQuest(kind: com.somnia.domain.game.QuestKind) {
        val q = todayQuestState()
        if (kind.name in q.claimed) return
        c.reminderPrefs.updateQuests { q.copy(claimed = q.claimed + kind.name) }
        addPassMoons(com.somnia.domain.game.MoonPass.QUEST_MOONS)
        viewModelScope.launch { c.gameRepository.addStardust(kind.reward) }
    }

    fun openChest() {
        val q = todayQuestState()
        if (q.chest) return
        c.reminderPrefs.updateQuests { q.copy(chest = true) }
        addPassMoons(com.somnia.domain.game.MoonPass.CHEST_MOONS)
        viewModelScope.launch {
            c.gameRepository.addStardust(com.somnia.domain.game.DailyQuests.CHEST_STARDUST)
            c.gameRepository.addXp(com.somnia.domain.game.DailyQuests.CHEST_XP)
        }
    }

    private fun addPassMoons(n: Int) {
        val month = LocalDate.now().let { it.year * 100 + it.monthValue }
        c.reminderPrefs.updatePass(month) { it.copy(questMoons = it.questMoons + n) }
    }

    // ---------- Roue des rêves ----------
    /** Disponible si la nuit dernière est enregistrée et que la roue n'a pas encore tourné aujourd'hui. */
    val wheelAvailable: StateFlow<Boolean> = combine(c.sleepRepository.history, c.reminderPrefs.wheelDay) { history, day ->
        val today = Clock.today()
        day != today && history.any { Clock.nightDay(it.startTime) == today - 1 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Tire le lot, l'accorde et renvoie l'index du segment (pour l'animation). */
    fun spinWheel(): Int? {
        if (!wheelAvailable.value) return null
        val i = com.somnia.domain.game.DreamWheel.pick(kotlin.random.Random.nextDouble())
        val prize = com.somnia.domain.game.DreamWheel.prizes[i]
        c.reminderPrefs.setWheelDay(Clock.today())
        viewModelScope.launch {
            if (prize.stardust > 0) c.gameRepository.addStardust(prize.stardust)
            if (prize.xp > 0) c.gameRepository.addXp(prize.xp)
        }
        return i
    }

    /** Jeux déjà ouverts ; null tant que l'historique n'est pas lu (rien ne clignote au lancement). */
    val unlocked: StateFlow<Set<com.somnia.domain.game.Unlock>?> = c.sleepRepository.history
        .map { h -> com.somnia.domain.game.Unlock.open(h.count { !it.isNap }) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // ---------- Traces du soir ----------
    private val evening = MutableStateFlow(tonight())
    val tracks: StateFlow<TracksUi> = combine(c.tracksPrefs.followed, c.gameRepository.owned, evening) { f, list, day ->
        val owned = list.map { it.creature.id }.toSet()
        // La trace suivie reste affichée même si l'espèce a été rencontrée entre-temps.
        val kept = f[day]?.let { com.somnia.domain.game.DreamCreatureCatalog.byId(it) }
        val tracks = com.somnia.domain.game.Tracks.forEvening(day, owned).map { if (kept != null && it.creature.type == kept.type) it.copy(creature = kept) else it }
        TracksUi(tracks, owned, kept?.id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TracksUi())

    fun openTracks() { evening.value = tonight() }
    fun followTrack(id: String?) = c.tracksPrefs.follow(evening.value, id)

    // ---------- Tisanière ----------
    val tea: StateFlow<TeaUi> = combine(c.teaPrefs.state, bed, c.sleepRepository.history) { s, bed, history ->
        val last = history.firstOrNull { Clock.nightDay(it.startTime) == Clock.today() - 1 }
        TeaUi(s, listOf(null) + bed.map { it.creature.type }, (last?.score ?: 0) >= 75)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TeaUi())

    fun openTea() = c.teaPrefs.set(com.somnia.domain.game.Tea.start(c.teaPrefs.state.value, System.currentTimeMillis()))

    fun collectTea() {
        val t = tea.value
        c.teaPrefs.set(com.somnia.domain.game.Tea.collect(c.teaPrefs.state.value, System.currentTimeMillis(), t.team, t.rested))
    }

    fun brewTea(pot: Map<com.somnia.domain.game.Ingredient, Int>): com.somnia.domain.game.TeaRecipe? {
        val (next, recipe) = com.somnia.domain.game.Tea.brew(c.teaPrefs.state.value, pot, tonight()) ?: return null
        c.teaPrefs.set(next)
        return recipe
    }

    /** Note rapide de la nuit dernière depuis l'accueil (si l'écran du matin a été passé). */
    fun rateLastNight(id: Long, value: Int) {
        viewModelScope.launch { c.nightProcessor.setMorningRating(id, value) }
    }

    fun brumiTouched() {
        val q = todayQuestState()
        if (q.brumiDay != Clock.today()) c.reminderPrefs.updateQuests { q.copy(brumiDay = Clock.today()) }
    }

    fun setAlarmTonight(v: Boolean) {
        val wake = com.somnia.alarm.AlarmSync.upcoming(c.appContext, ui.value.profile)
        c.reminderPrefs.setAlarmForNight(com.somnia.data.repository.NightPlanner.eveningOf(wake), v)
        alarmTonight.value = v
    }

    fun setWakeTime(minutes: Int) {
        viewModelScope.launch { c.profileRepository.update { it.copy(targetWakeMin = minutes) } }
    }

    /** Prochaine occurrence de l'heure de lever cible. */
    fun nextAlarmAt(): Long? =
        if (ui.value.alarmTonight) com.somnia.data.repository.NightPlanner.nextWakeAt(ui.value.profile) else null

    /** Détection de secours : propose une estimation si la nuit dernière n'a pas été suivie. */
    fun refreshUsageEstimate() { viewModelScope.launch {
        _usageAccess.value = c.usageDetector.hasAccess()
        val hour = LocalTime.now(Clock.zone()).hour
        if (hour !in 5..19) { usageEstimate.value = null; return@launch }
        val estimate = withContext(Dispatchers.IO) { c.usageDetector.estimateLastNight() }
        // Déjà une nuit enregistrée sur cette période ? On ne propose rien.
        val existing = estimate?.let { c.database.sleepDao().sessionStartedBetween(it.sleepStart - 3 * 3_600_000L, it.wakeTime) }
        usageEstimate.value = if (existing != null) null else estimate
    } }

    private val _usageAccess = MutableStateFlow(true)
    val usageAccess: StateFlow<Boolean> = _usageAccess

    fun acceptUsageEstimate() {
        val e = usageEstimate.value ?: return
        usageEstimate.value = null
        viewModelScope.launch {
            val p = c.profileRepository.get()
            c.nightProcessor.createUsageSession(e.sleepStart, e.wakeTime, ProfileRepository.idealBedtime(p), p.targetWakeMin)
        }
    }
}
