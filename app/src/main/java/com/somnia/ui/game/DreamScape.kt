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
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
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

/** Paysages de l'accueil ; [nest] et [nestTop] colorent le coussin de Brumi (jour puis nuit). */
enum class Landscape(val id: String, val nest: Pair<Long, Long>, val nestTop: Pair<Long, Long>) {
    MEADOW("scape_meadow", 0xFF5FB374 to 0xFF2C6470, 0xFF92DB8F to 0xFF3F8080),
    BEACH("scape_beach", 0xFFE58F7B to 0xFF7A5480, 0xFFFFC2AE to 0xFF9C74A0),
    FOREST("scape_forest", 0xFF4E8F62 to 0xFF24505A, 0xFF7DBB78 to 0xFF357070),
    SNOW("scape_snow", 0xFF8FA8E6 to 0xFF46518F, 0xFFC3D3FA to 0xFF6877BA);

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: MEADOW }
}

/**
 * Paysage de l'accueil, éclairé selon l'heure de l'utilisateur. [shore] : hauteur (px) où doit commencer
 * le sol, pour que les personnages marchent toujours dessus quelle que soit la taille du panneau (0 = par défaut).
 */
@Composable
fun DreamScape(weights: Map<DayPhase, Float>, landscape: Landscape, modifier: Modifier = Modifier, shore: FloatState? = null) {
    val day = weights[DayPhase.DAY] ?: 0f
    val dawn = weights[DayPhase.DAWN] ?: 0f
    val dusk = weights[DayPhase.DUSK] ?: 0f
    val night = weights[DayPhase.NIGHT] ?: 0f
    val dark = (night + dusk * 0.6f).coerceIn(0f, 1f)
    // Lu seulement au dessin : l'animation ne recompose rien.
    val t = rememberInfiniteTransition(label = "vent").animateFloat(0f, 1f, infiniteRepeatable(tween(120_000, easing = LinearEasing)), label = "t")
    fun lift(height: Float): Float {
        val y = shore?.floatValue ?: 0f
        return if (y <= 0f) 0f else (height * 0.53f - y).coerceIn(-0.05f * height, 0.2f * height)
    }
    BoxWithConstraints(modifier) {
        Box(Modifier.fillMaxSize().drawWithCache {
            val sky = Brush.verticalGradient(listOf(SkyTop.at(weights), SkyMid.at(weights), SkyLow.at(weights)), 0f, size.height * 0.54f)
            onDrawBehind { drawRect(sky); drawStars(dark); drawSun(dawn, day, dusk, lift(size.height)) }
        })
        val moonSize = maxWidth * 0.23f
        if (night > 0.02f) MoonView(MoonPhase.fraction(System.currentTimeMillis()),
            Modifier.offset(maxWidth * 0.50f, maxHeight * 0.185f).size(moonSize)
                .graphicsLayer { alpha = night; compositingStrategy = CompositingStrategy.ModulateAlpha })
        Box(Modifier.fillMaxSize().drawWithCache {
            val clouds = listOf(0.05f, 0.42f, 0.74f).mapIndexed { i, x -> Triple(x, 0.17f + 0.075f * i, cloudPath(size.width * (0.15f - 0.02f * i))) }
            val cloudColor = Color.White.copy(alpha = 0.85f * (day + dawn * 0.8f) + 0.35f * dusk + 0.10f * night)
            onDrawBehind {
                if (landscape == Landscape.SNOW && night > 0.05f) aurora(night, t.value)
                for ((x, y, path) in clouds) {
                    val px = ((x + t.value) % 1f) * 1.4f - 0.2f
                    translate(px * size.width, y * size.height) { drawPath(path, cloudColor) }
                }
            }
        })
        val low = when (landscape) {
            Landscape.MEADOW -> MeadowLow; Landscape.BEACH -> SandLow; Landscape.FOREST -> MossLow; Landscape.SNOW -> SnowLow
        }.at(weights)
        // Bas du sol découvert quand le paysage remonte.
        Box(Modifier.fillMaxSize().drawBehind { val d = lift(size.height); if (d > 0f) drawRect(low, Offset(0f, size.height - d - 1f), Size(size.width, d + 1f)) })
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = -lift(size.height) }.drawWithCache {
            when (landscape) {
                Landscape.MEADOW -> meadow(weights, dark, t)
                Landscape.BEACH -> beach(weights, dark, t)
                Landscape.FOREST -> forest(weights, dark, t)
                Landscape.SNOW -> snow(weights, t)
            }
        })
    }
}

private fun CacheDrawScope.meadow(w: Map<DayPhase, Float>, dark: Float, t: State<Float>): DrawResult {
    val far = hillPath(size, 0.44f, 0.05f, 0.1f)
    val mid = hillPath(size, 0.485f, 0.035f, 0.55f)
    val meadow = hillPath(size, 0.53f, 0.022f, 0.3f)
    val ground = Brush.verticalGradient(listOf(MeadowTop.at(w), MeadowLow.at(w)), size.height * 0.52f, size.height)
    val rnd = Random(11)
    val tufts = List(46) { Offset(rnd.nextFloat(), 0.565f + 0.43f * rnd.nextFloat()) }
    val flowers = List(34) { Triple(rnd.nextFloat(), 0.56f + 0.42f * rnd.nextFloat(), rnd.nextInt(petals.size)) }
    val crown = cloudPath(size.width * 0.085f)
    val farColor = Far.at(w); val midColor = Mid.at(w); val treeColor = Tree.at(w); val grass = Grass.at(w)
    return onDrawBehind {
        drawPath(far, farColor)
        for ((x, k) in treeSpots) drawTree(x, hillY(x, 0.485f, 0.035f, 0.55f), k, crown, treeColor)
        drawPath(mid, midColor)
        drawPath(meadow, ground)
        // Plus c'est proche, plus c'est grand : la prairie prend de la profondeur.
        for (o in tufts) tuft(o.x * size.width, o.y * size.height, near(o.y, 0.5f, 2.2f) * 9.dp.toPx(), grass)
        for ((x, y, c) in flowers) flower(x * size.width, y * size.height, near(y, 0.6f, 2f) * 5.dp.toPx(), petals[c], 1f - 0.55f * dark)
        fireflies(dark, t.value)
    }
}

private val SeaTop = Tones(0xFF9FC4E8, 0xFF5DC3E8, 0xFF7A66AE, 0xFF1F2C68)
private val SeaLow = Tones(0xFFC6E3EA, 0xFF9BE6E6, 0xFFC78FB0, 0xFF31538A)
private val SandTop = Tones(0xFFFFE6C4, 0xFFFFEBBE, 0xFFE3B79C, 0xFF6A6698)
private val SandLow = Tones(0xFFF2C79C, 0xFFF7D08C, 0xFFB98689, 0xFF464878)
private val SandWet = Tones(0xFFE3BE9C, 0xFFE8C68C, 0xFFB08A92, 0xFF50527F)
private val Palm = Tones(0xFF7DB89A, 0xFF4FBF85, 0xFF4C6E8A, 0xFF1F3F66)
private val PalmTrunk = Tones(0xFFB08C7A, 0xFFB98B63, 0xFF6F5A78, 0xFF2E315E)

private fun CacheDrawScope.beach(w: Map<DayPhase, Float>, dark: Float, t: State<Float>): DrawResult {
    val horizon = size.height * 0.45f
    val sea = Brush.verticalGradient(listOf(SeaTop.at(w), SeaLow.at(w)), horizon, size.height * 0.56f)
    val shore = hillPath(size, 0.55f, 0.022f, 0.3f)
    val sand = Brush.verticalGradient(listOf(SandTop.at(w), SandLow.at(w)), size.height * 0.55f, size.height)
    val wet = SandWet.at(w); val palm = Palm.at(w); val trunk = PalmTrunk.at(w); val isle = Far.at(w)
    val foam = Color.White.copy(alpha = 0.85f - 0.45f * dark)
    val rnd = Random(21)
    val glints = List(26) { Triple(rnd.nextFloat(), 0.46f + 0.075f * rnd.nextFloat(), rnd.nextFloat()) }
    val shells = List(16) { Triple(rnd.nextFloat(), 0.60f + 0.38f * rnd.nextFloat(), rnd.nextInt(3)) }
    val grains = List(70) { Offset(rnd.nextFloat(), 0.585f + 0.41f * rnd.nextFloat()) }
    return onDrawBehind {
        drawOval(isle, Offset(size.width * 0.16f, horizon - size.height * 0.022f), Size(size.width * 0.26f, size.height * 0.05f))
        drawOval(isle, Offset(size.width * 0.30f, horizon - size.height * 0.013f), Size(size.width * 0.20f, size.height * 0.03f))
        drawRect(sea, Offset(0f, horizon), Size(size.width, size.height - horizon))
        for ((x, y, p) in glints) {
            val a = 0.5f + 0.5f * sin((t.value * 30f + p) * 6.283f)
            val len = (6f + 22f * (y - 0.45f) * 10f) * density
            drawLine(Color.White.copy(alpha = 0.55f * a * (1f - 0.4f * dark)), Offset(x * size.width - len / 2, y * size.height),
                Offset(x * size.width + len / 2, y * size.height), 1.8.dp.toPx(), StrokeCap.Round)
        }
        // Le ressac : l'écume monte et redescend sur le sable mouillé.
        val tide = 0.5f + 0.5f * sin(t.value * 20f * 6.283f)
        translate(0f, -9.dp.toPx()) { drawPath(shore, wet) }
        translate(0f, -(4.dp.toPx() + 13.dp.toPx() * (1f - tide))) { drawPath(shore, foam) }
        translate(0f, -(13.dp.toPx() * (1f - tide))) { drawPath(shore, wet) }
        drawPath(shore, sand)
        palmTree(0.07f, 0.575f, 1f, 0.10f, palm, trunk)
        palmTree(0.95f, 0.565f, 0.8f, -0.09f, palm, trunk)
        for (g in grains) drawCircle(wet.copy(alpha = 0.6f), near(g.y, 0.6f, 1.6f) * 1.3.dp.toPx(), Offset(g.x * size.width, g.y * size.height))
        for ((x, y, kind) in shells) shell(x * size.width, y * size.height, near(y, 0.7f, 1.6f) * 6.dp.toPx(), kind, 1f - 0.5f * dark)
    }
}

private val PineFar = Tones(0xFFA6C2C2, 0xFF93CDB8, 0xFF7A78A8, 0xFF2C3D74)
private val PineMid = Tones(0xFF82AD9E, 0xFF5DB08A, 0xFF566A93, 0xFF203560)
private val PineNear = Tones(0xFF5F9480, 0xFF3C936E, 0xFF3D557E, 0xFF152850)
private val MossTop = Tones(0xFFA9CB98, 0xFF8CCB85, 0xFF66907F, 0xFF28505F)
private val MossLow = Tones(0xFF6CA17A, 0xFF4FA36D, 0xFF3A6467, 0xFF152F49)

private fun CacheDrawScope.forest(w: Map<DayPhase, Float>, dark: Float, t: State<Float>): DrawResult {
    val pine = pinePath(size.width * 0.10f)
    val moss = hillPath(size, 0.53f, 0.022f, 0.3f)
    // Sous-bois plein derrière chaque rangée : le ciel ne perce pas entre les troncs.
    val back = hillPath(size, 0.435f, 0.02f, 0.7f)
    val under = hillPath(size, 0.488f, 0.015f, 0.2f)
    val ground = Brush.verticalGradient(listOf(MossTop.at(w), MossLow.at(w)), size.height * 0.52f, size.height)
    val c1 = PineFar.at(w); val c2 = PineMid.at(w); val c3 = PineNear.at(w); val fern = MossLow.at(w)
    val rnd = Random(31)
    val row1 = List(13) { (it + rnd.nextFloat() * 0.6f) / 12.5f to 0.8f + 0.4f * rnd.nextFloat() }
    val row2 = List(9) { (it + rnd.nextFloat() * 0.5f) / 8.5f to 1.0f + 0.5f * rnd.nextFloat() }
    // Les plus grands sapins encadrent la scène sans cacher Brumi.
    val row3 = listOf(-0.02f to 1.55f, 0.12f to 1.1f, 0.89f to 1.15f, 1.03f to 1.6f)
    val shrooms = List(13) { Triple(rnd.nextFloat(), 0.575f + 0.4f * rnd.nextFloat(), rnd.nextInt(2)) }
    val tufts = List(50) { Offset(rnd.nextFloat(), 0.565f + 0.43f * rnd.nextFloat()) }
    return onDrawBehind {
        fun pines(row: List<Pair<Float, Float>>, y: Float, c: Color) = row.forEach { (x, k) ->
            translate(x * size.width, y * size.height) { scale(k, k, Offset.Zero) { drawPath(pine, c) } }
        }
        pines(row1, 0.475f, c1); drawPath(back, c1)
        pines(row2, 0.515f, c2); drawPath(under, c2)
        pines(row3, 0.555f, c3)
        drawPath(moss, ground)
        for (o in tufts) tuft(o.x * size.width, o.y * size.height, near(o.y, 0.5f, 2.2f) * 11.dp.toPx(), fern.copy(alpha = 0.7f))
        for ((x, y, k) in shrooms) mushroom(x * size.width, y * size.height, near(y, 0.6f, 1.8f) * 9.dp.toPx(), k == 0, dark, t.value)
        fireflies(dark, t.value)
    }
}

private val Peak = Tones(0xFFAFA9DC, 0xFF9DBBEA, 0xFF7A6BB2, 0xFF353C80)
private val PeakSnow = Tones(0xFFFFE9EC, 0xFFFFFFFF, 0xFFE9C8DE, 0xFF8C97D4)
private val SnowHill = Tones(0xFFE3DAF2, 0xFFDCEBFC, 0xFFB7A3D2, 0xFF5562A6)
private val SnowTop = Tones(0xFFFFF4F2, 0xFFFFFFFF, 0xFFDDCBE6, 0xFF7E8BCB)
private val SnowLow = Tones(0xFFDCD6F0, 0xFFD3E4F8, 0xFFA496CB, 0xFF434F94)
private val SnowPine = Tones(0xFF8FA9BE, 0xFF7BB5B8, 0xFF66699F, 0xFF27366E)

private fun CacheDrawScope.snow(w: Map<DayPhase, Float>, t: State<Float>): DrawResult {
    val peaks = listOf(Triple(0.18f, 0.32f, 0.34f), Triple(0.80f, 0.30f, 0.38f), Triple(0.50f, 0.37f, 0.30f)).map { (x, top, half) ->
        fun tri(k: Float) = Path().apply {
            val px = x * size.width; val py = top * size.height; val h = (0.52f - top) * size.height * k; val hw = half * size.width * k
            moveTo(px, py); lineTo(px + hw, py + h)
            if (k < 1f) { lineTo(px + hw * 0.4f, py + h * 0.78f); lineTo(px, py + h * 1.12f); lineTo(px - hw * 0.45f, py + h * 0.8f) }
            lineTo(px - hw, py + h); close()
        }
        tri(1f) to tri(0.34f)
    }
    val back = hillPath(size, 0.485f, 0.035f, 0.55f)
    val front = hillPath(size, 0.53f, 0.022f, 0.3f)
    val ground = Brush.verticalGradient(listOf(SnowTop.at(w), SnowLow.at(w)), size.height * 0.52f, size.height)
    val pine = pinePath(size.width * 0.085f)
    val peak = Peak.at(w); val cap = PeakSnow.at(w); val hill = SnowHill.at(w); val tree = SnowPine.at(w); val shade = SnowLow.at(w)
    val rnd = Random(41)
    val flakes = List(60) { floatArrayOf(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 1.4f, (6 + rnd.nextInt(7)).toFloat()) }
    val mounds = List(14) { Triple(rnd.nextFloat(), 0.60f + 0.38f * rnd.nextFloat(), 0.7f + rnd.nextFloat()) }
    return onDrawBehind {
        for ((rock, white) in peaks) { drawPath(rock, peak); drawPath(white, cap) }
        for ((x, k) in treeSpots) translate(x * size.width, (hillY(x, 0.485f, 0.035f, 0.55f) + 0.01f) * size.height) {
            scale(k * 1.15f, k * 1.15f, Offset.Zero) { drawPath(pine, tree) }
            // Un peu de neige sur la cime
            scale(k * 0.42f, k * 0.42f, Offset(0f, -size.width * 0.085f * 2.9f * k * 1.15f)) { translate(0f, -size.width * 0.085f * 0.1f) { drawPath(pine, cap) } }
        }
        drawPath(back, hill)
        drawPath(front, ground)
        for ((x, y, k) in mounds) drawOval(shade.copy(alpha = 0.55f), Offset(x * size.width - 16.dp.toPx() * k, y * size.height), Size(32.dp.toPx() * k, 7.dp.toPx() * k))
        for ((x, y, r, v) in flakes) {
            // Vitesse entière sur la boucle : pas de saut quand l'animation recommence.
            val fy = (y + t.value * v) % 1f
            val fx = x + 0.02f * sin((t.value * v * 2f + x) * 6.283f)
            drawCircle(Color.White.copy(alpha = 0.85f), r * density * 1.3f, Offset(fx * size.width, fy * size.height))
        }
    }
}

/** Plus un élément est bas dans l'image, plus il est proche, donc grand. */
private fun near(y: Float, base: Float, k: Float) = base + k * (y - 0.55f)

/** Sapin arrondi : pied à l'origine, demi-largeur [w]. */
private fun pinePath(w: Float): Path {
    var p = Path().apply { addRect(Rect(-w * 0.12f, -w * 0.5f, w * 0.12f, w * 0.25f)) }
    for ((base, half, h) in listOf(Triple(-0.35f, 1f, 1.25f), Triple(-1.05f, 0.78f, 1.1f), Triple(-1.7f, 0.55f, 1.2f))) {
        val y = base * w; val hw = half * w
        val tier = Path().apply {
            moveTo(0f, y - h * w)
            quadraticTo(hw * 0.35f, y - h * w * 0.35f, hw, y)
            quadraticTo(0f, y + w * 0.22f, -hw, y)
            quadraticTo(-hw * 0.35f, y - h * w * 0.35f, 0f, y - h * w)
            close()
        }
        p = Path().apply { op(p, tier, PathOperation.Union) } // union : aucun trou là où les étages se chevauchent
    }
    return p
}

private fun DrawScope.fireflies(dark: Float, t: Float) {
    if (dark < 0.05f) return
    for ((x, y, p) in flySpots) {
        val a = dark * (0.5f + 0.5f * sin((t * 40f + p) * 6.283f))
        val c = Offset((x + 0.012f * sin((t * 12f + p) * 6.283f)) * size.width, y * size.height)
        drawCircle(Color(0xFFFFE9A0).copy(alpha = 0.22f * a), 7.dp.toPx(), c)
        drawCircle(Color(0xFFFFF4C8).copy(alpha = a), 1.8.dp.toPx(), c)
    }
}

private fun DrawScope.palmTree(x: Float, y: Float, k: Float, lean: Float, leaf: Color, trunk: Color) {
    val u = size.width * 0.30f * k
    val foot = Offset(x * size.width, y * size.height)
    val top = Offset(foot.x + lean * size.width, foot.y - u * 1.15f)
    drawPath(Path().apply {
        moveTo(foot.x - u * 0.07f, foot.y); quadraticTo(foot.x, foot.y - u * 0.7f, top.x - u * 0.03f, top.y)
        lineTo(top.x + u * 0.03f, top.y); quadraticTo(foot.x + u * 0.12f, foot.y - u * 0.7f, foot.x + u * 0.07f, foot.y); close()
    }, trunk)
    for ((dx, dy) in listOf(-0.62f to 0.10f, -0.50f to -0.24f, 0.0f to -0.42f, 0.50f to -0.24f, 0.62f to 0.10f)) {
        val end = Offset(top.x + dx * u, top.y + dy * u)
        val bend = Offset(top.x + dx * u * 0.5f, top.y + dy * u * 0.5f - u * 0.20f)
        val under = Offset(bend.x + if (dx == 0f) u * 0.12f else 0f, bend.y + u * 0.17f)
        drawPath(Path().apply { moveTo(top.x, top.y); quadraticTo(bend.x, bend.y, end.x, end.y); quadraticTo(under.x, under.y, top.x, top.y); close() }, leaf)
    }
}

private fun DrawScope.shell(x: Float, y: Float, r: Float, kind: Int, alpha: Float) {
    when (kind) {
        0 -> { // étoile de mer
            val c = Color(0xFFFF9C82).copy(alpha = alpha)
            for (i in 0 until 5) drawLine(c, Offset(x, y), Offset(x + r * sin(i * 1.2566f), y - r * kotlin.math.cos(i * 1.2566f)), r * 0.55f, StrokeCap.Round)
        }
        1 -> { // coquillage
            drawArc(Color(0xFFFFF3EE).copy(alpha = alpha), 180f, 180f, true, Offset(x - r, y - r), Size(2 * r, 2 * r))
            for (d in listOf(-0.5f, 0f, 0.5f)) drawLine(Color(0xFFE9B3BC).copy(alpha = alpha), Offset(x, y), Offset(x + d * r, y - r * 0.75f), r * 0.12f)
        }
        else -> drawOval(Color(0xFFB9AEC4).copy(alpha = alpha), Offset(x - r * 0.8f, y - r * 0.5f), Size(r * 1.6f, r))
    }
}

private fun DrawScope.mushroom(x: Float, y: Float, r: Float, red: Boolean, dark: Float, t: Float) {
    val glow = if (red) Color(0xFFFF9FB6) else Color(0xFF8FF0E0)
    if (dark > 0.05f) {
        val a = dark * (0.30f + 0.12f * sin((t * 16f + x) * 6.283f))
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = a), Color.Transparent), Offset(x, y - r), r * 3f), r * 3f, Offset(x, y - r))
    }
    drawRoundRect(Color(0xFFFFF1DC), Offset(x - r * 0.25f, y - r * 0.9f), Size(r * 0.5f, r), CornerRadius(r * 0.2f))
    drawArc(if (red) Color(0xFFEF7D8E) else Color(0xFF69CFC2), 180f, 180f, true, Offset(x - r, y - r * 1.7f), Size(r * 2f, r * 1.8f))
    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.17f, Offset(x - r * 0.35f, y - r * 1.15f))
    drawCircle(Color.White.copy(alpha = 0.85f), r * 0.13f, Offset(x + r * 0.3f, y - r * 1.3f))
}

private fun DrawScope.aurora(night: Float, t: Float) {
    for ((i, c) in listOf(Color(0xFF6FF0C8), Color(0xFF9A8CFF)).withIndex()) {
        val band = Path()
        val n = 20
        fun y(x: Float) = (0.20f + 0.05f * i + 0.025f * sin((x * 1.4f + t * 3f + i * 0.4f) * 6.283f)) * size.height
        for (k in 0..n) { val x = k / n.toFloat(); if (k == 0) band.moveTo(0f, y(0f)) else band.lineTo(x * size.width, y(x)) }
        for (k in n downTo 0) { val x = k / n.toFloat(); band.lineTo(x * size.width, y(x) + size.height * 0.13f) }
        band.close()
        drawPath(band, Brush.verticalGradient(listOf(Color.Transparent, c.copy(alpha = 0.30f * night), Color.Transparent), size.height * 0.17f, size.height * 0.40f))
    }
}

private val flySpots = Random(12).let { r -> List(16) { Triple(r.nextFloat(), 0.46f + 0.26f * r.nextFloat(), r.nextFloat()) } }
private val starSpots = Random(5).let { r -> List(60) { Triple(r.nextFloat(), r.nextFloat() * 0.42f, 0.5f + r.nextFloat()) } }

private fun DrawScope.drawStars(dark: Float) {
    if (dark < 0.05f) return
    for ((x, y, r) in starSpots) drawCircle(Color.White.copy(alpha = dark * (0.3f + 0.4f * (r - 0.5f))), r * density, Offset(x * size.width, y * size.height))
}

private fun DrawScope.drawSun(dawn: Float, day: Float, dusk: Float, lift: Float) {
    fun sun(k: Float, x: Float, y: Float, core: Color) {
        if (k < 0.02f) return
        val c = Offset(x * size.width, y * size.height)
        val r = size.width * 0.075f
        drawCircle(Brush.radialGradient(listOf(core.copy(alpha = 0.55f * k), Color.Transparent), c, r * 4f), r * 4f, c)
        drawCircle(core.copy(alpha = k), r, c)
    }
    sun(dawn, 0.30f, 0.40f - lift / size.height, Color(0xFFFFE7B0))
    sun(day, 0.60f, 0.24f, Color(0xFFFFF0B8))
    sun(dusk, 0.32f, 0.41f - lift / size.height, Color(0xFFFFCF9A))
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
