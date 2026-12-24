package com.somnia.ui.game

import androidx.compose.foundation.layout.fillMaxHeight
import com.somnia.ui.components.inked
import com.somnia.ui.components.InkSymbol
import com.somnia.ui.components.InkShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.somnia.ui.theme.SomniaColors

/** Gros bouton dessiné : aplat cerné d'encre sur une ombre nette, qui s'enfonce à l'appui. */
@Composable
fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = SomniaColors.Lavender,
    textColor: Color = Color.Unspecified,
    enabled: Boolean = true,
    height: Dp = 56.dp,
    leading: String? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val depth = 6.dp
    // Le bouton grandit avec la taille de texte du téléphone, pour ne jamais couper son libellé.
    val h = height * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    val press by animateDpAsState(if (pressed && enabled) depth - 1.dp else 0.dp, spring(stiffness = 2000f), label = "press")
    val face = if (enabled) SomniaColors.fill(color) else SomniaColors.Disabled
    val ink = if (textColor != Color.Unspecified) textColor else if (face.luminance() > 0.2f) SomniaColors.Ink else Color.White
    Box(
        modifier.height(h + depth).alpha(if (enabled) 1f else 0.7f)
            .clickable(interaction, indication = null, enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            }),
    ) {
        Box(Modifier.fillMaxWidth().padding(start = 3.dp).height(h).offset(y = depth).inked(SomniaColors.Line, h * 0.42f))
        Box(
            Modifier.fillMaxWidth().padding(end = 3.dp).height(h).offset(x = press / 2, y = press).inked(face, h * 0.42f, border = 3.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                leading?.let { InkSymbol(it, ink, 22.dp); Spacer(Modifier.width(8.dp)) }
                Text(text, color = if (enabled) ink else SomniaColors.Muted, style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center)
            }
        }
    }
}

/** Pastille de ressource (poussière, série…). */
@Composable
fun ResourceChip(symbol: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.inked(SomniaColors.PanelTop, 14.dp, border = 2.dp)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InkSymbol(symbol, color, 16.dp)
        Spacer(Modifier.width(5.dp))
        Text(value, color = SomniaColors.Moon, style = MaterialTheme.typography.labelLarge)
    }
}

/** Barre de progression épaisse, cernée à l'encre. */
@Composable
fun GameGauge(progress: Float, modifier: Modifier = Modifier, color: Color = SomniaColors.Gold, height: Dp = 12.dp) {
    val shape = InkShape(height / 2)
    Box(modifier.fillMaxWidth().height(height).inked(SomniaColors.SurfaceHigh, height / 2, border = 2.dp).padding(2.dp).clip(shape)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(SomniaColors.fill(color)))
    }
}

/** Médaillon de niveau. */
@Composable
fun LevelBadge(level: Int, modifier: Modifier = Modifier, size: Dp = 30.dp) {
    Box(
        modifier.size(size).inked(SomniaColors.GoldBright, size / 2, border = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("$level", color = SomniaColors.Ink, style = MaterialTheme.typography.labelLarge)
    }
}

/** En-tête de section façon ruban. */
@Composable
fun SectionBanner(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(6.dp).background(SomniaColors.Gold, CircleShape))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

