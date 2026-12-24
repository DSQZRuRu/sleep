package com.somnia.ui.home

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.somnia.R
import com.somnia.domain.game.Ingredient
import com.somnia.domain.game.Tea
import com.somnia.domain.game.TeaRecipe
import com.somnia.domain.game.TeaState
import com.somnia.domain.sleep.SleepType
import com.somnia.domain.sleep.TimeMath
import com.somnia.ui.components.InkText as Text
import com.somnia.ui.components.SectionLabel
import com.somnia.ui.components.SomniaCard
import com.somnia.ui.components.inked
import com.somnia.ui.components.pressable
import com.somnia.ui.game.GameButton
import com.somnia.ui.game.GameGauge
import com.somnia.ui.theme.SomniaColors

data class TeaUi(
    val state: TeaState = TeaState(),
    /** Cueilleurs : Brumi (`null`), puis les créatures du lit. */
    val team: List<SleepType?> = listOf(null),
    val rested: Boolean = false,
) {
    fun basket(now: Long) = Tea.basket(state.since, now, team, rested)
}

@DrawableRes
private fun art(i: Ingredient): Int = when (i) {
    Ingredient.CAMOMILLE -> R.drawable.art_tea_camomille
    Ingredient.LAVANDE -> R.drawable.art_tea_lavande
    Ingredient.MENTHE -> R.drawable.art_tea_menthe
    Ingredient.MIEL -> R.drawable.art_tea_miel
    Ingredient.ZESTE -> R.drawable.art_tea_zeste
}

/** La tisanière : panier de la journée, théière du soir, carnet de recettes. */
@Composable
internal fun TeaRoom(tea: TeaUi, now: Long, evening: Long, afterNoon: Boolean, onCollect: () -> Unit, onBrew: (Map<Ingredient, Int>) -> TeaRecipe?) {
    val s = tea.state
    var pot by remember { mutableStateOf<Map<Ingredient, Int>>(emptyMap()) }
    var fresh by remember { mutableStateOf<TeaRecipe?>(null) }
    val inPot = pot.values.sum()
    val served = s.brews[evening]
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BasketCard(tea, now, onCollect)

        SomniaCard {
            SectionLabel("Infusion de ce soir")
            val r = served?.let { Tea.byId(it.recipeId) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Teapot(inPot)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (r != null) {
                        Text(r.name, style = MaterialTheme.typography.titleLarge)
                        Text(effect(r, served.pct), style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
                        if (fresh != null && fresh != Tea.house && (s.known[fresh!!.id] ?: 0) == 1)
                            Text("✦ Nouvelle recette notée au carnet !", style = MaterialTheme.typography.titleSmall, color = SomniaColors.Teal)
                    } else {
                        Text(if (inPot == 0) "La théière est vide" else "$inPot dans la théière", style = MaterialTheme.typography.titleLarge)
                        Text(
                            when {
                                !afterNoon -> "Brumi met l'eau à chauffer à partir de midi."
                                inPot < Tea.POT_MIN -> "Touchez ${Tea.POT_MIN} à ${Tea.POT_MAX} ingrédients pour composer une tisane."
                                else -> Tea.match(pot).let { m -> if (m.id in s.known) "${m.name} · ${effect(m, Tea.pct(m, s.known[m.id] ?: 0))}" else "Un mélange inconnu… qu'est-ce que ça donnera ?" }
                            },
                            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Ingredient.entries.forEach { g ->
                    val left = (s.pantry[g] ?: 0) - (pot[g] ?: 0)
                    val usable = served == null && afterNoon && left > 0 && inPot < Tea.POT_MAX
                    Column(
                        Modifier.weight(1f).pressable(enabled = usable) { pot = pot + (g to (pot[g] ?: 0) + 1) }
                            .semantics { contentDescription = "Ajouter ${g.label}, reste $left" },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Jar(g, left, Modifier.alpha(if (left > 0) 1f else 0.45f))
                        Text(g.label.substringBefore(" "), Modifier.padding(top = 3.dp), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp), color = SomniaColors.Muted, maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible)
                    }
                }
            }
            if (served == null && afterNoon) {
                GameButton("Infuser", onClick = { onBrew(pot)?.let { fresh = it; pot = emptyMap() } }, enabled = inPot >= Tea.POT_MIN,
                    leading = "🫖", modifier = Modifier.fillMaxWidth(), height = 50.dp)
                if (inPot > 0) TextButton(onClick = { pot = emptyMap() }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Vider la théière") }
            }
        }

        SomniaCard {
            SectionLabel("Recettes · ${s.known.size}/${Tea.recipes.size}")
            Tea.recipes.forEach { r ->
                val times = s.known[r.id]
                RecipeRow(r, times, ready = served == null && afterNoon && times != null && Tea.has(s, r.mix)) { pot = r.mix }
            }
            Text("Ces tisanes n'existent que dans le carnet. Si vous en préparez une vraie, choisissez-la sans théine et pas trop tard.",
                style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
    }
}

private fun effect(r: TeaRecipe, pct: Int) =
    if (r.bonus == com.somnia.domain.game.BonusKind.STARDUST) "+$pct % de poussière cette nuit" else "+$pct % d'Éclat ${r.bonus.condition}"

@Composable
private fun BasketCard(tea: TeaUi, now: Long, onCollect: () -> Unit) {
    val basket = tea.basket(now)
    val n = basket.values.sum()
    SomniaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionLabel("Panier de cueillette")
                Text("$n / ${Tea.BASKET}", style = MaterialTheme.typography.titleLarge)
            }
            if (n > 0) GameButton("Ranger", onClick = onCollect, color = SomniaColors.Gold, height = 42.dp, modifier = Modifier.padding(start = 8.dp).width(124.dp))
        }
        GameGauge(n / Tea.BASKET.toFloat(), color = SomniaColors.Teal)
        if (n > 0) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Ingredient.entries.filter { it in basket }.forEach { Jar(it, basket.getValue(it)) }
        }
        val step = Tea.interval(tea.rested)
        val wait = ((step - (now - tea.state.since).coerceAtLeast(0) % step) / 60_000L).toInt().coerceAtLeast(1)
        val who = if (tea.team.size > 1) "Brumi et ${tea.team.size - 1} créature${if (tea.team.size > 2) "s" else ""} du lit cueillent" else "Brumi cueille"
        Text(
            if (n >= Tea.BASKET) "Le panier est plein : rangez-le pour reprendre la cueillette."
            else "$who pour vous. Prochaine récolte dans ${TimeMath.formatDuration(wait)}." + if (tea.rested) " Bonne nuit dernière : ils vont plus vite !" else "",
            style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted,
        )
    }
}

@Composable
private fun Jar(g: Ingredient, count: Int, modifier: Modifier = Modifier) {
    Box(modifier) {
        Box(Modifier.size(50.dp).inked(SomniaColors.SurfaceHigh, 14.dp, border = 2.dp), contentAlignment = Alignment.Center) {
            Image(painterResource(art(g)), g.label, Modifier.size(38.dp))
        }
        Text("$count", Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).inked(SomniaColors.PanelTop, 8.dp, border = 1.5.dp).padding(horizontal = 6.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}

/** La théière tressaute quand on y ajoute quelque chose. */
@Composable
private fun Teapot(content: Int) {
    val hop = remember { Animatable(0f) }
    var last by remember { mutableIntStateOf(content) }
    LaunchedEffect(content) {
        if (content > last) { hop.animateTo(1f, tween(90)); hop.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 500f)) }
        last = content
    }
    Image(painterResource(R.drawable.art_tea_theiere), null, Modifier.size(96.dp).graphicsLayer { rotationZ = hop.value * 9f; translationY = -hop.value * size.height * 0.08f })
}

@Composable
private fun RecipeRow(r: TeaRecipe, times: Int?, ready: Boolean, onUse: () -> Unit) {
    val known = times != null
    Row(
        Modifier.fillMaxWidth().then(if (ready) Modifier.clickable(onClick = onUse) else Modifier).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (known) r.name else "???", style = MaterialTheme.typography.titleSmall, color = if (known) SomniaColors.Moon else SomniaColors.Muted)
            Text(if (times != null) effect(r, Tea.pct(r, times)) else "« ${r.note} »", style = MaterialTheme.typography.bodySmall, color = SomniaColors.Muted)
        }
        Row {
            // Recette inconnue : on ne montre que son premier ingrédient.
            val items = r.mix.flatMap { (g, n) -> List(n) { g } }
            items.forEachIndexed { i, g ->
                if (known || i == 0) Image(painterResource(art(g)), g.label, Modifier.size(26.dp))
                else Text("?", Modifier.size(20.dp), style = MaterialTheme.typography.titleSmall, color = SomniaColors.Muted, textAlign = TextAlign.Center)
            }
        }
    }
    AnimatedVisibility(ready) { Text("Toucher pour remplir la théière", style = MaterialTheme.typography.labelSmall, color = SomniaColors.Teal) }
}
