package com.somnia.domain.game

/**
 * Quêtes du jour : 3 petites actions, toutes liées à de bonnes habitudes de sommeil
 * ou au lien avec Brumi. Aucune ne demande de garder l'écran allumé ni de rester au lit.
 */
enum class QuestKind(val emoji: String, val title: String, val hint: String, val reward: Int) {
    TRACK("📅", "Nuit enregistrée", "Avoir enregistré la nuit dernière (suivie, estimée ou ajoutée).", 15),
    BED_ON_TIME("🛏", "Couché à l'heure", "La nuit dernière, au lit au plus tard 15 min après l'heure idéale.", 25),
    FACTORS("📝", "Facteurs du matin", "Noter ce qui s'est passé hier sur l'écran du matin.", 10),
    LIGHT("☀", "Lumière du jour", "Valider le défi lumière du matin sur l'accueil.", 15),
    RITUAL("🌙", "Rituel du soir", "Faire la respiration du rituel du soir aujourd'hui.", 20),
    BRUMI("💜", "Câlin à Brumi", "Toucher Brumi sur l'accueil ou dans la chambre.", 5),
    TIP("📖", "Petite lecture", "Lire un conseil de la bibliothèque du Coach.", 10),
}

/** État des sources qui valident les quêtes pour la journée. */
data class QuestContext(
    val lastNightRecorded: Boolean,
    val lastNightOnTime: Boolean,
    val factorsFilled: Boolean,
    val lightDone: Boolean,
    val ritualDone: Boolean,
    val brumiTouched: Boolean,
    val tipRead: Boolean,
)

object DailyQuests {
    const val CHEST_STARDUST = 30
    const val CHEST_XP = 20

    /** Les 3 quêtes du jour : toujours une sur la nuit, puis deux autres tirées selon le jour. */
    fun forDay(epochDay: Long): List<QuestKind> {
        val night = listOf(QuestKind.TRACK, QuestKind.BED_ON_TIME)[(epochDay % 2).toInt()]
        val others = listOf(QuestKind.FACTORS, QuestKind.LIGHT, QuestKind.RITUAL, QuestKind.BRUMI, QuestKind.TIP)
        val a = others[(epochDay % others.size).toInt()]
        val b = others[((epochDay / others.size + epochDay * 3 + 1) % others.size).toInt()].let {
            if (it == a) others[(others.indexOf(a) + 2) % others.size] else it
        }
        return listOf(night, a, b)
    }

    fun done(kind: QuestKind, ctx: QuestContext): Boolean = when (kind) {
        QuestKind.TRACK -> ctx.lastNightRecorded
        QuestKind.BED_ON_TIME -> ctx.lastNightOnTime
        QuestKind.FACTORS -> ctx.factorsFilled
        QuestKind.LIGHT -> ctx.lightDone
        QuestKind.RITUAL -> ctx.ritualDone
        QuestKind.BRUMI -> ctx.brumiTouched
        QuestKind.TIP -> ctx.tipRead
    }
}

/** Offre du jour : un objet payant de la boutique à −30 %. */
object DailyDeal {
    const val DISCOUNT_PCT = 30

    fun itemFor(epochDay: Long): DecorItem {
        val paid = DecorCatalog.all.filter { !it.isDefault }
        return paid[((epochDay * 7 + 3) % paid.size).toInt()]
    }

    fun price(item: DecorItem, epochDay: Long): Int =
        if (item.id == itemFor(epochDay).id) item.price * (100 - DISCOUNT_PCT) / 100 else item.price
}
