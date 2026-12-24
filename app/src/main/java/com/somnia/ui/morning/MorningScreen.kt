package com.somnia.ui.morning

import com.somnia.ui.components.InkShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.key
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.zIndex
import com.somnia.data.repository.OwnedCreature
import com.somnia.data.repository.StoredRewards
import com.somnia.ui.home.WalkField
import com.somnia.ui.home.Walker
import com.somnia.ui.home.WanderingFriend
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import com.somnia.ui.components.inked
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkOutlinedButton as OutlinedButton
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somnia.data.repository.hasStages
import com.somnia.domain.game.CompanionLogic
import com.somnia.domain.game.DreamCreature
import com.somnia.domain.game.Rarity
import com.somnia.domain.game.XpCalculator
import com.somnia.domain.sleep.SleepScoreCalculator
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.CompanionView
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.SparkleBurst
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.ProgressBar
import com.somnia.ui.components.ScoreRing
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.StatItem
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay

/** Révélation animée des récompenses de la nuit, étape par étape. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun MorningScreen(vm: MorningViewModel, sky: Map<com.somnia.domain.sleep.DayPhase, Float>, onDone: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val session = ui.session
    val rewards = ui.rewards
    var phase by remember { mutableIntStateOf(0) }
    val scoreAnim = remember { Animatable(0f) }
    val xpAnim = remember { Animatable(0f) }
    var burst by remember { mutableIntStateOf(0) }
    var skipped by remember { mutableIntStateOf(0) }

    LaunchedEffect(session?.id, rewards, ui.earlierSleepFrom, skipped) {
        if (session == null || ui.earlierSleepFrom != null) return@LaunchedEffect
        if (skipped > 0) {
            // « Tout afficher » : chaque animation va directement à son état final.
            scoreAnim.snapTo(session.score.toFloat())
            rewards?.let { r -> XpCalculator.levelFor(r.totalXpAfter).let { xpAnim.snapTo(it.xpIntoLevel / it.xpForLevel.toFloat()) } }
            phase = 7
            return@LaunchedEffect
        }
        delay(300)
        phase = 1
        burst++
        scoreAnim.animateTo(session.score.toFloat(), tween(1400, easing = FastOutSlowInEasing))
        phase = 2; delay(500)
        // Les visiteurs d'abord : ils entrent dans le paysage pendant que leurs noms s'affichent.
        phase = 3; delay(600 + (rewards?.creatures?.size ?: 0) * 350L)
        phase = 4
        if (rewards != null) {
            val before = XpCalculator.levelFor(rewards.totalXpAfter - rewards.xpTotal)
            xpAnim.snapTo(before.xpIntoLevel / before.xpForLevel.toFloat())
            delay(500)
            val after = XpCalculator.levelFor(rewards.totalXpAfter)
            if (rewards.levelAfter > rewards.levelBefore) {
                xpAnim.animateTo(1f, tween(700)); xpAnim.snapTo(0f)
            }
            xpAnim.animateTo(after.xpIntoLevel / after.xpForLevel.toFloat(), tween(900))
        }
        phase = 6
        if (rewards != null && (rewards.levelAfter > rewards.levelBefore || rewards.stageAfter != rewards.stageBefore ||
                rewards.badges.isNotEmpty() || rewards.starUps.isNotEmpty())) burst++
        delay(400)
        phase = 7
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
        if (session == null) return@Column
        MorningScene(ui, sky, ring = phase >= 1, verdict = phase >= 2, score = { scoreAnim.value.toInt() }, visitors = phase >= 3)
        Column(
            Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp).then(if (phase < 7) Modifier.navigationBarsPadding() else Modifier),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {

        // Avant la révélation : la nuit a-t-elle commencé avant le lancement du suivi ?
        ui.earlierSleepFrom?.let { from ->
            val fromText = TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(from))
            val launchText = TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(session.startTime))
            val extra = ((session.startTime - from) / 60_000L).toInt()
            SomniaCard(accent = SomniaColors.Lavender) {
                SectionLabel("Petite question avant vos récompenses")
                Text("Vous dormiez déjà avant de lancer la nuit ?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Votre téléphone n'a pas été utilisé de $fromText jusqu'à un court réveil juste avant le lancement du suivi, à $launchText. " +
                        "Si vous dormiez pendant ce temps, Somnia ajoute ces ${TimeMath.formatDuration(extra)} à votre nuit " +
                        "(comptées en sommeil estimé, sans phases détaillées) avant de calculer score et récompenses.",
                    style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                )
                GameButton(
                    "Oui, je dormais depuis $fromText", onClick = { vm.answerEarlierSleep(true) },
                    enabled = !ui.resolving, leading = "☾", modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { vm.answerEarlierSleep(false) }, enabled = !ui.resolving, modifier = Modifier.fillMaxWidth(),
                ) { Text("Non, j'étais éveillé") }
            }
            return@Column
        }

        AnimatedVisibility(phase >= 2, enter = fadeIn() + slideInVertically { it / 3 }) {
            SomniaCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatItem("Sommeil", TimeMath.formatDuration(session.totalSleepMin))
                    if (session.hasStages) {
                        StatItem("Profond", TimeMath.formatDuration(session.deepMin), color = SomniaColors.Lavender)
                        StatItem("Endormi en", "${session.latencyMin} min")
                    } else {
                        StatItem("Mesure", "Durée seule")
                    }
                }
                if (session.hasStages) com.somnia.ui.components.StageBar(session.lightMin, session.deepMin, session.awakeMin)
                if (session.exceptional) Note("✦ Soirée exceptionnelle : série en pause, aucune pénalité de régularité.", SomniaColors.Gold)
                if (session.autoStarted) Note("☾ Suivie automatiquement, dès que vous avez lâché le téléphone.")
                if (ui.riseTrimmed) session.endTime?.let {
                    Note("⏰ Nuit terminée à ${TimeMath.format(com.somnia.data.repository.Clock.minuteOfDay(it))} : le téléphone est resté seul sur le lit ensuite. " +
                        "Vous dormiez encore ? Corrigez les heures depuis Stats, en ouvrant cette nuit.")
                }
                if (ui.lostMin >= 5) Note("⚠ Le téléphone a coupé le suivi pendant ${TimeMath.formatDuration(ui.lostMin)} : ces minutes sont estimées. " +
                    "Dans les réglages, activez « Batterie sans restriction » pour l'éviter.", SomniaColors.Awake)
                if (session.snoreMinutes > 0) Note("Sons réguliers (ronflements probables) : ${session.snoreMinutes} min")
                if (ui.phoneNotOnBed) Note("Le capteur n'a presque rien senti : la nuit est comptée en durée seulement. " +
                    "Posez le téléphone sur le matelas, près de l'oreiller, pour voir vos phases.", SomniaColors.Awake)
                if (ui.phoneNotOnBed) {
                    var testPose by remember { mutableStateOf(false) }
                    com.somnia.ui.components.ChipButton("Tester la pose", onClick = { testPose = true })
                    if (testPose) com.somnia.ui.components.PoseTestDialog { testPose = false }
                }
            }
        }

        if (rewards != null) {
            AnimatedVisibility(phase >= 3, enter = fadeIn() + slideInVertically { it / 3 }) {
                if (rewards.creatures.isNotEmpty()) SomniaCard(accent = SomniaColors.Teal) {
                    SectionLabel(if (rewards.creatures.size > 1) "Ils sont venus cette nuit" else "Une visite cette nuit")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rewards.creatures.forEachIndexed { i, cr ->
                            CreatureReveal(cr, isNew = cr.id in rewards.newCreatureIds, ui.sketches[cr.id], delayMs = i * 350L, Modifier.weight(1f))
                        }
                    }
                    ui.track?.let { (cr, came) ->
                        if (came) Note("🐾 Votre trace menait bien à ${cr.name}.", SomniaColors.Gold)
                        else Note("🐾 La trace s'est perdue. Il fallait : ${com.somnia.domain.game.Tracks.condition(cr.type).replaceFirstChar { it.lowercase() }}.")
                    }
                } else Text("Aucune créature n'est venue : elles n'apparaissent qu'après au moins 3 h de vrai sommeil.",
                    color = SomniaColors.Muted, textAlign = TextAlign.Center)
            }

            AnimatedVisibility(phase >= 4 && ui.story.isNotEmpty(), enter = fadeIn() + slideInVertically { it / 3 }) { NightStoryCard(ui.story) }

            AnimatedVisibility(phase >= 4, enter = fadeIn() + slideInVertically { it / 3 }) {
                RewardCard(rewards, ui.souvenirs, ui.sky, xpProgress = { xpAnim.value })
            }

            AnimatedVisibility(phase >= 6, enter = fadeIn() + scaleIn()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (rewards.stageAfter != rewards.stageBefore) {
                        SomniaCard {
                            SectionLabel("Évolution !")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CompanionView(rewards.stageAfter, ui.mood, Modifier.size(100.dp))
                                Spacer(Modifier.width(12.dp))
                                Text("${CompanionLogic.NAME} est devenu ${rewards.stageAfter.label} ! ${rewards.stageAfter.description}")
                            }
                        }
                    }
                    ui.unlock?.let { u ->
                        SomniaCard(accent = SomniaColors.Gold) {
                            SectionLabel("Nouveau sur l'accueil")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                com.somnia.ui.components.InkSymbol(u.symbol, SomniaColors.Gold, 44.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(u.title, style = MaterialTheme.typography.titleMedium)
                                    Text(u.text, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                                }
                            }
                        }
                    }
                    if (rewards.starUps.isNotEmpty()) {
                        SomniaCard(accent = SomniaColors.Gold) {
                            SectionLabel("Nouvelles étoiles")
                            rewards.starUps.forEach { (c, stars) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CreatureView(c, Modifier.size(56.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("${c.name} atteint $stars étoile${if (stars > 1) "s" else ""} !", style = MaterialTheme.typography.titleSmall)
                                        Text(com.somnia.domain.game.CreatureStars.display(stars), color = SomniaColors.Gold)
                                    }
                                }
                            }
                        }
                    }
                    rewards.challenges.forEach {
                        SomniaCard {
                            SectionLabel("Défi accompli")
                            Text("⚑ ${it.title}", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Teal)
                        }
                    }
                    if (rewards.badges.isNotEmpty()) {
                        SomniaCard {
                            SectionLabel("Nouveaux badges")
                            rewards.badges.forEach { b ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(46.dp).inked(com.somnia.ui.journal.stampColor(b.family), 23.dp, border = 2.dp, shadow = 2.dp), contentAlignment = Alignment.Center) {
                                        com.somnia.ui.components.InkSymbol(b.symbol, SomniaColors.Ink, 24.dp)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column { Text(b.name); Text(b.description, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted) }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(phase >= 7 || rewards == null, enter = fadeIn()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SomniaCard(accent = SomniaColors.Gold) {
                    SectionLabel("Comment vous sentez-vous ?")
                    com.somnia.ui.components.EmojiRating(ui.rating, onRate = vm::rate)
                    Text("Votre ressenti apprend à Somnia quelle durée de sommeil vous réussit.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
                SomniaCard(accent = SomniaColors.Lavender) {
                    SectionLabel("Journal des rêves")
                    ui.fragment?.let {
                        Text("« $it »", style = MaterialTheme.typography.bodyMedium, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = SomniaColors.Lavender)
                        Text("Fragment de rêve offert par les créatures de la nuit.", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                    }
                    com.somnia.ui.components.InkField(
                        value = ui.dreamNote,
                        onValueChange = vm::setDreamNote,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "Votre rêve, en quelques mots (facultatif)",
                        minLines = 2,
                    )
                }
                SomniaCard {
                    SectionLabel("Hier, il y a eu…")
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy((-2).dp),
                    ) {
                        com.somnia.domain.sleep.SleepFactor.entries.forEach { f ->
                            com.somnia.ui.components.InkChip(
                                selected = f in ui.factors, onClick = { vm.toggleFactor(f) },
                                label = { Text("${f.emoji} ${f.label}") },
                            )
                        }
                    }
                    Text("Après quelques semaines, l'onglet Coach vous montrera ce qui aide VOTRE sommeil.",
                        style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
        }
        }
    }
    // Toujours à portée de pouce : le ressenti et le journal restent facultatifs.
    AnimatedVisibility(session != null && ui.earlierSleepFrom == null && (phase >= 7 || rewards == null), enter = fadeIn() + slideInVertically { it }) {
        GameButton("Commencer la journée", onClick = { vm.done(); onDone() }, leading = "☀",
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
    }
    }
    if (phase in 1..6 && rewards != null) com.somnia.ui.components.ChipButton(
        "Tout afficher", onClick = { skipped++ }, color = SomniaColors.Moon,
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 16.dp)
            .background(SomniaColors.PanelTop, RoundedCornerShape(50)),
    )
    SparkleBurst(burst.takeIf { it > 0 }, Modifier.fillMaxSize())
    }
}

@Composable
private fun CreatureReveal(creature: DreamCreature, isNew: Boolean, sketch: Pair<com.somnia.domain.game.SleepPose, Boolean>?, delayMs: Long, modifier: Modifier = Modifier) {
    var visible by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(delayMs); visible = 1 }
    AnimatedVisibility(visible == 1, modifier, enter = fadeIn() + scaleIn(spring(Spring.DampingRatioLowBouncy))) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (sketch != null) com.somnia.ui.components.SketchCard(creature, sketch.first, 1, Modifier.fillMaxWidth())
            else CreatureView(creature, Modifier.size(86.dp))
            Text(creature.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.titleSmall)
            Text(creature.rarity.label, style = MaterialTheme.typography.labelSmall, color = rarityColor(creature.rarity))
            if (isNew) Text("NOUVEAU", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Gold)
            else if (sketch?.second == true) Text("NOUVEAU CROQUIS", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Teal, textAlign = TextAlign.Center)
            else Text("DOUBLON ☆", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
        }
    }
}

fun rarityColor(r: Rarity) = when (r) {
    Rarity.COMMON -> SomniaColors.Muted
    Rarity.RARE -> SomniaColors.Teal
    Rarity.EPIC -> SomniaColors.Lavender
    Rarity.LEGENDARY -> SomniaColors.Gold
}


@Composable
private fun Note(text: String, color: androidx.compose.ui.graphics.Color = SomniaColors.Muted) =
    Text(text, style = MaterialTheme.typography.bodySmall, color = color)

/** Le paysage de l'utilisateur au réveil : le score dans le ciel, Brumi dessous, et les visiteurs de la nuit qui arrivent. */
@Composable
private fun MorningScene(
    ui: MorningUi, sky: Map<com.somnia.domain.sleep.DayPhase, Float>, ring: Boolean, verdict: Boolean, score: () -> Int, visitors: Boolean,
) {
    val session = ui.session ?: return
    val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().height(450.dp + inset).clip(shape)) {
        val w = maxWidth
        com.somnia.ui.game.DreamScape(sky, com.somnia.ui.game.Landscape.of(ui.landscape), Modifier.matchParentSize())
        val brumi = 150.dp
        val ground = maxHeight - 40.dp
        val friend = 78.dp
        val field = WalkField(center = w.value / 2, edge = 42f, brumi = brumi.value, back = -30f, front = 20f)
        val walkers = remember { mutableMapOf<String, Walker>() }
        if (visitors) ui.rewards?.creatures.orEmpty().distinctBy { it.id }.take(3).forEachIndexed { i, cr ->
            key(cr.id) {
                val home = field.home(i)
                val walker = remember { walkers.getOrPut(cr.id) { Walker(Offset(if (home.x < w.value / 2) -60f else w.value + 60f, home.y)) } }
                WanderingFriend(OwnedCreature(cr, 1, null, 1), walker, { walkers.values.filter { it !== walker }.map { it.pos.value } },
                    field, friend, ground, night = false, enterTo = home, enterDelayMs = i * 450L)
            }
        }
        CompanionView(ui.rewards?.stageAfter ?: ui.stage, ui.mood,
            Modifier.zIndex(1f).size(brumi).offset(x = (w - brumi) / 2, y = ground - brumi * 0.87f), outfit = ui.outfit)
        Column(Modifier.fillMaxWidth().padding(top = inset + 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Bonjour ☀", style = MaterialTheme.typography.headlineMedium, color = SomniaColors.Moon)
            Spacer(Modifier.height(6.dp))
            AnimatedVisibility(ring, enter = fadeIn() + scaleIn(spring(Spring.DampingRatioMediumBouncy))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    com.somnia.ui.components.GlowRing(session.score / 100f,
                        Modifier.size(136.dp).background(SomniaColors.PanelTop.copy(alpha = 0.88f), CircleShape), strokeFraction = 0.09f, durationMs = 1400) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${score()}", style = MaterialTheme.typography.displayMedium)
                            Text("SCORE", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Muted)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedVisibility(verdict, enter = fadeIn() + scaleIn()) { Text(SleepScoreCalculator.label(session.score), Modifier.background(SomniaColors.PanelTop.copy(alpha = 0.88f), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 5.dp), style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon) }
                }
            }
        }
    }
}

/** Tous les gains de la nuit en une carte : trois chiffres, le niveau, et le calcul complet sur demande. */
@Composable
private fun RewardCard(rewards: StoredRewards, souvenirs: List<com.somnia.domain.game.Souvenir>, sky: com.somnia.domain.game.MonthSky.Sky?, xpProgress: () -> Float) {
    var detail by remember { mutableStateOf(false) }
    var chapter by remember { mutableStateOf<com.somnia.domain.game.DreamRegion?>(null) }
    val levelUp = rewards.levelAfter > rewards.levelBefore
    SomniaCard(accent = SomniaColors.Gold) {
        SectionLabel("Vos gains")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Gain("✦", "+${rewards.stardustGained}", "Poussière", Modifier.weight(1f))
            Gain("⭐", "+${rewards.xpTotal}", "XP", Modifier.weight(1f))
            Gain("🔥", "${rewards.streakAfter}", if (rewards.streakAfter > 1) "Nuits de suite" else "Série", Modifier.weight(1f))
        }
        ProgressBar(xpProgress(), color = SomniaColors.Gold)
        Text(if (levelUp) "✦ Niveau ${rewards.levelAfter} atteint !" else "Niveau ${rewards.levelAfter}",
            style = MaterialTheme.typography.titleSmall, color = if (levelUp) SomniaColors.Gold else SomniaColors.Muted)
        when {
            rewards.freezeUsed -> Note("🛡 Protection utilisée : votre série de ${rewards.streakAfter} nuits est sauvée.", SomniaColors.Teal)
            rewards.streakBroken -> Note("La série repart à ${rewards.streakAfter}. Ce soir, on recommence ensemble.")
            rewards.streakAfter == 0 -> Note("Une nuit régulière (6 h+ de sommeil, coucher à ±45 min de l'heure idéale ou de votre heure habituelle) lance une série.")
        }
        rewards.event?.let { Note("${it.symbol} ${it.name}", SomniaColors.readable(androidx.compose.ui.graphics.Color(it.accent))) }
        if (rewards.fullMoon) Note("◯ Nuit de pleine lune", SomniaColors.Gold)
        sky?.let { Note("⭐ " + (if (it.complete) "${it.figure.name} : constellation complète !" else "Une étoile de plus pour ${it.figure.name.replaceFirstChar { c -> c.lowercase() }} · ${it.lit.size}/${it.days}"), SomniaColors.Moon) }
        if (rewards.expeditionSteps > 0) Note("🧭 Expédition : Brumi a avancé de ${rewards.expeditionSteps} étape${if (rewards.expeditionSteps > 1) "s" else ""}", SomniaColors.Moon)
        souvenirs.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                com.somnia.ui.components.InkSymbol(s.symbol, SomniaColors.Moon, 30.dp)
                Column(Modifier.weight(1f)) {
                    Text("Brumi a ramené : ${s.name}", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon)
                    Text(s.note, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                }
            }
        }
        rewards.regionsCompleted.forEach { r ->
            Text("✦ ${r.name} explorée ! +${r.rewardStardust} ✦", color = SomniaColors.readable(androidx.compose.ui.graphics.Color(r.accent)))
            OutlinedButton(onClick = { chapter = r }, modifier = Modifier.fillMaxWidth()) { Text("Lire : ${r.chapterTitle}") }
        }
        com.somnia.ui.components.ChipButton(if (detail) "Masquer le calcul" else "Voir le calcul", onClick = { detail = !detail })
        AnimatedVisibility(detail) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rewards.xpLines.forEach { Line(it.label, "+${it.xp} XP") }
                Line("Éclat de rêve", "${rewards.dreamScore}")
                Note("Score de sommeil ${rewards.dreamBase} + bonus du lit. Il fait venir la poussière d'étoiles.")
                rewards.dreamLines.forEach { Line(it.label, if (it.active) "+${it.pct} %" else "condition non remplie", it.active) }
                if (rewards.dreamLines.isEmpty()) Note("Installez des créatures dans votre lit (onglet Carnet) pour faire briller vos nuits.")
                rewards.stardustLines.filter { it.active }.forEach { Line("✦ ${it.label}", "+${it.pct} %") }
                if (rewards.duplicateStardust > 0) Line("Doublons au-delà de 5 étoiles", "+${rewards.duplicateStardust} ✦")
            }
        }
    }
    chapter?.let { r ->
        com.somnia.ui.components.InkDialog(
            onDismissRequest = { chapter = null },
            title = { Text(r.chapterTitle) },
            text = { Text(r.chapter) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { chapter = null }) { Text("Fermer") } },
        )
    }
}

@Composable
private fun Gain(icon: String, value: String, label: String, modifier: Modifier) {
    Column(modifier.background(SomniaColors.Well, InkShape(20.dp)).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$icon $value", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Gold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Line(label: String, value: String, active: Boolean = true) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (active) SomniaColors.Moon else SomniaColors.Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = if (active) SomniaColors.Gold else SomniaColors.Muted)
    }
}
