package com.somnia.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TypoTest {
    private fun check(expected: String, text: String) = assertEquals(expected, Typo.glue(text).replace('\u00A0', '_'))

    @Test fun gluesWhatBelongsTogether() {
        check("Dormir entre 7 et 9_h", "Dormir entre 7 et 9 h")
        check("7_h_37 de sommeil", "7 h 37 de sommeil")
        check("Vous dormiez déjà_?", "Vous dormiez déjà ?")
        check("«_Un rêve_»_: bleu", "« Un rêve » : bleu")
        check("+3_% d'Éclat_· ce soir", "+3 % d'Éclat · ce soir")
        check("à ±_45_min", "à ± 45 min")
        check("5_nuits sur 7", "5 nuits sur 7")
    }

    @Test fun leavesTheRestAlone() {
        check("Le 24 décembre, 3 habitudes", "Le 24 décembre, 3 habitudes")
        check("Coach", "Coach")
    }
}
