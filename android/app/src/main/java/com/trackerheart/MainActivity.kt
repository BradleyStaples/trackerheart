package com.trackerheart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.trackerheart.ui.TrackerheartNavHost
import com.trackerheart.ui.theme.TrackerheartTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrackerheartTheme {
                TrackerheartNavHost(authState = container.authState)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Android can restart the app while Apple's sign-in page is open.
        // Firebase then finishes the sign-in or link itself, and the app
        // comes back here to pick up its result.
        lifecycleScope.launch { container.signIn.finishPendingAppleFlow() }
    }

    private val container get() = (application as TrackerheartApplication).container
}
