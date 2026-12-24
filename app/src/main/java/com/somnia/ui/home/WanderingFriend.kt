package com.somnia.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.somnia.data.repository.OwnedCreature
import com.somnia.ui.components.CreatureView
import com.somnia.ui.theme.SomniaColors
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/** Terrain de balade, en dp : x depuis la gauche, y par rapport aux pattes de Brumi (négatif = derrière lui). */
internal data class WalkField(val center: Float, val edge: Float, val brumi: Float, val back: Float, val front: Float) {
    /** On peut passer devant ou derrière Brumi, mais pas s'arrêter sur lui. */
    private val keepOut = brumi * 0.46f

    private fun side(left: Boolean, k: Float): Float {
        val near = (center - keepOut).coerceAtLeast(edge)
        val x = edge + (near - edge) * k
        return if (left) x else 2 * center - x
    }

    fun home(slot: Int) = when (slot) {
        0 -> Offset(side(true, 0.6f), 2f)
        1 -> Offset(side(false, 0f), back * 0.6f)
        else -> Offset(side(false, 0.9f), front)
    }

    /** Une place au hasard, à distance des autres (la moins serrée si tout est pris). */
    fun next(from: Offset, others: List<Offset>, rnd: Random = Random): Offset {
        val tries = List(10) { Offset(side(rnd.nextBoolean(), rnd.nextFloat()), back + (front - back) * rnd.nextFloat()) }
        fun gap(o: Offset) = others.minOfOrNull { (it - o).getDistance() } ?: Float.MAX_VALUE
        return tries.firstOrNull { (it - from).getDistance() > brumi * 0.2f && gap(it) > brumi * 0.42f } ?: tries.maxBy { gap(it) }
    }
}

internal class Walker(start: Offset) {
    val pos = Animatable(start, Offset.VectorConverter)
    var hop by mutableFloatStateOf(0f)
    var lean by mutableFloatStateOf(0f)
}

/** Une créature qui trottine, s'arrête, repart. Au toucher, elle saute et dit son nom. */
@Composable
internal fun WanderingFriend(
    owned: OwnedCreature,
    walker: Walker,
    others: () -> List<Offset>,
    field: WalkField,
    size: Dp,
    ground: Dp,
    night: Boolean,
    /** Arrivée depuis le bord de l'image vers cette place, avant de commencer à flâner. */
    enterTo: Offset? = null,
    enterDelayMs: Long = 0,
) {
    LaunchedEffect(field, night) {
        // Le terrain a pu rétrécir (avertissement affiché) : on revient dedans au premier pas.
        var first = true
        while (true) {
            // La nuit, on somnole entre deux pas de somnambule.
            val entering = first && enterTo != null
            delay(if (entering) enterDelayMs else if (first) Random.nextLong(600, 2500) else if (night) Random.nextLong(5_000, 12_000) else Random.nextLong(1_500, 5_500))
            first = false
            val from = walker.pos.value
            val to = if (entering) enterTo!! else field.next(from, others())
            val dist = (to - from).getDistance()
            val speed = if (entering) 95f else if (night) 16f else 34f // dp par seconde
            val stride = 15f
            val dir = if (to.x > from.x) 1f else -1f
            try {
                walker.pos.animateTo(to, tween((dist / speed * 1000).toInt().coerceAtLeast(300), easing = LinearEasing)) {
                    val step = (value - from).getDistance() / stride * PI.toFloat()
                    walker.hop = abs(sin(step))
                    walker.lean = dir * 4f + 3f * sin(step)
                }
            } finally {
                walker.hop = 0f
                walker.lean = 0f
            }
        }
    }
    val jump = remember { Animatable(0f) }
    var touches by remember { mutableIntStateOf(0) }
    var hello by remember { mutableStateOf(false) }
    LaunchedEffect(touches) {
        if (touches == 0) return@LaunchedEffect
        hello = true
        jump.animateTo(1f, tween(160))
        jump.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = 500f))
        delay(if (touches % 4 == 1) 1600 else 2600) // une phrase demande plus de temps qu'un nom
        hello = false
    }
    val inFront by remember { derivedStateOf { walker.pos.value.y > 0f } }
    Box(
        Modifier.zIndex(if (inFront) 2f else 0.5f)
            .offset {
                val p = walker.pos.value
                IntOffset((p.x.dp - size / 2).roundToPx(), (ground + p.y.dp - size * 0.87f).roundToPx())
            }
            .size(size)
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { touches++ }
            .semantics { contentDescription = "${owned.creature.name}, dire bonjour" },
    ) {
        CreatureView(owned.creature, Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 0.87f)
            val k = 1f + walker.pos.value.y / 260f // plus près, plus grand
            scaleX = k; scaleY = k * (1f + 0.05f * walker.hop)
            rotationZ = walker.lean
            translationY = -this.size.height * (0.07f * walker.hop + 0.35f * jump.value)
        }, level = owned.level, asleep = night && !hello) // somnambule, réveillé par un bonjour
        AnimatedVisibility(hello, Modifier.align(Alignment.TopCenter).wrapContentSize(unbounded = true).offset(y = (-26).dp)
            .layout { m, c ->
                // Au bord de l'image, la bulle se décale pour rester lisible.
                val b = m.measure(c)
                val x = walker.pos.value.x.dp.roundToPx()
                val half = b.width / 2
                val room = (field.center * 2).dp.roundToPx() - 6.dp.roundToPx()
                val shift = if (x - half < 6.dp.roundToPx()) 6.dp.roundToPx() - (x - half) else minOf(0, room - (x + half))
                layout(b.width, b.height) { b.place(shift, 0) }
            }, enter = fadeIn(), exit = fadeOut()) {
            Text(com.somnia.domain.game.CreatureTalk.line(owned.creature, touches), Modifier.background(SomniaColors.PanelTop, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelMedium, color = SomniaColors.Moon, maxLines = 1)
        }
    }
}
