package com.somnia.data.repository

import kotlinx.coroutines.flow.first
import com.somnia.data.db.EpochEntity
import com.somnia.data.db.SleepDao
import com.somnia.data.db.SleepSessionEntity
import kotlinx.coroutines.flow.Flow

class SleepRepository(private val dao: SleepDao) {

    val history: Flow<List<SleepSessionEntity>> = dao.observeProcessedSessions()
    val pendingReveal: Flow<SleepSessionEntity?> = dao.observePendingReveal()

    fun observeSession(id: Long) = dao.observeSession(id)
    suspend fun session(id: Long) = dao.session(id)
    suspend fun openSession() = dao.openSession()
    suspend fun epochs(sessionId: Long) = dao.epochs(sessionId)
    suspend fun lastEpochs(sessionId: Long, limit: Int) = dao.lastEpochs(sessionId, limit).reversed()

    suspend fun startSession(
        start: Long, micEnabled: Boolean, alarmTarget: Long?, targetBed: Int, targetWake: Int,
        ritualDone: Boolean = false, isNap: Boolean = false, autoStarted: Boolean = false,
    ): Long =
        dao.insertSession(
            SleepSessionEntity(
                startTime = start, micEnabled = micEnabled, alarmTargetTime = alarmTarget,
                targetBedMin = targetBed, targetWakeMin = targetWake, ritualDone = ritualDone, isNap = isNap,
                autoStarted = autoStarted,
            )
        )

    suspend fun setAlarmTarget(sessionId: Long, at: Long?) = dao.setAlarmTarget(sessionId, at)
    suspend fun setDreamNote(sessionId: Long, note: String) = dao.setDreamNote(sessionId, note.take(2000))
    val naps = dao.observeNaps()

    /** Dette de sommeil du moment, siestes comprises ; null s'il manque des nuits récentes. */
    suspend fun debt(history: List<SleepSessionEntity>, needMin: Int): com.somnia.domain.sleep.SleepDebt.Result? =
        com.somnia.domain.sleep.SleepDebt.recent(
            history.map { Clock.nightDay(it.startTime) to it.totalSleepMin },
            // Une sieste du mardi complète la nuit du lundi soir.
            naps.first().map { java.time.Instant.ofEpochMilli(it.startTime).atZone(Clock.zone()).toLocalDate().toEpochDay() - 1 to it.totalSleepMin },
            Clock.today(), needMin,
        )

    suspend fun setFactors(sessionId: Long, factors: Set<com.somnia.domain.sleep.SleepFactor>) =
        dao.setFactors(sessionId, com.somnia.domain.sleep.SleepFactor.encode(factors))

    suspend fun processedBetween(from: Long, to: Long) = dao.processedBetween(from, to)

    suspend fun addEpoch(epoch: EpochEntity) = dao.insertEpoch(epoch)

    suspend fun markAlarmRang(sessionId: Long, at: Long) {
        dao.session(sessionId)?.let { dao.updateSession(it.copy(alarmRangAt = at)) }
    }

    /** Nouveau réveil choisi après la sonnerie : la nuit attend de nouveau un réveil. */
    suspend fun clearAlarmRang(sessionId: Long) {
        dao.session(sessionId)?.let { dao.updateSession(it.copy(alarmRangAt = null)) }
    }

    suspend fun markRewardsSeen(sessionId: Long) {
        dao.session(sessionId)?.let { dao.updateSession(it.copy(rewardsSeen = true)) }
    }

    suspend fun delete(sessionId: Long) = dao.deleteSession(sessionId)
}
