package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEffects(private val context: Context) {
    private val sampleRate = 22050
    private val soundPool: SoundPool
    private val soundIds = mutableMapOf<GameSoundEvent, Int>()
    @Volatile
    var isLoaded: Boolean = false
        private set
    @Volatile
    private var released: Boolean = false
    @Volatile
    private var audioSettings: AudioSettings = AudioSettings()

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()
    }

    fun applyAudioSettings(settings: AudioSettings) {
        audioSettings = settings
    }

    fun preload() {
        if (isLoaded || released) return
        synchronized(this) {
            if (isLoaded || released) return
            runCatching {
                val cache = File(context.cacheDir, "rhd_sfx").apply { mkdirs() }
                loadSynth(cache, GameSoundEvent.RIFLE_SHOT, synthesizeGunshot(0.11f, 360f, 95f, 0.72f))
                loadSynth(cache, GameSoundEvent.SHOTGUN_SHOT, synthesizeGunshot(0.22f, 220f, 55f, 0.95f))
                loadSynth(cache, GameSoundEvent.SMG_SHOT, synthesizeGunshot(0.075f, 490f, 160f, 0.56f))
                loadSynth(cache, GameSoundEvent.ENEMY_SHOT, synthesizeGunshot(0.09f, 290f, 120f, 0.42f))
                loadSynth(cache, GameSoundEvent.EXPLOSION, synthesizeExplosion(0.58f))
                loadSynth(cache, GameSoundEvent.HIT_MARKER, synthesizeTone(0.055f, 1450f, 900f, 0.35f))
                loadSynth(cache, GameSoundEvent.ENEMY_DOWN, synthesizeTone(0.15f, 520f, 240f, 0.55f))
                loadSynth(cache, GameSoundEvent.PLAYER_HIT, synthesizeTone(0.18f, 160f, 70f, 0.78f))
                loadSynth(cache, GameSoundEvent.PICKUP, synthesizeChime())
                loadSynth(cache, GameSoundEvent.DASH, synthesizeWhoosh(0.18f))
                loadSynth(cache, GameSoundEvent.RELOAD, synthesizeTone(0.09f, 680f, 960f, 0.32f))
                loadSynth(cache, GameSoundEvent.WAVE_START, synthesizeHorn())
                loadSynth(cache, GameSoundEvent.GRENADE_THROW, synthesizeWhoosh(0.14f))
                loadSynth(cache, GameSoundEvent.SCIFI_PULSE, synthesizeTone(0.32f, 320f, 110f, 0.68f))
                loadSynth(cache, GameSoundEvent.SCIFI_ORB, synthesizeTone(0.24f, 880f, 440f, 0.60f))
                loadSynth(cache, GameSoundEvent.SCIFI_SPARK, synthesizeGunshot(0.12f, 1200f, 300f, 0.72f))
                loadSynth(cache, GameSoundEvent.SCIFI_GLYPH, synthesizeTone(0.40f, 220f, 440f, 0.65f))
                loadSynth(cache, GameSoundEvent.SCIFI_MIST, synthesizeWhoosh(0.35f))
                loadSynth(cache, GameSoundEvent.SCIFI_BOUNCE, synthesizeExplosion(0.18f))
                loadSynth(cache, GameSoundEvent.SCIFI_ARC, synthesizeWhoosh(0.22f))
                loadSynth(cache, GameSoundEvent.SCIFI_SPLIT, synthesizeChime())
                loadSynth(cache, GameSoundEvent.SCIFI_WISP, synthesizeTone(0.30f, 540f, 1080f, 0.55f))
                loadSynth(cache, GameSoundEvent.SCIFI_NOVA, synthesizeExplosion(0.65f))
            }
            isLoaded = true
        }
    }

    fun play(event: GameSoundEvent) {
        if (released) return
        val effectiveVol = audioSettings.effectiveSfxGain(event)
        if (effectiveVol <= AudioSettings.SILENCE_EPSILON) return
        val id = soundIds[event] ?: return
        val pitch = when (event) {
            GameSoundEvent.RIFLE_SHOT, GameSoundEvent.SMG_SHOT, GameSoundEvent.ENEMY_SHOT ->
                0.94f + Random.nextFloat() * 0.12f
            else -> 1f
        }
        runCatching { soundPool.play(id, effectiveVol, effectiveVol, 1, 0, pitch) }
    }

    fun playPreview(event: GameSoundEvent) {
        if (!isLoaded || released) return
        val id = soundIds[event] ?: return
        val effectiveVol = audioSettings.effectiveSfxGain(event)
        if (effectiveVol <= AudioSettings.SILENCE_EPSILON) return
        runCatching { soundPool.play(id, effectiveVol, effectiveVol, 1, 0, 1f) }
    }

    fun release() {
        released = true
        runCatching { soundPool.release() }
    }

    private fun loadSynth(dir: File, event: GameSoundEvent, pcm: ShortArray) {
        val file = File(dir, "${event.name.lowercase()}.wav")
        writeWav(file, pcm, sampleRate)
        soundIds[event] = soundPool.load(file.absolutePath, 1)
    }

    private fun synthesizeGunshot(dur: Float, startHz: Float, endHz: Float, gain: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 6.5f)
            val noise = (Random.nextFloat() * 2f - 1f) * 0.78f
            val body = sin(phase).toFloat() * 0.55f
            val sample = (noise + body) * env * gain
            out[i] = (sample.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthesizeExplosion(dur: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = exp(-t * 3.8f)
            val raw = Random.nextFloat() * 2f - 1f
            lp += (raw - lp) * (0.28f - 0.18f * t)
            phase += 2.0 * PI * (82f - 52f * t) / sampleRate
            val sub = sin(phase).toFloat() * 0.65f
            val sample = (lp * 1.6f + sub) * env * 0.92f
            out[i] = (sample.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthesizeTone(dur: Float, f0: Float, f1: Float, gain: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = f0 + (f1 - f0) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 5.2f)
            val sample = sin(phase).toFloat() * env * gain
            out[i] = (sample.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthesizeChime(): ShortArray {
        val n = (sampleRate * 0.24f).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val freq = if (t < 0.45f) 660f else 990f
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.5f)
            val sample = sin(phase).toFloat() * env * 0.55f
            out[i] = (sample.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthesizeWhoosh(dur: Float): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = sin(PI * t).toFloat() * 0.5f
            val raw = Random.nextFloat() * 2f - 1f
            lp += (raw - lp) * (0.12f + 0.25f * t)
            out[i] = ((lp * env).coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthesizeHorn(): ShortArray {
        val n = (sampleRate * 0.45f).toInt()
        val out = ShortArray(n)
        var p1 = 0.0
        var p2 = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = sin(PI * t).toFloat() * 0.45f
            p1 += 2.0 * PI * 220.0 / sampleRate
            p2 += 2.0 * PI * 330.0 / sampleRate
            val s = (sin(p1) * 0.6 + sin(p2) * 0.4).toFloat() * env
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun writeWav(file: File, samples: ShortArray, rate: Int) {
        val byteLen = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + byteLen)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1) // PCM
            putShort(1) // mono
            putInt(rate)
            putInt(rate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(byteLen)
        }
        val body = ByteBuffer.allocate(byteLen).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) body.putShort(s)
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(body.array())
        }
    }
}
