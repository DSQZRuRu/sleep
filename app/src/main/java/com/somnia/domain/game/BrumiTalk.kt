package com.somnia.domain.game

import com.somnia.domain.sleep.DayPhase
import kotlin.random.Random

/** Petites phrases de Brumi quand on le touche, selon le moment et votre dernière nuit. */
object BrumiTalk {
    fun line(phase: DayPhase, mood: CompanionMood, debtMin: Int, minutesToBed: Int?, random: Random = Random.Default, around: Around = Around()): String {
        val pool = mutableListOf<String>()
        when (phase) {
            DayPhase.DAWN -> pool += listOf("Bonjour ! Un peu de lumière du matin et on démarre bien.", "*s'étire* … Déjà le matin ?", "Tu as rêvé de quoi ?")
            DayPhase.DAY -> pool += listOf("Hihi, ça chatouille !", "Je garde la chambre en attendant ce soir.", "Une petite marche dehors, ça aide à mieux dormir ce soir.")
            DayPhase.DUSK -> pool += listOf("Le ciel devient tout orange… bientôt l'heure du rituel ?", "*bâille* On baisse les lumières ?", "Je prépare l'oreiller !")
            DayPhase.NIGHT -> pool += listOf("Zzz… *ouvre un œil* … Il est tard, tu sais.", "Chut, les créatures du rêve arrivent…", "*marmonne* … encore cinq minutes…")
        }
        when (mood) {
            CompanionMood.RADIANT -> pool += "Je me sens tout pétillant grâce à tes nuits !"
            CompanionMood.TIRED -> pool += "Je suis un peu fatigué… on se couche à l'heure ce soir ?"
            else -> Unit
        }
        if (debtMin >= 120 && phase != DayPhase.NIGHT) pool += "On a un peu de sommeil en retard. Pas grave : on avance juste le coucher un tout petit peu."
        if (minutesToBed != null && minutesToBed in 1..45) pool += "Plus que $minutesToBed minutes avant l'heure idéale !"
        pool += aboutAround(phase, around)
        return pool[random.nextInt(pool.size)]
    }

    /** Bulle affichée à l'ouverture. La nuit, Brumi dort : il ne dit pas bonjour. [short] : petits écrans. */
    fun greeting(phase: DayPhase, hour: Int, mood: CompanionMood, debtMin: Int, short: Boolean): String {
        if (phase == DayPhase.NIGHT) return if (short) "Zzz… On dort ?" else "Zzz… *ouvre un œil* … Il est tard. On va dormir ?"
        val hello = when (hour) { in 5..11 -> "Bonjour"; in 12..17 -> "Bon après-midi"; else -> "Bonsoir" }
        return if (short) "$hello !" else "$hello ! ${CompanionLogic.message(mood, debtMin)}"
    }

    /** Ce que Brumi voit autour de lui : ses amis installés, une créature qui guette, la saison en cours. */
    data class Around(val friends: List<String> = emptyList(), val lurking: Boolean = false, val eventId: String? = null)

    internal fun aboutAround(phase: DayPhase, a: Around): List<String> = buildList {
        val awake = phase != DayPhase.NIGHT
        a.friends.forEach { f ->
            if (awake) { add("$f m'a encore piqué ma place sur le coussin."); add("$f et moi, on a compté les nuages. On s'est trompés à douze.") }
            else add("Chut… $f vient juste de s'endormir.")
        }
        if (a.friends.size >= 2 && awake) add("${a.friends[0]} et ${a.friends[1]} jouent à cache-cache. Personne ne cherche.")
        if (a.lurking) { add("Ne te retourne pas… il y a quelqu'un derrière le buisson."); add("Si tu dors bien, je crois qu'on aura de la visite.") }
        when (a.eventId) {
            "givres" -> add(if (awake) "Regarde les petites lumières ! J'en ai mangé une. Non, c'est faux." else "Il neige peut-être. Je reste sous la couette.")
            "lueurs" -> add("Les lanternes bougent toutes seules. Je n'ai pas peur. Presque pas.")
            "eveil" -> add("Ça sent les fleurs ! La lumière du matin revient, profites-en.")
            "courtes" -> add("Les soirées sont longues, mais l'oreiller t'attend à la même heure.")
        }
    }
}

/** Saison pour la météo de la fenêtre (hémisphère nord). */
enum class Season { WINTER, SPRING, SUMMER, AUTUMN;
    companion object {
        fun of(month: Int, day: Int): Season = when {
            month == 12 && day >= 1 || month in 1..2 -> WINTER
            month in 3..5 -> SPRING
            month in 6..8 -> SUMMER
            else -> AUTUMN
        }
    }
}
