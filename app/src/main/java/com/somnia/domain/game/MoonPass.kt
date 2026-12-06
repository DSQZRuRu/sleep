package com.somnia.domain.game

/**
 * Roue des rêves : un tour par matin, seulement si la nuit dernière a été enregistrée.
 * Les gains sont modestes : c'est une petite surprise, pas une raison de rester au lit.
 */
data class WheelPrize(val label: String, val stardust: Int = 0, val xp: Int = 0, val weight: Int)

object DreamWheel {
    val prizes = listOf(
        WheelPrize("10 ✦", stardust = 10, weight = 22),
        WheelPrize("15 XP", xp = 15, weight = 18),
        WheelPrize("20 ✦", stardust = 20, weight = 18),
        WheelPrize("30 XP", xp = 30, weight = 12),
        WheelPrize("35 ✦", stardust = 35, weight = 14),
        WheelPrize("50 XP", xp = 50, weight = 6),
        WheelPrize("60 ✦", stardust = 60, weight = 8),
        WheelPrize("150 ✦", stardust = 150, weight = 2),
    )

    /** Tire un lot à partir d'un nombre uniforme dans [0, 1). Renvoie l'index du segment. */
    fun pick(u: Double): Int {
        val total = prizes.sumOf { it.weight }
        var acc = 0.0
        prizes.forEachIndexed { i, p ->
            acc += p.weight.toDouble() / total
            if (u < acc) return i
        }
        return prizes.lastIndex
    }
}

/**
 * Pass lunaire : une saison par mois civil. On gagne des « lunes » en dormant (nuit enregistrée,
 * coucher à l'heure, bon score) et en validant les quêtes du jour. Chaque palier donne une récompense.
 */
data class PassTier(val index: Int, val required: Int, val stardust: Int, val xp: Int) {
    val label: String get() = listOfNotNull(stardust.takeIf { it > 0 }?.let { "$it ✦" }, xp.takeIf { it > 0 }?.let { "$it XP" }).joinToString(" + ")
}

data class PassNight(val onTime: Boolean, val score: Int, val exceptional: Boolean)

object MoonPass {
    const val TIER_STEP = 10
    const val QUEST_MOONS = 1
    const val CHEST_MOONS = 2

    val tiers: List<PassTier> = (1..10).map { i ->
        val req = i * TIER_STEP
        when {
            i == 10 -> PassTier(i, req, 200, 100)
            i == 5 -> PassTier(i, req, 80, 40)
            i % 2 == 0 -> PassTier(i, req, 0, 20 + i * 3)
            else -> PassTier(i, req, 20 + i * 5, 0)
        }
    }

    /** Lunes d'une nuit : 2 pour l'avoir enregistrée, +1 couché à l'heure, +1 score ≥ 75. */
    fun nightMoons(n: PassNight): Int =
        2 + (if (n.onTime || n.exceptional) 1 else 0) + (if (n.score >= 75) 1 else 0)

    fun moons(nights: List<PassNight>, questMoons: Int): Int = nights.sumOf { nightMoons(it) } + questMoons

    fun reached(moons: Int): List<PassTier> = tiers.filter { moons >= it.required }

    /** Nom poétique de la saison selon le mois (1..12). */
    fun seasonName(month: Int): String = listOf(
        "Lune des Neiges", "Lune de Glace", "Lune des Bourgeons", "Lune Rose", "Lune des Fleurs", "Lune des Fraises",
        "Lune du Tonnerre", "Lune des Étoiles filantes", "Lune des Moissons", "Lune du Chasseur", "Lune des Brumes", "Lune Froide",
    )[(month - 1).coerceIn(0, 11)]
}
