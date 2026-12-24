package com.somnia.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.ui.theme.SomniaColors

private val raised get() = if (SomniaColors.light) SomniaColors.PanelTop else SomniaColors.SurfaceHigh

/** Puce de choix à l'encre. Importée sous le nom `FilterChip`. */
@Composable
fun InkChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier,
    accent: androidx.compose.ui.graphics.Color = SomniaColors.Lavender, onAccent: androidx.compose.ui.graphics.Color = SomniaColors.OnAccent) {
    Row(
        modifier.minimumInteractiveComponentSize().inked(if (selected) accent else raised, 12.dp, border = 2.dp)
            .clip(InkShape(12.dp)).selectable(selected, role = Role.Checkbox, onClick = onClick)
            .defaultMinSize(minHeight = 36.dp).padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (selected) onAccent else SomniaColors.Moon) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { label() }
        }
    }
}

/** Bouton secondaire à l'encre. Importé sous le nom `OutlinedButton`. */
@Composable
fun InkOutlinedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.alpha(if (enabled) 1f else 0.5f).inked(raised, 16.dp, border = 2.dp, shadow = 3.dp)
            .clip(InkShape(16.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 46.dp).padding(horizontal = 18.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides SomniaColors.Lavender) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Petit bouton rond − / +. */
@Composable
fun InkRound(symbol: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(46.dp).inked(raised, 23.dp, border = 2.dp, shadow = 2.dp).clip(InkShape(23.dp))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { InkText(symbol, style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon) }
}

/** Champ de texte à l'encre : une feuille creusée, le même trait que les boutons. */
@Composable
fun InkField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "", minLines: Int = 1) {
    val style = MaterialTheme.typography.bodyLarge.copy(color = SomniaColors.Moon)
    androidx.compose.foundation.text.BasicTextField(
        value, onValueChange,
        modifier.inked(SomniaColors.Well, 16.dp, border = 2.dp).padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { contentDescription = placeholder },
        textStyle = style, minLines = minLines,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(SomniaColors.Lavender),
        decorationBox = { field ->
            Box { if (value.isEmpty()) androidx.compose.material3.Text(placeholder, style = style, color = SomniaColors.Muted); field() }
        },
    )
}

/** Un mot sur une seule ligne : il rapetisse plutôt que d'être coupé (petits écrans, gros caractères). */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    var scale by androidx.compose.runtime.remember(text, style.fontSize, density) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    androidx.compose.material3.Text(
        text, modifier, color = color, maxLines = 1, softWrap = false,
        style = style.copy(fontSize = style.fontSize * scale), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        onTextLayout = { if (it.didOverflowWidth && scale > 0.6f) scale *= 0.94f },
    )
}
