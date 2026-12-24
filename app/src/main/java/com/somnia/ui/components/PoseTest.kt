package com.somnia.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.somnia.tracking.MotionSensorMonitor
import com.somnia.ui.components.InkText as Text
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val POINTS = 60

/**
 * Essai en direct : le téléphone, posé sur le matelas, sent-il les mouvements ? Même capteur et même seuil
 * que le suivi de nuit. N'enregistre rien et ne touche ni au suivi ni au réveil.
 */
@Composable
fun PoseTestDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val trace = remember { mutableStateListOf<Float>().apply { repeat(POINTS) { add(0f) } } }
    var peak by remember { mutableFloatStateOf(0f) }
    var felt by remember { mutableIntStateOf(0) }
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val sensor = remember { manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            private var last: FloatArray? = null
            override fun onSensorChanged(e: SensorEvent) {
                last?.let { l -> peak = maxOf(peak, abs(e.values[0] - l[0]) + abs(e.values[1] - l[1]) + abs(e.values[2] - l[2])) }
                last = e.values.copyOf()
            }
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
        }
        sensor?.let { manager.registerListener(listener, it, MotionSensorMonitor.SAMPLING_PERIOD_US) }
        onDispose { manager.unregisterListener(listener) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(200)
            trace.removeAt(0); trace.add(peak)
            if (peak > MotionSensorMonitor.MOVEMENT_THRESHOLD) felt++
            peak = 0f
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tester la pose du téléphone") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Posez le téléphone sur le matelas, près de l'oreiller. Allongez-vous et tournez-vous comme en dormant.")
                PoseTrace(trace, Modifier.fillMaxWidth().height(120.dp))
                val recent = trace.count { it > MotionSensorMonitor.MOVEMENT_THRESHOLD }
                val (title, note) = when {
                    sensor == null -> "Capteur absent" to "Ce téléphone n'a pas d'accéléromètre utilisable."
                    felt == 0 -> "Rien senti pour l'instant" to "Si vous bougez et que la ligne reste plate, rapprochez le téléphone de vous."
                    recent >= 3 -> "Il vous sent bouger ✓" to "Bonne place. Laissez-le là pour la nuit, branché et l'écran vers le matelas."
                    else -> "Calme en ce moment" to "Il a déjà senti des mouvements : la place convient. C'est à ça que ressemble le sommeil profond."
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (felt > 0) SomniaColors.Teal else SomniaColors.Moon)
                Text(note, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}

/** Tracé des mouvements, façon sismographe. */
@Composable
fun PoseTrace(values: List<Float>, modifier: Modifier = Modifier) {
    val line = SomniaColors.BarGood
    val rule = SomniaColors.tint(0.2f)
    Canvas(modifier.inked(SomniaColors.PanelTop, 14.dp, border = 2.dp).padding(10.dp).fillMaxSize()) {
        val mid = size.height / 2
        drawLine(rule, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        if (values.size < 2) return@Canvas
        val step = size.width / (values.size - 1)
        val p = Path()
        values.forEachIndexed { i, v ->
            // Racine carrée : les petits mouvements restent visibles à côté des grands.
            val a = kotlin.math.sqrt((v / 3f).coerceIn(0f, 1f)) * mid * 0.95f
            val y = mid + if (i % 2 == 0) a else -a
            if (i == 0) p.moveTo(0f, y) else p.lineTo(i * step, y)
        }
        drawPath(p, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
