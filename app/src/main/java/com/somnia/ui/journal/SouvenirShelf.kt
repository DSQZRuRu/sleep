package com.somnia.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.somnia.domain.game.Expedition
import com.somnia.domain.game.ExpeditionState
import com.somnia.domain.game.Souvenirs
import com.somnia.ui.components.InkSymbol
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.theme.SomniaColors
import com.somnia.ui.components.InkText as Text

/** L'étagère de Brumi : ce qu'il a ramené de chaque région. Toucher un objet raconte sa petite histoire. */
@Composable
internal fun SouvenirShelf(state: ExpeditionState) {
    val all = Expedition.regions.flatMapIndexed { i, r ->
        val n = Souvenirs.foundIn(i, state)
        Souvenirs.of(r).mapIndexed { k, s -> Triple(s, r, k < n) }
    }
    val found = all.count { it.third }
    var picked by rememberSaveable { mutableStateOf(-1) }
    SomniaCard {
        SectionLabel("L'étagère de Brumi · $found/${all.size}")
        all.chunked(6).forEachIndexed { row, items ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEachIndexed { col, (s, _, has) ->
                    val i = row * 6 + col
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(shape)
                            .background(if (picked == i) SomniaColors.GoldFill else SomniaColors.tint(if (has) 0.08f else 0.03f))
                            .then(if (has) Modifier.border(1.6.dp, SomniaColors.Line, shape) else Modifier)
                            .clickable(role = Role.Button) { picked = if (picked == i) -1 else i }
                            .semantics { contentDescription = if (has) s.name else "Souvenir à trouver" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (has) InkSymbol(s.symbol, if (picked == i) SomniaColors.Ink else SomniaColors.Moon, 28.dp)
                        else Text("?", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Muted)
                    }
                }
            }
        }
        val pick = all.getOrNull(picked)
        if (pick == null) {
            Text(if (found == 0) "Brumi ramène un objet de temps en temps, quand vos nuits le font avancer." else "Touchez un objet : chacun a son histoire.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        } else {
            val (s, region, has) = pick
            Column(Modifier.fillMaxWidth().padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (has) s.name else "Pas encore trouvé", style = MaterialTheme.typography.titleMedium, color = SomniaColors.Moon)
                Text(if (has) s.note else "Quelque chose attend Brumi plus loin sur la carte.", style = MaterialTheme.typography.bodyMedium, color = SomniaColors.Moon)
                if (has) Text(region.name, style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
            }
        }
    }
}
