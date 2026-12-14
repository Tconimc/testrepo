package com.natsuki.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private val vm: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Pink, background = PinkLight, surface = PinkLight)) {
                var screen by rememberSaveable { mutableStateOf("chat") }
                when (screen) {
                    "call" -> CallScreen(vm, onBack = { screen = "chat" })
                    "settings" -> SettingsScreen(vm, onBack = { screen = "chat" })
                    else -> ChatScreen(vm, onCall = { screen = "call" }, onSettings = { screen = "settings" })
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.endCall()
    }
}
