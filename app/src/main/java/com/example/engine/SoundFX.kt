package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.launch
import kotlin.math.sin

object SoundFX {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val requestSlots = Semaphore(6)
    private val voiceSlots = Semaphore(4)

    // Drop excess overlapping SFX instead of queuing them or leaking native tracks.
    fun stopAll() {
        scope.coroutineContext.cancelChildren()
    }

    enum class SoundType {
        LASER_SHOT, PLASMA_BLAST, EXPLOSION, STEALTH_TAKEDOWN, RELOAD, HIT_SHIELD, ALERT_SIREN, MISSION_WIN, HIT_WALL, RICOCHET
    }

    fun play(sound: SoundType) {
        if (!requestSlots.tryAcquire()) return
        val job = scope.launch {
            try {
                when (sound) {
                    SoundType.LASER_SHOT -> generatePew(800f, 200f, 80)
                    SoundType.PLASMA_BLAST -> generatePew(400f, 80f, 160)
                    SoundType.EXPLOSION -> generateNoise(250)
                    SoundType.STEALTH_TAKEDOWN -> generatePew(300f, 100f, 100)
                    SoundType.RELOAD -> generateClickSeries(120)
                    SoundType.HIT_SHIELD -> generatePew(1200f, 600f, 60)
                    SoundType.ALERT_SIREN -> generateSiren(600f, 900f, 200)
                    SoundType.MISSION_WIN -> generateFanfare()
                    SoundType.HIT_WALL -> generatePew(500f, 150f, 40)
                    SoundType.RICOCHET -> generatePew(1400f, 2200f, 60)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Ignore audio hardware exception fallback
            }
        }
        job.invokeOnCompletion { requestSlots.release() }
    }

    private suspend fun generatePew(startFreq: Float, endFreq: Float, durationMs: Int) {
        val sampleRate = 22050
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            val freq = startFreq + (endFreq - startFreq) * t
            val angle = 2.0 * Math.PI * freq * (i.toDouble() / sampleRate)
            val envelope = 1.0 - t
            buffer[i] = (sin(angle) * 32767 * envelope * 0.4).toInt().toShort()
        }
        playRawPCM(buffer, sampleRate)
    }

    private suspend fun generateNoise(durationMs: Int) {
        val sampleRate = 22050
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            val envelope = (1.0 - t) * (1.0 - t)
            val noise = (Math.random() * 2.0 - 1.0)
            buffer[i] = (noise * 32767 * envelope * 0.5).toInt().toShort()
        }
        playRawPCM(buffer, sampleRate)
    }

    private suspend fun generateClickSeries(durationMs: Int) {
        val sampleRate = 22050
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val isClick = (i % 600) < 50
            buffer[i] = if (isClick) (30000 * (1 - i.toDouble() / numSamples)).toInt().toShort() else 0
        }
        playRawPCM(buffer, sampleRate)
    }

    private suspend fun generateSiren(freq1: Float, freq2: Float, durationMs: Int) {
        val sampleRate = 22050
        val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
        val buffer = ShortArray(numSamples)

        for (i in 0 until numSamples) {
            val t = i.toDouble() / numSamples
            val freq = if ((i / 800) % 2 == 0) freq1 else freq2
            val angle = 2.0 * Math.PI * freq * (i.toDouble() / sampleRate)
            buffer[i] = (sin(angle) * 25000 * (1 - t)).toInt().toShort()
        }
        playRawPCM(buffer, sampleRate)
    }

    private suspend fun generateFanfare() {
        val sampleRate = 22050
        val notes = floatArrayOf(440f, 554f, 659f, 880f)
        val noteDur = 120
        // Preserve the original overlap and 60 ms spacing, but let cancellation
        // propagate to every voice (including victory audio on leaving a mission).
        coroutineScope {
            for (f in notes) {
                launch { generatePew(f, f * 1.05f, noteDur) }
                delay(60)
            }
        }
    }

    private suspend fun playRawPCM(buffer: ShortArray, sampleRate: Int) {
        coroutineContext.ensureActive()
        if (!voiceSlots.tryAcquire()) return
        var ownedTrack: AudioTrack? = null
        try {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(buffer.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            ownedTrack = track
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            if (track.write(buffer, 0, buffer.size) <= 0) return
            coroutineContext.ensureActive()
            track.play()
            // Do not rely on a marker callback/Looper. Every track is released
            // on normal completion, an exception, or mission cancellation.
            delay(buffer.size * 1000L / sampleRate + 80L)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Audio hardware fallback.
        } finally {
            ownedTrack?.let { track ->
                try { track.stop() } catch (_: Exception) {}
                try { track.release() } catch (_: Exception) {}
            }
            voiceSlots.release()
        }
    }
}
