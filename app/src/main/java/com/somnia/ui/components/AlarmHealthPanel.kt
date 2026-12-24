package com.somnia.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.somnia.alarm.AlarmHealth
import com.somnia.ui.theme.SomniaColors

/** Ce qui empêcherait le réveil de sonner, chaque point avec son bouton « Corriger ». */
@Composable
fun AlarmHealthPanel(modifier: Modifier = Modifier, showOk: Boolean = true, max: Int = Int.MAX_VALUE) {
    val context = LocalContext.current
    var issues by remember { mutableStateOf(AlarmHealth.issues(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { issues = AlarmHealth.issues(context) }
    if (issues.isEmpty()) {
        // Heure relue là où elle est réellement programmée, pas recalculée pour l'affichage.
        val next by androidx.compose.runtime.produceState(0L) {
            while (true) { value = com.somnia.alarm.AlarmStore(context).next; kotlinx.coroutines.delay(2_000) }
        }
        val at = next.takeIf { it > System.currentTimeMillis() }?.let {
            val now = java.time.ZonedDateTime.now(com.somnia.data.repository.Clock.zone())
            "✓ Programmé ${com.somnia.domain.alarm.AlarmPlan.dayWord(it, now)} à ${com.somnia.domain.sleep.TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(it))} · volume et accès vérifiés"
        }
        if (showOk) Text(at ?: "✓ Volume et autorisations vérifiés", modifier,
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Teal)
        return
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        issues.take(max).forEach { issue ->
            val compact = isCompact()
            val fix: @Composable () -> Unit = {
                ChipButton("Corriger", color = SomniaColors.Awake, onClick = {
                    AlarmHealth.fix(context, issue)
                    issues = AlarmHealth.issues(context)
                })
            }
            Row(
                Modifier.fillMaxWidth().background(SomniaColors.Awake.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("⚠ ${issue.title}" + if (issues.size > max) " (+${issues.size - max})" else "", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Awake)
                    Text(issue.why, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (compact) fix()
                }
                if (!compact) fix()
            }
        }
    }
}
