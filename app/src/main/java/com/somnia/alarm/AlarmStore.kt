package com.somnia.alarm

import android.content.Context
import android.os.UserManager
import androidx.core.content.edit

/**
 * État du réveil, dans le stockage lisible avant le premier déverrouillage : après un redémarrage
 * nocturne (mise à jour du système), le réveil peut ainsi être reprogrammé sans attendre l'utilisateur.
 * Ne contient que des heures, aucune donnée de sommeil.
 */
class AlarmStore(context: Context) {
    private val sp = context.createDeviceProtectedStorageContext().getSharedPreferences("alarm_state", Context.MODE_PRIVATE)

    /** Sonnerie programmée dans AlarmManager (0 = aucune). */
    var next: Long
        get() = sp.getLong("next", 0L)
        set(v) = sp.edit { putLong("next", v) }

    /** Fin de la répétition (« encore 9 min ») en cours. */
    var snoozeUntil: Long
        get() = sp.getLong("snooze_until", 0L)
        set(v) = sp.edit { putLong("snooze_until", v) }

    /** Heure du dernier réveil déjà réglé (levé avant l'heure) : il ne doit pas sonner. */
    var handledUntil: Long
        get() = sp.getLong("handled_until", 0L)
        set(v) = sp.edit { putLong("handled_until", v) }

    companion object {
        fun unlocked(context: Context): Boolean =
            context.getSystemService(UserManager::class.java)?.isUserUnlocked ?: true
    }
}
