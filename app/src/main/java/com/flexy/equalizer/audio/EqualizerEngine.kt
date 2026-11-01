package com.flexy.equalizer.audio

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.media.audiofx.AudioEffect
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

/** Max loudness gain in millibels at slider = 1000 (+12 dB). */
private const val MAX_LOUDNESS_MB = 1200

/**
 * Process-wide owner of all audio effects. Effects are attached to the global output mix (session 0)
 * and to any session a media player announces through [AudioSessionReceiver].
 */
class EqualizerEngine private constructor(context: Context) {

    private class Chain(val session: Int) {
        var eq: Equalizer? = null
        var bass: BassBoost? = null
        var virt: Virtualizer? = null
        var loud: LoudnessEnhancer? = null
        fun release() {
            listOf(eq, bass, virt, loud).forEach { runCatching { it?.release() } }
            eq = null; bass = null; virt = null; loud = null
        }
    }

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("eq", Context.MODE_PRIVATE)
    private val chains = HashMap<Int, Chain>()

    private val _caps = MutableStateFlow(probeCapabilities())
    val capabilities: StateFlow<EqCapabilities> = _caps.asStateFlow()

    private val _state = MutableStateFlow(load(_caps.value))
    val state: StateFlow<EqState> = _state.asStateFlow()

    private val _customPresets = MutableStateFlow(loadCustomPresets())
    val customPresets: StateFlow<List<Preset>> = _customPresets.asStateFlow()

    /** How many player sessions we are currently attached to (excluding the global mix). */
    private val _sessions = MutableStateFlow(0)
    val sessions: StateFlow<Int> = _sessions.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.getInt("theme", 0)) // 0 system, 1 light, 2 dark
    val themeMode: StateFlow<Int> = _themeMode.asStateFlow()

    // ---------------------------------------------------------------- lifecycle

    /** Attach to the global mix. Safe to call repeatedly. */
    @Synchronized
    fun start() {
        if (chains[0] == null) attach(0)
        startPlaybackWatcher()
    }

    // ---- Automatic discovery of playing apps (many players never announce their audio session)
    private val autoSessions = HashSet<Int>()
    private var watching = false
    private val playbackCallback by lazy(LazyThreadSafetyMode.NONE) {
        if (Build.VERSION.SDK_INT >= 26) object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>) = syncPlaybackSessions(configs)
        } else null
    }

    @Synchronized
    private fun startPlaybackWatcher() {
        if (Build.VERSION.SDK_INT < 26) return
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val cb = playbackCallback ?: return
        if (watching) { syncPlaybackSessions(am.activePlaybackConfigurations); return }
        runCatching {
            am.registerAudioPlaybackCallback(cb, Handler(Looper.getMainLooper()))
            watching = true
            syncPlaybackSessions(am.activePlaybackConfigurations)
        }.onFailure { Log.w(TAG, "playback watcher", it) }
    }

    @Synchronized
    private fun syncPlaybackSessions(configs: List<AudioPlaybackConfiguration>) {
        val method = runCatching { AudioPlaybackConfiguration::class.java.getMethod("getAudioSessionId") }.getOrNull() ?: return
        val now = configs.mapNotNull { runCatching { method.invoke(it) as Int }.getOrNull() }.filter { it > 0 }.toSet()
        (now - autoSessions - chains.keys).forEach { attach(it); autoSessions += it }
        (autoSessions - now).toList().forEach { detach(it); autoSessions -= it }
        _sessions.value = chains.keys.count { it != 0 }
        if (now.isNotEmpty()) chains.values.forEach { apply(it, _state.value) }
    }

    @Synchronized
    fun attach(session: Int) {
        chains.remove(session)?.release()
        val chain = Chain(session)
        ensure(chain)
        chains[session] = chain
        apply(chain, _state.value)
        scheduleReapply()
        _sessions.value = chains.keys.count { it != 0 }
    }

    @Synchronized
    fun detach(session: Int) {
        if (session == 0) return
        chains.remove(session)?.release()
        _sessions.value = chains.keys.count { it != 0 }
    }

    @Synchronized
    fun releaseAll() {
        chains.values.forEach { it.release() }
        chains.clear()
        autoSessions.clear()
        _sessions.value = 0
    }

    val isActive: Boolean @Synchronized get() = chains.isNotEmpty()

    // ---------------------------------------------------------------- user actions

    fun setEnabled(on: Boolean) = update { it.copy(enabled = on) }

    fun setBand(index: Int, millibels: Int) {
        val c = _caps.value
        update { s ->
            if (index !in s.bandLevels.indices) s
            else s.copy(
                bandLevels = s.bandLevels.toMutableList().also { it[index] = millibels.coerceIn(c.minLevel, c.maxLevel) },
                presetName = "Custom",
            )
        }
    }

    fun setBass(v: Int) = update { it.copy(bass = v.coerceIn(0, 1000)) }
    fun setVirtualizer(v: Int) = update { it.copy(virtualizer = v.coerceIn(0, 1000)) }
    fun setLoudness(v: Int) = update { it.copy(loudness = v.coerceIn(0, 1000)) }

    fun applyPreset(p: Preset) {
        val levels = Presets.levelsFor(p, _caps.value)
        update { it.copy(bandLevels = levels, bass = p.bass, virtualizer = p.virtualizer, loudness = p.loudness, presetName = p.name) }
    }

    fun reset() = applyPreset(Presets.builtIn.first())

    fun saveCustomPreset(name: String) {
        val clean = name.trim().take(24)
        if (clean.isEmpty()) return
        val s = _state.value
        val dbLevels = s.bandLevels.map { it / 100f }
        val preset = Preset(clean, dbLevels, s.bass, s.virtualizer, s.loudness)
        _customPresets.update { list -> list.filterNot { it.name == clean } + preset }
        prefs.edit().putString("custom", encodeCustom(_customPresets.value)).apply()
        update { it.copy(presetName = clean) }
    }

    fun deleteCustomPreset(name: String) {
        _customPresets.update { list -> list.filterNot { it.name == name } }
        prefs.edit().putString("custom", encodeCustom(_customPresets.value)).apply()
        if (_state.value.presetName == name) update { it.copy(presetName = "Custom") }
    }

    fun setThemeMode(mode: Int) {
        _themeMode.value = mode
        prefs.edit().putInt("theme", mode).apply()
    }

    // ---------------------------------------------------------------- internals

    private fun update(block: (EqState) -> EqState) {
        val next = block(_state.value)
        _state.value = next
        persist(next)
        synchronized(this) { chains.values.forEach { apply(it, next) } }
    }

    /** (Re)create any effect that is missing or whose control was taken by another app. */
    private fun ensure(chain: Chain) {
        fun <T : AudioEffect> fix(cur: T?, make: () -> T?): T? {
            if (cur != null && runCatching { cur.hasControl() }.getOrDefault(false)) return cur
            runCatching { cur?.release() }
            return make()
        }
        chain.eq = fix(chain.eq) { create { Equalizer(0, chain.session) } }
        chain.bass = fix(chain.bass) { create { BassBoost(0, chain.session) } }
        chain.virt = fix(chain.virt) { create { Virtualizer(0, chain.session) } }
        chain.loud = fix(chain.loud) { create { LoudnessEnhancer(chain.session) } }
    }

    private val handler = Handler(Looper.getMainLooper())

    /** Players often build their own effect chain a moment after announcing a session; re-apply ours afterwards. */
    private fun scheduleReapply() {
        listOf(600L, 2500L).forEach { d ->
            handler.postDelayed({ synchronized(this) { chains.values.forEach { apply(it, _state.value) } } }, d)
        }
    }

    /** Human-readable status of every effect, shown in the in-app diagnostics dialog. */
    @Synchronized
    fun diagnostics(): String = buildString {
        val c = _caps.value
        appendLine("Device effects: EQ=${c.hasEqualizer} Bass=${c.hasBassBoost} Virt=${c.hasVirtualizer} Loud=${c.hasLoudness}")
        appendLine("Bands: ${c.centerFreqsHz} Hz, range ${c.minLevel}..${c.maxLevel} mB")
        if (chains.isEmpty()) appendLine("\nNo sessions attached.")
        chains.values.sortedBy { it.session }.forEach { ch ->
            appendLine("\nSession ${if (ch.session == 0) "0 (global mix)" else ch.session}")
            fun line(name: String, e: AudioEffect?, extra: () -> String = { "" }) =
                appendLine(if (e == null) "  $name: not created" else
                    "  $name: control=${runCatching { e.hasControl() }.getOrNull()} enabled=${runCatching { e.enabled }.getOrNull()} ${runCatching { extra() }.getOrDefault("")}")
            line("EQ", ch.eq) { "levels=" + (0 until (ch.eq?.numberOfBands ?: 0)).map { ch.eq?.getBandLevel(it.toShort()) } }
            line("Bass", ch.bass) { "supported=${ch.bass?.strengthSupported} strength=${ch.bass?.roundedStrength}" }
            line("Virtualizer", ch.virt) { "supported=${ch.virt?.strengthSupported} strength=${ch.virt?.roundedStrength}" }
            line("Loudness", ch.loud) { "gain=${ch.loud?.targetGain}mB" }
        }
    }

    private fun apply(chain: Chain, s: EqState) {
        ensure(chain)
        val on = s.enabled
        // Bass boost is applied twice: through the hardware BassBoost effect (when the device has a working one)
        // AND as a low-shelf on the equalizer's lowest bands. Many devices ship a BassBoost that silently does nothing,
        // the shelf guarantees an audible result wherever the equalizer works.
        val hwBass = chain.bass?.let { runCatching { it.strengthSupported }.getOrDefault(false) } == true
        val shelfScale = if (hwBass) 0.6f else 1f
        val freqs = _caps.value.centerFreqsHz
        runCatching {
            chain.eq?.let { eq ->
                eq.enabled = on
                val min = eq.bandLevelRange[0].toInt(); val max = eq.bandLevelRange[1].toInt()
                for (i in 0 until eq.numberOfBands.toInt()) {
                    val hz = freqs.getOrElse(i) { eq.getCenterFreq(i.toShort()) / 1000 }
                    val shelfDb = when { hz <= 120 -> 6f; hz <= 300 -> 3f; hz <= 500 -> 1f; else -> 0f }
                    val shelf = (shelfDb * 100 * shelfScale * s.bass / 1000f).toInt()
                    val level = if (on) s.bandLevels.getOrElse(i) { 0 } + shelf else 0
                    eq.setBandLevel(i.toShort(), level.coerceIn(min, max).toShort())
                }
                eq.enabled = on
            }
        }.onFailure { Log.w(TAG, "eq", it) }
        runCatching {
            chain.bass?.let {
                it.enabled = on && s.bass > 0
                runCatching { it.setStrength((if (on) s.bass else 0).toShort()) }
            }
        }.onFailure { Log.w(TAG, "bass", it) }
        runCatching {
            chain.virt?.let {
                it.enabled = on && s.virtualizer > 0
                runCatching { it.setStrength((if (on) s.virtualizer else 0).toShort()) }
            }
        }.onFailure { Log.w(TAG, "virt", it) }
        runCatching {
            chain.loud?.let {
                it.setTargetGain(if (on) s.loudness * MAX_LOUDNESS_MB / 1000 else 0)
                it.enabled = on && s.loudness > 0
            }
        }.onFailure { Log.w(TAG, "loud", it) }
    }

    private inline fun <T : AudioEffect> create(block: () -> T): T? =
        try { block() } catch (t: Throwable) { Log.w(TAG, "effect unavailable: ${t.message}"); null }

    /** Create throw-away effects on a private session just to learn what the hardware supports. */
    private fun probeCapabilities(): EqCapabilities {
        val am = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val session = am.generateAudioSessionId().takeIf { it > 0 } ?: 0
        var caps = EqCapabilities()
        create { Equalizer(0, session) }?.let { eq ->
            try {
                caps = caps.copy(
                    hasEqualizer = true,
                    bandCount = eq.numberOfBands.toInt(),
                    minLevel = eq.bandLevelRange[0].toInt(),
                    maxLevel = eq.bandLevelRange[1].toInt(),
                    centerFreqsHz = (0 until eq.numberOfBands.toInt()).map { eq.getCenterFreq(it.toShort()) / 1000 },
                )
            } finally { eq.release() }
        }
        create { BassBoost(0, session) }?.let { caps = caps.copy(hasBassBoost = true); it.release() }
        create { Virtualizer(0, session) }?.let { caps = caps.copy(hasVirtualizer = true); it.release() }
        create { LoudnessEnhancer(session) }?.let { caps = caps.copy(hasLoudness = true); it.release() }
        return caps
    }

    private fun persist(s: EqState) {
        prefs.edit()
            .putBoolean("on", s.enabled)
            .putString("levels", s.bandLevels.joinToString(","))
            .putInt("bass", s.bass).putInt("virt", s.virtualizer).putInt("loud", s.loudness)
            .putString("preset", s.presetName)
            .apply()
    }

    private fun load(caps: EqCapabilities): EqState {
        val saved = prefs.getString("levels", null)?.split(",")?.mapNotNull { it.toIntOrNull() }.orEmpty()
        val levels = List(caps.bandCount) { saved.getOrElse(it) { 0 }.coerceIn(caps.minLevel, caps.maxLevel) }
        return EqState(
            enabled = prefs.getBoolean("on", true),
            bandLevels = levels,
            bass = prefs.getInt("bass", 0), virtualizer = prefs.getInt("virt", 0), loudness = prefs.getInt("loud", 0),
            presetName = prefs.getString("preset", "Flat") ?: "Flat",
        )
    }

    private fun encodeCustom(list: List<Preset>): String = JSONArray().also { arr ->
        list.forEach { p ->
            arr.put(JSONObject().put("n", p.name).put("l", JSONArray(p.levelsDb.map { it.toDouble() }))
                .put("b", p.bass).put("v", p.virtualizer).put("g", p.loudness))
        }
    }.toString()

    private fun loadCustomPresets(): List<Preset> = runCatching {
        val arr = JSONArray(prefs.getString("custom", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i); val l = o.getJSONArray("l")
            Preset(o.getString("n"), (0 until l.length()).map { l.getDouble(it).toFloat() }, o.optInt("b"), o.optInt("v"), o.optInt("g"))
        }
    }.getOrDefault(emptyList())

    companion object {
        private const val TAG = "EqualizerEngine"
        @Volatile private var instance: EqualizerEngine? = null
        fun get(context: Context): EqualizerEngine =
            instance ?: synchronized(this) { instance ?: EqualizerEngine(context).also { instance = it } }
    }
}
