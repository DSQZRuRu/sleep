package com.somnia.ui.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpen: (Long) -> Unit, onOpenRecap: (Int) -> Unit, onOpenDreams: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            var adding by remember { mutableStateOf(false) }
            com.somnia.ui.components.ScreenHeader("Vos nuits", "Tendances, records et calendrier") {
                com.somnia.ui.components.ChipButton("+ Nuit", onClick = { adding = true })
            }
            if (adding) AddNightDialog(onDismiss = { adding = false }) { day, bed, wake ->
                adding = false
                vm.addManualNight(day, bed, wake)
            }
        }
        val st = ui.stats
        if (ui.sessions.isNotEmpty()) item {
            com.somnia.ui.components.SegmentedPills(listOf(7 to "7 jours", 30 to "30 jours", 90 to "3 mois"), ui.period, vm::setPeriod)
            st?.let {
                Text("${it.nightsCount} nuit${if (it.nightsCount > 1) "s" else ""} suivie${if (it.nightsCount > 1) "s" else ""} sur ${it.days} · tendances comparées aux ${it.days} jours d'avant",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }
        if (st != null && ui.sessions.isNotEmpty()) {
            com.somnia.domain.game.SleepTitles.pick(st)?.let { title ->
                item {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val label = when (ui.period) { 7 -> "7 derniers jours"; 30 -> "30 derniers jours"; else -> "3 derniers mois" }
                    SomniaCard(accent = SomniaColors.Gold) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(title.emoji, style = MaterialTheme.typography.displaySmall)
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                SectionLabel("Votre titre · $label")
                                Text(title.name, style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold)
                                Text(title.reason, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                            }
                        }
                        TextButton(onClick = {
                            val text = com.somnia.domain.game.SleepTitles.shareText(st, title, label)
                            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(android.content.Intent.EXTRA_TEXT, text)
                            runCatching { ctx.startActivity(android.content.Intent.createChooser(send, "Partager mon sommeil")) }
                        }) { Text("↗ Partager mon bilan") }
                    }
                }
            }
            item {
                val dur: (Int) -> String = { TimeMath.formatDuration(it) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Sommeil moyen", st.avgSleep, dur, Modifier.weight(1f).fillMaxHeight(), deltaFormat = { "$it min" })
                        KpiTile("Score moyen", st.avgScore, { "$it" }, Modifier.weight(1f).fillMaxHeight(), color = SomniaColors.Lavender)
                    }
                    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Régularité", st.regularity, { "$it/100" }, Modifier.weight(1f).fillMaxHeight(), color = SomniaColors.Teal)
                        KpiTile("Endormissement", st.latency, { "$it min" }, Modifier.weight(1f).fillMaxHeight(), higherIsBetter = false, deltaFormat = { "$it min" })
                    }
                    Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        KpiTile("Sommeil profond", st.deepPct, { "$it %" }, Modifier.weight(1f).fillMaxHeight(), color = SomniaColors.Light, deltaFormat = { "$it pts" })
                        KpiTile("Nuits 7–9 h", com.somnia.domain.sleep.Kpi(st.inRangePct, null), { "$it %" }, Modifier.weight(1f).fillMaxHeight(), color = SomniaColors.Teal)
                    }
                    KpiTile("Ressenti au réveil", st.rating, { "${it / 10},${it % 10}/5" }, Modifier.fillMaxWidth(), color = SomniaColors.Gold,
                        deltaFormat = { "${it / 10},${it % 10}" })
                }
            }
            val weekly = st.days > 31
            item {
                SomniaCard {
                    SectionLabel(if (weekly) "Durée · moyenne par semaine" else "Durée de sommeil")
                    DurationChart(st.points, st.avgSleep.value, weekly)
                }
            }
            item {
                SomniaCard {
                    SectionLabel("Horaires · du coucher au lever")
                    ScheduleChart(st.points, ui.idealBed, ui.targetWake, weekly)
                    Text(
                        "Coucher moyen ${st.meanBed?.let(TimeMath::format) ?: "—"} · lever moyen ${st.meanWake?.let(TimeMath::format) ?: "—"}. " +
                            "Des barres bien alignées = une horloge interne stable.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                    )
                }
            }
            item {
                SomniaCard {
                    SectionLabel("Évolution du score")
                    ScoreChart(st.points, weekly)
                }
            }
            item { NeedCard(ui.need, ui.ratedNights) }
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
            if (ui.best != null) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ui.best?.let { RecordCard("🏆 Meilleure nuit", it, SomniaColors.Gold, Modifier.weight(1f)) { onOpen(it.id) } }
                    ui.worst?.let { RecordCard("🌧 Nuit difficile", it, SomniaColors.Awake, Modifier.weight(1f)) { onOpen(it.id) } }
                }
            }
        }
        if (ui.sessions.isNotEmpty()) item {
            SomniaCard {
                SectionLabel("Calendrier du sommeil")
                SleepCalendar(ui.sessions, onOpen)
            }
        }
        if (ui.sessions.isNotEmpty()) item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.somnia.ui.game.GameButton(
                    "Bilan hebdo", onClick = { onOpenRecap(0) }, leading = "✦",
                    height = 46.dp, color = SomniaColors.Teal, modifier = Modifier.weight(1f),
                )
                com.somnia.ui.game.GameButton(
                    "Rêves", onClick = onOpenDreams, leading = "☾",
                    height = 46.dp, color = SomniaColors.Lavender, modifier = Modifier.weight(0.6f),
                )
            }
        }
        ui.jetlag?.let { j ->
            item {
                SomniaCard(accent = if (j.minutes >= 60) SomniaColors.Awake else SomniaColors.Teal) {
                    SectionLabel("Jet lag social · 14 derniers jours")
                    Text(if (j.minutes < 5) "Aucun décalage" else TimeMath.formatDuration(j.minutes),
                        style = MaterialTheme.typography.headlineMedium, color = if (j.minutes >= 60) SomniaColors.Awake else SomniaColors.Teal)
                    Text(
                        "Milieu du sommeil : ${TimeMath.format(j.weekdayMid)} en semaine, ${TimeMath.format(j.weekendMid)} le week-end. " +
                            if (j.minutes >= 60) "Un écart d'une heure ou plus agit comme un petit décalage horaire chaque lundi : essayez de garder le lever du week-end proche de celui de la semaine."
                            else "Vos horaires restent stables entre semaine et week-end : excellent pour l'horloge interne.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                    )
                }
            }
        }
        if (ui.sessions.isEmpty()) {
            item {
                SomniaCard(accent = SomniaColors.Lavender) {
                    SectionLabel("Tout commence ce soir")
                    Text("Aucune nuit pour l'instant", style = MaterialTheme.typography.titleLarge)
                    Text("Dès demain matin, vous verrez ici votre durée de sommeil, vos horaires et votre score. " +
                        "Les tendances et ce qui vous réussit apparaissent après quelques nuits.",
                        style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted)
                    Text("Vous avez dormi sans Somnia ? Ajoutez la nuit avec « + Nuit ».",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Lavender)
                }
            }
        }
        if (ui.sessions.isNotEmpty()) item { SectionLabel("Toutes les nuits") }
        items(ui.sessions, key = { it.id }) { s ->
            SomniaCard(Modifier.clickable { onOpen(s.id) }) {
                Text(nightTitle(s).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatItem("Score", "${s.score}", color = SomniaColors.Lavender)
                    StatItem("Sommeil", TimeMath.formatDuration(s.totalSleepMin))
                    StatItem("Horaires", "${TimeMath.format(Clock.minuteOfDay(s.startTime))}–${TimeMath.format(Clock.minuteOfDay(s.wakeTime))}")
                }
                if (!s.hasStages) Text(
                    if (s.source == com.somnia.data.db.SessionSource.MANUAL) "Ajoutée à la main" else "Estimée via l'usage du téléphone",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
        }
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
    LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }
    val s = ui.session

    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
            Text(SleepScoreCalculator.label(s.score), color = SomniaColors.Muted)
        }
        if (ui.stages.isNotEmpty()) {
            SomniaCard {
                SectionLabel("Phases estimées")
                Hypnogram(ui.stages, startLabel = TimeMath.format(Clock.minuteOfDay(s.startTime)),
                    endLabel = TimeMath.format(Clock.minuteOfDay(s.endTime ?: s.wakeTime)))
                StageLegend()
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

    if (confirm) {
        AlertDialog(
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
    AlertDialog(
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
