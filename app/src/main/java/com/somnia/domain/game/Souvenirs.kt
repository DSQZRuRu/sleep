package com.somnia.domain.game

/** Petit objet que Brumi ramène d'une région explorée. */
data class Souvenir(val symbol: String, val name: String, val note: String)

/**
 * Souvenirs de voyage : trois par région, trouvés au tiers, aux deux tiers et à l'arrivée.
 * Tout se déduit de l'avancée de l'expédition : rien à enregistrer, les voyages déjà faits comptent.
 */
object Souvenirs {
    private val byRegion = mapOf(
        "prairie" to listOf(
            Souvenir("🪶", "Plume perdue", "Une Plumeline la cherche partout. Brumi jure qu'il allait la rendre."),
            Souvenir("🌼", "Pâquerette de nuit", "Elle se ferme le matin et s'ouvre quand on bâille."),
            Souvenir("📜", "Carte effacée", "Il n'y a presque rien dessus. C'est la meilleure carte du monde."),
        ),
        "foret" to listOf(
            Souvenir("🌰", "Gland qui ronfle", "Tout petit bruit, très grande conviction."),
            Souvenir("🍃", "Feuille-oreiller", "Encore tiède. Quelqu'un dormait dessus."),
            Souvenir("🍄", "Champignon-veilleuse", "Il s'allume quand on a peur, et s'éteint quand on dort."),
        ),
        "abysses" to listOf(
            Souvenir("🐚", "Coquillage muet", "On n'y entend pas la mer. Elle se repose."),
            Souvenir("🍾", "Message en bouteille", "« Si vous lisez ceci, allez vous coucher. »"),
            Souvenir("🎵", "Note de la berceuse", "Une seule note, mais l'Abyssin la tient depuis mardi."),
        ),
        "orage" to listOf(
            Souvenir("☂", "Parapluie trop court", "Il protège surtout les oreilles."),
            Souvenir("⚡", "Éclair apprivoisé", "Il fait encore un peu de bruit quand on le caresse."),
            Souvenir("☁", "Nuage de poche", "À déplier les jours de grand soleil."),
        ),
        "archipel" to listOf(
            Souvenir("🗝", "Clé sans porte", "Brumi a essayé toutes les îles. Il réessaiera."),
            Souvenir("🎈", "Ballon patient", "Il attend qu'on le lâche. Personne n'ose."),
            Souvenir("🔘", "Bouton de ciel", "Tombé d'un manteau de nuit. Il manque sûrement à quelqu'un."),
        ),
        "phare" to listOf(
            Souvenir("🔔", "Cloche de brume", "Elle sonne sans réveiller personne. Un vrai talent."),
            Souvenir("🏮", "Lanterne du gardien", "Onirion l'a prêtée. Pour toujours, a-t-il précisé."),
            Souvenir("⭐", "Éclat du phare", "La nuit, il tourne tout doucement."),
        ),
    )

    val total = byRegion.values.sumOf { it.size }

    fun of(region: DreamRegion): List<Souvenir> = byRegion[region.id].orEmpty()

    /** Étapes nécessaires dans une région de [steps] étapes pour trouver le souvenir n° [index]. */
    fun stepsFor(steps: Int, index: Int): Int = (steps * (index + 1) + 2) / 3

    /** Nombre de souvenirs trouvés dans la région n° [region]. */
    fun foundIn(region: Int, state: ExpeditionState): Int = when {
        region < state.regionIndex -> of(Expedition.regions[region]).size
        region > state.regionIndex -> 0
        else -> of(Expedition.regions[region]).indices.count { state.progress >= stepsFor(Expedition.regions[region].steps, it) }
    }

    fun found(state: ExpeditionState): List<Souvenir> =
        Expedition.regions.flatMapIndexed { i, r -> of(r).take(foundIn(i, state)) }

    /**
     * Souvenirs trouvés cette nuit : [state] est la position d'arrivée, [steps] les étapes gagnées
     * et [completed] le nombre de régions terminées dans la nuit.
     */
    fun justFound(state: ExpeditionState, steps: Int, completed: Int): List<Souvenir> {
        val before = state.regionIndex - completed
        if (steps <= 0 || before !in Expedition.regions.indices) return emptyList() // voyages libres : tout est déjà trouvé
        val crossed = Expedition.regions.subList(before, state.regionIndex.coerceAtMost(Expedition.regions.size)).sumOf { it.steps }
        val start = ExpeditionState(before, (state.progress + crossed - steps).coerceAtLeast(0))
        return found(state) - found(start).toSet()
    }
}
