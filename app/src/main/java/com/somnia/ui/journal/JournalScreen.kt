package com.somnia.ui.journal

import com.somnia.ui.components.SketchCard
import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.game.SleepPose
import com.somnia.domain.game.Sketches
import com.somnia.ui.components.inked
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import com.somnia.ui.components.InkShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkOutlinedButton as OutlinedButton
import com.somnia.ui.components.InkText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.OwnedCreature
import com.somnia.domain.game.BonusKind
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.CreatureProgression
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.game.DreamScoreCalculator
import com.somnia.domain.game.EquippedCreature
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.ProgressBar
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.morning.rarityColor
import com.somnia.ui.theme.SomniaColors
import java.time.format.DateTimeFormatter
import java.util.Locale

fun bonusText(creature: DreamCreature, pct: Int): String =
    if (creature.bonus == BonusKind.STARDUST) "${creature.bonus.symbol} +$pct % de poussière d'étoiles chaque nuit"
    else "${creature.bonus.symbol} ${creature.bonus.label} : +$pct % d'Éclat ${creature.bonus.condition}"

@Composable
fun StardustChip(amount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.background(SomniaColors.SurfaceHigh, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("✦", color = SomniaColors.Gold)
        Spacer(Modifier.width(6.dp))
        Text("$amount", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
    }
}

private enum class JournalView(val label: String) { CREATURES("Créatures"), ADVENTURE("Aventure"), TREASURES("Trésors") }

/** Trois onglets : les créatures et le lit, les histoires en cours, les récompenses. */
@Composable
fun JournalScreen(vm: JournalViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val album by vm.album.collectAsStateWithLifecycle()
    var detailId by remember { mutableStateOf<String?>(null) }
    var pickSlot by remember { mutableStateOf<Int?>(null) }
    var replaceCandidate by remember { mutableStateOf<String?>(null) }
    val full = GridItemSpan(3)

    val pass by vm.pass.collectAsStateWithLifecycle()
    var view by rememberSaveable { mutableStateOf(JournalView.CREATURES) }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            com.somnia.ui.components.ScreenHeader("Carnet des rêves") {
                com.somnia.ui.game.ResourceChip("✦", "${ui.game.stardust}", SomniaColors.Gold)
            }
            val gifts = pass.claimable
            com.somnia.ui.components.SegmentedPills(
                JournalView.entries.map { it to if (it == JournalView.TREASURES && gifts > 0) "${it.label} · $gifts" else it.label }, view, { view = it })
        }
        // Chaque onglet garde sa propre position de défilement.
        androidx.compose.runtime.key(view) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (view) {
        JournalView.CREATURES -> {
        // — Le lit —
        item(span = { full }) {
            SomniaCard {
                val equipped = ui.bed.filterNotNull().map { EquippedCreature(it.creature, it.level) }
                val brumi = CreatureProgression.companionPct(ui.stage)
                val synergy = DreamScoreCalculator.synergyPct(equipped)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        SectionLabel("Mon lit")
                        Text("Les créatures installées ajoutent leur bonus à votre Éclat de rêve, si la nuit remplit leur condition.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    (0 until 3).forEach { slot ->
                        BedSlot(
                            owned = ui.bed[slot],
                            unlocked = slot < ui.slotsUnlocked,
                            lockLevel = CreatureProgression.levelForSlot(slot),
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val o = ui.bed[slot]
                                when {
                                    o != null -> detailId = o.creature.id
                                    slot < ui.slotsUnlocked -> pickSlot = slot
                                }
                            },
                        )
                    }
                }
                ui.bedIdea?.let { idea ->
                    com.somnia.ui.components.InkOutlinedButton(onClick = vm::useBedIdea, modifier = Modifier.fillMaxWidth()) {
                        Text("Composer le lit d'après mes nuits", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon, textAlign = TextAlign.Center)
                    }
                    Text("${idea.names} : environ +${idea.expectedPct} % par nuit, d'après vos ${idea.nights} dernières nuits.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                if (brumi > 0) Text("☾ ${CompanionLogic.NAME} dort avec vous : +$brumi % d'Éclat", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Lavender)
                synergy?.let { (label, pct) -> Text("✧ $label : +$pct % d'Éclat", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Teal) }
                if (ui.game.bestDream > 0) Text("Meilleur Éclat : ${ui.game.bestDream}", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }

        item(span = { full }) { SectionLabel("Créatures du rêve · ${ui.discovered}/${ui.creatures.size} découvertes") }
        items(ui.creatures.sortedBy { it.owned == null }, key = { it.creature.id }) { e -> CreatureTile(e) { detailId = e.creature.id } }

        item(span = { full }) { SectionLabel("Créatures de saison et de pleine lune") }
        items(ui.eventCreatures.sortedBy { it.owned == null }, key = { it.creature.id }) { e -> CreatureTile(e) { detailId = e.creature.id } }

        item(span = { full }) { EventCard(ui) }

        }
        JournalView.ADVENTURE -> {
        item(span = { full }) { AlbumCard(album, onClaim = vm::claimSketches, onOpen = { detailId = it }) }

        item(span = { full }) { MonthSkyCard(vm.skies.collectAsStateWithLifecycle().value) }

        item(span = { full }) { ExpeditionCard(ui.game.expeditionRegion, ui.game.expeditionProgress, ui.stage) }
        item(span = { full }) { SouvenirShelf(com.somnia.domain.game.ExpeditionState(ui.game.expeditionRegion, ui.game.expeditionProgress)) }

        item(span = { full }) {
            SomniaCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CompanionView(ui.stage, ui.mood, Modifier.size(110.dp), outfit = vm.outfit.collectAsStateWithLifecycle().value)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ui.stage.label, style = MaterialTheme.typography.titleLarge)
                        Text(ui.stage.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        Spacer(Modifier.height(8.dp))
                        val next = ui.stage.next
                        if (next != null) {
                            val span = next.careNeeded - ui.stage.careNeeded
                            ProgressBar((ui.game.companionCare - ui.stage.careNeeded) / span.toFloat(), color = SomniaColors.Teal)
                            Text("Prochaine forme : ${next.label} (bonus +${CreatureProgression.companionPct(next)} %)", Modifier.padding(top = 4.dp),
                                style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                        } else {
                            Text("Forme finale atteinte ✧", color = SomniaColors.Gold)
                        }
                    }
                }
                Text(CompanionLogic.message(ui.mood), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }

        item(span = { full }) {
            SomniaCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        SectionLabel("Niveau")
                        Text("${ui.level.level}", style = MaterialTheme.typography.displayMedium, color = SomniaColors.Gold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        SectionLabel("Séries")
                        Text("🔥 ${ui.game.streak}  📅 ${ui.tracking.current}", style = MaterialTheme.typography.headlineMedium)
                        Text("Records : ${ui.game.bestStreak} régulières · ${ui.tracking.best} suivies", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
                ProgressBar(ui.level.xpIntoLevel / ui.level.xpForLevel.toFloat(), color = SomniaColors.Gold)
                Text("${ui.level.xpIntoLevel} / ${ui.level.xpForLevel} XP" +
                    if (ui.slotsUnlocked < 3) " · place de lit suivante au niveau ${CreatureProgression.levelForSlot(ui.slotsUnlocked)}" else "",
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                Text(
                    "🔥 Série régulière : au moins 6 h de sommeil et coucher à ±45 min de l'heure idéale ou de votre heure habituelle. " +
                        "📅 Série de suivi : nuits enregistrées d'affilée.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
                Text(
                    if (ui.freezeAvailable) "🛡 Protection disponible : une nuit ratée cette semaine ne cassera pas votre série."
                    else "🛡 Protection utilisée cette semaine. Elle revient lundi.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
            }
        }

        item(span = { full }) {
            SomniaCard {
                SectionLabel("Défis de la semaine")
                ui.challenges.forEach { cp ->
                    Column(Modifier.padding(vertical = 5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth()) {
                            Text(cp.challenge.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                                color = if (cp.completed) SomniaColors.Teal else SomniaColors.Moon)
                            Text(if (cp.completed) "Réussi" else "+${cp.challenge.xpReward} XP", style = MaterialTheme.typography.labelMedium,
                                color = if (cp.completed) SomniaColors.Teal else SomniaColors.Muted)
                        }
                        Stamps(cp.progress, cp.challenge.target)
                        Text(cp.challenge.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                }
            }
        }

        }
        JournalView.TREASURES -> {
        item(span = { full }) { MoonPassCard(pass, onClaim = vm::claimTier) }

        item(span = { full }) { SectionLabel("Badges · ${ui.badges.count { it.unlocked }}/${ui.badges.size}") }
        items(ui.badges.sortedBy { !it.unlocked }, key = { it.id }) { b ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // Un tampon : plein et cerné une fois gagné, à peine esquissé avant.
                Box(Modifier.size(62.dp).inked(if (b.unlocked) stampColor(b.family) else SomniaColors.Well, 31.dp, border = 2.dp,
                    shadow = if (b.unlocked) 2.dp else 0.dp, line = if (b.unlocked) SomniaColors.Line else SomniaColors.tint(0.2f)), contentAlignment = Alignment.Center) {
                    com.somnia.ui.components.InkSymbol(b.symbol, if (b.unlocked) SomniaColors.Ink else SomniaColors.tint(0.35f), 32.dp)
                }
                Text(b.name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = if (b.unlocked) SomniaColors.Moon else SomniaColors.Muted)
                Text(b.description, style = MaterialTheme.typography.bodySmall.copy(hyphens = androidx.compose.ui.text.style.Hyphens.Auto, localeList = androidx.compose.ui.text.intl.LocaleList("fr")),
                    color = SomniaColors.Muted, textAlign = TextAlign.Center)
            }
        }
        }
        }
    }
        }
    }

    // Fiche d'une créature
    detailId?.let { id ->
        val entry = (ui.creatures + ui.eventCreatures).firstOrNull { it.creature.id == id }
        if (entry != null) CreatureDialog(
            entry = entry,
            stardust = ui.game.stardust,
            canEquip = ui.slotsUnlocked > 0,
            onDismiss = { detailId = null; vm.clearMessage() },
            onLevelUp = { vm.levelUp(id) },
            onEquip = {
                val free = (0 until ui.slotsUnlocked).firstOrNull { ui.bed[it] == null }
                if (free != null) vm.equip(id, free) else { replaceCandidate = id; pickSlot = REPLACE }
                detailId = null
            },
            onUnequip = { vm.unequip(id); detailId = null },
            message = message,
            sketches = album.of(id),
        )
    }

    // Choix d'une créature pour une place libre, ou de la place à remplacer
    pickSlot?.let { slot ->
        if (slot == REPLACE) {
            val candidate = replaceCandidate
            AlertDialog(
                onDismissRequest = { pickSlot = null },
                title = { Text("Le lit est plein") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Quelle créature doit retourner au carnet ?")
                        ui.bed.forEachIndexed { i, o ->
                            if (o != null && i < ui.slotsUnlocked) OutlinedButton(
                                onClick = { candidate?.let { vm.equip(it, i) }; pickSlot = null },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Remplacer ${o.creature.name}") }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { pickSlot = null }) { Text("Annuler") } },
            )
        } else {
            val candidates = ui.owned.filter { it.slot == null }.sortedByDescending { it.bonusPct }
            AlertDialog(
                onDismissRequest = { pickSlot = null },
                title = { Text("Installer dans le lit") },
                text = {
                    if (candidates.isEmpty()) Text("Aucune créature disponible. Dormez bien : elles viendront vous rendre visite !")
                    else Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        candidates.forEach { o ->
                            Row(
                                Modifier.fillMaxWidth().background(SomniaColors.SurfaceHigh, InkShape(16.dp))
                                    .clickable { vm.equip(o.creature.id, slot); pickSlot = null }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CreatureView(o.creature, Modifier.size(48.dp), animated = false)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text("${o.creature.name} · niv. ${o.level}", style = MaterialTheme.typography.titleSmall)
                                    Text(bonusText(o.creature, o.bonusPct), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { pickSlot = null }) { Text("Fermer") } },
            )
        }
    }
}

private const val REPLACE = -100

@Composable
private fun BedSlot(owned: OwnedCreature?, unlocked: Boolean, lockLevel: Int, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .inked(SomniaColors.SurfaceHigh, 20.dp, border = 2.dp)
            .clickable(enabled = unlocked, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            owned != null -> {
                CreatureView(owned.creature, Modifier.fillMaxWidth().aspectRatio(1f), level = owned.level)
                Text(owned.creature.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                if (owned.stars > 0) Text("★".repeat(owned.stars), style = MaterialTheme.typography.labelSmall, color = SomniaColors.Gold)
                Text("niv. ${owned.level} · ${owned.creature.bonus.symbol} +${owned.bonusPct} %",
                    style = MaterialTheme.typography.labelSmall, color = SomniaColors.Gold)
            }
            unlocked -> {
                Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Text("+", style = MaterialTheme.typography.displayMedium, color = SomniaColors.Muted)
                }
                com.somnia.ui.components.FitText("Installer", MaterialTheme.typography.labelSmall, SomniaColors.Muted, Modifier.padding(horizontal = 4.dp))
                Text(" ", style = MaterialTheme.typography.labelSmall)
            }
            else -> {
                Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
                    Text("🔒", style = MaterialTheme.typography.titleLarge)
                }
                Text("Niveau $lockLevel", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                Text(" ", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun CreatureTile(e: CreatureEntry, onClick: () -> Unit) {
    val found = e.count > 0
    val rarity = rarityColor(e.creature.rarity)
    Column(
        Modifier
            .inked(if (found) SomniaColors.PanelTop else SomniaColors.SurfaceHigh, 18.dp, border = 2.dp, shadow = if (found) 3.dp else 0.dp,
                line = if (found) SomniaColors.Line else SomniaColors.Disabled)
            .clickable(enabled = found, onClick = onClick).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(if (found) Modifier.cardBackdrop(e.creature.type, e.creature.rarity) else Modifier) {
            CreatureView(e.creature, Modifier.padding(4.dp).fillMaxWidth().aspectRatio(1f), animated = false, silhouette = !found, level = e.owned?.level ?: 1)
            e.owned?.let { o -> com.somnia.ui.game.LevelBadge(o.level, Modifier.align(Alignment.BottomEnd), size = 24.dp) }
            if (e.owned?.slot != null) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).inked(SomniaColors.PanelTop, 11.dp, border = 1.5.dp), contentAlignment = Alignment.Center) {
                com.somnia.ui.components.InkSymbol("🛏", SomniaColors.Moon, 14.dp)
            }
        }
        com.somnia.ui.components.FitText(if (found) e.creature.name else "???", MaterialTheme.typography.titleSmall, SomniaColors.Moon)
        e.owned?.let { o ->
            Text(com.somnia.domain.game.CreatureStars.display(o.stars), style = MaterialTheme.typography.labelSmall,
                color = if (o.stars > 0) SomniaColors.Gold else SomniaColors.Muted.copy(alpha = 0.5f))
        }
        Text(
            when {
                e.owned != null -> e.creature.rarity.label
                e.creature.eventId == "pleinelune" -> "Pleine lune"
                e.creature.eventId != null -> "Saison"
                else -> e.creature.type.label
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (found) rarity else SomniaColors.Muted, textAlign = TextAlign.Center,
        )
    }
}

/** Fond de carte : ciel selon le type de sommeil, petite colline, et rayons pour les créatures les plus rares. */
@Composable
private fun Modifier.cardBackdrop(type: com.somnia.domain.sleep.SleepType, rarity: com.somnia.domain.game.Rarity): Modifier {
    val day = SomniaColors.light
    fun pick(light: Long, dark: Long) = androidx.compose.ui.graphics.Color(if (day) light else dark)
    val sky = when (type) {
        com.somnia.domain.sleep.SleepType.LIGHT -> pick(0xFFC5E0E8, 0xFF3A5D66)
        com.somnia.domain.sleep.SleepType.DEEP -> pick(0xFF9FBDD3, 0xFF2B4A63)
        com.somnia.domain.sleep.SleepType.RESTLESS -> pick(0xFFF3C9A6, 0xFF6B4A38)
    }
    val hill = lerp(sky, if (day) androidx.compose.ui.graphics.Color(0xFF7FA45C) else androidx.compose.ui.graphics.Color(0xFF16302C), 0.38f)
    val ray = androidx.compose.ui.graphics.Color.White.copy(alpha = if (day) 0.34f else 0.10f)
    val rays = rarity.ordinal >= com.somnia.domain.game.Rarity.EPIC.ordinal
    return clip(com.somnia.ui.components.InkShape(13.dp)).drawBehind {
        drawRect(sky)
        val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height * 0.55f)
        if (rays) for (i in 0 until 10) drawArc(ray, i * 36f, 16f, true, c - androidx.compose.ui.geometry.Offset(size.width, size.width),
            androidx.compose.ui.geometry.Size(size.width * 2, size.width * 2))
        drawOval(hill, androidx.compose.ui.geometry.Offset(-size.width * 0.25f, size.height * 0.74f), androidx.compose.ui.geometry.Size(size.width * 1.5f, size.height * 0.7f))
    }
}

@Composable
private fun CreatureDialog(
    entry: CreatureEntry, stardust: Int, canEquip: Boolean, message: String?, sketches: List<com.somnia.domain.game.Sketch>,
    onDismiss: () -> Unit, onLevelUp: () -> Unit, onEquip: () -> Unit, onUnequip: () -> Unit,
) {
    val c = entry.creature
    val o = entry.owned
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { CreatureView(c, Modifier.size(120.dp), level = o?.level ?: 1) },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (o != null) "${c.name} · niv. ${o.level}" else c.name)
                o?.let { CreatureProgression.formName(it.level) }?.let {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = SomniaColors.Gold)
                }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${c.type.label} · ${c.rarity.label}", color = rarityColor(c.rarity))
                Text(c.lore)
                if (o != null) {
                    Text("Croquis · ${sketches.size}/${SleepPose.entries.size}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleSmall)
                    SleepPose.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { p -> SketchCard(c, p, sketches.firstOrNull { it.pose == p }?.count ?: 0, Modifier.weight(1f)) }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(bonusText(c, o.bonusPct), color = SomniaColors.Gold)
                    if (o.level < 5) Text("Au niveau 5, ${c.name} prend sa forme éveillée ; au niveau 10, sa forme astrale.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (!o.maxed) Text("Niveau ${o.level + 1} : +${CreatureProgression.bonusPct(c, o.level + 1)} %",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    ProgressBar(o.level / CreatureProgression.MAX_LEVEL.toFloat(), color = SomniaColors.Gold)
                    Spacer(Modifier.height(4.dp))
                    Text(com.somnia.domain.game.CreatureStars.display(o.stars), style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold)
                    val need = o.shardsNeeded
                    if (need != null) {
                        ProgressBar(o.shards / need.toFloat(), color = SomniaColors.Gold)
                        Text("Doublons : ${o.shards} / $need vers ★${o.stars + 1} · chaque étoile ajoute +${CreatureProgression.bonusPct(c, 1, 1) - CreatureProgression.bonusPct(c, 1, 0)} % au bonus",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    } else {
                        Text("5 étoiles : constellation complète ✯ Les doublons suivants deviennent de la poussière.",
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold)
                    }
                    Text("Rencontrée ${o.count} fois", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    if (!o.maxed) com.somnia.ui.game.GameButton(
                        "Améliorer · ✦ ${o.upgradeCost}", onClick = onLevelUp, enabled = stardust >= o.upgradeCost,
                        modifier = Modifier.fillMaxWidth(), color = SomniaColors.Gold, height = 48.dp,
                    ) else Text("Niveau maximum ✧", color = SomniaColors.Gold)
                    if (o.slot != null) OutlinedButton(onClick = onUnequip, modifier = Modifier.fillMaxWidth()) { Text("Retirer du lit") }
                    else if (canEquip) OutlinedButton(onClick = onEquip, modifier = Modifier.fillMaxWidth()) { Text("Installer dans le lit") }
                    message?.let { Text(it, color = SomniaColors.Teal, style = MaterialTheme.typography.bodySmall) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } },
    )
}

/** L'album des croquis : rang d'observation et dernières poses dessinées. */
@Composable
private fun AlbumCard(album: JournalViewModel.AlbumUi, onClaim: () -> Unit, onOpen: (String) -> Unit) {
    val rank = Sketches.rank(album.count)
    val next = Sketches.next(album.count)
    SomniaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Album des croquis")
                Text(rank?.title ?: "Première page", style = MaterialTheme.typography.titleLarge)
            }
            Text("${album.count}/${Sketches.total}", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Muted)
        }
        if (album.sketches.isEmpty()) Text("Chaque visiteur est dessiné dans sa façon de dormir. Votre premier croquis arrive après une nuit de 3 h ou plus.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val last = album.sketches.take(3)
            last.forEach { s ->
                val c = DreamCreatureCatalog.byId(s.creatureId)
                if (c != null) SketchCard(c, s.pose, s.count, Modifier.weight(1f).clickable { onOpen(c.id) }, title = c.name)
            }
            repeat(3 - last.size) { Spacer(Modifier.weight(1f)) }
        }
        if (next != null) {
            val from = rank?.needed ?: 0
            ProgressBar((album.count - from) / (next.needed - from).toFloat(), color = SomniaColors.Teal)
            Text("Encore ${next.needed - album.count} pour le rang « ${next.title} » · +${next.stardust} ✦. Plus l'Éclat est haut, plus les poses rares se montrent.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        if (album.claimable.isNotEmpty()) com.somnia.ui.game.GameButton(
            "Prendre · +${album.claimable.sumOf { it.stardust }} ✦", onClick = onClaim, color = SomniaColors.Gold, height = 46.dp, modifier = Modifier.fillMaxWidth())
    }
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

@Composable
private fun MoonPassCard(p: JournalViewModel.PassUi, onClaim: (com.somnia.domain.game.PassTier) -> Unit) {
    val tiers = com.somnia.domain.game.MoonPass.tiers
    val max = tiers.last().required
    var open by remember { mutableStateOf(false) }
    val claimable = p.claimable
    SomniaCard(accent = SomniaColors.Lavender) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Pass lunaire · ${p.name}")
                Text("🌙 ${p.moons.coerceAtMost(max)} / $max lunes", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
            }
            Text("${p.daysLeft} j restants", style = MaterialTheme.typography.labelMedium, color = SomniaColors.Muted)
        }
        // Barre de progression avec les paliers
        com.somnia.ui.game.GameGauge((p.moons.toFloat() / max).coerceIn(0f, 1f), color = SomniaColors.Gold)
        Text("Nuit enregistrée +2 · couché à l'heure +1 · score ≥ 75 +1 · chaque quête +1 · coffre +2. Nouvelle saison chaque mois.",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        if (claimable > 0) Text("🎁 $claimable récompense${if (claimable > 1) "s" else ""} à récupérer !",
            style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
        TextButton(onClick = { open = !open }) { Text(if (open) "Masquer les paliers ▲" else "Voir les paliers ▼") }
        if (open) tiers.forEach { t ->
            val reached = p.moons >= t.required
            val claimed = t.index in p.claimed
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).background(
                        if (claimed) SomniaColors.Teal.copy(alpha = 0.3f) else if (reached) SomniaColors.Gold.copy(alpha = 0.3f) else SomniaColors.tint(0.08f),
                        androidx.compose.foundation.shape.CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) { Text("${t.index}", style = MaterialTheme.typography.titleSmall, color = if (reached) SomniaColors.Moon else SomniaColors.Muted) }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(t.label + if (t.index == 10) " · grand coffre" else "", style = MaterialTheme.typography.titleSmall,
                        color = if (reached) SomniaColors.Moon else SomniaColors.Muted)
                    Text("${t.required} lunes", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                when {
                    claimed -> Text("✓", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Teal)
                    reached -> com.somnia.ui.game.GameButton("Prendre", onClick = { onClaim(t) }, color = SomniaColors.Gold, height = 38.dp,
                        modifier = Modifier.width(100.dp))
                    else -> Text("🔒", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun EventCard(ui: JournalUi) {
    val active = ui.activeEvent
    if (active != null) {
        val accent = Color(active.accent)
        Column(
            Modifier.fillMaxWidth()
                .inked(lerp(SomniaColors.Panel, accent, 0.28f), 24.dp, shadow = 4.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SectionLabel("Événement en cours")
            Text("${active.symbol} ${active.name}", style = MaterialTheme.typography.titleLarge, color = SomniaColors.readable(accent))
            Text(active.description, style = MaterialTheme.typography.bodySmall)
            Text("Jusqu'au ${active.endDate(java.time.LocalDate.now()).format(dayFormat)} · créatures exclusives et bonus ×2 dans le lit",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.eventCreatures.filter { it.creature.eventId == active.id }.forEach {
                    CreatureView(it.creature, Modifier.size(56.dp), silhouette = it.count == 0)
                }
            }
        }
    } else ui.nextEvent?.let { next ->
        SomniaCard {
            SectionLabel("Prochain événement")
            Text("${next.symbol} ${next.name} · dans ${ui.daysToNextEvent} jour${if (ui.daysToNextEvent > 1) "s" else ""}",
                style = MaterialTheme.typography.titleMedium, color = SomniaColors.readable(Color(next.accent)))
            Text(next.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
    }
}


@Composable
private fun ExpeditionCard(regionIndex: Int, progress: Int, stage: com.somnia.domain.game.CompanionStage) {
    var picked by remember { mutableStateOf<Int?>(null) }
    var reading by remember { mutableStateOf(false) }
    val regions = com.somnia.domain.game.Expedition.regions
    val current = regions.getOrNull(regionIndex)
    SomniaCard(accent = current?.let { Color(it.accent) } ?: SomniaColors.Gold) {
        SectionLabel("Expédition onirique")
        DreamMap(regionIndex, progress, stage, onRegion = { picked = it })
        if (current != null) {
            Text(current.name, style = MaterialTheme.typography.titleLarge, color = SomniaColors.readable(Color(current.accent)))
            Text(current.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            com.somnia.ui.game.GameGauge(progress / current.steps.toFloat(), color = Color(current.accent))
            Text("$progress / ${current.steps} étapes · chaque vraie nuit fait avancer Brumi, la régularité et un bon score plus vite",
                style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        } else {
            Text("Voyages libres", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold)
            com.somnia.ui.game.GameGauge(progress / com.somnia.domain.game.Expedition.FREE_ROAM_STEPS.toFloat())
            Text("Brumi garde le Phare de la Lune. Toutes les ${com.somnia.domain.game.Expedition.FREE_ROAM_STEPS} étapes : +${com.somnia.domain.game.Expedition.FREE_ROAM_STARDUST} ✦",
                style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        }
        if (regionIndex > 0) OutlinedButton(onClick = { reading = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Lire l'histoire de Brumi (${minOf(regionIndex, regions.size)} chapitre${if (regionIndex > 1) "s" else ""})")
        }
    }
    picked?.let { i ->
        val r = regions[i]
        val done = i < regionIndex
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text(if (done) r.chapterTitle else if (i == regionIndex) r.name else "Terre inconnue") },
            text = {
                Text(if (done) r.chapter else if (i == regionIndex) "${r.description}\n\n$progress / ${r.steps} étapes. À l'arrivée : un chapitre et +${r.rewardStardust} ✦."
                    else "Brumi n'est pas encore allé jusque-là. La carte se dessinera nuit après nuit.")
            },
            confirmButton = { TextButton(onClick = { picked = null }) { Text("Fermer") } },
        )
    }
    if (reading) {
        AlertDialog(
            onDismissRequest = { reading = false },
            title = { Text("L'histoire de Brumi") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    regions.take(regionIndex).forEach { r ->
                        Text(r.chapterTitle, style = MaterialTheme.typography.titleMedium, color = SomniaColors.readable(Color(r.accent)))
                        Text(r.chapter)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { reading = false }) { Text("Fermer") } },
        )
    }
}

/** Couleur du tampon selon la famille du badge. */
private fun stampColor(f: com.somnia.domain.game.BadgeFamily): androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color(when (f) {
    com.somnia.domain.game.BadgeFamily.NIGHTS -> 0xFFF0C25E
    com.somnia.domain.game.BadgeFamily.SLEEP -> 0xFF8FBAD0
    com.somnia.domain.game.BadgeFamily.CREATURES -> 0xFF9CCB9A
    com.somnia.domain.game.BadgeFamily.JOURNEY -> 0xFFE8955A
    com.somnia.domain.game.BadgeFamily.SEASONS -> 0xFFE3A79A
})

/** Carte à tampons : une case par nuit à réussir. */
@Composable
private fun Stamps(done: Int, target: Int) {
    Row(Modifier.clearAndSetSemantics { contentDescription = "$done sur $target" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(target) { i ->
            val on = i < done
            Box(
                Modifier.size(32.dp).graphicsLayer { rotationZ = if (on) (i * 37 % 23) - 11f else 0f }
                    .inked(if (on) SomniaColors.TealFill else SomniaColors.Well, 16.dp, border = if (on) 2.dp else 1.5.dp,
                        line = if (on) SomniaColors.Line else SomniaColors.tint(0.25f)),
                contentAlignment = Alignment.Center,
            ) { if (on) com.somnia.ui.components.InkSymbol("🌙", SomniaColors.Ink, 18.dp) }
        }
    }
}
