package com.somnia.domain.game

import com.somnia.domain.sleep.SleepType

enum class Ingredient(val label: String) {
    CAMOMILLE("Camomille"), LAVANDE("Lavande"), MENTHE("Menthe"), MIEL("Miel de lune"), ZESTE("Zeste d'étoile")
}

data class TeaRecipe(val id: String, val name: String, val mix: Map<Ingredient, Int>, val bonus: BonusKind, val pct: Int, val note: String) {
    val size get() = mix.values.sum()
}

/** Infusion servie un soir donné, bonus figé au moment de la préparer. */
data class Brew(val recipeId: String, val pct: Int)

data class TeaState(
    /** Début de la cueillette en cours (0 : jamais commencée). */
    val since: Long = 0,
    val pantry: Map<Ingredient, Int> = emptyMap(),
    /** Recettes découvertes et nombre de fois préparées. */
    val known: Map<String, Int> = emptyMap(),
    /** Infusion de chaque soir (epochDay). */
    val brews: Map<Long, Brew> = emptyMap(),
)

/**
 * La tisanière : les créatures du lit cueillent pendant la journée, Brumi prépare une infusion pour le soir.
 * Comme les autres bonus, elle ne compte que si la nuit remplit une condition de sommeil sain.
 */
object Tea {
    const val BASKET = 12
    const val POT_MIN = 3
    const val POT_MAX = 5
    private const val HOUR = 3_600_000L
    const val INTERVAL = 3 * HOUR
    /** Après une bonne nuit (score ≥ 75), la cueillette va plus vite. */
    const val INTERVAL_RESTED = 9 * HOUR / 4

    val house = TeaRecipe("maison", "Mélange maison", emptyMap(), BonusKind.HEALTHY_DURATION, 2, "Un peu de tout, au petit bonheur.")

    val recipes = listOf(
        TeaRecipe("pre", "Camomille du pré", mapOf(Ingredient.CAMOMILLE to 3), BonusKind.HEALTHY_DURATION, 4, "La toute première de Brumi."),
        TeaRecipe("abysses", "Lavande des abysses", mapOf(Ingredient.LAVANDE to 3), BonusKind.DEEP_SLEEP, 4, "Elle descend lentement, comme le sommeil."),
        TeaRecipe("rosee", "Menthe de rosée", mapOf(Ingredient.MENTHE to 3), BonusKind.EFFICIENCY, 4, "Fraîche comme un oreiller retourné."),
        TeaRecipe("bouquet", "Petit bouquet", mapOf(Ingredient.CAMOMILLE to 1, Ingredient.LAVANDE to 1, Ingredient.MENTHE to 1), BonusKind.ON_TIME_BED, 5,
            "Une fleur de chaque, pour l'heure du coucher."),
        TeaRecipe("goutte", "Goutte de lune", mapOf(Ingredient.CAMOMILLE to 2, Ingredient.MIEL to 1), BonusKind.HEALTHY_DURATION, 6, "Douce, ronde, un peu dorée."),
        TeaRecipe("velours", "Velours bleu", mapOf(Ingredient.LAVANDE to 2, Ingredient.MIEL to 1), BonusKind.DEEP_SLEEP, 6, "On n'entend plus rien après la deuxième gorgée."),
        TeaRecipe("aube", "Matin clair", mapOf(Ingredient.MENTHE to 2, Ingredient.MIEL to 1), BonusKind.WAKE_ON_TIME, 6, "Le soleil est déjà un peu dedans."),
        TeaRecipe("comete", "Queue de comète", mapOf(Ingredient.CAMOMILLE to 1, Ingredient.MENTHE to 1, Ingredient.ZESTE to 1), BonusKind.STARDUST, 15,
            "Elle laisse de la poussière au fond de la tasse."),
        TeaRecipe("grandsoir", "Grand soir", mapOf(Ingredient.LAVANDE to 2, Ingredient.MIEL to 1, Ingredient.ZESTE to 1), BonusKind.ON_TIME_BED, 9,
            "Réservée aux couchers bien décidés."),
        TeaRecipe("brumi", "Secret de Brumi", Ingredient.entries.associateWith { 1 }, BonusKind.HEALTHY_DURATION, 11, "Il jure ne l'avoir racontée à personne."),
    )

    fun byId(id: String): TeaRecipe? = if (id == house.id) house else recipes.firstOrNull { it.id == id }
    fun match(pot: Map<Ingredient, Int>): TeaRecipe = recipes.firstOrNull { it.mix == pot.filterValues { n -> n > 0 } } ?: house

    /** Bonus actuel : +1 % toutes les 3 préparations, jusqu'à +3. */
    fun pct(recipe: TeaRecipe, timesBrewed: Int) = recipe.pct + if (recipe.id == house.id) 0 else (timesBrewed / 3).coerceAtMost(3)

    fun interval(rested: Boolean) = if (rested) INTERVAL_RESTED else INTERVAL

    /** Contenu du panier. [team] : type de chaque cueilleur, `null` pour Brumi, qui prend un peu de tout. */
    fun basket(since: Long, now: Long, team: List<SleepType?>, rested: Boolean): Map<Ingredient, Int> {
        if (since <= 0 || now <= since) return emptyMap()
        val rounds = minOf((now - since) / interval(rested), BASKET.toLong()).toInt()
        val out = mutableMapOf<Ingredient, Int>()
        var n = 0
        for (k in 0 until rounds) team.forEachIndexed { i, type ->
            if (n < BASKET) { val g = pick(since, i, k, type); out[g] = (out[g] ?: 0) + 1; n++ }
        }
        return out
    }

    private fun pick(since: Long, member: Int, round: Int, type: SleepType?): Ingredient {
        var z = since / 1000 * 31 + member * 7919L + round * 104_729L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        val roll = (((z xor (z ushr 31)) ushr 1) % 100).toInt()
        return when {
            roll < 10 -> Ingredient.ZESTE
            roll < 30 -> Ingredient.MIEL
            type == SleepType.LIGHT -> Ingredient.CAMOMILLE
            type == SleepType.DEEP -> Ingredient.LAVANDE
            type == SleepType.RESTLESS -> Ingredient.MENTHE
            else -> listOf(Ingredient.CAMOMILLE, Ingredient.LAVANDE, Ingredient.MENTHE)[roll % 3]
        }
    }

    /** Vide le panier dans le garde-manger. Le temps déjà passé vers la prochaine cueillette est conservé. */
    fun collect(s: TeaState, now: Long, team: List<SleepType?>, rested: Boolean): TeaState {
        val b = basket(s.since, now, team, rested)
        val got = b.values.sum()
        if (got == 0) return s
        val pantry = Ingredient.entries.associateWith { (s.pantry[it] ?: 0) + (b[it] ?: 0) }.filterValues { it > 0 }
        return s.copy(pantry = pantry, since = if (got >= BASKET) now else now - (now - s.since) % interval(rested))
    }

    /** Premier passage : de quoi faire une camomille, et la cueillette commence. */
    fun start(s: TeaState, now: Long): TeaState =
        if (s.since > 0) s else s.copy(since = now, pantry = mapOf(Ingredient.CAMOMILLE to 3), known = mapOf("pre" to 0))

    fun has(s: TeaState, mix: Map<Ingredient, Int>) = mix.all { (g, n) -> (s.pantry[g] ?: 0) >= n }

    /** @return le nouvel état et la recette obtenue, ou `null` si ce n'est pas possible. */
    fun brew(s: TeaState, pot: Map<Ingredient, Int>, evening: Long): Pair<TeaState, TeaRecipe>? {
        val mix = pot.filterValues { it > 0 }
        if (mix.values.sum() !in POT_MIN..POT_MAX || !has(s, mix) || evening in s.brews) return null
        val r = match(mix)
        val times = s.known[r.id] ?: 0
        return s.copy(
            pantry = s.pantry.mapValues { (g, n) -> n - (mix[g] ?: 0) }.filterValues { it > 0 },
            known = if (r.id == house.id) s.known else s.known + (r.id to times + 1),
            brews = s.brews.filterKeys { it >= evening - 60 } + (evening to Brew(r.id, pct(r, times))),
        ) to r
    }

    // ---------- Écriture compacte pour les préférences ----------
    fun encode(s: TeaState): String = listOf(
        s.since.toString(),
        s.pantry.entries.joinToString(",") { "${it.key.name}:${it.value}" },
        s.known.entries.joinToString(",") { "${it.key}:${it.value}" },
        s.brews.entries.joinToString(",") { "${it.key}:${it.value.recipeId}:${it.value.pct}" },
    ).joinToString("|")

    fun decode(text: String?): TeaState {
        val p = text?.split("|")?.takeIf { it.size == 4 } ?: return TeaState()
        fun rows(x: String, n: Int) = x.split(",").map { it.split(":") }.filter { it.size == n }
        return TeaState(
            p[0].toLongOrNull() ?: 0,
            rows(p[1], 2).mapNotNull { (g, n) -> Ingredient.entries.firstOrNull { it.name == g }?.let { it to (n.toIntOrNull() ?: 0) } }.toMap(),
            rows(p[2], 2).associate { (id, n) -> id to (n.toIntOrNull() ?: 0) },
            rows(p[3], 3).mapNotNull { (d, id, pct) -> d.toLongOrNull()?.let { it to Brew(id, pct.toIntOrNull() ?: 0) } }.toMap(),
        )
    }
}
