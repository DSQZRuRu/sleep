package com.somnia.domain.sleep

/**
 * Énergie attendue au fil de la journée, d'après le lever, le coucher et la dette de sommeil.
 * Forme simplifiée du modèle à deux processus (pression de sommeil et horloge interne) : inertie au réveil,
 * pic du matin, creux d'après-midi, second souffle en fin de journée, puis déclin avant le coucher.
 * C'est un repère, pas une mesure.
 */
data class EnergyDay(val wakeMin: Int, val lengthMin: Int, private val anchors: List<Pair<Int, Float>>) {
    val morningPeak: Int get() = TimeMath.normalize(wakeMin + anchors[2].first)
    val dip: Int get() = TimeMath.normalize(wakeMin + anchors[3].first)
    val eveningPeak: Int get() = TimeMath.normalize(wakeMin + anchors[4].first)

    /** Début conseillé d'une sieste de 20 min ; `null` si elle tomberait à moins de 6 h du coucher. */
    val nap: Int? get() = TimeMath.normalize(wakeMin + anchors[3].first - 20).takeIf { lengthMin - anchors[3].first >= 360 }

    /** Minutes écoulées depuis le lever, ou `null` en dehors de la journée (nuit). */
    fun elapsed(minuteOfDay: Int): Int? = TimeMath.normalize(minuteOfDay - wakeMin).takeIf { it <= lengthMin }

    /** Niveau de 0 à 1, [t] minutes après le lever. */
    fun level(t: Int): Float {
        val i = anchors.indexOfLast { it.first <= t }.coerceIn(0, anchors.size - 2)
        val (t0, a) = anchors[i]
        val (t1, b) = anchors[i + 1]
        val h = (t1 - t0).toFloat()
        val k = ((t - t0) / h).coerceIn(0f, 1f)
        // Cubique d'Hermite : passe par chaque repère sans marche ni dépassement.
        val k2 = k * k
        val k3 = k2 * k
        return (2 * k3 - 3 * k2 + 1) * a + (k3 - 2 * k2 + k) * h * slope(i) + (-2 * k3 + 3 * k2) * b + (k3 - k2) * h * slope(i + 1)
    }

    /** Pente au repère [i] : nulle sur un pic ou un creux, moyenne harmonique des segments voisins ailleurs. */
    private fun slope(i: Int): Float {
        fun seg(j: Int) = (anchors[j + 1].second - anchors[j].second) / (anchors[j + 1].first - anchors[j].first)
        if (i == 0) return seg(0)
        if (i == anchors.size - 1) return seg(i - 1)
        val a = seg(i - 1)
        val b = seg(i)
        return if (a * b <= 0f) 0f else 2 * a * b / (a + b)
    }

    /** La sieste est encore utile à cette heure (elle n'est plus proposée une fois le creux passé). */
    fun napStillAhead(minuteOfDay: Int): Boolean = elapsed(minuteOfDay)?.let { it <= anchors[3].first + 30 } ?: false

    /** Ce qu'il faut en retenir à cet instant. */
    fun words(minuteOfDay: Int): String {
        val t = elapsed(minuteOfDay) ?: return "La nuit est faite pour recharger."
        return when {
            t < 60 -> "Le réveil se dissipe : lumière et eau fraîche aident."
            t < (anchors[2].first + anchors[3].first) / 2 -> "Votre meilleur moment pour ce qui demande de la concentration."
            t < (anchors[3].first + anchors[4].first) / 2 -> "Creux naturel de l'après-midi : une marche ou une courte sieste."
            t < anchors[5].first - 30 -> "Second souffle : bon moment pour bouger ou voir du monde."
            else -> "L'énergie redescend. On lève le pied avant la nuit."
        }
    }

    companion object {
        fun of(wakeMin: Int, bedMin: Int, debtMin: Int): EnergyDay? {
            val len = TimeMath.normalize(bedMin - wakeMin)
            if (len !in 480..1200) return null
            // Une dette de sommeil abaisse la courbe et creuse surtout l'après-midi.
            val tired = (debtMin / 600f).coerceIn(0f, 1f)
            fun at(share: Float) = (len * share).toInt()
            return EnergyDay(wakeMin, len, listOf(
                0 to 0.35f - 0.10f * tired, 60 to 0.60f - 0.12f * tired, at(0.23f) to 0.92f - 0.15f * tired,
                at(0.47f) to 0.55f - 0.22f * tired, at(0.70f) to 0.82f - 0.14f * tired, at(0.90f) to 0.45f - 0.10f * tired, len to 0.20f,
            ))
        }
    }
}
