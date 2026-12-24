package com.somnia.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.game.SleepPose
import com.somnia.ui.components.InkText as Text
import com.somnia.ui.theme.SomniaColors

private val Ink = Color(0xFF2C2A24)
private val Pillow = Color(0xFFF7F0DC)
private val Blanket = Color(0xFFD98A5B)
private val BlanketFold = Color(0xFFF1C9A0)
private val Cushion = Color(0xFF8FB9A0)

/** Page d'album : la créature dessinée dans sa façon de dormir. [count] = 0 : pose encore inconnue. */
@Composable
fun SketchCard(creature: DreamCreature, pose: SleepPose, count: Int, modifier: Modifier = Modifier, title: String? = null) {
    val known = count > 0
    val paper = when { !known -> SomniaColors.SurfaceHigh; SomniaColors.light -> Color(0xFFFFFAF0); else -> Color(0xFFCBC2A8) }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .inked(paper, 12.dp, border = 2.dp, shadow = if (known) 2.dp else 0.dp, line = if (known) SomniaColors.Line else SomniaColors.Disabled)
                .semantics { contentDescription = if (known) "${creature.name}, ${pose.label}" else "Croquis à découvrir" },
            contentAlignment = Alignment.Center,
        ) {
            SleepingCreature(creature, pose, Modifier.fillMaxSize().padding(8.dp).alpha(if (known) 1f else 0.7f), silhouette = !known)
            if (count > 1) Text("×$count", Modifier.align(Alignment.TopStart).padding(horizontal = 8.dp, vertical = 5.dp),
                style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B6350))
        }
        title?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1) }
        Text(if (known) pose.label else "???", Modifier.padding(top = if (title == null) 4.dp else 0.dp), style = MaterialTheme.typography.labelSmall,
            color = SomniaColors.Muted, textAlign = TextAlign.Center)
    }
}

/** Le dessin seul, sur 100 unités de côté. */
@Composable
fun SleepingCreature(creature: DreamCreature, pose: SleepPose, modifier: Modifier = Modifier, silhouette: Boolean = false) {
    val art = CreatureArt.asleep(creature.id) ?: CreatureArt.forCreature(creature.id) ?: return
    val tint = if (silhouette) ColorFilter.tint(SomniaColors.Disabled, BlendMode.SrcIn) else null
    Box(
        modifier.drawBehind { if (!silhouette) drawBedding(pose) }
            .drawWithContent { drawContent(); if (!silhouette) drawCover(pose) },
    ) {
        Image(painterResource(art), null, Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin.Center
            val s = size.minDimension
            when (pose) {
                SleepPose.NODDING -> { scaleX = 0.84f; scaleY = 0.84f; rotationZ = 13f; translationY = -s * 0.02f }
                SleepPose.SPRAWLED -> { scaleX = 0.82f; scaleY = 0.82f; rotationZ = -82f; translationY = s * 0.04f }
                SleepPose.TUCKED -> { scaleX = 0.8f; scaleY = 0.8f; translationY = -s * 0.03f }
                SleepPose.UPSIDE -> { scaleX = 0.8f; scaleY = 0.8f; rotationZ = 172f; translationY = s * 0.13f }
            }
        }, colorFilter = tint)
    }
}

private fun DrawScope.shape(fill: Color, build: Path.(Float) -> Unit) {
    val u = size.minDimension / 100f
    val p = Path().apply { build(u) }
    drawPath(p, fill)
    drawPath(p, Ink, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.line(width: Float, color: Color = Ink, build: Path.(Float) -> Unit) {
    val u = size.minDimension / 100f
    drawPath(Path().apply { build(u) }, color, style = Stroke(width * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun Path.oval(u: Float, l: Float, t: Float, r: Float, b: Float) = addOval(Rect(l * u, t * u, r * u, b * u))

/** Un petit « z » à main levée. */
private fun DrawScope.zed(x: Float, y: Float, s: Float) = line(2.2f) { u ->
    moveTo(x * u, y * u); lineTo((x + s) * u, (y - s * 0.1f) * u); lineTo((x + s * 0.1f) * u, (y + s) * u); lineTo((x + s * 1.1f) * u, (y + s * 0.92f) * u)
}

private fun DrawScope.drawBedding(pose: SleepPose) {
    val u = size.minDimension / 100f
    if (pose != SleepPose.TUCKED) drawOval(Ink.copy(alpha = 0.14f), Offset(14 * u, 87 * u), Size(72 * u, 9 * u))
    when (pose) {
        SleepPose.NODDING -> shape(Cushion) { oval(it, 20f, 78f, 80f, 93f) }
        SleepPose.SPRAWLED -> shape(Color(0xFFE3B95C)) { oval(it, 6f, 76f, 94f, 94f) }
        SleepPose.TUCKED -> shape(Pillow) { v ->
            moveTo(12 * v, 30 * v)
            quadraticTo(50 * v, 16 * v, 88 * v, 30 * v); quadraticTo(96 * v, 50 * v, 88 * v, 70 * v)
            quadraticTo(50 * v, 78 * v, 12 * v, 70 * v); quadraticTo(4 * v, 50 * v, 12 * v, 30 * v); close()
        }
        SleepPose.UPSIDE -> shape(Pillow) { v ->
            moveTo(22 * v, 80 * v); quadraticTo(50 * v, 74 * v, 78 * v, 80 * v)
            quadraticTo(86 * v, 87 * v, 78 * v, 94 * v); quadraticTo(50 * v, 98 * v, 22 * v, 94 * v); quadraticTo(14 * v, 87 * v, 22 * v, 80 * v); close()
        }
    }
}

private fun DrawScope.drawCover(pose: SleepPose) {
    if (pose == SleepPose.TUCKED) {
        shape(Blanket) { v ->
            moveTo(5 * v, 66 * v); quadraticTo(50 * v, 58 * v, 95 * v, 66 * v)
            lineTo(97 * v, 97 * v); quadraticTo(50 * v, 101 * v, 3 * v, 97 * v); close()
        }
        shape(BlanketFold) { v ->
            moveTo(3 * v, 64 * v); quadraticTo(50 * v, 55 * v, 97 * v, 64 * v)
            quadraticTo(99 * v, 69 * v, 96 * v, 74 * v); quadraticTo(50 * v, 65 * v, 4 * v, 74 * v); quadraticTo(1 * v, 69 * v, 3 * v, 64 * v); close()
        }
        for ((x, y) in listOf(22f to 86f, 50f to 82f, 78f to 86f)) line(2f, Color(0xFFF7E3C4)) { v ->
            moveTo((x - 4) * v, y * v); lineTo((x + 4) * v, y * v); moveTo(x * v, (y - 4) * v); lineTo(x * v, (y + 4) * v)
        }
    }
    zed(80f, 14f, 8f)
    zed(72f, 5f, 5f)
}
