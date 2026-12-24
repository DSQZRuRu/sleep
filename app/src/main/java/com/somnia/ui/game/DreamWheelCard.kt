package com.somnia.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.somnia.domain.game.DreamWheel
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private val segmentColors = listOf(
    Color(0xFF24494A), Color(0xFF6B3A24), Color(0xFF2F5A3F), Color(0xFF4A4A28),
)

/** Roue des rêves : un tour par matin après une nuit enregistrée. */
@Composable
fun DreamWheelCard(available: Boolean, onSpin: () -> Int?) {
    val rotation = remember { Animatable(0f) }
    var result by remember { mutableStateOf<Int?>(null) }
    var spinning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tm = rememberTextMeasurer()
    if (!available && result == null) return
    val n = DreamWheel.prizes.size
    val seg = 360f / n

    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("Roue des rêves · un tour par matin")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.size(220.dp)) {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                rotate(rotation.value, c) {
                    DreamWheel.prizes.forEachIndexed { i, p ->
                        val start = -90f + i * seg
                        val big = p.stardust >= 60 || p.xp >= 50
                        drawArc(if (big) Color(0xFF8F5312) else segmentColors[i % segmentColors.size], start, seg, true,
                            Offset(c.x - r, c.y - r), Size(r * 2, r * 2))
                        drawArc(SomniaColors.Line, start, seg, true, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(5f))
                        val mid = Math.toRadians((start + seg / 2).toDouble())
                        val lr = r * 0.66f
                        val layout = tm.measure(p.label, TextStyle(color = if (p.stardust > 0) SomniaColors.GoldBright else SomniaColors.LavenderBright,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        val pos = Offset(c.x + (lr * cos(mid)).toFloat(), c.y + (lr * sin(mid)).toFloat())
                        rotate(start + seg / 2 + 90f, pos) {
                            drawText(layout, topLeft = Offset(pos.x - layout.size.width / 2, pos.y - layout.size.height / 2))
                        }
                    }
                }
                drawCircle(Color(0xFF172B2A), r * 0.18f, c)
                drawCircle(SomniaColors.GoldBright, r * 0.18f, c, style = Stroke(4f))
                drawCircle(SomniaColors.Line, r - 4f, c, style = Stroke(8f))
                // Pointeur
                val tip = Path().apply {
                    moveTo(c.x - 14f, 0f); lineTo(c.x + 14f, 0f); lineTo(c.x, 30f); close()
                }
                drawPath(tip, SomniaColors.fill(SomniaColors.Gold))
                drawPath(tip, SomniaColors.Line, style = Stroke(5f))
            }
        }
        val res = result
        when {
            res != null && !spinning -> {
                val p = DreamWheel.prizes[res]
                Text("✨ Gagné : ${p.label} ! Revenez demain matin après votre nuit.",
                    style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
            }
            spinning -> Text("La roue tourne…", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            else -> GameButton("Tourner la roue", onClick = {
                val i = onSpin() ?: return@GameButton
                spinning = true
                result = i
                scope.launch {
                    // Le centre du segment i doit finir sous le pointeur (en haut).
                    val target = 360f * 6 + (360f - (i * seg + seg / 2))
                    rotation.snapTo(0f)
                    rotation.animateTo(target, tween(3200, easing = FastOutSlowInEasing))
                    spinning = false
                }
            }, leading = "🎡", color = SomniaColors.Gold, height = 48.dp, modifier = Modifier.fillMaxWidth())
        }
    }
}
