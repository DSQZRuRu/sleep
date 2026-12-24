package com.somnia.alarm

import android.content.Context
import com.somnia.SomniaApp
import com.somnia.data.db.ProfileEntity
import com.somnia.data.repository.Clock
import com.somnia.data.repository.NightPlanner
import com.somnia.domain.alarm.AlarmPlan
import com.somnia.tracking.TrackingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/**
 * Réveil de secours : l'heure de lever est toujours programmée dans AlarmManager, même si le suivi
 * de la nuit ne démarre pas. Pendant un suivi, c'est le service qui gère le réveil (fenêtre
 * intelligente comprise) : on n'y touche pas.
 */
object AlarmSync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** @param recoverNight le suivi s'était arrêté avant le réveil : analyser aussi la nuit restée ouverte. */
    fun request(context: Context, recoverNight: Boolean = false) {
        val app = context.applicationContext
        scope.launch {
            if (recoverNight) runCatching { com.somnia.tracking.NightRecovery.run(app) }
            runCatching { sync(app) }
        }
    }

    /** À appeler quand la nuit se termine ou que le réveil est arrêté : levé un peu avant l'heure, il ne sonne plus. */
    fun markMorningHandled(context: Context) {
        val store = AlarmStore(context)
        val app = context.applicationContext
        val now = System.currentTimeMillis()
        val next = store.next.takeIf { it > now }
        next?.let { AlarmPlan.handledBy(now, it) }?.let { store.handledUntil = it }
        scope.launch {
            runCatching {
                val profile = (app as SomniaApp).container.profileRepository.getOrNull() ?: return@runCatching
                val wake = AlarmPlan.next(profile.targetWakeMin, java.time.Instant.ofEpochMilli(now).atZone(Clock.zone()))
                AlarmPlan.handledBy(now, wake)?.let { store.handledUntil = maxOf(it, store.handledUntil); sync(app) }
            }
        }
    }

    suspend fun sync(context: Context) {
        val c = (context.applicationContext as SomniaApp).container
        val status = TrackingState.status.value
        if (status.running || status.ringing) return
        val scheduler = SmartAlarmScheduler(context)
        val now = System.currentTimeMillis()
        // Répétition en cours : reprogrammée telle quelle (un redémarrage l'aurait effacée).
        val snooze = AlarmStore(context).snoozeUntil
        if (snooze > now) { scheduler.schedule(snooze); return }
        // Sieste interrompue (redémarrage) : son réveil reste valable. Pour une nuit, c'est l'heure du profil qui
        // compte : elle a pu être changée depuis, et l'ancienne sonnerait trop tôt.
        val open = c.sleepRepository.openSession()
        val target = open?.alarmTargetTime
        if (open != null && open.isNap && target != null && open.alarmRangAt == null && target > now && target - now < 16 * 3_600_000L) {
            scheduler.schedule(target); return
        }
        val profile = c.profileRepository.getOrNull()
        if (profile == null || !profile.onboardingDone) { scheduler.cancel(); return }
        val wake = planned(c, profile)
        if (wake != null) scheduler.schedule(wake) else scheduler.cancel()
    }

    /** Prochaine heure de lever, réveil déjà réglé exclu (que la sonnerie soit activée ou non). */
    fun upcoming(context: Context, profile: ProfileEntity): Long =
        AlarmPlan.next(profile.targetWakeMin, ZonedDateTime.now(Clock.zone()), handledUntil = AlarmStore(context).handledUntil)

    /** Prochain réveil prévu hors suivi (null = aucun), d'après le profil et les préférences. */
    fun planned(c: com.somnia.AppContainer, profile: ProfileEntity): Long? {
        if (!profile.onboardingDone) return null
        val wake = upcoming(c.appContext, profile)
        val evening = NightPlanner.eveningOf(wake)
        val wanted = c.reminderPrefs.alarmWanted(evening, NightPlanner.dayOfWeek(wake)) && !c.reminderPrefs.isExceptional(evening)
        return if (wanted) wake else null
    }
}
