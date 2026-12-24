package com.somnia.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.theme.SomniaColors

/** Heure réglable : toucher l'heure ouvre la molette, − et + l'ajustent par pas de [step] minutes. */
@Composable
fun TimeStepper(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, step: Int = 15, title: String = "Choisir l'heure") {
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        InkRound("−", "$step minutes plus tôt", onClick = { onChange(TimeMath.normalize(minutes - step)) })
        Text(
            TimeMath.format(minutes),
            Modifier.pressable { picking = true }
                .inked(SomniaColors.Well, 16.dp, border = 2.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.displaySmall,
            color = SomniaColors.Moon,
            maxLines = 1,
        )
        InkRound("+", "$step minutes plus tard", onClick = { onChange(TimeMath.normalize(minutes + step)) })
    }
    if (picking) TimeWheelDialog(title, minutes, onDismiss = { picking = false }) { picking = false; onChange(it) }
}
