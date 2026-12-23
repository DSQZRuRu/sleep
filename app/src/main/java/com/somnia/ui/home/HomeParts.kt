package com.somnia.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.data.db.SleepSessionEntity
import com.somnia.domain.sleep.SleepScoreCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.tracking.TrackingStatus
import com.somnia.ui.components.ActionTile
import com.somnia.ui.components.BigStat
import com.somnia.ui.components.GlowRing
import com.somnia.ui.components.NightDial
import com.somnia.ui.components.Pill
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StageBar
import com.somnia.ui.components.TimeStepper
import com.somnia.ui.components.pressable
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.SomniaColors

/** Texte du compte à rebours vers le coucher idéal. */
internal fun countdown(nowMin: Int, bedMin: Int): String {
    val d = TimeMath.diff(bedMin, nowMin)
    return when {
        d > 15 -> "dans ${TimeMath.formatDuration(d)}"
        d >= -15 -> "c'est l'heure ✦"
        d >= -240 -> "${TimeMath.formatDuration(-d)} de retard"
        else -> "dans ${TimeMath.formatDuration(TimeMath.normalize(bedMin - nowMin))}"
    }
}

/**
 * Carte « Ce soir » : cadran 24 h (coucher → réveil), compte à rebours, réglage du réveil
 * et bouton principal pour lancer la nuit.
 */
@Composable
internal fun NightHero(
    ui: HomeUi,
    nowMin: Int,
    trackingLive: TrackingStatus,
    onAlarmToggle: (Boolean) -> Unit,
    onWakeChange: (Int) -> Unit,
    onStart: () -> Unit,
) {
    val ideal = ui.options.firstOrNull { it.ideal }
    val wake = ui.profile.targetWakeMin
    val context = androidx.compose.ui.platform.LocalContext.current
    val wakeDay = remember(nowMin, ui.profile, ui.alarmTonight) {
        com.somnia.domain.alarm.AlarmPlan.dayWord(com.somnia.alarm.AlarmSync.upcoming(context, ui.profile),
            java.time.ZonedDateTime.now(com.somnia.data.repository.Clock.zone()))
    }
    var editWake by remember { mutableStateOf(false) }
    SomniaCard(accent = SomniaColors.Lavender) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Ce soir", Modifier.weight(1f))
            Pill("${ideal?.cycles ?: ui.profile.preferredCycles} cycles · ${TimeMath.formatDuration((ideal?.cycles ?: ui.profile.preferredCycles) * ui.profile.cycleMin)}",
                SomniaColors.Teal)
        }
        val compact = com.somnia.ui.components.isCompact()
        val lines: @Composable (Modifier) -> Unit = { m ->
            TimeLine("☾", "Coucher", TimeMath.format(ui.idealBed), SomniaColors.Lavender, m)
            TimeLine(if (ui.alarmTonight) "⏰" else "🔕", "Réveil", if (ui.alarmTonight) TimeMath.format(wake) else "libre",
                if (ui.alarmTonight) SomniaColors.Gold else SomniaColors.Muted, m, onClick = { editWake = !editWake })
        }
        val alternative: @Composable () -> Unit = {
            ui.options.filter { !it.ideal && it.recommended }.take(1).forEach {
                Text("ou ${TimeMath.format(it.bedtimeMin)} · ${it.cycles} cycles", style = MaterialTheme.typography.bodySmall,
                    color = SomniaColors.Muted)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.Start) {
            NightDial(ui.idealBed, wake, nowMin, Modifier.size(if (compact) 190.dp else 158.dp), alarmOn = ui.alarmTonight) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("COUCHER", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                    Text(TimeMath.format(ui.idealBed), style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Moon)
                    Text(countdown(nowMin, ui.idealBed), style = MaterialTheme.typography.labelMedium, color = SomniaColors.Lavender,
                        textAlign = TextAlign.Center)
                }
            }
            if (!compact) {
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    lines(Modifier.fillMaxWidth())
                    alternative()
                }
            }
        }
        if (compact) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { lines(Modifier.weight(1f)) }
            alternative()
        }

        // Réveil : interrupteur + réglage de l'heure (repliable)
        Row(
            Modifier.fillMaxWidth().background(Color(0x22000000), RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).pressable { editWake = !editWake }) {
                Text(if (ui.alarmTonight) "Réveil $wakeDay · ${TimeMath.format(wake)}" else "Pas de réveil $wakeDay",
                    style = MaterialTheme.typography.titleSmall)
                Text(
                    if (!ui.alarmTonight) "Réveil naturel, sans alarme"
                    else if (ui.profile.smartAlarmEnabled) "En sommeil léger, jusqu'à ${ui.profile.smartWindowMin} min avant · modifier"
                    else "À l'heure exacte · modifier",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
            Switch(ui.alarmTonight, onAlarmToggle, colors = SwitchDefaults.colors(checkedTrackColor = SomniaColors.Gold,
                checkedThumbColor = SomniaColors.Night))
        }
        AnimatedVisibility(editWake && ui.alarmTonight) {
            TimeStepper(wake, onWakeChange, Modifier.fillMaxWidth().padding(vertical = 2.dp), step = 5)
        }
        if (trackingLive.running && trackingLive.napMinutes == null) {
            val at = trackingLive.alarmAt
            Text(
                if (at == null) "🔕 Suivi en cours : aucun réveil programmé cette nuit."
                else "⏰ Suivi en cours : réveil programmé à ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(at))}" +
                    if (ui.profile.smartAlarmEnabled) " (jusqu'à ${ui.profile.smartWindowMin} min avant, en sommeil léger)." else ".",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold,
            )
        }
        if (ui.alarmTonight) com.somnia.ui.components.AlarmHealthPanel()
        Spacer(Modifier.height(2.dp))
        GameButton(
            if (trackingLive.running) "Afficher l'écran de nuit" else "Commencer ma nuit",
            onClick = onStart, modifier = Modifier.fillMaxWidth(), height = 60.dp, leading = "☾",
        )
        Text("Téléphone sur le matelas près de l'oreiller, écran éteint, branché si possible.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun TimeLine(icon: String, label: String, value: String, color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        modifier.then(if (onClick != null) Modifier.pressable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).background(color.copy(alpha = 0.16f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(icon, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
            Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}

/** Grille 2 × 2 des raccourcis du soir et de la journée. */
@Composable
internal fun QuickActions(
    excTonight: Boolean,
    excLeft: Int,
    moonName: String,
    onRitual: () -> Unit,
    onNap: () -> Unit,
    onExceptional: () -> Unit,
    onRoom: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile("🌙", "Rituel du soir", "3 min · $moonName", SomniaColors.Teal, Modifier.weight(1f).fillMaxHeight(), onClick = onRitual)
            ActionTile("☀", "Sieste", "20 ou 30 min, sans réveil groggy", SomniaColors.Gold, Modifier.weight(1f).fillMaxHeight(), onClick = onNap)
        }
        Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile(
                "✦", if (excTonight) "Soirée exceptionnelle" else "Cette nuit, je veille",
                if (excTonight) "Active ce soir · toucher pour annuler" else "Série protégée · $excLeft restante(s) cette semaine",
                Color(0xFFFF8FB1), Modifier.weight(1f).fillMaxHeight(), badge = if (excTonight) "ON" else null, onClick = onExceptional,
            )
            ActionTile("🛏", "Chambre", "Décorer, habiller Brumi", SomniaColors.Lavender, Modifier.weight(1f).fillMaxHeight(), onClick = onRoom)
        }
    }
}

/** Feuille de choix de la sieste. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NapSheet(onDismiss: () -> Unit, onStart: (Int) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SomniaColors.Surface) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("☀ Sieste", style = MaterialTheme.typography.headlineSmall)
            Text("Somnia vous réveille avant le sommeil profond pour éviter de se lever groggy. Les siestes ne comptent pas dans vos nuits.",
                style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted)
            listOf(20 to "Flash · remet d'aplomb", 30 to "Récupération · idéal après une nuit courte").forEach { (m, desc) ->
                Row(
                    Modifier.fillMaxWidth().pressable { onStart(m) }
                        .background(SomniaColors.Gold.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .border(1.dp, SomniaColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("$m", style = MaterialTheme.typography.displaySmall, color = SomniaColors.Gold)
                    Text(" min", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Gold)
                    Spacer(Modifier.width(16.dp))
                    Text(desc, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("›", style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Gold)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Dernière nuit : anneau de score, durées clés et répartition des phases. */
@Composable
internal fun LastNightCard(n: SleepSessionEntity) {
    SomniaCard {
        SectionLabel("Dernière nuit")
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlowRing(n.score / 100f, Modifier.size(96.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${n.score}", style = MaterialTheme.typography.headlineMedium)
                    Text("SCORE", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(SleepScoreCalculator.label(n.score), style = MaterialTheme.typography.titleMedium, color = SomniaColors.Lavender)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    BigStat(TimeMath.formatDuration(n.totalSleepMin), "Sommeil")
                    BigStat(TimeMath.formatDuration(n.deepMin), "Profond", color = SomniaColors.Light)
                }
            }
        }
        if (n.lightMin + n.deepMin + n.awakeMin > 0) {
            StageBar(n.lightMin, n.deepMin, n.awakeMin)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend(SomniaColors.Deep, "Profond"); Legend(SomniaColors.Light, "Léger"); Legend(SomniaColors.Awake, "Éveillé")
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(Brush.radialGradient(listOf(color, color)), RoundedCornerShape(50)))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
    }
}
