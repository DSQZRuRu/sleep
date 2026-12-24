package com.somnia.ui.components

import androidx.compose.ui.graphics.luminance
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
import com.somnia.ui.components.InkText as Text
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
            .inked(if (filled) color else color.copy(alpha = 0.16f), 10.dp, border = 1.5.dp, line = if (filled) SomniaColors.Line else color.copy(alpha = 0.7f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (filled) SomniaColors.OnAccent else color,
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

/** Anneau de score cerné à l'encre, animé à l'affichage. */
@Composable
fun GlowRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = when { progress >= 0.7f -> SomniaColors.TealFill; progress >= 0.4f -> SomniaColors.GoldFill; else -> SomniaColors.AwakeFill },
    strokeFraction: Float = 0.1f,
    durationMs: Int = 800,
    content: @Composable () -> Unit,
) {
    val p = remember { Animatable(0f) }
    LaunchedEffect(progress) { p.animateTo(progress.coerceIn(0f, 1f), tween(durationMs)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val line = 2.5.dp.toPx()
            val stroke = size.minDimension * strokeFraction
            val d = size.minDimension - stroke - line * 2
            val tl = Offset((size.width - d) / 2, (size.height - d) / 2)
            drawArc(SomniaColors.Line, 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke + line * 2))
            drawArc(SomniaColors.SurfaceHigh, 0f, 360f, false, tl, Size(d, d), style = Stroke(stroke))
            if (p.value > 0.001f) drawArc(color, -90f, 360f * p.value, false, tl, Size(d, d), style = Stroke(stroke))
        }
        content()
    }
}

/** Barre empilée des phases (léger / profond / éveillé). */
@Composable
fun StageBar(light: Int, deep: Int, awake: Int, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val total = (light + deep + awake).coerceAtLeast(1)
    Row(modifier.fillMaxWidth().height(height + 4.dp).inked(SomniaColors.SurfaceHigh, height / 2, border = 2.dp).padding(2.dp).clip(RoundedCornerShape(50))) {
        listOf(deep to SomniaColors.Deep, light to SomniaColors.Light, awake to SomniaColors.AwakeFill).forEach { (v, col) ->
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
    selectedText: Color = SomniaColors.OnAccent,
) {
    Row(
        modifier.fillMaxWidth().inked(SomniaColors.SurfaceHigh, 20.dp).padding(5.dp).selectableGroup(),
    ) {
        options.forEach { (value, label) ->
            val on = value == selected
            val bg by androidx.compose.animation.animateColorAsState(if (on) SomniaColors.fill(accent) else Color.Transparent, label = "seg")
            Box(
                // Un mot long a un peu plus de place, pour ne pas être coupé en gros caractères.
                Modifier.weight(label.length.coerceIn(7, 11).toFloat()).inked(bg, 15.dp, border = 2.dp, line = if (on) SomniaColors.Line else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onSelect(value) }.heightIn(min = 44.dp).padding(horizontal = 2.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                    color = if (!on) SomniaColors.Muted else if (bg.luminance() > 0.2f) SomniaColors.Ink else selectedText)
            }
        }
    }
}

/** Petit bouton d'action arrondi (icône + texte). */
@Composable
fun ChipButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = SomniaColors.Lavender) {
    Text(
        text,
        modifier.minimumInteractiveComponentSize().inked(if (SomniaColors.light) SomniaColors.PanelTop else SomniaColors.SurfaceHigh, 14.dp, border = 2.dp, shadow = 2.dp)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = color,
    )
}

/** Note du ressenti : 5 visages dessinés ; le choix s'agrandit et se colore. */
@Composable
fun EmojiRating(selected: Int?, onRate: (Int) -> Unit, modifier: Modifier = Modifier) {
    val names = listOf("Très mal", "Plutôt mal", "Moyen", "Bien", "Très bien")
    val colors = listOf(SomniaColors.Awake, SomniaColors.Lavender, SomniaColors.Muted, SomniaColors.Teal, SomniaColors.Gold)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        names.forEachIndexed { i, name ->
            val value = i + 1
            val on = selected == value
            val s by animateFloatAsState(if (on) 1.15f else 1f, label = "rate")
            Box(
                Modifier.size(50.dp).scale(s).inked(if (on) SomniaColors.fill(colors[i]) else SomniaColors.PanelTop, 25.dp)
                    .selectable(on, role = Role.RadioButton) { onRate(value) }
                    .semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) { FaceSketch(i, if (on) SomniaColors.Ink else SomniaColors.Moon, Modifier.size(50.dp)) }
        }
    }
}

/** Visage au trait, de très triste (0) à ravi (4). */
@Composable
private fun FaceSketch(mood: Int, ink: Color, modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val u = size.minDimension
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(u * 0.055f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        for (x in listOf(0.35f, 0.65f)) drawOval(ink, androidx.compose.ui.geometry.Offset(u * (x - 0.035f), u * 0.36f), androidx.compose.ui.geometry.Size(u * 0.07f, u * 0.10f))
        val bend = (mood - 2) * 0.09f
        drawPath(androidx.compose.ui.graphics.Path().apply {
            moveTo(u * 0.33f, u * (0.65f - bend * 0.5f)); quadraticTo(u * 0.5f, u * (0.65f + bend * 1.4f), u * 0.67f, u * (0.65f - bend * 0.5f))
        }, ink, style = stroke)
        if (mood == 0) for (d in listOf(-1f, 1f)) drawLine(ink, androidx.compose.ui.geometry.Offset(u * (0.5f + d * 0.08f), u * 0.30f),
            androidx.compose.ui.geometry.Offset(u * (0.5f + d * 0.20f), u * 0.25f), u * 0.045f, androidx.compose.ui.graphics.StrokeCap.Round)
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
                Modifier.weight(1f).aspectRatio(1f)
                    .inked(if (on) SomniaColors.fill(SomniaColors.Lavender) else SomniaColors.SurfaceHigh, 14.dp, border = 2.dp)
                    .toggleable(on, role = Role.Checkbox) { onToggle(i + 1) }
                    .semantics { contentDescription = names[i] },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) SomniaColors.Ink else SomniaColors.Muted) }
        }
    }
}
