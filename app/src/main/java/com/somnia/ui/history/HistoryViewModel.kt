package com.somnia.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.hasStages
import com.somnia.data.repository.measured
import com.somnia.data.repository.toInput
import com.somnia.data.repository.wakeTime
import com.somnia.domain.sleep.SleepStage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class HistoryUi(
    val sessions: List<SleepSessionEntity> = emptyList(),
    val period: Int = 7,
    val stats: com.somnia.domain.sleep.SleepStatsResult? = null,
    val best: SleepSessionEntity? = null,
    val worst: SleepSessionEntity? = null,
    val idealBed: Int? = null,
    val targetWake: Int? = null,
    val jetlag: com.somnia.domain.sleep.SocialJetlag.Result? = null,
    /** Repères personnels tirés du ressenti au réveil (toutes les nuits notées). */
    val need: com.somnia.domain.sleep.PersonalNeed.Result? = null,
    val ratedNights: Int = 0,
    val insights: List<com.somnia.domain.sleep.StatsInsight> = emptyList(),
    val stage: com.somnia.domain.game.CompanionStage = com.somnia.domain.game.CompanionStage.EGG,
    val mood: com.somnia.domain.game.CompanionMood = com.somnia.domain.game.CompanionMood.CALM,
    val outfit: String? = null,
)

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    private val period = MutableStateFlow(7)

    fun setPeriod(days: Int) { period.value = days }

    /** Causes des réveils sur les 14 dernières nuits mesurées (calcul à part : il relit les minutes de chaque nuit). */
    val wake: StateFlow<com.somnia.domain.sleep.WakeSummary?> = c.sleepRepository.history.map { sessions ->
        val nights = sessions.filter { !it.isNap && it.source == com.somnia.data.db.SessionSource.SENSORS }.take(14)
        com.somnia.domain.sleep.WakeSummary.of(nights.map { s ->
            val e = c.sleepRepository.epochs(s.id)
            e.map { com.somnia.domain.sleep.EpochInput(it.timestamp, it.motionCount, it.loudEvents, it.phoneUsed) } to e.map { SleepStage.fromCode(it.stage) }
        })
    }.flowOn(kotlinx.coroutines.Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val ui: StateFlow<HistoryUi> = kotlinx.coroutines.flow.combine(
        c.sleepRepository.history, period, c.profileRepository.profile, c.gameRepository.state, c.gameRepository.room,
    ) { sessions, days, profile, game, room ->
        val today = Clock.today()
        val stats = com.somnia.domain.sleep.SleepStats.compute(sessions.map { it.toStatNight() }, today, days)
        val need = com.somnia.domain.sleep.PersonalNeed.compute(sessions.mapNotNull { s ->
            s.morningRating?.let { com.somnia.domain.sleep.RatedNight(s.totalSleepMin, Clock.minuteOfDay(s.startTime), it) }
        })
        val jetlag = com.somnia.domain.sleep.SocialJetlag.compute(
            sessions.filter { Clock.nightDay(it.startTime) >= today - 14 && it.hasStages && !it.exceptional }.map {
                com.somnia.domain.sleep.SocialJetlag.Night(
                    LocalDate.ofEpochDay(Clock.nightDay(it.startTime)).dayOfWeek.value,
                    Clock.minuteOfDay(it.startTime), Clock.minuteOfDay(it.wakeTime),
                )
            }
        )
        HistoryUi(
            sessions = sessions,
            period = days,
            stats = stats,
            best = sessions.firstOrNull { it.id == stats.bestId },
            worst = sessions.firstOrNull { it.id == stats.worstId },
            idealBed = com.somnia.data.repository.ProfileRepository.idealBedtime(profile),
            targetWake = profile.targetWakeMin,
            need = need,
            ratedNights = sessions.count { it.morningRating != null },
            jetlag = jetlag,
            insights = com.somnia.domain.sleep.StatsInsights.pick(stats, jetlag?.minutes, need),
            stage = com.somnia.domain.game.CompanionStage.forCare(game.companionCare),
            mood = com.somnia.domain.game.CompanionLogic.mood(sessions.take(3).map { it.score }.reversed()),
            outfit = room.layout[com.somnia.domain.game.DecorSlot.BRUMI]?.id,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUi())

    /**
     * Ajout manuel d'une nuit (sans mesure) : [eveningDay] est le soir où elle a commencé ;
     * un coucher avant midi est compris comme « après minuit ».
     */
    fun addManualNight(eveningDay: Long, bedMin: Int, wakeMin: Int) {
        viewModelScope.launch {
            val zone = Clock.zone()
            val bedDate = if (bedMin < 12 * 60) eveningDay + 1 else eveningDay
            val start = LocalDate.ofEpochDay(bedDate).atTime(bedMin / 60, bedMin % 60).atZone(zone).toInstant().toEpochMilli()
            var end = LocalDate.ofEpochDay(bedDate).atTime(wakeMin / 60, wakeMin % 60).atZone(zone).toInstant().toEpochMilli()
            if (end <= start) end += 86_400_000L
            val p = c.profileRepository.get()
            c.nightProcessor.createUsageSession(
                start, end, com.somnia.data.repository.ProfileRepository.idealBedtime(p), p.targetWakeMin,
                source = com.somnia.data.db.SessionSource.MANUAL,
            )
        }
    }

}

private fun SleepSessionEntity.toStatNight() = com.somnia.domain.sleep.StatNight(
    id = id,
    nightDay = Clock.nightDay(startTime),
    dayOfWeek = LocalDate.ofEpochDay(Clock.nightDay(startTime)).dayOfWeek.value,
    bedMin = Clock.minuteOfDay(startTime),
    wakeMin = Clock.minuteOfDay(wakeTime),
    sleepMin = totalSleepMin,
    score = score,
    measured = hasStages,
    latencyMin = latencyMin,
    lightMin = lightMin,
    deepMin = deepMin,
    awakeMin = awakeMin,
    exceptional = exceptional,
    rating = morningRating,
)

data class NightDetailUi(
    val session: SleepSessionEntity? = null,
    val stages: List<SleepStage> = emptyList(),
    val motion: List<Float> = emptyList(),
    /** Minutes de ronflement probable ; vide si le micro n'écoutait pas. */
    val snoring: List<Boolean> = emptyList(),
    val rewards: com.somnia.data.repository.StoredRewards? = null,
    val phoneNotOnBed: Boolean = false,
    /** Autre partie de la même nuit (ex. rendormi après le réveil), à regrouper. */
    val sibling: SleepSessionEntity? = null,
    val deleted: Boolean = false,
    val awakenings: List<com.somnia.domain.sleep.Awakening> = emptyList(),
    val longestMin: Int = 0,
    val reliability: com.somnia.domain.sleep.Reliability? = null,
    val editError: String? = null,
)

class NightDetailViewModel(private val c: AppContainer, private val id: Long) : ViewModel() {
    private val _ui = MutableStateFlow(NightDetailUi())
    val ui: StateFlow<NightDetailUi> = _ui.asStateFlow()

    init { viewModelScope.launch { load() } }

    private suspend fun load() {
            val s = c.sleepRepository.session(id)
            val epochs = c.sleepRepository.epochs(id)
            val stages = epochs.map { SleepStage.fromCode(it.stage) }
            val measured = epochs.isNotEmpty()
            _ui.value = NightDetailUi(
                awakenings = if (!measured) emptyList() else com.somnia.domain.sleep.NightInsights.awakenings(
                    epochs.map { it.toInput() }, stages),
                longestMin = com.somnia.domain.sleep.NightInsights.longestStretch(stages),
                reliability = if (!measured) null else com.somnia.domain.sleep.NightInsights.reliability(
                    epochs.filter { it.measured }.map { it.toInput() }, (((s?.endTime ?: s?.wakeTime ?: 0) - (s?.startTime ?: 0)) / 60_000L).toInt()),
                session = s, stages = epochs.map { SleepStage.fromCode(it.stage) }, motion = epochs.map { it.motionCount },
                snoring = if (s?.micEnabled == true) epochs.map { it.snoreLike } else emptyList(), rewards = c.gameRepository.reward(id),
                phoneNotOnBed = com.somnia.domain.sleep.FactorInsights.phoneOffBed(epochs.filter { it.measured }.map { it.toInput() }),
                sibling = s?.let { me ->
                    c.sleepRepository.history.first().firstOrNull {
                        it.id != me.id && Clock.nightDay(it.startTime) == Clock.nightDay(me.startTime)
                    }
                },
            )
    }

    /** Corrige coucher et lever ; les heures sont prises au plus près de la nuit d'origine. */
    fun editTimes(bedMin: Int, wakeMin: Int, onDone: () -> Unit) {
        val s = _ui.value.session ?: return
        fun near(ref: Long, minuteOfDay: Int): Long {
            val at = java.time.Instant.ofEpochMilli(ref).atZone(Clock.zone())
            return (-1L..1L).map { at.toLocalDate().plusDays(it).atTime(minuteOfDay / 60, minuteOfDay % 60).atZone(Clock.zone()).toInstant().toEpochMilli() }
                .minBy { kotlin.math.abs(it - ref) }
        }
        val oldEnd = s.endTime ?: s.wakeTime
        // Heure inchangée : on garde l'instant exact plutôt que la minute ronde.
        val start = if (bedMin == Clock.minuteOfDay(s.startTime)) s.startTime else near(s.startTime, bedMin)
        val end = if (wakeMin == Clock.minuteOfDay(oldEnd)) oldEnd else near(oldEnd, wakeMin)
        viewModelScope.launch {
            val error = c.nightProcessor.editTimes(id, start, end)
            if (error == null) { load(); onDone() } else _ui.value = _ui.value.copy(editError = error)
        }
    }

    fun clearEditError() { _ui.value = _ui.value.copy(editError = null) }

    fun mergeWithSibling() {
        val other = _ui.value.sibling ?: return
        viewModelScope.launch {
            c.nightProcessor.mergeSessions(other.id, id)
            _ui.value = _ui.value.copy(deleted = true) // la nuit regroupée s'ouvre sur l'écran du matin
        }
    }

    fun delete() {
        viewModelScope.launch {
            c.sleepRepository.delete(id)
            c.nightProcessor.recomputeStreak()
            _ui.value = _ui.value.copy(deleted = true)
        }
    }
}
