package com.somnia.ui.home

import com.somnia.ui.components.InkShape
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
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.data.db.SleepSessionEntity
import com.somnia.domain.sleep.SleepScoreCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.tracking.TrackingStatus
import com.somnia.ui.components.BigStat
import com.somnia.ui.components.GlowRing
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StageBar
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
 * Panneau du bas de l'accueil : coucher conseillé et réveil (toucher l'heure ouvre la molette).
 */
@Composable
internal fun SleepPanel(
    ui: HomeUi,
    nowMin: Int,
    trackingLive: TrackingStatus,
    onAlarmToggle: (Boolean) -> Unit,
    onWakeChange: (Int) -> Unit,
) {
    val cycles = ui.options.firstOrNull { it.ideal }?.cycles ?: ui.profile.preferredCycles
    val wake = ui.profile.targetWakeMin
    val context = androidx.compose.ui.platform.LocalContext.current
    val wakeDay = remember(nowMin, ui.profile, ui.alarmTonight) {
        com.somnia.domain.alarm.AlarmPlan.dayWord(com.somnia.alarm.AlarmSync.upcoming(context, ui.profile),
            java.time.ZonedDateTime.now(com.somnia.data.repository.Clock.zone()))
    }
    var editWake by remember { mutableStateOf(false) }
    SomniaCard(accent = SomniaColors.Lavender, padding = 12.dp) {
        val bedTile: @Composable (Modifier) -> Unit = { m ->
            TimeTile("☾", "Coucher · $cycles cycles", TimeMath.format(ui.idealBed), "${countdown(nowMin, ui.idealBed)} ", SomniaColors.Lavender, m)
        }
        val wakeTile: @Composable (Modifier) -> Unit = { m ->
            TimeTile(
                if (ui.alarmTonight) "⏰" else "🔕",
                if (ui.alarmTonight) "Réveil $wakeDay" else "Réveil",
                if (ui.alarmTonight) TimeMath.format(wake) else "Libre",
                when {
                    !ui.alarmTonight -> "aucune alarme $wakeDay"
                    ui.profile.smartAlarmEnabled -> "dès ${TimeMath.format(TimeMath.normalize(wake - ui.profile.smartWindowMin))} si sommeil léger"
                    else -> "à l'heure exacte"
                },
                if (ui.alarmTonight) SomniaColors.Gold else SomniaColors.Muted,
                m.pressable(enabled = ui.alarmTonight) { editWake = true },
            ) {
                Switch(ui.alarmTonight, onAlarmToggle, Modifier.semantics { contentDescription = "Réveil activé" },
                    colors = SwitchDefaults.colors(checkedTrackColor = SomniaColors.fill(SomniaColors.Gold), checkedThumbColor = Color.White))
            }
        }
        if (com.somnia.ui.components.isCompact()) { bedTile(Modifier.fillMaxWidth()); wakeTile(Modifier.fillMaxWidth()) }
        else Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            bedTile(Modifier.weight(0.85f).fillMaxHeight()); wakeTile(Modifier.weight(1.15f).fillMaxHeight())
        }
        if (editWake) com.somnia.ui.components.TimeWheelDialog("Heure du réveil", wake, onDismiss = { editWake = false }) {
            editWake = false
            onWakeChange(it)
        }
        val following = trackingLive.running && trackingLive.napMinutes == null
        if (following) Row(verticalAlignment = Alignment.CenterVertically) {
            // Heure réellement programmée par le suivi, pas celle du profil.
            val at = trackingLive.alarmAt?.let { "réveil à ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(it))}" } ?: "sans réveil"
            Column(Modifier.weight(1f).padding(start = 6.dp)) {
                Text(if (trackingLive.auto) "☾ Suivi auto · $at" else "☾ Suivi en cours · $at", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Teal)
                if (trackingLive.auto) Text("Démarre téléphone posé", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
            if (trackingLive.auto) com.somnia.ui.components.ChipButton("Pas ce soir", color = SomniaColors.Muted,
                onClick = { context.startService(com.somnia.tracking.SleepTrackingService.cancelIntent(context)) })
        }
        if (ui.alarmTonight) com.somnia.ui.components.AlarmHealthPanel(max = 1, showOk = !following)
    }
}

@Composable
private fun TimeTile(
    icon: String, label: String, value: String, hint: String, color: Color, modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Column(modifier.background(SomniaColors.SurfaceHigh, InkShape(20.dp)).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.somnia.ui.components.InkSymbol(icon, SomniaColors.Muted, 14.dp)
                    Text(label, Modifier.padding(start = 3.dp), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0f, androidx.compose.ui.unit.TextUnitType.Sp)), color = SomniaColors.Muted, maxLines = 1)
                }
                Text(value, style = MaterialTheme.typography.headlineMedium, color = color, maxLines = 1)
            }
            trailing?.invoke()
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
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
                        .background(SomniaColors.Gold.copy(alpha = 0.12f), InkShape(20.dp))
                        .border(1.dp, SomniaColors.Gold.copy(alpha = 0.4f), InkShape(20.dp))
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
                Legend(SomniaColors.Deep, "Profond"); Legend(SomniaColors.Light, "Léger"); Legend(SomniaColors.AwakeFill, "Éveillé")
            }
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(50)))
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
    }
}
