package com.somnia.domain

import com.somnia.domain.game.BonusKind
import com.somnia.domain.game.CompanionStage
import com.somnia.domain.game.DecorCatalog
import com.somnia.domain.game.DecorSlot
import com.somnia.domain.game.DreamScoreCalculator
import com.somnia.domain.game.Expedition
import com.somnia.domain.game.ExpeditionState
import com.somnia.domain.game.GameSnapshot
import com.somnia.domain.game.NightSummary
import com.somnia.domain.game.RewardEngine
import com.somnia.domain.game.StreakState
import com.somnia.domain.sleep.FactorInsights
import com.somnia.domain.sleep.FactorNight
import com.somnia.domain.sleep.MoonPhase
import com.somnia.domain.sleep.SleepFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZonedDateTime
import java.time.ZoneOffset

class FeaturesTest {
    private fun night(score: Int = 80, sleep: Int = 450, bed: Int = 23 * 60) = NightSummary(
        sessionId = 1, nightDay = 1, bedtimeMin = bed, wakeMin = 7 * 60, totalSleepMin = sleep,
        efficiency = 0.92f, score = score, deepRatio = 0.18f, restless = false, targetBedMin = 23 * 60, targetWakeMin = 7 * 60,
    )

    private fun ms(y: Int, m: Int, d: Int, h: Int) = ZonedDateTime.of(y, m, d, h, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun moonPhaseMatchesKnownDates() {
        // Pleine lune du 24 novembre 2026 et nouvelle lune du 9 novembre 2026.
        assertTrue(MoonPhase.isFullMoon(ms(2026, 11, 24, 15)))
        assertFalse(MoonPhase.isFullMoon(ms(2026, 11, 9, 7)))
        val f = MoonPhase.fraction(ms(2026, 11, 9, 7))
        assertTrue("nouvelle lune attendue, fraction=$f", f < 0.05 || f > 0.95)
    }

    @Test
    fun factorInsightsNeedEnoughNights() {
        val sport = setOf(SleepFactor.SPORT)
        val nights = List(4) { FactorNight(sport, 8, 470, 82) } + List(4) { FactorNight(emptySet(), 20, 430, 72) }
        val insight = FactorInsights.compute(nights).first { it.factor == SleepFactor.SPORT }
        assertEquals(-12, insight.latencyDelta)
        assertEquals(40, insight.sleepDelta)
        assertTrue(insight.notable)
        assertTrue(FactorInsights.compute(nights.take(5)).none { it.factor == SleepFactor.SPORT })
    }

    @Test
    fun phoneOnNightstandIsDetected() {
        assertTrue(FactorInsights.phoneProbablyNotOnBed(List(300) { 0.5f }))
        assertFalse(FactorInsights.phoneProbablyNotOnBed(List(300) { if (it % 20 == 0) 12f else 0f }))
    }

    @Test
    fun expeditionCompletesRegionsAndCarriesOver() {
        val r = Expedition.advance(ExpeditionState(0, 2), 3) // prairie : 3 étapes
        assertEquals(1, r.state.regionIndex)
        assertEquals(2, r.state.progress)
        assertEquals("prairie", r.completed.single().id)
        assertEquals(0, Expedition.stepsForNight(night(sleep = 120)))
        assertEquals(3, Expedition.stepsForNight(night()))
        val end = Expedition.advance(ExpeditionState(Expedition.regions.size, 9), 11)
        assertEquals(160, end.stardust) // 2 voyages libres
    }

    @Test
    fun decorDefaultsAndBonus() {
        val layout = DecorCatalog.layout(mapOf(DecorSlot.QUILT to "quilt_stars"))
        assertEquals("quilt_stars", layout.getValue(DecorSlot.QUILT).id)
        assertTrue(layout.getValue(DecorSlot.LAMP).isDefault)
        val d = DreamScoreCalculator.compute(night(), null, 0, emptyList(), CompanionStage.EGG, null, layout.values.toList())
        assertEquals(82, d.total) // couette étoilée +3 % si profond ≥ 15 %
        assertTrue(DecorCatalog.all.filter { it.bonus != null }.all { it.bonusPct in 1..3 && it.bonus != BonusKind.STARDUST || it.bonusPct <= 3 })
    }

    @Test
    fun ritualXpOnlyWithRealSleep() {
        val snap = GameSnapshot(0, StreakState(), 0, emptySet(), 0, emptySet(), 0, emptySet())
        val ok = RewardEngine.process(night(), listOf(night()), snap, 1, 0, ritualDone = true)
        assertTrue(ok.xpLines.any { it.label == "Rituel du soir" })
        val short = RewardEngine.process(night(sleep = 100), listOf(night()), snap, 1, 0, ritualDone = true)
        assertTrue(short.xpLines.none { it.label == "Rituel du soir" })
    }
}

class DayCycleTest {
    private val wake = 7 * 60
    private val bed = 23 * 60

    @Test
    fun phasesFollowPersonalSchedule() {
        assertEquals(com.somnia.domain.sleep.DayPhase.NIGHT, com.somnia.domain.sleep.DayCycle.phase(3 * 60, wake, bed))
        assertEquals(com.somnia.domain.sleep.DayPhase.DAWN, com.somnia.domain.sleep.DayCycle.phase(7 * 60, wake, bed))
        assertEquals(com.somnia.domain.sleep.DayPhase.DAY, com.somnia.domain.sleep.DayCycle.phase(14 * 60, wake, bed))
        assertEquals(com.somnia.domain.sleep.DayPhase.DUSK, com.somnia.domain.sleep.DayCycle.phase(21 * 60, wake, bed))
        // Coucher idéal à 0 h 30 : à 23 h c'est encore le crépuscule.
        assertEquals(com.somnia.domain.sleep.DayPhase.DUSK, com.somnia.domain.sleep.DayCycle.phase(23 * 60, wake, 30))
    }

    @Test
    fun weightsBlendAroundBoundaries() {
        val mid = com.somnia.domain.sleep.DayCycle.weights(20 * 60, wake, bed) // changement jour → crépuscule à 20 h
        assertEquals(0.5f, mid.getValue(com.somnia.domain.sleep.DayPhase.DAY), 0.01f)
        assertEquals(0.5f, mid.getValue(com.somnia.domain.sleep.DayPhase.DUSK), 0.01f)
        val noon = com.somnia.domain.sleep.DayCycle.weights(12 * 60, wake, bed)
        assertEquals(1f, noon.getValue(com.somnia.domain.sleep.DayPhase.DAY), 0.001f)
        for (m in 0 until 1440 step 7) {
            assertEquals(1f, com.somnia.domain.sleep.DayCycle.weights(m, wake, bed).values.sum(), 0.001f)
        }
    }
}

class SimulatorAndFragmentsTest {
    @Test
    fun simulatedNightLooksLikeARealNight() {
        val epochs = com.somnia.domain.sleep.NightSimulator.generate(0L, 480, seed = 42)
        val a = com.somnia.domain.sleep.SleepStageClassifier.classify(epochs)
        assertTrue("sommeil ${a.totalSleepMin}", a.totalSleepMin in 400..470)
        assertTrue("profond ${a.deepMin}", a.deepMin >= 60)
        assertTrue(a.latencyMin in 5..30)
    }

    @Test
    fun fragmentsAreStablePerNight() {
        val f1 = com.somnia.domain.game.DreamFragments.forNight(12, com.somnia.domain.sleep.SleepType.DEEP)
        assertEquals(f1, com.somnia.domain.game.DreamFragments.forNight(12, com.somnia.domain.sleep.SleepType.DEEP))
        assertTrue(f1.isNotBlank())
    }
}

class DebtAndJetlagTest {
    @Test
    fun debtAccumulatesAndSuggestsGently() {
        val r = com.somnia.domain.sleep.SleepDebt.compute(List(7) { 390 }, 450) // 1 h de moins par nuit
        assertEquals(420, r.debtMin)
        assertEquals(30, r.suggestionMin)
        assertEquals(0, com.somnia.domain.sleep.SleepDebt.compute(List(7) { 460 }, 450).debtMin)
        // un surplus ne compense qu'à moitié
        assertEquals(30, com.somnia.domain.sleep.SleepDebt.compute(listOf(390, 510), 450).debtMin)
    }

    @Test
    fun recoveryNightsAndNapsReduceTheDebt() {
        val debt = com.somnia.domain.sleep.SleepDebt
        val short = listOf(94L to 390, 95L to 390, 96L to 390)
        assertEquals(180, debt.recent(short, emptyList(), 100, 450)!!.debtMin)
        // La nuit de récupération est la dernière : elle compte, quel que soit l'ordre de la liste.
        assertEquals(120, debt.recent((short + (97L to 570)).reversed(), emptyList(), 100, 450)!!.debtMin)
        // Une sieste complète la nuit qui la précède ; sans nuit connue, elle est ignorée.
        assertEquals(150, debt.recent(short, listOf(95L to 30, 98L to 60), 100, 450)!!.debtMin)
        // Des nuits d'il y a trois semaines ne disent rien de la fatigue d'aujourd'hui.
        assertEquals(null, debt.recent(short, emptyList(), 120, 450))
    }

    @Test
    fun socialJetlagComparesWeekendAndWeekdays() {
        fun n(d: Int, b: Int, w: Int) = com.somnia.domain.sleep.SocialJetlag.Night(d, b, w)
        val nights = listOf(n(1, 23 * 60, 7 * 60), n(2, 23 * 60, 7 * 60), n(5, 1 * 60, 10 * 60), n(6, 1 * 60, 10 * 60))
        val r = com.somnia.domain.sleep.SocialJetlag.compute(nights)!!
        assertEquals(150, r.minutes) // milieu 3 h → 5 h 30
    }
}

class SleepGapFinderTest {
    private val min = 60_000L
    private val start = 1_000 * min // lancement du suivi

    @Test
    fun detectsSleepBeforeLaunch() {
        // dernier usage à -155 min, rien, puis déverrouillage à -3 min et -2 min, lancement.
        val gap = com.somnia.domain.sleep.SleepGapFinder.find(listOf(start - 200 * min, start - 155 * min, start - 3 * min, start - 2 * min), start)!!
        assertEquals(start - 155 * min, gap.asleepFrom)
        assertEquals(start - 3 * min, gap.wokeAt)
        assertEquals(152, gap.minutes)
    }

    @Test
    fun noGapWhenPhoneWasUsedUntilLaunch() {
        val busy = (0..60).map { start - it * 4 * min }
        assertEquals(null, com.somnia.domain.sleep.SleepGapFinder.find(busy, start))
    }

    @Test
    fun noGapWithoutWakeUpBeforeLaunch() {
        // dernier usage 2 h avant le lancement : pas de « réveil pour lancer » détectable
        assertEquals(null, com.somnia.domain.sleep.SleepGapFinder.find(listOf(start - 120 * min), start))
    }
}

class UsageNightEstimatorTest {
    private val UsageNightEstimator = com.somnia.domain.sleep.UsageNightEstimator
    private val h = 3_600_000L
    private fun mod(ts: Long) = ((ts / 60_000L) % 1440).toInt()

    @Test
    fun lateBedtimeAndAfternoonWake() {
        // jour 0 minuit = 0. Usage la soirée jusqu'à 7 h du matin (jour 1), lever à 15 h.
        val day1 = 24 * h
        val uses = listOf(20 * h, 22 * h, day1 + 2 * h, day1 + 6 * h, day1 + 7 * h, day1 + 15 * h, day1 + 15 * h + 600_000L)
        val n = UsageNightEstimator.estimate(uses, ::mod)!!
        assertEquals(day1 + 7 * h, n.start)
        assertEquals(day1 + 15 * h, n.end)
    }

    @Test
    fun ignoresAfternoonBreaks() {
        // pause de 4 h l'après-midi (14 h → 18 h) : pas une nuit
        val uses = listOf(11 * h + 1_800_000L, 14 * h, 18 * h, 19 * h)
        assertEquals(null, UsageNightEstimator.estimate(uses, ::mod))
    }
}

class CreatureStarsTest {
    private val S = com.somnia.domain.game.CreatureStars

    @Test
    fun duplicatesFillStars() {
        val r = S.addDuplicates(com.somnia.domain.game.Rarity.COMMON, 0, 0, 2) // 2 doublons → ★1
        assertEquals(1, r.stars); assertEquals(0, r.shards); assertEquals(1, r.gained)
        val r2 = S.addDuplicates(com.somnia.domain.game.Rarity.COMMON, 1, 0, 2) // ★2 demande 3
        assertEquals(1, r2.stars); assertEquals(2, r2.shards)
    }

    @Test
    fun overflowAfterFiveStars() {
        val r = S.addDuplicates(com.somnia.domain.game.Rarity.LEGENDARY, 0, 0, 10) // 1+1+1+2+3 = 8 pour ★5
        assertEquals(5, r.stars); assertEquals(2, r.overflow); assertEquals(0, r.shards)
    }

    @Test
    fun starsRaiseBonus() {
        val c = com.somnia.domain.game.DreamCreatureCatalog.byId("onirion")!! // légendaire : base 12, +3 par étape
        assertEquals(12, com.somnia.domain.game.CreatureProgression.bonusPct(c, 1, 0))
        assertEquals(18, com.somnia.domain.game.CreatureProgression.bonusPct(c, 1, 2))
    }
}

class ExceptionalNightTest {
    @Test
    fun exceptionalNightPausesStreak() {
        fun n(day: Long, bed: Int, exc: Boolean = false) = com.somnia.domain.game.NightSummary(
            day, day, bed, 7 * 60, 450, 0.9f, 80, 0.18f, false, 23 * 60, 7 * 60, exceptional = exc,
        )
        var s = com.somnia.domain.game.StreakState()
        s = com.somnia.domain.game.StreakManager.apply(s, n(10, 23 * 60)).state
        s = com.somnia.domain.game.StreakManager.apply(s, n(11, 23 * 60)).state
        val r = com.somnia.domain.game.StreakManager.apply(s, n(12, 7 * 60, exc = true)) // coucher à 7 h, exceptionnel
        assertEquals(2, r.state.current)
        assertFalse(r.broken)
        val next = com.somnia.domain.game.StreakManager.apply(r.state, n(13, 23 * 60))
        assertEquals(3, next.state.current)
    }
}

class AutoNightTrimmerTest {
    private val A = com.somnia.domain.sleep.SleepStage.AWAKE
    private val L = com.somnia.domain.sleep.SleepStage.LIGHT

    @Test
    fun ignoresStillPhoneBeforeRealNight() {
        // 0-179 : téléphone immobile (pris pour du sommeil), 180-209 : usage, 210-689 : vraie nuit
        val stages = List(180) { L } + List(30) { A } + List(480) { L }
        val used = List(690) { it in 180..209 }
        assertEquals(209, com.somnia.domain.sleep.AutoNightTrimmer.startIndex(stages, used))
    }

    @Test
    fun keepsNightWithShortWakeUp() {
        // nuit avec un réveil de 8 min au milieu (coup d'œil au téléphone)
        val stages = List(15) { A } + List(170) { L } + List(8) { A } + List(280) { L }
        val used = List(stages.size) { it == 10 || it in 186..190 }
        assertEquals(10, com.somnia.domain.sleep.AutoNightTrimmer.startIndex(stages, used))
    }
}

class NightMergerTest {
    private val L = com.somnia.domain.sleep.SleepStage.LIGHT
    private val A = com.somnia.domain.sleep.SleepStage.AWAKE

    @Test
    fun mergesTrackedAndManualParts() {
        val min = 60_000L
        // 1re partie mesurée : 10 min d'éveil puis 340 min de sommeil ; réveil, 5 min d'écart ; 2e partie de 180 min sans mesure.
        val p1 = com.somnia.domain.sleep.NightMerger.Part(0, 350, List(10) { A } + List(340) { L })
        val p2 = com.somnia.domain.sleep.NightMerger.Part(355 * min, 180, null)
        val m = com.somnia.domain.sleep.NightMerger.merge(listOf(p2, p1), latencyMin = 15)
        assertEquals(0L, m.start)
        assertEquals(5, m.gapMinutes)
        assertEquals(340 + 165, m.analysis.totalSleepMin)
        assertEquals(10, m.analysis.latencyMin)
        assertEquals(1, m.analysis.awakenings) // le réveil de l'alarme (5 + 15 min)
    }
}

class StreakRulesTest {
    private fun n(day: Long, bed: Int, sleep: Int = 420) = com.somnia.domain.game.NightSummary(
        day, day, bed, 9 * 60, sleep, 0.9f, 70, 0.15f, false, 0, 8 * 60,
    )

    @Test
    fun lateButStableRhythmCountsAsRegular() {
        // coucher idéal minuit, mais coucher stable vers 1 h 45 : régulier grâce à l'habitude
        val nights = (1L..10L).map { n(it, 105 + (it % 3).toInt() * 10) }
        val s = com.somnia.domain.game.StreakReplay.replay(nights)
        assertTrue("série ${s.current}", s.current >= 7)
    }

    @Test
    fun shortNightsAreNotRegular() {
        val nights = (1L..6L).map { n(it, 0, sleep = 240) }
        assertEquals(0, com.somnia.domain.game.StreakReplay.replay(nights).current)
    }

    @Test
    fun trackingStreakCountsConsecutiveRecordedNights() {
        val r = com.somnia.domain.game.TrackingStreak.compute((1L..14L).toSet() - 5L, today = 15)
        assertEquals(9, r.current)
        assertEquals(9, r.best)
    }
}

class CoachTest {
    @Test
    fun advanceProgramMovesBedtimeGradually() {
        val anchor = 90 // 1 h 30
        val ideal = 0 // minuit
        assertEquals(75, com.somnia.domain.tips.CoachPrograms.advanceTarget(anchor, ideal, 0))
        assertEquals(60, com.somnia.domain.tips.CoachPrograms.advanceTarget(anchor, ideal, 2))
        assertEquals(0, com.somnia.domain.tips.CoachPrograms.advanceTarget(anchor, ideal, 12))
    }

    @Test
    fun regularityProgramCountsSuccesses() {
        val p = com.somnia.domain.tips.CoachPrograms.byId("regularity")!!
        val nights = (0L..6L).map { com.somnia.domain.tips.ProgramNight(100 + it, if (it == 3L) 180 else 90, 420, 15, false) }
        val r = com.somnia.domain.tips.CoachPrograms.evaluate(p, 100, 107, nights, anchorBedMin = 90, idealBedMin = 0, needMin = 450)
        assertEquals(6, r.successes)
        assertTrue(r.finished && r.succeeded)
    }

    @Test
    fun planIncludesBedtimeAndCaffeine() {
        val plan = com.somnia.domain.tips.CoachPlan.tonight(23 * 60, 7 * 60, 20, 30, caffeineHurts = false, screensHurt = false)
        assertTrue(plan.any { it.title == "Au lit" && it.timeMin == 23 * 60 - 20 })
        assertTrue(plan.any { it.title == "Dernière caféine" && it.timeMin == 17 * 60 - 20 })
        assertTrue(plan.any { it.emoji == "⏳" }) // latence élevée
    }

    @Test
    fun planKnowsWhatTimeItIs() {
        val plan = com.somnia.domain.tips.CoachPlan.tonight(23 * 60 + 30, 7 * 60, 0, 10, caffeineHurts = false, screensHurt = false)
        fun at(h: Int, m: Int = 0) = com.somnia.domain.tips.CoachPlan.at(plan, h * 60 + m, 7 * 60)
        assertEquals("Dernière caféine", at(10).next?.title)
        assertTrue(at(10).done.isEmpty())
        assertEquals("Écrans posés", at(21).next?.title)
        assertEquals(90, at(21).inMin)
        assertEquals("Au lit", at(23, 10).next?.title)
        assertTrue(!at(23, 10).asleepTime)
        assertTrue(at(1, 17).asleepTime && at(1, 17).next?.title == "Lumière du matin")
        assertTrue(!at(7, 30).asleepTime && at(7, 30).next?.title == "Lumière du matin")
        // Coucher après minuit
        val late = com.somnia.domain.tips.CoachPlan.tonight(90, 9 * 60, 0, 10, caffeineHurts = false, screensHurt = false)
        assertEquals("Écrans posés", com.somnia.domain.tips.CoachPlan.at(late, 23 * 60, 9 * 60).next?.title)
    }

    @Test
    fun programStartedAfterMidnightBeginsWithTheComingNight() {
        val p = com.somnia.domain.tips.CoachPrograms
        assertEquals(99L, p.currentEvening(100, 77, 9 * 60, lastNightRecorded = false))    // 1 h 17, pas encore couché
        assertEquals(100L, p.currentEvening(100, 77, 9 * 60, lastNightRecorded = true))
        assertEquals(100L, p.currentEvening(100, 10 * 60, 9 * 60, lastNightRecorded = false)) // le matin : ce soir
        assertEquals(100L, p.currentEvening(100, 22 * 60, 9 * 60, lastNightRecorded = false))
        // Lancé à 1 h 17 : premier jour, rien d'échoué, même sans nuit enregistrée.
        val r = p.evaluate(p.byId("regularity")!!, 99, 99, emptyList(), 90, 0, 450)
        assertEquals(0, r.todayIndex)
        assertTrue(r.days.all { it.success == null })
    }

    @Test
    fun recommendedProgramFollowsTheNights() {
        fun rec(debt: Int, lat: Int, bed: Int?) = com.somnia.domain.tips.CoachPrograms.recommended(debt, lat, bed, 23 * 60).first.id
        assertEquals("advance", rec(300, 40, 30))
        assertEquals("debt", rec(300, 40, 23 * 60))
        assertEquals("fall_asleep", rec(0, 40, 23 * 60))
        assertEquals("regularity", rec(0, 10, null))
    }
}

class QuestsAndDealTest {
    @Test
    fun threeDistinctQuestsEveryDay() {
        for (d in 20000L..20060L) {
            val q = com.somnia.domain.game.DailyQuests.forDay(d)
            assertEquals(3, q.size)
            assertEquals(3, q.toSet().size)
        }
    }

    @Test
    fun dealIsDiscountedAndPaid() {
        val item = com.somnia.domain.game.DailyDeal.itemFor(20000)
        assertTrue(item.price > 0)
        assertTrue(com.somnia.domain.game.DailyDeal.price(item, 20000) < item.price)
    }
}

class SleepStatsTest {
    private fun n(id: Long, day: Long, bed: Int, wake: Int, sleep: Int, score: Int, deep: Int = 90) =
        com.somnia.domain.sleep.StatNight(id, day, ((day + 3) % 7 + 1).toInt(), bed, wake, sleep, score, true,
            latencyMin = 15, lightMin = sleep - deep, deepMin = deep, awakeMin = 30)

    @org.junit.Test fun kpisAndTrends() {
        val nights = listOf(
            n(1, 90, 23 * 60, 7 * 60, 420, 70), n(2, 91, 23 * 60, 7 * 60, 480, 80), // période précédente (7 j)
            n(3, 95, 23 * 60, 7 * 60, 480, 90), n(4, 96, 23 * 60 + 30, 7 * 60 + 30, 450, 60),
        )
        val r = com.somnia.domain.sleep.SleepStats.compute(nights, 100, 7)
        org.junit.Assert.assertEquals(2, r.nightsCount)
        org.junit.Assert.assertEquals(465, r.avgSleep.value)
        org.junit.Assert.assertEquals(450, r.avgSleep.previous)
        org.junit.Assert.assertEquals(15, r.avgSleep.delta)
        org.junit.Assert.assertEquals(3L, r.bestId)
        org.junit.Assert.assertEquals(4L, r.worstId)
        org.junit.Assert.assertEquals(7, r.points.size)
        org.junit.Assert.assertEquals(100, r.inRangePct)
        val s = r.stagePct!!
        org.junit.Assert.assertEquals(100, s.first + s.second + s.third)
        // Axe 18 h : coucher 23 h → 300, lever 7 h → 780
        org.junit.Assert.assertEquals(300, r.points[2].bedAxis) // jour 95
        org.junit.Assert.assertEquals(780, r.points[2].wakeAxis)
    }

    @org.junit.Test fun ninetyDaysAggregatesWeeks() {
        val nights = (10L until 100L).map { n(it, it, 23 * 60, 7 * 60, 450, 75) }
        val r = com.somnia.domain.sleep.SleepStats.compute(nights, 100, 90)
        org.junit.Assert.assertEquals(13, r.points.size)
        org.junit.Assert.assertEquals(450, r.points.first().sleepMin)
        org.junit.Assert.assertTrue(r.weekday.all { it == 450 })
    }
}

class MoonPassTest {
    @org.junit.Test fun wheelPickCoversRange() {
        val w = com.somnia.domain.game.DreamWheel
        org.junit.Assert.assertEquals(0, w.pick(0.0))
        org.junit.Assert.assertEquals(w.prizes.lastIndex, w.pick(0.9999))
        val counts = IntArray(w.prizes.size)
        for (i in 0 until 1000) counts[w.pick(i / 1000.0)]++
        org.junit.Assert.assertEquals(220, counts[0])
        org.junit.Assert.assertTrue(counts.all { it > 0 })
    }

    @org.junit.Test fun passMoonsAndTiers() {
        val p = com.somnia.domain.game.MoonPass
        org.junit.Assert.assertEquals(4, p.nightMoons(com.somnia.domain.game.PassNight(true, 80, false)))
        org.junit.Assert.assertEquals(2, p.nightMoons(com.somnia.domain.game.PassNight(false, 50, false)))
        val m = p.moons(List(5) { com.somnia.domain.game.PassNight(true, 80, false) }, 3)
        org.junit.Assert.assertEquals(23, m)
        org.junit.Assert.assertEquals(2, p.reached(m).size)
        org.junit.Assert.assertEquals(10, p.tiers.size)
        org.junit.Assert.assertTrue(p.tiers.all { it.stardust + it.xp > 0 })
    }
}

class PersonalNeedTest {
    private fun r(sleep: Int, bed: Int, rating: Int) = com.somnia.domain.sleep.RatedNight(sleep, bed, rating)

    @org.junit.Test fun notEnoughNights() {
        org.junit.Assert.assertNull(com.somnia.domain.sleep.PersonalNeed.compute(List(5) { r(450, 1380, 4) }))
    }

    @org.junit.Test fun findsBestDurationAndBedtime() {
        val nights = listOf(
            r(400, 60, 2), r(410, 70, 2), r(415, 45, 3),        // ~6h40–6h55, couché vers 1h : fatigué
            r(470, 1385, 5), r(475, 1390, 4), r(480, 1395, 5),  // ~7h50–8h, couché vers 23h : en forme
            r(540, 1320, 3), r(545, 1325, 3),                   // 9h : moyen
        )
        val res = com.somnia.domain.sleep.PersonalNeed.compute(nights)!!
        org.junit.Assert.assertEquals(8, res.nights)
        org.junit.Assert.assertEquals(450, res.bestDuration!!.fromMin) // tranche 7h30–8h
        org.junit.Assert.assertEquals(390, res.worstDuration!!.fromMin) // tranche 6h30–7h
        org.junit.Assert.assertEquals(1380, res.bestBed!!.fromMin)      // 23h00–23h30
        org.junit.Assert.assertTrue(res.durationCorrelation!! > 0f)
    }

    @org.junit.Test fun bedtimeBucketsAcrossMidnight() {
        // 23h50 et 0h10 ne sont pas dans la même tranche, mais 0h05 et 0h20 oui (axe continu)
        val nights = listOf(r(450, 5, 5), r(450, 20, 5), r(450, 1300, 2), r(450, 1310, 2), r(450, 1305, 3), r(450, 22, 4))
        val res = com.somnia.domain.sleep.PersonalNeed.compute(nights)!!
        org.junit.Assert.assertEquals(0, res.bestBed!!.fromMin)
        org.junit.Assert.assertNull(res.durationCorrelation) // durée constante
    }
}

class SleepTitleTest {
    private fun night(id: Long, day: Long, bed: Int, sleep: Int, score: Int) =
        com.somnia.domain.sleep.StatNight(id, day, 1, bed, (bed + sleep) % 1440, sleep, score, true)

    @org.junit.Test fun regularSleeperGetsSwissClock() {
        val nights = (70L until 100L).map { night(it, it, 23 * 60, 450, 70) }
        val s = com.somnia.domain.sleep.SleepStats.compute(nights, 100, 30)
        val t = com.somnia.domain.game.SleepTitles.pick(s)!!
        org.junit.Assert.assertEquals("Horloge suisse", t.name)
        val share = com.somnia.domain.game.SleepTitles.shareText(s, t, "30 derniers jours")
        org.junit.Assert.assertTrue(share.contains("30 nuits suivies"))
        org.junit.Assert.assertTrue(share.contains("Coucher moyen 23:00") || share.contains("Coucher moyen 23 h"))
    }

    @org.junit.Test fun tooFewNights() {
        val s = com.somnia.domain.sleep.SleepStats.compute(listOf(night(1, 99, 1380, 450, 80)), 100, 7)
        org.junit.Assert.assertNull(com.somnia.domain.game.SleepTitles.pick(s))
    }

    @org.junit.Test fun shortSleeperIsOwl() {
        val nights = (93L until 100L).map { night(it, it, (it.toInt() % 3) * 90, 330, 50) }
        val s = com.somnia.domain.sleep.SleepStats.compute(nights, 100, 7)
        org.junit.Assert.assertEquals("Chouette de nuit", com.somnia.domain.game.SleepTitles.pick(s)!!.name)
    }
}

class SuggestedCyclesTest {
    @org.junit.Test fun roundsToNearestCycle() {
        val pn = com.somnia.domain.sleep.PersonalNeed
        fun b(from: Int) = com.somnia.domain.sleep.PersonalNeed.Bucket(from, 4.5f, 3)
        org.junit.Assert.assertEquals(5, pn.suggestedCycles(b(450), 90)) // 7h45 → 5,2 cycles
        org.junit.Assert.assertEquals(6, pn.suggestedCycles(b(510), 90)) // 8h45 → 5,8
        org.junit.Assert.assertEquals(5, pn.suggestedCycles(b(300), 90)) // jamais sous 5 (comme ProfileAdjuster)
        org.junit.Assert.assertEquals(6, pn.suggestedCycles(b(600), 90)) // borné à 6
    }
}

class CycleLearningTest {
    private val sleep = com.somnia.domain.sleep.NightSimulator

    /** Le simulateur alterne des cycles de 90 min exactement : l'apprentissage doit rester autour de 90. */
    @org.junit.Test fun learnsTrueCycleLengthFromSimulatedNights() {
        var p = com.somnia.domain.sleep.AdaptiveParams(15, 90, 5, 0)
        for (n in 1..40) {
            val minutes = listOf(390, 420, 450, 480, 510)[n % 5]
            val a = com.somnia.domain.sleep.SleepStageClassifier.classify(sleep.generate(n * 86_400_000L, minutes))
            p = com.somnia.domain.sleep.ProfileAdjuster.adjust(p, a, null, null)
        }
        org.junit.Assert.assertTrue("cycle appris : ${p.cycleMin}", p.cycleMin in 85..95)
    }

    private fun stages(vararg s: Pair<Int, com.somnia.domain.sleep.SleepStage>) =
        s.flatMap { (n, st) -> List(n) { st } }

    @org.junit.Test fun ignoresLateNightWithoutDeepSleepAndFragments() {
        val l = com.somnia.domain.sleep.SleepStage.LIGHT
        val d = com.somnia.domain.sleep.SleepStage.DEEP
        // Débuts de profond : 20, (55 = même cycle), 115, 210 → écarts de 95 min ; puis 3 h sans profond.
        val s = stages(20 to l, 25 to d, 10 to l, 20 to d, 40 to l, 40 to d, 55 to l, 30 to d, 180 to l)
        org.junit.Assert.assertEquals(95, com.somnia.domain.sleep.CycleEstimator.estimate(s))
        // Un seul cycle visible : rien à apprendre.
        org.junit.Assert.assertNull(com.somnia.domain.sleep.CycleEstimator.estimate(stages(20 to l, 40 to d, 300 to l)))
        org.junit.Assert.assertNull(com.somnia.domain.sleep.CycleEstimator.estimate(emptyList()))
    }

    /** Quel que soit le cycle appris, 5 cycles restent proposés ou remplacés par 6, jamais par 4. */
    @org.junit.Test fun idealBedtimeNeverDropsToFourCycles() {
        for (c in com.somnia.domain.sleep.ProfileAdjuster.CYCLE_RANGE) {
            val ideal = com.somnia.domain.sleep.BedtimeCalculator.options(450, c, 15, 5, null, null).first { it.ideal }
            org.junit.Assert.assertTrue("cycle $c → ${ideal.cycles}", ideal.cycles >= 5)
        }
    }

    private fun insightNights(sleep: Int, bed: (Int) -> Int = { 23 * 60 }) = (1..7).map { i ->
        com.somnia.domain.sleep.StatNight(i.toLong(), 100L - i, (i - 1) % 7 + 1, bed(i), 7 * 60, sleep, 80, true, latencyMin = 12)
    }

    @Test fun `à retenir - une piste quand le sommeil manque, une bonne nouvelle sinon`() {
        fun pick(n: List<com.somnia.domain.sleep.StatNight>, jet: Int? = null) =
            com.somnia.domain.sleep.StatsInsights.pick(com.somnia.domain.sleep.SleepStats.compute(n, 100, 7), jet, null)
        val short = pick(insightNights(330), jet = 90)
        assertEquals("Il vous manque du sommeil", short.first().title)
        assertTrue(short.size <= 3 && short.any { it.good })
        assertTrue(pick(insightNights(460)).all { it.good })
        assertTrue(pick(insightNights(460) { if (it % 2 == 0) 21 * 60 else 3 * 60 }).any { !it.good })
        assertEquals(1, pick(insightNights(460).take(1)).size)
        assertTrue("2 nuits" in pick(insightNights(460).take(1)).first().title)
    }
}

class BreathingTest {
    private val b = com.somnia.domain.sleep.Breathing
    private val calm = com.somnia.domain.sleep.BreathPattern.COHERENCE
    private val deep = com.somnia.domain.sleep.BreathPattern.RELAX

    @Test
    fun followsThePhases() {
        assertEquals("Inspirez", b.at(calm, 0).step.label)
        assertEquals(5, b.at(calm, 0).secondsLeft)
        assertEquals(1, b.at(calm, 4_500).secondsLeft)
        assertEquals("Expirez", b.at(calm, 5_000).step.label)
        assertEquals("Retenez", b.at(deep, 6_000).step.label)
        assertEquals(1f, b.at(deep, 6_000).level, 0.001f)
        assertEquals(3, b.at(deep, 19_000).index) // nouveau cycle
    }

    @Test
    fun endsOnAnExhale() {
        for (p in com.somnia.domain.sleep.BreathPattern.entries) {
            assertEquals(0L, p.totalMs % p.cycleMs)
            assertTrue(p.totalMs in 180_000L..200_000L)
            val end = b.at(p, p.totalMs)
            assertTrue(end.finished && end.step.label == "Expirez" && end.level < 0.01f)
            assertTrue(!b.at(p, p.totalMs - 1).finished)
        }
    }

    @Test
    fun neverJumps() {
        for (p in com.somnia.domain.sleep.BreathPattern.entries) for (t in 0L until p.totalMs - 50 step 50)
            assertTrue(kotlin.math.abs(b.at(p, t + 50).level - b.at(p, t).level) < 0.03f)
    }
}
