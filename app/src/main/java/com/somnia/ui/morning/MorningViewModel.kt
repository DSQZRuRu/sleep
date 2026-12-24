package com.somnia.ui.morning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.repository.Clock
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.StoredRewards
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CompanionMood
import com.somnia.data.repository.measured
import com.somnia.data.repository.toInput
import com.somnia.data.repository.toSummary
import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.SleepFactor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class MorningUi(
    val session: SleepSessionEntity? = null,
    val rewards: StoredRewards? = null,
    val mood: CompanionMood = CompanionMood.CALM,
    val rating: Int? = null,
    val factors: Set<SleepFactor> = emptySet(),
    val phoneNotOnBed: Boolean = false,
    /** Fin ramenée au lever probable : le téléphone est resté sur le lit, suivi lancé. */
    val riseTrimmed: Boolean = false,
    /** Minutes perdues pendant une coupure du suivi, estimées. */
    val lostMin: Int = 0,
    val fragment: String? = null,
    val dreamNote: String = "",
    /** Sommeil probable avant le lancement, en attente de confirmation (les récompenses attendent). */
    val earlierSleepFrom: Long? = null,
    val resolving: Boolean = false,
    val stage: com.somnia.domain.game.CompanionStage = com.somnia.domain.game.CompanionStage.EGG,
    val landscape: String? = null,
    val outfit: String? = null,
    /** Croquis de cette nuit, par créature ; `true` si la pose est nouvelle dans l'album. */
    val sketches: Map<String, Pair<com.somnia.domain.game.SleepPose, Boolean>> = emptyMap(),
    /** Jeu de l'accueil qui s'ouvre grâce à cette nuit. */
    val unlock: com.somnia.domain.game.Unlock? = null,
    /** Les moments de la nuit, racontés dans l'ordre. */
    val story: List<com.somnia.domain.sleep.NightStory.Moment> = emptyList(),
    /** Étoile allumée par cette nuit : ciel du mois à jour, jour de l'étoile. */
    val sky: com.somnia.domain.game.MonthSky.Sky? = null,
    /** Souvenirs ramenés par Brumi cette nuit. */
    val souvenirs: List<com.somnia.domain.game.Souvenir> = emptyList(),
    /** Trace suivie la veille au soir : créature, et est-elle venue ? */
    val track: Pair<com.somnia.domain.game.DreamCreature, Boolean>? = null,
)

class MorningViewModel(private val c: AppContainer, private val sessionId: Long) : ViewModel() {
    private val _ui = MutableStateFlow(MorningUi())
    val ui: StateFlow<MorningUi> = _ui.asStateFlow()

    init { load() }

    private fun load() {
        viewModelScope.launch {
            val session = c.sleepRepository.session(sessionId)
            val rewards = c.gameRepository.reward(sessionId)
            val recent = c.sleepRepository.history.first().take(3).map { it.score }.reversed()
            val epochs = c.sleepRepository.epochs(sessionId)
            val layout = c.gameRepository.room.first().layout
            val game = c.gameRepository.state.first()
            val care = game.companionCare
            val album = c.gameRepository.sketches.first()
            val sketches = rewards?.creatures.orEmpty().associate { cr ->
                val pose = com.somnia.domain.game.Sketches.poseFor(sessionId, cr.id, rewards?.dreamScore ?: 0)
                cr.id to (pose to (album.firstOrNull { it.creatureId == cr.id && it.pose == pose }?.count == 1))
            }
            val followed = session?.takeIf { !it.isNap }?.let { c.tracksPrefs.followed.value[Clock.nightDay(it.startTime)] }
                ?.let { com.somnia.domain.game.DreamCreatureCatalog.byId(it) }
            val nights = c.sleepRepository.history.first().filter { !it.isNap }
            _ui.value = MorningUi(
                // Seulement pour la nuit la plus récente : rouvrir une vieille nuit ne réannonce rien.
                unlock = if (nights.firstOrNull()?.id == sessionId && session?.startCandidate == null) com.somnia.domain.game.Unlock.justOpened(nights.size) else null,
                sky = session?.takeIf { !it.isNap && it.processed }?.let { s ->
                    val month = java.time.YearMonth.from(java.time.LocalDate.ofEpochDay(Clock.nightDay(s.startTime)))
                    val first = month.atDay(1).toEpochDay()
                    com.somnia.domain.game.MonthSky.Sky(month.year, month.monthValue, month.lengthOfMonth(),
                        nights.map { (Clock.nightDay(it.startTime) - first + 1).toInt() to it.score }.filter { it.first in 1..month.lengthOfMonth() }
                            .groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.max() })
                },
                souvenirs = if (nights.firstOrNull()?.id != sessionId || rewards == null) emptyList() else com.somnia.domain.game.Souvenirs.justFound(
                    com.somnia.domain.game.ExpeditionState(game.expeditionRegion, game.expeditionProgress), rewards.expeditionSteps, rewards.regionsCompleted.size),
                track = followed?.let { f -> f to (rewards?.creatures.orEmpty().any { it.id == f.id }) },
                story = if (session == null || session.isNap) emptyList() else com.somnia.domain.sleep.NightStory.of(
                    epochs.map { it.toInput() },
                    epochs.map { com.somnia.domain.sleep.SleepStage.fromCode(it.stage) },
                    rewards?.creatures.orEmpty().map { it.id }.distinct(),
                    measured = session.source == com.somnia.data.db.SessionSource.SENSORS,
                ),
                sketches = sketches,
                session = session, rewards = rewards, mood = CompanionLogic.mood(recent), rating = session?.morningRating,
                factors = SleepFactor.parse(session?.factors.orEmpty()),
                phoneNotOnBed = FactorInsights.phoneOffBed(epochs.filter { it.measured }.map { it.toInput() }),
                lostMin = epochs.count { !it.measured },
                riseTrimmed = c.reminderPrefs.riseTrimmed == sessionId,
                fragment = session?.takeIf { it.totalSleepMin >= 180 }?.let {
                    com.somnia.domain.game.DreamFragments.forNight(it.id, com.somnia.domain.game.RewardEngine.sleepType(it.toSummary()))
                },
                dreamNote = session?.dreamNote.orEmpty(),
                earlierSleepFrom = session?.startCandidate,
                stage = com.somnia.domain.game.CompanionStage.forCare(care),
                landscape = layout[com.somnia.domain.game.DecorSlot.LANDSCAPE]?.id,
                outfit = layout[com.somnia.domain.game.DecorSlot.BRUMI]?.id,
            )
        }
    }

    fun rate(value: Int) {
        _ui.value = _ui.value.copy(rating = value)
        viewModelScope.launch { c.nightProcessor.setMorningRating(sessionId, value) }
    }

    /** Réponse à la question « Dormiez-vous déjà avant de lancer la nuit ? ». */
    fun answerEarlierSleep(accept: Boolean) {
        if (_ui.value.resolving) return
        _ui.value = _ui.value.copy(resolving = true)
        viewModelScope.launch {
            c.nightProcessor.resolveStartCandidate(sessionId, accept)
            load()
        }
    }

    fun toggleFactor(f: SleepFactor) {
        val next = _ui.value.factors.let { if (f in it) it - f else it + f }
        _ui.value = _ui.value.copy(factors = next)
        viewModelScope.launch { c.sleepRepository.setFactors(sessionId, next) }
    }

    fun setDreamNote(note: String) { _ui.value = _ui.value.copy(dreamNote = note) }

    fun done() {
        val note = _ui.value.dreamNote
        viewModelScope.launch {
            c.sleepRepository.setDreamNote(sessionId, note.trim())
            c.sleepRepository.markRewardsSeen(sessionId)
        }
    }
}
