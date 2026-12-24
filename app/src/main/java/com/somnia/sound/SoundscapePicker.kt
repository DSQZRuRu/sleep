package com.somnia.sound

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import com.somnia.domain.sound.SoundKind
import com.somnia.ui.components.InkChip as FilterChip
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoundKind.entries.forEach { k ->
                FilterChip(
                    selected = state.playing == k,
                    onClick = { if (state.playing == k) Soundscape.stop() else Soundscape.play(k, minutes) },
                    label = { Text("${k.emoji} ${k.label}") },
                    accent = if (dim) Color(0xFF6B4A35) else SomniaColors.Lavender,
                    onAccent = if (dim) com.somnia.ui.theme.NightColors.Moon else SomniaColors.OnAccent,
                )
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
