package com.somnia.ui.components

import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.runtime.remember
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.layout.fillMaxSize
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
    val b = -minOf(bulge, r.height * 0.02f) // bords légèrement bombés vers l'extérieur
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

private val icons: Map<String, Int> = mapOf(
    "☾" to R.drawable.ic_ink_moon, "🌙" to R.drawable.ic_ink_moon, "☀" to R.drawable.ic_ink_sun, "🌤" to R.drawable.ic_ink_sun,
    "🔥" to R.drawable.ic_ink_flame, "📅" to R.drawable.ic_ink_calendar, "🗓" to R.drawable.ic_ink_calendar,
    "✦" to R.drawable.ic_ink_dust, "✧" to R.drawable.ic_ink_dust, "✨" to R.drawable.ic_ink_dust,
    "📜" to R.drawable.ic_ink_scroll, "💌" to R.drawable.ic_ink_mail, "🏞" to R.drawable.ic_ink_hill, "👁" to R.drawable.ic_ink_eye,
    "🎡" to R.drawable.ic_ink_wheel, "💤" to R.drawable.ic_ink_zzz, "😴" to R.drawable.ic_ink_zzz,
    "⏰" to R.drawable.ic_ink_alarm, "⏱" to R.drawable.ic_ink_alarm, "🔕" to R.drawable.ic_ink_bell_off,
    "🙂" to R.drawable.ic_ink_face, "😊" to R.drawable.ic_ink_face, "😄" to R.drawable.ic_ink_face,
    "😣" to R.drawable.ic_ink_sad, "😫" to R.drawable.ic_ink_sad, "😕" to R.drawable.ic_ink_sad,
    "☕" to R.drawable.ic_ink_cup, "📱" to R.drawable.ic_ink_phone, "🛏" to R.drawable.ic_ink_bed, "🎁" to R.drawable.ic_ink_gift,
    "🫖" to R.drawable.ic_ink_teapot, "🧭" to R.drawable.ic_ink_compass, "⏳" to R.drawable.ic_ink_hourglass, "❄" to R.drawable.ic_ink_snow, "🛡" to R.drawable.ic_ink_shield,
    "🦉" to R.drawable.ic_ink_owl, "🎯" to R.drawable.ic_ink_target, "🏷" to R.drawable.ic_ink_tag, "⚠" to R.drawable.ic_ink_warn,
    "🔒" to R.drawable.ic_ink_lock, "🌧" to R.drawable.ic_ink_rain, "🔁" to R.drawable.ic_ink_repeat, "🏃" to R.drawable.ic_ink_run,
    "📝" to R.drawable.ic_ink_note, "📖" to R.drawable.ic_ink_read, "📈" to R.drawable.ic_ink_up, "📉" to R.drawable.ic_ink_down,
    "🌱" to R.drawable.ic_ink_sprout, "🏆" to R.drawable.ic_ink_trophy, "🛁" to R.drawable.ic_ink_bath, "🧪" to R.drawable.ic_ink_flask,
    "💜" to R.drawable.ic_ink_heart, "♥" to R.drawable.ic_ink_heart, "♡" to R.drawable.ic_ink_heart, "💡" to R.drawable.ic_ink_bulb,
    "🌫" to R.drawable.ic_ink_fog, "🌊" to R.drawable.ic_ink_wave, "🟤" to R.drawable.ic_ink_sound, "👑" to R.drawable.ic_ink_crown,
    "🌬" to R.drawable.ic_ink_wind, "🔋" to R.drawable.ic_ink_battery, "🍷" to R.drawable.ic_ink_wine, "🍽" to R.drawable.ic_ink_meal,
    "🧳" to R.drawable.ic_ink_bag, "🕯" to R.drawable.ic_ink_candle, "⭐" to R.drawable.ic_ink_star, "⚑" to R.drawable.ic_ink_flag, "🐾" to R.drawable.ic_ink_paw, "⏪" to R.drawable.ic_ink_rewind,
    "◯" to R.drawable.ic_ink_full_moon, "✓" to R.drawable.ic_ink_check,
    // Souvenirs de voyage
    "🪶" to R.drawable.ic_ink_feather, "🌼" to R.drawable.ic_ink_flower, "🌰" to R.drawable.ic_ink_acorn, "🍃" to R.drawable.ic_ink_leaf,
    "🍄" to R.drawable.ic_ink_mushroom, "🐚" to R.drawable.ic_ink_shell, "🍾" to R.drawable.ic_ink_bottle, "🎵" to R.drawable.ic_ink_music,
    "⚡" to R.drawable.ic_ink_bolt, "☂" to R.drawable.ic_ink_umbrella, "☁" to R.drawable.ic_ink_cloud, "🗝" to R.drawable.ic_ink_key,
    "🎈" to R.drawable.ic_ink_balloon, "🔘" to R.drawable.ic_ink_button, "🏮" to R.drawable.ic_ink_lantern, "🔔" to R.drawable.ic_ink_bell,
    // Badges
    "🥚" to R.drawable.ic_ink_egg, "✯" to R.drawable.ic_ink_constellation, "⛯" to R.drawable.ic_ink_lighthouse,
)

/** Icône dessinée correspondant à un symbole, s'il y en a une. */
@DrawableRes
fun inkIcon(symbol: String): Int? = icons[symbol.removeSuffix("\uFE0F")]

/** Symbole dessiné à l'encre ; texte simple s'il n'a pas encore son dessin. */
@Composable
fun InkSymbol(symbol: String, color: Color, size: Dp, modifier: Modifier = Modifier) {
    val res = inkIcon(symbol)
    if (res != null) Icon(painterResource(res), null, modifier.size(size), tint = color)
    else Text(symbol, modifier, color = color, style = MaterialTheme.typography.titleMedium)
}

/** Découpe un texte en morceaux : icône connue (non nul) ou texte ordinaire. */
internal fun splitSymbols(text: String): List<Pair<String, Int?>> {
    val out = mutableListOf<Pair<String, Int?>>()
    var plain = 0
    var i = 0
    while (i < text.length) {
        val n = Character.charCount(text.codePointAt(i))
        val res = if (text[i].code < 0x2300) null else icons[text.substring(i, i + n)]
        if (res != null) {
            if (plain < i) out += text.substring(plain, i) to null
            var end = i + n
            if (end < text.length && text[end] == '\uFE0F') end++
            out += text.substring(i, end) to res
            plain = end; i = end
        } else i += n
    }
    if (plain < text.length) out += text.substring(plain) to null
    return out
}

/**
 * Texte de l'app : les symboles et émojis connus y sont remplacés par nos icônes à l'encre,
 * de la couleur et de la taille du texte. Importé sous le nom `Text` dans les écrans.
 */
@Composable
fun InkText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = LocalTextStyle.current,
) {
    @Suppress("NAME_SHADOWING") val text = remember(text) { com.somnia.domain.Typo.glue(text) }
    val parts = remember(text) { if (text.any { it.code >= 0x2300 }) splitSymbols(text) else emptyList() }
    if (parts.none { it.second != null }) {
        Text(text, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
            overflow, softWrap, maxLines, minLines, null, style)
        return
    }
    val tint = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
    val annotated = remember(parts) {
        buildAnnotatedString { for ((s, res) in parts) if (res == null) append(s) else appendInlineContent("$res", s) }
    }
    val inline = remember(parts, tint) {
        parts.mapNotNull { it.second }.distinct().associate { res ->
            "$res" to InlineTextContent(Placeholder(1.15.em, 1.15.em, PlaceholderVerticalAlign.TextCenter)) {
                Icon(painterResource(res), null, Modifier.fillMaxSize(), tint = tint)
            }
        }
    }
    Text(annotated, modifier, color, fontSize, fontStyle, fontWeight, fontFamily, letterSpacing, textDecoration, textAlign, lineHeight,
        overflow, softWrap, maxLines, minLines, inline, {}, style)
}
