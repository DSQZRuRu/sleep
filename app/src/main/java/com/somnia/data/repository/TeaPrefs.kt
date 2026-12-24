package com.somnia.data.repository

import android.content.Context
import com.somnia.domain.game.Tea
import com.somnia.domain.game.TeaState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** État de la tisanière, en SharedPreferences (fichier « tea », inclus dans la sauvegarde). */
class TeaPrefs(context: Context) {
    private val sp = context.getSharedPreferences("tea", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(Tea.decode(sp.getString("state", null)))
    val state: StateFlow<TeaState> = _state.asStateFlow()

    fun set(s: TeaState) {
        sp.edit().putString("state", Tea.encode(s)).apply()
        _state.value = s
    }
}
