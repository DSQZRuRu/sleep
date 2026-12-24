package com.somnia.domain.game

import kotlin.math.hypot

/** Constellation d'un mois : une seule ligne, en coordonnées 0..100 (x) et 0..70 (y). */
data class Constellation(val name: String, val line: List<Pair<Float, Float>>) {
    /** [count] étoiles réparties à distance égale le long de la ligne. */
    fun stars(count: Int): List<Pair<Float, Float>> {
        if (count <= 1) return line.take(count)
        val lengths = line.zipWithNext { a, b -> hypot(b.first - a.first, b.second - a.second) }
        val total = lengths.sum()
        // Figure fermée : la dernière étoile s'arrête juste avant la première au lieu de la recouvrir.
        val gaps = if (line.first() == line.last()) count else count - 1
        return List(count) { i ->
            var left = total * i / gaps
            var s = 0
            while (s < lengths.size - 1 && left > lengths[s]) { left -= lengths[s]; s++ }
            val k = (left / lengths[s]).coerceIn(0f, 1f)
            val (a, b) = line[s] to line[s + 1]
            (a.first + (b.first - a.first) * k) to (a.second + (b.second - a.second) * k)
        }
    }
}

/**
 * Le ciel du mois : chaque nuit enregistrée allume l'étoile de son jour. Une nuit manquée laisse
 * simplement son étoile pâle. Tout se déduit de l'historique, les mois passés compris.
 */
object MonthSky {
    private fun fig(name: String, points: String) =
        Constellation(name, points.trim().split(' ').map { p -> p.split(',').let { it[0].toFloat() to it[1].toFloat() } })

    /** De janvier à décembre. */
    val figures = listOf(
        fig("La Chouette", "47,28 42,27 38,31 39,37 45,39 50,35 55,39 61,37 62,31 58,27 53,27 50,21 60,14 70,6 68,22 72,40 66,56 56,64 44,64 34,56 28,40 32,22 30,6 40,14 45,18"),
        fig("Le Cœur", "50,62 38,52 26,40 20,28 22,16 30,9 40,9 46,15 50,24 54,15 60,9 70,9 78,16 80,28 74,40 62,52 50,62"),
        fig("Le Lapin", "38,34 32,20 32,8 38,4 44,12 46,28 54,28 56,12 62,4 68,8 68,20 62,34 70,44 68,56 58,64 42,64 32,56 30,44 38,34"),
        fig("La Tulipe", "30,40 39,54 50,62 61,54 70,40 58,45 51,56 50,39 36,31 32,18 34,6 43,15 50,4 57,15 66,6 68,18 64,31 54,36"),
        fig("L'Oiseau", "10,24 20,18 28,12 38,14 44,24 56,28 70,24 86,9 93,14 80,32 66,42 52,48 38,46 28,36 22,27 10,24"),
        fig("Le Papillon", "49,17 42,8 28,4 16,10 16,24 28,33 45,33 30,40 26,52 34,62 44,56 50,45 56,56 66,62 74,52 70,40 55,33 72,33 84,24 84,10 72,4 58,8 51,20 50,37"),
        fig("La Baleine", "12,34 16,22 28,14 44,12 60,18 72,30 80,24 80,10 88,18 96,12 92,28 82,36 72,48 54,54 34,54 18,48 12,34"),
        fig("La Tortue", "24,43 28,28 42,15 58,15 72,28 76,41 81,34 87,26 95,34 90,43 78,47 68,47 66,59 58,59 56,47 42,47 40,59 32,59 30,48 16,53 9,49 24,43"),
        fig("Le Renard", "75,32 68,38 58,46 50,57 42,46 32,38 25,32 21,24 22,6 38,18 50,20 62,18 78,6 79,24 77,38 68,50 50,64 32,50 22,36"),
        fig("Le Chat", "72,42 80,38 86,50 78,62 65,64 66,48 58,34 62,22 60,6 50,14 40,14 30,6 28,22 32,34 26,48 30,64 60,64"),
        fig("Le Champignon", "44,42 41,37 16,36 20,20 34,9 50,6 66,9 80,20 84,36 59,38 62,60 50,64 38,60 40,46"),
        fig("L'Ourson", "34,14 26,6 18,12 22,24 18,40 28,56 42,63 58,63 72,56 82,40 78,24 82,12 74,6 66,14 50,10 34,14"),
    )

    fun of(month: Int): Constellation = figures[(month - 1).coerceIn(0, 11)]

    /** Étoiles allumées : jour du mois → score de la nuit commencée ce soir-là. */
    data class Sky(val year: Int, val month: Int, val days: Int, val lit: Map<Int, Int>) {
        val figure get() = of(month)
        /** Plus longue ligne tracée d'affilée. */
        val longest: Int get() {
            var best = 0; var run = 0
            for (d in 1..days) { run = if (d in lit) run + 1 else 0; best = maxOf(best, run) }
            return best
        }
        val complete get() = lit.size == days
    }
}
