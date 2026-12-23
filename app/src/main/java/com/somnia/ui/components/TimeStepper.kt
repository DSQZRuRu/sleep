package com.somnia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.theme.SomniaColors

/** Heure réglable : toucher l'heure ouvre la molette, − et + l'ajustent par pas de [step] minutes. */
@Composable
fun TimeStepper(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, step: Int = 15, title: String = "Choisir l'heure") {
    var picking by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalIconButton(onClick = { onChange(TimeMath.normalize(minutes - step)) },
            modifier = Modifier.semantics { contentDescription = "$step minutes plus tôt" }) { Text("−") }
        Text(
            TimeMath.format(minutes),
            Modifier.pressable { picking = true }
                .background(SomniaColors.Lavender.copy(alpha = 0.12f), shape)
                .border(1.dp, SomniaColors.Lavender.copy(alpha = 0.4f), shape)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.displaySmall,
            color = SomniaColors.Moon,
            maxLines = 1,
        )
        FilledTonalIconButton(onClick = { onChange(TimeMath.normalize(minutes + step)) },
            modifier = Modifier.semantics { contentDescription = "$step minutes plus tard" }) { Text("+") }
    }
    if (picking) TimeWheelDialog(title, minutes, onDismiss = { picking = false }) { picking = false; onChange(it) }
}
