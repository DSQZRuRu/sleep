package com.somnia.ui.coach

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.db.ProfileEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.ProfileRepository
import com.somnia.data.repository.wakeTime
import com.somnia.domain.sleep.FactorInsight
import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.FactorNight
import com.somnia.domain.sleep.SleepDebt
import com.somnia.domain.sleep.SleepFactor
import com.somnia.domain.sleep.TimeMath
import com.somnia.domain.tips.CoachPlan
import com.somnia.domain.tips.CoachProgram
import com.somnia.domain.tips.CoachPrograms
import com.somnia.domain.tips.PlanItem
import com.somnia.domain.tips.ProgramNight
import com.somnia.domain.tips.ProgramProgress
import com.somnia.reminders.ReminderPrefs
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoachUi(
    val profile: ProfileEntity = ProfileEntity(),
    val plan: List<PlanItem> = emptyList(),
    val debtMin: Int = 0,
    val program: CoachProgram? = null,
    val progress: ProgramProgress? = null,
    val coach: ReminderPrefs.CoachState = ReminderPrefs.CoachState(),
    val insights: List<FactorInsight> = emptyList(),
    val taggedNights: Int = 0,
    val need: com.somnia.domain.sleep.PersonalNeed.Result? = null,
    /** Cycles conseillés par le ressenti, s'ils diffèrent du profil. */
    val suggestedCycles: Int? = null,
    val suggestedBed: Int? = null,
    val recommended: Pair<CoachProgram, String>? = null,
    val stage: com.somnia.domain.game.CompanionStage = com.somnia.domain.game.CompanionStage.EGG,
    val mood: com.somnia.domain.game.CompanionMood = com.somnia.domain.game.CompanionMood.CALM,
    val outfit: String? = null,
    /** Courbe d'énergie du jour ; [wokeToday] : lever réel de ce matin connu, sinon lever prévu. */
    val energy: com.somnia.domain.sleep.EnergyDay? = null,
    val wokeToday: Boolean = false,
)

class CoachViewModel(private val c: AppContainer) : ViewModel() {

    private fun needOf(p: ProfileEntity) = (p.preferredCycles * p.cycleMin).coerceIn(420, 540)

    private fun evening(p: ProfileEntity, history: List<com.somnia.data.db.SleepSessionEntity>): Long {
        val today = Clock.today()
        return CoachPrograms.currentEvening(today, Clock.minuteOfDay(System.currentTimeMillis()), p.targetWakeMin,
            lastNightRecorded = history.any { Clock.nightDay(it.startTime) == today - 1 })
    }

    val ui: StateFlow<CoachUi> = combine(
        c.profileRepository.profile, c.sleepRepository.history, c.reminderPrefs.coach, c.gameRepository.state, c.gameRepository.room,
    ) { profile, history, coach, game, room ->
        val ideal = ProfileRepository.idealBedtime(profile)
        val debt = history.take(7).takeIf { it.size >= 3 }?.let { SleepDebt.compute(it.map { n -> n.totalSleepMin }, needOf(profile)) }
        val tagged = history.filter { it.factors.isNotBlank() && it.totalSleepMin >= 180 }
        val insights = FactorInsights.compute(tagged.map { FactorNight(SleepFactor.parse(it.factors), it.latencyMin, it.totalSleepMin, it.score) })
            .filter { it.notable }
        fun hurts(f: SleepFactor) = insights.any { it.factor == f && (it.latencyDelta >= 5 || it.sleepDelta <= -15) }
        val recentLatency = history.take(7).filter { it.totalSleepMin >= 180 }.map { it.latencyMin }.let { if (it.isEmpty()) profile.latencyMin else it.average().toInt() }
        val program = CoachPrograms.byId(coach.programId)
        val progress = program?.let {
            CoachPrograms.evaluate(
                it, coach.startDay, evening(profile, history),
                history.map { n -> ProgramNight(Clock.nightDay(n.startTime), Clock.minuteOfDay(n.startTime), n.totalSleepMin, n.latencyMin, n.ritualDone) },
                coach.anchorBedMin, coach.idealBedMin, coach.needMin,
            )
        }
        val need = com.somnia.domain.sleep.PersonalNeed.compute(history.mapNotNull { s ->
            s.morningRating?.let { com.somnia.domain.sleep.RatedNight(s.totalSleepMin, Clock.minuteOfDay(s.startTime), it) }
        })
        val cycles = need?.bestDuration?.takeIf { it.nights >= 3 }?.let { com.somnia.domain.sleep.PersonalNeed.suggestedCycles(it, profile.cycleMin) }
            ?.takeIf { it != profile.preferredCycles }
        val woke = history.firstOrNull { !it.isNap && Clock.nightDay(it.startTime) == Clock.today() - 1 }?.let { Clock.minuteOfDay(it.wakeTime) }
        // Lever trop proche ou trop loin du coucher idéal (nuit très décalée) : on s'en tient au lever prévu.
        val real = woke?.let { com.somnia.domain.sleep.EnergyDay.of(it, ideal, debt?.debtMin ?: 0) }
        CoachUi(
            energy = real ?: com.somnia.domain.sleep.EnergyDay.of(profile.targetWakeMin, ideal, debt?.debtMin ?: 0),
            wokeToday = real != null,
            need = need,
            recommended = CoachPrograms.recommended(debt?.debtMin ?: 0, recentLatency,
                TimeMath.circularMean(history.take(7).filter { !it.exceptional }.map { Clock.minuteOfDay(it.startTime) }), ideal),
            stage = com.somnia.domain.game.CompanionStage.forCare(game.companionCare),
            mood = com.somnia.domain.game.CompanionLogic.mood(history.take(3).map { it.score }.reversed()),
            outfit = room.layout[com.somnia.domain.game.DecorSlot.BRUMI]?.id,
            suggestedCycles = cycles,
            suggestedBed = cycles?.let { ProfileRepository.idealBedtime(profile.copy(preferredCycles = it)) },
            profile = profile,
            plan = CoachPlan.tonight(ideal, profile.targetWakeMin, debt?.suggestionMin ?: 0, recentLatency,
                hurts(SleepFactor.CAFFEINE), hurts(SleepFactor.SCREENS)),
            debtMin = debt?.debtMin ?: 0,
            program = program,
            progress = progress,
            coach = coach,
            insights = insights,
            taggedNights = tagged.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoachUi())

    /** Lance un programme : il commence ce soir. L'heure de référence est votre coucher habituel. */
    fun start(program: CoachProgram) {
        viewModelScope.launch {
            val profile = c.profileRepository.get()
            val recent = c.sleepRepository.history.first().take(7)
            val habitual = TimeMath.circularMean(recent.map { Clock.minuteOfDay(it.startTime) }) ?: ProfileRepository.idealBedtime(profile)
            c.reminderPrefs.setCoach(
                c.reminderPrefs.coach.value.copy(
                    programId = program.id,
                    startDay = evening(profile, c.sleepRepository.history.first()),
                    anchorBedMin = habitual,
                    idealBedMin = ProfileRepository.idealBedtime(profile),
                    needMin = needOf(profile),
                    claimed = false,
                )
            )
        }
    }

    /** Quête du jour « Petite lecture ». */
    fun tipRead() {
        val today = com.somnia.data.repository.Clock.today()
        c.reminderPrefs.updateQuests { q ->
            val base = if (q.day == today) q else q.copy(day = today, claimed = emptySet(), chest = false)
            base.copy(tipDay = today)
        }
    }

    /** Adopte le nombre de cycles déduit du ressenti au réveil. */
    fun adoptSuggestedCycles() {
        val n = ui.value.suggestedCycles ?: return
        viewModelScope.launch { c.profileRepository.update { it.copy(preferredCycles = n) } }
    }

    fun abandon() = c.reminderPrefs.setCoach(c.reminderPrefs.coach.value.copy(programId = null, claimed = false))

    /** Programme réussi : récompense en poussière d'étoiles, une seule fois. */
    fun claim() {
        val ui = ui.value
        val program = ui.program ?: return
        if (ui.coach.claimed || ui.progress?.succeeded != true) return
        c.reminderPrefs.setCoach(ui.coach.copy(claimed = true, completed = ui.coach.completed + 1, programId = null))
        viewModelScope.launch { c.gameRepository.addStardust(program.rewardStardust) }
    }
}
