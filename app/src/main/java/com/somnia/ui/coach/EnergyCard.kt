package com.somnia.ui.coach

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.domain.sleep.EnergyDay
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.theme.SomniaColors
import com.somnia.ui.components.InkText as Text

/** « Votre énergie aujourd'hui » : la journée en une colline, avec les pics, le creux et l'instant présent. */
@Composable
internal fun EnergyCard(day: EnergyDay, now: Int, estimatedWake: Boolean) {
    SomniaCard {
        SectionLabel("Votre énergie aujourd'hui")
        Text(day.words(now), style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
        val marks = listOf("Pic" to day.morningPeak, "Creux" to day.dip, "Second souffle" to day.eveningPeak)
        val spoken = "Pic vers ${TimeMath.format(day.morningPeak)}, creux vers ${TimeMath.format(day.dip)}, second souffle vers ${TimeMath.format(day.eveningPeak)}"
        BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
            val w = maxWidth
            Column {
                Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                    val pad = 8.dp.toPx()
                    val h = size.height - pad
                    fun x(t: Int) = size.width * t / day.lengthMin
                    fun y(t: Int) = pad + (h - pad) * (1f - day.level(t))
                    val curve = Path().apply {
                        for (t in 0..day.lengthMin step 10) if (t == 0) moveTo(x(t), y(t)) else lineTo(x(t), y(t))
                        lineTo(x(day.lengthMin), y(day.lengthMin))
                    }
                    val hill = Path().apply { addPath(curve); lineTo(size.width, h); lineTo(0f, h); close() }
                    drawPath(hill, SomniaColors.GoldFill.copy(alpha = 0.35f))
                    drawLine(SomniaColors.tint(0.35f), Offset(0f, h), Offset(size.width, h), 2.dp.toPx(), StrokeCap.Round)
                    drawPath(curve, SomniaColors.Moon, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    day.elapsed(now)?.let { t ->
                        val p = Offset(x(t).coerceIn(pad, size.width - pad), y(t))
                        drawLine(SomniaColors.Lavender, p, Offset(p.x, h), 2.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx())))
                        drawCircle(SomniaColors.Lavender, 7.dp.toPx(), p)
                        drawCircle(SomniaColors.Line, 7.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    }
                }
                // Chaque repère est placé sous son point de la courbe.
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    marks.forEach { (label, at) ->
                        val slot = w / 3
                        val center = w * ((day.elapsed(at) ?: 0).toFloat() / day.lengthMin)
                        Column(Modifier.offset(x = (center - slot / 2).coerceIn(0.dp, w - slot)).width(slot), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(TimeMath.format(at), style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
                            Text(label, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        day.nap?.takeIf { day.napStillAhead(now) }?.let { Text("☀️ Besoin d'une sieste ? 20 min vers ${TimeMath.format(it)}, pas plus tard.", style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon) }
        Text("Estimation d'après " + (if (estimatedWake) "votre heure de lever prévue" else "votre lever de ce matin") + ", votre coucher et votre dette de sommeil.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}
