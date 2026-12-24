package com.somnia.ui.tracking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.theme.NightColors
import com.somnia.ui.components.InkOutlinedButton as OutlinedButton
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.somnia.data.repository.Clock
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.sleep.MoonPhase
import com.somnia.ui.components.CreatureView
import com.somnia.ui.game.MoonView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.somnia.domain.sleep.TimeMath
import com.somnia.tracking.SleepTrackingService
import com.somnia.tracking.TrackingStatus
import com.somnia.ui.components.CompanionView
import com.somnia.ui.theme.NightColors as SomniaColors
import kotlinx.coroutines.delay

/**
 * Écran affiché pendant la nuit. Très sombre et statique : il n'est PAS nécessaire
 * de le garder allumé — le suivi continue écran éteint.
 */
@Composable
fun TrackingScreen(status: TrackingStatus, stage: CompanionStage, friends: List<DreamCreature> = emptyList()) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(30_000) }
    }

    Column(
        // Défilant : avec plusieurs alertes ou une grande police, le bouton du bas doit rester accessible.
        Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (status.finishing) {
            CircularProgressIndicator(color = SomniaColors.Lavender)
            Spacer(Modifier.height(16.dp))
            Text("Analyse de votre nuit…", color = SomniaColors.Muted)
            return@Column
        }
        NightMeadow(stage, friends, now)
        Spacer(Modifier.height(12.dp))
        Text(TimeMath.format(Clock.minuteOfDay(now)), style = MaterialTheme.typography.displayLarge, color = SomniaColors.Muted)
        status.startedAt?.let {
            Text("Nuit commencée il y a ${TimeMath.formatDuration(((now - it) / 60_000L).toInt())}", color = Color(0xFFA3AE95))
        }
        status.alarmAt?.let {
            Text(
                if (status.napMinutes != null) "Sieste de ${status.napMinutes} min · réveil au plus tard à ${TimeMath.format(Clock.minuteOfDay(it))}"
                else "Réveil au plus tard à ${TimeMath.format(Clock.minuteOfDay(it))}",
                color = Color(0xFFA3AE95),
            )
        }
        if (status.alarmAt != null) {
            // Relu régulièrement : l'avertissement s'efface dès que le téléphone est branché.
            val context = androidx.compose.ui.platform.LocalContext.current
            val battery by androidx.compose.runtime.produceState<Int?>(null) {
                while (true) { value = com.somnia.alarm.AlarmHealth.lowBattery(context); kotlinx.coroutines.delay(5_000) }
            }
            battery?.let {
                Text("⚠ Batterie à $it % : branchez le téléphone. Éteint, il ne pourrait pas vous réveiller.",
                    Modifier.padding(top = 16.dp).fillMaxWidth().background(NightColors.Awake.copy(alpha = 0.12f), com.somnia.ui.components.InkShape(16.dp)).padding(14.dp),
                    style = MaterialTheme.typography.titleSmall, color = NightColors.Awake)
            }
            com.somnia.ui.components.AlarmHealthPanel(Modifier.padding(top = 16.dp), showOk = false)
        }
        if (status.micActive) Text("Niveau sonore analysé localement, sans enregistrement", style = MaterialTheme.typography.bodySmall, color = Color(0xFF7F8A74))
        Spacer(Modifier.height(32.dp))
        Text("Vous pouvez éteindre l'écran.\nBrumi veille avec vous. Bonne nuit ✦",
            color = Color(0xFFA3AE95), style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        com.somnia.sound.SoundscapePicker(dim = true)
        Spacer(Modifier.height(24.dp))
        OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
            Text(if (status.napMinutes != null) "Terminer la sieste" else "Terminer la nuit", color = SomniaColors.Muted)
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Terminer la nuit ?") },
            text = { Text("Votre nuit sera analysée et les récompenses révélées. Moins de 20 minutes de suivi ne sont pas conservées.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    context.startService(SleepTrackingService.stopIntent(context))
                }) { Text("Terminer") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Continuer à dormir") } },
        )
    }
}

/** Le pré, la nuit : à peine éclairé pour ne pas gêner l'endormissement. La lune suit sa vraie phase. */
@Composable
private fun NightMeadow(stage: CompanionStage, friends: List<DreamCreature>, now: Long) {
    Box(Modifier.fillMaxWidth().height(196.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            // Étoiles fixes, toujours aux mêmes endroits.
            for ((x, y, r) in listOf(Triple(.08f, .30f, 1.2f), Triple(.20f, .10f, 1.6f), Triple(.34f, .24f, 1f), Triple(.52f, .06f, 1.4f), Triple(.66f, .20f, 1f), Triple(.94f, .42f, 1.3f)))
                drawCircle(Color(0xFF5C6655), r.dp.toPx(), Offset(x * w, y * h))
            // La colline déborde des marges de l'écran : aucun bord coupé.
            val out = 28.dp.toPx()
            fun Path.crest() {
                moveTo(-out, h * .90f); cubicTo(w * .18f, h * .66f, w * .38f, h * .72f, w * .55f, h * .70f)
                cubicTo(w * .75f, h * .68f, w * .88f, h * .72f, w + out, h * .86f)
            }
            val crest = Path().apply { crest() }
            val hill = Path().apply { crest(); lineTo(w + out, h); lineTo(-out, h); close() }
            drawPath(hill, androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF14221C), Color.Black), h * .66f, h))
            drawPath(crest, Color(0xFF26382F), style = Stroke(1.5.dp.toPx()))
        }
        MoonView(MoonPhase.fraction(now), Modifier.align(Alignment.TopEnd).offset(x = (-28).dp, y = 4.dp).size(40.dp).alpha(0.45f))
        val spots = listOf(Alignment.BottomStart to 18.dp, Alignment.BottomEnd to (-18).dp, Alignment.BottomStart to 74.dp)
        friends.take(3).forEachIndexed { i, c ->
            CreatureView(c, Modifier.align(spots[i].first).offset(x = spots[i].second, y = if (i == 2) (-44).dp else (-20).dp).size(if (i == 2) 40.dp else 58.dp).alpha(0.5f), asleep = true)
        }
        CompanionView(stage, CompanionMood.SLEEPY, Modifier.align(Alignment.BottomCenter).offset(y = (-16).dp).size(116.dp).alpha(0.72f))
    }
}
