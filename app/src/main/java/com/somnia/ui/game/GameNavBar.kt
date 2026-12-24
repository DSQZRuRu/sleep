package com.somnia.ui.game

import com.somnia.ui.components.inked
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.somnia.ui.theme.SomniaColors

data class NavItem(val label: String, val icon: Painter, val selected: Boolean, val onClick: () -> Unit)

/** Barre d'onglets dessinée : tache de couleur cernée derrière l'onglet actif. */
@Composable
fun GameNavBar(items: List<NavItem>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
            .inked(SomniaColors.Panel, 26.dp, shadow = 3.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        items.forEach { item ->
            val pill by animateColorAsState(if (item.selected) SomniaColors.fill(SomniaColors.Lavender) else Color.Transparent, label = "bg")
            val tint by animateColorAsState(if (item.selected) SomniaColors.Ink else SomniaColors.Muted, label = "tint")
            val labelColor by animateColorAsState(if (item.selected) SomniaColors.Lavender else SomniaColors.Muted, label = "label")
            val width by androidx.compose.animation.core.animateDpAsState(if (item.selected) 58.dp else 40.dp, label = "w")
            Column(
                Modifier.weight(1f)
                    .selectable(item.selected, remember { MutableInteractionSource() }, indication = null,
                        role = androidx.compose.ui.semantics.Role.Tab, onClick = item.onClick),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.width(width).height(32.dp).inked(pill, 15.dp, border = 2.dp, line = if (item.selected) SomniaColors.Line else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, null, tint = tint, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(3.dp))
                Text(item.label, style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
    }
}
