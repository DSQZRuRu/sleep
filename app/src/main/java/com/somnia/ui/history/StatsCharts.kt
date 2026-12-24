package com.somnia.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.somnia.domain.sleep.Kpi
import com.somnia.domain.sleep.SleepStats
import com.somnia.domain.sleep.StatPoint
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.theme.SomniaColors
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

private val Grid get() = SomniaColors.tint(0.12f)
private val LabelStyle get() = TextStyle(fontFamily = com.somnia.ui.theme.GameFont, color = SomniaColors.Muted, fontSize = 10.sp)
private val AxisWidth = 30.dp

/** Libellés de l'axe X selon la période (jours de semaine, numéros de jour, ou débuts de semaine). */
fun xLabel(p: StatPoint, index: Int, count: Int, weekly: Boolean): String? {
    val d = LocalDate.ofEpochDay(p.startDay)
    return when {
        weekly -> if (index % 3 == 0) "${d.dayOfMonth}/${d.monthValue}" else null
        count <= 7 -> d.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.FRENCH).take(3)
        else -> if (index % 5 == 0 || index == count - 1) "${d.dayOfMonth}" else null
    }
}

@Composable
private fun XAxis(points: List<StatPoint>, weekly: Boolean) {
    Row(Modifier.fillMaxWidth().padding(start = AxisWidth)) {
        points.forEachIndexed { i, p ->
            Text(xLabel(p, i, points.size, weekly) ?: "", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                color = SomniaColors.Muted, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        }
    }
}

/** Ligne d'indicateur : nom, explication courte, valeur et tendance vs la période précédente. */
@Composable
fun KpiRow(label: String, hint: String, kpi: Kpi, format: (Int) -> String, higherIsBetter: Boolean = true, deltaFormat: (Int) -> String = { "$it" }) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(kpi.value?.let(format) ?: "—", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
            Delta(kpi, higherIsBetter, deltaFormat)
        }
    }
}

@Composable
private fun Delta(kpi: Kpi, higherIsBetter: Boolean, format: (Int) -> String) {
    val d = kpi.delta ?: return
    if (d == 0) Text("= stable", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
    else Text((if (d > 0) "▲ +" else "▼ −") + format(kotlin.math.abs(d)), style = MaterialTheme.typography.labelSmall,
        color = if ((d > 0) == higherIsBetter) SomniaColors.Teal else SomniaColors.Awake)
}

/** Couleur d'une durée : dans la zone 7–9 h, à côté, ou trop courte. */
private fun durationColor(min: Int) = when { min < 360 -> SomniaColors.BarLow; min in 420..540 -> SomniaColors.BarGood; else -> SomniaColors.BarMid }

/** Toucher ou glisser sur le graphique choisit une colonne (toute la hauteur est sensible). */
private fun Modifier.pickColumn(count: Int, onPick: (Int) -> Unit) = if (count == 0) this else {
    fun androidx.compose.ui.input.pointer.PointerInputScope.at(x: Float): Int {
        val axis = AxisWidth.toPx()
        return ((x - axis) / ((size.width - axis) / count)).toInt().coerceIn(0, count - 1)
    }
    pointerInput(count, onPick) { detectTapGestures { onPick(at(it.x)) } }
        .pointerInput(count, onPick) { detectHorizontalDragGestures { change, _ -> onPick(at(change.position.x)) } }
}

/** Colonne choisie : un voile derrière elle, sans toucher à sa couleur. */
private fun DrawScope.selection(index: Int?, axis: Float, slot: Float) {
    if (index != null) drawRoundRect(SomniaColors.tint(0.12f), Offset(axis + index * slot, 0f), Size(slot, size.height), CornerRadius(8.dp.toPx()))
}

private fun DrawScope.reference(y: Float, axis: Float, color: Color) =
    drawLine(color, Offset(axis, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))

/** Durée par nuit (ou moyenne par semaine) avec la zone 7–9 h et la moyenne en pointillés. */
@Composable
fun DurationChart(points: List<StatPoint>, avg: Int?, weekly: Boolean, selected: Int?, onPick: (Int) -> Unit) {
    val tm = rememberTextMeasurer()
    Column {
        Canvas(Modifier.fillMaxWidth().height(180.dp).pickColumn(points.size, onPick)
            .semantics { contentDescription = "Durée de sommeil, moyenne ${avg?.let(TimeMath::formatDuration) ?: "inconnue"}" }) {
            val axis = AxisWidth.toPx()
            val w = size.width - axis
            val maxMin = maxOf(10 * 60, (points.maxOfOrNull { it.sleepMin ?: 0 } ?: 0) + 30).toFloat()
            fun y(min: Float) = size.height - (min / maxMin) * size.height
            drawRect(SomniaColors.BarGood.copy(alpha = 0.12f), Offset(axis, y(540f)), Size(w, y(420f) - y(540f)))
            for (h in listOf(3, 6, 9)) {
                drawLine(Grid, Offset(axis, y(h * 60f)), Offset(size.width, y(h * 60f)), 1f)
                drawText(tm, "${h} h", Offset(0f, y(h * 60f) - 7.sp.toPx()), LabelStyle)
            }
            if (points.isEmpty()) return@Canvas
            val slot = w / points.size
            val bw = (slot * 0.66f).coerceAtMost(24.dp.toPx())
            selection(selected, axis, slot)
            points.forEachIndexed { i, p ->
                val x = axis + i * slot + (slot - bw) / 2
                val m = p.sleepMin
                if (m != null && m > 0) {
                    val top = y(m.toFloat())
                    val r = CornerRadius(minOf(6.dp.toPx(), bw / 3))
                    drawPath(Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(androidx.compose.ui.geometry.Rect(x, top, x + bw, size.height), topLeft = r, topRight = r))
                    }, if (p.exceptional) SomniaColors.GoldFill else durationColor(m))
                } else drawRect(SomniaColors.tint(0.2f), Offset(x, size.height - 2.dp.toPx()), Size(bw, 2.dp.toPx()))
            }
            avg?.let { reference(y(it.toFloat()), axis, SomniaColors.Moon) }
        }
        XAxis(points, weekly)
        Legend(
            listOfNotNull(
                SomniaColors.BarGood to "7–9 h", (SomniaColors.BarMid to "hors zone").takeIf { points.any { p -> p.sleepMin != null && p.sleepMin >= 360 && p.sleepMin !in 420..540 } },
                (SomniaColors.BarLow to "moins de 6 h").takeIf { points.any { (it.sleepMin ?: 999) in 1..359 } },
                (SomniaColors.GoldFill to "exceptionnelle").takeIf { points.any { it.exceptional } },
            ),
            lines = listOfNotNull(avg?.let { SomniaColors.Moon to "moyenne ${TimeMath.formatDuration(it)}" }),
        )
    }
}

/** Horaires : une barre flottante du coucher au lever ; l'axe se cale sur vos nuits. */
@Composable
fun ScheduleChart(points: List<StatPoint>, idealBed: Int?, wake: Int?, weekly: Boolean, selected: Int?, onPick: (Int) -> Unit) {
    val tm = rememberTextMeasurer()
    val beds = points.mapNotNull { it.bedAxis }; val wakes = points.mapNotNull { it.wakeAxis }
    // Bornes à l'heure paire autour des nuits réelles (axe : minutes depuis 18 h).
    val top = (((beds.minOrNull() ?: 240) - 30).coerceAtLeast(0) / 120) * 120
    val bottom = maxOf(((wakes.maxOrNull() ?: 840) + 30 + 119) / 120 * 120, top + 480)
    val step = if (bottom - top > 14 * 60) 240 else 120
    val ideal = idealBed?.let(SleepStats::toAxis)?.takeIf { it in top..bottom }
    val target = wake?.let(SleepStats::toAxis)?.takeIf { it in top..bottom }
    Column {
        Canvas(Modifier.fillMaxWidth().height(190.dp).pickColumn(points.size, onPick)
            .semantics { contentDescription = "Horaires du coucher au lever, nuit par nuit" }) {
            val axis = AxisWidth.toPx()
            val pad = 8.dp.toPx()
            fun y(a: Int) = pad + (a - top).toFloat() / (bottom - top) * (size.height - 2 * pad)
            for (a in top..bottom step step) {
                drawLine(Grid, Offset(axis, y(a)), Offset(size.width, y(a)), 1f)
                drawText(tm, "${SleepStats.fromAxis(a) / 60} h", Offset(0f, y(a) - 7.sp.toPx()), LabelStyle)
            }
            if (points.isEmpty()) return@Canvas
            val slot = (size.width - axis) / points.size
            val bw = (slot * 0.55f).coerceAtMost(20.dp.toPx())
            selection(selected, axis, slot)
            points.forEachIndexed { i, p ->
                val b = p.bedAxis ?: return@forEachIndexed
                val e = p.wakeAxis ?: return@forEachIndexed
                drawRoundRect(if (p.exceptional) SomniaColors.GoldFill else SomniaColors.BarMid, Offset(axis + i * slot + (slot - bw) / 2, y(b)),
                    Size(bw, (y(e) - y(b)).coerceAtLeast(4f)), CornerRadius(bw / 2, bw / 2))
            }
            ideal?.let { reference(y(it), axis, SomniaColors.Moon) }
            target?.let { reference(y(it), axis, SomniaColors.Gold) }
        }
        XAxis(points, weekly)
        Legend(emptyList(), lines = listOfNotNull(
            idealBed?.takeIf { ideal != null }?.let { SomniaColors.Moon to "coucher idéal ${TimeMath.format(it)}" },
            wake?.takeIf { target != null }?.let { SomniaColors.Gold to "lever visé ${TimeMath.format(it)}" }))
    }
}

/** Évolution du score, ligne + voile. */
@Composable
fun ScoreChart(points: List<StatPoint>, avg: Int?, weekly: Boolean, selected: Int?, onPick: (Int) -> Unit) {
    val tm = rememberTextMeasurer()
    Column {
        Canvas(Modifier.fillMaxWidth().height(180.dp).pickColumn(points.size, onPick)
            .semantics { contentDescription = "Score de sommeil, moyenne ${avg ?: "inconnue"}" }) {
            val axis = AxisWidth.toPx()
            val pad = 8.dp.toPx()
            fun y(s: Int) = pad + (1f - s / 100f) * (size.height - 2 * pad)
            for (s in listOf(0, 50, 100)) {
                drawLine(Grid, Offset(axis, y(s)), Offset(size.width, y(s)), 1f)
                drawText(tm, "$s", Offset(0f, y(s) - 7.sp.toPx()), LabelStyle)
            }
            if (points.isEmpty()) return@Canvas
            val slot = (size.width - axis) / points.size
            selection(selected, axis, slot)
            avg?.let { reference(y(it), axis, SomniaColors.Moon.copy(alpha = 0.6f)) }
            val pts = points.mapIndexedNotNull { i, p -> p.score?.let { i to Offset(axis + i * slot + slot / 2, y(it)) } }
            if (pts.isEmpty()) return@Canvas
            if (pts.size >= 2) {
                val line = Path().apply { pts.forEachIndexed { i, (_, o) -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
                val area = Path().apply { addPath(line); lineTo(pts.last().second.x, y(0)); lineTo(pts.first().second.x, y(0)); close() }
                drawPath(area, SomniaColors.BarMid.copy(alpha = 0.12f))
                drawPath(line, SomniaColors.BarMid, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            pts.forEach { (i, o) ->
                if (points.size > 14 && i != selected) return@forEach // sur un mois, la ligne suffit
                drawCircle(SomniaColors.Panel, 6.dp.toPx(), o)
                drawCircle(SomniaColors.BarMid, 4.dp.toPx(), o)
            }
        }
        XAxis(points, weekly)
        Legend(emptyList(), lines = listOfNotNull(avg?.let { SomniaColors.Moon to "moyenne $it" }))
    }
}

/** Répartition léger / profond / éveil en une barre empilée. */
@Composable
fun StageSplit(light: Int, deep: Int, awake: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(11.dp))) {
            var x = 0f
            listOf(deep to SomniaColors.Deep, light to SomniaColors.Light, awake to SomniaColors.AwakeFill).forEach { (pct, c) ->
                val ww = size.width * pct / 100f
                drawRect(c, Offset(x, 0f), Size((ww - 2.dp.toPx()).coerceAtLeast(0f), size.height))
                x += ww
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            StagePct("Profond", deep, SomniaColors.Deep)
            StagePct("Léger", light, SomniaColors.Light)
            StagePct("Éveil", awake, SomniaColors.AwakeFill)
        }
    }
}

@Composable
private fun StagePct(label: String, pct: Int, color: Color) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Text("  $label", style = MaterialTheme.typography.labelMedium, color = SomniaColors.Muted)
        }
        Text("$pct %", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
    }
}

/** Minutes d'éveil dues à une cause. */
@Composable
fun WakeCauseBar(symbol: String, label: String, minutes: Float, max: Float) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.somnia.ui.components.InkSymbol(symbol, SomniaColors.Moon, 18.dp)
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(if (minutes < 1f) "< 1 min / nuit" else "${minutes.toInt()} min / nuit", style = MaterialTheme.typography.labelLarge)
        }
        val color = SomniaColors.Awake
        Canvas(Modifier.fillMaxWidth().height(8.dp)) {
            drawRoundRect(color, size = androidx.compose.ui.geometry.Size((size.width * minutes / max.coerceAtLeast(0.1f)).coerceAtLeast(size.height), size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
        }
    }
}

/** Durée moyenne par jour de la semaine (le soir du coucher). */
@Composable
fun WeekdayChart(values: List<Int?>) {
    val names = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
    val max = (values.filterNotNull().maxOrNull() ?: 540).coerceAtLeast(540)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(names[i], Modifier.padding(end = 8.dp).size(width = 34.dp, height = 18.dp),
                    style = MaterialTheme.typography.labelMedium, color = SomniaColors.Muted)
                Box(Modifier.weight(1f).height(14.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                        drawRoundRect(SomniaColors.tint(0.08f), cornerRadius = CornerRadius(7.dp.toPx()))
                        if (v != null) {
                            val c = durationColor(v)
                            drawRoundRect(c, size = Size(size.width * v / max, size.height), cornerRadius = CornerRadius(7.dp.toPx()))
                        }
                    }
                }
                Text(v?.let { TimeMath.formatDuration(it) } ?: "—", Modifier.padding(start = 8.dp).size(width = 58.dp, height = 18.dp),
                    style = MaterialTheme.typography.labelMedium, color = SomniaColors.Moon, textAlign = TextAlign.End)
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Legend(items: List<Pair<Color, String>>, lines: List<Pair<Color, String>> = emptyList()) {
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
        items.forEach { (c, l) -> LegendItem(l, Modifier.size(8.dp).background(c, CircleShape)) }
        lines.forEach { (c, l) ->
            LegendItem(l, Modifier.size(width = 12.dp, height = 2.dp).background(c))
        }
    }
}

/** Repère et libellé inséparables : la légende passe à la ligne entre deux éléments. */
@Composable
private fun LegendItem(label: String, marker: Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(marker)
        Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted, maxLines = 1)
    }
}

/** Calendrier du mois : chaque soir coloré selon le score de la nuit. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SleepCalendar(sessions: List<com.somnia.data.db.SleepSessionEntity>, onOpen: (Long) -> Unit) {
    var monthOffset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val month = java.time.YearMonth.now().minusMonths(monthOffset.toLong())
    val byDay = androidx.compose.runtime.remember(sessions) {
        sessions.groupBy { com.somnia.data.repository.Clock.nightDay(it.startTime) }.mapValues { (_, n) -> n.maxBy { it.score } }
    }
    val today = com.somnia.data.repository.Clock.today()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.TextButton(onClick = { monthOffset++ }) { Text("◀") }
            Text(month.month.getDisplayName(JTextStyle.FULL_STANDALONE, Locale.FRENCH).replaceFirstChar { it.uppercase() } + " ${month.year}",
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            androidx.compose.material3.TextButton(onClick = { if (monthOffset > 0) monthOffset-- }, enabled = monthOffset > 0) { Text("▶") }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("L", "M", "M", "J", "V", "S", "D").forEach {
                Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
            }
        }
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val date = week.getOrNull(i)
                    Box(Modifier.weight(1f).height(38.dp), contentAlignment = Alignment.Center) {
                        if (date != null) {
                            val s = byDay[date.toEpochDay()]
                            val bg = when {
                                s == null -> SomniaColors.tint(0.06f)
                                s.exceptional -> SomniaColors.GoldFill.copy(alpha = 0.55f)
                                s.score >= 80 -> SomniaColors.TealFill.copy(alpha = 0.85f)
                                s.score >= 65 -> SomniaColors.TealFill.copy(alpha = 0.45f)
                                s.score >= 50 -> SomniaColors.Light.copy(alpha = 0.40f)
                                else -> SomniaColors.AwakeFill.copy(alpha = 0.55f)
                            }
                            val isToday = date.toEpochDay() == today
                            Box(
                                Modifier.fillMaxWidth().height(38.dp)
                                    .background(bg, RoundedCornerShape(10.dp))
                                    .then(if (isToday) Modifier.border(1.5.dp, SomniaColors.Lavender, RoundedCornerShape(10.dp)) else Modifier)
                                    .then(if (s != null) Modifier.clickable { onOpen(s.id) } else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("${date.dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                                    color = if (s != null) SomniaColors.Moon else SomniaColors.Muted)
                            }
                        }
                    }
                }
            }
        }
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            listOf(SomniaColors.TealFill.copy(alpha = 0.85f) to "≥ 80", SomniaColors.TealFill.copy(alpha = 0.45f) to "65–79",
                SomniaColors.Light.copy(alpha = 0.4f) to "50–64", SomniaColors.AwakeFill.copy(alpha = 0.55f) to "< 50",
                SomniaColors.GoldFill.copy(alpha = 0.55f) to "except.").forEach { (c, l) ->
                LegendItem(l, Modifier.size(10.dp).background(c, RoundedCornerShape(3.dp)))
            }
        }
    }
}
