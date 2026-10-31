package com.flexy.equalizer

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.flexy.equalizer.audio.EqualizerService
import com.flexy.equalizer.ui.EqualizerScreen
import com.flexy.equalizer.ui.EqualizerTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        EqualizerService.start(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.engine.start()
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else EqualizerService.start(this)

        setContent {
            val theme by vm.engine.themeMode.collectAsState()
            EqualizerTheme(themeMode = theme) { EqualizerScreen(vm) }
        }
    }
}
