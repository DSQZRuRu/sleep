package com.somnia.domain.tips

import com.somnia.domain.sleep.TimeMath

/** Une étape du plan du soir : heure (minutes depuis minuit, optionnelle), action et raison. */
data class PlanItem(val emoji: String, val timeMin: Int?, val title: String, val reason: String)

/** Plan personnalisé pour ce soir, calculé à partir du profil et des dernières nuits. */
object CoachPlan {
    fun tonight(
        idealBedMin: Int,
        wakeMin: Int,
        debtSuggestionMin: Int,
        latencyMin: Int,
        caffeineHurts: Boolean,
        screensHurt: Boolean,
    ): List<PlanItem> {
        val bed = TimeMath.normalize(idealBedMin - debtSuggestionMin)
        val items = mutableListOf<PlanItem>()
        items += PlanItem("☕", TimeMath.normalize(bed - 6 * 60), "Dernière caféine",
            if (caffeineHurts) "Vos propres nuits le confirment : la caféine tardive vous fait moins bien dormir."
            else "400 mg de caféine 6 h avant le coucher réduisent encore le sommeil d'environ une heure (Drake et al., 2013).")
        items += PlanItem("📱", TimeMath.normalize(bed - 60), "Écrans posés",
            if (screensHurt) "Vos tendances montrent que les écrans tardifs retardent votre endormissement."
            else "La lumière des écrans retarde la mélatonine et l'endormissement (Chang et al., 2015).")
        items += PlanItem("🌙", TimeMath.normalize(bed - 30), "Rituel du soir",
            "Trois minutes de respiration lente avec Brumi pour faire baisser la pression.")
        items += PlanItem("🛏", bed, "Au lit",
            if (debtSuggestionMin > 0) "$debtSuggestionMin min plus tôt que d'habitude pour réduire votre dette de sommeil en douceur."
            else "Heure calculée sur vos cycles d'environ 90 min et votre temps d'endormissement.")
        if (latencyMin >= 25) {
            items += PlanItem("⏳", null, "Pas endormi après 20 min ? Relevez-vous",
                "Vous mettez en moyenne $latencyMin min à vous endormir. Le contrôle du stimulus (se lever, activité calme, revenir quand " +
                    "la somnolence arrive) est l'une des techniques les plus efficaces contre l'insomnie (Edinger et al., 2021).")
        }
        items += PlanItem("☀", TimeMath.normalize(wakeMin + 60), "Lumière du matin",
            "10 à 20 min de lumière naturelle dans l'heure qui suit le lever avancent l'horloge interne : on s'endort plus tôt le soir.")
        return items
    }

    /** Où l'on en est dans la soirée. [next] : prochaine étape ; [asleepTime] : l'heure du coucher est passée. */
    data class Now(val done: Set<PlanItem>, val next: PlanItem?, val inMin: Int, val asleepTime: Boolean)

    /** La journée du plan va d'un lever (+ 90 min, une fois la lumière du matin prise) au suivant. */
    fun at(plan: List<PlanItem>, nowMin: Int, wakeMin: Int): Now {
        val origin = wakeMin + 90
        fun axis(m: Int) = TimeMath.normalize(m - origin)
        val timed = plan.filter { it.timeMin != null }
        val done = timed.filter { axis(it.timeMin!!) <= axis(nowMin) }.toSet()
        val next = timed.filter { it !in done }.minByOrNull { axis(it.timeMin!!) }
        val bed = timed.firstOrNull { it.title == "Au lit" }?.timeMin
        return Now(done, next, next?.let { TimeMath.normalize(it.timeMin!! - nowMin) } ?: 0,
            asleepTime = bed != null && axis(nowMin) >= axis(bed) && axis(nowMin) < axis(wakeMin))
    }
}

/** Nuit vue par un programme du coach. */
data class ProgramNight(
    val nightDay: Long,
    val bedtimeMin: Int,
    val totalSleepMin: Int,
    val latencyMin: Int,
    val ritualDone: Boolean,
)

enum class ProgramKind { REGULARITY, ADVANCE, FALL_ASLEEP, DEBT }

data class CoachProgram(
    val id: String,
    val kind: ProgramKind,
    val emoji: String,
    val title: String,
    val description: String,
    val required: Int,
    val rewardStardust: Int,
) {
    val days: Int get() = 7
}

data class ProgramDay(val day: Long, val success: Boolean?, val mission: String)

data class ProgramProgress(
    val days: List<ProgramDay>,
    val successes: Int,
    val finished: Boolean,
    val succeeded: Boolean,
    val todayIndex: Int,
)

/**
 * Programmes de 7 jours : chaque soir une mission, vérifiée automatiquement sur la nuit enregistrée.
 * [anchorBedMin] est l'heure de coucher de référence au lancement (habituelle), [idealBedMin] la cible.
 */
object CoachPrograms {
    val all = listOf(
        CoachProgram("regularity", ProgramKind.REGULARITY, "🔁", "Régularité",
            "Couchez-vous à la même heure (±30 min) 5 soirs sur 7. La régularité est l'un des meilleurs prédicteurs d'un sommeil réparateur.",
            required = 5, rewardStardust = 150),
        CoachProgram("advance", ProgramKind.ADVANCE, "⏪", "Avancer mon coucher",
            "Votre coucher avance de 15 min tous les deux soirs vers l'heure idéale. Petits pas : l'horloge interne suit sans résister.",
            required = 5, rewardStardust = 200),
        CoachProgram("fall_asleep", ProgramKind.FALL_ASLEEP, "🌬", "S'endormir plus vite",
            "Faites le rituel du soir (respiration avec Brumi) avant de lancer la nuit, 5 soirs sur 7.",
            required = 5, rewardStardust = 150),
        CoachProgram("debt", ProgramKind.DEBT, "🔋", "Rattraper ma dette",
            "Dormez presque toute votre durée idéale (à 30 min près) 5 nuits sur 7. On rattrape un peu chaque nuit, pas avec une grosse grasse matinée.",
            required = 5, rewardStardust = 200),
    )

    /** Le programme le plus utile d'après vos nuits, avec la raison. [habitualBedMin] null = pas encore de nuits. */
    fun recommended(debtMin: Int, latencyMin: Int, habitualBedMin: Int?, idealBedMin: Int): Pair<CoachProgram, String> {
        val late = habitualBedMin?.let { TimeMath.diff(it, idealBedMin) } ?: 0
        val (id, why) = when {
            late in 45..240 -> "advance" to "Vous vous couchez environ ${TimeMath.formatDuration(late)} après votre heure idéale."
            debtMin >= 120 -> "debt" to "Il vous manque ${TimeMath.formatDuration(debtMin)} de sommeil sur vos dernières nuits."
            latencyMin >= 25 -> "fall_asleep" to "Vous mettez en moyenne $latencyMin min à vous endormir."
            else -> "regularity" to "Des horaires stables sont la meilleure base pour bien dormir."
        }
        return byId(id)!! to why
    }

    /**
     * Le soir dont la mission est en cours. Après minuit, tant qu'on n'a ni dormi ni dépassé le lever,
     * c'est encore celui de la veille ; ensuite, c'est le soir qui vient.
     */
    fun currentEvening(today: Long, nowMin: Int, wakeMin: Int, lastNightRecorded: Boolean): Long =
        if (nowMin < wakeMin && wakeMin <= 14 * 60 && !lastNightRecorded) today - 1 else today

    fun byId(id: String?) = all.firstOrNull { it.id == id }

    /** Heure cible du soir n° [dayIndex] pour « Avancer mon coucher ». */
    fun advanceTarget(anchorBedMin: Int, idealBedMin: Int, dayIndex: Int): Int {
        val remaining = TimeMath.diff(anchorBedMin, idealBedMin) // > 0 : on se couche plus tard que l'idéal
        if (remaining <= 0) return idealBedMin
        val step = minOf(remaining, 15 * (dayIndex / 2 + 1))
        return TimeMath.normalize(anchorBedMin - step)
    }

    fun mission(p: CoachProgram, dayIndex: Int, anchorBedMin: Int, idealBedMin: Int, needMin: Int): String = when (p.kind) {
        ProgramKind.REGULARITY -> "Au lit entre ${TimeMath.format(anchorBedMin - 30)} et ${TimeMath.format(anchorBedMin + 30)}"
        ProgramKind.ADVANCE -> "Au lit avant ${TimeMath.format(advanceTarget(anchorBedMin, idealBedMin, dayIndex) + 15)}"
        ProgramKind.FALL_ASLEEP -> "Rituel du soir puis nuit lancée dans les 2 h"
        ProgramKind.DEBT -> "Dormir au moins ${TimeMath.formatDuration(needMin - 30)}"
    }

    private fun success(p: CoachProgram, n: ProgramNight, dayIndex: Int, anchorBedMin: Int, idealBedMin: Int, needMin: Int): Boolean =
        when (p.kind) {
            ProgramKind.REGULARITY -> TimeMath.absDiff(n.bedtimeMin, anchorBedMin) <= 30
            ProgramKind.ADVANCE -> TimeMath.diff(n.bedtimeMin, advanceTarget(anchorBedMin, idealBedMin, dayIndex)) <= 15
            ProgramKind.FALL_ASLEEP -> n.ritualDone
            ProgramKind.DEBT -> n.totalSleepMin >= needMin - 30
        }

    fun evaluate(
        p: CoachProgram, startDay: Long, today: Long, nights: List<ProgramNight>,
        anchorBedMin: Int, idealBedMin: Int, needMin: Int,
    ): ProgramProgress {
        val days = (0 until p.days).map { i ->
            val day = startDay + i
            val night = nights.filter { it.nightDay == day }
            val status = when {
                night.any { success(p, it, i, anchorBedMin, idealBedMin, needMin) } -> true
                night.isNotEmpty() || day < today -> false
                else -> null
            }
            ProgramDay(day, status, mission(p, i, anchorBedMin, idealBedMin, needMin))
        }
        val successes = days.count { it.success == true }
        val finished = today > startDay + p.days - 1 || days.none { it.success == null }
        return ProgramProgress(days, successes, finished, successes >= p.required, (today - startDay).toInt().coerceIn(0, p.days - 1))
    }
}
