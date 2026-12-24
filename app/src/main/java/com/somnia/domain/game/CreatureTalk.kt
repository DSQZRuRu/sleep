package com.somnia.domain.game

/** Petites phrases des créatures, dites quand on les touche plusieurs fois : chacune a son caractère. */
object CreatureTalk {
    /** Assez court pour tenir dans une bulle au bord de l'écran. */
    const val MAX = 34

    private val lines: Map<String, List<String>> = mapOf(
        "plumeline" to listOf("Mille deux, mille trois…", "Tu respires bien, toi.", "Pfff… je m'envole !"),
        "frissonnette" to listOf("Frou-frou !", "J'aime les draps froissés.", "Déjà le matin ? Oh non."),
        "veilleuse" to listOf("Je te laisse la lumière ?", "Clic. Clac. Clic.", "Le noir, c'est joli aussi."),
        "brumelot" to listOf("Je passe, je passe…", "Tu m'as vu ? Raté.", "Il fait doux, à l'aube."),
        "songelune" to listOf("Chut… un rêve arrive.", "Ma lune penche un peu.", "Je t'en garde un beau."),
        "dormouflon" to listOf("Mmmh. Encore cinq heures.", "Compte-moi, je dors déjà.", "Ma laine ? Sers-toi."),
        "abyssin" to listOf("Blub.", "Tout est calme, en bas.", "Blub blub. Bonne nuit."),
        "mousselin" to listOf("Chut, je pousse.", "Assieds-toi, c'est moelleux.", "Un peu de rosée ?"),
        "lentorne" to listOf("À la même heure demain ?", "Doucement… on a le temps.", "J'aime les habitudes."),
        "onirion" to listOf("Je veille sur le fond.", "La chance est avec toi.", "Tu dors loin, bravo."),
        "tourbillot" to listOf("Youhou ! Encore un tour !", "J'ai perdu ta couette.", "La tête me tourne…"),
        "grignoton" to listOf("Un souci ? Miam.", "Tu pensais à demain ? Croc.", "J'ai bien mangé ce soir."),
        "cliquetis" to listOf("Toc toc. C'est l'heure ?", "Et le rituel, alors ?", "Tic, tac… au lit !"),
        "orageon" to listOf("Grrr… pardon.", "Je boude, mais j'aime bien.", "Un petit éclair ? Non ?"),
        "givrelin" to listOf("J'ai dessiné sur ta vitre.", "Brrr, c'est parfait.", "Touche : c'est frais !"),
        "flocondor" to listOf("Réveille-moi au printemps.", "Zzz… flocon… zzz.", "La neige tient chaud."),
        "lanternelle" to listOf("Je passe chez toi ce soir.", "Une lueur, un vœu.", "Joyeuses longues nuits !"),
        "citrouillon" to listOf("Bouh ! … Tu as eu peur ?", "Éteins, je suis fatigué.", "J'ai un creux. Littéralement."),
        "brumoire" to listOf("Dors. Je garde la porte.", "Je suis une ombre gentille.", "La nuit est longue. Tant mieux."),
        "bourgeonnet" to listOf("Pop ! J'ai éclos.", "Ouvre les volets, dis ?", "Ça sent le matin clair."),
        "petalune" to listOf("Je rêve en rose, et toi ?", "Je me replie bientôt.", "Un pétale pour toi."),
        "solsticelle" to listOf("Le soleil traîne, pas toi !", "Courte nuit, grand cœur.", "Tire bien les rideaux."),
        "meduzephyr" to listOf("Je flotte, tu flottes…", "Ouvre un peu la fenêtre.", "Plouf, tout doucement."),
        "opaline" to listOf("La lune te dit bonsoir.", "Je brille, tu fermes les yeux.", "À la prochaine pleine lune."),
    )
    private val byDefault = listOf("Bonne nuit, toi.", "On est bien, ici.", "Tu restes un peu ?")

    /** [touch] compte à partir de 1 : d'abord le nom, puis les phrases de la créature, en boucle. */
    fun line(creature: DreamCreature, touch: Int): String {
        val own = lines[creature.id] ?: byDefault
        val i = (touch - 1).mod(own.size + 1)
        return if (i == 0) "${creature.name} ♥" else own[i - 1]
    }
}
