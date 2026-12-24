package com.somnia.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.MonthSky
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.theme.SomniaColors
import com.somnia.ui.components.InkText as Text
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Le ciel du mois : une étoile par nuit enregistrée, reliées quand les nuits se suivent. [skies] : du plus récent au plus ancien. */
@Composable
internal fun MonthSkyCard(skies: List<MonthSky.Sky>) {
    if (skies.isEmpty()) return
    var index by rememberSaveable { mutableIntStateOf(0) }
    val at = index.coerceIn(0, skies.size - 1)
    val sky = skies[at]
    val month = remember(sky.month) { Month.of(sky.month).getDisplayName(TextStyle.FULL, Locale.FRENCH) }
    val of = if (month.first() in "ao") "d'$month" else "de $month"
    val n = sky.lit.size
    SomniaCard {
        SectionLabel("Le ciel $of" + if (at == 0) "" else " ${sky.year}")
        Text(sky.figure.name, style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
        SkyDrawing(sky, Modifier.fillMaxWidth().semantics {
            contentDescription = "Constellation ${sky.figure.name}, $n étoiles allumées sur ${sky.days}"
        })
        Text(
            when {
                sky.complete -> "Constellation complète : toutes les nuits du mois !"
                n == 0 -> "Votre prochaine nuit allumera la première étoile."
                else -> "$n étoile${if (n > 1) "s" else ""} sur ${sky.days}" + if (sky.longest > 1) " · ${sky.longest} reliées d'affilée" else ""
            },
            style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon,
        )
        Text("Chaque nuit enregistrée allume une étoile, plus grande si le score est bon. Une nuit manquée ne casse rien.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        if (skies.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { index = at + 1 }, enabled = at < skies.size - 1) { Text("◀ Mois d'avant") }
            if (at > 0) TextButton(onClick = { index = at - 1 }) { Text("Mois d'après ▶") }
        }
    }
}

private val SkyInk = Color(0xFF0B1716)
private val SkyBack = Color(0xFF223F4C)
private val StarGold = Color(0xFFF2C45E)
private val Chalk = Color(0xFFF2E6C8)

@Composable
private fun SkyDrawing(sky: MonthSky.Sky, modifier: Modifier) {
    val stars = remember(sky.month, sky.days) { sky.figure.stars(sky.days) }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.4f)) {
            val r = CornerRadius(16.dp.toPx())
            drawRoundRect(SkyBack, cornerRadius = r)
            // Poussière fixe au fond du ciel.
            for (i in 0 until 46) drawCircle(Chalk.copy(alpha = 0.16f), (0.6f + i % 3 * 0.35f).dp.toPx(),
                Offset(size.width * ((i * 61 + 17) % 97) / 97f, size.height * ((i * 37 + 11) % 89) / 89f))
            val pad = 12.dp.toPx()
            fun at(p: Pair<Float, Float>) = Offset(pad + (size.width - 2 * pad) * p.first / 100f, pad + (size.height - 2 * pad) * p.second / 70f)
            // La figure se devine en pointillé très pâle.
            val ghost = Path().apply { sky.figure.line.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawPath(ghost, Chalk.copy(alpha = 0.13f), style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            for (d in 1 until sky.days) if (d in sky.lit && d + 1 in sky.lit)
                drawLine(Chalk.copy(alpha = 0.75f), at(stars[d - 1]), at(stars[d]), 1.8.dp.toPx(), StrokeCap.Round)
            if (sky.complete && sky.figure.line.first() == sky.figure.line.last())
                drawLine(Chalk.copy(alpha = 0.75f), at(stars.last()), at(stars.first()), 1.8.dp.toPx(), StrokeCap.Round)
            for (d in 1..sky.days) {
                val score = sky.lit[d]
                val p = at(stars[d - 1])
                if (score == null) drawCircle(Chalk.copy(alpha = 0.4f), 1.5.dp.toPx(), p)
                else star(p, (if (score >= 80) 6.8f else if (score >= 60) 5.4f else 4.2f).dp.toPx())
            }
            drawRoundRect(SomniaColors.Line, cornerRadius = r, style = Stroke(2.4.dp.toPx()))
        }
    }
}

/** Étoile à quatre branches, cernée à l'encre comme le reste du carnet. */
private fun DrawScope.star(c: Offset, r: Float) {
    val path = Path().apply {
        moveTo(c.x, c.y - r)
        val k = r * 0.24f
        quadraticTo(c.x + k, c.y - k, c.x + r, c.y); quadraticTo(c.x + k, c.y + k, c.x, c.y + r)
        quadraticTo(c.x - k, c.y + k, c.x - r, c.y); quadraticTo(c.x - k, c.y - k, c.x, c.y - r)
        close()
    }
    drawPath(path, SkyInk, style = Stroke(r * 0.55f, join = StrokeJoin.Round))
    drawPath(path, StarGold, style = Stroke(r * 0.18f, join = StrokeJoin.Round))
    drawPath(path, StarGold)
}
