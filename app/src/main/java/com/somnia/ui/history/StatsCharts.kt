package com.somnia.ui.history

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
private val LabelStyle get() = TextStyle(color = SomniaColors.Muted, fontSize = 10.sp)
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

/** Tuile d'indicateur avec tendance vs la période précédente. */
@Composable
fun KpiTile(label: String, kpi: Kpi, format: (Int) -> String, modifier: Modifier = Modifier,
            color: Color = SomniaColors.Moon, higherIsBetter: Boolean = true, deltaFormat: (Int) -> String = { "$it" }) {
    Column(
        modifier.background(SomniaColors.Panel, RoundedCornerShape(20.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted, maxLines = 2)
        Text(kpi.value?.let(format) ?: "—", style = MaterialTheme.typography.titleLarge, color = color)
        val d = kpi.delta
        if (d == null) Text("pas de comparaison", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        else if (d == 0) Text("= stable", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        else {
            val good = (d > 0) == higherIsBetter
            Text((if (d > 0) "▲ +" else "▼ −") + deltaFormat(kotlin.math.abs(d)),
                style = MaterialTheme.typography.labelSmall, color = if (good) SomniaColors.Teal else SomniaColors.Awake)
        }
    }
}

/** Durée par nuit (ou moyenne par semaine) avec la zone 7–9 h et la moyenne en pointillés. */
@Composable
fun DurationChart(points: List<StatPoint>, avg: Int?, weekly: Boolean) {
    val tm = rememberTextMeasurer()
    Column {
        Canvas(Modifier.fillMaxWidth().height(170.dp)) {
            val axis = AxisWidth.toPx()
            val w = size.width - axis
            val maxMin = 11 * 60f
            fun y(min: Float) = size.height - (min / maxMin) * size.height
            for (h in listOf(3, 6, 9)) {
                drawLine(Grid, Offset(axis, y(h * 60f)), Offset(size.width, y(h * 60f)), 1f)
                drawText(tm, "${h} h", Offset(0f, y(h * 60f) - 7.sp.toPx()), LabelStyle)
            }
            drawRect(SomniaColors.Teal.copy(alpha = 0.10f), Offset(axis, y(540f)), Size(w, y(420f) - y(540f)))
            if (points.isEmpty()) return@Canvas
            val slot = w / points.size
            val bw = (slot * 0.62f).coerceAtMost(28.dp.toPx())
            points.forEachIndexed { i, p ->
                val x = axis + i * slot + (slot - bw) / 2
                val m = p.sleepMin
                if (m != null && m > 0) {
                    val top = y(m.toFloat().coerceAtMost(maxMin))
                    val c = when { m < 360 -> SomniaColors.AwakeFill; m in 420..540 -> SomniaColors.TealFill; else -> SomniaColors.Light }
                    drawRoundRect(if (p.exceptional) SomniaColors.GoldFill else c, Offset(x, top), Size(bw, size.height - top),
                        CornerRadius(bw / 3, bw / 3))
                } else {
                    drawRoundRect(SomniaColors.tint(0.13f), Offset(x, size.height - 4f), Size(bw, 4f), CornerRadius(2f, 2f))
                }
            }
            avg?.let {
                drawLine(SomniaColors.Moon.copy(alpha = 0.8f), Offset(axis, y(it.toFloat())), Offset(size.width, y(it.toFloat())), 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
        }
        XAxis(points, weekly)
        Legend(listOf(SomniaColors.TealFill to "7–9 h", SomniaColors.Light to "autre", SomniaColors.AwakeFill to "< 6 h"), dashed = "moyenne")
    }
}

/** Horaires : une barre flottante du coucher au lever, axe de 20 h à 14 h. */
@Composable
fun ScheduleChart(points: List<StatPoint>, idealBed: Int?, wake: Int?, weekly: Boolean) {
    val tm = rememberTextMeasurer()
    val top = 2 * 60      // 20 h sur l'axe (origine 18 h)
    val bottom = 20 * 60  // 14 h le lendemain
    Column {
        Canvas(Modifier.fillMaxWidth().height(200.dp)) {
            val axis = AxisWidth.toPx()
            fun y(a: Int) = (a.coerceIn(top, bottom) - top).toFloat() / (bottom - top) * size.height
            for (h in listOf(22, 0, 2, 4, 6, 8, 10, 12)) {
                val a = SleepStats.toAxis(h * 60)
                drawLine(Grid, Offset(axis, y(a)), Offset(size.width, y(a)), 1f)
                if (h % 4 == 0 || h == 22) drawText(tm, "${h} h", Offset(0f, y(a) - 7.sp.toPx()), LabelStyle)
            }
            idealBed?.let {
                val yy = y(SleepStats.toAxis(it))
                drawLine(SomniaColors.Lavender, Offset(axis, yy), Offset(size.width, yy), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            wake?.let {
                val yy = y(SleepStats.toAxis(it))
                drawLine(SomniaColors.Gold, Offset(axis, yy), Offset(size.width, yy), 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
            if (points.isEmpty()) return@Canvas
            val w = size.width - axis
            val slot = w / points.size
            val bw = (slot * 0.55f).coerceAtMost(22.dp.toPx())
            points.forEachIndexed { i, p ->
                val b = p.bedAxis ?: return@forEachIndexed
                val e = p.wakeAxis ?: return@forEachIndexed
                val x = axis + i * slot + (slot - bw) / 2
                val y0 = y(b); val y1 = y(e)
                drawRoundRect(
                    Brush.verticalGradient(listOf(SomniaColors.Deep, SomniaColors.Light), y0, y1),
                    Offset(x, y0), Size(bw, (y1 - y0).coerceAtLeast(4f)), CornerRadius(bw / 2, bw / 2),
                )
                if (p.exceptional) drawCircle(SomniaColors.GoldFill, bw / 4, Offset(x + bw / 2, y0 - bw / 2))
            }
        }
        XAxis(points, weekly)
        Legend(emptyList(), dashed = null, extra = listOf(SomniaColors.Lavender to "coucher idéal", SomniaColors.Gold to "lever visé"))
    }
}

/** Évolution du score, ligne + aire. */
@Composable
fun ScoreChart(points: List<StatPoint>, weekly: Boolean) {
    val tm = rememberTextMeasurer()
    Column {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val axis = AxisWidth.toPx()
            val w = size.width - axis
            fun y(s: Int) = size.height - s / 100f * size.height
            for (s in listOf(25, 50, 75)) {
                drawLine(Grid, Offset(axis, y(s)), Offset(size.width, y(s)), 1f)
                drawText(tm, "$s", Offset(0f, y(s) - 7.sp.toPx()), LabelStyle)
            }
            if (points.isEmpty()) return@Canvas
            val slot = w / points.size
            val pts = points.mapIndexedNotNull { i, p -> p.score?.let { Offset(axis + i * slot + slot / 2, y(it)) } }
            if (pts.isEmpty()) return@Canvas
            val line = Path().apply { pts.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
            if (pts.size >= 2) {
                val area = Path().apply {
                    addPath(line); lineTo(pts.last().x, size.height); lineTo(pts.first().x, size.height); close()
                }
                drawPath(area, Brush.verticalGradient(listOf(SomniaColors.Lavender.copy(alpha = 0.35f), Color.Transparent)))
                drawPath(line, SomniaColors.Lavender, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            val r = if (points.size > 31) 2.dp.toPx() else 3.5.dp.toPx()
            pts.forEach { drawCircle(SomniaColors.Moon, r, it) }
        }
        XAxis(points, weekly)
    }
}

/** Répartition léger / profond / éveil en une barre empilée. */
@Composable
fun StageSplit(light: Int, deep: Int, awake: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(11.dp))) {
            drawRect(SomniaColors.tint(0.13f))
            var x = 0f
            listOf(deep to SomniaColors.Deep, light to SomniaColors.Light, awake to SomniaColors.AwakeFill).forEach { (pct, c) ->
                val ww = size.width * pct / 100f
                drawRect(c, Offset(x, 0f), Size(ww, size.height))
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

/** Durée moyenne par jour de la semaine (le soir du coucher). */
@Composable
fun WeekdayChart(values: List<Int?>) {
    val names = listOf("Lun", "Mar", "Mer", "Jeu", "Ven", "Sam", "Dim")
    val max = (values.filterNotNull().maxOrNull() ?: 540).coerceAtLeast(540)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(names[i], Modifier.padding(end = 8.dp).size(width = 34.dp, height = 18.dp),
                    style = MaterialTheme.typography.labelMedium, color = if (i >= 4) SomniaColors.Gold else SomniaColors.Muted)
                Box(Modifier.weight(1f).height(14.dp)) {
                    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                        drawRoundRect(SomniaColors.tint(0.08f), cornerRadius = CornerRadius(7.dp.toPx()))
                        if (v != null) {
                            val c = if (v in 420..540) SomniaColors.TealFill else if (v < 360) SomniaColors.AwakeFill else SomniaColors.Light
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
private fun Legend(items: List<Pair<Color, String>>, dashed: String?, extra: List<Pair<Color, String>> = emptyList()) {
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
        items.forEach { (c, l) -> LegendItem(l, Modifier.size(8.dp).background(c, CircleShape)) }
        (extra + listOfNotNull(dashed?.let { SomniaColors.Moon to it })).forEach { (c, l) ->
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
