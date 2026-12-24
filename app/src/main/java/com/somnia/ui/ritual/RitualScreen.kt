package com.somnia.ui.ritual

import com.somnia.ui.components.InkShape
import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.data.db.ProfileEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.NightPlanner
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.sleep.BreathPattern
import com.somnia.domain.sleep.Breathing
import com.somnia.domain.sleep.TimeMath
import com.somnia.reminders.ReminderPrefs
import com.somnia.sound.SoundscapePicker
import com.somnia.tracking.SleepTrackingService
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SegmentedPills
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.GameGauge
import com.somnia.ui.game.SparkleBurst
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay

private enum class RitualStep { PREPARE, BREATHE, SLEEP }

private class RoomItem(val emoji: String, val title: String, val hint: String)

private val ROOM = listOf(
    RoomItem("💡", "Lumières tamisées", "Une petite lampe chaude suffit"),
    RoomItem("📱", "Écrans posés", "Le téléphone ne sert plus qu'au rituel"),
    RoomItem("❄️", "Chambre fraîche", "Aérez quelques minutes"),
    RoomItem("📝", "Demain sur papier", "Notez ce qui trotte dans la tête"),
)

/**
 * Rituel du soir, une chose à la fois : préparer la chambre, respirer avec Brumi, s'endormir.
 * L'écran est toujours sombre. La respiration terminée rapporte un peu d'XP si la nuit suit dans les 2 h.
 * [profile] est null tant qu'il n'est pas chargé : on ne lance jamais une nuit avec une heure par défaut.
 */
@Composable
fun RitualScreen(stage: CompanionStage, outfit: String?, prefs: ReminderPrefs, profile: ProfileEntity?, onBack: () -> Unit) {
    val context = LocalContext.current
    var done by rememberSaveable { mutableStateOf(prefs.ritualRecent()) }
    var step by rememberSaveable { mutableStateOf(if (done) RitualStep.SLEEP else RitualStep.PREPARE) }
    var checked by rememberSaveable { mutableStateOf(0) }
    var burst by remember { mutableStateOf(false) }
    val back = { if (step == RitualStep.PREPARE) onBack() else step = RitualStep.entries[step.ordinal - 1] }
    BackHandler(onBack = back)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.padding(start = 4.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour", tint = SomniaColors.Moon) }
                Text("Rituel du soir", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
                StepDots(step)
            }
            AnimatedContent(step, Modifier.weight(1f), transitionSpec = { fadeIn(tween(500, 150)) togetherWith fadeOut(tween(250)) }, label = "étape") { s ->
                when (s) {
                    RitualStep.PREPARE -> Prepare(stage, outfit, checked, { checked = checked xor (1 shl it) }) { step = RitualStep.BREATHE }
                    RitualStep.BREATHE -> Breathe(stage, outfit, onSkip = { step = RitualStep.SLEEP }) {
                        prefs.lastRitualAt = System.currentTimeMillis()
                        done = true; burst = true; step = RitualStep.SLEEP
                    }
                    RitualStep.SLEEP -> Sleep(stage, outfit, prefs, profile, done) {
                        profile?.let {
                            SleepTrackingService.start(context, NightPlanner.wantedWakeAt(it, prefs))
                            onBack()
                        }
                    }
                }
            }
        }
        SparkleBurst(if (burst) "ritual" else null, Modifier.fillMaxSize())
    }
}

@Composable
private fun StepDots(step: RitualStep) {
    val n = RitualStep.entries.size
    Row(Modifier.clearAndSetSemantics { contentDescription = "Étape ${step.ordinal + 1} sur $n" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(n) { i ->
            val w by animateDpAsState(if (i == step.ordinal) 24.dp else 8.dp, label = "point")
            Box(Modifier.size(w, 8.dp).background(if (i <= step.ordinal) SomniaColors.Lavender else SomniaColors.tint(0.25f), CircleShape))
        }
    }
}

/** Contenu défilant, actions fixes en bas à portée de pouce. */
@Composable
private fun StepPage(actions: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.weight(1f)) {
            val h = maxHeight
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = h).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally, content = content,
            )
        }
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally, content = actions)
    }
}

@Composable
private fun Headline(title: String, text: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Moon, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted, textAlign = TextAlign.Center)
    }
}

// --- 1. La chambre ---

@Composable
private fun Prepare(stage: CompanionStage, outfit: String?, checked: Int, onToggle: (Int) -> Unit, onNext: () -> Unit) {
    val ready = Integer.bitCount(checked)
    StepPage(actions = {
        GameButton(if (ready == ROOM.size) "Tout est prêt" else "Continuer", onClick = onNext, height = 58.dp, modifier = Modifier.fillMaxWidth())
    }) {
        CompanionView(stage, if (ready == ROOM.size) CompanionMood.RADIANT else CompanionMood.CALM, Modifier.size(130.dp), outfit = outfit)
        Headline("On prépare la chambre", "Touchez ce qui est fait. Rien n'est obligatoire.")
        ROOM.forEachIndexed { i, item ->
            val on = checked and (1 shl i) != 0
            val shape = InkShape(24.dp)
            val bg by animateColorAsState(if (on) SomniaColors.SurfaceHigh else SomniaColors.Panel, label = "tuile")
            Row(
                Modifier.fillMaxWidth().clip(shape).background(bg).border(2.dp, if (on) SomniaColors.Teal else SomniaColors.tint(0.13f), shape)
                    .toggleable(on, role = Role.Checkbox) { onToggle(i) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(item.emoji, Modifier.width(40.dp), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
                    Text(item.hint, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                Box(Modifier.size(30.dp).background(if (on) SomniaColors.BarGood else Color.Transparent, CircleShape)
                    .border(2.dp, if (on) SomniaColors.BarGood else SomniaColors.tint(0.3f), CircleShape), contentAlignment = Alignment.Center) {
                    if (on) Text("✓", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

// --- 2. La respiration ---

@Composable
private fun Breathe(stage: CompanionStage, outfit: String?, onSkip: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    var pattern by rememberSaveable { mutableStateOf(BreathPattern.COHERENCE) }
    var running by remember { mutableStateOf(false) }
    val elapsed = remember { mutableLongStateOf(0L) }
    val index by remember { derivedStateOf { Breathing.at(pattern, elapsed.longValue).index } }
    val seconds by remember { derivedStateOf { Breathing.at(pattern, elapsed.longValue).secondsLeft } }
    val left by remember { derivedStateOf { ((pattern.totalMs - elapsed.longValue + 999) / 1000).toInt() } }

    // L'écran s'éteindrait tout seul au milieu de la respiration.
    if (running) {
        val view = LocalView.current
        DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
        LaunchedEffect(index) { pulse(context) }
    }
    // Le temps avance image par image : il s'arrête si l'on quitte l'app, et ne dépend pas des animations du téléphone.
    LaunchedEffect(running) {
        elapsed.longValue = 0
        if (!running) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (elapsed.longValue < pattern.totalMs) {
            val t = withFrameMillis { it }
            elapsed.longValue += (t - last).coerceIn(0, 100)
            last = t
        }
        onDone()
    }

    StepPage(actions = {
        if (running) {
            GameGauge(1f - left * 1000f / pattern.totalMs, color = SomniaColors.Lavender, height = 8.dp)
            Text("Encore ${if (left >= 60) "${left / 60} min ${"%02d".format(left % 60)}" else "$left s"}",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            TextButton(onClick = { running = false }) { Text("Arrêter", color = SomniaColors.Muted) }
        } else {
            GameButton("Commencer · 3 min", onClick = { running = true }, height = 58.dp, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onSkip) { Text("Passer cette étape", color = SomniaColors.Muted) }
        }
    }) {
        if (running) {
            val now = pattern.steps[index % pattern.steps.size]
            Text(now.label, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.displaySmall, color = SomniaColors.Moon)
            Text("$seconds", Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Lavender)
        } else {
            Headline("Respirez avec Brumi", pattern.description)
        }
        val halo = SomniaColors.Lavender
        Box(Modifier.size(270.dp), contentAlignment = Alignment.Center) {
            // Lu seulement au dessin : le souffle ne recompose rien.
            Canvas(Modifier.fillMaxSize()) {
                val level = if (running) Breathing.at(pattern, elapsed.longValue).level else 0.35f
                val max = size.minDimension / 2
                drawCircle(halo.copy(alpha = 0.10f), max * (0.62f + 0.38f * level))
                drawCircle(halo.copy(alpha = 0.16f), max * (0.56f + 0.27f * level))
                drawCircle(halo.copy(alpha = 0.22f), max * (0.50f + 0.17f * level))
            }
            CompanionView(stage, CompanionMood.CALM, Modifier.size(150.dp).graphicsLayer {
                val s = 0.86f + 0.24f * if (running) Breathing.at(pattern, elapsed.longValue).level else 0.35f
                scaleX = s; scaleY = s
            }, outfit = outfit)
        }
        if (!running) {
            SegmentedPills(BreathPattern.entries.map { it to it.label }, pattern, { pattern = it })
            Text("Une petite vibration marque chaque changement : vous pouvez fermer les yeux.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
        }
    }
}

private fun pulse(context: Context) {
    runCatching { context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(45, 70)) }
}

// --- 3. La nuit ---

@Composable
private fun Sleep(stage: CompanionStage, outfit: String?, prefs: ReminderPrefs, profile: ProfileEntity?, done: Boolean, onSleep: () -> Unit) {
    val now by produceState(System.currentTimeMillis()) { while (true) { delay(20_000); value = System.currentTimeMillis() } }
    val wake = remember(now, profile) { profile?.let { NightPlanner.wantedWakeAt(it, prefs) } }
    StepPage(actions = {
        GameButton("Dormir", onClick = onSleep, leading = "☾", height = 62.dp, enabled = profile != null, modifier = Modifier.fillMaxWidth())
    }) {
        CompanionView(stage, CompanionMood.SLEEPY, Modifier.size(130.dp), outfit = outfit)
        Headline(if (done) "Bravo, vous êtes prêt à dormir" else "Prêt à dormir",
            if (done) "+10 XP si vous lancez la nuit dans les 2 heures." else "Posez le téléphone près de vous, écran vers le bas.")
        if (profile != null) SomniaCard(accent = SomniaColors.Gold, padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(if (wake != null) "⏰ Réveil" else "🔕 Réveil")
                    Text(
                        if (wake != null) "dans ${TimeMath.formatDuration(((wake - now) / 60_000L).toInt().coerceAtLeast(0))}" else "Aucun réveil cette nuit",
                        style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted,
                    )
                }
                Text(if (wake != null) TimeMath.format(Clock.minuteOfDay(wake)) else "Libre", style = MaterialTheme.typography.headlineMedium,
                    color = if (wake != null) SomniaColors.Gold else SomniaColors.Muted)
            }
        }
        SomniaCard(padding = 16.dp) {
            SectionLabel("Un son pour s'endormir ?")
            SoundscapePicker()
        }
    }
}
