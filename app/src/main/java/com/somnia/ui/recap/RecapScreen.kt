package com.somnia.ui.recap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.FitText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.somnia.AppContainer
import com.somnia.data.repository.Clock
import com.somnia.data.repository.toSummary
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.game.WeekKey
import com.somnia.domain.game.WeeklyRecap
import com.somnia.domain.game.WeeklyRecapCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StatItem
import com.somnia.ui.game.SparkleBurst
import com.somnia.ui.history.nightTitle
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class RecapUi(
    val recap: WeeklyRecap? = null,
    val bestTitle: String? = null,
    val range: String = "",
    val stage: CompanionStage = CompanionStage.EGG,
    val mood: CompanionMood = CompanionMood.CALM,
    /** Sommeil de chaque nuit, du lundi au dimanche (null : pas de nuit suivie). */
    val week: List<Int?> = List(7) { null },
    /** Écart avec la semaine précédente, si elle compte au moins 3 nuits. */
    val sleepDelta: Int? = null,
    /** Créatures passées dans la semaine et nombre de visites. */
    val visitors: List<Pair<DreamCreature, Int>> = emptyList(),
)

/** Bilan d'une semaine (lundi → dimanche). [weeksAgo] = 0 pour la semaine en cours. */
class RecapViewModel(private val c: AppContainer, private val weeksAgo: Int) : ViewModel() {
    private val _ui = MutableStateFlow(RecapUi())
    val ui: StateFlow<RecapUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            val monday = WeekKey.mondayOf(Clock.today()) - 7L * weeksAgo
            val from = Clock.startOfDayMillis(monday) + 12 * 3_600_000L
            val to = from + 7 * 86_400_000L
            val sessions = c.sleepRepository.processedBetween(from, to).filter { !it.isNap }
            val before = c.sleepRepository.processedBetween(from - 7 * 86_400_000L, from).filter { !it.isNap }
            val catches = c.database.gameDao().catchesBetween(from, to + 12 * 3_600_000L)
            val recap = WeeklyRecapCalculator.compute(WeekKey.of(monday), sessions.map { it.toSummary() }, catches.size)
            val best = recap.best?.let { b -> sessions.firstOrNull { it.id == b.sessionId } }
            val game = c.gameRepository.state.first()
            val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH)
            _ui.value = RecapUi(
                recap = recap,
                bestTitle = best?.let { nightTitle(it) },
                range = "Du ${LocalDate.ofEpochDay(monday).format(fmt)} au ${LocalDate.ofEpochDay(monday + 6).format(fmt)}",
                stage = CompanionStage.forCare(game.companionCare),
                mood = CompanionLogic.mood(sessions.takeLast(3).map { it.score }),
                week = List(7) { d -> sessions.filter { Clock.nightDay(it.startTime) == monday + d }.maxOfOrNull { it.totalSleepMin } },
                sleepDelta = if (before.size >= 3 && sessions.size >= 3) recap.avgSleepMin - before.sumOf { it.totalSleepMin } / before.size else null,
                visitors = catches.groupingBy { it.creatureId }.eachCount().toList().sortedByDescending { it.second }
                    .mapNotNull { (id, n) -> DreamCreatureCatalog.byId(id)?.let { it to n } },
            )
        }
    }
}

@Composable
fun RecapScreen(vm: RecapViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val r = ui.recap
    var phase by remember { mutableIntStateOf(0) }
    val score = remember { Animatable(0f) }
    LaunchedEffect(r) {
        if (r == null) return@LaunchedEffect
        for (p in 1..4) { delay(350); phase = p }
        score.animateTo(r.avgScore.toFloat(), tween(1000))
    }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                Column {
                    Text("Bilan de la semaine", style = MaterialTheme.typography.headlineMedium)
                    Text(ui.range, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
            if (r == null) return@Column
            CompanionView(ui.stage, ui.mood, Modifier.size(140.dp))
            Text(r.message, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
            AnimatedVisibility(phase >= 1, enter = fadeIn() + slideInVertically { it / 3 }) {
                SomniaCard {
                    SectionLabel("Vos nuits")
                    WeekBars(ui.week)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatItem("Sommeil moyen", if (r.nights > 0) TimeMath.formatDuration(r.avgSleepMin) else "—")
                        StatItem("Régularité", r.regularity?.toString() ?: "—")
                        StatItem("Score moyen", "${score.value.toInt()}", color = SomniaColors.Lavender)
                    }
                    ui.sleepDelta?.let { d ->
                        val size = TimeMath.formatDuration(kotlin.math.abs(d))
                        Text(if (d >= 5) "▲ $size de plus par nuit que la semaine d'avant" else if (d <= -5) "▼ $size de moins par nuit que la semaine d'avant" else "Autant de sommeil que la semaine d'avant",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
            }
            AnimatedVisibility(phase >= 2 && r.best != null, enter = fadeIn() + slideInVertically { it / 3 }) {
                SomniaCard {
                    SectionLabel("Meilleure nuit")
                    Text("🏆 " + (ui.bestTitle?.replaceFirstChar { it.uppercase() } ?: "—"), style = MaterialTheme.typography.titleMedium)
                    r.best?.let { Text("Score ${it.score} · ${TimeMath.formatDuration(it.totalSleepMin)}", color = SomniaColors.Muted) }
                }
            }
            AnimatedVisibility(phase >= 3 && ui.visitors.isNotEmpty(), enter = fadeIn() + slideInVertically { it / 3 }) {
                SomniaCard {
                    SectionLabel("Ils sont passés vous voir")
                    ui.visitors.take(8).chunked(4).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (creature, n) ->
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    CreatureView(creature, Modifier.size(58.dp), animated = false)
                                    FitText(creature.name, MaterialTheme.typography.labelMedium, SomniaColors.Moon)
                                    Text(if (n > 1) "$n visites" else "1 visite", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                                }
                            }
                            repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            AnimatedVisibility(phase >= 4, enter = fadeIn() + slideInVertically { it / 3 }) {
                SomniaCard(accent = SomniaColors.Gold) {
                    SectionLabel("Cap de la semaine prochaine")
                    Text("🧭 ${r.goal}", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        SparkleBurst(if (phase >= 4 && (r?.healthyNights ?: 0) >= 3) "recap" else null, Modifier.fillMaxSize())
    }
}

/** Sept barres à l'encre, une par nuit ; la bande claire marque la zone de 7 à 9 h. */
@Composable
private fun WeekBars(week: List<Int?>) {
    val days = listOf("lundi", "mardi", "mercredi", "jeudi", "vendredi", "samedi", "dimanche")
    val spoken = week.mapIndexed { i, m -> "${days[i]} ${m?.let(TimeMath::formatDuration) ?: "non suivie"}" }.joinToString()
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Nuits de la semaine : $spoken" }) {
        Canvas(Modifier.fillMaxWidth().height(116.dp)) {
            val top = 600f // 10 h en haut du graphique
            fun y(min: Float) = size.height * (1f - min / top)
            drawRect(SomniaColors.TealFill.copy(alpha = 0.18f), Offset(0f, y(540f)), Size(size.width, y(420f) - y(540f)))
            val slot = size.width / 7
            val w = slot * 0.52f
            val r = CornerRadius(5.dp.toPx())
            week.forEachIndexed { i, min ->
                val x = slot * i + (slot - w) / 2
                if (min == null) {
                    drawLine(SomniaColors.tint(0.35f), Offset(x, size.height - 2.dp.toPx()), Offset(x + w, size.height - 2.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                } else {
                    val t = y(min.coerceAtMost(600).toFloat()).coerceAtLeast(1.dp.toPx())
                    val s = Size(w, size.height - t - 1.dp.toPx())
                    drawRoundRect(if (min in 420..540) SomniaColors.BarGood else SomniaColors.Light, Offset(x, t), s, r)
                    drawRoundRect(SomniaColors.Line, Offset(x, t), s, r, style = Stroke(1.8.dp.toPx()))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            days.forEach { Text(it.take(1).uppercase(), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = SomniaColors.Muted) }
        }
    }
}
