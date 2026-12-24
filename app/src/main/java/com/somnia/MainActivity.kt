package com.somnia

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.somnia.ui.navigation.PendingNav
import com.somnia.ui.navigation.SomniaRoot
import com.somnia.ui.theme.SomniaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val container = (application as SomniaApp).container
        PendingNav.handle(intent)
        setContent {
            SomniaTheme {
                SomniaRoot(container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { runCatching { com.somnia.tracking.NightRecovery.run(this@MainActivity) } }
    }

    override fun onResume() {
        super.onResume()
        // Si la notification du réveil n'a pas pu s'afficher, ouvrir Somnia suffit pour l'arrêter.
        if (com.somnia.tracking.TrackingState.status.value.ringing) {
            startActivity(android.content.Intent(this, com.somnia.alarm.AlarmActivity::class.java))
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        PendingNav.handle(intent)
    }
}
