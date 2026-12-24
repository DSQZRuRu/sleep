package com.somnia.domain.game

import kotlin.math.roundToInt

/** Compose le lit qui rapporte le plus, d'après la façon dont la personne dort vraiment. */
object BedAdvisor {
    /** En dessous, trop peu de nuits pour savoir quelles conditions sont remplies. */
    const val MIN_NIGHTS = 3

    data class Candidate(val creature: EquippedCreature, val inBed: Boolean)

    /** [expectedPct] : bonus moyen par nuit, conditions et harmonie comprises. */
    data class Idea(val ids: List<String>, val names: String, val expectedPct: Int, val nights: Int)

    /**
     * @param nights dernières nuits, de la plus ancienne à la plus récente.
     * @return null s'il n'y a rien de nettement mieux que le lit actuel.
     */
    fun suggest(owned: List<Candidate>, slots: Int, nights: List<NightSummary>, streak: Int, eventId: String?): Idea? {
        if (owned.isEmpty() || nights.size < MIN_NIGHTS) return null
        val rate = BonusKind.entries.associateWith { rate(it, nights, streak) }
        fun value(set: List<EquippedCreature>): Double = set.sumOf {
            val pct = CreatureProgression.bonusPct(it.creature, it.level, it.stars)
            pct * rate.getValue(it.creature.bonus) * (if (eventId != null && it.creature.eventId == eventId) 2 else 1)
        } + (DreamScoreCalculator.synergyPct(set)?.second ?: 0)

        val all = owned.map { it.creature }
        val best = subsets(all, minOf(slots, all.size)).maxByOrNull(::value) ?: return null
        val gain = value(best) - value(owned.filter { it.inBed }.map { it.creature })
        if (gain < 1.0) return null
        return Idea(best.map { it.creature.id }, best.map { it.creature.name }.let { n ->
            if (n.size == 1) n[0] else n.dropLast(1).joinToString(", ") + " et " + n.last()
        }, value(best).roundToInt(), nights.size)
    }

    /** Part des nuits où la condition du bonus est remplie. */
    private fun rate(kind: BonusKind, nights: List<NightSummary>, streak: Int): Double = when (kind) {
        BonusKind.STREAK -> streak.coerceIn(0, 7) / 7.0
        // Ne touche que la poussière, à chaque nuit.
        BonusKind.STARDUST -> 1.0
        BonusKind.COMEBACK -> nights.zipWithNext { a, b -> b.score > a.score }.let { l -> l.count { it } / l.size.toDouble() }
        else -> nights.count { DreamScoreCalculator.conditionMet(kind, it, null) } / nights.size.toDouble()
    }

    private fun <T> subsets(items: List<T>, size: Int): List<List<T>> =
        if (size == 0) listOf(emptyList())
        else items.indices.flatMap { i -> subsets(items.subList(i + 1, items.size), size - 1).map { listOf(items[i]) + it } }
}
