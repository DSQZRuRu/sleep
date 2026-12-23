package com.somnia.domain

import com.somnia.domain.alarm.AlarmPlan
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmPlanTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(mo: Int, d: Int, h: Int, m: Int) = ZonedDateTime.of(2026, mo, d, h, m, 0, 0, paris)
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private val seven = 7 * 60 + 30

    /** Processus relancé à 7 h 25 : le réveil de 7 h 30 ne doit pas glisser au lendemain. */
    @Test fun keepsTodaysAlarmUntilTheLastMinute() =
        assertEquals(ms(at(6, 10, 7, 30)), AlarmPlan.next(seven, at(6, 10, 7, 25)))

    /** Levé à 7 h 12 : 7 h 30 est sauté, pas le lendemain. */
    @Test fun earlyRiseSkipsOnlyThatMorning() {
        val now = at(6, 10, 7, 12)
        val handled = AlarmPlan.handledBy(ms(now), AlarmPlan.next(seven, now))!!
        assertEquals(ms(at(6, 11, 7, 30)), AlarmPlan.next(seven, now, handledUntil = handled))
        assertEquals(ms(at(6, 12, 7, 30)), AlarmPlan.next(seven, at(6, 11, 7, 31), handledUntil = handled))
    }

    /** Alarme arrêtée l'après-midi (sieste, essai) : le réveil du lendemain reste. */
    @Test fun afternoonStopNeverSkipsTomorrow() {
        val now = at(6, 10, 14, 30)
        assertNull(AlarmPlan.handledBy(ms(now), AlarmPlan.next(seven, now)))
    }

    /** « Finalement, 9 h » après s'être levé à 7 h 12. */
    @Test fun laterTimeTheSameMorningStillRings() =
        assertEquals(ms(at(6, 10, 9, 0)), AlarmPlan.next(540, at(6, 10, 7, 40), handledUntil = ms(at(6, 10, 7, 30))))

    /** Passages à l'heure d'été (29 mars) et d'hiver (25 octobre) : toujours 7 h 30 à l'horloge. */
    @Test fun clockChangesKeepWallTime() {
        assertEquals(ms(at(3, 29, 7, 30)), AlarmPlan.next(seven, at(3, 28, 8, 0)))
        assertEquals(ms(at(10, 25, 7, 30)), AlarmPlan.next(seven, at(10, 24, 8, 0)))
        assertEquals(ms(at(3, 29, 7, 30)), AlarmPlan.next(seven, at(3, 28, 6, 0), handledUntil = ms(at(3, 28, 7, 30))))
    }

    @Test fun absurdHandledValueIsIgnored() =
        assertEquals(ms(at(6, 10, 7, 30)), AlarmPlan.next(seven, at(6, 9, 22, 0), handledUntil = ms(at(6, 20, 7, 30))))

    @Test fun dayWords() {
        assertEquals("aujourd'hui", AlarmPlan.dayWord(ms(at(6, 10, 7, 30)), at(6, 10, 0, 30)))
        assertEquals("demain", AlarmPlan.dayWord(ms(at(6, 10, 7, 30)), at(6, 9, 23, 0)))
    }
}
