package com.somnia.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.Rarity
import com.somnia.domain.game.Tracks
import com.somnia.domain.sleep.SleepType
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.InkShape
import com.somnia.ui.components.InkText as Text
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.inked
import com.somnia.ui.theme.SomniaColors

data class TracksUi(val tracks: List<Tracks.Track> = emptyList(), val owned: Set<String> = emptySet(), val followed: String? = null)

/** Les traces du soir : trois empreintes, on en suit une. */
@Composable
fun TracksSheet(ui: TracksUi, open: Boolean, onFollow: (String?) -> Unit) {
    SomniaCard {
        SectionLabel("Traces du soir")
        if (!open) {
            Text("Le pré se repose. Les nouvelles traces apparaissent à partir de midi.", style = MaterialTheme.typography.bodyMedium)
            return@SomniaCard
        }
        Text("Trois créatures rôdent autour du pré. Suivez une trace : si votre nuit lui plaît, elle viendra à coup sûr.",
            style = MaterialTheme.typography.bodyMedium)
        ui.tracks.forEach { t ->
            val on = ui.followed == t.creature.id
            val known = t.creature.id in ui.owned
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    .inked(if (on) SomniaColors.fill(SomniaColors.Gold) else SomniaColors.PanelTop, 18.dp, border = 2.dp, shadow = if (on) 0.dp else 3.dp)
                    .clip(InkShape(18.dp)).clickable(role = Role.RadioButton) { onFollow(if (on) null else t.creature.id) }
                    .semantics { selected = on }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val ink = if (on) SomniaColors.Ink else SomniaColors.Moon
                Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                    if (known) CreatureView(t.creature, Modifier.size(60.dp), animated = false)
                    else Canvas(Modifier.size(56.dp)) { footprints(t.creature.type, ink) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (known) t.creature.name else "Trace inconnue", style = MaterialTheme.typography.titleMedium, color = ink)
                    Text(t.condition, style = MaterialTheme.typography.bodySmall, color = ink)
                    Text(t.creature.rarity.label + if (known) "" else " · jamais vue", style = MaterialTheme.typography.labelSmall,
                        color = if (on) ink else if (t.creature.rarity == Rarity.COMMON) SomniaColors.Muted else SomniaColors.Gold)
                }
                Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                    if (on) Text("✓", style = MaterialTheme.typography.titleLarge, color = ink)
                }
            }
        }
        Text(if (ui.followed == null) "De nouvelles traces apparaissent chaque jour."
            else "Trace suivie. Vous pouvez changer d'avis jusqu'au coucher.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}

/** Empreintes selon le type : ailes effleurées, sabots lourds, petites griffes. */
private fun DrawScope.footprints(type: SleepType, ink: Color) {
    val u = size.minDimension / 100f
    fun dot(x: Float, y: Float, rx: Float, ry: Float) = drawOval(ink, Offset((x - rx) * u, (y - ry) * u), Size(2 * rx * u, 2 * ry * u))
    fun print(cx: Float, cy: Float, turn: Float) = rotate(turn, Offset(cx * u, cy * u)) {
        when (type) {
            SleepType.LIGHT -> for (a in listOf(-38f, 0f, 38f)) rotate(a, Offset(cx * u, (cy + 12) * u)) { dot(cx, cy - 5, 3.6f, 12f) }
            SleepType.DEEP -> { dot(cx - 7, cy, 6f, 13f); dot(cx + 7, cy, 6f, 13f) }
            SleepType.RESTLESS -> { dot(cx, cy + 5, 9f, 7.5f); dot(cx - 11, cy - 6, 3.6f, 5f); dot(cx, cy - 10, 3.6f, 5.4f); dot(cx + 11, cy - 6, 3.6f, 5f) }
        }
    }
    print(28f, 78f, 18f); print(62f, 52f, 24f); print(38f, 22f, 12f)
}
