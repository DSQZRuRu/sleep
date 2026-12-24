package com.somnia.domain.game

import com.somnia.domain.sleep.SleepType
import kotlin.random.Random

/**
 * Traces du soir : trois créatures rôdent, on choisit laquelle suivre. Si la nuit remplit sa condition,
 * elle vient à coup sûr. Les conditions sont toutes de bonnes habitudes : jamais besoin de mal dormir
 * pour rencontrer une créature du sommeil agité, elle vient justement quand on est régulier.
 */
object Tracks {
    data class Track(val creature: DreamCreature, val condition: String)

    fun condition(type: SleepType) = when (type) {
        SleepType.LIGHT -> "Dormez entre 7 h et 9 h"
        SleepType.DEEP -> "Au moins 15 % de sommeil profond, téléphone sur le matelas"
        SleepType.RESTLESS -> "Couchez-vous à l'heure habituelle (± 45 min)"
    }

    /** Traces de la soirée, les mêmes toute la journée : une par type de sommeil, d'abord des espèces inconnues. */
    fun forEvening(day: Long, owned: Set<String>): List<Track> {
        val rnd = Random(day * 7919 + 17)
        return SleepType.entries.map { type ->
            val pool = DreamCreatureCatalog.ofType(type)
            val rarity = rollRarity(rnd)
            val candidates = pool.filter { it.rarity == rarity }.ifEmpty { pool.filter { it.rarity == Rarity.COMMON } }
            // Un tirage par créature quoi qu'il arrive, pour que les autres traces ne changent pas.
            val pick = rnd.nextInt(1_000)
            val fresh = candidates.filter { it.id !in owned }.ifEmpty { candidates }
            Track(fresh[pick % fresh.size], condition(type))
        }
    }

    private fun rollRarity(rnd: Random): Rarity {
        var roll = rnd.nextInt(Rarity.entries.sumOf { it.weight })
        for (r in Rarity.entries) { if (roll < r.weight) return r; roll -= r.weight }
        return Rarity.COMMON
    }

    fun met(type: SleepType, n: NightSummary): Boolean = n.totalSleepMin >= 180 && when (type) {
        SleepType.LIGHT -> n.healthyDuration
        SleepType.DEEP -> n.deepRatio >= 0.15f
        SleepType.RESTLESS -> n.regular
    }

    /** Visiteurs de la nuit quand une trace était suivie : la créature prend la place d'une visite ordinaire. */
    fun apply(visitors: List<DreamCreature>, followed: DreamCreature?, n: NightSummary): List<DreamCreature> {
        if (followed == null || !met(followed.type, n) || visitors.any { it.id == followed.id }) return visitors
        val swap = visitors.indexOfLast { it in DreamCreatureCatalog.all && it.rarity <= followed.rarity }
        return if (swap < 0) visitors + followed else visitors.toMutableList().also { it[swap] = followed }
    }
}
