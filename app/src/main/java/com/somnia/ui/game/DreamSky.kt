package com.somnia.ui.game

import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import com.somnia.ui.theme.SomniaColors
import kotlin.random.Random

/** Fond des pages : ciel uni, étoiles à la plume ou nuages, collines cernées à l'encre. */
@Composable
fun DreamSky(modifier: Modifier = Modifier) {
    val stars = remember { val r = Random(7); List(46) { Triple(r.nextFloat(), r.nextFloat() * 0.7f, 0.5f + r.nextFloat()) } }
    val season = remember { seasonNow() }
    Canvas(modifier) {
        val day = SomniaColors.light
        val line = SomniaColors.Line
        drawRect(SomniaColors.Night)
        if (day) {
            cloud(size.width * 0.16f, size.height * 0.07f, size.width * 0.16f, Color(0xFFE6F0E2))
            cloud(size.width * 0.86f, size.height * 0.16f, size.width * 0.13f, Color(0xFFE6F0E2))
            cloud(size.width * 0.30f, size.height * 0.52f, size.width * 0.14f, Color(0xFFDCEADC))
        } else stars.forEach { (x, y, r) -> drawCircle(Color(0xFFE9DCB8).copy(alpha = 0.3f + 0.3f * (r - 0.5f)), r * 1.2f * density, Offset(x * size.width, y * size.height)) }
        // Les collines du bas suivent la saison, comme le pré de l'accueil.
        val hills = when (season) {
            com.somnia.domain.game.Season.WINTER -> if (day) 0xFFC9DDD2 to 0xFFE9F0E4 else 0xFF3C5E5B to 0xFF5D7F79
            com.somnia.domain.game.Season.AUTUMN -> if (day) 0xFFC9B984 to 0xFFCFA95E else 0xFF3E4C3A to 0xFF56573C
            else -> if (day) 0xFFA9CBB0 to 0xFF8DBA8C else 0xFF28493F to 0xFF365C48
        }
        for ((i, h) in listOf(Triple(0.90f, 0.03f, 0.2f), Triple(0.945f, 0.018f, 0.65f)).withIndex()) {
            val far = i == 0
            drawPath(hillPath(size, h.first, h.second, h.third), Color(if (far) hills.first else hills.second))
            drawPath(hillPath(size, h.first, h.second, h.third, open = true), line, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

internal fun DrawScope.cloud(x: Float, y: Float, w: Float, color: Color) = translate(x, y) { drawPath(cloudPath(w), color) }

/** Nuage rond et moelleux centré sur l'origine, de demi-largeur [w]. Un seul tracé : pas de recouvrement visible. */
internal fun cloudPath(w: Float): Path {
    var p = Path().apply { addRoundRect(RoundRect(-w, 0.02f * w, 0.94f * w, 0.28f * w, CornerRadius(0.13f * w))) }
    for ((dx, dy, r) in listOf(Triple(-0.55f, 0f, 0.28f), Triple(-0.12f, -0.12f, 0.40f), Triple(0.35f, -0.02f, 0.30f), Triple(0.70f, 0.08f, 0.20f))) {
        val c = Path().apply { addOval(Rect(Offset(dx * w, dy * w), r * w)) }
        p = Path().apply { op(p, c, PathOperation.Union) }
    }
    return p
}

/** Colline : [y] hauteur moyenne et [amp] amplitude en fractions, [phase] décale la bosse ; [open] = la crête seule. */
internal fun hillPath(size: Size, y: Float, amp: Float, phase: Float, open: Boolean = false): Path = Path().apply {
    val steps = 48
    // Un peu sous le bord : sinon le lissage laisse voir un filet quand le paysage est remonté.
    val bottom = size.height + 6f
    if (!open) moveTo(0f, bottom)
    for (i in 0..steps) {
        val x = i / steps.toFloat()
        val py = hillY(x, y, amp, phase) * size.height
        if (open && i == 0) moveTo(0f, py) else lineTo(x * size.width, py)
    }
    if (!open) { lineTo(size.width, bottom); close() }
}

internal fun hillY(x: Float, y: Float, amp: Float, phase: Float): Float =
    y + amp * (0.7f * kotlin.math.sin((x + phase) * 6.283f) + 0.3f * kotlin.math.sin((x * 2.1f + phase) * 6.283f)) * 0.5f +
        0.0012f * kotlin.math.sin(x * 47f + phase * 9f) // léger tremblé de la main
