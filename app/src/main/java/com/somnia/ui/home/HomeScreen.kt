package com.somnia.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.sleep.SleepScoreCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.tracking.SleepTrackingService
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.somnia.domain.game.CreatureProgression
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.GameHud
import com.somnia.ui.game.RoomScene
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.ProgressBar
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StatItem
import com.somnia.ui.components.TimeStepper
import com.somnia.ui.permissions.PermissionStatus
import com.somnia.ui.theme.SomniaColors
import java.time.LocalTime

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onSettings: () -> Unit,
    onOpenTip: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenRoom: () -> Unit,
    onOpenRitual: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val bed by vm.bed.collectAsStateWithLifecycle()
    val event by vm.event.collectAsStateWithLifecycle()
    val room by vm.room.collectAsStateWithLifecycle()
    val lightDone by vm.morningLightDone.collectAsStateWithLifecycle()
    val nowMin = com.somnia.data.repository.Clock.minuteOfDay(System.currentTimeMillis())
    val sinceWake = com.somnia.domain.sleep.TimeMath.normalize(nowMin - ui.profile.targetWakeMin)
    val context = LocalContext.current
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshUsageEstimate() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        GameHud(ui.level, ui.game.streak, ui.game.stardust, ui.stage, ui.mood, trackingStreak = ui.trackingStreak, onSettings = onSettings,
            outfit = room?.layout?.get(com.somnia.domain.game.DecorSlot.BRUMI)?.id)

        event?.let { e ->
            val accent = Color(e.accent)
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.35f), SomniaColors.Surface)), RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenJournal)
                    .padding(16.dp),
            ) {
                Text("${e.symbol} ${e.name}", style = MaterialTheme.typography.titleMedium, color = accent)
                Text("Créatures de saison et poussière d'étoiles ×${e.stardustMultiplier}".replace(".0", ""),
                    style = MaterialTheme.typography.bodySmall)
            }
        }

        // La chambre : Brumi et les créatures installées dans le lit
        RoomScene(
            ui.stage, ui.mood, bed, CreatureProgression.bedSlots(ui.level.level),
            layout = room?.layout ?: com.somnia.domain.game.DecorCatalog.layout(emptyMap()),
            wakeMin = ui.profile.targetWakeMin,
            bedMin = ui.idealBed,
            debtMin = ui.debt?.debtMin ?: 0,
            onClick = onOpenRoom,
            onBrumiTouched = vm::brumiTouched,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${greeting()} · ${ui.stage.label}", style = MaterialTheme.typography.titleMedium)
            Text(CompanionLogic.message(ui.mood), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            Text(
                if (bed.isEmpty()) "Touchez la chambre pour la décorer, et installez des créatures depuis le Carnet."
                else "Dans le lit : " + bed.joinToString(" · ") { "${it.creature.name} ${it.creature.bonus.symbol}+${it.bonusPct} %" },
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Lavender,
            )
        }

        // Le soir (de 3 h avant le coucher idéal à 4 h après) ou pendant le suivi, l'essentiel remonte en haut.
        val trackingLive by com.somnia.tracking.TrackingState.status.collectAsStateWithLifecycle()
        val evening = trackingLive.running ||
            com.somnia.domain.sleep.TimeMath.diff(nowMin, ui.idealBed) in -180..240
        val tonightBlock: @Composable () -> Unit = {
            // Ce soir
            SomniaCard {
                SectionLabel("Ce soir")
                Text("Coucher idéal", color = SomniaColors.Muted)
                Text(TimeMath.format(ui.idealBed), style = MaterialTheme.typography.displayLarge, color = SomniaColors.Lavender)
                Text(
                    "Pour ${ui.options.firstOrNull { it.ideal }?.cycles ?: 5} cycles de ~${ui.profile.cycleMin} min, " +
                        "en comptant ${ui.profile.latencyMin} min pour vous endormir.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ui.options.filter { !it.ideal && it.recommended }.forEach {
                        Text("ou ${TimeMath.format(it.bedtimeMin)} (${it.cycles} cycles)", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
            }

            SomniaCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionLabel(if (ui.alarmTonight) "Réveil demain" else "Pas de réveil demain")
                        Text(
                            if (ui.profile.smartAlarmEnabled) "Sonne en sommeil léger, dans les ${ui.profile.smartWindowMin} min avant"
                            else "Sonne à l'heure exacte",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                        )
                    }
                    Switch(ui.alarmTonight, vm::setAlarmTonight)
                }
                if (ui.alarmTonight) {
                    TimeStepper(ui.profile.targetWakeMin, { vm.setWakeTime(it) }, Modifier.align(Alignment.CenterHorizontally), step = 5)
                }
                // Réveil réellement programmé pour la nuit en cours (suivi lancé, même automatiquement).
                val live by com.somnia.tracking.TrackingState.status.collectAsStateWithLifecycle()
                if (live.running && live.napMinutes == null) {
                    val at = live.alarmAt
                    Text(
                        if (at == null) "🔕 Suivi en cours : aucun réveil programmé cette nuit."
                        else "⏰ Suivi en cours : réveil programmé à ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(at))}" +
                            if (ui.profile.smartAlarmEnabled) " (peut sonner jusqu'à ${ui.profile.smartWindowMin} min avant, en sommeil léger)." else ".",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold,
                    )
                }
                if (ui.alarmTonight) {
                    if (!PermissionStatus.notifications(context) || !PermissionStatus.exactAlarms(context)) {
                        Text("⚠ Autorisez les notifications et les alarmes exactes dans les réglages pour que le réveil sonne.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Awake)
                    }
                }
            }

            SomniaCard(Modifier.clickable(onClick = onOpenRitual), accent = SomniaColors.Teal) {
                val moon = com.somnia.domain.sleep.MoonPhase.fraction(System.currentTimeMillis())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionLabel("Rituel du soir · 3 min")
                        Text("Préparer la chambre, respirer avec Brumi, choisir un son d'endormissement.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        Text("${com.somnia.domain.sleep.MoonPhase.name(moon)} ce soir", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Gold)
                    }
                    Text("›", style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Teal)
                }
            }

            val trackingStatus by com.somnia.tracking.TrackingState.status.collectAsStateWithLifecycle()
            GameButton(
                if (trackingStatus.running) "Afficher l'écran de nuit" else "Commencer ma nuit",
                onClick = { SleepTrackingService.start(context, vm.nextAlarmAt()) },
                modifier = Modifier.fillMaxWidth(),
                height = 64.dp,
                leading = "☾",
            )
            Text("Posez le téléphone sur le matelas, près de l'oreiller, puis éteignez l'écran. Branchez-le si possible.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)

        }
        if (evening) tonightBlock()

        // Ressenti de la nuit dernière, s'il n'a pas été noté (alimente « Ce qui vous réussit »).
        ui.lastNight?.takeIf {
            it.morningRating == null && !it.isNap &&
                com.somnia.data.repository.Clock.nightDay(it.startTime) == com.somnia.data.repository.Clock.today() - 1 &&
                java.time.LocalTime.now().hour in 5..15
        }?.let { n ->
            SomniaCard(accent = SomniaColors.Gold) {
                SectionLabel("Comment vous sentez-vous ce matin ?")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("😫", "😕", "😐", "🙂", "😄").forEachIndexed { i, emoji ->
                        OutlinedButton(
                            onClick = { vm.rateLastNight(n.id, i + 1) },
                            modifier = Modifier.size(54.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        ) { Text(emoji, style = MaterialTheme.typography.titleLarge) }
                    }
                }
                Text("Quelques matins notés et Somnia saura quelle durée vous réussit vraiment.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }

        // Roue des rêves (après une nuit enregistrée)
        val wheel by vm.wheelAvailable.collectAsStateWithLifecycle()
        com.somnia.ui.game.DreamWheelCard(wheel, onSpin = vm::spinWheel)

        // Quêtes du jour
        val quests by vm.quests.collectAsStateWithLifecycle()
        QuestsCard(quests, onClaim = vm::claimQuest, onChest = vm::openChest)

        // Soirée exceptionnelle (2 par semaine)
        val excDays by vm.exceptionalDays.collectAsStateWithLifecycle()
        val excTonight = vm.tonight() in excDays
        val excUsed = vm.exceptionalUsedThisWeek(excDays)
        var confirmExc by remember { mutableStateOf(false) }
        SomniaCard(accent = if (excTonight) SomniaColors.Gold else SomniaColors.Lavender) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SectionLabel(if (excTonight) "✦ Soirée exceptionnelle ce soir" else "Soirée exceptionnelle")
                    Text(
                        if (excTonight) "Profitez ! Pas de rappel, pas de réveil imposé ; votre nuit, même décalée, ne pénalise ni la régularité ni la série."
                        else "Concert, voyage, soirée… Déclarez-la : votre sommeil décalé ne cassera ni la série ni la régularité. " +
                            "${com.somnia.domain.game.EXCEPTIONAL_NIGHTS_PER_WEEK - excUsed} restante(s) cette semaine.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                    )
                }
            }
            if (excTonight) {
                TextButton(onClick = { vm.setExceptionalTonight(false) }) { Text("Annuler la soirée exceptionnelle") }
            } else {
                OutlinedButton(
                    onClick = { confirmExc = true },
                    enabled = excUsed < com.somnia.domain.game.EXCEPTIONAL_NIGHTS_PER_WEEK,
                ) { Text("Cette nuit, je veille") }
            }
        }
        if (confirmExc) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirmExc = false },
                title = { Text("Soirée exceptionnelle ?") },
                text = {
                    Text("Pour cette nuit : rappels et suivi automatique coupés, pas de réveil imposé. " +
                        "Quand vous dormirez (même à 7 h), la nuit comptera pour ce soir, sans pénalité de régularité, " +
                        "et votre série sera mise en pause plutôt que cassée. Les récompenses du sommeil restent acquises.")
                },
                confirmButton = { TextButton(onClick = { confirmExc = false; vm.setExceptionalTonight(true) }) { Text("C'est parti") } },
                dismissButton = { TextButton(onClick = { confirmExc = false }) { Text("Annuler") } },
            )
        }

        // Défi lumière du matin (dans les 3 h après le lever)
        if (sinceWake in 0..180) {
            SomniaCard(accent = SomniaColors.Gold) {
                SectionLabel("Défi du matin · lumière du jour")
                Text(
                    "Sortir ou s'installer près d'une fenêtre 10 à 20 min dans l'heure qui suit le lever aide l'horloge interne : " +
                        "on s'endort plus facilement le soir.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
                if (lightDone) Text("☀ Défi accompli aujourd'hui : +15 ✦", color = SomniaColors.Gold, style = MaterialTheme.typography.titleSmall)
                else GameButton("J'ai pris la lumière", onClick = vm::confirmMorningLight, leading = "☀", color = SomniaColors.Gold,
                    height = 46.dp, modifier = Modifier.fillMaxWidth())
            }
        }

        // Dette de sommeil
        ui.debt?.takeIf { it.debtMin >= 60 }?.let { d ->
            SomniaCard(accent = SomniaColors.Awake) {
                SectionLabel("Dette de sommeil · 7 derniers jours")
                Text(TimeMath.formatDuration(d.debtMin), style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Awake)
                if (d.suggestionMin > 0) Text(
                    "Ce soir, couchez-vous ${d.suggestionMin} min plus tôt (vers ${TimeMath.format(ui.idealBed - d.suggestionMin)}). " +
                        "On rattrape en douceur, sur plusieurs soirs : une grasse matinée dérègle l'horloge.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
        }

        // Estimation de secours
        val usageAccess by vm.usageAccess.collectAsStateWithLifecycle()
        val lastNightMissing = ui.lastNight?.let { com.somnia.data.repository.Clock.nightDay(it.startTime) < com.somnia.data.repository.Clock.today() - 1 } ?: true
        if (!usageAccess && lastNightMissing && java.time.LocalTime.now().hour in 5..19) {
            SomniaCard {
                SectionLabel("Nuit non suivie ?")
                Text("Somnia peut estimer une nuit oubliée d'après l'usage du téléphone (dernier et premier déverrouillage), " +
                    "si vous lui donnez accès aux données d'utilisation. Sinon, ajoutez-la à la main dans Historique.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(com.somnia.ui.permissions.PermissionIntents.usage().addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Autoriser les données d'utilisation") }
            }
        }
        ui.usageEstimate?.let { e ->
            SomniaCard {
                SectionLabel("Nuit non suivie ?")
                Text("D'après l'usage du téléphone, vous auriez dormi de ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(e.sleepStart))} " +
                    "à ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(e.wakeTime))}.")
                Text("Estimation sans phases de sommeil.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                OutlinedButton(onClick = vm::acceptUsageEstimate) { Text("Enregistrer cette nuit") }
            }
        }

        if (!evening) tonightBlock()

        SomniaCard(accent = SomniaColors.Gold) {
            SectionLabel("Sieste")
            Text("Réveil avant le sommeil profond, pour éviter de se lever groggy. Les siestes ne comptent pas dans vos nuits.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(20, 30).forEach { m ->
                    GameButton("$m min", onClick = { SleepTrackingService.startNap(context, m) }, color = SomniaColors.Gold,
                        height = 44.dp, leading = "☀", modifier = Modifier.weight(1f))
                }
            }
        }

        ui.lastNight?.let { n ->
            SomniaCard {
                SectionLabel("Dernière nuit")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatItem("Score", "${n.score}", color = SomniaColors.Lavender)
                    StatItem("Sommeil", TimeMath.formatDuration(n.totalSleepMin))
                    StatItem("Profond", TimeMath.formatDuration(n.deepMin))
                }
                Text(SleepScoreCalculator.label(n.score), color = SomniaColors.Muted)
            }
        }

        SomniaCard(Modifier.clickable(onClick = onOpenTip)) {
            SectionLabel("Conseil du jour · ${ui.tip.category}")
            Text(ui.tip.title, style = MaterialTheme.typography.titleMedium)
            Text(ui.tip.body, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, maxLines = 3)
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Bonjour"
    in 12..17 -> "Bon après-midi"
    else -> "Bonsoir"
}

@Composable
private fun QuestsCard(
    q: HomeViewModel.QuestsUi,
    onClaim: (com.somnia.domain.game.QuestKind) -> Unit,
    onChest: () -> Unit,
) {
    if (q.rows.isEmpty()) return
    SomniaCard(accent = SomniaColors.Lavender) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Quêtes du jour", Modifier.weight(1f))
            Text("${q.rows.count { it.claimed }}/${q.rows.size}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
        }
        q.rows.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(r.kind.emoji, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.kind.title, style = MaterialTheme.typography.titleSmall,
                        color = if (r.claimed) SomniaColors.Muted else MaterialTheme.colorScheme.onSurface)
                    Text(r.kind.hint, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                when {
                    r.claimed -> Text("✓", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Teal)
                    r.done -> GameButton("+${r.kind.reward} ✦", onClick = { onClaim(r.kind) }, color = SomniaColors.Gold, height = 40.dp,
                        modifier = Modifier.padding(start = 8.dp).width(92.dp))
                    else -> Text("${r.kind.reward} ✦", style = MaterialTheme.typography.labelLarge, color = SomniaColors.Muted)
                }
            }
        }
        if (q.allClaimed) {
            if (q.chestClaimed) Text("🎁 Coffre ouvert · à demain pour de nouvelles quêtes !", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold)
            else GameButton("Ouvrir le coffre : +${com.somnia.domain.game.DailyQuests.CHEST_STARDUST} ✦ · +${com.somnia.domain.game.DailyQuests.CHEST_XP} XP",
                onClick = onChest, leading = "🎁", color = SomniaColors.Gold, height = 46.dp, modifier = Modifier.fillMaxWidth())
        } else {
            Text("Validez les 3 quêtes pour ouvrir le coffre du jour 🎁", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
    }
}
