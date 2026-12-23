package com.somnia.ui.coach

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.ProfileRepository
import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.TimeMath
import com.somnia.domain.tips.CoachPrograms
import com.somnia.domain.tips.SleepTipsCatalog
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.SomniaColors

/** Le coach : plan du soir, programmes de 7 jours, tendances personnelles et bibliothèque de conseils. */
@Composable
fun CoachScreen(vm: CoachViewModel, onOpenRitual: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var libraryOpen by remember { mutableStateOf(false) }
    var openTip by remember { mutableStateOf<String?>(null) }
    val chrono = ProfileRepository.chronotype(ui.profile)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            com.somnia.ui.components.ScreenHeader("Coach",
                "Chronotype : ${chrono.label}" + if (ui.debtMin >= 60) " · dette de sommeil : ${TimeMath.formatDuration(ui.debtMin)}" else "")
        }

        // --- Plan du soir ---
        item {
            SomniaCard(accent = SomniaColors.Lavender) {
                SectionLabel("Votre plan pour ce soir")
                ui.plan.forEach { step ->
                    Row(verticalAlignment = Alignment.Top) {
                        Text(step.emoji, style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(32.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(step.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                step.timeMin?.let { Text(TimeMath.format(it), style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold) }
                            }
                            Text(step.reason, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        }
                    }
                }
                OutlinedButton(onClick = onOpenRitual, modifier = Modifier.fillMaxWidth()) { Text("Ouvrir le rituel du soir") }
            }
        }

        // --- Repère personnel (ressenti au réveil) ---
        ui.need?.bestDuration?.let { best ->
            item {
                SomniaCard(accent = SomniaColors.Gold) {
                    SectionLabel("🎯 Votre repère personnel")
                    Text("Vous vous sentez le mieux après ${TimeMath.formatDuration(best.fromMin)} – ${TimeMath.formatDuration(best.fromMin + 30)} de sommeil " +
                        "(d'après ${ui.need?.nights ?: 0} matins notés).", style = MaterialTheme.typography.bodyMedium)
                    val current = ui.profile.preferredCycles
                    val sug = ui.suggestedCycles
                    val sugBed = ui.suggestedBed
                    if (sug != null && sugBed != null) {
                        Text("Somnia vise aujourd'hui $current cycles. Avec $sug cycles, votre coucher idéal passerait à ${TimeMath.format(sugBed)}.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        com.somnia.ui.game.GameButton("Adopter $sug cycles", onClick = vm::adoptSuggestedCycles, color = SomniaColors.Gold,
                            height = 46.dp, leading = "🎯", modifier = Modifier.fillMaxWidth())
                    } else {
                        val target = current * ui.profile.cycleMin
                        val aligned = kotlin.math.abs(target - (best.fromMin + 15)) <= 30
                        Text(
                            if (aligned) "C'est déjà ce que vise votre profil ($current cycles) : continuez comme ça."
                            else "Votre profil vise ${TimeMath.formatDuration(target)} ($current cycles). Somnia garde cette durée : " +
                                "chez l'adulte, 7 à 9 h restent le repère, même si quelques nuits différentes semblent réussies.",
                            style = MaterialTheme.typography.bodySmall, color = if (aligned) SomniaColors.Teal else SomniaColors.Muted)
                    }
                }
            }
        }

        // --- Programme en cours ou choix d'un programme ---
        val program = ui.program
        val progress = ui.progress
        if (program != null && progress != null) {
            item {
                SomniaCard(accent = SomniaColors.Gold) {
                    SectionLabel("Programme en cours · jour ${progress.todayIndex + 1} / ${program.days}")
                    Text("${program.emoji} ${program.title}", style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        progress.days.forEachIndexed { i, d ->
                            Box(
                                Modifier.size(34.dp).background(
                                    when (d.success) {
                                        true -> SomniaColors.Teal
                                        false -> SomniaColors.Awake.copy(alpha = 0.5f)
                                        null -> if (i == progress.todayIndex) SomniaColors.Lavender.copy(alpha = 0.4f) else SomniaColors.tint(0.13f)
                                    }, CircleShape,
                                ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(when (d.success) { true -> "✓"; false -> "✕"; null -> "${i + 1}" },
                                    style = MaterialTheme.typography.labelLarge, color = SomniaColors.OnAccent)
                            }
                        }
                    }
                    val today = progress.days.getOrNull(progress.todayIndex)
                    if (!progress.finished && today != null) {
                        Text("Mission de ce soir", style = MaterialTheme.typography.labelLarge, color = SomniaColors.Muted)
                        Text(today.mission, style = MaterialTheme.typography.titleMedium, color = SomniaColors.Gold)
                    }
                    Text("${progress.successes} / ${program.required} réussites nécessaires · récompense ✦ ${program.rewardStardust}",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    when {
                        progress.succeeded && !ui.coach.claimed ->
                            GameButton("Récupérer ✦ ${program.rewardStardust}", onClick = vm::claim, color = SomniaColors.Gold,
                                height = 48.dp, modifier = Modifier.fillMaxWidth())
                        progress.finished ->
                            Column {
                                Text("Programme terminé. Pas assez de réussites cette fois : on recommence quand vous voulez.",
                                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                                TextButton(onClick = vm::abandon) { Text("Choisir un autre programme") }
                            }
                        else -> TextButton(onClick = vm::abandon) { Text("Abandonner le programme") }
                    }
                }
            }
        } else {
            item { SectionLabel("Programmes de 7 jours" + if (ui.coach.completed > 0) " · ${ui.coach.completed} réussi(s)" else "") }
            items(CoachPrograms.all, key = { it.id }) { p ->
                SomniaCard {
                    Text("${p.emoji} ${p.title}", style = MaterialTheme.typography.titleMedium)
                    Text(p.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (com.somnia.ui.components.isCompact()) {
                        Text("Récompense ✦ ${p.rewardStardust}", style = MaterialTheme.typography.labelLarge, color = SomniaColors.Gold)
                        OutlinedButton(onClick = { vm.start(p) }, modifier = Modifier.fillMaxWidth()) { Text("Commencer ce soir") }
                    } else Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Récompense ✦ ${p.rewardStardust}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = SomniaColors.Gold)
                        OutlinedButton(onClick = { vm.start(p) }) { Text("Commencer ce soir") }
                    }
                }
            }
        }

        // --- Tendances personnelles ---
        item {
            SomniaCard(accent = SomniaColors.Teal) {
                SectionLabel("Ce que vos nuits révèlent")
                if (ui.insights.isEmpty()) {
                    Text(
                        "Chaque matin, touchez ce qui s'est passé la veille (caféine, sport, écrans…). Dès qu'un facteur compte " +
                            "${FactorInsights.MIN_EACH} nuits avec et ${FactorInsights.MIN_EACH} sans, son effet sur VOTRE sommeil apparaît ici. " +
                            "Nuits renseignées : ${ui.taggedNights}.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                    )
                } else {
                    ui.insights.take(5).forEach { Text("${it.factor.emoji} ${it.sentence()}", style = MaterialTheme.typography.bodyMedium) }
                    Text("Corrélations observées sur vos ${ui.taggedNights} nuits renseignées, pas des preuves.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
        }

        // --- Bibliothèque (repliée) ---
        item {
            Row(Modifier.fillMaxWidth().clickable { libraryOpen = !libraryOpen; if (libraryOpen) vm.tipRead() }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Bibliothèque · ${SleepTipsCatalog.all.size} conseils sourcés", Modifier.weight(1f))
                Text(if (libraryOpen) "▲" else "▼", color = SomniaColors.Muted)
            }
        }
        if (libraryOpen) items(SleepTipsCatalog.all, key = { it.id }) { tip ->
            SomniaCard(Modifier.clickable { openTip = if (openTip == tip.id) null else tip.id }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tip.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(tip.category, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                }
                AnimatedVisibility(openTip == tip.id) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(tip.body, color = SomniaColors.Muted)
                        Text("Source : ${tip.source}", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = SomniaColors.Muted)
                    }
                }
            }
        }
        item {
            Spacer(Modifier.size(4.dp))
            Text("Somnia n'est pas un dispositif médical. En cas de troubles persistants (insomnie, ronflements importants, somnolence dans la journée), consultez un professionnel de santé.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
        }
    }
}
