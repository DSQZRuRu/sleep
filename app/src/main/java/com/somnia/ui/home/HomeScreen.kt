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
import androidx.compose.foundation.border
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
import com.somnia.ui.components.pressable
import com.somnia.ui.components.StatItem
import com.somnia.ui.components.TimeStepper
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

        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 4.dp)) {
            Text(greeting(), style = MaterialTheme.typography.headlineMedium)
            Text(CompanionLogic.message(ui.mood), style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Muted)
        }

        event?.let { e ->
            val accent = Color(e.accent)
            Row(
                Modifier.fillMaxWidth()
                    .pressable(onClick = onOpenJournal)
                    .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.32f), Color(0xE6141A36))), RoundedCornerShape(22.dp))
                    .border(1.dp, Brush.horizontalGradient(listOf(accent.copy(alpha = 0.6f), Color.Transparent)), RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(e.symbol, style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(e.name, style = MaterialTheme.typography.titleMedium, color = accent)
                    Text("Événement · créatures de saison", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                com.somnia.ui.components.Pill("✦ ×${e.stardustMultiplier}".replace(".0", ""), SomniaColors.Gold)
            }
        }

        // Le soir (de 3 h avant le coucher idéal à 4 h après) ou pendant le suivi, l'essentiel remonte en haut.
        val trackingLive by com.somnia.tracking.TrackingState.status.collectAsStateWithLifecycle()
        val evening = trackingLive.running ||
            com.somnia.domain.sleep.TimeMath.diff(nowMin, ui.idealBed) in -180..240
        val tonightBlock: @Composable () -> Unit = {
            NightHero(
                ui = ui,
                nowMin = nowMin,
                trackingLive = trackingLive,
                onAlarmToggle = vm::setAlarmTonight,
                onWakeChange = { vm.setWakeTime(it) },
                onStart = { SleepTrackingService.start(context, vm.nextAlarmAt()) },
            )
        }

        // La chambre : Brumi et les créatures installées dans le lit
        val roomBlock: @Composable () -> Unit = {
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
                Text("Brumi · ${ui.stage.label}", style = MaterialTheme.typography.titleSmall)
                Text(
                    if (bed.isEmpty()) "Touchez la chambre pour la décorer, et installez des créatures depuis le Carnet."
                    else "Dans le lit : " + bed.joinToString(" · ") { "${it.creature.name} ${it.creature.bonus.symbol}+${it.bonusPct} %" },
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Lavender,
                )
            }
        }

        // Soirée exceptionnelle (2 par semaine)
        val excDays by vm.exceptionalDays.collectAsStateWithLifecycle()
        val excTonight = vm.tonight() in excDays
        val excUsed = vm.exceptionalUsedThisWeek(excDays)
        var confirmExc by remember { mutableStateOf(false) }

        if (evening) tonightBlock() else roomBlock()

        // Ressenti de la nuit dernière, s'il n'a pas été noté (alimente « Ce qui vous réussit »).
        ui.lastNight?.takeIf {
            it.morningRating == null && !it.isNap &&
                com.somnia.data.repository.Clock.nightDay(it.startTime) == com.somnia.data.repository.Clock.today() - 1 &&
                java.time.LocalTime.now().hour in 5..15
        }?.let { n ->
            SomniaCard(accent = SomniaColors.Gold) {
                SectionLabel("Comment vous sentez-vous ce matin ?")
                com.somnia.ui.components.EmojiRating(null, onRate = { vm.rateLastNight(n.id, it) })
                Text("Quelques matins notés et Somnia saura quelle durée vous réussit vraiment.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }

        // Roue des rêves (après une nuit enregistrée)
        val wheel by vm.wheelAvailable.collectAsStateWithLifecycle()
        com.somnia.ui.game.DreamWheelCard(wheel, onSpin = vm::spinWheel)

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
                    "si vous lui donnez accès aux données d'utilisation. Sinon, ajoutez-la à la main dans Stats.",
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

        // Raccourcis : rituel, sieste, soirée exceptionnelle, chambre
        var napSheet by remember { mutableStateOf(false) }
        QuickActions(
            excTonight = excTonight,
            excLeft = com.somnia.domain.game.EXCEPTIONAL_NIGHTS_PER_WEEK - excUsed,
            moonName = com.somnia.domain.sleep.MoonPhase.name(com.somnia.domain.sleep.MoonPhase.fraction(System.currentTimeMillis())),
            onRitual = onOpenRitual,
            onNap = { napSheet = true },
            onExceptional = { if (excTonight) vm.setExceptionalTonight(false) else if (excUsed < com.somnia.domain.game.EXCEPTIONAL_NIGHTS_PER_WEEK) confirmExc = true },
            onRoom = onOpenRoom,
        )
        if (napSheet) NapSheet(onDismiss = { napSheet = false }, onStart = { m -> napSheet = false; SleepTrackingService.startNap(context, m) })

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

        if (evening) roomBlock() else tonightBlock()

        // Quêtes du jour
        val quests by vm.quests.collectAsStateWithLifecycle()
        QuestsCard(quests, onClaim = vm::claimQuest, onChest = vm::openChest)

        ui.lastNight?.let { n -> LastNightCard(n) }

        SomniaCard(Modifier.pressable(onClick = onOpenTip), accent = SomniaColors.Teal) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Conseil du jour", Modifier.weight(1f))
                com.somnia.ui.components.Pill(ui.tip.category, SomniaColors.Teal)
            }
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
        com.somnia.ui.game.GameGauge(q.rows.count { it.claimed } / q.rows.size.toFloat(), height = 8.dp)
        val compact = com.somnia.ui.components.isCompact()
        q.rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth()
                    .background(if (r.done && !r.claimed) SomniaColors.Gold.copy(alpha = 0.10f) else Color(0x14FFFFFF), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(r.kind.emoji, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(end = 10.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.kind.title, style = MaterialTheme.typography.titleSmall,
                        color = if (r.claimed) SomniaColors.Muted else MaterialTheme.colorScheme.onSurface)
                    Text(r.kind.hint, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (compact && r.done && !r.claimed) GameButton("+${r.kind.reward} ✦", onClick = { onClaim(r.kind) },
                        color = SomniaColors.Gold, height = 40.dp, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
                }
                when {
                    r.claimed -> Text("✓", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Teal)
                    r.done && compact -> Unit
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
