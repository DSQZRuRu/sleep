package com.somnia.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import com.somnia.ui.theme.SomniaColors
import kotlin.random.Random

/** Fond des pages : ciel pastel le jour, crépuscule étoilé le soir, collines au loin. */
@Composable
fun DreamSky(modifier: Modifier = Modifier) {
    val stars = remember { val r = Random(7); List(46) { Triple(r.nextFloat(), r.nextFloat() * 0.7f, 0.5f + r.nextFloat()) } }
    Canvas(modifier) {
        val day = SomniaColors.light
        drawRect(Brush.verticalGradient(
            if (day) listOf(Color(0xFFAFD4FF), Color(0xFFDCE6FF), Color(0xFFFFF0E2))
            else listOf(Color(0xFF171A42), Color(0xFF2A2760), Color(0xFF4A3B7C)),
        ))
        if (day) {
            cloud(size.width * 0.16f, size.height * 0.07f, size.width * 0.16f, Color.White.copy(alpha = 0.7f))
            cloud(size.width * 0.86f, size.height * 0.16f, size.width * 0.13f, Color.White.copy(alpha = 0.55f))
            cloud(size.width * 0.30f, size.height * 0.52f, size.width * 0.14f, Color.White.copy(alpha = 0.4f))
        } else stars.forEach { (x, y, r) -> drawCircle(Color.White.copy(alpha = 0.35f + 0.3f * (r - 0.5f)), r * density, Offset(x * size.width, y * size.height)) }
        hill(0.90f, 0.05f, 0.2f, if (day) Color(0xFFCFDDF6) else Color(0xFF34336F))
        hill(0.95f, 0.04f, 0.65f, if (day) Color(0xFFBFE0D2) else Color(0xFF2B3A70))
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

/** Colline douce : [y] hauteur moyenne et [amp] amplitude en fractions, [phase] décale la bosse. */
internal fun DrawScope.hill(y: Float, amp: Float, phase: Float, color: Color) {
    drawPath(hillPath(size, y, amp, phase), color)
}

internal fun hillPath(size: Size, y: Float, amp: Float, phase: Float): Path = Path().apply {
    val steps = 24
    moveTo(0f, size.height)
    for (i in 0..steps) {
        val x = i / steps.toFloat()
        lineTo(x * size.width, hillY(x, y, amp, phase) * size.height)
    }
    lineTo(size.width, size.height); close()
}

internal fun hillY(x: Float, y: Float, amp: Float, phase: Float): Float =
    y + amp * (0.7f * kotlin.math.sin((x + phase) * 6.283f) + 0.3f * kotlin.math.sin((x * 2.1f + phase) * 6.283f)) * 0.5f
