package com.somnia.sound

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import com.somnia.domain.sound.SoundKind
import com.somnia.ui.components.InkShape
import com.somnia.ui.components.InkSymbol
import com.somnia.ui.components.inked
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.Clock
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.theme.SomniaColors
import androidx.compose.ui.graphics.Color

/** Choix d'un son d'endormissement et de sa durée. */
@Composable
fun SoundscapePicker(modifier: Modifier = Modifier, dim: Boolean = false) {
    val state by Soundscape.state.collectAsStateWithLifecycle()
    var minutes by remember { mutableIntStateOf(if (state.untilAsleep) Soundscape.UNTIL_ASLEEP else 30) }
    val muted = if (dim) com.somnia.ui.theme.NightColors.Muted.copy(alpha = 0.6f) else SomniaColors.Muted
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Tous les sons d'un coup d'œil, sans défilement caché.
        SoundKind.entries.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    val on = state.playing == k
                    val ink = when { !on -> SomniaColors.Moon; dim -> com.somnia.ui.theme.NightColors.Moon; else -> SomniaColors.OnAccent }
                    Column(
                        Modifier.weight(1f)
                            .inked(if (!on) SomniaColors.PanelTop else if (dim) Color(0xFF6B4A35) else SomniaColors.Lavender, 14.dp, border = 2.dp)
                            .clip(InkShape(14.dp))
                            .selectable(on, role = Role.Checkbox) { if (on) Soundscape.stop() else Soundscape.play(k, minutes) }
                            .padding(horizontal = 4.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        InkSymbol(k.emoji, ink, 24.dp)
                        Text(k.label, style = MaterialTheme.typography.labelMedium, color = ink, textAlign = TextAlign.Center, maxLines = 1)
                    }
                }
            }
        }
        // Durée : sélecteur segmenté qui tient toujours sur une ligne (les puces débordaient sur les petits écrans).
        Text("Durée du son", style = MaterialTheme.typography.bodySmall, color = muted)
        com.somnia.ui.components.SegmentedPills(
            listOf(15, 30, 60).map { it to "$it min" } + (Soundscape.UNTIL_ASLEEP to "Auto"), minutes,
            onSelect = { m ->
                minutes = m
                state.playing?.let { Soundscape.play(it, m) }
            },
            accent = if (dim) Color(0xFF2A4744) else SomniaColors.Lavender,
            selectedText = if (dim) com.somnia.ui.theme.NightColors.Moon else SomniaColors.OnAccent,
        )
        if (minutes == Soundscape.UNTIL_ASLEEP) {
            Text("Auto : le son s'éteint quand la nuit lancée vous croit endormi, au plus tard après 1 h 30.",
                style = MaterialTheme.typography.bodySmall, color = muted)
        }
        state.endsAt?.let {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (state.untilAsleep) "Au plus tard à " else "S'arrête en douceur vers ") + "${TimeMath.format(Clock.minuteOfDay(it))}", style = MaterialTheme.typography.bodySmall, color = muted)
                TextButton(onClick = { Soundscape.stop() }) { Text("Arrêter") }
            }
        }
    }
}
