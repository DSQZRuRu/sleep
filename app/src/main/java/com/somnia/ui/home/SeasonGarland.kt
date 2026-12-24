package com.somnia.ui.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.somnia.ui.theme.SomniaColors
import kotlin.math.PI
import kotlin.math.sin

private val palette = listOf(Color(0xFFD9534A), Color(0xFFF0B740), Color(0xFF5B9E6B), Color(0xFF4F86C6), Color(0xFFE58A3C))

/** Guirlande accrochée au-dessus du pré pendant un événement : ampoules, lanternes, fleurs ou fanions. */
@Composable
internal fun SeasonGarland(eventId: String, modifier: Modifier = Modifier) {
    // Lu seulement au dessin : l'animation ne recompose rien.
    val t by rememberInfiniteTransition(label = "guirlande").animateFloat(0f, 1f, infiniteRepeatable(tween(6_000, easing = LinearEasing)), label = "t")
    Canvas(modifier) {
        val arches = 2
        val span = size.width / arches
        val sag = 26.dp.toPx()
        val y0 = 3.dp.toPx()
        fun y(x: Float): Float { val k = (x % span) / span; return y0 + sag * 4f * k * (1f - k) }
        val string = Path().apply {
            for (a in 0 until arches) {
                moveTo(a * span, y0)
                quadraticTo(a * span + span / 2, y0 + 2 * sag, (a + 1) * span, y0)
            }
        }
        drawPath(string, SomniaColors.Line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        val n = 12
        for (i in 0 until n) {
            val x = size.width * (i + 0.5f) / n
            val sway = 7f * sin((t + i * 0.13f) * 2 * PI.toFloat())
            val glow = 0.5f + 0.5f * sin((t * 2 + i * 0.37f) * 2 * PI.toFloat())
            withTransform({ translate(x, y(x)); rotate(sway, Offset.Zero) }) { charm(eventId, palette[i % palette.size], glow) }
        }
    }
}

/** Un motif suspendu sous l'origine. */
private fun DrawScope.charm(eventId: String, color: Color, glow: Float) {
    val u = 1.dp.toPx()
    val ink = Stroke(1.8f * u, join = StrokeJoin.Round)
    val line = SomniaColors.Line
    val lit = if (SomniaColors.light) 0f else glow
    when (eventId) {
        "givres" -> {
            if (lit > 0f) drawCircle(color.copy(alpha = 0.28f * lit), 13f * u, Offset(0f, 9f * u))
            val bulb = Path().apply { moveTo(-3f * u, 4f * u); cubicTo(-8f * u, 9f * u, -4f * u, 17f * u, 0f, 17f * u); cubicTo(4f * u, 17f * u, 8f * u, 9f * u, 3f * u, 4f * u); close() }
            drawPath(bulb, color); drawPath(bulb, line, style = ink)
            drawLine(line, Offset(-2.5f * u, 2f * u), Offset(2.5f * u, 2f * u), 4f * u)
        }
        "lueurs" -> {
            if (lit > 0f) drawCircle(Color(0xFFF6B84C).copy(alpha = 0.3f * lit), 15f * u, Offset(0f, 11f * u))
            drawLine(line, Offset.Zero, Offset(0f, 4f * u), 1.6f * u)
            drawCircle(Color(0xFFE58A3C), 7.5f * u, Offset(0f, 11.5f * u)); drawCircle(line, 7.5f * u, Offset(0f, 11.5f * u), style = ink)
            drawLine(line.copy(alpha = 0.5f), Offset(0f, 5f * u), Offset(0f, 18f * u), 1.2f * u)
        }
        "eveil" -> {
            for (k in 0 until 5) {
                val a = 2 * PI.toFloat() * k / 5
                val c = Offset(5f * u * kotlin.math.cos(a), 8f * u + 5f * u * sin(a))
                drawCircle(color, 4f * u, c); drawCircle(line, 4f * u, c, style = Stroke(1.4f * u))
            }
            drawCircle(Color(0xFFF7E3A1), 3.2f * u, Offset(0f, 8f * u))
        }
        else -> {
            val flag = Path().apply { moveTo(-8f * u, 0f); lineTo(8f * u, 0f); lineTo(0f, 17f * u); close() }
            drawPath(flag, color); drawPath(flag, line, style = ink)
        }
    }
}
