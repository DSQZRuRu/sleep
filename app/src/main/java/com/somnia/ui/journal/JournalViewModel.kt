package com.somnia.ui.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.db.GameStateEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.OwnedCreature
import com.somnia.data.repository.toSummary
import com.somnia.domain.game.BadgeCatalog
import com.somnia.domain.game.BedAdvisor
import com.somnia.domain.game.ChallengeCatalog
import com.somnia.domain.game.ChallengeProgress
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.CreatureProgression
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.game.EquippedCreature
import com.somnia.domain.game.EventCalendar
import com.somnia.domain.game.SeasonalEvent
import com.somnia.domain.game.WeekKey
import com.somnia.domain.game.XpCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class CreatureEntry(val creature: DreamCreature, val owned: OwnedCreature?) {
    val count get() = owned?.count ?: 0
}
data class BadgeEntry(val id: String, val name: String, val description: String, val symbol: String, val unlocked: Boolean,
    val family: com.somnia.domain.game.BadgeFamily)

data class JournalUi(
    val game: GameStateEntity = GameStateEntity(),
    val level: XpCalculator.LevelInfo = XpCalculator.levelFor(0),
    val stage: CompanionStage = CompanionStage.EGG,
    val mood: CompanionMood = CompanionMood.CALM,
    val freezeAvailable: Boolean = true,
    val challenges: List<ChallengeProgress> = emptyList(),
    val creatures: List<CreatureEntry> = emptyList(),
    val eventCreatures: List<CreatureEntry> = emptyList(),
    val badges: List<BadgeEntry> = emptyList(),
    val bed: List<OwnedCreature?> = listOf(null, null, null),
    val slotsUnlocked: Int = 1,
    /** Lit le plus utile d'après les dernières nuits, s'il y a mieux que l'actuel. */
    val bedIdea: BedAdvisor.Idea? = null,
    val activeEvent: SeasonalEvent? = null,
    val nextEvent: SeasonalEvent? = null,
    val daysToNextEvent: Long = 0,
    val tracking: com.somnia.domain.game.TrackingStreak.Result = com.somnia.domain.game.TrackingStreak.Result(0, 0),
) {
    val discovered get() = creatures.count { it.count > 0 }
    val owned get() = (creatures + eventCreatures).mapNotNull { it.owned }
}

class JournalViewModel(private val c: AppContainer) : ViewModel() {
    private val week = WeekKey.of(Clock.today())
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val base = combine(
        c.gameRepository.state,
        c.gameRepository.badges,
        c.sleepRepository.history,
        c.gameRepository.completions(week),
    ) { game, badges, history, completions -> Base(game, badges.map { it.badgeId }.toSet(), history, completions.map { it.challengeId }.toSet()) }

    val outfit: StateFlow<String?> = c.gameRepository.room.map { it.layout[com.somnia.domain.game.DecorSlot.BRUMI]?.id }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    data class AlbumUi(val sketches: List<com.somnia.domain.game.Sketch> = emptyList(), val claimed: Int = 0) {
        val count get() = sketches.size
        fun of(creatureId: String) = sketches.filter { it.creatureId == creatureId }
        /** Rangs atteints dont la récompense attend. */
        val claimable get() = com.somnia.domain.game.Sketches.ranks.filter { it.index > claimed && count >= it.needed }
    }

    val album: StateFlow<AlbumUi> = combine(c.gameRepository.sketches, c.gamePrefs.sketchRank) { s, r -> AlbumUi(s, r) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumUi())

    fun claimSketches() {
        val due = album.value.claimable
        if (due.isEmpty()) return
        c.gamePrefs.setSketchRank(due.last().index)
        viewModelScope.launch { c.gameRepository.addStardust(due.sumOf { it.stardust }) }
    }

    /** Ciel de chaque mois, du mois en cours au plus ancien mois enregistré (deux ans au plus). */
    val skies: StateFlow<List<com.somnia.domain.game.MonthSky.Sky>> = c.sleepRepository.history.map { history ->
        val byMonth = history.filter { !it.isNap }
            .groupBy { java.time.YearMonth.from(LocalDate.ofEpochDay(Clock.nightDay(it.startTime))) }
        // Au petit matin du 1er, la nuit appartient encore au mois d'avant.
        val now = java.time.YearMonth.now()
        val oldest = byMonth.keys.minOrNull() ?: now
        generateSequence(now) { it.minusMonths(1) }.takeWhile { it >= oldest }.take(24).map { m ->
            com.somnia.domain.game.MonthSky.Sky(m.year, m.monthValue, m.lengthOfMonth(),
                byMonth[m].orEmpty().groupBy { LocalDate.ofEpochDay(Clock.nightDay(it.startTime)).dayOfMonth }.mapValues { (_, n) -> n.maxOf { it.score } })
        }.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    data class PassUi(
        val month: Int = 0,
        val name: String = "",
        val moons: Int = 0,
        val claimed: Set<Int> = emptySet(),
        val daysLeft: Int = 0,
    ) {
        /** Paliers atteints dont la récompense attend encore. */
        val claimable: Int get() = com.somnia.domain.game.MoonPass.tiers.count { moons >= it.required && it.index !in claimed }
    }

    val pass: StateFlow<PassUi> = combine(c.sleepRepository.history, c.reminderPrefs.pass) { history, p ->
        val now = LocalDate.now()
        val month = now.year * 100 + now.monthValue
        val first = now.withDayOfMonth(1).toEpochDay()
        val nights = history.filter { Clock.nightDay(it.startTime) >= first }
            .groupBy { Clock.nightDay(it.startTime) }.values.map { n ->
                val s = n.maxBy { it.score }
                com.somnia.domain.game.PassNight(
                    onTime = com.somnia.domain.sleep.TimeMath.diff(Clock.minuteOfDay(n.minOf { it.startTime }), s.targetBedMin) <= 15,
                    score = s.score, exceptional = s.exceptional,
                )
            }
        val state = if (p.month == month) p else com.somnia.reminders.ReminderPrefs.PassState(month)
        PassUi(
            month, com.somnia.domain.game.MoonPass.seasonName(now.monthValue),
            com.somnia.domain.game.MoonPass.moons(nights, state.questMoons), state.claimed,
            now.lengthOfMonth() - now.dayOfMonth + 1,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PassUi())

    fun claimTier(tier: com.somnia.domain.game.PassTier) {
        val p = pass.value
        if (p.moons < tier.required || tier.index in p.claimed) return
        c.reminderPrefs.updatePass(p.month) { it.copy(claimed = it.claimed + tier.index) }
        viewModelScope.launch {
            if (tier.stardust > 0) c.gameRepository.addStardust(tier.stardust)
            if (tier.xp > 0) c.gameRepository.addXp(tier.xp)
        }
    }

    val ui: StateFlow<JournalUi> = combine(base, c.gameRepository.owned, c.gamePrefs.eventOverride) { b, owned, override ->
        val byId = owned.associateBy { it.creature.id }
        val weekNights = b.history.map { it.toSummary() }.filter { WeekKey.of(it.nightDay) == week }
        val level = XpCalculator.levelFor(b.game.totalXp)
        val today = LocalDate.now(Clock.zone())
        val active = EventCalendar.active(today, override)
        val next = EventCalendar.next(today)
        JournalUi(
            game = b.game,
            level = level,
            stage = CompanionStage.forCare(b.game.companionCare),
            mood = CompanionLogic.mood(b.history.take(3).map { it.score }.reversed()),
            freezeAvailable = b.game.freezeUsedWeek != week,
            challenges = ChallengeCatalog.forWeek(week).map {
                val done = it.id in b.completions
                ChallengeProgress(it, if (done) it.target else ChallengeCatalog.progress(it, weekNights), done)
            },
            creatures = DreamCreatureCatalog.all.map { CreatureEntry(it, byId[it.id]) },
            eventCreatures = (DreamCreatureCatalog.eventCreatures + DreamCreatureCatalog.moonCreatures).map { CreatureEntry(it, byId[it.id]) },
            badges = BadgeCatalog.all.map { BadgeEntry(it.id, it.name, it.description, it.symbol, it.id in b.badges, it.family) },
            bed = (0 until 3).map { slot -> owned.firstOrNull { it.slot == slot } },
            slotsUnlocked = CreatureProgression.bedSlots(level.level),
            bedIdea = BedAdvisor.suggest(
                owned.map { BedAdvisor.Candidate(EquippedCreature(it.creature, it.level, it.stars), it.slot != null) },
                CreatureProgression.bedSlots(level.level),
                // Du plus ancien au plus récent, pour que « mieux que la veille » ait un sens.
                b.history.filter { !it.exceptional }.take(14).map { it.toSummary() }.reversed(), b.game.streak, active?.id,
            ),
            activeEvent = active,
            nextEvent = next,
            tracking = com.somnia.domain.game.TrackingStreak.compute(b.history.map { Clock.nightDay(it.startTime) }.toSet(), Clock.today()),
            daysToNextEvent = next?.let { java.time.temporal.ChronoUnit.DAYS.between(today, it.nextStart(today)) } ?: 0,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JournalUi())

    /** Remplace les occupants du lit par la composition proposée. */
    fun useBedIdea() {
        val ids = ui.value.bedIdea?.ids ?: return
        viewModelScope.launch { c.gameRepository.fillBed(ids) }
    }

    fun equip(id: String, slot: Int) { viewModelScope.launch { c.gameRepository.equip(id, slot) } }
    fun unequip(id: String) { viewModelScope.launch { c.gameRepository.unequip(id) } }

    fun levelUp(id: String) {
        viewModelScope.launch {
            _message.value = if (c.gameRepository.levelUp(id)) "Niveau supérieur ! ✦" else "Pas assez de poussière d'étoiles"
        }
    }

    fun clearMessage() { _message.value = null }

    private data class Base(
        val game: GameStateEntity,
        val badges: Set<String>,
        val history: List<com.somnia.data.db.SleepSessionEntity>,
        val completions: Set<String>,
    )
}
