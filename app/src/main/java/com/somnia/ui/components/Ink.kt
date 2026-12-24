package com.somnia.ui.components

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.somnia.R
import com.somnia.ui.theme.SomniaColors
import kotlin.random.Random

/**
 * Style « carnet dessiné » : cadres tracés à la main (coins inégaux, bords un peu bombés),
 * trait d'encre, ombre portée nette et grain de papier.
 */

private val cornerWobble = floatArrayOf(0.80f, 0.95f, 0.98f, 0.74f, 0.74f, 1.00f, 1.00f, 0.82f)

/** Rectangle tracé à main levée. [bulge] : courbure des bords, en pixels. */
internal fun inkPath(r: Rect, radius: Float, bulge: Float): Path = Path().apply {
    val m = minOf(radius, r.width / 2, r.height / 2).coerceAtLeast(0f)
    fun c(i: Int) = m * cornerWobble[i]
    val k = 0.45f // 1 - 0,55 : arrondi proche du cercle
    val b = minOf(bulge, r.height * 0.03f)
    moveTo(r.left + c(0), r.top)
    quadraticTo(r.center.x, r.top + b, r.right - c(2), r.top)
    cubicTo(r.right - c(2) * k, r.top, r.right, r.top + c(3) * k, r.right, r.top + c(3))
    quadraticTo(r.right - b, r.center.y, r.right, r.bottom - c(5))
    cubicTo(r.right, r.bottom - c(5) * k, r.right - c(4) * k, r.bottom, r.right - c(4), r.bottom)
    quadraticTo(r.center.x, r.bottom - b, r.left + c(6), r.bottom)
    cubicTo(r.left + c(6) * k, r.bottom, r.left, r.bottom - c(7) * k, r.left, r.bottom - c(7))
    quadraticTo(r.left + b, r.center.y, r.left, r.top + c(1))
    cubicTo(r.left, r.top + c(1) * k, r.left + c(0) * k, r.top, r.left + c(0), r.top)
    close()
}

/** Forme « à la main » pour découper ou remplir. */
data class InkShape(val radius: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        with(density) { Outline.Generic(inkPath(Rect(0f, 0f, size.width, size.height), radius.toPx(), 1.5.dp.toPx())) }
}

/** Fond plein cerné d'un trait d'encre, avec une ombre nette décalée si [shadow] > 0. */
fun Modifier.inked(
    fill: Color,
    radius: Dp = 24.dp,
    border: Dp = 2.5.dp,
    shadow: Dp = 0.dp,
    line: Color = SomniaColors.Line,
): Modifier = drawWithCache {
    val b = border.toPx()
    val path = inkPath(Rect(b / 2, b / 2, size.width - b / 2, size.height - b / 2), radius.toPx(), 1.5.dp.toPx())
    val stroke = Stroke(b, join = StrokeJoin.Round)
    val s = shadow.toPx()
    onDrawBehind {
        if (s > 0f) translate(s * 0.55f, s) { drawPath(path, line); drawPath(path, line, style = stroke) }
        drawPath(path, fill)
        if (b > 0f) drawPath(path, line, style = stroke)
    }
}

private val grain by lazy {
    val n = 160
    val rnd = Random(3)
    val px = IntArray(n * n) {
        val a = rnd.nextInt(26)
        if (rnd.nextInt(3) == 0) (a / 2 shl 24) or 0xFFF6E0 else (a / 2 shl 24)
    }
    ShaderBrush(ImageShader(Bitmap.createBitmap(px, n, n, Bitmap.Config.ARGB_8888).asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

/** Grain de papier très léger par-dessus tout l'écran. */
fun Modifier.paperGrain(): Modifier = drawWithCache { onDrawWithContent { drawContent(); drawRect(grain) } }

/** Icône dessinée correspondant à un symbole, s'il y en a une. */
@DrawableRes
fun inkIcon(symbol: String): Int? = when (symbol.removeSuffix("\uFE0F")) {
    "☾", "🌙" -> R.drawable.ic_ink_moon
    "☀" -> R.drawable.ic_ink_sun
    "🔥" -> R.drawable.ic_ink_flame
    "📅", "🗓" -> R.drawable.ic_ink_calendar
    "✦", "✧", "✨" -> R.drawable.ic_ink_dust
    "📜" -> R.drawable.ic_ink_scroll
    "💌" -> R.drawable.ic_ink_mail
    "🏞" -> R.drawable.ic_ink_hill
    "👁" -> R.drawable.ic_ink_eye
    "🎡" -> R.drawable.ic_ink_wheel
    "🙂" -> R.drawable.ic_ink_face
    "💤" -> R.drawable.ic_ink_zzz
    "⏰" -> R.drawable.ic_ink_alarm
    "🔕" -> R.drawable.ic_ink_bell_off
    else -> null
}

/** Symbole dessiné à l'encre ; texte simple s'il n'a pas encore son dessin. */
@Composable
fun InkSymbol(symbol: String, color: Color, size: Dp, modifier: Modifier = Modifier) {
    val res = inkIcon(symbol)
    if (res != null) Icon(painterResource(res), null, modifier.size(size), tint = color)
    else Text(symbol, modifier, color = color, style = MaterialTheme.typography.titleMedium)
}
