package com.somnia.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.domain.game.BonusKind
import com.somnia.domain.game.DecorCatalog
import com.somnia.domain.game.DecorItem
import com.somnia.domain.game.DecorSlot
import com.somnia.domain.sleep.MoonPhase
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.ResourceChip
import com.somnia.ui.game.RoomScene
import com.somnia.ui.theme.SomniaColors

fun decorBonusText(item: DecorItem): String? {
    val b = item.bonus ?: return null
    return if (b == BonusKind.STARDUST) "${b.symbol} +${item.bonusPct} % de poussière d'étoiles"
    else "${b.symbol} +${item.bonusPct} % d'Éclat ${b.condition}"
}

/** Décorer le paysage de l'accueil et la chambre de Brumi avec la poussière d'étoiles. */
@Composable
fun RoomScreen(vm: RoomViewModel, onBack: () -> Unit, onManageBed: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val slot by vm.slot.collectAsStateWithLifecycle()
    val preview by vm.preview.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val layout = ui.room.layout + (preview?.let { mapOf(it.slot to it) } ?: emptyMap())
    val now = System.currentTimeMillis()
    val moon = MoonPhase.fraction(now)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text("Décoration", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            ResourceChip("✦", "${ui.stardust}", SomniaColors.Gold)
        }
        if (slot == DecorSlot.LANDSCAPE) androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(28.dp)).border(2.dp, SomniaColors.tint(0.2f), RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            com.somnia.ui.game.DreamScape(
                com.somnia.domain.sleep.DayCycle.weights(com.somnia.data.repository.Clock.minuteOfDay(now), ui.wakeMin, ui.bedMin),
                com.somnia.ui.game.Landscape.of(layout[DecorSlot.LANDSCAPE]?.id), Modifier.matchParentSize(),
            )
            com.somnia.ui.components.CompanionView(ui.stage, ui.mood, Modifier.padding(bottom = 16.dp).fillMaxWidth(0.36f).aspectRatio(1f),
                outfit = layout[DecorSlot.BRUMI]?.id)
        } else RoomScene(ui.stage, ui.mood, ui.bed, ui.slotsUnlocked, layout = layout, wakeMin = ui.wakeMin, bedMin = ui.bedMin)
        if (slot != DecorSlot.LANDSCAPE) {
            val phase = com.somnia.domain.sleep.DayCycle.phase(com.somnia.data.repository.Clock.minuteOfDay(now), ui.wakeMin, ui.bedMin)
            Text(
                "${phase.label} dans la chambre · ${MoonPhase.name(moon)} ce soir" + (MoonPhase.daysToFullMoon(now).let { d ->
                    if (d == 0) " · Opaline pourrait vous rendre visite !" else " · pleine lune dans $d jour${if (d > 1) "s" else ""}"
                }),
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
            )
        }
        preview?.let { Text("Aperçu : ${it.name}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Lavender) }
        OutlinedButton(onClick = onManageBed, modifier = Modifier.fillMaxWidth()) { Text("Gérer les créatures du lit") }

        // Offre du jour
        val today = com.somnia.data.repository.Clock.today()
        val deal = com.somnia.domain.game.DailyDeal.itemFor(today)
        val dealPrice = com.somnia.domain.game.DailyDeal.price(deal, today)
        if (!ui.room.owns(deal)) {
            Row(
                Modifier.fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(Color(0x66FFD98A), SomniaColors.PanelTop)), RoundedCornerShape(22.dp))
                    .border(2.dp, SomniaColors.Gold, RoundedCornerShape(22.dp))
                    .clickable { vm.selectSlot(deal.slot); vm.preview(deal) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("🏷 Offre du jour · −${com.somnia.domain.game.DailyDeal.DISCOUNT_PCT} %", style = MaterialTheme.typography.labelLarge, color = SomniaColors.Gold)
                    Text("${deal.name} · ${deal.slot.label}", style = MaterialTheme.typography.titleMedium)
                    Text("Change chaque jour à minuit", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("✦ ${deal.price}", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
                    Text("✦ $dealPrice", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold)
                }
            }
        }

        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DecorSlot.entries.forEach { s -> FilterChip(selected = slot == s, onClick = { vm.selectSlot(s) }, label = { Text(s.label) }) }
        }
        message?.let { Text(it, color = SomniaColors.Teal, style = MaterialTheme.typography.bodySmall) }

        DecorCatalog.ofSlot(slot).forEach { item ->
            val owned = ui.room.owns(item)
            val installed = ui.room.layout[item.slot]?.id == item.id
            val selected = preview?.id == item.id
            val price = com.somnia.domain.game.DailyDeal.price(item, today)
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(SomniaColors.PanelTop, SomniaColors.Panel)), shape)
                    .border(if (selected || installed) 2.dp else 1.dp,
                        if (installed) SomniaColors.Teal else if (selected) SomniaColors.Lavender else SomniaColors.tint(0.2f), shape)
                    .clickable { vm.preview(item) }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            installed -> "Installé"
                            owned -> "Possédé"
                            else -> if (price < item.price) "🏷 ✦ $price" else "✦ $price"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (installed) SomniaColors.Teal else if (owned) SomniaColors.Muted else SomniaColors.Gold,
                    )
                }
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                decorBonusText(item)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Gold) }
                if (selected && !installed) {
                    GameButton(
                        if (owned) "Installer" else "Acheter · ✦ $price",
                        onClick = { vm.place(item) },
                        enabled = owned || ui.stardust >= price,
                        color = if (owned) SomniaColors.Lavender else SomniaColors.Gold,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        SomniaCard {
            SectionLabel("Bon à savoir")
            Text("Les bonus du décor sont modestes et, comme ceux des créatures, ne comptent que si la nuit remplit leur condition.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
    }
}
