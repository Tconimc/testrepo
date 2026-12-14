package com.natsuki.chat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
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
            val dark = when (vm.settings.theme) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val pal = if (dark) DarkPalette else LightPalette
            val scheme = if (dark) darkColorScheme(primary = Pink, background = pal.bg, surface = pal.bg)
            else lightColorScheme(primary = Pink, background = pal.bg, surface = pal.bg)
            CompositionLocalProvider(LocalPalette provides pal) {
                MaterialTheme(colorScheme = scheme) {
                    Surface(Modifier.fillMaxSize(), color = pal.bg) {
                        var screen by rememberSaveable { mutableStateOf("chat") }
                        when (screen) {
                            "call" -> CallScreen(vm, onBack = { screen = "chat" })
                            "settings" -> SettingsScreen(vm, onBack = { screen = "chat" })
                            else -> ChatScreen(vm, onCall = { screen = "call" }, onSettings = { screen = "settings" })
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.endCall()
    }
}
