package com.trackerheart

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.trackerheart.ui.TrackerheartNavHost
import com.trackerheart.ui.theme.TrackerheartTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrackerheartTheme {
                TrackerheartNavHost(authState = (application as TrackerheartApplication).container.authState)
            }
        }
    }
}
