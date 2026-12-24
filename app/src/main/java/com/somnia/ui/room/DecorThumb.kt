package com.somnia.ui.room

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.somnia.R
import com.somnia.domain.game.CompanionMood
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.DecorItem
import com.somnia.domain.game.DecorSlot
import com.somnia.domain.sleep.DayPhase
import com.somnia.ui.components.CompanionView
import com.somnia.ui.components.InkShape
import com.somnia.ui.components.inked
import com.somnia.ui.game.DecorArt
import com.somnia.ui.game.DreamScape
import com.somnia.ui.game.Landscape
import com.somnia.ui.theme.SomniaColors

/** Cadrage de la chambre (360 × 240) autour d'un emplacement : centre et largeur visibles. */
private fun frame(slot: DecorSlot) = when (slot) {
    DecorSlot.QUILT -> Triple(145f, 180f, 250f)
    DecorSlot.CURTAINS -> Triple(265f, 82f, 200f)
    DecorSlot.LAMP -> Triple(75f, 92f, 150f)
    DecorSlot.PLANT -> Triple(92f, 86f, 150f)
    DecorSlot.RUG -> Triple(285f, 190f, 150f)
    DecorSlot.MOBILE -> Triple(150f, 53f, 160f)
    DecorSlot.WALL -> Triple(97f, 64f, 194f)
    else -> Triple(180f, 120f, 360f)
}

/** Vignette d'un objet : le paysage en miniature, Brumi en tenue, ou l'objet à sa place dans la chambre. */
@Composable
fun DecorThumb(item: DecorItem, stage: CompanionStage, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(1.5f).inked(SomniaColors.PanelTop, 14.dp, border = 2.dp).clip(InkShape(14.dp)), contentAlignment = Alignment.BottomCenter) {
        when (item.slot) {
            DecorSlot.LANDSCAPE -> DreamScape(mapOf(DayPhase.DAY to 1f), Landscape.of(item.id), Modifier.fillMaxSize())
            DecorSlot.BRUMI -> CompanionView(stage, CompanionMood.CALM, Modifier.fillMaxHeight(0.92f).aspectRatio(1f), outfit = item.id)
            else -> {
                val (cx, cy, w) = frame(item.slot)
                val layers = listOfNotNull(
                    R.drawable.art_room_back_day,
                    R.drawable.art_room_window.takeIf { item.slot == DecorSlot.CURTAINS },
                    R.drawable.art_room_bed.takeIf { item.slot == DecorSlot.QUILT },
                    DecorArt.layer(item.id),
                ).map { painterResource(it) }
                Canvas(Modifier.fillMaxSize()) {
                    val s = size.width / w
                    translate(size.width / 2 - cx * s, size.height / 2 - cy * s) {
                        layers.forEach { p -> with(p) { draw(Size(360f * s, 240f * s)) } }
                    }
                }
            }
        }
    }
}
