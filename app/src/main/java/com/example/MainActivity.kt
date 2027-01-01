package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.example.ai.configureAppCheck
import com.example.ui.Saat24App
import com.example.widget.Saat24VoiceWidgetProvider
import com.example.widget.Saat24WidgetProvider

class MainActivity : ComponentActivity() {
    private val openVoiceRequestId = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        consumeVoiceLaunchIntent(intent)
        setContent {
            Saat24App(openVoiceRequestId = openVoiceRequestId.intValue)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeVoiceLaunchIntent(intent)
    }

    private fun consumeVoiceLaunchIntent(launchIntent: Intent?) {
        if (launchIntent?.getBooleanExtra(Saat24VoiceWidgetProvider.EXTRA_OPEN_VOICE_ASSISTANT, false) == true) {
            launchIntent.removeExtra(Saat24VoiceWidgetProvider.EXTRA_OPEN_VOICE_ASSISTANT)
            openVoiceRequestId.intValue += 1
        }
    }

    override fun onResume() {
        super.onResume()
        // Keep any pinned 4x4 home screen widgets fresh whenever the user returns
        Saat24WidgetProvider.refreshAllWidgets(applicationContext)
        Saat24WidgetProvider.scheduleNextTick(applicationContext)
    }
}
