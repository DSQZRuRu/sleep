package com.somnia.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.ui.theme.SomniaColors
import kotlin.math.cos
import kotlin.math.sin

/** Appui « vivant » : l'élément se tasse légèrement sous le doigt. */
fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    this.scale(s).clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

/** Apparition en fondu et glissé, décalée selon [index] pour un effet de cascade. */
fun Modifier.appear(index: Int = 0): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(40L * index.coerceAtMost(8))
        a.animateTo(1f, tween(380))
    }
    this.graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * 14f * density
    }
}

/** Pastille compacte (statut, étiquette). */
@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    Text(
        text,
        modifier
            .background(if (filled) color else color.copy(alpha = 0.14f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = if (filled) 0f else 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (filled) SomniaColors.Night else color,
        maxLines = 1,
    )
}

/** Titre de section avec action facultative (« Tout voir › »). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(action, style = MaterialTheme.typography.labelLarge, color = SomniaColors.Lavender,
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp))
        }
    }
}

/** Écran étroit pour la taille de texte choisie : les rangées passent sur plusieurs lignes. */
@Composable
fun isCompact(): Boolean =
    androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350 * androidx.compose.ui.platform.LocalDensity.current.fontScale

/** Tuile d'action compacte : icône dans un médaillon coloré, titre et sous-titre. */
@Composable
fun ActionTile(
    icon: String,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .pressable(onClick = onClick)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color(0xE6141A36))), shape)
            .border(1.dp, Brush.verticalGradient(listOf(accent.copy(alpha = 0.5f), accent.copy(alpha = 0.05f))), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).background(Brush.radialGradient(listOf(accent.copy(alpha = 0.45f), accent.copy(alpha = 0.12f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(icon, style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.weight(1f))
            badge?.let { Pill(it, accent) }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Cadran de la nuit sur 24 h : l'arc du coucher au réveil, la position de « maintenant »,
 * un soleil au réveil et une lune au coucher. Minuit en haut.
 */
@Composable
fun NightDial(
    bedMin: Int,
    wakeMin: Int,
    nowMin: Int,
    modifier: Modifier = Modifier,
    alarmOn: Boolean = true,
    center: @Composable () -> Unit,
) {
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(bedMin, wakeMin) { sweep.snapTo(0f); sweep.animateTo(1f, tween(900)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * 0.085f
            val d = size.minDimension - stroke * 2.2f
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            val c = Offset(size.width / 2, size.height / 2)
            val r = d / 2
            fun angle(min: Int) = min / 1440f * 360f - 90f
            // Graduations des heures
            for (h in 0 until 24) {
                val a = Math.toRadians(angle(h * 60).toDouble())
                val major = h % 6 == 0
                val r1 = r - stroke * (if (major) 1.25f else 0.95f)
                val r2 = r - stroke * 0.7f
                drawLine(
                    Color.White.copy(alpha = if (major) 0.45f else 0.16f),
                    Offset(c.x + r1 * cos(a).toFloat(), c.y + r1 * sin(a).toFloat()),
                    Offset(c.x + r2 * cos(a).toFloat(), c.y + r2 * sin(a).toFloat()),
                    strokeWidth = if (major) 3f else 2f, cap = StrokeCap.Round,
                )
            }
            // Piste
            drawArc(Color(0x26FFFFFF), 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            // Arc de la nuit
            val len = ((wakeMin - bedMin + 1440) % 1440).let { if (it == 0) 1440 else it }
            val sweepDeg = len / 1440f * 360f * sweep.value
            rotate(angle(bedMin), c) {
                drawArc(
                    Brush.sweepGradient(
                        0f to SomniaColors.Deep, (len / 1440f) * 0.55f to SomniaColors.Lavender, (len / 1440f) to SomniaColors.Teal,
                        1f to SomniaColors.Deep, center = c,
                    ),
                    0f, sweepDeg, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
            // Repères : lune au coucher, soleil au réveil
            fun at(min: Int): Offset {
                val a = Math.toRadians(angle(min).toDouble())
                return Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
            }
            drawCircle(SomniaColors.Night, stroke * 0.62f, at(bedMin))
            drawCircle(SomniaColors.Lavender, stroke * 0.42f, at(bedMin))
            drawCircle(SomniaColors.Night, stroke * 0.3f, at(bedMin) + Offset(stroke * 0.18f, -stroke * 0.12f))
            drawCircle(SomniaColors.Night, stroke * 0.62f, at(wakeMin))
            drawCircle(if (alarmOn) SomniaColors.Gold else SomniaColors.Muted, stroke * 0.42f, at(wakeMin))
            // Maintenant
            val n = at(nowMin)
            drawCircle(Color.White.copy(alpha = 0.18f), stroke * 0.75f, n)
            drawCircle(Color.White, stroke * 0.28f, n)
        }
        center()
    }
}

/** Anneau de score dégradé, animé à l'affichage. */
@Composable
fun GlowRing(
    progress: Float,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(SomniaColors.Deep, SomniaColors.Lavender, SomniaColors.Teal),
    strokeFraction: Float = 0.1f,
    durationMs: Int = 800,
    content: @Composable () -> Unit,
) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(progress) { p.animateTo(progress.coerceIn(0f, 1f), tween(durationMs)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = size.minDimension * strokeFraction
            val d = size.minDimension - stroke
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(Color(0x22FFFFFF), 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            rotate(-90f) {
                drawArc(Brush.sweepGradient(colors + colors.first()), 0f, 360f * p.value, false, tl, Size(d, d),
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Barre empilée des phases (léger / profond / éveillé). */
@Composable
fun StageBar(light: Int, deep: Int, awake: Int, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val total = (light + deep + awake).coerceAtLeast(1)
    Row(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50))) {
        listOf(deep to SomniaColors.Deep, light to SomniaColors.Light, awake to SomniaColors.Awake).forEach { (v, col) ->
            if (v > 0) Box(Modifier.weight(v / total.toFloat()).height(height).background(col))
        }
    }
}

/** Valeur mise en avant avec son libellé, centrée. */
@Composable
fun BigStat(value: String, label: String, modifier: Modifier = Modifier, color: Color = SomniaColors.Moon) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** En-tête d'écran : grand titre, sous-titre et action à droite. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Box(Modifier.size(width = 36.dp, height = 3.dp)
                .background(Brush.horizontalGradient(listOf(SomniaColors.Gold, SomniaColors.Lavender.copy(alpha = 0f))), RoundedCornerShape(50)))
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, modifier = Modifier.padding(top = 4.dp)) }
        }
        trailing?.invoke()
    }
}

/** Sélecteur segmenté en pilule (périodes, filtres). */
@Composable
fun <T> SegmentedPills(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = SomniaColors.Lavender,
    selectedText: Color = SomniaColors.Night,
) {
    Row(
        modifier.fillMaxWidth().background(Color(0x33000000), RoundedCornerShape(50))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(50)).padding(4.dp).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) accent else Color.Transparent, label = "seg")
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50)).background(bg)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }.heightIn(min = 44.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    color = if (on) selectedText else SomniaColors.Muted)
            }
        }
    }
}

/** Petit bouton d'action arrondi (icône + texte). */
@Composable
fun ChipButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = SomniaColors.Lavender) {
    Text(
        text,
        modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = color,
    )
}

/** Note du ressenti en 5 émojis ronds ; le choix s'agrandit et s'illumine. */
@Composable
fun EmojiRating(selected: Int?, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    val faces = listOf("😫", "😕", "😐", "🙂", "😄")
    val names = listOf("Très mal", "Plutôt mal", "Moyen", "Bien", "Très bien")
    val colors = listOf(SomniaColors.Awake, Color(0xFFF2C07B), SomniaColors.Muted, SomniaColors.Teal, SomniaColors.Gold)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        faces.forEachIndexed { i, emoji ->
            val value = i + 1
            val on = selected == value
            val s by animateFloatAsState(if (on) 1.15f else 1f, label = "rate")
            Box(
                Modifier.size(50.dp).scale(s).clip(CircleShape)
                    .background(if (on) colors[i].copy(alpha = 0.3f) else Color(0x22FFFFFF))
                    .border(if (on) 2.dp else 1.dp, if (on) colors[i] else Color(0x33FFFFFF), CircleShape)
                    .selectable(on, role = Role.RadioButton) { onRate(value) }
                    .semantics { contentDescription = names[i] },
                contentAlignment = Alignment.Center,
            ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
        }
    }
}

/** Jours de la semaine (1 = lundi … 7 = dimanche) en pastilles rondes, toujours sur une ligne. */
@Composable
fun DayPicker(selected: Set<Int>, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        val names = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")
        listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { i, label ->
            val on = (i + 1) in selected
            Box(
                Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                    .background(if (on) SomniaColors.Lavender else Color(0x22FFFFFF))
                    .border(1.dp, if (on) SomniaColors.Lavender else Color(0x33FFFFFF), CircleShape)
                    .toggleable(on, role = Role.Checkbox) { onToggle(i + 1) }
                    .semantics { contentDescription = names[i] },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) SomniaColors.Night else SomniaColors.Muted) }
        }
    }
}
