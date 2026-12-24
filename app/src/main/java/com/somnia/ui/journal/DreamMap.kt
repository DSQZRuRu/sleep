package com.somnia.ui.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.Expedition
import com.somnia.ui.components.CreatureArt
import com.somnia.ui.components.inked
import com.somnia.ui.theme.SomniaColors

private val Ink = Color(0xFF2C2A24)
private const val W = 100f
private const val H = 62f

/** Emplacement de chaque région sur la carte, sur 100 × 62. */
private val spots = listOf(Offset(13f, 47f), Offset(33f, 36f), Offset(56f, 47f), Offset(80f, 41f), Offset(68f, 20f), Offset(30f, 18f))
private val start = Offset(3f, 57f)

/** Chemin parcouru entre 0 et 1, en suivant les régions terminées puis l'avancée dans la région en cours. */
private fun road(upTo: Float): Path {
    val pts = listOf(start) + spots
    val p = Path().apply { moveTo(pts[0].x, pts[0].y) }
    for (i in 1 until pts.size) {
        val a = pts[i - 1]; val b = pts[i]
        val prev = pts[(i - 2).coerceAtLeast(0)]; val next = pts[(i + 1).coerceAtMost(pts.size - 1)]
        p.cubicTo(a.x + (b.x - prev.x) / 6, a.y + (b.y - prev.y) / 6, b.x - (next.x - a.x) / 6, b.y - (next.y - a.y) / 6, b.x, b.y)
        if (i >= upTo) {
            if (i - upTo < 0.001f) return p
            // Dernier tronçon entamé : on coupe à la bonne proportion.
            val whole = PathMeasure().apply { setPath(p, false) }
            val before = PathMeasure().apply { setPath(road((i - 1).toFloat()), false) }.length
            return Path().also { whole.getSegment(0f, before + (whole.length - before) * (upTo - (i - 1)), it, true) }
        }
    }
    return p
}

/** Carte dessinée de l'expédition : les régions se colorent à mesure que Brumi avance. */
@Composable
fun DreamMap(regionIndex: Int, progress: Int, stage: CompanionStage, onRegion: (Int) -> Unit, modifier: Modifier = Modifier) {
    val regions = Expedition.regions
    val travelled = if (regionIndex >= regions.size) regions.size.toFloat()
        else regionIndex + (progress / regions[regionIndex].steps.toFloat()).coerceIn(0f, 1f)
    val paper = if (SomniaColors.light) Color(0xFFF6E7C1) else Color(0xFFC9B88E)
    val here = remember(travelled) {
        if (travelled <= 0f) start else PathMeasure().apply { setPath(road(travelled), false) }.let { it.getPosition(it.length) }
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().aspectRatio(W / H).inked(paper, 14.dp, border = 2.dp)
            .semantics { contentDescription = "Carte de l'expédition, ${regionIndex.coerceAtMost(regions.size)} régions explorées sur ${regions.size}" }
            .pointerInput(regionIndex) {
                detectTapGestures { t ->
                    val p = Offset(t.x / size.width * W, t.y / size.height * H)
                    spots.indices.minBy { (spots[it] - p).getDistance() }.takeIf { (spots[it] - p).getDistance() < 13f }?.let(onRegion)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.width / W
            for ((x, y) in listOf(48f to 8f, 8f to 10f, 6f to 28f, 28f to 56f, 66f to 57f)) ripple(x, y, u)
            compass(90f, 9f, u)
            for ((x, y) in listOf(52f to 30f, 56f to 32f, 20f to 26f, 88f to 56f, 45f to 58f)) tuft(x, y, u)
            val all = scaled(road(spots.size.toFloat()), u)
            drawPath(all, Ink.copy(alpha = 0.45f), style = Stroke(0.9f * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1.6f * u, 2.2f * u))))
            if (travelled > 0f) drawPath(scaled(road(travelled), u), Color(0xFFC8552B), style = Stroke(1.3f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            spots.forEachIndexed { i, s -> landmark(i, s, u, reached = i <= regionIndex, paper) }
        }
        // Au bout du voyage, Brumi se tient à côté du phare plutôt que devant.
        val spot = if (regionIndex >= regions.size) here + Offset(-10f, 3f) else here
        val brumi = maxWidth * 0.14f
        Image(painterResource(CreatureArt.forCompanion(stage, false)), null,
            Modifier.size(brumi).offset(x = maxWidth * (spot.x / W) - brumi / 2, y = maxHeight * (spot.y / H) - brumi * 0.8f))
    }
}

private fun scaled(p: Path, u: Float) = Path().apply { addPath(p); transform(androidx.compose.ui.graphics.Matrix().apply { scale(u, u) }) }

private fun DrawScope.ripple(x: Float, y: Float, u: Float) {
    val p = Path().apply { moveTo(x * u, y * u); relativeQuadraticTo(1.5f * u, -1.6f * u, 3f * u, 0f); relativeQuadraticTo(1.5f * u, 1.6f * u, 3f * u, 0f) }
    drawPath(p, Ink.copy(alpha = 0.3f), style = Stroke(0.6f * u, cap = StrokeCap.Round))
}

private fun DrawScope.compass(x: Float, y: Float, u: Float) {
    val p = Path()
    for (k in 0 until 8) {
        val a = k * 0.7854f - 1.5708f; val r = if (k % 2 == 0) 5f else 1.6f
        val px = (x + r * kotlin.math.cos(a)) * u; val py = (y + r * kotlin.math.sin(a)) * u
        if (k == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    p.close()
    drawPath(p, Color(0xFFC8552B).copy(alpha = 0.55f)); drawPath(p, Ink.copy(alpha = 0.6f), style = Stroke(0.6f * u, join = StrokeJoin.Round))
}

private fun DrawScope.tuft(x: Float, y: Float, u: Float) {
    for (d in listOf(-1.1f, 0f, 1.1f)) drawLine(Ink.copy(alpha = 0.35f), Offset(x * u, y * u), Offset((x + d) * u, (y - 2f + kotlin.math.abs(d) * 0.4f) * u), 0.6f * u, StrokeCap.Round)
}

/** Petit dessin de chaque région ; au crayon tant qu'elle n'est pas atteinte. */
private fun DrawScope.landmark(i: Int, at: Offset, u: Float, reached: Boolean, paper: Color) {
    val line = if (reached) Ink else Ink.copy(alpha = 0.4f)
    fun shape(fill: Color, build: Path.() -> Unit) {
        val p = scaled(Path().apply(build).apply { translate(at) }, u)
        drawPath(p, if (reached) fill else paper)
        drawPath(p, line, style = Stroke(0.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    fun Path.oval(cx: Float, cy: Float, rx: Float, ry: Float) = addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry))
    fun tree(x: Float, y: Float, k: Float, c: Color) {
        shape(Color(0xFF8A5B3A)) { moveTo(x - 0.6f * k, y); lineTo(x - 0.5f * k, y - 4 * k); lineTo(x + 0.5f * k, y - 4 * k); lineTo(x + 0.6f * k, y); close() }
        shape(c) { oval(x, y - 5.6f * k, 3.4f * k, 3.1f * k) }
    }
    fun isle(x: Float, y: Float, k: Float) {
        shape(Color(0xFF9B7458)) { moveTo(x - 4.5f * k, y); quadraticTo(x - 1 * k, y + 6 * k, x, y + 5.5f * k); quadraticTo(x + 2 * k, y + 5 * k, x + 4.5f * k, y); close() }
        shape(Color(0xFFB79AD0)) { moveTo(x - 5 * k, y); quadraticTo(x, y - 4 * k, x + 5 * k, y); quadraticTo(x, y + 1.8f * k, x - 5 * k, y); close() }
    }
    when (i) {
        0 -> {
            shape(Color(0xFF9CC46A)) { moveTo(-9f, -2f); quadraticTo(-4f, -9f, 1f, -4.5f); quadraticTo(6f, -9f, 10f, -2f); quadraticTo(0f, 1f, -9f, -2f); close() }
            // Trois fleurs sur tige, de hauteurs différentes.
            for ((x, h, c) in listOf(Triple(-5f, 5f, Color(0xFFE9806E)), Triple(1f, 7.5f, Color(0xFFFFF6DE)), Triple(6f, 4.5f, Color(0xFFB79AD0)))) {
                val foot = if (x == 1f) -4f else -5.5f
                shape(line) { moveTo(x, foot); lineTo(x + 0.3f, foot - h); close() }
                for (k in 0 until 5) { val a = k * 1.2566f - 1.57f; shape(c) { oval(x + 0.3f + 1.35f * kotlin.math.cos(a), foot - h + 1.35f * kotlin.math.sin(a), 0.95f, 0.95f) } }
                shape(Color(0xFFEDB23F)) { oval(x + 0.3f, foot - h, 0.75f, 0.75f) }
            }
        }
        1 -> { tree(-5f, -2f, 0.9f, Color(0xFF6C9A62)); tree(5f, -2.5f, 0.9f, Color(0xFF7FB05F)); tree(0f, -1f, 1.25f, Color(0xFF5E8B57)) }
        2 -> {
            shape(Color(0xFF4F86A8)) {
                moveTo(-10f, 0f); quadraticTo(-9f, -7f, -4f, -7f); quadraticTo(-1f, -7f, -2f, -4f); quadraticTo(1f, -9f, 5f, -7f); quadraticTo(8f, -5.5f, 5.5f, -3.5f)
                quadraticTo(9f, -4f, 10f, 0f); quadraticTo(0f, 3f, -10f, 0f); close()
            }
        }
        3 -> {
            shape(Color(0xFFEDB23F)) { moveTo(0.5f, -4f); lineTo(-3f, 1.5f); lineTo(0f, 1f); lineTo(-1.5f, 5.5f); lineTo(4f, -0.5f); lineTo(1f, 0f); lineTo(3f, -4f); close() }
            shape(Color(0xFF9FB0B2)) {
                moveTo(-8f, -4f); quadraticTo(-10f, -9f, -5f, -9.5f); quadraticTo(-2f, -14f, 2f, -10.5f); quadraticTo(8f, -12f, 8f, -7.5f); quadraticTo(10f, -4f, 6f, -4f); close()
            }
        }
        4 -> { isle(5f, -8f, 0.75f); isle(-4f, -4f, 1f) }
        else -> {
            shape(Color(0xFF8E8672)) { moveTo(-7f, 0f); quadraticTo(-3f, -4f, 0f, -3f); quadraticTo(5f, -4f, 7f, 0f); quadraticTo(0f, 2f, -7f, 0f); close() }
            shape(Color(0xFFFFF6DE)) { moveTo(-2.4f, -2.5f); lineTo(-1.5f, -10f); lineTo(1.5f, -10f); lineTo(2.4f, -2.5f); close() }
            shape(Color(0xFFC8552B)) { moveTo(-2f, -5f); lineTo(-1.75f, -7.2f); lineTo(1.75f, -7.2f); lineTo(2f, -5f); close() }
            shape(Color(0xFFF2C64F)) { moveTo(-1.3f, -12f); lineTo(1.3f, -12f); lineTo(1.3f, -10f); lineTo(-1.3f, -10f); close() }
            shape(Color(0xFFC8552B)) { moveTo(-2f, -12f); lineTo(0f, -13.6f); lineTo(2f, -12f); close() }
        }
    }
}
