package com.somnia.ui.game

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.somnia.domain.sleep.DayPhase
import com.somnia.domain.sleep.MoonPhase
import kotlin.math.sin
import kotlin.random.Random

private class Tones(val dawn: Long, val day: Long, val dusk: Long, val night: Long) {
    /** Mélange selon le moment : le paysage glisse d'une lumière à l'autre. */
    fun at(w: Map<DayPhase, Float>): Color {
        var r = 0f; var g = 0f; var b = 0f
        for ((phase, c) in listOf(DayPhase.DAWN to dawn, DayPhase.DAY to day, DayPhase.DUSK to dusk, DayPhase.NIGHT to night)) {
            val k = w[phase] ?: 0f
            val col = Color(c)
            r += col.red * k; g += col.green * k; b += col.blue * k
        }
        return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
    }
}

private val SkyTop = Tones(0xFF93AEEF, 0xFF7CC0FF, 0xFF45438F, 0xFF11153C)
private val SkyMid = Tones(0xFFF3C4D8, 0xFFBDE2FF, 0xFFA76DB4, 0xFF2A2C6B)
private val SkyLow = Tones(0xFFFFE2BC, 0xFFFFF4DF, 0xFFFFB48C, 0xFF5C4D96)
private val Far = Tones(0xFFBDB4E2, 0xFFA7CFEA, 0xFF7C68AE, 0xFF34387A)
private val Mid = Tones(0xFFA3C5B9, 0xFF8ACFA9, 0xFF63779F, 0xFF274172)
private val Tree = Tones(0xFF86B3A4, 0xFF63BC8E, 0xFF4C6590, 0xFF1D3462)
private val MeadowTop = Tones(0xFFC1E2A6, 0xFFB0E592, 0xFF83AC8F, 0xFF2F6074)
private val MeadowLow = Tones(0xFF7DBE8B, 0xFF6AC47C, 0xFF477C74, 0xFF1A3856)
private val Grass = Tones(0xFF8ECB8C, 0xFF7FD07E, 0xFF5C9280, 0xFF27516A)

private val petals = listOf(Color(0xFFFFFFFF), Color(0xFFFFC7DE), Color(0xFFFFE28A), Color(0xFFD5CBFF))
private val treeSpots = listOf(0.05f to 1f, 0.17f to 0.7f, 0.30f to 0.5f, 0.71f to 0.55f, 0.83f to 0.85f, 0.96f to 1.1f)

/** Le pré des songes : paysage de l'accueil, éclairé selon l'heure de l'utilisateur. */
@Composable
fun DreamScape(weights: Map<DayPhase, Float>, modifier: Modifier = Modifier) {
    val day = weights[DayPhase.DAY] ?: 0f
    val dawn = weights[DayPhase.DAWN] ?: 0f
    val dusk = weights[DayPhase.DUSK] ?: 0f
    val night = weights[DayPhase.NIGHT] ?: 0f
    val dark = (night + dusk * 0.6f).coerceIn(0f, 1f)
    // Lu seulement au dessin : l'animation ne recompose rien.
    val t = rememberInfiniteTransition(label = "vent").animateFloat(0f, 1f, infiniteRepeatable(tween(120_000, easing = LinearEasing)), label = "t")
    BoxWithConstraints(modifier) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val sky = Brush.verticalGradient(listOf(SkyTop.at(weights), SkyMid.at(weights), SkyLow.at(weights)), 0f, size.height * 0.54f)
            onDrawBehind { drawRect(sky); drawStars(dark); drawSun(dawn, day, dusk) }
        })
        val moonSize = 92.dp
        if (night > 0.02f) MoonView(MoonPhase.fraction(System.currentTimeMillis()),
            Modifier.offset(maxWidth * 0.50f, maxHeight * 0.185f).size(moonSize)
                .graphicsLayer { alpha = night; compositingStrategy = CompositingStrategy.ModulateAlpha })
        Box(Modifier.fillMaxSize().drawWithCache {
            val clouds = listOf(0.05f, 0.42f, 0.74f).mapIndexed { i, x -> Triple(x, 0.17f + 0.075f * i, cloudPath(size.width * (0.15f - 0.02f * i))) }
            val cloudColor = Color.White.copy(alpha = 0.85f * (day + dawn * 0.8f) + 0.35f * dusk + 0.10f * night)
            val far = hillPath(size, 0.44f, 0.05f, 0.1f)
            val mid = hillPath(size, 0.485f, 0.035f, 0.55f)
            val meadow = hillPath(size, 0.53f, 0.022f, 0.3f)
            val ground = Brush.verticalGradient(listOf(MeadowTop.at(weights), MeadowLow.at(weights)), size.height * 0.52f, size.height)
            val rnd = Random(11)
            val tufts = List(46) { Offset(rnd.nextFloat(), 0.565f + 0.43f * rnd.nextFloat()) }
            val flowers = List(34) { Triple(rnd.nextFloat(), 0.56f + 0.42f * rnd.nextFloat(), rnd.nextInt(petals.size)) }
            val flies = List(16) { Triple(rnd.nextFloat(), 0.46f + 0.26f * rnd.nextFloat(), rnd.nextFloat()) }
            val crown = cloudPath(size.width * 0.085f)
            val treeColor = Tree.at(weights); val grass = Grass.at(weights)
            onDrawBehind {
                for ((x, y, path) in clouds) {
                    val px = ((x + t.value) % 1f) * 1.4f - 0.2f
                    translate(px * size.width, y * size.height) { drawPath(path, cloudColor) }
                }
                drawPath(far, Far.at(weights))
                for ((x, k) in treeSpots) drawTree(x, hillY(x, 0.485f, 0.035f, 0.55f), k, crown, treeColor)
                drawPath(mid, Mid.at(weights))
                drawPath(meadow, ground)
                // Plus c'est proche, plus c'est grand : la prairie prend de la profondeur.
                for (o in tufts) tuft(o.x * size.width, o.y * size.height, (0.5f + 2.2f * (o.y - 0.55f)) * 9.dp.toPx(), grass)
                for ((x, y, c) in flowers) flower(x * size.width, y * size.height, (0.6f + 2f * (y - 0.55f)) * 5.dp.toPx(), petals[c], 1f - 0.55f * dark)
                if (dark > 0.05f) for ((x, y, p) in flies) {
                    val a = dark * (0.5f + 0.5f * sin((t.value * 40f + p) * 6.283f))
                    val c = Offset((x + 0.012f * sin((t.value * 12f + p) * 6.283f)) * size.width, y * size.height)
                    drawCircle(Color(0xFFFFE9A0).copy(alpha = 0.22f * a), 7.dp.toPx(), c)
                    drawCircle(Color(0xFFFFF4C8).copy(alpha = a), 1.8.dp.toPx(), c)
                }
            }
        })
    }
}

private val starSpots = Random(5).let { r -> List(60) { Triple(r.nextFloat(), r.nextFloat() * 0.42f, 0.5f + r.nextFloat()) } }

private fun DrawScope.drawStars(dark: Float) {
    if (dark < 0.05f) return
    for ((x, y, r) in starSpots) drawCircle(Color.White.copy(alpha = dark * (0.3f + 0.4f * (r - 0.5f))), r * density, Offset(x * size.width, y * size.height))
}

private fun DrawScope.drawSun(dawn: Float, day: Float, dusk: Float) {
    fun sun(k: Float, x: Float, y: Float, core: Color) {
        if (k < 0.02f) return
        val c = Offset(x * size.width, y * size.height)
        val r = size.width * 0.075f
        drawCircle(Brush.radialGradient(listOf(core.copy(alpha = 0.55f * k), Color.Transparent), c, r * 4f), r * 4f, c)
        drawCircle(core.copy(alpha = k), r, c)
    }
    sun(dawn, 0.30f, 0.40f, Color(0xFFFFE7B0))
    sun(day, 0.60f, 0.24f, Color(0xFFFFF0B8))
    sun(dusk, 0.32f, 0.41f, Color(0xFFFFCF9A))
}

private fun DrawScope.drawTree(x: Float, y: Float, k: Float, crown: androidx.compose.ui.graphics.Path, color: Color) {
    val w = size.width * 0.085f * k
    val px = x * size.width; val py = y * size.height
    drawRoundRect(color, Offset(px - w * 0.09f, py - w * 0.9f), Size(w * 0.18f, w * 1.3f), CornerRadius(w * 0.08f))
    translate(px, py - w * 1.05f) { scale(k, k, Offset.Zero) { drawPath(crown, color) } }
}

private fun DrawScope.tuft(x: Float, y: Float, h: Float, color: Color) {
    val stroke = h * 0.22f
    for (d in listOf(-0.45f, 0f, 0.45f)) drawLine(color, Offset(x + d * h * 0.4f, y), Offset(x + d * h, y - h * (1f - 0.25f * kotlin.math.abs(d))),
        stroke, androidx.compose.ui.graphics.StrokeCap.Round)
}

private fun DrawScope.flower(x: Float, y: Float, r: Float, petal: Color, alpha: Float) {
    for (i in 0 until 5) {
        val a = i * 1.2566f
        drawCircle(petal.copy(alpha = alpha), r * 0.52f, Offset(x + r * 0.55f * sin(a), y - r * 0.55f * kotlin.math.cos(a)))
    }
    drawCircle(Color(0xFFFFC24D).copy(alpha = alpha), r * 0.36f, Offset(x, y))
}
