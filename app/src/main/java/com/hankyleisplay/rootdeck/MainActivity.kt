package com.hankyleisplay.rootdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.hankyleisplay.rootdeck.ui.RootDeckApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appContainer = (application as RootDeckApplication).container
        setContent {
            RootDeckApp(container = appContainer)
        }
    }
}
