package com.somnia.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth
        val h = maxHeight
        val brumi = min(w * 0.45f, h * 0.47f)
        val ground = h - 34.dp // où les pattes touchent l'herbe
        // Le sol du décor commence un peu derrière Brumi.
        Box(Modifier.offset(y = ground - brumi * 0.40f).size(1.dp).onGloballyPositioned { onShore(it.positionInRoot().y) })
        // Coussin de Brumi, assorti au paysage
        Canvas(Modifier.size(brumi * 1.15f, brumi * 0.30f).offset(x = (w - brumi * 1.15f) / 2, y = ground - brumi * 0.17f)) {
            drawOval(Color(0x33101840), Offset(0f, size.height * 0.16f), Size(size.width, size.height * 0.84f))
            drawOval(Color(if (SomniaColors.light) landscape.nest.first else landscape.nest.second), Offset.Zero, Size(size.width, size.height * 0.86f))
            drawOval(Color(if (SomniaColors.light) landscape.nestTop.first else landscape.nestTop.second), Offset(size.width * 0.05f, size.height * 0.04f), Size(size.width * 0.90f, size.height * 0.62f))
        }
        // Les amis se promènent autour de lui ; les boutons du bas limitent la balade si la scène est basse.
        val friend = brumi * 0.50f
        val edge = if (h > 375.dp) friend * 0.55f else 74.dp + friend * 0.2f
        val field = WalkField(center = w.value / 2, edge = edge.value, brumi = brumi.value, back = -brumi.value * 0.20f, front = 22f)
        val walkers = remember { mutableMapOf<String, Walker>() }
        friends.filter { it.slot != null }.take(3).forEach { owned ->
            key(owned.creature.id) {
                val walker = remember { walkers.getOrPut(owned.creature.id) { Walker(field.home(owned.slot ?: 0)) } }
                DisposableEffect(Unit) { onDispose { walkers.remove(owned.creature.id) } }
                WanderingFriend(owned, walker, { walkers.values.filter { it !== walker }.map { it.pos.value } }, field, friend, ground, phase == DayPhase.NIGHT)
            }
        }
        val empty = (0 until minOf(3, slotsUnlocked)).firstOrNull { i -> friends.none { it.slot == i } }
        if (empty != null) Box(Modifier.offset(x = w - edge - 20.dp, y = ground - 34.dp).size(40.dp).pressable(onClick = onFriends)
            .background(Color.White.copy(alpha = 0.28f), CircleShape).border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape)
            .semantics { contentDescription = "Inviter une créature" }, contentAlignment = Alignment.Center) {
            Text("+", style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
        Box(
            Modifier.zIndex(1f).size(brumi).offset(x = (w - brumi) / 2, y = ground - brumi * 0.87f)
                .graphicsLayer { translationY = -size.height * 0.16f * jump.value }
                .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClickLabel = "Parler à Brumi") {
                    val toBed = TimeMath.normalize(bedMin - nowMin).takeIf { it in 1..180 }
                    line = BrumiTalk.line(phase, mood, debtMin, toBed)
                    touches++
                    onBrumiTouched()
                }.semantics { contentDescription = "Brumi, ${stage.label}" },
        ) { CompanionView(stage, if (phase == DayPhase.NIGHT) CompanionMood.SLEEPY else mood, Modifier.fillMaxSize(), outfit = outfit) }

        AnimatedContent(line ?: greeting, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "bulle",
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier.zIndex(3f).align(Alignment.BottomCenter).padding(bottom = 34.dp + brumi * 0.92f)) { SpeechBubble(it, w - 176.dp) }

        ActionColumn(left, Modifier.zIndex(4f).align(Alignment.TopStart).padding(start = 10.dp, top = 12.dp))
        ActionColumn(right, Modifier.zIndex(4f).align(Alignment.TopEnd).padding(end = 10.dp, top = 12.dp))
    }
}

@Composable
private fun SpeechBubble(text: String, maxWidth: androidx.compose.ui.unit.Dp) {
    val fill = SomniaColors.PanelTop
    Text(
        text,
        Modifier.widthIn(max = maxWidth).padding(bottom = 9.dp)
            .drawBehind {
                val c = size.width / 2
                drawPath(androidx.compose.ui.graphics.Path().apply {
                    moveTo(c - 10.dp.toPx(), size.height - 1f); lineTo(c + 10.dp.toPx(), size.height - 1f); lineTo(c, size.height + 9.dp.toPx()); close()
                }, fill)
            }
            .background(fill, RoundedCornerShape(20.dp)).border(1.5.dp, SomniaColors.tint(if (SomniaColors.light) 0f else 0.16f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        style = MaterialTheme.typography.titleSmall, color = SomniaColors.Moon, textAlign = TextAlign.Center,
    )
}

@Composable
private fun ActionColumn(actions: List<RoundAction>, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        actions.forEach { a ->
            Column(Modifier.widthIn(min = 64.dp).pressable(onClick = a.onClick), horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    val lip = if (SomniaColors.light) Color(0xFFB9B4E0) else Color(0xFF12143A)
                    Box(
                        Modifier.size(52.dp).drawBehind { drawCircle(lip, center = center + Offset(0f, 3.dp.toPx())) }
                            .background(Brush.verticalGradient(listOf(SomniaColors.PanelTop, SomniaColors.SurfaceHigh)), CircleShape)
                            .border(2.dp, if (SomniaColors.light) Color.White else SomniaColors.tint(0.2f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text(a.icon, style = MaterialTheme.typography.headlineSmall) }
                    a.badge?.let {
                        Text(it, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-4).dp)
                            .background(Color(0xFFE5486B), RoundedCornerShape(50)).border(1.5.dp, Color.White, RoundedCornerShape(50))
                            .padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
                Text(a.label, Modifier.padding(top = 5.dp).background(SomniaColors.Panel.copy(alpha = 0.85f), RoundedCornerShape(50))
                    .padding(horizontal = 7.dp, vertical = 1.dp), style = MaterialTheme.typography.labelMedium, color = SomniaColors.Moon, maxLines = 1)
            }
        }
    }
}
