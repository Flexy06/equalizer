package com.flexy.equalizer

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.flexy.equalizer.audio.EqualizerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val engine = EqualizerEngine.get(app)
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val maxVol = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    private val _volume = MutableStateFlow(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat())
    val volume = _volume.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            _volume.value = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / maxVol.toFloat()
        }
    }

    init {
        // Hardware volume keys change the stream too; keep the slider in sync.
        ContextCompat.registerReceiver(app, receiver, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun setVolume(fraction: Float) {
        val level = (fraction * maxVol).toInt().coerceIn(0, maxVol)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        _volume.value = level / maxVol.toFloat()
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(receiver) }
    }
}
