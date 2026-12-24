package com.somnia.ui.home

import com.somnia.ui.components.InkShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkOutlinedButton as OutlinedButton
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.db.SleepSessionEntity
import com.somnia.data.repository.Clock
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.pressable
import com.somnia.ui.game.GameButton
import com.somnia.ui.theme.SomniaColors

/** Nuit dernière restée sans ressenti ce matin. */
internal fun unratedNight(ui: HomeUi): SleepSessionEntity? = ui.lastNight?.takeIf {
    it.morningRating == null && !it.isNap && Clock.nightDay(it.startTime) == Clock.today() - 1 &&
        java.time.LocalTime.now().hour in 5..15
}

/** Le lever date de moins de 3 h : c'est l'heure du défi lumière. */
internal fun morningLightTime(ui: HomeUi): Boolean =
    TimeMath.normalize(Clock.minuteOfDay(System.currentTimeMillis()) - ui.profile.targetWakeMin) in 0..180

/** « Pour vous » : ressenti du matin, défi lumière, dette, nuit oubliée, dernière nuit et conseil du jour. */
@Composable
internal fun DayJournal(vm: HomeViewModel, ui: HomeUi, onOpenTip: () -> Unit) {
    val context = LocalContext.current
    val lightDone by vm.morningLightDone.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        unratedNight(ui)?.let { n ->
            SomniaCard(accent = SomniaColors.Gold) {
                SectionLabel("Comment vous sentez-vous ce matin ?")
                com.somnia.ui.components.EmojiRating(null, onRate = { vm.rateLastNight(n.id, it) })
                Text("Quelques matins notés et Somnia saura quelle durée vous réussit vraiment.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }

        // Défi lumière du matin (dans les 3 h après le lever)
        if (morningLightTime(ui)) {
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

        ui.lastNight?.let { n -> LastNightCard(n) }

        SomniaCard(Modifier.pressable(onClick = onOpenTip), accent = SomniaColors.Teal) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("Conseil du jour", Modifier.weight(1f))
                com.somnia.ui.components.Pill(ui.tip.category, SomniaColors.Teal)
            }
            Text(ui.tip.title, style = MaterialTheme.typography.titleMedium)
            Text(ui.tip.body, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, maxLines = 3)
        }
    }
}

@Composable
internal fun QuestsCard(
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
                    .background(if (r.done && !r.claimed) SomniaColors.Gold.copy(alpha = 0.10f) else SomniaColors.tint(0.08f), InkShape(16.dp))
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
