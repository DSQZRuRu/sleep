package com.somnia.domain.sleep

import kotlin.math.roundToInt

/** Une nuit vue par les statistiques (indépendant de Room). */
data class StatNight(
    val id: Long,
    val nightDay: Long,
    /** Jour de la semaine du soir (1 = lundi … 7 = dimanche). */
    val dayOfWeek: Int,
    val bedMin: Int,
    val wakeMin: Int,
    val sleepMin: Int,
    val score: Int,
    val measured: Boolean,
    val latencyMin: Int = 0,
    val lightMin: Int = 0,
    val deepMin: Int = 0,
    val awakeMin: Int = 0,
    val exceptional: Boolean = false,
    /** Ressenti au réveil (1–5), si noté. */
    val rating: Int? = null,
)

/** Une colonne de graphique : un jour, ou une semaine agrégée en vue 90 jours. */
data class StatPoint(
    val startDay: Long,
    val sleepMin: Int?,
    val score: Int?,
    /** Coucher / lever moyens, en minutes depuis 18 h (axe continu du soir au lendemain). */
    val bedAxis: Int?,
    val wakeAxis: Int?,
    val exceptional: Boolean = false,
)

data class Kpi(val value: Int?, val previous: Int?) {
    val delta: Int? get() = if (value != null && previous != null) value - previous else null
}

data class SleepStatsResult(
    val days: Int,
    val nightsCount: Int,
    val avgSleep: Kpi,
    val avgScore: Kpi,
    val regularity: Kpi,
    val latency: Kpi,
    val deepPct: Kpi,
    /** Ressenti moyen au réveil, en dixièmes (ex. 38 = 3,8/5). */
    val rating: Kpi,
    /** Part des nuits dans la zone 7–9 h. */
    val inRangePct: Int?,
    val meanBed: Int?,
    val meanWake: Int?,
    val points: List<StatPoint>,
    /** Répartition moyenne des nuits mesurées (en %), somme = 100. */
    val stagePct: Triple<Int, Int, Int>?,
    /** Durée moyenne par jour de semaine (index 0 = lundi). */
    val weekday: List<Int?>,
    val bestId: Long?,
    val worstId: Long?,
)

object SleepStats {
    /** 18 h : origine de l'axe horaire des graphiques. */
    const val AXIS_ORIGIN = 18 * 60

    fun toAxis(minuteOfDay: Int): Int = TimeMath.normalize(minuteOfDay - AXIS_ORIGIN)
    fun fromAxis(axis: Int): Int = TimeMath.normalize(axis + AXIS_ORIGIN)

    /**
     * @param today jour courant : la période couvre les soirs [today-days, today-1].
     */
    fun compute(all: List<StatNight>, today: Long, days: Int): SleepStatsResult {
        val from = today - days
        val cur = all.filter { it.nightDay in from until today }
        val prev = all.filter { it.nightDay in (from - days) until from }

        fun avg(list: List<Int>) = if (list.isEmpty()) null else list.average().roundToInt()
        fun sleep(l: List<StatNight>) = avg(l.map { it.sleepMin })
        fun score(l: List<StatNight>) = avg(l.map { it.score })
        fun reg(l: List<StatNight>): Int? {
            val r = l.filter { !it.exceptional }
            return if (r.size < 2) null else RegularityCalculator.compute(r.map { it.bedMin }, r.map { it.wakeMin }).score
        }
        fun rating(l: List<StatNight>): Int? {
            val r = l.mapNotNull { it.rating }
            return if (r.isEmpty()) null else (r.average() * 10).roundToInt()
        }
        fun latency(l: List<StatNight>) = avg(l.filter { it.measured }.map { it.latencyMin })
        fun deep(l: List<StatNight>): Int? {
            val m = l.filter { it.measured && it.sleepMin > 0 }
            val total = m.sumOf { it.sleepMin }
            return if (total == 0) null else (m.sumOf { it.deepMin } * 100f / total).roundToInt()
        }

        val byDay = cur.groupBy { it.nightDay }
        val daily = (from until today).map { d ->
            val n = byDay[d].orEmpty()
            if (n.isEmpty()) StatPoint(d, null, null, null, null)
            else StatPoint(
                d, n.sumOf { it.sleepMin }, n.maxOf { it.score },
                n.minOf { toAxis(it.bedMin) }, n.maxOf { toAxis(it.wakeMin) }, n.any { it.exceptional },
            )
        }
        // Au-delà de 31 jours, une colonne par semaine pour rester lisible.
        val points = if (days <= 31) daily else daily.chunked(7).map { w ->
            val f = w.filter { it.sleepMin != null }
            StatPoint(
                w.first().startDay,
                avg(f.map { it.sleepMin!! }), avg(f.map { it.score!! }),
                avg(f.map { it.bedAxis!! }), avg(f.map { it.wakeAxis!! }),
            )
        }

        val measured = cur.filter { it.measured }
        val stageTotal = measured.sumOf { it.lightMin + it.deepMin + it.awakeMin }
        val stagePct = if (stageTotal == 0) null else {
            val d = (measured.sumOf { it.deepMin } * 100f / stageTotal).roundToInt()
            val a = (measured.sumOf { it.awakeMin } * 100f / stageTotal).roundToInt()
            Triple(100 - d - a, d, a)
        }

        val perNight = byDay.values.map { n -> n.sumOf { it.sleepMin } to n }
        val weekday = (1..7).map { dow -> avg(perNight.filter { it.second.first().dayOfWeek == dow }.map { it.first }) }

        val regular = cur.filter { !it.exceptional }
        return SleepStatsResult(
            days = days,
            nightsCount = byDay.size,
            avgSleep = Kpi(sleep(cur), sleep(prev)),
            avgScore = Kpi(score(cur), score(prev)),
            regularity = Kpi(reg(cur), reg(prev)),
            latency = Kpi(latency(cur), latency(prev)),
            deepPct = Kpi(deep(cur), deep(prev)),
            rating = Kpi(rating(cur), rating(prev)),
            inRangePct = if (perNight.isEmpty()) null
                else (perNight.count { it.first in 420..540 } * 100f / perNight.size).roundToInt(),
            meanBed = TimeMath.circularMean(regular.map { it.bedMin }),
            meanWake = TimeMath.circularMean(regular.map { it.wakeMin }),
            points = points,
            stagePct = stagePct,
            weekday = weekday,
            bestId = cur.maxByOrNull { it.score }?.id,
            worstId = cur.takeIf { it.size >= 2 }?.minByOrNull { it.score }?.id,
        )
    }
}
