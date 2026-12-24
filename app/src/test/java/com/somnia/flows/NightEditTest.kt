package com.somnia.flows

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.somnia.SomniaApp
import com.somnia.data.db.ProfileEntity
import com.somnia.domain.game.Ingredient
import com.somnia.domain.game.Tea
import com.somnia.domain.game.TeaState
import com.somnia.data.repository.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Correction des heures d'une nuit et infusion du soir, sur la vraie base de données. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class NightEditTest {
    private val c get() = ApplicationProvider.getApplicationContext<SomniaApp>().container

    @Test fun editingKeepsRewardsConsistent() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val id = c.nightProcessor.simulateNight()!!
        val before = c.sleepRepository.session(id)!!
        val game = c.gameRepository.state.first()
        val start = before.startTime
        val end = before.endTime!!

        // Une heure de moins au début, puis retour aux heures d'origine.
        assertNull(c.nightProcessor.editTimes(id, start + 3_600_000L, end))
        val shorter = c.sleepRepository.session(id)!!
        assertEquals(start + 3_600_000L, shorter.startTime)
        assertEquals(420, c.sleepRepository.epochs(id).size)
        assertTrue(shorter.totalSleepMin < before.totalSleepMin)
        assertEquals(1, c.sleepRepository.history.first().size)

        assertNull(c.nightProcessor.editTimes(id, start, end))
        assertEquals(480, c.sleepRepository.epochs(id).size)
        // Corriger plusieurs fois ne doit rien faire gagner de plus qu'une nuit.
        val after = c.gameRepository.state.first()
        assertTrue("XP ${game.totalXp} → ${after.totalXp}", after.totalXp <= game.totalXp + 40)
        assertNotNull(c.gameRepository.reward(id))
    }

    @Test fun impossibleTimesAreRefused() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val id = c.nightProcessor.simulateNight()!!
        val s = c.sleepRepository.session(id)!!
        assertNotNull(c.nightProcessor.editTimes(id, s.startTime, s.startTime + 60_000L))
        assertNotNull(c.nightProcessor.editTimes(id, s.startTime, System.currentTimeMillis() + 3_600_000L))
        assertNotNull(c.nightProcessor.editTimes(id, s.endTime!! - 20 * 3_600_000L, s.endTime!!))
        assertEquals(s, c.sleepRepository.session(id))
    }

    @Test fun infusionOfTheEveningCountsInTheDreamScore() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val evening = Clock.nightDay(System.currentTimeMillis() - 8 * 3_600_000L)
        val s = TeaState(since = 1, pantry = mapOf(Ingredient.CAMOMILLE to 3))
        c.teaPrefs.set(Tea.brew(s, mapOf(Ingredient.CAMOMILLE to 3), evening)!!.first)
        val id = c.nightProcessor.simulateNight()!!
        val line = c.gameRepository.reward(id)!!.dreamLines.single { it.label.startsWith("Infusion") }
        assertEquals(4, line.pct)
        // Une autre soirée n'a pas d'infusion.
        assertNull(c.teaPrefs.state.value.brews[evening + 1])
    }

    @Test fun followedTrackBringsTheCreature() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val evening = Clock.nightDay(System.currentTimeMillis() - 8 * 3_600_000L)
        val rare = com.somnia.domain.game.DreamCreatureCatalog.ofType(com.somnia.domain.sleep.SleepType.LIGHT).last()
        c.tracksPrefs.follow(evening, rare.id)
        val id = c.nightProcessor.simulateNight()!!
        val s = c.sleepRepository.session(id)!!
        assertTrue("${s.totalSleepMin} min", s.totalSleepMin in 420..540)
        assertTrue(c.gameRepository.reward(id)!!.creatures.any { it.id == rare.id })
    }

    /** Levé vers 7 h, suivi arrêté deux heures plus tard : la nuit s'arrête au lever. */
    @Test fun forgottenTrackingEndsAtTheRise() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val end = System.currentTimeMillis()
        val start = end - 600 * 60_000L
        val id = c.database.sleepDao().insertSession(com.somnia.data.db.SleepSessionEntity(startTime = start, targetBedMin = Clock.minuteOfDay(start), targetWakeMin = 420))
        c.database.sleepDao().insertEpochs(List(600) {
            val m = when { it < 15 || it in 474..479 || it >= 597 -> 35f; it < 480 && it % 11 == 0 -> 8f; else -> 0f }
            com.somnia.data.db.EpochEntity(sessionId = id, timestamp = start + it * 60_000L, motionCount = m)
        })
        c.nightProcessor.finalizeSensorSession(id, end, detectEarlierSleep = false)
        val s = c.sleepRepository.session(id)!!
        assertEquals(start + 480 * 60_000L, s.endTime)
        assertEquals(480, c.sleepRepository.epochs(id).size)
        assertTrue("sommeil ${s.totalSleepMin}", s.totalSleepMin in 440..462)
        assertEquals(id, c.reminderPrefs.riseTrimmed)
    }

    /** Suivi tué à 5 h, réveil sonné à 7 h : la nuit va jusqu'au réveil, et les minutes perdues sont signalées. */
    @Test fun nightLostBeforeTheAlarmIsRecovered() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val now = System.currentTimeMillis()
        val start = now - 485 * 60_000L
        val alarm = now - 5 * 60_000L
        val id = c.sleepRepository.startSession(start, micEnabled = false, alarmTarget = alarm, targetBed = Clock.minuteOfDay(start), targetWake = 420)
        c.database.sleepDao().insertEpochs(List(360) {
            com.somnia.data.db.EpochEntity(sessionId = id, timestamp = start + it * 60_000L,
                motionCount = if (it < 12) 30f else if (it % 9 == 0) 9f else 0f)
        })
        com.somnia.alarm.AlarmStore(c.appContext).lastRang = alarm
        com.somnia.tracking.NightRecovery.run(c.appContext)
        val s = c.sleepRepository.session(id)!!
        assertTrue(s.processed)
        assertEquals(alarm, s.endTime)
        val ep = c.sleepRepository.epochs(id)
        assertEquals(480, ep.size)
        assertEquals(120, ep.count { it.noiseDb < 0f })
        assertTrue("sommeil ${s.totalSleepMin}", s.totalSleepMin in 440..472)
    }

    /** L'ancienne estimation du profond est corrigée sans toucher au reste ; une nuit modifiée est laissée intacte. */
    @Test fun pastDeepSleepIsRemeasuredOnce() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true))
        val dao = c.database.sleepDao()
        val id = c.nightProcessor.simulateNight()!!
        val good = dao.session(id)!!
        dao.updateSession(good.copy(deepMin = 300, lightMin = good.totalSleepMin - 300))
        c.nightProcessor.remeasureDeep()
        assertEquals(good, dao.session(id))
        val edited = good.copy(totalSleepMin = good.totalSleepMin - 30, lightMin = good.lightMin - 30)
        dao.updateSession(edited)
        c.nightProcessor.remeasureDeep()
        assertEquals(edited, dao.session(id))
    }

    /** Téléphone sur la table de nuit : jamais de « sommeil profond » inventé. */
    @Test fun phoneOnTheNightstandGivesAnEstimatedNight() = runBlocking {
        c.profileRepository.save(ProfileEntity(onboardingDone = true, latencyMin = 15))
        val end = System.currentTimeMillis()
        val start = end - 8 * 3_600_000L
        val dao = c.database.sleepDao()
        val id = dao.insertSession(com.somnia.data.db.SleepSessionEntity(startTime = start, targetBedMin = Clock.minuteOfDay(start), targetWakeMin = 420))
        dao.insertEpochs(List(480) { com.somnia.data.db.EpochEntity(sessionId = id, timestamp = start + it * 60_000L, motionCount = if (it in 199..204) 40f else 0f, phoneUsed = it in 200..203) })
        c.nightProcessor.finalizeSensorSession(id, end, detectEarlierSleep = false)
        val s = c.sleepRepository.session(id)!!
        assertEquals(0, s.deepMin)
        assertEquals(com.somnia.data.db.SessionSource.PHONE_USAGE, s.source)
        assertTrue("sommeil ${s.totalSleepMin}", s.totalSleepMin in 440..461)
        assertTrue("score ${s.score}", s.score in 60..90)
        assertEquals(0, c.profileRepository.get().nightsLearned)
    }
}
