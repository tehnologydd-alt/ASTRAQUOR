package com.astraquor.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.SystemClock
import kotlin.math.abs

/** Main-thread audio controller. Missing assets never interrupt gameplay. */
class AudioManager(private val context: Context) {
    private val prefs = context.getSharedPreferences("astraquor.audio", Context.MODE_PRIVATE)
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setMaxStreams(12).setAudioAttributes(attributes).build()
    private val sounds = mutableMapOf<String, Int>()
    private val ready = mutableSetOf<Int>()
    private val lastPlayed = mutableMapOf<String, Long>()
    private val tracks = listOf("audio/music/infinite_space.ogg", "audio/music/distant_worlds.ogg")
    private var music: MediaPlayer? = null
    private var track = 0
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val nextTrack = Runnable { startMusic() }
    private val energyLoops = mutableMapOf<String, MediaPlayer>()
    private fun energyLoop(path: String, gain: Float) {
        if (gain <= 0f) { energyLoops.remove(path)?.release(); return }
        val existing = energyLoops[path]
        if (existing != null) { existing.setVolume(gain, gain); return }
        val player = MediaPlayer()
        try {
            player.setAudioAttributes(attributes)
            context.assets.openFd(path).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            player.isLooping = true
            player.prepare()
            player.setVolume(gain, gain)
            player.start()
            energyLoops[path] = player
        } catch (_: Exception) { player.release() }
    }
    fun stopEnergy() {
        energyLoops.values.forEach { it.release() }
        energyLoops.clear()
    }
    fun updateEnergy(load: Float, shield: Float, cockpit: Boolean, alive: Boolean) {
        if (!active || released || !enabled || !alive) { stopEnergy(); return }
        val view = if (cockpit) 1f else 0.35f
        energyLoop("audio/engines/reactor_loop.ogg", volume("engines") * view * (0.08f + 0.20f * load.coerceIn(0f, 1f)))
        energyLoop("audio/combat/shield_field_loop.ogg", volume("weapons") * view * 0.12f * shield.coerceIn(0f, 1f))
    }
    private var engineStream = 0
    private var enginePath = ""
    fun stopEngine() {
        if (engineStream != 0) pool.stop(engineStream)
        engineStream = 0
        enginePath = ""
    }
    fun updateEngine(thrust: Int, speed: Int, cockpit: Boolean) {
        if (!active || released || !enabled) return
        val power = (kotlin.math.abs(thrust) / 100f).coerceIn(0f, 1f)
        val path = "audio/engines/m7_idle_loop.ogg"
        if (enginePath != path) { stopEngine(); enginePath = path }
        val id = sounds[path] ?: try {
            context.assets.openFd(path).use { pool.load(it, 1) }.also { sounds[path] = it }
        } catch (_: Exception) { sounds[path] = 0; 0 }
        if (id !in ready) return
        val gain = volume("engines") * (0.18f + 0.62f * power) * if (cockpit) 0.65f else 1f
        val rate = (0.85f + power * 0.45f + kotlin.math.abs(speed).coerceAtMost(1000) / 10000f).coerceIn(0.5f, 2f)
        if (engineStream == 0) engineStream = pool.play(id, gain, gain, 10, -1, rate)
        else { pool.setVolume(engineStream, gain, gain); pool.setRate(engineStream, rate) }
    }
    private var active = false
    private var released = false
    init { pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) ready.add(id) } }
    val categories = listOf("music", "weapons", "engines", "environment", "anomalies", "interface", "alerts")
    fun masterVolume(): Float = prefs.getFloat("master", 1f).coerceIn(0f, 1f)
    fun categoryVolume(category: String): Float =
        prefs.getFloat(category, if (category == "music") 0.45f else 0.75f).coerceIn(0f, 1f)
    private var enabled = true
    fun setEnabled(value: Boolean) {
        enabled = value
        music?.setVolume(volume("music"), volume("music"))
        if (!value) { stopEnergy(); stopEngine(); pool.autoPause() } else if (active) pool.autoResume()
    }
    fun volume(category: String): Float = if (enabled) masterVolume() * categoryVolume(category) else 0f
    fun isLinked(category: String): Boolean = prefs.getBoolean("linked." + category, false)
    fun setLinked(category: String, linked: Boolean) {
        if (category in categories) prefs.edit().putBoolean("linked." + category, linked).apply()
    }
    fun setMasterVolume(value: Float) {
        prefs.edit().putFloat("master", value.coerceIn(0f, 1f)).apply()
        music?.setVolume(volume("music"), volume("music"))
    }
    fun setVolume(category: String, value: Float) {
        if (category !in categories) return
        val v = value.coerceIn(0f, 1f)
        val editor = prefs.edit().putFloat(category, v)
        if (isLinked(category)) categories.filter { isLinked(it) }.forEach { editor.putFloat(it, v) }
        editor.apply()
        music?.setVolume(volume("music"), volume("music"))
    }
    fun play(path: String, category: String, distance: Float = 0f, pan: Float = 0f, cockpit: Boolean = false) {
        if (!active || released || !enabled) return
        val now = SystemClock.elapsedRealtime()
        if (now - (lastPlayed[path] ?: -1000L) < 70L) return
        val id = sounds[path] ?: run {
            try { context.assets.openFd(path).use { pool.load(it, 1) }.also { sounds[path] = it } }
            catch (_: Exception) { sounds[path] = 0; 0 }
        }
        if (id !in ready) return
        val gain = volume(category) / (1f + (distance.coerceAtLeast(0f) / 1500f).let { it * it }) * if (cockpit) 0.55f else 1f
        val p = pan.coerceIn(-1f, 1f)
        pool.play(id, gain * (1f - p.coerceAtLeast(0f)), gain * (1f - (-p).coerceAtLeast(0f)), 1, 0, 1f)
        lastPlayed[path] = now
    }
    private fun startMusic() {
        if (!active || released || music != null) return
        repeat(tracks.size) {
            val path = tracks[track]
            track = (track + 1) % tracks.size
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(attributes)
                context.assets.openFd(path).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                player.prepare()
                player.setVolume(volume("music"), volume("music"))
                player.setOnCompletionListener { finished ->
                    if (music === finished) { music = null; finished.release(); if (active) handler.postDelayed(nextTrack, 2500L) }
                }
                music = player
                player.start()
                return
            } catch (_: Exception) { music = null; player.release() }
        }
    }
    fun resume() {
        if (released) return
        active = true
        pool.autoResume()
        if (music == null) startMusic() else music?.start()
    }
    fun pause() {
        if (released) return
        active = false
        handler.removeCallbacks(nextTrack)
        stopEnergy()
        stopEngine()
        pool.autoPause()
        music?.pause()
    }
    fun release() {
        if (released) return
        active = false
        released = true
        handler.removeCallbacks(nextTrack)
        music?.release(); music = null
        stopEnergy()
        pool.release()
    }
}
