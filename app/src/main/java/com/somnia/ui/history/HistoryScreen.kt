package com.somnia.ui.history

import com.somnia.ui.components.InkShape
import com.somnia.ui.components.inked
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.somnia.ui.components.InkDialog
import com.somnia.ui.components.InkChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.hasStages
import com.somnia.data.repository.wakeTime
import com.somnia.domain.sleep.SleepScoreCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.Hypnogram
import com.somnia.ui.components.NightTraces
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StageLegend
import com.somnia.ui.components.StatItem
import com.somnia.ui.theme.SomniaColors
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)

/** Une nuit porte le nom du soir où elle a commencé (coucher à 1 h → la veille), comme dans le graphique. */
fun nightTitle(s: SleepSessionEntity): String =
    "Nuit du " + java.time.LocalDate.ofEpochDay(Clock.nightDay(s.startTime)).format(dateFormat)

private enum class StatsView(val label: String) { SUMMARY("Résumé"), CALENDAR("Calendrier"), ANALYSIS("Analyses") }
private enum class Metric(val label: String) { DURATION("Durée"), SCHEDULE("Horaires"), SCORE("Score") }

/** Trois vues courtes : l'essentiel, le calendrier de toutes les nuits, et le détail pour les curieux. */
@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpen: (Long) -> Unit, onOpenRecap: (Int) -> Unit, onOpenDreams: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val wake by vm.wake.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(StatsView.SUMMARY) }
    var adding by remember { mutableStateOf(false) }
    if (adding) AddNightDialog(onDismiss = { adding = false }) { day, bed, wake ->
        adding = false
        vm.addManualNight(day, bed, wake)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.somnia.ui.components.ScreenHeader("Vos nuits") {
                com.somnia.ui.components.ChipButton("+ Nuit", onClick = { adding = true })
            }
            if (ui.sessions.isNotEmpty()) com.somnia.ui.components.SegmentedPills(StatsView.entries.map { it to it.label }, view, { view = it })
        }
        // Chaque vue garde sa propre position de défilement.
        androidx.compose.runtime.key(view) {
            var all by rememberSaveable { mutableStateOf(false) }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val st = ui.stats
                if (ui.sessions.isEmpty()) item { Column { EmptyCard() } }
                else when (view) {
                    StatsView.SUMMARY -> if (st != null) {
                        item { HeroCard(ui, st) }
                        item { ChartCard(ui, st, vm::setPeriod, onOpen) }
                        item { InsightCard(ui.insights) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                com.somnia.ui.game.GameButton("Bilan hebdo", onClick = { onOpenRecap(0) }, leading = "✦",
                                    height = 46.dp, color = SomniaColors.Teal, modifier = Modifier.weight(1f))
                                com.somnia.ui.game.GameButton("Rêves", onClick = onOpenDreams, leading = "☾",
                                    height = 46.dp, color = SomniaColors.Lavender, modifier = Modifier.weight(0.7f))
                            }
                        }
                    }
                    StatsView.CALENDAR -> {
                        item { SomniaCard { SleepCalendar(ui.sessions, onOpen) } }
                        if (ui.best != null) item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ui.best?.let { RecordCard("🏆 Meilleure nuit", it, SomniaColors.Gold, Modifier.weight(1f)) { onOpen(it.id) } }
                                ui.worst?.let { RecordCard("🌧 Nuit difficile", it, SomniaColors.Awake, Modifier.weight(1f)) { onOpen(it.id) } }
                            }
                        }
                        item { SectionLabel("Dernières nuits") }
                        items(if (all) ui.sessions else ui.sessions.take(7), key = { it.id }) { NightRow(it) { onOpen(it.id) } }
                        if (!all && ui.sessions.size > 7) item {
                            com.somnia.ui.components.ChipButton("Voir les ${ui.sessions.size} nuits", onClick = { all = true })
                        }
                    }
                    StatsView.ANALYSIS -> if (st != null) analysis(ui, st, wake, vm::setPeriod)
                }
            }
        }
    }
}

private val periods = listOf(7 to "7 jours", 30 to "30 jours", 90 to "3 mois")
private fun previousLabel(days: Int) = when (days) { 7 -> "que les 7 jours d'avant"; 30 -> "que les 30 jours d'avant"; else -> "que les 3 mois d'avant" }

/** Le chiffre qui compte, en grand, avec Brumi et le titre du moment. */
@Composable
private fun HeroCard(ui: HistoryUi, st: com.somnia.domain.sleep.SleepStatsResult) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val label = when (ui.period) { 7 -> "7 derniers jours"; 30 -> "30 derniers jours"; else -> "3 derniers mois" }
    val title = com.somnia.domain.game.SleepTitles.pick(st)
    SomniaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Sommeil moyen · $label")
                Text(st.avgSleep.value?.let(TimeMath::formatDuration) ?: "—", style = MaterialTheme.typography.displayMedium, color = SomniaColors.Moon)
                val d = st.avgSleep.delta
                Text(
                    when {
                        st.nightsCount == 0 -> "Aucune nuit suivie sur cette période."
                        d == null -> "${st.nightsCount} nuit${if (st.nightsCount > 1) "s" else ""} suivie${if (st.nightsCount > 1) "s" else ""}"
                        kotlin.math.abs(d) < 10 -> "Stable par rapport à avant"
                        d > 0 -> "▲ ${TimeMath.formatDuration(d)} de plus ${previousLabel(ui.period)}"
                        else -> "▼ ${TimeMath.formatDuration(-d)} de moins ${previousLabel(ui.period)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (d == null || kotlin.math.abs(d) < 10) SomniaColors.Muted else if (d > 0) SomniaColors.Teal else SomniaColors.Awake,
                )
            }
            com.somnia.ui.components.CompanionView(ui.stage, ui.mood, Modifier.size(104.dp), outfit = ui.outfit)
        }
        if (title != null) Row(Modifier.fillMaxWidth().background(SomniaColors.Well, InkShape(18.dp)).padding(start = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${title.emoji} ${title.name}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
            TextButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, com.somnia.domain.game.SleepTitles.shareText(st, title, label))
                runCatching { ctx.startActivity(android.content.Intent.createChooser(send, "Partager mon sommeil")) }
            }) { Text("Partager") }
        }
    }
}

/** Un seul graphique, trois mesures ; toucher une colonne affiche la nuit. */
@Composable
private fun ChartCard(ui: HistoryUi, st: com.somnia.domain.sleep.SleepStatsResult, onPeriod: (Int) -> Unit, onOpen: (Long) -> Unit) {
    var metric by rememberSaveable { mutableStateOf(Metric.DURATION) }
    var picked by remember(ui.period, st.points.size) { mutableStateOf<Int?>(null) }
    val weekly = st.days > 31
    val pick: (Int) -> Unit = remember(ui.period) { { picked = it } }
    SomniaCard(padding = 16.dp) {
        com.somnia.ui.components.SegmentedPills(periods, ui.period, onPeriod)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric.entries.forEach { m -> FilterChip(selected = metric == m, onClick = { metric = m }, label = { Text(m.label) }) }
        }
        when (metric) {
            Metric.DURATION -> DurationChart(st.points, st.avgSleep.value, weekly, picked, pick)
            Metric.SCHEDULE -> ScheduleChart(st.points, ui.idealBed, ui.targetWake, weekly, picked, pick)
            Metric.SCORE -> ScoreChart(st.points, st.avgScore.value, weekly, picked, pick)
        }
        PickedNight(ui.sessions, picked?.let { st.points.getOrNull(it) }, weekly, onOpen)
    }
}

@Composable
private fun PickedNight(sessions: List<SleepSessionEntity>, p: com.somnia.domain.sleep.StatPoint?, weekly: Boolean, onOpen: (Long) -> Unit) {
    val short = DateTimeFormatter.ofPattern(if (weekly) "d MMMM" else "EEE d MMM", Locale.FRENCH)
    val night = if (p == null || weekly) null else sessions.filter { Clock.nightDay(it.startTime) == p.startDay }.maxByOrNull { it.score }
    Row(
        Modifier.fillMaxWidth().clip(InkShape(18.dp)).background(SomniaColors.Well)
            .then(if (night != null) Modifier.clickable { onOpen(night.id) } else Modifier).heightIn(min = 52.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (p == null) {
            Text(if (weekly) "Touchez une barre pour voir la semaine." else "Touchez une barre pour voir la nuit.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            return@Row
        }
        val date = java.time.LocalDate.ofEpochDay(p.startDay).format(short)
        Column(Modifier.weight(1f)) {
            Text(if (weekly) "Semaine du $date" else date.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
            Text(
                if (p.sleepMin == null) "Pas de nuit suivie"
                else listOfNotNull(TimeMath.formatDuration(p.sleepMin),
                    p.bedAxis?.let { b -> p.wakeAxis?.let { w -> "${TimeMath.format(com.somnia.domain.sleep.SleepStats.fromAxis(b))} → ${TimeMath.format(com.somnia.domain.sleep.SleepStats.fromAxis(w))}" } },
                    p.score?.let { "score $it" }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
            )
        }
        if (night != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Ouvrir la nuit", tint = SomniaColors.Lavender)
    }
}

/** Ce que les chiffres veulent dire. */
@Composable
private fun InsightCard(insights: List<com.somnia.domain.sleep.StatsInsight>) {
    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("À retenir")
        insights.forEach { i ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Box(Modifier.size(42.dp).background((if (i.good) SomniaColors.BarGood else SomniaColors.BarLow).copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center) { Text(i.emoji, style = MaterialTheme.typography.titleMedium) }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(i.title, style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
                    Text(i.text, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.analysis(ui: HistoryUi, st: com.somnia.domain.sleep.SleepStatsResult, wake: com.somnia.domain.sleep.WakeSummary?, onPeriod: (Int) -> Unit) {
    item {
        SomniaCard {
            com.somnia.ui.components.SegmentedPills(periods, ui.period, onPeriod)
            KpiRow("Score moyen", "Durée, efficacité et horaires réunis", st.avgScore, { "$it" })
            KpiRow("Régularité", "Vos heures de coucher et de lever bougent-elles ?", st.regularity, { "$it/100" })
            KpiRow("Endormissement", "Du coucher au sommeil", st.latency, { "$it min" }, higherIsBetter = false, deltaFormat = { "$it min" })
            KpiRow("Sommeil profond", "Part de la nuit, estimée par les mouvements", st.deepPct, { "$it %" }, deltaFormat = { "$it pts" })
            KpiRow("Nuits de 7 à 9 h", "La zone conseillée aux adultes", com.somnia.domain.sleep.Kpi(st.inRangePct, null), { "$it %" })
            KpiRow("Forme au réveil", "D'après vos notes du matin", st.rating, { "${it / 10},${it % 10}/5" }, deltaFormat = { "${it / 10},${it % 10}" })
        }
    }
    item { NeedCard(ui.need, ui.ratedNights) }
    wake?.let { w ->
        item {
            SomniaCard {
                SectionLabel("Ce qui vous réveille · ${w.nights} dernières nuits mesurées")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    com.somnia.ui.components.StatItem("Réveils par nuit", "%.1f".format(java.util.Locale.FRANCE, w.awakeningsPerNight))
                    com.somnia.ui.components.StatItem("D'une traite, en moyenne", TimeMath.formatDuration(w.longestStretchMin))
                }
                val top = w.minutesPerNight.firstOrNull()?.second ?: 0f
                w.minutesPerNight.forEach { (cause, min) -> WakeCauseBar(cause.symbol, cause.label, min, top) }
                Text(w.advice, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }
    }
    st.stagePct?.let { (light, deep, awake) ->
        item {
            SomniaCard {
                SectionLabel("Répartition moyenne · nuits mesurées")
                StageSplit(light, deep, awake)
                Text("Repères adultes : environ 13 à 23 % de sommeil profond. L'estimation par mouvements reste approximative.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }
    }
    if (st.weekday.count { it != null } >= 2) item {
        SomniaCard {
            SectionLabel("Par jour de la semaine")
            WeekdayChart(st.weekday)
            val wk = st.weekday.take(4).filterNotNull(); val we = st.weekday.drop(4).filterNotNull()
            if (wk.isNotEmpty() && we.isNotEmpty()) {
                val diff = we.average().toInt() - wk.average().toInt()
                Text(
                    if (kotlin.math.abs(diff) < 30) "Vos nuits du week-end ressemblent à celles de la semaine : parfait."
                    else if (diff > 0) "Vous dormez ${TimeMath.formatDuration(diff)} de plus le week-end : signe d'une petite dette en semaine."
                    else "Vous dormez ${TimeMath.formatDuration(-diff)} de moins le week-end.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
        }
    }
    ui.jetlag?.let { j ->
        item {
            SomniaCard(accent = if (j.minutes >= 60) SomniaColors.Awake else SomniaColors.Teal) {
                SectionLabel("Décalage du week-end · 14 derniers jours")
                Text(if (j.minutes < 5) "Aucun décalage" else TimeMath.formatDuration(j.minutes), style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Milieu du sommeil : ${TimeMath.format(j.weekdayMid)} en semaine, ${TimeMath.format(j.weekendMid)} le week-end. " +
                        if (j.minutes >= 60) "Un écart d'une heure ou plus agit comme un petit décalage horaire chaque lundi : essayez de garder le lever du week-end proche de celui de la semaine."
                        else "Vos horaires restent stables entre semaine et week-end : excellent pour l'horloge interne.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun EmptyCard() {
    SomniaCard(accent = SomniaColors.Lavender) {
        SectionLabel("Tout commence ce soir")
        Text("Aucune nuit pour l'instant", style = MaterialTheme.typography.titleLarge)
        Text("Dès demain matin, vous verrez ici votre durée de sommeil, vos horaires et votre score. " +
            "Les tendances et ce qui vous réussit apparaissent après quelques nuits.",
            style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted)
        Text("Vous avez dormi sans Somnia ? Ajoutez la nuit avec « + Nuit ».",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Lavender)
    }
    Spacer(Modifier.height(12.dp))
    SomniaCard {
        SectionLabel("Exemple · à quoi ressemblera une nuit")
        Hypnogram(exampleNight, startLabel = "23:00", endLabel = "07:00")
        StageLegend()
        Text("Ce dessin est un exemple, pas une de vos nuits.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}

/** Nuit inventée de 8 h, montrée tant qu'aucune vraie nuit n'est enregistrée. */
private val exampleNight: List<com.somnia.domain.sleep.SleepStage> = listOf(
    0 to 14, 1 to 18, 2 to 42, 1 to 30, 2 to 34, 1 to 48, 0 to 4, 1 to 26, 2 to 24, 1 to 74, 0 to 5, 1 to 90, 0 to 3, 1 to 62, 0 to 6,
).flatMap { (code, min) -> List(min) { com.somnia.domain.sleep.SleepStage.fromCode(code) } }

/** Une nuit en une ligne : score, date, durée et horaires. */
@Composable
private fun NightRow(s: SleepSessionEntity, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().inked(SomniaColors.Panel, 20.dp, border = 2.dp, shadow = 3.dp).clip(InkShape(20.dp)).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).background(SomniaColors.Well, CircleShape), contentAlignment = Alignment.Center) {
            Text("${s.score}", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(java.time.LocalDate.ofEpochDay(Clock.nightDay(s.startTime)).format(dateFormat).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
            Text("${TimeMath.formatDuration(s.totalSleepMin)} · ${TimeMath.format(Clock.minuteOfDay(s.startTime))} → ${TimeMath.format(Clock.minuteOfDay(s.wakeTime))}" +
                if (s.hasStages) "" else if (s.source == com.somnia.data.db.SessionSource.MANUAL) " · ajoutée à la main" else " · estimée",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = SomniaColors.Muted)
    }
}

/** « Ce qui vous réussit » : durée et coucher après lesquels l'utilisateur se sent le mieux. */
@Composable
private fun NeedCard(need: com.somnia.domain.sleep.PersonalNeed.Result?, rated: Int) {
    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("Ce qui vous réussit · d'après votre ressenti")
        if (need == null) {
            val left = (com.somnia.domain.sleep.PersonalNeed.MIN_NIGHTS - rated).coerceAtLeast(1)
            Text("Notez votre forme au réveil (écran du matin) : encore $left nuit${if (left > 1) "s" else ""} notée${if (left > 1) "s" else ""} " +
                "et Somnia vous dira quelle durée et quelle heure de coucher vous réussissent le mieux.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            return@SomniaCard
        }
        fun range(from: Int) = "${TimeMath.formatDuration(from)} – ${TimeMath.formatDuration(from + 30)}"
        fun stars(r: Float) = "${(r * 10).toInt() / 10},${(r * 10).toInt() % 10}/5"
        need.bestDuration?.let { b ->
            Text("😊 Vous vous sentez le mieux après ${range(b.fromMin)} de sommeil", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
            Text("Ressenti moyen ${stars(b.avgRating)} sur ${b.nights} nuits.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        need.worstDuration?.let { w ->
            Text("😴 Moins bien après ${range(w.fromMin)} (${stars(w.avgRating)}).", style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Awake)
        }
        need.bestBed?.let { b ->
            Text("🛏 Meilleur coucher : entre ${TimeMath.format(b.fromMin)} et ${TimeMath.format(b.fromMin + 30)} (${stars(b.avgRating)}).",
                style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Lavender)
        }
        need.durationCorrelation?.let { r ->
            Text(
                when {
                    r >= 0.3f -> "Plus vous dormez, mieux vous vous sentez : votre besoin est sans doute dans le haut de la fourchette."
                    r <= -0.3f -> "Dormir plus longtemps ne vous réussit pas forcément : la régularité compte sans doute davantage pour vous."
                    else -> "Votre forme dépend peu de la durée seule : l'heure de coucher et la régularité jouent aussi."
                },
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
            )
        }
        Text("Basé sur ${need.nights} nuits notées. Des repères personnels, pas un avis médical.",
            style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
    }
}

@Composable
private fun RecordCard(title: String, s: SleepSessionEntity, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    SomniaCard(modifier.clickable(onClick = onClick), accent = color) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = color)
        Text("${s.score}", style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Moon)
        Text(java.time.LocalDate.ofEpochDay(Clock.nightDay(s.startTime)).format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH)) +
            " · " + TimeMath.formatDuration(s.totalSleepMin), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
    }
}

@Composable
fun NightDetailScreen(vm: NightDetailViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var testPose by remember { mutableStateOf(false) }
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }
    val s = ui.session

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text(s?.let { nightTitle(it) } ?: "", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, "Supprimer", tint = SomniaColors.Muted) }
        }
        if (s == null) return@Column
        SomniaCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatItem("Score", "${s.score}", color = SomniaColors.Lavender)
                StatItem("Sommeil", TimeMath.formatDuration(s.totalSleepMin))
                StatItem("Efficacité", if (s.hasStages) "${(s.efficiency * 100).toInt()} %" else "—")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${TimeMath.format(Clock.minuteOfDay(s.startTime))} – ${TimeMath.format(Clock.minuteOfDay(s.endTime ?: s.wakeTime))}",
                        style = MaterialTheme.typography.titleMedium)
                    Text(SleepScoreCalculator.label(s.score), color = SomniaColors.Muted, style = MaterialTheme.typography.bodySmall)
                }
                if (!s.isNap) com.somnia.ui.components.ChipButton("Corriger les heures", onClick = { vm.clearEditError(); editing = true })
            }
        }
        if (ui.stages.isNotEmpty() && s.hasStages) {
            SomniaCard {
                SectionLabel("Phases estimées")
                Hypnogram(ui.stages, startLabel = TimeMath.format(Clock.minuteOfDay(s.startTime)),
                    endLabel = TimeMath.format(Clock.minuteOfDay(s.endTime ?: s.wakeTime)))
                StageLegend()
                NightTraces(ui.motion, ui.snoring, Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatItem("Léger", TimeMath.formatDuration(s.lightMin), color = SomniaColors.Light)
                    StatItem("Profond", TimeMath.formatDuration(s.deepMin), color = SomniaColors.Deep)
                    StatItem("Éveil", TimeMath.formatDuration(s.awakeMin), color = SomniaColors.Awake)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatItem("Endormissement", "${s.latencyMin} min")
                    StatItem("Réveils", "${s.awakenings}")
                    StatItem("Ronflements", if (s.micEnabled) "${s.snoreMinutes} min" else "—")
                }
                Text("Estimation par actigraphie (mouvements du matelas) : utile pour suivre des tendances, pas un examen médical.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }
        ui.reliability?.let { rel ->
            SomniaCard {
                SectionLabel("Réveils de la nuit")
                if (ui.awakenings.isEmpty()) Text(if (rel == com.somnia.domain.sleep.Reliability.POOR) "Sans mouvement capté, les réveils et les phases ne peuvent pas être estimés." else "Aucun réveil de plus d'une minute. Belle nuit d'une traite.")
                else {
                    ui.awakenings.sortedByDescending { it.minutes }.take(6).sortedBy { it.start }.forEach { w ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            com.somnia.ui.components.InkSymbol(w.cause.symbol, SomniaColors.Awake, 22.dp)
                            Text(TimeMath.format(Clock.minuteOfDay(w.start)), style = MaterialTheme.typography.titleSmall)
                            Text(w.cause.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text("${w.minutes} min", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Muted)
                        }
                    }
                    if (ui.awakenings.size > 6) Text("et ${ui.awakenings.size - 6} autres, plus courts", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    val phone = ui.awakenings.count { it.cause == com.somnia.domain.sleep.WakeCause.PHONE }
                    if (phone >= 2) Text("Le téléphone a prolongé $phone réveils : gardez-le face contre le matelas jusqu'au matin.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                Text("Plus longue plage de sommeil : ${TimeMath.formatDuration(ui.longestMin)}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Teal)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(rel.label + when (rel) {
                        com.somnia.domain.sleep.Reliability.GOOD -> " · le capteur a suivi toute la nuit."
                        com.somnia.domain.sleep.Reliability.PARTIAL -> " · il manque des minutes : vérifiez « Batterie sans restriction » dans les réglages."
                        com.somnia.domain.sleep.Reliability.POOR -> " · le téléphone était loin de vous ou le suivi a été coupé."
                    }, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (rel != com.somnia.domain.sleep.Reliability.GOOD) com.somnia.ui.components.ChipButton("Tester la pose", onClick = { testPose = true })
                }
            }
        }
        ui.sibling?.let { other ->
            SomniaCard(accent = SomniaColors.Gold) {
                SectionLabel("Nuit en deux morceaux ?")
                Text(
                    "Une autre partie de cette nuit est enregistrée (${TimeMath.format(Clock.minuteOfDay(other.startTime))}–" +
                        "${TimeMath.format(Clock.minuteOfDay(other.wakeTime))}). Si vous vous êtes rendormi après un réveil, regroupez-les : " +
                        "l'intervalle comptera comme un réveil nocturne et les récompenses seront recalculées sur la nuit entière.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
                com.somnia.ui.game.GameButton("Fusionner les deux parties", onClick = vm::mergeWithSibling,
                    color = SomniaColors.Gold, height = 46.dp, modifier = Modifier.fillMaxWidth())
            }
        }
        if (ui.phoneNotOnBed) Text(
            "⚠ Presque aucun mouvement détecté : le téléphone n'était probablement pas sur le matelas, les phases sont peu fiables.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Awake,
        )
        ui.rewards?.takeIf { it.dreamScore > 0 }?.let { r ->
            SomniaCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Éclat de rêve", Modifier.weight(1f))
                    Text("${r.dreamScore}", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold)
                }
                r.dreamLines.filter { it.active }.forEach {
                    Text("${it.label} : +${it.pct} %", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                Text("+${r.stardustGained} ✦ poussière d'étoiles", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold)
            }
        }
        s.alarmRangAt?.let {
            SomniaCard {
                SectionLabel("Réveil intelligent")
                val early = s.alarmTargetTime?.let { t -> ((t - it) / 60_000L).toInt() } ?: 0
                Text("A sonné à ${TimeMath.format(Clock.minuteOfDay(it))}" + if (early > 0) ", $early min avant l'heure limite" else "")
            }
        }
    }

    if (testPose) com.somnia.ui.components.PoseTestDialog { testPose = false }
    if (editing && s != null) {
        var bed by remember { mutableStateOf(Clock.minuteOfDay(s.startTime)) }
        var wake by remember { mutableStateOf(Clock.minuteOfDay(s.endTime ?: s.wakeTime)) }
        InkDialog(
            onDismissRequest = { editing = false },
            title = { Text("Corriger les heures") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Couché à", style = MaterialTheme.typography.labelLarge)
                    com.somnia.ui.components.TimeStepper(bed, { bed = it }, title = "Couché à")
                    Text("Levé à", style = MaterialTheme.typography.labelLarge)
                    com.somnia.ui.components.TimeStepper(wake, { wake = it }, title = "Levé à")
                    Text("Les minutes mesurées sont gardées ; celles que vous ajoutez comptent en sommeil léger estimé. " +
                        "Le score est recalculé, et les récompenses aussi si c'est votre dernière nuit.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    ui.editError?.let { Text("⚠ $it", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Awake) }
                }
            },
            confirmButton = { TextButton(onClick = { vm.editTimes(bed, wake) { editing = false } }) { Text("Enregistrer") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Annuler") } },
        )
    }

    if (confirm) {
        InkDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Supprimer cette nuit ?") },
            text = { Text("Les données de la nuit seront effacées. Les récompenses déjà gagnées sont conservées.") },
            confirmButton = { TextButton(onClick = { confirm = false; vm.delete() }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler") } },
        )
    }
}


/** Saisie manuelle d'une nuit non suivie : quel soir, heure de coucher, heure de lever. */
@Composable
private fun AddNightDialog(onDismiss: () -> Unit, onAdd: (eveningDay: Long, bedMin: Int, wakeMin: Int) -> Unit) {
    val yesterday = Clock.today() - 1
    var day by remember { mutableStateOf(yesterday) }
    var bed by remember { mutableStateOf(23 * 60) }
    var wake by remember { mutableStateOf(7 * 60) }
    val fmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    InkDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajouter une nuit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { day -= 1 }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Soir précédent") }
                    Text("Nuit du " + java.time.LocalDate.ofEpochDay(day).format(fmt), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { if (day < yesterday) day += 1 }, enabled = day < yesterday) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Soir suivant")
                    }
                }
                Text("Couché à", style = MaterialTheme.typography.labelLarge)
                com.somnia.ui.components.TimeStepper(bed, { bed = it }, title = "Couché à")
                Text("Levé à", style = MaterialTheme.typography.labelLarge)
                com.somnia.ui.components.TimeStepper(wake, { wake = it }, title = "Levé à")
                Text("Sans mesure du téléphone : le sommeil est estimé avec votre temps d'endormissement habituel, sans phases.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(day, bed, wake) }) { Text("Ajouter") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
