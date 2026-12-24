package com.somnia.ui.coach

import com.somnia.ui.components.InkShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.Clock
import com.somnia.data.repository.ProfileRepository
import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.TimeMath
import com.somnia.domain.tips.CoachPlan
import com.somnia.domain.tips.CoachProgram
import com.somnia.domain.tips.CoachPrograms
import com.somnia.domain.tips.PlanItem
import com.somnia.domain.tips.ProgramProgress
import com.somnia.domain.tips.SleepTip
import com.somnia.domain.tips.SleepTipsCatalog
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SegmentedPills
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay

private enum class CoachView(val label: String) { TONIGHT("Ce soir"), PROGRAMS("Programmes"), TIPS("Conseils") }

/** Le coach : quoi faire maintenant, un programme à suivre, et les conseils pour les curieux. */
@Composable
fun CoachScreen(vm: CoachViewModel, onOpenRitual: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(CoachView.TONIGHT) }
    val now by produceState(Clock.minuteOfDay(System.currentTimeMillis())) {
        while (true) { delay(20_000); value = Clock.minuteOfDay(System.currentTimeMillis()) }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.somnia.ui.components.ScreenHeader("Coach")
            SegmentedPills(CoachView.entries.map { it to it.label }, view, { view = it })
        }
        key(view) {
            var open by rememberSaveable { mutableStateOf<String?>(null) }
            var category by rememberSaveable { mutableStateOf<String?>(null) }
            val toggle: (String) -> Unit = { open = if (open == it) null else it }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (view) {
                    CoachView.TONIGHT -> {
                        val at = CoachPlan.at(ui.plan, now, ui.profile.targetWakeMin)
                        if (ui.plan.isNotEmpty()) item { NowCard(ui, at, onOpenRitual) }
                        ui.program?.let { p -> ui.progress?.let { pr -> item { MissionCard(p, pr) { view = CoachView.PROGRAMS } } } }
                        if (ui.plan.isNotEmpty()) item { PlanCard(ui.plan, at, open, toggle) }
                    }
                    CoachView.PROGRAMS -> programs(ui, vm, open, toggle)
                    CoachView.TIPS -> tips(ui, vm, open, category, { category = it }) { id ->
                        if (open != id) vm.tipRead() // quête « Petite lecture »
                        toggle(id)
                    }
                }
            }
        }
    }
}

// --- Ce soir ---

/** Brumi annonce la prochaine étape de la soirée. */
@Composable
private fun NowCard(ui: CoachUi, at: CoachPlan.Now, onOpenRitual: () -> Unit) {
    val next = at.next
    SomniaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CompanionView(ui.stage, if (at.asleepTime) com.somnia.domain.game.CompanionMood.SLEEPY else ui.mood, Modifier.size(96.dp), outfit = ui.outfit)
            Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                when {
                    at.asleepTime -> {
                        SectionLabel("En ce moment")
                        Text("C'est l'heure de dormir", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
                        Text("Le reste peut attendre demain. Pas sommeil ? Le rituel aide à relâcher la pression.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                    next != null -> {
                        SectionLabel(if (at.inMin < 1) "Maintenant" else "Dans ${TimeMath.formatDuration(at.inMin)}")
                        Text(next.title, style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
                        Text("À ${next.timeMin?.let(TimeMath::format)}. " + if (ui.debtMin >= 60) "Il vous manque ${TimeMath.formatDuration(ui.debtMin)} de sommeil : ce soir compte." else "Une étape à la fois.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
            }
        }
        // Le rituel n'est mis en avant qu'à l'approche du coucher.
        val ritualTime = at.asleepTime || next?.title == "Au lit" || (next?.title == "Rituel du soir" && at.inMin <= 60)
        GameButton("Rituel du soir", onClick = onOpenRitual, leading = "🌙", height = 48.dp, modifier = Modifier.fillMaxWidth(),
            color = if (ritualTime) SomniaColors.Lavender else SomniaColors.Teal)
    }
}

/** La soirée en frise : ce qui est passé, ce qui vient ; toucher une étape explique pourquoi. */
@Composable
private fun PlanCard(plan: List<PlanItem>, at: CoachPlan.Now, open: String?, onToggle: (String) -> Unit) {
    SomniaCard(accent = SomniaColors.Lavender) {
        SectionLabel("Votre soirée, étape par étape")
        Column {
            val steps = plan.filter { it.timeMin != null }
            steps.forEachIndexed { i, step ->
                val done = step in at.done
                val isNext = step == at.next
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(InkShape(16.dp)).clickable { onToggle(step.title) }) {
                    // Fil vertical continu, avec une perle par étape
                    val line = if (done) SomniaColors.BarGood else SomniaColors.tint(0.25f)
                    val above = if (done || isNext && i > 0) SomniaColors.BarGood else SomniaColors.tint(0.25f)
                    Box(Modifier.width(44.dp).fillMaxHeight().drawBehind {
                        val x = size.width / 2; val c = 26.dp.toPx()
                        if (i > 0) drawLine(above, Offset(x, 0f), Offset(x, c), 3.dp.toPx())
                        if (i < steps.lastIndex) drawLine(line, Offset(x, c), Offset(x, size.height), 3.dp.toPx())
                    }, contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.padding(top = 8.dp).size(36.dp).background(if (done) SomniaColors.BarGood else SomniaColors.SurfaceHigh, CircleShape)
                            .then(if (isNext) Modifier.border(2.5.dp, SomniaColors.Lavender, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
                            Text(if (done) "✓" else step.emoji, style = MaterialTheme.typography.titleMedium, color = if (done) Color.White else SomniaColors.Moon)
                        }
                    }
                    Column(Modifier.weight(1f).padding(start = 8.dp, top = 14.dp, bottom = 14.dp)) {
                        Row {
                            Text(step.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = if (done) SomniaColors.Muted else SomniaColors.Moon)
                            Text(TimeMath.format(step.timeMin!!), style = MaterialTheme.typography.titleSmall, color = if (done) SomniaColors.Muted else SomniaColors.Gold)
                        }
                        AnimatedVisibility(open == step.title) {
                            Text(step.reason, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        }
                    }
                }
            }
        }
        plan.filter { it.timeMin == null }.forEach { tip ->
            Column(Modifier.fillMaxWidth().clip(InkShape(18.dp)).background(SomniaColors.Well).clickable { onToggle(tip.title) }.padding(12.dp)) {
                Text("${tip.emoji} ${tip.title}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
                AnimatedVisibility(open == tip.title) {
                    Text(tip.reason, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
        }
        Text("Touchez une étape pour savoir pourquoi.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}

@Composable
private fun MissionCard(p: CoachProgram, progress: ProgramProgress, onOpen: () -> Unit) {
    SomniaCard(Modifier.clickable(onClick = onOpen), accent = SomniaColors.Gold) {
        SectionLabel("${p.emoji} ${p.title} · jour ${progress.todayIndex + 1} sur ${p.days}")
        Text(
            if (progress.succeeded) "Programme réussi : votre récompense vous attend"
            else if (progress.finished) "Programme terminé" else progress.days[progress.todayIndex].mission,
            style = MaterialTheme.typography.titleMedium, color = SomniaColors.Gold,
        )
    }
}

// --- Programmes ---

private fun LazyListScope.programs(ui: CoachUi, vm: CoachViewModel, open: String?, onToggle: (String) -> Unit) {
    val program = ui.program
    val progress = ui.progress
    if (program != null && progress != null) {
        item { ActiveProgram(ui, program, progress, vm) }
        return
    }
    val rec = ui.recommended
    if (rec != null) item {
        val (p, why) = rec
        SomniaCard(accent = SomniaColors.Gold) {
            SectionLabel("Conseillé pour vous")
            Text("${p.emoji} ${p.title}", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
            Text(why, style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
            Text(p.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            Facts(p)
            GameButton("Commencer ce soir", onClick = { vm.start(p) }, color = SomniaColors.Gold, height = 50.dp, modifier = Modifier.fillMaxWidth())
        }
    }
    item { SectionLabel("Autres programmes de 7 jours" + if (ui.coach.completed > 0) " · ${ui.coach.completed} réussi${if (ui.coach.completed > 1) "s" else ""}" else "") }
    items(CoachPrograms.all.filter { it.id != rec?.first?.id }, key = { it.id }) { p ->
        SomniaCard(Modifier.clickable { onToggle(p.id) }, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${p.emoji} ${p.title}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
                Text("✦ ${p.rewardStardust}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
            }
            AnimatedVisibility(open == p.id) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(p.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    GameButton("Commencer ce soir", onClick = { vm.start(p) }, height = 46.dp, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Facts(p: CoachProgram) {
    Text("${p.days} soirs · ${p.required} réussites pour gagner · ✦ ${p.rewardStardust}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
}

@Composable
private fun ActiveProgram(ui: CoachUi, program: CoachProgram, progress: ProgramProgress, vm: CoachViewModel) {
    var confirm by remember { mutableStateOf(false) }
    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("Programme en cours")
        Text("${program.emoji} ${program.title}", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
        ProgramPath(ui, progress)
        Text("${progress.successes} réussite${if (progress.successes > 1) "s" else ""} sur ${program.required} · récompense ✦ ${program.rewardStardust}",
            style = MaterialTheme.typography.titleSmall, color = SomniaColors.Muted)
        if (!progress.finished && !progress.succeeded) Column(
            Modifier.fillMaxWidth().background(SomniaColors.Well, InkShape(20.dp)).padding(14.dp),
        ) {
            Text("Mission de ce soir", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            Text(progress.days[progress.todayIndex].mission, style = MaterialTheme.typography.titleMedium, color = SomniaColors.Gold)
            Text("Vérifiée toute seule sur la nuit enregistrée.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        when {
            progress.succeeded && !ui.coach.claimed ->
                GameButton("Récupérer ✦ ${program.rewardStardust}", onClick = vm::claim, color = SomniaColors.Gold, height = 50.dp, modifier = Modifier.fillMaxWidth())
            progress.finished -> {
                Text("Pas assez de réussites cette fois : on recommence quand vous voulez.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                GameButton("Choisir un autre programme", onClick = vm::abandon, height = 46.dp, modifier = Modifier.fillMaxWidth())
            }
            else -> TextButton(onClick = { confirm = true }) { Text("Abandonner le programme", color = SomniaColors.Muted) }
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Abandonner ce programme ?") },
        text = { Text("Les soirs déjà réussis ne seront pas gardés.") },
        confirmButton = { TextButton(onClick = { confirm = false; vm.abandon() }) { Text("Abandonner") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Continuer") } },
    )
}

/** Sept pierres de gué : Brumi se tient sur celle de ce soir. */
@Composable
private fun ProgramPath(ui: CoachUi, progress: ProgramProgress) {
    val n = progress.days.size
    val summary = "Jour ${progress.todayIndex + 1} sur $n, ${progress.successes} soirs réussis"
    BoxWithConstraints(Modifier.fillMaxWidth().height(134.dp).clearAndSetSemantics { contentDescription = summary }) {
        val slot = maxWidth / n
        val stone = minOf(slot * 0.82f, 38.dp)
        fun y(i: Int) = if (i % 2 == 0) 112.dp else 88.dp
        val trail = SomniaColors.tint(0.3f)
        Box(Modifier.fillMaxSize().drawBehind {
            for (i in 0 until n - 1) drawLine(trail, Offset(slot.toPx() * (i + 0.5f), y(i).toPx()), Offset(slot.toPx() * (i + 1.5f), y(i + 1).toPx()),
                3.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 8.dp.toPx())))
        })
        progress.days.forEachIndexed { i, d ->
            val today = i == progress.todayIndex
            Box(
                Modifier.offset(x = slot * (i + 0.5f) - stone / 2, y = y(i) - stone / 2).size(stone)
                    .background(if (d.success == true) SomniaColors.BarGood else SomniaColors.SurfaceHigh, CircleShape)
                    .border(2.5.dp, if (today) SomniaColors.Lavender else SomniaColors.tint(if (d.success == true) 0f else 0.2f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(when (d.success) { true -> "✓"; false -> "–"; null -> if (i == n - 1) "🎁" else "${i + 1}" },
                    style = MaterialTheme.typography.labelLarge, color = if (d.success == true) Color.White else SomniaColors.Moon)
            }
        }
        val pos by animateFloatAsState(progress.todayIndex.toFloat(), tween(900), label = "pas")
        val brumi = 62.dp
        CompanionView(ui.stage, ui.mood, Modifier.size(brumi)
            .offset(x = (slot * (pos + 0.5f) - brumi / 2).coerceIn(0.dp, maxWidth - brumi), y = y(progress.todayIndex) - stone / 2 - brumi * 0.90f), outfit = ui.outfit)
    }
}

// --- Conseils ---

private val categoryIcons = mapOf("Durée" to "⏳", "Régularité" to "🔁", "Lumière" to "☀️", "Alimentation" to "☕", "Activité" to "🏃", "Rituel" to "🛁",
    "Environnement" to "❄️", "Insomnie" to "🛏️", "Sieste" to "💤", "Chronotype" to "🦉")

private fun LazyListScope.tips(ui: CoachUi, vm: CoachViewModel, open: String?, category: String?, onCategory: (String?) -> Unit, onToggle: (String) -> Unit) {
    item { RevealCard(ui) }
    ui.need?.bestDuration?.takeIf { it.nights >= 3 }?.let { best -> item { NeedCard(ui, best, vm) } }
    item {
        val chrono = ProfileRepository.chronotype(ui.profile)
        SomniaCard {
            SectionLabel("Votre horloge")
            Text("🦉 ${chrono.label}", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
            Text(
                if (chrono.bedtimeShiftMin > 0) "Elle tend vers le soir : la lumière dès le lever et des écrans tamisés le soir l'aident à avancer."
                else if (chrono.bedtimeShiftMin < 0) "Elle tend vers le matin : gardez un lever stable le week-end pour ne pas vous décaler."
                else "Elle est flexible : la régularité des horaires reste votre meilleure alliée.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
            )
        }
    }
    val today = SleepTipsCatalog.tipOfTheDay(Clock.today())
    item { TipCard(today, "Conseil du jour", open == today.id) { onToggle(today.id) } }
    item {
        Column {
            SectionLabel("Bibliothèque")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(category == null, { onCategory(null) }, { Text("Tous") }, colors = chipColors())
                SleepTipsCatalog.all.map { it.category }.distinct().forEach { c ->
                    FilterChip(category == c, { onCategory(if (category == c) null else c) }, { Text("${categoryIcons[c] ?: "✦"} $c") }, colors = chipColors())
                }
            }
        }
    }
    items(SleepTipsCatalog.all.filter { if (category == null) it.id != today.id else it.category == category }, key = { it.id }) { tip ->
        TipCard(tip, null, open == tip.id) { onToggle(tip.id) }
    }
    item {
        Text("Somnia n'est pas un dispositif médical. En cas de troubles persistants (insomnie, ronflements importants, somnolence dans la journée), consultez un professionnel de santé.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun chipColors() = androidx.compose.material3.FilterChipDefaults.filterChipColors(
    selectedContainerColor = SomniaColors.Lavender, selectedLabelColor = SomniaColors.OnAccent)

@Composable
private fun TipCard(tip: SleepTip, label: String?, open: Boolean, onClick: () -> Unit) {
    SomniaCard(Modifier.clickable(onClick = onClick), accent = if (label != null) SomniaColors.Gold else SomniaColors.Lavender, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(SomniaColors.Well, CircleShape), contentAlignment = Alignment.Center) {
                Text(categoryIcons[tip.category] ?: "✦", style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(label ?: tip.category, style = MaterialTheme.typography.bodySmall, color = if (label != null) SomniaColors.Gold else SomniaColors.Muted)
                Text(tip.title, style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
            }
            Text(if (open) "▲" else "▼", color = SomniaColors.Muted)
        }
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tip.body, style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
                Text("Source : ${tip.source}", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = SomniaColors.Muted)
            }
        }
    }
}

/** Effet de vos habitudes sur vos propres nuits. */
@Composable
private fun RevealCard(ui: CoachUi) {
    SomniaCard(accent = SomniaColors.Teal) {
        SectionLabel("Ce que vos nuits révèlent")
        if (ui.insights.isEmpty()) {
            Text("Chaque matin, touchez ce qui s'est passé la veille : caféine, sport, écrans…", style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
            Text("Dès qu'une habitude compte ${FactorInsights.MIN_EACH} nuits avec et ${FactorInsights.MIN_EACH} sans, son effet sur votre sommeil apparaît ici. " +
                "Nuits renseignées\u00A0: ${ui.taggedNights}.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        } else {
            ui.insights.take(5).forEach {
                Row(Modifier.padding(vertical = 2.dp)) {
                    Text(it.factor.emoji, Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium)
                    Text(it.sentence(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
                }
            }
            Text("Observé sur vos ${ui.taggedNights} nuits renseignées : des tendances, pas des preuves.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
    }
}

@Composable
private fun NeedCard(ui: CoachUi, best: com.somnia.domain.sleep.PersonalNeed.Bucket, vm: CoachViewModel) {
    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("🎯 Votre bonne durée")
        Text("Vous vous sentez le mieux après ${TimeMath.formatDuration(best.fromMin)} à ${TimeMath.formatDuration(best.fromMin + 30)} de sommeil.",
            style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
        val current = ui.profile.preferredCycles
        val sug = ui.suggestedCycles
        val sugBed = ui.suggestedBed
        if (sug != null && sugBed != null) {
            Text("Somnia vise aujourd'hui $current cycles. Avec $sug cycles, votre coucher idéal passerait à ${TimeMath.format(sugBed)}.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            GameButton("Adopter $sug cycles", onClick = vm::adoptSuggestedCycles, color = SomniaColors.Gold, height = 46.dp, modifier = Modifier.fillMaxWidth())
        } else {
            val target = current * ui.profile.cycleMin
            val aligned = kotlin.math.abs(target - (best.fromMin + 15)) <= 30
            Text(
                if (aligned) "C'est déjà ce que vise votre profil ($current cycles) : continuez comme ça."
                else "Votre profil vise ${TimeMath.formatDuration(target)} ($current cycles). Somnia garde cette durée : chez l'adulte, 7 à 9 h restent le repère.",
                style = MaterialTheme.typography.bodySmall, color = if (aligned) SomniaColors.Teal else SomniaColors.Muted,
            )
        }
    }
}
