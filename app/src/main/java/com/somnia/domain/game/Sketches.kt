package com.somnia.domain.game

/** Façon de dormir d'une créature : ce que le carnet dessine quand elle vient passer la nuit. */
enum class SleepPose(val label: String, val rarity: Rarity) {
    NODDING("Nez qui pique", Rarity.COMMON),
    SPRAWLED("Étalé sur le flanc", Rarity.COMMON),
    TUCKED("Bordé jusqu'au nez", Rarity.RARE),
    UPSIDE("Pattes en l'air", Rarity.EPIC),
}

/** Une visite : la nuit, la créature et l'Éclat de cette nuit. */
data class Visit(val creatureId: String, val sessionId: Long, val caughtAt: Long, val dream: Int)

data class Sketch(val creatureId: String, val pose: SleepPose, val firstSeen: Long, val count: Int)

data class SketchRank(val index: Int, val title: String, val needed: Int, val stardust: Int)

/**
 * Album des croquis. La pose d'une visite se déduit de la nuit et de la créature : rien à enregistrer,
 * et toutes les visites passées ont déjà leur croquis. Plus l'Éclat est haut, plus les poses rares sortent.
 */
object Sketches {
    val ranks = listOf(
        SketchRank(1, "Curieux du soir", 3, 30),
        SketchRank(2, "Crayon patient", 8, 50),
        SketchRank(3, "Guetteur de siestes", 15, 80),
        SketchRank(4, "Dessinateur de nuit", 25, 120),
        SketchRank(5, "Naturaliste des songes", 40, 180),
        SketchRank(6, "Grand carnettiste", 60, 260),
        SketchRank(7, "Mémoire de la nuit", 80, 400),
    )

    /** Chances sur 100, dans l'ordre des poses. */
    fun odds(dream: Int): List<Int> {
        val d = dream.coerceIn(0, 200)
        val upside = 4 + d / 20       // 4 à 14
        val tucked = 14 + d / 8       // 14 à 39
        val sprawled = (100 - upside - tucked) * 45 / 100
        return listOf(100 - upside - tucked - sprawled, sprawled, tucked, upside)
    }

    fun poseFor(sessionId: Long, creatureId: String, dream: Int): SleepPose {
        // Mélange explicite (SplitMix64) : le résultat ne doit jamais changer d'une version à l'autre.
        var z = sessionId * -7046029254386353131L
        for (ch in creatureId) z = (z xor ch.code.toLong()) * 1099511628211L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        z = z xor (z ushr 31)
        var roll = ((z ushr 1) % 100).toInt()
        odds(dream).forEachIndexed { i, p ->
            if (roll < p) return SleepPose.entries[i]
            roll -= p
        }
        return SleepPose.NODDING
    }

    fun album(visits: List<Visit>): List<Sketch> = visits
        .distinctBy { it.sessionId to it.creatureId }
        .groupBy { it.creatureId to poseFor(it.sessionId, it.creatureId, it.dream) }
        .map { (k, v) -> Sketch(k.first, k.second, v.minOf { it.caughtAt }, v.size) }
        .sortedByDescending { it.firstSeen }

    fun rank(count: Int): SketchRank? = ranks.lastOrNull { count >= it.needed }
    fun next(count: Int): SketchRank? = ranks.firstOrNull { count < it.needed }
    val total = (DreamCreatureCatalog.all.size + DreamCreatureCatalog.eventCreatures.size + DreamCreatureCatalog.moonCreatures.size) * SleepPose.entries.size
}
