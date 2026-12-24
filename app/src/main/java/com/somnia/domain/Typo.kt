package com.somnia.domain

/** Typographie française : ce qui se lit ensemble ne se sépare pas en fin de ligne. */
object Typo {
    private const val NB = "\u00A0"
    private val rules = listOf(
        Regex("(?<=\\d) (?=(?:h|min|s|j|XP|nuits?|soirs?|jours?)(?![\\p{L}\\d]))"), // 7 h, 20 min, 5 nuits
        Regex("(?<=\\d[ \u00A0]h) (?=\\d)"),                                              // 7 h 37
        Regex("(?<=[\\d±]) (?=[%\\d])"),                                            // 15 %, ± 45
        Regex(" (?=[?!:;»·%])"),                                                   // ponctuation haute et points médians
        Regex("(?<=«) "),
    )

    fun glue(text: String): String = if (' ' !in text) text else rules.fold(text) { t, r -> r.replace(t, NB) }
}
