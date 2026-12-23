package com.somnia.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.somnia.MainActivity
import com.somnia.SomniaApp
import com.somnia.domain.game.CompanionStage
import com.somnia.tracking.TrackingState
import com.somnia.ui.alarm.AlarmScreen
import com.somnia.ui.theme.SomniaTheme
import java.text.DateFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Écran plein écran du réveil, affiché par-dessus l'écran de verrouillage (même avant le premier déverrouillage). */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Arrêté depuis la notification : l'écran se ferme aussi.
        lifecycleScope.launch {
            TrackingState.status.first { !it.ringing }
            finish()
        }
        setContent {
            SomniaTheme(night = true) {
                val status by TrackingState.status.collectAsStateWithLifecycle()
                val test = remember { TrackingState.status.value.test }
                var now by remember { mutableStateOf(Date()) }
                var stage by remember { mutableStateOf(CompanionStage.YOUNG) }
                LaunchedEffect(Unit) {
                    if (AlarmStore.unlocked(this@AlarmActivity)) runCatching {
                        (application as SomniaApp).container.gameRepository.state.first().let { stage = CompanionStage.forCare(it.companionCare) }
                    }
                }
                LaunchedEffect(Unit) { while (true) { now = Date(); delay(1_000) } }
                BackHandler { } // « Retour » ne doit pas cacher un réveil qui sonne.
                AlarmScreen(
                    time = DateFormat.getTimeInstance(DateFormat.SHORT).format(now),
                    date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)).replaceFirstChar { it.uppercase() },
                    stage = stage, test = test, nap = status.napMinutes != null,
                    onUp = { dismiss(test) },
                    onSnooze = { AlarmController.snooze(this); finish() },
                    onBackToSleep = { AlarmController.backToSleep(this); finish() },
                )
            }
        }
    }

    private fun dismiss(test: Boolean) {
        AlarmController.dismiss(this)
        if (!test && AlarmStore.unlocked(this)) {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        finish()
    }
}
