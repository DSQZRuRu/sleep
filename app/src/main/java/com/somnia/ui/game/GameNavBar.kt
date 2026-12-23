package com.somnia.ui.game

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

/** Barre d'onglets flottante : pilule lumineuse derrière l'onglet actif. */
@Composable
fun GameNavBar(items: List<NavItem>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)
            .background(Brush.verticalGradient(listOf(Color(0xF51B2246), Color(0xF50E1330))), RoundedCornerShape(30.dp))
            .border(1.dp, Brush.verticalGradient(listOf(SomniaColors.Lavender.copy(alpha = 0.45f), Color.Transparent)), RoundedCornerShape(30.dp))
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
    ) {
        items.forEach { item ->
            val pill by animateColorAsState(if (item.selected) SomniaColors.Lavender.copy(alpha = 0.26f) else Color.Transparent, label = "bg")
            val tint by animateColorAsState(if (item.selected) SomniaColors.Moon else SomniaColors.Muted, label = "tint")
            val labelColor by animateColorAsState(if (item.selected) SomniaColors.Gold else SomniaColors.Muted.copy(alpha = 0.8f), label = "label")
            val width by androidx.compose.animation.core.animateDpAsState(if (item.selected) 58.dp else 40.dp, label = "w")
            Column(
                Modifier.weight(1f)
                    .selectable(item.selected, remember { MutableInteractionSource() }, indication = null,
                        role = androidx.compose.ui.semantics.Role.Tab, onClick = item.onClick),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.width(width).height(32.dp).background(pill, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (item.selected) Box(Modifier.size(30.dp).background(
                        Brush.radialGradient(listOf(SomniaColors.Lavender.copy(alpha = 0.35f), Color.Transparent)), CircleShape))
                    Icon(item.icon, null, tint = tint, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.height(3.dp))
                Text(item.label, style = MaterialTheme.typography.labelSmall, color = labelColor)
            }
        }
    }
}
