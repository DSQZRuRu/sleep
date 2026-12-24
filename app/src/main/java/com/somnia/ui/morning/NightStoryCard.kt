package com.somnia.ui.morning

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.somnia.ui.components.InkText as Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.somnia.data.repository.Clock
import com.somnia.domain.game.DreamCreatureCatalog
import com.somnia.domain.sleep.NightStory
import com.somnia.domain.sleep.TimeMath
import com.somnia.domain.sleep.WakeCause
import com.somnia.ui.components.CreatureView
import com.somnia.ui.components.InkSymbol
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.theme.SomniaColors

/** « La nuit racontée » : un fil pointillé, une vignette par moment. */
@Composable
internal fun NightStoryCard(story: List<NightStory.Moment>) {
    SomniaCard {
        SectionLabel("La nuit racontée")
        Column {
            story.forEachIndexed { i, m ->
                val creature = m.creatureId?.let(DreamCreatureCatalog::byId)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                    Text(TimeMath.format(Clock.minuteOfDay(m.time)), Modifier.width(50.dp), style = MaterialTheme.typography.titleSmall, color = SomniaColors.Gold)
                    val thread = SomniaColors.tint(0.35f)
                    Box(Modifier.width(48.dp).fillMaxHeight().drawBehind {
                        val x = size.width / 2
                        drawLine(thread, Offset(x, if (i == 0) size.height / 2 else 0f), Offset(x, if (i == story.lastIndex) size.height / 2 else size.height),
                            2.5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 7.dp.toPx())))
                    }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(38.dp).background(SomniaColors.SurfaceHigh, CircleShape), contentAlignment = Alignment.Center) {
                            if (creature != null) CreatureView(creature, Modifier.size(36.dp), animated = false)
                            else InkSymbol(symbol(m), if (m.kind == NightStory.Kind.AWAKENING) SomniaColors.Awake else SomniaColors.Gold, 22.dp)
                        }
                    }
                    Text(sentence(m, creature?.name), Modifier.weight(1f).padding(start = 8.dp, top = 11.dp, bottom = 11.dp),
                        style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
                }
            }
        }
    }
}

private fun symbol(m: NightStory.Moment) = when (m.kind) {
    NightStory.Kind.ASLEEP -> "🌙"
    NightStory.Kind.DEEPEST -> "💤"
    NightStory.Kind.AWAKENING -> m.cause?.symbol ?: "🌊"
    NightStory.Kind.VISIT -> "✦"
    NightStory.Kind.UP -> "☀️"
}

private fun sentence(m: NightStory.Moment, creature: String?): String = when (m.kind) {
    NightStory.Kind.ASLEEP -> "Vous vous endormez."
    NightStory.Kind.DEEPEST -> "Votre sommeil le plus profond commence : ${TimeMath.formatDuration(m.minutes)} sans bouger."
    NightStory.Kind.AWAKENING -> "Réveil de ${m.minutes} min" + when (m.cause) {
        WakeCause.PHONE -> ", téléphone en main."
        WakeCause.NOISE -> ", juste après un bruit."
        WakeCause.MOVEMENT -> ", vous vous retournez."
        else -> "."
    }
    // Une phrase par créature, toujours la même : c'est son habitude.
    NightStory.Kind.VISIT -> listOf(
        "$creature se glisse au bout du lit.", "$creature passe voir si vous dormez bien.",
        "$creature s'endort contre l'oreiller.", "$creature fait trois tours et se couche.",
    )[Math.floorMod(m.creatureId.hashCode(), 4)]
    NightStory.Kind.UP -> "Vous ouvrez les yeux."
}
