package com.somnia.ui.home

import com.somnia.ui.components.inked
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.Clock
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CreatureProgression
import com.somnia.domain.game.DecorSlot
import com.somnia.domain.game.EXCEPTIONAL_NIGHTS_PER_WEEK
import com.somnia.domain.game.Unlock
import com.somnia.domain.sleep.TimeMath
import com.somnia.tracking.SleepTrackingService
import com.somnia.tracking.TrackingState
import com.somnia.ui.components.pressable
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.GameHud
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay
import java.time.LocalTime

private enum class Sheet { QUESTS, WHEEL, TEA, TRACKS, JOURNAL, NAP }

/**
 * L'accueil est un lieu, pas une liste : Brumi et ses amis dans le pré des songes, des boutons
 * ronds autour, et le panneau « Dormir » en bas. Le détail s'ouvre dans des feuilles.
 */
@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onSettings: () -> Unit,
    onOpenTip: () -> Unit,
    onOpenJournal: () -> Unit,
    onOpenRoom: () -> Unit,
    onOpenRitual: () -> Unit,
    onShore: (Float) -> Unit = {},
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val bed by vm.bed.collectAsStateWithLifecycle()
    val event by vm.event.collectAsStateWithLifecycle()
    val room by vm.room.collectAsStateWithLifecycle()
    val lightDone by vm.morningLightDone.collectAsStateWithLifecycle()
    val quests by vm.quests.collectAsStateWithLifecycle()
    val tea by vm.tea.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val wheel by vm.wheelAvailable.collectAsStateWithLifecycle()
    val trackingLive by TrackingState.status.collectAsStateWithLifecycle()
    val excDays by vm.exceptionalDays.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Compte à rebours et ciel suivent l'heure même si l'app reste ouverte.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000L - System.currentTimeMillis() % 60_000L); now = System.currentTimeMillis() } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { now = System.currentTimeMillis(); vm.refreshUsageEstimate() }
    val nowMin = Clock.minuteOfDay(now)

    val compact = com.somnia.ui.components.isCompact()
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var confirmExc by remember { mutableStateOf(false) }
    val excTonight = vm.tonight() in excDays
    val excUsed = vm.exceptionalUsedThisWeek(excDays)

    val toRate = unratedNight(ui) != null
    val toLight = !lightDone && morningLightTime(ui)
    val notes = listOf(toRate, toLight, ui.usageEstimate != null).count { it }
    val questsReady = quests.rows.count { it.done && !it.claimed } + if (quests.allClaimed && !quests.chestClaimed) 1 else 0

    // Entre 5 h et midi, la nuit est finie et la suivante est encore loin.
    val eveningOpen = nowMin >= 12 * 60 || nowMin < 5 * 60
    fun open(u: Unlock) = unlocked?.contains(u) == true
    val left = listOfNotNull(
        RoundAction("📜", "Quêtes", questsReady.badge()) { sheet = Sheet.QUESTS },
        RoundAction("💌", "Pour vous", notes.badge()) { sheet = Sheet.JOURNAL },
        RoundAction("🫖", "Tisane", tea.basket(now).values.sum().takeIf { it >= 6 }?.badge()) { vm.openTea(); sheet = Sheet.TEA }.takeIf { open(Unlock.TEA) },
        RoundAction("🏞️", "Décor", onClick = onOpenRoom),
    )
    val right = listOfNotNull(
        RoundAction("🐾", "Traces", if (tracks.followed != null && eveningOpen) "ON" else null) { vm.openTracks(); sheet = Sheet.TRACKS }.takeIf { open(Unlock.TRACKS) },
        RoundAction("🌙", "Rituel", onClick = onOpenRitual),
        RoundAction("☀️", "Sieste") { sheet = Sheet.NAP },
        RoundAction("👁", "Je veille", if (excTonight) "ON" else null) { if (excTonight) vm.setExceptionalTonight(false) else confirmExc = true },
    )

    Column(Modifier.fillMaxSize()) {
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val viewport = maxHeight
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            HomeStage(
                viewport,
                top = {
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameHud(ui.level, ui.game.streak, ui.game.stardust, ui.stage, ui.mood, trackingStreak = ui.trackingStreak,
                            onSettings = onSettings, outfit = room?.layout?.get(DecorSlot.BRUMI)?.id)
                        // Une seule annonce à la fois, la plus utile maintenant.
                        val debt = ui.debt?.debtMin ?: 0
                        when {
                            wheel -> Ribbon("🎡", "La roue des rêves vous attend", SomniaColors.Gold) { sheet = Sheet.WHEEL }
                            toRate -> Ribbon("🙂", "Comment vous sentez-vous ce matin ?", SomniaColors.Gold) { sheet = Sheet.JOURNAL }
                            toLight -> Ribbon("☀️", "Défi du matin : prenez la lumière", SomniaColors.Gold) { sheet = Sheet.JOURNAL }
                            ui.usageEstimate != null -> Ribbon("🌙", "Une nuit non suivie à enregistrer ?", SomniaColors.Lavender) { sheet = Sheet.JOURNAL }
                            debt >= 60 && !SomniaColors.light -> Ribbon("💤", "Dette de sommeil : ${TimeMath.formatDuration(debt)}", SomniaColors.Awake) { sheet = Sheet.JOURNAL }
                            else -> event?.let { e ->
                                Ribbon(e.symbol, "${e.name} · ✦ ×${e.stardustMultiplier}".replace(".0", ""), SomniaColors.readable(Color(e.accent)), onOpenJournal)
                            }
                        }
                    }
                },
                scene = {
                    MeadowScene(
                        stage = ui.stage, mood = ui.mood, friends = bed, slotsUnlocked = CreatureProgression.bedSlots(ui.level.level),
                        outfit = room?.layout?.get(DecorSlot.BRUMI)?.id,
                        nowMin = nowMin, wakeMin = ui.profile.targetWakeMin, bedMin = ui.idealBed, debtMin = ui.debt?.debtMin ?: 0,
                        greeting = if (compact) "${greeting()} !" else "${greeting()} ! ${CompanionLogic.message(ui.mood, ui.debt?.debtMin ?: 0)}",
                        landscape = com.somnia.ui.game.Landscape.of(room?.layout?.get(DecorSlot.LANDSCAPE)?.id),
                        onShore = { if (scroll.value == 0) onShore(it) },
                        left = left, right = right, onFriends = onOpenJournal, onBrumiTouched = vm::brumiTouched,
                        lurking = if (eveningOpen && open(Unlock.TRACKS)) tracks.tracks.firstOrNull { it.creature.id == tracks.followed }?.creature else null,
                        eventId = event?.id,
                        onLurking = { vm.openTracks(); sheet = Sheet.TRACKS },
                    )
                },
                bottom = {
                    Column(Modifier.padding(horizontal = 14.dp).padding(bottom = 8.dp)) {
                        SleepPanel(
                            ui = ui, nowMin = nowMin, trackingLive = trackingLive,
                            onAlarmToggle = vm::setAlarmTonight,
                            onWakeChange = { vm.setWakeTime(it) },
                        )
                    }
                },
            )
        }
    }
    // Hors du défilement : toujours à portée de pouce, même avec un avertissement affiché.
    GameButton(
        when {
            trackingLive.running -> "Afficher l'écran de nuit"
            // Petit écran : le panneau du réveil peut être sous le pli, l'heure reste visible ici.
            compact && ui.alarmTonight -> "Dormir · réveil ${TimeMath.format(ui.profile.targetWakeMin)}"
            else -> "Dormir"
        },
        onClick = { SleepTrackingService.start(context, vm.nextAlarmAt()) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 6.dp), height = 62.dp, leading = "☾",
    )
    }

    when (sheet) {
        Sheet.QUESTS -> HomeSheet({ sheet = null }) { QuestsCard(quests, onClaim = vm::claimQuest, onChest = vm::openChest) }
        Sheet.TEA -> HomeSheet({ sheet = null }) {
            TeaRoom(tea, now, vm.tonight(), afterNoon = eveningOpen, onCollect = vm::collectTea, onBrew = vm::brewTea)
        }
        Sheet.TRACKS -> HomeSheet({ sheet = null }) { TracksSheet(tracks, open = eveningOpen, onFollow = vm::followTrack) }
        Sheet.WHEEL -> HomeSheet({ sheet = null }) { com.somnia.ui.game.DreamWheelCard(wheel, onSpin = vm::spinWheel) }
        Sheet.JOURNAL -> HomeSheet({ sheet = null }) { DayJournal(vm, ui, onOpenTip = { sheet = null; onOpenTip() }) }
        Sheet.NAP -> NapSheet(onDismiss = { sheet = null }, onStart = { m -> sheet = null; SleepTrackingService.startNap(context, m) })
        null -> Unit
    }

    if (confirmExc) {
        val possible = excUsed < EXCEPTIONAL_NIGHTS_PER_WEEK
        AlertDialog(
            onDismissRequest = { confirmExc = false },
            title = { Text("Soirée exceptionnelle ?") },
            text = {
                Text(if (possible) "Pour cette nuit : rappels et suivi automatique coupés, pas de réveil imposé. " +
                    "Quand vous dormirez (même à 7 h), la nuit comptera pour ce soir, sans pénalité de régularité, " +
                    "et votre série sera mise en pause plutôt que cassée. Les récompenses du sommeil restent acquises.\n\n" +
                    "Reste cette semaine : ${EXCEPTIONAL_NIGHTS_PER_WEEK - excUsed}."
                else "Vos $EXCEPTIONAL_NIGHTS_PER_WEEK soirées exceptionnelles de la semaine sont déjà utilisées. Elles reviennent lundi.")
            },
            confirmButton = {
                TextButton(onClick = { confirmExc = false; if (possible) vm.setExceptionalTonight(true) }) { Text(if (possible) "C'est parti" else "Compris") }
            },
            dismissButton = { if (possible) TextButton(onClick = { confirmExc = false }) { Text("Annuler") } },
        )
    }
}

private fun Int.badge(): String? = if (this > 0) "$this" else null

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Bonjour"
    in 12..17 -> "Bon après-midi"
    else -> "Bonsoir"
}

/** Haut et bas prennent leur taille ; la scène occupe le reste. Si l'écran est trop court, la page défile. */
@Composable
private fun HomeStage(viewport: Dp, top: @Composable () -> Unit, scene: @Composable () -> Unit, bottom: @Composable () -> Unit) {
    Layout(contents = listOf(top, scene, bottom)) { (t, s, b), c ->
        val loose = c.copy(minHeight = 0)
        val tp = t.map { it.measure(loose) }
        val bp = b.map { it.measure(loose) }
        val used = tp.sumOf { it.height } + bp.sumOf { it.height }
        val h = (viewport.roundToPx() - used).coerceAtLeast(300.dp.roundToPx())
        val sp = s.map { it.measure(c.copy(minHeight = h, maxHeight = h)) }
        layout(c.maxWidth, used + h) {
            var y = 0
            for (p in tp + sp + bp) { p.placeRelative(0, y); y += p.height }
        }
    }
}

@Composable
private fun Ribbon(icon: String, text: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().pressable(onClick = onClick).inked(SomniaColors.PanelTop, 18.dp, shadow = 3.dp).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        com.somnia.ui.components.InkSymbol(icon, color, 22.dp)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = color)
        Text("›", style = MaterialTheme.typography.titleLarge, color = color)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SomniaColors.Night, contentColor = SomniaColors.Moon) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 20.dp)) { content() }
    }
}
