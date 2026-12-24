package com.somnia.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Trace suivie chaque soir (epochDay → id de créature) ; seules les dernières soirées sont gardées. */
class TracksPrefs(context: Context) {
    private val sp = context.getSharedPreferences("tracks", Context.MODE_PRIVATE)
    private val _followed = MutableStateFlow(decode(sp.getString("followed", null)))
    val followed: StateFlow<Map<Long, String>> = _followed.asStateFlow()

    fun follow(day: Long, creatureId: String?) {
        val next = (if (creatureId == null) _followed.value - day else _followed.value + (day to creatureId)).filterKeys { it > day - 14 }
        sp.edit().putString("followed", next.entries.joinToString(",") { "${it.key}:${it.value}" }).apply()
        _followed.value = next
    }

    private fun decode(s: String?): Map<Long, String> = s.orEmpty().split(',').mapNotNull {
        val (d, id) = it.split(':').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
        (d.toLongOrNull() ?: return@mapNotNull null) to id
    }.toMap()
}
