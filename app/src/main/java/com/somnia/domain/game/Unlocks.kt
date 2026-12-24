package com.somnia.domain.game

/** Les jeux de l'accueil s'ouvrent un par un : la première nuit, on n'a besoin que du bouton « Dormir ». */
enum class Unlock(val nights: Int, val symbol: String, val title: String, val text: String) {
    TRACKS(1, "🐾", "Traces du soir",
        "Chaque après-midi, trois empreintes apparaissent autour du pré. Suivez-en une : si votre nuit lui plaît, la créature viendra."),
    TEA(3, "🫖", "La tisanière",
        "Vos amis cueillent pendant la journée. Le soir, composez une infusion : elle renforce l'Éclat d'une bonne nuit.");

    companion object {
        fun open(nights: Int): Set<Unlock> = entries.filter { nights >= it.nights }.toSet()
        /** Jeu qui vient tout juste de s'ouvrir avec cette nuit. */
        fun justOpened(nights: Int): Unlock? = entries.firstOrNull { it.nights == nights }
    }
}
