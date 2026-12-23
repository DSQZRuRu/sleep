package com.somnia.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.SomniaColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Molette heures : minutes. L'heure n'est appliquée qu'à la validation. */
@Composable
fun TimeWheelDialog(title: String, minutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        TimeWheelCard(title, minutes, onDismiss, onConfirm)
    }
}

@Composable
fun TimeWheelCard(title: String, minutes: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var hour by rememberSaveable { mutableIntStateOf(minutes / 60) }
    var minute by rememberSaveable { mutableIntStateOf(minutes % 60) }
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().background(SomniaColors.Surface, shape)
            .border(1.dp, SomniaColors.Lavender.copy(alpha = 0.4f), shape).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxWidth().height(itemHeight())
                    .background(SomniaColors.Lavender.copy(alpha = 0.16f), RoundedCornerShape(18.dp)),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Wheel(24, hour, "Heures") { hour = it }
                Text(":", Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.displaySmall, color = SomniaColors.Lavender)
                Wheel(60, minute, "Minutes") { minute = it }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onDismiss) { Text("Annuler") }
            Spacer(Modifier.width(8.dp))
            GameButton("Valider", onClick = { onConfirm(hour * 60 + minute) }, color = SomniaColors.Gold, height = 48.dp,
                modifier = Modifier.weight(1f))
        }
    }
}

/** Les rangées suivent la taille de texte du téléphone. */
@Composable
private fun itemHeight() = 52.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)

private const val LOOPS = 400

/** Roue sans fin de 0 à [count] − 1 : on la lance, elle s'arrête pile sur une valeur ; un toucher la centre. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Wheel(count: Int, value: Int, label: String, onValue: (Int) -> Unit) {
    val item = itemHeight()
    val itemPx = with(LocalDensity.current) { item.toPx() }
    // Le premier élément visible est centré grâce à la marge de deux rangées.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = count * (LOOPS / 2) + value)
    val centered by remember(itemPx) {
        derivedStateOf { state.firstVisibleItemIndex + (state.firstVisibleItemScrollOffset / itemPx).roundToInt() }
    }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(state) {
        snapshotFlow { centered }.drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onValue(it % count)
        }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = item * 2),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(96.dp).height(item * 5).clearAndSetSemantics {
            // TalkBack : se règle comme un curseur (glisser vers le haut ou le bas).
            contentDescription = label
            stateDescription = "$value"
            progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..(count - 1).toFloat(), count - 2)
            setProgress { target ->
                scope.launch { state.scrollToItem(count * (LOOPS / 2) + target.roundToInt().coerceIn(0, count - 1)) }
                true
            }
        },
    ) {
        items(count * LOOPS) { i ->
            val distance = abs(i - centered)
            Box(
                Modifier.fillMaxWidth().height(item).clickable(interactionSource = null, indication = null) {
                    scope.launch { state.animateScrollToItem(i) }
                },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "%02d".format(i % count),
                    Modifier.scale(if (distance == 0) 1f else if (distance == 1) 0.8f else 0.65f)
                        .alpha(if (distance == 0) 1f else if (distance == 1) 0.6f else 0.3f),
                    style = MaterialTheme.typography.displaySmall, color = if (distance == 0) SomniaColors.Lavender else SomniaColors.Moon, maxLines = 1,
                )
            }
        }
    }
}
