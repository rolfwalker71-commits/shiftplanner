package ch.rolfwalker.arbeitsplan.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import ch.rolfwalker.arbeitsplan.core.Api
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.core.Format
import ch.rolfwalker.arbeitsplan.ui.screens.LoginScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            ArbeitsplanTheme(AppState.theme) {
                LaunchedEffect(Unit) {
                    if (AppState.login == AppState.Login.UNKNOWN) AppState.restore()
                }
                LaunchedEffect(Unit) {
                    Api.sessionExpired.collect { AppState.expire() }
                }
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    when (AppState.login) {
                        AppState.Login.UNKNOWN -> Loading()
                        AppState.Login.LOGGED_OUT -> LoginScreen()
                        AppState.Login.LOGGED_IN -> MainTabs()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** arbeitsplan://tag/2026-12-01 - from widgets and reminders. */
    private fun handle(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "arbeitsplan" && uri.host == "tag") {
            uri.pathSegments.firstOrNull()?.let { seg -> Format.parse(seg)?.let { AppState.deepLink = it } }
        }
    }
}
