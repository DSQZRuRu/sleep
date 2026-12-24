package com.somnia.domain.sleep

/**
 * Ramène un capteur à une cadence fixe. Android peut livrer bien plus de mesures que demandé (autre app
 * qui utilise l'accéléromètre, téléphone qui ignore la cadence) : le nombre de mouvements par minute en
 * serait gonflé, et du sommeil passerait pour de l'éveil.
 */
class SampleGate(private val periodNs: Long) {
    private var due = Long.MIN_VALUE

    /** Vrai si la mesure prise à [timestampNs] doit être gardée. */
    fun accept(timestampNs: Long): Boolean {
        // Début, coupure ou horloge revenue en arrière : on repart de cette mesure.
        if (due == Long.MIN_VALUE || timestampNs - due > periodNs * 5 || due - timestampNs > periodNs * 5) {
            due = timestampNs + periodNs
            return true
        }
        // Petite avance tolérée : les capteurs ne sont pas réguliers à la milliseconde.
        if (timestampNs < due - periodNs / 5) return false
        due += periodNs
        return true
    }
}
