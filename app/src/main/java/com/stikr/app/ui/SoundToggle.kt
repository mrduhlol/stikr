package com.stikr.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.stikr.app.audio.AppSounds

@Composable
internal fun SoundToggle() {
    val app = LocalContext.current.applicationContext
    LaunchedEffect(app) { AppSounds.initialize(app) }
    val enabled by AppSounds.enabled.collectAsState()
    HomeGlassAction(if (enabled) "Mute sounds" else "Unmute sounds") {
        AppSounds.toggle()
    }
}