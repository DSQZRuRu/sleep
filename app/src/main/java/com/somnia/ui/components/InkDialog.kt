package com.somnia.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.somnia.ui.theme.SomniaColors

/** Fenêtre de dialogue au trait d'encre, mêmes emplacements que celle de Material. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InkDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    Dialog(onDismissRequest) {
        Column(
            // Marges : l'ombre et le trait débordent un peu du cadre.
            modifier.padding(top = 4.dp, bottom = 10.dp, start = 4.dp, end = 8.dp).widthIn(min = 280.dp, max = 520.dp)
                .inked(SomniaColors.Surface, 26.dp, border = 2.5.dp, shadow = 6.dp)
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            icon?.let { Box(Modifier.align(Alignment.CenterHorizontally)) { it() } }
            title?.let {
                CompositionLocalProvider(LocalContentColor provides SomniaColors.Moon) {
                    ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                        Box(if (icon != null) Modifier.align(Alignment.CenterHorizontally) else Modifier) { it() }
                    }
                }
            }
            text?.let {
                CompositionLocalProvider(LocalContentColor provides SomniaColors.Moon) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium) { Box(Modifier.weight(1f, fill = false)) { it() } }
                }
            }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
