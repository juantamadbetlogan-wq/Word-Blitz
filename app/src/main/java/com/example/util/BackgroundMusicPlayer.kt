package com.example.util

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight, zero-asset synthesized puzzle background music loop (warm marimba + soft bass).
 * Plays softly underneath SFX and voiceover, and pauses automatically when backgrounded or muted.
 */
class BackgroundMusicPlayer {

    @Volatile
    private var musicEnabled: Boolean = true

    @Volatile
    private var appInForeground: Boolean = true

    @Volatile
    private var pausedForAd: Boolean = false

    @Volatile
    private var isPlayingLoop: Boolean = false

    private var workerThread: Thread? = null
    private val lock = Any()

    // Lazy-generated 8-second seamless musical loop in C Major / Am7 / Fmaj7 / G6
    private val loopPcm: ShortArray by lazy { synthesizeWarmPuzzleLoop() }

    fun setMusicEnabled(enabled: Boolean) {
        musicEnabled = enabled
        syncPlaybackState()
    }

    fun setForeground(inForeground: Boolean) {
        appInForeground = inForeground
        syncPlaybackState()
    }

    fun setPausedForAd(paused: Boolean) {
        pausedForAd = paused
        syncPlaybackState()
    }

    fun release() {
        musicEnabled = false
        appInForeground = false
        stopLoop()
    }

    private fun syncPlaybackState() {
        val shouldPlay = musicEnabled && appInForeground && !pausedForAd
        if (shouldPlay) {
            startLoopIfNeeded()
        } else {
            stopLoop()
        }
    }

    private fun startLoopIfNeeded() {
        synchronized(lock) {
            if (isPlayingLoop) return
            isPlayingLoop = true
            val thread = Thread({
                runPlaybackLoop()
            }, "WordRushMusicThread").apply {
                isDaemon = true
            }
            workerThread = thread
            thread.start()
        }
    }

    private fun stopLoop() {
        synchronized(lock) {
            isPlayingLoop = false
            workerThread?.interrupt()
            workerThread = null
        }
    }

    private fun runPlaybackLoop() {
        var track: AudioTrack? = null
        try {
            val samples = loopPcm
            if (samples.isEmpty()) return
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(CHUNK_SAMPLES * 2)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.play()

            var index = 0
            while (isPlayingLoop && !Thread.currentThread().isInterrupted) {
                val end = (index + CHUNK_SAMPLES).coerceAtMost(samples.size)
                val count = end - index
                val written = track.write(samples, index, count)
                if (written < 0) break
                index = if (end >= samples.size) 0 else end
            }
        } catch (_: Throwable) {
            // Safe no-op on test/emulator environments without audio hardware
        } finally {
            try {
                track?.pause()
                track?.flush()
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesizeWarmPuzzleLoop(): ShortArray {
        // 16 steps @ 0.45s each = 7.2 seconds seamless upbeat chill puzzle progression
        // Chords: Cmaj7 -> Am7 -> Fmaj7 -> G6 (4 beats each)
        val stepDurationSec = 0.45
        val stepsPerBar = 4
        val totalBars = 4
        val totalSteps = stepsPerBar * totalBars
        val totalSamples = (SAMPLE_RATE * totalSteps * stepDurationSec).toInt()
        val mix = DoubleArray(totalSamples)

        // (Bass Hz, Arpeggio melody Hz)
        val pattern = listOf(
            // Bar 1: Cmaj7
            130.81 to 523.25, // C3, C5
            130.81 to 659.25, // C3, E5
            130.81 to 783.99, // C3, G5
            130.81 to 987.77, // C3, B5
            // Bar 2: Am7
            110.00 to 440.00, // A2, A4
            110.00 to 523.25, // A2, C5
            110.00 to 659.25, // A2, E5
            110.00 to 783.99, // A2, G5
            // Bar 3: Fmaj7
            174.61 to 523.25, // F3, C5
            174.61 to 659.25, // F3, E5
            174.61 to 698.46, // F3, F5
            174.61 to 880.00, // F3, A5
            // Bar 4: G6
            196.00 to 587.33, // G3, D5
            196.00 to 659.25, // G3, E5
            196.00 to 783.99, // G3, G5
            196.00 to 659.25  // G3, E5
        )

        val samplesPerStep = (SAMPLE_RATE * stepDurationSec).toInt()
        pattern.forEachIndexed { stepIdx, (bassHz, arpHz) ->
            val startSample = stepIdx * samplesPerStep
            val isBarDownbeat = stepIdx % stepsPerBar == 0
            val noteLen = (samplesPerStep * 1.35).toInt()

            for (i in 0 until noteLen) {
                val target = (startSample + i) % totalSamples
                val t = i.toDouble() / SAMPLE_RATE
                val attack = (i / (SAMPLE_RATE * 0.012)).coerceIn(0.0, 1.0)
                val arpDecay = exp(-4.8 * t)

                // Soft wooden marimba pluck
                val arpWave = (sin(2.0 * PI * arpHz * t) * 0.85 +
                    sin(4.0 * PI * arpHz * t) * 0.15) * attack * arpDecay * 0.075

                // Warm subtle bass pad on beat 1 and beat 3 of each bar
                val bassWave = if (stepIdx % 2 == 0) {
                    val bassDecay = exp(-2.2 * t)
                    sin(2.0 * PI * bassHz * t) * attack * bassDecay * (if (isBarDownbeat) 0.095 else 0.055)
                } else 0.0

                mix[target] += arpWave + bassWave
            }
        }

        val out = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            out[i] = (mix[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private companion object {
        const val SAMPLE_RATE = 22050
        const val CHUNK_SAMPLES = 2048
    }
}
