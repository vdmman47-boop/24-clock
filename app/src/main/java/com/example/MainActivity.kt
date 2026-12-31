package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.Saat24App
import com.example.widget.Saat24WidgetProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Saat24App()
        }
    }

    override fun onResume() {
        super.onResume()
        // Keep any pinned 4x4 home screen widgets fresh whenever the user returns
        Saat24WidgetProvider.refreshAllWidgets(applicationContext)
        Saat24WidgetProvider.scheduleNextTick(applicationContext)
    }
}
