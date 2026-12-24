package com.somnia.ui.alarm

import androidx.compose.ui.draw.drawBehind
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
import com.somnia.ui.components.InkText as Text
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
    val line = SomniaColors.Line
    Box(Modifier.fillMaxSize().background(Color(0xFF274845))) {
        Canvas(Modifier.fillMaxSize()) {
            // Colline du matin, derrière les boutons.
            val y = size.height - 290.dp.toPx()
            val hill = androidx.compose.ui.graphics.Path().apply {
                moveTo(-20f, y + 26.dp.toPx())
                cubicTo(size.width * 0.3f, y - 26.dp.toPx(), size.width * 0.6f, y + 40.dp.toPx(), size.width + 20f, y)
                lineTo(size.width + 20f, size.height + 20f); lineTo(-20f, size.height + 20f); close()
            }
            drawPath(hill, Color(0xFFE3B06C))
            drawPath(hill, line, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Text(if (test) "ESSAI DU RÉVEIL" else date, style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2E6C8))
                Text(time, style = MaterialTheme.typography.displayLarge, color = Color.White)
                Text(
                    when {
                        test -> "Le vrai réveil n'est pas modifié."
                        nap -> "Fin de la sieste, tout en douceur."
                        else -> "Bonjour ! Une nouvelle journée commence."
                    },
                    style = MaterialTheme.typography.bodyLarge, color = Color(0xFFF2E6C8), textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(36.dp))
                CompanionView(stage, CompanionMood.RADIANT, Modifier.size(if (com.somnia.ui.components.isCompact()) 120.dp else 180.dp).drawBehind {
                    // Soleil levant à l'encre, qui respire doucement.
                    val c = Offset(size.width / 2, size.height * 0.52f)
                    val r = size.width * 0.56f * glow
                    drawCircle(Color(0xFFF2B945), r, c)
                    drawCircle(line, r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
                })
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
                        color = SomniaColors.Ink, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
