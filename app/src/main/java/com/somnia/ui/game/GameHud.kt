package com.somnia.ui.game

import com.somnia.ui.components.inked
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.XpCalculator
import com.somnia.ui.components.CompanionView
import com.somnia.ui.theme.SomniaColors

/** Barre de statut du joueur : avatar + niveau, jauge d'XP, série et poussière d'étoiles. */
@Composable
fun GameHud(
    level: XpCalculator.LevelInfo,
    streak: Int,
    stardust: Int,
    stage: CompanionStage,
    mood: CompanionMood,
    modifier: Modifier = Modifier,
    trackingStreak: Int? = null,
    outfit: String? = null,
    onSettings: (() -> Unit)? = null,
) {
    val compact = com.somnia.ui.components.isCompact()
    val streaks: @Composable () -> Unit = {
        ResourceChip("🔥", "$streak", SomniaColors.Awake)
        trackingStreak?.let { ResourceChip("📅", "$it", SomniaColors.Teal) }
    }
    Column(
        modifier.fillMaxWidth()
            .inked(SomniaColors.Panel, 22.dp, shadow = 3.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            Box(
                Modifier.size(52.dp).inked(SomniaColors.SurfaceHigh, 26.dp, border = 2.dp),
                contentAlignment = Alignment.Center,
            ) { CompanionView(stage, mood, Modifier.size(46.dp), outfit = outfit) }
            LevelBadge(level.level, Modifier.align(Alignment.BottomEnd).offset(x = 6.dp, y = 4.dp), size = 24.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Niveau ${level.level}", style = MaterialTheme.typography.titleSmall)
            GameGauge(level.xpIntoLevel / level.xpForLevel.toFloat(), Modifier.padding(vertical = 3.dp), height = 10.dp)
            Text("${level.xpIntoLevel} / ${level.xpForLevel} XP", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        }
        if (!compact) {
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { streaks() }
                ResourceChip("✦", "$stardust", SomniaColors.Gold)
            }
        }
        onSettings?.let {
            Box(
                Modifier.padding(start = 6.dp).size(36.dp).inked(SomniaColors.SurfaceHigh, 16.dp, border = 2.dp).clickable(onClick = it),
                contentAlignment = Alignment.Center,
            ) { Icon(androidx.compose.ui.res.painterResource(com.somnia.R.drawable.ic_ink_sliders), "Réglages", tint = SomniaColors.Moon, modifier = Modifier.size(20.dp)) }
        }
    }
    if (compact) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        streaks()
        ResourceChip("✦", "$stardust", SomniaColors.Gold)
    }
    }
}
