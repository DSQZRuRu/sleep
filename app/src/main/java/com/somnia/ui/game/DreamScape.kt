package com.somnia.ui.game

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.Season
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

private val Sky = Tones(0xFFE9C9A6, 0xFFCFE3D6, 0xFFC9805A, 0xFF1D3836)
private val SkyLow = Tones(0xFFF5DFBB, 0xFFE3EFDC, 0xFFE2A66E, 0xFF274845)
private val Far = Tones(0xFFC2B998, 0xFFA9CBB0, 0xFF8A6B57, 0xFF28493F)
private val Mid = Tones(0xFFA0B58C, 0xFF8DBA8C, 0xFF6E6A4E, 0xFF365C48)
private val Tree = Tones(0xFF7A9A72, 0xFF5F9468, 0xFF4B5842, 0xFF213F37)
private val Meadow = Tones(0xFFB9BE73, 0xFFA7C46F, 0xFF8B8A50, 0xFF44704F)
private val Grass = Tones(0xFF7F8F4A, 0xFF6F9448, 0xFF5F6238, 0xFF2C5040)
private val Cloud = Tones(0xFFFBEBD4, 0xFFFBF6E6, 0xFFE8BC92, 0xFF2C4F4B)

private val petals = listOf(Color(0xFFFFFAF0), Color(0xFFE58A45), Color(0xFFF2C45E), Color(0xFFD9685A))
private val treeSpots = listOf(0.05f to 1f, 0.17f to 0.7f, 0.30f to 0.5f, 0.71f to 0.55f, 0.83f to 0.85f, 0.96f to 1.1f)

/** Trait d'encre des décors, un peu plus sombre la nuit. */
private fun inkLine(dark: Float) = lerp(Color(0xFF2C2A24), Color(0xFF0B1716), dark)

/** Forme pleine cernée à l'encre. */
private fun DrawScope.inkFill(path: Path, fill: Color, line: Color, width: Float) {
    drawPath(path, fill)
    drawPath(path, line, style = Stroke(width, join = StrokeJoin.Round))
}

/** Colline pleine avec sa crête à l'encre. */
private class Ridge(val body: Path, val crest: Path)
private fun ridge(size: Size, y: Float, amp: Float, phase: Float) = Ridge(hillPath(size, y, amp, phase), hillPath(size, y, amp, phase, open = true))
private fun DrawScope.drawRidge(h: Ridge, fill: Color, line: Color, width: Float) {
    drawPath(h.body, fill)
    drawPath(h.crest, line, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Paysages de l'accueil ; [nest] et [nestTop] colorent le coussin de Brumi (jour puis nuit). */
enum class Landscape(val id: String, val nest: Pair<Long, Long>, val nestTop: Pair<Long, Long>) {
    MEADOW("scape_meadow", 0xFFD07C3E to 0xFFA85A2C, 0xFFF0B070 to 0xFFD08A50),
    BEACH("scape_beach", 0xFF4F8F96 to 0xFF35666B, 0xFF8FC0BC to 0xFF5A9094),
    FOREST("scape_forest", 0xFFB9503F to 0xFF8A3C30, 0xFFE08A78 to 0xFFB5604F),
    SNOW("scape_snow", 0xFFD9982E to 0xFFA87424, 0xFFF4CB74 to 0xFFD0A04A);

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: MEADOW }
}

/**
 * Paysage de l'accueil, éclairé selon l'heure de l'utilisateur. [shore] : hauteur (px) où doit commencer
 * le sol, pour que les personnages marchent toujours dessus quelle que soit la taille du panneau (0 = par défaut).
 */
@Composable
fun DreamScape(
    weights: Map<DayPhase, Float>, landscape: Landscape, modifier: Modifier = Modifier, shore: FloatState? = null,
    season: Season = seasonNow(),
) {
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
            val sky = Sky.at(weights); val low = SkyLow.at(weights)
            val haze = hillPath(size, 0.35f, 0.05f, 0.8f)
            onDrawBehind { drawRect(sky); drawPath(haze, low); drawStars(dark); drawSun(dawn, day, dusk, lift(size.height), inkLine(dark)) }
        })
        val moonSize = maxWidth * 0.23f
        if (night > 0.02f) MoonView(MoonPhase.fraction(System.currentTimeMillis()),
            Modifier.offset(maxWidth * 0.50f, maxHeight * 0.185f).size(moonSize)
                .graphicsLayer { alpha = night; compositingStrategy = CompositingStrategy.ModulateAlpha })
        Box(Modifier.fillMaxSize().drawWithCache {
            val clouds = listOf(0.05f, 0.42f, 0.74f).mapIndexed { i, x -> Triple(x, 0.17f + 0.075f * i, cloudPath(size.width * (0.15f - 0.02f * i))) }
            val cloudColor = Cloud.at(weights); val line = inkLine(dark)
            onDrawBehind {
                if (landscape == Landscape.SNOW && night > 0.05f) aurora(night, t.value)
                for ((x, y, path) in clouds) {
                    val px = ((x + t.value) % 1f) * 1.4f - 0.2f
                    translate(px * size.width, y * size.height) { inkFill(path, cloudColor, line, 2.2.dp.toPx()) }
                }
            }
        })
        val low = when (landscape) {
            Landscape.MEADOW -> seasonGround(Meadow.at(weights), season, weights)
            Landscape.FOREST -> seasonGround(Moss.at(weights), season, weights)
            Landscape.BEACH -> Sand.at(weights)
            Landscape.SNOW -> Snow.at(weights)
        }
        // Bas du sol découvert quand le paysage remonte.
        Box(Modifier.fillMaxSize().drawBehind { val d = lift(size.height); if (d > 0f) drawRect(low, Offset(0f, size.height - d - 1f), Size(size.width, d + 1f)) })
        // Le décor fixe est peint une fois et gardé en image ; seul ce qui bouge est redessiné (la mer, elle, bouge partout).
        Box(Modifier.fillMaxSize().graphicsLayer {
            translationY = -lift(size.height)
            if (landscape != Landscape.BEACH) compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithCache {
            when (landscape) {
                Landscape.MEADOW -> meadow(weights, dark, season)
                Landscape.BEACH -> beach(weights, dark, t)
                Landscape.FOREST -> forest(weights, dark, season)
                Landscape.SNOW -> snow(weights, dark)
            }
        })
        if (landscape != Landscape.BEACH) Box(Modifier.fillMaxSize().graphicsLayer { translationY = -lift(size.height) }.drawWithCache {
            val line = inkLine(dark)
            val sky = if (landscape == Landscape.SNOW) Season.WINTER else season
            val falling = if (landscape == Landscape.SNOW) heavySnow else fallingFor(season)
            onDrawBehind {
                if (landscape != Landscape.SNOW && (season == Season.SUMMER || season == Season.SPRING)) fireflies(dark, t.value)
                drawFalling(falling, sky, t.value, dark, line)
            }
        })
    }
}

private val AutumnTree = Tones(0xFFC98A4E, 0xFFDD9147, 0xFF9C5834, 0xFF5C4634)
private val AutumnTree2 = Tones(0xFFC9A652, 0xFFE3B852, 0xFFA9743A, 0xFF5E5538)
private val AutumnGround = Tones(0xFFCDB06A, 0xFFCDB862, 0xFF9C7A46, 0xFF5B6142)
private val SpringTree = Tones(0xFFE6B8AA, 0xFFF0BEC0, 0xFFBC807A, 0xFF63606A)
private val SpringTree2 = Tones(0xFFF3DCC8, 0xFFFBEFE6, 0xFFD6A58E, 0xFF7A7F80)
private val springPetals = listOf(Color(0xFFFFFAF0), Color(0xFFF0A9AE), Color(0xFFF2C45E), Color(0xFFE58A8A))
private val fallenLeaves = listOf(Color(0xFFD9743A), Color(0xFFE0A63C), Color(0xFFB9503F), Color(0xFFC98A4E))

fun seasonNow(): Season = java.time.LocalDate.now().let { Season.of(it.monthValue, it.dayOfMonth) }

/** Couleur du sol selon la saison : givré l'hiver, doré l'automne. */
private fun seasonGround(base: Color, season: Season, w: Map<DayPhase, Float>): Color = when (season) {
    Season.WINTER -> lerp(base, Snow.at(w), 0.88f)
    Season.AUTUMN -> lerp(base, AutumnGround.at(w), 0.75f)
    else -> base
}

private class Falling(val x: Float, val y: Float, val size: Float, val speed: Int, val kind: Int)

/** Ce qui tombe du ciel : flocons, feuilles ou pétales. La quantité varie d'un jour à l'autre. */
private fun fallingFor(season: Season): List<Falling> {
    val most = when (season) { Season.WINTER -> 46; Season.AUTUMN -> 11; Season.SPRING -> 12; Season.SUMMER -> return emptyList() }
    val today = Random(java.time.LocalDate.now().toEpochDay()).nextFloat()
    val rnd = Random(51)
    return List((most * (0.45f + 0.55f * today)).toInt()) {
        Falling(rnd.nextFloat(), rnd.nextFloat(), 0.6f + rnd.nextFloat() * 0.9f, 5 + rnd.nextInt(5), rnd.nextInt(4))
    }
}

/** Vallée des flocons : il y neige toute l'année. */
private val heavySnow = Random(41).let { r -> List(60) { Falling(r.nextFloat(), r.nextFloat(), 0.4f + r.nextFloat() * 0.95f, 6 + r.nextInt(7), 0) } }

private fun DrawScope.drawFalling(items: List<Falling>, season: Season, t: Float, dark: Float, line: Color) {
    for (f in items) {
        // Vitesse entière sur la boucle : pas de saut quand l'animation recommence.
        val y = ((f.y + t * f.speed) % 1f) * size.height
        val sway = sin((t * f.speed * 3f + f.x) * 6.283f)
        if (season == Season.WINTER) {
            drawCircle(Color(0xFFFFFAF0).copy(alpha = 0.92f), f.size * 1.9.dp.toPx(), Offset((f.x + 0.02f * sway) * size.width, y))
        } else {
            val c = if (season == Season.AUTUMN) fallenLeaves[f.kind] else springPetals[1]
            leaf(Offset((f.x + 0.05f * sway) * size.width, y), f.size * (if (season == Season.AUTUMN) 7 else 4).dp.toPx(), sway * 55f + f.kind * 40f,
                lerp(c, line, 0.35f * dark), line, vein = season == Season.AUTUMN)
        }
    }
}

/** Feuille en amande cernée à l'encre, centrée sur [c]. */
private fun DrawScope.leaf(c: Offset, r: Float, angle: Float, color: Color, line: Color, vein: Boolean) = rotate(angle, c) {
    val p = Path().apply {
        moveTo(c.x - r, c.y); quadraticTo(c.x, c.y - r * 0.95f, c.x + r, c.y); quadraticTo(c.x, c.y + r * 0.95f, c.x - r, c.y); close()
    }
    inkFill(p, color, line, 1.4.dp.toPx())
    if (vein) drawLine(line, Offset(c.x - r * 1.35f, c.y), Offset(c.x + r * 0.35f, c.y), 1.2.dp.toPx(), StrokeCap.Round)
}

private fun CacheDrawScope.meadow(w: Map<DayPhase, Float>, dark: Float, season: Season): DrawResult {
    val far = ridge(size, 0.44f, 0.05f, 0.1f)
    val mid = ridge(size, 0.485f, 0.035f, 0.55f)
    val meadow = ridge(size, 0.53f, 0.022f, 0.3f)
    val winter = season == Season.WINTER
    val ground = seasonGround(Meadow.at(w), season, w); val line = inkLine(dark)
    val rnd = Random(11)
    val tufts = List(46) { Offset(rnd.nextFloat(), 0.565f + 0.43f * rnd.nextFloat()) }
    val flowers = List(34) { Triple(rnd.nextFloat(), 0.56f + 0.42f * rnd.nextFloat(), rnd.nextInt(petals.size)) }
    val crown = cloudPath(size.width * 0.085f)
    val farColor = lerp(Far.at(w), SnowHill.at(w), if (winter) 0.6f else 0f)
    val midColor = if (winter) lerp(Mid.at(w), SnowHill.at(w), 0.75f) else seasonGround(Mid.at(w), season, w)
    val snowCap = PeakSnow.at(w); val shade = SnowShade.at(w)
    val treeColors = when (season) {
        Season.AUTUMN -> listOf(AutumnTree, AutumnTree2)
        Season.SPRING -> listOf(SpringTree, SpringTree2)
        else -> listOf(Tree)
    }.map { it.at(w) }
    val grass = if (winter) lerp(Grass.at(w), Snow.at(w), 0.35f) else Grass.at(w)
    return onDrawBehind {
        drawRidge(far, farColor, line, 2.dp.toPx())
        treeSpots.forEachIndexed { i, (x, k) ->
            drawTree(x, hillY(x, 0.485f, 0.035f, 0.55f), k, crown, treeColors[i % treeColors.size], line, snowCap.takeIf { winter })
        }
        drawRidge(mid, midColor, line, 2.4.dp.toPx())
        drawRidge(meadow, ground, line, 3.dp.toPx())
        // Plus c'est proche, plus c'est grand : la prairie prend de la profondeur.
        if (winter) flowers.forEachIndexed { i, (x, y, _) -> if (i % 3 == 0) mound(x, y, shade) }
        tufts.forEachIndexed { i, o -> if (!winter || i % 3 == 0) tuft(o.x * size.width, o.y * size.height, near(o.y, 0.5f, 2.2f) * 9.dp.toPx(), grass) }
        flowers.forEachIndexed { i, (x, y, c) ->
            val at = Offset(x * size.width, y * size.height)
            val r = near(y, 0.6f, 2f) * 5.dp.toPx()
            when {
                // Quelques perce-neige seulement, les autres fleurs dorment.
                winter -> if (i % 6 == 0) snowdrop(at.x, at.y, r * 2.2f, line, grass)
                season == Season.AUTUMN && i % 4 != 0 -> leaf(at, r * 1.25f, i * 47f, lerp(fallenLeaves[c], line, 0.35f * dark), line, vein = true)
                else -> flower(at.x, at.y, r, (if (season == Season.SPRING) springPetals else petals)[c], 1f - 0.45f * dark, line)
            }
        }
    }
}

private val Sea = Tones(0xFF8FB4B0, 0xFF7FB8B8, 0xFF7F7472, 0xFF24504F)
private val Sand = Tones(0xFFEBCF9E, 0xFFF0DCA4, 0xFFCFA071, 0xFF6B6A50)
private val SandWet = Tones(0xFFD3B380, 0xFFD9BF82, 0xFFAE8158, 0xFF55583F)
private val Palm = Tones(0xFF6F9A68, 0xFF5F9E62, 0xFF55603F, 0xFF234A3B)
private val PalmTrunk = Tones(0xFFA5794E, 0xFFB0814F, 0xFF7A5238, 0xFF3F3A2A)

private fun CacheDrawScope.beach(w: Map<DayPhase, Float>, dark: Float, t: State<Float>): DrawResult {
    val horizon = size.height * 0.45f
    val sea = Sea.at(w); val line = inkLine(dark)
    val shoreLine = hillPath(size, 0.55f, 0.022f, 0.3f, open = true)
    val shore = hillPath(size, 0.55f, 0.022f, 0.3f)
    val sand = Sand.at(w)
    val wet = SandWet.at(w); val palm = Palm.at(w); val trunk = PalmTrunk.at(w); val isle = Far.at(w)
    val foam = lerp(Color(0xFFFFFAF0), Color(0xFF86A79C), dark)
    val rnd = Random(21)
    val glints = List(26) { Triple(rnd.nextFloat(), 0.46f + 0.075f * rnd.nextFloat(), rnd.nextFloat()) }
    val shells = List(16) { Triple(rnd.nextFloat(), 0.60f + 0.38f * rnd.nextFloat(), rnd.nextInt(3)) }
    val grains = List(70) { Offset(rnd.nextFloat(), 0.585f + 0.41f * rnd.nextFloat()) }
    return onDrawBehind {
        drawOval(isle, Offset(size.width * 0.16f, horizon - size.height * 0.022f), Size(size.width * 0.26f, size.height * 0.05f))
        drawOval(line, Offset(size.width * 0.16f, horizon - size.height * 0.022f), Size(size.width * 0.26f, size.height * 0.05f), style = Stroke(2.dp.toPx()))
        drawOval(isle, Offset(size.width * 0.30f, horizon - size.height * 0.013f), Size(size.width * 0.20f, size.height * 0.03f))
        drawRect(sea, Offset(0f, horizon), Size(size.width, size.height - horizon))
        drawLine(line, Offset(0f, horizon), Offset(size.width, horizon), 2.dp.toPx())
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
        drawPath(shoreLine, line, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
        palmTree(0.07f, 0.575f, 1f, 0.10f, palm, trunk, line)
        palmTree(0.95f, 0.565f, 0.8f, -0.09f, palm, trunk, line)
        for (g in grains) drawCircle(wet.copy(alpha = 0.6f), near(g.y, 0.6f, 1.6f) * 1.3.dp.toPx(), Offset(g.x * size.width, g.y * size.height))
        for ((x, y, kind) in shells) shell(x * size.width, y * size.height, near(y, 0.7f, 1.6f) * 6.dp.toPx(), kind, 1f - 0.4f * dark, line)
    }
}

private val PineFar = Tones(0xFFB0BC9A, 0xFFA3C4A4, 0xFF8A7355, 0xFF2C5045)
private val PineMid = Tones(0xFF87A27C, 0xFF74A57C, 0xFF6B6447, 0xFF23433A)
private val PineNear = Tones(0xFF5C7F60, 0xFF4B8560, 0xFF4A4E39, 0xFF193530)
private val Moss = Tones(0xFFA2AE68, 0xFF93B465, 0xFF7D7C48, 0xFF3B6448)
private val Fern = Tones(0xFF6E7F42, 0xFF648A48, 0xFF58592F, 0xFF24463A)

private fun CacheDrawScope.forest(w: Map<DayPhase, Float>, dark: Float, season: Season): DrawResult {
    val pine = pinePath(size.width * 0.10f)
    val line = inkLine(dark)
    val moss = ridge(size, 0.53f, 0.022f, 0.3f)
    // Sous-bois plein derrière chaque rangée : le ciel ne perce pas entre les troncs.
    val back = hillPath(size, 0.435f, 0.02f, 0.7f)
    val under = hillPath(size, 0.488f, 0.015f, 0.2f)
    val winter = season == Season.WINTER
    val ground = seasonGround(Moss.at(w), season, w)
    val snowCap = PeakSnow.at(w); val shade = SnowShade.at(w)
    val c1 = PineFar.at(w); val c2 = PineMid.at(w); val c3 = PineNear.at(w); val fern = if (winter) lerp(Fern.at(w), Snow.at(w), 0.35f) else Fern.at(w)
    val rnd = Random(31)
    val row1 = List(13) { (it + rnd.nextFloat() * 0.6f) / 12.5f to 0.8f + 0.4f * rnd.nextFloat() }
    val row2 = List(9) { (it + rnd.nextFloat() * 0.5f) / 8.5f to 1.0f + 0.5f * rnd.nextFloat() }
    // Les plus grands sapins encadrent la scène sans cacher Brumi.
    val row3 = listOf(-0.02f to 1.55f, 0.12f to 1.1f, 0.89f to 1.15f, 1.03f to 1.6f)
    val shrooms = List(13) { Triple(rnd.nextFloat(), 0.575f + 0.4f * rnd.nextFloat(), rnd.nextInt(2)) }
    val tufts = List(50) { Offset(rnd.nextFloat(), 0.565f + 0.43f * rnd.nextFloat()) }
    return onDrawBehind {
        fun pines(row: List<Pair<Float, Float>>, y: Float, c: Color) = row.forEach { (x, k) ->
            translate(x * size.width, y * size.height) {
                scale(k, k, Offset.Zero) { inkFill(pine, c, line, 2.2.dp.toPx() / k) }
                // L'hiver, la neige coiffe la cime.
                if (winter) translate(0f, -size.width * 0.29f * k) {
                    scale(k * 0.36f, k * 0.36f, Offset.Zero) { translate(0f, size.width * 0.29f) { drawPath(pine, snowCap) } }
                }
            }
        }
        pines(row1, 0.475f, c1); drawPath(back, c1)
        pines(row2, 0.515f, c2); drawPath(under, c2)
        pines(row3, 0.555f, c3)
        drawRidge(moss, ground, line, 3.dp.toPx())
        if (winter) for ((x, y, _) in shrooms) mound(x, y, shade)
        tufts.forEachIndexed { i, o -> if (!winter || i % 3 == 0) tuft(o.x * size.width, o.y * size.height, near(o.y, 0.5f, 2.2f) * 11.dp.toPx(), fern) }
        shrooms.forEachIndexed { i, (x, y, k) ->
            // Rares l'hiver et au printemps, nombreux à l'automne.
            if (season == Season.AUTUMN || season == Season.SUMMER || i % 3 == 0) mushroom(x * size.width, y * size.height, near(y, 0.6f, 1.8f) * 9.dp.toPx(), k == 0, line)
        }
    }
}

private val Peak = Tones(0xFFC0B59C, 0xFFA9C0BE, 0xFF8E7062, 0xFF2F4F50)
private val PeakSnow = Tones(0xFFFBF0DC, 0xFFFFFAF0, 0xFFEBD0AE, 0xFFA9BDB0)
private val SnowHill = Tones(0xFFE9DCC4, 0xFFDCE8DF, 0xFFC9A485, 0xFF4F7270)
private val Snow = Tones(0xFFF7ECD8, 0xFFF7F5E8, 0xFFDDBE9C, 0xFF7C9C95)
private val SnowShade = Tones(0xFFDDCDB0, 0xFFD3DED3, 0xFFBE9A7A, 0xFF62847E)
private val SnowPine = Tones(0xFF7C9882, 0xFF6E9E86, 0xFF6A6850, 0xFF20413C)

private fun CacheDrawScope.snow(w: Map<DayPhase, Float>, dark: Float): DrawResult {
    val peaks = listOf(Triple(0.18f, 0.32f, 0.34f), Triple(0.80f, 0.30f, 0.38f), Triple(0.50f, 0.37f, 0.30f)).map { (x, top, half) ->
        fun tri(k: Float) = Path().apply {
            val px = x * size.width; val py = top * size.height; val h = (0.52f - top) * size.height * k; val hw = half * size.width * k
            moveTo(px, py); lineTo(px + hw, py + h)
            if (k < 1f) { lineTo(px + hw * 0.4f, py + h * 0.78f); lineTo(px, py + h * 1.12f); lineTo(px - hw * 0.45f, py + h * 0.8f) }
            lineTo(px - hw, py + h); close()
        }
        tri(1f) to tri(0.34f)
    }
    val back = ridge(size, 0.485f, 0.035f, 0.55f)
    val front = ridge(size, 0.53f, 0.022f, 0.3f)
    val ground = Snow.at(w); val line = inkLine(dark)
    val pine = pinePath(size.width * 0.085f)
    val peak = Peak.at(w); val cap = PeakSnow.at(w); val hill = SnowHill.at(w); val tree = SnowPine.at(w); val shade = SnowShade.at(w)
    val rnd = Random(41)
    val mounds = List(14) { Triple(rnd.nextFloat(), 0.60f + 0.38f * rnd.nextFloat(), 0.7f + rnd.nextFloat()) }
    return onDrawBehind {
        for ((rock, white) in peaks) { inkFill(rock, peak, line, 2.2.dp.toPx()); inkFill(white, cap, line, 2.dp.toPx()) }
        for ((x, k) in treeSpots) translate(x * size.width, (hillY(x, 0.485f, 0.035f, 0.55f) + 0.01f) * size.height) {
            scale(k * 1.15f, k * 1.15f, Offset.Zero) { inkFill(pine, tree, line, 2.dp.toPx() / k) }
            // Un peu de neige sur la cime
            scale(k * 0.42f, k * 0.42f, Offset(0f, -size.width * 0.085f * 2.9f * k * 1.15f)) { translate(0f, -size.width * 0.085f * 0.1f) { drawPath(pine, cap) } }
        }
        drawRidge(back, hill, line, 2.4.dp.toPx())
        drawRidge(front, ground, line, 3.dp.toPx())
        for ((x, y, k) in mounds) drawOval(shade, Offset(x * size.width - 16.dp.toPx() * k, y * size.height), Size(32.dp.toPx() * k, 7.dp.toPx() * k))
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
        drawCircle(Color(0xFFF2C45E).copy(alpha = a), 2.4.dp.toPx(), c)
    }
}

private fun DrawScope.palmTree(x: Float, y: Float, k: Float, lean: Float, leaf: Color, trunk: Color, line: Color) {
    val u = size.width * 0.30f * k
    val foot = Offset(x * size.width, y * size.height)
    val top = Offset(foot.x + lean * size.width, foot.y - u * 1.15f)
    inkFill(Path().apply {
        moveTo(foot.x - u * 0.07f, foot.y); quadraticTo(foot.x, foot.y - u * 0.7f, top.x - u * 0.03f, top.y)
        lineTo(top.x + u * 0.03f, top.y); quadraticTo(foot.x + u * 0.12f, foot.y - u * 0.7f, foot.x + u * 0.07f, foot.y); close()
    }, trunk, line, 2.2.dp.toPx())
    for ((dx, dy) in listOf(-0.62f to 0.10f, -0.50f to -0.24f, 0.0f to -0.42f, 0.50f to -0.24f, 0.62f to 0.10f)) {
        val end = Offset(top.x + dx * u, top.y + dy * u)
        val bend = Offset(top.x + dx * u * 0.5f, top.y + dy * u * 0.5f - u * 0.20f)
        val under = Offset(bend.x + if (dx == 0f) u * 0.12f else 0f, bend.y + u * 0.17f)
        inkFill(Path().apply { moveTo(top.x, top.y); quadraticTo(bend.x, bend.y, end.x, end.y); quadraticTo(under.x, under.y, top.x, top.y); close() }, leaf, line, 2.2.dp.toPx())
    }
}

private fun DrawScope.shell(x: Float, y: Float, r: Float, kind: Int, alpha: Float, line: Color) {
    when (kind) {
        0 -> { // étoile de mer
            val c = Color(0xFFE0785A).copy(alpha = alpha)
            for (i in 0 until 5) drawLine(line, Offset(x, y), Offset(x + r * sin(i * 1.2566f), y - r * kotlin.math.cos(i * 1.2566f)), r * 0.55f + 3.dp.toPx(), StrokeCap.Round)
            for (i in 0 until 5) drawLine(c, Offset(x, y), Offset(x + r * sin(i * 1.2566f), y - r * kotlin.math.cos(i * 1.2566f)), r * 0.55f, StrokeCap.Round)
        }
        1 -> { // coquillage
            drawArc(lerp(line, Color(0xFFFBEBD4), alpha), 180f, 180f, true, Offset(x - r, y - r), Size(2 * r, 2 * r))
            drawArc(line, 180f, 180f, true, Offset(x - r, y - r), Size(2 * r, 2 * r), style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
            for (d in listOf(-0.5f, 0f, 0.5f)) drawLine(line, Offset(x, y), Offset(x + d * r, y - r * 0.75f), r * 0.12f)
        }
        else -> drawOval(Color(0xFF9AA398).copy(alpha = alpha), Offset(x - r * 0.8f, y - r * 0.5f), Size(r * 1.6f, r))
    }
}

/** Petit renflement de neige. */
private fun DrawScope.mound(x: Float, y: Float, color: Color) {
    val k = near(y, 0.6f, 1.6f)
    drawOval(color, Offset(x * size.width - 15.dp.toPx() * k, y * size.height), Size(30.dp.toPx() * k, 6.dp.toPx() * k))
}

/** Perce-neige : une tige courbée et sa clochette blanche. */
private fun DrawScope.snowdrop(x: Float, y: Float, h: Float, line: Color, stem: Color) {
    val tip = Offset(x + h * 0.32f, y - h * 0.82f)
    drawPath(Path().apply { moveTo(x, y); quadraticTo(x - h * 0.08f, y - h * 1.25f, tip.x, tip.y) }, lerp(stem, line, 0.35f), style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
    inkFill(Path().apply {
        moveTo(tip.x, tip.y); quadraticTo(tip.x + h * 0.26f, tip.y + h * 0.10f, tip.x + h * 0.20f, tip.y + h * 0.42f)
        quadraticTo(tip.x, tip.y + h * 0.32f, tip.x - h * 0.20f, tip.y + h * 0.42f); quadraticTo(tip.x - h * 0.26f, tip.y + h * 0.10f, tip.x, tip.y); close()
    }, Color(0xFFFFFAF0), line, 1.5.dp.toPx())
}

private fun DrawScope.mushroom(x: Float, y: Float, r: Float, red: Boolean, line: Color) {
    val stroke = Stroke(1.8.dp.toPx(), join = StrokeJoin.Round)
    val foot = Offset(x - r * 0.28f, y - r * 0.9f); val footSize = Size(r * 0.56f, r)
    drawRoundRect(Color(0xFFF7ECD2), foot, footSize, CornerRadius(r * 0.2f))
    drawRoundRect(line, foot, footSize, CornerRadius(r * 0.2f), style = stroke)
    val cap = Offset(x - r, y - r * 1.7f); val capSize = Size(r * 2f, r * 1.8f)
    drawArc(if (red) Color(0xFFD9583F) else Color(0xFFE0A63C), 180f, 180f, true, cap, capSize)
    drawArc(line, 180f, 180f, true, cap, capSize, style = stroke)
    drawCircle(Color(0xFFFFFAF0), r * 0.17f, Offset(x - r * 0.35f, y - r * 1.15f))
    drawCircle(Color(0xFFFFFAF0), r * 0.13f, Offset(x + r * 0.3f, y - r * 1.3f))
}

private fun DrawScope.aurora(night: Float, t: Float) {
    for ((i, c) in listOf(Color(0xFF8FC9A0), Color(0xFFE0B060)).withIndex()) {
        val band = Path()
        val n = 20
        fun y(x: Float) = (0.20f + 0.05f * i + 0.025f * sin((x * 1.4f + t * 3f + i * 0.4f) * 6.283f)) * size.height
        for (k in 0..n) { val x = k / n.toFloat(); if (k == 0) band.moveTo(0f, y(0f)) else band.lineTo(x * size.width, y(x)) }
        for (k in n downTo 0) { val x = k / n.toFloat(); band.lineTo(x * size.width, y(x) + size.height * (0.05f + 0.02f * sin(x * 9f))) }
        band.close()
        drawPath(band, c.copy(alpha = 0.20f * night))
    }
}

private val flySpots = Random(12).let { r -> List(16) { Triple(r.nextFloat(), 0.46f + 0.26f * r.nextFloat(), r.nextFloat()) } }
private val starSpots = Random(5).let { r -> List(34) { Triple(r.nextFloat(), r.nextFloat() * 0.42f, 0.5f + r.nextFloat()) } }

private fun DrawScope.drawStars(dark: Float) {
    if (dark < 0.05f) return
    // Petites croix tracées à la plume et quelques points.
    for ((i, s) in starSpots.withIndex()) {
        val c = Offset(s.first * size.width, s.second * size.height)
        val col = Color(0xFFE9DCB8).copy(alpha = dark * (0.45f + 0.4f * (s.third - 0.5f)))
        val d = s.third * 3.dp.toPx()
        if (i % 3 == 0) {
            drawLine(col, c - Offset(d, 0f), c + Offset(d, 0f), 1.6.dp.toPx(), StrokeCap.Round)
            drawLine(col, c - Offset(0f, d), c + Offset(0f, d), 1.6.dp.toPx(), StrokeCap.Round)
        } else drawCircle(col, s.third * 1.2f * density, c)
    }
}

private fun DrawScope.drawSun(dawn: Float, day: Float, dusk: Float, lift: Float, line: Color) {
    fun sun(k: Float, x: Float, y: Float, core: Color) {
        if (k < 0.02f) return
        val c = Offset(x * size.width, y * size.height)
        val r = size.width * 0.075f
        for (i in 0 until 12) {
            val a = i * 0.5236f + 0.2f
            val dir = Offset(sin(a), kotlin.math.cos(a))
            drawLine(line.copy(alpha = k), c + dir * (r * 1.22f), c + dir * (r * if (i % 2 == 0) 1.5f else 1.38f), 2.4.dp.toPx(), StrokeCap.Round)
        }
        drawCircle(core.copy(alpha = k), r, c)
        drawCircle(line.copy(alpha = k), r, c, style = Stroke(2.6.dp.toPx()))
    }
    sun(dawn, 0.30f, 0.40f - lift / size.height, Color(0xFFF6CC78))
    sun(day, 0.60f, 0.24f, Color(0xFFF2B945))
    sun(dusk, 0.32f, 0.41f - lift / size.height, Color(0xFFF0B25A))
}

private fun DrawScope.drawTree(x: Float, y: Float, k: Float, crown: Path, color: Color, line: Color, snow: Color? = null) {
    val w = size.width * 0.085f * k
    val px = x * size.width; val py = y * size.height
    val foot = Offset(px - w * 0.09f, py - w * 0.9f); val trunk = Size(w * 0.18f, w * 1.3f)
    drawRoundRect(color, foot, trunk, CornerRadius(w * 0.08f))
    drawRoundRect(line, foot, trunk, CornerRadius(w * 0.08f), style = Stroke(1.8.dp.toPx()))
    translate(px, py - w * 1.05f) {
        scale(k, k, Offset.Zero) {
            inkFill(crown, color, line, 2.dp.toPx() / k)
            // La neige repose sur le dessus : la même forme, tassée vers le haut.
            if (snow != null) clipPath(crown) { translate(0f, -size.width * 0.085f * 0.42f) { inkFill(crown, snow, line, 1.4.dp.toPx() / k) } }
        }
    }
}

private fun DrawScope.tuft(x: Float, y: Float, h: Float, color: Color) {
    val stroke = h * 0.22f
    for (d in listOf(-0.45f, 0f, 0.45f)) drawLine(color, Offset(x + d * h * 0.4f, y), Offset(x + d * h, y - h * (1f - 0.25f * kotlin.math.abs(d))),
        stroke, androidx.compose.ui.graphics.StrokeCap.Round)
}

private fun DrawScope.flower(x: Float, y: Float, r: Float, petal: Color, alpha: Float, line: Color) {
    val col = lerp(line, petal, alpha)
    fun petals(extra: Float, c: Color) = repeat(5) { i ->
        val a = i * 1.2566f
        drawCircle(c, r * 0.52f + extra, Offset(x + r * 0.6f * sin(a), y - r * 0.6f * kotlin.math.cos(a)))
    }
    petals(1.4.dp.toPx(), line); petals(0f, col)
    drawCircle(line, r * 0.26f, Offset(x, y))
}
