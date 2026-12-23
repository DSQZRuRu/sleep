package com.somnia.ui.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.alarm.SmartAlarmScheduler
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.ui.components.CompanionView
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.NightColors as SomniaColors

/** Écran du réveil : l'aube se lève derrière Brumi, deux gros boutons faciles à viser à moitié endormi. */
@Composable
fun AlarmScreen(
    time: String,
    date: String,
    stage: CompanionStage,
    test: Boolean,
    nap: Boolean,
    onUp: () -> Unit,
    onSnooze: () -> Unit,
    onBackToSleep: () -> Unit,
) {
    val glow by rememberInfiniteTransition(label = "aube").animateFloat(
        0.85f, 1.1f, infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "soleil",
    )
    // Couper le réveil pour de bon demande une confirmation : un geste endormi ne doit pas suffire.
    var confirm by remember { mutableStateOf(false) }
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF0D1230), Color(0xFF3A2F6B), Color(0xFF9A5C86), Color(0xFFF0A27A))),
        ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.52f)
            val r = size.width * 0.75f * glow
            drawCircle(Brush.radialGradient(listOf(Color(0x99FFE3A6), Color(0x33FFC27A), Color.Transparent), c, r), r, c)
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(if (test) "ESSAI DU RÉVEIL" else date, style = MaterialTheme.typography.titleMedium, color = Color(0xFFE4DDF7))
                Text(time, style = MaterialTheme.typography.displayLarge, color = Color.White)
                Text(
                    when {
                        test -> "Le vrai réveil n'est pas modifié."
                        nap -> "Fin de la sieste, tout en douceur."
                        else -> "Bonjour ! Une nouvelle journée commence."
                    },
                    style = MaterialTheme.typography.bodyLarge, color = Color(0xFFE4DDF7), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                CompanionView(stage, CompanionMood.RADIANT, Modifier.size(if (com.somnia.ui.components.isCompact()) 120.dp else 180.dp))
            }
            if (test) {
                GameButton("Ça marche, arrêter", onClick = onUp, leading = "✓", color = SomniaColors.Gold, height = 72.dp,
                    modifier = Modifier.fillMaxWidth())
            } else {
                GameButton("Encore ${SmartAlarmScheduler.SNOOZE_MIN} minutes", onClick = onSnooze, leading = "☾",
                    color = SomniaColors.Lavender, height = 72.dp, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
                GameButton("Je me lève", onClick = onUp, leading = "☀", color = SomniaColors.Gold, height = 72.dp,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { if (confirm) onBackToSleep() else confirm = true }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(
                        if (confirm) "Toucher encore : plus aucune sonnerie ce matin" else "Je me rendors sans réveil",
                        color = Color(0xFF2A1B3D), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
