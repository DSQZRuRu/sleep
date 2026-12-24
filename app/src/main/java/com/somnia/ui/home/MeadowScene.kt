package com.somnia.ui.home

import androidx.compose.ui.graphics.drawscope.Stroke
import com.somnia.ui.components.InkShape
import com.somnia.ui.components.inked
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import com.somnia.ui.game.Landscape
import com.somnia.data.repository.OwnedCreature
import com.somnia.domain.game.BrumiTalk
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.sleep.DayCycle
import com.somnia.domain.sleep.DayPhase
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.pressable
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay

internal class RoundAction(val icon: String, val label: String, val badge: String? = null, val onClick: () -> Unit)

/** Brumi au centre du pré, les créatures installées autour de lui, les raccourcis sur les côtés. */
@Composable
internal fun MeadowScene(
    stage: CompanionStage,
    mood: CompanionMood,
    friends: List<OwnedCreature>,
    slotsUnlocked: Int,
    outfit: String?,
    nowMin: Int,
    wakeMin: Int,
    bedMin: Int,
    debtMin: Int,
    greeting: String,
    landscape: Landscape,
    onShore: (Float) -> Unit,
    left: List<RoundAction>,
    right: List<RoundAction>,
    onFriends: () -> Unit,
    onBrumiTouched: () -> Unit,
    /** Créature dont on suit la trace ce soir : sa silhouette guette au bord du pré. */
    lurking: com.somnia.domain.game.DreamCreature? = null,
    onLurking: () -> Unit = {},
    /** Événement de saison en cours : une guirlande décore le pré. */
    eventId: String? = null,
) {
    val phase = DayCycle.phase(nowMin, wakeMin, bedMin)
    var line by remember { mutableStateOf<String?>(null) }
    var touches by remember { mutableIntStateOf(0) }
    val jump = remember { Animatable(0f) }
    LaunchedEffect(touches) {
        if (touches == 0) return@LaunchedEffect
        jump.snapTo(0f)
        jump.animateTo(1f, tween(180))
        jump.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 500f))
        delay(4500)
        line = null
    }
    // Caresses : un cœur tous les quelques centimètres de glissé, Brumi ferme les yeux tant que ça dure.
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    var petting by remember { mutableStateOf(false) }
    val hearts = remember { androidx.compose.runtime.mutableStateListOf<Heart>() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val brumi = min(w * 0.45f, h * 0.47f)
        if (eventId != null) SeasonGarland(eventId, Modifier.size(w, 50.dp))
        val ground = h - 34.dp // où les pattes touchent l'herbe
        // Le sol du décor commence un peu derrière Brumi.
        Box(Modifier.offset(y = ground - brumi * 0.40f).size(1.dp).onGloballyPositioned { onShore(it.positionInRoot().y) })
        // Coussin de Brumi, assorti au paysage
        Canvas(Modifier.size(brumi * 1.15f, brumi * 0.30f).offset(x = (w - brumi * 1.15f) / 2, y = ground - brumi * 0.17f)) {
            val ink = Stroke(2.5.dp.toPx())
            val base = Color(if (SomniaColors.light) landscape.nest.first else landscape.nest.second)
            val top = Color(if (SomniaColors.light) landscape.nestTop.first else landscape.nestTop.second)
            // La nuit, une tache de lumière chaude autour de Brumi.
            if (!SomniaColors.light) drawOval(Color(0x3DF0C870), Offset(-size.width * 0.16f, -size.height * 0.10f), Size(size.width * 1.32f, size.height * 1.35f))
            val s1 = Size(size.width, size.height * 0.86f)
            drawOval(base, Offset.Zero, s1); drawOval(SomniaColors.Line, Offset.Zero, s1, style = ink)
            val o2 = Offset(size.width * 0.05f, size.height * 0.04f)
            val s2 = Size(size.width * 0.90f, size.height * 0.62f)
            drawOval(top, o2, s2); drawOval(SomniaColors.Line, o2, s2, style = Stroke(1.6.dp.toPx()))
        }
        // Les amis se promènent autour de lui ; les boutons du bas limitent la balade si la scène est basse.
        val friend = brumi * 0.50f
        val edge = if (h > 420.dp) friend * 0.55f else 74.dp + friend * 0.2f
        val field = WalkField(center = w.value / 2, edge = edge.value, brumi = brumi.value, back = -brumi.value * 0.20f, front = 22f)
        val walkers = remember { mutableMapOf<String, Walker>() }
        friends.filter { it.slot != null }.take(3).forEach { owned ->
            key(owned.creature.id) {
                val walker = remember { walkers.getOrPut(owned.creature.id) { Walker(field.home(owned.slot ?: 0)) } }
                DisposableEffect(Unit) { onDispose { walkers.remove(owned.creature.id) } }
                WanderingFriend(owned, walker, { walkers.values.filter { it !== walker }.map { it.pos.value } }, field, friend, ground, phase == DayPhase.NIGHT)
            }
        }
        if (lurking != null) {
            val peek by androidx.compose.animation.core.rememberInfiniteTransition(label = "guet").animateFloat(
                0f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.keyframes {
                    durationMillis = 9_000
                    0f at 0; 0f at 1_500; 1f at 2_300; 1f at 7_200; 0f at 7_900
                }), label = "guet")
            val s = brumi * 0.30f
            // Elle se montre par instants derrière une touffe d'herbe.
            Box(Modifier.offset(x = w * 0.27f - s / 2, y = ground - brumi * 0.42f - s).size(s).clip(androidx.compose.ui.graphics.RectangleShape)
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onLurking)
                .semantics { contentDescription = "Une silhouette guette : voir les traces du soir" }) {
                com.somnia.ui.components.CreatureView(lurking, Modifier.fillMaxSize().graphicsLayer { translationY = size.height * (1f - peek) }, animated = false, silhouette = true)
            }
            Canvas(Modifier.offset(x = w * 0.27f - s * 0.75f, y = ground - brumi * 0.42f - s * 0.30f).size(s * 1.5f, s * 0.46f)) {
                // Un buisson à l'encre : quelques bosses, un trait, trois brins.
                val fill = if (SomniaColors.light) Color(0xFF6F9A4F) else Color(0xFF35604A)
                val sx = size.width
                val sy = size.height
                val bush = androidx.compose.ui.graphics.Path().apply {
                    moveTo(sx * .02f, sy)
                    cubicTo(-sx * .04f, sy * .45f, sx * .14f, sy * .30f, sx * .22f, sy * .48f)
                    cubicTo(sx * .24f, sy * .02f, sx * .46f, sy * .02f, sx * .50f, sy * .36f)
                    cubicTo(sx * .56f, sy * .02f, sx * .78f, sy * .06f, sx * .78f, sy * .48f)
                    cubicTo(sx * .88f, sy * .30f, sx * 1.04f, sy * .50f, sx * .98f, sy)
                    quadraticTo(sx * .5f, sy * 1.16f, sx * .02f, sy)
                    close()
                }
                drawPath(bush, fill)
                drawPath(bush, SomniaColors.Line, style = Stroke(2.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                listOf(.33f to .40f, .60f to .46f, .84f to .66f).forEach { (x, y) ->
                    drawLine(SomniaColors.Line.copy(alpha = 0.5f), Offset(sx * x, sy * y), Offset(sx * (x + .03f), sy * (y + .22f)), 1.6.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                }
            }
        }
        val empty = (0 until minOf(3, slotsUnlocked)).firstOrNull { i -> friends.none { it.slot == i } }
        if (empty != null) Box(Modifier.offset(x = w - edge - 20.dp, y = ground - 34.dp).size(40.dp).pressable(onClick = onFriends)
            .inked(SomniaColors.PanelTop, 20.dp, border = 2.dp)
            .semantics { contentDescription = "Inviter une créature" }, contentAlignment = Alignment.Center) {
            Text("+", style = MaterialTheme.typography.titleLarge, color = SomniaColors.Moon)
        }
        Box(
            Modifier.zIndex(1f).size(brumi).offset(x = (w - brumi) / 2, y = ground - brumi * 0.87f)
                .graphicsLayer { translationY = -size.height * 0.16f * jump.value }
                .pointerInput(Unit) {
                    var travelled = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { travelled = 0f; petting = true; onBrumiTouched() },
                        onDragEnd = { petting = false }, onDragCancel = { petting = false },
                    ) { change, dx ->
                        change.consume()
                        travelled += kotlin.math.abs(dx)
                        if (travelled > 36.dp.toPx() && hearts.size < 8) {
                            travelled = 0f
                            hearts += Heart(System.nanoTime(), (change.position.x / size.width).coerceIn(0.1f, 0.9f))
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                        }
                    }
                }
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = "Parler à Brumi") {
                    val toBed = TimeMath.normalize(bedMin - nowMin).takeIf { it in 1..180 }
                    line = BrumiTalk.line(phase, mood, debtMin, toBed,
                        around = BrumiTalk.Around(friends.filter { it.slot != null }.map { it.creature.name }, lurking != null, eventId))
                    touches++
                    onBrumiTouched()
                }.semantics { contentDescription = "Brumi, ${stage.label}" },
        ) { CompanionView(stage, if (petting || phase == DayPhase.NIGHT) CompanionMood.SLEEPY else mood, Modifier.fillMaxSize(), outfit = outfit) }

        Box(Modifier.zIndex(3f).size(brumi).offset(x = (w - brumi) / 2, y = ground - brumi * 0.87f)) {
            hearts.toList().forEach { heart -> key(heart.id) { FloatingHeart(heart, brumi) { hearts.remove(heart) } } }
        }

        AnimatedContent(line ?: greeting, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "bulle",
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.zIndex(3f).align(Alignment.BottomCenter).padding(bottom = 34.dp + brumi * 0.92f)) { SpeechBubble(it, w - 176.dp) }

        ActionColumn(left, tight = h < 385.dp, Modifier.zIndex(4f).align(Alignment.TopStart).padding(start = 10.dp, top = 12.dp))
        ActionColumn(right, tight = h < 385.dp, Modifier.zIndex(4f).align(Alignment.TopEnd).padding(end = 10.dp, top = 12.dp))
    }
}

private class Heart(val id: Long, val x: Float)

/** Un cœur dessiné à l'encre qui monte en se balançant, puis s'efface. */
@Composable
private fun FloatingHeart(heart: Heart, brumi: androidx.compose.ui.unit.Dp, onDone: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1100)); onDone() }
    Canvas(Modifier.offset(x = brumi * heart.x - 11.dp, y = brumi * 0.25f).size(22.dp).graphicsLayer {
        translationY = -70.dp.toPx() * t.value
        translationX = 7.dp.toPx() * kotlin.math.sin(t.value * 7f + heart.x * 6f)
        alpha = ((1f - t.value) * 1.6f).coerceIn(0f, 1f)
        rotationZ = 10f * kotlin.math.sin(t.value * 6f)
    }) {
        val s = size.width
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * .50f, s * .90f)
            cubicTo(s * .05f, s * .58f, s * .02f, s * .14f, s * .28f, s * .12f)
            cubicTo(s * .42f, s * .11f, s * .49f, s * .22f, s * .51f, s * .32f)
            cubicTo(s * .56f, s * .14f, s * .72f, s * .08f, s * .84f, s * .18f)
            cubicTo(s * 1.0f, s * .34f, s * .90f, s * .62f, s * .50f, s * .90f)
            close()
        }
        drawPath(path, Color(0xFFE07A5F))
        drawPath(path, Color(0xFF2C2A24), style = Stroke(2.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}

@Composable
private fun SpeechBubble(text: String, maxWidth: androidx.compose.ui.unit.Dp) {
    // Toujours claire, même la nuit, comme une bulle de bande dessinée.
    val fill = if (SomniaColors.light) SomniaColors.PanelTop else Color(0xFFF0E3C4)
    val line = SomniaColors.Line
    Text(
        text,
        Modifier.widthIn(max = maxWidth).padding(bottom = 9.dp)
            .inked(fill, 20.dp)
            .drawBehind {
                val c = size.width / 2
                val y = size.height - 2.5.dp.toPx()
                val tail = androidx.compose.ui.graphics.Path().apply {
                    moveTo(c - 9.dp.toPx(), y); lineTo(c + 2.dp.toPx(), size.height + 9.dp.toPx()); lineTo(c + 9.dp.toPx(), y)
                }
                drawPath(tail, fill)
                drawPath(tail, line, style = Stroke(2.5.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleSmall, color = SomniaColors.Ink, textAlign = TextAlign.Center,
    )
}

@Composable
private fun ActionColumn(actions: List<RoundAction>, tight: Boolean, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(if (tight) 1.dp else 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        actions.forEach { a ->
            Column(Modifier.widthIn(min = 64.dp).pressable(onClick = a.onClick), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Box(
                        Modifier.size(if (tight) 44.dp else 52.dp).inked(SomniaColors.PanelTop, 22.dp, shadow = 3.dp),
                        contentAlignment = Alignment.Center,
                    ) { com.somnia.ui.components.InkSymbol(a.icon, SomniaColors.Moon, if (tight) 24.dp else 28.dp) }
                    a.badge?.let {
                        Text(it, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-4).dp)
                            .inked(Color(0xFFB8402B), 11.dp, border = 2.dp)
                            .padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                Text(a.label, Modifier.padding(top = if (tight) 1.dp else 5.dp).background(SomniaColors.Panel.copy(alpha = 0.92f), InkShape(9.dp))
                    .padding(horizontal = 7.dp, vertical = 1.dp), style = MaterialTheme.typography.labelMedium, color = SomniaColors.Moon, maxLines = 1)
            }
        }
    }
}
