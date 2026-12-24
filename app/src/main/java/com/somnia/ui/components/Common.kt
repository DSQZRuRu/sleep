package com.somnia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import com.somnia.ui.theme.SomniaColors

/** Panneau de jeu : crème le jour, indigo doux la nuit, posé sur une tranche colorée. */
@Composable
fun SomniaCard(modifier: Modifier = Modifier, accent: Color = SomniaColors.Lavender, padding: androidx.compose.ui.unit.Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val lip = lerp(accent, if (SomniaColors.light) Color(0xFFCFC8E6) else Color(0xFF12143A), if (SomniaColors.light) 0.72f else 0.7f)
    Column(
        modifier.fillMaxWidth()
            // Tranche colorée sous le panneau : un objet posé dans le décor plutôt qu'une carte plate.
            .drawBehind {
                val r = CornerRadius(28.dp.toPx())
                drawRoundRect(lip, Offset(0f, 4.dp.toPx()), size, r)
            }
            .background(Brush.verticalGradient(listOf(SomniaColors.PanelTop, SomniaColors.Panel)), shape)
            .border(2.dp, if (SomniaColors.light) Color.White else SomniaColors.tint(0.10f), shape)
            .clip(shape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.titleSmall, color = SomniaColors.Muted)
}

@Composable
fun StatItem(label: String, value: String, modifier: Modifier = Modifier, color: Color = SomniaColors.Moon) {
    Column(modifier, horizontalAlignment = Alignment.Start) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = SomniaColors.Lavender) {
    com.somnia.ui.game.GameGauge(progress, modifier, color, height = 10.dp)
}

@Composable
fun StatRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { content() }
}
